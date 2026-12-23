package com.mawrid.quran.domain.model

/**
 * Type of downloadable Quran reference content.
 */
enum class ContentResourceType {
    TRANSLATION,
    TAFSIR
}

/**
 * Describes one translation or tafsir available for download.
 *
 * [id] is:
 * - A numeric translation ID represented as a String for translations.
 * - The stable edition slug for tafsirs.
 *
 * The source and licensing fields are retained so the app can display
 * attribution and avoid presenting unknown licensing as unrestricted.
 *
 * This class describes catalogue metadata only. It does not assume that
 * every resource uses the same download URL or JSON structure.
 */
data class ContentResource(
    val id: String,
    val type: ContentResourceType,
    val name: String,
    val language: String,
    val author: String? = null,
    val sourceName: String? = null,
    val sourceUrl: String? = null,
    val license: String? = null,
    val attribution: String? = null
) {

    /**
     * Numeric ID for legacy translation download/database compatibility.
     * Tafsir IDs are edition slugs and therefore return null.
     */
    val translationId: Int?
        get() = if (type == ContentResourceType.TRANSLATION) {
            id.toIntOrNull()
        } else {
            null
        }

    /**
     * Stable edition slug for tafsir resources.
     */
    val tafsirId: String?
        get() = if (type == ContentResourceType.TAFSIR) id else null

    /**
     * True only when the resource has enough information to identify
     * its source. This does not imply that its licence permits redistribution.
     */
    val hasSource: Boolean
        get() = !sourceUrl.isNullOrBlank() || !sourceName.isNullOrBlank()
}