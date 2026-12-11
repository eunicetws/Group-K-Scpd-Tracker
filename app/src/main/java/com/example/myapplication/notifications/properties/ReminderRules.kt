/*
 * Notifications: when an event's reminders are sent and what they say.
 * No Firebase or Android in this file, so it can be unit tested. EventReminders sets the reminders with these.
 */
package com.example.myapplication.notifications.properties

import com.example.myapplication.events.properties.Event

/**
 * One reminder to send for an event.
 *
 * @property atMillis When to send it, in milliseconds.
 * @property message What it says.
 * @property key A name that is different for each reminder of each event, so setting it again replaces it.
 */
data class Reminder(
    val atMillis: Long,
    val message: String,
    val key: String
)

/**
 * The rules for the reminders of the events a student signed up for.
 *
 * @property BEFORE_START_MILLIS How long before an event starts the first reminder is sent, 30 minutes.
 * @property ERROR_START What a notification about something that went wrong starts with.
 */
object ReminderRules {

    const val BEFORE_START_MILLIS = 30 * 60 * 1000L
    const val ERROR_START = "Error: "

    /**
     * Makes the text of the reminder sent 30 minutes before an event.
     *
     * @param title The event's title.
     * @return The text, for example "Music Festival starts in 30 min".
     */
    fun startsSoonMessage(title: String): String {
        return "$title starts in 30 min"
    }

    /**
     * Makes the text of the reminder sent when an event starts.
     *
     * @param title The event's title.
     * @return The text, for example "Music Festival starts now".
     */
    fun startsNowMessage(title: String): String {
        return "$title starts now"
    }

    /**
     * Makes the text of a notification about something that went wrong, for example a failed attendance.
     *
     * @param text What went wrong.
     * @return The text with ERROR_START in front, so isError can tell it apart.
     */
    fun errorMessage(text: String): String {
        return ERROR_START + text
    }

    /**
     * Tells an error notification from a reminder. The pop-up in the app is not shown for errors.
     *
     * @param notification The text of the notification.
     * @return True if it starts with ERROR_START.
     */
    fun isError(notification: String): Boolean {
        return notification.startsWith(ERROR_START)
    }

    /**
     * Works out which reminders are still to be sent for an event. A reminder whose time has already passed is left out.
     *
     * @param event The event.
     * @param now The time to count from, in milliseconds.
     * @return The reminder 30 minutes before the start, then the reminder at the start, without any that have passed.
     */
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
