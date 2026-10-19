package com.example.documed

import com.example.documed.data.remote.dto.AppReleaseDto
import com.example.documed.domain.model.AppReleaseConfig
import com.example.documed.domain.model.UpdateState
import com.example.documed.domain.repository.AppUpdateRepository
import com.example.documed.domain.usecase.CheckAppUpdateUseCase
import com.example.documed.domain.usecase.compareVersions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class AppUpdateTest {

    @Test
    fun appReleaseDto_fromMap_parsesCanonicalAndAliasFieldsSafely() {
        val firestoreMap = mapOf(
            "apkUrl" to "https://documed.app/downloads/DocuMed-v1.2.0.apk",
            "enable" to true,
            "minSupported" to "1.0.0",
            "releaseNotes" to "Mejoras de rendimiento y corrección de errores.",
            "versionCode" to 12L,
            "versionName" to "1.2.0"
        )

        val dto = AppReleaseDto.fromMap(firestoreMap)
        val domain = dto.toDomain()

        assertEquals("https://documed.app/downloads/DocuMed-v1.2.0.apk", domain.apkUrl)
        assertTrue(domain.enable)
        assertEquals("1.0.0", domain.minSupported)
        assertEquals("Mejoras de rendimiento y corrección de errores.", domain.releaseNotes)
        assertEquals(12, domain.versionCode)
        assertEquals("1.2.0", domain.versionName)
    }

    @Test
    fun appReleaseDto_fromMap_handlesNullsMissingFieldsAndAliases() {
        val legacyOrMissingMap = mapOf(
            "url" to "https://documed.app/releases/app.apk",
            "enabled" to "true",
            "minVersion" to "1.1.0",
            "notes" to "Nuevas funcionalidades",
            "code" to "5",
            "version" to "1.1.5"
        )

        val dto = AppReleaseDto.fromMap(legacyOrMissingMap)
        val domain = dto.toDomain()

        assertEquals("https://documed.app/releases/app.apk", domain.apkUrl)
        assertTrue(domain.enable)
        assertEquals("1.1.0", domain.minSupported)
        assertEquals("Nuevas funcionalidades", domain.releaseNotes)
        assertEquals(5, domain.versionCode)
        assertEquals("1.1.5", domain.versionName)
    }

    @Test
    fun appReleaseDto_fromMap_withNullMap_returnsDefaultDto() {
        val dto = AppReleaseDto.fromMap(null)
        val domain = dto.toDomain()

        assertEquals("", domain.apkUrl)
        assertTrue(domain.enable)
        assertEquals("", domain.minSupported)
        assertEquals("", domain.releaseNotes)
        assertEquals(0, domain.versionCode)
        assertEquals("", domain.versionName)
    }

    @Test
    fun compareVersions_accuratelyComparesSemanticVersionStrings() {
        assertEquals(0, compareVersions("1.0.0", "1.0.0"))
        assertEquals(0, compareVersions("v1.0.0", "1.0.0"))
        assertEquals(0, compareVersions("1.0.0", "v1.0.0"))
        assertEquals(0, compareVersions("1.0", "1.0.0"))

        assertTrue(compareVersions("1.0.0", "1.0.1") < 0)
        assertTrue(compareVersions("1.0.0", "1.1.0") < 0)
        assertTrue(compareVersions("1.9.9", "2.0.0") < 0)

        assertTrue(compareVersions("1.1.0", "1.0.0") > 0)
        assertTrue(compareVersions("2.0.1", "2.0.0") > 0)
    }

    @Test
    fun checkAppUpdateUseCase_evaluatesUpdateStatesCorrectly() = runTest {
        val mockRepo = object : AppUpdateRepository {
            override fun getAppReleaseConfig(): Flow<AppReleaseConfig> = flowOf()
            override suspend fun fetchAppReleaseConfig(): Result<AppReleaseConfig> = Result.success(AppReleaseConfig())
        }
        val useCase = CheckAppUpdateUseCase(mockRepo)

        // Case 1: enable = false -> OK
        val disabledRemote = AppReleaseConfig(
            enable = false,
            minSupported = "2.0.0",
            versionName = "3.0.0"
        )
        assertEquals(UpdateState.OK, useCase.evaluateUpdate("1.0.0", disabledRemote))

        // Case 2: current version < minSupported -> FORCE_UPDATE
        val forceRemote = AppReleaseConfig(
            enable = true,
            minSupported = "1.5.0",
            versionName = "2.0.0"
        )
        assertEquals(UpdateState.FORCE_UPDATE, useCase.evaluateUpdate("1.0.0", forceRemote))

        // Case 3: minSupported <= current < versionName -> OPTIONAL_UPDATE
        val optionalRemote = AppReleaseConfig(
            enable = true,
            minSupported = "1.0.0",
            versionName = "1.2.0"
        )
        assertEquals(UpdateState.OPTIONAL_UPDATE, useCase.evaluateUpdate("1.0.0", optionalRemote))

        // Case 4: current >= versionName -> OK
        val upToDateRemote = AppReleaseConfig(
            enable = true,
            minSupported = "1.0.0",
            versionName = "1.0.0"
        )
        assertEquals(UpdateState.OK, useCase.evaluateUpdate("1.0.0", upToDateRemote))
    }
}
