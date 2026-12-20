package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "gut_ulcer_prefs")

data class UserPreferences(
    val themeMode: String = "SYSTEM", // SYSTEM, LIGHT, DARK
    val poorBowelThreshold: Int = 50,
    val episodeMinDays: Int = 2,
    val episodeWindowDays: Int = 3, // 1, 3, 7
    val morningReminderEnabled: Boolean = false,
    val morningReminderHour: Int = 9,
    val morningReminderMinute: Int = 0,
    val afternoonReminderEnabled: Boolean = false,
    val afternoonReminderHour: Int = 15,
    val afternoonReminderMinute: Int = 0,
    val nightReminderEnabled: Boolean = false,
    val nightReminderHour: Int = 21,
    val nightReminderMinute: Int = 0,
    val eveningUlcerReminderEnabled: Boolean = false,
    val eveningUlcerReminderHour: Int = 20,
    val eveningUlcerReminderMinute: Int = 30,
    val nextUlcerSeq: Int = 0,
    val disclaimerDismissed: Boolean = false
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val POOR_THRESHOLD = intPreferencesKey("poor_bowel_threshold")
        val EPISODE_MIN_DAYS = intPreferencesKey("episode_min_days")
        val EPISODE_WINDOW_DAYS = intPreferencesKey("episode_window_days")
        val MORNING_EN = booleanPreferencesKey("morning_rem_en")
        val MORNING_H = intPreferencesKey("morning_rem_h")
        val MORNING_M = intPreferencesKey("morning_rem_m")
        val AFTERNOON_EN = booleanPreferencesKey("afternoon_rem_en")
        val AFTERNOON_H = intPreferencesKey("afternoon_rem_h")
        val AFTERNOON_M = intPreferencesKey("afternoon_rem_m")
        val NIGHT_EN = booleanPreferencesKey("night_rem_en")
        val NIGHT_H = intPreferencesKey("night_rem_h")
        val NIGHT_M = intPreferencesKey("night_rem_m")
        val ULCER_EN = booleanPreferencesKey("ulcer_rem_en")
        val ULCER_H = intPreferencesKey("ulcer_rem_h")
        val ULCER_M = intPreferencesKey("ulcer_rem_m")
        val NEXT_ULCER_SEQ = intPreferencesKey("next_ulcer_seq")
        val DISCLAIMER_DISMISSED = booleanPreferencesKey("disclaimer_dismissed")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { p ->
        UserPreferences(
            themeMode = p[Keys.THEME_MODE] ?: "SYSTEM",
            poorBowelThreshold = p[Keys.POOR_THRESHOLD] ?: 50,
            episodeMinDays = p[Keys.EPISODE_MIN_DAYS] ?: 2,
            episodeWindowDays = p[Keys.EPISODE_WINDOW_DAYS] ?: 3,
            morningReminderEnabled = p[Keys.MORNING_EN] ?: false,
            morningReminderHour = p[Keys.MORNING_H] ?: 9,
            morningReminderMinute = p[Keys.MORNING_M] ?: 0,
            afternoonReminderEnabled = p[Keys.AFTERNOON_EN] ?: false,
            afternoonReminderHour = p[Keys.AFTERNOON_H] ?: 15,
            afternoonReminderMinute = p[Keys.AFTERNOON_M] ?: 0,
            nightReminderEnabled = p[Keys.NIGHT_EN] ?: false,
            nightReminderHour = p[Keys.NIGHT_H] ?: 21,
            nightReminderMinute = p[Keys.NIGHT_M] ?: 0,
            eveningUlcerReminderEnabled = p[Keys.ULCER_EN] ?: false,
            eveningUlcerReminderHour = p[Keys.ULCER_H] ?: 20,
            eveningUlcerReminderMinute = p[Keys.ULCER_M] ?: 30,
            nextUlcerSeq = p[Keys.NEXT_ULCER_SEQ] ?: 0,
            disclaimerDismissed = p[Keys.DISCLAIMER_DISMISSED] ?: false
        )
    }

    suspend fun setThemeMode(mode: String) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode }
    }

    suspend fun updateAnalysisCriteria(poorThreshold: Int, minDays: Int, windowDays: Int) {
        context.dataStore.edit {
            it[Keys.POOR_THRESHOLD] = poorThreshold.coerceIn(25, 70)
            it[Keys.EPISODE_MIN_DAYS] = minDays.coerceIn(1, 5)
            it[Keys.EPISODE_WINDOW_DAYS] = windowDays
        }
    }

    suspend fun updateReminder(
        slot: String,
        enabled: Boolean,
        hour: Int,
        minute: Int
    ) {
        context.dataStore.edit {
            when (slot) {
                "MORNING" -> {
                    it[Keys.MORNING_EN] = enabled
                    it[Keys.MORNING_H] = hour
                    it[Keys.MORNING_M] = minute
                }
                "AFTERNOON" -> {
                    it[Keys.AFTERNOON_EN] = enabled
                    it[Keys.AFTERNOON_H] = hour
                    it[Keys.AFTERNOON_M] = minute
                }
                "NIGHT" -> {
                    it[Keys.NIGHT_EN] = enabled
                    it[Keys.NIGHT_H] = hour
                    it[Keys.NIGHT_M] = minute
                }
                "EVENING_ULCER" -> {
                    it[Keys.ULCER_EN] = enabled
                    it[Keys.ULCER_H] = hour
                    it[Keys.ULCER_M] = minute
                }
            }
        }
    }

    suspend fun dismissDisclaimer() {
        context.dataStore.edit { it[Keys.DISCLAIMER_DISMISSED] = true }
    }
}
