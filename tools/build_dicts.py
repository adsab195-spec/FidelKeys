#!/usr/bin/env python3
"""
Builds FidelKeys' prediction dictionaries from the open Amharic lexical data.

    python3 tools/build_dicts.py --ge-ez <data-master dir> --dicts <dictionaries-master dir>

Inputs (all optional; whatever is found is used):
  --ge-ez   Ge'ez Frontier Foundation "data-master" (KBT, DTW, Amsalu, NMSU-Say, Armbruster/Bender-Fulas verbs,
            abbreviations, homonyms, Mesfin Lessanu)
  --dicts   "dictionaries-master" (Academy science & technology, Amharic-Tigrinya-English, professional terms)

Outputs (app/src/main/assets/dict/):
  am_words.txt    word frequency          (seed list from tools/seed is merged in, so everyday words keep their rank)
  am_bigrams.txt  previous next count     (from the KBT definition/example prose)
  en_words.txt    word frequency          (seed + English headwords of the bilingual dictionaries)

Frequencies are NOT from chat text: no such corpus is in the sources. They come from KBT's ~600k words of definition and
example prose (real usage counts) plus a small bonus for being a headword or a conjugated verb form. Re-run whenever the
sources or the seed lists change; output is deterministic.
"""
import argparse, collections, csv, io, math, os, re, sys, zipfile

ETH = re.compile(r'[\u1200-\u1359]+')
SENT_BREAK = re.compile(r'[\u1362\u1367\u1368\n.!?]|\u1361\u1361')   # ። ፧ ፨ newline . ! ?  and the old ፡፡ full stop
HEAD_BONUS = 4      # a headword counts as this many prose occurrences
VERB_BONUS = 3      # a conjugated verb form
MIN_BIGRAM = 2
PER_PREV = 8
MAX_AM_WORDS = 140_000


def norm_am(w: str) -> str:
    """KBT is written in the older orthography: ኸ-series (ኾነ, ኹሉ) where modern text uses ሀ-series (ሆነ, ሁሉ)."""
    out = []
    for ch in w:
        c = ord(ch)
        if 0x12B8 <= c <= 0x12BF:
            c -= 0x12B8 - 0x1200
        out.append(chr(c))
    return ''.join(out)


def words(text: str):
    text = text.replace('\u135F', '')          # combining gemination mark would split words
    return [norm_am(w) for w in ETH.findall(text)]


def read(path):
    return open(path, encoding='utf-8-sig', errors='replace').read()


def zread(zpath, name_part=None):
    with zipfile.ZipFile(zpath) as z:
        n = next(i for i in z.namelist() if name_part is None or name_part in i)
        return z.read(n).decode('utf-8-sig', errors='replace')


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--ge-ez'); ap.add_argument('--dicts')
    ap.add_argument('--out', default=os.path.join(os.path.dirname(__file__), '..', 'app', 'src', 'main', 'assets', 'dict'))
    a = ap.parse_args()
    seed = os.path.join(os.path.dirname(__file__), 'seed')

    prose = collections.Counter()     # running-text counts
    head = collections.Counter()      # headword / verb-form bonus
    sentences = []                    # for bigrams
    stats = collections.OrderedDict()

    def add_prose(text, label):
        n = 0
        for chunk in SENT_BREAK.split(text):
            ws = words(chunk)
            if not ws: continue
            prose.update(ws); sentences.append(ws); n += len(ws)
        stats[label] = n

    def add_head(ws, bonus, label, minlen=2):
        n = 0
        for w in ws:
            if len(w) >= minlen:
                head[w] += bonus; n += 1
        stats[label] = stats.get(label, 0) + n

    g = a.ge_ez
    if g:
        am = os.path.join(g, 'amharic')
        # --- KBT: columns = headword | phrase | POS | definition/example
        kbt = os.path.join(am, 'dictionaries', 'KBT', 'KBT-20071115.zip')
        if os.path.exists(kbt):
            body, heads = [], []
            for line in zread(kbt).split('\n'):
                f = line.split('\t')
                if f[0] and f[0] != '+': heads.append(f[0])
                if len(f) > 1 and f[1]: heads.append(f[1])
                if len(f) > 3: body.append(f[3])
            add_prose('\n'.join(body), 'KBT prose')
            add_head([w for h in heads for w in words(h)], HEAD_BONUS, 'KBT headwords/phrases')
        # --- Mesfin Lessanu (prose-like definitions with examples)
        mx = os.path.join(am, 'dictionaries', 'Mesfin-Lessanu', 'YeAmarignaMetseheitQalat-MesfinLisanu.xlsx')
        if os.path.exists(mx):
            try:
                import openpyxl
                ws = openpyxl.load_workbook(mx, read_only=True).active
                add_prose('\n'.join(' '.join(str(c) for c in r if c) for r in ws.iter_rows(values_only=True)), 'Mesfin Lessanu')
            except Exception as e:
                print('skip Mesfin xlsx:', e, file=sys.stderr)
        # --- DTW + Amsalu (headword in first non-'+' column; entries are one per line)
        for label, z in (('DTW', 'dictionaries/DTW/DTW-2Columns-20071118.zip'), ('Amsalu', 'dictionaries/AA/Amsalu-3Columns-20071115.zip')):
            p = os.path.join(am, *z.split('/'))
            if not os.path.exists(p): continue
            for line in zread(p).split('\n'):
                f = line.split('\t')
                cell = f[0] if f[0] not in ('', '+') else (f[1] if len(f) > 1 else '')
                cell = re.sub(r'\([^)]*\)', ' ', cell)           # (ሀ) style notes
                add_head(words(cell), HEAD_BONUS, label + ' headwords', minlen=2)
        # --- NMSU-Say: tab files, headword first, '፡' joins compound parts
        nm = os.path.join(am, 'dictionaries', 'nmsu-say')
        if os.path.isdir(nm):
            for fn in sorted(os.listdir(nm)):
                for line in read(os.path.join(nm, fn)).split('\n'):
                    add_head(words(line.split('\t')[0]), HEAD_BONUS, 'NMSU-Say headwords')
        # --- verbs: every conjugated form is a usable word
        vdir = os.path.join(am, 'verbs')
        for fn in ('ArmbrusterVerbs-20070120.txt', 'ArmbrusterVerbs-Geminated-20081118.txt', 'Bender-Fulas-20070806.txt'):
            p = os.path.join(vdir, fn)
            if not os.path.exists(p): continue
            for line in read(p).split('\n'):
                if line.startswith('#'): continue
                for cell in line.split('\t')[:9]:
                    for alt in cell.split(','):
                        alt = alt.strip()
                        forms = [alt]
                        m = re.match(r'\[(.)\](.*)', alt)       # [እ]ረጨ  -> እረጨ and ረጨ
                        if m: forms = [m.group(1) + m.group(2), m.group(2)]
                        for f in forms: add_head(words(f), VERB_BONUS, 'verb forms')
        # --- abbreviations: expansions are ordinary words; homonym lists: both spellings are valid
        for fn, label in (('abbreviations/Lingua-AM-Abbreviate-19990516.txt', 'abbreviation expansions'),
                          ('homonyms/GirmaGetahun-Homonyms-20071124.txt', 'homonym spellings')):
            p = os.path.join(am, *fn.split('/'))
            if os.path.exists(p):
                for line in read(p).split('\n'):
                    cells = line.split('\t')
                    add_head(words(' '.join(cells[1:] if 'abbrev' in label else cells)), HEAD_BONUS, label)

    d = a.dicts
    en = collections.Counter()
    if d:
        def eng(tok): return re.fullmatch(r"[a-z][a-z']+", tok) is not None
        p = os.path.join(d, 'Amharic Tigrinya English Dictionary.txt')
        if os.path.exists(p):
            for i, line in enumerate(read(p).split('\n')):
                f = line.split('\t')
                if i and f and eng(f[0].strip().lower()): en[f[0].strip().lower()] += 8
                if len(f) > 3: add_head(words(f[3]), HEAD_BONUS, 'Amh-Tig-Eng Amharic column')
        for fn, w in (('Academy of Ethiopian Languages - Science and Technology Dictionary.txt', 3), ('Professional Terms Amharic English.txt', 3)):
            p = os.path.join(d, fn)
            if not os.path.exists(p): continue
            for line in read(p).split('\n'):
                f = line.split('\t')
                if f and eng(f[0].strip().lower()): en[f[0].strip().lower()] += w
                if len(f) > 2 and fn.startswith('Academy'): add_head(words(f[2]), HEAD_BONUS, 'Academy S&T Amharic terms')
                elif len(f) > 1 and fn.startswith('Professional'): add_head(words(f[1]), HEAD_BONUS, 'Professional terms Amharic')

    # ---- Amharic words
    seed_am = {}
    for line in read(os.path.join(seed, 'am_words.txt')).split('\n'):
        t = line.split()
        if len(t) >= 1 and not t[0].startswith('#'): seed_am[t[0]] = int(t[1]) if len(t) > 1 else 1
    score = collections.Counter()
    for w, c in prose.items(): score[w] += c
    for w, c in head.items(): score[w] += c
    freq = {w: max(1, int(10 * math.sqrt(s))) for w, s in score.items()}     # compress; 9,800 -> ~990
    # prune the rarest single-use tokens first if over budget (prose-once tokens that are not headwords/forms)
    ranked = sorted(freq.items(), key=lambda kv: (-kv[1], kv[0]))
    keep = dict(ranked[:MAX_AM_WORDS])
    for w, f in seed_am.items(): keep[w] = keep.get(w, 0) + f
    with open(os.path.join(a.out, 'am_words.txt'), 'w', encoding='utf-8', newline='\n') as f:
        f.write('# word frequency  (generated by tools/build_dicts.py; do not edit, edit tools/seed instead)\n')
        for w, v in sorted(keep.items(), key=lambda kv: (-kv[1], kv[0])): f.write(f'{w} {v}\n')

    # ---- Amharic bigrams (only between kept words)
    big = collections.defaultdict(collections.Counter)
    for ws in sentences:
        for x, y in zip(ws, ws[1:]):
            if x in keep and y in keep: big[x][y] += 1
    seed_big = collections.defaultdict(collections.Counter)
    for line in read(os.path.join(seed, 'am_bigrams.txt')).split('\n'):
        t = line.split()
        if len(t) >= 2 and not t[0].startswith('#'): seed_big[t[0]][t[1]] += int(t[2]) if len(t) > 2 else 1
    nb = 0
    with open(os.path.join(a.out, 'am_bigrams.txt'), 'w', encoding='utf-8', newline='\n') as f:
        f.write('# previous next count  (generated by tools/build_dicts.py)\n')
        for x in sorted(set(big) | set(seed_big)):
            c = collections.Counter({y: n for y, n in big.get(x, {}).items() if n >= MIN_BIGRAM})
            for y, n in seed_big.get(x, {}).items(): c[y] += n * 10     # hand-written seed pairs outrank corpus pairs
            for y, n in c.most_common(PER_PREV): f.write(f'{x} {y} {n}\n'); nb += 1

    # ---- English
    seed_en = {}
    for line in read(os.path.join(seed, 'en_words.txt')).split('\n'):
        t = line.split()
        if len(t) >= 1 and not t[0].startswith('#'): seed_en[t[0].lower()] = int(t[1]) if len(t) > 1 else 1
    out_en = dict(en)
    for w, v in seed_en.items(): out_en[w] = out_en.get(w, 0) + v
    with open(os.path.join(a.out, 'en_words.txt'), 'w', encoding='utf-8', newline='\n') as f:
        f.write('# word frequency  (seed + dictionary headwords; generated by tools/build_dicts.py)\n')
        for w, v in sorted(out_en.items(), key=lambda kv: (-kv[1], kv[0])): f.write(f'{w} {v}\n')

    print('source token counts:'); [print(f'  {k:34s}{v:>9,}') for k, v in stats.items()]
    print(f'am_words: {len(keep):,} (from {len(freq):,} distinct)   am_bigrams: {nb:,}   en_words: {len(out_en):,}')


if __name__ == '__main__':
    main()
