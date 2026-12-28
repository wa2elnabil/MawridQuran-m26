# Mawrid Quran — agent / collaborator charter

This file is binding for ChatGPT, Grok, and any other coding assistant working on
[https://github.com/wa2elnabil/MawridQuran-m26](https://github.com/wa2elnabil/MawridQuran-m26).

## Priority order

1. Quran text correctness and reader reliability  
2. Stability and bug fixes  
3. Audio playback reliability  
4. Content accuracy, licensing, and attribution (document; do not gut features)  
5. Architecture and maintainability  
6. Visual identity and UI polish  
7. Additional features  

Do not sacrifice correctness for appearance or feature count. Mawrid is a **Quran app first**.

## Mushaf constraints (non-negotiable)

- Preserve **Madinah 15-line** geometry and the **QPC V4** page-font path.
- **Unicode is fallback only** when page fonts are missing or a pack fails integrity checks.
- Reader **chrome** (toolbar / player) must **never** change mushaf scale or line pitch.
- **Zero tolerance** for altered Quran text, tashkeel, or tajweed marks. Styling is spans, typefaces, and colours only.
- See `INTEGRITY.md` and `ARCHITECTURE.md`.

## Content catalogue

- **Do not remove** translations, tafsir, word packs, or audio catalogue entries unless the owner **explicitly** requests deletion.
- Document licence uncertainty in `CONTENT_LICENSING.md`; do not silently disable downloads.
- Free access ≠ permission to redistribute. Never claim “legally safe” without a real licence text.

## Branding

- Launcher icon and primary app mark are **owner assets**.
- **Do not replace** `ic_launcher_*` or invent a new mark without explicit approval.

## Collaboration

1. Inspect the **latest GitHub `main`** before proposing changes.  
2. Prefer **small file sets / zips**, not whole-tree rewrites.  
3. Do not overwrite another assistant’s work blindly; integrate or explain conflicts.  
4. Do not invent files, APIs, or dependencies.  
5. Do not commit, push, or open PRs unless the owner asks.  
6. Do not claim builds/tests passed unless you actually ran them.

## Zenvyra reference

[https://github.com/wa2elnabil/Zenvyra-chatgpt10](https://github.com/wa2elnabil/Zenvyra-chatgpt10) is a **technique** reference (design tokens, grouped Settings, state-driven UI, motion with meaning).  
**Do not** copy its networking branding, colours, or product identity.  
If a cited Zenvyra path is missing, report and stop—do not invent it.

## Delivery

When implementing: inspect tip → list real files → complete the change → give full file contents with repo-relative paths when the owner asks → note manual steps (e.g. uninstall for icon cache).
