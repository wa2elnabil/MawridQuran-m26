
package com.mawrid.quran.data.resources

import com.mawrid.quran.domain.model.ContentResource
import com.mawrid.quran.domain.model.ContentResourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

/**
 * Reads the public static catalogues of Quran translations and tafsirs.
 *
 * Only editions in the 20 supported languages are exposed to the app.
 * Existing translation IDs and tafsir slugs remain unchanged.
 */
object StaticContentCatalog {

    private const val TRANSLATION_INDEX_URL =
        "https://quran-json.risanb.com/translations/index.json"

    /** Stable edition key for the official King Fahd Complex dataset. */
    const val KING_FAHD_MUYASSAR_ID = "king-fahd-muyassar-v3"
    const val KING_FAHD_MUYASSAR_URL =
        "https://qurancomplex.gov.sa/files/simplified-tafsir-data-3.0.zip"

    internal const val TAFSIR_API_VERSION = "v1.4.0"

    private const val TAFSIR_INDEX_URL =
        "https://cdn.jsdelivr.net/gh/spa5k/tafsir_api@$TAFSIR_API_VERSION/data/editions.json"

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .build()

    /**
     * Canonical language names and common catalogue aliases.
     *
     * The keys are normalized to lowercase ASCII where possible.
     * Matching is deliberately based on language, not edition title.
     */
    private val supportedLanguageAliases = mapOf(
        "arabic" to "Arabic",
        "العربية" to "Arabic",

        "bengali" to "Bengali",
        "bangla" to "Bengali",
        "বাংলা" to "Bengali",

        "chinese" to "Chinese",
        "中文" to "Chinese",
        "mandarin" to "Chinese",
        "simplified chinese" to "Chinese",
        "traditional chinese" to "Chinese",

        "english" to "English",

        "french" to "French",
        "français" to "French",

        "german" to "German",
        "deutsch" to "German",

        "hausa" to "Hausa",

        "hindi" to "Hindi",
        "हिन्दी" to "Hindi",
        "हिंदी" to "Hindi",

        "indonesian" to "Indonesian",
        "bahasa indonesia" to "Indonesian",

        "japanese" to "Japanese",
        "日本語" to "Japanese",

        "marathi" to "Marathi",
        "मराठी" to "Marathi",

        "persian" to "Persian",
        "farsi" to "Persian",
        "فارسی" to "Persian",

        "portuguese" to "Portuguese",
        "português" to "Portuguese",

        "russian" to "Russian",
        "русский" to "Russian",

        "spanish" to "Spanish",
        "español" to "Spanish",

        "tamil" to "Tamil",
        "தமிழ்" to "Tamil",

        "telugu" to "Telugu",
        "తెలుగు" to "Telugu",

        "turkish" to "Turkish",
        "türkçe" to "Turkish",

        "urdu" to "Urdu",
        "اردو" to "Urdu",

        "vietnamese" to "Vietnamese",
        "tiếng việt" to "Vietnamese"
    )

    private val supportedLanguageOrder = listOf(
        "Arabic",
        "Bengali",
        "Chinese",
        "English",
        "French",
        "German",
        "Hausa",
        "Hindi",
        "Indonesian",
        "Japanese",
        "Marathi",
        "Persian",
        "Portuguese",
        "Russian",
        "Spanish",
        "Tamil",
        "Telugu",
        "Turkish",
        "Urdu",
        "Vietnamese"
    )

    @Volatile
    private var cachedTranslations: List<ContentResource>? = null

    @Volatile
    private var cachedTafsirs: List<ContentResource>? = null

    /**
     * Returns the canonical supported language name, or null when
     * the catalogue language is outside the supported 20-language list.
     */
    fun supportedLanguageName(language: String): String? {
        val normalized = language
            .trim()
            .lowercase(Locale.ROOT)
            .replace('_', ' ')
            .replace('-', ' ')
            .replace(Regex("\\s+"), " ")

        supportedLanguageAliases[normalized]?.let {
            return it
        }

        // Handle labels such as "English (US)" or "Chinese - Simplified".
        val prefix = normalized
            .substringBefore('(')
            .substringBefore(" - ")
            .trim()

        return supportedLanguageAliases[prefix]
    }

    /**
     * Returns the supported languages in the requested display order.
     */
    fun supportedLanguages(): List<String> = supportedLanguageOrder

    private suspend fun getJson(url: String): String =
        withContext(Dispatchers.IO) {
            coroutineContext.ensureActive()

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

                val body = response.body?.string()
                    ?.takeIf { it.isNotBlank() }
                    ?: throw IOException("Empty catalogue response")

                coroutineContext.ensureActive()
                body
            }
        }

    /**
     * Returns translations in the supported languages only.
     *
     * Generated numeric IDs remain stable for each edition slug.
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

            val rawLanguage = item.optString("language")
                .ifBlank { item.optString("language_name") }
                .ifBlank { item.optString("code") }
                .ifBlank { "Unknown" }

            val canonicalLanguage =
                supportedLanguageName(rawLanguage) ?: continue

            val name = item.optString("edition")
                .ifBlank { item.optString("name") }
                .ifBlank { slug }

            val author = item.optString("author")
                .takeIf { it.isNotBlank() }

            val source = item.optString("source")
                .takeIf { it.isNotBlank() }

            val licenseRaw = item.optString("license")
                .takeIf { it.isNotBlank() }

            parsed.add(
                TranslationEdition(
                    slug = slug,
                    name = name,
                    language = canonicalLanguage,
                    author = author,
                    source = source,
                    license = licenseRaw
                )
            )
        }

        if (parsed.isEmpty()) {
            throw IOException(
                "No translations found in the 20 supported languages"
            )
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
                    licenseStatus = "unverified",
                    attribution = buildAttribution(
                        edition.author,
                        edition.source
                    )
                )
            }
            .sortedWith(
                compareBy<ContentResource>(
                    {
                        supportedLanguageOrder.indexOf(it.language)
                            .let { index ->
                                if (index < 0) Int.MAX_VALUE else index
                            }
                    },
                    { it.name.lowercase(Locale.ROOT) }
                )
            )
    }

    /**
     * Tafsir editions in the supported languages.
     * Lookups keep the edition slug; they are not numeric translation ids.
     */
    suspend fun tafsirs(): List<ContentResource> {
        cachedTafsirs?.let { return it }
        val loaded = loadTafsirs()
        cachedTafsirs = loaded
        return loaded
    }

    private suspend fun loadTafsirs(): List<ContentResource> {
        val root = JSONArray(getJson(TAFSIR_INDEX_URL))
        val result = ArrayList<ContentResource>()
        for (i in 0 until root.length()) {
            val item = root.optJSONObject(i) ?: continue
            val slug = item.optString("slug").trim()
            if (slug.isBlank()) continue
            val rawLanguage = item.optString("language_name")
                .ifBlank { item.optString("language") }
                .ifBlank { "Unknown" }
            val canonicalLanguage = supportedLanguageName(rawLanguage) ?: continue
            val name = item.optString("name").ifBlank { slug }
            val author = item.optString("author_name").takeIf { it.isNotBlank() }
            val source = item.optString("source").takeIf { it.isNotBlank() }
            result.add(
                ContentResource(
                    id = slug,
                    localId = stableTafsirLocalId(slug),
                    type = ContentResourceType.TAFSIR,
                    name = name,
                    language = canonicalLanguage,
                    author = author,
                    sourceName = source,
                    sourceUrl = tafsirSourceUrl(slug),
                    license = item.optString("license").takeIf { it.isNotBlank() },
                    licenseStatus = "unverified",
                    attribution = buildAttribution(author, source)
                )
            )
        }
        if (result.isEmpty()) {
            throw IOException("No tafsir editions found in the supported languages")
        }
        // Prioritize five complementary Arabic references in the selector.
        val preferredArabic = listOf(
            "ar-tafsir-muyassar",
            "ar-tafseer-al-saddi",
            "ar-tafsir-ibn-kathir",
            "ar-tafseer-al-qurtubi",
            "ar-tafsir-al-tabari"
        )
        // Official King Fahd resource uses a ZIP/CSV schema, not the JSON API.
        result.add(
            ContentResource(
                id = KING_FAHD_MUYASSAR_ID,
                localId = stableTafsirLocalId(KING_FAHD_MUYASSAR_ID),
                type = ContentResourceType.TAFSIR,
                name = "التفسير الميسر (مجمع الملك فهد)",
                language = "Arabic",
                author = "King Fahd Complex for the Printing of the Holy Quran",
                sourceName = "King Fahd Complex Developer Platform",
                sourceUrl = KING_FAHD_MUYASSAR_URL,
                license = null,
                licenseStatus = "unverified",
                attribution = "King Fahd Complex for the Printing of the Holy Quran"
            )
        )

        return result.distinctBy { it.id }.sortedWith(
            compareBy<ContentResource>(
                {
                    if (it.language == "Arabic") {
                        preferredArabic.indexOf(it.id).let { index ->
                            if (index < 0) Int.MAX_VALUE else index
                        }
                    } else Int.MAX_VALUE
                },
                {
                    supportedLanguageOrder.indexOf(it.language).let { index ->
                        if (index < 0) Int.MAX_VALUE else index
                    }
                },
                { it.name.lowercase(Locale.ROOT) }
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
        return tafsirs().firstOrNull { it.tafsirId == normalized }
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
        "https://github.com/spa5k/tafsir_api/tree/v1.4.0/tafsir/$slug"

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
