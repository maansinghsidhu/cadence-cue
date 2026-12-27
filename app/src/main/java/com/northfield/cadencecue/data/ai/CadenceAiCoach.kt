package com.northfield.cadencecue.data.ai

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.northfield.cadencecue.domain.CritiqueSectionFlag
import com.northfield.cadencecue.domain.DeliveryCritique
import com.northfield.cadencecue.domain.ExportSanitizer
import com.northfield.cadencecue.domain.TakeSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

class CadenceAiCoach(private val context: Context) {
    private val appContext = context.applicationContext
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun critiqueTake(take: TakeSummary, scriptBody: String): DeliveryCritique =
        withContext(Dispatchers.IO) {
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                return@withContext offlineHeuristicCritique(take, scriptBody)
            }
            runCatching {
                val model = Firebase.ai(backend = GenerativeBackend.googleAI())
                    .generativeModel("gemini-2.5-flash")
                val burstSummary = take.markers
                    .filter { it.isRushedBurst || it.fillerWord != null }
                    .take(12)
                    .joinToString("; ") { marker ->
                        val ts = ExportSanitizer.formatTimestampMs(marker.timestampMs)
                        val tag = marker.fillerWord?.let { "filler='$it'" } ?: "rushed=${marker.wpmAtPoint}wpm"
                        "$ts($tag)"
                    }
                val prompt = buildString {
                    appendLine("You are an executive speech coach. Analyze this rehearsal take and return STRICT JSON")
                    appendLine("matching keys: overallVerdict (string), pacingScore (int 0..100),")
                    appendLine("rushedSections (array of {label, timestampRange, diagnosis, coachingCue}),")
                    appendLine("annotatedScriptWithBreathCues (string inserting [BREATH 0.8s] cues),")
                    appendLine("tightenedStarRewrite (string concise STAR-format rewrite).")
                    appendLine("Target WPM: ${take.targetMinWpm}-${take.targetMaxWpm}. Avg WPM: ${take.averageWpm}.")
                    appendLine("Peak WPM: ${take.peakWpm}. Pause Ratio: ${take.pauseRatioPercent}%.")
                    appendLine("Fillers: ${take.fillerCount}. Markers: $burstSummary")
                    appendLine("Script:\n${scriptBody.take(2_500)}")
                    appendLine("Transcript:\n${take.transcript.take(2_500)}")
                }
                val raw = model.generateContent(prompt).text.orEmpty()
                parseCritiqueJson(raw)?.copy(generatedByCloudAi = true)
                    ?: offlineHeuristicCritique(take, scriptBody)
            }.getOrElse {
                offlineHeuristicCritique(take, scriptBody)
            }
        }

    fun offlineHeuristicCritique(take: TakeSummary, scriptBody: String): DeliveryCritique {
        val inZone = take.averageWpm in take.targetMinWpm..take.targetMaxWpm
        val pacePenalty = when {
            take.averageWpm > take.targetMaxWpm -> (take.averageWpm - take.targetMaxWpm).coerceAtMost(30)
            take.averageWpm < take.targetMinWpm -> (take.targetMinWpm - take.averageWpm).coerceAtMost(25)
            else -> 0
        }
        val fillerPenalty = (take.fillerCount * 5).coerceAtMost(25)
        val score = (94 - pacePenalty - fillerPenalty).coerceIn(35, 98)

        val verdict = when {
            inZone && take.fillerCount <= 1 ->
                "Controlled studio cadence (${take.averageWpm} WPM) with clean rhetorical pauses."
            take.rushedBurstCount > 0 ->
                "Detected ${take.rushedBurstCount} rushed burst(s) peaking at ${take.peakWpm} WPM. " +
                    "Anchor transitions with 0.8s breath pauses."
            else ->
                "Average pace ${take.averageWpm} WPM vs ${take.targetMinWpm}-${take.targetMaxWpm} WPM target. " +
                    "Replace ${take.fillerCount} filler hit(s) with silent resets."
        }

        val flags = buildOfflineFlags(take)
        val sourceText = scriptBody.ifBlank { take.transcript }
        val sentences = sourceText.split(Regex("(?<=[.!?])\\s+")).filter { it.isNotBlank() }
        val breathAnnotated = if (sentences.isEmpty()) {
            "[BREATH 0.8s] Pause before your opening hook and emphasize concrete outcomes."
        } else {
            sentences.joinToString("\n[BREATH 0.8s] ")
        }
        val starRewrite = buildStarRewrite(sentences)

        return DeliveryCritique(
            overallVerdict = verdict,
            pacingScore = score,
            rushedSections = flags,
            annotatedScriptWithBreathCues = breathAnnotated,
            tightenedStarRewrite = starRewrite,
            generatedByCloudAi = false,
        )
    }

    private fun buildOfflineFlags(take: TakeSummary): List<CritiqueSectionFlag> {
        val flags = mutableListOf<CritiqueSectionFlag>()
        take.markers.firstOrNull { it.isRushedBurst }?.let { rushedMarker ->
            flags.add(
                CritiqueSectionFlag(
                    label = "High-Velocity Burst",
                    timestampRange = ExportSanitizer.formatTimestampMs(rushedMarker.timestampMs),
                    diagnosis = "Cadence climbed to ${rushedMarker.wpmAtPoint} WPM above your ceiling.",
                    coachingCue = "Drop pitch slightly and hold a 0.8s breath cue before the key metric.",
                ),
            )
        }
        take.fillers.firstOrNull()?.let { hit ->
            flags.add(
                CritiqueSectionFlag(
                    label = "Filler Cluster ('${hit.phrase}')",
                    timestampRange = ExportSanitizer.formatTimestampMs(hit.timestampMs),
                    diagnosis = "Hesitation filler appeared during clause transition.",
                    coachingCue = "Close mouth for 0.5s instead of vocalizing '${hit.phrase}'.",
                ),
            )
        }
        if (flags.isEmpty()) {
            flags.add(
                CritiqueSectionFlag(
                    label = "Steady Opening",
                    timestampRange = "0:00",
                    diagnosis = "Balanced cadence inside your target corridor.",
                    coachingCue = "Maintain 18-24% pause ratio across closing remarks.",
                ),
            )
        }
        return flags
    }

    private fun buildStarRewrite(sentences: List<String>): String = buildString {
        append("Situation & Task: ")
        append(sentences.firstOrNull()?.take(140) ?: "Set clear context in one sentence.")
        append("\nAction: ")
        append(sentences.getOrNull(1)?.take(160) ?: "Highlight your decisive engineering or product action.")
        append("\nResult: ")
        append(
            sentences.lastOrNull()?.take(150)
                ?: "Close with the verified measurable impact and pause 1.0s.",
        )
    }

    private fun parseCritiqueJson(raw: String): DeliveryCritique? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        val slice = raw.substring(start, end + 1)
        return runCatching { json.decodeFromString<DeliveryCritique>(slice) }.getOrNull()
    }
}
