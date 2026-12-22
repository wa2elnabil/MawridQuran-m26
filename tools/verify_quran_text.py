#!/usr/bin/env python3
"""Verify exact Quran text, source Tajweed offsets, layout mapping, and Room DB."""
import gzip, json, sqlite3
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
RAW = ROOT / "app/src/main/res/raw"
ASSETS = ROOT / "app/src/main/assets"
UPSTREAM = ROOT / "tools/upstream"
def gz(path):
    with gzip.open(path, "rt", encoding="utf-8") as f: return json.load(f)
source_quran = gz(UPSTREAM / "quran.json.gz")
source_ann = gz(UPSTREAM / "tajweed-annotations.json.gz")
text = gz(RAW / "engine_hafs_text.gz")
layout = gz(RAW / "engine_hafs_layout.gz")
tajweed = gz(RAW / "engine_hafs_tajweed.gz")
canonical = []
for surah in source_quran:
    for ayah in surah["ayahs"]:
        canonical.append({"s": surah["id"], "a": ayah["id"], "t": ayah["textArabic"]})
assert len(canonical) == len(text) == len(layout) == len(tajweed) == 6236
assert text == canonical, "PACKAGED QURAN TEXT DIFFERS FROM UPSTREAM textArabic"
assert len(source_ann) == len(tajweed)
span_count = 0
word_count = 0
for i, (src, lay, ann_src, ann) in enumerate(zip(canonical, layout, source_ann, tajweed)):
    key = (src["s"], src["a"])
    assert (lay["s"], lay["a"]) == key
    assert (ann_src["surah"], ann_src["ayah"]) == key
    expected_ann = {"s": ann_src["surah"], "a": ann_src["ayah"], "n": [
        {"s": n["start"], "e": n["end"], "r": n["rule"]} for n in ann_src["annotations"]]}
    assert ann == expected_ann, f"TAJWEED ANNOTATIONS DIFFER FROM UPSTREAM at {key}"
    t = src["t"]
    cursor = 0
    assert lay["w"]
    for word in lay["w"]:
        if cursor < len(t) and t[cursor] == " ": cursor += 1
        assert word and t.startswith(word, cursor), (key, repr(word), cursor)
        cursor += len(word)
        if cursor < len(t) and t[cursor] == " ": cursor += 1
    assert cursor == len(t), (key, cursor, len(t))
    word_count += len(lay["w"])
    for n in ann["n"]:
        assert 0 <= n["s"] < n["e"] <= len(t), (key, n, len(t))
        span_count += 1
assert word_count == 77429, word_count
assert span_count == 113611, span_count
# DB values must be byte-for-byte identical to upstream text.
db = sqlite3.connect(ASSETS / "quran_hafs.db")
rows = db.execute("SELECT surah_id, ayah_number, text_uthmani FROM ayahs ORDER BY id").fetchall()
assert len(rows) == 6236
for (s, a, stored), src in zip(rows, canonical):
    assert (s, a) == (src["s"], src["a"])
    assert stored == src["t"], (s, a)
db.close()
# Existing 604-page line table remains valid against the independent layout token counts.
raw = (ASSETS / "madani_lines.bin").read_bytes()
if raw[:2] == b"\x1f\x8b": raw = gzip.decompress(raw)
pages = json.loads(raw.decode("utf-8"))["pages"]
assert len(pages) == 604
word_counts = {(x["s"], x["a"]): len(x["w"]) for x in layout}
keys = [(x["s"], x["a"]) for x in canonical]
key_index = {key: i for i, key in enumerate(keys)}
for page_no, page in enumerate(pages, 1):
    for line in page:
        if line[0] != "t": continue
        s1, a1, w1, s2, a2, w2 = line[1:]
        assert key_index[(s1, a1)] <= key_index[(s2, a2)]
        assert 1 <= w1 <= word_counts[(s1, a1)], (page_no, line)
        assert 1 <= w2 <= word_counts[(s2, a2)], (page_no, line)
print("PASS: all 6,236 packaged ayahs exactly equal upstream quran.json textArabic")
print("PASS: all 113,611 Tajweed annotations exactly equal upstream annotation data")
print("PASS: 77,429 layout tokens map onto exact source strings; DB text exact; 604 pages valid")
