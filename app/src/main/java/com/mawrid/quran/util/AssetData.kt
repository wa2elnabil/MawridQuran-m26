package com.mawrid.quran.util

import android.content.Context
import java.io.ByteArrayInputStream
import java.util.zip.GZIPInputStream

/**
 * Reads an asset as UTF-8 text whether or not the build tools left it gzip-compressed
 * (some Android build steps silently decompress assets whose name ends in .gz).
 */
object AssetData {
    fun readText(context: Context, name: String): String {
        val bytes = context.assets.open(name).use { it.readBytes() }
        val gz = bytes.size > 2 && bytes[0] == 0x1f.toByte() && bytes[1] == 0x8b.toByte()
        return if (gz) GZIPInputStream(ByteArrayInputStream(bytes)).use { String(it.readBytes(), Charsets.UTF_8) }
        else String(bytes, Charsets.UTF_8)
    }
}
