
package com.mawrid.quran.data.mushaf

import android.content.Context
import android.graphics.Typeface
import android.util.Log
import android.util.LruCache
import com.mawrid.quran.data.prefs.UserPrefsStore
import com.mawrid.quran.data.search.QuranIndex
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** One word from the QPC V4 page mapping. Glyphs are source codepoints, not generated Arabic. */
data class GlyphWord(
    val location: String,
    val surah: Int,
    val ayah: Int,
    val word: Int,
    val glyph: String,
    val isMarker: Boolean = false
)

/** Keep each printed line as one run so page-font shaping and ligatures remain intact. */
data class GlyphLine(
    val type: String, // "text" | "basmala" | "surah-header"
    val lineText: String,
    val words: List<GlyphWord>,
    val surahId: Int = 0,
    val centered: Boolean = false
)

class PagePack(
    val page: Int,
    val colored: Boolean,
    val typeface: Typeface,
    val lines: List<GlyphLine>,
    val glyphs: Map<String, String>,
    val basmala: List<String>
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
    val location: String,
    val surah: Int,
    val ayah: Int,
    val word: Int,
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
    val codes: Map<Long, String>,
    val lines: Map<Int, List<QpcLine>>
) {
    fun key(page: Int, wordId: Int): Long =
        (page.toLong() shl 32) or (wordId.toLong() and 0xffffffffL)
}

/**
 * Offline QPC V4 page engine.
 * The three small metadata tables are downloaded once; the selected page font is cached per page.
 * After a complete download, page rendering requires no network access.
 */
class MadinahPack(
    private val context: Context,
    @Suppress("UNUSED_PARAMETER") private val prefs: UserPrefsStore
) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .callTimeout(150, TimeUnit.SECONDS)
        .build()

    /** Holds every page pack once loaded — download is one-shot. */
    private val cache = LruCache<String, PagePack>(640)

    // Prevent the visible page, prefetch, and bulk download from loading
    // or writing the same page/font variant simultaneously.
    private val fontMutexes = ConcurrentHashMap<String, Mutex>()

    private fun fontMutex(page: Int, colored: Boolean): Mutex =
        fontMutexes.getOrPut("$page:$colored") { Mutex() }

    // A versioned directory prevents old QCF4/QPCV2 files from being mistaken for QPC V4 assets.
    private val root by lazy {
        File(context.filesDir, "madinah/qpc-v4").also { it.mkdirs() }
    }

    private val metadataDir by lazy {
        File(root, "metadata").also { it.mkdirs() }
    }

    private fun wordsFile() = File(metadataDir, "words.csv")
    private fun linesFile() = File(metadataDir, "page_lines.csv")
    private fun mappingFile() = File(metadataDir, "qpc_mapping.csv")

    private fun fontFile(page: Int, colored: Boolean) =
        File(root, "fonts/${if (colored) "color" else "plain"}/p$page.ttf")

    private fun installMarker(colored: Boolean) =
        File(root, if (colored) "installed_color.ok" else "installed_plain.ok")

    /** True after a successful full 604-page download (or verified count). */
    fun fontsFullyInstalled(colored: Boolean): Boolean {
        if (installMarker(colored).isFile) return true
        if (readyCount(colored) >= 604) {
            markFontsInstalled(colored)
            return true
        }
        return false
    }

    fun markFontsInstalled(colored: Boolean) {
        try {
            installMarker(colored).writeText("ok\n")
        } catch (_: Throwable) {
        }
    }

    private val pauseFlag = AtomicBoolean(false)
    private val cancelFlag = AtomicBoolean(false)
    private val metadataMutex = Mutex()

    @Volatile
    private var metadataCache: QpcMetadata? = null

    private val _bulk = MutableStateFlow(BulkProgress())
    val bulkProgress: StateFlow<BulkProgress> = _bulk.asStateFlow()

    private fun metadataFilesReady(): Boolean =
        wordsFile().length() > 1_000_000L &&
            linesFile().length() > 100_000L &&
            mappingFile().length() > 500_000L

    fun isReady(page: Int, colored: Boolean): Boolean =
        page in 1..604 &&
            metadataFilesReady() &&
            fontFile(page, colored).length() > 5_000

    /** Memory hit only — never blocks. Used so the pager can paint immediately. */
    fun peek(page: Int, colored: Boolean): PagePack? {
        if (page !in 1..604) return null
        return cache.get("$page:$colored")
    }

    fun readyCount(colored: Boolean): Int {
        if (!metadataFilesReady()) return 0
        return (1..604).count { fontFile(it, colored).length() > 5_000 }
    }

    fun deleteAll() {
        cache.evictAll()
        File(root, "fonts").deleteRecursively()
        metadataDir.deleteRecursively()
        installMarker(true).delete()
        installMarker(false).delete()
        metadataCache = null
        _bulk.value = BulkProgress()
    }

    fun invalidateCache() {
        cache.evictAll()
        metadataCache = null
    }

    fun integrityOk(
        pack: PagePack,
        page: Int,
        @Suppress("UNUSED_PARAMETER") layout: MushafLayout,
        @Suppress("UNUSED_PARAMETER") index: QuranIndex
    ): Boolean {
        if (pack.page != page) return false

        val textLines = pack.lines.count {
            it.type == "text" && it.lineText.isNotBlank()
        }

        if (textLines == 0) return false

        // Every text line must contain words whose glyphs agree with the
        // page glyph map, and the reconstructed line must match lineText.
        for (line in pack.lines) {
            if (line.type != "text") continue

            if (line.lineText.isBlank() || line.words.isEmpty()) {
                return false
            }

            if (line.words.any { word ->
                    word.glyph.isBlank() ||
                        pack.glyphs[word.location] != word.glyph
                }
            ) {
                return false
            }

            val reconstructedLine =
                line.words.joinToString(" ") { it.glyph }

            if (reconstructedLine != line.lineText) {
                return false
            }
        }

        return true
    }

    suspend fun ensure(
        page: Int,
        wantColored: Boolean
    ): PagePack? = withContext(Dispatchers.IO) {
        if (page !in 1..604) return@withContext null

        val key = "$page:$wantColored"
        cache.get(key)?.let { return@withContext it }

        fontMutex(page, wantColored).withLock {
            cache.get(key)?.let { return@withLock it }

            try {
                val data = loadMetadata() ?: return@withLock null
                val font = fontFile(page, wantColored)

                if (font.length() <= 5_000) {
                    // After a full install, never hit the network again.
                    if (fontsFullyInstalled(wantColored)) {
                        Log.w(TAG, "page $page font missing after install")
                        return@withLock null
                    }
                    if (!downloadFont(page, wantColored)) {
                        return@withLock null
                    }
                }

                load(page, wantColored, data)?.also {
                    cache.put(key, it)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (t: Exception) {
                Log.w(TAG, "page $page pack failed: ${t.message}", t)
                null
            }
        }
    }

    /**
     * Disk + memory only. No network. Safe after fontsFullyInstalled.
     * Used to paint a page without waiting on a coroutine when the TTF is local.
     */
    fun loadFromDisk(page: Int, wantColored: Boolean): PagePack? {
        if (page !in 1..604) return null
        val key = "$page:$wantColored"
        cache.get(key)?.let { return it }
        if (fontFile(page, wantColored).length() <= 5_000) return null
        if (!metadataFilesReady()) {
            seedMetadataFromAssets()
        }
        val data = metadataCache ?: run {
            // Parse once on a background caller when possible; sync parse is OK once.
            try {
                parseMetadata().also { metadataCache = it }
            } catch (t: Throwable) {
                Log.w(TAG, "metadata parse: ${t.message}")
                null
            }
        } ?: return null
        return try {
            load(page, wantColored, data)?.also { cache.put(key, it) }
        } catch (t: Throwable) {
            Log.w(TAG, "loadFromDisk page $page: ${t.message}")
            null
        }
    }

    /** After full install: load every page into RAM once so swipes never wait. */
    suspend fun warmAllInstalled(wantColored: Boolean) = withContext(Dispatchers.IO) {
        if (!fontsFullyInstalled(wantColored)) return@withContext
        loadMetadata() ?: return@withContext
        for (page in 1..604) {
            if (!isActive) break
            try {
                ensure(page, wantColored)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
            }
        }
    }

    suspend fun prefetchAround(
        page: Int,
        wantColored: Boolean,
        radius: Int = 2
    ) {
        for (
            p in (
                (page - radius).coerceAtLeast(1)..
                    (page + radius).coerceAtMost(604)
                )
        ) {
            if (p == page) continue

            try {
                ensure(p, wantColored)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (t: Exception) {
                Log.w(TAG, "prefetch page $p failed: ${t.message}", t)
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
            message = "preparing QPC V4 metadata"
        )

        val data = try {
            loadMetadata()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (t: Exception) {
            Log.e(TAG, "QPC metadata download failed", t)
            null
        }

        if (data == null) {
            _bulk.value = BulkProgress(message = "metadata download failed")
            return@withContext 604
        }

        var done = readyCount(wantColored)
        var failed = 0

        _bulk.value = BulkProgress(
            running = true,
            done = done,
            total = 604,
            message = "starting"
        )

        onProgress(done)

        try {
            for (page in 1..604) {
                if (cancelFlag.get() || !isActive()) break

                while (pauseFlag.get() && !cancelFlag.get() && isActive()) {
                    _bulk.value = _bulk.value.copy(
                        paused = true,
                        currentPage = page,
                        done = done
                    )
                    delay(400)
                }

                if (cancelFlag.get() || !isActive()) break

                _bulk.value = BulkProgress(
                    running = true,
                    done = done,
                    total = 604,
                    currentPage = page,
                    message = "page $page"
                )

                try {
                    fontMutex(page, wantColored).withLock {
                        if (fontFile(page, wantColored).length() <= 5_000) {
                            if (downloadFont(page, wantColored)) {
                                done++
                            } else {
                                failed++
                            }
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (t: Exception) {
                    Log.w(TAG, "bulk page $page: ${t.message}", t)
                    failed++
                }

                done = readyCount(wantColored)

                _bulk.value = _bulk.value.copy(
                    done = done,
                    currentPage = page
                )

                onProgress(done)
            }

        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            // Always reset the bulk progress, even when the download is
            // cancelled (e.g. the caller leaves the screen).
            _bulk.value = BulkProgress(
                running = false,
                done = readyCount(wantColored),
                total = 604,
                message = when {
                    cancelFlag.get() || !isActive() -> "cancelled"
                    failed > 0 -> "completed with $failed failed pages"
                    else -> {
                        if (readyCount(wantColored) >= 604) {
                            markFontsInstalled(wantColored)
                        }
                        "done"
                    }
                }
            )
            cancelFlag.set(false)
        }

        failed
    }


    private fun seedMetadataFromAssets() {
        val pairs = listOf(
            "qpc/words.csv" to wordsFile(),
            "qpc/page_lines.csv" to linesFile(),
            "qpc/qpc_mapping.csv" to mappingFile()
        )
        for ((asset, dest) in pairs) {
            if (dest.length() > 1_000) continue
            try {
                context.assets.open(asset).use { input ->
                    dest.parentFile?.mkdirs()
                    val tmp = File(dest.parentFile, dest.name + ".tmp")
                    tmp.outputStream().use { out -> input.copyTo(out) }
                    if (!tmp.renameTo(dest)) {
                        dest.writeBytes(tmp.readBytes())
                        tmp.delete()
                    }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "asset seed failed $asset: ${t.message}")
            }
        }
    }

    private suspend fun loadMetadata(): QpcMetadata? =
        metadataMutex.withLock {
            metadataCache?.let { return@withLock it }

            seedMetadataFromAssets()

            if (!metadataFilesReady()) {
                val sources = listOf(
                    "https://raw.githubusercontent.com/hussainsajib/qpc-v4-mushaf-bundle/f84ccb5688d5404748a0d38e6c53e09df4469ec9/data/words.csv" to wordsFile(),
                    "https://raw.githubusercontent.com/hussainsajib/qpc-v4-mushaf-bundle/f84ccb5688d5404748a0d38e6c53e09df4469ec9/data/page_lines.csv" to linesFile(),
                    "https://raw.githubusercontent.com/hussainsajib/qpc-v4-mushaf-bundle/f84ccb5688d5404748a0d38e6c53e09df4469ec9/data/qpc_mapping.csv" to mappingFile()
                )

                for ((url, file) in sources) {
                    val bytes = fetch(url) ?: run {
                        Log.e(TAG, "QPC metadata request failed: $url")
                        return@withLock null
                    }

                    if (
                        bytes.size < 100 ||
                        bytes[0] == '<'.code.toByte()
                    ) {
                        Log.e(TAG, "Invalid QPC metadata response: $url")
                        return@withLock null
                    }

                    write(file, bytes)
                }

                if (!metadataFilesReady()) return@withLock null
            }

            val parsed = try {
                parseMetadata()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (t: Throwable) {
                Log.e(TAG, "QPC metadata parse failed", t)
                null
            }

            metadataCache = parsed
            parsed
        }

    private fun parseMetadata(): QpcMetadata {
        val words = HashMap<Int, QpcWord>(90_000)

        readCsv(wordsFile()).drop(1).forEach { row ->
            if (row.size < 6) return@forEach

            val id = row[0].toIntOrNull() ?: return@forEach
            val location = row[1]
            val parts = location.split(':')

            val surah =
                row[2].toIntOrNull() ?: parts.getOrNull(0)?.toIntOrNull() ?: 0

            val ayah =
                row[3].toIntOrNull() ?: parts.getOrNull(1)?.toIntOrNull() ?: 0

            val word =
                row[4].toIntOrNull() ?: parts.getOrNull(2)?.toIntOrNull() ?: 0

            val sourceText = row[5]

            val marker = sourceText.isNotBlank() && sourceText.all {
                it in '٠'..'٩' || it in '0'..'9' || it == '۝'
            }

            words[id] = QpcWord(
                location,
                surah,
                ayah,
                word,
                marker
            )
        }

        val codes = HashMap<Long, String>(90_000)

        readCsv(mappingFile()).drop(1).forEach { row ->
            if (row.size < 3) return@forEach

            val id = row[0].toIntOrNull() ?: return@forEach
            val page = row[1].toIntOrNull() ?: return@forEach
            val code = row[2].trim()

            if (page in 1..604 && code.isNotEmpty()) {
                codes[
                    (page.toLong() shl 32) or
                        (id.toLong() and 0xffffffffL)
                ] = code
            }
        }

        val lines = HashMap<Int, MutableList<QpcLine>>(604)

        readCsv(linesFile()).drop(1).forEach { row ->
            if (row.size < 7) return@forEach

            val page = row[0].toIntOrNull() ?: return@forEach
            val number = row[1].toIntOrNull() ?: return@forEach
            val type = row[2].trim()
            val centered = row[3].trim() == "1"
            val first = row[4].toIntOrNull()
            val last = row[5].toIntOrNull()
            val surah = row[6].toIntOrNull() ?: 0

            if (page in 1..604) {
                lines.getOrPut(page) { ArrayList(15) }
                    .add(
                        QpcLine(
                            number,
                            type,
                            centered,
                            first,
                            last,
                            surah
                        )
                    )
            }
        }

        if (
            words.size < 80_000 ||
            codes.size < 80_000 ||
            lines.size < 600
        ) {
            throw IllegalStateException(
                "Incomplete QPC V4 metadata: " +
                    "words=${words.size}, codes=${codes.size}, pages=${lines.size}"
            )
        }

        lines.values.forEach {
            it.sortBy(QpcLine::number)
        }

        return QpcMetadata(words, codes, lines)
    }

    /** CSV reader with quoted-field and escaped-quote support (including CRLF files). */
    private fun readCsv(file: File): List<List<String>> {
        val input = file.readText(Charsets.UTF_8)
        val rows = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val field = StringBuilder()
        var quoted = false
        var i = 0

        while (i < input.length) {
            val c = input[i]

            when {
                quoted &&
                    c == '"' &&
                    i + 1 < input.length &&
                    input[i + 1] == '"' -> {
                    field.append('"')
                    i++
                }

                c == '"' -> quoted = !quoted

                c == ',' && !quoted -> {
                    row.add(field.toString())
                    field.setLength(0)
                }

                (c == '\n' || c == '\r') && !quoted -> {
                    row.add(field.toString())
                    field.setLength(0)

                    if (row.any { it.isNotEmpty() }) {
                        rows.add(row)
                    }

                    row = ArrayList()

                    if (
                        c == '\r' &&
                        i + 1 < input.length &&
                        input[i + 1] == '\n'
                    ) {
                        i++
                    }
                }

                else -> field.append(c)
            }

            i++
        }

        if (field.isNotEmpty() || row.isNotEmpty()) {
            row.add(field.toString())
            rows.add(row)
        }

        return rows
    }

    private fun load(
        page: Int,
        colored: Boolean,
        data: QpcMetadata
    ): PagePack? {
        val font = fontFile(page, colored)

        if (font.length() <= 5_000) return null

        val typeface = try {
            Typeface.createFromFile(font)
        } catch (t: Throwable) {
            Log.w(TAG, "bad typeface page=$page: ${t.message}")
            font.delete()
            return null
        }

        val pageLines = data.lines[page] ?: return null
        val lines = ArrayList<GlyphLine>(pageLines.size)
        val glyphMap = HashMap<String, String>(180)
        // A page is only accepted when every expected word/glyph mapping
        // exists; otherwise the whole page is rejected (Unicode fallback).
        var complete = true

        for (line in pageLines) {
            when (line.type) {
                "surah_name",
                "surah-name",
                "surah_header",
                "surah-header" -> {
                    lines.add(
                        GlyphLine(
                            "surah-header",
                            "",
                            emptyList(),
                            line.surah,
                            true
                        )
                    )
                }

                "basmallah",
                "basmala" -> {
                    lines.add(
                        GlyphLine(
                            "basmala",
                            "",
                            emptyList(),
                            centered = line.centered
                        )
                    )
                }

                "ayah",
                "text" -> {
                    // A text line without valid bounds is incomplete.
                    // Do not silently skip it and accept a partial page.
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
                        (last.toLong() - first.toLong() + 1L)
                            .coerceAtMost(40L)
                            .toInt()
                    )

                    val text = StringBuilder()

                    for (id in first..last) {
                        val word = data.words[id]
                        val code = data.codes[data.key(page, id)]

                        if (word == null || code == null) {
                            complete = false
                            continue
                        }

                        val glyph = code.split(Regex("\\s+"))
                            .mapNotNull { token ->
                                val cp = token.toIntOrNull()

                                if (
                                    cp == null ||
                                    !Character.isValidCodePoint(cp)
                                ) {
                                    null
                                } else {
                                    String(Character.toChars(cp))
                                }
                            }
                            .joinToString("")

                        if (glyph.isEmpty()) {
                            complete = false
                            continue
                        }

                        words.add(
                            GlyphWord(
                                word.location,
                                word.surah,
                                word.ayah,
                                word.word,
                                glyph,
                                word.marker
                            )
                        )

                        glyphMap[word.location] = glyph

                        // QPC V4 maps each word separately.
                        // Keep a space between words so the full line has its
                        // intended width when rendered in the page font.
                        if (text.isNotEmpty()) {
                            text.append(' ')
                        }

                        text.append(glyph)
                    }

                    if (words.isNotEmpty()) {
                        lines.add(
                            GlyphLine(
                                "text",
                                text.toString(),
                                words,
                                centered = line.centered
                            )
                        )
                    }
                }
            }
        }

        if (!complete) {
            Log.w(TAG, "page $page rejected: incomplete QPC word/glyph data")
            return null
        }

        if (
            lines.none {
                it.type == "text" && it.lineText.isNotBlank()
            }
        ) {
            return null
        }

        return PagePack(
            page,
            colored,
            typeface,
            lines,
            glyphMap,
            emptyList()
        )
    }

    private suspend fun downloadFont(
        page: Int,
        colored: Boolean
    ): Boolean {
        val url = if (colored) {
            "https://static-cdn.tarteel.ai/qul/fonts/quran_fonts/v4-tajweed/ttf/p$page.ttf"
        } else {
            "https://verses.quran.foundation/fonts/quran/hafs/v2/ttf/p$page.ttf"
        }

        val bytes = fetch(url) ?: run {
            Log.w(
                TAG,
                "font download failed page=$page colored=$colored"
            )
            return false
        }

        if (
            bytes.size <= 5_000 ||
            bytes[0] == '<'.code.toByte() ||
            bytes[0] == '{'.code.toByte()
        ) {
            Log.w(
                TAG,
                "invalid font response page=$page colored=$colored size=${bytes.size}"
            )
            return false
        }

        val file = fontFile(page, colored)
        write(file, bytes)

        return try {
            Typeface.createFromFile(file)
            true
        } catch (t: Throwable) {
            Log.w(
                TAG,
                "typeface open failed page=$page colored=$colored: ${t.message}"
            )
            file.delete()
            false
        }
    }

    private fun fetch(url: String): ByteArray? = try {
        client.newCall(
            Request.Builder()
                .url(url)
                .header("User-Agent", "MawridQuran/1.0")
                .build()
        ).execute().use { response ->
            if (response.isSuccessful) {
                response.body?.bytes()
            } else {
                null
            }
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (t: Throwable) {
        Log.w(TAG, "request failed: $url (${t.message})")
        null
    }

    private fun write(file: File, bytes: ByteArray) {
        val parent = file.parentFile ?: throw IOException(
            "Missing parent directory for ${file.absolutePath}"
        )

        if (!parent.exists() && !parent.mkdirs()) {
            throw IOException("Could not create directory: ${parent.absolutePath}")
        }

        // Never share a temporary filename between concurrent downloads.
        val temp = File.createTempFile(file.name + ".", ".tmp", parent)

        try {
            temp.writeBytes(bytes)

            // Same-directory rename installs the complete file in one operation.
            // If rename fails, leave the existing destination untouched.
            if (!temp.renameTo(file)) {
                throw IOException(
                    "Could not atomically install downloaded file: ${file.absolutePath}"
                )
            }
        } finally {
            if (temp.exists()) {
                temp.delete()
            }
        }
    }

    companion object {
        private const val TAG = "MadinahPack"
    }
}
