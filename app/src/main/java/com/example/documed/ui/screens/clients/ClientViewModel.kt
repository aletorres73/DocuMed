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

    private val _tenantId = MutableStateFlow("tenant_demo")

    val dictionary: StateFlow<TermDictionary> = authRepository.observeCurrentTenant().map { tenant ->
        val cat = tenant?.businessCategory ?: BusinessCategory.PODIATRY
        dictionaryProvider.getDictionary(cat)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = dictionaryProvider.getDictionary(BusinessCategory.PODIATRY)
    )

    val clients: StateFlow<List<Client>> = combine(
        _tenantId,
        searchQuery
    ) { tid, q ->
        Pair(tid, q)
    }.flatMapLatest { (tid, q) ->
        clientRepository.getClients(tid).map { list ->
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
        viewModelScope.launch {
            val tenant = authRepository.getCurrentTenant().getOrNull()
            if (tenant != null) {
                _tenantId.value = tenant.tenantId
            }
        }
    }

    fun onSearchQueryChange(newQuery: String) {
        searchQuery.value = newQuery
    }

    fun saveClient(client: Client, onDone: () -> Unit) {
        viewModelScope.launch {
            clientRepository.saveClient(_tenantId.value, client)
            onDone()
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
}
