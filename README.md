# Mawrid Quran

Collaborators: read **[AGENTS.md](AGENTS.md)** (priority order, mushaf constraints, content catalogue rules, branding).


Offline-first Android Quran reader and recitation player.

- **Package:** `com.mawrid.quran`
- **UI:** Kotlin · Jetpack Compose · Material 3
- **Data:** Room (bundled Hafs text) · DataStore preferences
- **Audio:** Media3 session service, offline surah downloads
- **Mushaf:** Madinah 15-line layout via QPC V4 page fonts (downloadable) with Unicode Uthmani fallback

## Build

```bash
./gradlew assembleDebug
```

Prefer the `arm64-v8a` APK on modern devices. Page fonts are not fully bundled; the app downloads the QPC V4 pack after install when the user opts in.

## What this app does

| Area | Behaviour |
|------|-----------|
| Reading | Mushaf page mode or continuous ayah list |
| Text | Verified Hafs Uthmani only in v1 body; no STT/TTS/LLM |
| Tajweed | Optional colouring on Unicode spans and COLR page fonts |
| Audio | Background playback, speed, repeats, follow page |
| Highlight | Continuous wash of the ayah currently recited (not the ayah number) |
| Chrome | Top toolbar + bottom player overlays; auto-hide and seamless reading mode |
| Study | Offline translations, tafsir, word glosses (downloadable catalogues) |

## Docs

- [FEATURES.md](FEATURES.md) — capability checklist
- [ARCHITECTURE.md](ARCHITECTURE.md) — modules and render paths
- [INTEGRITY.md](INTEGRITY.md) — Quran text and font integrity rules
- [MIGRATION_NOTES.md](MIGRATION_NOTES.md) — schema / pack notes

## Non-goals

Speech recognition, text-to-speech, generative AI, editing or “correcting” Quran letters, and shipping all 604 page TTFs inside the APK.
