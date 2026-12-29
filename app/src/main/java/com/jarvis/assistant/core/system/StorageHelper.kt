package com.jarvis.assistant.core.system

import android.content.Context
import android.content.Intent
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import java.io.File
import java.util.Locale

data class StorageReport(
    val totalGb: Double,
    val freeGb: Double,
    val usedPercent: Int,
    val jarvisCacheMb: Double,
    val meetingsMb: Double,
    val suggestions: List<String>
)

/**
 * Reports device storage via StatFs and suggests safe cleanup options.
 * Privacy note: Android 11+ does not let normal apps inspect or delete other apps' caches.
 * Jarvis only cleans its own cache; for full cleanup it opens Android's Storage Settings.
 */
object StorageHelper {

    fun inspect(context: Context): StorageReport {
        val stat = StatFs(Environment.getDataDirectory().path)
        val totalBytes = stat.totalBytes.toDouble()
        val freeBytes = stat.availableBytes.toDouble()
        val totalGb = totalBytes / (1024.0 * 1024.0 * 1024.0)
        val freeGb = freeBytes / (1024.0 * 1024.0 * 1024.0)
        val usedPct = if (totalBytes > 0) (((totalBytes - freeBytes) / totalBytes) * 100.0).toInt() else 0

        val cacheMb = folderSizeBytes(context.cacheDir) / (1024.0 * 1024.0)
        val meetingsDir = File(context.filesDir, "meetings")
        val meetingsMb = folderSizeBytes(meetingsDir) / (1024.0 * 1024.0)

        val tips = mutableListOf<String>()
        if (usedPct >= 85) {
            tips += "Storage is ${usedPct}% full — delete large unused videos or apps in Android Storage Settings."
        } else {
            tips += String.format(Locale.US, "Healthy storage: %.1f GB free (%d%% used).", freeGb, usedPct)
        }
        if (cacheMb >= 5.0) {
            tips += String.format(Locale.US, "Jarvis temporary cache is %.1f MB — safe to clear.", cacheMb)
        }
        if (meetingsMb >= 10.0) {
            tips += String.format(Locale.US, "Saved meeting recordings use %.1f MB — delete old ones in Life Hub → Meetings.", meetingsMb)
        }
        tips += "Android protects other apps' files; tap 'Open Storage Settings' for system-wide cleanup."

        return StorageReport(
            totalGb = totalGb,
            freeGb = freeGb,
            usedPercent = usedPct,
            jarvisCacheMb = cacheMb,
            meetingsMb = meetingsMb,
            suggestions = tips
        )
    }

    fun clearJarvisCache(context: Context): Boolean {
        return runCatching { context.cacheDir.deleteRecursively() }.getOrDefault(false)
    }

    fun openStorageSettings(context: Context) {
        val intent = Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    private fun folderSizeBytes(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.listFiles()?.sumOf { folderSizeBytes(it) } ?: 0L
    }
}
