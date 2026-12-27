package com.northfield.cadencecue.domain

import kotlinx.serialization.Serializable

@Serializable
enum class DeliveryZone {
    TOO_SLOW,
    SWEET_SPOT,
    RUSHED,
    SILENCE,
}

@Serializable
enum class PauseType {
    NONE,
    MICRO_PAUSE,
    RHETORICAL_PAUSE,
    EXTENDED_STALL,
}

@Serializable
enum class CuePreset(val defaultMinWpm: Int, val defaultMaxWpm: Int, val defaultBudgetSec: Int) {
    KEYNOTE(125, 155, 180),
    STAR_INTERVIEW(130, 160, 120),
    PITCH_DECK(135, 165, 180),
    PODCAST(140, 175, 240),
}

@Serializable
enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT,
}

@Serializable
data class SpeechSegment(
    val id: String,
    val title: String,
    val scriptBody: String,
    val targetMinWpm: Int = 125,
    val targetMaxWpm: Int = 155,
    val timeBudgetSeconds: Int = 120,
    val cuePreset: CuePreset = CuePreset.KEYNOTE,
    val upcomingAtEpochMs: Long? = null,
    val updatedAtEpochMs: Long = 0L,
    val isFavorite: Boolean = false,
)

@Serializable
data class WaveformBin(
    val timestampMs: Long,
    val energyNormalized: Float,
    val wpmAtBin: Int,
    val zone: DeliveryZone,
    val pauseType: PauseType,
)

@Serializable
data class FillerHit(
    val id: String,
    val phrase: String,
    val timestampMs: Long,
    val wordIndex: Int,
    val isCustomWatchlist: Boolean = false,
)

@Serializable
data class TimelineMarker(
    val timestampMs: Long,
    val wpmAtPoint: Int,
    val syllablesPerSec: Float,
    val energyDb: Float,
    val pitchVarianceScore: Int,
    val pauseType: PauseType,
    val fillerWord: String? = null,
    val isRushedBurst: Boolean = false,
)

@Serializable
data class TakeSummary(
    val id: String,
    val speechId: String,
    val speechTitle: String,
    val recordedAtEpochMs: Long,
    val durationMs: Long,
    val averageWpm: Int,
    val peakWpm: Int,
    val targetMinWpm: Int,
    val targetMaxWpm: Int,
    val microPauseCount: Int,
    val rhetoricalPauseCount: Int,
    val extendedStallCount: Int,
    val rushedBurstCount: Int,
    val fillerCount: Int,
    val pitchVarianceScore: Int,
    val pauseRatioPercent: Int,
    val transcript: String,
    val markers: List<TimelineMarker>,
    val fillers: List<FillerHit>,
    val waveform: List<WaveformBin>,
    val aiCritique: DeliveryCritique? = null,
)

data class LiveCadenceSnapshot(
    val elapsedMs: Long = 0L,
    val currentWpm: Int = 0,
    val rollingSyllablesPerSec: Float = 0f,
    val zone: DeliveryZone = DeliveryZone.SILENCE,
    val microPauseCount: Int = 0,
    val rhetoricalPauseCount: Int = 0,
    val extendedStallCount: Int = 0,
    val rushedBurstCount: Int = 0,
    val pauseRatioPercent: Int = 0,
    val pitchVarianceScore: Int = 0,
    val fillerCount: Int = 0,
    val recentFillers: List<FillerHit> = emptyList(),
    val waveformSamples: List<WaveformBin> = emptyList(),
    val liveTranscript: String = "",
    val scrollWordIndex: Int = 0,
)

@Serializable
data class CritiqueSectionFlag(
    val label: String,
    val timestampRange: String,
    val diagnosis: String,
    val coachingCue: String,
)

@Serializable
data class DeliveryCritique(
    val overallVerdict: String,
    val pacingScore: Int,
    val rushedSections: List<CritiqueSectionFlag>,
    val annotatedScriptWithBreathCues: String,
    val tightenedStarRewrite: String,
    val generatedByCloudAi: Boolean = false,
)

@Serializable
data class ExportPackage(
    val formatVersion: Int = 1,
    val exportedAtEpochMs: Long,
    val scripts: List<SpeechSegment>,
)
