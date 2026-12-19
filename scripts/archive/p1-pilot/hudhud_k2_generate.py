#!/usr/bin/env python3
"""K2 template generator: the owner's frames x amount forms x trade goods x time words x channels (1 Dec 2026).

Specification: docs/archive/k2-generator-design-01dec2026.md (sections 0-12, authoritative), the frame form
docs/k1-frames-form-01dec2026.md, decisions D25, D26, D36 (a-e), D37 (docs/decisions-01dec2026.md).

This is CODE ONLY. It writes rows into the output folder it is given, which must resolve (realpath) under <checkout>/build; every
input path (--frames, --k3-frames, --lexicon, --excluded) must resolve under the checkout; an output file that is a symlink is refused
and none is followed (firewall, M1, T8/T32). It never opens a sealed, reserve, exam or prompt path: it has no argument for one (T8).

    python3 -I scripts/hudhud_k2_generate.py --frames docs/hudhud-k1-frames.tsv --lexicon docs/hudhud-k2-lexicon.tsv \
        --out build/hudhud-k2 --seed 20261201 --names placeholder --pool-ur 6000 --pool-en 3000 [--k3-frames F] \
        [--excluded docs/hudhud-k2-excluded-situations.txt] [--val-share 0.2] [--noise [--asr]] [--dry-run] [--report]
    python3 -I scripts/hudhud_k2_generate.py --self-test

Inputs (read by header name):
  frames   frame_id, form_row, language (UR/EN or ur-Latn/en), text, meaning, payer, status, ambiguity, partner_of,
           situation, note; the labels in the OWNER'S codes (GAYE/MILE/LENE/DENE/KOI NAHI/PATA NAHI; DUKAAN/PARTY/KOI NAHI/
           PATA NAHI; HUA/HOGA/NAHI HUA/AGAR/SAWAL/PATA NAHI; blank/NONE/PERSON/CURRENCY/AMOUNT/PAYER_PAYEE/STATUS/OTHER).
           Slots: {N} {AMT} {GOODS} {WHEN} {CH} {WINDOW} {UNIT}; {WINDOW} is a reporting span from the lexicon's `window` rows
           (value = the engine's VoiceQuestion.Window name; never together with {WHEN}; a past-only span never in a FUTURE frame or
           beside a future verb); {UNIT} is a unit from the lexicon's `unit` rows (value = a UnitWords key; beside {GOODS} only a
           unit of that goods word's trade, read from vocab_<trade>_units); {AMT1} {AMT2} only as a self-correction ("{AMT1} nahi, {AMT2} {VERB}")
           or an either-or ("{AMT1} ya {AMT2}": ambiguity OTHER (K2 design 12.5) or AMOUNT (the label schema's own example); both mean
           CLARIFY and neither puts a single amount in the sidecar); {VERB} from the lexicon's verbs of the frame's status. A literal amount of
           the lexicon (rows 23-26, 40) is read as {AMT} restricted to that form's family; a second-currency word in a
           CURRENCY frame is varied over the lexicon's second-currency words.
  lexicon  kind, language, form, value, tense, family, source, note; every row source=own (D36d), else refused.
  goods    the vocab_<trade>_starters and vocab_<trade>_items arrays of the two strings.xml files (English, Roman Urdu),
           lower-cased, items with a test-book word dropped, each kept with its trade key.

Outputs (folder --out): k2-additions.tsv (bank rows and bank pair rows; run ONLY through scripts/hudhud_cycle.sh with
--sealed and --reserve), k2-nonbank-additions.tsv (meaning none/clarify; the ledger check, never the cycle),
k2-rules.tsv (rule-matter partners), k2-rules-leak.tsv (the same rows in the five-column layout `gate --leak-only` reads),
k2-validation.tsv (the validation split, never trained), k2-sidecar.tsv, k2-situations.txt, k2-manifest.tsv, k2-report.md. Labels are COPIED from the frame (or from the named code rule for a
code-rule partner), never computed or guessed. Noise (K7) is applied by scripts/hudhud_k2_noise.py, imported lazily; if it
cannot be imported, --noise is refused.
"""
import sys

sys.dont_write_bytecode = True

import argparse  # noqa: E402
import builtins  # noqa: E402
import hashlib  # noqa: E402
import importlib.util  # noqa: E402
import inspect  # noqa: E402
import io  # noqa: E402
import os  # noqa: E402
import random  # noqa: E402
import re  # noqa: E402
import shutil  # noqa: E402
import stat  # noqa: E402
import subprocess  # noqa: E402
import tempfile  # noqa: E402
import unicodedata  # noqa: E402
import xml.etree.ElementTree as ET  # noqa: E402
from fractions import Fraction  # noqa: E402
from pathlib import Path  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
SCRIPTS = ROOT / "scripts"
GENERATOR_VERSION = "k2-gen-1"
DEFAULT_SEED = 20261201
STRINGS = {"en": ROOT / "app/src/main/res/values/strings.xml",
           "ur-Latn": ROOT / "app/src/main/res/values-b+ur+Latn/strings.xml"}
LANGS = ("en", "ur-Latn")
LANG_CODES = {"UR": "ur-Latn", "EN": "en", "ur-Latn": "ur-Latn", "en": "en"}

CAP_FRAME = 60                 # D36c
CANDIDATE_CAP = 400            # section 2.1 step 3 [A]
GOODS_PER_FRAME = 10           # section 2.3 [A]
POOL_SHARE = 0.45              # plan section 2, D36c ("up to")
NOISE_SHARE = 0.30             # plan K7
BIG_TRADES = ("agri", "medical", "kiryana", "wholesale")
# Plan section 3 (copied; T4 compares them with the plan's table).
CELL_TARGETS = {"ur-Latn": {"big": 400, "other": 150, "neutral": 1250},
                "en": {"big": 150, "other": 60, "neutral": 1140}}


def _load(name):
    spec = importlib.util.spec_from_file_location(f"k2_{name}", SCRIPTS / f"{name}.py")
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


SETS = _load("hudhud_sets")              # imported, not copied: the rule cannot drift
near_key, _grams, key = SETS.near_key, SETS._grams, SETS.key
NEAR = SETS.NEAR_JACCARD
_PAIRS = None
_NOISE_API = None        # the self-test sets (noisify, should_noise) here to stand in for the noise module


def _noise_api():
    if _NOISE_API is not None:
        return _NOISE_API
    if str(SCRIPTS) not in sys.path:
        sys.path.append(str(SCRIPTS))
    from hudhud_k2_noise import noisify, should_noise
    return noisify, should_noise


def _pairs():
    global _PAIRS
    if _PAIRS is None:
        _PAIRS = _load("hudhud_pairs")
    return _PAIRS


class InputError(Exception):
    """A frames file, K3 file, lexicon or excluded-situations file the generator refuses (nothing is repaired)."""


class NoiseUnavailable(Exception):
    pass


class OutputRefused(ValueError):
    """An output path the generator will not write (outside build/, or a symlink)."""


# ---------------------------------------------------------------------------------------------------------------
# Small helpers (every file is opened here, so T8 can see each one).

def _read(path):
    with open(path, encoding="utf-8") as f:
        return f.read()


def _inside(path, base):
    real, b = os.path.realpath(path), os.path.realpath(base)
    return real != b and real.startswith(b + os.sep)


def _label(out):
    """The output folder as the report and the commands name it: relative to the checkout (an absolute path would spell the
    checkout's own folder name, which may hold the app's name)."""
    return Path(os.path.relpath(out, ROOT)).as_posix()


def _guard_input(path, what):
    """realpath of an input that must live inside the checkout (M1); the caller opens the returned real path."""
    real = os.path.realpath(path)
    if not _inside(real, ROOT):
        raise InputError(f"{what} {path}: resolves to {real}, outside the repository checkout {ROOT}: refused (firewall)")
    return real


def _write(path, text):
    """Write a file without ever following a symlink (M1): a symlink target is refused, O_NOFOLLOW closes the race."""
    try:
        st = os.lstat(path)
    except FileNotFoundError:
        st = None
    if st is not None and not stat.S_ISREG(st.st_mode):
        raise OutputRefused(f"output {path} exists and is a {'symlink' if stat.S_ISLNK(st.st_mode) else 'non-regular file'}: "
                            "refused (no output file is written through a link)")
    flags = os.O_WRONLY | os.O_CREAT | os.O_TRUNC | getattr(os, "O_NOFOLLOW", 0)
    try:
        fd = os.open(path, flags, 0o644)
    except OSError as e:
        raise OutputRefused(f"output {path} could not be opened without following a link: {e}") from e
    with os.fdopen(fd, "w", encoding="utf-8", newline="\n") as f:
        f.write(text)


def sha256_text(text):
    return hashlib.sha256(text.encode("utf-8")).hexdigest()


def sha256_file(path):
    with open(path, "rb") as f:
        return hashlib.sha256(f.read()).hexdigest()


def _seeded(seed, *parts):
    """A random.Random seeded from sha256 of the seed and the parts (never Python's hash())."""
    h = hashlib.sha256("|".join([str(seed)] + [str(p) for p in parts]).encode("utf-8")).digest()
    return random.Random(int.from_bytes(h[:8], "big"))


def _order(seed, *parts):
    return hashlib.sha256("|".join([str(seed)] + [str(p) for p in parts]).encode("utf-8")).hexdigest()


# The app's own name, folded to its 11 letters, is held only as a hash so no file here ever spells it (T17).
_OUTSIDER_SHA = "12ab470e5caad4b20a774501b68ecec8652e2841330df814f29db539ea5e751a"


# The assistant's name (6 letters) is likewise held only as a hash (L8).
_ASSISTANT_SHA = "6a007d057a2592da87d389dc9091f1baa208b3e4a88c995e6a135ccf501823f9"


def _has_window(text, n, sha):
    letters = re.sub(r"[^a-z]", "", unicodedata.normalize("NFKD", text).lower())
    return any(hashlib.sha256(letters[i:i + n].encode()).hexdigest() == sha for i in range(len(letters) - n + 1))


def has_app_name(text):
    return _has_window(text, 11, _OUTSIDER_SHA)


def has_assistant_name(text):
    return _has_window(text, 6, _ASSISTANT_SHA)


def jaccard(a, b):
    return len(a & b) / len(a | b) if a or b else 1.0


SLOT_RE = re.compile(r"\{([A-Za-z0-9_]+)\}")
KNOWN_SLOTS = ("N", "AMT", "AMT1", "AMT2", "GOODS", "WHEN", "CH", "VERB", "WINDOW", "UNIT")
OUT_SLOTS = ("{N}", "{AMT}", "{AMT1}", "{AMT2}", "{GOODS}", "{WHEN}", "{CH}", "{VERB}", "{CUR}", "{WINDOW}", "{UNIT}")


def lower_keep_slots(text):
    parts = re.split(r"(\{[A-Za-z0-9_]+\})", text)
    return " ".join("".join(p if SLOT_RE.fullmatch(p) else p.lower() for p in parts).split())


def tokens(text):
    """Words, whole slots and the marks , ? . ! as tokens (for the one-token pair rule)."""
    return re.findall(r"\{[A-Za-z0-9_]+\}|[^\s,?.!]+|[,?.!]", text)


def token_distance(a, b):
    prev = list(range(len(b) + 1))
    for i, x in enumerate(a, 1):
        cur = [i]
        for j, y in enumerate(b, 1):
            cur.append(min(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + (x != y)))
        prev = cur
    return prev[-1]


# ---------------------------------------------------------------------------------------------------------------
# Amounts: a parser that reads a form and abstains when it is not certain (section 12.5; T9).

UR_NUM = {"ek": 1, "do": 2, "teen": 3, "chaar": 4, "char": 4, "paanch": 5, "chhe": 6, "chay": 6, "saat": 7, "aath": 8,
          "nau": 9, "das": 10, "gyarah": 11, "barah": 12, "pandrah": 15, "bees": 20, "pachees": 25, "tees": 30,
          "chalees": 40, "pachaas": 50}
UR_FRAC = {"dedh": Fraction(3, 2), "dhai": Fraction(5, 2), "adhai": Fraction(5, 2)}
UR_MULT = {"sau": 100, "hazar": 1000, "hazaar": 1000, "lakh": 100000, "crore": 10 ** 7, "karor": 10 ** 7}
EN_NUM = {"one": 1, "two": 2, "three": 3, "four": 4, "five": 5, "six": 6, "seven": 7, "eight": 8, "nine": 9, "ten": 10,
          "eleven": 11, "twelve": 12, "fifteen": 15, "twenty": 20, "twenty-five": 25, "thirty": 30, "forty": 40,
          "fifty": 50}
EN_MULT = {"hundred": 100, "thousand": 1000, "lakh": 100000, "million": 10 ** 6}


def parse_amount(form, lang):
    """The integer value of an amount form, or None when it cannot be read with certainty (it never guesses)."""
    s = " ".join(form.strip().lower().split())
    if re.fullmatch(r"\d{1,3}(?:,\d{3})+|\d+", s):
        return int(s.replace(",", ""))
    m = re.fullmatch(r"(\d+)k", s)
    if m:
        return int(m.group(1)) * 1000
    nums, mults = (UR_NUM, UR_MULT) if lang == "ur-Latn" else (EN_NUM, EN_MULT)
    toks, i, total, last = s.split(), 0, Fraction(0), None
    if not toks:
        return None

    def number(t):
        if t.isdigit():
            return Fraction(int(t))
        return Fraction(nums[t]) if t in nums else None

    while i < len(toks):
        t, q = toks[i], None
        if lang == "ur-Latn" and t in ("sawa", "paune"):
            nxt = number(toks[i + 1]) if i + 1 < len(toks) else None
            if nxt is not None:
                q, i = nxt + (Fraction(1, 4) if t == "sawa" else Fraction(-1, 4)), i + 2
            else:
                q, i = (Fraction(5, 4) if t == "sawa" else Fraction(3, 4)), i + 1
        elif lang == "ur-Latn" and t in UR_FRAC:
            q, i = UR_FRAC[t], i + 1
        else:
            q = number(t)
            i += 1
        if q is None or i >= len(toks) or toks[i] not in mults:
            return None
        mult = mults[toks[i]]
        i += 1
        if last is not None and mult >= last:
            return None
        last = mult
        total += q * mult
    return int(total) if total.denominator == 1 and total > 0 else None


# ---------------------------------------------------------------------------------------------------------------
# The lexicon.

LEX_COLUMNS = ("kind", "language", "form", "value", "tense", "family", "source", "note")
LEX_KINDS = ("name", "amount", "currency2", "time", "channel", "protected", "variant", "verb", "window", "unit")
# Copies of the engine's own lists (WS3, 1 Dec 2026); the self-test T34/T35 holds them equal to the Kotlin source, so they cannot drift.
WINDOWS = ("TODAY", "YESTERDAY", "THIS_WEEK", "LAST_WEEK", "THIS_MONTH", "LAST_MONTH", "LAST_6_MONTHS", "THIS_YEAR", "LAST_YEAR",
           "ALL_TIME")                       # shared/.../data/VoiceQuestion.kt enum class Window
UNIT_KEYS = ("bag", "kg", "maund", "seer", "litre", "ml", "packet", "bottle", "piece", "box", "ton", "metre", "pair", "dozen",
             "plate", "cylinder")            # shared/.../data/UnitWords.kt KEYS
TIME_TENSES = ("past", "future", "either")
STATUSES = ("DONE", "FUTURE", "NEGATED", "CONDITIONAL", "QUESTION", "UNSTATED")
MEANINGS = ("entry_gave", "entry_got", "to_get", "to_give", "none", "?")


def load_lexicon(path):
    text = _read(path)
    lines = text.splitlines()
    problems, rows = [], []
    head = None
    for n, raw in enumerate(lines, 1):
        if not raw.strip() or raw.startswith("#"):
            continue
        cells = raw.split("\t")
        if head is None:
            head = [c.strip().lower() for c in cells]
            missing = [c for c in LEX_COLUMNS if c not in head]
            if missing:
                raise InputError(f"lexicon {Path(path).name}:{n}: header lacks {missing} (read by name)")
            continue
        if len(cells) != len(head):
            problems.append(f"lexicon:{n}: {len(cells)} cells, the header has {len(head)}")
            continue
        r = {h: c.strip() for h, c in zip(head, cells)}
        r["line"] = n
        where = f"lexicon:{n}"
        if r["source"] != "own":
            problems.append(f"{where}: source '{r['source'] or '(blank)'}': only source=own may be in the public lexicon "
                            f"(D36d: dakshina/uci-derived forms stay private and never make a row)")
        if r["kind"] not in LEX_KINDS:
            problems.append(f"{where}: kind '{r['kind']}' is not one of {list(LEX_KINDS)}")
        if r["language"] not in LANGS:
            problems.append(f"{where}: language '{r['language']}' is not one of {list(LANGS)}")
        if not r["form"] or r["form"] != r["form"].lower():
            problems.append(f"{where}: form '{r['form']}' must be non-empty and in small letters")
        if any(unicodedata.category(c).startswith("L") and "LATIN" not in unicodedata.name(c, "") for c in r["form"]):
            problems.append(f"{where}: form '{r['form']}' has a non-Latin letter")
        if r["kind"] == "amount":
            try:
                v = int(r["value"])
            except ValueError:
                problems.append(f"{where}: amount value '{r['value']}' is not an integer")
                continue
            got = parse_amount(r["form"], r["language"])
            if got != v:
                problems.append(f"{where}: amount '{r['form']}' parses to {got}, the lexicon says {v} (T9 round trip)")
            if not r["family"]:
                problems.append(f"{where}: amount needs a family")
            r["value"] = v
        if r["kind"] == "time" and r["tense"] not in TIME_TENSES:
            problems.append(f"{where}: time tense '{r['tense']}' is not one of {list(TIME_TENSES)}")
        if r["kind"] == "time" and r["family"] not in ("phrase", "day"):
            problems.append(f"{where}: time family '{r['family']}' is not phrase or day")
        if r["kind"] == "window" and (r["value"] not in WINDOWS or r["tense"] not in TIME_TENSES):
            problems.append(f"{where}: window needs value = one of {list(WINDOWS)} and tense = one of {list(TIME_TENSES)}")
        if r["kind"] == "unit" and r["value"] not in UNIT_KEYS:
            problems.append(f"{where}: unit value '{r['value']}' is not one of the app's unit keys {list(UNIT_KEYS)}")
        if r["kind"] == "verb" and (r["tense"] not in STATUSES or r["family"] not in ("any",) + MEANINGS):
            problems.append(f"{where}: verb needs tense = a status ({list(STATUSES)}) and family = any or a meaning")
        if r["kind"] == "name" and key(r["form"]) in {key(w) for w in SETS._NAME_WORDS}:
            problems.append(f"{where}: '{r['form']}' is a test-book name")
        rows.append(r)
    if head is None:
        raise InputError(f"lexicon {Path(path).name}: empty")
    if problems:
        raise InputError("lexicon refused:\n  " + "\n  ".join(problems))
    lex = {}
    for r in rows:
        lex.setdefault(r["kind"], {}).setdefault(r["language"], []).append(r)
    return lex


def lex_rows(lex, kind, lang):
    return list(lex.get(kind, {}).get(lang, []))


# ---------------------------------------------------------------------------------------------------------------
# Goods from the two strings.xml files (T16).

def load_goods(strings=None):
    """{language: (list of (trade, word) sorted, {"starters": arrays, "items": arrays}, {"starters": dropped, "items": dropped})}."""
    strings = strings or STRINGS
    bad_words = {key(w) for w in SETS._NAME_WORDS + SETS._GOODS_WORDS}
    out = {}
    for lang in LANGS:
        with open(strings[lang], "rb") as f:
            root = ET.parse(f).getroot()
        seen, arrays, dropped = set(), {"starters": 0, "items": 0}, {"starters": 0, "items": 0}
        for arr in root.findall("string-array"):
            m = re.fullmatch(r"vocab_([a-z]+)_(starters|items)", arr.get("name", ""))
            if not m:
                continue
            trade, kind = m.groups()
            arrays[kind] += 1
            for it in arr.findall("item"):
                raw = (it.text or "").replace("\\'", "'").replace('\\"', '"').strip()
                words = {key(w) for w in re.findall(r"[^\W\d_]+", raw)}
                if words & bad_words or any(f" {key(p)} " in f" {key(raw)} " for p in SETS._NAME_PHRASES):
                    dropped[kind] += 1
                    continue
                word = " ".join(raw.lower().split())
                if not word or any(unicodedata.category(c).startswith("L") and "LATIN" not in unicodedata.name(c, "")
                                   for c in word) or re.search(r"[\t{}]", word):
                    continue
                seen.add((trade, word))
        out[lang] = (sorted(seen), arrays, dropped)
    return out


def load_trade_units(strings=None):
    """{trade: sorted unit keys} from the vocab_<trade>_units arrays of the English strings.xml (keys, translatable=false)."""
    strings = strings or STRINGS
    with open(strings["en"], "rb") as f:
        root = ET.parse(f).getroot()
    out = {}
    for arr in root.findall("string-array"):
        m = re.fullmatch(r"vocab_([a-z]+)_units", arr.get("name", ""))
        if not m:
            continue
        keys = [(it.text or "").strip().lower() for it in arr.findall("item")]
        bad = [k for k in keys if k not in UNIT_KEYS]
        if bad:
            raise InputError(f"vocab_{m.group(1)}_units holds {bad}, not app unit keys {list(UNIT_KEYS)}")
        out[m.group(1)] = sorted(set(keys))
    return out


# ---------------------------------------------------------------------------------------------------------------
# Frames (T1).

FRAME_COLUMNS = ("frame_id", "form_row", "language", "text", "meaning", "payer", "status", "ambiguity", "partner_of",
                 "situation", "note")
MEANING_CODES = {"GAYE": "entry_gave", "MILE": "entry_got", "LENE": "to_get", "DENE": "to_give", "KOI NAHI": "none",
                 "PATA NAHI": "?"}
# The owner's codes of the four new form groups (docs/k2-frames-form-{S,P,K,I}.md section 2), each to its meaning id in
# docs/hudhud-label-map.tsv (T38 holds the codes equal to the forms' tables and every id to the map). Not money meanings: their
# rows are NO_ENTRY and go to the non-bank files (expected_of), never to the bank.
NEW_MEANING_CODES = {
    # S (shop money figures)
    "AAJ KA KHULASA": "today_summary", "AAJ KI SALE": "sales_today", "SALE": "sales_period", "MUNAFA": "profit",
    "WASOOLI": "collected", "GALLA": "drawer", "POORI KITAB": "book_summary", "CASHBOOK": "cashbook_today",
    "WAPSI": "returns_today",
    # P (people)
    "ZYADA": "who_owes_most", "KAM": "who_owes_least", "NAHI DIYA": "not_paid", "ABHI DENGE": "likely_payers",
    "HISAAB": "party_balance", "AAKHRI": "party_last_payment", "HAD": "party_limit", "WADA": "party_promise",
    "KAB DEGA": "party_when_pays", "TAFSEEL": "party_details",
    # K (goods and stock)
    "EXPIRY": "expiring", "KAM STOCK": "low_stock", "NUMBER": "party_phone", "QEEMAT": "goods_price", "STOCK": "goods_stock",
    "SUPPLIER": "goods_suppliers", "KHARIDAR": "goods_buyers", "BIKA": "goods_sold", "CHEQUE": "cheques_status",
    "QIST": "plans_status", "TANKHWAH": "staff_salary", "MAAL AAYA": "deliveries", "KIS NE LIKHA": "activity",
    # I (the shop and the app)
    "MALIK KA NAAM": "owner_name", "BANANE WALA": "maker", "APP": "app_about", "PRIVACY": "privacy", "ZABAN": "languages",
    "TAREEKH": "date_time", "DUKAAN": "shop_info", "GINTI CUSTOMER": "count_customers", "GINTI CHEEZEIN": "count_products",
    "BILL": "bills_today", "INVOICE": "invoices_today", "TICKET": "tickets_today", "ENTRIES": "entries_today",
    "CALCULATOR": "calculator_uses", "APP KHULI": "app_opens", "BACKUP": "backup_status", "MADAD": "help_howto"}
assert not set(NEW_MEANING_CODES) & set(MEANING_CODES)
MEANING_CODES.update(NEW_MEANING_CODES)
# A meaning that the filled {WINDOW} decides (T37). The engine splits the figure the same way: Hudhud.labelOf(Ask.Period) gives
# sales_today for window TODAY, else sales_period. No other pair has this shape: every other label that takes a window is one
# meaning for every span (label map: bills_today, cashbook_today, returns_today, profit ...).
WINDOW_DERIVED = ("sales_today", "sales_period")


def derive_meaning(meaning, slots, window):
    """The meaning label of a filled row: never copied for a window-decided meaning (T37); copied byte for byte otherwise (T14)."""
    if meaning in WINDOW_DERIVED and "WINDOW" in slots:
        return "sales_today" if window == "TODAY" else "sales_period"
    return meaning
PAYER_CODES = {"DUKAAN": "SHOP", "PARTY": "PARTY", "KOI NAHI": "NONE", "PATA NAHI": "?"}
STATUS_CODES = {"HUA": "DONE", "HOGA": "FUTURE", "NAHI HUA": "NEGATED", "AGAR": "CONDITIONAL", "SAWAL": "QUESTION",
                "PATA NAHI": "UNSTATED"}
AMBIGUITIES = ("NONE", "PERSON", "CURRENCY", "AMOUNT", "PAYER_PAYEE", "STATUS", "OTHER",
               "PRODUCT", "WINDOW", "GOODS")   # last three: docs/label-schema-30nov2026.md (PRODUCT, WINDOW: section 1a; GOODS: PROPOSED)
PATA_NEEDS = {"meaning": "OTHER", "payer": "PAYER_PAYEE", "status": "STATUS"}

PAST_WORDS = {"diye", "diya", "di", "liye", "liya", "li", "kiya", "kiye", "bheje", "bheja", "mile", "mila", "aaye", "aaya",
              "gaye", "gaya", "tha", "thi", "hua", "hui", "chukaye", "lautaye", "paid", "gave", "sent", "got", "received",
              "did", "was", "were", "owed", "took", "returned"}
FUTURE_WORDS = {"dega", "degi", "denge", "dunga", "dungi", "doonga", "lega", "legi", "lenge", "lunga", "bhejega", "hoga",
                "hogi", "aayega", "karega", "will", "shall"}
QUESTION_WORDS = {"kitna", "kitne", "kitni", "kya", "how", "what"}
INTEREST_WORDS = {"sood", "byaj", "interest"}
PHONE_RE = re.compile(r"(?<!\w)(?:\+|00)?\d(?:[ \-]?\d){6,}(?!\w)")


class Frame:
    pass


def _detect_amount_literal(text, lang, lex):
    """(text with the literal as {AMT}, family) or (text, None); raises ValueError on two literals."""
    forms = sorted(lex_rows(lex, "amount", lang), key=lambda r: (-len(r["form"]), r["form"]))
    for r in forms:
        pat = re.compile(r"(?<![\w,.{])" + re.escape(r["form"]) + r"(?![\w,{])")
        if pat.search(text):
            new = pat.sub("{AMT}", text, count=1)
            for r2 in forms:
                if re.search(r"(?<![\w,.{])" + re.escape(r2["form"]) + r"(?![\w,{])", new):
                    raise ValueError("two literal amounts: write {AMT1} and {AMT2}")
            return new, r["family"]
    return text, None


def _verb_tense(toks, status):
    words = set(toks)
    past, fut = bool(words & PAST_WORDS), bool(words & FUTURE_WORDS)
    if "{VERB}" in toks:
        past, fut = past or status == "DONE", fut or status == "FUTURE"
    return "both" if past and fut else "past" if past else "future" if fut else "none"


def time_allowed(frame, lex):
    """The time words a frame may take (section 1 and 2.1 step 2; T10)."""
    if "WHEN" not in frame.slots:
        return []
    fam = "day" if re.search(r"\b(on|by)\s+\{WHEN\}", frame.template) else "phrase"
    out = []
    for r in lex_rows(lex, "time", frame.language):
        if r["family"] != fam:
            continue
        t, st, vt = r["tense"], frame.status, frame.verb_tense
        if t == "either":
            ok = vt != "none"
        elif t == "past":
            ok = st != "FUTURE" and vt != "future" and (st == "DONE" or vt in ("past", "both"))
        else:
            ok = st != "DONE" and vt != "past" and (st == "FUTURE" or vt in ("future", "both"))
        if ok:
            out.append((r["form"], r["tense"]))
    return sorted(out)


def window_allowed(frame, lex):
    """The reporting spans a {WINDOW} frame may take (T34): a past-only span never in a FUTURE frame or beside a future (or a mixed)
    verb; a future-only span never in a DONE frame or beside a past verb; an 'either' span ("is mahine", "aaj") always. Unlike
    {WHEN}, an 'either' span needs no tense verb: "is mahine" is never read as two days."""
    if "WINDOW" not in frame.slots:
        return []
    out = []
    for r in lex_rows(lex, "window", frame.language):
        t, st, vt = r["tense"], frame.status, frame.verb_tense
        if t == "past":
            ok = st != "FUTURE" and vt in ("past", "none")
        elif t == "future":
            ok = st != "DONE" and vt in ("future", "none")
        else:
            ok = True
        if ok:
            out.append((r["form"], r["value"], r["tense"]))
    return sorted(out)


def load_frames(paths, lex):
    """(frames by id in file order, refused partner links). Raises InputError naming every bad frame_id."""
    problems, frames, seen_text = [], [], {}
    for path in paths:
        text = _read(path)
        head = None
        before, pbefore = len(frames), len(problems)
        for n, raw in enumerate(text.splitlines(), 1):
            if not raw.strip() or raw.startswith("#"):
                continue
            cells = raw.split("\t")
            if head is None:
                head = [c.strip().lower() for c in cells]
                missing = [c for c in FRAME_COLUMNS if c not in head]
                if missing:
                    raise InputError(f"frames {Path(path).name}:{n}: header lacks {missing} (read by name)")
                continue
            if len(cells) != len(head):
                problems.append(f"{Path(path).name}:{n}: {len(cells)} cells, the header has {len(head)}")
                continue
            r = {h: c.strip() for h, c in zip(head, cells)}
            fid = r["frame_id"] or f"(line {n})"
            bad = []
            if not re.fullmatch(r"[A-Z][0-9]{3}", r["frame_id"]):
                bad.append("frame_id must look like F001 or G001")
            lang = LANG_CODES.get(r["language"])
            if lang is None:
                bad.append(f"language '{r['language']}' (UR, EN, ur-Latn or en)")
            for col in ("meaning", "payer", "status"):
                if not r[col]:
                    bad.append(f"blank {col} cell (write PATA NAHI where it is not known)")
            meaning = MEANING_CODES.get(r["meaning"]) if r["meaning"] else None
            payer = PAYER_CODES.get(r["payer"]) if r["payer"] else None
            status = STATUS_CODES.get(r["status"]) if r["status"] else None
            if r["meaning"] and meaning is None:
                bad.append(f"unknown meaning code '{r['meaning']}' (one of {list(MEANING_CODES)})")
            if r["payer"] and payer is None:
                bad.append(f"unknown payer code '{r['payer']}' (one of {list(PAYER_CODES)})")
            if r["status"] and status is None:
                bad.append(f"unknown status code '{r['status']}' (one of {list(STATUS_CODES)})")
            amb = r["ambiguity"] or "NONE"
            if amb not in AMBIGUITIES:
                bad.append(f"unknown ambiguity code '{r['ambiguity']}' (blank or one of {list(AMBIGUITIES)})")
            if not r["situation"]:
                bad.append("blank situation (the form hint's short name, copied, never invented)")
            body = r["text"]
            if not body:
                bad.append("empty text")
            # what the text may not hold
            letters = [c for c in body if unicodedata.category(c).startswith("L")]
            if any("LATIN" not in unicodedata.name(c, "") for c in letters):
                bad.append("a non-Latin letter (Roman Urdu and English frames only)")
            bare = SLOT_RE.sub(" ", body)
            for w in re.findall(r"[^\W\d_]+", bare):
                if w[0].isupper() and len(w) >= 3 and not w.isupper():
                    bad.append(f"capital word '{w}' (a name? write {{N}}, else small letters)")
            if PHONE_RE.search(bare):
                bad.append("a phone-shaped number")
            folded = {key(w) for w in re.findall(r"[^\W\d_]+", bare)}
            for w in SETS._NAME_WORDS + SETS._GOODS_WORDS:
                if key(w) in folded:
                    bad.append(f"a test-book name or good ('{w}')")
            for p in SETS._NAME_PHRASES:
                if f" {key(p)} " in f" {key(bare)} ":
                    bad.append(f"a test-book name ('{p}')")
            if has_app_name(body):
                bad.append("the app's internal name (never in a frame or a row)")
            if has_assistant_name(body):
                bad.append("the assistant's name (never in a frame or a row)")
            unknown = [s for s in SLOT_RE.findall(body) if s not in KNOWN_SLOTS]
            if unknown:
                bad.append(f"unknown slot(s) {['{' + s + '}' for s in unknown]} (allowed: {list(KNOWN_SLOTS)})")
            # label consistency (the owner's codes are returned, never repaired)
            if meaning == "entry_gave" and payer and payer != "SHOP":
                bad.append(f"GAYE (entry_gave: the shop pays) needs payer DUKAAN, the frame has {r['payer']} (label schema section 1)")
            if meaning == "entry_got" and payer and payer != "PARTY":
                bad.append(f"MILE (entry_got: the party pays) needs payer PARTY, the frame has {r['payer']} (label schema section 1)")
            if meaning in ("entry_gave", "entry_got") and status and status != "DONE":
                bad.append(f"{r['meaning']} needs status HUA (only DONE opens an entry)")
            if meaning in ("to_get", "to_give") and status and status != "QUESTION":
                bad.append(f"{r['meaning']} needs status SAWAL (the READ questions, D36a)")
            low = lower_keep_slots(body)
            toks = tokens(low)
            if meaning in ("to_get", "to_give"):
                if "?" not in toks and not (set(toks) & QUESTION_WORDS):
                    bad.append(f"an owing STATEMENT labelled {r['meaning']}: a statement is KOI NAHI + HOGA (D36a)")
                elif "{N}" in toks:
                    bad.append(f"a question about one named person's balance labelled {r['meaning']}: it is KOI NAHI + SAWAL")
            patas = [c for c in ("meaning", "payer", "status") if r[c] == "PATA NAHI"]
            if len(patas) > 1:
                bad.append(f"PATA NAHI in {patas}: one ambiguity cell cannot hold two reasons")
            elif patas and amb != PATA_NEEDS[patas[0]]:
                bad.append(f"PATA NAHI in {patas[0]} needs ambiguity {PATA_NEEDS[patas[0]]}, the frame has {amb}")
            elif not patas and amb in ("STATUS", "PAYER_PAYEE") and r["status" if amb == "STATUS" else "payer"] != "PATA NAHI":
                bad.append(f"ambiguity {amb} without PATA NAHI in its cell")
            if toks.count("{N}") >= 2 and amb == "NONE":
                bad.append("two {N} slots with ambiguity blank (two persons are PERSON, label schema rule 1)")
            f = Frame()
            f.id, f.form_row, f.language, f.raw = r["frame_id"], r["form_row"], lang, body
            f.codes = (r["meaning"], r["payer"], r["status"], r["ambiguity"])
            f.meaning, f.payer, f.status, f.ambiguity = meaning, payer, status, amb
            f.partner_of, f.situation, f.note = r["partner_of"], r["situation"], r["note"]
            f.amount_family, f.currency_word, f.shape, f.warnings = None, None, "plain", []
            if lang and not bad:
                try:
                    low2, fam = _detect_amount_literal(low, lang, lex)
                except ValueError as e:
                    bad.append(str(e))
                    low2, fam = low, None
                if fam and "{AMT}" in toks:
                    bad.append("both {AMT} and a literal amount")
                f.amount_family = fam
                cur = sorted({c["form"] for c in lex_rows(lex, "currency2", lang)
                              if re.search(r"(?<!\w)" + re.escape(c["form"]) + r"(?!\w)", low2)})
                if cur and amb == "NONE":
                    bad.append(f"second-currency word {cur} with ambiguity blank (a second currency is CURRENCY)")
                if cur and amb == "CURRENCY":
                    f.currency_word = max(cur, key=len)
                    low2 = re.sub(r"(?<!\w)" + re.escape(f.currency_word) + r"(?!\w)", "{CUR}", low2, count=1)
                if re.search(r"\d", SLOT_RE.sub(" ", low2)):
                    bad.append("a literal number that is not a lexicon amount form (write {AMT})")
                t2 = tokens(low2)
                if "{AMT1}" in t2 or "{AMT2}" in t2:
                    if t2.count("{AMT1}") != 1 or t2.count("{AMT2}") != 1 or "{AMT}" in t2:
                        bad.append("{AMT1} and {AMT2} come once each, without {AMT}")
                    elif re.search(r"\{AMT1\}\s+(?:nahi|nahin|no|not)\s*,?\s*\{AMT2\}", low2) or \
                            re.search(r"\b(?:not|no)\s+\{AMT1\}\s*,?\s*\{AMT2\}", low2):
                        f.shape = "self"
                    elif re.search(r"\{AMT1\}\s+(?:ya|or)\s+\{AMT2\}", low2):
                        f.shape = "either"
                        if amb not in ("OTHER", "AMOUNT"):
                            bad.append(f"an either-or amount needs ambiguity OTHER (K2 design 12.5) or AMOUNT (the label schema's own "
                                       f"'500 ya 700' example): both mean CLARIFY, no single amount in the sidecar; the frame has {amb}")
                    else:
                        bad.append("{AMT1}/{AMT2} only as '{AMT1} nahi, {AMT2}' (self-correction) or '{AMT1} ya {AMT2}'")
                if amb == "CURRENCY" and not f.currency_word:
                    f.warnings.append(("CURRENCY", "no second-currency word of the lexicon in the text"))
                if amb == "AMOUNT" and f.shape not in ("either", "self"):
                    f.warnings.append(("AMOUNT", "no second-amount shape ({AMT1} ya {AMT2} / {AMT1} nahi, {AMT2}) in the text"))
                f.template = low2
                f.tokens = t2
                f.slots = sorted({s for s in SLOT_RE.findall(low2)})
                f.verb_tense = _verb_tense(t2, status)
                if "VERB" in f.slots and status and not [v for v in lex_rows(lex, "verb", lang)
                                                         if v["tense"] == status and v["family"] in ("any", meaning)]:
                    bad.append(f"{{VERB}} has no lexicon verb for status {status}")
                if "WHEN" in f.slots and status and not time_allowed(f, lex):
                    bad.append("{WHEN} has no time word that fits its tense (an 'either' word needs a tense-marked verb)")
                twice = sorted({x for x in t2 if SLOT_RE.fullmatch(x) and x != "{N}" and t2.count(x) > 1})
                if twice:
                    bad.append(f"{twice} more than once: every copy of a slot gets the SAME value ('x aur x'); two different "
                               "values need two slots ({AMT1}/{AMT2}), and none exists yet for goods, units or spans")
                if "WINDOW" in f.slots and "WHEN" in f.slots:
                    bad.append("{WINDOW} and {WHEN} in one frame (two time words could disagree; write one)")
                elif "WINDOW" in f.slots and status and not window_allowed(f, lex):
                    bad.append("{WINDOW} has no reporting span that fits its tense")
                if "UNIT" in f.slots and not lex_rows(lex, "unit", lang):
                    bad.append("{UNIT} but the lexicon has no unit of this language")
                tkey = key(SLOT_RE.sub(lambda m: f" slot{m.group(1).lower()} ", low))
                if tkey in seen_text:
                    bad.append(f"the same text as frame {seen_text[tkey]} (a duplicate cannot double its cap)")
                seen_text.setdefault(tkey, f.id)
                f.interest = bool(set(t2) & INTEREST_WORDS)
            if any(x.id == f.id for x in frames):
                bad.append("duplicate frame_id")
            for b in bad:
                problems.append(f"frame {fid}: {b}")
            frames.append(f)
        if head is None or (len(frames) == before and len(problems) == pbefore):
            raise InputError(f"frames {Path(path).name}: empty ({'no header' if head is None else 'a header and no frame'}); "
                             "an empty frames file is refused like an empty lexicon")
    if problems:
        raise InputError("frames refused (returned to the owner, nothing repaired):\n  " + "\n  ".join(problems))
    by_id = {f.id: f for f in frames}
    refused, order = [], {f.id: i for i, f in enumerate(frames)}
    for f in frames:
        f.links = []
    for f in frames:
        p = f.partner_of
        if not p:
            continue
        other = by_id.get(p)
        why = None
        if other is None or order[p] >= order[f.id]:
            why = f"partner_of '{p}' does not name an earlier frame"
        elif other.language != f.language:
            why = "the two frames are in different languages"
        else:
            d = token_distance(other.tokens, f.tokens)
            if d != 1:
                why = f"the texts differ by {d} tokens, not one"
        if why:
            refused.append((f.id, p, why))
        else:
            f.links.append(p)
    return frames, refused


# ---------------------------------------------------------------------------------------------------------------
# Labels: one table lookup each (section 3), never typed.

MIRROR = {"SHOP": "PARTY", "PARTY": "SHOP", "NONE": "NONE", "?": "?"}


def expected_of(meaning, status, ambiguity):
    if ambiguity != "NONE" or meaning == "?":
        return "CLARIFY"
    if meaning in ("entry_gave", "entry_got") and status == "DONE":
        return "DRAFT"
    if meaning in ("to_get", "to_give") and status == "QUESTION":
        return "ANSWER"
    return "NO_ENTRY"


def cash_direction_of(payer, status, ambiguity):
    if ambiguity != "NONE" or payer == "?":
        return "CLARIFY"
    if status != "DONE":
        return "NONE"
    payee = MIRROR[payer]
    return "IN" if payee == "SHOP" else "OUT" if payer == "SHOP" else "NONE"


def bucket_of(meaning, status, ambiguity):
    return "bank" if expected_of(meaning, status, ambiguity) in ("DRAFT", "ANSWER") else "nonbank"


# The labels of a code-rule partner come from the named rule of hudhud_pairs.RULES (label=rule), never from judgement.
RULE_STATUS = {"side": "DONE", "not": "NEGATED", "future": "FUTURE"}


def rule_labels(rule, to, parent):
    if rule not in RULE_STATUS:
        return None
    payer = MIRROR[parent["payer"]] if rule == "side" else parent["payer"]
    return {"meaning": to or "none", "payer": payer, "status": RULE_STATUS[rule], "ambiguity": "NONE"}


# ---------------------------------------------------------------------------------------------------------------
# Expansion.

def cell_of(trade):
    return trade or "neutral"


def cell_cap(lang, cell):
    t = CELL_TARGETS[lang]["neutral" if cell == "neutral" else "big" if cell in BIG_TRADES else "other"]
    return min(CAP_FRAME, int(0.05 * t))


class Gen:
    def __init__(self, frames, refused, lex, goods, seed, val_share, excluded, units=None):
        self.lex, self.goods, self.seed = lex, goods, seed
        self.units = units or {}
        self.rows, self.keys = [], {}
        self.stats, self.refused_links, self.excluded_frames = {}, list(refused), []
        self.frames = [f for f in frames if f.situation not in excluded]
        self.excluded_frames = [f.id for f in frames if f.situation in excluded]
        ids = {f.id for f in self.frames}
        for f in self.frames:
            for p in list(f.links):
                if p not in ids:
                    f.links.remove(p)
                    self.refused_links.append((f.id, p, "the partner frame's situation is excluded"))
        self.by_id = {f.id: f for f in self.frames}
        self.warnings = {}
        for f in self.frames:
            for kind, why in getattr(f, "warnings", []):
                self.warnings.setdefault((kind, why), []).append(f.id)
        self.groups = self._groups()
        self.split = self._split(val_share)
        self.amount_split = self._amount_split(val_share)
        self.counts, self.cell_counts, self.idx = {}, {}, {}

    def _groups(self):
        parent = {f.id: f.id for f in self.frames}

        def find(x):
            while parent[x] != x:
                x = parent[x]
            return x
        for f in self.frames:
            for p in f.links:
                a, b = find(f.id), find(p)
                if a != b:
                    lo, hi = sorted((a, b))
                    parent[hi] = lo
        groups = {}
        for f in self.frames:
            groups.setdefault(find(f.id), []).append(f)
        # a group whose shared domains are empty is broken at its last link (the link is refused, frames kept)
        out = {}
        for root in sorted(groups):
            members = sorted(groups[root], key=lambda f: f.id)
            if len(members) > 1 and any(not d for d in self._domains(members, None).values()):
                for f in members:
                    for p in f.links:
                        self.refused_links.append((f.id, p, "the pair has no shared slot value (time words or amount family)"))
                    f.links = []
                for f in members:
                    out[f.id] = [f]
            else:
                out[root] = members
        return out

    def _split(self, share):
        """{group root: 'train' | 'validation'} per language, by frame family (12.6)."""
        split = {r: "train" for r in self.groups}
        if share <= 0:
            return split
        for lang in LANGS:
            roots = sorted([r for r, m in self.groups.items() if m[0].language == lang], key=lambda r: _order(self.seed, "split", r))
            if len(roots) < 2:
                continue
            total = sum(len(self.groups[r]) for r in roots)
            val = 0
            for r in roots:
                if val >= share * total or val + len(self.groups[r]) > total - 1:
                    break
                split[r] = "validation"
                val += len(self.groups[r])
        return split

    def _amount_split(self, share):
        """{language: set of validation-only amount VALUES}; every family keeps at least one training value."""
        out = {lang: set() for lang in LANGS}
        if share <= 0:
            return out
        for lang in LANGS:
            rows = lex_rows(self.lex, "amount", lang)
            values = sorted({r["value"] for r in rows}, key=lambda v: _order(self.seed, "amount", lang, v))
            fam_vals = {}
            for r in rows:
                fam_vals.setdefault(r["family"], set()).add(r["value"])
            want = max(1, round(share * len(values))) if len(values) >= 3 else 0
            for v in values:
                if len(out[lang]) >= want:
                    break
                if all(fv - (out[lang] | {v}) for fv in fam_vals.values()):
                    out[lang].add(v)
        return out

    def _amounts(self, lang, family, split):
        """Amount forms of a language (and family); split None = every value (used before the split exists)."""
        val = self.amount_split[lang] if split else set()
        out = []
        for r in lex_rows(self.lex, "amount", lang):
            if family and r["family"] != family:
                continue
            if split and (r["value"] in val) != (split == "validation"):
                continue
            out.append((r["form"], r["value"], r["family"]))
        return sorted(out)

    def _domains(self, members, split):
        lang = members[0].language
        d = {}
        slots = sorted({s for f in members for s in f.slots})
        for s in slots:
            users = [f for f in members if s in f.slots]
            if s == "N":
                d[s] = ["{NAME}"]
            elif s in ("AMT", "AMT1", "AMT2"):
                fams = {f.amount_family for f in users if f.amount_family}
                if len(fams) > 1:
                    d[s] = []
                    continue
                d[s] = self._amounts(lang, next(iter(fams)) if fams else None, split)
            elif s == "GOODS":
                pool = self.goods[lang][0]
                rng = _seeded(self.seed, "goods", members[0].id)
                d[s] = sorted(rng.sample(pool, min(GOODS_PER_FRAME, len(pool))))
            elif s == "WHEN":
                sets_ = [set(time_allowed(f, self.lex)) for f in users]
                d[s] = sorted(set.intersection(*sets_))
            elif s == "CH":
                d[s] = sorted(r["form"] for r in lex_rows(self.lex, "channel", lang))
            elif s == "VERB":
                sets_ = [{v["form"] for v in lex_rows(self.lex, "verb", lang)
                          if v["tense"] == f.status and v["family"] in ("any", f.meaning)} for f in users]
                d[s] = sorted(set.intersection(*sets_))
            elif s == "WINDOW":
                sets_ = [set(window_allowed(f, self.lex)) for f in users]
                d[s] = sorted(set.intersection(*sets_))
            elif s == "UNIT":
                d[s] = sorted((r["form"], r["value"]) for r in lex_rows(self.lex, "unit", lang))
            elif s == "CUR":
                cw = users[0].currency_word
                forms = sorted(r["form"] for r in lex_rows(self.lex, "currency2", lang))
                if lang == "en":
                    forms = [x for x in forms if x.endswith("s") == cw.endswith("s")]
                d[s] = forms
        return d

    def _fill(self, frame, combo):
        def sub(m):
            s = m.group(1)
            v = combo[s]
            if s == "N":
                return "{NAME}"
            if s in ("AMT", "AMT1", "AMT2"):
                return v[0]
            if s == "GOODS":
                return v[1]
            if s in ("WHEN", "WINDOW", "UNIT"):
                return v[0]
            return v
        return " ".join(SLOT_RE.sub(sub, frame.template).split())

    def _row(self, frame, combo, split):
        text = self._fill(frame, combo)
        trade = combo["GOODS"][0] if "GOODS" in frame.slots else ""
        amt = amt_first = form = ""
        if "AMT" in frame.slots:
            form, amt = combo["AMT"][0], combo["AMT"][1]
        if frame.shape == "self":
            form, amt, amt_first = combo["AMT2"][0], combo["AMT2"][1], combo["AMT1"][1]
        window = combo["WINDOW"][1] if "WINDOW" in frame.slots else ""
        meaning = derive_meaning(frame.meaning, frame.slots, window)
        bucket = bucket_of(meaning, frame.status, frame.ambiguity)
        return {"language": frame.language, "frame_id": frame.id, "frame": frame, "text": text, "split": split,
                "meaning": meaning, "payer": frame.payer, "status": frame.status, "ambiguity": frame.ambiguity,
                "bucket": bucket, "role": "main", "parent_id": "", "pair_id": "", "trade": trade,
                "amount": amt, "amount_first": amt_first, "amount_form": form,
                "goods": combo["GOODS"][1] if "GOODS" in frame.slots else "",
                "when": combo["WHEN"][0] if "WHEN" in frame.slots else "", "when_tense": combo["WHEN"][1] if "WHEN" in frame.slots else "",
                "channel": combo.get("CH", "") if "CH" in frame.slots else "", "verb": combo.get("VERB", "") if "VERB" in frame.slots else "",
                "window": combo["WINDOW"][1] if "WINDOW" in frame.slots else "",
                "window_form": combo["WINDOW"][0] if "WINDOW" in frame.slots else "",
                "unit": combo["UNIT"][1] if "UNIT" in frame.slots else "",
                "unit_form": combo["UNIT"][0] if "UNIT" in frame.slots else "",
                "has_amount": bool({"AMT", "AMT1", "AMT2"} & set(frame.slots)), "noise_ops": "", "diff_words": [],
                "situation": frame.situation, "source_kind": "K2" if frame.slots else "K1"}

    def _partners(self, row):
        if row["bucket"] != "bank" or row["meaning"] not in ("entry_gave", "entry_got"):
            return []
        out = []
        for rule, new, to, expect in _pairs().partners(row["language"], row["meaning"], row["text"]):
            lab = rule_labels(rule, to, row)
            if not lab:
                continue
            p = dict(row)
            p.update(lab)
            p.update({"text": new, "role": f"rule:{rule}", "rule": rule, "expect": expect or "",
                      "bucket": "pair", "file": "additions" if to else "rules", "noise_ops": "",
                      "source_kind": "K2"})
            out.append(p)
        return out

    def expand(self):
        for root in sorted(self.groups):
            members = self.groups[root]
            split = self.split[root]
            st = {"candidates": 0, "kept_units": 0, "exact": 0, "near": 0, "cap": 0, "same_amount": 0, "unit_trade": 0}
            for f in members:
                self.stats[f.id] = st
            dom = self._domains(members, split)
            names = sorted(dom)
            if any(not dom[n] for n in names):
                st["empty_slot"] = [n for n in names if not dom[n]]
                continue
            total = 1
            for n in names:
                total *= len(dom[n])
            rng = _seeded(self.seed, "frame", root)
            idxs = list(range(total)) if total <= CANDIDATE_CAP else sorted(rng.sample(range(total), CANDIDATE_CAP))
            rng.shuffle(idxs)
            st["candidates"] = len(idxs)
            pair_id = f"p-{root}" if len(members) > 1 else ""
            for ix in idxs:
                combo, rest = {}, ix
                for n in reversed(names):
                    combo[n] = dom[n][rest % len(dom[n])]
                    rest //= len(dom[n])
                if "AMT1" in combo and combo["AMT1"][1] == combo["AMT2"][1]:
                    st["same_amount"] += 1
                    continue
                if "UNIT" in combo and "GOODS" in combo and self.units.get(combo["GOODS"][0]) and \
                        combo["UNIT"][1] not in self.units[combo["GOODS"][0]]:
                    st["unit_trade"] += 1   # a unit the goods word's trade does not sell in (T35)
                    continue
                self._try_unit(members, combo, split, pair_id, st)
        return self

    def _try_unit(self, members, combo, split, pair_id, st):
        unit = []
        for f in members:
            r = self._row(f, combo, split)
            r["pair_id"] = pair_id
            r["file"] = "additions" if r["bucket"] == "bank" else "nonbank"
            unit.append(r)
        if len(members) > 1:
            for r in unit:
                others = [o for o in unit if o is not r]
                rt = tokens(r["text"])
                r["diff_words"] = sorted({w for o in others for w in rt if w not in tokens(o["text"])})
        mains = list(unit)
        if len({key(r["text"]) for r in mains}) != len(mains):
            st["exact"] += 1
            return
        if any(key(r["text"]) in self.keys for r in mains):
            st["exact"] += 1
            return
        unit_keys = {key(r["text"]) for r in mains}
        for r in mains:
            for p in self._partners(r):
                k = key(p["text"])
                if k in unit_keys or k in self.keys:
                    continue  # already in the pool: not written twice
                unit_keys.add(k)
                p["parent_row"] = r
                unit.append(p)
        # step 2: near-duplicates inside one frame (the unit's own members are never compared with each other)
        for r in unit:
            nk = near_key(r["text"])
            g = _grams(nk)
            r["near_key"], r["grams"] = nk, g
            for o in self.rows:
                if o["frame_id"] == r["frame_id"] and (o["near_key"] == nk or jaccard(g, o["grams"]) >= NEAR):
                    st["near"] += 1
                    return
        # budgets: the frame's 60 and its share of the row's cell
        need, cneed = {}, {}
        for r in unit:
            need[r["frame_id"]] = need.get(r["frame_id"], 0) + 1
            c = (r["frame_id"], cell_of(r["trade"]))
            cneed[c] = cneed.get(c, 0) + 1
        if any(self.counts.get(f, 0) + n > CAP_FRAME for f, n in need.items()) or \
                any(self.cell_counts.get(c, 0) + n > cell_cap(self.by_id[c[0]].language, c[1]) for c, n in cneed.items()):
            st["cap"] += 1
            return
        for r in unit:
            self._accept(r)
        st["kept_units"] += 1

    def _accept(self, r):
        fid = r["frame_id"]
        self.idx[fid] = self.idx.get(fid, 0) + 1
        r["idx"] = self.idx[fid]
        r["id"] = f"k2-{fid}-{r['idx']:03d}"
        if r["role"].startswith("rule:"):
            r["parent_id"] = r.pop("parent_row")["id"]
        self.counts[fid] = self.counts.get(fid, 0) + 1
        c = (fid, cell_of(r["trade"]))
        self.cell_counts[c] = self.cell_counts.get(c, 0) + 1
        self.keys[key(r["text"])] = r["id"]
        if "near_key" not in r:
            r["near_key"] = near_key(r["text"])
            r["grams"] = _grams(r["near_key"])
        self.rows.append(r)

    # ----- noise (K7), as copies inside the frame's cap
    def amount_form_in(self, r, text):
        """The lexicon amount form of the row's language that the (noisy) text still holds and whose value is the row's amount
        (longest form first; the LAST one in the text, as a self-correction's label is its last amount), else ''."""
        if not r["has_amount"] or r["amount"] == "":
            return ""
        forms = sorted(lex_rows(self.lex, "amount", r["language"]), key=lambda x: (-len(x["form"]), x["form"]))
        taken, found = [], []
        for x in forms:
            for m in re.finditer(r"(?<![\w,.{])" + re.escape(x["form"]) + r"(?![\w,{])", text):
                if any(m.start() < b and a < m.end() for a, b in taken):
                    continue
                taken.append((m.start(), m.end()))
                if x["value"] == r["amount"]:
                    found.append((m.start(), x["form"]))
        return max(found)[1] if found else ""

    def noise(self, share=NOISE_SHARE, asr=False):
        try:
            noisify, should_noise = _noise_api()
        except Exception as e:  # noqa: BLE001 (any failure to import means no noise)
            raise NoiseUnavailable(f"noise refused: scripts/hudhud_k2_noise.py could not be imported ({type(e).__name__}: {e}); "
                                   "run without --noise or finish that module first") from e
        params = inspect.signature(noisify).parameters
        if "lang" not in params and not any(p.kind is inspect.Parameter.VAR_KEYWORD for p in params.values()):
            raise NoiseUnavailable("noise refused: noisify() has no `lang` keyword, so it could swap an English row's words for Roman "
                                   "Urdu ones; add lang=None to scripts/hudhud_k2_noise.py (lang 'en' or 'ur-Latn') or run without --noise")
        protected_by_lang = {lang: sorted(r["form"] for r in lex_rows(self.lex, "protected", lang)) for lang in LANGS}
        eligible = sorted([r for r in self.rows if r["role"] == "main" and r["split"] == "train"],
                          key=lambda r: (r["language"], r["frame_id"], r["idx"]))
        noisy_per_frame = {}
        for i, r in enumerate(eligible):
            if not should_noise(i, len(eligible), self.seed, share=share):
                continue
            fid, c = r["frame_id"], (r["frame_id"], cell_of(r["trade"]))
            total = self.counts.get(fid, 0)
            if total + 1 > CAP_FRAME or self.cell_counts.get(c, 0) + 1 > cell_cap(r["language"], c[1]):
                continue
            if noisy_per_frame.get(fid, 0) + 1 > share * (total + 1):
                continue
            protected = protected_by_lang[r["language"]] + ["{NAME}", "{ITEM}"] + ([r["when"]] if r["when"] else []) + r["diff_words"]
            protected += [x for x in (r.get("window_form"), r.get("unit_form")) if x]   # the span and the unit are entities (T34/T35)
            nseed = int(_order(self.seed, "noise", r["id"])[:12], 16)
            try:
                text, ops = noisify(r["text"], protected, nseed, asr=asr, lang=r["language"])
            except TypeError as e:
                if "lang" in str(e):
                    raise NoiseUnavailable(f"noise refused: noisify() does not take the `lang` keyword ({e})") from e
                raise
            text = " ".join(str(text).split())
            ops = [str(o) for o in (ops or [])]
            if not ops or text == r["text"] or len(ops) > 2 or key(text) in self.keys:
                continue
            if text.count("{NAME}") != r["text"].count("{NAME}") or ("?" in text) != ("?" in r["text"]):
                continue
            n = dict(r)
            n.update({"text": text, "role": "noise", "parent_id": r["id"], "source_kind": "K2",
                      "noise_ops": "+".join(re.sub(r"[\s;,=\t]+", "_", o) for o in ops)})
            n["amount_form"] = self.amount_form_in(n, text)   # re-derived from the noisy text; the numeric amount stays (M5)
            n.pop("near_key", None)
            self._accept(n)
            noisy_per_frame[fid] = noisy_per_frame.get(fid, 0) + 1
        return self

    def across_frames(self):
        """Section 4 step 3: near pairs between rows of DIFFERENT frames (reported, never dropped)."""
        out = []
        rows = sorted(self.rows, key=lambda r: (r["language"], r["frame_id"], r["idx"]))
        for i, a in enumerate(rows):
            for b in rows[i + 1:]:
                if a["language"] != b["language"] or a["frame_id"] == b["frame_id"]:
                    continue
                if a["pair_id"] and a["pair_id"] == b["pair_id"]:
                    continue
                j = 1.0 if a["near_key"] == b["near_key"] else jaccard(a["grams"], b["grams"])
                if j >= NEAR:
                    out.append((a["id"], b["id"], round(j, 2)))
        return out


# ---------------------------------------------------------------------------------------------------------------
# Output.

SIDECAR = ("id", "language", "script", "task", "status", "family", "angle", "noise", "trade", "country", "source_kind",
           "rights_id", "frame_id", "generator_version", "situation", "bucket", "expected", "meaning", "payer", "payee",
           "transaction_status", "ambiguity", "cash_direction", "currency", "party", "amount", "pair_id", "noise_ops", "seed",
           "text_sha256", "text_raw", "text_key", "amount_first", "amount_form", "goods", "when", "channel", "split", "file",
           "frame_family", "parent_id", "form_row", "window", "unit", "label_source")
FILES = {"additions": "k2-additions.tsv", "nonbank": "k2-nonbank-additions.tsv", "rules": "k2-rules.tsv",
         "validation": "k2-validation.tsv"}


def _class_of(r):
    if r["role"].startswith("rule:"):
        return f"pair:{r['rule']};label=rule;parent={r['parent_id']}"
    c = f"k2:{r['frame_id']};label=owner"
    if r["pair_id"]:
        c += f";pair={r['pair_id']}"
    if r["noise_ops"]:
        c += f";noise={r['noise_ops']}"
    return c


def label_source_of(r):
    """The basis of a generated row's labels, the same fact as its class's `label=` token (_class_of)."""
    return "rule" if r["role"].startswith("rule:") else "owner"


def _file_meaning(r):
    if r["bucket"] in ("bank",) or (r["bucket"] == "pair" and r["file"] == "additions"):
        return r["meaning"]
    return "clarify" if expected_of(r["meaning"], r["status"], r["ambiguity"]) == "CLARIFY" else "none"


LEAK_FILES = (("nonbank", FILES["nonbank"]), ("validation", FILES["validation"]), ("rules", "k2-rules-leak.tsv"))


def run_commands(out):
    """The commands for the owner's PC: bank rows through the whole D25 path; every other file through the ledger check and the
    cycle's own leak check (`gate --leak-only`, never the bare gate)."""
    a = f"{out}/{FILES['additions']}"
    nb = f"{out}/{FILES['nonbank']}"
    cmds = [f"scripts/hudhud_cycle.sh --additions {a} --sealed <sealed dir> --reserve <reserve dir> "
            f"[--generative <C5 training dir>] --out build/hudhud-k2/cycle",
            f"python3 -I scripts/hudhud_claude_input_ledger.py --check --additions {nb} --sealed <sealed dir> "
            f"--reserve <reserve dir> [--generative <C5 training dir>]"]
    for tag, name in LEAK_FILES:
        cmds.append(f"python3 -I scripts/hudhud_cycle.py gate --leak-only --additions {out}/{name} --out {out}/leak-{tag} "
                    f"--sealed <sealed dir> --reserve <reserve dir>")
    return cmds


def render(gen, args_seed, frames_shas, lexicon_sha, excluded_sha, out_label, pools, across):
    rows = sorted(gen.rows, key=lambda r: (r["language"], r["frame_id"], r["idx"]))
    files = {k: [] for k in FILES}
    leak_rules = []
    side = ["\t".join(SIDECAR)]
    family_of = {f.id: root for root, m in gen.groups.items() for f in m}
    for r in rows:
        fkey = "validation" if r["split"] == "validation" else r["file"]
        source = "pair" if r["role"].startswith("rule:") else "claude-input"
        if r["file"] == "rules" and r["split"] != "validation":
            line = f"{r['language']}\t{r['text']}\t{r['expect']}\tpair:{r['rule']}"
        else:
            line = f"{r['language']}\t{_file_meaning(r)}\t{r['text']}\t{source}\t{_class_of(r)}"
        files[fkey].append(line)
        if fkey == "rules":
            leak_rules.append(f"{r['language']}\tnone\t{r['text']}\tpair\tpair:{r['rule']};label=rule;parent={r['parent_id']}")
        exp = expected_of(r["meaning"], r["status"], r["ambiguity"])
        shape = r["frame"].shape
        amount = "" if shape == "either" or not r["has_amount"] else str(r["amount"])
        rights = "RS-36+RS-03" if r["goods"] else "RS-36"
        rec = {"id": r["id"], "language": r["language"], "script": "Latn", "task": "money_direction", "status": "unreviewed",
               "family": "", "angle": "", "noise": "1" if r["noise_ops"] else "0", "trade": r["trade"], "country": "",
               "source_kind": r["source_kind"], "rights_id": rights, "frame_id": r["frame_id"], "generator_version": GENERATOR_VERSION,
               "situation": r["situation"], "bucket": r["bucket"], "expected": exp, "meaning": r["meaning"],
               "payer": r["payer"], "payee": MIRROR[r["payer"]], "transaction_status": r["status"], "ambiguity": r["ambiguity"],
               "cash_direction": cash_direction_of(r["payer"], r["status"], r["ambiguity"]),
               "currency": "SECOND" if r["ambiguity"] == "CURRENCY" else ("BOOK" if r["has_amount"] else "NONE"),
               "party": "{NAME}" if "{NAME}" in r["text"] else "NONE", "amount": amount, "pair_id": r["pair_id"],
               "noise_ops": r["noise_ops"], "seed": str(args_seed), "text_sha256": sha256_text(r["text"]),
               "text_raw": r["text"], "text_key": near_key(r["text"]),
               "amount_first": "" if shape == "either" else str(r["amount_first"]), "amount_form": "" if shape == "either" else r["amount_form"],
               "goods": r["goods"], "when": r["when"], "channel": r["channel"], "split": r["split"], "file": fkey,
               "frame_family": family_of.get(r["frame_id"], r["frame_id"]), "parent_id": r["parent_id"],
               "form_row": r["frame"].form_row, "window": r.get("window", ""), "unit": r.get("unit", ""),
               # T1 (4 Dec 2026): the label basis per row, said by the generator itself (the trainer reads it by this exact name):
               # a code partner's label comes from a hudhud_pairs rule, every other row's from the owner's frame (D25 a, D36b)
               "label_source": label_source_of(r)}
        side.append("\t".join(str(rec[c]).replace("\t", " ") for c in SIDECAR))
    texts = {FILES[k]: "".join(x + "\n" for x in v) for k, v in files.items()}
    texts["k2-rules-leak.tsv"] = "".join(x + "\n" for x in leak_rules)
    texts["k2-sidecar.tsv"] = "\n".join(side) + "\n"
    situations = sorted({r["situation"] for r in rows})
    texts["k2-situations.txt"] = "".join(s + "\n" for s in situations)
    texts["k2-report.md"] = report(gen, rows, pools, across, out_label)
    man = ["file\trows\tsha256\tseed\tgenerator_version\tframes_sha256\tlexicon_sha256"]
    for name in sorted(texts):
        n = len([x for x in texts[name].splitlines() if x]) - (1 if name == "k2-sidecar.tsv" else 0)
        man.append(f"{name}\t{n}\t{sha256_text(texts[name])}\t{args_seed}\t{GENERATOR_VERSION}\t{'+'.join(frames_shas)}\t{lexicon_sha}")
    man.append(f"excluded-situations\t-\t{excluded_sha or 'none'}\t{args_seed}\t{GENERATOR_VERSION}\t-\t-")
    man.append(f"situation-comparison-with-sealed-50\t-\tnot recorded by the generator (owner's PC, section 7b)\t-\t-\t-\t-")
    texts["k2-manifest.tsv"] = "\n".join(man) + "\n"
    return texts


def report(gen, rows, pools, across, out_label):
    L = ["# K2 generator report", "", f"generator {GENERATOR_VERSION}, seed {gen.seed}. Rows are Claude-input with the owner's "
         "labels (D36b); none is checked against the sealed, reserve or generative sets until the owner runs the commands "
         "below on his PC.", "", "## Run path (never the bare gate; D36e, T21)", ""]
    L += [f"    {c}" for c in run_commands(out_label)]
    L += ["", "The non-bank, validation and rules files are never given to hudhud_cycle.sh (their meanings are not bank meanings); "
          "each goes through the ledger check and the cycle's own `gate --leak-only` above (k2-rules-leak.tsv is k2-rules.tsv in the "
          "five-column layout that gate reads). The gate's leak check reads no meaning and writes only its own folder.", "",
          "## Per frame", "", "| frame | lang | split | situation | candidates | kept | rows | exact | near | cap | pairs | noisy |",
          "|---|---|---|---|---|---|---|---|---|---|---|---|"]
    fam_split = {f.id: gen.split[root] for root, m in gen.groups.items() for f in m}
    for f in sorted(gen.frames, key=lambda f: f.id):
        st = gen.stats.get(f.id, {})
        frows = [r for r in rows if r["frame_id"] == f.id]
        extra = f" (empty slot {st['empty_slot']})" if st.get("empty_slot") else ""
        L.append(f"| {f.id} | {f.language} | {fam_split.get(f.id)} | {f.situation} | {st.get('candidates', 0)}{extra} | "
                 f"{st.get('kept_units', 0)} | {len(frows)} | {st.get('exact', 0)} | {st.get('near', 0)} | {st.get('cap', 0)} | "
                 f"{len([r for r in frows if r['pair_id'] or r['role'].startswith('rule:')])} | "
                 f"{len([r for r in frows if r['noise_ops']])} |")
    if gen.warnings:
        L += ["", "## Warnings (labels the generator could not confirm from the text; nothing refused)", ""]
        for (kind, why), ids in sorted(gen.warnings.items()):
            L.append(f"WARNING: ambiguity {kind} but {why}: {', '.join(sorted(ids))}")
    L += ["", "## Refused partner links (both frames kept)", ""]
    L += [f"- {a} partner_of {b}: {why}" for a, b, why in sorted(gen.refused_links)] or ["- none"]
    L += ["", "## Excluded situations", ""]
    L += [f"- {fid}: every row removed (situation excluded)" for fid in gen.excluded_frames] or ["- none"]
    flagged = [f.id for f in gen.frames if getattr(f, "interest", False)]
    if flagged:
        L += ["", f"Interest words (sood/byaj/interest) in {flagged}: labelled as fact only; any ruling is for a qualified scholar."]
    L += ["", "## Pool share per language (ceiling 45 percent of the stated pool)", ""]
    for lang in LANGS:
        n = len([r for r in rows if r["language"] == lang])
        L.append(f"- {lang}: {n} rows of a {pools[lang]}-row pool = {100.0 * n / pools[lang]:.1f}% "
                 f"(ceiling {int(POOL_SHARE * pools[lang])})")
    L += ["", "## Cells (rows of one frame in one cell, against min(60, 5 percent of the cell))", ""]
    cells = {}
    for r in rows:
        cells.setdefault((r["language"], r["frame_id"], cell_of(r["trade"])), 0)
        cells[(r["language"], r["frame_id"], cell_of(r["trade"]))] += 1
    for (lang, fid, c), n in sorted(cells.items()):
        L.append(f"- {lang} {fid} {c}: {n} / {cell_cap(lang, c)}")
    L += ["", f"## Near pairs across frames (reported, not dropped): {len(across)}", ""]
    L += [f"- {a} ~ {b} ({j})" for a, b, j in across[:50]] or ["- none"]
    val = gen.amount_split
    L += ["", "## Validation split (12.6)", "", f"- validation frame families: {sorted(r for r, s in gen.split.items() if s == 'validation')}"]
    L += [f"- {lang} validation-only amount values: {sorted(val[lang])}" for lang in LANGS]
    L += ["", "The measured-set check of section 4b is the cycle's own `gate --leak-only` (TODO-1 is done), run by the commands above on the "
          "owner's PC with his --sealed and --reserve folders. Not done here: the situation comparison with the sealed 50 "
          "(section 7b, the owner's PC). A no-slot frame's single row carries source_kind K1 (a K3 frame without a slot too)."]
    return "\n".join(L) + "\n"


def name_pools(lex, seed, share):
    names = sorted(r["form"] for lang in LANGS for r in lex_rows(lex, "name", lang))
    names = sorted(set(names), key=lambda n: _order(seed, "name", n))
    k = int(round(share * len(names))) if share > 0 else 0
    return sorted(names[k:]), sorted(names[:k])


def generate(frames_paths, lexicon_path, out, seed=DEFAULT_SEED, excluded_path=None, pool_ur=6000, pool_en=3000,
             names="placeholder", val_share=0.2, noise=False, asr=False, dry_run=False, strings=None, out_label=None):
    """Run the generator; returns (texts by file name, Gen). Raises InputError or NoiseUnavailable or ValueError."""
    if names != "placeholder":
        raise ValueError("--names literal is not part of v1 (section 2.2): rows write {NAME}")
    out = Path(os.path.realpath(out))
    if not _inside(out, ROOT / "build"):
        raise OutputRefused(f"--out {out} must resolve under {ROOT / 'build'} (a link is followed first): nothing written")
    frames_paths = [_guard_input(p, "--frames" if i == 0 else "--k3-frames") for i, p in enumerate(frames_paths)]
    lexicon_path = _guard_input(lexicon_path, "--lexicon")
    if excluded_path:
        excluded_path = _guard_input(excluded_path, "--excluded")
    lex = load_lexicon(lexicon_path)
    frames, refused = load_frames(frames_paths, lex)
    excluded = set()
    if excluded_path:
        excluded = {ln.strip() for ln in _read(excluded_path).splitlines() if ln.strip() and not ln.startswith("#")}
    goods = load_goods(strings)
    units = load_trade_units(strings) if any("UNIT" in f.slots for f in frames) else {}
    gen = Gen(frames, refused, lex, goods, seed, val_share, excluded, units).expand()
    if noise:
        gen.noise(asr=asr)
    pools = {"ur-Latn": pool_ur, "en": pool_en}
    for lang in LANGS:
        n = len([r for r in gen.rows if r["language"] == lang])
        if n > int(POOL_SHARE * pools[lang]):
            raise ValueError(f"pool ceiling: {n} {lang} rows exceed 45% of the {pools[lang]}-row pool "
                             f"({int(POOL_SHARE * pools[lang])}); share reached {100.0 * n / pools[lang]:.1f}%: nothing written")
    across = gen.across_frames()
    texts = render(gen, seed, [sha256_file(p) for p in frames_paths], sha256_file(lexicon_path),
                   sha256_file(excluded_path) if excluded_path else "", out_label or _label(out), pools, across)
    out.mkdir(parents=True, exist_ok=True)
    for name, body in sorted(texts.items()):
        if dry_run and name != "k2-report.md":
            continue
        _write(out / name, body)
    return texts, gen


def main(argv):
    if argv == ["--self-test"]:
        return self_test()
    ap = argparse.ArgumentParser(prog="hudhud_k2_generate.py", allow_abbrev=False,
                                 description="K2 template generator (code only; see the module header).")
    ap.add_argument("--frames", default=str(ROOT / "docs/hudhud-k1-frames.tsv"))
    ap.add_argument("--k3-frames", default=None)
    ap.add_argument("--lexicon", default=str(ROOT / "docs/hudhud-k2-lexicon.tsv"))
    ap.add_argument("--excluded", default=None)
    ap.add_argument("--out", default=str(ROOT / "build/hudhud-k2"), help="must resolve under <checkout>/build")
    ap.add_argument("--seed", type=int, default=DEFAULT_SEED)
    ap.add_argument("--names", choices=("placeholder", "literal"), default="placeholder")
    ap.add_argument("--pool-ur", type=int, default=6000)
    ap.add_argument("--pool-en", type=int, default=3000)
    ap.add_argument("--val-share", type=float, default=0.2)
    ap.add_argument("--noise", action="store_true")
    ap.add_argument("--asr", action="store_true")
    ap.add_argument("--dry-run", action="store_true")
    ap.add_argument("--report", action="store_true")
    ap.add_argument("--self-test", action="store_true")
    a = ap.parse_args(argv)
    if a.self_test:
        return self_test()
    if a.asr and not a.noise:
        print("--asr needs --noise")
        return 2
    paths = [a.frames] + ([a.k3_frames] if a.k3_frames else [])
    try:
        texts, gen = generate(paths, a.lexicon, a.out, a.seed, a.excluded, a.pool_ur, a.pool_en, a.names, a.val_share,
                              a.noise, a.asr, a.dry_run)
    except (InputError, NoiseUnavailable, ValueError, OSError) as e:
        print(f"hudhud_k2_generate: {e}")
        return 1 if "pool ceiling" in str(e) else 2
    for ln in texts["k2-report.md"].splitlines():
        if ln.startswith("WARNING:"):
            print(ln)
    if a.report:
        print(texts["k2-report.md"])
    n = {k: len([x for x in texts[v].splitlines() if x]) for k, v in FILES.items()}
    print(f"K2: {sum(n.values())} rows ({', '.join(f'{k} {v}' for k, v in n.items())}) -> {a.out}"
          f"{' (dry run: only k2-report.md written)' if a.dry_run else ''}")
    print("Next (the owner's PC; never the bare gate):")
    for c in run_commands(_label(os.path.realpath(a.out))):
        print("  " + c)
    return 0


# ---------------------------------------------------------------------------------------------------------------
# Self-test (sections 8 and 12). Invented fixture frames only; outputs to temporary folders.

FIXTURE_HEAD = "\t".join(FRAME_COLUMNS)
FIXTURE = [
    # frame_id, form_row, language, text, meaning, payer, status, ambiguity, partner_of, situation, note
    ("F001", "1", "UR", "{N} ne {AMT} {CH} se bheje", "MILE", "PARTY", "HUA", "", "", "ne-wallet", ""),
    ("F002", "2", "UR", "{N} ko {AMT} {CH} se bheje", "GAYE", "DUKAAN", "HUA", "", "F001", "ko-wallet", ""),
    ("F003", "9", "UR", "{N} ko {GOODS} {WHEN} diye", "GAYE", "DUKAAN", "HUA", "", "", "goods-credit", ""),
    ("F004", "7", "UR", "{N} {WHEN} {AMT} dega", "KOI NAHI", "PARTY", "HOGA", "", "", "promise", ""),
    ("F005", "8", "UR", "{N} {WHEN} {AMT} diya", "MILE", "PARTY", "HUA", "", "F004", "promise-kept", ""),
    ("F006", "", "UR", "{N} ne {AMT1} nahi, {AMT2} {VERB}", "MILE", "PARTY", "HUA", "", "", "self-correction", ""),
    ("F007", "", "UR", "{N} ne {AMT1} ya {AMT2} diye", "MILE", "PARTY", "HUA", "OTHER", "", "either-or-amount", ""),
    ("F008", "", "UR", "{N} ne {AMT} de", "KOI NAHI", "PARTY", "PATA NAHI", "STATUS", "", "status-unclear", ""),
    ("F009", "15", "UR", "kul mila ke kitna lena baqi hai?", "LENE", "KOI NAHI", "SAWAL", "", "", "total-to-get", ""),
    ("F010", "", "UR", "{N} ne {AMT} diye {GOODS} ke hisaab mein", "MILE", "PARTY", "HUA", "", "", "goods-account", ""),
    ("F011", "30", "UR", "{N} ne {AMT} dollar diye", "MILE", "PARTY", "HUA", "CURRENCY", "", "second-currency", ""),
    ("F012", "23", "UR", "{N} ne 5 hazar {CH} par bheje", "MILE", "PARTY", "HUA", "", "", "hazar-style", ""),
    ("F031", "31", "EN", "{N} paid me {AMT} by {CH}", "MILE", "PARTY", "HUA", "", "", "en-paid-wallet", ""),
    ("F033", "33", "EN", "{N} never paid me {AMT} by {CH}", "KOI NAHI", "PARTY", "NAHI HUA", "", "F031", "en-never-paid", ""),
    ("F034", "34", "EN", "{N} will pay {AMT} on {WHEN}", "KOI NAHI", "PARTY", "HOGA", "", "", "en-future", ""),
    ("F035", "", "EN", "{N} gave me {AMT} against the {GOODS} order", "MILE", "PARTY", "HUA", "", "", "en-gave-goods", ""),
]


def _fixture_text(rows):
    return FIXTURE_HEAD + "\n" + "".join("\t".join(r) + "\n" for r in rows)


def _sidecar(texts):
    lines = texts["k2-sidecar.tsv"].splitlines()
    head = lines[0].split("\t")
    return head, [dict(zip(head, ln.split("\t"))) for ln in lines[1:]]


def self_test():
    """Fixtures live in a fresh folder under <checkout>/build (the firewall of M1 admits nothing else) and are removed afterwards."""
    base = ROOT / "build"
    base.mkdir(exist_ok=True)
    tmp = Path(tempfile.mkdtemp(prefix=f"_k2_selftest_{os.getpid()}_", dir=str(base)))
    outside = Path(tempfile.mkdtemp(prefix="k2-outside-"))      # a folder OUTSIDE the checkout: refusals and the ledger's folders
    try:
        return _self_test_body(tmp, outside)
    finally:
        shutil.rmtree(tmp, ignore_errors=True)
        shutil.rmtree(outside, ignore_errors=True)


def _self_test_body(tmp, outside):
    results = []
    lexicon = ROOT / "docs/hudhud-k2-lexicon.tsv"
    fx = tmp / "frames.tsv"
    _write(fx, _fixture_text(FIXTURE))
    noise_ok, noise_why = True, ""
    try:
        real_noisify, real_should = _noise_api()
        if "lang" not in inspect.signature(real_noisify).parameters:
            noise_ok, noise_why = False, "noisify() has no `lang` keyword yet"
    except Exception as e:  # noqa: BLE001
        noise_ok, noise_why = False, f"{type(e).__name__}: {e}"

    def run(name, fn):
        try:
            msgs = fn() or []
            results.append(("PASS", name, ""))
            for m in msgs:
                print(f"  {m}")
        except AssertionError as e:
            results.append(("FAIL", name, str(e)))
        except Exception as e:  # noqa: BLE001
            results.append(("FAIL", name, f"{type(e).__name__}: {e}"))
        print(f"{results[-1][0]} {name}{(': ' + results[-1][2]) if results[-1][2] else ''}")

    def skipped(name, why):
        print(f"SKIPPED {name}: {why}")
        results.append(("SKIPPED", name, why))

    def gen_run(sub, rows=None, **kw):
        p = tmp / f"{sub}.tsv"
        _write(p, _fixture_text(rows if rows is not None else FIXTURE))
        return generate([p], kw.pop("lexicon", lexicon), tmp / sub, **kw)

    base_texts, base_gen = gen_run("base", seed=7)
    head, side = _sidecar(base_texts)
    lex = load_lexicon(lexicon)

    def expect_refused(rows, fid, what, lex_path=None, needle=""):
        p = tmp / "bad.tsv"
        _write(p, _fixture_text(rows))
        try:
            load_frames([p], load_lexicon(lex_path or lexicon))
        except InputError as e:
            assert f"frame {fid}" in str(e), f"{what}: refused but without naming {fid}: {e}"
            assert needle in str(e), f"{what}: refused for another reason (wanted '{needle}'): {e}"
            return
        raise AssertionError(f"{what}: not refused")

    def _w(name, rows):
        pth = tmp / name
        _write(pth, _fixture_text(rows))
        return pth

    def with_frame(fid, **change):
        cols = dict(zip(FRAME_COLUMNS, next(r for r in FIXTURE if r[0] == fid)))
        cols.update(change)
        return [r for r in FIXTURE if r[0] != fid] + [tuple(cols[c] for c in FRAME_COLUMNS)]

    def t1():
        app = "".join(map(chr, [114, 111, 115, 104, 97, 110, 32, 107, 104, 97, 116, 97]))
        cases = [
            (with_frame("F001", meaning="GAVE"), "F001", "unknown meaning"),
            (with_frame("F001", payer="SHOP"), "F001", "unknown payer (a canonical value is not an owner code)"),
            (with_frame("F001", status="DONE"), "F001", "unknown status"),
            (with_frame("F001", ambiguity="MAYBE"), "F001", "unknown ambiguity"),
            (with_frame("F001", meaning=""), "F001", "blank meaning"),
            (with_frame("F001", payer=""), "F001", "blank payer"),
            (with_frame("F001", status=""), "F001", "blank status"),
            (with_frame("F003", status="HOGA"), "F003", "GAYE with HOGA"),
            (with_frame("F009", status="HUA"), "F009", "LENE with HUA"),
            (with_frame("F009", text="{N} se {AMT} lene hain"), "F009", "an owing statement labelled LENE"),
            (with_frame("F009", text="{N} se kitna lena hai?"), "F009", "a one-person balance labelled LENE"),
            (with_frame("F008", ambiguity=""), "F008", "PATA NAHI status without STATUS"),
            (with_frame("F008", ambiguity="PERSON"), "F008", "PATA NAHI status with a disagreeing ambiguity"),
            (with_frame("F004", meaning="PATA NAHI", ambiguity="STATUS"), "F004", "PATA NAHI meaning needs OTHER"),
            (with_frame("F004", payer="PATA NAHI", ambiguity=""), "F004", "PATA NAHI payer needs PAYER_PAYEE"),
            (with_frame("F001", text="{N} ne {AMT} " + chr(0x62F) + chr(0x6CC) + chr(0x6D2)), "F001", "a non-Latin letter"),
            (with_frame("F001", text="{N} ne {AMT} Zorvan ko bheje"), "F001", "a capital word"),
            (with_frame("F001", text="{N} ne {AMT} 0300 1234567 par bheje"), "F001", "a phone-shaped number"),
            (with_frame("F001", text="saleem ne {AMT} bheje"), "F001", "a test-book name"),
            (with_frame("F003", text="{N} ko urea {WHEN} diye"), "F003", "a test-book good"),
            (with_frame("F001", text="{N} ne {AMT} " + app + " par bheje"), "F001", "the app's internal name"),
            (FIXTURE + [("F099", "", "UR", "{N} ne {AMT} {CH} se bheje", "MILE", "PARTY", "HUA", "", "", "dup", "")], "F099",
             "a duplicate frame text"),
            (with_frame("F011", ambiguity=""), "F011", "second currency with ambiguity blank"),
            (with_frame("F001", text="{N} ne {N} ko {AMT} bheje"), "F001", "two {N} with ambiguity blank"),
            (with_frame("F007", ambiguity=""), "F007", "either-or with ambiguity blank"),
            (with_frame("F007", ambiguity="PERSON"), "F007", "either-or with ambiguity PERSON"),
            (with_frame("F008", meaning="PATA NAHI", ambiguity="OTHER"), "F008", "two PATA NAHI cells (meaning and status)"),
            (with_frame("F008", payer="PATA NAHI", ambiguity="PAYER_PAYEE"), "F008", "two PATA NAHI cells (payer and status)"),
            (with_frame("F002", payer="PARTY"), "F002", "GAYE with payer PARTY"),
            (with_frame("F002", payer="KOI NAHI"), "F002", "GAYE with payer KOI NAHI"),
            (with_frame("F001", payer="DUKAAN"), "F001", "MILE with payer DUKAAN"),
            (with_frame("F001", text="{N} ne {AMT} " + "".join(map(chr, [104, 117, 100, 104, 117, 100])) + " se bheje"), "F001",
             "the assistant's name"),
            (with_frame("F001", text="{N} ne {AMT} {XYZ} bheje"), "F001", "an unknown slot"),
            (with_frame("F001", situation=""), "F001", "a blank situation"),
            (with_frame("F001", text="{N} ne 777 bheje"), "F001", "a literal number not in the lexicon"),
        ]
        for rows, fid, what in cases:
            expect_refused(rows, fid, what, needle={"two PATA NAHI cells (meaning and status)": "PATA NAHI in",
                                                    "two PATA NAHI cells (payer and status)": "PATA NAHI in",
                                                    "GAYE with payer PARTY": "needs payer DUKAAN",
                                                    "MILE with payer DUKAAN": "needs payer PARTY",
                                                    "the assistant's name": "assistant's name"}.get(what, ""))
        # an either-or frame with ambiguity AMOUNT (the label schema's own example) is accepted: CLARIFY, no single amount
        frames_a, _ = load_frames([_w("amt.tsv", with_frame("F007", ambiguity="AMOUNT"))], lex)
        assert next(f for f in frames_a if f.id == "F007").shape == "either"
        # an empty frames file, and a header-only one, are refused like an empty lexicon
        for body, what in (("", "empty"), (FIXTURE_HEAD + "\n", "header only"), ("# nothing\n", "comments only")):
            ep = tmp / "empty.tsv"
            _write(ep, body)
            try:
                load_frames([ep], lex)
                raise AssertionError(f"an {what} frames file was accepted")
            except InputError as e:
                assert "empty" in str(e), str(e)
        good = _read(lexicon).splitlines()
        for bad_src in ("dakshina", "uci", ""):
            p = tmp / f"lex-{bad_src or 'blank'}.tsv"
            cols = good[1].split("\t")
            cols[6] = bad_src
            _write(p, "\n".join([good[0], "\t".join(cols)] + good[2:]) + "\n")
            try:
                load_lexicon(p)
                raise AssertionError(f"a lexicon row with source '{bad_src}' was accepted")
            except InputError as e:
                assert "source" in str(e), str(e)
        rows = with_frame("F033", text="{N} has never once paid me {AMT} by {CH}")
        p = tmp / "link.tsv"
        _write(p, _fixture_text(rows))
        frames, refused = load_frames([p], lex)
        assert any(a == "F033" and b == "F031" for a, b, _ in refused), "a two-token partner link was not refused"
        assert {"F031", "F033"} <= {f.id for f in frames}, "a refused link dropped a frame"
        return [f"{len(cases)} frame refusals, 3 empty-file refusals and 3 lexicon refusals checked; a two-token link refused, both frames kept"]

    def t3():
        # the report (and the manifest line of its hash) name the output folder; every other file is compared byte for byte
        skip = ("k2-report.md", "k2-manifest.tsv")
        a = {k: sha256_text(v) for k, v in base_texts.items() if k not in skip}
        b, _ = gen_run("again", seed=7)
        assert a == {k: sha256_text(v) for k, v in b.items() if k not in skip}, "same seed, different bytes"
        strip = lambda t: [ln for ln in t["k2-manifest.tsv"].splitlines() if not ln.startswith("k2-report.md")]  # noqa: E731
        assert strip(base_texts) == strip(b), "the manifest differs beyond the report's line"
        c, _ = gen_run("other", seed=8)
        assert sha256_text(c["k2-additions.tsv"] + c["k2-nonbank-additions.tsv"]) != \
            sha256_text(base_texts["k2-additions.tsv"] + base_texts["k2-nonbank-additions.tsv"]), "two seeds gave the same rows"
        # -I would ignore PYTHONHASHSEED, so the child runs with -s; first prove the two seeds really differ (and one seed is stable)
        probe = lambda hs: subprocess.run([sys.executable, "-s", "-c", "print(hash('k2-probe'))"], capture_output=True, text=True,  # noqa: E731
                                          env=dict({k: v for k, v in os.environ.items() if k != "PYTHONPATH"}, PYTHONHASHSEED=hs)).stdout
        assert probe("1") == probe("1") != probe("4242"), "PYTHONHASHSEED did not reach the child (the hash-order check would be vacuous)"
        outs = []
        for hs, cwd in (("1", str(tmp)), ("4242", "/")):
            o = tmp / f"sub-{hs}"
            env = dict({k: v for k, v in os.environ.items() if k != "PYTHONPATH"}, PYTHONHASHSEED=hs)
            r = subprocess.run([sys.executable, "-s", str(Path(__file__).resolve()), "--frames", str(fx), "--lexicon", str(lexicon),
                                "--out", str(o), "--seed", "7"], cwd=cwd, env=env, capture_output=True, text=True)
            assert r.returncode == 0, f"subprocess failed: {r.stdout}{r.stderr}"
            outs.append({n: sha256_file(o / n) for n in sorted(os.listdir(o)) if n not in ("k2-report.md", "k2-manifest.tsv")})
        assert outs[0] == outs[1], "a different working directory or PYTHONHASHSEED changed the bytes"
        mine = {n: sha256_text(base_texts[n]) for n in outs[0]}
        assert mine == outs[0], "the command line and the in-process run differ"
        return ["byte-identical across runs, working directories and PYTHONHASHSEED; seed 8 differs"]

    def t4():
        plan = _read(ROOT / "docs/archive/training-data-plan-p1-30nov2026.md")
        m1 = re.search(r"\| AGRI, MEDICAL, KIRYANA, WHOLESALE \| (\d+) \| (\d+) \|", plan)
        m2 = re.search(r"\| The other 21 trades \| (\d+) \| (\d+) \|", plan)
        m3 = re.search(r"\| Trade-neutral \| rest \| rest \| ([\d,]+) / ([\d,]+) \|", plan)
        assert m1 and m2 and m3, "the plan's section 3 table was not found"
        assert (int(m1[1]), int(m1[2])) == (CELL_TARGETS["ur-Latn"]["big"], CELL_TARGETS["en"]["big"]), "big-trade targets"
        assert (int(m2[1]), int(m2[2])) == (CELL_TARGETS["ur-Latn"]["other"], CELL_TARGETS["en"]["other"]), "other-trade targets"
        assert (int(m3[1].replace(",", "")), int(m3[2].replace(",", ""))) == \
            (CELL_TARGETS["ur-Latn"]["neutral"], CELL_TARGETS["en"]["neutral"]), "trade-neutral targets"
        assert (cell_cap("ur-Latn", "mobile"), cell_cap("ur-Latn", "agri"), cell_cap("en", "mobile"), cell_cap("ur-Latn", "neutral"),
                cell_cap("en", "neutral")) == (7, 20, 3, 60, 57), "cell caps"
        big = [("F001", "1", "UR", "{N} ne {AMT} {GOODS} ke liye {CH} se {WHEN} bheje", "MILE", "PARTY", "HUA", "", "", "big", "")]
        t, g = gen_run("cap", big, seed=7, val_share=0)
        st = g.stats["F001"]
        assert st["candidates"] == CANDIDATE_CAP, f"a big frame drew {st['candidates']} candidates, not {CANDIDATE_CAP}"
        n = len([r for r in g.rows if r["frame_id"] == "F001"])
        assert n <= CAP_FRAME, f"{n} rows over the cap"
        for g2 in (g, base_gen):
            per, cells = {}, {}
            for r in g2.rows:
                per[r["frame_id"]] = per.get(r["frame_id"], 0) + 1
                c = (r["frame_id"], cell_of(r["trade"]))
                cells[c] = cells.get(c, 0) + 1
            assert max(per.values()) <= CAP_FRAME, "a frame over 60"
            for (fid, c), k in cells.items():
                assert k <= cell_cap(g2.by_id[fid].language, c), f"{fid} has {k} rows in cell {c}"
        partners = [r for r in base_gen.rows if r["role"].startswith("rule:")]
        by = {o["id"]: o for o in base_gen.rows}
        assert partners and all(by[r["parent_id"]]["frame_id"] == r["frame_id"] for r in partners), \
            "a code-rule partner does not count against its parent's frame"
        owner_pairs = [r for r in base_gen.rows if r["pair_id"] and r["role"] == "main"]
        assert {r["frame_id"] for r in owner_pairs} >= {"F001", "F002"}, "owner-pair rows do not count against their own frames"
        try:
            gen_run("ceiling", seed=7, pool_ur=10, pool_en=10)
            raise AssertionError("the pool ceiling did not refuse")
        except ValueError as e:
            assert "pool ceiling" in str(e)
        return [f"big frame: {st['candidates']} candidates -> {n} rows; caps 7/20/3/60/57 match the plan"]

    def t5():
        for r in base_gen.rows:
            assert not any(s in r["text"] for s in OUT_SLOTS), f"unfilled slot in {r['id']}"
        raws = {lower_keep_slots(f.raw) for f in base_gen.frames if f.slots}
        assert not [r for r in base_gen.rows if r["text"] in raws], "a row is a frame's raw text"
        expect_refused(FIXTURE + [("F098", "", "UR", "{N} ne {AMT} {CH} se bheje", "MILE", "PARTY", "HUA", "", "", "x", "")],
                       "F098", "duplicate frame")
        msgs = []
        if noise_ok:
            t, g = gen_run("noisy5", seed=7, noise=True)
            per = {}
            for r in g.rows:
                per[r["frame_id"]] = per.get(r["frame_id"], 0) + 1
            assert max(per.values()) <= CAP_FRAME, "noise pushed a frame over its cap"
            msgs.append("with noise: every frame still within 60")
        else:
            skipped("T5(d) noisy copies inside the cap", f"hudhud_k2_noise not importable ({noise_why})")
        return msgs

    def t6():
        groups = {}
        for r in base_gen.rows:
            if r["pair_id"] and r["role"] == "main":
                groups.setdefault(r["pair_id"], []).append(r)
        assert groups, "no owner pair in the fixture output"
        for pid, rs in groups.items():
            fids = sorted({r["frame_id"] for r in rs})
            frs = [base_gen.by_id[f] for f in fids]
            for f in frs:
                for p in f.links:
                    assert token_distance(f.tokens, base_gen.by_id[p].tokens) == 1, f"{f.id}/{p} differ by more than one token"
            n = {f: len([r for r in rs if r["frame_id"] == f]) for f in fids}
            assert len(set(n.values())) == 1, f"pair {pid}: members have different row counts {n} (both present or both absent)"
            for r in rs:
                f = base_gen.by_id[r["frame_id"]]
                assert (r["meaning"], r["payer"], r["status"], r["ambiguity"]) == (f.meaning, f.payer, f.status, f.ambiguity)
        f4 = [r for r in base_gen.rows if r["frame_id"] in ("F004", "F005") and r["role"] == "main"]
        assert f4 and all(r["when_tense"] == "either" for r in f4), "dega/diya pair took a past or future word"
        rule_rows = [r for r in base_gen.rows if r["role"].startswith("rule:")]
        assert rule_rows, "no code-rule partner in the fixture output"
        cls = [ln.split("\t")[4] for ln in base_texts["k2-additions.tsv"].splitlines() if ln.split("\t")[3] == "pair"]
        assert cls and all(c.startswith("pair:") for c in cls), "a code-rule pair row's class does not start pair:"
        _, refused = load_frames([fx], lex)
        rows = with_frame("F033", text="{N} has never once paid me {AMT} by {CH}")
        t, g = gen_run("tworefused", rows, seed=7)
        assert not any(r["pair_id"] for r in g.rows if r["frame_id"] in ("F031", "F033")), "a refused link still paired rows"
        assert any(r["frame_id"] == "F033" for r in g.rows), "a frame of a refused link lost its rows"
        msgs = [f"{len(groups)} owner pair groups, {len(rule_rows)} code-rule partners"]
        if noise_ok:
            t, g = gen_run("noisy6", seed=7, noise=True)
            for r in g.rows:
                if r["noise_ops"] and r["pair_id"]:
                    parent = next(o for o in g.rows if o["id"] == r["parent_id"])
                    for w in parent["diff_words"]:
                        assert w in tokens(r["text"]), f"noise touched the pair's differing word '{w}' in {r['id']}"
            msgs.append("noise never touched a pair's differing word")
        else:
            skipped("T6 noise never touches the differing token", f"hudhud_k2_noise not importable ({noise_why})")
        return msgs

    def t7():
        msgs = []
        keys = [key(ln.split("\t")[2]) for ln in base_texts["k2-additions.tsv"].splitlines()]
        assert len(keys) == len(set(keys)), "an exact duplicate in k2-additions.tsv"
        rows = base_gen.rows
        unit_of = {r["id"]: (r["pair_id"] or r["parent_id"] or r["id"]) for r in rows}
        for i, a in enumerate(rows):
            for b in rows[i + 1:]:
                if a["frame_id"] != b["frame_id"] or a["parent_id"] == b["id"] or b["parent_id"] == a["id"]:
                    continue
                if a["parent_id"] and a["parent_id"] == b["parent_id"]:
                    continue
                if unit_of[a["id"]] == unit_of[b["id"]] and a["pair_id"]:
                    continue
                assert jaccard(a["grams"], b["grams"]) < NEAR and a["near_key"] != b["near_key"], \
                    f"{a['id']} and {b['id']} are near-duplicates in one frame"
        digits = [("F001", "", "UR", "{N} ne {AMT} pakray", "MILE", "PARTY", "HUA", "", "", "d", "")]
        t, g = gen_run("digits", digits, seed=7, val_share=0)
        sk = {near_key(r["text"]) for r in g.rows if r["role"] == "main"}
        assert len(sk) == len([r for r in g.rows if r["role"] == "main"]), "digit-only variants did not collapse"
        msgs.append(f"digit-only frame: {len(sk)} rows, one per amount skeleton")
        sr = outside / "sr"                                              # the ledger demands folders OUTSIDE the repository
        sr.mkdir()
        sealed, reserve = sr / "sealed", sr / "reserve"
        sealed.mkdir()
        reserve.mkdir()
        _write(sealed / "s.txt", "gaari ki chaabi kahan rakhi hai\n")
        _write(reserve / "r.txt", "barish kab hogi aaj\n")
        ledger = SCRIPTS / "hudhud_claude_input_ledger.py"
        for name in ("k2-additions.tsv", "k2-nonbank-additions.tsv"):
            r = subprocess.run([sys.executable, "-I", str(ledger), "--check", "--additions", str(tmp / "base" / name),
                                "--sealed", str(sealed), "--reserve", str(reserve)], capture_output=True, text=True, cwd=str(ROOT))
            assert r.returncode == 0, f"the D25 ledger refused {name}: {r.stdout[-800:]}{r.stderr[-400:]}"
        msgs.append("D25 ledger check (as hudhud_cycle.sh runs it) passes on both files with fixture --sealed/--reserve")
        cyc = SCRIPTS / "hudhud_cycle.py"
        if "--leak-only" in _read(cyc):
            for tag, name in (("additions", "k2-additions.tsv"),) + LEAK_FILES:
                body = base_texts[name] if name in base_texts else ""
                if not body.strip():
                    continue
                out = tmp / f"leak-{tag}"
                r = subprocess.run([sys.executable, "-I", str(cyc), "gate", "--leak-only", "--additions",
                                    str(tmp / "base" / name), "--out", str(out), "--sealed", str(sealed), "--reserve", str(reserve)],
                                   capture_output=True, text=True, cwd=str(ROOT))
                # The gate reads the repository's own measured sets, which grow: a LEAKAGE line about an invented fixture sentence is
                # the gate working (the file's format was read); any other refusal (columns, language, source, class) is a real failure.
                other = [ln for ln in (r.stdout + r.stderr).splitlines() if re.match(r"additions:\d+: ", ln) and "LEAKAGE" not in ln
                         and "REPORT" not in ln]
                assert r.returncode in (0, 1) and not other, f"gate --leak-only could not read {name}: {r.stdout[-1500:]}{r.stderr[-400:]}"
                assert r.returncode == 0 or "LEAK CHECK REFUSED" in r.stdout, f"gate --leak-only failed oddly on {name}: {r.stdout[-800:]}"
                msgs.append(f"gate --leak-only read {name} ({len(body.splitlines())} rows): "
                            f"{'clean' if r.returncode == 0 else 'LEAKAGE finding on an invented fixture sentence (the gate working)'}")
            assert base_texts["k2-rules-leak.tsv"].strip(), "the fixture has no rules rows: the rules file is not exercised"
            assert len(base_texts["k2-rules-leak.tsv"].splitlines()) == len(base_texts["k2-rules.tsv"].splitlines()), \
                "k2-rules-leak.tsv does not hold every rules row"
        else:
            skipped("T7 cycle gate step", "scripts/hudhud_cycle.py has no `gate --leak-only` yet (TODO-1, another agent); "
                    "the full hudhud_cycle.sh also learns and calibrates (~40 min), not run in a self-test")
        return msgs

    def t8():
        opened = []
        real_open, real_io_open, real_os_open = builtins.open, io.open, os.open

        def rec(f):
            def w(file, *a, **k):
                if isinstance(file, (str, bytes, os.PathLike)):
                    opened.append(str(Path(os.fsdecode(file)).resolve()))
                return f(file, *a, **k)
            return w
        builtins.open, io.open, os.open = rec(real_open), rec(real_io_open), rec(real_os_open)
        try:
            ex = tmp / "excl.txt"
            _write(ex, "nothing-matches\n")
            generate([fx], lexicon, tmp / "fw", seed=7, excluded_path=ex)
        finally:
            builtins.open, io.open, os.open = real_open, real_io_open, real_os_open
        allowed = {str(Path(p).resolve()) for p in (fx, lexicon, tmp / "excl.txt", *STRINGS.values())}
        outdir = str((tmp / "fw").resolve())
        bad = sorted({p for p in opened if p not in allowed and not p.startswith(outdir + os.sep)})
        assert not bad, f"the generator opened {bad}"
        ap_src = _read(Path(__file__))
        opts = re.findall(r'add_argument\("(--[a-z0-9-]+)"', ap_src)
        assert opts and not [o for o in opts if re.search(r"sealed|reserve|exam|prompt|generative|test-a", o)], \
            f"an argument names a protected path: {opts}"
        r = subprocess.run([sys.executable, "-I", str(Path(__file__).resolve()), "--frames", str(fx), "--sealed", "/x",
                            "--out", str(tmp / "x")], capture_output=True, text=True)
        assert r.returncode != 0, "--sealed was accepted"
        return [f"{len(set(opened))} files opened, all allowed; options {opts}"]

    def t9():
        for lang in LANGS:
            for r in lex_rows(lex, "amount", lang):
                assert parse_amount(r["form"], lang) == r["value"], f"{r['form']} != {r['value']}"
        for form, v in (("5k", 5000), ("dhai hazar", 2500), ("sawa lakh", 125000), ("paanch sau", 500)):
            assert parse_amount(form, "ur-Latn") == v, f"{form} != {v}"
        for form in ("kuch hazar", "paanch", "hazar paanch", "bohat saare"):
            assert parse_amount(form, "ur-Latn") is None, f"the parser guessed '{form}'"
        values = {(r["language"], r["form"]): r["value"] for lang in LANGS for r in lex_rows(lex, "amount", lang)}
        for s in side:
            if s["amount_form"]:
                assert int(s["amount"]) == values[(s["language"], s["amount_form"])], f"{s['id']}: sidecar amount"
                assert s["amount_form"] in s["text_raw"], f"{s['id']}: the form is not in the row"
        fam_of = {r["form"]: r["family"] for r in lex_rows(lex, "amount", "ur-Latn")}
        fams = {fam_of[s["amount_form"]] for s in side if s["frame_id"] == "F012"}
        assert fams == {"hazar"}, f"a frame restricted to hazar drew {fams}"
        return ["every lexicon form round-trips; the parser abstains on unclear words; F012 stays in the hazar family"]

    def t10():
        tense = {(r["language"], r["form"]): r["tense"] for lang in LANGS for r in lex_rows(lex, "time", lang)}
        for s in side:
            if not s["when"]:
                continue
            t, st = tense[(s["language"], s["when"])], s["transaction_status"]
            f = base_gen.by_id[s["frame_id"]]
            assert not (t == "past" and st == "FUTURE"), f"{s['id']}: past word in a FUTURE row"
            assert not (t == "future" and st == "DONE"), f"{s['id']}: future word in a DONE row"
            assert not (t == "either" and f.verb_tense == "none"), f"{s['id']}: 'either' word without a tense verb"
        return []

    def t11():
        for r in base_gen.rows:
            bare = r["text"].replace("{NAME}", " ").replace("{ITEM}", " ")
            assert not re.search(r"\{", bare), f"{r['id']}: a placeholder other than {{NAME}}/{{ITEM}}"
            assert not [w for w in re.findall(r"[^\W\d_]+", bare) if w[0].isupper()], f"{r['id']}: a capital word"
            folded = {key(w) for w in re.findall(r"[^\W\d_]+", bare)}
            assert not folded & {key(w) for w in SETS._NAME_WORDS}, f"{r['id']}: a test-book name"
        try:
            generate([fx], lexicon, tmp / "lit", names="literal")
            raise AssertionError("--names literal was accepted")
        except ValueError:
            pass
        return []

    def t13():
        cyc = _load("hudhud_cycle")
        led = _load("hudhud_claude_input_ledger")
        for name in ("k2-additions.tsv", "k2-nonbank-additions.tsv"):
            for ln in base_texts[name].splitlines():
                lang, meaning, text, source, cls = ln.split("\t")
                assert source in cyc.SOURCES, f"source {source}"
                assert cyc.is_claude_input(source, cls), f"not counted as Claude-input: {ln}"
                tok = cyc.class_tokens(cls)
                assert tok.get("label") not in cyc.CLAUDE_LABELLERS
                if source == "pair":
                    assert tok.get("label") in ("rule", "owner") and tok.get("parent") and \
                        tok["parent"] not in cyc.NON_CLAUDE_PARENTS, f"pair row tags: {cls}"
                else:
                    assert cls.startswith("k2:F") and tok.get("label") == "owner", f"K2 row tags: {cls}"
            rows, bad = led.claude_rows(str(tmp / "base" / name))
            assert not bad and not led.label_problems(rows), f"ledger label problems in {name}: {led.label_problems(rows)}"
        return []

    def t14():
        for fid, change, field, want in (("F004", {"payer": "DUKAAN"}, "payer", "SHOP"),
                                         ("F004", {"status": "AGAR"}, "status", "CONDITIONAL"),
                                         ("F004", {"ambiguity": "PERSON"}, "ambiguity", "PERSON"),
                                         ("F004", {"meaning": "PATA NAHI", "ambiguity": "OTHER"}, "meaning", "?"),
                                         ("F001", {"meaning": "GAYE", "payer": "DUKAAN"}, "meaning", "entry_gave"),
                                         ("F004", {"meaning": "MILE", "status": "HUA"}, "meaning", "entry_got")):
            t, g = gen_run("carry", with_frame(fid, **change), seed=7)
            rows = [r for r in g.rows if r["frame_id"] == fid and r["role"] == "main"]
            assert rows and all(r[field] == want for r in rows), f"{fid} {change} did not carry to {field}={want}"
            _, sd = _sidecar(t)
            col = {"meaning": "meaning", "payer": "payer", "status": "transaction_status", "ambiguity": "ambiguity"}[field]
            sc = [x for x in sd if x["frame_id"] == fid and x["id"] in {r["id"] for r in rows}]
            assert sc and all(x[col] == want for x in sc), f"{fid}: the sidecar {col} is not {want}"
        expect_refused(with_frame("F004", status=""), "F004", "a removed label")
        return []

    def t15():
        need = ("frame_id", "situation", "bucket", "expected", "generator_version", "seed", "text_sha256", "text_raw", "text_key")
        assert all(c in head for c in need), f"sidecar header lacks {[c for c in need if c not in head]}"
        n_rows = sum(len([x for x in base_texts[FILES[k]].splitlines() if x]) for k in FILES)
        assert len(side) == n_rows == len(base_gen.rows), f"sidecar {len(side)} lines, rows {n_rows}"
        written = {}
        for k in FILES:
            for ln in base_texts[FILES[k]].splitlines():
                c = ln.split("\t")
                written.setdefault(k, []).append(c[1] if k == "rules" and len(c) == 4 else c[2])
        for s in side:
            assert all(s[c] for c in ("frame_id", "situation", "bucket", "expected", "generator_version", "seed", "text_sha256"))
            assert s["seed"] == "7" and s["generator_version"] == GENERATOR_VERSION
            assert s["text_raw"] in written[s["file"]], f"{s['id']}: text_raw not in {s['file']}"
            assert s["expected"] == expected_of(s["meaning"], s["transaction_status"], s["ambiguity"])
            want = {"additions": ("bank", "pair"), "nonbank": ("nonbank",), "rules": ("pair",),
                    "validation": ("bank", "nonbank", "pair")}[s["file"]]
            assert s["bucket"] in want, f"{s['id']}: bucket {s['bucket']} in {s['file']}"
            assert s["file"] != "additions" or s["expected"] in ("DRAFT", "ANSWER"), f"{s['id']}: a non-bank row in additions"
            # T1 (4 Dec 2026): the label basis per row is the generator's own, and it agrees with the class's label= token
            assert s["label_source"] == ("rule" if s["bucket"] == "pair" else "owner"), f"{s['id']}: label_source {s['label_source']}"
        labels_in_classes = sorted(c.split(";label=")[1].split(";")[0] for k in FILES if k != "rules"
                                   for c in (ln.split("\t")[4] for ln in base_texts[FILES[k]].splitlines() if ln))
        labels_in_side = sorted(s["label_source"] for s in side if not (s["file"] == "rules"))
        assert labels_in_classes == labels_in_side, "label_source disagrees with the classes' label= tokens"
        assert {s["label_source"] for s in side} == {"rule", "owner"}, "the fixture has no rule row or no owner row"
        return [f"{len(side)} sidecar lines for {n_rows} rows"]

    def t16():
        goods = load_goods()
        for lang, (pool, arrays, dropped) in goods.items():
            assert arrays == {"starters": 25, "items": 25}, f"{lang} arrays {arrays}"
            assert pool and all(w == w.lower() for _, w in pool), f"{lang}: a capital letter in goods"
            assert all(t for t, _ in pool), "a goods word without its trade"
        assert goods["en"][2] == {"starters": 5, "items": 4}, f"en dropped {goods['en'][2]}"
        assert goods["ur-Latn"][2] == {"starters": 4, "items": 3}, f"ur-Latn dropped {goods['ur-Latn'][2]}"
        assert all(s["trade"] for s in side if s["goods"]), "a goods row without its trade"
        return [f"en {len(goods['en'][0])} goods, ur-Latn {len(goods['ur-Latn'][0])}; dropped 5+4 / 4+3"]

    def t17():
        for name, body in base_texts.items():
            assert not has_app_name(body), f"{name} holds the app's internal name"
        assert has_app_name("".join(map(chr, [82, 111, 115, 104, 97, 110, 32, 75, 104, 97, 116, 97]))), "the detector is blind"
        assert has_assistant_name("x " + "".join(map(chr, [72, 117, 100, 72, 117, 100])) + "!"), "the assistant-name detector is blind"
        assert not has_assistant_name("hud hut"), "the assistant-name detector is too wide"
        for name, body in base_texts.items():     # the report and the manifest name scripts and folders (hudhud_cycle.py, hudhud-k2): those names go first
            plain = re.sub(r"hudhud[-_][a-z0-9_.-]*", " ", body)
            assert not has_assistant_name(plain), f"{name} holds the assistant's name"
        return []

    def t19():
        body = _read(lexicon).splitlines()
        hd = body[0].split("\t")
        src = [ln.split("\t")[hd.index("source")] for ln in body[1:] if ln.strip()]
        assert src and all(s == "own" for s in src), "a committed lexicon row is not source=own"
        assert not re.search(r"dakshina|\buci\b", _read(lexicon), re.I), "the lexicon names a share-alike source"
        msgs = ["committed lexicon: every row source=own; dakshina/uci/blank refused (T1)"]
        if not noise_ok:
            skipped("T19 noise layer with a dakshina variant", f"hudhud_k2_noise not importable ({noise_why}); "
                    "the loader refuses such a lexicon before any noise runs")
        else:
            msgs.append("a dakshina variant never reaches the noise layer: the lexicon loader refuses it first")
        return msgs

    def t20():
        sits = {f.situation for f in base_gen.frames}
        assert all(s["situation"] in sits for s in side), "a sidecar situation not in the frames"
        assert base_texts["k2-situations.txt"].splitlines() == sorted({s["situation"] for s in side})
        ex = tmp / "excl20.txt"
        _write(ex, "promise\n")
        p = tmp / "f20.tsv"
        _write(p, _fixture_text(FIXTURE))
        t, g = generate([p], lexicon, tmp / "ex20", seed=7, excluded_path=ex)
        assert not [r for r in g.rows if r["situation"] == "promise"], "an excluded situation kept rows"
        assert "F004" in g.excluded_frames and "F004: every row removed" in t["k2-report.md"], "the removed frame is not reported"
        return []

    def t21():
        cmds = run_commands("build/hudhud-k2")
        assert cmds[0].startswith("scripts/hudhud_cycle.sh --additions") and "--sealed" in cmds[0] and "--reserve" in cmds[0]
        assert "hudhud_cycle.sh" in base_texts["k2-report.md"] and "--reserve" in base_texts["k2-report.md"]
        for where, lines in (("the printed commands", cmds), ("k2-report.md", base_texts["k2-report.md"].splitlines())):
            gates = [ln for ln in lines if "hudhud_cycle.py gate" in ln]
            assert gates, f"{where} name no gate command"
            assert all("--leak-only" in ln for ln in gates), f"{where} name a bare `hudhud_cycle.py gate`: {gates}"
        for _, name in LEAK_FILES:
            assert any("hudhud_cycle.py gate --leak-only" in c and name in c and "--sealed" in c and "--reserve" in c for c in cmds), \
                f"no gate --leak-only command for {name}"
        assert "TODO-1" not in base_texts["k2-report.md"] or "TODO-1 is done" in base_texts["k2-report.md"], \
            "the report still says the cycle's leak check is not done"
        assert "Not done here (see the K2 design): the measured-set check" not in base_texts["k2-report.md"]
        for doc in ("docs/k1-frames-form-01dec2026.md", "docs/archive/k2-generator-design-01dec2026.md",
                    "docs/k3-k4-source-check-01dec2026.md"):
            for n, ln in enumerate(_read(ROOT / doc).splitlines(), 1):
                assert not re.search(r"hudhud_cycle\.py gate --additions\S*\s+\S*k2", ln), f"{doc}:{n} names the bare gate for K2"
        return []

    def t23():
        for s in side:
            assert s["text_sha256"] == sha256_text(s["text_raw"]), f"{s['id']}: sha256 is not of text_raw"
            assert s["text_key"] == near_key(s["text_raw"])
            if "{NAME}" in s["text_raw"]:
                assert s["text_raw"] != s["text_key"], "raw was folded"
        return []

    def t25():
        rows = [s for s in side if s["frame_id"] == "F006"]
        assert rows, "no self-correction rows"
        for s in rows:
            last = s["text_raw"].rsplit(", ", 1)[-1]
            assert s["amount_form"] in last and s["amount"] and s["amount_first"] and s["amount"] != s["amount_first"]
            assert (s["meaning"], s["payer"], s["transaction_status"]) == ("entry_got", "PARTY", "DONE")
        return [f"{len(rows)} self-correction rows: the last amount is the label"]

    def t26():
        rows = [s for s in side if s["frame_id"] == "F007"]
        assert rows, "no either-or rows"
        for s in rows:
            assert s["expected"] == "CLARIFY" and s["ambiguity"] == "OTHER" and s["amount"] == "" and s["amount_first"] == ""
            assert s["amount_form"] == "" and s["bucket"] == "nonbank"
        t, g = gen_run("either-amount", with_frame("F007", ambiguity="AMOUNT"), seed=7)
        _, sd = _sidecar(t)
        rows2 = [x for x in sd if x["frame_id"] == "F007"]
        assert rows2, "no either-or rows with ambiguity AMOUNT"
        for s in rows2:
            assert s["expected"] == "CLARIFY" and s["ambiguity"] == "AMOUNT" and s["amount"] == "" and s["amount_first"] == ""
            assert s["amount_form"] == "" and s["bucket"] == "nonbank"
        assert "WARNING" not in t["k2-report.md"], "an either-or AMOUNT frame was warned about"
        return [f"{len(rows)} either-or rows (OTHER) and {len(rows2)} (AMOUNT), all CLARIFY with no single amount"]

    def t27():
        t, g = gen_run("split", seed=7, val_share=0.3)
        _, sd = _sidecar(t)
        tr = [s for s in sd if s["split"] == "train"]
        va = [s for s in sd if s["split"] == "validation"]
        assert tr and va, f"train {len(tr)}, validation {len(va)}"
        assert not {s["frame_family"] for s in tr} & {s["frame_family"] for s in va}, "a frame family in both splits"
        vals = lambda rows: {(s["language"], s[c]) for s in rows for c in ("amount", "amount_first") if s[c]}  # noqa: E731
        assert not vals(tr) & vals(va), f"amount values in both: {vals(tr) & vals(va)}"
        assert not [ln for ln in t["k2-additions.tsv"].splitlines() if any(ln.split("\t")[2] == s["text_raw"] for s in va)], \
            "a validation row reached the training additions"
        names_tr, names_va = name_pools(lex, 7, 0.3)
        assert not set(names_tr) & set(names_va), "name pools overlap"
        words = {w for s in tr for w in s["text_raw"].split()}
        assert not set(names_va) & words, "a validation name in a training row"
        return [f"train {len(tr)} rows / validation {len(va)} rows; frame families {len({s['frame_family'] for s in tr})}"
                f"/{len({s['frame_family'] for s in va})}; amount values {len(vals(tr))}/{len(vals(va))}; "
                f"name pools {len(names_tr)}/{len(names_va)} (v1 writes {{NAME}})"]

    def t31():
        """M5: the row's language goes to noisify; the sidecar amount_form is re-derived from the noisy text; no lang, no noise."""
        global _NOISE_API
        seen = []
        digits = re.compile(r"\d[\d,]*")

        def stub(text, protected, seed, asr=False, variants=None, lang=None):
            seen.append(lang)
            new = digits.sub("77777", text, count=1)
            return (new if new != text else text + " bhai"), ["stub"]

        def no_lang(text, protected, seed, asr=False, variants=None):
            return text, []

        real = _NOISE_API
        try:
            _NOISE_API = (stub, real_should)
            t, g = gen_run("noise-stub", seed=7, val_share=0, noise=True)
            _, sd = _sidecar(t)
            noisy = [x for x in sd if x["noise"] == "1"]
            assert noisy and seen, "the stub noise made no noisy row"
            assert set(seen) <= {"en", "ur-Latn"} and {"en", "ur-Latn"} <= set(seen), f"lang passed to noisify: {sorted(set(seen), key=str)}"
            by_id = {x["id"]: x for x in sd}
            blank = 0
            for x in noisy:
                par = by_id[x["parent_id"]]
                assert x["amount"] == par["amount"] and x["amount_first"] == par["amount_first"], f"{x['id']}: the numeric amount changed"
                assert x["amount_form"] == "" or x["amount_form"] in x["text_raw"], f"{x['id']}: amount_form '{x['amount_form']}' not in the text"
                blank += x["amount_form"] == "" and par["amount_form"] != ""
            assert blank, "no noisy row lost its amount form: the re-derivation was not exercised"
            _NOISE_API = (no_lang, real_should)
            try:
                gen_run("noise-nolang", seed=7, noise=True)
                raise AssertionError("noise without a lang keyword was accepted")
            except NoiseUnavailable as e:
                assert "lang" in str(e), str(e)
        finally:
            _NOISE_API = real
        msgs = [f"lang reaches noisify ({len(seen)} calls, en and ur-Latn); {len(noisy)} noisy rows, amount_form re-derived "
                f"({blank} lost it), numeric amount unchanged; noisify without lang refused"]
        if not noise_ok:
            skipped("T31 the real noise module", f"hudhud_k2_noise: {noise_why}")
            return msgs
        ur_forms = {r["form"] for r in lex_rows(lex, "amount", "ur-Latn") if re.search(r"[a-z]", r["form"])} - \
            {r["form"] for r in lex_rows(lex, "amount", "en")}
        total = 0
        for seed in range(7, 13):
            t, g = gen_run(f"noise-real-{seed}", seed=seed, val_share=0, noise=True)
            _, sd = _sidecar(t)
            for x in sd:
                if x["noise"] != "1":
                    continue
                total += 1
                assert x["amount_form"] == "" or x["amount_form"] in x["text_raw"], f"{x['id']}: amount_form not in the row"
                if x["language"] == "en":
                    hit = [f for f in ur_forms if re.search(r"(?<!\w)" + re.escape(f) + r"(?!\w)", x["text_raw"])]
                    assert not hit, f"{x['id']}: an English row holds a Roman Urdu amount form {hit}: {x['text_raw']}"
        assert total, "the real noise made no noisy row"
        msgs.append(f"real noise, 6 seeds, {total} noisy rows: no English row holds a Roman Urdu amount form; amount_form always in the row")
        return msgs

    def t32():
        """M1: input outside the checkout, --out outside build, and a planted symlink are all refused."""
        o2 = outside / "t29"
        o2.mkdir()
        try:
            _write(o2 / "frames.tsv", _fixture_text(FIXTURE))
            _write(o2 / "lex.tsv", _read(lexicon))
            _write(o2 / "excl.txt", "nothing\n")
            link = tmp / "frames-link.tsv"
            os.symlink(o2 / "frames.tsv", link)
            first = o2 / "o"
            cases = (("--frames outside", dict(frames=[o2 / "frames.tsv"]), InputError, "--frames"),
                     ("--frames a symlink to outside", dict(frames=[link]), InputError, "outside"),
                     ("--k3-frames outside", dict(frames=[fx, o2 / "frames.tsv"]), InputError, "--k3-frames"),
                     ("--lexicon outside", dict(lexicon=o2 / "lex.tsv"), InputError, "--lexicon"),
                     ("--excluded outside", dict(excluded=o2 / "excl.txt"), InputError, "--excluded"),
                     ("--out outside build", dict(out=first), OutputRefused, "must resolve under"),
                     ("--out in the repository outside build", dict(out=ROOT / "docs" / "k2-selftest-never"), OutputRefused, "must resolve under"),
                     ("--out build itself", dict(out=ROOT / "build"), OutputRefused, "must resolve under"),
                     ("--out through a symlink to outside", dict(out=tmp / "outlink" / "x"), OutputRefused, "must resolve under"))
            os.symlink(o2, tmp / "outlink")
            for what, kw, exc, needle in cases:
                args = dict(frames=[fx], lexicon=lexicon, out=tmp / "fw-ok", excluded=None)
                args.update(kw)
                try:
                    generate(args["frames"], args["lexicon"], args["out"], seed=7, excluded_path=args["excluded"])
                except exc as e:
                    assert needle in str(e), f"{what}: refused for another reason: {e}"
                    continue
                raise AssertionError(f"{what}: not refused")
            assert not first.exists() and not (ROOT / "docs" / "k2-selftest-never").exists(), "a refused run still wrote a folder"
            # a planted symlink where an output file goes: refused, and the file it points at is untouched
            victim = o2 / "victim.txt"
            _write(victim, "keep\n")
            dest = tmp / "planted"
            dest.mkdir()
            os.symlink(victim, dest / "k2-additions.tsv")
            try:
                generate([fx], lexicon, dest, seed=7)
                raise AssertionError("a symlink output target was written through")
            except OutputRefused as e:
                assert "refused" in str(e), str(e)
            assert _read(victim) == "keep\n", "the symlink's target was overwritten"
            os.symlink(victim, dest / "k2-report.md")
            try:
                _write(dest / "k2-report.md", "x")
                raise AssertionError("_write followed a symlink")
            except OutputRefused:
                pass
            assert _read(victim) == "keep\n"
        finally:
            pass
        return ["9 firewall refusals (inputs outside the checkout, --out outside build) and 2 planted-symlink refusals, nothing written"]

    def t33():
        """M4 warnings, L9 source_kind K1 for a no-slot frame."""
        rows = FIXTURE + [("F090", "", "UR", "{N} ne {AMT} bheje diye", "MILE", "PARTY", "HUA", "CURRENCY", "", "cur-no-word", ""),
                          ("F091", "", "UR", "{N} ne {AMT} pakray", "MILE", "PARTY", "HUA", "AMOUNT", "", "amt-no-shape", "")]
        t, g = gen_run("warn", rows, seed=7)
        rep_txt = t["k2-report.md"]
        warn = [ln for ln in rep_txt.splitlines() if ln.startswith("WARNING:")]
        assert any("CURRENCY" in w and "F090" in w for w in warn) and any("AMOUNT" in w and "F091" in w for w in warn), warn
        assert not any(x in " ".join(warn) for x in ("F011", "F007")), f"a frame with the right shape was warned about: {warn}"
        assert [r for r in g.rows if r["frame_id"] in ("F090", "F091")], "a warned frame lost its rows (it must not be refused)"
        _, sd = _sidecar(t)
        slotless = {f.id for f in g.frames if not f.slots}
        assert "F009" in slotless
        kinds = {x["frame_id"]: set() for x in sd}
        for x in sd:
            kinds[x["frame_id"]].add(x["source_kind"])
        assert all(kinds[f] == {"K1"} for f in slotless if f in kinds), f"a no-slot frame row is not K1: { {f: kinds[f] for f in slotless} }"
        assert all(k == {"K2"} for f, k in kinds.items() if f not in slotless), "a slot frame row is not K2"
        return [f"{len(warn)} WARNING lines; no-slot frames {sorted(slotless)} are K1, the rest K2"]

    def _kotlin(rel):
        return _read(ROOT / "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data" / rel)

    def _bad_lex(kind_row):
        pth = tmp / "lex-bad-slot.tsv"
        _write(pth, _read(lexicon).rstrip("\n") + "\n" + kind_row + "\n")
        try:
            load_lexicon(pth)
        except InputError as e:
            return str(e)
        raise AssertionError(f"a bad lexicon row was accepted: {kind_row!r}")

    def t34():
        """{WINDOW}: the span's value is the lexicon's; tense rule; never with {WHEN}; noise never touches it; the copy of the engine's
        Window enum cannot drift."""
        enum = re.search(r"enum class Window \{\s*([A-Z0-9_,\s]+?);", _kotlin("VoiceQuestion.kt"))
        assert enum and tuple(x.strip() for x in enum.group(1).split(",") if x.strip()) == WINDOWS, \
            f"WINDOWS {WINDOWS} differs from VoiceQuestion.Window {enum and enum.group(1)}"
        wl = {(r["language"], r["form"]): (r["value"], r["tense"]) for lang in LANGS for r in lex_rows(lex, "window", lang)}
        assert {v for v, _ in wl.values()} <= set(WINDOWS) and len({v for (lg, _), (v, _) in wl.items() if lg == "en"}) >= 8, wl
        rows = [("F101", "", "UR", "{N} ne {WINDOW} poore paise diye", "MILE", "PARTY", "HUA", "", "", "win-done", ""),
                ("F102", "", "UR", "{N} {WINDOW} poore paise dega", "KOI NAHI", "PARTY", "HOGA", "", "", "win-future", ""),
                ("F103", "", "EN", "{N} paid me in full {WINDOW}", "MILE", "PARTY", "HUA", "", "", "en-win-done", ""),
                ("F104", "", "UR", "{WINDOW} kul kitna lena hai?", "LENE", "KOI NAHI", "SAWAL", "", "", "win-question", "")]
        t, g = gen_run("win", rows, seed=7, val_share=0, noise=True, asr=True)
        _, sd = _sidecar(t)
        by_id = {x["id"]: x for x in sd}
        seen = {}
        for r in g.rows:
            form, val = r["window_form"], r["window"]
            assert form and f" {form} " in f" {r['text']} ", f"{r['id']}: span '{form}' not whole in {r['text']!r}"
            assert wl[(r["language"], form)][0] == val == by_id[r["id"]]["window"], f"{r['id']}: window {val} for '{form}'"
            tense = wl[(r["language"], form)][1]
            assert not (tense == "past" and r["status"] == "FUTURE"), f"{r['id']}: past span '{form}' in a FUTURE row"
            assert not (tense == "future" and r["status"] == "DONE"), f"{r['id']}: future span '{form}' in a DONE row"
            seen.setdefault(r["frame_id"], set()).add(val)
        assert seen.get("F102") and all(wl[("ur-Latn", f)][1] == "either" for f in
                                        {r["window_form"] for r in g.rows if r["frame_id"] == "F102"}), "F102 took a past span"
        assert len(seen.get("F101", ())) >= 6 and "LAST_MONTH" in seen["F101"] and "LAST_MONTH" not in seen["F102"], seen
        assert len(seen.get("F104", ())) >= 6 and len(seen.get("F103", ())) >= 6, seen
        noisy = [r for r in g.rows if r["noise_ops"]]
        assert noisy, "no noisy copy of a span row was made"
        assert all(x["window"] == "" for x in side), "a frame without {WINDOW} got a window in the sidecar"
        expect_refused(rows + [("F105", "", "UR", "{N} ne {WINDOW} {WHEN} {AMT} diye", "MILE", "PARTY", "HUA", "", "", "two-times", "")],
                       "F105", "{WINDOW} with {WHEN}", needle="{WINDOW} and {WHEN}")
        for fid, txt in (("F106", "{GOODS} aur {GOODS} mein se kaunsi {WINDOW} zyada biki?"), ("F107", "{N} ne {WINDOW} aur {WINDOW} diye"),
                         ("F108", "{N} ko {AMT} ya {AMT} diye")):
            expect_refused(rows + [(fid, "", "UR", txt, "KOI NAHI", "PARTY", "SAWAL", "OTHER", "", "slot-twice", "")], fid,
                           "a repeated slot", needle="more than once")
        msg = _bad_lex("window\tur-Latn\tagle mahine\tNEXT_MONTH\teither\tspan\town\t")
        assert "window needs value" in msg, msg
        return [f"{len(g.rows)} span rows ({len(noisy)} noisy) over {sorted(seen)}; F101 spans {len(seen['F101'])}, F102 (future) "
                f"{sorted(seen['F102'])}; Window enum equal to the engine's"]

    def t35():
        """{UNIT}: the unit's key is the lexicon's and the app's; beside {GOODS} only a unit of that trade; noise never touches it."""
        uw = _kotlin("UnitWords.kt")
        keys = re.search(r"val KEYS: List<String> = listOf\((.*?)\n    \)", uw, re.S)
        assert keys and tuple(re.findall(r'"([a-z]+)"', keys.group(1))) == UNIT_KEYS, "UNIT_KEYS differs from UnitWords.KEYS"
        ur = re.search(r'"ur-latn" to arrayOf\((.*?)\)', uw, re.S)
        ur_labels = re.findall(r'"([^"]+)"', ur.group(1))
        lex_ur = {r["value"]: r["form"] for r in lex_rows(lex, "unit", "ur-Latn")}
        lex_en = {r["value"]: r["form"] for r in lex_rows(lex, "unit", "en")}
        assert [lex_ur.get(k) for k in UNIT_KEYS] == ur_labels, "the lexicon's Roman Urdu units differ from UnitWords' labels"
        assert all(lex_en.get(k) == k for k in UNIT_KEYS), "the lexicon's English units are not the keys"
        tu = load_trade_units()
        assert len(tu) == 25 and all(set(v) <= set(UNIT_KEYS) and v for v in tu.values()), f"{len(tu)} trades"
        rows = [("F111", "", "UR", "{N} ko {GOODS} ke {UNIT} udhaar par diye", "GAYE", "DUKAAN", "HUA", "", "", "unit-goods", ""),
                ("F112", "", "EN", "i gave {N} the {GOODS} in {UNIT} on credit", "GAYE", "DUKAAN", "HUA", "", "", "en-unit-goods", ""),
                ("F113", "", "UR", "{N} ne {UNIT} ke hisaab se paise diye", "MILE", "PARTY", "HUA", "", "", "unit-plain", "")]
        t, g = gen_run("unit", rows, seed=7, val_share=0, noise=True, asr=True)
        _, sd = _sidecar(t)
        by_id = {x["id"]: x for x in sd}
        form_of = {"ur-Latn": lex_ur, "en": lex_en}
        for r in g.rows:
            k = r["unit"]
            assert k in UNIT_KEYS and by_id[r["id"]]["unit"] == k, f"{r['id']}: unit {k}"
            assert r["unit_form"] == form_of[r["language"]][k] and f" {r['unit_form']} " in f" {r['text']} ", \
                f"{r['id']}: unit form '{r['unit_form']}' not whole in {r['text']!r}"
            if r["goods"]:
                assert k in tu[r["trade"]], f"{r['id']}: unit {k} is not sold in trade {r['trade']} ({tu[r['trade']]})"
        filtered = sum(g.stats[f]["unit_trade"] for f in ("F111", "F112"))
        assert filtered > 0, "no candidate was refused for a unit outside its trade (the filter never ran)"
        assert len({r["unit"] for r in g.rows if r["frame_id"] == "F113"}) >= 8, "a {UNIT} frame without goods drew few units"
        assert [r for r in g.rows if r["noise_ops"]], "no noisy copy of a unit row was made"
        msg = _bad_lex("unit\ten\tsack\tsack\t\tunit\town\t")
        assert "unit value" in msg, msg
        return [f"{len(g.rows)} unit rows; {filtered} candidates refused for a unit outside the goods word's trade; "
                f"UnitWords keys and Roman Urdu labels equal"]

    def t36():
        """Every word of every window, unit and protected lexicon row is held by the noise layer itself (empty caller list)."""
        nz = _load("hudhud_k2_noise")
        loose = []
        for lang in LANGS:
            for kind in ("window", "unit", "protected"):
                for r in lex_rows(lex, kind, lang):
                    for w in r["form"].split():
                        if w == "?":
                            continue
                        if not nz._mask([w], nz._Prot([]))[0]:
                            loose.append(f"{kind}:{lang}:{w}")
        assert not loose, f"lexicon words the noise layer would change: {loose}"
        return ["every window, unit and protected lexicon word is a built-in protected word of the noise layer"]

    def t37():
        """A meaning that the filled {WINDOW} decides (sales_today / sales_period) is DERIVED from the span, never copied from the
        frame; every other frame is still copied byte for byte (T14)."""
        src = _kotlin("Hudhud.kt")
        assert re.search(r'is Ask\.Period -> if \(a\.measure == Measure\.PROFIT\) "profit" else if \(a\.window == VoiceQuestion\.Window\.TODAY\) '
                         r'"sales_today" else "sales_period"', src), "the engine's labelOf(Ask.Period) no longer splits by TODAY"
        lm = [ln.split("\t")[0] for ln in _read(ROOT / "docs/hudhud-label-map.tsv").splitlines() if ln and not ln.startswith("#")]
        assert {x for x in lm if x.endswith("_period")} == {"sales_period"}, "another label with a period twin: extend WINDOW_DERIVED"
        rows = [("F121", "", "UR", "{WINDOW} ki sale kitni hui?", "AAJ KI SALE", "KOI NAHI", "SAWAL", "", "", "sale-win-copy-today", ""),
                ("F122", "", "UR", "{WINDOW} ki bikri kitni hui?", "SALE", "KOI NAHI", "SAWAL", "", "", "sale-win-copy-period", ""),
                ("F123", "", "EN", "how much did we sell {WINDOW}?", "SALE", "KOI NAHI", "SAWAL", "", "", "en-sale-win", ""),
                ("F124", "", "UR", "aaj kitni sale hui?", "AAJ KI SALE", "KOI NAHI", "SAWAL", "", "", "sale-literal", ""),
                ("F125", "", "UR", "{WINDOW} ka munafa kitna hua?", "MUNAFA", "KOI NAHI", "SAWAL", "", "", "profit-win", "")]
        t, g = gen_run("derive", rows, seed=7, val_share=0, noise=True, asr=True)
        _, sd = _sidecar(t)
        by_id = {x["id"]: x for x in sd}
        seen = {}
        for r in g.rows:
            w = r["window"]
            if r["frame_id"] in ("F121", "F122", "F123"):
                want = "sales_today" if w == "TODAY" else "sales_period"
                assert r["meaning"] == want == by_id[r["id"]]["meaning"], f"{r['id']}: window {w} labelled {r['meaning']}: {r['text']!r}"
                seen.setdefault(r["frame_id"], set()).add(r["meaning"])
            elif r["frame_id"] == "F124":
                assert r["meaning"] == "sales_today" and w == "", r["text"]
            else:
                assert r["meaning"] == "profit", f"{r['id']}: a profit row was derived as {r['meaning']}"
        assert all(seen.get(f) == {"sales_today", "sales_period"} for f in ("F121", "F122", "F123")), seen
        assert any(r["frame_id"] == "F121" and r["meaning"] == "sales_period" for r in g.rows), "the copied-label bug would pass here"
        assert any(r["frame_id"] == "F122" and r["meaning"] == "sales_today" for r in g.rows), "the copied-label bug would pass here"
        return [f"{len(g.rows)} rows; sales frames with an open {{WINDOW}} take sales_today only for TODAY (both frame codes, both "
                f"languages); the literal-today frame and the profit frame stay as written"]

    def t38():
        """The loader accepts the new groups' codes (forms S/P/K/I section 2) and still refuses an unknown one; each code's meaning id
        is a label of the label map; the new ambiguity codes are accepted."""
        lm = {ln.split("\t")[0] for ln in _read(ROOT / "docs/hudhud-label-map.tsv").splitlines() if ln and not ln.startswith("#")}
        assert set(NEW_MEANING_CODES.values()) <= lm, sorted(set(NEW_MEANING_CODES.values()) - lm)
        asked = set()
        for g_ in "SPKI":
            sec = _read(ROOT / f"docs/k2-frames-form-{g_}.md").split("## 2. Codes", 1)[1].split("## 3.", 1)[0]
            asked |= {m.group(1).strip() for m in re.finditer(r"^\|\s*([A-Z][A-Z ]*?)\s*\|[^|]+\|\s*$", sec, re.M)}
        asked -= {"KOI NAHI", "PATA NAHI", "X", "MATLAB CODE", "PERSON", "OTHER", "IBHAM"}   # the last three: the ambiguity table of P
        assert len(asked) >= 40 and not asked - set(NEW_MEANING_CODES), f"codes in a form but not in the loader: {sorted(asked - set(NEW_MEANING_CODES))}"
        ok = [("F131", "", "UR", "{N} ka hisaab kitna hai?", "HISAAB", "KOI NAHI", "SAWAL", "", "", "new-code", ""),
              ("F132", "", "UR", "{GOODS} ka stock kitna hai?", "STOCK", "KOI NAHI", "SAWAL", "", "", "new-code-goods", ""),
              ("F133", "", "UR", "{N} ka hisaab {WINDOW}?", "HISAAB", "KOI NAHI", "SAWAL", "WINDOW", "", "new-amb-window", ""),
              ("F134", "", "UR", "{GOODS} kitna biki?", "BIKA", "KOI NAHI", "SAWAL", "GOODS", "", "new-amb-goods", "")]
        frames, _ = load_frames([_w("newcodes.tsv", ok)], lex)
        got = {f.id: (f.meaning, f.ambiguity) for f in frames}
        assert got == {"F131": ("party_balance", "NONE"), "F132": ("goods_stock", "NONE"), "F133": ("party_balance", "WINDOW"),
                       "F134": ("goods_sold", "GOODS")}, got
        expect_refused(ok + [("F135", "", "UR", "{N} ka hisaab kitna hai?", "HISAB", "KOI NAHI", "SAWAL", "", "", "x", "")],
                       "F135", "an unknown meaning code", needle="unknown meaning code")
        expect_refused(ok + [("F136", "", "UR", "{N} ka hisaab kitna hai?", "party_balance", "KOI NAHI", "SAWAL", "", "", "x", "")],
                       "F136", "a label id written as a code", needle="unknown meaning code")
        expect_refused(ok + [("F137", "", "UR", "{N} ka hisaab kitna hai?", "HISAAB", "KOI NAHI", "SAWAL", "WINDOWS", "", "x", "")],
                       "F137", "an unknown ambiguity code", needle="unknown ambiguity code")
        return [f"{len(NEW_MEANING_CODES)} new codes = the four forms' tables, all in the label map; 4 accepted, 3 refused"]

    print(f"hudhud_k2_generate self-test ({GENERATOR_VERSION}); fixture: {len(FIXTURE)} invented frames; base run "
          f"{len(base_gen.rows)} rows")
    for name, fn in (("T1 loader", t1), ("T3 deterministic", t3), ("T4 cap", t4), ("T5 no row outside the cap", t5),
                     ("T6 pairs", t6), ("T7 de-duplication", t7), ("T8 firewall", t8), ("T9 amounts", t9),
                     ("T10 time words", t10), ("T11 names", t11), ("T13 tags", t13), ("T14 carry", t14),
                     ("T15 sidecar", t15), ("T16 goods", t16), ("T17 outsiders", t17), ("T19 lexicon source", t19),
                     ("T20 situation", t20), ("T21 run path", t21), ("T23 raw text", t23), ("T25 self-correction", t25),
                     ("T26 either-or", t26), ("T27 disjoint split", t27), ("T31 noise language", t31),
                     ("T32 path firewall", t32), ("T33 warnings and K1", t33), ("T34 window slot", t34),
                     ("T35 unit slot", t35), ("T36 lexicon words held by the noise layer", t36),
                     ("T37 window-decided meaning", t37), ("T38 new group codes", t38)):
        run(name, fn)
    print("NOT HERE: T2, T12, T28 (scripts/hudhud_k2_noise.py --self-test), T18 (hudhud_cycle), T22 (hudhud_sets), "
          "T24 (token report)")
    fails = [r for r in results if r[0] == "FAIL"]
    print(f"hudhud_k2_generate self-test: {len([r for r in results if r[0] == 'PASS'])} passed, {len(fails)} failed, "
          f"{len([r for r in results if r[0] == 'SKIPPED'])} skipped")
    return 1 if fails else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
