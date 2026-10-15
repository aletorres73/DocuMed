package com.example.documed.util

import android.util.Log

/**
 * Utilidad centralizada para los logs de la aplicación DocuMed.
 * Permite filtrar fácilmente por la etiqueta base "DocuMedApp".
 */
object AppLogger {
    private const val BASE_TAG = "DocuMedApp"

    fun d(screenOrProcess: String, message: String) {
        Log.d("${BASE_TAG}_$screenOrProcess", message)
    }

    fun e(screenOrProcess: String, message: String, throwable: Throwable? = null) {
        if (throwable != null) {
            Log.e("${BASE_TAG}_$screenOrProcess", message, throwable)
        } else {
            Log.e("${BASE_TAG}_$screenOrProcess", message)
        }
    }

    fun i(screenOrProcess: String, message: String) {
        Log.i("${BASE_TAG}_$screenOrProcess", message)
    }

    fun w(screenOrProcess: String, message: String) {
        Log.w("${BASE_TAG}_$screenOrProcess", message)
    }
}