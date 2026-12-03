#!/usr/bin/env python3
"""Tests of scripts/hudhud_cycle.py (Marhala 8, 26 Nov 2026): the gate refuses each kind of bad addition, the verdict's SHIP rule
(driven with made-up figures, no training), --apply refuses without a SHIP, the ledger check.   python3 -I scripts/test_hudhud_cycle.py

Everything is written under build/hudhud-cycle-test (git-ignored); the repository's bank, sense.bin and ledger are compared
before and after and must not move. Invented sentences only ({NAME}/{ITEM}, lesson 80)."""
import importlib.util
import io
import json
import os
import random
import re
import shutil
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
# HUDHUD_TEST_RUN (set by hudhud_cycle.sh --self-test to "-<pid>") gives each run its own folder: two runs at once
# (CI matrix, parallel agents) shared build/hudhud-cycle-test and deleted each other's bank.tsv (2 Dec 2026).
OUT = ROOT / ("build/hudhud-cycle-test" + os.environ.get("HUDHUD_TEST_RUN", ""))


def _load(name):
    spec = importlib.util.spec_from_file_location(name, ROOT / "scripts" / f"{name}.py")
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


C = _load("hudhud_cycle")
SETS = _load("hudhud_sets")
WATCHED = [ROOT / "shared/src/jvmSharedTest/resources/hudhud/bank.tsv", ROOT / "app/src/main/assets/hudhud/sense.bin",
           ROOT / "docs/hudhud-bank-additions.tsv", ROOT / "scripts/gen_hudhud_bank.py"] + \
          sorted((ROOT / "shared/hudhud/more").glob("*.tsv"))


def run_gate(lines, *extra):
    OUT.mkdir(parents=True, exist_ok=True)
    f = OUT / "additions.tsv"
    f.write_text("".join(l + "\n" for l in lines), encoding="utf-8")
    buf = io.StringIO()
    with redirect_stdout(buf):
        rc = _load("hudhud_cycle").gate(["--additions", str(f), "--out", str(OUT / "run"), *extra])
    return rc, buf.getvalue()


def figs(base, cand, hard=0):
    """figures.tsv rows: base and candidate right counts per series for the three ensembles; [hard] wrong sides for the candidate."""
    fig = {}
    for e in ("313", "1000", "2000"):
        for s, b in base.items():
            fig[("base", e, s)] = b
            fig[("candidate", e, s)] = cand.get(s, b)
            fig[("base", e, s + " total")] = fig[("candidate", e, s + " total")] = 1170 if s.startswith("heldout") else 1000
        fig[("candidate", e, "wrong side owner_1000")] = hard
    return fig


BASE = {"heldout strict": 1097, "heldout lenient": 1110, "owner_set": 159, "owner_1000": 813, "review_d": 1040, "review_o": 1070}


class Gate(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.before = {p: p.read_bytes() for p in WATCHED}

    @classmethod
    def tearDownClass(cls):
        for p, b in cls.before.items():
            assert p.read_bytes() == b, f"the cycle's tests changed {p}"
        shutil.rmtree(OUT, ignore_errors=True)

    def test_an_empty_addition_is_no_change(self):
        rc, said = run_gate([])
        self.assertEqual(rc, 3, said)
        self.assertIn("no change", said)

    def test_a_clean_addition_builds_a_candidate_with_it(self):
        rc, said = run_gate(["ur-Latn\tentry_got\t{NAME} ne parson 735 jama karwaye the shaam ko\tsynthetic\tcycle-test"])
        self.assertEqual(rc, 0, said)
        bank = (OUT / "run/res/hudhud/bank.tsv").read_text(encoding="utf-8")
        self.assertIn("entry_got\t{NAME} ne parson 735 jama karwaye the shaam ko\n", bank)
        state = json.loads((OUT / "run/gate.json").read_text(encoding="utf-8"))
        self.assertTrue(state["changed"])
        self.assertEqual(state["candidate_lines"], state["base_lines"] + 1)

    def test_a_claude_input_addition_is_counted_in_the_report(self):
        rc, said = run_gate(["ur-Latn\tentry_got\t{NAME} ne parson 735 jama karwaye the shaam ko\tclaude-input\tsit1;label=human",
                             "ur-Latn\tentry_gave\t{NAME} ko parson 736 diye the shaam ko\tpair\tpair:side;parent=human"])
        self.assertEqual(rc, 0, said)
        # fix 1 (1 Dec 2026): a declared non-Claude parent is unverifiable, so the pair row stays Claude-input (said apart)
        self.assertIn("Claude-input rows: 2 of 2 (claude-input 1, pair (parent=human declared, unverified) 1)", said)
        state = json.loads((OUT / "run/gate.json").read_text(encoding="utf-8"))
        self.assertEqual(state["claude_input"]["total"], 2)

    def test_each_kind_of_bad_line_is_refused(self):
        held = (ROOT / "shared/src/jvmSharedTest/resources/hudhud/heldout.tsv").read_text(encoding="utf-8").splitlines()[0].split("\t")
        bank = (ROOT / "shared/src/jvmSharedTest/resources/hudhud/bank.tsv").read_text(encoding="utf-8").splitlines()[0].split("\t")
        owner = (ROOT / "shared/src/jvmSharedTest/resources/hudhud/owner_1000.tsv").read_text(encoding="utf-8").splitlines()
        owner_text = next(l.split("\t")[1] for l in owner if l.strip() and not l.startswith("#"))
        cases = {
            "columns": "ur-Latn\tentry_got\t{NAME} ne 500 diye",
            "language": "xx\tentry_got\t{NAME} ne 500 diye kal\tsynthetic\tc",
            "meaning": "ur-Latn\tno_such_meaning\t{NAME} ne 500 diye kal\tsynthetic\tc",
            "source": "ur-Latn\tentry_got\t{NAME} ne 500 diye kal\twritten\tc",
            "class": "ur-Latn\tentry_got\t{NAME} ne 500 diye kal raat\tchecklog-class\t",
            "phone": "ur-Latn\tparty_phone\t{NAME} ka number 0345 1234567 hai kya\tsynthetic\tc",
            "name": "ur-Latn\tentry_got\tKareem ne 500 diye kal raat\tsynthetic\tc",
            "test-book": "ur-Latn\tentry_got\tsaleem ne 500 diye kal raat\tsynthetic\tc",
            "held-out": f"{held[0]}\t{held[1]}\t{held[2]}\tsynthetic\tc",
            "bank": f"en\t{bank[0]}\t{bank[1]}\tsynthetic\tc",
            "owner": f"ur-Latn\tto_get\t{owner_text}\tsynthetic\tc",
            "claude-input without a class": "ur-Latn\tentry_got\t{NAME} ne 500 diye kal raat\tclaude-input\t",
            "label set by claude": "ur-Latn\tentry_got\t{NAME} ne 500 diye kal raat\tclaude-input\tsit1;label=claude",
            "script": "ur\tentry_got\t{NAME} ne 500 diye kal raat\tsynthetic\tc",
        }
        for what, line in cases.items():
            rc, said = run_gate([line])
            self.assertEqual(rc, 1, f"{what} was not refused:\n{said}")
            self.assertIn("GATE REFUSED", said, what)

    def test_two_additions_that_are_one_sentence_are_refused(self):
        rc, said = run_gate(["ur-Latn\tentry_got\t{NAME} ne parson 735 jama karwaye\tsynthetic\tc",
                             "ur-Latn\tentry_got\t{NAME} ne parson 735 jama karwaye!\tsynthetic\tc"])
        self.assertEqual(rc, 1, said)
        self.assertIn("the same sentence", said)

    def test_a_near_duplicate_of_a_measured_sentence_is_refused(self):
        held = [l.split("\t") for l in (ROOT / "shared/src/jvmSharedTest/resources/hudhud/heldout.tsv").read_text(encoding="utf-8").splitlines()]
        lang, meaning, text = next(h for h in held if h[0] == "ur-Latn" and len(h[2].split()) >= 6)
        rc, said = run_gate([f"{lang}\t{meaning}\t{text} na\tsynthetic\tc"])
        self.assertEqual(rc, 1, said)
        self.assertIn("near-duplicate", said)

    def test_out_must_be_under_build(self):
        f = OUT / "additions.tsv"
        OUT.mkdir(parents=True, exist_ok=True)
        f.write_text("", encoding="utf-8")
        with redirect_stdout(io.StringIO()):
            self.assertEqual(C.gate(["--additions", str(f), "--out", str(ROOT / "docs")]), 2)


# Invented fixture sentences (no real, sealed or reserve sentence; the "sealed" and "reserve" folders are made in a temp dir
# outside the repository, as the real ones are).
FIX_SEALED = "beech ke mahine ka bijli bill bhi dukaan ke khate mein likh dena abhi"
FIX_SEALED_NEAR = "beech ke mahine ka bijli bill bhi dukaan ke khate mein likh dena abhee"
FIX_RESERVE = "parsoon shaam wali pachaas kilo ki bori wapas aa gayi thi godam mein"
FIX_RESERVE_NEAR = "parsoon shaam wali pachaas kilo ki bori wapas aa gayi thi godam main"
FIX_CLEAN = "mehmaano ke liye chai ka intezam kal subah sab se pehle karna hai"
# D37 fixtures: a reordered copy (word rule only) and a spelling-noise copy (edit rule only) of invented protected sentences.
FIX_WORD_SRC = "kal subah dukaan par bijli ka bill jama karwana hai mujhe"
FIX_WORD_COPY = "mujhe hai karwana jama bill ka bijli par dukaan subah kal"
FIX_EDIT_SRC = "godown stock register"
FIX_EDIT_COPY = "godown stock registar"


def _levenshtein(a, b):
    prev = list(range(len(b) + 1))
    for i, x in enumerate(a, 1):
        cur = [i]
        for j, y in enumerate(b, 1):
            cur.append(min(prev[j] + 1, cur[-1] + 1, prev[j - 1] + (x != y)))
        prev = cur
    return prev[-1]


def edit_only_variant(split):
    """(label, row id, source, text, variant) of the first repository row of [split] (heldout, owner or review) with a variant
    whose letters were changed so that ONLY the edit rule of D37 fires (no 3-gram, no word hit); an ASCII sentence without a
    placeholder (a capital word in it needs the gate's --allow-word); None when none is found."""
    sets = _load("hudhud_sets")
    recs = sets.records(sets.Engine(), [])
    for r in recs:
        text = r["text"]
        if r["split"] != split or not 24 <= len(text) <= 70:
            continue
        chars = list(text)
        for i in range(4, len(chars) - 2, 9):               # one change every nine letters: edits stay under 15 %
            if chars[i] != " " and chars[i].isalpha():
                chars[i] = "q" if chars[i] != "q" else "z"
        v = "".join(chars)
        got = sets.leak_rules(sets.near_key(v), sets.near_key(text))
        if got["edit"] and not got["char3"] and not got["word"] and v.isascii() and "{" not in v:
            return r.get("meaning"), r["id"], r["source"], text, v
    return None


class LeakRules(unittest.TestCase):
    """T22 (K2 design 12.1, TODO-4): the leak rules of D37 in hudhud_sets.leak_rules / leak_hits."""

    def rules(self, a, b):
        return SETS.leak_rules(SETS.near_key(a), SETS.near_key(b))

    def test_t22_a_spelling_noise_copy_is_flagged_by_edit_only(self):
        self.assertEqual(self.rules("total receivable", "total recievable"), {"char3": False, "word": False, "edit": True})

    def test_t22_a_reordered_copy_is_flagged_by_word_not_by_3_gram_or_edit(self):
        got = self.rules("kal subah dukaan par bijli ka bill jama karwana hai mujhe",
                         "mujhe hai karwana jama bill ka bijli par dukaan subah kal")
        self.assertEqual(got, {"char3": False, "word": True, "edit": False})

    def test_t22_an_unrelated_sentence_is_not_flagged(self):
        self.assertEqual(self.rules("total receivable", FIX_CLEAN), {"char3": False, "word": False, "edit": False})
        self.assertEqual(self.rules(FIX_SEALED, FIX_CLEAN), {"char3": False, "word": False, "edit": False})
        self.assertEqual(SETS.leak_hits(FIX_CLEAN, "x", [(FIX_SEALED, "x", "s:1"), (FIX_RESERVE, "x", "s:2")]), [])

    def test_t22_names_and_digits_are_masked_before_comparing(self):
        for a, b in (("ali ne 500 diye", "bashir ahmad ne 700 diye"), ("{NAME} ne 500 diye", "tariq butt ne 12 diye"),
                     ("sugar 5 kilo", "urea 90 kilo")):
            self.assertEqual(self.rules(a, b), {"char3": True, "word": True, "edit": True}, (a, b))
        self.assertTrue(SETS.leak_hits("ali ne 500 diye", "to_get", [("{NAME} ne 3 diye", "to_get", "s:1")])[0]["exact"])

    def test_t22_empty_texts_fire_nothing(self):
        self.assertEqual(SETS.leak_rules("", ""), {"char3": False, "word": False, "edit": False})
        self.assertEqual(SETS.leak_hits("", "x", [("anything here", "x", "s:1")]), [])

    def test_t22_an_opposite_label_word_or_edit_hit_is_reported_not_dropped(self):
        prot = [("kul lena hai", "to_get", "heldout:7")]
        opp = SETS.leak_hits("kul dena hai", "to_give", prot)
        self.assertEqual([(h["source_id"], h["rules"], h["action"]) for h in opp], [("heldout:7", ["edit"], "report")])
        same = SETS.leak_hits("kul dena hai", "to_get", prot)
        self.assertEqual([h["action"] for h in same], ["drop"])
        # no label on the protected side (a sealed row): never "equal", so a word/edit-only hit is reported
        self.assertEqual([h["action"] for h in SETS.leak_hits("kul dena hai", "to_get", [("kul lena hai", None, "sealed x:1")])],
                         ["report"])

    def test_t22_a_3_gram_hit_is_dropped_whatever_the_labels(self):
        hits = SETS.leak_hits(FIX_SEALED_NEAR, "to_give", [(FIX_SEALED, "to_get", "sealed a.txt:3")])
        self.assertEqual([(h["rules"], h["action"], h["exact"]) for h in hits], [(["char3", "word", "edit"], "drop", False)])
        self.assertEqual(SETS.leak_hits(FIX_SEALED, None, [(FIX_SEALED, None, "x:1")])[0]["exact"], True)

    def test_t22_a_result_carries_the_source_id_never_the_protected_text(self):
        hits = SETS.leak_hits(FIX_SEALED_NEAR, "a", [(FIX_SEALED, "a", "sealed a.txt:3")])
        self.assertEqual(set(hits[0]), {"source_id", "rules", "exact", "action"})
        self.assertNotIn("bijli", json.dumps(hits))

    def test_d37_extra_hits_are_the_word_and_edit_only_hits_with_the_candidate_id(self):
        prot = [(FIX_EDIT_SRC, "to_get", "heldout h:1"), (FIX_SEALED, None, "sealed a.txt:1"), (FIX_WORD_SRC, None, "sealed b.txt:2")]
        cands = [("c1", FIX_EDIT_COPY, "to_get"), ("c2", FIX_SEALED_NEAR, "to_get"), ("c3", FIX_CLEAN, "to_get"),
                 ("c4", FIX_WORD_COPY, "to_get"), ("c5", FIX_EDIT_COPY, "to_give")]
        got = SETS.leak_extra_hits(iter(cands), iter(prot))        # iterators: the function must not consume them twice
        self.assertEqual([(h["candidate_id"], h["source_id"], h["rules"], h["action"]) for h in got],
                         [("c1", "heldout h:1", ["edit"], "drop"),            # same label: drop
                          ("c4", "sealed b.txt:2", ["word"], "report"),       # no comparable label: report
                          ("c5", "heldout h:1", ["edit"], "report")])         # another label: report
        # the 3-gram hit (c2) is not an "extra" hit: its refusal stays with near_duplicates (D26)
        self.assertEqual(SETS.leak_hits(FIX_SEALED_NEAR, "to_get", prot[1:2])[0]["rules"], ["char3", "word", "edit"])
        for text in (FIX_EDIT_SRC, FIX_SEALED, FIX_WORD_SRC):
            self.assertNotIn(text, json.dumps(got))

    def test_t22_the_banded_edit_distance_equals_the_plain_one(self):
        rnd = random.Random(7)
        alphabet = "abc d"
        for _ in range(3000):
            a = "".join(rnd.choice(alphabet) for _ in range(rnd.randint(0, 12)))
            b = list(a)
            for _ in range(rnd.randint(0, 4)):
                op = rnd.random()
                if b and op < 0.4:
                    b[rnd.randrange(len(b))] = rnd.choice(alphabet)
                elif op < 0.7:
                    b.insert(rnd.randint(0, len(b)), rnd.choice(alphabet))
                elif b:
                    del b[rnd.randrange(len(b))]
            b, limit = "".join(b), rnd.randint(0, 5)
            d = _levenshtein(a, b)
            self.assertEqual(SETS._edit_distance_within(a, b, limit), d if d <= limit else limit + 1, (a, b, limit))

    def test_t22_the_edit_rule_is_exactly_085(self):
        # 20 characters, 3 edits: 17/20 = 0.85 fires; 4 edits: 0.80 does not
        base = "abcdefghijklmnopqrst"
        self.assertTrue(SETS.leak_rules(base, "abXdeYghijklmnoZqrst")["edit"])
        self.assertFalse(SETS.leak_rules(base, "abXdeYghijklmnoZqrsW")["edit"])


class LeakOnly(unittest.TestCase):
    """T18 + TODO-1: `gate --leak-only` leak-checks non-bank rows (a meaning that is no bank label) as it does bank rows."""

    @classmethod
    def setUpClass(cls):
        cls.before = {p: p.read_bytes() for p in WATCHED}
        cls.tmp = Path(tempfile.mkdtemp())     # outside the repository, as the owner's folders are
        (cls.tmp / "sealed").mkdir()
        (cls.tmp / "reserve").mkdir()
        (cls.tmp / "sealed/s.txt").write_text(FIX_SEALED + "\n", encoding="utf-8")
        (cls.tmp / "reserve/r.tsv").write_text("id\tsentence\nR1\t" + FIX_RESERVE + "\n", encoding="utf-8")
        held = [l.split("\t") for l in (ROOT / "shared/src/jvmSharedTest/resources/hudhud/heldout.tsv").read_text(encoding="utf-8").splitlines()]
        cls.measured = next(h[2] for h in held if h[0] == "ur-Latn" and len(h[2].split()) >= 6)

    @classmethod
    def tearDownClass(cls):
        shutil.rmtree(cls.tmp, ignore_errors=True)
        for p, b in cls.before.items():
            assert p.read_bytes() == b, f"the cycle's tests changed {p}"
        shutil.rmtree(OUT, ignore_errors=True)

    def leak(self, lines, *extra):
        return run_gate(lines, "--leak-only", "--sealed", str(self.tmp / "sealed"), "--reserve", str(self.tmp / "reserve"), *extra)

    def row(self, text, meaning="nonbank_label", source="synthetic"):
        return f"ur-Latn\t{meaning}\t{text}\t{source}\tk2:test;label=owner"

    def test_leak_only_refuses_near_copy(self):
        for what, text, why in (("measured", self.measured, "measured"), ("sealed", FIX_SEALED_NEAR, "sealed"),
                                ("reserve", FIX_RESERVE_NEAR, "reserve")):
            rc, said = self.leak([self.row(text)])
            self.assertEqual(rc, 1, f"{what} was not refused:\n{said}")
            self.assertIn("LEAKAGE", said, what)
            self.assertIn(why, said, what)
            self.assertNotIn("bijli", said, "a sealed sentence was echoed")
            self.assertNotIn("godam", said, "a reserve sentence was echoed")

    def test_leak_only_passes_a_clean_non_bank_row_and_names_only_the_leaking_ones(self):
        rc, said = self.leak([self.row(FIX_CLEAN)])
        self.assertEqual(rc, 0, said)
        self.assertIn("leak check clean", said)
        rc, said = self.leak([self.row(FIX_CLEAN), self.row(FIX_SEALED_NEAR), self.row(FIX_RESERVE_NEAR), self.row(self.measured)])
        self.assertEqual(rc, 1, said)
        self.assertNotIn("additions:1:", said)              # the clean row is not named; the other three are
        for n in (2, 3, 4):
            self.assertIn(f"additions:{n}:", said)

    def test_the_bare_gate_refuses_a_non_bank_row_for_its_meaning_not_as_a_leak(self):
        rc, said = run_gate([self.row(FIX_CLEAN)])
        self.assertEqual(rc, 1, said)
        self.assertIn("additions:1: the meaning column is not in Hudhud.kt's meaning table", said)
        self.assertNotIn("nonbank_label", said)          # fix 3: the cell is never echoed
        self.assertNotIn("LEAKAGE", said)

    def test_leak_only_keeps_the_name_phone_and_script_checks_but_not_the_meaning_check(self):
        cases = {"name": self.row("Kareem ne kal raat paanch sau diye the"),
                 "phone": self.row("mera number 0345 1234567 hai kal raat"),
                 "script": "ur\tnonbank_label\tkal raat paanch sau diye the\tsynthetic\tk2:test;label=owner",
                 "columns": "ur-Latn\tnonbank_label\tkal raat paanch sau diye the"}
        for what, line in cases.items():
            rc, said = self.leak([line])
            self.assertEqual(rc, 1, f"{what} was not refused:\n{said}")
        rc, said = self.leak([self.row(FIX_CLEAN, meaning="")])
        self.assertEqual(rc, 0, said)

    def test_leak_only_reports_a_word_or_edit_only_hit_on_a_sealed_row_without_refusing(self):
        (self.tmp / "sealed/t.txt").write_text("total receivable\n", encoding="utf-8")
        try:
            rc, said = run_gate(["en\tnonbank_label\ttotal recievable\tsynthetic\tk2:test;label=owner"], "--leak-only",
                                "--sealed", str(self.tmp / "sealed"))
            self.assertEqual(rc, 0, said)
            self.assertIn("REPORT", said)
            self.assertIn("edit rule hit on sealed t.txt:1", said)
            self.assertNotIn("receivable", said)
        finally:
            (self.tmp / "sealed/t.txt").unlink()

    # ---- M2 (independent review): a hit on a measured row names the row's id / file:line, never its sentence ----
    def test_m2_leak_only_never_prints_a_measured_rows_sentence_to_stdout_or_the_file(self):
        near_copy = self.measured[:-1] + ("x" if self.measured[-1] != "x" else "y")
        self.assertTrue(SETS.leak_rules(SETS.near_key(near_copy), SETS.near_key(self.measured))["char3"])
        for what, text in (("exact", self.measured), ("near", near_copy)):
            rc, said = self.leak([self.row(text)])
            self.assertEqual(rc, 1, f"{what}: {said}")
            self.assertIn("LEAKAGE", said, what)
            self.assertIn("near-duplicate", said, what)        # the path that used to echo the sentence is the one exercised
            filed = (OUT / "run/gate-leak-only.txt").read_text(encoding="utf-8")
            for where, seen in (("stdout", said), ("gate-leak-only.txt", filed)):
                self.assertNotIn(self.measured, seen, f"{what}: the measured row's sentence is in {where}")
            self.assertRegex(said, r"heldout [\w./-]+:\d+", what)      # file:line is named

    # ---- L6: a cell's text is never echoed by an error; a protected-looking additions path is refused in --leak-only ----
    def test_l6_a_sentence_in_the_language_or_source_column_is_not_echoed(self):
        words = "kharbooza tarbooz anaar angoor"
        for what, line in (("language", f"{words}\tnonbank_label\t{FIX_CLEAN}\tsynthetic\tk2:test;label=owner"),
                           ("source", f"ur-Latn\tnonbank_label\t{FIX_CLEAN}\t{words}\tk2:test;label=owner")):
            rc, said = self.leak([line])
            self.assertEqual(rc, 1, f"{what}: {said}")
            self.assertIn(f"additions:1: the {what} column", said)
            self.assertNotIn("kharbooza", said, what)
            self.assertNotIn("kharbooza", (OUT / "run/gate-leak-only.txt").read_text(encoding="utf-8"), what)

    def test_l6_leak_only_refuses_an_additions_path_naming_sealed_or_reserve(self):
        body = self.row(FIX_CLEAN) + "\n"
        for part in ("Sealed_TestA", "test-a-reserve", "RESERVE"):
            d = self.tmp / part
            d.mkdir(exist_ok=True)
            f = d / "rows.tsv"
            f.write_text(body, encoding="utf-8")
            buf = io.StringIO()
            with redirect_stdout(buf):
                rc = _load("hudhud_cycle").gate(["--additions", str(f), "--out", str(OUT / "run"), "--leak-only"])
            self.assertEqual(rc, 2, part)
            self.assertNotIn(FIX_CLEAN, buf.getvalue())
        ok = self.tmp / "plain"
        ok.mkdir(exist_ok=True)
        (ok / "link.tsv").symlink_to(self.tmp / "Sealed_TestA/rows.tsv")      # a symlink INTO a sealed-named folder
        buf = io.StringIO()
        with redirect_stdout(buf):
            rc = _load("hudhud_cycle").gate(["--additions", str(ok / "link.tsv"), "--out", str(OUT / "run"), "--leak-only"])
        self.assertEqual(rc, 2, "a symlink into a sealed folder was read")
        (ok / "fine.tsv").write_text(body, encoding="utf-8")                  # the same rows under a plain path are checked
        buf = io.StringIO()
        with redirect_stdout(buf):
            rc = _load("hudhud_cycle").gate(["--additions", str(ok / "fine.tsv"), "--out", str(OUT / "run"), "--leak-only"])
        self.assertEqual(rc, 0, buf.getvalue())

    # ---- M3: the same-label word/edit DROP (a word/edit-only hit on a heldout row with the SAME label refuses) ----
    def _edit_only_variant(self):
        """(label, variant) from a lowercase English heldout row: a copy with letters changed so that ONLY the edit rule fires."""
        held = [l.split("\t") for l in (ROOT / "shared/src/jvmSharedTest/resources/hudhud/heldout.tsv").read_text(encoding="utf-8").splitlines()]
        for lang, label, text in (h[:3] for h in held):
            if lang != "en" or not re.fullmatch(r"[a-z ]{30,60}", text):
                continue
            chars = list(text)
            for i in range(4, len(chars) - 2, 9):               # one change every nine letters: edits stay under 15 %
                if chars[i] != " ":
                    chars[i] = "q" if chars[i] != "q" else "z"
            v = "".join(chars)
            r = SETS.leak_rules(SETS.near_key(v), SETS.near_key(text))
            if r["edit"] and not r["char3"] and not r["word"]:
                return label, v
        self.fail("no heldout row gave an edit-only variant (the fixture search needs another recipe)")

    def test_m3_a_word_or_edit_only_hit_on_a_heldout_row_refuses_with_the_same_label_and_only_reports_with_another(self):
        label, variant = self._edit_only_variant()
        rc, said = self.leak([f"en\t{label}\t{variant}\tsynthetic\tk2:test;label=owner"])
        self.assertEqual(rc, 1, said)
        self.assertIn("edit rule hit", said)
        self.assertIn("the same label, drop the row", said)
        rc, said = self.leak([f"en\tnonbank_label\t{variant}\tsynthetic\tk2:test;label=owner"])
        self.assertEqual(rc, 0, said)
        self.assertIn("REPORT", said)
        self.assertIn("edit rule hit", said)

    def test_leak_only_builds_no_candidate_and_keeps_a_bank_runs_files(self):
        rc, said = run_gate(["ur-Latn\tentry_got\t{NAME} ne parson 735 jama karwaye the shaam ko\tsynthetic\tcycle-test"])
        self.assertEqual(rc, 0, said)
        gate_json = (OUT / "run/gate.json").read_bytes()
        rc, said = self.leak([self.row(FIX_CLEAN)])
        self.assertEqual(rc, 0, said)
        self.assertEqual((OUT / "run/gate.json").read_bytes(), gate_json)
        self.assertTrue((OUT / "run/gate-leak-only.txt").exists())
        self.assertTrue((OUT / "run/res/hudhud/bank.tsv").exists())

    def test_leak_only_on_an_empty_file_is_clean(self):
        rc, said = self.leak([])
        self.assertEqual(rc, 0, said)


class OrdinaryGateD37(unittest.TestCase):
    """TODO-4 (ledger part, D37): the ORDINARY gate applies the word and edit rules as `gate --leak-only` does, through the one
    function hudhud_sets.leak_extra_hits. A word/edit-only hit on a protected row with another label, or with no comparable label
    (owner, review, sealed, reserve), is REPORTED in gate.txt and never refuses; on a heldout row with the same label it refuses;
    a 3-gram hit refuses as before. Only ids and file:line are said, never a protected sentence."""

    @classmethod
    def setUpClass(cls):
        cls.before = {p: p.read_bytes() for p in WATCHED}
        cls.tmp = Path(tempfile.mkdtemp())     # outside the repository, as the owner's folders are
        (cls.tmp / "sealed").mkdir()
        (cls.tmp / "reserve").mkdir()
        (cls.tmp / "sealed/s.txt").write_text(FIX_WORD_SRC + "\n" + FIX_SEALED + "\n", encoding="utf-8")
        (cls.tmp / "reserve/r.txt").write_text(FIX_EDIT_SRC + "\n", encoding="utf-8")
        cls.heldout = edit_only_variant("heldout")
        cls.review = edit_only_variant("review")
        cls.owner = edit_only_variant("owner")

    @classmethod
    def tearDownClass(cls):
        shutil.rmtree(cls.tmp, ignore_errors=True)
        for p, b in cls.before.items():
            assert p.read_bytes() == b, f"the cycle's tests changed {p}"
        shutil.rmtree(OUT, ignore_errors=True)

    def gate(self, lines, *extra):
        return run_gate(lines, "--sealed", str(self.tmp / "sealed"), "--reserve", str(self.tmp / "reserve"), *extra)

    def leak(self, lines, *extra):
        return run_gate(lines, "--leak-only", "--sealed", str(self.tmp / "sealed"), "--reserve", str(self.tmp / "reserve"), *extra)

    @staticmethod
    def row(text, meaning="entry_got", lang="en"):
        return f"{lang}\t{meaning}\t{text}\tsynthetic\tk2:test"

    def assert_not_echoed(self, said, *texts, all_files=True):
        """None of [texts] (protected sentences) is in stdout, gate.txt, gate.json and (all_files) any file of the run folder."""
        files = [f for f in (OUT / "run/gate.txt", OUT / "run/gate.json") if f.exists()]
        if all_files:
            files = [f for f in (OUT / "run").rglob("*") if f.is_file()]
        for t in texts:
            self.assertNotIn(t, said, "a protected sentence was printed")
            for f in files:
                self.assertNotIn(t.encode("utf-8"), f.read_bytes(), f"a protected sentence is in {f.name}")

    def test_d37_a_word_only_near_copy_of_a_sealed_row_is_reported_not_refused_and_not_echoed(self):
        rc, said = self.gate([self.row(FIX_WORD_COPY, "entry_got", "ur-Latn")])
        self.assertEqual(rc, 0, said)
        self.assertIn("additions:1: word rule hit on sealed s.txt:1 (D37): REPORT", said)
        self.assertNotIn("LEAKAGE", said)
        self.assertIn("REPORT", (OUT / "run/gate.txt").read_text(encoding="utf-8"))
        self.assert_not_echoed(said, FIX_WORD_SRC)

    def test_d37_an_edit_only_near_copy_of_a_sealed_or_reserve_row_is_reported_not_refused_and_not_echoed(self):
        (self.tmp / "sealed/t.txt").write_text(FIX_EDIT_SRC + "\n", encoding="utf-8")
        try:
            for where, folder in (("sealed t.txt:1", "--sealed"), ("reserve r.txt:1", "--reserve")):
                rc, said = run_gate([self.row(FIX_EDIT_COPY)], folder, str(self.tmp / ("sealed" if folder == "--sealed" else "reserve")))
                self.assertEqual(rc, 0, said)
                self.assertIn(f"edit rule hit on {where} (D37): REPORT", said)
                self.assertNotIn("LEAKAGE", said)
                self.assert_not_echoed(said, FIX_EDIT_SRC)
        finally:
            (self.tmp / "sealed/t.txt").unlink()

    def test_d37_a_3_gram_copy_of_a_sealed_row_still_refuses_as_before(self):
        rc, said = self.gate([self.row(FIX_SEALED_NEAR, "entry_got", "ur-Latn")])
        self.assertEqual(rc, 1, said)
        self.assertIn("LEAKAGE: near-duplicate", said)
        self.assertIn("sealed s.txt:2 (not shown: plan Never 9)", said)
        self.assertNotIn("rule hit", said)         # the 3-gram hit is not said a second time by the new rules
        self.assert_not_echoed(said, FIX_SEALED, all_files=False)

    def test_d37_a_word_or_edit_only_hit_on_a_heldout_row_refuses_with_the_same_label_and_reports_with_another(self):
        label, row_id, source, text, variant = self.heldout
        other = next(m for m in ("entry_got", "entry_gave", "who_are_you") if m != label)
        rc, said = self.gate([self.row(variant, label)])
        self.assertEqual(rc, 1, said)
        self.assertIn(f"additions:1: edit rule hit on {source} (D37): LEAKAGE: the same label, drop the row", said)
        self.assertIn("GATE REFUSED", said)
        self.assert_not_echoed(said, text, all_files=False)
        rc, said = self.gate([self.row(variant, other)])
        self.assertNotIn("the same label", said)
        self.assertNotIn("LEAKAGE", said)
        self.assertIn(f"additions:1: edit rule hit on {source} (D37): REPORT: another label", said)
        self.assertIn("REPORT", (OUT / "run/gate.txt").read_text(encoding="utf-8"))
        self.assert_not_echoed(said, text, all_files=False)

    def test_d37_an_owner_or_review_row_has_no_comparable_label_so_the_hit_is_only_reported(self):
        for what, found in (("review", self.review), ("owner", self.owner)):
            _, row_id, source, text, variant = found
            allow = [a for w in re.findall(r"[A-Za-z]+", variant) if w[0].isupper() for a in ("--allow-word", w)]
            for meaning in ("entry_got", "who_are_you"):      # whatever the label: never "the same label"
                rc, said = self.gate([self.row(variant, meaning)], *allow)
                self.assertNotIn("LEAKAGE", said, f"{what} {meaning}: {said}")
                self.assertIn(f"additions:1: edit rule hit on {source} (D37): REPORT", said, what)
                self.assert_not_echoed(said, text, all_files=False)

    def test_d37_the_ordinary_gate_and_leak_only_say_the_same_about_the_same_rows(self):
        label, _, source, text, variant = self.heldout
        lines = [self.row(FIX_WORD_COPY, "entry_got", "ur-Latn"), self.row(FIX_EDIT_COPY), self.row(variant, label),
                 self.row(variant, "who_are_you" if label != "who_are_you" else "entry_got"), self.row(FIX_CLEAN, "entry_got", "ur-Latn")]
        said = {}
        for name, fn in (("gate", self.gate), ("leak", self.leak)):
            _, out = fn(lines)
            said[name] = sorted(l for l in out.splitlines() if "(D37)" in l)
        # the word copy (sealed), the edit copy (reserve), the heldout variant with its own label (refused) and with another (reported)
        self.assertEqual(len(said["gate"]), 4, said["gate"])
        self.assertEqual(sum("LEAKAGE" in l for l in said["gate"]), 1)
        self.assertEqual(said["gate"], said["leak"])

    def test_d37_one_function_and_no_copied_threshold_in_the_gate_or_the_ledger(self):
        ledger = (ROOT / "scripts/hudhud_claude_input_ledger.py").read_text(encoding="utf-8")
        cycle = (ROOT / "scripts/hudhud_cycle.py").read_text(encoding="utf-8")
        for name, src in (("hudhud_cycle.py", cycle), ("hudhud_claude_input_ledger.py", ledger)):
            self.assertIn("leak_extra_hits(", src, name)
            self.assertNotIn("leak_rules(", src.replace("hudhud_sets.leak_rules", ""), name)    # no second rule evaluator
            self.assertNotIn("leak_hits(", src, name)
            self.assertIsNone(re.search(r"^\s*\w*(JACCARD|SIMILARITY|_LEAK_EDIT\w*)\s*=|_edit_distance_within|LEAK_(WORD|EDIT)", src, re.M),
                              f"{name} defines or copies a leak threshold")


class Verdict(unittest.TestCase):
    STATE = {"changed": True}

    def test_a_gain_above_the_noise_with_hard_zeros_ships(self):
        ship, reasons, _ = C.decide(figs(BASE, {"owner_1000": 830}), self.STATE, True, True)
        self.assertTrue(ship, reasons)

    def test_no_change_never_ships(self):
        ship, reasons, _ = C.decide({}, {"changed": False}, True, True)
        self.assertFalse(ship)
        self.assertIn("no change", reasons[0])

    def test_a_gain_inside_the_noise_does_not_ship(self):
        ship, reasons, _ = C.decide(figs(BASE, {"owner_1000": 820, "heldout strict": 1101}), self.STATE, True, True)
        self.assertFalse(ship)
        self.assertTrue(any("inside the noise" in r for r in reasons), reasons)

    def test_a_wrong_money_side_does_not_ship_whatever_the_gain(self):
        ship, reasons, _ = C.decide(figs(BASE, {"owner_1000": 850}, hard=1), self.STATE, True, True)
        self.assertFalse(ship)
        self.assertTrue(any("hard zero: wrong side" in r for r in reasons), reasons)

    def test_a_loss_past_the_noise_does_not_ship(self):
        ship, reasons, _ = C.decide(figs(BASE, {"owner_1000": 850, "review_o": 1050}), self.STATE, True, True)
        self.assertFalse(ship)
        self.assertTrue(any("loss past the noise" in r and "review_o" in r for r in reasons), reasons)

    def test_the_gain_must_hold_under_every_ensemble(self):
        fig = figs(BASE, {"owner_1000": 830})
        fig[("candidate", "2000", "owner_1000")] = 815
        ship, reasons, _ = C.decide(fig, self.STATE, True, True)
        self.assertFalse(ship)
        self.assertTrue(any("ensemble 2000" in r for r in reasons), reasons)

    def test_one_ensemble_alone_does_not_ship(self):
        fig = {k: v for k, v in figs(BASE, {"owner_1000": 830}).items() if k[1] == "313"}
        ship, reasons, _ = C.decide(fig, self.STATE, True, True)
        self.assertFalse(ship)

    def test_failed_guards_or_no_calibration_do_not_ship(self):
        self.assertFalse(C.decide(figs(BASE, {"owner_1000": 830}), self.STATE, False, True)[0])
        self.assertFalse(C.decide(figs(BASE, {"owner_1000": 830}), self.STATE, True, False)[0])

    def test_the_floors_are_read_from_the_tests(self):
        f = C.floors()
        self.assertGreater(f["owner_set"], 100)
        self.assertGreater(f["owner_1000"], 700)
        self.assertGreater(f["heldout_pct"], 50)


class Apply(unittest.TestCase):
    def test_apply_refuses_without_a_ship_verdict(self):
        d = OUT / "noship"
        d.mkdir(parents=True, exist_ok=True)
        (d / "verdict.md").write_text("# Hudhud training cycle: NO-SHIP\n", encoding="utf-8")
        with redirect_stdout(io.StringIO()):
            self.assertEqual(C.apply(["--out", str(d)]), 1)

    def test_apply_refuses_before_g0_and_writes_nothing(self):
        """T1 (4 Dec 2026): a SHIP run that passes every other check is still refused while G0 is unsigned (scripts/hudhud_g0.py);
        nothing of the repository is written. The program never sets its own switch."""
        d = OUT / "ship-before-g0"
        d.mkdir(parents=True, exist_ok=True)
        f = d / "adds.tsv"
        f.write_text("ur-Latn\tentry_gave\tzqx invented row\tsynthetic\tc\n", encoding="utf-8")
        bank = _load("gen_hudhud_bank").OUT
        (d / "verdict.md").write_text("# Hudhud training cycle: SHIP\n", encoding="utf-8")
        (d / "gate.json").write_text(json.dumps({"base_bank_sha": C.sha(bank), "additions_file": str(f), "additions_sha": C.sha(f),
                                                 "rows": [[1, "ur-Latn", "entry_gave", "zqx invented row", "synthetic", "c"]],
                                                 "recipe": 2, "base_recipe": 2}), encoding="utf-8")
        before = {w: w.read_bytes() if w.exists() else None for w in WATCHED}
        real, real_problem = C.G0_FIXTURE_RUN_OK, C.g0_problem
        self.assertIs(real, False, "the program never excuses itself")
        try:
            C.g0_problem = lambda: "the rollback tag is not in this checkout"
            buf = io.StringIO()
            with redirect_stdout(buf):
                self.assertEqual(C.apply(["--out", str(d)]), 1)
                self.assertEqual(C.g0_check([]), 2)
            self.assertIn("apply: refused: G0 is not signed", buf.getvalue())
            self.assertIn("G0 NOT SIGNED", buf.getvalue())
            self.assertNotIn("zqx", buf.getvalue())
            C.g0_problem = lambda: None
            with redirect_stdout(io.StringIO()):
                self.assertEqual(C.g0_check([]), 0)
        finally:
            C.g0_problem = real_problem
        self.assertEqual({w: w.read_bytes() if w.exists() else None for w in WATCHED}, before, "nothing written")

    def test_g0_check_asks_the_one_rule_with_the_checkouts_root(self):
        asked = []
        g0 = _load("hudhud_g0")
        real_load = C._load
        try:
            C._load = lambda name: type("M", (), {"g0_problem": staticmethod(lambda root: asked.append(root) or "no tag")}) \
                if name == "hudhud_g0" else real_load(name)
            with redirect_stdout(io.StringIO()):
                self.assertEqual(C.g0_check([]), 2)
        finally:
            C._load = real_load
        self.assertEqual(asked, [C.ROOT])
        self.assertEqual(g0.TAG, "hudhud-g0-30nov2026", "D29's tag name")

    def test_the_ledger_is_consistent(self):
        with redirect_stdout(io.StringIO()):
            self.assertEqual(C.ledger_check([]), 0)


class PerRunFolders(unittest.TestCase):
    """BC-502 (2 Dec 2026): two self-test runs at once must not share a folder or a log file."""
    SCRIPTS = ["test_hudhud_cycle", "test_hudhud_claude_input_ledger", "test_hudhud_cycle_hardening",
               "test_hudhud_review_fixes", "test_hudhud_prefilter"]

    def test_every_test_folder_carries_the_run_suffix(self):
        for name in self.SCRIPTS:
            src = (ROOT / "scripts" / f"{name}.py").read_text(encoding="utf-8")
            fixed = re.findall(r'ROOT / "build/hudhud-[a-z-]*test[a-z-]*"', src)
            self.assertEqual(fixed, [], f"{name}: a fixed build/ test folder is shared between runs")
            self.assertIn('os.environ.get("HUDHUD_TEST_RUN", "")', src, name)

    def test_the_self_test_sets_the_suffix_and_keeps_logs_private(self):
        sh = (ROOT / "scripts" / "hudhud_cycle.sh").read_text(encoding="utf-8")
        self.assertIn('export HUDHUD_TEST_RUN="-$$"', sh)
        self.assertIn("logs=$(mktemp -d)", sh)
        self.assertNotIn('"/tmp/$t.out"', sh)
        self.assertRegex(sh, r"trap '[^']*build/hudhud-\*-test-\$\$")


if __name__ == "__main__":
    unittest.main()
