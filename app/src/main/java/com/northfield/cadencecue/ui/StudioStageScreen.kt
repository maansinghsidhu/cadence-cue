package com.northfield.cadencecue.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.northfield.cadencecue.data.audio.RehearsalSource
import com.northfield.cadencecue.domain.DeliveryZone
import com.northfield.cadencecue.domain.SpeechSegment
import com.northfield.cadencecue.ui.components.LiveWpmArcCanvas
import com.northfield.cadencecue.ui.theme.BrandCueAmber
import com.northfield.cadencecue.ui.theme.CadenceMonoNumericMedium
import java.util.concurrent.TimeUnit

@Composable
fun StudioStageScreen(
    uiState: CadenceUiState,
    onToggleHud: () -> Unit,
    onStartLiveMic: () -> Unit,
    onStartDemoRun: () -> Unit,
    onTogglePause: () -> Unit,
    onFinishTake: () -> Unit,
    onOpenScriptEditor: (SpeechSegment?) -> Unit,
    onAdjustTargetWpm: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeSpeech = uiState.activeSpeech
    val snap = uiState.liveSnapshot
    val isActive = uiState.rehearsalSource != RehearsalSource.IDLE
    val minWpm = activeSpeech?.targetMinWpm ?: uiState.preferences.targetMinWpm
    val maxWpm = activeSpeech?.targetMaxWpm ?: uiState.preferences.targetMaxWpm

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        if (isActive) {
            ActiveSourceBanner(isLiveMic = uiState.rehearsalSource == RehearsalSource.LIVE_MICROPHONE)
            Spacer(modifier = Modifier.height(8.dp))
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            StudioHudOverlayCard(
                uiState = uiState,
                minWpm = minWpm,
                maxWpm = maxWpm,
                onToggleHud = onToggleHud,
                onAdjustTargetWpm = onAdjustTargetWpm,
            )
            Spacer(modifier = Modifier.height(12.dp))
            TeleprompterCueCard(
                speech = activeSpeech,
                fontScale = uiState.preferences.teleprompterFontScale,
                scrollWordIndex = snap.scrollWordIndex,
                isRehearsing = isActive,
                onEditClick = { onOpenScriptEditor(activeSpeech) },
            )
            Spacer(modifier = Modifier.height(16.dp))
        }

        StudioTransportDock(
            isActive = isActive,
            isPaused = uiState.isRehearsalPaused,
            onStartLiveMic = onStartLiveMic,
            onStartDemoRun = onStartDemoRun,
            onTogglePause = onTogglePause,
            onFinishTake = onFinishTake,
        )
    }
}

@Composable
private fun ActiveSourceBanner(isLiveMic: Boolean) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().testTag("active_rehearsal_banner"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(BrandCueAmber, RoundedCornerShape(4.dp)),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(
                    if (isLiveMic) R.string.live_mic_active_banner else R.string.demo_take_active_banner,
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

@Composable
private fun StudioHudOverlayCard(
    uiState: CadenceUiState,
    minWpm: Int,
    maxWpm: Int,
    onToggleHud: () -> Unit,
    onAdjustTargetWpm: (Int, Int) -> Unit,
) {
    val snap = uiState.liveSnapshot
    val zoneLabel = zoneLabelFor(snap.zone)
    val gaugeA11y = stringResource(R.string.a11y_wpm_gauge, snap.currentWpm, zoneLabel)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = uiState.activeSpeech?.title ?: stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("active_speech_title"),
                    )
                    Text(
                        text = stringResource(R.string.target_zone_label, minWpm, maxWpm),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.testTag("target_wpm_badge"),
                    )
                }
                uiState.activeSpeech?.upcomingAtEpochMs?.let { epoch ->
                    CountdownChip(epochMs = epoch)
                }
                IconButton(
                    onClick = onToggleHud,
                    modifier = Modifier.testTag("btn_toggle_hud"),
                ) {
                    Icon(
                        imageVector = if (uiState.isHudExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = stringResource(
                            if (uiState.isHudExpanded) R.string.hud_collapse else R.string.hud_expand,
                        ),
                    )
                }
            }

            AnimatedVisibility(visible = uiState.isHudExpanded) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    LiveWpmArcCanvas(
                        currentWpm = snap.currentWpm,
                        targetMinWpm = minWpm,
                        targetMaxWpm = maxWpm,
                        syllablesPerSec = snap.rollingSyllablesPerSec,
                        zoneLabel = zoneLabel,
                        wpmUnitLabel = stringResource(R.string.wpm_unit),
                        accessibilitySummary = gaugeA11y,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StudioMetricCell(
                            label = stringResource(R.string.metric_pause_ratio),
                            value = "${snap.pauseRatioPercent}%",
                            modifier = Modifier.weight(1f),
                        )
                        StudioMetricCell(
                            label = stringResource(R.string.metric_rhetorical_pauses),
                            value = snap.rhetoricalPauseCount.toString(),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StudioMetricCell(
                            label = stringResource(R.string.metric_fillers),
                            value = snap.fillerCount.toString(),
                            modifier = Modifier.weight(1f),
                        )
                        StudioMetricCell(
                            label = stringResource(R.string.metric_pitch_var),
                            value = snap.pitchVarianceScore.toString(),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = { onAdjustTargetWpm(-5, -5) },
                            modifier = Modifier.testTag("btn_target_slower"),
                        ) {
                            Text("-5 WPM", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { onAdjustTargetWpm(5, 5) },
                            modifier = Modifier.testTag("btn_target_faster"),
                        ) {
                            Text("+5 WPM", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CountdownChip(epochMs: Long) {
    val diff = epochMs - System.currentTimeMillis()
    val days = TimeUnit.MILLISECONDS.toDays(diff).toInt()
    val label = if (days <= 0) {
        stringResource(R.string.countdown_pill_today)
    } else {
        stringResource(R.string.countdown_pill_days, days)
    }
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.padding(end = 4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun StudioMetricCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = CadenceMonoNumericMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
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

@Composable
private fun TeleprompterCueCard(
    speech: SpeechSegment?,
    fontScale: Float,
    scrollWordIndex: Int,
    isRehearsing: Boolean,
    onEditClick: () -> Unit,
) {
    val budgetSec = speech?.timeBudgetSeconds ?: 120
    val body = speech?.scriptBody.orEmpty()
    val words = body.split(Regex("\\s+")).filter { it.isNotBlank() }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val baseColor = MaterialTheme.colorScheme.onSurface
    val spokenColor = MaterialTheme.colorScheme.onSurfaceVariant

    val styledScript = buildAnnotatedString {
        words.forEachIndexed { idx, word ->
            val isBreath = word.contains("[BREATH", ignoreCase = true)
            val color = when {
                isBreath -> secondaryColor
                isRehearsing && idx < scrollWordIndex -> spokenColor
                isRehearsing && idx == scrollWordIndex -> primaryColor
                else -> baseColor
            }
            val weight = if (isBreath || (isRehearsing && idx == scrollWordIndex)) {
                FontWeight.Bold
            } else {
                FontWeight.Normal
            }
            withStyle(SpanStyle(color = color, fontWeight = weight)) {
                append(word)
            }
            if (idx < words.lastIndex) append(' ')
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth().testTag("teleprompter_cue_card"),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.teleprompter_header),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(
                            R.string.teleprompter_budget,
                            budgetSec / 60,
                            budgetSec % 60,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(
                        onClick = onEditClick,
                        modifier = Modifier.testTag("btn_edit_script"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = stringResource(R.string.btn_edit_script))
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = styledScript,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = (18f * fontScale).sp,
                    lineHeight = (28f * fontScale).sp,
                ),
            )
        }
    }
}

@Composable
private fun StudioTransportDock(
    isActive: Boolean,
    isPaused: Boolean,
    onStartLiveMic: () -> Unit,
    onStartDemoRun: () -> Unit,
    onTogglePause: () -> Unit,
    onFinishTake: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(top = 8.dp, bottom = 10.dp),
    ) {
        if (!isActive) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onStartLiveMic,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier.weight(1.2f).heightIn(min = 52.dp).testTag("btn_start_live_mic"),
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.btn_start_live_mic),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                FilledTonalButton(
                    onClick = onStartDemoRun,
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("btn_start_demo_run"),
                ) {
                    Icon(Icons.Rounded.Speed, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.btn_start_demo_take),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onTogglePause,
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("btn_pause_resume_take"),
                ) {
                    Icon(
                        imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = null,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(if (isPaused) R.string.btn_resume_take else R.string.btn_pause_take),
                    )
                }
                Button(
                    onClick = onFinishTake,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                    ),
                    modifier = Modifier.weight(1.2f).heightIn(min = 52.dp).testTag("btn_finish_take"),
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.btn_finish_take))
                }
            }
        }
    }
}

@Composable
fun zoneLabelFor(zone: DeliveryZone): String = when (zone) {
    DeliveryZone.SWEET_SPOT -> stringResource(R.string.zone_sweet_spot)
    DeliveryZone.RUSHED -> stringResource(R.string.zone_rushed)
    DeliveryZone.TOO_SLOW -> stringResource(R.string.zone_too_slow)
    DeliveryZone.SILENCE -> stringResource(R.string.zone_silence)
}
