package com.jarvis.assistant.skills

import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.CalendarContract
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.core.language.AppLanguage
import com.jarvis.assistant.data.local.dao.ReminderDao
import com.jarvis.assistant.data.local.entity.ReminderEntity
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive
import java.util.Calendar

/**
 * Handles local Reminders (saved in Room with zero permissions) AND
 * Calendar Events (opens Android Calendar's insert screen — no calendar permission required!).
 */
class CalendarReminderSkill(
    private val reminderDao: ReminderDao
) : JarvisSkill {

    override val id: String = "calendar_reminder"
    override val toolName: String = "create_reminder_or_event"
    override val description: String =
        "Save a reminder locally inside Jarvis or open the Calendar app to add an event."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "type" to Schema.enumeration(
                    values = listOf("reminder", "calendar_event"),
                    description = "Choose 'reminder' to save inside Jarvis, or 'calendar_event' to open the Calendar app."
                ),
                "title" to Schema.string(description = "Short title of the reminder or event."),
                "when_text" to Schema.string(description = "Optional date/time description (e.g. 'tomorrow 5 PM').")
            ),
            optionalParameters = listOf("when_text")
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val raw = text.trim()
        val remindRegex = Regex("^(?:remind me to|reminder[:]?|add reminder[:]?)\\s+(.+)$", RegexOption.IGNORE_CASE)
        val match = remindRegex.find(raw)
        if (match != null) {
            val title = match.groupValues[1].trim()
            if (title.isNotEmpty()) {
                return saveReminder(title, "", context)
            }
        }
        return null
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val type = args["type"]?.jsonPrimitive?.content ?: "reminder"
        val title = args["title"]?.jsonPrimitive?.content.orEmpty().trim().ifEmpty { "Reminder" }
        val whenText = args["when_text"]?.jsonPrimitive?.content.orEmpty().trim()

        return if (type == "calendar_event") {
            openCalendarInsert(title, whenText, context)
        } else {
            saveReminder(title, whenText, context)
        }
    }

    private suspend fun saveReminder(title: String, dueText: String, context: SkillContext): SkillResult {
        reminderDao.insert(ReminderEntity(title = title, dueText = dueText))
        val reply = when (context.currentLanguage) {
            AppLanguage.ENGLISH -> "Reminder saved: $title"
            AppLanguage.HINDI -> "रिमाइंडर सेव हो गया: $title"
            AppLanguage.MARATHI -> "रिमाइंडर सेव्ह झाले: $title"
        }
        return SkillResult(
            spokenReply = reply,
            dataForAi = mapOf("status" to "success", "title" to title, "message" to reply)
        )
    }

    private fun openCalendarInsert(title: String, whenText: String, context: SkillContext): SkillResult {
        val startMillis = Calendar.getInstance().apply {
            add(Calendar.HOUR_OF_DAY, 1)
            set(Calendar.MINUTE, 0)
        }.timeInMillis

        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, title)
            if (whenText.isNotBlank()) {
                putExtra(CalendarContract.Events.DESCRIPTION, "Scheduled note: $whenText")
            }
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, startMillis + 3600_000L)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            context.appContext.startActivity(intent)
            val reply = when (context.currentLanguage) {
                AppLanguage.ENGLISH -> "Opening Calendar to add: $title"
                AppLanguage.HINDI -> "कैलेंडर में जोड़ने के लिए खोल रहा हूँ: $title"
                AppLanguage.MARATHI -> "कॅलेंडरमध्ये जोडण्यासाठी उघडत आहे: $title"
            }
            SkillResult(
                spokenReply = reply,
                dataForAi = mapOf("status" to "success", "title" to title, "message" to reply)
            )
        } catch (_: ActivityNotFoundException) {
            SkillResult("No Calendar app found on this phone.")
        }
    }
}
