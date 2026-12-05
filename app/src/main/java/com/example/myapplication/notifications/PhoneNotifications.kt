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

object PhoneNotifications {

    private const val CHANNEL_ID = "events"

    // True while the app is on screen. Then the in-app pop-up shows instead of a phone notification.
    @Volatile
    var isAppOpen = false

    /**
     * Params: context
     *
     * Creates the "Events" notification channel. Android 8 and up needs it before showing anything.
     */
    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Events", NotificationManager.IMPORTANCE_HIGH)
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    /**
     * Params: context
     *
     * True if the app needs to ask before it can notify. Only Android 13 and up asks.
     */
    fun needsPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return false
        }
        return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    }

    /**
     * Params: context, message, id (a different id per notification so they don't replace each other)
     *
     * Shows a notification in the phone's notification bar, only when the app is not open. Tapping it opens the app.
     * Does nothing without permission.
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
            .setContentTitle("sCPD")
            .setContentText(message)
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }
}
