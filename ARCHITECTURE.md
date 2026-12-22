# Architecture

```
UI (Compose)
  Reader · Search · Bookmarks · Downloads · Settings
        │
        ├─► QuranRepository / Room (quran_hafs.db)   ← Unicode text_uthmani
        ├─► TajweedRepository                        ← span colours only
        ├─► MadinahPack (QPC CSV + page TTF)         ← Madinah 1441 glyphs
        ├─► OrnamentFonts                            ← surah / basmala calligraphy
        └─► AudioController / Media3                 ← playback
```

## Reader paths

1. **Page font** (after user consent + successful pack load)
   `MadinahPack.ensure` → glyph lines + Typeface → `GlyphPage`
   Badge: **خط الصفحات** only when `isCompleteQpcPage` passes.

2. **Unicode fallback**
   Room `text_uthmani` + mushaf line table → `UnicodeFallbackPage`
   Always composed under **RTL** (`LocalLayoutDirection.Rtl`).
   Word rows use `Alignment.Start` (right edge in RTL).

## Consent

`UserPrefsStore.pageFontsConsent`: `ask` | `yes` | `no`.
Until `yes`, `pageFontOn` is false and the reader never downloads page fonts.

## Layout direction

- `HorizontalPager` uses LTR + `reverseLayout` so page swipe matches mushaf order.
- Page body and Arabic chrome use RTL.
- English chrome uses LTR.
