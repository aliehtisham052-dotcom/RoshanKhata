"""Tests of make_exam_from_lines.py, with invented sentences only (names Kamran/Hina, amounts 500/750; no real data)."""
import sys
import tempfile
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import make_exam_from_lines as M
import validate_exam_cases as V

FAM, LET = M.read_families()
NAMES = M.DEFAULT_NAMES


def run(lines, writer="OWNER", how="TYPED", ask=None):
    return M.convert(lines, writer, how, FAM, LET, NAMES, ask)


class ConvertTests(unittest.TestCase):
    def test_every_card_code_has_a_known_meaning(self):
        known = V.labels()
        for code, f in FAM.items():
            self.assertIn(f["meaning"], known, code)
        self.assertEqual({c[:3] for c in FAM}, {f"F{n:02d}" for n in range(1, 41)})

    def test_entry_card_gets_party_amount_and_side(self):
        rows, problems, _ = run(["F29 | Kamran ko 500 diye likh lo"])
        self.assertEqual(problems, [])
        r = rows[0]
        self.assertEqual((r["expected_meaning"], r["risk"], r["script"]), ("entry_gave", "HIGH", "roman"))
        self.assertEqual(r["expected_slots"], "party:Kamran;amount:500;side:OUT")
        rows, _, _ = run(["F30 | Hina ne paanch sau diye"])
        self.assertEqual(rows[0]["expected_slots"], "party:Hina;amount:500;side:IN")

    def test_script_is_read_from_the_letters(self):
        rows, _, _ = run(["F11 | aaj kitna bika", "F11 | آج کتنی سیل ہوئی", "F11 | आज कितनी बिक्री हुई"])
        self.assertEqual([r["script"] for r in rows], ["roman", "urdu", "deva"])
        self.assertEqual([r["native_status"] for r in rows], ["-", "PENDING", "PENDING"])

    def test_a_card_with_several_meanings_needs_a_letter(self):
        rows, problems, _ = run(["F16 | sab se zyada udhaar kis par hai", "F16b | sab se kam kis ka hai"])
        self.assertEqual([r["expected_meaning"] for r in rows], ["who_owes_least"])
        self.assertEqual(len(problems), 1)
        self.assertIn("several meanings", problems[0][1])

    def test_ask_resolves_a_missing_letter(self):
        rows, problems, _ = run(["F16 | kis par sab se zyada baqaya hai"], ask=lambda n, code, opts: "a")
        self.assertEqual(problems, [])
        self.assertEqual(rows[0]["expected_meaning"], "who_owes_most")

    def test_bad_lines_are_listed_by_number_without_the_sentence(self):
        rows, problems, _ = run(["no bar here", "F99 | kuch", "F02 | ", "# comment", "", "F02 | tum kaun ho"])
        self.assertEqual([n for n, _ in problems], [1, 2, 3])
        self.assertEqual(len(rows), 1)
        for _, why in problems:
            self.assertNotIn("kuch", why)

    def test_duplicates_are_dropped_and_counted(self):
        rows, _, stats = run(["F09 | aaj kya tareekh hai", "F09 | aaj kya tareekh hai"])
        self.assertEqual(len(rows), 1)
        self.assertEqual(stats["duplicate_dropped"], 1)

    def test_two_numbers_or_two_names_leave_the_slot_out(self):
        rows, _, stats = run(["F29 | Kamran ko 500 aur Hina ko 750 diye"])
        self.assertEqual(rows[0]["expected_slots"], "side:OUT")
        self.assertEqual(stats["no_party_slot"], 1)
        self.assertEqual(stats["no_amount_slot"], 1)

    def test_owner_rows_pass_the_validator_and_ai_rows_are_development_only(self):
        lines = ["F23 | Kamran ka kitna baqaya hai", "F29 | Kamran ko 500 diye", "F16a | sab se zyada kis par hai"]
        for writer, suite in (("OWNER", "OWNER160"), ("AI", "AIGEN")):
            rows, problems, _ = run(lines, writer)
            self.assertEqual(problems, [])
            self.assertEqual({r["suite"] for r in rows}, {suite})
            if writer == "AI":
                self.assertEqual({r["split"] for r in rows}, {"DEV"})
            with tempfile.TemporaryDirectory() as d:
                p = Path(d, "x.tsv")
                M.write_tsv(rows, p)
                self.assertEqual(V.check(V.read(p)), [], writer)

    def test_digit_amount_wins_over_the_urdu_word_do_and_urdu_names_are_known(self):
        rows, _, _ = run(["F29 | Kamran ko 500 rupay diye thay woh entry laga do"])
        self.assertEqual(rows[0]["expected_slots"], "party:Kamran;amount:500;side:OUT")
        rows, _, _ = run(["F30 | बिलाल ने 750 रुपये दिए अभी एंट्री कर दो", "F30 | حنا نے مجھے 1000 روپے واپس کیے ہیں"])
        self.assertEqual(rows[0]["expected_slots"], "party:बिलाल;amount:750;side:IN")
        self.assertEqual(rows[1]["expected_slots"], "party:حنا;amount:1000;side:IN")

    def test_a_lone_do_after_an_amount_in_words_is_the_verb(self):
        rows, _, _ = run(["F30 | Adeel se paanch sau rupay mile hain khate mein laga do"])
        self.assertEqual(rows[0]["expected_slots"], "party:Adeel;amount:500;side:IN")
        rows, _, _ = run(["F29 | Adeel ko do hazar rupay diye"])
        self.assertEqual(rows[0]["expected_slots"], "party:Adeel;amount:2000;side:OUT")

    def test_main_writes_the_file_and_prints_no_sentence(self):
        import contextlib
        import io
        with tempfile.TemporaryDirectory() as d:
            src, out = Path(d, "in.txt"), Path(d, "out.tsv")
            src.write_text("F23 | Kamran ka hisaab batao\nbad line\n", encoding="utf-8")
            buf = io.StringIO()
            with contextlib.redirect_stdout(buf):
                code = M.main([str(src), "--writer", "OWNER", "--input", "VOICE", "--out", str(out)])
            self.assertEqual(code, 1)
            self.assertNotIn("hisaab", buf.getvalue())
            self.assertIn("line 2", buf.getvalue())
            self.assertEqual(len(out.read_text(encoding="utf-8").splitlines()), 2)


if __name__ == "__main__":
    unittest.main()
