package com.jarvis.assistant.skills

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive

/**
 * Guides voice commands for SOS (must always use the 5-second cancelable countdown in Safety Hub!),
 * emergency calling, app lock, private notes, wake word, and backups.
 */
class SafetyShortcutSkill : JarvisSkill {

    override val id: String = "safety_shortcuts"
    override val toolName: String = "open_safety_or_advanced"
    override val description: String =
        "Guide the user to the Safety & Advanced Hub for SOS (5-second cancelable countdown), emergency contact calling, wake word listener, fingerprint app lock, locked private notes, or JSON backup export."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "feature" to Schema.enumeration(
                    values = listOf("sos", "emergency", "wake_word", "app_lock", "private_notes", "backup"),
                    description = "Which Safety/Advanced feature."
                )
            )
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val lower = text.trim().lowercase()
        return when {
            lower == "sos" || lower == "help emergency" || lower.contains("trigger sos") ->
                SkillResult("Tap the Shield icon at the top of Jarvis → SOS to start the 5-second cancelable countdown with your GPS location.")
            lower.contains("private notes") || lower.contains("locked notes") ->
                SkillResult("Tap the Shield icon at the top → Vault to unlock your Private Notes with your fingerprint or PIN.")
            lower.contains("backup") || lower.contains("export notes") || lower.contains("export chats") ->
                SkillResult("Tap the Shield icon at the top → Advanced → Export JSON Backup.")
            else -> null
        }
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val msg = when (args["feature"]?.jsonPrimitive?.content?.lowercase()) {
            "sos", "emergency" -> "Open the Shield icon at the top of Jarvis → Safety to trigger the 5-second cancelable SOS countdown or dial your emergency contact."
            "wake_word" -> "Open Shield → Wake Word to enable the free openWakeWord foreground listener service (no Porcupine!)."
            "app_lock", "private_notes" -> "Open Shield → Vault to toggle fingerprint app lock or unlock your local private notes."
            "backup" -> "Open Shield → Advanced → Export JSON Backup to save your chats, notes, memories, and expenses."
            else -> "Tap the Shield icon at the top of Jarvis to open the Safety & Advanced Hub."
        }
        return SkillResult(msg)
    }
}
