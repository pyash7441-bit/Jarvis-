package com.jarvis.assistant.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.ui.theme.JarvisCyan
import com.jarvis.assistant.ui.theme.JarvisEmerald
import com.jarvis.assistant.ui.theme.JarvisIndigo
import com.jarvis.assistant.ui.theme.JarvisRose

enum class OrbState(val label: String) {
    IDLE("Tap to speak"),
    LISTENING("Listening…"),
    THINKING("Thinking…"),
    SPEAKING("Speaking…")
}

/**
 * Animated Jarvis Orb for Idle, Listening, Thinking, and Speaking states.
 * Uses live microphone volume (rmsDb) while listening so the glow reacts to your voice.
 */
@Composable
fun JarvisOrb(
    state: OrbState,
    rmsDb: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 156.dp
) {
    val infiniteTransition = rememberInfiniteTransition(label = "jarvis_orb")

    val breathe by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (state == OrbState.SPEAKING) 700 else 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe"
    )

    val rippleProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ripple"
    )

    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spin"
    )

    // Smooth volume boost when listening (-2..12 dB mapped to 0..1)
    val targetMicBoost = if (state == OrbState.LISTENING) {
        ((rmsDb + 2f) / 14f).coerceIn(0f, 1f)
    } else {
        0f
    }
    val micBoost by animateFloatAsState(
        targetValue = targetMicBoost,
        animationSpec = tween(durationMillis = 120),
        label = "mic_boost"
    )

    val (coreColor, rimColor) = when (state) {
        OrbState.IDLE -> JarvisCyan to JarvisIndigo
        OrbState.LISTENING -> JarvisRose to JarvisCyan
        OrbState.THINKING -> JarvisIndigo to JarvisCyan
        OrbState.SPEAKING -> JarvisEmerald to JarvisCyan
    }

    val statusColor = when (state) {
        OrbState.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant
        OrbState.LISTENING -> JarvisRose
        OrbState.THINKING -> JarvisIndigo
        OrbState.SPEAKING -> JarvisEmerald
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .semantics { contentDescription = "Jarvis orb: ${state.label}" }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(size)) {
                val canvasSize = this.size.minDimension
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val baseRadius = canvasSize * 0.29f

                val scale = when (state) {
                    OrbState.IDLE -> breathe
                    OrbState.LISTENING -> 1f + (micBoost * 0.28f)
                    OrbState.THINKING -> 0.96f + (breathe - 0.94f) * 0.5f
                    OrbState.SPEAKING -> breathe * 1.04f
                }

                // Soft ambient halo
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            coreColor.copy(alpha = if (state == OrbState.IDLE) 0.25f else 0.42f),
                            rimColor.copy(alpha = 0.10f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = canvasSize * 0.50f
                    ),
                    radius = canvasSize * 0.50f,
                    center = center
                )

                // Expanding ripple ring when listening or speaking
                if (state == OrbState.LISTENING || state == OrbState.SPEAKING) {
                    val rippleRadius = baseRadius + rippleProgress * (canvasSize * 0.22f)
                    val rippleAlpha = (1f - rippleProgress) * 0.65f
                    drawCircle(
                        color = coreColor.copy(alpha = rippleAlpha),
                        radius = rippleRadius,
                        center = center,
                        style = Stroke(width = 3.dp.toPx())
                    )
                }

                // Rotating arc when thinking
                if (state == OrbState.THINKING) {
                    val arcRadius = baseRadius * 1.38f
                    drawArc(
                        color = coreColor,
                        startAngle = spinAngle,
                        sweepAngle = 110f,
                        useCenter = false,
                        topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                        size = Size(arcRadius * 2f, arcRadius * 2f),
                        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = rimColor.copy(alpha = 0.7f),
                        startAngle = spinAngle + 180f,
                        sweepAngle = 80f,
                        useCenter = false,
                        topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                        size = Size(arcRadius * 2f, arcRadius * 2f),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // Main orb sphere
                val sphereRadius = baseRadius * scale
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.90f),
                            coreColor,
                            rimColor,
                            Color(0xFF0A0E17)
                        ),
                        center = Offset(
                            center.x - sphereRadius * 0.22f,
                            center.y - sphereRadius * 0.22f
                        ),
                        radius = sphereRadius * 1.35f
                    ),
                    radius = sphereRadius,
                    center = center
                )

                // Thin luminous rim
                drawCircle(
                    color = coreColor.copy(alpha = 0.8f),
                    radius = sphereRadius,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = state.label,
            style = MaterialTheme.typography.titleMedium,
            color = statusColor
        )
    }
}
