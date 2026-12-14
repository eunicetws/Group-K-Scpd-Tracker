/**
Attendance rules with no database code, so they can be tested (see attendanceRules.test.js).
The QR code algorithm and the signed text MUST match AttendanceToken.kt and CheckInRecord.kt.

- code = first 8 bytes of HMAC-SHA256(secret, "<eventId>|<IN or OUT>|<slot>"), each byte % 32 picks a letter
- slot = floor(time / 7000), the QR shows one slot at a time
- attendance opens 1 hour before the event starts and closes 24 hours after it ends
*/

const crypto = require("crypto");

const SLOT_MILLIS = 7000;
const CODE_LENGTH = 8;
const ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
const PURPOSES = ["IN", "OUT"];
// A typed code is the start of the QR's code, and can be entered for a while after the QR has changed
const TYPED_LENGTH = 6;
const TYPED_GRACE_MILLIS = 20000;

const OPEN_BEFORE_MILLIS = 60 * 60 * 1000;
const CLOSE_AFTER_MILLIS = 24 * 60 * 60 * 1000;

// An event's QR secret is deleted this long after the event ends
const KEY_KEEP_MONTHS = 4;

// Time allowed for the fingerprint prompt after the QR's slot, the same as the app
const BIOMETRIC_GRACE_MILLIS = 8000;
// The phone and server clocks, and the time the upload takes
const CLOCK_SKEW_MILLIS = 2000;
const NETWORK_ALLOWANCE_MILLIS = 15000;

function codeFor(secret, eventId, purpose, slot) {
  const hash = crypto.createHmac("sha256", Buffer.from(secret, "utf8"))
    .update(`${eventId}|${purpose}|${slot}`, "utf8")
    .digest();
  let code = "";
  for (let i = 0; i < CODE_LENGTH; i++) {
    code += ALPHABET[hash[i] % ALPHABET.length];
  }
  return code;
}

function isCodeValid(secret, eventId, purpose, slot, code) {
  const given = Buffer.from(String(code));
  const full = codeFor(secret, eventId, purpose, slot);
  const expected = Buffer.from(given.length === TYPED_LENGTH ? full.slice(0, TYPED_LENGTH) : full);
  return expected.length === given.length && crypto.timingSafeEqual(expected, given);
}

// A typed code carries no slot: finds which recent check in or check out it was, or null
function findTypedCode(secret, eventId, code, now) {
  if (String(code).length !== TYPED_LENGTH) return null;
  const newest = Math.floor((now + CLOCK_SKEW_MILLIS) / SLOT_MILLIS);
  const oldest = Math.floor((now - TYPED_GRACE_MILLIS) / SLOT_MILLIS) - 1;
  for (let slot = newest; slot >= oldest; slot--) {
    if (now > (slot + 1) * SLOT_MILLIS + TYPED_GRACE_MILLIS) continue;
    for (const purpose of PURPOSES) {
      if (isCodeValid(secret, eventId, purpose, slot, code)) return { purpose, slot };
    }
  }
  return null;
}

// With sessions: the earliest start and latest end. Without any: the event's start and end time
function eventDates(event) {
  const sessions = event.sessions || [];
  if (sessions.length === 0) return { startTime: event.startTime, endTime: event.endTime };
  return {
    startTime: Math.min(...sessions.map((s) => s.startTime)),
    endTime: Math.max(...sessions.map((s) => s.endTime)),
  };
}

// "NOT_STARTED", "OPEN" or "ENDED"
function phase(time, startTime, endTime) {
  if (time < startTime - OPEN_BEFORE_MILLIS) return "NOT_STARTED";
  if (time > endTime + CLOSE_AFTER_MILLIS) return "ENDED";
  return "OPEN";
}

// True once the event ended more than 4 months before now
function isKeyExpired(endTime, now) {
  const limit = new Date(now);
  limit.setUTCMonth(limit.getUTCMonth() - KEY_KEEP_MONTHS);
  return endTime < limit.getTime();
}

// The text the phone signs. Every field is part of the signature, so none can be edited afterwards
function signedMessage(uid, r) {
  return ["SCPD1", uid, r.eventId, r.purpose, r.slot, r.code, r.nonce, r.scanWall, r.scanElapsed, r.bootCount]
    .join("|");
}

// Checks the fields are the right kind before anything else looks at them
function isWellFormed(r) {
  const text = (v) => typeof v === "string" && v.length > 0 && v.length <= 200 && !v.includes("|") && !v.includes("/");
  const whole = (v) => Number.isSafeInteger(v) && v >= 0;
  return !!r && text(r.eventId) && PURPOSES.includes(r.purpose) && whole(r.slot) && text(r.code) &&
    typeof r.nonce === "string" && /^[0-9]{8}$/.test(r.nonce) && whole(r.scanWall) && whole(r.scanElapsed) &&
    whole(r.bootCount) && typeof r.signature === "string" && r.signature.length > 0 && r.signature.length < 500;
}

// publicKey is base64 of the DER (SubjectPublicKeyInfo) that Android gives
function verifySignature(publicKey, message, signature) {
  try {
    const key = crypto.createPublicKey({ key: Buffer.from(publicKey, "base64"), format: "der", type: "spki" });
    return crypto.verify("sha256", Buffer.from(message, "utf8"), key, Buffer.from(signature, "base64"));
  } catch (e) {
    return false;
  }
}

/**
When was the scan really made, and does that match the QR?

The phone's clock is not trusted. The phone also sends its "time since switched on" at the scan and at the upload,
which changing the clock does not affect. Server time minus the difference is when the scan happened.

Returns { time, flag, ok }:
- ok false: the scan was not made while that QR was on screen, for example a photo scanned later
- flag "PHONE_RESTARTED": the phone was restarted, so it cannot be checked and the committee should look
*/
function judgeScanTime({ now, slot, scanElapsed, elapsedNow, bootCount, bootCountNow }) {
  const slotStart = slot * SLOT_MILLIS;
  const slotEnd = slotStart + SLOT_MILLIS;
  const sameBoot = bootCount === bootCountNow && Number.isSafeInteger(elapsedNow) && elapsedNow >= scanElapsed;
  if (!sameBoot) {
    // The QR's own time is used, it can not be in the future
    return { time: slotStart, flag: "PHONE_RESTARTED", ok: slotStart <= now + CLOCK_SKEW_MILLIS };
  }
  const time = now - (elapsedNow - scanElapsed);
  const ok = time >= slotStart - CLOCK_SKEW_MILLIS - NETWORK_ALLOWANCE_MILLIS &&
    time <= slotEnd + BIOMETRIC_GRACE_MILLIS + NETWORK_ALLOWANCE_MILLIS;
  return { time: Math.min(Math.max(time, slotStart), now), flag: null, ok };
}

module.exports = {
  SLOT_MILLIS, CODE_LENGTH, PURPOSES, OPEN_BEFORE_MILLIS, CLOSE_AFTER_MILLIS,
  TYPED_LENGTH, ALPHABET, codeFor, isCodeValid, findTypedCode, eventDates, phase, isKeyExpired, signedMessage, isWellFormed, verifySignature, judgeScanTime,
};
