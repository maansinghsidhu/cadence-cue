package com.northfield.cadencecue.data.ai

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.ai
import com.northfield.cadencecue.domain.CritiqueSectionFlag
import com.northfield.cadencecue.domain.DeliveryCritique
import com.northfield.cadencecue.domain.ExportSanitizer
import com.northfield.cadencecue.domain.TakeSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

class FirebaseAiCoachService(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun analyzeTake(take: TakeSummary, scriptBody: String): DeliveryCritique =
        withContext(Dispatchers.IO) {
            val isFirebaseInitialized = runCatching {
                FirebaseApp.getApps(context).isNotEmpty()
            }.getOrDefault(false)

            if (!isFirebaseInitialized) {
                return@withContext buildOfflineCritique(take, scriptBody)
            }

            val prompt = buildPrompt(take, scriptBody)
            val cloudResult = runCatching {
                val model = Firebase.ai.generativeModel("gemini-2.5-flash")
                val response = model.generateContent(prompt)
                val raw = response.text.orEmpty()
                parseCritiqueJson(raw)?.copy(generatedByCloudAi = true)
            }.getOrNull()

            cloudResult ?: buildOfflineCritique(take, scriptBody)
        }

    private fun buildPrompt(take: TakeSummary, scriptBody: String): String {
        val rushedTimestamps = take.markers
            .filter { it.isRushedBurst }
            .take(5)
            .joinToString(", ") {
                "${ExportSanitizer.formatTimestampMs(it.timestampMs)} (${it.wpmAtPoint} WPM)"
            }
        val fillerSummary = take.fillers
            .take(8)
            .joinToString(", ") {
                "${it.phrase}@${ExportSanitizer.formatTimestampMs(it.timestampMs)}"
            }

        return """
            You are a broadcast speech delivery coach. Analyze this rehearsal telemetry and script.
            Return ONLY valid JSON matching this schema:
            {
              "overallVerdict": "2 concise sentences",
              "pacingScore": 0-100,
              "rushedSections": [
                {"label":"...", "timestampRange":"0:05-0:08", "diagnosis":"...", "coachingCue":"..."}
              ],
              "annotatedScriptWithBreathCues": "script with [BREATH 0.8s] cues inserted",
              "tightenedStarRewrite": "concise STAR answer rewrite"
            }

            Telemetry:
            - Title: ${take.speechTitle}
            - Average WPM: ${take.averageWpm} (target ${take.targetMinWpm}-${take.targetMaxWpm} WPM)
            - Peak WPM: ${take.peakWpm}
            - Pause Ratio: ${take.pauseRatioPercent}%
              (rhetorical: ${take.rhetoricalPauseCount}, micro: ${take.microPauseCount})
            - Rushed Bursts: $rushedTimestamps
            - Fillers: $fillerSummary
            - Transcript: ${take.transcript.take(1500)}
            - Script: ${scriptBody.take(1500)}
        """.trimIndent()
    }

    private fun parseCritiqueJson(raw: String): DeliveryCritique? {
        val cleaned = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return runCatching {
            json.decodeFromString<DeliveryCritique>(cleaned.substring(start, end + 1))
        }.getOrNull()
    }

    fun buildOfflineCritique(take: TakeSummary, scriptBody: String): DeliveryCritique {
        val rushedFlags = take.markers
            .filter { it.isRushedBurst }
            .take(3)
            .mapIndexed { idx, marker ->
                val ts = ExportSanitizer.formatTimestampMs(marker.timestampMs)
                CritiqueSectionFlag(
                    label = "Rushed Cadence Window #${idx + 1}",
                    timestampRange = ts,
                    diagnosis = "Spoke at ${marker.wpmAtPoint} WPM above your " +
                        "${take.targetMaxWpm} WPM ceiling.",
                    coachingCue = "Insert a 0.8s down-inflection breath pause before the key noun.",
                )
            }
            .ifEmpty {
                listOf(
                    CritiqueSectionFlag(
                        label = "Baseline Cadence Check",
                        timestampRange = "0:00-${ExportSanitizer.formatTimestampMs(take.durationMs)}",
                        diagnosis = "Average pace was ${take.averageWpm} WPM with " +
                            "${take.rhetoricalPauseCount} rhetorical pauses.",
                        coachingCue = "Hold 0.6s after your headline metric so listeners absorb the number.",
                    ),
                )
            }

        val sourceText = scriptBody.ifBlank { take.transcript }
        val sentences = sourceText.split(Regex("(?<=[.!?])\\s+")).filter { it.isNotBlank() }
        val breathAnnotated = if (sentences.isEmpty()) {
            "[BREATH 0.8s] Anchor your opening claim, pause after the metric, and close crisply."
        } else {
            sentences.mapIndexed { index, sentence ->
                if (index % 2 == 0) "$sentence [BREATH 0.8s]" else sentence
            }.joinToString(" ")
        }

        val starRewrite = if (sentences.size >= 2) {
            "Situation/Action: ${sentences.first().trim()} Result: ${sentences.last().trim()}"
        } else {
            "Situation: Bottleneck hit onboarding velocity. Action: Shipped automated triage. " +
                "Result: Cut wait time 42%."
        }

        val fillerPenalty = (take.fillerCount * 5).coerceAtMost(25)
        val rushPenalty = (take.rushedBurstCount * 6).coerceAtMost(25)
        val score = (92 - fillerPenalty - rushPenalty).coerceIn(45, 98)

        return DeliveryCritique(
            overallVerdict = "Delivered at ${take.averageWpm} WPM with ${take.pauseRatioPercent}% pause ratio and " +
                "${take.fillerCount} filler hits. Slow slightly on transitions to boost authority.",
            pacingScore = score,
            rushedSections = rushedFlags,
            annotatedScriptWithBreathCues = breathAnnotated,
            tightenedStarRewrite = starRewrite,
            generatedByCloudAi = false,
        )
    }
}
