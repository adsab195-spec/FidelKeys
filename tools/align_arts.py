#!/usr/bin/env python3
"""
Makes the framed emoji arts in EmojiArts.kt line up into clean rectangles.

Every line gets the same visual width: the border / filler emoji are repeated and the leftover space is padded
with em/en spaces on both sides of the text. Pure emoji pictures (hearts, flags, pixel art) are left alone.
Edit the arts in tools/EmojiArts.source.kt (any rough layout), then run:
  python3 tools/align_arts.py tools/EmojiArts.source.kt app/src/main/java/app/fidelkeys/ui/EmojiArts.kt
Widths are estimates in "em" (emoji ~1.2, Amharic letter ~1.0, Latin letters ~0.3-0.8); tweak EMOJI_W if your phone differs.
"""
import re, sys, math

EMOJI_W = 1.2
SP = 0.28          # ordinary space
EM_SP, EN_SP = "\u3000", "\u2002"   # 1.0 and 0.5 wide fillers
BMP_EMOJI = set("⭐⬜⬛✅❌⚡☕⛪⛅❓❗➕➖⏰⏳⌛⌚⛄⛳⛵⛔⏩⏪⭕✨⚓⚽⚾☔♿✊✋✌☝✏✝☪❤✂✈✉♥☀☁☃☘☠☹☺⚠⚫⚪⏸⏹⏺▶◀⬅⬆⬇➡↔🔝")
NARROW = set("iljtfI.,;:!|'`()[]/\\ ")
WIDE = set("mwMW@")

def is_emoji_cp(cp, nxt):
    if cp >= 0x1F000: return True
    if nxt == 0xFE0F: return True
    return chr(cp) in BMP_EMOJI

def tokenize(s):
    """-> list of (text, width, is_emoji)"""
    cps = [ord(c) for c in s]; out = []; i = 0
    while i < len(cps):
        cp = cps[i]; nxt = cps[i + 1] if i + 1 < len(cps) else 0
        if 0x1F1E6 <= cp <= 0x1F1FF and 0x1F1E6 <= nxt <= 0x1F1FF:
            out.append((chr(cp) + chr(nxt), EMOJI_W, True)); i += 2; continue
        if is_emoji_cp(cp, nxt):
            j = i + 1
            while j < len(cps):
                c = cps[j]
                if c in (0xFE0F, 0x20E3) or 0x1F3FB <= c <= 0x1F3FF: j += 1
                elif c == 0x200D and j + 1 < len(cps): j += 2
                else: break
            out.append(("".join(map(chr, cps[i:j])), EMOJI_W, True)); i = j; continue
        ch = chr(cp)
        if ch == EM_SP: w = 1.0
        elif ch == EN_SP: w = 0.5
        elif ch == " ": w = SP
        elif 0x1200 <= cp <= 0x139F: w = 1.0
        elif ch in NARROW: w = 0.28
        elif ch in WIDE: w = 0.85
        elif ch.isupper(): w = 0.66
        elif ch.isascii(): w = 0.55
        else: w = 1.0
        out.append((ch, w, False)); i += 1
    return out

def width(toks): return sum(t[1] for t in toks)
def text(toks): return "".join(t[0] for t in toks)
def has_letters(toks): return any((not e) and (t.isalnum() or 0x1200 <= ord(t[0]) <= 0x139F) for t, _, e in toks)

def pad_chars(half_units):
    return EM_SP * (half_units // 2) + EN_SP * (half_units % 2)

def split(toks):
    i = 0
    while i < len(toks) and toks[i][2]: i += 1
    j = len(toks)
    while j > i and toks[j - 1][2]: j -= 1
    pre, mid, suf = toks[:i], toks[i:j], toks[j:]
    while mid and mid[0][0] in (" ", EM_SP, EN_SP): mid = mid[1:]
    while mid and mid[-1][0] in (" ", EM_SP, EN_SP): mid = mid[:-1]
    return pre, mid, suf

def align(art):
    lines = art.split("\n")
    if len(lines) < 2 or "ᐠ" in art: return art
    rows = [tokenize(l.strip(" \u3000\u2002")) if l.strip() else [] for l in lines]
    letters = any(has_letters(r) for r in rows)
    if not letters:   # a picture: only turn indentation into proper spaces
        out = []
        for l in lines:
            n = len(l) - len(l.lstrip(" "))
            out.append(pad_chars(round(n * EMOJI_W / 2 / 0.5)) + l.lstrip(" ").replace(" ", EM_SP))
        return "\n".join(out)
    kinds = []   # 'pure' | 'framed' | 'plain'
    for r in rows:
        pre, mid, suf = split(r)
        if not mid: kinds.append("pure")
        elif pre and suf: kinds.append("framed")
        else: kinds.append("plain")
    # target width, in emoji cells
    need = 0.0
    for r, k in zip(rows, kinds):
        pre, mid, suf = split(r)
        if k == "pure": need = max(need, width(r))
        elif k == "framed": need = max(need, width(pre) + width(suf) + width(mid) + 1.0)   # >= 1 em of breathing room
        else: need = max(need, width(mid) + 1.0)
    N = math.ceil(need / EMOJI_W - 1e-9)
    T = N * EMOJI_W
    out = []
    for r, k in zip(rows, kinds):
        pre, mid, suf = split(r)
        if k == "pure":
            cells = [t[0] for t in r]
            while len(cells) < N:                     # grow from the middle so borders stay symmetric
                cells.insert(len(cells) // 2, cells[len(cells) // 2]); 
            out.append("".join(cells))
        elif k == "framed":
            base = width(pre) + width(suf) + width(mid)
            best = None
            for extra in range(0, N + 1):
                rest = T - base - 2 * extra * EMOJI_W
                h = round(rest / 0.5)                 # total half-em units to spread over both sides
                if h < 2: continue
                err = abs(rest - h * 0.5)
                if best is None or err < best[0] - 1e-6 or (abs(err - best[0]) <= 1e-6 and extra > best[1]):
                    best = (err, extra, h)
            _, extra, h = best
            left = text(pre)[0:0] + pre[0][0] * extra + text(pre)
            right = text(suf) + suf[-1][0] * extra
            out.append(left + pad_chars(h - h // 2) + text(mid) + pad_chars(h // 2) + right)
        else:
            rest = T - width(mid)
            h = max(round(rest / 0.5), 0)
            out.append(pad_chars(h - h // 2) + text(mid) + pad_chars(h // 2))
    return "\n".join(out)

def main(path, dest):
    src = open(path, encoding="utf8").read()
    new = re.sub(r'"""\n(.*?)\n?"""', lambda m: '"""\n' + align(m.group(1)) + '\n"""', src, flags=re.S)
    open(dest, "w", encoding="utf8").write(new)

if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
