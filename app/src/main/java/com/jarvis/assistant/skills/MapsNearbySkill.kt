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
 * Opens Google Maps for places, turn-by-turn navigation, and nearby petrol pumps / ATMs / hospitals.
 * Zero paid Maps API key required and zero location permission required!
 */
class MapsNearbySkill : JarvisSkill {

    override val id: String = "maps_nearby"
    override val toolName: String = "open_maps_or_navigation"
    override val description: String =
        "Open Maps to navigate to a place or find nearby places such as petrol pumps, ATMs, hospitals, or pharmacies."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "mode" to Schema.enumeration(
                    values = listOf("nearby", "navigate", "search"),
                    description = "Use 'nearby' for petrol pumps/ATMs/hospitals near user, 'navigate' for turn-by-turn directions, or 'search' to view a place."
                ),
                "query" to Schema.string(
                    description = "Destination or place type (e.g. 'petrol pump', 'ATM', 'hospital', 'Pune station')."
                )
            )
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val lower = text.trim().lowercase()

        val navMatch = Regex("^(?:navigate to|directions to|take me to|route to)\\s+(.+)$", RegexOption.IGNORE_CASE)
            .find(text.trim())
        if (navMatch != null) {
            return openMaps("navigate", navMatch.groupValues[1].trim(), context)
        }

        val nearbyQuery = when {
            lower.contains("nearby") || lower.contains("near me") || lower.contains("nearest") ||
                lower.contains("पास में") || lower.contains("नज़दीकी") || lower.contains("जवळ") -> when {
                lower.contains("petrol") || lower.contains("gas station") || lower.contains("fuel") ||
                    lower.contains("पेट्रोल") -> "petrol pump"
                lower.contains("atm") || lower.contains("एटीएम") -> "ATM"
                lower.contains("hospital") || lower.contains("अस्पताल") || lower.contains("रुग्णालय") -> "hospital"
                lower.contains("pharmacy") || lower.contains("medical") || lower.contains("मेडिकल") -> "pharmacy"
                else -> Regex("(?:nearby|nearest)\\s+([a-zA-Z\\s]{2,25})").find(lower)?.groupValues?.getOrNull(1)?.trim()
            }
            else -> null
        }

        if (!nearbyQuery.isNullOrBlank()) {
            return openMaps("nearby", nearbyQuery, context)
        }
        return null
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val mode = args["mode"]?.jsonPrimitive?.content ?: "search"
        val query = args["query"]?.jsonPrimitive?.content.orEmpty().trim()
        if (query.isEmpty()) return SkillResult("Please tell me which place to search for.")
        return openMaps(mode, query, context)
    }

    private fun openMaps(mode: String, query: String, context: SkillContext): SkillResult {
        val encoded = URLEncoder.encode(if (mode == "nearby") "$query near me" else query, "UTF-8")
        val uri = when (mode) {
            "navigate" -> Uri.parse("google.navigation:q=$encoded")
            else -> Uri.parse("geo:0,0?q=$encoded")
        }

        val primaryIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fallbackIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.google.com/maps/search/?api=1&query=$encoded")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            context.appContext.startActivity(primaryIntent)
            replyFor(mode, query, context.currentLanguage)
        } catch (_: ActivityNotFoundException) {
            try {
                context.appContext.startActivity(fallbackIntent)
                replyFor(mode, query, context.currentLanguage)
            } catch (_: ActivityNotFoundException) {
                SkillResult("No Maps or browser app found on this phone.")
            }
        }
    }

    private fun replyFor(mode: String, query: String, language: AppLanguage): SkillResult {
        val reply = when (language) {
            AppLanguage.ENGLISH -> if (mode == "navigate") "Starting navigation to $query." else "Showing $query on Maps."
            AppLanguage.HINDI -> if (mode == "navigate") "$query के लिए नेविगेशन शुरू कर रहा हूँ।" else "मैप्स पर $query दिखा रहा हूँ।"
            AppLanguage.MARATHI -> if (mode == "navigate") "$query साठी नेव्हिगेशन सुरू करत आहे." else "मॅप्सवर $query दाखवत आहे."
        }
        return SkillResult(reply, mapOf("status" to "success", "query" to query, "message" to reply))
    }
}
