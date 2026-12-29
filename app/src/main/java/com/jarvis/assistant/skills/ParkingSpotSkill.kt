package com.jarvis.assistant.skills

import android.content.Intent
import android.net.Uri
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.core.location.ParkingLocationHelper
import com.jarvis.assistant.data.local.dao.ParkingSpotDao
import com.jarvis.assistant.data.local.entity.ParkingSpotEntity
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Saves and retrieves where you parked your car/bike.
 * Text notes need zero permissions; optional GPS pin attaches coordinates only if location permission is granted.
 */
class ParkingSpotSkill(
    private val parkingSpotDao: ParkingSpotDao
) : JarvisSkill {

    override val id: String = "parking"
    override val toolName: String = "parking_spot"
    override val description: String =
        "Save the user's parking spot note (and optional GPS pin if permitted) or recall where they parked."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "action" to Schema.enumeration(
                    values = listOf("save", "find", "navigate"),
                    description = "Save current parking spot, recall it, or open Google Maps to it."
                ),
                "note" to Schema.string(description = "Description such as 'Basement B2 pillar 14'.")
            ),
            optionalParameters = listOf("note")
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val trimmed = text.trim()
        val saveMatch = Regex("""^(?:i parked (?:at|near|in)|save parking(?: spot)?[:\s]*)(.+)$""", RegexOption.IGNORE_CASE)
            .find(trimmed)
        if (saveMatch != null) {
            return saveSpot(context, saveMatch.groupValues[1].trim())
        }
        val lower = trimmed.lowercase()
        if (lower in listOf("where did i park", "my parking spot", "find my car", "where is my car", "where is my bike")) {
            return findSpot(context, navigate = false)
        }
        return null
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val action = args["action"]?.jsonPrimitive?.content?.lowercase() ?: "find"
        val note = args["note"]?.jsonPrimitive?.content?.trim().orEmpty()
        return when (action) {
            "save" -> saveSpot(context, note.ifBlank { "Saved parking spot" })
            "navigate" -> findSpot(context, navigate = true)
            else -> findSpot(context, navigate = false)
        }
    }

    private suspend fun saveSpot(context: SkillContext, note: String): SkillResult {
        val gps = ParkingLocationHelper.getBestLastKnownLocation(context.appContext)
        parkingSpotDao.insert(
            ParkingSpotEntity(
                note = note,
                latitude = gps?.first,
                longitude = gps?.second
            )
        )
        val gpsText = if (gps != null) {
            " GPS pin attached."
        } else {
            " (No GPS pin attached — grant Location in Life Hub if you want automatic GPS pins.)"
        }
        return SkillResult("Saved parking spot: \"$note\".$gpsText")
    }

    private suspend fun findSpot(context: SkillContext, navigate: Boolean): SkillResult {
        val spot = parkingSpotDao.getLatest()
            ?: return SkillResult("You haven't saved a parking spot yet.")
        val time = SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(spot.savedAt))
        val hasGps = spot.latitude != null && spot.longitude != null
        if (navigate && hasGps) {
            val uri = Uri.parse("google.navigation:q=${spot.latitude},${spot.longitude}&mode=w")
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.appContext.startActivity(intent) }
        }
        val coords = if (hasGps) "\nGPS: ${spot.latitude}, ${spot.longitude}" else ""
        return SkillResult(
            spokenReply = "Last parking spot ($time): ${spot.note}$coords",
            dataForAi = mapOf("note" to spot.note, "savedAt" to time)
        )
    }
}
