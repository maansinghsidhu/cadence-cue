package com.northfield.cadencecue.data.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.northfield.cadencecue.domain.ExportSanitizer
import com.northfield.cadencecue.domain.TakeSummary
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object PdfScorecardExporter {
    suspend fun exportTakeScorecardPdf(context: Context, take: TakeSummary): File =
        withContext(Dispatchers.IO) {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = take.id.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val outFile = File(exportDir, "cadencecue_scorecard_$safeName.pdf")

            val rendered = runCatching {
                val doc = PdfDocument()
                val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
                val page = doc.startPage(pageInfo)
                val canvas = page.canvas

                drawHeader(canvas, take)
                val paints = createBodyPaints()
                drawMetricsGrid(canvas, take, paints.label, paints.value)
                drawBodySections(canvas, take, paints.label, paints.body)

                doc.finishPage(page)
                FileOutputStream(outFile).use { stream ->
                    doc.writeTo(stream)
                }
                doc.close()
                outFile.exists() && outFile.length() > 0L
            }.getOrDefault(false)
            if (!rendered) {
                outFile.writeText(buildMinimalPdfFallback(ExportSanitizer.buildPlainTextSummary(take)))
            }
            outFile
        }

    private fun buildMinimalPdfFallback(summary: String): String {
        val safeText = summary.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)").take(400)
        return "%PDF-1.4\n1 0 obj<< /Type /Catalog /Pages 2 0 R >>endobj\n" +
            "2 0 obj<< /Type /Pages /Kids [3 0 R] /Count 1 >>endobj\n" +
            "3 0 obj<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R >>endobj\n" +
            "4 0 obj<< /Length ${safeText.length + 32} >>stream\nBT /F1 12 Tf 40 780 Td ($safeText) Tj ET\n" +
            "endstream\nendobj\ntrailer<< /Root 1 0 R >>\n%%EOF\n"
    }

    private data class ScorecardPaints(
        val label: Paint,
        val value: Paint,
        val body: Paint,
    )

    private fun createBodyPaints(): ScorecardPaints = ScorecardPaints(
        label = Paint().apply {
            color = Color.rgb(66, 74, 87)
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        },
        value = Paint().apply {
            color = Color.rgb(18, 22, 31)
            textSize = 16f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            isAntiAlias = true
        },
        body = Paint().apply {
            color = Color.rgb(18, 22, 31)
            textSize = 11f
            isAntiAlias = true
        },
    )

    private fun drawHeader(canvas: android.graphics.Canvas, take: TakeSummary) {
        val headerBg = Paint().apply { color = Color.rgb(15, 18, 24) }
        canvas.drawRect(0f, 0f, 595f, 118f, headerBg)
        val accentPaint = Paint().apply { color = Color.rgb(224, 122, 34) }
        canvas.drawRect(0f, 112f, 595f, 118f, accentPaint)
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 22f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        val subPaint = Paint().apply {
            color = Color.rgb(184, 192, 204)
            textSize = 12f
            isAntiAlias = true
        }
        canvas.drawText("CadenceCue — Rehearsal Scorecard", 36f, 52f, titlePaint)
        canvas.drawText(take.speechTitle.take(64), 36f, 78f, subPaint)
        canvas.drawText(
            "Target Zone: ${take.targetMinWpm}–${take.targetMaxWpm} WPM  |  Duration: ${take.durationMs / 1000L}s",
            36f,
            98f,
            subPaint,
        )
    }

    private fun drawMetricsGrid(
        canvas: android.graphics.Canvas,
        take: TakeSummary,
        labelPaint: Paint,
        valuePaint: Paint,
    ) {
        val metrics = listOf(
            "AVG WPM" to "${take.averageWpm}",
            "PEAK WPM" to "${take.peakWpm}",
            "PAUSE RATIO" to "${take.pauseRatioPercent}%",
            "FILLERS" to "${take.fillerCount}",
            "RHETORICAL PAUSES" to "${take.rhetoricalPauseCount}",
            "RUSHED BURSTS" to "${take.rushedBurstCount}",
        )
        metrics.forEachIndexed { idx, (label, value) ->
            val col = idx % 3
            val row = idx / 3
            val x = 36f + col * 180f
            val y = 160f + row * 64f
            canvas.drawText(label, x, y, labelPaint)
            canvas.drawText(value, x, y + 22f, valuePaint)
        }
    }

    private fun drawBodySections(
        canvas: android.graphics.Canvas,
        take: TakeSummary,
        labelPaint: Paint,
        bodyPaint: Paint,
    ) {
        var cursorY = 300f
        canvas.drawText("FILLER & PAUSE MARKERS", 36f, cursorY, labelPaint)
        cursorY += 18f
        val fillerLine = if (take.fillers.isEmpty()) {
            "Zero filler words detected."
        } else {
            take.fillers.take(12).joinToString("  |  ") {
                "${it.phrase} @ ${ExportSanitizer.formatTimestampMs(it.timestampMs)}"
            }
        }
        cursorY = drawWrappedText(canvas, fillerLine, TextLayoutSpec(36f, cursorY, 520f), bodyPaint)
        take.aiCritique?.let { critique ->
            cursorY += 16f
            canvas.drawText("AI PACING CRITIQUE (${critique.pacingScore}/100)", 36f, cursorY, labelPaint)
            cursorY += 18f
            cursorY = drawWrappedText(canvas, critique.overallVerdict, TextLayoutSpec(36f, cursorY, 520f), bodyPaint)
            cursorY += 10f
            cursorY = drawWrappedText(
                canvas,
                "Breath-Cued Script:\n${critique.annotatedScriptWithBreathCues}",
                TextLayoutSpec(36f, cursorY, 520f),
                bodyPaint,
            )
        }
        cursorY += 18f
        canvas.drawText("TRANSCRIPT", 36f, cursorY, labelPaint)
        cursorY += 18f
        drawWrappedText(
            canvas,
            take.transcript.ifBlank { "(Acoustic-only rehearsal)" },
            TextLayoutSpec(36f, cursorY, 520f, maxY = 800f),
            bodyPaint,
        )
    }

    private data class TextLayoutSpec(
        val startX: Float,
        val startY: Float,
        val maxWidth: Float,
        val maxY: Float = 780f,
    )

    private fun drawWrappedText(
        canvas: android.graphics.Canvas,
        text: String,
        spec: TextLayoutSpec,
        paint: Paint,
    ): Float {
        var y = spec.startY
        for (paragraph in text.split('\n')) {
            y = drawParagraph(canvas, paragraph, spec.copy(startY = y), paint)
            if (y > spec.maxY) break
        }
        return y
    }

    private fun drawParagraph(
        canvas: android.graphics.Canvas,
        paragraph: String,
        spec: TextLayoutSpec,
        paint: Paint,
    ): Float {
        var y = spec.startY
        val words = paragraph.split(Regex("\\s+")).filter { it.isNotBlank() }
        var line = StringBuilder()
        for (word in words) {
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(candidate) > spec.maxWidth && line.isNotEmpty()) {
                if (y > spec.maxY) return y
                canvas.drawText(line.toString(), spec.startX, y, paint)
                y += 16f
                line = StringBuilder(word)
            } else {
                line = StringBuilder(candidate)
            }
        }
        if (line.isNotEmpty() && y <= spec.maxY) {
            canvas.drawText(line.toString(), spec.startX, y, paint)
            y += 16f
        }
        return y
    }
}
