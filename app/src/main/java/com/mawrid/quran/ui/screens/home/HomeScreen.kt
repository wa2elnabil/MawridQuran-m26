package com.mawrid.quran.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Brush
import androidx.compose.material.icons.filled.Home
import androidx.compose.ui.graphics.vector.ImageVector
import com.mawrid.quran.R
import com.mawrid.quran.audio.AudioController
import com.mawrid.quran.data.entity.BookmarkEntity
import com.mawrid.quran.data.entity.SurahEntity
import com.mawrid.quran.data.prefs.ReadingProgressSnapshot
import com.mawrid.quran.domain.model.PlaybackState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import com.mawrid.quran.data.prefs.ReadingProgressStore
import com.mawrid.quran.data.prefs.UserPrefsStore
import com.mawrid.quran.data.repository.QuranRepository
import com.mawrid.quran.ui.LocalAppLanguage
import com.mawrid.quran.ui.components.digits
import com.mawrid.quran.ui.components.num
import com.mawrid.quran.ui.components.OrnamentalDivider
import com.mawrid.quran.ui.components.MawridArtworkDivider
import com.mawrid.quran.ui.components.FloralBackdrop
import com.mawrid.quran.ui.components.OrnamentalDivider
import com.mawrid.quran.ui.components.tr
import com.mawrid.quran.ui.components.MawridFloralOrnament
import com.mawrid.quran.ui.components.MawridTopAppBar
import com.mawrid.quran.ui.components.MawridHeroBanner
import com.mawrid.quran.ui.theme.GoldAntique
import com.mawrid.quran.ui.screens.reader.JumpSheet
import kotlinx.coroutines.flow.collect

@Composable
private fun HomeDashboardHeader(onOpenSettings: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(244.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF123C30), Color(0xFF09251D))
                )
            )
    ) {
        Image(
            painter = painterResource(R.drawable.mawrid_home_hero_generated),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to Color(0xAA09251D),
                        0.48f to Color(0xB309261D),
                        1f to Color(0xF009261D)
                    )
                )
            )
        )
        Image(
            painter = painterResource(R.drawable.mawrid_geometric_pattern_generated),
            contentDescription = null,
            modifier = Modifier.fillMaxSize().alpha(0.10f),
            contentScale = ContentScale.Crop
        )
        MawridFloralOrnament(
            modifier = Modifier.align(Alignment.TopStart).size(142.dp),
            tint = Color(0xFFD7BC80),
            alpha = 0.12f
        )
        MawridFloralOrnament(
            modifier = Modifier.align(Alignment.BottomEnd).size(156.dp),
            tint = Color(0xFFD7BC80),
            alpha = 0.10f
        )
        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
        ) {
            Icon(
                Icons.Default.Settings,
                contentDescription = tr("Settings", "الإعدادات"),
                tint = Color(0xFFE8D5A6)
            )
        }
        Column(
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                "مَوْرِد",
                color = Color(0xFFE5C783),
                fontSize = 32.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 3.sp
            )
            Text(
                "Q U R A N",
                color = Color(0xFFD7BC80),
                style = MaterialTheme.typography.labelMedium,
                letterSpacing = 4.sp
            )
            Spacer(Modifier.height(12.dp))
            Text(
                tr("Assalamu Alaikum", "السلام عليكم"),
                color = Color(0xFFFFF8E9),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                tr("May Allah accept your good deeds.", "تقبّل الله صالح أعمالكم"),
                color = Color(0xFFE2D9C4),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun HomeBottomBar(
    onSearch: () -> Unit,
    onSurahs: () -> Unit,
    onDownloads: () -> Unit,
    onSettings: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(66.dp).padding(horizontal = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HomeNavItem(Modifier.weight(1f), Icons.Default.Home, tr("Home", "الرئيسية"), true) {}
            HomeNavItem(Modifier.weight(1f), Icons.Default.Search, tr("Search", "بحث"), false, onSearch)
            HomeNavItem(Modifier.weight(1f), Icons.Default.FormatListNumbered, tr("Surahs", "السور"), false, onSurahs)
            HomeNavItem(Modifier.weight(1f), Icons.Default.CloudDownload, tr("Downloads", "التنزيلات"), false, onDownloads)
            HomeNavItem(Modifier.weight(1f), Icons.Default.Settings, tr("Settings", "الإعدادات"), false, onSettings)
        }
    }
}

@Composable
private fun HomeNavItem(
    modifier: Modifier,
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = modifier.fillMaxSize().clickable(onClick = onClick).padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(23.dp))
        Text(
            label,
            color = tint,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@androidx.media3.common.util.UnstableApi
@Composable
fun HomeScreen(
    repository: QuranRepository,
    prefsStore: UserPrefsStore,
    audioController: AudioController? = null,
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

    val surahs by repository.observeSurahs().collectAsStateWithLifecycle(
        initialValue = emptyList()
    )

    // Read the saved location atomically so the surah and ayah always
    // belong to the same DataStore snapshot.
    val lastPosition by prefsStore.lastPosition.collectAsStateWithLifecycle(
        initialValue = null
    )

    val lastSurah = lastPosition?.surah ?: 1
    val lastAyah = lastPosition?.ayah ?: 1
    val lastPage = lastPosition?.page ?: 1

    val language = LocalAppLanguage.current
    val isArabic = language.lowercase().startsWith("ar")

    var showJump by remember { mutableStateOf(false) }
    var surahQuery by remember { mutableStateOf("") }

    val bookmarks by repository.observeBookmarks().collectAsStateWithLifecycle(
        initialValue = emptyList()
    )

    val playback by if (audioController != null) {
        audioController.state.collectAsStateWithLifecycle(initialValue = PlaybackState())
    } else {
        remember { mutableStateOf(PlaybackState()) }
    }

    val lastSurahEntity = surahs.firstOrNull { it.id == lastSurah }
    val lastName = lastSurahEntity
        ?.let { if (isArabic) it.nameAr else it.nameEn }
        ?: tr("Surah $lastSurah", "سورة ${num(lastSurah)}")
    val lastAyahCount = lastSurahEntity?.ayahCount ?: 1

    val filteredSurahs = remember(surahs, surahQuery, isArabic) {
        val q = surahQuery.trim()
        if (q.isEmpty()) {
            surahs
        } else {
            surahs.filter { s ->
                // digits() is not @Composable — safe inside remember {}.
                val western = digits(s.id, arabic = false)
                val indic = digits(s.id, arabic = true)
                s.id.toString() == q ||
                    western == q ||
                    indic == q ||
                    s.nameAr.contains(q, ignoreCase = true) ||
                    s.nameEn.contains(q, ignoreCase = true)
            }
        }
    }

    val recentBookmarks = remember(bookmarks) {
        bookmarks.sortedByDescending { it.createdAt }.take(5)
    }

    Scaffold(
        bottomBar = {
            HomeBottomBar(
                onSearch = onOpenSearch,
                onSurahs = { showJump = true },
                onDownloads = onOpenDownloads,
                onSettings = onOpenSettings
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                horizontal = 16.dp,
                vertical = 12.dp
            ),
            verticalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            item(key = "mawrid_dashboard_header") {
                HomeDashboardHeader(onOpenSettings = onOpenSettings)
            }

            item(key = "mawrid_divider_04") {
                MawridArtworkDivider(R.drawable.mawrid_divider_04, height = 42.dp)
            }

            item(key = "mawrid_continue_reading") {
                ContinueReadingCard(
                    surahName = lastName,
                    surahNumber = lastSurah,
                    ayah = lastAyah,
                    ayahCount = lastAyahCount,
                    page = lastPage,
                    onClick = { onOpenSurah(lastSurah, lastAyah) }
                )
            }

            if (playback.hasSession) {
                item(key = "mawrid_now_playing") {
                    NowPlayingCard(
                        state = playback,
                        surahName = surahs.firstOrNull { it.id == playback.surahId }
                            ?.let { if (isArabic) it.nameAr else it.nameEn }
                            ?: tr("Surah ${playback.surahId}", "سورة ${num(playback.surahId)}"),
                        onOpen = { onOpenSurah(playback.surahId, playback.ayahNumber) }
                    )
                }
            }

            item(key = "mawrid_divider_05") {
                MawridArtworkDivider(R.drawable.mawrid_divider_05, height = 42.dp)
            }

            item(key = "mawrid_dashboard_actions") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HomeActionCard(
                            modifier = Modifier.weight(1f),
                            title = tr("Read", "اقرأ"),
                            subtitle = tr("Open the Mushaf", "افتح المصحف"),
                            icon = { Icon(Icons.Default.FormatListNumbered, contentDescription = null) },
                            onClick = { onOpenSurah(lastSurah, lastAyah) }
                        )
                        HomeActionCard(
                            modifier = Modifier.weight(1f),
                            title = tr("Listen", "استمع"),
                            subtitle = tr("Quran audio", "تلاوة القرآن"),
                            icon = { Icon(Icons.Default.PlayArrow, contentDescription = null) },
                            onClick = onOpenDownloads
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HomeActionCard(
                            modifier = Modifier.weight(1f),
                            title = tr("Bookmarks", "العلامات"),
                            subtitle = tr("Your saved pages", "مواضعك المحفوظة"),
                            icon = { Icon(Icons.Default.Bookmark, contentDescription = null) },
                            onClick = onOpenBookmarks
                        )
                        HomeActionCard(
                            modifier = Modifier.weight(1f),
                            title = tr("Study", "تدبّر"),
                            subtitle = tr("Search and explore", "ابحث واستكشف"),
                            icon = { Icon(Icons.Default.Search, contentDescription = null) },
                            onClick = onOpenSearch
                        )
                    }
                }
            }

            item(key = "mawrid_divider_06") {
                MawridArtworkDivider(R.drawable.mawrid_divider_06, height = 42.dp)
            }

            item(key = "mawrid_daily_progress") {
                DailyReadingProgressCard(progress = readingProgress)
            }

            item {
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (showJump) {
        JumpSheet(
            repository = repository,
            surahs = surahs,
            bookmarks = bookmarks,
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
private fun DailyReadingProgressCard(progress: ReadingProgressSnapshot?) {
    val goal = progress?.dailyGoal ?: 5
    val visitedPages = progress?.todayVisitedPages?.size ?: 0
    val fraction = if (goal > 0) {
        (visitedPages.toFloat() / goal.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val streak = remember(progress?.history) { readingStreak(progress?.history.orEmpty()) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(104.dp).padding(horizontal = 17.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(70.dp)) {
                androidx.compose.material3.CircularProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeWidth = 6.dp
                )
                Text(
                    if (progress == null) "—" else "${(fraction * 100).toInt()}%",
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    tr("Daily Progress", "التقدم اليومي"),
                    color = Color(0xFFFFF4D8),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    if (progress == null) tr("Loading progress…", "جارٍ تحميل التقدم…")
                    else "${num(visitedPages)} / ${num(goal)} ${tr("pages", "صفحات")}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
                if (streak > 0) {
                    Text(
                        tr("${streak}-day streak", "سلسلة ${num(streak)} يوم"),
                        color = MaterialTheme.colorScheme.secondary,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
            Icon(
                Icons.Default.FormatListNumbered,
                contentDescription = null,
                tint = Color(0xFFD7BC80),
                modifier = Modifier.size(27.dp)
            )
        }
    }
}

@Composable
private fun ContinueReadingCard(
    surahName: String,
    surahNumber: Int,
    ayah: Int,
    ayahCount: Int,
    page: Int,
    onClick: () -> Unit
) {
    val fraction = (ayah.toFloat() / ayahCount.coerceAtLeast(1)).coerceIn(0f, 1f)
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().height(154.dp).clip(RoundedCornerShape(22.dp))
        ) {
            Image(
                painter = painterResource(R.drawable.mawrid_continue_reading_generated),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.horizontalGradient(
                        listOf(Color(0xE809261D), Color(0xB309261D), Color(0x552D2414))
                    )
                )
            )
            Row(
                modifier = Modifier.fillMaxSize().padding(start = 19.dp, end = 16.dp, top = 16.dp, bottom = 15.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        tr("Continue Reading", "متابعة القراءة"),
                        color = Color(0xFFFFF6E4),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "$surahName  ·  ${tr("Page", "صفحة")} ${num(page)}",
                        color = Color(0xFFE9DDBF),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(4.dp))
                    androidx.compose.material3.LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier.fillMaxWidth(0.88f).height(4.dp),
                        color = Color(0xFFE0BD70),
                        trackColor = Color(0x668F9B8E)
                    )
                    Text(
                        "${tr("Surah", "سورة")} ${num(surahNumber)}  ·  ${tr("Ayah", "آية")} ${num(ayah)}",
                        color = Color(0xFFD9D3C4),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFFFE8B4),
                    contentColor = Color(0xFF183A2E),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.PlayArrow, contentDescription = tr("Continue reading", "متابعة القراءة"), modifier = Modifier.size(29.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        com.mawrid.quran.ui.components.OrnamentalDivider(muted = true)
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
        modifier = modifier.height(104.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(19.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.82f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 15.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = RoundedCornerShape(11.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(36.dp)
            ) {
                BoxIconContent(icon = icon)
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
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
private fun SurahRow(surah: SurahEntity, language: String, onClick: () -> Unit) {
    val isArabic = language.lowercase().startsWith("ar")
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(42.dp)) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(num(surah.id), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(if (isArabic) surah.nameAr else surah.nameEn, style = MaterialTheme.typography.titleMedium)
                Text(revelationLabel(surah.revelationType, language), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }
            Text("${num(surah.ayahCount)} ${tr("ayahs", "آية")}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}


private data class WeekDayCell(
    val label: String,
    val pages: Int
)

/** Last 7 local calendar days, oldest → newest. */
private fun lastSevenDays(
    history: Map<String, Set<Int>>
): List<WeekDayCell> {
    val fmt = SimpleDateFormat("yyyyMMdd", Locale.US)
    val dayFmt = SimpleDateFormat("EE", Locale.getDefault())
    val cal = Calendar.getInstance()
    val cells = ArrayList<WeekDayCell>(7)
    for (offset in 6 downTo 0) {
        val c = Calendar.getInstance()
        c.add(Calendar.DAY_OF_YEAR, -offset)
        val key = fmt.format(c.time)
        val pages = history[key]?.size ?: 0
        cells.add(WeekDayCell(label = dayFmt.format(c.time), pages = pages))
    }
    return cells
}

/**
 * Consecutive days with at least one visited page, ending today
 * (or yesterday if today is still empty).
 */
private fun readingStreak(
    history: Map<String, Set<Int>>
): Int {
    val fmt = SimpleDateFormat("yyyyMMdd", Locale.US)
    val cal = Calendar.getInstance()
    var streak = 0
    val todayKey = fmt.format(cal.time)
    if (history[todayKey].isNullOrEmpty()) {
        cal.add(Calendar.DAY_OF_YEAR, -1)
    }
    while (true) {
        val key = fmt.format(cal.time)
        val pages = history[key]
        if (pages.isNullOrEmpty()) break
        streak++
        cal.add(Calendar.DAY_OF_YEAR, -1)
        if (streak > 365) break
    }
    return streak
}

@Composable
private fun NowPlayingCard(
    state: PlaybackState,
    surahName: String,
    onOpen: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    tr("Now playing", "يُتلى الآن"),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "$surahName · ${tr("Ayah", "آية")} ${num(state.ayahNumber)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    if (state.isPlaying) {
                        tr("Playing — tap to open", "تشغيل — اضغط للفتح")
                    } else {
                        tr("Paused — tap to open", "متوقف — اضغط للفتح")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Icon(
                Icons.Default.PlayArrow,
                contentDescription = null
            )
        }
    }
}

@Composable
private fun BookmarkMiniRow(title: String, subtitle: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Default.Bookmark, null, Modifier.padding(10.dp), tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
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
