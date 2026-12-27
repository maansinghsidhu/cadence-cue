package com.northfield.cadencecue.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.northfield.cadencecue.domain.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.cadenceDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cadence_cue_prefs",
)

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

class UserPreferencesRepository(context: Context) {
    private val dataStore = context.applicationContext.cadenceDataStore

    private object Keys {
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
            prefs[Keys.targetMinWpm] = clampedMin
            prefs[Keys.targetMaxWpm] = clampedMax
        }
    }

    suspend fun setTeleprompterFontScale(scale: Float) = withContext(Dispatchers.IO) {
        dataStore.edit { prefs ->
            prefs[Keys.teleprompterFontScale] = scale.coerceIn(0.8f, 1.8f)
        }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) = withContext(Dispatchers.IO) {
        dataStore.edit { prefs ->
            prefs[Keys.useDynamicColor] = enabled
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) = withContext(Dispatchers.IO) {
        dataStore.edit { prefs ->
            prefs[Keys.themeMode] = mode.name
        }
    }

    suspend fun setCustomFillerWatchlist(phrases: List<String>) = withContext(Dispatchers.IO) {
        val sanitized = phrases.map { it.trim().lowercase() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(25)
        dataStore.edit { prefs ->
            prefs[Keys.customFillerWatchlist] = sanitized.joinToString("|")
        }
    }

    suspend fun setDebugProPreview(enabled: Boolean) = withContext(Dispatchers.IO) {
        dataStore.edit { prefs ->
            prefs[Keys.debugProPreview] = enabled
        }
    }

    suspend fun setActiveSpeechId(speechId: String) = withContext(Dispatchers.IO) {
        dataStore.edit { prefs ->
            prefs[Keys.activeSpeechId] = speechId
        }
    }

    suspend fun setUpcomingTalk(title: String, epochMs: Long) = withContext(Dispatchers.IO) {
        dataStore.edit { prefs ->
            prefs[Keys.upcomingTalkTitle] = title
            prefs[Keys.upcomingTalkEpochMs] = epochMs
        }
    }

    suspend fun markSeededDefaults() = withContext(Dispatchers.IO) {
        dataStore.edit { prefs ->
            prefs[Keys.seededDefaults] = true
        }
    }

    suspend fun markLastSynced(epochMs: Long) = withContext(Dispatchers.IO) {
        dataStore.edit { prefs ->
            prefs[Keys.lastSyncedEpochMs] = epochMs
        }
    }

    private fun mapPreferences(prefs: Preferences): UserPreferences {
        val rawWatchlist = prefs[Keys.customFillerWatchlist] ?: "literally|honestly"
        val watchlist = rawWatchlist.split('|').filter { it.isNotBlank() }
        val mode = prefs[Keys.themeMode]?.let {
            runCatching { ThemeMode.valueOf(it) }.getOrNull()
        } ?: ThemeMode.DARK
        return UserPreferences(
            targetMinWpm = prefs[Keys.targetMinWpm] ?: 125,
            targetMaxWpm = prefs[Keys.targetMaxWpm] ?: 155,
            teleprompterFontScale = prefs[Keys.teleprompterFontScale] ?: 1.0f,
            useDynamicColor = prefs[Keys.useDynamicColor] ?: false,
            themeMode = mode,
            customFillerWatchlist = watchlist,
            debugProPreview = prefs[Keys.debugProPreview] ?: false,
            activeSpeechId = prefs[Keys.activeSpeechId] ?: "speech_keynote_launch",
            upcomingTalkTitle = prefs[Keys.upcomingTalkTitle] ?: "Product Launch Keynote",
            upcomingTalkEpochMs = prefs[Keys.upcomingTalkEpochMs] ?: 0L,
            seededDefaults = prefs[Keys.seededDefaults] ?: false,
            lastSyncedEpochMs = prefs[Keys.lastSyncedEpochMs] ?: 0L,
        )
    }
}
