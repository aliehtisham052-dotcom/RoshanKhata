#!/usr/bin/env python3
"""Tests for scripts/hudhud_manner_lint.py: each rule has one passing and one failing invented reply, plus the ratchet and the report.

    python3 -I scripts/test_hudhud_manner_lint.py
"""
import os
import pathlib
import sys
import tempfile
import unittest

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import hudhud_manner_lint as L  # noqa: E402

CTX = {"restate": {"Parties", "Person", "Count"}, "miss_text": "Maaf kijiye, ye nahi mila.", "miss_key": "hudhud_unknown"}


def golden(kind="Person", lines=(), figure=None, money=False, chips=0, open_=False, took=False, names=(), refusal=None,
           speech=(), head=None, choice=False):
    texts = [(i + 2, t) for i, t in enumerate(lines)]
    return L.Reply("golden", "g/owner/X.txt", 1, kind, "en", texts, chips=chips, open_=open_, figure=figure, money=money,
                   took=took, names=names, head=head or kind + "(x)", refusal=refusal, speech=[(9, s) for s in speech], choice=choice)


def string(key, text, lang="ur-Latn"):
    return L.Reply("string", "res/strings.xml", 5, "string", lang, [(5, text)], key=key)


def verdict(rule_id, reply, ctx=CTX):
    rule = next(r for r in L.RULES if r.id == rule_id)
    out = rule.check(reply, ctx)
    return "skip" if out == "skip" else ("fail" if out else "pass")


class RuleTests(unittest.TestCase):
    def pf(self, rid, good, bad):
        self.assertEqual(verdict(rid, good), "pass", rid + " good reply should pass")
        self.assertEqual(verdict(rid, bad), "fail", rid + " bad reply should fail")

    def test_s1_1_restate_table_covers_the_ask(self):
        self.pf("S1.1", golden("Parties", ["Kamran owes Rs 500"], figure="Rs 500", money=True, names=["Kamran"]),
                golden("Rank", ["Top: Kamran"], figure="Rs 900", money=True, names=["Kamran"]))

    def test_s1_2_restate_template_opens_with_aap(self):
        self.pf("S1.2", string("hudhud_restate_balance", "Aap %1$s ke baqaye ka pooch rahe hain."),
                string("hudhud_restate_balance", "Baqaya %1$s ka."))

    def test_s2_1_answer_first(self):
        self.pf("S2.1", golden("Count", ["Rs 500 hai"]), golden("Count", ["Remember to check your khata. Rs 500 hai"]))

    def test_s3_1_line_budget(self):
        # One line over stays on the card (no "Details" for a single line); two over must be folded.
        self.pf("S3.1", golden("Count", ["a", "b", "c", "d"]), golden("Count", ["a", "b", "c", "d", "e"]))

    def test_s3_2_character_budget(self):
        self.pf("S3.2", golden("Count", ["short"]), golden("Count", ["x" * 210]))

    def test_s3_3_roman_urdu_string_budget(self):
        self.pf("S3.3", string("hudhud_a", "Chhota jawab."), string("hudhud_a", "x" * 300))

    def test_s3_4_social_one_line(self):
        self.pf("S3.4", golden("Salaam", ["Wa alaikum assalam!"]), golden("Salaam", ["Wa alaikum assalam!", "Aur batayein " + "y" * 120]))

    def test_s4_1_at_most_three_chips(self):
        self.pf("S4.1", golden("Count", ["a"], chips=3), golden("Count", ["a"], chips=4))

    def test_s4_2_no_open_plea(self):
        self.pf("S4.2", string("hudhud_a", "Kaun sa gahak? Neeche chunein."), string("hudhud_a", "Kya aap bata sakte hain kaun sa?"))

    def test_s15_1_guessed_reading_has_correction_chip(self):
        self.pf("S15.1", golden("Guessed", ["Samjha"], took=True, chips=1), golden("Guessed", ["Samjha"], took=True, chips=0))

    def test_s5_1_forecast_carries_andaza(self):
        self.pf("S5.1", string("hudhud_a", "Andaza hai ke ye 10 din chalega."), string("hudhud_a", "Ye 10 din chalega."))
        flat = golden("Goods", ["In stock: 47 bag"], figure="40 days", head="Goods(ids=[1], facet=COVER, window=null)")
        hedged = golden("Goods", ["Andaza: about 40 days"], figure="40 days", head="Goods(ids=[1], facet=COVER, window=null)")
        self.assertEqual(verdict("S5.1", flat), "fail")
        self.assertEqual(verdict("S5.1", hedged), "pass")

    def test_s5_2_verified_figure_has_no_hedge(self):
        self.pf("S5.2", golden("Count", ["Kamran: Rs 500"], figure="Rs 500", money=True),
                golden("Count", ["Kamran: shayad Rs 500"], figure="Rs 500", money=True))

    def test_s6_1_refusal_offers_an_alternative(self):
        self.pf("S6.1", golden("OffTopic", ["I'm sorry, no."], refusal=True, chips=1), golden("OffTopic", ["I'm sorry, no."], refusal=True))

    def test_s6_2_refusal_string_points_on(self):
        a = string("hudhud_off_topic", "Maaf kijiye, ye nahi bata sakta. Neeche chunein.")
        b = string("hudhud_off_topic", "Maaf kijiye, ye nahi bata sakta.")
        a.refusal = b.refusal = True
        self.pf("S6.2", a, b)

    def test_s6_3_no_vague_welcome(self):
        self.pf("S6.3", string("hudhud_a", "Poochein: Kamran ka baqaya?"), string("hudhud_a", "Kuch bhi poochein."))

    def test_s14_1_refusal_never_has_a_figure(self):
        self.pf("S14.1", golden("OffTopic", ["Sorry."], refusal=True), golden("OffTopic", ["Sorry."], refusal=True, figure="Rs 5", money=True))

    def test_s14_2_refusal_string_has_no_digit(self):
        a = string("hudhud_off_topic", "Ye nahi bata sakta.")
        b = string("hudhud_off_topic", "Ye nahi bata sakta, 500 hai.")
        a.refusal = b.refusal = True
        self.pf("S14.2", a, b)

    def test_s8_1_one_apology_per_reply(self):
        self.pf("S8.1", string("hudhud_a", "Maaf kijiye, ye nahi mila."), string("hudhud_a", "Maaf kijiye, ye nahi mila. Maazrat."))

    def test_s8_2_no_apology_twice_in_a_row(self):
        self.pf("S8.2", string("hudhud_reply_sorry", "Ji."), string("hudhud_reply_sorry", "Maazrat."))

    def test_s8_3_blame_words_banned(self):
        self.pf("S8.3", string("hudhud_a", "Ye samajh nahi aaya."), string("hudhud_a", "Aap ne galat likha."))

    def test_s11_1_jargon(self):
        self.pf("S11.1", string("hudhud_a", "Aap ka hisaab theek hai."), string("hudhud_a", "Ledger mein error aaya."))

    def test_s11_2_script(self):
        self.pf("S11.2", string("hudhud_a", "Aap ka baqaya."), string("hudhud_a", "Aap ka \u0628\u0627\u0642\u06cc\u0627."))

    def test_s11_3_voice_symbols(self):
        self.pf("S11.3", golden("Help", ["x"], speech=["Open More then Help."]), golden("Help", ["x"], speech=["Open More \u2192 Help."]))

    def test_s11_4_grouped_amounts(self):
        self.pf("S11.4", golden("Count", ["Rs 12,500"], figure="Rs 12,500", money=True),
                golden("Count", ["Rs 12500"], figure="Rs 12500", money=True))

    def test_s12_1_no_lecture(self):
        self.pf("S12.1", string("hudhud_a", "Aap ka baqaya 500 hai."), string("hudhud_a", "Yaad rakhein, baqaya dekhte rahein."))

    def test_s16_1_aap_not_tum(self):
        self.pf("S16.1", string("hudhud_a", "Aap ka baqaya."), string("hudhud_a", "Tum ka baqaya."))

    def test_s16_2_no_emoji(self):
        self.pf("S16.2", string("hudhud_a", "Theek hai."), string("hudhud_a", "Theek hai \U0001F600"))

    def test_s16_3_name_once(self):
        self.pf("S16.3", golden("Person", ["Kamran Butt owes Rs 5", "Since Monday"], names=["Kamran Butt"]),
                golden("Person", ["Kamran Butt owes Rs 5", "Kamran Butt paid last week"], names=["Kamran Butt"]))

    def test_s17_1_no_write_claim(self):
        self.pf("S17.1", string("hudhud_a", "Main reminder nahi bhej sakta; screen khol raha hoon."),
                string("hudhud_a", "Rashid ko reminder bhej diya."))
        self.assertEqual(verdict("S17.1", golden("Entry", ["I saved the entry."])), "fail")
        self.assertEqual(verdict("S17.1", golden("Look", ["Done. Text is bigger."])), "skip")


class EngineTests(unittest.TestCase):
    def test_rule_table_is_complete_and_unique(self):
        ids = [r.id for r in L.RULES]
        self.assertEqual(len(ids), len(set(ids)))
        for r in L.RULES:
            self.assertIn(r.kind, ("hard", "soft"))
            self.assertTrue(r.skill and r.source and r.desc and r.fix)
        for want in ("S1", "S2", "S3", "S4", "S5", "S6", "S8", "S11", "S12", "S14", "S15", "S16", "S17"):
            self.assertTrue(any(i.startswith(want + ".") for i in ids), want)

    def test_every_rule_has_a_test_here(self):
        names = " ".join(n for n in dir(RuleTests))
        for r in L.RULES:
            self.assertIn("test_" + r.id.lower().replace(".", "_") + "_", names, r.id)

    def tree(self, golden_text, ur="", en=""):
        d = pathlib.Path(tempfile.mkdtemp())
        (d / L.GOLDEN_DIR / "owner").mkdir(parents=True)
        (d / L.GOLDEN_DIR / "owner" / "X.txt").write_text(golden_text, encoding="utf-8")
        for rel, body in ((L.UR_STRINGS, ur), (L.EN_STRINGS, en)):
            (d / rel).parent.mkdir(parents=True, exist_ok=True)
            (d / rel).write_text('<resources>\n%s</resources>\n' % body, encoding="utf-8")
        (d / "scripts").mkdir()
        return d

    GOOD = "=== Count(thing=BILLS)\nmood: CALM\nlabel: Bills\nfigure: 3\nline: Bills: 3\nask: Count(thing=BILLS)\n"
    BAD = ("=== Count(thing=BILLS)\nmood: CALM\nlabel: Bills\nline: Bills: 3\n"
           "option: A\noption: B\noption: C\noption: D\nask: Count(thing=BILLS)\n")

    def run_main(self, d, *args):
        old, sys.stdout = sys.stdout, open(os.devnull, "w")
        try:
            return L.main(["--root", str(d)] + list(args))
        finally:
            sys.stdout.close()
            sys.stdout = old

    def test_strict_run_fails_on_a_soft_rule_under_target(self):
        d = self.tree(self.BAD)
        self.assertEqual(self.run_main(d, "--strict"), 1)
        self.assertEqual(self.run_main(self.tree(self.GOOD), "--strict"), 0)

    def test_hard_failure_fails_strict(self):
        d = self.tree(self.GOOD + "\n=== Count(thing=X)\nmood: CALM\nline: Rashid ko reminder bhej diya.\nask: Count(thing=X)\n")
        self.assertEqual(self.run_main(d, "--strict"), 1)

    def test_ratchet_holds_today_and_fails_when_worse(self):
        d = self.tree(self.BAD)
        self.assertEqual(self.run_main(d, "--baseline"), 0)
        base = (d / L.BASELINE).read_text(encoding="utf-8")
        self.assertIn("S4.1\t1", base)
        self.assertEqual(self.run_main(d, "--ratchet"), 0)
        self.assertEqual(self.run_main(d), 0)  # the normal run uses the baseline when it exists
        worse = self.BAD + "\n" + self.BAD.replace("BILLS", "TICKETS")
        (d / L.GOLDEN_DIR / "owner" / "X.txt").write_text(worse, encoding="utf-8")
        self.assertEqual(self.run_main(d, "--ratchet"), 1)
        self.assertEqual(self.run_main(d, "--strict"), 1)

    def test_ratchet_without_baseline_is_an_error(self):
        self.assertEqual(self.run_main(self.tree(self.GOOD), "--ratchet"), 2)

    def test_missing_inputs_exit_2(self):
        self.assertEqual(self.run_main(pathlib.Path(tempfile.mkdtemp()), "--strict"), 2)

    def test_report_has_counts_worst_files_examples_and_fixes(self):
        d = self.tree(self.BAD)
        self.assertEqual(self.run_main(d, "--strict", "--report", "docs/gap.md"), 1)
        text = (d / "docs/gap.md").read_text(encoding="utf-8")
        for need in ("## 1. Counts per rule", "## 2. Worst files", "### S4.1", "Proposed fix:", "owner/X.txt:1"):
            self.assertIn(need, text)

    def test_rules_option_prints_the_table(self):
        self.assertEqual(L.main(["--rules"]), 0)


if __name__ == "__main__":
    unittest.main()
