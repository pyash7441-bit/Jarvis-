package com.jarvis.assistant.skills

import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.AlarmClock
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.core.language.AppLanguage
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive
import java.util.Locale

/**
 * Sets an alarm using Android's built-in Clock app (AlarmClock.ACTION_SET_ALARM).
 * Uses normal install-time SET_ALARM permission (no popup dialog).
 */
class AlarmSkill : JarvisSkill {

    override val id: String = "alarm"
    override val toolName: String = "set_alarm"
    override val description: String =
        "Set an alarm on the phone using 24-hour hour (0-23) and minute (0-59), with an optional label."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "hour" to Schema.integer(description = "Hour in 24-hour format (0 to 23)."),
                "minute" to Schema.integer(description = "Minute (0 to 59)."),
                "label" to Schema.string(description = "Optional alarm label.")
            ),
            optionalParameters = listOf("label")
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val lower = text.trim().lowercase()
        val mentionsAlarm = listOf("alarm", "अलार्म", "गजर").any { lower.contains(it) }
        if (!mentionsAlarm) return null

        val timeRegex = Regex("(\\d{1,2})(?:[:.](\\d{2}))?\\s*(am|pm|a\\.m\\.|p\\.m\\.)?")
        val match = timeRegex.find(lower) ?: return null

        var hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: 0
        val meridiem = match.groupValues[3]

        if (meridiem.startsWith("p") && hour in 1..11) hour += 12
        if (meridiem.startsWith("a") && hour == 12) hour = 0
        if (hour !in 0..23 || minute !in 0..59) return null

        return launchAlarm(hour, minute, "Jarvis Alarm", context)
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val hour = (args["hour"]?.jsonPrimitive?.content?.toIntOrNull() ?: 7).coerceIn(0, 23)
        val minute = (args["minute"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0).coerceIn(0, 59)
        val label = args["label"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: "Jarvis Alarm"
        return launchAlarm(hour, minute, label, context)
    }

    fun launchAlarm(hour: Int, minute: Int, label: String, context: SkillContext): SkillResult {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val timeLabel = String.format(Locale.US, "%02d:%02d", hour, minute)
        return try {
            context.appContext.startActivity(intent)
            val reply = when (context.currentLanguage) {
                AppLanguage.ENGLISH -> "Alarm set for $timeLabel."
                AppLanguage.HINDI -> "$timeLabel बजे का अलार्म लगा दिया है।"
                AppLanguage.MARATHI -> "$timeLabel चा अलार्म लावला आहे."
            }
            SkillResult(
                spokenReply = reply,
                dataForAi = mapOf("status" to "success", "time" to timeLabel, "message" to reply)
            )
        } catch (_: ActivityNotFoundException) {
            SkillResult("No Clock app found to set an alarm.")
        }
    }
}
