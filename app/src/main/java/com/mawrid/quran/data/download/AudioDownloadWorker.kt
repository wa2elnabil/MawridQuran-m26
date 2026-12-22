package com.mawrid.quran.data.download

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.mawrid.quran.MawridQuranApp
import com.mawrid.quran.data.audio.AudioStorage
import com.mawrid.quran.domain.model.Reciter
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.TimeUnit

/**
 * Downloads a set of surahs for one reciter.
 *  - reciter has a continuous recording  -> one mp3 per surah (+ its timings), resumable (HTTP Range)
 *  - otherwise                            -> per-ayah mp3 files
 * Cancelling the work = pause; partial files are kept and resumed next time.
 * Playback always prefers these local files.
 */
class AudioDownloadWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    override suspend fun doWork(): Result {
        val app = applicationContext as MawridQuranApp
        val reciter = Reciter.byId(inputData.getString(KEY_RECITER) ?: return Result.failure())
        val surahs = inputData.getIntArray(KEY_SURAHS)?.toList() ?: return Result.failure()
        if (surahs.isEmpty()) return Result.failure()
        val counts = app.quranRepository.getSurahs().associate { it.id to it.ayahCount }
        val chapters = app.chapterAudioRepository

        for ((i, s) in surahs.withIndex()) {
            if (isStopped) return Result.failure()
            report(i, surahs.size, 0f, s)
            val timing = chapters.timing(reciter, s)
            val ok = if (timing != null) {
                if (AudioStorage.localChapter(applicationContext, reciter.id, s) != null) true
                else downloadFile(
                    timing.audioUrl,
                    AudioStorage.chapterFile(applicationContext, reciter.id, s),
                    AudioStorage.chapterPart(applicationContext, reciter.id, s)
                ) { f -> report(i, surahs.size, f, s) }
            } else {
                downloadAyahs(reciter, s, counts[s] ?: 0) { f -> report(i, surahs.size, f, s) }
            }
            if (!ok) return if (isStopped) Result.failure() else Result.retry()
        }
        report(surahs.size, surahs.size, 0f, surahs.last())
        return Result.success()
    }

    private suspend fun report(done: Int, total: Int, cur: Float, surah: Int) {
        val pct = (((done + cur) / total) * 100f).toInt().coerceIn(0, 100)
        setProgress(workDataOf(KEY_PERCENT to pct, KEY_SURAH to surah, KEY_DONE to done, KEY_TOTAL to total))
    }

    private suspend fun downloadFile(url: String, target: File, part: File, onFraction: suspend (Float) -> Unit): Boolean {
        target.parentFile?.mkdirs()
        return try {
            val have = if (part.exists()) part.length() else 0L
            val req = Request.Builder().url(url).apply { if (have > 0) header("Range", "bytes=$have-") }.build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return false
                val body = resp.body ?: return false
                val resume = resp.code == 206 && have > 0
                val start = if (resume) have else 0L
                val total = (body.contentLength().takeIf { it > 0 } ?: -1L).let { if (it > 0) it + start else -1L }
                RandomAccessFile(part, "rw").use { raf ->
                    if (resume) raf.seek(have) else raf.setLength(0)
                    val buf = ByteArray(32 * 1024)
                    var written = start
                    var lastReport = 0L
                    body.byteStream().use { input ->
                        while (true) {
                            if (isStopped) return false
                            val n = input.read(buf)
                            if (n < 0) break
                            raf.write(buf, 0, n)
                            written += n
                            if (total > 0 && written - lastReport > 256 * 1024) {
                                lastReport = written
                                onFraction(written.toFloat() / total)
                            }
                        }
                    }
                }
            }
            if (part.length() < 50_000) { part.delete(); return false }
            part.renameTo(target) || run { part.copyTo(target, overwrite = true); part.delete(); true }
        } catch (t: Throwable) {
            false
        }
    }

    private suspend fun downloadAyahs(reciter: Reciter, surah: Int, count: Int, onFraction: suspend (Float) -> Unit): Boolean {
        if (count < 1) return false
        for (a in 1..count) {
            if (isStopped) return false
            val target = AudioStorage.ayahFile(applicationContext, reciter.id, surah, a)
            if (target.exists() && target.length() > 1024) { onFraction(a.toFloat() / count); continue }
            val part = File(target.parentFile, "$a.mp3.part")
            part.delete()
            if (!downloadFile(reciter.audioUrl(surah, a), target, part) {}) return false
            onFraction(a.toFloat() / count)
        }
        return true
    }

    companion object {
        const val KEY_RECITER = "reciter"
        const val KEY_SURAHS = "surahs"
        const val KEY_PERCENT = "percent"
        const val KEY_SURAH = "surah"
        const val KEY_DONE = "done"
        const val KEY_TOTAL = "total"

        fun input(reciterId: String, surahs: List<Int>): Data =
            workDataOf(KEY_RECITER to reciterId, KEY_SURAHS to surahs.toIntArray())
    }
}
