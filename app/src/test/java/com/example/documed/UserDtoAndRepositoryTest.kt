package com.example.documed

import com.example.documed.data.remote.dto.UserDto
import com.example.documed.data.repository.mock.MockUserRepository
import com.example.documed.data.service.MockAnalyticsService
import com.example.documed.domain.model.User
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UserDtoAndRepositoryTest {

    @Test
    fun userDto_conversionToDomainAndBack_isAccurate() {
        val user = User(
            uid = "u123",
            name = "Carlos",
            lastName = "Gómez",
            email = "carlos@example.com",
            isNewUser = false,
            subscriptionExpiresAt = 1700000000000L,
            isManuallyEnabled = true,
            isEmailVerified = true,
            activePlanTier = "",
            searchTerms = listOf("carlos", "gómez"),
            appType = "documed"
        )

        val dto = UserDto.fromDomain(user)
        val domainBack = dto.toDomain()

        assertEquals(user.uid, domainBack.uid)
        assertEquals(user.name, domainBack.name)
        assertEquals(user.lastName, domainBack.lastName)
        assertEquals(user.email, domainBack.email)
        assertEquals(user.isNewUser, domainBack.isNewUser)
        assertEquals(user.isEmailVerified, domainBack.isEmailVerified)
        assertEquals(user.activePlanTier, domainBack.activePlanTier)
        assertEquals(user.appType, domainBack.appType)
    }

    @Test
    fun mockUserRepository_getUserProfileAndSave_worksCorrectly() = runTest {
        val repository = MockUserRepository()

        val initialUser = repository.getUserProfile("owner_123").getOrNull()
        assertNotNull(initialUser)
        assertEquals("Dr. Alejandro", initialUser?.name)

        repository.updateUserProfile("owner_123", "Dr. Alejandro Javier", "Martínez Silva")

        val updatedUser = repository.observeUserProfile("owner_123").first()
        assertNotNull(updatedUser)
        assertEquals("Dr. Alejandro Javier", updatedUser?.name)
        assertEquals("Martínez Silva", updatedUser?.lastName)
    }

    @Test
    fun mockAnalyticsService_logsEventsAndErrors() {
        val analytics = MockAnalyticsService()

        analytics.logEvent("user_profile_updated", mapOf("uid" to "u123"))
        analytics.setUserProperty("plan_tier", "pro")
        analytics.logError(RuntimeException("Test error"), "Something failed")

        assertEquals(1, analytics.loggedEvents.size)
        assertEquals("user_profile_updated", analytics.loggedEvents[0].first)
        assertEquals("pro", analytics.userProperties["plan_tier"])
        assertEquals(1, analytics.loggedErrors.size)
        assertTrue(analytics.loggedErrors[0].first is RuntimeException)
    }
}
