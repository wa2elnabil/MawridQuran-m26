# Mawrid Quran (مَوْرِد القرآن)

Offline-first **Hafs ‘an ‘Āṣim** Quran reader and recitation player for Android.

| | |
|---|---|
| Stack | Kotlin · Jetpack Compose · Room · Media3 · WorkManager · DataStore |
| Package | `com.mawrid.quran` |
| SDK | min **26** · compile/target **35** · JDK **17** · Gradle **8.9** |

No speech-to-text, TTS, or LLM features.

## Text integrity

See **INTEGRITY.md**. Unicode path uses `text_uthmani` (RTL). Page path uses QPC layout CSVs + page TTFs after one-time download consent.

## Page fonts (one-time install)

1. First mushaf open asks: **Download fonts** or **Unicode only**.
2. Download installs all **604** page fonts once and writes an install marker.
3. After that: **disk + memory only** — no network, no re-check. Pages open via `loadFromDisk` / cache.
4. Settings → clear packs is the only way to force a re-download.

## Build

```bash
chmod +x gradlew
./gradlew --no-daemon assembleDebug
```
