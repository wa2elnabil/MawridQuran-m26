package com.mawrid.quran.ui.screens.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Surface
import com.mawrid.quran.ui.theme.GoldAntique
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mawrid.quran.domain.model.PlaybackState
import com.mawrid.quran.data.entity.SurahEntity
import com.mawrid.quran.domain.model.Reciter
import com.mawrid.quran.domain.model.RepeatScope
import com.mawrid.quran.domain.model.RepeatSettings
import com.mawrid.quran.domain.model.RepeatMode
import com.mawrid.quran.ui.LocalAppLanguage
import com.mawrid.quran.ui.components.digits
import com.mawrid.quran.ui.components.MawridTopRule
import com.mawrid.quran.ui.components.tr
import kotlin.math.roundToInt

/**
 * Player docked on the Quran page.
 *
 * Dragging the dock handle upward opens the full player.
 * Expanded controls include reciter selection, speed, repeat settings,
 * and follow-along.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerPanel(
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
    onPlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onPreviousSurah: () -> Unit,
    onNextSurah: () -> Unit,
    onSelectSurah: (Int) -> Unit,
    onReplay: () -> Unit = {},
    onStop: () -> Unit,
    onToggleExpand: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: (Float) -> Unit,
    onHide: () -> Unit,
    /** Jump the reader to the ayah currently in the player session. */
    onOpenPlayingLocation: () -> Unit = {},
    onReciter: (String) -> Unit,
    onSpeed: (Float) -> Unit,
    onPlaybackScope: (RepeatScope) -> Unit,
    onRepeat: (RepeatSettings) -> Unit,
    onFollow: (Boolean) -> Unit,
    /** When false (expanded sheet), hide the local pill — sheet has its own handle. */
    showGrabHandle: Boolean = true,
    /** Expand as soon as the upward threshold is crossed, not only on finger-up. */
    expandAsSoonAsThreshold: Boolean = false,
    modifier: Modifier = Modifier
) {
    val ar = LocalAppLanguage.current == "ar"
    val reciter = Reciter.byId(reciterId)
    val density = LocalDensity.current
    var handleDragDistance by remember { mutableFloatStateOf(0f) }
    var expandTriggered by remember { mutableStateOf(false) }

    var menu by remember { mutableStateOf(false) }
    var showSurahPicker by remember { mutableStateOf(false) }

    val layoutDir = if (ar) LayoutDirection.Rtl else LayoutDirection.Ltr

    // Vertical drag:
    //  - negative Y (pull up) → expand full player
    //  - positive Y (push down) past threshold → hide/dock away
    // Drag is attached to a tall full-width handle so it is easy to grab;
    // transport buttons stay outside the drag zone so taps stay reliable.
    val expandPullPx = with(density) { 56.dp.toPx() }
    val hidePushPx = with(density) { 72.dp.toPx() }
    val maxPullUpPx = with(density) { 280.dp.toPx() }
    val maxPushDownPx = with(density) { 160.dp.toPx() }

    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .offset {
                    IntOffset(
                        0,
                        if (expanded) 0 else handleDragDistance.roundToInt()
                    )
                },
            tonalElevation = 4.dp,
            shadowElevation = 6.dp,
            shape = if (expanded) {
                androidx.compose.foundation.shape.RoundedCornerShape(
                    topStart = 24.dp,
                    topEnd = 24.dp
                )
            } else {
                MaterialTheme.shapes.large
            },
            border = BorderStroke(1.dp, GoldAntique.copy(alpha = 0.30f)),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(if (expanded) Modifier.fillMaxSize() else Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (!expanded) {
                                Modifier.draggable(
                                    orientation = Orientation.Vertical,
                                    state = rememberDraggableState { delta ->
                                        handleDragDistance = (handleDragDistance + delta)
                                            .coerceIn(-maxPullUpPx, maxPushDownPx)
                                        onDrag(delta)
                                        if (
                                            expandAsSoonAsThreshold &&
                                            !expandTriggered &&
                                            handleDragDistance <= -expandPullPx
                                        ) {
                                            expandTriggered = true
                                            handleDragDistance = 0f
                                            onToggleExpand()
                                        }
                                    },
                                    onDragStarted = {
                                        handleDragDistance = 0f
                                        expandTriggered = false
                                        onDragStart()
                                    },
                                    onDragStopped = { velocity ->
                                        val pulledUp =
                                            !expandTriggered && (
                                                handleDragDistance <= -expandPullPx ||
                                                    velocity <= -900f
                                            )
                                        val pushedDown =
                                            !expandTriggered && (
                                                handleDragDistance >= hidePushPx ||
                                                    velocity >= 900f
                                            )
                                        when {
                                            pulledUp -> onToggleExpand()
                                            pushedDown -> onHide()
                                            else -> Unit
                                        }
                                        onDragEnd(velocity)
                                        handleDragDistance = 0f
                                        expandTriggered = false
                                    }
                                )
                            } else {
                                Modifier
                            }
                        )
                        .clickable(
                            enabled = !expanded,
                            onClick = onToggleExpand
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (showGrabHandle) {
                        MawridTopRule()
                        Box(
                            Modifier
                                .padding(top = 12.dp, bottom = 10.dp)
                                .size(width = 48.dp, height = 5.dp)
                                .clip(CircleShape)
                                .background(
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                )
                        )
                        if (!expanded) {
                            Text(
                                tr(
                                    "Pull up for more · push down to hide",
                                    "اسحب للأعلى للمزيد · للأسفل للإخفاء"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                    alpha = 0.75f
                                ),
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                    }
                }

                if (!expanded) {
                // Transport controls stay in a stable visual order:
                // previous | play | next.
                // Arabic uses the opposite skip-arrow artwork.
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompositionLocalProvider(
                        LocalLayoutDirection provides LayoutDirection.Ltr
                    ) {
                        IconButton(onClick = onPrev) {
                            Icon(
                                imageVector = if (ar) {
                                    Icons.Default.SkipNext
                                } else {
                                    Icons.Default.SkipPrevious
                                },
                                contentDescription = tr(
                                    "Previous ayah",
                                    "الآية السابقة"
                                )
                            )
                        }

                        IconButton(onClick = onPlayPause) {
                            if (state.isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = if (state.isPlaying && !hasPendingSelection) {
                                        Icons.Default.Pause
                                    } else {
                                        Icons.Default.PlayArrow
                                    },
                                    contentDescription = tr(
                                        "Play / pause",
                                        "تشغيل / إيقاف"
                                    ),
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }

                        IconButton(onClick = onNext) {
                            Icon(
                                imageVector = if (ar) {
                                    Icons.Default.SkipPrevious
                                } else {
                                    Icons.Default.SkipNext
                                },
                                contentDescription = tr(
                                    "Next ayah",
                                    "الآية التالية"
                                )
                            )
                        }
                    }

                    IconButton(onClick = onReplay) {
                        Icon(
                            Icons.Default.Replay,
                            contentDescription = tr(
                                "Replay ayah",
                                "إعادة الآية"
                            )
                        )
                    }

                    // Primary tap: go to the playing ayah in the reader.
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(
                                    onClick = {
                                        if (hasPendingSelection) {
                                            onToggleExpand()
                                        } else if (state.hasSession) {
                                            onOpenPlayingLocation()
                                        } else {
                                            onToggleExpand()
                                        }
                                    }
                                )
                        ) {
                            Text(
                                text = if (hasPendingSelection) {
                                    selectedSurahTitle
                                } else if (state.hasSession) {
                                    "$surahTitle · ${tr("Ayah", "آية")} ${digits(state.ayahNumber, ar)}"
                                } else {
                                    surahTitle
                                },
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                color = if (state.isPlaying && !hasPendingSelection) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )

                            Text(
                                text = if (hasPendingSelection) tr("Selected · open player to start", "تم الاختيار · افتح المشغل للبدء") else statusLine(state, reciter, ar),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1
                            )
                        }
                    }

                    IconButton(onClick = onHide) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = tr(
                                "Hide player",
                                "إخفاء المشغّل"
                            )
                        )
                    }
                }

                } else {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("Audio player", "مشغل الصوتيات"), style = MaterialTheme.typography.titleMedium)
                            Text(tr("Recitation controls and settings", "التحكم في التلاوة وإعداداتها"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = onToggleExpand) {
                            Icon(
                                Icons.Default.Remove,
                                contentDescription = tr("Dock player", "طيّ المشغّل")
                            )
                        }
                        IconButton(onClick = onHide) {
                            Icon(Icons.Default.Close, contentDescription = tr("Hide player", "إخفاء المشغل"))
                        }
                    }
                }

                if (expanded) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (ar) {
                                // In Arabic, the next-Surah control is physically leftmost.
                                IconButton(onClick = onNextSurah) {
                                    Icon(Icons.Default.SkipPrevious,
                                        contentDescription = tr("Next Surah", "السورة التالية"))
                                }
                                IconButton(onClick = onNext) {
                                    Icon(Icons.Default.SkipPrevious,
                                        contentDescription = tr("Next Ayah", "الآية التالية"))
                                }
                            } else {
                                IconButton(onClick = onPreviousSurah) {
                                    Icon(Icons.Default.SkipPrevious,
                                        contentDescription = tr("Previous Surah", "السورة السابقة"))
                                }
                                IconButton(onClick = onPrev) {
                                    Icon(Icons.Default.SkipPrevious,
                                        contentDescription = tr("Previous Ayah", "الآية السابقة"))
                                }
                            }

                            IconButton(onClick = onPlayPause) {
                                if (state.isLoading) CircularProgressIndicator(Modifier.size(30.dp), strokeWidth = 2.dp)
                                else Icon(
                                    if (state.isPlaying && !hasPendingSelection) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (hasPendingSelection) tr("Play selected Surah", "تشغيل السورة المختارة") else tr("Play or pause", "تشغيل أو إيقاف"),
                                    modifier = Modifier.size(38.dp)
                                )
                            }

                            if (ar) {
                                IconButton(onClick = onPrev) {
                                    Icon(Icons.Default.SkipNext,
                                        contentDescription = tr("Previous Ayah", "الآية السابقة"))
                                }
                                IconButton(onClick = onPreviousSurah) {
                                    Icon(Icons.Default.SkipNext,
                                        contentDescription = tr("Previous Surah", "السورة السابقة"))
                                }
                            } else {
                                IconButton(onClick = onNext) {
                                    Icon(Icons.Default.SkipNext,
                                        contentDescription = tr("Next Ayah", "الآية التالية"))
                                }
                                IconButton(onClick = onNextSurah) {
                                    Icon(Icons.Default.SkipNext,
                                        contentDescription = tr("Next Surah", "السورة التالية"))
                                }
                            }

                            IconButton(onClick = onReplay) {
                                Icon(Icons.Default.Replay, contentDescription = tr("Replay", "إعادة"))
                            }
                        }
                    }
                }

                if (expanded) {
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(tr("Now playing", "يُشغّل الآن"),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text(
                                    if (state.hasSession) surahTitle else tr("Nothing is playing", "لا يوجد تشغيل حالي"),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    if (state.hasSession) "${tr("Ayah", "آية")} ${digits(state.ayahNumber, ar)} · ${statusLine(state, reciter, ar)}"
                                    else tr("Choose a Surah below to prepare playback.", "اختر سورة بالأسفل لتجهيز التشغيل."),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                if (state.hasSession) {
                                    Text(tr("Go to playing ayah", "الانتقال إلى الآية الحالية"),
                                        modifier = Modifier.clickable(onClick = onOpenPlayingLocation).padding(top = 4.dp),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(tr("Selected for playback", "السورة المختارة للتشغيل"),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(selectedSurahTitle, style = MaterialTheme.typography.titleLarge)
                                        Text(tr("Starts from Ayah 1 · Selection does not start audio", "تبدأ من الآية ١ · الاختيار لا يبدأ الصوت"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    OutlinedButton(onClick = { showSurahPicker = true }) {
                                        Text(tr("Choose Surah", "اختيار سورة"))
                                    }
                                }
                                if (hasPendingSelection && state.hasSession) {
                                    Text(tr("The current recitation continues until you press Play.", "تستمر التلاوة الحالية حتى تضغط تشغيل."),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }


                        ExposedDropdownMenuBox(
                            expanded = menu,
                            onExpandedChange = { menu = it }
                        ) {
                            OutlinedTextField(
                                value = if (ar) {
                                    reciter.nameAr
                                } else {
                                    reciter.nameEn
                                },
                                onValueChange = {},
                                readOnly = true,
                                singleLine = true,
                                label = {
                                    Text(tr("Reciter", "القارئ"))
                                },
                                modifier = Modifier
                                    .menuAnchor()
                                    .fillMaxWidth(),
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(
                                        menu
                                    )
                                }
                            )

                            ExposedDropdownMenu(
                                expanded = menu,
                                onDismissRequest = { menu = false }
                            ) {
                                Reciter.ALL.forEach { item ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (ar) item.nameAr
                                                else item.nameEn
                                            )
                                        },
                                        onClick = {
                                            onReciter(item.id)
                                            menu = false
                                        }
                                    )
                                }
                            }
                        }

                        Label(tr("Speed", "السرعة"))

                        ChipRow {
                            listOf(
                                0.75f,
                                1f,
                                1.25f,
                                1.5f,
                                2f
                            ).forEach { speed ->
                                FilterChip(
                                    selected = state.speed == speed,
                                    onClick = {
                                        onSpeed(speed)
                                    },
                                    label = {
                                        Text("${speed}x")
                                    }
                                )
                            }
                        }

                        Label(tr("Playback scope", "نطاق التشغيل"))
                        ChipRow {
                            listOf(
                                RepeatScope.WORD to tr("Word", "كلمة"),
                                RepeatScope.AYAH to tr("Ayah", "آية"),
                                RepeatScope.RANGE to tr("Range", "نطاق"),
                                RepeatScope.SURAH to tr("Surah", "سورة"),
                                RepeatScope.JUZ to tr("Juz", "جزء")
                            ).forEach { (selectedScope, label) ->
                                FilterChip(
                                    selected = repeat.scope == selectedScope,
                                    enabled = selectedScope != RepeatScope.WORD || state.activeWord >= 0,
                                    onClick = { onPlaybackScope(selectedScope) },
                                    label = { Text(label) }
                                )
                            }
                        }
                        if (repeat.scope == RepeatScope.RANGE) {
                            Stepper(tr("From ayah", "من آية"), repeat.rangeStart, 1, repeat.rangeEnd) {
                                onRepeat(repeat.copy(rangeStart = it))
                            }
                            Stepper(tr("To ayah", "إلى آية"), repeat.rangeEnd, repeat.rangeStart, ayahCount) {
                                onRepeat(repeat.copy(rangeEnd = it))
                            }
                            OutlinedButton(onClick = {
                                val current = currentAyah.coerceIn(1, ayahCount)
                                onRepeat(repeat.copy(rangeStart = current,
                                    rangeEnd = maxOf(current, repeat.rangeEnd).coerceIn(current, ayahCount)))
                            }) { Text(tr("Start at current ayah", "ابدأ من الآية الحالية")) }
                        }
                        Label(tr("Repeat", "التكرار"))
                        ChipRow {
                            listOf(
                                RepeatMode.OFF to tr("Off", "إيقاف"),
                                RepeatMode.EACH_AYAH to tr("Each Ayah", "كل آية"),
                                RepeatMode.CURRENT_SCOPE to tr("Current Scope", "النطاق الحالي")
                            ).forEach { (mode, label) ->
                                FilterChip(
                                    selected = repeat.mode == mode,
                                    enabled = !(repeat.scope == RepeatScope.WORD && mode == RepeatMode.EACH_AYAH),
                                    onClick = { onRepeat(repeat.copy(mode = mode, count = if (mode != RepeatMode.OFF && repeat.count < 2) 3 else repeat.count)) },
                                    label = { Text(label) }
                                )
                            }
                        }
                        if (repeat.mode != RepeatMode.OFF) {
                            Label(tr("Times", "عدد المرات"))
                            ChipRow {
                                listOf(2, 3, 5, 10, RepeatSettings.INFINITE).forEach { count ->
                                    FilterChip(selected = repeat.count == count,
                                        onClick = { onRepeat(repeat.copy(count = count)) },
                                        label = { Text(if (count == RepeatSettings.INFINITE) "∞" else "${digits(count, ar)}×") })
                                }
                            }
                            if (repeat.mode == RepeatMode.CURRENT_SCOPE) {
                                Label(tr("Pause between repeats", "فاصل بين التكرارات"))
                                ChipRow {
                                    listOf(0, 1000, 2000, 3000, 5000).forEach { ms ->
                                        FilterChip(selected = repeat.pauseMs == ms,
                                            onClick = { onRepeat(repeat.copy(pauseMs = ms)) },
                                            label = { Text(if (ms == 0) tr("None", "بدون")
                                                else "${digits(ms / 1000, ar)} ${tr("s", "ث")}") })
                                    }
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                tr(
                                    "Follow along (scroll with the recitation)",
                                    "تتبّع التلاوة (التمرير مع الصوت)"
                                ),
                                Modifier.weight(1f)
                            )

                            Switch(
                                checked = followAlong,
                                onCheckedChange = onFollow
                            )
                        }

                        Text(
                            text = if (state.hasSession) {
                                when {
                                    state.wordSync -> tr(
                                        "The recited ayah is washed continuously while audio plays.",
                                        "تظليل الكلمات يعتمد على توقيتات منشورة للكلمات."
                                    )

                                    state.gapless -> tr(
                                        "Continuous recording: full-ayah wash (this reciter has no word timings).",
                                        "تسجيل متصل: تظليل الآيات فقط (لا توجد توقيتات كلمات لهذا القارئ)."
                                    )

                                    else -> tr(
                                        "Per-ayah files: full-ayah wash while that ayah plays.",
                                        "ملفات آية بآية: تظليل الآيات فقط."
                                    )
                                }
                            } else {
                                ""
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedButton(
                            onClick = onStop,
                            enabled = state.hasSession
                        ) {
                            Text(tr("Stop and clear", "إيقاف وإنهاء"))
                        }

                    }
                }
            }
        }
        if (showSurahPicker) {
            SurahPickerDialog(
                surahs = surahList,
                selectedSurahId = selectedSurahId,
                onDismiss = { showSurahPicker = false },
                onSelect = { id ->
                    onSelectSurah(id)
                    showSurahPicker = false
                }
            )
        }
    }
}

private fun statusLine(
    state: PlaybackState,
    reciter: Reciter,
    ar: Boolean
): String {
    val name = if (ar) reciter.nameAr else reciter.nameEn
    val parts = ArrayList<String>()

    when {
        state.isLoading -> parts.add(if (ar) "جاري التحميل…" else "Loading…")
        state.isPlaying -> parts.add(if (ar) "يُتلى" else "Playing")
        state.hasSession -> parts.add(if (ar) "متوقف" else "Paused")
        else -> parts.add(if (ar) "جاهز" else "Ready")
    }

    parts.add(name)

    if (state.error != null) {
        parts.add(state.error)
    } else if (state.inPause) {
        parts.add(if (ar) "استراحة…" else "pause…")
    }

    if (state.repeatCount == RepeatSettings.INFINITE) {
        parts.add("∞")
    } else if (state.repeatCount > 1) {
        parts.add(
            "${digits(
                (
                    state.repeatCount -
                        state.repeatRemaining +
                        1
                    ).coerceAtLeast(1),
                ar
            )}/${digits(state.repeatCount, ar)}"
        )
    }

    if (state.hasSession) {
        parts.add(if (ar) "اضغط للآية" else "Tap ayah")
    }

    return parts.joinToString(" · ")
}

@Composable
private fun Label(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge
    )
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        content()
    }
}

@Composable
private fun Stepper(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    onChange: (Int) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(96.dp))

        IconButton(
            onClick = {
                onChange((value - 1).coerceAtLeast(min))
            }
        ) {
            Icon(
                Icons.Default.Remove,
                contentDescription = null
            )
        }

        Text(
            "$value",
            style = MaterialTheme.typography.titleMedium
        )

        IconButton(
            onClick = {
                onChange((value + 1).coerceAtMost(max))
            }
        ) {
            Icon(
                Icons.Default.Add,
                contentDescription = null
            )
        }
    }
}