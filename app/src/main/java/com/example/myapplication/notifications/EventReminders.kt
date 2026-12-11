package com.example.myapplication.notifications

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.EventManager
import com.example.myapplication.events.ParticipationManager
import com.example.myapplication.notifications.properties.ReminderRules
import com.google.firebase.auth.FirebaseAuth
import java.util.concurrent.TimeUnit

/**
 * The job that runs at a reminder's time. WorkManager starts it, even if the app was closed.
 *
 * @param context The app's context.
 * @param params What WorkManager gives the job, including the reminder's text.
 */
class EventReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    /**
     * Runs at the reminder time: shows the phone notification and saves it for the Notification page. It does
     * nothing if the reminder has no text. The notification is only saved if somebody is logged in.
     *
     * @return Success, a reminder that cannot be shown is not tried again.
     */
    override fun doWork(): Result {
        val message = inputData.getString(EventReminders.KEY_MESSAGE) ?: return Result.success()
        PhoneNotifications.show(applicationContext, message, message.hashCode())
        val user = FirebaseAuth.getInstance().currentUser
        if (user != null) {
            AppNotificationManager.add(user.uid, message)
        }
        return Result.success()
    }
}

/**
 * Sets and removes the reminders of the events a student signed up for. The rules for when they are sent and what
 * they say are in ReminderRules.
 *
 * @property KEY_MESSAGE The name the reminder's text is passed to the job under.
 */
object EventReminders {

    const val KEY_MESSAGE = "message"

    /**
     * Sets the 30 minutes before and starts now reminders for an event the user signed up for. A reminder that
     * was set before for the same event is replaced.
     *
     * @param context The app's context.
     * @param event The event the user signed up for.
     */
    fun schedule(context: Context, event: Event) {
        val now = System.currentTimeMillis()
        for ((atMillis, message, key) in ReminderRules.reminders(event, now)) {
            val request = OneTimeWorkRequestBuilder<EventReminderWorker>()
                .setInitialDelay(atMillis - now, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(KEY_MESSAGE to message))
                .addTag(event.id)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(key, ExistingWorkPolicy.REPLACE, request)
        }
    }

    /**
     * Removes an event's reminders, after the user cancels.
     *
     * @param context The app's context.
     * @param eventId The id of the event.
     */
    fun cancel(context: Context, eventId: String) {
        WorkManager.getInstance(context).cancelAllWorkByTag(eventId)
    }

    /**
     * Sets the reminders again for every event the user signed up for that has not started, in case the phone
     * restarted. If loading fails, the reminders already set are kept.
     *
     * @param context The app's context.
     * @param uid The id of the user.
     */
    suspend fun scheduleAll(context: Context, uid: String) {
        try {
            val participants = ParticipationManager.getSignUps(uid)
            val eventIds = mutableListOf<String>()
            for ((_, eventId, _, attended) in participants) {
                if (!attended) {
                    eventIds.add(eventId)
                }
            }
            val events = EventManager.getEventsByIds(eventIds)
            for (event in events) {
                schedule(context, event)
            }
        } catch (e: Exception) {
            print("Error: $e")
        }
    }
}
