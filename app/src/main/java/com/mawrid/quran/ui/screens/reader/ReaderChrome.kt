
package com.mawrid.quran.ui.screens.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.dp
import com.mawrid.quran.domain.model.ReaderMode
import com.mawrid.quran.ui.components.tr

@Composable
internal fun BoxScope.ReaderChrome(
    visible: Boolean,
    mode: ReaderMode,
    page: Int,
    surahName: String,
    juz: Int,
    hizb: Int,
    isBookmarked: Boolean,
    tajweed: Boolean,
    translationOn: Boolean,
    follow: Boolean,
    chromeMode: String,
    playbackIsPlaying: Boolean,
    playbackHasSession: Boolean,
    playerVisible: Boolean,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    onOpenJump: () -> Unit,
    onTogglePlayer: () -> Unit,
    onToggleBookmark: () -> Unit,
    onToggleMode: () -> Unit,
    onToggleFontSlider: () -> Unit,
    onToggleTajweed: () -> Unit,
    onShowLegend: () -> Unit,
    onToggleTranslation: () -> Unit,
    onToggleFollow: () -> Unit,
    onImmersive: () -> Unit,
    onHideToolbar: () -> Unit,
    onCycleChromeMode: () -> Unit,
    onActivity: () -> Unit
) {
    if (!visible) {
        Surface(
            onClick = onActivity,
            shape = CircleShape,
            tonalElevation = 4.dp,
            shadowElevation = 6.dp,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp)
                .zIndex(20f)
                .size(40.dp)
        ) {
            Box(
                Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.KeyboardArrowDown,
                    contentDescription = tr(
                        "Show toolbar",
                        "إظهار الشريط"
                    ),
                    modifier = Modifier.size(22.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    var menuExpanded by remember { mutableStateOf(false) }

    val progress = when (mode) {
        ReaderMode.MUSHAF_PAGE -> page.coerceIn(1, 604) / 604f
        ReaderMode.AYAH_SCROLL -> 0f
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .align(Alignment.TopCenter)
            .zIndex(7f)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            tonalElevation = 2.dp,
            shadowElevation = 1.dp
        ) {
            Column(Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = tr("Back", "رجوع"),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    ReaderLocationHeader(
                        surahName = surahName,
                        page = page,
                        juz = juz,
                        hizb = hizb,
                        onOpenNavigation = {
                            onActivity()
                            onOpenJump()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .widthIn(min = 0.dp)
                    )

                    IconButton(onClick = onSearch) {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = tr("Search", "بحث"),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(onClick = {
                        onActivity()
                        onTogglePlayer()
                    }) {
                        Icon(
                            imageVector = Icons.Default.Headphones,
                            contentDescription = tr(
                                "Audio player",
                                "مشغّل التلاوة"
                            ),
                            tint = when {
                                playbackIsPlaying ->
                                    MaterialTheme.colorScheme.primary
                                playbackHasSession ->
                                    MaterialTheme.colorScheme.tertiary
                                else ->
                                    MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    IconButton(onClick = {
                        onActivity()
                        onToggleBookmark()
                    }) {
                        Icon(
                            imageVector = if (isBookmarked) {
                                Icons.Default.Bookmark
                            } else {
                                Icons.Default.BookmarkBorder
                            },
                            contentDescription = tr(
                                "Bookmark ayah",
                                "إشارة الآية"
                            ),
                            tint = if (isBookmarked) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    IconButton(onClick = {
                        onActivity()
                        onToggleMode()
                    }) {
                        Icon(
                            Icons.Default.SwapHoriz,
                            contentDescription = if (mode == ReaderMode.MUSHAF_PAGE) {
                                tr("Switch to continuous reading", "الانتقال إلى القراءة المتصلة")
                            } else {
                                tr("Switch to Mushaf pages", "الانتقال إلى صفحات المصحف")
                            },
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Box {
                        IconButton(onClick = {
                            onActivity()
                            menuExpanded = true
                        }) {
                            Icon(
                                Icons.Default.MoreVert,
                                contentDescription = tr(
                                    "More options",
                                    "المزيد"
                                ),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            modifier = Modifier.widthIn(max = 240.dp)
                        ) {

                            if (mode == ReaderMode.MUSHAF_PAGE) {
                                DropdownMenuItem(
                                modifier = Modifier.height(36.dp),
                                    text = {
                                        Text(tr("Unicode text size", "حجم خط يونيكود"), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                    },
                                    onClick = {
                                        onToggleFontSlider()
                                        menuExpanded = false
                                    }
                                )
                            }

                            DropdownMenuItem(
                                modifier = Modifier.height(36.dp),
                                text = {
                                    Text(tr("Tajweed colours", "ألوان التجويد"), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                },
                                trailingIcon = {
                                    if (tajweed) MenuCheck()
                                },
                                onClick = {
                                    onToggleTajweed()
                                    menuExpanded = false
                                }
                            )

                            DropdownMenuItem(
                                modifier = Modifier.height(36.dp),
                                text = {
                                    Text(tr("Tajweed legend", "دليل التجويد"), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                },
                                onClick = {
                                    onShowLegend()
                                    menuExpanded = false
                                }
                            )

                            DropdownMenuItem(
                                modifier = Modifier.height(36.dp),
                                text = {
                                    Text(
                                        tr(
                                            "Translation under ayah",
                                            "الترجمة تحت الآية"
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1
                                    )
                                },
                                trailingIcon = {
                                    if (translationOn) MenuCheck()
                                },
                                onClick = {
                                    onToggleTranslation()
                                    menuExpanded = false
                                }
                            )

                            DropdownMenuItem(
                                modifier = Modifier.height(36.dp),
                                text = {
                                    Text(tr("Follow audio", "متابعة التلاوة"), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                },
                                trailingIcon = {
                                    if (follow) MenuCheck()
                                },
                                onClick = {
                                    onToggleFollow()
                                    menuExpanded = false
                                }
                            )

                            DropdownMenuItem(
                                modifier = Modifier.height(36.dp),
                                text = {
                                    Text(
                                        tr(
                                            "Immersive reading",
                                            "قراءة غامرة"
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1
                                    )
                                },
                                onClick = {
                                    onImmersive()
                                    menuExpanded = false
                                }
                            )

                            DropdownMenuItem(
                                modifier = Modifier.height(36.dp),
                                text = {
                                    Text(
                                        tr(
                                            "Hide toolbar now",
                                            "إخفاء الشريط الآن"
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1
                                    )
                                },
                                onClick = {
                                    onHideToolbar()
                                    menuExpanded = false
                                }
                            )

                            DropdownMenuItem(
                                modifier = Modifier.height(36.dp),
                                text = {
                                    Text(
                                        when (chromeMode) {
                                            "auto_toolbar" -> tr(
                                                "Auto-hide: toolbar",
                                                "إخفاء تلقائي: الشريط"
                                            )
                                            "auto_all" -> tr(
                                                "Auto-hide: toolbar + player",
                                                "إخفاء تلقائي: الشريط والمشغّل"
                                            )
                                            else -> tr(
                                                "Toolbar: always show",
                                                "الشريط: إظهار دائم"
                                            )
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1
                                    )
                                },
                                onClick = {
                                    onCycleChromeMode()
                                    menuExpanded = false
                                }
                            )

                            DropdownMenuItem(
                                modifier = Modifier.height(36.dp),
                                text = {
                                    Text(tr("Settings", "الإعدادات"), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                },
                                onClick = {
                                    menuExpanded = false
                                    onSettings()
                                }
                            )
                        }
                    }
                }

                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(
                        alpha = 0.35f
                    )
                )
            }
        }
    }
}

@Composable
private fun MenuCheck() {
    Icon(
        Icons.Default.Check,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary
    )
}
