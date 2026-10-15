package com.example.documed.domain.repository

import com.example.documed.domain.model.User
import kotlinx.coroutines.flow.Flow

interface UserRepository {
    fun observeUserProfile(uid: String): Flow<User?>
    suspend fun getUserProfile(uid: String): Result<User?>
    suspend fun saveUserProfile(user: User): Result<Unit>
    suspend fun updateUserProfile(uid: String, name: String, lastName: String): Result<Unit>
}
