@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.example.documed.ui.screens.clients

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.documed.data.dictionary.TermDictionaryProvider
import com.example.documed.domain.model.BusinessCategory
import com.example.documed.domain.model.Client
import com.example.documed.domain.model.SubscriptionConfig
import com.example.documed.domain.model.TermDictionary
import com.example.documed.domain.repository.AuthRepository
import com.example.documed.domain.repository.ClientRepository
import com.example.documed.domain.repository.StorageRepository
import com.example.documed.domain.repository.SubscriptionRepository
import com.example.documed.domain.repository.UserRepository
import com.example.documed.domain.service.QuotaCheckResult
import com.example.documed.domain.service.UsageQuotaService
import com.example.documed.util.AppLogger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ClientViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val subscriptionRepository: SubscriptionRepository,
    private val clientRepository: ClientRepository,
    private val storageRepository: StorageRepository,
    private val dictionaryProvider: TermDictionaryProvider,
    private val usageQuotaService: UsageQuotaService
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    val query: StateFlow<String> = searchQuery.asStateFlow()

    private val _tenantId = MutableStateFlow("")

    private val _quotaError = MutableStateFlow<QuotaCheckResult.LimitReached?>(null)
    val quotaError: StateFlow<QuotaCheckResult.LimitReached?> = _quotaError.asStateFlow()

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
            authRepository.observeCurrentTenant().collect { tenant ->
                if (tenant != null) {
                    AppLogger.d("ClientViewModel", "TenantId obtenido correctamente: ${tenant.tenantId}")
                    _tenantId.value = tenant.tenantId
                } else {
                    AppLogger.e("ClientViewModel", "Tenant es null o el usuario actual no tiene tenant.")
                }
            }
        }
    }

    private suspend fun getTenantId(): String {
        val current = _tenantId.value
        if (current.isNotEmpty()) return current

        val tenant = authRepository.getCurrentTenant().getOrNull()
            ?: authRepository.observeCurrentTenant().filterNotNull().firstOrNull()
        val tid = tenant?.tenantId ?: ""
        if (tid.isNotEmpty()) {
            _tenantId.value = tid
        }
        return tid
    }

    fun getClientFlow(clientId: String): Flow<Client?> {
        return authRepository.observeCurrentTenant().flatMapLatest { tenant ->
            val tid = tenant?.tenantId ?: ""
            if (tid.isEmpty() || clientId.isEmpty()) flowOf(null)
            else clientRepository.getClients(tid).map { list ->
                list.find { it.clientId == clientId }
            }
        }
    }

    fun onSearchQueryChange(newQuery: String) {
        searchQuery.value = newQuery
    }

    fun clearQuotaError() {
        _quotaError.value = null
    }

    fun saveClient(client: Client, onDone: () -> Unit) {
        viewModelScope.launch {
            AppLogger.d("ClientViewModel", "Iniciando proceso de guardar cliente: ${client.fullName}")
            val currentTenantId = getTenantId()
            if (currentTenantId.isEmpty()) {
                AppLogger.e("ClientViewModel", "Error al guardar cliente: TenantId está vacío. El cliente NO se guardará.")
                return@launch
            }

            // Si es un alta nueva (clientId vacío), verificamos cuota
            if (client.clientId.isEmpty()) {
                val uid = authRepository.currentUserId ?: ""
                val user = userRepository.getUserProfile(uid).getOrNull()
                val config = subscriptionRepository.getSubscriptionConfig().firstOrNull() ?: SubscriptionConfig()

                val check = usageQuotaService.checkCanAddClient(currentTenantId, user, config)
                if (check is QuotaCheckResult.LimitReached) {
                    AppLogger.w("ClientViewModel", "Límite de cuota alcanzado para crear cliente: ${check.current}/${check.limit}")
                    _quotaError.value = check
                    return@launch
                }
            }

            // Si la foto es un URI local, la subimos a Firebase Storage.
            val isLocalUri = client.photoUrl.startsWith("content://") || client.photoUrl.startsWith("file://")

            // Guardamos el cliente
            val result = clientRepository.saveClient(currentTenantId, client)
            if (result.isSuccess) {
                val savedClientId = result.getOrNull() ?: client.clientId
                AppLogger.i("ClientViewModel", "Cliente guardado exitosamente con ID: $savedClientId")

                if (isLocalUri) {
                    AppLogger.d("ClientViewModel", "Subiendo foto local a Storage...")
                    val uploadRes = storageRepository.uploadClientPhoto(currentTenantId, savedClientId, client.photoUrl)
                    uploadRes.onSuccess { uploadedUrl ->
                        AppLogger.d("ClientViewModel", "Foto subida. Actualizando cliente con nueva URL: $uploadedUrl")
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
            val currentTenantId = getTenantId()
            if (currentTenantId.isEmpty()) return@launch
            val uploadRes = storageRepository.uploadClientPhoto(currentTenantId, client.clientId, imageUri)
            val photoUrl = uploadRes.getOrDefault(imageUri)
            val updated = client.copy(photoUrl = photoUrl)
            clientRepository.saveClient(currentTenantId, updated)
            onDone(photoUrl)
        }
    }

    suspend fun getClientById(clientId: String): Client? {
        val tid = getTenantId()
        if (tid.isEmpty() || clientId.isEmpty()) return null
        return clientRepository.getClientById(tid, clientId).getOrNull()
    }

    fun deleteClient(clientId: String, onDone: () -> Unit) {
        viewModelScope.launch {
            val currentTenantId = getTenantId()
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
