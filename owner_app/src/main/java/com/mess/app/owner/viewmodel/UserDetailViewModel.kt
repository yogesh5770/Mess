package com.mess.app.owner.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mess.app.owner.model.MealRecord
import com.mess.app.owner.model.User
import com.mess.app.owner.repository.OwnerRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class UserDetailViewModel(
    private val repository: OwnerRepository,
    private val userId: String
) : ViewModel() {
    private val _user = MutableStateFlow<User?>(null)
    val user: StateFlow<User?> = _user.asStateFlow()

    private val _mealHistory = MutableStateFlow<List<MealRecord>>(emptyList())
    val mealHistory: StateFlow<List<MealRecord>> = _mealHistory.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _currentMonth = MutableStateFlow(getCurrentMonthString())
    val currentMonth: StateFlow<String> = _currentMonth.asStateFlow()

    private val _monthlyBill = MutableStateFlow<com.mess.app.owner.model.MonthlyPayment?>(null)
    val monthlyBill: StateFlow<com.mess.app.owner.model.MonthlyPayment?> = _monthlyBill.asStateFlow()

    init {
        loadUserDetails()
        observeMonthlyData()
    }

    private fun getCurrentMonthString(): String {
        return SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())
    }

    private fun loadUserDetails() {
        viewModelScope.launch {
            _isLoading.value = true
            val user = repository.getUserById(userId)
            _user.value = user
            _isLoading.value = false
        }
    }

    private fun observeMonthlyData() {
        viewModelScope.launch {
            _currentMonth.collect { month ->
                _isLoading.value = true
                
                // Observe History
                launch {
                    repository.observeUserHistory(userId, month).collect { history ->
                        _mealHistory.value = history
                        _isLoading.value = false
                    }
                }
                
                // Observe Bill
                launch {
                    repository.observeUserMonthlyBill(userId, month).collect { bill ->
                        _monthlyBill.value = bill
                    }
                }
            }
        }
    }

    fun toggleMeal(mealType: String, newState: Boolean) {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        viewModelScope.launch {
            val userName = _user.value?.name ?: "User"
            repository.updateMealState(userId, userName, today, mealType, newState)
        }
    }

    fun changeMonth(offset: Int) {
        val currentFormat = SimpleDateFormat("yyyy-MM", Locale.getDefault())
        val date = currentFormat.parse(_currentMonth.value) ?: return
        val calendar = Calendar.getInstance()
        calendar.time = date
        calendar.add(Calendar.MONTH, offset)
        _currentMonth.value = currentFormat.format(calendar.time)
    }
}
