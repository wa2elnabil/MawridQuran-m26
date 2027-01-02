package com.mawrid.quran.ui.screens.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.dp
import com.mawrid.quran.domain.model.PlaybackState
import com.mawrid.quran.data.entity.SurahEntity
import com.mawrid.quran.domain.model.RepeatScope
import com.mawrid.quran.domain.model.RepeatSettings

@OptIn(ExperimentalMaterial3Api::class)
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

    if (expanded) {
        val sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { it != androidx.compose.material3.SheetValue.Hidden }
        )
        ModalBottomSheet(
            onDismissRequest = onToggleExpand,
            sheetState = sheetState,
            modifier = Modifier.fillMaxHeight(),
            containerColor = Color.Transparent,
            dragHandle = null
        ) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(top = maxHeight * 0.15f)
                ) {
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
                        expanded = true,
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
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    )
                }
            }
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .zIndex(8f)
        ) {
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
                expanded = false,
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
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
