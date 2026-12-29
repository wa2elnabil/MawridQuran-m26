package com.mawrid.quran.data.resources

import java.util.Locale

/**
 * Recognises common open-licence labels (CC BY 3.0, CC BY 4.0, CC BY-SA 4.0,
 * public domain, CC0). Catalogues are not filtered by this object.
 * Licensing review is pending; do not treat a match here as legal clearance.
 */
object ContentLicensePolicy {

    enum class ApprovedLicense(val displayName: String) {
        CC_BY_3_0("CC BY 3.0"),
        CC_BY_4_0("CC BY 4.0"),
        CC_BY_SA_4_0("CC BY-SA 4.0"),
        PUBLIC_DOMAIN("Public Domain")
    }

    fun approvedLicense(raw: String?): ApprovedLicense? {
        val normalized = raw
            ?.trim()
            ?.lowercase(Locale.ROOT)
            ?.replace('_', '-')
            ?.replace(Regex("\\s+"), " ")
            ?: return null

        return when (normalized) {
            "cc by 3.0",
            "cc-by-3.0",
            "cc-by 3.0",
            "creativecommons attribution 3.0",
            "https://creativecommons.org/licenses/by/3.0/",
            "http://creativecommons.org/licenses/by/3.0/" ->
                ApprovedLicense.CC_BY_3_0

            "cc by 4.0",
            "cc-by-4.0",
            "cc-by 4.0",
            "creativecommons attribution 4.0",
            "https://creativecommons.org/licenses/by/4.0/",
            "http://creativecommons.org/licenses/by/4.0/" ->
                ApprovedLicense.CC_BY_4_0

            "cc by-sa 4.0",
            "cc-by-sa-4.0",
            "cc-by-sa 4.0",
            "creativecommons attribution sharealike 4.0",
            "https://creativecommons.org/licenses/by-sa/4.0/",
            "http://creativecommons.org/licenses/by-sa/4.0/" ->
                ApprovedLicense.CC_BY_SA_4_0

            "public domain",
            "public-domain",
            "cc0",
            "cc0 1.0",
            "cc0-1.0",
            "https://creativecommons.org/publicdomain/zero/1.0/",
            "http://creativecommons.org/publicdomain/zero/1.0/" ->
                ApprovedLicense.PUBLIC_DOMAIN

            else -> null
        }
    }

    fun isRedistributable(raw: String?): Boolean =
        approvedLicense(raw) != null
}
