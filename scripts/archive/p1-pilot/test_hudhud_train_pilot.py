#!/usr/bin/env python3
"""Tests of scripts/hudhud_train_pilot.py (2 Dec 2026, rewritten after the review of the same day). Stdlib unittest + numpy;
INVENTED rows only, in temporary folders outside the repository; hashed n-gram features and tiny models (no e5, no network, no
download). Every sentence carries the marker "zqxcanary" so that a test can prove no sentence reaches any output file, log, stdout
or stderr. The names in the fixtures (Bilal, Kashif) are invented (D46 (3)).

    python3 -I scripts/test_hudhud_train_pilot.py

HUDHUD_TRAIN_PILOT_UNDER_TEST=<path to a copy of the trainer> points the same tests at a planted-bug copy (the mutation proof;
the copy must sit in a copy of scripts/ so its sibling modules load).

THRESHOLDS ARE TIGHT ON PURPOSE (review 2 Dec 2026: 17 of 18 planted bugs lived because the fixtures used target 0.5 and limit
1.0, so the Wilson limit, the hard-zero rule and most of decide()'s cuts never decided anything). The end-to-end fixture uses
target 0.9 / limit 0.4 and min-n 4; every unit test of a cut sits on both sides of it (one row, one 0.01 either way).
"""
import contextlib
import importlib.util
import io
import os
import re
import shutil
import socket
import stat
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(os.environ.get("HUDHUD_TRAIN_PILOT_UNDER_TEST") or Path(__file__).resolve().parent / "hudhud_train_pilot.py")
SCRIPTS = SCRIPT.parent
spec = importlib.util.spec_from_file_location("hudhud_train_pilot_ut", SCRIPT)
tp = importlib.util.module_from_spec(spec)
spec.loader.exec_module(tp)
# T1 (4 Dec 2026): every fixture here is invented; the trainer refuses real runs before the G0 signature (class G0Gate holds it)
tp.G0_FIXTURE_RUN_OK = True
np = tp.np
if np is None:
    print("numpy is not installed: the pilot trainer's tests cannot run (pip install numpy)")
    sys.exit(1)

CANARY = b"zqxcanary"
FILLERS = ["zqxcanary", "zqxcanary bhai", "zqxcanary jee", "aaj zqxcanary", "zqxcanary please", "abhi zqxcanary",
           "zqxcanary ok", "zqxcanary yaar"]
# frame id, language, template, meaning, payer, status, ambiguity, validation?
FRAMES = [
    ("G1", "ur-Latn", "{NAME} ko {A} diye {F}", "entry_gave", "SHOP", "DONE", "NONE", 0),
    ("G2", "ur-Latn", "{NAME} ko {A} rupay de diye {F}", "entry_gave", "SHOP", "DONE", "NONE", 0),
    ("G3", "en", "gave {NAME} {A} rupees {F}", "entry_gave", "SHOP", "DONE", "NONE", 0),
    ("G4", "en", "i gave {NAME} {A} rupees {F}", "entry_gave", "SHOP", "DONE", "NONE", 1),
    ("G5", "ur-Latn", "Kashif ko {A} rupay bheje {F}", "entry_gave", "SHOP", "DONE", "NONE", 0),   # an invented name, masked
    ("G6", "en", "gave {NAME} {A} rupees {F}", "entry_gave", "SHOP", "DONE", "NONE", 0),   # G3's sentences again: one line each
    ("R1", "ur-Latn", "{NAME} ne {A} diye {F}", "entry_got", "PARTY", "DONE", "NONE", 0),
    ("R2", "ur-Latn", "{NAME} se {A} mil gaye {F}", "entry_got", "PARTY", "DONE", "NONE", 0),
    ("R3", "en", "got {A} from {NAME} {F}", "entry_got", "PARTY", "DONE", "NONE", 0),
    ("R4", "en", "got {A} rupees from {NAME} {F}", "entry_got", "PARTY", "DONE", "NONE", 1),
    ("T1", "ur-Latn", "mujhe kitne paise lene hain {F}", "to_get", "NONE", "QUESTION", "NONE", 0),
    ("T2", "en", "how much do customers owe me {F}", "to_get", "NONE", "QUESTION", "NONE", 0),
    ("T3", "ur-Latn", "mujhe kitne paise lene hain abhi tak {F}", "to_get", "NONE", "QUESTION", "NONE", 1),
    ("D1", "ur-Latn", "mujhe kitna dena hai {F}", "to_give", "NONE", "QUESTION", "NONE", 0),
    ("D2", "en", "how much do i owe suppliers {F}", "to_give", "NONE", "QUESTION", "NONE", 0),
    ("D3", "ur-Latn", "mujhe kitna paisa dena hai {F}", "to_give", "NONE", "QUESTION", "NONE", 1),
    ("F1", "ur-Latn", "{NAME} kal {A} dega {F}", "none", "PARTY", "FUTURE", "NONE", 0),
    ("F2", "ur-Latn", "{NAME} kal {A} de dega {F}", "none", "PARTY", "FUTURE", "NONE", 1),
    ("N1", "ur-Latn", "{NAME} ne {A} nahi diye {F}", "none", "PARTY", "NEGATED", "NONE", 0),
    ("N2", "ur-Latn", "{NAME} ne {A} abhi nahi diye {F}", "none", "PARTY", "NEGATED", "NONE", 1),
    ("A1", "ur-Latn", "{NAME} {NAME} ko diye {F}", "?", "?", "DONE", "PAYER_PAYEE", 0),
    ("A2", "ur-Latn", "{NAME} ne {A} ya {A} diye {F}", "entry_got", "PARTY", "DONE", "AMOUNT", 0),
    ("A3", "ur-Latn", "{NAME} ne {A} dollar de diye {F}", "entry_got", "PARTY", "DONE", "CURRENCY", 1),
    ("A4", "ur-Latn", "{NAME} ne {A} dollar diye {F}", "entry_got", "PARTY", "DONE", "CURRENCY", 0),
    ("F3", "en", "{NAME} will pay {A} tomorrow {F}", "none", "PARTY", "FUTURE", "NONE", 0),
    ("N3", "en", "{NAME} did not pay {A} {F}", "none", "PARTY", "NEGATED", "NONE", 0),
    ("S1", "en", "what is the weather today {F}", "weather_talk", "NONE", "QUESTION", "NONE", 0),
]
K2_HEAD = ["id", "language", "script", "task", "status", "family", "angle", "noise", "trade", "country", "source_kind", "rights_id",
           "frame_id", "generator_version", "situation", "bucket", "expected", "meaning", "payer", "payee", "transaction_status",
           "ambiguity", "cash_direction", "currency", "party", "amount", "pair_id", "noise_ops", "seed", "text_sha256", "text_raw",
           "text_key", "amount_first", "amount_form", "goods", "when", "channel", "split", "file", "frame_family", "parent_id",
           "form_row", "window", "unit"]
BANK = [
    "ur-Latn\tentry_gave\t{NAME} ko 700 rupay diye dost zqxcanary",
    "ur-Latn\tentry_gave\t{NAME} ko 800 diye jaldi zqxcanary",
    "ur-Latn\tentry_got\t{NAME} ne 300 jama karaye zqxcanary",
    "ur-Latn\tentry_got\t{NAME} ne 900 diye shukriya zqxcanary",
    "en\tto_get\thow much do customers owe me in total zqxcanary",
    "en\tto_give\thow much do i owe suppliers in total zqxcanary",
    "ur-Latn\tentry_got\t{NAME} ko 650 diye galat zqxcanary",        # DISAGREE: the rule reads entry_gave
    "ur-Latn\tentry_got\t{NAME} ne 500 nahi diye cue zqxcanary",      # AGREE but a negation cue: status not ruled
    "ur-Latn\twho_are_you\taap kaun ho zqxcanary",                    # not a pilot meaning
    "entry_gave\t{NAME} ko 400 diye bina zaban zqxcanary",            # two columns, no language source: dropped
    "ur-Latn\tentry_gave\t{NAME} ko 450 diye heldout wala zqxcanary",  # also in the measured heldout set: dropped
]
# The measured sets in their real shapes (scripts/hudhud_sets.py records()): the sentence is NOT the last column of the owner
# and review sets.
MEASURED = {
    "heldout": "ur-Latn\tentry_gave\t{NAME} ko 450 diye heldout wala zqxcanary\n",
    "owner_set": "A001\tek aur jumla zqxcanary\tko diye|ne diye\n",
    "owner_1000": "A0001\tdoosra jumla zqxcanary\t3\treading zqxcanary three\n",
    "review_d": "ur-Latn\tOK\tteesra jumla zqxcanary\t\treading zqxcanary d\n",
    "review_o": "ur-Latn\tNOT_YET\tchautha jumla zqxcanary\tpehle wala jumla zqxcanary\treading zqxcanary o\n",
}
PROTECTED_OK = "protected sets: sealed checked; reserve checked"
TIGHT = {"target_a": 0.9, "limit_a": 0.4, "target_c": 0.9, "limit_c": 0.4, "min_n": 4}
FAST = ["--features", "hash", "--dim", "1024", "--epochs", "20", "--min-n", str(TIGHT["min_n"]),
        "--target-a", str(TIGHT["target_a"]), "--limit-a", str(TIGHT["limit_a"]),
        "--target-c", str(TIGHT["target_c"]), "--limit-c", str(TIGHT["limit_c"])]


def k2_rows(frames=FRAMES, extra=None, head=K2_HEAD):
    lines = ["\t".join(head)]
    for fid, lang, tpl, meaning, payer, status, amb, val in frames:
        for k, f in enumerate(FILLERS):
            text = tpl.replace("{A}", str(100 * (k + 1))).replace("{F}", f)
            rec = {c: "" for c in head}
            rec.update({"id": f"k2-{fid}-{k:03d}", "language": lang, "script": "Latn", "task": "money_direction",
                        "status": "unreviewed", "source_kind": "K2", "rights_id": "RS-36", "frame_id": fid,
                        "generator_version": "k2-gen-1", "situation": f"sit-{fid}", "bucket": "bank", "meaning": meaning,
                        "payer": payer, "transaction_status": status, "ambiguity": amb, "text_raw": text,
                        "split": "validation" if val else "train", "file": "additions", "frame_family": fid})
            if extra:
                extra(rec)
            lines.append("\t".join(rec[c] for c in head))
    return "\n".join(lines) + "\n"


def write(path, text):
    path = Path(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding="utf-8")
    return path


def run(argv):
    out, err = io.StringIO(), io.StringIO()
    with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
        code = tp.main(argv)
    return code, out.getvalue(), err.getvalue()


# T1 (4 Dec 2026): a test that needs the trainer in its own process (a kill) runs it through this, which imports the program and
# sets the fixtures' G0 switch on that copy; the command line itself stays gated (G0Gate).
CHILD = ("import importlib.util, sys; s = importlib.util.spec_from_file_location('tp_child', sys.argv[1]); "
         "m = importlib.util.module_from_spec(s); s.loader.exec_module(m); m.G0_FIXTURE_RUN_OK = True; sys.exit(m.main(sys.argv[2:]))")


def child(argv):
    return subprocess.run([sys.executable, "-I", "-c", CHILD, str(SCRIPT)] + list(argv), capture_output=True, text=True)


def rows_args(inp, out_rows):
    return ["rows", "--out-rows", str(out_rows), "--k2", str(inp["k2"]), "--bank", str(inp["bank"]),
            "--measured-dir", str(inp["measured"]), "--bank-sources", str(inp["sources"])]


def leak_text(sha, n, extra=(), near=0, protected=PROTECTED_OK, bound=True):
    """What `hudhud_cycle.py gate --leak-only` writes for a clean check of the rows file (with the `additions sha256` line)."""
    lines = [f"leak-only: {n} sentences from rows.tsv; near-duplicates of measured, sealed or reserve sentences: {near}"]
    lines += [f"additions sha256: {sha}"] if bound else []
    lines += [protected] + list(extra) + ["leak check clean"]
    return "\n".join(lines) + "\n"


def bind(inp, d, name="gate-leak-only.txt"):
    """The rows file of [inp] (written by `rows`) and a clean leak report bound to it: (report path, rows file, sha, lines)."""
    d = Path(d)
    k = 1
    while (d / f"rows-{k}.tsv").exists():
        k += 1
    rows_file = d / f"rows-{k}.tsv"
    code, so, err = run(rows_args(inp, rows_file))
    assert code == 0, err
    data = rows_file.read_bytes()
    n = data.count(b"\n")
    return write(d / "in" / name, leak_text(tp.sha256(data), n)), rows_file, tp.sha256(data), n


def make_inputs(d):
    d = Path(d)
    k2 = write(d / "in" / "k2-sidecar.tsv", k2_rows())
    bank = write(d / "in" / "bank.tsv", "\n".join(BANK) + "\n")
    md = d / "measured"
    for name, text in MEASURED.items():
        write(md / f"{name}.tsv", text)
    src = d / "sources"
    src.mkdir()
    names = write(d / "in" / "names.txt", "Bilal\nKashif\n")
    inp = {"k2": k2, "bank": bank, "measured": md, "sources": src, "names": names}
    inp["leak"] = bind(inp, d)[0]
    return inp


def train_args(inp, out, seeds=None, more=()):
    a = ["train", "--out", str(out), "--k2", str(inp["k2"]), "--bank", str(inp["bank"]), "--leak-report", str(inp["leak"]),
         "--measured-dir", str(inp["measured"]), "--bank-sources", str(inp["sources"]), "--names", str(inp["names"])] + FAST
    if seeds:
        a += ["--seeds", seeds]
    return a + list(more)


def without_leak(a):
    i = a.index("--leak-report")
    return a[:i] + a[i + 2:] + ["--dev-only-no-leak-report"]


def manifest_sha(stdout):
    return next(l.split()[-1] for l in stdout.splitlines() if l.startswith("manifest sha256: "))


def tree(root):
    """Every file's bytes; the manifest's `run<TAB>commit` line is set aside (the checkout's HEAD can move between two runs)."""
    root = Path(root)
    out = {p.relative_to(root).as_posix(): p.read_bytes() for p in sorted(root.rglob("*")) if p.is_file()}
    if "manifest.tsv" in out:
        out["manifest.tsv"] = b"\n".join(l for l in out["manifest.tsv"].split(b"\n") if not l.startswith(b"run\tcommit\t"))
    return out


def dev_train_rows(inp, names=False):
    counts = tp.Counter()
    rows = tp.read_k2(inp["k2"].read_bytes(), "k2", counts) + tp.read_bank(inp["bank"].read_bytes(), "bank", {}, counts, 1)
    return tp.finish_rows(rows, tp.measured_keys(inp["measured"]), counts), counts


def row(i, text, split="train", meaning="entry_gave", group=None, origin="k2", **labels):
    lab = {"meaning": meaning, "payer": tp.ENTRY_PAYER.get(meaning, "NONE"), "status": "DONE" if meaning in tp.ENTRY_PAYER
           else "QUESTION", "ambiguity": "NONE"}
    lab.update(labels)
    return {"id": f"r{i}", "text": text, "split": split, "origin": origin, "language": "ur-Latn", "label_source": "owner",
            "source": "claude-input", "group": group or f"k2:X{i}", "labels": lab}


GOLD = [("p01", "ur-Latn", "Bilal ko 400 diye zqxcanary", "entry_gave", "Bilal", "400", "OUT", "NONE"),
        ("p02", "ur-Latn", "Kashif ne 300 diye zqxcanary", "entry_got", "Kashif", "300", "IN", "NONE"),
        ("p03", "en", "how much do customers owe me now zqxcanary", "to_get", "-", "-", "TO_GET", "NONE"),
        ("p04", "ur-Latn", "mujhe kitna dena hai abhi zqxcanary", "to_give", "-", "-", "TO_GIVE", "NONE"),
        ("p05", "ur-Latn", "Bilal Kashif ko diye zqxcanary", "-", "-", "-", "-", "PAYER_PAYEE"),
        ("p06", "en", "Kashif gave 20 dollars zqxcanary", "-", "Kashif", "-", "-", "CURRENCY")]


def gold_file(d, name="exam.tsv", extra=""):
    lines = ["id\tlanguage\tsentence\tmeaning\tperson\tamount\tside\tambiguity"] + ["\t".join(g) for g in GOLD]
    return write(Path(d) / name, "\n".join(lines) + "\n" + extra)


def probs_of(**want):
    """One row's probability arrays: field=(class, confidence); the other classes share what is left."""
    p = {}
    for f, classes in tp.FIELDS.items():
        cls, conf = want.get(f, (classes[0] if f != "ambiguity" else "NONE", 0.97))
        a = np.full((1, len(classes)), (1.0 - conf) / (len(classes) - 1))
        a[0, classes.index(cls)] = conf
        p[f] = a
    return p


ALL_CLASSES = [(f, c) for f, cs in tp.FIELDS.items() for c in (cs if f != "ambiguity" else ("NONE",))]


_SHARED = {}


def tearDownModule():
    if "tmp" in _SHARED:
        shutil.rmtree(_SHARED["tmp"], ignore_errors=True)


class Trained(unittest.TestCase):
    """One run, trained once for the whole module, for the tests below that only read it (each writes in its own folder)."""

    @classmethod
    def setUpClass(cls):
        if not _SHARED:
            tmp = Path(tempfile.mkdtemp(prefix="pilot-ut-"))
            inp = make_inputs(tmp)
            code, so, err = run(train_args(inp, tmp / "run1"))
            assert code == 0, err
            _SHARED.update(tmp=tmp, inp=inp, stdout=so, stderr=err)
        cls.tmp, cls.inp, cls.out = _SHARED["tmp"], _SHARED["inp"], _SHARED["tmp"] / "run1"
        cls.stdout, cls.stderr = _SHARED["stdout"], _SHARED["stderr"]
        cls.pin = manifest_sha(cls.stdout)


class Determinism(Trained):
    def test_same_seed_gives_identical_files(self):
        out2 = self.tmp / "run-again"
        code, _, err = run(train_args(self.inp, out2))
        self.assertEqual(code, 0, err)
        a, b = tree(self.out), tree(out2)
        self.assertEqual(sorted(a), sorted(b))
        for name in a:
            self.assertEqual(a[name], b[name], name)

    def test_other_seeds_give_other_weights(self):
        out3 = self.tmp / "run-seeds"
        code, _, err = run(train_args(self.inp, out3, seeds="318,319,320,321,322"))
        self.assertEqual(code, 0, err)
        mine = sorted((self.out / "models").glob("student-*-s313.hpl"))[0]
        other = sorted((out3 / "models").glob("student-*-s318.hpl"))[0]
        _, pa = tp.read_model(mine.read_bytes())
        _, pb = tp.read_model(other.read_bytes())
        self.assertFalse(np.array_equal(pa["meaning"][0], pb["meaning"][0]))

    def test_five_seeds_each_a_teacher_and_a_student_with_d28_names(self):
        names = sorted(p.name for p in (self.out / "models").glob("*.hpl"))
        self.assertEqual(len(names), 10)
        for s in (313, 314, 315, 316, 317):
            self.assertTrue(any(n.startswith("student-c1hash-f1-r") and n.endswith(f"-s{s}.hpl") for n in names))
            self.assertTrue(any(n.startswith("teacher-hashhead-f1-r") and n.endswith(f"-s{s}.hpl") for n in names))

    def test_exactly_five_seeds(self):
        code, _, err = run(train_args(self.inp, self.tmp / "four", seeds="1,2,3,4"))
        self.assertEqual(code, 2)
        self.assertIn("exactly 5", err)


class Custody(unittest.TestCase):
    def setUp(self):
        self.tmp = Path(tempfile.mkdtemp(prefix="pilot-cu-"))
        self.inp = make_inputs(self.tmp)

    def tearDown(self):
        shutil.rmtree(self.tmp, ignore_errors=True)

    def refused(self, argv, words, fresh_out=True):
        out = Path(argv[argv.index("--out") + 1]) if "--out" in argv and fresh_out else None
        code, so, err = run(argv)
        self.assertEqual(code, 2, err)
        self.assertIn(words, err)
        self.assertNotIn(CANARY.decode(), so + err)
        if out is not None:
            self.assertFalse((out / "models").exists() and any((out / "models").iterdir()), "nothing may be trained")
        return err

    def moved(self, folder, name="k2-sidecar.tsv"):
        p = self.tmp / folder / name
        p.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy(self.inp["k2"], p)
        return p

    def test_sealed_reserve_testa_and_situations_paths_refused(self):
        for folder in ("Sealed", "reserve_R", "Test A", "TEST_A"):
            inp = dict(self.inp, k2=self.moved(folder))
            self.refused(train_args(inp, self.tmp / "o"), "protected set")
        inp = dict(self.inp, k2=self.moved("x", "test-a-situations-50.tsv"))
        self.refused(train_args(inp, self.tmp / "o"), "protected set")

    def test_measured_set_name_refused(self):
        inp = dict(self.inp, bank=self.moved("x", "heldout.tsv"))
        self.refused(train_args(inp, self.tmp / "o"), "measured set")

    def test_out_folder_with_a_protected_name_refused(self):
        self.refused(train_args(self.inp, self.tmp / "sealed-out"), "protected set")

    def test_symlink_file_and_symlinked_folder_refused(self):
        link = self.tmp / "in" / "link.tsv"
        os.symlink(self.inp["k2"], link)
        self.refused(train_args(dict(self.inp, k2=link), self.tmp / "o"), "symbolic link")
        dlink = self.tmp / "dirlink"
        os.symlink(self.tmp / "in", dlink)
        self.refused(train_args(dict(self.inp, k2=dlink / "k2-sidecar.tsv"), self.tmp / "o"), "symbolic link")

    def test_every_input_path_refuses_a_link(self):
        """M2: the measured-sets folder, the bank-sources folder, the names list and the leak report, each as a link, through a
        linked folder, or (folders) holding a link inside, are refused before anything is read."""
        elsewhere = write(self.tmp / "Sealed_X" / "exam.tsv", "ur-Latn\tentry_gave\tinvented sealed jumla zqxcanary\n")
        md2 = self.tmp / "measured2"
        shutil.copytree(self.inp["measured"], md2)
        os.remove(md2 / "heldout.tsv")
        os.symlink(elsewhere, md2 / "heldout.tsv")
        self.refused(train_args(dict(self.inp, measured=md2), self.tmp / "o"), "--measured-dir: the folder holds a symbolic")
        mlink = self.tmp / "measured-link"
        os.symlink(self.inp["measured"], mlink)
        self.refused(train_args(dict(self.inp, measured=mlink), self.tmp / "o"), "--measured-dir: a symbolic link")
        os.remove(md2 / "heldout.tsv")
        write(md2 / "heldout.tsv", MEASURED["heldout"])
        os.symlink(elsewhere, md2 / "notes.txt")   # a link the readers never open is refused too: the folder is not plain
        self.refused(train_args(dict(self.inp, measured=md2), self.tmp / "o"), "--measured-dir: the folder holds a symbolic")
        src2 = self.tmp / "sources2"
        src2.mkdir()
        os.symlink(elsewhere, src2 / "ur-Latn.tsv")
        self.refused(train_args(dict(self.inp, sources=src2), self.tmp / "o"), "symbolic link")
        for key in ("names", "leak"):
            link = self.tmp / "in" / f"link-{key}"
            os.symlink(self.inp[key], link)
            self.refused(train_args(dict(self.inp, **{key: link}), self.tmp / "o"), "symbolic link")
        e5 = self.tmp / "e5_hf"
        e5.mkdir()
        os.symlink(elsewhere, e5 / "model.safetensors")
        with self.assertRaises(tp.Refused) as cm:
            tp.E5(e5)   # the real class: refused before torch is even imported
        self.assertIn("symbolic link", str(cm.exception))

    def test_second_hard_link_refused(self):
        os.link(self.inp["k2"], self.tmp / "in" / "second-name.tsv")
        self.refused(train_args(self.inp, self.tmp / "o"), "hard link")

    def test_row_tagged_with_a_protected_or_measured_set_refused(self):
        for col, val in (("situation", "test-a-07"), ("rights_id", "sealed"), ("frame_family", "heldout"),
                         ("file", "reserve")):
            p = write(self.tmp / "in" / "tagged.tsv", k2_rows(extra=lambda r, c=col, v=val: r.update({c: v})))
            self.refused(train_args(dict(self.inp, k2=p), self.tmp / "o"), "provenance cell")

    def test_claude_or_unknown_label_basis_refused(self):
        def with_basis(v):
            head = "\t".join(K2_HEAD + ["label_source"])
            body = [line + "\t" + v for line in k2_rows().splitlines()[1:]]
            return write(self.tmp / "in" / f"basis-{v or 'empty'}.tsv", "\n".join([head] + body) + "\n")
        for v in ("claude", "Claude", "ai", "model"):
            self.refused(train_args(dict(self.inp, k2=with_basis(v)), self.tmp / "o"), "Claude or an AI")
        self.refused(train_args(dict(self.inp, k2=with_basis("")), self.tmp / "o"), "unknown or empty")
        p = write(self.tmp / "in" / "k9.tsv", k2_rows(extra=lambda r: r.update({"source_kind": "K9"})))
        self.refused(train_args(dict(self.inp, k2=p), self.tmp / "o"), "unknown or empty")

    def test_leak_report_required_and_read(self):
        a = train_args(self.inp, self.tmp / "o")
        i = a.index("--leak-report")
        self.refused(a[:i] + a[i + 2:], "no --leak-report")
        self.refused(a + ["--dev-only-no-leak-report"], "say one")
        sha = tp.sha256(b"x")
        bad = write(self.tmp / "in" / "leak-bad.txt", leak_text(sha, 1, protected="protected sets: sealed checked; reserve "
                                                                                    "NOT CHECKED (no --reserve folder given)"))
        self.refused(train_args(dict(self.inp, leak=bad), self.tmp / "o"), "BOTH")
        bad1 = write(self.tmp / "in" / "leak-bad1.txt", leak_text(sha, 1, protected="protected sets: sealed NOT CHECKED (no "
                                                                                      "--sealed folder given); reserve checked"))
        self.refused(train_args(dict(self.inp, leak=bad1), self.tmp / "o"), "BOTH")
        bad2 = write(self.tmp / "in" / "leak-bad2.txt", leak_text(sha, 1) + "LEAK CHECK REFUSED: 1 problem(s)\n")
        self.refused(train_args(dict(self.inp, leak=bad2), self.tmp / "o"), "leak check clean")

    def test_a_report_line_is_never_clean(self):
        """C1: a word/edit hit on a sealed or reserve row is printed as a REPORT line and the gate still says 'clean' (a person
        decides): such a report refuses the run, wherever the line is and whatever else it says."""
        _, _, sha, n = bind(self.inp, self.tmp)
        report = ("additions:3: word rule hit on sealed testa.tsv:7 (D37): REPORT: another label, a person decides (not a "
                  "refusal)")
        for extra in ([report], ["REPORT: edit rule hit on reserve r.tsv:2"]):
            p = write(self.tmp / "in" / "leak-report.txt", leak_text(sha, n, extra=extra))
            self.refused(train_args(dict(self.inp, leak=p), self.tmp / "o"), "REPORTED")

    def test_a_leak_report_is_read_strictly(self):
        _, _, sha, n = bind(self.inp, self.tmp)
        good = leak_text(sha, n).splitlines()
        cases = {
            "not one gate --leak-only head line": leak_text(sha, n, near=2),
            "which rows": leak_text(sha, n, bound=False),
            "does not end with": "\n".join([good[3]] + good[:3]) + "\n",
            "a line that is not the clean report's": leak_text(sha, n, extra=["additions:4: the same sentence as additions:2"]),
        }
        cases_list = list(cases.items()) + [
            ("does not end with", "sealed checked reserve checked leak check clean\n"),   # the review's one-line forgery (P2)
            ("not one gate --leak-only head line", "\n".join([good[2], good[0], good[1], good[3]]) + "\n"),
            ("a line that is not the clean report's", "\n".join(good + [good[3]]) + "\n")]   # a second verdict line
        for words, text in cases_list:
            p = write(self.tmp / "in" / "leak-strict.txt", text)
            self.refused(train_args(dict(self.inp, leak=p), self.tmp / "o"), words)
        p = write(self.tmp / "in" / "leak-two.txt", "\n".join(good[:3] + [good[1], good[3]]) + "\n")
        self.refused(train_args(dict(self.inp, leak=p), self.tmp / "o"), "which rows")
        p = write(self.tmp / "in" / "leak-twoprot.txt", "\n".join(good[:3] + [good[2], good[3]]) + "\n")
        self.refused(train_args(dict(self.inp, leak=p), self.tmp / "o"), "BOTH")

    def test_a_leak_report_is_bound_to_this_runs_rows(self):
        """C2: the report's `additions sha256` and count must be those of the rows file `rows` writes for these inputs now."""
        _, _, sha, n = bind(self.inp, self.tmp)
        other = write(self.tmp / "in" / "leak-other.txt", leak_text(tp.sha256(b"other rows"), n))
        self.refused(train_args(dict(self.inp, leak=other), self.tmp / "o"), "other rows")
        count = write(self.tmp / "in" / "leak-count.txt", leak_text(sha, n + 1))
        self.refused(train_args(dict(self.inp, leak=count), self.tmp / "o"), "other rows")
        # the inputs changed after the check: the same report no longer binds
        k2b = write(self.tmp / "in2" / "k2-sidecar.tsv", k2_rows(frames=FRAMES[:-1]))
        self.refused(train_args(dict(self.inp, k2=k2b), self.tmp / "o"), "other rows")

    def test_the_rows_file_is_what_train_uses(self):
        _, rows_file, sha, n = bind(self.inp, self.tmp)
        self.assertEqual(stat.S_IMODE(os.stat(rows_file).st_mode), 0o600)
        lines = rows_file.read_text().splitlines()
        self.assertEqual(len(lines), n)
        rows, _ = dev_train_rows(self.inp)
        self.assertEqual(len({tp.SETS.key(r["text"]) for r in rows}), n, "one line per sentence key of the rows used")
        self.assertGreater(len(rows), n, "the fixture repeats sentences (G3, G6): the rows file holds each once")
        for line in lines:
            cells = line.split("\t")
            self.assertEqual(len(cells), 5)
            self.assertIn(cells[3], ("claude-input", "pair"))
            self.assertRegex(cells[4], r"^label=(rule|owner|human|annotation);row=")
        code, _, err = run(rows_args(self.inp, rows_file))
        self.assertEqual(code, 2)
        self.assertIn("never overwritten", err)
        self.assertEqual(tp.sha256(rows_file.read_bytes()), sha)
        code, _, err = run(rows_args(self.inp, tp.ROOT / "docs" / "no-such-rows-file.tsv"))
        self.assertEqual(code, 2)
        self.assertIn("build/", err)
        self.assertFalse((tp.ROOT / "docs" / "no-such-rows-file.tsv").exists())
        dlink = self.tmp / "rowslink"
        os.symlink(self.tmp, dlink)
        code, _, err = run(rows_args(self.inp, dlink / "r.tsv"))
        self.assertEqual(code, 2)
        self.assertIn("symbolic link", err)

    def test_dev_only_run_is_marked_not_valid_and_predict_refuses_it(self):
        """M1: a dev-only run is NOT VALID FOR A GATE, and predict refuses it before the input is opened (the input named here
        does not exist: the refusal is about the run) and spends nothing."""
        code, so, err = run(without_leak(train_args(self.inp, self.tmp / "o")))
        self.assertEqual(code, 0, err)
        text = (self.tmp / "o" / "manifest.tsv").read_text()
        self.assertIn("NOT VALID FOR A GATE", text)
        self.assertNotIn("\tVALID:", text)
        spent, real = self.tmp / "spent", tp.SPENT_DIR
        tp.SPENT_DIR = spent
        try:
            pd = self.tmp / "pred"
            pd.mkdir()
            code, _, err = run(["predict", "--run", str(self.tmp / "o"), "--expect-manifest-sha256", manifest_sha(so),
                                "--input", str(self.tmp / "no-such-exam.tsv"), "--out-dir", str(pd), "--side-vocab", "schema",
                                "--names", str(self.inp["names"])])
        finally:
            tp.SPENT_DIR = real
        self.assertEqual(code, 2)
        self.assertIn("NOT VALID FOR A GATE", err)
        self.assertEqual(list(pd.iterdir()), [])
        self.assertFalse(spent.exists() and any(spent.iterdir()), "nothing spent")

    def test_a_bad_cell_is_never_echoed(self):
        p = write(self.tmp / "in" / "badcell.tsv", k2_rows(extra=lambda r: r.update({"payer": "zqxcanaryX"})))
        self.refused(train_args(dict(self.inp, k2=p), self.tmp / "o"), "payer")

    def test_out_folder_of_another_run_refused(self):
        code, _, err = run(train_args(self.inp, self.tmp / "o"))
        self.assertEqual(code, 0, err)
        a = train_args(self.inp, self.tmp / "o")
        a[a.index("--epochs") + 1] = "7"
        before = tree(self.tmp / "o")
        self.refused(a, "another run", fresh_out=False)
        self.assertEqual(tree(self.tmp / "o"), before, "the earlier run is left as it was")

    def test_loose_or_vacuous_thresholds(self):
        """L3: a target under 0.5 or a limit of 0.5 and more is refused (a limit of 1 or a target of 0 says yes to anything);
        a run looser than the thresholds doc says so in its manifest."""
        for flag, v in (("--target-a", "0.4"), ("--target-c", "nan"), ("--limit-a", "1.0"), ("--limit-c", "0"),
                        ("--limit-a", "0.5")):
            a = train_args(self.inp, self.tmp / "o")
            a[a.index(flag) + 1] = v
            self.refused(a, flag)


class Rows(unittest.TestCase):
    def setUp(self):
        self.tmp = Path(tempfile.mkdtemp(prefix="pilot-rows-"))
        self.inp = make_inputs(self.tmp)

    def tearDown(self):
        shutil.rmtree(self.tmp, ignore_errors=True)

    def test_bank_rows_enter_only_when_the_d34_rules_agree(self):
        counts = tp.Counter()
        rows = tp.read_bank(self.inp["bank"].read_bytes(), "bank", {}, counts, 1)
        texts = {r["text"] for r in rows}
        self.assertNotIn("{NAME} ko 650 diye galat zqxcanary", texts)
        self.assertNotIn("{NAME} ne 500 nahi diye cue zqxcanary", texts)
        self.assertEqual(counts["bank rows dropped: relabel rule DISAGREE"], 1)
        self.assertEqual(counts["bank rows dropped: an entry with a future, negation or question cue (status not ruled)"], 1)
        self.assertEqual(counts["bank rows not of the four pilot meanings (not used)"], 1)
        self.assertTrue(all(r["label_source"] == "rule" and r["source"] == "claude-input" for r in rows))
        # AGREE, but a second rule reads the other side: dropped (the rules do not settle it)
        both = "en\tentry_got\t{NAME} paid 500 and {NAME} took 200 zqxcanary\n".encode()
        c2 = tp.Counter()
        self.assertEqual(tp.read_bank(both, "bank", {}, c2, 1), [])
        self.assertEqual(c2["bank rows dropped: another rule gives another label"], 1)

    def test_a_bank_row_teaches_only_what_d34_rules(self):
        """M4: meaning and an entry's payer from the rules; status, ambiguity and a to_get/to_give payer are not taught (-1)."""
        rows = tp.read_bank(self.inp["bank"].read_bytes(), "bank", {}, tp.Counter(), 1)
        self.assertTrue({r["labels"]["meaning"] for r in rows} >= {"entry_gave", "entry_got", "to_get", "to_give"})
        for r in rows:
            lab = r["labels"]
            self.assertIsNone(lab["status"])
            self.assertIsNone(lab["ambiguity"])
            self.assertEqual(lab["payer"], tp.ENTRY_PAYER.get(lab["meaning"]))
        hard = tp.label_arrays(rows)
        self.assertTrue((hard["status"] == -1).all() and (hard["ambiguity"] == -1).all())
        self.assertTrue((hard["payer"] >= 0).sum() == sum(1 for r in rows if r["labels"]["meaning"] in tp.ENTRY_PAYER))
        # D36a, the trainer's own guard: today's rules ABSTAIN on an owing that names a person; were a rule ever to AGREE, the
        # row is still dropped (a statement about one person is KOI NAHI, not the read question)
        named = "ur-Latn\tto_get\t{NAME} se kitne paise lene hain zqxcanary\nur-Latn\tto_give\txname ko kitna dena hai zqxcanary\n"
        c = tp.Counter()
        self.assertEqual(tp.read_bank(named.encode(), "bank", {}, c, 1), [])
        self.assertEqual(c["bank rows dropped: relabel rule ABSTAIN"], 2, "the rules themselves do not settle it")
        real = tp.RELABEL.predict
        tp.RELABEL.predict = lambda lang, text: ("to_get" if "lene" in text else "to_give", "5", [], "figure")
        try:
            c = tp.Counter()
            self.assertEqual(tp.read_bank(named.encode(), "bank", {}, c, 1), [])
        finally:
            tp.RELABEL.predict = real
        self.assertEqual(c["bank rows dropped: to_get/to_give about one named person (D36a: a statement)"], 2)

    def test_measured_overlap_and_dev_neighbours_dropped(self):
        kept, counts = dev_train_rows(self.inp)
        self.assertEqual(counts["rows dropped: the sentence is in a measured set (heldout, owner or review lists)"], 1)
        dev_near = {tp.SETS.near_key(r["text"]) for r in kept if r["split"] == "dev"}
        self.assertFalse(any(tp.SETS.near_key(r["text"]) in dev_near for r in kept if r["split"] == "train"))

    def test_k2_validation_rows_are_dev_and_never_train(self):
        rows = tp.read_k2(self.inp["k2"].read_bytes(), "k2", tp.Counter())
        dev_frames = {f[0] for f in FRAMES if f[7]}
        for r in rows:
            self.assertEqual(r["split"], "dev" if r["id"].split("-")[1] in dev_frames else "train")

    def test_meanings_outside_the_pilot_are_taught_as_none_and_question_mark_is_not_taught(self):
        rows = tp.read_k2(self.inp["k2"].read_bytes(), "k2", tp.Counter())
        weather = [r for r in rows if r["id"].startswith("k2-S1-")]
        self.assertTrue(weather and all(r["labels"]["meaning"] == "none" for r in weather))
        pp = [r for r in rows if r["id"].startswith("k2-A1-")]
        self.assertTrue(all(r["labels"]["meaning"] is None and r["labels"]["payer"] is None for r in pp))

    def test_an_empty_ambiguity_cell_is_refused_not_taught_as_none(self):
        """L1: the generator writes NONE or a reason; an empty cell is a damaged row."""
        with self.assertRaises(tp.Refused) as cm:
            tp.read_k2(k2_rows(extra=lambda r: r.update({"ambiguity": ""})).encode(), "k2", tp.Counter())
        self.assertIn("empty ambiguity", str(cm.exception))

    def test_the_label_basis_column_is_read_by_its_exact_name_only(self):
        """M5: a column that speaks of a label basis under another name is refused (it was ignored: the rows read as the
        owner's); a duplicated name is refused; the exact name is read."""
        for col in ("label source", "labelled_by", "Annotator", "label_basis", "rater"):
            head = K2_HEAD + [col]
            body = [line + "\tclaude" for line in k2_rows().splitlines()[1:]]
            with self.assertRaises(tp.Refused) as cm:
                tp.read_k2(("\n".join(["\t".join(head)] + body) + "\n").encode(), "k2", tp.Counter())
            self.assertIn("not named exactly", str(cm.exception))
        head = K2_HEAD + ["label_source", "label_source"]
        body = [line + "\tclaude\towner" for line in k2_rows().splitlines()[1:]]
        with self.assertRaises((tp.Refused, tp.EV.Refused)):   # the shared table reader refuses a duplicated name
            tp.read_k2(("\n".join(["\t".join(head)] + body) + "\n").encode(), "k2", tp.Counter())
        head = K2_HEAD + ["Label_Source"]
        body = [line + "\thuman" for line in k2_rows().splitlines()[1:]]
        rows = tp.read_k2(("\n".join(["\t".join(head)] + body) + "\n").encode(), "k2", tp.Counter())
        self.assertEqual({r["label_source"] for r in rows}, {"human"})

    def test_the_fixture_is_the_generators_sidecar(self):
        """T1 (4 Dec 2026): the fixture's columns are the generator's SIDECAR less the label basis the generator now writes
        (the tests above add it where they need it); a column added to one and not the other fails here."""
        spec_g = importlib.util.spec_from_file_location("hudhud_k2_generate_ut", SCRIPTS / "hudhud_k2_generate.py")
        gen = importlib.util.module_from_spec(spec_g)
        spec_g.loader.exec_module(gen)
        self.assertEqual(tuple(K2_HEAD) + (tp.LABEL_BASIS_COLUMN,), tuple(gen.SIDECAR))
        self.assertTrue(set(tp.K2_REQUIRED) <= set(gen.SIDECAR))

    def test_the_label_basis_column_agrees_with_the_rows_bucket(self):
        """T1 (4 Dec 2026): the generator writes label_source itself (rule for a pairs partner, owner for a frame row). A pair row
        that claims owner or human, or a frame row that claims rule, is refused; the generator's own values are read."""
        head = K2_HEAD + ["label_source"]

        def read(basis, bucket):
            data = k2_rows(head=head, extra=lambda r: r.update({"label_source": basis, "bucket": bucket})).encode()
            return tp.read_k2(data, "k2", tp.Counter())
        self.assertEqual({r["label_source"] for r in read("owner", "bank")}, {"owner"})
        self.assertEqual({r["label_source"] for r in read("rule", "pair")}, {"rule"})
        self.assertEqual({r["source"] for r in read("rule", "pair")}, {"pair"})
        for basis, bucket in (("owner", "pair"), ("human", "pair"), ("rule", "bank"), ("rule", "nonbank")):
            with self.assertRaises(tp.Refused, msg=f"{basis}/{bucket}") as cm:
                read(basis, bucket)
            self.assertIn("disagrees with the row's bucket", str(cm.exception))

    def test_every_column_but_the_sentence_is_a_provenance_cell(self):
        """M6: a protected or measured set named in ANY column refuses the file (only 16 columns were read), the sentence
        columns excepted: a sentence may say 'reserve' or 'test a'."""
        for col in [c for c in K2_HEAD if c not in tp.SENTENCE_COLUMNS] + ["provenance_note"]:
            head = K2_HEAD + (["provenance_note"] if col == "provenance_note" else [])
            for val in ("sealed-testa-07", "measured-set-3"):
                data = k2_rows(head=head, extra=lambda r, c=col, v=val: r.update({c: v})).encode()
                with self.assertRaises(tp.Refused, msg=f"{col}={val}") as cm:
                    tp.read_k2(data, "k2", tp.Counter())
                self.assertIn("provenance cell", str(cm.exception))
                self.assertNotIn("provenance_note", str(cm.exception), "an unknown column's name is not echoed")
        ok = tp.read_k2(k2_rows(frames=[("G9", "en", "keep it in reserve as a test a {F}", "none", "NONE", "UNSTATED", "NONE",
                                         0)]).encode(), "k2", tp.Counter())
        self.assertEqual(len(ok), len(FILLERS))

    def test_a_training_row_next_to_a_dev_row_is_dropped(self):
        rows = [row(0, "{NAME} ko 400 diye zqxcanary", "dev"), row(1, "{NAME} ko 900 diye zqxcanary"),
                row(2, "{NAME} ko 900 rupay diye zqxcanary")]
        self.assertEqual(tp.SETS.near_key(rows[0]["text"]), tp.SETS.near_key(rows[1]["text"]))
        counts = tp.Counter()
        kept = tp.finish_rows(rows, set(), counts)
        self.assertEqual([r["id"] for r in kept], ["r0", "r2"])
        self.assertEqual(counts["training rows dropped: same family or near_key as a DEV row"], 1)

    def test_families_join_frame_groups_and_near_keys_across_files(self):
        """M7: a K2 frame family with a DEV row keeps no training row; a K2 row and a bank row with one near_key are one family,
        and the out-of-fold teachers never split a family (reviewer probes P9, P10)."""
        rows = [row(0, "{NAME} ko 400 diye zqxcanary a", "dev", group="k2:G1"),
                row(1, "{NAME} ko 400 diye zqxcanary b", group="k2:G1"),            # same frame family as a DEV row
                row(2, "{NAME} ne 300 diye zqxcanary", group="k2:G2"),
                row(3, "{NAME} ne 800 diye zqxcanary", group="bank:x", origin="bank"),   # same near_key as r2
                row(4, "{NAME} se 300 mil gaye zqxcanary", group="k2:G3")]
        counts = tp.Counter()
        kept = tp.finish_rows(rows, set(), counts)
        self.assertEqual(sorted(r["id"] for r in kept), ["r0", "r2", "r3", "r4"])
        self.assertEqual(counts["training rows dropped: same family or near_key as a DEV row"], 1)
        fam = {r["id"]: r["family"] for r in kept}
        self.assertEqual(fam["r2"], fam["r3"])
        self.assertNotEqual(fam["r2"], fam["r4"])
        train = [r for r in kept if r["split"] == "train"]
        for seed in range(300, 340):
            folds = tp.oof_folds(train, seed)
            by = {}
            for r, f in zip(train, folds.tolist()):
                by.setdefault(r["family"], set()).add(f)
            self.assertTrue(all(len(s) == 1 for s in by.values()), "a family in two folds")
        self.assertEqual(tp.families(list(reversed(rows)))[id(rows[3])], tp.families(rows)[id(rows[3])], "order-free name")
        # one frame family, two near_keys: the name is the family's smallest member whatever order the rows come in
        two = [row(10, "{NAME} ko 400 diye zqxcanary", group="k2:G7"), row(11, "{NAME} se 400 mil gaye zqxcanary", group="k2:G7")]
        for order in (two, list(reversed(two))):
            self.assertEqual({tp.families(order)[id(r)] for r in two}, {"g:k2:G7"})

    def test_bank_dev_is_whole_paraphrase_groups(self):
        words = [a + b for a in "bcdfghjk" for b in "aeiou"]
        lines = []
        for w in words:
            lines += [f"ur-Latn\tentry_gave\t{{NAME}} ko 700 rupay diye {w}x zqxcanary",
                      f"ur-Latn\tentry_gave\t{{NAME}} ko 300 rupay diye {w}x zqxcanary"]
        rows = tp.read_bank(("\n".join(lines) + "\n").encode(), "bank", {}, tp.Counter(), 1)
        self.assertEqual(len(rows), len(lines), "the rule agrees with every invented row")
        by_group = {}
        for r in rows:
            by_group.setdefault(r["group"], set()).add(r["split"])
        self.assertTrue(all(len(s) == 1 for s in by_group.values()), "one paraphrase group on both sides")
        splits = [s.pop() for s in by_group.values()]
        self.assertIn("dev", splits)
        self.assertIn("train", splits)

    def test_measured_sets_are_read_in_their_own_columns(self):
        keys = tp.measured_keys(self.inp["measured"])
        for s in ("{NAME} ko 450 diye heldout wala zqxcanary", "ek aur jumla zqxcanary", "doosra jumla zqxcanary",
                  "teesra jumla zqxcanary", "chautha jumla zqxcanary", "pehle wala jumla zqxcanary"):
            self.assertIn(tp.SETS.key(s), keys, "a measured sentence is missed")
        for s in ("ko diye|ne diye", "reading zqxcanary three", "reading zqxcanary d", "reading zqxcanary o"):
            self.assertNotIn(tp.SETS.key(s), keys, "a reading is not a sentence")
        rows = [row(i, t, meaning="none") for i, t in enumerate(("doosra jumla zqxcanary", "chautha jumla zqxcanary",
                                                                  "naya jumla zqxcanary"))]
        kept = tp.finish_rows(rows, keys, tp.Counter())
        self.assertEqual([r["id"] for r in kept], ["r2"])
        write(self.inp["measured"] / "owner_1000.tsv", "A0001\tdoosra jumla zqxcanary\n")
        with self.assertRaises(tp.Refused) as cm:
            tp.measured_keys(self.inp["measured"])
        self.assertNotIn("zqxcanary", str(cm.exception))

    def test_a_measured_line_is_split_on_newline_only(self):
        """L4: U+2028 or a form feed inside a measured sentence does not cut the line (it did, and the sentence was missed)."""
        write(self.inp["measured"] / "heldout.tsv", "ur-Latn\tentry_gave\tek do\x0cjumla zqxcanary\n")
        self.assertIn(tp.SETS.key("ek do\x0cjumla zqxcanary"), tp.measured_keys(self.inp["measured"]))

    def test_last_label_basis_guard_before_learning(self):
        r = {"label_source": "owner"}
        tp.guard_label_basis([r, dict(r, label_source="rule"), dict(r, label_source="human")])
        for bad in ("claude", "Claude", "ai", "", "teacher"):
            with self.assertRaises(tp.Refused):
                tp.guard_label_basis([r, dict(r, label_source=bad)])

    def test_the_last_guard_runs_inside_train(self):
        """X11: train calls the last guard on the rows it is about to learn, whatever the readers let through."""
        real = tp.collect_rows

        def leaky(args, counts):
            rows, inputs = real(args, counts)
            return [dict(r, label_source="claude") if i == 0 else r for i, r in enumerate(rows)], inputs
        tp.collect_rows = leaky
        try:
            code, _, err = run(without_leak(train_args(self.inp, self.tmp / "o")))
        finally:
            tp.collect_rows = real
        self.assertEqual(code, 2)
        self.assertIn("reached training", err)
        self.assertFalse((self.tmp / "o" / "models").exists())

    def test_out_of_fold_teachers_never_see_the_rows_they_label(self):
        groups = [f"k2:G{i % 13}" for i in range(200)]
        folds = np.array([tp.oof_fold(313, g) for g in groups])
        covered = set()
        for k in range(tp.OOF_FOLDS):
            seen, labelled = tp.oof_split(folds, k)
            self.assertFalse(set(seen.tolist()) & set(labelled.tolist()))
            self.assertFalse({groups[i] for i in seen} & {groups[i] for i in labelled}, "a paraphrase group on both sides")
            covered |= set(labelled.tolist())
        self.assertEqual(covered, set(range(200)), "every training row gets an out-of-fold soft label")

    def test_one_sentence_with_two_labels_is_dropped_whole(self):
        rows = [row(0, "{NAME} ko 400 diye zqxcanary"), row(1, "{NAME}  ko 400 diye zqxcanary", meaning="entry_got"),
                row(2, "{NAME} se 400 mil gaye zqxcanary", meaning="entry_got")]
        counts = tp.Counter()
        kept = tp.finish_rows(rows, set(), counts)
        self.assertEqual([r["id"] for r in kept], ["r2"])
        self.assertEqual(counts["rows dropped: one sentence with two different labels"], 2)

    def test_languages_outside_the_pilot_are_dropped(self):
        for lang in ("ur", "sd", "hi"):
            counts = tp.Counter()
            data = k2_rows(frames=[("L", lang, "{NAME} ko {A} diye {F}", "entry_gave", "SHOP", "DONE", "NONE", 0)]).encode()
            self.assertEqual(tp.read_k2(data, "k2", counts), [])
            self.assertEqual(counts["k2 rows dropped: language outside the pilot (ur-Latn, en)"], len(FILLERS))

    def test_contradicting_labels_refused(self):
        data = k2_rows(frames=[("X", "ur-Latn", "{NAME} ko {A} diye {F}", "entry_gave", "PARTY", "DONE", "NONE", 0)]).encode()
        with self.assertRaises(tp.Refused):
            tp.read_k2(data, "k2", tp.Counter())

    def test_the_dataset_id_sees_every_part_of_a_row(self):
        """X09: labels, split, basis, language, family and text each change the dataset id."""
        base = [dict(row(0, "{NAME} ko 400 diye zqxcanary"), family="g:k2:X0")]
        ref = tp.dataset_id(base)
        for change in ({"labels": dict(base[0]["labels"], payer="PARTY")}, {"split": "dev"}, {"label_source": "rule"},
                       {"language": "en"}, {"family": "g:k2:X9"}, {"text": "{NAME} ko 401 diye zqxcanary"}, {"id": "r9"}):
            self.assertNotEqual(tp.dataset_id([dict(base[0], **change)]), ref, change)


class Names(unittest.TestCase):
    def test_a_names_list_is_validated(self):
        """M8: non-empty, name-shaped, no phone-like or email-like line, no duplicate; refusals never echo a name."""
        self.assertEqual(tp.read_names(b"# invented\nBilal\nAl-Noor\nRafiq Ahmed\n"), ["Rafiq Ahmed", "Al-Noor", "Bilal"])
        for text, words in ((b"", "no name"), (b"# only a comment\n\n", "no name"), (b"Bilal\n0000 0000000\n", "phone"),
                            (b"Bilal\n+00-000-0000000\n", "phone"), (b"zqxcanary@example.invalid\n", "email"),
                            (b"Bilal\ninvented-shop.pk\n", "email"), (b"Bilal\nBilal\n", "already"), (b"Rafiq  Ahmed\n Rafiq Ahmed \n", "already"), (b"Bilal\nBILAL\n", "not a name"),
                            (b"Bil4l\n", "not a name"), (b"zqxcanary\n", "not a name"), (b"Bilal;Kashif\n", "not a name"),
                            (b"B\n", "not a name"), (b"\xff\n", "UTF-8")):
            with self.assertRaises(tp.Refused, msg=text) as cm:
                tp.read_names(text)
            self.assertIn(words, str(cm.exception))
            self.assertNotIn("zqxcanary", str(cm.exception))

    def test_names_are_masked_like_placeholders(self):
        self.assertEqual(tp.student_text("Bilal ko 400 diye", ("Bilal",)), tp.student_text("{NAME} ko 900 diye"))


class Outputs(Trained):
    def test_manifest_hashes_match_every_file(self):
        rows = [l.split("\t") for l in (self.out / "manifest.tsv").read_text().splitlines()[1:]]
        listed = {r[1]: r[3] for r in rows if r[0] in ("model", "output")}
        self.assertTrue(any(n.startswith("models/") for n in listed))
        for name, h in listed.items():
            self.assertEqual(tp.sha256((self.out / name).read_bytes()), h, name)
        inputs = {r[1]: r[3] for r in rows if r[0] in ("input", "leak-report")}
        self.assertEqual(inputs["k2-sidecar.tsv"], tp.sha256(self.inp["k2"].read_bytes()))
        self.assertEqual(inputs["bank.tsv"], tp.sha256(self.inp["bank"].read_bytes()))
        self.assertEqual(inputs["gate-leak-only.txt"], tp.sha256(self.inp["leak"].read_bytes()))
        text = (self.out / "manifest.tsv").read_text()
        self.assertIn("sealed files read\t0", text)
        self.assertNotIn(str(self.tmp), text)   # file names only, never a folder path
        self.assertEqual(tp.sha256((self.out / "manifest.tsv").read_bytes()), self.pin, "train prints the manifest's pin")

    def test_the_manifest_says_valid_and_names_the_bound_rows(self):
        rows = [l.split("\t") for l in (self.out / "manifest.tsv").read_text().splitlines()[1:]]
        rows_sha = (self.tmp / "rows-1.tsv").read_bytes()
        line = next(r for r in rows if r[1] == "rows file")
        self.assertEqual(line[3], tp.sha256(rows_sha))
        valid = next(r for r in rows if r[1] == "gate validity")
        self.assertTrue(valid[4].startswith("VALID:") and valid[3] == line[3])
        self.assertIsNone(tp.gate_valid(rows))
        thr = next(r for r in rows if r[1] == "thresholds")
        self.assertIn("LOOSER than docs/thresholds-per-field.md in target_a, target_c, min_n, limit_a, limit_c", thr[4])

    def test_out_of_fold_teachers_follow_the_families(self):
        """M7 inside train: each out-of-fold teacher's soft labels are for exactly the training rows of its fold by family."""
        kept, _ = dev_train_rows(self.inp)
        train = [r for r in kept if r["split"] == "train"]
        width = sum(len(tp.FIELDS[f]) for f in tp.DISTILLED)
        for seed in (313, 317):
            folds = tp.oof_folds(train, seed)
            for k in range(tp.OOF_FOLDS):
                size = (self.out / "work" / f"oof-s{seed}-f{k}.f32").stat().st_size
                self.assertEqual(size, 4 * width * int((folds == k).sum()), (seed, k))

    def test_no_sentence_text_anywhere(self):
        for name, data in tree(self.out).items():
            self.assertNotIn(CANARY, data, name)
        self.assertNotIn(CANARY.decode(), self.stdout + self.stderr)

    def test_the_student_learnt_from_name_masked_features(self):
        """X15: the features each model learnt from are those predict makes (names masked); a training row says 'Kashif'."""
        kept, _ = dev_train_rows(self.inp)
        train = [r for r in kept if r["split"] == "train"]
        self.assertTrue(any("Kashif" in r["text"] for r in train), "the fixture must carry a name in a training row")
        names = tp.read_names(self.inp["names"].read_bytes())
        want = tp.features_sha(tp.student_features(train, names, 1024))
        self.assertNotEqual(want, tp.features_sha(tp.student_features(train, (), 1024)))
        for m in (self.out / "models").glob("*.hpl"):
            head, _ = tp.read_model(m.read_bytes())
            self.assertEqual(head["train_features_sha256"], want, m.name)

    def test_dev_probabilities_are_the_shipped_model_on_the_dev_rows(self):
        kept, _ = dev_train_rows(self.inp)
        dev = [r for r in kept if r["split"] == "dev"]
        names = tp.read_names(self.inp["names"].read_bytes())
        model = sorted((self.out / "models").glob("student-*-s313.hpl"))[0]
        head, params = tp.read_model(model.read_bytes())
        X = tp.student_features(dev, names, head["dim"])
        want = tp.predict_probs(X, params)
        got = tp.probs_from((self.out / "work" / "dev-student-s313.f32").read_bytes(), len(dev))
        for f in tp.FIELDS:
            self.assertTrue(np.allclose(want[f], got[f], atol=1e-6), f)
        fields = dict(l.split("\t") for l in (self.out / "fields-student-seed313.tsv").read_text().splitlines()[1:])
        n = sum(int(float(fields[f"dev.gold_{k}_rows"])) for k in ("accept", "clarify", "unknown"))
        self.assertEqual(n, len(dev))
        self.assertEqual(int(float(fields["dev.gold_unknown_rows"])), sum(1 for r in dev if r["origin"] == "bank"))

    def test_dev_rows_are_never_trained(self):
        kept, _ = dev_train_rows(self.inp)
        n_train = sum(1 for r in kept if r["split"] == "train")
        n_dev = len(kept) - n_train
        self.assertGreater(n_dev, 0)
        self.assertIn(f"rows: train {n_train}, dev {n_dev};", (self.out / "run.log").read_text())

    def test_calibration_output_has_the_section_7_parts(self):
        md = (self.out / "calibration-student.md").read_text()
        for words in ("sealed files read: none", "Reliability", "t_accept", "t_clarify", "Coverage", "false accept",
                      "Wilson upper", "hard-zero"):
            self.assertIn(words, md)
        tsv = (self.out / "thresholds-student.tsv").read_text().splitlines()
        self.assertIn("default_today", tsv[0].split("\t"))
        self.assertEqual(set(tp.read_thresholds((self.out / "thresholds-student.tsv").read_bytes())), set(ALL_CLASSES))

    def test_seed_report_reads_the_metrics(self):
        files = [str(self.out / f"metrics-student-seed{s}.tsv") for s in (313, 314, 315, 316, 317)]
        r = subprocess.run([sys.executable, "-I", str(SCRIPTS / "hudhud_seed_report.py"), "--allow-missing-hard-zero"] + files,
                           capture_output=True, text=True)
        self.assertIn(r.returncode, (0, 1), r.stderr)
        self.assertIn("wrong_side", r.stdout)

    def test_student_fits_the_2mb_target_at_the_default_size(self):
        params = {f: (np.zeros((16384, len(c))), np.zeros(len(c))) for f, c in tp.FIELDS.items()}
        self.assertLess(len(tp.model_bytes(params, {"dim": 16384})), 2_000_000)


class Predictions(Trained):
    def setUp(self):
        self.pd = Path(tempfile.mkdtemp(prefix="pilot-pred-"))
        self.real_spent, self.real_loose = tp.SPENT_DIR, tp.LOOSER_RUNS_OK
        tp.SPENT_DIR = self.pd / "spent"
        tp.LOOSER_RUNS_OK = True   # the fixture trains TIGHT, looser than the doc (T1 4 Dec: predict refuses that by default)

    def tearDown(self):
        tp.SPENT_DIR, tp.LOOSER_RUNS_OK = self.real_spent, self.real_loose
        shutil.rmtree(self.pd, ignore_errors=True)

    def args(self, inp, out_dir=None, run_dir=None, pin=None, names=True, more=()):
        a = ["predict", "--run", str(run_dir or self.out), "--expect-manifest-sha256", pin or self.pin, "--input", str(inp),
             "--out-dir", str(out_dir or self.pd), "--side-vocab", "schema", "--outcomes"] + list(more)
        return a + (["--names", str(self.inp["names"])] if names else [])

    def predict(self, inp, **kw):
        return run(self.args(inp, **kw))

    def fresh(self, name):
        d = self.pd / name
        d.mkdir()
        return d

    def test_round_trip_through_the_converter_and_the_evaluator(self):
        exam = gold_file(self.pd / "Sealed_TestA")   # the sealed exam's own folder name is fine for predict
        before = tree(self.out)
        code, so, err = self.predict(exam)
        self.assertEqual(code, 0, err)
        self.assertEqual(tree(self.out), before, "predict writes nothing into the run")
        self.assertEqual(len(list(self.pd.glob("PREDICTIONS-teacher-*.tsv"))), 5, "one call predicts both roles")
        preds = sorted(self.pd.glob("PREDICTIONS-student-*.tsv"))
        self.assertEqual(len(preds), 5)
        for p in preds:
            data = p.read_bytes()
            self.assertNotIn(CANARY, data)
            self.assertTrue(data.startswith(b"id\tmeaning\tside\tamount\tperson\tdecision\n"))
            loaded = tp.EV.load_predictions(None, data=data)
            self.assertEqual(sorted(loaded), [g[0] for g in GOLD])
            for rid, r in loaded.items():
                self.assertIsNone(r["amount"])
                self.assertIsNone(r["person"])
                if r["decision"] == "ACCEPT" and r["meaning"] in tp.MONEY:
                    self.assertIsNotNone(r["side"], "an accepted money reading always asserts its side")
            outcomes = self.pd / p.name.replace("PREDICTIONS-", "OUTCOMES-")
            conv = self.pd / ("conv-" + p.name)
            r = subprocess.run([sys.executable, "-I", str(SCRIPTS / "hudhud_predictions.py"), str(outcomes), str(conv)],
                               capture_output=True, text=True)
            self.assertEqual(r.returncode, 0, r.stderr)
            self.assertEqual(conv.read_bytes(), data, "the converter makes the same bytes from OUTCOMES")
            r = subprocess.run([sys.executable, "-I", str(SCRIPTS / "hudhud_testa_eval.py"), str(exam), str(p)],
                               capture_output=True, text=True)
            self.assertIn(r.returncode, (0, 1), r.stderr)
            self.assertIn("RESULT:", r.stdout + r.stderr)
            self.assertNotIn("zqxcanary", r.stdout + r.stderr)
        self.assertNotIn("zqxcanary", so + err)
        self.assertIn("RESULT: PREDICTED", so)

    def test_some_rows_are_accepted_and_some_asked_back(self):
        code, _, err = self.predict(gold_file(self.pd))
        self.assertEqual(code, 0, err)
        decisions = set()
        for p in self.pd.glob("PREDICTIONS-*.tsv"):
            decisions |= {r["decision"] for r in tp.EV.load_predictions(str(p)).values()}
        self.assertIn("ACCEPT", decisions)
        self.assertIn("CLARIFY", decisions)

    def test_an_exam_is_spent_once(self):
        """M1: the first prediction spends the input (a marker named by its SHA-256, created exclusively); any later call on the
        same bytes is refused, for another output folder and another role too, and writes nothing."""
        exam = gold_file(self.pd / "exam")
        code, so, err = run(self.args(exam, out_dir=self.fresh("a"), more=["--role", "student"]))
        self.assertEqual(code, 0, err)
        marker = tp.SPENT_DIR / f"{tp.sha256(exam.read_bytes())}.spent"
        self.assertTrue(marker.is_file())
        self.assertIn(self.pin, marker.read_text())
        before = marker.read_bytes()
        for role in ("student", "teacher", "both"):
            out = self.fresh(f"b-{role}")
            code, _, err = run(self.args(exam, out_dir=out, more=["--role", role]))
            self.assertEqual(code, 2)
            self.assertIn("already predicted once", err)
            self.assertEqual(list(out.iterdir()), [])
        self.assertEqual(marker.read_bytes(), before, "the marker is never replaced")
        copy = gold_file(self.pd / "exam2", extra="p07\ten\tone more line zqxcanary\tnone\t-\t-\t-\tNONE\n")
        self.assertEqual(run(self.args(copy, out_dir=self.fresh("c")))[0], 0, "another exam is another marker")

    def test_a_run_looser_than_the_thresholds_doc_never_spends_an_exam(self):
        """T1 (4 Dec 2026): Test A opens once (D32, D39). A run calibrated looser than docs/thresholds-per-field.md (the fixture's
        TIGHT settings) is refused before the input is opened, nothing written, nothing spent; the same rows trained at the doc's
        own targets and limits are predicted (their thresholds may be NOT REACHED: everything is then asked back, never refused)."""
        tp.LOOSER_RUNS_OK = False
        exam = gold_file(self.pd / "exam")
        out = self.fresh("loose")
        code, _, err = run(self.args(exam, out_dir=out))
        self.assertEqual(code, 2)
        self.assertIn("looser than docs/thresholds-per-field.md in target_a, target_c, min_n, limit_a, limit_c", err)
        self.assertEqual(list(out.iterdir()), [])
        self.assertFalse(tp.SPENT_DIR.exists(), "a refusal about the run spends nothing")
        strict = self.pd / "strict-run"
        a = train_args(self.inp, strict)
        for flag, k in (("--target-a", "target_a"), ("--limit-a", "limit_a"), ("--target-c", "target_c"),
                        ("--limit-c", "limit_c"), ("--min-n", "min_n")):
            a[a.index(flag) + 1] = str(tp.DOC_THRESHOLDS[k])
        code, so, err = run(a)
        self.assertEqual(code, 0, err)
        self.assertIn("; as the thresholds doc", (strict / "manifest.tsv").read_text())
        code, _, err = run(self.args(exam, out_dir=self.fresh("strict"), run_dir=strict, pin=manifest_sha(so)))
        self.assertEqual(code, 0, err)

    def test_side_vocabulary_must_be_said(self):
        a = self.args(gold_file(self.pd))
        a[a.index("--side-vocab") + 1] = "engine"
        code, _, err = run(a)
        self.assertEqual(code, 2)
        self.assertIn("OPEN", err)

    def test_the_manifest_is_pinned(self):
        """M3: a model and the manifest edited together (both hashes changed: reviewer probe P7) are refused by the pin, before
        the input is opened; a pin that is not 64 hex is refused."""
        copy = self.pd / "runcopy"
        shutil.copytree(self.out, copy)
        m = sorted((copy / "models").glob("student-*-s313.hpl"))[0]
        head, params = tp.read_model(m.read_bytes())
        for f in params:
            params[f] = (params[f][0] * 0, params[f][1] * 0)
        new = tp.model_bytes(params, {k: v for k, v in head.items() if k not in ("format", "fields")})
        old = tp.sha256(m.read_bytes())
        m.write_bytes(new)
        man = copy / "manifest.tsv"
        man.write_text(man.read_text().replace(old, tp.sha256(new)))
        missing = self.pd / "no-such-exam.tsv"
        code, _, err = self.predict(missing, run_dir=copy)
        self.assertEqual(code, 2)
        self.assertIn("pinned", err)
        for bad in ("0" * 63, "z" * 64):
            code, _, err = self.predict(missing, pin=bad)
            self.assertEqual(code, 2)
            self.assertIn("64-hex", err)
        self.assertFalse(tp.SPENT_DIR.exists())

    def test_a_manifest_name_never_leaves_the_run(self):
        copy = self.pd / "runcopy"
        shutil.copytree(self.out, copy)
        man = copy / "manifest.tsv"
        m = sorted((copy / "models").glob("student-*-s313.hpl"))[0].name
        text = man.read_text()
        for bad in (text.replace(f"models/{m}", f"models/../../{m}"), text.replace("output\trun.log\t", "output\t..\t"),
                    text.replace(f"models/{m}", "models/.."), text.replace(f"models/{m}", f"/nonexistent-pilot/{m}")):
            self.assertNotEqual(bad, text)
            man.write_text(bad)
            code, _, err = self.predict(self.pd / "no-such-exam.tsv", run_dir=copy, pin=tp.sha256(man.read_bytes()))
            self.assertEqual(code, 2)
            self.assertIn("leave the run folder", err)

    def test_links_refused_at_predict(self):
        exam = gold_file(self.pd / "exam")
        rlink = self.pd / "runlink"
        os.symlink(self.out, rlink)
        code, _, err = self.predict(exam, run_dir=rlink)
        self.assertEqual(code, 2)
        self.assertIn("--run: a symbolic link", err)
        copy = self.pd / "runcopy"
        shutil.copytree(self.out, copy)
        m = sorted((copy / "models").glob("student-*-s313.hpl"))[0]
        moved = self.pd / "elsewhere.hpl"
        shutil.move(m, moved)
        os.symlink(moved, m)          # the same bytes (the hash matches), reached through a link
        code, _, err = self.predict(exam, run_dir=copy)
        self.assertEqual(code, 2)
        self.assertIn("symbolic link", err)
        elink = self.pd / "examlink"
        os.symlink(self.pd / "exam", elink)
        code, _, err = self.predict(elink / "exam.tsv")
        self.assertEqual(code, 2)
        self.assertIn("symbolic link", err)
        olink = self.pd / "outlink"
        os.symlink(self.fresh("real-out"), olink)
        code, _, err = self.predict(exam, out_dir=olink)
        self.assertEqual(code, 2)
        self.assertIn("symbolic link", err)
        self.assertFalse(tp.SPENT_DIR.exists(), "nothing spent")

    def test_the_names_list_is_the_runs_own(self):
        """L2: predict without the run's names list, or with another, is refused (reviewer probe P6)."""
        exam = gold_file(self.pd / "exam")
        code, _, err = self.predict(exam, names=False)
        self.assertEqual(code, 2)
        self.assertIn("same --names", err)
        other = write(self.pd / "names-other.txt", "Zubair\n")
        a = self.args(exam, names=False) + ["--names", str(other)]
        code, _, err = run(a)
        self.assertEqual(code, 2)
        self.assertIn("not the names list", err)
        self.assertFalse(tp.SPENT_DIR.exists())

    def test_tampered_model_refused(self):
        copy = self.pd / "runcopy"
        shutil.copytree(self.out, copy)
        m = sorted((copy / "models").glob("student-*-s315.hpl"))[0]
        b = bytearray(m.read_bytes())
        b[-1] ^= 1
        m.write_bytes(bytes(b))
        code, _, err = self.predict(gold_file(self.pd), run_dir=copy)
        self.assertEqual(code, 2)
        self.assertIn("SHA-256", err)
        self.assertEqual(list(self.pd.glob("PREDICTIONS-*")), [])

    def test_tampered_thresholds_refused(self):
        copy = self.pd / "runcopy"
        shutil.copytree(self.out, copy)
        t = copy / "thresholds-student.tsv"
        t.write_text(t.read_text().replace("1.010", "0.300"))
        code, _, err = self.predict(gold_file(self.pd), run_dir=copy)
        self.assertEqual(code, 2)
        self.assertIn("SHA-256", err)

    def test_a_training_input_is_never_predicted_as_an_exam(self):
        for src in (self.inp["k2"], self.tmp / "rows-1.tsv"):
            copy = write(self.pd / "copy.tsv", src.read_text())
            code, _, err = self.predict(copy)
            self.assertEqual(code, 2)
            self.assertIn("training inputs", err)
            copy.unlink()

    def test_input_and_output_inside_the_repository_refused(self):
        code, _, err = self.predict(tp.ROOT / "docs" / "no-such-exam.tsv")
        self.assertEqual(code, 2)
        self.assertIn("git repository", err)
        code, _, err = self.predict(gold_file(self.pd), out_dir=tp.ROOT / "build" / "no-such-pilot-out")
        self.assertEqual(code, 2)
        self.assertIn("git repository", err)

    def test_an_existing_prediction_is_never_overwritten(self):
        exam = gold_file(self.pd / "exam")
        self.assertEqual(self.predict(exam)[0], 0)
        first = tree(self.pd)
        code, _, err = self.predict(exam)
        self.assertEqual(code, 2)
        self.assertIn("already exists", err)
        self.assertEqual(tree(self.pd), first, "the first run's files are left exactly as they were")

    def test_a_taken_name_refuses_before_any_seed_is_written(self):
        exam = gold_file(self.pd / "exam")
        last = sorted((self.out / "models").glob("student-*-s317.hpl"))[0].stem
        taken = write(self.pd / f"PREDICTIONS-{last}.tsv", "keep\n")
        code, _, err = self.predict(exam)
        self.assertEqual(code, 2)
        self.assertIn("already exists", err)
        self.assertEqual(sorted(p.name for p in self.pd.iterdir()), sorted(["exam", taken.name]), "no partial set of seeds")
        self.assertEqual(taken.read_text(), "keep\n")

    def test_expected_hash_checked(self):
        code, _, err = self.predict(gold_file(self.pd), more=["--expect-sha256", "0" * 64])
        self.assertEqual(code, 2)
        self.assertIn("expected", err)
        self.assertFalse(tp.SPENT_DIR.exists(), "a refused input is not spent")


class Resume(Trained):
    def test_resume_after_a_kill_gives_the_same_files(self):
        out = self.tmp / "killed"
        r = child(train_args(self.inp, out, more=["--test-crash-after", "9"]))
        self.assertEqual(r.returncode, 137, r.stderr)
        self.assertFalse((out / "manifest.tsv").exists())
        # a finished step's file damaged after the kill: its step must be done again, not reused
        victim = sorted((out / "work").glob("oof-s313-f*.f32"))[0]
        victim.write_bytes(b"\0" * 4)
        # a kill inside write_atomic leaves its temporary name behind: never part of the result
        (out / "work" / (victim.name + ".tmp-99999")).write_bytes(b"half")
        (out / "models" / "student-x.hpl.tmp-4242").write_bytes(b"half")
        code, so, err = run(train_args(self.inp, out))
        self.assertEqual(code, 0, err)
        self.assertRegex(so, r"reused [1-9]")
        a, b = tree(self.out), tree(out)
        self.assertEqual(sorted(a), sorted(b))
        for name in a:
            self.assertEqual(a[name], b[name], name)


class FakeE5:
    """Stands in for the e5 teacher's embedder (no torch here): a fixed dense projection of the hashed n-grams."""
    files_sha = "e" * 64

    def __init__(self, folder):
        self.folder = folder

    def embed(self, texts, batch=32):
        s = tp.Sparse.from_texts([tp.SETS.near_key(t) for t in texts], 48)
        X = np.zeros((s.n, 48))
        for r in range(s.n):
            a, b = s.indptr[r], s.indptr[r + 1]
            X[r, s.indices[a:b]] = s.data[a:b]
        return X


class TeacherOnE5(unittest.TestCase):
    """The e5 path end to end with FakeE5: dense teacher features cached as a step, the folder's hash in the model, and predict
    refusing another folder."""

    def setUp(self):
        self.tmp = Path(tempfile.mkdtemp(prefix="pilot-e5-"))
        self.inp = make_inputs(self.tmp)
        self.real, self.real_spent, self.real_loose = tp.E5, tp.SPENT_DIR, tp.LOOSER_RUNS_OK
        tp.E5 = FakeE5
        tp.SPENT_DIR = self.tmp / "spent"
        tp.LOOSER_RUNS_OK = True
        (self.tmp / "e5_hf").mkdir()

    def tearDown(self):
        tp.E5, tp.SPENT_DIR, tp.LOOSER_RUNS_OK = self.real, self.real_spent, self.real_loose
        shutil.rmtree(self.tmp, ignore_errors=True)

    def test_e5_teacher_trains_and_predict_checks_the_model_folder(self):
        out = self.tmp / "rune5"
        code, so, err = run(train_args(self.inp, out, more=["--features", "e5", "--e5-dir", str(self.tmp / "e5_hf")]))
        self.assertEqual(code, 0, err)
        self.assertEqual(len(list((out / "models").glob("teacher-e5head-f1-r*.hpl"))), 5)
        self.assertTrue((out / "work" / "e5-train.f64").is_file())
        head, _ = tp.read_model(sorted((out / "models").glob("teacher-e5head-*.hpl"))[0].read_bytes())
        self.assertEqual(head["e5"]["files_sha256"], FakeE5.files_sha)
        pd = self.tmp / "pred"
        pd.mkdir()
        exam = gold_file(self.tmp / "exam")
        base = ["predict", "--run", str(out), "--expect-manifest-sha256", manifest_sha(so), "--input", str(exam), "--out-dir",
                str(pd), "--side-vocab", "schema", "--role", "teacher", "--names", str(self.inp["names"])]
        code, _, err = run(base)
        self.assertEqual(code, 2)
        self.assertIn("--e5-dir", err)
        FakeE5.files_sha = "f" * 64
        try:
            code, _, err = run(base + ["--e5-dir", str(self.tmp / "e5_hf")])
        finally:
            FakeE5.files_sha = "e" * 64
        self.assertEqual(code, 2)
        self.assertIn("not the model folder", err)
        self.assertEqual(list(pd.iterdir()), [])
        self.assertFalse(tp.SPENT_DIR.exists(), "a refusal about the run spends nothing")
        code, _, err = run(base + ["--e5-dir", str(self.tmp / "e5_hf")])
        self.assertEqual(code, 0, err)
        self.assertEqual(len(list(pd.glob("PREDICTIONS-teacher-e5head-*.tsv"))), 5)


class G0Gate(unittest.TestCase):
    """T1 (4 Dec 2026, C0's review): no training of any kind on real data before the owner signs G0. rows, train and predict
    refuse before any input is read, unless scripts/hudhud_g0.py says G0 is signed; the program itself never sets the switch."""

    def setUp(self):
        self.tmp = Path(tempfile.mkdtemp(prefix="pilot-g0-"))
        self.inp = make_inputs(self.tmp)
        self.real = (tp.G0_FIXTURE_RUN_OK, tp.G0.g0_problem, tp.SPENT_DIR)
        tp.SPENT_DIR = self.tmp / "spent"

    def tearDown(self):
        tp.G0_FIXTURE_RUN_OK, tp.G0.g0_problem, tp.SPENT_DIR = self.real
        shutil.rmtree(self.tmp, ignore_errors=True)

    def test_the_program_never_excuses_itself(self):
        fresh_spec = importlib.util.spec_from_file_location("hudhud_train_pilot_g0", SCRIPT)
        fresh = importlib.util.module_from_spec(fresh_spec)
        fresh_spec.loader.exec_module(fresh)
        self.assertIs(fresh.G0_FIXTURE_RUN_OK, False)
        src = SCRIPT.read_text(encoding="utf-8")
        options = [l for l in src.splitlines() if "add_argument(" in l]
        self.assertTrue(options)
        self.assertFalse([l for l in options if re.search(r"g0|fixture|skip|unsigned", l, re.IGNORECASE)], "no option skips G0")
        self.assertEqual(src.count("G0_FIXTURE_RUN_OK = "), 1, "set once, False, at module level; never from argv or environ")
        self.assertNotIn("environ.get(\"HUDHUD_G0", src)

    def test_rows_train_and_predict_refuse_before_g0(self):
        tp.G0_FIXTURE_RUN_OK = False
        tp.G0.g0_problem = lambda root: "the rollback tag is not in this checkout"
        exam = gold_file(self.tmp / "exam")
        out_rows, out_run, pd = self.tmp / "o" / "rows.tsv", self.tmp / "run", self.tmp / "pred"
        pd.mkdir()
        cases = {"rows": rows_args(self.inp, out_rows), "train": train_args(self.inp, out_run),
                 "predict": ["predict", "--run", str(self.tmp / "no-run"), "--expect-manifest-sha256", "a" * 64, "--input",
                             str(exam), "--out-dir", str(pd), "--side-vocab", "schema"]}
        for cmd, argv in cases.items():
            code, so, err = run(argv)
            self.assertEqual(code, 2, cmd)
            self.assertIn(f"{cmd}: G0 is not signed", err)
            self.assertNotIn("zqxcanary", so + err)
            self.assertNotIn("Traceback", err)
        self.assertFalse(out_rows.exists())
        self.assertFalse(out_run.exists(), "nothing of a run is written")
        self.assertEqual(list(pd.iterdir()), [])
        self.assertFalse(tp.SPENT_DIR.exists(), "no exam is spent")

    def test_the_real_g0_answer_is_asked_with_the_checkouts_root(self):
        tp.G0_FIXTURE_RUN_OK = False
        asked = []
        tp.G0.g0_problem = lambda root: asked.append(Path(root)) or None   # signed: the run goes on
        code, _, err = run(rows_args(self.inp, self.tmp / "rows.tsv"))
        self.assertEqual(code, 0, err)
        self.assertEqual(asked, [tp.ROOT])

    def test_fixtures_run_with_the_tests_switch_and_no_tag(self):
        tp.G0_FIXTURE_RUN_OK = True
        tp.G0.g0_problem = lambda root: "not signed"
        code, _, err = run(rows_args(self.inp, self.tmp / "rows.tsv"))
        self.assertEqual(code, 0, err)


class Units(unittest.TestCase):
    def test_an_unexpected_error_shows_its_type_only(self):
        real = tp.train_run

        def boom(_args):
            raise ValueError("cell zqxcanary leaked")
        tp.train_run = boom
        try:
            code, so, err = run(["train", "--out", "/nonexistent-zz", "--dev-only-no-leak-report", "--k2", "x"])
        finally:
            tp.train_run = real
        self.assertEqual(code, 2)
        self.assertIn("ValueError", err)
        self.assertNotIn("zqxcanary", so + err)

    def test_no_network_after_switch_off(self):
        tp.switch_off_network()
        self.assertEqual(os.environ.get("CUDA_VISIBLE_DEVICES"), "", "CPU only")
        self.assertEqual(os.environ.get("HF_HUB_OFFLINE"), "1")
        with self.assertRaises(OSError):
            socket.create_connection(("127.0.0.1", 9), timeout=1)
        s = socket.socket()
        try:
            with self.assertRaises(OSError):
                s.connect(("127.0.0.1", 9))
        finally:
            s.close()

    def test_wilson_upper_bound_is_the_95_percent_one(self):
        """X08: z = 1.96 (0 of 10 wrong: 0.2775; 1 of 21: 0.2267), never a looser bound."""
        self.assertAlmostEqual(tp.wilson_upper(0, 10), 0.27754, places=4)
        self.assertAlmostEqual(tp.wilson_upper(1, 21), 0.22670, places=4)
        self.assertEqual(tp.wilson_upper(0, 0), 1.0)

    def test_threshold_never_trades_a_hard_zero_for_coverage(self):
        items = [(0.95, "x", True, False, i) for i in range(30)] + [(0.97, "x", False, True, 99)]
        self.assertEqual(tp.choose_threshold(items, 0.9, 0.2, 5), tp.NOT_REACHED)
        self.assertEqual(tp.choose_threshold(items[:30], 0.9, 0.2, 5), 0.30, "without the hard zero it is reached")
        self.assertEqual(tp.choose_threshold([(0.9, "x", True, False, 0)] * 4, 0.9, 0.4, 5), tp.NOT_REACHED, "min-n")

    def test_threshold_needs_the_wilson_bound_under_the_limit(self):
        """X07: 20 right and 1 wrong is 95% right (over a 0.9 target) but its Wilson bound 0.2267 is over a 0.2 limit."""
        items = [(0.95, "x", True, False, i) for i in range(20)] + [(0.95, "x", False, False, 99)]
        self.assertEqual(tp.choose_threshold(items, 0.9, 0.2, 5), tp.NOT_REACHED)
        self.assertEqual(tp.choose_threshold(items, 0.9, 0.23, 5), 0.30)
        self.assertEqual(tp.choose_threshold(items, 0.96, 0.4, 5), tp.NOT_REACHED, "the share right is under the target")

    def test_threshold_needs_every_higher_cut_on_target(self):
        items = [(0.6, "x", True, False, i) for i in range(40)] + [(0.99, "x", False, False, 100 + i) for i in range(5)]
        self.assertEqual(tp.choose_threshold(items, 0.8, 0.4, 5), tp.NOT_REACHED)
        self.assertEqual(tp.choose_threshold(items[:40], 0.8, 0.4, 5), 0.30)

    def test_the_lowest_threshold_that_qualifies_is_taken(self):
        items = [(0.5, "x", False, False, i) for i in range(5)] + [(0.8, "x", True, False, 10 + i) for i in range(40)]
        self.assertEqual(tp.choose_threshold(items, 0.9, 0.2, 5), 0.51)

    def test_calibration_takes_the_highest_seed_and_refuses_an_unstable_spread(self):
        """Per class: the final threshold is the HIGHEST seed's; seeds more than 0.2 apart give NOT REACHED (thresholds doc s.6)."""
        dev = [{"id": f"d{i}", "language": "ur-Latn", "labels": {"meaning": "entry_gave", "payer": "SHOP", "status": "DONE",
                                                                  "ambiguity": "NONE"}} for i in range(30)]
        dev += [{"id": f"q{i}", "language": "en", "labels": {"meaning": "to_get", "payer": "NONE", "status": "QUESTION",
                                                              "ambiguity": "NONE"}} for i in range(10)]

        def probs(wrong_conf):
            p = {}
            for f, c in tp.FIELDS.items():
                p[f] = np.full((len(dev), len(c)), 0.02)
            for i, r in enumerate(dev):
                if r["labels"]["meaning"] == "entry_gave":
                    p["meaning"][i] = [0.95, 0.02, 0.01, 0.01, 0.01]
                else:   # a to_get question read as a payment: wrong and a hard zero, at [wrong_conf]
                    rest = (1.0 - wrong_conf) / 4
                    p["meaning"][i] = [wrong_conf, rest, rest, rest, rest]
                for f in ("payer", "status", "ambiguity"):
                    k = tp.FIELDS[f].index(r["labels"][f])
                    p[f][i] = 0.02 / (len(tp.FIELDS[f]) - 1)
                    p[f][i][k] = 0.98
            return p
        cfg = {"min_n": 5, "target_a": 0.98, "limit_a": 0.2, "target_c": 0.95, "limit_c": 0.2}
        stable = {313: probs(0.25), 314: probs(0.45)}      # seed 313 reaches 0.30, seed 314 needs 0.46: spread 0.16
        thr, md, tsv = tp.calibrate(dev, stable, cfg, "student", "d" * 64)
        self.assertAlmostEqual(thr[("meaning", "entry_gave")], 0.46)
        unstable = {313: probs(0.25), 314: probs(0.60)}    # 0.30 and 0.61: spread 0.31 > 0.2
        thr, md, tsv = tp.calibrate(dev, unstable, cfg, "student", "d" * 64)
        self.assertEqual(thr[("meaning", "entry_gave")], tp.NOT_REACHED)
        line = next(l for l in tsv.decode().splitlines() if l.startswith("meaning\tentry_gave\t"))
        self.assertEqual(line.split("\t")[7:9], ["yes", "yes"], "not reached, unstable")

    def test_decide_every_cut_decides(self):
        """X03-X06: each threshold decide() reads, one step below it, asks back; at it, accepts (a cut at 0.9 everywhere)."""
        thr = {k: 0.9 for k in ALL_CLASSES}
        sure = dict(meaning=("entry_gave", 0.95), payer=("SHOP", 0.95), status=("DONE", 0.95), ambiguity=("NONE", 0.95))
        self.assertEqual(tp.decide(probs_of(**sure), 0, thr)[:3], ("ACCEPT", "entry_gave", "OUT"))
        at = {f: (c, 0.9) for f, (c, _) in sure.items()}
        self.assertEqual(tp.decide(probs_of(**at), 0, thr)[0], "ACCEPT", "a confidence equal to the cut accepts")
        for field, why in (("ambiguity", "ambiguity"), ("meaning", "meaning_unsure"), ("status", "status"),
                           ("payer", "payer_unsure")):
            low = dict(sure, **{field: (sure[field][0], 0.89)})
            self.assertEqual(tp.decide(probs_of(**low), 0, thr)[::3], ("CLARIFY", why), field)
        self.assertEqual(tp.decide(probs_of(**dict(sure, payer=("PARTY", 0.95))), 0, thr)[::3], ("CLARIFY", "payer_disagrees"))
        self.assertEqual(tp.decide(probs_of(**dict(sure, status=("FUTURE", 0.95))), 0, thr)[0], "CLARIFY")
        self.assertEqual(tp.decide(probs_of(**dict(sure, ambiguity=("AMOUNT", 0.95))), 0, thr)[0], "CLARIFY")
        got = dict(sure, meaning=("entry_got", 0.95), payer=("PARTY", 0.95))
        self.assertEqual(tp.decide(probs_of(**got), 0, thr)[:3], ("ACCEPT", "entry_got", "IN"))
        q = dict(sure, meaning=("to_get", 0.95), payer=("NONE", 0.95), status=("QUESTION", 0.95))
        self.assertEqual(tp.decide(probs_of(**q), 0, thr)[:3], ("ACCEPT", "to_get", "TO_GET"))
        self.assertEqual(tp.decide(probs_of(**dict(q, meaning=("to_give", 0.95))), 0, thr)[:3], ("ACCEPT", "to_give", "TO_GIVE"))
        self.assertEqual(tp.decide(probs_of(**dict(q, status=("FUTURE", 0.95))), 0, thr)[::3], ("CLARIFY", "status"))
        self.assertEqual(tp.decide(probs_of(**dict(q, status=("QUESTION", 0.89))), 0, thr)[::3], ("CLARIFY", "status"))
        self.assertEqual(tp.decide(probs_of(**dict(q, meaning=("none", 0.95))), 0, thr)[:3], ("ACCEPT", "none", None))
        self.assertEqual(tp.decide(probs_of(**sure), 0, {})[0], "CLARIFY", "nothing reached: nothing accepted")

    def test_gold_and_field_hard_zeros(self):
        """X13, X16, X17: an untaught meaning is a CLARIFY gold; payer SHOP/PARTY swapped and a non-DONE status read as DONE are
        hard zeros; a row whose decision gold is not taught (M4) is no gold at all."""
        def r(**lab):
            base = {"meaning": "entry_gave", "payer": "SHOP", "status": "DONE", "ambiguity": "NONE"}
            base.update(lab)
            return {"id": "x", "language": "ur-Latn", "labels": base}
        self.assertEqual(tp.gold_of(r(meaning=None)), ("CLARIFY", None))
        self.assertEqual(tp.gold_of(r(ambiguity="AMOUNT", meaning="entry_got", payer="PARTY")), ("CLARIFY", "IN"))
        self.assertEqual(tp.gold_of(r()), ("ACCEPT", "OUT"))
        self.assertEqual(tp.gold_of(r(ambiguity=None)), (None, None))
        self.assertEqual(tp.gold_of(r(status=None)), (None, None))
        self.assertEqual(tp.gold_of(r(meaning="to_get", payer=None, status=None)), ("ACCEPT", "TO_GET"))
        p = probs_of(payer=("PARTY", 0.9))
        self.assertEqual(tp.field_rows([r()], p, "payer")[0][1:4], ("PARTY", False, True))
        p = probs_of(status=("DONE", 0.9))
        self.assertEqual(tp.field_rows([r(meaning="none", payer="PARTY", status="FUTURE")], p, "status")[0][1:4],
                         ("DONE", False, True))
        self.assertEqual(tp.field_rows([r(status="FUTURE")], probs_of(status=("NEGATED", 0.9)), "status")[0][3], False)
        p = probs_of(meaning=("entry_got", 0.9))
        self.assertEqual(tp.field_rows([r(status=None)], p, "meaning")[0][1:4], ("entry_got", False, True))
        self.assertEqual(tp.field_rows([r(ambiguity=None)], p, "ambiguity"), [])
        self.assertEqual(tp.field_rows([r(ambiguity="AMOUNT")], probs_of(ambiguity=("NONE", 0.9)), "ambiguity")[0][3], True)

    def test_seed_metrics_count_every_kind(self):
        """X14: a money ambiguity accepted is a money false accept; an unknown gold is counted apart, never as a decision."""
        def r(**lab):
            base = {"meaning": "entry_got", "payer": "PARTY", "status": "DONE", "ambiguity": "NONE"}
            base.update(lab)
            return {"id": "x", "language": "ur-Latn", "labels": base}
        dev = [r(ambiguity="AMOUNT"), r(), r(ambiguity=None), r(meaning="entry_gave", payer="SHOP")]
        p = {f: np.concatenate([probs_of(meaning=("entry_got", 0.95), payer=("PARTY", 0.95))[f]] * 4) for f in tp.FIELDS}
        thr = {k: 0.9 for k in ALL_CLASSES}
        m, fields = tp.seed_metrics(dev, p, thr)
        self.assertEqual((m["false_accept"], m["money_false_accept"], m["correct_accept"], m["wrong_side"],
                          m["gold_unknown_rows"], m["gold_accept_rows"], m["gold_clarify_rows"]), (1, 1, 1, 1, 1, 2, 1))
        self.assertEqual(fields["wrong_side_at_argmax"], 1)
        self.assertTrue(tp._is_false_accept(dev[0], p, 0, thr))
        self.assertFalse(tp._is_false_accept(dev[2], p, 2, thr), "an unknown gold is never a false accept")

    def test_gate_validity_reads_every_part_of_the_manifest(self):
        """M1: VALID only with one VALID line bound to the rows file, the rows file named, and every leak report bound to it."""
        h, o = "a" * 64, "b" * 64
        good = [["run", "gate validity", "-", h, "VALID: leak report clean"], ["run", "rows file", "9", h, "x"],
                ["leak-report", "g.txt", "9", "c" * 64, f"clean; bound to rows sha256 {h}"]]
        self.assertIsNone(tp.gate_valid(good))
        bad = {"NOT VALID": [["run", "gate validity", "-", "-", "NOT VALID FOR A GATE: dev-only"]] + good[1:],
               "two validity lines": good + [good[0]],
               "validity bound elsewhere": [good[0][:3] + [o, good[0][4]]] + good[1:],
               "no rows file": [good[0], good[2]],
               "no leak report": good[:2],
               "a leak report bound elsewhere": good + [["leak-report", "h.txt", "9", "d" * 64, f"bound to rows sha256 {o}"]]}
        for what, rows in bad.items():
            self.assertIsNotNone(tp.gate_valid(rows), what)

    def test_the_calibration_settings_are_read_from_the_manifest(self):
        """T1 (4 Dec 2026): predict reads the run's five settings from their numbers; each one looser than the doc alone refuses;
        the doc's own values and stricter ones pass; a missing, doubled or unreadable line refuses (fail closed)."""
        doc = dict(tp.DOC_THRESHOLDS)
        fresh_spec = importlib.util.spec_from_file_location("hudhud_train_pilot_fresh", SCRIPT)
        fresh = importlib.util.module_from_spec(fresh_spec)
        fresh_spec.loader.exec_module(fresh)
        self.assertIs(fresh.LOOSER_RUNS_OK, False, "the program itself never excuses a looser run")

        def line(cfg, note="; as the thresholds doc"):
            return ["run", "thresholds", "-", "-",
                    ", ".join(f"{k} {cfg[k]}" for k in ("target_a", "limit_a", "target_c", "limit_c", "min_n")) + note]
        real = tp.LOOSER_RUNS_OK
        tp.LOOSER_RUNS_OK = False
        try:
            self.assertIsNone(tp.thresholds_problem([line(doc)]))
            self.assertIsNone(tp.thresholds_problem([line(dict(doc, target_a=0.99, limit_a=0.005, min_n=40))]), "stricter")
            for k, v in (("target_a", 0.97), ("limit_a", 0.02), ("target_c", 0.94), ("limit_c", 0.06), ("min_n", 19)):
                why = tp.thresholds_problem([line(dict(doc, **{k: v}))])
                self.assertIsNotNone(why, k)
                self.assertIn(k, why)
            # the words of the note are not what decides: a looser line that claims to be the doc's is still refused
            self.assertIsNotNone(tp.thresholds_problem([line(dict(doc, limit_a=0.4))]))
            for what, rows in {"no line": [], "two lines": [line(doc), line(doc)],
                               "unreadable": [["run", "thresholds", "-", "-", "as the thresholds doc"]],
                               "not a number": [line(dict(doc, target_a="x"))],
                               "nan": [line(dict(doc, target_a=float("nan")))]}.items():
                self.assertIsNotNone(tp.thresholds_problem(rows), what)
            tp.LOOSER_RUNS_OK = True
            self.assertIsNone(tp.thresholds_problem([line(dict(doc, limit_a=0.4))]), "the fixtures' switch")
            self.assertIsNotNone(tp.thresholds_problem([]), "the switch never excuses a missing line")
        finally:
            tp.LOOSER_RUNS_OK = real

    def test_t_clarify_counts_only_taught_ambiguity(self):
        dev = [{"labels": {"ambiguity": None}} for _ in range(4)] + [{"labels": {"ambiguity": "AMOUNT"}} for _ in range(4)]
        untaught = [(0.5, "x", True, False, i) for i in range(4)]
        self.assertEqual(tp.t_clarify(untaught, 0.9, 4, dev), 0.9, "an untaught ambiguity does not warrant asking back")
        taught = [(0.5, "x", True, False, 4 + i) for i in range(4)]
        self.assertEqual(tp.t_clarify(taught, 0.9, 4, dev), 0.30)

    def test_the_thresholds_file_is_checked(self):
        """L5: every class decide() reads, once, each a number from 0.30 to 1.01."""
        good = ["field\tclass\tt_accept"] + [f"{f}\t{c}\t0.900" for f, c in ALL_CLASSES]
        self.assertEqual(len(tp.read_thresholds("\n".join(good).encode())), len(ALL_CLASSES))
        for bad in (good[:-1], good + [good[1]], [good[0]] + [good[1].replace("0.900", "nan")] + good[2:],
                    [good[0]] + [good[1].replace("0.900", "0.200")] + good[2:],
                    [good[0]] + [good[1].replace("0.900", "x")] + good[2:], ["field\tclass"] + good[1:],
                    good + ["meaning\tentry_gave"]):
            with self.assertRaises(tp.Refused):
                tp.read_thresholds("\n".join(bad).encode())

    def test_model_file_round_trip_and_format_checks(self):
        rng = np.random.default_rng(1)
        params = {f: (rng.normal(size=(16, len(c))), rng.normal(size=len(c))) for f, c in tp.FIELDS.items()}
        data = tp.model_bytes(params, {"dim": 16, "version": "v"})
        head, back = tp.read_model(data)
        self.assertEqual(head["format"], tp.FORMAT_VERSION)
        for f in tp.FIELDS:
            self.assertTrue(np.allclose(back[f][0], params[f][0].astype(np.float32)))
        # L6: every damage is a refusal that says what is wrong, never an internal error
        hl = int.from_bytes(data[8:12], "little")
        for bad, words in ((data + b"x", "not the size"), (b"XXXX" + data[4:], "format"), (data[:-4], "not the size"),
                           (data[:10], "cut short"), (data[:12] + b"x" + data[13:], "JSON"),
                           (data.replace(b'"dim":16', b'"dim":17'), "not the size"),
                           (tp.model_bytes(params, {"dim": "x", "version": "v"}), "whole-number size"),
                           (tp.model_bytes(params, {"dim": 16.0, "version": "v"}), "whole-number size"),
                           (data[:8] + (hl + 10 ** 6).to_bytes(4, "little") + data[12:], "runs past")):
            with self.assertRaises(tp.Refused, msg=words) as cm:
                tp.read_model(bad)
            self.assertIn(words, str(cm.exception))

    def test_the_seed_drives_initialisation_and_batch_order(self):
        X = tp.Sparse.from_texts([f"qqname ko qqnum diye {i}" for i in range(12)], 64)
        hard = {f: np.array([i % len(c) for i in range(12)]) for f, c in tp.FIELDS.items()}
        cfg = {"alpha": 0.5, "temperature": 2.0, "lr": 0.05, "l2": 1e-4, "batch": 4, "epochs": 2}
        a = tp.train_heads(X, hard, {}, cfg, 313, "teacher")
        b = tp.train_heads(X, hard, {}, cfg, 313, "teacher")
        c = tp.train_heads(X, hard, {}, cfg, 314, "teacher")
        for f in tp.FIELDS:
            self.assertTrue(np.array_equal(a[f][0], b[f][0]), f)
            self.assertFalse(np.array_equal(a[f][0], c[f][0]), f)

    def test_an_untaught_label_teaches_nothing(self):
        """M4 end to end: a row with -1 for a field leaves that head exactly as a run without the row leaves it."""
        X = tp.Sparse.from_texts([f"qqname ko qqnum diye {i}" for i in range(8)], 64)
        hard = {f: np.array([i % len(c) for i in range(8)]) for f, c in tp.FIELDS.items()}
        cfg = {"alpha": 0.5, "temperature": 2.0, "lr": 0.05, "l2": 0.0, "batch": 8, "epochs": 3}
        a = tp.train_heads(X, hard, {}, cfg, 1, "t")
        hard2 = dict(hard, status=np.full(8, -1))
        b = tp.train_heads(X, hard2, {}, cfg, 1, "t")
        self.assertFalse(np.array_equal(a["status"][0], b["status"][0]))
        init = tp.train_heads(X, dict(hard, status=np.full(8, -1)), {}, dict(cfg, epochs=0), 1, "t")
        self.assertTrue(np.allclose(b["status"][0], init["status"][0]), "no status label: the status head never moves")

    def test_an_output_name_that_is_a_link_is_never_followed(self):
        d = Path(tempfile.mkdtemp(prefix="pilot-link-"))
        try:
            target = write(d / "elsewhere.txt", "keep")
            os.symlink(target, d / "out.tsv")
            with self.assertRaises(tp.Refused):
                tp.write_atomic(d / "out.tsv", b"new")
            self.assertEqual(target.read_text(), "keep")
            self.assertTrue((d / "out.tsv").is_symlink())
        finally:
            shutil.rmtree(d, ignore_errors=True)

    def test_payer_and_status_learn_from_hard_labels_only(self):
        X = tp.Sparse.from_texts([f"qqname ko qqnum diye {i}" for i in range(12)], 64)
        hard = {f: np.array([i % len(c) for i in range(12)]) for f, c in tp.FIELDS.items()}
        cfg = {"alpha": 0.5, "temperature": 2.0, "lr": 0.05, "l2": 1e-4, "batch": 4, "epochs": 2}
        soft = {f: np.full((12, len(c)), 1.0 / len(c)) for f, c in tp.FIELDS.items()}
        skewed = dict(soft, payer=np.tile(np.eye(3)[0], (12, 1)), status=np.tile(np.eye(6)[0], (12, 1)))
        a = tp.train_heads(X, hard, soft, cfg, 1, "t")
        b = tp.train_heads(X, hard, skewed, cfg, 1, "t")
        for f in tp.HARD_ONLY:
            self.assertTrue(np.array_equal(a[f][0], b[f][0]), f)
        c = tp.train_heads(X, hard, dict(soft, meaning=np.tile(np.eye(5)[0], (12, 1))), cfg, 1, "t")
        self.assertFalse(np.array_equal(a["meaning"][0], c["meaning"][0]), "meaning does learn from the teacher")

    def test_hash_features_are_stable(self):
        a = tp.Sparse.from_texts(["qqname ko qqnum diye"], 1024)
        b = tp.Sparse.from_texts(["qqname ko qqnum diye"], 1024)
        self.assertTrue(np.array_equal(a.indices, b.indices) and np.array_equal(a.data, b.data))
        self.assertAlmostEqual(float((a.data ** 2).sum()), 1.0)

    def test_tag_hit_names_every_protected_and_measured_word(self):
        """X01: 'measured' and each measured set's name are tags, as are the protected words."""
        for cell in ("measured-set-3", "Heldout", "owner_1000", "review-o", "sealed", "reserve_R", "test-a-07"):
            self.assertTrue(tp.tag_hit(cell), cell)
        for cell in ("", "RS-36", "k2-gen-1", "additions", "sit-G1"):
            self.assertFalse(tp.tag_hit(cell), cell)


if __name__ == "__main__":
    unittest.main(verbosity=1)
