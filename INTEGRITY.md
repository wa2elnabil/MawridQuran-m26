# Quran text integrity

## Rules

1. The bundled Room database is the sole source of `text_uthmani` for Unicode paths.
2. QPC page fonts render private-use glyphs from QPC metadata; the app does not invent letters.
3. Tajweed and recitation highlight are **style only** (colour / background spans). They must not insert, delete, or reorder codepoints.
4. Incomplete page packs are rejected; the UI falls back to Unicode rather than showing partial glyph sets as if complete.
5. Ayah-number markers use a dedicated marker typeface path and are excluded from the recitation wash.

## Highlight policy

While an ayah is recited, the reader applies a **continuous** background over that ayah’s body text on each visible line, including spaces between words. Marker glyphs (ayah numbers) are not included in the wash.
