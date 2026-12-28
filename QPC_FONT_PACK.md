# QPC V4 font pack delivery

The 68,638,492-byte QPC V4 font archive is no longer packaged inside the APK.

## Runtime delivery

On first use of a QPC page whose page font is not installed, the app downloads the archive from the immutable GitHub revision below:

- Source revision: `51a2c85d9b6227eed22f31b2a2291d0f4272dee3`
- Source path: `app/src/main/assets/qpc/v4/fonts.zip`
- Expected size: `68,638,492` bytes
- Git blob object ID (SHA-1): `74989bff43666b808d6378b8f2e64e40583bff02`

The downloader writes to a temporary file, calculates the Git blob object hash while streaming, rejects a size or hash mismatch, and only then atomically installs the archive. Extraction still uses the existing 604-page font installation path and its per-page size checks.

The verified archive and extracted page fonts are kept in the app's private files directory. Once installed, QPC pages remain available offline. A first-time install or repair requires an internet connection. If the download cannot be completed or verified, the app does not extract the partial archive or mark the pack as installed.

## Integrity note

The value above is the GitHub Git-blob SHA-1 object ID, calculated over the Git blob header and file bytes. It is not a SHA-256 checksum or a publisher signature. The URL is pinned to a commit rather than a moving branch or tag.

The glyph metadata and layout database remain bundled. Quran text, Tajweed data, QPC page geometry, glyph mapping, and reader rendering code are not changed by this packaging change.
