package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sin

private val DialGold = Color(0xFFFFD60A)

/**
 * Logarithmic zoom helpers so 0.5x -> 1x -> 2x -> 5x -> max feel evenly paced
 * just like iPhone & Samsung rotary camera zoom dials.
 */
object RotaryZoomMath {
    fun zoomToNormalized(zoom: Float, minZoom: Float, maxZoom: Float): Float {
        val safeMin = minZoom.coerceAtLeast(0.5f)
        val safeMax = maxZoom.coerceAtLeast(safeMin + 0.1f)
        val clamped = zoom.coerceIn(safeMin, safeMax)
        val denom = ln(safeMax / safeMin)
        if (denom <= 0.0001f) return 0f
        return (ln(clamped / safeMin) / denom).coerceIn(0f, 1f)
    }

    fun normalizedToZoom(norm: Float, minZoom: Float, maxZoom: Float): Float {
        val safeMin = minZoom.coerceAtLeast(0.5f)
        val safeMax = maxZoom.coerceAtLeast(safeMin + 0.1f)
        val n = norm.coerceIn(0f, 1f)
        return (safeMin * exp(n * ln(safeMax / safeMin))).coerceIn(safeMin, safeMax)
    }

    fun formatZoomLabel(zoom: Float, compact: Boolean = false): String {
        val rounded = (zoom * 10f).roundToInt() / 10f
        return when {
            compact && abs(rounded - 0.5f) < 0.05f -> ".5x"
            compact && abs(rounded - rounded.roundToInt()) < 0.05f -> "${rounded.roundToInt()}x"
            else -> String.format(Locale.US, "%.1fx", rounded)
        }
    }

    fun buildPresets(minZoom: Float, maxZoom: Float): List<Float> {
        val candidates = listOf(0.5f, 1f, 2f, 3f, 5f)
        val supported = candidates.filter { it >= minZoom - 0.06f && it <= maxZoom + 0.06f }
        return if (supported.isEmpty()) listOf(minZoom.coerceAtLeast(1f)) else supported.take(4)
    }
}

/**
 * iPhone / Samsung-style interactive Rotary Zoom Wheel (Curved Arc Dial).
 * - Collapsed: circular lens preset pills (.5x, 1x, 2x, 3x/5x) in a translucent pill bar.
 * - Expanded (tap active pill or drag horizontally): curved arc dial with graduated tick marks,
 *   live numeric zoom readout, logarithmic smooth drag control, haptic ticks, and auto-collapse.
 */
@Composable
fun CameraRotaryZoomControl(
    zoomRatio: Float,
    minZoomRatio: Float,
    maxZoomRatio: Float,
    hapticEnabled: Boolean,
    onZoomChanged: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val safeMin = minZoomRatio.coerceAtLeast(0.5f)
    val safeMax = maxZoomRatio.coerceAtLeast(safeMin + 0.5f)
    val presets = remember(safeMin, safeMax) { RotaryZoomMath.buildPresets(safeMin, safeMax) }

    var isExpanded by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var lastHapticStep by remember { mutableIntStateOf((zoomRatio * 10f).roundToInt()) }

    val latestZoom by rememberUpdatedState(zoomRatio)
    val latestOnZoomChanged by rememberUpdatedState(onZoomChanged)
    val latestHapticEnabled by rememberUpdatedState(hapticEnabled)

    // Auto-collapse ~2.2 seconds after the user finishes dragging or tapping
    LaunchedEffect(isExpanded, isDragging, interactionTick) {
        if (isExpanded && !isDragging) {
            delay(2200L)
            isExpanded = false
        }
    }

    fun applyZoomWithHaptics(target: Float) {
        val clamped = target.coerceIn(safeMin, safeMax)
        val step = (clamped * 10f).roundToInt()
        if (step != lastHapticStep) {
            lastHapticStep = step
            if (latestHapticEnabled) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
        latestOnZoomChanged(clamped)
    }

    AnimatedContent(
        targetState = isExpanded,
        transitionSpec = {
            (fadeIn(spring(stiffness = 500f)) + scaleIn(initialScale = 0.92f)) togetherWith
                (fadeOut(spring(stiffness = 500f)) + scaleOut(targetScale = 0.92f))
        },
        label = "rotary_zoom_mode",
        modifier = modifier,
    ) { expanded ->
        if (!expanded) {
            // Compact circular lens pills (drag horizontally or tap active pill to open Rotary Dial)
            Surface(
                color = Color.Black.copy(alpha = 0.54f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                modifier = Modifier
                    .pointerInput(safeMin, safeMax) {
                        detectHorizontalDragGestures(
                            onDragStart = {
                                isExpanded = true
                                isDragging = true
                                interactionTick++
                            },
                            onDragEnd = {
                                isDragging = false
                                interactionTick++
                            },
                            onDragCancel = {
                                isDragging = false
                                interactionTick++
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                val currentNorm = RotaryZoomMath.zoomToNormalized(latestZoom, safeMin, safeMax)
                                // Dragging left increases zoom (like rotating a physical lens ring)
                                val deltaNorm = -dragAmount / 520f
                                val nextZoom = RotaryZoomMath.normalizedToZoom(currentNorm + deltaNorm, safeMin, safeMax)
                                applyZoomWithHaptics(nextZoom)
                            },
                        )
                    }
                    .testTag("camera_zoom_compact_bar"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val closestPreset = presets.minByOrNull { abs(it - zoomRatio) } ?: presets.first()
                    presets.forEach { preset ->
                        val isActive = abs(preset - closestPreset) < 0.01f
                        val label = if (isActive) {
                            RotaryZoomMath.formatZoomLabel(zoomRatio, compact = abs(zoomRatio - preset) < 0.08f)
                        } else {
                            RotaryZoomMath.formatZoomLabel(preset, compact = true)
                        }

                        Surface(
                            onClick = {
                                if (isActive) {
                                    isExpanded = true
                                    interactionTick++
                                } else {
                                    applyZoomWithHaptics(preset)
                                }
                            },
                            color = if (isActive) Color.Black.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.10f),
                            shape = CircleShape,
                            border = if (isActive) BorderStroke(1.5.dp, DialGold) else null,
                            modifier = Modifier
                                .size(if (isActive) 36.dp else 30.dp)
                                .testTag("camera_zoom_preset_${(preset * 10).roundToInt()}"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    color = if (isActive) DialGold else Color.White,
                                    fontSize = if (isActive) 11.sp else 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Expanded Curved Rotary Zoom Wheel (iPhone / Samsung Arc Dial)
            var dragAccumulator by remember { mutableFloatStateOf(0f) }

            Surface(
                color = Color.Black.copy(alpha = 0.68f),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .testTag("camera_rotary_zoom_wheel"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Live precision zoom readout pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.75f),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, DialGold.copy(alpha = 0.8f)),
                        ) {
                            Text(
                                text = RotaryZoomMath.formatZoomLabel(zoomRatio, compact = false),
                                color = DialGold,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp),
                            )
                        }
                    }

                    // Interactive Curved Arc Tick Dial
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .pointerInput(safeMin, safeMax) {
                                detectHorizontalDragGestures(
                                    onDragStart = {
                                        isDragging = true
                                        dragAccumulator = 0f
                                        interactionTick++
                                    },
                                    onDragEnd = {
                                        isDragging = false
                                        interactionTick++
                                    },
                                    onDragCancel = {
                                        isDragging = false
                                        interactionTick++
                                    },
                                    onHorizontalDrag = { change, dragAmount ->
                                        change.consume()
                                        dragAccumulator += dragAmount
                                        val currentNorm = RotaryZoomMath.zoomToNormalized(latestZoom, safeMin, safeMax)
                                        val deltaNorm = -dragAmount / 560f
                                        val nextZoom = RotaryZoomMath.normalizedToZoom(currentNorm + deltaNorm, safeMin, safeMax)
                                        applyZoomWithHaptics(nextZoom)
                                    },
                                )
                            },
                    ) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            val centerX = size.width / 2f
                            val arcRadius = size.width * 1.15f
                            val circleCenterY = size.height * 0.28f + arcRadius

                            val currentNorm = RotaryZoomMath.zoomToNormalized(zoomRatio, safeMin, safeMax)
                            val totalTickSpan = 60 // 60 graduated ticks across full zoom range
                            val maxVisibleAngleDeg = 23f // Half-angle visible on each side
                            val anglePerNorm = 58f // Degrees across full normalized range

                            // Draw curved graduated ticks rotating around center
                            for (i in 0..totalTickSpan) {
                                val tickNorm = i.toFloat() / totalTickSpan.toFloat()
                                val angleOffsetDeg = (tickNorm - currentNorm) * anglePerNorm
                                if (abs(angleOffsetDeg) > maxVisibleAngleDeg) continue

                                val edgeAlpha = (1f - (abs(angleOffsetDeg) / maxVisibleAngleDeg)).coerceIn(0f, 1f)
                                val rad = ((angleOffsetDeg - 90f) * PI / 180.0)
                                val cosA = cos(rad).toFloat()
                                val sinA = sin(rad).toFloat()

                                val isMajor = i % 10 == 0
                                val isMedium = i % 5 == 0 && !isMajor
                                val tickLen = when {
                                    isMajor -> 18.dp.toPx()
                                    isMedium -> 12.dp.toPx()
                                    else -> 8.dp.toPx()
                                }
                                val outerR = arcRadius
                                val innerR = arcRadius - tickLen

                                val start = Offset(centerX + outerR * cosA, circleCenterY + outerR * sinA)
                                val end = Offset(centerX + innerR * cosA, circleCenterY + innerR * sinA)

                                drawLine(
                                    color = (if (isMajor) Color.White else Color.White.copy(alpha = 0.65f))
                                        .copy(alpha = edgeAlpha * (if (isMajor) 0.95f else 0.55f)),
                                    start = start,
                                    end = end,
                                    strokeWidth = if (isMajor) 2.dp.toPx() else 1.2.dp.toPx(),
                                    cap = StrokeCap.Round,
                                )
                            }

                            // Highlighted ticks for exact optical landmarks (0.5x, 1x, 2x, 3x, 5x)
                            presets.forEach { preset ->
                                val presetNorm = RotaryZoomMath.zoomToNormalized(preset, safeMin, safeMax)
                                val angleOffsetDeg = (presetNorm - currentNorm) * anglePerNorm
                                if (abs(angleOffsetDeg) <= maxVisibleAngleDeg) {
                                    val edgeAlpha = (1f - (abs(angleOffsetDeg) / maxVisibleAngleDeg)).coerceIn(0f, 1f)
                                    val rad = ((angleOffsetDeg - 90f) * PI / 180.0)
                                    val cosA = cos(rad).toFloat()
                                    val sinA = sin(rad).toFloat()
                                    val outerR = arcRadius + 2.dp.toPx()
                                    val innerR = arcRadius - 20.dp.toPx()
                                    drawLine(
                                        color = DialGold.copy(alpha = edgeAlpha * 0.95f),
                                        start = Offset(centerX + outerR * cosA, circleCenterY + outerR * sinA),
                                        end = Offset(centerX + innerR * cosA, circleCenterY + innerR * sinA),
                                        strokeWidth = 2.4.dp.toPx(),
                                        cap = StrokeCap.Round,
                                    )
                                }
                            }

                            // Fixed Center Golden Needle Indicator
                            val needleTopY = size.height * 0.14f
                            val needleBottomY = size.height * 0.72f
                            drawLine(
                                brush = Brush.verticalGradient(listOf(DialGold, DialGold.copy(alpha = 0.6f))),
                                start = Offset(centerX, needleTopY),
                                end = Offset(centerX, needleBottomY),
                                strokeWidth = 2.8.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }
                    }

                    // Quick-snap preset chips beneath the rotary dial
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        presets.forEach { preset ->
                            val isNear = abs(zoomRatio - preset) < 0.12f
                            Surface(
                                onClick = {
                                    applyZoomWithHaptics(preset)
                                    interactionTick++
                                },
                                color = if (isNear) DialGold.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(999.dp),
                                border = if (isNear) BorderStroke(1.dp, DialGold) else null,
                            ) {
                                Text(
                                    text = RotaryZoomMath.formatZoomLabel(preset, compact = true),
                                    color = if (isNear) DialGold else Color.White.copy(alpha = 0.85f),
                                    fontSize = 11.sp,
                                    fontWeight = if (isNear) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
