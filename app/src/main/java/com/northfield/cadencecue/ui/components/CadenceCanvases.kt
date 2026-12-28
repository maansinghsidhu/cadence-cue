package com.northfield.cadencecue.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.northfield.cadencecue.domain.DeliveryZone
import com.northfield.cadencecue.domain.FillerHit
import com.northfield.cadencecue.domain.PauseType
import com.northfield.cadencecue.domain.TakeSummary
import com.northfield.cadencecue.domain.WaveformBin
import com.northfield.cadencecue.ui.theme.BrandCueAmber
import com.northfield.cadencecue.ui.theme.BrandStudioTeal
import com.northfield.cadencecue.ui.theme.CadenceMonoNumericLarge
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin

@Composable
fun LiveWpmArcCanvas(
    currentWpm: Int,
    targetMinWpm: Int,
    targetMaxWpm: Int,
    syllablesPerSec: Float,
    zoneLabel: String,
    wpmUnitLabel: String,
    accessibilitySummary: String,
    modifier: Modifier = Modifier,
) {
    val maxScaleWpm = 240f
    val clampedWpm = currentWpm.toFloat().coerceIn(0f, maxScaleWpm)
    val animatedWpm by animateFloatAsState(
        targetValue = clampedWpm,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "wpm_needle",
    )

    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val sweetColor = MaterialTheme.colorScheme.secondary
    val rushedColor = BrandCueAmber
    val needleColor = MaterialTheme.colorScheme.primary
    val hubColor = MaterialTheme.colorScheme.onSurface
    val zoneColor = when {
        currentWpm == 0 -> MaterialTheme.colorScheme.onSurfaceVariant
        currentWpm < targetMinWpm -> BrandStudioTeal
        currentWpm > targetMaxWpm -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.secondary
    }

    val density = LocalDensity.current
    val gaugeSize = (188f * (density.fontScale.coerceIn(1f, 1.4f))).dp

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 188.dp, minHeight = 188.dp)
            .size(gaugeSize)
            .testTag("wpm_arc_gauge")
            .semantics { contentDescription = accessibilitySummary },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            val startAngle = 150f
            val totalSweep = 240f
            val strokePx = 14.dp.toPx()
            val diameter = size.minDimension - strokePx
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)

            // Base track
            drawArc(
                color = trackColor,
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            // Sweet-spot teal band
            val minRatio = (targetMinWpm / maxScaleWpm).coerceIn(0f, 0.9f)
            val maxRatio = (targetMaxWpm / maxScaleWpm).coerceIn(minRatio + 0.05f, 1f)
            drawArc(
                color = sweetColor,
                startAngle = startAngle + totalSweep * minRatio,
                sweepAngle = totalSweep * (maxRatio - minRatio),
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            // Rushed amber zone
            drawArc(
                color = rushedColor.copy(alpha = 0.72f),
                startAngle = startAngle + totalSweep * maxRatio,
                sweepAngle = totalSweep * (1f - maxRatio),
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx * 0.72f, cap = StrokeCap.Round),
            )

            // Needle
            val ratio = (animatedWpm / maxScaleWpm).coerceIn(0f, 1f)
            val angleDeg = startAngle + totalSweep * ratio
            val angleRad = (angleDeg * PI / 180.0).toFloat()
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = diameter / 2f - 8.dp.toPx()
            val tip = Offset(
                x = center.x + radius * cos(angleRad),
                y = center.y + radius * sin(angleRad),
            )
            drawLine(
                color = needleColor,
                start = center,
                end = tip,
                strokeWidth = 3.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = hubColor,
                radius = 5.dp.toPx(),
                center = center,
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 24.dp),
        ) {
            Text(
                text = currentWpm.toString(),
                style = CadenceMonoNumericLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("wpm_arc_value"),
            )
            Text(
                text = "$wpmUnitLabel · ${"%.1f".format(syllablesPerSec)} syl/s",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = zoneLabel,
                style = MaterialTheme.typography.labelMedium,
                color = zoneColor,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
fun CadenceWaveformTimelineCanvas(
    waveform: List<WaveformBin>,
    fillers: List<FillerHit>,
    durationMs: Long,
    playheadMs: Long,
    onScrubToMs: (Long) -> Unit,
    onFillerMarkerTap: (FillerHit) -> Unit,
    accessibilitySummary: String,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val safeDuration = durationMs.coerceAtLeast(1_000L)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val sweetColor = MaterialTheme.colorScheme.secondary
    val rushedColor = BrandCueAmber
    val slowColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    val stallColor = MaterialTheme.colorScheme.error
    val playheadColor = MaterialTheme.colorScheme.onSurface

    fun handlePointerOffset(xPx: Float, widthPx: Float, triggerTapCheck: Boolean) {
        if (widthPx <= 1f) return
        val ratio = (xPx / widthPx).coerceIn(0f, 1f)
        val targetMs = (ratio * safeDuration).roundToLong()
        if (triggerTapCheck && fillers.isNotEmpty()) {
            val hitThreshold = (safeDuration * 0.045f).roundToLong().coerceAtLeast(250L)
            val nearby = fillers.minByOrNull { abs(it.timestampMs - targetMs) }
            if (nearby != null && abs(nearby.timestampMs - targetMs) <= hitThreshold) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onFillerMarkerTap(nearby)
                return
            }
        }
        onScrubToMs(targetMs)
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(112.dp)
            .testTag("cadence_waveform_timeline")
            .semantics { contentDescription = accessibilitySummary }
            .pointerInput(waveform, fillers, safeDuration) {
                detectTapGestures { offset ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    handlePointerOffset(offset.x, size.width.toFloat(), triggerTapCheck = true)
                }
            }
            .pointerInput(waveform, safeDuration) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    handlePointerOffset(change.position.x, size.width.toFloat(), triggerTapCheck = false)
                }
            },
    ) {
        val barAreaTop = 24.dp.toPx()
        val barAreaHeight = (size.height - barAreaTop - 10.dp.toPx()).coerceAtLeast(20f)
        val midY = barAreaTop + barAreaHeight / 2f

        // Background track
        drawRoundRect(
            color = trackColor,
            topLeft = Offset(0f, barAreaTop),
            size = Size(size.width, barAreaHeight),
            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
        )

        val bins = if (waveform.isNotEmpty()) {
            waveform
        } else {
            listOf(
                WaveformBin(0L, 0.25f, 130, DeliveryZone.SWEET_SPOT, PauseType.NONE),
            )
        }
        val stepW = size.width / bins.size.coerceAtLeast(1)
        val barW = (stepW * 0.68f).coerceIn(2.dp.toPx(), 10.dp.toPx())

        bins.forEachIndexed { idx, bin ->
            val cx = idx * stepW + stepW / 2f
            if (bin.pauseType == PauseType.RHETORICAL_PAUSE) {
                drawLine(
                    color = sweetColor.copy(alpha = 0.45f),
                    start = Offset(cx, barAreaTop + 4.dp.toPx()),
                    end = Offset(cx, barAreaTop + barAreaHeight - 4.dp.toPx()),
                    strokeWidth = 1.5.dp.toPx(),
                )
            }
            val barColor = when {
                bin.pauseType == PauseType.EXTENDED_STALL -> stallColor
                bin.zone == DeliveryZone.RUSHED -> rushedColor
                bin.zone == DeliveryZone.SWEET_SPOT -> sweetColor
                else -> slowColor
            }
            val halfH = (bin.energyNormalized * barAreaHeight * 0.44f).coerceAtLeast(3.dp.toPx())
            drawRoundRect(
                color = barColor,
                topLeft = Offset(cx - barW / 2f, midY - halfH),
                size = Size(barW, halfH * 2f),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )
        }

        // Tap-to-jump filler pins on top rail
        fillers.forEach { filler ->
            val pinRatio = (filler.timestampMs.toFloat() / safeDuration.toFloat()).coerceIn(0.02f, 0.98f)
            val px = pinRatio * size.width
            drawCircle(
                color = rushedColor,
                radius = 5.5.dp.toPx(),
                center = Offset(px, 10.dp.toPx()),
            )
            drawLine(
                color = rushedColor.copy(alpha = 0.7f),
                start = Offset(px, 15.dp.toPx()),
                end = Offset(px, barAreaTop + 4.dp.toPx()),
                strokeWidth = 1.5.dp.toPx(),
            )
        }

        // Playhead
        val playRatio = (playheadMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
        val headX = playRatio * size.width
        drawLine(
            color = playheadColor,
            start = Offset(headX, 6.dp.toPx()),
            end = Offset(headX, size.height - 2.dp.toPx()),
            strokeWidth = 2.5.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = playheadColor,
            radius = 4.5.dp.toPx(),
            center = Offset(headX, size.height - 4.dp.toPx()),
        )
    }
}

@Composable
fun MultiTakeTrendCanvas(
    takes: List<TakeSummary>,
    accessibilitySummary: String,
    modifier: Modifier = Modifier,
) {
    val ordered = takes.take(10).reversed()
    val wpmColor = MaterialTheme.colorScheme.secondary
    val fillerColor = BrandCueAmber
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(110.dp)
            .testTag("multi_take_trend_chart")
            .semantics { contentDescription = accessibilitySummary },
    ) {
        val pad = 12.dp.toPx()
        val chartW = (size.width - pad * 2).coerceAtLeast(10f)
        val chartH = (size.height - pad * 2).coerceAtLeast(10f)

        drawLine(
            color = gridColor,
            start = Offset(pad, pad + chartH * 0.5f),
            end = Offset(pad + chartW, pad + chartH * 0.5f),
            strokeWidth = 1.dp.toPx(),
        )

        if (ordered.isEmpty()) return@Canvas

        val wpmPath = Path()
        val fillerPath = Path()
        val count = ordered.size.coerceAtLeast(2)

        ordered.forEachIndexed { idx, take ->
            val x = if (ordered.size == 1) pad + chartW / 2f else pad + (idx.toFloat() / (count - 1)) * chartW
            val wpmNorm = ((take.averageWpm - 80f) / 140f).coerceIn(0f, 1f)
            val wpmY = pad + chartH * (1f - wpmNorm)
            val fillerNorm = (take.fillerCount / 12f).coerceIn(0f, 1f)
            val fillerY = pad + chartH * (1f - fillerNorm)

            if (idx == 0) {
                wpmPath.moveTo(x, wpmY)
                fillerPath.moveTo(x, fillerY)
            } else {
                wpmPath.lineTo(x, wpmY)
                fillerPath.lineTo(x, fillerY)
            }
            drawCircle(color = wpmColor, radius = 4.dp.toPx(), center = Offset(x, wpmY))
            drawCircle(color = fillerColor, radius = 3.5.dp.toPx(), center = Offset(x, fillerY))
        }

        if (ordered.size >= 2) {
            drawPath(path = wpmPath, color = wpmColor, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
            drawPath(
                path = fillerPath,
                color = fillerColor,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
            )
        }
    }
}
