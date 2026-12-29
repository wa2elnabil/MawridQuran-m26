# Mawrid Quran

Offline-first Android Quran reader, Mushaf renderer, recitation player, and study library.

- **Package:** `com.mawrid.quran`
- **UI:** Kotlin · Jetpack Compose · Material 3
- **Storage:** Room (canonical Quran + optional resources) · DataStore preferences/progress
- **Audio:** Media3 foreground media session and offline recitation downloads
- **Mushaf:** Madinah 15-line / 604-page layout using QPC V4 downloadable fonts, with canonical Unicode Uthmani fallback

## Capabilities

| Area | Behaviour |
|---|---|
| Mushaf | QPC V4 glyphs, Unicode fallback, 15-line geometry, surah/basmala ornaments, floral manuscript frame |
| Reading | Ayah list, page/surah/juz navigation, bookmarks, notes, collections, restored position |
| Tajweed | Optional precomputed Hafs colours and bilingual rule legend; presentation-only |
| Audio | Background playback, reciters, speed, repeat scopes, timing sync, offline packages |
| Study | Translations, multiple tafsirs, official King Fahd Tafsir al-Muyassar 3.0, word glosses and normalized-form concordance |
| Offline | Room-backed study resources, QPC font pack, per-reciter audio, WorkManager progress/retry |
| Navigation & settings | Purpose-based settings groups, saved category/search state, consistent Back handling, and reuse of existing top-level destinations |\n| Diagnostics | Bounded private logs, startup/crash events, performance timings, user-controlled report export |
| Performance | Grouped resource-count queries and startup trace/timing instrumentation; device profiling pending |

## King Fahd Tafsir al-Muyassar
The catalogue includes the King Fahd Complex Tafsir al-Muyassar 3.0 archive. Its CSV importer reads the tafsir column only, validates all 6,236 canonical ayah keys, and stores the result in the separate resource database for offline reading. Quran text, tashkeel, Tajweed annotations, QPC mappings, and rendering are not modified.

The Complex is credited as the source. The developer platform's availability does not establish a blanket redistribution licence; licensing status remains unverified.

## Diagnostics
Open Settings → Diagnostics & troubleshooting to inspect recent events, refresh or clear local logs, and explicitly export a plain-text report.

## Build
```bash
./gradlew testDebugUnitTest assembleDebug assembleDebugAndroidTest
```
Prefer `arm64-v8a` on modern devices. QPC page fonts are downloaded only after consent; the full 604-font pack is not bundled in the APK.

## Documentation
- [FEATURES.md](FEATURES.md) — capability inventory
- [ARCHITECTURE.md](ARCHITECTURE.md) — modules, integrity boundaries, importers and rendering/audio paths
- [INTEGRITY.md](INTEGRITY.md) — Quran text and rendering invariants
- [MIGRATION_NOTES.md](MIGRATION_NOTES.md) — database and pack notes
- [AGENTS.md](AGENTS.md) — project constraints
