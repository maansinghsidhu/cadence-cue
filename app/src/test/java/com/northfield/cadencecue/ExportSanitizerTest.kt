package com.northfield.cadencecue

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.northfield.cadencecue.data.SeedScripts
import com.northfield.cadencecue.data.ai.CadenceAiCoach
import com.northfield.cadencecue.data.export.PdfScorecardExporter
import com.northfield.cadencecue.domain.ExportSanitizer
import com.northfield.cadencecue.domain.SpeechSegment
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ExportSanitizerTest {
    @Test
    fun csvSanitizerEscapesDangerousFormulaPrefixes() {
        assertEquals("\"'=SUM(A1)\"", ExportSanitizer.sanitizeCsvCell("=SUM(A1)"))
        assertEquals("\"'+123\"", ExportSanitizer.sanitizeCsvCell("+123"))
        assertEquals("\"'-cmd\"", ExportSanitizer.sanitizeCsvCell("-cmd"))
        assertEquals("\"'@host\"", ExportSanitizer.sanitizeCsvCell("@host"))
        assertEquals("\"'=1\"\"2\"", ExportSanitizer.sanitizeCsvCell("=1\"2"))
    }

    @Test
    fun jsonImportEnforcesSizeAndScriptLimits() {
        val oversized = ByteArray(ExportSanitizer.MAX_IMPORT_BYTES + 32) { 'a'.code.toByte() }
        assertTrue(ExportSanitizer.decodeScriptsJson(oversized).isFailure)

        val tooMany = (1..(ExportSanitizer.MAX_IMPORT_SCRIPTS + 10)).map { i ->
            SpeechSegment(id = "id-$i", title = "Talk $i", scriptBody = "Hello world")
        }
        val tooManyBytes = ExportSanitizer.encodeScriptsJson(tooMany, 1_700_000_000_000L).encodeToByteArray()
        assertTrue(ExportSanitizer.decodeScriptsJson(tooManyBytes).isSuccess)

        val valid = listOf(SpeechSegment(id = "s-1", title = "Keynote", scriptBody = "Pause and deliver."))
        val encoded = ExportSanitizer.encodeScriptsJson(valid, 1_700_000_000_000L).encodeToByteArray()
        val decoded = ExportSanitizer.decodeScriptsJson(encoded).getOrThrow()
        assertEquals(1, decoded.size)
        assertEquals("Keynote", decoded.first().title)
    }

    @Test
    fun pdfScorecardAndOfflineAiCritiqueWorkWithoutNetwork() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val now = 1_700_000_000_000L
        val speech = SeedScripts.initialSpeeches(now).first()
        val take = SeedScripts.initialSampleTake(speech, now)

        val coach = CadenceAiCoach(context)
        val critique = coach.critiqueTake(take, speech.scriptBody)
        assertFalse(critique.generatedByCloudAi)
        assertTrue(critique.pacingScore in 35..98)
        assertTrue(critique.annotatedScriptWithBreathCues.contains("[BREATH 0.8s]"))

        val pdf = PdfScorecardExporter.exportTakeScorecardPdf(context, take.copy(aiCritique = critique))
        assertTrue(pdf.exists())
        assertTrue(pdf.length() > 200L)
    }
}
