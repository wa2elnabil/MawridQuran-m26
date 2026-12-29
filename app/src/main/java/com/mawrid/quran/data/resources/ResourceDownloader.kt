
package com.mawrid.quran.data.resources

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.mawrid.quran.MawridQuranApp
import com.mawrid.quran.data.audio.ChapterAudioRepository
import com.mawrid.quran.data.entity.WordMeaningEntity
import com.mawrid.quran.data.repository.QuranRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

/**
 * Downloads optional Quran reference resources.
 *
 * Translations and tafsirs come from the static JSON catalogues.
 * Word meanings and transliteration come from the Quran.com words API.
 * Arabic mushaf text is never modified by these downloads.
 */
object ResourceDownloader {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    /**
     * Uses OkHttp's asynchronous API so cancelling the worker also cancels
     * the in-flight network call instead of waiting for the read timeout.
     */
    private suspend fun get(url: String): JSONObject? =
        suspendCancellableCoroutine { continuation ->
            val call = client.newCall(
                Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .build()
            )
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : okhttp3.Callback {
                override fun onFailure(call: okhttp3.Call, error: java.io.IOException) {
                    if (continuation.isActive) {
                        continuation.resumeWith(Result.success(null))
                    }
                    if (!call.isCanceled()) {
                        android.util.Log.w(
                            "ResourceDownloader",
                            "Resource request failed",
                            error
                        )
                    }
                }

                override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
                    val result = try {
                        response.use {
                            if (!it.isSuccessful) {
                                null
                            } else {
                                it.body?.string()
                                    ?.takeIf { body -> body.isNotBlank() }
                                    ?.let(::JSONObject)
                            }
                        }
                    } catch (error: Exception) {
                        android.util.Log.w(
                            "ResourceDownloader",
                            "Resource response parsing failed",
                            error
                        )
                        null
                    }
                    if (continuation.isActive) {
                        continuation.resumeWith(Result.success(result))
                    }
                }
            })
        }

    /**
     * Downloads word meanings.
     *
     * This is the remaining legacy API-based resource downloader.
     */
    suspend fun downloadWords(
        repo: QuranRepository,
        isActive: () -> Boolean,
        onProgress: (Int) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        val canonicalIndex = repo.index()

        for (surah in 1..114) {
            coroutineContext.ensureActive()
            if (!isActive()) return@withContext false

            val expectedAyahs = repo.getAyahsBySurah(surah)
                .map { it.ayahNumber }
                .toSet()
            val expectedWordCounts = expectedAyahs.associateWith { ayah ->
                canonicalIndex.get(surah, ayah)?.words?.wordCount ?: 0
            }
            if (expectedWordCounts.isEmpty() || expectedWordCounts.values.any { it <= 0 }) {
                android.util.Log.e(
                    "ResourceDownloader",
                    "Canonical word boundaries are missing for surah $surah"
                )
                return@withContext false
            }
            val seenAyahs = mutableSetOf<Int>()
            val items = ArrayList<WordMeaningEntity>(400)
            var page = 1

            while (true) {
                coroutineContext.ensureActive()
                if (!isActive()) return@withContext false

                val url =
                    "${ChapterAudioRepository.API}/verses/by_chapter/$surah" +
                    "?language=en&words=true&word_fields=text_uthmani" +
                    "&per_page=50&page=$page"

                val json = get(url) ?: return@withContext false
                val verses = json.optJSONArray("verses")
                    ?: return@withContext false

                for (i in 0 until verses.length()) {
                    val verse = verses.optJSONObject(i) ?: continue

                    val key = verse.optString("verse_key").split(":")
                    val ayah = key.getOrNull(1)?.toIntOrNull()
                        ?: continue

                    val words = verse.optJSONArray("words")
                        ?: continue

                    var verseHasWord = false
                    for (wordIndex in 0 until words.length()) {
                        val word = words.optJSONObject(wordIndex)
                            ?: continue

                        if (word.optString("char_type_name") != "word") {
                            continue
                        }

                        items.add(
                            WordMeaningEntity(
                                surahId = surah,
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
                        verseHasWord = true
                    }
                    if (verseHasWord) seenAyahs.add(ayah)
                }

                val nextPage = json.optJSONObject("pagination")
                    ?.let { pagination ->
                        if (pagination.isNull("next_page")) {
                            0
                        } else {
                            pagination.optInt("next_page", 0)
                        }
                    } ?: 0

                if (nextPage <= 0) break
                page = nextPage
            }

            val downloadedPositions = items
                .groupBy { it.ayahNumber }
                .mapValues { (_, words) -> words.map { it.word } }
            if (items.isEmpty() ||
                !VerseCoverage.isComplete(expectedAyahs, seenAyahs.toList()) ||
                !WordCoverage.isComplete(expectedWordCounts, downloadedPositions)
            ) {
                android.util.Log.e(
                    "ResourceDownloader",
                    "Word data for surah $surah is incomplete or duplicated"
                )
                return@withContext false
            }

            repo.saveWords(items)
            onProgress(surah)
        }

        true
    }

    /**
     * Downloads a translation selected from the static catalogue.
     *
     * The local numeric ID is retained for compatibility with the
     * existing Room translation table and user preferences.
     */
    suspend fun downloadTranslation(
        repo: QuranRepository,
        localId: Int,
        isActive: () -> Boolean,
        onProgress: (Int) -> Unit
    ): Boolean {
        val resource = StaticContentCatalog.translationByLocalId(localId)
            ?: return false

        return StaticResourceDownloader.downloadTranslation(
            repo = repo,
            resource = resource,
            isActive = isActive,
            onProgress = onProgress
        )
    }

    /**
     * Downloads a tafsir selected by its stable catalogue slug.
     *
     * Tafsir IDs are strings. They must never be converted to numeric
     * IDs or mixed with translation IDs.
     */
    suspend fun downloadTafsir(
        repo: QuranRepository,
        resourceId: String,
        isActive: () -> Boolean,
        onProgress: (Int) -> Unit
    ): Boolean {
        val resource = StaticContentCatalog.tafsirBySlug(resourceId)
            ?: return false

        return StaticResourceDownloader.downloadTafsir(
            repo = repo,
            resource = resource,
            isActive = isActive,
            onProgress = onProgress
        )
    }
}

/**
 * WorkManager worker for background resource downloads.
 */
class ResourceDownloadWorker(
    ctx: Context,
    params: WorkerParameters
) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? MawridQuranApp
            ?: return Result.failure()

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

        val ok = try {
            when (kind) {
                KIND_WORDS -> {
                    ResourceDownloader.downloadWords(
                        repo = repo,
                        isActive = { !isStopped },
                        onProgress = progress
                    )
                }

                KIND_TRANSLATION -> {
                    val id = inputData.getInt(KEY_ID, -1)

                    if (id <= 0) {
                        false
                    } else {
                        ResourceDownloader.downloadTranslation(
                            repo = repo,
                            localId = id,
                            isActive = { !isStopped },
                            onProgress = progress
                        )
                    }
                }

                KIND_TAFSIR -> {
                    val resourceId = inputData
                        .getString(KEY_RESOURCE_ID)
                        ?.trim()
                        .orEmpty()

                    if (resourceId.isBlank()) {
                        false
                    } else {
                        ResourceDownloader.downloadTafsir(
                            repo = repo,
                            resourceId = resourceId,
                            isActive = { !isStopped },
                            onProgress = progress
                        )
                    }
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
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            android.util.Log.e(
                "ResourceDownloadWorker",
                "Resource download failed",
                error
            )
            false
        }

        return when {
            ok -> Result.success()
            isStopped -> Result.failure()
            runAttemptCount < MAX_RETRIES -> Result.retry()
            else -> Result.failure()
        }
    }

    companion object {
        const val KEY_KIND = "kind"

        /** Existing integer ID used by translations. */
        const val KEY_ID = "id"

        /** Stable string slug used by tafsir editions. */
        const val KEY_RESOURCE_ID = "resource_id"

        const val KEY_DONE = "done"
        const val KEY_TOTAL = "total"

        const val KIND_WORDS = "words"
        const val KIND_TRANSLATION = "translation"
        const val KIND_TAFSIR = "tafsir"
        const val KIND_MADINAH = "madinah"

        const val KEY_COLORED = "colored"

        private const val MAX_RETRIES = 3

        /**
         * Existing callers can continue using the integer ID overload.
         */
        fun input(
            kind: String,
            id: Int = 0,
            colored: Boolean = true
        ): Data = workDataOf(
            KEY_KIND to kind,
            KEY_ID to id,
            KEY_COLORED to colored
        )

        /**
         * Tafsir downloads use a string edition slug.
         */
        fun tafsirInput(
            resourceId: String
        ): Data = workDataOf(
            KEY_KIND to KIND_TAFSIR,
            KEY_RESOURCE_ID to resourceId
        )
    }
}
