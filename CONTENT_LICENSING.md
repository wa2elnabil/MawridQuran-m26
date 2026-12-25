# Optional content licensing (fail-closed)

Mawrid only offers **downloadable** study text that passes [ContentLicensePolicy]:

| Licence | Allowed |
|---------|---------|
| CC BY 4.0 | Yes |
| CC BY-SA 4.0 | Yes |
| Public domain / CC0 | Yes |
| CC BY-ND, unknown, missing | No |

## Policy in code

- Catalogue filter in `StaticContentCatalog.loadTranslations()`
- Download guard in `StaticResourceDownloader` (`licenseAllowsRedistribution` + policy re-check)
- **Tafsir:** catalogue and downloads disabled until edition-level terms are verified
- **Word-by-word:** Quran.com gloss/transliteration pack disabled (not a licensed redistribution source for this app)
- **Default translation ID:** `0` (none). Legacy Saheeh (`20`) and Clear Quran (`131`) are not offered

## Attribution

In-app and this file must credit authors/sources for any CC BY / BY-SA edition the user downloads. Remote catalogue `license` strings are untrusted; only normalized approved labels pass.

## Not covered here

Arabic Quran text, QPC fonts/glyphs, and recitation audio each need a separate redistribution review.
