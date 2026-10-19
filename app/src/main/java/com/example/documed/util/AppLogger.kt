package com.example.documed.util

import android.util.Log

/**
 * Utilidad centralizada para los logs de la aplicación DocuMed.
 * Permite filtrar fácilmente por la etiqueta base "DocuMedApp".
 */
object AppLogger {
    private const val BASE_TAG = "DocuMedApp"

    fun d(screenOrProcess: String, message: String) {
        try {
            Log.d("${BASE_TAG}_$screenOrProcess", message)
        } catch (_: Throwable) {
            println("[DEBUG] ${BASE_TAG}_$screenOrProcess: $message")
        }
    }

    fun e(screenOrProcess: String, message: String, throwable: Throwable? = null) {
        try {
            if (throwable != null) {
                Log.e("${BASE_TAG}_$screenOrProcess", message, throwable)
            } else {
                Log.e("${BASE_TAG}_$screenOrProcess", message)
            }
        } catch (_: Throwable) {
            println("[ERROR] ${BASE_TAG}_$screenOrProcess: $message")
            throwable?.printStackTrace()
        }
    }

    fun i(screenOrProcess: String, message: String) {
        try {
            Log.i("${BASE_TAG}_$screenOrProcess", message)
        } catch (_: Throwable) {
            println("[INFO] ${BASE_TAG}_$screenOrProcess: $message")
        }
    }

    fun w(screenOrProcess: String, message: String) {
        try {
            Log.w("${BASE_TAG}_$screenOrProcess", message)
        } catch (_: Throwable) {
            println("[WARN] ${BASE_TAG}_$screenOrProcess: $message")
        }
    }
}