
package com.mawrid.quran.data.resources

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.mawrid.quran.MawridQuranApp
import com.mawrid.quran.data.audio.ChapterAudioRepository
import com.mawrid.quran.data.entity.TafsirEntity
import com.mawrid.quran.data.entity.TranslationEntity
import com.mawrid.quran.data.entity.WordMeaningEntity
import com.mawrid.quran.data.repository.QuranRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Offline word meanings, translations and tafseer.
 *
 * Content is fetched from the Quran.com API and stored in the local
 * resource database. This downloader never modifies Quran Arabic text.
 */
object ResourceDownloader {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private fun get(url: String): JSONObject? = try {
        client.newCall(
            Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()
        ).execute().use { response ->
            if (response.isSuccessful) {
                JSONObject(response.body?.string().orEmpty())
            } else {
                null
            }
        }
    } catch (t: Throwable) {
        null
    }

    private val TAGS = Regex("<[^>]*>")
    private val FOOTNOTE = Regex(
        "<sup[^>]*>.*?</sup>",
        RegexOption.DOT_MATCHES_ALL
    )

    private fun cleanHtml(value: String): String =
        TAGS.replace(
            FOOTNOTE.replace(value, ""),
            ""
        )
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .trim()

    /**
     * Pages through one chapter.
     *
     * Returns false if a request or response parsing operation fails.
     */
    private fun forEachVerse(
        url: String,
        onVerse: (JSONObject) -> Unit
    ): Boolean {
        var page = 1

        while (true) {
            val json = get("$url&per_page=50&page=$page")
                ?: return false

            val verses = json.optJSONArray("verses")
                ?: return false

            for (i in 0 until verses.length()) {
                onVerse(verses.getJSONObject(i))
            }

            val nextPage = json.optJSONObject("pagination")
                ?.let {
                    if (it.isNull("next_page")) {
                        0
                    } else {
                        it.optInt("next_page", 0)
                    }
                } ?: 0

            if (nextPage <= 0) return true

            page = nextPage
        }
    }

    suspend fun downloadWords(
        repo: QuranRepository,
        isActive: () -> Boolean,
        onProgress: (Int) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {

        for (s in 1..114) {
            if (!isActive()) return@withContext false

            val items = ArrayList<WordMeaningEntity>(400)

            val ok = forEachVerse(
                "${ChapterAudioRepository.API}/verses/by_chapter/$s" +
                    "?language=en&words=true&word_fields=text_uthmani"
            ) { verse ->

                val key = verse.optString("verse_key").split(":")
                val ayah = key.getOrNull(1)?.toIntOrNull()
                    ?: return@forEachVerse

                val words = verse.optJSONArray("words")
                    ?: return@forEachVerse

                for (i in 0 until words.length()) {
                    val word = words.getJSONObject(i)

                    if (word.optString("char_type_name") != "word") {
                        continue
                    }

                    items.add(
                        WordMeaningEntity(
                            surahId = s,
                            ayahNumber = ayah,
                            word = word.optInt("position"),
                            gloss = word.optJSONObject("translation")
                                ?.optString("text")
                                .orEmpty(),
                            translit = word.optJSONObject("transliteration")
                                ?.optString("text")
                                .orEmpty()
                        )
                    )
                }
            }

            if (!ok || items.isEmpty()) {
                return@withContext false
            }

            repo.saveWords(items)
            onProgress(s)
        }

        true
    }

    suspend fun downloadTranslation(
        repo: QuranRepository,
        id: Int,
        isActive: () -> Boolean,
        onProgress: (Int) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {

        for (s in 1..114) {
            if (!isActive()) return@withContext false

            val items = ArrayList<TranslationEntity>(300)

            val ok = forEachVerse(
                "${ChapterAudioRepository.API}/verses/by_chapter/$s" +
                    "?translations=$id&fields=verse_key"
            ) { verse ->

                val key = verse.optString("verse_key").split(":")
                val ayah = key.getOrNull(1)?.toIntOrNull()
                    ?: return@forEachVerse

                val translation = verse.optJSONArray("translations")
                    ?.optJSONObject(0)
                    ?.optString("text")
                    .orEmpty()

                val clean = cleanHtml(translation)

                if (clean.isNotEmpty()) {
                    items.add(
                        TranslationEntity(
                            translationId = id,
                            surahId = s,
                            ayahNumber = ayah,
                            text = clean
                        )
                    )
                }
            }

            if (!ok || items.isEmpty()) {
                return@withContext false
            }

            repo.saveTranslations(items)
            onProgress(s)
        }

        true
    }

    suspend fun downloadTafsir(
        repo: QuranRepository,
        id: Int,
        language: String,
        isActive: () -> Boolean,
        onProgress: (Int) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {

        for (s in 1..114) {
            if (!isActive()) return@withContext false

            val items = ArrayList<TafsirEntity>(300)

            val ok = forEachVerse(
                "${ChapterAudioRepository.API}/verses/by_chapter/$s" +
                    "?tafsirs=$id&fields=verse_key"
            ) { verse ->

                val key = verse.optString("verse_key").split(":")
                val ayah = key.getOrNull(1)?.toIntOrNull()
                    ?: return@forEachVerse

                val tafsirs = verse.optJSONArray("tafsirs")
                    ?: return@forEachVerse

                for (i in 0 until tafsirs.length()) {
                    val tafsir = tafsirs.getJSONObject(i)

                    val resourceId = tafsir.optInt(
                        "resource_id",
                        tafsir.optInt("tafsir_id", -1)
                    )

                    if (resourceId != id) continue

                    val text = cleanHtml(
                        tafsir.optString("text")
                    )

                    if (text.isNotEmpty()) {
                        items.add(
                            TafsirEntity(
                                tafsirId = id,
                                surahId = s,
                                ayahNumber = ayah,
                                language = language,
                                text = text
                            )
                        )
                    }
                }
            }

            if (!ok || items.isEmpty()) {
                return@withContext false
            }

            repo.saveTafsirs(items)
            onProgress(s)
        }

        true
    }
}

/**
 * Runs a resource download under WorkManager so it can continue
 * after the user leaves the screen.
 */
class ResourceDownloadWorker(
    ctx: Context,
    params: WorkerParameters
) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as MawridQuranApp
        val repo = app.quranRepository

        val kind = inputData.getString(KEY_KIND)
            ?: return Result.failure()

        val total = if (kind == KIND_MADINAH) 604 else 114

        val progress: (Int) -> Unit = { number ->
            setProgressAsync(
                workDataOf(
                    KEY_DONE to number,
                    KEY_TOTAL to total
                )
            )
        }

        val ok = when (kind) {
            KIND_WORDS -> {
                ResourceDownloader.downloadWords(
                    repo,
                    { !isStopped },
                    progress
                )
            }

            KIND_TRANSLATION -> {
                ResourceDownloader.downloadTranslation(
                    repo,
                    inputData.getInt(KEY_ID, 20),
                    { !isStopped },
                    progress
                )
            }

            KIND_TAFSIR -> {
                ResourceDownloader.downloadTafsir(
                    repo,
                    inputData.getInt(KEY_ID, -1),
                    inputData.getString(KEY_LANGUAGE) ?: "en",
                    { !isStopped },
                    progress
                )
            }

            KIND_MADINAH -> {
                app.madinahPack.downloadAll(
                    inputData.getBoolean(KEY_COLORED, true),
                    { !isStopped },
                    progress
                ) == 0
            }

            else -> false
        }

        return if (ok) {
            Result.success()
        } else if (isStopped) {
            Result.failure()
        } else {
            Result.retry()
        }
    }

    companion object {
        const val KEY_KIND = "kind"
        const val KEY_ID = "id"
        const val KEY_LANGUAGE = "language"
        const val KEY_DONE = "done"
        const val KEY_TOTAL = "total"

        const val KIND_WORDS = "words"
        const val KIND_TRANSLATION = "translation"
        const val KIND_TAFSIR = "tafsir"
        const val KIND_MADINAH = "madinah"

        const val KEY_COLORED = "colored"

        fun input(
            kind: String,
            id: Int = 0,
            colored: Boolean = true,
            language: String = "en"
        ): Data = workDataOf(
            KEY_KIND to kind,
            KEY_ID to id,
            KEY_COLORED to colored,
            KEY_LANGUAGE to language
        )
    }
}
