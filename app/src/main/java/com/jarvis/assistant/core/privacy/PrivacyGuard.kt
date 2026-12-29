package com.jarvis.assistant.core.privacy

/**
 * Checks outgoing text BEFORE it is sent to the Gemini Developer API free tier.
 * The free AI tier may use inputs to improve Google models, so we block obvious
 * passwords, OTPs, PINs, CVVs, and bank/card messages locally on the phone.
 */
object PrivacyGuard {

    private val sensitiveKeywordPatterns = listOf(
        Regex("\\b(otp|one[- ]time password|verification code)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(cvv|cvc|atm pin|upi pin|mpin|card pin|net ?banking password)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(my password is|password\\s*[:=]|passcode\\s*[:=])\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(bank account number|a/c\\s*no|ifsc|credited with rs|debited with rs|debited from your account)\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(api[_ -]?key|secret[_ -]?key|private[_ -]?key)\\b", RegexOption.IGNORE_CASE)
    )

    // 13–19 digit card-like sequences (with optional spaces or dashes)
    private val cardNumberPattern = Regex("\\b(?:\\d[ -]*?){13,19}\\b")

    // Devanagari OTP/password hints (Hindi & Marathi)
    private val devanagariSensitiveTerms = listOf(
        "ओटीपी",
        "पासवर्ड",
        "पिन नंबर",
        "सीव्हीव्ही",
        "सीवीवी",
        "बँक खाते",
        "बैंक खाता",
        "डेबिटेड",
        "क्रेडिटेड"
    )

    fun sensitiveReasonOrNull(text: String): String? {
        if (sensitiveKeywordPatterns.any { it.containsMatchIn(text) }) {
            return "password, OTP, or bank information"
        }
        if (devanagariSensitiveTerms.any { text.contains(it) }) {
            return "password, OTP, or bank information"
        }
        if (cardNumberPattern.containsMatchIn(text)) {
            return "card number"
        }
        return null
    }

    data class PrivacyCheckResult(
        val isSafe: Boolean,
        val reason: String? = null
    )

    fun check(text: String): PrivacyCheckResult {
        val reason = sensitiveReasonOrNull(text)
        return PrivacyCheckResult(isSafe = reason == null, reason = reason)
    }
}
