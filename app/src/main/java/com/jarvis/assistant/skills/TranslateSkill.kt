package com.jarvis.assistant.skills

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive

/**
 * Translation is handled natively by Gemini (language task, not a live fact).
 * Exposing this skill ensures natural commands like "translate good morning to Marathi"
 * produce a clean structured response without adding extra clutter.
 */
class TranslateSkill : JarvisSkill {

    override val id: String = "translate"
    override val toolName: String = "translate_text"
    override val description: String =
        "Translate text between languages (especially English, Hindi, and Marathi)."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "text" to Schema.string(description = "Original text to translate."),
                "target_language" to Schema.string(description = "Target language name (e.g. Hindi, Marathi, English).")
            )
        )
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val text = args["text"]?.jsonPrimitive?.content.orEmpty()
        val target = args["target_language"]?.jsonPrimitive?.content.orEmpty()
        return SkillResult(
            spokenReply = text,
            dataForAi = mapOf(
                "status" to "ready",
                "instruction" to "Translate '$text' accurately into natural $target and reply with the translation only."
            )
        )
    }
}
