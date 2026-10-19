@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.example.documed.ui.screens.clients

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.documed.data.dictionary.TermDictionaryProvider
import com.example.documed.domain.model.BusinessCategory
import com.example.documed.domain.model.Client
import com.example.documed.domain.model.TermDictionary
import com.example.documed.domain.repository.AuthRepository
import com.example.documed.domain.repository.ClientRepository
import com.example.documed.domain.repository.StorageRepository
import com.example.documed.util.AppLogger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ClientViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val clientRepository: ClientRepository,
    private val storageRepository: StorageRepository,
    private val dictionaryProvider: TermDictionaryProvider
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    val query: StateFlow<String> = searchQuery.asStateFlow()

    private val _tenantId = MutableStateFlow("")

    val dictionary: StateFlow<TermDictionary> = authRepository.observeCurrentTenant().map { tenant ->
        val cat = tenant?.businessCategory ?: BusinessCategory.PODIATRY
        dictionaryProvider.getDictionary(cat)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = dictionaryProvider.getDictionary(BusinessCategory.PODIATRY)
    )

    val clients: StateFlow<List<Client>> = combine(
        authRepository.observeCurrentTenant(),
        searchQuery
    ) { tenant, q ->
        Pair(tenant?.tenantId ?: "", q)
    }.flatMapLatest { (tid, q) ->
        if (tid.isEmpty()) flowOf(emptyList())
        else clientRepository.getClients(tid).map { list ->
            if (q.isBlank()) list
            else {
                val cleanQuery = q.trim().lowercase().replace(".", "").replace("-", "")
                list.filter { client ->
                    val cleanId = client.identification.replace(".", "").replace("-", "").lowercase()
                    val cleanPhone = client.phone.replace(" ", "").replace("-", "").replace("+", "")
                    client.fullName.contains(q, ignoreCase = true) ||
                            client.phone.contains(q) ||
                            cleanPhone.contains(cleanQuery) ||
                            client.identification.contains(q, ignoreCase = true) ||
                            cleanId.contains(cleanQuery)
                }
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    init {
        AppLogger.i("ClientViewModel", "Inicializando ClientViewModel")
        viewModelScope.launch {
            val tenant = authRepository.getCurrentTenant().getOrNull()
            if (tenant != null) {
                AppLogger.d("ClientViewModel", "TenantId obtenido correctamente: ${tenant.tenantId}")
                _tenantId.value = tenant.tenantId
            } else {
                AppLogger.e("ClientViewModel", "Error al obtener TenantId. El usuario actual no tiene tenant.")
            }
        }
    }

    fun onSearchQueryChange(newQuery: String) {
        searchQuery.value = newQuery
    }

    fun saveClient(client: Client, onDone: () -> Unit) {
        viewModelScope.launch {
            AppLogger.d("ClientViewModel", "Iniciando proceso de guardar cliente: ${client.fullName}")
            val currentTenantId = _tenantId.value
            if (currentTenantId.isEmpty()) {
                AppLogger.e("ClientViewModel", "Error al guardar cliente: TenantId está vacío. El cliente NO se guardará.")
                return@launch
            }
            
            // Si la foto es un URI local (emulador o dispositivo), no la guardamos directamente en Firestore
            // Primero la subimos a Firebase Storage.
            val isLocalUri = client.photoUrl.startsWith("content://") || client.photoUrl.startsWith("file://")
            
            // Primero guardamos para obtener el ID si es un cliente nuevo
            val result = clientRepository.saveClient(currentTenantId, client)
            if (result.isSuccess) {
                val savedClientId = result.getOrNull() ?: client.clientId
                AppLogger.i("ClientViewModel", "Cliente guardado exitosamente con ID: $savedClientId")
                
                // Si había una foto local pendiente de subir, la subimos ahora
                if (isLocalUri) {
                    AppLogger.d("ClientViewModel", "Subiendo foto local a Storage...")
                    val uploadRes = storageRepository.uploadClientPhoto(currentTenantId, savedClientId, client.photoUrl)
                    uploadRes.onSuccess { uploadedUrl ->
                        AppLogger.d("ClientViewModel", "Foto subida. Actualizando cliente con nueva URL: $uploadedUrl")
                        // Actualizamos el cliente con la URL remota
                        clientRepository.saveClient(currentTenantId, client.copy(clientId = savedClientId, photoUrl = uploadedUrl))
                    }.onFailure {
                        AppLogger.e("ClientViewModel", "Error al subir la foto a Storage", it)
                    }
                }
                
                onDone()
            } else {
                AppLogger.e("ClientViewModel", "Error al guardar el cliente en Firebase", result.exceptionOrNull())
            }
        }
    }

    fun updateClientPhoto(client: Client, imageUri: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val uploadRes = storageRepository.uploadClientPhoto(_tenantId.value, client.clientId, imageUri)
            val photoUrl = uploadRes.getOrDefault(imageUri)
            val updated = client.copy(photoUrl = photoUrl)
            clientRepository.saveClient(_tenantId.value, updated)
            onDone(photoUrl)
        }
    }

    suspend fun getClientById(clientId: String): Client? {
        return clientRepository.getClientById(_tenantId.value, clientId).getOrNull()
    }

    fun deleteClient(clientId: String, onDone: () -> Unit) {
        viewModelScope.launch {
            val currentTenantId = _tenantId.value
            if (currentTenantId.isNotEmpty()) {
                val result = clientRepository.deleteClient(currentTenantId, clientId)
                if (result.isSuccess) {
                    AppLogger.i("ClientViewModel", "Cliente eliminado exitosamente: $clientId")
                    onDone()
                } else {
                    AppLogger.e("ClientViewModel", "Error al eliminar el cliente", result.exceptionOrNull())
                }
            }
        }
    }
}
