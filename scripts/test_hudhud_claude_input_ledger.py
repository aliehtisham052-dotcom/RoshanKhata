#!/usr/bin/env python3
"""Tests of scripts/hudhud_claude_input_ledger.py (D25 conditions; docs/claude-input-rows-30nov2026.md) and of the cycle's
claude-input source.   python3 -I scripts/test_hudhud_claude_input_ledger.py

Tiny invented rows in a temporary folder OUTSIDE the repository only; no sealed, reserve or generative file of the owner is
read. The repository's bank, ledger and sense.bin are compared before and after and must not move."""
import importlib.util
import io
import os
import re
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent


def _load(name):
    spec = importlib.util.spec_from_file_location(name, ROOT / "scripts" / f"{name}.py")
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


L = _load("hudhud_claude_input_ledger")
C = _load("hudhud_cycle")
WATCHED = [ROOT / "shared/src/jvmSharedTest/resources/hudhud/bank.tsv", ROOT / "app/src/main/assets/hudhud/sense.bin",
           ROOT / "docs/hudhud-bank-additions.tsv"]

# invented, unrelated sentences (placeholders only)
S1 = "{NAME} ne parson shaam ko jama karwaye the paise dukaan par"
S2 = "kal subah bazaar band rahega is liye saaman aaj hi mangwa lo"
S3 = "mera hisaab dikhao pichle mahine ka sab saaf saaf likh kar"
OK = "label=human"
# D37 fixtures: a reordered copy (word rule only) and a spelling-noise copy (edit rule only) of an invented protected sentence.
W_SRC = "kal subah dukaan par bijli ka bill jama karwana hai mujhe"
W_COPY = "mujhe hai karwana jama bill ka bijli par dukaan subah kal"
E_SRC = "godown stock register"
E_COPY = "godown stock registar"


def row(text, source="claude-input", cls=f"situation=s1;{OK}", lang="ur-Latn", meaning="entry_got"):
    return "\t".join([lang, meaning, text, source, cls])


def run(fn, argv):
    buf = io.StringIO()
    with redirect_stdout(buf):
        rc = fn(argv)
    return rc, buf.getvalue()


class Base(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.before = {p: p.read_bytes() for p in WATCHED}

    @classmethod
    def tearDownClass(cls):
        for p, b in cls.before.items():
            assert p.read_bytes() == b, f"the ledger tests changed {p}"

    def setUp(self):
        self._t = tempfile.TemporaryDirectory()
        self.d = Path(self._t.name)

    def tearDown(self):
        self._t.cleanup()

    def put(self, name, lines):
        p = self.d / name
        p.write_text("".join(l + "\n" for l in lines), encoding="utf-8")
        return str(p)


class CycleSource(Base):
    def test_claude_input_is_an_allowed_source_and_needs_a_class(self):
        self.assertIn("claude-input", C.SOURCES)
        self.assertIn("claude-input", C.NEEDS_CLASS)
        problems = []
        C.read_additions(self.put("a.tsv", [row(S1, cls="")]), problems)
        self.assertTrue(any("names the class" in p for p in problems), problems)
        problems = []
        rows = C.read_additions(self.put("b.tsv", [row(S1)]), problems)
        self.assertEqual((problems, len(rows)), ([], 1))

    def test_a_label_set_by_claude_is_refused_by_the_reader(self):
        problems = []
        C.read_additions(self.put("a.tsv", [row(S1, cls="situation=s1;label=claude")]), problems)
        self.assertTrue(any("never a training target" in p for p in problems), problems)

    def test_which_rows_count_as_claude_input(self):
        for src in ("claude-input", "checklog-class", "synthetic"):
            self.assertTrue(C.is_claude_input(src, ""), src)
        self.assertTrue(C.is_claude_input("pair", "pair:side"))
        self.assertTrue(C.is_claude_input("pair", "pair:side;parent=claude"))
        # 1 Dec 2026 (audit): a declared parent never clears the tag, nothing verifies it
        self.assertTrue(C.is_claude_input("pair", "pair:side;parent=owner"))
        self.assertTrue(C.is_claude_input("pair", "pair:side;parent=human"))
        # review M1 (1 Dec 2026): fail-safe, an unknown source is Claude-input too (it was False: a way round every check)
        self.assertTrue(C.is_claude_input("other", ""))

    def test_the_summary_counts_by_source(self):
        rows = [(1, "en", "m1", "a", "claude-input", "c"), (2, "en", "m1", "b", "synthetic", ""), (3, "en", "m2", "c", "pair", "pair:x"),
                (4, "en", "m2", "d", "pair", "pair:x;parent=human"), (5, "en", "m2", "e", "checklog-class", "BC-1")]
        s = C.claude_input_summary(rows)
        self.assertEqual(s["total"], 5)
        self.assertEqual(s["of"], 5)
        self.assertEqual(s["by_source"], {"claude-input": 1, "synthetic": 1, "pair (Claude parent)": 1,
                                          "pair (parent=human declared, unverified)": 1, "checklog-class": 1})
        self.assertIn("Claude-input rows: 5 of 5", C.claude_input_line(s))

    def test_the_gate_report_and_json_carry_the_count(self):
        out = ROOT / ("build/hudhud-cycle-test-ledger" + os.environ.get("HUDHUD_TEST_RUN", ""))
        f = self.put("add.tsv", [row("{NAME} ne parson 735 jama karwaye the shaam ko", cls="situation=s1;label=human")])
        try:
            rc, said = run(C.gate, ["--additions", f, "--out", str(out)])
            self.assertEqual(rc, 0, said)
            self.assertIn("Claude-input rows: 1 of 1 (claude-input 1)", said)
            rc, n = run(C.claude_input_count, ["--out", str(out)])
            self.assertEqual(n.strip(), "1")
        finally:
            import shutil
            shutil.rmtree(out, ignore_errors=True)


class Firewall(Base):
    def check(self, additions, **paths):
        argv = ["--check", "--additions", additions]
        if not paths:
            argv.append("--allow-no-protected")
        for k, v in paths.items():
            for p in v:
                argv += [f"--{k}", p]
        return run(L.check, argv)

    def test_a_clean_run_passes(self):
        add = self.put("add.tsv", [row(S1)])
        sealed = self.put("sealed.tsv", ["language\tmeaning\tsentence","en\tto_get\tcompletely different words about weather and rain today in the city"])
        rc, said = self.check(add, sealed=[sealed])
        self.assertEqual(rc, 0, said)
        self.assertIn("OK", said)

    def test_each_kind_not_given_is_said_as_not_checked_without_changing_the_exit_code(self):
        # security audit 1 Dec 2026 (C): a run with only --sealed passed and said nothing of reserve and generative
        add = self.put("add.tsv", [row(S1)])
        far = "completely different words about weather and rain today in the city"
        sealed = self.put("sealed.txt", [far])
        rc, said = self.check(add, sealed=[sealed])
        self.assertEqual(rc, 0, said)
        self.assertIn("NOT CHECKED: reserve", said)
        self.assertIn("NOT CHECKED: generative", said)
        self.assertNotIn("NOT CHECKED: sealed", said)
        rc, said = self.check(add, sealed=[sealed], reserve=[self.put("r.txt", [far + " again"])],
                              generative=[self.put("g.txt", [far + " once more"])])
        self.assertEqual(rc, 0, said)
        self.assertNotIn("NOT CHECKED", said)
        rc, said = self.check(add)   # --allow-no-protected: all three said, exit code as before
        self.assertEqual(rc, 0, said)
        for k in ("sealed", "reserve", "generative"):
            self.assertIn(f"NOT CHECKED: {k}", said)

    def test_the_same_sentence_in_sealed_reserve_or_generative_is_refused_and_never_printed(self):
        add = self.put("add.tsv", [row(S1), row(S2)])
        for kind, text in (("sealed", S1), ("reserve", S2), ("generative", S1)):
            f = self.put(f"{kind}.txt", [text])
            rc, said = self.check(add, **{kind: [f]})
            self.assertEqual(rc, 1, said)
            self.assertIn(f"{kind} {kind}.txt:1", said)
            self.assertNotIn("parson", said)
            self.assertNotIn("bazaar", said)

    def test_a_near_duplicate_is_refused(self):
        add = self.put("add.tsv", [row(S1)])
        f = self.put("sealed.txt", [S1 + " bhi"])
        rc, said = self.check(add, sealed=[f])
        self.assertEqual(rc, 1, said)
        self.assertIn("near-duplicate", said)
        self.assertNotIn("parson", said)

    def test_a_protected_row_that_carries_a_claude_source_is_refused(self):
        add = self.put("add.tsv", [row(S1)])
        for tag in ("claude-input", "checklog-class", "synthetic", "pair", "old-bank"):
            f = self.put("gen.tsv", ["language\tmeaning\tsentence\tsource", f"en\tto_get\tan unrelated owner sentence about the shop and its keys\t{tag}"])
            rc, said = self.check(add, generative=[f])
            self.assertEqual(rc, 1, f"{tag}: {said}")
            self.assertIn("carries the Claude source", said)
        f = self.put("gen.tsv", ["language\tmeaning\tsentence\tsource\tclass", "en\tto_get\tan unrelated owner sentence about the shop and its keys\tpair\tpair:x;parent=human"])
        rc, said = self.check(add, generative=[f])   # a declared parent does not clear a pair row (audit 1 Dec 2026)
        self.assertEqual(rc, 1, said)

    def test_protected_files_inside_the_repository_are_refused(self):
        add = self.put("add.tsv", [row(S1)])
        rc, said = self.check(add, sealed=[str(ROOT / "docs")])
        self.assertEqual(rc, 2, said)

    def test_nothing_protected_is_read_unless_given(self):
        add = self.put("add.tsv", [row(S1)])
        rc, said = self.check(add)
        self.assertEqual(rc, 0, said)
        self.assertIn("NO protected file was given", said)
        rc, said = run(L.check, ["--check", "--additions", add])
        self.assertEqual(rc, 2, said)

    def test_the_sentence_column_is_read_by_name_not_by_length(self):
        # review 1 Dec 2026: a longer `meaning` column must not hide the sentence (old "most letters" guess)
        sealed = self.put("s.tsv", ["id\tsource\tmeaning\tsentence", "1\tOwner\ta very long meaning column that is longer than the sentence\t" + S1])
        add = self.put("add.tsv", [row(S1)])
        rc, said = self.check(add, sealed=[sealed])
        self.assertEqual(rc, 1, said)
        self.assertNotIn(S1, said)

    def test_a_header_is_not_a_sentence_and_a_headerless_table_is_refused(self):
        sealed = self.put("s.tsv", ["id\tsource\tsentence", "1\tOwner\t" + S2])
        add = self.put("add.tsv", [row(S1)])
        rc, said = self.check(add, sealed=[sealed])
        self.assertEqual(rc, 0, said)
        self.assertIn("1 sentences read", said)
        bad = self.put("b.tsv", ["1\tOwner\t" + S2])
        rc, said = self.check(add, sealed=[bad])
        self.assertEqual(rc, 2, said)

    def test_a_pair_row_with_a_claude_parent_is_checked_like_claude_input(self):
        add = self.put("add.tsv", [row(S1, source="pair", cls=f"pair:side;{OK}"), row(S2, source="pair", cls=f"pair:side;parent=human;{OK}")])
        rc, said = self.check(add, sealed=[self.put("s.txt", [S1])])
        self.assertEqual(rc, 1, said)
        # a pair row that DECLARES parent=human is still Claude-input: the same sentence in the sealed set is refused (audit 1 Dec 2026)
        rc, said = self.check(add, sealed=[self.put("s2.txt", [S2])])
        self.assertEqual(rc, 1, said)

    def test_the_old_bank_counts_with_include_bank(self):
        bank_line = (ROOT / "shared/src/jvmSharedTest/resources/hudhud/bank.tsv").read_text(encoding="utf-8").splitlines()[0].split("\t")[-1]
        add = self.put("add.tsv", [row(S1)])
        f = self.put("sealed.txt", [bank_line])
        self.assertEqual(self.check(add, sealed=[f])[0], 0)
        rc, said = run(L.check, ["--check", "--additions", add, "--sealed", f, "--include-bank"])
        self.assertEqual(rc, 1, said)
        self.assertNotIn(bank_line, said)


class FirewallD37(Base):
    """TODO-4 (ledger part, D37): the ledger applies the word and edit rules through hudhud_sets.leak_extra_hits. A protected row
    (sealed, reserve, generative) has no comparable meaning label, so a word/edit-only hit is REPORTED (exit 0, ids and
    file:line only), and only the 3-gram hit refuses, as before."""

    def check(self, additions, **paths):
        argv = ["--check", "--additions", additions]
        for k, v in paths.items():
            for p in v:
                argv += [f"--{k}", p]
        return run(L.check, argv)

    def test_d37_a_word_only_near_copy_is_reported_not_refused_in_every_protected_kind_and_never_printed(self):
        add = self.put("add.tsv", [row(W_COPY)])
        for kind in ("sealed", "reserve", "generative"):
            f = self.put(f"{kind}.txt", [W_SRC])
            rc, said = self.check(add, **{kind: [f]})
            self.assertEqual(rc, 0, said)
            self.assertIn(f"{kind} {kind}.txt:1: word rule hit (D37) on Claude-input additions:1 (sentence not shown): REPORT", said)
            self.assertIn("claude-input ledger OK", said)
            self.assertNotIn("REFUSED", said)
            self.assertNotIn(W_SRC, said)
            self.assertNotIn("bijli", said)

    def test_d37_an_edit_only_near_copy_is_reported_not_refused_and_never_printed(self):
        add = self.put("add.tsv", [row(E_COPY, lang="en")])
        for kind in ("sealed", "reserve", "generative"):
            f = self.put(f"{kind}.txt", ["id\tsentence", f"7\t{E_SRC}"])
            rc, said = self.check(add, **{kind: [f]})
            self.assertEqual(rc, 0, said)
            self.assertIn(f"{kind} {kind}.txt:2: edit rule hit (D37) on Claude-input additions:1 (sentence not shown): REPORT", said)
            self.assertNotIn(E_SRC, said)
            self.assertNotIn("godown", said)

    def test_d37_the_meaning_label_makes_no_difference_a_protected_row_has_no_comparable_label(self):
        # same label, another label, and a protected file whose own `meaning` column says the same word: always a report
        outcomes = set()
        for label in ("to_get", "to_give", "entry_got"):
            add = self.put("add.tsv", [row(E_COPY, lang="en", meaning=label)])
            for header, line in (("sentence", E_SRC), ("meaning\tsentence", f"to_get\t{E_SRC}")):
                f = self.put("sealed.tsv", [header, line])
                rc, said = self.check(add, sealed=[f])
                outcomes.add((rc, "REPORT" in said, "REFUSED" in said))
        self.assertEqual(outcomes, {(0, True, False)})

    def test_d37_a_3_gram_copy_still_refuses_and_is_not_said_a_second_time_as_a_word_hit(self):
        add = self.put("add.tsv", [row(S1)])
        f = self.put("sealed.txt", [S1 + " bhi"])
        rc, said = self.check(add, sealed=[f])
        self.assertEqual(rc, 1, said)
        self.assertIn("near-duplicate", said)
        self.assertNotIn("rule hit", said)
        self.assertNotIn("REPORT", said)

    def test_d37_a_refusal_and_a_report_can_stand_together_and_the_report_is_listed_before_the_refusal(self):
        add = self.put("add.tsv", [row(S1), row(W_COPY)])
        f = self.put("sealed.txt", [S1, W_SRC])
        rc, said = self.check(add, sealed=[f])
        self.assertEqual(rc, 1, said)
        self.assertIn("sealed.txt:2: word rule hit (D37) on Claude-input additions:2", said)
        self.assertIn("is the same sentence as Claude-input additions:1", said)
        self.assertLess(said.index("word rule hit"), said.index("REFUSED"))

    def test_d37_the_old_bank_with_include_bank_is_checked_by_the_new_rules_too(self):
        bank = (ROOT / "shared/src/jvmSharedTest/resources/hudhud/bank.tsv").read_text(encoding="utf-8").splitlines()
        text = next(l.split("\t")[-1] for l in bank if re.fullmatch(r"[a-z ]{30,60}", l.split("\t")[-1]))
        chars = list(text)
        for i in range(4, len(chars) - 2, 9):
            if chars[i] != " ":
                chars[i] = "q" if chars[i] != "q" else "z"
        variant = "".join(chars)
        sets = _load("hudhud_sets")
        got = sets.leak_rules(sets.near_key(variant), sets.near_key(text))
        self.assertTrue(got["edit"] and not got["char3"] and not got["word"], got)
        add = self.put("add.tsv", [row(S2)])
        f = self.put("sealed.txt", [variant])
        rc, said = run(L.check, ["--check", "--additions", add, "--sealed", f, "--include-bank"])
        self.assertEqual(rc, 0, said)
        self.assertRegex(said, r"sealed\.txt:1: edit rule hit \(D37\) on Claude-input bank:\d+ \(sentence not shown\): REPORT")
        self.assertNotIn(text, said)
        self.assertNotIn(variant, said)

    def test_d37_the_ledger_has_no_copy_of_the_rules(self):
        src = (ROOT / "scripts/hudhud_claude_input_ledger.py").read_text(encoding="utf-8")
        self.assertIn("leak_extra_hits(", src)
        self.assertIsNone(re.search(r"^\s*\w*(JACCARD|SIMILARITY|_LEAK_EDIT\w*)\s*=|_edit_distance_within|leak_rules\(|leak_hits\(|LEAK_(WORD|EDIT)",
                                    src, re.M), "the ledger defines or copies a leak rule")


class Labels(Base):
    def test_a_claude_label_or_no_label_is_refused(self):
        for cls, why in (("situation=s1", "no label basis"), ("situation=s1;label=claude", "never a training target"),
                         ("situation=s1;label=model", "never a training target"), ("situation=s1;label=guess", "is not one of")):
            rc, said = run(L.check, ["--check", "--additions", self.put("a.tsv", [row(S1, cls=cls)]), "--allow-no-protected"])
            self.assertEqual(rc, 1, f"{cls}: {said}")
            self.assertIn(why, said)

    def test_rule_human_owner_annotation_pass(self):
        for who in ("rule", "human", "owner", "annotation"):
            rc, said = run(L.check, ["--check", "--additions", self.put("a.tsv", [row(S1, cls=f"c;label={who}")]), "--allow-no-protected"])
            self.assertEqual(rc, 0, said)

    def test_the_ledger_layout_of_seven_columns_is_read(self):
        f = self.put("led.tsv", ["date\tcycle\tlanguage\tmeaning\tsource\tclass\tsentence",
                                 "2026-12-01\tabc\tur-Latn\tentry_got\tclaude-input\tc;label=human\t" + S1])
        rows, bad = L.claude_rows(f)
        self.assertEqual((len(rows), bad), (1, []))
        self.assertEqual(rows[0]["text"], S1)

    def test_the_manifest_must_list_the_additions_file_as_it_is(self):
        add = self.put("add.tsv", [row(S1)])
        good = self.put("m.tsv", ["item\tpath\tsha256", f"add.tsv\tx\t{L.sha(add)}"])
        bad = self.put("m2.tsv", ["item\tpath\tsha256", "add.tsv\tx\t" + "0" * 64])
        self.assertEqual(run(L.check, ["--check", "--additions", add, "--manifest", good, "--allow-no-protected"])[0], 0)
        self.assertEqual(run(L.check, ["--check", "--additions", add, "--manifest", bad, "--allow-no-protected"])[0], 1)


class Revocation(Base):
    LINES = ["# a comment", row(S1), row(S2, source="synthetic", cls=""), row(S3, source="pair", cls="pair:x;parent=owner"),
             row("tisra jumla bilkul alag hai", source="checklog-class", cls="BC-1")]

    def test_list_shows_the_rows_without_text_by_default(self):
        f = self.put("add.tsv", self.LINES)
        rc, said = run(L.list_rows, ["--list-claude-input", "--additions", f])
        self.assertEqual(rc, 0, said)
        self.assertIn("4 Claude-input row(s)", said)
        self.assertNotIn("parson", said)
        self.assertIn("parson", run(L.list_rows, ["--list-claude-input", "--additions", f, "--show-text"])[1])

    def test_remove_writes_a_new_file_and_keeps_the_rest_byte_for_byte(self):
        f = self.put("add.tsv", self.LINES)
        before = Path(f).read_bytes()
        out = str(self.d / "new.tsv")
        rc, said = run(L.remove_rows, ["--remove-claude-input", "--additions", f, "--out", out])
        self.assertEqual(rc, 0, said)
        self.assertEqual(Path(f).read_bytes(), before)
        self.assertEqual(Path(out).read_text(encoding="utf-8"), "# a comment\n")
        self.assertEqual(L.claude_rows(out), ([], []))

    def test_remove_never_overwrites(self):
        f = self.put("add.tsv", self.LINES)
        self.assertEqual(run(L.remove_rows, ["--remove-claude-input", "--additions", f, "--out", f])[0], 2)
        out = self.put("exists.tsv", ["x"])
        self.assertEqual(run(L.remove_rows, ["--remove-claude-input", "--additions", f, "--out", out])[0], 2)
        self.assertEqual(Path(out).read_text(encoding="utf-8"), "x\n")

    def test_remove_refuses_a_file_it_cannot_read(self):
        f = self.put("add.tsv", [row(S1), "only\ttwo"])
        self.assertEqual(run(L.remove_rows, ["--remove-claude-input", "--additions", f, "--out", str(self.d / "n.tsv")])[0], 1)
        self.assertFalse((self.d / "n.tsv").exists())


if __name__ == "__main__":
    unittest.main()
