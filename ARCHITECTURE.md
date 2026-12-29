# Architecture

## Modules

```text
Compose UI: Home · Reader · Search · Bookmarks · Downloads · Settings
  ├─ QuranRepository: canonical ayahs/surahs, search, navigation, bookmarks
  ├─ ResourceDatabase / ResourceDao: translations, tafsir, word glosses
  ├─ StaticContentCatalog / StaticResourceDownloader: catalogue and import pipelines
  ├─ ResourceDownloadWorker / WorkManager: background jobs, progress, retry
  ├─ MadinahPack: QPC V4 metadata, downloaded page TTFs, integrity checks
  ├─ TajweedRepository: validated Hafs annotations, style-only rendering
  ├─ AudioController / Media3: session, repeat, timing sync, offline playback
  └─ UserPrefsStore / ReadingProgressStore: preferences and restoration
```

## Canonical content boundary
- `quran_hafs.db` is the source of Unicode `text_uthmani`.
- QPC V4 page glyphs and mappings form a separate rendering path.
- Tafsir, translation, and word resources live in a separate Room database.
- Importers may read canonical ayah keys for alignment but never replace Quran text.
- Tajweed and playback highlighting use styling/spans; they do not rewrite Arabic codepoints.

## Reader paths
1. **QPC page fonts:** QPC V4 glyph metadata + downloaded page typeface, preserving Madinah 15-line geometry. Missing/incomplete packs trigger Unicode fallback.
2. **Unicode fallback:** canonical `text_uthmani`, RTL layout, font-size control isolated from QPC.
3. **Ayah list:** one row per ayah; continuous active-ayah background includes spaces and excludes the verse marker.
4. **Reader chrome:** toolbar/player are overlays and do not alter Mushaf line pitch.
5. **Ornament layer:** the shared floral manuscript frame is drawn behind both renderers. Its border, vines, corner arabesques and medallions remain within the decorative band; page content retains the established 22dp text-safe inset. Ornament colours never feed Quran glyph or Tajweed rendering.

## Study-resource pipeline
- Catalogues provide stable translation IDs and tafsir slugs.
- WorkManager performs downloads off the UI thread, reports progress, supports cancellation and bounded retries.
- Generic JSON editions are checked chapter-by-chapter against canonical ayah keys before storage.
- Room enables offline lookup by edition, surah, and ayah.

### King Fahd Complex Tafsir al-Muyassar 3.0
- Stable edition ID: `king-fahd-muyassar-v3`.
- Official source: [King Fahd Complex ZIP](https://qurancomplex.gov.sa/files/simplified-tafsir-data-3.0.zip).
- The importer opens `tafseerMouaser_v03.csv`, resolves columns by header name, and supports quoted delimiters, escaped quotes, and multiline fields.
- Only `aya_tafseer` is consumed. `aya_text` and `aya_text_emlaey` are intentionally ignored.
- Import is rejected unless all 114 surahs and 6,236 canonical ayah keys occur exactly once with non-empty tafsir.
- All records are validated before a single Room batch insert, so a malformed archive cannot create a partially installed edition.
- Source attribution is retained. Redistribution/licensing status remains unverified; the app does not claim endorsement.

### Offline Quran root morphology
- The QUL Word root SQLite database is bundled at app/src/main/assets/word-root.db and imported automatically on first word-study use when the local root table is empty.
- Import is serialized and idempotent for the bundled resource; it uses a unique cache temporary file and validates table names, root catalogue size, root IDs, word-location syntax and bounds, duplicate locations, root references, and annotation-count range before replacing existing rows.
- Root annotations are stored in the separate ResourceDatabase and joined by exact 1-based surah:ayah:word location.
- Root exploration uses the canonical in-memory Quran index only to display the existing word and page for navigation; it never changes Quran text or QPC glyphs.
- Source: QUL Word root. Source terms and redistribution status remain subject to the project’s content-rights review; bundling code does not itself establish permission to redistribute the dataset.
- This integration is root-only. Lemma, stem and POS remain separate datasets and are not inferred.

## Performance and validation boundaries
- Timing currently covers startup database opening and canonical validation, not full-device CPU/memory/frame-time profiling.
- Low-end physical-device benchmarks and large downloaded-library stress tests remain required.
- CI compiles Android instrumentation tests; automated Compose UI execution is not yet established.

## Audio
- Media3 service owns background playback and media-session integration.
- Offline packages are keyed by reciter and surah.
- Chapter audio requires complete contiguous ayah coverage; word timing must cover the expected ayah sequence.
- Incomplete chapter timings use per-ayah fallback; word highlighting appears only with valid timing.

## Diagnostics and performance
- Bounded private diagnostic journal (256 KiB), recent-event viewer, clear, and explicit text export.
- Reports contain app/device/runtime metadata and operational events; no account identifiers, location, or Quran text.
- Startup records stage transitions, database-open/validation timings, integrity outcomes, and detailed failures.
- Resource edition coverage uses grouped SQL queries instead of one query per catalogue entry.
- Trace sections cover database opening and canonical database validation.

## Navigation and settings\n- Settings uses focused purpose-based groups; its category and search state survive Activity recreation.\n- System Back and the app-bar Back action share the same priority: clear active search/filter, leave the current settings group, then leave Settings.\n- Top-level Settings, Search, Bookmarks and Downloads shortcuts reuse an existing back-stack destination when one is already present, avoiding duplicate copies.\n\n## Resilience
- Startup exposes loading/ready/failed states, failing stage, exception class/message, and retry.
- Network work runs on IO dispatchers and preserves coroutine cancellation.
- Optional resource downloads remain separate from canonical Quran text.
