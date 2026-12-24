
package com.mawrid.quran.ui.screens.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mawrid.quran.R
import com.mawrid.quran.data.entity.SurahEntity
import com.mawrid.quran.data.prefs.ReadingProgressSnapshot
import com.mawrid.quran.data.prefs.ReadingProgressStore
import com.mawrid.quran.data.prefs.UserPrefsStore
import com.mawrid.quran.data.repository.QuranRepository
import com.mawrid.quran.ui.LocalAppLanguage
import com.mawrid.quran.ui.components.num
import com.mawrid.quran.ui.components.tr
import com.mawrid.quran.ui.screens.reader.JumpSheet
import kotlinx.coroutines.flow.collect

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    repository: QuranRepository,
    prefsStore: UserPrefsStore,
    onOpenSurah: (surahId: Int, ayah: Int) -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: () -> Unit
) {
    val context = LocalContext.current

    val readingProgressStore = remember(context) {
        ReadingProgressStore(context)
    }

    val readingProgress by produceState<ReadingProgressSnapshot?>(
        initialValue = null,
        readingProgressStore
    ) {
        readingProgressStore.progress.collect { snapshot ->
            value = snapshot
        }
    }

    val surahs by repository.observeSurahs().collectAsState(
        initial = emptyList()
    )

    // Read the saved location atomically so the surah and ayah always
    // belong to the same DataStore snapshot.
    val lastPosition by prefsStore.lastPosition.collectAsState(
        initial = null
    )

    val lastSurah = lastPosition?.surah ?: 1
    val lastAyah = lastPosition?.ayah ?: 1
    val lastPage = lastPosition?.page ?: 1

    val language = LocalAppLanguage.current
    val isArabic = language.lowercase().startsWith("ar")

    var showJump by remember { mutableStateOf(false) }

    val lastName = surahs
        .firstOrNull { it.id == lastSurah }
        ?.let { if (isArabic) it.nameAr else it.nameEn }
        ?: tr("Surah $lastSurah", "سورة ${num(lastSurah)}")

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            tr(
                                "Your Quran companion",
                                "رفيقك لقراءة القرآن"
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = tr(
                                "Settings",
                                "الإعدادات"
                            )
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                horizontal = 16.dp,
                vertical = 12.dp
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                ContinueReadingCard(
                    surahName = lastName,
                    surahNumber = lastSurah,
                    ayah = lastAyah,
                    page = lastPage,
                    onClick = {
                        onOpenSurah(lastSurah, lastAyah)
                    }
                )
            }

            item {
                DailyReadingProgressCard(
                    progress = readingProgress
                )
            }

            item {
                SectionHeading(
                    title = tr("Quick access", "وصول سريع"),
                    subtitle = tr(
                        "Everything you need, one tap away",
                        "كل ما تحتاجه بلمسة واحدة"
                    )
                )

                Spacer(Modifier.height(10.dp))

                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HomeActionCard(
                            modifier = Modifier.weight(1f),
                            title = tr("Search", "بحث"),
                            subtitle = tr(
                                "Find an ayah or surah",
                                "ابحث عن آية أو سورة"
                            ),
                            icon = {
                                Icon(
                                    Icons.Default.Search,
                                    contentDescription = null
                                )
                            },
                            onClick = onOpenSearch
                        )

                        HomeActionCard(
                            modifier = Modifier.weight(1f),
                            title = tr("Go to", "انتقال"),
                            subtitle = tr(
                                "Choose a location",
                                "اختر موضعًا"
                            ),
                            icon = {
                                Icon(
                                    Icons.Default.FormatListNumbered,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                showJump = true
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HomeActionCard(
                            modifier = Modifier.weight(1f),
                            title = tr("Bookmarks", "العلامات المرجعية"),
                            subtitle = tr(
                                "Your saved places",
                                "مواضعك المحفوظة"
                            ),
                            icon = {
                                Icon(
                                    Icons.Default.Bookmark,
                                    contentDescription = null
                                )
                            },
                            onClick = onOpenBookmarks
                        )

                        HomeActionCard(
                            modifier = Modifier.weight(1f),
                            title = tr("Offline library", "المكتبة دون اتصال"),
                            subtitle = tr(
                                "Translations and tafsir",
                                "الترجمات والتفسير"
                            ),
                            icon = {
                                Icon(
                                    Icons.Default.CloudDownload,
                                    contentDescription = null
                                )
                            },
                            onClick = onOpenDownloads
                        )
                    }
                }
            }

            item {
                SectionHeading(
                    title = tr("Browse surahs", "تصفّح السور"),
                    subtitle = tr(
                        "Choose a surah to start reading",
                        "اختر سورة لبدء القراءة"
                    )
                )
            }

            if (surahs.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor =
                                MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Text(
                            tr(
                                "Loading surahs…",
                                "جارٍ تحميل السور…"
                            ),
                            modifier = Modifier.padding(20.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(
                    items = surahs,
                    key = { it.id }
                ) { surah ->
                    SurahRow(
                        surah = surah,
                        language = language,
                        onClick = {
                            onOpenSurah(surah.id, 1)
                        }
                    )
                }
            }

            item {
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showJump) {
        JumpSheet(
            repository = repository,
            surahs = surahs,
            onPick = { surah, ayah ->
                showJump = false
                onOpenSurah(surah, ayah)
            },
            onDismiss = {
                showJump = false
            }
        )
    }
}

@Composable
private fun DailyReadingProgressCard(
    progress: ReadingProgressSnapshot?
) {
    val goal = progress?.dailyGoal ?: 5
    val visitedPages = progress?.todayVisitedPages?.size ?: 0
    val fraction = if (goal > 0) {
        (visitedPages.toFloat() / goal.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 1.dp
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        tr("Daily reading goal", "هدف القراءة اليومي"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        if (progress == null) {
                            tr("Loading your progress…", "جارٍ تحميل تقدمك…")
                        } else if (progress.todayGoalReached) {
                            tr("Today's goal completed", "تم تحقيق هدف اليوم")
                        } else {
                            tr("A little reading every day", "قليل من القراءة كل يوم")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = if (progress == null) "—" else "$visitedPages/$goal",
                        modifier = Modifier.padding(
                            horizontal = 12.dp,
                            vertical = 8.dp
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    tr(
                        "$visitedPages distinct pages read",
                        "$visitedPages صفحات مختلفة قُرئت"
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    tr(
                        "Goal: $goal pages",
                        "الهدف: $goal صفحات"
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ContinueReadingCard(
    surahName: String,
    surahNumber: Int,
    ayah: Int,
    page: Int,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.dp
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    tr("CONTINUE READING", "متابعة القراءة"),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Bold
                )

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(
                        alpha = 0.12f
                    ),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.padding(7.dp)
                    )
                }
            }

            Text(
                surahName,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Bold
            )

            Text(
                "${tr("Surah", "سورة")} ${num(surahNumber)}  ·  " +
                    "${tr("Ayah", "آية")} ${num(ayah)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "${tr("Page", "صفحة")} ${num(page)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )

                Text(
                    tr(
                        "Resume reading",
                        "استئناف القراءة"
                    ) + if (LocalAppLanguage.current == "ar") "  ←" else "  →",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun SectionHeading(
    title: String,
    subtitle: String
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun HomeActionCard(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .height(116.dp)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 1.dp
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary.copy(
                    alpha = 0.12f
                ),
                contentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            ) {
                BoxIconContent(icon = icon)
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
private fun BoxIconContent(
    icon: @Composable () -> Unit
) {
    androidx.compose.foundation.layout.Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        icon()
    }
}

@Composable
private fun SurahRow(
    surah: SurahEntity,
    language: String,
    onClick: () -> Unit
) {
    val isArabic = language.lowercase().startsWith("ar")

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 1.dp
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(40.dp)
            ) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = num(surah.id),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = if (isArabic) {
                        surah.nameAr
                    } else {
                        surah.nameEn
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = revelationLabel(
                        surah.revelationType,
                        language
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            Text(
                text = "${num(surah.ayahCount)} ${tr("ayahs", "آية")}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End
            )
        }
    }
}

private fun revelationLabel(
    type: String,
    language: String
): String {
    val isMeccan = type.contains("Mecc", ignoreCase = true) ||
        type.contains("مك")

    return when {
        language.lowercase().startsWith("ar") && isMeccan -> "مكية"
        language.lowercase().startsWith("ar") -> "مدنية"
        isMeccan -> "Meccan"
        else -> "Medinan"
    }
}
