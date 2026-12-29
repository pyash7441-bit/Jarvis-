package com.jarvis.assistant.core.usage

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Process
import android.provider.Settings
import java.util.Calendar

data class AppUsageRow(
    val appLabel: String,
    val packageName: String,
    val minutes: Long
)

/**
 * Reads today's screen time via Android's UsageStatsManager.
 * HONESTY NOTE: Requires manual Usage Access approval in Android Settings (not a standard popup).
 */
object ScreenTimeHelper {

    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun openUsageAccessSettings(context: Context) {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun getTodayTopApps(context: Context, limit: Int = 8): List<AppUsageRow> {
        if (!hasUsageAccess(context)) return emptyList()
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return emptyList()

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val now = System.currentTimeMillis()
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, cal.timeInMillis, now)
            ?: return emptyList()

        val pm = context.packageManager
        return stats
            .groupBy { it.packageName }
            .mapNotNull { (pkg, entries) ->
                val ms = entries.sumOf { it.totalTimeInForeground }
                val mins = ms / 60_000L
                if (mins <= 0L) return@mapNotNull null
                val label = runCatching {
                    val info = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(info).toString()
                }.getOrDefault(pkg.substringAfterLast('.'))
                AppUsageRow(appLabel = label, packageName = pkg, minutes = mins)
            }
            .sortedByDescending { it.minutes }
            .take(limit)
    }
}
