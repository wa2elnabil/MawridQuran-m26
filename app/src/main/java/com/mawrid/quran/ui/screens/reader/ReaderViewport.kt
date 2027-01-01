
package com.mawrid.quran.ui.screens.reader

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.mawrid.quran.data.entity.SurahEntity
import com.mawrid.quran.data.mushaf.MadinahPack
import com.mawrid.quran.data.mushaf.MushafLayout
import com.mawrid.quran.data.mushaf.OrnamentFonts
import com.mawrid.quran.data.repository.QuranRepository
import com.mawrid.quran.data.search.QuranIndex
import com.mawrid.quran.data.tajweed.TajweedRepository
import com.mawrid.quran.domain.model.PlaybackState
import com.mawrid.quran.domain.model.ReaderMode
import com.mawrid.quran.ui.components.tr
import kotlinx.coroutines.delay

@Composable
internal fun ReaderViewport(
    mode: ReaderMode,
    showFontSlider: Boolean,
    fontSize: Float,
    onFontSizeChange: (Float) -> Unit,
    loadError: String?,
    index: QuranIndex?,
    layout: MushafLayout?,
    anchorPage: Int,
    surahs: Map<Int, SurahEntity>,
    language: String,
    anchorSurah: Int,
    anchorAyah: Int,
    jumpTick: Int,
    tajweed: Boolean,
    tajweedRepository: TajweedRepository,
    madinahPack: MadinahPack,
    ornamentFonts: OrnamentFonts,
    pageFontOn: Boolean,
    playback: PlaybackState,
    playingKey: Int,
    follow: Boolean,
    highlight: Color,
    playbackAyahColor: Color,
    playbackWordColor: Color,
    tints: Map<Int, Color>,
    repository: QuranRepository,
    translations: Map<Int, String>,
    translationOn: Boolean,
    onAnchor: (Int, Int) -> Unit,
    onWordTap: (Int, Int, Int) -> Unit,
    onEmptyTap: () -> Unit,
    onGoSurah: (Int) -> Unit
) {
    var readingTouchTick by remember { mutableIntStateOf(0) }
    var fontControlVisible by remember { mutableStateOf(true) }
    val fontControlAlpha by animateFloatAsState(
        targetValue = if (fontControlVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "continuousFontControlAlpha"
    )

    LaunchedEffect(readingTouchTick, mode) {
        if (mode == ReaderMode.AYAH_SCROLL) {
            fontControlVisible = true
            delay(2_000L)
            fontControlVisible = false
        }
    }

    Column(Modifier.fillMaxSize()) {
        // Continuous ayah reading always keeps its typography control visible.
        // In page mode, expose it only on demand and only for the Unicode renderer.
        if (
            showFontSlider && mode == ReaderMode.MUSHAF_PAGE && !pageFontOn
        ) {
            ReaderFontSizeControl(
                fontSize = fontSize,
                onFontSizeChange = onFontSizeChange
            )
        }

        when {
            loadError != null -> {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(20.dp)
                ) {
                    Text(
                        tr(
                            "Unable to load the Quran reader",
                            "تعذّر تحميل قارئ القرآن"
                        ),
                        style = MaterialTheme.typography.titleMedium
                    )

                    Text(
                        loadError,
                        modifier = Modifier.padding(top = 12.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )

                    Text(
                        tr(
                            "Technical details were written to Logcat under MawridReader.",
                            "تم تسجيل التفاصيل التقنية في سجل Logcat تحت الاسم MawridReader."
                        ),
                        modifier = Modifier.padding(top = 12.dp),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            index == null || layout == null -> {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            mode == ReaderMode.MUSHAF_PAGE -> {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    MadinahPager(
                        index = index,
                        layout = layout,
                        surahs = surahs,
                        language = language,
                        startPage = anchorPage,
                        jumpTick = jumpTick,
                        anchorSurah = anchorSurah,
                        anchorAyah = anchorAyah,
                        tajweed = tajweed,
                        tajweedRepo = tajweedRepository,
                        madinahPack = madinahPack,
                        ornamentFonts = ornamentFonts,
                        pageFontOn = pageFontOn,
                        fontSizeSp = fontSize,
                        playback = playback,
                        playingKey = playingKey,
                        follow = follow,
                        highlight = highlight,
                        playbackAyahColor = playbackAyahColor,
                        playbackWordColor = playbackWordColor,
                        tints = tints,
                        onAnchor = onAnchor,
                        onWordTap = onWordTap,
                        onEmptyTap = onEmptyTap
                    )
                }
            }

            else -> {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .pointerInput(mode) {
                            awaitPointerEventScope {
                                while (true) {
                                    awaitPointerEvent(PointerEventPass.Initial)
                                    readingTouchTick++
                                }
                            }
                        }
                ) {
                    AyahListReader(
                        repository = repository,
                        index = index,
                        surahs = surahs,
                        language = language,
                        anchorSurah = anchorSurah,
                        anchorAyah = anchorAyah,
                        jumpTick = jumpTick,
                        fontSizeSp = fontSize,
                        tajweed = tajweed,
                        tajweedRepo = tajweedRepository,
                        playback = playback,
                        follow = follow,
                        highlight = highlight,
                        tints = tints,
                        translations = translations,
                        translationOn = translationOn,
                        onAnchor = onAnchor,
                        onGoSurah = onGoSurah,
                        onTap = onWordTap,
                        onEmptyTap = onEmptyTap
                    )

                    if (fontControlVisible || fontControlAlpha > 0.01f) {
                        Box(
                            Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 8.dp)
                                .graphicsLayer { alpha = fontControlAlpha }
                        ) {
                            ReaderFontSizeControl(
                                fontSize = fontSize,
                                onFontSizeChange = onFontSizeChange,
                                vertical = true
                            )
                        }
                    }
                }
            }
        }
    }
}
