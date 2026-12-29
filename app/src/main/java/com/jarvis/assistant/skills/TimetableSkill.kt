package com.jarvis.assistant.skills

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.data.local.dao.TimetableDao
import com.jarvis.assistant.data.local.entity.TimetableEntity
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Class or work timetable stored locally in Room.
 */
class TimetableSkill(
    private val timetableDao: TimetableDao
) : JarvisSkill {

    override val id: String = "timetable"
    override val toolName: String = "manage_timetable"
    override val description: String =
        "Add a class or work timetable slot, or check today's / a specific day's timetable."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "action" to Schema.enumeration(
                    values = listOf("add", "view"),
                    description = "Add an entry or view entries for a day."
                ),
                "dayOfWeek" to Schema.string(description = "Day short name like Mon, Tue, Wed, Thu, Fri, Sat, Sun."),
                "timeSlot" to Schema.string(description = "Time slot such as '09:00-10:00'."),
                "subject" to Schema.string(description = "Class, subject, or meeting name."),
                "location" to Schema.string(description = "Room or office location (optional).")
            ),
            optionalParameters = listOf("dayOfWeek", "timeSlot", "subject", "location")
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val lower = text.trim().lowercase()
        if (lower in listOf("my timetable", "today's timetable", "todays timetable", "today classes", "today's schedule")) {
            val today = SimpleDateFormat("EEE", Locale.US).format(Date())
            return viewDay(today)
        }
        return null
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val action = args["action"]?.jsonPrimitive?.content?.lowercase() ?: "view"
        val day = normalizeDay(args["dayOfWeek"]?.jsonPrimitive?.content?.trim().orEmpty())

        if (action == "view") {
            return viewDay(day)
        }
        val timeSlot = args["timeSlot"]?.jsonPrimitive?.content?.trim().orEmpty()
        val subject = args["subject"]?.jsonPrimitive?.content?.trim().orEmpty()
        val location = args["location"]?.jsonPrimitive?.content?.trim().orEmpty()
        if (subject.isBlank() || timeSlot.isBlank()) {
            return SkillResult("Please give the day, time slot, and subject/meeting name.")
        }
        timetableDao.insert(
            TimetableEntity(
                dayOfWeek = day,
                timeSlot = timeSlot,
                subject = subject,
                location = location
            )
        )
        val locText = if (location.isNotBlank()) " at $location" else ""
        return SkillResult("Added \"$subject\" on $day ($timeSlot)$locText to your timetable.")
    }

    private suspend fun viewDay(day: String): SkillResult {
        val entries = timetableDao.getForDay(day)
        if (entries.isEmpty()) {
            return SkillResult("Nothing scheduled on your timetable for $day.")
        }
        val lines = entries.joinToString("\n") { e ->
            val loc = if (e.location.isNotBlank()) " · ${e.location}" else ""
            "• ${e.timeSlot}: ${e.subject}$loc"
        }
        return SkillResult("Timetable for $day:\n$lines", dataForAi = mapOf("timetable" to lines))
    }

    private fun normalizeDay(raw: String): String {
        val lower = raw.lowercase()
        return when {
            lower.startsWith("mon") -> "Mon"
            lower.startsWith("tue") -> "Tue"
            lower.startsWith("wed") -> "Wed"
            lower.startsWith("thu") -> "Thu"
            lower.startsWith("fri") -> "Fri"
            lower.startsWith("sat") -> "Sat"
            lower.startsWith("sun") -> "Sun"
            else -> SimpleDateFormat("EEE", Locale.US).format(Date())
        }
    }
}
