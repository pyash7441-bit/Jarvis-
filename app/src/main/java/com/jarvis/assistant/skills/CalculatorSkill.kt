package com.jarvis.assistant.skills

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.core.language.AppLanguage
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive
import java.text.DecimalFormat
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Safe offline calculator using a recursive-descent parser (no eval, zero AI errors).
 * Supports +, -, *, /, %, ^, parentheses, decimals, and sqrt(...).
 */
class CalculatorSkill : JarvisSkill {

    override val id: String = "calculator"
    override val toolName: String = "calculate_math"
    override val description: String =
        "Evaluate an exact mathematical expression locally (supports +, -, *, /, %, ^, parentheses, sqrt)."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "expression" to Schema.string(description = "Math expression like '25 * 4 + 10' or 'sqrt(144)'.")
            )
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val cleaned = text.trim()
            .replace(Regex("^(?:calculate|compute|what is|what's|solve|evaluate)\\s+", RegexOption.IGNORE_CASE), "")
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace(Regex("\\s+plus\\s+", RegexOption.IGNORE_CASE), "+")
            .replace(Regex("\\s+minus\\s+", RegexOption.IGNORE_CASE), "-")
            .replace(Regex("\\s+(?:times|multiplied by)\\s+", RegexOption.IGNORE_CASE), "*")
            .replace(Regex("\\s+divided by\\s+", RegexOption.IGNORE_CASE), "/")
            .replace("?", "")
            .trim()

        // Must contain digits AND an operator or sqrt so normal sentences go to AI
        val hasOperator = Regex("[+\\-*/%^]|sqrt\\(").containsMatchIn(cleaned)
        val validChars = Regex("^[0-9.+\\-*/%^()\\ssqrt]+$", RegexOption.IGNORE_CASE).matches(cleaned)
        if (!hasOperator || !validChars) return null

        return evaluateAndReply(cleaned, context.currentLanguage)
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val expr = args["expression"]?.jsonPrimitive?.content.orEmpty().trim()
        return evaluateAndReply(expr, context.currentLanguage)
            ?: SkillResult("I couldn't evaluate \"$expr\".")
    }

    private fun evaluateAndReply(expr: String, language: AppLanguage): SkillResult? {
        return try {
            val value = ExpressionParser(expr).parse()
            if (value.isNaN() || value.isInfinite()) {
                return SkillResult("Cannot divide by zero or compute that value.")
            }
            val formatted = DecimalFormat("#,##0.######").format(value)
            val reply = when (language) {
                AppLanguage.ENGLISH -> "$expr = $formatted"
                AppLanguage.HINDI -> "जवाब है $formatted"
                AppLanguage.MARATHI -> "उत्तर आहे $formatted"
            }
            SkillResult(
                spokenReply = reply,
                dataForAi = mapOf("status" to "success", "expression" to expr, "result" to formatted)
            )
        } catch (_: Exception) {
            null
        }
    }

    private class ExpressionParser(raw: String) {
        private val input = raw.replace(" ", "").lowercase()
        private var pos = 0

        fun parse(): Double {
            val result = parseExpression()
            if (pos != input.length) throw IllegalArgumentException("Unexpected character")
            return result
        }

        private fun parseExpression(): Double {
            var x = parseTerm()
            while (pos < input.length) {
                when (input[pos]) {
                    '+' -> { pos++; x += parseTerm() }
                    '-' -> { pos++; x -= parseTerm() }
                    else -> return x
                }
            }
            return x
        }

        private fun parseTerm(): Double {
            var x = parsePower()
            while (pos < input.length) {
                when (input[pos]) {
                    '*' -> { pos++; x *= parsePower() }
                    '/' -> { pos++; x /= parsePower() }
                    '%' -> { pos++; x %= parsePower() }
                    else -> return x
                }
            }
            return x
        }

        private fun parsePower(): Double {
            var x = parseFactor()
            if (pos < input.length && input[pos] == '^') {
                pos++
                x = x.pow(parsePower())
            }
            return x
        }

        private fun parseFactor(): Double {
            if (pos < input.length && input[pos] == '+') { pos++; return parseFactor() }
            if (pos < input.length && input[pos] == '-') { pos++; return -parseFactor() }

            if (input.startsWith("sqrt(", pos)) {
                pos += 5
                val value = parseExpression()
                if (pos >= input.length || input[pos] != ')') throw IllegalArgumentException("Missing ')'")
                pos++
                return sqrt(value)
            }

            if (pos < input.length && input[pos] == '(') {
                pos++
                val x = parseExpression()
                if (pos >= input.length || input[pos] != ')') throw IllegalArgumentException("Missing ')'")
                pos++
                return x
            }

            val start = pos
            while (pos < input.length && (input[pos].isDigit() || input[pos] == '.')) pos++
            if (start == pos) throw IllegalArgumentException("Number expected")
            return input.substring(start, pos).toDouble()
        }
    }
}
