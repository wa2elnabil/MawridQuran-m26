
# Mawrid Quran (مَوْرِد القرآن)

Offline-first **Hafs ‘an ‘Āṣim** Quran reader and recitation player for Android.

| | |
|---|---|
| Stack | Kotlin · Jetpack Compose · Room · Media3 · WorkManager · DataStore |
| Package | `com.mawrid.quran` |
| SDK | min **26** · compile/target **35** · JDK **17** · Gradle **8.9** |

## Reading

- Read the 604-page Madinah 15-line Mushaf or switch to a scrollable ayah-by-ayah layout.
- The page renderer uses QPC V4 page-layout metadata and matching page fonts. Unicode Uthmani text is the fallback.
- Toggle Tajweed colouring independently of the underlying Quran text.
- Tap an ayah or word to open its details. When the required offline data is present, the sheet can show a translation, tafsir, and word gloss; a word can also be recited when timing data is available.
- Save bookmarks and resume from the last reading position.

## Translations, tafsir, and word meanings

- The translation and tafsir catalogues are retrieved from their published static indexes; catalogue access requires an internet connection.
- Select one active translation and one active tafsir. Stars mark favourites and only affect catalogue ordering; they do not select or download an edition.
- Download the selected edition's chapter data for offline reading. Downloads cover up to all 114 surahs and can be deleted from Settings.
- Word-by-word gloss data is a separate offline resource and can be downloaded independently.
- These resources do not require a Quran.com API key, account, or API endpoint.

## Audio

- Stream recitation and download surahs for offline playback.
- Playback supports background audio, reciter selection, speed, repeat controls, and follow-along.
- Word-level playback requires matching word timing data for the selected reciter and surah. It does not guess a word's timing when a matching segment is unavailable.

## Page fonts (one-time install)

1. On first Mushaf use, choose **Download fonts** or **Unicode only**.
2. The page-font pack contains the 604 page typefaces and is installed after consent.
3. Once installed, page rendering uses the local files and memory cache.
4. Clearing the page-font pack in Settings removes the installed pack; a later Mushaf open can request it again.

## Build

Requires JDK 17 and an installed Android SDK.

```bash
chmod +x gradlew
./gradlew --no-daemon assembleDebug
```

## Project notes

- [Features](FEATURES.md)
- [Architecture](ARCHITECTURE.md)
- [Quran text integrity](INTEGRITY.md)
- [Migration notes](MIGRATION_NOTES.md)
