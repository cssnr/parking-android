package org.cssnr.parking.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT;

    companion object {
        fun fromName(name: String?): ThemeMode =
            entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

class SettingsRepository(private val context: Context) {

    val historyDuration: Flow<Int> = context.parkingDataStore.data.map { preferences ->
        preferences[HISTORY] ?: DEFAULT_HISTORY
    }

    suspend fun setHistoryDuration(index: Int) {
        context.parkingDataStore.edit { preferences ->
            preferences[HISTORY] = index.coerceIn(0, HISTORY_STEPS)
        }
    }

    val crashReporting: Flow<Boolean> = context.parkingDataStore.data.map { preferences ->
        preferences[CRASH_REPORTING] ?: true
    }

    suspend fun setCrashReporting(enabled: Boolean) {
        context.parkingDataStore.edit { preferences ->
            preferences[CRASH_REPORTING] = enabled
        }
    }

    val crashDisableCount: Flow<Int> = context.parkingDataStore.data.map { preferences ->
        preferences[CRASH_DISABLE_COUNT] ?: 0
    }

    suspend fun confirmCrashReportingDisable() {
        context.parkingDataStore.edit { preferences ->
            preferences[CRASH_REPORTING] = false
            preferences[CRASH_DISABLE_COUNT] = (preferences[CRASH_DISABLE_COUNT] ?: 0) + 1
        }
    }

    // Dynamic defaults to true so a fresh install follows the wallpaper on Android 12+.
    // Below Android 12 the theme layer falls back to the baseline, so the default is harmless.
    // The static seed is a hue on the vivid ramp; the default is the hue of the Material 3
    // baseline purple, so the slider, preview, and theme all agree on one value.
    val dynamicColor: Flow<Boolean> = context.parkingDataStore.data
        .map { preferences -> preferences[DYNAMIC_COLOR] ?: true }

    val seedHue: Flow<Float> = context.parkingDataStore.data
        .map { preferences -> preferences[SEED_HUE] ?: DEFAULT_SEED_HUE }

    val themeMode: Flow<ThemeMode> = context.parkingDataStore.data
        .map { preferences -> ThemeMode.fromName(preferences[THEME_MODE]) }

    val pureBlack: Flow<Boolean> = context.parkingDataStore.data
        .map { preferences -> preferences[PURE_BLACK] ?: false }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.parkingDataStore.edit { preferences ->
            preferences[DYNAMIC_COLOR] = enabled
        }
    }

    suspend fun setSeedHue(hue: Float) {
        context.parkingDataStore.edit { preferences ->
            preferences[SEED_HUE] = hue
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.parkingDataStore.edit { preferences ->
            preferences[THEME_MODE] = mode.name
        }
    }

    suspend fun setPureBlack(enabled: Boolean) {
        context.parkingDataStore.edit { preferences ->
            preferences[PURE_BLACK] = enabled
        }
    }

    companion object {
        // 0=Disabled | 1=1 week | 2=2 weeks | 3=1 month | 4=3 months | 5=6 months | 6=1 year
        const val HISTORY_STEPS = 6
        const val DEFAULT_HISTORY = 4
        val HISTORY = intPreferencesKey("history")
        val CRASH_REPORTING = booleanPreferencesKey("acra.enable")
        val CRASH_DISABLE_COUNT = intPreferencesKey("ui_acra_disable_count")
        const val MAX_CRASH_DISABLE_PROMPTS = 2
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val SEED_HUE = floatPreferencesKey("seed_hue")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val PURE_BLACK = booleanPreferencesKey("pure_black")
        // Hue of the Material 3 baseline purple (#6750A4) on the vivid (S=V=1) ramp.
        const val DEFAULT_SEED_HUE = 256.43f

        /**
         * Retention in millis for a history index, or null to keep everything
         * (Disabled). Months are 30-day approximations: history pruning is
         * housekeeping, not billing, so calendar exactness buys nothing here.
         */
        fun retentionMillis(index: Int): Long? = when (index.coerceIn(0, HISTORY_STEPS)) {
            1 -> 7L * DAY_MILLIS
            2 -> 14L * DAY_MILLIS
            3 -> 30L * DAY_MILLIS
            4 -> 90L * DAY_MILLIS
            5 -> 180L * DAY_MILLIS
            6 -> 365L * DAY_MILLIS
            else -> null
        }

        private const val DAY_MILLIS = 24L * 60 * 60 * 1000
    }
}