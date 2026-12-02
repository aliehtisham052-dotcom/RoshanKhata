#!/usr/bin/env python3
"""Tests of the independent review's findings after the audit-hardening commit (1 Dec 2026):
    python3 -I scripts/test_hudhud_review_fixes.py

  M1  is_claude_input is fail-safe (an unknown, misspelt or empty source is Claude-input); the ledger refuses a source that is not
      one of hudhud_cycle.SOURCES (row number only); class_tokens reads `Parent`, `parent =x`, `parent＝x`, a bare `parent`; the
      ledger's source words in a protected file are normalised (`claude_input`, `claude input`, `claude-input.`)
  L1  every problem message that can carry a row of an additions or protected file is id-only (phone digits, language, meaning,
      label and source cells, label conflicts, leakage, the bank-additions ledger check)
  L2  a symlinked sub-folder inside a protected folder is refused (fail closed), never skipped
  L3  hudhud_paths: wider test-a separators, more look-alikes, Urdu/Hindi spellings, 8.3 short names; the repo's own files pass
  L4  the gate's exact checks use the folded key (hudhud_sets.key)
  L5  the fold merges ے with ی on purpose (pinned)
  L6  hudhud_sets.py and the ledger say an unexpected exception by its type only, exit 2
  L7  hudhud_cycle.sh: --generative alone is NOT CHECKED (exit 2); an unknown option is never echoed

Invented fixtures only, in temporary folders OUTSIDE the repository; nothing of the owner's is read."""
import importlib.util
import io
import os
import shutil
import subprocess
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / ("build/hudhud-review-fixes-test" + os.environ.get("HUDHUD_TEST_RUN", ""))  # one folder per run (2 Dec 2026)
WATCHED = [ROOT / "shared/src/jvmSharedTest/resources/hudhud/bank.tsv", ROOT / "app/src/main/assets/hudhud/sense.bin",
           ROOT / "docs/hudhud-bank-additions.tsv", ROOT / "scripts/gen_hudhud_bank.py"]


def _load(name):
    spec = importlib.util.spec_from_file_location(name, ROOT / "scripts" / f"{name}.py")
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


C = _load("hudhud_cycle")
L = _load("hudhud_claude_input_ledger")
S = _load("hudhud_sets")
P = _load("hudhud_paths")
PROTECTED = "beech ke mahine ka bijli bill bhi dukaan ke khate mein likh dena abhi"   # invented, plays a protected row
SECRET = "kharbooza"                                                                     # an invented word that must never be printed
PHONE = "0300 1112223"                                                                   # invented (listed in check_invented_numbers INVENTED)


def run(fn, argv):
    buf = io.StringIO()
    with redirect_stdout(buf):
        try:
            rc = fn(argv)
        except SystemExit as e:
            print(e)
            rc = 2
    return rc, buf.getvalue()


class Base(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.before = {p: p.read_bytes() for p in WATCHED if p.exists()}

    @classmethod
    def tearDownClass(cls):
        for p, b in cls.before.items():
            assert p.read_bytes() == b, f"the review-fix tests changed {p}"
        shutil.rmtree(OUT, ignore_errors=True)

    def setUp(self):
        self._t = tempfile.TemporaryDirectory()
        self.d = Path(self._t.name)

    def tearDown(self):
        self._t.cleanup()

    def put(self, rel, lines):
        p = self.d / rel
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text("".join(l + "\n" for l in lines), encoding="utf-8")
        return p


# ---------------------------------------------------------------------------------------------------------------- M1
class M1FailSafeSource(Base):
    SPELLINGS = ("Pair", "PAIR", "claude_input", "Claude-input", "claude input", "synthetic​", "owner", "", "other",
                 "human", "Synthetic.", "ｐａｉｒ")   # the last: full-width "pair"

    def test_m1_every_unknown_or_misspelt_source_is_claude_input(self):
        for src in self.SPELLINGS + tuple(C.SOURCES):
            self.assertTrue(C.is_claude_input(src, ""), repr(src))
            self.assertTrue(C.is_claude_input(src, "x;label=human;parent=owner"), repr(src))

    def test_m1_norm_source_reads_the_spellings_as_their_sources(self):
        for src, want in (("Pair", "pair"), ("PAIR", "pair"), ("claude_input", "claude-input"), ("Claude-input", "claude-input"),
                          ("claude input", "claude-input"), ("claude-input.", "claude-input"), ("synthetic​", "synthetic"),
                          ("ｐａｉｒ", "pair")):
            self.assertEqual(C.norm_source(src), want, repr(src))

    def test_m1_class_tokens_reads_every_spelling_of_parent(self):
        for cls in ("parent=owner", "Parent=Owner", "parent =owner", "parent= owner", "parent＝owner", "x;PARENT = OWNER"):
            self.assertEqual(C.class_tokens(cls).get("parent"), "owner", repr(cls))
            self.assertEqual(C.declared_parent(cls), "owner", repr(cls))
        for cls in ("parent", "Parent", "x; parent ;y"):
            self.assertIn("parent", C.class_tokens(cls), repr(cls))
        self.assertNotIn("parent", C.class_tokens("pair:side;label=rule"))
        self.assertEqual(C.class_tokens("label = Claude").get("label"), "claude")

    def test_m1_the_summary_never_echoes_an_unknown_source_cell(self):
        s = C.claude_input_summary([(1, "en", "m", "a", SECRET, ""), (2, "en", "m", "b", "pair", "pair:x;parent =human")])
        self.assertEqual(s["total"], 2)
        self.assertEqual(s["by_source"], {"unknown source": 1, "pair (parent=human declared, unverified)": 1})
        self.assertNotIn(SECRET, C.claude_input_line(s))

    def test_m1_the_proven_bypass_is_now_refused(self):
        """The reviewer's proof: a `Claude-input` row and a `PAIR / parent =owner` row whose sentence is a line of the --sealed
        folder passed as "Claude-input rows: 0 ... OK"."""
        add = self.put("add.tsv", ["\t".join(["ur-Latn", "entry_got", PROTECTED, "Claude-input", "c;label=rule"]),
                                   "\t".join(["ur-Latn", "entry_got", PROTECTED + " ji", "PAIR", "pair:x;label=rule;parent =owner"])])
        prot = self.put("p/s.txt", [PROTECTED])
        rc, said = run(L.check, ["--check", "--additions", str(add), "--sealed", str(prot)])
        self.assertEqual(rc, 1, said)
        self.assertIn("Claude-input rows: 2", said)
        self.assertNotIn("ledger OK", said)
        self.assertIn("add.tsv:1: the source column is not one of", said)
        self.assertIn("add.tsv:2: the source column is not one of", said)
        self.assertIn("is the same sentence as Claude-input additions:1", said)
        self.assertNotIn("bijli", said)

    def test_m1_the_ledger_refuses_an_unknown_source_even_without_a_hit(self):
        add = self.put("add.tsv", ["\t".join(["ur-Latn", "entry_got", "chai ka intezam kal subah karna hai", SECRET, "c;label=rule"])])
        prot = self.put("p/s.txt", [PROTECTED])
        rc, said = run(L.check, ["--check", "--additions", str(add), "--sealed", str(prot)])
        self.assertEqual(rc, 1, said)
        self.assertNotIn(SECRET, said)
        rc, said = run(L.list_rows, ["--list-claude-input", "--additions", str(add)])
        self.assertEqual(rc, 1, said)
        self.assertIn("unknown source 1", said)

    def test_m1_remove_drops_an_unknown_source_row_too(self):
        add = self.put("add.tsv", ["\t".join(["ur-Latn", "entry_got", "chai ka intezam kal subah karna hai", "Owner", "c"])])
        out = self.d / "kept.tsv"
        rc, said = run(L.remove_rows, ["--remove-claude-input", "--additions", str(add), "--out", str(out)])
        self.assertEqual(rc, 0, said)
        self.assertEqual(out.read_text(encoding="utf-8"), "")

    def test_m1_protected_source_words_are_normalised(self):
        for cell in ("claude_input", "claude input", "claude-input.", "Claude-Input", "PAIR", "pair :side", "Synthetic​",
                     "written by; checklog_class", "old bank"):
            self.assertIsNotNone(L.source_words_problem([cell.lower()], C), repr(cell))
            self.assertIsNotNone(L.source_words_problem([cell], C), repr(cell))
        for cell in ("owner", "human annotator", "shopkeeper", "repair shop", "claudette"):
            self.assertIsNone(L.source_words_problem([cell], C), repr(cell))

    def test_m1_a_protected_line_tagged_claude_input_with_a_space_is_refused(self):
        add = self.put("add.tsv", ["\t".join(["ur-Latn", "entry_got", "chai ka intezam kal subah karna hai", "synthetic", "c;label=rule"])])
        prot = self.put("p/s.tsv", ["sentence\tsource", f"{PROTECTED}\tclaude input"])
        rc, said = run(L.check, ["--check", "--additions", str(add), "--sealed", str(prot)])
        self.assertEqual(rc, 1, said)
        self.assertIn("carries the Claude source 'claude-input'", said)
        self.assertNotIn("bijli", said)

    def test_m1_the_bank_additions_ledger_still_passes(self):
        rc, said = run(C.ledger_check, [])
        self.assertEqual(rc, 0, said)
        rows, bad = L.claude_rows(str(C.LEDGER))
        self.assertEqual(bad, [])


# ---------------------------------------------------------------------------------------------------------------- L1
class L1IdOnly(Base):
    def test_l1_phone_problem_never_says_the_digits(self):
        for text in (f"{{NAME}} ko {PHONE} par call karo", "{NAME} ko +92 300 1112223 par call karo", "call 03001112223 now"):
            why = S.phone_problem(text)
            self.assertIsNotNone(why, text)
            for d in ("1112223", "111"):
                self.assertNotIn(d, why, text)

    def test_l1_gate_and_leak_only_files_carry_no_digits(self):
        add = self.put("add.tsv", ["\t".join(["ur-Latn", "entry_got", f"{{NAME}} ko {PHONE} par call karo", "synthetic", "c"])])
        for mode, name in (([], "gate.txt"), (["--leak-only"], "gate-leak-only.txt")):
            out = OUT / ("l1" + "".join(mode))
            rc, said = run(C.gate, ["--additions", str(add), "--out", str(out), "--allow-no-protected", *mode])
            self.assertEqual(rc, 1, said)
            text = (out / name).read_text(encoding="utf-8")
            self.assertIn("phone-shaped number", text)
            self.assertNotIn("1112223", text + said)

    def test_l1_sets_check_never_echoes_a_cell(self):
        engine = S.Engine()
        recs = [{"source": "more/x.tsv:1", "text": f"{SECRET} ji", "language": SECRET, "split": "train", "meaning": SECRET},
                {"source": "more/x.tsv:2", "text": f"aaj {SECRET} ne {PHONE} likha", "language": "ur-Latn", "split": "train",
                 "meaning": "entry_got"},
                {"source": "more/x.tsv:3", "text": f"aaj {SECRET} ne {PHONE} likha", "language": "ur-Latn", "split": "heldout",
                 "meaning": "entry_gave"}]
        problems = []
        S.check(engine, recs, problems)
        said = "\n".join(problems)
        self.assertIn("more/x.tsv:1: the language is not one of the nine", said)
        self.assertIn("label conflict", said)
        self.assertIn("leakage: the train sentence at more/x.tsv:2", said)
        self.assertNotIn(SECRET, said)
        self.assertNotIn("1112223", said)

    def test_l1_the_ledgers_label_and_source_messages_are_id_only(self):
        rows = [{"line": 3, "source": SECRET, "class": f"label={SECRET}", "text": "x"},
                {"line": 4, "source": SECRET, "class": "label=claude", "text": "x"},
                {"line": 5, "source": SECRET, "class": "c", "text": "x"}]
        said = "\n".join(L.label_problems(rows))
        self.assertEqual(said.count("additions:"), 3)
        self.assertNotIn(SECRET, said)
        problems = []
        C.read_additions(self.put("a.tsv", ["\t".join(["ur-Latn", "entry_got", "x y z", "synthetic", f"label=claude;{SECRET}"])]),
                         problems)
        self.assertTrue(problems)
        self.assertNotIn(SECRET, "\n".join(problems))

    def test_l1_the_bank_additions_ledger_check_is_id_only(self):
        f = self.put("led.tsv", [C.ledger_header().rstrip("\n"),
                                 "\t".join(["2026-12-01", "abc", "ur-Latn", "entry_got", SECRET, "c", f"{SECRET} {PHONE}"]),
                                 "\t".join(["2026-12-01", "abc", SECRET, "entry_got", "synthetic", "c", f"{SECRET} ji"])])
        old = C.LEDGER
        try:
            C.LEDGER = f
            rc, said = run(C.ledger_check, [])
        finally:
            C.LEDGER = old
        self.assertEqual(rc, 1, said)
        self.assertIn("led.tsv row 1", said)
        self.assertIn("led.tsv row 2", said)
        self.assertNotIn(SECRET, said)
        self.assertNotIn("1112223", said)


# ---------------------------------------------------------------------------------------------------------------- L2
class L2LinkedSubFolder(Base):
    def test_l2_a_symlinked_sub_folder_is_refused(self):
        self.put("elsewhere_kharbooza/hidden.tsv", [PROTECTED])
        self.put("prot/a.txt", ["chai ka intezam kal subah karna hai"])
        (self.d / "prot/sub").symlink_to(self.d / "elsewhere_kharbooza", target_is_directory=True)
        with self.assertRaises(SystemExit) as e:
            S.protected_files(self.d / "prot", "t", "--sealed")
        self.assertIn("linked sub-folder", str(e.exception))
        self.assertNotIn(SECRET, str(e.exception))
        self.assertNotIn("bijli", str(e.exception))
        with self.assertRaises(SystemExit):
            S.sealed_records(self.d / "prot")

    def test_l2_a_plain_sub_folder_is_still_read(self):
        self.put("prot/a.txt", ["chai ka intezam kal subah karna hai"])
        self.put("prot/sub/b.txt", [PROTECTED])
        self.assertEqual(sorted(s for _, s in S.protected_files(self.d / "prot", "t", "--sealed")), ["a.txt", "sub/b.txt"])


# ---------------------------------------------------------------------------------------------------------------- L3
class L3PathRule(Base):
    REFUSED = ("test – a", "test__a", "test(a)", "test‐a", "test―a", "test+a", "test~a", "test a", "test - a",
               "RESERV~1", "SITUAT~1", "SEALED~1", "TEST-A~1", "UNSEAL~1", "reserv~12.tsv",
               "سیلڈ", "سيلڈ", "सील्ड",
               "रिज़र्व", "रिजर्व", "ریزرو",
               "سیچویشن", "حالات",
               "Ꭱeserve", "sɛaled", "Ꮪealed", "Ꮮog_ᏚeaᏞed", "reserᏙe", "sеɑled",
               "\uab71eserve", "\uabaaealed")
    ALLOWED = ("test_hudhud_cycle.py", "latest_actions.tsv", "contest-amounts.tsv", "androidTest", "test_additions.tsv",
               "testament", "RESEAR~1", "PROGRA~1", "DOCUME~1", "test-ab", "tests_a1", "latest a")

    def test_l3_refused_names(self):
        for name in self.REFUSED:
            self.assertIsNotNone(P.protected_path_problem(f"/nonexistent_l3/{name}/rows.tsv"), repr(name))

    def test_l3_allowed_names(self):
        for name in self.ALLOWED:
            self.assertIsNone(P.protected_path_problem(f"/nonexistent_l3/{name}/rows.tsv"), repr(name))

    def test_l3_no_new_refusal_of_the_repositorys_own_files(self):
        """As the manifest calls it (root=ROOT): only the three files whose own names carry "sealed" (refused before this review
        too) are refused; nothing else of `git ls-files`."""
        r = subprocess.run(["git", "ls-files", "-z"], cwd=ROOT, capture_output=True, timeout=60)
        if r.returncode != 0:
            self.skipTest("no git")
        files = [f for f in r.stdout.decode("utf-8").split("\0") if f]
        refused = sorted(f for f in files if P.protected_path_problem(ROOT / f, root=ROOT))
        self.assertTrue(all("sealed" in Path(f).name.lower() for f in refused), refused)
        self.assertLessEqual(len(refused), 3, refused)


# ---------------------------------------------------------------------------------------------------------------- L4
class L4FoldedExactKey(Base):
    def test_l4_a_heldout_sentence_with_a_zero_width_space_is_caught_by_the_exact_check(self):
        bank, held = S.BANK.read()
        lang, meaning, text = next((l, m, t) for l, m, t in held if t.isascii() and " " in t and l == "ur-Latn")
        disguised = text.replace(" ", " ​", 1)
        add = self.put("add.tsv", ["\t".join([lang, meaning, disguised, "synthetic", "c"])])
        rc, said = run(C.gate, ["--additions", str(add), "--out", str(OUT / "l4"), "--allow-no-protected", "--leak-only"])
        self.assertEqual(rc, 1, said)
        self.assertIn("additions:1: LEAKAGE: it is a heldout sentence", said)
        self.assertNotIn(text, said)


# ---------------------------------------------------------------------------------------------------------------- L5
class L5FoldPinned(Base):
    def test_l5_yeh_barree_is_folded_with_farsi_yeh_on_purpose(self):
        """PINNED TRADE-OFF (review L5, 1 Dec 2026): hudhud_sets.fold maps ے (yeh barree) to ی although Hudhud's own reader keeps
        them apart, so about 24 real Urdu key pairs are merged for the LEAK key (ہی/ہے, کی/کے, ...). That fails safe: a leak is
        never missed for this letter, at the cost of a few extra exact/near hits a person reads. Changing it is a decision, not a
        clean-up: change this test with it."""
        self.assertEqual(S.key("ہے"), S.key("ہی"))        # ہے / ہی
        self.assertEqual(S.key("کے"), S.key("کی"))        # کے / کی
        self.assertEqual(S.fold("ے"), "ی")


# ---------------------------------------------------------------------------------------------------------------- L6
class L6TypeOnly(Base):
    def test_l6_sets_and_ledger_say_only_the_exception_type(self):
        for mod, who in ((_load("hudhud_sets"), "hudhud_sets"), (_load("hudhud_claude_input_ledger"), "hudhud_claude_input_ledger")):
            def boom(argv):
                raise ValueError(f"{SECRET} /x/Sealed/r.tsv")
            mod.main = boom
            rc, said = run(mod.guarded_main, [])
            self.assertEqual(rc, 2, who)
            self.assertIn("ValueError", said, who)
            self.assertIn(who, said)
            self.assertNotIn(SECRET, said, who)

    def test_l6_expected_refusals_keep_their_words(self):
        Lm = _load("hudhud_claude_input_ledger")

        def refuse(argv):
            raise SystemExit("hudhud_claude_input_ledger: a sealed file must be OUTSIDE the repository")
        Lm.main = refuse
        with self.assertRaises(SystemExit) as e:
            Lm.guarded_main([])
        self.assertIn("OUTSIDE", str(e.exception))

    def test_l6_the_real_entry_points_use_guarded_main(self):
        for f in ("hudhud_sets.py", "hudhud_claude_input_ledger.py"):
            self.assertIn("sys.exit(guarded_main(sys.argv[1:]))", (ROOT / "scripts" / f).read_text(encoding="utf-8"), f)


# ---------------------------------------------------------------------------------------------------------------- L7
STUB = r'''import sys, os
open(os.environ["STUB_LOG"], "a").write(os.path.basename(sys.argv[0]) + " " + " ".join(sys.argv[1:]) + "\n")
if len(sys.argv) > 1 and sys.argv[1] == "gate":
    sys.exit(1)
print("0"); sys.exit(1)
'''


class L7Shell(Base):
    def tree(self):
        t = self.d / "tree"
        (t / "scripts").mkdir(parents=True)
        shutil.copy(ROOT / "scripts/hudhud_cycle.sh", t / "scripts/hudhud_cycle.sh")
        for n in ("hudhud_cycle.py", "hudhud_claude_input_ledger.py"):
            (t / "scripts" / n).write_text(STUB, encoding="utf-8")
        (self.d / "own/g").mkdir(parents=True)
        return t, self.put("in/add.tsv", [])

    def sh(self, t, *args):
        log = self.d / "log.txt"
        log.write_text("", encoding="utf-8")
        r = subprocess.run(["bash", str(t / "scripts/hudhud_cycle.sh"), *args], capture_output=True, text=True,
                           env=dict(os.environ, STUB_LOG=str(log)), timeout=60)
        return r.returncode, r.stdout + r.stderr, log.read_text(encoding="utf-8")

    def test_l7_generative_alone_is_not_checked(self):
        t, add = self.tree()
        rc, said, log = self.sh(t, "--additions", str(add), "--out", str(self.d / "out"), "--generative", str(self.d / "own/g"))
        self.assertEqual(rc, 2, said)
        self.assertIn("NOT CHECKED", said)
        self.assertEqual(log, "", "a step ran with --generative alone")

    def test_l7_an_unknown_option_is_not_echoed(self):
        t, add = self.tree()
        rc, said, log = self.sh(t, "--additions", str(add), f"--{SECRET}-{PROTECTED}")
        self.assertEqual(rc, 2, said)
        self.assertIn("unknown option at argument 3", said)
        self.assertNotIn(SECRET, said)
        self.assertNotIn("bijli", said)


if __name__ == "__main__":
    unittest.main()
