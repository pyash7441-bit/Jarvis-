package com.jarvis.assistant.skills

import android.content.Context
import android.media.AudioManager
import android.view.KeyEvent
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.core.language.AppLanguage
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive

/**
 * Controls currently playing music/video apps using Android media key events.
 * Works offline with zero permissions.
 */
class MediaControlSkill : JarvisSkill {

    override val id: String = "media_control"
    override val toolName: String = "control_media"
    override val description: String =
        "Control music or media playback: play, pause, next track, or previous track."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "action" to Schema.enumeration(
                    values = listOf("play", "pause", "next", "previous"),
                    description = "Media command to send."
                )
            )
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val lower = text.trim().lowercase()

        val action = when {
            listOf("next song", "skip song", "next track", "skip track", "अगला गाना", "पुढचं गाणं", "पुढचे गाणे")
                .any { lower.contains(it) } || lower in setOf("skip", "next") -> "next"
            listOf("previous song", "last song", "previous track", "पिछला गाना", "मागचं गाणं", "मागचे गाणे")
                .any { lower.contains(it) } -> "previous"
            listOf("pause music", "pause song", "stop music", "stop song", "गाना रोको", "म्यूजिक बंद", "गाणं थांबव")
                .any { lower.contains(it) } || lower == "pause" -> "pause"
            listOf("play music", "resume music", "resume song", "play song", "गाना चलाओ", "म्यूजिक चलाओ", "गाणं लाव")
                .any { lower.contains(it) } -> "play"
            else -> return null
        }

        return sendMediaKey(action, context)
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val action = args["action"]?.jsonPrimitive?.content ?: "play"
        return sendMediaKey(action, context)
    }

    private fun sendMediaKey(action: String, context: SkillContext): SkillResult {
        val audioManager = context.appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return SkillResult("Audio service is not available.")

        val keyCode = when (action) {
            "play" -> KeyEvent.KEYCODE_MEDIA_PLAY
            "pause" -> KeyEvent.KEYCODE_MEDIA_PAUSE
            "next" -> KeyEvent.KEYCODE_MEDIA_NEXT
            "previous" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        }

        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))

        val reply = when (context.currentLanguage) {
            AppLanguage.ENGLISH -> when (action) {
                "play" -> "Resuming media."
                "pause" -> "Paused media."
                "next" -> "Skipped to next track."
                "previous" -> "Going back to previous track."
                else -> "Done."
            }
            AppLanguage.HINDI -> when (action) {
                "play" -> "गाना चालू कर रहा हूँ।"
                "pause" -> "गाना रोक दिया है।"
                "next" -> "अगला गाना चला रहा हूँ।"
                "previous" -> "पिछला गाना चला रहा हूँ।"
                else -> "हो गया।"
            }
            AppLanguage.MARATHI -> when (action) {
                "play" -> "गाणे सुरू करत आहे."
                "pause" -> "गाणे थांबवले आहे."
                "next" -> "पुढचे गाणे लावत आहे."
                "previous" -> "मागचे गाणे लावत आहे."
                else -> "झाले."
            }
        }
        return SkillResult(
            spokenReply = reply,
            dataForAi = mapOf("status" to "success", "action" to action, "message" to reply)
        )
    }
}
