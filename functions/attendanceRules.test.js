// Run with: node --test
const test = require("node:test");
const assert = require("node:assert");
const crypto = require("crypto");
const rules = require("./attendanceRules");

const HOUR = 60 * 60 * 1000;

test("codes match the Kotlin implementation", () => {
  assert.strictEqual(rules.codeFor("test-secret", "event1", "IN", 100), "RFN2T85F");
  assert.strictEqual(rules.codeFor("test-secret", "event1", "OUT", 100), "GLGK82NH");
  assert.strictEqual(rules.codeFor("test-secret", "event1", "IN", 101), "RGM869R4");
  assert.ok(rules.isCodeValid("test-secret", "event1", "IN", 100, "RFN2T85F"));
  assert.ok(!rules.isCodeValid("test-secret", "event1", "IN", 101, "RFN2T85F"));
  assert.ok(!rules.isCodeValid("test-secret", "event1", "IN", 100, "SHORT"));
});

test("attendance opens 1 hour before the start and closes 24 hours after the end", () => {
  const start = 100 * HOUR, end = 103 * HOUR;
  assert.strictEqual(rules.phase(start - HOUR - 1, start, end), "NOT_STARTED");
  assert.strictEqual(rules.phase(start - HOUR, start, end), "OPEN");
  assert.strictEqual(rules.phase(end + 24 * HOUR, start, end), "OPEN");
  assert.strictEqual(rules.phase(end + 24 * HOUR + 1, start, end), "ENDED");
});

const scan = {
  eventId: "event1", purpose: "IN", slot: 100, code: "RFN2T85F", nonce: "12345678",
  scanWall: 700500, scanElapsed: 5000, bootCount: 3, signature: "x",
};

test("damaged records are refused", () => {
  assert.ok(rules.isWellFormed(scan));
  for (const change of [{ nonce: "123" }, { purpose: "UP" }, { eventId: "a/b" }, { slot: -1 }, { code: "a|b" }]) {
    assert.ok(!rules.isWellFormed({ ...scan, ...change }), JSON.stringify(change));
  }
});

test("a signature only fits the record and student it was made for", () => {
  const { publicKey, privateKey } = crypto.generateKeyPairSync("ec", { namedCurve: "P-256" });
  const spki = publicKey.export({ format: "der", type: "spki" }).toString("base64");
  const signature = crypto.sign("sha256", Buffer.from(rules.signedMessage("student1", scan)), privateKey).toString("base64");
  assert.ok(rules.verifySignature(spki, rules.signedMessage("student1", scan), signature));
  assert.ok(!rules.verifySignature(spki, rules.signedMessage("student2", scan), signature));
  assert.ok(!rules.verifySignature(spki, rules.signedMessage("student1", { ...scan, scanWall: 1 }), signature));
  assert.ok(!rules.verifySignature("not a key", "message", signature));
});

// Slot 100 is on screen from 700,000 to 707,000
const at = (overrides) => rules.judgeScanTime({
  now: 702000, slot: 100, scanElapsed: 5000, elapsedNow: 6000, bootCount: 3, bootCountNow: 3, ...overrides,
});

test("an online scan while the QR shows is accepted", () => {
  assert.deepStrictEqual(at({}), { time: 701000, flag: null, ok: true });
});

test("an offline scan uploaded a day later is accepted when the timer agrees", () => {
  const day = 24 * HOUR;
  assert.ok(at({ now: 701000 + day, elapsedNow: 5000 + day }).ok);
});

test("a photo of the QR scanned later is rejected, whatever the phone clock says", () => {
  assert.ok(!at({ now: 2 * HOUR, elapsedNow: 6000 }).ok);
});

test("after a restart the scan is flagged, and a future QR is rejected", () => {
  assert.strictEqual(at({ bootCountNow: 4 }).flag, "PHONE_RESTARTED");
  assert.ok(at({ bootCountNow: 4 }).ok);
  assert.ok(!at({ bootCountNow: 4, now: 1000 }).ok);
});

test("a typed code is the start of a recent QR code", () => {
  // Slot 100 is on screen from 700,000 to 707,000
  assert.ok(rules.isCodeValid("test-secret", "event1", "IN", 100, "RFN2T8"));
  assert.ok(!rules.isCodeValid("test-secret", "event1", "IN", 100, "RFN2T"));
  assert.deepStrictEqual(rules.findTypedCode("test-secret", "event1", "RFN2T8", 701000), { purpose: "IN", slot: 100 });
  assert.deepStrictEqual(rules.findTypedCode("test-secret", "event1", "GLGK82", 726000), { purpose: "OUT", slot: 100 });
  assert.strictEqual(rules.findTypedCode("test-secret", "event1", "RFN2T8", 728000), null);
  assert.strictEqual(rules.findTypedCode("test-secret", "event1", "RFN2T85F", 701000), null);
});

test("a QR secret is kept for 4 months after the event ends", () => {
  const now = Date.UTC(2026, 11, 13);
  assert.ok(!rules.isKeyExpired(Date.UTC(2026, 7, 13), now));
  assert.ok(rules.isKeyExpired(Date.UTC(2026, 7, 12), now));
});

test("an event runs from its earliest session to its latest", () => {
  const sessions = [{ startTime: 500, endTime: 600 }, { startTime: 100, endTime: 200 }];
  assert.deepStrictEqual(rules.eventDates({ startTime: 1, endTime: 2, sessions }), { startTime: 100, endTime: 600 });
  assert.deepStrictEqual(rules.eventDates({ startTime: 1, endTime: 2 }), { startTime: 1, endTime: 2 });
  const one = [{ startTime: 500, endTime: 600 }];
  assert.deepStrictEqual(rules.eventDates({ startTime: 1, endTime: 2, sessions: one }), { startTime: 500, endTime: 600 });
});
