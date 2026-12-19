#!/usr/bin/env python3
"""K7 noise layer for the K2 template generator (design docs/archive/k2-generator-design-01dec2026.md sections 6b and 12.7).

    noisify(text, protected, seed, asr=False) -> (noisy_text, ops)

Pure and deterministic: its own random.Random(seed), no global state, no hash(), no set-order dependence (every choice is made
from a sorted list). `ops` is the list of operation names applied (at most NOISE_LIMITS["max_ops_per_row"] = 2, each name once);
when it is empty the text is returned unchanged.

PROTECTED tokens (the caller's `protected` list, plus the design's built-in never-touch words: case markers, negation, tense words,
question words, conditions, who-pronouns, label words, time words, every {PLACEHOLDER}, every non-ASCII token) are never changed,
never moved, never merged with a neighbour and never dropped; the question mark stays. Every candidate edit is checked by an
invariance guard (protected-token sequence, question marks, amount value); a failing edit is discarded.

K7 operations (always on):
    spell_variant   own spelling variant of a non-protected word (own table below; rows with source != "own" are refused)
    drop_vowel      one interior vowel dropped from a non-protected word (hisaab -> hisab style)
    double_letter   one interior letter doubled in a non-protected word
    amount_swap     amount form swapped inside its value group (500 <-> paanch sau, 5000 <-> 5k <-> 5 hazar), value kept
    split_word      jazzcash -> jazz cash (own split table)
    join_words      baad mein -> baadmein (own split table, reversed)
ASR-style operations (asr=True only; section 12.7, the pool then holds both lists):
    asr_drop_word       a non-protected, non-number word dropped
    asr_merge_words     two ADJACENT non-protected words joined (never across a protected token or punctuation)
    asr_swap_words      two adjacent non-protected, non-number words swapped
    asr_number_mishear  number word replaced by an own phonetic mishearing that keeps its VALUE

All tables here are the project's OWN (invented), none copied from a dataset.

    python3 -I scripts/hudhud_k2_noise.py --self-test
"""
import hashlib
import random
import re
import subprocess
import sys
from functools import lru_cache

NOISE_LIMITS = {
    "max_ops_per_row": 2,       # plan K7 / design 6b: at most 2 operations per row
    "max_noisy_share": 0.30,    # plan K7: <= 30% of rows noisy, overall and per frame (the caller enforces; should_noise clamps)
    "asr_default": False,       # section 12.7: off by default
}

K7_OPS = ("spell_variant", "drop_vowel", "double_letter", "amount_swap", "split_word", "join_words")
ASR_OPS = ("asr_drop_word", "asr_merge_words", "asr_swap_words", "asr_number_mishear")

# ---------------------------------------------------------------------------------------------------------------- tables (own)
# Words never touched (design 6b "NEVER touched"). Lower case.
BUILTIN_PROTECTED = frozenset("""
ne ko se
nahi nahin na mat not no never
diya diye di liya liye li kiya dega degi dunga dungi denge lega lunga hai hain tha thi the hoga hogi lena dena lene dene milna
gave give given paid pay will would did got owe owes received
kya kitna kitne kab kaun did does how much
agar to if then
main maine mujhe usne unhon i me he she they
udhaar qarz baqi wasool wusool adaigi jama
kal aaj parso subah shaam raat pichle agle yesterday today tomorrow last next ago
nhi nai nahe naheen nahee kiye kia kya wapas vapas return returned lent lend borrowed borrow loan owed took take taken get
unhone unhon humne hum tum aap apne you him her them we us what kitni kitnay kisne kisko
""".split()) | frozenset("""
zyada ziada zyaada kam sabse sab aakhri akhri aakhari pichli pichla pichhla pichhli pichhle pichlay pichhlay guzishta guzashta
wada waada vada had shayad number nambar phone is hafta hafte haftay mahina mahine mahinay saal parsaal aj ajj tak shuru shuruat
becha bechi beche bika biki bike kharida kharide kharidi khareeda khatam hua hui hue huay raha rahe rahi deta dete wala wale wali waale
tadad ginti kis kise kin
most least highest lowest biggest smallest this week month year since start promise promised limit
when usually likely sold sell bought buy purchased was were has have many who count
bori maund mann seer ser litre ml packet bottle botal piece adad box dabba ton metre meter pair jora dozen darjan plate cylinder bag kg
bags packets bottles pieces boxes tons metres meters pairs dozens plates cylinders litres liters
""".split())
# GROUP words (WS3, 1 Dec 2026): the words that flip a label or an entity in the reading groups P, S, K and I (most/least,
# this/last span, sold/bought, how many/how much, a unit). Measured before this list existed (T28g with the word taken out):
# noise respelt "least" as "lest", "pichhle" as "pchhle" (the engine's LAST list has neither, so last month reads as this month)
# and "packets" as "pckets"; the ASR drop removed "ab" from "ab tak". Test T28g holds every one of them, and
# every word of the lexicon's window and unit rows (T34/T35 in the generator), under both noise modes.

# Two-word spans whose first word is also a filler: "ab tak" / "abhi tak" (up to now) must not lose "ab" to the ASR drop.
BUILTIN_PHRASES = (("ab", "tak"), ("abhi", "tak"))

# ASR drop/merge/swap may touch ONLY these filler and currency words (independent review 1 Dec 2026, critical: negation spellings
# such as "nhi", pronouns and tense words are label-bearing, so the ASR ops never choose a word outside this allow-list).
ASR_SAFE = frozenset("bhai yaar abhi ji sahab sahib please plz bas phir ab acha accha zara zaraa just rupay rupaye rupee paise paisay".split())

# Spelling variant groups (source: own). Every member of a group may replace another member.
OWN_VARIANT_GROUPS = (
    ("rupay", "rupaye", "rupee", "rupaey"),
    ("paise", "paisay", "pese", "paisey"),
    ("paisa", "pesa", "paysa"),
    ("par", "pe"),
    ("hisaab", "hisab", "hesab"),
    ("dukaan", "dukan"),
    ("theek", "thik", "teek"),
    ("kitaab", "kitab"),
    ("shukriya", "shukria"),
    ("bilkul", "bilkull"),
)

# Split / join pairs (source: own): joined form -> its two words.
OWN_SPLITS = (
    ("jazzcash", "jazz cash"),
    ("easypaisa", "easy paisa"),
    ("baadmein", "baad mein"),
    ("bankaccount", "bank account"),
    ("cashbook", "cash book"),
)

# Amount value groups: value -> forms (tuples of lower-case words). All forms of a group have the SAME value.
AMOUNT_FORMS = {
    100: (("100",), ("ek", "sau"), ("1", "sau"), ("one", "hundred")),
    200: (("200",), ("do", "sau"), ("2", "sau"), ("two", "hundred")),
    300: (("300",), ("teen", "sau"), ("3", "sau"), ("three", "hundred")),
    500: (("500",), ("paanch", "sau"), ("5", "sau"), ("five", "hundred")),
    1000: (("1000",), ("1k",), ("ek", "hazar"), ("ek", "hazaar"), ("1", "hazar"), ("one", "thousand")),
    2000: (("2000",), ("2k",), ("do", "hazar"), ("do", "hazaar"), ("2", "hazar"), ("two", "thousand")),
    5000: (("5000",), ("5k",), ("paanch", "hazar"), ("paanch", "hazaar"), ("5", "hazar"), ("five", "thousand")),
    10000: (("10000",), ("10k",), ("das", "hazar"), ("das", "hazaar"), ("10", "hazar"), ("ten", "thousand")),
}

# Number words (canonical spellings). Never dropped, swapped, merged or spelling-noised; only amount_swap and
# asr_number_mishear touch them.
NUMBER_WORDS = frozenset("""
ek do teen char chaar paanch chhe saat aath nau das gyarah barah bees tees chalis pachas sau hazar hazaar lakh
one two three four five six seven eight nine ten hundred thousand
""".split())

# ASR number-word mishearings: canonical word -> own phonetic misspellings. They keep the VALUE (they are spellings of the same
# number word, not other numbers): a value-changing mishearing would break T2/T12 "amount value equal".
OWN_MISHEAR = {
    "paanch": ("panch", "paach"),
    "hazar": ("hajar", "azar"),
    "hazaar": ("hajaar", "azaar"),
    "sau": ("sao", "sou"),
    "teen": ("theen", "tean"),
    "das": ("dus", "dass"),
    "chaar": ("chaar", "chaer"),
    "char": ("chaar", "chhar"),
    "aath": ("ath", "aat"),
    "chhe": ("chey", "che"),
    "nau": ("nao", "naou"),
    "lakh": ("lack", "lakkh"),
    "thousand": ("thousan", "tousand"),
    "hundred": ("hunderd", "handred"),
    "five": ("fiv", "phive"),
    "three": ("tree", "thri"),
}
for _k in ("chaar",):  # a mishearing may not equal its own source
    OWN_MISHEAR[_k] = tuple(v for v in OWN_MISHEAR[_k] if v != _k)

_REV_MISHEAR = {}
for _canon in sorted(OWN_MISHEAR):
    for _v in OWN_MISHEAR[_canon]:
        _REV_MISHEAR.setdefault(_v, _canon)

# ---------------------------------------------------------------------------------------------------------------- lookups
_FORM_VALUE = {}
for _val in sorted(AMOUNT_FORMS):
    for _f in AMOUNT_FORMS[_val]:
        _FORM_VALUE[_f] = _val

_PUNCT = r"[^A-Za-z0-9{}\u0080-\U0010ffff]*"
_TOK = re.compile("^(" + _PUNCT + ")(.*?)(" + _PUNCT + ")$", re.S)
_ALPHA = re.compile(r"[A-Za-z]+")
_VOWELS = "aeiou"


def _parse(tok):
    m = _TOK.match(tok)
    return m.group(1), m.group(2), m.group(3)


def _canon_num(word):
    w = word.lower()
    return _REV_MISHEAR.get(w, w)


def filter_own_variants(rows):
    """Keep only variant rows whose source is exactly 'own' (T19: dakshina / uci / blank never make a noisy row).
    rows: iterable of (form, variant, source). Returns a sorted list of (form, variant) pairs."""
    out = []
    for r in rows or ():
        if len(r) >= 3 and r[2] == "own" and r[0] and r[1]:
            out.append((str(r[0]).lower(), str(r[1]).lower()))
    return sorted(set(out))


def _variant_index(extra_rows):
    groups = {}
    for g in OWN_VARIANT_GROUPS:
        for w in g:
            groups.setdefault(w, set()).update(x for x in g if x != w)
    for a, b in filter_own_variants(extra_rows):
        if a != b:
            groups.setdefault(a, set()).add(b)
            groups.setdefault(b, set()).add(a)
    return {k: sorted(v) for k, v in groups.items()}


_BASE_VARIANTS = _variant_index(None)
_SPLIT_INDEX = {j: s for j, s in OWN_SPLITS}
_JOIN_INDEX = {s: j for j, s in OWN_SPLITS}


# ---------------------------------------------------------------------------------------------------------------- protection
class _Prot:
    def __init__(self, protected):
        self.single = set()
        self.multi = []
        for p in protected or ():
            words = [_parse(w)[1].lower() for w in str(p).split()]
            words = [w for w in words if w]
            if len(words) == 1:
                self.single.add(words[0])
            elif len(words) > 1:
                self.multi.append(tuple(words))
        self.multi.sort()


def _mask(tokens, prot):
    """True for every token that must not be touched."""
    n = len(tokens)
    m = [False] * n
    cores = []
    for i, t in enumerate(tokens):
        lead, core, trail = _parse(t)
        cl = core.lower()
        cores.append(cl)
        if (not core or not t.isascii() or "{" in t or "}" in t or cl in BUILTIN_PROTECTED or cl in prot.single
                or cl.endswith("n't") or cl.endswith("n’t")):
            m[i] = True
    for mw in prot.multi + list(BUILTIN_PHRASES):
        k = len(mw)
        for i in range(n - k + 1):
            if tuple(cores[i:i + k]) == mw:
                for j in range(i, i + k):
                    m[j] = True
    return m


def _prot_sequence(tokens, prot):
    m = _mask(tokens, prot)
    return [t for t, f in zip(tokens, m) if f]


def amount_signature(tokens):
    """Sequence of amount values / number words in a token list (value forms by table, others by canonical word)."""
    low = [_canon_num(_parse(t)[1]) for t in tokens]
    sig = []
    i = 0
    while i < len(low):
        if i + 1 < len(low) and (low[i], low[i + 1]) in _FORM_VALUE:
            sig.append(_FORM_VALUE[(low[i], low[i + 1])])
            i += 2
            continue
        if (low[i],) in _FORM_VALUE:
            sig.append(_FORM_VALUE[(low[i],)])
        elif low[i] in NUMBER_WORDS or any(c.isdigit() for c in low[i]):
            sig.append(low[i])
        i += 1
    return tuple(sig)


def _is_numberish(core):
    cl = _canon_num(core)
    return cl in NUMBER_WORDS or any(c.isdigit() for c in cl)


def _case_like(src, new):
    return new[:1].upper() + new[1:] if src[:1].isupper() else new


def _ok_word(tok, mask_i, allow_number=False):
    """A non-protected plain ASCII alphabetic word, no punctuation constraint (punctuation is kept by the op)."""
    if mask_i:
        return False
    core = _parse(tok)[1]
    if not _ALPHA.fullmatch(core):
        return False
    if not allow_number and _is_numberish(core):
        return False
    return True


# ---------------------------------------------------------------------------------------------------------------- operations
# Each op: (tokens, mask, rng, ctx) -> new token list or None. ctx = {"variants": index}.
def _op_spell_variant(tokens, mask, rng, ctx):
    sites = []
    for i, t in enumerate(tokens):
        if _ok_word(t, mask[i]) and _parse(t)[1].lower() in ctx["variants"]:
            sites.append(i)
    if not sites:
        return None
    i = rng.choice(sites)
    lead, core, trail = _parse(tokens[i])
    new = rng.choice(ctx["variants"][core.lower()])
    out = list(tokens)
    out[i] = lead + _case_like(core, new) + trail
    return out


def _op_drop_vowel(tokens, mask, rng, ctx):
    sites = []
    for i, t in enumerate(tokens):
        if _ok_word(t, mask[i]) and len(_parse(t)[1]) >= 5:
            core = _parse(t)[1]
            for j in range(1, len(core) - 1):
                if core[j].lower() in _VOWELS:
                    sites.append((i, j))
    if not sites:
        return None
    i, j = rng.choice(sites)
    lead, core, trail = _parse(tokens[i])
    out = list(tokens)
    out[i] = lead + core[:j] + core[j + 1:] + trail
    return out


def _op_double_letter(tokens, mask, rng, ctx):
    sites = []
    for i, t in enumerate(tokens):
        if _ok_word(t, mask[i]) and len(_parse(t)[1]) >= 4:
            core = _parse(t)[1]
            for j in range(1, len(core) - 1):
                if core[j] != core[j - 1] and core[j] != core[j + 1]:
                    sites.append((i, j))
    if not sites:
        return None
    i, j = rng.choice(sites)
    lead, core, trail = _parse(tokens[i])
    out = list(tokens)
    out[i] = lead + core[:j + 1] + core[j] + core[j + 1:] + trail
    return out


_EN_NUMBER_WORDS = frozenset("one two three four five six seven eight nine ten hundred thousand".split())


def _form_fits_lang(form, lang):
    """A written amount form fits a language when it is digits only, or its words belong to that language."""
    words = [w for w in form if not any(c.isdigit() for c in w)]
    if lang == "en":
        return all(w in _EN_NUMBER_WORDS for w in words)
    if lang == "ur-Latn":
        return not any(w in _EN_NUMBER_WORDS for w in words)
    return True


def _op_amount_swap(tokens, mask, rng, ctx):
    sites = []
    n = len(tokens)
    for i in range(n):
        for ln in (2, 1):
            if i + ln > n:
                continue
            seg = tokens[i:i + ln]
            if any(mask[i + k] for k in range(ln)):
                continue
            parts = [_parse(t) for t in seg]
            if any(p[1] == "" for p in parts):
                continue
            if any(parts[k][2] or parts[k + 1][0] for k in range(ln - 1)):
                continue  # punctuation inside the amount
            key = tuple(p[1].lower() for p in parts)
            if key in _FORM_VALUE:
                sites.append((i, ln, _FORM_VALUE[key], key))
                break
    if not sites:
        return None
    i, ln, val, key = rng.choice(sites)
    options = [f for f in AMOUNT_FORMS[val] if f != key and _form_fits_lang(f, ctx.get("lang"))]
    if not options:
        return None
    new = rng.choice(options)
    lead = _parse(tokens[i])[0]
    trail = _parse(tokens[i + ln - 1])[2]
    newtoks = list(new)
    newtoks[0] = lead + newtoks[0]
    newtoks[-1] = newtoks[-1] + trail
    return tokens[:i] + newtoks + tokens[i + ln:]


def _op_split_word(tokens, mask, rng, ctx):
    sites = [i for i, t in enumerate(tokens) if _ok_word(t, mask[i]) and _parse(t)[1].lower() in _SPLIT_INDEX]
    if not sites:
        return None
    i = rng.choice(sites)
    lead, core, trail = _parse(tokens[i])
    a, b = _SPLIT_INDEX[core.lower()].split(" ")
    return tokens[:i] + [lead + _case_like(core, a), b + trail] + tokens[i + 1:]


def _adjacent_plain(tokens, mask, allow_number=False):
    """Indices i where tokens i and i+1 are both plain non-protected words and no punctuation sits between them."""
    out = []
    for i in range(len(tokens) - 1):
        if not (_ok_word(tokens[i], mask[i], allow_number) and _ok_word(tokens[i + 1], mask[i + 1], allow_number)):
            continue
        if _parse(tokens[i])[2] or _parse(tokens[i + 1])[0]:
            continue
        out.append(i)
    return out


def _op_join_words(tokens, mask, rng, ctx):
    sites = []
    for i in _adjacent_plain(tokens, mask):
        pair = _parse(tokens[i])[1].lower() + " " + _parse(tokens[i + 1])[1].lower()
        if pair in _JOIN_INDEX:
            sites.append(i)
    if not sites:
        return None
    i = rng.choice(sites)
    la, ca, _ = _parse(tokens[i])
    _, _, tb = _parse(tokens[i + 1])
    joined = _JOIN_INDEX[ca.lower() + " " + _parse(tokens[i + 1])[1].lower()]
    return tokens[:i] + [la + _case_like(ca, joined) + tb] + tokens[i + 2:]


def _op_asr_drop_word(tokens, mask, rng, ctx):
    if len(tokens) < 4:
        return None
    sites = [i for i, t in enumerate(tokens) if _ok_word(t, mask[i]) and not _parse(t)[0] and not _parse(t)[2]
             and _parse(t)[1].lower() in ASR_SAFE]
    if not sites:
        return None
    i = rng.choice(sites)
    return tokens[:i] + tokens[i + 1:]


def _asr_safe_pair(tokens, i):
    return _parse(tokens[i])[1].lower() in ASR_SAFE and _parse(tokens[i + 1])[1].lower() in ASR_SAFE


def _op_asr_merge_words(tokens, mask, rng, ctx):
    sites = [i for i in _adjacent_plain(tokens, mask) if _asr_safe_pair(tokens, i)]
    if not sites:
        return None
    i = rng.choice(sites)
    la, ca, _ = _parse(tokens[i])
    _, cb, tb = _parse(tokens[i + 1])
    return tokens[:i] + [la + ca + cb.lower() + tb] + tokens[i + 2:]


def _op_asr_swap_words(tokens, mask, rng, ctx):
    sites = []
    for i in (j for j in _adjacent_plain(tokens, mask) if _asr_safe_pair(tokens, j)):
        if _parse(tokens[i + 1])[2] or _parse(tokens[i])[0]:
            continue
        if _parse(tokens[i])[1].lower() != _parse(tokens[i + 1])[1].lower():
            sites.append(i)
    if not sites:
        return None
    i = rng.choice(sites)
    out = list(tokens)
    out[i], out[i + 1] = tokens[i + 1], tokens[i]
    return out


def _op_asr_number_mishear(tokens, mask, rng, ctx):
    sites = [i for i, t in enumerate(tokens)
             if _ok_word(t, mask[i], allow_number=True) and _parse(t)[1].lower() in OWN_MISHEAR]
    if not sites:
        return None
    i = rng.choice(sites)
    lead, core, trail = _parse(tokens[i])
    new = rng.choice(OWN_MISHEAR[core.lower()])
    out = list(tokens)
    out[i] = lead + _case_like(core, new) + trail
    return out


_OPS = {
    "spell_variant": _op_spell_variant,
    "drop_vowel": _op_drop_vowel,
    "double_letter": _op_double_letter,
    "amount_swap": _op_amount_swap,
    "split_word": _op_split_word,
    "join_words": _op_join_words,
    "asr_drop_word": _op_asr_drop_word,
    "asr_merge_words": _op_asr_merge_words,
    "asr_swap_words": _op_asr_swap_words,
    "asr_number_mishear": _op_asr_number_mishear,
}


def _invariant(old, new, prot):
    """The guard: protected-token sequence, question marks and amount value all equal."""
    if _prot_sequence(old, prot) != _prot_sequence(new, prot):
        return False
    jo, jn = " ".join(old), " ".join(new)
    if jo.count("?") != jn.count("?") or jo.count("؟") != jn.count("؟"):
        return False
    return amount_signature(old) == amount_signature(new)


def noisify(text, protected, seed, asr=False, variants=None, lang=None):
    """Return (noisy_text, ops). `variants`: optional extra (form, variant, source) rows; only source == "own" is used.
    `lang`: 'en' or 'ur-Latn' (optional). It stops an amount swap from putting a form of the OTHER language into the row
    (an English row never gets "do hazar"; a Roman Urdu row never gets "two thousand"). None keeps the old behaviour."""
    rng = random.Random(seed)
    prot = _Prot(protected)
    ctx = {"variants": _BASE_VARIANTS if not variants else _variant_index(variants), "lang": lang}
    tokens = text.split(" ")
    pool = list(K7_OPS) + (list(ASR_OPS) if asr else [])
    rng.shuffle(pool)
    want = rng.choice((1, 1, 2))
    cur = list(tokens)
    applied = []
    for name in pool:
        if len(applied) >= min(want, NOISE_LIMITS["max_ops_per_row"]):
            break
        new = _OPS[name](cur, _mask(cur, prot), rng, ctx)
        if new is None or new == cur or not _invariant(cur, new, prot):
            continue
        cur = new
        applied.append(name)
    if not applied:
        return text, []
    out = " ".join(cur)
    if out == text or not _invariant(tokens, cur, prot):
        return text, []
    return out, applied


# ---------------------------------------------------------------------------------------------------------------- share helper
@lru_cache(maxsize=64)
def _noisy_indices(total, seed, share_bp):
    k = total * share_bp // 10000
    ranked = sorted(range(total), key=lambda i: (hashlib.sha256(("k7|%s|%d" % (seed, i)).encode()).digest(), i))
    return frozenset(ranked[:k])


def should_noise(index, total, seed, share=0.30):
    """Deterministic pick of EXACTLY floor(total * share) rows out of `total` (share clamped to NOISE_LIMITS max 0.30), so a
    frame's noisy share can never exceed the limit. Different seeds pick different rows. Out-of-range index -> False."""
    if total <= 0 or index < 0 or index >= total:
        return False
    s = min(max(float(share), 0.0), NOISE_LIMITS["max_noisy_share"])
    return index in _noisy_indices(int(total), seed, int(round(s * 10000)))


# ---------------------------------------------------------------------------------------------------------------- self-test
# Invented fixtures only. (template, protected words / label-bearing words). {A} is filled from AMOUNTS.
_TEMPLATES = (
    ("{NAME} ne mujhe {A} rupay udhaar diye hain", ("ne", "mujhe", "diye", "hain", "{NAME}", "udhaar")),
    ("maine {NAME} ko {A} rupaye jazzcash par bhej diye", ("maine", "ko", "diye", "{NAME}")),
    ("kya {NAME} ne kal ka hisaab baad mein dena hai?", ("kya", "ne", "kal", "dena", "hai?", "{NAME}")),
    ("{NAME} ke paise abhi tak nahi aaye, {A} baqi hain", ("nahi", "baqi", "hain", "{NAME}")),
    ("I paid {NAME} {A} rupees for the seeds last week", ("I", "paid", "last", "{NAME}")),
    ("did {NAME} give me the {A} rupees for the feed?", ("did", "give", "me", "{NAME}", "feed?")),
    ("usne dukaan ka hisaab easypaisa par diya, {A} rupay", ("usne", "diya,", "{NAME}")),
    ("{NAME} se {A} paise lene hain baad mein", ("se", "lene", "hain", "{NAME}")),
    ("main {NAME} ko {A} paisay dunga agar dukaan khuli hui to", ("main", "ko", "dunga", "agar", "to", "{NAME}")),
    ("bank account mein {A} jama ho gaye the", ("jama", "the")),
    ("{NAME} ne {A} nahi diye", ("ne", "nahi", "diye", "{NAME}")),
    ("maine hisaab dekha aur {NAME} ke {A} rupay wasool kiye", ("maine", "wasool", "{NAME}")),
    ("she will give {NAME} {A} rupees next week", ("she", "will", "give", "next", "{NAME}")),
    ("{NAME} ko {A} paise abhi nahi milenge", ("ko", "nahi", "{NAME}")),
    ("kitna udhaar baqi hai {NAME} ka?", ("kitna", "udhaar", "baqi", "hai", "{NAME}", "ka?")),
    ("they gave me {A} rupees on cashbook page", ("they", "gave", "me")),
    ("mujhe {NAME} se {A} rupay milne hain, theek hai", ("mujhe", "se", "hain,", "{NAME}")),
    ("not {A} rupees, he did not pay {NAME} on time", ("not", "did", "pay", "{NAME}")),
    ("pichle hafte {NAME} ne {A} rupay jama kiye", ("pichle", "ne", "jama", "{NAME}")),
    ("agar {NAME} ne {A} diye to dukaan ka kitaab band", ("agar", "ne", "diye", "to", "{NAME}")),
    ("{NAME} ko {A} rupay bhejne hain easy paisa se", ("ko", "hain", "se", "{NAME}")),
    ("how much did {NAME} owe on the shop book?", ("how", "much", "did", "owe", "{NAME}", "book?")),
    ("aaj {NAME} ne {A} rupaye qarz wapas kiye", ("aaj", "ne", "qarz", "{NAME}")),
    ("hum ne {NAME} se {A} liye the bank account se", ("ne", "se", "liye", "the", "{NAME}")),
    ("mat bhejna {A} rupay {NAME} ko bhai", ("mat", "ko", "{NAME}")),
)
_AMOUNTS = ("500", "paanch sau", "5000", "5k", "paanch hazar", "1000", "2 hazar", "do sau", "10k", "300",
            "five hundred", "ek hazar")
_ASR_NAMES = frozenset(ASR_OPS)


def _fixtures(n):
    rows = []
    k = 0
    while len(rows) < n:
        tpl, prot = _TEMPLATES[k % len(_TEMPLATES)]
        amt = _AMOUNTS[(k * 7 + k // len(_TEMPLATES)) % len(_AMOUNTS)]
        text = tpl.replace("{A}", amt)
        p = list(prot)
        if k % 5 == 0 and "{A}" in tpl:
            p.append(amt)  # a protected amount form: amount_swap must leave it alone
        rows.append((text, p, k % len(_TEMPLATES)))
        k += 1
    return rows


def _indep_prot_seq(text, prot):
    """Independent re-implementation: tokens equal to a protected entry (punctuation-folded) or a placeholder or a built-in."""
    ps = {p.lower().strip(".,?") for p in prot if " " not in p}
    out = []
    for t in text.split(" "):
        c = t.lower().strip(".,?")
        if "{" in t or c in ps or c in BUILTIN_PROTECTED:
            out.append(t)
    return out


def _self_test():
    fails = []
    counts = {}

    def check(name, cond, msg=""):
        counts[name] = counts.get(name, 0) + 1
        if not cond:
            fails.append("%s: %s" % (name, msg))

    fx = _fixtures(200)
    varied = 0

    # ---- T2 (label never changes under noise)
    for text, prot, _f in fx:
        outs = set()
        for seed in range(1, 51):
            a = noisify(text, prot, seed)
            b = noisify(text, prot, seed)
            check("T2", a == b, "not deterministic %r seed %d" % (text, seed))
            nt, ops = a
            outs.add(nt)
            check("T2", len(ops) <= 2 and len(set(ops)) == len(ops), "ops %r" % (ops,))
            check("T2", set(ops) <= set(K7_OPS), "non-K7 op in default mode %r" % (ops,))
            check("T2", (nt == text) == (not ops), "ops/text mismatch %r" % (nt,))
            check("T2", _indep_prot_seq(text, prot) == _indep_prot_seq(nt, prot), "protected changed: %r -> %r" % (text, nt))
            check("T2", text.count("?") == nt.count("?"), "question mark changed %r" % (nt,))
            check("T2", amount_signature(text.split(" ")) == amount_signature(nt.split(" ")), "amount value changed %r -> %r" % (text, nt))
            check("T2", "  " not in nt and nt == nt.strip(), "spacing %r" % (nt,))
        varied += 1 if len(outs) >= 2 else 0
    check("T2d", varied >= 0.85 * len(fx), "only %d of %d sentences vary with the seed" % (varied, len(fx)))
    check("T2d", len({noisify(t, p, s)[0] for t, p, _ in fx[:40] for s in range(1, 51)}) > 60, "too few distinct outputs overall")
    seen = set()
    for text, prot, _f in fx:
        for seed in range(1, 51):
            seen.update(noisify(text, prot, seed)[1])
    check("T2c", seen == set(K7_OPS), "K7 ops never exercised: %r" % (sorted(set(K7_OPS) - seen),))

    # a variant row with source dakshina / uci / blank produces nothing (T19 part)
    for src in ("dakshina", "uci", ""):
        got = {noisify("zzfoo bar baz qux", ["bar"], s, variants=[("zzfoo", "zzfu", src)])[0] for s in range(1, 30)}
        check("T19v", all("zzfu" not in g for g in got), "non-own variant used (%r)" % src)
    got = {noisify("zzfoo bar baz qux", ["bar"], s, variants=[("zzfoo", "zzfu", "own")])[0] for s in range(1, 60)}
    check("T19v", any("zzfu" in g for g in got), "own variant never used")

    # ---- T12 (limits): 1000 rows, 10 frames x 100 rows
    rows = []
    for idx in range(1000):
        tpl, prot = _TEMPLATES[idx // 100]
        amt = _AMOUNTS[idx % len(_AMOUNTS)]
        rows.append((idx // 100, tpl.replace("{A}", amt), list(prot)))
    for seed in (1, 2, 3):
        noisy_total = 0
        per_frame = {}
        picks = []
        for fid in range(10):
            fr = [r for r in rows if r[0] == fid]
            total = len(fr)
            sel = [i for i in range(total) if should_noise(i, total, seed + 100 * fid)]
            picks.append(tuple(sel))
            check("T12", len(sel) == 30, "frame share %d != 30" % len(sel))
            check("T12", should_noise(0, total, seed) == should_noise(0, total, seed), "unstable")
            n_noisy = 0
            for i, (_f, text, prot) in enumerate(fr):
                if i in sel:
                    nt, ops = noisify(text, prot, seed * 1000 + i)
                    check("T12", len(ops) <= NOISE_LIMITS["max_ops_per_row"], "ops > 2")
                    check("T12", _indep_prot_seq(text, prot) == _indep_prot_seq(nt, prot), "protected lost %r" % nt)
                    for w in prot:
                        if " " not in w:
                            check("T12", (w in text.split(" ")) == (w in nt.split(" ")), "protected word %r lost in %r" % (w, nt))
                    n_noisy += 1 if ops else 0
            per_frame[fid] = n_noisy
            check("T12", n_noisy <= 0.30 * total, "frame %d noisy %d" % (fid, n_noisy))
            noisy_total += n_noisy
        check("T12", noisy_total <= 300, "overall noisy %d > 300" % noisy_total)
        check("T12", noisy_total >= 200, "implausibly few noisy rows %d" % noisy_total)
    check("T12", should_noise(5, 100, 1, share=0.9) == should_noise(5, 100, 1, share=0.30), "share not clamped")
    check("T12", sum(should_noise(i, 1000, 7, share=0.9) for i in range(1000)) == 300, "clamp count")
    check("T12", sum(should_noise(i, 10, 1) for i in range(10)) == 3, "10 rows -> 3")
    check("T12", sum(should_noise(i, 3, 1) for i in range(3)) == 0, "3 rows -> 0 (floor)")
    check("T12", [should_noise(i, 100, 1) for i in range(100)] != [should_noise(i, 100, 2) for i in range(100)], "seeds equal")
    check("T12", not should_noise(100, 100, 1) and not should_noise(-1, 100, 1), "range")
    check("T12", NOISE_LIMITS["max_ops_per_row"] == 2 and NOISE_LIMITS["max_noisy_share"] == 0.30, "constants")

    # ---- T28 (ASR mode)
    asr_seen = set()
    for text, prot, _f in fx:
        label_words = [w for w in prot if w.lower() in ("udhaar", "baqi", "wasool", "jama", "qarz", "nahi", "ne", "ko", "se")]
        ptoks = _indep_prot_seq(text, prot)
        for seed in range(1, 51):
            a = noisify(text, prot, seed, asr=True)
            check("T28", a == noisify(text, prot, seed, asr=True), "asr not deterministic")
            nt, ops = a
            asr_seen.update(o for o in ops if o in _ASR_NAMES)
            check("T28", len(ops) <= 2, "asr ops > 2")
            check("T28", set(ops) <= set(K7_OPS) | _ASR_NAMES, "unknown op")
            check("T28", _indep_prot_seq(nt, prot) == ptoks, "asr changed protected seq: %r -> %r" % (text, nt))
            check("T28", text.count("?") == nt.count("?"), "asr question mark")
            check("T28", amount_signature(text.split(" ")) == amount_signature(nt.split(" ")), "asr amount value %r -> %r" % (text, nt))
            otoks = nt.split(" ")
            for w in label_words:
                check("T28", w in otoks, "label word %r missing in %r" % (w, nt))
            # never merged across a protected token: every protected token is still a standalone token
            for pt in ptoks:
                check("T28", pt in otoks, "protected %r not standalone in %r" % (pt, nt))
    # a merge only ever joins two ADJACENT non-protected words (called on the op itself, so other ops cannot hide it)
    merges = 0
    for text, prot, _f in fx:
        toks = text.split(" ")
        pr = _Prot(prot)
        mk = _mask(toks, pr)
        for seed in range(1, 21):
            out = _op_asr_merge_words(toks, mk, random.Random(seed), {})
            if out is None:
                continue
            merges += 1
            joined = [i for i in range(len(toks) - 1) if len(out) == len(toks) - 1 and out[:i] == toks[:i]
                      and out[i + 1:] == toks[i + 2:] and out[i].lower() == (toks[i] + toks[i + 1]).lower()]
            check("T28m", len(joined) == 1, "merge not a clean join %r -> %r" % (text, " ".join(out)))
            if joined:
                i = joined[0]
                check("T28m", not mk[i] and not mk[i + 1], "merge touched a protected token %r -> %r" % (text, " ".join(out)))
    check("T28m", merges > 100, "too few merges exercised (%d)" % merges)
    # ASR ops only ever touch the ASR_SAFE allow-list (independent review, critical): negation spellings, pronouns, tense words and
    # "wapas" must survive every seed as standalone tokens, in order.
    asr_fx = ["{NAME} ne 500 rupay nhi diye bhai", "{NAME} ne 500 rupay nai diye yaar", "did you pay him 500 bhai", "{NAME} ne wapas kiye 500 abhi",
              "humne 500 rupay lent kiye bhai yaar", "unhone 500 nhi diye abhi ji", "what did we owe him 500 please", "{NAME} ko kitni baqi hai bhai yaar",
              "{NAME} ne 500 bheja bhai yaar abhi", "bhai yaar abhi {NAME} ne 500 wasooli kiye ji", "{NAME} ne 500 transfer kiya bhai abhi yaar"]
    for text in asr_fx:
        keep = [w for w in text.split(" ") if w.lower() not in ASR_SAFE]
        for seed in range(1, 301):
            nt, _o = noisify(text, [], seed, asr=True)
            ot = nt.split(" ")
            for w in keep:
                if w.lower().isdigit() or w == "{NAME}":
                    continue
                if w.lower() in BUILTIN_PROTECTED:
                    check("T28n", w in ot, "ASR changed protected label word %r: %r -> %r" % (w, text, nt))
            # spelling noise may respell an unprotected word, but no word outside the allow-list may be DELETED or MERGED away
            check("T28n", sum(1 for w in ot if w.lower() not in ASR_SAFE) >= sum(1 for w in keep),
                  "ASR deleted or merged a non-filler word: %r -> %r" % (text, nt))
    # the ASR ops themselves must still run on filler pairs (so the allow-list is not a way of switching them off)
    fm = 0
    for text in ("bhai yaar abhi 500", "{NAME} ne 500 rupay paise bhai yaar", "ji sahab abhi please 500 diye"):
        toks = text.split(" ")
        mk = _mask(toks, _Prot([]))
        for seed in range(1, 40):
            fm += _op_asr_merge_words(toks, mk, random.Random(seed), {}) is not None
    check("T28n", fm > 20, "ASR merge never ran on filler pairs (%d)" % fm)
    check("T28c", asr_seen == _ASR_NAMES, "ASR ops never exercised: %r" % (sorted(_ASR_NAMES - asr_seen),))
    for text, prot, _f in fx[:50]:
        for seed in range(1, 51):
            check("T28d", not (set(noisify(text, prot, seed)[1]) & _ASR_NAMES), "ASR op in default mode")
    # the guard itself: an op that changes the amount value, or a protected sequence, is refused (defence in depth, tested directly)
    check("T7g", not _invariant("{NAME} ne 500 diye".split(" "), "{NAME} ne 700 diye".split(" "), _Prot([])), "guard let an amount value change through")
    check("T7g", _invariant("{NAME} ne 500 diye".split(" "), "{NAME} ne paanch sau diye".split(" "), _Prot([])), "guard refused a same-value form")
    check("T7g", not _invariant("{NAME} ne nahi diya".split(" "), "{NAME} ne diya".split(" "), _Prot([])), "guard let a negation vanish")
    # language: an English row never receives a Roman Urdu amount form, and the other way round
    for seed in range(1, 400):
        nt, _o = noisify("{NAME} paid me 2000 by card", [], seed, lang="en")
        check("T7l", not any(w in nt.split(" ") for w in ("hazar", "hazaar", "sau", "paanch", "do")), "en row got a Roman Urdu form: %r" % nt)
        nt, _o = noisify("{NAME} ne 2000 diye", [], seed, lang="ur-Latn")
        check("T7l", not any(w in nt.split(" ") for w in ("thousand", "hundred", "two")), "ur-Latn row got an English form: %r" % nt)
    # ---- T28g (WS3, 1 Dec 2026): the reading groups' label-flip words survive EVERY op of both modes, standalone and in order.
    # The words are listed here again on purpose (not read from GROUP or BUILTIN_PROTECTED), so removing one from the module's list
    # makes this test fail instead of shrinking with it. Invented sentences only; the caller passes NO protected words.
    flip_fx = (
        ("sab se zyada udhaar kis ka hai bhai", ("sab", "se", "zyada", "kis")),
        ("sab se kam baqi kis ka hai yaar", ("sab", "se", "kam", "baqi", "kis")),
        ("pichhle mahine ki bikri kitni hui", ("pichhle", "mahine", "kitni", "hui")),
        ("is hafte kitne bill aaye bhai", ("is", "hafte", "kitne")),
        ("ab tak kitna maal bika yaar", ("ab", "tak", "kitna", "bika")),
        ("abhi tak kitni bottle bechi ji", ("abhi", "tak", "kitni", "bechi")),
        ("{NAME} ne aakhri baar kab diya bhai", ("ne", "aakhri", "kab", "diya")),
        ("{NAME} ka wada kab ka hai yaar", ("wada", "kab", "hai")),
        ("parsaal ka munafa kitna tha bhai", ("parsaal", "kitna", "tha")),
        ("shuru se kitni sale hui abhi", ("shuru", "se", "kitni", "hui")),
        ("kitni bori kharidi aur kitni bechi", ("kitni", "bori", "kharidi", "kitni", "bechi")),
        ("guzishta mahine kitne customer bane", ("guzishta", "mahine", "kitne")),
        ("{NAME} ka phone number kya hai bhai", ("phone", "number", "kya", "hai")),
        ("who owes the least right now please", ("who", "owes", "the", "least")),
        ("which customer owes the most this year", ("owes", "the", "most", "this", "year")),
        ("how many packets were sold last week", ("how", "many", "packet", "were", "sold", "last", "week")),
        ("how much stock was bought this month", ("how", "much", "was", "bought", "this", "month")),
        ("when will {NAME} pay the promised money", ("when", "will", "pay", "the", "promised")),
        ("what is the limit for {NAME} today", ("what", "is", "the", "limit", "today")),
    )
    least_last = 0
    for text, words in flip_fx:
        want = [w for w in text.split(" ") if w.lower() in words or w.lower().rstrip("s") in words]
        for seed in range(1, 301):
            for asr in (False, True):
                nt, _o = noisify(text, [], seed, asr=asr)
                got = [w for w in nt.split(" ") if w.lower() in words or w.lower().rstrip("s") in words]
                check("T28g", got == want, "a label-flip word changed (asr=%s): %r -> %r" % (asr, text, nt))
                least_last += "least" in text.split(" ") and "last" in nt.split(" ")
    check("T28g", least_last == 0, "'least' became 'last' %d times" % least_last)
    # the raw op can make "least" -> "last" (a different label word); called directly on an unmasked token it still can, so the
    # mask and the invariance guard, not the op, are what hold T28g
    raw = {" ".join(_op_drop_vowel(["least"], [False], random.Random(sd), {}) or ["least"]) for sd in range(1, 40)}
    check("T28g", "last" in raw, "drop_vowel no longer reaches 'last' from 'least': the T28g fixture no longer proves the guard")

    # tiny directed cases
    t, o = noisify("ne ko se", ["ne"], 1, asr=True)
    check("T28e", (t, o) == ("ne ko se", []), "all-protected text changed %r" % t)
    t, o = noisify("{NAME} ne nahi diya?", [], 1, asr=True)
    check("T28e", (t, o) == ("{NAME} ne nahi diya?", []), "builtin protection %r" % t)
    for seed in range(1, 80):
        t, o = noisify("maine zaid hamid tameez ko paanch sau diye", ["ko"], seed, asr=True)
        check("T28e", "ko" in t.split(" ") and "maine" in t.split(" ") and "diye" in t.split(" "), "directed %r" % t)
    t, o = noisify("", ["x"], 1, asr=True)
    check("T28e", (t, o) == ("", []), "empty text")

    # ---- determinism under different PYTHONHASHSEED (subprocess; -I ignores PYTHONHASHSEED, so use -s)
    import os
    digests = {}
    hashes = {}
    for hs in ("0", "123"):
        env = dict(os.environ)
        env["PYTHONHASHSEED"] = hs
        r = subprocess.run([sys.executable, "-s", os.path.abspath(__file__), "--digest"], env=env, capture_output=True, text=True, timeout=120)
        check("DET", r.returncode == 0, "digest run failed: %s" % r.stderr[-300:])
        lines = r.stdout.split()
        if len(lines) == 2:
            digests[hs], hashes[hs] = lines
    check("DET", len(digests) == 2 and digests["0"] == digests["123"], "digest differs between PYTHONHASHSEED 0 and 123")
    check("DET", len(hashes) == 2 and hashes["0"] != hashes["123"], "PYTHONHASHSEED had no effect, so the test proves nothing")

    tot = sum(counts.values())
    for k in sorted(counts):
        print("  %-5s %7d checks" % (k, counts[k]))
    if fails:
        for f in fails[:25]:
            print("FAIL " + f)
        print("hudhud_k2_noise self-test FAILED (%d of %d)" % (len(fails), tot))
        return 1
    print("hudhud_k2_noise self-test OK (%d checks)" % tot)
    return 0


def _digest():
    h = hashlib.sha256()
    for text, prot, _f in _fixtures(200):
        for seed in range(1, 51):
            for asr in (False, True):
                nt, ops = noisify(text, prot, seed, asr=asr)
                h.update(("%s|%s|%s\n" % (nt, ",".join(ops), asr)).encode())
    for i in range(1000):
        h.update(b"1" if should_noise(i, 1000, 5) else b"0")
    print(h.hexdigest(), hash("probe-string"))
    return 0


if __name__ == "__main__":
    if "--self-test" in sys.argv[1:]:
        sys.exit(_self_test())
    if "--digest" in sys.argv[1:]:
        sys.exit(_digest())
    print(__doc__)
