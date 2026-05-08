package com.mess.app.user.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mess.app.user.model.ActivityLog
import com.mess.app.user.repository.FirebaseRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class NotificationsViewModel(
    private val repository: FirebaseRepository,
    private val userId: String
) : ViewModel() {

    private val _notifications = MutableStateFlow<List<ActivityLog>>(emptyList())
    val notifications = _notifications.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()

    init {
        loadNotifications()
    }

    fun loadNotifications() {
        viewModelScope.launch {
            _isLoading.value = true
            repository.observeActivityLogs(userId).collect { logs ->
                _notifications.value = logs
                _isLoading.value = false
            }
        }
    }
}
