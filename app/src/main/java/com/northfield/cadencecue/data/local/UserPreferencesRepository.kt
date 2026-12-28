package com.northfield.cadencecue.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.northfield.cadencecue.domain.ThemeMode
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private object CadencePrefsRegistry {
    val stores = ConcurrentHashMap<String, DataStore<Preferences>>()
}

private fun resolveCadenceDataStore(context: Context): DataStore<Preferences> {
    val appCtx = context.applicationContext
    val file = appCtx.preferencesDataStoreFile("cadence_cue_prefs")
    val key = file.canonicalPath
    return CadencePrefsRegistry.stores.getOrPut(key) {
        PreferenceDataStoreFactory.create(produceFile = { file })
    }
}

data class UserPreferences(
    val targetMinWpm: Int = 125,
    val targetMaxWpm: Int = 155,
    val teleprompterFontScale: Float = 1.0f,
    val useDynamicColor: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val customFillerWatchlist: List<String> = listOf("literally", "honestly"),
    val debugProPreview: Boolean = false,
    val activeSpeechId: String = "speech_keynote_launch",
    val upcomingTalkTitle: String = "Product Launch Keynote",
    val upcomingTalkEpochMs: Long = 0L,
    val seededDefaults: Boolean = false,
    val lastSyncedEpochMs: Long = 0L,
)

private object UserPreferencesRepositoryKeys {
    val targetMinWpm = intPreferencesKey("target_min_wpm")
    val targetMaxWpm = intPreferencesKey("target_max_wpm")
    val teleprompterFontScale = floatPreferencesKey("teleprompter_font_scale")
    val useDynamicColor = booleanPreferencesKey("use_dynamic_color")
    val themeMode = stringPreferencesKey("theme_mode")
    val customFillerWatchlist = stringPreferencesKey("custom_filler_watchlist")
    val debugProPreview = booleanPreferencesKey("debug_pro_preview")
    val activeSpeechId = stringPreferencesKey("active_speech_id")
    val upcomingTalkTitle = stringPreferencesKey("upcoming_talk_title")
    val upcomingTalkEpochMs = longPreferencesKey("upcoming_talk_epoch_ms")
    val seededDefaults = booleanPreferencesKey("seeded_defaults")
    val lastSyncedEpochMs = longPreferencesKey("last_synced_epoch_ms")
}

class UserPreferencesRepository(context: Context) {
    private val dataStore = resolveCadenceDataStore(context)
    private val keys = UserPreferencesRepositoryKeys

    val preferencesFlow: Flow<UserPreferences> = dataStore.data.map { prefs ->
        mapPreferences(prefs)
    }

    suspend fun getSnapshot(): UserPreferences = withContext(Dispatchers.IO) {
        mapPreferences(dataStore.data.first())
    }

    suspend fun setTargetWpmZone(minWpm: Int, maxWpm: Int) = withContext(Dispatchers.IO) {
        val clampedMin = minWpm.coerceIn(70, 210)
        val clampedMax = maxWpm.coerceIn(clampedMin + 10, 260)
        dataStore.edit { prefs ->
            prefs[keys.targetMinWpm] = clampedMin
            prefs[keys.targetMaxWpm] = clampedMax
        }
    }

    suspend fun setTeleprompterFontScale(scale: Float) = withContext(Dispatchers.IO) {
        dataStore.edit { prefs ->
            prefs[keys.teleprompterFontScale] = scale.coerceIn(0.8f, 1.8f)
        }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) = withContext(Dispatchers.IO) {
        dataStore.edit { prefs ->
            prefs[keys.useDynamicColor] = enabled
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) = withContext(Dispatchers.IO) {
        dataStore.edit { prefs ->
            prefs[keys.themeMode] = mode.name
        }
    }

    suspend fun setCustomFillerWatchlist(phrases: List<String>) = withContext(Dispatchers.IO) {
        val sanitized = phrases.map { it.trim().lowercase() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(25)
        dataStore.edit { prefs ->
            prefs[keys.customFillerWatchlist] = sanitized.joinToString("|")
        }
    }

    suspend fun setDebugProPreview(enabled: Boolean) = withContext(Dispatchers.IO) {
        dataStore.edit { prefs ->
            prefs[keys.debugProPreview] = enabled
        }
    }

    suspend fun setActiveSpeechId(speechId: String) = withContext(Dispatchers.IO) {
        dataStore.edit { prefs ->
            prefs[keys.activeSpeechId] = speechId
        }
    }

    suspend fun setUpcomingTalk(title: String, epochMs: Long) = withContext(Dispatchers.IO) {
        dataStore.edit { prefs ->
            prefs[keys.upcomingTalkTitle] = title
            prefs[keys.upcomingTalkEpochMs] = epochMs
        }
    }

    suspend fun setSyncAndSeedFlags(seeded: Boolean? = null, syncedEpochMs: Long? = null) =
        withContext(Dispatchers.IO) {
            dataStore.edit { prefs ->
                if (seeded != null) prefs[keys.seededDefaults] = seeded
                if (syncedEpochMs != null) prefs[keys.lastSyncedEpochMs] = syncedEpochMs
            }
        }

    suspend fun markSeededDefaults() = setSyncAndSeedFlags(seeded = true)

    suspend fun markLastSynced(epochMs: Long) = setSyncAndSeedFlags(syncedEpochMs = epochMs)
}

private fun mapPreferences(prefs: Preferences): UserPreferences {
    val rawWatchlist = prefs[UserPreferencesRepositoryKeys.customFillerWatchlist] ?: "literally|honestly"
    val watchlist = rawWatchlist.split('|').filter { it.isNotBlank() }
    val mode = prefs[UserPreferencesRepositoryKeys.themeMode]?.let {
        runCatching { ThemeMode.valueOf(it) }.getOrNull()
    } ?: ThemeMode.DARK
    return UserPreferences(
        targetMinWpm = prefs[UserPreferencesRepositoryKeys.targetMinWpm] ?: 125,
        targetMaxWpm = prefs[UserPreferencesRepositoryKeys.targetMaxWpm] ?: 155,
        teleprompterFontScale = prefs[UserPreferencesRepositoryKeys.teleprompterFontScale] ?: 1.0f,
        useDynamicColor = prefs[UserPreferencesRepositoryKeys.useDynamicColor] ?: false,
        themeMode = mode,
        customFillerWatchlist = watchlist,
        debugProPreview = prefs[UserPreferencesRepositoryKeys.debugProPreview] ?: false,
        activeSpeechId = prefs[UserPreferencesRepositoryKeys.activeSpeechId] ?: "speech_keynote_launch",
        upcomingTalkTitle = prefs[UserPreferencesRepositoryKeys.upcomingTalkTitle] ?: "Product Launch Keynote",
        upcomingTalkEpochMs = prefs[UserPreferencesRepositoryKeys.upcomingTalkEpochMs] ?: 0L,
        seededDefaults = prefs[UserPreferencesRepositoryKeys.seededDefaults] ?: false,
        lastSyncedEpochMs = prefs[UserPreferencesRepositoryKeys.lastSyncedEpochMs] ?: 0L,
    )
}
