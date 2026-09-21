@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.example.documed.ui.screens.evolutions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.documed.domain.model.Evolution
import com.example.documed.domain.repository.AuthRepository
import com.example.documed.domain.repository.EvolutionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class EvolutionViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val evolutionRepository: EvolutionRepository
) : ViewModel() {

    private val currentClientId = MutableStateFlow("")

    val evolutions: StateFlow<List<Evolution>> = currentClientId
        .filter { it.isNotEmpty() }
        .flatMapLatest { cid ->
            val tenantId = authRepository.getCurrentTenant().getOrNull()?.tenantId ?: "tenant_demo"
            evolutionRepository.getEvolutions(tenantId, cid)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun loadForClient(clientId: String) {
        currentClientId.value = clientId
    }

    fun addEvolution(clientId: String, reason: String, notes: String, metrics: Map<String, Any>, onDone: () -> Unit) {
        viewModelScope.launch {
            val tenantId = authRepository.getCurrentTenant().getOrNull()?.tenantId ?: "tenant_demo"
            val newEvo = Evolution(
                reason = reason,
                notes = notes,
                metrics = metrics
            )
            evolutionRepository.addEvolution(tenantId, clientId, newEvo)
            onDone()
        }
    }
}
