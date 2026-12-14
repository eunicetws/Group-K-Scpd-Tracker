/*
 * Attendance: when an event's attendance is open, and which code the QR shows from the codes the server sent.
 * No Firebase or Android in this file, so it can be unit tested. The server has the same window in
 * functions/attendanceRules.js.
 */
package com.example.myapplication.attendance.properties

/**
 * Where an event's attendance is.
 *
 * NOT_STARTED - More than 1 hour before the event starts.
 * OPEN        - From 1 hour before the start to 24 hours after the end.
 * ENDED       - More than 24 hours after the end. The committee can still add participants by hand.
 */
enum class AttendancePhase { NOT_STARTED, OPEN, ENDED }

/**
 * Codes the server sent for the QR, one for each 7 second slot.
 *
 * @property startSlot The slot of the first code.
 * @property checkIn The check in codes, one after another.
 * @property checkOut The check out codes, one after another.
 * @property clockOffset The server's time minus the phone's, so the QR follows the server's clock.
 */
data class CodeBatch(
    val startSlot: Long,
    val checkIn: String,
    val checkOut: String,
    val clockOffset: Long = 0L
) {
    /**
     * Gets the code of one slot.
     *
     * @param purpose Check in or check out.
     * @param slot The slot, see AttendanceToken.slotAt.
     * @return The code, or null if this batch does not have that slot.
     */
    fun codeFor(purpose: Purpose, slot: Long): String? {
        val codes = if (purpose == Purpose.IN) checkIn else checkOut
        val from = (slot - startSlot) * AttendanceToken.CODE_LENGTH
        if (slot < startSlot || from + AttendanceToken.CODE_LENGTH > codes.length) {
            return null
        }
        return codes.substring(from.toInt(), from.toInt() + AttendanceToken.CODE_LENGTH)
    }

    /** The slot after the last one in this batch. */
    val endSlot: Long
        get() = startSlot + checkIn.length / AttendanceToken.CODE_LENGTH
}

/**
 * The rules of attendance.
 *
 * @property OPEN_BEFORE_MILLIS How long before the start attendance opens, 1 hour.
 * @property CLOSE_AFTER_MILLIS How long after the end attendance closes, 24 hours.
 * @property KEEP_PENDING_MILLIS How long an unsent scan is kept trying, 90 days.
 */
object AttendanceRules {

    const val OPEN_BEFORE_MILLIS = 60 * 60 * 1000L
    const val CLOSE_AFTER_MILLIS = 24 * 60 * 60 * 1000L
    const val KEEP_PENDING_MILLIS = 90 * 24 * 60 * 60 * 1000L

    /**
     * Finds where an event's attendance is.
     *
     * @param now The time to check, in milliseconds.
     * @param startTime When the event starts.
     * @param endTime When the event ends.
     * @return The phase.
     */
    fun phase(now: Long, startTime: Long, endTime: Long): AttendancePhase {
        if (now < startTime - OPEN_BEFORE_MILLIS) {
            return AttendancePhase.NOT_STARTED
        }
        if (now > endTime + CLOSE_AFTER_MILLIS) {
            return AttendancePhase.ENDED
        }
        return AttendancePhase.OPEN
    }

    /**
     * Checks whether a scan would repeat one already made. An event is signed in once and out once, except that a
     * student who checked out before the minimum stay may check in again. The server applies the same rule.
     *
     * @param purpose Whether the new scan signs in or out.
     * @param checkIns The times already checked in, on the server or waiting on the phone, in milliseconds.
     * @param checkOuts The times already checked out, in milliseconds.
     * @param minimumMinutes The event's minimum stay.
     * @return True if the new scan should be refused.
     */
    fun alreadyScanned(purpose: Purpose, checkIns: List<Long>, checkOuts: List<Long>, minimumMinutes: Int): Boolean {
        val checkIn = checkIns.maxOrNull()
        // A check out from before the latest check in belongs to an earlier visit
        val checkOut = checkOuts.maxOrNull()?.takeIf { checkIn == null || it >= checkIn }
        if (purpose == Purpose.OUT) {
            return checkOut != null
        }
        if (checkIn == null) {
            return false
        }
        val leftTooEarly = checkOut != null && checkOut - checkIn < minimumMinutes * 60_000L
        return !leftTooEarly
    }

    /**
     * Gets the caption for a phase in which the QR is not shown.
     *
     * @param phase The phase.
     * @return "Event has not started" or "Event has ended", or an empty text while open.
     */
    fun caption(phase: AttendancePhase): String {
        if (phase == AttendancePhase.NOT_STARTED) {
            return "Event has not started"
        }
        if (phase == AttendancePhase.ENDED) {
            return "Event has ended"
        }
        return ""
    }
}
