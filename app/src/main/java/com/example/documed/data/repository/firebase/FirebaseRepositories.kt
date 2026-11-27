package com.example.documed.data.repository.firebase

import com.example.documed.data.remote.dto.*
import com.example.documed.di.ApplicationScope
import com.example.documed.domain.model.*
import com.example.documed.domain.repository.*
import com.example.documed.util.AppLogger
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseAuthRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) : AuthRepository {

    private val _authState = MutableStateFlow(auth.currentUser != null)
    private val _currentTenant = MutableStateFlow<Tenant?>(null)
    private val _tenantInitialized = MutableStateFlow(auth.currentUser == null)

    private var activeOwnerUid: String? = null
    private var tenantListenerRegistration: ListenerRegistration? = null

    init {
        val listener = FirebaseAuth.AuthStateListener { authState ->
            val uid = authState.currentUser?.uid
            _authState.value = uid != null
            syncTenantListener(uid)
        }
        auth.addAuthStateListener(listener)
        syncTenantListener(auth.currentUser?.uid)
    }

    @Synchronized
    private fun syncTenantListener(uid: String?) {
        if (uid == null) {
            tenantListenerRegistration?.remove()
            tenantListenerRegistration = null
            activeOwnerUid = null
            _currentTenant.value = null
            _tenantInitialized.value = true
            return
        }

        if (activeOwnerUid == uid && tenantListenerRegistration != null) {
            return
        }

        tenantListenerRegistration?.remove()
        activeOwnerUid = uid
        _tenantInitialized.value = false

        tenantListenerRegistration = firestore.collection("tenants")
            .whereEqualTo("ownerId", uid)
            .limit(1)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    AppLogger.w("FirebaseAuthRepo", "Error listening to current tenant: ${error.localizedMessage}")
                    _tenantInitialized.value = true
                    return@addSnapshotListener
                }
                val tenantDto = snapshot?.documents?.firstOrNull()?.toObject(TenantDto::class.java)
                _currentTenant.value = tenantDto?.toDomain()
                _tenantInitialized.value = true
            }
    }

    override val currentUserId: String?
        get() = auth.currentUser?.uid

    override fun observeAuthState(): Flow<Boolean> = _authState.asStateFlow()

    override fun observeCurrentTenant(): Flow<Tenant?> {
        syncTenantListener(auth.currentUser?.uid)
        return combine(_tenantInitialized, _currentTenant) { initialized, tenant ->
            initialized to tenant
        }.filter { (initialized, _) ->
            initialized
        }.map { (_, tenant) ->
            tenant
        }.distinctUntilChanged()
    }

    override suspend fun updateBusinessCategory(category: BusinessCategory): Result<Tenant> {
        val tenant = getCurrentTenant().getOrNull() ?: return Result.failure(Exception("Tenant not found"))
        val updated = tenant.copy(businessCategory = category)
        return try {
            val dto = TenantDto.fromDomain(updated)
            firestore.collection("tenants").document(updated.tenantId).set(dto).await()
            _currentTenant.value = updated
            _tenantInitialized.value = true
            Result.success(updated)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateBusinessName(name: String): Result<Tenant> {
        val tenant = getCurrentTenant().getOrNull() ?: return Result.failure(Exception("Tenant not found"))
        val updated = tenant.copy(businessName = name)
        return try {
            val dto = TenantDto.fromDomain(updated)
            firestore.collection("tenants").document(updated.tenantId).set(dto).await()
            _currentTenant.value = updated
            _tenantInitialized.value = true
            Result.success(updated)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getCurrentTenant(): Result<Tenant?> {
        val uid = currentUserId ?: return Result.success(null)
        val cached = _currentTenant.value
        if (cached != null && cached.ownerId == uid) {
            return Result.success(cached)
        }
        return try {
            val snapshot = firestore.collection("tenants")
                .whereEqualTo("ownerId", uid)
                .limit(1)
                .get()
                .await()
            val tenant = snapshot.documents.firstOrNull()?.toObject(TenantDto::class.java)?.toDomain()
            _currentTenant.value = tenant
            _tenantInitialized.value = true
            syncTenantListener(uid)
            Result.success(tenant)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun login(email: String, password: String): Result<Tenant> {
        return try {
            auth.signInWithEmailAndPassword(email, password).await()
            val tenantRes = getCurrentTenant().getOrThrow()
                ?: throw IllegalStateException("No tenant associated with user")
            Result.success(tenantRes)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun register(
        name: String,
        lastName: String,
        email: String,
        password: String,
        businessName: String,
        category: String
    ): Result<Tenant> {
        val trimmedName = name.trim()
        val trimmedLastName = lastName.trim()
        if (trimmedName.isBlank() || trimmedLastName.isBlank()) {
            return Result.failure(IllegalArgumentException("Name and last name are required"))
        }
        if (trimmedName.length > 100 || trimmedLastName.length > 100) {
            return Result.failure(IllegalArgumentException("Name and last name must be at most 100 characters"))
        }
        return try {
            val authResult = auth.createUserWithEmailAndPassword(email, password).await()
            val firebaseUser = authResult.user ?: throw IllegalStateException("User ID null")
            val uid = firebaseUser.uid

            runCatching {
                firebaseUser.updateProfile(
                    UserProfileChangeRequest.Builder()
                        .setDisplayName("$trimmedName $trimmedLastName")
                        .build()
                ).await()
            }

            // 1. Create canonical MDC user document in users/{uid}
            val userProfile = User(
                uid = uid,
                name = trimmedName,
                lastName = trimmedLastName,
                email = email,
                isNewUser = true,
                subscriptionExpiresAt = System.currentTimeMillis() + 7L * 24 * 60 * 60 * 1000,
                isEmailVerified = firebaseUser.isEmailVerified,
                activePlanTier = "",
                appType = "documed"
            )
            firestore.collection("users").document(uid).set(UserDto.fromDomain(userProfile)).await()

            // 2. Create organization in tenants/{tenantId}
            val tenantRef = firestore.collection("tenants").document()
            val tenant = Tenant(
                tenantId = tenantRef.id,
                ownerId = uid,
                businessName = businessName,
                businessCategory = BusinessCategory.fromId(category),
                subscriptionStatus = "trial"
            )
            val dto = TenantDto.fromDomain(tenant)
            tenantRef.set(dto).await()
            _currentTenant.value = tenant
            _tenantInitialized.value = true
            syncTenantListener(uid)
            Result.success(tenant)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun logout() {
        syncTenantListener(null)
        auth.signOut()
    }
}

@Singleton
class FirebaseClientRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    auth: FirebaseAuth
) : ClientRepository {

    private val _clients = MutableStateFlow<List<Client>?>(null)
    private var activeTenantId: String? = null
    private var listenerRegistration: ListenerRegistration? = null

    init {
        auth.addAuthStateListener { authState ->
            if (authState.currentUser == null) {
                clearCache()
            }
        }
    }

    @Synchronized
    private fun clearCache() {
        listenerRegistration?.remove()
        listenerRegistration = null
        activeTenantId = null
        _clients.value = null
    }

    @Synchronized
    private fun ensureListener(tenantId: String) {
        if (activeTenantId == tenantId && listenerRegistration != null) {
            return
        }
        listenerRegistration?.remove()
        activeTenantId = tenantId
        _clients.value = null

        listenerRegistration = firestore.collection("tenants")
            .document(tenantId)
            .collection("clients")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    AppLogger.w("FirebaseClientRepo", "Error listening to clients: ${error.localizedMessage}")
                    if (_clients.value == null) {
                        _clients.value = emptyList()
                    }
                    return@addSnapshotListener
                }
                val clients = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(ClientDto::class.java)?.toDomain()
                } ?: emptyList()
                _clients.value = clients
            }
    }

    override fun getClients(tenantId: String): Flow<List<Client>> {
        if (tenantId.isEmpty()) {
            return flowOf(emptyList())
        }
        ensureListener(tenantId)
        return _clients.filterNotNull()
    }

    override suspend fun getClientById(tenantId: String, clientId: String): Result<Client?> {
        if (tenantId.isEmpty() || clientId.isEmpty()) {
            return Result.success(null)
        }
        if (activeTenantId == tenantId) {
            _clients.value?.find { it.clientId == clientId }?.let { cached ->
                return Result.success(cached)
            }
        }
        return try {
            val doc = firestore.collection("tenants")
                .document(tenantId)
                .collection("clients")
                .document(clientId)
                .get()
                .await()
            Result.success(doc.toObject(ClientDto::class.java)?.toDomain())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun saveClient(tenantId: String, client: Client): Result<String> {
        return try {
            val collection = firestore.collection("tenants")
                .document(tenantId)
                .collection("clients")
            val docRef = if (client.clientId.isEmpty()) collection.document() else collection.document(client.clientId)
            val updatedClient = client.copy(clientId = docRef.id)
            docRef.set(ClientDto.fromDomain(updatedClient)).await()

            if (activeTenantId == tenantId) {
                val current = _clients.value?.toMutableList()
                if (current != null) {
                    val idx = current.indexOfFirst { it.clientId == updatedClient.clientId }
                    if (idx >= 0) {
                        current[idx] = updatedClient
                    } else {
                        current.add(0, updatedClient)
                    }
                    _clients.value = current
                }
            }
            Result.success(docRef.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteClient(tenantId: String, clientId: String): Result<Unit> {
        return try {
            firestore.collection("tenants")
                .document(tenantId)
                .collection("clients")
                .document(clientId)
                .delete()
                .await()

            if (activeTenantId == tenantId) {
                _clients.value = _clients.value?.filterNot { it.clientId == clientId }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

@Singleton
class FirebaseEvolutionRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    auth: FirebaseAuth,
    @ApplicationScope private val appScope: CoroutineScope
) : EvolutionRepository {

    companion object {
        const val PAGE_SIZE = 15
    }

    private class ClientEvolutionPageState {
        val evolutions = MutableStateFlow<List<Evolution>?>(null)
        val hasMore = MutableStateFlow(false)
        val isLoading = MutableStateFlow(false)
        var lastDocument: DocumentSnapshot? = null
        var initialLoadStarted = false
    }

    private val clientStates = ConcurrentHashMap<String, ClientEvolutionPageState>()

    init {
        auth.addAuthStateListener { authState ->
            if (authState.currentUser == null) {
                clientStates.clear()
            }
        }
    }

    private fun stateKey(tenantId: String, clientId: String): String = "$tenantId:$clientId"

    private fun getOrCreateState(tenantId: String, clientId: String): ClientEvolutionPageState {
        return clientStates.getOrPut(stateKey(tenantId, clientId)) { ClientEvolutionPageState() }
    }

    private fun triggerInitialLoadIfNeeded(tenantId: String, clientId: String, state: ClientEvolutionPageState) {
        synchronized(state) {
            if (state.initialLoadStarted) return
            state.initialLoadStarted = true
            state.isLoading.value = true
        }
        appScope.launch {
            try {
                val snapshot = firestore.collection("tenants")
                    .document(tenantId)
                    .collection("clients")
                    .document(clientId)
                    .collection("evolutions")
                    .orderBy("date", Query.Direction.DESCENDING)
                    .limit(PAGE_SIZE.toLong())
                    .get()
                    .await()

                val evos = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(EvolutionDto::class.java)?.toDomain()
                }
                state.lastDocument = snapshot.documents.lastOrNull()
                state.hasMore.value = snapshot.documents.size >= PAGE_SIZE
                state.evolutions.value = evos
            } catch (e: Exception) {
                AppLogger.w("FirebaseEvoRepo", "Error loading initial evolutions page: ${e.localizedMessage}")
                if (state.evolutions.value == null) {
                    state.evolutions.value = emptyList()
                }
                state.hasMore.value = false
            } finally {
                state.isLoading.value = false
            }
        }
    }

    override fun getEvolutions(tenantId: String, clientId: String): Flow<List<Evolution>> {
        if (tenantId.isEmpty() || clientId.isEmpty()) {
            return flowOf(emptyList())
        }
        val state = getOrCreateState(tenantId, clientId)
        triggerInitialLoadIfNeeded(tenantId, clientId, state)
        return state.evolutions.filterNotNull()
    }

    override fun hasMoreEvolutions(tenantId: String, clientId: String): Flow<Boolean> {
        if (tenantId.isEmpty() || clientId.isEmpty()) {
            return flowOf(false)
        }
        return getOrCreateState(tenantId, clientId).hasMore.asStateFlow()
    }

    override fun isLoadingMoreEvolutions(tenantId: String, clientId: String): Flow<Boolean> {
        if (tenantId.isEmpty() || clientId.isEmpty()) {
            return flowOf(false)
        }
        return getOrCreateState(tenantId, clientId).isLoading.asStateFlow()
    }

    override suspend fun loadMoreEvolutions(tenantId: String, clientId: String): Result<Unit> {
        if (tenantId.isEmpty() || clientId.isEmpty()) {
            return Result.success(Unit)
        }
        val state = getOrCreateState(tenantId, clientId)
        if (state.isLoading.value || !state.hasMore.value) {
            return Result.success(Unit)
        }
        val cursor = state.lastDocument ?: return Result.success(Unit)

        state.isLoading.value = true
        return try {
            val snapshot = firestore.collection("tenants")
                .document(tenantId)
                .collection("clients")
                .document(clientId)
                .collection("evolutions")
                .orderBy("date", Query.Direction.DESCENDING)
                .startAfter(cursor)
                .limit(PAGE_SIZE.toLong())
                .get()
                .await()

            val nextEvos = snapshot.documents.mapNotNull { doc ->
                doc.toObject(EvolutionDto::class.java)?.toDomain()
            }
            val currentList = state.evolutions.value.orEmpty()
            val existingIds = currentList.asSequence().map { it.evolutionId }.toHashSet()
            val merged = currentList + nextEvos.filterNot { it.evolutionId in existingIds }

            state.lastDocument = snapshot.documents.lastOrNull() ?: state.lastDocument
            state.hasMore.value = snapshot.documents.size >= PAGE_SIZE
            state.evolutions.value = merged
            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.w("FirebaseEvoRepo", "Error loading next evolutions page: ${e.localizedMessage}")
            Result.failure(e)
        } finally {
            state.isLoading.value = false
        }
    }

    override suspend fun getEvolutionById(tenantId: String, clientId: String, evolutionId: String): Result<Evolution?> {
        if (tenantId.isEmpty() || clientId.isEmpty() || evolutionId.isEmpty()) {
            return Result.success(null)
        }
        clientStates[stateKey(tenantId, clientId)]?.evolutions?.value?.find { it.evolutionId == evolutionId }?.let { cached ->
            return Result.success(cached)
        }
        return try {
            val doc = firestore.collection("tenants")
                .document(tenantId)
                .collection("clients")
                .document(clientId)
                .collection("evolutions")
                .document(evolutionId)
                .get()
                .await()
            Result.success(doc.toObject(EvolutionDto::class.java)?.toDomain())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun addEvolution(tenantId: String, clientId: String, evolution: Evolution): Result<String> {
        return try {
            val docRef = firestore.collection("tenants")
                .document(tenantId)
                .collection("clients")
                .document(clientId)
                .collection("evolutions")
                .document()
            val updated = evolution.copy(evolutionId = docRef.id)
            docRef.set(EvolutionDto.fromDomain(updated)).await()

            clientStates[stateKey(tenantId, clientId)]?.let { state ->
                val current = state.evolutions.value.orEmpty().filterNot { it.evolutionId == updated.evolutionId }
                state.evolutions.value = (listOf(updated) + current).sortedByDescending { it.date }
            }
            Result.success(docRef.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateEvolution(tenantId: String, clientId: String, evolution: Evolution): Result<Unit> {
        return try {
            firestore.collection("tenants")
                .document(tenantId)
                .collection("clients")
                .document(clientId)
                .collection("evolutions")
                .document(evolution.evolutionId)
                .set(EvolutionDto.fromDomain(evolution))
                .await()

            clientStates[stateKey(tenantId, clientId)]?.let { state ->
                val current = state.evolutions.value?.toMutableList()
                if (current != null) {
                    val idx = current.indexOfFirst { it.evolutionId == evolution.evolutionId }
                    if (idx >= 0) {
                        current[idx] = evolution
                        state.evolutions.value = current.sortedByDescending { it.date }
                    }
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteEvolution(tenantId: String, clientId: String, evolutionId: String): Result<Unit> {
        return try {
            firestore.collection("tenants")
                .document(tenantId)
                .collection("clients")
                .document(clientId)
                .collection("evolutions")
                .document(evolutionId)
                .delete()
                .await()

            clientStates[stateKey(tenantId, clientId)]?.let { state ->
                state.evolutions.value = state.evolutions.value?.filterNot { it.evolutionId == evolutionId }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

@Singleton
class FirebasePaymentRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    auth: FirebaseAuth
) : PaymentRepository {

    private val _payments = MutableStateFlow<List<Payment>?>(null)
    private var activeTenantId: String? = null
    private var listenerRegistration: ListenerRegistration? = null

    init {
        auth.addAuthStateListener { authState ->
            if (authState.currentUser == null) {
                clearCache()
            }
        }
    }

    @Synchronized
    private fun clearCache() {
        listenerRegistration?.remove()
        listenerRegistration = null
        activeTenantId = null
        _payments.value = null
    }

    @Synchronized
    private fun ensureListener(tenantId: String) {
        if (activeTenantId == tenantId && listenerRegistration != null) {
            return
        }
        listenerRegistration?.remove()
        activeTenantId = tenantId
        _payments.value = null

        listenerRegistration = firestore.collection("tenants")
            .document(tenantId)
            .collection("payments")
            .orderBy("date", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    AppLogger.w("FirebasePaymentRepo", "Error listening to payments: ${error.localizedMessage}")
                    if (_payments.value == null) {
                        _payments.value = emptyList()
                    }
                    return@addSnapshotListener
                }
                val payments = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(PaymentDto::class.java)?.toDomain()
                } ?: emptyList()
                _payments.value = payments
            }
    }

    override fun getPayments(tenantId: String): Flow<List<Payment>> {
        if (tenantId.isEmpty()) {
            return flowOf(emptyList())
        }
        ensureListener(tenantId)
        return _payments.filterNotNull()
    }

    override suspend fun addPayment(tenantId: String, payment: Payment): Result<String> {
        return try {
            val docRef = firestore.collection("tenants")
                .document(tenantId)
                .collection("payments")
                .document()
            val updated = payment.copy(paymentId = docRef.id)
            docRef.set(PaymentDto.fromDomain(updated)).await()

            if (activeTenantId == tenantId) {
                val current = _payments.value?.filterNot { it.paymentId == updated.paymentId }
                if (current != null) {
                    _payments.value = (listOf(updated) + current).sortedByDescending { it.date }
                }
            }
            Result.success(docRef.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updatePayment(tenantId: String, payment: Payment): Result<Unit> {
        return try {
            firestore.collection("tenants")
                .document(tenantId)
                .collection("payments")
                .document(payment.paymentId)
                .set(PaymentDto.fromDomain(payment))
                .await()

            if (activeTenantId == tenantId) {
                val current = _payments.value?.toMutableList()
                if (current != null) {
                    val idx = current.indexOfFirst { it.paymentId == payment.paymentId }
                    if (idx >= 0) {
                        current[idx] = payment
                        _payments.value = current.sortedByDescending { it.date }
                    }
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deletePayment(tenantId: String, paymentId: String): Result<Unit> {
        return try {
            firestore.collection("tenants")
                .document(tenantId)
                .collection("payments")
                .document(paymentId)
                .delete()
                .await()

            if (activeTenantId == tenantId) {
                _payments.value = _payments.value?.filterNot { it.paymentId == paymentId }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

@Singleton
class FirebaseAccountRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    auth: FirebaseAuth
) : AccountRepository {

    private val clientMovements = ConcurrentHashMap<String, MutableStateFlow<List<AccountMovement>?>>()
    private val clientListeners = ConcurrentHashMap<String, ListenerRegistration>()

    init {
        auth.addAuthStateListener { authState ->
            if (authState.currentUser == null) {
                clearCache()
            }
        }
    }

    @Synchronized
    private fun clearCache() {
        clientListeners.values.forEach { it.remove() }
        clientListeners.clear()
        clientMovements.clear()
    }

    private fun stateKey(tenantId: String, clientId: String): String = "$tenantId:$clientId"

    @Synchronized
    private fun getOrAttachFlow(tenantId: String, clientId: String): MutableStateFlow<List<AccountMovement>?> {
        val key = stateKey(tenantId, clientId)
        val stateFlow = clientMovements.getOrPut(key) { MutableStateFlow(null) }

        if (!clientListeners.containsKey(key)) {
            val registration = firestore.collection("tenants")
                .document(tenantId)
                .collection("clients")
                .document(clientId)
                .collection("account_movements")
                .orderBy("date", Query.Direction.DESCENDING)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        AppLogger.w("FirebaseAccountRepo", "Error listening to account movements: ${error.localizedMessage}")
                        if (stateFlow.value == null) {
                            stateFlow.value = emptyList()
                        }
                        return@addSnapshotListener
                    }
                    val movs = snapshot?.documents?.mapNotNull { doc ->
                        doc.toObject(AccountMovementDto::class.java)?.toDomain()
                    } ?: emptyList()
                    stateFlow.value = movs
                }
            clientListeners[key] = registration
        }
        return stateFlow
    }

    override fun getAccountMovements(tenantId: String, clientId: String): Flow<List<AccountMovement>> {
        if (tenantId.isEmpty() || clientId.isEmpty()) {
            return flowOf(emptyList())
        }
        return getOrAttachFlow(tenantId, clientId).filterNotNull()
    }

    override suspend fun addMovement(tenantId: String, movement: AccountMovement): Result<String> {
        return try {
            val docRef = firestore.collection("tenants")
                .document(tenantId)
                .collection("clients")
                .document(movement.clientId)
                .collection("account_movements")
                .document()
            val updated = movement.copy(movementId = docRef.id)
            docRef.set(AccountMovementDto.fromDomain(updated)).await()

            // Update client balance in firestore
            val clientRef = firestore.collection("tenants")
                .document(tenantId)
                .collection("clients")
                .document(movement.clientId)
            firestore.runTransaction { transaction ->
                val snapshot = transaction.get(clientRef)
                val currentBalance = snapshot.getDouble("balance") ?: 0.0
                val delta = if (movement.type == MovementType.CHARGE) movement.amount else -movement.amount
                val newBalance = currentBalance + delta
                transaction.update(clientRef, "balance", newBalance)
            }.await()

            clientMovements[stateKey(tenantId, movement.clientId)]?.let { flow ->
                val current = flow.value?.filterNot { it.movementId == updated.movementId }
                if (current != null) {
                    flow.value = (listOf(updated) + current).sortedByDescending { it.date }
                }
            }

            Result.success(docRef.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateMovement(tenantId: String, movement: AccountMovement): Result<Unit> {
        return try {
            val movRef = firestore.collection("tenants")
                .document(tenantId)
                .collection("clients")
                .document(movement.clientId)
                .collection("account_movements")
                .document(movement.movementId)

            val clientRef = firestore.collection("tenants")
                .document(tenantId)
                .collection("clients")
                .document(movement.clientId)

            firestore.runTransaction { transaction ->
                val movSnapshot = transaction.get(movRef)
                val oldDto = movSnapshot.toObject(AccountMovementDto::class.java)
                val oldDelta = if (oldDto != null) {
                    if (oldDto.type.equals("CHARGE", ignoreCase = true)) oldDto.amount else -oldDto.amount
                } else 0.0

                val newDelta = if (movement.type == MovementType.CHARGE) movement.amount else -movement.amount

                val clientSnapshot = transaction.get(clientRef)
                val currentBalance = clientSnapshot.getDouble("balance") ?: 0.0
                val newBalance = currentBalance - oldDelta + newDelta

                transaction.set(movRef, AccountMovementDto.fromDomain(movement))
                transaction.update(clientRef, "balance", newBalance)
            }.await()

            clientMovements[stateKey(tenantId, movement.clientId)]?.let { flow ->
                val current = flow.value?.toMutableList()
                if (current != null) {
                    val idx = current.indexOfFirst { it.movementId == movement.movementId }
                    if (idx >= 0) {
                        current[idx] = movement
                        flow.value = current.sortedByDescending { it.date }
                    }
                }
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteMovement(tenantId: String, clientId: String, movementId: String): Result<Unit> {
        return try {
            val movRef = firestore.collection("tenants")
                .document(tenantId)
                .collection("clients")
                .document(clientId)
                .collection("account_movements")
                .document(movementId)

            val clientRef = firestore.collection("tenants")
                .document(tenantId)
                .collection("clients")
                .document(clientId)

            firestore.runTransaction { transaction ->
                val movSnapshot = transaction.get(movRef)
                val oldDto = movSnapshot.toObject(AccountMovementDto::class.java)
                val oldDelta = if (oldDto != null) {
                    if (oldDto.type.equals("CHARGE", ignoreCase = true)) oldDto.amount else -oldDto.amount
                } else 0.0

                val clientSnapshot = transaction.get(clientRef)
                val currentBalance = clientSnapshot.getDouble("balance") ?: 0.0
                val newBalance = currentBalance - oldDelta

                transaction.delete(movRef)
                transaction.update(clientRef, "balance", newBalance)
            }.await()

            clientMovements[stateKey(tenantId, clientId)]?.let { flow ->
                flow.value = flow.value?.filterNot { it.movementId == movementId }
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

@Singleton
class FirebaseAppointmentRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    auth: FirebaseAuth
) : AppointmentRepository {

    private val _appointments = MutableStateFlow<List<Appointment>?>(null)
    private var activeTenantId: String? = null
    private var listenerRegistration: ListenerRegistration? = null

    init {
        auth.addAuthStateListener { authState ->
            if (authState.currentUser == null) {
                clearCache()
            }
        }
    }

    @Synchronized
    private fun clearCache() {
        listenerRegistration?.remove()
        listenerRegistration = null
        activeTenantId = null
        _appointments.value = null
    }

    @Synchronized
    private fun ensureListener(tenantId: String) {
        if (activeTenantId == tenantId && listenerRegistration != null) {
            return
        }
        listenerRegistration?.remove()
        activeTenantId = tenantId
        _appointments.value = null

        listenerRegistration = firestore.collection("tenants")
            .document(tenantId)
            .collection("appointments")
            .orderBy("dateTime", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    AppLogger.w("FirebaseApptRepo", "Error listening to appointments: ${error.localizedMessage}")
                    if (_appointments.value == null) {
                        _appointments.value = emptyList()
                    }
                    return@addSnapshotListener
                }
                val apps = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(AppointmentDto::class.java)?.toDomain()
                } ?: emptyList()
                _appointments.value = apps
            }
    }

    override fun getAppointments(tenantId: String): Flow<List<Appointment>> {
        if (tenantId.isEmpty()) {
            return flowOf(emptyList())
        }
        ensureListener(tenantId)
        return _appointments.filterNotNull()
    }

    override suspend fun saveAppointment(tenantId: String, appointment: Appointment): Result<String> {
        return try {
            val collection = firestore.collection("tenants")
                .document(tenantId)
                .collection("appointments")
            val docRef = if (appointment.appointmentId.isEmpty()) collection.document() else collection.document(appointment.appointmentId)
            val updated = appointment.copy(appointmentId = docRef.id)
            docRef.set(AppointmentDto.fromDomain(updated)).await()

            if (activeTenantId == tenantId) {
                val current = _appointments.value?.toMutableList()
                if (current != null) {
                    val idx = current.indexOfFirst { it.appointmentId == updated.appointmentId }
                    if (idx >= 0) {
                        current[idx] = updated
                    } else {
                        current.add(updated)
                    }
                    _appointments.value = current.sortedBy { it.dateTime }
                }
            }
            Result.success(docRef.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateStatus(tenantId: String, appointmentId: String, status: String): Result<Unit> {
        return try {
            firestore.collection("tenants")
                .document(tenantId)
                .collection("appointments")
                .document(appointmentId)
                .update("status", status)
                .await()

            if (activeTenantId == tenantId) {
                val current = _appointments.value?.toMutableList()
                if (current != null) {
                    val idx = current.indexOfFirst { it.appointmentId == appointmentId }
                    if (idx >= 0) {
                        current[idx] = current[idx].copy(status = status)
                        _appointments.value = current
                    }
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteAppointment(tenantId: String, appointmentId: String): Result<Unit> {
        return try {
            firestore.collection("tenants")
                .document(tenantId)
                .collection("appointments")
                .document(appointmentId)
                .delete()
                .await()

            if (activeTenantId == tenantId) {
                _appointments.value = _appointments.value?.filterNot { it.appointmentId == appointmentId }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

@Singleton
class FirebaseTenantRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    auth: FirebaseAuth
) : TenantRepository {

    private val tenantCache = ConcurrentHashMap<String, Tenant>()

    init {
        auth.addAuthStateListener { authState ->
            if (authState.currentUser == null) {
                tenantCache.clear()
            }
        }
    }

    override suspend fun getTenant(tenantId: String): Result<Tenant?> {
        if (tenantId.isEmpty()) return Result.success(null)
        tenantCache[tenantId]?.let { return Result.success(it) }
        return try {
            val doc = firestore.collection("tenants").document(tenantId).get().await()
            val domain = doc.toObject(TenantDto::class.java)?.toDomain()
            if (domain != null) {
                tenantCache[tenantId] = domain
            }
            Result.success(domain)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun createOrUpdateTenant(tenant: Tenant): Result<Unit> {
        return try {
            val dto = TenantDto.fromDomain(tenant)
            firestore.collection("tenants").document(tenant.tenantId).set(dto).await()
            tenantCache[tenant.tenantId] = tenant
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

@Singleton
class FirebaseUserRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    auth: FirebaseAuth
) : UserRepository {

    private val _userProfile = MutableStateFlow<User?>(null)
    private val _userInitialized = MutableStateFlow(false)
    private var activeUid: String? = null
    private var listenerRegistration: ListenerRegistration? = null

    init {
        auth.addAuthStateListener { authState ->
            if (authState.currentUser == null) {
                clearCache()
            }
        }
    }

    @Synchronized
    private fun clearCache() {
        listenerRegistration?.remove()
        listenerRegistration = null
        activeUid = null
        _userProfile.value = null
        _userInitialized.value = false
    }

    @Synchronized
    private fun ensureListener(uid: String) {
        if (activeUid == uid && listenerRegistration != null) {
            return
        }
        listenerRegistration?.remove()
        activeUid = uid
        _userProfile.value = null
        _userInitialized.value = false

        listenerRegistration = firestore.collection("users").document(uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    AppLogger.w("FirebaseUserRepo", "Error listening to user profile: ${error.localizedMessage}")
                    _userInitialized.value = true
                    return@addSnapshotListener
                }
                val user = snapshot?.toObject(UserDto::class.java)?.toDomain()
                _userProfile.value = user
                _userInitialized.value = true
            }
    }

    override fun observeUserProfile(uid: String): Flow<User?> {
        if (uid.isEmpty()) {
            return flowOf(null)
        }
        ensureListener(uid)
        return combine(_userInitialized, _userProfile) { initialized, user ->
            initialized to user
        }.filter { (initialized, _) ->
            initialized
        }.map { (_, user) ->
            user
        }.distinctUntilChanged()
    }

    override suspend fun getUserProfile(uid: String): Result<User?> {
        if (uid.isEmpty()) return Result.success(null)
        if (activeUid == uid && _userProfile.value != null) {
            return Result.success(_userProfile.value)
        }
        return try {
            val doc = firestore.collection("users").document(uid).get().await()
            val user = doc.toObject(UserDto::class.java)?.toDomain()
            if (activeUid == uid || activeUid == null) {
                activeUid = uid
                _userProfile.value = user
                _userInitialized.value = true
            }
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun saveUserProfile(user: User): Result<Unit> {
        return try {
            val dto = UserDto.fromDomain(user)
            firestore.collection("users").document(user.uid).set(dto).await()
            if (activeUid == user.uid || activeUid == null) {
                activeUid = user.uid
                _userProfile.value = user
                _userInitialized.value = true
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateUserProfile(uid: String, name: String, lastName: String): Result<Unit> {
        return try {
            val userProfile = getUserProfile(uid).getOrNull() ?: User(uid = uid)
            val updated = userProfile.copy(name = name, lastName = lastName)
            saveUserProfile(updated)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
