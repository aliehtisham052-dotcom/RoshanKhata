#!/usr/bin/env python3
"""Hudhud's labelled sentence sets: one JSONL view of them all, and a quality gate (task T27, 16 Nov 2026).

The sets, as they are kept today:

  train     shared/hudhud/<lang>.tsv and shared/hudhud/more/<lang>.tsv (`meaning<TAB>sentence`), the bank the sense
            learns from; gen_hudhud_bank.py keeps two of every ten first-round sentences of a meaning back as
  heldout   the held-out set (shared/src/jvmSharedTest/resources/hudhud/heldout.tsv), the only accuracy figure;
  owner     owner_set.tsv and owner_1000.tsv (the owner's own kind of question; acceptable readings, `|` between);
  review    review_d.tsv and review_o.tsv (a reviewer's sentences, the reading they have now, OK or not yet).

    python3 scripts/hudhud_sets.py --jsonl OUT.jsonl   # every row of every set, one JSON object a line
    python3 scripts/hudhud_sets.py --check             # the quality gate (the strings job runs this)
    python3 scripts/hudhud_sets.py --report            # the gate, plus every overlap and duplicate it knows of
    python3 scripts/hudhud_sets.py --write-overlap     # rewrite the overlap list (it only ever shrinks)
    python3 scripts/hudhud_sets.py --check --near-list 40          # the gate, plus the first 40 near-duplicate pairs
    python3 scripts/hudhud_sets.py --check --sealed /owner/folder  # plus the sealed set v2, from OUTSIDE the repository
    python3 scripts/hudhud_sets.py --check --near-strict           # fail on any near-duplicate of a trained sentence

A JSONL record: id, text, language, split (train / heldout / owner / review), source (file:line), and what the set
says of the sentence — `meaning` (the bank's label) with `ask` (the reading that meaning is answered as, from
Hudhud.kt's own table), or `accepted` (owner sets), or `ask` + `status` (review sets); `context` is the sentence
before a follow-up; `entities` only where the text itself says it (the bank's placeholders {NAME} and {ITEM});
`tags` (follow_up, mixed_script, not_yet, placeholder, language_inferred). Nothing is invented: a field nobody wrote
is absent or null.

The gate fails on
  1. leakage — a train sentence that is also a held-out, owner or review sentence (compared as gen_hudhud_bank.py
     compares: no case, no marks or punctuation, single spaces — after `fold`, which maps look-alike letters (Arabic and
     Urdu kaf/yeh/heh, Cyrillic and Greek letters shaped like Latin ones, full-width forms), other scripts' digits and
     removes zero-width/format characters and tatweel; a pure-ASCII sentence keys exactly as gen_hudhud_bank.py keys it). The overlap that was already there on 16 Nov 2026 is
     listed in scripts/hudhud_sets_overlap.tsv, sentence by sentence: fixing it means changing the bank, which means
     learning the sense again (lessons 106, 111), so it waits for the next retrain. A new overlap fails, and so does
     a listed one that has gone (take it off the list, so the list stays true);
  2. a phone-number-shaped run of digits that is not the invented family (check_invented_numbers.py's FAMILY);
  3. a label that is not a reading Hudhud can make — a bank meaning not in Hudhud.kt's meaning table, a reading or
     an accepted prefix whose kind is not an Ask, whose value is not in its enum, or a help page that does not exist;
  4. an empty or whitespace sentence, a language code not among the nine, columns out of place (count, ids, status,
     meaning numbers, a sentence column holding a label or a language);
  5. one sentence with two meanings in train + held-out (a label conflict).
Drift protection, not proof (lesson 125): it cannot say that a label is the RIGHT one; docs/hudhud-annotation-guide.md
says how to choose it.

NEAR-DUPLICATES (plan Marhala 3, 25 Nov 2026; REPORT ONLY unless --near-strict). Every --check also compares the sets'
sentences after a stronger fold (`near_key`: the leakage key, then {NAME}/{ITEM} and the test books' invented customer and
product names in their scripts masked as one name and one product word, every run of digits one number, spaces folded) and
by character 3-grams (Jaccard of the folded sentence's 3-grams, padded with a space, >= NEAR_JACCARD = 0.80). It counts the
pairs between the families train, heldout, owner, review and (with --sealed) sealed — never two sentences of one family — and
prints one line per pair of families: "same after masking" (Jaccard 1) and "near" (>= 0.80). The exit code is unchanged by
them unless --near-strict, which fails on any pair with a TRAIN sentence (the known overlap list keeps exact leakage apart).
`--sealed DIR` reads every *.tsv, *.csv and *.txt in DIR and its sub-folders (any case of the suffix), a folder of the owner's
outside the repository (D12, D18): one sentence a line, or a header with a `sentence` column read BY NAME (a file with columns
and no such header is refused); `#` lines are skipped. Any other kind of file (but *.log), an unreadable file or a folder with
no such file is REFUSED (protected_files: discovery fails closed). For the sealed set only counts and the sealed file's own
line numbers are printed, never a sentence and never the repository sentence it meets (plan "Never" 9: nothing is fixed by
looking at the sealed set). Cross-script twins (Roman Urdu and Urdu script) are not compared here: their letters differ; the
calibration's folds (scripts/hudhud_calib_folds.py) keep those together by place instead.
"""
import importlib.util
import json
import re
import sys
import unicodedata
from collections import Counter, defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "shared/src/jvmSharedTest/resources/hudhud"
ENGINE = ROOT / "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data"
OVERLAP = ROOT / "scripts/hudhud_sets_overlap.tsv"
APP_HUDHUD = ROOT / "app/src/main/java/com/innovation313/roshankhata"

# The nine languages. Indonesian is "id" in the bank's file names and "in" (Android's folder) in the review sets.
LANGUAGES = {"en", "ur", "ur-Latn", "hi", "bn", "ar", "fa", "sd", "id"}
ALIASES = {"in": "id"}
SCRIPT_OF = {"en": "Latn", "ur-Latn": "Latn", "id": "Latn", "ur": "Arab", "sd": "Arab", "ar": "Arab", "fa": "Arab",
             "hi": "Deva", "bn": "Beng"}
STATUSES = {"OK", "MISS", "GUESS", "NOW"}
PLACEHOLDERS = {"{NAME}": "person", "{ITEM}": "product"}
PLACEHOLDER = re.compile(r"\{(?:NAME|ITEM)\}")


def _load(name):
    spec = importlib.util.spec_from_file_location(name, ROOT / "scripts" / f"{name}.py")
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


BANK = _load("gen_hudhud_bank")
NUMBERS = _load("check_invented_numbers")
# Compared as the shipped recipe compares (recipe 2 keeps Devanagari and Bengali marks: "कि" is not "के").
_BASE_KEY = BANK.key if BANK.DEFAULT_RECIPE == 1 else BANK.key_indic

# Look-alike letters folded to one form before any comparison (security audit 1 Dec 2026): without this a copy of a protected
# sentence with an Arabic kaf/yeh for the Urdu one, a zero-width space, full-width letters or a Cyrillic "о" slipped past the
# leakage key and all three leak rules. Lower and upper case are both listed (the key lowers case only afterwards).
_CONFUSABLES = {
    # Arabic letters typed for the Urdu/Persian ones: kaf, yeh (with alef maksura, yeh barree and the Pashto e), heh (with ae
    # and teh marbuta). Hudhud's own reader folds the same letters (VoiceQuestion.kt: ي ى -> ی, ك -> ک, ه ة ە -> ہ), so two
    # sentences that differ only here are ONE input to the model; yeh barree is folded here too (audit 1 Dec), the reader keeps it.
    "ك": "ک", "ي": "ی", "ى": "ی", "ے": "ی", "ې": "ی",
    "ه": "ہ", "ە": "ہ", "ة": "ہ",
    # Cyrillic letters that look like Latin ones.
    "а": "a", "в": "b", "е": "e", "к": "k", "м": "m", "н": "h", "о": "o", "р": "p", "с": "c", "т": "t", "у": "y", "х": "x",
    "і": "i", "ј": "j", "ѕ": "s", "ԁ": "d", "ԛ": "q", "ԝ": "w", "һ": "h", "ӏ": "l",
    "А": "A", "В": "B", "Е": "E", "К": "K", "М": "M", "Н": "H", "О": "O", "Р": "P", "С": "C", "Т": "T", "У": "Y", "Х": "X",
    "І": "I", "Ј": "J", "Ѕ": "S", "Ԛ": "Q", "Ԝ": "W", "Һ": "H", "Ӏ": "l",
    # Greek letters that look like Latin ones.
    "α": "a", "β": "b", "ε": "e", "ι": "i", "κ": "k", "ν": "v", "ο": "o", "ρ": "p", "τ": "t", "υ": "u", "χ": "x", "γ": "y",
    "Α": "A", "Β": "B", "Ε": "E", "Ζ": "Z", "Η": "H", "Ι": "I", "Κ": "K", "Μ": "M", "Ν": "N", "Ο": "O", "Ρ": "P", "Τ": "T",
    "Υ": "Y", "Χ": "X",
    # Latin letters that are not ASCII but read as ASCII ones (NFKD leaves them).
    "ı": "i", "ȷ": "j", "ɑ": "a", "ɡ": "g", "ℓ": "l",
}
_CONFUSABLE_TABLE = str.maketrans(_CONFUSABLES)
_TATWEEL = "ـ"


def fold(text):
    """The one deliberate look-alike fold, applied before key() and near_key(): NFKD (full-width letters and digits, Arabic
    presentation forms and ligatures to their plain letters; diacritics and harakat split off, which key() then drops), every
    format character removed (category Cf: zero-width space/joiners U+200B-U+200F, word joiner U+2060, BOM U+FEFF, soft hyphen
    U+00AD, bidi controls), tatweel removed, the look-alikes of _CONFUSABLES mapped to one form, and every decimal digit of any
    script (Arabic-Indic, Persian, Devanagari, Bengali, full-width) to its ASCII digit. A pure-ASCII text is returned
    UNCHANGED, so every ASCII/Roman sentence keys exactly as before the fold existed."""
    if text.isascii():
        return text
    t = unicodedata.normalize("NFKD", text)
    out = []
    for c in t:
        cat = unicodedata.category(c)
        if cat == "Cf" or c == _TATWEEL:
            continue
        if cat == "Nd":
            out.append(str(unicodedata.decimal(c)))
            continue
        out.append(c)
    return "".join(out).translate(_CONFUSABLE_TABLE)


def key(text):
    """The leakage key: fold() (look-alikes, zero-width characters, other scripts' digits), then the shipped recipe's key
    (no case, no marks or punctuation but the Indic vowel signs under recipe 2, single spaces)."""
    return _BASE_KEY(fold(text))


# ---------------------------------------------------------------------------------------------------------------
# What Hudhud can read, from his own code (so the gate follows the engine, never a copy of it).

def _enum(text, name):
    # Comments out first: a ";" inside a comment (7 Dec 2026, BC-809: AboutTopic's doc comments hold one) must not end the body.
    text = re.sub(r"/\*.*?\*/", "", text, flags=re.S)
    text = re.sub(r"//[^\n]*", "", text)
    m = re.search(r"enum class " + re.escape(name) + r"\s*\{(.*?)(?:;|\n\s*\})", text, re.S)
    if not m:
        raise SystemExit(f"hudhud_sets: enum {name} not found")
    body = m.group(1)
    return {w for w in re.findall(r"\b[A-Z][A-Z0-9_]*\b", body)}


def _block(text, start):
    """The text of the brace block that opens on the line holding [start]."""
    i = text.index(start)
    j = text.index("{", i)
    depth = 0
    for k in range(j, len(text)):
        depth += {"{": 1, "}": -1}.get(text[k], 0)
        if depth == 0:
            return text[j + 1:k]
    raise SystemExit(f"hudhud_sets: unclosed block after {start!r}")


class Engine:
    def __init__(self):
        hud = (ENGINE / "Hudhud.kt").read_text(encoding="utf-8")
        vq = (ENGINE / "VoiceQuestion.kt").read_text(encoding="utf-8")
        ask = _block(hud, "sealed class Ask")
        self.kinds = set(re.findall(r"^\s{8}(?:data\s+)?(?:class|object)\s+(\w+)", ask, re.M))
        # The meaning table: `"label" -> Ask...` inside `return when (label) {`.
        table = _block(hud, "return when (label)")
        self.meanings = {}
        for labels, rhs in re.findall(r'^\s*("[a-z_]+"(?:\s*,\s*"[a-z_]+")*)\s*->\s*(.+)$', table, re.M):
            for label in re.findall(r'"([a-z_]+)"', labels):
                self.meanings[label] = self._shown(rhs)
        # A meaning whose branch is a block (`"entry_gave", "entry_got" -> {`) is read by the Ask it builds.
        for label, shown in list(self.meanings.items()):
            if shown is None and label.startswith("entry_"):
                self.meanings[label] = "Entry"
        if not self.kinds or len(self.meanings) < 40:
            raise SystemExit("hudhud_sets: could not read Hudhud.kt's Ask kinds or meaning table")
        kind = _enum(vq, "Kind")
        window = _enum(vq, "Window")
        facet = _enum(hud, "Facet")
        # The second part of a reading, as HudhudShown spells it (tests' HudhudShown.of).
        self.values = {
            "Figure": [kind], "Count": [_enum(hud, "Thing"), window | {"null"}], "Status": [_enum(hud, "StatusOf")],
            "Person": [facet], "Goods": [_enum(hud, "GoodsFacet")], "Shop": [_enum(hud, "ShopFacet")],
            "About": [_enum(hud, "AboutTopic")], "Chat": [_enum(hud, "Talk")], "NeedName": [facet | {"null"}],
            "Period": [_enum(hud, "Measure")], "Help": [self._pages()],
            # Round 4 (4 Dec 2026): HudhudShown prints a ranking as Rank:<by>:<window> (null = this season, D51) and a count as Tally:<of>.
            "Rank": [_enum(vq, "RankBy"), window | {"null"}], "Tally": [_enum(vq, "TallyOf")],
        }
        # Tags the entity metrics read from an accepted list besides readings ("PaidOut": money went out), named in
        # HudhudEntities.sideOfShown: they are no reading, but they say the side a row expects.
        entities = (ROOT / "shared/src/jvmSharedTest/kotlin/com/innovation313/roshankhata/data/HudhudEntities.kt")
        self.side_tags = set(re.findall(r'shown == "([A-Za-z]+)"', entities.read_text(encoding="utf-8"))) - self.kinds

    @staticmethod
    def _shown(rhs):
        """`Ask.Figure(VoiceQuestion.Kind.TO_GET)` -> "Figure:TO_GET"; `figureOver(VoiceQuestion.Kind.X, …)` -> "Figure:X"."""
        m = re.match(r"figureOver\((?:\w+\.)*(\w+)", rhs)
        if m:
            return "Figure:" + m.group(1)
        m = re.match(r"Ask\.(\w+)(?:\((?:\w+\.)*([A-Z][A-Z0-9_]*)\b)?", rhs)
        if not m:
            return None
        return m.group(1) + (":" + m.group(2) if m.group(2) else "")

    @staticmethod
    def _pages():
        pages = {l.split("\t")[0] for l in (RES / "pages.tsv").read_text(encoding="utf-8").splitlines()
                 if l.strip() and not l.startswith("#")}
        for path in list(ENGINE.glob("Hudhud*.kt")) + list(APP_HUDHUD.rglob("Hudhud*.kt")):
            pages |= set(re.findall(r'"((?:screen|intro|faq)_[a-z0-9_]+)"', path.read_text(encoding="utf-8")))
        return pages

    def reading_problem(self, reading, prefix):
        """Why [reading] is no reading Hudhud can make (None when it is one). A [prefix] (an owner set's accepted
        answer) may stop part way through its last part: "Figure:SALES" accepts "Figure:SALES_TODAY"."""
        parts = reading.split(":")
        head, rest = parts[0], parts[1:]
        if head not in self.kinds:
            return f"'{head}' is not a kind of Hudhud.Ask"
        allowed = self.values.get(head, [])
        # Wave 2 (4 Dec 2026): a threshold count is shown "Tally:CUSTOMERS_TO_GET:>10000" (over) or ":<5000" (under), HudhudShown.
        if head == "Tally" and len(rest) == 2 and rest[0] in allowed[0] and re.fullmatch(r"[<>][0-9]+", rest[1]):
            return None
        if len(rest) > len(allowed):
            return f"'{reading}' has more parts than a {head} reading has"
        for i, part in enumerate(rest):
            last = i == len(rest) - 1
            ok = part in allowed[i] or (prefix and last and any(v.startswith(part) for v in allowed[i]))
            if not ok:
                return f"'{part}' is not a {head} value" + (" (no such help page)" if head == "Help" else "")
        return None


# ---------------------------------------------------------------------------------------------------------------
# Reading the sets.

def _rows(path):
    for n, raw in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
        if raw.strip() and not raw.startswith("#"):
            yield n, raw.split("\t")


def scripts_of(text):
    found = set()
    for c in text:
        if not c.isalpha():
            continue
        name = unicodedata.name(c, "")
        for word, script in (("ARABIC", "Arab"), ("DEVANAGARI", "Deva"), ("BENGALI", "Beng"), ("LATIN", "Latn")):
            if word in name:
                found.add(script)
                break
        else:
            found.add(name.split(" ")[0] if name else "?")
    return found


def _tags(text, language, context=None):
    tags = []
    if context:
        tags.append("follow_up")
    letters = scripts_of(PLACEHOLDER.sub("", text))
    if len(letters) > 1:
        tags.append("mixed_script")
    if any(p in text for p in PLACEHOLDERS):
        tags.append("placeholder")
    return tags


def _entities(text):
    found = {role: p for p, role in PLACEHOLDERS.items() if p in text}
    return found or None


def records(engine, problems):
    """Every row of every set as a record; a row that cannot be read is added to [problems] and left out."""
    out = []

    def bad(where, why):
        problems.append(f"{where}: {why}")

    # train and held-out, by the bank's own reader (gen_hudhud_bank.read and numbered_lines_of), each row traced back to
    # its file and line; no second parser of the bank's files.
    first, more = {}, {}
    for lang in BANK.LANGS:
        for folder, into in ((BANK.SRC, first), (BANK.MORE, more)):
            path = folder / f"{lang}.tsv"
            if path.exists():
                for n, label, text in BANK.numbered_lines_of(path):
                    into.setdefault((lang, label, text), f"{path.relative_to(ROOT)}:{n}")
    bank, held = BANK.read()
    for split, rows in (("train", bank), ("heldout", held)):
        for i, (lang, label, text) in enumerate(rows):
            src = first.get((lang, label, text)) or more.get((lang, label, text)) or "?"
            out.append({"id": f"{split}-{lang}-{i:05d}", "text": text, "language": lang, "split": split,
                        "source": src, "meaning": label, "ask": engine.meanings.get(label),
                        "entities": _entities(text), "tags": _tags(text, lang)})

    # The owner's sets: Roman Urdu as he wrote them (said by the script, never by guess: a row in Arabic script would
    # be "ur"); the language is marked inferred.
    for name, meaning_col in (("owner_set.tsv", None), ("owner_1000.tsv", 2)):
        path = RES / name
        want = 3 if meaning_col is None else 4
        for n, cols in _rows(path):
            where = f"{name}:{n}"
            if len(cols) != want:
                bad(where, f"{len(cols)} columns, expected {want}")
                continue
            rid, text, accepted = cols[0], cols[1], cols[-1]
            if not re.fullmatch(r"[A-Z]\d{3,4}", rid):
                bad(where, f"id '{rid}' is not a letter and three or four digits")
            if meaning_col is not None and not re.fullmatch(r"[1-9]\d?", cols[meaning_col]):
                bad(where, f"meaning '{cols[meaning_col]}' is not a number 1-99")
            lang = "ur" if "Arab" in scripts_of(text) else "ur-Latn"
            rec = {"id": f"owner-{rid}", "text": text, "language": lang, "split": "owner", "source": where,
                   "accepted": accepted.split("|"), "entities": None,
                   "tags": _tags(text, lang) + ["language_inferred"]}
            if meaning_col is not None:
                rec["meaning"] = cols[meaning_col]
            out.append(rec)

    # The review sets: language, status, sentence, the sentence before it, the reading now.
    for name in ("review_d.tsv", "review_o.tsv"):
        tag = name[len("review_"):-len(".tsv")]
        for n, cols in _rows(RES / name):
            where = f"{name}:{n}"
            if len(cols) != 5:
                bad(where, f"{len(cols)} columns, expected 5 (language, status, sentence, before, reading)")
                continue
            lang_raw, status, text, before, reading = cols
            lang = ALIASES.get(lang_raw, lang_raw)
            if status not in STATUSES:
                bad(where, f"status '{status}' is not one of {sorted(STATUSES)}")
            tags = _tags(text, lang, before) + ([] if status == "OK" else ["not_yet"])
            out.append({"id": f"review-{tag}-{n:04d}", "text": text, "language": lang, "split": "review",
                        "source": where, "ask": reading, "status": status, "context": before or None,
                        "entities": None, "tags": tags})
    return out


# ---------------------------------------------------------------------------------------------------------------
# The gate.

LABEL_LIKE = re.compile(r"^[A-Z][A-Za-z]+(?::[A-Za-z0-9_]+)*$")
DIGITS = re.compile(r"(?<![\w])(\+|00)?\d(?:[ \-]?\d){6,}(?![\w])")


def phone_problem(text):
    """A run of digits shaped like a phone number that is not the invented family; amounts (seven or more digits
    written plainly, as "1000000") are not phone-shaped."""
    # ID-ONLY (L1, review 1 Dec 2026): the reason says which number of the sentence it is, never its digits (the message goes
    # into gate.txt and gate-leak-only.txt, and the sentence may be a row of an additions or protected file).
    plain = NUMBERS.ascii_digits(text)
    for i, (op, sub, written) in enumerate(NUMBERS.numbers_in(plain), 1):
        if (op, sub) not in NUMBERS.FAMILY:
            return f"phone-shaped number {i} of the sentence (digits not shown): only the invented 0300 1234567 family may be used"
    for i, m in enumerate(DIGITS.finditer(plain), 1):
        digits = re.sub(r"\D", "", m.group(0))
        international = bool(m.group(1)) and len(digits) >= 9
        trunk = digits.startswith("0") and 10 <= len(digits) <= 12
        if international or trunk or len(digits) >= 10:
            if not any((op, sub) in NUMBERS.FAMILY for op, sub, _ in NUMBERS.numbers_in(m.group(0))):
                return (f"digit run {i} of the sentence is phone-shaped (digits not shown): only the invented 0300 1234567 "
                        "family may be used")
    return None


def overlaps(recs):
    """(set name, folded key) for every train sentence that is also a sentence of another set."""
    train = {key(r["text"]) for r in recs if r["split"] == "train"}
    found = set()
    for r in recs:
        if r["split"] == "train":
            continue
        k = key(r["text"])
        if k in train:
            found.add(("heldout.tsv" if r["split"] == "heldout" else r["source"].split(":")[0], k))
    return found


def known_overlaps():
    """The listed overlaps as (set, key). The listed text is the key as it was written (before fold existed), so it is keyed
    again here: key(key_then(t)) == key(t) for every sentence of the sets (test_hudhud_leak_hardening holds it), and an entry
    written with an Arabic yeh still names the sentence now keyed with the Urdu one."""
    if not OVERLAP.exists():
        return set()
    out = set()
    for l in OVERLAP.read_text(encoding="utf-8").splitlines():
        if l.strip() and not l.startswith("#"):
            name, k = l.split("\t", 1)
            out.add((name, key(k)))
    return out


def check(engine, recs, problems):
    """Every problem is ID-ONLY (L1, review 1 Dec 2026): file:line, the column and the kind, never a cell's text (the cycle runs
    this on a candidate tree whose more/ files carry the additions rows, and its lines go into gate.txt)."""
    for r in recs:
        where, text = r["source"], r["text"]
        if not text.strip():
            problems.append(f"{where}: empty sentence")
            continue
        if r["language"] not in LANGUAGES:
            problems.append(f"{where}: the language is not one of the nine")
        elif r["split"] != "owner":
            own = SCRIPT_OF[r["language"]]
            if own not in scripts_of(text) and scripts_of(PLACEHOLDER.sub("", text)):
                problems.append(f"{where}: a {r['language']} sentence with no {own} letter (columns or language mixed up?)")
        if LABEL_LIKE.match(text) and engine.reading_problem(text, prefix=False) is None:
            problems.append(f"{where}: the sentence column holds a reading (not shown): columns mixed up?")
        if text.strip() in {"ur-Latn"} | STATUSES:
            problems.append(f"{where}: the sentence column holds a language or status word (not shown): columns mixed up?")
        for field in ("text", "context"):
            if r.get(field):
                why = phone_problem(r[field])
                if why:
                    problems.append(f"{where}: {field} {why}")
        if "meaning" in r and r["split"] in ("train", "heldout"):
            if r["meaning"] not in engine.meanings:
                problems.append(f"{where}: the meaning is not in Hudhud.kt's meaning table")
        if r["split"] == "owner":
            for a in r["accepted"]:
                if a in engine.side_tags:
                    continue
                why = engine.reading_problem(a, prefix=True) if a else "an empty accepted reading"
                if why:
                    problems.append(f"{where}: accepted {why}")
        if r["split"] == "review":
            why = engine.reading_problem(r["ask"], prefix=False) if r["ask"] else "no reading"
            if why:
                problems.append(f"{where}: reading {why}")

    # One sentence, one meaning (train and held-out).
    meanings, where_of = defaultdict(set), defaultdict(list)
    for r in recs:
        if r["split"] in ("train", "heldout"):
            meanings[key(r["text"])].add(r["meaning"])
            where_of[key(r["text"])].append(r["source"])
    for k, labels in sorted(meanings.items()):
        if len(labels) > 1:
            shown = ", ".join(sorted(set(where_of[k]))[:6])
            problems.append(f"label conflict: one sentence (not shown) with {len(labels)} meanings at {shown}")

    # Leakage, against the list of what was already there.
    now, known = overlaps(recs), known_overlaps()
    train_at = {}
    for r in recs:
        if r["split"] == "train":
            train_at.setdefault(key(r["text"]), r["source"])
    for name, k in sorted(now - known):
        problems.append(f"leakage: the train sentence at {train_at.get(k, '?')} (not shown) is also a {name} sentence "
                        "(a set measured must not be learnt)")
    for name, k in sorted(known - now):
        problems.append(f"{OVERLAP.name}: '{k}' ({name}) no longer overlaps: take it off the list")
    return now


def duplicates_within(recs):
    out = []
    for split in ("owner", "review"):
        seen = defaultdict(list)
        for r in recs:
            if r["split"] == split:
                seen[(r["source"].split(":")[0], key(r["text"]), r.get("context") or "")].append(r["source"])
        out += [(k, v) for k, v in seen.items() if len(v) > 1]
    return out


# ---------------------------------------------------------------------------------------------------------------
# Near-duplicates (report only by default).

NEAR_JACCARD = 0.80
# The invented books of the set tests (HudhudOwnerSetTest, HudhudSenseTest and their copies in the shared harness): two-word
# names first, so "Saleem Bhai" is one name and "bhai" alone stays a word.
_NAME_PHRASES = ["Ali Raza", "Bashir Ahmad", "Tariq Butt", "Naeem Khan", "Saleem Bhai", "Kamran Traders",
                 "علی رضا", "علي رضا", "अली रज़ा", "আলী রাজা"]
_NAME_WORDS = ["Ali", "Raza", "Bashir", "Ahmad", "Tariq", "Butt", "Naeem", "Khan", "Saleem", "Kamran"]
_GOODS_WORDS = ["Urea", "DAP", "Sugar", "Paracetamol", "Atta", "Ghee", "یوریا", "يوريا", "यूरिया", "ইউরিয়া"]
_NAME_TOKEN, _ITEM_TOKEN, _NUM_TOKEN = "qqname", "qqitem", "qqnum"
_PHRASES = None


def near_key(text):
    """The sentence folded for the near-duplicate scan: fold() first (look-alikes, zero-width characters, other scripts'
    digits; a pure-ASCII text is unchanged by it), then the leakage key, names, products and numbers masked."""
    global _PHRASES
    if _PHRASES is None:
        _PHRASES = ([(key(p), _NAME_TOKEN) for p in _NAME_PHRASES],
                    {key(w): _NAME_TOKEN for w in _NAME_WORDS} | {key(w): _ITEM_TOKEN for w in _GOODS_WORDS})
    phrases, words = _PHRASES
    t = fold(text).replace("{NAME}", f" {_NAME_TOKEN} ").replace("{ITEM}", f" {_ITEM_TOKEN} ")
    t = "".join("0" if unicodedata.category(c) == "Nd" else c for c in t)
    t = " " + key(t) + " "
    for p, tok in phrases:
        t = t.replace(f" {p} ", f" {tok} ")
    out = []
    for w in t.split():
        w = words.get(w, w)
        w = _NUM_TOKEN if re.fullmatch(r"0+(?:[.,]0+)*", w) else w
        if not (w == _NUM_TOKEN and out and out[-1] == _NUM_TOKEN):
            out.append(w)
    return " ".join(out)


def _grams(k):
    b = f" {k} "
    return {b[i:i + 3] for i in range(len(b) - 2)} if len(b) >= 3 else {b}


# ---------------------------------------------------------------------------------------------------------------
# The leak rules of D37 (K2 design TODO-4, test T22): one function, so the gate, the ledger and `gate --leak-only` cannot drift.

LEAK_WORD_JACCARD = 0.80   # word-set Jaccard of two near_key texts
LEAK_EDIT_SIMILARITY = 0.85   # 1 - Levenshtein / the longer length, on two near_key texts
_LEAK_EDIT_NUM, _LEAK_EDIT_DEN = 17, 20   # 0.85 as an integer ratio: no floating-point edge at exactly 0.85


def _edit_distance_within(a, b, limit):
    """The Levenshtein distance of a and b when it is <= limit, else limit + 1 (banded rows: cost O(len * limit))."""
    if abs(len(a) - len(b)) > limit:
        return limit + 1
    if len(a) < len(b):
        a, b = b, a
    prev = list(range(len(b) + 1))
    for i, ca in enumerate(a, 1):
        lo, hi = max(1, i - limit), min(len(b), i + limit)
        cur = [limit + 1] * (len(b) + 1)
        cur[0] = i if i <= limit else limit + 1
        for j in range(lo, hi + 1):
            cost = 0 if ca == b[j - 1] else 1
            cur[j] = min(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost, limit + 1)
        if min(cur[max(0, lo - 1):hi + 1]) > limit:
            return limit + 1
        prev = cur
    return min(prev[len(b)], limit + 1)


def _leak_prep_uncached(k):
    return k, _grams(k), frozenset(k.split())


_LEAK_PREP = {}


def _leak_prep(k):
    got = _LEAK_PREP.get(k)
    if got is None:
        got = _LEAK_PREP[k] = _leak_prep_uncached(k)
    return got


_NEAR_KEYS = {}


def _nk(text):
    k = _NEAR_KEYS.get(text)
    if k is None:
        k = _NEAR_KEYS[text] = near_key(text)
    return k


def leak_rules(key_a, key_b):
    """Which of the three leak rules fire on two near_key texts: {char3, word, edit} as booleans.
    char3: Jaccard of the 3-grams (_grams) >= NEAR_JACCARD (D26); word: Jaccard of the word sets >= 0.80; edit: character
    edit similarity 1 - Levenshtein / the longer length >= 0.85 (D37). Two identical non-empty texts fire all three; an
    empty text fires none."""
    off = {"char3": False, "word": False, "edit": False}
    if not key_a or not key_b:
        return off
    if key_a == key_b:
        return {"char3": True, "word": True, "edit": True}
    _, ga, wa = _leak_prep(key_a)
    _, gb, wb = _leak_prep(key_b)
    inter = len(ga & gb)
    char3 = inter / (len(ga) + len(gb) - inter) >= NEAR_JACCARD
    inter_w = len(wa & wb)
    word = inter_w / (len(wa) + len(wb) - inter_w) >= LEAK_WORD_JACCARD
    longer = max(len(key_a), len(key_b))
    limit = (longer * (_LEAK_EDIT_DEN - _LEAK_EDIT_NUM)) // _LEAK_EDIT_DEN   # largest d with (longer - d) / longer >= 0.85
    edit = False
    if abs(len(key_a) - len(key_b)) <= limit:
        # Each edit spoils at most three 3-grams, so fewer shared grams than this cannot be within the limit.
        if len(ga & gb) >= min(len(ga), len(gb)) - 3 * limit:
            edit = _edit_distance_within(key_a, key_b, limit) <= limit
    return {"char3": char3, "word": word, "edit": edit}


def leak_hits(candidate_text, candidate_label, protected):
    """The hits of one candidate sentence against protected sentences, by the three leak rules of D37.

    [protected] is an iterable of (text, label, source_id); texts are folded with near_key here. A hit is a dict
    {source_id, rules: [the rules that fired, of char3/word/edit], exact: bool (the folded texts are identical), action}.
    action is "drop" when char3 fired (D26 / design step 6), or when only word/edit fired and the candidate's label equals the
    protected label (a non-empty label on both sides); "report" for a word/edit-only hit with another label (an opposite-side
    hard negative: a person decides). The protected text is never put in a result: only its source_id."""
    ck = _nk(candidate_text)
    hits = []
    if not ck:
        return hits
    for text, label, source_id in protected:
        pk = _nk(text)
        fired = leak_rules(ck, pk)
        rules = [r for r in ("char3", "word", "edit") if fired[r]]
        if not rules:
            continue
        same = bool(candidate_label) and candidate_label == label
        drop = "char3" in rules or same
        hits.append({"source_id": source_id, "rules": rules, "exact": ck == pk,
                     "action": "drop" if drop else "report"})
    return hits


def comparable_label(rec):
    """The label a protected record may be compared with in leak_hits: the bank's own meaning label of a train or HELDOUT row,
    and None for every other row (owner, review, sealed, reserve, generative). An owner row's `accepted` readings and a review
    row's `ask` are readings, not meaning labels: comparing them with a candidate's meaning could turn a hard-negative report
    into a silent drop, so they are never used."""
    return rec.get("meaning") if rec.get("split") in ("train", "heldout") else None


def leak_extra_hits(candidates, protected):
    """The hits of D37's TWO NEW rules (word, edit) that the 3-gram rule (D26) did NOT catch: the one function the ordinary
    gate, `gate --leak-only` and the Claude-input ledger all call, so the thresholds and the label rule cannot drift between them.

    [candidates] is an iterable of (candidate_id, text, label); [protected] an iterable of (text, label, source_id) (label None
    when the protected row has no comparable label: owner, review, sealed, reserve and generative rows). Each result is
    leak_hits' dict plus candidate_id. A hit where char3 fired is NOT returned: the 3-gram refusal stays with near_duplicates
    (D26, unchanged). action is "drop" only for a candidate and a protected row with the same non-empty label; a protected row
    with no label can only ever give "report" (a person decides). No protected text is put in a result: only source_id."""
    protected = list(protected)
    index = _LeakIndex([_nk(text) for text, _, _ in protected])
    found = []
    for candidate_id, text, label in candidates:
        for h in _indexed_leak_hits(text, label, protected, index):
            if "char3" not in h["rules"]:
                found.append(dict(h, candidate_id=candidate_id))
    return found


def _unfiltered_leak_extra_hits(candidates, protected):
    """The reference: leak_extra_hits as it was before the prefilter (every candidate against every protected row). Kept so a
    test can hold the filtered function to it on every input (scripts/test_hudhud_prefilter.py); nothing else calls it."""
    protected = list(protected)
    found = []
    for candidate_id, text, label in candidates:
        for h in leak_hits(text, label, protected):
            if "char3" not in h["rules"]:
                found.append(dict(h, candidate_id=candidate_id))
    return found


# ---------------------------------------------------------------------------------------------------------------
# The prefilter of the leak scan (2 Dec 2026): the same hits as leak_hits, without comparing a candidate with every protected row.
#
# leak_rules(a, b) is the ONLY judge: the filter decides only WHICH pairs it is asked about, and it may only skip a pair that
# provably fires no rule. Each rule needs something of the pair that costs far less than the rule itself (G = distinct 3-grams,
# W = distinct words, l = key length, "small" = the member with the smaller G):
#   char3 (Jaccard of G >= 4/5):  5 * min(|Ga|,|Gb|) >= 4 * max(...)  (J <= min/max), and |Ga & Gb| >= ceil(4/5 * |G_small|)
#                                  (J >= 4/5 means inter >= 4/5 * union >= 4/5 * |G_small|; int division is correctly rounded and two
#                                  different fractions of a union under 10^7 differ by far more than a float's last digit).
#   word (Jaccard of W >= 4/5):    the same two facts on W.
#   edit (similarity >= 17/20):    |la - lb| <= limit, limit = 3 * max(la, lb) // 20 (leak_rules' own first test), hence
#                                  ceil(17 * la / 20) <= lb <= 20 * la // 17; and |Ga & Gb| >= |G_small| - 3 * limit (leak_rules' own
#                                  second test, each edit spoils at most three 3-grams), so with limit <= 3 * (20 * l // 17) // 20 the
#                                  small member shares at least |G_small| - SLACK(l_small) grams.
# The bounds hold for BOTH members of a pair, not only for the smaller one: J >= 4/5 gives inter >= 4/5 * union >= 4/5 * |G_x|
# for x = either member, and an edit spoils at most three grams of either text (the edit distance is symmetric; SLACK uses the
# partner's longest possible length). So for either member x, a pair that must share at least `need_x` grams of x shares one of the
# first |G_x| - need_x + 1 grams of x in ANY fixed total order of the grams (the others are need_x - 1 at most). Hence each probe
# direction is sufficient ALONE: the candidate's prefix looked up in the protected rows' full postings (x = the candidate), or all
# of the candidate's grams looked up in the protected rows' prefix postings (x = the protected row). Both are probed on purpose:
# redundancy by design, so a bound that is wrong in one direction is covered by the other (scripts/test_hudhud_prefilter.py holds
# each direction to the reference alone). The same for words. The one case with no "must share at least one gram" is a member
# with |G| <= SLACK(l) (edit may then hold with no shared gram): such rows ("sparse": a long text of few distinct grams) are
# never filtered by grams, only by the three cheap integer tests above. The survivors of all this go to leak_rules, unchanged,
# so a result is the reference's result.

def _slack(length):
    """3 * (the largest edit limit a partner of a key of this length can have): the most grams an edit can spoil."""
    return 3 * (3 * (20 * length // 17) // 20)


def _prefix_len(size, need):
    return max(1, min(size, size - need + 1))


def _fixed_order(items, freq):
    """The items in the filter's one total order: the rarest first, an item the index does not know last, ties by the item."""
    return sorted(items, key=lambda x: (freq.get(x, 1 << 60), x))


class _LeakIndex:
    """Prefix index over the protected rows' near_keys (identical keys share one entry; an empty key never hits)."""

    def __init__(self, keys):
        rows = defaultdict(list)
        for i, k in enumerate(keys):
            if k:
                rows[k].append(i)
        self.keys = list(rows)
        self.rows = [rows[k] for k in self.keys]
        self.gfreq, self.wfreq = Counter(), Counter()
        preps = [_leak_prep(k) for k in self.keys]
        for _, gs, ws in preps:
            self.gfreq.update(gs)
            self.wfreq.update(ws)
        self.glen = [len(p[1]) for p in preps]
        self.wlen = [len(p[2]) for p in preps]
        self.klen = [len(k) for k in self.keys]
        self.gfull, self.gpre = defaultdict(list), defaultdict(list)
        self.wfull, self.wpre = defaultdict(list), defaultdict(list)
        self.sparse = []
        for e, (k, gs, ws) in enumerate(preps):
            gp, wp, sparse = self.prefixes(k, gs, ws)
            if sparse:
                self.sparse.append(e)
            for g in gs:
                self.gfull[g].append(e)
            for w in ws:
                self.wfull[w].append(e)
            for g in gp:
                self.gpre[g].append(e)
            for w in wp:
                self.wpre[w].append(e)

    def prefixes(self, k, gs, ws):
        """(the gram prefix, the word prefix, sparse) of a key: what its partners must share, in the filter's order."""
        s, sw, length = len(gs), len(ws), len(k)
        need = (4 * s + 4) // 5                       # char3: ceil(4/5 * s)
        need_e = s - _slack(length)                   # edit: at least this many shared grams, when it is at least 1
        sparse = need_e < 1
        if not sparse:
            need = min(need, need_e)
        gp = _fixed_order(gs, self.gfreq)[:_prefix_len(s, max(1, need))]
        wp = _fixed_order(ws, self.wfreq)[:_prefix_len(sw, max(1, (4 * sw + 4) // 5))]
        return gp, wp, sparse

    def survivors(self, ck):
        """Entry numbers that may fire a rule against the key ck (a superset of those that do), in no order."""
        _, gs, ws = _leak_prep(ck)
        gp, wp, sparse = self.prefixes(ck, gs, ws)
        if sparse:
            near = range(len(self.keys))
        else:
            near = set(self.sparse)
            for g in gp:
                near.update(self.gfull.get(g, ()))
            for w in wp:
                near.update(self.wfull.get(w, ()))
            for g in gs:
                near.update(self.gpre.get(g, ()))
            for w in ws:
                near.update(self.wpre.get(w, ()))
        out = []
        lc, sg, sw = len(ck), len(gs), len(ws)
        for e in near:
            lp = self.klen[e]
            longer = lc if lc > lp else lp
            if abs(lc - lp) <= 3 * longer // 20:      # edit's length test
                out.append(e)
                continue
            a, b = self.glen[e], sg                    # char3's size test
            if 5 * (a if a < b else b) >= 4 * (a if a > b else b):
                out.append(e)
                continue
            a, b = self.wlen[e], sw                    # word's size test
            if 5 * (a if a < b else b) >= 4 * (a if a > b else b):
                out.append(e)
        return out


def _indexed_leak_hits(candidate_text, candidate_label, protected, index):
    """leak_hits(candidate_text, candidate_label, protected), asking leak_rules only about the pairs the index lets through;
    [protected] is a list and [index] its _LeakIndex. The hits come in the protected rows' order, as leak_hits gives them."""
    ck = _nk(candidate_text)
    hits = []
    if not ck:
        return hits
    chosen = []
    fired_of = {}
    for e in index.survivors(ck):
        fired = leak_rules(ck, index.keys[e])
        rules = [r for r in ("char3", "word", "edit") if fired[r]]
        if rules:
            fired_of[e] = rules
            chosen.extend((i, e) for i in index.rows[e])
    chosen.sort()
    for i, e in chosen:
        _, label, source_id = protected[i]
        rules = fired_of[e]
        same = bool(candidate_label) and candidate_label == label
        drop = "char3" in rules or same
        hits.append({"source_id": source_id, "rules": list(rules), "exact": ck == index.keys[e],
                     "action": "drop" if drop else "report"})
    return hits


def _family(r):
    return {"train": "train", "heldout": "heldout", "owner": "owner", "review": "review"}.get(r["split"], r["split"])


SEALED_COLUMNS = {"id", "writer", "language", "meaning", "person", "amount", "side", "card_id", "family", "script",
                  "source", "tag", "checked"}


# Protected files (sealed Test A, reserve R, generative): which files of a folder are read. Discovery FAILS CLOSED (security audit
# 1 Dec 2026: a case-sensitive one-level glob skipped `b.TSV`, sub-folders and .csv in silence).
PROTECTED_SUFFIXES = (".tsv", ".csv", ".txt")          # read, whatever the case of the suffix, in every sub-folder
PROTECTED_SKIP_SUFFIXES = (".log",)                     # the evaluator's access log (hudhud_testa_eval.py --access-log)
PROTECTED_SKIP_NAMES = {".ds_store", "thumbs.db", "desktop.ini"}   # the operating system's own folder files


def _is_link_like(f):
    """A symlink, or a Windows junction / mount point (os.path.isjunction from Python 3.12; else the reparse-point attribute)."""
    import os
    if os.path.islink(f):
        return True
    isj = getattr(os.path, "isjunction", None)
    if isj is not None and isj(f):
        return True
    try:
        attrs = getattr(os.lstat(f), "st_file_attributes", 0)
    except OSError:
        return True
    return bool(attrs & 0x400)   # FILE_ATTRIBUTE_REPARSE_POINT


def protected_files(path, who, flag):
    """[(file, shown name)] of a protected path: a file (it must end in .tsv, .csv or .txt, any case), or a folder searched
    RECURSIVELY for such files (shown name = the path inside the folder, so `sub/a.tsv` and `a.tsv` are told apart). Fails
    closed with a message naming only the path given and a file name, never a sentence: a file of any other kind in the folder
    (except *.log, the access log, and the system's .DS_Store / Thumbs.db / desktop.ini) is REFUSED, not skipped; a file that
    cannot be read as UTF-8 text is refused; a folder with no readable file is refused. [who] prefixes the message, [flag] names
    the option (--sealed, --reserve, ...)."""
    p = Path(path).expanduser()
    if p.is_file():
        if not p.name.lower().endswith(PROTECTED_SUFFIXES):
            raise SystemExit(f"{who}: {flag} {p.name}: not a .tsv, .csv or .txt file (refused, never guessed)")
        found = [(p, p.name)]
    elif p.is_dir():
        found = []
        for f in sorted(p.rglob("*")):
            if f.is_dir() and _is_link_like(f):
                # L2 (review 1 Dec 2026): Path.rglob does not follow a symlinked sub-folder (nor a Windows junction), so its
                # files were never read and the run passed in silence. Refused, fail closed; only the place inside the folder.
                raise SystemExit(f"{who}: {flag}: {f.relative_to(p).as_posix()}: a linked sub-folder (symlink or junction) in a "
                                 "protected folder is refused, never skipped (copy its files in instead)")
            if f.is_dir():
                continue
            shown = f.relative_to(p).as_posix()
            low = f.name.lower()
            if low.endswith(PROTECTED_SUFFIXES):
                found.append((f, shown))
            elif low.endswith(PROTECTED_SKIP_SUFFIXES) or low in PROTECTED_SKIP_NAMES:
                continue
            else:
                raise SystemExit(f"{who}: {flag}: {shown}: a file that is not .tsv, .csv or .txt in a protected folder is "
                                 "refused, never skipped (move it out; an access log is named *.log)")
        if not found:
            raise SystemExit(f"{who}: {flag} {path}: no .tsv, .csv or .txt file in the folder (an empty protected folder is "
                             "refused: nothing would be checked)")
    else:
        raise SystemExit(f"{who}: {flag} {path}: not found")
    for f, shown in found:
        try:
            f.read_bytes().decode("utf-8-sig")
        except (OSError, UnicodeDecodeError) as e:
            raise SystemExit(f"{who}: {flag}: {shown}: cannot be read as UTF-8 text ({type(e).__name__}): refused")
    return found


def protected_table(f, shown, who):
    """(line number, cells, raw line) of every non-blank, non-`#` line of a protected file. A .csv file is read with the csv
    module (quoted commas and quoted line breaks kept; the line number is where the row starts); every other file is split on
    tabs. A .csv file must have a header row: it is never a plain list (a comma inside a sentence would split it)."""
    import csv
    text = f.read_text(encoding="utf-8-sig")
    if not shown.lower().endswith(".csv"):
        return [(n, raw.split("\t"), raw) for n, raw in enumerate(text.splitlines(), 1)
                if raw.strip() and not raw.startswith("#")]
    out = []
    reader = csv.reader(text.splitlines(keepends=True))
    start = 1
    try:
        for cells in reader:
            n, start = start, reader.line_num + 1
            raw = ",".join(cells)
            if not "".join(cells).strip() or (cells and cells[0].startswith("#")):
                continue
            out.append((n, cells, raw))
    except csv.Error:
        raise SystemExit(f"{who}: {shown}: not a readable CSV file (refused)")
    return out


def sealed_records(folder, flag="--sealed"):
    """The sealed set v2 from the owner's folder (never the repository), read BY HEADER NAME (G0 gate report 12 item 10).

    The files are protected_files(): every *.tsv, *.csv and *.txt in the folder and its sub-folders, whatever the case of the
    suffix; another kind of file, an unreadable file or a folder with no such file stops the run (an access log must be named
    *.log). A tab-separated (or .csv) file must start (after blank and # lines) with a header that has a `sentence` column; that
    column is taken by its name, the header row is skipped, and any row whose column count differs from the header's, or whose
    sentence is empty, stops the run (file:line only, never the text). A .tsv/.txt file with no tab at all and no header-like
    first line is a plain list, one sentence a line (as before); a .csv file always needs the header. A file WITHOUT a
    `sentence` column is refused: the old "column with most letters" guess took the header, or the longer `meaning` column, and
    still passed. A file in a sub-folder is named by its path inside the folder (`sub/a.tsv:3`)."""
    root = Path(folder).expanduser()
    if not root.is_dir():
        raise SystemExit(f"hudhud_sets: {flag} {folder}: not a folder")
    if ROOT in root.resolve().parents or root.resolve() == ROOT:
        raise SystemExit(f"hudhud_sets: {flag} must be a folder OUTSIDE the repository (D12, D18)")
    out = []
    for path, shown in protected_files(root, "hudhud_sets", flag):
        names, col = None, None   # names: the header's column names; col: the index of `sentence` (None = plain list)
        started = False
        csv_file = shown.lower().endswith(".csv")
        for n, cells, raw in protected_table(path, shown, "hudhud_sets"):
            where = f"{shown}:{n}"
            if not started:
                started = True
                head = [c.strip().lower() for c in cells]
                if "sentence" in head:
                    if head.count("sentence") > 1:
                        raise SystemExit(f"hudhud_sets: {where}: more than one `sentence` column in the header")
                    names, col = head, head.index("sentence")
                    continue
                if len(head) > 1 or SEALED_COLUMNS & set(head) or csv_file:
                    raise SystemExit(f"hudhud_sets: {where}: a sealed file with columns needs a header with a `sentence` "
                                     "column (read by name, never guessed by length)")
            if col is None:
                if len(cells) > 1:
                    raise SystemExit(f"hudhud_sets: {where}: a tab in a plain-list file (a file with columns needs a header)")
                text = raw
            else:
                if len(cells) != len(names):
                    raise SystemExit(f"hudhud_sets: {where}: {len(cells)} columns, the header has {len(names)}")
                text = cells[col]
                if not text.strip():
                    raise SystemExit(f"hudhud_sets: {where}: empty sentence")
            out.append({"id": f"sealed-{shown}-{n}", "text": text, "split": "sealed", "source": where})
    return out


def near_duplicates(recs, threshold=NEAR_JACCARD):
    """Pairs (a, b, jaccard) of sentences of two different families with Jaccard >= threshold of their folded 3-grams.
    Prefix filtering (the rarest grams first) keeps it to seconds: a pair at or above the threshold shares one of the first
    |A| - ceil(t|A|) + 1 grams of A."""
    import math
    docs = []
    for r in recs:
        k = near_key(r["text"])
        if k:
            docs.append((r, _family(r), k, _grams(k)))
    freq = Counter(g for _, _, _, gs in docs for g in gs)
    postings = defaultdict(list)
    for i, (_, _, _, gs) in enumerate(docs):
        for g in gs:
            postings[g].append(i)
    found = {}
    for i, (r, fam, k, gs) in enumerate(docs):
        if fam == "train":
            continue
        order = sorted(gs, key=lambda g: (freq[g], g))
        prefix = order[:len(order) - math.ceil(threshold * len(order)) + 1]
        cands = set()
        for g in prefix:
            cands.update(postings[g])
        for j in cands:
            if j == i:
                continue
            r2, fam2, k2, gs2 = docs[j]
            if fam2 == fam:
                continue
            if not (threshold * len(gs) <= len(gs2) <= len(gs) / threshold):
                continue
            inter = len(gs & gs2)
            jac = inter / (len(gs) + len(gs2) - inter)
            if jac >= threshold:
                a, b = (j, i) if j < i else (i, j)
                found[(a, b)] = (docs[a][0], docs[b][0], 1.0 if k == k2 else jac)
    return list(found.values())


def near_report(pairs, listed=0):
    """One line per pair of families; with [listed], that many example pairs (never a sealed sentence)."""
    fams = ["train", "heldout", "owner", "review", "sealed"]
    by = defaultdict(lambda: [0, 0, 0])
    for a, b, jac in pairs:
        fa, fb = sorted((_family(a), _family(b)), key=fams.index)
        by[(fa, fb)][0 if key(a["text"]) == key(b["text"]) else 1 if jac >= 1.0 else 2] += 1
    lines = [f"near-duplicates (pairs of sentences; Jaccard of 3-grams >= {NEAR_JACCARD}, names/products/numbers masked; report only):"]
    for (fa, fb), (exact, same, near) in sorted(by.items(), key=lambda kv: (fams.index(kv[0][0]), fams.index(kv[0][1]))):
        lines.append(f"  {fa} x {fb}: {exact} exact (the leakage key), {same} the same once masked, {near} near")
    if not by:
        lines.append("  none")
    if listed:
        shown = 0
        for a, b, jac in sorted(pairs, key=lambda p: (-p[2], p[0]["source"], p[1]["source"])):
            if shown >= listed:
                break
            if "sealed" in (_family(a), _family(b)):
                s = a if _family(a) == "sealed" else b
                o = b if s is a else a
                lines.append(f"  {jac:.2f} sealed {s['source']} ~ a {_family(o)} sentence (not shown: plan Never 9)")
            else:
                lines.append(f"  {jac:.2f} {a['source']} '{a['text']}' ~ {b['source']} '{b['text']}'")
            shown += 1
    return lines


def _arg(argv, name):
    return argv[argv.index(name) + 1] if name in argv and argv.index(name) + 1 < len(argv) else None


def main(argv):
    engine, problems = Engine(), []
    recs = records(engine, problems)
    if "--jsonl" in argv:
        out = Path(argv[argv.index("--jsonl") + 1])
        with out.open("w", encoding="utf-8") as f:
            for r in recs:
                f.write(json.dumps(r, ensure_ascii=False) + "\n")
        print(f"{len(recs)} records written to {out}: " +
              ", ".join(f"{s} {n}" for s, n in sorted(Counter(r['split'] for r in recs).items())))
        if "--check" not in argv:
            return 0
    if "--write-overlap" in argv:
        # The list may only shrink: once it exists, a new overlap is never written into it by this flag.
        now = overlaps(recs)
        if OVERLAP.exists():
            now &= known_overlaps()
        lines = ["# Train sentences that were also held-out, owner or review sentences on 16 Nov 2026 (hudhud_sets.py).",
                 "# Each goes when the bank is next changed and the sense learnt again; nothing may be added by hand.",
                 "# set<TAB>sentence as compared (no case, marks or punctuation)"]
        lines += [f"{name}\t{k}" for name, k in sorted(now)]
        OVERLAP.write_text("\n".join(lines) + "\n", encoding="utf-8")
        print(f"{len(now)} overlaps written to {OVERLAP.relative_to(ROOT)}")
        return 0
    now = check(engine, recs, problems)
    near_lines = []
    if "--check" in argv or "--report" in argv:
        scanned = recs + (sealed_records(_arg(argv, "--sealed")) if _arg(argv, "--sealed") else [])
        pairs = near_duplicates(scanned)
        listed = int(_arg(argv, "--near-list") or (20 if "--report" in argv else 0))
        near_lines = near_report(pairs, listed)
        if "--near-strict" in argv:
            for a, b, jac in pairs:
                if "train" in (_family(a), _family(b)):
                    o = b if _family(a) == "train" else a
                    where = o["source"] if _family(o) != "sealed" else f"sealed {o['source']}"
                    problems.append(f"near-duplicate ({jac:.2f}) of a train sentence: {where}")
        print("\n".join(near_lines))
    if "--report" in argv:
        for name, n in sorted(Counter(name for name, _ in now).items()):
            print(f"known overlap with train: {name} {n}")
        for (src, k, ctx), where in duplicates_within(recs):
            print(f"duplicate within {src}: '{k}'{' after ' + repr(ctx) if ctx else ''} at {', '.join(where)}")
    if problems:
        print("\n".join(problems))
        print(f"hudhud sets: {len(problems)} problem(s)")
        return 1
    print(f"hudhud sets OK: {len(recs)} sentences ({', '.join(f'{s} {n}' for s, n in sorted(Counter(r['split'] for r in recs).items()))}); "
          f"{len(now)} known train overlaps listed in {OVERLAP.name}")
    return 0


def guarded_main(argv):
    """main, with an unexpected exception said by its TYPE only and exit 2 (L6, review 1 Dec 2026): its message may hold a path
    or a byte of a protected file. SystemExit (the expected refusals, with their own words) passes unchanged."""
    try:
        return main(argv)
    except Exception as exc:  # noqa: BLE001 (the one place every unexpected failure is caught)
        print(f"hudhud_sets: stopped by an unexpected {type(exc).__name__} (its message is not printed: it may hold a path or a "
              "protected byte); exit 2")
        return 2


if __name__ == "__main__":
    sys.exit(guarded_main(sys.argv[1:]))
