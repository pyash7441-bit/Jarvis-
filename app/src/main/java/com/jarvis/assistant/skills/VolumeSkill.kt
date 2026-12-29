package com.jarvis.assistant.skills

import android.content.Context
import android.media.AudioManager
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.core.language.AppLanguage
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.roundToInt

/**
 * Controls Media, Ring, or Alarm volume locally using AudioManager.
 * No extra permissions required (note: muting Ring may require Do Not Disturb access on some phones).
 */
class VolumeSkill : JarvisSkill {

    override val id: String = "volume"
    override val toolName: String = "adjust_volume"
    override val description: String =
        "Adjust phone volume (up, down, mute, or set percentage 0-100) for media, ring, or alarm."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "action" to Schema.enumeration(
                    values = listOf("up", "down", "mute", "max", "set"),
                    description = "What to do with the volume."
                ),
                "stream" to Schema.enumeration(
                    values = listOf("media", "ring", "alarm"),
                    description = "Which volume channel to adjust."
                ),
                "percent" to Schema.integer(
                    description = "Optional target percentage (0 to 100) when action is 'set'."
                )
            ),
            optionalParameters = listOf("stream", "percent")
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val lower = text.trim().lowercase()
        val mentionsVolume = listOf(
            "volume", "sound", "loud", "quiet", "mute", "unmute",
            "आवाज़", "आवाज", "वॉल्यूम", "व्हॉल्यूम", "म्यूट", "साउंड"
        ).any { lower.contains(it) }

        if (!mentionsVolume) return null

        val streamKey = when {
            lower.contains("alarm") || lower.contains("अलार्म") -> "alarm"
            lower.contains("ring") || lower.contains("रिंग") -> "ring"
            else -> "media"
        }

        val percentMatch = Regex("(\\d{1,3})\\s*%?").find(lower)
            ?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?.takeIf { it in 0..100 && (lower.contains("to ") || lower.contains("%") || lower.contains("set") || lower.contains("कर")) }

        val action = when {
            percentMatch != null -> "set"
            lower.contains("mute") || lower.contains("silent") || lower.contains("म्यूट") -> "mute"
            lower.contains("max") || lower.contains("full") || lower.contains("फुल") || lower.contains("पूरा") -> "max"
            lower.contains("up") || lower.contains("increase") || lower.contains("raise") ||
                lower.contains("louder") || lower.contains("बढ़ा") || lower.contains("वाढव") -> "up"
            lower.contains("down") || lower.contains("decrease") || lower.contains("lower") ||
                lower.contains("quieter") || lower.contains("कम") || lower.contains("कमी") -> "down"
            else -> return null
        }

        return applyVolume(action, streamKey, percentMatch, context)
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val action = args["action"]?.jsonPrimitive?.content ?: "up"
        val streamKey = args["stream"]?.jsonPrimitive?.content ?: "media"
        val percent = args["percent"]?.jsonPrimitive?.content?.toIntOrNull()
        return applyVolume(action, streamKey, percent, context)
    }

    private fun applyVolume(
        action: String,
        streamKey: String,
        percent: Int?,
        context: SkillContext
    ): SkillResult {
        val audioManager = context.appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return SkillResult("Audio service is not available.")

        val stream = when (streamKey) {
            "ring" -> AudioManager.STREAM_RING
            "alarm" -> AudioManager.STREAM_ALARM
            else -> AudioManager.STREAM_MUSIC
        }

        return try {
            val maxVol = audioManager.getStreamMaxVolume(stream).coerceAtLeast(1)
            val currentVol = audioManager.getStreamVolume(stream)
            val step = (maxVol / 5).coerceAtLeast(1)

            val newVol = when (action) {
                "up" -> (currentVol + step).coerceAtMost(maxVol)
                "down" -> (currentVol - step).coerceAtLeast(0)
                "mute" -> 0
                "max" -> maxVol
                "set" -> {
                    val targetPct = (percent ?: 50).coerceIn(0, 100)
                    ((targetPct / 100f) * maxVol).roundToInt().coerceIn(0, maxVol)
                }
                else -> currentVol
            }

            audioManager.setStreamVolume(stream, newVol, AudioManager.FLAG_SHOW_UI)
            val actualPct = ((newVol.toFloat() / maxVol.toFloat()) * 100f).roundToInt()

            val reply = when (context.currentLanguage) {
                AppLanguage.ENGLISH -> "$streamKey volume is now $actualPct%."
                AppLanguage.HINDI -> "आवाज़ अब $actualPct प्रतिशत है।"
                AppLanguage.MARATHI -> "आवाज आता $actualPct टक्के आहे."
            }
            SkillResult(
                spokenReply = reply,
                dataForAi = mapOf(
                    "status" to "success",
                    "stream" to streamKey,
                    "percent" to actualPct.toString(),
                    "message" to reply
                )
            )
        } catch (_: SecurityException) {
            val reply = when (context.currentLanguage) {
                AppLanguage.ENGLISH -> "Android blocked changing ring volume while Do Not Disturb is active."
                AppLanguage.HINDI -> "डू नॉट डिस्टर्ब चालू होने के कारण रिंग वॉल्यूम बदला नहीं जा सका।"
                AppLanguage.MARATHI -> "डू नॉट डिस्टर्ब सुरू असल्याने रिंग आवाज बदलता आला नाही."
            }
            SkillResult(
                spokenReply = reply,
                dataForAi = mapOf("status" to "error", "message" to reply)
            )
        }
    }
}
