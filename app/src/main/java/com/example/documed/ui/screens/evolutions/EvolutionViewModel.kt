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

    val hasMore: StateFlow<Boolean> = currentClientId
        .filter { it.isNotEmpty() }
        .flatMapLatest { cid ->
            authRepository.observeCurrentTenant().flatMapLatest { tenant ->
                val tenantId = tenant?.tenantId ?: ""
                if (tenantId.isNotEmpty()) evolutionRepository.hasMoreEvolutions(tenantId, cid) else flowOf(false)
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    val isLoadingMore: StateFlow<Boolean> = currentClientId
        .filter { it.isNotEmpty() }
        .flatMapLatest { cid ->
            authRepository.observeCurrentTenant().flatMapLatest { tenant ->
                val tenantId = tenant?.tenantId ?: ""
                if (tenantId.isNotEmpty()) evolutionRepository.isLoadingMoreEvolutions(tenantId, cid) else flowOf(false)
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    fun loadForClient(clientId: String) {
        currentClientId.value = clientId
    }

    fun loadMore() {
        val cid = currentClientId.value
        if (cid.isEmpty()) return
        viewModelScope.launch {
            val tenantId = authRepository.getCurrentTenant().getOrNull()?.tenantId ?: return@launch
            evolutionRepository.loadMoreEvolutions(tenantId, cid)
        }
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
                    result.onSuccess { 
                        uploadedImages.add(it)
                    }.onFailure {
                        it.printStackTrace() // Ignoramos el fallo para no bloquear el guardado, pero loggeamos
                    }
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
    
    suspend fun getEvolutionById(clientId: String, evolutionId: String): Evolution? {
        val tenantId = authRepository.getCurrentTenant().getOrNull()?.tenantId ?: return null
        return evolutionRepository.getEvolutionById(tenantId, clientId, evolutionId).getOrNull()
    }
    
    fun updateEvolution(
        clientId: String,
        evolutionId: String,
        originalEvolution: Evolution,
        reason: String,
        notes: String,
        metrics: Map<String, Any>,
        newImageUris: List<String>,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            try {
                val tenantId = authRepository.getCurrentTenant().getOrNull()?.tenantId ?: return@launch
                val uploadedImages = mutableListOf<EvolutionImage>()
                
                // Keep original images that are not local URIs
                uploadedImages.addAll(originalEvolution.images)

                // Upload new local URIs
                for (uriStr in newImageUris) {
                    // Solo subimos las que son locales (content:// o file://)
                    if (uriStr.startsWith("content://") || uriStr.startsWith("file://")) {
                        val result = storageRepository.uploadEvolutionImage(tenantId, clientId, uriStr)
                        result.onSuccess { 
                            uploadedImages.add(it)
                        }.onFailure {
                            it.printStackTrace()
                        }
                    }
                }

                val updatedEvo = originalEvolution.copy(
                    reason = reason,
                    notes = notes,
                    metrics = metrics,
                    images = uploadedImages
                )
                evolutionRepository.updateEvolution(tenantId, clientId, updatedEvo)
                onDone()
            } finally {
                _isSaving.value = false
            }
        }
    }
    
    fun deleteEvolution(clientId: String, evolution: Evolution, onDone: () -> Unit) {
        viewModelScope.launch {
            val tenantId = authRepository.getCurrentTenant().getOrNull()?.tenantId ?: return@launch
            
            // 1. Clean up images from Storage
            evolution.images.forEach { image ->
                storageRepository.deleteEvolutionImage(image.original)
                if (image.thumbnail != image.original) {
                    storageRepository.deleteEvolutionImage(image.thumbnail)
                }
            }
            
            // 2. Delete document from Firestore
            evolutionRepository.deleteEvolution(tenantId, clientId, evolution.evolutionId)
            onDone()
        }
    }
}
