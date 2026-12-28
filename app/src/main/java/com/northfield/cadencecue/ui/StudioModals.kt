package com.northfield.cadencecue.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import com.northfield.cadencecue.BuildConfig
import com.northfield.cadencecue.R
import com.northfield.cadencecue.data.billing.BillingPlanId
import com.northfield.cadencecue.domain.CuePreset
import com.northfield.cadencecue.domain.SpeechSegment
import com.northfield.cadencecue.domain.ThemeMode

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalLayoutApi::class,
    ExperimentalComposeUiApi::class,
)
@Composable
fun ScriptsLibrarySheet(
    uiState: CadenceUiState,
    onDismiss: () -> Unit,
    onSelectSpeech: (String) -> Unit,
    onOpenEditor: (SpeechSegment?) -> Unit,
    onSaveSpeech: (SpeechSegment) -> Unit,
    onDeleteSpeech: (String) -> Unit,
    onImportJson: () -> Unit,
    onExportJson: () -> Unit,
) {
    var pendingDeleteId by rememberSaveable { mutableStateOf<String?>(null) }
    val pendingDelete = pendingDeleteId?.let { id -> uiState.speeches.firstOrNull { it.id == id } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .semantics { testTagsAsResourceId = true }
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val editing = uiState.editingSpeech
            if (editing != null) {
                SpeechEditorForm(
                    initial = editing,
                    onSave = onSaveSpeech,
                    onCancel = {
                        onOpenEditor(null)
                        onDismiss()
                    },
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.scripts_sheet_title),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Button(
                        onClick = { onOpenEditor(null) },
                        modifier = Modifier.testTag("btn_new_script"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.btn_new_script))
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onImportJson,
                        modifier = Modifier.weight(1f).testTag("btn_import_json"),
                    ) {
                        Text(stringResource(R.string.btn_import_json))
                    }
                    OutlinedButton(
                        onClick = onExportJson,
                        modifier = Modifier.weight(1f).testTag("btn_export_json"),
                    ) {
                        Text(stringResource(R.string.btn_export_json))
                    }
                }

                uiState.speeches.forEachIndexed { idx, speech ->
                    val isSelected = speech.id == uiState.activeSpeech?.id
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("script_card_$idx"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = speech.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = stringResource(
                                        R.string.target_zone_label,
                                        speech.targetMinWpm,
                                        speech.targetMaxWpm,
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                            TextButton(
                                onClick = { onSelectSpeech(speech.id) },
                                modifier = Modifier.testTag("btn_load_script_$idx"),
                            ) {
                                Text(stringResource(R.string.btn_select_for_stage))
                            }
                            IconButton(onClick = { onOpenEditor(speech) }) {
                                Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.btn_edit_script))
                            }
                            if (uiState.speeches.size > 1) {
                                IconButton(onClick = { pendingDeleteId = speech.id }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.btn_delete))
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    pendingDelete?.let { victim ->
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = {
                Text(
                    text = stringResource(R.string.confirm_delete_title),
                    modifier = Modifier.semantics { testTagsAsResourceId = true },
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.confirm_delete_body, victim.title),
                    modifier = Modifier.semantics { testTagsAsResourceId = true },
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSpeech(victim.id)
                        pendingDeleteId = null
                    },
                    modifier = Modifier
                        .semantics { testTagsAsResourceId = true }
                        .testTag("btn_confirm_delete_script"),
                ) {
                    Text(stringResource(R.string.btn_delete))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDeleteId = null },
                    modifier = Modifier
                        .semantics { testTagsAsResourceId = true }
                        .testTag("btn_cancel_delete_script"),
                ) {
                    Text(stringResource(R.string.btn_cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpeechEditorForm(
    initial: SpeechSegment,
    onSave: (SpeechSegment) -> Unit,
    onCancel: () -> Unit,
) {
    var title by rememberSaveable(initial.id) { mutableStateOf(initial.title) }
    var body by rememberSaveable(initial.id) { mutableStateOf(initial.scriptBody) }
    var preset by rememberSaveable(initial.id) { mutableStateOf(initial.cuePreset) }
    var minWpm by rememberSaveable(initial.id) { mutableStateOf(initial.targetMinWpm) }
    var maxWpm by rememberSaveable(initial.id) { mutableStateOf(initial.targetMaxWpm) }

    Text(text = stringResource(R.string.btn_edit_script), style = MaterialTheme.typography.headlineSmall)
    OutlinedTextField(
        value = title,
        onValueChange = { title = it },
        label = { Text(stringResource(R.string.field_script_title)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("input_script_title"),
    )
    OutlinedTextField(
        value = body,
        onValueChange = { body = it },
        label = { Text(stringResource(R.string.field_script_body)) },
        minLines = 4,
        maxLines = 8,
        modifier = Modifier.fillMaxWidth().testTag("input_script_body"),
    )
    Text(text = stringResource(R.string.field_preset_label), style = MaterialTheme.typography.labelMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CuePreset.entries.forEach { item ->
            FilterChip(
                selected = preset == item,
                onClick = {
                    preset = item
                    minWpm = item.defaultMinWpm
                    maxWpm = item.defaultMaxWpm
                },
                label = {
                    Text(
                        stringResource(
                            when (item) {
                                CuePreset.KEYNOTE -> R.string.preset_keynote
                                CuePreset.STAR_INTERVIEW -> R.string.preset_star
                                CuePreset.PITCH_DECK -> R.string.preset_pitch
                                CuePreset.PODCAST -> R.string.preset_podcast
                            },
                        ),
                    )
                },
            )
        }
    }
    Text(
        text = stringResource(R.string.field_target_range, minWpm, maxWpm),
        style = MaterialTheme.typography.labelMedium,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.btn_cancel))
        }
        Button(
            onClick = {
                onSave(
                    initial.copy(
                        title = title.trim().ifBlank { "Studio Cue Card" },
                        scriptBody = body.trim(),
                        cuePreset = preset,
                        targetMinWpm = minWpm,
                        targetMaxWpm = maxWpm,
                    ),
                )
            },
            modifier = Modifier.weight(1f).testTag("btn_save_script"),
        ) {
            Text(stringResource(R.string.btn_save_script))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun PaywallBottomSheet(
    uiState: CadenceUiState,
    onDismiss: () -> Unit,
    onPurchasePlan: (Activity, BillingPlanId) -> Unit,
    onRestorePurchases: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .semantics { testTagsAsResourceId = true }
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(text = stringResource(R.string.paywall_title), style = MaterialTheme.typography.headlineSmall)
            Text(
                text = stringResource(R.string.paywall_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (uiState.entitlement.hasPendingPurchase) {
                Text(
                    text = stringResource(R.string.billing_pending_notice),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            uiState.entitlement.statusNotice?.let { code ->
                val resId = when (code) {
                    "store_unavailable", "product_unavailable" -> R.string.billing_store_unavailable
                    "restore_checked" -> R.string.billing_restore_checked
                    "purchase_canceled" -> R.string.billing_canceled_notice
                    else -> R.string.billing_error_notice
                }
                Text(
                    text = stringResource(resId),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }

            uiState.entitlement.offers.forEach { offer ->
                val titleRes = when (offer.plan) {
                    BillingPlanId.MONTHLY -> R.string.plan_monthly_title
                    BillingPlanId.YEARLY -> R.string.plan_yearly_title
                    BillingPlanId.LIFETIME -> R.string.plan_lifetime_title
                }
                val isHighlighted = offer.plan == BillingPlanId.YEARLY
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isHighlighted) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("plan_card_${offer.plan.name.lowercase()}"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(text = stringResource(titleRes), style = MaterialTheme.typography.titleMedium)
                                if (isHighlighted) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = RoundedCornerShape(6.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.plan_yearly_badge),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                            Text(text = offer.formattedPrice, style = MaterialTheme.typography.labelMedium)
                        }
                        Button(
                            onClick = { if (activity != null) onPurchasePlan(activity, offer.plan) },
                            modifier = Modifier.testTag("btn_buy_${offer.plan.name.lowercase()}"),
                        ) {
                            Text(stringResource(R.string.btn_subscribe_plan))
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onRestorePurchases,
                modifier = Modifier.fillMaxWidth().testTag("btn_restore_purchases"),
            ) {
                Text(stringResource(R.string.btn_restore_purchases))
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun SettingsBottomSheet(
    uiState: CadenceUiState,
    onDismiss: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onFontScaleChange: (Float) -> Unit,
    onGoogleSignIn: (Activity) -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    onToggleDebugProPreview: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .semantics { testTagsAsResourceId = true }
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(text = stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineSmall)
            Text(
                text = stringResource(R.string.settings_appearance_header),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    val labelRes = when (mode) {
                        ThemeMode.DARK -> R.string.theme_dark
                        ThemeMode.LIGHT -> R.string.theme_light
                        ThemeMode.SYSTEM -> R.string.theme_system
                    }
                    FilterChip(
                        selected = uiState.preferences.themeMode == mode,
                        onClick = { onThemeModeChange(mode) },
                        label = { Text(stringResource(labelRes)) },
                        modifier = Modifier.testTag("chip_theme_${mode.name.lowercase()}"),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.settings_dynamic_color), style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = uiState.preferences.useDynamicColor,
                    onCheckedChange = onDynamicColorChange,
                    modifier = Modifier.testTag("switch_dynamic_color"),
                )
            }

            Column {
                Text(
                    text = stringResource(R.string.settings_font_scale, uiState.preferences.teleprompterFontScale),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Slider(
                    value = uiState.preferences.teleprompterFontScale,
                    onValueChange = onFontScaleChange,
                    valueRange = 0.8f..1.6f,
                )
            }

            HorizontalDivider()
            Text(
                text = stringResource(R.string.settings_sync_header),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
            Text(
                text = stringResource(R.string.settings_sync_offline_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (uiState.cloudAccount.isSignedIn) {
                Text(
                    text = stringResource(
                        R.string.sync_signed_in_as,
                        uiState.cloudAccount.email ?: uiState.cloudAccount.displayName.orEmpty(),
                    ),
                    style = MaterialTheme.typography.labelMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onSyncNow, modifier = Modifier.weight(1f).testTag("btn_sync_now")) {
                        Text(stringResource(R.string.btn_sync_now))
                    }
                    OutlinedButton(onClick = onSignOut, modifier = Modifier.weight(1f).testTag("btn_sign_out")) {
                        Text(stringResource(R.string.btn_sign_out))
                    }
                }
            } else {
                OutlinedButton(
                    onClick = { if (activity != null) onGoogleSignIn(activity) },
                    enabled = uiState.cloudAccount.isFirebaseConfigured,
                    modifier = Modifier.fillMaxWidth().testTag("btn_google_signin"),
                ) {
                    Text(stringResource(R.string.btn_google_signin))
                }
            }

            if (BuildConfig.DEBUG) {
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.settings_debug_pro_toggle),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = uiState.entitlement.debugPreviewEnabled,
                        onCheckedChange = onToggleDebugProPreview,
                        modifier = Modifier.testTag("switch_debug_pro_preview"),
                    )
                }
            }

            TextButton(
                onClick = {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(BuildConfig.PRIVACY_POLICY_URL))
                    runCatching { context.startActivity(intent) }
                },
                modifier = Modifier.testTag("btn_privacy_policy"),
            ) {
                Text(stringResource(R.string.settings_privacy_policy))
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
