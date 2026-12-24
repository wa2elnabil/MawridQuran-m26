package com.mawrid.quran.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mawrid.quran.R
import com.mawrid.quran.data.prefs.UserPrefsStore
import com.mawrid.quran.domain.model.AppTheme
import com.mawrid.quran.domain.model.ReaderMode
import com.mawrid.quran.ui.components.tr
import com.mawrid.quran.ui.screens.reader.TajweedLegendDialog
import kotlinx.coroutines.launch

@Composable
internal fun SettingsAppearanceSection(
    prefsStore: UserPrefsStore,
    language: String,
    theme: AppTheme,
    mode: ReaderMode,
    tajweed: Boolean,
    keepOn: Boolean
) {
    val scope = rememberCoroutineScope()
    var legend by remember { mutableStateOf(false) }
    val chromeMode by prefsStore.chromeMode.collectAsState(initial = "auto_toolbar")
    val chromeHideSeconds by prefsStore.chromeHideSeconds.collectAsState(initial = 5)
    val pageFontOn by prefsStore.pageFontOn.collectAsState(initial = true)
    val debugOverlay by prefsStore.debugOverlay.collectAsState(initial = false)

    Column {
        // =============================================================
        // LANGUAGE
        // =============================================================

        SectionTitle(
            tr("Language", "اللغة")
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = language == "en",
                onClick = {
                    scope.launch {
                        prefsStore.setLanguage("en")
                    }
                },
                label = {
                    Text("English")
                }
            )

            FilterChip(
                selected = language == "ar",
                onClick = {
                    scope.launch {
                        prefsStore.setLanguage("ar")
                    }
                },
                label = {
                    Text("العربية")
                }
            )
        }

        Gap()

        // =============================================================
        // APPEARANCE
        // =============================================================

        SectionTitle(
            tr("Appearance", "المظهر")
        )

        Text(
            tr("Theme", "السمة"),
            style = MaterialTheme.typography.titleSmall
        )

        Text(
            tr(
                "Preview swatches help judge contrast before opening the reader.",
                "عينات الألوان تساعد على الحكم على التباين قبل فتح القارئ."
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 6.dp)
        )

        AppTheme.entries.forEach { appTheme ->
            val label = when (appTheme) {
                AppTheme.MADINAH_CREAM ->
                    stringResource(R.string.theme_madinah)
                AppTheme.CLASSIC_WHITE ->
                    stringResource(R.string.theme_white)
                AppTheme.SEPIA ->
                    stringResource(R.string.theme_sepia)
                AppTheme.EMERALD_NIGHT ->
                    stringResource(R.string.theme_emerald)
                AppTheme.SLATE_DARK ->
                    stringResource(R.string.theme_slate)
                AppTheme.AMOLED_BLACK ->
                    stringResource(R.string.theme_amoled)
            }
            val swatch = themeSwatch(appTheme)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        scope.launch {
                            prefsStore.setTheme(appTheme)
                        }
                    }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RadioButton(
                    selected = theme == appTheme,
                    onClick = {
                        scope.launch {
                            prefsStore.setTheme(appTheme)
                        }
                    }
                )
                Box(
                    modifier = Modifier
                        .size(width = 44.dp, height = 28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(swatch.background)
                        .border(
                            width = if (theme == appTheme) 2.dp else 1.dp,
                            color = if (theme == appTheme) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            shape = RoundedCornerShape(6.dp)
                        )
                ) {
                    Box(
                        Modifier
                            .align(Alignment.Center)
                            .size(width = 18.dp, height = 10.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(swatch.ink)
                    )
                }
                Text(label, modifier = Modifier.weight(1f))
            }
        }

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 6.dp)
        )

        SettingsSwitch(
            title = tr(
                "Keep screen on while reading",
                "إبقاء الشاشة مضاءة أثناء القراءة"
            ),
            checked = keepOn,
            onCheckedChange = { enabled ->
                scope.launch {
                    prefsStore.setKeepScreenOn(enabled)
                }
            }
        )

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 6.dp)
        )

        Text(
            tr("Reader controls", "أدوات القارئ"),
            style = MaterialTheme.typography.titleSmall
        )
        Text(
            tr(
                "Toolbar is at the top; the audio player stays at the bottom and is separate. Auto-hide can leave the player visible for memorization.",
                "الشريط أعلى الشاشة، ومشغّل الصوت أسفلها منفصل عنه. الإخفاء التلقائي يمكن أن يُبقي المشغّل ظاهراً للحفظ."
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        listOf(
            "always" to tr("Always show", "إظهار دائم"),
            "auto_toolbar" to tr("Auto-hide toolbar (keep player)", "إخفاء الشريط وإبقاء المشغّل"),
            "auto_all" to tr("Auto-hide toolbar and player", "إخفاء الشريط والمشغّل")
        ).forEach { (value, label) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        scope.launch {
                            prefsStore.setChromeMode(value)
                        }
                    }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = chromeMode == value,
                    onClick = {
                        scope.launch {
                            prefsStore.setChromeMode(value)
                        }
                    }
                )
                Text(label)
            }
        }

        if (chromeMode != "always") {
            Text(
                tr("Hide after", "الإخفاء بعد"),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(2, 5, 10, 20, 30).forEach { sec ->
                    FilterChip(
                        selected = chromeHideSeconds == sec,
                        onClick = {
                            scope.launch {
                                prefsStore.setChromeHideSeconds(sec)
                            }
                        },
                        label = {
                            Text(
                                if (language == "ar") {
                                    when (sec) {
                                        2 -> "٢ ث"
                                        5 -> "٥ ث"
                                        10 -> "١٠ ث"
                                        20 -> "٢٠ ث"
                                        else -> "٣٠ ث"
                                    }
                                } else {
                                    "${sec}s"
                                }
                            )
                        }
                    )
                }
            }
        }

        Gap()

        // =============================================================
        // READING
        // =============================================================

        SectionTitle(
            tr("Reading", "القراءة")
        )

        Text(
            tr("Reading mode", "وضع القراءة"),
            style = MaterialTheme.typography.titleSmall
        )

        ReaderMode.entries.forEach { readerMode ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        scope.launch {
                            prefsStore.setReaderMode(readerMode)
                        }
                    }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = mode == readerMode,
                    onClick = {
                        scope.launch {
                            prefsStore.setReaderMode(readerMode)
                        }
                    }
                )

                Text(
                    when (readerMode) {
                        ReaderMode.MUSHAF_PAGE ->
                            tr(
                                "Madinah 15-line pages",
                                "مصحف المدينة ١٥ سطرًا"
                            )

                        ReaderMode.AYAH_SCROLL ->
                            tr(
                                "Ayah list",
                                "قائمة الآيات"
                            )
                    }
                )
            }
        }

        Text(
            tr(
                "Switching keeps your position. The 15-line page always fits the screen; text size applies to the ayah list.",
                "التبديل يحافظ على موضعك. صفحة ١٥ سطرًا تُلائم الشاشة دائمًا؛ حجم الخط يخص قائمة الآيات."
            ),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Gap()

        // =============================================================
        // QURAN DISPLAY
        // =============================================================

        SectionTitle(
            tr("Quran display", "عرض القرآن")
        )

        Text(
            tr(
                "Madinah Mushaf rendering",
                "عرض صفحات مصحف المدينة"
            ),
            style = MaterialTheme.typography.titleSmall
        )

        Text(
            tr(
                "QPC V4 page fonts follow the Madinah 15-line layout. Turn them off to force the Unicode Uthmani path (same letters, different layout).",
                "خطوط صفحات QPC V4 تتبع مصحف المدينة ١٥ سطرًا. أوقفها لفرض المسار اليونيكود العثماني (نفس الحروف بتخطيط مختلف)."
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SettingsSwitch(
            title = tr(
                "Page fonts (QPC / خط الصفحات)",
                "خطوط الصفحات (QPC)"
            ),
            checked = pageFontOn,
            onCheckedChange = { on ->
                scope.launch {
                    prefsStore.setPageFontOn(on)
                }
            }
        )

        Text(
            tr(
                "Off = Unicode fallback only. Use this to test the fallback path without deleting fonts.",
                "إيقاف = يونيكود فقط. مفيد لاختبار المسار البديل دون حذف الخطوط."
            ),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SettingsSwitch(
            title = tr(
                "Debug strip on reader",
                "شريط التشخيص في القارئ"
            ),
            checked = debugOverlay,
            onCheckedChange = { on ->
                scope.launch {
                    prefsStore.setDebugOverlay(on)
                }
            }
        )

        Text(
            tr(
                "Shows engine (qpc / unicode) and recent log lines. Also filter Logcat by MawridQuran.",
                "يعرض المحرك (qpc / unicode) وآخر السجلات. في Logcat صفِّ على MawridQuran."
            ),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 8.dp)
        )

        Text(
            tr("Tajweed", "التجويد"),
            style = MaterialTheme.typography.titleSmall
        )

        SettingsSwitch(
            title = tr(
                "Tajweed colours",
                "ألوان التجويد"
            ),
            checked = tajweed,
            onCheckedChange = { enabled ->
                scope.launch {
                    prefsStore.setTajweedEnabled(enabled)
                }
            }
        )

        OutlinedButton(
            onClick = {
                legend = true
            }
        ) {
            Text(
                tr(
                    "Show colour legend",
                    "عرض دليل الألوان"
                )
            )
        }

        if (legend) {
            TajweedLegendDialog {
                legend = false
            }
        }

        Gap()
    }
}

private data class ThemeSwatch(
    val background: Color,
    val ink: Color
)

/** Lightweight preview colours for settings only — not the full Material scheme. */
private fun themeSwatch(theme: AppTheme): ThemeSwatch = when (theme) {
    AppTheme.MADINAH_CREAM -> ThemeSwatch(Color(0xFFF5E6C8), Color(0xFF3E2723))
    AppTheme.CLASSIC_WHITE -> ThemeSwatch(Color(0xFFFFFFFF), Color(0xFF1A1A1A))
    AppTheme.SEPIA -> ThemeSwatch(Color(0xFFF0E0C0), Color(0xFF4E342E))
    AppTheme.EMERALD_NIGHT -> ThemeSwatch(Color(0xFF0D1F1A), Color(0xFFE0F2E9))
    AppTheme.SLATE_DARK -> ThemeSwatch(Color(0xFF1C2331), Color(0xFFE8EAED))
    AppTheme.AMOLED_BLACK -> ThemeSwatch(Color(0xFF000000), Color(0xFFF5F5F5))
}
