package com.mawrid.quran.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.mawrid.quran.data.prefs.UserPrefsStore
import com.mawrid.quran.domain.model.AppTheme
import com.mawrid.quran.domain.model.ReaderMode
import com.mawrid.quran.ui.components.tr
import com.mawrid.quran.ui.theme.ManuscriptBg
import com.mawrid.quran.ui.theme.ManuscriptPrimary
import com.mawrid.quran.ui.theme.GardenNightBg
import com.mawrid.quran.ui.theme.GardenNightPrimary
import com.mawrid.quran.ui.theme.MidnightBg
import com.mawrid.quran.ui.theme.MidnightPrimary
import com.mawrid.quran.ui.theme.ObsidianBg
import com.mawrid.quran.ui.theme.ObsidianPrimary
import com.mawrid.quran.ui.screens.reader.TajweedLegendDialog
import kotlinx.coroutines.launch

@Composable
internal fun SettingsAppearanceSection(
    prefsStore: UserPrefsStore,
    language: String,
    theme: AppTheme,
    mode: ReaderMode,
    tajweed: Boolean,
    keepOn: Boolean,
    showAppearance: Boolean = true,
    showReading: Boolean = true
) {
    val scope = rememberCoroutineScope()
    var legend by remember { mutableStateOf(false) }
    val chromeMode by prefsStore.chromeMode.collectAsState(initial = "auto_toolbar")
    val chromeHideSeconds by prefsStore.chromeHideSeconds.collectAsState(initial = 2)
    val pageFontOn by prefsStore.pageFontOn.collectAsState(initial = false)
    val debugOverlay by prefsStore.debugOverlay.collectAsState(initial = false)
    val allowDeviceRotation by prefsStore.allowDeviceRotation.collectAsState(initial = true)
    var showQpcDialog by remember { mutableStateOf(false) }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (showAppearance) {
        SettingsGroup(
            title = tr("Language", "اللغة"),
            subtitle = tr(
                "Interface language. Quran text stays Arabic.",
                "لغة الواجهة. نص القرآن يبقى عربيًا."
            )
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = language == "en",
                    onClick = { scope.launch { prefsStore.setLanguage("en") } },
                    label = { Text("English") }
                )
                FilterChip(
                    selected = language == "ar",
                    onClick = { scope.launch { prefsStore.setLanguage("ar") } },
                    label = { Text("العربية") }
                )
            }
        }

        SettingsGroup(
            title = tr("Theme", "السمة"),
            subtitle = tr(
                "Page colours for long reading. Tajweed colours stay fixed.",
                "ألوان الصفحة للقراءة الطويلة. ألوان التجويد ثابتة."
            )
        ) {
            AppTheme.entries
                .chunked(2)
                .forEach { rowThemes ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowThemes.forEach { t ->
                        val swatch = themeSwatch(t)
                        val selected = theme == t
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    scope.launch { prefsStore.setTheme(t) }
                                }
                                .padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 64.dp, height = 42.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(swatch.background)
                                    .border(
                                        1.dp,
                                        swatch.ink.copy(alpha = 0.25f),
                                        RoundedCornerShape(8.dp)
                                    )
                            )
                            Text(
                                themeLabel(t),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(top = 6.dp),
                                maxLines = 2
                            )
                        }
                    }
                    repeat(2 - rowThemes.size) {
                        Box(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        }
        if (showReading) {
        SettingsGroup(
            title = tr("Reading mode", "وضع القراءة"),
            subtitle = tr(
                "Mushaf pages use QPC fonts when downloaded.",
                "صفحات المصحف تستخدم خطوط QPC عند التنزيل."
            )
        ) {
            ReaderMode.entries.forEach { readerMode ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            scope.launch { prefsStore.setReaderMode(readerMode) }
                        }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = mode == readerMode,
                        onClick = {
                            scope.launch { prefsStore.setReaderMode(readerMode) }
                        }
                    )
                    Text(
                        when (readerMode) {
                            ReaderMode.MUSHAF_PAGE ->
                                tr("Madinah 15-line mushaf", "مصحف المدينة ١٥ سطرًا")
                            ReaderMode.AYAH_SCROLL ->
                                tr("Ayah scrolling list", "قائمة آية بآية")
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            SettingsSwitch(
                title = tr("QPC Mushaf page fonts", "خطوط صفحات المصحف QPC"),
                subtitle = tr(
                    "Used in Madinah 15-line mode. Enable QPC page rendering; missing page fonts are prepared locally.",
                    "تُستخدم في وضع مصحف المدينة ذي ١٥ سطرًا. فعّل عرض صفحات QPC؛ وتُجهّز الخطوط الناقصة محليًا."
                ),
                checked = pageFontOn,
                onCheckedChange = { on ->
                    if (on) {
                        showQpcDialog = true
                    } else {
                        scope.launch {
                            prefsStore.setPageFontPreference(
                                enabled = false,
                                consent = "no"
                            )
                        }
                    }
                }
            )
        }

        SettingsGroup(
            title = tr("Reader chrome", "شريط القارئ"),
            subtitle = tr(
                "Toolbar on top, player at the bottom. Never changes mushaf scale.",
                "الشريط أعلى والمشغّل أسفل. لا يغيّر مقياس المصحف."
            )
        ) {
            listOf(
                "always" to tr("Always show", "إظهار دائم"),
                "auto_toolbar" to tr(
                    "Auto-hide toolbar · keep player",
                    "إخفاء الشريط · إبقاء المشغّل"
                ),
                "auto_all" to tr(
                    "Auto-hide toolbar and player",
                    "إخفاء الشريط والمشغّل"
                )
            ).forEach { (value, label) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            scope.launch { prefsStore.setChromeMode(value) }
                        }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = chromeMode == value,
                        onClick = {
                            scope.launch { prefsStore.setChromeMode(value) }
                        }
                    )
                    Text(label, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (chromeMode != "always") {
                Text(
                    tr("Hide after", "الإخفاء بعد"),
                    style = MaterialTheme.typography.labelLarge,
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
                                scope.launch { prefsStore.setChromeHideSeconds(sec) }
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
            SettingsSwitch(
                title = tr("Keep screen on while reading", "إبقاء الشاشة مضاءة أثناء القراءة"),
                checked = keepOn,
                onCheckedChange = { enabled ->
                    scope.launch { prefsStore.setKeepScreenOn(enabled) }
                }
            )
            SettingsSwitch(
                title = tr("Allow screen rotation", "السماح بتدوير الشاشة"),
                subtitle = tr(
                    "Follow device orientation, including landscape and upside-down rotation.",
                    "اتباع اتجاه الجهاز، بما في ذلك الوضع الأفقي والدوران ١٨٠ درجة."
                ),
                checked = allowDeviceRotation,
                onCheckedChange = { enabled ->
                    scope.launch { prefsStore.setAllowDeviceRotation(enabled) }
                }
            )
        }

        SettingsGroup(
            title = tr("Tajweed", "التجويد"),
            subtitle = tr(
                "Colours follow the QPC tajweed encoding when page fonts are on.",
                "الألوان تتبع ترميز التجويد في خطوط الصفحات."
            )
        ) {
            SettingsSwitch(
                title = tr("Tajweed colours", "ألوان التجويد"),
                checked = tajweed,
                onCheckedChange = { enabled ->
                    scope.launch { prefsStore.setTajweedEnabled(enabled) }
                }
            )
            OutlinedButton(onClick = { legend = true }) {
                Text(tr("Colour legend", "دليل الألوان"))
            }
        }

        SettingsGroup(
            title = tr("Reader debug overlay", "مؤشرات تشخيص القارئ"),
            subtitle = tr(
                "Show the engine badge and short status strip inside the reader.",
                "إظهار شارة المحرك وشريط الحالة المختصر داخل القارئ."
            )
        ) {
            SettingsSwitch(
                title = tr("Debug strip on reader", "شريط التشخيص في القارئ"),
                subtitle = tr(
                    "Engine badge and short log. Filter Logcat: MawridQuran.",
                    "شارة المحرك وسجل قصير. في Logcat: MawridQuran."
                ),
                checked = debugOverlay,
                onCheckedChange = { on ->
                    scope.launch { prefsStore.setDebugOverlay(on) }
                }
            )
        }
        }
    }

    if (showQpcDialog) {
        AlertDialog(
            onDismissRequest = { showQpcDialog = false },
            title = {
                Text(tr("Enable QPC Mushaf fonts?", "تفعيل خطوط مصحف QPC؟"))
            },
            text = {
                Text(
                    tr(
                        "Use the Madinah page-font renderer in 15-line Mushaf mode. Page fonts are prepared from the app's bundled resources as needed; Unicode remains available as a fallback.",
                        "استخدم عرض صفحات مصحف المدينة بخطوط QPC في وضع المصحف ذي ١٥ سطرًا. تُجهّز الخطوط من موارد التطبيق المضمّنة عند الحاجة، ويظل نص يونيكود متاحًا كبديل."
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showQpcDialog = false
                        scope.launch {
                            prefsStore.setPageFontPreference(
                                enabled = true,
                                consent = "yes"
                            )
                        }
                    }
                ) {
                    Text(tr("Use QPC fonts", "استخدام خطوط QPC"))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showQpcDialog = false
                        scope.launch {
                            prefsStore.setPageFontPreference(
                                enabled = false,
                                consent = "no"
                            )
                        }
                    }
                ) {
                    Text(tr("Keep Unicode", "الإبقاء على يونيكود"))
                }
            }
        )
    }

    if (legend) {
        TajweedLegendDialog { legend = false }
    }
}

@Composable
private fun themeLabel(theme: AppTheme): String = when (theme) {
    AppTheme.MANUSCRIPT -> tr("Manuscript", "مخطوط")
    AppTheme.GARDEN_NIGHT -> tr("Garden Night", "حديقة ليلية")
    AppTheme.MIDNIGHT -> tr("Midnight", "منتصف الليل")
    AppTheme.OBSIDIAN -> tr("Obsidian", "سبج")
}

private data class ThemeSwatch(
    val background: Color,
    val ink: Color
)

private fun themeSwatch(theme: AppTheme): ThemeSwatch = when (theme) {
    AppTheme.MANUSCRIPT -> ThemeSwatch(ManuscriptBg, ManuscriptPrimary)
    AppTheme.GARDEN_NIGHT -> ThemeSwatch(GardenNightBg, GardenNightPrimary)
    AppTheme.MIDNIGHT -> ThemeSwatch(MidnightBg, MidnightPrimary)
    AppTheme.OBSIDIAN -> ThemeSwatch(ObsidianBg, ObsidianPrimary)
}
