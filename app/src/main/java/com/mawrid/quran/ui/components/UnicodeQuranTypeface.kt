package com.mawrid.quran.ui.components

import android.content.Context
import android.graphics.Typeface

/** Amiri Quran only for Unicode body text. */
object UnicodeQuranTypeface {
    @Volatile private var cached: Typeface? = null
    fun get(context: Context): Typeface {
        cached?.let { return it }
        synchronized(this) {
            cached?.let { return it }
            val face = Typeface.createFromAsset(
                context.applicationContext.assets,
                "fonts/AmiriQuran-Regular.ttf"
            )
            cached = face
            return face
        }
    }
}
