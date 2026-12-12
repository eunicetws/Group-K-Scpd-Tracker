package com.example.myapplication.notifications.properties

import com.example.myapplication.events.properties.Event
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderRulesTest {

    private val minute = 60 * 1000L
    private val start = 1_000_000_000L
    private val event = Event(id = "event1", title = "Music Festival", startTime = start, endTime = start + 120 * minute)

    //  messages 

    @Test
    fun messages_haveTheRightWording() {
        assertEquals("Music Festival starts in 30 min", ReminderRules.startsSoonMessage("Music Festival"))
        assertEquals("Music Festival starts now", ReminderRules.startsNowMessage("Music Festival"))
        assertEquals("Error: This event is full", ReminderRules.errorMessage("This event is full"))
    }

    @Test
    fun errorMessage_isError() {
        assertTrue(ReminderRules.isError(ReminderRules.errorMessage("This event is full")))
        assertFalse(ReminderRules.isError(ReminderRules.startsNowMessage("Music Festival")))
    }

    // reminders 

    @Test
    fun twoHoursBefore_hasBothReminders() {
        val reminders = ReminderRules.reminders(event, start - 120 * minute)
        assertEquals(2, reminders.size)
        assertEquals(start - 30 * minute, reminders[0].atMillis)
        assertEquals("Music Festival starts in 30 min", reminders[0].message)
        assertEquals(start, reminders[1].atMillis)
        assertEquals("Music Festival starts now", reminders[1].message)
    }

    @Test
    fun tenMinutesBefore_onlyStartsNow() {
        val reminders = ReminderRules.reminders(event, start - 10 * minute)
        assertEquals(1, reminders.size)
        assertEquals("Music Festival starts now", reminders[0].message)
    }

    @Test
    fun afterStart_noReminders() {
        assertTrue(ReminderRules.reminders(event, start + minute).isEmpty())
    }

    @Test
    fun reminderKeys_areDifferentPerEvent() {
        val reminders = ReminderRules.reminders(event, start - 120 * minute)
        assertEquals("event1_soon", reminders[0].key)
        assertEquals("event1_now", reminders[1].key)
    }
}
