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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.filled.Home
import androidx.compose.ui.graphics.vector.ImageVector
import com.mawrid.quran.R
import com.mawrid.quran.audio.AudioController
import com.mawrid.quran.data.entity.BookmarkEntity
import com.mawrid.quran.data.entity.SurahEntity
import com.mawrid.quran.domain.model.PlaybackState
import java.util.Locale
import com.mawrid.quran.data.prefs.UserPrefsStore
import com.mawrid.quran.data.repository.QuranRepository
import com.mawrid.quran.ui.LocalAppLanguage
import com.mawrid.quran.ui.LocalAppTheme
import com.mawrid.quran.ui.components.digits
import com.mawrid.quran.ui.components.num
import com.mawrid.quran.ui.components.OrnamentalDivider
import com.mawrid.quran.ui.components.MawridArtworkDivider
import com.mawrid.quran.ui.components.OrnamentalDivider
import com.mawrid.quran.ui.components.tr
import com.mawrid.quran.ui.components.MawridTopAppBar
import com.mawrid.quran.ui.components.MawridHeroBanner
import com.mawrid.quran.ui.theme.GoldAntique
import com.mawrid.quran.ui.theme.homeHeroArtwork
import com.mawrid.quran.ui.theme.homePatternArtwork
import com.mawrid.quran.ui.theme.continueReadingArtwork
import com.mawrid.quran.ui.theme.homeReadArtwork
import com.mawrid.quran.ui.theme.homeSearchArtwork
import com.mawrid.quran.ui.theme.homeListenArtwork
import com.mawrid.quran.ui.theme.homeBookmarksArtwork
import com.mawrid.quran.ui.theme.themeArtworkTokens
import com.mawrid.quran.ui.screens.reader.JumpSheet

@Composable
private fun HomeDashboardHeader(onOpenSettings: () -> Unit) {
    val appTheme = LocalAppTheme.current
    val artworkTokens = themeArtworkTokens(appTheme)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(184.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.verticalGradient(
                    listOf(artworkTokens.heroGradientStart, artworkTokens.heroGradientEnd)
                )
            )
    ) {
        Image(
            painter = painterResource(
                homeHeroArtwork(appTheme)
            ),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to artworkTokens.heroScrimTop,
                        0.48f to artworkTokens.heroScrimMiddle,
                        1f to artworkTokens.heroScrimBottom
                    )
                )
            )
        )
        Image(
            painter = painterResource(
                homePatternArtwork(appTheme)
            ),
            contentDescription = null,
            modifier = Modifier.fillMaxSize().alpha(0.10f),
            contentScale = ContentScale.Crop
        )
        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
        ) {
            Icon(
                Icons.Default.Settings,
                contentDescription = tr("Settings", "الإعدادات"),
                tint = artworkTokens.settingsIcon
            )
        }
        Column(
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                "مَوْرِد",
                color = artworkTokens.brandTitle,
                fontSize = 32.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 3.sp
            )
            Text(
                "Q U R A N",
                color = artworkTokens.brandSubtitle,
                style = MaterialTheme.typography.labelMedium,
                letterSpacing = 4.sp
            )
            Spacer(Modifier.height(12.dp))
            Text(
                tr("Assalamu Alaikum", "السلام عليكم"),
                color = artworkTokens.greetingTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                tr("May Allah accept your good deeds.", "تقبّل الله صالح أعمالكم"),
                color = artworkTokens.greetingBody,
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
                            artwork = homeReadArtwork(LocalAppTheme.current),
                            icon = Icons.Default.FormatListNumbered,
                            onClick = { onOpenSurah(lastSurah, lastAyah) }
                        )
                        HomeActionCard(
                            modifier = Modifier.weight(1f),
                            title = tr("Audio", "الصوتيات"),
                            artwork = homeListenArtwork(LocalAppTheme.current),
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
                            artwork = homeBookmarksArtwork(LocalAppTheme.current),
                            onClick = onOpenBookmarks
                        )
                        HomeActionCard(
                            modifier = Modifier.weight(1f),
                            title = tr("Search", "بحث"),
                            artwork = homeSearchArtwork(LocalAppTheme.current),
                            onClick = onOpenSearch
                        )
                    }
                }
            }

            item(key = "mawrid_divider_06") {
                MawridArtworkDivider(R.drawable.mawrid_divider_06, height = 42.dp)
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
private fun ContinueReadingCard(
    surahName: String,
    surahNumber: Int,
    ayah: Int,
    ayahCount: Int,
    page: Int,
    onClick: () -> Unit
) {
    val appTheme = LocalAppTheme.current
    val artworkTokens = themeArtworkTokens(appTheme)
    val isArabic = LocalAppLanguage.current.lowercase().startsWith("ar")
    val fraction = (ayah.toFloat() / ayahCount.coerceAtLeast(1)).coerceIn(0f, 1f)
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().height(126.dp).clip(RoundedCornerShape(22.dp))
        ) {
            Image(
                painter = painterResource(
                    continueReadingArtwork(appTheme)
                ),
                contentDescription = null,
                modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = if (isArabic) -1f else 1f },
                contentScale = ContentScale.Crop
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.horizontalGradient(
                        artworkTokens.continueReadingGradient.let { if (isArabic) it.reversed() else it }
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
                        color = artworkTokens.continueTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "$surahName  ·  ${tr("Page", "صفحة")} ${num(page)}",
                        color = artworkTokens.continueSubtitle,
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
    artwork: Int? = null,
    icon: ImageVector? = null,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.height(126.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(19.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.82f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        if (artwork != null) {
            Box(
                Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 7.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Image(
                    painter = painterResource(artwork),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    contentColor = MaterialTheme.colorScheme.onSurface
                ) {
                    Text(
                        title,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        } else {
            Column(
                Modifier.fillMaxSize().padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        icon ?: Icons.Default.FormatListNumbered,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
        }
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
