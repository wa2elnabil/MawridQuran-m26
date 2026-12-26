# Content licensing (working notes)

**Policy for assistants:** do not delete study or audio catalogue entries unless the owner explicitly orders it. Prefer documenting uncertain rights over stripping features during development.

# Optional study content

Translations, tafsir, and word-by-word glosses are downloadable from Settings → Study content.

Licence strings from upstream catalogues are stored when present. They do not block downloads.
A redistribution review is still outstanding for study text, audio, QPC fonts, and `quran_hafs.db`.

## Launcher icon

API 26+ uses `mipmap-anydpi-v26/ic_launcher.xml` → `drawable/ic_launcher_foreground.png`.
Density `mipmap-*/ic_launcher.png` files are the pre-26 fallback. Replace both when changing the icon.
After installing a new APK, clear the launcher cache or reinstall if the old icon is still shown.
