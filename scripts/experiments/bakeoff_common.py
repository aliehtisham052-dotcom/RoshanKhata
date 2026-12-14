"""Shared data code for the 14 Dec 2026 compact-model bake-off (MEASURE ONLY; nothing here ships, no other file is edited).

Reproduces, outside Kotlin, how the sense reads a sentence:
  * VoiceQuestion.normalise            shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/VoiceQuestion.kt:343-351
    (MARKS 323, PUNCT 326, SPACES 327)
  * HudhudSense.placeholders           HudhudSense.kt:~330 ("{NAME}" -> " qqname ", "{ITEM}" -> " qqitem ")
  * HudhudSense.features               HudhudSense.kt:~345 (digit-only word -> "qqnum")
  * bank rows = `label<TAB>sentence`   HudhudSense.trainEnsemble (reads bank.tsv, HudhudModelTest.bank())
Owner sets name real people/goods of the tests' books (HudhudBaseline.kt:20-23); here they are swapped for qqname/qqitem the way
HudhudSense.rank swaps the book's own names (HudhudSense.kt rank, `swapped`).
"""
import hashlib
import re
import unicodedata
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "shared/src/jvmSharedTest/resources/hudhud"
NAME, ITEM, NUM = "qqname", "qqitem", "qqnum"

_MARKS = re.compile("[ً-ٰٟۖ-ۭـ̀-ͯ]")
# Java \p{Punct} = ASCII punctuation; plus the Arabic/Urdu/Devanagari marks the Kotlin list adds.
_PUNCT = re.compile("[" + re.escape("!\"#$%&'()*+,-./:;<=>?@[\\]^_`{|}~") + "،؟۔!?।॥؛]")
_SPACES = re.compile(r"[ \t\n\x0b\f\r]+")  # Java \s


def normalise(s: str) -> str:
    s = unicodedata.normalize("NFD", s)
    s = _MARKS.sub("", s).replace("‌", " ").replace("‍", " ")
    s = s.replace("য়", "য়").replace("ড়", "ড়").replace("ঢ়", "ঢ়")
    s = s.lower()
    for a, b in (("ي", "ی"), ("ى", "ی"), ("ك", "ک"), ("ه", "ہ"), ("ة", "ہ"), ("ە", "ہ")):
        s = s.replace(a, b)
    s = s.replace("़", "").replace("ँ", "ं")
    s = _PUNCT.sub(" ", s)
    return _SPACES.sub(" ", s).strip()


def prepare(text: str) -> str:
    """The text the sense turns into features: placeholders, normalise, digit-only words -> qqnum. Words joined by one space."""
    text = text.replace("{NAME}", " %s " % NAME).replace("{ITEM}", " %s " % ITEM)
    words = [w for w in normalise(text).split(" ") if w]
    return " ".join(NUM if w.isdigit() else w for w in words)


# The tests' books (HudhudBaseline.kt:20-23): owner sets name these people and goods in Latin script.
_PEOPLE = [["ali", "raza"], ["bashir", "ahmad"], ["tariq", "butt"], ["naeem", "khan"], ["saleem", "bhai"], ["kamran", "traders"]]
_GOODS = ["urea", "dap", "sugar", "paracetamol", "atta", "ghee"]


def swap_book_names(prepared: str) -> str:
    """Owner sets: the book's own names/goods -> qqname/qqitem (a name is its first word plus the surname words that follow it)."""
    ws, out, i = prepared.split(" "), [], 0
    firsts = {p[0]: p for p in _PEOPLE}
    while i < len(ws):
        w = ws[i]
        if w in firsts:
            i += 1
            for sur in firsts[w][1:]:
                if i < len(ws) and ws[i] == sur:
                    i += 1
            out.append(NAME)
        elif w in _GOODS:
            out.append(ITEM)
            i += 1
        else:
            out.append(w)
            i += 1
    return " ".join(out)


def sha256(p) -> str:
    return hashlib.sha256(Path(p).read_bytes()).hexdigest()


def _lines(p):
    return [l.rstrip("\n") for l in Path(p).read_text(encoding="utf8").split("\n") if l.strip() and not l.startswith("#")]


def load_bank():
    """[(label, prepared text)] exactly as HudhudSense.trainEnsemble reads bank.tsv (first tab splits label from sentence)."""
    out = []
    for l in Path(RES / "bank.tsv").read_text(encoding="utf8").split("\n"):
        if not l.strip():
            continue
        t = l.find("\t")
        if t <= 0:
            continue
        lab, txt = l[:t].strip(), l[t + 1:].strip()
        if lab and txt:
            out.append((lab, prepare(txt)))
    return out


def load_heldout():
    """[(lang, label, prepared text)]; HudhudBaseline.kt heldRows (lang, label, text). {NAME}/{ITEM} become the placeholders."""
    out = []
    for l in _lines(RES / "heldout.tsv"):
        lang, lab, txt = l.split("\t", 2)
        out.append((lang, lab, prepare(txt)))
    return out


def load_owner(name):
    """[(id, prepared text with the book's names swapped, [accepted reading prefixes])]; HudhudBaseline.kt ownerRows (ok = last column)."""
    out = []
    for l in _lines(RES / (name + ".tsv")):
        r = l.split("\t")
        out.append((r[0], swap_book_names(prepare(r[1])), r[-1].split("|")))
    return out


def load_label_reading():
    """label -> the reading Hudhud.askFor makes of it (docs/hudhud-label-map.tsv, column `reading`, read by header name)."""
    rows = _lines(ROOT / "docs/hudhud-label-map.tsv")
    head = rows[0].split("\t")
    ri = head.index("reading")
    return {r.split("\t")[0]: r.split("\t")[ri] for r in rows[1:]}
