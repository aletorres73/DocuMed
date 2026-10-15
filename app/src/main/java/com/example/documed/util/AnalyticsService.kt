package com.example.documed.util

interface AnalyticsService {
    fun logEvent(eventName: String, params: Map<String, Any> = emptyMap())
    fun setUserProperty(propertyName: String, value: String)
    fun setUserId(userId: String?)
    fun logError(throwable: Throwable, message: String? = null)
}
