package com.jarvis.assistant.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.core.language.AppLanguage

/**
 * Step-by-step guide shown when Hindi, Marathi, or English (India) TTS voice data is missing.
 */
@Composable
fun MissingVoiceDialog(
    language: AppLanguage,
    onOpenSettings: () -> Unit,
    onRecheck: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Download,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(text = "${language.displayName} voice missing")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Your phone doesn't have a ${language.displayName} (${language.bcp47Tag}) voice installed yet.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "How to install it for free:",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "1. Tap \"Open Voice Settings\" below.\n" +
                        "2. Choose \"Speech Services by Google\" (install it from Play Store if missing).\n" +
                        "3. Tap the gear icon → Install voice data.\n" +
                        "4. Find ${language.displayName} and tap the download icon.\n" +
                        "5. Come back to Jarvis and tap \"Recheck\".",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Note: Menu names vary slightly on Samsung, Xiaomi, OnePlus, and Vivo phones (look for \"Preferred engine\" → Settings → Install voice data).",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = onOpenSettings) {
                Text("Open Voice Settings")
            }
        },
        dismissButton = {
            TextButton(onClick = {
                onRecheck()
                onDismiss()
            }) {
                Text("Recheck")
            }
        }
    )
}
