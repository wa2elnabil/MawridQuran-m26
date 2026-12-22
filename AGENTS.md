# Project notes

- Android Compose app (Gradle 8.9 wrapper, AGP 8.7.2, Kotlin 2.0.21, compileSdk 35, JDK 17).
- Build: `./gradlew assembleDebug` (needs JDK 17 + Android SDK; this container has no glibc, so aapt2 cannot run).
- QPC V4 metadata CSV sources are pinned to commit `f84ccb5688d5404748a0d38e6c53e09df4469ec9` in `MadinahPack.kt`.
- `lastPosition` is null until the user has actually saved a position; `NavGraph` shows Home until then.
- Kotlin syntax was sanity-checked with the brace/paren counter in `tmp/balance.py` plus the embeddable kotlinc CLI (unresolved-reference noise is expected without a full classpath).

## Rendering bugs fixed (QPC v4 + Unicode)

- **QPC v4 never showed (only Unicode):** `MadinahPack` builds each text line's `lineText` with a single space between word glyphs, but `isCompleteQpcPage` in `MadinahPageView.kt` compared against `line.words.joinToString("")` (no spaces). Every multi-word line failed validation, so the whole page fell back to Unicode. Fixed by comparing `joinToString(" ")`.
- **Basmala glyphs scrambled on opening pages:** the basmala `TextView` used `TEXT_DIRECTION_LTR`; changed to `TEXT_DIRECTION_RTL` so the four QBSML calligraphic glyphs order right-to-left.
- **Unicode words ran together ("letters over each other"):** the non-opening word `Row` used `Arrangement.End` with zero gap; now uses `Arrangement.spacedBy(wordGap, Alignment.End)` with a ~0.15em gap.
- Word arrangement for non-opening pages is `Arrangement.spacedBy(wordGap, Alignment.End)`; opening pages use `Arrangement.spacedBy(openingWordGap, Alignment.CenterHorizontally)`.
- `key(pack.page, pack.colored)` wraps `GlyphPage` so rapid page flips / colored toggles recompose the page correctly.
- `SurahBanner` draws only a rounded-rect border (soft fill + ink stroke); no inner cartouche.
- `QCF4_QBSML.ttf` is bundled at `app/src/main/assets/fonts/`; `Common.kt` `QuranTextFont` loads only `kfgqpc_uthmani.ttf` (the QBSML font is used for ornaments/basmala via `OrnamentFonts`, not as a body-text fallback).
