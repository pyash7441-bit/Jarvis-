package com.jarvis.assistant.skills

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive
import java.text.DecimalFormat

/**
 * Exact offline unit converter (length, weight, temperature, volume, speed, data).
 * Zero internet or AI needed!
 */
class UnitConverterSkill : JarvisSkill {

    override val id: String = "unit_converter"
    override val toolName: String = "convert_units"
    override val description: String =
        "Convert common measurement units offline (km/miles/m/ft/cm/inches, kg/lb/g, C/F/K, L/gal/ml, GB/MB/KB, kmh/mph)."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "value" to Schema.number(description = "Numeric value to convert."),
                "from_unit" to Schema.string(description = "Source unit symbol (e.g. km, miles, kg, lb, c, f, l, gal, gb, mb)."),
                "to_unit" to Schema.string(description = "Target unit symbol.")
            )
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val match = Regex("(?:convert\\s+)?(-?\\d+(?:\\.\\d+)?)\\s*([a-zA-Z°/]+)\\s+(?:to|into|in)\\s+([a-zA-Z°/]+)", RegexOption.IGNORE_CASE)
            .find(text.trim()) ?: return null

        val value = match.groupValues[1].toDoubleOrNull() ?: return null
        val from = normalize(match.groupValues[2]) ?: return null
        val to = normalize(match.groupValues[3]) ?: return null
        val converted = convert(value, from, to) ?: return null
        return formatResult(value, from, converted, to)
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val value = args["value"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: 1.0
        val from = normalize(args["from_unit"]?.jsonPrimitive?.content.orEmpty())
        val to = normalize(args["to_unit"]?.jsonPrimitive?.content.orEmpty())
        if (from == null || to == null) {
            return SkillResult("Sorry, I don't recognize those units yet.")
        }
        val converted = convert(value, from, to)
            ?: return SkillResult("Cannot convert $from to $to.")
        return formatResult(value, from, converted, to)
    }

    private fun formatResult(value: Double, from: String, result: Double, to: String): SkillResult {
        val fmt = DecimalFormat("#,##0.####")
        val reply = "${fmt.format(value)} $from = ${fmt.format(result)} $to"
        return SkillResult(
            spokenReply = reply,
            dataForAi = mapOf("status" to "success", "result" to reply)
        )
    }

    private fun normalize(raw: String): String? = when (raw.lowercase().trim()) {
        "km", "kilometer", "kilometers", "kilometre", "kilometres" -> "km"
        "m", "meter", "meters", "metre", "metres" -> "m"
        "cm", "centimeter", "centimeters" -> "cm"
        "mm", "millimeter", "millimeters" -> "mm"
        "mi", "mile", "miles" -> "mi"
        "ft", "foot", "feet" -> "ft"
        "in", "inch", "inches" -> "in"
        "kg", "kilogram", "kilograms", "kilo", "kilos" -> "kg"
        "g", "gram", "grams" -> "g"
        "lb", "lbs", "pound", "pounds" -> "lb"
        "oz", "ounce", "ounces" -> "oz"
        "c", "°c", "celsius", "centigrade" -> "°C"
        "f", "°f", "fahrenheit" -> "°F"
        "k", "kelvin" -> "K"
        "l", "liter", "liters", "litre", "litres" -> "L"
        "ml", "milliliter", "milliliters" -> "mL"
        "gal", "gallon", "gallons" -> "gal"
        "kb" -> "KB"
        "mb" -> "MB"
        "gb" -> "GB"
        "tb" -> "TB"
        "kmh", "km/h", "kph" -> "km/h"
        "mph" -> "mph"
        else -> null
    }

    private fun convert(value: Double, from: String, to: String): Double? {
        if (from == to) return value

        // Temperature
        if (from in setOf("°C", "°F", "K") && to in setOf("°C", "°F", "K")) {
            val c = when (from) {
                "°C" -> value
                "°F" -> (value - 32.0) * 5.0 / 9.0
                else -> value - 273.15
            }
            return when (to) {
                "°C" -> c
                "°F" -> c * 9.0 / 5.0 + 32.0
                else -> c + 273.15
            }
        }

        // Factor tables (to base unit)
        val lengthToMeters = mapOf("km" to 1000.0, "m" to 1.0, "cm" to 0.01, "mm" to 0.001, "mi" to 1609.344, "ft" to 0.3048, "in" to 0.0254)
        convertByTable(value, from, to, lengthToMeters)?.let { return it }

        val weightToGrams = mapOf("kg" to 1000.0, "g" to 1.0, "lb" to 453.59237, "oz" to 28.349523125)
        convertByTable(value, from, to, weightToGrams)?.let { return it }

        val volumeToMl = mapOf("L" to 1000.0, "mL" to 1.0, "gal" to 3785.411784)
        convertByTable(value, from, to, volumeToMl)?.let { return it }

        val dataToKb = mapOf("KB" to 1.0, "MB" to 1024.0, "GB" to 1024.0 * 1024.0, "TB" to 1024.0 * 1024.0 * 1024.0)
        convertByTable(value, from, to, dataToKb)?.let { return it }

        val speedToKmh = mapOf("km/h" to 1.0, "mph" to 1.609344)
        convertByTable(value, from, to, speedToKmh)?.let { return it }

        return null
    }

    private fun convertByTable(value: Double, from: String, to: String, table: Map<String, Double>): Double? {
        val f = table[from] ?: return null
        val t = table[to] ?: return null
        return value * f / t
    }
}
