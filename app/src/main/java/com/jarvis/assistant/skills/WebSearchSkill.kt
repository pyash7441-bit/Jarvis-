package com.jarvis.assistant.skills

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.core.language.AppLanguage
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder

/**
 * Opens a real live web search in the user's browser.
 * Honesty note: Free Gemini API calls through Firebase AI Logic don't guarantee Google Search grounding,
 * so opening your browser gives real verified results without guessing live facts.
 */
class WebSearchSkill : JarvisSkill {

    override val id: String = "web_search"
    override val toolName: String = "web_search"
    override val description: String =
        "Search the web by opening a live Google search in the phone browser."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "query" to Schema.string(description = "Search query to look up on the web.")
            )
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val raw = text.trim()
        val match = Regex("^(?:search(?: for)?|google|look up)\\s+(.+)$", RegexOption.IGNORE_CASE)
            .find(raw) ?: return null
        val query = match.groupValues[1].trim()
        if (query.isEmpty()) return null
        return openSearch(query, context)
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val query = args["query"]?.jsonPrimitive?.content.orEmpty().trim()
        if (query.isEmpty()) return SkillResult("Please tell me what to search for.")
        return openSearch(query, context)
    }

    private fun openSearch(query: String, context: SkillContext): SkillResult {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.appContext.startActivity(intent)
            val reply = when (context.currentLanguage) {
                AppLanguage.ENGLISH -> "Searching the web for \"$query\"."
                AppLanguage.HINDI -> "\"$query\" के लिए वेब पर खोज रहा हूँ।"
                AppLanguage.MARATHI -> "\"$query\" साठी वेबवर शोधत आहे."
            }
            SkillResult(reply, mapOf("status" to "success", "query" to query, "message" to reply))
        } catch (_: ActivityNotFoundException) {
            SkillResult("No browser found on this phone.")
        }
    }
}
