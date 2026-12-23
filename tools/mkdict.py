"""Build compact word lists (one word per line, most frequent first) for app assets."""
import re, sys, os
src, out = sys.argv[1], sys.argv[2]
os.makedirs(out, exist_ok=True)

def clean(words, pat, limit):
    seen, res = set(), []
    for w in words:
        w = w.strip().lower()
        if not w or w in seen or not re.fullmatch(pat, w) or len(w) < 2 and w not in ('a','i','u','o','e','y','и','в','с','к','у','я','о','а'):
            continue
        seen.add(w); res.append(w)
        if len(res) >= limit: break
    return res

def hermit(lang):
    with open(f'{src}/{lang}.txt', encoding='utf-8') as f:
        return [l.split(' ')[0] for l in f]

specs = {
    'en': (r"[a-z']+", 20000),
    'ru': (r"[а-яё]+", 25000),
    'tr': (r"[a-zçğıöşü]+", 25000),
    'de': (r"[a-zäöüß]+", 25000),
    'fr': (r"[a-zàâæçéèêëîïôœùûüÿ']+", 20000),
    'es': (r"[a-záéíñóúü]+", 20000),
}
for lang, (pat, lim) in specs.items():
    ws = clean(hermit(lang), pat, lim)
    open(f'{out}/{lang}.txt', 'w', encoding='utf-8').write('\n'.join(ws) + '\n')
    print(lang, len(ws))

# Kazakh from multilingual list
kk = clean(open(f'{src}/w_kk.txt', encoding='utf-8').read().split(), r"[а-яёәіңғүұқөһ]+", 6000)
open(f'{out}/kk.txt', 'w', encoding='utf-8').write('\n'.join(kk) + '\n'); print('kk', len(kk))

# Uzbek lists come from uz_corpus.py + mkuz.py.
