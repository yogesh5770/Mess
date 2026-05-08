package com.mess.app.owner.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mess.app.owner.model.MonthlyPayment
import com.mess.app.owner.repository.OwnerRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PaymentHistoryViewModel(private val repository: OwnerRepository) : ViewModel() {
    
    private val _history = MutableStateFlow<Map<String, List<MonthlyPayment>>>(emptyMap())
    val history: StateFlow<Map<String, List<MonthlyPayment>>> = _history.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    init {
        loadHistory()
    }

    private fun loadHistory() {
        viewModelScope.launch {
            repository.observeAllPaidHistory().collect { data ->
                _history.value = data
                _isLoading.value = false
            }
        }
    }
}
