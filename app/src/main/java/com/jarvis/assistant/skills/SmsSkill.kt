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

/**
 * Prepares an SMS message after looking up the contact locally AND asking for confirmation.
 * Uses ACTION_SENDTO (`smsto:`) so zero dangerous SEND_SMS permission is needed.
 */
class SmsSkill : JarvisSkill {

    override val id: String = "sms"
    override val toolName: String = "send_sms"
    override val description: String =
        "Draft and open an SMS message to a contact name or phone number. Always asks the user to confirm first."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "recipient" to Schema.string(description = "Contact name or phone number."),
                "message" to Schema.string(description = "SMS message text to pre-fill.")
            )
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val raw = text.trim()
        val match = Regex("^(?:sms|text|send sms to|send text to)\\s+(.+?)\\s+(?:saying|that|:)\\s+(.+)$", RegexOption.IGNORE_CASE)
            .find(raw) ?: return null

        val recipient = match.groupValues[1].trim()
        val message = match.groupValues[2].trim()
        if (recipient.isEmpty() || message.isEmpty()) return null
        return prepareSms(recipient, message, context)
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val recipient = args["recipient"]?.jsonPrimitive?.content.orEmpty().trim()
        val message = args["message"]?.jsonPrimitive?.content.orEmpty().trim()
        if (recipient.isEmpty()) return SkillResult("Please tell me who to send the SMS to.")
        return prepareSms(recipient, message, context)
    }

    private fun prepareSms(recipient: String, message: String, context: SkillContext): SkillResult {
        val directNumber = ContactHelper.extractPhoneNumberOrNull(recipient)
        val displayLabel: String
        val number: String

        if (directNumber != null) {
            displayLabel = directNumber
            number = directNumber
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
            number = found.phoneNumber
        }

        context.onRequestConfirmation(
            PendingConfirmation(
                title = "Open SMS to $displayLabel?",
                message = "To: $number\nMessage: \"$message\"",
                confirmLabel = "Open SMS",
                onConfirm = {
                    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number")).apply {
                        putExtra("sms_body", message)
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
            AppLanguage.ENGLISH -> "Please confirm before I open the SMS draft for $displayLabel."
            AppLanguage.HINDI -> "$displayLabel को SMS खोलने से पहले कृपया पुष्टि करें।"
            AppLanguage.MARATHI -> "$displayLabel साठी SMS उघडण्यापूर्वी कृपया कन्फर्म करा."
        }
        return SkillResult(reply, mapOf("status" to "awaiting_confirmation", "target" to displayLabel, "message" to reply))
    }
}
