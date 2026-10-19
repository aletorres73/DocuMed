package com.example.documed.domain.repository

import com.example.documed.domain.model.AppReleaseConfig
import kotlinx.coroutines.flow.Flow

interface AppUpdateRepository {
    fun getAppReleaseConfig(): Flow<AppReleaseConfig>
    suspend fun fetchAppReleaseConfig(): Result<AppReleaseConfig>
}
