/*
 * What the Attendance History page shows for each event, worked out from the server's check in and check out times
 * and the scans still on the phone. No Firebase or Android in this file, so it can be unit tested.
 */
package com.example.myapplication.attendance.properties

import com.example.myapplication.events.properties.Participants

/**
 * How an event's attendance stands.
 *
 * PENDING - Waiting: a scan is still to be sent, or there is a check in and no check out yet.
 * SUCCESS - Checked in and checked out.
 * FAILED  - A scan was refused, or attendance closed without a check out.
 */
enum class HistoryStatus { PENDING, SUCCESS, FAILED }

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
     * @return The entries. An event only signed up for, never scanned, has none.
     */
    fun entries(
        participations: List<Participants>,
        scans: List<SavedScan>,
        endTimes: Map<String, Long>,
        now: Long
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

            when {
                participation?.isComplete == true -> HistoryEntry(eventId, HistoryStatus.SUCCESS, null, latest)
                waiting -> HistoryEntry(eventId, HistoryStatus.PENDING, null, latest)
                refused != null -> HistoryEntry(eventId, HistoryStatus.FAILED, refused.problem, latest)
                closed -> HistoryEntry(eventId, HistoryStatus.FAILED, "No check out was recorded", latest)
                else -> HistoryEntry(eventId, HistoryStatus.PENDING, null, latest)
            }
        }.sortedByDescending { it.time }
    }
}
