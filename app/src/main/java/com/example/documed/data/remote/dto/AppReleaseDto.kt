package com.example.documed.data.remote.dto

import com.example.documed.domain.model.AppReleaseConfig

data class AppReleaseDto(
    val apkUrl: String? = null,
    val enable: Boolean? = null,
    val minSupported: String? = null,
    val releaseNotes: String? = null,
    val versionCode: Int? = null,
    val versionName: String? = null
) {
    fun toDomain(): AppReleaseConfig {
        return AppReleaseConfig(
            apkUrl = apkUrl?.trim() ?: "",
            enable = enable ?: true,
            minSupported = minSupported?.trim() ?: "",
            releaseNotes = releaseNotes?.trim() ?: "",
            versionCode = versionCode ?: 0,
            versionName = versionName?.trim() ?: ""
        )
    }

    companion object {
        fun fromMap(data: Map<String, Any?>?): AppReleaseDto {
            if (data == null) return AppReleaseDto()

            val apkUrl = parseString(data, "apkUrl", "url", "downloadUrl")
            val enable = parseBooleanFlag(data, "enable", "enabled", "active", "status")
            val minSupported = parseString(data, "minSupported", "minSupportedVersion", "minVersion")
            val releaseNotes = parseString(data, "releaseNotes", "notes", "changelog", "description")
            val versionCode = parseInt(data, "versionCode", "code")
            val versionName = parseString(data, "versionName", "version", "name")

            return AppReleaseDto(
                apkUrl = apkUrl,
                enable = enable,
                minSupported = minSupported,
                releaseNotes = releaseNotes,
                versionCode = versionCode,
                versionName = versionName
            )
        }

        private fun parseString(map: Map<*, *>, vararg keys: String): String? {
            for (key in keys) {
                if (map.containsKey(key)) {
                    val value = map[key]?.toString()
                    if (!value.isNullOrBlank()) {
                        return value
                    }
                }
            }
            return null
        }

        private fun parseBooleanFlag(map: Map<*, *>, vararg keys: String): Boolean? {
            for (key in keys) {
                if (map.containsKey(key)) {
                    val value = map[key]
                    when (value) {
                        is Boolean -> return value
                        is String -> {
                            val lower = value.trim().lowercase()
                            if (lower in listOf("false", "0", "disabled", "off", "no")) return false
                            if (lower in listOf("true", "1", "enabled", "on", "yes")) return true
                        }
                        is Number -> return value.toInt() != 0
                    }
                }
            }
            return null
        }

        private fun parseInt(map: Map<*, *>, vararg keys: String): Int? {
            for (key in keys) {
                if (map.containsKey(key)) {
                    val value = map[key]
                    when (value) {
                        is Number -> return value.toInt()
                        is String -> return value.trim().toIntOrNull()
                    }
                }
            }
            return null
        }
    }
}

private fun String?.isNullOrBlank(): Boolean = this == null || this.trim().isEmpty()
