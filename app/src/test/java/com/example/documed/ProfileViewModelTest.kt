package com.example.documed

import com.example.documed.data.repository.mock.MockAuthRepository
import com.example.documed.data.repository.mock.MockUserRepository
import com.example.documed.data.service.MockAnalyticsService
import com.example.documed.domain.model.BusinessCategory
import com.example.documed.ui.screens.profile.ProfileViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {

    private lateinit var viewModel: ProfileViewModel
    private lateinit var authRepository: MockAuthRepository
    private lateinit var userRepository: MockUserRepository
    private lateinit var analyticsService: MockAnalyticsService

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        authRepository = MockAuthRepository()
        userRepository = MockUserRepository()
        analyticsService = MockAnalyticsService()
        viewModel = ProfileViewModel(authRepository, userRepository, analyticsService)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `currentTenant emits active tenant from repository`() = runTest {
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.currentTenant.collect()
        }
        advanceUntilIdle()

        val tenant = viewModel.currentTenant.value
        assertNotNull(tenant)
        assertEquals("Podología Centro Integral", tenant?.businessName)
        assertEquals(BusinessCategory.PODIATRY, tenant?.businessCategory)

        collectJob.cancel()
    }

    @Test
    fun `currentUserProfile emits user profile and updates correctly`() = runTest {
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.currentUserProfile.collect()
        }
        advanceUntilIdle()

        val profile = viewModel.currentUserProfile.value
        assertNotNull(profile)
        assertEquals("Dr. Alejandro", profile?.name)

        viewModel.updateUserProfile("Dr. Roberto", "Gómez")
        advanceUntilIdle()

        val updatedProfile = viewModel.currentUserProfile.value
        assertEquals("Dr. Roberto", updatedProfile?.name)
        assertEquals("Gómez", updatedProfile?.lastName)
        assertEquals(1, analyticsService.loggedEvents.size)
        assertEquals("user_profile_updated", analyticsService.loggedEvents[0].first)

        collectJob.cancel()
    }

    @Test
    fun `onCategorySelected updates business category and logs analytics`() = runTest {
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.currentTenant.collect()
        }
        advanceUntilIdle()

        viewModel.onCategorySelected(BusinessCategory.FITNESS)
        advanceUntilIdle()

        val updatedTenant = viewModel.currentTenant.value
        assertEquals(BusinessCategory.FITNESS, updatedTenant?.businessCategory)
        assertEquals(1, analyticsService.loggedEvents.size)
        assertEquals("category_updated", analyticsService.loggedEvents[0].first)

        collectJob.cancel()
    }

    @Test
    fun `updateBusinessName updates tenant business name and logs analytics`() = runTest {
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.currentTenant.collect()
        }
        advanceUntilIdle()

        viewModel.updateBusinessName("Clínica Médica del Este")
        advanceUntilIdle()

        val updatedTenant = viewModel.currentTenant.value
        assertEquals("Clínica Médica del Este", updatedTenant?.businessName)
        assertEquals(1, analyticsService.loggedEvents.size)
        assertEquals("business_name_updated", analyticsService.loggedEvents[0].first)

        collectJob.cancel()
    }
}
