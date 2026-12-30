package com.mawrid.quran.data.mushaf

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Paint
import android.graphics.Typeface
import android.util.Log
import android.util.LruCache
import com.mawrid.quran.data.prefs.UserPrefsStore
import com.mawrid.quran.data.search.QuranIndex
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.DataInputStream
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.ZipInputStream

data class GlyphWord(
    val location: String,
    val surah: Int,
    val ayah: Int,
    val word: Int,
    val glyph: String,
    val isMarker: Boolean = false
)

data class GlyphLine(
    val type: String,
    val lineText: String,
    val words: List<GlyphWord>,
    val surahId: Int = 0,
    val centered: Boolean = false
)

data class PagePack(
    val page: Int,
    val colored: Boolean,
    val typeface: Typeface,
    val lines: List<GlyphLine>,
    val glyphs: Map<String, String>,
    val basmala: List<String>,
    val fontFile: File? = null
)

data class BulkProgress(
    val running: Boolean = false,
    val paused: Boolean = false,
    val done: Int = 0,
    val total: Int = 604,
    val currentPage: Int = 0,
    val message: String = ""
)

private data class QpcWord(
    val id: Int,
    val location: String,
    val surah: Int,
    val ayah: Int,
    val word: Int,
    val glyph: String,
    val marker: Boolean
)

private data class QpcLine(
    val number: Int,
    val type: String,
    val centered: Boolean,
    val firstWord: Int?,
    val lastWord: Int?,
    val surah: Int
)

private data class QpcMetadata(
    val words: Map<Int, QpcWord>,
    val lines: Map<Int, List<QpcLine>>
)

class MadinahPack(
    private val context: Context,
    @Suppress("UNUSED_PARAMETER") private val prefs: UserPrefsStore
) {

    companion object {
        private const val TAG = "MadinahPack"
        private const val TOTAL_PAGES = 604
        private const val MIN_FONT_SIZE = 5_000L
        private const val PAGE_CACHE_SIZE = 48
    }

    private val root by lazy {
        File(context.filesDir, "madinah/qpc-v4").also {
            it.mkdirs()
        }
    }

    private val fontsDir by lazy {
        File(root, "fonts").also {
            it.mkdirs()
        }
    }

    private val metadataDir by lazy {
        File(root, "metadata").also {
            it.mkdirs()
        }
    }

    private fun glyphsFile() =
        File(metadataDir, "glyphs.json")

    private fun databaseFile() =
        File(metadataDir, "layout.sqlite")

    private fun fontFile(
        page: Int,
        @Suppress("UNUSED_PARAMETER") colored: Boolean
    ) = File(fontsDir, "p$page.ttf")

    /**
     * A size-only check can mistake a truncated or unrelated file for an installed
     * page font. Accept the standard SFNT signatures used by TrueType/OpenType.
     */
    private fun isUsableFontFile(file: File): Boolean {
        if (!file.isFile || file.length() <= MIN_FONT_SIZE) return false
        return try {
            val signature = ByteArray(4)
            DataInputStream(file.inputStream().buffered()).use { input ->
                input.readFully(signature)
            }
            signature.contentEquals(byteArrayOf(0, 1, 0, 0)) ||
                signature.contentEquals("OTTO".toByteArray(Charsets.US_ASCII)) ||
                signature.contentEquals("true".toByteArray(Charsets.US_ASCII)) ||
                signature.contentEquals("typ1".toByteArray(Charsets.US_ASCII))
        } catch (_: Exception) {
            false
        }
    }

    private fun installMarker() =
        File(root, "installed_qpc_v4.ok")

    private val cache = LruCache<Int, PagePack>(PAGE_CACHE_SIZE)

    @Volatile
    private var cachedGlobalWidestTextLineAtUnit: Float? = null

    private val loaderScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val pageJobs =
        ConcurrentHashMap<Int, Deferred<PagePack?>>()

    private val installMutex = Mutex()
    private val metadataMutex = Mutex()

    private val pauseFlag = AtomicBoolean(false)
    private val cancelFlag = AtomicBoolean(false)

    @Volatile
    private var metadataCache: QpcMetadata? = null

    private val _bulk = MutableStateFlow(BulkProgress())
    val bulkProgress: StateFlow<BulkProgress> = _bulk.asStateFlow()

    private fun copyAssetIfMissing(
        assetName: String,
        destination: File
    ) {
        if (destination.isFile && destination.length() > 1_000L) {
            return
        }

        destination.parentFile?.mkdirs()

        val temp = File(
            destination.parentFile,
            destination.name + ".tmp"
        )

        try {
            context.assets.open(assetName).use { input ->
                temp.outputStream().use { output ->
                    input.copyTo(output)
                }
            }

            if (!temp.renameTo(destination)) {
                destination.delete()

                if (!temp.renameTo(destination)) {
                    throw IOException(
                        "Could not install asset: $assetName"
                    )
                }
            }
        } finally {
            temp.delete()
        }
    }

    private fun seedMetadataFromAssets() {
        copyAssetIfMissing(
            "qpc/v4/glyphs.json",
            glyphsFile()
        )

        copyAssetIfMissing(
            "qpc/v4/layout.sqlite",
            databaseFile()
        )
    }

    private fun metadataFilesReady(): Boolean =
        glyphsFile().length() > 1_000_000L &&
            databaseFile().length() > 10_000L

    /** Measure the widest ordinary text line across pages 3–604 at 1px. */
    suspend fun globalWidestTextLineAtUnit(): Float = withContext(Dispatchers.IO) {
        cachedGlobalWidestTextLineAtUnit?.let { return@withContext it }
        var widest = 0f
        for (page in 3..TOTAL_PAGES) {
            val pack = ensure(page, wantColored = true)
                ?: throw IOException("Cannot measure QPC page $page")
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = pack.typeface
                textSize = 1f
            }
            for (line in pack.lines) {
                if (line.type == "text" && line.lineText.isNotEmpty()) {
                    widest = maxOf(widest, paint.measureText(line.lineText))
                }
            }
        }
        if (widest <= 0f || !widest.isFinite()) {
            throw IOException("QPC global text-width measurement is invalid")
        }
        cachedGlobalWidestTextLineAtUnit = widest
        widest
    }

    fun fontsFullyInstalled(
        @Suppress("UNUSED_PARAMETER") colored: Boolean
    ): Boolean {
        return readyCount(true) == TOTAL_PAGES
    }

    fun markFontsInstalled(
        @Suppress("UNUSED_PARAMETER") colored: Boolean
    ) {
        try {
            installMarker().writeText("QPC V4\n")
        } catch (t: Throwable) {
            Log.w(TAG, "Could not write installation marker", t)
        }
    }

    fun readyCount(
        @Suppress("UNUSED_PARAMETER") colored: Boolean
    ): Int {
        return (1..TOTAL_PAGES).count {
            isUsableFontFile(fontFile(it, true))
        }
    }

    fun isReady(page: Int, colored: Boolean): Boolean {
        return page in 1..TOTAL_PAGES &&
            metadataFilesReady() &&
            isUsableFontFile(fontFile(page, colored))
    }

    fun peek(
        page: Int,
        colored: Boolean,
        foregroundArgb: Int = android.graphics.Color.BLACK
    ): PagePack? {
        if (page !in 1..TOTAL_PAGES) return null

        val cached = cache.get(page) ?: return null
        return presentPack(cached, colored, foregroundArgb)
    }

    /**
     * Apply the requested rendering palette without changing the bundled
     * QPC V4 font or its glyph data. Colored mode uses the original font;
     * monochrome mode uses a cached CPAL-rewritten copy.
     */
    private fun presentPack(
        pack: PagePack,
        colored: Boolean,
        foregroundArgb: Int
    ): PagePack? {
        if (colored) {
            return pack.copy(colored = true)
        }

        val sourceFont = pack.fontFile ?: fontFile(pack.page, true)

        val monochromeTypeface = QpcFontPalette.monochromeTypeface(
            page = pack.page,
            fontFile = sourceFont,
            foregroundArgb = foregroundArgb
        ) ?: return null

        return pack.copy(
            colored = false,
            typeface = monochromeTypeface
        )
    }

    fun deleteAll() {
        pageJobs.values.forEach { it.cancel() }
        pageJobs.clear()

        cache.evictAll()
        QpcFontPalette.clearCache()

        fontsDir.deleteRecursively()
        metadataDir.deleteRecursively()
        installMarker().delete()

        metadataCache = null
        cachedGlobalWidestTextLineAtUnit = null
        _bulk.value = BulkProgress()
    }

    fun invalidatePage(page: Int) {
        if (page !in 1..TOTAL_PAGES) return

        cache.remove(page)

        val job = pageJobs[page]

        if (job?.isCompleted == true) {
            pageJobs.remove(page, job)
        }
    }

    fun invalidateCache() {
        pageJobs.values.forEach { it.cancel() }
        pageJobs.clear()

        cache.evictAll()
        QpcFontPalette.clearCache()
        metadataCache = null
        cachedGlobalWidestTextLineAtUnit = null
    }

    fun integrityOk(
        pack: PagePack,
        page: Int,
        layout: MushafLayout,
        index: QuranIndex
    ): Boolean {
        if (page !in 1..TOTAL_PAGES) return false
        if (pack.page != page) return false
        if (pack.lines.isEmpty() || pack.lines.size > 15) return false
        if (layout.pageCount != TOTAL_PAGES) return false

        val expectedLines = try {
            layout.lines(page, index)
        } catch (t: Throwable) {
            Log.e(TAG, "Expected layout invalid for page $page", t)
            return false
        }

        if (expectedLines.size != pack.lines.size) return false

        val seenLocations = HashSet<String>()

        for (lineIndex in expectedLines.indices) {
            val expected = expectedLines[lineIndex]
            val actual = pack.lines[lineIndex]

            when (expected) {
                is MushafLine.SurahHeader -> {
                    if (actual.type != "surah-header") return false
                    if (actual.surahId != expected.surah) return false
                    if (actual.words.isNotEmpty()) return false
                }

                is MushafLine.Basmala -> {
                    if (actual.type != "basmala") return false
                    if (actual.words.isNotEmpty()) return false
                }

                is MushafLine.Words -> {
                    if (actual.type != "text") return false
                    if (actual.lineText.isBlank()) return false
                    if (actual.words.isEmpty()) return false

                    val actualWords = actual.words.filterNot {
                        it.isMarker
                    }

                    if (
                        actualWords.map { it.location } !=
                        expected.words.map { it.location }
                    ) {
                        return false
                    }

                    if (
                        actual.lineText !=
                        actual.words.joinToString(" ") { it.glyph }
                    ) {
                        return false
                    }

                    for (word in actual.words) {
                        if (word.glyph.isBlank()) return false

                        if (
                            word.glyph.any {
                                it.isWhitespace() || it.isISOControl()
                            }
                        ) {
                            return false
                        }

                        if (
                            word.surah !in 1..114 ||
                            word.ayah <= 0 ||
                            word.word <= 0
                        ) {
                            return false
                        }

                        if (
                            word.location !=
                            "${word.surah}:${word.ayah}:${word.word}"
                        ) {
                            return false
                        }

                        if (!seenLocations.add(word.location)) {
                            return false
                        }

                        if (pack.glyphs[word.location] != word.glyph) {
                            return false
                        }

                        val indexedAyah = index.get(
                            word.surah,
                            word.ayah
                        ) ?: return false

                        val expectedLastWord =
                            indexedAyah.words.wordCount

                        if (word.isMarker) {
                            if (word.word != expectedLastWord + 1) {
                                return false
                            }
                        } else {
                            if (word.word !in 1..expectedLastWord) {
                                return false
                            }
                        }
                    }
                }
            }
        }

        return true
    }

    suspend fun ensure(
        page: Int,
        wantColored: Boolean,
        foregroundArgb: Int = android.graphics.Color.BLACK
    ): PagePack? {
        if (page !in 1..TOTAL_PAGES) return null

        cache.get(page)?.let {
            return presentPack(it, wantColored, foregroundArgb)
        }

        val job = pageJobs.computeIfAbsent(page) {
            loaderScope.async {
                loadPage(page)
            }
        }

        job.invokeOnCompletion {
            pageJobs.remove(page, job)
        }

        return try {
            job.await()?.let {
                presentPack(it, wantColored, foregroundArgb)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (t: Throwable) {
            Log.e(TAG, "Shared page load failed: $page", t)
            null
        }
    }

    private suspend fun loadPage(page: Int): PagePack? {
        cache.get(page)?.let {
            return it
        }

        return try {
            val metadata = loadMetadata()
                ?: return null

            val font = fontFile(page, true)

            if (!isUsableFontFile(font)) {
                val installed = installFontsFromAssets()

                if (!installed) {
                    Log.e(TAG, "QPC V4 fonts could not be installed")
                    return null
                }
            }

            val loaded = load(
                page = page,
                colored = true,
                data = metadata
            ) ?: return null

            cache.put(page, loaded)

            loaded
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (t: Exception) {
            Log.e(TAG, "Page $page loading failed", t)
            null
        }
    }

    fun loadFromDisk(
        page: Int,
        wantColored: Boolean,
        foregroundArgb: Int = android.graphics.Color.BLACK
    ): PagePack? {
        if (page !in 1..TOTAL_PAGES) return null

        cache.get(page)?.let {
            return presentPack(it, wantColored, foregroundArgb)
        }

        if (!isUsableFontFile(fontFile(page, true))) {
            return null
        }

        val metadata = metadataCache ?: run {
            try {
                seedMetadataFromAssets()
                parseMetadata().also {
                    metadataCache = it
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Could not read QPC V4 metadata", t)
                null
            }
        } ?: return null

        return try {
            load(
                page = page,
                colored = true,
                data = metadata
            )?.also {
                cache.put(page, it)
            }?.let {
                presentPack(it, wantColored, foregroundArgb)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Disk page load failed: $page", t)
            null
        }
    }

    suspend fun warmAllInstalled(wantColored: Boolean) =
        withContext(Dispatchers.IO) {
            if (!fontsFullyInstalled(wantColored)) {
                return@withContext
            }

            loadMetadata() ?: return@withContext

            for (page in 1..TOTAL_PAGES) {
                if (!isActive) break

                try {
                    ensure(page, wantColored)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (t: Exception) {
                    Log.w(TAG, "Warm page $page failed", t)
                }
            }
        }

    suspend fun prefetchAround(
        page: Int,
        wantColored: Boolean,
        radius: Int = 2,
        foregroundArgb: Int = android.graphics.Color.BLACK
    ) {
        if (page !in 1..TOTAL_PAGES) return

        val safeRadius = radius.coerceIn(0, 3)

        val nearbyPages = buildList {
            for (distance in 1..safeRadius) {
                val previous = page - distance
                val next = page + distance

                if (previous in 1..TOTAL_PAGES) {
                    add(previous)
                }

                if (next in 1..TOTAL_PAGES) {
                    add(next)
                }
            }
        }

        for (nearbyPage in nearbyPages) {
            try {
                ensure(nearbyPage, wantColored, foregroundArgb)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (t: Exception) {
                Log.w(TAG, "Prefetch page $nearbyPage failed", t)
            }
        }
    }

    fun pauseBulk(paused: Boolean) {
        pauseFlag.set(paused)
        _bulk.value = _bulk.value.copy(paused = paused)
    }

    fun cancelBulk() {
        cancelFlag.set(true)
        pauseFlag.set(false)
    }

    suspend fun downloadAll(
        wantColored: Boolean,
        isActive: () -> Boolean = { true },
        onProgress: (Int) -> Unit = {}
    ): Int = withContext(Dispatchers.IO) {

        cancelFlag.set(false)
        pauseFlag.set(false)

        _bulk.value = BulkProgress(
            running = true,
            message = "Preparing QPC V4 assets"
        )

        try {
            loadMetadata()

            if (metadataCache == null) {
                _bulk.value = BulkProgress(
                    message = "QPC V4 metadata unavailable"
                )
                return@withContext 1
            }

            val success = installFontsFromAssets(
                onPage = { done, page ->
                    _bulk.value = BulkProgress(
                        running = true,
                        done = done,
                        total = TOTAL_PAGES,
                        currentPage = page,
                        message = "Installing page $page"
                    )
                    onProgress(done)
                },
                isActive = isActive
            )

            val done = readyCount(wantColored)

            if (success && done == TOTAL_PAGES) {
                markFontsInstalled(wantColored)
                _bulk.value = BulkProgress(
                    running = false,
                    done = TOTAL_PAGES,
                    total = TOTAL_PAGES,
                    message = "done"
                )
                onProgress(TOTAL_PAGES)
                0
            } else {
                _bulk.value = BulkProgress(
                    running = false,
                    done = done,
                    total = TOTAL_PAGES,
                    message = if (cancelFlag.get() || !isActive()) {
                        "cancelled"
                    } else {
                        "font installation incomplete"
                    }
                )
                TOTAL_PAGES - done
            }
        } catch (cancelled: CancellationException) {
            _bulk.value = BulkProgress(
                running = false,
                done = readyCount(wantColored),
                total = TOTAL_PAGES,
                message = "cancelled"
            )
            throw cancelled
        } catch (t: Throwable) {
            Log.e(TAG, "QPC V4 installation failed", t)

            _bulk.value = BulkProgress(
                running = false,
                done = readyCount(wantColored),
                total = TOTAL_PAGES,
                message = "installation failed"
            )

            TOTAL_PAGES - readyCount(wantColored)
        } finally {
            cancelFlag.set(false)
            pauseFlag.set(false)
        }
    }

    private suspend fun installFontsFromAssets(
        onPage: (Int, Int) -> Unit = { _, _ -> },
        isActive: () -> Boolean = { true }
    ): Boolean = installMutex.withLock {
        if (readyCount(true) == TOTAL_PAGES) {
            markFontsInstalled(true)
            return@withLock true
        }

        fontsDir.mkdirs()

        var installed = readyCount(true)
        var foundEntries = 0
        var failedEntries = 0

        val archive = QpcFontArchive.download(root)
            ?: return@withLock false
        archive.inputStream().buffered().use { asset ->
            ZipInputStream(asset).use { zip ->
                val buffer = ByteArray(32 * 1024)

                while (true) {
                    if (cancelFlag.get() || !isActive()) {
                        return@withLock false
                    }

                    while (
                        pauseFlag.get() &&
                        !cancelFlag.get() &&
                        isActive()
                    ) {
                        delay(300)
                    }

                    if (cancelFlag.get() || !isActive()) {
                        return@withLock false
                    }

                    val entry = zip.nextEntry ?: break

                    if (entry.isDirectory) {
                        zip.closeEntry()
                        continue
                    }

                    val match = Regex(
                        "(?:^|/)p([0-9]{1,3})\\.ttf$"
                    ).find(entry.name)

                    if (match == null) {
                        zip.closeEntry()
                        continue
                    }

                    val page = match.groupValues[1].toIntOrNull()

                    if (page == null || page !in 1..TOTAL_PAGES) {
                        zip.closeEntry()
                        continue
                    }

                    foundEntries++

                    val destination = fontFile(page, true)

                    if (isUsableFontFile(destination)) {
                        zip.closeEntry()
                        onPage(installed, page)
                        continue
                    }

                    val temp = File(
                        fontsDir,
                        "p$page.ttf.tmp"
                    )

                    var written = 0L

                    try {
                        temp.outputStream().use { output ->
                            while (true) {
                                val count = zip.read(buffer)
                                if (count <= 0) break

                                output.write(buffer, 0, count)
                                written += count
                            }
                        }

                        if (written <= MIN_FONT_SIZE || !isUsableFontFile(temp)) {
                            failedEntries++
                            temp.delete()
                        } else {
                            if (destination.exists()) {
                                destination.delete()
                            }

                            if (!temp.renameTo(destination)) {
                                failedEntries++
                                temp.delete()
                            } else {
                                installed++
                            }
                        }
                    } catch (t: Throwable) {
                        failedEntries++
                        temp.delete()
                        Log.w(
                            TAG,
                            "Font extraction failed: ${entry.name}",
                            t
                        )
                    } finally {
                        zip.closeEntry()
                    }

                    onPage(installed, page)
                }
            }
        }

        val finalCount = readyCount(true)

        Log.i(
            TAG,
            "Font ZIP entries=$foundEntries installed=$finalCount failed=$failedEntries"
        )

        if (finalCount == TOTAL_PAGES) {
            markFontsInstalled(true)
            true
        } else {
            false
        }
    }

    private suspend fun loadMetadata(): QpcMetadata? =
        metadataMutex.withLock {
            metadataCache?.let {
                return@withLock it
            }

            try {
                seedMetadataFromAssets()

                if (!metadataFilesReady()) {
                    throw IOException(
                        "QPC V4 metadata files are missing"
                    )
                }

                parseMetadata().also {
                    metadataCache = it
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (t: Throwable) {
                Log.e(TAG, "QPC V4 metadata loading failed", t)
                null
            }
        }

    private fun parseMetadata(): QpcMetadata {
        val records = HashMap<Int, QpcWord>(90_000)
        val maxIdByAyah = HashMap<String, Int>(7_000)

        val json = JSONObject(
            glyphsFile().readText(Charsets.UTF_8)
        )

        val iterator = json.keys()

        while (iterator.hasNext()) {
            val key = iterator.next()
            val item = json.getJSONObject(key)

            val id = item.getInt("id")
            val surah = item.getString("surah").toInt()
            val ayah = item.getString("ayah").toInt()
            val word = item.getString("word").toInt()
            val location = item.optString(
                "location",
                "$surah:$ayah:$word"
            )
            val glyph = item.getString("text")

            require(id > 0)
            require(surah in 1..114)
            require(ayah > 0)
            require(word > 0)
            require(glyph.isNotEmpty())

            val record = QpcWord(
                id = id,
                location = location,
                surah = surah,
                ayah = ayah,
                word = word,
                glyph = glyph,
                marker = false
            )

            require(records.put(id, record) == null) {
                "Duplicate QPC glyph ID: $id"
            }

            val ayahKey = "$surah:$ayah"
            val oldMax = maxIdByAyah[ayahKey] ?: 0

            if (id > oldMax) {
                maxIdByAyah[ayahKey] = id
            }
        }

        require(records.size == 83_668) {
            "Expected 83,668 QPC glyph records; found ${records.size}"
        }

        // The final glyph record of each ayah is its printed ayah marker.
        for ((_, markerId) in maxIdByAyah) {
            val old = records[markerId] ?: continue
            records[markerId] = old.copy(marker = true)
        }

        val database = SQLiteDatabase.openDatabase(
            databaseFile().absolutePath,
            null,
            SQLiteDatabase.OPEN_READONLY
        )

        val linesByPage = HashMap<Int, MutableList<QpcLine>>(604)

        try {
            val columns = HashSet<String>()

            database.rawQuery(
                "PRAGMA table_info(pages)",
                null
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    columns.add(cursor.getString(1))
                }
            }

            fun requiredColumn(name: String): String {
                require(name in columns) {
                    "layout.sqlite pages table is missing '$name'"
                }
                return name
            }

            val pageCol = requiredColumn("page_number")
            val lineCol = requiredColumn("line_number")
            val typeCol = requiredColumn("line_type")
            val centeredCol = requiredColumn("is_centered")
            val firstCol = requiredColumn("first_word_id")
            val lastCol = requiredColumn("last_word_id")
            val surahCol = requiredColumn("surah_number")

            val sql = """
                SELECT
                    $pageCol,
                    $lineCol,
                    $typeCol,
                    $centeredCol,
                    $firstCol,
                    $lastCol,
                    $surahCol
                FROM pages
                ORDER BY $pageCol, $lineCol
            """.trimIndent()

            database.rawQuery(sql, null).use { cursor ->
                while (cursor.moveToNext()) {
                    val page = cursor.getInt(0)
                    val number = cursor.getInt(1)
                    val type = cursor.getString(2).orEmpty()
                    val centeredValue = cursor.getString(3).orEmpty()

                    val centered =
                        centeredValue == "1" ||
                            centeredValue.equals("true", true)

                    val first = if (cursor.isNull(4)) {
                        null
                    } else {
                        cursor.getInt(4)
                    }

                    val last = if (cursor.isNull(5)) {
                        null
                    } else {
                        cursor.getInt(5)
                    }

                    val surah = if (cursor.isNull(6)) {
                        0
                    } else {
                        cursor.getInt(6)
                    }

                    require(page in 1..TOTAL_PAGES)
                    require(number in 1..15)

                    linesByPage.getOrPut(page) {
                        ArrayList(15)
                    }.add(
                        QpcLine(
                            number = number,
                            type = type,
                            centered = centered,
                            firstWord = first,
                            lastWord = last,
                            surah = surah
                        )
                    )
                }
            }
        } finally {
            database.close()
        }

        require(linesByPage.size == TOTAL_PAGES) {
            "Expected 604 pages; found ${linesByPage.size}"
        }

        linesByPage.values.forEach {
            it.sortBy(QpcLine::number)
        }

        return QpcMetadata(
            words = records,
            lines = linesByPage
        )
    }

    private fun load(
        page: Int,
        @Suppress("UNUSED_PARAMETER") colored: Boolean,
        data: QpcMetadata
    ): PagePack? {
        val font = fontFile(page, true)

        if (!isUsableFontFile(font)) {
            return null
        }

        val typeface = try {
            Typeface.createFromFile(font)
        } catch (t: Throwable) {
            Log.e(TAG, "Invalid QPC font for page $page", t)
            font.delete()
            return null
        }

        val pageLines = data.lines[page] ?: return null
        val result = ArrayList<GlyphLine>(pageLines.size)
        val glyphMap = HashMap<String, String>(180)

        var complete = true

        for (line in pageLines) {
            when (line.type.lowercase()) {
                "surah_name",
                "surah-name",
                "surah_header",
                "surah-header" -> {
                    result.add(
                        GlyphLine(
                            type = "surah-header",
                            lineText = "",
                            words = emptyList(),
                            surahId = line.surah,
                            centered = true
                        )
                    )
                }

                "basmallah",
                "basmala" -> {
                    result.add(
                        GlyphLine(
                            type = "basmala",
                            lineText = "",
                            words = emptyList(),
                            centered = line.centered
                        )
                    )
                }

                "ayah",
                "text" -> {
                    val first = line.firstWord
                    val last = line.lastWord

                    if (
                        first == null ||
                        last == null ||
                        first <= 0 ||
                        last < first
                    ) {
                        complete = false
                        continue
                    }

                    val words = ArrayList<GlyphWord>(
                        (last - first + 1).coerceAtMost(50)
                    )

                    val text = StringBuilder()

                    for (id in first..last) {
                        val word = data.words[id]

                        if (word == null) {
                            complete = false
                            continue
                        }

                        words.add(
                            GlyphWord(
                                location = word.location,
                                surah = word.surah,
                                ayah = word.ayah,
                                word = word.word,
                                glyph = word.glyph,
                                isMarker = word.marker
                            )
                        )

                        glyphMap[word.location] = word.glyph

                        if (text.isNotEmpty()) {
                            text.append(' ')
                        }

                        text.append(word.glyph)
                    }

                    if (words.isEmpty()) {
                        complete = false
                    } else {
                        result.add(
                            GlyphLine(
                                type = "text",
                                lineText = text.toString(),
                                words = words,
                                centered = line.centered
                            )
                        )
                    }
                }

                else -> {
                    Log.e(
                        TAG,
                        "Unknown line type '${line.type}' on page $page"
                    )
                    complete = false
                }
            }
        }

        if (!complete) {
            Log.e(TAG, "Page $page rejected: incomplete QPC data")
            return null
        }

        if (
            result.none {
                it.type == "text" && it.lineText.isNotBlank()
            }
        ) {
            return null
        }

        return PagePack(
            page = page,
            colored = true,
            typeface = typeface,
            lines = result,
            glyphs = glyphMap,
            basmala = emptyList(),
            fontFile = font
        )
    }
}