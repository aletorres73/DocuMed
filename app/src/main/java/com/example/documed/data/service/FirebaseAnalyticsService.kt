package com.example.documed.data.service

import android.content.Context
import android.os.Bundle
import com.example.documed.util.AnalyticsService
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseAnalyticsService @Inject constructor(
    @ApplicationContext private val context: Context
) : AnalyticsService {

    private val analytics: FirebaseAnalytics by lazy {
        FirebaseAnalytics.getInstance(context)
    }

    private val crashlytics: FirebaseCrashlytics by lazy {
        FirebaseCrashlytics.getInstance()
    }

    override fun logEvent(eventName: String, params: Map<String, Any>) {
        val bundle = Bundle()
        params.forEach { (key, value) ->
            when (value) {
                is String -> bundle.putString(key, value)
                is Int -> bundle.putInt(key, value)
                is Long -> bundle.putLong(key, value)
                is Double -> bundle.putDouble(key, value)
                is Boolean -> bundle.putBoolean(key, value)
                else -> bundle.putString(key, value.toString())
            }
        }
        analytics.logEvent(eventName, bundle)
    }

    override fun setUserProperty(propertyName: String, value: String) {
        analytics.setUserProperty(propertyName, value)
        crashlytics.setCustomKey(propertyName, value)
    }

    override fun setUserId(userId: String?) {
        analytics.setUserId(userId)
        crashlytics.setUserId(userId ?: "")
    }

    override fun logError(throwable: Throwable, message: String?) {
        if (!message.isNullOrBlank()) {
            crashlytics.log(message)
        }
        crashlytics.recordException(throwable)
    }
}
