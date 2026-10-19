package com.example.documed

import com.example.documed.data.repository.mock.MockAppointmentRepository
import com.example.documed.data.repository.mock.MockClientRepository
import com.example.documed.domain.model.Appointment
import com.example.documed.domain.model.SubscriptionConfig
import com.example.documed.domain.model.SubscriptionPlan
import com.example.documed.domain.model.User
import com.example.documed.domain.service.QuotaCheckResult
import com.example.documed.domain.service.UsageQuotaService
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Calendar

@OptIn(ExperimentalCoroutinesApi::class)
class UsageQuotaServiceTest {

    private lateinit var quotaService: UsageQuotaService
    private lateinit var clientRepository: MockClientRepository
    private lateinit var appointmentRepository: MockAppointmentRepository

    private val tenantId = "tenant_test"
    private val testUser = User(
        uid = "user_123",
        subscriptionExpiresAt = System.currentTimeMillis() + 86400000L * 30,
        activePlanTier = "basic"
    )

    private val testConfig = SubscriptionConfig(
        plans = listOf(
            SubscriptionPlan(
                id = "basic",
                name = "Básico",
                maxClients = 2,
                maxAppointmentsPerMonth = 3
            )
        )
    )

    @Before
    fun setup() {
        clientRepository = MockClientRepository()
        appointmentRepository = MockAppointmentRepository()
        quotaService = UsageQuotaService(clientRepository, appointmentRepository)
    }

    @Test
    fun `resolvePlanTier returns EXPIRED for null or expired user`() {
        assertEquals("EXPIRED", quotaService.resolvePlanTier(null))

        val expiredUser = testUser.copy(subscriptionExpiresAt = System.currentTimeMillis() - 1000L)
        assertEquals("EXPIRED", quotaService.resolvePlanTier(expiredUser))
    }

    @Test
    fun `resolvePlanTier returns PRO for manually enabled user`() {
        val manualUser = testUser.copy(isManuallyEnabled = true, subscriptionExpiresAt = System.currentTimeMillis() - 1000L)
        assertEquals("PRO", quotaService.resolvePlanTier(manualUser))
    }

    @Test
    fun `getUsageStats calculates client and monthly appointment count`() = runTest {
        val stats = quotaService.getUsageStats(tenantId, testUser, testConfig)

        assertEquals("BASIC", stats.activeTier)
        assertEquals(3, stats.clientUsage.current) // MockClientRepository has 3 clients
        assertEquals(2, stats.clientUsage.limit)
    }

    @Test
    fun `checkCanAddClient returns LimitReached when client count equals or exceeds limit`() = runTest {
        val check = quotaService.checkCanAddClient(tenantId, testUser, testConfig)

        assertTrue(check is QuotaCheckResult.LimitReached)
        val limitReached = check as QuotaCheckResult.LimitReached
        assertEquals(2, limitReached.limit)
        assertEquals(3, limitReached.current)
    }

    @Test
    fun `checkCanAddClient returns Allowed when client count is below limit`() = runTest {
        val customConfig = SubscriptionConfig(
            plans = listOf(
                SubscriptionPlan(id = "basic", maxClients = 10, maxAppointmentsPerMonth = 10)
            )
        )

        val check = quotaService.checkCanAddClient(tenantId, testUser, customConfig)
        assertEquals(QuotaCheckResult.Allowed, check)
    }

    @Test
    fun `checkCanAddAppointment excludes cancelled appointments`() = runTest {
        val cal = Calendar.getInstance()
        val currentMonthTime = cal.timeInMillis

        val app1 = Appointment(appointmentId = "a1", dateTime = currentMonthTime, status = "scheduled")
        val app2 = Appointment(appointmentId = "a2", dateTime = currentMonthTime, status = "completed")
        val app3 = Appointment(appointmentId = "a3", dateTime = currentMonthTime, status = "cancelled")

        appointmentRepository.saveAppointment(tenantId, app1)
        appointmentRepository.saveAppointment(tenantId, app2)
        appointmentRepository.saveAppointment(tenantId, app3)

        val config = SubscriptionConfig(
            plans = listOf(
                SubscriptionPlan(id = "basic", maxAppointmentsPerMonth = 10)
            )
        )

        val check = quotaService.checkCanAddAppointment(tenantId, testUser, config)
        assertEquals(QuotaCheckResult.Allowed, check)
    }
}
