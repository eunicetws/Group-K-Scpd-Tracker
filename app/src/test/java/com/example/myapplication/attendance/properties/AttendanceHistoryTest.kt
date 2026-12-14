package com.example.myapplication.attendance.properties

import com.example.myapplication.events.properties.Participants
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Test

class AttendanceHistoryTest {

    private val day = 24 * 60 * 60 * 1000L

    private fun participation(eventId: String, checkIn: Long?, checkOut: Long? = null) = Participants(
        uid = "user1", eventId = eventId, checkIn = checkIn?.let { Date(it) }, checkOut = checkOut?.let { Date(it) }
    )

    private fun scan(eventId: String, wall: Long, problem: String? = null) = SavedScan(
        CheckInRecord("user1", eventId, Purpose.IN, 1L, "ABCDEFGH", "12345678"),
        scanWall = wall, scanElapsed = 0L, bootCount = 1, signature = "x", problem = problem
    )

    private fun entries(participations: List<Participants>, scans: List<SavedScan>, now: Long) =
        AttendanceHistory.entries(participations, scans, mapOf("a" to day, "b" to day), now)

    // status

    @Test
    fun checkedInAndOut_isSuccess() {
        val result = entries(listOf(participation("a", 100L, 100L + 30 * 60_000L)), emptyList(), day)
        assertEquals(HistoryStatus.SUCCESS, result.single().status)
    }

    @Test
    fun noCheckOutYet_isPendingUntilAttendanceCloses() {
        val checkedIn = listOf(participation("a", 100L))
        assertEquals(HistoryStatus.PENDING, entries(checkedIn, emptyList(), day).single().status)
        assertEquals(HistoryStatus.INCOMPLETE, entries(checkedIn, emptyList(), 3 * day).single().status)
    }

    @Test
    fun stayShorterThanTheMinimum_isIncomplete() {
        val participations = listOf(Participants("u1", "a", checkIn = Date(0L), checkOut = Date(19 * 60_000L)))
        val short = AttendanceHistory.entries(participations, emptyList(), emptyMap(), day).single()
        assertEquals(HistoryStatus.INCOMPLETE, short.status)
        assertEquals("Stayed less than 20 minutes", short.reason)

        // The club can ask for less
        val allowed = AttendanceHistory
            .entries(participations, emptyList(), emptyMap(), day, mapOf("a" to 10)).single()
        assertEquals(HistoryStatus.SUCCESS, allowed.status)
    }

    @Test
    fun invalidatedAttendance_isFailedWithTheReason() {
        val participations = listOf(
            Participants("u1", "a", checkIn = Date(0L), checkOut = Date(60 * 60_000L), invalidReason = "Left early")
        )
        val entry = AttendanceHistory.entries(participations, emptyList(), emptyMap(), day).single()
        assertEquals(HistoryStatus.FAILED, entry.status)
        assertEquals("Invalidated: Left early", entry.reason)
    }

    @Test
    fun waitingScan_isPending() {
        assertEquals(HistoryStatus.PENDING, entries(emptyList(), listOf(scan("a", 100L)), day).single().status)
    }

    @Test
    fun refusedScan_isFailedWithItsReason() {
        val result = entries(emptyList(), listOf(scan("a", 100L, "Event has ended")), day).single()
        assertEquals(HistoryStatus.FAILED, result.status)
        assertEquals("Event has ended", result.reason)
    }

    @Test
    fun refusalBeforeASuccessfulCheckIn_doesNotCount() {
        val result = entries(listOf(participation("a", 200L)), listOf(scan("a", 100L, "Refused")), day)
        assertEquals(HistoryStatus.PENDING, result.single().status)
    }

    // list

    @Test
    fun signedUpOnly_isNotListed_andNewestIsFirst() {
        val participations = listOf(participation("a", 100L, 200L), participation("c", null))
        val result = entries(participations, listOf(scan("b", 500L)), day)
        assertEquals(listOf("b", "a"), result.map { it.eventId })
    }
}
