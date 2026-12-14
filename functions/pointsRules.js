/**
Rules for s-CPD points, with no database code so they can be tested (see
pointsRules.test.js).

Points are never stored as a number someone sets. Every change is one entry in the append-only pointLedger, and a
student's total moves by the same amount.
*/

const DEFAULT_MINIMUM_MINUTES = 20;
// The minimum stay the club set on the event, 20 minutes if it set none
function minimumMinutes(event) {
  const minutes = event && event.minimumMinutes;
  return Number.isInteger(minutes) && minutes > 0 ? minutes : DEFAULT_MINIMUM_MINUTES;
}

// A student who checked out before the minimum stay may check in again, with a later scan
function canCheckInAgain(checkIn, checkOut, time, minutes) {
  return !!checkIn && !!checkOut && checkOut - checkIn < minutes * 60000 && time > checkOut;
}

// What a student has already been given for one event: the sum of its ledger entries
function balance(entries) {
  return entries.reduce(
    (sum, entry) => ({ points: sum.points + entry.points, events: sum.events + entry.events }),
    { points: 0, events: 0 });
}

/**
Works out the ledger entry needed to bring a student's points for one event up to date.

- current: balance() of the entries so far
- attendance: { checkIn, checkOut } in milliseconds or null, or null if the student was removed from the event
- event: { status, pointsRequested, minimumMinutes }, or null if the event is gone
- invalidReason: why an admin invalidated the record, or null
- returns { points, events, reason }, or null if nothing changes
*/
function adjustment(current, attendance, event, invalidReason) {
  if (!event) return null;
  // Points are only given for approved events. A later change of status takes nothing back
  if (event.status !== "APPROVED" && current.events === 0) return null;

  let refused = null;
  if (invalidReason) refused = `Invalidated: ${invalidReason}`;
  else if (!attendance) refused = "Removed from the event";
  else if (!attendance.checkIn || !attendance.checkOut) refused = "No check in and check out";
  else if (attendance.checkOut - attendance.checkIn < minimumMinutes(event) * 60000) {
    refused = `Stayed less than ${minimumMinutes(event)} minutes`;
  }

  const points = (refused ? 0 : event.pointsRequested || 0) - current.points;
  const events = (refused ? 0 : 1) - current.events;
  if (points === 0 && events === 0) return null;
  return { points, events, reason: refused || "Attendance verified" };
}

module.exports = {
  DEFAULT_MINIMUM_MINUTES, minimumMinutes, balance, adjustment, canCheckInAgain,
};
