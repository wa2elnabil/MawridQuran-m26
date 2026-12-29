package com.mawrid.quran.data.audio

import android.content.Context
import android.system.Os
import android.util.Log
import com.mawrid.quran.domain.model.Reciter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/**
 * Continuous-surah recordings with published ayah + word timings (Quran.com chapter recitations).
 *
 * Timing JSON is stored locally with the chapter download. Playback checks this cache first,
 * so a completed chapter package can play and WordSync can run without a network connection.
 */
class ChapterAudioRepository(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .build()

    private val prefs = context.getSharedPreferences("qc_reciters", Context.MODE_PRIVATE)

    /**
     * Use OkHttp's asynchronous call with coroutine cancellation wired directly
     * to Call.cancel(). A stopped/replaced playback request cannot leave a
     * blocking timing download running in the background.
     */
    private suspend fun get(url: String): String? =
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
                        runCatching { continuation.resume(null) }
                    }
                    if (!call.isCanceled()) {
                        Log.w(TAG, "GET failed " + url + ": " + error.message)
                    }
                }

                override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
                    val result = try {
                        response.use {
                            if (!it.isSuccessful) {
                                Log.w(TAG, "GET failed with HTTP " + it.code + ": " + url)
                                null
                            } else {
                                it.body?.string()
                            }
                        }
                    } catch (error: Exception) {
                        Log.w(TAG, "GET response read failed " + url, error)
                        null
                    }
                    if (continuation.isActive) {
                        runCatching { continuation.resume(result) }
                    }
                }
            })
        }

    /** Quran.com chapter-reciter id for [reciter], or null when unavailable. */
    suspend fun qcIdFor(reciter: Reciter): Int? = withContext(Dispatchers.IO) {
        if (reciter.qcKeywords.isEmpty()) return@withContext null
        // Version the cache so improved matching rules cannot reuse older heuristic IDs.
        val key = "map_v2_${reciter.id}"
        if (prefs.contains(key)) return@withContext prefs.getInt(key, -1).takeIf { it > 0 }
        val body = get("$API/resources/chapter_reciters?language=en") ?: return@withContext null
        try {
            val arr = JSONObject(body).getJSONArray("reciters")
            val candidates = Reciter.ALL.associate { candidate ->
                val ids = if (candidate.qcKeywords.isEmpty()) {
                    emptyList()
                } else {
                    buildList {
                        for (i in 0 until arr.length()) {
                            val item = arr.getJSONObject(i)
                            val style = item.optJSONObject("style")?.optString("name").orEmpty()
                            val text = (
                                item.optString("name") + " " + style + " " +
                                    item.optString("relative_path") + " " +
                                    item.optJSONObject("translated_name")?.optString("name").orEmpty()
                                ).lowercase()
                            if (matches(candidate, text)) {
                                val id = item.optInt("id", -1)
                                if (id > 0) add(id)
                            }
                        }
                    }.distinct()
                }
                candidate.id to ids
            }
            // Never silently map two app reciters to the same upstream recording.
            val ownershipCount = candidates.values.flatten().groupingBy { it }.eachCount()
            val editor = prefs.edit()
            for (candidate in Reciter.ALL) {
                val possible = candidates[candidate.id].orEmpty()
                val resolved = possible.singleOrNull()
                    ?.takeIf { ownershipCount[it] == 1 }
                    ?: -1
                if (possible.size > 1 || (possible.size == 1 && resolved == -1)) {
                    Log.w(TAG, "Ambiguous Quran.com reciter mapping for ${candidate.id}: $possible")
                }
                editor.putInt("map_v2_${candidate.id}", resolved)
            }
            editor.apply()
            prefs.getInt(key, -1).takeIf { it > 0 }
        } catch (error: Exception) {
            Log.w(TAG, "reciter list parse failed", error)
            null
        }
    }

    private fun matches(r: Reciter, text: String): Boolean {
        for (kw in r.qcKeywords) if (kw.split('|').none { text.contains(it) }) return false
        val muj = text.contains("mujawwad") || text.contains("mujawad")
        val mua = text.contains("muallim") || text.contains("moallim") || text.contains("mu'allim")
        return when (r.qcStyle) {
            "murattal" -> !muj && !mua
            "mujawwad" -> muj
            "muallim" -> mua
            else -> true
        }
    }

    /**
     * Returns only a structurally valid local timing package. A missing/corrupt cache is treated
     * as unavailable, allowing an online refresh instead of trusting a broken JSON file.
     */
    fun cachedTiming(reciterId: String, surah: Int): ChapterTiming? {
        val f = AudioStorage.timingFile(context, reciterId, surah)
        if (!f.isFile || f.length() <= 10L) return null
        return try {
            parseOwn(f.readText()).takeIf(::isValidTiming)
        } catch (error: Exception) {
            Log.w(TAG, "Cached timing is invalid for $reciterId/$surah", error)
            null
        }
    }

    /**
     * Timing from cache, else from the network (and atomically cached).
     * Cache reads and JSON parsing are disk/CPU work too, so keep the complete
     * path off the caller thread (AudioController calls this from Main).
     */
    suspend fun timing(reciter: Reciter, surah: Int): ChapterTiming? =
        withContext(Dispatchers.IO) {
            cachedTiming(reciter.id, surah)?.let { return@withContext it }
            val qc = qcIdFor(reciter) ?: return@withContext null
            val body = get("$API/chapter_recitations/$qc/$surah?segments=true")
                ?: return@withContext null
            val parsed = try {
                parseApi(body, surah)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "timing parse failed", error)
                null
            } ?: return@withContext null

            if (!isValidTiming(parsed)) return@withContext null

            // A cache-write failure must not discard valid timing data already
            // fetched for this playback session. The next request can retry
            // the cache write after another successful fetch.
            try {
                val file = AudioStorage.timingFile(context, reciter.id, surah)
                writeAtomically(file, toOwn(parsed))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "timing cache write failed; using in-memory timing", error)
            }

            parsed
        }

    private fun isValidTiming(timing: ChapterTiming): Boolean {
        if (!timing.audioUrl.startsWith("https://") && !timing.audioUrl.startsWith("http://")) return false
        if (timing.ayahs.isEmpty()) return false

        for (i in timing.ayahs.indices) {
            val ayah = timing.ayahs[i]
            if (ayah.ayah < 1 || ayah.fromMs < 0L || ayah.toMs <= ayah.fromMs) return false
            if (i > 0) {
                val previous = timing.ayahs[i - 1]
                if (ayah.ayah != previous.ayah + 1 || ayah.fromMs < previous.fromMs) return false
            }

            var previousWord = 0
            var previousStart = -1L
            for (word in ayah.words) {
                if (word.word <= previousWord || word.startMs < previousStart) return false
                if (word.startMs < ayah.fromMs - 50L || word.endMs <= word.startMs ||
                    word.endMs > ayah.toMs + 200L
                ) return false
                previousWord = word.word
                previousStart = word.startMs
            }
        }
        return true
    }

    private fun writeAtomically(target: File, content: String) {
        val parent = target.parentFile
            ?: throw IllegalStateException("Timing cache has no parent directory")
        check(parent.isDirectory || parent.mkdirs()) {
            "Could not create timing cache directory"
        }

        // Keep the temporary file on the same filesystem as the destination.
        // POSIX rename replaces an existing destination atomically; deleting
        // the old cache first could otherwise leave no usable cache if the
        // subsequent rename failed or the process was interrupted.
        val temp = File(parent, target.name + ".tmp")
        try {
            FileOutputStream(temp).use { output ->
                output.write(content.toByteArray(Charsets.UTF_8))
                output.fd.sync()
            }
            Os.rename(temp.absolutePath, target.absolutePath)
        } finally {
            temp.delete()
        }
    }

    // ---- parsing -------------------------------------------------------------------------------

    private fun parseApi(body: String, surah: Int): ChapterTiming? {
        val af = JSONObject(body).optJSONObject("audio_file") ?: return null
        var url = af.optString("audio_url")
        if (url.isBlank()) return null
        if (!url.startsWith("http")) url = "https://verses.quran.com/" + url.trimStart('/')
        val ts = af.optJSONArray("timestamps") ?: return null
        val list = ArrayList<AyahTiming>()
        for (i in 0 until ts.length()) {
            val o = ts.getJSONObject(i)
            val key = o.optString("verse_key")
            val parts = key.split(":")
            if (parts.size != 2 || parts[0].toIntOrNull() != surah) continue
            val ayah = parts[1].toIntOrNull() ?: continue
            val from = o.optLong("timestamp_from", -1)
            val to = o.optLong("timestamp_to", -1)
            if (from < 0 || to <= from) continue
            list.add(AyahTiming(ayah, from, to, parseSegments(o.optJSONArray("segments"), from, to)))
        }
        if (list.isEmpty()) return null
        list.sortBy { it.ayah }
        return ChapterTiming(url, list)
    }

    /**
     * Segments are [wordPosition, startMs, endMs]; some payloads carry a leading extra field
     * ([idx, wordPosition, startMs, endMs]). Anything non-monotonic or outside its ayah is rejected.
     */
    private fun parseSegments(arr: JSONArray?, from: Long, to: Long): List<WordSeg> {
        if (arr == null) return emptyList()
        val out = ArrayList<WordSeg>(arr.length())
        for (i in 0 until arr.length()) {
            val s = arr.optJSONArray(i) ?: continue
            val seg = when (s.length()) {
                3 -> WordSeg(s.optInt(0), s.optLong(1), s.optLong(2))
                4 -> WordSeg(s.optInt(1), s.optLong(2), s.optLong(3))
                else -> continue
            }
            if (seg.word < 1 || seg.endMs <= seg.startMs) continue
            out.add(seg)
        }
        if (out.isEmpty()) return out
        for (i in 1 until out.size) {
            if (out[i].startMs < out[i - 1].startMs || out[i].word <= out[i - 1].word) return emptyList()
        }
        // Segment times are file-absolute in chapter payloads; if they look ayah-relative, shift them.
        val absolute = out.first().startMs >= from - 50L && out.last().endMs <= to + 200L
        return if (absolute) out else {
            out.map { it.copy(startMs = it.startMs + from, endMs = it.endMs + from) }
                .takeIf { segments -> segments.last().endMs <= to + 200L } ?: emptyList()
        }
    }

    private fun toOwn(t: ChapterTiming): String {
        val o = JSONObject().put("u", t.audioUrl)
        val a = JSONArray()
        for (x in t.ayahs) {
            val w = JSONArray()
            for (s in x.words) w.put(JSONArray().put(s.word).put(s.startMs).put(s.endMs))
            a.put(JSONObject().put("a", x.ayah).put("f", x.fromMs).put("t", x.toMs).put("w", w))
        }
        return o.put("ayahs", a).toString()
    }

    private fun parseOwn(s: String): ChapterTiming {
        val o = JSONObject(s)
        val a = o.getJSONArray("ayahs")
        val list = ArrayList<AyahTiming>(a.length())
        for (i in 0 until a.length()) {
            val x = a.getJSONObject(i)
            val w = x.getJSONArray("w")
            val ws = ArrayList<WordSeg>(w.length())
            for (j in 0 until w.length()) {
                val q = w.getJSONArray(j)
                ws.add(WordSeg(q.getInt(0), q.getLong(1), q.getLong(2)))
            }
            list.add(AyahTiming(x.getInt("a"), x.getLong("f"), x.getLong("t"), ws))
        }
        return ChapterTiming(o.getString("u"), list)
    }

    companion object {
        private const val TAG = "ChapterAudioRepo"
        const val API = "https://api.quran.com/api/v4"
    }
}
