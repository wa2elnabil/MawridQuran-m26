package com.mawrid.quran.ui.screens.reader

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.consume
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import com.mawrid.quran.data.entity.SurahEntity
import com.mawrid.quran.domain.model.PlaybackState
import com.mawrid.quran.domain.model.RepeatScope
import com.mawrid.quran.domain.model.RepeatSettings
import kotlin.math.roundToInt

/**
 * One continuous player sheet: the expanded panel starts just below the screen,
 * then follows the dock handle's drag all the way to its expanded position.
 * The dock fades out as the same sheet moves up; there is no second modal sheet
 * to appear after the compact player snaps back.
 */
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

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .align(Alignment.BottomCenter)
            .zIndex(8f)
            .clipToBounds()
    ) {
        val density = LocalDensity.current
        val screenHeightPx = with(density) { maxHeight.toPx() }
        val sheetHeight = maxHeight * 0.85f
        val expandedTopPx = with(density) { (maxHeight - sheetHeight).toPx() }
        val collapsedTopPx = screenHeightPx
        val travelPx = (collapsedTopPx - expandedTopPx).coerceAtLeast(1f)
        val dragThresholdPx = with(density) { 56.dp.toPx() }

        var sheetExpanded by remember { mutableStateOf(expanded) }
        var dragging by remember { mutableStateOf(false) }
        var dragStartedExpanded by remember { mutableStateOf(false) }
        var dragOffsetPx by remember { mutableFloatStateOf(collapsedTopPx) }
        val sheetOffset = remember { Animatable(collapsedTopPx) }

        LaunchedEffect(expanded) {
            sheetExpanded = expanded
        }

        // Cancel settling while the finger is down. On release, snap the
        // animation to the exact drag position, then animate to the chosen end.
        LaunchedEffect(dragging, sheetExpanded, expandedTopPx, collapsedTopPx) {
            if (!dragging) {
                sheetOffset.snapTo(dragOffsetPx)
                sheetOffset.animateTo(
                    if (sheetExpanded) expandedTopPx else collapsedTopPx
                )
            }
        }
        val animatedOffsetPx = sheetOffset.value
        val sheetOffsetPx = if (dragging) dragOffsetPx else animatedOffsetPx
        val reveal = ((collapsedTopPx - sheetOffsetPx) / travelPx).coerceIn(0f, 1f)

        fun finishDrag(velocity: Float) {
            val targetExpanded = if (dragStartedExpanded) {
                // From expanded: a deliberate downward pull docks the player.
                !(dragOffsetPx > expandedTopPx + dragThresholdPx || velocity > 900f)
            } else {
                // From docked: upward movement follows the finger; release or
                // a decisive fling completes the expansion.
                dragOffsetPx < collapsedTopPx - dragThresholdPx || velocity < -900f
            }
            dragging = false
            if (targetExpanded != sheetExpanded) {
                sheetExpanded = targetExpanded
                if (targetExpanded != expanded) onToggleExpand()
            }
            onPlayerInteraction(false)
        }

        BackHandler(enabled = sheetExpanded) {
            sheetExpanded = false
            if (expanded) onToggleExpand()
        }

        // The scrim is intentionally dismissible, matching the previous behavior.
        if (reveal > 0.001f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.32f * reveal))
                    .clickable(enabled = sheetExpanded) {
                        sheetExpanded = false
                        if (expanded) onToggleExpand()
                    }
                    .zIndex(7f)
            )
        }

        // The full-height panel remains the same surface throughout the gesture.
        // At rest it is completely below the viewport; dragging the dock moves
        // this panel upward in lockstep with the user's finger.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(sheetHeight)
                .offset { IntOffset(0, (sheetOffsetPx - expandedTopPx).roundToInt()) }
                .zIndex(9f)
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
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
                onDragStart = {
                    dragging = true
                    dragStartedExpanded = sheetExpanded
                    dragOffsetPx = animatedOffsetPx
                    onPlayerInteraction(true)
                },
                onDrag = { delta ->
                    dragOffsetPx = (dragOffsetPx + delta)
                        .coerceIn(expandedTopPx, collapsedTopPx)
                    onPlayerInteraction(true)
                },
                onDragEnd = ::finishDrag,
                onHide = onHide,
                onReciter = onReciter,
                onSpeed = onSpeed,
                onPlaybackScope = onPlaybackScope,
                onRepeat = onRepeat,
                onFollow = onFollow,
                showGrabHandle = true,
                expandAsSoonAsThreshold = false,
                modifier = Modifier.fillMaxSize()
            )
        }

        // The compact controls sit above the moving sheet only while docked.
        // No clipping on this dock container: its own drag no longer gets cut off.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                // Keep the compact dock physically attached to the rising sheet.
                .offset { IntOffset(0, (sheetOffsetPx - collapsedTopPx).roundToInt()) }
                .alpha(1f - reveal)
                // Alpha only changes drawing; it does not disable hit testing.
                // Once the dock starts moving behind the expanded sheet, consume
                // pointer events so its invisible controls cannot be activated.
                .then(
                    if (!dragging && reveal > 0.001f) {
                        Modifier.pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        }
                    } else {
                        Modifier
                    }
                )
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
                onDragStart = {
                    dragging = true
                    dragStartedExpanded = false
                    dragOffsetPx = animatedOffsetPx
                    onPlayerInteraction(true)
                },
                onDrag = { delta ->
                    dragOffsetPx = (dragOffsetPx + delta)
                        .coerceIn(expandedTopPx, collapsedTopPx)
                    onPlayerInteraction(true)
                },
                onDragEnd = ::finishDrag,
                onHide = onHide,
                onReciter = onReciter,
                onSpeed = onSpeed,
                onPlaybackScope = onPlaybackScope,
                onRepeat = onRepeat,
                onFollow = onFollow,
                expandAsSoonAsThreshold = false,
                showGrabHandle = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
