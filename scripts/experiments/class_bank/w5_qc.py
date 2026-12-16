#!/usr/bin/env python3
"""QC of the W5 pool (docs/w5-scale-up-spec-16dec2026.md, section 6): the automatic checks on every generated row, the cell counts
against the targets, the leak gate, the rules-only disagreement report and the sample to read.

    python3 -I scripts/experiments/class_bank/w5_qc.py --pool F [--pool F ...] --out build/w5qc [--sealed DIR] [--reserve DIR]
                    [--no-leak] [--rules | --rules-read FILE] [--verdicts FILE]
    python3 -I scripts/experiments/class_bank/w5_qc.py --write-targets      # (re)write w5-targets.tsv from TARGET RULE below
    python3 -I scripts/experiments/class_bank/w5_qc.py --check-targets      # w5-targets.tsv equals the rule (exit 1 if not)

THE ROW (the cycle's additions format, scripts/hudhud_cycle.py): lang<TAB>label<TAB>sentence<TAB>source<TAB>tags
  source  `synthetic` (every W5 row; the `label=` token is added at merge after the owner's yes, window plan O1)
  tags    `W5;g=G1;reg=<register>;form=<q|c|s>` and, on a hard-negative row, `hn=HN-xx` (a family of the spec's section 4)

PER ROW, in this order (a row stops at its first refusal; every reason is said by position, never by echoing protected text):
  1. columns, language, label (a label of bank.tsv), source, tags (group of the language, register, form, hn family);
  2. script: the language's own letters (a Latin-script language has no other letters; any other language has at least half
     its letters in its script, Latin allowed for code-mixing), and the letter rules measured on the training rows
     (shared/hudhud/more/: Arabic never پ چ ژ گ ی ک or Urdu/Sindhi letters; Persian never ي ك or Urdu/Sindhi letters; Urdu never
     ي ك or Sindhi letters; Sindhi never ی or the Urdu-only letters); a Latin-script row that reads as another Latin language
     (none of its own function words, two or more of the other's) is refused;
  3. privacy and naming: placeholders only {NAME} and {ITEM}; no app or assistant name in any script; no common real first name
     (whole words); the cycle's own name rule (a capital Latin word, the test books' names) and phone rule, plus no digit run of
     nine or more;
  4. duplicates: the folded key (hudhud_sets.key) and the masked key (hudhud_sets.near_key) against bank.tsv, the additions files
     (additions-w*.tsv) and the pool itself (first row wins); same key with another label = a label conflict;
  5. near rows (character 3-grams of near_key, hudhud_sets.near_duplicates): a copy of a spec gloss (>= 0.80) is refused; the
     same label as a bank or additions row at >= 0.90, or as an earlier pool row at >= 0.90, is refused (nothing new); another
     label at >= 0.80 goes to REVIEW unless both pool rows carry the same hn family (a designed minimal pair);
  6. the leak gate (scripts/hudhud_cycle.py gate --leak-only, with --sealed/--reserve when given): a refusal is a refusal, a REPORT
     line is REVIEW (a person decides, plan part 4 rule 3);
  7. rules-only reader (--rules runs w5_rules_read.sh; --rules-read reads its output): a row the rules read on FIRM ground as
     another label goes to REVIEW (it is a label error, or one of the engine faults BC-1341..1348; the sense only turns a firm
     reading at 0.99, so such a row is the most likely to be wrong or useless).

THE SAMPLE (read-list.tsv): >= 5 % of the accepted rows of every language (seeded, spread over the labels), every REVIEW row, every
entry_gave / entry_got row. --verdicts FILE (`<pool>:<line><TAB>OK|WRONG[<TAB>note]`) closes them: a WRONG row is dropped; a cell
with a WRONG row and unread rows is ESCALATE (read it in full); a fully read cell with more than 3 % wrong is REJECT (all its rows
out; the generator rewrites the cell); a REVIEW row is accepted only with an OK verdict.

OUTPUT (all under --out): qc-rows.tsv (every row's status and reasons), cells.tsv (language x label: target, accepted, registers,
forms, hard negatives, read, wrong, status), read-list.tsv, pool-checked.tsv (what the leak gate and the reader read),
pool-accepted.tsv (the rows that may be merged), summary.md. Exit 0 when it ran (refused rows are normal), 2 on a usage error.
"""
import argparse
import hashlib
import importlib.util
import math
import random
import re
import subprocess
import sys
import unicodedata
from collections import Counter, defaultdict
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
BANK = ROOT / "shared/src/jvmSharedTest/resources/hudhud/bank.tsv"
TARGETS = HERE / "w5-targets.tsv"
GLOSSES = HERE / "w5-spec-glosses.tsv"
RULES_SH = HERE / "w5_rules_read.sh"
SEED = 20261216

LANGS = ("en", "ur", "ur-Latn", "hi", "bn", "ar", "fa", "sd", "id")
GROUP_OF = {"ur": "G1", "ur-Latn": "G1", "sd": "G1", "hi": "G2", "bn": "G2", "en": "G2", "ar": "G3", "fa": "G3", "id": "G3"}
SCRIPT = {"en": "Latn", "ur-Latn": "Latn", "id": "Latn", "ur": "Arab", "sd": "Arab", "ar": "Arab", "fa": "Arab", "hi": "Deva",
          "bn": "Beng"}

# TARGET RULE (spec section 2): rows per language, weighted to where the sense is weakest (held-out misses ar 11, fa 9, id 7, bn 7,
# sd 5 of 130 each) and where the owner's own lists are (Roman Urdu: owner_1000 reads 816 of 1000 right); then per label by tier.
LANG_TOTAL = {"ur-Latn": 1700, "ar": 1550, "fa": 1500, "ur": 1450, "id": 1450, "bn": 1400, "sd": 1400, "hi": 1300, "en": 1250}
TIER_A = {"profit", "sales_today", "sales_period", "collected", "drawer", "cashbook_today", "to_get", "to_give", "who_owes_most",
          "not_paid", "party_balance", "invoices_today", "tickets_today", "bills_today", "entries_today", "goods_stock", "low_stock",
          "count_customers", "count_products", "app_about", "today_summary", "book_summary", "app_opens", "calculator_uses",
          "entry_gave", "entry_got"}
TIER_C = {"who_are_you", "abilities", "how_are_you", "can_talk", "address", "salaam", "hello", "thanks", "bye", "praise",
          "act_fly", "act_dance", "act_jump"}
WEIGHT_A, WEIGHT_B, WEIGHT_C = 1.5, 1.0, 0.5
REGISTERS = {"plain": 0.20, "polite": 0.12, "rushed": 0.14, "voice": 0.14, "mixed": 0.12, "worried": 0.09, "rude": 0.09, "long": 0.10}
FORMS = {"q", "c", "s"}
HN_FAMILIES = {f"HN-{i:02d}" for i in range(1, 23)}
SAMPLE_SHARE = 0.05
CELL_WRONG_MAX = 0.03
NEAR_SAME = 0.90
NEAR_OTHER = 0.80

# Letters measured on shared/hudhud/more/<lang>.tsv (16 Dec 2026, 975 rows each): ar has none of پ چ ژ گ ی ک or the Urdu/Sindhi
# letters; fa none of ي ك or Urdu/Sindhi; ur none of ي ك or Sindhi; sd none of ی or the Urdu-only letters (850 of 975 sd rows
# carry a Sindhi letter, so its absence is not refused).
SD_LETTERS = set("ڪڳڱڄڃٻڀٺٽٿڦڻڏڌڊڍڇ")
UR_ONLY = set("ٹڈڑںےھۓ")
FORBIDDEN_LETTERS = {
    "ar": set("پچژگیک") | UR_ONLY | SD_LETTERS,
    "fa": set("يك") | UR_ONLY | SD_LETTERS,
    "ur": set("يك") | SD_LETTERS,
    "sd": set("ی") | UR_ONLY,
}

# Function words of the three Latin-script languages (lower case). A row is refused only when it has NONE of its own language's
# words and two or more of another's (test: under 2 % of the training rows of each language would be refused).
LATIN_WORDS = {
    "en": set("""the is are was were what how much many my me i you your of to in on for did do does today show tell please who when
        which this that have has a an and give can will it all total with from yesterday month week list any there name money owe pay
        paid left stock thanks thank hello hi hey good buddy bro sir ok okay yes no not about app price rate number phone details limit
        profit backup salary cheque cheques receipts bills invoices entries calculator customers suppliers products items returns goods
        expense cash summary date time day great nice wow excellent smart job work where why been be by at so just still got took gave
        sold sell bought buy left due dues owes we our us they them he she his her our let need want know see check""".split()),
    "ur-Latn": set("""hai hain ka ki ke kya kitna kitni kitne mein me ko se ne kar karo do dikhao batao bata aaj kal kaun kon kis kab mera
        meri mere tum aap hua hui hue tha thi the nahi na bhai yaar ji wala wali sab kuch kaise kahan gaya gayi diye diya liye liya aaya
        aaye raha rahe rahi hun hoon ho koi abhi zara dena lena paise udhaar udhar hisaab hisab dukaan dukan maal saman bikri wapas ab
        phir aur par pe tak wale is us ye yeh wo woh chahiye hota hoti sakte sakta theek acha achha shukriya salam assalam bhi jaldi
        jaldi yar bas bohat bahut kitnay kyun kyon apna apni apne hamara kaam baqi baki wusooli""".split()),
    "id": set("""berapa yang saya ada sudah hari ini apa siapa kapan tolong dong ya kak bang tadi kemarin bulan minggu di ke dari untuk dan
        itu aku kamu anda bisa sih nih gak nggak tidak belum mana bagaimana gimana cara jumlah penjualan untung stok barang pelanggan
        utang hutang lihat tampilkan kasih tahu sekarang punya toko semua lagi sama buat mau harga nomor terima halo selamat pagi
        sampai jumpa hai bagus hebat terbang lompat menari joget pak bu mas bos udah aja kok deh kalau masih banyak sedikit uang""".split()),
}

# No app or assistant name, in any script (the owner's rule: they stay out of every text other models or outsiders see).
BRAND_PATTERNS = [re.compile(p, re.IGNORECASE) for p in (
    r"\bhud\s*-?\s*hud\b", r"\bhood\s*-?\s*hood\b", r"\broshan\s*-?\s*khata\b", r"\binnovation\s*-?\s*313\b",
    r"ہدہد", r"هدهد", r"ھدھد", r"हुदहुद", r"হুদহুদ", r"روشن\s*کھات", r"روشن\s*ڪ?ک?ھات", r"रोशन\s*खाता", r"রোশন\s*খাতা")]
# Common real first names, whole words, per script (an invented person is {NAME}). Not listed, because the training rows use them
# as other words: Arabic "علي" ("on me", a money word), "علی" (the farewell "یا علی"), Latin "aslam" (a spelling of the salaam).
NAME_WORDS = {
    "Latn": set("""ali ahmed ahmad muhammad mohammad mohammed hassan hussain usman bilal imran kamran tariq saleem akram rashid zahid
        nadeem asif fatima ayesha aisha rahul amit priya ravi raju suresh budi siti agus dewi rahim karim abdul john david sarah""".split()),
    "Arab": {"احمد", "محمد", "بلال", "عمران", "فاطمہ", "فاطمه", "فاطمة", "عائشہ", "عائشة", "اسلم", "کامران", "خالد", "أحمد",
             "طارق", "سلیم", "سليم"},
    "Deva": {"राम", "अमित", "राहुल", "प्रिया", "रवि", "सुरेश", "अली", "मोहम्मद"},
    "Beng": {"রহিম", "করিম", "আলী", "রাহুল", "সুমন", "মোহাম্মদ"},
}
BRACES = re.compile(r"[{}]")
LONG_DIGITS = re.compile(r"\d{9,}")


def _load(path, name):
    spec = importlib.util.spec_from_file_location(name, path)
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


_SETS = None
_CYCLE = None


def sets():
    global _SETS
    if _SETS is None:
        _SETS = _load(ROOT / "scripts/hudhud_sets.py", "hudhud_sets")
    return _SETS


def cycle():
    global _CYCLE
    if _CYCLE is None:
        _CYCLE = _load(ROOT / "scripts/hudhud_cycle.py", "hudhud_cycle")
    return _CYCLE


# ---------------------------------------------------------------------------------------------------------------------------
# Targets.

def bank_labels(path=BANK):
    return sorted({line.split("\t", 1)[0] for line in path.read_text(encoding="utf-8").splitlines() if "\t" in line})


def weight(label):
    return WEIGHT_A if label in TIER_A else WEIGHT_C if label in TIER_C else WEIGHT_B


def targets(labels):
    """{(lang, label): rows}: each language's total split over the labels by weight, largest remainder, so every language sums
    exactly to LANG_TOTAL."""
    out = {}
    total_w = sum(weight(l) for l in labels)
    for lang in LANGS:
        raw = {l: LANG_TOTAL[lang] * weight(l) / total_w for l in labels}
        base = {l: math.floor(v) for l, v in raw.items()}
        left = LANG_TOTAL[lang] - sum(base.values())
        for l in sorted(labels, key=lambda l: (-(raw[l] - base[l]), l))[:left]:
            base[l] += 1
        for l in labels:
            out[(lang, l)] = base[l]
    return out


def targets_text(labels):
    t = targets(labels)
    lines = ["# W5 pool targets (docs/w5-scale-up-spec-16dec2026.md section 2), written by w5_qc.py --write-targets; never edit by hand.",
             "lang\tlabel\ttier\ttarget"]
    for lang in LANGS:
        for l in labels:
            tier = "A" if l in TIER_A else "C" if l in TIER_C else "B"
            lines.append(f"{lang}\t{l}\t{tier}\t{t[(lang, l)]}")
    return "\n".join(lines) + "\n"


def read_targets(path=TARGETS):
    out = {}
    for line in path.read_text(encoding="utf-8").splitlines():
        if not line or line.startswith("#") or line.startswith("lang\t"):
            continue
        lang, label, _, n = line.split("\t")
        out[(lang, label)] = int(n)
    return out


# ---------------------------------------------------------------------------------------------------------------------------
# Per-row checks. Each returns a reason (never the sentence) or None.

def script_of(c):
    name = unicodedata.name(c, "")
    for word, s in (("ARABIC", "Arab"), ("DEVANAGARI", "Deva"), ("BENGALI", "Beng"), ("LATIN", "Latn")):
        if word in name:
            return s
    return "other"


def _letters(text):
    return [c for c in re.sub(r"\{(?:NAME|ITEM)\}", " ", text) if c.isalpha()]


def script_problem(lang, text):
    letters = _letters(text)
    if not letters:
        return "no letter"
    own = SCRIPT[lang]
    counts = Counter(script_of(c) for c in letters)
    foreign = set(counts) - {own, "Latn"}
    if foreign:
        return f"letters of another script ({', '.join(sorted(foreign))})"
    if own == "Latn":
        return None
    if counts[own] * 2 < len(letters):
        return f"fewer than half of the letters are {own} (code-mixing keeps the language's own script in the majority)"
    bad = sorted({c for c in letters if c in FORBIDDEN_LETTERS.get(lang, ())})
    if bad:
        return f"a letter the {lang} training rows never use (U+{ord(bad[0]):04X}): wrong language or wrong letter form"
    return None


def latin_words(text):
    return re.findall(r"[a-z]+", re.sub(r"\{(?:NAME|ITEM)\}", " ", text).lower())


def latin_language_problem(lang, text):
    if SCRIPT[lang] != "Latn":
        return None
    words = latin_words(text)
    own = sum(w in LATIN_WORDS[lang] for w in words)
    if own:
        return None
    for other, ws in LATIN_WORDS.items():
        if other != lang and sum(w in ws for w in words) >= 2:
            return f"reads as {other}: none of {lang}'s function words and two or more of {other}'s"
    return None


def privacy_problem(lang, text):
    rest = re.sub(r"\{(?:NAME|ITEM)\}", " ", text)
    if BRACES.search(rest):
        return "a brace that is not {NAME} or {ITEM}"
    for p in BRAND_PATTERNS:
        if p.search(text):
            return "the app's or the assistant's name (never in a row)"
    words = re.findall(r"[^\W\d_]+", rest)
    for i, w in enumerate(words, 1):
        if w.lower() in NAME_WORDS["Latn"] or w in NAME_WORDS["Arab"] or w in NAME_WORDS["Deva"] or w in NAME_WORDS["Beng"]:
            return f"word {i} is a common real first name: write {{NAME}}"
    s = sets()
    why = cycle().name_problem(text, s, cycle().ALLOWED_WORDS)
    if why:
        return why
    why = s.phone_problem(text)
    if why:
        return why
    if LONG_DIGITS.search(s.NUMBERS.ascii_digits(text)):
        return "a digit run of nine or more (an amount that long is not a shop's; a phone number never)"
    return None


def tags_problem(lang, label, source, tags, labels):
    if lang not in LANGS:
        return "the language column is not one of the nine"
    if label not in labels:
        return "the label is not a bank label"
    if source != "synthetic":
        return "source must be synthetic"
    toks = [t for t in re.split(r"[;,\s]+", tags) if t]
    if not toks or toks[0] != "W5":
        return "tags must start with W5"
    kv = dict(t.split("=", 1) for t in toks[1:] if "=" in t)
    if kv.get("g") != GROUP_OF[lang]:
        return f"g= must be {GROUP_OF[lang]} for {lang}"
    if kv.get("reg") not in REGISTERS:
        return "reg= must be one of " + "/".join(REGISTERS)
    if kv.get("form") not in FORMS:
        return "form= must be q, c or s"
    if "hn" in kv and kv["hn"] not in HN_FAMILIES:
        return "hn= is not a family of the spec (HN-01..HN-22)"
    if "label" in kv:
        return "no label= token in the pool (it is added at merge after the owner's yes)"
    return None


def parse_tags(tags):
    toks = [t for t in re.split(r"[;,\s]+", tags) if t]
    return dict(t.split("=", 1) for t in toks[1:] if "=" in t)


# ---------------------------------------------------------------------------------------------------------------------------
# Reading the files.

class Row:
    __slots__ = ("file", "line", "lang", "label", "text", "source", "tags", "status", "reasons", "kv", "checked_line", "rules")

    def __init__(self, file, line, cols):
        self.file, self.line = file, line
        cols = cols + [""] * (5 - len(cols))
        self.lang, self.label, self.text, self.source, self.tags = (c.strip() for c in cols[:5])
        self.text = " ".join(self.text.split())
        self.lang = {"in": "id"}.get(self.lang, self.lang)
        self.status, self.reasons, self.kv, self.checked_line, self.rules = "ACCEPT", [], {}, None, None

    @property
    def ref(self):
        return f"{self.file}:{self.line}"

    def refuse(self, why):
        if self.status != "REFUSE":
            self.status = "REFUSE"
        self.reasons.append(why)

    def review(self, why):
        if self.status == "ACCEPT":
            self.status = "REVIEW"
        self.reasons.append(why)


def read_pool(paths):
    rows = []
    for p in paths:
        name = Path(p).name
        for n, raw in enumerate(Path(p).read_text(encoding="utf-8").splitlines(), 1):
            if not raw.strip() or raw.lstrip().startswith("#"):
                continue
            cols = raw.split("\t")
            r = Row(name, n, cols)
            if len(cols) != 5:
                r.refuse(f"{len(cols)} columns, expected 5")
            rows.append(r)
    return rows


def read_known():
    """[(text, label, where)] of bank.tsv and the additions files (training data only)."""
    out = []
    for n, line in enumerate(BANK.read_text(encoding="utf-8").splitlines(), 1):
        if "\t" in line:
            label, text = line.split("\t", 1)
            out.append((text, label, f"bank.tsv:{n}"))
    for f in sorted(HERE.glob("additions-w*.tsv")):
        for n, line in enumerate(f.read_text(encoding="utf-8").splitlines(), 1):
            cols = line.split("\t")
            if line.startswith("#") or len(cols) < 3:
                continue
            out.append((cols[2], cols[1], f"{f.name}:{n}"))
    return out


def read_glosses(path=GLOSSES):
    if not path.exists():
        return []
    out = []
    for n, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
        cols = line.split("\t")
        if line.startswith("#") or len(cols) < 3 or cols[0] == "family":
            continue
        out.append((cols[2], cols[1], f"{path.name}:{n}"))
    return out


# ---------------------------------------------------------------------------------------------------------------------------
# The checks over the whole pool.

def check_rows(rows, labels, known, glosses):
    s = sets()
    for r in rows:
        if r.status == "REFUSE":
            continue
        why = tags_problem(r.lang, r.label, r.source, r.tags, labels)
        if why:
            r.refuse(why)
            continue
        r.kv = parse_tags(r.tags)
        if not r.text:
            r.refuse("empty sentence")
            continue
        for check in (script_problem, latin_language_problem, privacy_problem):
            why = check(r.lang, r.text)
            if why:
                r.refuse(why)
                break
    # 4. exact and masked duplicates
    seen_key, seen_near = {}, {}
    for text, label, where in known:
        seen_key.setdefault(s.key(text), (label, where))
        seen_near.setdefault(s.near_key(text), (label, where))
    for r in rows:
        if r.status == "REFUSE":
            continue
        for keyf, seen, kind in ((s.key, seen_key, "the same sentence"), (s.near_key, seen_near, "the same sentence once names, goods and numbers are masked")):
            k = keyf(r.text)
            if k in seen:
                label, where = seen[k]
                r.refuse(f"{kind} as {where}" + ("" if label == r.label else f" with another label ({label}): a label conflict"))
                break
        else:
            seen_key[s.key(r.text)] = (r.label, r.ref)
            seen_near[s.near_key(r.text)] = (r.label, r.ref)
    # 5. near rows
    live = [r for r in rows if r.status != "REFUSE"]
    recs = [{"id": f"p{i}", "text": r.text, "split": f"pool{i}", "source": r.ref, "row": r, "order": i}
            for i, r in enumerate(live)]
    recs += [{"id": f"k{i}", "text": t, "split": "known", "source": w, "label": l} for i, (t, l, w) in enumerate(known)]
    recs += [{"id": f"g{i}", "text": t, "split": "gloss", "source": w, "label": l} for i, (t, l, w) in enumerate(glosses)]
    for a, b, jac in s.near_duplicates(recs, threshold=NEAR_OTHER):
        if "row" not in a and "row" not in b:
            continue
        if "row" in a and "row" in b:
            first, later = (a, b) if a["order"] < b["order"] else (b, a)
            fr, lr = first["row"], later["row"]
            if fr.label == lr.label:
                if jac >= NEAR_SAME:
                    lr.refuse(f"near-duplicate ({jac:.2f}) of {fr.ref} in the pool, same label")
            elif not (fr.kv.get("hn") and fr.kv.get("hn") == lr.kv.get("hn")):
                lr.review(f"near ({jac:.2f}) {fr.ref} with another label ({fr.label}): a minimal pair or a label conflict")
            continue
        pr, other = (a, b) if "row" in a else (b, a)
        r = pr["row"]
        if other["split"] == "gloss":
            r.refuse(f"near ({jac:.2f}) a spec example ({other['source']}): never copy the spec")
        elif other["label"] == r.label:
            if jac >= NEAR_SAME:
                r.refuse(f"near copy ({jac:.2f}) of {other['source']}, same label: nothing new")
        else:
            r.review(f"near ({jac:.2f}) {other['source']} with another label ({other['label']}): a minimal pair or a label conflict")


GATE_LINE = re.compile(r"^additions:(\d+): (.*)$")


def apply_gate_output(text, by_line):
    """Gate lines `additions:N: ...` onto the checked rows: REPORT lines to REVIEW, every other line a refusal. Returns the count of
    lines applied."""
    n = 0
    for line in text.splitlines():
        m = GATE_LINE.match(line.strip())
        if not m:
            continue
        r = by_line.get(int(m.group(1)))
        if r is None:
            continue
        n += 1
        if "REPORT" in m.group(2):
            r.review("leak gate: " + m.group(2))
        else:
            r.refuse("leak gate: " + m.group(2))
    return n


def write_checked(rows, path):
    live = [r for r in rows if r.status != "REFUSE"]
    lines = []
    for i, r in enumerate(live, 1):
        r.checked_line = i
        lines.append("\t".join((r.lang, r.label, r.text, r.source, r.tags)))
    path.write_text("\n".join(lines) + ("\n" if lines else ""), encoding="utf-8")
    return {r.checked_line: r for r in live}


def run_gate(checked, out, sealed, reserve):
    # one gate folder per QC folder, so jobs that check at the same time never share one
    gate_out = ROOT / "build" / f"w5qc-leak-{hashlib.sha256(str(out).encode()).hexdigest()[:12]}"
    cmd = [sys.executable, "-I", str(ROOT / "scripts/hudhud_cycle.py"), "gate", "--leak-only", "--additions", str(checked),
           "--out", str(gate_out)]
    if sealed:
        cmd += ["--sealed", sealed]
    if reserve:
        cmd += ["--reserve", reserve]
    p = subprocess.run(cmd, capture_output=True, text=True, cwd=ROOT)
    (out / "gate-leak-only.txt").write_text(p.stdout + p.stderr, encoding="utf-8")
    return p.returncode, p.stdout


def sha(path):
    return hashlib.sha256(Path(path).read_bytes()).hexdigest()


def apply_rules(rules_file, checked, by_line):
    """The reader's lines `# sha256 <hash>` then `<line><TAB><label or (none)><TAB><ground>`; refused if the hash is not the
    checked file's (a reading of another file would be applied to the wrong rows)."""
    lines = Path(rules_file).read_text(encoding="utf-8").splitlines()
    head = lines[0].split() if lines else []
    if len(head) != 3 or head[:2] != ["#", "sha256"] or head[2] != sha(checked):
        raise SystemExit("w5_qc: the rules reading is not of this pool-checked.tsv (sha256 differs): run --rules again")
    firm = 0
    for line in lines[1:]:
        n, label, ground = line.split("\t")
        r = by_line.get(int(n))
        if r is None:
            continue
        r.rules = (label, ground)
        if ground == "FIRM" and label != r.label:
            firm += 1
            r.review(f"the rules read it on firm ground as {label}")
    return firm


def read_verdicts(path):
    out = {}
    for line in Path(path).read_text(encoding="utf-8").splitlines():
        cols = line.split("\t")
        if len(cols) >= 2 and not line.startswith("#") and cols[1] in ("OK", "WRONG"):
            out[cols[0]] = cols[1]
    return out


def sample(rows):
    """The read list: every REVIEW row, every entry row, and SAMPLE_SHARE of each language's ACCEPT rows (seeded, labels in turn)."""
    pick = {}
    for r in rows:
        if r.status == "REVIEW":
            pick[r.ref] = (r, "review: " + "; ".join(r.reasons))
        elif r.status == "ACCEPT" and r.label in ("entry_gave", "entry_got"):
            pick[r.ref] = (r, "money direction: read in full")
    rnd = random.Random(SEED)
    for lang in LANGS:
        acc = [r for r in rows if r.lang == lang and r.status == "ACCEPT" and r.ref not in pick]
        n = math.ceil(SAMPLE_SHARE * len([r for r in rows if r.lang == lang and r.status == "ACCEPT"]))
        by_label = defaultdict(list)
        for r in acc:
            by_label[r.label].append(r)
        for lst in by_label.values():
            rnd.shuffle(lst)
        order = sorted(by_label)
        rnd.shuffle(order)
        taken = 0
        while taken < n and any(by_label.values()):
            for l in order:
                if by_label[l] and taken < n:
                    r = by_label[l].pop()
                    pick[r.ref] = (r, "sample")
                    taken += 1
    return pick


def cells(rows, tgt, verdicts):
    """Per (lang, label): counts and the cell status of the sample rule."""
    out = {}
    for (lang, label), target in tgt.items():
        cell = [r for r in rows if r.lang == lang and r.label == label and r.status in ("ACCEPT", "REVIEW")]
        read = [r for r in cell if r.ref in verdicts]
        wrong = [r for r in read if verdicts[r.ref] == "WRONG"]
        if not wrong:
            status = "PASS" if read else "OPEN"
        elif len(read) < len(cell):
            status = "ESCALATE"
        else:
            status = "REJECT" if len(wrong) / len(cell) > CELL_WRONG_MAX else "PASS"
        out[(lang, label)] = {"target": target, "rows": cell, "read": len(read), "wrong": len(wrong), "status": status}
    return out


def accepted_rows(rows, cell_info, verdicts):
    out = []
    for r in rows:
        c = cell_info.get((r.lang, r.label))
        if c is None or c["status"] == "REJECT" or verdicts.get(r.ref) == "WRONG":
            continue
        if r.status == "ACCEPT" or (r.status == "REVIEW" and verdicts.get(r.ref) == "OK"):
            out.append(r)
    return out


# ---------------------------------------------------------------------------------------------------------------------------

def run(args):
    out = Path(args.out).resolve()
    out.mkdir(parents=True, exist_ok=True)
    labels = bank_labels()
    tgt = read_targets()
    rows = read_pool(args.pool)
    check_rows(rows, labels, read_known(), read_glosses())
    checked = out / "pool-checked.tsv"
    by_line = write_checked(rows, checked)
    gate_note = "leak gate NOT RUN (--no-leak): the pool may not be merged on this run"
    if not args.no_leak and by_line:
        code, text = run_gate(checked, out, args.sealed, args.reserve)
        applied = apply_gate_output(text, by_line)
        clean = "leak check clean" in text
        gate_note = (f"leak gate exit {code}, {applied} row line(s) applied; "
                     f"{'clean' if clean else 'NOT clean'}; sealed {'checked' if args.sealed else 'NOT CHECKED'}, "
                     f"reserve {'checked' if args.reserve else 'NOT CHECKED'}")
        if code not in (0, 1):
            raise SystemExit(f"w5_qc: the leak gate failed to run (exit {code}); see {out / 'gate-leak-only.txt'}")
    rules_note = "rules-only reader not run"
    rules_file = args.rules_read
    if args.rules:
        rules_file = str(out / "rules-read.tsv")
        p = subprocess.run(["bash", str(RULES_SH), str(checked), rules_file], capture_output=True, text=True, cwd=ROOT)
        if p.returncode != 0:
            raise SystemExit(f"w5_qc: the rules reader failed (exit {p.returncode}): {p.stdout[-400:]} {p.stderr[-400:]}")
    if rules_file:
        firm = apply_rules(rules_file, checked, by_line)
        rules_note = f"rules-only reader applied: {firm} row(s) read on firm ground as another label (REVIEW)"
    verdicts = read_verdicts(args.verdicts) if args.verdicts else {}
    pick = sample(rows)
    cell_info = cells(rows, tgt, verdicts)
    acc = accepted_rows(rows, cell_info, verdicts)
    write_outputs(out, rows, pick, cell_info, acc, verdicts, gate_note, rules_note)
    return 0


def write_outputs(out, rows, pick, cell_info, acc, verdicts, gate_note, rules_note):
    with open(out / "qc-rows.tsv", "w", encoding="utf-8") as f:
        f.write("ref\tlang\tlabel\treg\tform\thn\tstatus\tverdict\trules\treasons\n")
        for r in rows:
            f.write("\t".join((r.ref, r.lang, r.label, r.kv.get("reg", ""), r.kv.get("form", ""), r.kv.get("hn", ""), r.status,
                               verdicts.get(r.ref, ""), "/".join(r.rules) if r.rules else "", " | ".join(r.reasons))) + "\n")
    with open(out / "read-list.tsv", "w", encoding="utf-8") as f:
        f.write("# Fill a verdicts file: <ref><TAB>OK|WRONG[<TAB>note]; then run again with --verdicts.\n")
        f.write("ref\tlang\tlabel\treg\twhy\tsentence\n")
        for ref, (r, why) in sorted(pick.items(), key=lambda kv: (kv[1][0].lang, kv[1][0].label, kv[0])):
            f.write("\t".join((ref, r.lang, r.label, r.kv.get("reg", ""), why, r.text)) + "\n")
    with open(out / "cells.tsv", "w", encoding="utf-8") as f:
        f.write("lang\tlabel\ttarget\tusable\tshort\t" + "\t".join(f"reg_{k}" for k in REGISTERS) +
                "\tq\tc\ts\thn\tread\twrong\tstatus\n")
        for (lang, label), c in cell_info.items():
            rs = c["rows"]
            reg = Counter(r.kv.get("reg") for r in rs)
            form = Counter(r.kv.get("form") for r in rs)
            hn = sum(1 for r in rs if r.kv.get("hn"))
            f.write("\t".join(map(str, [lang, label, c["target"], len(rs), max(0, c["target"] - len(rs))] +
                                  [reg[k] for k in REGISTERS] + [form["q"], form["c"], form["s"], hn, c["read"], c["wrong"],
                                                                 c["status"]])) + "\n")
    with open(out / "pool-accepted.tsv", "w", encoding="utf-8") as f:
        for r in acc:
            f.write("\t".join((r.lang, r.label, r.text, r.source, r.tags)) + "\n")
    status = Counter(r.status for r in rows)
    reasons = Counter(re.sub(r"\d+(\.\d+)?|\S+\.tsv:\d+|\([^)]*\)", "#", r.reasons[0]).strip() for r in rows if r.reasons)
    lines = ["# W5 pool QC", "", f"rows read {len(rows)}: " + ", ".join(f"{k} {v}" for k, v in sorted(status.items())),
             f"usable after verdicts: {len(acc)}", gate_note, rules_note, "",
             "| lang | target | usable | refused | review | read | cells OPEN/PASS/ESCALATE/REJECT | cells short |", "|---|---|---|---|---|---|---|---|"]
    for lang in LANGS:
        cs = [c for (l, _), c in cell_info.items() if l == lang]
        st = Counter(c["status"] for c in cs)
        lines.append(f"| {lang} | {sum(c['target'] for c in cs)} | {sum(1 for r in acc if r.lang == lang)} | "
                     f"{sum(1 for r in rows if r.lang == lang and r.status == 'REFUSE')} | "
                     f"{sum(1 for r in rows if r.lang == lang and r.status == 'REVIEW')} | {sum(c['read'] for c in cs)} | "
                     f"{st['OPEN']}/{st['PASS']}/{st['ESCALATE']}/{st['REJECT']} | {sum(1 for c in cs if len(c['rows']) < c['target'])} |")
    reg = Counter(r.kv.get("reg") for r in acc)
    lines += ["", "Registers of the usable rows: " + ", ".join(f"{k} {reg[k]} ({100 * reg[k] / max(1, len(acc)):.0f} %, target "
                                                               f"{100 * v:.0f} %)" for k, v in REGISTERS.items()),
              "", "First reasons (numbers and refs masked):"] + [f"- {n} x {k}" for k, n in reasons.most_common(25)]
    (out / "summary.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("\n".join(lines[:6]))


def main(argv):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--pool", action="append", default=[])
    ap.add_argument("--out", default=str(ROOT / "build/w5qc"))
    ap.add_argument("--sealed")
    ap.add_argument("--reserve")
    ap.add_argument("--no-leak", action="store_true")
    ap.add_argument("--rules", action="store_true")
    ap.add_argument("--rules-read")
    ap.add_argument("--verdicts")
    ap.add_argument("--write-targets", action="store_true")
    ap.add_argument("--check-targets", action="store_true")
    a = ap.parse_args(argv)
    if a.write_targets:
        TARGETS.write_text(targets_text(bank_labels()), encoding="utf-8")
        print(f"wrote {TARGETS.relative_to(ROOT)}")
        return 0
    if a.check_targets:
        ok = TARGETS.exists() and TARGETS.read_text(encoding="utf-8") == targets_text(bank_labels())
        print("targets OK" if ok else "targets differ from the rule: run --write-targets")
        return 0 if ok else 1
    if not a.pool:
        print("w5_qc: --pool FILE (one or more)")
        return 2
    return run(a)


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
