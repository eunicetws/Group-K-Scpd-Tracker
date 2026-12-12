package com.example.myapplication.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.myapplication.MainActivity
import com.example.myapplication.R

/**
 * The notifications shown in the phone's notification bar.
 *
 * @property CHANNEL_ID The id of the "Events" notification channel.
 * @property isAppOpen True while the app is on screen. Then the pop-up in the app is shown instead of a phone
 * notification.
 */
object PhoneNotifications {

    private const val CHANNEL_ID = "events"

    @Volatile
    var isAppOpen = false

    /**
     * Creates the "Events" notification channel. Android 8 and up needs it before showing anything.
     *
     * @param context The app's context.
     */
    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Events", NotificationManager.IMPORTANCE_HIGH)
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    /**
     * Checks whether the app still has to ask before it can notify. Only Android 13 and up asks.
     *
     * @param context The app's context.
     * @return True if the permission has not been given.
     */
    fun needsPermission(context: Context): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    }

    /**
     * Shows a notification in the phone's notification bar, only when the app is not open.
     * Tapping it opens the app.
     * Does nothing without permission.
     *
     * @param context The app's context.
     * @param message What the notification says.
     * @param id A different id for each notification, so they do not replace each other.
     */
    @SuppressLint("MissingPermission")
    fun show(context: Context, message: String, id: Int) {
        if (isAppOpen || needsPermission(context)) {
            return
        }
        val intent = Intent(context, MainActivity::class.java)
        val openApp = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.icon_bell)
            .setContentTitle("s-CPD")
            .setContentText(message)
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }
}
