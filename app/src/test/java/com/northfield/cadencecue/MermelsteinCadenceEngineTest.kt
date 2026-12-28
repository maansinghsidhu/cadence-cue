package com.northfield.cadencecue

import com.northfield.cadencecue.domain.DeliveryZone
import com.northfield.cadencecue.domain.FillerDetector
import com.northfield.cadencecue.domain.MermelsteinCadenceEngine
import com.northfield.cadencecue.domain.PauseType
import com.northfield.cadencecue.domain.ScriptPacedRehearsalSimulator
import com.northfield.cadencecue.domain.SpeechSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class MermelsteinCadenceEngineTest {

    @Test
    fun syntheticPcmSyllablesProduceValidWpmAndPauseClassification() {
        val engine = MermelsteinCadenceEngine(targetMinWpm = 120, targetMaxWpm = 155)
        val frameSamples = MermelsteinCadenceEngine.FRAME_SAMPLES
        val buf = ShortArray(frameSamples)

        // 3 seconds of modulated speech (~3.5 syllables/sec -> ~142 WPM)
        for (frameIdx in 0 until 150) {
            val tBase = frameIdx * 0.02
            val syllableEnv = 0.25 + 0.75 * kotlin.math.abs(sin(PI * 3.5 * tBase))
            for (s in 0 until frameSamples) {
                val t = tBase + s / 16000.0
                val carrier = sin(2.0 * PI * 220.0 * t)
                buf[s] = (carrier * syllableEnv * 14000.0).toInt().toShort()
            }
            engine.processPcmFrame(buf)
        }

        // 700ms rhetorical pause (35 silent frames)
        val silent = ShortArray(frameSamples)
        repeat(35) { engine.processPcmFrame(silent) }

        // Resume speech to close out the rhetorical pause marker
        for (frameIdx in 0 until 20) {
            for (s in 0 until frameSamples) {
                val t = frameIdx * 0.02 + s / 16000.0
                buf[s] = (sin(2.0 * PI * 220.0 * t) * 12000.0).toInt().toShort()
            }
            engine.processPcmFrame(buf)
        }

        val speech = SpeechSegment(id = "s1", title = "Keynote", scriptBody = "Test script")
        val take = engine.buildTakeSummary("t1", speech, 1_000L)

        assertTrue("Expected positive average WPM, got ${take.averageWpm}", take.averageWpm > 60)
        assertTrue("Expected rhetorical pause >= 1", take.rhetoricalPauseCount >= 1)
        assertTrue("Expected pause ratio > 0", take.pauseRatioPercent > 0)
        assertTrue(take.markers.any { it.pauseType == PauseType.RHETORICAL_PAUSE })
    }

    @Test
    fun fillerDetectorRespectsWordBoundariesAndCustomWatchlist() {
        val transcript = "Um, the umbrella is likely ready, you know, literally today."
        val hits = FillerDetector.detectFillers(
            transcript = transcript,
            totalDurationMs = 10_000L,
            customWatchlist = listOf("literally"),
        )
        val phrases = hits.map { it.phrase }
        assertTrue(phrases.contains("um"))
        assertTrue(phrases.contains("you know"))
        assertTrue(phrases.contains("literally"))
        // "umbrella" must not match "um"; "likely" must not match "like"
        assertEquals(3, hits.size)
        assertTrue(hits.first { it.phrase == "literally" }.isCustomWatchlist)
    }

    @Test
    fun simulatorGeneratesRushedWindowAndFillers() {
        val steps = ScriptPacedRehearsalSimulator.buildScriptCadenceStream(
            scriptBody = "Today we launch our offline cadence studio for speakers worldwide.",
            targetMinWpm = 125,
            targetMaxWpm = 150,
            durationSeconds = 12,
        )
        val engine = MermelsteinCadenceEngine(125, 150)
        steps.forEach { step ->
            engine.processEnvelopeFrame(step.energyDb, step.zcr)
            step.transcriptSoFar?.let { engine.ingestTranscriptUpdate(it) }
        }
        val summary = engine.buildTakeSummary(
            takeId = "sim1",
            speech = SpeechSegment(id = "s", title = "Sim", scriptBody = "Body"),
            recordedAtEpochMs = 500L,
        )
        assertTrue(summary.waveform.isNotEmpty())
        assertTrue(summary.waveform.any { it.zone == DeliveryZone.SWEET_SPOT || it.zone == DeliveryZone.RUSHED })
        assertTrue(summary.fillers.isNotEmpty())
    }
}
