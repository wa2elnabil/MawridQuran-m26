package com.mawrid.quran.ui.components

import android.graphics.Typeface
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.mawrid.quran.R
import com.mawrid.quran.ui.screens.reader.QpcLineView

/**
 * Uses the supplied walnut Surah-list artwork as the actual Surah-name
 * background. The matching portrait/landscape asset is selected from the
 * available banner bounds; the artwork is cropped proportionally, never
 * stretched. Shared by Unicode Mushaf and continuous reading.
 */
@Composable
fun SurahBanner(
    surahNameAr: String,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary,
    textColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onPrimaryContainer,
    headerGlyph: String = "",
    ornamentTypeface: Typeface? = null,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val hPx = with(density) { maxHeight.toPx() }
        val landscape = maxWidth > maxHeight
        val artwork = if (landscape) {
            R.drawable.mawrid_surah_list_landscape_brown
        } else {
            R.drawable.mawrid_surah_list_portrait_brown
        }

        Image(
            painter = painterResource(artwork),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.CenterEnd,
            modifier = Modifier.fillMaxSize()
        )

        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (ornamentTypeface != null && headerGlyph.isNotEmpty()) {
                AndroidView(
                    factory = { ctx -> QpcLineView(ctx) },
                    update = { view ->
                        view.bind(
                            text = headerGlyph,
                            face = ornamentTypeface,
                            textPx = hPx * 0.55f,
                            scaleX = 1f,
                            color = android.graphics.Color.argb(
                                255,
                                (textColor.red * 255).toInt().coerceIn(0, 255),
                                (textColor.green * 255).toInt().coerceIn(0, 255),
                                (textColor.blue * 255).toInt().coerceIn(0, 255)
                            ),
                            onTapOffset = null,
                            opticalEmphasis = true
                        )
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else if (surahNameAr.isNotBlank()) {
                val label =
                    if (surahNameAr.startsWith("سورة")) surahNameAr else "سورة $surahNameAr"
                Text(
                    text = label,
                    fontFamily = QuranTextArtificialBoldFont,
                    fontSize = with(density) { (hPx * 0.34f).toSp() },
                    color = textColor,
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
