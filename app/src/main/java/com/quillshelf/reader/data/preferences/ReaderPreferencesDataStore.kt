package com.quillshelf.reader.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.quillshelf.reader.domain.model.AccentPreset
import com.quillshelf.reader.domain.model.BackupFrequency
import com.quillshelf.reader.domain.model.DailyReadingPoint
import com.quillshelf.reader.domain.model.LibraryLayoutMode
import com.quillshelf.reader.domain.model.ProgressIndicatorMode
import com.quillshelf.reader.domain.model.ReaderFontFamily
import com.quillshelf.reader.domain.model.ReaderOrientation
import com.quillshelf.reader.domain.model.ReaderSettings
import com.quillshelf.reader.domain.model.ReadingStats
import com.quillshelf.reader.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.format.TextStyle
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
            docxReflowEnabled = prefs[KEY_DOCX_REFLOW_ENABLED] ?: false,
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
            } ?: LibraryLayoutMode.GRID,
            autoStartScan = prefs[KEY_AUTO_START_SCAN] ?: true,
            scanHiddenFiles = prefs[KEY_SCAN_HIDDEN_FILES] ?: false,
            scanExclusions = prefs[KEY_SCAN_EXCLUSIONS] ?: emptySet(),
            autoBackupEnabled = prefs[KEY_AUTO_BACKUP_ENABLED] ?: true,
            backupFolderUri = prefs[KEY_BACKUP_FOLDER_URI]?.takeIf { it.isNotBlank() },
            backupFrequency = prefs[KEY_BACKUP_FREQUENCY]?.let { name ->
                runCatching { BackupFrequency.valueOf(name) }.getOrNull()
            } ?: BackupFrequency.DAILY,
            readBookOnStart = prefs[KEY_READ_BOOK_ON_START] ?: false,
            defaultFlipAnimation = prefs[KEY_DEFAULT_FLIP_ANIMATION] ?: true,
            defaultVolumeButtonsFlip = prefs[KEY_DEFAULT_VOLUME_BUTTONS_FLIP] ?: false,
            defaultVerticalFlip = prefs[KEY_DEFAULT_VERTICAL_FLIP] ?: false,
            tapToTurnPages = prefs[KEY_TAP_TO_TURN_PAGES] ?: true,
            defaultProgressIndicatorMode = prefs[KEY_DEFAULT_PROGRESS_INDICATOR_MODE]?.let { name ->
                runCatching { ProgressIndicatorMode.valueOf(name) }.getOrNull()
            } ?: ProgressIndicatorMode.LINE,
            translatorBaseUrl = prefs[KEY_TRANSLATOR_BASE_URL]
                ?: "https://translate.google.com/?sl=auto&tl=en&text=",
            useExternalDictionaryApp = prefs[KEY_USE_EXTERNAL_DICTIONARY_APP] ?: false,
            fullScreenReading = prefs[KEY_FULL_SCREEN_READING] ?: false,
            readerOrientation = parseReaderOrientation(prefs[KEY_READER_ORIENTATION]),
            multiDocumentMode = prefs[KEY_MULTI_DOCUMENT_MODE] ?: false,
            screenOnExtraMinutes = (prefs[KEY_SCREEN_ON_EXTRA_MINUTES] ?: 10).coerceAtLeast(0),
            interfaceLanguage = prefs[KEY_INTERFACE_LANGUAGE] ?: "system",
            ttsVoiceId = prefs[KEY_TTS_VOICE_ID]
                ?.takeIf { it.isNotBlank() && !it.startsWith("kokoro", ignoreCase = true) }
                ?: "piper_en_us_amy",
            ttsSpeed = (prefs[KEY_TTS_SPEED] ?: 1.0f).coerceIn(0.5f, 2.5f),
            ttsPitch = (prefs[KEY_TTS_PITCH] ?: 1.0f).coerceIn(0.7f, 1.3f),
            ttsSleepTimerMinutes = (prefs[KEY_TTS_SLEEP_TIMER_MINUTES] ?: 0).coerceAtLeast(0),
            ttsAutoTurnPages = prefs[KEY_TTS_AUTO_TURN_PAGES] ?: true,
            ttsHighlightSentence = prefs[KEY_TTS_HIGHLIGHT_SENTENCE] ?: true,
            ttsSystemEnginePackage = prefs[KEY_TTS_SYSTEM_ENGINE_PACKAGE] ?: "",
            ttsFilterSymbolsEnabled = prefs[KEY_TTS_FILTER_SYMBOLS_ENABLED] ?: true,
            ttsCustomFilterRules = prefs[KEY_TTS_CUSTOM_FILTER_RULES] ?: "",
            ttsHighlightColorHex = prefs[KEY_TTS_HIGHLIGHT_COLOR_HEX] ?: 0L,
            ttsLanguageVoiceMap = prefs[KEY_TTS_LANGUAGE_VOICE_MAP] ?: ""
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
        val dailySeconds = if (prefs[KEY_DAILY_EPOCH_DAY] == today) {
            prefs[KEY_DAILY_SECONDS] ?: 0L
        } else {
            0L
        }
        val historyMap = parseDailyHistory(prefs[KEY_DAILY_HISTORY]).toMutableMap()
        if (dailySeconds > 0L) {
            historyMap[today] = maxOf(historyMap[today] ?: 0L, dailySeconds)
        }
        val todayDate = LocalDate.ofEpochDay(today)
        val locale = Locale.getDefault()
        val dailyHistory = (6 downTo 0).map { daysAgo ->
            val date = todayDate.minusDays(daysAgo.toLong())
            val epochDay = date.toEpochDay()
            val seconds = historyMap[epochDay] ?: 0L
            val dayLabel = date.dayOfWeek
                .getDisplayName(TextStyle.NARROW, locale)
                .takeIf { it.isNotBlank() }
                ?: date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale).take(1)
            DailyReadingPoint(
                epochDay = epochDay,
                dayLabel = dayLabel,
                minutes = (seconds / 60L).toInt(),
                isToday = daysAgo == 0
            )
        }

        ReadingStats(
            streakDays = activeStreak,
            weeklyReadingMinutes = (weeklySeconds / 60L).toInt(),
            dailyReadingMinutes = (dailySeconds / 60L).toInt(),
            dailyHistory = dailyHistory
        )
    }

    val isAutoBackupPromptDismissed: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_DISMISSED_BACKUP_RESTORE] ?: false
    }

    suspend fun markAutoBackupPromptDismissed(dismissed: Boolean = true) {
        dataStore.edit { prefs ->
            prefs[KEY_DISMISSED_BACKUP_RESTORE] = dismissed
        }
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

    suspend fun setDocxReflowEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_DOCX_REFLOW_ENABLED] = enabled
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

    suspend fun setAutoStartScan(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_AUTO_START_SCAN] = enabled
        }
    }

    suspend fun setScanHiddenFiles(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_SCAN_HIDDEN_FILES] = enabled
        }
    }

    suspend fun setScanExclusions(exclusions: Set<String>) {
        dataStore.edit { prefs ->
            prefs[KEY_SCAN_EXCLUSIONS] = exclusions
        }
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_AUTO_BACKUP_ENABLED] = enabled
        }
    }

    suspend fun setBackupFolderUri(uri: String?) {
        dataStore.edit { prefs ->
            val cleaned = uri?.trim().orEmpty()
            if (cleaned.isEmpty()) {
                prefs.remove(KEY_BACKUP_FOLDER_URI)
            } else {
                prefs[KEY_BACKUP_FOLDER_URI] = cleaned
            }
        }
    }

    suspend fun setBackupFrequency(frequency: BackupFrequency) {
        dataStore.edit { prefs ->
            prefs[KEY_BACKUP_FREQUENCY] = frequency.name
        }
    }

    suspend fun setReadBookOnStart(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_READ_BOOK_ON_START] = enabled
        }
    }

    suspend fun setDefaultFlipAnimation(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_DEFAULT_FLIP_ANIMATION] = enabled
        }
    }

    suspend fun setDefaultVolumeButtonsFlip(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_DEFAULT_VOLUME_BUTTONS_FLIP] = enabled
        }
    }

    suspend fun setDefaultVerticalFlip(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_DEFAULT_VERTICAL_FLIP] = enabled
        }
    }

    suspend fun setTapToTurnPages(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_TAP_TO_TURN_PAGES] = enabled
        }
    }

    suspend fun setDefaultProgressIndicatorMode(mode: ProgressIndicatorMode) {
        dataStore.edit { prefs ->
            prefs[KEY_DEFAULT_PROGRESS_INDICATOR_MODE] = mode.name
        }
    }

    suspend fun setTranslatorBaseUrl(url: String) {
        dataStore.edit { prefs ->
            prefs[KEY_TRANSLATOR_BASE_URL] = url
        }
    }

    suspend fun setUseExternalDictionaryApp(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_USE_EXTERNAL_DICTIONARY_APP] = enabled
        }
    }

    suspend fun setFullScreenReading(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_FULL_SCREEN_READING] = enabled
        }
    }

    suspend fun setReaderOrientation(orientation: ReaderOrientation) {
        dataStore.edit { prefs ->
            prefs[KEY_READER_ORIENTATION] = orientation.name
        }
    }

    suspend fun setMultiDocumentMode(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_MULTI_DOCUMENT_MODE] = enabled
        }
    }

    suspend fun setScreenOnExtraMinutes(minutes: Int) {
        dataStore.edit { prefs ->
            prefs[KEY_SCREEN_ON_EXTRA_MINUTES] = minutes.coerceAtLeast(0)
        }
    }

    suspend fun setInterfaceLanguage(language: String) {
        dataStore.edit { prefs ->
            prefs[KEY_INTERFACE_LANGUAGE] = language
        }
    }

    suspend fun setTtsVoiceId(voiceId: String) {
        val cleaned = voiceId.trim().takeIf {
            it.isNotEmpty() && !it.startsWith("kokoro", ignoreCase = true)
        } ?: "piper_en_us_amy"
        dataStore.edit { prefs ->
            prefs[KEY_TTS_VOICE_ID] = cleaned
        }
    }

    suspend fun setTtsSpeed(speed: Float) {
        dataStore.edit { prefs ->
            prefs[KEY_TTS_SPEED] = speed.coerceIn(0.5f, 2.5f)
        }
    }

    suspend fun setTtsSleepTimerMinutes(minutes: Int) {
        dataStore.edit { prefs ->
            prefs[KEY_TTS_SLEEP_TIMER_MINUTES] = minutes.coerceAtLeast(0)
        }
    }

    suspend fun setTtsAutoTurnPages(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_TTS_AUTO_TURN_PAGES] = enabled
        }
    }

    suspend fun setTtsHighlightSentence(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_TTS_HIGHLIGHT_SENTENCE] = enabled
        }
    }

    suspend fun setTtsPitch(pitch: Float) {
        dataStore.edit { prefs ->
            prefs[KEY_TTS_PITCH] = pitch.coerceIn(0.7f, 1.3f)
        }
    }

    suspend fun setTtsSystemEnginePackage(packageName: String) {
        dataStore.edit { prefs ->
            prefs[KEY_TTS_SYSTEM_ENGINE_PACKAGE] = packageName.trim()
        }
    }

    suspend fun setTtsFilterSymbolsEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_TTS_FILTER_SYMBOLS_ENABLED] = enabled
        }
    }

    suspend fun setTtsCustomFilterRules(rules: String) {
        dataStore.edit { prefs ->
            prefs[KEY_TTS_CUSTOM_FILTER_RULES] = rules
        }
    }

    suspend fun setTtsHighlightColorHex(colorHex: Long) {
        dataStore.edit { prefs ->
            prefs[KEY_TTS_HIGHLIGHT_COLOR_HEX] = colorHex
        }
    }

    suspend fun setTtsLanguageVoiceMap(mapping: String) {
        dataStore.edit { prefs ->
            prefs[KEY_TTS_LANGUAGE_VOICE_MAP] = mapping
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

            val prevDailyDay = prefs[KEY_DAILY_EPOCH_DAY]
            val prevDailySeconds = if (prevDailyDay == todayEpochDay) prefs[KEY_DAILY_SECONDS] ?: 0L else 0L
            val newDailySeconds = prevDailySeconds + durationSeconds
            prefs[KEY_DAILY_EPOCH_DAY] = todayEpochDay
            prefs[KEY_DAILY_SECONDS] = newDailySeconds

            val history = parseDailyHistory(prefs[KEY_DAILY_HISTORY]).toMutableMap()
            history[todayEpochDay] = newDailySeconds
            prefs[KEY_DAILY_HISTORY] = serializeDailyHistory(history, todayEpochDay)
        }
    }

    private fun parseDailyHistory(raw: String?): Map<Long, Long> {
        if (raw.isNullOrBlank()) return emptyMap()
        return raw.split(',')
            .mapNotNull { entry ->
                val parts = entry.split(':')
                if (parts.size != 2) return@mapNotNull null
                val day = parts[0].trim().toLongOrNull() ?: return@mapNotNull null
                val seconds = parts[1].trim().toLongOrNull()?.coerceAtLeast(0L) ?: return@mapNotNull null
                day to seconds
            }
            .toMap()
    }

    private fun serializeDailyHistory(history: Map<Long, Long>, todayEpochDay: Long): String {
        val minDay = todayEpochDay - 6L
        return history
            .filter { (day, seconds) -> day in minDay..todayEpochDay && seconds > 0L }
            .toSortedMap()
            .entries
            .joinToString(",") { (day, seconds) -> "$day:$seconds" }
    }

    private fun parseReaderOrientation(raw: String?): ReaderOrientation =
        ReaderOrientation.entries.firstOrNull { it.name == raw } ?: ReaderOrientation.AUTO

    private companion object {
        val KEY_FONT_SIZE = floatPreferencesKey("reader_font_size_sp")
        val KEY_REFLOW_ENABLED = booleanPreferencesKey("reader_reflow_enabled")
        val KEY_DOCX_REFLOW_ENABLED = booleanPreferencesKey("reader_docx_reflow_enabled")
        val KEY_FONT_FAMILY = stringPreferencesKey("reader_font_family")
        val KEY_THEME_MODE = stringPreferencesKey("reader_theme_mode")
        val KEY_ACCENT_PRESET = stringPreferencesKey("reader_accent_preset")
        val KEY_LIBRARY_LAYOUT_MODE = stringPreferencesKey("library_layout_mode")
        val KEY_AUTO_START_SCAN = booleanPreferencesKey("auto_start_scan")
        val KEY_SCAN_HIDDEN_FILES = booleanPreferencesKey("scan_hidden_files")
        val KEY_SCAN_EXCLUSIONS = stringSetPreferencesKey("scan_exclusions")
        val KEY_AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
        val KEY_BACKUP_FOLDER_URI = stringPreferencesKey("backup_folder_uri")
        val KEY_BACKUP_FREQUENCY = stringPreferencesKey("backup_frequency")
        val KEY_READ_BOOK_ON_START = booleanPreferencesKey("read_book_on_start")
        val KEY_DEFAULT_FLIP_ANIMATION = booleanPreferencesKey("default_flip_animation")
        val KEY_DEFAULT_VOLUME_BUTTONS_FLIP = booleanPreferencesKey("default_volume_buttons_flip")
        val KEY_TAP_TO_TURN_PAGES = booleanPreferencesKey("tap_to_turn_pages")
        val KEY_DEFAULT_VERTICAL_FLIP = booleanPreferencesKey("default_vertical_flip")
        val KEY_DEFAULT_PROGRESS_INDICATOR_MODE = stringPreferencesKey("default_progress_indicator_mode")
        val KEY_TRANSLATOR_BASE_URL = stringPreferencesKey("translator_base_url")
        val KEY_USE_EXTERNAL_DICTIONARY_APP = booleanPreferencesKey("use_external_dictionary_app")
        val KEY_FULL_SCREEN_READING = booleanPreferencesKey("full_screen_reading")
        val KEY_READER_ORIENTATION = stringPreferencesKey("reader_orientation")
        val KEY_MULTI_DOCUMENT_MODE = booleanPreferencesKey("multi_document_mode")
        val KEY_SCREEN_ON_EXTRA_MINUTES = intPreferencesKey("screen_on_extra_minutes")
        val KEY_INTERFACE_LANGUAGE = stringPreferencesKey("interface_language")
        val KEY_TTS_VOICE_ID = stringPreferencesKey("tts_voice_id")
        val KEY_TTS_SPEED = floatPreferencesKey("tts_speed")
        val KEY_TTS_PITCH = floatPreferencesKey("tts_pitch")
        val KEY_TTS_SLEEP_TIMER_MINUTES = intPreferencesKey("tts_sleep_timer_minutes")
        val KEY_TTS_AUTO_TURN_PAGES = booleanPreferencesKey("tts_auto_turn_pages")
        val KEY_TTS_HIGHLIGHT_SENTENCE = booleanPreferencesKey("tts_highlight_sentence")
        val KEY_TTS_SYSTEM_ENGINE_PACKAGE = stringPreferencesKey("tts_system_engine_package")
        val KEY_TTS_FILTER_SYMBOLS_ENABLED = booleanPreferencesKey("tts_filter_symbols_enabled")
        val KEY_TTS_CUSTOM_FILTER_RULES = stringPreferencesKey("tts_custom_filter_rules")
        val KEY_TTS_HIGHLIGHT_COLOR_HEX = longPreferencesKey("tts_highlight_color_hex")
        val KEY_TTS_LANGUAGE_VOICE_MAP = stringPreferencesKey("tts_language_voice_map")
        val KEY_STREAK_DAYS = intPreferencesKey("stats_streak_days")
        val KEY_LAST_READ_EPOCH_DAY = longPreferencesKey("stats_last_read_epoch_day")
        val KEY_WEEK_KEY = stringPreferencesKey("stats_week_key")
        val KEY_WEEKLY_SECONDS = longPreferencesKey("stats_weekly_seconds")
        val KEY_DAILY_EPOCH_DAY = longPreferencesKey("stats_daily_epoch_day")
        val KEY_DAILY_SECONDS = longPreferencesKey("stats_daily_seconds")
        val KEY_DAILY_HISTORY = stringPreferencesKey("stats_daily_history")
        val KEY_DISMISSED_BACKUP_RESTORE = booleanPreferencesKey("dismissed_auto_backup_restore")
    }
}
