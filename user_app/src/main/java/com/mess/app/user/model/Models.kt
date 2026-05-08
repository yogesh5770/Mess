package com.mess.app.user.model

import androidx.annotation.Keep

@Keep
data class User(
    val userId: String = "",
    val name: String = "",
    val phone: String = "",
    val deviceId: String = "",
    val joinedAt: Long = System.currentTimeMillis()
)

@Keep
data class MealRecord(
    val date: String = "", // Format: YYYY-MM-DD
    val breakfast: Boolean = false,
    val breakfastGuests: Int = 0,
    val breakfastExtras: Boolean = false,
    val breakfastGuestExtras: Int = 0,
    val lunch: Boolean = false,
    val lunchGuestsVeg: Int = 0,
    val lunchGuestsNonVeg: Int = 0,
    val lunchExtras: Boolean = false,
    val lunchGuestExtras: Int = 0,
    val dinner: Boolean = false,
    val dinnerGuests: Int = 0,
    val dinnerExtras: Boolean = false,
    val dinnerGuestExtras: Int = 0,
    val nonVeg: Boolean = false,
    val cost: Int = 0,
    val updatedBy: String = "member", // "member" or "owner"
    val timestamp: Long = System.currentTimeMillis()
)

@Keep
data class MonthlyPayment(
    val month: String = "",
    val amount: Int = 0,
    val status: String = "Pending",
    val proofUrl: String = ""
)

@Keep
data class ActivityLog(
    val id: String = "",
    val message: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val isRead: Boolean = false
)
