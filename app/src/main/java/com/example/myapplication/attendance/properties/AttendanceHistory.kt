/*
 * What the Attendance History page shows for each event, worked out from the server's check in and check out times
 * and the scans still on the phone. No Firebase or Android in this file, so it can be unit tested.
 */
package com.example.myapplication.attendance.properties

import com.example.myapplication.events.properties.EventRules
import com.example.myapplication.events.properties.Participants

/**
 * How an event's attendance stands.
 *
 * PENDING    - Waiting: a scan is still to be sent, or there is a check in and no check out yet.
 * SUCCESS    - Checked in and checked out after staying long enough.
 * INCOMPLETE - Attendance closed without a check out, or the stay was shorter than the club's minimum.
 * FAILED     - A scan was refused, or an admin invalidated the attendance.
 */
enum class HistoryStatus { PENDING, SUCCESS, INCOMPLETE, FAILED }

/**
 * One event on the Attendance History page.
 *
 * @property eventId Id of the event.
 * @property status How it stands.
 * @property reason Why it failed, or null.
 * @property time The latest scan, check in or check out, in milliseconds.
 */
data class HistoryEntry(val eventId: String, val status: HistoryStatus, val reason: String?, val time: Long)

/**
 * The rules of the Attendance History page.
 */
object AttendanceHistory {

    /**
     * Works out one entry for every event the user tried to attend, newest first.
     *
     * @param participations The user's sign-ups, with their check in and check out times.
     * @param scans The scans on the phone that are waiting or were refused.
     * @param endTimes When each event ends, by its id, where known.
     * @param now The current time, in milliseconds.
     * @param minimumMinutes How long each event needs a student to stay, by its id, where known.
     * @return The entries. An event only signed up for, never scanned, has none.
     */
    fun entries(
        participations: List<Participants>,
        scans: List<SavedScan>,
        endTimes: Map<String, Long>,
        now: Long,
        minimumMinutes: Map<String, Int> = emptyMap()
    ): List<HistoryEntry> {
        val attended = participations.filter { it.checkIn != null }.associateBy { it.eventId }
        val byEvent = scans.groupBy { it.record.eventId }
        return (attended.keys + byEvent.keys).map { eventId ->
            val participation = attended[eventId]
            val mine = byEvent[eventId] ?: emptyList()
            val recorded = listOfNotNull(participation?.checkIn?.time, participation?.checkOut?.time)
            val latest = (recorded + mine.map { it.scanWall }).maxOrNull() ?: 0L
            val waiting = mine.any { it.problem == null }
            // A refusal from before a later successful scan no longer matters
            val refused = mine.filter { it.problem != null && it.scanWall > (recorded.maxOrNull() ?: 0L) }
                .maxByOrNull { it.scanWall }
            val end = endTimes[eventId]
            val closed = end != null && now > end + AttendanceRules.CLOSE_AFTER_MILLIS

            val minimum = minimumMinutes[eventId] ?: EventRules.DEFAULT_MINIMUM_MINUTES
            val checkIn = participation?.checkIn?.time
            val checkOut = participation?.checkOut?.time
            val tooShort = checkIn != null && checkOut != null && checkOut - checkIn < minimum * 60_000L
            val invalidReason = participation?.invalidReason

            when {
                invalidReason != null ->
                    HistoryEntry(eventId, HistoryStatus.FAILED, "Invalidated: $invalidReason", latest)
                tooShort -> HistoryEntry(eventId, HistoryStatus.INCOMPLETE, "Stayed less than $minimum minutes", latest)
                participation?.isComplete == true -> HistoryEntry(eventId, HistoryStatus.SUCCESS, null, latest)
                waiting -> HistoryEntry(eventId, HistoryStatus.PENDING, null, latest)
                refused != null -> HistoryEntry(eventId, HistoryStatus.FAILED, refused.problem, latest)
                closed -> HistoryEntry(eventId, HistoryStatus.INCOMPLETE, "No check out was recorded", latest)
                else -> HistoryEntry(eventId, HistoryStatus.PENDING, null, latest)
            }
        }.sortedByDescending { it.time }
    }
}
