package com.jarvis.assistant.skills

import android.content.Intent
import android.net.Uri
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.core.contacts.ContactHelper
import com.jarvis.assistant.core.language.AppLanguage
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive

/**
 * Prepares a phone call after looking up the contact locally AND asking for user confirmation.
 * Safety notes:
 * - Contacts are NEVER sent to Gemini.
 * - Uses ACTION_DIAL (opens pre-filled dialer, zero CALL_PHONE risk and Google Play safe).
 */
class CallSkill : JarvisSkill {

    override val id: String = "call"
    override val toolName: String = "call_contact"
    override val description: String =
        "Call a contact by name or phone number. Always asks the user to confirm first."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "target" to Schema.string(
                    description = "Contact name or phone number to call."
                )
            )
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val raw = text.trim()
        val match = Regex("^(?:call|dial|phone|ring)\\s+(.+)$", RegexOption.IGNORE_CASE).find(raw)
            ?: Regex("^(.+?)\\s+(?:को कॉल करो|ला कॉल कर|को फोन लगाओ|ला फोन कर)$").find(raw)
            ?: return null

        val target = match.groupValues[1].trim()
        if (target.isEmpty()) return null
        return prepareCall(target, context)
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val target = args["target"]?.jsonPrimitive?.content.orEmpty().trim()
        if (target.isEmpty()) return SkillResult("Please tell me who you want to call.")
        return prepareCall(target, context)
    }

    private fun prepareCall(target: String, context: SkillContext): SkillResult {
        val directNumber = ContactHelper.extractPhoneNumberOrNull(target)
        val displayLabel: String
        val number: String

        if (directNumber != null) {
            displayLabel = directNumber
            number = directNumber
        } else {
            if (!ContactHelper.hasContactsPermission(context.appContext)) {
                context.onRequestContactsPermission()
                val reply = when (context.currentLanguage) {
                    AppLanguage.ENGLISH -> "Please allow Contacts access so I can find $target on your phone. Your contacts are never sent to the AI."
                    AppLanguage.HINDI -> "कृपया कॉन्टैक्ट्स की अनुमति दें ताकि मैं $target का नंबर फ़ोन में खोज सकूँ।"
                    AppLanguage.MARATHI -> "कृपया कॉन्टॅक्ट्सची परवानगी द्या म्हणजे मी $target चा नंबर फोनमध्ये शोधू शकेन."
                }
                return SkillResult(reply, mapOf("status" to "permission_needed", "message" to reply))
            }

            val found = ContactHelper.findPhoneByName(context.appContext, target)
            if (found?.phoneNumber.isNullOrBlank()) {
                val reply = when (context.currentLanguage) {
                    AppLanguage.ENGLISH -> "I couldn't find \"$target\" in your contacts."
                    AppLanguage.HINDI -> "मुझे आपके कॉन्टैक्ट्स में \"$target\" नहीं मिला।"
                    AppLanguage.MARATHI -> "मला तुमच्या कॉन्टॅक्ट्समध्ये \"$target\" सापडले नाही."
                }
                return SkillResult(reply, mapOf("status" to "error", "message" to reply))
            }
            displayLabel = found.displayName
            number = found.phoneNumber
        }

        context.onRequestConfirmation(
            PendingConfirmation(
                title = "Call $displayLabel?",
                message = "Open the dialer with $number?",
                confirmLabel = "Call",
                onConfirm = {
                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.appContext.startActivity(intent)
                }
            )
        )

        val reply = when (context.currentLanguage) {
            AppLanguage.ENGLISH -> "Please confirm if you want to call $displayLabel."
            AppLanguage.HINDI -> "कृपया पुष्टि करें कि आप $displayLabel को कॉल करना चाहते हैं।"
            AppLanguage.MARATHI -> "कृपया $displayLabel ला कॉल करायचा का ते कन्फर्म करा."
        }
        return SkillResult(reply, mapOf("status" to "awaiting_confirmation", "target" to displayLabel, "message" to reply))
    }
}
