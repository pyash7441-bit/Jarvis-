package com.jarvis.assistant.skills

import com.google.firebase.ai.type.FunctionDeclaration
import com.jarvis.assistant.core.language.AppLanguage
import com.jarvis.assistant.core.network.HttpClient
import com.jarvis.assistant.core.network.RssParser
import kotlinx.serialization.json.JsonElement

/**
 * Fetches live cricket scores from ESPNcricinfo's public RSS feed (free, zero API key).
 * Honesty note: Public RSS provides match scores/summaries; ball-by-ball commentary requires a paid cricket API.
 */
class CricketScoreSkill : JarvisSkill {

    override val id: String = "cricket_scores"
    override val toolName: String = "get_cricket_scores"
    override val description: String =
        "Fetch live cricket match scores from ESPNcricinfo RSS feed. Never guess scores from memory."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = emptyMap()
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val lower = text.trim().lowercase()
        val mentionsCricket = listOf(
            "cricket score", "live score", "match score", "cricket",
            "क्रिकेट", "स्कोर"
        ).any { lower.contains(it) }
        if (!mentionsCricket) return null
        return fetchScores(context)
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        return fetchScores(context)
    }

    private suspend fun fetchScores(context: SkillContext): SkillResult {
        val xml = HttpClient.get("https://static.cricinfo.com/rss/livescores.xml").getOrElse {
            val reply = when (context.currentLanguage) {
                AppLanguage.ENGLISH -> "Couldn't load live cricket scores right now. Check your internet connection."
                AppLanguage.HINDI -> "अभी लाइव क्रिकेट स्कोर नहीं मिल सके। इंटरनेट जांचें।"
                AppLanguage.MARATHI -> "सध्या लाईव्ह क्रिकेट स्कोअर मिळू शकले नाहीत. इंटरनेट तपासा."
            }
            return SkillResult(reply, mapOf("status" to "error", "message" to reply))
        }

        val items = RssParser.parseItems(xml, maxItems = 5)
        if (items.isEmpty()) {
            return SkillResult("No live cricket matches found in the feed right now.")
        }

        val listText = items.mapIndexed { idx, item -> "${idx + 1}. ${item.title}" }.joinToString("\n")
        val reply = when (context.currentLanguage) {
            AppLanguage.ENGLISH -> "Live cricket scores (ESPNcricinfo RSS):\n$listText"
            AppLanguage.HINDI -> "लाइव क्रिकेट स्कोर (ESPNcricinfo RSS):\n$listText"
            AppLanguage.MARATHI -> "लाईव्ह क्रिकेट स्कोअर (ESPNcricinfo RSS):\n$listText"
        }

        return SkillResult(
            spokenReply = reply,
            dataForAi = mapOf("status" to "success", "source" to "ESPNcricinfo RSS", "scores" to listText)
        )
    }
}
