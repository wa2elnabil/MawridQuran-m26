package com.mawrid.quran.ui.screens.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mawrid.quran.data.prefs.UserPrefsStore
import com.mawrid.quran.domain.model.Reciter
import com.mawrid.quran.domain.model.RepeatMode
import com.mawrid.quran.domain.model.RepeatScope
import com.mawrid.quran.ui.components.tr
import kotlinx.coroutines.launch

@Composable
internal fun SettingsAudioSection(
    prefsStore: UserPrefsStore,
    language: String
) {
    val scope = rememberCoroutineScope()
    val reciterId by prefsStore.reciterId.collectAsState(initial = Reciter.DEFAULT.id)
    val playbackSpeed by prefsStore.playbackSpeed.collectAsState(initial = 1f)
    val repeatScope by prefsStore.repeatScope.collectAsState(initial = RepeatScope.AYAH)
    val repeatMode by prefsStore.repeatMode.collectAsState(initial = RepeatMode.OFF)
    val repeatCount by prefsStore.repeatCount.collectAsState(initial = 1)
    val repeatPauseMs by prefsStore.repeatPauseMs.collectAsState(initial = 0)
    var reciterMenuExpanded by remember { mutableStateOf(false) }
    val selectedReciter = Reciter.byId(reciterId)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingsGroup(
            title = tr("Default reciter", "القارئ الافتراضي"),
            subtitle = tr(
                "Used when playback starts from the reader.",
                "يُستخدم عند بدء التشغيل من القارئ."
            )
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (language == "ar") selectedReciter.nameAr else selectedReciter.nameEn,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        selectedReciter.bitrateLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = { reciterMenuExpanded = true }) {
                    Text(tr("Change", "تغيير"))
                }
                DropdownMenu(
                    expanded = reciterMenuExpanded,
                    onDismissRequest = { reciterMenuExpanded = false }
                ) {
                    Reciter.ALL.forEach { reciter ->
                        DropdownMenuItem(
                            text = {
                                Text(if (language == "ar") reciter.nameAr else reciter.nameEn)
                            },
                            onClick = {
                                reciterMenuExpanded = false
                                scope.launch { prefsStore.setReciterId(reciter.id) }
                            }
                        )
                    }
                }
            }
        }

        SettingsGroup(
            title = tr("Playback speed", "سرعة التشغيل"),
            subtitle = tr(
                "Default speed for new playback sessions.",
                "السرعة الافتراضية لجلسات التشغيل الجديدة."
            )
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)
                    .chunked(4)
                    .forEach { speeds ->
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            speeds.forEach { speed ->
                                FilterChip(
                                    selected = playbackSpeed == speed,
                                    onClick = {
                                        scope.launch { prefsStore.setPlaybackSpeed(speed) }
                                    },
                                    label = {
                                        Text(if (speed == 1f) "1×" else "${speed}×")
                                    }
                                )
                            }
                        }
                    }
            }
        }

        SettingsGroup(
            title = tr("Repeat behaviour", "إعدادات التكرار"),
            subtitle = tr(
                "Choose the default target and how repeated playback behaves.",
                "حدد النطاق الافتراضي وطريقة تكرار التشغيل."
            )
        ) {
            Text(
                tr("Default playback scope", "نطاق التشغيل الافتراضي"),
                style = MaterialTheme.typography.labelLarge
            )
            Column {
                RepeatScope.entries.filter { it != RepeatScope.OFF }.forEach { target ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                scope.launch {
                                    prefsStore.setPlaybackOptions(
                                        target, repeatMode, repeatCount, repeatPauseMs
                                    )
                                }
                            }
                            .padding(vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = repeatScope == target,
                            onClick = {
                                scope.launch {
                                    prefsStore.setPlaybackOptions(
                                        target, repeatMode, repeatCount, repeatPauseMs
                                    )
                                }
                            }
                        )
                        Text(
                            when (target) {
                                RepeatScope.WORD -> tr("Word", "كلمة")
                                RepeatScope.AYAH -> tr("Ayah", "آية")
                                RepeatScope.RANGE -> tr("Range", "نطاق")
                                RepeatScope.SURAH -> tr("Surah", "سورة")
                                RepeatScope.JUZ -> tr("Juz", "جزء")
                                RepeatScope.OFF -> ""
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            Text(
                tr("Repeat mode", "طريقة التكرار"),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(top = 8.dp)
            )
            Column {
                RepeatMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                scope.launch {
                                    prefsStore.setPlaybackOptions(
                                        repeatScope, mode, repeatCount, repeatPauseMs
                                    )
                                }
                            }
                            .padding(vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = repeatMode == mode,
                            onClick = {
                                scope.launch {
                                    prefsStore.setPlaybackOptions(
                                        repeatScope, mode, repeatCount, repeatPauseMs
                                    )
                                }
                            }
                        )
                        Text(
                            when (mode) {
                                RepeatMode.OFF -> tr("Off", "إيقاف")
                                RepeatMode.EACH_AYAH -> tr("Each ayah", "كل آية")
                                RepeatMode.CURRENT_SCOPE -> tr("Current scope", "النطاق المحدد")
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            Text(
                tr("Number of repeats", "عدد مرات التكرار"),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(top = 8.dp, bottom = 6.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(1, 2, 3, 5, 10).forEach { count ->
                    FilterChip(
                        selected = repeatCount == count,
                        onClick = {
                            scope.launch {
                                prefsStore.setPlaybackOptions(
                                    repeatScope, repeatMode, count, repeatPauseMs
                                )
                            }
                        },
                        label = { Text(count.toString()) }
                    )
                }
            }

            Text(
                tr("Pause between repeats", "الفاصل بين التكرارات"),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(top = 8.dp, bottom = 6.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0, 500, 1000, 2000).forEach { pause ->
                    FilterChip(
                        selected = repeatPauseMs == pause,
                        onClick = {
                            scope.launch {
                                prefsStore.setPlaybackOptions(
                                    repeatScope, repeatMode, repeatCount, pause
                                )
                            }
                        },
                        label = {
                            Text(
                                when (pause) {
                                    0 -> tr("None", "بدون")
                                    500 -> tr("0.5 s", "٠٫٥ ث")
                                    1000 -> tr("1 s", "١ ث")
                                    else -> tr("2 s", "٢ ث")
                                }
                            )
                        }
                    )
                }
            }
        }
    }
}
