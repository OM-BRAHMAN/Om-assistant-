package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.AssistantPhase
import com.example.ui.theme.BatayoGold
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.HoloBlue
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun JarvisOrbCanvas(
    phase: AssistantPhase,
    audioLevel: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    orbSize: Dp = 228.dp,
    lowRamMode: Boolean = false
) {
    val primaryCyan = MaterialTheme.colorScheme.primary
    val targetCoreColor = when (phase) {
        AssistantPhase.WAKE_DETECTED,
        AssistantPhase.GREETING_BATAYO,
        AssistantPhase.AWAITING_CONFIRMATION -> BatayoGold
        AssistantPhase.EXECUTING_ACTIONS -> EmeraldPulse
        AssistantPhase.ERROR -> CrimsonAlert
        AssistantPhase.THINKING -> HoloBlue
        else -> primaryCyan
    }

    val coreColor by animateColorAsState(
        targetValue = targetCoreColor,
        animationSpec = tween(durationMillis = 300),
        label = "orbCoreColor"
    )

    val reactiveScale by animateFloatAsState(
        targetValue = 1f + (audioLevel * 0.16f),
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 420f),
        label = "orbAudioScale"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "jarvisOrbTransition")
    val outerRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (phase == AssistantPhase.THINKING) 4200 else 11000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "outerRingRotation"
    )

    val innerRotation by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (phase == AssistantPhase.THINKING) 3200 else 7200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "innerRingRotation"
    )

    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.88f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    val centerLabel = when (phase) {
        AssistantPhase.IDLE -> "TAP CORE"
        AssistantPhase.WAKE_LISTENING -> "HEY OM"
        AssistantPhase.WAKE_DETECTED,
        AssistantPhase.GREETING_BATAYO -> "BATAYO"
        AssistantPhase.LISTENING_COMMAND -> "LISTENING"
        AssistantPhase.THINKING -> "AI BRAIN"
        AssistantPhase.EXECUTING_ACTIONS -> "EXECUTING"
        AssistantPhase.AWAITING_CONFIRMATION -> "CONFIRM?"
        AssistantPhase.SPEAKING_RESULT -> "SPEAKING"
        AssistantPhase.ERROR -> "RETRY"
    }

    val orbDescription = stringResource(R.string.orb_content_description)
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .size(orbSize)
            .clip(CircleShape)
            .testTag("jarvis_orb_button")
            .semantics { contentDescription = orbDescription }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = coreColor),
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = size.minDimension
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = (minDim / 2f) * 0.88f * reactiveScale.coerceAtMost(1.1f)

            // Ambient 3D radial aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = 0.36f * pulseAlpha + 0.1f),
                        coreColor.copy(alpha = 0.09f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = minDim / 2f
                ),
                center = center,
                radius = minDim / 2f
            )

            // Circular Radar Sweep Sector
            if (!lowRamMode) {
                rotate(degrees = outerRotation * 1.5f, pivot = center) {
                    val rRadar = baseRadius * 0.96f
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color.Transparent,
                                coreColor.copy(alpha = 0.22f),
                                Color.Transparent
                            ),
                            center = center
                        ),
                        startAngle = 0f,
                        sweepAngle = 72f,
                        useCenter = true,
                        topLeft = Offset(center.x - rRadar, center.y - rRadar),
                        size = Size(rRadar * 2f, rRadar * 2f)
                    )
                }
            }

            // Outer rotating segmented HUD arc ring
            rotate(degrees = outerRotation, pivot = center) {
                val rOuter = baseRadius * 0.94f
                val arcSize = Size(rOuter * 2f, rOuter * 2f)
                val topLeft = Offset(center.x - rOuter, center.y - rOuter)
                for (i in 0 until 6) {
                    drawArc(
                        color = coreColor.copy(alpha = 0.72f),
                        startAngle = i * 60f + 8f,
                        sweepAngle = 40f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                    )
                }
            }

            // Radar degree ticks
            val tickStep = if (lowRamMode) 30 else 15
            val rTicks = baseRadius * 0.79f
            for (angleDeg in 0 until 360 step tickStep) {
                val rad = Math.toRadians(angleDeg.toDouble())
                val innerR = if (angleDeg % 45 == 0) rTicks - 12f else rTicks - 6f
                drawLine(
                    color = coreColor.copy(alpha = if (angleDeg % 45 == 0) 0.78f else 0.3f),
                    start = Offset(
                        center.x + (innerR * cos(rad)).toFloat(),
                        center.y + (innerR * sin(rad)).toFloat()
                    ),
                    end = Offset(
                        center.x + (rTicks * cos(rad)).toFloat(),
                        center.y + (rTicks * sin(rad)).toFloat()
                    ),
                    strokeWidth = if (angleDeg % 45 == 0) 2.5f else 1.4f
                )
            }

            // Inner 3D-style counter-rotating orbital ring
            rotate(degrees = innerRotation, pivot = center) {
                val rInner = baseRadius * 0.63f
                val arcSize = Size(rInner * 2f, rInner * 2f)
                val topLeft = Offset(center.x - rInner, center.y - rInner)
                for (i in 0 until 3) {
                    drawArc(
                        color = coreColor.copy(alpha = 0.92f),
                        startAngle = i * 120f + 12f,
                        sweepAngle = 86f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = 5.5f, cap = StrokeCap.Round)
                    )
                }
            }

            // Holographic core sphere with specular highlight
            val rCore = baseRadius * 0.45f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = 0.55f),
                        coreColor.copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    center = Offset(center.x - rCore * 0.2f, center.y - rCore * 0.2f),
                    radius = rCore * 1.25f
                ),
                center = center,
                radius = rCore
            )

            drawCircle(
                color = coreColor.copy(alpha = 0.8f),
                center = center,
                radius = rCore,
                style = Stroke(width = 2.6f)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "OM",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = centerLabel,
                style = MaterialTheme.typography.labelSmall,
                color = coreColor
            )
        }
    }
}

@Composable
fun LiveVoiceWaveform(
    audioLevel: Float,
    phase: AssistantPhase,
    modifier: Modifier = Modifier
) {
    val primaryCyan = MaterialTheme.colorScheme.primary
    val waveColor = when (phase) {
        AssistantPhase.GREETING_BATAYO, AssistantPhase.AWAITING_CONFIRMATION -> BatayoGold
        AssistantPhase.EXECUTING_ACTIONS -> EmeraldPulse
        AssistantPhase.ERROR -> CrimsonAlert
        AssistantPhase.THINKING -> HoloBlue
        else -> primaryCyan
    }

    val infiniteTransition = rememberInfiniteTransition(label = "waveformTransition")
    val animPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )

    val isAnimated = phase == AssistantPhase.LISTENING_COMMAND ||
        phase == AssistantPhase.WAKE_LISTENING ||
        phase == AssistantPhase.SPEAKING_RESULT ||
        phase == AssistantPhase.GREETING_BATAYO ||
        phase == AssistantPhase.THINKING

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
    ) {
        val barCount = 22
        val gap = 6f
        val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(3f)
        val centerIdx = barCount / 2f

        for (i in 0 until barCount) {
            val distFromCenter = 1f - (kotlin.math.abs(i - centerIdx) / centerIdx)
            val dynamicOsc = if (isAnimated) {
                (0.45f + 0.55f * kotlin.math.abs(sin(animPhase + i * 0.45f)))
            } else {
                0.2f
            }
            val energy = (0.18f + audioLevel * 0.82f) * dynamicOsc * (0.4f + 0.6f * distFromCenter)
            val barHeight = (size.height * energy).coerceIn(4f, size.height)
            val left = i * (barWidth + gap)
            val top = (size.height - barHeight) / 2f

            drawRoundRect(
                color = waveColor.copy(alpha = (0.35f + 0.65f * distFromCenter).coerceIn(0.3f, 1f)),
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
