package com.mess.app.owner.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mess.app.owner.model.MonthlyPayment
import com.mess.app.owner.repository.OwnerRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class VerificationViewModel(private val repository: OwnerRepository) : ViewModel() {
    private val _pendingPayments = MutableStateFlow<List<MonthlyPayment>>(emptyList())
    val pendingPayments = _pendingPayments.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()

    private val _currentMonth = MutableStateFlow(getCurrentMonthString())
    val currentMonth = _currentMonth.asStateFlow()

    init {
        observePendingPayments()
    }

    private fun getCurrentMonthString(): String {
        return SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())
    }

    private fun observePendingPayments() {
        viewModelScope.launch {
            _currentMonth.collect { month ->
                _isLoading.value = true
                repository.observeAwaitingVerification(month).collect { payments ->
                    _pendingPayments.value = payments
                    _isLoading.value = false
                }
            }
        }
    }

    fun loadPendingPayments() {
        // Handled by observation
        observePendingPayments()
    }

    fun verifyPayment(userId: String, approve: Boolean) {
        viewModelScope.launch {
            _isLoading.value = true
            val status = if (approve) "Paid" else "Rejected"
            val result = repository.updatePaymentStatus(_currentMonth.value, userId, status)
            if (result.isSuccess) {
                loadPendingPayments()
            }
            _isLoading.value = false
        }
    }

    fun changeMonth(offset: Int) {
        val currentFormat = SimpleDateFormat("yyyy-MM", Locale.getDefault())
        val date = currentFormat.parse(_currentMonth.value) ?: return
        val calendar = Calendar.getInstance()
        calendar.time = date
        calendar.add(Calendar.MONTH, offset)
        _currentMonth.value = currentFormat.format(calendar.time)
        loadPendingPayments()
    }
}
