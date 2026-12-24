# Architecture

```text
UI (Compose)
  Home · Reader · Search · Bookmarks · Downloads · Settings
        │
        ├─ QuranRepository / Room
        │    bundled text_uthmani · downloads (translation, tafsir, words)
        ├─ MadinahPack
        │    QPC V4 CSV + downloaded page TTFs · completeness checks
        ├─ TajweedRepository
        │    span colours only (no text mutation)
        ├─ AudioController / Media3
        │    session service · offline chapter files · playback state
        └─ UserPrefsStore / ReadingProgressStore (DataStore)
```

## Reader paths

1. **QPC page fonts** — after consent and a complete page pack. Glyphs come from the page typeface; layout follows Madinah 15-line metadata. Active ayah wash is one continuous `BackgroundColorSpan` per line segment (markers excluded).
2. **Unicode fallback** — `text_uthmani` from the bundled database when the pack is missing or incomplete. Body layout is RTL.
3. **Ayah list** — one row per ayah; playing ayah uses a continuous background wash over the Uthmani body (ayah number is outside the wash).

## Chrome

Top toolbar and bottom player are **overlays**. They do not change mushaf line pitch. Preferences: `chromeMode`, `chromeHideSeconds`, seamless toggle.

## Integrity boundary

Display code must never rewrite Quran letters. Styling is spans, typefaces, and colours only. See [INTEGRITY.md](INTEGRITY.md).
