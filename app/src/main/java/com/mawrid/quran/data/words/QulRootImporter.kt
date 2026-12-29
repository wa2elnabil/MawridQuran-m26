package com.mawrid.quran.data.words

import android.content.Context
import android.net.Uri
import android.database.sqlite.SQLiteDatabase
import com.mawrid.quran.data.db.ResourceDatabase
import com.mawrid.quran.data.entity.WordRootEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream

/**
 * Imports the bundled QUL Word root SQLite resource into the separate resource database.
 * Import work is serialized because it replaces one shared set of root annotations.
 */
object QulRootImporter {
    private val importMutex = Mutex()

    suspend fun import(context: Context, uri: Uri): Int =
        importMutex.withLock {
            withContext(Dispatchers.IO) {
                importLocked(context) {
                    context.contentResolver.openInputStream(uri)
                        ?: error("Unable to read the selected file")
                }
            }
        }

    suspend fun importBundled(context: Context): Int =
        importMutex.withLock {
            withContext(Dispatchers.IO) {
                val dao = ResourceDatabase.getInstance(context).resourceDao()
                val existingCount = dao.wordRootCount()
                if (existingCount > 0) return@withContext existingCount

                importLocked(context) { context.assets.open("word-root.db") }
            }
        }

    private suspend fun importLocked(
        context: Context,
        openInput: () -> InputStream
    ): Int {
        // Unique temp files prevent collisions with stale or overlapping imports.
        val temp = File.createTempFile("qul-word-roots-", ".sqlite", context.cacheDir)
        try {
            openInput().use { input ->
                temp.outputStream().use { output -> input.copyTo(output) }
            }
            require(temp.length() in 16_384L..20_000_000L) {
                "File size is outside the expected SQLite resource range"
            }
            val source = SQLiteDatabase.openDatabase(
                temp.absolutePath, null, SQLiteDatabase.OPEN_READONLY
            )
            val rows = try {
                val tables = source.rawQuery(
                    "SELECT name FROM sqlite_master WHERE type='table'", null
                ).use { cursor ->
                    buildSet { while (cursor.moveToNext()) add(cursor.getString(0)) }
                }
                require("roots" in tables && "root_words" in tables) {
                    "This is not the QUL Word root database"
                }
                data class Root(val arabic: String, val buckwalter: String, val total: Int, val unique: Int)
                val roots = HashMap<Long, Root>()
                source.rawQuery(
                    "SELECT id, arabic_trilateral, english_trilateral, words_count, uniq_words_count FROM roots",
                    null
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        val root = Root(
                            cursor.getString(1)?.trim().orEmpty(),
                            cursor.getString(2)?.trim().orEmpty(),
                            cursor.getInt(3),
                            cursor.getInt(4)
                        )
                        require(root.arabic.isNotBlank() && root.buckwalter.isNotBlank())
                        require(root.total > 0 && root.unique in 1..root.total)
                        val rootId = cursor.getLong(0)
                        require(roots.put(rootId, root) == null) {
                            "Duplicate root id: $rootId"
                        }
                    }
                }
                require(roots.size in 1_500..1_800) {
                    "Unexpected root catalogue size: ${roots.size}"
                }
                val imported = ArrayList<WordRootEntity>(50_300)
                val seen = HashSet<String>(51_000)
                source.rawQuery(
                    "SELECT word_location, root_id FROM root_words ORDER BY word_location",
                    null
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        val location = cursor.getString(0) ?: error("Missing word location")
                        val parts = location.split(':')
                        require(parts.size == 3) { "Invalid word location: $location" }
                        val surah = parts[0].toIntOrNull() ?: error("Invalid surah: $location")
                        val ayah = parts[1].toIntOrNull() ?: error("Invalid ayah: $location")
                        val word = parts[2].toIntOrNull() ?: error("Invalid word: $location")
                        require(surah in 1..114 && ayah in 1..286 && word in 1..100) {
                            "Word location outside Quran bounds: $location"
                        }
                        require(seen.add(location)) { "Duplicate word location: $location" }
                        val root = roots[cursor.getLong(1)] ?: error("Unknown root id at $location")
                        imported += WordRootEntity(
                            surahId = surah,
                            ayahNumber = ayah,
                            wordNumber = word,
                            rootArabic = root.arabic,
                            rootBuckwalter = root.buckwalter,
                            rootWordCount = root.total,
                            uniqueWordForms = root.unique
                        )
                    }
                }
                require(imported.size in 45_000..55_000) {
                    "Unexpected root annotation count: ${imported.size}"
                }
                imported
            } finally {
                source.close()
            }
            ResourceDatabase.getInstance(context).resourceDao().replaceWordRoots(rows)
            return rows.size
        } finally {
            temp.delete()
        }
    }
}
