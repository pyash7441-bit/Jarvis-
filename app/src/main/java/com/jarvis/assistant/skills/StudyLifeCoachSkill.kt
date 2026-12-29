package com.jarvis.assistant.skills

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.data.local.dao.NoteDao
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive

/**
 * Provides structured context to Gemini for Phase 4 Study, Work & Daily Life coaching modes:
 * - Quiz mode
 * - Flashcards from your saved local notes
 * - Interview practice
 * - Coding helper
 * - Language practice partner
 * - Step-by-step recipes
 * - Trip planner
 */
class StudyLifeCoachSkill(
    private val noteDao: NoteDao
) : JarvisSkill {

    override val id: String = "study_life_coach"
    override val toolName: String = "study_life_coach"
    override val description: String =
        "Activate a structured study or life helper mode: quiz, flashcards from notes, interview practice, coding helper, language practice partner, step-by-step recipe, or trip planner."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "mode" to Schema.enumeration(
                    values = listOf(
                        "quiz",
                        "flashcards_from_notes",
                        "interview",
                        "coding",
                        "language_practice",
                        "recipe",
                        "trip_planner"
                    ),
                    description = "Coaching or planning mode to activate."
                ),
                "topic" to Schema.string(description = "Topic, dish, destination, programming language, or role.")
            ),
            optionalParameters = listOf("topic")
        )
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val mode = args["mode"]?.jsonPrimitive?.content?.lowercase() ?: "quiz"
        val topic = args["topic"]?.jsonPrimitive?.content?.trim().orEmpty()

        return when (mode) {
            "flashcards_from_notes" -> {
                val notes = if (topic.isNotBlank()) noteDao.search(topic) else noteDao.getRecent()
                if (notes.isEmpty()) {
                    return SkillResult(
                        spokenReply = "No matching notes found on your phone to create flashcards from.",
                        dataForAi = mapOf("status" to "empty", "instruction" to "Tell the user to save study notes first.")
                    )
                }
                val combined = notes.take(5).joinToString("\n\n") { "Title: ${it.title}\n${it.content.take(400)}" }
                SkillResult(
                    spokenReply = "Creating flashcards from your notes...",
                    dataForAi = mapOf(
                        "mode" to "flashcards_from_notes",
                        "notes" to combined,
                        "instruction" to "Generate 5 clear Q/A flashcards strictly from the user's saved notes. Remember to label Question and Answer clearly."
                    )
                )
            }
            "quiz" -> SkillResult(
                spokenReply = "Starting quiz mode.",
                dataForAi = mapOf(
                    "mode" to "quiz",
                    "topic" to topic.ifBlank { "general knowledge" },
                    "instruction" to "Ask one multiple-choice question at a time on this topic and wait for the user's answer before revealing the solution."
                )
            )
            "interview" -> SkillResult(
                spokenReply = "Starting interview practice.",
                dataForAi = mapOf(
                    "mode" to "interview",
                    "topic" to topic.ifBlank { "software engineering" },
                    "instruction" to "Act as a friendly interviewer. Ask one realistic interview question at a time, give short constructive feedback after each answer."
                )
            )
            "coding" -> SkillResult(
                spokenReply = "Coding helper ready.",
                dataForAi = mapOf(
                    "mode" to "coding",
                    "topic" to topic,
                    "instruction" to "Explain clearly for a beginner, show clean commented code, and explain what each important line does."
                )
            )
            "language_practice" -> SkillResult(
                spokenReply = "Language practice mode ready.",
                dataForAi = mapOf(
                    "mode" to "language_practice",
                    "topic" to topic.ifBlank { "daily conversation" },
                    "instruction" to "Act as a patient conversation partner. Reply naturally, gently correct any grammar mistakes, and ask a follow-up question."
                )
            )
            "recipe" -> SkillResult(
                spokenReply = "Fetching recipe steps.",
                dataForAi = mapOf(
                    "mode" to "recipe",
                    "topic" to topic,
                    "instruction" to "Give ingredients first, then numbered step-by-step cooking instructions with approximate times."
                )
            )
            "trip_planner" -> SkillResult(
                spokenReply = "Planning your trip.",
                dataForAi = mapOf(
                    "mode" to "trip_planner",
                    "topic" to topic,
                    "instruction" to "Create a realistic day-by-day itinerary with estimated times, travel tips, and suggest adding packing items to the packing checklist."
                )
            )
            else -> SkillResult("Ready to help with $topic.")
        }
    }
}
