package com.jarvis.assistant.core.location

import android.content.Context
import com.jarvis.assistant.data.preferences.SettingsDataStore
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class LocationReminder(
    val id: String,
    val title: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Double = 300.0
)

/**
 * Lightweight location reminders persisted as JSON in DataStore (no Room migration needed!).
 * HONESTY NOTE: Continuous background geofencing requires Play Services + ACCESS_BACKGROUND_LOCATION
 * (heavily restricted on Google Play). Jarvis performs safe on-open / on-demand proximity checks.
 */
object LocationReminderHelper {

    fun parseList(json: String): List<LocationReminder> {
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                LocationReminder(
                    id = obj.optString("id", System.currentTimeMillis().toString()),
                    title = obj.optString("title"),
                    latitude = obj.optDouble("lat"),
                    longitude = obj.optDouble("lon"),
                    radiusMeters = obj.optDouble("radius", 300.0)
                ).takeIf { it.title.isNotBlank() }
            }
        }.getOrDefault(emptyList())
    }

    fun encodeList(list: List<LocationReminder>): String {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("lat", item.latitude)
                    put("lon", item.longitude)
                    put("radius", item.radiusMeters)
                }
            )
        }
        return arr.toString()
    }

    suspend fun findNearby(context: Context, settingsStore: SettingsDataStore): List<Pair<LocationReminder, Int>> {
        val loc = ParkingLocationHelper.getBestLastKnownLocation(context) ?: return emptyList()
        val list = parseList(settingsStore.settings.first().locationRemindersJson)
        return list.mapNotNull { r ->
            val dist = distanceMeters(loc.first, loc.second, r.latitude, r.longitude).toInt()
            if (dist <= r.radiusMeters) r to dist else null
        }
    }

    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val earthRadius = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return earthRadius * c
    }
}
