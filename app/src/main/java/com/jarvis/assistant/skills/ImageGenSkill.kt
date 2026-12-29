package com.jarvis.assistant.skills

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.core.config.AiConfig
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive

/**
 * Honest AI Image Generation skill.
 * On Firebase AI Logic (Dec 2026), image generation requires Gemini Nano Banana models
 * AND a Blaze (pay-as-you-go) billing plan. All Imagen models shut down August 17, 2026.
 * When disabled in AiConfig.kt, Jarvis explains clearly and crafts a refined prompt you can paste into free web tools!
 */
class ImageGenSkill : JarvisSkill {

    override val id: String = "image_generation"
    override val toolName: String = "generate_ai_image"
    override val description: String =
        "Handle AI image generation requests honestly (notes Firebase Blaze billing requirement when disabled and offers a polished prompt for free tools)."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "prompt" to Schema.string(description = "Description of the image the user wants.")
            ),
            optionalParameters = listOf("prompt")
        )
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val prompt = args["prompt"]?.jsonPrimitive?.content?.trim().orEmpty()
        return if (!AiConfig.IMAGE_GEN_BLAZE_ENABLED) {
            val msg = "Heads up: AI image generation on Firebase requires the paid Blaze plan (Nano Banana models). " +
                "It's safely disabled in AiConfig.kt so you're never charged. " +
                "Open Studio → Create to refine and copy this prompt for free web tools!"
            SkillResult(
                spokenReply = msg,
                dataForAi = mapOf(
                    "status" to "blaze_required",
                    "prompt" to prompt,
                    "instruction" to "Politely explain that in-app image generation requires Firebase Blaze billing (safely disabled), and give them a vivid, copy-ready prompt for their idea."
                )
            )
        } else {
            SkillResult(
                spokenReply = "Open Studio → Create to generate your image with ${AiConfig.GEMINI_IMAGE_MODEL_NAME}.",
                dataForAi = mapOf("status" to "open_studio_create", "prompt" to prompt)
            )
        }
    }
}
