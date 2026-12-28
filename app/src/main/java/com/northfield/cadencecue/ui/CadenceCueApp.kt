package com.northfield.cadencecue.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.northfield.cadencecue.R
import com.northfield.cadencecue.domain.ExportSanitizer
import com.northfield.cadencecue.ui.theme.CadenceCueTheme

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun CadenceCueApp(viewModel: CadenceCueViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onResumeLifecycle()
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.startLiveMicRehearsal(hasAudioPermission = granted)
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val maxPlusOne = ExportSanitizer.MAX_IMPORT_BYTES + 1
                    val bytes = stream.readBytes()
                    if (bytes.size >= maxPlusOne) {
                        bytes.copyOf(maxPlusOne)
                    } else {
                        bytes
                    }
                }
            }.getOrNull()?.let { viewModel.importScriptsFromBytes(it) }
        }
    }

    val resolvedNotice = resolveSnackbarMessage(uiState.snackbarNotice)
    LaunchedEffect(resolvedNotice) {
        if (resolvedNotice != null) {
            snackbarHostState.showSnackbar(resolvedNotice)
            viewModel.dismissSnackbar()
        }
    }

    CadenceCueTheme(
        themeMode = uiState.preferences.themeMode,
        useDynamicColor = uiState.preferences.useDynamicColor,
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .semantics { testTagsAsResourceId = true },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                StudioTopBar(
                    mode = uiState.mode,
                    isPro = uiState.isPro,
                    onSelectMode = viewModel::switchMode,
                    onOpenScripts = viewModel::openScriptsSheet,
                    onOpenSettings = viewModel::openSettingsSheet,
                    onOpenPaywall = viewModel::openPaywallSheet,
                )
            },
        ) { innerPadding ->
            val contentModifier = Modifier.fillMaxSize().padding(innerPadding)
            when (uiState.mode) {
                StudioMode.STAGE -> StudioStageScreen(
                    uiState = uiState,
                    onToggleHud = viewModel::toggleHudExpanded,
                    onStartLiveMic = {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO,
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            viewModel.startLiveMicRehearsal(hasAudioPermission = true)
                        } else {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    onStartDemoRun = { viewModel.startGuidedSimulationRehearsal() },
                    onTogglePause = viewModel::togglePauseRehearsal,
                    onFinishTake = viewModel::finishActiveRehearsal,
                    onOpenScriptEditor = viewModel::openEditorForSpeech,
                    onAdjustTargetWpm = viewModel::adjustTargetWpm,
                    modifier = contentModifier,
                )
                StudioMode.POST_TAKE_REVIEW -> PostTakeScrubberScreen(
                    uiState = uiState,
                    viewModel = viewModel,
                    onSharePlainText = {
                        viewModel.buildPlainTextShareIntent()?.let { intent ->
                            context.startActivity(Intent.createChooser(intent, null))
                        }
                    },
                    onExportCsv = {
                        viewModel.buildCsvExportIntent()?.let { intent ->
                            context.startActivity(Intent.createChooser(intent, null))
                        }
                    },
                    onExportPdf = {
                        viewModel.exportPdfScorecard { intent ->
                            context.startActivity(Intent.createChooser(intent, null))
                        }
                    },
                    modifier = contentModifier,
                )
            }
        }

        if (uiState.showScriptsSheet) {
            ScriptsLibrarySheet(
                uiState = uiState,
                onDismiss = viewModel::closeScriptsSheet,
                onSelectSpeech = viewModel::selectActiveSpeech,
                onOpenEditor = viewModel::openEditorForSpeech,
                onSaveSpeech = viewModel::saveEditedSpeech,
                onDeleteSpeech = viewModel::deleteSpeech,
                onImportJson = { importJsonLauncher.launch(arrayOf("application/json", "text/*")) },
                onExportJson = {
                    viewModel.exportScriptsJsonIntent { intent ->
                        context.startActivity(Intent.createChooser(intent, null))
                    }
                },
            )
        }

        if (uiState.showPaywallSheet) {
            PaywallBottomSheet(
                uiState = uiState,
                onDismiss = {
                    viewModel.clearBillingNotice()
                    viewModel.closePaywallSheet()
                },
                onPurchasePlan = viewModel::purchasePlan,
                onRestorePurchases = viewModel::restorePurchases,
            )
        }

        if (uiState.showSettingsSheet) {
            SettingsBottomSheet(
                uiState = uiState,
                onDismiss = viewModel::closeSettingsSheet,
                onThemeModeChange = viewModel::setThemeMode,
                onDynamicColorChange = viewModel::setDynamicColor,
                onFontScaleChange = viewModel::setTeleprompterFontScale,
                onGoogleSignIn = viewModel::signInWithGoogle,
                onSyncNow = viewModel::syncCloudNow,
                onSignOut = viewModel::signOutCloud,
                onToggleDebugProPreview = viewModel::setDebugProPreview,
            )
        }
    }
}

@Composable
private fun StudioTopBar(
    mode: StudioMode,
    isPro: Boolean,
    onSelectMode: (StudioMode) -> Unit,
    onOpenScripts: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPaywall: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth().statusBarsPadding(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        onClick = onOpenPaywall,
                        color = if (isPro) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("btn_pro_badge"),
                    ) {
                        Text(
                            text = stringResource(
                                if (isPro) R.string.badge_pro_active else R.string.badge_upgrade_pro,
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isPro) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                    IconButton(onClick = onOpenScripts, modifier = Modifier.testTag("btn_open_scripts")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.LibraryBooks,
                            contentDescription = stringResource(R.string.cd_open_scripts),
                        )
                    }
                    IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("btn_open_settings")) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.cd_open_settings),
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = mode == StudioMode.STAGE,
                    onClick = { onSelectMode(StudioMode.STAGE) },
                    label = { Text(stringResource(R.string.mode_studio_stage)) },
                    modifier = Modifier.weight(1f).testTag("nav_mode_stage"),
                )
                FilterChip(
                    selected = mode == StudioMode.POST_TAKE_REVIEW,
                    onClick = { onSelectMode(StudioMode.POST_TAKE_REVIEW) },
                    label = { Text(stringResource(R.string.mode_post_take_scrubber)) },
                    modifier = Modifier.weight(1f).testTag("nav_mode_scrubber"),
                )
                Spacer(modifier = Modifier.width(0.dp))
            }
        }
    }
}

@Composable
private fun resolveSnackbarMessage(code: String?): String? {
    if (code == null) return null
    return when {
        code == "mic_fallback" -> stringResource(R.string.mic_fallback_notice)
        code == "saved_cue" -> stringResource(R.string.status_saved_cue)
        code == "cues_applied" -> stringResource(R.string.status_cues_applied)
        code == "sync_err" -> stringResource(R.string.sync_error_msg)
        code.startsWith("sync_ok:") -> {
            val count = code.substringAfter(':').toIntOrNull() ?: 0
            stringResource(R.string.sync_success_msg, count)
        }
        code.startsWith("imported:") -> {
            val count = code.substringAfter(':').toIntOrNull() ?: 0
            stringResource(R.string.status_imported_count, count)
        }
        code.startsWith("import_err:") -> {
            stringResource(R.string.status_import_error, code.substringAfter(':'))
        }
        else -> null
    }
}
