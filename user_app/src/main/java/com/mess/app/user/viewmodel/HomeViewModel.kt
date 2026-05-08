package com.mess.app.user.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mess.app.user.model.MealRecord
import com.mess.app.user.model.MonthlyPayment
import com.mess.app.user.repository.FirebaseRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class HomeViewModel(
    private val repository: FirebaseRepository,
    private val userId: String
) : ViewModel() {

    private val _todayMeal = MutableStateFlow(MealRecord())
    val todayMeal: StateFlow<MealRecord> = _todayMeal.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _pendingBillAmount = MutableStateFlow<Int?>(null)
    val pendingBillAmount: StateFlow<Int?> = _pendingBillAmount.asStateFlow()

    private val _hasAnyBill = MutableStateFlow(false)
    val hasAnyBill: StateFlow<Boolean> = _hasAnyBill.asStateFlow()

    private val _isCurrentMonthBilled = MutableStateFlow(false)
    val isCurrentMonthBilled: StateFlow<Boolean> = _isCurrentMonthBilled.asStateFlow()

    private val _activeBills = MutableStateFlow<List<com.mess.app.user.model.MonthlyPayment>>(emptyList())
    val activeBills: StateFlow<List<com.mess.app.user.model.MonthlyPayment>> = _activeBills.asStateFlow()

    private val _isTodayLocked = MutableStateFlow(false)
    val isTodayLocked: StateFlow<Boolean> = _isTodayLocked.asStateFlow()

    private val _liveUsageAmount = MutableStateFlow(0)
    val liveUsageAmount: StateFlow<Int> = _liveUsageAmount.asStateFlow()

    private val _isNonVegAvailable = MutableStateFlow(false)
    val isNonVegAvailable: StateFlow<Boolean> = _isNonVegAvailable.asStateFlow()

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    private fun getTodayDate() = dateFormat.format(Date())

    init {
        loadTodayMeal()
        checkPendingBills()
        loadLiveUsage()
        checkTodayLockStatus()
        observeNonVegAvailability()
    }

    private fun observeNonVegAvailability() {
        viewModelScope.launch {
            repository.observeNonVegAvailable(getTodayDate()).collect { available ->
                _isNonVegAvailable.value = available
                
                // If owner disables it, and user had it selected, revert their selection to regular lunch
                if (!available && _todayMeal.value.nonVeg) {
                    toggleMeal("lunch", true, false)
                }
            }
        }
    }

    private fun checkTodayLockStatus() {
        val calendar = Calendar.getInstance()
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        // If hour is 0 (midnight next day) or if we want logic for 11:59PM
        // Actually, just checking if current time is after a certain threshold if needed,
        // but typically "locking food for that day" means once the date changes.
        // If the user says "locked after 11:59", that means on the SAME day it's open, 
        // but once it's the NEXT day it's locked.
        // We'll calculate if the viewed meal date is in the past.
    }

    private fun loadLiveUsage() {
        viewModelScope.launch {
            val currentMonth = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())
            repository.observeMonthlyUsage(userId, currentMonth).collect { usage ->
                _liveUsageAmount.value = usage.sumOf { it.cost }
            }
        }
    }

    private fun checkPendingBills() {
        viewModelScope.launch {
            val calendar = Calendar.getInstance()
            val currentMonth = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(calendar.time)
            
            calendar.add(Calendar.MONTH, -1)
            val lastMonth = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(calendar.time)
            
            // Observe current month bill
            launch {
                repository.observePaymentForMonth(userId, currentMonth).collect { bill ->
                    _isCurrentMonthBilled.value = bill != null
                    updateActiveBills(currentMonth, bill)
                }
            }
            
            // Observe last month bill
            launch {
                repository.observePaymentForMonth(userId, lastMonth).collect { bill ->
                    updateActiveBills(lastMonth, bill)
                }
            }
        }
    }

    private fun updateActiveBills(month: String, bill: com.mess.app.user.model.MonthlyPayment?) {
        val currentList = _activeBills.value.toMutableList()
        currentList.removeAll { it.month == month }
        if (bill != null && bill.status != "Paid") {
            currentList.add(bill.copy(month = month))
        }
        _activeBills.value = currentList.sortedByDescending { it.month }
        
        _hasAnyBill.value = _activeBills.value.isNotEmpty()
        
        val pending = _activeBills.value.find { it.status == "Pending" || it.status == "Rejected" }
        _pendingBillAmount.value = pending?.amount
    }

    private fun loadTodayMeal() {
        viewModelScope.launch {
            val today = getTodayDate()
            _isLoading.value = true
            repository.observeMealForDate(userId, today).collect { record ->
                _todayMeal.value = record
                
                // USER can only edit today's meal.
                // Past days are locked automatically in this ViewModel
                // though the Owner app can still edit them if needed.
                _isTodayLocked.value = false // We are always loading "today" here
                
                _isLoading.value = false
            }
        }
    }

    fun toggleMeal(type: String, checked: Boolean, nonVeg: Boolean = false) {
        if (_isCurrentMonthBilled.value) return 

        val current = _todayMeal.value
        val newNonVeg = if (type == "lunch") nonVeg else if (!current.lunch) false else current.nonVeg
        
        val updated = when (type) {
            "breakfast" -> current.copy(breakfast = checked)
            "lunch" -> current.copy(lunch = checked, nonVeg = newNonVeg)
            "dinner" -> current.copy(dinner = checked)
            else -> current
        }
        
        _todayMeal.value = updated
        saveMeal(updated)
    }

    fun updateGuests(type: String, delta: Int, isNonVeg: Boolean = false) {
        if (_isCurrentMonthBilled.value) return 

        val current = _todayMeal.value
        val updated = when (type) {
            "breakfast" -> current.copy(breakfastGuests = (current.breakfastGuests + delta).coerceAtLeast(0))
            "lunch" -> {
                if (isNonVeg) {
                    current.copy(lunchGuestsNonVeg = (current.lunchGuestsNonVeg + delta).coerceAtLeast(0))
                } else {
                    current.copy(lunchGuestsVeg = (current.lunchGuestsVeg + delta).coerceAtLeast(0))
                }
            }
            "dinner" -> current.copy(dinnerGuests = (current.dinnerGuests + delta).coerceAtLeast(0))
            else -> current
        }
        
        _todayMeal.value = updated
        saveMeal(updated)
    }

    fun toggleExtras(type: String, checked: Boolean) {
        if (_isCurrentMonthBilled.value) return

        val current = _todayMeal.value
        val updated = when (type) {
            "breakfast" -> current.copy(breakfastExtras = checked)
            "lunch" -> current.copy(lunchExtras = checked)
            "dinner" -> current.copy(dinnerExtras = checked)
            else -> current
        }
        
        _todayMeal.value = updated
        saveMeal(updated)
    }

    fun updateGuestExtras(type: String, delta: Int) {
        if (_isCurrentMonthBilled.value) return 

        val current = _todayMeal.value
        val updated = when (type) {
            "breakfast" -> current.copy(breakfastGuestExtras = (current.breakfastGuestExtras + delta).coerceAtLeast(0))
            "lunch" -> current.copy(lunchGuestExtras = (current.lunchGuestExtras + delta).coerceAtLeast(0))
            "dinner" -> current.copy(dinnerGuestExtras = (current.dinnerGuestExtras + delta).coerceAtLeast(0))
            else -> current
        }
        
        _todayMeal.value = updated
        saveMeal(updated)
    }

    private fun saveMeal(meal: MealRecord) {
        viewModelScope.launch {
            repository.markMeal(
                userId = userId,
                date = getTodayDate(),
                breakfast = meal.breakfast,
                breakfastGuests = meal.breakfastGuests,
                breakfastExtras = meal.breakfastExtras,
                breakfastGuestExtras = meal.breakfastGuestExtras,
                lunch = meal.lunch,
                lunchGuestsVeg = meal.lunchGuestsVeg,
                lunchGuestsNonVeg = meal.lunchGuestsNonVeg,
                lunchExtras = meal.lunchExtras,
                lunchGuestExtras = meal.lunchGuestExtras,
                dinner = meal.dinner,
                dinnerGuests = meal.dinnerGuests,
                dinnerExtras = meal.dinnerExtras,
                dinnerGuestExtras = meal.dinnerGuestExtras,
                nonVeg = meal.nonVeg
            )
            loadLiveUsage()
        }
    }
}
