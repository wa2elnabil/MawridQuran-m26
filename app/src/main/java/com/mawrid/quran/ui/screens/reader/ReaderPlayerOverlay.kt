package com.mawrid.quran.ui.screens.reader

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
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

    // The overlay owns the drag geometry. The panel follows the finger while
    // dragging, then animates to its expanded/collapsed resting height.
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .align(Alignment.BottomCenter)
            .zIndex(8f)
    ) {
        val density = LocalDensity.current
        val collapsedHeightPx = with(density) { 88.dp.toPx() }
        val expandedHeightPx = with(density) { (maxHeight * 0.88f).toPx() }
        val targetHeight = if (expanded) maxHeight * 0.88f else 88.dp
        val animatedHeight by animateDpAsState(
            targetValue = targetHeight,
            label = "audio-player-height"
        )
        var dragging by remember { mutableStateOf(false) }
        var draggedHeightPx by remember { mutableFloatStateOf(with(density) { animatedHeight.toPx() }) }
        val visibleHeight = if (dragging) with(density) { draggedHeightPx.toDp() } else animatedHeight

        // Consume taps in the uncovered area without dismissing or collapsing
        // the player, and without forwarding them to the Quran reader.
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures { /* intentionally keep player open */ } }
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
            onDragStart = {
                draggedHeightPx = with(density) { visibleHeight.toPx() }
                dragging = true
            },
            onDrag = { deltaY ->
                // Finger moving up (negative delta) makes the panel taller.
                draggedHeightPx = (draggedHeightPx - deltaY)
                    .coerceIn(collapsedHeightPx, expandedHeightPx)
            },
            onDragEnd = { velocityY ->
                val midpoint = (collapsedHeightPx + expandedHeightPx) / 2f
                val shouldExpand = when {
                    velocityY < -900f -> true
                    velocityY > 900f -> false
                    else -> draggedHeightPx >= midpoint
                }
                dragging = false
                if (shouldExpand != expanded) onToggleExpand()
            },
            onHide = onHide,
            onReciter = onReciter,
            onSpeed = onSpeed,
            onPlaybackScope = onPlaybackScope,
            onRepeat = onRepeat,
            onFollow = onFollow,
            modifier = Modifier
                .fillMaxWidth()
                .height(visibleHeight)
        )
    }
}
