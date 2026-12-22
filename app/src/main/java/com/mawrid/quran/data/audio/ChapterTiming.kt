package com.mawrid.quran.data.audio

data class WordSeg(val word: Int, val startMs: Long, val endMs: Long) // word = 1-based Quran.com position

data class AyahTiming(val ayah: Int, val fromMs: Long, val toMs: Long, val words: List<WordSeg>)

/** One continuous surah recording plus published ayah boundaries and (when available) word segments. */
class ChapterTiming(val audioUrl: String, val ayahs: List<AyahTiming>) {

    val hasWordSegments: Boolean get() = ayahs.any { it.words.isNotEmpty() }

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
        var lo = 0
        var hi = ayahs.lastIndex
        var ans = 0
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (ayahs[mid].fromMs <= posMs) { ans = mid; lo = mid + 1 } else hi = mid - 1
        }
        return ayahs[ans]
    }

    /** 0-based word index being recited, or -1 when there are no real segments for this ayah. */
    fun wordAt(t: AyahTiming, posMs: Long): Int {
        if (t.words.isEmpty()) return -1
        var cur = -1
        for (w in t.words) {
            if (posMs >= w.startMs) cur = w.word - 1 else break
        }
        return cur
    }
}
