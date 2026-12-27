package com.northfield.cadencecue.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.northfield.cadencecue.R
import com.northfield.cadencecue.domain.CuePreset
import com.northfield.cadencecue.domain.ExportSanitizer
import com.northfield.cadencecue.domain.SpeechSegment
import com.northfield.cadencecue.ui.CadenceUiState
import com.northfield.cadencecue.ui.components.LiveWpmArcCanvas
import com.northfield.cadencecue.ui.theme.StudioAmber
import com.northfield.cadencecue.ui.theme.StudioRushedError
import com.northfield.cadencecue.ui.theme.StudioTeal
import com.northfield.cadencecue.ui.theme.tabular

@Composable
fun StudioStageScreen(
    state: CadenceUiState,
    onToggleHud: () -> Unit,
    onSelectPreset: (CuePreset) -> Unit,
    onRecordToggle: () -> Unit,
    onPracticeRun: () -> Unit,
    onEditScript: () -> Unit,
    onOpenScrubber: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val speech = state.activeSpeech
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LiveHudOverlayCard(state = state, onToggleHud = onToggleHud)

        CuePresetStrip(
            selected = speech?.cuePreset ?: CuePreset.KEYNOTE,
            onSelectPreset = onSelectPreset,
        )

        TeleprompterCueCard(
            speech = speech,
            fontScale = state.preferences.teleprompterFontScale,
            scrollWordIndex = state.liveSnapshot.scrollWordIndex,
            isRehearsing = state.isRehearsing,
            modifier = Modifier.height(220.dp),
        )

        TransportDock(
            isRehearsing = state.isRehearsing,
            hasTakes = state.takes.isNotEmpty(),
            onRecordToggle = onRecordToggle,
            onPracticeRun = onPracticeRun,
            onEditScript = onEditScript,
            onOpenScrubber = onOpenScrubber,
        )
    }
}

@Composable
private fun LiveHudOverlayCard(
    state: CadenceUiState,
    onToggleHud: () -> Unit,
) {
    val snap = state.liveSnapshot
    val budgetSec = state.activeSpeech?.timeBudgetSeconds ?: 120
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            HudHeaderRow(
                title = state.activeSpeech?.title ?: stringResource(R.string.stage_default_title),
                minWpm = state.preferences.targetMinWpm,
                maxWpm = state.preferences.targetMaxWpm,
                elapsedMs = snap.elapsedMs,
                budgetSec = budgetSec,
                isCollapsed = state.isHudCollapsed,
                onToggleHud = onToggleHud,
            )
            AnimatedVisibility(visible = !state.isHudCollapsed) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    LiveWpmArcCanvas(
                        currentWpm = snap.currentWpm,
                        syllablesPerSec = snap.rollingSyllablesPerSec,
                        targetMinWpm = state.preferences.targetMinWpm,
                        targetMaxWpm = state.preferences.targetMaxWpm,
                        zone = snap.zone,
                    )
                    HudTelemetryColumn(
                        pauseRatio = snap.pauseRatioPercent,
                        fillerCount = snap.fillerCount,
                        rhetoricalPauses = snap.rhetoricalPauseCount,
                        rushedBursts = snap.rushedBurstCount,
                        modifier = Modifier.weight(1f).padding(start = 12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun HudHeaderRow(
    title: String,
    minWpm: Int,
    maxWpm: Int,
    elapsedMs: Long,
    budgetSec: Int,
    isCollapsed: Boolean,
    onToggleHud: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.hud_target_corridor, minWpm, maxWpm),
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = StudioTeal,
            )
        }
        Text(
            text = "${ExportSanitizer.formatTimestampMs(elapsedMs)} / " +
                ExportSanitizer.formatTimestampMs(budgetSec * 1000L),
            style = MaterialTheme.typography.labelMedium.tabular(),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.testTag("txt_timer_budget"),
        )
        IconButton(
            onClick = onToggleHud,
            modifier = Modifier.size(48.dp).testTag("btn_toggle_hud"),
        ) {
            Icon(
                imageVector = if (isCollapsed) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                contentDescription = stringResource(R.string.hud_collapse_toggle),
            )
        }
    }
}

@Composable
private fun HudTelemetryColumn(
    pauseRatio: Int,
    fillerCount: Int,
    rhetoricalPauses: Int,
    rushedBursts: Int,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MetricPillRow(
            label = stringResource(R.string.hud_pause_ratio),
            value = "$pauseRatio%",
            accent = StudioTeal,
            tag = "txt_live_pause_ratio",
        )
        MetricPillRow(
            label = stringResource(R.string.hud_fillers),
            value = fillerCount.toString(),
            accent = StudioAmber,
            tag = "txt_live_fillers",
        )
        MetricPillRow(
            label = stringResource(R.string.hud_rhetorical_pauses),
            value = rhetoricalPauses.toString(),
            accent = MaterialTheme.colorScheme.onSurface,
            tag = "txt_live_pauses",
        )
        MetricPillRow(
            label = stringResource(R.string.hud_rushed_bursts),
            value = rushedBursts.toString(),
            accent = if (rushedBursts > 0) StudioRushedError else MaterialTheme.colorScheme.onSurfaceVariant,
            tag = "txt_live_rushed",
        )
    }
}

@Composable
private fun MetricPillRow(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    tag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.tabular(),
            color = accent,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.testTag(tag),
        )
    }
}

@Composable
private fun CuePresetStrip(
    selected: CuePreset,
    onSelectPreset: (CuePreset) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CuePreset.entries.forEach { preset ->
            val labelRes = when (preset) {
                CuePreset.KEYNOTE -> R.string.preset_keynote
                CuePreset.STAR_INTERVIEW -> R.string.preset_star
                CuePreset.PITCH_DECK -> R.string.preset_pitch
                CuePreset.PODCAST -> R.string.preset_podcast
            }
            FilterChip(
                selected = selected == preset,
                onClick = { onSelectPreset(preset) },
                label = { Text(stringResource(labelRes)) },
                modifier = Modifier.testTag("chip_preset_${preset.name.lowercase()}"),
            )
        }
    }
}

@Composable
private fun TeleprompterCueCard(
    speech: SpeechSegment?,
    fontScale: Float,
    scrollWordIndex: Int,
    isRehearsing: Boolean,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    val body = speech?.scriptBody.orEmpty()
    val words = body.split(Regex("\\s+")).filter { it.isNotBlank() }

    LaunchedEffect(scrollWordIndex, isRehearsing) {
        if (isRehearsing && words.isNotEmpty() && scrollState.maxValue > 0) {
            val ratio = (scrollWordIndex.toFloat() / words.size.toFloat()).coerceIn(0f, 1f)
            scrollState.animateScrollTo((ratio * scrollState.maxValue).toInt())
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth().testTag("card_teleprompter"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(scrollState).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (words.isEmpty()) {
                Text(
                    text = stringResource(R.string.stage_empty_script),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val primaryColor = MaterialTheme.colorScheme.primary
                val normalColor = MaterialTheme.colorScheme.onSurface
                val dimColor = MaterialTheme.colorScheme.onSurfaceVariant
                val annotated = buildAnnotatedString {
                    words.forEachIndexed { index, word ->
                        val style = when {
                            isRehearsing && index == scrollWordIndex ->
                                SpanStyle(color = primaryColor, fontWeight = FontWeight.Bold)
                            isRehearsing && index < scrollWordIndex ->
                                SpanStyle(color = dimColor)
                            else -> SpanStyle(color = normalColor)
                        }
                        withStyle(style) { append(word) }
                        if (index < words.lastIndex) append(" ")
                    }
                }
                Text(
                    text = annotated,
                    fontSize = (20f * fontScale).sp,
                    lineHeight = (31f * fontScale).sp,
                    modifier = Modifier.testTag("txt_teleprompter_script"),
                )
            }
        }
    }
}

@Composable
private fun TransportDock(
    isRehearsing: Boolean,
    hasTakes: Boolean,
    onRecordToggle: () -> Unit,
    onPracticeRun: () -> Unit,
    onEditScript: () -> Unit,
    onOpenScrubber: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TransportPrimaryRow(
                isRehearsing = isRehearsing,
                onRecordToggle = onRecordToggle,
                onPracticeRun = onPracticeRun,
                onEditScript = onEditScript,
            )
            if (hasTakes && !isRehearsing) {
                OutlinedButton(
                    onClick = onOpenScrubber,
                    modifier = Modifier.fillMaxWidth().testTag("btn_open_scrubber"),
                ) {
                    Icon(Icons.Default.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.stage_review_latest))
                }
            }
        }
    }
}

@Composable
private fun TransportPrimaryRow(
    isRehearsing: Boolean,
    onRecordToggle: () -> Unit,
    onPracticeRun: () -> Unit,
    onEditScript: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(
            onClick = onRecordToggle,
            colors = if (isRehearsing) {
                ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            } else {
                ButtonDefaults.buttonColors()
            },
            modifier = Modifier.weight(1.2f).height(50.dp).testTag("btn_record_toggle"),
        ) {
            Icon(
                imageVector = if (isRehearsing) Icons.Default.Stop else Icons.Default.Mic,
                contentDescription = null,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(if (isRehearsing) R.string.stage_stop_take else R.string.stage_start_mic),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        FilledTonalButton(
            onClick = onPracticeRun,
            enabled = !isRehearsing,
            modifier = Modifier.weight(1f).height(50.dp).testTag("btn_practice_run"),
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null)
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.stage_practice_run),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        FilledTonalIconButton(
            onClick = onEditScript,
            modifier = Modifier.size(50.dp).testTag("btn_edit_script"),
        ) {
            Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.scripts_edit_title))
        }
    }
}
