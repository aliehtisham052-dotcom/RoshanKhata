#!/usr/bin/env python3
"""Tests of the 1 Dec 2026 security-audit fixes to the training cycle's tools:   python3 -I scripts/test_hudhud_cycle_hardening.py

  fix 1  a pair row (or any row whose class asserts a parent) stays Claude-input whatever `parent=` it declares
  fix 2  hudhud_cycle.sh passes --sealed/--reserve/--generative to every step that takes them; no protected set = NOT CHECKED
  fix 3  the ordinary gate refuses a protected --additions path; its name and meaning messages are id-only
  fix 4  hudhud_pairs.py refuses protected input and output paths (symlinks too), id-only messages
  fix 5  scripts/hudhud_paths.py, the one path rule (case, look-alikes, full-width, zero-width, test-a, .., symlinks)
  fix 6  the ordinary gate's 3-gram refusal names id/file:line only, never a measured row's sentence
  fix 7  the manifest flags the same protected names through the shared rule, and not the repository's own data files
  fix 8  an unexpected exception is said by its type only, exit 2; expected SystemExit messages stay

Invented fixtures only, in temporary folders OUTSIDE the repository (the "sealed"/"reserve" names are made there); nothing of the
owner's is read. The repository's bank, sense.bin and ledger must not move."""
import importlib.util
import io
import os
import shutil
import subprocess
import sys
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / ("build/hudhud-cycle-hardening-test" + os.environ.get("HUDHUD_TEST_RUN", ""))  # one folder per run (2 Dec 2026)
WATCHED = [ROOT / "shared/src/jvmSharedTest/resources/hudhud/bank.tsv", ROOT / "app/src/main/assets/hudhud/sense.bin",
           ROOT / "docs/hudhud-bank-additions.tsv", ROOT / "scripts/gen_hudhud_bank.py"]


def _load(name):
    spec = importlib.util.spec_from_file_location(name, ROOT / "scripts" / f"{name}.py")
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


C = _load("hudhud_cycle")
P = _load("hudhud_paths")
CLEAN = "mehmaano ke liye chai ka intezam kal subah sab se pehle karna hai"     # invented
PROTECTED = "beech ke mahine ka bijli bill bhi dukaan ke khate mein likh dena abhi"   # invented, plays a protected row


def run(fn, argv):
    buf = io.StringIO()
    with redirect_stdout(buf):
        rc = fn(argv)
    return rc, buf.getvalue()


class Base(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.before = {p: p.read_bytes() for p in WATCHED if p.exists()}

    @classmethod
    def tearDownClass(cls):
        for p, b in cls.before.items():
            assert p.read_bytes() == b, f"the hardening tests changed {p}"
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


# ---------------------------------------------------------------------------------------------------------------- fix 1
class Fix1ClaudeInputTag(Base):
    def test_fix1_a_pair_row_stays_claude_input_whatever_parent_it_declares(self):
        for cls in ("pair:side", "pair:side;label=rule;parent=human", "pair:side;label=rule;parent=Owner",
                    "pair:side;parent=open", "pair:side;parent=k2-0042"):
            self.assertTrue(C.is_claude_input("pair", cls), cls)

    def test_fix1_any_row_whose_class_asserts_a_parent_is_claude_input(self):
        self.assertTrue(C.is_claude_input("other", "x;parent=human"))
        # review M1 (1 Dec 2026): an unknown source is Claude-input whatever its class (it was False before the review)
        self.assertTrue(C.is_claude_input("other", "x;label=human"))

    def test_fix1_the_summary_counts_a_declared_parent_apart_and_unverified(self):
        rows = [(1, "en", "m", "a", "pair", "pair:x;parent=human"), (2, "en", "m", "b", "pair", "pair:x"),
                (3, "en", "m", "c", "claude-input", "c")]
        s = C.claude_input_summary(rows)
        self.assertEqual(s["total"], 3)
        self.assertEqual(s["by_source"], {"claude-input": 1, "pair (Claude parent)": 1, "pair (parent=human declared, unverified)": 1})

    def test_fix1_the_ledger_check_now_checks_a_parent_human_pair_against_the_protected_file(self):
        L = _load("hudhud_claude_input_ledger")
        add = self.put("add.tsv", ["\t".join(["ur-Latn", "entry_got", PROTECTED, "pair", "pair:side;label=rule;parent=human"])])
        prot = self.put("p/s.txt", [PROTECTED])
        self.assertEqual(len(L.claude_rows(str(add))[0]), 1, "the row is not counted as Claude-input")
        rc, said = run(L.check, ["--check", "--additions", str(add), "--sealed", str(prot)])
        self.assertEqual(rc, 1, said)
        self.assertNotIn("bijli", said)

    def test_fix1_hudhud_pairs_output_is_still_claude_input_and_ledger_clean(self):
        pairs, sets = _load("hudhud_pairs"), _load("hudhud_sets")
        adds, _, _ = pairs.generate([("ur-Latn", "entry_gave", "{NAME} ko 7 hazar diye", "k2-0042")], C, sets, sets.BANK)
        self.assertTrue(adds)
        self.assertTrue(all(C.is_claude_input(a[3], a[4]) and a[4].startswith("pair:") for a in adds))


# ---------------------------------------------------------------------------------------------------------------- fix 2
STUB_CYCLE = r'''import sys, os
open(os.environ["STUB_LOG"], "a").write("cycle " + " ".join(sys.argv[1:]) + "\n")
cmd = sys.argv[1]
if cmd == "gate":
    out = sys.argv[sys.argv.index("--out") + 1]
    os.makedirs(out, exist_ok=True)
    open(os.path.join(out, "gate.json"), "w").write('{"recipe": 2}')
    sys.exit(0)
if cmd == "claude-input-count":
    print(os.environ.get("STUB_COUNT", "1")); sys.exit(0)
sys.exit(1)
'''
STUB_LEDGER = r'''import sys, os
open(os.environ["STUB_LOG"], "a").write("ledger " + " ".join(sys.argv[1:]) + "\n")
sys.exit(1)
'''


class Fix2ShellPassesProtectedSets(Base):
    """The real hudhud_cycle.sh, copied into a fake tree in /tmp whose two Python steps are stubs that log their arguments: the
    ledger stub fails, so the run stops right after the ledger step (nothing is compiled or learnt)."""

    def tree(self):
        t = self.d / "tree"
        (t / "scripts").mkdir(parents=True)
        shutil.copy(ROOT / "scripts/hudhud_cycle.sh", t / "scripts/hudhud_cycle.sh")
        (t / "scripts/hudhud_cycle.py").write_text(STUB_CYCLE, encoding="utf-8")
        (t / "scripts/hudhud_claude_input_ledger.py").write_text(STUB_LEDGER, encoding="utf-8")
        add = self.put("in/add.tsv", [])
        for d in ("own/s", "own/r", "own/g"):
            (self.d / d).mkdir(parents=True, exist_ok=True)
        return t, add

    def sh(self, t, *args, count="1"):
        log = self.d / "log.txt"
        log.write_text("", encoding="utf-8")
        env = dict(os.environ, STUB_LOG=str(log), STUB_COUNT=count)
        r = subprocess.run(["bash", str(t / "scripts/hudhud_cycle.sh"), *args], capture_output=True, text=True, env=env, timeout=60)
        return r.returncode, r.stdout + r.stderr, log.read_text(encoding="utf-8")

    def test_fix2_sealed_and_reserve_reach_the_gate_and_all_three_reach_the_ledger(self):
        t, add = self.tree()
        s, r, g = (str(self.d / x) for x in ("own/s", "own/r", "own/g"))
        rc, said, log = self.sh(t, "--additions", str(add), "--out", str(self.d / "out"), "--sealed", s, "--reserve", r, "--generative", g)
        self.assertEqual(rc, 1, said)
        gate = next(l for l in log.splitlines() if l.startswith("cycle gate"))
        ledger = next(l for l in log.splitlines() if l.startswith("ledger"))
        self.assertIn(f"--sealed {s}", gate)
        self.assertIn(f"--reserve {r}", gate)
        self.assertNotIn("--generative", gate)                   # the gate does not take it
        for flag, folder in (("--sealed", s), ("--reserve", r), ("--generative", g)):
            self.assertIn(f"{flag} {folder}", ledger)
        self.assertNotIn("NOT CHECKED", said)

    def test_fix2_no_protected_set_is_not_checked_and_stops(self):
        t, add = self.tree()
        rc, said, log = self.sh(t, "--additions", str(add), "--out", str(self.d / "out"))
        self.assertEqual(rc, 2, said)
        self.assertIn("NOT CHECKED", said)
        self.assertEqual(log, "", "a step ran without any protected set")

    def test_fix2_allow_no_protected_says_not_checked_and_passes_the_flag_to_the_ledger(self):
        t, add = self.tree()
        rc, said, log = self.sh(t, "--additions", str(add), "--out", str(self.d / "out"), "--allow-no-protected")
        self.assertIn("NOT CHECKED", said)
        self.assertIn("cycle gate", log)
        self.assertIn("--allow-no-protected", next(l for l in log.splitlines() if l.startswith("ledger")))


# ---------------------------------------------------------------------------------------------------------------- fix 3, 6
class Fix3GateNeverEchoes(Base):
    def gate(self, path, *extra):
        return run(_load("hudhud_cycle").gate, ["--additions", str(path), "--out", str(OUT / "run"), *extra])

    def test_fix3_the_ordinary_gate_refuses_a_protected_additions_path(self):
        body = ["\t".join(["ur-Latn", "entry_got", CLEAN, "synthetic", "c"])]
        for rel in ("Sealed/a.tsv", "RESERVE/a.tsv", "x/test-a-situations-50.tsv", "Test_A/a.tsv", "x/sea​led.tsv"):
            rc, said = self.gate(self.put(rel, body))
            self.assertEqual(rc, 2, rel)
            self.assertNotIn("chai", said, rel)
        link = self.d / "plain.tsv"
        link.symlink_to(self.d / "Sealed/a.tsv")
        rc, said = self.gate(link)
        self.assertEqual(rc, 2, "a symlink into a sealed folder was read by the ordinary gate")

    def test_fix3_the_name_and_meaning_messages_are_id_only(self):
        sets = _load("hudhud_sets")
        for text in ("aaj Kareem ko 500 diye", "saleem ne 500 diye kal raat"):
            why = C.name_problem(text, sets, C.ALLOWED_WORDS)
            self.assertIsNotNone(why, text)
            self.assertRegex(why, r"word \d+|a test book")
            for w in text.split():
                if len(w) > 3:
                    self.assertNotIn(w.lower(), why.lower(), (text, why))
        rc, said = self.gate(self.put("a.tsv", ["\t".join(["ur-Latn", "kharbooza_tarbooz", CLEAN, "synthetic", "c"])]))
        self.assertEqual(rc, 1, said)
        self.assertIn("additions:1: the meaning column", said)
        self.assertNotIn("kharbooza", said)

    def test_fix3_apply_refuses_a_run_whose_additions_path_is_protected(self):
        d = OUT / "applyrun"
        d.mkdir(parents=True, exist_ok=True)
        f = self.put("Reserve/a.tsv", [])
        bank = _load("gen_hudhud_bank").OUT
        (d / "verdict.md").write_text("# Hudhud training cycle: SHIP\n", encoding="utf-8")
        (d / "gate.json").write_text(__import__("json").dumps({"base_bank_sha": C.sha(bank), "additions_file": str(f),
                                                               "additions_sha": C.sha(f), "rows": [], "recipe": 2, "base_recipe": 2}))
        rc, said = run(C.apply, ["--out", str(d)])
        self.assertEqual(rc, 1, said)
        self.assertIn("protected", said)

    def test_fix6_the_ordinary_gates_3_gram_refusal_names_no_measured_sentence(self):
        held = [l.split("\t") for l in (ROOT / "shared/src/jvmSharedTest/resources/hudhud/heldout.tsv").read_text(encoding="utf-8").splitlines()]
        lang, meaning, text = next(h for h in held if h[0] == "ur-Latn" and len(h[2].split()) >= 6)
        rc, said = self.gate(self.put("a.tsv", [f"{lang}\t{meaning}\t{text} na\tsynthetic\tc"]))
        self.assertEqual(rc, 1, said)
        self.assertIn("near-duplicate", said)
        self.assertIn("(id and file:line only: not shown)", said)
        self.assertNotIn(f"'{text}'", said)
        self.assertNotIn(f"'{text}'", (OUT / "run/gate.txt").read_text(encoding="utf-8"))

    def test_fix2_the_gate_says_which_protected_sets_were_not_checked(self):
        rc, said = self.gate(self.put("a.tsv", ["\t".join(["ur-Latn", "kharbooza_tarbooz", CLEAN, "synthetic", "c"])]))
        self.assertIn("protected sets: sealed NOT CHECKED", said)
        self.assertIn("reserve NOT CHECKED", said)


# ---------------------------------------------------------------------------------------------------------------- fix 4
class Fix4PairsPaths(Base):
    def pairs(self, *argv):
        return run(_load("hudhud_pairs").main, list(argv))

    def test_fix4_a_protected_input_is_refused_unread_and_nothing_is_written(self):
        src = self.put("RESERVE/r.tsv", ["ur-Latn\tentry_gave\t{NAME} ko 7 hazar diye kal"])
        out = self.d / "out.tsv"
        rc, said = self.pairs("--in", str(src), "--additions", str(out))
        self.assertEqual(rc, 2, said)
        self.assertFalse(out.exists())
        self.assertNotIn("hazar", said)
        link = self.d / "plain.tsv"
        link.symlink_to(src)
        rc, said = self.pairs("--in", str(link), "--additions", str(out))
        self.assertEqual(rc, 2, "a symlink into a reserve folder was read")
        self.assertFalse(out.exists())

    def test_fix4_a_protected_output_is_refused(self):
        src = self.put("in.tsv", ["ur-Latn\tentry_gave\t{NAME} ko 7 hazar diye kal"])
        for opt, rel in (("--additions", "seaIed/o.tsv"), ("--rules", "x/Test_A/r.tsv"), ("--additions", "x/situations.tsv")):
            target = self.d / rel
            target.parent.mkdir(parents=True, exist_ok=True)
            rc, said = self.pairs("--in", str(src), opt, str(target))
            self.assertEqual(rc, 2, rel)
            self.assertFalse(target.exists(), rel)
        (self.d / "Sealed").mkdir()
        link = self.d / "link_out"
        link.symlink_to(self.d / "Sealed")
        rc, said = self.pairs("--in", str(src), "--additions", str(link / "o.tsv"))
        self.assertEqual(rc, 2, "an output through a symlinked folder into Sealed was written")
        self.assertFalse((self.d / "Sealed/o.tsv").exists())

    def test_fix4_an_id_message_names_the_line_not_the_cell(self):
        for cell in ("kharbooza=tarbooz", "Owner"):        # a malformed id, and a writer kind in any case, both refuse
            src = self.put("in.tsv", [f"ur-Latn\tentry_gave\t{{NAME}} ko 7 hazar diye\t{cell}"])
            rc, said = self.pairs("--in", str(src), "--additions", str(self.d / "o.tsv"))
            self.assertEqual(rc, 2, said)
            self.assertIn("line 1", said)
            self.assertNotIn("kharbooza", said)
            self.assertNotIn("'Owner'", said)

    def test_fix4_a_plain_path_still_works(self):
        src = self.put("in.tsv", ["ur-Latn\tentry_gave\t{NAME} ko 7 hazar diye kal"])
        rc, said = self.pairs("--in", str(src), "--additions", str(self.d / "o.tsv"), "--rules", str(self.d / "r.tsv"))
        self.assertEqual(rc, 0, said)
        self.assertTrue((self.d / "o.tsv").exists())


# ---------------------------------------------------------------------------------------------------------------- fix 5
class Fix5OnePathRule(Base):
    REFUSED = ["Sealed", "SEALED", "RESERVE", "unsealed", "reserved", "seaIed", "sea1ed", "ｓｅａｌｅｄ",
               "sea​led", "re⁠serve", "sеaled", "ѕealed", "test-a-situations-50.tsv", "Test_A", "TestA",
               "test a", "testa_rows.tsv", "SITUATIONS", "situatI0ns", "Sealed_TestA", "test-a-reserve", "seaĺed"]
    PASSED = ["plain", "test_hudhud_cycle.py", "test_additions.tsv", "latest_actions.tsv", "contest-amounts.tsv", "jvmSharedTest",
              "androidTest", "bank.tsv", "heldout.tsv", "owner_1000.tsv", "situation", "seal", "tesla"]

    def test_fix5_each_protected_name_is_refused_in_a_folder_and_as_a_file(self):
        for name in self.REFUSED:
            self.assertIsNotNone(P.protected_path_problem(f"/nonexistent_h5/{name}/rows.tsv"), repr(name))
            self.assertIsNotNone(P.protected_path_problem(f"/nonexistent_h5/ok/{name}"), repr(name))

    def test_fix5_ordinary_names_pass(self):
        for name in self.PASSED:
            self.assertIsNone(P.protected_path_problem(f"/nonexistent_h5/{name}/{name}"), repr(name))

    def test_fix5_the_reason_never_carries_the_path(self):
        why = P.protected_path_problem("/nonexistent_h5/kharbooza/Sealed/x.tsv")
        self.assertNotIn("kharbooza", why)
        self.assertNotIn("nonexistent", why)

    def test_fix5_dotdot_and_symlinks(self):
        self.assertIsNotNone(P.protected_path_problem(str(self.d / "Sealed/../x.tsv")))          # as given names it
        (self.d / "reserve").mkdir()
        (self.d / "plain").mkdir()
        self.assertIsNotNone(P.protected_path_problem(str(self.d / "plain/../reserve/x.tsv")))
        target = self.put("reserve/r.tsv", ["x"])
        (self.d / "plain/link.tsv").symlink_to(target)
        self.assertIsNotNone(P.protected_path_problem(str(self.d / "plain/link.tsv")))
        (self.d / "plain/dir").symlink_to(self.d / "reserve")                                     # a folder link
        self.assertIsNotNone(P.protected_path_problem(str(self.d / "plain/dir/r.tsv")))
        (self.d / "plain/dangling.tsv").symlink_to(self.d / "gone-Sealed/x.tsv")
        self.assertIsNotNone(P.protected_path_problem(str(self.d / "plain/dangling.tsv")))
        (self.d / "plain/rel.tsv").symlink_to("../reserve/r.tsv")                                 # a relative link
        self.assertIsNotNone(P.protected_path_problem(str(self.d / "plain/rel.tsv")))
        self.assertIsNone(P.protected_path_problem(str(self.d / "plain/new.tsv")))

    def test_fix5_the_repositorys_own_docs_and_scripts_are_not_refused_for_test_a(self):
        self.assertIsNone(P.protected_path_problem(ROOT / "docs/test-a-quota-and-evaluator-30nov2026.md"))
        for f in (ROOT / "scripts").glob("test_hudhud_*.py"):
            self.assertIsNone(P.protected_path_problem(f), f.name)
        self.assertIsNotNone(P.protected_path_problem(self.d / "test-a-quota-and-evaluator-30nov2026.md"))   # outside: data

    def test_fix5_the_three_tools_use_the_one_rule(self):
        for name in ("hudhud_cycle.py", "hudhud_pairs.py", "hudhud_token_report.py", "hudhud_manifest.py"):
            src = (ROOT / "scripts" / name).read_text(encoding="utf-8")
            self.assertIn("protected_path_problem", src, name)
            self.assertNotIn('"sealed" in part', src, name)
            self.assertNotIn("REFUSED_PARTS", src, name)
        T = _load("hudhud_token_report")
        for p in ("/nonexistent_h5/seaIed/r.tsv", "/nonexistent_h5/test-a-situations-50.tsv"):
            with self.assertRaises(SystemExit):
                T.refuse_if_sealed(p, "TSV")


# ---------------------------------------------------------------------------------------------------------------- fix 7
class Fix7Manifest(Base):
    def test_fix7_the_manifest_flags_protected_names_and_not_the_repositorys_data(self):
        M = _load("hudhud_manifest")
        rows, problems = M.build()
        self.assertFalse([p for p in problems if "protected set" in p], problems)
        fake = ["shared/hudhud/zz/seaIed.tsv", "shared/hudhud/zz/test-a-situations-50.tsv", "shared/hudhud/Test_A/x.tsv",
                "shared/hudhud/zz/RESERVE.tsv"]
        M.in_scope, M.rule_for = (lambda: fake), (lambda rel: None)
        _, problems = M.build()
        for rel in fake:
            self.assertTrue(any(p.startswith(rel + ": named like a protected set") for p in problems), (rel, problems))


# ---------------------------------------------------------------------------------------------------------------- fix 8
class Fix8NoTraceback(Base):
    def test_fix8_cycle_says_only_the_exception_type(self):
        d = self.d / "secret_kharbooza_dir"
        d.mkdir()
        r = subprocess.run([sys.executable, "-I", str(ROOT / "scripts/hudhud_cycle.py"), "gate", "--additions", str(d),
                            "--out", str(OUT / "run8")], capture_output=True, text=True, timeout=600)
        said = r.stdout + r.stderr
        self.assertEqual(r.returncode, 2, said)
        self.assertIn("IsADirectoryError", said)
        self.assertNotIn("kharbooza", said)
        self.assertNotIn("Traceback", said)

    def test_fix8_token_report_says_only_the_type_and_keeps_its_refusals(self):
        T = _load("hudhud_token_report")

        def boom(argv=None):
            raise ValueError("kharbooza /x/Sealed/r.tsv")
        T.main = boom
        rc, said = run(T.guarded_main, [])
        self.assertEqual(rc, 2)
        self.assertIn("ValueError", said)
        self.assertNotIn("kharbooza", said)
        r = subprocess.run([sys.executable, "-I", str(ROOT / "scripts/hudhud_token_report.py"), "--tsv",
                            str(self.d / "Sealed/r.tsv"), "--tokenizer", "chars"], capture_output=True, text=True, timeout=60)
        self.assertNotEqual(r.returncode, 0)
        self.assertIn("REFUSED", r.stderr)
        self.assertNotIn("Traceback", r.stderr)

    def test_fix8_pairs_says_only_the_type(self):
        Pm = _load("hudhud_pairs")

        def boom(argv):
            raise KeyError("kharbooza")
        Pm.main = boom
        rc, said = run(Pm.guarded_main, [])
        self.assertEqual(rc, 2)
        self.assertIn("KeyError", said)
        self.assertNotIn("kharbooza", said)


if __name__ == "__main__":
    unittest.main()
