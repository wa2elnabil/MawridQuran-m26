# Migration notes

## Rendering engine

Current path is **QPC V4 layout CSVs + page fonts**, not the older QCF4 per-page JSON bundles.

| Asset | Role |
|-------|------|
| `assets/qpc/*.csv` | Word ids, page lines, glyph codes |
| Downloaded `pN.ttf` | Page typeface (plain V2 or tajweed V4) |
| `assets/quran_hafs.db` | Unicode `text_uthmani` fallback |

## Preferences

- `page_fonts_consent`: `ask` \| `yes` \| `no` (required before any page-font download)
- Legacy `madinah_*_url_v3` keys are ignored

## UI

Unicode mushaf body is forced **RTL**. Pager chrome follows the app language.
