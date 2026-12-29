package com.mawrid.quran.ui.components

import android.content.Context
import android.graphics.Typeface
import android.graphics.fonts.Font
import android.graphics.fonts.FontFamily as AndroidFontFamily
import android.os.Build

/**
 * Typeface for Unicode mushaf lines (not QPC page fonts).
 *
 * Primary: Amiri Quran (OFL) — correct tanween / iqlab marks.
 * Fallback (API 29+): legacy KFGQPC Uthmani for rare marks Amiri lacks
 * (notably U+065E used in this Hafs corpus).
 *
 * Does not change any Quran codepoints; only glyph selection.
 */
object UnicodeQuranTypeface {

    @Volatile
    private var cached: Typeface? = null

    fun get(context: Context): Typeface {
        cached?.let { return it }
        synchronized(this) {
            cached?.let { return it }
            val assets = context.applicationContext.assets
            val primary = Typeface.createFromAsset(assets, "fonts/AmiriQuran-Regular.ttf")
            val face = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                try {
                    val amiriFont = Font.Builder(assets, "fonts/AmiriQuran-Regular.ttf").build()
                    val kfgFont = Font.Builder(assets, "fonts/kfgqpc_uthmani.ttf").build()
                    val family = AndroidFontFamily.Builder(amiriFont).build()
                    val fallback = AndroidFontFamily.Builder(kfgFont).build()
                    Typeface.CustomFallbackBuilder(family)
                        .addCustomFallback(fallback)
                        .setSystemFallback("sans-serif")
                        .build()
                } catch (_: Throwable) {
                    primary
                }
            } else {
                primary
            }
            cached = face
            return face
        }
    }
}
