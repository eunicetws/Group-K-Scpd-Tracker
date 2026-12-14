/**
Session
- SESSION id
    - long-lived (60 days)
    - Stored on the server and refresh every 7 day ends after 60 days
    - Silently rotated every 7 day
    - Idle for more than 60 days, session no longer saves
    - store as sessions/{sha256(id)}
- ACCESS token
    - short-lived (30 min)
    - kept in memory only
    - Store as accessTokens/{sha256(token)}.
    - only hashes are stored, so a leaked database can't be used to log in.
*/

const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const { onDocumentWritten } = require("firebase-functions/v2/firestore");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore, FieldValue, Timestamp } = require("firebase-admin/firestore");
const crypto = require("crypto");

initializeApp();
const db = getFirestore();

// Must match REGION in SessionApi.kt
const REGION = "us-central1";
const DAY_MS = 24 * 60 * 60 * 1000;
const SESSION_DAYS = 60; // inactivity limit
const ROTATE_AFTER_DAYS = 7; // swap for a new session id when older than this
const ROTATE_GRACE_MS = 10 * 60 * 1000; // old id keeps working briefly
const ACCESS_TOKEN_MS = 30 * 60 * 1000; // 30 minutes
const ROLES = ["STUDENT", "COMMITTEE"];

const hashId = (value) => crypto.createHash("sha256").update(value).digest("hex");
const newSecret = () => crypto.randomBytes(32).toString("base64url");

function requireAuth(request) {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Sign in first");
  }
  return request.auth.uid;
}

// Committee must have a COMMITTEE membership for the club, and the club must be active.
// With no clubId, uses the user's first committee club. Returns the club id.
async function checkCommittee(uid, clubId) {
  let chosenClubId = clubId;

  if (typeof chosenClubId !== "string" || chosenClubId.length === 0) {
    const committee = await db.collection("memberships")
      .where("uid", "==", uid)
      .where("role", "==", "COMMITTEE")
      .get();
    if (committee.empty) {
      throw new HttpsError("permission-denied", "You are not a committee of any club");
    }

    // Takes the first club that is active. The club id is the clubId field, or, if that is missing,
    // the start of the document id (clubId_uid_COMMITTEE), the same as the app reads it.
    chosenClubId = null;
    const idEnding = "_" + uid + "_COMMITTEE";
    for (const doc of committee.docs) {
      let candidate = doc.get("clubId");
      if (typeof candidate !== "string" || candidate.trim().length === 0) {
        candidate = doc.id.endsWith(idEnding) ? doc.id.slice(0, doc.id.length - idEnding.length) : null;
      }
      if (typeof candidate !== "string" || candidate.length === 0) {
        continue;
      }
      const candidateClub = await db.collection("clubs").doc(candidate).get();
      if (candidateClub.exists && candidateClub.get("isActive") === true) {
        chosenClubId = candidate;
        break;
      }
    }
    if (chosenClubId === null) {
      throw new HttpsError("permission-denied", "You are not a committee of any active club");
    }
  }

  // The membership is found by its uid, clubId and role fields, not by its document id
  const membership = await db.collection("memberships")
    .where("uid", "==", uid)
    .where("clubId", "==", chosenClubId)
    .where("role", "==", "COMMITTEE")
    .limit(1)
    .get();
  if (membership.empty) {
    // The app also finds memberships by document id (clubId_uid_COMMITTEE) when the clubId field is
    // missing or different, so the server accepts the same ones, otherwise the club shows in the
    // picker but the switch is refused
    const byId = await db.collection("memberships").doc(chosenClubId + "_" + uid + "_COMMITTEE").get();
    if (!byId.exists) {
      throw new HttpsError("permission-denied", "You are not a committee of this club");
    }
  }

  const club = await db.collection("clubs").doc(chosenClubId).get();
  if (!club.exists || club.get("isActive") !== true) {
    throw new HttpsError("permission-denied", "This club is not active");
  }
  return chosenClubId;
}

// Writes a new session document and returns its (unhashed) id.
async function writeSession(uid, role, clubId) {
  const sessionId = newSecret();
  const expiresMs = Date.now() + SESSION_DAYS * DAY_MS;
  await db.collection("sessions").doc(hashId(sessionId)).set({
    uid,
    role,
    clubId,
    revoked: false,
    rotated: false,
    createdAt: FieldValue.serverTimestamp(),
    lastUsedAt: FieldValue.serverTimestamp(),
    expiresAt: Timestamp.fromMillis(expiresMs),
  });
  return sessionId;
}

// Loads a session and checks it belongs to the caller and is usable.
// Same error for every failure so callers learn nothing about why.
async function loadValidSession(uid, sessionId) {
  const invalid = new HttpsError("permission-denied", "Invalid session");

  if (typeof sessionId !== "string" || sessionId.length === 0) {
    throw new HttpsError("invalid-argument", "Missing session id");
  }

  const ref = db.collection("sessions").doc(hashId(sessionId));
  const snap = await ref.get();
  if (!snap.exists) {
    throw invalid;
  }

  const s = snap.data();
  if (s.uid !== uid) {
    throw invalid;
  }
  if (s.revoked === true) {
    throw invalid;
  }
  if (s.expiresAt.toMillis() < Date.now()) {
    throw invalid;
  }
  return { ref, s, invalid };
}

// Creates a short-lived access token for a user. Returns { accessToken, accessExpiresAt (ms) }.
async function issueAccessToken(uid, role, clubId) {
  const accessToken = newSecret();
  const expiresMs = Date.now() + ACCESS_TOKEN_MS;
  await db.collection("accessTokens").doc(hashId(accessToken)).set({
    uid,
    role,
    clubId,
    expiresAt: Timestamp.fromMillis(expiresMs),
  });
  return { accessToken, accessExpiresAt: expiresMs };
}

// For FUTURE functions: call this with the access token the phone sends.
// Returns { uid, role, clubId } or throws if the token is unknown or expired.
// eslint-disable-next-line no-unused-vars
async function verifyAccessToken(accessToken) {
  if (typeof accessToken !== "string" || accessToken.length === 0) {
    throw new HttpsError("unauthenticated", "Missing access token");
  }
  const snap = await db.collection("accessTokens").doc(hashId(accessToken)).get();
  if (!snap.exists || snap.get("expiresAt").toMillis() < Date.now()) {
    throw new HttpsError("unauthenticated", "Access token expired");
  }
  return { uid: snap.get("uid"), role: snap.get("role"), clubId: snap.get("clubId") };
}

// Creates a session for the signed-in user and returns its id (only time it is ever visible).
exports.createSession = onCall({ region: REGION }, async (request) => {
  const uid = requireAuth(request);
  const role = request.data && request.data.role;
  if (!ROLES.includes(role)) {
    throw new HttpsError("invalid-argument", "Invalid role");
  }

  let clubId = null;
  if (role === "COMMITTEE") {
    clubId = await checkCommittee(uid, request.data.clubId);
  }

  const sessionId = await writeSession(uid, role, clubId);
  return { sessionId, role, clubId };
});

// Checks the session id belongs to the caller, is not revoked or expired, and that committee
// members still belong to an active club. If the session is older than ROTATE_AFTER_DAYS it is
// swapped for a new one (returned as newSessionId) so the user never has to log in again.
exports.validateSession = onCall({ region: REGION }, async (request) => {
  const uid = requireAuth(request);
  const { ref, s, invalid } = await loadValidSession(uid, request.data && request.data.sessionId);

  let clubId = null;
  if (s.role === "COMMITTEE") {
    try {
      clubId = await checkCommittee(uid, s.clubId);
    } catch (e) {
      throw invalid; // removed from the club or club deactivated
    }
  }

  const ageMs = Date.now() - s.createdAt.toMillis();
  let newSessionId = null;
  if (ageMs >= ROTATE_AFTER_DAYS * DAY_MS && s.rotated !== true) {
    newSessionId = await writeSession(uid, s.role, clubId); // fresh 60-day inactivity window
    // Old id stays valid for a few minutes in case the phone never receives the reply
    await ref.update({
      rotated: true,
      lastUsedAt: FieldValue.serverTimestamp(),
      expiresAt: Timestamp.fromMillis(Math.min(s.expiresAt.toMillis(), Date.now() + ROTATE_GRACE_MS)),
    });
  } else {
    await ref.update({ lastUsedAt: FieldValue.serverTimestamp() });
  }

  return { role: s.role, clubId, newSessionId };
});

// Exchanges a valid session id for a fresh 30-minute access token.
exports.getAccessToken = onCall({ region: REGION }, async (request) => {
  const uid = requireAuth(request);
  const { s } = await loadValidSession(uid, request.data && request.data.sessionId);
  return issueAccessToken(uid, s.role, s.clubId);
});

// Marks the session as revoked. Safe to call twice or with an unknown id.
exports.revokeSession = onCall({ region: REGION }, async (request) => {
  const uid = requireAuth(request);
  const sessionId = request.data && request.data.sessionId;
  if (typeof sessionId !== "string" || sessionId.length === 0) {
    return { ok: true };
  }

  const ref = db.collection("sessions").doc(hashId(sessionId));
  const snap = await ref.get();
  if (snap.exists && snap.get("uid") === uid) {
    await ref.update({ revoked: true, expiresAt: Timestamp.now() });
  }
  return { ok: true };
});

// Points and invalidation (see points.js)
Object.assign(exports, require("./points")({
  onCall, onDocumentWritten, HttpsError, db, FieldValue, region: REGION,
}));

// Attendance: QR codes, phone registration and check in (see attendance.js)
Object.assign(exports, require("./attendance")({
  onCall, onSchedule, HttpsError, db, FieldValue, Timestamp, region: REGION, checkCommittee,
}));
