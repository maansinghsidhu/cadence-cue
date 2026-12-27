@file:OptIn(ExperimentalComposeUiApi::class, ExperimentalMaterial3Api::class)

package com.northfield.cadencecue.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import com.northfield.cadencecue.BuildConfig
import com.northfield.cadencecue.R
import com.northfield.cadencecue.data.billing.AppTier
import com.northfield.cadencecue.domain.ThemeMode
import com.northfield.cadencecue.ui.CadenceUiState
import com.northfield.cadencecue.ui.theme.tabular

@Composable
fun SettingsSheet(
    state: CadenceUiState,
    onUpdateWpmZone: (Int, Int) -> Unit,
    onUpdateFontScale: (Float) -> Unit,
    onUpdateThemeMode: (ThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onToggleTestProPreview: (Boolean) -> Unit,
    onUpdateWatchlist: (List<String>) -> Unit,
    onOpenPaywall: () -> Unit,
    onRestorePurchases: () -> Unit,
    onGoogleSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        SettingsSheetContent(
            state = state,
            onUpdateWpmZone = onUpdateWpmZone,
            onUpdateFontScale = onUpdateFontScale,
            onUpdateThemeMode = onUpdateThemeMode,
            onToggleDynamicColor = onToggleDynamicColor,
            onToggleTestProPreview = onToggleTestProPreview,
            onUpdateWatchlist = onUpdateWatchlist,
            onOpenPaywall = onOpenPaywall,
            onRestorePurchases = onRestorePurchases,
            onGoogleSignIn = onGoogleSignIn,
            onSignOut = onSignOut,
            onSyncNow = onSyncNow,
            onOpenPrivacyPolicy = onOpenPrivacyPolicy,
        )
    }
}

@Composable
private fun SettingsSheetContent(
    state: CadenceUiState,
    onUpdateWpmZone: (Int, Int) -> Unit,
    onUpdateFontScale: (Float) -> Unit,
    onUpdateThemeMode: (ThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onToggleTestProPreview: (Boolean) -> Unit,
    onUpdateWatchlist: (List<String>) -> Unit,
    onOpenPaywall: () -> Unit,
    onRestorePurchases: () -> Unit,
    onGoogleSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .semantics { testTagsAsResourceId = true }
            .testTag("sheet_settings")
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineSmall)
        ProTierCard(tier = state.tier, onOpenPaywall = onOpenPaywall, onRestorePurchases = onRestorePurchases)
        WpmAndFontCard(
            minWpm = state.preferences.targetMinWpm,
            maxWpm = state.preferences.targetMaxWpm,
            fontScale = state.preferences.teleprompterFontScale,
            onUpdateWpmZone = onUpdateWpmZone,
            onUpdateFontScale = onUpdateFontScale,
        )
        AppearanceAndWatchlistCard(
            themeMode = state.preferences.themeMode,
            dynamicColor = state.preferences.useDynamicColor,
            testProPreview = state.preferences.debugProPreview,
            watchlist = state.preferences.customFillerWatchlist,
            onUpdateThemeMode = onUpdateThemeMode,
            onToggleDynamicColor = onToggleDynamicColor,
            onToggleTestProPreview = onToggleTestProPreview,
            onUpdateWatchlist = onUpdateWatchlist,
        )
        CloudSyncCard(state = state, onGoogleSignIn = onGoogleSignIn, onSignOut = onSignOut, onSyncNow = onSyncNow)
        OutlinedButton(
            onClick = onOpenPrivacyPolicy,
            modifier = Modifier.fillMaxWidth().testTag("btn_privacy_policy"),
        ) {
            Icon(Icons.Default.PrivacyTip, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.settings_privacy_policy))
        }
        Text(
            text = stringResource(R.string.settings_version_label, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.labelSmall.tabular(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Spacer(modifier = Modifier.height(14.dp))
    }
}

@Composable
private fun ProTierCard(
    tier: AppTier,
    onOpenPaywall: () -> Unit,
    onRestorePurchases: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Default.WorkspacePremium, contentDescription = null)
                Text(
                    text = stringResource(
                        if (tier == AppTier.PRO) R.string.pro_active_status else R.string.pro_free_status,
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("txt_tier_status"),
                )
            }
            Text(stringResource(R.string.pro_subtitle), style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onOpenPaywall,
                    modifier = Modifier.weight(1f).testTag("btn_upgrade_pro"),
                ) {
                    Text(stringResource(R.string.action_upgrade_pro))
                }
                OutlinedButton(
                    onClick = onRestorePurchases,
                    modifier = Modifier.weight(1f).testTag("btn_restore_purchases"),
                ) {
                    Text(stringResource(R.string.pro_restore_purchases))
                }
            }
        }
    }
}

@Composable
private fun WpmAndFontCard(
    minWpm: Int,
    maxWpm: Int,
    fontScale: Float,
    onUpdateWpmZone: (Int, Int) -> Unit,
    onUpdateFontScale: (Float) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.settings_pacing_header), style = MaterialTheme.typography.titleSmall)
            StepperSettingRow(
                label = stringResource(R.string.settings_target_zone),
                valueText = "$minWpm–$maxWpm WPM",
                onMinus = { onUpdateWpmZone(minWpm - 5, maxWpm - 5) },
                onPlus = { onUpdateWpmZone(minWpm + 5, maxWpm + 5) },
            )
            StepperSettingRow(
                label = stringResource(R.string.settings_font_scale),
                valueText = String.format(java.util.Locale.US, "%.1fx", fontScale),
                onMinus = { onUpdateFontScale(fontScale - 0.1f) },
                onPlus = { onUpdateFontScale(fontScale + 0.1f) },
            )
        }
    }
}

@Composable
private fun StepperSettingRow(
    label: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilledTonalIconButton(onClick = onMinus, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Remove, contentDescription = label)
            }
            Text(valueText, style = MaterialTheme.typography.labelLarge.tabular())
            FilledTonalIconButton(onClick = onPlus, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Add, contentDescription = label)
            }
        }
    }
}

@Composable
private fun AppearanceAndWatchlistCard(
    themeMode: ThemeMode,
    dynamicColor: Boolean,
    testProPreview: Boolean,
    watchlist: List<String>,
    onUpdateThemeMode: (ThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onToggleTestProPreview: (Boolean) -> Unit,
    onUpdateWatchlist: (List<String>) -> Unit,
) {
    var watchlistInput by remember(watchlist) { mutableStateOf(watchlist.joinToString(", ")) }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.settings_appearance_header), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = themeMode == mode,
                        onClick = { onUpdateThemeMode(mode) },
                        label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                    )
                }
            }
            SwitchRow(
                title = stringResource(R.string.settings_dynamic_color),
                subtitle = stringResource(R.string.settings_dynamic_color_desc),
                checked = dynamicColor,
                onCheckedChange = onToggleDynamicColor,
                tag = "switch_dynamic_color",
            )
            SwitchRow(
                title = stringResource(R.string.settings_test_pro_preview),
                subtitle = stringResource(R.string.settings_test_pro_preview_desc),
                checked = testProPreview,
                onCheckedChange = onToggleTestProPreview,
                tag = "switch_test_pro_preview",
            )
            OutlinedTextField(
                value = watchlistInput,
                onValueChange = {
                    watchlistInput = it
                    onUpdateWatchlist(it.split(',').map { w -> w.trim() })
                },
                label = { Text(stringResource(R.string.settings_watchlist_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("input_watchlist"),
            )
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag),
        )
    }
}

@Composable
private fun CloudSyncCard(
    state: CadenceUiState,
    onGoogleSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onSyncNow: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.settings_cloud_header), style = MaterialTheme.typography.titleSmall)
            Text(
                text = stringResource(R.string.settings_sync_offline_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.cloudSync.uid != null) {
                Text(
                    text = state.cloudSync.email ?: state.cloudSync.displayName.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = onSyncNow,
                        enabled = !state.cloudSync.isSyncing,
                        modifier = Modifier.weight(1f).testTag("btn_sync_now"),
                    ) {
                        Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.settings_sync_now))
                    }
                    OutlinedButton(onClick = onSignOut, modifier = Modifier.testTag("btn_sign_out")) {
                        Text(stringResource(R.string.settings_sign_out))
                    }
                }
            } else {
                FilledTonalButton(
                    onClick = onGoogleSignIn,
                    modifier = Modifier.fillMaxWidth().testTag("btn_google_signin"),
                ) {
                    Text(stringResource(R.string.settings_sign_in_google))
                }
            }
        }
    }
}
