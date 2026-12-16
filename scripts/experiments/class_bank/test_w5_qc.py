#!/usr/bin/env python3
"""Tests of w5_qc.py (the W5 pool QC). Every sentence here is invented for the test; none is a row of a measured set.
Run: python3 -I scripts/experiments/class_bank/test_w5_qc.py"""
import importlib.util
import tempfile
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent
_spec = importlib.util.spec_from_file_location("w5_qc", HERE / "w5_qc.py")
q = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(q)
LABELS = q.bank_labels()
TAG = {"G1": "W5;g=G1;reg=plain;form=q", "G2": "W5;g=G2;reg=plain;form=q", "G3": "W5;g=G3;reg=plain;form=q"}


def row(lang, label, text, tags=None, n=1, file="t.tsv"):
    r = q.Row(file, n, [lang, label, text, "synthetic", tags or TAG[q.GROUP_OF[lang]]])
    return r


class Targets(unittest.TestCase):
    def test_totals(self):
        t = q.targets(LABELS)
        self.assertEqual(len(LABELS), 65)
        self.assertEqual(sum(t.values()), 13000)
        for lang, total in q.LANG_TOTAL.items():
            self.assertEqual(sum(v for (l, _), v in t.items() if l == lang), total)
        self.assertTrue(all(v >= 8 for v in t.values()))
        self.assertGreater(t[("ar", "profit")], t[("ar", "maker")])
        self.assertGreater(t[("ar", "maker")], t[("ar", "hello")])

    def test_file_is_the_rule(self):
        self.assertEqual(q.TARGETS.read_text(encoding="utf-8"), q.targets_text(LABELS))

    def test_tiers_are_labels(self):
        self.assertTrue(q.TIER_A <= set(LABELS) and q.TIER_C <= set(LABELS) and not (q.TIER_A & q.TIER_C))
        self.assertAlmostEqual(sum(q.REGISTERS.values()), 1.0)


class Script(unittest.TestCase):
    def test_letters(self):
        self.assertIsNone(q.script_problem("ar", "كم منتج في المخزن الآن"))
        self.assertIn("never use", q.script_problem("ar", "کم منتج في المخزن"))       # Persian kaf in Arabic
        self.assertIn("never use", q.script_problem("fa", "كم كالا داریم"))           # Arabic kaf in Persian
        self.assertIn("never use", q.script_problem("sd", "اڄ ڪیترو وڪرو ٿيو"))        # Persian yeh in Sindhi
        self.assertIsNone(q.script_problem("sd", "اڄ ڪيترو وڪرو ٿيو"))
        self.assertIn("never use", q.script_problem("ur", "آج ڪتنا بیچا"))            # Sindhi kaf in Urdu
        self.assertIsNone(q.script_problem("ur", "آج کی sale کتنی ہوئی"))            # code-mixed, Urdu letters in the majority
        self.assertIn("half", q.script_problem("hi", "aaj ki total sale कितनी"))
        self.assertIn("another script", q.script_problem("en", "how much sale آج"))
        self.assertIn("another script", q.script_problem("bn", "আজ কত বিক্রি हुई"))
        self.assertEqual(q.script_problem("en", "{NAME} 500"), "no letter")

    def test_latin_language(self):
        self.assertIsNone(q.latin_language_problem("ur-Latn", "aaj ka total sale kitna hai"))
        self.assertIn("reads as en", q.latin_language_problem("ur-Latn", "what was my total sale for today"))
        self.assertIn("reads as id", q.latin_language_problem("en", "berapa penjualan hari ini"))
        self.assertIsNone(q.latin_language_problem("hi", "anything"))

    def test_training_rows_mostly_pass(self):
        # the three Latin languages' training rows (shared/hudhud/more: bank rows only) are refused by the language rule < 2 %
        for lang in ("en", "ur-Latn", "id"):
            rows = [l.split("\t", 1)[1] for l in (q.ROOT / f"shared/hudhud/more/{lang}.tsv").read_text(encoding="utf-8").splitlines()
                    if "\t" in l]
            bad = sum(1 for t in rows if q.latin_language_problem(lang, t))
            self.assertLess(bad / len(rows), 0.02, lang)
            bad = sum(1 for t in rows if q.script_problem(lang, t))
            self.assertEqual(bad, 0, lang)


class Privacy(unittest.TestCase):
    def test_brand_and_names(self):
        for lang, text in (("en", "hey hood hood what is the sale"), ("ur-Latn", "roshan khata mein sale"),
                           ("ur", "ہدہد آج کی سیل"), ("hi", "हुदहुद आज की बिक्री"), ("bn", "হুদহুদ আজ বিক্রি"), ("ar", "هدهد كم البيع")):
            self.assertIn("name", q.privacy_problem(lang, text), text)
        self.assertIn("first name", q.privacy_problem("ur-Latn", "bilal ka number do"))
        self.assertIn("first name", q.privacy_problem("ar", "رقم أحمد"))
        self.assertIsNone(q.privacy_problem("ar", "كم علي من دين"))                    # "on me", not the name
        self.assertIsNone(q.privacy_problem("ur-Latn", "{NAME} ka number do"))

    def test_phone_braces_digits(self):
        self.assertIsNotNone(q.privacy_problem("en", "call " + " ".join(["0345", "9876543"]) + " now"))   # built at run time: the repo check refuses a literal one
        self.assertIsNotNone(q.privacy_problem("en", "{CUSTOMER} paid 500"))
        self.assertIsNotNone(q.privacy_problem("en", "sale was 123456789012"))
        self.assertIsNone(q.privacy_problem("en", "{NAME} paid 25000"))
        self.assertIsNotNone(q.privacy_problem("en", "how much did Jamal pay"))      # a capital word: the cycle's own rule


class Tags(unittest.TestCase):
    def test_tags(self):
        ok = "W5;g=G2;reg=voice;form=c;hn=HN-03"
        self.assertIsNone(q.tags_problem("en", "goods_stock", "synthetic", ok, LABELS))
        self.assertIn("g=", q.tags_problem("ar", "goods_stock", "synthetic", ok, LABELS))
        self.assertIn("label", q.tags_problem("en", "no_such", "synthetic", ok, LABELS))
        self.assertIn("synthetic", q.tags_problem("en", "goods_stock", "claude-input", ok, LABELS))
        self.assertIn("reg=", q.tags_problem("en", "goods_stock", "synthetic", "W5;g=G2;reg=happy;form=c", LABELS))
        self.assertIn("hn=", q.tags_problem("en", "goods_stock", "synthetic", "W5;g=G2;reg=plain;form=c;hn=HN-99", LABELS))
        self.assertIn("label=", q.tags_problem("en", "goods_stock", "synthetic", ok + ";label=owner", LABELS))
        self.assertIn("W5", q.tags_problem("en", "goods_stock", "synthetic", "g=G2;reg=plain;form=c", LABELS))


class Pool(unittest.TestCase):
    def test_duplicates_and_near(self):
        bank_label, bank_text = q.BANK.read_text(encoding="utf-8").splitlines()[0].split("\t", 1)
        other = next(l for l in LABELS if l != bank_label)
        known = [(bank_text, bank_label, "bank.tsv:1")]
        glosses = [("which customer owes me the heaviest sum of money right now", "who_owes_most", "glosses:1")]
        rows = [row("en", bank_label, bank_text, n=1),
                row("en", other, bank_text.upper() if bank_text.isascii() else bank_text, n=2),
                row("en", "who_owes_most", "which customer owes me the heaviest sum of money right now please", n=3),
                row("ur-Latn", "drawer", "bhai zara batao galle mein is waqt kitni naqdi rakhi hui hai", n=4),
                row("ur-Latn", "drawer", "bhai zara batao galle mein is waqt kitni naqdi rakhi hui hai", n=5),
                row("ur-Latn", "collected", "bhai zara batao galle mein is waqt kitni naqdi aayi hui hai", n=6),
                row("en", "count_products", "how many separate products sit in my list", n=7)]
        q.check_rows(rows, LABELS, known, glosses)
        st = {r.line: r.status for r in rows}
        self.assertEqual(st[1], "REFUSE")
        self.assertEqual(st[2], "REFUSE")
        self.assertEqual(st[3], "REFUSE")
        self.assertEqual(st[4], "ACCEPT")
        self.assertEqual(st[5], "REFUSE")
        self.assertEqual(st[6], "REVIEW")
        self.assertEqual(st[7], "ACCEPT")
        self.assertIn("label conflict", rows[1].reasons[0])

    def test_designed_pair_is_not_review(self):
        a = row("ur-Latn", "goods_stock", "{ITEM} ke kitne kartan abhi bache hue hain", "W5;g=G1;reg=plain;form=q;hn=HN-03", n=1)
        b = row("ur-Latn", "to_get", "logon ke kitne paise abhi bache hue hain", "W5;g=G1;reg=plain;form=q;hn=HN-03", n=2)
        q.check_rows([a, b], LABELS, [], [])
        self.assertEqual(b.status, "ACCEPT")

    def test_gate_and_rules(self):
        rows = [row("en", "count_products", "how many separate products sit in my list", n=i) for i in (1, 2, 3)]
        by_line = {1: rows[0], 2: rows[1], 3: rows[2]}
        text = ("leak-only: 3 sentences\nadditions:1: LEAKAGE: near-duplicate (0.85) of heldout x (id and file:line only: not shown)\n"
                "additions:2: word rule hit on review_d.tsv:1 (D37): REPORT: another label, a person decides (not a refusal)\n")
        self.assertEqual(q.apply_gate_output(text, by_line), 2)
        self.assertEqual([r.status for r in rows], ["REFUSE", "REVIEW", "ACCEPT"])
        with tempfile.TemporaryDirectory() as d:
            checked, rules = Path(d) / "c.tsv", Path(d) / "r.tsv"
            checked.write_text("x\n", encoding="utf-8")
            rules.write_text(f"# sha256 {q.sha(checked)}\n3\tlow_stock\tFIRM\n", encoding="utf-8")
            self.assertEqual(q.apply_rules(rules, checked, by_line), 1)
            self.assertEqual(rows[2].status, "REVIEW")
            rules.write_text("# sha256 0000\n3\tlow_stock\tFIRM\n", encoding="utf-8")
            with self.assertRaises(SystemExit):
                q.apply_rules(rules, checked, by_line)


class Cells(unittest.TestCase):
    def test_verdict_rule(self):
        rows = [row("bn", "profit", f"এই মাসে লাভ কত হল {i}", n=i) for i in range(1, 41)]
        for r in rows:
            r.kv = q.parse_tags(r.tags)
        tgt = {("bn", "profit"): 40}
        v = {rows[0].ref: "WRONG"}
        self.assertEqual(q.cells(rows, tgt, v)[("bn", "profit")]["status"], "ESCALATE")
        v = {r.ref: "OK" for r in rows} | {rows[0].ref: "WRONG"}            # 1 of 40 = 2.5 %: the row goes, the cell passes
        c = q.cells(rows, tgt, v)
        self.assertEqual(c[("bn", "profit")]["status"], "PASS")
        self.assertEqual(len(q.accepted_rows(rows, c, v)), 39)
        v[rows[1].ref] = "WRONG"                                            # 2 of 40 = 5 %: the cell is rejected
        c = q.cells(rows, tgt, v)
        self.assertEqual(c[("bn", "profit")]["status"], "REJECT")
        self.assertEqual(q.accepted_rows(rows, c, v), [])

    def test_sample(self):
        rows = [row("hi", "profit", f"इस महीने मुनाफा कितना {i}", n=i) for i in range(1, 101)]
        rows += [row("hi", "entry_gave", f"{{NAME}} को {i} उधार दिए", n=100 + i) for i in range(1, 4)]
        rows[0].status = "REVIEW"
        pick = q.sample(rows)
        whys = [w for _, w in pick.values()]
        self.assertEqual(sum(1 for w in whys if w.startswith("review")), 1)
        self.assertEqual(sum(1 for w in whys if w.startswith("money")), 3)
        self.assertGreaterEqual(sum(1 for w in whys if w == "sample"), 5)


if __name__ == "__main__":
    unittest.main(verbosity=1)
