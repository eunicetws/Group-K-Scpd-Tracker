package com.example.myapplication.events

import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.EventRules
import com.example.myapplication.events.properties.EventStatus
import com.example.myapplication.events.properties.Participants
import com.example.myapplication.events.ParticipationManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ParticipationTest {

    private val minute = 60 * 1000L
    private val start = 1_000_000_000L
    private val end = start + 120 * minute
    private val event = Event(id = "event1", startTime = start, endTime = end, status = EventStatus.APPROVED)
    private val signedUp = Participants(uid = "user1", eventId = "event1", attended = false)
    private val attended = Participants(uid = "user1", eventId = "event1", attended = true)

    @Test
    fun participationId_isEventThenUser() {
        assertEquals("event1_user1", ParticipationManager.participationId("event1", "user1"))
    }

    @Test
    fun beforeEnd_isStillRegistered() {
        assertTrue(EventRules.isStillRegistered(signedUp, event, start))
        assertFalse(EventRules.didNotAttend(signedUp, event, start))
        assertFalse(EventRules.isPreviouslyJoined(signedUp, event, start))
    }

    @Test
    fun afterEnd_isNoLongerRegistered() {
        assertFalse(EventRules.isStillRegistered(signedUp, event, end))
    }

    @Test
    fun attendedAndEnded_isPreviouslyJoined() {
        assertTrue(EventRules.isPreviouslyJoined(attended, event, end))
        assertFalse(EventRules.didNotAttend(attended, event, end))
    }

    @Test
    fun notAttendedAndEnded_didNotAttend() {
        assertTrue(EventRules.didNotAttend(signedUp, event, end))
        assertFalse(EventRules.isPreviouslyJoined(signedUp, event, end))
    }

    @Test
    fun otherEventsParticipation_doesNotCount() {
        val other = Participants(uid = "user1", eventId = "event2", attended = true)
        assertFalse(EventRules.isStillRegistered(other, event, start))
        assertFalse(EventRules.isPreviouslyJoined(other, event, end))
    }

    @Test
    fun approvedAndNotEnded_isNotEnded() {
        assertTrue(EventRules.isNotEnded(event, start - 600 * minute))
        assertTrue(EventRules.isNotEnded(event, start))
        assertFalse(EventRules.isNotEnded(event, end))
    }

    @Test
    fun pendingEvent_isNotShownAsNotEnded() {
        assertFalse(EventRules.isNotEnded(event.copy(status = EventStatus.PENDING), start))
    }
}
