@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.example.documed.ui.screens.evolutions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.documed.domain.model.Evolution
import com.example.documed.domain.model.EvolutionImage
import com.example.documed.domain.repository.AuthRepository
import com.example.documed.domain.repository.EvolutionRepository
import com.example.documed.domain.repository.StorageRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class EvolutionViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val evolutionRepository: EvolutionRepository,
    private val storageRepository: StorageRepository
) : ViewModel() {

    private val currentClientId = MutableStateFlow("")

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    val evolutions: StateFlow<List<Evolution>> = currentClientId
        .filter { it.isNotEmpty() }
        .flatMapLatest { cid ->
            authRepository.observeCurrentTenant().flatMapLatest { tenant ->
                val tenantId = tenant?.tenantId ?: ""
                if (tenantId.isNotEmpty()) evolutionRepository.getEvolutions(tenantId, cid) else flowOf(emptyList())
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun loadForClient(clientId: String) {
        currentClientId.value = clientId
    }

    fun addEvolution(
        clientId: String,
        reason: String,
        notes: String,
        metrics: Map<String, Any>,
        imageUris: List<String>,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            try {
                val tenantId = authRepository.getCurrentTenant().getOrNull()?.tenantId ?: return@launch
                val uploadedImages = mutableListOf<EvolutionImage>()

                for (uriStr in imageUris) {
                    val result = storageRepository.uploadEvolutionImage(tenantId, clientId, uriStr)
                    result.getOrNull()?.let { uploadedImages.add(it) }
                }

                val newEvo = Evolution(
                    reason = reason,
                    notes = notes,
                    metrics = metrics,
                    images = uploadedImages
                )
                evolutionRepository.addEvolution(tenantId, clientId, newEvo)
                onDone()
            } finally {
                _isSaving.value = false
            }
        }
    }
}
