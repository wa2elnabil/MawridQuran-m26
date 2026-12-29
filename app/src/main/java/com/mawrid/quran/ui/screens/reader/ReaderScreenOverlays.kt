
@file:androidx.media3.common.util.UnstableApi

package com.mawrid.quran.ui.screens.reader

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.mawrid.quran.audio.AudioController
import com.mawrid.quran.audio.PlayRequest
import com.mawrid.quran.data.entity.SurahEntity
import com.mawrid.quran.data.repository.QuranRepository
import com.mawrid.quran.data.search.QuranIndex
import com.mawrid.quran.data.words.WordConcordance
import com.mawrid.quran.data.words.QulRootImporter
import com.mawrid.quran.domain.model.RepeatScope
import com.mawrid.quran.domain.model.RepeatSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Identifies the ayah and optional word selected in the reader.
 *
 * token = -1 means the whole ayah was selected.
 * token >= 0 identifies the tapped token within the ayah.
 */
internal data class ReaderSheetTarget(
    val surah: Int,
    val ayah: Int,
    val token: Int
)

/**
 * Owns the reader's modal UI:
 * - Ayah and word action sheet
 * - Jump-to-surah/ayah sheet
 * - Tajweed legend
 *
 * Keeping this orchestration separate leaves ReaderScreen responsible
 * for reader state, navigation, playback controls and Quran presentation.
 */
@Composable
internal fun ReaderScreenOverlays(
    target: ReaderSheetTarget?,
    index: QuranIndex?,
    repository: QuranRepository,
    surahList: List<SurahEntity>,
    surahs: Map<Int, SurahEntity>,
    surahTitle: (Int) -> String,
    selectedTafsirId: String?,
    translationOn: Boolean,
    translationId: Int,
    reciterId: String,
    speed: Float,
    repeat: RepeatSettings,
    audioController: AudioController,
    showJump: Boolean,
    showLegend: Boolean,
    onDismissSheet: () -> Unit,
    onOpenOccurrence: (Int, Int) -> Unit,
    onNavigateToAyah: (Int, Int) -> Unit,
    onStartPlayback: (Int, Int, RepeatSettings) -> Unit,
    onSaveBookmark: (Int, Int, Int, String) -> Unit,
    onRemoveBookmark: (Int, Int) -> Unit,
    onJumpPick: (Int, Int) -> Unit,
    onDismissJump: () -> Unit,
    onDismissLegend: () -> Unit
) {
    val context = LocalContext.current

    target?.let { selected ->
        val indexedAyah = index?.get(
            selected.surah,
            selected.ayah
        )

        if (indexedAyah != null) {
            val bookmark by repository
                .observeBookmark(
                    selected.surah,
                    selected.ayah
                )
                .collectAsState(initial = null)

            val wordIndex =
                if (selected.token >= 0) {
                    indexedAyah.words.tokenToWord
                        .getOrNull(selected.token) ?: -1
                } else {
                    -1
                }

            var wordInfo by remember(
                selected.surah,
                selected.ayah,
                selected.token
            ) {
                mutableStateOf<WordInfo?>(null)
            }

            val selectedWord = indexedAyah.wordList.getOrNull(wordIndex)
            val concordanceIndex by produceState<WordConcordance.Index?>(
                initialValue = null,
                key1 = index
            ) {
                value = index?.let { source ->
                    withContext(Dispatchers.Default) {
                        WordConcordance.buildIndex(source)
                    }
                }
            }
            val wordOccurrences = remember(concordanceIndex, selectedWord) {
                if (!selectedWord.isNullOrBlank()) {
                    concordanceIndex?.find(selectedWord).orEmpty()
                } else {
                    emptyList()
                }
            }

            var sheetTranslation by remember(
                selected.surah,
                selected.ayah
            ) {
                mutableStateOf<String?>(null)
            }

            var sheetTafsir by remember(
                selected.surah,
                selected.ayah,
                selectedTafsirId
            ) {
                mutableStateOf<String?>(null)
            }

            var sheetTafsirLoading by remember(
                selected.surah,
                selected.ayah,
                selectedTafsirId
            ) {
                mutableStateOf(selectedTafsirId != null)
            }

            LaunchedEffect(
                selected.surah,
                selected.ayah,
                selected.token,
                translationOn,
                translationId,
                selectedTafsirId,
                wordOccurrences
            ) {
                if (wordIndex >= 0) {
                    val tokens =
                        indexedAyah.words.tokensOfWord(wordIndex)

                    val arabic =
                        if (tokens.isEmpty()) {
                            ""
                        } else {
                            indexedAyah.wordList[wordIndex]
                        }

                    val meaning = repository
                        .wordMeanings(
                            selected.surah,
                            selected.ayah
                        )
                        .firstOrNull {
                            it.word == wordIndex + 1
                        }

                    // The QUL database is bundled in app assets. Install it on first
                    // word-study use so the user never has to fetch or select a file.
                    if (repository.wordRootCount() == 0) {
                        try {
                            QulRootImporter.importBundled(context)
                        } catch (error: Exception) {
                            android.util.Log.w(
                                "MawridQuran",
                                "Bundled QUL root database import failed",
                                error
                            )
                        }
                    }
                    val root = repository.wordRoot(selected.surah, selected.ayah, wordIndex + 1)
                    val rootOccurrences = root?.let {
                        repository.wordRootsForRoot(it.rootArabic).mapNotNull { item ->
                            val occurrenceAyah = index?.get(item.surahId, item.ayahNumber) ?: return@mapNotNull null
                            val surface = occurrenceAyah.wordList.getOrNull(item.wordNumber - 1) ?: return@mapNotNull null
                            com.mawrid.quran.data.words.WordOccurrence(
                                item.surahId, item.ayahNumber, occurrenceAyah.ayah.page, item.wordNumber, surface
                            )
                        }
                    }.orEmpty()
                    wordInfo = WordInfo(
                        arabic = arabic,
                        gloss = meaning?.gloss,
                        translit = meaning?.translit,
                        occurrences = wordOccurrences,
                        rootArabic = root?.rootArabic,
                        rootOccurrences = rootOccurrences
                    )
                } else {
                    wordInfo = null
                }

                sheetTranslation =
                    if (translationOn) {
                        repository
                            .translationsOfSurah(
                                translationId,
                                selected.surah
                            )[selected.ayah]
                    } else {
                        null
                    }

                sheetTafsirLoading = selectedTafsirId != null
                sheetTafsir = try {
                    selectedTafsirId?.let { tafsirId ->
                        repository.tafsirOfAyah(
                            tafsirId,
                            selected.surah,
                            selected.ayah
                        )
                    }
                } finally {
                    sheetTafsirLoading = false
                }
            }

            AyahSheet(
                surahName = surahTitle(selected.surah),
                surah = selected.surah,
                ayah = selected.ayah,
                page = indexedAyah.ayah.page,
                juz = indexedAyah.ayah.juz,
                ayahText = indexedAyah.text,
                word = wordInfo,
                onOpenOccurrence = onOpenOccurrence,
                canNavigatePrevious = selected.ayah > 1 || selected.surah > 1,
                canNavigateNext = selected.ayah < (surahs[selected.surah]?.ayahCount ?: selected.ayah) ||
                    selected.surah < 114,
                tafsirLoading = sheetTafsirLoading,
                onNavigateAyah = { delta ->
                    val currentCount = surahs[selected.surah]?.ayahCount ?: selected.ayah
                    val destination = when {
                        delta < 0 && selected.ayah > 1 ->
                            selected.surah to (selected.ayah - 1)
                        delta < 0 && selected.surah > 1 -> {
                            val previousSurah = selected.surah - 1
                            previousSurah to (surahs[previousSurah]?.ayahCount ?: 1)
                        }
                        delta > 0 && selected.ayah < currentCount ->
                            selected.surah to (selected.ayah + 1)
                        delta > 0 && selected.surah < 114 ->
                            (selected.surah + 1) to 1
                        else -> null
                    }
                    destination?.let { (nextSurah, nextAyah) ->
                        onNavigateToAyah(nextSurah, nextAyah)
                    }
                },
                translation = sheetTranslation,
                tafsir = sheetTafsir,
                bookmark = bookmark,

                onPlayFromHere = {
                    val settings = repeat.copy(
                        scope = if (repeat.scope == RepeatScope.RANGE) {
                            RepeatScope.OFF
                        } else {
                            repeat.scope
                        }
                    )

                    onStartPlayback(
                        selected.surah,
                        selected.ayah,
                        settings
                    )
                    onDismissSheet()
                },

                onPlayOnly = {
                    onStartPlayback(
                        selected.surah,
                        selected.ayah,
                        RepeatSettings(
                            RepeatScope.AYAH,
                            1,
                            0
                        )
                    )
                    onDismissSheet()
                },

                onPlayWord = {
                    if (wordIndex >= 0) {
                        val surah = surahs[selected.surah]

                        if (surah != null) {
                            audioController.playWord(
                                PlayRequest(
                                    selected.surah,
                                    surahTitle(selected.surah),
                                    surah.ayahCount,
                                    reciterId,
                                    selected.ayah,
                                    RepeatSettings(
                                        RepeatScope.AYAH,
                                        1,
                                        0
                                    ),
                                    speed
                                ),
                                wordNumber = wordIndex + 1
                            )

                            onDismissSheet()
                        }
                    }
                },

                onSaveBookmark = { color, note ->
                    onSaveBookmark(
                        selected.surah,
                        selected.ayah,
                        color,
                        note
                    )
                    onDismissSheet()
                },

                onRemoveBookmark = {
                    onRemoveBookmark(
                        selected.surah,
                        selected.ayah
                    )
                    onDismissSheet()
                },

                onCopy = {
                    val clipboard = context.getSystemService(
                        Context.CLIPBOARD_SERVICE
                    ) as ClipboardManager

                    clipboard.setPrimaryClip(
                        ClipData.newPlainText(
                            "ayah",
                            indexedAyah.text
                        )
                    )

                    onDismissSheet()
                },

                onDismiss = onDismissSheet
            )
        } else {
            LaunchedEffect(selected) {
                onDismissSheet()
            }
        }
    }

    if (showJump) {
        val bookmarks by repository
            .observeBookmarks()
            .collectAsState(initial = emptyList())

        JumpSheet(
            repository = repository,
            surahs = surahList,
            bookmarks = bookmarks,
            onPick = { surah, ayah ->
                onJumpPick(surah, ayah)
            },
            onDismiss = onDismissJump
        )
    }

    if (showLegend) {
        TajweedLegendDialog(
            onDismiss = onDismissLegend
        )
    }
}
