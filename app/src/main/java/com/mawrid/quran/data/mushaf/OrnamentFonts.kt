
package com.mawrid.quran.data.mushaf

import android.content.Context
import android.graphics.Typeface
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * QCF4_QBSML: surah-header and basmala ornament glyphs.
 *
 * The font is bundled in the APK and loaded directly from assets.
 * No internet connection or runtime download is required.
 */
class OrnamentFonts(
    private val context: Context
) {

    @Volatile
    private var typeface: Typeface? = null

    /**
     * Returns the bundled QBSML font.
     *
     * The result is cached after the first successful load.
     */
    @Synchronized
    fun typefaceOrNull(): Typeface? {
        typeface?.let {
            return it
        }

        return try {
            Typeface.createFromAsset(
                context.assets,
                ASSET_PATH
            ).also {
                typeface = it
            }
        } catch (error: Exception) {
            Log.e(
                TAG,
                "Unable to load bundled QBSML font",
                error
            )
            null
        }
    }

    /**
     * Checks whether the bundled font can be loaded.
     */
    fun isReady(): Boolean {
        return typefaceOrNull() != null
    }

    /**
     * Style A surah header:
     * one PUA code point for surahs 1–114.
     */
    fun surahHeaderGlyph(surahId: Int): String {
        if (surahId !in 1..114) {
            return ""
        }

        val codePoint = 0xF100 + (surahId - 1)

        return String(
            Character.toChars(codePoint)
        )
    }

    /**
     * Calligraphic basmala as four QBSML opening-matter glyphs.
     *
     * The glyphs are appended in reverse order because these
     * private-use characters are not handled like ordinary
     * Arabic letters by the bidirectional text algorithm.
     */
    fun basmalaGlyphs(): String {
        return buildString {
            appendCodePoint(0xFAD3) // الرحيم
            appendCodePoint(0xFAD2) // الرحمن
            appendCodePoint(0xFAD1) // الله
            appendCodePoint(0xFAD0) // بسم
        }
    }

    /**
     * Loads the bundled font on an IO dispatcher.
     */
    suspend fun ensure(): Typeface? {
        return withContext(Dispatchers.IO) {
            typefaceOrNull()
        }
    }

    companion object {
        private const val TAG = "OrnamentFonts"

        private const val ASSET_PATH =
            "fonts/QCF4_QBSML.ttf"
    }
}
