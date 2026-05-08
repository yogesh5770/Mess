package com.mess.app.user.notification

import android.content.Context
import androidx.work.*
import java.util.concurrent.TimeUnit

object NotificationScheduler {

    private const val WORK_NAME = "mess_notification_check"
    private const val ONE_TIME_WORK = "mess_notification_immediate"

    fun schedule(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        // Periodic check every 15 minutes (silent, invisible to user)
        val periodicWork = PeriodicWorkRequestBuilder<NotificationWorker>(
            15, TimeUnit.MINUTES
        )
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            periodicWork
        )

        // Also run one immediately right now
        runImmediateCheck(context)
    }

    fun runImmediateCheck(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val immediateWork = OneTimeWorkRequestBuilder<NotificationWorker>()
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            ONE_TIME_WORK,
            ExistingWorkPolicy.REPLACE,
            immediateWork
        )
    }

    fun saveUserId(context: Context, userId: String) {
        context.getSharedPreferences("notification_user_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("user_id", userId)
            .apply()
    }

    fun clearUserId(context: Context) {
        context.getSharedPreferences("notification_user_prefs", Context.MODE_PRIVATE)
            .edit()
            .remove("user_id")
            .apply()

        // Cancel all background work
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        WorkManager.getInstance(context).cancelUniqueWork(ONE_TIME_WORK)
    }
}
