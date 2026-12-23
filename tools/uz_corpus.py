"""Counts Uzbek words and word pairs in plain text and a Wikipedia dump.

usage: uz_corpus.py OUT_DIR uzwiki.xml.bz2 text1.gz [text2.gz ...]
Writes wiki.tsv / talk.tsv (word, lower-case count, capitalised count) and
wiki2.tsv / talk2.tsv (word, next word, count). Only counts leave this script.
"""
import bz2, gzip, html, os, re, sys
from collections import Counter
from multiprocessing import Pool

APOS = "'`ʻʼ‘’´"
TOKEN = re.compile(rf"[A-Za-z]+(?:[{APOS}][A-Za-z]+)*[{APOS}]?|[.,;:!?()«»\"\d]+")
LIMIT = 1_100_000_000  # decompressed bytes of the dump that are read

def norm(w):
    w = re.sub(rf"([oOgG])[{APOS}]", r"\1ʻ", w)
    w = re.sub(rf"(?<![oOgG])[{APOS}]", "ʼ", w)
    return w.rstrip("ʼ")

def clean(line):
    line = re.sub(r"\[\[(?:[^\]|]*\|)?([^\]|]*)\]\]", r"\1", line)
    line = re.sub(r"\{\{[^{}]*\}\}|<ref[^>]*/>|<ref.*?</ref>|<[^>]+>|\[https?\S*|https?\S+", " ", line)
    return line.replace("'''", "").replace("''", "")

def shape(line):
    """A line without names and numbers: equal shapes are bot-made copies."""
    return hash(re.sub(r"\b[A-Z]\S*|\d+", "", line))

def count(args):
    lines, wiki = args
    low, cap, two = Counter(), Counter(), Counter()
    seen = set()
    for line in lines:
        if wiki:
            line = html.unescape(line)
            if line[:1] in "|!{}*#=:;<[ " or line.count(" ") < 6 or "|" in line and "[[" not in line: continue
            line = clean(line)
            h = shape(line)
            if h in seen: continue
            seen.add(h)
        prev = ""
        start = True
        for t in TOKEN.findall(line):
            if not t[0].isalpha():
                prev = ""
                start = start or t[-1] in ".!?"
                continue
            w = norm(t); l = w.lower()
            if w == l or start and not w[1:2].isupper(): low[l] += 1
            else: cap[l] += 1
            if prev: two[prev, l] += 1
            prev = l; start = False
    return low, cap, two, seen

def chunks(path):
    with bz2.open(path, "rb") as f:
        n = 0
        while n < LIMIT:
            b = f.readlines(24_000_000)
            if not b: break
            n += sum(map(len, b))
            yield [x.decode("utf-8", "ignore").strip() for x in b], True

def save(out, name, low, cap, two, m1, m2):
    with open(f"{out}/{name}.tsv", "w", encoding="utf-8") as f:
        for w in sorted(set(low) | set(cap), key=lambda w: -low[w] - cap[w]):
            if low[w] + cap[w] >= m1: f.write(f"{w}\t{low[w]}\t{cap[w]}\n")
    with open(f"{out}/{name}2.tsv", "w", encoding="utf-8") as f:
        for (a, b), n in two.most_common():
            if n < m2: break
            f.write(f"{a}\t{b}\t{n}\n")

if __name__ == "__main__":
    out, dump, *small = sys.argv[1:]
    os.makedirs(out, exist_ok=True)
    talk = [l.strip() for p in small for l in gzip.open(p, "rt", encoding="utf-8")]
    l, c, t, _ = count((list(dict.fromkeys(talk)), False))
    save(out, "talk", l, c, t, 1, 2)
    low, cap, two = Counter(), Counter(), Counter()
    with Pool(3) as pool:
        for i, (l, c, t, _) in enumerate(pool.imap_unordered(count, chunks(dump))):
            low.update(l); cap.update(c); two.update(t)
            if i % 8 == 7: two = Counter({k: v for k, v in two.items() if v > 1})
    save(out, "wiki", low, cap, two, 3, 8)
    print("words", len(low), "tokens", sum(low.values()))
