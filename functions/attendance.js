/**
Attendance cloud functions.

- getQrCodes: committee only. Sends the codes the QR shows. The secret never leaves the server.
- findByCode: finds the event a typed code belongs to.
- createProjectorLink: committee only. Makes a code that lets a laptop show an event's QR.
- getProjectorCodes: the web page (web/index.html) gets the next QR codes with that code, without logging in.
- registerDevice: saves the public key of the phone a student records attendance with.
- submitAttendance: checks signed scans and records check in and check out.
- deleteOldKeys: runs once a day and deletes the secrets of events that ended more than 4 months ago.

Collections only these functions can touch (see firestore.rules):
- qr_keys/<eventId>_scanqr: the event's secret
- devices/<uid>: the phone's public key
- attendance_nonces/<uid>_<nonce>: numbers already used, so a record counts once
*/

const crypto = require("crypto");
const rules = require("./attendanceRules");
const { minimumMinutes, canCheckInAgain } = require("./pointsRules");

const NEW_PHONE_WAIT_MILLIS = 24 * 60 * 60 * 1000;
// Codes are sent for the whole event, so the committee phone can show them without signal
const AFTER_END_MILLIS = 60 * 60 * 1000; // they last this long after the event ends
const LEAST_MILLIS = 5 * 60 * 1000; // after that a few minutes at a time
const MOST_MILLIS = 24 * 60 * 60 * 1000;
const MAXIMUM_RECORDS = 50;
// A laptop code is long, so it can not be guessed, and stops working after a few hours
const LINK_LENGTH = 8;
const LINK_MILLIS = 12 * 60 * 60 * 1000;
const LINK_BATCH_MILLIS = 2 * 60 * 1000; // the page asks again well before these run out

module.exports = ({ onCall, onSchedule, HttpsError, db, FieldValue, Timestamp, region, checkCommittee }) => {

  function requireAuth(request) {
    if (!request.auth) {
      throw new HttpsError("unauthenticated", "Sign in first");
    }
    return request.auth.uid;
  }

  async function approvedEvent(eventId) {
    if (typeof eventId !== "string" || !eventId || eventId.includes("/")) {
      throw new HttpsError("invalid-argument", "Missing event");
    }
    const snap = await db.collection("events").doc(eventId).get();
    if (!snap.exists || snap.get("status") !== "APPROVED") {
      throw new HttpsError("failed-precondition", "This event is not open for attendance");
    }
    return { eventId, ...rules.eventDates(snap.data()), clubId: snap.get("clubId") };
  }

  // Made the first time it is needed
  async function secretFor(eventId) {
    const ref = db.collection("qr_keys").doc(`${eventId}_scanqr`);
    return db.runTransaction(async (tx) => {
      const snap = await tx.get(ref);
      if (snap.exists) return { secret: snap.get("secret") };
      const secret = crypto.randomBytes(32).toString("hex");
      tx.set(ref, { eventId, secret, createdAt: FieldValue.serverTimestamp() });
      return { secret };
    });
  }

  const getQrCodes = onCall({ region }, async (request) => {
    const uid = requireAuth(request);
    const event = await approvedEvent(request.data && request.data.eventId);
    await checkCommittee(uid, event.clubId);

    const now = Date.now();
    if (rules.phase(now, event.startTime, event.endTime) === "ENDED") {
      throw new HttpsError("failed-precondition", "Event has ended");
    }

    // Downloading before attendance opens is allowed, the app does not show the QR until it does
    const from = Math.max(now, event.startTime - rules.OPEN_BEFORE_MILLIS);
    const until = Math.max(Math.min(event.endTime + AFTER_END_MILLIS, from + MOST_MILLIS), from + LEAST_MILLIS);

    return { ...(await codesBetween(event.eventId, from, until)), serverTime: now };
  });

  // The check in and check out codes of every slot between two times, one after another
  async function codesBetween(eventId, from, until) {
    const { secret } = await secretFor(eventId);
    const startSlot = Math.floor(from / rules.SLOT_MILLIS);
    const endSlot = Math.floor(until / rules.SLOT_MILLIS);
    const codes = {};
    for (const purpose of rules.PURPOSES) {
      let text = "";
      for (let slot = startSlot; slot <= endSlot; slot++) {
        text += rules.codeFor(secret, eventId, purpose, slot);
      }
      codes[purpose] = text;
    }
    return { startSlot, codes };
  }

  // Only the hash of a laptop code is stored, so reading the collection does not give the code
  const linkRef = (code) => db.collection("projector_links")
    .doc(crypto.createHash("sha256").update(code).digest("hex"));

  const createProjectorLink = onCall({ region }, async (request) => {
    const uid = requireAuth(request);
    const event = await approvedEvent(request.data && request.data.eventId);
    await checkCommittee(uid, event.clubId);

    const now = Date.now();
    if (rules.phase(now, event.startTime, event.endTime) === "ENDED") {
      throw new HttpsError("failed-precondition", "Event has ended");
    }
    let code = "";
    for (let i = 0; i < LINK_LENGTH; i++) {
      code += rules.ALPHABET[crypto.randomInt(rules.ALPHABET.length)];
    }
    await linkRef(code).set({
      eventId: event.eventId,
      createdBy: uid,
      expiresAt: Timestamp.fromMillis(now + LINK_MILLIS),
    });
    return { code };
  });

  // No login: having the code is what allows it, and it only gives the codes of the next two minutes
  const getProjectorCodes = onCall({ region }, async (request) => {
    const code = String((request.data && request.data.code) || "").toUpperCase().replace(/[^A-Z0-9]/g, "");
    const wrong = new HttpsError("failed-precondition", "That code is wrong or has expired");
    if (code.length !== LINK_LENGTH) throw wrong;
    const link = await linkRef(code).get();
    if (!link.exists || link.get("expiresAt").toMillis() < Date.now()) throw wrong;

    const event = await approvedEvent(link.get("eventId"));
    const now = Date.now();
    const phase = rules.phase(now, event.startTime, event.endTime);
    const snap = await db.collection("events").doc(event.eventId).get();
    const answer = { eventId: event.eventId, title: snap.get("title") || "", phase, serverTime: now };
    if (phase !== "OPEN") return answer;
    return { ...answer, ...(await codesBetween(event.eventId, now - rules.SLOT_MILLIS, now + LINK_BATCH_MILLIS)) };
  });

  // A typed code names no event, so every event open now is checked for it
  const findByCode = onCall({ region }, async (request) => {
    requireAuth(request);
    const code = String((request.data && request.data.code) || "").toUpperCase();
    if (code.length !== rules.TYPED_LENGTH) {
      throw new HttpsError("invalid-argument", "Enter all 6 characters");
    }
    const now = Date.now();
    const events = await db.collection("events").where("status", "==", "APPROVED").get();
    for (const event of events.docs) {
      const { startTime, endTime } = rules.eventDates(event.data());
      if (rules.phase(now, startTime, endTime) !== "OPEN") continue;
      // Only events whose QR has been shown have a secret
      const key = await db.collection("qr_keys").doc(`${event.id}_scanqr`).get();
      if (!key.exists) continue;
      const found = rules.findTypedCode(key.get("secret"), event.id, code, now);
      if (found) return { eventId: event.id, title: event.get("title") || "", ...found };
    }
    throw new HttpsError("failed-precondition", "That code is wrong or has expired");
  });

  /*
  What the phone's key certificate says about where the key lives. It is used only to flag records:
  the certificate chain is not checked against Google's root certificate, so it can be faked on a rooted phone.
  */
  function describeKey(publicKey, chain) {
    try {
      const certificates = chain.map((c) => new crypto.X509Certificate(Buffer.from(c, "base64")));
      const leafKey = certificates[0].publicKey.export({ format: "der", type: "spki" }).toString("base64");
      if (leafKey !== publicKey) return "KEY_MISMATCH";
      for (let i = 0; i + 1 < certificates.length; i++) {
        if (!certificates[i].verify(certificates[i + 1].publicKey)) return "BROKEN_CHAIN";
      }
      return certificates.length > 1 ? "CHAIN_OK" : "SOFTWARE_ONLY";
    } catch (e) {
      return "NO_CERTIFICATE";
    }
  }

  const registerDevice = onCall({ region }, async (request) => {
    const uid = requireAuth(request);
    const { publicKey, chain } = request.data || {};
    if (typeof publicKey !== "string" || publicKey.length < 50 || publicKey.length > 1000 ||
        !Array.isArray(chain) || chain.length > 10) {
      throw new HttpsError("invalid-argument", "Invalid phone key");
    }
    const ref = db.collection("devices").doc(uid);
    const usableFrom = await db.runTransaction(async (tx) => {
      const snap = await tx.get(ref);
      if (snap.exists && snap.get("publicKey") === publicKey) {
        return snap.get("usableFrom").toMillis();
      }
      // The first phone works at once. A new phone or fingerprint waits 24 hours
      const from = snap.exists ? Date.now() + NEW_PHONE_WAIT_MILLIS : Date.now();
      tx.set(ref, {
        publicKey,
        attestation: describeKey(publicKey, chain),
        usableFrom: Timestamp.fromMillis(from),
        registeredAt: FieldValue.serverTimestamp(),
      });
      return from;
    });
    return { usableFrom };
  });

  // Records one scan. Returns a status the app shows, it only throws when trying again later could work
  async function record(uid, device, scan, sent, secrets) {
    const answer = (status, message) => ({ nonce: scan && scan.nonce, status, message });
    if (!rules.isWellFormed(scan)) return answer("REJECTED", "This scan is damaged");
    if (!rules.verifySignature(device.publicKey, rules.signedMessage(uid, scan), scan.signature)) {
      return answer("REJECTED", "This phone's signature does not match. Register the phone again");
    }

    let event;
    try {
      event = await approvedEvent(scan.eventId);
    } catch (e) {
      return answer("REJECTED", "This event is not open for attendance");
    }
    if (!secrets.has(scan.eventId)) secrets.set(scan.eventId, await secretFor(scan.eventId));
    const key = secrets.get(scan.eventId);
    if (!rules.isCodeValid(key.secret, scan.eventId, scan.purpose, scan.slot, scan.code)) {
      return answer("REJECTED", "This is not the event's QR code");
    }
    const shownAt = scan.slot * rules.SLOT_MILLIS;
    const phase = rules.phase(shownAt, event.startTime, event.endTime);
    if (phase === "NOT_STARTED") return answer("REJECTED", "Event has not started");
    if (phase === "ENDED") return answer("REJECTED", "Event has ended");

    const judged = rules.judgeScanTime({
      now: Date.now(), slot: scan.slot, scanElapsed: scan.scanElapsed, elapsedNow: sent.elapsedNow,
      bootCount: scan.bootCount, bootCountNow: sent.bootCountNow,
    });
    if (!judged.ok) return answer("REJECTED", "The scan was not made while this QR code was showing");

    const flags = [];
    if (judged.flag) flags.push(judged.flag);
    if (scan.offline === true || sent.elapsedNow - scan.scanElapsed > 60000) flags.push("SAVED_OFFLINE");
    if (device.attestation !== "CHAIN_OK") flags.push("PHONE_NOT_VERIFIED");

    const eventRef = db.collection("events").doc(scan.eventId);
    const participantRef = db.collection("participants").doc(`${scan.eventId}_${uid}`);
    const nonceRef = db.collection("attendance_nonces").doc(`${uid}_${scan.nonce}`);
    const time = Timestamp.fromMillis(judged.time);

    return db.runTransaction(async (tx) => {
      const [used, participant, current] = await Promise.all(
        [tx.get(nonceRef), tx.get(participantRef), tx.get(eventRef)]);
      if (used.exists) return answer("OK", "Already recorded");

      const checkedIn = participant.exists && participant.get("checkIn");
      if (scan.purpose === "OUT" && !checkedIn) {
        return answer("REJECTED", "Check in first, then check out");
      }
      // Each event is signed in once and out once, unless they left before the minimum stay
      const checkedOut = participant.exists && participant.get("checkOut");
      const minutes = minimumMinutes(current.data());
      const again = scan.purpose === "IN" && checkedIn && checkedOut &&
        canCheckInAgain(checkedIn.toMillis(), checkedOut.toMillis(), judged.time, minutes);
      if (scan.purpose === "IN" && checkedIn && !again) {
        return answer("DUPLICATE", "You have already signed in for this event");
      }
      if (scan.purpose === "OUT" && checkedOut) {
        return answer("DUPLICATE", "You have already signed out for this event");
      }

      const changes = scan.purpose === "IN" ? { attended: true, checkIn: time } : { checkOut: time };
      // The new visit starts without the earlier check out
      if (again) changes.checkOut = FieldValue.delete();
      if (flags.length) changes.flags = FieldValue.arrayUnion(...flags);
      if (participant.exists) {
        tx.update(participantRef, changes);
      } else {
        // Scanning signs the student up, even if the event is full, because they are there
        tx.set(participantRef, {
          uid, eventId: scan.eventId, registeredAt: FieldValue.serverTimestamp(), ...changes,
        });
        tx.update(eventRef, { bookedCount: (current.get("bookedCount") || 0) + 1 });
      }
      tx.set(nonceRef, { uid, eventId: scan.eventId, at: FieldValue.serverTimestamp() });
      if (scan.purpose === "IN") return answer("OK", "Checked in");
      if (judged.time - checkedIn.toMillis() < minutes * 60000) {
        return answer("OK", `Checked out. You stayed less than ${minutes} minutes, check in again to earn the points`);
      }
      return answer("OK", "Checked out");
    });
  }

  const submitAttendance = onCall({ region }, async (request) => {
    const uid = requireAuth(request);
    const { records, elapsedNow, bootCountNow } = request.data || {};
    if (!Array.isArray(records) || records.length === 0 || records.length > MAXIMUM_RECORDS) {
      throw new HttpsError("invalid-argument", "Nothing to record");
    }
    const snap = await db.collection("devices").doc(uid).get();
    if (!snap.exists) {
      throw new HttpsError("failed-precondition", "Register this phone first");
    }
    const device = snap.data();
    if (device.usableFrom.toMillis() > Date.now()) {
      throw new HttpsError("failed-precondition", "A new phone can record attendance 24 hours after it is registered");
    }
    const secrets = new Map();
    const results = [];
    // One at a time, so a check in is saved before its check out
    for (const scan of records) {
      results.push(await record(uid, device, scan, { elapsedNow, bootCountNow }, secrets));
    }
    return { results };
  });

  // Unsent scans are dropped by the app after 90 days, so none can still need a secret 4 months on
  const deleteOldKeys = onSchedule({ schedule: "every 24 hours", region }, async () => {
    const keys = await db.collection("qr_keys").get();
    for (const key of keys.docs) {
      const event = await db.collection("events").doc(String(key.get("eventId"))).get();
      // A deleted event's secret is not needed either
      if (!event.exists || rules.isKeyExpired(rules.eventDates(event.data()).endTime, Date.now())) {
        await key.ref.delete();
      }
    }
  });

  return { deleteOldKeys, createProjectorLink, getProjectorCodes, getQrCodes, findByCode, registerDevice, submitAttendance };
};
