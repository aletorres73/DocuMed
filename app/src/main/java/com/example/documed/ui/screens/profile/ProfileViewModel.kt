package com.example.documed.ui.screens.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.documed.domain.model.BusinessCategory
import com.example.documed.domain.model.Tenant
import com.example.documed.domain.model.User
import com.example.documed.domain.repository.AuthRepository
import com.example.documed.domain.repository.UserRepository
import com.example.documed.util.AnalyticsService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val analyticsService: AnalyticsService
) : ViewModel() {

    val currentTenant: StateFlow<Tenant?> = authRepository.observeCurrentTenant()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val currentUserProfile: StateFlow<User?> = authRepository.observeCurrentTenant()
        .flatMapLatest { tenant ->
            val uid = tenant?.ownerId ?: authRepository.currentUserId
            if (uid.isNullOrEmpty()) flowOf(null) else userRepository.observeUserProfile(uid)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    fun onCategorySelected(category: BusinessCategory) {
        viewModelScope.launch {
            authRepository.updateBusinessCategory(category)
            analyticsService.logEvent("category_updated", mapOf("category" to category.id))
        }
    }

    fun updateBusinessName(name: String) {
        if (name.isNotBlank()) {
            viewModelScope.launch {
                authRepository.updateBusinessName(name.trim())
                analyticsService.logEvent("business_name_updated", mapOf("name" to name.trim()))
            }
        }
    }

    fun updateUserProfile(name: String, lastName: String) {
        val uid = authRepository.currentUserId ?: return
        viewModelScope.launch {
            userRepository.updateUserProfile(uid, name.trim(), lastName.trim())
            analyticsService.logEvent("user_profile_updated", mapOf("uid" to uid))
        }
    }

    fun logout() {
        viewModelScope.launch {
            analyticsService.logEvent("user_logged_out")
            authRepository.logout()
        }
    }
}
