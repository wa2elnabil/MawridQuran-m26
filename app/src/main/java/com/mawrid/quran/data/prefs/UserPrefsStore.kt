package com.mawrid.quran.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mawrid.quran.domain.model.AppTheme
import com.mawrid.quran.domain.model.ReaderMode
import com.mawrid.quran.domain.model.Reciter
import com.mawrid.quran.domain.model.RepeatScope
import com.mawrid.quran.domain.model.RepeatSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "mawrid_prefs"
)

/**
 * Last reading location read from one DataStore snapshot.
 *
 * Keeping these values together prevents the reader from observing a new
 * Surah combined with an Ayah from the previous Surah during startup.
 */
data class LastPosition(
    val page: Int,
    val surah: Int,
    val ayah: Int
)

/**
 * Saved playback session, used to restore the player after Activity
 * recreation or process death without unexpectedly autoplaying.
 */
data class SavedSession(
    val surah: Int,
    val ayah: Int,
    val startAyah: Int,
    val endAyah: Int,
    val reciterId: String,
    val speed: Float,
    val positionMs: Long,
    val repeatScope: RepeatScope,
    val repeatCount: Int,
    val repeatPauseMs: Int,
    val repeatRemaining: Int = repeatCount
)

class UserPrefsStore(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME = stringPreferencesKey("theme")
        val READER_MODE = stringPreferencesKey("reader_mode")
        val RECITER_ID = stringPreferencesKey("reciter_id")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val LAST_PAGE = intPreferencesKey("last_page")
        val LAST_SURAH = intPreferencesKey("last_surah")
        val LAST_AYAH = intPreferencesKey("last_ayah")
        val FONT_SIZE_SP = floatPreferencesKey("font_size_sp")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val TAJWEED = booleanPreferencesKey("tajweed_enabled")
        val FOLLOW_ALONG = booleanPreferencesKey("follow_along")
        val PLAYER_VISIBLE = booleanPreferencesKey("player_visible")
        val PLAYER_EXPANDED = booleanPreferencesKey("player_expanded")

        /**
         * Reader chrome visibility mode:
         * always | auto_toolbar | auto_all
         */
        val CHROME_MODE = stringPreferencesKey("chrome_mode")

        /** Auto-hide idle delay in seconds: 2 | 5 | 10 | 20 | 30 */
        val CHROME_HIDE_SECONDS = intPreferencesKey("chrome_hide_seconds")

        val REPEAT_SCOPE = stringPreferencesKey("repeat_scope")
        val REPEAT_COUNT = intPreferencesKey("repeat_count")
        val REPEAT_PAUSE_MS = intPreferencesKey("repeat_pause_ms")

        // Playback session persistence.
        val SESSION_ACTIVE = booleanPreferencesKey("session_active")
        val SESSION_SURAH = intPreferencesKey("session_surah")
        val SESSION_AYAH = intPreferencesKey("session_ayah")
        val SESSION_START_AYAH = intPreferencesKey("session_start_ayah")
        val SESSION_END_AYAH = intPreferencesKey("session_end_ayah")
        val SESSION_RECITER = stringPreferencesKey("session_reciter")
        val SESSION_SPEED = floatPreferencesKey("session_speed")
        val SESSION_POSITION = longPreferencesKey("session_position")
        val SESSION_REPEAT_SCOPE = stringPreferencesKey("session_repeat_scope")
        val SESSION_REPEAT_COUNT = intPreferencesKey("session_repeat_count")
        val SESSION_REPEAT_REMAINING =
            intPreferencesKey("session_repeat_remaining")
        val SESSION_REPEAT_PAUSE = intPreferencesKey("session_repeat_pause")

        // Translation preferences.
        val TRANSLATION_ON = booleanPreferencesKey("translation_on")
        val TRANSLATION_ID = intPreferencesKey("translation_id")
        val FAVORITE_TRANSLATION_IDS =
            stringPreferencesKey("favorite_translation_ids")

        // Tafsir preferences.
        val SELECTED_TAFSIR_ID = stringPreferencesKey("selected_tafsir_id")
        val FAVORITE_TAFSIR_IDS =
            stringPreferencesKey("favorite_tafsir_ids")

        // Legacy keys: intentionally retained; QPC V4 MadinahPack ignores them.
        val GLYPH_URL = stringPreferencesKey("madinah_glyph_url_v3")
        val PAGE_FONT_ON = booleanPreferencesKey("page_font_on")
        val DEBUG_OVERLAY = booleanPreferencesKey("debug_overlay")

        /** ask | yes | no — user must opt in before page fonts download. */
        val PAGE_FONTS_CONSENT =
            stringPreferencesKey("page_fonts_consent")

        val FONT_COLOR_URL =
            stringPreferencesKey("madinah_font_color_url_v3")

        val FONT_PLAIN_URL =
            stringPreferencesKey("madinah_font_plain_url_v3")
    }

    /**
     * Recover from a transient/corrupt preferences-file read error by using
     * defaults for this emission. Non-I/O exceptions are not hidden.
     */
    private val data: Flow<Preferences>
        get() = context.dataStore.data.catch { error ->
            if (error is IOException) {
                emit(emptyPreferences())
            } else {
                throw error
            }
        }

    val language: Flow<String> =
        data.map { it[Keys.LANGUAGE] ?: "ar" }

    val theme: Flow<AppTheme> =
        data.map {
            runCatching {
                AppTheme.valueOf(
                    it[Keys.THEME] ?: AppTheme.MADINAH_CREAM.name
                )
            }.getOrDefault(AppTheme.MADINAH_CREAM)
        }

    val readerMode: Flow<ReaderMode> =
        data.map {
            runCatching {
                ReaderMode.valueOf(
                    it[Keys.READER_MODE] ?: ReaderMode.MUSHAF_PAGE.name
                )
            }.getOrDefault(ReaderMode.MUSHAF_PAGE)
        }

    val reciterId: Flow<String> =
        data.map { it[Keys.RECITER_ID] ?: Reciter.ALL.first().id }

    val playbackSpeed: Flow<Float> =
        data.map {
            (it[Keys.PLAYBACK_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f)
        }

    val lastPage: Flow<Int> =
        data.map { (it[Keys.LAST_PAGE] ?: 1).coerceAtLeast(1) }

    val lastSurah: Flow<Int> =
        data.map { (it[Keys.LAST_SURAH] ?: 1).coerceIn(1, 114) }

    val lastAyah: Flow<Int> =
        data.map { (it[Keys.LAST_AYAH] ?: 1).coerceAtLeast(1) }

    /**
     * One atomic snapshot for startup navigation.
     *
     * Do not combine lastSurah and lastAyah as separate Compose collections:
     * they can briefly represent different writes.
     */
    val lastPosition: Flow<LastPosition?> =
        data.map { preferences ->
            if (
                preferences.contains(Keys.LAST_PAGE) &&
                preferences.contains(Keys.LAST_SURAH) &&
                preferences.contains(Keys.LAST_AYAH)
            ) {
                LastPosition(
                    page = preferences[Keys.LAST_PAGE]?.coerceAtLeast(1) ?: 1,
                    surah = preferences[Keys.LAST_SURAH]?.coerceIn(1, 114) ?: 1,
                    ayah = preferences[Keys.LAST_AYAH]?.coerceAtLeast(1) ?: 1
                )
            } else {
                null
            }
        }

    val fontSizeSp: Flow<Float> =
        data.map { (it[Keys.FONT_SIZE_SP] ?: 28f).coerceIn(20f, 44f) }

    val keepScreenOn: Flow<Boolean> =
        data.map { it[Keys.KEEP_SCREEN_ON] ?: false }

    val tajweedEnabled: Flow<Boolean> =
        data.map { it[Keys.TAJWEED] ?: true }

    /**
     * When true, the mushaf path tries QPC page fonts first.
     * When false, the reader uses Unicode Uthmani only (useful for testing fallback).
     */
    val pageFontOn: Flow<Boolean> =
        data.map { it[Keys.PAGE_FONT_ON] ?: true }

    /** Show a compact engine/debug strip while reading (testing aid). */
    val debugOverlay: Flow<Boolean> =
        data.map { it[Keys.DEBUG_OVERLAY] ?: false }

    val pageFontsConsent: Flow<String> =
        data.map {
            when (it[Keys.PAGE_FONTS_CONSENT]) {
                "yes", "no" -> it[Keys.PAGE_FONTS_CONSENT]!!
                else -> "ask"
            }
        }

    val followAlong: Flow<Boolean> =
        data.map { it[Keys.FOLLOW_ALONG] ?: true }

    val playerVisible: Flow<Boolean> =
        data.map { it[Keys.PLAYER_VISIBLE] ?: false }

    val playerExpanded: Flow<Boolean> =
        data.map { it[Keys.PLAYER_EXPANDED] ?: false }

    /**
     * How reader chrome behaves:
     * - always: toolbar stays until the user hides it
     * - auto_toolbar: toolbar hides after idle; player stays if visible
     * - auto_all: toolbar and player both hide after idle
     */
    val chromeMode: Flow<String> =
        data.map {
            when (it[Keys.CHROME_MODE]) {
                "always", "auto_all" -> it[Keys.CHROME_MODE]!!
                // Default: auto-hide toolbar after idle.
                else -> "auto_toolbar"
            }
        }

    /** Idle seconds before chrome auto-hides. Default 5. */
    val chromeHideSeconds: Flow<Int> =
        data.map {
            when (val s = it[Keys.CHROME_HIDE_SECONDS]) {
                2, 5, 10, 20, 30 -> s
                else -> 5
            }
        }

    val repeatScope: Flow<RepeatScope> =
        data.map {
            runCatching {
                RepeatScope.valueOf(it[Keys.REPEAT_SCOPE] ?: "OFF")
            }.getOrDefault(RepeatScope.OFF)
        }

    val repeatCount: Flow<Int> =
        data.map { preferences ->
            val count = preferences[Keys.REPEAT_COUNT] ?: 1
            if (count == RepeatSettings.INFINITE) {
                RepeatSettings.INFINITE
            } else {
                count.coerceAtLeast(1)
            }
        }

    val repeatPauseMs: Flow<Int> =
        data.map { (it[Keys.REPEAT_PAUSE_MS] ?: 0).coerceAtLeast(0) }

    // -------------------------------------------------------------------------
    // Playback session
    // -------------------------------------------------------------------------

    /**
     * Returns the saved playback session if one is active, or null.
     *
     * The reader uses this to restore the player UI without autoplaying.
     */
    val savedSession: Flow<SavedSession?> =
        data.map { preferences ->
            if (preferences[Keys.SESSION_ACTIVE] == true) {
                val surah = preferences[Keys.SESSION_SURAH]
                if (surah == null) {
                    null
                } else {
                    SavedSession(
                        surah = surah.coerceIn(1, 114),
                        ayah = (preferences[Keys.SESSION_AYAH] ?: 1)
                            .coerceAtLeast(1),
                        startAyah = (preferences[Keys.SESSION_START_AYAH] ?: 1)
                            .coerceAtLeast(1),
                        endAyah = (preferences[Keys.SESSION_END_AYAH] ?: 1)
                            .coerceAtLeast(1),
                        reciterId = preferences[Keys.SESSION_RECITER]
                            ?: Reciter.ALL.first().id,
                        speed = (preferences[Keys.SESSION_SPEED] ?: 1f)
                            .coerceIn(0.5f, 2f),
                        positionMs = (preferences[Keys.SESSION_POSITION] ?: 0L)
                            .coerceAtLeast(0L),
                        repeatScope = runCatching {
                            RepeatScope.valueOf(
                                preferences[Keys.SESSION_REPEAT_SCOPE] ?: "OFF"
                            )
                        }.getOrDefault(RepeatScope.OFF),
                        repeatCount = (preferences[Keys.SESSION_REPEAT_COUNT] ?: 1).let {
                            if (it == RepeatSettings.INFINITE) {
                                it
                            } else {
                                it.coerceAtLeast(1)
                            }
                        },
                        repeatPauseMs = (preferences[Keys.SESSION_REPEAT_PAUSE] ?: 0)
                            .coerceAtLeast(0),
                        repeatRemaining = if (
                            preferences[Keys.SESSION_REPEAT_COUNT] ==
                            RepeatSettings.INFINITE
                        ) {
                            RepeatSettings.INFINITE
                        } else {
                            (preferences[Keys.SESSION_REPEAT_REMAINING]
                                ?: preferences[Keys.SESSION_REPEAT_COUNT]
                                ?: 1).coerceAtLeast(1)
                        }
                    )
                }
            } else {
                null
            }
        }

    suspend fun saveSession(
        surah: Int,
        ayah: Int,
        startAyah: Int,
        endAyah: Int,
        reciterId: String,
        speed: Float,
        positionMs: Long,
        repeatScope: RepeatScope,
        repeatCount: Int,
        repeatPauseMs: Int,
        repeatRemaining: Int = repeatCount
    ) {
        context.dataStore.edit { preferences ->
            preferences[Keys.SESSION_ACTIVE] = true
            preferences[Keys.SESSION_SURAH] = surah.coerceIn(1, 114)
            preferences[Keys.SESSION_AYAH] = ayah.coerceAtLeast(1)
            preferences[Keys.SESSION_START_AYAH] = startAyah.coerceAtLeast(1)
            preferences[Keys.SESSION_END_AYAH] = endAyah.coerceAtLeast(1)
            preferences[Keys.SESSION_RECITER] = reciterId
            preferences[Keys.SESSION_SPEED] = speed.coerceIn(0.5f, 2f)
            preferences[Keys.SESSION_POSITION] = positionMs.coerceAtLeast(0L)

            val safeRepeatCount = if (repeatCount == RepeatSettings.INFINITE) {
                RepeatSettings.INFINITE
            } else {
                repeatCount.coerceAtLeast(1)
            }

            preferences[Keys.SESSION_REPEAT_SCOPE] = repeatScope.name
            preferences[Keys.SESSION_REPEAT_COUNT] = safeRepeatCount
            preferences[Keys.SESSION_REPEAT_REMAINING] =
                if (safeRepeatCount == RepeatSettings.INFINITE) {
                    RepeatSettings.INFINITE
                } else {
                    repeatRemaining.coerceIn(1, safeRepeatCount)
                }
            preferences[Keys.SESSION_REPEAT_PAUSE] =
                repeatPauseMs.coerceAtLeast(0)
        }
    }

    suspend fun clearSession() {
        context.dataStore.edit { preferences ->
            preferences[Keys.SESSION_ACTIVE] = false
        }
    }

    // -------------------------------------------------------------------------
    // Translations
    // -------------------------------------------------------------------------

    /** Translations are OFF by default. */
    val translationOn: Flow<Boolean> =
        data.map { it[Keys.TRANSLATION_ON] ?: false }

    val translationId: Flow<Int> =
        data.map { it[Keys.TRANSLATION_ID] ?: DEFAULT_TRANSLATION }

    /**
     * User's favourite translation IDs.
     *
     * Stored as comma-separated integer IDs.
     */
    val favoriteTranslationIds: Flow<Set<Int>> =
        data.map { preferences ->
            parseIntSet(preferences[Keys.FAVORITE_TRANSLATION_IDS])
        }

    // -------------------------------------------------------------------------
    // Tafsirs
    // -------------------------------------------------------------------------

    /**
     * Currently selected tafsir edition slug.
     *
     * Null means the user has not selected a tafsir.
     */
    val selectedTafsirId: Flow<String?> =
        data.map { preferences ->
            preferences[Keys.SELECTED_TAFSIR_ID]
                ?.takeIf { it.isNotBlank() }
        }

    /**
     * User's favourite tafsir edition slugs.
     */
    val favoriteTafsirIds: Flow<Set<String>> =
        data.map { preferences ->
            parseStringSet(preferences[Keys.FAVORITE_TAFSIR_IDS])
        }

    // -------------------------------------------------------------------------
    // Legacy preferences
    // -------------------------------------------------------------------------

    /** Legacy URL preference; ignored by the QPC V4 renderer. */
    @Deprecated("Legacy preference; QPC V4 sources are fixed in MadinahPack")
    val glyphUrl: Flow<String> =
        data.map { it[Keys.GLYPH_URL] ?: DEFAULT_GLYPH_URL }

    /** Legacy URL preference; ignored by the QPC V4 renderer. */
    @Deprecated("Legacy preference; QPC V4 sources are fixed in MadinahPack")
    val fontColorUrl: Flow<String> =
        data.map { it[Keys.FONT_COLOR_URL] ?: DEFAULT_FONT_COLOR_URL }

    /** Legacy URL preference; ignored by the QPC V4 renderer. */
    @Deprecated("Legacy preference; QPC V4 sources are fixed in MadinahPack")
    val fontPlainUrl: Flow<String> =
        data.map { it[Keys.FONT_PLAIN_URL] ?: DEFAULT_FONT_PLAIN_URL }

    // -------------------------------------------------------------------------
    // General setters
    // -------------------------------------------------------------------------

    suspend fun setLanguage(lang: String) {
        context.dataStore.edit {
            it[Keys.LANGUAGE] = lang
        }
    }

    suspend fun setTheme(theme: AppTheme) {
        context.dataStore.edit {
            it[Keys.THEME] = theme.name
        }
    }

    suspend fun setReaderMode(mode: ReaderMode) {
        context.dataStore.edit {
            it[Keys.READER_MODE] = mode.name
        }
    }

    suspend fun setReciterId(id: String) {
        context.dataStore.edit {
            it[Keys.RECITER_ID] = id
        }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.dataStore.edit {
            it[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.5f, 2f)
        }
    }

    suspend fun setLastPosition(
        page: Int,
        surah: Int,
        ayah: Int
    ) {
        context.dataStore.edit {
            it[Keys.LAST_PAGE] = page.coerceAtLeast(1)
            it[Keys.LAST_SURAH] = surah.coerceIn(1, 114)
            it[Keys.LAST_AYAH] = ayah.coerceAtLeast(1)
        }
    }

    suspend fun setFontSizeSp(size: Float) {
        context.dataStore.edit {
            it[Keys.FONT_SIZE_SP] = size.coerceIn(20f, 44f)
        }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        context.dataStore.edit {
            it[Keys.KEEP_SCREEN_ON] = enabled
        }
    }

    suspend fun setTajweedEnabled(enabled: Boolean) {
        context.dataStore.edit {
            it[Keys.TAJWEED] = enabled
        }
    }

    suspend fun setPageFontOn(on: Boolean) {
        context.dataStore.edit {
            it[Keys.PAGE_FONT_ON] = on
        }
    }

    suspend fun setDebugOverlay(on: Boolean) {
        context.dataStore.edit {
            it[Keys.DEBUG_OVERLAY] = on
        }
    }

    suspend fun setPageFontsConsent(value: String) {
        val v = when (value) {
            "yes", "no" -> value
            else -> "ask"
        }

        context.dataStore.edit {
            it[Keys.PAGE_FONTS_CONSENT] = v
        }
    }

    suspend fun setFollowAlong(v: Boolean) {
        context.dataStore.edit {
            it[Keys.FOLLOW_ALONG] = v
        }
    }

    suspend fun setPlayerVisible(v: Boolean) {
        context.dataStore.edit {
            it[Keys.PLAYER_VISIBLE] = v
        }
    }

    suspend fun setPlayerExpanded(v: Boolean) {
        context.dataStore.edit {
            it[Keys.PLAYER_EXPANDED] = v
        }
    }

    suspend fun setChromeMode(mode: String) {
        val v = when (mode) {
            "always", "auto_all" -> mode
            else -> "auto_toolbar"
        }
        context.dataStore.edit {
            it[Keys.CHROME_MODE] = v
        }
    }

    suspend fun setChromeHideSeconds(seconds: Int) {
        val v = when (seconds) {
            2, 5, 10, 20, 30 -> seconds
            else -> 5
        }
        context.dataStore.edit {
            it[Keys.CHROME_HIDE_SECONDS] = v
        }
    }

    suspend fun setRepeat(
        scope: RepeatScope,
        count: Int,
        pauseMs: Int
    ) {
        context.dataStore.edit {
            it[Keys.REPEAT_SCOPE] = scope.name
            it[Keys.REPEAT_COUNT] =
                if (count == RepeatSettings.INFINITE) {
                    RepeatSettings.INFINITE
                } else {
                    count.coerceAtLeast(1)
                }
            it[Keys.REPEAT_PAUSE_MS] = pauseMs.coerceAtLeast(0)
        }
    }

    // -------------------------------------------------------------------------
    // Translation setters
    // -------------------------------------------------------------------------

    suspend fun setTranslationOn(v: Boolean) {
        context.dataStore.edit {
            it[Keys.TRANSLATION_ON] = v
        }
    }

    suspend fun setTranslationId(id: Int) {
        context.dataStore.edit {
            it[Keys.TRANSLATION_ID] = id
        }
    }

    suspend fun setFavoriteTranslationIds(ids: Set<Int>) {
        context.dataStore.edit {
            it[Keys.FAVORITE_TRANSLATION_IDS] =
                ids.filter { id -> id > 0 }
                    .distinct()
                    .sorted()
                    .joinToString(",")
        }
    }

    suspend fun toggleFavoriteTranslation(id: Int) {
        if (id <= 0) return

        context.dataStore.edit { preferences ->
            val current = parseIntSet(
                preferences[Keys.FAVORITE_TRANSLATION_IDS]
            ).toMutableSet()

            if (!current.add(id)) {
                current.remove(id)
            }

            preferences[Keys.FAVORITE_TRANSLATION_IDS] =
                current.sorted().joinToString(",")
        }
    }

    // -------------------------------------------------------------------------
    // Tafsir setters
    // -------------------------------------------------------------------------

    suspend fun setSelectedTafsirId(id: String?) {
        context.dataStore.edit { preferences ->
            val normalized = id?.trim()

            if (normalized.isNullOrEmpty()) {
                preferences.remove(Keys.SELECTED_TAFSIR_ID)
            } else {
                preferences[Keys.SELECTED_TAFSIR_ID] = normalized
            }
        }
    }

    suspend fun setFavoriteTafsirIds(ids: Set<String>) {
        context.dataStore.edit {
            it[Keys.FAVORITE_TAFSIR_IDS] =
                ids.map(String::trim)
                    .filter(String::isNotEmpty)
                    .distinct()
                    .sorted()
                    .joinToString(",")
        }
    }

    suspend fun toggleFavoriteTafsir(id: String) {
        val normalized = id.trim()
        if (normalized.isEmpty()) return

        context.dataStore.edit { preferences ->
            val current = parseStringSet(
                preferences[Keys.FAVORITE_TAFSIR_IDS]
            ).toMutableSet()

            if (!current.add(normalized)) {
                current.remove(normalized)
            }

            preferences[Keys.FAVORITE_TAFSIR_IDS] =
                current.sorted().joinToString(",")
        }
    }

    // -------------------------------------------------------------------------
    // Legacy setter
    // -------------------------------------------------------------------------

    /** Legacy setter retained for source compatibility; QPC V4 rendering ignores these values. */
    @Deprecated("Legacy preference; QPC V4 sources are fixed in MadinahPack")
    suspend fun setMadinahUrls(
        glyph: String,
        color: String,
        plain: String
    ) {
        context.dataStore.edit {
            it[Keys.GLYPH_URL] = glyph
            it[Keys.FONT_COLOR_URL] = color
            it[Keys.FONT_PLAIN_URL] = plain
        }
    }

    // -------------------------------------------------------------------------
    // Parsing helpers
    // -------------------------------------------------------------------------

    private fun parseIntSet(value: String?): Set<Int> =
        value.orEmpty()
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it > 0 }
            .toSet()

    private fun parseStringSet(value: String?): Set<String> =
        value.orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()

    companion object {

        /** Quran.com translation IDs retained for existing settings compatibility. */
        /** Legacy IDs only — never offered or auto-downloaded. */
        const val TRANSLATION_SAHEEH = 20
        const val TRANSLATION_CLEAR_QURAN = 131

        /**
         * No translation selected by default.
         * Approved editions come from [ContentLicensePolicy]-filtered catalogue.
         * 0 is reserved and must not map to Saheeh/Clear Quran.
         */
        const val DEFAULT_TRANSLATION = 0

        /** Legacy QCF4 values retained for old installations; not used by QPC V4. */
        @Deprecated("Legacy URL; not used by QPC V4")
        const val DEFAULT_GLYPH_URL =
            "https://fonts.quran.ws/bundles/qpc-hafs-v4/quran.json"

        @Deprecated("Legacy URL; not used by QPC V4")
        const val DEFAULT_FONT_COLOR_URL =
            "https://fonts.quran.ws/assets/fonts/qpc-hafs-v4/QCF4_Hafs_{range2}_W.ttf"

        @Deprecated("Legacy URL; not used by QPC V4")
        const val DEFAULT_FONT_PLAIN_URL =
            "https://fonts.quran.ws/assets/fonts/qpc-hafs-v4/QCF4_Hafs_{range2}_W.ttf"
    }
}