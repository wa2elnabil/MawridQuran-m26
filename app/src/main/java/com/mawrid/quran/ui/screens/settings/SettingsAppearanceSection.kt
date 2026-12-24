package com.mawrid.quran.ui.screens.settings

import androidx.compose.foundation.clickable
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

        AppTheme.entries.forEach { appTheme ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        scope.launch {
                            prefsStore.setTheme(appTheme)
                        }
                    }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = theme == appTheme,
                    onClick = {
                        scope.launch {
                            prefsStore.setTheme(appTheme)
                        }
                    }
                )

                Text(
                    when (appTheme) {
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
                )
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
                "QPC V4 page layout with bundled Tajweed-coloured page fonts. Fonts and page metadata are included in the app and work offline. If a page pack cannot be rendered, the reader uses the Unicode Uthmani fallback.",
                "تخطيط صفحات QPC V4 بخطوط التجويد المرفقة بالتطبيق. الخطوط وبيانات الصفحات مدمجة وتعمل دون إنترنت. إذا تعذّر عرض حزمة الصفحة، يستخدم القارئ النص العثماني البديل."
            ),
            style = MaterialTheme.typography.bodySmall,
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