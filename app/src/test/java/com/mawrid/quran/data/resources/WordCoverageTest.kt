package com.mawrid.quran.data.resources

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WordCoverageTest {

    @Test
    fun acceptsExactCanonicalPositionsForEveryAyah() {
        assertTrue(
            WordCoverage.isComplete(
                expectedWordCounts = mapOf(1 to 2, 2 to 3),
                downloadedPositions = mapOf(1 to listOf(1, 2), 2 to listOf(3, 1, 2))
            )
        )
    }

    @Test
    fun rejectsMissingWordPosition() {
        assertFalse(
            WordCoverage.isComplete(
                mapOf(1 to 3),
                mapOf(1 to listOf(1, 3))
            )
        )
    }

    @Test
    fun rejectsDuplicateWordPosition() {
        assertFalse(
            WordCoverage.isComplete(
                mapOf(1 to 2),
                mapOf(1 to listOf(1, 1, 2))
            )
        )
    }

    @Test
    fun rejectsMissingOrUnexpectedAyah() {
        assertFalse(
            WordCoverage.isComplete(
                mapOf(1 to 1, 2 to 1),
                mapOf(1 to listOf(1))
            )
        )
        assertFalse(
            WordCoverage.isComplete(
                mapOf(1 to 1),
                mapOf(1 to listOf(1), 2 to listOf(1))
            )
        )
    }

    @Test
    fun rejectsEmptyOrInvalidExpectedCounts() {
        assertFalse(WordCoverage.isComplete(emptyMap(), emptyMap()))
        assertFalse(
            WordCoverage.isComplete(
                mapOf(1 to 0),
                mapOf(1 to emptyList())
            )
        )
    }
}
