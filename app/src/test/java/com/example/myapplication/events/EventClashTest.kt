package com.example.myapplication.events.properties

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EventClashTest {

    private val hour = 60 * 60 * 1000L

    private fun event(id: String, start: Long, end: Long, sessions: List<EventSession> = emptyList()) =
        Event(id = id, title = id, startTime = start, endTime = end, sessions = sessions)

    @Test
    fun overlappingTimes_clash() {
        assertTrue(EventClash.overlaps(event("a", 10 * hour, 12 * hour), event("b", 11 * hour, 13 * hour)))
    }

    @Test
    fun oneInsideTheOther_clashes() {
        assertTrue(EventClash.overlaps(event("a", 10 * hour, 14 * hour), event("b", 11 * hour, 12 * hour)))
    }

    @Test
    fun endingWhenTheOtherStarts_doesNotClash() {
        assertFalse(EventClash.overlaps(event("a", 10 * hour, 12 * hour), event("b", 12 * hour, 13 * hour)))
    }

    @Test
    fun separateTimes_doNotClash() {
        assertFalse(EventClash.overlaps(event("a", 10 * hour, 11 * hour), event("b", 15 * hour, 16 * hour)))
    }

    @Test
    fun gapBetweenSessions_isFree() {
        val sessions = listOf(EventSession(10 * hour, 11 * hour), EventSession(20 * hour, 21 * hour))
        val multi = event("multi", 10 * hour, 21 * hour, sessions)
        assertFalse(EventClash.overlaps(multi, event("b", 14 * hour, 15 * hour)))
        assertTrue(EventClash.overlaps(multi, event("c", 20 * hour + 1, 22 * hour)))
    }

    @Test
    fun findClash_returnsTheClashingEvent_orNull() {
        val wanted = event("wanted", 10 * hour, 12 * hour)
        val booked = listOf(event("far", 30 * hour, 31 * hour), event("near", 11 * hour, 13 * hour))
        assertEquals("near", EventClash.findClash(wanted, booked)?.id)
        assertNull(EventClash.findClash(wanted, listOf(event("far", 30 * hour, 31 * hour))))
    }

    @Test
    fun findClash_ignoresTheEventItself() {
        val wanted = event("same", 10 * hour, 12 * hour)
        assertNull(EventClash.findClash(wanted, listOf(wanted)))
    }
}