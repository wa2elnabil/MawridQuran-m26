package com.mawrid.quran.util

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.zip.Inflater

/** Android can only load TTF/OTF; the page fonts are published as WOFF (zlib-compressed sfnt). */
object WoffConverter {

    /** Returns a TTF/OTF byte array, or null for WOFF2 / unknown data. Plain TTF/OTF passes through. */
    fun toSfnt(b: ByteArray): ByteArray? {
        if (b.size < 12) return null
        val sig = String(b, 0, 4, Charsets.ISO_8859_1)
        if (sig == "wOF2") return null
        if (sig != "wOFF") return if (b[0].toInt() == 0 && b[1].toInt() == 1 || sig == "OTTO" || sig == "true") b else null

        val bb = ByteBuffer.wrap(b) // big endian
        val flavor = bb.getInt(4)
        val n = bb.getShort(12).toInt() and 0xFFFF
        class T(val tag: String, val off: Int, val comp: Int, val orig: Int, val sum: Int)
        val tables = (0 until n).map { i ->
            val p = 44 + 20 * i
            T(String(b, p, 4, Charsets.ISO_8859_1), bb.getInt(p + 4), bb.getInt(p + 8), bb.getInt(p + 12), bb.getInt(p + 16))
        }.sortedBy { it.tag }

        var pow = 1
        var log = 0
        while (pow * 2 <= n) { pow *= 2; log++ }
        val searchRange = pow * 16

        val out = ByteArrayOutputStream(b.size * 3)
        fun u16(v: Int) { out.write(v ushr 8); out.write(v and 0xFF) }
        fun u32(v: Int) { u16(v ushr 16); u16(v and 0xFFFF) }
        u32(flavor); u16(n); u16(searchRange); u16(log); u16(n * 16 - searchRange)

        val datas = tables.map { t ->
            if (t.comp < t.orig) {
                val inf = Inflater()
                inf.setInput(b, t.off, t.comp)
                val buf = ByteArray(t.orig)
                var got = 0
                while (got < t.orig) {
                    val r = inf.inflate(buf, got, t.orig - got)
                    if (r == 0 && (inf.finished() || inf.needsInput())) break
                    got += r
                }
                inf.end()
                if (got != t.orig) return null
                buf
            } else b.copyOfRange(t.off, t.off + t.orig)
        }
        var off = 12 + 16 * n
        tables.forEachIndexed { i, t ->
            out.write(t.tag.toByteArray(Charsets.ISO_8859_1))
            u32(t.sum); u32(off); u32(t.orig)
            off += (datas[i].size + 3) and 3.inv()
        }
        datas.forEach { d ->
            out.write(d)
            repeat(((d.size + 3) and 3.inv()) - d.size) { out.write(0) }
        }
        return out.toByteArray()
    }
}
