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

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    val isLoggedIn: StateFlow<Boolean?> = authRepository.observeAuthState()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = if (authRepository.currentUserId != null) true else null
        )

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

    fun clearError() {
        _authError.value = null
    }

    fun switchCategoryForDemo(category: BusinessCategory) {
        if (authRepository is MockAuthRepository) {
            authRepository.switchCategoryForDemo(category)
            loadCurrentTenant()
        }
    }

    fun login(email: String, pass: String, onSuccess: () -> Unit) {
        if (email.isBlank() || pass.isBlank()) {
            _authError.value = "Por favor, ingresa tu correo y contraseña."
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            _authError.value = null
            val result = authRepository.login(email.trim(), pass.trim())
            _isLoading.value = false
            if (result.isSuccess) {
                _currentTenant.value = result.getOrNull()
                onSuccess()
            } else {
                val rawMsg = result.exceptionOrNull()?.message ?: ""
                _authError.value = translateAuthError(rawMsg)
            }
        }
    }

    fun register(
        name: String,
        lastName: String,
        email: String,
        pass: String,
        businessName: String,
        category: String,
        onSuccess: () -> Unit
    ) {
        val trimmedName = name.trim()
        val trimmedLastName = lastName.trim()
        val trimmedEmail = email.trim()
        val trimmedPass = pass.trim()
        val trimmedBusinessName = businessName.trim()

        if (trimmedName.isBlank() || trimmedLastName.isBlank()) {
            _authError.value = "Por favor, ingresa tu nombre y apellido."
            return
        }
        if (trimmedName.length > 100 || trimmedLastName.length > 100) {
            _authError.value = "El nombre y el apellido no pueden superar los 100 caracteres."
            return
        }
        if (trimmedEmail.isBlank() || trimmedPass.isBlank() || trimmedBusinessName.isBlank()) {
            _authError.value = "Por favor, completa todos los campos."
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            _authError.value = null
            val result = authRepository.register(
                name = trimmedName,
                lastName = trimmedLastName,
                email = trimmedEmail,
                password = trimmedPass,
                businessName = trimmedBusinessName,
                category = category
            )
            _isLoading.value = false
            if (result.isSuccess) {
                _currentTenant.value = result.getOrNull()
                onSuccess()
            } else {
                val rawMsg = result.exceptionOrNull()?.message ?: ""
                _authError.value = translateAuthError(rawMsg)
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
            _currentTenant.value = null
            _authError.value = null
        }
    }

    private fun translateAuthError(message: String): String {
        val lower = message.lowercase()
        return when {
            lower.contains("invalid-credential") ||
            lower.contains("wrong-password") ||
            lower.contains("user-not-found") ||
            lower.contains("invalid_login_credentials") ||
            lower.contains("no user record") ||
            lower.contains("identifier") ->
                "Correo o contraseña incorrectos."

            lower.contains("invalid-email") ||
            lower.contains("badly formatted") ->
                "El correo electrónico ingresado no tiene un formato válido."

            lower.contains("email-already-in-use") ||
            lower.contains("already in use") ||
            lower.contains("already exists") ->
                "El correo electrónico ya se encuentra registrado."

            lower.contains("too-many-requests") ||
            lower.contains("blocked") ||
            lower.contains("unusual activity") ->
                "Demasiados intentos fallidos. Intenta nuevamente más tarde."

            lower.contains("weak-password") ||
            lower.contains("at least 6") ->
                "La contraseña debe tener al menos 6 caracteres."

            lower.contains("network") ||
            lower.contains("connection") ||
            lower.contains("timeout") ->
                "Error de conexión a internet. Verifica tu red e intenta nuevamente."

            lower.contains("user-disabled") ||
            lower.contains("disabled") ->
                "La cuenta ha sido deshabilitada."

            else ->
                "Error de autenticación. Revisa tus datos e intenta nuevamente."
        }
    }
}
