package com.northfield.cadencecue

import com.northfield.cadencecue.domain.ExportSanitizer
import com.northfield.cadencecue.domain.FillerHit
import com.northfield.cadencecue.domain.SpeechSegment
import com.northfield.cadencecue.domain.TakeSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportSanitizerTest {

    @Test
    fun csvSanitizerNeutralizesFormulaInjectionPrefixes() {
        assertEquals("\"'=CMD('calc')\"", ExportSanitizer.sanitizeCsvCell("=CMD('calc')"))
        assertEquals("\"'+1234\"", ExportSanitizer.sanitizeCsvCell("+1234"))
        assertEquals("\"'-SUM(A1:A2)\"", ExportSanitizer.sanitizeCsvCell("-SUM(A1:A2)"))
        assertEquals("\"'@HYPERLINK()\"", ExportSanitizer.sanitizeCsvCell("@HYPERLINK()"))
        assertEquals("\"' =1+1\"", ExportSanitizer.sanitizeCsvCell(" =1+1"))
        assertEquals("\"Normal Title\"", ExportSanitizer.sanitizeCsvCell("Normal Title"))
    }

    @Test
    fun plainTextSummaryFormatsStatsAndFillerTimestamps() {
        val take = TakeSummary(
            id = "t1",
            speechId = "s1",
            speechTitle = "Q4 Keynote",
            recordedAtEpochMs = 1_000L,
            durationMs = 65_000L,
            averageWpm = 142,
            peakWpm = 178,
            targetMinWpm = 125,
            targetMaxWpm = 155,
            microPauseCount = 4,
            rhetoricalPauseCount = 3,
            extendedStallCount = 0,
            rushedBurstCount = 2,
            fillerCount = 1,
            pitchVarianceScore = 71,
            pauseRatioPercent = 18,
            transcript = "Hello team, um, welcome to launch day.",
            markers = emptyList(),
            fillers = listOf(FillerHit("um_2", "um", 4_200L, 2)),
            waveform = emptyList(),
        )
        val text = ExportSanitizer.buildPlainTextSummary(take)
        assertTrue(text.contains("Q4 Keynote"))
        assertTrue(text.contains("142 WPM"))
        assertTrue(text.contains("0:04"))
        assertTrue(text.contains("Hello team"))
    }

    @Test
    fun jsonImportRoundTripsAndEnforcesSizeBounds() {
        val scripts = listOf(
            SpeechSegment(
                id = "s1",
                title = "  Pitch  ",
                scriptBody = "Open with traction.",
                targetMinWpm = 40,
                targetMaxWpm = 140,
            ),
        )
        val encoded = ExportSanitizer.encodeScriptsJson(scripts, 999L)
        val decoded = ExportSanitizer.decodeScriptsJson(encoded.toByteArray())
        assertTrue(decoded.isSuccess)
        val item = decoded.getOrThrow().first()
        assertEquals("Pitch", item.title)
        assertEquals(70, item.targetMinWpm) // clamped safely

        val oversized = ByteArray(ExportSanitizer.MAX_IMPORT_BYTES + 10)
        val failResult = ExportSanitizer.decodeScriptsJson(oversized)
        assertFalse(failResult.isSuccess)
    }
}
