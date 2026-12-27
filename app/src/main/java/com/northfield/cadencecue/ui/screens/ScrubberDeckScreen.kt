package com.northfield.cadencecue.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.northfield.cadencecue.R
import com.northfield.cadencecue.data.billing.AppTier
import com.northfield.cadencecue.domain.DeliveryZone
import com.northfield.cadencecue.domain.ExportSanitizer
import com.northfield.cadencecue.domain.FillerHit
import com.northfield.cadencecue.domain.TakeSummary
import com.northfield.cadencecue.ui.CadenceUiState
import com.northfield.cadencecue.ui.components.CadenceWaveformTimelineCanvas
import com.northfield.cadencecue.ui.components.LiveWpmArcCanvas
import com.northfield.cadencecue.ui.theme.StudioAmber
import com.northfield.cadencecue.ui.theme.StudioTeal
import com.northfield.cadencecue.ui.theme.tabular

@Composable
fun ScrubberDeckScreen(
    state: CadenceUiState,
    onSelectTake: (String) -> Unit,
    onDeleteTake: (String) -> Unit,
    onScrubMs: (Long) -> Unit,
    onExportText: () -> Unit,
    onExportCsv: () -> Unit,
    onExportPdf: () -> Unit,
    onRunAiCritique: (TakeSummary) -> Unit,
    onOpenAiSheet: () -> Unit,
    onBackToStage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val take = state.selectedTake
    if (take == null) {
        ScrubberEmptyState(onBackToStage = onBackToStage, modifier = modifier)
        return
    }

    val activeBin = take.waveform.minByOrNull { kotlin.math.abs(it.timestampMs - state.playheadMs) }
    val displayWpm = activeBin?.wpmAtBin ?: take.averageWpm
    val displayZone = activeBin?.zone ?: DeliveryZone.SWEET_SPOT

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TakeSelectorRow(
            takes = state.takes,
            selectedTakeId = take.id,
            onSelectTake = onSelectTake,
            onDeleteTake = { onDeleteTake(take.id) },
        )

        SyncedScrubberCard(
            take = take,
            playheadMs = state.playheadMs,
            displayWpm = displayWpm,
            displayZone = displayZone,
            onScrubMs = onScrubMs,
        )

        FillerJumpChipsCard(
            fillers = take.fillers,
            onJumpToMs = onScrubMs,
        )

        DeliveryMetricsGrid(take = take)

        if (state.takes.size >= 2) {
            MultiTakeProgressionCard(takes = state.takes.take(8).reversed())
        }

        TranscriptAndExportCard(
            take = take,
            tier = state.tier,
            isGeneratingAi = state.isGeneratingAi,
            onExportText = onExportText,
            onExportCsv = onExportCsv,
            onExportPdf = onExportPdf,
            onRunAiCritique = { onRunAiCritique(take) },
            onOpenAiSheet = onOpenAiSheet,
        )

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun ScrubberEmptyState(
    onBackToStage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.scrubber_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.scrubber_empty_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(onClick = onBackToStage, modifier = Modifier.testTag("btn_back_to_stage")) {
                    Text(stringResource(R.string.scrubber_empty_cta))
                }
            }
        }
    }
}

@Composable
private fun TakeSelectorRow(
    takes: List<TakeSummary>,
    selectedTakeId: String,
    onSelectTake: (String) -> Unit,
    onDeleteTake: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            takes.forEachIndexed { idx, item ->
                FilterChip(
                    selected = item.id == selectedTakeId,
                    onClick = { onSelectTake(item.id) },
                    label = {
                        Text(
                            text = "#${takes.size - idx} · ${item.averageWpm} WPM",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                        )
                    },
                    modifier = Modifier.testTag("chip_take_$idx"),
                )
            }
        }
        IconButton(
            onClick = onDeleteTake,
            modifier = Modifier.size(48.dp).testTag("btn_delete_take"),
        ) {
            Icon(
                imageVector = Icons.Default.Delete,
                contentDescription = stringResource(R.string.action_delete),
            )
        }
    }
}

@Composable
private fun SyncedScrubberCard(
    take: TakeSummary,
    playheadMs: Long,
    displayWpm: Int,
    displayZone: DeliveryZone,
    onScrubMs: (Long) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                LiveWpmArcCanvas(
                    currentWpm = displayWpm,
                    syllablesPerSec = (displayWpm / 60f) * 1.48f,
                    targetMinWpm = take.targetMinWpm,
                    targetMaxWpm = take.targetMaxWpm,
                    zone = displayZone,
                )
                Column(
                    modifier = Modifier.weight(1f).padding(start = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = take.speechTitle,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${ExportSanitizer.formatTimestampMs(playheadMs)} / " +
                            ExportSanitizer.formatTimestampMs(take.durationMs),
                        style = MaterialTheme.typography.titleSmall.tabular(),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("txt_scrubber_playhead"),
                    )
                    Text(
                        text = stringResource(
                            R.string.scrubber_avg_peak,
                            take.averageWpm,
                            take.peakWpm,
                        ),
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            CadenceWaveformTimelineCanvas(
                waveform = take.waveform,
                fillers = take.fillers,
                durationMs = take.durationMs,
                playheadMs = playheadMs,
                onScrubMs = onScrubMs,
            )
        }
    }
}

@Composable
private fun FillerJumpChipsCard(
    fillers: List<FillerHit>,
    onJumpToMs: (Long) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.scrubber_filler_pins_header, fillers.size),
                style = MaterialTheme.typography.titleSmall,
            )
            if (fillers.isEmpty()) {
                Text(
                    text = stringResource(R.string.scrubber_zero_fillers),
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioTeal,
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    fillers.forEachIndexed { idx, hit ->
                        AssistChip(
                            onClick = { onJumpToMs(hit.timestampMs) },
                            label = {
                                Text(
                                    text = "\"${hit.phrase}\" @ ${ExportSanitizer.formatTimestampMs(hit.timestampMs)}",
                                    style = MaterialTheme.typography.labelMedium.tabular(),
                                    color = StudioAmber,
                                )
                            },
                            modifier = Modifier.testTag("chip_filler_$idx"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeliveryMetricsGrid(take: TakeSummary) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    label = stringResource(R.string.hud_pause_ratio),
                    value = "${take.pauseRatioPercent}%",
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = stringResource(R.string.hud_rhetorical_pauses),
                    value = "${take.rhetoricalPauseCount} / ${take.microPauseCount}",
                    modifier = Modifier.weight(1f),
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile(
                    label = stringResource(R.string.hud_rushed_bursts),
                    value = take.rushedBurstCount.toString(),
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = stringResource(R.string.scrubber_pitch_variance),
                    value = "${take.pitchVarianceScore}/100",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
            .padding(10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.tabular(),
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun MultiTakeProgressionCard(takes: List<TakeSummary>) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.scrubber_progression_header),
                style = MaterialTheme.typography.titleSmall,
            )
            Canvas(modifier = Modifier.fillMaxWidth().height(54.dp)) {
                val minW = 70f
                val maxW = 220f
                val path = Path()
                takes.forEachIndexed { idx, take ->
                    val x = if (takes.size <= 1) {
                        size.width / 2f
                    } else {
                        (idx.toFloat() / (takes.size - 1).toFloat()) * size.width
                    }
                    val norm = ((take.averageWpm - minW) / (maxW - minW)).coerceIn(0.05f, 0.95f)
                    val y = size.height * (1f - norm)
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    drawCircle(color = StudioAmber, radius = 4.dp.toPx(), center = Offset(x, y))
                }
                drawPath(
                    path = path,
                    color = StudioTeal,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }
    }
}

@Composable
private fun TranscriptAndExportCard(
    take: TakeSummary,
    tier: AppTier,
    isGeneratingAi: Boolean,
    onExportText: () -> Unit,
    onExportCsv: () -> Unit,
    onExportPdf: () -> Unit,
    onRunAiCritique: () -> Unit,
    onOpenAiSheet: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.scrubber_transcript_header),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = take.transcript.ifBlank { stringResource(R.string.scrubber_transcript_empty) },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ScrubberExportActions(
                tier = tier,
                hasCritique = take.aiCritique != null,
                isGeneratingAi = isGeneratingAi,
                onExportText = onExportText,
                onExportCsv = onExportCsv,
                onExportPdf = onExportPdf,
                onRunAiCritique = onRunAiCritique,
                onOpenAiSheet = onOpenAiSheet,
            )
        }
    }
}

@Composable
private fun ScrubberExportActions(
    tier: AppTier,
    hasCritique: Boolean,
    isGeneratingAi: Boolean,
    onExportText: () -> Unit,
    onExportCsv: () -> Unit,
    onExportPdf: () -> Unit,
    onRunAiCritique: () -> Unit,
    onOpenAiSheet: () -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(
            onClick = onExportText,
            modifier = Modifier.weight(1f).testTag("btn_export_text"),
        ) {
            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.export_text_btn), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        FilledTonalButton(
            onClick = onExportCsv,
            modifier = Modifier.weight(1f).testTag("btn_export_csv"),
        ) {
            Icon(Icons.Default.TableView, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.export_csv_btn), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = onExportPdf,
            modifier = Modifier.weight(1f).testTag("btn_export_pdf"),
        ) {
            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.export_pdf_btn), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Button(
            onClick = { if (hasCritique) onOpenAiSheet() else onRunAiCritique() },
            enabled = !isGeneratingAi,
            modifier = Modifier.weight(1f).testTag("btn_ai_critique"),
        ) {
            if (isGeneratingAi) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = stringResource(
                    if (tier == AppTier.PRO) R.string.ai_critique_btn else R.string.ai_critique_pro_btn,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
