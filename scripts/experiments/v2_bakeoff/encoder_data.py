"""Data side of contender 3 (the small encoder): what it may train on, its labels, its char n-gram hashing, the decision rule that turns
its four heads into ANSWER / CLARIFY / UNSUPPORTED, and the DEV-only calibration. Standard library only (tests run without torch).

THE ENCODER IS A CLOSED-SET CLASSIFIER of the existing meanings of docs/hudhud-label-map.tsv. It is not a general assistant and is not
fine-tuned on any AI-written answers (Anthropic Support ruling, 2 Dec 2026: a classifier of the existing meanings fed Claude-written text is
allowed; fine-tuning an open model as a general business assistant on Claude-written outputs is not). Training text is ONLY:
  1. the existing bank (shared/src/jvmSharedTest/resources/hudhud/bank.tsv, 13,374 rows, provenance in docs/bank-provenance.tsv),
  2. sentences the owner wrote himself, in a PRIVATE folder this pack reads at run time (never copied into the repo),
  3. code-made direction rows of Track B, only if config allows; the rule is the DATA-USE RULE header of direction_pairs_dev.tsv
     (BC-1452) and load_code_made reads exactly its flag: split DEV_ONLY and review_status REVIEWED (never REGRESSION_ONLY).
"""
import itertools
import json
import random
import re
import zlib
from pathlib import Path

from v2b_common import (BANK, DEV_PAIRS, EXAM_DIR, MEANING_SIDE, OPPOSITE, import_exam_tool, label_names, read_tsv)

DIRECTIONS = ("OUT", "IN", "NONE", "OPEN")
POLARITY = ("POS", "NEG")
ACTION_HEAD = ("ANSWER", "CLARIFY", "UNSUPPORTED")
NONE_CLASS = "none"
IGNORE = -100
MONEY_DRAFTS = ("entry_gave", "entry_got")
# the weak, code-made negation lexicon (a rule, not an AI label): used only to label polarity of bank rows
_NEG = re.compile(r"(?<!\w)(nahi|nahin|nehi|nai|mat|na|no|not|never|نہیں|نہ|نا|مت|नहीं|नही|मत|না|নেই|ليس|لا)(?!\w)", re.I)

BANNER = """
==========================================================================================
  RE-CHECK BEFORE TRAINING (master plan v2 section 5; Anthropic Support ruling, 2 Dec 2026)
  This encoder is a CLOSED-SET CLASSIFIER of the ~65 existing meanings. It is allowed to learn from the
  existing bank, from sentences YOU wrote, and from reviewed code-made rows. It must NOT be trained as a
  general business assistant, and must NOT get any text written by Claude or another AI service beyond the
  existing bank. Check that your private folder holds only your own sentences.
==========================================================================================
"""

_NAMES_FALLBACK = [("Kamran", "کامران", "कामरान"), ("Hina", "حنا", "हिना"), ("Zubair", "زبیر", "ज़ुबैर")]
_ITEMS = {"roman": ["Urea", "DAP", "Sugar", "Atta", "Ghee", "Rice"], "urdu": ["یوریا", "چینی", "آٹا", "گھی"],
          "deva": ["यूरिया", "चीनी", "आटा", "घी"]}


def script_of(text):
    for ch in text:
        o = ord(ch)
        if 0x0900 <= o <= 0x097F:
            return "deva"
        if 0x0600 <= o <= 0x06FF or 0x0750 <= o <= 0x077F:
            return "urdu"
    return "roman"


def _name_pools():
    try:
        g = import_exam_tool("gen_direction_pairs")
        trio = [t for t in g.NAMES]
    except Exception:
        trio = _NAMES_FALLBACK
    return {"roman": [t[0] for t in trio], "urdu": [t[1] for t in trio], "deva": [t[2] for t in trio]}


def fill_placeholders(text, rng, pools=None):
    """{NAME} / {ITEM} of the bank -> invented names and goods in the sentence's own script (deterministic with the rng)."""
    if "{" not in text:
        return text
    pools = pools or _name_pools()
    sc = script_of(text)
    return re.sub(r"\{NAME\}", lambda m: rng.choice(pools[sc]), re.sub(r"\{ITEM\}", lambda m: rng.choice(_ITEMS[sc]), text))


def lexical_polarity(text):
    return "NEG" if _NEG.search(text) else "POS"


def derive_for_bank(label, text):
    """Labels for the other heads of a bank row, by code: direction from the meaning's own side (masked where the meaning does not fix
    it: party_balance and party_details may carry a side), polarity by the lexicon, action ANSWER (bank rows are all in-scope readings)."""
    if label in MEANING_SIDE:
        d = MEANING_SIDE[label]
    elif label in ("party_balance", "party_details"):
        d = None
    else:
        d = "NONE"
    return {"meaning": label, "direction": d, "polarity": lexical_polarity(text), "action": "ANSWER"}


# ------------------------------------------------------------------------------------------------------------ sources
def load_bank_examples(seed=313, path=BANK):
    rng = random.Random(seed)
    pools = _name_pools()
    out = []
    for line in Path(path).read_text(encoding="utf-8").split("\n"):
        t = line.find("\t")
        if t <= 0:
            continue
        label, text = line[:t].strip(), line[t + 1:].strip()
        if label and text:
            text = fill_placeholders(text, rng, pools)
            out.append(dict(text=text, source="bank", construction="", **derive_for_bank(label, text)))
    return out


def load_private_examples(folder, labels):
    """Owner-written sentences: every *.tsv of `folder`, columns by name: text, meaning ('-' = no meaning fits), optional direction
    (OUT/IN/NONE/OPEN), polarity (POS/NEG), action (ANSWER/CLARIFY/UNSUPPORTED), construction. Returns (examples, problems); a problem is
    (file, line number, reason): never a sentence."""
    out, problems = [], []
    if not folder:
        return out, problems
    known = set(labels)
    for f in sorted(Path(folder).glob("*.tsv")):
        for n, r in enumerate(read_tsv(f, required=("text", "meaning")), 2):
            m = r["meaning"].strip()
            if not r["text"].strip():
                problems.append((f.name, n, "empty text"))
                continue
            if m != "-" and m not in known:
                problems.append((f.name, n, "meaning is not in the label map (no new meaning is allowed)"))
                continue
            d = r.get("direction", "").strip() or None
            if d is not None and d not in DIRECTIONS:
                problems.append((f.name, n, "direction must be OUT, IN, NONE or OPEN"))
                continue
            p = r.get("polarity", "").strip() or lexical_polarity(r["text"])
            a = r.get("action", "").strip() or ("ANSWER" if m != "-" else "CLARIFY")
            if p not in POLARITY or a not in ACTION_HEAD:
                problems.append((f.name, n, "polarity or action value not allowed"))
                continue
            out.append({"text": r["text"].strip(), "meaning": NONE_CLASS if m == "-" else m, "direction": d or (MEANING_SIDE.get(m)),
                        "polarity": p, "action": a, "source": "owner", "construction": r.get("construction", "").strip()})
    return out, problems


def load_code_made(allowed_status, path=DEV_PAIRS):
    """Track B's code-made rows that MAY be trained on: split DEV_ONLY and review_status in allowed_status. REGRESSION_ONLY never.
    Returns (trainable rows, count of rows in the file, count of REGRESSION_ONLY rows)."""
    rows = read_tsv(path, required=("text", "split", "review_status", "label_hint", "action_hint", "direction", "polarity"))
    out = []
    for r in rows:
        if r["split"] != "DEV_ONLY" or r["review_status"] not in allowed_status:
            continue
        m = r["label_hint"]
        d = {"UNRESOLVED": "OPEN"}.get(r["direction"], r["direction"])
        out.append({"text": r["text"], "meaning": NONE_CLASS if m == "-" else m, "direction": d if d in DIRECTIONS else None,
                    "polarity": r["polarity"] if r["polarity"] in POLARITY else None, "action": r["action_hint"] if r["action_hint"] in ACTION_HEAD else "ANSWER",
                    "source": "code_made", "construction": r.get("construction", "")})
    return out, len(rows), sum(1 for r in rows if r["split"] == "REGRESSION_ONLY")


def code_made_for_dev(trained_texts, path=DEV_PAIRS):
    """DEV items from the dev pairs for calibration: DEV_ONLY rows that were NOT trained on (REGRESSION_ONLY are never read here).
    Gold: meaning = label_hint, action = action_hint, side = the row's direction (OUT/IN), like the exam spec's expected fields."""
    out = []
    for r in read_tsv(path, required=("text", "split", "label_hint", "action_hint", "direction")):
        if r["split"] != "DEV_ONLY" or r["text"] in trained_texts:
            continue
        side = r["direction"] if r["direction"] in OPPOSITE else None
        out.append({"text": r["text"], "meaning": r["label_hint"], "action": r["action_hint"], "side": side, "source": "code_made_dev"})
    return out


# ------------------------------------------------------------------------------------------------------------ filters
def drop_holdout(examples, constructions):
    """Whole constructions held out of training: drop every example whose construction is listed."""
    held = {c for c in constructions if c}
    kept = [e for e in examples if e.get("construction", "") not in held]
    return kept, len(examples) - len(kept)


def sealed_only_constructions(cases):
    """Constructions that appear only in SEALED exam cases (they must not appear in training either)."""
    dev = {c["construction"] for c in cases if c.get("split") == "DEV"}
    sealed = {c["construction"] for c in cases if c.get("split") == "SEALED"}
    return sorted(c for c in sealed - dev if c and c != "-")


def drop_exam_overlap(examples, exam_texts, near=0.80):
    """Remove training examples that equal or nearly equal an exam sentence (leakcheck levels exact, normalised, near). Returns (kept,
    dropped count per source). Texts are never printed."""
    if not exam_texts:
        return examples, {}
    lk = import_exam_tool("leakcheck")
    ref = lk.Reference("exam", [("exam", t) for t in exam_texts])
    dropped = {}
    kept = []
    for i, (origin, text, hits) in enumerate(lk.check([(str(i), e["text"]) for i, e in enumerate(examples)], [ref], near)):
        if any(level in ("exact", "normalised", "near") for _, level, _, _ in hits):
            dropped[examples[i]["source"]] = dropped.get(examples[i]["source"], 0) + 1
        else:
            kept.append(examples[i])
    return kept, dropped


def split_validation(examples, fraction, seed):
    rng = random.Random(seed)
    idx = list(range(len(examples)))
    rng.shuffle(idx)
    k = int(len(idx) * fraction)
    val = {i for i in idx[:k]}
    return [e for i, e in enumerate(examples) if i not in val], [e for i, e in enumerate(examples) if i in val]


# ------------------------------------------------------------------------------------------------------------ char n-grams
def char_ngram_ids(text, buckets, nmin=2, nmax=5):
    """Hashed character n-gram ids of the sentence (crc32 of the n-gram, mod buckets): the same on every machine and run."""
    t = " " + " ".join(text.casefold().split()) + " "
    ids = []
    for n in range(nmin, nmax + 1):
        for i in range(len(t) - n + 1):
            ids.append(zlib.crc32(t[i:i + n].encode("utf-8")) % buckets)
    return ids or [0]


# ------------------------------------------------------------------------------------------------------------ decision rule
DEFAULT_THRESHOLDS = {"refuse": 0.30, "answer": 0.60, "margin": 0.15, "dir": 0.70, "action": 0.70}


def decide(probs, labels, thr, action_active):
    """probs: dict of lists: meaning (len(labels)+1, last = none), direction (4), polarity (2), action (3).
    Returns (meaning, action, side, confidence). Pure function: the same input always gives the same output."""
    names = list(labels) + [NONE_CLASS]
    pm = probs["meaning"]
    top = probs.get("_top")                       # the two best classes, worked out once per sentence (calibration calls this thousands of times)
    if top is None:
        order = sorted(range(len(pm)), key=lambda i: -pm[i])
        top = probs["_top"] = (order[0], order[1])
    i1, i2 = top
    p1, margin, name = pm[i1], pm[i1] - pm[i2], names[i1]
    pa = probs["action"]
    pd, pp = probs["direction"], probs["polarity"]
    d_i = max(range(len(pd)), key=lambda i: pd[i])
    d_name, d_p = DIRECTIONS[d_i], pd[d_i]
    if name == NONE_CLASS:
        act = "UNSUPPORTED"
        if action_active:
            act = "CLARIFY" if pa[1] >= pa[2] else "UNSUPPORTED"
        return "-", act, "NONE", p1
    if p1 < thr["refuse"]:
        return "-", "UNSUPPORTED", "NONE", p1
    if p1 < thr["answer"] or margin < thr["margin"]:
        return "-", "CLARIFY", "NONE", p1
    if name in MONEY_DRAFTS:
        if pp[1] > 0.5 or d_name != MEANING_SIDE[name] or d_p < thr["dir"]:
            return "-", "CLARIFY", "NONE", p1
    if action_active:
        if pa[1] >= thr["action"]:
            return "-", "CLARIFY", "NONE", p1
        if pa[2] >= thr["action"]:
            return "-", "UNSUPPORTED", "NONE", p1
    side = MEANING_SIDE.get(name) or (d_name if d_name in OPPOSITE and d_p >= thr["dir"] else "NONE")
    return name, "ANSWER", side, p1


def _dev_outcome(gold, got):
    meaning, action, side, _ = got
    right = (action == "ANSWER" and meaning == gold["meaning"]) if gold["action"] == "ANSWER" else action == gold["action"]
    gside = gold.get("side") or MEANING_SIDE.get(gold["meaning"])
    wrong_dir = action == "ANSWER" and gside in OPPOSITE and OPPOSITE[gside] in {side, MEANING_SIDE.get(meaning)}
    return right, wrong_dir, action == "ANSWER" and not right


GRID = {"refuse": (0.05, 0.1, 0.2, 0.3, 0.4, 0.5, 0.6), "answer": (0.95, 0.9, 0.8, 0.7, 0.6, 0.5, 0.4, 0.3),
        "margin": (0.3, 0.2, 0.1, 0.05, 0.0), "dir": (0.9, 0.8, 0.7, 0.6, 0.5), "action": (0.9, 0.7, 0.5)}


def calibrate(dev, labels, action_active, grid=GRID):
    """dev: [(probs, gold)] with gold = {meaning, action, side}. DEV rows ONLY (never the sealed exam). Returns (thresholds, stats).
    Objective: right answers, minus 1000 per wrong money direction, minus 5 per false-confident answer. Ties keep the first (safest) setting."""
    best, best_score, best_stats = dict(DEFAULT_THRESHOLDS), None, None
    keys = list(grid)
    for combo in itertools.product(*(grid[k] for k in keys)):
        thr = dict(zip(keys, combo))
        right = wd = fc = 0
        for probs, gold in dev:
            r, w, f = _dev_outcome(gold, decide(probs, labels, thr, action_active))
            right += r
            wd += w
            fc += f
        s = right - 1000 * wd - 5 * fc
        if best_score is None or s > best_score:
            best, best_score, best_stats = thr, s, {"right": right, "wrong_direction": wd, "false_confident": fc, "n": len(dev)}
    return best, best_stats


def save_thresholds(path, thr, stats, extra=None):
    import hashlib
    body = json.dumps({"thresholds": thr, "dev_stats": stats, **(extra or {})}, indent=2, sort_keys=True)
    Path(path).parent.mkdir(parents=True, exist_ok=True)
    Path(path).write_text(body, encoding="utf-8")
    return hashlib.sha256(body.encode("utf-8")).hexdigest()
