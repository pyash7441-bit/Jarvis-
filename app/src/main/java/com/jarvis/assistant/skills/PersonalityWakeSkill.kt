package com.jarvis.assistant.skills

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.core.personality.PersonalityMode
import com.jarvis.assistant.data.local.dao.MemoryDao
import com.jarvis.assistant.data.preferences.SettingsDataStore
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive

/**
 * Switches personality mode (formal / friendly / funny), sets custom wake reply (e.g. "Yes, boss!"),
 * and greets the user by their remembered Name.
 */
class PersonalityWakeSkill(
    private val settingsStore: SettingsDataStore,
    private val memoryDao: MemoryDao
) : JarvisSkill {

    override val id: String = "personality_wake"
    override val toolName: String = "set_personality_or_wake_reply"
    override val description: String =
        "Switch Jarvis's personality mode (formal, friendly, funny), update the custom wake reply (e.g. 'Yes, boss!'), or greet the user by name."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "action" to Schema.enumeration(
                    values = listOf("personality", "wake_reply", "greet"),
                    description = "Change personality, change wake reply phrase, or greet the user."
                ),
                "value" to Schema.string(description = "Mode ('formal'/'friendly'/'funny') or custom wake reply text.")
            ),
            optionalParameters = listOf("value")
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val lower = text.trim().lowercase()
        return when {
            lower in listOf("be formal", "formal mode", "switch to formal") -> setMode(PersonalityMode.FORMAL)
            lower in listOf("be friendly", "friendly mode", "switch to friendly") -> setMode(PersonalityMode.FRIENDLY)
            lower in listOf("be funny", "funny mode", "switch to funny") -> setMode(PersonalityMode.FUNNY)
            lower in listOf("hey jarvis", "hi jarvis", "hello jarvis", "wake up jarvis") -> greetUser()
            else -> null
        }
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val action = args["action"]?.jsonPrimitive?.content?.lowercase() ?: "greet"
        val value = args["value"]?.jsonPrimitive?.content?.trim().orEmpty()
        return when (action) {
            "personality" -> setMode(PersonalityMode.fromId(value))
            "wake_reply" -> {
                if (value.isBlank()) {
                    SkillResult("Tell me the wake reply phrase you want, like 'Yes, boss!'")
                } else {
                    settingsStore.setCustomWakeReply(value)
                    SkillResult("Got it! My new wake reply is: \"$value\"")
                }
            }
            else -> greetUser()
        }
    }

    private suspend fun setMode(mode: PersonalityMode): SkillResult {
        settingsStore.setPersonalityMode(mode)
        return SkillResult(
            spokenReply = "Personality switched to ${mode.label} mode!",
            dataForAi = mapOf("personality" to mode.id)
        )
    }

    private suspend fun greetUser(): SkillResult {
        val settings = settingsStore.settings.first()
        val memories = memoryDao.getAllMemories()
        val name = memories.firstOrNull { it.label.contains("name", ignoreCase = true) }
            ?.value?.takeIf { it.isNotBlank() } ?: "friend"
        val greeting = "${settings.customWakeReply} Welcome back, $name. How can I help?"
        return SkillResult(spokenReply = greeting, dataForAi = mapOf("greeting" to greeting))
    }
}
