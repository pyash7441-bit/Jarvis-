package com.jarvis.assistant.skills

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.data.local.dao.NoteDao
import com.jarvis.assistant.data.local.entity.NoteEntity
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive

/**
 * Save, list, and search personal study/work notes locally in Room.
 */
class NotesSkill(
    private val noteDao: NoteDao
) : JarvisSkill {

    override val id: String = "notes"
    override val toolName: String = "manage_notes"
    override val description: String =
        "Save a new note, list recent notes, or search saved notes stored locally on the phone."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "action" to Schema.enumeration(
                    values = listOf("save", "list", "search"),
                    description = "Whether to save a note, list recent notes, or search notes."
                ),
                "title" to Schema.string(description = "Short title for the note (optional)."),
                "content" to Schema.string(description = "Note text to save or keyword to search."),
                "category" to Schema.string(description = "Optional category such as study, work, personal.")
            ),
            optionalParameters = listOf("title", "content", "category")
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val lower = text.trim().lowercase()
        // Save patterns: "take a note ...", "save note ...", "नोट लिखो ..."
        val saveRegex = Regex(
            """^(?:take a note|save (?:a )?note|add (?:a )?note|note down|नोट लिखो|नोट सेव्ह करा|नोट सेव करो)[:\s]+(.+)$""",
            RegexOption.IGNORE_CASE
        )
        saveRegex.find(text.trim())?.let { match ->
            val body = match.groupValues[1].trim()
            if (body.isNotBlank()) {
                return saveNote(title = body.take(36), content = body, category = "general")
            }
        }
        if (lower in listOf("show notes", "my notes", "list notes", "read my notes", "माझ्या नोट्स", "मेरे नोट्स")) {
            return listNotes()
        }
        return null
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val action = args["action"]?.jsonPrimitive?.content?.lowercase() ?: "list"
        val title = args["title"]?.jsonPrimitive?.content?.trim().orEmpty()
        val content = args["content"]?.jsonPrimitive?.content?.trim().orEmpty()
        val category = args["category"]?.jsonPrimitive?.content?.trim().orEmpty().ifBlank { "general" }

        return when (action) {
            "save" -> {
                if (content.isBlank() && title.isBlank()) {
                    SkillResult("Tell me what you'd like to save in the note.")
                } else {
                    saveNote(
                        title = title.ifBlank { content.take(36) },
                        content = content.ifBlank { title },
                        category = category
                    )
                }
            }
            "search" -> searchNotes(content.ifBlank { title })
            else -> listNotes()
        }
    }

    private suspend fun saveNote(title: String, content: String, category: String): SkillResult {
        val now = System.currentTimeMillis()
        noteDao.insert(
            NoteEntity(
                title = title,
                content = content,
                category = category,
                createdAt = now,
                updatedAt = now
            )
        )
        val reply = "Saved note \"$title\"."
        return SkillResult(spokenReply = reply, dataForAi = mapOf("status" to "saved", "title" to title))
    }

    private suspend fun listNotes(): SkillResult {
        val notes = noteDao.getRecent()
        if (notes.isEmpty()) {
            return SkillResult("You don't have any notes yet. Say 'Take a note ...' to add one.")
        }
        val summary = notes.take(6).joinToString("\n") { "• ${it.title}: ${it.content.take(80)}" }
        val reply = "Your recent notes:\n$summary"
        return SkillResult(spokenReply = reply, dataForAi = mapOf("notes" to summary))
    }

    private suspend fun searchNotes(query: String): SkillResult {
        if (query.isBlank()) return listNotes()
        val matches = noteDao.search(query)
        if (matches.isEmpty()) {
            return SkillResult("I couldn't find any notes matching \"$query\".")
        }
        val summary = matches.take(5).joinToString("\n") { "• ${it.title}: ${it.content.take(90)}" }
        val reply = "Notes matching \"$query\":\n$summary"
        return SkillResult(spokenReply = reply, dataForAi = mapOf("matches" to summary))
    }
}
