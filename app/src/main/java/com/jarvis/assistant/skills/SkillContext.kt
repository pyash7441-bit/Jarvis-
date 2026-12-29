package com.jarvis.assistant.skills

import android.content.Context
import com.jarvis.assistant.core.language.AppLanguage

/**
 * Represents a sensitive action (call, SMS, WhatsApp, email) that MUST be confirmed
 * by the user in a dialog BEFORE Jarvis executes it.
 */
data class PendingConfirmation(
    val title: String,
    val message: String,
    val confirmLabel: String = "Confirm",
    val onConfirm: () -> Unit
)

/**
 * Shared context given to every skill when it runs.
 */
class SkillContext(
    val appContext: Context,
    val currentLanguage: AppLanguage,
    val onSwitchLanguage: suspend (AppLanguage) -> Unit,
    val onRequestConfirmation: (PendingConfirmation) -> Unit = {},
    val onRequestContactsPermission: () -> Unit = {}
)
