package com.mawrid.quran.ui.components

import android.content.Context
import android.graphics.Typeface

/**
 * Unicode mushaf body face (not QPC page fonts).
 *
 * Scheherazade New (SIL Open Font License 1.1) — full coverage of every
 * Arabic mark in text_uthmani, including U+065E.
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
                "fonts/ScheherazadeNew-Regular.ttf"
            )
            cached = face
            return face
        }
    }
}
