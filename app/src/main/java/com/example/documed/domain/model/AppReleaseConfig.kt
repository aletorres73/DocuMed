package com.example.documed.domain.model

enum class UpdateState {
    OK,
    OPTIONAL_UPDATE,
    FORCE_UPDATE
}

data class AppReleaseConfig(
    val apkUrl: String = "",
    val enable: Boolean = true,
    val minSupported: String = "",
    val releaseNotes: String = "",
    val versionCode: Int = 0,
    val versionName: String = ""
)
