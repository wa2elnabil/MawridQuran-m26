package com.mawrid.quran.data.repository

import android.content.Context
import com.mawrid.quran.data.dao.AyahDao
import com.mawrid.quran.data.dao.BookmarkDao
import com.mawrid.quran.data.dao.ResourceDao
import com.mawrid.quran.data.dao.SurahDao
import com.mawrid.quran.data.entity.AyahEntity
import com.mawrid.quran.data.entity.BookmarkEntity
import com.mawrid.quran.data.entity.SurahEntity
import com.mawrid.quran.data.entity.TafsirEntity
import com.mawrid.quran.data.entity.TranslationEntity
import com.mawrid.quran.data.entity.WordMeaningEntity
import com.mawrid.quran.data.entity.WordRootEntity
import com.mawrid.quran.data.search.QuranIndex
import com.mawrid.quran.data.search.QuranSearchEngine
import com.mawrid.quran.data.search.SearchResult
import com.mawrid.quran.util.ArabicNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray

/** A place the user can jump to from the Surah / Juz / Hizb / Rub / Page lists. */
data class NavTarget(
    val number: Int,
    val surah: Int,
    val ayah: Int,
    val page: Int
)

class QuranRepository(
    private val context: Context,
    private val surahDao: SurahDao,
    private val ayahDao: AyahDao,
    private val bookmarkDao: BookmarkDao,
    private val resourceDao: ResourceDao
) {

    // ---- surahs / ayahs ------------------------------------------------------------------------

    fun observeSurahs(): Flow<List<SurahEntity>> =
        surahDao.getAllSurahs()

    suspend fun getSurahs(): List<SurahEntity> =
        surahDao.getAllSurahsOnce()

    suspend fun getSurah(id: Int): SurahEntity? =
        surahDao.getSurahById(id)

    fun observeAyahsBySurah(surahId: Int): Flow<List<AyahEntity>> =
        ayahDao.getAyahsBySurah(surahId)

    suspend fun getAyahsBySurah(surahId: Int): List<AyahEntity> =
        ayahDao.getAyahsBySurahOnce(surahId)

    suspend fun getAyahsByPage(page: Int): List<AyahEntity> =
        ayahDao.getAyahsByPage(page)

    suspend fun getAyah(surahId: Int, ayahNumber: Int): AyahEntity? =
        ayahDao.getAyah(surahId, ayahNumber)

    suspend fun getMaxPage(): Int =
        index().maxPage

    suspend fun getAyahsByJuz(juz: Int): List<AyahEntity> =
        ayahDao.getAyahsByJuz(juz)

    suspend fun firstAyahOfJuz(juz: Int): AyahEntity? =
        getAyahsByJuz(juz.coerceIn(1, 30)).firstOrNull()

    suspend fun firstAyahOfPage(page: Int): AyahEntity? =
        index().firstOnPage(page.coerceIn(1, 604))


    // ---- whole-Quran index (search, page lookups) -----------------------------------------------

    @Volatile
    private var cachedIndex: QuranIndex? = null

    private val indexLock = Mutex()

    suspend fun index(): QuranIndex {
        cachedIndex?.let { return it }

        return indexLock.withLock {
            cachedIndex ?: withContext(Dispatchers.Default) {
                QuranIndex(
                    ayahDao.getAllOnce(),
                    com.mawrid.quran.data.search.QpcText.load(context)
                )
            }.also {
                cachedIndex = it
            }
        }
    }

    /** Never limited: every matching ayah is returned. */
    suspend fun search(query: String): SearchResult {
        val idx = index()
        return withContext(Dispatchers.Default) {
            QuranSearchEngine.search(idx, query)
        }
    }

    suspend fun searchSurahs(query: String): List<SurahEntity> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()

        val all = surahDao.getAllSurahsOnce()
        val num = q.toIntOrNull()
        val foldQ = ArabicNormalizer.fold(q)
        val enQ = q.lowercase()
            .replace("-", "")
            .replace("'", "")
            .replace(" ", "")

        return all.filter { s ->
            s.id == num ||
                (
                    foldQ.isNotEmpty() &&
                        ArabicNormalizer.containsArabic(q) &&
                        ArabicNormalizer.skeleton1(
                            ArabicNormalizer.fold(s.nameAr)
                        ).contains(
                            ArabicNormalizer.skeleton1(foldQ)
                        )
                    ) ||
                (
                    !ArabicNormalizer.containsArabic(q) &&
                        s.nameEn.lowercase()
                            .replace("-", "")
                            .replace("'", "")
                            .replace(" ", "")
                            .contains(enQ)
                    )
        }
    }


    // ---- navigation lists -----------------------------------------------------------------------

    @Volatile
    private var juzCache: List<NavTarget>? = null

    @Volatile
    private var hizbCache: List<NavTarget>? = null

    @Volatile
    private var rubCache: List<NavTarget>? = null

    suspend fun juzTargets(): List<NavTarget> =
        juzCache ?: buildFirsts { it.juz }.also { juzCache = it }

    suspend fun hizbTargets(): List<NavTarget> =
        hizbCache ?: buildFirsts { it.hizb }.also { hizbCache = it }

    private suspend fun buildFirsts(
        key: (AyahEntity) -> Int
    ): List<NavTarget> {
        val seen = HashSet<Int>()
        val out = ArrayList<NavTarget>()

        for (ia in index().all) {
            val k = key(ia.ayah)

            if (k > 0 && seen.add(k)) {
                out.add(
                    NavTarget(
                        k,
                        ia.ayah.surahId,
                        ia.ayah.ayahNumber,
                        ia.ayah.page
                    )
                )
            }
        }

        return out.sortedBy { it.number }
    }

    /** 240 quarters of a hizb (rub' al-hizb), from assets/rub_hizb.json. */
    suspend fun rubTargets(): List<NavTarget> {
        rubCache?.let { return it }

        val idx = index()

        val list = withContext(Dispatchers.IO) {
            val arr = JSONArray(
                context.assets.open("rub_hizb.json")
                    .bufferedReader()
                    .use { it.readText() }
            )

            (0 until arr.length()).map { i ->
                val p = arr.getJSONArray(i)
                val s = p.getInt(0)
                val a = p.getInt(1)

                NavTarget(
                    i + 1,
                    s,
                    a,
                    idx.pageOf(s, a)
                )
            }
        }

        rubCache = list
        return list
    }


    // ---- bookmarks, notes and collections -------------------------------------------------------

    fun observeBookmarks(): Flow<List<BookmarkEntity>> =
        bookmarkDao.getAllBookmarks()

    fun observeBookmark(
        surahId: Int,
        ayahNumber: Int
    ): Flow<BookmarkEntity?> =
        bookmarkDao.observeBookmark(surahId, ayahNumber)

    fun observeBookmarksOfSurah(surahId: Int): Flow<List<BookmarkEntity>> =
        bookmarkDao.observeBySurah(surahId)

    fun observeBookmarkCollections(): Flow<List<String>> =
        bookmarkDao.observeCollectionNames()

    /**
     * Save a bookmark while preserving its existing collection and creation date.
     */
    suspend fun saveBookmark(
        surahId: Int,
        ayahNumber: Int,
        color: Int,
        note: String
    ) {
        val existing = bookmarkDao.getBookmark(surahId, ayahNumber)

        bookmarkDao.upsert(
            (existing ?: BookmarkEntity(
                surahId = surahId,
                ayahNumber = ayahNumber
            )).copy(
                color = color,
                note = note
            )
        )
    }

    suspend fun moveBookmarkToCollection(
        surahId: Int,
        ayahNumber: Int,
        collectionName: String
    ) {
        val normalizedName = collectionName.trim()
            .ifBlank { "Unsorted" }

        bookmarkDao.moveToCollection(
            surahId = surahId,
            ayahNumber = ayahNumber,
            collectionName = normalizedName
        )
    }

    /**
     * Rename a collection without changing bookmark notes, colors or positions.
     */
    suspend fun renameBookmarkCollection(
        oldName: String,
        newName: String
    ) {
        val old = oldName.trim()
        val new = newName.trim()

        if (old.isBlank() || new.isBlank()) return
        if (old.equals("Unsorted", ignoreCase = true)) return
        if (new.equals("Unsorted", ignoreCase = true)) return
        if (old.equals(new, ignoreCase = true)) return

        bookmarkDao.renameCollection(old, new)
    }

    /**
     * Remove a collection by moving its bookmarks to Unsorted.
     * No bookmark or note is deleted.
     */
    suspend fun removeBookmarkCollection(collectionName: String) {
        val normalizedName = collectionName.trim()

        if (normalizedName.isBlank()) return
        if (normalizedName.equals("Unsorted", ignoreCase = true)) return

        bookmarkDao.removeCollection(normalizedName)
    }

    suspend fun removeBookmark(
        surahId: Int,
        ayahNumber: Int
    ) = bookmarkDao.deleteByAyah(surahId, ayahNumber)


    // ---- downloaded word meanings ---------------------------------------------------------------

    suspend fun wordMeanings(
        s: Int,
        a: Int
    ): List<WordMeaningEntity> =
        resourceDao.wordsOf(s, a)

    suspend fun saveWords(
        items: List<WordMeaningEntity>
    ) = resourceDao.insertWords(items)

    suspend fun wordSurahCount(): Int =
        resourceDao.wordSurahCount()

    suspend fun clearWords() =
        resourceDao.clearWords()



    suspend fun wordRoot(s: Int, a: Int, word: Int): WordRootEntity? =
        resourceDao.wordRoot(s, a, word)

    suspend fun wordRootsForRoot(root: String): List<WordRootEntity> =
        resourceDao.wordRootsForRoot(root)

    suspend fun wordRootCount(): Int = resourceDao.wordRootCount()

    // ---- downloaded translations ----------------------------------------------------------------

    suspend fun translationsOfSurah(
        id: Int,
        s: Int
    ): Map<Int, String> =
        resourceDao.translationsOfSurah(id, s)
            .associate { it.ayahNumber to it.text }

    suspend fun saveTranslations(
        items: List<TranslationEntity>
    ) = resourceDao.insertTranslations(items)

    suspend fun translationSurahCount(id: Int): Int =
        resourceDao.translationSurahCount(id)

    suspend fun translationSurahCounts(): Map<Int, Int> = resourceDao.translationSurahCounts().associate { it.translationId to it.surahCount }

    suspend fun clearTranslation(id: Int) =
        resourceDao.clearTranslation(id)


    // ---- downloaded tafsirs ---------------------------------------------------------------------

    suspend fun tafsirOfAyah(
        id: String,
        s: Int,
        a: Int
    ): String? =
        resourceDao.tafsirOfAyah(id, s, a)?.text

    suspend fun tafsirsOfSurah(
        id: String,
        s: Int
    ): Map<Int, String> =
        resourceDao.tafsirsOfSurah(id, s)
            .associate { it.ayahNumber to it.text }

    suspend fun saveTafsirs(
        items: List<TafsirEntity>
    ) = resourceDao.insertTafsirs(items)

    suspend fun tafsirSurahCount(id: String): Int =
        resourceDao.tafsirSurahCount(id)

    suspend fun tafsirSurahCounts(): Map<String, Int> = resourceDao.tafsirSurahCounts().associate { it.tafsirId to it.surahCount }

    suspend fun clearTafsir(id: String) =
        resourceDao.clearTafsir(id)
}