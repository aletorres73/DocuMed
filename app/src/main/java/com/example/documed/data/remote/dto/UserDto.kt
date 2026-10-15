package com.example.documed.data.remote.dto

import com.example.documed.domain.model.User
import com.google.firebase.firestore.PropertyName

data class UserDto(
    val uid: String = "",
    val name: String = "",
    val lastName: String = "",
    val email: String = "",
    @get:PropertyName("isNewUser")
    val isNewUser: Boolean = true,
    val subscriptionExpiresAt: Long = 0L,
    @get:PropertyName("isManuallyEnabled")
    val isManuallyEnabled: Boolean = false,
    @get:PropertyName("isEmailVerified")
    val isEmailVerified: Boolean = false,
    val activePlanTier: String = "",
    val searchTerms: List<String> = emptyList(),
    val appType: String = "documed"
) {
    fun toDomain(): User {
        return User(
            uid = uid,
            name = name,
            lastName = lastName,
            email = email,
            isNewUser = isNewUser,
            subscriptionExpiresAt = subscriptionExpiresAt,
            isManuallyEnabled = isManuallyEnabled,
            isEmailVerified = isEmailVerified,
            activePlanTier = activePlanTier,
            searchTerms = searchTerms,
            appType = appType
        )
    }

    companion object {
        fun fromDomain(user: User): UserDto {
            val terms = user.searchTerms.ifEmpty {
                listOfNotNull(
                    user.name.lowercase().takeIf { it.isNotBlank() },
                    user.lastName.lowercase().takeIf { it.isNotBlank() },
                    user.email.lowercase().takeIf { it.isNotBlank() }
                )
            }
            return UserDto(
                uid = user.uid,
                name = user.name,
                lastName = user.lastName,
                email = user.email,
                isNewUser = user.isNewUser,
                subscriptionExpiresAt = user.subscriptionExpiresAt,
                isManuallyEnabled = user.isManuallyEnabled,
                isEmailVerified = user.isEmailVerified,
                activePlanTier = user.activePlanTier,
                searchTerms = terms,
                appType = user.appType
            )
        }
    }
}
