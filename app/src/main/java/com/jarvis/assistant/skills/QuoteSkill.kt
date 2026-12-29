package com.jarvis.assistant.skills

import com.google.firebase.ai.type.FunctionDeclaration
import com.jarvis.assistant.core.network.HttpClient
import kotlinx.serialization.json.JsonElement
import org.json.JSONArray
import java.util.Calendar

/**
 * Fetches today's quote from ZenQuotes free API.
 * Falls back clearly to a built-in offline quote if there is no internet.
 */
class QuoteSkill : JarvisSkill {

    override val id: String = "daily_quote"
    override val toolName: String = "get_daily_quote"
    override val description: String = "Get an inspirational daily quote."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = emptyMap()
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val lower = text.trim().lowercase()
        val wantsQuote = listOf(
            "daily quote", "quote of the day", "inspire me", "motivational quote",
            "सुविचार", "आज का विचार", "आजचा सुविचार"
        ).any { lower.contains(it) }
        if (!wantsQuote) return null
        return fetchQuote()
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        return fetchQuote()
    }

    suspend fun fetchQuote(): SkillResult {
        val body = HttpClient.get("https://zenquotes.io/api/today").getOrNull()
        if (body != null) {
            try {
                val arr = JSONArray(body)
                if (arr.length() > 0) {
                    val obj = arr.getJSONObject(0)
                    val q = obj.optString("q").trim()
                    val a = obj.optString("a").trim()
                    if (q.isNotEmpty()) {
                        val reply = "\"$q\" — $a"
                        return SkillResult(reply, mapOf("status" to "success", "source" to "ZenQuotes", "quote" to reply))
                    }
                }
            } catch (_: Exception) {
                // Fall back to offline quote below
            }
        }

        val dayIndex = Calendar.getInstance().get(Calendar.DAY_OF_YEAR) % offlineQuotes.size
        val fallback = "${offlineQuotes[dayIndex]} (offline quote)"
        return SkillResult(fallback, mapOf("status" to "success", "source" to "offline", "quote" to fallback))
    }

    companion object {
        private val offlineQuotes = listOf(
            "\"Small daily improvements lead to big results.\"",
            "\"Discipline turns goals into habits.\"",
            "\"Focus on progress, not perfection.\"",
            "\"Consistency beats intensity every single time.\"",
            "\"Start where you are. Use what you have. Do what you can.\""
        )
    }
}
