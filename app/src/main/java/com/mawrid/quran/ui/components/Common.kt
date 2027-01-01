
package com.mawrid.quran.ui.components

import android.graphics.Typeface
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mawrid.quran.ui.LocalAppLanguage

/**
 * Unicode Quran UI font: Scheherazade New (SIL OFL 1.1).
 * Full tashkeel coverage including U+065E. No codepoint rewriting.
 */
val QuranTextFont: FontFamily
    @Composable get() {
        val context = LocalContext.current
        return remember(context) {
            FontFamily(
                Typeface.createFromAsset(
                    context.assets,
                    "fonts/ScheherazadeNew-Regular.ttf"
                )
            )
        }
    }

/**
 * Synthetic bold face for continuous Quran reading.
 * Scheherazade New is bundled as Regular only, so Android synthesizes the
 * requested bold style instead of selecting a separate Medium font file.
 */
val QuranTextArtificialBoldFont: FontFamily
    @Composable get() {
        val context = LocalContext.current
        return remember(context) {
            val regular = Typeface.createFromAsset(
                context.assets,
                "fonts/ScheherazadeNew-Regular.ttf"
            )
            FontFamily(Typeface.create(regular, Typeface.BOLD))
        }
    }

/** Arabic UI uses ١٢٣. English UI uses 123. */
@Composable
fun num(n: Int): String =
    digits(n, LocalAppLanguage.current == "ar")

fun digits(n: Int, arabic: Boolean): String =
    if (arabic) toArabicIndic(n) else n.toString()

/** Inline bilingual string: tr("Search", "بحث"). Arabic mode is Arabic only. */
@Composable
fun tr(en: String, ar: String): String =
    if (LocalAppLanguage.current == "ar") ar else en

fun toArabicIndic(n: Int): String {
    val sb = StringBuilder()
    for (c in n.toString()) {
        if (c in '0'..'9') {
            sb.append((0x0660 + (c - '0')).toChar())
        } else {
            sb.append(c)
        }
    }
    return sb.toString()
}

/** Bookmark colour palette; BookmarkEntity.color is an index into this list. */
val BookmarkColors = listOf(
    Color(0xFF2E7D32), // green
    Color(0xFFC62828), // red
    Color(0xFF1565C0), // blue
    Color(0xFFF9A825), // amber
    Color(0xFF6A1B9A), // purple
    Color(0xFF00838F)  // teal
)

@Composable
fun SurahHeaderDecoration(
    name: String,
    arName: String = "",
    surahNumber: Int,
    language: String,
    /** Printed basmala text (from the QPC text), null for surahs that have none printed. */
    basmala: String? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
    ) {
        SurahBanner(
            surahNameAr = arName.ifBlank { name },
            fontSizeScale = 1.15f,
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
        )

        if (basmala != null) {
            Text(
                text = basmala,
                fontSize = 26.sp,
                textAlign = TextAlign.Center,
                fontFamily = QuranTextArtificialBoldFont,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                color = MaterialTheme.colorScheme.primary
            )
        }

        // No "سورة رقم N" under basmala — name is only in the banner / QBSML glyph.
    }
}
