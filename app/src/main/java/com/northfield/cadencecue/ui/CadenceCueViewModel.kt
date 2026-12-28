package com.northfield.cadencecue.ui

import android.app.Activity
import android.app.Application
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.northfield.cadencecue.CadenceCueApplication
import com.northfield.cadencecue.data.audio.LiveAudioCoachController
import com.northfield.cadencecue.data.audio.RehearsalSource
import com.northfield.cadencecue.data.billing.AppTier
import com.northfield.cadencecue.data.billing.BillingPlanId
import com.northfield.cadencecue.data.billing.EntitlementState
import com.northfield.cadencecue.data.export.PdfScorecardExporter
import com.northfield.cadencecue.data.local.FillerBenchmarkEntity
import com.northfield.cadencecue.data.local.UserPreferences
import com.northfield.cadencecue.data.sync.CloudAccountState
import com.northfield.cadencecue.domain.CuePreset
import com.northfield.cadencecue.domain.DeliveryZone
import com.northfield.cadencecue.domain.ExportSanitizer
import com.northfield.cadencecue.domain.FillerHit
import com.northfield.cadencecue.domain.LiveCadenceSnapshot
import com.northfield.cadencecue.domain.SpeechSegment
import com.northfield.cadencecue.domain.TakeSummary
import com.northfield.cadencecue.domain.ThemeMode
import com.northfield.cadencecue.superpower.QuickRehearsalTileService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

enum class StudioMode {
    STAGE,
    POST_TAKE_REVIEW,
}

enum class ReviewTab {
    TIMELINE_AND_FILLERS,
    AI_CRITIQUE,
    PROGRESSION,
}

data class CadenceUiState(
    val mode: StudioMode = StudioMode.STAGE,
    val reviewTab: ReviewTab = ReviewTab.TIMELINE_AND_FILLERS,
    val speeches: List<SpeechSegment> = emptyList(),
    val activeSpeech: SpeechSegment? = null,
    val takes: List<TakeSummary> = emptyList(),
    val selectedTake: TakeSummary? = null,
    val scrubTimestampMs: Long = 0L,
    val selectedFillerHit: FillerHit? = null,
    val fillerBenchmarks: List<FillerBenchmarkEntity> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
    val liveSnapshot: LiveCadenceSnapshot = LiveCadenceSnapshot(),
    val rehearsalSource: RehearsalSource = RehearsalSource.IDLE,
    val isRehearsalPaused: Boolean = false,
    val isHudExpanded: Boolean = true,
    val entitlement: EntitlementState = EntitlementState(),
    val cloudAccount: CloudAccountState = CloudAccountState(),
    val isAnalyzingAi: Boolean = false,
    val showScriptsSheet: Boolean = false,
    val showPaywallSheet: Boolean = false,
    val showSettingsSheet: Boolean = false,
    val editingSpeech: SpeechSegment? = null,
    val snackbarNotice: String? = null,
) {
    val isPro: Boolean get() = entitlement.tier == AppTier.PRO
}

class CadenceCueViewModel(
    application: Application,
    private val savedStateHandle: SavedStateHandle,
) : AndroidViewModel(application) {

    constructor(application: Application) : this(application, SavedStateHandle())

    private val app = application as CadenceCueApplication
    private val prefsRepo = app.preferencesRepository
    private val cadenceRepo = app.cadenceRepository
    private val entitlementRepo = app.entitlementRepository
    private val aiCoachService = app.aiCoachService
    private val cloudSyncRepo = app.cloudSyncRepository
    private val audioCoach = LiveAudioCoachController(application, viewModelScope)

    private val localNavState = MutableStateFlow(restoreNavState(savedStateHandle))

    val uiState: StateFlow<CadenceUiState> = combine(
        cadenceRepo.speechesFlow,
        cadenceRepo.takesFlow,
        cadenceRepo.fillerBenchmarksFlow,
        prefsRepo.preferencesFlow,
        localNavState,
    ) { speeches, takes, benchmarks, prefs, nav ->
        val activeSpeech = speeches.firstOrNull { it.id == prefs.activeSpeechId } ?: speeches.firstOrNull()
        val selectedTake = takes.firstOrNull { it.id == nav.selectedTakeId } ?: takes.firstOrNull()
        CadenceUiState(
            mode = nav.mode,
            reviewTab = nav.reviewTab,
            speeches = speeches,
            activeSpeech = activeSpeech,
            takes = takes,
            selectedTake = selectedTake,
            scrubTimestampMs = nav.scrubTimestampMs.coerceIn(0L, selectedTake?.durationMs ?: 1_000L),
            selectedFillerHit = nav.selectedFillerHit,
            fillerBenchmarks = benchmarks,
            preferences = prefs,
            isHudExpanded = nav.isHudExpanded,
            isAnalyzingAi = nav.isAnalyzingAi,
            showScriptsSheet = nav.showScriptsSheet,
            showPaywallSheet = nav.showPaywallSheet,
            showSettingsSheet = nav.showSettingsSheet,
            editingSpeech = nav.editingSpeech,
            snackbarNotice = nav.snackbarNotice,
        )
    }.combine(audioCoach.snapshot) { base, snap ->
        base.copy(liveSnapshot = snap)
    }.combine(audioCoach.source) { base, source ->
        base.copy(rehearsalSource = source)
    }.combine(audioCoach.isPaused) { base, paused ->
        base.copy(isRehearsalPaused = paused)
    }.combine(entitlementRepo.state) { base, ent ->
        base.copy(entitlement = ent)
    }.combine(cloudSyncRepo.accountState) { base, cloud ->
        base.copy(cloudAccount = cloud)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CadenceUiState(),
    )

    init {
        viewModelScope.launch {
            cadenceRepo.ensureSeededDefaults()
        }
    }

    fun handleLaunchIntentAction(action: String?) {
        when (action) {
            QuickRehearsalTileService.ACTION_INSTANT_REHEARSAL -> {
                updateNav { it.copy(mode = StudioMode.STAGE, isHudExpanded = true) }
                startGuidedSimulationRehearsal()
            }
            QuickRehearsalTileService.ACTION_REVIEW_LAST_TAKE -> {
                updateNav {
                    it.copy(
                        mode = StudioMode.POST_TAKE_REVIEW,
                        reviewTab = ReviewTab.TIMELINE_AND_FILLERS,
                    )
                }
            }
        }
    }

    fun onResumeLifecycle() {
        entitlementRepo.refreshPurchasesOnResume()
        cloudSyncRepo.refreshAccountState()
    }

    fun switchMode(mode: StudioMode) {
        updateNav { it.copy(mode = mode) }
    }

    fun selectReviewTab(tab: ReviewTab) {
        updateNav { it.copy(reviewTab = tab) }
    }

    fun toggleHudExpanded() {
        updateNav { it.copy(isHudExpanded = !it.isHudExpanded) }
    }

    fun startLiveMicRehearsal(hasAudioPermission: Boolean) {
        val speech = uiState.value.activeSpeech ?: return
        val watchlist = if (uiState.value.isPro) uiState.value.preferences.customFillerWatchlist else emptyList()
        if (!hasAudioPermission) {
            startGuidedSimulationRehearsal(notice = "mic_fallback")
            return
        }
        audioCoach.startLiveMicrophone(
            speech = speech,
            customWatchlist = watchlist,
            onPermissionOrHardwareFallback = {
                startGuidedSimulationRehearsal(notice = "mic_fallback")
            },
        )
    }

    fun startGuidedSimulationRehearsal(notice: String? = null) {
        val speech = uiState.value.activeSpeech ?: return
        val watchlist = if (uiState.value.isPro) uiState.value.preferences.customFillerWatchlist else emptyList()
        if (notice != null) {
            updateNav { it.copy(snackbarNotice = notice) }
        }
        audioCoach.startScriptSimulation(
            speech = speech,
            customWatchlist = watchlist,
            onCompleted = { finishedTake ->
                viewModelScope.launch {
                    cadenceRepo.saveTake(finishedTake)
                    updateNav {
                        it.copy(
                            mode = StudioMode.POST_TAKE_REVIEW,
                            reviewTab = ReviewTab.TIMELINE_AND_FILLERS,
                            selectedTakeId = finishedTake.id,
                            scrubTimestampMs = 0L,
                            selectedFillerHit = null,
                        )
                    }
                }
            },
        )
    }

    fun togglePauseRehearsal() {
        audioCoach.togglePause()
    }

    fun finishActiveRehearsal() {
        val finished = audioCoach.finishTake() ?: return
        viewModelScope.launch {
            cadenceRepo.saveTake(finished)
            updateNav {
                it.copy(
                    mode = StudioMode.POST_TAKE_REVIEW,
                    reviewTab = ReviewTab.TIMELINE_AND_FILLERS,
                    selectedTakeId = finished.id,
                    scrubTimestampMs = 0L,
                    selectedFillerHit = null,
                )
            }
        }
    }

    fun selectTake(takeId: String) {
        updateNav {
            it.copy(
                selectedTakeId = takeId,
                scrubTimestampMs = 0L,
                selectedFillerHit = null,
            )
        }
    }

    fun scrubToTimestamp(ms: Long) {
        val duration = uiState.value.selectedTake?.durationMs ?: 1_000L
        updateNav {
            it.copy(
                scrubTimestampMs = ms.coerceIn(0L, duration),
                selectedFillerHit = null,
            )
        }
    }

    fun jumpToFillerMarker(hit: FillerHit) {
        updateNav {
            it.copy(
                scrubTimestampMs = hit.timestampMs,
                selectedFillerHit = hit,
            )
        }
    }

    fun jumpToTimestamp(timestampMs: Long) {
        val duration = uiState.value.selectedTake?.durationMs ?: 1_000L
        updateNav {
            it.copy(
                scrubTimestampMs = timestampMs.coerceIn(0L, duration),
                selectedFillerHit = null,
            )
        }
    }

    fun selectActiveSpeech(speechId: String) {
        viewModelScope.launch {
            prefsRepo.setActiveSpeechId(speechId)
            val speech = uiState.value.speeches.firstOrNull { it.id == speechId }
            if (speech != null) {
                prefsRepo.setTargetWpmZone(speech.targetMinWpm, speech.targetMaxWpm)
            }
            updateNav { it.copy(showScriptsSheet = false) }
        }
    }

    fun openScriptsSheet() = updateNav { it.copy(showScriptsSheet = true) }
    fun closeScriptsSheet() = updateNav { it.copy(showScriptsSheet = false, editingSpeech = null) }
    fun openEditorForSpeech(speech: SpeechSegment?) {
        val target = speech ?: SpeechSegment(
            id = "",
            title = "",
            scriptBody = "",
            targetMinWpm = uiState.value.preferences.targetMinWpm,
            targetMaxWpm = uiState.value.preferences.targetMaxWpm,
            cuePreset = CuePreset.KEYNOTE,
        )
        updateNav { it.copy(editingSpeech = target, showScriptsSheet = true) }
    }

    fun saveEditedSpeech(speech: SpeechSegment) {
        viewModelScope.launch {
            cadenceRepo.saveSpeech(speech)
            if (speech.id.isNotBlank()) {
                prefsRepo.setActiveSpeechId(speech.id)
            }
            updateNav {
                it.copy(editingSpeech = null, snackbarNotice = "saved_cue")
            }
        }
    }

    fun deleteSpeech(speechId: String) {
        viewModelScope.launch {
            cadenceRepo.deleteSpeech(speechId)
        }
    }

    fun adjustTargetWpm(minDelta: Int, maxDelta: Int) {
        val speech = uiState.value.activeSpeech ?: return
        val newMin = (speech.targetMinWpm + minDelta).coerceIn(80, 190)
        val newMax = (speech.targetMaxWpm + maxDelta).coerceIn(newMin + 15, 240)
        viewModelScope.launch {
            val updated = speech.copy(targetMinWpm = newMin, targetMaxWpm = newMax)
            cadenceRepo.saveSpeech(updated)
            prefsRepo.setTargetWpmZone(newMin, newMax)
        }
    }

    fun runAiCritiqueOnSelectedTake() {
        if (!uiState.value.isPro) {
            openPaywallSheet()
            return
        }
        val take = uiState.value.selectedTake ?: return
        val scriptBody = uiState.value.speeches.firstOrNull { it.id == take.speechId }?.scriptBody.orEmpty()
        viewModelScope.launch {
            updateNav { it.copy(isAnalyzingAi = true) }
            val critique = aiCoachService.analyzeTake(take, scriptBody)
            cadenceRepo.attachAiCritique(take.id, critique)
            updateNav { it.copy(isAnalyzingAi = false) }
        }
    }

    fun applyBreathCuesToSpeech() {
        val take = uiState.value.selectedTake ?: return
        val annotated = take.aiCritique?.annotatedScriptWithBreathCues ?: return
        val speech = uiState.value.speeches.firstOrNull { it.id == take.speechId } ?: return
        viewModelScope.launch {
            cadenceRepo.saveSpeech(speech.copy(scriptBody = annotated))
            prefsRepo.setActiveSpeechId(speech.id)
            updateNav { it.copy(snackbarNotice = "cues_applied") }
        }
    }

    fun addCustomFillerPhrase(phrase: String) {
        if (!uiState.value.isPro) {
            openPaywallSheet()
            return
        }
        val clean = phrase.trim().lowercase()
        if (clean.isBlank()) return
        viewModelScope.launch {
            val current = uiState.value.preferences.customFillerWatchlist
            prefsRepo.setCustomFillerWatchlist(current + clean)
        }
    }

    fun removeCustomFillerPhrase(phrase: String) {
        viewModelScope.launch {
            val current = uiState.value.preferences.customFillerWatchlist
            prefsRepo.setCustomFillerWatchlist(current.filterNot { it == phrase })
        }
    }

    fun buildPlainTextShareIntent(): Intent? {
        val take = uiState.value.selectedTake ?: return null
        val text = ExportSanitizer.buildPlainTextSummary(take)
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, take.speechTitle)
            putExtra(Intent.EXTRA_TEXT, text)
        }
    }

    fun buildCsvExportIntent(): Intent? {
        val takes = uiState.value.takes
        if (takes.isEmpty()) return null
        val csv = ExportSanitizer.buildCsvReport(takes)
        val dir = File(app.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "cadencecue_takes.csv")
        FileOutputStream(file).use { it.write(csv.toByteArray(Charsets.UTF_8)) }
        val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun exportPdfScorecard(onReadyIntent: (Intent) -> Unit) {
        if (!uiState.value.isPro) {
            openPaywallSheet()
            return
        }
        val take = uiState.value.selectedTake ?: return
        viewModelScope.launch {
            val pdfFile = PdfScorecardExporter.exportTakeScorecardPdf(app, take)
            val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", pdfFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            onReadyIntent(intent)
        }
    }

    fun exportScriptsJsonIntent(onReady: (Intent) -> Unit) {
        viewModelScope.launch {
            val jsonText = cadenceRepo.exportScriptsJson()
            val dir = File(app.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, "cadencecue_scripts.json")
            FileOutputStream(file).use { it.write(jsonText.toByteArray(Charsets.UTF_8)) }
            val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
            onReady(
                Intent(Intent.ACTION_SEND).apply {
                    type = "application/json"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                },
            )
        }
    }

    fun importScriptsFromBytes(bytes: ByteArray) {
        viewModelScope.launch {
            cadenceRepo.importScriptsFromJson(bytes)
                .onSuccess { count ->
                    updateNav { it.copy(snackbarNotice = "imported:$count") }
                }
                .onFailure { err ->
                    updateNav {
                        it.copy(snackbarNotice = "import_err:${err.message.orEmpty()}")
                    }
                }
        }
    }

    fun openPaywallSheet() = updateNav { it.copy(showPaywallSheet = true) }
    fun closePaywallSheet() = updateNav { it.copy(showPaywallSheet = false) }
    fun openSettingsSheet() = updateNav { it.copy(showSettingsSheet = true) }
    fun closeSettingsSheet() = updateNav { it.copy(showSettingsSheet = false) }
    fun dismissSnackbar() = updateNav { it.copy(snackbarNotice = null) }

    fun purchasePlan(activity: Activity, plan: BillingPlanId) {
        entitlementRepo.launchPurchase(activity, plan)
    }

    fun restorePurchases() {
        entitlementRepo.restorePurchases()
    }

    fun clearBillingNotice() {
        entitlementRepo.clearStatusNotice()
    }

    fun setDebugProPreview(enabled: Boolean) {
        entitlementRepo.setDebugProPreview(enabled)
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setUseDynamicColor(enabled) }
    }

    fun setTeleprompterFontScale(scale: Float) {
        viewModelScope.launch { prefsRepo.setTeleprompterFontScale(scale) }
    }

    fun signInWithGoogle(activity: Activity) {
        viewModelScope.launch {
            cloudSyncRepo.signInWithGoogle(activity)
                .onSuccess {
                    cloudSyncRepo.syncNow()
                }
                .onFailure {
                    updateNav { it.copy(snackbarNotice = "sync_err") }
                }
        }
    }

    fun signOutCloud() {
        cloudSyncRepo.signOut()
    }

    fun syncCloudNow() {
        if (!uiState.value.isPro) {
            openPaywallSheet()
            return
        }
        viewModelScope.launch {
            cloudSyncRepo.syncNow()
                .onSuccess { count ->
                    updateNav { it.copy(snackbarNotice = "sync_ok:$count") }
                }
                .onFailure {
                    updateNav { it.copy(snackbarNotice = "sync_err") }
                }
        }
    }

    fun computeZoneAtTimestamp(take: TakeSummary, timestampMs: Long): Pair<Int, DeliveryZone> {
        val nearestBin = take.waveform.minByOrNull { kotlin.math.abs(it.timestampMs - timestampMs) }
        val wpm = nearestBin?.wpmAtBin ?: take.averageWpm
        val zone = nearestBin?.zone ?: when {
            wpm < take.targetMinWpm -> DeliveryZone.TOO_SLOW
            wpm > take.targetMaxWpm -> DeliveryZone.RUSHED
            else -> DeliveryZone.SWEET_SPOT
        }
        return wpm to zone
    }

    private fun updateNav(transform: (LocalNavState) -> LocalNavState) {
        localNavState.update { current ->
            val updated = transform(current)
            savedStateHandle["nav_mode"] = updated.mode.name
            savedStateHandle["nav_tab"] = updated.reviewTab.name
            savedStateHandle["nav_take_id"] = updated.selectedTakeId
            savedStateHandle["nav_scrub_ms"] = updated.scrubTimestampMs
            savedStateHandle["nav_hud"] = updated.isHudExpanded
            savedStateHandle["nav_scripts"] = updated.showScriptsSheet
            savedStateHandle["nav_paywall"] = updated.showPaywallSheet
            savedStateHandle["nav_settings"] = updated.showSettingsSheet
            updated
        }
    }

    private fun restoreNavState(handle: SavedStateHandle): LocalNavState = LocalNavState(
        mode = handle.get<String>("nav_mode")
            ?.let { runCatching { StudioMode.valueOf(it) }.getOrNull() }
            ?: StudioMode.STAGE,
        reviewTab = handle.get<String>("nav_tab")
            ?.let { runCatching { ReviewTab.valueOf(it) }.getOrNull() }
            ?: ReviewTab.TIMELINE_AND_FILLERS,
        selectedTakeId = handle.get<String>("nav_take_id"),
        scrubTimestampMs = handle.get<Long>("nav_scrub_ms") ?: 0L,
        isHudExpanded = handle.get<Boolean>("nav_hud") ?: true,
        showScriptsSheet = handle.get<Boolean>("nav_scripts") ?: false,
        showPaywallSheet = handle.get<Boolean>("nav_paywall") ?: false,
        showSettingsSheet = handle.get<Boolean>("nav_settings") ?: false,
    )

    private data class LocalNavState(
        val mode: StudioMode = StudioMode.STAGE,
        val reviewTab: ReviewTab = ReviewTab.TIMELINE_AND_FILLERS,
        val selectedTakeId: String? = null,
        val scrubTimestampMs: Long = 0L,
        val selectedFillerHit: FillerHit? = null,
        val isHudExpanded: Boolean = true,
        val isAnalyzingAi: Boolean = false,
        val showScriptsSheet: Boolean = false,
        val showPaywallSheet: Boolean = false,
        val showSettingsSheet: Boolean = false,
        val editingSpeech: SpeechSegment? = null,
        val snackbarNotice: String? = null,
    )
}
