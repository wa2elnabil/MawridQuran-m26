package com.mawrid.quran.ui.screens.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import com.mawrid.quran.domain.model.PlaybackState
import com.mawrid.quran.domain.model.RepeatSettings

@Composable
internal fun BoxScope.ReaderPlayerOverlay(
    visible: Boolean,
    state: PlaybackState,
    surahTitle: String,
    ayahCount: Int,
    currentAyah: Int,
    reciterId: String,
    expanded: Boolean,
    repeat: RepeatSettings,
    followAlong: Boolean,
    onOpenPlayingLocation: () -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onReplay: () -> Unit,
    onStop: () -> Unit,
    onToggleExpand: () -> Unit,
    onHide: () -> Unit,
    onReciter: (String) -> Unit,
    onSpeed: (Float) -> Unit,
    onRepeat: (RepeatSettings) -> Unit,
    onFollow: (Boolean) -> Unit,
    onSeek: (Long) -> Unit
) {
    if (!visible) return

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .align(Alignment.BottomCenter)
            .zIndex(8f)
    ) {
        PlayerPanel(
            state = state,
            surahTitle = surahTitle,
            ayahCount = ayahCount,
            currentAyah = currentAyah,
            reciterId = reciterId,
            expanded = expanded,
            repeat = repeat,
            followAlong = followAlong,
            onOpenPlayingLocation = onOpenPlayingLocation,
            onPlayPause = onPlayPause,
            onPrev = onPrevious,
            onNext = onNext,
            onReplay = onReplay,
            onStop = onStop,
            onToggleExpand = onToggleExpand,
            onHide = onHide,
            onReciter = onReciter,
            onSpeed = onSpeed,
            onRepeat = onRepeat,
            onFollow = onFollow,
            onSeek = onSeek,
            modifier = Modifier.fillMaxWidth()
        )
    }
}