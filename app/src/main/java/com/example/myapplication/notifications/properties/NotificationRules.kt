/*
 * Notifications: one saved notification, and how the Notification page lists and shows them.
 * No Firebase in this file, so it can be unit tested. AppNotificationManager loads the notifications.
 */
package com.example.myapplication.notifications.properties

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * One notification saved for a user, shown on the Notification page.
 *
 * @property id The id of the notification's document.
 * @property notification What it says.
 * @property time When it was saved, or null while the server has not given the time yet.
 */
data class AppNotification(
    val id: String,
    val notification: String,
    val time: Date?
)

/**
 * The rules for listing and showing the notifications.
 */
object NotificationRules {

    /**
     * Puts the newest notification first. A notification without a time yet goes to the end.
     *
     * @param notifications The notifications in any order.
     * @return The same notifications, newest first.
     */
    fun newestFirst(notifications: List<AppNotification>): List<AppNotification> {
        return notifications.sortedByDescending { notification -> notification.time }
    }

    /**
     * Makes the time shown on the right of a notification, for example "3.30pm".
     *
     * @param time When the notification was saved, or null if it has not been saved yet.
     * @param zone The time zone to show it in. The phone's own by default.
     * @return The time, or an empty text if there is no time yet.
     */
    fun timeText(time: Date?, zone: TimeZone = TimeZone.getDefault()): String {
        if (time == null) {
            return ""
        }
        val format = SimpleDateFormat("h.mma", Locale.US)
        format.timeZone = zone
        return format.format(time).lowercase()
    }
}
