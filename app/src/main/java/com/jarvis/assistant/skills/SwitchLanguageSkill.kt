package com.jarvis.assistant.skills

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.core.language.AppLanguage
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive

/**
 * Phase 1 built-in skill: Switch Jarvis language between English (en-IN), Hindi (hi-IN), and Marathi (mr-IN).
 * Works instantly offline for common phrases AND supports natural speech via Gemini function calling.
 */
class SwitchLanguageSkill : JarvisSkill {

    override val id: String = "switch_language"
    override val toolName: String = "switch_language"
    override val description: String =
        "Switch Jarvis's conversation and spoken voice language to English (en-IN), Hindi (hi-IN), or Marathi (mr-IN)."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "language" to Schema.enumeration(
                    values = listOf("en-IN", "hi-IN", "mr-IN"),
                    description = "Target language code: en-IN for English, hi-IN for Hindi, mr-IN for Marathi."
                )
            )
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val lower = text.trim().lowercase()

        // Require an intent cue so normal questions like "How do I learn Hindi?" go to AI chat
        val hasSwitchCue = listOf(
            "switch to", "change language", "change to", "speak in", "talk in",
            "reply in", "use ", "भाषा बदल", "में बोल", "में बात", "बदल",
            "मध्ये बोल", "मराठीत बोल", "हिंदीत बोल", "इंग्रजीत बोल", "भाषा"
        ).any { lower.contains(it) } ||
            lower in setOf("hindi", "marathi", "english", "हिंदी", "हिन्दी", "मराठी", "इंग्रजी")

        if (!hasSwitchCue) return null

        val target = when {
            lower.contains("hindi") || lower.contains("हिंदी") || lower.contains("हिन्दी") -> AppLanguage.HINDI
            lower.contains("marathi") || lower.contains("मराठी") -> AppLanguage.MARATHI
            lower.contains("english") || lower.contains("इंग्रजी") || lower.contains("अंग्रेजी") || lower.contains("अंग्रेज़ी") -> AppLanguage.ENGLISH
            else -> return null
        }

        return applyLanguage(target, context)
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val tag = args["language"]?.jsonPrimitive?.content
        val target = AppLanguage.fromTag(tag)
        return applyLanguage(target, context)
    }

    private suspend fun applyLanguage(
        target: AppLanguage,
        context: SkillContext
    ): SkillResult {
        context.onSwitchLanguage(target)
        val reply = when (target) {
            AppLanguage.ENGLISH -> "Switched to Indian English. How can I help you?"
            AppLanguage.HINDI -> "मैंने भाषा हिंदी कर दी है। मैं आपकी क्या मदद कर सकता हूँ?"
            AppLanguage.MARATHI -> "मी भाषा मराठी केली आहे. मी तुमची काय मदत करू शकतो?"
        }
        return SkillResult(
            spokenReply = reply,
            dataForAi = mapOf(
                "status" to "success",
                "new_language" to target.bcp47Tag,
                "message" to reply
            ),
            updatedLanguage = target.bcp47Tag
        )
    }
}
