# Free / lower-risk content sources (engineering notes)

Not legal advice. “Free to read online” ≠ free to redistribute in a Play app.

## Translations (text) — relatively safe candidates

| Edition | Typical status | Notes |
|---------|----------------|-------|
| Pickthall (1930) | Public domain (many jurisdictions) | Via Tanzil / Risan if labelled PD |
| Yusuf Ali (1934/38) | Often treated as PD outside US; check territory | Prefer edition year you actually ship |
| George Sale (1734), Rodwell (1861) | Public domain | Older English |
| Risan / Tanzil packs with **explicit CC BY / BY-SA / PD** | OK under our policy | Trust the **edition**, not only the index string |
| QuranEnc published translations | “Re-publish” with **strict conditions** | Credit QuranEnc + publisher; not the same as CC0 |
| ClearQuran (Talal Itani) | **CC BY-ND 4.0** | ND → **excluded** by our fail-closed policy |
| Saheeh International, Khattab Clear Quran | Restricted / commercial rights | **Excluded** |

Wire only editions that pass `ContentLicensePolicy` **and** appear in your language allowlist.

## Tafsir

Almost all popular English tafsirs (Ibn Kathir translations, Jalalayn editions in translation, modern commentaries) are **copyrighted**.

There is **no** safe default “free tafsir pack” for a commercial/Play app without edition-by-edition written terms. Classical Arabic works may be PD in some countries; **English translations of them usually are not**.

**Mawrid:** tafsir UI and downloads removed/disabled until you verify specific editions.

## Transliteration

- Quran.com word transliteration: **not** cleared → disabled.
- Risan-generated transliteration claimed CC BY-SA in their repo is a **different dataset** — integrate only with an explicit pipeline, not by reopening Quran.com words.

## Audio

| Source | Reality |
|--------|---------|
| everyayah.com | De-facto app source; **no** solid public CC grant for commercial redistribute |
| Islamic Network / alquran.cloud | Terms allow use with caveats; reciter can still object; not CC0 |
| mp3quran | Reference/stream oriented; don’t assume mirror rights |
| Truly open full-mushaf recitation corpora | Rare; most “open” datasets **reference URLs only** |

**Practical approach for Mawrid:** stream when possible; offline cache only if you accept residual risk or obtain written permission; never claim “public domain audio” in credits without a named PD instrument.

## Arabic text & QPC fonts

Separate from translations. Keep provenance in `QURAN_ENGINE_CREDITS.md` and follow KFGQPC/QPC digital terms for fonts you bundle.
