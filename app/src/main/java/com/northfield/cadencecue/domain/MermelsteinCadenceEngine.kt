package com.northfield.cadencecue.domain

import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin dual-stage acoustic VAD + Mermelstein syllable-nucleus cadence engine.
 * Combines 20ms frame energy envelope tracking, convex-hull peak-dip syllable counting,
 * pause classification, ZCR pitch-variance scoring, and word-boundary filler detection.
 */
class MermelsteinCadenceEngine(
    private val targetMinWpm: Int = 125,
    private val targetMaxWpm: Int = 155,
    private val customWatchlist: List<String> = emptyList(),
) {
    companion object {
        const val SAMPLE_RATE_HZ = 16_000
        const val FRAME_MS = 20L
        const val FRAME_SAMPLES = 320
        private const val SYLLABLES_PER_WORD = 1.48f
        private const val ROLLING_WINDOW_MS = 4_000L
        private const val DIP_THRESHOLD_DB = 3.5f
        private const val MIN_SYLLABLE_REFRACTORY_MS = 110L
        private const val SILENCE_MARGIN_DB = 7.5f
        private const val MICRO_PAUSE_MIN_MS = 180L
        private const val RHETORICAL_PAUSE_MIN_MS = 550L
        private const val EXTENDED_STALL_MIN_MS = 2_200L
        private const val MAX_WAVEFORM_BINS = 240
    }

    private var elapsedMs: Long = 0L
    private var noiseFloorDb: Float = -52f
    private var inSpeech: Boolean = false
    private var silenceRunMs: Long = 0L
    private var speechActiveMs: Long = 0L
    private var totalSilenceMs: Long = 0L

    private var localPeakDb: Float = -60f
    private var localDipDb: Float = -60f
    private var lastSyllableMs: Long = -MIN_SYLLABLE_REFRACTORY_MS
    private var seekingDip: Boolean = false

    private val syllableTimestamps = ArrayDeque<Long>()
    private val voicedZcrHistory = ArrayDeque<Float>()

    private var microPauseCount = 0
    private var rhetoricalPauseCount = 0
    private var extendedStallCount = 0
    private var rushedBurstCount = 0
    private var wasRushed = false
    private var peakWpm = 0
    private var wpmSum = 0L
    private var wpmSampleCount = 0

    private val markers = mutableListOf<TimelineMarker>()
    private val waveform = mutableListOf<WaveformBin>()
    private val fillers = mutableListOf<FillerHit>()
    private val seenFillerKeys = mutableSetOf<String>()
    private var latestTranscript = ""
    private var lastBinTimestampMs = -250L

    fun reset() {
        elapsedMs = 0L
        noiseFloorDb = -52f
        inSpeech = false
        silenceRunMs = 0L
        speechActiveMs = 0L
        totalSilenceMs = 0L
        localPeakDb = -60f
        localDipDb = -60f
        lastSyllableMs = -MIN_SYLLABLE_REFRACTORY_MS
        seekingDip = false
        syllableTimestamps.clear()
        voicedZcrHistory.clear()
        microPauseCount = 0
        rhetoricalPauseCount = 0
        extendedStallCount = 0
        rushedBurstCount = 0
        wasRushed = false
        peakWpm = 0
        wpmSum = 0L
        wpmSampleCount = 0
        markers.clear()
        waveform.clear()
        fillers.clear()
        seenFillerKeys.clear()
        latestTranscript = ""
        lastBinTimestampMs = -250L
    }

    fun processPcmFrame(samples: ShortArray, length: Int = samples.size): LiveCadenceSnapshot {
        if (length <= 0) return currentSnapshot()
        val (energyDb, zcr) = AcousticMath.analyzePcmFrame(samples, length)
        return processEnvelopeFrame(energyDb = energyDb, zcr = zcr, durationMs = FRAME_MS)
    }

    fun processEnvelopeFrame(
        energyDb: Float,
        zcr: Float,
        durationMs: Long = FRAME_MS,
    ): LiveCadenceSnapshot {
        elapsedMs += durationMs
        updateNoiseFloorAndVad(energyDb, durationMs)
        if (inSpeech) {
            detectSyllableNucleus(energyDb)
            if (zcr in 0.02f..0.48f) {
                if (voicedZcrHistory.size >= 150) voicedZcrHistory.removeFirst()
                voicedZcrHistory.addLast(zcr)
            }
        }
        val cutoff = elapsedMs - ROLLING_WINDOW_MS
        while (syllableTimestamps.isNotEmpty() && syllableTimestamps.first() < cutoff) {
            syllableTimestamps.removeFirst()
        }
        val sps = AcousticMath.syllablesPerSec(elapsedMs, syllableTimestamps.size, ROLLING_WINDOW_MS)
        val wpm = AcousticMath.rollingWpm(inSpeech, silenceRunMs, syllableTimestamps.size, sps, SYLLABLES_PER_WORD)
        val zone = AcousticMath.classifyZone(wpm, targetMinWpm, targetMaxWpm)
        if (wpm > 0) {
            if (wpm > peakWpm) peakWpm = wpm
            wpmSum += wpm
            wpmSampleCount++
        }
        val isRushedNow = zone == DeliveryZone.RUSHED
        if (isRushedNow && !wasRushed) rushedBurstCount++
        wasRushed = isRushedNow

        if (elapsedMs - lastBinTimestampMs >= 250L) {
            lastBinTimestampMs = elapsedMs
            recordBinAndMarker(energyDb, wpm, sps, zone)
        }
        return currentSnapshot()
    }

    fun ingestTranscriptUpdate(fullTranscript: String, timestampMs: Long = elapsedMs): LiveCadenceSnapshot {
        latestTranscript = fullTranscript.trim()
        val detected = FillerDetector.detectFillers(
            transcript = latestTranscript,
            totalDurationMs = max(timestampMs, 500L),
            customWatchlist = customWatchlist,
        )
        val sps = AcousticMath.syllablesPerSec(elapsedMs, syllableTimestamps.size, ROLLING_WINDOW_MS)
        val wpm = AcousticMath.rollingWpm(inSpeech, silenceRunMs, syllableTimestamps.size, sps, SYLLABLES_PER_WORD)
        val pitchScore = AcousticMath.pitchVarianceScore(voicedZcrHistory)
        detected.forEach { hit ->
            val key = "${hit.phrase.lowercase()}:${hit.wordIndex}"
            if (seenFillerKeys.add(key)) {
                val alignedHit = hit.copy(timestampMs = min(hit.timestampMs, max(elapsedMs, 250L)))
                fillers.add(alignedHit)
                markers.add(
                    TimelineMarker(
                        timestampMs = alignedHit.timestampMs,
                        wpmAtPoint = wpm,
                        syllablesPerSec = sps,
                        energyDb = localPeakDb,
                        pitchVarianceScore = pitchScore,
                        pauseType = PauseType.NONE,
                        fillerWord = alignedHit.phrase,
                        isRushedBurst = false,
                    ),
                )
            }
        }
        return currentSnapshot()
    }

    fun buildTakeSummary(
        takeId: String,
        speech: SpeechSegment,
        recordedAtEpochMs: Long,
        fallbackScriptTranscript: String = "",
    ): TakeSummary {
        val avgWpm = if (wpmSampleCount > 0) (wpmSum / wpmSampleCount).toInt() else 0
        val finalTranscript = latestTranscript.ifBlank { fallbackScriptTranscript }
        return TakeSummary(
            id = takeId,
            speechId = speech.id,
            speechTitle = speech.title,
            recordedAtEpochMs = recordedAtEpochMs,
            durationMs = max(elapsedMs, 1_000L),
            averageWpm = avgWpm,
            peakWpm = max(peakWpm, avgWpm),
            targetMinWpm = targetMinWpm,
            targetMaxWpm = targetMaxWpm,
            microPauseCount = microPauseCount,
            rhetoricalPauseCount = rhetoricalPauseCount,
            extendedStallCount = extendedStallCount,
            rushedBurstCount = rushedBurstCount,
            fillerCount = fillers.size,
            pitchVarianceScore = AcousticMath.pitchVarianceScore(voicedZcrHistory),
            pauseRatioPercent = AcousticMath.pauseRatioPercent(speechActiveMs, totalSilenceMs),
            transcript = finalTranscript,
            markers = markers.sortedBy { it.timestampMs },
            fillers = fillers.sortedBy { it.timestampMs },
            waveform = waveform.toList(),
        )
    }

    fun currentSnapshot(): LiveCadenceSnapshot {
        val sps = AcousticMath.syllablesPerSec(elapsedMs, syllableTimestamps.size, ROLLING_WINDOW_MS)
        val wpm = AcousticMath.rollingWpm(inSpeech, silenceRunMs, syllableTimestamps.size, sps, SYLLABLES_PER_WORD)
        val wordsSpoken = latestTranscript.split(Regex("\\s+")).count { it.isNotBlank() }
        return LiveCadenceSnapshot(
            elapsedMs = elapsedMs,
            currentWpm = wpm,
            rollingSyllablesPerSec = sps,
            zone = AcousticMath.classifyZone(wpm, targetMinWpm, targetMaxWpm),
            microPauseCount = microPauseCount,
            rhetoricalPauseCount = rhetoricalPauseCount,
            extendedStallCount = extendedStallCount,
            rushedBurstCount = rushedBurstCount,
            pauseRatioPercent = AcousticMath.pauseRatioPercent(speechActiveMs, totalSilenceMs),
            pitchVarianceScore = AcousticMath.pitchVarianceScore(voicedZcrHistory),
            fillerCount = fillers.size,
            recentFillers = fillers.takeLast(8),
            waveformSamples = waveform.takeLast(MAX_WAVEFORM_BINS),
            liveTranscript = latestTranscript,
            scrollWordIndex = wordsSpoken,
        )
    }

    private fun updateNoiseFloorAndVad(energyDb: Float, durationMs: Long) {
        if (!inSpeech) {
            noiseFloorDb = (noiseFloorDb * 0.96f + energyDb * 0.04f).coerceIn(-68f, -24f)
        }
        val thresholdDb = noiseFloorDb + SILENCE_MARGIN_DB
        if (energyDb >= thresholdDb) {
            if (!inSpeech && silenceRunMs >= MICRO_PAUSE_MIN_MS && speechActiveMs > 0L) {
                classifyAndRecordCompletedPause(silenceRunMs)
            }
            inSpeech = true
            silenceRunMs = 0L
            speechActiveMs += durationMs
        } else {
            silenceRunMs += durationMs
            if (speechActiveMs > 0L) {
                totalSilenceMs += durationMs
            }
            if (inSpeech && silenceRunMs >= MICRO_PAUSE_MIN_MS) {
                inSpeech = false
                seekingDip = false
            }
        }
    }

    private fun classifyAndRecordCompletedPause(pauseMs: Long) {
        val type = when {
            pauseMs >= EXTENDED_STALL_MIN_MS -> {
                extendedStallCount++
                PauseType.EXTENDED_STALL
            }
            pauseMs >= RHETORICAL_PAUSE_MIN_MS -> {
                rhetoricalPauseCount++
                PauseType.RHETORICAL_PAUSE
            }
            else -> {
                microPauseCount++
                PauseType.MICRO_PAUSE
            }
        }
        val sps = AcousticMath.syllablesPerSec(elapsedMs, syllableTimestamps.size, ROLLING_WINDOW_MS)
        val wpm = AcousticMath.rollingWpm(inSpeech, silenceRunMs, syllableTimestamps.size, sps, SYLLABLES_PER_WORD)
        markers.add(
            TimelineMarker(
                timestampMs = elapsedMs,
                wpmAtPoint = wpm,
                syllablesPerSec = sps,
                energyDb = noiseFloorDb,
                pitchVarianceScore = AcousticMath.pitchVarianceScore(voicedZcrHistory),
                pauseType = type,
            ),
        )
    }

    private fun detectSyllableNucleus(energyDb: Float) {
        if (!seekingDip) {
            if (energyDb > localPeakDb) {
                localPeakDb = energyDb
            } else if (localPeakDb - energyDb >= DIP_THRESHOLD_DB &&
                elapsedMs - lastSyllableMs >= MIN_SYLLABLE_REFRACTORY_MS
            ) {
                syllableTimestamps.addLast(elapsedMs)
                lastSyllableMs = elapsedMs
                localDipDb = energyDb
                seekingDip = true
            }
        } else {
            if (energyDb < localDipDb) {
                localDipDb = energyDb
            } else if (energyDb - localDipDb >= DIP_THRESHOLD_DB * 0.7f) {
                localPeakDb = energyDb
                seekingDip = false
            }
        }
    }

    private fun recordBinAndMarker(
        energyDb: Float,
        wpm: Int,
        sps: Float,
        zone: DeliveryZone,
    ) {
        val norm = ((energyDb + 60f) / 48f).coerceIn(0.06f, 1f)
        val activePause = when {
            inSpeech -> PauseType.NONE
            silenceRunMs >= EXTENDED_STALL_MIN_MS -> PauseType.EXTENDED_STALL
            silenceRunMs >= RHETORICAL_PAUSE_MIN_MS -> PauseType.RHETORICAL_PAUSE
            silenceRunMs >= MICRO_PAUSE_MIN_MS -> PauseType.MICRO_PAUSE
            else -> PauseType.NONE
        }
        waveform.add(
            WaveformBin(
                timestampMs = elapsedMs,
                energyNormalized = norm,
                wpmAtBin = wpm,
                zone = zone,
                pauseType = activePause,
            ),
        )
        if (zone == DeliveryZone.RUSHED || markers.isEmpty()) {
            markers.add(
                TimelineMarker(
                    timestampMs = elapsedMs,
                    wpmAtPoint = wpm,
                    syllablesPerSec = sps,
                    energyDb = energyDb,
                    pitchVarianceScore = AcousticMath.pitchVarianceScore(voicedZcrHistory),
                    pauseType = activePause,
                    isRushedBurst = zone == DeliveryZone.RUSHED,
                ),
            )
        }
    }
}

private object AcousticMath {
    fun analyzePcmFrame(samples: ShortArray, length: Int): Pair<Float, Float> {
        var sumSq = 0.0
        var zeroCrossings = 0
        var prevSample = samples[0].toInt()
        for (i in 0 until length) {
            val s = samples[i].toInt()
            val preEmphasized = s - (0.95 * prevSample)
            sumSq += preEmphasized * preEmphasized
            if ((s >= 0 && prevSample < 0) || (s < 0 && prevSample >= 0)) {
                zeroCrossings++
            }
            prevSample = s
        }
        val rms = sqrt(sumSq / length) / 32768.0
        val db = if (rms > 1e-6) (20.0 * log10(rms)).toFloat() else -72f
        val zcr = zeroCrossings.toFloat() / length.toFloat()
        return db.coerceIn(-72f, 0f) to zcr
    }

    fun syllablesPerSec(elapsedMs: Long, count: Int, rollingWindowMs: Long): Float {
        if (elapsedMs <= 0L) return 0f
        val windowSec = min(elapsedMs, rollingWindowMs).coerceAtLeast(1_000L) / 1_000f
        return count / windowSec
    }

    fun rollingWpm(
        inSpeech: Boolean,
        silenceRunMs: Long,
        syllableCount: Int,
        sps: Float,
        syllablesPerWord: Float,
    ): Int {
        if (!inSpeech && silenceRunMs > 1_800L && syllableCount == 0) return 0
        return ((sps / syllablesPerWord) * 60f).roundToInt().coerceIn(0, 290)
    }

    fun classifyZone(wpm: Int, minWpm: Int, maxWpm: Int): DeliveryZone = when {
        wpm == 0 -> DeliveryZone.SILENCE
        wpm < minWpm -> DeliveryZone.TOO_SLOW
        wpm > maxWpm -> DeliveryZone.RUSHED
        else -> DeliveryZone.SWEET_SPOT
    }

    fun pauseRatioPercent(speechActiveMs: Long, totalSilenceMs: Long): Int {
        val total = speechActiveMs + totalSilenceMs
        if (total <= 0L) return 0
        return ((totalSilenceMs * 100L) / total).toInt().coerceIn(0, 95)
    }

    fun pitchVarianceScore(history: ArrayDeque<Float>): Int {
        if (history.size < 4) return 52
        val mean = history.average()
        var variance = 0.0
        for (value in history) {
            val diff = value - mean
            variance += diff * diff
        }
        val stdDev = sqrt(variance / history.size)
        return (stdDev * 950.0).roundToInt().coerceIn(18, 98)
    }
}

object FillerDetector {
    val DEFAULT_FILLERS = listOf(
        "um",
        "uh",
        "er",
        "ah",
        "like",
        "you know",
        "basically",
        "actually",
        "sort of",
    )

    fun detectFillers(
        transcript: String,
        totalDurationMs: Long,
        customWatchlist: List<String> = emptyList(),
    ): List<FillerHit> {
        if (transcript.isBlank()) return emptyList()
        val words = transcript.split(Regex("\\s+")).filter { it.isNotBlank() }
        val totalWords = max(words.size, 1)
        val combined = (DEFAULT_FILLERS + customWatchlist.map { it.trim().lowercase() })
            .filter { it.isNotBlank() }
            .distinct()
        val customSet = customWatchlist.map { it.trim().lowercase() }.toSet()

        val hits = mutableListOf<FillerHit>()
        val lowerTranscript = transcript.lowercase()
        for (phrase in combined) {
            val regex = Regex("""\b${Regex.escape(phrase)}\b""")
            for (match in regex.findAll(lowerTranscript)) {
                val prefixWords = lowerTranscript.substring(0, match.range.first)
                    .split(Regex("\\s+"))
                    .count { it.isNotBlank() }
                val ratio = prefixWords.toFloat() / totalWords.toFloat()
                val ts = (ratio * totalDurationMs).roundToLongSafe().coerceAtLeast(250L)
                hits.add(
                    FillerHit(
                        id = "${phrase}_$prefixWords",
                        phrase = phrase,
                        timestampMs = ts,
                        wordIndex = prefixWords,
                        isCustomWatchlist = phrase in customSet,
                    ),
                )
            }
        }
        return hits.sortedBy { it.timestampMs }
    }

    private fun Float.roundToLongSafe(): Long = this.roundToInt().toLong()
}

/**
 * Generates realistic rehearsed cadence frames and spoken transcript chunks
 * synced to the active script so users can practice in silent rooms or run
 * deterministic acoustic-cadence rehearsals without microphone hardware.
 */
object ScriptPacedRehearsalSimulator {
    data class SimulatedStep(
        val energyDb: Float,
        val zcr: Float,
        val transcriptSoFar: String?,
    )

    fun buildScriptCadenceStream(
        scriptBody: String,
        targetMinWpm: Int,
        targetMaxWpm: Int,
        durationSeconds: Int = 12,
    ): List<SimulatedStep> {
        val rawWords = scriptBody.split(Regex("\\s+")).filter { it.isNotBlank() }
        val baseWords = if (rawWords.isEmpty()) {
            listOf(
                "Today", "we", "anchor", "our", "launch", "around", "measurable", "customer",
                "retention,", "um,", "cutting", "onboarding", "friction", "by", "half",
                "while", "giving", "teams", "like", "yours", "instant", "clarity.",
            )
        } else {
            injectRealisticDeliveryMarkers(rawWords)
        }

        val totalFrames = (durationSeconds * 1000L / MermelsteinCadenceEngine.FRAME_MS).toInt()
        val steps = ArrayList<SimulatedStep>(totalFrames)
        val midpointWpm = (targetMinWpm + targetMaxWpm) / 2f
        val baseSyllableHz = (midpointWpm / 60f) * 1.48f

        for (frame in 0 until totalFrames) {
            val tSec = frame * 0.02f
            val inRhetoricalPause = tSec in 3.6f..4.45f || tSec in 8.8f..9.5f
            val inRushedWindow = tSec in 5.2f..7.1f
            val syllableFreq = if (inRushedWindow) baseSyllableHz * 1.48f else baseSyllableHz
            val envelope = if (inRhetoricalPause) {
                -54f + sin(tSec * 2f) * 1.5f
            } else {
                val mod = abs(sin(Math.PI * syllableFreq * tSec)).toFloat()
                -34f + mod * 22f
            }
            val zcr = if (inRhetoricalPause) 0.01f else 0.11f + 0.08f * sin(tSec * 3.1f)
            val progress = (frame + 1).toFloat() / totalFrames.toFloat()
            val wordCount = (progress * baseWords.size).roundToInt().coerceIn(1, baseWords.size)
            val transcriptUpdate = if (frame % 15 == 0 || frame == totalFrames - 1) {
                baseWords.take(wordCount).joinToString(" ")
            } else {
                null
            }
            steps.add(SimulatedStep(energyDb = envelope, zcr = zcr, transcriptSoFar = transcriptUpdate))
        }
        return steps
    }

    private fun injectRealisticDeliveryMarkers(words: List<String>): List<String> {
        val result = words.toMutableList()
        val hasUm = result.any {
            it.equals("um,", ignoreCase = true) || it.equals("um", ignoreCase = true)
        }
        if (result.size >= 8 && !hasUm) {
            result.add(5, "um,")
        }
        if (result.size >= 14 && result.none { it.equals("like", ignoreCase = true) }) {
            result.add(12, "like")
        }
        return result
    }
}
