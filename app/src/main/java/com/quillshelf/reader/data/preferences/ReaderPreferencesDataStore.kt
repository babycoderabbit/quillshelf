package com.quillshelf.reader.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.quillshelf.reader.domain.model.AccentPreset
import com.quillshelf.reader.domain.model.LibraryLayoutMode
import com.quillshelf.reader.domain.model.ReaderFontFamily
import com.quillshelf.reader.domain.model.ReaderSettings
import com.quillshelf.reader.domain.model.ReadingStats
import com.quillshelf.reader.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.temporal.WeekFields
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

object ReadingStreakCalculator {

    fun updateStreak(
        currentStreak: Int,
        lastReadEpochDay: Long?,
        todayEpochDay: Long
    ): Int {
        if (lastReadEpochDay == null) return 1
        val delta = todayEpochDay - lastReadEpochDay
        return when {
            delta <= 0L -> currentStreak.coerceAtLeast(1)
            delta == 1L -> currentStreak.coerceAtLeast(0) + 1
            else -> 1
        }
    }

    fun currentWeekKey(date: LocalDate = LocalDate.now()): String {
        val weekFields = WeekFields.of(Locale.getDefault())
        val week = date.get(weekFields.weekOfWeekBasedYear())
        val year = date.get(weekFields.weekBasedYear())
        return "$year-W$week"
    }
}

@Singleton
class ReaderPreferencesDataStore @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {

    val settings: Flow<ReaderSettings> = dataStore.data.map { prefs ->
        ReaderSettings(
            fontSizeSp = (prefs[KEY_FONT_SIZE] ?: 17f).coerceIn(12f, 28f),
            reflowEnabled = prefs[KEY_REFLOW_ENABLED] ?: true,
            fontFamily = prefs[KEY_FONT_FAMILY]?.let { name ->
                runCatching { ReaderFontFamily.valueOf(name) }.getOrNull()
            } ?: ReaderFontFamily.SERIF,
            themeMode = prefs[KEY_THEME_MODE]?.let { name ->
                runCatching { ThemeMode.valueOf(name) }.getOrNull()
            } ?: ThemeMode.SYSTEM,
            accentPreset = prefs[KEY_ACCENT_PRESET]?.let { name ->
                runCatching { AccentPreset.valueOf(name) }.getOrNull()
            } ?: AccentPreset.OCEAN,
            libraryLayoutMode = prefs[KEY_LIBRARY_LAYOUT_MODE]?.let { name ->
                runCatching { LibraryLayoutMode.valueOf(name) }.getOrNull()
            } ?: LibraryLayoutMode.GRID
        )
    }

    val readingStats: Flow<ReadingStats> = dataStore.data.map { prefs ->
        val currentWeek = ReadingStreakCalculator.currentWeekKey()
        val storedWeek = prefs[KEY_WEEK_KEY]
        val weeklySeconds = if (storedWeek == currentWeek) {
            prefs[KEY_WEEKLY_SECONDS] ?: 0L
        } else {
            0L
        }
        val today = LocalDate.now().toEpochDay()
        val lastReadDay = prefs[KEY_LAST_READ_EPOCH_DAY]
        val rawStreak = prefs[KEY_STREAK_DAYS] ?: 0
        val activeStreak = if (lastReadDay != null && (today - lastReadDay) > 1L) 0 else rawStreak

        ReadingStats(
            streakDays = activeStreak,
            weeklyReadingMinutes = (weeklySeconds / 60L).toInt()
        )
    }

    suspend fun setFontSize(sizeSp: Float) {
        dataStore.edit { prefs ->
            prefs[KEY_FONT_SIZE] = sizeSp.coerceIn(12f, 28f)
        }
    }

    suspend fun setReflowEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_REFLOW_ENABLED] = enabled
        }
    }

    suspend fun setFontFamily(family: ReaderFontFamily) {
        dataStore.edit { prefs ->
            prefs[KEY_FONT_FAMILY] = family.name
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = mode.name
        }
    }

    suspend fun setAccentPreset(preset: AccentPreset) {
        dataStore.edit { prefs ->
            prefs[KEY_ACCENT_PRESET] = preset.name
        }
    }

    suspend fun setLibraryLayoutMode(mode: LibraryLayoutMode) {
        dataStore.edit { prefs ->
            prefs[KEY_LIBRARY_LAYOUT_MODE] = mode.name
        }
    }

    suspend fun recordReadingSession(
        durationSeconds: Long,
        todayEpochDay: Long = LocalDate.now().toEpochDay(),
        weekKey: String = ReadingStreakCalculator.currentWeekKey()
    ) {
        if (durationSeconds <= 0L) return
        dataStore.edit { prefs ->
            val prevStreak = prefs[KEY_STREAK_DAYS] ?: 0
            val lastDay = prefs[KEY_LAST_READ_EPOCH_DAY]
            prefs[KEY_STREAK_DAYS] = ReadingStreakCalculator.updateStreak(
                currentStreak = prevStreak,
                lastReadEpochDay = lastDay,
                todayEpochDay = todayEpochDay
            )
            prefs[KEY_LAST_READ_EPOCH_DAY] = todayEpochDay

            val prevWeekKey = prefs[KEY_WEEK_KEY]
            val prevSeconds = if (prevWeekKey == weekKey) prefs[KEY_WEEKLY_SECONDS] ?: 0L else 0L
            prefs[KEY_WEEK_KEY] = weekKey
            prefs[KEY_WEEKLY_SECONDS] = prevSeconds + durationSeconds
        }
    }

    private companion object {
        val KEY_FONT_SIZE = floatPreferencesKey("reader_font_size_sp")
        val KEY_REFLOW_ENABLED = booleanPreferencesKey("reader_reflow_enabled")
        val KEY_FONT_FAMILY = stringPreferencesKey("reader_font_family")
        val KEY_THEME_MODE = stringPreferencesKey("reader_theme_mode")
        val KEY_ACCENT_PRESET = stringPreferencesKey("reader_accent_preset")
        val KEY_LIBRARY_LAYOUT_MODE = stringPreferencesKey("library_layout_mode")
        val KEY_STREAK_DAYS = intPreferencesKey("stats_streak_days")
        val KEY_LAST_READ_EPOCH_DAY = longPreferencesKey("stats_last_read_epoch_day")
        val KEY_WEEK_KEY = stringPreferencesKey("stats_week_key")
        val KEY_WEEKLY_SECONDS = longPreferencesKey("stats_weekly_seconds")
    }
}
