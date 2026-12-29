package com.mawrid.quran.ui.components

import android.content.Context
import android.graphics.Typeface

/**
 * Unicode mushaf body face (not QPC page fonts).
 *
 * [Amiri Regular] (SIL OFL 1.1) — covers every Arabic mark in text_uthmani,
 * including U+065E. Do not use Amiri Quran here: that cut lacks U+065E and
 * system fallbacks then draw a percent-like junk glyph.
 *
 * No codepoint substitution. Room text is drawn as stored.
 */
object UnicodeQuranTypeface {

    @Volatile
    private var cached: Typeface? = null

    fun get(context: Context): Typeface {
        cached?.let { return it }
        synchronized(this) {
            cached?.let { return it }
            val face = Typeface.createFromAsset(
                context.applicationContext.assets,
                "fonts/Amiri-Regular.ttf"
            )
            cached = face
            return face
        }
    }
}
