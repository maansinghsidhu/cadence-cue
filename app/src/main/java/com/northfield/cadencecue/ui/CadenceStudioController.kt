package com.northfield.cadencecue.ui

import com.northfield.cadencecue.CadenceCueApplication
import com.northfield.cadencecue.data.audio.RehearsalAudioCoordinator
import com.northfield.cadencecue.data.local.FillerBenchmarkEntity
import com.northfield.cadencecue.data.local.toDomain
import com.northfield.cadencecue.data.local.toEntity
import com.northfield.cadencecue.domain.CuePreset
import com.northfield.cadencecue.domain.MermelsteinCadenceEngine
import com.northfield.cadencecue.domain.ScriptPacedRehearsalSimulator
import com.northfield.cadencecue.domain.SpeechSegment
import com.northfield.cadencecue.domain.TakeSummary
import com.northfield.cadencecue.superpower.TalkCountdownWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

class CadenceStudioController(
    private val app: CadenceCueApplication,
    private val scope: CoroutineScope,
    private val auxState: MutableStateFlow<StudioAuxState>,
    private val stateProvider: () -> CadenceUiState,
) {
    private val speechDao = app.database.speechDao()
    private val takeDao = app.database.takeDao()
    private val prefs = app.preferences
    private var engine = MermelsteinCadenceEngine()
    private var practiceJob: Job? = null

    private val audioCoordinator = RehearsalAudioCoordinator(
        context = app,
        scope = scope,
        onPcmFrame = { samples, len ->
            val snap = engine.processPcmFrame(samples, len)
            auxState.update { it.copy(liveSnapshot = snap) }
        },
        onTranscriptUpdate = { text ->
            val snap = engine.ingestTranscriptUpdate(text)
            auxState.update { it.copy(liveSnapshot = snap) }
        },
    )

    fun startLiveMicRehearsal(): Boolean {
        if (auxState.value.isRehearsing) return true
        prepareEngine()
        val started = audioCoordinator.startLiveCapture()
        if (started) {
            auxState.update {
                it.copy(
                    isRehearsing = true,
                    isSimulatedRun = false,
                    liveSnapshot = engine.currentSnapshot(),
                )
            }
        }
        return started
    }

    fun startPracticeRun(durationSec: Int = 8) {
        practiceJob?.cancel()
        practiceJob = null
        if (auxState.value.isRehearsing) audioCoordinator.stopCapture()
        val state = stateProvider()
        val speech = state.activeSpeech ?: return
        prepareEngine()
        auxState.update {
            it.copy(
                isRehearsing = true,
                isSimulatedRun = true,
                liveSnapshot = engine.currentSnapshot(),
            )
        }
        val steps = ScriptPacedRehearsalSimulator.buildScriptCadenceStream(
            scriptBody = speech.scriptBody,
            targetMinWpm = speech.targetMinWpm,
            targetMaxWpm = speech.targetMaxWpm,
            durationSeconds = durationSec,
        )
        practiceJob = scope.launch(Dispatchers.Default) {
            val batchSize = 10
            var idx = 0
            while (isActive && idx < steps.size) {
                val end = minOf(idx + batchSize, steps.size)
                for (i in idx until end) {
                    val step = steps[i]
                    engine.processEnvelopeFrame(step.energyDb, step.zcr)
                    step.transcriptSoFar?.let { engine.ingestTranscriptUpdate(it) }
                }
                auxState.update { it.copy(liveSnapshot = engine.currentSnapshot()) }
                idx = end
                delay(45L)
            }
            if (isActive) {
                finalizeTakeAndOpenScrubber()
            }
        }
    }

    fun stopRehearsalAndSave(onSaved: (TakeSummary) -> Unit = {}) {
        practiceJob?.cancel()
        practiceJob = null
        audioCoordinator.stopCapture()
        if (!auxState.value.isRehearsing) return
        scope.launch {
            val saved = finalizeTakeAndOpenScrubber()
            if (saved != null) onSaved(saved)
        }
    }

    fun selectSpeech(speechId: String) {
        scope.launch {
            prefs.setActiveSpeechId(speechId)
            val speech = speechDao.getSpeechById(speechId)?.toDomain()
            if (speech != null) {
                prefs.setTargetWpmZone(speech.targetMinWpm, speech.targetMaxWpm)
                prefs.setUpcomingTalk(speech.title, speech.upcomingAtEpochMs ?: 0L)
                runCatching { TalkCountdownWidget.refreshAll(app) }
            }
        }
    }

    fun saveSpeech(speech: SpeechSegment) {
        scope.launch(Dispatchers.IO) {
            speechDao.upsertSpeech(speech.toEntity())
            prefs.setActiveSpeechId(speech.id)
            prefs.setTargetWpmZone(speech.targetMinWpm, speech.targetMaxWpm)
            prefs.setUpcomingTalk(speech.title, speech.upcomingAtEpochMs ?: 0L)
            runCatching { TalkCountdownWidget.refreshAll(app) }
        }
    }

    fun deleteSpeech(speechId: String) {
        scope.launch(Dispatchers.IO) {
            speechDao.deleteSpeechById(speechId)
        }
    }

    private fun prepareEngine() {
        val state = stateProvider()
        engine = MermelsteinCadenceEngine(
            targetMinWpm = state.preferences.targetMinWpm,
            targetMaxWpm = state.preferences.targetMaxWpm,
            customWatchlist = state.preferences.customFillerWatchlist,
        )
    }

    private suspend fun finalizeTakeAndOpenScrubber(): TakeSummary? {
        practiceJob?.cancel()
        practiceJob = null
        val state = stateProvider()
        val speech = state.activeSpeech ?: return null
        val now = System.currentTimeMillis()
        val summary = engine.buildTakeSummary(
            takeId = "take_${UUID.randomUUID().toString().take(8)}",
            speech = speech,
            recordedAtEpochMs = now,
            fallbackScriptTranscript = speech.scriptBody,
        )
        takeDao.upsertTake(summary.toEntity())
        val existingBenchmarks = takeDao.getAllFillerBenchmarks().associateBy { it.phrase }
        val customSet = state.preferences.customFillerWatchlist.map { it.lowercase() }.toSet()
        val updatedBenchmarks = summary.fillers.groupBy { it.phrase.lowercase() }.map { (phrase, hits) ->
            val prev = existingBenchmarks[phrase]
            FillerBenchmarkEntity(
                phrase = phrase,
                totalOccurrences = (prev?.totalOccurrences ?: 0) + hits.size,
                lastSeenEpochMs = now,
                isCustomWatchlist = phrase in customSet || (prev?.isCustomWatchlist == true),
            )
        }
        if (updatedBenchmarks.isNotEmpty()) {
            takeDao.upsertFillerBenchmarks(updatedBenchmarks)
        }
        auxState.update {
            it.copy(
                isRehearsing = false,
                isSimulatedRun = false,
                selectedTakeId = summary.id,
                playheadMs = 0L,
                activeDeck = StudioDeck.SCRUBBER,
            )
        }
        runCatching { TalkCountdownWidget.refreshAll(app) }
        return summary
    }
}
