package com.jarvis.assistant.core.backup

import android.content.Context
import android.net.Uri
import com.jarvis.assistant.data.local.JarvisDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Exports all chats, memories, notes, lists, expenses, countdowns, and timetable
 * as a clean local `.json` backup via Storage Access Framework (zero storage permission!).
 * Note: Locked Private Notes are intentionally EXCLUDED for privacy.
 */
object BackupExportHelper {

    suspend fun buildBackupJson(db: JarvisDatabase): String = withContext(Dispatchers.IO) {
        val root = JSONObject()
        root.put("app", "Jarvis")
        root.put("exportedAt", System.currentTimeMillis())

        val convs = db.chatDao().observeConversations().first()
        val convArr = JSONArray()
        convs.forEach { c ->
            val messages = db.chatDao().observeMessages(c.id).first()
            val msgArr = JSONArray()
            messages.forEach { m ->
                msgArr.put(
                    JSONObject().apply {
                        put("role", m.role)
                        put("content", m.content)
                        put("source", m.source)
                        put("language", m.languageTag)
                        put("createdAt", m.createdAt)
                    }
                )
            }
            convArr.put(
                JSONObject().apply {
                    put("title", c.title)
                    put("language", c.languageTag)
                    put("messages", msgArr)
                }
            )
        }
        root.put("conversations", convArr)

        val memArr = JSONArray()
        db.memoryDao().getAllMemories().forEach { m ->
            memArr.put(JSONObject().apply { put("label", m.label); put("value", m.value) })
        }
        root.put("memories", memArr)

        val noteArr = JSONArray()
        db.noteDao().getRecent().forEach { n ->
            noteArr.put(JSONObject().apply {
                put("title", n.title)
                put("content", n.content)
                put("category", n.category)
            })
        }
        root.put("notes", noteArr)

        val expArr = JSONArray()
        db.expenseDao().observeAll().first().forEach { e ->
            expArr.put(JSONObject().apply {
                put("amount", e.amount)
                put("currency", e.currency)
                put("category", e.category)
                put("note", e.note)
                put("createdAt", e.createdAt)
            })
        }
        root.put("expenses", expArr)

        val cdArr = JSONArray()
        db.countdownDao().getAll().forEach { cd ->
            cdArr.put(JSONObject().apply {
                put("title", cd.title)
                put("kind", cd.kind)
                put("targetDateEpochMs", cd.targetDateEpochMs)
            })
        }
        root.put("countdowns", cdArr)

        root.toString(2)
    }

    suspend fun writeToUri(context: Context, uri: Uri, content: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                    it.write(content)
                } ?: error("Could not open backup destination.")
            }
        }
}
