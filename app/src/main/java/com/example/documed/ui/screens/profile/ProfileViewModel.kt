package com.example.documed.ui.screens.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.documed.domain.model.BusinessCategory
import com.example.documed.domain.model.Tenant
import com.example.documed.domain.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    val currentTenant: StateFlow<Tenant?> = authRepository.observeCurrentTenant()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    fun onCategorySelected(category: BusinessCategory) {
        viewModelScope.launch {
            authRepository.updateBusinessCategory(category)
        }
    }

    fun updateBusinessName(name: String) {
        if (name.isNotBlank()) {
            viewModelScope.launch {
                authRepository.updateBusinessName(name.trim())
            }
        }
    }
    
    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
        }
    }
}
