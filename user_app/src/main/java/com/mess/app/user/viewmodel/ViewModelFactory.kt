package com.mess.app.user.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.mess.app.user.repository.FirebaseRepository
import com.mess.app.user.repository.UserPreference
import android.content.Context

class ViewModelFactory(
    private val repository: FirebaseRepository,
    private val userPreference: UserPreference? = null,
    private val userId: String? = null,
    private val deviceId: String = "",
    private val appContext: Context? = null
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(UserViewModel::class.java) -> {
                UserViewModel(repository, userPreference!!, deviceId, appContext!!) as T
            }
            modelClass.isAssignableFrom(HomeViewModel::class.java) -> {
                HomeViewModel(repository, userId!!) as T
            }
            modelClass.isAssignableFrom(UsageViewModel::class.java) -> {
                UsageViewModel(repository, userId!!) as T
            }
            modelClass.isAssignableFrom(NotificationsViewModel::class.java) -> {
                NotificationsViewModel(repository, userId!!) as T
            }
            modelClass.isAssignableFrom(PaymentViewModel::class.java) -> {
                PaymentViewModel(repository, userId!!) as T
            }
            else -> throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
