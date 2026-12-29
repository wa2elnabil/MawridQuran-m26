package com.mawrid.quran.data.mushaf

import android.system.Os
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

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

    private class InvalidRangeResponse : IOException()

    suspend fun download(root: File): File? =
        withContext(Dispatchers.IO) {
            val archive = File(root, "fonts.zip")
            if (
                archive.isFile &&
                archive.length() == EXPECTED_SIZE &&
                gitBlobSha1(archive) == EXPECTED_GIT_BLOB_SHA1
            ) {
                return@withContext archive
            }

            root.mkdirs()
            val temp = File(root, "fonts.zip.download")

            try {
                // A complete temporary file may have survived the final rename.
                if (temp.isFile && temp.length() == EXPECTED_SIZE) {
                    if (gitBlobSha1(temp) == EXPECTED_GIT_BLOB_SHA1) {
                        Os.rename(temp.absolutePath, archive.absolutePath)
                        return@withContext archive
                    }
                    temp.delete()
                } else if (temp.length() > EXPECTED_SIZE) {
                    temp.delete()
                }

                val offset = temp.length().coerceAtLeast(0L)
                try {
                    transferToTemp(temp, offset)
                } catch (invalidRange: InvalidRangeResponse) {
                    if (offset <= 0L) throw invalidRange

                    // The server's resume response did not describe the exact
                    // remainder of the pinned immutable archive. Restart once.
                    temp.delete()
                    transferToTemp(temp, 0L)
                }

                coroutineContext.ensureActive()

                if (temp.length() != EXPECTED_SIZE) {
                    throw IOException(
                        "QPC font archive is incomplete: ${temp.length()}/$EXPECTED_SIZE bytes"
                    )
                }

                if (gitBlobSha1(temp) != EXPECTED_GIT_BLOB_SHA1) {
                    temp.delete()
                    throw IOException("QPC font archive integrity check failed")
                }

                // Both files are in the same directory. POSIX rename replaces
                // the old archive atomically after the new file is verified.
                Os.rename(temp.absolutePath, archive.absolutePath)
                archive
            } catch (cancelled: CancellationException) {
                // Keep the partial file so the next attempt can resume it.
                throw cancelled
            } catch (error: Exception) {
                // Preserve a partial transfer after transient network failures.
                Log.e(TAG, "Could not obtain verified QPC font archive", error)
                null
            }
        }

    private suspend fun transferToTemp(
        temp: File,
        offset: Long
    ) {
        val request = Request.Builder()
            .url(URL)
            .header("Accept", "application/octet-stream")
            .apply {
                if (offset > 0L) {
                    header("Range", "bytes=$offset-")
                }
            }
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body
                ?: throw IOException("QPC font download returned an empty body")

            val append: Boolean
            val expectedResponseBytes: Long

            when (response.code) {
                200 -> {
                    // A server may ignore Range. Never append a full response
                    // to an existing partial archive.
                    append = false
                    expectedResponseBytes = EXPECTED_SIZE
                }

                206 -> {
                    if (offset <= 0L) throw InvalidRangeResponse()

                    val range = response.header("Content-Range")
                        ?: throw InvalidRangeResponse()
                    val match = Regex(
                        "^bytes (\\d+)-(\\d+)/(\\d+)$"
                    ).matchEntire(range) ?: throw InvalidRangeResponse()

                    val start = match.groupValues[1].toLongOrNull()
                        ?: throw InvalidRangeResponse()
                    val end = match.groupValues[2].toLongOrNull()
                        ?: throw InvalidRangeResponse()
                    val total = match.groupValues[3].toLongOrNull()
                        ?: throw InvalidRangeResponse()

                    if (
                        start != offset ||
                        end != EXPECTED_SIZE - 1L ||
                        total != EXPECTED_SIZE
                    ) {
                        throw InvalidRangeResponse()
                    }

                    val expected = EXPECTED_SIZE - offset
                    val contentLength = body.contentLength()
                    if (contentLength >= 0L && contentLength != expected) {
                        throw InvalidRangeResponse()
                    }

                    append = true
                    expectedResponseBytes = expected
                }

                416 -> throw InvalidRangeResponse()

                else -> throw IOException(
                    "QPC font download failed: HTTP ${response.code}"
                )
            }

            var responseWritten = 0L

            FileOutputStream(temp, append).use { output ->
                body.byteStream().use { input ->
                    val buffer = ByteArray(64 * 1024)

                    while (true) {
                        coroutineContext.ensureActive()

                        val count = input.read(buffer)
                        if (count < 0) break

                        responseWritten += count
                        if (responseWritten > expectedResponseBytes) {
                            temp.delete()
                            throw IOException(
                                "QPC font response exceeds expected size"
                            )
                        }

                        output.write(buffer, 0, count)
                    }
                }

                output.fd.sync()
            }

            if (responseWritten != expectedResponseBytes) {
                throw IOException(
                    "QPC font response is incomplete: $responseWritten/$expectedResponseBytes bytes"
                )
            }
        }
    }

    private suspend fun gitBlobSha1(file: File): String? = try {
        val digest = MessageDigest.getInstance("SHA-1")
        digest.update(gitHeader(file.length()))

        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                coroutineContext.ensureActive()
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }

        digest.digest().toHex()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }

    private fun gitHeader(size: Long): ByteArray =
        ("blob " + size + String(charArrayOf('\u0000'))).toByteArray(Charsets.UTF_8)

    private fun ByteArray.toHex(): String =
        joinToString("") { "%02x".format(it.toInt() and 0xff) }
}
