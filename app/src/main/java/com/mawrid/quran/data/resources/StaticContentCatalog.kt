package com.mawrid.quran.data.resources

import com.mawrid.quran.domain.model.ContentResource
import com.mawrid.quran.domain.model.ContentResourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Reads the public static catalogues of Quran translations and tafsirs.
 *
 * Translation IDs are generated locally from edition slugs. They are stable
 * across installations and do not depend on Quran.com resource IDs.
 *
 * Tafsir IDs are the original edition slugs.
 */
object StaticContentCatalog {

    private const val TRANSLATION_INDEX_URL =
        "https://quran-json.risanb.com/translations/index.json"

    private const val TAFSIR_INDEX_URL =
        "https://cdn.jsdelivr.net/gh/spa5k/tafsir_api@v1.2.3/tafsir/editions.json"

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var cachedTranslations: List<ContentResource>? = null

    @Volatile
    private var cachedTafsirs: List<ContentResource>? = null

    private suspend fun getJson(url: String): String =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException(
                        "Catalogue request failed: HTTP ${response.code}"
                    )
                }

                response.body?.string()
                    ?.takeIf { it.isNotBlank() }
                    ?: throw IOException("Empty catalogue response")
            }
        }

    /**
     * Returns all available translations.
     *
     * The generated numeric IDs are used by the existing Room translation
     * table, which stores translation IDs as Int.
     */
    suspend fun translations(): List<ContentResource> {
        cachedTranslations?.let { return it }

        return synchronized(this) {
            cachedTranslations
        } ?: loadTranslations().also { loaded ->
            synchronized(this) {
                if (cachedTranslations == null) {
                    cachedTranslations = loaded
                }
            }
        }
    }

    private suspend fun loadTranslations(): List<ContentResource> {
        val root = JSONObject(getJson(TRANSLATION_INDEX_URL))
        val editions = root.optJSONArray("editions")
            ?: throw IOException(
                "Translation catalogue does not contain an editions array"
            )

        val parsed = ArrayList<TranslationEdition>()

        for (i in 0 until editions.length()) {
            val item = editions.optJSONObject(i) ?: continue

            val path = item.optString("path")
                .trim()
                .trim('/')

            val slug = path.substringAfterLast('/')
                .trim()

            if (slug.isBlank()) continue

            val name = item.optString("edition")
                .ifBlank { item.optString("name") }
                .ifBlank { slug }

            val language = item.optString("language")
                .ifBlank { item.optString("language_name") }
                .ifBlank { item.optString("code") }
                .ifBlank { "Unknown" }

            val author = item.optString("author")
                .takeIf { it.isNotBlank() }

            val source = item.optString("source")
                .takeIf { it.isNotBlank() }

            val license = item.optString("license")
                .takeIf { it.isNotBlank() }

            parsed.add(
                TranslationEdition(
                    slug = slug,
                    name = name,
                    language = language,
                    author = author,
                    source = source,
                    license = license
                )
            )
        }

        if (parsed.isEmpty()) {
            throw IOException("No usable translations found")
        }

        /*
         * Sort before assigning IDs. This makes collision resolution
         * deterministic for a given catalogue.
         */
        val usedIds = mutableSetOf(
            0,
            20,  // Existing Saheeh preference ID.
            131  // Existing Clear Quran preference ID.
        )

        return parsed
            .distinctBy { it.slug }
            .sortedBy { it.slug }
            .map { edition ->
                val localId = stableTranslationId(
                    edition.slug,
                    usedIds
                )

                usedIds.add(localId)

                ContentResource(
                    id = edition.slug,
                    localId = localId,
                    type = ContentResourceType.TRANSLATION,
                    name = edition.name,
                    language = edition.language,
                    author = edition.author,
                    sourceName = edition.source,
                    sourceUrl = translationSourceUrl(edition.slug),
                    license = edition.license,
                    attribution = buildAttribution(
                        edition.author,
                        edition.source
                    )
                )
            }
            .sortedWith(
                compareBy<ContentResource>(
                    { it.language.lowercase() },
                    { it.name.lowercase() }
                )
            )
    }

    /**
     * Returns all tafsir editions available in the static catalogue.
     *
     * A catalogue entry does not prove that the underlying tafsir text
     * is licensed for redistribution. Unknown licensing remains unknown.
     */
    suspend fun tafsirs(): List<ContentResource> {
        cachedTafsirs?.let { return it }

        return synchronized(this) {
            cachedTafsirs
        } ?: loadTafsirs().also { loaded ->
            synchronized(this) {
                if (cachedTafsirs == null) {
                    cachedTafsirs = loaded
                }
            }
        }
    }

    private suspend fun loadTafsirs(): List<ContentResource> {
        val root = JSONArray(getJson(TAFSIR_INDEX_URL))
        val result = ArrayList<ContentResource>()

        for (i in 0 until root.length()) {
            val item = root.optJSONObject(i) ?: continue

            val slug = item.optString("slug").trim()
            if (slug.isBlank()) continue

            val name = item.optString("name")
                .ifBlank { slug }

            val author = item.optString("author_name")
                .takeIf { it.isNotBlank() }

            val language = item.optString("language_name")
                .ifBlank { item.optString("language") }
                .ifBlank { "Unknown" }

            val source = item.optString("source")
                .takeIf { it.isNotBlank() }

            result.add(
                ContentResource(
                    id = slug,
                    localId = stableTafsirLocalId(slug),
                    type = ContentResourceType.TAFSIR,
                    name = name,
                    language = language,
                    author = author,
                    sourceName = source,
                    sourceUrl = tafsirSourceUrl(slug),
                    license = null,
                    attribution = buildAttribution(author, source)
                )
            )
        }

        if (result.isEmpty()) {
            throw IOException("No usable tafsir editions found")
        }

        return result
            .distinctBy { it.id }
            .sortedWith(
                compareBy<ContentResource>(
                    { it.language.lowercase() },
                    { it.name.lowercase() }
                )
            )
    }

    /**
     * Finds a translation using the numeric ID stored in Room/preferences.
     */
    suspend fun translationByLocalId(
        localId: Int
    ): ContentResource? {
        if (localId <= 0) return null

        return translations().firstOrNull {
            it.translationId == localId
        }
    }

    /**
     * Finds a tafsir using its edition slug.
     */
    suspend fun tafsirBySlug(
        slug: String
    ): ContentResource? {
        val normalized = slug.trim()
        if (normalized.isBlank()) return null

        return tafsirs().firstOrNull {
            it.tafsirId == normalized
        }
    }

    private fun stableTranslationId(
        slug: String,
        alreadyUsed: Set<Int>
    ): Int {
        /*
         * String.hashCode() is deterministic on the JVM.
         * Keep the result positive and reserve the two legacy IDs.
         */
        var candidate = slug.hashCode() and 0x7fffffff

        if (candidate == 0) {
            candidate = 1
        }

        while (candidate in alreadyUsed || candidate <= 0) {
            candidate = if (candidate == Int.MAX_VALUE) {
                1
            } else {
                candidate + 1
            }
        }

        return candidate
    }

    /**
     * Tafsir local IDs are required by ContentResource but tafsir database
     * lookups continue to use the original string slug.
     */
    private fun stableTafsirLocalId(slug: String): Int {
        var candidate = slug.hashCode() and 0x7fffffff
        if (candidate == 0) candidate = 1
        return candidate
    }

    private fun translationSourceUrl(slug: String): String =
        "https://github.com/risan/quran-json/tree/main/translations/$slug"

    private fun tafsirSourceUrl(slug: String): String =
        "https://github.com/spa5k/tafsir_api/tree/v1.2.3/tafsir/$slug"

    private fun buildAttribution(
        author: String?,
        source: String?
    ): String? {
        val parts = listOfNotNull(
            author?.takeIf { it.isNotBlank() },
            source?.takeIf { it.isNotBlank() }
        ).distinct()

        return parts
            .takeIf { it.isNotEmpty() }
            ?.joinToString(" · ")
    }

    private data class TranslationEdition(
        val slug: String,
        val name: String,
        val language: String,
        val author: String?,
        val source: String?,
        val license: String?
    )
}