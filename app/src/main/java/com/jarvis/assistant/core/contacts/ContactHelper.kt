package com.jarvis.assistant.core.contacts

import android.Manifest
import android.content.Context
import android.provider.ContactsContract
import com.jarvis.assistant.core.permissions.PermissionHelper

data class LocalContactMatch(
    val displayName: String,
    val phoneNumber: String? = null,
    val email: String? = null
)

/**
 * Looks up contacts STRICTLY locally on the device.
 * Privacy guarantee: contact names, phone numbers, and emails are NEVER sent to Gemini.
 */
object ContactHelper {

    fun hasContactsPermission(context: Context): Boolean {
        return PermissionHelper.hasPermission(context, Manifest.permission.READ_CONTACTS)
    }

    /**
     * Checks if input looks like a raw phone number (e.g. "+91 98765 43210").
     */
    fun extractPhoneNumberOrNull(raw: String): String? {
        val cleaned = raw.replace(Regex("[\\s()-]"), "")
        return if (cleaned.matches(Regex("^\\+?\\d{7,15}$"))) cleaned else null
    }

    /**
     * Checks if input looks like an email address.
     */
    fun extractEmailOrNull(raw: String): String? {
        val match = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}").find(raw)
        return match?.value
    }

    fun findPhoneByName(context: Context, query: String): LocalContactMatch? {
        if (!hasContactsPermission(context)) return null
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return null

        val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
        val selectionArgs = arrayOf("%$trimmed%")

        return try {
            context.contentResolver.query(
                uri,
                projection,
                selection,
                selectionArgs,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                var bestExact: LocalContactMatch? = null
                var firstPartial: LocalContactMatch? = null
                val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameIdx).orEmpty()
                    val num = cursor.getString(numIdx).orEmpty()
                    val match = LocalContactMatch(displayName = name, phoneNumber = num)
                    if (name.equals(trimmed, ignoreCase = true)) {
                        bestExact = match
                        break
                    }
                    if (firstPartial == null) firstPartial = match
                }
                bestExact ?: firstPartial
            }
        } catch (_: Exception) {
            null
        }
    }

    fun findEmailByName(context: Context, query: String): LocalContactMatch? {
        if (!hasContactsPermission(context)) return null
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return null

        val uri = ContactsContract.CommonDataKinds.Email.CONTENT_URI
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Email.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Email.ADDRESS
        )
        val selection = "${ContactsContract.CommonDataKinds.Email.DISPLAY_NAME} LIKE ?"
        val selectionArgs = arrayOf("%$trimmed%")

        return try {
            context.contentResolver.query(
                uri,
                projection,
                selection,
                selectionArgs,
                "${ContactsContract.CommonDataKinds.Email.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val name = cursor.getString(
                        cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Email.DISPLAY_NAME)
                    ).orEmpty()
                    val email = cursor.getString(
                        cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Email.ADDRESS)
                    ).orEmpty()
                    LocalContactMatch(displayName = name, email = email)
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Reverse-looks up a caller's display name locally by phone number using PhoneLookup.
     * Never sends numbers or names off the phone.
     */
    fun findDisplayNameByPhone(context: Context, phoneNumber: String): String? {
        if (!hasContactsPermission(context)) return null
        val cleaned = phoneNumber.trim()
        if (cleaned.isEmpty()) return null
        val lookupUri = android.net.Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            android.net.Uri.encode(cleaned)
        )
        return try {
            context.contentResolver.query(
                lookupUri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(
                        cursor.getColumnIndexOrThrow(ContactsContract.PhoneLookup.DISPLAY_NAME)
                    )?.takeIf { it.isNotBlank() }
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }
}
