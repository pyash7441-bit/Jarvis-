package com.jarvis.assistant.skills

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.core.language.AppLanguage
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive

/**
 * Turns the phone flashlight (torch) ON or OFF using CameraManager.
 * No CAMERA permission is needed on Android 6+.
 * Works completely offline AND via Gemini function calling (e.g. "It's too dark here").
 */
class TorchSkill : JarvisSkill {

    override val id: String = "torch"
    override val toolName: String = "control_flashlight"
    override val description: String =
        "Turn the phone flashlight (torch) on or off."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "enabled" to Schema.boolean(
                    description = "True to turn the flashlight ON, false to turn it OFF."
                )
            )
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val lower = text.trim().lowercase()
        val mentionsTorch = listOf(
            "torch", "flashlight", "flash light", "flash",
            "टॉर्च", "फ्लैशलाइट", "फ्लॅशलाइट", "टार्च", "लाइट", "लाईट"
        ).any { lower.contains(it) }

        if (!mentionsTorch) return null

        val turnOff = listOf(
            "off", "disable", "stop", "close", "shut",
            "बंद", "ऑफ", "ऑफ़"
        ).any { lower.contains(it) }

        val turnOn = listOf(
            "on", "enable", "start", "open",
            "चालू", "ऑन", "जला", "सुरू", "शुरू"
        ).any { lower.contains(it) }

        if (!turnOff && !turnOn) return null
        return setTorch(enabled = turnOn && !turnOff, context = context)
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val enabled = args["enabled"]?.jsonPrimitive?.content?.toBooleanStrictOrNull() ?: true
        return setTorch(enabled = enabled, context = context)
    }

    private fun setTorch(enabled: Boolean, context: SkillContext): SkillResult {
        val cameraManager = context.appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return failResult(context.currentLanguage, "Camera service is not available on this phone.")

        return try {
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val isBack = chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
                hasFlash && isBack
            } ?: cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }

            if (cameraId == null) {
                return failResult(context.currentLanguage, "No flashlight found on this phone.")
            }

            cameraManager.setTorchMode(cameraId, enabled)
            val reply = when (context.currentLanguage) {
                AppLanguage.ENGLISH -> if (enabled) "Flashlight turned on." else "Flashlight turned off."
                AppLanguage.HINDI -> if (enabled) "टॉर्च चालू कर दी है।" else "टॉर्च बंद कर दी है।"
                AppLanguage.MARATHI -> if (enabled) "टॉर्च सुरू केली आहे." else "टॉर्च बंद केली आहे."
            }
            SkillResult(
                spokenReply = reply,
                dataForAi = mapOf("status" to "success", "flashlight_on" to enabled.toString(), "message" to reply)
            )
        } catch (e: Exception) {
            failResult(context.currentLanguage, "Could not control the flashlight right now (is the camera open?).")
        }
    }

    private fun failResult(language: AppLanguage, englishFallback: String): SkillResult {
        val reply = when (language) {
            AppLanguage.ENGLISH -> englishFallback
            AppLanguage.HINDI -> "अभी टॉर्च नियंत्रित नहीं हो सकी। जांचें कि कैमरा खुला तो नहीं है।"
            AppLanguage.MARATHI -> "सध्या टॉर्च नियंत्रण करता आले नाही. कॅमेरा उघडा नाही ना ते तपासा."
        }
        return SkillResult(
            spokenReply = reply,
            dataForAi = mapOf("status" to "error", "message" to reply)
        )
    }
}
