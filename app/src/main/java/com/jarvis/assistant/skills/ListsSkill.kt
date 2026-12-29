package com.jarvis.assistant.skills

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.data.local.dao.ListItemDao
import com.jarvis.assistant.data.local.entity.ListItemEntity
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive

/**
 * Manages To-Do, Shopping, and Packing checklists locally in Room.
 */
class ListsSkill(
    private val listItemDao: ListItemDao
) : JarvisSkill {

    override val id: String = "lists"
    override val toolName: String = "manage_checklist"
    override val description: String =
        "Add items to, view, or check off items on the user's to-do list, shopping list, or packing checklist."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "listType" to Schema.enumeration(
                    values = listOf("todo", "shopping", "packing"),
                    description = "Which list to use: 'todo', 'shopping', or 'packing'."
                ),
                "action" to Schema.enumeration(
                    values = listOf("add", "list", "done"),
                    description = "Add an item, view items, or mark an item done."
                ),
                "item" to Schema.string(description = "Item text to add or mark done (comma-separated allowed for multiple).")
            ),
            optionalParameters = listOf("item")
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val trimmed = text.trim()
        val addShopping = Regex("""^add (.+) to (?:my )?shopping list$""", RegexOption.IGNORE_CASE).find(trimmed)
        if (addShopping != null) {
            return addItems(ListItemEntity.TYPE_SHOPPING, addShopping.groupValues[1])
        }
        val addTodo = Regex("""^add (.+) to (?:my )?(?:to-?do|task) list$""", RegexOption.IGNORE_CASE).find(trimmed)
        if (addTodo != null) {
            return addItems(ListItemEntity.TYPE_TODO, addTodo.groupValues[1])
        }
        val addPacking = Regex("""^add (.+) to (?:my )?packing (?:list|checklist)$""", RegexOption.IGNORE_CASE).find(trimmed)
        if (addPacking != null) {
            return addItems(ListItemEntity.TYPE_PACKING, addPacking.groupValues[1])
        }
        return when (trimmed.lowercase()) {
            "show shopping list", "my shopping list", "shopping list" -> listItems(ListItemEntity.TYPE_SHOPPING)
            "show todo list", "show to-do list", "my tasks", "to-do list", "todo list" -> listItems(ListItemEntity.TYPE_TODO)
            "show packing list", "packing checklist", "my packing list" -> listItems(ListItemEntity.TYPE_PACKING)
            else -> null
        }
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val listType = args["listType"]?.jsonPrimitive?.content?.lowercase()
            ?.takeIf { it in listOf("todo", "shopping", "packing") }
            ?: ListItemEntity.TYPE_TODO
        val action = args["action"]?.jsonPrimitive?.content?.lowercase() ?: "list"
        val itemText = args["item"]?.jsonPrimitive?.content?.trim().orEmpty()

        return when (action) {
            "add" -> addItems(listType, itemText)
            "done" -> markDone(listType, itemText)
            else -> listItems(listType)
        }
    }

    private suspend fun addItems(listType: String, raw: String): SkillResult {
        val items = raw.split(",").map { it.trim() }.filter { it.isNotBlank() }
        if (items.isEmpty()) return SkillResult("What should I add to your $listType list?")
        items.forEach { text ->
            listItemDao.insert(ListItemEntity(listType = listType, text = text))
        }
        val label = displayName(listType)
        val reply = "Added ${items.joinToString(", ")} to your $label."
        return SkillResult(spokenReply = reply, dataForAi = mapOf("status" to "added", "list" to label))
    }

    private suspend fun markDone(listType: String, raw: String): SkillResult {
        if (raw.isBlank()) return SkillResult("Which item should I mark done?")
        val items = listItemDao.getByType(listType)
        val match = items.firstOrNull { !it.isDone && it.text.contains(raw, ignoreCase = true) }
            ?: return SkillResult("I didn't find an unchecked item matching \"$raw\" in your ${displayName(listType)}.")
        listItemDao.setDone(match.id, true)
        return SkillResult("Marked \"${match.text}\" as done.")
    }

    private suspend fun listItems(listType: String): SkillResult {
        val items = listItemDao.getByType(listType)
        val label = displayName(listType)
        if (items.isEmpty()) {
            return SkillResult("Your $label is empty.")
        }
        val text = items.take(12).joinToString("\n") { item ->
            val mark = if (item.isDone) "✓" else "○"
            "$mark ${item.text}"
        }
        val reply = "Your $label:\n$text"
        return SkillResult(spokenReply = reply, dataForAi = mapOf("items" to text))
    }

    private fun displayName(type: String): String = when (type) {
        ListItemEntity.TYPE_SHOPPING -> "shopping list"
        ListItemEntity.TYPE_PACKING -> "packing checklist"
        else -> "to-do list"
    }
}
