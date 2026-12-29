package com.jarvis.assistant.skills

import android.content.Intent
import android.provider.AlarmClock
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Starts a Pomodoro or custom focus study timer using Android Clock (zero extra permissions).
 */
class StudyTimerSkill : JarvisSkill {

    override val id: String = "study_timer"
    override val toolName: String = "start_study_timer"
    override val description: String =
        "Start a focused study timer / Pomodoro timer (default 25 minutes) using the Clock app."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "minutes" to Schema.integer(description = "Duration in minutes (default 25)."),
                "subject" to Schema.string(description = "What you are studying (optional).")
            ),
            optionalParameters = listOf("minutes", "subject")
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val lower = text.trim().lowercase()
        if (lower.contains("study timer") || lower.contains("pomodoro") || lower.contains("focus timer")) {
            val mins = Regex("""(\d{1,3})\s*(?:min|minute|minutes|m)\b""").find(lower)
                ?.groupValues?.get(1)?.toIntOrNull() ?: 25
            return startTimer(context, mins, "Study session")
        }
        return null
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val mins = args["minutes"]?.jsonPrimitive?.intOrNull?.coerceIn(1, 240) ?: 25
        val subject = args["subject"]?.jsonPrimitive?.content?.trim().orEmpty().ifBlank { "Study session" }
        return startTimer(context, mins, subject)
    }

    private fun startTimer(context: SkillContext, minutes: Int, label: String): SkillResult {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, minutes * 60)
            putExtra(AlarmClock.EXTRA_MESSAGE, "Jarvis · $label")
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.appContext.startActivity(intent)
            SkillResult("Started a $minutes-minute study timer for $label. Stay focused!")
        }.getOrElse {
            SkillResult("I couldn't open the Clock app to start the timer.")
        }
    }
}
