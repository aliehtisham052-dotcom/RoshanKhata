"""Shared code of the laptop bake-off pack (master plan v2, track C). Python standard library only.

One prediction file per contender (tab separated, UTF-8, one header row):

    id  predicted_meaning  slots  action  confidence  [latency_ms  valid  note]

  predicted_meaning  a label of docs/hudhud-label-map.tsv, or '-' (nothing fits)
  slots              role:mention joined by ';' (party, item, amount, date: the mention EXACTLY as written in the sentence;
                     side:OUT / side:IN / side:NONE), or '-'
  action             ANSWER, CLARIFY (ask with taps) or UNSUPPORTED (refuse and say what it can do)
  confidence         0..1 (the contender's own score; informational, the action is what counts)
  latency_ms         time for this sentence (the model call only), empty if unknown
  valid              1 if the contender's raw output was well formed, 0 if it had to be replaced by a safe fallback
  note               short code (never a sentence)

Every contender also writes <out>.meta.json (model file, size measured from disk, licence line, peak RAM, load time, versions).
"""
import json
import math
import os
import re
import sys
import unicodedata
from pathlib import Path


PACK = Path(__file__).resolve().parent
ROOT = PACK.parents[2]
EXAM_DIR = ROOT / "scripts" / "experiments" / "v2_exam"
LABEL_MAP = ROOT / "docs" / "hudhud-label-map.tsv"
BANK = ROOT / "shared" / "src" / "jvmSharedTest" / "resources" / "hudhud" / "bank.tsv"
DEV_PAIRS = EXAM_DIR / "direction_pairs_dev.tsv"
if str(EXAM_DIR) not in sys.path:
    sys.path.insert(0, str(EXAM_DIR))
import number_words as NW      # the number-word reader lives with the exam spec (v2_exam), shared by the validator and the scorer

ACTIONS = ("ANSWER", "CLARIFY", "UNSUPPORTED")
SLOT_ROLES = ("party", "item", "amount", "date")
SIDES = ("OUT", "IN", "NONE")
SUITES = ("OWNER160", "PARAPHRASE100", "DIRECTION40", "AMBIG40", "OOS40")
PRED_COLUMNS = ["id", "predicted_meaning", "slots", "action", "confidence", "latency_ms", "valid", "note"]
NONE_MEANING = "-"

# Which way money moves, from the shop's side, for the meanings that carry one (bakeoff_run.py SIDE, docs/bakeoff-14dec2026.md).
# OUT = money leaves the shop, IN = money comes to the shop. to_get / not_paid / who_owes_most are money OWED TO the shop (IN),
# to_give is money the shop OWES (OUT). Any other meaning has no side.
MEANING_SIDE = {"entry_gave": "OUT", "entry_got": "IN", "collected": "IN", "to_get": "IN", "who_owes_most": "IN",
                "who_owes_least": "IN", "not_paid": "IN", "to_give": "OUT"}
OPPOSITE = {"IN": "OUT", "OUT": "IN"}


# ------------------------------------------------------------------------------------------------------------ files
def read_tsv(path, required=()):
    """[dict] of a tab separated file: first non-comment line is the header; blank lines and lines starting with # are skipped."""
    lines = [l.split("\t") for l in Path(path).read_text(encoding="utf-8").splitlines() if l.strip() and not l.startswith("#")]
    if not lines:
        return []
    head = [h.strip() for h in lines[0]]
    missing = [c for c in required if c not in head]
    if missing:
        raise ValueError(f"{Path(path).name}: missing columns {missing}")
    return [dict(zip(head, l + [""] * (len(head) - len(l)))) for l in lines[1:]]


def write_tsv(path, columns, rows):
    Path(path).parent.mkdir(parents=True, exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="") as f:
        f.write("\t".join(columns) + "\n")
        for r in rows:
            f.write("\t".join(_cell(r.get(c, "")) for c in columns) + "\n")


def _cell(v):
    return str(v).replace("\t", " ").replace("\r", " ").replace("\n", " ")


def sha256_file(path):
    import hashlib
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def file_size(path):
    """Size in bytes, measured from the file on disk (never taken from a web page)."""
    return Path(path).stat().st_size


def load_config(path=None):
    """config.json of the pack, overlaid by config.local.json next to it (or the file named by `path`, which then replaces both)."""
    if path:
        return json.loads(Path(path).read_text(encoding="utf-8"))
    cfg = json.loads((PACK / "config.json").read_text(encoding="utf-8"))
    local = PACK / "config.local.json"
    if local.exists():
        _merge(cfg, json.loads(local.read_text(encoding="utf-8")))
    return cfg


def _merge(base, over):
    for k, v in over.items():
        if isinstance(v, dict) and isinstance(base.get(k), dict):
            _merge(base[k], v)
        else:
            base[k] = v


# ------------------------------------------------------------------------------------------------------------ labels
def load_labels(path=LABEL_MAP):
    """[(label, task text)] of the existing meanings (docs/hudhud-label-map.tsv). No new meaning is ever added by the pack."""
    out = []
    for r in read_tsv(path, required=("label", "task")):
        out.append((r["label"], r["task"]))
    return out


def label_names(path=LABEL_MAP):
    return [l for l, _ in load_labels(path)]


# ------------------------------------------------------------------------------------------------------------ text
def nfc(s):
    return unicodedata.normalize("NFC", s)


_DIGIT_MAP = {c: str(i) for i, c in enumerate("٠١٢٣٤٥٦٧٨٩")}
_DIGIT_MAP.update({c: str(i) for i, c in enumerate("۰۱۲۳۴۵۶۷۸۹")})
_DIGIT_MAP.update({c: str(i) for i, c in enumerate("०१२३४५६७८९")})


def ascii_digits(s):
    return "".join(_DIGIT_MAP.get(c, c) for c in s)


def fold(s):
    """For comparing a mention with its sentence: NFC, case folded, spaces collapsed."""
    return " ".join(nfc(s).casefold().split())


VALUE_ROLES = ("amount", "date")      # derived by value (docs/v2-exam-spec.md section 3, BC-1453); names and items stay exact spans


def mention_in_text(mention, text, role=None):
    """True if the mention is written in the sentence (exactly, up to case, spaces, Unicode form and digit script).
    For role amount / date a number is compared by VALUE: 5000 is mentioned by 'paanch hazar', '5,000' and '5k', but 6000 is not."""
    m, t = fold(mention), fold(text)
    if not m:
        return False
    if m in t or ascii_digits(m) in ascii_digits(t):
        return True
    return role in VALUE_ROLES and NW.same_value_in_text(mention, text)


def mention_key(role, mention):
    """What two mentions of one role are compared by: the number for amount / date when the mention is one, else the folded span."""
    if role in VALUE_ROLES:
        v = NW.parse_amount(mention)
        if v is not None:
            return ("value", v)
    return fold(mention)


# ------------------------------------------------------------------------------------------------------------ slots
def parse_slots(s):
    """'party:Kamran;amount:500;side:IN' -> [('party','Kamran'), ('amount','500'), ('side','IN')]; '-' or '' -> []."""
    s = (s or "").strip()
    if s in ("", "-"):
        return []
    out = []
    for part in s.split(";"):
        part = part.strip()
        if not part:
            continue
        role, _, val = part.partition(":")
        out.append((role.strip(), val.strip()))
    return out


def format_slots(slots):
    parts = [f"{r}:{v}" for r, v in slots if r and v != ""]
    return ";".join(parts) if parts else "-"


def slot_side(slots):
    for r, v in slots:
        if r == "side" and v in SIDES:
            return v
    return None


def side_of(meaning, slots):
    """The money side a prediction (or an expectation) stands on: the side slot if given, else the meaning's own side, else None."""
    return slot_side(slots) or MEANING_SIDE.get(meaning)


# ------------------------------------------------------------------------------------------------------------ cases
CASE_REQUIRED = ("id", "text", "expected_meaning", "expected_slots", "expected_action", "suite")


def load_cases(paths):
    """Cases of one or more exam files (docs/v2-exam-spec.md section 3). Ids must be unique over all files."""
    cases, seen = [], set()
    for p in paths:
        for r in read_tsv(p, required=CASE_REQUIRED):
            if r["id"] in seen:
                raise ValueError(f"id {r['id']!r} used twice (files {paths})")
            seen.add(r["id"])
            r["_slots"] = parse_slots(r["expected_slots"])
            cases.append(r)
    return cases


# ------------------------------------------------------------------------------------------------------------ predictions
def make_prediction(case_id, meaning=NONE_MEANING, slots=(), action="UNSUPPORTED", confidence=0.0, latency_ms="", valid=1, note=""):
    return {"id": case_id, "predicted_meaning": meaning, "slots": format_slots(slots) if not isinstance(slots, str) else slots,
            "action": action, "confidence": f"{float(confidence):.4f}", "latency_ms": "" if latency_ms == "" else f"{float(latency_ms):.3f}",
            "valid": int(valid), "note": note}


def write_predictions(path, preds):
    write_tsv(path, PRED_COLUMNS, preds)


def read_predictions(path):
    rows = read_tsv(path, required=("id", "predicted_meaning", "slots", "action", "confidence"))
    out = {}
    for r in rows:
        if r["id"] in out:
            raise ValueError(f"prediction id {r['id']!r} twice in {path}")
        r["_slots"] = parse_slots(r["slots"])
        out[r["id"]] = r
    return out


def write_meta(pred_path, meta):
    Path(str(pred_path) + ".meta.json").write_text(json.dumps(meta, indent=2, ensure_ascii=False, sort_keys=True), encoding="utf-8")


def read_meta(pred_path):
    p = Path(str(pred_path) + ".meta.json")
    return json.loads(p.read_text(encoding="utf-8")) if p.exists() else {}


# ------------------------------------------------------------------------------------------------------------ numbers
def percentile(values, p):
    """Nearest-rank percentile (p in 0..100) of a list of numbers; None for an empty list."""
    v = sorted(x for x in values if x is not None)
    if not v:
        return None
    k = max(1, math.ceil(p / 100.0 * len(v)))
    return v[k - 1]


def rule_of_three(n):
    """One-sided 95% upper bound on the error rate after 0 errors in n cases."""
    return 3.0 / n if n > 0 else None


def peak_ram_bytes(pid=None):
    """Peak resident memory of this process (pid None) or of the process `pid`, in bytes; None if this machine cannot say.
    Linux/macOS: ru_maxrss or /proc; Windows: PeakWorkingSetSize through ctypes. Only the Unix part is tested off the laptop."""
    try:
        if os.name == "nt":
            import ctypes
            from ctypes import wintypes

            class PMC(ctypes.Structure):
                _fields_ = [("cb", wintypes.DWORD), ("PageFaultCount", wintypes.DWORD), ("PeakWorkingSetSize", ctypes.c_size_t),
                            ("WorkingSetSize", ctypes.c_size_t), ("QuotaPeakPagedPoolUsage", ctypes.c_size_t),
                            ("QuotaPagedPoolUsage", ctypes.c_size_t), ("QuotaPeakNonPagedPoolUsage", ctypes.c_size_t),
                            ("QuotaNonPagedPoolUsage", ctypes.c_size_t), ("PagefileUsage", ctypes.c_size_t),
                            ("PeakPagefileUsage", ctypes.c_size_t)]
            k32, psapi = ctypes.windll.kernel32, ctypes.windll.psapi
            k32.GetCurrentProcess.restype = wintypes.HANDLE
            k32.OpenProcess.restype = wintypes.HANDLE
            h = k32.GetCurrentProcess() if pid is None else k32.OpenProcess(0x1000 | 0x0010, False, int(pid))
            if not h:
                return None
            c = PMC()
            c.cb = ctypes.sizeof(PMC)
            psapi.GetProcessMemoryInfo.argtypes = [wintypes.HANDLE, ctypes.POINTER(PMC), wintypes.DWORD]
            ok = psapi.GetProcessMemoryInfo(h, ctypes.byref(c), c.cb)
            if pid is not None:
                k32.CloseHandle(h)
            return int(c.PeakWorkingSetSize) if ok else None
        if pid is not None:
            for line in Path(f"/proc/{int(pid)}/status").read_text().splitlines():
                if line.startswith("VmHWM:"):
                    return int(line.split()[1]) * 1024
            return None
        import resource
        peak = resource.getrusage(resource.RUSAGE_SELF).ru_maxrss
        return int(peak) * (1 if sys.platform == "darwin" else 1024)
    except Exception:
        return None


def licence_line(model_dir):
    """The licence of a model, read from the model's OWN folder (LICENSE file or the `license:` line of README.md front matter).
    Returns a short string or 'not found in <dir>'. The pack never takes a licence from memory."""
    d = Path(model_dir)
    if d.is_file():
        d = d.parent
    readme = d / "README.md"
    if readme.exists():
        txt = readme.read_text(encoding="utf-8", errors="replace")
        m = re.search(r"^license:\s*(.+)$", txt, re.M)
        if m:
            return "README.md front matter: license: " + m.group(1).strip()
    for name in ("LICENSE", "LICENSE.txt", "LICENSE.md", "license"):
        f = d / name
        if f.exists():
            first = next((l.strip() for l in f.read_text(encoding="utf-8", errors="replace").splitlines() if l.strip()), "")
            return f"{name}: {first[:80]}"
    return f"not found in {d}"


# ------------------------------------------------------------------------------------------------------------ imports of Track B
def import_exam_tool(name):
    """Import scripts/experiments/v2_exam/<name>.py (leakcheck, validate_exam_cases) without installing anything."""
    import importlib
    if str(EXAM_DIR) not in sys.path:
        sys.path.insert(0, str(EXAM_DIR))
    return importlib.import_module(name)
