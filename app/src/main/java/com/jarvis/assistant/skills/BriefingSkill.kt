package com.jarvis.assistant.skills

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.core.language.AppLanguage
import com.jarvis.assistant.data.local.dao.MemoryDao
import com.jarvis.assistant.data.local.dao.ReminderDao
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive

/**
 * Generates a real Morning Briefing or Night Summary from LIVE sources:
 * - Open-Meteo real weather
 * - Google News India RSS headlines
 * - Local Room reminders
 * - Daily quote (ZenQuotes or labeled offline fallback)
 */
class BriefingSkill(
    private val weatherSkill: WeatherSkill,
    private val newsSkill: NewsSkill,
    private val quoteSkill: QuoteSkill,
    private val reminderDao: ReminderDao,
    private val memoryDao: MemoryDao
) : JarvisSkill {

    override val id: String = "briefing"
    override val toolName: String = "get_daily_briefing"
    override val description: String =
        "Give a real Morning Briefing (weather, top news, pending reminders, daily quote) or Night Summary (completed/pending reminders and tomorrow's weather)."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "kind" to Schema.enumeration(
                    values = listOf("morning", "night"),
                    description = "Choose 'morning' for Morning Briefing or 'night' for Night Summary."
                )
            )
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val lower = text.trim().lowercase()
        val kind = when {
            listOf("morning briefing", "good morning briefing", "morning summary", "सुबह की जानकारी", "सकाळचा आढावा")
                .any { lower.contains(it) } -> "morning"
            listOf("night summary", "evening summary", "day summary", "रात का सारांश", "रात्रीचा आढावा")
                .any { lower.contains(it) } -> "night"
            else -> return null
        }
        return buildBriefing(kind, context)
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val kind = args["kind"]?.jsonPrimitive?.content ?: "morning"
        return buildBriefing(kind, context)
    }

    private suspend fun buildBriefing(kind: String, context: SkillContext): SkillResult {
        val name = memoryDao.getAllMemories()
            .firstOrNull { it.label.equals("Name", ignoreCase = true) }
            ?.value

        val reminders = reminderDao.observeReminders().first()
        val pending = reminders.filter { !it.isDone }
        val done = reminders.filter { it.isDone }
        val weather = weatherSkill.fetchWeather(null, context)

        val reply = if (kind == "night") {
            buildString {
                appendLine(
                    if (name != null) "Night Summary for $name:" else "Night Summary:"
                )
                appendLine("• Reminders done: ${done.size} | Pending: ${pending.size}")
                if (pending.isNotEmpty()) {
                    appendLine("• Still pending: ${pending.take(3).joinToString(", ") { it.title }}")
                }
                appendLine("• ${weather.spokenReply}")
                append("Tip: Say \"good night\" to lower volume, turn off the torch, and set your 7 AM alarm.")
            }
        } else {
            val news = newsSkill.fetchHeadlines(null, context, maxItems = 3)
            val quote = quoteSkill.fetchQuote()
            buildString {
                appendLine(
                    when (context.currentLanguage) {
                        AppLanguage.ENGLISH -> if (name != null) "Good morning, $name!" else "Good morning!"
                        AppLanguage.HINDI -> if (name != null) "सुप्रभात, $name!" else "सुप्रभात!"
                        AppLanguage.MARATHI -> if (name != null) "सुप्रभात, $name!" else "सुप्रभात!"
                    }
                )
                appendLine("• ${weather.spokenReply}")
                appendLine("• Pending reminders: ${pending.size}")
                if (pending.isNotEmpty()) {
                    appendLine("  (${pending.take(3).joinToString(", ") { it.title }})")
                }
                appendLine("• ${news.spokenReply}")
                append("• Quote: ${quote.spokenReply}")
            }
        }

        return SkillResult(
            spokenReply = reply,
            dataForAi = mapOf("status" to "success", "kind" to kind, "briefing" to reply)
        )
    }
}
