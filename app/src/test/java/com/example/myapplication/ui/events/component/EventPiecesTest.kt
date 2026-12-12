package com.example.myapplication.ui.events.component

import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.EventSession
import com.example.myapplication.ui.theme.Red
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EventPiecesTest {

    // labelText

    @Test
    fun labelText_notRequired_addsAColonOnly() {
        val text = labelText("Venue", false)

        assertEquals("Venue:", text.text)
        assertTrue(text.spanStyles.isEmpty())
    }

    @Test
    fun labelText_required_addsARedStar() {
        val text = labelText("Venue", true)

        assertTrue(text.text.startsWith("Venue:"))
        assertTrue(text.text.endsWith("*"))
        assertEquals(Red, text.spanStyles.single().item.color)
    }

    // eventSessions

    @Test
    fun eventSessions_noListOfDates_usesTheStartAndEnd() {
        val event = Event(id = "1", startTime = 1_000L, endTime = 2_000L)

        assertEquals(listOf(EventSession(1_000L, 2_000L)), eventSessions(event))
    }

    @Test
    fun eventSessions_withAListOfDates_usesTheList() {
        val dates = listOf(EventSession(1_000L, 2_000L), EventSession(3_000L, 4_000L))
        val event = Event(id = "1", startTime = 1_000L, endTime = 4_000L, sessions = dates)

        assertEquals(dates, eventSessions(event))
    }
}
