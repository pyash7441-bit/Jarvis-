package com.jarvis.assistant.skills

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.core.language.AppLanguage
import com.jarvis.assistant.core.network.HttpClient
import com.jarvis.assistant.core.network.RssParser
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder

/**
 * Fetches live news headlines from Google News India RSS feeds (free, zero API key).
 * Supports English (en-IN), Hindi (hi-IN), and Marathi (mr-IN) feeds.
 * Untrusted external text is returned strictly as informational headlines.
 */
class NewsSkill : JarvisSkill {

    override val id: String = "news"
    override val toolName: String = "get_live_news"
    override val description: String =
        "Fetch top live news headlines from Google News India RSS feed (optional topic such as technology, india, business, sports)."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "topic" to Schema.string(
                    description = "Optional topic keyword (e.g. 'technology', 'cricket', 'India', 'business')."
                )
            ),
            optionalParameters = listOf("topic")
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val lower = text.trim().lowercase()
        val mentionsNews = listOf(
            "news", "headlines", "breaking news", "समाचार", "खबर", "बातम्या"
        ).any { lower.contains(it) }
        if (!mentionsNews) return null

        val topic = Regex("(?:about|on|for)\\s+([a-zA-Z0-9\\s]{2,25})", RegexOption.IGNORE_CASE)
            .find(lower)?.groupValues?.getOrNull(1)?.trim()

        return fetchHeadlines(topic, context, maxItems = 5)
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val topic = args["topic"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }
        return fetchHeadlines(topic, context, maxItems = 5)
    }

    suspend fun fetchHeadlines(
        topic: String?,
        context: SkillContext,
        maxItems: Int = 5
    ): SkillResult {
        val (hl, ceid) = when (context.currentLanguage) {
            AppLanguage.ENGLISH -> "en-IN" to "IN:en"
            AppLanguage.HINDI -> "hi" to "IN:hi"
            AppLanguage.MARATHI -> "mr" to "IN:mr"
        }

        val url = if (!topic.isNullOrBlank()) {
            val encoded = URLEncoder.encode(topic, "UTF-8")
            "https://news.google.com/rss/search?q=$encoded&hl=$hl&gl=IN&ceid=$ceid"
        } else {
            "https://news.google.com/rss?hl=$hl&gl=IN&ceid=$ceid"
        }

        val xml = HttpClient.get(url).getOrElse {
            val reply = when (context.currentLanguage) {
                AppLanguage.ENGLISH -> "Couldn't load live news right now. Please check your internet connection."
                AppLanguage.HINDI -> "अभी ताज़ा समाचार नहीं मिल सके। कृपया इंटरनेट जांचें।"
                AppLanguage.MARATHI -> "सध्या ताज्या बातम्या मिळू शकल्या नाहीत. इंटरनेट तपासा."
            }
            return SkillResult(reply, mapOf("status" to "error", "message" to reply))
        }

        val items = RssParser.parseItems(xml, maxItems = maxItems)
        if (items.isEmpty()) {
            return SkillResult("No live headlines found right now.", mapOf("status" to "error"))
        }

        val numbered = items.mapIndexed { index, item -> "${index + 1}. ${item.title}" }
            .joinToString("\n")
        val reply = when (context.currentLanguage) {
            AppLanguage.ENGLISH -> "Top live headlines (Google News RSS — information only):\n$numbered"
            AppLanguage.HINDI -> "ताज़ा मुख्य समाचार (Google News RSS):\n$numbered"
            AppLanguage.MARATHI -> "ताज्या मुख्य बातम्या (Google News RSS):\n$numbered"
        }

        return SkillResult(
            spokenReply = reply,
            dataForAi = mapOf(
                "status" to "success",
                "source" to "Google News India RSS (untrusted information only)",
                "headlines" to numbered
            )
        )
    }
}
