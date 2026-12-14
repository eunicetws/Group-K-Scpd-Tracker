// Run with: node --test
const test = require("node:test");
const assert = require("node:assert");
const rules = require("./pointsRules");

const MINUTE = 60 * 1000;
const event = { status: "APPROVED", pointsRequested: 5 };
const nothing = { points: 0, events: 0 };
const credited = { points: 5, events: 1 };
const stayed = (minutes) => ({ checkIn: 1000, checkOut: 1000 + minutes * MINUTE });

test("points are given after the minimum stay, 20 minutes by default", () => {
  assert.deepStrictEqual(rules.adjustment(nothing, stayed(20), event, null),
    { points: 5, events: 1, reason: "Attendance verified" });
  assert.strictEqual(rules.adjustment(nothing, stayed(19), event, null), null);
});

test("the club's own minimum is used", () => {
  assert.strictEqual(rules.adjustment(nothing, stayed(30), { ...event, minimumMinutes: 60 }, null), null);
  assert.ok(rules.adjustment(nothing, stayed(5), { ...event, minimumMinutes: 5 }, null));
});

test("a missing check out gives nothing", () => {
  assert.strictEqual(rules.adjustment(nothing, { checkIn: 1000, checkOut: null }, event, null), null);
});

test("points are given only once", () => {
  assert.strictEqual(rules.adjustment(credited, stayed(60), event, null), null);
});

test("an invalidated record is reversed with the reason", () => {
  assert.deepStrictEqual(rules.adjustment(credited, stayed(60), event, "Left early"),
    { points: -5, events: -1, reason: "Invalidated: Left early" });
  assert.strictEqual(rules.adjustment(nothing, stayed(60), event, "Left early"), null);
});

test("a shortened or removed record is reversed", () => {
  assert.strictEqual(rules.adjustment(credited, stayed(10), event, null).points, -5);
  assert.strictEqual(rules.adjustment(credited, null, event, null).events, -1);
});

test("only approved events give points", () => {
  assert.strictEqual(rules.adjustment(nothing, stayed(60), { ...event, status: "CANCELLED" }, null), null);
  assert.strictEqual(rules.adjustment(credited, stayed(60), { ...event, status: "CANCELLED" }, null), null);
});

test("the balance is the sum of the ledger entries", () => {
  assert.deepStrictEqual(rules.balance([credited, { points: -5, events: -1 }]), nothing);
});

test("a student who left too early can check in again", () => {
  const checkIn = 1000;
  assert.ok(rules.canCheckInAgain(checkIn, checkIn + 10 * MINUTE, checkIn + 15 * MINUTE, 20));
  assert.ok(!rules.canCheckInAgain(checkIn, checkIn + 20 * MINUTE, checkIn + 25 * MINUTE, 20));
  assert.ok(!rules.canCheckInAgain(checkIn, null, checkIn + 15 * MINUTE, 20));
  // An older scan arriving late does not replace the visit
  assert.ok(!rules.canCheckInAgain(checkIn, checkIn + 10 * MINUTE, checkIn + 5 * MINUTE, 20));
});
