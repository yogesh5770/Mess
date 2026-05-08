package com.mess.app.owner.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.mess.app.owner.model.DailySummary
import com.mess.app.owner.model.UserMealRecord
import com.mess.app.owner.model.User
import com.mess.app.owner.model.MealRecord
import com.mess.app.owner.model.MonthlyPayment
import com.mess.app.owner.model.AppConfig
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import java.text.SimpleDateFormat
import java.util.*

class OwnerRepository {
    private val firestore = FirebaseFirestore.getInstance()

    fun getLiveUserMeals(date: String): kotlinx.coroutines.flow.Flow<List<UserMealRecord>> = callbackFlow {
        val meals = mutableMapOf<String, MealRecord>()
        val mealListeners = mutableListOf<com.google.firebase.firestore.ListenerRegistration>()
        var users = listOf<User>()

        fun sendUpdate() {
            val result = users.map { user ->
                UserMealRecord(
                    userId = user.userId,
                    userName = user.name,
                    record = meals[user.userId] ?: MealRecord(date = date)
                )
            }
            trySend(result)
        }

        val usersListener = firestore.collection("users").addSnapshotListener { snapshot, _ ->
            if (snapshot == null) return@addSnapshotListener

            users = snapshot.documents.mapNotNull { it.toObject(User::class.java) }

            // Remove old meal listeners
            mealListeners.forEach { it.remove() }
            mealListeners.clear()
            meals.clear()

            // Add a listener for each user's meal document
            for (user in users) {
                val listener = firestore.document("meals/${user.userId}/dates/$date")
                    .addSnapshotListener { mealSnapshot, _ ->
                        if (mealSnapshot != null && mealSnapshot.exists()) {
                            val meal = mealSnapshot.toObject(MealRecord::class.java)
                            if (meal != null) {
                                meals[user.userId] = meal
                            }
                        } else {
                            meals.remove(user.userId)
                        }
                        sendUpdate()
                    }
                mealListeners.add(listener)
            }

            // Send initial update (in case no meals exist yet)
            sendUpdate()
        }

        awaitClose {
            usersListener.remove()
            mealListeners.forEach { it.remove() }
        }
    }

    fun observeUserBills(yearMonth: String): kotlinx.coroutines.flow.Flow<List<MonthlyPayment>> = callbackFlow {
        val listener = firestore.collection("bills/$yearMonth/users")
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val bills = snapshot.toObjects(MonthlyPayment::class.java)
                        .sortedByDescending { it.amount }
                    trySend(bills)
                }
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

    suspend fun setNonVegAvailable(date: String, isAvailable: Boolean): Result<Unit> {
        return try {
            firestore.document("daily_config/$date")
                .set(mapOf("nonVegAvailable" to isAvailable)).await()
            
            // Recalculate cost for all users who have a record for today
            // This fixes the issue where costs remain high after toggling non-veg off
            val usersSnapshot = firestore.collection("users").get().await()
            for (userDoc in usersSnapshot.documents) {
                val userId = userDoc.id
                val mealRef = firestore.document("meals/$userId/dates/$date")
                val mealSnapshot = mealRef.get().await()
                if (mealSnapshot.exists()) {
                    val record = mealSnapshot.toObject(MealRecord::class.java)
                    if (record != null) {
                        val updated = calculateCost(record, date)
                        mealRef.set(updated).await()
                    }
                }
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateMealState(
        userId: String,
        userName: String,
        date: String,
        mealType: String,
        newState: Boolean
    ): Result<Unit> {
        return try {
            val configSnapshot = firestore.document("daily_config/$date").get().await()
            val isGlobalNonVegAvailable = configSnapshot.getBoolean("nonVegAvailable") ?: false

            val recordRef = firestore.document("meals/$userId/dates/$date")
            val snapshot = recordRef.get().await()
            val currentRecord = snapshot.toObject(MealRecord::class.java) ?: MealRecord(date = date)

            val updatedRecord = when (mealType) {
                "breakfast" -> currentRecord.copy(breakfast = newState)
                "lunch" -> currentRecord.copy(lunch = newState)
                "dinner" -> currentRecord.copy(dinner = newState)
                else -> currentRecord
            }.copy(
                date = date,
                updatedBy = "owner",
                timestamp = System.currentTimeMillis()
            )

            val finalRecord = calculateCost(updatedRecord, date)

            recordRef.set(finalRecord).await()
            
            val message = "Owner updated your $mealType for $date to ${if (newState) "Present" else "Absent"}"
            logActivity(userId, message)

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateExtrasState(
        userId: String,
        date: String,
        mealType: String,
        newState: Boolean
    ): Result<Unit> {
        return try {
            val recordRef = firestore.document("meals/$userId/dates/$date")
            val snapshot = recordRef.get().await()
            val currentRecord = snapshot.toObject(MealRecord::class.java) ?: MealRecord(date = date)

            val updatedRecord = when (mealType) {
                "breakfast" -> currentRecord.copy(breakfastExtras = newState)
                "lunch" -> currentRecord.copy(lunchExtras = newState)
                "dinner" -> currentRecord.copy(dinnerExtras = newState)
                else -> currentRecord
            }.copy(
                updatedBy = "owner",
                timestamp = System.currentTimeMillis()
            )

            val finalRecord = calculateCost(updatedRecord, date)
            recordRef.set(finalRecord).await()
            
            val message = "Owner updated your $mealType Extras for $date to ${if (newState) "Enabled" else "Disabled"}"
            logActivity(userId, message)

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateGuestCount(
        userId: String,
        date: String,
        mealType: String,
        delta: Int,
        isNonVeg: Boolean = false
    ): Result<Unit> {
        return try {
            val recordRef = firestore.document("meals/$userId/dates/$date")
            val snapshot = recordRef.get().await()
            val current = snapshot.toObject(MealRecord::class.java) ?: MealRecord(date = date)

            val updated = when (mealType) {
                "breakfast" -> current.copy(breakfastGuests = (current.breakfastGuests + delta).coerceAtLeast(0))
                "lunch" -> if (isNonVeg) {
                    current.copy(lunchGuestsNonVeg = (current.lunchGuestsNonVeg + delta).coerceAtLeast(0))
                } else {
                    current.copy(lunchGuestsVeg = (current.lunchGuestsVeg + delta).coerceAtLeast(0))
                }
                "dinner" -> current.copy(dinnerGuests = (current.dinnerGuests + delta).coerceAtLeast(0))
                else -> current
            }

            val finalRecord = calculateCost(updated, date)
            recordRef.set(finalRecord).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateGuestExtras(
        userId: String,
        date: String,
        mealType: String,
        delta: Int
    ): Result<Unit> {
        return try {
            val recordRef = firestore.document("meals/$userId/dates/$date")
            val snapshot = recordRef.get().await()
            val current = snapshot.toObject(MealRecord::class.java) ?: MealRecord(date = date)

            val updated = when (mealType) {
                "breakfast" -> current.copy(breakfastGuestExtras = (current.breakfastGuestExtras + delta).coerceAtLeast(0))
                "lunch" -> current.copy(lunchGuestExtras = (current.lunchGuestExtras + delta).coerceAtLeast(0))
                "dinner" -> current.copy(dinnerGuestExtras = (current.dinnerGuestExtras + delta).coerceAtLeast(0))
                else -> current
            }

            val finalRecord = calculateCost(updated, date)
            recordRef.set(finalRecord).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun calculateCost(record: MealRecord, date: String): MealRecord {
        val configSnapshot = firestore.document("daily_config/$date").get().await()
        val isGlobalNonVegAvailable = configSnapshot.getBoolean("nonVegAvailable") ?: false

        val finalNonVeg = if (!record.lunch || !isGlobalNonVegAvailable) false else record.nonVeg
        
        // If non-veg is not available, remove non-veg guests
        val finalLunchGuestsNonVeg = if (!isGlobalNonVegAvailable) 0 else record.lunchGuestsNonVeg
        val finalLunchGuestsVeg = record.lunchGuestsVeg

        val myCost = (if (record.breakfast) 40 + (if (record.breakfastExtras) 15 else 0) else 0) +
                    (if (record.lunch) { (if (finalNonVeg) 130 else 70) + (if (record.lunchExtras) 15 else 0) } else 0) +
                    (if (record.dinner) 50 + (if (record.dinnerExtras) 15 else 0) else 0)
        
        val guestCost = (record.breakfastGuests * 40) +
                       (finalLunchGuestsVeg * 70) +
                       (finalLunchGuestsNonVeg * 130) +
                       (record.dinnerGuests * 50) +
                       ((record.breakfastGuestExtras + record.lunchGuestExtras + record.dinnerGuestExtras) * 15)

        return record.copy(
            nonVeg = finalNonVeg,
            lunchGuestsVeg = finalLunchGuestsVeg,
            lunchGuestsNonVeg = finalLunchGuestsNonVeg,
            cost = myCost + guestCost,
            updatedBy = "owner",
            timestamp = System.currentTimeMillis()
        )
    }

    private suspend fun logActivity(userId: String, message: String) {
        val activity = mapOf(
            "message" to message,
            "timestamp" to System.currentTimeMillis(),
            "isRead" to false
        )
        firestore.collection("users").document(userId)
            .collection("activities").add(activity).await()
            
        // Trigger OneSignal push notification instantly to that user
        com.mess.app.owner.network.OneSignalApi.sendPushNotification(userId, "Mess Update", message)
    }

    suspend fun calculateMonthlyUsage(yearMonth: String): Result<List<MonthlyPayment>> {
        return try {
            val usersSnapshot = firestore.collection("users").get().await()
            val list = mutableListOf<MonthlyPayment>()
            
            for (userDoc in usersSnapshot.documents) {
                val user = userDoc.toObject(User::class.java) ?: continue
                
                // Get all meals for this user starting with the yearMonth (e.g. "2026-03")
                val mealsSnapshot = firestore.collection("meals/${user.userId}/dates")
                    .whereGreaterThanOrEqualTo(com.google.firebase.firestore.FieldPath.documentId(), yearMonth)
                    .whereLessThan(com.google.firebase.firestore.FieldPath.documentId(), yearMonth + "\uf8ff")
                    .get()
                    .await()
                        
                var totalCost = 0
                for (mealDoc in mealsSnapshot.documents) {
                    val meal = mealDoc.toObject(MealRecord::class.java)
                    if (meal != null) {
                        totalCost += meal.cost
                    }
                }
                
                if (totalCost > 0) {
                    // Fetch actual payment status if a bill document exists
                    val paymentDoc = firestore.document("bills/$yearMonth/users/${user.userId}")
                        .get()
                        .await()
                    
                    val actualStatus = if (paymentDoc.exists()) {
                        paymentDoc.getString("status") ?: "Pending"
                    } else {
                        "Pending"
                    }

                    list.add(
                        MonthlyPayment(
                            userId = user.userId,
                            userName = user.name,
                            amount = totalCost,
                            status = actualStatus
                        )
                    )
                }
            }
            Result.success(list.sortedByDescending { it.amount })
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun generateBills(yearMonth: String): Result<Unit> {
        return try {
            val usageResult = calculateMonthlyUsage(yearMonth)
            if (usageResult.isSuccess) {
                val bills = usageResult.getOrNull() ?: emptyList()
                val batch = firestore.batch()
                
                for (bill in bills) {
                    val billRef = firestore.document("bills/$yearMonth/users/${bill.userId}")
                    batch.set(billRef, bill)
                    
                    // Create notification log for user
                    val message = "Your mess bill for $yearMonth has been generated. Amount: ₹${bill.amount}. Please pay now!"
                    val activity = mapOf(
                        "message" to message,
                        "timestamp" to System.currentTimeMillis(),
                        "isRead" to false
                    )
                    val activityRef = firestore.collection("users").document(bill.userId)
                        .collection("activities").document()
                    batch.set(activityRef, activity)
                    
                    // Trigger push notification instantly
                    com.mess.app.owner.network.OneSignalApi.sendPushNotification(bill.userId, "Bill Generated", message)
                }
                
                // Mark month as processed at top level
                val monthRef = firestore.collection("bills").document(yearMonth)
                batch.set(monthRef, mapOf("processed" to true))
                
                batch.commit().await()
                Result.success(Unit)
            } else {
                Result.failure(usageResult.exceptionOrNull() ?: Exception("Calculation failed"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun checkAndAutoGenerateBills(): Result<String?> {
        return try {
            val targetCalendar = Calendar.getInstance()
            targetCalendar.add(Calendar.MONTH, -1)
            val lastMonth = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(targetCalendar.time)
            
            // Check if bills already exist for last month
            val snapshot = firestore.collection("bills").document(lastMonth).get().await()
            if (!snapshot.exists()) {
                // If it's a new month and bills haven't been generated yet
                // we trigger generation for the previous month
                generateBills(lastMonth)
                
                // Mark as processed
                firestore.collection("bills").document(lastMonth).set(mapOf("processed" to true)).await()
                Result.success(lastMonth)
            } else {
                // Already generated for last month
                Result.success(null)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun notifyUsersOfNewBill(month: String): Result<Unit> {
        return try {
            val snapshot = firestore.collection("bills/$month/users").get().await()
            val batch = firestore.batch()
            
            for (doc in snapshot.documents) {
                val userId = doc.id
                val activity = mapOf(
                    "message" to "Message from Owner: New bill generated for $month. Please check and pay.",
                    "timestamp" to System.currentTimeMillis(),
                    "isRead" to false
                )
                val activityRef = firestore.collection("users").document(userId)
                    .collection("activities").document()
                batch.set(activityRef, activity)
                
                // Trigger push notification instantly
                com.mess.app.owner.network.OneSignalApi.sendPushNotification(userId, "Mess Notification", "Message from Owner: New bill generated for $month. Please check and pay.")
            }
            
            batch.commit().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getPendingPayments(yearMonth: String): Result<List<MonthlyPayment>> {
        return try {
            val snapshot = firestore.collection("bills/$yearMonth/users")
                .whereEqualTo("status", "Awaiting Approval")
                .get()
                .await()
            val list = snapshot.toObjects(MonthlyPayment::class.java)
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeAwaitingVerification(yearMonth: String): kotlinx.coroutines.flow.Flow<List<MonthlyPayment>> = callbackFlow {
        val listener = firestore.collection("bills/$yearMonth/users")
            .whereEqualTo("status", "Awaiting Approval")
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val bills = snapshot.toObjects(MonthlyPayment::class.java)
                    trySend(bills)
                }
            }
        awaitClose { listener.remove() }
    }

    suspend fun updatePaymentStatus(yearMonth: String, userId: String, status: String): Result<Unit> {
        return try {
            val updates = mutableMapOf<String, Any>("status" to status)
            if (status == "Paid") {
                updates["approvedAt"] = System.currentTimeMillis()
                
                // Add to permanent digital cash book (Verified Ledger)
                val billDoc = firestore.document("bills/$yearMonth/users/$userId").get().await()
                val billData = billDoc.toObject(MonthlyPayment::class.java)
                if (billData != null) {
                    val permanentRecord = mapOf(
                        "userId" to userId,
                        "userName" to billData.userName,
                        "amount" to billData.amount,
                        "month" to yearMonth,
                        "approvedAt" to System.currentTimeMillis(),
                        "status" to "Paid",
                        "proofUrl" to billData.proofUrl
                    )
                    // This creates a permanent ledger that stays even if monthly bills are cleared
                    firestore.collection("verified_payments").document(yearMonth)
                        .collection("records").document(userId)
                        .set(permanentRecord)
                        .await()
                }
            }
            
            firestore.document("bills/$yearMonth/users/$userId")
                .update(updates)
                .await()
            
            // Log for user
            val message = if (status == "Paid") "Your payment for $yearMonth has been verified! Thank you."
                           else "Your payment proof for $yearMonth was rejected. Please re-check or contact owner."
            logActivity(userId, message)
            
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteUser(userId: String): Result<Unit> {
        return try {
            val batch = firestore.batch()

            // 1. Delete user document
            batch.delete(firestore.collection("users").document(userId))

            // 2. Delete all meals
            val mealsSnapshot = firestore.collection("meals/$userId/dates").get().await()
            for (doc in mealsSnapshot.documents) {
                batch.delete(doc.reference)
            }

            // 3. Delete all activities
            val activitiesSnapshot = firestore.collection("users").document(userId)
                .collection("activities").get().await()
            for (doc in activitiesSnapshot.documents) {
                batch.delete(doc.reference)
            }

            // 4. Delete all bills
            val billsSnapshot = firestore.collectionGroup("users")
                .whereEqualTo(com.google.firebase.firestore.FieldPath.documentId(), userId)
                .get()
                .await()
            
            for (doc in billsSnapshot.documents) {
                if (doc.reference.path.contains("bills")) {
                    batch.delete(doc.reference)
                }
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getUserById(userId: String): User? {
        return try {
            firestore.collection("users").document(userId).get().await().toObject(User::class.java)
        } catch (e: Exception) {
            null
        }
    }

    suspend fun getUserHistory(userId: String, yearMonth: String): List<MealRecord> {
        return try {
            val snapshot = firestore.collection("meals/$userId/dates")
                .whereGreaterThanOrEqualTo(com.google.firebase.firestore.FieldPath.documentId(), yearMonth)
                .whereLessThan(com.google.firebase.firestore.FieldPath.documentId(), yearMonth + "\uf8ff")
                .get()
                .await()
            snapshot.toObjects(MealRecord::class.java).sortedByDescending { it.date }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun observeUserHistory(userId: String, yearMonth: String) = callbackFlow<List<MealRecord>> {
        val listener = firestore.collection("meals/$userId/dates")
            .whereGreaterThanOrEqualTo(com.google.firebase.firestore.FieldPath.documentId(), yearMonth)
            .whereLessThan(com.google.firebase.firestore.FieldPath.documentId(), yearMonth + "\uf8ff")
            .addSnapshotListener { snapshot, _ ->
                val meals = snapshot?.toObjects(MealRecord::class.java) ?: emptyList()
                trySend(meals.sortedByDescending { it.date })
            }
        awaitClose { listener.remove() }
    }

    fun observeUserMonthlyBill(userId: String, month: String) = callbackFlow<MonthlyPayment?> {
        val listener = firestore.document("bills/$month/users/$userId")
            .addSnapshotListener { snapshot, _ ->
                trySend(snapshot?.toObject(MonthlyPayment::class.java))
            }
        awaitClose { listener.remove() }
    }

    suspend fun getUserAppDownloadUrl(): String? {
        return try {
            val snapshot = firestore.collection("config").document("app_config").get().await()
            snapshot.getString("updateUrl")
        } catch (e: Exception) {
            null
        }
    }

    fun observeAppConfig() = callbackFlow<AppConfig?> {
        val listener = firestore.collection("config").document("owner_config")
            .addSnapshotListener { snapshot, _ ->
                trySend(snapshot?.toObject(AppConfig::class.java))
            }
        awaitClose { listener.remove() }
    }

    fun isMonthProcessed(month: String) = callbackFlow<Boolean> {
        val listener = firestore.collection("bills").document(month)
            .addSnapshotListener { snapshot, _ ->
                trySend(snapshot?.exists() == true)
            }
        awaitClose { listener.remove() }
    }

    // Fetch all paid records without requiring a collection group index
    fun observeAllPaidHistory() = callbackFlow<Map<String, List<MonthlyPayment>>> {
        val listener = firestore.collection("bills")
            .whereEqualTo("processed", true)
            .addSnapshotListener { billsSnapshot, _ ->
                if (billsSnapshot == null) return@addSnapshotListener
                
                CoroutineScope(Dispatchers.IO).launch {
                    val allPaid = mutableListOf<Pair<String, MonthlyPayment>>()
                    
                    try {
                        for (doc in billsSnapshot.documents) {
                            val month = doc.id
                            val usersSnapshot = firestore.collection("bills/$month/users")
                                .whereEqualTo("status", "Paid")
                                .get()
                                .await()
                                
                            for (userDoc in usersSnapshot.documents) {
                                val payment = userDoc.toObject(MonthlyPayment::class.java)
                                if (payment != null) {
                                    allPaid.add(month to payment)
                                }
                            }
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                    
                    val grouped = allPaid.groupBy({ it.first }, { it.second })
                        .toSortedMap(compareByDescending { it })
                        
                    trySend(grouped)
                }
            }
        awaitClose { listener.remove() }
    }
}
