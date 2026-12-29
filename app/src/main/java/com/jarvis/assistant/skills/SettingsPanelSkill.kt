package com.jarvis.assistant.skills

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.provider.Settings
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.core.language.AppLanguage
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive

/**
 * Opens Android Wi-Fi / Internet panel, Bluetooth, Sound, Display, or App settings.
 * Honesty note: Android 10+ does NOT let normal apps toggle Wi-Fi silently in the background,
 * so we open Android's quick Settings Panel instead.
 */
class SettingsPanelSkill : JarvisSkill {

    override val id: String = "settings_panel"
    override val toolName: String = "open_device_settings"
    override val description: String =
        "Open Android Wi-Fi/Internet panel, Bluetooth settings, Sound settings, Display settings, or Battery settings."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "screen" to Schema.enumeration(
                    values = listOf("wifi", "bluetooth", "sound", "display", "battery"),
                    description = "Which Android settings page to open."
                )
            )
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val lower = text.trim().lowercase()
        val hasActionCue = listOf(
            "open", "turn on", "turn off", "toggle", "settings", "show", "go to",
            "खोल", "चालू", "बंद", "सेटिंग", "ऑन", "ऑफ", "उघड"
        ).any { lower.contains(it) }

        if (!hasActionCue) return null

        val screen = when {
            lower.contains("wi-fi") || lower.contains("wifi") || lower.contains("वायफाय") || lower.contains("वाईफाई") -> "wifi"
            lower.contains("bluetooth") || lower.contains("ब्लूटूथ") -> "bluetooth"
            lower.contains("sound settings") || lower.contains("sound setting") -> "sound"
            lower.contains("display settings") || lower.contains("brightness") -> "display"
            lower.contains("battery settings") -> "battery"
            else -> return null
        }

        return openSettings(screen, context)
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val screen = args["screen"]?.jsonPrimitive?.content ?: "wifi"
        return openSettings(screen, context)
    }

    private fun openSettings(screen: String, context: SkillContext): SkillResult {
        val intent = when (screen) {
            "wifi" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Intent(Settings.Panel.ACTION_WIFI)
            } else {
                Intent(Settings.ACTION_WIFI_SETTINGS)
            }
            "bluetooth" -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            "sound" -> Intent(Settings.ACTION_SOUND_SETTINGS)
            "display" -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
            "battery" -> Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
            else -> Intent(Settings.ACTION_SETTINGS)
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            context.appContext.startActivity(intent)
            val reply = when (context.currentLanguage) {
                AppLanguage.ENGLISH -> "Opening $screen settings."
                AppLanguage.HINDI -> "$screen सेटिंग खोल रहा हूँ।"
                AppLanguage.MARATHI -> "$screen सेटिंग उघडत आहे."
            }
            SkillResult(
                spokenReply = reply,
                dataForAi = mapOf("status" to "success", "screen" to screen, "message" to reply)
            )
        } catch (_: ActivityNotFoundException) {
            val fallback = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.appContext.startActivity(fallback)
            SkillResult(
                spokenReply = "Opened Android Settings.",
                dataForAi = mapOf("status" to "success", "message" to "Opened Android Settings.")
            )
        }
    }
}
