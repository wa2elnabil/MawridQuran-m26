package com.mawrid.quran.ui.components

import android.content.Context
import android.graphics.Typeface

/**
 * Unicode mushaf body face (not QPC page fonts).
 *
 * Uses the bundled KFGQPC Uthmani font so Quranic annotation marks use the
 * same Uthmani glyph design as the QPC family. The Unicode source string is
 * passed through unchanged; this is a whole-font choice, not per-character
 * substitution.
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
                "fonts/kfgqpc_uthmani.ttf"
            )
            cached = face
            return face
        }
    }
}
