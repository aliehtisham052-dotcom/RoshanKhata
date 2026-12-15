#!/usr/bin/env python3
"""Tests of scripts/hudhud_review_gold.py (training window 2 prep, D15-14; 15 Dec 2026) and of the cycle's --review-rule w2.
   python3 -I scripts/test_hudhud_review_gold.py

Made-up review files and rows files in a temporary folder (invented sentences with {NAME}, lesson 80); the repository's review
sets are only read by the one test that joins today's files' shape. Nothing of the repository is written."""
import importlib.util
import io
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


G = _load("hudhud_review_gold")
C = _load("hudhud_cycle")

HEAD = "# Review set X (invented for the tests)\n# Columns: language, status, sentence, before, reading\n"
REVIEW_D = HEAD + "".join([
    "en\tOK\thow much does {NAME} owe me\t\tFigure:TO_GET\n",
    "en\tOK\twhat did I sell today\t\tFigure:SALES_TODAY\n",
    "en\tMISS\tthe thing about the stuff\t\tLook\n",
    "en\tOK\thow many products do I keep\t\tCount:PRODUCTS:null\n",
    "en\tOK\tand his phone\thow much does {NAME} owe me\tPerson:PHONE\n",
    "en\tOK\twho owes the least\t\tFigure:WHO_OWES_LEAST\n",
    "en\tOK\twho owes the least\t\tFigure:WHO_OWES_LEAST\n",
])
REVIEW_O = HEAD + "".join([
    "ur-Latn\tOK\taaj kitna becha\t\tFigure:SALES_TODAY\n",
    "ur-Latn\tOK\tmaal kitna hai\t\tGoods:STOCK\n",
    "ur-Latn\tMISS\tkuch bhi\t\tLook\n",
])
# (set, language, sentence, before) -> the gold above; a rows file line is set, lang, sentence, before, right, shown
GOLD_D = [("en", "how much does {NAME} owe me", "", "Figure:TO_GET", 3), ("en", "what did I sell today", "", "Figure:SALES_TODAY", 4),
          ("en", "how many products do I keep", "", "Count:PRODUCTS:null", 6),
          ("en", "and his phone", "how much does {NAME} owe me", "Person:PHONE", 7),
          ("en", "who owes the least", "", "Figure:WHO_OWES_LEAST", 8), ("en", "who owes the least", "", "Figure:WHO_OWES_LEAST", 9)]
GOLD_O = [("ur-Latn", "aaj kitna becha", "", "Figure:SALES_TODAY", 3), ("ur-Latn", "maal kitna hai", "", "Goods:STOCK", 4)]


def rows_text(changes=None, flags_from_gold=True):
    """A rows file in the cycle's layout: every OK row read as its gold unless [changes] (set, line) -> shown says otherwise."""
    changes = changes or {}
    out = ["heldout\ten\tto_get\tsomething\t1\tto_get", "owner_set\tK0001\t1\tFigure:TO_GET"]
    for s, rows in (("review_d", GOLD_D), ("review_o", GOLD_O)):
        for lang, said, prev, gold, line in rows:
            shown = changes.get((s, line), gold)
            right = "1" if (shown == gold or not flags_from_gold) else "0"
            out.append("\t".join([s, lang, said, prev, right, shown]))
    return "\n".join(sorted(out)) + "\n"


class Fixture(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.dir = Path(self.tmp.name)
        self.res = self.dir / "res"
        self.res.mkdir()
        (self.res / "review_d.tsv").write_text(REVIEW_D, encoding="utf-8")
        (self.res / "review_o.tsv").write_text(REVIEW_O, encoding="utf-8")
        self.gold, self.counts = G.load_gold(self.res)

    def tearDown(self):
        self.tmp.cleanup()

    def rows(self, name, changes=None, **kw):
        f = self.dir / name
        f.write_text(rows_text(changes, **kw), encoding="utf-8")
        return f

    def joined(self, name, changes=None, **kw):
        return G.join(self.gold, G.read_rows(self.rows(name, changes, **kw)), name)


class Gold(Fixture):
    def test_ok_rows_carry_their_gold_and_miss_rows_have_none(self):
        self.assertEqual(self.counts, {"review_d": (6, 1), "review_o": (2, 1)})
        self.assertEqual(self.gold["review_d"][("en", "and his phone", "how much does {NAME} owe me")], [(7, "Person:PHONE")])

    def test_lines_are_the_files_own_with_comments_counted(self):
        self.assertEqual(sorted(l for v in self.gold["review_d"].values() for l, _ in v), [3, 4, 6, 7, 8, 9])

    def test_a_row_read_as_its_gold_counts_and_one_read_otherwise_does_not(self):
        sc = G.score(self.joined("c.tsv", {("review_d", 4): "Period:PROFIT"}))
        self.assertEqual(sc["review_d"]["gold"], 5)
        self.assertEqual(sc["review_d"]["ok"], 6)
        self.assertEqual(sc["review_o"]["gold"], 2)

    def test_gold_is_scored_from_the_review_file_not_from_the_rows_files_flag(self):
        # a rows file whose right column says 1 everywhere: the gold count still sees the changed reading
        sc = G.score(self.joined("c.tsv", {("review_o", 4): "Goods:PRICE"}, flags_from_gold=False))
        self.assertEqual(sc["review_o"]["flag"], 2)
        self.assertEqual(sc["review_o"]["gold"], 1)

    def test_same_as_shipped_is_reported_beside_gold(self):
        shipped = self.joined("s.tsv")
        sc = G.score(self.joined("c.tsv", {("review_d", 6): "Status:LOW_STOCK"}), shipped)
        self.assertEqual((sc["review_d"]["gold"], sc["review_d"]["same"]), (5, 5))

    def test_duplicate_sentences_join_once_each(self):
        sc = G.score(self.joined("c.tsv"))
        self.assertEqual(sc["review_d"]["gold"], 6)

    def test_a_missing_or_extra_row_stops_the_join(self):
        f = self.dir / "short.tsv"
        f.write_text("".join(l + "\n" for l in rows_text().splitlines() if "maal kitna" not in l), encoding="utf-8")
        with self.assertRaises(SystemExit) as e:
            G.join(self.gold, G.read_rows(f), "short")
        self.assertIn("review_o.tsv:4", str(e.exception))
        self.assertNotIn("maal", str(e.exception))      # file:line only, never the sentence
        f.write_text(rows_text() + "review_o\tur-Latn\tnaya jumla\t\t1\tGoods:STOCK\n", encoding="utf-8")
        with self.assertRaises(SystemExit) as e:
            G.join(self.gold, G.read_rows(f), "extra")
        self.assertNotIn("naya", str(e.exception))


class LostClasses(unittest.TestCase):
    def test_classes(self):
        self.assertEqual(G.lost_class("Figure:TO_GET", "Figure:TO_GIVE"), "wrong side")
        self.assertEqual(G.lost_class("Collected", "PaidOut"), "wrong side")
        self.assertEqual(G.lost_class("Figure:SALES_TODAY", "Period:PROFIT"), "money")       # window 1: review_d:433
        self.assertEqual(G.lost_class("Collected", "Drawer"), "money")                       # window 1: owner_1000:120's kind
        self.assertEqual(G.lost_class("Figure:TO_GET", "Status:LOW_STOCK"), "money lost")    # window 1: review_d:770's kind
        self.assertEqual(G.lost_class("Figure:NOT_PAID", "WhenPays"), "money lost")          # a date asked, no figure
        self.assertEqual(G.lost_class("Count:PRODUCTS:null", "Status:LOW_STOCK"), "other")
        self.assertEqual(G.lost_class("Goods:OVERVIEW", "Goods:STOCK"), "other")

    def test_a_balance_and_a_flow_are_never_opposite_sides(self):
        self.assertFalse(G.wrong_side("Figure:TO_GET", "Collected"))
        self.assertFalse(G.wrong_side("Figure:TO_GIVE", "PaidOut"))

    def test_expiring_goods_and_counts_are_not_money(self):
        for r in ("Figure:EXPIRING", "Count:CUSTOMERS:null", "Goods:STOCK", "WhenPays", "Help:faq_backup"):
            self.assertFalse(G.is_money(r), r)
        for r in ("Period:SALES", "Tally:CUSTOMERS_TO_GET:>10000", "Rank:SALES:THIS_MONTH", "Parties", "Entry"):
            self.assertTrue(G.is_money(r), r)


class Compare(Fixture):
    def test_lost_and_gained_against_the_base(self):
        base = self.joined("b.tsv", {("review_d", 6): "Status:LOW_STOCK"})
        cand = self.joined("c.tsv", {("review_d", 4): "Period:PROFIT", ("review_o", 3): "Figure:TO_GET"})
        cmp_ = G.compare(base, cand)
        lost, gained = cmp_["review_d"]
        self.assertEqual([(l, c) for l, _, _, c in lost], [(4, "money")])
        self.assertEqual([l for l, _, _ in gained], [6])
        self.assertEqual([(l, c) for l, _, _, c in cmp_["review_o"][0]], [(3, "money")])


class Window2(Fixture):
    NOISE = {"review_d": 2, "review_o": 2}

    def check(self, base_changes, cand_changes, noise=None, churn=None):
        b, c = self.joined("b.tsv", base_changes), self.joined("c.tsv", cand_changes)
        return G.window2_check(G.score(b), G.score(c), G.compare(b, c), self.NOISE if noise is None else noise, "313", churn)

    def shas(self):
        return {s: G.file_sha(self.res / f"{s}.tsv") for s in G.REVIEW_SETS}

    def test_a_loss_inside_the_bound_with_no_hard_row_passes(self):
        self.assertEqual(self.check({}, {("review_d", 6): "Status:LOW_STOCK", ("review_d", 7): "Person:DETAILS"}), [])

    def test_a_loss_past_the_bound_fails(self):
        r = self.check({}, {("review_d", 6): "Status:LOW_STOCK", ("review_d", 7): "Person:DETAILS", ("review_d", 8): "Today"})
        self.assertTrue(any("review_d" in x and "-3" in x and "noise bound -2" in x for x in r), r)

    def test_one_lost_row_that_becomes_a_money_reading_fails_inside_the_bound(self):
        r = self.check({}, {("review_d", 4): "Period:PROFIT"})
        self.assertTrue(any("review_d.tsv:4" in x and "money" in x for x in r), r)

    def test_a_wrong_side_fails(self):
        r = self.check({}, {("review_d", 3): "Figure:TO_GIVE"})
        self.assertTrue(any("review_d.tsv:3" in x and "wrong side" in x for x in r), r)

    def test_a_churn_row_that_becomes_a_money_reading_counts_inside_the_bound(self):
        churn = {"review_d": frozenset({4}), "review_o": frozenset()}
        self.assertEqual(self.check({}, {("review_d", 4): "Period:PROFIT"}, churn=churn), [])
        # the churn list never excuses a wrong side, another row, or a loss past the bound
        r = self.check({}, {("review_d", 3): "Figure:TO_GIVE"}, churn={"review_d": frozenset({3})})
        self.assertTrue(any("wrong side" in x for x in r), r)
        r = self.check({}, {("review_d", 4): "Period:PROFIT", ("review_d", 6): "Today", ("review_d", 7): "Today"}, churn=churn)
        self.assertTrue(any("noise bound -2" in x for x in r), r)

    def test_a_money_reading_lost_is_reported_not_hard(self):
        self.assertEqual(self.check({}, {("review_d", 3): "Status:LOW_STOCK"}), [])

    def test_the_base_is_the_base_learnt_the_same_way(self):
        # base under another ensemble already lost two rows; the candidate keeps them lost and loses nothing more: passes
        self.assertEqual(self.check({("review_d", 6): "Today", ("review_d", 7): "Today"}, {("review_d", 6): "Today", ("review_d", 7): "Today"}), [])

    def test_no_bound_means_no_judgement(self):
        r = self.check({}, {}, noise={"review_d": None, "review_o": 2})
        self.assertTrue(any("no measured noise bound" in x for x in r), r)

    def test_on_a_cycle_folder_every_ensemble_is_judged(self):
        out = self.dir / "cycle"
        out.mkdir()
        for e in ("313", "1000", "2000"):
            (out / f"rows-base-{e}.tsv").write_text(rows_text(), encoding="utf-8")
            (out / f"rows-candidate-{e}.tsv").write_text(rows_text({("review_d", 4): "Period:PROFIT"} if e == "2000" else {}), encoding="utf-8")
        reasons, report = G.window2_for_cycle(out, self.NOISE, self.res, {}, self.shas())
        self.assertEqual(len(report), 6)
        self.assertTrue(report[0].startswith("| 313 |"))
        self.assertEqual(len(reasons), 1)
        self.assertIn("ensemble 2000", reasons[0])

    def test_a_cycle_folder_without_a_base_rows_file_is_not_judged(self):
        out = self.dir / "cycle"
        out.mkdir()
        (out / "rows-candidate-313.tsv").write_text(rows_text(), encoding="utf-8")
        reasons, _ = G.window2_for_cycle(out, self.NOISE, self.res, {}, self.shas())
        self.assertTrue(any("rows-base-313.tsv is missing" in r for r in reasons), reasons)

    def test_another_review_file_is_not_judged(self):
        out = self.dir / "cycle"
        out.mkdir()
        for e in ("313",):
            (out / f"rows-base-{e}.tsv").write_text(rows_text(), encoding="utf-8")
            (out / f"rows-candidate-{e}.tsv").write_text(rows_text(), encoding="utf-8")
        shas = self.shas()
        shas["review_o"] = "0" * 64
        reasons, _ = G.window2_for_cycle(out, self.NOISE, self.res, {}, shas)
        self.assertTrue(any("review_o.tsv is not the file the noise was measured on" in r for r in reasons), reasons)


class Noise(Fixture):
    def test_the_noise_table_counts_each_re_learning_against_the_shipped_sense(self):
        d = self.dir / "noise"
        d.mkdir()
        (d / "rows-base-shipped.tsv").write_text(rows_text(), encoding="utf-8")
        (d / "rows-base-ens1000.tsv").write_text(rows_text({("review_d", 6): "Today"}), encoding="utf-8")
        (d / "rows-base-ens2000.tsv").write_text(rows_text({("review_o", 3): "Period:PROFIT", ("review_o", 4): "Goods:PRICE"}), encoding="utf-8")
        (d / "rows-base-seed313.tsv").write_text(rows_text(), encoding="utf-8")
        base, models = G.noise_table(self.gold, d)
        self.assertEqual(base["review_d"]["gold"], 6)
        tags = [m[0] for m in models]
        self.assertEqual(tags, ["ens1000", "ens2000", "seed313"])
        lost = {m[0]: {s: len(m[3][s][0]) for s in G.REVIEW_SETS} for m in models}
        self.assertEqual(lost["ens1000"], {"review_d": 1, "review_o": 0})
        self.assertEqual(lost["ens2000"], {"review_d": 0, "review_o": 2})


class CycleVerdict(unittest.TestCase):
    """hudhud_cycle.decide with the review rule: w1 stays the default and unchanged; w2 replaces the -12 on the review sets."""
    BASE = {"heldout strict": 1118, "heldout lenient": 1133, "owner_set": 160, "owner_1000": 816, "review_d": 1047, "review_o": 1074}

    def figs(self, cand):
        fig = {}
        for e in ("313", "1000", "2000"):
            for s, b in self.BASE.items():
                fig[("base", e, s)] = b
                fig[("candidate", e, s)] = cand.get(s, b)
                fig[("base", e, s + " total")] = fig[("candidate", e, s + " total")] = 1170 if s.startswith("heldout") else 1000
        return fig

    def test_w1_is_the_default_and_keeps_the_old_minus_12(self):
        fig = self.figs({"owner_1000": 830, "review_d": 1040})
        self.assertTrue(C.decide(fig, {"changed": True}, True, True)[0])
        self.assertEqual(C.decide(fig, {"changed": True}, True, True), C.decide(fig, {"changed": True}, True, True, review_rule="w1"))
        ship, reasons, _ = C.decide(self.figs({"owner_1000": 830, "review_d": 1030}), {"changed": True}, True, True)
        self.assertFalse(ship)
        self.assertTrue(any("loss past the noise" in r and "review_d" in r for r in reasons), reasons)

    def test_w2_judges_the_review_sets_by_the_gold_reasons_only(self):
        fig = self.figs({"owner_1000": 830, "review_d": 1030})
        ship, reasons, _ = C.decide(fig, {"changed": True}, True, True, review_rule="w2", review_w2=[])
        self.assertTrue(ship, reasons)      # -17 on the cycle's figure is the gold rule's to judge (it said nothing)
        ship, reasons, _ = C.decide(self.figs({"owner_1000": 830}), {"changed": True}, True, True, review_rule="w2",
                                    review_w2=["review_d.tsv:4 under ensemble 313: a lost row is now a money reading"])
        self.assertFalse(ship)
        self.assertTrue(any(r.startswith("window 2 review rule: review_d.tsv:4") for r in reasons), reasons)

    def test_w2_keeps_every_other_rule(self):
        ship, reasons, _ = C.decide(self.figs({"owner_1000": 830, "owner_set": 140}), {"changed": True}, True, True,
                                    review_rule="w2", review_w2=[])
        self.assertFalse(ship)
        self.assertTrue(any("owner_set" in r for r in reasons), reasons)

    def test_w2_without_rows_never_ships(self):
        ship, reasons, _ = C.decide(self.figs({"owner_1000": 830}), {"changed": True}, True, True, review_rule="w2", review_w2=None)
        self.assertFalse(ship)
        self.assertTrue(any("not judged" in r for r in reasons), reasons)

    def test_an_unknown_rule_is_refused(self):
        with self.assertRaises(ValueError):
            C.decide(self.figs({}), {"changed": True}, True, True, review_rule="w3")
        buf = io.StringIO()
        with redirect_stdout(buf):
            rc = C.verdict(["--out", tempfile.gettempdir(), "--review-rule", "w9"])
        self.assertEqual(rc, 2)

    def test_the_shell_passes_the_rule_to_both_verdicts(self):
        sh = (ROOT / "scripts/hudhud_cycle.sh").read_text(encoding="utf-8")
        self.assertIn("--review-rule)", sh)
        self.assertEqual(sh.count('verdict --out "$out" "${verdictargs[@]+"${verdictargs[@]}"}"'), 2)


class Bound(unittest.TestCase):
    def test_the_window2_bound_is_set_and_small(self):
        gold, _ = G.load_gold()
        for s in G.REVIEW_SETS:
            self.assertEqual(G.REVIEW_SHA_W2[s], G.file_sha(G.RES / f"{s}.tsv"), f"{s}.tsv moved since the noise was measured")
            lines = {l for v in gold[s].values() for l, _ in v}
            self.assertTrue(G.CHURN_MONEY_W2[s] <= lines, f"{s}: a churn line is not an OK row")
            n = G.NOISE_W2[s]
            self.assertIsInstance(n, int, f"{s}: NOISE_W2 not set (it is measured before any window 2 data)")
            self.assertTrue(0 <= n < 12, f"{s}: {n} is not tighter than the cycle's old -12")

    def test_the_plan_states_the_same_numbers(self):
        plan = (ROOT / "docs/training-window-plan-14dec2026.md").read_text(encoding="utf-8")
        self.assertTrue("## Window 2 rules (set before any data, D15-14)" in plan, "the plan has no Window 2 rules part")
        for s in G.REVIEW_SETS:
            self.assertTrue(f"`{s}` bound **{G.NOISE_W2[s]}**" in plan, f"the plan does not state {s}'s bound {G.NOISE_W2[s]}")


class TodaysFiles(unittest.TestCase):
    def test_todays_review_files_load(self):
        gold, counts = G.load_gold()
        self.assertEqual(set(counts), {"review_d", "review_o"})
        for s, (ok, miss) in counts.items():
            self.assertGreater(ok, 1000, s)
            self.assertEqual(ok, sum(len(v) for v in gold[s].values()))


if __name__ == "__main__":
    unittest.main(verbosity=1)
