package com.northfield.cadencecue.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.northfield.cadencecue.domain.CuePreset
import com.northfield.cadencecue.domain.DeliveryCritique
import com.northfield.cadencecue.domain.FillerHit
import com.northfield.cadencecue.domain.SpeechSegment
import com.northfield.cadencecue.domain.TakeSummary
import com.northfield.cadencecue.domain.TimelineMarker
import com.northfield.cadencecue.domain.WaveformBin
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val roomJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

@Entity(tableName = "speeches")
data class SpeechEntity(
    @PrimaryKey val id: String,
    val title: String,
    val scriptBody: String,
    val targetMinWpm: Int,
    val targetMaxWpm: Int,
    val timeBudgetSeconds: Int,
    val cuePreset: String,
    val upcomingAtEpochMs: Long?,
    val updatedAtEpochMs: Long,
    val isFavorite: Boolean,
)

@Entity(
    tableName = "rehearsal_takes",
    foreignKeys = [
        ForeignKey(
            entity = SpeechEntity::class,
            parentColumns = ["id"],
            childColumns = ["speechId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["speechId"]), Index(value = ["recordedAtEpochMs"])],
)
data class RehearsalTakeEntity(
    @PrimaryKey val id: String,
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
    val markersJson: String,
    val fillersJson: String,
    val waveformJson: String,
    val aiCritiqueJson: String?,
)

@Entity(tableName = "filler_benchmarks")
data class FillerBenchmarkEntity(
    @PrimaryKey val phrase: String,
    val totalOccurrences: Int,
    val lastSeenEpochMs: Long,
    val isCustomWatchlist: Boolean,
)

fun SpeechEntity.toDomain(): SpeechSegment = SpeechSegment(
    id = id,
    title = title,
    scriptBody = scriptBody,
    targetMinWpm = targetMinWpm,
    targetMaxWpm = targetMaxWpm,
    timeBudgetSeconds = timeBudgetSeconds,
    cuePreset = runCatching { CuePreset.valueOf(cuePreset) }.getOrDefault(CuePreset.KEYNOTE),
    upcomingAtEpochMs = upcomingAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
    isFavorite = isFavorite,
)

fun SpeechSegment.toEntity(): SpeechEntity = SpeechEntity(
    id = id,
    title = title,
    scriptBody = scriptBody,
    targetMinWpm = targetMinWpm,
    targetMaxWpm = targetMaxWpm,
    timeBudgetSeconds = timeBudgetSeconds,
    cuePreset = cuePreset.name,
    upcomingAtEpochMs = upcomingAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
    isFavorite = isFavorite,
)

fun RehearsalTakeEntity.toDomain(): TakeSummary {
    val markers = runCatching { roomJson.decodeFromString<List<TimelineMarker>>(markersJson) }
        .getOrDefault(emptyList())
    val fillers = runCatching { roomJson.decodeFromString<List<FillerHit>>(fillersJson) }
        .getOrDefault(emptyList())
    val waveform = runCatching { roomJson.decodeFromString<List<WaveformBin>>(waveformJson) }
        .getOrDefault(emptyList())
    val critique = aiCritiqueJson?.let { raw ->
        runCatching { roomJson.decodeFromString<DeliveryCritique>(raw) }.getOrNull()
    }
    return TakeSummary(
        id = id,
        speechId = speechId,
        speechTitle = speechTitle,
        recordedAtEpochMs = recordedAtEpochMs,
        durationMs = durationMs,
        averageWpm = averageWpm,
        peakWpm = peakWpm,
        targetMinWpm = targetMinWpm,
        targetMaxWpm = targetMaxWpm,
        microPauseCount = microPauseCount,
        rhetoricalPauseCount = rhetoricalPauseCount,
        extendedStallCount = extendedStallCount,
        rushedBurstCount = rushedBurstCount,
        fillerCount = fillerCount,
        pitchVarianceScore = pitchVarianceScore,
        pauseRatioPercent = pauseRatioPercent,
        transcript = transcript,
        markers = markers,
        fillers = fillers,
        waveform = waveform,
        aiCritique = critique,
    )
}

fun TakeSummary.toEntity(): RehearsalTakeEntity = RehearsalTakeEntity(
    id = id,
    speechId = speechId,
    speechTitle = speechTitle,
    recordedAtEpochMs = recordedAtEpochMs,
    durationMs = durationMs,
    averageWpm = averageWpm,
    peakWpm = peakWpm,
    targetMinWpm = targetMinWpm,
    targetMaxWpm = targetMaxWpm,
    microPauseCount = microPauseCount,
    rhetoricalPauseCount = rhetoricalPauseCount,
    extendedStallCount = extendedStallCount,
    rushedBurstCount = rushedBurstCount,
    fillerCount = fillerCount,
    pitchVarianceScore = pitchVarianceScore,
    pauseRatioPercent = pauseRatioPercent,
    transcript = transcript,
    markersJson = roomJson.encodeToString(markers),
    fillersJson = roomJson.encodeToString(fillers),
    waveformJson = roomJson.encodeToString(waveform),
    aiCritiqueJson = aiCritique?.let { roomJson.encodeToString(it) },
)
