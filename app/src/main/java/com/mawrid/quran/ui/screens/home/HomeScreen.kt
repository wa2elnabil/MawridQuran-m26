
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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
import com.mawrid.quran.ui.components.FloralBackdrop
import com.mawrid.quran.ui.components.OrnamentalDivider
import com.mawrid.quran.ui.components.tr
import com.mawrid.quran.ui.components.MawridTopAppBar
import com.mawrid.quran.ui.components.MawridHeroBanner
import com.mawrid.quran.ui.theme.GoldAntique
import com.mawrid.quran.ui.screens.reader.JumpSheet
import kotlinx.coroutines.flow.collect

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
        topBar = {
            MawridTopAppBar(
                title = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            tr(
                                "Madinah mushaf · offline first",
                                "مصحف المدينة · دون اتصال أولًا"
                            ),
                            style = MaterialTheme.typography.labelMedium,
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
        FloralBackdrop(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                horizontal = 18.dp,
                vertical = 14.dp
            ),
            verticalArrangement = Arrangement.spacedBy(15.dp)
        ) {
            item(key = "mawrid_home_artwork") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(218.dp)
                        .clip(RoundedCornerShape(28.dp))
                ) {
                    Image(
                        painter = painterResource(R.drawable.mawrid_home_hero_generated),
                        contentDescription = tr("Mawrid Quran manuscript and architectural artwork", "مصحف وزخارف معمارية"),
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        Modifier.fillMaxSize().background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                0f to Color(0x120B2922),
                                0.48f to Color(0x260B2922),
                                1f to Color(0xD90B2922)
                            )
                        )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                             .padding(horizontal = 21.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            tr("بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ", "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ"),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFFFFE7B2),
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            tr("A quieter place for your daily wird", "مساحتك الهادئة لوردك اليومي"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFFFF8EA)
                        )
                    }
                    Surface(
                        modifier = Modifier.align(Alignment.TopEnd).padding(14.dp),
                        shape = RoundedCornerShape(50),
                        color = Color(0x55301F12),
                        contentColor = Color(0xFFFFE7B2)
                    ) {
                        Text(
                            tr("مَوْرِد", "مَوْرِد"),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            item {
                ContinueReadingCard(
                    surahName = lastName,
                    surahNumber = lastSurah,
                    ayah = lastAyah,
                    ayahCount = lastAyahCount,
                    page = lastPage,
                    onClick = {
                        onOpenSurah(lastSurah, lastAyah)
                    }
                )
            }

            if (playback.hasSession) {
                item {
                    NowPlayingCard(
                        state = playback,
                        surahName = surahs.firstOrNull { it.id == playback.surahId }
                            ?.let { if (isArabic) it.nameAr else it.nameEn }
                            ?: tr(
                                "Surah ${playback.surahId}",
                                "سورة ${num(playback.surahId)}"
                            ),
                        onOpen = {
                            onOpenSurah(playback.surahId, playback.ayahNumber)
                        }
                    )
                }
            }

            item {
                DailyReadingProgressCard(
                    progress = readingProgress
                )
            }

            if (recentBookmarks.isNotEmpty()) {
                item {
                    SectionHeading(
                        title = tr("Your saved places", "مواضعك المحفوظة"),
                        subtitle = tr(
                            "Jump back to a bookmark",
                            "عد إلى علامة محفوظة"
                        )
                    )
                    Spacer(Modifier.height(10.dp))
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        recentBookmarks.forEach { b ->
                            val name = surahs.firstOrNull { it.id == b.surahId }
                                ?.let { if (isArabic) it.nameAr else it.nameEn }
                                ?: num(b.surahId)
                            BookmarkMiniRow(
                                title = name,
                                subtitle = "${tr("Ayah", "آية")} ${num(b.ayahNumber)}" +
                                    if (b.note.isNotBlank()) " · ${b.note.take(32)}" else "",
                                onClick = {
                                    onOpenSurah(b.surahId, b.ayahNumber)
                                }
                            )
                        }
                    }
                }
            }

            item {
                SectionHeading(
                    title = tr("Explore Mawrid", "اكتشف موارد"),
                    subtitle = tr(
                        "Your reading tools, thoughtfully gathered",
                        "أدوات قراءتك في مكان واحد"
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
                            title = tr("Audio downloads", "تنزيلات الصوت"),
                            subtitle = tr(
                                "Reciters and offline surahs",
                                "القراء والسور دون اتصال"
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
                    title = tr("The Holy Quran", "القرآن الكريم"),
                    subtitle = tr(
                        "Browse all 114 surahs",
                        "تصفّح سور القرآن الكريم"
                    )
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = surahQuery,
                    onValueChange = { surahQuery = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text(tr("Search surahs", "بحث في السور"))
                    },
                    placeholder = {
                        Text(tr("e.g. Baqarah or 2", "مثال: البقرة أو ٢"))
                    }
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
            } else if (filteredSurahs.isEmpty()) {
                item {
                    Text(
                        tr("No matching surahs.", "لا توجد سور مطابقة."),
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(
                    items = filteredSurahs,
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
        } // FloralBackdrop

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
    val history = progress?.history.orEmpty()
    val week = remember(history) { lastSevenDays(history) }
    val streak = remember(history) { readingStreak(history) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, GoldAntique.copy(alpha = 0.28f)),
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
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                if (LocalAppLanguage.current == "ar") {
                    "الهدف: $goal صفحات"
                } else {
                    "Goal: $goal pages"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (streak > 0) {
                Text(
                    tr(
                        "Streak: $streak day(s)",
                        "سلسلة: ${num(streak)} يوم"
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                week.forEach { day ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (day.pages > 0) {
                                MaterialTheme.colorScheme.primary.copy(
                                    alpha = (0.25f + 0.6f * (day.pages / 10f)
                                        .coerceIn(0f, 1f))
                                )
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            modifier = Modifier.size(28.dp),
                            content = {}
                        )
                        Text(
                            day.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContinueReadingCard(
    surahName: String, surahNumber: Int, ayah: Int, ayahCount: Int, page: Int, onClick: () -> Unit
) {
    val fraction = (ayah.toFloat() / ayahCount.coerceAtLeast(1)).coerceIn(0f, 1f)
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(188.dp)
                .clip(RoundedCornerShape(26.dp))
        ) {
            Image(
                painter = painterResource(R.drawable.mawrid_continue_reading_generated),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xB30B2922))
            )
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 19.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        tr("YOUR READING JOURNEY", "رحلتك مع القرآن"),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFD7BC80),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = CircleShape,
                        color = Color(0x2ED7BC80),
                        contentColor = Color(0xFFFFF8E9),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, null, Modifier.padding(8.dp))
                    }
                }
                Text(
                    surahName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color(0xFFFFF8E9)
                )
                Text(
                    "${tr("Surah", "سورة")} ${num(surahNumber)}  ·  ${tr("Ayah", "آية")} ${num(ayah)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFE8E0D0)
                )
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier.fillMaxWidth().height(3.dp),
                    color = Color(0xFFD7BC80),
                    trackColor = Color(0x55FFFFFF)
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${tr("Page", "صفحة")} ${num(page)}  ·  ${num(ayah)}/${num(ayahCount)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFE8E0D0)
                    )
                    Text(
                        tr("RESUME  →", "متابعة القراءة  ←"),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFFFFD98F)
                    )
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
    modifier: Modifier = Modifier, title: String, subtitle: String, icon: @Composable () -> Unit, onClick: () -> Unit
) {
    Card(
        modifier = modifier.height(112.dp).clickable(onClick = onClick),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 13.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.primary, modifier = Modifier.size(38.dp)) {
                BoxIconContent(icon = icon)
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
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
