package com.northfield.cadencecue.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.northfield.cadencecue.R
import com.northfield.cadencecue.domain.DeliveryZone
import com.northfield.cadencecue.domain.FillerHit
import com.northfield.cadencecue.domain.PauseType
import com.northfield.cadencecue.domain.WaveformBin
import com.northfield.cadencecue.ui.theme.StudioAmber
import com.northfield.cadencecue.ui.theme.StudioCueAccent
import com.northfield.cadencecue.ui.theme.StudioRushedError
import com.northfield.cadencecue.ui.theme.StudioSlateVariant
import com.northfield.cadencecue.ui.theme.StudioTeal
import com.northfield.cadencecue.ui.theme.tabular
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private const val MAX_WPM_SCALE = 240f

@Composable
fun LiveWpmArcCanvas(
    currentWpm: Int,
    syllablesPerSec: Float,
    targetMinWpm: Int,
    targetMaxWpm: Int,
    zone: DeliveryZone,
    modifier: Modifier = Modifier,
) {
    val normalizedWpm = (currentWpm.toFloat() / MAX_WPM_SCALE).coerceIn(0f, 1f)
    val animatedSweep by animateFloatAsState(
        targetValue = normalizedWpm,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.72f),
        label = "wpmNeedle",
    )
    val zoneColor = when (zone) {
        DeliveryZone.SWEET_SPOT -> StudioTeal
        DeliveryZone.RUSHED -> StudioRushedError
        DeliveryZone.TOO_SLOW -> StudioAmber
        DeliveryZone.SILENCE -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Box(
        modifier = modifier.size(164.dp, 128.dp).testTag("canvas_wpm_arc"),
        contentAlignment = Alignment.Center,
    ) {
        WpmTachometerArc(
            animatedSweep = animatedSweep,
            targetMinWpm = targetMinWpm,
            targetMaxWpm = targetMaxWpm,
            zoneColor = zoneColor,
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 18.dp),
        ) {
            Text(
                text = currentWpm.toString(),
                style = MaterialTheme.typography.displaySmall.tabular(),
                color = zoneColor,
                modifier = Modifier.testTag("txt_live_wpm"),
            )
            Text(
                text = stringResource(R.string.hud_wpm_unit, syllablesPerSec),
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun WpmTachometerArc(
    animatedSweep: Float,
    targetMinWpm: Int,
    targetMaxWpm: Int,
    zoneColor: Color,
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier = Modifier.fillMaxSize()) {
        val stroke = 11.dp.toPx()
        val inset = stroke / 2f + 6.dp.toPx()
        val diameter = minOf(size.width, size.height * 1.25f) - inset * 2f
        val left = (size.width - diameter) / 2f
        val top = 8.dp.toPx()
        val arcSize = Size(diameter, diameter)
        val topLeft = Offset(left, top)

        drawArc(
            color = trackColor,
            startAngle = 150f,
            sweepAngle = 240f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )

        val minRatio = (targetMinWpm / MAX_WPM_SCALE).coerceIn(0f, 0.9f)
        val maxRatio = (targetMaxWpm / MAX_WPM_SCALE).coerceIn(minRatio + 0.05f, 1f)
        drawArc(
            color = StudioTeal.copy(alpha = 0.38f),
            startAngle = 150f + minRatio * 240f,
            sweepAngle = (maxRatio - minRatio) * 240f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke + 4.dp.toPx(), cap = StrokeCap.Butt),
        )

        drawArc(
            color = zoneColor,
            startAngle = 150f,
            sweepAngle = 240f * animatedSweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )

        val center = Offset(left + diameter / 2f, top + diameter / 2f)
        val needleDeg = 150.0 + (240.0 * animatedSweep)
        val needleRad = needleDeg * PI / 180.0
        val tip = Offset(
            x = center.x + ((diameter / 2f) * cos(needleRad)).toFloat(),
            y = center.y + ((diameter / 2f) * sin(needleRad)).toFloat(),
        )
        drawCircle(color = StudioCueAccent, radius = 6.dp.toPx(), center = tip)
    }
}

@Composable
fun CadenceWaveformTimelineCanvas(
    waveform: List<WaveformBin>,
    fillers: List<FillerHit>,
    durationMs: Long,
    playheadMs: Long,
    onScrubMs: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val safeDuration = max(durationMs, 1_000L)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(StudioSlateVariant.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .testTag("canvas_cadence_timeline")
                .pointerInput(safeDuration) {
                    detectTapGestures { offset ->
                        val ratio = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onScrubMs((ratio * safeDuration).toLong())
                    }
                }
                .pointerInput(safeDuration) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val ratio = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onScrubMs((ratio * safeDuration).toLong())
                    }
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawWaveformBins(waveform, safeDuration)
                drawFillerPins(fillers, safeDuration)
                val playX = ((playheadMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)) * size.width
                drawLine(
                    color = Color.White,
                    start = Offset(playX, 0f),
                    end = Offset(playX, size.height),
                    strokeWidth = 2.5.dp.toPx(),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.scrubber_legend_teal),
                style = MaterialTheme.typography.labelSmall,
                color = StudioTeal,
            )
            Text(
                text = stringResource(R.string.scrubber_legend_rushed),
                style = MaterialTheme.typography.labelSmall,
                color = StudioRushedError,
            )
            Text(
                text = stringResource(R.string.scrubber_legend_filler),
                style = MaterialTheme.typography.labelSmall,
                color = StudioAmber,
            )
        }
    }
}

private fun DrawScope.drawWaveformBins(
    waveform: List<WaveformBin>,
    safeDuration: Long,
) {
    if (waveform.isEmpty()) return
    val slotWidth = (size.width / waveform.size.coerceAtLeast(1)).coerceAtLeast(3f)
    val midY = size.height * 0.56f
    waveform.forEachIndexed { index, bin ->
        val x = if (safeDuration > 0L) {
            (bin.timestampMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f) * (size.width - slotWidth)
        } else {
            index * slotWidth
        }
        if (bin.pauseType == PauseType.RHETORICAL_PAUSE) {
            drawRect(
                color = StudioTeal.copy(alpha = 0.16f),
                topLeft = Offset(x, 6.dp.toPx()),
                size = Size(slotWidth.coerceAtLeast(4.dp.toPx()), size.height - 12.dp.toPx()),
            )
        }
        val halfH = (bin.energyNormalized.coerceIn(0.08f, 1f) * (size.height * 0.36f))
        val barColor = when (bin.zone) {
            DeliveryZone.SWEET_SPOT -> StudioTeal
            DeliveryZone.RUSHED -> StudioRushedError
            DeliveryZone.TOO_SLOW -> StudioAmber
            DeliveryZone.SILENCE -> Color(0xFF4C566A)
        }
        drawLine(
            color = barColor,
            start = Offset(x + slotWidth / 2f, midY - halfH),
            end = Offset(x + slotWidth / 2f, midY + halfH),
            strokeWidth = (slotWidth * 0.65f).coerceIn(2.dp.toPx(), 7.dp.toPx()),
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawFillerPins(
    fillers: List<FillerHit>,
    safeDuration: Long,
) {
    fillers.forEach { hit ->
        val x = ((hit.timestampMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)) * size.width
        drawLine(
            color = StudioAmber.copy(alpha = 0.75f),
            start = Offset(x, 12.dp.toPx()),
            end = Offset(x, size.height - 4.dp.toPx()),
            strokeWidth = 1.5.dp.toPx(),
        )
        drawCircle(
            color = StudioAmber,
            radius = 5.dp.toPx(),
            center = Offset(x, 10.dp.toPx()),
        )
    }
}
