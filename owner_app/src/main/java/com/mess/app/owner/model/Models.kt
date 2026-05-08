package com.mess.app.owner.model

import androidx.annotation.Keep

@Keep
data class User(
    val userId: String = "",
    val name: String = "",
    val phone: String = "",
    val joinedAt: Long = 0,
    val deviceId: String = ""
)

@Keep
data class MealRecord(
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
    val date: String = "",
    val updatedBy: String = "member",
    val timestamp: Long = System.currentTimeMillis()
)

@Keep
data class UserMealRecord(
    val userId: String = "",
    val userName: String = "",
    val record: MealRecord = MealRecord()
)

@Keep
data class DailySummary(
    val date: String = "",
    val breakfastCount: Int = 0,
    val lunchCount: Int = 0,
    val dinnerCount: Int = 0,
    val totalCost: Int = 0
)

@Keep
data class MonthlyPayment(
    val userId: String = "",
    val userName: String = "",
    val amount: Int = 0,
    val status: String = "Pending",
    val proofUrl: String = "",
    val approvedAt: Long = 0
)

@Keep
data class AppConfig(
    val latestVersionCode: Int = 1,
    val latestVersionName: String = "1.0",
    val updateUrl: String = "",
    val isForced: Boolean = false
)
