package com.mawrid.quran.data.audio

import android.content.Context
import org.json.JSONObject
import com.mawrid.quran.domain.model.Reciter
import java.io.File

object AudioStorage {

    enum class Status { NONE, PARTIAL, DOWNLOADED }

    fun root(ctx: Context): File =
        (ctx.getExternalFilesDir("audio") ?: File(ctx.filesDir, "audio")).also { it.mkdirs() }

    fun chapterFile(ctx: Context, reciterId: String, surah: Int) =
        File(root(ctx), "$reciterId/chapter_$surah.mp3")

    fun chapterPart(ctx: Context, reciterId: String, surah: Int) =
        File(root(ctx), "$reciterId/chapter_$surah.mp3.part")

    fun timingFile(ctx: Context, reciterId: String, surah: Int) =
        File(ctx.filesDir, "timings/$reciterId/$surah.json")

    fun chapterSourceFile(ctx: Context, reciterId: String, surah: Int) =
        File(root(ctx), "$reciterId/chapter_$surah.mp3.source")

    fun markChapterSource(ctx: Context, reciterId: String, surah: Int, audioUrl: String) {
        val marker = chapterSourceFile(ctx, reciterId, surah)
        marker.parentFile?.mkdirs()
        marker.writeText(audioUrl)
    }

    fun ayahFile(ctx: Context, reciterId: String, surah: Int, ayah: Int) =
        File(root(ctx), "$reciterId/$surah/$ayah.mp3")

    fun localChapter(
        ctx: Context,
        reciterId: String,
        surah: Int,
        expectedAudioUrl: String? = null
    ): File? {
        val f = chapterFile(ctx, reciterId, surah)
        if (!f.isFile || f.length() <= 50_000L) return null
        if (expectedAudioUrl != null) {
            val source = chapterSourceFile(ctx, reciterId, surah)
            if (!source.isFile || source.readText() != expectedAudioUrl) return null
        }
        return f
    }

    fun localAyah(ctx: Context, reciterId: String, surah: Int, ayah: Int): File? {
        val f = ayahFile(ctx, reciterId, surah, ayah)
        return if (f.isFile && f.length() > 1024L) f else null
    }

    fun ayahFilesComplete(ctx: Context, reciterId: String, surah: Int, ayahCount: Int): Boolean {
        if (ayahCount < 1) return false
        for (a in 1..ayahCount) if (localAyah(ctx, reciterId, surah, a) == null) return false
        return true
    }

    /**
     * A chapter is complete only when both the audio and a parseable timing package exist.
     * File existence alone is insufficient: interrupted writes can leave an empty or malformed JSON.
     */
    fun hasValidChapterPackage(
        ctx: Context,
        reciterId: String,
        surah: Int,
        expectedAyahCount: Int? = null
    ): Boolean {
        val file = timingFile(ctx, reciterId, surah)
        if (!file.isFile || file.length() <= 10L) return false
        val timingUrl = runCatching { JSONObject(file.readText()).optString("u") }.getOrNull()
        if (timingUrl.isNullOrBlank() ||
            localChapter(ctx, reciterId, surah, timingUrl) == null
        ) return false
        return try {
            val root = JSONObject(file.readText())
            val audioUrl = root.optString("u")
            val ayahs = root.optJSONArray("ayahs") ?: return false
            if ((!audioUrl.startsWith("https://") && !audioUrl.startsWith("http://")) || ayahs.length() == 0) {
                return false
            }

            if (expectedAyahCount != null && ayahs.length() != expectedAyahCount) {
                return false
            }

            var previousAyah = 0
            for (i in 0 until ayahs.length()) {
                val ayah = ayahs.getJSONObject(i)
                val number = ayah.optInt("a", -1)
                val from = ayah.optLong("f", -1L)
                val to = ayah.optLong("t", -1L)
                val words = ayah.optJSONArray("w") ?: return false
                if (number != previousAyah + 1 || from < 0L || to <= from) return false
                previousAyah = number

                var previousStart = -1L
                for (j in 0 until words.length()) {
                    val word = words.getJSONArray(j)
                    if (word.length() < 3) return false
                    val index = word.optInt(0, -1)
                    val start = word.optLong(1, -1L)
                    val end = word.optLong(2, -1L)
                    if (index < 1 || start < previousStart || start < from - 50L ||
                        end <= start || end > to + 200L
                    ) return false
                    previousStart = start
                }
            }
            if (expectedAyahCount != null && previousAyah != expectedAyahCount) {
                return false
            }
            // An empty word list is valid timing for chapter playback, but does not enable WordSync.
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun hasOfflineWordSync(
        ctx: Context,
        reciterId: String,
        surah: Int,
        expectedAyahCount: Int? = null
    ): Boolean {
        if (!hasValidChapterPackage(ctx, reciterId, surah, expectedAyahCount)) return false
        return try {
            val ayahs = JSONObject(timingFile(ctx, reciterId, surah).readText()).getJSONArray("ayahs")
            for (i in 0 until ayahs.length()) {
                if (ayahs.getJSONObject(i).getJSONArray("w").length() > 0) return true
            }
            false
        } catch (_: Throwable) {
            false
        }
    }

    fun status(ctx: Context, reciter: Reciter, surah: Int, ayahCount: Int): Status {
        if (hasValidChapterPackage(ctx, reciter.id, surah, ayahCount) ||
            ayahFilesComplete(ctx, reciter.id, surah, ayahCount)
        ) return Status.DOWNLOADED

        val any = chapterPart(ctx, reciter.id, surah).exists() ||
            File(root(ctx), "${reciter.id}/$surah").listFiles()?.isNotEmpty() == true ||
            localChapter(ctx, reciter.id, surah) != null ||
            timingFile(ctx, reciter.id, surah).exists()

        return if (any) Status.PARTIAL else Status.NONE
    }

    fun delete(ctx: Context, reciterId: String, surah: Int) {
        chapterFile(ctx, reciterId, surah).delete()
        chapterSourceFile(ctx, reciterId, surah).delete()
        chapterPart(ctx, reciterId, surah).delete()
        File(chapterFile(ctx, reciterId, surah).parentFile, "chapter_$surah.mp3.installing").delete()
        timingFile(ctx, reciterId, surah).delete()
        File(timingFile(ctx, reciterId, surah).parentFile, "$surah.json.tmp").delete()
        File(root(ctx), "$reciterId/$surah").deleteRecursively()
    }

    fun deleteReciter(ctx: Context, reciterId: String) {
        File(root(ctx), reciterId).deleteRecursively()
        File(ctx.filesDir, "timings/$reciterId").deleteRecursively()
    }
}
