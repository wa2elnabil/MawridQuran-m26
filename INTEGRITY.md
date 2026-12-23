
# Quran text integrity

## Sources of truth

| Role | Source | Notes |
|------|--------|-------|
| Unicode Quran text | `assets/quran_hafs.db` → `ayahs.text_uthmani` | Canonical bundled Hafs text used by the Unicode reader path |
| Search index | Same database plus normalized search forms | Normalization is for matching/search only; it is not display text |
| Page lines and word IDs | `assets/qpc/page_lines.csv`, `words.csv` | Madinah 15-line structure; surah header and basmala occupy lines |
| Glyph mapping | `assets/qpc/qpc_mapping.csv` | Private-use glyph codes paired with the matching page font |
| Plain page font | QPC monochrome page TTF | Matching page-specific glyph mapping |
| Colour page font | QPC V4 Tajweed page TTF | COLR layers provide colour; glyph identity remains unchanged |
| Ornaments | QBSML / surah-name fonts | Headers and basmala ornaments, not the Quran body text |
| Translation / tafsir | Downloaded chapter resources | Separate explanatory content; never a source for Quran body text |
| Word meanings | Downloaded word-resource records | Explanatory gloss/transliteration metadata, not Quran text |

## Allowed vs forbidden

| Allowed | Forbidden |
|---------|-----------|
| Apply colour to existing glyphs or Tajweed spans | Change a Quran letter or tashkeel mark |
| Scale, align, and lay out the source glyphs | Invent, remap, or “repair” glyph codes |
| Validate a page pack and fall back to Unicode | Silently modify Arabic to make a page render |
| Normalize text in a separate search-only representation | Display normalized search text as Quran text |
| Show translations, tafsir, and glosses as separate annotations | Merge explanatory content into the Quran text |

## Page model

A Madinah page has at most **15 lines total**. A surah header and basmala each consume a line when present; the remaining lines contain ayah text.

## User-facing promise

> The reader does not alter the source Quran letters, tashkeel, or Tajweed targets. Layout and colouring are presentation only. Translations, tafsir, and word glosses are separate explanatory resources.
