package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.Icon
import androidx.compose.material3.ripple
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ai.OrbVisualState
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonIndigo
import com.example.ui.theme.NeonRose
import kotlin.math.PI
import kotlin.math.sin

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ZainOrbCanvas(
    orbState: OrbVisualState,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 196.dp
) {
    val haptic = LocalHapticFeedback.current
    val transition = rememberInfiniteTransition(label = "orb_transition")

    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (orbState) {
                    OrbVisualState.IDLE -> 2400
                    OrbVisualState.LISTENING_TALK, OrbVisualState.LISTENING_SILENT -> 900
                    OrbVisualState.THINKING -> 1200
                    OrbVisualState.SPEAKING -> 750
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_pulse"
    )

    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_spin"
    )

    val primaryColor = when (orbState) {
        OrbVisualState.IDLE -> NeonCyan
        OrbVisualState.LISTENING_TALK -> NeonRose
        OrbVisualState.LISTENING_SILENT -> NeonAmber
        OrbVisualState.THINKING -> NeonCyan
        OrbVisualState.SPEAKING -> NeonEmerald
    }
    val secondaryColor = when (orbState) {
        OrbVisualState.IDLE -> NeonIndigo
        OrbVisualState.LISTENING_TALK -> NeonIndigo
        OrbVisualState.LISTENING_SILENT -> Color(0xFFEA580C)
        OrbVisualState.THINKING -> NeonIndigo
        OrbVisualState.SPEAKING -> NeonCyan
    }

    val desc = when (orbState) {
        OrbVisualState.IDLE -> "Zain voice orb. Tap to talk and act, hold for silent action."
        OrbVisualState.LISTENING_TALK -> "Listening in talk and act mode."
        OrbVisualState.LISTENING_SILENT -> "Listening in silent action mode."
        OrbVisualState.THINKING -> "Thinking and executing command."
        OrbVisualState.SPEAKING -> "Speaking reply in AI male voice. Tap to mute."
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .semantics { contentDescription = desc }
            .testTag("hero_orb_button")
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = size / 2, color = primaryColor),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onTap()
                },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val maxR = minOf(this.size.width, this.size.height) / 2f
            val wave = sin(pulse * PI).toFloat()

            // Outer ambient halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.28f + 0.14f * wave),
                        secondaryColor.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxR
                ),
                radius = maxR,
                center = center
            )

            // Outer concentric acoustic ring
            val ring1Radius = maxR * (0.76f + 0.07f * pulse)
            drawCircle(
                color = primaryColor.copy(alpha = 0.22f + 0.2f * (1f - pulse)),
                radius = ring1Radius,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )

            // Rotating orbital arc
            val arcRadius = maxR * 0.66f
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        Color.Transparent,
                        primaryColor.copy(alpha = 0.9f),
                        secondaryColor.copy(alpha = 0.6f),
                        Color.Transparent
                    ),
                    center = center
                ),
                startAngle = spin,
                sweepAngle = if (orbState == OrbVisualState.THINKING) 220f else 140f,
                useCenter = false,
                topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                size = Size(arcRadius * 2f, arcRadius * 2f),
                style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
            )

            // Core glowing sphere
            val coreRadius = maxR * (0.48f + 0.04f * wave)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.95f),
                        primaryColor,
                        secondaryColor
                    ),
                    center = Offset(center.x - coreRadius * 0.25f, center.y - coreRadius * 0.25f),
                    radius = coreRadius * 1.45f
                ),
                radius = coreRadius,
                center = center
            )

            // Specular crisp rim
            drawCircle(
                color = Color.White.copy(alpha = 0.55f),
                radius = coreRadius,
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )
        }

        val icon = when (orbState) {
            OrbVisualState.LISTENING_SILENT -> Icons.Rounded.VolumeOff
            OrbVisualState.SPEAKING, OrbVisualState.THINKING -> Icons.Rounded.GraphicEq
            else -> Icons.Rounded.Mic
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color(0xFF04101A),
            modifier = Modifier.size(38.dp)
        )
    }
}
