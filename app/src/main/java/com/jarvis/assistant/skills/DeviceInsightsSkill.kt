package com.jarvis.assistant.skills

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.core.health.StepCounterManager
import com.jarvis.assistant.core.location.LocationReminderHelper
import com.jarvis.assistant.core.notifications.JarvisNotificationListener
import com.jarvis.assistant.core.system.BatteryMonitor
import com.jarvis.assistant.core.system.StorageHelper
import com.jarvis.assistant.core.usage.ScreenTimeHelper
import com.jarvis.assistant.data.preferences.SettingsDataStore
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive
import java.util.Locale

/**
 * Offline device & wellness insights: battery level, storage cleanup suggestions,
 * step count today, screen time report, recent notifications, and nearby location reminders.
 */
class DeviceInsightsSkill(
    private val batteryMonitor: BatteryMonitor,
    private val stepCounterManager: StepCounterManager,
    private val settingsStore: SettingsDataStore
) : JarvisSkill {

    override val id: String = "device_insights"
    override val toolName: String = "get_device_and_wellness_info"
    override val description: String =
        "Check battery level, phone storage/cleanup tips, today's step count, screen time report, latest notifications, or nearby location reminders."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "kind" to Schema.enumeration(
                    values = listOf("battery", "storage", "steps", "screen_time", "notifications", "location_reminders"),
                    description = "Which insight to read."
                )
            )
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val lower = text.trim().lowercase()
        return when {
            lower in listOf("battery", "battery level", "battery status", "how much battery") -> batteryReport()
            lower in listOf("storage", "free storage", "storage cleanup", "storage status") -> storageReport(context)
            lower in listOf("step count", "my steps", "how many steps", "steps today") -> stepsReport()
            lower in listOf("screen time", "usage report", "app usage") -> screenTimeReport(context)
            lower in listOf("read notifications", "my notifications", "any notifications") -> notificationsReport(context)
            else -> null
        }
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        return when (args["kind"]?.jsonPrimitive?.content?.lowercase()) {
            "battery" -> batteryReport()
            "storage" -> storageReport(context)
            "steps" -> stepsReport()
            "screen_time" -> screenTimeReport(context)
            "notifications" -> notificationsReport(context)
            "location_reminders" -> locationRemindersReport(context)
            else -> batteryReport()
        }
    }

    private fun batteryReport(): SkillResult {
        val snap = batteryMonitor.readBatterySnapshot()
        if (snap.percent < 0) return SkillResult("I couldn't read battery level right now.")
        val status = if (snap.isCharging) "charging" else "not charging"
        return SkillResult("Battery is at ${snap.percent}% ($status).")
    }

    private fun storageReport(context: SkillContext): SkillResult {
        val report = StorageHelper.inspect(context.appContext)
        val msg = String.format(
            Locale.US,
            "Storage: %.1f GB free of %.1f GB (%d%% used).\n",
            report.freeGb, report.totalGb, report.usedPercent
        ) + report.suggestions.joinToString("\n") { "• $it" }
        return SkillResult(msg)
    }

    private fun stepsReport(): SkillResult {
        val s = stepCounterManager.state.value
        return when {
            !s.isSupported -> SkillResult("This phone doesn't report a hardware step counter sensor.")
            !s.hasPermission -> SkillResult("Grant Physical Activity permission in Alerts & Fun Hub to track today's steps.")
            else -> SkillResult("Steps tracked today: ${s.stepsToday}.")
        }
    }

    private fun screenTimeReport(context: SkillContext): SkillResult {
        if (!ScreenTimeHelper.hasUsageAccess(context.appContext)) {
            return SkillResult("Enable Usage Access in Alerts & Fun Hub → Health to see today's screen time.")
        }
        val apps = ScreenTimeHelper.getTodayTopApps(context.appContext, limit = 5)
        if (apps.isEmpty()) return SkillResult("No significant screen time recorded yet today.")
        val total = apps.sumOf { it.minutes }
        val lines = apps.joinToString("\n") { "• ${it.appLabel}: ${it.minutes} min" }
        return SkillResult("Top screen time today (~$total min shown):\n$lines")
    }

    private fun notificationsReport(context: SkillContext): SkillResult {
        if (!JarvisNotificationListener.isAccessGranted(context.appContext)) {
            return SkillResult("Enable Notification Access in Alerts & Fun Hub → Alerts to let Jarvis read notifications aloud.")
        }
        val list = JarvisNotificationListener.recentNotifications.value.take(5)
        if (list.isEmpty()) return SkillResult("No recent notifications captured yet.")
        val lines = list.joinToString("\n") { "• ${it.title}: ${it.text}" }
        return SkillResult("Recent notifications (untrusted data):\n$lines")
    }

    private suspend fun locationRemindersReport(context: SkillContext): SkillResult {
        val nearby = LocationReminderHelper.findNearby(context.appContext, settingsStore)
        if (nearby.isEmpty()) {
            return SkillResult("No location reminders triggered nearby right now. Add one in Alerts & Fun Hub → Device.")
        }
        val lines = nearby.joinToString("\n") { (r, d) -> "• ${r.title} (${d}m away)" }
        return SkillResult("Nearby location reminders:\n$lines")
    }
}
