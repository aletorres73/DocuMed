package com.example.documed.domain.usecase

import com.example.documed.domain.model.AppReleaseConfig
import com.example.documed.domain.model.UpdateState
import com.example.documed.domain.repository.AppUpdateRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

fun compareVersions(v1: String, v2: String): Int {
    val cleanV1 = v1.trim().removePrefix("v").removePrefix("V")
    val cleanV2 = v2.trim().removePrefix("v").removePrefix("V")

    if (cleanV1.isEmpty() && cleanV2.isEmpty()) return 0
    if (cleanV1.isEmpty()) return -1
    if (cleanV2.isEmpty()) return 1

    val parts1 = cleanV1.split(".").map { part -> part.filter { it.isDigit() }.toIntOrNull() ?: 0 }
    val parts2 = cleanV2.split(".").map { part -> part.filter { it.isDigit() }.toIntOrNull() ?: 0 }

    val maxLength = maxOf(parts1.size, parts2.size)

    for (i in 0 until maxLength) {
        val p1 = parts1.getOrElse(i) { 0 }
        val p2 = parts2.getOrElse(i) { 0 }

        if (p1 != p2) return p1.compareTo(p2)
    }

    return 0
}

class CheckAppUpdateUseCase @Inject constructor(
    private val appUpdateRepository: AppUpdateRepository
) {
    fun checkUpdate(installedVersion: String): Flow<Pair<UpdateState, AppReleaseConfig>> {
        return appUpdateRepository.getAppReleaseConfig().map { remoteConfig ->
            evaluateUpdate(installedVersion, remoteConfig) to remoteConfig
        }
    }

    suspend fun fetchAndEvaluate(installedVersion: String): Pair<UpdateState, AppReleaseConfig> {
        val result = appUpdateRepository.fetchAppReleaseConfig()
        val remoteConfig = result.getOrDefault(AppReleaseConfig())
        return evaluateUpdate(installedVersion, remoteConfig) to remoteConfig
    }

    fun evaluateUpdate(installedVersion: String, remote: AppReleaseConfig): UpdateState {
        if (!remote.enable) {
            return UpdateState.OK
        }

        if (remote.minSupported.isNotBlank() && compareVersions(installedVersion, remote.minSupported) < 0) {
            return UpdateState.FORCE_UPDATE
        }

        if (remote.versionName.isNotBlank() && compareVersions(installedVersion, remote.versionName) < 0) {
            return UpdateState.OPTIONAL_UPDATE
        }

        return UpdateState.OK
    }
}
