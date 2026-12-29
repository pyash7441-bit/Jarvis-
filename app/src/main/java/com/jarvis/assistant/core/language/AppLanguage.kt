package com.jarvis.assistant.core.language

import java.util.Locale

/**
 * Supported languages for Jarvis.
 * Adding a language later only requires adding an entry here.
 */
enum class AppLanguage(
    val bcp47Tag: String,
    val shortLabel: String,
    val displayName: String,
    val nativeName: String,
    val sampleGreeting: String,
    val aiReplyInstruction: String
) {
    ENGLISH(
        bcp47Tag = "en-IN",
        shortLabel = "EN",
        displayName = "English (India)",
        nativeName = "English",
        sampleGreeting = "Hello! I am Jarvis. I am ready to help you in Indian English.",
        aiReplyInstruction = "Always understand and reply in clear, natural Indian English (en-IN)."
    ),
    HINDI(
        bcp47Tag = "hi-IN",
        shortLabel = "हिन्दी",
        displayName = "Hindi",
        nativeName = "हिन्दी",
        sampleGreeting = "नमस्ते! मैं जार्विस हूँ। मैं हिंदी में आपकी मदद करने के लिए तैयार हूँ।",
        aiReplyInstruction = "Always understand and reply in natural Hindi (Devanagari script, hi-IN). " +
            "Keep sentences easy to pronounce aloud."
    ),
    MARATHI(
        bcp47Tag = "mr-IN",
        shortLabel = "मराठी",
        displayName = "Marathi",
        nativeName = "मराठी",
        sampleGreeting = "नमस्कार! मी जार्विस आहे. मी मराठीत तुमची मदत करण्यासाठी तयार आहे.",
        aiReplyInstruction = "Always understand and reply in natural Marathi (Devanagari script, mr-IN). " +
            "Keep sentences easy to pronounce aloud."
    );

    val locale: Locale
        get() = Locale.forLanguageTag(bcp47Tag)

    companion object {
        fun fromTag(tag: String?): AppLanguage {
            return entries.firstOrNull { it.bcp47Tag.equals(tag, ignoreCase = true) } ?: ENGLISH
        }
    }
}
