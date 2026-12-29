package com.jarvis.assistant.skills

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.data.local.dao.CountdownDao
import com.jarvis.assistant.data.local.entity.CountdownEntity
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Countdowns to exams, trips, birthdays, and events stored locally in Room.
 */
class CountdownSkill(
    private val countdownDao: CountdownDao
) : JarvisSkill {

    override val id: String = "countdowns"
    override val toolName: String = "manage_countdown"
    override val description: String =
        "Add a countdown to an exam or event (YYYY-MM-DD), or list remaining days for all saved countdowns."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "action" to Schema.enumeration(
                    values = listOf("add", "list"),
                    description = "Add a countdown or list remaining days."
                ),
                "title" to Schema.string(description = "Exam or event name."),
                "dateIso" to Schema.string(description = "Target date in YYYY-MM-DD format."),
                "kind" to Schema.enumeration(
                    values = listOf("exam", "event"),
                    description = "Whether this is an exam or general event."
                )
            ),
            optionalParameters = listOf("title", "dateIso", "kind")
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val lower = text.trim().lowercase()
        if (lower in listOf("my countdowns", "show countdowns", "exam countdown", "days left")) {
            return listCountdowns()
        }
        return null
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val action = args["action"]?.jsonPrimitive?.content?.lowercase() ?: "list"
        if (action == "list") return listCountdowns()

        val title = args["title"]?.jsonPrimitive?.content?.trim().orEmpty()
        val dateIso = args["dateIso"]?.jsonPrimitive?.content?.trim().orEmpty()
        val kind = args["kind"]?.jsonPrimitive?.content?.lowercase()
            ?.takeIf { it == "exam" || it == "event" } ?: "event"

        if (title.isBlank() || dateIso.isBlank()) {
            return SkillResult("Please tell me the event name and date (YYYY-MM-DD).")
        }
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val parsed = runCatching { sdf.parse(dateIso)?.time }.getOrNull()
            ?: return SkillResult("I couldn't read the date \"$dateIso\". Use YYYY-MM-DD format.")

        countdownDao.insert(
            CountdownEntity(title = title, targetDateEpochMs = parsed, kind = kind)
        )
        val days = TimeUnit.MILLISECONDS.toDays(parsed - System.currentTimeMillis())
        val reply = "Added $kind countdown for \"$title\" on $dateIso (${formatDays(days)})."
        return SkillResult(spokenReply = reply, dataForAi = mapOf("status" to "added", "daysLeft" to days.toString()))
    }

    private suspend fun listCountdowns(): SkillResult {
        val all = countdownDao.getAll()
        if (all.isEmpty()) return SkillResult("You don't have any countdowns saved yet.")
        val now = System.currentTimeMillis()
        val lines = all.map { cd ->
            val days = TimeUnit.MILLISECONDS.toDays(cd.targetDateEpochMs - now)
            "• ${cd.title}: ${formatDays(days)}"
        }.joinToString("\n")
        return SkillResult("Your countdowns:\n$lines", dataForAi = mapOf("countdowns" to lines))
    }

    companion object {
        fun formatDays(days: Long): String = when {
            days > 1 -> "$days days left"
            days == 1L -> "1 day left"
            days == 0L -> "Today!"
            else -> "${-days} days ago"
        }
    }
}
