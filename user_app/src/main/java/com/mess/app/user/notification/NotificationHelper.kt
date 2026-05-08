package com.mess.app.user.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat

object NotificationHelper {

    const val CHANNEL_ID = "mess_notifications"
    const val CHANNEL_NAME = "Mess Notifications"
    private const val SHOWN_IDS_KEY = "shown_notification_ids"
    private const val PREFS_NAME = "notification_shown_prefs"

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications from your Mess app"
                enableVibration(true)
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    fun showNotification(context: Context, message: String, notificationId: Int) {
        // Check if this notification was already shown
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val shownIds = prefs.getStringSet(SHOWN_IDS_KEY, mutableSetOf()) ?: mutableSetOf()
        val idStr = notificationId.toString()
        
        if (shownIds.contains(idStr)) return // Already shown
        
        // Mark as shown
        val updatedIds = shownIds.toMutableSet()
        updatedIds.add(idStr)
        // Keep only last 100 to avoid growing forever
        if (updatedIds.size > 100) {
            val trimmed = updatedIds.toList().takeLast(100).toMutableSet()
            prefs.edit().putStringSet(SHOWN_IDS_KEY, trimmed).apply()
        } else {
            prefs.edit().putStringSet(SHOWN_IDS_KEY, updatedIds).apply()
        }

        createChannel(context)

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Create intent to open the app
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val pendingIntent = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("🍛 Mess Update")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setVibrate(longArrayOf(0, 300, 100, 300))
            .build()

        notificationManager.notify(notificationId, notification)
    }
}
