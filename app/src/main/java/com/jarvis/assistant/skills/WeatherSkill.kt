package com.jarvis.assistant.skills

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.core.language.AppLanguage
import com.jarvis.assistant.core.network.HttpClient
import com.jarvis.assistant.data.local.dao.MemoryDao
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive
import org.json.JSONObject
import java.net.URLEncoder
import kotlin.math.roundToInt

/**
 * Fetches live weather from Open-Meteo (100% free, zero API key required).
 * Never relies on AI memory for live weather facts!
 */
class WeatherSkill(
    private val memoryDao: MemoryDao
) : JarvisSkill {

    override val id: String = "weather"
    override val toolName: String = "get_live_weather"
    override val description: String =
        "Get real live current and today/tomorrow weather from Open-Meteo for any city (defaults to the user's saved City memory or Mumbai)."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "city" to Schema.string(
                    description = "City name to check weather for (e.g. Pune, Mumbai, Delhi, Nagpur). Leave blank to use saved City."
                )
            ),
            optionalParameters = listOf("city")
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val lower = text.trim().lowercase()
        val mentionsWeather = listOf(
            "weather", "temperature", "forecast", "rain today",
            "मौसम", "तापमान", "हवामान"
        ).any { lower.contains(it) }
        if (!mentionsWeather) return null

        val cityMatch = Regex("(?:in|at|for|of)\\s+([a-zA-Z\\s]{2,30})", RegexOption.IGNORE_CASE)
            .find(lower)?.groupValues?.getOrNull(1)?.trim()
            ?.removeSuffix("today")?.removeSuffix("tomorrow")?.trim()
            ?.takeIf { it.isNotEmpty() && it !in setOf("today", "tomorrow", "now") }

        return fetchWeather(cityMatch, context)
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val city = args["city"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }
        return fetchWeather(city, context)
    }

    suspend fun fetchWeather(requestedCity: String?, context: SkillContext): SkillResult {
        val city = requestedCity?.takeIf { it.isNotBlank() }
            ?: memoryDao.getAllMemories().firstOrNull {
                it.label.equals("city", ignoreCase = true) ||
                    it.label.equals("location", ignoreCase = true)
            }?.value?.takeIf { it.isNotBlank() }
            ?: "Mumbai"

        val encodedCity = URLEncoder.encode(city, "UTF-8")
        val geoUrl = "https://geocoding-api.open-meteo.com/v1/search?name=$encodedCity&count=1&language=en&format=json"
        val geoResp = HttpClient.get(geoUrl).getOrElse {
            return offlineError(context.currentLanguage, "Could not fetch live weather right now. Check your internet connection.")
        }

        val geoJson = JSONObject(geoResp)
        val results = geoJson.optJSONArray("results")
        if (results == null || results.length() == 0) {
            return offlineError(context.currentLanguage, "I couldn't find the city \"$city\" on Open-Meteo.")
        }

        val first = results.getJSONObject(0)
        val resolvedName = first.optString("name", city)
        val lat = first.getDouble("latitude")
        val lon = first.getDouble("longitude")

        val forecastUrl =
            "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m" +
                "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
                "&timezone=auto&forecast_days=2"

        val forecastResp = HttpClient.get(forecastUrl).getOrElse {
            return offlineError(context.currentLanguage, "Could not load the weather forecast from Open-Meteo.")
        }

        val json = JSONObject(forecastResp)
        val current = json.getJSONObject("current")
        val temp = current.optDouble("temperature_2m").roundToInt()
        val feelsLike = current.optDouble("apparent_temperature").roundToInt()
        val humidity = current.optInt("relative_humidity_2m")
        val wind = current.optDouble("wind_speed_10m").roundToInt()
        val condition = weatherCodeLabel(current.optInt("weather_code"))

        val daily = json.getJSONObject("daily")
        val maxToday = daily.getJSONArray("temperature_2m_max").optDouble(0).roundToInt()
        val minToday = daily.getJSONArray("temperature_2m_min").optDouble(0).roundToInt()
        val rainChance = daily.optJSONArray("precipitation_probability_max")?.optInt(0) ?: 0
        val maxTomorrow = daily.getJSONArray("temperature_2m_max").optDouble(1).roundToInt()
        val minTomorrow = daily.getJSONArray("temperature_2m_min").optDouble(1).roundToInt()

        val reply = when (context.currentLanguage) {
            AppLanguage.ENGLISH ->
                "Weather in $resolvedName (Open-Meteo): $temp°C, $condition (feels like $feelsLike°C). " +
                    "Humidity $humidity%, wind $wind km/h. Today: $minToday°C–$maxToday°C, rain chance $rainChance%. " +
                    "Tomorrow: $minTomorrow°C–$maxTomorrow°C."
            AppLanguage.HINDI ->
                "$resolvedName का लाइव मौसम (Open-Meteo): अभी $temp°C है (महसूस $feelsLike°C), नमी $humidity%, हवा $wind किमी/घंटा। " +
                    "आज: $minToday°C से $maxToday°C, बारिश की संभावना $rainChance%।"
            AppLanguage.MARATHI ->
                "$resolvedName चे लाईव्ह हवामान (Open-Meteo): सध्या $temp°C आहे (जाणवणारे $feelsLike°C), आर्द्रता $humidity%, वारा $wind किमी/तास. " +
                    "आज: $minToday°C ते $maxToday°C, पावसाची शक्यता $rainChance%."
        }

        return SkillResult(
            spokenReply = reply,
            dataForAi = mapOf(
                "status" to "success",
                "source" to "Open-Meteo",
                "city" to resolvedName,
                "temp_c" to temp.toString(),
                "condition" to condition,
                "rain_chance_percent" to rainChance.toString(),
                "summary" to reply
            )
        )
    }

    private fun weatherCodeLabel(code: Int): String = when (code) {
        0 -> "clear sky"
        1, 2 -> "partly cloudy"
        3 -> "overcast"
        45, 48 -> "foggy"
        51, 53, 55 -> "light drizzle"
        61, 63, 65 -> "rain"
        71, 73, 75 -> "snow"
        80, 81, 82 -> "rain showers"
        95, 96, 99 -> "thunderstorm"
        else -> "moderate conditions"
    }

    private fun offlineError(language: AppLanguage, englishMsg: String): SkillResult {
        val reply = when (language) {
            AppLanguage.ENGLISH -> englishMsg
            AppLanguage.HINDI -> "अभी लाइव मौसम नहीं मिल सका। इंटरनेट कनेक्शन जांचें।"
            AppLanguage.MARATHI -> "सध्या लाईव्ह हवामान मिळू शकले नाही. इंटरनेट तपासा."
        }
        return SkillResult(reply, mapOf("status" to "error", "message" to reply))
    }
}
