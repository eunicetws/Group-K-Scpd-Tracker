package com.example.myapplication.notifications

import com.example.myapplication.events.properties.Event

data class Reminder(val atMillis: Long, val message: String, val key: String)

object ReminderRules {

    const val BEFORE_START_MILLIS = 30 * 60 * 1000L
    const val ERROR_START = "Error: "

    fun startsSoonMessage(title: String): String {
        return "$title starts in 30 min"
    }

    fun startsNowMessage(title: String): String {
        return "$title starts now"
    }

    fun errorMessage(text: String): String {
        return ERROR_START + text
    }


    fun isError(notification: String): Boolean {
        return notification.startsWith(ERROR_START)
    }

    fun reminders(event: Event, now: Long): List<Reminder> {
        val reminders = mutableListOf<Reminder>()
        val soonAt = event.startTime - BEFORE_START_MILLIS
        if (soonAt > now) {
            reminders.add(Reminder(soonAt, startsSoonMessage(event.title), event.id + "_soon"))
        }
        if (event.startTime > now) {
            reminders.add(Reminder(event.startTime, startsNowMessage(event.title), event.id + "_now"))
        }
        return reminders
    }
}
