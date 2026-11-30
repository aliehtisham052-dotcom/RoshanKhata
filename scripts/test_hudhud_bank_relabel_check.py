#!/usr/bin/env python3
"""Tests of hudhud_bank_relabel_check.py on tiny invented rows in a temp dir (1 Dec 2026):  python3 -I scripts/test_hudhud_bank_relabel_check.py"""
import contextlib
import hashlib
import importlib.util
import io
import tempfile
import unittest
from pathlib import Path

spec = importlib.util.spec_from_file_location("r", Path(__file__).resolve().parent / "hudhud_bank_relabel_check.py")
r = importlib.util.module_from_spec(spec)
spec.loader.exec_module(r)

# invented rows (names and wording are made up for the test; none comes from the real bank)
UR = [
    ("entry_gave", "{NAME} ko 700 diye"),
    ("entry_gave", "{NAME} ne 900 ka maal udhaar liya"),
    ("entry_gave", "{NAME} ke khate mein 300 udhaar likh do"),
    ("entry_got", "{NAME} ne 400 diye"),
    ("entry_got", "{NAME} se 650 wasool hue"),
    ("entry_got", "{NAME} ne 2000 jama karwa diye"),
    ("to_get", "mujhe kitne paise lene hain"),
    ("to_get", "logon ne kitna dena hai mujhe"),
    ("to_give", "mujhe kitne paise dene hain"),
    ("to_give", "suppliers ko kitna dena baqi hai"),
]
EN = [
    ("entry_gave", "I gave {NAME} 800"),
    ("entry_gave", "{NAME} took 450 on credit"),
    ("entry_got", "{NAME} paid 300"),
    ("entry_got", "received 900 from {NAME}"),
    ("entry_got", "{NAME} gave me 120"),
    ("to_get", "how much do customers owe me"),
    ("to_give", "how much do I owe suppliers"),
    ("to_give", "total payable"),
]


PROBE_AGREE, PROBE_DISAGREE, PROBE_ABSTAIN = 15, 1, 12
# Paraphrase probe: invented sentences, written AFTER the rules and labelled by Claude (so not human truth either). It measures how far
# the rules reach past the bank's own wording; the counts are the ones docs/bank-relabel-check-01dec2026.md quotes.
PROBES = [
    ("ur-Latn", "entry_gave", "{NAME} ko 500 wapas kiye"), ("ur-Latn", "entry_got", "{NAME} ne 500 udhaar wapas kiya"),
    ("ur-Latn", "entry_got", "{NAME} se 500 udhaar wapas mila"), ("ur-Latn", "entry_gave", "{NAME} ko 500 bhej diye"),
    ("ur-Latn", "entry_got", "{NAME} ne 500 bhej diye"), ("ur-Latn", "entry_gave", "{NAME} ko 500 de diye"),
    ("ur-Latn", "entry_gave", "{NAME} ne 500 ka maal liya"), ("ur-Latn", "entry_got", "{NAME} ne 500 ada kar diye"),
    ("ur-Latn", "to_get", "{NAME} se kitne lene hain"), ("ur-Latn", "to_give", "mujhe {NAME} ko kitne dene hain"),
    ("ur-Latn", "to_get", "mere kitne paise baqi hain logon mein"), ("ur-Latn", "to_give", "kitna udhaar chukana hai"),
    ("ur-Latn", "to_give", "company ka kitna hisaab baqi hai"), ("ur-Latn", "to_get", "kis se kitne wasool karne hain"),
    ("en", "entry_got", "{NAME} cleared his dues of 500"), ("en", "entry_gave", "gave 500 to {NAME}"),
    ("en", "entry_got", "{NAME} sent 500 online"), ("en", "entry_gave", "{NAME} took 500 from me"),
    ("en", "entry_got", "I took 500 from {NAME}"), ("en", "entry_gave", "paid 500 to {NAME}"),
    ("en", "entry_gave", "{NAME} paid nothing, I gave 500"), ("en", "entry_got", "{NAME} will pay 500 tomorrow"),
    ("en", "to_get", "how much is pending from buyers"), ("en", "to_give", "how much is pending to sellers"),
    ("en", "to_get", "who has to pay me and how much"), ("en", "to_give", "what is the shop supposed to pay out"),
    ("en", "to_give", "amount due to vendors"), ("en", "to_get", "amount due from clients"),
]


def tsv(rows):
    return "\n".join(f"{a}\t{b}" for a, b in rows) + "\n"


class Predict(unittest.TestCase):
    def test_roman_urdu_rows_of_each_meaning(self):
        for label, text in UR:
            self.assertEqual(r.predict("ur-Latn", text)[0], label, text)

    def test_english_rows_of_each_meaning(self):
        for label, text in EN:
            self.assertEqual(r.predict("en", text)[0], label, text)

    def test_ne_marks_the_doer(self):
        # the same words, the doer swapped, the direction swaps (annotation guide section 2)
        self.assertEqual(r.predict("ur-Latn", "{NAME} ko 500 diye")[0], "entry_gave")
        self.assertEqual(r.predict("ur-Latn", "{NAME} ne 500 diye")[0], "entry_got")
        self.assertEqual(r.predict("en", "{NAME} gave me 500")[0], "entry_got")
        self.assertEqual(r.predict("en", "I gave {NAME} 500")[0], "entry_gave")

    def test_no_rule_no_prediction(self):
        self.assertIsNone(r.predict("en", "total udhaar in the market please")[0])
        self.assertIsNone(r.predict("ur-Latn", "hello kaise ho")[0])

    def test_a_figure_ask_with_a_name_and_a_number_is_read_as_an_entry(self):
        self.assertEqual(r.predict("en", "how much does {NAME} owe me 500")[3], "entry")

    def test_verdict(self):
        self.assertEqual(r.verdict("to_get", "to_get"), r.AGREE)
        self.assertEqual(r.verdict("to_get", "to_give"), r.DISAGREE)
        self.assertEqual(r.verdict("to_get", None), r.ABSTAIN)

    def test_status_cue_flags_a_not_done_entry(self):
        self.assertIn("negated", r.status_cues("en", "{NAME} did not pay 500"))
        self.assertIn("future", r.status_cues("ur-Latn", "{NAME} kal 500 dega"))
        self.assertEqual(r.status_cues("ur-Latn", "{NAME} ko 500 likh do"), [])  # "do" is the imperative in Roman Urdu


class Probe(unittest.TestCase):
    def test_paraphrase_probe_counts(self):
        from collections import Counter
        c = Counter(r.verdict(label, r.predict(lang, text)[0]) for lang, label, text in PROBES)
        print("paraphrase probe", len(PROBES), dict(c))
        self.assertEqual(sum(c.values()), 28)
        self.assertEqual((c[r.AGREE], c[r.DISAGREE], c[r.ABSTAIN]), (PROBE_AGREE, PROBE_DISAGREE, PROBE_ABSTAIN))

    def test_pay_me_is_the_other_party_paying(self):
        self.assertEqual(r.predict("en", "who has to pay me")[0], "to_get")
        self.assertEqual(r.predict("en", "who do I have to pay")[0], "to_give")


class EndToEnd(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.dir = Path(self.tmp.name)
        self.src = self.dir / "src"
        (self.src / "more").mkdir(parents=True)
        (self.src / "ur-Latn.tsv").write_text(tsv(UR), encoding="utf-8")
        (self.src / "en.tsv").write_text(tsv(EN), encoding="utf-8")
        (self.src / "hi.tsv").write_text(tsv([("entry_gave", "{NAME} \u0915\u094b 500 \u0926\u093f\u090f")]), encoding="utf-8")
        # a wrong label on purpose (gave said as got), one nobody can read, one row of another language, one other meaning
        self.bank_rows = UR + EN + [
            ("entry_got", "{NAME} ko 111 diye"),          # DISAGREE (the rule reads gave)
            ("to_get", "kuch bhi nahi"),                  # ABSTAIN
            ("entry_gave", "{NAME} \u0915\u094b 500 \u0926\u093f\u090f"),          # Hindi: not checked
            ("collected", "aaj kitna wasool hua"),        # other meaning: not checked
        ]
        (self.src / "ur-Latn.tsv").write_text(tsv(UR + [("entry_got", "{NAME} ko 111 diye"), ("to_get", "kuch bhi nahi")]), encoding="utf-8")
        (self.src / "ur.tsv").write_text(tsv([("collected", "aaj kitna wasool hua")]), encoding="utf-8")
        self.bank = self.dir / "bank.tsv"
        self.bank.write_text(tsv(self.bank_rows), encoding="utf-8")

    def tearDown(self):
        self.tmp.cleanup()

    def test_counts_and_the_out_file(self):
        results, other = r.check(self.bank, self.src)
        c = {v: sum(1 for x in results if x["verdict"] == v) for v in (r.AGREE, r.DISAGREE, r.ABSTAIN)}
        self.assertEqual(len(results), len(UR) + len(EN) + 2)
        self.assertEqual(c[r.DISAGREE], 1)
        self.assertEqual(c[r.ABSTAIN], 1)
        self.assertEqual(c[r.AGREE], len(UR) + len(EN))
        self.assertEqual(sum(other.values()), 1)  # the Hindi row
        out = self.dir / "out.tsv"
        n = r.write_out(results, out)
        self.assertEqual(n, 2)
        lines = out.read_text(encoding="utf-8").splitlines()
        self.assertEqual(len(lines), 3)
        self.assertEqual({ln.split("\t")[0] for ln in lines[1:]}, {"DISAGREE", "ABSTAIN"})

    def test_main_never_changes_the_bank_and_writes_only_out(self):
        before = hashlib.sha256(self.bank.read_bytes()).hexdigest()
        out = self.dir / "o.tsv"
        buf = io.StringIO()
        with contextlib.redirect_stdout(buf):
            rc = r.main(["--bank", str(self.bank), "--src", str(self.src), "--out", str(out)])
        self.assertEqual(rc, 0)
        self.assertEqual(hashlib.sha256(self.bank.read_bytes()).hexdigest(), before)
        self.assertIn("TOTAL rows", buf.getvalue())
        self.assertTrue(out.exists())

    def test_without_out_nothing_is_written(self):
        with contextlib.redirect_stdout(io.StringIO()):
            r.main(["--bank", str(self.bank), "--src", str(self.src)])
        self.assertEqual(sorted(p.name for p in self.dir.iterdir()), ["bank.tsv", "src"])

    def test_three_column_file_carries_its_language(self):
        held = self.dir / "held.tsv"
        held.write_text("en\tentry_got\t{NAME} paid 5\nur-Latn\tto_give\tmujhe kitna dena hai\nhi\tto_get\tx\n", encoding="utf-8")
        results, other = r.check(held, self.src)
        self.assertEqual([x["verdict"] for x in results], [r.AGREE, r.AGREE])

    def test_flipped_labels_are_all_caught(self):
        results, _ = r.check(self.bank, self.src)
        agree_rows = [x for x in results if x["verdict"] == r.AGREE]
        fl = r.flipped(agree_rows)
        self.assertEqual(fl[r.DISAGREE], len(agree_rows))
        self.assertEqual(fl[r.AGREE], 0)

    def test_missing_bank_is_an_error_code(self):
        with contextlib.redirect_stderr(io.StringIO()):
            self.assertEqual(r.main(["--bank", str(self.dir / "nope.tsv"), "--src", str(self.src)]), 2)


if __name__ == "__main__":
    unittest.main()
