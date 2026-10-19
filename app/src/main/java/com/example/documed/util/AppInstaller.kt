package com.example.documed.util

import android.app.DownloadManager
import android.content.Context
import android.os.Environment
import androidx.core.net.toUri

object AppInstaller {

    fun downloadAndInstall(context: Context, url: String, version: String): Boolean {
        if (url.isBlank()) {
            AppLogger.w("AppInstaller", "downloadAndInstall called with empty or blank URL")
            return false
        }

        val cleanVersion = version.trim().removePrefix("v").removePrefix("V").ifEmpty { "1.0.0" }
        val fileName = "DocuMed-v$cleanVersion.apk"

        AppLogger.i("AppInstaller", "Enqueuing download for $url as $fileName")

        return try {
            val request = DownloadManager.Request(url.toUri()).apply {
                setTitle("Actualizando DocuMed")
                setDescription("Descargando $fileName")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                setMimeType("application/vnd.android.package-archive")
            }

            val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            manager.enqueue(request)
            true
        } catch (e: Exception) {
            AppLogger.e("AppInstaller", "Error enqueuing APK download from $url", e)
            false
        }
    }
}
