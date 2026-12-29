package com.jarvis.assistant.skills

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.core.language.AppLanguage
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive
import kotlin.random.Random

/**
 * Jokes (instant offline EN/HI/MR!), stories, interactive word/trivia games,
 * and mood-based music suggestions.
 */
class FunMoodSkill : JarvisSkill {

    override val id: String = "fun_mood"
    override val toolName: String = "fun_and_mood_music"
    override val description: String =
        "Tell a joke, write a short story, start a fun text game (trivia, riddle, 20 questions, word chain), or suggest music matching the user's mood."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "kind" to Schema.enumeration(
                    values = listOf("joke", "story", "game", "mood_music"),
                    description = "Type of fun activity."
                ),
                "detail" to Schema.string(description = "Mood (happy, sad, chill, focus, workout), story topic, or game type.")
            ),
            optionalParameters = listOf("detail")
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val lower = text.trim().lowercase()
        if (lower in listOf("tell me a joke", "joke", "make me laugh", "चुटकुला सुनाओ", "विनोद सांग")) {
            val jokes = when (context.currentLanguage) {
                AppLanguage.HINDI -> listOf(
                    "टीचर: बताओ, सबसे पुराना जानवर कौन है? छात्र: ज़ेब्रा! क्योंकि वह ब्लैक एंड व्हाइट है!",
                    "मरीज: डॉक्टर साहब, मुझे भूलने की बीमारी हो गई है। डॉक्टर: कब से? मरीज: कब से क्या?",
                    "बेटा: पापा, मुझे एक नया फोन चाहिए। पापा: पहले पुराने वाले से मुझे कॉल करके दिखाओ!"
                )
                AppLanguage.MARATHI -> listOf(
                    "शिक्षक: सांग, सर्वात जुना प्राणी कोणता? विद्यार्थी: झेब्रा! कारण तो ब्लॅक अँड व्हाईट आहे!",
                    "रुग्ण: डॉक्टर, मला विसरण्याचा आजार झालाय. डॉक्टर: कधीपासून? रुग्ण: कधीपासून काय?",
                    "बायको: आज जेवणात काय बनवू? नवरा: जे बनवायचं ते बनव, फक्त नाव छान ठेव!"
                )
                AppLanguage.ENGLISH -> listOf(
                    "Why do programmers prefer dark mode? Because light attracts bugs!",
                    "I told my phone a joke about batteries... it got really charged up.",
                    "Why did the math book look sad? Because it had too many problems."
                )
            }
            return SkillResult(jokes[Random.nextInt(jokes.size)])
        }
        return null
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val kind = args["kind"]?.jsonPrimitive?.content?.lowercase() ?: "joke"
        val detail = args["detail"]?.jsonPrimitive?.content?.trim().orEmpty()
        return when (kind) {
            "joke" -> SkillResult(
                spokenReply = "Here comes a joke!",
                dataForAi = mapOf("kind" to "joke", "instruction" to "Tell one short, clean, genuinely funny joke in the active language.")
            )
            "story" -> SkillResult(
                spokenReply = "Once upon a time...",
                dataForAi = mapOf("kind" to "story", "topic" to detail, "instruction" to "Tell an engaging short story (around 120–180 words) with a neat ending.")
            )
            "game" -> SkillResult(
                spokenReply = "Let's play!",
                dataForAi = mapOf(
                    "kind" to "game",
                    "game" to detail.ifBlank { "riddle" },
                    "instruction" to "Start an interactive chat game (riddle, trivia, 20 questions, or word chain). Give only the first prompt/turn and wait for the user's answer."
                )
            )
            else -> SkillResult(
                spokenReply = "Finding mood-matched music ideas...",
                dataForAi = mapOf(
                    "kind" to "mood_music",
                    "mood" to detail.ifBlank { "chill" },
                    "instruction" to "Suggest 5 songs/playlist styles (including Indian & international picks) matching this mood. Mention the user can ask Jarvis to open Spotify or YouTube Music."
                )
            )
        }
    }
}
