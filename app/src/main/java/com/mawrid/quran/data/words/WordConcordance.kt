package com.mawrid.quran.data.words

import com.mawrid.quran.data.search.QuranIndex
import com.mawrid.quran.util.ArabicNormalizer

/**
 * A Quran occurrence of an exact written word form.
 *
 * This is deliberately a surface-form concordance, not a guessed root index.
 * Root annotations and root concordance are resolved from the bundled local QUL
 * database; this class never opens or depends on an external morphology service.
 */
data class WordOccurrence(
    val surahId: Int,
    val ayahNumber: Int,
    val page: Int,
    val wordPosition: Int,
    val surface: String
)

object WordConcordance {
    private fun key(value: String): String =
        ArabicNormalizer.skeleton2(ArabicNormalizer.fold(value)).trim()

    /**
     * Finds every occurrence of the same normalized surface form.
     * Diacritics and supported orthographic variants are folded by the
     * app's existing ArabicNormalizer; no Quran text is rewritten.
     */
    class Index internal constructor(
        private val occurrencesByForm: Map<String, List<WordOccurrence>>
    ) {
        fun find(surface: String): List<WordOccurrence> {
            val normalized = key(surface)
            return if (normalized.isBlank()) emptyList()
            else occurrencesByForm[normalized].orEmpty()
        }
    }

    /**
     * Builds the normalized-form lookup once. Call on a background dispatcher:
     * it walks the full Quran index and is intentionally not a per-tap operation.
     */
    fun buildIndex(index: QuranIndex): Index {
        val mutable = HashMap<String, MutableList<WordOccurrence>>()
        index.all.forEach { indexed ->
            indexed.wordList.forEachIndexed { wordIndex, candidate ->
                val normalized = key(candidate)
                if (normalized.isNotBlank()) {
                    mutable.getOrPut(normalized) { ArrayList() }.add(
                        WordOccurrence(
                            surahId = indexed.ayah.surahId,
                            ayahNumber = indexed.ayah.ayahNumber,
                            page = indexed.ayah.page,
                            wordPosition = wordIndex + 1,
                            surface = candidate
                        )
                    )
                }
            }
        }
        return Index(mutable.mapValues { (_, occurrences) -> occurrences.toList() })
    }

    /** Convenience API for callers that do not retain a lookup index. */
    fun findExactForm(index: QuranIndex, surface: String): List<WordOccurrence> =
        buildIndex(index).find(surface)
}
