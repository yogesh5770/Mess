package com.mess.app.user.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mess.app.user.model.MonthlyPayment
import com.mess.app.user.repository.FirebaseRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class PaymentViewModel(
    private val repository: FirebaseRepository,
    private val userId: String
) : ViewModel() {
    private val _paymentInfo = MutableStateFlow<MonthlyPayment?>(null)
    val paymentInfo = _paymentInfo.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()

    private val _currentMonth = MutableStateFlow(getCurrentMonthString())
    val currentMonth = _currentMonth.asStateFlow()

    init {
        observePaymentInfo()
    }

    private fun getCurrentMonthString(): String {
        return SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())
    }

    private fun observePaymentInfo() {
        viewModelScope.launch {
            _currentMonth.collect { month ->
                _isLoading.value = true
                repository.observePaymentForMonth(userId, month).collect { record ->
                    _paymentInfo.value = record
                    _isLoading.value = false
                }
            }
        }
    }

    fun loadPaymentInfo() {
        // Handled by observation
        observePaymentInfo()
    }

    fun uploadProof(context: android.content.Context, amount: Int, imageUri: String) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = repository.uploadPaymentProof(context, userId, _currentMonth.value, amount, imageUri)
            if (result.isSuccess) {
                loadPaymentInfo()
            }
            _isLoading.value = false
        }
    }

    fun verifyUpiPayment() {
        viewModelScope.launch {
            _isLoading.value = true
            val result = repository.verifyUpiPayment(userId, _currentMonth.value)
            if (result.isSuccess) {
                loadPaymentInfo()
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
        loadPaymentInfo()
    }
}
