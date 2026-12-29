
package com.mawrid.quran.data.mushaf

import android.graphics.Color
import android.graphics.Typeface
import android.util.Log
import android.util.LruCache
import java.io.File
import java.io.IOException

/**
 * Creates theme-aware QPC V4 fonts.
 *
 * Monochrome mode replaces every CPAL color and makes every palette
 * entry fully opaque, ensuring ayah-number ornaments remain readable.
 *
 * Tajweed mode replaces only very dark, near-neutral colors,
 * preserving the original Tajweed color palette and alpha values.
 *
 * Marker mode keeps medallion contrast:
 *   light themes — only true dark inks follow the theme foreground;
 *   dark themes  — dark inks become light digits, light fills become a
 *                  dark disc so numbers never share the fill colour.
 * All marker layers are forced fully opaque.
 */
internal object QpcFontPalette {

    private const val TAG = "QpcFontPalette"

    private const val CPAL_TAG = 0x4350414C
    private const val HEAD_TAG = 0x68656164

    private const val SFNT_HEADER_SIZE = 12
    private const val TABLE_RECORD_SIZE = 16

    private const val CHECKSUM_MAGIC = 0xB1B0AFBAL
    private const val CACHE_SIZE = 48

    private val typefaceCache =
        LruCache<Long, Typeface>(CACHE_SIZE)

    @Synchronized
    fun monochromeTypeface(
        page: Int,
        fontFile: File,
        foregroundArgb: Int
    ): Typeface? {
        return createThemeTypeface(
            page = page,
            fontFile = fontFile,
            foregroundArgb = foregroundArgb,
            monochrome = true
        )
    }

    /**
     * Returns a Tajweed-colored font whose black/dark neutral
     * glyph layers follow the active theme foreground.
     *
     * Chromatic Tajweed colors are preserved.
     */
    @Synchronized
    fun tajweedTypeface(
        page: Int,
        fontFile: File,
        foregroundArgb: Int
    ): Typeface? {
        return createThemeTypeface(
            page = page,
            fontFile = fontFile,
            foregroundArgb = foregroundArgb,
            monochrome = false
        )
    }

    /**
     * Creates a marker-safe font for ayah-number medallions.
     *
     * Light themes: only near-black / dark-brown digit inks are
     * retinted to [foregroundArgb]; fills and gold rings stay as-is.
     * Dark themes: dark inks → light digits, near-white fills → dark
     * disc so the number never blends into its background.
     */
    @Synchronized
    fun markerTypeface(
        page: Int,
        fontFile: File,
        foregroundArgb: Int
    ): Typeface? {
        return createThemeTypeface(
            page = page,
            fontFile = fontFile,
            foregroundArgb = foregroundArgb,
            monochrome = false,
            forceOpaque = true
        )
    }

    private fun createThemeTypeface(
        page: Int,
        fontFile: File,
        foregroundArgb: Int,
        monochrome: Boolean,
        forceOpaque: Boolean = false
    ): Typeface? {
        if (page !in 1..604) return null

        if (!fontFile.isFile || fontFile.length() < 5_000L) {
            return null
        }

        val key =
            (page.toLong() shl 34) or
                ((if (monochrome) 1L else 0L) shl 33) or
                ((if (forceOpaque) 1L else 0L) shl 32) or
                (foregroundArgb.toLong() and 0xFFFFFFFFL)

        typefaceCache.get(key)?.let {
            return it
        }

        return try {
            val original = fontFile.readBytes()

            val modified = patchCpal(
                source = original,
                foregroundArgb = foregroundArgb,
                monochrome = monochrome,
                forceOpaque = forceOpaque
            )

            val directory = fontFile.parentFile
                ?: throw IOException("QPC font directory is unavailable")

            // Use separate filenames for monochrome, Tajweed, and
            // marker fonts so generated fonts cannot be mixed up.
            val suffix = when {
                forceOpaque -> "marker-v3"
                monochrome -> "mono-opaque"
                else -> "tajweed"
            }

            val outputFile = File(
                directory,
                "${fontFile.nameWithoutExtension}.$suffix-" +
                    "${Integer.toHexString(foregroundArgb)}.ttf"
            )

            if (
                !outputFile.isFile ||
                outputFile.length() != modified.size.toLong()
            ) {
                val temporaryFile = File(
                    directory,
                    "${outputFile.name}.tmp"
                )

                try {
                    temporaryFile.writeBytes(modified)

                    if (
                        outputFile.exists() &&
                        !outputFile.delete()
                    ) {
                        throw IOException(
                            "Unable to replace generated QPC font"
                        )
                    }

                    if (!temporaryFile.renameTo(outputFile)) {
                        throw IOException(
                            "Unable to install generated QPC font"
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
            Log.e(
                TAG,
                "Could not generate QPC font for page $page",
                error
            )
            null
        }
    }

    @Synchronized
    fun clearCache() {
        typefaceCache.evictAll()
    }

    /**
     * CPAL color records use BGRA byte order.
     *
     * monochrome=true:
     *     Replace every color record and force full opacity.
     *
     * monochrome=false, forceOpaque=false:
     *     Replace only very dark neutral colors.
     *     Preserve original alpha and chromatic Tajweed colors.
     *
     * forceOpaque=true (ayah markers):
     *     Theme-aware dual path (see patchMarkerColor).
     *     Force every layer to full opacity.
     */
    private fun patchCpal(
        source: ByteArray,
        foregroundArgb: Int,
        monochrome: Boolean,
        forceOpaque: Boolean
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

        val targetRed = Color.red(foregroundArgb)
        val targetGreen = Color.green(foregroundArgb)
        val targetBlue = Color.blue(foregroundArgb)
        val fgLuminance =
            (targetRed * 299 + targetGreen * 587 + targetBlue * 114) / 1000
        // Light ink on screen ⇒ dark page theme.
        val darkTheme = fgLuminance >= 160

        // Dark disc behind light digits on night themes.
        val discRed = 0x1A
        val discGreen = 0x1A
        val discBlue = 0x1A

        for (index in 0 until colorRecordCount) {
            val offset =
                colorRecordsStart.toInt() + index * 4

            val blue = bytes[offset].toInt() and 0xFF
            val green = bytes[offset + 1].toInt() and 0xFF
            val red = bytes[offset + 2].toInt() and 0xFF

            when {
                monochrome -> {
                    bytes[offset] = targetBlue.toByte()
                    bytes[offset + 1] = targetGreen.toByte()
                    bytes[offset + 2] = targetRed.toByte()
                }
                forceOpaque -> {
                    // Marker dual-path: never paint fill and digit
                    // the same colour (that was the v2 bug).
                    when (classifyMarkerLayer(red, green, blue)) {
                        MarkerLayer.INK -> {
                            bytes[offset] = targetBlue.toByte()
                            bytes[offset + 1] = targetGreen.toByte()
                            bytes[offset + 2] = targetRed.toByte()
                        }
                        MarkerLayer.FILL -> {
                            if (darkTheme) {
                                // Light/cream disc → dark disc so light
                                // digits stay readable on night themes.
                                bytes[offset] = discBlue.toByte()
                                bytes[offset + 1] = discGreen.toByte()
                                bytes[offset + 2] = discRed.toByte()
                            }
                            // Light themes: leave original cream/white fill.
                        }
                        MarkerLayer.ORNAMENT -> {
                            // Gold / chromatic rings unchanged.
                        }
                    }
                }
                else -> {
                    if (isDarkNeutral(red, green, blue)) {
                        bytes[offset] = targetBlue.toByte()
                        bytes[offset + 1] = targetGreen.toByte()
                        bytes[offset + 2] = targetRed.toByte()
                    }
                }
            }

            if (forceOpaque || monochrome) {
                // CPAL uses BGRA. Preserve the RGB values of
                // chromatic marker details, but remove transparency.
                bytes[offset + 3] = 0xFF.toByte()
            }
        }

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

        // head.checkSumAdjustment must be zero during checksumming.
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
     * Matches black and dark grayscale palette entries.
     *
     * Chromatic colors are deliberately excluded, even when dark.
     */
    private fun isDarkNeutral(
        red: Int,
        green: Int,
        blue: Int
    ): Boolean {
        val maximum = maxOf(red, green, blue)
        val minimum = minOf(red, green, blue)

        val luminance =
            (red * 299 + green * 587 + blue * 114) / 1000

        val saturation = maximum - minimum

        return luminance <= 150 && saturation <= 28
    }

    private enum class MarkerLayer {
        /** Near-black / dark-brown digit and outline inks. */
        INK,
        /** Cream / white / light-gray medallion disc fills. */
        FILL,
        /** Gold and other chromatic ornament layers. */
        ORNAMENT
    }

    /**
     * Classifies one CPAL entry inside an ayah medallion.
     *
     * Strict on ink so mid-tone fills are not turned into the same
     * colour as the digits (that made numbers vanish on light themes).
     */
    private fun classifyMarkerLayer(
        red: Int,
        green: Int,
        blue: Int
    ): MarkerLayer {
        val maximum = maxOf(red, green, blue)
        val minimum = minOf(red, green, blue)
        val luminance =
            (red * 299 + green * 587 + blue * 114) / 1000
        val saturation = maximum - minimum

        // True dark ink / dark brown outlines (digits).
        // Keep this tight — wider thresholds painted the disc the
        // same colour as the number.
        if (luminance <= 90 && saturation <= 40) {
            return MarkerLayer.INK
        }
        if (luminance <= 70) {
            return MarkerLayer.INK
        }

        // Near-white / cream disc fill (low chroma, high luminance).
        if (luminance >= 200 && saturation <= 40) {
            return MarkerLayer.FILL
        }
        if (luminance >= 220) {
            return MarkerLayer.FILL
        }

        return MarkerLayer.ORNAMENT
    }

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
