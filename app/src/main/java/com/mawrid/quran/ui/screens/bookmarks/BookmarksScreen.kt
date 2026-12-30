package com.mawrid.quran.ui.screens.bookmarks

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.mawrid.quran.data.entity.BookmarkEntity
import com.mawrid.quran.data.entity.SurahEntity
import com.mawrid.quran.data.repository.QuranRepository
import com.mawrid.quran.ui.LocalAppLanguage
import com.mawrid.quran.ui.LocalAppTheme
import com.mawrid.quran.domain.model.AppTheme
import com.mawrid.quran.ui.theme.GoldAntique
import com.mawrid.quran.ui.components.BookmarkColors
import com.mawrid.quran.ui.components.num
import com.mawrid.quran.ui.components.tr
import com.mawrid.quran.ui.components.MawridTopAppBar
import com.mawrid.quran.ui.components.FloralBackdrop
import com.mawrid.quran.ui.components.MawridHeroBanner
import com.mawrid.quran.ui.components.MawridArtworkPanel
import com.mawrid.quran.ui.components.MawridArtworkDivider
import com.mawrid.quran.R
import kotlinx.coroutines.launch

private const val ALL_COLLECTIONS = "__all_collections__"
private const val UNSORTED_COLLECTION = "Unsorted"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksScreen(
    repository: QuranRepository,
    onOpenAyah: (surahId: Int, ayah: Int) -> Unit,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val bookmarks by repository.observeBookmarks()
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val collections by repository.observeBookmarkCollections()
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val scope = rememberCoroutineScope()
    val ar = LocalAppLanguage.current == "ar"

    var surahs by remember {
        mutableStateOf<Map<Int, SurahEntity>>(emptyMap())
    }

    var selectedCollection by remember {
        mutableStateOf(ALL_COLLECTIONS)
    }

    var collectionMenuExpanded by remember {
        mutableStateOf(false)
    }

    var bookmarkMenuTarget by remember {
        mutableStateOf<BookmarkEntity?>(null)
    }

    var newCollectionDialog by remember {
        mutableStateOf(false)
    }

    var newCollectionName by remember {
        mutableStateOf("")
    }

    var collectionError by remember {
        mutableStateOf(false)
    }

    LaunchedEffect(Unit) {
        surahs = repository.getSurahs().associateBy { it.id }
    }

    LaunchedEffect(collections) {
        if (
            selectedCollection != ALL_COLLECTIONS &&
            selectedCollection !in collections
        ) {
            selectedCollection = ALL_COLLECTIONS
        }
    }

    val filteredBookmarks = remember(bookmarks, selectedCollection) {
        if (selectedCollection == ALL_COLLECTIONS) {
            bookmarks
        } else {
            bookmarks.filter {
                it.collectionName == selectedCollection
            }
        }
    }

    val grouped = remember(filteredBookmarks) {
        filteredBookmarks
            .groupBy { it.collectionName }
            .toSortedMap(String.CASE_INSENSITIVE_ORDER)
    }

    val allCollectionsLabel = tr("All bookmarks", "كل العلامات المرجعية")
    val unsortedLabel = tr("Unsorted", "غير مصنّف")
    val createCollectionLabel = tr("Create collection", "إنشاء مجموعة")
    val moveToLabel = tr("Move to collection", "نقل إلى مجموعة")
    val newCollectionLabel = tr("New collection name", "اسم المجموعة الجديدة")

    Scaffold(
        topBar = {
            MawridTopAppBar(
                title = {
                    Text(tr("Bookmarks", "العلامات المرجعية"))
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = tr("Back", "رجوع")
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = tr("Settings", "الإعدادات")
                        )
                    }
                }
            )
        }
    ) { padding ->

                FloralBackdrop(Modifier.fillMaxSize()) {
        if (bookmarks.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                MawridHeroBanner(
                    title = tr("Your saved places", "مواضعك المحفوظة"),
                    subtitle = tr(
                        "Bookmarks and personal notes stay close at hand.",
                        "علاماتك المرجعية وملاحظاتك في متناول يدك."
                    ),
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                MawridArtworkDivider(R.drawable.mawrid_divider_01, modifier = Modifier.padding(horizontal = 28.dp), height = 42.dp)
                MawridArtworkPanel(
                    imageRes = if (LocalAppTheme.current == AppTheme.MADINAH_CREAM)
                        R.drawable.mawrid_empty_bookmarks_brown
                    else R.drawable.mawrid_empty_bookmarks,
                    contentDescription = tr("Bookmark collection illustration", "رسم توضيحي للعلامات المرجعية"),
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 8.dp),
                    height = 172.dp
                )

                Text(
                    text = tr(
                        "No bookmarks yet",
                        "لا توجد علامات مرجعية بعد"
                    ),
                    modifier = Modifier.padding(top = 12.dp),
                    style = MaterialTheme.typography.titleMedium
                )

                Text(
                    text = tr(
                        "Save an ayah while reading to find it here.",
                        "احفظ آية أثناء القراءة لتظهر هنا."
                    ),
                    modifier = Modifier.padding(
                        horizontal = 32.dp,
                        vertical = 8.dp
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {

                item(key = "bookmarks_hero") {
                    MawridHeroBanner(
                        title = tr("Your saved places", "مواضعك المحفوظة"),
                        subtitle = tr(
                            "${num(bookmarks.size)} saved ayahs across your collections.",
                            "${num(bookmarks.size)} آية محفوظة ضمن مجموعاتك."
                        ),
                        modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
                    )
                }

                item(key = "collection_filter") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp, bottom = 8.dp)
                    ) {
                        Text(
                            text = tr("Your collections", "مجموعاتك"),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Box(
                            modifier = Modifier.padding(top = 6.dp)
                        ) {
                            TextButton(
                                onClick = {
                                    collectionMenuExpanded = true
                                }
                            ) {
                                Icon(
                                    Icons.Default.Folder,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .padding(end = 8.dp)
                                        .size(18.dp)
                                )

                                Text(
                                    when (selectedCollection) {
                                        ALL_COLLECTIONS -> allCollectionsLabel
                                        UNSORTED_COLLECTION -> unsortedLabel
                                        else -> selectedCollection
                                    }
                                )

                                Text(
                                    text = "  ▾",
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            DropdownMenu(
                                expanded = collectionMenuExpanded,
                                onDismissRequest = {
                                    collectionMenuExpanded = false
                                }
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(allCollectionsLabel)
                                    },
                                    onClick = {
                                        selectedCollection = ALL_COLLECTIONS
                                        collectionMenuExpanded = false
                                    }
                                )

                                collections.forEach { collection ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (collection == UNSORTED_COLLECTION) {
                                                    unsortedLabel
                                                } else {
                                                    collection
                                                }
                                            )
                                        },
                                        onClick = {
                                            selectedCollection = collection
                                            collectionMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        Text(
                            text = tr(
                                "${filteredBookmarks.size} saved ayahs",
                                "${num(filteredBookmarks.size)} آية محفوظة"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                grouped.forEach { (collectionName, collectionBookmarks) ->

                    item(key = "collection_$collectionName") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    top = 12.dp,
                                    bottom = 4.dp
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Folder,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )

                            Text(
                                text = if (
                                    collectionName == UNSORTED_COLLECTION
                                ) {
                                    unsortedLabel
                                } else {
                                    collectionName
                                },
                                modifier = Modifier.padding(start = 8.dp),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )

                            Text(
                                text = "  (${num(collectionBookmarks.size)})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    val bySurah = collectionBookmarks
                        .groupBy { it.surahId }
                        .toSortedMap()

                    bySurah.forEach { (surahId, surahBookmarks) ->

                        item(key = "surah_${collectionName}_$surahId") {
                            Text(
                                text = "${num(surahId)} · " +
                                    (
                                        surahs[surahId]?.let {
                                            if (ar) it.nameAr else it.nameEn
                                        } ?: ""
                                    ),
                                modifier = Modifier.padding(
                                    top = 8.dp,
                                    bottom = 2.dp
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        surahBookmarks
                            .sortedBy { it.ayahNumber }
                            .forEach { bookmark ->

                                item(key = "bookmark_${bookmark.id}") {
                                    var menuExpanded by remember(
                                        bookmark.id
                                    ) {
                                        mutableStateOf(false)
                                    }

                                    Card(
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    onOpenAyah(
                                                        bookmark.surahId,
                                                        bookmark.ayahNumber
                                                    )
                                                }
                                                .padding(
                                                    start = 14.dp,
                                                    top = 12.dp,
                                                    bottom = 12.dp,
                                                    end = 4.dp
                                                ),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        BookmarkColors[
                                                            bookmark.color.coerceIn(
                                                                0,
                                                                BookmarkColors.lastIndex
                                                            )
                                                        ]
                                                    )
                                            )

                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(start = 12.dp)
                                            ) {
                                                Text(
                                                    text = "${num(bookmark.surahId)}:${num(bookmark.ayahNumber)}",
                                                    style = MaterialTheme.typography.titleMedium
                                                )

                                                if (bookmark.note.isNotBlank()) {
                                                    Text(
                                                        text = bookmark.note,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }

                                            Box {
                                                IconButton(
                                                    onClick = {
                                                        menuExpanded = true
                                                    }
                                                ) {
                                                    Icon(
                                                        Icons.Default.MoreVert,
                                                        contentDescription = tr(
                                                            "Bookmark actions",
                                                            "إجراءات العلامة المرجعية"
                                                        )
                                                    )
                                                }

                                                DropdownMenu(
                                                    expanded = menuExpanded,
                                                    onDismissRequest = {
                                                        menuExpanded = false
                                                    }
                                                ) {
                                                    DropdownMenuItem(
                                                        text = {
                                                            Text(moveToLabel)
                                                        },
                                                        leadingIcon = {
                                                            Icon(
                                                                Icons.Default.Folder,
                                                                contentDescription = null
                                                            )
                                                        },
                                                        onClick = {
                                                            menuExpanded = false
                                                            bookmarkMenuTarget = bookmark
                                                        }
                                                    )

                                                    DropdownMenuItem(
                                                        text = {
                                                            Text(
                                                                tr(
                                                                    "Delete bookmark",
                                                                    "حذف العلامة المرجعية"
                                                                )
                                                            )
                                                        },
                                                        leadingIcon = {
                                                            Icon(
                                                                Icons.Default.Delete,
                                                                contentDescription = null
                                                            )
                                                        },
                                                        onClick = {
                                                            menuExpanded = false
                                                            scope.launch {
                                                                repository.removeBookmark(
                                                                    bookmark.surahId,
                                                                    bookmark.ayahNumber
                                                                )
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                    }
                }
            }
        }
    }

    bookmarkMenuTarget?.let { bookmark ->
        AlertDialog(
            onDismissRequest = {
                bookmarkMenuTarget = null
            },
            title = {
                Text(moveToLabel)
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    collections.forEach { collection ->
                        TextButton(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                scope.launch {
                                    repository.moveBookmarkToCollection(
                                        bookmark.surahId,
                                        bookmark.ayahNumber,
                                        collection
                                    )
                                }
                                bookmarkMenuTarget = null
                            }
                        ) {
                            Text(
                                if (collection == UNSORTED_COLLECTION) {
                                    unsortedLabel
                                } else {
                                    collection
                                }
                            )
                        }
                    }

                    TextButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            bookmarkMenuTarget = null
                            newCollectionName = ""
                            collectionError = false
                            newCollectionDialog = true
                            bookmarkMenuTarget = bookmark
                        }
                    ) {
                        Icon(
                            Icons.Default.Folder,
                            contentDescription = null,
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .size(18.dp)
                        )
                        Text(createCollectionLabel)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        bookmarkMenuTarget = null
                    }
                ) {
                    Text(tr("Close", "إغلاق"))
                }
            }
        )
    }

    if (newCollectionDialog) {
        AlertDialog(
            onDismissRequest = {
                newCollectionDialog = false
                bookmarkMenuTarget = null
            },
            title = {
                Text(createCollectionLabel)
            },
            text = {
                Column {
                    OutlinedTextField(
                        value = newCollectionName,
                        onValueChange = {
                            newCollectionName = it
                            collectionError = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = {
                            Text(newCollectionLabel)
                        },
                        singleLine = true,
                        isError = collectionError
                    )

                    if (collectionError) {
                        Text(
                            text = tr(
                                "Enter a new, non-empty collection name.",
                                "أدخل اسماً جديداً وغير فارغ للمجموعة."
                            ),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val name = newCollectionName.trim()
                        val target = bookmarkMenuTarget

                        if (
                            name.isBlank() ||
                            name.equals(
                                UNSORTED_COLLECTION,
                                ignoreCase = true
                            ) ||
                            collections.any {
                                it.equals(name, ignoreCase = true)
                            }
                        ) {
                            collectionError = true
                        } else if (target != null) {
                            scope.launch {
                                repository.moveBookmarkToCollection(
                                    target.surahId,
                                    target.ayahNumber,
                                    name
                                )
                            }

                            selectedCollection = name
                            newCollectionDialog = false
                            bookmarkMenuTarget = null
                        }
                    }
                ) {
                    Text(tr("Create", "إنشاء"))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        newCollectionDialog = false
                        bookmarkMenuTarget = null
                    }
                ) {
                    Text(tr("Cancel", "إلغاء"))
                }
            }
        )
        }
    }
}