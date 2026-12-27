@file:OptIn(ExperimentalComposeUiApi::class, ExperimentalMaterial3Api::class)

package com.northfield.cadencecue.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.northfield.cadencecue.R
import com.northfield.cadencecue.data.billing.BillingUiState
import com.northfield.cadencecue.domain.CuePreset
import com.northfield.cadencecue.domain.DeliveryCritique
import com.northfield.cadencecue.domain.SpeechSegment
import com.northfield.cadencecue.ui.theme.StudioAmber
import com.northfield.cadencecue.ui.theme.StudioTeal
import com.northfield.cadencecue.ui.theme.tabular
import java.util.UUID

@Composable
fun ScriptLibrarySheet(
    speeches: List<SpeechSegment>,
    activeSpeechId: String?,
    onSelectSpeech: (String) -> Unit,
    onToggleFavorite: (SpeechSegment) -> Unit,
    onDeleteSpeech: (String) -> Unit,
    onCreateNew: () -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .semantics { testTagsAsResourceId = true }
                .testTag("sheet_scripts")
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.scripts_library_title), style = MaterialTheme.typography.titleMedium)
                FilledTonalButton(onClick = onCreateNew, modifier = Modifier.testTag("btn_new_script")) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.scripts_new_cta))
                }
            }
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(speeches, key = { it.id }) { speech ->
                    ScriptRowCard(
                        speech = speech,
                        isSelected = speech.id == activeSpeechId,
                        canDelete = speeches.size > 1,
                        onSelect = {
                            onSelectSpeech(speech.id)
                            onDismiss()
                        },
                        onToggleFavorite = { onToggleFavorite(speech) },
                        onDelete = { onDeleteSpeech(speech.id) },
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onExportJson,
                    modifier = Modifier.weight(1f).testTag("btn_export_scripts_json"),
                ) {
                    Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.scripts_export_json))
                }
                OutlinedButton(
                    onClick = onImportJson,
                    modifier = Modifier.weight(1f).testTag("btn_import_scripts_json"),
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.scripts_import_json))
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ScriptRowCard(
    speech: SpeechSegment,
    isSelected: Boolean,
    canDelete: Boolean,
    onSelect: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .testTag("script_item_${speech.id}"),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = speech.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${speech.targetMinWpm}-${speech.targetMaxWpm} WPM · ${speech.timeBudgetSeconds}s",
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (isSelected) {
                Icon(Icons.Default.Check, contentDescription = null, tint = StudioTeal)
            }
            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = if (speech.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = speech.title,
                    tint = if (speech.isFavorite) StudioAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (canDelete) {
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.action_delete))
                }
            }
        }
    }
}

@Composable
fun ScriptEditorDialog(
    initialSpeech: SpeechSegment?,
    onSave: (SpeechSegment) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember { mutableStateOf(initialSpeech?.title.orEmpty()) }
    var body by remember { mutableStateOf(initialSpeech?.scriptBody.orEmpty()) }
    var minWpm by remember { mutableIntStateOf(initialSpeech?.targetMinWpm ?: 125) }
    var maxWpm by remember { mutableIntStateOf(initialSpeech?.targetMaxWpm ?: 155) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(
                    if (initialSpeech == null) R.string.scripts_new_cta else R.string.scripts_edit_title,
                ),
                modifier = Modifier.semantics { testTagsAsResourceId = true },
            )
        },
        text = {
            ScriptEditorBody(
                title = title,
                body = body,
                minWpm = minWpm,
                maxWpm = maxWpm,
                onTitleChange = { title = it },
                onBodyChange = { body = it },
                onAdjustWpm = { delta ->
                    minWpm = (minWpm + delta).coerceIn(80, 200)
                    maxWpm = (maxWpm + delta).coerceAtLeast(minWpm + 20)
                },
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val now = System.currentTimeMillis()
                    val result = (initialSpeech ?: SpeechSegment(
                        id = "speech_${UUID.randomUUID().toString().take(8)}",
                        title = "",
                        scriptBody = "",
                        cuePreset = CuePreset.KEYNOTE,
                    )).copy(
                        title = title.trim().ifBlank { "Untitled Cue" },
                        scriptBody = body.trim().ifBlank {
                            "Anchor your opening sentence, pause briefly, and state the core metric."
                        },
                        targetMinWpm = minWpm,
                        targetMaxWpm = maxWpm,
                        updatedAtEpochMs = now,
                    )
                    onSave(result)
                    onDismiss()
                },
                modifier = Modifier.testTag("btn_save_script"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun ScriptEditorBody(
    title: String,
    body: String,
    minWpm: Int,
    maxWpm: Int,
    onTitleChange: (String) -> Unit,
    onBodyChange: (String) -> Unit,
    onAdjustWpm: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { testTagsAsResourceId = true }
            .testTag("dialog_script_editor"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = onTitleChange,
            label = { Text(stringResource(R.string.scripts_field_title)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("input_script_title"),
        )
        OutlinedTextField(
            value = body,
            onValueChange = onBodyChange,
            label = { Text(stringResource(R.string.scripts_field_body)) },
            minLines = 3,
            maxLines = 5,
            modifier = Modifier.fillMaxWidth().testTag("input_script_body"),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "$minWpm-$maxWpm WPM",
                style = MaterialTheme.typography.labelLarge.tabular(),
                color = StudioTeal,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { onAdjustWpm(-5) }) { Text("-5") }
                TextButton(onClick = { onAdjustWpm(5) }) { Text("+5") }
            }
        }
    }
}

@Composable
fun PaywallSheet(
    billing: BillingUiState,
    onSelectPlan: (String) -> Unit,
    onRestore: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .semantics { testTagsAsResourceId = true }
                .testTag("sheet_paywall")
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = StudioAmber)
                Text(
                    text = stringResource(R.string.pro_title),
                    style = MaterialTheme.typography.headlineSmall,
                )
            }
            Text(stringResource(R.string.pro_subtitle), style = MaterialTheme.typography.bodyMedium)
            Text("• ${stringResource(R.string.pro_feature_ai)}", style = MaterialTheme.typography.bodySmall)
            Text("• ${stringResource(R.string.pro_feature_sync)}", style = MaterialTheme.typography.bodySmall)
            Text("• ${stringResource(R.string.pro_feature_pdf)}", style = MaterialTheme.typography.bodySmall)
            Text("• ${stringResource(R.string.pro_feature_trends)}", style = MaterialTheme.typography.bodySmall)
            PaywallActionButtons(
                billing = billing,
                onSelectPlan = onSelectPlan,
                onRestore = onRestore,
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun PaywallActionButtons(
    billing: BillingUiState,
    onSelectPlan: (String) -> Unit,
    onRestore: () -> Unit,
) {
    val yearlyPrice = billing.offers
        .firstOrNull { it.productId == BillingUiState.PRODUCT_YEARLY }?.formattedPrice ?: "$27.99/yr"
    val monthlyPrice = billing.offers
        .firstOrNull { it.productId == BillingUiState.PRODUCT_MONTHLY }?.formattedPrice ?: "$4.99/mo"
    val lifetimePrice = billing.offers
        .firstOrNull { it.productId == BillingUiState.PRODUCT_LIFETIME }?.formattedPrice ?: "$49.99"

    Button(
        onClick = { onSelectPlan(BillingUiState.PRODUCT_YEARLY) },
        modifier = Modifier.fillMaxWidth().testTag("btn_plan_yearly"),
    ) {
        Text(
            text = "$yearlyPrice · ${stringResource(R.string.pro_plan_yearly_badge)}",
            style = MaterialTheme.typography.labelLarge.tabular(),
        )
    }
    FilledTonalButton(
        onClick = { onSelectPlan(BillingUiState.PRODUCT_MONTHLY) },
        modifier = Modifier.fillMaxWidth().testTag("btn_plan_monthly"),
    ) {
        Text(
            text = "$monthlyPrice · ${stringResource(R.string.pro_plan_monthly)}",
            style = MaterialTheme.typography.labelLarge.tabular(),
        )
    }
    OutlinedButton(
        onClick = { onSelectPlan(BillingUiState.PRODUCT_LIFETIME) },
        modifier = Modifier.fillMaxWidth().testTag("btn_plan_lifetime"),
    ) {
        Text(
            text = "$lifetimePrice · ${stringResource(R.string.pro_plan_lifetime)}",
            style = MaterialTheme.typography.labelLarge.tabular(),
        )
    }
    TextButton(onClick = onRestore, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.pro_restore_purchases))
    }
    if (billing.isPendingPurchase) {
        Text(
            text = stringResource(R.string.pro_billing_pending),
            style = MaterialTheme.typography.bodySmall,
            color = StudioAmber,
        )
    }
    billing.statusMessage?.let {
        Text(
            text = stringResource(R.string.pro_billing_unavailable),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary,
        )
    }
}

@Composable
fun AiCritiqueSheet(
    critique: DeliveryCritique,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .semantics { testTagsAsResourceId = true }
                .testTag("sheet_ai_critique")
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = StudioAmber)
                Text(
                    text = stringResource(R.string.ai_critique_title, critique.pacingScore),
                    style = MaterialTheme.typography.titleMedium.tabular(),
                )
            }
            Text(text = critique.overallVerdict, style = MaterialTheme.typography.bodyMedium)
            critique.rushedSections.forEach { flag ->
                CritiqueFlagCard(flag)
            }
            Text(stringResource(R.string.ai_breath_script_header), style = MaterialTheme.typography.titleSmall)
            Text(
                text = critique.annotatedScriptWithBreathCues,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(stringResource(R.string.ai_star_rewrite_header), style = MaterialTheme.typography.titleSmall)
            Text(
                text = critique.tightenedStarRewrite,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!critique.generatedByCloudAi) {
                Text(
                    text = stringResource(R.string.ai_offline_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun CritiqueFlagCard(flag: com.northfield.cadencecue.domain.CritiqueSectionFlag) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "${flag.label} · ${flag.timestampRange}",
                style = MaterialTheme.typography.labelLarge.tabular(),
                color = StudioAmber,
            )
            Text(text = flag.diagnosis, style = MaterialTheme.typography.bodySmall)
            Text(text = flag.coachingCue, style = MaterialTheme.typography.bodySmall, color = StudioTeal)
        }
    }
}
