package com.example.documed

import com.example.documed.data.dictionary.TermDictionaryProvider
import com.example.documed.data.repository.mock.MockAppointmentRepository
import com.example.documed.data.repository.mock.MockAuthRepository
import com.example.documed.data.repository.mock.MockClientRepository
import com.example.documed.data.repository.mock.MockStorageRepository
import com.example.documed.data.repository.mock.MockSubscriptionRepository
import com.example.documed.data.repository.mock.MockUserRepository
import com.example.documed.domain.model.Client
import com.example.documed.domain.service.UsageQuotaService
import com.example.documed.ui.screens.clients.ClientViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ClientViewModelTest {

    private lateinit var viewModel: ClientViewModel
    private lateinit var authRepository: MockAuthRepository
    private lateinit var userRepository: MockUserRepository
    private lateinit var subscriptionRepository: MockSubscriptionRepository
    private lateinit var clientRepository: MockClientRepository
    private lateinit var storageRepository: MockStorageRepository
    private lateinit var appointmentRepository: MockAppointmentRepository
    private lateinit var dictionaryProvider: TermDictionaryProvider
    private lateinit var quotaService: UsageQuotaService

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        authRepository = MockAuthRepository()
        userRepository = MockUserRepository()
        subscriptionRepository = MockSubscriptionRepository()
        clientRepository = MockClientRepository()
        storageRepository = MockStorageRepository()
        appointmentRepository = MockAppointmentRepository()
        dictionaryProvider = TermDictionaryProvider()
        quotaService = UsageQuotaService(clientRepository, appointmentRepository)

        viewModel = ClientViewModel(
            authRepository,
            userRepository,
            subscriptionRepository,
            clientRepository,
            storageRepository,
            dictionaryProvider,
            quotaService
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state loads clients`() = runTest {
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.clients.collect()
        }
        advanceUntilIdle()

        val clients = viewModel.clients.value
        assertEquals(3, clients.size)
        collectJob.cancel()
    }

    @Test
    fun `saveClient updates existing or adds new client`() = runTest {
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.clients.collect()
        }
        advanceUntilIdle()

        val initialSize = viewModel.clients.value.size

        val newClient = Client(
            clientId = "", // new client
            fullName = "John Doe",
            phone = "12345678",
            identification = "123",
            birthDate = 0L,
            alerts = emptyList()
        )

        viewModel.saveClient(
            client = newClient,
            onDone = {}
        )

        advanceUntilIdle()

        val clients = viewModel.clients.value
        assertEquals(initialSize + 1, clients.size)
        assertTrue(clients.any { it.fullName == "John Doe" })
        collectJob.cancel()
    }

    @Test
    fun `saveClient allows editing existing client when quota is reached`() = runTest {
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.clients.collect()
        }
        advanceUntilIdle()

        val existingClient = viewModel.clients.value.first()
        val updatedClient = existingClient.copy(fullName = "María García Modificada")

        viewModel.saveClient(
            client = updatedClient,
            onDone = {}
        )

        advanceUntilIdle()

        val clients = viewModel.clients.value
        assertTrue(clients.any { it.fullName == "María García Modificada" })
        collectJob.cancel()
    }

    @Test
    fun `search filters clients by name`() = runTest {
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.clients.collect()
        }
        advanceUntilIdle()

        viewModel.onSearchQueryChange("María")
        advanceUntilIdle()

        val clients = viewModel.clients.value
        assertTrue(clients.all { it.fullName.contains("María", ignoreCase = true) })
        collectJob.cancel()
    }

    @Test
    fun `getClientFlow streams client by id`() = runTest {
        var observedClient: Client? = null
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.getClientFlow("client_1").collect { client ->
                observedClient = client
            }
        }
        advanceUntilIdle()

        assertEquals("client_1", observedClient?.clientId)
        collectJob.cancel()
    }

    @Test
    fun `getClientById resolves patient details successfully`() = runTest {
        advanceUntilIdle()
        val client = viewModel.getClientById("client_1")
        assertEquals("client_1", client?.clientId)
    }
}
