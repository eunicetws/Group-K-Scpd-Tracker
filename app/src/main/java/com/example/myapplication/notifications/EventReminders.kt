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
import com.example.myapplication.participations.ParticipationManager
import com.google.firebase.auth.FirebaseAuth
import java.util.concurrent.TimeUnit

class EventReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    /**
     * Params: none
     *
     * Runs at the reminder time: shows the phone notification and saves it for the Notification page.
     */
    override fun doWork(): Result {
        val message = inputData.getString(EventReminders.KEY_MESSAGE)
        if (message == null) {
            return Result.success()
        }
        PhoneNotifications.show(applicationContext, message, message.hashCode())
        val user = FirebaseAuth.getInstance().currentUser
        if (user != null) {
            AppNotificationManager.add(user.uid, message)
        }
        return Result.success()
    }
}

object EventReminders {

    const val KEY_MESSAGE = "message"

    /**
     * Params: context, event
     *
     * Sets the 30 minutes before and starts now reminders for an event the user signed up for.
     */
    fun schedule(context: Context, event: Event) {
        val now = System.currentTimeMillis()
        for (reminder in ReminderRules.reminders(event, now)) {
            val request = OneTimeWorkRequestBuilder<EventReminderWorker>()
                .setInitialDelay(reminder.atMillis - now, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(KEY_MESSAGE to reminder.message))
                .addTag(event.id)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(reminder.key, ExistingWorkPolicy.REPLACE, request)
        }
    }

    /**
     * Params: context, eventId
     *
     * Removes an event's reminders, after the user cancels.
     */
    fun cancel(context: Context, eventId: String) {
        WorkManager.getInstance(context).cancelAllWorkByTag(eventId)
    }

    /**
     * Params: context, uid
     *
     * Sets the reminders again for every event the user signed up for that has not started,
     * in case the phone restarted.
     */
    fun scheduleAll(context: Context, uid: String) {
        ParticipationManager.getParticipations(uid) { participations, _ ->
            val eventIds = mutableListOf<String>()
            for (participation in participations) {
                if (!participation.attended) {
                    eventIds.add(participation.eventId)
                }
            }
            EventManager.getEventsByIds(eventIds) { events, _ ->
                for (event in events) {
                    schedule(context, event)
                }
            }
        }
    }
}
