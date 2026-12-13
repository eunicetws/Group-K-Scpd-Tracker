package com.example.myapplication.events.properties

import org.junit.Assert.assertEquals
import org.junit.Test

class EventDatesTest {

    @Test
    fun sessions_giveTheEarliestStartAndTheLatestEnd() {
        val sessions = listOf(EventSession(500L, 600L), EventSession(100L, 200L))
        val event = Event(startTime = 1L, endTime = 2L, sessions = sessions).withSessionDates()
        assertEquals(100L, event.startTime)
        assertEquals(600L, event.endTime)
    }

    @Test
    fun oneSession_replacesTheStartAndEndTime() {
        val event = Event(startTime = 1L, endTime = 2L, sessions = listOf(EventSession(500L, 600L))).withSessionDates()
        assertEquals(500L, event.startTime)
        assertEquals(600L, event.endTime)
    }

    @Test
    fun withoutSessions_theStartAndEndTimeStay() {
        val event = Event(startTime = 1L, endTime = 2L)
        assertEquals(event, event.withSessionDates())
    }
}
