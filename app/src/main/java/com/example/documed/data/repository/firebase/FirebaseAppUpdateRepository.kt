package com.example.documed.data.repository.firebase

import com.example.documed.data.remote.dto.AppReleaseDto
import com.example.documed.domain.model.AppReleaseConfig
import com.example.documed.domain.repository.AppUpdateRepository
import com.example.documed.util.AppLogger
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseAppUpdateRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) : AppUpdateRepository {

    companion object {
        const val RELEASE_DOC_PATH = "appConfig/documed/releases/current"
    }

    override fun getAppReleaseConfig(): Flow<AppReleaseConfig> = callbackFlow {
        val docRef = firestore.document(RELEASE_DOC_PATH)

        val registration = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                AppLogger.e("AppUpdateRepo", "Error listening to release config at $RELEASE_DOC_PATH: ${error.localizedMessage}", error)
                trySend(AppReleaseConfig())
                return@addSnapshotListener
            }

            if (snapshot != null && snapshot.exists() && snapshot.data != null) {
                val dto = AppReleaseDto.fromMap(snapshot.data)
                AppLogger.i("AppUpdateRepo", "Release config loaded successfully from $RELEASE_DOC_PATH: $dto")
                trySend(dto.toDomain())
            } else {
                AppLogger.w("AppUpdateRepo", "Document $RELEASE_DOC_PATH does not exist or has no data")
                trySend(AppReleaseConfig())
            }
        }

        awaitClose { registration.remove() }
    }

    override suspend fun fetchAppReleaseConfig(): Result<AppReleaseConfig> {
        return try {
            val snapshot = firestore.document(RELEASE_DOC_PATH).get().await()
            if (snapshot.exists() && snapshot.data != null) {
                val dto = AppReleaseDto.fromMap(snapshot.data)
                Result.success(dto.toDomain())
            } else {
                Result.success(AppReleaseConfig())
            }
        } catch (e: Exception) {
            AppLogger.e("AppUpdateRepo", "Error fetching release config at $RELEASE_DOC_PATH", e)
            Result.failure(e)
        }
    }
}
