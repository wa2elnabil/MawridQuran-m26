# Features

This inventory describes code-backed capabilities. It does not imply physical-device visual verification. Physical-device profiling and visual validation remain outstanding.

## Mushaf and reading
- [x] Madinah 15-line, 604-page Mushaf and continuous ayah-list mode.
- [x] QPC V4 page metadata and downloadable page fonts, with integrity checks and Unicode Uthmani fallback.
- [x] Surah headers, basmala ornaments, opening-page layouts, themes, and Unicode-only font-size control.
- [x] Floral manuscript frame with corner arabesques, vine links and eight-point medallions; decoration stays within the border band outside the 22dp text-safe inset.
- [x] Page, surah, ayah, juz, hizb, rub' al-hizb, and bookmark navigation.
- [x] Reading-position restoration; bookmarks with notes, colours, collections, rename and move operations.
- [x] Reader toolbar/player overlays, configurable chrome auto-hide, and seamless reading mode.
- [x] Continuous active-ayah wash includes spaces but excludes ayah markers; active-word wash follows valid audio timing.

## Quran text and Tajweed
- [x] Bundled Hafs Uthmani database is the canonical Unicode text source.
- [x] QPC V4 glyph rendering is separate from Unicode rendering.
- [x] Precomputed Tajweed annotations are structurally validated and rendered as styles only.
- [x] Bilingual Tajweed colour legend with concise rule explanations.
- [x] Tafsir/translation importers validate against canonical ayah keys and never rewrite Quran text or glyph data.

## Audio
- [x] Media3 foreground service, media session, notification controls, background playback, and speed control.
- [x] Offline chapter/per-ayah packages per reciter.
- [x] Chapter timing validation; safe per-ayah fallback when timing coverage is incomplete.
- [x] Repeat scopes and timed word/ayah synchronisation when valid timing exists.
- [x] Ambiguous reciter catalogue matches fail safely rather than guessing.

## Study library
- [x] Translation and tafsir catalogues with background WorkManager downloads and offline Room storage.
- [x] Official King Fahd Complex Tafsir al-Muyassar 3.0 ZIP/CSV import; only the tafsir column is used.
- [x] Strict 6,236-ayah coverage validation before King Fahd records are stored.
- [x] Tafsir reading dialog with previous/next ayah navigation across surah boundaries and adjustable typography.
- [x] Downloadable word glosses/transliteration with exact ayah and word-position validation.
- [x] Background-built normalized written-form concordance, occurrence navigation, and external morphology reference.
- [x] Offline Quran root lookup and root-occurrence navigation through a user-imported QUL Word root SQLite resource; annotations remain separate from Quran text.
- [ ] Local lemma, stem and part-of-speech datasets (separate resources; not inferred from roots).

## Downloads and resilience
- [x] WorkManager resource jobs, network constraints, progress, cancellation, bounded retry, and offline persistence.
- [x] QPC font signature/size checks and pack completeness checks.
- [x] Startup loading/failure states with retry and stage-specific failure reporting.
- [x] Bounded private diagnostic journal, crash capture, recent-event viewer, and user-initiated text export.
- [x] Startup/database timing events and grouped resource-count queries to avoid per-edition database round-trips.
- [x] Resource databases are separate from canonical Quran content.

## Settings
- [x] Arabic/English UI, themes, reader mode, Tajweed, translation/tafsir selection, reciter, speed/repeat, and chrome delay.
- [x] Settings grouped by purpose with saved category/search state and a single consistent Back path; audio downloads remain in their dedicated destination.
- [x] QPC download consent and reuse of an already-installed valid pack.
- [x] Unicode-only font-size control is available both in the reader and in Settings; QPC page geometry is unaffected.
- [x] Dedicated diagnostics/troubleshooting settings with recent logs, explicit export, refresh, and clear.

## Validation gaps
- [x] Top-level navigation reuses an existing destination rather than stacking duplicate Settings, Search, Bookmarks or Downloads routes.
- [ ] Automated Compose UI navigation/interaction suite and stable emulator execution.
- [ ] Physical-device profiling on low-memory/low-CPU Android hardware.
- [ ] Large-library stress testing with many downloaded editions and audio files.
- [ ] Startup timing baselines across cold/warm launches and device classes.

## Not implemented / excluded
- [ ] Speech recognition, AI recitation correction, TTS, or LLM features.
- [ ] Cloud synchronisation or social/community features.
- [ ] Quran text/tashkeel editing or automatic codepoint correction.
- [ ] Bundling all 604 QPC page fonts in the APK.
