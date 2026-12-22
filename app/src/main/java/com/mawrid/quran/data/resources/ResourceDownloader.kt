package com.mawrid.quran.data.resources

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.mawrid.quran.MawridQuranApp
import com.mawrid.quran.data.audio.ChapterAudioRepository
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
 * Offline word-by-word meanings and translations, fetched once from the Quran.com API and stored in
 * the local resource database. Nothing here ever touches the Arabic text.
 */
object ResourceDownloader {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private fun get(url: String): JSONObject? = try {
        client.newCall(Request.Builder().url(url).header("Accept", "application/json").build()).execute().use { r ->
            if (r.isSuccessful) JSONObject(r.body?.string().orEmpty()) else null
        }
    } catch (t: Throwable) { null }

    private val TAGS = Regex("<[^>]*>")
    private val FOOTNOTE = Regex("<sup[^>]*>.*?</sup>", RegexOption.DOT_MATCHES_ALL)

    /** Pages through one chapter; [onVerse] gets each verse json. Returns false on a network/parse failure. */
    private fun forEachVerse(url: String, onVerse: (JSONObject) -> Unit): Boolean {
        var page = 1
        while (true) {
            val j = get("$url&per_page=50&page=$page") ?: return false
            val verses = j.optJSONArray("verses") ?: return false
            for (i in 0 until verses.length()) onVerse(verses.getJSONObject(i))
            val next = j.optJSONObject("pagination")?.let { if (it.isNull("next_page")) 0 else it.optInt("next_page", 0) } ?: 0
            if (next <= 0) return true
            page = next
        }
    }

    suspend fun downloadWords(repo: QuranRepository, isActive: () -> Boolean, onProgress: (Int) -> Unit): Boolean =
        withContext(Dispatchers.IO) {
            for (s in 1..114) {
                if (!isActive()) return@withContext false
                val items = ArrayList<WordMeaningEntity>(400)
                val ok = forEachVerse("${ChapterAudioRepository.API}/verses/by_chapter/$s?language=en&words=true&word_fields=text_uthmani") { v ->
                    val key = v.optString("verse_key").split(":")
                    val ayah = key.getOrNull(1)?.toIntOrNull() ?: return@forEachVerse
                    val ws = v.optJSONArray("words") ?: return@forEachVerse
                    for (i in 0 until ws.length()) {
                        val w = ws.getJSONObject(i)
                        if (w.optString("char_type_name") != "word") continue
                        items.add(
                            WordMeaningEntity(
                                s, ayah, w.optInt("position"),
                                w.optJSONObject("translation")?.optString("text").orEmpty(),
                                w.optJSONObject("transliteration")?.optString("text").orEmpty()
                            )
                        )
                    }
                }
                if (!ok || items.isEmpty()) return@withContext false
                repo.saveWords(items)
                onProgress(s)
            }
            true
        }

    suspend fun downloadTranslation(repo: QuranRepository, id: Int, isActive: () -> Boolean, onProgress: (Int) -> Unit): Boolean =
        withContext(Dispatchers.IO) {
            for (s in 1..114) {
                if (!isActive()) return@withContext false
                val items = ArrayList<TranslationEntity>(300)
                val ok = forEachVerse("${ChapterAudioRepository.API}/verses/by_chapter/$s?translations=$id&fields=verse_key") { v ->
                    val key = v.optString("verse_key").split(":")
                    val ayah = key.getOrNull(1)?.toIntOrNull() ?: return@forEachVerse
                    val t = v.optJSONArray("translations")?.optJSONObject(0)?.optString("text").orEmpty()
                    val clean = TAGS.replace(FOOTNOTE.replace(t, ""), "").replace("&nbsp;", " ").trim()
                    if (clean.isNotEmpty()) items.add(TranslationEntity(id, s, ayah, clean))
                }
                if (!ok || items.isEmpty()) return@withContext false
                repo.saveTranslations(items)
                onProgress(s)
            }
            true
        }
}

/** Runs a resource download under WorkManager so it survives leaving the screen. */
class ResourceDownloadWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as MawridQuranApp
        val repo = app.quranRepository
        val kind = inputData.getString(KEY_KIND) ?: return Result.failure()
        val total = if (kind == KIND_MADINAH) 604 else 114
        val progress: (Int) -> Unit = { n -> setProgressAsync(workDataOf(KEY_DONE to n, KEY_TOTAL to total)) }
        val ok = when (kind) {
            KIND_WORDS -> ResourceDownloader.downloadWords(repo, { !isStopped }, progress)
            KIND_TRANSLATION -> ResourceDownloader.downloadTranslation(repo, inputData.getInt(KEY_ID, 20), { !isStopped }, progress)
            KIND_MADINAH -> app.madinahPack.downloadAll(inputData.getBoolean(KEY_COLORED, true), { !isStopped }, progress) == 0
            else -> false
        }
        return if (ok) Result.success() else if (isStopped) Result.failure() else Result.retry()
    }

    companion object {
        const val KEY_KIND = "kind"
        const val KEY_ID = "id"
        const val KEY_DONE = "done"
        const val KEY_TOTAL = "total"
        const val KIND_WORDS = "words"
        const val KIND_TRANSLATION = "translation"
        const val KIND_MADINAH = "madinah"
        const val KEY_COLORED = "colored"
        fun input(kind: String, id: Int = 0, colored: Boolean = true): Data =
            workDataOf(KEY_KIND to kind, KEY_ID to id, KEY_COLORED to colored)
    }
}
