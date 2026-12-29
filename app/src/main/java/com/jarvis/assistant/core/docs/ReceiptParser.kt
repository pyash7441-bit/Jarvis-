package com.jarvis.assistant.core.docs

import org.json.JSONObject

data class ParsedReceipt(
    val amount: Double,
    val category: String,
    val note: String
)

/**
 * Safely extracts expense fields from Gemini's receipt JSON response.
 */
object ReceiptParser {
    fun parse(rawResponse: String): Result<ParsedReceipt> = runCatching {
        val cleaned = rawResponse
            .replace("```json", "", ignoreCase = true)
            .replace("```", "")
            .trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        require(start >= 0 && end > start) { "No valid JSON object found in receipt output." }
        val json = JSONObject(cleaned.substring(start, end + 1))
        val amount = json.optDouble("amount", Double.NaN)
        require(!amount.isNaN() && amount > 0.0) { "Could not read a valid total amount on the receipt." }
        val category = json.optString("category", "general").lowercase().ifBlank { "general" }
        val note = json.optString("note", "Scanned receipt").trim().ifBlank { "Scanned receipt" }
        ParsedReceipt(amount = amount, category = category, note = note)
    }
}
