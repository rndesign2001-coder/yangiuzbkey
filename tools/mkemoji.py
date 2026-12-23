"""Emoji search words: mkemoji.py cldr_annotations_uz.json cldr_derived_uz.json emoji-test.txt ASSETS_DIR"""
import json, re, sys
a, b, test, assets = sys.argv[1:5]
an = {**json.load(open(b))["annotationsDerived"]["annotations"], **json.load(open(a))["annotations"]["annotations"]}
EXTRA = {"😂": "kulgi kulish", "🤣": "kulgi kulish", "😀": "kulgi quvonch", "😍": "sevgi oshiq", "🥰": "sevgi", "😭": "yigʻi yigʻlash", "😢": "yigʻi xafa", "😡": "jahl gʻazab",
  "❤️": "yurak sevgi muhabbat", "💔": "yurak singan", "👍": "zoʻr yaxshi layk", "👎": "yomon dislayk", "🙏": "rahmat iltimos duo", "👏": "qarsak", "🤝": "qoʻl berish kelishuv",
  "🎂": "tort tugʻilgan kun", "🎉": "bayram tabrik", "🎁": "sovgʻa", "🌹": "gul atirgul", "💐": "gul guldasta", "🔥": "olov zoʻr", "⭐": "yulduz", "☀️": "quyosh", "🌙": "oy hilol",
  "❄️": "qor sovuq", "🌧️": "yomgʻir", "🍞": "non", "🍚": "guruch osh", "🍵": "choy", "☕": "qahva choy", "🍎": "olma", "🍉": "tarvuz", "🍇": "uzum", "🍋": "limon", "🥩": "goʻsht",
  "⚽": "futbol toʻp", "🏠": "uy", "🏫": "maktab", "🏥": "shifoxona", "🕌": "masjid", "🕋": "kaʼba", "📖": "kitob", "📚": "kitob", "💰": "pul", "💵": "pul dollar", "📱": "telefon",
  "💻": "kompyuter noutbuk", "🚕": "taksi", "🚗": "mashina", "🚌": "avtobus", "✈️": "samolyot", "⏰": "soat budilnik", "✅": "ha tayyor bajarildi", "❌": "yoʻq xato", "❓": "savol",
  "🇺🇿": "oʻzbekiston uzbekistan bayroq", "🇷🇺": "rossiya", "🇰🇿": "qozogʻiston", "🇹🇷": "turkiya", "🇺🇸": "aqsh amerika", "🐱": "mushuk", "🐶": "it kuchuk", "🐑": "qoʻy", "🐴": "ot",
  "👶": "bola chaqaloq", "👨‍👩‍👧‍👦": "oila", "💍": "uzuk toʻy", "👰": "kelin toʻy", "💪": "kuch", "👋": "salom xayr", "😴": "uyqu", "🤒": "kasal", "💊": "dori", "🎵": "musiqa qoʻshiq"}
CYR = dict(zip("абвгдежзийклмнопрстуфхцчшъыьэюяёўқғҳ", "a b v g d e j z i y k l m n o p r s t u f x s ch sh _ i _ e yu ya yo o q g h".split()))
def words(s):
    s = re.sub(r"[ʻʼ‘’'`]", "", s.lower())
    s = "".join(CYR.get(c, c).replace("_", "") for c in s)
    return re.findall(r"[a-z0-9+]+", s)
english = {}
for l in open(test, encoding="utf-8"):
    m = re.match(r"[0-9A-F ]+; \S+\s+# (\S+) E[\d.]+ (.+)", l)
    if m: english[m[1]] = m[2]
out, n = [], 0
for l in open(f"{assets}/emoji.txt", encoding="utf-8"):
    if l.startswith("@") or not l.strip(): continue
    for e in l.split()[1:]:
        k = an.get(e) or an.get(e.replace("\ufe0f", "")) or {}
        n += bool(k)
        ws = words(EXTRA.get(e, "")) + [w for s in k.get("tts", []) + k.get("default", []) for w in words(s)] + words(english.get(e, ""))
        ws = list(dict.fromkeys(w for w in ws if len(w) > 1))
        if ws: out.append(f"{e}\t{' '.join(ws)}\n")
# Equal matches keep file order, so the popular ones go first.
first = {e: i for i, e in enumerate(["❤️", *EXTRA])}
out.sort(key=lambda l: first.get(l.split("\t")[0], 999))
open(f"{assets}/emoji_names.txt", "w", encoding="utf-8").write("".join(out))
print(len(out), "emoji,", n, "with Uzbek names")
