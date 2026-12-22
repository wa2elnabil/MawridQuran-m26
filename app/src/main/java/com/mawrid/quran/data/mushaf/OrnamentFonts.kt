package com.mawrid.quran.data.mushaf

/**
 * QCF4_QBSML: surah-header and basmala ornament glyphs (not mushaf body text).
 */


import android.content.Context
import android.graphics.Typeface
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * QCF4 **QBSML** ornament font (QUL / Madinah 1441 stack):
 * - Surah name headers (PUA Style A: U+F100 … U+F171 for surahs 1–114)
 * - Basmala parts and opening ornaments (U+FAD0 …)
 *
 * One small TTF shared by every page — not the per-page body fonts.
 * Source: https://github.com/MohamadHajjRabee/quran-qcf4 (fonts/QCF4_QBSML.ttf)
 */
class OrnamentFonts(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val mutex = Mutex()
    @Volatile private var typeface: Typeface? = null

    private fun file(): File = File(context.filesDir, "madinah/ornaments/QCF4_QBSML.ttf")

    fun isReady(): Boolean = file().length() > 10_000

    fun typefaceOrNull(): Typeface? {
        typeface?.let { return it }
        val f = file()
        if (f.length() <= 10_000) return null
        return try {
            Typeface.createFromFile(f).also { typeface = it }
        } catch (t: Throwable) {
            Log.w(TAG, "load QBSML: ${t.message}")
            null
        }
    }

    /** Style A surah header: one PUA code point for surah 1…114. */
    fun surahHeaderGlyph(surahId: Int): String {
        if (surahId !in 1..114) return ""
        val cp = 0xF100 + (surahId - 1)
        return String(Character.toChars(cp))
    }

    /**
     * Calligraphic basmala as four QBSML opening-matter glyphs
     * (بسم + الله + الرحمن + الرحيم).
     */
    fun basmalaGlyphs(): String = buildString {
        appendCodePoint(0xFAD0)
        appendCodePoint(0xFAD1)
        appendCodePoint(0xFAD2)
        appendCodePoint(0xFAD3)
    }

    suspend fun ensure(): Typeface? = withContext(Dispatchers.IO) {
        mutex.withLock {
            typefaceOrNull()?.let { return@withContext it }
            if (!isReady()) {
                if (!download()) return@withContext null
            }
            typefaceOrNull()
        }
    }

    private fun download(): Boolean {
        return try {
            val req = Request.Builder().url(DEFAULT_URL).build()
            client.newCall(req).execute().use { r ->
                if (!r.isSuccessful) return false
                val bytes = r.body?.bytes() ?: return false
                if (bytes.size < 10_000) return false
                val f = file()
                f.parentFile?.mkdirs()
                val tmp = File(f.parentFile, f.name + ".tmp")
                tmp.writeBytes(bytes)
                if (!tmp.renameTo(f)) {
                    f.writeBytes(bytes)
                    tmp.delete()
                }
                true
            }
        } catch (t: Throwable) {
            Log.w(TAG, "download QBSML: ${t.message}")
            false
        }
    }

    companion object {
        private const val TAG = "OrnamentFonts"
        /** QCF4 header/basmala/ornament font (Madinah 1441 family). */
        const val DEFAULT_URL =
            "https://raw.githubusercontent.com/MohamadHajjRabee/quran-qcf4/main/fonts/QCF4_QBSML.ttf"
    }
}
