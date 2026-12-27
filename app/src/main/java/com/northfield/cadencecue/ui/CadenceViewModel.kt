package com.northfield.cadencecue.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.northfield.cadencecue.CadenceCueApplication
import com.northfield.cadencecue.data.SeedScripts
import com.northfield.cadencecue.data.billing.AppTier
import com.northfield.cadencecue.data.billing.BillingUiState
import com.northfield.cadencecue.data.cloud.CloudSyncState
import com.northfield.cadencecue.data.local.FillerBenchmarkEntity
import com.northfield.cadencecue.data.local.UserPreferences
import com.northfield.cadencecue.data.local.toDomain
import com.northfield.cadencecue.data.local.toEntity
import com.northfield.cadencecue.domain.LiveCadenceSnapshot
import com.northfield.cadencecue.domain.SpeechSegment
import com.northfield.cadencecue.domain.TakeSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class StudioDeck {
    STAGE,
    SCRUBBER,
}

data class StudioAuxState(
    val activeDeck: StudioDeck = StudioDeck.STAGE,
    val isRehearsing: Boolean = false,
    val isSimulatedRun: Boolean = false,
    val isHudCollapsed: Boolean = false,
    val selectedTakeId: String? = null,
    val playheadMs: Long = 0L,
    val isGeneratingAi: Boolean = false,
    val liveSnapshot: LiveCadenceSnapshot = LiveCadenceSnapshot(),
)

data class CadenceUiState(
    val preferences: UserPreferences = UserPreferences(),
    val speeches: List<SpeechSegment> = emptyList(),
    val activeSpeech: SpeechSegment? = null,
    val takes: List<TakeSummary> = emptyList(),
    val selectedTake: TakeSummary? = null,
    val benchmarks: List<FillerBenchmarkEntity> = emptyList(),
    val billing: BillingUiState = BillingUiState(),
    val cloudSync: CloudSyncState = CloudSyncState(),
    val tier: AppTier = AppTier.FREE,
    val activeDeck: StudioDeck = StudioDeck.STAGE,
    val isRehearsing: Boolean = false,
    val isSimulatedRun: Boolean = false,
    val isHudCollapsed: Boolean = false,
    val playheadMs: Long = 0L,
    val isGeneratingAi: Boolean = false,
    val liveSnapshot: LiveCadenceSnapshot = LiveCadenceSnapshot(),
)

class CadenceViewModel @JvmOverloads constructor(
    application: Application,
) : AndroidViewModel(application) {
    private val app = application as CadenceCueApplication
    private val speechDao = app.database.speechDao()
    private val takeDao = app.database.takeDao()
    private val prefs = app.preferences
    private val auxState = MutableStateFlow(StudioAuxState())

    val uiState: StateFlow<CadenceUiState> = combine(
        prefs.preferencesFlow,
        speechDao.observeSpeeches(),
        takeDao.observeAllTakes(),
        takeDao.observeFillerBenchmarks(),
        app.billing.state,
        app.cloudSync.state,
        auxState,
    ) { values ->
        val userPrefs = values[0] as UserPreferences
        @Suppress("UNCHECKED_CAST")
        val speeches = (values[1] as List<com.northfield.cadencecue.data.local.SpeechEntity>)
            .map { it.toDomain() }
        @Suppress("UNCHECKED_CAST")
        val takes = (values[2] as List<com.northfield.cadencecue.data.local.RehearsalTakeEntity>)
            .map { it.toDomain() }
        @Suppress("UNCHECKED_CAST")
        val benchmarks = values[3] as List<FillerBenchmarkEntity>
        val billingState = values[4] as BillingUiState
        val cloudState = values[5] as CloudSyncState
        val aux = values[6] as StudioAuxState

        val activeSpeech = speeches.firstOrNull { it.id == userPrefs.activeSpeechId }
            ?: speeches.firstOrNull()
        val selectedTake = takes.firstOrNull { it.id == aux.selectedTakeId }
            ?: takes.firstOrNull()
        val tier = if (billingState.hasPlayPro || userPrefs.debugProPreview) AppTier.PRO else AppTier.FREE

        CadenceUiState(
            preferences = userPrefs,
            speeches = speeches,
            activeSpeech = activeSpeech,
            takes = takes,
            selectedTake = selectedTake,
            benchmarks = benchmarks,
            billing = billingState,
            cloudSync = cloudState,
            tier = tier,
            activeDeck = aux.activeDeck,
            isRehearsing = aux.isRehearsing,
            isSimulatedRun = aux.isSimulatedRun,
            isHudCollapsed = aux.isHudCollapsed,
            playheadMs = aux.playheadMs,
            isGeneratingAi = aux.isGeneratingAi,
            liveSnapshot = aux.liveSnapshot,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CadenceUiState(),
    )

    val studio = CadenceStudioController(app, viewModelScope, auxState) { uiState.value }
    val account = CadenceAccountController(app, viewModelScope) { uiState.value }
    val export = CadenceExportController(app, viewModelScope, auxState) { uiState.value }

    init {
        seedInitialWorkspaceIfNeeded()
    }

    fun switchDeck(deck: StudioDeck) {
        auxState.update { it.copy(activeDeck = deck) }
    }

    fun toggleHudCollapsed() {
        auxState.update { it.copy(isHudCollapsed = !it.isHudCollapsed) }
    }

    fun selectTake(takeId: String) {
        auxState.update { it.copy(selectedTakeId = takeId, playheadMs = 0L) }
    }

    fun scrubToMs(ms: Long) {
        auxState.update { it.copy(playheadMs = ms.coerceAtLeast(0L)) }
    }

    fun deleteTake(takeId: String) {
        viewModelScope.launch(Dispatchers.IO) { takeDao.deleteTakeById(takeId) }
    }

    private fun seedInitialWorkspaceIfNeeded() {
        viewModelScope.launch(Dispatchers.IO) {
            val snapshot = prefs.getSnapshot()
            if (snapshot.seededDefaults) return@launch
            val existing = speechDao.getAllSpeeches()
            if (existing.isEmpty()) {
                val now = System.currentTimeMillis()
                val scripts = SeedScripts.initialSpeeches(now)
                speechDao.upsertSpeeches(scripts.map { it.toEntity() })
                val sampleTake = SeedScripts.initialSampleTake(scripts.first(), now)
                takeDao.upsertTake(sampleTake.toEntity())
                prefs.setActiveSpeechId(scripts.first().id)
                prefs.setUpcomingTalk(scripts.first().title, scripts.first().upcomingAtEpochMs ?: 0L)
            }
            prefs.setSyncAndSeedFlags(seeded = true)
        }
    }
}
