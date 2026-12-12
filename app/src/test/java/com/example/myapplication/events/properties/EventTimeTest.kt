package com.example.myapplication.events.properties

import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.EventRules
import com.example.myapplication.events.properties.EventStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EventTimeTest {

    private val minute = 60 * 1000L
    private val start = 1_000_000_000L
    private val end = start + 120 * minute
    private val event = Event(id = "1", startTime = start, endTime = end, status = EventStatus.APPROVED)

    // isApproved

    @Test
    fun approvedEvent_isApproved() {
        assertTrue(EventRules.isApproved(event.copy(status = EventStatus.APPROVED)))
    }

    @Test
    fun pendingRejectedOrCancelledEvent_isNotApproved() {
        assertFalse(EventRules.isApproved(event.copy(status = EventStatus.PENDING)))
        assertFalse(EventRules.isApproved(event.copy(status = EventStatus.REJECTED)))
        assertFalse(EventRules.isApproved(event.copy(status = EventStatus.CANCELLED)))
    }

    // upcoming, ongoing and previous

    @Test
    fun pendingEvent_isNotInAnySection() {
        val pending = event.copy(status = EventStatus.PENDING)
        assertFalse(EventRules.isUpcoming(pending, start - 60 * minute))
        assertFalse(EventRules.isOngoing(pending, start))
        assertFalse(EventRules.isPrevious(pending, end))
    }

    @Test
    fun hourBeforeStart_isUpcoming() {
        val now = start - 60 * minute
        assertTrue(EventRules.isUpcoming(event, now))
        assertFalse(EventRules.isOngoing(event, now))
        assertFalse(EventRules.isPrevious(event, now))
    }

    @Test
    fun thirtyOneMinutesBeforeStart_isStillUpcoming() {
        val now = start - 31 * minute
        assertTrue(EventRules.isUpcoming(event, now))
        assertFalse(EventRules.isOngoing(event, now))
    }

    @Test
    fun thirtyMinutesBeforeStart_isOngoing() {
        val now = start - 30 * minute
        assertTrue(EventRules.isOngoing(event, now))
        assertFalse(EventRules.isUpcoming(event, now))
    }

    @Test
    fun duringEvent_isOngoing() {
        val now = start + 60 * minute
        assertTrue(EventRules.isOngoing(event, now))
        assertFalse(EventRules.isUpcoming(event, now))
        assertFalse(EventRules.isPrevious(event, now))
    }

    @Test
    fun atEndTime_isPrevious() {
        assertTrue(EventRules.isPrevious(event, end))
        assertFalse(EventRules.isOngoing(event, end))
    }

    @Test
    fun afterEnd_isPrevious() {
        val now = end + 60 * minute
        assertTrue(EventRules.isPrevious(event, now))
        assertFalse(EventRules.isOngoing(event, now))
        assertFalse(EventRules.isUpcoming(event, now))
    }
}
