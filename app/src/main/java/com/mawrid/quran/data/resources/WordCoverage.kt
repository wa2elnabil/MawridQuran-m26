package com.mawrid.quran.data.resources

/**
 * Ensures downloaded word glosses align one-to-one with canonical Quran word
 * positions for every ayah. A surah is not considered complete when a word is
 * missing, duplicated, or assigned an unexpected position.
 */
internal object WordCoverage {
    fun isComplete(
        expectedWordCounts: Map<Int, Int>,
        downloadedPositions: Map<Int, List<Int>>
    ): Boolean {
        if (expectedWordCounts.isEmpty()) return false
        if (downloadedPositions.keys != expectedWordCounts.keys) return false

        return expectedWordCounts.all { (ayah, expectedCount) ->
            expectedCount > 0 &&
                downloadedPositions[ayah]?.sorted() == (1..expectedCount).toList()
        }
    }
}
