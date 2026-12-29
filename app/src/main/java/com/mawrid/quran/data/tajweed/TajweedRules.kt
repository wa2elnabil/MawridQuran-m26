package com.mawrid.quran.data.tajweed

/**
 * Tajweed rule ids → colours. [readableTajweed] only adjusts palette contrast
 * against the page background; it does not change which letters are tagged.
 */


import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * Quran Tajweed Engine canonical rule palette (data/tajweed-rules.json).
 * Spans are applied directly to the matching engine Uthmani text; no text is rewritten.
 */
object TajweedColors {
    val Silent = Color(0xFFB4B4B4)
    val Ghunnah = Color(0xFF45BC73)
    val IkhfaHeavy = Color(0xFF1FAA94)
    val Iqlab = Color(0xFF75B233)
    val Qalqalah = Color(0xFF78CCF9)
    val Tafkhim = Color(0xFF3B85C2)
    val Madd = Color(0xFFB98C2F)
    val MaddSukoon = Color(0xFFE37935)
    val MaddSeparated = Color(0xFFEB51AA)
    val MaddConnected = Color(0xFFD9453E)
    val MaddNecessary = Color(0xFFAE2517)
    val Default = Color.Unspecified
}

fun colorForRule(rule: String): Color = when (rule) {
    "lamShamsiyah",
    "droppedLetter",
    "hamzatWaslSilent",
    "idghamBilaGhunnah" -> TajweedColors.Silent

    "idghamGhunnah",
    "generalGhunnah",
    "ikhfaaLight" -> TajweedColors.Ghunnah

    "ikhfaaHeavy" -> TajweedColors.IkhfaHeavy
    "iqlaab" -> TajweedColors.Iqlab
    "qalqalah" -> TajweedColors.Qalqalah
    "tafkhim" -> TajweedColors.Tafkhim
    "maddNatural",
    "maddNaturalMiniature" -> TajweedColors.Madd
    "maddSukoon" -> TajweedColors.MaddSukoon
    "maddSeparated" -> TajweedColors.MaddSeparated
    "maddConnected" -> TajweedColors.MaddConnected
    "maddNecessary" -> TajweedColors.MaddNecessary
    else -> TajweedColors.Default
}

/**
 * Tajweed colour that stays readable on the current background: if the palette colour has less than
 * [minContrast]:1 contrast it is darkened (light backgrounds) or lightened (dark backgrounds) until it does.
 * Only the ink shade changes; which letters are coloured never does.
 */
fun readableTajweed(rule: String, background: Color, minContrast: Double = 3.0): Color {
    val c = colorForRule(rule)
    if (c == Color.Unspecified) return c
    fun contrast(a: Color, b: Color): Double {
        val l1 = a.luminance().toDouble() + 0.05
        val l2 = b.luminance().toDouble() + 0.05
        return if (l1 > l2) l1 / l2 else l2 / l1
    }
    if (contrast(c, background) >= minContrast) return c
    val target = if (background.luminance() > 0.5f) Color.Black else Color.White
    var t = 0.1f
    while (t <= 1f) {
        val m = androidx.compose.ui.graphics.lerp(c, target, t)
        if (contrast(m, background) >= minContrast) return m
        t += 0.1f
    }
    return target
}
