
# Architecture

```text
UI (Compose)
  Reader · Search · Bookmarks · Downloads · Settings
        │
        ├─► QuranRepository / Room
        │     ├─ Quran text_uthmani
        │     ├─ translation chapters
        │     ├─ tafsir chapters
        │     └─ word meanings
        ├─► StaticContentCatalog
        │     └─ published translation / tafsir edition indexes
        ├─► ResourceDownloadWorker / StaticResourceDownloader
        │     └─ validated JSON chapters → Room
        ├─► TajweedRepository
        │     └─ span colours only
        ├─► MadinahPack
        │     └─ QPC CSV metadata + downloaded page TTFs
        └─► AudioController / Media3
              └─ recitation, offline audio, word timing
```

## Reader rendering paths

1. **QPC page-font path**
   - Requires the user's page-font consent and a successfully installed page pack.
   - QPC CSV metadata maps page lines and word IDs to glyph codes.
   - The page-specific typeface renders the matching glyphs.
   - The page-engine badge is shown only after the page passes completeness validation.

2. **Unicode fallback**
   - Reads `text_uthmani` from the bundled Quran database.
   - Uses the mushaf line table where available.
   - Arabic body content is laid out RTL regardless of the interface language.

3. **Scrollable ayah path**
   - Displays ayahs as a list rather than reproducing the fixed 15-line page layout.
   - Ayah selection opens the details sheet; word selection resolves the tapped token to a word record.

## Translation, tafsir, and word resources

- `StaticContentCatalog` retrieves the published translation and tafsir edition indexes. The catalogue is online data, not a bundled offline catalogue.
- `StaticResourceDownloader` downloads chapter JSON from the configured static sources. It does not call Quran.com API endpoints and does not require API keys or account authentication.
- `ResourceDownloadWorker` runs downloads in the background and reports progress.
- Parsed chapter text is persisted through `QuranRepository` into Room. The reader looks up the selected edition by surah and ayah.
- Translation and tafsir favourites only affect ordering in Settings. The selected edition is stored separately.
- Word meanings are downloaded as a separate resource and are independent of translation and tafsir downloads.

## Audio and word playback

- Media3 handles playback and the background media session.
- Offline audio downloads are managed separately from text-resource downloads.
- Word playback converts the tapped token to the one-based word index used by timing metadata.
- Playback is clipped to the exact timing segment for the selected reciter and ayah. If that segment is unavailable, the app must not substitute an estimated start time.

## Consent and page fonts

- `UserPrefsStore.pageFontsConsent`: `ask` | `yes` | `no`.
- Until consent is `yes`, automatic page-font downloading is disabled.
- The downloaded page-font pack is stored locally. Clearing it in Settings removes the installed pack.

## Layout direction

- Pager navigation is configured so page swipes follow Mushaf order.
- Quran page content and Arabic chrome use RTL.
- English interface chrome uses LTR.
