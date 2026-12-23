"""Builds the Uzbek word lists and starter word pairs in all three scripts.

usage: mkuz.py COUNTS_DIR ASSETS_DIR     (COUNTS_DIR comes from uz_corpus.py)
"""
import os, re, sys
from collections import Counter, defaultdict
counts, assets = sys.argv[1:3]
here = os.path.dirname(os.path.abspath(__file__))
SIZE, V = 60000, "aeiou"
read = lambda p: open(os.path.join(here, p), encoding="utf-8").read()

def tsv(name):
    for l in open(f"{counts}/{name}.tsv", encoding="utf-8"): yield l.rstrip("\n").split("\t")

wlow, wcap, talk = Counter(), Counter(), Counter()
for w, a, b in tsv("wiki"): wlow[w] = int(a); wcap[w] = int(b)
for w, a, b in tsv("talk"): talk[w] = int(a) + int(b)
WT, TT = sum(wlow.values()) + sum(wcap.values()), sum(talk.values())

base = [w for w in read("uz_words.txt").split() if not w.startswith("ʼ")]
base_set = set(base)
foreign = {w for l in ("en", "tr", "de", "fr", "es") for w in open(f"{assets}/dict/{l}.txt", encoding="utf-8").read().split()[:9000]}
BLOCK = set("sik siki sikay sikish sikaman jalab jalap qoʻtoq qotoq qoʻtogʻim om omi omini kot koʻt koʻti dalbayob gandon fohisha isqirt xaromi haromi".split())
SHAPE = re.compile(r"(?:[abdefhijklmnopqrstuvxyz]|gʻ?|ch|oʻ|ʼ)+")

def attested(w): return wlow[w] + wcap[w]
def possessed(w):
    """kitobi, jamoasi: already "his / its", takes no further possessive or plural."""
    return w.endswith("si") and attested(w[:-2]) > 20 or w.endswith("i") and attested(w[:-1]) > max(20, attested(w) / 8)
def noun(w): return sum(attested(w + s) >= 5 for s in ("ni", "ning", "lar", "da")) >= 2

bare = defaultdict(lambda: ("", 0))
for w, n in wlow.items():
    k = w.replace("ʻ", "").replace("ʼ", "")
    if n > bare[k][1]: bare[k] = (w, n)

def good(w):
    if w in base_set: return w not in BLOCK and bool(SHAPE.fullmatch(w))
    n = attested(w)
    if w in BLOCK or not 2 <= len(w) <= 24 or not SHAPE.fullmatch(w) or re.search(r"(.)\1\1|oo|ee", w): return False
    if not re.search(r"[aeiou]", w) or len(w) == 2: return False
    best, m = bare[w.replace("ʻ", "").replace("ʼ", "")]
    if best != w and m > 8 * max(1, wlow[w]): return False            # written without its apostrophe
    for a, b in (("x", "h"), ("h", "x")):                               # xam / ham
        if a in w and any(wlow[w[:m.start()] + b + w[m.end():]] > 25 * max(1, n) for m in re.finditer(a, w)): return False
    if w in foreign and not noun(w) and talk[w] < 3: return False
    return True

score = Counter()
for w in set(wlow) | set(talk):
    n = attested(w)
    if n < 4 and talk[w] < 3 or not good(w): continue
    name = wcap[w] > wlow[w]
    if name and n < 150: continue
    score[w] = (0.12 if name else 0.35) * n / WT + 0.45 * talk[w] / TT
# Hand-ordered everyday words follow Zipf's law.
for i, w in enumerate(base):
    if good(w): score[w] += 0.05 / (i + 12)

# --- verbs: everyday forms that written text rarely has
def verb_forms(s):
    c = s[-1] not in V
    a, ish, ib, ing = (s + "a", s + "ish", s + "ib", s + "ing") if c else (s + "y", s + "sh", s + "b", s + "ng")
    gan = s + ("kan" if s[-1] == "k" else "qan" if s[-1] == "q" else "gan")
    out = {}
    def add(weight, *ws):
        for w in ws: out[w] = max(out.get(w, 0), weight)
    for stem, k in ((s, 1.0), (s + "ma", .55)):
        neg = stem != s
        pres = stem + "y" if neg else a
        add(1.0 * k, *(stem + "di" + e for e in ("", "m", "ng", "k", "ngiz", "lar")))
        add(1.0 * k, *(pres + e for e in ("man", "san", "di", "miz", "siz", "dilar")))
        add(1.0 * k, *(stem + "yap" + e for e in ("man", "san", "ti", "miz", "siz")))
        add(.35 * k, *(stem + "yap" + e for e in ("tilar", "sizmi", "sanmi", "timi", "manmi")))
        add(.5 * k, *(stem + "sa" + e for e in ("", "m", "ng", "k", "ngiz", "lar")))
        add(.35 * k, stem + "dingizmi", stem + "dingmi", stem + "dimi", pres + "sizmi", pres + "sanmi", pres + "dimi", pres + "mizmi")
        g = stem + "gan" if neg else gan
        add(.6 * k, g, g + "man", g + "san", g + "siz", g + "miz")
        add(.25 * k, g + "da", g + "dan", g + "mi", g + "misiz", g + "lar", g + "ini", g + "im", g + "ingiz", g + "edi"[0:0] + "dek")
        add(.4 * k, stem + "sin", stem + "ng" if neg else ing, (stem + "ng" if neg else ing) + "lar", (stem + "ngiz" if neg else ing + "iz"))
        i = stem + "slik" if neg else ish
        add(.45 * k, i, i + "i", i + "ni", i + "ga", i + "im", i + "ing", i + "ingiz", i + "imiz", i + "dan")
    add(.9, s, ib); add(.5, s + "ma"); add(.5, s + "moq", s + "moqchi", s + "moqchiman", s + "moqchimisiz", s + "moqda", a + "y" if c else a, (a + "y" if c else a) + "lik", a + "yotgan" if c else a + "otgan")
    add(.3, s + "moqchimiz", s + "moqchisiz", ib + "di", ib + "man", ib + "siz", s + "guncha", s + "gin")
    return out

verbs = [v for v in dict.fromkeys(read("uz_verbs.txt").split()) if re.fullmatch(r"[a-zʻʼ]+", v)]
used = 0
for i, v in enumerate(verbs):
    # Only real verb stems: the corpora must know several of the stem's own forms.
    seen = sum(attested(v + e) + talk[v + e] > 2 for e in ("di", "gan", "gani", "sa", "ish", "sh", "ib", "b", "adi", "ydi", "moq", "ma", "madi"))
    if seen < 4: continue
    used += 1
    p = 0.0011 / (i / 6 + 8)
    for w, k in verb_forms(v).items():
        if w not in BLOCK: score[w] += p * k * 0.05

# --- nouns: "my / your / our" forms, rare in an encyclopedia
CASE_GA = {"k": "ka", "q": "qa"}
PRONOUN = set("men sen u biz siz ular bu shu oʻsha mana ana nima kim mening sening uning bizning sizning ularning meni seni uni bizni sizni ularni bular shular menga senga unga bunga bizga sizga bunda unda shunda bundan undan shundan har hech barcha hamma juda eng bilan uchun ham yoʻq emas".split())
def noun_forms(s, soft):
    c = s[-1] not in V
    st = s[:-1] + {"k": "g", "q": "gʻ"}[s[-1]] if soft else s
    im = [(st + "im", 1), (st + "ing", .6), (st + "ingiz", .8), (st + "imiz", .7)] if c else [(s + "m", 1), (s + "ng", .6), (s + "ngiz", .8), (s + "miz", .7)]
    for e, m in (("ni", 3), (CASE_GA.get(s[-1], "ga"), 3), ("da", 2.5), ("dan", 2.5), ("ning", 2.5)): yield s + e, m
    im += [(s + "larim", .5), (s + "laringiz", .4), (s + "larimiz", .4), (s + "lar", 1.2)]
    for w, k in im:
        yield w, k
        for e, m in (("ni", .6), ("ga", .5), ("da", .3), ("dan", .3), ("ning", .3)): yield w + e, k * m

for w, sc in sorted(score.items(), key=lambda x: -x[1])[:12000]:
    if len(w) < 3 or wcap[w] > wlow[w] or not noun(w) or possessed(w) or w in PRONOUN or re.search(r"(ni|ning|dan|ga|ka|qa|da|ib|im|ing|imiz|ingiz|lar|lari|larni|gan|moq|di)$", w): continue
    soft = w[-1] in "kq" and attested(w[:-1] + {"k": "g", "q": "gʻ"}[w[-1]] + "i") > attested(w + "i")
    for f, k in noun_forms(w, soft):
        if f not in BLOCK: score[f] += sc * 0.012 * k

everyday = [w for w in dict.fromkeys(read("uz_nouns.txt").split()) if SHAPE.fullmatch(w)]
for w in everyday:
    soft = len(re.findall("[aeiou]", w)) > 1 and w[-1] in "kq" and attested(w[:-1] + {"k": "g", "q": "gʻ"}[w[-1]] + "i") > attested(w + "i")
    score[w] += 4e-5
    for f, k in noun_forms(w, soft):
        if f not in BLOCK: score[f] += 4e-6 * k

words = [w for w, _ in score.most_common(SIZE)]
known = set(words)

# --- starter pairs
pairs = defaultdict(Counter)
for a, b, n in tsv("wiki2"): pairs[a][b] += 0.3 * int(n) / WT
for a, b, n in tsv("talk2"): pairs[a][b] += 0.6 * int(n) / TT
for i, l in enumerate(read("uz_phrases.txt").splitlines()):
    if l.strip():
        a, b = l.split(); pairs[a][b] += 1 - i / 1000
        for x in (a, b):
            if x not in known: known.add(x); words.append(x)
rank = {w: i for i, w in enumerate(words)}
nexts = []
for a in words[:12000]:
    tot = sum(pairs[a].values())
    top = [b for b, p in pairs[a].most_common(12) if b in known and b != a and p > .012 * tot and wcap[b] <= 3 * max(1, wlow[b])][:3]
    if top: nexts.append((a, top))

STEMS = {"sentabr": "сентябр", "oktabr": "октябр", "noyabr": "ноябр", "dekabr": "декабр", "yanvar": "январ", "fevral": "феврал",
    "aprel": "апрел", "iyun": "июн", "iyul": "июл", "sirk": "цирк", "sement": "цемент", "konsert": "концерт", "litsey": "лицей",
    "protsent": "процент", "protsess": "процесс", "ofitser": "офицер", "retsept": "рецепт", "stansiya": "станция", "poyezd": "поезд",
    "obyekt": "объект", "subyekt": "субъект"}
SOFT = set(list(STEMS)[:9])
MAP = [("tsiya", "ция"), ("yoʻ", "йў"), ("ye", "е"), ("oʻ", "ў"), ("gʻ", "ғ"), ("sh", "ш"), ("ch", "ч"), ("yo", "ё"), ("yu", "ю"), ("ya", "я"), ("ʼ", "ъ")]
MAP += list(zip("abdefghijklmnopqrstuvxyz", "абдефгҳижклмнопқрстувхйз"))
def to_cyr(w):
    for s in STEMS:
        if w.startswith(s): return STEMS[s] + ("ь" if s in SOFT and w == s else to_cyr_plain(w[len(s):], True))
    return to_cyr_plain(w, False)
def to_cyr_plain(w, inside):
    r, i = "", 0
    while i < len(w):
        if re.match(r"(?<=[sc])ʼh", w[i-1:i+2][1:]) or w[i] == "ʼ" and i and w[i-1] in "sc" and w[i+1:i+2] == "h": i += 1; continue
        a, b = next((a, b) for a, b in MAP if w.startswith(a, i))
        if a == "e" and i == 0 and not inside: b = "э"
        r += b; i += len(a)
    return r
def to_new(w): return re.sub("(?<=[sc])ʼ(?=h)", "", w.replace("oʻ", "ö").replace("gʻ", "ğ").replace("sh", "ş").replace("ch", "ç"))

os.makedirs(f"{assets}/next", exist_ok=True)
for id, f in (("uz_latn", str), ("uz_new", to_new), ("uz_cyrl", to_cyr)):
    open(f"{assets}/dict/{id}.txt", "w", encoding="utf-8").write("\n".join(dict.fromkeys(map(f, words))) + "\n")
    open(f"{assets}/next/{id}.txt", "w", encoding="utf-8").write("".join(f"{f(a)}\t{' '.join(map(f, b))}\n" for a, b in nexts))
print(len(words), "words,", len(nexts), "next-word entries,", used, "of", len(verbs), "verbs")
