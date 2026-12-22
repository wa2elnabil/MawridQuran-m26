package com.mawrid.quran.util

import android.content.Context
import java.io.ByteArrayInputStream
import java.util.zip.GZIPInputStream

/** Reads bundled compressed Quran datasets from Android's compiled raw resources. */
object RawData {
    fun readText(context: Context, resourceId: Int): String {
        val bytes = context.resources.openRawResource(resourceId).use { it.readBytes() }
        val isGzip = bytes.size >= 2 &&
            bytes[0] == 0x1f.toByte() && bytes[1] == 0x8b.toByte()
        return if (isGzip) {
            GZIPInputStream(ByteArrayInputStream(bytes)).use { it.readBytes().toString(Charsets.UTF_8) }
        } else {
            bytes.toString(Charsets.UTF_8)
        }
    }
}
