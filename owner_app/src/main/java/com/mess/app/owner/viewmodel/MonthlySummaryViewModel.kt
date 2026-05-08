package com.mess.app.owner.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mess.app.owner.model.MonthlyPayment
import com.mess.app.owner.repository.OwnerRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class MonthlySummaryViewModel(private val repository: OwnerRepository) : ViewModel() {
    private val _userBills = MutableStateFlow<List<MonthlyPayment>>(emptyList())
    val userBills: StateFlow<List<MonthlyPayment>> = _userBills.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _currentMonth = MutableStateFlow(getCurrentMonthString())
    val currentMonth: StateFlow<String> = _currentMonth.asStateFlow()

    private val _isCurrentMonthBilled = MutableStateFlow(false)
    val isCurrentMonthBilled: StateFlow<Boolean> = _isCurrentMonthBilled.asStateFlow()

    private val _isTodayLocked = MutableStateFlow(false)
    val isTodayLocked: StateFlow<Boolean> = _isTodayLocked.asStateFlow()

    private val _isMonthProcessed = MutableStateFlow(false)
    val isMonthProcessed: StateFlow<Boolean> = _isMonthProcessed.asStateFlow()

    private val _isBillingAllowed = MutableStateFlow(false)
    val isBillingAllowed: StateFlow<Boolean> = _isBillingAllowed.asStateFlow()

    init {
        observeMonthlyUsage()
        checkBillingAllowed()
    }

    private fun getCurrentMonthString(): String {
        val calendar = Calendar.getInstance()
        return SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(calendar.time)
    }

    private fun checkBillingAllowed() {
        // Only allow clicking "Notify Users" if:
        // 1. We are looking at a month that is ALREADY OVER (not current month)
        // 2. AND bills haven't been generated yet
        val calendar = Calendar.getInstance()
        val realCurrentMonth = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(calendar.time)
        val viewMonth = _currentMonth.value
        
        // Billing is allowed if the month being viewed is strictly before the current month
        val isMonthOver = viewMonth < realCurrentMonth
        
        _isBillingAllowed.value = isMonthOver && !_isMonthProcessed.value
    }

    private fun checkAndAutoGenerateBills() {
        viewModelScope.launch {
            repository.checkAndAutoGenerateBills()
        }
    }

    private var processJob: kotlinx.coroutines.Job? = null
    private var billsJob: kotlinx.coroutines.Job? = null

    private fun observeMonthlyUsage() {
        viewModelScope.launch {
            _currentMonth.collect { month ->
                _isLoading.value = true
                
                processJob?.cancel()
                billsJob?.cancel()

                // Observe if month is processed
                processJob = viewModelScope.launch {
                    repository.isMonthProcessed(month).collect { processed ->
                        _isMonthProcessed.value = processed
                        checkBillingAllowed()
                        
                        if (!processed) {
                            // If not processed, fetch live calculated bills (current month)
                            val liveResult = repository.calculateMonthlyUsage(month)
                            if (liveResult.isSuccess) {
                                val liveBills = liveResult.getOrNull() ?: emptyList()
                                // Only update if we don't have processed bills
                                if (!_isMonthProcessed.value || liveBills.isNotEmpty()) {
                                    _userBills.value = liveBills
                                }
                            }
                            _isLoading.value = false
                        }
                    }
                }

                billsJob = viewModelScope.launch {
                    repository.observeUserBills(month).collect { bills ->
                        if (bills.isNotEmpty() || _isMonthProcessed.value) {
                            _userBills.value = bills
                            _isLoading.value = false
                        }
                        checkBillingAllowed()
                    }
                }
            }
        }
    }

    fun loadMonthlyUsage() {
        val month = _currentMonth.value
        // Force refresh live data if it's the current unprocessed month
        if (!_isMonthProcessed.value) {
            viewModelScope.launch {
                _isLoading.value = true
                val liveResult = repository.calculateMonthlyUsage(month)
                if (liveResult.isSuccess) {
                    val liveBills = liveResult.getOrNull() ?: emptyList()
                    _userBills.value = liveBills
                }
                _isLoading.value = false
            }
        }
    }

    fun changeMonth(offset: Int) {
        val currentFormat = SimpleDateFormat("yyyy-MM", Locale.getDefault())
        val date = currentFormat.parse(_currentMonth.value) ?: return
        val calendar = Calendar.getInstance()
        calendar.time = date
        calendar.add(Calendar.MONTH, offset)
        _currentMonth.value = currentFormat.format(calendar.time)
        checkBillingAllowed()
    }

    fun generateBills() {
        viewModelScope.launch {
            _isLoading.value = true
            repository.generateBills(_currentMonth.value)
            _isLoading.value = false
        }
    }

    fun deleteUser(userId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = repository.deleteUser(userId)
            if (result.isSuccess) {
                loadMonthlyUsage()
            }
            _isLoading.value = false
        }
    }
}
