package com.jarvis.assistant.skills

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive

/**
 * Generates tailored social media captions and hashtags in the active language (EN/HI/MR).
 */
class SocialCaptionSkill : JarvisSkill {

    override val id: String = "social_captions"
    override val toolName: String = "create_social_caption"
    override val description: String =
        "Write creative social media captions and hashtags for Instagram, LinkedIn, YouTube, or X."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "platform" to Schema.string(description = "Platform such as Instagram, LinkedIn, YouTube, X."),
                "topic" to Schema.string(description = "What the post, photo, or video is about."),
                "tone" to Schema.string(description = "Tone such as casual, funny, inspiring, professional.")
            ),
            optionalParameters = listOf("platform", "tone")
        )
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val platform = args["platform"]?.jsonPrimitive?.content?.trim().orEmpty().ifBlank { "Instagram" }
        val topic = args["topic"]?.jsonPrimitive?.content?.trim().orEmpty()
        val tone = args["tone"]?.jsonPrimitive?.content?.trim().orEmpty().ifBlank { "friendly" }
        return SkillResult(
            spokenReply = "Drafting $platform captions...",
            dataForAi = mapOf(
                "platform" to platform,
                "topic" to topic,
                "tone" to tone,
                "instruction" to "Give 3 ready-to-post caption options with relevant hashtags tailored to the platform and tone."
            )
        )
    }
}
