# Quran text integrity

## Sources of truth

| Role | Source | Notes |
|------|--------|--------|
| Unicode body | `assets/quran_hafs.db` → `ayahs.text_uthmani` | Unicode fallback only; never rewritten |
| Search / index | Same DB + normalized forms | Normalization is for search only |
| Page lines & word ids | `assets/qpc/page_lines.csv`, `words.csv` | Madinah 15-line structure (header/basmala included in the 15) |
| Glyph codes | `assets/qpc/qpc_mapping.csv` | Private-use codes for the matching page font |
| Plain page font | QPC V2 monochrome TTF per page | Same codepoints as V4 mapping for Hafs |
| Colour page font | QPC V4 Tajweed TTF per page | COLR layers; colour only |
| Ornaments | QBSML / surah-name fonts | Headers and basmala, not body ayah text |

## Allowed vs forbidden

| Allowed | Forbidden |
|---------|-----------|
| Apply colour to existing glyphs / spans | Change a letter or tashkeel |
| Layout and scaling presentation | Invent or “repair” glyph codes |
| Refuse a bad pack and fall back to Unicode | Silently alter Arabic |

## Page model

A Madinah page has **at most 15 lines total**. Surah header and basmala each consume a line; the remaining lines are ayah text.

## User-facing promise

> Not a single letter, tashkeel mark, or tajweed rule target is altered from its source for reading. Layout and colouring are presentation only.
