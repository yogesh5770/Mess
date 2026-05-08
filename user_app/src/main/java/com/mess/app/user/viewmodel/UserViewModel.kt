package com.mess.app.user.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mess.app.user.model.User
import com.mess.app.user.notification.NotificationScheduler
import com.mess.app.user.repository.FirebaseRepository
import com.mess.app.user.repository.UserPreference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID
import com.onesignal.OneSignal

class UserViewModel(
    private val repository: FirebaseRepository,
    private val userPreference: UserPreference,
    private val deviceId: String,
    private val appContext: Context
) : ViewModel() {

    private val _userId = MutableStateFlow<String?>(null)
    val userId: StateFlow<String?> = _userId.asStateFlow()

    private val _isRegistering = MutableStateFlow(false)
    val isRegistering: StateFlow<Boolean> = _isRegistering.asStateFlow()

    private val _appConfig = MutableStateFlow<com.mess.app.user.repository.AppConfig?>(null)
    val appConfig: StateFlow<com.mess.app.user.repository.AppConfig?> = _appConfig.asStateFlow()

    init {
        checkAppUpdate()
        viewModelScope.launch {
            val savedId = userPreference.userId.first()
            if (savedId != null) {
                _userId.value = savedId
                onUserLoggedIn(savedId)
                startUserObservation(savedId)
            } else {
                // Try recovery after reinstall
                val existingUser = repository.findUserByDeviceId(deviceId)
                if (existingUser != null) {
                    userPreference.saveUserId(existingUser.userId)
                    _userId.value = existingUser.userId
                    onUserLoggedIn(existingUser.userId)
                    startUserObservation(existingUser.userId)
                }
            }
        }
    }

    private fun checkAppUpdate() {
        viewModelScope.launch {
            repository.observeAppConfig().collect { config ->
                _appConfig.value = config
            }
        }
    }

    private fun onUserLoggedIn(id: String) {
        // Log in to OneSignal so we can target notifications specifically to this user
        OneSignal.login(id)

        // Save userId for background notification worker & schedule it
        NotificationScheduler.saveUserId(appContext, id)
        NotificationScheduler.schedule(appContext)
        
        // Start live notification observer for instant system notifications
        startNotificationObserver(id)
    }

    private fun startNotificationObserver(id: String) {
        viewModelScope.launch {
            repository.observeActivityLogs(id).collect { logs ->
                // Show system notification for each unread activity
                for (log in logs) {
                    if (!log.isRead && log.message.isNotEmpty()) {
                        com.mess.app.user.notification.NotificationHelper.showNotification(
                            appContext,
                            log.message,
                            log.timestamp.toInt() // Unique ID per notification
                        )
                    }
                }
            }
        }
    }

    private fun startUserObservation(id: String) {
        viewModelScope.launch {
            repository.observeUserStatus(id).collect { exists ->
                if (!exists) {
                    // USER WAS DELETED BY OWNER!
                    OneSignal.logout()
                    // Clear local data and logout
                    userPreference.clear()
                    NotificationScheduler.clearUserId(appContext)
                    _userId.value = null
                }
            }
        }
    }

    private val _registrationError = MutableStateFlow<String?>(null)
    val registrationError: StateFlow<String?> = _registrationError.asStateFlow()

    fun clearError() {
        _registrationError.value = null
    }

    fun registerUser(name: String, phone: String, onComplete: () -> Unit) {
        viewModelScope.launch {
            _isRegistering.value = true
            _registrationError.value = null
            
            // Check if phone already exists
            val existingUserPhone = repository.findUserByPhone(phone)
            if (existingUserPhone != null) {
                if (existingUserPhone.name.equals(name, ignoreCase = true)) {
                    // It's the same person reinstalling/switching phones. Allow it.
                    val updatedUser = existingUserPhone.copy(deviceId = deviceId)
                    val result = repository.registerUser(updatedUser)
                    if (result.isSuccess) {
                        userPreference.saveUserId(updatedUser.userId)
                        _userId.value = updatedUser.userId
                        onUserLoggedIn(updatedUser.userId)
                        startUserObservation(updatedUser.userId)
                        onComplete()
                    } else {
                        _registrationError.value = "Failed to synchronize profile. Please try again."
                    }
                } else {
                    // Someone else's phone number
                    _registrationError.value = "This phone number is already taken. Please use a different phone number."
                }
                _isRegistering.value = false
                return@launch
            }

            // Check if name already exists
            val existingUserName = repository.findUserByName(name)
            if (existingUserName != null) {
                _registrationError.value = "Name already exists! Please add an initial or last name for difference (e.g., '$name A')."
                _isRegistering.value = false
                return@launch
            }

            val id = UUID.randomUUID().toString()
            val user = User(userId = id, name = name, phone = phone, deviceId = deviceId)
            
            val result = repository.registerUser(user)
            if (result.isSuccess) {
                userPreference.saveUserId(id)
                _userId.value = id
                onUserLoggedIn(id)
                startUserObservation(id)
                onComplete()
            }
            _isRegistering.value = false
        }
    }
}
