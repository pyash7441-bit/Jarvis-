package com.jarvis.assistant.skills

import android.content.Intent
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.core.language.AppLanguage
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive

/**
 * Opens any installed launcher app by name (e.g. "open YouTube", "व्हाट्सएप खोलो").
 * Uses QUERY_ALL_PACKAGES on Android 11+ (fine for personal sideloaded use; restricted on Play Store).
 */
class OpenAppSkill : JarvisSkill {

    override val id: String = "open_app"
    override val toolName: String = "open_app"
    override val description: String =
        "Open an installed app on the phone by its name (for example YouTube, WhatsApp, Chrome, Camera, Maps, Spotify)."

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "app_name" to Schema.string(
                    description = "Name of the installed app to open, such as YouTube, WhatsApp, Chrome, or Camera."
                )
            )
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val raw = text.trim()
        val lower = raw.lowercase()

        // Avoid colliding with SettingsPanelSkill
        if (lower.contains("wifi") || lower.contains("wi-fi") || lower.contains("bluetooth") ||
            lower.contains("sound setting") || lower.contains("display setting") || lower.contains("battery setting")
        ) {
            return null
        }

        val appName = extractAppName(raw) ?: return null
        if (appName.isBlank()) return null

        return launchByName(appName, context, requireExactOrAlias = true)
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val appName = args["app_name"]?.jsonPrimitive?.content.orEmpty().trim()
        if (appName.isEmpty()) {
            return SkillResult("Please tell me which app to open.")
        }
        return launchByName(appName, context, requireExactOrAlias = false)
            ?: SkillResult("I couldn't find an app named \"$appName\" on your phone.")
    }

    private fun extractAppName(raw: String): String? {
        val patterns = listOf(
            Regex("^(?:open|launch|start)\\s+(?:the\\s+)?(.+?)(?:\\s+app)?$", RegexOption.IGNORE_CASE),
            Regex("^(.+?)\\s+(?:खोलो|खोल|उघड|उघडा|चालू करो|सुरू कर)$")
        )
        for (regex in patterns) {
            val match = regex.find(raw.trim())
            if (match != null) {
                val candidate = match.groupValues[1].trim()
                if (candidate.isNotEmpty() && candidate.length <= 40) return candidate
            }
        }
        return null
    }

    private fun launchByName(
        requestedName: String,
        context: SkillContext,
        requireExactOrAlias: Boolean
    ): SkillResult? {
        val pm = context.appContext.packageManager
        val normalizedQuery = aliasMap[requestedName.lowercase()] ?: requestedName.lowercase()

        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = try {
            pm.queryIntentActivities(launcherIntent, 0)
        } catch (_: Exception) {
            emptyList()
        }

        val bestMatch = apps.firstOrNull { resolve ->
            resolve.loadLabel(pm).toString().equals(normalizedQuery, ignoreCase = true)
        } ?: apps.firstOrNull { resolve ->
            val label = resolve.loadLabel(pm).toString().lowercase()
            label.contains(normalizedQuery) || normalizedQuery.contains(label)
        }

        if (bestMatch == null) {
            if (requireExactOrAlias) return null
            val reply = when (context.currentLanguage) {
                AppLanguage.ENGLISH -> "I couldn't find an app named \"$requestedName\" on your phone."
                AppLanguage.HINDI -> "मुझे \"$requestedName\" नाम का ऐप नहीं मिला।"
                AppLanguage.MARATHI -> "मला \"$requestedName\" नावाचे अ‍ॅप सापडले नाही."
            }
            return SkillResult(
                spokenReply = reply,
                dataForAi = mapOf("status" to "error", "message" to reply)
            )
        }

        val packageName = bestMatch.activityInfo.packageName
        val label = bestMatch.loadLabel(pm).toString()
        val launchIntent = pm.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return if (launchIntent != null) {
            context.appContext.startActivity(launchIntent)
            val reply = when (context.currentLanguage) {
                AppLanguage.ENGLISH -> "Opening $label."
                AppLanguage.HINDI -> "$label खोल रहा हूँ।"
                AppLanguage.MARATHI -> "$label उघडत आहे."
            }
            SkillResult(
                spokenReply = reply,
                dataForAi = mapOf("status" to "success", "app" to label, "message" to reply)
            )
        } else {
            SkillResult("Could not open $label.")
        }
    }

    companion object {
        private val aliasMap = mapOf(
            "यूट्यूब" to "youtube",
            "व्हाट्सएप" to "whatsapp",
            "वॉट्सअॅप" to "whatsapp",
            "व्हॉट्सअ‍ॅप" to "whatsapp",
            "क्रोम" to "chrome",
            "कैमरा" to "camera",
            "कॅमेरा" to "camera",
            "मैप्स" to "maps",
            "मॅप्स" to "maps",
            "कैलकुलेटर" to "calculator",
            "कॅल्क्युलेटर" to "calculator",
            "सेटिंग्स" to "settings",
            "सेटिंग्ज" to "settings",
            "जीमेल" to "gmail",
            "इंस्टाग्राम" to "instagram",
            "स्पॉटिफाई" to "spotify",
            "गैलरी" to "gallery",
            "गॅलरी" to "gallery",
            "फ़ोन" to "phone",
            "फोन" to "phone"
        )
    }
}
