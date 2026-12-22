
package com.mawrid.quran.ui.screens.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Replay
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
import androidx.compose.material3.Surface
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
import com.mawrid.quran.ui.components.tr

/**
 * Player docked on the Quran page. Collapsed = one slim bar; expanded = full controls (reciter, speed,
 * repeat one ayah / range / surah with a pause between repeats, follow-along). Hide it with the X (or
 * the headphones button in the top bar) and bring it back the same way.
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
        Surface(modifier = modifier.fillMaxWidth(), tonalElevation = 6.dp, shadowElevation = 8.dp) {
            Column(Modifier.fillMaxWidth()) {
                // Transport controls stay LTR: previous | play | next (standard media).
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompositionLocalProvider(
                        LocalLayoutDirection provides LayoutDirection.Ltr
                    ) {
                        IconButton(onClick = onPrev) {
                            Icon(
                                Icons.Default.SkipPrevious,
                                contentDescription = tr("Previous ayah", "الآية السابقة")
                            )
                        }

                        IconButton(onClick = onPlayPause) {
                            if (state.isLoading) {
                                CircularProgressIndicator(
                                    Modifier.size(24.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    if (state.isPlaying) {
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
                                Icons.Default.SkipNext,
                                contentDescription = tr("Next ayah", "الآية التالية")
                            )
                        }
                    }

                    IconButton(onClick = onReplay) {
                        Icon(
                            Icons.Default.Replay,
                            contentDescription = tr("Replay ayah", "إعادة الآية")
                        )
                    }

                    Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                        Text(
                            text = if (state.hasSession) "$surahTitle · ${tr("Ayah", "آية")} ${digits(state.ayahNumber, ar)}" else surahTitle,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1
                        )
                        Text(
                            text = statusLine(state, reciter, ar),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1
                        )
                    }

                    IconButton(onClick = onToggleExpand) {
                        Icon(
                            if (expanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                            contentDescription = tr("More", "المزيد")
                        )
                    }

                    IconButton(onClick = onHide) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = tr("Hide player", "إخفاء المشغّل")
                        )
                    }
                }

                if (expanded) {
                    Column(
                        Modifier.fillMaxWidth()
                            .heightIn(max = 200.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExposedDropdownMenuBox(expanded = menu, onExpandedChange = { menu = it }) {
                            OutlinedTextField(
                                value = if (ar) reciter.nameAr else reciter.nameEn,
                                onValueChange = {},
                                readOnly = true,
                                singleLine = true,
                                label = { Text(tr("Reciter", "القارئ")) },
                                modifier = Modifier.menuAnchor().fillMaxWidth(),
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(menu) }
                            )
                            ExposedDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                Reciter.ALL.forEach { r ->
                                    DropdownMenuItem(
                                        text = { Text(if (ar) r.nameAr else r.nameEn) },
                                        onClick = { onReciter(r.id); menu = false }
                                    )
                                }
                            }
                        }

                        Label(tr("Speed", "السرعة"))
                        ChipRow {
                            listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { sp ->
                                FilterChip(
                                    selected = state.speed == sp,
                                    onClick = { onSpeed(sp) },
                                    label = { Text("${sp}x") }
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
                            ).forEach { (sc, label) ->
                                FilterChip(
                                    selected = repeat.scope == sc,
                                    onClick = {
                                        var r = repeat.copy(scope = sc)
                                        if (sc == RepeatScope.RANGE) {
                                            val a = currentAyah.coerceIn(1, ayahCount)
                                            r = r.copy(rangeStart = a, rangeEnd = minOf(ayahCount, a + 4))
                                        }
                                        if (sc != RepeatScope.OFF && r.count < 2) r = r.copy(count = 3)
                                        onRepeat(r)
                                    },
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
                            OutlinedButton(
                                onClick = {
                                    onRepeat(
                                        repeat.copy(
                                            rangeStart = currentAyah.coerceIn(1, ayahCount),
                                            rangeEnd = maxOf(currentAyah, repeat.rangeEnd).coerceIn(1, ayahCount)
                                        )
                                    )
                                }
                            ) {
                                Text(tr("Start at current ayah", "ابدأ من الآية الحالية"))
                            }
                        }

                        if (repeat.scope != RepeatScope.OFF) {
                            Label(tr("Times", "عدد المرات"))
                            ChipRow {
                                listOf(2, 3, 5, 10, RepeatSettings.INFINITE).forEach { n ->
                                    FilterChip(
                                        selected = repeat.count == n,
                                        onClick = { onRepeat(repeat.copy(count = n)) },
                                        label = {
                                            Text(
                                                if (n == RepeatSettings.INFINITE) "∞"
                                                else "${digits(n, ar)}×"
                                            )
                                        }
                                    )
                                }
                            }

                            Label(tr("Pause between repeats", "فاصل بين التكرارات"))
                            ChipRow {
                                listOf(0, 1000, 2000, 3000, 5000).forEach { ms ->
                                    FilterChip(
                                        selected = repeat.pauseMs == ms,
                                        onClick = { onRepeat(repeat.copy(pauseMs = ms)) },
                                        label = {
                                            Text(
                                                if (ms == 0) tr("None", "بدون")
                                                else "${digits(ms / 1000, ar)} ${tr("s", "ث")}"
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                tr("Follow along (scroll with the recitation)", "تتبّع التلاوة (التمرير مع الصوت)"),
                                Modifier.weight(1f)
                            )
                            Switch(checked = followAlong, onCheckedChange = onFollow)
                        }

                        Text(
                            text = if (state.hasSession) {
                                when {
                                    state.wordSync -> tr(
                                        "Word highlighting uses published word timings.",
                                        "تظليل الكلمات يعتمد على توقيتات منشورة للكلمات."
                                    )
                                    state.gapless -> tr(
                                        "Continuous recording: ayah highlighting only (no word timings for this reciter).",
                                        "تسجيل متصل: تظليل الآيات فقط (لا توجد توقيتات كلمات لهذا القارئ)."
                                    )
                                    else -> tr(
                                        "Per-ayah files: ayah highlighting only.",
                                        "ملفات آية بآية: تظليل الآيات فقط."
                                    )
                                }
                            } else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedButton(onClick = onStop, enabled = state.hasSession) {
                            Text(tr("Stop and clear", "إيقاف وإنهاء"))
                        }
                    }
                }
            }
        }
    }
}

private fun statusLine(s: PlaybackState, r: Reciter, ar: Boolean): String {
    val name = if (ar) r.nameAr else r.nameEn
    val parts = ArrayList<String>()
    parts.add(name)
    if (s.error != null) parts.add(s.error)
    else if (s.inPause) parts.add(if (ar) "استراحة…" else "pause…")
    if (s.repeatCount == RepeatSettings.INFINITE) parts.add("∞")
    else if (s.repeatCount > 1) {
        parts.add(
            "${digits((s.repeatCount - s.repeatRemaining + 1).coerceAtLeast(1), ar)}/${digits(s.repeatCount, ar)}"
        )
    }
    return parts.joinToString(" · ")
}

@Composable
private fun Label(t: String) = Text(t, style = MaterialTheme.typography.labelLarge)

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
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
        IconButton(onClick = { onChange((value - 1).coerceAtLeast(min)) }) {
            Icon(Icons.Default.Remove, contentDescription = null)
        }
        Text("$value", style = MaterialTheme.typography.titleMedium)
        IconButton(onClick = { onChange((value + 1).coerceAtMost(max)) }) {
            Icon(Icons.Default.Add, contentDescription = null)
        }
    }
}
