package com.northfield.cadencecue

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.northfield.cadencecue.data.ai.FirebaseAiCoachService
import com.northfield.cadencecue.data.billing.AppTier
import com.northfield.cadencecue.data.billing.BillingPlanId
import com.northfield.cadencecue.data.billing.EntitlementRepository
import com.northfield.cadencecue.data.local.UserPreferencesRepository
import com.northfield.cadencecue.domain.PauseType
import com.northfield.cadencecue.domain.TakeSummary
import com.northfield.cadencecue.domain.TimelineMarker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ServiceFallbackTest {

    @Test
    fun firebaseAiCoachDegradesCleanlyOfflineWhenUnprovisioned() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val service = FirebaseAiCoachService(context)
        val take = TakeSummary(
            id = "t_ai",
            speechId = "s_ai",
            speechTitle = "STAR Conflict",
            recordedAtEpochMs = 1_000L,
            durationMs = 12_000L,
            averageWpm = 162,
            peakWpm = 195,
            targetMinWpm = 125,
            targetMaxWpm = 155,
            microPauseCount = 2,
            rhetoricalPauseCount = 1,
            extendedStallCount = 0,
            rushedBurstCount = 2,
            fillerCount = 1,
            pitchVarianceScore = 64,
            pauseRatioPercent = 14,
            transcript = "We shipped the fix in four hours. Latency dropped sixty percent.",
            markers = listOf(
                TimelineMarker(
                    timestampMs = 5_400L,
                    wpmAtPoint = 190,
                    syllablesPerSec = 4.6f,
                    energyDb = -18f,
                    pitchVarianceScore = 65,
                    pauseType = PauseType.NONE,
                    isRushedBurst = true,
                ),
            ),
            fillers = emptyList(),
            waveform = emptyList(),
        )

        val critique = service.analyzeTake(take, take.transcript)
        assertFalse(critique.generatedByCloudAi)
        assertTrue(critique.pacingScore in 45..98)
        assertTrue(critique.annotatedScriptWithBreathCues.contains("[BREATH 0.8s]"))
        assertTrue(critique.rushedSections.isNotEmpty())
    }

    @Test
    fun entitlementRepositoryExposesThreePlansAndDebugPreview() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val prefs = UserPreferencesRepository(context)
        prefs.setDebugProPreview(false)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val repo = EntitlementRepository(context, prefs, scope)

            assertEquals(AppTier.FREE, repo.state.value.tier)
            assertEquals(
                setOf(BillingPlanId.MONTHLY, BillingPlanId.YEARLY, BillingPlanId.LIFETIME),
                repo.state.value.offers.map { it.plan }.toSet(),
            )

            if (BuildConfig.DEBUG) {
                prefs.setDebugProPreview(true)
                repeat(40) {
                    if (repo.state.value.tier == AppTier.PRO) return@repeat
                    delay(100L)
                }
                assertEquals(AppTier.PRO, repo.state.value.tier)
            }
        } finally {
            scope.cancel()
        }
    }
}
