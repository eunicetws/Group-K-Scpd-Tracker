/**
s-CPD points and invalidation.

- awardPoints: runs whenever a participants document changes (a scan, or the committee editing times), and gives
  or takes back the points.
- getEventAttendance: admin only. Everyone who attended an event, with the points they were given.
- invalidateAttendance: admin only. Marks a record invalid and takes its points back.

Collections only these functions can touch:
- pointLedger/<eventId>_<uid>_<n>: append-only, every change of points
- invalidations/<eventId>_<uid>: records an admin marked invalid
*/

const rules = require("./pointsRules");

const MAXIMUM_REASON_LENGTH = 300;
// The Firestore database is here, so the trigger runs next to it. The callables stay where the app calls them
const DATABASE_REGION = "asia-southeast1";

module.exports = ({ onCall, onDocumentWritten, HttpsError, db, FieldValue, region }) => {

  const millis = (timestamp) => (timestamp && timestamp.toMillis ? timestamp.toMillis() : null);

  async function requireAdmin(request) {
    if (!request.auth) throw new HttpsError("unauthenticated", "Sign in first");
    const user = await db.collection("users").doc(request.auth.uid).get();
    if (user.get("role") !== "ADMIN") throw new HttpsError("permission-denied", "Only admins can do this");
    return request.auth.uid;
  }

  const checkId = (value, name) => {
    if (typeof value !== "string" || !value || value.includes("/")) {
      throw new HttpsError("invalid-argument", `Missing ${name}`);
    }
    return value;
  };

  // Brings one student's points for one event up to date, adding at most one ledger entry
  async function settle(eventId, uid) {
    const id = `${eventId}_${uid}`;
    const userRef = db.collection("users").doc(uid);
    await db.runTransaction(async (tx) => {
      // Reading the user first makes two changes for the same student wait for each other
      const user = await tx.get(userRef);
      const [participant, event, invalid, ledger] = await Promise.all([
        tx.get(db.collection("participants").doc(id)),
        tx.get(db.collection("events").doc(eventId)),
        tx.get(db.collection("invalidations").doc(id)),
        tx.get(db.collection("pointLedger").where("participationId", "==", id)),
      ]);
      if (!user.exists) return;

      const attendance = participant.exists
        ? { checkIn: millis(participant.get("checkIn")), checkOut: millis(participant.get("checkOut")) }
        : null;
      const change = rules.adjustment(
        rules.balance(ledger.docs.map((doc) => doc.data())),
        attendance,
        event.exists ? event.data() : null,
        invalid.exists ? invalid.get("reason") : null);
      if (!change) return;

      tx.create(db.collection("pointLedger").doc(`${id}_${ledger.size + 1}`), {
        uid, eventId, participationId: id, ...change, at: FieldValue.serverTimestamp(),
      });
      tx.update(userRef, {
        scpd_points: FieldValue.increment(change.points),
        total_events: FieldValue.increment(change.events),
      });
    });
  }

  const awardPoints = onDocumentWritten({ document: "participants/{participationId}", region: DATABASE_REGION }, async (event) => {
    const data = (event.data.after.exists ? event.data.after : event.data.before).data();
    if (data && data.eventId && data.uid) await settle(data.eventId, data.uid);
  });

  async function userNames(uids) {
    const names = new Map();
    for (const uid of new Set(uids)) {
      const user = await db.collection("users").doc(uid).get();
      names.set(uid, {
        name: user.get("name") || "-",
        studentId: String(user.get("student_id") || "-"),
      });
    }
    return names;
  }

  const getEventAttendance = onCall({ region }, async (request) => {
    await requireAdmin(request);
    const eventId = checkId(request.data && request.data.eventId, "event");
    const [participants, ledger, invalid] = await Promise.all([
      db.collection("participants").where("eventId", "==", eventId).get(),
      db.collection("pointLedger").where("eventId", "==", eventId).get(),
      db.collection("invalidations").where("eventId", "==", eventId).get(),
    ]);
    const attended = participants.docs.filter((doc) => doc.get("checkIn"));
    const names = await userNames(attended.map((doc) => doc.get("uid")));
    const reasons = new Map(invalid.docs.map((doc) => [doc.get("uid"), doc.get("reason")]));

    const records = attended.map((doc) => {
      const uid = doc.get("uid");
      const mine = ledger.docs.filter((entry) => entry.get("uid") === uid).map((entry) => entry.data());
      return {
        uid,
        ...names.get(uid),
        checkIn: millis(doc.get("checkIn")),
        checkOut: millis(doc.get("checkOut")),
        points: rules.balance(mine).points,
        flags: doc.get("flags") || [],
        invalidReason: reasons.get(uid) || null,
      };
    });
    records.sort((a, b) => a.name.localeCompare(b.name));
    return { records };
  });

  const invalidateAttendance = onCall({ region }, async (request) => {
    const admin = await requireAdmin(request);
    const eventId = checkId(request.data && request.data.eventId, "event");
    const uid = checkId(request.data && request.data.uid, "student");
    const reason = String((request.data && request.data.reason) || "").trim();
    if (!reason || reason.length > MAXIMUM_REASON_LENGTH) {
      throw new HttpsError("invalid-argument", `Enter a reason of up to ${MAXIMUM_REASON_LENGTH} characters`);
    }
    const id = `${eventId}_${uid}`;
    const participantRef = db.collection("participants").doc(id);
    await db.runTransaction(async (tx) => {
      const participant = await tx.get(participantRef);
      if (!participant.exists) throw new HttpsError("not-found", "This student did not attend the event");
      tx.set(db.collection("invalidations").doc(id), {
        uid, eventId, reason, by: admin, at: FieldValue.serverTimestamp(),
      });
      // Only so the student can see why; the invalidations collection is what counts
      tx.update(participantRef, { invalidReason: reason });
    });
    await settle(eventId, uid);
    return { ok: true };
  });

  return { awardPoints, getEventAttendance, invalidateAttendance };
};
