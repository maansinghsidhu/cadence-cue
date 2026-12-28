package com.northfield.cadencecue.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.northfield.cadencecue.R
import com.northfield.cadencecue.domain.ExportSanitizer
import com.northfield.cadencecue.domain.FillerHit
import com.northfield.cadencecue.domain.TakeSummary
import com.northfield.cadencecue.ui.components.CadenceWaveformTimelineCanvas
import com.northfield.cadencecue.ui.components.LiveWpmArcCanvas
import com.northfield.cadencecue.ui.components.MultiTakeTrendCanvas
import com.northfield.cadencecue.ui.theme.CadenceMonoNumericMedium

@Composable
fun PostTakeScrubberScreen(
    uiState: CadenceUiState,
    viewModel: CadenceCueViewModel,
    onSharePlainText: () -> Unit,
    onExportCsv: () -> Unit,
    onExportPdf: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedTake = uiState.selectedTake
    if (selectedTake == null) {
        EmptyTakesState(onOpenStudio = { viewModel.switchMode(StudioMode.STAGE) }, modifier = modifier)
        return
    }

    val (playheadWpm, playheadZone) = viewModel.computeZoneAtTimestamp(selectedTake, uiState.scrubTimestampMs)
    val playheadLabel = zoneLabelFor(playheadZone)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        TakeHistoryStrip(
            takes = uiState.takes,
            selectedTakeId = selectedTake.id,
            onSelectTake = viewModel::selectTake,
        )
        Spacer(modifier = Modifier.height(10.dp))

        ScrubberDeckCard(
            take = selectedTake,
            playheadMs = uiState.scrubTimestampMs,
            playheadWpm = playheadWpm,
            playheadZoneLabel = playheadLabel,
            onScrubToMs = viewModel::scrubToTimestamp,
            onFillerTap = viewModel::jumpToFillerMarker,
        )
        Spacer(modifier = Modifier.height(12.dp))

        TabRow(selectedTabIndex = uiState.reviewTab.ordinal) {
            Tab(
                selected = uiState.reviewTab == ReviewTab.TIMELINE_AND_FILLERS,
                onClick = { viewModel.selectReviewTab(ReviewTab.TIMELINE_AND_FILLERS) },
                text = {
                    Text(
                        stringResource(R.string.tab_timeline_transcript),
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                    )
                },
                modifier = Modifier.testTag("tab_timeline_fillers"),
            )
            Tab(
                selected = uiState.reviewTab == ReviewTab.AI_CRITIQUE,
                onClick = { viewModel.selectReviewTab(ReviewTab.AI_CRITIQUE) },
                text = {
                    Text(
                        stringResource(R.string.tab_ai_critique),
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                    )
                },
                modifier = Modifier.testTag("tab_ai_critique"),
            )
            Tab(
                selected = uiState.reviewTab == ReviewTab.PROGRESSION,
                onClick = { viewModel.selectReviewTab(ReviewTab.PROGRESSION) },
                text = {
                    Text(
                        stringResource(R.string.tab_progression),
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                    )
                },
                modifier = Modifier.testTag("tab_progression"),
            )
        }
        Spacer(modifier = Modifier.height(12.dp))

        when (uiState.reviewTab) {
            ReviewTab.TIMELINE_AND_FILLERS -> TimelineAndFillersTab(
                take = selectedTake,
                playheadMs = uiState.scrubTimestampMs,
                selectedFiller = uiState.selectedFillerHit,
                isPro = uiState.isPro,
                onJumpToFiller = viewModel::jumpToFillerMarker,
                onSharePlainText = onSharePlainText,
                onExportCsv = onExportCsv,
                onExportPdf = onExportPdf,
            )
            ReviewTab.AI_CRITIQUE -> AiCritiqueTab(
                uiState = uiState,
                take = selectedTake,
                onRunAi = viewModel::runAiCritiqueOnSelectedTake,
                onApplyBreathCues = viewModel::applyBreathCuesToSpeech,
                onUnlockPro = viewModel::openPaywallSheet,
                onJumpToMs = viewModel::jumpToTimestamp,
            )
            ReviewTab.PROGRESSION -> ProgressionTab(
                uiState = uiState,
                onAddWatchlistPhrase = viewModel::addCustomFillerPhrase,
                onRemoveWatchlistPhrase = viewModel::removeCustomFillerPhrase,
                onUnlockPro = viewModel::openPaywallSheet,
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
private fun EmptyTakesState(onOpenStudio: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = stringResource(R.string.empty_takes_title), style = MaterialTheme.typography.headlineSmall)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.empty_takes_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onOpenStudio, modifier = Modifier.testTag("btn_empty_open_studio")) {
            Text(text = stringResource(R.string.btn_go_to_studio))
        }
    }
}

@Composable
private fun TakeHistoryStrip(
    takes: List<TakeSummary>,
    selectedTakeId: String,
    onSelectTake: (String) -> Unit,
) {
    Column {
        Text(
            text = stringResource(R.string.take_selector_label, takes.size),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            takes.take(12).forEachIndexed { idx, take ->
                FilterChip(
                    selected = take.id == selectedTakeId,
                    onClick = { onSelectTake(take.id) },
                    label = {
                        Text(
                            text = "#${takes.size - idx} · ${take.averageWpm} WPM",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    },
                    modifier = Modifier.testTag("chip_take_$idx"),
                )
            }
        }
    }
}

@Composable
private fun ScrubberDeckCard(
    take: TakeSummary,
    playheadMs: Long,
    playheadWpm: Int,
    playheadZoneLabel: String,
    onScrubToMs: (Long) -> Unit,
    onFillerTap: (FillerHit) -> Unit,
) {
    val a11yGauge = stringResource(R.string.a11y_wpm_gauge, playheadWpm, playheadZoneLabel)
    val a11yWave = stringResource(R.string.a11y_waveform_timeline, take.fillers.size)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = take.speechTitle,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(8.dp))
            LiveWpmArcCanvas(
                currentWpm = playheadWpm,
                targetMinWpm = take.targetMinWpm,
                targetMaxWpm = take.targetMaxWpm,
                syllablesPerSec = (playheadWpm / 60f) * 1.48f,
                zoneLabel = playheadZoneLabel,
                wpmUnitLabel = stringResource(R.string.wpm_unit),
                accessibilitySummary = a11yGauge,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KpiPill(stringResource(R.string.metric_avg_wpm), "${take.averageWpm}", Modifier.weight(1f))
                KpiPill(stringResource(R.string.metric_pause_ratio), "${take.pauseRatioPercent}%", Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KpiPill(stringResource(R.string.metric_fillers), "${take.fillerCount}", Modifier.weight(1f))
                KpiPill(stringResource(R.string.metric_rushed_bursts), "${take.rushedBurstCount}", Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(12.dp))
            CadenceWaveformTimelineCanvas(
                waveform = take.waveform,
                fillers = take.fillers,
                durationMs = take.durationMs,
                playheadMs = playheadMs,
                onScrubToMs = onScrubToMs,
                onFillerMarkerTap = onFillerTap,
                accessibilitySummary = a11yWave,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = stringResource(
                        R.string.playhead_timestamp,
                        ExportSanitizer.formatTimestampMs(playheadMs),
                        ExportSanitizer.formatTimestampMs(take.durationMs),
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("playhead_timestamp_label"),
                )
                Text(
                    text = stringResource(R.string.scrubber_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun KpiPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = value, style = CadenceMonoNumericMedium)
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimelineAndFillersTab(
    take: TakeSummary,
    playheadMs: Long,
    selectedFiller: FillerHit?,
    isPro: Boolean,
    onJumpToFiller: (FillerHit) -> Unit,
    onSharePlainText: () -> Unit,
    onExportCsv: () -> Unit,
    onExportPdf: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.filler_pins_header, take.fillers.size),
            style = MaterialTheme.typography.titleMedium,
        )
        if (take.fillers.isEmpty()) {
            Text(
                text = stringResource(R.string.no_fillers_detected),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                take.fillers.forEachIndexed { idx, hit ->
                    FilterChip(
                        selected = selectedFiller?.id == hit.id,
                        onClick = { onJumpToFiller(hit) },
                        label = {
                            Text(
                                text = "\"${hit.phrase}\" @ ${ExportSanitizer.formatTimestampMs(hit.timestampMs)}",
                                style = MaterialTheme.typography.labelSmall,
                            )
                        },
                        modifier = Modifier.testTag("filler_marker_chip_$idx"),
                    )
                }
            }
        }

        TranscriptCard(take = take, playheadMs = playheadMs, selectedFiller = selectedFiller)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onSharePlainText,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_share_summary"),
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.btn_share_summary), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = onExportCsv,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_export_csv"),
            ) {
                Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.btn_export_csv), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Button(
            onClick = onExportPdf,
            modifier = Modifier.fillMaxWidth().testTag("btn_export_pdf"),
        ) {
            Icon(
                imageVector = if (isPro) Icons.Rounded.PictureAsPdf else Icons.Rounded.Lock,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.btn_export_pdf))
        }
    }
}

@Composable
private fun TranscriptCard(
    take: TakeSummary,
    playheadMs: Long,
    selectedFiller: FillerHit?,
) {
    val words = take.transcript.split(Regex("\\s+")).filter { it.isNotBlank() }
    val activeIdx = if (words.isEmpty()) {
        -1
    } else {
        selectedFiller?.wordIndex ?: ((playheadMs.toFloat() / take.durationMs.coerceAtLeast(1L)) * words.size)
            .toInt()
            .coerceIn(0, words.lastIndex)
    }

    val highlightColor = MaterialTheme.colorScheme.primary
    val baseColor = MaterialTheme.colorScheme.onSurface
    val annotated = buildAnnotatedString {
        words.forEachIndexed { idx, w ->
            val isFocus = idx == activeIdx
            withStyle(
                SpanStyle(
                    color = if (isFocus) highlightColor else baseColor,
                    fontWeight = if (isFocus) FontWeight.Bold else FontWeight.Normal,
                ),
            ) {
                append(w)
            }
            if (idx < words.lastIndex) append(' ')
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().testTag("post_take_transcript_card"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = stringResource(R.string.transcript_header),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            if (words.isEmpty()) {
                Text(
                    text = stringResource(R.string.transcript_empty_fallback),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(text = annotated, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun AiCritiqueTab(
    uiState: CadenceUiState,
    take: TakeSummary,
    onRunAi: () -> Unit,
    onApplyBreathCues: () -> Unit,
    onUnlockPro: () -> Unit,
    onJumpToMs: (Long) -> Unit,
) {
    if (!uiState.isPro) {
        ProGateCard(
            body = stringResource(R.string.pro_locked_ai_body),
            onUnlockPro = onUnlockPro,
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(
            onClick = onRunAi,
            enabled = !uiState.isAnalyzingAi,
            modifier = Modifier.fillMaxWidth().testTag("btn_run_ai_critique"),
        ) {
            if (uiState.isAnalyzingAi) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.ai_analyzing))
            } else {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.btn_run_ai_critique))
            }
        }

        val critique = take.aiCritique ?: return@Column
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().testTag("ai_critique_result_card"),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.ai_score_label, critique.pacingScore),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    AssistChip(
                        onClick = {},
                        label = {
                            Text(
                                stringResource(
                                    if (critique.generatedByCloudAi) {
                                        R.string.ai_cloud_badge
                                    } else {
                                        R.string.ai_offline_badge
                                    },
                                ),
                            )
                        },
                    )
                }
                Text(text = critique.overallVerdict, style = MaterialTheme.typography.bodyMedium)

                Text(
                    text = stringResource(R.string.ai_rushed_flags_header),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                critique.rushedSections.forEach { flag ->
                    Surface(
                        onClick = { onJumpToMs(take.durationMs / 2L) },
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "${flag.label} (${flag.timestampRange})",
                                style = MaterialTheme.typography.labelMedium,
                            )
                            Text(text = flag.diagnosis, style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = flag.coachingCue,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.ai_breath_script_header),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Text(text = critique.annotatedScriptWithBreathCues, style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(
                    onClick = onApplyBreathCues,
                    modifier = Modifier.fillMaxWidth().testTag("btn_apply_breath_cues"),
                ) {
                    Text(stringResource(R.string.btn_apply_breath_cues))
                }

                Text(
                    text = stringResource(R.string.ai_star_rewrite_header),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Text(text = critique.tightenedStarRewrite, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProgressionTab(
    uiState: CadenceUiState,
    onAddWatchlistPhrase: (String) -> Unit,
    onRemoveWatchlistPhrase: (String) -> Unit,
    onUnlockPro: () -> Unit,
) {
    if (!uiState.isPro) {
        ProGateCard(
            body = stringResource(R.string.pro_locked_trends_body),
            onUnlockPro = onUnlockPro,
        )
        return
    }

    var newPhrase by rememberSaveable { mutableStateOf("") }
    val chartA11y = stringResource(R.string.a11y_trend_chart, uiState.takes.size)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = stringResource(R.string.progression_chart_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.progression_legend),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(8.dp))
                MultiTakeTrendCanvas(takes = uiState.takes, accessibilitySummary = chartA11y)
            }
        }

        if (uiState.fillerBenchmarks.isNotEmpty()) {
            Text(text = stringResource(R.string.filler_benchmarks_header), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                uiState.fillerBenchmarks.take(8).forEach { bench ->
                    AssistChip(
                        onClick = {},
                        label = { Text("\"${bench.phrase}\" ×${bench.totalOccurrences}") },
                    )
                }
            }
        }

        Text(text = stringResource(R.string.custom_watchlist_header), style = MaterialTheme.typography.titleMedium)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = newPhrase,
                onValueChange = { newPhrase = it },
                label = { Text(stringResource(R.string.custom_watchlist_hint)) },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("input_watchlist_phrase"),
            )
            Button(
                onClick = {
                    onAddWatchlistPhrase(newPhrase)
                    newPhrase = ""
                },
                modifier = Modifier.testTag("btn_add_watchlist_phrase"),
            ) {
                Text(stringResource(R.string.btn_add_phrase))
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            uiState.preferences.customFillerWatchlist.forEach { phrase ->
                InputChip(
                    selected = true,
                    onClick = { onRemoveWatchlistPhrase(phrase) },
                    label = { Text(phrase) },
                )
            }
        }
    }
}

@Composable
private fun ProGateCard(body: String, onUnlockPro: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth().testTag("pro_gate_card"),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.pro_locked_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Button(
                onClick = onUnlockPro,
                modifier = Modifier.fillMaxWidth().testTag("btn_unlock_pro_inline"),
            ) {
                Text(stringResource(R.string.btn_unlock_pro))
            }
        }
    }
}
