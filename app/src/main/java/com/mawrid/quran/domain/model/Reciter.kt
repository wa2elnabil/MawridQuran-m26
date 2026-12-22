package com.mawrid.quran.domain.model

/**
 * Egyptian reciters.
 *  - per-ayah files: everyayah.com  (always available, used as fallback and for offline per-ayah downloads)
 *  - continuous surah file + word timings: Quran.com chapter recitations (resolved at runtime by name,
 *    never by a hard-coded numeric id, so a wrong id can never play the wrong reciter)
 */
data class Reciter(
    val id: String,
    val nameEn: String,
    val nameAr: String,
    val folder: String,
    val bitrateLabel: String,
    /** every entry must appear (lower-case) in the Quran.com reciter name/path; "a|b" = either; empty = no chapter audio */
    val qcKeywords: List<String> = emptyList(),
    /** "murattal" | "mujawwad" | "muallim" | null */
    val qcStyle: String? = null
) {
    fun audioUrl(surah: Int, ayah: Int): String {
        val s = surah.toString().padStart(3, '0')
        val a = ayah.toString().padStart(3, '0')
        return "https://everyayah.com/data/$folder/$s$a.mp3"
    }

    companion object {
        val ALL: List<Reciter> = listOf(
            Reciter("husary_murattal", "Mahmoud Khalil Al-Husary — Murattal", "محمود خليل الحصري — مرتل",
                "Husary_128kbps", "128 kbps", listOf("husar|hussar"), "murattal"),
            Reciter("husary_muallim", "Mahmoud Khalil Al-Husary — Muallim", "محمود خليل الحصري — معلم",
                "Husary_Muallim_128kbps", "128 kbps", listOf("husar|hussar"), "muallim"),
            Reciter("husary_mujawwad", "Mahmoud Khalil Al-Husary — Mujawwad", "محمود خليل الحصري — مجود",
                "Husary_Mujawwad_128kbps", "128 kbps", listOf("husar|hussar"), "mujawwad"),
            Reciter("minshawi_murattal", "Muhammad Siddiq Al-Minshawi — Murattal", "محمد صديق المنشاوي — مرتل",
                "Minshawy_Murattal_128kbps", "128 kbps", listOf("minsha"), "murattal"),
            Reciter("minshawi_mujawwad", "Muhammad Siddiq Al-Minshawi — Mujawwad", "محمد صديق المنشاوي — مجود",
                "Minshawy_Mujawwad_192kbps", "192 kbps", listOf("minsha"), "mujawwad"),
            Reciter("abdulbasit_murattal", "Abdul Basit Abdul Samad — Murattal", "عبد الباسط عبد الصمد — مرتل",
                "Abdul_Basit_Murattal_192kbps", "192 kbps", listOf("basit|baset"), "murattal"),
            Reciter("abdulbasit_mujawwad", "Abdul Basit Abdul Samad — Mujawwad", "عبد الباسط عبد الصمد — مجود",
                "Abdul_Basit_Mujawwad_128kbps", "128 kbps", listOf("basit|baset"), "mujawwad"),
            Reciter("tablawi", "Mohamed Mahmoud Tablawi", "محمد محمود الطبلاوي",
                "Mohammad_al_Tablaway_128kbps", "128 kbps", listOf("tabl")),
            Reciter("mustafa_ismail", "Mustafa Ismail", "مصطفى إسماعيل",
                "Mustafa_Ismail_48kbps", "48 kbps")
        )

        val DEFAULT: Reciter get() = ALL.first()

        fun byId(id: String): Reciter = ALL.find { it.id == id } ?: ALL.first()
    }
}
