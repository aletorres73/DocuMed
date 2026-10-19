package com.example.documed

import com.example.documed.data.repository.mock.MockAppointmentRepository
import com.example.documed.data.repository.mock.MockAuthRepository
import com.example.documed.data.repository.mock.MockClientRepository
import com.example.documed.data.repository.mock.MockSubscriptionRepository
import com.example.documed.data.repository.mock.MockUserRepository
import com.example.documed.domain.service.UsageQuotaService
import com.example.documed.ui.screens.appointments.AppointmentViewModel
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
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class AppointmentViewModelTest {

    private lateinit var viewModel: AppointmentViewModel
    private lateinit var authRepository: MockAuthRepository
    private lateinit var userRepository: MockUserRepository
    private lateinit var subscriptionRepository: MockSubscriptionRepository
    private lateinit var clientRepository: MockClientRepository
    private lateinit var appointmentRepository: MockAppointmentRepository
    private lateinit var quotaService: UsageQuotaService

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        authRepository = MockAuthRepository()
        userRepository = MockUserRepository()
        subscriptionRepository = MockSubscriptionRepository()
        clientRepository = MockClientRepository()
        appointmentRepository = MockAppointmentRepository()
        quotaService = UsageQuotaService(clientRepository, appointmentRepository)

        viewModel = AppointmentViewModel(
            authRepository,
            userRepository,
            subscriptionRepository,
            appointmentRepository,
            quotaService
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state loads appointments and sets current date`() = runTest {
        val collectJob1 = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }
        val collectJob2 = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.appointments.collect() }

        advanceUntilIdle()

        val uiState = viewModel.uiState.value
        assertEquals(LocalDate.now(), uiState.selectedDate)

        val allApps = viewModel.appointments.value
        assertEquals(3, allApps.size)

        collectJob1.cancel()
        collectJob2.cancel()
    }

    @Test
    fun `saveAppointment adds new appointment`() = runTest {
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.appointments.collect() }
        advanceUntilIdle()

        val initialApps = viewModel.appointments.value.size

        viewModel.saveAppointment(
            clientId = "test_client_1",
            clientName = "Test Client",
            dateTime = System.currentTimeMillis(),
            notes = "Test Note",
            onDone = {}
        )

        advanceUntilIdle()

        val newApps = viewModel.appointments.value
        assertEquals(initialApps + 1, newApps.size)
        assertTrue(newApps.any { it.clientName == "Test Client" })

        collectJob.cancel()
    }

    @Test
    fun `updateStatus changes appointment status to completed`() = runTest {
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.appointments.collect() }
        advanceUntilIdle()

        viewModel.updateStatus("app_1", "completed")

        advanceUntilIdle()

        val apps = viewModel.appointments.value
        val app1 = apps.find { it.appointmentId == "app_1" }
        assertEquals("completed", app1?.status)

        collectJob.cancel()
    }

    @Test
    fun `onDateSelected updates selectedDate in uiState`() = runTest {
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }
        advanceUntilIdle()

        val tomorrow = LocalDate.now().plusDays(1)
        viewModel.onDateSelected(tomorrow)

        advanceUntilIdle()

        val uiState = viewModel.uiState.value
        assertEquals(tomorrow, uiState.selectedDate)

        collectJob.cancel()
    }
}
