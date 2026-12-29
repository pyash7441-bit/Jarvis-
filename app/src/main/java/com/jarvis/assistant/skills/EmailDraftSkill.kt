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
 * Prepares an email draft using Android's `mailto:` intent after confirmation.
 * Zero email account permissions or passwords needed!
 */
class EmailDraftSkill : JarvisSkill {

    override val id: String = "email_draft"
    override val toolName: String = "draft_email"
    override val description: String =
        "Draft an email to an email address or contact name with optional subject and body. Always asks to confirm first."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "recipient" to Schema.string(description = "Email address or contact name."),
                "subject" to Schema.string(description = "Optional email subject."),
                "body" to Schema.string(description = "Optional email body text.")
            ),
            optionalParameters = listOf("subject", "body")
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val raw = text.trim()
        val email = ContactHelper.extractEmailOrNull(raw)
        if (email != null && (raw.lowercase().startsWith("email") || raw.lowercase().startsWith("draft email"))) {
            return prepareEmail(email, "", "", context)
        }
        return null
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val recipient = args["recipient"]?.jsonPrimitive?.content.orEmpty().trim()
        val subject = args["subject"]?.jsonPrimitive?.content.orEmpty().trim()
        val body = args["body"]?.jsonPrimitive?.content.orEmpty().trim()
        if (recipient.isEmpty()) return SkillResult("Please tell me who to draft the email to.")
        return prepareEmail(recipient, subject, body, context)
    }

    private fun prepareEmail(
        recipient: String,
        subject: String,
        body: String,
        context: SkillContext
    ): SkillResult {
        val directEmail = ContactHelper.extractEmailOrNull(recipient)
        val displayLabel: String
        val emailAddress: String

        if (directEmail != null) {
            displayLabel = directEmail
            emailAddress = directEmail
        } else {
            if (!ContactHelper.hasContactsPermission(context.appContext)) {
                context.onRequestContactsPermission()
                val reply = "Please allow Contacts access so I can find $recipient's email address locally."
                return SkillResult(reply, mapOf("status" to "permission_needed", "message" to reply))
            }
            val found = ContactHelper.findEmailByName(context.appContext, recipient)
            if (found?.email.isNullOrBlank()) {
                val reply = "I couldn't find an email address for \"$recipient\" in your contacts."
                return SkillResult(reply, mapOf("status" to "error", "message" to reply))
            }
            displayLabel = found.displayName
            emailAddress = found.email
        }

        val preview = buildString {
            append("To: $emailAddress")
            if (subject.isNotBlank()) append("\nSubject: $subject")
            if (body.isNotBlank()) append("\n\n$body")
        }

        context.onRequestConfirmation(
            PendingConfirmation(
                title = "Open email draft for $displayLabel?",
                message = preview,
                confirmLabel = "Open Email",
                onConfirm = {
                    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$emailAddress")).apply {
                        if (subject.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, subject)
                        if (body.isNotBlank()) putExtra(Intent.EXTRA_TEXT, body)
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
            AppLanguage.ENGLISH -> "Please confirm before I open the email draft for $displayLabel."
            AppLanguage.HINDI -> "$displayLabel के लिए ईमेल ड्राफ्ट खोलने से पहले कृपया पुष्टि करें।"
            AppLanguage.MARATHI -> "$displayLabel साठी ईमेल मसुदा उघडण्यापूर्वी कृपया कन्फर्म करा."
        }
        return SkillResult(reply, mapOf("status" to "awaiting_confirmation", "target" to displayLabel, "message" to reply))
    }
}
