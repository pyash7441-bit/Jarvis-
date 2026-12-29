package com.jarvis.assistant.skills

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.core.safety.FindPhoneHelper
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive

/**
 * Rings the phone loudly on "Hey Jarvis, where are you?" / "find my phone".
 * Works 100% offline!
 */
class FindPhoneSkill : JarvisSkill {

    override val id: String = "find_phone"
    override val toolName: String = "find_my_phone"
    override val description: String =
        "Ring the phone loudly using the alarm stream when the user asks 'Where are you?' or 'Find my phone', or stop ringing."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "action" to Schema.enumeration(
                    values = listOf("ring", "stop"),
                    description = "Start ringing loudly or stop ringing."
                )
            )
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val lower = text.trim().lowercase()
        return when {
            lower.contains("where are you") || lower in listOf("find my phone", "ring my phone", "where is my phone", "कुठे आहेस") -> {
                FindPhoneHelper.startRinging(context.appContext)
                SkillResult("I'm right here! Ringing loudly. Open Safety Hub or say 'stop ringing' to silence me.")
            }
            lower in listOf("stop ringing", "stop alarm", "quiet jarvis", "silence") -> {
                FindPhoneHelper.stopRinging(context.appContext)
                SkillResult("Stopped ringing.")
            }
            else -> null
        }
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        return if (args["action"]?.jsonPrimitive?.content?.lowercase() == "stop") {
            FindPhoneHelper.stopRinging(context.appContext)
            SkillResult("Stopped ringing.")
        } else {
            FindPhoneHelper.startRinging(context.appContext)
            SkillResult("I'm right here! Ringing loudly. Say 'stop ringing' to silence me.")
        }
    }
}
