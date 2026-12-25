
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
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Reads the public static catalogues of Quran translations and tafsirs.
 *
 * Only editions in the 20 supported languages are exposed to the app.
 * Existing translation IDs and tafsir slugs remain unchanged.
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

    /**
     * Canonical language names and common catalogue aliases.
     *
     * The keys are normalized to lowercase ASCII where possible.
     * Matching is deliberately based on language, not edition title.
     */
    private val supportedLanguageAliases = mapOf(
        "arabic" to "Arabic",
        "العربية" to "Arabic",
        "ara" to "Arabic",

        "indonesian" to "Indonesian",
        "bahasa indonesia" to "Indonesian",
        "id" to "Indonesian",
        "ind" to "Indonesian",

        "urdu" to "Urdu",
        "اردو" to "Urdu",
        "urd" to "Urdu",

        "bengali" to "Bengali",
        "bangla" to "Bengali",
        "বাংলা" to "Bengali",
        "ben" to "Bengali",

        "english" to "English",
        "en" to "English",
        "eng" to "English",

        "hindi" to "Hindi",
        "हिन्दी" to "Hindi",
        "हिंदी" to "Hindi",
        "hin" to "Hindi",

        "turkish" to "Turkish",
        "türkçe" to "Turkish",
        "turkce" to "Turkish",
        "tr" to "Turkish",
        "tur" to "Turkish",

        "western punjabi" to "Western Punjabi",
        "punjabi" to "Western Punjabi",
        "panjabi" to "Western Punjabi",
        "lahnda" to "Western Punjabi",
        "پنجابی" to "Western Punjabi",
        "pnb" to "Western Punjabi",

        "persian" to "Persian",
        "farsi" to "Persian",
        "فارسی" to "Persian",
        "fa" to "Persian",
        "fas" to "Persian",
        "per" to "Persian",

        "hausa" to "Hausa",
        "ha" to "Hausa",
        "hau" to "Hausa",

        "javanese" to "Javanese",
        "jawa" to "Javanese",
        "jv" to "Javanese",
        "jav" to "Javanese",

        "french" to "French",
        "français" to "French",
        "francais" to "French",
        "fr" to "French",
        "fra" to "French",

        "german" to "German",
        "deutsch" to "German",
        "de" to "German",
        "deu" to "German",
        "ger" to "German",

        "spanish" to "Spanish",
        "español" to "Spanish",
        "espanol" to "Spanish",
        "castilian" to "Spanish",
        "es" to "Spanish",
        "spa" to "Spanish",

        "russian" to "Russian",
        "русский" to "Russian",
        "ru" to "Russian",
        "rus" to "Russian",

        "chinese" to "Chinese",
        "中文" to "Chinese",
        "mandarin" to "Chinese",
        "simplified chinese" to "Chinese",
        "traditional chinese" to "Chinese",
        "zh" to "Chinese",
        "zho" to "Chinese",
        "chi" to "Chinese",

        "japanese" to "Japanese",
        "日本語" to "Japanese",
        "ja" to "Japanese",
        "jpn" to "Japanese",

        "swahili" to "Swahili",
        "kiswahili" to "Swahili",
        "sw" to "Swahili",
        "swa" to "Swahili",

        "pashto" to "Pashto",
        "pushto" to "Pashto",
        "پښتو" to "Pashto",
        "ps" to "Pashto",
        "pus" to "Pashto",

        "sundanese" to "Sundanese",
        "sunda" to "Sundanese",
        "su" to "Sundanese",
        "sun" to "Sundanese",

        "uzbek" to "Uzbek",
        "oʻzbek" to "Uzbek",
        "ozbek" to "Uzbek",
        "uz" to "Uzbek",
        "uzb" to "Uzbek",

        "sindhi" to "Sindhi",
        "سنڌي" to "Sindhi",
        "sd" to "Sindhi",
        "snd" to "Sindhi",

        "malay" to "Malay",
        "bahasa melayu" to "Malay",
        "bahasa malaysia" to "Malay",
        "malaysian" to "Malay",
        "ms" to "Malay",
        "may" to "Malay",
        "zsm" to "Malay",

        "kurdish" to "Kurdish",
        "kurmanji" to "Kurdish",
        "sorani" to "Kurdish",
        "کوردی" to "Kurdish",
        "ku" to "Kurdish",
        "kur" to "Kurdish"
    )

    private val supportedLanguageOrder = listOf(
        "Arabic",
        "Indonesian",
        "Urdu",
        "Bengali",
        "English",
        "Hindi",
        "Turkish",
        "Western Punjabi",
        "Persian",
        "Hausa",
        "Javanese",
        "French",
        "German",
        "Spanish",
        "Russian",
        "Chinese",
        "Japanese",
        "Swahili",
        "Pashto",
        "Sundanese",
        "Uzbek",
        "Sindhi",
        "Malay",
        "Kurdish"
    )

    @Volatile
    private var cachedTranslations: List<ContentResource>? = null

    @Volatile
    private var cachedTafsirs: List<ContentResource>? = null

    /**
     * Returns the canonical supported language name, or null when
     * the catalogue language is outside the supported product-language list.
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

            // Fail-closed: language is never a substitute for redistribution rights.
            val approved = ContentLicensePolicy.approvedLicense(licenseRaw)
                ?: continue

            parsed.add(
                TranslationEdition(
                    slug = slug,
                    name = name,
                    language = canonicalLanguage,
                    author = author,
                    source = source,
                    license = approved.displayName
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
                    licenseStatus = "granted",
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
     * Returns tafsir editions in the supported languages only.
     *
     * Tafsir database lookups continue to use the original edition slug.
     */
    /**
     * Tafsir catalogue is empty until each edition has verified
     * redistribution terms under [ContentLicensePolicy].
     */
    suspend fun tafsirs(): List<ContentResource> = emptyList()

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

            val canonicalLanguage =
                supportedLanguageName(rawLanguage) ?: continue

            val name = item.optString("name")
                .ifBlank { slug }

            val author = item.optString("author_name")
                .takeIf { it.isNotBlank() }

            val source = item.optString("source")
                .takeIf { it.isNotBlank() }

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
                    license = null,
                    attribution = buildAttribution(author, source)
                )
            )
        }

        if (result.isEmpty()) {
            throw IOException(
                "No tafsir editions found in the 20 supported languages"
            )
        }

        return result
            .distinctBy { it.id }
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
    ): ContentResource? = null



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
