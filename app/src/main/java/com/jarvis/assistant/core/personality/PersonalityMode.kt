package com.jarvis.assistant.core.personality

/**
 * Controls Jarvis's speaking style across every AI conversation.
 */
enum class PersonalityMode(
    val id: String,
    val label: String,
    val aiInstruction: String
) {
    FORMAL(
        id = "formal",
        label = "Formal",
        aiInstruction = "Adopt a polite, crisp, respectful, and professional butler-like tone (like classic JARVIS). Avoid slang and excessive emojis."
    ),
    FRIENDLY(
        id = "friendly",
        label = "Friendly",
        aiInstruction = "Adopt a warm, encouraging, helpful friend tone. Keep explanations clear, natural, and approachable."
    ),
    FUNNY(
        id = "funny",
        label = "Funny",
        aiInstruction = "Adopt a playful, lighthearted, witty tone with occasional clean humor while still giving accurate, helpful answers."
    );

    companion object {
        fun fromId(id: String?): PersonalityMode {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: FRIENDLY
        }
    }
}
