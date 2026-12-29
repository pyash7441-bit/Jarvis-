package com.jarvis.assistant.skills

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.data.local.dao.ExpenseDao
import com.jarvis.assistant.data.local.entity.ExpenseEntity
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.util.Calendar
import java.util.Locale

/**
 * Voice & chat expense tracker stored locally in Room.
 */
class ExpenseTrackerSkill(
    private val expenseDao: ExpenseDao
) : JarvisSkill {

    override val id: String = "expenses"
    override val toolName: String = "track_expense"
    override val description: String =
        "Log an expense by amount and category/note, or check total spending for today or this month."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "action" to Schema.enumeration(
                    values = listOf("add", "today", "month"),
                    description = "Use 'add' to log spending, or 'today'/'month' for totals."
                ),
                "amount" to Schema.double(description = "Amount spent (for 'add')."),
                "category" to Schema.string(description = "Category like food, travel, shopping, bills, study."),
                "note" to Schema.string(description = "What the money was spent on.")
            ),
            optionalParameters = listOf("amount", "category", "note")
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val trimmed = text.trim()
        val spentRegex = Regex(
            """^(?:i )?(?:spent|paid|expense)\s+(?:rs\.?|₹|inr)?\s*(\d+(?:\.\d{1,2})?)\s*(?:rs\.?|rupees|inr)?\s*(?:on|for)?\s*(.*)$""",
            RegexOption.IGNORE_CASE
        )
        spentRegex.find(trimmed)?.let { match ->
            val amount = match.groupValues[1].toDoubleOrNull() ?: return null
            val detail = match.groupValues[2].trim().ifBlank { "general" }
            return addExpense(amount, guessCategory(detail), detail)
        }
        val lower = trimmed.lowercase()
        if (lower in listOf("today's expenses", "todays expenses", "today spending", "how much did i spend today")) {
            return summarize("today")
        }
        if (lower in listOf("monthly expenses", "this month expenses", "total expenses", "my expenses")) {
            return summarize("month")
        }
        return null
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val action = args["action"]?.jsonPrimitive?.content?.lowercase() ?: "month"
        return when (action) {
            "add" -> {
                val amount = args["amount"]?.jsonPrimitive?.doubleOrNull
                    ?: return SkillResult("Please tell me the amount you spent.")
                val note = args["note"]?.jsonPrimitive?.content?.trim().orEmpty()
                val category = args["category"]?.jsonPrimitive?.content?.trim().orEmpty()
                    .ifBlank { guessCategory(note) }
                addExpense(amount, category, note)
            }
            "today" -> summarize("today")
            else -> summarize("month")
        }
    }

    private suspend fun addExpense(amount: Double, category: String, note: String): SkillResult {
        expenseDao.insert(
            ExpenseEntity(
                amount = amount,
                currency = "INR",
                category = category.lowercase(),
                note = note
            )
        )
        val formatted = String.format(Locale.US, "%.2f", amount)
        val reply = if (note.isNotBlank()) {
            "Logged ₹$formatted under $category ($note)."
        } else {
            "Logged ₹$formatted under $category."
        }
        return SkillResult(spokenReply = reply, dataForAi = mapOf("status" to "logged", "amount" to formatted))
    }

    private suspend fun summarize(period: String): SkillResult {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        if (period == "month") {
            cal.set(Calendar.DAY_OF_MONTH, 1)
        }
        val sinceMs = cal.timeInMillis
        val list = expenseDao.getSince(sinceMs)
        val total = expenseDao.totalSince(sinceMs)
        val label = if (period == "today") "today" else "this month"
        if (list.isEmpty()) {
            return SkillResult("No expenses logged $label yet.")
        }
        val byCategory = list.groupBy { it.category }
            .mapValues { (_, items) -> items.sumOf { it.amount } }
            .entries.sortedByDescending { it.value }
            .take(5)
            .joinToString(", ") { "${it.key}: ₹${it.value.toInt()}" }
        val reply = "Total spent $label: ₹${String.format(Locale.US, "%.2f", total)} (${list.size} items).\nTop: $byCategory"
        return SkillResult(spokenReply = reply, dataForAi = mapOf("summary" to reply))
    }

    private fun guessCategory(detail: String): String {
        val d = detail.lowercase()
        return when {
            listOf("coffee", "tea", "chai", "lunch", "dinner", "food", "breakfast", "snack", "pizza", "burger").any { it in d } -> "food"
            listOf("uber", "ola", "bus", "train", "metro", "petrol", "fuel", "cab", "auto", "ticket").any { it in d } -> "travel"
            listOf("book", "course", "pen", "notebook", "exam", "fee", "tuition", "class").any { it in d } -> "study"
            listOf("bill", "rent", "electricity", "wifi", "recharge", "mobile").any { it in d } -> "bills"
            listOf("shirt", "shoes", "amazon", "flipkart", "grocery", "milk", "vegetables").any { it in d } -> "shopping"
            else -> "general"
        }
    }
}
