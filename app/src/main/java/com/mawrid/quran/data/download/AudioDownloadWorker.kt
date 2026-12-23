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
 *
 * Continuous reciter:
 *   One MP3 per surah, with resumable HTTP Range downloads.
 *
 * Non-continuous reciter:
 *   Individual MP3 files per ayah.
 *
 * Partial files are retained after interruption and resumed on retry.
 * If a server rejects or invalidates a resume request, the worker retries
 * once from the beginning instead of repeatedly using a broken partial file.
 */
class AudioDownloadWorker(
    ctx: Context,
    params: WorkerParameters
) : CoroutineWorker(ctx, params) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private class InvalidRangeResponse : Exception()

    override suspend fun doWork(): Result {
        val app = applicationContext as MawridQuranApp

        val reciter = Reciter.byId(
            inputData.getString(KEY_RECITER) ?: return Result.failure()
        )

        val surahs = inputData.getIntArray(KEY_SURAHS)?.toList()
            ?: return Result.failure()

        if (surahs.isEmpty()) return Result.failure()

        val counts = app.quranRepository.getSurahs()
            .associate { it.id to it.ayahCount }

        val chapters = app.chapterAudioRepository

        for ((i, surah) in surahs.withIndex()) {
            if (isStopped) return Result.failure()

            report(i, surahs.size, 0f, surah)

            val timing = chapters.timing(reciter, surah)

            val ok = if (timing != null) {
                if (
                    AudioStorage.localChapter(
                        applicationContext,
                        reciter.id,
                        surah
                    ) != null
                ) {
                    true
                } else {
                    downloadFile(
                        timing.audioUrl,
                        AudioStorage.chapterFile(
                            applicationContext,
                            reciter.id,
                            surah
                        ),
                        AudioStorage.chapterPart(
                            applicationContext,
                            reciter.id,
                            surah
                        )
                    ) { fraction ->
                        report(i, surahs.size, fraction, surah)
                    }
                }
            } else {
                downloadAyahs(
                    reciter,
                    surah,
                    counts[surah] ?: 0
                ) { fraction ->
                    report(i, surahs.size, fraction, surah)
                }
            }

            if (!ok) {
                return if (isStopped) {
                    Result.failure()
                } else {
                    Result.retry()
                }
            }
        }

        report(surahs.size, surahs.size, 0f, surahs.last())

        return Result.success()
    }

    private suspend fun report(
        done: Int,
        total: Int,
        currentFraction: Float,
        surah: Int
    ) {
        val percent = (
            ((done + currentFraction) / total) * 100f
        ).toInt().coerceIn(0, 100)

        setProgress(
            workDataOf(
                KEY_PERCENT to percent,
                KEY_SURAH to surah,
                KEY_DONE to done,
                KEY_TOTAL to total
            )
        )
    }

    /**
     * Downloads a file, resuming only when the server confirms
     * the exact requested byte range.
     *
     * A 200 response always starts a fresh download.
     * A 206 response must contain a valid Content-Range.
     *
     * If a resume request receives an invalid range response or HTTP 416,
     * the partial file is discarded and one fresh request is attempted.
     */
    private suspend fun downloadFile(
        url: String,
        target: File,
        part: File,
        allowResume: Boolean = true
        onFraction: suspend (Float) -> Unit,
    ): Boolean {
        target.parentFile?.mkdirs()
        part.parentFile?.mkdirs()

        return try {
            val existingBytes = if (allowResume && part.isFile) {
                part.length()
            } else {
                0L
            }

            val request = Request.Builder()
                .url(url)
                .apply {
                    if (existingBytes > 0L) {
                        header("Range", "bytes=$existingBytes-")
                    }
                }
                .build()

            client.newCall(request).execute().use { response ->

                if (existingBytes > 0L && response.code == 416) {
                    throw InvalidRangeResponse()
                }

                if (!response.isSuccessful) return false

                val body = response.body ?: return false

                val isPartial = response.code == 206

                if (response.code != 200 && !isPartial) {
                    return false
                }

                var expectedTotal = -1L
                var expectedResponseBytes = -1L
                val startOffset: Long

                if (isPartial) {
                    if (existingBytes <= 0L) {
                        if (allowResume) throw InvalidRangeResponse()
                        return false
                    }

                    val range = response.header("Content-Range")
                        ?: throw InvalidRangeResponse()

                    val match = Regex(
                        "^bytes (\\d+)-(\\d+)/(\\d+|\\*)$"
                    ).matchEntire(range)
                        ?: throw InvalidRangeResponse()

                    val rangeStart = match.groupValues[1].toLongOrNull()
                        ?: throw InvalidRangeResponse()

                    val rangeEnd = match.groupValues[2].toLongOrNull()
                        ?: throw InvalidRangeResponse()

                    if (rangeStart != existingBytes || rangeEnd < rangeStart) {
                        throw InvalidRangeResponse()
                    }

                    startOffset = rangeStart
                    expectedResponseBytes = rangeEnd - rangeStart + 1L
                    expectedTotal = match.groupValues[3].toLongOrNull() ?: -1L

                    // Validate the range against the advertised file size.
                    if (
                        expectedTotal >= 0L &&
                        (
                            rangeEnd >= expectedTotal ||
                            existingBytes >= expectedTotal
                        )
                    ) {
                        throw InvalidRangeResponse()
                    }

                    val bodyLength = body.contentLength()

                    if (
                        bodyLength >= 0L &&
                        bodyLength != expectedResponseBytes
                    ) {
                        throw InvalidRangeResponse()
                    }
                } else {
                    // Server ignored Range or this is a new download.
                    // Never append a full 200 response to an old partial file.
                    startOffset = 0L

                    val bodyLength = body.contentLength()

                    if (bodyLength >= 0L) {
                        expectedResponseBytes = bodyLength
                        expectedTotal = bodyLength
                    }
                }
                RandomAccessFile(part, "rw").use { file ->
                    if (isPartial) {
                        file.seek(existingBytes)
                    } else {
                        // Start from zero; never append a full response to
                        // an existing partial download.
                        file.setLength(0L)
                        file.seek(0L)
                    }

                    val buffer = ByteArray(32 * 1024)
                    var written = startOffset
                    var responseWritten = 0L
                    var lastReport = 0L

                    body.byteStream().use { input ->
                        while (true) {
                            if (isStopped) return false

                            val count = input.read(buffer)
                            if (count < 0) break

                            file.write(buffer, 0, count)
                            written += count
                            responseWritten += count

                            if (
                                expectedTotal > 0L &&
                                written - lastReport >= 256 * 1024
                            ) {
                                lastReport = written
                                onFraction(
                                    (written.toFloat() / expectedTotal.toFloat())
                                        .coerceIn(0f, 1f)
                                )
                            }
                        }

                        file.fd.sync()
                    }

                    if (
                        expectedResponseBytes >= 0L &&
                        responseWritten != expectedResponseBytes
                    ) {
                        return false
                    }

                    if (
                        expectedTotal >= 0L &&
                        written != expectedTotal
                    ) {
                        return false
                    }
                }
            }

            if (!part.isFile || part.length() <= 1024L) {
                part.delete()
                return false
            }

            val installTemp = File(
                target.parentFile,
                target.name + ".installing"
            )

            try {
                part.copyTo(installTemp, overwrite = true)

                if (target.exists() && !target.delete()) {
                    return false
                }

                if (!installTemp.renameTo(target)) {
                    return false
                }

                part.delete()
                true
            } finally {
                installTemp.delete()
            }
        } catch (invalidRange: InvalidRangeResponse) {
            if (!allowResume || isStopped) return false

            // Discard the unusable partial file and retry once from byte zero.
            part.delete()

            return downloadFile(
                url = url,
                target = target,
                part = part,
                onFraction = onFraction,
                allowResume = false
            )
        } catch (t: Exception) {
            // Preserve a valid partial file for a later retry.
            false
        }
    }

    private suspend fun downloadAyahs(
        reciter: Reciter,
        surah: Int,
        count: Int,
        onFraction: suspend (Float) -> Unit
    ): Boolean {
        if (count < 1) return false

        for (ayah in 1..count) {
            if (isStopped) return false

            val target = AudioStorage.ayahFile(
                applicationContext,
                reciter.id,
                surah,
                ayah
            )

            if (target.exists() && target.length() > 1024L) {
                onFraction(ayah.toFloat() / count)
                continue
            }

            val part = File(target.parentFile, "$ayah.mp3.part")

            val downloaded = downloadFile(
                reciter.audioUrl(surah, ayah),
                target,
                part
            ) {}

            if (!downloaded) return false

            onFraction(ayah.toFloat() / count)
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

        fun input(
            reciterId: String,
            surahs: List<Int>
        ): Data = workDataOf(
            KEY_RECITER to reciterId,
            KEY_SURAHS to surahs.toIntArray()
        )
    }
}               	 