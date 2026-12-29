package com.jarvis.assistant.skills

import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.AlarmClock
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.core.language.AppLanguage
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive

/**
 * Sets a countdown timer using Android's built-in Clock app (AlarmClock.ACTION_SET_TIMER).
 */
class TimerSkill : JarvisSkill {

    override val id: String = "timer"
    override val toolName: String = "set_timer"
    override val description: String =
        "Start a countdown timer for a given number of seconds, with an optional label."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "seconds" to Schema.integer(description = "Total duration of the timer in seconds."),
                "label" to Schema.string(description = "Optional timer label.")
            ),
            optionalParameters = listOf("label")
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val lower = text.trim().lowercase()
        val mentionsTimer = listOf("timer", "countdown", "टाइमर", "टायमर").any { lower.contains(it) }
        if (!mentionsTimer) return null

        val match = Regex("(\\d+)\\s*(hour|hours|hr|hrs|minute|minutes|min|mins|second|seconds|sec|secs|घंट|तास|मिनट|मिनिट|सेकंड|सेकंद)?")
            .find(lower) ?: return null

        val amount = match.groupValues[1].toIntOrNull()?.takeIf { it > 0 } ?: return null
        val unit = match.groupValues[2]
        val seconds = when {
            unit.startsWith("h") || unit.contains("घंट") || unit.contains("तास") -> amount * 3600
            unit.startsWith("s") || unit.contains("सेक") -> amount
            else -> amount * 60
        }

        return launchTimer(seconds, "Jarvis Timer", context)
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val seconds = (args["seconds"]?.jsonPrimitive?.content?.toIntOrNull() ?: 60).coerceAtLeast(1)
        val label = args["label"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: "Jarvis Timer"
        return launchTimer(seconds, label, context)
    }

    fun launchTimer(seconds: Int, label: String, context: SkillContext): SkillResult {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val prettyDuration = when {
            seconds >= 3600 -> "${seconds / 3600} hour(s)"
            seconds >= 60 -> "${seconds / 60} minute(s)"
            else -> "$seconds second(s)"
        }

        return try {
            context.appContext.startActivity(intent)
            val reply = when (context.currentLanguage) {
                AppLanguage.ENGLISH -> "Timer started for $prettyDuration."
                AppLanguage.HINDI -> "$prettyDuration का टाइमर शुरू कर दिया है।"
                AppLanguage.MARATHI -> "$prettyDuration चा टायमर सुरू केला आहे."
            }
            SkillResult(
                spokenReply = reply,
                dataForAi = mapOf("status" to "success", "seconds" to seconds.toString(), "message" to reply)
            )
        } catch (_: ActivityNotFoundException) {
            SkillResult("No Clock app found to start a timer.")
        }
    }
}
