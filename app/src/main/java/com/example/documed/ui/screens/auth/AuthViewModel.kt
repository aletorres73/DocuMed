package com.example.documed.ui.screens.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.documed.data.dictionary.TermDictionaryProvider
import com.example.documed.data.repository.mock.MockAuthRepository
import com.example.documed.domain.model.BusinessCategory
import com.example.documed.domain.model.Tenant
import com.example.documed.domain.model.TermDictionary
import com.example.documed.domain.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val dictionaryProvider: TermDictionaryProvider
) : ViewModel() {

    private val _currentTenant = MutableStateFlow<Tenant?>(null)
    val currentTenant: StateFlow<Tenant?> = _currentTenant.asStateFlow()

    val currentDictionary: StateFlow<TermDictionary> = _currentTenant.map { tenant ->
        val category = tenant?.businessCategory ?: BusinessCategory.PODIATRY
        dictionaryProvider.getDictionary(category)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = dictionaryProvider.getDictionary(BusinessCategory.PODIATRY)
    )

    init {
        loadCurrentTenant()
    }

    fun loadCurrentTenant() {
        viewModelScope.launch {
            _currentTenant.value = authRepository.getCurrentTenant().getOrNull()
        }
    }

    fun switchCategoryForDemo(category: BusinessCategory) {
        if (authRepository is MockAuthRepository) {
            authRepository.switchCategoryForDemo(category)
            loadCurrentTenant()
        }
    }

    fun login(email: String, pass: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            val result = authRepository.login(email, pass)
            if (result.isSuccess) {
                _currentTenant.value = result.getOrNull()
                onSuccess()
            }
        }
    }

    fun register(email: String, pass: String, businessName: String, category: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            val result = authRepository.register(email, pass, businessName, category)
            if (result.isSuccess) {
                _currentTenant.value = result.getOrNull()
                onSuccess()
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
            _currentTenant.value = null
        }
    }
}
