package com.jarvis.assistant.skills

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.core.language.AppLanguage
import com.jarvis.assistant.core.network.HttpClient
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive
import org.json.JSONObject
import java.text.DecimalFormat

/**
 * Live currency conversion using Frankfurter (free ECB exchange rates, zero API key).
 * NEVER guesses exchange rates from AI memory!
 */
class CurrencySkill : JarvisSkill {

    override val id: String = "currency"
    override val toolName: String = "convert_currency"
    override val description: String =
        "Convert currency using live exchange rates from Frankfurter (e.g. USD to INR, EUR to INR, GBP to USD)."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "amount" to Schema.number(description = "Amount to convert."),
                "from_currency" to Schema.string(description = "3-letter ISO currency code like USD, INR, EUR, GBP."),
                "to_currency" to Schema.string(description = "Target 3-letter ISO currency code.")
            )
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val match = Regex("(?:convert\\s+)?(\\d+(?:\\.\\d+)?)\\s*([a-zA-Z]{3}|\\$|₹|€|£)\\s+(?:to|in|into)\\s+([a-zA-Z]{3}|\\$|₹|€|£)", RegexOption.IGNORE_CASE)
            .find(text.trim()) ?: return null

        val amount = match.groupValues[1].toDoubleOrNull() ?: return null
        val from = normalizeCurrency(match.groupValues[2]) ?: return null
        val to = normalizeCurrency(match.groupValues[3]) ?: return null
        return convertLive(amount, from, to, context.currentLanguage)
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val amount = args["amount"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: 1.0
        val from = normalizeCurrency(args["from_currency"]?.jsonPrimitive?.content.orEmpty())
        val to = normalizeCurrency(args["to_currency"]?.jsonPrimitive?.content.orEmpty())
        if (from == null || to == null) {
            return SkillResult("Please use 3-letter currency codes like USD, INR, EUR, or GBP.")
        }
        return convertLive(amount, from, to, context.currentLanguage)
    }

    private suspend fun convertLive(
        amount: Double,
        from: String,
        to: String,
        language: AppLanguage
    ): SkillResult {
        if (from == to) {
            return SkillResult("$amount $from = $amount $to")
        }
        val url = "https://api.frankfurter.app/latest?amount=$amount&from=$from&to=$to"
        val body = HttpClient.get(url).getOrElse {
            val reply = when (language) {
                AppLanguage.ENGLISH -> "Couldn't fetch live exchange rates from Frankfurter right now. Check your internet."
                AppLanguage.HINDI -> "अभी लाइव मुद्रा दरें नहीं मिल सकीं। इंटरनेट जांचें।"
                AppLanguage.MARATHI -> "सध्या लाईव्ह चलन दर मिळू शकले नाहीत. इंटरनेट तपासा."
            }
            return SkillResult(reply, mapOf("status" to "error", "message" to reply))
        }

        val json = JSONObject(body)
        val rates = json.optJSONObject("rates")
        val converted = rates?.optDouble(to)
        val date = json.optString("date", "latest")
        if (converted == null || converted.isNaN()) {
            return SkillResult("Live rate for $from to $to is not available from Frankfurter.")
        }

        val fmt = DecimalFormat("#,##0.00")
        val reply = "${fmt.format(amount)} $from = ${fmt.format(converted)} $to (Frankfurter ECB rate, $date)"
        return SkillResult(
            spokenReply = reply,
            dataForAi = mapOf("status" to "success", "source" to "Frankfurter ($date)", "result" to reply)
        )
    }

    private fun normalizeCurrency(raw: String): String? = when (raw.trim().uppercase()) {
        "$", "USD" -> "USD"
        "₹", "INR", "RS" -> "INR"
        "€", "EUR" -> "EUR"
        "£", "GBP" -> "GBP"
        "JPY", "AUD", "CAD", "CHF", "CNY", "SGD", "NZD", "HKD", "KRW", "THB", "MYR", "ZAR", "BRL", "MXN" ->
            raw.trim().uppercase()
        else -> null
    }
}
