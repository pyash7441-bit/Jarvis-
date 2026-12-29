package com.jarvis.assistant.skills

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.core.sync.LocalWebhookHelper
import com.jarvis.assistant.data.preferences.SettingsDataStore
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive
import org.json.JSONObject

/**
 * Triggers a user-configured local Smart Home webhook (Home Assistant / Node-RED / ESP32).
 * Zero paid cloud or proprietary keys required!
 */
class SmartHomeSkill(
    private val settingsStore: SettingsDataStore
) : JarvisSkill {

    override val id: String = "smart_home"
    override val toolName: String = "control_smart_home"
    override val description: String =
        "Send a smart home command (e.g. turn on living room light, turn off fan) to the user's configured Home Assistant / local webhook URL."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "device" to Schema.string(description = "Device name, e.g. 'living room light', 'bedroom fan'."),
                "action" to Schema.string(description = "Action such as 'on', 'off', 'toggle'.")
            )
        )
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val url = settingsStore.settings.first().smartHomeUrl
        if (url.isBlank()) {
            return SkillResult("No smart home webhook URL is set yet. Open Safety & Advanced Hub → Smart Home to add your local Home Assistant URL.")
        }
        val device = args["device"]?.jsonPrimitive?.content?.trim().orEmpty().ifBlank { "device" }
        val action = args["action"]?.jsonPrimitive?.content?.trim().orEmpty().ifBlank { "toggle" }
        val payload = JSONObject().apply {
            put("source", "jarvis")
            put("device", device)
            put("action", action)
        }.toString()

        return LocalWebhookHelper.postJson(url, payload).fold(
            onSuccess = { SkillResult("Sent '$action' command for $device to your smart home hub.") },
            onFailure = { err -> SkillResult("Could not reach smart home webhook: ${err.message}") }
        )
    }
}
