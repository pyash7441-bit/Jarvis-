package com.jarvis.assistant.core.safety

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.jarvis.assistant.core.location.ParkingLocationHelper
import org.json.JSONArray
import org.json.JSONObject

data class EmergencyContact(
    val id: String,
    val name: String,
    val phone: String
)

/**
 * SOS & Emergency Contact helper.
 * SAFETY & PLAY STORE NOTE:
 * - Always triggered AFTER a 5-second cancelable countdown in the UI!
 * - Uses Play-safe ACTION_SENDTO (smsto:) and ACTION_DIAL so zero restricted SEND_SMS / CALL_PHONE
 *   permissions are required (user sees pre-filled GPS SOS SMS ready to send immediately).
 */
object SosEmergencyHelper {

    fun parseContacts(json: String): List<EmergencyContact> {
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val name = o.optString("name").trim()
                val phone = o.optString("phone").trim()
                if (name.isBlank() || phone.isBlank()) null
                else EmergencyContact(o.optString("id", "$i"), name, phone)
            }
        }.getOrDefault(emptyList())
    }

    fun encodeContacts(list: List<EmergencyContact>): String {
        val arr = JSONArray()
        list.forEach { c ->
            arr.put(
                JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("phone", c.phone)
                }
            )
        }
        return arr.toString()
    }

    fun buildSosMessage(context: Context): String {
        val gps = ParkingLocationHelper.getBestLastKnownLocation(context)
        return if (gps != null) {
            "SOS! I need help urgently. My current location: https://maps.google.com/?q=${gps.first},${gps.second}"
        } else {
            "SOS! I need help urgently. (GPS location unavailable right now — please call me.)"
        }
    }

    fun openSosSms(context: Context, contacts: List<EmergencyContact>): Boolean {
        if (contacts.isEmpty()) return false
        val recipients = contacts.joinToString(";") { it.phone.replace(Regex("[\\s-]"), "") }
        val message = buildSosMessage(context)
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$recipients")).apply {
            putExtra("sms_body", message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openEmergencyDialer(context: Context, phoneNumber: String): Boolean {
        val clean = phoneNumber.trim()
        if (clean.isBlank()) return false
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
