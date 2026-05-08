package com.mess.app.user.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
            // Check if user is logged in
            val prefs = context.getSharedPreferences("notification_user_prefs", Context.MODE_PRIVATE)
            val userId = prefs.getString("user_id", null)
            
            if (userId != null) {
                // Schedule WorkManager checks after phone reboot
                NotificationScheduler.schedule(context)
            }
        }
    }
}
