package com.jarvis.assistant.skills

import com.google.firebase.ai.type.FunctionDeclaration
import kotlinx.serialization.json.JsonElement

/**
 * Result returned by any skill after running.
 */
data class SkillResult(
    val spokenReply: String,
    val dataForAi: Map<String, String> = emptyMap(),
    val updatedLanguage: String? = null
)

/**
 * Base contract for every Jarvis feature ("skill").
 * Each feature lives in its own file inside `skills/`, so adding a new one never breaks others.
 *
 * Execution order (handled by SkillRouter):
 * 1) tryMatchLocally(text) -> fast offline execution with NO AI call.
 * 2) If null, Gemini sees `functionDeclaration` and may call it from natural speech.
 * 3) If no skill fits, Gemini replies as normal chat.
 */
interface JarvisSkill {
    val id: String
    val toolName: String
    val description: String

    /**
     * Optional schema sent to Gemini for natural-language function calling.
     */
    fun functionDeclaration(): FunctionDeclaration? = null

    /**
     * Fast offline matcher for simple commands (e.g. "switch to Hindi", "turn on torch").
     * Return null if this skill does not clearly match the message.
     */
    suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? = null

    /**
     * Called when Gemini chooses this skill via function calling.
     */
    suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult
}
