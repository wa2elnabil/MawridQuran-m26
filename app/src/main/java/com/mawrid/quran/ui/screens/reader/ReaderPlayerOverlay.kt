package com.mawrid.quran.ui.screens.reader

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.zIndex
import com.mawrid.quran.data.entity.SurahEntity
import com.mawrid.quran.domain.model.PlaybackState
import com.mawrid.quran.domain.model.RepeatScope
import com.mawrid.quran.domain.model.RepeatSettings

/**
 * Docked mini-player stays composed while [visible] so collapsing the expanded
 * sheet does not flash an empty gap before the dock returns.
 *
 * Expanded mode is a sheet on top; swipe-down / back docks it again.
 */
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
    onFollow: (Boolean) -> Unit,
    onPlayerInteraction: (Boolean) -> Unit = {}
) {
    if (!visible) return

    BackHandler(enabled = expanded, onBack = onToggleExpand)

    // Always keep the dock under the sheet so docking does not vanish first.
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .align(Alignment.BottomCenter)
            .zIndex(8f)
            // Stay in composition while expanded (invisible) so docking
            // does not unmount/remount and flash empty space.
            .alpha(if (expanded) 0f else 1f)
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
            onDragStart = { onPlayerInteraction(true) },
            onDrag = { onPlayerInteraction(true) },
            onDragEnd = { onPlayerInteraction(false) },
            onHide = onHide,
            onReciter = onReciter,
            onSpeed = onSpeed,
            onPlaybackScope = onPlaybackScope,
            onRepeat = onRepeat,
            onFollow = onFollow,
            expandAsSoonAsThreshold = true,
            showGrabHandle = true,
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (expanded) {
        val sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true
        )

        ModalBottomSheet(
            onDismissRequest = onToggleExpand,
            sheetState = sheetState,
            modifier = Modifier.fillMaxHeight(),
            containerColor = MaterialTheme.colorScheme.background,
            scrimColor = MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f),
            dragHandle = { BottomSheetDefaults.DragHandle() },
            properties = ModalBottomSheetProperties(
                shouldDismissOnBackPress = true
            )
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
                onDragStart = {},
                onDrag = {},
                onDragEnd = {},
                onHide = onHide,
                onReciter = onReciter,
                onSpeed = onSpeed,
                onPlaybackScope = onPlaybackScope,
                onRepeat = onRepeat,
                onFollow = onFollow,
                showGrabHandle = false,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
