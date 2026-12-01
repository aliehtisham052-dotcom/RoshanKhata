#!/usr/bin/env python3
"""Leak-rule hardening (security audit and code review, 1 Dec 2026).   python3 -I scripts/test_hudhud_leak_hardening.py

A  look-alike letters, zero-width characters, full-width forms, Cyrillic/Greek letters shaped like Latin ones, other scripts'
   digits, tatweel and harakat no longer slip past hudhud_sets.key / near_key / the leak rules (hudhud_sets.fold); every
   pure-ASCII sentence keys exactly as before (the shipped recipe's key), and D37's measurement on the 273 ASCII money rows is
   unchanged (37,128 pairs: char3 24, word 29, edit 50, plus 2 pairs identical once folded).
B  protected-file discovery fails closed: any case of .tsv/.csv/.txt, sub-folders, an unknown or unreadable file refused, an
   empty folder refused (hudhud_sets.protected_files, used by --sealed and by the Claude-input ledger alike).
D  the leak rules' thresholds and reporting are pinned: word Jaccard exactly 0.80 fires and 0.75 does not; one candidate that
   hits two protected rows reports both; an owner or review row never carries a comparable label.
(C, the ledger's NOT CHECKED lines, is tested in test_hudhud_claude_input_ledger.py.)

Every sentence here is INVENTED; temporary folders are made outside the repository; no sealed or reserve file is read."""
import importlib.util
import itertools
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent


def _load(name):
    spec = importlib.util.spec_from_file_location(name, ROOT / "scripts" / f"{name}.py")
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


S = _load("hudhud_sets")
L = _load("hudhud_claude_input_ledger")
RES = ROOT / "shared/src/jvmSharedTest/resources/hudhud"

# Invented sentences (Urdu script with the Urdu kaf/yeh/heh, and Roman Urdu).
UR = "کل کیا ہوا تھا"          # with Urdu kaf U+06A9, yeh U+06CC, heh U+06C1
UR_ARABIC = "كل كيا هوا تھا"    # the same with Arabic kaf, yeh, heh
ROMAN = "kal subah godown ka taala khol dena"


def repo_cells():
    """Every non-empty cell of every row of the repository's bank and test sets (the sentence column differs by file)."""
    files = sorted(list((ROOT / "docs").glob("hudhud-bank*.tsv")) + list(RES.glob("*.tsv")))
    for f in files:
        for raw in f.read_text(encoding="utf-8").splitlines():
            if raw.strip() and not raw.startswith("#"):
                for cell in raw.split("\t"):
                    if cell.strip():
                        yield cell


class A_LookAlikes(unittest.TestCase):
    def same(self, a, b):
        self.assertEqual(S.key(a), S.key(b))
        self.assertEqual(S.near_key(a), S.near_key(b))
        hits = S.leak_hits(a, None, [(b, None, "sealed x.txt:1")])
        self.assertEqual(len(hits), 1)
        self.assertTrue(hits[0]["exact"])
        self.assertIn("char3", hits[0]["rules"])

    def test_arabic_kaf_yeh_heh_key_as_the_urdu_letters(self):
        self.assertNotEqual(UR, UR_ARABIC)
        self.same(UR_ARABIC, UR)
        self.same(UR.replace("ی", "ے"), UR)          # yeh barree
        self.same(UR.replace("ی", "ى"), UR)          # alef maksura

    def test_zero_width_and_format_characters_are_removed(self):
        for zw in ("​", "‌", "‍", "‎", "‏", "⁠", "﻿", "­", "‮"):
            self.same(ROMAN.replace("godown", f"go{zw}down").replace("kal", f"k{zw}al"), ROMAN)
            self.same(UR.replace("کی", f"ک{zw}ی"), UR)

    def test_full_width_latin_and_digits(self):
        full = "".join(chr(ord(c) + 0xFEE0) if "!" <= c <= "~" else c for c in "kal 500 dene hain")
        self.assertNotEqual(full, "kal 500 dene hain")
        self.same(full, "kal 500 dene hain")

    def test_cyrillic_and_greek_look_alikes(self):
        self.same(ROMAN.replace("o", "о").replace("a", "а"), ROMAN)      # Cyrillic о а
        self.same(ROMAN.replace("e", "е").replace("k", "κ"), ROMAN)      # Cyrillic е, Greek κ
        self.same("Сash Рaid", "Cash Paid")                              # Cyrillic С Р (upper case)

    def test_arabic_indic_persian_and_other_digits(self):
        self.same("kal ٥٠٠ dene hain", "kal 500 dene hain")         # Arabic-Indic
        self.same("kal ۵۰۰ dene hain", "kal 500 dene hain")         # Persian
        self.same("kal ५०० dene hain", "kal 500 dene hain")         # Devanagari
        self.assertEqual(S.key("٥٠٠"), "500")

    def test_near_key_folds_before_it_masks_placeholders(self):
        # near_key folds FIRST: a zero-width character or full-width braces inside {NAME} must not hide the placeholder
        for odd in ("{NA​ME}", "｛NAME｝"):
            self.assertEqual(S.near_key(f"{odd} ne 500 diye"), S.near_key("{NAME} ne 500 diye"))

    def test_tatweel_and_harakat(self):
        self.same(UR.replace("کل", "کــل"), UR)
        self.same(UR.replace("کل", "کَلّ"), UR)      # fatha, shadda

    def test_presentation_forms(self):
        self.same("ﻛﻴﺎ", "کیا")                      # isolated/medial forms of kaf, yeh, alef

    def test_ascii_text_is_returned_unchanged_by_fold(self):
        for t in (ROMAN, "Cash Paid!!", "{NAME} ne 500 diye", "", "  a\tb  "):
            self.assertIs(S.fold(t), t)

    def test_every_ascii_sentence_of_the_sets_keys_exactly_as_the_shipped_recipe(self):
        n = 0
        for cell in repo_cells():
            if cell.isascii():
                n += 1
                self.assertEqual(S.key(cell), S._BASE_KEY(cell), cell)
        self.assertGreater(n, 30000)

    def test_a_listed_overlap_key_written_before_the_fold_still_names_its_sentence(self):
        # known_overlaps() keys the listed (pre-fold) key again: key(old_key(t)) must equal key(t) for every sentence.
        bad = [c for c in repo_cells() if S.key(S._BASE_KEY(c)) != S.key(c)]
        self.assertEqual(bad, [])

    def test_known_overlaps_keys_a_listed_entry_again(self):
        with tempfile.TemporaryDirectory() as d:
            listed = Path(d) / "overlap.tsv"
            listed.write_text(f"# invented\nheldout.tsv\t{UR_ARABIC}\nowner_set.tsv\t{ROMAN}\n", encoding="utf-8")
            keep, S.OVERLAP = S.OVERLAP, listed
            try:
                got = S.known_overlaps()
            finally:
                S.OVERLAP = keep
        self.assertEqual(got, {("heldout.tsv", S.key(UR)), ("owner_set.tsv", ROMAN)})

    def test_d37_measurement_on_the_273_ascii_money_rows_is_unchanged(self):
        rows = [l.split("\t") for l in (RES / "bank.tsv").read_text(encoding="utf-8").splitlines()
                if l.strip() and not l.startswith("#")]
        money = ("to_get", "to_give", "entry_got", "entry_gave")
        keys = [S.near_key(r[1]) for r in rows if r[0] in money and r[1].isascii()]
        self.assertEqual(len(keys), 273)
        count, pairs, identical = {"char3": 0, "word": 0, "edit": 0}, 0, 0
        for a, b in itertools.combinations(keys, 2):
            pairs += 1
            if a == b:
                identical += 1
                continue
            fired = S.leak_rules(a, b)
            for r in count:
                count[r] += fired[r]
        self.assertEqual((pairs, count, identical), (37128, {"char3": 24, "word": 29, "edit": 50}, 2))


class B_Discovery(unittest.TestCase):
    def setUp(self):
        self._t = tempfile.TemporaryDirectory()
        self.d = Path(self._t.name)

    def tearDown(self):
        self._t.cleanup()

    def put(self, rel, lines, raw=None):
        p = self.d / rel
        p.parent.mkdir(parents=True, exist_ok=True)
        if raw is not None:
            p.write_bytes(raw)
        else:
            p.write_text("".join(l + "\n" for l in lines), encoding="utf-8")
        return p

    def refused(self, fn, *args, secret=None):
        with self.assertRaises(SystemExit) as cm:
            fn(*args)
        if secret:
            self.assertNotIn(secret, str(cm.exception))
        return str(cm.exception)

    def test_upper_case_suffixes_sub_folders_and_csv_are_read(self):
        self.put("a.TSV", ["id\tsentence", "1\tpehli invented line"])
        self.put("b.Txt", ["doosri invented line"])
        self.put("sub/deeper/c.tsv", ["sentence", "teesri invented line"])
        self.put("d.CSV", ["id,sentence", '2,"chauthi, invented line"'])
        self.put("access.log", ["2026-12-01 hash ok"])
        recs = S.sealed_records(self.d)
        self.assertEqual(sorted(r["text"] for r in recs),
                         ["chauthi, invented line", "doosri invented line", "pehli invented line", "teesri invented line"])
        self.assertIn("sub/deeper/c.tsv:2", {r["source"] for r in recs})
        self.assertIn("d.CSV:2", {r["source"] for r in recs})
        lines = L.protected_lines("sealed", str(self.d))
        self.assertEqual(sorted(t for _, _, t, _ in lines), sorted(r["text"] for r in recs))

    def test_an_unknown_file_in_the_folder_is_refused_not_skipped(self):
        self.put("a.tsv", ["pehli invented line"])
        self.put("more.xlsx", [], raw=b"PK\x03\x04 invented")
        for fn, args in ((S.sealed_records, (self.d,)), (L.protected_lines, ("reserve", str(self.d)))):
            msg = self.refused(fn, *args, secret="pehli")
            self.assertIn("more.xlsx", msg)

    def test_a_file_that_is_not_utf8_is_refused(self):
        self.put("a.tsv", [], raw="ghalat invented line\n".encode("utf-16"))
        for fn, args in ((S.sealed_records, (self.d,)), (L.protected_lines, ("generative", str(self.d)))):
            self.assertIn("cannot be read", self.refused(fn, *args, secret="ghalat"))

    def test_an_empty_folder_or_one_with_only_a_log_is_refused(self):
        self.refused(S.sealed_records, self.d)
        self.refused(L.protected_lines, "sealed", str(self.d))
        self.put("access.log", ["2026-12-01 hash ok"])
        self.refused(S.sealed_records, self.d)
        self.refused(L.protected_lines, "sealed", str(self.d))

    def test_an_empty_file_given_to_the_ledger_is_refused(self):
        f = self.put("empty.tsv", ["# only a comment"])
        self.assertIn("no sentence", self.refused(L.protected_lines, "sealed", str(f)))

    def test_a_named_file_of_another_kind_is_refused(self):
        f = self.put("rows.dat", ["invented line"])
        self.refused(L.protected_lines, "sealed", str(f))

    def test_a_csv_without_a_sentence_header_is_refused(self):
        self.put("a.csv", ["pehli invented line, with a comma"])
        self.refused(S.sealed_records, self.d, secret="pehli")
        self.refused(L.protected_lines, "sealed", str(self.d), secret="pehli")

    def test_the_ledger_check_exits_2_on_a_refused_folder(self):
        add = self.put("add/add.tsv", ["\t".join(["ur-Latn", "entry_got", "ek invented claude line yahan", "claude-input",
                                                  "situation=s1;label=human"])])
        prot = self.d / "prot"
        prot.mkdir()
        (prot / "x.ods").write_bytes(b"invented")
        import io
        from contextlib import redirect_stdout
        buf = io.StringIO()
        with redirect_stdout(buf):
            rc = L.check(["--check", "--additions", str(add), "--sealed", str(prot)])
        self.assertEqual(rc, 2, buf.getvalue())


class D_LeakRulePins(unittest.TestCase):
    # Invented words that are not masked (no name, product or number of the test books).
    W5 = "pulao chawal mirch namak dhaniya"
    W5_COPY4 = "namak mirch chawal pulao"        # 4 of the 5 words, reordered: word Jaccard 4/5 = 0.80 exactly
    W4 = "pulao chawal mirch namak"
    W4_COPY3 = "mirch chawal pulao"              # 3 of the 4 words, reordered: word Jaccard 3/4 = 0.75

    def test_word_jaccard_exactly_080_fires_and_075_does_not(self):
        fired = S.leak_rules(S.near_key(self.W5_COPY4), S.near_key(self.W5))
        self.assertEqual(fired, {"char3": False, "word": True, "edit": False})
        hits = S.leak_extra_hits([("c1", self.W5_COPY4, None)], [(self.W5, None, "sealed a.txt:1")])
        self.assertEqual([(h["candidate_id"], h["source_id"], h["rules"]) for h in hits], [("c1", "sealed a.txt:1", ["word"])])
        fired = S.leak_rules(S.near_key(self.W4_COPY3), S.near_key(self.W4))
        self.assertEqual(fired, {"char3": False, "word": False, "edit": False})
        self.assertEqual(S.leak_extra_hits([("c2", self.W4_COPY3, None)], [(self.W4, None, "sealed a.txt:2")]), [])

    def test_one_candidate_hitting_two_protected_rows_reports_both(self):
        prot = [(self.W5, None, "sealed a.txt:1"), ("unrelated invented words about rain", None, "sealed a.txt:2"),
                ("dhaniya pulao chawal mirch namak", None, "reserve r.txt:7")]
        hits = S.leak_extra_hits([("c1", self.W5_COPY4, None)], prot)
        self.assertEqual(sorted(h["source_id"] for h in hits), ["reserve r.txt:7", "sealed a.txt:1"])
        self.assertTrue(all(h["action"] == "report" for h in hits))

    def test_owner_and_review_rows_never_carry_a_comparable_label(self):
        problems = []
        recs = S.records(S.Engine(), problems)
        owner_review = [r for r in recs if r["split"] in ("owner", "review")]
        self.assertGreater(len(owner_review), 1000)
        self.assertTrue(all(S.comparable_label(r) is None for r in owner_review))
        self.assertTrue(all(S.comparable_label(r) == r["meaning"] for r in recs if r["split"] == "heldout"))
        for split in ("sealed", "reserve", "generative"):
            self.assertIsNone(S.comparable_label({"split": split, "text": "x", "meaning": "7"}))
        # a leak-only style call: candidate label "7" against an owner row whose readings include "7" is a REPORT, never a drop
        owner = {"split": "owner", "text": self.W5, "accepted": ["7"], "ask": "7", "meaning": "7", "source": "owner_set.tsv:3"}
        hits = S.leak_extra_hits([("c1", self.W5_COPY4, "7")], [(owner["text"], S.comparable_label(owner), owner["source"])])
        self.assertEqual([h["action"] for h in hits], ["report"])
        held = {"split": "heldout", "text": self.W5, "meaning": "7", "source": "heldout.tsv:9"}
        hits = S.leak_extra_hits([("c1", self.W5_COPY4, "7")], [(held["text"], S.comparable_label(held), held["source"])])
        self.assertEqual([h["action"] for h in hits], ["drop"])


if __name__ == "__main__":
    unittest.main()
