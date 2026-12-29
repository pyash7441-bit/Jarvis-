package com.jarvis.assistant.core.security

import org.json.JSONArray
import org.json.JSONObject

data class PrivateNote(
    val id: String,
    val title: String,
    val content: String,
    val updatedAt: Long
)

/**
 * Local-only Locked Private Notes helper.
 * SECURITY FIX: Encrypts notes at rest using Android Keystore AES-256-GCM before saving in DataStore.
 * Privacy rule: Private notes are NEVER sent to Gemini or exported in JSON backups.
 */
object PrivateNotesHelper {

    fun parse(storedValue: String): List<PrivateNote> {
        if (storedValue.isBlank() || storedValue == "[]") return emptyList()
        return runCatching {
            val json = EncryptedVaultCrypto.decrypt(storedValue)
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val content = o.optString("content").trim()
                if (content.isBlank()) null
                else PrivateNote(
                    id = o.optString("id", System.currentTimeMillis().toString()),
                    title = o.optString("title", "Private Note"),
                    content = content,
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    fun encode(list: List<PrivateNote>): String {
        val arr = JSONArray()
        list.forEach { n ->
            arr.put(
                JSONObject().apply {
                    put("id", n.id)
                    put("title", n.title)
                    put("content", n.content)
                    put("updatedAt", n.updatedAt)
                }
            )
        }
        val plain = arr.toString()
        return runCatching { EncryptedVaultCrypto.encrypt(plain) }.getOrElse {
            throw SecurityException("Could not encrypt private notes securely.", it)
        }
    }
}
