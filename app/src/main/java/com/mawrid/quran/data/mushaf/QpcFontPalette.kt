
package com.mawrid.quran.data.mushaf

import android.graphics.Color
import android.graphics.Typeface
import android.util.LruCache
import java.io.File
import java.io.IOException

/**
 * Creates theme-matched monochrome versions of QPC V4 page fonts.
 *
 * QPC V4 uses COLR v0 and CPAL v0. Its color glyphs are constructed
 * from layers whose colors are stored in the CPAL color records.
 *
 * This class changes every CPAL color record to the requested foreground
 * color, preserving the original glyph outlines, mappings and metrics.
 *
 * Generated fonts are stored in the app's private font directory.
 */
internal object QpcFontPalette {

    private const val CPAL_TAG = 0x4350414C
    private const val HEAD_TAG = 0x68656164

    private const val SFNT_HEADER_SIZE = 12
    private const val TABLE_RECORD_SIZE = 16

    private const val CHECKSUM_MAGIC = 0xB1B0AFBAL

    private const val CACHE_SIZE = 24

    private val typefaceCache =
        LruCache<Long, Typeface>(CACHE_SIZE)

    /**
     * Returns a monochrome Typeface for the requested page and color.
     *
     * Results are cached by page and foreground color.
     */
    @Synchronized
    fun monochromeTypeface(
        page: Int,
        fontFile: File,
        foregroundArgb: Int
    ): Typeface? {
        if (page !in 1..604) return null

        if (!fontFile.isFile || fontFile.length() < 5_000L) {
            return null
        }

        val key =
            (page.toLong() shl 32) or
                (foregroundArgb.toLong() and 0xFFFFFFFFL)

        typefaceCache.get(key)?.let {
            return it
        }

        return try {
            val original = fontFile.readBytes()

            val monochrome = patchCpal(
                source = original,
                foregroundArgb = foregroundArgb
            )

            val directory = fontFile.parentFile
                ?: throw IOException("QPC font directory is unavailable")

            val outputFile = File(
                directory,
                "${fontFile.nameWithoutExtension}.mono-" +
                    "${Integer.toHexString(foregroundArgb)}.ttf"
            )

            if (
                !outputFile.isFile ||
                outputFile.length() != monochrome.size.toLong()
            ) {
                val temporaryFile = File(
                    directory,
                    "${outputFile.name}.tmp"
                )

                try {
                    temporaryFile.writeBytes(monochrome)

                    if (
                        outputFile.exists() &&
                        !outputFile.delete()
                    ) {
                        throw IOException(
                            "Unable to replace monochrome QPC font"
                        )
                    }

                    if (!temporaryFile.renameTo(outputFile)) {
                        throw IOException(
                            "Unable to install monochrome QPC font"
                        )
                    }
                } finally {
                    if (temporaryFile.exists()) {
                        temporaryFile.delete()
                    }
                }
            }

            val typeface = Typeface.createFromFile(outputFile)

            typefaceCache.put(key, typeface)

            typeface
        } catch (error: Throwable) {
            null
        }
    }

    /**
     * Clears cached monochrome typefaces.
     *
     * Generated font files are retained so existing Typeface instances
     * are not affected by cache invalidation.
     */
    @Synchronized
    fun clearCache() {
        typefaceCache.evictAll()
    }

    /**
     * Replaces all CPAL color records with one foreground color.
     *
     * CPAL color records use BGRA byte order.
     */
    private fun patchCpal(
        source: ByteArray,
        foregroundArgb: Int
    ): ByteArray {
        val bytes = source.copyOf()

        require(bytes.size >= SFNT_HEADER_SIZE) {
            "Invalid TrueType font header"
        }

        val numberOfTables = readUInt16(bytes, 4)

        val directoryEnd =
            SFNT_HEADER_SIZE +
                numberOfTables * TABLE_RECORD_SIZE

        require(directoryEnd <= bytes.size) {
            "Invalid TrueType table directory"
        }

        var cpalDirectoryOffset = -1
        var cpalOffset = -1
        var cpalLength = -1

        var headDirectoryOffset = -1
        var headOffset = -1
        var headLength = -1

        for (index in 0 until numberOfTables) {
            val recordOffset =
                SFNT_HEADER_SIZE +
                    index * TABLE_RECORD_SIZE

            val tag = readUInt32(bytes, recordOffset)

            val tableOffset =
                readUInt32(bytes, recordOffset + 8)

            val tableLength =
                readUInt32(bytes, recordOffset + 12)

            require(
                tableOffset <= bytes.size &&
                    tableLength <= bytes.size - tableOffset
            ) {
                "Invalid TrueType table bounds"
            }

            when (tag) {
                CPAL_TAG.toLong() -> {
                    cpalDirectoryOffset = recordOffset
                    cpalOffset = tableOffset.toInt()
                    cpalLength = tableLength.toInt()
                }

                HEAD_TAG.toLong() -> {
                    headDirectoryOffset = recordOffset
                    headOffset = tableOffset.toInt()
                    headLength = tableLength.toInt()
                }
            }
        }

        require(
            cpalDirectoryOffset >= 0 &&
                cpalOffset >= 0 &&
                cpalLength >= 12
        ) {
            "QPC font is missing its CPAL table"
        }

        require(
            headDirectoryOffset >= 0 &&
                headOffset >= 0 &&
                headLength >= 12
        ) {
            "QPC font is missing its head table"
        }

        val version = readUInt16(bytes, cpalOffset)
        val paletteEntries = readUInt16(bytes, cpalOffset + 2)
        val paletteCount = readUInt16(bytes, cpalOffset + 4)
        val colorRecordCount = readUInt16(bytes, cpalOffset + 6)

        val colorRecordsOffset =
            readUInt32(bytes, cpalOffset + 8)

        require(version == 0) {
            "Unsupported CPAL version: $version"
        }

        require(
            paletteEntries > 0 &&
                paletteCount > 0 &&
                colorRecordCount >= paletteEntries
        ) {
            "Invalid CPAL palette dimensions"
        }

        val paletteIndexArrayEnd =
            12L + paletteCount.toLong() * 2L

        require(paletteIndexArrayEnd <= cpalLength.toLong()) {
            "Invalid CPAL palette index array"
        }

        val colorRecordsStart =
            cpalOffset.toLong() + colorRecordsOffset

        val colorRecordsEnd =
            colorRecordsStart +
                colorRecordCount.toLong() * 4L

        require(
            colorRecordsOffset >= paletteIndexArrayEnd &&
                colorRecordsStart >= cpalOffset &&
                colorRecordsEnd <=
                    cpalOffset.toLong() + cpalLength &&
                colorRecordsEnd <= bytes.size
        ) {
            "Invalid CPAL color records"
        }

        val red = Color.red(foregroundArgb).toByte()
        val green = Color.green(foregroundArgb).toByte()
        val blue = Color.blue(foregroundArgb).toByte()
        val alpha = Color.alpha(foregroundArgb).toByte()

        /*
         * CPAL records are BGRA, not RGBA.
         *
         * All records are changed, including entries in alternate
         * palettes, so no embedded Tajweed layer retains another color.
         */
        for (index in 0 until colorRecordCount) {
            val offset =
                colorRecordsStart.toInt() + index * 4

            bytes[offset] = blue
            bytes[offset + 1] = green
            bytes[offset + 2] = red
            bytes[offset + 3] = alpha
        }

        /*
         * Update the CPAL table checksum.
         */
        val cpalChecksum = checksum(
            bytes,
            cpalOffset,
            cpalLength
        )

        writeUInt32(
            bytes,
            cpalDirectoryOffset + 4,
            cpalChecksum
        )

        /*
         * The head.checkSumAdjustment field must be zero while
         * calculating the head table checksum and whole-font checksum.
         */
        writeUInt32(
            bytes,
            headOffset + 8,
            0L
        )

        val headChecksum = checksum(
            bytes,
            headOffset,
            headLength
        )

        writeUInt32(
            bytes,
            headDirectoryOffset + 4,
            headChecksum
        )

        /*
         * Recalculate the whole-font checkSumAdjustment.
         */
        val fontChecksum = checksum(
            bytes,
            0,
            bytes.size
        )

        val adjustment =
            (CHECKSUM_MAGIC - fontChecksum) and 0xFFFFFFFFL

        writeUInt32(
            bytes,
            headOffset + 8,
            adjustment
        )

        return bytes
    }

    /**
     * Calculates the OpenType checksum using big-endian 32-bit words.
     * The final incomplete word is padded with zero bytes.
     */
    private fun checksum(
        bytes: ByteArray,
        offset: Int,
        length: Int
    ): Long {
        var sum = 0L
        var position = 0

        while (position < length) {
            var word = 0L

            for (byteIndex in 0 until 4) {
                word = word shl 8

                val current = position + byteIndex

                if (current < length) {
                    word = word or (
                        bytes[offset + current].toLong() and 0xFFL
                    )
                }
            }

            sum = (sum + word) and 0xFFFFFFFFL
            position += 4
        }

        return sum
    }

    private fun readUInt16(
        bytes: ByteArray,
        offset: Int
    ): Int {
        require(offset >= 0 && offset + 2 <= bytes.size) {
            "Unexpected end of font data"
        }

        return (
            (bytes[offset].toInt() and 0xFF) shl 8
            ) or (
            bytes[offset + 1].toInt() and 0xFF
            )
    }

    private fun readUInt32(
        bytes: ByteArray,
        offset: Int
    ): Long {
        require(offset >= 0 && offset + 4 <= bytes.size) {
            "Unexpected end of font data"
        }

        return (
            (bytes[offset].toLong() and 0xFFL) shl 24
            ) or (
            (bytes[offset + 1].toLong() and 0xFFL) shl 16
            ) or (
            (bytes[offset + 2].toLong() and 0xFFL) shl 8
            ) or (
            bytes[offset + 3].toLong() and 0xFFL
            )
    }

    private fun writeUInt32(
        bytes: ByteArray,
        offset: Int,
        value: Long
    ) {
        require(offset >= 0 && offset + 4 <= bytes.size) {
            "Unexpected end of font data"
        }

        bytes[offset] = (value ushr 24).toByte()
        bytes[offset + 1] = (value ushr 16).toByte()
        bytes[offset + 2] = (value ushr 8).toByte()
        bytes[offset + 3] = value.toByte()
    }
}
