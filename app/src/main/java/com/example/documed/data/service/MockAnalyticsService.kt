package com.example.documed.data.service

import com.example.documed.util.AnalyticsService
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MockAnalyticsService @Inject constructor() : AnalyticsService {

    val loggedEvents = mutableListOf<Pair<String, Map<String, Any>>>()
    val userProperties = mutableMapOf<String, String>()
    var currentUserId: String? = null
    val loggedErrors = mutableListOf<Pair<Throwable, String?>>()

    override fun logEvent(eventName: String, params: Map<String, Any>) {
        loggedEvents.add(eventName to params)
    }

    override fun setUserProperty(propertyName: String, value: String) {
        userProperties[propertyName] = value
    }

    override fun setUserId(userId: String?) {
        currentUserId = userId
    }

    override fun logError(throwable: Throwable, message: String?) {
        loggedErrors.add(throwable to message)
    }
}
