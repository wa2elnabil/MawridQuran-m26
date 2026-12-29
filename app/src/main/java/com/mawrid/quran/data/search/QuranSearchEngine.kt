package com.mawrid.quran.data.search

import com.mawrid.quran.util.ArabicNormalizer

enum class MatchTier {
    /** Phrase found with the same letters (tashkeel ignored). */
    EXACT,
    /** Phrase found when alef is ignored (العالمين finds العَٰلَمِينَ). */
    SPELLING,
    /** Every typed word is inside the ayah, in any order / any position. */
    ALL_WORDS,
    /** Phrase found when alef/waw/ya are ignored (الصلاة finds ٱلصَّلَوٰةَ, الربا finds ٱلرِّبَوٰا). */
    SIMILAR
}

class SearchHit(
    val indexed: IndexedAyah,
    val tier: MatchTier,
    /** token indexes (inside the ayah text) that matched, for highlighting */
    val matchedTokens: Set<Int>
)

class SearchResult(
    val query: String,
    val hits: List<SearchHit>
) {
    fun count(tier: MatchTier) = hits.count { it.tier == tier }
}

/**
 * Searches the complete in-memory [QuranIndex]. There is NO result limit: every ayah that matches
 * on any tier is returned, ordered by tier then mushaf order.
 */
object QuranSearchEngine {

    fun search(index: QuranIndex, rawQuery: String): SearchResult {
        val q1 = ArabicNormalizer.fold(rawQuery)
        if (q1.isBlank()) return SearchResult(rawQuery, emptyList())
        val q2 = ArabicNormalizer.skeleton1(q1)
        val q3 = ArabicNormalizer.skeleton2(q1)
        val qWords2 = q1.split(' ').map { ArabicNormalizer.skeleton1(it) }.filter { it.isNotEmpty() }

        val hits = ArrayList<SearchHit>(256)
        for (ia in index.all) {
            var tier: MatchTier? = null
            var tokens: Set<Int> = emptySet()

            // 1) exact folded phrase
            phrase(ia.j1, q1)?.let { pos ->
                tier = MatchTier.EXACT
                tokens = tokensAt(ia.j1, pos, q1.length)
            }
            // 2) alef-insensitive phrase
            if (tier == null && q2.isNotEmpty()) {
                phrase(ia.j2, q2)?.let { pos ->
                    tier = MatchTier.SPELLING
                    tokens = tokensAt(ia.j2, pos, q2.length)
                }
            }
            // 3) all typed words somewhere in the ayah
            if (tier == null && qWords2.size > 1) {
                val found = HashSet<Int>()
                var ok = true
                for (qw in qWords2) {
                    // Repeated query words must match distinct tokens.
                    val matching = ia.k2.indices.filter { ia.k2[it] == qw }
                    val need = qWords2.count { it == qw }
                    if (matching.size < need) { ok = false; break }
                    found.addAll(matching)
                }
                if (ok) { tier = MatchTier.ALL_WORDS; tokens = found }
            }
            // 4) similar spelling (و ي ا ignored), only when enough letters remain to be meaningful
            if (tier == null && q3.length >= 3) {
                var from = 0
                while (true) {
                    val pos = ia.j3.indexOf(q3, from)
                    if (pos < 0) break
                    if (coverageOk(ia.j3, pos, q3.length)) {
                        tier = MatchTier.SIMILAR
                        tokens = tokensAt(ia.j3, pos, q3.length)
                        break
                    }
                    from = pos + 1
                }
            }
            tier?.let { hits.add(SearchHit(ia, it, tokens)) }
        }
        hits.sortWith(
            compareBy<SearchHit> { it.tier.ordinal }
                .thenBy { it.indexed.ayah.surahId }
                .thenBy { it.indexed.ayah.ayahNumber }
        )
        return SearchResult(rawQuery, hits)
    }

    /** Every token touched by the match must be covered at least 60% (avoids "من" inside "المسجد"). */
    private fun coverageOk(joined: String, start: Int, len: Int): Boolean {
        val end = start + len
        var pos = 0
        for (t in joined.split(' ')) {
            val ts = pos
            val te = pos + t.length
            val ov = maxOf(0, minOf(te, end) - maxOf(ts, start))
            if (ov > 0 && t.isNotEmpty() && ov.toFloat() / t.length < 0.6f) return false
            pos = te + 1
        }
        return true
    }

    /**
     * Match a complete token or phrase. Substring matches inside a longer Arabic
     * word are misleading (for example, searching "من" must not match "المنافقون").
     * Indexed tokens are joined with one ASCII space, so spaces are the only
     * valid boundaries in the normalized search representation.
     */
    private fun phrase(haystack: String, needle: String): Int? {
        if (needle.isEmpty()) return null
        var from = 0
        while (from <= haystack.length - needle.length) {
            val start = haystack.indexOf(needle, from)
            if (start < 0) return null
            val end = start + needle.length
            val startsAtBoundary = start == 0 || haystack[start - 1] == ' '
            val endsAtBoundary = end == haystack.length || haystack[end] == ' '
            if (startsAtBoundary && endsAtBoundary) return start
            from = start + 1
        }
        return null
    }

    /** Which tokens overlap the matched character span (tokens are joined by single spaces). */
    private fun tokensAt(joined: String, start: Int, len: Int): Set<Int> {
        val out = HashSet<Int>()
        var tok = 0
        var i = 0
        val end = start + len
        while (i < joined.length) {
            if (joined[i] == ' ') { tok++; i++; continue }
            if (i in start until end) out.add(tok)
            i++
        }
        // a phrase can start exactly on a space boundary; make sure at least one token is returned
        if (out.isEmpty()) out.add(0)
        return out
    }
}
