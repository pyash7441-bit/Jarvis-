package com.jarvis.assistant.skills

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive

/**
 * Guides voice requests for camera, QR, OCR, receipt scanning, PDF Q&A, and camera timer
 * straight to Jarvis's Studio screen (where camera permissions & consent dialogs live).
 */
class OpenStudioSkill : JarvisSkill {

    override val id: String = "open_studio"
    override val toolName: String = "open_camera_doc_studio"
    override val description: String =
        "Guide the user to the Camera & Docs Studio for scanning QR codes, reading Hindi/Marathi/English text, describing what the camera sees, scanning bills into expenses, PDF Q&A, web page summaries, or voice camera timer."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "tool" to Schema.enumeration(
                    values = listOf("camera", "qr", "ocr", "receipt", "pdf", "webpage", "timer"),
                    description = "Which Studio tool the user wants."
                )
            ),
            optionalParameters = listOf("tool")
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val lower = text.trim().lowercase()
        return when {
            lower.contains("scan qr") || lower.contains("qr code") ->
                guide("QR Scanner", "Tap the Camera & Docs Studio icon at the top, choose Camera, and tap Scan QR (100% offline).")
            lower.contains("scan receipt") || lower.contains("scan bill") ->
                guide("Receipt Scanner", "Tap the Camera & Docs Studio icon at the top, pick or snap your bill, and tap Scan Bill → Expense.")
            lower.contains("read text") || lower.contains("ocr") || lower.contains("read hindi") || lower.contains("read marathi") ->
                guide("Text Reader (OCR)", "Tap the Camera & Docs Studio icon at the top, pick Hindi/Marathi (Devanagari) or English, and tap Read Text (offline).")
            lower.contains("what do you see") || lower.contains("describe camera") || lower.contains("camera timer") ->
                guide("Camera Studio", "Tap the Camera & Docs Studio icon at the top of Jarvis to open CameraX with a clear CAMERA ON indicator.")
            else -> null
        }
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val tool = args["tool"]?.jsonPrimitive?.content?.lowercase() ?: "camera"
        return when (tool) {
            "qr" -> guide("QR Scanner", "Open the Camera & Docs Studio (camera icon at the top) → Camera → Scan QR. Works 100% offline!")
            "ocr" -> guide("OCR Reader", "Open the Camera & Docs Studio → Camera → Read Text (supports offline English, Hindi & Marathi script).")
            "receipt" -> guide("Receipt Scanner", "Open the Camera & Docs Studio → Camera → Scan Bill → Expense (asks consent before uploading to free AI).")
            "pdf" -> guide("PDF Q&A", "Open the Camera & Docs Studio → Docs → Pick PDF (asks consent before uploading, max 15 MB).")
            "webpage" -> guide("Web Page Summary", "Open the Camera & Docs Studio → Docs → paste a URL and summarize safely.")
            "timer" -> guide("Voice Camera Timer", "Open the Camera & Docs Studio → Camera → tap Voice Timer and say '3 seconds', '5 seconds', or '10 seconds'.")
            else -> guide("Camera Studio", "Open the Camera & Docs Studio (camera icon at the top) to see, describe, or talk about live camera snapshots.")
        }
    }

    private fun guide(label: String, text: String): SkillResult {
        return SkillResult(spokenReply = text, dataForAi = mapOf("tool" to label, "message" to text))
    }
}
