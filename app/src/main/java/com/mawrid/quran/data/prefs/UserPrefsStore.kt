package com.mawrid.quran.data.prefs

/**
 * DataStore preferences: language, theme, reader mode, reciter, playback,
 * last page/surah/ayah, and UI chrome flags.
 *
 * The Madinah glyph/font URL preferences below are retained only so existing
 * installations and callers remain source/data compatible. QPC V4 rendering
 * now uses fixed, versioned sources in MadinahPack and does not read these URLs.
 */

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mawrid.quran.domain.model.AppTheme
import com.mawrid.quran.domain.model.ReaderMode
import com.mawrid.quran.domain.model.Reciter
import com.mawrid.quran.domain.model.RepeatScope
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
        val REPEAT_SCOPE = stringPreferencesKey("repeat_scope")
        val REPEAT_COUNT = intPreferencesKey("repeat_count")
        val REPEAT_PAUSE_MS = intPreferencesKey("repeat_pause_ms")
        val TRANSLATION_ON = booleanPreferencesKey("translation_on")
        val TRANSLATION_ID = intPreferencesKey("translation_id")

        // Legacy keys: intentionally retained; QPC V4 MadinahPack ignores them.
        val GLYPH_URL = stringPreferencesKey("madinah_glyph_url_v3")
        val PAGE_FONT_ON = booleanPreferencesKey("page_font_on")
        /** ask | yes | no — user must opt in before page fonts download. */
        val PAGE_FONTS_CONSENT = stringPreferencesKey("page_fonts_consent")
        val FONT_COLOR_URL = stringPreferencesKey("madinah_font_color_url_v3")
        val FONT_PLAIN_URL = stringPreferencesKey("madinah_font_plain_url_v3")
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
        data.map { (it[Keys.PLAYBACK_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f) }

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
            if (preferences.contains(Keys.LAST_PAGE) &&
                preferences.contains(Keys.LAST_SURAH) &&
                preferences.contains(Keys.LAST_AYAH)) {
                LastPosition(
                    page = preferences[Keys.LAST_PAGE]?.coerceAtLeast(1) ?: 1,
                    surah = preferences[Keys.LAST_SURAH]?.coerceIn(1, 114) ?: 1,
                    ayah = preferences[Keys.LAST_AYAH]?.coerceAtLeast(1) ?: 1
                )
            } else null
        }

    val fontSizeSp: Flow<Float> =
        data.map { (it[Keys.FONT_SIZE_SP] ?: 28f).coerceIn(20f, 44f) }

    val keepScreenOn: Flow<Boolean> =
        data.map { it[Keys.KEEP_SCREEN_ON] ?: false }

    val tajweedEnabled: Flow<Boolean> =
        data.map { it[Keys.TAJWEED] ?: true }

    /**
     * Page-font consent: "ask" (default), "yes" (download + use), "no" (Unicode only).
     */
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
        data.map { it[Keys.PLAYER_VISIBLE] ?: true }

    val playerExpanded: Flow<Boolean> =
        data.map { it[Keys.PLAYER_EXPANDED] ?: false }

    val repeatScope: Flow<RepeatScope> =
        data.map {
            runCatching {
                RepeatScope.valueOf(it[Keys.REPEAT_SCOPE] ?: "OFF")
            }.getOrDefault(RepeatScope.OFF)
        }

    val repeatCount: Flow<Int> =
        data.map { (it[Keys.REPEAT_COUNT] ?: 1).coerceAtLeast(1) }

    val repeatPauseMs: Flow<Int> =
        data.map { (it[Keys.REPEAT_PAUSE_MS] ?: 0).coerceAtLeast(0) }

    /** Translations are OFF by default. */
    val translationOn: Flow<Boolean> =
        data.map { it[Keys.TRANSLATION_ON] ?: false }

    val translationId: Flow<Int> =
        data.map { it[Keys.TRANSLATION_ID] ?: DEFAULT_TRANSLATION }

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

    suspend fun setLanguage(lang: String) {
        context.dataStore.edit { it[Keys.LANGUAGE] = lang }
    }

    suspend fun setTheme(theme: AppTheme) {
        context.dataStore.edit { it[Keys.THEME] = theme.name }
    }

    suspend fun setReaderMode(mode: ReaderMode) {
        context.dataStore.edit { it[Keys.READER_MODE] = mode.name }
    }

    suspend fun setReciterId(id: String) {
        context.dataStore.edit { it[Keys.RECITER_ID] = id }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.dataStore.edit {
            it[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.5f, 2f)
        }
    }

    suspend fun setLastPosition(page: Int, surah: Int, ayah: Int) {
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
        context.dataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun setTajweedEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.TAJWEED] = enabled }
    }

    suspend fun setPageFontsConsent(value: String) {
        val v = when (value) {
            "yes", "no" -> value
            else -> "ask"
        }
        context.dataStore.edit { it[Keys.PAGE_FONTS_CONSENT] = v }
    }

    suspend fun setFollowAlong(v: Boolean) {
        context.dataStore.edit { it[Keys.FOLLOW_ALONG] = v }
    }

    suspend fun setPlayerVisible(v: Boolean) {
        context.dataStore.edit { it[Keys.PLAYER_VISIBLE] = v }
    }

    suspend fun setPlayerExpanded(v: Boolean) {
        context.dataStore.edit { it[Keys.PLAYER_EXPANDED] = v }
    }

    suspend fun setRepeat(scope: RepeatScope, count: Int, pauseMs: Int) {
        context.dataStore.edit {
            it[Keys.REPEAT_SCOPE] = scope.name
            it[Keys.REPEAT_COUNT] = count.coerceAtLeast(1)
            it[Keys.REPEAT_PAUSE_MS] = pauseMs.coerceAtLeast(0)
        }
    }

    suspend fun setTranslationOn(v: Boolean) {
        context.dataStore.edit { it[Keys.TRANSLATION_ON] = v }
    }

    suspend fun setTranslationId(id: Int) {
        context.dataStore.edit { it[Keys.TRANSLATION_ID] = id }
    }

    /** Legacy setter retained for source compatibility; QPC V4 rendering ignores these values. */
    @Deprecated("Legacy preference; QPC V4 sources are fixed in MadinahPack")
    suspend fun setMadinahUrls(glyph: String, color: String, plain: String) {
        context.dataStore.edit {
            it[Keys.GLYPH_URL] = glyph
            it[Keys.FONT_COLOR_URL] = color
            it[Keys.FONT_PLAIN_URL] = plain
        }
    }

    companion object {
        /** Quran.com translation ids offered in Settings. */
        const val TRANSLATION_SAHEEH = 20
        const val TRANSLATION_CLEAR_QURAN = 131
        const val DEFAULT_TRANSLATION = TRANSLATION_SAHEEH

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