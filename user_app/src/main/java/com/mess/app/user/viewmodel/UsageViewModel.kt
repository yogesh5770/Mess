package com.mess.app.user.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mess.app.user.model.MealRecord
import com.mess.app.user.repository.FirebaseRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class UsageViewModel(
    private val repository: FirebaseRepository,
    private val userId: String
) : ViewModel() {

    private val _currentMonth = MutableStateFlow(getCurrentMonthString())
    val currentMonth: StateFlow<String> = _currentMonth.asStateFlow()

    private val _monthlyUsage = MutableStateFlow<List<MealRecord>>(emptyList())
    val monthlyUsage: StateFlow<List<MealRecord>> = _monthlyUsage.asStateFlow()

    private val _totalCost = MutableStateFlow(0)
    val totalCost: StateFlow<Int> = _totalCost.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    init {
        viewModelScope.launch {
            _currentMonth.collect { month ->
                loadUsage(month)
            }
        }
    }

    private fun getCurrentMonthString(): String {
        return SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())
    }

    private fun loadUsage(month: String) {
        viewModelScope.launch {
            _isLoading.value = true
            repository.observeMonthlyUsage(userId, month).collect { records ->
                _monthlyUsage.value = records
                _totalCost.value = records.sumOf { it.cost }
                _isLoading.value = false
            }
        }
    }

    fun changeMonth(offset: Int) {
        val sdf = SimpleDateFormat("yyyy-MM", Locale.getDefault())
        val date = sdf.parse(_currentMonth.value) ?: return
        val calendar = Calendar.getInstance()
        calendar.time = date
        calendar.add(Calendar.MONTH, offset)
        _currentMonth.value = sdf.format(calendar.time)
    }
}
