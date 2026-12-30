package com.mawrid.quran.ui.screens.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mawrid.quran.domain.model.PlaybackState
import com.mawrid.quran.domain.model.Reciter
import com.mawrid.quran.domain.model.RepeatScope
import com.mawrid.quran.domain.model.RepeatSettings
import com.mawrid.quran.ui.LocalAppLanguage
import com.mawrid.quran.ui.components.digits
import com.mawrid.quran.ui.components.MawridTopRule
import com.mawrid.quran.ui.components.tr

/**
 * Player docked on the Quran page.
 *
 * Tapping the now-playing context or expand control opens the full player.
 * Expanded controls include reciter selection, speed, repeat settings,
 * and follow-along.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerPanel(
    state: PlaybackState,
    surahTitle: String,
    ayahCount: Int,
    currentAyah: Int,
    reciterId: String,
    expanded: Boolean,
    repeat: RepeatSettings,
    followAlong: Boolean,
    onPlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onReplay: () -> Unit = {},
    onStop: () -> Unit,
    onToggleExpand: () -> Unit,
    onHide: () -> Unit,
    /** Jump the reader to the ayah currently in the player session. */
    onOpenPlayingLocation: () -> Unit = {},
    onReciter: (String) -> Unit,
    onSpeed: (Float) -> Unit,
    onRepeat: (RepeatSettings) -> Unit,
    onFollow: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val ar = LocalAppLanguage.current == "ar"
    val reciter = Reciter.byId(reciterId)

    var menu by remember { mutableStateOf(false) }

    val layoutDir = if (ar) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            tonalElevation = 4.dp,
            shadowElevation = 6.dp,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, GoldAntique.copy(alpha = 0.30f)),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(Modifier.fillMaxWidth()) {
                MawridTopRule()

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
                                    imageVector = if (state.isPlaying) {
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
                    // Expand control remains a separate icon.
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
                                        if (state.hasSession) {
                                            onOpenPlayingLocation()
                                        } else {
                                            onToggleExpand()
                                        }
                                    }
                                )
                        ) {
                            Text(
                                text = if (state.hasSession) {
                                    "$surahTitle · ${tr("Ayah", "آية")} ${
                                        digits(state.ayahNumber, ar)
                                    }"
                                } else {
                                    surahTitle
                                },
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                color = if (state.isPlaying) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )

                            Text(
                                text = statusLine(state, reciter, ar),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1
                            )
                        }
                    }

                    IconButton(onClick = onToggleExpand) {
                        Icon(
                            imageVector = if (expanded) {
                                Icons.Default.ExpandMore
                            } else {
                                Icons.Default.ExpandLess
                            },
                            contentDescription = tr("More", "المزيد")
                        )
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

                if (expanded) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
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

                        Label(tr("Repeat", "التكرار"))

                        ChipRow {
                            listOf(
                                RepeatScope.OFF to tr("Off", "إيقاف"),
                                RepeatScope.AYAH to tr("Ayah", "آية"),
                                RepeatScope.RANGE to tr("Range", "نطاق"),
                                RepeatScope.SURAH to tr("Surah", "سورة")
                            ).forEach { (scope, label) ->
                                FilterChip(
                                    selected = repeat.scope == scope,
                                    onClick = {
                                        var updated = repeat.copy(
                                            scope = scope
                                        )

                                        if (scope == RepeatScope.RANGE) {
                                            val ayah = currentAyah.coerceIn(
                                                1,
                                                ayahCount
                                            )

                                            updated = updated.copy(
                                                rangeStart = ayah,
                                                rangeEnd = minOf(
                                                    ayahCount,
                                                    ayah + 4
                                                )
                                            )
                                        }

                                        if (
                                            scope != RepeatScope.OFF &&
                                            updated.count < 2
                                        ) {
                                            updated = updated.copy(count = 3)
                                        }

                                        onRepeat(updated)
                                    },
                                    label = {
                                        Text(label)
                                    }
                                )
                            }
                        }

                        if (repeat.scope == RepeatScope.RANGE) {
                            Stepper(
                                label = tr("From ayah", "من آية"),
                                value = repeat.rangeStart,
                                min = 1,
                                max = repeat.rangeEnd
                            ) {
                                onRepeat(
                                    repeat.copy(rangeStart = it)
                                )
                            }

                            Stepper(
                                label = tr("To ayah", "إلى آية"),
                                value = repeat.rangeEnd,
                                min = repeat.rangeStart,
                                max = ayahCount
                            ) {
                                onRepeat(
                                    repeat.copy(rangeEnd = it)
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    onRepeat(
                                        repeat.copy(
                                            rangeStart = currentAyah.coerceIn(
                                                1,
                                                ayahCount
                                            ),
                                            rangeEnd = maxOf(
                                                currentAyah,
                                                repeat.rangeEnd
                                            ).coerceIn(1, ayahCount)
                                        )
                                    )
                                }
                            ) {
                                Text(
                                    tr(
                                        "Start at current ayah",
                                        "ابدأ من الآية الحالية"
                                    )
                                )
                            }
                        }

                        if (repeat.scope != RepeatScope.OFF) {
                            Label(tr("Times", "عدد المرات"))

                            ChipRow {
                                listOf(
                                    2,
                                    3,
                                    5,
                                    10,
                                    RepeatSettings.INFINITE
                                ).forEach { count ->
                                    FilterChip(
                                        selected = repeat.count == count,
                                        onClick = {
                                            onRepeat(
                                                repeat.copy(count = count)
                                            )
                                        },
                                        label = {
                                            Text(
                                                if (
                                                    count ==
                                                    RepeatSettings.INFINITE
                                                ) {
                                                    "∞"
                                                } else {
                                                    "${digits(count, ar)}×"
                                                }
                                            )
                                        }
                                    )
                                }
                            }

                            Label(
                                tr(
                                    "Pause between repeats",
                                    "فاصل بين التكرارات"
                                )
                            )

                            ChipRow {
                                listOf(
                                    0,
                                    1000,
                                    2000,
                                    3000,
                                    5000
                                ).forEach { milliseconds ->
                                    FilterChip(
                                        selected = repeat.pauseMs ==
                                            milliseconds,
                                        onClick = {
                                            onRepeat(
                                                repeat.copy(
                                                    pauseMs = milliseconds
                                                )
                                            )
                                        },
                                        label = {
                                            Text(
                                                if (milliseconds == 0) {
                                                    tr("None", "بدون")
                                                } else {
                                                    "${digits(milliseconds / 1000, ar)} ${
                                                        tr("s", "ث")
                                                    }"
                                                }
                                            )
                                        }
                                    )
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