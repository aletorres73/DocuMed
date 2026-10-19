package com.example.documed.data.repository.firebase

import com.example.documed.data.remote.dto.*
import com.example.documed.domain.model.*
import com.example.documed.domain.repository.*
import com.example.documed.util.AppLogger
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseAuthRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) : AuthRepository {

    override val currentUserId: String?
        get() = auth.currentUser?.uid

    override fun observeAuthState(): Flow<Boolean> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { authState ->
            trySend(authState.currentUser != null)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    override fun observeCurrentTenant(): Flow<Tenant?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { authState ->
            val uid = authState.currentUser?.uid
            if (uid == null) {
                trySend(null)
            } else {
                firestore.collection("tenants")
                    .whereEqualTo("ownerId", uid)
                    .limit(1)
                    .get()
                    .addOnSuccessListener { snapshot ->
                        val tenantDto = snapshot.documents.firstOrNull()?.toObject(TenantDto::class.java)
                        trySend(tenantDto?.toDomain())
                    }
                    .addOnFailureListener {
                        trySend(null)
                    }
            }
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    override suspend fun updateBusinessCategory(category: BusinessCategory): Result<Tenant> {
        val tenant = getCurrentTenant().getOrNull() ?: return Result.failure(Exception("Tenant not found"))
        val updated = tenant.copy(businessCategory = category)
        return try {
            val dto = TenantDto.fromDomain(updated)
            firestore.collection("tenants").document(updated.tenantId).set(dto).await()
            Result.success(updated)
        } catch(e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateBusinessName(name: String): Result<Tenant> {
        val tenant = getCurrentTenant().getOrNull() ?: return Result.failure(Exception("Tenant not found"))
        val updated = tenant.copy(businessName = name)
        return try {
            val dto = TenantDto.fromDomain(updated)
            firestore.collection("tenants").document(updated.tenantId).set(dto).await()
            Result.success(updated)
        } catch(e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getCurrentTenant(): Result<Tenant?> {
        val uid = currentUserId ?: return Result.success(null)
        return try {
            val snapshot = firestore.collection("tenants")
                .whereEqualTo("ownerId", uid)
                .limit(1)
                .get()
                .await()
            val tenantDto = snapshot.documents.firstOrNull()?.toObject(TenantDto::class.java)
            Result.success(tenantDto?.toDomain())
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

    override suspend fun register(email: String, password: String, businessName: String, category: String): Result<Tenant> {
        return try {
            val authResult = auth.createUserWithEmailAndPassword(email, password).await()
            val firebaseUser = authResult.user ?: throw IllegalStateException("User ID null")
            val uid = firebaseUser.uid

            // 1. Create canonical MDC user document in users/{uid}
            val userProfile = User(
                uid = uid,
                email = email,
                isNewUser = true,
                subscriptionExpiresAt = System.currentTimeMillis() + 30L * 24 * 60 * 60 * 1000,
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
            Result.success(tenant)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun logout() {
        auth.signOut()
    }
}

@Singleton
class FirebaseClientRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) : ClientRepository {

    override fun getClients(tenantId: String): Flow<List<Client>> = callbackFlow {
        if (tenantId.isEmpty()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }
        val registration = firestore.collection("tenants")
            .document(tenantId)
            .collection("clients")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    AppLogger.w("FirebaseClientRepo", "Error listening to clients: ${error.localizedMessage}")
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val clients = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(ClientDto::class.java)?.toDomain()
                } ?: emptyList()
                trySend(clients)
            }
        awaitClose { registration.remove() }
    }

    override suspend fun getClientById(tenantId: String, clientId: String): Result<Client?> {
        if (tenantId.isEmpty() || clientId.isEmpty()) {
            return Result.success(null)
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
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

@Singleton
class FirebaseEvolutionRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) : EvolutionRepository {

    override fun getEvolutions(tenantId: String, clientId: String): Flow<List<Evolution>> = callbackFlow {
        if (tenantId.isEmpty() || clientId.isEmpty()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }
        val registration = firestore.collection("tenants")
            .document(tenantId)
            .collection("clients")
            .document(clientId)
            .collection("evolutions")
            .orderBy("date", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    AppLogger.w("FirebaseEvoRepo", "Error listening to evolutions: ${error.localizedMessage}")
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val evos = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(EvolutionDto::class.java)?.toDomain()
                } ?: emptyList()
                trySend(evos)
            }
        awaitClose { registration.remove() }
    }

    override suspend fun getEvolutionById(tenantId: String, clientId: String, evolutionId: String): Result<Evolution?> {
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
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

@Singleton
class FirebasePaymentRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) : PaymentRepository {

    override fun getPayments(tenantId: String): Flow<List<Payment>> = callbackFlow {
        if (tenantId.isEmpty()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }
        val registration = firestore.collection("tenants")
            .document(tenantId)
            .collection("payments")
            .orderBy("date", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    AppLogger.w("FirebasePaymentRepo", "Error listening to payments: ${error.localizedMessage}")
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val payments = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(PaymentDto::class.java)?.toDomain()
                } ?: emptyList()
                trySend(payments)
            }
        awaitClose { registration.remove() }
    }

    override suspend fun addPayment(tenantId: String, payment: Payment): Result<String> {
        return try {
            val docRef = firestore.collection("tenants")
                .document(tenantId)
                .collection("payments")
                .document()
            val updated = payment.copy(paymentId = docRef.id)
            docRef.set(PaymentDto.fromDomain(updated)).await()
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
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

@Singleton
class FirebaseAccountRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) : AccountRepository {

    override fun getAccountMovements(tenantId: String, clientId: String): Flow<List<AccountMovement>> = callbackFlow {
        if (tenantId.isEmpty() || clientId.isEmpty()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }
        val registration = firestore.collection("tenants")
            .document(tenantId)
            .collection("clients")
            .document(clientId)
            .collection("account_movements")
            .orderBy("date", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    AppLogger.w("FirebaseAccountRepo", "Error listening to account movements: ${error.localizedMessage}")
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val movs = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(AccountMovementDto::class.java)?.toDomain()
                } ?: emptyList()
                trySend(movs)
            }
        awaitClose { registration.remove() }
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

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

@Singleton
class FirebaseAppointmentRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) : AppointmentRepository {

    override fun getAppointments(tenantId: String): Flow<List<Appointment>> = callbackFlow {
        if (tenantId.isEmpty()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }
        val registration = firestore.collection("tenants")
            .document(tenantId)
            .collection("appointments")
            .orderBy("dateTime", com.google.firebase.firestore.Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    AppLogger.w("FirebaseApptRepo", "Error listening to appointments: ${error.localizedMessage}")
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val apps = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(AppointmentDto::class.java)?.toDomain()
                } ?: emptyList()
                trySend(apps)
            }
        awaitClose { registration.remove() }
    }

    override suspend fun saveAppointment(tenantId: String, appointment: Appointment): Result<String> {
        return try {
            val collection = firestore.collection("tenants")
                .document(tenantId)
                .collection("appointments")
            val docRef = if (appointment.appointmentId.isEmpty()) collection.document() else collection.document(appointment.appointmentId)
            val updated = appointment.copy(appointmentId = docRef.id)
            docRef.set(AppointmentDto.fromDomain(updated)).await()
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
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

@Singleton
class FirebaseTenantRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) : TenantRepository {

    override suspend fun getTenant(tenantId: String): Result<Tenant?> {
        return try {
            val doc = firestore.collection("tenants").document(tenantId).get().await()
            Result.success(doc.toObject(TenantDto::class.java)?.toDomain())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun createOrUpdateTenant(tenant: Tenant): Result<Unit> {
        return try {
            val dto = TenantDto.fromDomain(tenant)
            firestore.collection("tenants").document(tenant.tenantId).set(dto).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

@Singleton
class FirebaseUserRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) : UserRepository {

    override fun observeUserProfile(uid: String): Flow<User?> = callbackFlow {
        if (uid.isEmpty()) {
            trySend(null)
            awaitClose {}
            return@callbackFlow
        }
        val registration = firestore.collection("users").document(uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    AppLogger.w("FirebaseUserRepo", "Error listening to user profile: ${error.localizedMessage}")
                    trySend(null)
                    return@addSnapshotListener
                }
                val user = snapshot?.toObject(UserDto::class.java)?.toDomain()
                trySend(user)
            }
        awaitClose { registration.remove() }
    }

    override suspend fun getUserProfile(uid: String): Result<User?> {
        return try {
            if (uid.isEmpty()) return Result.success(null)
            val doc = firestore.collection("users").document(uid).get().await()
            Result.success(doc.toObject(UserDto::class.java)?.toDomain())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun saveUserProfile(user: User): Result<Unit> {
        return try {
            val dto = UserDto.fromDomain(user)
            firestore.collection("users").document(user.uid).set(dto).await()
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
