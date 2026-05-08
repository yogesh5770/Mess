package com.mess.app.owner.viewmodel

import androidx.lifecycle.*
import com.mess.app.owner.model.DailySummary
import com.mess.app.owner.model.UserMealRecord
import com.mess.app.owner.repository.OwnerRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class DashboardViewModel(private val repository: OwnerRepository) : ViewModel() {

    private val _dailySummary = MutableStateFlow(DailySummary())
    val dailySummary: StateFlow<DailySummary> = _dailySummary.asStateFlow()

    private val _userMeals = MutableStateFlow<List<UserMealRecord>>(emptyList())
    val userMeals: StateFlow<List<UserMealRecord>> = _userMeals.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    private val todayDate = dateFormat.format(Date())

    private val _userAppDownloadUrl = MutableStateFlow<String?>(null)
    val userAppDownloadUrl: StateFlow<String?> = _userAppDownloadUrl.asStateFlow()

    private val _isBillingComplete = MutableStateFlow(false)
    val isBillingComplete: StateFlow<Boolean> = _isBillingComplete.asStateFlow()

    private val _isNonVegAvailable = MutableStateFlow(false)
    val isNonVegAvailable: StateFlow<Boolean> = _isNonVegAvailable.asStateFlow()

    init {
        loadLiveSummary()
        fetchUserAppUrl()
        checkAndPerformAutoBilling()
        observeNonVeg()
    }

    private fun observeNonVeg() {
        viewModelScope.launch {
            repository.observeNonVegAvailable(todayDate).collect { available ->
                _isNonVegAvailable.value = available
            }
        }
    }

    fun toggleNonVegAvailable(isAvailable: Boolean) {
        viewModelScope.launch {
            repository.setNonVegAvailable(todayDate, isAvailable)
        }
    }

    private fun checkAndPerformAutoBilling() {
        viewModelScope.launch {
            val result = repository.checkAndAutoGenerateBills()
            if (result.isSuccess) {
                _isBillingComplete.value = result.getOrNull() != null
            }
        }
    }

    private fun fetchUserAppUrl() {
        viewModelScope.launch {
            _userAppDownloadUrl.value = repository.getUserAppDownloadUrl()
        }
    }

    private fun loadLiveSummary() {
        viewModelScope.launch {
            _isLoading.value = true
            repository.getLiveUserMeals(todayDate).collect { meals ->
                _userMeals.value = meals
                _dailySummary.value = DailySummary(
                    date = todayDate,
                    breakfastCount = meals.sumOf { (if (it.record.breakfast) 1 else 0) + it.record.breakfastGuests },
                    lunchCount = meals.sumOf { (if (it.record.lunch) 1 else 0) + it.record.lunchGuestsVeg + it.record.lunchGuestsNonVeg },
                    dinnerCount = meals.sumOf { (if (it.record.dinner) 1 else 0) + it.record.dinnerGuests },
                    totalCost = meals.sumOf { it.record.cost }
                )
                _isLoading.value = false
            }
        }
    }

    fun toggleMeal(userId: String, userName: String, mealType: String, newState: Boolean) {
        viewModelScope.launch {
            repository.updateMealState(userId, userName, todayDate, mealType, newState)
        }
    }

    fun toggleExtras(userId: String, mealType: String, newState: Boolean) {
        viewModelScope.launch {
            repository.updateExtrasState(userId, todayDate, mealType, newState)
        }
    }

    fun updateGuestCount(userId: String, mealType: String, delta: Int, isNonVeg: Boolean = false) {
        viewModelScope.launch {
            repository.updateGuestCount(userId, todayDate, mealType, delta, isNonVeg)
        }
    }

    fun updateGuestExtras(userId: String, mealType: String, delta: Int) {
        viewModelScope.launch {
            repository.updateGuestExtras(userId, todayDate, mealType, delta)
        }
    }

    fun notifyUsers() {
        viewModelScope.launch {
            val calendar = Calendar.getInstance()
            calendar.add(Calendar.MONTH, -1)
            val lastMonth = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(calendar.time)
            repository.notifyUsersOfNewBill(lastMonth)
        }
    }
}
