@file:OptIn(ExperimentalComposeUiApi::class)

package com.northfield.cadencecue

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.northfield.cadencecue.data.billing.AppTier
import com.northfield.cadencecue.domain.ExportSanitizer
import com.northfield.cadencecue.domain.SpeechSegment
import com.northfield.cadencecue.superpower.QuickRehearsalTileService
import com.northfield.cadencecue.ui.CadenceUiState
import com.northfield.cadencecue.ui.CadenceViewModel
import com.northfield.cadencecue.ui.StudioDeck
import com.northfield.cadencecue.ui.screens.AiCritiqueSheet
import com.northfield.cadencecue.ui.screens.PaywallSheet
import com.northfield.cadencecue.ui.screens.ScriptEditorDialog
import com.northfield.cadencecue.ui.screens.ScriptLibrarySheet
import com.northfield.cadencecue.ui.screens.ScrubberDeckScreen
import com.northfield.cadencecue.ui.screens.SettingsSheet
import com.northfield.cadencecue.ui.screens.StudioStageScreen
import com.northfield.cadencecue.ui.theme.CadenceCueTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {
    private val viewModel: CadenceViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntentRoute(intent)
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            CadenceCueTheme(
                themeMode = state.preferences.themeMode,
                dynamicColor = state.preferences.useDynamicColor,
            ) {
                CadenceCueRoot(
                    activity = this,
                    viewModel = viewModel,
                    state = state,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntentRoute(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.account.refreshBillingOnResume()
    }

    private fun handleIntentRoute(intent: Intent?) {
        when (intent?.action) {
            QuickRehearsalTileService.ACTION_REVIEW_LAST_TAKE ->
                viewModel.switchDeck(StudioDeck.SCRUBBER)
            QuickRehearsalTileService.ACTION_INSTANT_REHEARSAL ->
                viewModel.switchDeck(StudioDeck.STAGE)
        }
    }
}

private class CadenceModalState {
    var showScriptsSheet by mutableStateOf(false)
    var editingScript by mutableStateOf<SpeechSegment?>(null)
    var showNewScriptDialog by mutableStateOf(false)
    var showSettingsSheet by mutableStateOf(false)
    var showPaywallSheet by mutableStateOf(false)
    var showAiCritiqueSheet by mutableStateOf(false)
}

@Composable
fun CadenceCueRoot(
    activity: ComponentActivity?,
    viewModel: CadenceViewModel,
    state: CadenceUiState,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHost = remember { SnackbarHostState() }
    val modals = remember { CadenceModalState() }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.studio.startLiveMicRehearsal()
        } else {
            scope.launch {
                snackbarHost.showSnackbar(context.getString(R.string.msg_mic_permission_hint))
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.export.importScriptsFromUri(uri) { res ->
                scope.launch {
                    val msg = res.fold(
                        onSuccess = { n -> context.getString(R.string.msg_import_success, n) },
                        onFailure = { context.getString(R.string.msg_import_error) },
                    )
                    snackbarHost.showSnackbar(msg)
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .semantics { testTagsAsResourceId = true },
    ) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHost) },
            topBar = {
                StudioTopBar(
                    activeDeck = state.activeDeck,
                    onSelectDeck = { viewModel.switchDeck(it) },
                    onOpenScripts = { modals.showScriptsSheet = true },
                    onOpenSettings = { modals.showSettingsSheet = true },
                )
            },
        ) { innerPadding ->
            StudioDeckRouter(
                state = state,
                viewModel = viewModel,
                modals = modals,
                snackbarHost = snackbarHost,
                scope = scope,
                onRequestMic = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding(),
            )
        }
    }

    CadenceModalsHost(
        activity = activity,
        viewModel = viewModel,
        state = state,
        modals = modals,
        snackbarHost = snackbarHost,
        scope = scope,
        onImportScriptsJson = { importJsonLauncher.launch(arrayOf("application/json", "text/plain")) },
    )
}

@Composable
private fun StudioDeckRouter(
    state: CadenceUiState,
    viewModel: CadenceViewModel,
    modals: CadenceModalState,
    snackbarHost: SnackbarHostState,
    scope: CoroutineScope,
    onRequestMic: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Box(modifier = modifier) {
        when (state.activeDeck) {
            StudioDeck.STAGE -> StudioStageScreen(
                state = state,
                onToggleHud = { viewModel.toggleHudCollapsed() },
                onSelectPreset = { preset ->
                    state.activeSpeech?.let { speech ->
                        viewModel.studio.saveSpeech(
                            speech.copy(
                                cuePreset = preset,
                                targetMinWpm = preset.defaultMinWpm,
                                targetMaxWpm = preset.defaultMaxWpm,
                                timeBudgetSeconds = preset.defaultBudgetSec,
                                updatedAtEpochMs = System.currentTimeMillis(),
                            ),
                        )
                    }
                },
                onRecordToggle = {
                    if (state.isRehearsing) {
                        viewModel.studio.stopRehearsalAndSave()
                    } else {
                        val hasMic = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO,
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasMic) {
                            if (!viewModel.studio.startLiveMicRehearsal()) {
                                viewModel.studio.startPracticeRun()
                            }
                        } else {
                            onRequestMic()
                        }
                    }
                },
                onPracticeRun = { viewModel.studio.startPracticeRun() },
                onEditScript = { modals.editingScript = state.activeSpeech },
                onOpenScrubber = { viewModel.switchDeck(StudioDeck.SCRUBBER) },
            )

            StudioDeck.SCRUBBER -> ScrubberDeckRoute(
                state = state,
                viewModel = viewModel,
                modals = modals,
                scope = scope,
                snackbarHost = snackbarHost,
            )
        }
    }
}

@Composable
private fun ScrubberDeckRoute(
    state: CadenceUiState,
    viewModel: CadenceViewModel,
    modals: CadenceModalState,
    scope: CoroutineScope,
    snackbarHost: SnackbarHostState,
) {
    val context = LocalContext.current
    ScrubberDeckScreen(
        state = state,
        onSelectTake = { viewModel.selectTake(it) },
        onDeleteTake = { viewModel.deleteTake(it) },
        onScrubMs = { viewModel.scrubToMs(it) },
        onExportText = {
            state.selectedTake?.let { take ->
                shareTextPayload(context, ExportSanitizer.buildPlainTextSummary(take), "text/plain")
            }
        },
        onExportCsv = {
            shareTextPayload(context, ExportSanitizer.buildCsvReport(state.takes), "text/csv")
        },
        onExportPdf = {
            if (state.tier == AppTier.PRO) {
                state.selectedTake?.let { take ->
                    scope.launch { sharePdfFile(context, viewModel.export.generatePdfScorecard(take)) }
                }
            } else {
                modals.showPaywallSheet = true
            }
        },
        onRunAiCritique = { take ->
            if (state.tier == AppTier.PRO) {
                viewModel.export.runAiCritique(take) { res ->
                    if (res.isSuccess) {
                        modals.showAiCritiqueSheet = true
                    } else {
                        scope.launch { snackbarHost.showSnackbar(context.getString(R.string.ai_offline_note)) }
                    }
                }
            } else {
                modals.showPaywallSheet = true
            }
        },
        onOpenAiSheet = { modals.showAiCritiqueSheet = true },
        onBackToStage = { viewModel.switchDeck(StudioDeck.STAGE) },
    )
}

@Composable
private fun StudioTopBar(
    activeDeck: StudioDeck,
    onSelectDeck: (StudioDeck) -> Unit,
    onOpenScripts: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TopBrandBarRow(onOpenScripts = onOpenScripts, onOpenSettings = onOpenSettings)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = activeDeck == StudioDeck.STAGE,
                    onClick = { onSelectDeck(StudioDeck.STAGE) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("tab_stage"),
                ) {
                    Text(stringResource(R.string.deck_stage))
                }
                SegmentedButton(
                    selected = activeDeck == StudioDeck.SCRUBBER,
                    onClick = { onSelectDeck(StudioDeck.SCRUBBER) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("tab_scrubber"),
                ) {
                    Text(stringResource(R.string.deck_scrubber))
                }
            }
        }
    }
}

@Composable
private fun TopBrandBarRow(
    onOpenScripts: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.app_tagline),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilledTonalButton(
                onClick = onOpenScripts,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("btn_open_scripts"),
            ) {
                Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
            }
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.size(48.dp).testTag("btn_open_settings"),
            ) {
                Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.settings_title))
            }
        }
    }
}

@Composable
private fun CadenceModalsHost(
    activity: ComponentActivity?,
    viewModel: CadenceViewModel,
    state: CadenceUiState,
    modals: CadenceModalState,
    snackbarHost: SnackbarHostState,
    scope: CoroutineScope,
    onImportScriptsJson: () -> Unit,
) {
    val context = LocalContext.current

    if (modals.showScriptsSheet) {
        ScriptLibrarySheet(
            speeches = state.speeches,
            activeSpeechId = state.activeSpeech?.id,
            onSelectSpeech = { viewModel.studio.selectSpeech(it) },
            onToggleFavorite = { speech ->
                viewModel.studio.saveSpeech(
                    speech.copy(isFavorite = !speech.isFavorite, updatedAtEpochMs = System.currentTimeMillis()),
                )
            },
            onDeleteSpeech = { viewModel.studio.deleteSpeech(it) },
            onCreateNew = {
                modals.showScriptsSheet = false
                modals.showNewScriptDialog = true
            },
            onExportJson = {
                shareTextPayload(context, viewModel.export.exportScriptsJson(), "application/json")
            },
            onImportJson = onImportScriptsJson,
            onDismiss = { modals.showScriptsSheet = false },
        )
    }

    if (modals.showNewScriptDialog || modals.editingScript != null) {
        ScriptEditorDialog(
            initialSpeech = modals.editingScript,
            onSave = { viewModel.studio.saveSpeech(it) },
            onDismiss = {
                modals.showNewScriptDialog = false
                modals.editingScript = null
            },
        )
    }

    CadenceAccountModals(activity, viewModel, state, modals, snackbarHost, scope)
}

@Composable
private fun CadenceAccountModals(
    activity: ComponentActivity?,
    viewModel: CadenceViewModel,
    state: CadenceUiState,
    modals: CadenceModalState,
    snackbarHost: SnackbarHostState,
    scope: CoroutineScope,
) {
    val context = LocalContext.current
    if (modals.showSettingsSheet) {
        SettingsSheet(
            state = state,
            onUpdateWpmZone = { minW, maxW -> viewModel.account.updateWpmZone(minW, maxW) },
            onUpdateFontScale = { viewModel.account.updateFontScale(it) },
            onUpdateThemeMode = { viewModel.account.updateDisplaySettings(mode = it) },
            onToggleDynamicColor = { viewModel.account.updateDisplaySettings(dynamicColor = it) },
            onToggleTestProPreview = { viewModel.account.updateDisplaySettings(proPreview = it) },
            onUpdateWatchlist = { viewModel.account.updateWatchlist(it) },
            onOpenPaywall = { modals.showPaywallSheet = true },
            onRestorePurchases = { viewModel.account.restorePurchases() },
            onGoogleSignIn = { activity?.let { viewModel.account.signInWithGoogle(it) } },
            onSignOut = { viewModel.account.signOut() },
            onSyncNow = {
                viewModel.account.syncCloudNow { res ->
                    scope.launch {
                        val msg = res.fold(
                            onSuccess = { n -> context.getString(R.string.msg_sync_complete, n) },
                            onFailure = { context.getString(R.string.msg_sync_requires_signin) },
                        )
                        snackbarHost.showSnackbar(msg)
                    }
                }
            },
            onOpenPrivacyPolicy = {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(BuildConfig.PRIVACY_POLICY_URL)))
                }
            },
            onDismiss = { modals.showSettingsSheet = false },
        )
    }
    if (modals.showPaywallSheet) {
        PaywallSheet(
            billing = state.billing,
            onSelectPlan = { productId -> activity?.let { viewModel.account.launchPurchase(it, productId) } },
            onRestore = { viewModel.account.restorePurchases() },
            onDismiss = { modals.showPaywallSheet = false },
        )
    }
    val critique = state.selectedTake?.aiCritique
    if (modals.showAiCritiqueSheet && critique != null) {
        AiCritiqueSheet(critique = critique, onDismiss = { modals.showAiCritiqueSheet = false })
    }
}

private fun shareTextPayload(
    context: Context,
    content: String,
    mimeType: String,
) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_TEXT, content)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.msg_export_ready)))
    }
}

private fun sharePdfFile(
    context: Context,
    file: File,
) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.msg_export_ready)))
    }
}
