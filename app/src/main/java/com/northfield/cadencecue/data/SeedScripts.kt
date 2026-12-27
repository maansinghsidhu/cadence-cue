package com.northfield.cadencecue.data

import com.northfield.cadencecue.domain.CuePreset
import com.northfield.cadencecue.domain.MermelsteinCadenceEngine
import com.northfield.cadencecue.domain.ScriptPacedRehearsalSimulator
import com.northfield.cadencecue.domain.SpeechSegment
import com.northfield.cadencecue.domain.TakeSummary

object SeedScripts {
    fun initialSpeeches(nowMs: Long): List<SpeechSegment> = listOf(
        SpeechSegment(
            id = "speech_keynote_launch",
            title = "Product Launch Keynote",
            scriptBody = "Good morning everyone. Today we are retiring three legacy workflows and " +
                "introducing instant acoustic pacing right on your device. Notice how every pause " +
                "gives the audience room to absorb the core metric: forty percent faster onboarding " +
                "with zero cloud upload delay. Take a steady breath here, anchor your voice, and " +
                "close with our two-week rollout guarantee.",
            targetMinWpm = 125,
            targetMaxWpm = 155,
            timeBudgetSeconds = 180,
            cuePreset = CuePreset.KEYNOTE,
            upcomingAtEpochMs = nowMs + 3 * 24 * 60 * 60 * 1000L,
            updatedAtEpochMs = nowMs,
            isFavorite = true,
        ),
        SpeechSegment(
            id = "speech_star_interview",
            title = "STAR Interview — Latency Rescue",
            scriptBody = "During peak traffic our checkout API latency tripled under cold caches. " +
                "I isolated the blocking lock, introduced a bounded read-through cache, and " +
                "instrumented p99 alerts across every shard. Within forty-eight hours p99 latency " +
                "dropped from nine hundred milliseconds to one hundred forty milliseconds.",
            targetMinWpm = 130,
            targetMaxWpm = 160,
            timeBudgetSeconds = 120,
            cuePreset = CuePreset.STAR_INTERVIEW,
            upcomingAtEpochMs = nowMs + 24 * 60 * 60 * 1000L,
            updatedAtEpochMs = nowMs - 60_000L,
            isFavorite = true,
        ),
        SpeechSegment(
            id = "speech_pitch_deck",
            title = "Series A 3-Minute Hook",
            scriptBody = "Enterprise teams spend billions coaching leaders only after high-stakes " +
                "presentations miss the mark. CadenceCue turns any phone into a zero-latency " +
                "broadcast studio prompter that tracks syllable velocity, rhetorical pauses, and " +
                "hesitation habits completely offline.",
            targetMinWpm = 135,
            targetMaxWpm = 165,
            timeBudgetSeconds = 180,
            cuePreset = CuePreset.PITCH_DECK,
            upcomingAtEpochMs = nowMs + 7 * 24 * 60 * 60 * 1000L,
            updatedAtEpochMs = nowMs - 120_000L,
            isFavorite = false,
        ),
    )

    fun initialSampleTake(speech: SpeechSegment, nowMs: Long): TakeSummary {
        val engine = MermelsteinCadenceEngine(
            targetMinWpm = speech.targetMinWpm,
            targetMaxWpm = speech.targetMaxWpm,
        )
        val steps = ScriptPacedRehearsalSimulator.buildScriptCadenceStream(
            scriptBody = speech.scriptBody,
            targetMinWpm = speech.targetMinWpm,
            targetMaxWpm = speech.targetMaxWpm,
            durationSeconds = 12,
        )
        steps.forEach { step ->
            engine.processEnvelopeFrame(step.energyDb, step.zcr)
            step.transcriptSoFar?.let { engine.ingestTranscriptUpdate(it) }
        }
        return engine.buildTakeSummary(
            takeId = "take_baseline_1",
            speech = speech,
            recordedAtEpochMs = nowMs - 300_000L,
            fallbackScriptTranscript = speech.scriptBody,
        )
    }
}
