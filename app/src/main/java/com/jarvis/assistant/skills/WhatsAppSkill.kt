package com.jarvis.assistant.skills

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.core.contacts.ContactHelper
import com.jarvis.assistant.core.language.AppLanguage
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder

/**
 * Prepares a WhatsApp message with pre-filled text after confirmation.
 * Honesty note: WhatsApp does NOT allow silent auto-sending without Accessibility abuse.
 * After you confirm, Jarvis opens WhatsApp with your message ready so you tap Send.
 */
class WhatsAppSkill : JarvisSkill {

    override val id: String = "whatsapp"
    override val toolName: String = "send_whatsapp_message"
    override val description: String =
        "Open WhatsApp with a pre-filled message to a contact or phone number. Always asks the user to confirm first."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "recipient" to Schema.string(description = "Contact name or phone number."),
                "message" to Schema.string(description = "Message text to pre-fill in WhatsApp.")
            )
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val raw = text.trim()
        val match = Regex("^(?:whatsapp|send whatsapp to|message on whatsapp)\\s+(.+?)\\s+(?:saying|that|:)\\s+(.+)$", RegexOption.IGNORE_CASE)
            .find(raw) ?: return null

        val recipient = match.groupValues[1].trim()
        val message = match.groupValues[2].trim()
        if (recipient.isEmpty() || message.isEmpty()) return null
        return prepareWhatsApp(recipient, message, context)
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val recipient = args["recipient"]?.jsonPrimitive?.content.orEmpty().trim()
        val message = args["message"]?.jsonPrimitive?.content.orEmpty().trim()
        if (recipient.isEmpty()) return SkillResult("Please tell me who to message on WhatsApp.")
        return prepareWhatsApp(recipient, message, context)
    }

    private fun prepareWhatsApp(recipient: String, message: String, context: SkillContext): SkillResult {
        val directNumber = ContactHelper.extractPhoneNumberOrNull(recipient)
        val displayLabel: String
        val rawNumber: String

        if (directNumber != null) {
            displayLabel = directNumber
            rawNumber = directNumber
        } else {
            if (!ContactHelper.hasContactsPermission(context.appContext)) {
                context.onRequestContactsPermission()
                val reply = "Please allow Contacts access so I can find $recipient on your phone."
                return SkillResult(reply, mapOf("status" to "permission_needed", "message" to reply))
            }
            val found = ContactHelper.findPhoneByName(context.appContext, recipient)
            if (found?.phoneNumber.isNullOrBlank()) {
                val reply = "I couldn't find \"$recipient\" in your contacts."
                return SkillResult(reply, mapOf("status" to "error", "message" to reply))
            }
            displayLabel = found.displayName
            rawNumber = found.phoneNumber
        }

        // Clean to digits only; prepend India country code 91 for standard 10-digit numbers
        val digitsOnly = rawNumber.replace(Regex("\\D"), "")
        val whatsappDigits = if (digitsOnly.length == 10) "91$digitsOnly" else digitsOnly
        val encodedText = URLEncoder.encode(message, "UTF-8")

        context.onRequestConfirmation(
            PendingConfirmation(
                title = "Open WhatsApp for $displayLabel?",
                message = "To: +$whatsappDigits\nMessage: \"$message\"\n(You will tap Send inside WhatsApp.)",
                confirmLabel = "Open WhatsApp",
                onConfirm = {
                    val uri = Uri.parse("https://api.whatsapp.com/send?phone=$whatsappDigits&text=$encodedText")
                    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    try {
                        context.appContext.startActivity(intent)
                    } catch (_: ActivityNotFoundException) {
                        // Safe ignore
                    }
                }
            )
        )

        val reply = when (context.currentLanguage) {
            AppLanguage.ENGLISH -> "Please confirm before I open WhatsApp for $displayLabel."
            AppLanguage.HINDI -> "$displayLabel के लिए व्हाट्सएप खोलने से पहले कृपया पुष्टि करें।"
            AppLanguage.MARATHI -> "$displayLabel साठी व्हॉट्सअ‍ॅप उघडण्यापूर्वी कृपया कन्फर्म करा."
        }
        return SkillResult(reply, mapOf("status" to "awaiting_confirmation", "target" to displayLabel, "message" to reply))
    }
}
