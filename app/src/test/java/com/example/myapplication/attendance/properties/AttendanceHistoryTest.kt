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
        val result = entries(listOf(participation("a", 100L, 200L)), emptyList(), day)
        assertEquals(HistoryStatus.SUCCESS, result.single().status)
    }

    @Test
    fun noCheckOutYet_isPendingUntilAttendanceCloses() {
        val checkedIn = listOf(participation("a", 100L))
        assertEquals(HistoryStatus.PENDING, entries(checkedIn, emptyList(), day).single().status)
        assertEquals(HistoryStatus.FAILED, entries(checkedIn, emptyList(), 3 * day).single().status)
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
