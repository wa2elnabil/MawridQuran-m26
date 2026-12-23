package com.mawrid.quran.domain.model

/**
 * Type of downloadable Quran reference content.
 */
enum class ContentResourceType {
    TRANSLATION,
    TAFSIR
}

/**
 * One edition in a static Quran content catalogue.
 *
 * [id] is the stable edition slug used in the static download URL.
 * [localId] is a deterministic integer used to preserve compatibility
 * with the existing translation database and preferences.
 */
data class ContentResource(
    val id: String,
    val localId: Int,
    val type: ContentResourceType,
    val name: String,
    val language: String,
    val author: String? = null,
    val sourceName: String? = null,
    val sourceUrl: String? = null,
    val license: String? = null,
    val licenseStatus: String? = null,
    val attribution: String? = null
) {
    val translationId: Int?
        get() = if (type == ContentResourceType.TRANSLATION) localId else null

    val tafsirId: String?
        get() = if (type == ContentResourceType.TAFSIR) id else null

    val hasSource: Boolean
        get() = !sourceUrl.isNullOrBlank()

    val licenseAllowsRedistribution: Boolean
        get() = licenseStatus.equals("granted", ignoreCase = true)
}