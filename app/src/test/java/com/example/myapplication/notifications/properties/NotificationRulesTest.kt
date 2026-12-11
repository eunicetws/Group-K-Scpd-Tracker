package com.example.myapplication.notifications.properties

import java.util.Date
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationRulesTest {

    private val hour = 60 * 60 * 1000L

    // A fixed time zone, so the tests give the same answer on every computer
    private val utc = TimeZone.getTimeZone("UTC")

    // ---------- newestFirst ----------

    @Test
    fun newestFirst_putsTheNewestFirst() {
        val oldest = AppNotification("1", "Oldest", Date(1 * hour))
        val middle = AppNotification("2", "Middle", Date(2 * hour))
        val newest = AppNotification("3", "Newest", Date(3 * hour))

        val sorted = NotificationRules.newestFirst(listOf(middle, oldest, newest))

        assertEquals(listOf("3", "2", "1"), sorted.map { notification -> notification.id })
    }

    @Test
    fun newestFirst_aNotificationWithoutATimeGoesLast() {
        val saved = AppNotification("1", "Saved", Date(1 * hour))
        val notSavedYet = AppNotification("2", "Not saved yet", null)

        val sorted = NotificationRules.newestFirst(listOf(notSavedYet, saved))

        assertEquals(listOf("1", "2"), sorted.map { notification -> notification.id })
    }

    @Test
    fun newestFirst_noNotifications_isEmpty() {
        assertTrue(NotificationRules.newestFirst(emptyList()).isEmpty())
    }

    // ---------- timeText ----------

    @Test
    fun timeText_afternoon_showsPm() {
        // 15:30 in UTC
        val time = Date(15 * hour + 30 * 60 * 1000L)
        assertEquals("3.30pm", NotificationRules.timeText(time, utc))
    }

    @Test
    fun timeText_morning_showsAm() {
        // 09:05 in UTC
        val time = Date(9 * hour + 5 * 60 * 1000L)
        assertEquals("9.05am", NotificationRules.timeText(time, utc))
    }

    @Test
    fun timeText_noon_showsTwelvePm() {
        assertEquals("12.00pm", NotificationRules.timeText(Date(12 * hour), utc))
    }

    @Test
    fun timeText_midnight_showsTwelveAm() {
        assertEquals("12.00am", NotificationRules.timeText(Date(0L), utc))
    }

    @Test
    fun timeText_noTimeYet_isEmpty() {
        assertEquals("", NotificationRules.timeText(null, utc))
    }
}
