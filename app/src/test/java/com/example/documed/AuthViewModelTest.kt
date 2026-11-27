package com.example.documed

import com.example.documed.data.dictionary.TermDictionaryProvider
import com.example.documed.data.repository.mock.MockAuthRepository
import com.example.documed.domain.model.BusinessCategory
import com.example.documed.ui.screens.auth.AuthViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {

    private lateinit var authRepository: MockAuthRepository
    private lateinit var viewModel: AuthViewModel
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        authRepository = MockAuthRepository()
        viewModel = AuthViewModel(authRepository, TermDictionaryProvider())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `register rejects blank name and does not invoke onSuccess`() = runTest {
        var successCalled = false

        viewModel.register(
            name = "   ",
            lastName = "Pérez",
            email = "juan@documed.com",
            pass = "secret123",
            businessName = "Consultorio Central",
            category = BusinessCategory.PODIATRY.id,
            onSuccess = { successCalled = true }
        )
        advanceUntilIdle()

        assertFalse(successCalled)
        assertEquals("Por favor, ingresa tu nombre y apellido.", viewModel.authError.value)
        assertNull(authRepository.lastRegisteredUser)
    }

    @Test
    fun `register rejects blank lastName and does not invoke onSuccess`() = runTest {
        var successCalled = false

        viewModel.register(
            name = "Juan",
            lastName = "",
            email = "juan@documed.com",
            pass = "secret123",
            businessName = "Consultorio Central",
            category = BusinessCategory.PODIATRY.id,
            onSuccess = { successCalled = true }
        )
        advanceUntilIdle()

        assertFalse(successCalled)
        assertEquals("Por favor, ingresa tu nombre y apellido.", viewModel.authError.value)
        assertNull(authRepository.lastRegisteredUser)
    }

    @Test
    fun `register rejects name or lastName exceeding 100 characters`() = runTest {
        var successCalled = false
        val overLimit = "a".repeat(101)

        viewModel.register(
            name = overLimit,
            lastName = "Pérez",
            email = "juan@documed.com",
            pass = "secret123",
            businessName = "Consultorio Central",
            category = BusinessCategory.PODIATRY.id,
            onSuccess = { successCalled = true }
        )
        advanceUntilIdle()

        assertFalse(successCalled)
        assertEquals(
            "El nombre y el apellido no pueden superar los 100 caracteres.",
            viewModel.authError.value
        )
        assertNull(authRepository.lastRegisteredUser)
    }

    @Test
    fun `register succeeds with valid name and lastName and trims values`() = runTest {
        var successCalled = false

        viewModel.register(
            name = "  Juan Carlos  ",
            lastName = "  Pérez Gómez ",
            email = " juan@documed.com ",
            pass = " secret123 ",
            businessName = " Consultorio Central ",
            category = BusinessCategory.PODIATRY.id,
            onSuccess = { successCalled = true }
        )
        advanceUntilIdle()

        assertTrue(successCalled)
        assertNull(viewModel.authError.value)
        val registeredUser = authRepository.lastRegisteredUser
        assertNotNull(registeredUser)
        assertEquals("Juan Carlos", registeredUser?.name)
        assertEquals("Pérez Gómez", registeredUser?.lastName)
        assertEquals("juan@documed.com", registeredUser?.email)
        assertEquals("Consultorio Central", viewModel.currentTenant.value?.businessName)
        assertEquals(registeredUser?.uid, viewModel.currentTenant.value?.ownerId)
    }

    @Test
    fun `mockAuthRepository register fails with IllegalArgumentException when name or lastName is blank`() = runTest {
        val blankNameResult = authRepository.register(
            name = " ",
            lastName = "Pérez",
            email = "juan@documed.com",
            password = "secret123",
            businessName = "Consultorio Central",
            category = BusinessCategory.PODIATRY.id
        )
        assertTrue(blankNameResult.isFailure)
        assertTrue(blankNameResult.exceptionOrNull() is IllegalArgumentException)

        val blankLastNameResult = authRepository.register(
            name = "Juan",
            lastName = "",
            email = "juan@documed.com",
            password = "secret123",
            businessName = "Consultorio Central",
            category = BusinessCategory.PODIATRY.id
        )
        assertTrue(blankLastNameResult.isFailure)
        assertTrue(blankLastNameResult.exceptionOrNull() is IllegalArgumentException)
    }
}
