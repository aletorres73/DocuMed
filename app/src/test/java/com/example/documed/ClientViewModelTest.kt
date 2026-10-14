package com.example.documed

import com.example.documed.data.dictionary.TermDictionaryProvider
import com.example.documed.data.repository.mock.MockAuthRepository
import com.example.documed.data.repository.mock.MockClientRepository
import com.example.documed.data.repository.mock.MockStorageRepository
import com.example.documed.domain.model.Client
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
    private lateinit var clientRepository: MockClientRepository
    private lateinit var storageRepository: MockStorageRepository
    private lateinit var dictionaryProvider: TermDictionaryProvider

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        authRepository = MockAuthRepository()
        clientRepository = MockClientRepository()
        storageRepository = MockStorageRepository()
        dictionaryProvider = TermDictionaryProvider()
        viewModel = ClientViewModel(authRepository, clientRepository, storageRepository, dictionaryProvider)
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
        // MockRepository has 3 clients by default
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
}
