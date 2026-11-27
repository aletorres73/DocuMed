package com.example.documed.data.repository.mock

import com.example.documed.domain.model.*
import com.example.documed.domain.repository.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MockAuthRepository @Inject constructor() : AuthRepository {
    private val _isLoggedIn = MutableStateFlow(true)
    private val _currentTenant = MutableStateFlow<Tenant?>(
        Tenant(
            tenantId = "tenant_demo",
            ownerId = "owner_123",
            businessName = "Podología Centro Integral",
            businessCategory = BusinessCategory.PODIATRY,
            subscriptionStatus = "active"
        )
    )

    override val currentUserId: String?
        get() = if (_isLoggedIn.value) "owner_123" else null

    override fun observeAuthState(): Flow<Boolean> = _isLoggedIn.asStateFlow()

    override fun observeCurrentTenant(): Flow<Tenant?> = _currentTenant.asStateFlow()

    override suspend fun getCurrentTenant(): Result<Tenant?> = Result.success(_currentTenant.value)

    override suspend fun login(email: String, password: String): Result<Tenant> {
        _isLoggedIn.value = true
        val tenant = _currentTenant.value ?: Tenant("tenant_demo", "owner_123", "Demo Business", BusinessCategory.PODIATRY)
        _currentTenant.value = tenant
        return Result.success(tenant)
    }

    var lastRegisteredUser: User? = null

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
        _isLoggedIn.value = true
        val now = System.currentTimeMillis()
        val ownerId = "owner_$now"
        lastRegisteredUser = User(
            uid = ownerId,
            name = trimmedName,
            lastName = trimmedLastName,
            email = email.trim(),
            isNewUser = true,
            subscriptionExpiresAt = now + 7L * 24 * 60 * 60 * 1000,
            activePlanTier = "",
            appType = "documed"
        )
        val newTenant = Tenant(
            tenantId = "tenant_$now",
            ownerId = ownerId,
            businessName = businessName,
            businessCategory = BusinessCategory.fromId(category),
            subscriptionStatus = "trial"
        )
        _currentTenant.value = newTenant
        return Result.success(newTenant)
    }

    override suspend fun updateBusinessCategory(category: BusinessCategory): Result<Tenant> {
        val current = _currentTenant.value ?: return Result.failure(Exception("No active tenant"))
        val updated = current.copy(businessCategory = category)
        _currentTenant.value = updated
        return Result.success(updated)
    }

    override suspend fun updateBusinessName(name: String): Result<Tenant> {
        val current = _currentTenant.value ?: return Result.failure(Exception("No active tenant"))
        val updated = current.copy(businessName = name)
        _currentTenant.value = updated
        return Result.success(updated)
    }

    override suspend fun logout() {
        _isLoggedIn.value = false
        _currentTenant.value = null
    }

    fun switchCategoryForDemo(category: BusinessCategory) {
        val current = _currentTenant.value ?: return
        _currentTenant.value = current.copy(
            businessName = when(category) {
                BusinessCategory.PODIATRY -> "Podología Centro Integral"
                BusinessCategory.AESTHETICS -> "Estética & Spa Vital"
                BusinessCategory.FITNESS -> "FitBox Training Studio"
                BusinessCategory.TATTOO -> "Ink Art Tattoo Studio"
                BusinessCategory.VET -> "Clínica Veterinaria San Francisco"
            },
            businessCategory = category
        )
    }
}

@Singleton
class MockTenantRepository @Inject constructor() : TenantRepository {
    private val tenants = mutableMapOf<String, Tenant>()

    override suspend fun getTenant(tenantId: String): Result<Tenant?> {
        return Result.success(tenants[tenantId])
    }

    override suspend fun createOrUpdateTenant(tenant: Tenant): Result<Unit> {
        tenants[tenant.tenantId] = tenant
        return Result.success(Unit)
    }
}

@Singleton
class MockClientRepository @Inject constructor() : ClientRepository {
    private val clientsFlow = MutableStateFlow<List<Client>>(
        listOf(
            Client(
                clientId = "client_1",
                fullName = "María García",
                phone = "+54 9 11 5555-1234",
                identification = "35.123.456",
                birthDate = 631152000000L,
                alerts = listOf("Diabético", "Piel sensible"),
                balance = 2500.0
            ),
            Client(
                clientId = "client_2",
                fullName = "Carlos López",
                phone = "+54 9 11 4444-5678",
                identification = "38.987.654",
                birthDate = 757382400000L,
                alerts = listOf("Lesión rodilla"),
                balance = 0.0
            ),
            Client(
                clientId = "client_3",
                fullName = "Ana Fernández",
                phone = "+54 9 11 3333-9988",
                identification = "40.555.222",
                birthDate = 820454400000L,
                alerts = listOf("Moroso"),
                balance = 5000.0
            )
        )
    )

    override fun getClients(tenantId: String): Flow<List<Client>> = clientsFlow.asStateFlow()

    override suspend fun getClientById(tenantId: String, clientId: String): Result<Client?> {
        return Result.success(clientsFlow.value.find { it.clientId == clientId })
    }

    override suspend fun saveClient(tenantId: String, client: Client): Result<String> {
        val currentList = clientsFlow.value.toMutableList()
        val existingIndex = currentList.indexOfFirst { it.clientId == client.clientId }
        val id = if (client.clientId.isEmpty()) "client_" + System.currentTimeMillis() else client.clientId
        val updatedClient = client.copy(clientId = id)

        if (existingIndex >= 0) {
            currentList[existingIndex] = updatedClient
        } else {
            currentList.add(0, updatedClient)
        }
        clientsFlow.value = currentList
        return Result.success(id)
    }

    override suspend fun deleteClient(tenantId: String, clientId: String): Result<Unit> {
        clientsFlow.value = clientsFlow.value.filterNot { it.clientId == clientId }
        return Result.success(Unit)
    }
}

@Singleton
class MockEvolutionRepository @Inject constructor() : EvolutionRepository {
    private val evolutionsMap = MutableStateFlow<Map<String, List<Evolution>>>(
        mapOf(
            "client_1" to listOf(
                Evolution(
                    evolutionId = "evo_1",
                    date = System.currentTimeMillis() - 86400000L * 7,
                    reason = "Onicocriptosis primer dedo pie derecho",
                    notes = "Se realiza espiculotomía sin complicaciones. Lavado con antiséptico. Se indica curación diaria y reevaluación en 7 días.",
                    metrics = mapOf("escalaDolor" to 7, "inflamacion" to "Moderada")
                ),
                Evolution(
                    evolutionId = "evo_2",
                    date = System.currentTimeMillis() - 86400000L * 14,
                    reason = "Evaluación inicial y profilaxis podológica",
                    notes = "Corte de uñas recto, debridado de hiperqueratosis en talones.",
                    metrics = mapOf("escalaDolor" to 3)
                )
            ),
            "client_2" to listOf(
                Evolution(
                    evolutionId = "evo_3",
                    date = System.currentTimeMillis() - 86400000L * 3,
                    reason = "Sesión de mantenimiento y rutina",
                    notes = "Evolución favorable de movilidad articular. Se incrementa carga progresiva.",
                    metrics = mapOf("peso" to 78.5, "grasaCorporal" to 16.2)
                )
            )
        )
    )

    override fun getEvolutions(tenantId: String, clientId: String): Flow<List<Evolution>> {
        return evolutionsMap.map { map -> map[clientId] ?: emptyList() }
    }

    override suspend fun getEvolutionById(
        tenantId: String,
        clientId: String,
        evolutionId: String
    ): Result<Evolution?> {
        val evo = evolutionsMap.value[clientId]?.find { it.evolutionId == evolutionId }
        return Result.success(evo)
    }

    override suspend fun addEvolution(tenantId: String, clientId: String, evolution: Evolution): Result<String> {
        val currentMap = evolutionsMap.value.toMutableMap()
        val clientEvos = (currentMap[clientId] ?: emptyList()).toMutableList()
        val newId = "evo_" + System.currentTimeMillis()
        val newEvo = evolution.copy(evolutionId = newId)
        clientEvos.add(0, newEvo)
        currentMap[clientId] = clientEvos
        evolutionsMap.value = currentMap
        return Result.success(newId)
    }

    override suspend fun updateEvolution(
        tenantId: String,
        clientId: String,
        evolution: Evolution
    ): Result<Unit> {
        val currentMap = evolutionsMap.value.toMutableMap()
        val clientEvos = (currentMap[clientId] ?: emptyList()).toMutableList()
        val idx = clientEvos.indexOfFirst { it.evolutionId == evolution.evolutionId }
        if (idx >= 0) {
            clientEvos[idx] = evolution
            currentMap[clientId] = clientEvos
            evolutionsMap.value = currentMap
        }
        return Result.success(Unit)
    }

    override suspend fun deleteEvolution(
        tenantId: String,
        clientId: String,
        evolutionId: String
    ): Result<Unit> {
        val currentMap = evolutionsMap.value.toMutableMap()
        val clientEvos = (currentMap[clientId] ?: emptyList()).filterNot { it.evolutionId == evolutionId }
        currentMap[clientId] = clientEvos
        evolutionsMap.value = currentMap
        return Result.success(Unit)
    }
}

@Singleton
class MockPaymentRepository @Inject constructor() : PaymentRepository {
    private val paymentsFlow = MutableStateFlow<List<Payment>>(
        listOf(
            Payment(
                paymentId = "pay_1",
                clientId = "client_1",
                clientName = "María García",
                date = System.currentTimeMillis() - 86400000L * 2,
                amount = 2000.0,
                method = "Efectivo",
                concept = "Abono Parcial"
            ),
            Payment(
                paymentId = "pay_2",
                clientId = "client_2",
                clientName = "Carlos López",
                date = System.currentTimeMillis() - 86400000L * 5,
                amount = 12000.0,
                method = "Transferencia",
                concept = "Abono Sesiones Mensuales"
            )
        )
    )

    override fun getPayments(tenantId: String): Flow<List<Payment>> = paymentsFlow.asStateFlow()

    override suspend fun addPayment(tenantId: String, payment: Payment): Result<String> {
        val currentList = paymentsFlow.value.toMutableList()
        val newId = "pay_" + System.currentTimeMillis()
        val newPayment = payment.copy(paymentId = newId)
        currentList.add(0, newPayment)
        paymentsFlow.value = currentList
        return Result.success(newId)
    }

    override suspend fun updatePayment(tenantId: String, payment: Payment): Result<Unit> {
        val currentList = paymentsFlow.value.toMutableList()
        val index = currentList.indexOfFirst { it.paymentId == payment.paymentId }
        if (index >= 0) {
            currentList[index] = payment
            paymentsFlow.value = currentList
        }
        return Result.success(Unit)
    }

    override suspend fun deletePayment(tenantId: String, paymentId: String): Result<Unit> {
        val currentList = paymentsFlow.value.toMutableList()
        currentList.removeAll { it.paymentId == paymentId }
        paymentsFlow.value = currentList
        return Result.success(Unit)
    }
}

@Singleton
class MockAccountRepository @Inject constructor(
    private val clientRepository: MockClientRepository
) : AccountRepository {
    private val movementsMap = MutableStateFlow<Map<String, List<AccountMovement>>>(
        mapOf(
            "client_1" to listOf(
                AccountMovement(
                    movementId = "mov_1",
                    clientId = "client_1",
                    date = System.currentTimeMillis() - 86400000L * 5,
                    type = MovementType.CHARGE,
                    amount = 4500.0,
                    concept = "Atención Podológica Completa",
                    method = "-"
                ),
                AccountMovement(
                    movementId = "mov_2",
                    clientId = "client_1",
                    date = System.currentTimeMillis() - 86400000L * 2,
                    type = MovementType.PAYMENT,
                    amount = 2000.0,
                    concept = "Abono Parcial",
                    method = "Efectivo"
                )
            ),
            "client_3" to listOf(
                AccountMovement(
                    movementId = "mov_3",
                    clientId = "client_3",
                    date = System.currentTimeMillis() - 86400000L * 3,
                    type = MovementType.CHARGE,
                    amount = 5000.0,
                    concept = "Tratamiento y Ficha Médica",
                    method = "-"
                )
            )
        )
    )

    override fun getAccountMovements(tenantId: String, clientId: String): Flow<List<AccountMovement>> {
        return movementsMap.map { map -> map[clientId] ?: emptyList() }
    }

    override suspend fun addMovement(tenantId: String, movement: AccountMovement): Result<String> {
        val currentMap = movementsMap.value.toMutableMap()
        val clientMovements = (currentMap[movement.clientId] ?: emptyList()).toMutableList()
        val newId = "mov_" + System.currentTimeMillis()
        val newMov = movement.copy(movementId = newId)
        clientMovements.add(0, newMov)
        currentMap[movement.clientId] = clientMovements
        movementsMap.value = currentMap

        // Update Client Balance dynamically from all current movements
        val client = clientRepository.getClientById(tenantId, movement.clientId).getOrNull()
        if (client != null) {
            val totalCharged = clientMovements.filter { it.type == MovementType.CHARGE }.sumOf { it.amount }
            val totalPaid = clientMovements.filter { it.type == MovementType.PAYMENT }.sumOf { it.amount }
            val newBalance = totalCharged - totalPaid
            clientRepository.saveClient(tenantId, client.copy(balance = newBalance))
        }

        return Result.success(newId)
    }

    override suspend fun updateMovement(tenantId: String, movement: AccountMovement): Result<Unit> {
        val currentMap = movementsMap.value.toMutableMap()
        val clientMovements = (currentMap[movement.clientId] ?: emptyList()).toMutableList()
        val index = clientMovements.indexOfFirst { it.movementId == movement.movementId }
        if (index >= 0) {
            clientMovements[index] = movement
            currentMap[movement.clientId] = clientMovements
            movementsMap.value = currentMap

            val client = clientRepository.getClientById(tenantId, movement.clientId).getOrNull()
            if (client != null) {
                val totalCharged = clientMovements.filter { it.type == MovementType.CHARGE }.sumOf { it.amount }
                val totalPaid = clientMovements.filter { it.type == MovementType.PAYMENT }.sumOf { it.amount }
                val newBalance = totalCharged - totalPaid
                clientRepository.saveClient(tenantId, client.copy(balance = newBalance))
            }
        }
        return Result.success(Unit)
    }

    override suspend fun deleteMovement(tenantId: String, clientId: String, movementId: String): Result<Unit> {
        val currentMap = movementsMap.value.toMutableMap()
        val clientMovements = (currentMap[clientId] ?: emptyList()).filterNot { it.movementId == movementId }.toMutableList()
        currentMap[clientId] = clientMovements
        movementsMap.value = currentMap

        val client = clientRepository.getClientById(tenantId, clientId).getOrNull()
        if (client != null) {
            val totalCharged = clientMovements.filter { it.type == MovementType.CHARGE }.sumOf { it.amount }
            val totalPaid = clientMovements.filter { it.type == MovementType.PAYMENT }.sumOf { it.amount }
            val newBalance = totalCharged - totalPaid
            clientRepository.saveClient(tenantId, client.copy(balance = newBalance))
        }
        return Result.success(Unit)
    }
}

@Singleton
class MockAppointmentRepository @Inject constructor() : AppointmentRepository {
    private val appointmentsFlow = MutableStateFlow<List<Appointment>>(
        listOf(
            Appointment(
                appointmentId = "app_1",
                clientId = "client_1",
                clientName = "María García",
                dateTime = System.currentTimeMillis() + 86400000L * 1,
                status = "scheduled",
                notes = "Control de curación espiculotomía"
            ),
            Appointment(
                appointmentId = "app_2",
                clientId = "client_2",
                clientName = "Carlos López",
                dateTime = System.currentTimeMillis() + 86400000L * 2,
                status = "scheduled",
                notes = "Sesión de rutina"
            ),
            Appointment(
                appointmentId = "app_3",
                clientId = "client_3",
                clientName = "Ana Fernández",
                dateTime = System.currentTimeMillis() - 86400000L * 1,
                status = "completed",
                notes = "Atención general"
            )
        )
    )

    override fun getAppointments(tenantId: String): Flow<List<Appointment>> = appointmentsFlow.asStateFlow()

    override suspend fun saveAppointment(tenantId: String, appointment: Appointment): Result<String> {
        val currentList = appointmentsFlow.value.toMutableList()
        val newId = if (appointment.appointmentId.isEmpty()) "app_" + System.currentTimeMillis() else appointment.appointmentId
        val updated = appointment.copy(appointmentId = newId)
        val existingIndex = currentList.indexOfFirst { it.appointmentId == newId }
        if (existingIndex >= 0) {
            currentList[existingIndex] = updated
        } else {
            currentList.add(0, updated)
        }
        appointmentsFlow.value = currentList
        return Result.success(newId)
    }

    override suspend fun updateStatus(tenantId: String, appointmentId: String, status: String): Result<Unit> {
        val currentList = appointmentsFlow.value.toMutableList()
        val index = currentList.indexOfFirst { it.appointmentId == appointmentId }
        if (index >= 0) {
            currentList[index] = currentList[index].copy(status = status)
            appointmentsFlow.value = currentList
        }
        return Result.success(Unit)
    }

    override suspend fun deleteAppointment(
        tenantId: String,
        appointmentId: String
    ): Result<Unit> {
        val currentList = appointmentsFlow.value.toMutableList()
        currentList.removeAll { it.appointmentId == appointmentId }
        appointmentsFlow.value = currentList
        return Result.success(Unit)
    }
}

@Singleton
class MockUserRepository @Inject constructor() : UserRepository {
    private val usersMap = MutableStateFlow<Map<String, User>>(
        mapOf(
            "owner_123" to User(
                uid = "owner_123",
                name = "Dr. Alejandro",
                lastName = "Martínez",
                email = "alejandro.martinez@documed.com",
                isNewUser = false,
                isEmailVerified = true,
                subscriptionExpiresAt = System.currentTimeMillis() + 365L * 24 * 60 * 60 * 1000,
                activePlanTier = "professional",
                appType = "documed"
            )
        )
    )

    override fun observeUserProfile(uid: String): Flow<User?> {
        return usersMap.map { map -> map[uid] }
    }

    override suspend fun getUserProfile(uid: String): Result<User?> {
        return Result.success(usersMap.value[uid])
    }

    override suspend fun saveUserProfile(user: User): Result<Unit> {
        val current = usersMap.value.toMutableMap()
        current[user.uid] = user
        usersMap.value = current
        return Result.success(Unit)
    }

    override suspend fun updateUserProfile(uid: String, name: String, lastName: String): Result<Unit> {
        val current = usersMap.value.toMutableMap()
        val existing = current[uid] ?: User(uid = uid)
        current[uid] = existing.copy(name = name, lastName = lastName)
        usersMap.value = current
        return Result.success(Unit)
    }
}

@Singleton
class MockSubscriptionRepository @Inject constructor() : SubscriptionRepository {
    private val configFlow = MutableStateFlow(
        SubscriptionConfig(
            plans = listOf(
                SubscriptionPlan(id = "basic", name = "Básico", maxClients = 150, maxAppointmentsPerMonth = 200),
                SubscriptionPlan(id = "pro", name = "Profesional", maxClients = 10000, maxAppointmentsPerMonth = 1000)
            )
        )
    )

    override fun getSubscriptionConfig(): Flow<SubscriptionConfig> = configFlow.asStateFlow()

    override fun getPaymentRequests(uid: String): Flow<List<PaymentRequest>> = flowOf(emptyList())

    override suspend fun createPaymentRequest(
        uid: String,
        paymentRequest: PaymentRequest
    ): Result<String> = Result.success("req_123")

    override suspend fun deletePaymentRequest(
        uid: String,
        requestId: String
    ): Result<Unit> = Result.success(Unit)

    override suspend fun createMercadoPagoCheckout(
        planTier: String,
        billingCycle: String
    ): Result<String> = Result.success("https://www.mercadopago.com.ar/checkout/v1/redirect?pref_id=mock")
}
