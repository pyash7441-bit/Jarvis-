package com.jarvis.assistant.skills

import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.jarvis.assistant.core.language.AppLanguage
import com.jarvis.assistant.data.local.dao.CustomCommandDao
import com.jarvis.assistant.data.local.dao.RoutineDao
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive

/**
 * Runs user-defined Custom Commands (e.g. "study mode") and Routines (e.g. "good night")
 * completely offline by parsing semicolon-separated actions:
 * - torch:on | torch:off
 * - volume:up | volume:down | volume:mute | volume:set:media:15
 * - alarm:HH:MM
 * - timer:<N>m | timer:<N>s
 * - open:<app name>
 * - settings:wifi | settings:bluetooth | settings:sound | settings:display
 * - say:<spoken summary>
 */
class CustomRoutineSkill(
    private val customCommandDao: CustomCommandDao,
    private val routineDao: RoutineDao
) : JarvisSkill {

    override val id: String = "custom_routine"
    override val toolName: String = "run_routine_or_custom_command"
    override val description: String =
        "Run a saved custom command (such as 'study mode') or routine (such as 'good night') by name."

    private val torchSkill = TorchSkill()
    private val volumeSkill = VolumeSkill()
    private val alarmSkill = AlarmSkill()
    private val timerSkill = TimerSkill()
    private val openAppSkill = OpenAppSkill()
    private val settingsPanelSkill = SettingsPanelSkill()

    override fun functionDeclaration(): FunctionDeclaration {
        return FunctionDeclaration(
            name = toolName,
            description = description,
            parameters = mapOf(
                "name" to Schema.string(
                    description = "Exact or approximate name of the custom command or routine (e.g. 'study mode', 'good night')."
                )
            )
        )
    }

    override suspend fun tryMatchLocally(text: String, context: SkillContext): SkillResult? {
        val lower = text.trim().lowercase()

        val commands = customCommandDao.getAll()
        commands.firstOrNull { lower.contains(it.triggerPhrase.lowercase()) }?.let { cmd ->
            return executeActions(cmd.triggerPhrase, cmd.actions, context)
        }

        val routines = routineDao.getAll()
        routines.firstOrNull { lower.contains(it.name.lowercase()) }?.let { routine ->
            return executeActions(routine.name, routine.actions, context)
        }

        return null
    }

    override suspend fun executeFromAi(
        args: Map<String, JsonElement>,
        context: SkillContext
    ): SkillResult {
        val query = args["name"]?.jsonPrimitive?.content.orEmpty().trim().lowercase()
        val cmd = customCommandDao.getAll().firstOrNull {
            it.triggerPhrase.lowercase().contains(query) || query.contains(it.triggerPhrase.lowercase())
        }
        if (cmd != null) return executeActions(cmd.triggerPhrase, cmd.actions, context)

        val routine = routineDao.getAll().firstOrNull {
            it.name.lowercase().contains(query) || query.contains(it.name.lowercase())
        }
        if (routine != null) return executeActions(routine.name, routine.actions, context)

        val reply = "I couldn't find a saved command or routine named \"$query\"."
        return SkillResult(reply, mapOf("status" to "error", "message" to reply))
    }

    suspend fun executeActions(
        name: String,
        rawActions: String,
        context: SkillContext
    ): SkillResult {
        val steps = rawActions.split(";").map { it.trim() }.filter { it.isNotEmpty() }
        val completed = mutableListOf<String>()
        var customSay: String? = null

        for (step in steps) {
            val parts = step.split(":")
            val type = parts[0].trim().lowercase()
            when (type) {
                "torch" -> {
                    val mode = parts.getOrNull(1)?.trim()?.lowercase() ?: "off"
                    torchSkill.tryMatchLocally("torch $mode", context)?.let { completed.add(it.spokenReply) }
                }
                "volume" -> {
                    val action = parts.getOrNull(1)?.trim()?.lowercase() ?: "down"
                    val stream = parts.getOrNull(2)?.trim()?.lowercase() ?: "media"
                    val value = parts.getOrNull(3)?.trim()
                    val phrase = if (action == "set" && value != null) {
                        "set $stream volume to $value%"
                    } else {
                        "$stream volume $action"
                    }
                    volumeSkill.tryMatchLocally(phrase, context)?.let { completed.add(it.spokenReply) }
                }
                "alarm" -> {
                    val hh = parts.getOrNull(1)?.trim()?.toIntOrNull()
                    val mm = parts.getOrNull(2)?.trim()?.toIntOrNull() ?: 0
                    if (hh != null && hh in 0..23 && mm in 0..59) {
                        completed.add(alarmSkill.launchAlarm(hh, mm, name, context).spokenReply)
                    }
                }
                "timer" -> {
                    val dur = parts.getOrNull(1)?.trim()?.lowercase().orEmpty()
                    val num = Regex("\\d+").find(dur)?.value?.toIntOrNull()
                    if (num != null && num > 0) {
                        val secs = if (dur.endsWith("s")) num else num * 60
                        completed.add(timerSkill.launchTimer(secs, name, context).spokenReply)
                    }
                }
                "open" -> {
                    val app = step.substringAfter(":").trim()
                    openAppSkill.tryMatchLocally("open $app", context)?.let { completed.add(it.spokenReply) }
                }
                "settings" -> {
                    val page = parts.getOrNull(1)?.trim()?.lowercase() ?: "wifi"
                    settingsPanelSkill.tryMatchLocally("open $page settings", context)?.let { completed.add(it.spokenReply) }
                }
                "say" -> {
                    customSay = step.substringAfter(":").trim()
                }
            }
        }

        val reply = customSay?.takeIf { it.isNotBlank() }
            ?: if (completed.isNotEmpty()) {
                "Ran \"$name\": ${completed.joinToString(" ")}"
            } else {
                when (context.currentLanguage) {
                    AppLanguage.ENGLISH -> "No runnable actions found in \"$name\"."
                    AppLanguage.HINDI -> "\"$name\" में कोई कमांड नहीं मिला।"
                    AppLanguage.MARATHI -> "\"$name\" मध्ये कोणतीही कृती सापडली नाही."
                }
            }

        return SkillResult(
            spokenReply = reply,
            dataForAi = mapOf("status" to "success", "routine" to name, "message" to reply)
        )
    }
}
