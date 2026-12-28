package com.northfield.cadencecue.data

import android.content.Context
import com.northfield.cadencecue.data.local.CadenceDao
import com.northfield.cadencecue.data.local.FillerBenchmarkEntity
import com.northfield.cadencecue.data.local.UserPreferencesRepository
import com.northfield.cadencecue.data.local.toDomain
import com.northfield.cadencecue.data.local.toEntity
import com.northfield.cadencecue.domain.CuePreset
import com.northfield.cadencecue.domain.DeliveryCritique
import com.northfield.cadencecue.domain.ExportSanitizer
import com.northfield.cadencecue.domain.MermelsteinCadenceEngine
import com.northfield.cadencecue.domain.ScriptPacedRehearsalSimulator
import com.northfield.cadencecue.domain.SpeechSegment
import com.northfield.cadencecue.domain.TakeSummary
import com.northfield.cadencecue.superpower.TalkCountdownGlanceWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID

class CadenceRepository(
    private val context: Context,
    private val dao: CadenceDao,
    private val prefsRepo: UserPreferencesRepository,
) {
    val speechesFlow: Flow<List<SpeechSegment>> = dao.observeSpeeches().map { list ->
        list.map { it.toDomain() }
    }

    val takesFlow: Flow<List<TakeSummary>> = dao.observeAllTakes().map { list ->
        list.map { it.toDomain() }
    }

    val fillerBenchmarksFlow: Flow<List<FillerBenchmarkEntity>> = dao.observeFillerBenchmarks()

    suspend fun ensureSeededDefaults() = withContext(Dispatchers.IO) {
        val prefs = prefsRepo.getSnapshot()
        if (prefs.seededDefaults && dao.getAllSpeeches().isNotEmpty()) return@withContext

        val now = System.currentTimeMillis()
        val threeDaysAhead = now + 3L * 24L * 60L * 60L * 1000L
        val starterSpeeches = listOf(
            SpeechSegment(
                id = "speech_keynote_launch",
                title = "Product Launch Keynote (3 min)",
                scriptBody = "Good morning everyone. Today we are solving the silent bottleneck " +
                    "in every product launch: teams ship faster than customers can understand the value. " +
                    "[BREATH] Over the past six months, we measured onboarding completion across forty-two teams. " +
                    "By cutting setup from fourteen screens to two guided steps, " +
                    "activation jumped thirty-eight percent. " +
                    "[BREATH] Here is how our live studio engine makes every demo land cleanly.",
                targetMinWpm = 125,
                targetMaxWpm = 155,
                timeBudgetSeconds = 180,
                cuePreset = CuePreset.KEYNOTE,
                upcomingAtEpochMs = threeDaysAhead,
                updatedAtEpochMs = now,
                isFavorite = true,
            ),
            SpeechSegment(
                id = "speech_star_interview",
                title = "STAR Behavioral: Latency Spike",
                scriptBody = "During our Q3 checkout release, p99 latency tripled under peak traffic. " +
                    "My role was stabilizing the billing queue without halting new sign-ups. " +
                    "[BREATH] I profiled the lock contention, split webhook writes onto an idempotent worker, " +
                    "and added circuit-breaker fallbacks within four hours. " +
                    "[BREATH] Latency dropped by sixty-four percent and zero orders were lost.",
                targetMinWpm = 130,
                targetMaxWpm = 160,
                timeBudgetSeconds = 120,
                cuePreset = CuePreset.STAR_INTERVIEW,
                upcomingAtEpochMs = now + 5L * 24L * 60L * 60L * 1000L,
                updatedAtEpochMs = now - 60_000L,
            ),
            SpeechSegment(
                id = "speech_investor_pitch",
                title = "Seed Pitch — Problem & Traction",
                scriptBody = "Voice teams spend twelve billion dollars a year coaching executives, " +
                    "yet individual speakers still guess their pacing until the meeting ends. " +
                    "[BREATH] CadenceCue runs dual-stage syllable analysis locally in real time, " +
                    "surfacing rushed bursts and rhetorical pauses the moment they happen.",
                targetMinWpm = 135,
                targetMaxWpm = 165,
                timeBudgetSeconds = 150,
                cuePreset = CuePreset.PITCH_DECK,
                updatedAtEpochMs = now - 120_000L,
            ),
        )
        dao.upsertSpeeches(starterSpeeches.map { it.toEntity() })

        if (dao.getAllTakes().isEmpty()) {
            val starterTake = buildBaselineStarterTake(starterSpeeches.first(), now - 3_600_000L)
            dao.upsertTake(starterTake.toEntity())
            updateFillerBenchmarks(starterTake)
        }
        prefsRepo.setActiveSpeechId(starterSpeeches.first().id)
        prefsRepo.setUpcomingTalk(starterSpeeches.first().title, threeDaysAhead)
        prefsRepo.markSeededDefaults()
        TalkCountdownGlanceWidget.refreshAll(context)
    }

    suspend fun saveSpeech(speech: SpeechSegment) = withContext(Dispatchers.IO) {
        val normalized = speech.copy(
            id = speech.id.ifBlank { "speech_${UUID.randomUUID().toString().take(8)}" },
            updatedAtEpochMs = System.currentTimeMillis(),
        )
        dao.upsertSpeech(normalized.toEntity())
        if (normalized.upcomingAtEpochMs != null) {
            prefsRepo.setUpcomingTalk(normalized.title, normalized.upcomingAtEpochMs)
        }
        TalkCountdownGlanceWidget.refreshAll(context)
    }

    suspend fun deleteSpeech(speechId: String) = withContext(Dispatchers.IO) {
        dao.deleteSpeechById(speechId)
        TalkCountdownGlanceWidget.refreshAll(context)
    }

    suspend fun saveTake(take: TakeSummary) = withContext(Dispatchers.IO) {
        dao.upsertTake(take.toEntity())
        updateFillerBenchmarks(take)
        TalkCountdownGlanceWidget.refreshAll(context)
    }

    suspend fun attachAiCritique(takeId: String, critique: DeliveryCritique): TakeSummary? =
        withContext(Dispatchers.IO) {
            val existing = dao.getAllTakes().firstOrNull { it.id == takeId }?.toDomain() ?: return@withContext null
            val updated = existing.copy(aiCritique = critique)
            dao.upsertTake(updated.toEntity())
            updated
        }

    suspend fun deleteTake(takeId: String) = withContext(Dispatchers.IO) {
        dao.deleteTakeById(takeId)
        TalkCountdownGlanceWidget.refreshAll(context)
    }

    suspend fun importScriptsFromJson(rawBytes: ByteArray): Result<Int> = withContext(Dispatchers.IO) {
        ExportSanitizer.decodeScriptsJson(rawBytes).map { scripts ->
            val now = System.currentTimeMillis()
            val entities = scripts.mapIndexed { idx, s ->
                s.copy(
                    id = s.id.ifBlank { "imported_${UUID.randomUUID().toString().take(8)}" },
                    updatedAtEpochMs = now - idx,
                ).toEntity()
            }
            dao.upsertSpeeches(entities)
            TalkCountdownGlanceWidget.refreshAll(context)
            entities.size
        }
    }

    suspend fun exportScriptsJson(): String = withContext(Dispatchers.IO) {
        val speeches = dao.getAllSpeeches().map { it.toDomain() }
        ExportSanitizer.encodeScriptsJson(speeches, System.currentTimeMillis())
    }

    private suspend fun updateFillerBenchmarks(take: TakeSummary) {
        if (take.fillers.isEmpty()) return
        val existingMap = dao.getAllFillerBenchmarks().associateBy { it.phrase }.toMutableMap()
        val now = take.recordedAtEpochMs
        take.fillers.groupBy { it.phrase.lowercase() }.forEach { (phrase, hits) ->
            val current = existingMap[phrase]
            existingMap[phrase] = FillerBenchmarkEntity(
                phrase = phrase,
                totalOccurrences = (current?.totalOccurrences ?: 0) + hits.size,
                lastSeenEpochMs = now,
                isCustomWatchlist = hits.any { it.isCustomWatchlist } || (current?.isCustomWatchlist == true),
            )
        }
        dao.upsertFillerBenchmarks(existingMap.values.toList())
    }

    private fun buildBaselineStarterTake(speech: SpeechSegment, epochMs: Long): TakeSummary {
        val engine = MermelsteinCadenceEngine(
            targetMinWpm = speech.targetMinWpm,
            targetMaxWpm = speech.targetMaxWpm,
        )
        val steps = ScriptPacedRehearsalSimulator.buildScriptCadenceStream(
            scriptBody = speech.scriptBody,
            targetMinWpm = speech.targetMinWpm,
            targetMaxWpm = speech.targetMaxWpm,
            durationSeconds = 10,
        )
        for (step in steps) {
            engine.processEnvelopeFrame(step.energyDb, step.zcr)
            step.transcriptSoFar?.let { engine.ingestTranscriptUpdate(it) }
        }
        return engine.buildTakeSummary(
            takeId = "take_baseline_01",
            speech = speech,
            recordedAtEpochMs = epochMs,
            fallbackScriptTranscript = speech.scriptBody,
        )
    }
}
