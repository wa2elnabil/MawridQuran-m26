package com.mawrid.quran.ui.screens.reader

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.dp
import com.mawrid.quran.domain.model.PlaybackState
import com.mawrid.quran.data.entity.SurahEntity
import com.mawrid.quran.domain.model.RepeatScope
import com.mawrid.quran.domain.model.RepeatSettings

@Composable
internal fun BoxScope.ReaderPlayerOverlay(
    visible: Boolean,
    state: PlaybackState,
    surahTitle: String,
    surahList: List<SurahEntity>,
    selectedSurahId: Int,
    selectedSurahTitle: String,
    hasPendingSelection: Boolean,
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
    onPreviousSurah: () -> Unit,
    onNextSurah: () -> Unit,
    onSelectSurah: (Int) -> Unit,
    onReplay: () -> Unit,
    onStop: () -> Unit,
    onToggleExpand: () -> Unit,
    onHide: () -> Unit,
    onReciter: (String) -> Unit,
    onSpeed: (Float) -> Unit,
    onPlaybackScope: (RepeatScope) -> Unit,
    onRepeat: (RepeatSettings) -> Unit,
    onFollow: (Boolean) -> Unit
) {
    if (!visible) return

    BackHandler(enabled = expanded, onBack = onToggleExpand)

    // Keep one PlayerPanel instance alive. Only its height and internal layout
    // change, so expanding/collapsing never removes a sheet and recreates a dock.
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .align(Alignment.BottomCenter)
            .zIndex(8f)
    ) {
        val targetHeight = if (expanded) maxHeight * 0.88f else 88.dp
        val panelHeight by animateDpAsState(
            targetValue = targetHeight,
            label = "audio-player-height"
        )

        PlayerPanel(
            state = state,
            surahTitle = surahTitle,
            surahList = surahList,
            selectedSurahId = selectedSurahId,
            selectedSurahTitle = selectedSurahTitle,
            hasPendingSelection = hasPendingSelection,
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
            onPreviousSurah = onPreviousSurah,
            onNextSurah = onNextSurah,
            onSelectSurah = onSelectSurah,
            onReplay = onReplay,
            onStop = onStop,
            onToggleExpand = onToggleExpand,
            onHide = onHide,
            onReciter = onReciter,
            onSpeed = onSpeed,
            onPlaybackScope = onPlaybackScope,
            onRepeat = onRepeat,
            onFollow = onFollow,
            modifier = Modifier
                .fillMaxWidth()
                .height(panelHeight)
        )
    }
}
