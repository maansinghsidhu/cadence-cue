package com.northfield.cadencecue.ui

import android.app.Activity
import com.northfield.cadencecue.CadenceCueApplication
import com.northfield.cadencecue.domain.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class CadenceAccountController(
    private val app: CadenceCueApplication,
    private val scope: CoroutineScope,
    private val stateProvider: () -> CadenceUiState,
) {
    private val prefs = app.preferences
    private val billing = app.billing
    private val cloudSync = app.cloudSync

    fun refreshBillingOnResume() = billing.connectAndRefresh()

    fun launchPurchase(activity: Activity, productId: String) =
        billing.launchPurchase(activity, productId)

    fun restorePurchases() = billing.restorePurchases()

    fun updateWpmZone(minWpm: Int, maxWpm: Int) {
        scope.launch { prefs.setTargetWpmZone(minWpm, maxWpm) }
    }

    fun updateFontScale(scale: Float) {
        scope.launch { prefs.setTeleprompterFontScale(scale) }
    }

    fun updateDisplaySettings(
        mode: ThemeMode? = null,
        dynamicColor: Boolean? = null,
        proPreview: Boolean? = null,
    ) {
        scope.launch {
            if (mode != null) prefs.setThemeMode(mode)
            if (dynamicColor != null) prefs.setUseDynamicColor(dynamicColor)
            if (proPreview != null) prefs.setDebugProPreview(proPreview)
        }
    }

    fun updateWatchlist(phrases: List<String>) {
        scope.launch { prefs.setCustomFillerWatchlist(phrases) }
    }

    fun signInWithGoogle(activity: Activity) {
        scope.launch { cloudSync.signInWithGoogle(activity) }
    }

    fun signOut() = cloudSync.signOut()

    fun syncCloudNow(onResult: (Result<Int>) -> Unit) {
        scope.launch {
            val state = stateProvider()
            val res = cloudSync.syncAll(
                speeches = state.speeches,
                takes = state.takes,
                benchmarks = state.benchmarks,
                prefs = state.preferences,
            )
            if (res.isSuccess) {
                prefs.setSyncAndSeedFlags(syncedEpochMs = System.currentTimeMillis())
            }
            onResult(res)
        }
    }
}
