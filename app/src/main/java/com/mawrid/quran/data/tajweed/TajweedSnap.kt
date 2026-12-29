package com.mawrid.quran.data.tajweed

/**
 * Shaping-only helper: moves tajweed span edges to grapheme/ligature boundaries
 * so Android does not split لا / الله mid-glyph.
 *
 * Does **not** insert, delete, or replace any character in the ayah string.
 * See INTEGRITY.md.
 */

object TajweedSnap {

    private val ALEFS = setOf('ا', 'ٱ', 'أ', 'إ', 'آ')
    private val SILENT_RULES = setOf("lamShamsiyah", "droppedLetter", "hamzatWaslSilent", "idghamBilaGhunnah")

    private class Cluster(val start: Int, var end: Int, val base: Char, var rule: String?)

    fun snap(text: String, spans: List<TajweedSpan>): List<TajweedSpan> {
        if (spans.isEmpty()) return spans
        val ruleAt = arrayOfNulls<String>(text.length)
        for (sp in spans) {
            for (i in maxOf(0, sp.start) until minOf(sp.end, text.length)) ruleAt[i] = sp.rule
        }
        val raw = ArrayList<TajweedSpan>(spans.size)
        var i = 0
        while (i < text.length) {
            if (text[i] == ' ') { i++; continue }
            var j = i
            while (j < text.length && text[j] != ' ') j++
            snapWord(text, i, j, ruleAt, raw)
            i = j
        }
        // merge neighbours that ended up with the same rule
        val out = ArrayList<TajweedSpan>(raw.size)
        for (s in raw) {
            val last = out.lastOrNull()
            if (last != null && last.end == s.start && last.rule == s.rule) out[out.size - 1] = TajweedSpan(last.start, s.end, s.rule)
            else out.add(s)
        }
        return out
    }

    private fun snapWord(text: String, from: Int, to: Int, ruleAt: Array<String?>, out: MutableList<TajweedSpan>) {
        val cl = ArrayList<Cluster>(to - from)
        for (k in from until to) {
            val ch = text[k]
            if (ch.isLetter() && ch != '\u0640') {
                cl.add(Cluster(k, k + 1, ch, ruleAt[k]))
            } else if (cl.isNotEmpty()) {
                val c = cl.last()
                c.end = k + 1
                if (c.rule == null && ruleAt[k] != null) c.rule = ruleAt[k]
            } // marks before the first letter (e.g. a ruku sign) are never coloured
        }
        var a = 0
        while (a < cl.size) {
            var b = a
            while (b + 1 < cl.size && linked(cl, b)) b++
            // one colour for the whole group: prefer a real rule over a silent one, later over earlier
            var chosen: String? = null
            for (k in a..b) {
                val r = cl[k].rule ?: continue
                if (chosen == null || chosen in SILENT_RULES || r !in SILENT_RULES) chosen = r
            }
            if (chosen != null) out.add(TajweedSpan(cl[a].start, cl[b].end, chosen))
            a = b + 1
        }
    }

    /** Must cluster k and k+1 be shaped (and therefore coloured) together? */
    private fun linked(cl: List<Cluster>, k: Int): Boolean {
        val x = cl[k].base
        val y = cl[k + 1].base
        if (x == 'ل' && y in ALEFS) return true                                  // lam + alef
        if (x == 'ل' && y == 'ل' && k + 2 < cl.size && cl[k + 2].base == 'ه') return true   // Allah: lam-lam
        if (x == 'ل' && y == 'ه' && k > 0 && cl[k - 1].base == 'ل') return true             // Allah: lam-heh
        return false
    }
}
