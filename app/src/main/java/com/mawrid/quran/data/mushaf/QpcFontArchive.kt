package com.mawrid.quran.data.mushaf

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/** Downloads the immutable QPC V4 font archive and verifies its Git blob ID before extraction. */
internal object QpcFontArchive {
    private const val TAG = "QpcFontArchive"
    private const val URL =
        "https://raw.githubusercontent.com/wa2elnabil/MawridQuran-m26/51a2c85d9b6227eed22f31b2a2291d0f4272dee3/app/src/main/assets/qpc/v4/fonts.zip"
    private const val EXPECTED_SIZE = 68638492L
    private const val EXPECTED_GIT_BLOB_SHA1 = "74989bff43666b808d6378b8f2e64e40583bff02"

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.MINUTES)
        .build()

    suspend fun download(context: Context, root: File): File? =
        withContext(Dispatchers.IO) {
            val archive = File(root, "fonts.zip")
            if (archive.isFile && archive.length() == EXPECTED_SIZE &&
                gitBlobSha1(archive) == EXPECTED_GIT_BLOB_SHA1
            ) return@withContext archive

            archive.delete()
            root.mkdirs()
            val temp = File(root, "fonts.zip.download")
            temp.delete()
            try {
                val request = Request.Builder()
                    .url(URL)
                    .header("Accept", "application/octet-stream")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("QPC font download failed: HTTP " + response.code)
                    }
                    val body = response.body
                        ?: throw IOException("QPC font download returned an empty body")
                    val digest = MessageDigest.getInstance("SHA-1")
                    digest.update(gitHeader(EXPECTED_SIZE))
                    var written = 0L

                    body.byteStream().use { input ->
                        temp.outputStream().buffered().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                written += count
                                if (written > EXPECTED_SIZE) {
                                    throw IOException("QPC font archive exceeds expected size")
                                }
                                digest.update(buffer, 0, count)
                                output.write(buffer, 0, count)
                            }
                        }
                    }

                    val actual = digest.digest().toHex()
                    if (written != EXPECTED_SIZE || actual != EXPECTED_GIT_BLOB_SHA1) {
                        throw IOException("QPC font archive integrity check failed")
                    }
                }

                if (!temp.renameTo(archive)) {
                    throw IOException("Could not atomically install verified QPC font archive")
                }
                archive
            } catch (cancelled: CancellationException) {
                temp.delete()
                throw cancelled
            } catch (error: Exception) {
                temp.delete()
                Log.e(TAG, "Could not obtain verified QPC font archive", error)
                null
            }
        }

    private fun gitBlobSha1(file: File): String? = try {
        val digest = MessageDigest.getInstance("SHA-1")
        digest.update(gitHeader(file.length()))
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        digest.digest().toHex()
    } catch (_: Exception) {
        null
    }

    private fun gitHeader(size: Long): ByteArray =
        ("blob " + size + String(charArrayOf(0))).toByteArray(Charsets.UTF_8)

    private fun ByteArray.toHex(): String =
        joinToString("") { "%02x".format(it) }
}
