package com.northfield.cadencecue.domain

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object ExportSanitizer {
    const val MAX_IMPORT_BYTES = 512 * 1024
    const val MAX_IMPORT_SCRIPTS = 200

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    private val dangerousCsvPrefixes = setOf('=', '+', '-', '@', '\t', '\r')

    fun sanitizeCsvCell(raw: String): String {
        val cleaned = raw.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')
        val trimmedStart = cleaned.trimStart()
        val firstChar = cleaned.firstOrNull()
        val trimmedFirst = trimmedStart.firstOrNull()
        val needsPrefix = (firstChar != null && firstChar in dangerousCsvPrefixes) ||
            (trimmedFirst != null && trimmedFirst in dangerousCsvPrefixes)
        val safeValue = if (needsPrefix) "'$cleaned" else cleaned
        val escaped = safeValue.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    fun buildCsvReport(takes: List<TakeSummary>): String {
        val header = listOf(
            "Take ID",
            "Speech Title",
            "Recorded Epoch Ms",
            "Duration Sec",
            "Avg WPM",
            "Peak WPM",
            "Target Min WPM",
            "Target Max WPM",
            "Pause Ratio %",
            "Rhetorical Pauses",
            "Micro Pauses",
            "Rushed Bursts",
            "Filler Count",
            "Pitch Variance",
        ).joinToString(",")

        val rows = takes.map { take ->
            listOf(
                take.id,
                take.speechTitle,
                take.recordedAtEpochMs.toString(),
                (take.durationMs / 1000L).toString(),
                take.averageWpm.toString(),
                take.peakWpm.toString(),
                take.targetMinWpm.toString(),
                take.targetMaxWpm.toString(),
                take.pauseRatioPercent.toString(),
                take.rhetoricalPauseCount.toString(),
                take.microPauseCount.toString(),
                take.rushedBurstCount.toString(),
                take.fillerCount.toString(),
                take.pitchVarianceScore.toString(),
            ).joinToString(",") { sanitizeCsvCell(it) }
        }
        return (listOf(header) + rows).joinToString("\n")
    }

    fun buildPlainTextSummary(take: TakeSummary): String = buildString {
        appendLine("CadenceCue Rehearsal Summary — ${take.speechTitle}")
        appendLine(
            "Duration: ${take.durationMs / 1000L}s | " +
                "Avg Pace: ${take.averageWpm} WPM (Peak ${take.peakWpm} WPM)",
        )
        appendLine(
            "Target Zone: ${take.targetMinWpm}-${take.targetMaxWpm} WPM | " +
                "Pause Ratio: ${take.pauseRatioPercent}%",
        )
        appendLine(
            "Pauses: ${take.rhetoricalPauseCount} rhetorical, ${take.microPauseCount} micro | " +
                "Rushed Bursts: ${take.rushedBurstCount} | Fillers: ${take.fillerCount}",
        )
        if (take.fillers.isNotEmpty()) {
            val fillerBreakdown = take.fillers.joinToString(", ") {
                "\"${it.phrase}\" @ ${formatTimestampMs(it.timestampMs)}"
            }
            appendLine("Filler Markers: $fillerBreakdown")
        }
        if (take.transcript.isNotBlank()) {
            appendLine()
            appendLine("Transcript:")
            appendLine(take.transcript)
        }
    }

    fun encodeScriptsJson(scripts: List<SpeechSegment>, exportedAtEpochMs: Long): String {
        val bounded = scripts.take(MAX_IMPORT_SCRIPTS)
        return json.encodeToString(ExportPackage(exportedAtEpochMs = exportedAtEpochMs, scripts = bounded))
    }

    fun decodeScriptsJson(rawBytes: ByteArray): Result<List<SpeechSegment>> = runCatching {
        require(rawBytes.size <= MAX_IMPORT_BYTES) {
            "Import exceeds 512 KB safety limit (${rawBytes.size} bytes)."
        }
        val text = rawBytes.decodeToString()
        val parsed = json.decodeFromString<ExportPackage>(text)
        require(parsed.scripts.size <= MAX_IMPORT_SCRIPTS) {
            "Import exceeds $MAX_IMPORT_SCRIPTS scripts safety limit."
        }
        parsed.scripts.map { script ->
            script.copy(
                title = script.title.trim().take(120).ifBlank { "Untitled Script" },
                scriptBody = script.scriptBody.trim().take(20_000),
                targetMinWpm = script.targetMinWpm.coerceIn(70, 210),
                targetMaxWpm = script.targetMaxWpm.coerceIn(90, 260)
                    .coerceAtLeast(script.targetMinWpm.coerceIn(70, 210) + 10),
                timeBudgetSeconds = script.timeBudgetSeconds.coerceIn(15, 3600),
            )
        }
    }

    fun formatTimestampMs(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return "%d:%02d".format(mins, secs)
    }
}
