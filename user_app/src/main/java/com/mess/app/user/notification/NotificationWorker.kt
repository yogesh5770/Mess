package com.mess.app.user.notification

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

class NotificationWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    companion object {
        const val PREFS_NAME = "notification_prefs"
        const val LAST_CHECK_KEY = "last_notification_check"
    }

    override suspend fun doWork(): Result {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val lastCheck = prefs.getLong(LAST_CHECK_KEY, System.currentTimeMillis() - 60000)

            val notifPrefs = context.getSharedPreferences("notification_user_prefs", Context.MODE_PRIVATE)
            val userId = notifPrefs.getString("user_id", null) ?: return Result.success()

            val firestore = FirebaseFirestore.getInstance()
            
            // Query for new unread activities since last check
            val snapshot = firestore.collection("users").document(userId)
                .collection("activities")
                .whereEqualTo("isRead", false)
                .whereGreaterThan("timestamp", lastCheck)
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(5)
                .get()
                .await()

            if (!snapshot.isEmpty) {
                for (doc in snapshot.documents) {
                    val message = doc.getString("message") ?: "New notification from Mess"
                    val timestamp = doc.getLong("timestamp") ?: System.currentTimeMillis()
                    NotificationHelper.showNotification(context, message, timestamp.toInt())
                }
            }

            // Update last check time
            prefs.edit().putLong(LAST_CHECK_KEY, System.currentTimeMillis()).apply()

            return Result.success()
        } catch (e: Exception) {
            return Result.retry()
        }
    }
}
