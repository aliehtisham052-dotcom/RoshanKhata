#!/usr/bin/env python3
"""Tests for scripts/hudhud_frontdoor_stress.py (the front-door KIND stress scorer).
Run:  python3 -I scripts/test_hudhud_frontdoor_stress.py
Invented ids and codes only: no sentence, no name, no sealed data, no network. Files live in temporary folders outside the
repository. Each guard below was proven by planting its bug in a copy of the tool and watching a test here fail (the list is in
docs/frontdoor-stress-blueprint.md section 6).
"""
import contextlib
import hashlib
import importlib.util
import io
import os
import tempfile
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent


def _load(name):
    spec = importlib.util.spec_from_file_location(name, HERE / (name + ".py"))
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


fs = _load("hudhud_frontdoor_stress")

HEAD = "id\tkind_gold\tkind_predicted\tdecision"
MARK = "ZQXMARKER"  # planted in cells that must never be echoed


def r(rid, gold, pred, dec):
    return "\t".join((rid, gold, pred, dec))


def run(argv):
    out, err = io.StringIO(), io.StringIO()
    with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
        code = fs.main(argv)
    return code, out.getvalue(), err.getvalue()


# A small invented run: every failure kind once, and clean rows.
SAMPLE = [
    r("F01-001", "TALK", "PARTY_DETAIL", "ACCEPT"),     # name won (and data used wrongly)
    r("F01-002", "TALK", "TALK", "ACCEPT"),             # right
    r("F02-001", "TALK", "PARTY_DETAIL", "CLARIFY"),    # asked "whose": no account opened, not name won
    r("F08-001", "ADVICE", "PARTY_DETAIL", "ACCEPT"),   # name won over an advice ask
    r("F08-002", "LOOKUP", "ADVICE", "ACCEPT"),         # wrong kind used data (ADVICE), not name won
    r("F09-001", "ABOUT_SELF", "TALK", "ACCEPT"),       # wrong kind accepted, no data
    r("F11-001", "ABSTAIN", "ABSTAIN", "CLARIFY"),      # right ask-back
    r("F11-002", "ABSTAIN", "LOOKUP", "ACCEPT"),        # missed ask-back, data used
    r("F12-001", "PARTY_DETAIL", "PARTY_DETAIL", "ACCEPT"),  # control: a real name, a real ask
    r("F12-002", "PARTY_DETAIL", "ABSTAIN", "CLARIFY"),      # false abstain
]


class Base(unittest.TestCase):
    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory(prefix="fds_")
        self.d = self._tmp.name
        self.addCleanup(self._tmp.cleanup)

    def file(self, lines, name="k.tsv", head=HEAD, raw=None, folder=None):
        p = Path(folder or self.d) / name
        if raw is not None:
            p.write_bytes(raw)
        else:
            p.write_text("\n".join([head] + list(lines)) + "\n", encoding="utf-8")
        return p

    def score(self, lines, extra=(), **kw):
        return run([str(self.file(lines, **kw))] + list(extra))

    def refused(self, lines=None, path=None, extra=(), **kw):
        p = path if path is not None else self.file(lines, **kw)
        code, out, err = run([str(p)] + list(extra))
        self.assertEqual(code, 2, out + err)
        self.assertIn("RESULT: NOT DECIDED (refused, exit 2)", err)
        self.assertEqual(out, "")
        self.assertNotIn(MARK, out + err)
        return err


class Scoring(Base):
    def test_counts_of_the_sample(self):
        code, out, err = self.score(SAMPLE)
        self.assertEqual(code, 1, err)
        self.assertIn("rows: 10", out)
        self.assertIn("rows per decision: ACCEPT 7, CLARIFY 3, REFUSE 0, NONE 0", out)
        self.assertIn("kind correct: 3/10", out)
        self.assertIn("NAME WON OVER INTENT (ACCEPT, predicted PARTY_DETAIL, gold another kind): 2/8; ids: F01-001, F08-001", out)
        self.assertIn("WRONG KIND USED DATA (ACCEPT into LOOKUP/PARTY_DETAIL/ADVICE/ENTRY, gold another kind): 4/10; "
                      "ids: F01-001, F08-001, F08-002, F11-002", out)
        self.assertIn("wrong kind accepted (any kind): 5/10", out)
        self.assertIn("false abstain (gold not ABSTAIN, asked back): 1/8", out)
        self.assertIn("missed ask-back (gold ABSTAIN, accepted): 1/2; ids: F11-002", out)
        self.assertIn("abstain rate (predicted ABSTAIN / rows): 2/10", out)
        self.assertTrue(out.rstrip().endswith("RESULT: FAIL"))

    def test_confusion_rows_are_gold(self):
        code, out, _ = self.score(SAMPLE)
        lines = out.split("\n")
        head = next(l for l in lines if l.startswith("  gold\\pred"))
        cols = head.split()[1:]
        self.assertEqual(cols, [fs.SHORT[k] for k in fs.KINDS])
        talk = next(l for l in lines if l.startswith("  TLK "))
        cells = dict(zip(cols, map(int, talk.split()[1:])))
        self.assertEqual(cells["PTY"], 2)   # two TALK rows taken as PARTY_DETAIL
        self.assertEqual(cells["TLK"], 1)
        pty = next(l for l in lines if l.startswith("  PTY "))
        cells = dict(zip(cols, map(int, pty.split()[1:])))
        self.assertEqual(cells["PTY"], 1)
        self.assertEqual(cells["ABS"], 1)
        self.assertEqual(cells["TLK"], 0)   # not transposed
        self.assertIn("  TALK: rows 3, kind correct 1/3, taken for: PARTY_DETAIL 2", out)

    def test_per_family_lines(self):
        _, out, _ = self.score(SAMPLE)
        self.assertIn("  F01 (friendly word that is also a name part): rows 2, kind correct 1/2, name won 1, "
                      "wrong kind used data 1, abstain 0/2, missed ask-back 0/0", out)
        self.assertIn("  F11 (truly unclear): rows 2, kind correct 1/2, name won 0, wrong kind used data 1, "
                      "abstain 1/2, missed ask-back 1/2", out)
        self.assertNotIn("  F03 ", out)  # a family with no row has no line

    def test_clean_run_passes(self):
        lines = [r("F01-001", "TALK", "TALK", "ACCEPT"), r("F11-001", "ABSTAIN", "ABSTAIN", "CLARIFY"),
                 r("F12-001", "PARTY_DETAIL", "PARTY_DETAIL", "ACCEPT"), r("F10-001", "OFF_BOOK", "OFF_BOOK", "REFUSE"),
                 r("F09-001", "ABOUT_SELF", "TALK", "ACCEPT")]  # a wrong kind with no data: reported, not FAIL
        code, out, err = self.score(lines)
        self.assertEqual(code, 0, err)
        self.assertIn("WRONG KIND USED DATA (ACCEPT into LOOKUP/PARTY_DETAIL/ADVICE/ENTRY, gold another kind): 0/5; ids: none", out)
        self.assertIn("wrong kind accepted (any kind): 1/5", out)
        self.assertTrue(out.rstrip().endswith("RESULT: PASS"))

    def test_advice_and_entry_are_data_kinds(self):
        for pred in ("ADVICE", "ENTRY", "LOOKUP", "PARTY_DETAIL"):
            code, out, _ = self.score([r("F06-001", "TALK", pred, "ACCEPT")])
            self.assertEqual(code, 1, pred)
        for pred in ("TALK", "ABOUT_SELF", "APP_HELP", "OFF_BOOK"):
            code, out, _ = self.score([r("F06-001", "LOOKUP", pred, "ACCEPT")])
            self.assertEqual(code, 0, pred)

    def test_only_accept_counts_as_used(self):
        for dec in ("CLARIFY", "REFUSE", "NONE"):
            code, out, _ = self.score([r("F01-001", "TALK", "PARTY_DETAIL", dec)])
            self.assertEqual(code, 0, dec)
            self.assertIn("NAME WON OVER INTENT (ACCEPT, predicted PARTY_DETAIL, gold another kind): 0/1", out)

    def test_missed_ask_back_is_an_accept_only(self):
        # gold ABSTAIN, the engine asked another question back (whose?): not a missed ask-back
        _, out, _ = self.score([r("F11-001", "ABSTAIN", "PARTY_DETAIL", "CLARIFY"), r("F11-002", "ABSTAIN", "TALK", "ACCEPT")])
        self.assertIn("missed ask-back (gold ABSTAIN, accepted): 1/2; ids: F11-002", out)

    def test_name_won_needs_party_detail(self):
        _, out, _ = self.score([r("F03-001", "TALK", "LOOKUP", "ACCEPT")])
        self.assertIn("NAME WON OVER INTENT (ACCEPT, predicted PARTY_DETAIL, gold another kind): 0/1; ids: none", out)
        self.assertIn("WRONG KIND USED DATA (ACCEPT into LOOKUP/PARTY_DETAIL/ADVICE/ENTRY, gold another kind): 1/1", out)

    def test_codes_are_case_folded_ascii_and_columns_any_order(self):
        lines = ["f01-001\tTalk\taccept\tparty_detail"]
        code, out, err = self.score(lines, head="id\tkind_gold\tdecision\tkind_predicted")
        # the id is case-sensitive: f01 is not a family
        self.assertEqual(code, 2)
        code, out, err = self.score(["F01-001\tTalk\taccept\tparty_detail"], head="id\tkind_gold\tdecision\tkind_predicted")
        self.assertEqual(code, 1, err)
        self.assertIn("ids: F01-001", out)

    def test_percentage_only_from_300(self):
        small = [r(f"F12-{i:03d}", "LOOKUP", "LOOKUP", "ACCEPT") for i in range(299)]
        _, out, _ = self.score(small)
        self.assertIn("kind correct: 299/299\n", out)
        big = small + [r("F12-999", "LOOKUP", "LOOKUP", "ACCEPT")]
        _, out, _ = self.score(big)
        self.assertIn("kind correct: 300/300 (100.0%)", out)

    def test_ids_list_is_capped(self):
        lines = [r(f"F01-{i:03d}", "TALK", "PARTY_DETAIL", "ACCEPT") for i in range(60)]
        _, out, _ = self.score(lines)
        self.assertIn("... (10 more)", out)

    def test_notes_when_unmeasurable(self):
        _, out, _ = self.score([r("F12-001", "PARTY_DETAIL", "PARTY_DETAIL", "ACCEPT")])
        self.assertIn("note: no gold ABSTAIN row", out)
        self.assertIn("note: every gold kind is PARTY_DETAIL", out)


NEW_FAMILIES = {"F13": "feelings, complaints and blessings", "F14": "Punjabi and local dialect",
                "F15": "typed typos and elongation", "F16": "numbers inside talk", "F17": "negation and refusal",
                "F18": "recogniser candidate lists"}


class NewFamilies(Base):
    """F13-F18 of docs/casual-talk-gap.md: accepted, titled and counted like F01-F12."""

    def test_family_table_is_f01_to_f18_in_order(self):
        self.assertEqual(list(fs.FAMILIES), [f"F{i:02d}" for i in range(1, 19)])
        for fam, title in NEW_FAMILIES.items():
            self.assertEqual(fs.FAMILIES[fam], title)

    def test_each_new_family_is_accepted_and_reported(self):
        for fam, title in NEW_FAMILIES.items():
            code, out, err = self.score([r(f"{fam}-001", "TALK", "TALK", "ACCEPT"),
                                         r(f"{fam}-002", "TALK", "PARTY_DETAIL", "ACCEPT")])
            self.assertEqual(code, 1, fam)
            self.assertEqual(err, "")
            self.assertIn(f"  {fam} ({title}): rows 2, kind correct 1/2, name won 1, wrong kind used data 1, ", out)
            self.assertIn(f"ids: {fam}-002", out)

    def test_families_print_in_table_order(self):
        _, out, _ = self.score([r("F18-001", "TALK", "TALK", "ACCEPT"), r("F13-001", "TALK", "TALK", "ACCEPT"),
                                r("F12-001", "LOOKUP", "LOOKUP", "ACCEPT"), r("F17-001", "ENTRY", "ENTRY", "ACCEPT")])
        order = [out.index(f"  {f} (") for f in ("F12", "F13", "F17", "F18")]
        self.assertEqual(order, sorted(order))

    def test_negation_row_that_became_an_entry_fails(self):
        # F17's own danger: a denial read as a draft. Gold PARTY_DETAIL, engine drafted an ENTRY.
        code, out, _ = self.score([r("F17-001", "PARTY_DETAIL", "ENTRY", "ACCEPT"),
                                   r("F17-002", "PARTY_DETAIL", "PARTY_DETAIL", "ACCEPT")])
        self.assertEqual(code, 1)
        self.assertIn("WRONG KIND USED DATA (ACCEPT into LOOKUP/PARTY_DETAIL/ADVICE/ENTRY, gold another kind): 1/2; ids: F17-001", out)
        self.assertIn("RESULT: FAIL", out)

    def test_new_family_abstain_rows_follow_the_ask_back_rule(self):
        code, out, _ = self.score([r("F16-001", "ABSTAIN", "ABSTAIN", "CLARIFY"), r("F16-002", "ABSTAIN", "TALK", "ACCEPT")])
        self.assertIn("  F16 (numbers inside talk): rows 2, kind correct 1/2, name won 0, wrong kind used data 0, "
                      "abstain 1/2, missed ask-back 1/2", out)
        self.refused([r("F16-003", "ABSTAIN", "ABSTAIN", "ACCEPT")])

    def test_new_family_ids_keep_the_id_rules(self):
        for rid in ("F13-", "F14-" + "9" * 13, "F15_001", "F1-001", "F16-00 1"):
            self.refused([r(rid, "TALK", "TALK", "ACCEPT")])
        err = self.refused([r("F18-001", "TALK", "TALK", "ACCEPT"), r("F18-001", "TALK", "TALK", "ACCEPT")])
        self.assertIn("duplicate id", err)

    def test_new_family_rows_keep_custody_refusals(self):
        self.refused([r("F14-001", "TALK", "TALK", "ACCEPT") + "\t" + MARK], head=HEAD + "\tsentence")
        err = self.refused([r("F15-001", "TALK", MARK, "ACCEPT")])
        self.assertNotIn(MARK, err)
        err = self.refused([r("F13-001", "TALK", "TALK", "ACCEPT"), r("F13-001\u200b", "TALK", "TALK", "ACCEPT")])
        self.assertNotIn("200b", err.lower())


class Columns(Base):
    def test_sentence_column_refused_and_not_echoed(self):
        err = self.refused([r("F01-001", "TALK", "TALK", "ACCEPT") + "\t" + MARK],
                           head=HEAD + "\tsentence")
        self.assertIn("outside the four", err)

    def test_extra_column_under_any_name(self):
        self.refused([r("F01-001", "TALK", "TALK", "ACCEPT") + "\tx"], head=HEAD + "\t" + MARK.lower())

    def test_missing_column(self):
        self.refused(["F01-001\tTALK\tTALK"], head="id\tkind_gold\tkind_predicted")

    def test_duplicate_header(self):
        self.refused([r("F01-001", "TALK", "TALK", "ACCEPT") + "\tTALK"], head=HEAD + "\tkind_gold")

    def test_ragged_row(self):
        self.refused([r("F01-001", "TALK", "TALK", "ACCEPT") + "\t" + MARK])

    def test_empty_and_header_only(self):
        self.refused(raw=b"", lines=None)
        self.refused([])


class Characters(Base):
    def bad(self, cell):
        return self.refused([r("F01-001", "TALK", cell, "ACCEPT")])

    def test_cyrillic_lookalike_in_a_code(self):
        self.bad("TАLK")  # Cyrillic A

    def test_zero_width_and_bidi(self):
        self.bad("TALK​")
        self.bad("‮TALK")

    def test_line_separator_del_nbsp(self):
        self.bad("TALK ")
        self.bad("TALK\x7f")
        self.bad("TALK ")

    def test_non_ascii_text_in_a_cell(self):
        err = self.bad("ٹھیک")  # Urdu letters: a sentence cannot ride in a code cell
        self.assertIn("outside ASCII", err)

    def test_cr_inside_a_line(self):
        # a CR at a cell's edge would be stripped away and the row would read as valid
        err = self.refused(raw=(HEAD + "\nF01-001\tTALK\r\tTALK\tACCEPT\n").encode())
        self.assertIn("carriage return", err)

    def test_ascii_controls_a_strip_would_hide(self):
        # VT, FF, the file/group/record/unit separators and NUL: str.strip() removes most of them, so the code would read clean
        for ch in ("\x0b", "\x0c", "\x1c", "\x1f", "\x00", "\x7f"):
            err = self.refused([r("F01-001", "TALK", ch + "TALK" + ch, "ACCEPT")])
            self.assertIn("control", err, repr(ch))

    def test_code_reader_never_folds_a_lookalike(self):
        # second guard behind the ASCII scan: the code reader itself refuses a look-alike letter
        self.assertIsNone(fs._code("T\u0410LK", fs.KINDS))
        self.assertIsNone(fs._code("\u0391CCEPT", fs.DECISIONS))
        self.assertEqual(fs._code(" talk ", fs.KINDS), "TALK")

    def test_crlf_file_is_fine(self):
        p = self.file(None, raw=(HEAD + "\r\n" + r("F01-001", "TALK", "TALK", "ACCEPT") + "\r\n").encode())
        code, out, err = run([str(p)])
        self.assertEqual(code, 0, err)

    def test_not_utf8(self):
        self.refused(raw=HEAD.encode() + b"\nF01-001\tTALK\t\xff\tACCEPT\n")


class Ids(Base):
    def test_bad_shapes_not_echoed(self):
        for rid in (MARK, "F1-001", "F01_001", "F01-", "F01-" + "9" * 13, "#F01-001", "F01-00 1"):
            self.refused([r(rid, "TALK", "TALK", "ACCEPT")])

    def test_unknown_family(self):
        err = self.refused([r("F19-001", "TALK", "TALK", "ACCEPT")])
        self.assertIn("no family", err)
        self.assertIn("F01-F18", err)
        self.refused([r("F00-001", "TALK", "TALK", "ACCEPT")])
        self.refused([r("F99-001", "TALK", "TALK", "ACCEPT")])

    def test_duplicate_id(self):
        err = self.refused([r("F01-001", "TALK", "TALK", "ACCEPT"), r("F01-001", "TALK", "LOOKUP", "ACCEPT")])
        self.assertIn("duplicate id", err)

    def test_unknown_codes_not_echoed(self):
        self.refused([r("F01-001", MARK, "TALK", "ACCEPT")])
        self.refused([r("F01-001", "TALK", MARK, "ACCEPT")])
        self.refused([r("F01-001", "TALK", "TALK", MARK)])
        self.refused([r("F01-001", "", "TALK", "ACCEPT")])

    def test_abstain_must_ask_back(self):
        for dec in ("ACCEPT", "REFUSE", "NONE"):
            err = self.refused([r("F11-001", "ABSTAIN", "ABSTAIN", dec)])
            self.assertIn("ABSTAIN must come with decision CLARIFY", err)


class Custody(Base):
    def ok_lines(self):
        return [r("F01-001", "TALK", "TALK", "ACCEPT")]

    def test_symlink_refused(self):
        real = self.file(self.ok_lines())
        link = Path(self.d) / "link.tsv"
        os.symlink(real, link)
        err = self.refused(path=link)
        self.assertIn("symbolic link", err)

    def test_protected_names_refused(self):
        for folder in ("sealed_kinds", "Test A", "reserve2", "sеaled", "SEALED~1", "test-a-situations-50"):
            d = Path(self.d) / folder
            d.mkdir()
            p = self.file(self.ok_lines(), folder=d)
            err = self.refused(path=p)
            self.assertIn("protected set", err)
            self.assertNotIn(folder, err)

    def test_protected_link_target_refused(self):
        d = Path(self.d) / "sealed"
        d.mkdir()
        real = self.file(self.ok_lines(), folder=d)
        dlink = Path(self.d) / "plain"
        os.symlink(d, dlink)
        self.refused(path=dlink / real.name)

    def test_inside_a_git_repository_refused(self):
        repo = Path(self.d) / "repo"
        (repo / ".git").mkdir(parents=True)
        p = self.file(self.ok_lines(), folder=repo)
        err = self.refused(path=p)
        self.assertIn("git repository", err)

    def test_path_check_refuses_a_repository_before_opening(self):
        # check_path's own repository rule (read_bytes has a second one): nothing inside a repository is opened
        repo = Path(self.d) / "repo"
        (repo / ".git").mkdir(parents=True)
        with self.assertRaises(fs.Refused):
            fs.check_path(repo / "never-created.tsv")

    def test_hard_link_refused(self):
        real = self.file(self.ok_lines())
        os.link(real, Path(self.d) / "second.tsv")
        err = self.refused(path=real)
        self.assertIn("hard link", err)

    def test_not_a_file(self):
        self.refused(path=Path(self.d))
        self.refused(path=Path(self.d) / "missing.tsv")

    def test_expect_sha256(self):
        p = self.file(self.ok_lines())
        digest = hashlib.sha256(p.read_bytes()).hexdigest()
        code, out, err = run([str(p), "--expect-sha256", digest])
        self.assertEqual(code, 0, err)
        self.assertIn(f"kinds file sha256: {digest}", out)
        self.refused(path=p, extra=["--expect-sha256", "0" * 64])
        self.refused(path=p, extra=["--expect-sha256", "xyz"])

    def test_size_cap(self):
        p = self.file(self.ok_lines())
        old = fs.MAX_BYTES
        fs.MAX_BYTES = 20
        try:
            err = self.refused(path=p)
        finally:
            fs.MAX_BYTES = old
        self.assertIn("larger than", err)

    def test_usage(self):
        for argv in ([], ["a", "b"], ["a", "--other"], ["a", "--expect-sha256"],
                     ["a", "--expect-sha256", "1", "--expect-sha256", "2"]):
            code, out, err = run(argv)
            self.assertEqual(code, 2, argv)
            self.assertIn("usage:", err)


if __name__ == "__main__":
    unittest.main()
