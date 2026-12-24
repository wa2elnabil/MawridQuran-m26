
package com.mawrid.quran.ui.screens.reader

import android.graphics.Typeface
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun NabatFontTest() {
    val context = LocalContext.current

    val typeface = remember {
        Typeface.createFromAsset(
            context.assets,
            "fonts/MawridNabatQuran-Prototype.ttf"
        )
    }

    val fontFamily = remember(typeface) {
        FontFamily(
            androidx.compose.ui.text.font.AndroidFont(
                typeface,
                androidx.compose.ui.text.font.FontLoadingStrategy.Blocking
            )
        )
    }

    val samples = listOf(
        "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
        "الْحَمْدُ لِلَّهِ رَبِّ الْعَالَمِينَ",
        "الرَّحْمَٰنِ الرَّحِيمِ",
        "مَالِكِ يَوْمِ الدِّينِ",
        "إِيَّاكَ نَعْبُدُ وَإِيَّاكَ نَسْتَعِينُ",
        "اهْدِنَا الصِّرَاطَ الْمُسْتَقِيمَ",
        "وَالضُّحَىٰ وَاللَّيْلِ إِذَا سَجَىٰ"
    )

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            "MAWRID NABAT",
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            "Experimental Quranic font",
            color = MaterialTheme.colorScheme.secondary
        )

        Spacer(Modifier.height(20.dp))

        samples.forEachIndexed { index, sample ->
            Text(
                "Specimen ${index + 1}",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.secondary
            )

            Text(
                text = sample,
                fontFamily = fontFamily,
                fontSize = 30.sp,
                lineHeight = 58.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            )

            HorizontalDivider()
        }

        Spacer(Modifier.height(20.dp))

        Text(
            "Floral ornament glyphs",
            fontWeight = FontWeight.Bold
        )

        Text(
            "\uE000     \uE001     \uE002     \uE003",
            fontFamily = fontFamily,
            fontSize = 65.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
