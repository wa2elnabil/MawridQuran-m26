package com.mawrid.quran.data.audio

import android.content.Context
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

    fun ayahFile(ctx: Context, reciterId: String, surah: Int, ayah: Int) =
        File(root(ctx), "$reciterId/$surah/$ayah.mp3")

    fun localChapter(ctx: Context, reciterId: String, surah: Int): File? {
        val f = chapterFile(ctx, reciterId, surah)
        return if (f.exists() && f.length() > 50_000) f else null
    }

    fun localAyah(ctx: Context, reciterId: String, surah: Int, ayah: Int): File? {
        val f = ayahFile(ctx, reciterId, surah, ayah)
        return if (f.exists() && f.length() > 1024) f else null
    }

    fun ayahFilesComplete(ctx: Context, reciterId: String, surah: Int, ayahCount: Int): Boolean {
        for (a in 1..ayahCount) if (localAyah(ctx, reciterId, surah, a) == null) return false
        return true
    }

    fun status(ctx: Context, reciter: Reciter, surah: Int, ayahCount: Int): Status {
        val chapterDone = localChapter(ctx, reciter.id, surah) != null &&
            timingFile(ctx, reciter.id, surah).exists()
        if (chapterDone || ayahFilesComplete(ctx, reciter.id, surah, ayahCount)) return Status.DOWNLOADED
        val any = chapterPart(ctx, reciter.id, surah).exists() ||
            File(root(ctx), "${reciter.id}/$surah").listFiles()?.isNotEmpty() == true ||
            localChapter(ctx, reciter.id, surah) != null
        return if (any) Status.PARTIAL else Status.NONE
    }

    fun delete(ctx: Context, reciterId: String, surah: Int) {
        chapterFile(ctx, reciterId, surah).delete()
        chapterPart(ctx, reciterId, surah).delete()
        timingFile(ctx, reciterId, surah).delete()
        File(root(ctx), "$reciterId/$surah").deleteRecursively()
    }

    fun deleteReciter(ctx: Context, reciterId: String) {
        File(root(ctx), reciterId).deleteRecursively()
        File(ctx.filesDir, "timings/$reciterId").deleteRecursively()
    }
}
