package com.jarvis.assistant.skills

import com.jarvis.assistant.core.language.AppLanguage
import com.jarvis.assistant.core.personality.PersonalityMode
import com.jarvis.assistant.core.privacy.PrivacyGuard
import com.jarvis.assistant.data.local.entity.MemoryEntity
import com.jarvis.assistant.data.local.entity.MessageEntity
import com.jarvis.assistant.data.remote.GeminiRepository

data class RoutedReply(
    val text: String,
    val source: String, // "local", "gemini", "privacy", "error"
    val updatedLanguageTag: String? = null
)

/**
 * Central command router implementing Jarvis's 4-step rule:
 * 1) Match simple commands locally on the phone (zero AI call, works offline).
 * 2) Block obvious OTPs, passwords, card numbers, and bank messages from the free AI tier.
 * 3) Ask Gemini with function calling so natural speech can pick a skill.
 * 4) If no skill fits, Gemini replies as normal chat.
 */
class SkillRouter(
    private val skillRegistry: SkillRegistry,
    private val geminiRepository: GeminiRepository
) {

    suspend fun route(
        userText: String,
        recentHistory: List<MessageEntity>,
        memories: List<MemoryEntity>,
        context: SkillContext,
        personality: PersonalityMode = PersonalityMode.FRIENDLY
    ): RoutedReply {
        // 1. Offline local skill match first
        for (skill in skillRegistry.skills) {
            val localResult = skill.tryMatchLocally(userText, context)
            if (localResult != null) {
                return RoutedReply(
                    text = localResult.spokenReply,
                    source = "local",
                    updatedLanguageTag = localResult.updatedLanguage
                )
            }
        }

        // 2. Privacy guard before sending anything to the free AI tier
        val sensitiveReason = PrivacyGuard.sensitiveReasonOrNull(userText)
        if (sensitiveReason != null) {
            val blockedReply = when (context.currentLanguage) {
                AppLanguage.ENGLISH ->
                    "I didn't send that to the AI because it looks like $sensitiveReason. " +
                        "The free Gemini tier may use inputs to improve models, so please keep secrets off chat."
                AppLanguage.HINDI ->
                    "मैंने इसे AI को नहीं भेजा क्योंकि यह पासवर्ड, OTP या बैंक जानकारी जैसी लग रही है। " +
                        "फ़्री AI टियर आपकी भेजी जानकारी का उपयोग कर सकता है, इसलिए कृपया गोपनीय जानकारी न भेजें।"
                AppLanguage.MARATHI ->
                    "मी हे AI कडे पाठवले नाही कारण यात पासवर्ड, OTP किंवा बँक माहिती दिसते आहे. " +
                        "फ्री AI टियर दिलेली माहिती वापरू शकते, त्यामुळे कृपया गुप्त माहिती पाठवू नका."
            }
            return RoutedReply(
                text = blockedReply,
                source = "privacy"
            )
        }

        // 3 & 4. Gemini function calling (skill selection) or normal chat
        return try {
            val reply = geminiRepository.ask(
                userMessage = userText,
                recentHistory = recentHistory,
                memories = memories,
                language = context.currentLanguage,
                skillContext = context,
                personality = personality
            )
            RoutedReply(
                text = reply.text,
                source = if (reply.usedSkillName != null) "skill:${reply.usedSkillName}" else "gemini",
                updatedLanguageTag = reply.updatedLanguageTag
            )
        } catch (e: Exception) {
            val friendly = friendlyAiError(e, context.currentLanguage)
            RoutedReply(
                text = friendly,
                source = "error"
            )
        }
    }

    private fun friendlyAiError(error: Throwable, language: AppLanguage): String {
        val raw = error.message.orEmpty()
        return when {
            raw.contains("google-services", ignoreCase = true) ||
                raw.contains("FirebaseApp", ignoreCase = true) ||
                raw.contains("not initialized", ignoreCase = true) ->
                "Firebase AI Logic is not configured yet. Add your downloaded google-services.json into app/ and rebuild."
            raw.contains("quota", ignoreCase = true) || raw.contains("429") ->
                "Free-tier rate limit reached. Wait a few seconds and try again."
            raw.contains("Unable to resolve host", ignoreCase = true) ||
                raw.contains("timeout", ignoreCase = true) ||
                raw.contains("network", ignoreCase = true) ->
                when (language) {
                    AppLanguage.ENGLISH -> "No internet connection right now. Simple offline commands still work!"
                    AppLanguage.HINDI -> "अभी इंटरनेट नहीं है। सामान्य ऑफ़लाइन कमांड फिर भी काम करेंगे!"
                    AppLanguage.MARATHI -> "सध्या इंटरनेट नाहीये. साधे ऑफलाईन कमांड अजूनही चालतील!"
                }
            else -> "AI error: ${raw.ifBlank { error.javaClass.simpleName }}"
        }
    }
}
