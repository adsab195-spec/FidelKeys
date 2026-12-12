#!/usr/bin/env python3
"""Builds app/src/main/assets/dict/emoji.tsv from the emojibase-data npm package (Unicode CLDR names + keywords).

    npm i emojibase-data@16
    python3 tools/build_emoji.py node_modules/emojibase-data

Line format (tab separated, ordered like the Unicode emoji chart):  emoji <TAB> name <TAB> space-separated keywords
Skin-tone variants are left out (the base emoji is enough for a suggestion); the "component" group (swatches) is skipped.
"""
import json, re, sys, pathlib

src = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else "node_modules/emojibase-data")
data = json.load(open(src / "en" / "data.json", encoding="utf-8"))
short = {}
for f in ("github.json", "iamcal.json", "cldr.json"):
    p = src / "en" / "shortcodes" / f
    if p.exists():
        for k, v in json.load(open(p, encoding="utf-8")).items():
            short.setdefault(k, []).extend(v if isinstance(v, list) else [v])

def toks(s):
    return [t for t in re.split(r"[^0-9a-z+']+", s.lower().replace("_", " ")) if t]

rows = []
for e in sorted(data, key=lambda x: x.get("order", 10**9)):
    if e.get("group") == 2 or not e.get("emoji"):
        continue
    kw = []
    for t in e.get("tags", []) + short.get(e["hexcode"], []):
        kw += toks(t)
    name = e["label"].lower().replace(":", "").strip()
    kw = [k for k in dict.fromkeys(kw) if k not in toks(name)]
    rows.append(f"{e['emoji']}\t{name}\t{' '.join(kw)}")

out = "\n".join(rows) + "\n"
for dest in ("app/src/main/assets/dict/emoji.tsv",):
    pathlib.Path(dest).parent.mkdir(parents=True, exist_ok=True)
    pathlib.Path(dest).write_text(out, encoding="utf-8")
print(len(rows), "emoji,", len(out.encode()) // 1024, "KB")
