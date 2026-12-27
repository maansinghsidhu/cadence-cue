package com.northfield.cadencecue

import com.northfield.cadencecue.domain.CuePreset
import com.northfield.cadencecue.domain.DeliveryZone
import com.northfield.cadencecue.domain.FillerDetector
import com.northfield.cadencecue.domain.MermelsteinCadenceEngine
import com.northfield.cadencecue.domain.ScriptPacedRehearsalSimulator
import com.northfield.cadencecue.domain.SpeechSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sin

class MermelsteinCadenceEngineTest {
    @Test
    fun syllableEnvelopeProducesRealisticWpmAndRhetoricalPauses() {
        val engine = MermelsteinCadenceEngine(targetMinWpm = 120, targetMaxWpm = 155)
        val speech = SpeechSegment(
            id = "s1",
            title = "Keynote Test",
            scriptBody = "Today we ship faster acoustic coaching with clear pauses.",
            targetMinWpm = 120,
            targetMaxWpm = 155,
            cuePreset = CuePreset.KEYNOTE,
        )

        val steps = ScriptPacedRehearsalSimulator.buildScriptCadenceStream(
            scriptBody = speech.scriptBody,
            targetMinWpm = 120,
            targetMaxWpm = 155,
            durationSeconds = 12,
        )
        steps.forEach { step ->
            engine.processEnvelopeFrame(step.energyDb, step.zcr)
            step.transcriptSoFar?.let { engine.ingestTranscriptUpdate(it) }
        }
        val summary = engine.buildTakeSummary(
            takeId = "t1",
            speech = speech,
            recordedAtEpochMs = 1_700_000_000_000L,
        )

        assertTrue("Expected positive avg WPM, got ${summary.averageWpm}", summary.averageWpm in 85..220)
        assertTrue("Expected rhetorical pauses >= 1", summary.rhetoricalPauseCount >= 1)
        assertTrue("Expected waveform bins >= 20", summary.waveform.size >= 20)
        assertTrue("Expected pause ratio > 0", summary.pauseRatioPercent > 0)
    }

    @Test
    fun pcmFrameProcessingTracksSpeechAndSilenceZones() {
        val engine = MermelsteinCadenceEngine(targetMinWpm = 120, targetMaxWpm = 160)
        val voicedFrame = ShortArray(MermelsteinCadenceEngine.FRAME_SAMPLES) { idx ->
            val envelope = abs(sin(idx * 0.05))
            (sin(idx * 0.28) * 14_000 * envelope).toInt().toShort()
        }
        val silentFrame = ShortArray(MermelsteinCadenceEngine.FRAME_SAMPLES) { 0 }

        repeat(40) { engine.processPcmFrame(voicedFrame) }
        repeat(35) { engine.processPcmFrame(silentFrame) }
        repeat(40) { engine.processPcmFrame(voicedFrame) }

        val snap = engine.currentSnapshot()
        val totalPauses = snap.microPauseCount + snap.rhetoricalPauseCount
        assertTrue("Expected micro or rhetorical pause count > 0", totalPauses >= 1)
        assertTrue("Expected waveform samples captured", snap.waveformSamples.isNotEmpty())
        assertTrue("Expected zone to be valid", snap.zone in DeliveryZone.entries)
    }

    @Test
    fun fillerDetectorFlagsDefaultAndCustomWatchlistPhrases() {
        val transcript = "Today we, um, reduced latency by like forty percent and honestly shipped on time."
        val hits = FillerDetector.detectFillers(
            transcript = transcript,
            totalDurationMs = 10_000L,
            customWatchlist = listOf("honestly"),
        )
        val phrases = hits.map { it.phrase }
        assertTrue("Expected 'um'", "um" in phrases)
        assertTrue("Expected 'like'", "like" in phrases)
        assertTrue("Expected custom 'honestly'", "honestly" in phrases)
        assertEquals(true, hits.first { it.phrase == "honestly" }.isCustomWatchlist)
    }
}
