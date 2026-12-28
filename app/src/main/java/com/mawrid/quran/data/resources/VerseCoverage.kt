package com.mawrid.quran.data.resources

/**
 * Guards "download complete" state against missing, duplicated, or unexpected
 * verse rows. Expected IDs come from the canonical local Quran database.
 */
internal object VerseCoverage {
    fun isComplete(expectedAyahs: Set<Int>, downloadedAyahs: List<Int>): Boolean =
        expectedAyahs.isNotEmpty() &&
            downloadedAyahs.size == expectedAyahs.size &&
            downloadedAyahs.toSet() == expectedAyahs
}
