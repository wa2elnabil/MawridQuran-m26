
# Migration notes

## Rendering engine

The current page-rendering path uses **QPC V4 layout CSVs plus matching page fonts**, not the older QCF4 per-page JSON bundles.

| Asset | Role |
|-------|------|
| `assets/qpc/*.csv` | Word IDs, page lines, and glyph mappings |
| Downloaded page TTFs | Page-specific typefaces (monochrome or Tajweed colour) |
| `assets/quran_hafs.db` | Bundled Unicode `text_uthmani` fallback |

## Content resources

- Translation and tafsir editions are listed by static JSON catalogues.
- The catalogue is fetched online and cached in process memory; it is not the same as downloaded chapter content.
- Selected translation and tafsir chapters are downloaded separately and stored locally in Room.
- Favourite edition IDs are stored separately from the active translation/tafsir selection.
- Word-by-word meanings are an independent downloadable resource.
- No Quran.com API endpoint, API key, or account authentication is used by these resource downloaders.

## Preferences

- `page_fonts_consent`: `ask` | `yes` | `no` (required before automatic page-font download).
- Translation selection and favourite translation IDs are separate preferences.
- Tafsir selection and favourite tafsir IDs are separate preferences.
- Legacy `madinah_*_url_v3` keys are ignored.

## UI and direction

- Unicode Mushaf body content is forced RTL.
- Arabic interface chrome uses RTL; English chrome uses LTR.
- The reader's selected translation, tafsir, and word glosses appear as annotations, not as replacements for Quran text.
