package com.jarvis.assistant.skills

import android.app.AlarmManager
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.core.notifications.ReminderNotificationHelper
import com.jarvis.assistant.data.local.dao.LifeScheduleDao
import com.jarvis.assistant.data.local.entity.LifeScheduleEntity
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive

/**
 * Handles Habit, Water, Sleep, and Birthday reminders stored locally in Room.
 * Uses Play-safe AlarmManager.setInexactRepeating when POST_NOTIFICATIONS is granted.
 */
class LifeScheduleSkill(
    private val lifeScheduleDao: LifeScheduleDao
) : JarvisSkill {

    override val id: String = "life_schedules"
    override val toolName: String = "manage_life_reminder"
    override val description: String =
        "Add or list habit, water drinking, sleep bedtime, or birthday reminders."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "action" to Schema.enumeration(
                    values = listOf("add", "list"),
                    description = "Add a reminder or list saved ones."
                ),
                "kind" to Schema.enumeration(
                    values = listOf("habit", "water", "sleep", "birthday"),
                    description = "Type of reminder."
                ),
                "title" to Schema.string(description = "Name of habit/person/reminder, e.g. 'Drink water' or 'Mom birthday'."),
                "scheduleText" to Schema.string(description = "When/frequency, e.g. 'Every 2 hours', '22:30', or '15 Aug'.")
            ),
            optionalParameters = listOf("title", "scheduleText")
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val lower = text.trim().lowercase()
        if (lower.contains("remind me to drink water") || lower.contains("water reminder")) {
            return addReminder(
                context = context,
                kind = LifeScheduleEntity.KIND_WATER,
                title = "Drink water",
                scheduleText = "Every 2 hours",
                intervalMs = 2L * AlarmManager.INTERVAL_HOUR
            )
        }
        if (lower.contains("sleep reminder") || lower.contains("bedtime reminder")) {
            val time = Regex("""\b(\d{1,2}(?::\d{2})?\s*(?:am|pm)?)\b""", RegexOption.IGNORE_CASE)
                .find(text)?.value ?: "22:30"
            return addReminder(
                context = context,
                kind = LifeScheduleEntity.KIND_SLEEP,
                title = "Time to wind down & sleep",
                scheduleText = time,
                intervalMs = AlarmManager.INTERVAL_DAY
            )
        }
        return null
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val action = args["action"]?.jsonPrimitive?.content?.lowercase() ?: "list"
        val kind = args["kind"]?.jsonPrimitive?.content?.lowercase()
            ?.takeIf { it in listOf("habit", "water", "sleep", "birthday") }
            ?: LifeScheduleEntity.KIND_HABIT
        val title = args["title"]?.jsonPrimitive?.content?.trim().orEmpty()
        val scheduleText = args["scheduleText"]?.jsonPrimitive?.content?.trim().orEmpty()

        if (action == "list") {
            val items = lifeScheduleDao.getByKind(kind)
            if (items.isEmpty()) return SkillResult("No $kind reminders saved yet.")
            val summary = items.joinToString("\n") { "• ${it.title} (${it.scheduleText})" }
            return SkillResult("Your $kind reminders:\n$summary", dataForAi = mapOf("reminders" to summary))
        }

        val intervalMs = when (kind) {
            LifeScheduleEntity.KIND_WATER -> 2L * AlarmManager.INTERVAL_HOUR
            LifeScheduleEntity.KIND_HABIT, LifeScheduleEntity.KIND_SLEEP -> AlarmManager.INTERVAL_DAY
            else -> null
        }
        return addReminder(
            context = context,
            kind = kind,
            title = title.ifBlank { "$kind reminder" },
            scheduleText = scheduleText.ifBlank { if (kind == "water") "Every 2 hours" else "Daily" },
            intervalMs = intervalMs
        )
    }

    private suspend fun addReminder(
        context: SkillContext,
        kind: String,
        title: String,
        scheduleText: String,
        intervalMs: Long?
    ): SkillResult {
        val id = lifeScheduleDao.insert(
            LifeScheduleEntity(
                kind = kind,
                title = title,
                scheduleText = scheduleText
            )
        )
        val hasNotif = ReminderNotificationHelper.hasNotificationPermission(context.appContext)
        if (intervalMs != null && hasNotif) {
            ReminderNotificationHelper.scheduleRepeating(
                context = context.appContext,
                requestCode = id.toInt() + 4000,
                title = "Jarvis · ${kind.replaceFirstChar { it.uppercase() }}",
                body = title,
                intervalMillis = intervalMs
            )
        }
        val extra = if (intervalMs != null && !hasNotif) {
            " Open the Life Hub to allow notification permission so I can alert you."
        } else {
            ""
        }
        return SkillResult(
            spokenReply = "Saved $kind reminder: \"$title\" ($scheduleText).$extra",
            dataForAi = mapOf("status" to "saved", "kind" to kind, "notificationsEnabled" to hasNotif.toString())
        )
    }
}
