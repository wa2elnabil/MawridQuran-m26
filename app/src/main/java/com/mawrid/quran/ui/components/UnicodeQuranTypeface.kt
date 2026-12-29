package com.mawrid.quran.ui.components

import android.content.Context
import android.graphics.Typeface

/** Unicode Mushaf face paired with the official King Fahd Hafs Unicode 3.0 CSV. */
object UnicodeQuranTypeface {
    @Volatile
    private var cached: Typeface? = null

    fun get(context: Context): Typeface {
        cached?.let { return it }
        synchronized(this) {
            cached?.let { return it }
            val face = Typeface.createFromAsset(
                context.applicationContext.assets,
                "fonts/kfgqpc_hafs_v30.ttf"
            )
            cached = face
            return face
        }
    }
}
