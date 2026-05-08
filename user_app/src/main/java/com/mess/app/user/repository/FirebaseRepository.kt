package com.mess.app.user.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.mess.app.user.model.MealRecord
import com.mess.app.user.model.User
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import java.text.SimpleDateFormat
import java.util.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONObject
import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class FirebaseRepository {
    private val firestore = FirebaseFirestore.getInstance()

    // Price constants
    companion object {
        const val BREAKFAST_PRICE = 40
        const val LUNCH_PRICE = 70
        const val DINNER_PRICE = 50
    }

    suspend fun registerUser(user: User): Result<Unit> {
        return try {
            firestore.collection("users").document(user.userId).set(user).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeUserStatus(userId: String) = callbackFlow<Boolean> {
        val listener = firestore.collection("users").document(userId)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot == null || !snapshot.exists()) {
                    trySend(false) // User deleted or doesn't exist
                } else {
                    trySend(true) // User exists
                }
            }
        awaitClose { listener.remove() }
    }

    suspend fun findUserByDeviceId(deviceId: String): User? {
        return try {
            val snapshot = firestore.collection("users")
                .whereEqualTo("deviceId", deviceId)
                .limit(1)
                .get()
                .await()
            if (!snapshot.isEmpty) {
                snapshot.documents.first().toObject(User::class.java)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    suspend fun findUserByPhone(phone: String): User? {
        return try {
            val snapshot = firestore.collection("users")
                .whereEqualTo("phone", phone)
                .limit(1)
                .get()
                .await()
            if (!snapshot.isEmpty) {
                snapshot.documents.first().toObject(User::class.java)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    suspend fun findUserByName(name: String): User? {
        return try {
            val snapshot = firestore.collection("users")
                .whereEqualTo("name", name)
                .limit(1)
                .get()
                .await()
            if (!snapshot.isEmpty) {
                snapshot.documents.first().toObject(User::class.java)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    suspend fun markMeal(
        userId: String, 
        date: String, 
        breakfast: Boolean, 
        breakfastGuests: Int = 0,
        breakfastExtras: Boolean = false,
        breakfastGuestExtras: Int = 0,
        lunch: Boolean, 
        lunchGuestsVeg: Int = 0,
        lunchGuestsNonVeg: Int = 0,
        lunchExtras: Boolean = false,
        lunchGuestExtras: Int = 0,
        dinner: Boolean, 
        dinnerGuests: Int = 0,
        dinnerExtras: Boolean = false,
        dinnerGuestExtras: Int = 0,
        nonVeg: Boolean = false
    ): Result<Unit> {
        return try {
            val configSnapshot = firestore.document("daily_config/$date").get().await()
            val isGlobalNonVegAvailable = configSnapshot.getBoolean("nonVegAvailable") ?: false

            val finalNonVeg = if (lunch && isGlobalNonVegAvailable) nonVeg else false
            
            // If non-veg is not available globally, remove all non-veg guests
            val finalLunchGuestsNonVeg = if (!isGlobalNonVegAvailable) 0 else lunchGuestsNonVeg
            val finalLunchGuestsVeg = lunchGuestsVeg

            val extrasCost = 15
            
            val myCost = (if (breakfast) BREAKFAST_PRICE + (if (breakfastExtras) extrasCost else 0) else 0) +
                        (if (lunch) { (if (finalNonVeg) 130 else LUNCH_PRICE) + (if (lunchExtras) extrasCost else 0) } else 0) +
                        (if (dinner) DINNER_PRICE + (if (dinnerExtras) extrasCost else 0) else 0)
            
            val guestCost = (breakfastGuests * BREAKFAST_PRICE) +
                           (finalLunchGuestsVeg * LUNCH_PRICE) +
                           (finalLunchGuestsNonVeg * 130) +
                           (dinnerGuests * DINNER_PRICE) +
                           ((breakfastGuestExtras + lunchGuestExtras + dinnerGuestExtras) * extrasCost)
            
            val totalCost = myCost + guestCost

            val mealRecord = MealRecord(
                date = date,
                breakfast = breakfast,
                breakfastGuests = breakfastGuests,
                breakfastExtras = if (breakfast) breakfastExtras else false,
                breakfastGuestExtras = breakfastGuestExtras,
                lunch = lunch,
                lunchGuestsVeg = finalLunchGuestsVeg,
                lunchGuestsNonVeg = finalLunchGuestsNonVeg,
                lunchExtras = if (lunch) lunchExtras else false,
                lunchGuestExtras = lunchGuestExtras,
                dinner = dinner,
                dinnerGuests = dinnerGuests,
                dinnerExtras = if (dinner) dinnerExtras else false,
                dinnerGuestExtras = dinnerGuestExtras,
                nonVeg = finalNonVeg,
                cost = totalCost,
                updatedBy = "member"
            )
            
            firestore.document("meals/$userId/dates/$date")
                .set(mealRecord)
                .await()
            
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun updateDailyTotals(date: String, breakfast: Boolean, lunch: Boolean, dinner: Boolean, totalCost: Int) {
        // This would typically involve a Firestore transaction to increment/decrement counts.
        // For simplicity in this demo, we'll focus on individual meals, but in a real app,
        // we'd use FieldValue.increment().
    }

    suspend fun getMealForDate(userId: String, date: String): MealRecord? {
        return try {
            val snapshot = firestore.document("meals/$userId/dates/$date").get().await()
            snapshot.toObject(MealRecord::class.java)
        } catch (e: Exception) {
            null
        }
    }

    fun observeMealForDate(userId: String, date: String) = callbackFlow<MealRecord> {
        val listener = firestore.document("meals/$userId/dates/$date")
            .addSnapshotListener { snapshot, _ ->
                val meal = snapshot?.toObject(MealRecord::class.java) ?: MealRecord(date = date)
                trySend(meal)
            }
        awaitClose { listener.remove() }
    }

    fun observeNonVegAvailable(date: String): kotlinx.coroutines.flow.Flow<Boolean> = callbackFlow {
        val listener = firestore.document("daily_config/$date")
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null && snapshot.exists()) {
                    trySend(snapshot.getBoolean("nonVegAvailable") ?: false)
                } else {
                    trySend(false)
                }
            }
        awaitClose { listener.remove() }
    }

    suspend fun getMonthlyUsage(userId: String, month: String): List<MealRecord> {
        return try {
            val snapshot = firestore.collection("meals/$userId/dates")
                .whereGreaterThanOrEqualTo("date", "$month-01")
                .whereLessThanOrEqualTo("date", "$month-31")
                .get()
                .await()
            snapshot.toObjects(MealRecord::class.java).sortedBy { it.date }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun observeMonthlyUsage(userId: String, month: String) = callbackFlow<List<MealRecord>> {
        val listener = firestore.collection("meals/$userId/dates")
            .whereGreaterThanOrEqualTo("date", "$month-01")
            .whereLessThanOrEqualTo("date", "$month-31")
            .addSnapshotListener { snapshot, _ ->
                val meals = snapshot?.toObjects(MealRecord::class.java) ?: emptyList()
                trySend(meals.sortedBy { it.date })
            }
        awaitClose { listener.remove() }
    }

    suspend fun getActivityLogs(userId: String): List<com.mess.app.user.model.ActivityLog> {
        return try {
            val snapshot = firestore.collection("users").document(userId)
                .collection("activities")
                .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .get()
                .await()
            snapshot.toObjects(com.mess.app.user.model.ActivityLog::class.java)
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun observeActivityLogs(userId: String) = callbackFlow<List<com.mess.app.user.model.ActivityLog>> {
        val listener = firestore.collection("users").document(userId)
            .collection("activities")
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, _ ->
                val logs = snapshot?.toObjects(com.mess.app.user.model.ActivityLog::class.java) ?: emptyList()
                trySend(logs)
            }
        awaitClose { listener.remove() }
    }

    fun getCurrentUserId(): String? {
        return null
    }

    fun observePaymentForMonth(userId: String, month: String) = callbackFlow<com.mess.app.user.model.MonthlyPayment?> {
        val listener = firestore.document("bills/$month/users/$userId")
            .addSnapshotListener { snapshot, _ ->
                val billData = snapshot?.data
                if (billData != null) {
                    val bill = com.mess.app.user.model.MonthlyPayment(
                        month = month,
                        amount = (billData["amount"] as? Long)?.toInt() ?: 0,
                        status = billData["status"] as? String ?: "Pending",
                        proofUrl = billData["proofUrl"] as? String ?: ""
                    )
                    trySend(bill)
                } else {
                    trySend(null)
                }
            }
        awaitClose { listener.remove() }
    }

    suspend fun getPaymentForMonth(userId: String, month: String): com.mess.app.user.model.MonthlyPayment? {
        return try {
            val snapshot = firestore.document("bills/$month/users/$userId").get().await()
            val billData = snapshot.data
            if (billData != null) {
                com.mess.app.user.model.MonthlyPayment(
                    month = month,
                    amount = (billData["amount"] as? Long)?.toInt() ?: 0,
                    status = billData["status"] as? String ?: "Pending",
                    proofUrl = billData["proofUrl"] as? String ?: ""
                )
            } else null
        } catch (e: Exception) {
            null
        }
    }

    private suspend fun uploadToImgBB(context: Context, imageUri: String): String? = withContext(Dispatchers.IO) {
        try {
            val client = OkHttpClient()
            val uri = Uri.parse(imageUri)
            
            // Create a temp file from the URI
            val tempFile = File(context.cacheDir, "upload_image_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output)
                }
            }

            // Get a free API key at https://api.imgbb.com/
            val apiKey = "39330c28e943c923ea1557ebcca5740e" 
            
            val requestBody = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("image", tempFile.name, tempFile.asRequestBody("image/*".toMediaType()))
                .build()

            val request = Request.Builder()
                .url("https://api.imgbb.com/1/upload?key=$apiKey")
                .post(requestBody)
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val responseData = response.body?.string() ?: return@withContext null
                val json = JSONObject(responseData)
                json.getJSONObject("data").getString("url")
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun uploadPaymentProof(context: Context, userId: String, month: String, amount: Int, imageUri: String): Result<Unit> {
        return try {
            val finalUrl = if (imageUri.startsWith("content://") || imageUri.startsWith("file://")) {
                uploadToImgBB(context, imageUri) ?: return Result.failure(Exception("Image upload failed"))
            } else {
                imageUri
            }

            firestore.document("bills/$month/users/$userId")
                .update("proofUrl", finalUrl, "status", "Awaiting Approval")
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun verifyUpiPayment(userId: String, month: String): Result<Unit> {
        return try {
            firestore.document("bills/$month/users/$userId")
                .update("status", "Awaiting Approval")
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeAppConfig() = callbackFlow<AppConfig?> {
        val listener = firestore.collection("config").document("app_config")
            .addSnapshotListener { snapshot, _ ->
                trySend(snapshot?.toObject(AppConfig::class.java))
            }
        awaitClose { listener.remove() }
    }
}

@androidx.annotation.Keep
data class AppConfig(
    val latestVersionCode: Int = 1,
    val latestVersionName: String = "1.0",
    val updateUrl: String = "",
    @get:com.google.firebase.firestore.PropertyName("isForced")
    @set:com.google.firebase.firestore.PropertyName("isForced")
    var isForced: Boolean = false
)
