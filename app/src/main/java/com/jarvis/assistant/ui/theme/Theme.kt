package com.jarvis.assistant.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val JarvisDarkColorScheme = darkColorScheme(
    primary = JarvisCyan,
    onPrimary = Color(0xFF001E2E),
    primaryContainer = JarvisCyanDark,
    onPrimaryContainer = JarvisTextPrimary,
    secondary = JarvisIndigo,
    onSecondary = Color(0xFF0F172A),
    tertiary = JarvisEmerald,
    onTertiary = Color(0xFF052E16),
    background = JarvisBg,
    onBackground = JarvisTextPrimary,
    surface = JarvisSurface,
    onSurface = JarvisTextPrimary,
    surfaceVariant = JarvisSurfaceHigh,
    onSurfaceVariant = JarvisTextSecondary,
    surfaceContainerHigh = JarvisSurfaceHigh,
    surfaceContainerHighest = JarvisSurfaceHighest,
    outline = JarvisOutline,
    error = JarvisRose,
    onError = Color(0xFF4C0519)
)

@Composable
fun JarvisTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = JarvisDarkColorScheme,
        typography = JarvisTypography,
        content = content
    )
}
