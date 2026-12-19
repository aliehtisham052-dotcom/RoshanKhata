#!/usr/bin/env python3
"""P1 pilot training pipeline: teacher (G1a) and student (G1b) for money direction + payment intent (2 Dec 2026).

Design and mapping to the brief and the decisions: docs/archive/training-pilot-code-02dec2026.md. CODE ONLY until G0 is signed: it was built
and tested on small INVENTED fixtures (scripts/test_hudhud_train_pilot.py); no real data was trained, nothing was generated.
G0 GATE IN CODE (T1, 4 Dec 2026): `rows`, `train` and `predict` refuse (exit 2) before reading any input unless G0 is signed, as
scripts/hudhud_g0.py decides (the annotated rollback tag hudhud-g0-30nov2026 at or behind HEAD, made only at the owner's own
G0 signature, D29; any git failure = not signed). No option, file or environment variable skips it; only this file's tests set
G0_FIXTURE_RUN_OK on their own imported copy, for their invented fixtures.

    python3 -I scripts/hudhud_train_pilot.py rows --out-rows ROWS.tsv (--k2 SIDECAR.tsv ...) (--bank BANK.tsv ...)
        [--measured-dir DIR] [--bank-sources DIR]
    python3 -I scripts/hudhud_cycle.py gate --leak-only --additions ROWS.tsv --sealed DIR --reserve DIR --out build/...
    python3 -I scripts/hudhud_train_pilot.py train --out DIR (--k2 SIDECAR.tsv ...) (--bank BANK.tsv ...)
        (--leak-report gate-leak-only.txt | --dev-only-no-leak-report) [--features e5 --e5-dir DIR | --features hash]
        [--seeds 313,314,315,316,317] [--measured-dir DIR] [--bank-sources DIR] [--names FILE] [--dim N] [--epochs N]
        [--min-n N] [--target-a X] [--limit-a X] [--target-c X] [--limit-c X]
    python3 -I scripts/hudhud_train_pilot.py predict --run DIR --expect-manifest-sha256 HEX --input FILE.tsv --out-dir DIR
        --side-vocab schema [--role both|student|teacher] [--expect-sha256 HEX] [--names FILE] [--e5-dir DIR] [--outcomes]
ROWS FIRST (C2, 2 Dec 2026 review): `rows` writes the exact row set `train` would learn and measure (train and DEV, after every
  drop, one line per sentence key) as a leak-gate additions file (language, meaning, sentence, source, class), never overwriting;
  the leak gate runs on THAT file, and its report must say `additions sha256: <the file's SHA-256>`. `train` renders the same
  bytes again from its inputs and refuses a report bound to any other bytes. The rows file holds sentences: it is an input to the
  gate, written outside the repository or under build/, mode 0600; it is not a run output.

WHAT IT LEARNS (brief C1, C2, C3; D27; docs/label-schema-30nov2026.md). Four heads on one feature vector:
  meaning    entry_gave entry_got to_get to_give none   (D27 option A; every other meaning of a row is `none`; "?" = not taught)
  payer      SHOP PARTY NONE                              ("?" = not taught; the ambiguity head learns PAYER_PAYEE)
  status     DONE FUTURE NEGATED CONDITIONAL QUESTION UNSTATED   (transaction_status)
  ambiguity  NONE PAYER_PAYEE PERSON AMOUNT STATUS CURRENCY OTHER PRODUCT WINDOW GOODS
  Amount and person are NEVER predicted: brief C4, the Kotlin parser and the name search decide them (`-` in PREDICTIONS).
TEACHER (G1a, PC only, brief C2 and section 8.2a): multinomial logistic heads on frozen multilingual-e5-small embeddings
  ("query: " prefix, mean pooling, L2 norm) learnt from rule/owner/human labels only (D25 a). `--features hash` makes the teacher
  use the student's hashed n-grams instead: for the tests and a no-e5 dry run, never valid for G1a.
STUDENT (G1b, ladder rung C1, brief C3): the same four heads on hashed character 3-5-grams + word 1-2-grams (signed CRC32 hashing,
  default 2^14 buckets, about 1.6 MB as float32: the 2 MB target). Loss (brief 8.3): meaning and ambiguity = 0.5 x KD(teacher's
  out-of-fold soft labels, T = 2) + 0.5 x CE(hard label); payer and status (the high-risk roles) = CE on the hard label ONLY.
  The teacher's soft labels for a training row come from a teacher that never saw that row (5 out-of-fold teachers per seed).
SEEDS (brief C11, versioning plan section 2): 5 seeds, each a full teacher + student run; deterministic given the seed (numpy
  float64, fixed batch order from numpy's PCG64 seeded by SeedSequence, no Python hash(), no clock); weights saved as float32.
DATA (inputs by path, with their provenance):
  --k2      the K2 generator's k2-sidecar.tsv (scripts/hudhud_k2_generate.py, SIDECAR columns, read BY NAME). Text = claude-input
            (D36b); label basis = `owner` (copied from the owner's frame) or `rule` (bucket `pair`, hudhud_pairs' named rule);
            a column named exactly `label_source`, if present, wins and must say rule / owner / human / annotation; any other
            column whose name speaks of a label, annotation or basis is refused (it would be ignored), as is a duplicated name.
            Every ambiguity cell must be filled (the generator writes NONE). The generator's `split` is kept: `validation` rows
            are DEV and never trained.
  --bank    a bank file (`label<TAB>sentence`, or `language<TAB>label<TAB>sentence`). The bank's labels were written by Claude, so a
            row enters ONLY when the person-approved relabel rules 1-5 (D34, scripts/hudhud_bank_relabel_check.py) AGREE with its
            label and no other rule fires; DISAGREE, ABSTAIN, rule conflicts, entry rows with a future/negation/question cue and
            to_get/to_give rows about one named person (D36a: a statement, not the read question) are dropped (counted). Label
            basis = `rule`, and ONLY what D34 rules: the meaning, and the payer of an entry (rules 1-4 say who paid). Status,
            ambiguity and the payer of to_get/to_give are NOT TAUGHT from a bank row (-1). DEV = whole families (below), fold 0.
  Only ur-Latn and en rows (brief C1). Rows equal (hudhud_sets.key) to a sentence of the repository's measured sets (heldout,
  owner_set, owner_1000, review_d, review_o) are dropped. FAMILIES (M7): a K2 frame family and every row sharing a
  hudhud_sets.near_key with it are one family (closed transitively); a family with a DEV row has no training row (dropped,
  counted), and the out-of-fold teachers split training rows by family, so no family is on both sides of any split.
CUSTODY (D12, D25, D32, D36e; mirrors hudhud_testa_eval.py). Refused (exit 2, nothing trained):
  * an input, name list or output folder whose path names a protected set (scripts/hudhud_paths.py: sealed, reserve, situations,
    test-a and their look-alikes) or a measured set (heldout, owner_set, owner_1000, review_d, review_o);
  * a symbolic link anywhere in the path of ANY file or folder given (inputs, names, leak reports, measured-sets folder,
    bank-sources folder, e5 folder, output folders, the run folder at predict) or anywhere inside a folder given, an input with
    more than one hard link, a non-regular file; a file name in a manifest that would leave the run folder;
  * a row with a cell in ANY column but the sentence columns (text_raw, text_key) that names a protected or measured set;
  * a row whose label basis is Claude / an AI / unknown / empty (D25 a: Claude's judgement is never a training target);
  * a names list that is empty, has a duplicate, or a line that is not name-shaped (phone-like, email-like, digits, symbols);
  * a run without a `--leak-report` (the output of `hudhud_cycle.py gate --leak-only --sealed .. --reserve ..`, D36e, on the
    `rows` file) read STRICTLY: exactly its header line with 0 near-duplicates, `additions sha256:` equal to the SHA-256 of the
    rows this run uses, sealed AND reserve checked, `leak check clean` as its last line, and nothing else: a REPORT line (a
    word/edit hit on a protected row that a person must decide, D37) or any line not of that shape refuses the run. Only
    --dev-only-no-leak-report trains without one: the manifest then says "NOT VALID FOR A GATE" and predict refuses that run;
  * an output folder that already holds another run (another recipe or dataset).
  `predict` refuses BEFORE the input is opened unless: the manifest's SHA-256 is the one given (--expect-manifest-sha256, kept
  from train's last lines: the pin), the manifest says the run is VALID for a gate with its leak report bound to its rows, its
  calibration settings are not looser than docs/thresholds-per-field.md (T1, 4 Dec 2026: Test A opens once, D32/D39, and is
  never spent on a run calibrated below the gate's standard), every
  model and threshold file matches the manifest, and the names list is the run's own. It then reads the input as the evaluator
  does (outside every git repository, one hard link, no link anywhere in its path, `--expect-sha256`), refuses an input whose
  SHA-256 is one of the run's training inputs, and SPENDS it: a marker named by the input's SHA-256 is created (never
  replaced) in the spent-exams folder (~/.hudhud-spent-exams) before any prediction is made; an input already spent is refused,
  whatever run or role asks (D39: a second attempt is a fresh exam). One call predicts both roles (--role both, the default).
  It writes NOTHING but the predictions and the marker (no feature cache), never overwrites.
NO TEXT OUT: no sentence, name or label cell of any row is printed, logged or written (counts, ids, hashes only); refusals never echo
  a cell. A Python traceback is never shown (it could hold a cell): an unexpected error prints its type only, exit 2.
NO NETWORK: the program switches socket connections off at start; the e5 model is read from a local folder only (offline flags).
OUTPUTS of `train` (folder --out): models/<version>.hpl (student and teacher per seed; version names per D28:
  <role>-<kind>-f<format>-r<recipe8>-d<data8>-s<seed>), metrics-<role>-seed<s>.tsv (metric<TAB>value, readable by
  scripts/hudhud_seed_report.py), fields-<role>-seed<s>.tsv, summary.md (mean and worst over the seeds), thresholds-<role>.tsv and
  calibration.md (docs/thresholds-per-field.md section 7, DEV rows only), run.log, manifest.tsv (SHA-256 of every input and output,
  recipe, dataset id, seeds, versions of guards and parser, "sealed files read: none"), steps/ (resume records).
  RESUMABLE: every step writes its files atomically and a record with their SHA-256; a rerun skips a step whose record, recipe and
  files match, and redoes it otherwise. The result is byte-identical to an uninterrupted run.
OUTPUTS of `predict` (folder --out-dir, outside every git repository): PREDICTIONS-<version>.tsv per seed, made by
  scripts/hudhud_predictions.py's own convert/render/verify/write (so it is exactly what hudhud_testa_eval.py reads), and with
  --outcomes the OUTCOMES-<version>.tsv that hudhud_predictions.py converts to the same bytes. Decision rule: section 4 of the doc.
  `--side-vocab` is required: the gold `side` vocabulary is still OPEN (docs/exporter-design-01dec2026.md section 6); `schema`
  writes entry_got IN, entry_gave OUT, to_get TO_GET, to_give TO_GIVE (the label schema's cash_direction / side words).
Exit: 0 done; 2 refused (nothing trained or written past the refusal; a model or thresholds file that fails its hash is a
  refusal too); 137 only from the tests' --test-crash-after hook.
Tests: scripts/test_hudhud_train_pilot.py (invented rows only).
"""
import sys

sys.dont_write_bytecode = True

import argparse  # noqa: E402
import hashlib  # noqa: E402
import importlib.util  # noqa: E402
import json  # noqa: E402
import math  # noqa: E402
import os  # noqa: E402
import platform  # noqa: E402
import re  # noqa: E402
import socket  # noqa: E402
import stat  # noqa: E402
import struct  # noqa: E402
import subprocess  # noqa: E402
import unicodedata  # noqa: E402
import zlib  # noqa: E402
from collections import Counter, OrderedDict  # noqa: E402
from pathlib import Path  # noqa: E402

try:
    import numpy as np
except ImportError:  # the owner's PC pack has numpy; CI needs `pip install numpy` (doc section 7)
    np = None

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent


def _load(name):
    spec = importlib.util.spec_from_file_location(f"pilot_{name}", HERE / f"{name}.py")
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


PATHS = _load("hudhud_paths")            # the one protected-path rule
SETS = _load("hudhud_sets")              # key / near_key: the one leakage fold
EV = _load("hudhud_testa_eval")          # custody reader, table reader, id rule
HP = _load("hudhud_predictions")         # the PREDICTIONS.tsv contract (convert, render, verify, write_new)
RELABEL = _load("hudhud_bank_relabel_check")  # D34 rules 1-5
VP = _load("hudhud_version_parts")       # D28 version ids of guards and parser
G0 = _load("hudhud_g0")                  # is G0 signed? (the owner's rule: no training on real data before it)
# T1 (4 Dec 2026): True only inside this file's own tests (invented fixtures); never from a command line or the environment.
G0_FIXTURE_RUN_OK = False


def require_g0(cmd):
    """Refuse a command that reads training or exam rows before the owner's G0 signature (scripts/hudhud_g0.py)."""
    if G0_FIXTURE_RUN_OK:
        return
    why = G0.g0_problem(ROOT)
    if why:
        raise Refused(f"{cmd}: G0 is not signed ({why}): nothing is read, trained or written before the owner's G0 "
                      "signature (docs/g0-gate-report-30nov2026.md)")

FORMAT_VERSION = 1
MAGIC = b"HPLT"
FIELDS = OrderedDict([
    ("meaning", ("entry_gave", "entry_got", "to_get", "to_give", "none")),
    ("payer", ("SHOP", "PARTY", "NONE")),
    ("status", ("DONE", "FUTURE", "NEGATED", "CONDITIONAL", "QUESTION", "UNSTATED")),
    ("ambiguity", ("NONE", "PAYER_PAYEE", "PERSON", "AMOUNT", "STATUS", "CURRENCY", "OTHER", "PRODUCT", "WINDOW", "GOODS")),
])
MONEY = ("entry_gave", "entry_got", "to_get", "to_give")
ENTRY_PAYER = {"entry_gave": "SHOP", "entry_got": "PARTY"}
SIDE_VOCABS = {"schema": {"entry_got": "IN", "entry_gave": "OUT", "to_get": "TO_GET", "to_give": "TO_GIVE"}}
DISTILLED = ("meaning", "ambiguity")     # KD + hard label
HARD_ONLY = ("payer", "status")          # high-risk roles: hard label only (brief 8.3)
PILOT_LANGUAGES = ("ur-Latn", "en")
LANG_ALIASES = {"ur-latn": "ur-Latn", "en": "en", "ur_latn": "ur-Latn"}
LABEL_SOURCES = ("rule", "owner", "human", "annotation")
CLAUDE_LABELLERS = ("claude", "ai", "model", "llm", "assistant")
MEASURED_NAMES = ("heldout", "owner_set", "owner_1000", "review_d", "review_o")
K2_REQUIRED = ("id", "language", "meaning", "payer", "transaction_status", "ambiguity", "text_raw", "split", "bucket",
               "source_kind")
# M6 (review 2 Dec 2026): EVERY column is a provenance cell except the sentence itself (and its key), whose words are content
# (a sentence may say "reserve" or "test a"): those two are leak-checked by the gate, never matched as tags.
SENTENCE_COLUMNS = ("text_raw", "text_key")
# M5: the label basis is read from a column named exactly `label_source`; any other column that speaks of a label, an annotator
# or a basis is refused, never ignored ("label source", "labelled_by" with "claude" in them were read as owner rows).
LABEL_BASIS_COLUMN = "label_source"
BASIS_LIKE = re.compile(r"label|annotat|basis|rater|tagger|judge")
# M8: a names list line is one invented name: Latin letters in name shape (Al-Noor, Bilal, O'Neil, Rafiq Ahmed), nothing else.
NAME_SHAPE = re.compile(r"[A-Z][a-z]{1,30}(?:[ '\-][A-Z][a-z]{1,30}){0,3}")
PHONE_LIKE = re.compile(r"(?:\d[\s\-().]*){7,}")
EMAIL_LIKE = re.compile(r"@|\b[a-z0-9\-]+\.(?:com|net|org|pk|io|co|in|edu|gov)\b", re.IGNORECASE)
NAME_PLACEHOLDER = re.compile(r"\{\s*name\s*\}|\bxname\b", re.IGNORECASE)
# L3: the targets and limits of docs/thresholds-per-field.md section 7 (the proposal); a run with looser ones says so.
DOC_THRESHOLDS = {"target_a": 0.98, "limit_a": 0.01, "target_c": 0.95, "limit_c": 0.05, "min_n": 20}
# C2: the leak report's lines, read strictly (hudhud_cycle.py gate --leak-only on the `rows` file).
LEAK_HEAD = re.compile(r"leak-only: (\d+) sentences from .+; near-duplicates of measured, sealed or reserve sentences: (\d+)")
LEAK_BOUND = re.compile(r"additions sha256: ([0-9a-f]{64})")
LEAK_PROTECTED = "protected sets: sealed checked; reserve checked"
LEAK_CLEAN = "leak check clean"
MANIFEST_NAME = re.compile(r"(?:models/)?[A-Za-z0-9_.\-]{1,160}")
HEX64 = re.compile(r"[0-9a-f]{64}")
# T1 (4 Dec 2026): predict spends an exam only on a run calibrated at least as strictly as DOC_THRESHOLDS. The tests' fixture
# trains looser on purpose (TIGHT, too few rows for the real limits) and sets this True; never set from the command line.
LOOSER_RUNS_OK = False
THRESHOLDS_NOTE = re.compile(r"target_a (\S+), limit_a (\S+), target_c (\S+), limit_c (\S+), min_n (\S+); ")
SPENT_DIR = None     # M1: None = ~/.hudhud-spent-exams (the tests point it at a temporary folder); never set from the command line
ROW_ID = re.compile(r"[A-Za-z0-9_.:\-]{1,64}")
MEANING_WORD = re.compile(r"[a-z][a-z0-9_]{0,40}")
DEFAULT_SEEDS = (313, 314, 315, 316, 317)
# The metrics file holds only names scripts/hudhud_seed_report.py knows the direction of; the rest go to fields-*.tsv.
SEED_REPORT_METRICS = ("accuracy", "correct_accept", "correct_clarify", "false_accept", "false_clarify", "wrong_side",
                       "money_false_accept")
GRID = [round(0.30 + 0.01 * i, 2) for i in range(70)] + [0.995, 0.999]
NOT_REACHED = 1.01
UNSTABLE_SPREAD = 0.2
E5_PREFIX = "query: "
E5_MAX_LEN = 64
OOF_FOLDS = 5
DEV_FOLDS = 5
TMP_NAME = re.compile(r"\.tmp-\d+$")


class Refused(Exception):
    """Stop, exit 2. The message never holds a sentence, a name or a label cell."""


# ---------------------------------------------------------------------------------------------------------------------------------
# No network (brief C14): the trainer never needs one.

def _no_network(*_a, **_k):
    raise OSError("network is switched off in hudhud_train_pilot.py")


def switch_off_network():
    for env in ("HF_HUB_OFFLINE", "TRANSFORMERS_OFFLINE", "HF_HUB_DISABLE_TELEMETRY", "HF_DATASETS_OFFLINE"):
        os.environ[env] = "1"
    os.environ["CUDA_VISIBLE_DEVICES"] = ""   # CPU only (the owner's laptop has no GPU; a GPU would change the sums' order)
    socket.socket.connect = _no_network
    socket.socket.connect_ex = _no_network
    socket.create_connection = _no_network
    socket.getaddrinfo = _no_network


# ---------------------------------------------------------------------------------------------------------------------------------
# Custody.

def _skel(text):
    return re.sub(r"[^a-z0-9]", "", PATHS.skeleton(text))


_MEASURED_SKELETONS = tuple(_skel(m) for m in MEASURED_NAMES)


def tag_hit(cell):
    """True when a provenance cell names a protected set (sealed, reserve, situations, test-a) or a measured set."""
    if not cell:
        return False
    if PATHS.component_hit(cell):
        return True
    s = _skel(cell)
    return any(m in s for m in _MEASURED_SKELETONS) or "measured" in s


def link_problem(path):
    """'a symbolic link is in the path' when [path] or any folder above it is a link (judged on the path as given, made absolute
    WITHOUT resolving links), else None."""
    absolute = Path(os.path.abspath(os.path.expanduser(str(path))))
    for anc in [absolute] + list(absolute.parents):
        if os.path.islink(anc):
            return "a symbolic link is in the path (copy the file to a plain folder)"
    return None


def path_problem(path, measured_ok=False):
    """Why [path] may not be read or written as training data (protected name, measured-set name unless [measured_ok], a link in
    it), or None. Never the path."""
    p = Path(os.path.expanduser(str(path)))
    why = PATHS.protected_path_problem(p)
    if why:
        return why
    absolute = Path(os.path.abspath(p))
    if not measured_ok:
        for part in absolute.parts:
            if any(m in _skel(part) for m in _MEASURED_SKELETONS):
                return "a path component names a measured set (heldout, owner_set, owner_1000, review_d, review_o)"
    return link_problem(absolute)


def _read_plain(path, what):
    """The bytes of [path] opened without following a link, a regular file with one hard link only (the caller has judged the path)."""
    try:
        fd = os.open(os.path.abspath(os.path.expanduser(str(path))), os.O_RDONLY | getattr(os, "O_NOFOLLOW", 0))
    except OSError:
        raise Refused(f"{what}: not a readable file") from None
    with os.fdopen(fd, "rb") as fh:
        st = os.fstat(fh.fileno())
        if not stat.S_ISREG(st.st_mode):
            raise Refused(f"{what}: not a regular file")
        if st.st_nlink > 1:
            raise Refused(f"{what}: the file has more than one hard link (a second name could be a protected file); copy it")
        return fh.read()


def read_input(path, what, measured_ok=False):
    """The bytes of a training input after every custody check (no link anywhere in its path; the very path judged is opened)."""
    why = path_problem(path, measured_ok)
    if why:
        raise Refused(f"{what}: {why}")
    return _read_plain(path, what)


def plain_folder(path, what, measured_ok=False):
    """[path] as an absolute folder after the custody checks: no protected name, no link in its path, and no link ANYWHERE inside
    it (M2: a link inside the measured-sets, bank-sources or e5 folder was followed by the readers; one inside the e5 folder was
    even left out of its hash and still loaded)."""
    why = path_problem(path, measured_ok)
    if why:
        raise Refused(f"{what}: {why}")
    d = Path(os.path.abspath(os.path.expanduser(str(path))))
    if not d.is_dir():
        raise Refused(f"{what}: not a folder")
    for top, dirs, files in os.walk(d, followlinks=False):
        for n in dirs + files:
            if os.path.islink(os.path.join(top, n)):
                raise Refused(f"{what}: the folder holds a symbolic link (copy the files to a plain folder)")
    return d


def sha256(data):
    return hashlib.sha256(data).hexdigest()


def write_atomic(path, data):
    """Write [data] to [path] through a temporary name and os.replace; a link at the name is refused, never followed."""
    path = Path(path)
    if os.path.islink(path):
        raise Refused("an output name is a symbolic link; refused")
    tmp = path.with_name(path.name + f".tmp-{os.getpid()}")
    fd = os.open(tmp, os.O_WRONLY | os.O_CREAT | os.O_TRUNC | getattr(os, "O_NOFOLLOW", 0), 0o644)
    with os.fdopen(fd, "wb") as fh:
        fh.write(data)
    os.replace(tmp, path)


# ---------------------------------------------------------------------------------------------------------------------------------
# Readers. Every row: id, language, text, labels{field: class or None}, source, label_source, group, split, origin.

def _lang(cell):
    return LANG_ALIASES.get(cell.strip().lower())


def _upper(cell):
    v = cell.strip()
    return v.upper() if v.isascii() else "\x00"   # a look-alike letter is refused, never folded


def read_k2(data, what, counts):
    header, table = EV.read_table(None, K2_REQUIRED, what, data)   # names folded to lower case; a duplicated name is refused there
    for h in header:
        if h != LABEL_BASIS_COLUMN and BASIS_LIKE.search(re.sub(r"[^a-z]", "", h)):
            raise Refused(f"{what}: a column speaks of a label basis but is not named exactly {LABEL_BASIS_COLUMN} "
                          "(it would be ignored, and the row read as the owner's): rename it or remove it (D25 a)")
    tag_columns = [h for h in header if h not in SENTENCE_COLUMNS]
    rows = []
    for n, r in table:
        for c in tag_columns:
            if tag_hit(r[c]):
                raise Refused(f"{what}:{n}: a provenance cell ({c if c in K2_REQUIRED else 'another column'}) "
                              "names a sealed, reserve or measured set: the run is refused (D12/D32; such a row may never be "
                              "training data)")
        rid = r["id"]
        if not ROW_ID.fullmatch(rid):
            raise Refused(f"{what}:{n}: id is not an id-like value; it is not echoed")
        if LABEL_BASIS_COLUMN in r:
            basis = r[LABEL_BASIS_COLUMN].strip().casefold()
            # T1 (4 Dec 2026): the generator now writes the column itself (rule for a hudhud_pairs partner, owner for a frame
            # row); a pair row that claims another basis, or a frame row that claims a rule, disagrees with its own provenance
            if (r["bucket"].strip() == "pair") != (basis == "rule"):
                raise Refused(f"{what}:{n}: label_source disagrees with the row's bucket (a pair partner's label is a rule's, "
                              "any other K2 row's is not): the row's basis cannot be trusted (D25 a)")
        elif r["bucket"].strip() == "pair":
            basis = "rule"
        elif r["source_kind"].strip() in ("K1", "K2"):
            basis = "owner"
        else:
            basis = ""
        if basis in CLAUDE_LABELLERS:
            raise Refused(f"{what}:{n}: the label basis is Claude or an AI: a label set by Claude is never a training target (D25 a)")
        if basis not in LABEL_SOURCES:
            raise Refused(f"{what}:{n}: the label basis is unknown or empty (needs rule, owner, human or annotation; D25 a)")
        lang = _lang(r["language"])
        if lang not in PILOT_LANGUAGES:
            counts["k2 rows dropped: language outside the pilot (ur-Latn, en)"] += 1
            continue
        text = " ".join(r["text_raw"].split())
        if not text:
            raise Refused(f"{what}:{n}: empty text_raw")
        labels = _k2_labels(r, what, n, counts)
        split = r["split"].strip().lower()
        if split not in ("train", "validation"):
            raise Refused(f"{what}:{n}: split is not train or validation")
        group = (r.get("frame_family") or r.get("frame_id") or rid).strip()
        rows.append({"id": rid, "language": lang, "text": text, "labels": labels, "label_source": basis,
                     "source": "pair" if r["bucket"].strip() == "pair" else "claude-input", "group": "k2:" + group,
                     "split": "dev" if split == "validation" else "train", "origin": "k2"})
    counts["k2 rows read"] += len(rows)
    return rows


def _k2_labels(r, what, n, counts):
    m = r["meaning"].strip()
    if m == "?":
        meaning = None
    elif m in FIELDS["meaning"]:
        meaning = m
    elif MEANING_WORD.fullmatch(m):
        meaning = "none"   # a meaning outside the pilot (D27) is "not a money-direction meaning", from the owner's own label
        counts["k2 rows whose meaning is outside the pilot, taught as none"] += 1
    else:
        raise Refused(f"{what}:{n}: meaning is not a meaning id; it is not echoed")
    payer = _upper(r["payer"])
    if payer == "?":
        payer = None
    elif payer not in FIELDS["payer"]:
        raise Refused(f"{what}:{n}: payer is not SHOP, PARTY, NONE or ?")
    status = _upper(r["transaction_status"])
    if status not in FIELDS["status"]:
        raise Refused(f"{what}:{n}: transaction_status is not one of the schema's six")
    amb = _upper(r["ambiguity"])
    if not amb:
        # L1 (review 2 Dec 2026): an empty cell was taught as NONE, a confident "nothing is unclear"; the generator always
        # writes NONE or a reason, so an empty cell is a damaged row
        raise Refused(f"{what}:{n}: an empty ambiguity cell (the generator writes NONE or a reason): not taught as NONE")
    if amb not in FIELDS["ambiguity"]:
        raise Refused(f"{what}:{n}: ambiguity is not one of the schema's values")
    if meaning in ENTRY_PAYER and payer is not None and payer != ENTRY_PAYER[meaning]:
        raise Refused(f"{what}:{n}: the labels contradict each other (an entry meaning with the other payer); fix the frame")
    return {"meaning": meaning, "payer": payer, "status": status, "ambiguity": amb}


def read_bank(data, what, lang_index, counts, file_no):
    """Bank rows whose label the D34 rules confirm (AGREE, no other rule), as pilot rows with label basis `rule`."""
    try:
        text_all = data.decode("utf-8-sig")
    except UnicodeDecodeError:
        raise Refused(f"{what}: not valid UTF-8") from None
    rows = []
    for n, raw in enumerate(text_all.split("\n"), 1):
        raw = raw.rstrip("\r")
        if not raw.strip() or raw.startswith("#"):
            continue
        cols = raw.split("\t")
        lang = None
        if len(cols) >= 3 and cols[0].strip() in RELABEL.ALL_LANGS:
            lang, cols = cols[0].strip(), cols[1:]
        if len(cols) < 2:
            raise Refused(f"{what}:{n}: expected label<TAB>sentence")
        label, text = cols[0].strip(), " ".join("\t".join(cols[1:]).split())
        if not label or not text:
            raise Refused(f"{what}:{n}: an empty label or sentence")
        if label not in MONEY:
            counts["bank rows not of the four pilot meanings (not used)"] += 1
            continue
        langs = {lang} if lang else lang_index.get((label, RELABEL.key(text)), set())
        mine = [x for x in PILOT_LANGUAGES if x in langs]
        if len(mine) != 1:
            counts["bank rows dropped: language not exactly one of ur-Latn, en"] += 1
            continue
        pred, _rule, also, _kind = RELABEL.predict(mine[0], text)
        verdict = RELABEL.verdict(label, pred)
        if verdict != RELABEL.AGREE:
            counts[f"bank rows dropped: relabel rule {verdict}"] += 1
            continue
        if also:
            counts["bank rows dropped: another rule gives another label"] += 1
            continue
        if label.startswith("entry_") and RELABEL.status_cues(mine[0], text):
            counts["bank rows dropped: an entry with a future, negation or question cue (status not ruled)"] += 1
            continue
        if label in ("to_get", "to_give") and NAME_PLACEHOLDER.search(text):
            # D36a: an owing said about one named person is a statement (KOI NAHI), not the read question rule 5 confirms
            counts["bank rows dropped: to_get/to_give about one named person (D36a: a statement)"] += 1
            continue
        # M4 (review 2 Dec 2026): a bank row teaches ONLY what D34's rules say. Rules 1-4 say the meaning of an entry and who paid
        # (X ne diye: the party; X ko diye, udhaar liya: the shop); rule 5 says the meaning of lena/dena hai and nothing more.
        # Status, ambiguity and the payer of a to_get/to_give row are no rule's: not taught (None = -1), never a default.
        payer = ENTRY_PAYER.get(label)
        group = SETS.near_key(text)
        fold = int(hashlib.sha256(("dev|" + group).encode("utf-8")).hexdigest()[:8], 16) % DEV_FOLDS
        rows.append({"id": f"bank{file_no}:{n}", "language": mine[0], "text": text,
                     "labels": {"meaning": label, "payer": payer, "status": None, "ambiguity": None},
                     "label_source": "rule", "source": "claude-input", "group": "bank:" + group,
                     "split": "dev" if fold == 0 else "train", "origin": "bank"})
    counts["bank rows confirmed by the D34 rules"] += len(rows)
    return rows


# Where each measured set keeps its sentences: (columns a row must have, sentence columns). Copied from hudhud_sets.records
# (heldout: gen_hudhud_bank.held_text writes language, meaning, sentence; owner_set: id, sentence, accepted; owner_1000: id,
# sentence, meaning, accepted; review_d / review_o: language, status, sentence, the sentence before it, reading). The sentence
# before a review sentence is a measured sentence too. Taking the LAST column for every file (as an early draft did) compared
# the owner sets' readings and the reviews' readings instead of their sentences: such overlaps were never dropped.
MEASURED_COLUMNS = {"heldout": ((3,), (2,)), "owner_set": ((3,), (1,)), "owner_1000": ((4,), (1,)),
                    "review_d": ((5,), (2, 3)), "review_o": ((5,), (2, 3))}


def measured_keys(measured_dir):
    """hudhud_sets.key of every sentence of the repository's measured sets (kept in memory only, never written)."""
    keys = set()
    if not Path(os.path.abspath(os.path.expanduser(str(measured_dir)))).is_dir():
        raise Refused("the measured-sets folder does not exist (default: the repository's test resources)")
    d = plain_folder(measured_dir, "--measured-dir", measured_ok=True)
    for name in MEASURED_NAMES:
        f = d / f"{name}.tsv"
        if not os.path.lexists(f):
            raise Refused(f"the measured-sets folder lacks {name}.tsv")
        try:
            text = read_input(f, f"{name}.tsv", measured_ok=True).decode("utf-8-sig")
        except UnicodeDecodeError:
            raise Refused(f"{name}.tsv: not valid UTF-8") from None
        widths, cols = MEASURED_COLUMNS[name]
        # L4 (review 2 Dec 2026): split on "\n" only, as hudhud_sets and the evaluator read: splitlines() also broke a line at
        # U+2028, U+0085 or a form feed inside a cell, so such a measured sentence was cut in two keys and never matched
        for n, raw in enumerate(text.split("\n"), 1):
            raw = raw.rstrip("\r")
            if not raw.strip() or raw.startswith("#"):
                continue
            cells = raw.split("\t")
            if len(cells) not in widths:
                raise Refused(f"{name}.tsv:{n}: {len(cells)} columns, expected {widths[0]} (hudhud_sets' shape); not echoed")
            for c in cols:
                if cells[c].strip():
                    keys.add(SETS.key(cells[c]))
    return keys


def check_leak_report(data, what):
    """(rows SHA-256, sentence count) a leak report vouches for, read STRICTLY (C1, C2: review 2 Dec 2026). The report of
    `hudhud_cycle.py gate --leak-only` is: its head line (N sentences, 0 near-duplicates), `additions sha256: HEX` (the rows file
    the check read), `protected sets: sealed checked; reserve checked`, and `leak check clean` as its LAST line. Anything else
    refuses: a REPORT line (a word/edit hit on a sealed, reserve, owner or review row that a person must decide, D37: it is not
    clean until that person has decided and the check is run again), a problem line, a second verdict, a line in another shape.
    Refusals name the rule broken, never a line of the report (a REPORT line names protected ids)."""
    try:
        text = data.decode("utf-8")
    except UnicodeDecodeError:
        raise Refused(f"{what}: not valid UTF-8") from None
    lines = [line.rstrip("\r") for line in text.split("\n") if line.strip()]
    if any(re.search(r"\bREPORT\b", line) for line in lines):
        raise Refused(f"{what}: the leak check REPORTED word/edit hits on protected rows (D37): a person decides each one; "
                      "remove or relabel those rows, write the rows file again and run the leak check again")
    if any("LEAK CHECK REFUSED" in line for line in lines) or not lines or lines[-1] != LEAK_CLEAN:
        raise Refused(f"{what}: it does not end with 'leak check clean' (gate --leak-only must pass first, D36e)")
    if lines.count(LEAK_PROTECTED) != 1:
        raise Refused(f"{what}: the leak check did not check BOTH the sealed and the reserve folders (D36e)")
    heads = [LEAK_HEAD.fullmatch(line) for line in lines]
    heads = [m for m in heads if m]
    if len(heads) != 1 or not lines[0].startswith("leak-only: ") or heads[0].group(2) != "0":
        raise Refused(f"{what}: not one gate --leak-only head line with 0 near-duplicates")
    bound = [m for m in (LEAK_BOUND.fullmatch(line) for line in lines) if m]
    if len(bound) != 1:
        raise Refused(f"{what}: it does not say which rows it checked (one 'additions sha256:' line, C2): a report that is "
                      "not tied to its rows could be any run's")
    shapes = (lambda l: l == LEAK_CLEAN, lambda l: l == LEAK_PROTECTED, LEAK_HEAD.fullmatch, LEAK_BOUND.fullmatch)
    if len(lines) != 4 or not all(any(s(line) for s in shapes) for line in lines):
        raise Refused(f"{what}: a line that is not the clean report's (a problem, a second verdict or another shape)")
    return bound[0].group(1), int(heads[0].group(1))


def render_rows(rows):
    """(bytes, lines) of the leak-gate additions file for [rows]: language, meaning ('?' = not taught), sentence, source (pair or
    claude-input: every row's text is Claude-written input, D36b), class (label=<basis>;row=<id>); one line per sentence key, in
    the rows' own order. The same rows give the same bytes (C2: the leak report is bound to their SHA-256)."""
    seen, lines = set(), []
    for r in rows:
        k = SETS.key(r["text"])
        if k in seen:
            continue
        seen.add(k)
        lines.append("\t".join([r["language"], r["labels"]["meaning"] or "?", r["text"],
                                "pair" if r["source"] == "pair" else "claude-input",
                                f"label={r['label_source']};row={r['id']}"]))
    return ("\n".join(lines) + "\n").encode("utf-8"), len(lines)


def finish_rows(rows, measured, counts):
    """Drop measured-set overlaps, label conflicts on one sentence, and training rows that share a near_key with a DEV row."""
    out = []
    for r in rows:
        if SETS.key(r["text"]) in measured:
            counts["rows dropped: the sentence is in a measured set (heldout, owner or review lists)"] += 1
            continue
        out.append(r)
    by_key = {}
    for r in out:
        by_key.setdefault(SETS.key(r["text"]), []).append(r)
    conflict = {k for k, rs in by_key.items() if len({json.dumps(x["labels"], sort_keys=True) for x in rs}) > 1}
    if conflict:
        counts["rows dropped: one sentence with two different labels"] += sum(len(by_key[k]) for k in conflict)
        out = [r for r in out if SETS.key(r["text"]) not in conflict]
    family = families(out)
    dev_families = {family[id(r)] for r in out if r["split"] == "dev"}
    kept = []
    for r in out:
        if r["split"] == "train" and family[id(r)] in dev_families:
            counts["training rows dropped: same family or near_key as a DEV row"] += 1
            continue
        kept.append(dict(r, family=family[id(r)]))
    kept.sort(key=lambda r: (r["origin"], r["id"]))
    ids = [r["id"] for r in kept]
    if len(ids) != len(set(ids)):
        raise Refused("two training rows share one id (two inputs with the same ids?)")
    return kept


def families(rows):
    """{id(row): family} (M7, review 2 Dec 2026): a row's own group (a K2 frame family, a bank paraphrase group) and its
    hudhud_sets.near_key join one family, closed transitively, so rows that share either are in one family whatever file they came
    from (a K2 row and a bank row with one near_key were two out-of-fold groups; one frame family could be on both sides of the
    DEV split). The family's name is its smallest member, so it does not depend on the order of the rows."""
    parent = {}

    def find(x):
        parent.setdefault(x, x)
        while parent[x] != x:
            parent[x] = parent[parent[x]]
            x = parent[x]
        return x

    for r in rows:
        a, b = find("g:" + r["group"]), find("n:" + SETS.near_key(r["text"]))
        if a != b:
            parent[max(a, b)] = min(a, b)
    return {id(r): find("g:" + r["group"]) for r in rows}


def guard_label_basis(rows):
    """The second, independent D25 a check, on the rows about to be learnt (the readers check first): every row's label basis
    is rule / owner / human / annotation, never Claude or an AI."""
    for r in rows:
        basis = str(r.get("label_source", "")).strip().casefold()
        if basis in CLAUDE_LABELLERS or basis not in LABEL_SOURCES:
            raise Refused("a row whose label basis is not rule, owner, human or annotation reached training (D25 a); "
                          "nothing was learnt")


def dataset_id(rows):
    h = hashlib.sha256()
    for r in rows:
        h.update(json.dumps([r["id"], r["split"], r["labels"], r["label_source"], r["language"], r["family"],
                             sha256(r["text"].encode("utf-8"))], sort_keys=True).encode("utf-8") + b"\n")
    return h.hexdigest()


# ---------------------------------------------------------------------------------------------------------------------------------
# Text and features.

def read_names(data, what="--names file"):
    """The invented names of a names list, longest first (M8, review 2 Dec 2026). Refused: not UTF-8, no name at all, a line that
    is phone-like, email-like or not in name shape (Latin letters, a capital first, up to four words joined by a space, ' or -),
    and a name twice (case folded). The list holds invented names only (D46 (3)); a refusal names the line, never its text."""
    try:
        text = data.decode("utf-8-sig")
    except UnicodeDecodeError:
        raise Refused(f"{what}: not valid UTF-8") from None
    names, seen = [], set()
    for n, raw in enumerate(text.split("\n"), 1):
        w = " ".join(raw.split())
        if not w or w.startswith("#"):
            continue
        if PHONE_LIKE.search(w):
            raise Refused(f"{what}:{n}: a phone-like number; the list holds invented names only")
        if EMAIL_LIKE.search(w):
            raise Refused(f"{what}:{n}: an email-like address; the list holds invented names only")
        if not NAME_SHAPE.fullmatch(w):
            raise Refused(f"{what}:{n}: not a name (Latin letters in name shape: Bilal, Al-Noor, Rafiq Ahmed)")
        if w.casefold() in seen:
            raise Refused(f"{what}:{n}: a name already on the list (a duplicate is a sign of a pasted list, not written)")
        seen.add(w.casefold())
        names.append(w)
    if not names:
        raise Refused(f"{what}: no name in it (leave --names out instead)")
    return sorted(names, key=lambda x: (-len(x), x))


def surface(text, names=()):
    """NFKC, white space folded, every listed invented name replaced by {NAME} (whole words, any case)."""
    t = " ".join(unicodedata.normalize("NFKC", text).split())
    for nm in names:
        t = re.sub(r"(?<!\w)" + re.escape(nm) + r"(?!\w)", "{NAME}", t, flags=re.IGNORECASE)
    return t


def student_text(text, names=()):
    return SETS.near_key(surface(text, names))


def hash_row(t, dim):
    acc = {}
    padded = f" {t} "
    grams = [("c", padded[i:i + n]) for n in (3, 4, 5) for i in range(len(padded) - n + 1)]
    words = t.split()
    grams += [("w", w) for w in words] + [("b", a + " " + b) for a, b in zip(["<s>"] + words, words + ["</s>"])]
    for kind, g in grams:
        h = zlib.crc32((kind + ":" + g).encode("utf-8"))
        idx = h % dim
        acc[idx] = acc.get(idx, 0.0) + (1.0 if (h >> 31) & 1 == 0 else -1.0)
    idx = np.array(sorted(acc), dtype=np.int64)
    val = np.array([acc[i] for i in idx.tolist()], dtype=np.float64)
    norm = math.sqrt(float((val * val).sum()))
    return idx, (val / norm if norm > 0 else val)


class Sparse:
    def __init__(self, indptr, indices, data, dim):
        self.indptr, self.indices, self.data, self.dim = indptr, indices, data, dim
        self.n = len(indptr) - 1

    @classmethod
    def from_texts(cls, texts, dim):
        ptr, ind, dat = [0], [], []
        for t in texts:
            i, v = hash_row(t, dim)
            ind.append(i)
            dat.append(v)
            ptr.append(ptr[-1] + len(i))
        return cls(np.array(ptr, dtype=np.int64), np.concatenate(ind) if ind else np.zeros(0, np.int64),
                   np.concatenate(dat) if dat else np.zeros(0), dim)

    def take(self, sel):
        parts_i, parts_v, ptr = [], [], [0]
        for r in sel:
            a, b = self.indptr[r], self.indptr[r + 1]
            parts_i.append(self.indices[a:b])
            parts_v.append(self.data[a:b])
            ptr.append(ptr[-1] + (b - a))
        return Sparse(np.array(ptr, dtype=np.int64), np.concatenate(parts_i), np.concatenate(parts_v), self.dim)

    def matmul(self, W):
        flat = W[self.indices] * self.data[:, None]
        return np.add.reduceat(flat, self.indptr[:-1], axis=0)

    def grad(self, d):
        G = np.zeros((self.dim, d.shape[1]))
        rows = np.repeat(np.arange(self.n), np.diff(self.indptr))
        np.add.at(G, self.indices, self.data[:, None] * d[rows])
        return G


class Dense:
    def __init__(self, X):
        self.X = X
        self.n, self.dim = X.shape

    def take(self, sel):
        return Dense(self.X[np.asarray(sel)])

    def matmul(self, W):
        return self.X @ W

    def grad(self, d):
        return self.X.T @ d


class E5:
    """multilingual-e5-small from a LOCAL folder (transformers + torch of the owner's PC pack); "query: " prefix, mean pooling,
    L2 norm, as train_time.py measured. Never downloads (offline flags, local_files_only, sockets off)."""

    def __init__(self, folder):
        d = plain_folder(folder, "--e5-dir")   # M2: no link in its path or inside it (a linked file was loaded, not hashed)
        try:
            import torch  # noqa: F401
            from transformers import AutoModel, AutoTokenizer
        except Exception:
            raise Refused("--features e5 needs torch and transformers (the PC pack's e5env); use the pack's Python") from None
        self.torch = __import__("torch")
        self.tok = AutoTokenizer.from_pretrained(str(d), local_files_only=True)
        self.model = AutoModel.from_pretrained(str(d), local_files_only=True).to("cpu")
        self.model.eval()
        h = hashlib.sha256()
        for f in sorted(p for p in d.rglob("*") if p.is_file()):
            h.update(f.relative_to(d).as_posix().encode() + b"\0" + hashlib.sha256(f.read_bytes()).digest())
        self.files_sha = h.hexdigest()

    def embed(self, texts, batch=32):
        torch = self.torch
        out = []
        with torch.no_grad():
            for i in range(0, len(texts), batch):
                enc = self.tok([E5_PREFIX + t for t in texts[i:i + batch]], padding=True, truncation=True,
                               max_length=E5_MAX_LEN, return_tensors="pt")
                h = self.model(**enc).last_hidden_state
                m = enc["attention_mask"].unsqueeze(-1).to(h.dtype)
                v = (h * m).sum(dim=1) / m.sum(dim=1).clamp(min=1e-9)
                out.append(torch.nn.functional.normalize(v, dim=1).double().numpy())
        return np.concatenate(out, axis=0)


# ---------------------------------------------------------------------------------------------------------------------------------
# Heads: multinomial logistic regression per field, Adam, L2, fixed epochs (no early stopping: DEV is never used to stop).

def _softmax(z):
    z = z - z.max(axis=1, keepdims=True)
    e = np.exp(z)
    return e / e.sum(axis=1, keepdims=True)


def _rng(seed, tag):
    t = int(hashlib.sha256(tag.encode("utf-8")).hexdigest()[:8], 16)
    return np.random.Generator(np.random.PCG64(np.random.SeedSequence([int(seed), t])))


def train_heads(X, hard, soft, cfg, seed, tag):
    """[hard] {field: int array, -1 = no label}; [soft] {field: prob array or None}. Returns {field: (W, b)} in float64."""
    rng = _rng(seed, tag)
    params, adam = {}, {}
    for f, classes in FIELDS.items():
        C = len(classes)
        params[f] = [rng.normal(0.0, 0.01, (X.dim, C)), np.zeros(C)]
        adam[f] = [np.zeros((X.dim, C)), np.zeros((X.dim, C)), np.zeros(C), np.zeros(C)]
    alpha, T, lr, l2, bs = cfg["alpha"], cfg["temperature"], cfg["lr"], cfg["l2"], cfg["batch"]
    b1, b2, eps = 0.9, 0.999, 1e-8
    step = 0
    for _epoch in range(cfg["epochs"]):
        order = rng.permutation(X.n)
        for s in range(0, X.n, bs):
            sel = np.sort(order[s:s + bs])
            Xb = X.take(sel)
            step += 1
            for f, classes in FIELDS.items():
                W, b = params[f]
                z = Xb.matmul(W) + b
                y = hard[f][sel]
                has_h = y >= 0
                sp = soft.get(f) if f in DISTILLED else None
                d = np.zeros_like(z)
                if sp is not None:
                    ps = sp[sel]
                    has_s = ps.sum(axis=1) > 0
                    w_s = np.where(has_s, np.where(has_h, alpha, 1.0), 0.0)
                    d += w_s[:, None] * T * (_softmax(z / T) - np.where(has_s[:, None], ps, 0.0))
                else:
                    has_s = np.zeros(len(sel), dtype=bool)
                w_h = np.where(has_h, np.where(has_s, 1.0 - alpha, 1.0), 0.0)
                onehot = np.zeros_like(z)
                onehot[np.arange(len(sel))[has_h], y[has_h]] = 1.0
                d += w_h[:, None] * (_softmax(z) - onehot)
                d /= len(sel)
                gW = Xb.grad(d) + l2 * W
                gb = d.sum(axis=0)
                m, v, mb, vb = adam[f]
                for g, mm, vv, p in ((gW, m, v, W), (gb, mb, vb, b)):
                    mm *= b1
                    mm += (1 - b1) * g
                    vv *= b2
                    vv += (1 - b2) * g * g
                    p -= lr * (mm / (1 - b1 ** step)) / (np.sqrt(vv / (1 - b2 ** step)) + eps)
    return {f: (params[f][0], params[f][1]) for f in FIELDS}


def predict_probs(X, params, T=1.0):
    return {f: _softmax((X.matmul(W) + b) / T) for f, (W, b) in params.items()}


# ---------------------------------------------------------------------------------------------------------------------------------
# Model file: MAGIC, u32 format, u32 header length, header JSON (sorted keys, ASCII), then each field's W and b as float32 LE.

def model_bytes(params, header):
    head = dict(header)
    head["format"] = FORMAT_VERSION
    head["fields"] = {f: list(c) for f, c in FIELDS.items()}
    hb = json.dumps(head, sort_keys=True, ensure_ascii=True, separators=(",", ":")).encode("ascii")
    parts = [MAGIC, struct.pack("<II", FORMAT_VERSION, len(hb)), hb]
    for f in FIELDS:
        W, b = params[f]
        parts.append(np.ascontiguousarray(W, dtype="<f4").tobytes())
        parts.append(np.ascontiguousarray(b, dtype="<f4").tobytes())
    return b"".join(parts)


def read_model(data):
    if data[:4] != MAGIC:
        raise Refused("a model file has not the pilot's format")
    if len(data) < 12:
        raise Refused("a model file is cut short")
    fmt, hl = struct.unpack("<II", data[4:12])
    if fmt != FORMAT_VERSION:
        raise Refused("a model file has another format version")
    # L6 (review 2 Dec 2026): the header is checked before it is used, so a damaged file is a refusal that says so, never an
    # "internal error" from json or numpy
    if 12 + hl > len(data):
        raise Refused("a model file's header runs past its end")
    try:
        head = json.loads(data[12:12 + hl].decode("ascii"))
    except (UnicodeDecodeError, ValueError):
        raise Refused("a model file's header is not the pilot's JSON") from None
    if not isinstance(head, dict) or not isinstance(head.get("fields"), dict) or type(head.get("dim")) is not int \
            or not 1 <= head["dim"] <= 1 << 20:
        raise Refused("a model file's header lacks its classes or a whole-number size")
    pos, params = 12 + hl, {}
    dim = head["dim"]
    if len(data) != pos + 4 * sum((dim + 1) * len(c) for c in FIELDS.values()):
        raise Refused("a model file's weights are not the size its header says (cut short or trailing bytes)")
    for f, classes in FIELDS.items():
        if head["fields"].get(f) != list(classes):
            raise Refused("a model file has other classes than this program")
        C = len(classes)
        W = np.frombuffer(data, dtype="<f4", count=dim * C, offset=pos).reshape(dim, C).astype(np.float64)
        pos += 4 * dim * C
        b = np.frombuffer(data, dtype="<f4", count=C, offset=pos).astype(np.float64)
        pos += 4 * C
        params[f] = (W, b)
    if pos != len(data):
        raise Refused("a model file has trailing bytes")
    return head, params


def probs_bytes(probs):
    return b"".join(np.ascontiguousarray(probs[f], dtype="<f4").tobytes() for f in FIELDS)


def probs_from(data, n):
    out, pos = {}, 0
    for f, c in FIELDS.items():
        out[f] = np.frombuffer(data, dtype="<f4", count=n * len(c), offset=pos).reshape(n, len(c)).astype(np.float64)
        pos += 4 * n * len(c)
    return out


# ---------------------------------------------------------------------------------------------------------------------------------
# Decision, gold, calibration.

def side_of(meaning, status, vocab=None):
    vocab = vocab or SIDE_VOCABS["schema"]
    if meaning in ("entry_gave", "entry_got"):
        return vocab[meaning] if status == "DONE" else None
    if meaning in ("to_get", "to_give"):
        return vocab[meaning]
    return None


def _thr(thresholds, field, cls):
    return thresholds.get((field, cls), NOT_REACHED)


def decide(p, i, thresholds, vocab=None):
    """(decision, meaning, side, why) for row i of the probability arrays [p]; anything not sure enough asks back (CLARIFY)."""
    amb = FIELDS["ambiguity"][int(p["ambiguity"][i].argmax())]
    if amb != "NONE" or p["ambiguity"][i][0] < _thr(thresholds, "ambiguity", "NONE"):
        return "CLARIFY", None, None, "ambiguity"
    mi = int(p["meaning"][i].argmax())
    m = FIELDS["meaning"][mi]
    if p["meaning"][i][mi] < _thr(thresholds, "meaning", m):
        return "CLARIFY", None, None, "meaning_unsure"
    si = int(p["status"][i].argmax())
    st = FIELDS["status"][si]
    if m in ENTRY_PAYER:
        if st != "DONE" or p["status"][i][si] < _thr(thresholds, "status", "DONE"):
            return "CLARIFY", None, None, "status"
        pi = int(p["payer"][i].argmax())
        py = FIELDS["payer"][pi]
        if py != ENTRY_PAYER[m]:
            return "CLARIFY", None, None, "payer_disagrees"
        if p["payer"][i][pi] < _thr(thresholds, "payer", py):
            return "CLARIFY", None, None, "payer_unsure"
        return "ACCEPT", m, side_of(m, "DONE", vocab), "entry"
    if m in ("to_get", "to_give"):
        if st != "QUESTION" or p["status"][i][si] < _thr(thresholds, "status", "QUESTION"):
            return "CLARIFY", None, None, "status"
        return "ACCEPT", m, side_of(m, "QUESTION", vocab), "question"
    return "ACCEPT", "none", None, "no_entry"


def meaning_side(meaning):
    """The side a money meaning asserts when it is accepted (an entry is accepted only as DONE, a to_* only as a QUESTION)."""
    if meaning not in MONEY:
        return None
    return side_of(meaning, "DONE" if meaning in ENTRY_PAYER else "QUESTION")


def gold_of(r):
    """(expected decision, gold side) of a DEV row; (None, None) when its labels do not settle the decision (an ambiguity or an
    entry's status not taught, as on a bank row, M4): such a row counts in the field metrics it has gold for, never in the
    decision counts."""
    lab = r["labels"]
    if lab["ambiguity"] is None:
        return None, None
    if lab["ambiguity"] != "NONE" or lab["meaning"] is None:
        return "CLARIFY", side_of(lab["meaning"], lab["status"]) if lab["meaning"] and lab["status"] else None
    if lab["meaning"] in ENTRY_PAYER and lab["status"] is None:
        return None, None
    return "ACCEPT", side_of(lab["meaning"], lab["status"])


def wilson_upper(errors, n, z=1.96):
    if n == 0:
        return 1.0
    p = errors / n
    den = 1 + z * z / n
    centre = (p + z * z / (2 * n)) / den
    half = z * math.sqrt(p * (1 - p) / n + z * z / (4 * n * n)) / den
    return min(1.0, centre + half)


def field_rows(rows, p, field):
    """[(conf, pred class, right, hard_zero, row index)] for the rows whose gold for [field] is known."""
    out = []
    for i, r in enumerate(rows):
        lab = r["labels"]
        if field == "ambiguity":
            if lab["ambiguity"] is None:
                continue
            pred = FIELDS["ambiguity"][int(p["ambiguity"][i].argmax())]
            out.append((float(p["ambiguity"][i][0]) if pred == "NONE" else float(p["ambiguity"][i].max()), pred,
                        pred == lab["ambiguity"], pred == "NONE" and lab["ambiguity"] != "NONE", i))
            continue
        gold = lab[field]
        if gold is None:
            continue
        k = int(p[field][i].argmax())
        pred = FIELDS[field][k]
        conf = float(p[field][i][k])
        if field == "meaning":
            # the gold side of the label itself (an entry meaning is a DONE entry, a to_* a question): a bank row's status is
            # not taught, and a meaning read as another money side is a hard zero whatever the status head says
            hz = pred in MONEY and meaning_side(pred) != meaning_side(gold)
        elif field == "payer":
            hz = pred in ("SHOP", "PARTY") and gold in ("SHOP", "PARTY") and pred != gold
        else:
            hz = pred == "DONE" and gold != "DONE"
        out.append((conf, pred, pred == gold, hz and pred != gold, i))
    return out


def risk(field, cls, cfg):
    if field == "meaning" and cls == "none":
        return cfg["target_c"], cfg["limit_c"], "C"
    return cfg["target_a"], cfg["limit_a"], "A"


def choose_threshold(items, target, limit, min_n):
    """Lowest t in GRID with >= min_n accepted rows, share right >= target at t and at every higher cut of >= min_n rows, no
    hard-zero row at or above t, and the Wilson 95% upper bound of the error <= limit; else NOT_REACHED (thresholds doc s.2-6)."""
    stats = []
    for t in GRID:
        acc = [x for x in items if x[0] >= t]
        n = len(acc)
        right = sum(1 for x in acc if x[2])
        hz = sum(1 for x in acc if x[3])
        stats.append((t, n, right, hz))
    for j, (t, n, right, hz) in enumerate(stats):
        if n < min_n:
            break
        if hz or right / n < target or wilson_upper(n - right, n) > limit:
            continue
        if all(rr / nn >= target for _, nn, rr, _ in stats[j:] if nn >= min_n):
            return t
    return NOT_REACHED


BINS = [0.0, 0.3, 0.5, 0.7, 0.8, 0.9, 0.95, 0.98, 0.99, 1.0000001]


def reliability(items):
    lines = []
    for lo, hi in zip(BINS, BINS[1:]):
        b = [x for x in items if lo <= x[0] < hi]
        if not b:
            continue
        right = sum(1 for x in b if x[2])
        mean = sum(x[0] for x in b) / len(b)
        lines.append((lo, min(hi, 1.0), len(b), right, len(b) - right, sum(1 for x in b if x[3]), mean, right / len(b) - mean))
    return lines


# ---------------------------------------------------------------------------------------------------------------------------------
# The run.

class Run:
    def __init__(self, out, cfg, recipe, data_id, crash_after=None):
        self.out, self.cfg, self.recipe, self.data_id = out, cfg, recipe, data_id
        self.done, self.reused, self.crash_after = 0, 0, crash_after
        self.log_lines = []
        (out / "steps").mkdir(exist_ok=True)
        (out / "models").mkdir(exist_ok=True)
        (out / "work").mkdir(exist_ok=True)
        # A kill in the middle of write_atomic leaves NAME.tmp-<pid>: never part of a result, removed so that a resumed run's
        # folder holds exactly what an uninterrupted run's holds.
        for folder in (out, out / "steps", out / "models", out / "work"):
            for p in folder.iterdir():
                if TMP_NAME.search(p.name) and (p.is_file() or p.is_symlink()):
                    p.unlink()

    def log(self, line):
        self.log_lines.append(line)
        print(line)

    def step(self, key, outputs, make):
        """Run [make] -> {relative name: bytes} unless steps/<key>.json says the same recipe and data made files that still match."""
        rec_path = self.out / "steps" / f"{key}.json"
        want = sha256(f"{self.recipe}|{self.data_id}|{key}".encode())
        if rec_path.is_file() and not rec_path.is_symlink():
            try:
                rec = json.loads(rec_path.read_text(encoding="utf-8"))
            except ValueError:
                rec = {}
            files = rec.get("outputs", {})
            if rec.get("config") == want and sorted(files) == sorted(outputs) and all(
                    (self.out / n).is_file() and sha256((self.out / n).read_bytes()) == h for n, h in files.items()):
                self.reused += 1
                return {n: (self.out / n).read_bytes() for n in outputs}
        made = make()
        if sorted(made) != sorted(outputs):
            raise RuntimeError("a step made other files than it declared")
        for n in outputs:
            write_atomic(self.out / n, made[n])
        write_atomic(rec_path, json.dumps({"config": want, "outputs": {n: sha256(made[n]) for n in outputs}},
                                          sort_keys=True, indent=1).encode())
        self.done += 1
        if self.crash_after is not None and self.done >= self.crash_after:
            os._exit(137)   # test hook: a kill with no clean-up, after the step's files and record are on disk
        return made


def version_name(role, kind, recipe, data_id, seed):
    return f"{role}-{kind}-f{FORMAT_VERSION}-r{recipe[:8]}-d{data_id[:8]}-s{seed}"


def label_arrays(rows):
    hard = {}
    for f, classes in FIELDS.items():
        hard[f] = np.array([classes.index(r["labels"][f]) if r["labels"][f] is not None else -1 for r in rows], dtype=np.int64)
    return hard


def oof_fold(seed, group):
    return int(hashlib.sha256(f"oof|{seed}|{group}".encode("utf-8")).hexdigest()[:8], 16) % OOF_FOLDS


def oof_folds(train, seed):
    """The out-of-fold teacher fold of every training row: by FAMILY (M7), so a family is never on both sides of a split."""
    return np.array([oof_fold(seed, r["family"]) for r in train], dtype=np.int64)


def features_sha(X):
    """SHA-256 of a feature matrix (hashed n-grams or dense), kept in each model's header: what the model learnt from, so a run
    whose features were made another way (names not masked, another text rule) is told apart by its model alone."""
    h = hashlib.sha256(f"{type(X).__name__}|{X.n}|{X.dim}|".encode())
    if isinstance(X, Sparse):
        for a in (X.indptr.astype("<i8"), X.indices.astype("<i8"), X.data.astype("<f8")):
            h.update(np.ascontiguousarray(a).tobytes())
    else:
        h.update(np.ascontiguousarray(X.X, dtype="<f8").tobytes())
    return h.hexdigest()


def student_features(rows, names, dim):
    """The student's hashed n-grams of [rows], every listed invented name masked as {NAME} first (as predict does)."""
    return Sparse.from_texts([student_text(r["text"], names) for r in rows], dim)


def oof_split(folds, k):
    """(rows the k-th out-of-fold teacher learns, rows it gives soft labels to): never one row (or group) in both, so a
    training row's soft label always comes from a teacher that never saw it (brief 8.3-8.5)."""
    return np.nonzero(folds != k)[0], np.nonzero(folds == k)[0]


def collect_rows(args, counts):
    """(rows, [(kind, file name, sha256, rows read)]) of the training inputs after every reader's check and finish_rows: the ONE
    row pipeline of `rows` and `train`, so the rows file the leak gate reads is exactly what training learns and measures."""
    if not args.k2 and not args.bank:
        raise Refused("no training input: give --k2 and/or --bank")
    inputs, rows = [], []
    for i, p in enumerate(args.k2 or []):
        data = read_input(p, f"k2 file {i + 1}")
        got = read_k2(data, f"k2 file {i + 1}", counts)
        inputs.append(("k2-sidecar", Path(p).name, sha256(data), len(got)))
        rows += got
    if args.bank:
        banks = [(p, read_input(p, f"bank file {i + 1}")) for i, p in enumerate(args.bank)]
        idx = {}
        if any(_needs_index(data) for _, data in banks):
            src = plain_folder(args.bank_sources or ROOT / "shared/hudhud", "--bank-sources")
            idx = RELABEL.language_index(src)
        for i, (p, data) in enumerate(banks):
            got = read_bank(data, f"bank file {i + 1}", idx, counts, i + 1)
            inputs.append(("bank", Path(p).name, sha256(data), len(got)))
            rows += got
    md = args.measured_dir or ROOT / "shared/src/jvmSharedTest/resources/hudhud"
    return finish_rows(rows, measured_keys(md), counts), inputs


def rows_run(args):
    """`rows`: write the leak-gate additions file of the exact rows `train` would use (C2). Never overwrites; mode 0600; outside
    every git repository or under the repository's build/ (it holds sentences: never a tracked file)."""
    require_g0("rows")
    out = Path(os.path.abspath(os.path.expanduser(args.out_rows)))
    why = path_problem(out)
    if why:
        raise Refused(f"--out-rows: {why}")
    if EV.inside_repo(out) and (ROOT / "build") not in out.parents:
        raise Refused("--out-rows: inside a git repository but not under its build/ folder (the rows file holds sentences)")
    if os.path.lexists(out):
        raise Refused("--out-rows: the file already exists (never overwritten): choose a new name")
    if not out.parent.is_dir():
        raise Refused("--out-rows: its folder does not exist")
    counts = Counter()
    rows, inputs = collect_rows(args, counts)
    data, n = render_rows(rows)
    fd = os.open(out, os.O_WRONLY | os.O_CREAT | os.O_EXCL | getattr(os, "O_NOFOLLOW", 0), 0o600)
    with os.fdopen(fd, "wb") as fh:
        fh.write(data)
    for kind, name, h, k in inputs:
        print(f"input {kind} {name}: {k} rows read, sha256 {h}")
    for k in sorted(counts):
        print(f"  {k}: {counts[k]}")
    print(f"rows file: {n} sentences, sha256 {sha256(data)}")
    print("NEXT: hudhud_cycle.py gate --leak-only --additions <this file> --sealed DIR --reserve DIR, then train with its report")
    return 0


def train_run(args):
    require_g0("train")
    if np is None:
        raise Refused("numpy is not installed (the PC pack's Python has it; CI needs `pip install numpy`)")
    counts = Counter()
    out = Path(os.path.expanduser(args.out))
    why = path_problem(out)
    if why:
        raise Refused(f"--out: {why}")
    if not args.leak_report and not args.dev_only_no_leak_report:
        raise Refused("no --leak-report: write the rows file (`rows`), run `hudhud_cycle.py gate --leak-only --additions ROWS "
                      "--sealed DIR --reserve DIR` on it first (D36e), or say --dev-only-no-leak-report for a dev run that is "
                      "not valid for a gate")
    if args.leak_report and args.dev_only_no_leak_report:
        raise Refused("--leak-report and --dev-only-no-leak-report together: say one")
    leak = []
    for i, p in enumerate(args.leak_report or []):
        data = read_input(p, f"leak report {i + 1}")
        bound, n_said = check_leak_report(data, f"leak report {i + 1}")
        leak.append((Path(p).name, sha256(data), bound, n_said))
    names = ()
    inputs = []          # (kind, file name, sha256, rows kept)
    if args.names:
        nd = read_input(args.names, "--names file")
        names = read_names(nd)
        inputs.append(("names", Path(args.names).name, sha256(nd), len(names)))
    rows, more = collect_rows(args, counts)
    inputs += more
    rows_bytes, rows_lines = render_rows(rows)
    rows_sha = sha256(rows_bytes)
    for i, (_, _, bound, n_said) in enumerate(leak):
        # C2: the report vouches for the rows file it read; these rows must render to exactly that file
        if bound != rows_sha or n_said != rows_lines:
            raise Refused(f"leak report {i + 1}: it was made on other rows than this run's (its additions sha256 or count is "
                          "not the SHA-256 of the rows `rows` writes for these inputs now): write the rows file again and run "
                          "the leak check on it")
    train = [r for r in rows if r["split"] == "train"]
    dev = [r for r in rows if r["split"] == "dev"]
    if len(train) < 2 or len(dev) < 1:
        raise Refused(f"too few rows after the checks (train {len(train)}, dev {len(dev)})")
    guard_label_basis(rows)   # last guard before learning (D25 a)

    cfg = {"features": args.features, "dim": args.dim, "epochs": args.epochs, "batch": 32, "lr": 0.05, "l2": 1e-4,
           "alpha": 0.5, "temperature": 2.0, "oof_folds": OOF_FOLDS, "dev_folds": DEV_FOLDS, "min_n": args.min_n,
           "target_a": args.target_a, "limit_a": args.limit_a, "target_c": args.target_c, "limit_c": args.limit_c,
           "seeds": list(args.seeds), "distilled": list(DISTILLED), "hard_only": list(HARD_ONLY), "format": FORMAT_VERSION,
           "code_sha256": sha256(Path(__file__).read_bytes()), "names_sha256": sha256("\n".join(names).encode())}
    e5 = None
    if args.features == "e5":
        if not args.e5_dir:
            raise Refused("--features e5 needs --e5-dir (the PC pack's models/e5_hf folder)")
        e5 = E5(args.e5_dir)
        cfg["e5_files_sha256"] = e5.files_sha
    recipe = sha256(json.dumps(cfg, sort_keys=True).encode())
    data_id = dataset_id(rows)
    out.mkdir(parents=True, exist_ok=True)
    run_json = json.dumps({"recipe": recipe, "dataset": data_id}, sort_keys=True).encode()
    rj = out / "run.json"
    if rj.exists() and (rj.is_symlink() or rj.read_bytes() != run_json):
        raise Refused("--out already holds another run (another recipe or dataset): choose a new folder (no mixing of runs)")
    write_atomic(rj, run_json)
    run = Run(out, cfg, recipe, data_id, args.test_crash_after)
    run.log(f"rows: train {len(train)}, dev {len(dev)}; label basis: " +
            ", ".join(f"{k} {v}" for k, v in sorted(Counter(r['label_source'] for r in rows).items())))
    for k in sorted(counts):
        run.log(f"  {k}: {counts[k]}")
    run.log(f"recipe {recipe[:12]}, dataset {data_id[:12]}, features {args.features}, seeds {','.join(map(str, args.seeds))}")

    s_train = student_features(train, names, args.dim)
    s_dev = student_features(dev, names, args.dim)
    if e5 is not None:
        def make_feat():
            return {"work/e5-train.f64": e5.embed([surface(r["text"], names) for r in train]).astype("<f8").tobytes(),
                    "work/e5-dev.f64": e5.embed([surface(r["text"], names) for r in dev]).astype("<f8").tobytes()}
        fb = run.step("features-e5", ["work/e5-train.f64", "work/e5-dev.f64"], make_feat)
        t_train = Dense(np.frombuffer(fb["work/e5-train.f64"], dtype="<f8").reshape(len(train), -1).copy())
        t_dev = Dense(np.frombuffer(fb["work/e5-dev.f64"], dtype="<f8").reshape(len(dev), -1).copy())
        t_kind = "e5head"
    else:
        t_train, t_dev, t_kind = s_train, s_dev, "hashhead"
    hard = label_arrays(train)
    teacher_cfg = dict(cfg)
    dev_probs = {"teacher": {}, "student": {}}
    model_files = []
    for seed in args.seeds:
        folds = oof_folds(train, seed)
        soft = {f: np.zeros((len(train), len(FIELDS[f]))) for f in DISTILLED}
        for k in range(OOF_FOLDS):
            idx_in, idx_out = oof_split(folds, k)
            name = f"work/oof-s{seed}-f{k}.f32"

            def make_oof(idx_in=idx_in, idx_out=idx_out, name=name, k=k, seed=seed):
                if len(idx_out) == 0 or len(idx_in) == 0:
                    return {name: b""}
                params = train_heads(t_train.take(idx_in), {f: hard[f][idx_in] for f in FIELDS}, {}, teacher_cfg, seed,
                                     f"teacher-oof-{k}")
                p = predict_probs(t_train.take(idx_out), params, cfg["temperature"])
                return {name: b"".join(np.ascontiguousarray(p[f], dtype="<f4").tobytes() for f in DISTILLED)}
            b = run.step(f"teacher-oof-s{seed}-f{k}", [name], make_oof)[name]
            pos = 0
            for f in DISTILLED:
                c = len(FIELDS[f])
                if len(idx_out):
                    soft[f][idx_out] = np.frombuffer(b, dtype="<f4", count=len(idx_out) * c, offset=pos).reshape(-1, c)
                pos += 4 * len(idx_out) * c
        for role in ("teacher", "student"):
            kind = t_kind if role == "teacher" else "c1hash"
            ver = version_name(role, kind, recipe, data_id, seed)
            mname, pname = f"models/{ver}.hpl", f"work/dev-{role}-s{seed}.f32"

            def make_model(role=role, seed=seed, ver=ver, mname=mname, pname=pname, kind=kind):
                if role == "teacher":
                    params = train_heads(t_train, hard, {}, teacher_cfg, seed, "teacher")
                    xd, xt = t_dev, t_train
                else:
                    params = train_heads(s_train, hard, soft, cfg, seed, "student")
                    xd, xt = s_dev, s_train
                head = {"version": ver, "role": role, "kind": kind, "seed": seed, "recipe": recipe, "dataset": data_id,
                        "train_features_sha256": features_sha(xt),
                        "dim": xd.dim, "features": "hash" if kind != "e5head" else "e5", "hash": {"char": [3, 5], "word": [1, 2],
                        "fn": "crc32-signed", "text": "hudhud_sets.near_key(surface(text))"},
                        "e5": {"prefix": E5_PREFIX, "pool": "mean", "norm": "l2", "max_len": E5_MAX_LEN,
                               "files_sha256": e5.files_sha} if kind == "e5head" else None}
                mb = model_bytes(params, head)
                _, p32 = read_model(mb)      # DEV probabilities from the float32 weights that are shipped, not the float64 ones
                return {mname: mb, pname: probs_bytes(predict_probs(xd, p32))}
            made = run.step(f"{role}-s{seed}", [mname, pname], make_model)
            dev_probs[role][seed] = probs_from(made[pname], len(dev))
            model_files.append((role, seed, ver, mname))
        run.log(f"seed {seed}: teacher and student trained")

    outputs = {}
    for role in ("teacher", "student"):
        thresholds, md_text, tsv = calibrate(dev, dev_probs[role], cfg, role, data_id)
        outputs[f"thresholds-{role}.tsv"] = tsv
        outputs[f"calibration-{role}.md"] = md_text
        for seed in args.seeds:
            m, fields = seed_metrics(dev, dev_probs[role][seed], thresholds)
            fields.update((k, v) for k, v in m.items() if k not in SEED_REPORT_METRICS)
            outputs[f"metrics-{role}-seed{seed}.tsv"] = ("metric\tvalue\n" + "".join(
                f"dev.{k}\t{m[k]}\n" for k in SEED_REPORT_METRICS)).encode()
            outputs[f"fields-{role}-seed{seed}.tsv"] = ("metric\tvalue\n" + "".join(f"dev.{k}\t{v}\n" for k, v in fields.items())).encode()
    outputs["summary.md"] = summary(outputs, args.seeds, data_id, recipe, len(train), len(dev)).encode()
    for name, data in outputs.items():
        write_atomic(out / name, data)
    write_atomic(out / "run.log", ("\n".join(run.log_lines) + "\n").encode())
    print(f"steps run {run.done}, reused {run.reused} (said here only, so a resumed run writes the same bytes)")
    man = manifest(out, inputs, leak, model_files, recipe, data_id, cfg, sorted(outputs) + ["run.log", "run.json"], counts,
                   args.dev_only_no_leak_report, (rows_sha, rows_lines))
    write_atomic(out / "manifest.tsv", man)
    print(f"manifest sha256: {sha256(man)}")
    print("RESULT: TRAINED (dev metrics only; Test A is the judge, opened once at G1)")
    return 0


def _needs_index(data):
    for raw in data.decode("utf-8-sig", "replace").split("\n"):
        if raw.strip() and not raw.startswith("#"):
            cols = raw.split("\t")
            if not (len(cols) >= 3 and cols[0].strip() in RELABEL.ALL_LANGS):
                return True
    return False


def calibrate(dev, probs_by_seed, cfg, role, data_id):
    """Per field and class: the threshold of every seed, the final one (the highest; NOT_REACHED when a seed does not reach it or
    the seeds spread more than 0.2), reliability tables pooled over the seeds and per language, coverage; DEV rows only."""
    seeds = sorted(probs_by_seed)
    L = [f"# Calibration of the {role} (DEV rows only)", "",
         f"dataset {data_id}; DEV rows {len(dev)}; seeds {', '.join(map(str, seeds))}; sealed files read: none; reserve files "
         "read: none. Thresholds are chosen and their coverage measured on the SAME DEV rows (optimistic; DEV is never an "
         "accuracy claim). Method: docs/thresholds-per-field.md sections 2-6.", ""]
    tsv = ["field\tclass\trisk\ttarget\tlimit\tt_accept\tt_clarify\tnot_reached\tunstable\t" +
           "\t".join(f"t_seed{s}" for s in seeds) + "\taccepted_at_t\twrong_at_t\twilson_upper_error\tdefault_today"]
    thresholds = {}
    for field, classes in FIELDS.items():
        per_seed = {s: field_rows(dev, probs_by_seed[s], field) for s in seeds}
        pooled = [x for s in seeds for x in per_seed[s]]
        L += [f"## {field}", "", "Reliability (pooled over the seeds): bin, rows, right, wrong, hard-zero wrong, mean confidence, "
              "gap (share right - mean confidence)", ""]
        L += ["| bin | rows | right | wrong | hard-zero | mean conf | gap |", "|---|---|---|---|---|---|---|"]
        for lo, hi, n, right, wrong, hz, mean, gap in reliability(pooled):
            L.append(f"| {lo:.2f}-{hi:.2f} | {n} | {right} | {wrong} | {hz} | {mean:.3f} | {gap:+.3f} |")
        for lang in PILOT_LANGUAGES:
            sub = [x for x in pooled if dev[x[4]]["language"] == lang]
            if sub:
                right = sum(1 for x in sub if x[2])
                L.append(f"\n{lang}: rows {len(sub)}, right {right}, wrong {len(sub) - right}, "
                         f"hard-zero wrong {sum(1 for x in sub if x[3])}")
        L += ["", "| class | risk | t_accept | t_clarify | per seed | accepted / rows (pooled) | wrong at t | Wilson upper | "
              "hard-zero ids at or above 0.99 |", "|---|---|---|---|---|---|---|---|---|"]
        use = classes if field != "ambiguity" else ("NONE",)
        for cls in use:
            target, limit, rk = risk(field, cls, cfg)
            ts = {s: choose_threshold([x for x in per_seed[s] if x[1] == cls], target, limit, cfg["min_n"]) for s in seeds}
            reached = [t for t in ts.values() if t < NOT_REACHED]
            unstable = bool(reached) and (max(reached) - min(reached) > UNSTABLE_SPREAD)
            final = NOT_REACHED if (len(reached) != len(seeds) or unstable) else max(reached)
            thresholds[(field, cls)] = final
            items = [x for x in pooled if x[1] == cls]
            acc = [x for x in items if x[0] >= final]
            wrong = sum(1 for x in acc if not x[2])
            wu = wilson_upper(wrong, len(acc)) if acc else 1.0
            tcl = t_clarify(items, final, cfg["min_n"], dev)
            sure_wrong = sorted({dev[x[4]]["id"] for x in items if x[0] >= 0.99 and x[3]})
            default = "0.60 (SENSE_SURE)" if field == "meaning" else "- (a rule today)"
            L.append(f"| {cls} | {rk} | {final:.3f} | {tcl:.3f} | " + " ".join(f"{ts[s]:.2f}" for s in seeds) +
                     f" | {len(acc)} / {len(items)} | {wrong} | {wu:.3f} | {', '.join(sure_wrong[:20]) or '-'} |")
            tsv.append("\t".join([field, cls, rk, f"{target}", f"{limit}", f"{final:.3f}", f"{tcl:.3f}",
                                  "yes" if final >= NOT_REACHED else "no", "yes" if unstable else "no"] +
                                 [f"{ts[s]:.3f}" for s in seeds] + [str(len(acc)), str(wrong), f"{wu:.4f}", default]))
        L.append("")
    L += ["## Coverage at the chosen thresholds (decision level, per seed)", "",
          "| seed | rows | accepted | clarify | false accept | false clarify | wrong side (accepted) | false-accept ids |",
          "|---|---|---|---|---|---|---|---|"]
    for s in seeds:
        m, _ = seed_metrics(dev, probs_by_seed[s], thresholds)
        fa_ids = [dev[i]["id"] for i in range(len(dev)) if _is_false_accept(dev[i], probs_by_seed[s], i, thresholds)]
        L.append(f"| {s} | {len(dev)} | {m['correct_accept'] + m['false_accept'] + m['other_accept']} | "
                 f"{m['correct_clarify'] + m['false_clarify']} | {m['false_accept']}/{m['gold_clarify_rows']} | "
                 f"{m['false_clarify']}/{m['gold_accept_rows']} | {m['wrong_side']} | {', '.join(fa_ids[:20]) or '-'} |")
    L += ["", "A threshold may never trade a hard zero for coverage; a zero here does not bound the sealed count (rule of three).", ""]
    return thresholds, ("\n".join(L) + "\n").encode(), ("\n".join(tsv) + "\n").encode()


def t_clarify(items, t_accept, min_n, dev):
    """Lowest t below t_accept whose band [t, t_accept) has >= min_n rows and at least half of them wrong or gold-ambiguous
    (thresholds doc section 3, ASSUMPTION 50%); t_accept itself when no band qualifies. Reported only: predict asks back below t_accept."""
    top = min(t_accept, 1.0000001)
    best = t_accept
    for t in sorted(GRID, reverse=True):
        if t >= top:
            continue
        band = [x for x in items if t <= x[0] < top]
        if len(band) < min_n:
            continue
        warranted = sum(1 for x in band if (not x[2]) or dev[x[4]]["labels"]["ambiguity"] not in (None, "NONE"))
        if warranted * 2 >= len(band):
            best = t
    return best


def _is_false_accept(r, p, i, thresholds):
    exp, _ = gold_of(r)
    return exp == "CLARIFY" and decide(p, i, thresholds)[0] == "ACCEPT"   # an unknown gold (None) is never a false accept


def seed_metrics(dev, p, thresholds):
    m = OrderedDict((k, 0) for k in ("accuracy", "correct_accept", "correct_clarify", "false_accept", "false_clarify",
                                     "wrong_side", "money_false_accept", "other_accept", "gold_accept_rows", "gold_clarify_rows",
                                     "gold_unknown_rows"))
    fields = OrderedDict()
    known = 0
    wrong_raw = 0
    for i, r in enumerate(dev):
        lab = r["labels"]
        exp, gside = gold_of(r)
        if lab["meaning"] is not None:
            known += 1
            pm = FIELDS["meaning"][int(p["meaning"][i].argmax())]
            if pm == lab["meaning"]:
                m["accuracy"] += 1
            elif pm in MONEY and meaning_side(pm) != meaning_side(lab["meaning"]):
                wrong_raw += 1
        if exp is None:
            m["gold_unknown_rows"] += 1
            continue
        dec, meaning, side, _ = decide(p, i, thresholds)
        m["gold_accept_rows" if exp == "ACCEPT" else "gold_clarify_rows"] += 1
        if dec == "ACCEPT":
            if side is not None and side != gside:
                m["wrong_side"] += 1
            if exp == "CLARIFY":
                m["false_accept"] += 1
                if lab["ambiguity"] in EV.MONEY_AMBIGUITIES:
                    m["money_false_accept"] += 1
            elif meaning == lab["meaning"] and side == gside:
                m["correct_accept"] += 1
            else:
                m["other_accept"] += 1
        else:
            m["correct_clarify" if exp == "CLARIFY" else "false_clarify"] += 1
    m["accuracy"] = round(m["accuracy"] / known, 6) if known else 0.0
    for f in FIELDS:
        rs = field_rows(dev, p, f)
        fields[f"{f}_accuracy"] = round(sum(1 for x in rs if x[2]) / len(rs), 6) if rs else 0.0
        fields[f"{f}_rows"] = len(rs)
    fields["wrong_side_at_argmax"] = wrong_raw
    for lang in PILOT_LANGUAGES:
        idx = [i for i, r in enumerate(dev) if r["language"] == lang and r["labels"]["meaning"] is not None]
        ok = sum(1 for i in idx if FIELDS["meaning"][int(p["meaning"][i].argmax())] == dev[i]["labels"]["meaning"])
        fields[f"{lang}:meaning_right"] = ok
        fields[f"{lang}:meaning_rows"] = len(idx)
    return m, fields


def summary(outputs, seeds, data_id, recipe, n_train, n_dev):
    L = ["# Pilot run summary (DEV split only; never an accuracy claim)", "",
         f"recipe {recipe}; dataset {data_id}; train rows {n_train}; DEV rows {n_dev}; seeds {', '.join(map(str, seeds))}.",
         "Hard-zero counts must be 0 under EVERY seed (not on the mean); worst = lowest for accuracy-like, highest for counts.", ""]
    for role in ("teacher", "student"):
        L += [f"## {role}", "", "| metric | mean | worst | per seed |", "|---|---|---|---|"]
        per = {}
        for s in seeds:
            for line in outputs[f"metrics-{role}-seed{s}.tsv"].decode().splitlines()[1:] + \
                    outputs[f"fields-{role}-seed{s}.tsv"].decode().splitlines()[1:]:
                k, v = line.split("\t")
                per.setdefault(k, []).append(float(v))
        for k, vs in per.items():
            higher = k.endswith("accuracy") or k.endswith("_right") or "correct" in k
            worst = min(vs) if higher else max(vs)
            L.append(f"| {k} | {sum(vs) / len(vs):.4f} | {worst:g} | {' '.join(f'{v:g}' for v in vs)} |")
        L.append("")
    return "\n".join(L) + "\n"


def _git_commit():
    try:
        r = subprocess.run(["git", "-C", str(ROOT), "rev-parse", "HEAD"], capture_output=True, text=True, timeout=10)
        return r.stdout.strip() if r.returncode == 0 and re.fullmatch(r"[0-9a-f]{40}", r.stdout.strip()) else "unknown"
    except (OSError, subprocess.SubprocessError):
        return "unknown"


def looser_than_doc(cfg):
    """The names of the calibration settings looser than docs/thresholds-per-field.md's proposal (L3), in a fixed order."""
    out = [k for k in ("target_a", "target_c", "min_n") if cfg[k] < DOC_THRESHOLDS[k]]
    return out + [k for k in ("limit_a", "limit_c") if cfg[k] > DOC_THRESHOLDS[k]]


def manifest(out, inputs, leak, model_files, recipe, data_id, cfg, others, counts, dev_only, rows_bound):
    rows_sha, rows_lines = rows_bound
    L = ["kind\tname\trows\tsha256\tnote"]
    L.append(f"run\trecipe\t-\t{recipe}\tsha256 of the training configuration (code hash included)")
    L.append(f"run\tdataset\t-\t{data_id}\tsha256 of the rows used (id, split, labels, label basis, language, family, text sha256)")
    L.append(f"run\trows file\t{rows_lines}\t{rows_sha}\tsha256 of the rows file `rows` writes for these inputs (the leak report's "
             "additions sha256)")
    L.append(f"run\tseeds\t{len(cfg['seeds'])}\t-\t{','.join(map(str, cfg['seeds']))}")
    L.append(f"run\tcommit\t-\t{_git_commit()}\tthe checkout's HEAD when trained")
    L.append(f"run\tsoftware\t-\t-\tpython {platform.python_version()}, numpy {np.__version__}")
    L.append(f"run\tsealed files read\t0\t-\tnone (training never opens a sealed, reserve or situations file)")
    loose = looser_than_doc(cfg)
    L.append("run\tthresholds\t-\t-\t" + ", ".join(f"{k} {cfg[k]}" for k in ("target_a", "limit_a", "target_c", "limit_c", "min_n"))
             + ("; LOOSER than docs/thresholds-per-field.md in " + ", ".join(loose) if loose else "; as the thresholds doc"))
    if dev_only or not leak:
        L.append("run\tgate validity\t-\t-\tNOT VALID FOR A GATE: dev-only run, no leak report (predict refuses this run)")
    else:
        L.append(f"run\tgate validity\t-\t{rows_sha}\tVALID: leak report clean, sealed and reserve checked, bound to these rows")
    for name, h, bound, n_said in leak:
        L.append(f"leak-report\t{name}\t{n_said}\t{h}\tclean, sealed and reserve checked; bound to rows sha256 {bound}")
    for kind, name, h, n in inputs:
        L.append(f"input\t{name}\t{n}\t{h}\t{kind}")
    for k in sorted(counts):
        L.append(f"count\t{k}\t{counts[k]}\t-\t-")
    try:
        rows = VP.read_list(ROOT / VP.LIST)
        for g in VP.GROUPS:
            paths = [p for gg, p in rows if gg == g]
            if paths:
                L.append(f"version\t{g}\t{len(paths)}\t{VP.group_hash(ROOT, paths)}\tdocs/hudhud-version-parts.tsv (D28)")
    except (OSError, ValueError):
        L.append("version\tguards,parser\t-\t-\tunavailable (no version-parts list here)")
    for role, seed, ver, mname in model_files:
        data = (out / mname).read_bytes()
        L.append(f"model\t{mname}\t{len(data)}\t{sha256(data)}\t{role} seed {seed} version {ver}")
    for name in others:
        data = (out / name).read_bytes()
        L.append(f"output\t{name}\t-\t{sha256(data)}\t-")
    return ("\n".join(L) + "\n").encode()


# ---------------------------------------------------------------------------------------------------------------------------------
# predict

def read_manifest(run_dir, expect):
    """The manifest's rows after the pin (M3, review 2 Dec 2026): its SHA-256 must be the one train printed and the owner kept
    (--expect-manifest-sha256). A manifest edited with its model (both hashes changed together) is refused here, before anything
    of the run is believed."""
    data = read_input(run_dir / "manifest.tsv", "the run's manifest.tsv")
    if not expect or not HEX64.fullmatch(expect.lower()):
        raise Refused("--expect-manifest-sha256 must be the 64-hex SHA-256 train printed as 'manifest sha256' (the pin)")
    if sha256(data) != expect.lower():
        raise Refused("manifest.tsv: its SHA-256 is not the pinned one (--expect-manifest-sha256): the run was changed after "
                      "training, or it is another run; nothing predicted")
    try:
        text = data.decode("utf-8")
    except UnicodeDecodeError:
        raise Refused("manifest.tsv: not valid UTF-8") from None
    rows = [line.split("\t") for line in text.split("\n")[1:] if line]
    if any(len(r) != 5 for r in rows):
        raise Refused("manifest.tsv: a line without its five cells")
    for r in rows:
        if r[0] in ("model", "output") and (not MANIFEST_NAME.fullmatch(r[1]) or ".." in r[1].split("/")):
            raise Refused("manifest.tsv: a file name that would leave the run folder (M2): nothing read")
    return rows


def gate_valid(rows):
    """None when the manifest says the run is valid for a gate (M1): one VALID line, a rows-file line, and at least one leak report,
    every one bound to that rows file; else the reason."""
    validity = [r for r in rows if r[0] == "run" and r[1] == "gate validity"]
    rows_line = [r for r in rows if r[0] == "run" and r[1] == "rows file"]
    leaks = [r for r in rows if r[0] == "leak-report"]
    if len(validity) != 1 or not validity[0][4].startswith("VALID:"):
        return "the run is NOT VALID FOR A GATE (a dev-only run, or no leak report)"
    if len(rows_line) != 1 or not HEX64.fullmatch(rows_line[0][3]) or validity[0][3] != rows_line[0][3]:
        return "the manifest does not name the rows file its validity is bound to"
    if not leaks or any(not r[4].endswith(f"bound to rows sha256 {rows_line[0][3]}") for r in leaks):
        return "a leak report of the run is not bound to the run's rows"
    return None


def thresholds_problem(rows):
    """None when the manifest names the run's calibration settings once and none is looser than docs/thresholds-per-field.md's
    (DOC_THRESHOLDS); else the reason (T1, 4 Dec 2026). The settings are read from their numbers, not from the note's words, and a
    manifest without them is refused (fail closed)."""
    lines = [r for r in rows if r[0] == "run" and r[1] == "thresholds"]
    if len(lines) != 1:
        return "the manifest does not name the run's calibration settings once"
    m = THRESHOLDS_NOTE.match(lines[0][4])
    if not m:
        return "the manifest's calibration settings cannot be read"
    try:
        cfg = dict(zip(("target_a", "limit_a", "target_c", "limit_c", "min_n"), (float(x) for x in m.groups())))
    except ValueError:
        return "the manifest's calibration settings cannot be read"
    if not all(math.isfinite(v) for v in cfg.values()):
        return "the manifest's calibration settings cannot be read"
    loose = looser_than_doc(cfg)
    if loose and not LOOSER_RUNS_OK:
        return ("the run was calibrated looser than docs/thresholds-per-field.md in " + ", ".join(loose)
                + " (a dev run; retrain at the doc's targets and limits)")
    return None


def verify_file(run_dir, name, want):
    """The bytes of the run's file [name] when its SHA-256 is the manifest's; read with the custody checks (no link, one name)."""
    data = read_input(run_dir / name, name, measured_ok=True)
    if sha256(data) != want:
        raise Refused(f"{name}: its SHA-256 is not the one in manifest.tsv (changed after training): nothing predicted")
    return data


def read_thresholds(data):
    """{(field, class): t_accept} of a thresholds file (L5, review 2 Dec 2026): every class decide() reads is there exactly once,
    each a finite number in [0.30, 1.01] (1.01 = NOT REACHED); anything else refuses (a missing class read as "never accept"
    silently, a NaN compared False and accepted everything)."""
    try:
        lines = [line for line in data.decode("utf-8").split("\n") if line.strip()]
    except UnicodeDecodeError:
        raise Refused("the thresholds file is not valid UTF-8") from None
    head = lines[0].split("\t") if lines else []
    if not {"field", "class", "t_accept"} <= set(head):
        raise Refused("the thresholds file lacks its field, class or t_accept column")
    out = {}
    for line in lines[1:]:
        cells = line.split("\t")
        if len(cells) != len(head):
            raise Refused("a thresholds line has another number of cells than its header")
        c = dict(zip(head, cells))
        k = (c["field"], c["class"])
        try:
            t = float(c["t_accept"])
        except ValueError:
            raise Refused("a threshold is not a number") from None
        if k in out or not GRID[0] <= t <= NOT_REACHED:   # NaN and infinity fail the range too
            raise Refused("a threshold is twice in the file, or not a number from 0.30 to 1.01")
        out[k] = t
    want = {(f, c) for f, cs in FIELDS.items() for c in (cs if f != "ambiguity" else ("NONE",))}
    if set(out) != want:
        raise Refused("the thresholds file does not hold exactly the classes the decision reads")
    return out


def refuse_existing(out_dir, names):
    """Refuse before anything is made when any output name is already taken (a file, a link or a folder): a run's predictions
    are never overwritten and never mixed with an earlier run's."""
    for name in names:
        if os.path.lexists(out_dir / name):
            raise Refused("an output file already exists in --out-dir (predictions are never overwritten): nothing written")


def spent_dir():
    return Path(SPENT_DIR) if SPENT_DIR is not None else Path.home() / ".hudhud-spent-exams"


def spend(in_hash, note):
    """Create the input's spent marker (M1): <spent folder>/<input sha256>.spent, created exclusively and never replaced. An input
    whose marker exists is refused: an exam is opened once (D39: a second attempt is a fresh exam, never this one again)."""
    d = spent_dir()
    if link_problem(d):
        raise Refused("the spent-exams folder has a symbolic link in its path: refused")
    d.mkdir(mode=0o700, parents=True, exist_ok=True)
    try:
        fd = os.open(d / f"{in_hash}.spent", os.O_WRONLY | os.O_CREAT | os.O_EXCL | getattr(os, "O_NOFOLLOW", 0), 0o600)
    except FileExistsError:
        raise Refused("this input was already predicted once (its SHA-256 has a spent marker): an exam is opened once; a second "
                      "attempt is a fresh exam (D39). Nothing predicted") from None
    with os.fdopen(fd, "w", encoding="utf-8") as fh:
        fh.write(note)


def predict_run(args):
    require_g0("predict")
    if np is None:
        raise Refused("numpy is not installed")
    if args.side_vocab not in SIDE_VOCABS:
        raise Refused("--side-vocab must be schema (the gold side vocabulary is still OPEN: exporter design section 6)")
    # 1. The run, all of it, BEFORE the input is opened (M1): the pin, validity, every file it will use, the names list.
    why = link_problem(args.run)
    if why:
        raise Refused(f"--run: {why}")
    run_dir = Path(os.path.abspath(os.path.expanduser(args.run)))
    man = read_manifest(run_dir, args.expect_manifest_sha256)
    why = gate_valid(man)
    if why:
        raise Refused(f"{why}: predict never spends an exam on it; train with a leak report bound to the rows")
    why = thresholds_problem(man)
    if why:
        raise Refused(f"{why}: predict never spends an exam on it")
    trained_inputs = {r[3] for r in man if r[0] in ("input", "leak-report")} | \
        {r[3] for r in man if r[0] == "run" and r[1] == "rows file"}
    roles = ("teacher", "student") if args.role == "both" else (args.role,)
    models = [r for r in man if r[0] == "model" and r[4].split(" ")[0] in roles]
    outputs = {r[1]: r[3] for r in man if r[0] == "output"}
    if {r[4].split(" ")[0] for r in models} != set(roles):
        raise Refused(f"the run's manifest lacks a model of the role(s) asked ({', '.join(roles)})")
    thresholds = {}
    for role in roles:
        tname = f"thresholds-{role}.tsv"
        if tname not in outputs:
            raise Refused("the run's manifest lists no thresholds file")
        thresholds[role] = (read_thresholds(verify_file(run_dir, tname, outputs[tname])), outputs[tname])
    params = []
    for r in models:
        head, p = read_model(verify_file(run_dir, r[1], r[3]))
        params.append((r[4].split(" ")[0], head, p))
    # L2 (review 2 Dec 2026): the names masked at predict time are the run's own list (another list, or none, read other words
    # as names than training did: the model was scored on another input than it learnt)
    run_names = [r for r in man if r[0] == "input" and r[4] == "names"]
    names = ()
    if run_names and not args.names:
        raise Refused("the run was trained with a names list: give the same --names file (its SHA-256 is checked)")
    if args.names:
        nd = read_input(args.names, "--names file")
        if not run_names or sha256(nd) != run_names[0][3]:
            raise Refused("--names is not the names list this run was trained with (SHA-256 differs, or the run had none)")
        names = read_names(nd)
    e5 = None
    if any(h["features"] == "e5" for _, h, _ in params):
        if not args.e5_dir:
            raise Refused("the teacher was trained on e5: give --e5-dir (the same folder; its hash is checked)")
        e5 = E5(args.e5_dir)
        for _, h, _ in params:
            if h["features"] == "e5" and (h.get("e5") or {}).get("files_sha256") != e5.files_sha:
                raise Refused("--e5-dir is not the model folder the teacher was trained on (its files' SHA-256 differ): "
                              "nothing predicted")
    vocab = SIDE_VOCABS[args.side_vocab]
    # 2. Where the predictions go: outside every repository, no link, no name taken.
    why = link_problem(args.out_dir)
    if why:
        raise Refused(f"--out-dir: {why}")
    out_dir = Path(os.path.abspath(os.path.expanduser(args.out_dir)))
    EV.refuse_inside_repo(out_dir, "--out-dir")
    if not out_dir.is_dir():
        raise Refused("--out-dir does not exist")
    refuse_existing(out_dir, [f"{kind}-{head['version']}.tsv" for _, head, _ in params
                              for kind in (("PREDICTIONS", "OUTCOMES") if args.outcomes else ("PREDICTIONS",))])
    # 3. Only now the input: read as the evaluator reads it, checked, then spent before anything is predicted.
    why = link_problem(args.input)
    if why:
        raise Refused(f"input file: {why}")
    EV.refuse_inside_repo(args.input, "input file")
    data = EV.read_bytes(args.input, "input file")
    in_hash = sha256(data)
    if args.expect_sha256 and args.expect_sha256.lower() != in_hash:
        raise Refused("the input file's SHA-256 is not the expected one: nothing predicted")
    if in_hash in trained_inputs:
        raise Refused("the input file is one of this run's training inputs (same SHA-256): a model is never scored on its own data")
    _, table = EV.read_table(None, ("id", "sentence"), "input file", data)
    ids, texts, seen = [], [], set()
    for n, r in table:
        if not EV.ID_LIKE.fullmatch(r["id"]):
            raise Refused(f"input file:{n}: id is not an id-like value; it is not echoed")
        if r["id"] in seen:
            raise Refused(f"input file:{n}: duplicate id")
        seen.add(r["id"])
        ids.append(r["id"])
        texts.append(r["sentence"])
    if not ids:
        raise Refused("input file: no rows")
    spend(in_hash, f"input sha256\t{in_hash}\nmanifest sha256\t{args.expect_manifest_sha256.lower()}\n"
                   f"roles\t{','.join(roles)}\nrows\t{len(ids)}\n")
    pending, said = [], []
    print(f"input file sha256: {in_hash}; rows {len(ids)}; spent (a marker is kept: it is never predicted again)")
    for role, head, p in params:
        if head["features"] == "e5":
            X = Dense(e5.embed([surface(t, names) for t in texts]))
        else:
            X = Sparse.from_texts([student_text(t, names) for t in texts], head["dim"])
        probs = predict_probs(X, p)
        rows = HP.Rows()
        outcome_lines = ["id\toutcome\tmeaning\tside\tamount\tperson\twhy"]
        for i, rid in enumerate(ids):
            dec, meaning, side, why = decide(probs, i, thresholds[role][0], vocab)
            rows.append({"id": rid, "outcome": dec, "n": i + 2, "meaning": meaning or "", "side": side or "", "amount": "",
                         "person": "", "product": ""})
            outcome_lines.append("\t".join([rid, dec, meaning or "-", side or "-", "-", "-", why]))
        out_rows, counts = HP.convert(rows)
        out_bytes = HP.render(out_rows)
        HP.verify_with_evaluator(out_bytes, out_rows)
        pending.append((f"PREDICTIONS-{head['version']}.tsv", out_bytes))
        if args.outcomes:
            pending.append((f"OUTCOMES-{head['version']}.tsv", ("\n".join(outcome_lines) + "\n").encode()))
        said.append(f"{head['version']}: " + ", ".join(f"{d} {n}" for d, n in counts["decision"].items()))
    # Every file is made and verified before the first is written, so a refusal leaves no partial set of seeds behind;
    # hudhud_predictions.write_new still refuses a name that appeared meanwhile (never overwritten, mode 0600).
    for name, data in pending:
        HP.write_new(out_dir / name, data)
    for line in said:
        print(line)
    for name, data in pending:
        print(f"{name} sha256: {sha256(data)}")
    for role in roles:
        print(f"thresholds-{role} sha256: {thresholds[role][1]}")
    print("RESULT: PREDICTED")
    return 0


# ---------------------------------------------------------------------------------------------------------------------------------

def parse(argv):
    ap = argparse.ArgumentParser(prog="hudhud_train_pilot.py", add_help=True)
    sub = ap.add_subparsers(dest="cmd", required=True)
    for name in ("rows", "train"):
        r = sub.add_parser(name)
        r.add_argument("--k2", action="append")
        r.add_argument("--bank", action="append")
        r.add_argument("--measured-dir")
        r.add_argument("--bank-sources")
        if name == "rows":
            r.add_argument("--out-rows", required=True)
    t = sub.choices["train"]
    t.add_argument("--out", required=True)
    t.add_argument("--leak-report", action="append")
    t.add_argument("--dev-only-no-leak-report", action="store_true")
    t.add_argument("--features", choices=("e5", "hash"), default="e5")
    t.add_argument("--e5-dir")
    t.add_argument("--seeds", default=",".join(map(str, DEFAULT_SEEDS)))
    t.add_argument("--names")
    t.add_argument("--dim", type=int, default=16384)
    t.add_argument("--epochs", type=int, default=30)
    t.add_argument("--min-n", type=int, default=20)
    t.add_argument("--target-a", type=float, default=0.98)
    t.add_argument("--limit-a", type=float, default=0.01)
    t.add_argument("--target-c", type=float, default=0.95)
    t.add_argument("--limit-c", type=float, default=0.05)
    t.add_argument("--test-crash-after", type=int, help=argparse.SUPPRESS)
    p = sub.add_parser("predict")
    p.add_argument("--run", required=True)
    p.add_argument("--expect-manifest-sha256", required=True)
    p.add_argument("--input", required=True)
    p.add_argument("--out-dir", required=True)
    p.add_argument("--side-vocab", required=True)
    p.add_argument("--role", choices=("both", "student", "teacher"), default="both")
    p.add_argument("--expect-sha256")
    p.add_argument("--names")
    p.add_argument("--e5-dir")
    p.add_argument("--outcomes", action="store_true")
    a = ap.parse_args(argv)
    if a.cmd == "train":
        try:
            a.seeds = [int(s) for s in a.seeds.split(",") if s.strip()]
        except ValueError:
            raise Refused("--seeds is a comma list of whole numbers") from None
        if len(a.seeds) != 5 or len(set(a.seeds)) != 5:
            raise Refused("exactly 5 different seeds (brief C11)")
        if not (8 <= a.dim <= 1 << 20) or a.epochs < 1 or a.min_n < 1:
            raise Refused("--dim, --epochs or --min-n out of range")
        # L3 (review 2 Dec 2026): a target of 0 or a limit of 1 makes its check say yes to everything; such a run is refused,
        # and one looser than the thresholds doc says so in its manifest (looser_than_doc)
        for k in ("target_a", "target_c"):
            if not (math.isfinite(getattr(a, k)) and 0.5 <= getattr(a, k) <= 1.0):
                raise Refused(f"--{k.replace('_', '-')} must be from 0.5 to 1.0")
        for k in ("limit_a", "limit_c"):
            if not (math.isfinite(getattr(a, k)) and 0.0 < getattr(a, k) < 0.5):
                raise Refused(f"--{k.replace('_', '-')} must be above 0 and below 0.5")
    return a


# The evaluator is loaded twice (here, and by hudhud_predictions.py for itself): each copy has its own Refused class.
REFUSALS = (Refused, EV.Refused, HP.Refused)


def main(argv):
    switch_off_network()
    try:
        args = parse(argv)
        return {"rows": rows_run, "train": train_run, "predict": predict_run}[args.cmd](args)
    except SystemExit as e:   # argparse usage error: its own message names options only
        return 2 if e.code else 0
    except REFUSALS as e:
        print(f"hudhud_train_pilot: refused: {e}", file=sys.stderr)
        print("RESULT: REFUSED (exit 2)", file=sys.stderr)
        return 2
    except Exception as e:   # never a traceback: it could hold a cell
        print(f"hudhud_train_pilot: refused: internal error ({type(e).__name__}); nothing more was written", file=sys.stderr)
        print("RESULT: REFUSED (exit 2)", file=sys.stderr)
        return 2


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
