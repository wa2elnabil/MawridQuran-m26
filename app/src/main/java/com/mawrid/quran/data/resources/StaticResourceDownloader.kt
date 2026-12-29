
package com.mawrid.quran.data.resources

import com.mawrid.quran.data.entity.TafsirEntity
import com.mawrid.quran.data.entity.TranslationEntity
import com.mawrid.quran.data.repository.QuranRepository
import com.mawrid.quran.domain.model.ContentResource
import com.mawrid.quran.domain.model.ContentResourceType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

/**
 * Downloads translations and tafsirs from their edition-specific source formats.\n * Most editions use static JSON; the King Fahd Complex edition uses its\n * official ZIP/CSV archive.
 *
 * No Quran.com API endpoints, API keys, or account authentication are used.
 *
 * Arabic Quran text is never modified by this class.
 */
object StaticResourceDownloader {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(90, TimeUnit.SECONDS)
        .build()

    private const val TOTAL_SURAHS = 114

    private fun encodePathSegment(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name())
            .replace("+", "%20")

    private fun translationUrl(
        slug: String,
        surah: Int
    ): String =
        "https://quran-json.risanb.com/translations/" +
            "${encodePathSegment(slug)}/chapters/$surah.json"

    private fun tafsirUrl(
        slug: String,
        surah: Int
    ): String =
        "https://cdn.jsdelivr.net/gh/spa5k/tafsir_api@" +
            "${StaticContentCatalog.TAFSIR_API_VERSION}/" +
            "tafsir/${encodePathSegment(slug)}/$surah.json"

    /**
     * Cancels the underlying OkHttp call immediately when the owning download
     * coroutine is cancelled.
     */
    private suspend fun downloadJson(url: String): String =
        suspendCancellableCoroutine { continuation ->
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()
            val call = client.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : okhttp3.Callback {
                override fun onFailure(call: okhttp3.Call, error: IOException) {
                    if (continuation.isActive) {
                        continuation.resumeWith(Result.failure(error))
                    }
                }

                override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
                    val result = runCatching {
                        response.use {
                            if (!it.isSuccessful) {
                                throw IOException(
                                    "Download failed: HTTP ${it.code}, URL: $url"
                                )
                            }
                            it.body?.string()
                                ?.takeIf { body -> body.isNotBlank() }
                                ?: throw IOException("Empty response: $url")
                        }
                    }
                    if (continuation.isActive) {
                        continuation.resumeWith(result)
                    }
                }
            })
        }

    private val htmlTags = Regex("<[^>]*>")

    private val scriptAndStyle = Regex(
        "<(script|style)[^>]*>.*?</\\1>",
        setOf(
            RegexOption.IGNORE_CASE,
            RegexOption.DOT_MATCHES_ALL
        )
    )

    private fun cleanText(value: String): String {
        return scriptAndStyle
            .replace(value, "")
            .let { htmlTags.replace(it, "") }
            .replace("&nbsp;", " ")
            .replace("&#160;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace(Regex("[\\t\\r\\n ]+"), " ")
            .trim()
    }

    /**
     * Downloads all 114 chapters of a translation.
     *
     * Each chapter is saved only after its JSON has been parsed
     * successfully and contains usable verse text.
     */
    suspend fun downloadTranslation(
        repo: QuranRepository,
        resource: ContentResource,
        isActive: () -> Boolean,
        onProgress: (Int) -> Unit
    ): Boolean {
        if (resource.type != ContentResourceType.TRANSLATION) {
            return false
        }

        val translationId = resource.translationId
            ?: return false

        val slug = resource.id
            .takeIf { it.isNotBlank() }
            ?: return false

        return withContext(Dispatchers.IO) {
            try {
                for (surah in 1..TOTAL_SURAHS) {
                    coroutineContext.ensureActive()

                    if (!isActive()) {
                        return@withContext false
                    }

                    val body = downloadJson(
                        translationUrl(slug, surah)
                    )

                    val json = JSONObject(body)

                    val verses = json.optJSONArray("verses")
                        ?: throw IOException(
                            "Translation chapter $surah has no verses array"
                        )

                    val expectedAyahs = repo.getAyahsBySurah(surah)
                        .map { it.ayahNumber }
                        .toSet()
                    val items = ArrayList<TranslationEntity>(
                        verses.length()
                    )

                    for (index in 0 until verses.length()) {
                        val verse = verses.optJSONObject(index)
                            ?: continue

                        val ayah = verse.optInt("id", -1)
                        if (ayah <= 0) continue

                        val text = cleanText(
                            verse.optString("translation")
                        )

                        if (text.isBlank()) continue

                        items.add(
                            TranslationEntity(
                                translationId = translationId,
                                surahId = surah,
                                ayahNumber = ayah,
                                text = text
                            )
                        )
                    }

                    val downloadedAyahs = items.map { it.ayahNumber }.toSet()
                    if (!VerseCoverage.isComplete(expectedAyahs, items.map { it.ayahNumber })) {
                        throw IOException(
                            "Translation chapter $surah is incomplete: " +
                                "${downloadedAyahs.size}/${expectedAyahs.size} ayahs"
                        )
                    }

                    repo.saveTranslations(items)
                    onProgress(surah)
                }

                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e(
                    "StaticResourceDownloader",
                    "Translation download failed for ${resource.id}",
                    e
                )
                false
            }
        }
    }

    /**
     * Downloads a complete tafsir edition. JSON editions are fetched chapter-by-chapter;\n     * King Fahd Complex Tafsir al-Muyassar 3.0 is imported from its official ZIP/CSV.
     *
     * IMPORTANT:
     * The spa5k/tafsir_api source returns a JSON ARRAY directly:
     *
     * [
     *   {
     *     "text": "...",
     *     "ayah": 1,
     *     "surah": 1
     *   }
     * ]
     *
     * It does NOT return an object containing an "ayahs" array.
     */
    suspend fun downloadTafsir(
        repo: QuranRepository,
        resource: ContentResource,
        isActive: () -> Boolean,
        onProgress: (Int) -> Unit
    ): Boolean {
        if (resource.type != ContentResourceType.TAFSIR) {
            return false
        }

        val slug = resource.id
            .takeIf { it.isNotBlank() }
            ?: return false

        if (slug == StaticContentCatalog.KING_FAHD_MUYASSAR_ID) {
            return downloadKingFahdMuyassar(repo, isActive, onProgress)
        }

        return withContext(Dispatchers.IO) {
            try {
                for (surah in 1..TOTAL_SURAHS) {
                    coroutineContext.ensureActive()

                    if (!isActive()) {
                        return@withContext false
                    }

                    val body = downloadJson(
                        tafsirUrl(slug, surah)
                    )

                    // The upstream endpoint returns a root JSON array.
                    val ayahs = JSONArray(body)

                    val expectedAyahs = repo.getAyahsBySurah(surah)
                        .map { it.ayahNumber }
                        .toSet()
                    val items = ArrayList<TafsirEntity>(
                        ayahs.length()
                    )

                    for (index in 0 until ayahs.length()) {
                        val ayahObject = ayahs.optJSONObject(index)
                            ?: continue

                        val ayah = ayahObject.optInt("ayah", -1)
                        val chapter = ayahObject.optInt(
                            "surah",
                            surah
                        )

                        if (chapter != surah || ayah <= 0) {
                            continue
                        }

                        val text = cleanText(
                            ayahObject.optString("text")
                        )

                        if (text.isBlank()) continue

                        items.add(
                            TafsirEntity(
                                tafsirId = slug,
                                surahId = surah,
                                ayahNumber = ayah,
                                text = text
                            )
                        )
                    }

                    val downloadedAyahs = items.map { it.ayahNumber }.toSet()
                    if (!VerseCoverage.isComplete(expectedAyahs, items.map { it.ayahNumber })) {
                        throw IOException(
                            "Tafsir chapter $surah is incomplete: " +
                                "${downloadedAyahs.size}/${expectedAyahs.size} ayahs"
                        )
                    }

                    repo.saveTafsirs(items)
                    onProgress(surah)
                }

                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e(
                    "StaticResourceDownloader",
                    "Tafsir download failed for $slug",
                    e
                )
                false
            }
        }
    }

    /**
     * Streams the official archive to a temporary file on OkHttp's callback
     * thread. Cancelling the import cancels the HTTP call and removes the
     * partial file, without buffering the ZIP in memory.
     */
    private suspend fun downloadArchive(url: String): java.io.File =
        suspendCancellableCoroutine { continuation ->
            val tempFile = java.io.File.createTempFile("mawrid-tafsir-", ".zip")
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/zip, application/octet-stream")
                .build()
            val call = client.newCall(request)
            continuation.invokeOnCancellation {
                call.cancel()
                tempFile.delete()
            }
            call.enqueue(object : okhttp3.Callback {
                override fun onFailure(call: okhttp3.Call, error: IOException) {
                    tempFile.delete()
                    if (continuation.isActive) {
                        continuation.resumeWith(Result.failure(error))
                    }
                }

                override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
                    val result = runCatching {
                        response.use {
                            if (!it.isSuccessful) {
                                throw IOException(
                                    "King Fahd archive download failed: HTTP ${it.code}"
                                )
                            }
                            val body = it.body
                                ?: throw IOException("King Fahd archive response is empty")
                            body.byteStream().use { input ->
                                tempFile.outputStream().buffered().use { output ->
                                    input.copyTo(output)
                                }
                            }
                        }
                        tempFile
                    }
                    if (continuation.isActive) {
                        continuation.resumeWith(result)
                    } else {
                        tempFile.delete()
                    }
                }
            })
        }

    /**
     * Downloads and validates the official King Fahd Complex Tafsir al-Muyassar 3.0.
     * The importer reads only the tafsir column; Quran text columns are ignored.
     * No Room rows are written until all 6,236 canonical ayah keys validate.
     */
    private suspend fun downloadKingFahdMuyassar(
        repo: QuranRepository,
        isActive: () -> Boolean,
        onProgress: (Int) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            coroutineContext.ensureActive()
            if (!isActive()) return@withContext false
            val archive = downloadArchive(StaticContentCatalog.KING_FAHD_MUYASSAR_URL)
            val records = try {
                coroutineContext.ensureActive()
                archive.inputStream().buffered().use { input ->
                    KingFahdTafsirImporter.readArchive(
                        input,
                        (1..TOTAL_SURAHS).associateWith { surah ->
                            repo.getAyahsBySurah(surah).map { it.ayahNumber }.toSet()
                        }
                    )
                }
            } finally {
                archive.delete()
            }
            coroutineContext.ensureActive()
            if (!isActive()) return@withContext false
            // One validated batch insert avoids chapter-by-chapter partial installs.
            repo.saveTafsirs(records)
            onProgress(TOTAL_SURAHS)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("StaticResourceDownloader", "King Fahd Tafsir import failed", e)
            false
        }
    }

}
