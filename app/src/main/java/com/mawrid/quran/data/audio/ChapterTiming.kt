package com.mawrid.quran.data.audio

data class WordSeg(val word: Int, val startMs: Long, val endMs: Long) // word = 1-based Quran.com position

data class AyahTiming(val ayah: Int, val fromMs: Long, val toMs: Long, val words: List<WordSeg>)

/** One continuous surah recording plus published ayah boundaries and (when available) word segments. */
class ChapterTiming(val audioUrl: String, val ayahs: List<AyahTiming>) {

    val hasWordSegments: Boolean get() = ayahs.any { it.words.isNotEmpty() }

    /**
     * Chapter-mode clipping and word sync are safe only when the timing source
     * covers every canonical ayah in order. A partial response must use the
     * per-ayah audio fallback instead of silently mapping missing boundaries to 0.
     */
    fun coversAyahCount(expectedCount: Int): Boolean =
        expectedCount > 0 &&
            ayahs.size == expectedCount &&
            ayahs.indices.all { index -> ayahs[index].ayah == index + 1 }

    fun forAyah(ayah: Int): AyahTiming? = ayahs.firstOrNull { it.ayah == ayah }

    /** Start of an ayah; the first ayah starts at 0 so the isti'adha/basmala before it is heard. */
    fun startOf(ayah: Int): Long {
        val t = forAyah(ayah) ?: return 0L
        return if (ayah == ayahs.first().ayah) 0L else t.fromMs
    }

    /** End of an ayah, or null for the last one (play to the end of the file). */
    fun endOf(ayah: Int): Long? {
        val last = ayahs.last().ayah
        return if (ayah >= last) null else forAyah(ayah)?.toMs
    }

    /** Ayah being recited at an absolute file position. */
    fun ayahAt(posMs: Long): AyahTiming {
        require(ayahs.isNotEmpty()) { "Chapter timing contains no ayahs" }
        var lo = 0
        var hi = ayahs.lastIndex
        var ans = 0
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (ayahs[mid].fromMs <= posMs) {
                ans = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return ayahs[ans]
    }

    /**
     * 0-based word index active at [posMs], or -1 outside every published word interval.
     *
     * Checking endMs matters: without it, the previous word remains highlighted during pauses
     * between segments, which makes the highlight drift from the recitation.
     */
    fun wordAt(t: AyahTiming, posMs: Long): Int {
        val words = t.words
        if (words.isEmpty()) return -1

        var lo = 0
        var hi = words.lastIndex
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val word = words[mid]
            when {
                posMs < word.startMs -> hi = mid - 1
                posMs >= word.endMs -> lo = mid + 1
                else -> return word.word - 1
            }
        }
        return -1
    }
}
