package com.mawrid.quran.data.audio

import android.content.Context
import android.util.Log
import com.mawrid.quran.domain.model.Reciter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Continuous-surah recordings with published ayah + word timings (Quran.com chapter recitations).
 *
 * Reciter resolution: the Quran.com reciter list is fetched once and each local [Reciter] is matched by
 * name and style. The result is cached; if a reciter cannot be matched (or the list was never reachable)
 * the app uses the per-ayah EveryAyah files for that reciter instead, so the wrong voice never plays.
 */
class ChapterAudioRepository(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .build()

    private val prefs = context.getSharedPreferences("qc_reciters", Context.MODE_PRIVATE)

    private fun get(url: String): String? = try {
        client.newCall(Request.Builder().url(url).header("Accept", "application/json").build()).execute().use { r ->
            if (r.isSuccessful) r.body?.string() else null
        }
    } catch (t: Throwable) {
        Log.w(TAG, "GET failed $url: ${t.message}")
        null
    }

    /** Quran.com chapter-reciter id for [reciter], or null when unavailable. */
    suspend fun qcIdFor(reciter: Reciter): Int? = withContext(Dispatchers.IO) {
        if (reciter.qcKeywords.isEmpty()) return@withContext null
        val key = "map_${reciter.id}"
        if (prefs.contains(key)) return@withContext prefs.getInt(key, -1).takeIf { it > 0 }
        val body = get("$API/resources/chapter_reciters?language=en") ?: return@withContext null
        try {
            val arr = JSONObject(body).getJSONArray("reciters")
            val e = prefs.edit()
            for (r in Reciter.ALL) {
                if (r.qcKeywords.isEmpty()) { e.putInt("map_${r.id}", -1); continue }
                var found = -1
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val style = o.optJSONObject("style")?.optString("name").orEmpty()
                    val text = (o.optString("name") + " " + style + " " + o.optString("relative_path") + " " +
                        o.optJSONObject("translated_name")?.optString("name").orEmpty()).lowercase()
                    if (matches(r, text)) { found = o.getInt("id"); break }
                }
                e.putInt("map_${r.id}", found)
            }
            e.apply()
            prefs.getInt(key, -1).takeIf { it > 0 }
        } catch (t: Throwable) {
            Log.w(TAG, "reciter list parse failed", t)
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

    fun cachedTiming(reciterId: String, surah: Int): ChapterTiming? {
        val f = AudioStorage.timingFile(context, reciterId, surah)
        if (!f.exists()) return null
        return try { parseOwn(f.readText()) } catch (t: Throwable) { null }
    }

    /** Timing from cache, else from the network (and cached). Null = not available for this reciter/surah. */
    suspend fun timing(reciter: Reciter, surah: Int): ChapterTiming? {
        cachedTiming(reciter.id, surah)?.let { return it }
        val qc = qcIdFor(reciter) ?: return null
        return withContext(Dispatchers.IO) {
            val body = get("$API/chapter_recitations/$qc/$surah?segments=true") ?: return@withContext null
            try {
                val t = parseApi(body, surah) ?: return@withContext null
                val f = AudioStorage.timingFile(context, reciter.id, surah)
                f.parentFile?.mkdirs()
                f.writeText(toOwn(t))
                t
            } catch (t: Throwable) {
                Log.w(TAG, "timing parse failed", t)
                null
            }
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
     * ([idx, wordPosition, startMs, endMs]). Anything that is not monotonic or outside the ayah is
     * discarded so a bad payload can never produce wrong highlights.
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
        for (i in 1 until out.size) if (out[i].startMs < out[i - 1].startMs || out[i].word <= out[i - 1].word) return emptyList()
        // Segment times are file-absolute in chapter payloads; if they look ayah-relative, shift them.
        val absolute = out.first().startMs >= from - 50 && out.last().endMs <= to + 200
        return if (absolute) out else out.map { it.copy(startMs = it.startMs + from, endMs = it.endMs + from) }
            .takeIf { l -> l.last().endMs <= to + 200 } ?: emptyList()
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
