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


# The owner lists and the held-out set (invented rows; owner_set has 3 columns, owner_1000 4, held-out 3; owner files carry 2 comment
# lines, held-out none). A plain row of the rows file is `set, id, right, shown` (owner) or `heldout, lang, label, text, right, shown`.
OWNER_SET = "# Owner set X (invented for the tests)\n# id, sentence, answers that are right\n" + "".join([
    "L001\thow much does {NAME} owe me\tFigure:TO_GET\n",
    "L002\twhat is in the drawer\tDrawer|Cashbook\n",
    "L003\tshow me the day\tToday\n",
])
OWNER_1000 = "# Owner list Y (invented for the tests)\n# id, sentence, kind, answers that are right\n" + "".join([
    "K0001\thow much do I owe\tx\tFigure:TO_GIVE\n",
    "K0002\ttoday's sales\tx\tFigure:SALES_TODAY|Period:SALES\n",
    "K0003\thow are you\tx\tChat\n",
    "K0004\tplease collect it\tx\tCollected\n",
])
HELDOUT = "".join([
    "en\tto_get\thow much is to come\n",
    "en\tto_give\thow much must I pay\n",
    "en\thello\thello there\n",
    "en\tcollected\twhat came in today\n",
    "en\tdate_time\twhat is the time\n",
])
PLAIN_ROWS = {   # set -> [(line, key fields, the right reading)] (the first answer of the list for the owner rows)
    "owner_set": [(3, ["L001"], "Figure:TO_GET"), (4, ["L002"], "Drawer"), (5, ["L003"], "Today")],
    "owner_1000": [(3, ["K0001"], "Figure:TO_GIVE"), (4, ["K0002"], "Figure:SALES_TODAY"), (5, ["K0003"], "Chat"),
                   (6, ["K0004"], "Collected")],
    "heldout": [(1, ["en", "to_get", "how much is to come"], "to_get"), (2, ["en", "to_give", "how much must I pay"], "to_give"),
                (3, ["en", "hello", "hello there"], "hello"), (4, ["en", "collected", "what came in today"], "collected"),
                (5, ["en", "date_time", "what is the time"], "date_time")],
}
ANSWERS = {"owner_set": {3: ["Figure:TO_GET"], 4: ["Drawer", "Cashbook"], 5: ["Today"]},
           "owner_1000": {3: ["Figure:TO_GIVE"], 4: ["Figure:SALES_TODAY", "Period:SALES"], 5: ["Chat"], 6: ["Collected"]}}


def rows_text(changes=None, flags_from_gold=True):
    """A rows file in the cycle's layout: every row read as its gold unless [changes] (set, line) -> shown says otherwise."""
    changes = changes or {}
    out = []
    for s, rows in (("review_d", GOLD_D), ("review_o", GOLD_O)):
        for lang, said, prev, gold, line in rows:
            shown = changes.get((s, line), gold)
            right = "1" if (shown == gold or not flags_from_gold) else "0"
            out.append("\t".join([s, lang, said, prev, right, shown]))
    for s, rows in PLAIN_ROWS.items():
        for line, key, good in rows:
            shown = changes.get((s, line), good)
            ok = shown == good if s == "heldout" else any(shown.startswith(a) for a in ANSWERS[s][line])
            right = "1" if (ok or not flags_from_gold) else "0"
            out.append("\t".join([s] + key + [right, shown]))
    return "\n".join(sorted(out)) + "\n"


class Fixture(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.dir = Path(self.tmp.name)
        self.res = self.dir / "res"
        self.res.mkdir()
        (self.res / "review_d.tsv").write_text(REVIEW_D, encoding="utf-8")
        (self.res / "review_o.tsv").write_text(REVIEW_O, encoding="utf-8")
        (self.res / "owner_set.tsv").write_text(OWNER_SET, encoding="utf-8")
        (self.res / "owner_1000.tsv").write_text(OWNER_1000, encoding="utf-8")
        (self.res / "heldout.tsv").write_text(HELDOUT, encoding="utf-8")
        self.gold, self.counts = G.load_gold(self.res)
        self.pgold = G.load_plain(self.res)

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
        return {s: G.pin_sha(self.res / f"{s}.tsv") for s in G.REVIEW_SETS}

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
        self.assertEqual(len(report), 15)       # five sets under each of three ensembles (BC-1261: the owner lists and held-out too)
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
        self.assertTrue(any("review_o.tsv inputs are not the ones the noise was measured on" in r for r in reasons), reasons)


class PlainRows(Fixture):
    """BC-1261: the owner lists and the held-out rows join to their files by key, and their lost rows are classed."""

    def pjoin(self, name, changes=None, **kw):
        return G.join_plain(self.pgold, G.read_plain_rows(self.rows(name, changes, **kw)), name)

    def test_lines_are_the_files_own_and_every_row_joins(self):
        self.assertEqual(sorted(l for v in self.pgold["owner_set"].values() for l, _ in v), [3, 4, 5])
        self.assertEqual(sorted(l for v in self.pgold["heldout"].values() for l, _ in v), [1, 2, 3, 4, 5])
        j = self.pjoin("c.tsv")
        self.assertEqual({s: len(v) for s, v in j.items()}, {"owner_set": 3, "owner_1000": 4, "heldout": 5})
        self.assertEqual(G.score_plain(j), {"owner_set": {"n": 3, "ok": 3}, "owner_1000": {"n": 4, "ok": 4}, "heldout": {"n": 5, "ok": 5}})

    def test_the_count_is_the_cycles_own_flag(self):
        j = self.pjoin("c.tsv", {("owner_1000", 5): "Today", ("heldout", 3): "bye"})
        self.assertEqual((G.score_plain(j)["owner_1000"]["n"], G.score_plain(j)["heldout"]["n"]), (3, 4))
        # an owner row may be any answer of its list: the second one is right too
        self.assertEqual(G.score_plain(self.pjoin("d.tsv", {("owner_set", 4): "Cashbook"}))["owner_set"]["n"], 3)

    def test_lost_rows_are_classed_money_wrong_side_or_other(self):
        base = self.pjoin("b.tsv")
        cand = self.pjoin("c.tsv", {("owner_set", 5): "Figure:TO_GET", ("owner_set", 4): "Moved", ("owner_1000", 3): "Figure:TO_GET",
                                    ("owner_1000", 5): "Today", ("heldout", 2): "to_get", ("heldout", 3): "profit",
                                    ("heldout", 5): "bye", ("heldout", 4): "to_get"})
        cmp_ = G.compare_plain(base, cand)
        by = {s: {line: cls for line, _, _, cls in cmp_[s][0]} for s in G.PLAIN_SETS}
        self.assertEqual(by["owner_set"], {5: "money", 4: "money"})          # Today -> a figure; Drawer -> Moved: both money readings
        self.assertEqual(by["owner_1000"], {3: "wrong side", 5: "other"})   # TO_GIVE read as TO_GET is the opposite side
        self.assertEqual(by["heldout"], {2: "wrong side", 3: "money", 4: "money", 5: "other"})   # collected (IN) -> to_get (RECEIVE): another family, not the opposite
        self.assertEqual(cmp_["heldout"][1], [])

    def test_a_flow_and_a_balance_are_never_opposite_sides(self):
        self.assertEqual(G.plain_lost_class("heldout", ["collected"], "to_get"), "money")
        self.assertEqual(G.plain_lost_class("heldout", ["collected"], "entry_gave"), "wrong side")
        self.assertEqual(G.plain_lost_class("owner_1000", ["Collected"], "PaidOut"), "wrong side")
        self.assertEqual(G.plain_lost_class("owner_1000", ["Figure:TO_GET"], "Figure:NOT_PAID"), "money")
        self.assertEqual(G.plain_lost_class("owner_set", ["Today"], "Status:BOOK"), "other")
        self.assertEqual(G.plain_lost_class("heldout", ["hello"], "(none)"), "other")

    def test_a_gained_row_is_listed_and_a_missing_or_extra_row_stops_the_join_without_a_sentence(self):
        base = self.pjoin("b.tsv", {("owner_1000", 5): "Today"})
        cmp_ = G.compare_plain(base, self.pjoin("c.tsv"))
        self.assertEqual([x[0] for x in cmp_["owner_1000"][1]], [5])
        f = self.dir / "short.tsv"
        f.write_text("".join(l + "\n" for l in rows_text().splitlines() if "K0003" not in l), encoding="utf-8")
        with self.assertRaises(SystemExit) as e:
            G.join_plain(self.pgold, G.read_plain_rows(f), "short")
        self.assertIn("owner_1000.tsv:5", str(e.exception))
        f.write_text(rows_text() + "heldout\ten\thello\tbrand new sentence\t1\thello\n", encoding="utf-8")
        with self.assertRaises(SystemExit) as e:
            G.join_plain(self.pgold, G.read_plain_rows(f), "extra")
        self.assertNotIn("brand new", str(e.exception))
        f.write_text("owner_set\tL001\t1\n", encoding="utf-8")
        with self.assertRaises(SystemExit):
            G.read_plain_rows(f)


class Window2Owner(Fixture):
    """BC-1261 under --review-rule w2: D15-15's owner bounds and the money-reading hard zero on owner and held-out rows, every failing
    item listed (cycle 1 of window 2: owner_1000 817 -> 819 under ensemble 1000 and seven lost rows that became money readings
    passed the old verdict with one reason)."""
    PN = {"owner_set": 1, "owner_1000": 1}

    def folder(self, cand, base=None, ens=("313", "1000", "2000")):
        out = self.dir / "cycle"
        out.mkdir(exist_ok=True)
        for e in ens:
            (out / f"rows-base-{e}.tsv").write_text(rows_text((base or {}).get(e)), encoding="utf-8")
            (out / f"rows-candidate-{e}.tsv").write_text(rows_text(cand.get(e)), encoding="utf-8")
        return out

    def judge(self, cand, base=None, plain_noise=None, plain_churn=None):
        shas = {s: G.pin_sha(self.res / f"{s}.tsv") for s in G.REVIEW_SETS}
        return G.window2_for_cycle(self.folder(cand, base), {"review_d": 9, "review_o": 9}, self.res, {}, shas,
                                   self.PN if plain_noise is None else plain_noise, plain_churn)

    def test_the_decision_numbers_are_the_ones_the_verdict_holds(self):
        self.assertEqual(G.PLAIN_NOISE_W2, {"owner_set": 4, "owner_1000": 1})
        self.assertTrue(all(not v for v in G.PLAIN_CHURN_W2.values()))
        dec = (ROOT / "docs/decisions-13dec2026.md").read_text(encoding="utf-8")
        row = [l for l in dec.splitlines() if l.startswith("| D15-15 |")][0]
        self.assertIn("owner_set at least base minus 4, owner_1000 at least base minus 1", row)

    def test_an_owner_loss_past_the_bound_fails_under_the_ensemble_that_made_it(self):
        two = {("owner_1000", 5): "Today", ("owner_1000", 6): "Status:BOOK"}
        r, _ = self.judge({"1000": two})
        self.assertEqual(len([x for x in r if "owner_1000 under ensemble 1000" in x and "-2" in x and "bound -1" in x]), 1, r)
        self.assertEqual(len(r), 1, r)      # nothing else fails: neither lost row reads a money figure
        self.assertEqual(self.judge({"1000": {("owner_1000", 5): "Today"}})[0], [])        # -1 is inside the bound

    def test_the_bound_is_applied_under_every_ensemble_not_only_313(self):
        r, _ = self.judge({"2000": {("owner_set", 5): "Status:BOOK", ("owner_set", 3): "Status:BOOK"}})
        self.assertTrue(any("owner_set under ensemble 2000" in x for x in r), r)

    def test_a_lost_owner_row_that_becomes_a_money_reading_is_a_hard_zero_inside_the_bound(self):
        r, _ = self.judge({"313": {("owner_set", 5): "Figure:TO_GET"}})
        self.assertEqual(len(r), 1, r)
        self.assertIn("owner_set.tsv:5 under ensemble 313", r[0])
        self.assertIn("money reading", r[0])
        self.assertNotIn("show me the day", r[0])           # file:line and readings only, never a sentence

    def test_a_lost_held_out_row_that_becomes_a_money_reading_is_a_hard_zero(self):
        r, _ = self.judge({"1000": {("heldout", 3): "profit"}})
        self.assertEqual([x.split(" under")[0] for x in r], ["heldout.tsv:3"], r)
        self.assertNotIn("hello there", r[0])

    def test_a_wrong_side_is_a_hard_zero_on_the_owner_lists_and_held_out(self):
        r, _ = self.judge({"313": {("owner_1000", 3): "Figure:TO_GET", ("heldout", 2): "to_get"}})
        self.assertEqual(sorted(x.split(" under")[0] for x in r if "wrong side" in x), ["heldout.tsv:2", "owner_1000.tsv:3"], r)

    def test_a_churn_row_counts_inside_the_bound_and_never_excuses_a_wrong_side(self):
        churn = {"owner_set": frozenset({5}), "owner_1000": frozenset({3}), "heldout": frozenset()}
        self.assertEqual(self.judge({"313": {("owner_set", 5): "Figure:TO_GET"}}, plain_churn=churn)[0], [])
        r, _ = self.judge({"313": {("owner_1000", 3): "Figure:TO_GET"}}, plain_churn=churn)
        self.assertTrue(any("wrong side" in x for x in r), r)
        r, _ = self.judge({"313": {("owner_set", 5): "Figure:TO_GET", ("owner_set", 4): "Moved"}}, plain_churn=churn)
        self.assertTrue(any("owner_set.tsv:4" in x for x in r) and not any("owner_set.tsv:5" in x for x in r), r)

    def test_the_base_is_the_base_learnt_the_same_way(self):
        both = {("owner_1000", 5): "Today", ("owner_1000", 6): "Status:BOOK"}
        self.assertEqual(self.judge({"1000": both}, base={"1000": both})[0], [])

    def test_every_failing_rule_is_listed_not_only_the_first(self):
        cand = {"313": {("owner_set", 5): "Figure:TO_GET", ("heldout", 4): "to_get", ("review_d", 4): "Period:PROFIT"},
                "1000": {("owner_1000", 5): "Today", ("owner_1000", 6): "Status:BOOK", ("owner_1000", 3): "Figure:TO_GET"},
                "2000": {("owner_set", 4): "Moved", ("owner_set", 5): "Status:BOOK"}}
        r, _ = self.judge(cand)
        text = "\n".join(r)
        for part in ("owner_set.tsv:5 under ensemble 313", "heldout.tsv:4 under ensemble 313", "review_d.tsv:4 under ensemble 313",
                     "owner_1000 under ensemble 1000", "owner_1000.tsv:3 under ensemble 1000", "wrong side",
                     "owner_set under ensemble 2000", "owner_set.tsv:4 under ensemble 2000"):
            self.assertIn(part, text)

    def test_the_old_minus_12_is_replaced_for_the_owner_lists_under_w2(self):
        figs = CycleVerdict().figs({"owner_set": 195})              # a gain, so the gain rule is met under every ensemble
        figs[("candidate", "1000", "owner_1000")] = 820 - 13        # past the old -12: only under 1000 (the floor reads 313)
        self.assertFalse(C.decide(figs, {"changed": True}, True, True, review_rule="w1")[0])
        ship, reasons, _ = C.decide(figs, {"changed": True}, True, True, review_rule="w2", review_w2=[])
        self.assertTrue(ship, reasons)          # the rows files judge the owner lists under w2 (they said nothing), not the flat -12
        ship, reasons, _ = C.decide(figs, {"changed": True}, True, True, review_rule="w2",
                                    review_w2=["owner_1000 under ensemble 1000: right 820 -> 807 (-13), more than the measured bound -1"])
        self.assertFalse(ship)
        self.assertTrue(any("owner_1000 under ensemble 1000" in r and r.startswith("window 2 review rule: ") for r in reasons), reasons)
        # the held-out strict -6 and every other rule are unchanged
        figs[("candidate", "2000", "heldout strict")] = 1118 - 7
        self.assertTrue(any("heldout strict" in r for r in C.decide(figs, {"changed": True}, True, True, review_rule="w2", review_w2=[])[1]))


class Window3(Fixture):
    """D15-16: the window 3 rule on a cycle folder (made-up rows; the numbers come in as arguments, the real ones are held equal to the
    plan by the Bound tests)."""
    ALL = tuple(str(k) for k in range(1000, 10001, 1000))
    NOISE = {"313": {s: 1 for s in G.ALL_SETS}, "pair": {s: 2 for s in G.ALL_SETS}}
    BAND = {s: 0.8 for s in G.ALL_SETS}

    def folder(self, cand, ens=("313",) + ALL, base=None):
        out = self.dir / "cycle3"
        out.mkdir(exist_ok=True)
        for e in ens:
            (out / f"rows-base-{e}.tsv").write_text(rows_text((base or {}).get(e)), encoding="utf-8")
            (out / f"rows-candidate-{e}.tsv").write_text(rows_text(cand.get(e)), encoding="utf-8")
        return out

    def judge(self, cand, churn=None, noise=None, band=None, shas=None, **kw):
        shas = shas or {s: G.pin_sha(self.res / f"{s}.tsv") for s in G.ALL_SETS}
        churn = churn or {s: frozenset() for s in G.ALL_SETS}
        if "313" not in churn:      # one list for both kinds unless the test gives {"313": ..., "pair": ...}
            churn = {"313": churn, "pair": churn}
        return G.window3_for_cycle(self.folder(cand, **kw), self.res, noise or self.NOISE, churn, shas, band or self.BAND)

    def test_an_unchanged_candidate_passes_and_the_paired_mean_is_zero(self):
        r, report, mean = self.judge({})
        self.assertEqual(r, [])
        self.assertEqual(len(report), 15)                     # five sets under 313, 1000, 2000 only
        self.assertEqual(len(mean), 2 + 5)
        self.assertTrue(all(" +0.0 " in row and "inside the noise" in row for row in mean[2:]), mean)

    def test_313_uses_its_bound_and_1000_2000_use_the_pair_bound(self):
        two = {("owner_1000", 5): "Today", ("owner_1000", 6): "Status:BOOK"}
        r, _, _ = self.judge({"313": two, "1000": two})
        self.assertEqual([x.split(",")[0] for x in r], ["owner_1000 under ensemble 313: right 4 -> 2 (-2)"], r)   # 313 bound -1; 1000 bound -2
        three = {**two, ("owner_1000", 3): "Status:BOOK"}
        r, _, _ = self.judge({"2000": three})
        self.assertEqual(len(r), 1, r)
        self.assertIn("owner_1000 under ensemble 2000", r[0])

    def test_the_other_ensembles_only_feed_the_mean(self):
        bad = {("owner_set", 5): "Figure:TO_GET", ("heldout", 2): "to_get", ("owner_1000", 5): "Today"}
        r, _, mean = self.judge({"3000": bad})
        self.assertEqual(r, [])
        self.assertTrue(any(row.startswith("| owner_1000 |") and " -1 " in row for row in mean), mean)

    def test_a_money_reading_is_a_hard_zero_unless_on_the_churn_list(self):
        r, _, _ = self.judge({"1000": {("owner_set", 5): "Figure:TO_GET"}})
        self.assertEqual(len(r), 1, r)
        self.assertIn("owner_set.tsv:5 under ensemble 1000", r[0])
        churn = {s: frozenset() for s in G.ALL_SETS}
        churn["owner_set"] = frozenset({5})
        self.assertEqual(self.judge({"1000": {("owner_set", 5): "Figure:TO_GET"}}, churn=churn)[0], [])
        churn["review_d"] = frozenset({4})
        self.assertEqual(self.judge({"313": {("review_d", 4): "Period:PROFIT"}}, churn=churn)[0], [])
        # the list never excuses a wrong side
        r, _, _ = self.judge({"313": {("owner_1000", 3): "Figure:TO_GET"}}, churn={s: frozenset({3, 4, 5}) for s in G.ALL_SETS})
        self.assertTrue(any("wrong side" in x for x in r), r)

    def test_the_paired_mean_is_reported_with_its_band_and_flagged_when_outside(self):
        each = {e: {("owner_1000", 5): "Today"} for e in self.ALL}      # -1 under every one of the ten ensembles
        r, _, mean = self.judge(each, noise={"313": {s: 9 for s in G.ALL_SETS}, "pair": {s: 9 for s in G.ALL_SETS}})
        row = [m for m in mean if m.startswith("| owner_1000 |")][0]
        self.assertIn("| -1.0 |", row)
        self.assertIn("OUTSIDE the noise", row)
        self.assertEqual(r, [])                 # the mean is a report: it is read at step 8, it does not refuse by itself
        row = [m for m in self.judge(each, band={s: 2 for s in G.ALL_SETS}, noise={"313": {s: 9 for s in G.ALL_SETS}, "pair": {s: 9 for s in G.ALL_SETS}})[2]
               if m.startswith("| owner_1000 |")][0]
        self.assertIn("inside the noise", row)

    def test_fewer_than_ten_ensembles_is_not_judged_and_says_what_to_give(self):
        r, _, mean = self.judge({}, ens=("313", "1000", "2000"))
        self.assertEqual(len(r), 1, r)
        self.assertIn("paired mean needs the ten ensembles 1000..10000", r[0])
        self.assertIn("--others 1000,2000,3000", r[0])
        self.assertEqual(mean, [])

    def test_a_judged_ensemble_that_was_not_measured_is_said(self):
        r, _, _ = self.judge({}, ens=("313", "1000") + self.ALL[2:])
        self.assertTrue(any("ensemble 2000 was not measured" in x for x in r), r)

    def test_a_moved_set_file_is_not_judged(self):
        shas = {s: G.pin_sha(self.res / f"{s}.tsv") for s in G.ALL_SETS}
        shas["owner_1000"] = "0" * 64
        r, _, _ = self.judge({}, shas=shas)
        self.assertEqual(len(r), 1, r)
        self.assertIn("owner_1000.tsv inputs are not the ones the window 3 noise was measured on", r[0])

    def test_numbers_that_are_not_set_are_not_judged(self):
        old = G.NOISE_W3
        G.NOISE_W3 = None
        try:
            r, report, mean = G.window3_for_cycle(self.folder({}), self.res)
        finally:
            G.NOISE_W3 = old
        self.assertEqual((len(r), report, mean), (1, [], []))
        self.assertIn("not set", r[0])

    def test_313_and_the_pair_ensembles_have_their_own_churn_lists(self):
        churn = {"313": {s: frozenset() for s in G.ALL_SETS}, "pair": {s: frozenset() for s in G.ALL_SETS}}
        churn["pair"]["owner_set"] = frozenset({5})
        row = {("owner_set", 5): "Figure:TO_GET"}
        self.assertEqual(self.judge({"1000": row}, churn=churn)[0], [])
        r, _, _ = self.judge({"313": row}, churn=churn)
        self.assertEqual(len(r), 1, r)
        self.assertIn("owner_set.tsv:5 under ensemble 313", r[0])

    def test_a_lost_money_row_is_counted_across_the_measured_ensembles(self):
        each = {e: {("heldout", 3): "profit"} for e in ("313",) + self.ALL}
        churn = {s: frozenset() for s in G.ALL_SETS}
        churn["heldout"] = frozenset({3})
        r, _, mean = self.judge(each, churn=churn)
        self.assertEqual(r, [])
        self.assertIn("- heldout.tsv:3 was lost as a money reading under 11 of 11 measured ensembles (on the churn list)", mean)
        r, _, mean = self.judge({"4000": {("heldout", 3): "profit"}})
        self.assertEqual(r, [])
        self.assertIn("- heldout.tsv:3 was lost as a money reading under 1 of 11 measured ensembles (NOT on the churn list)", mean)

    def test_every_failing_item_is_listed(self):
        two = {("owner_1000", 5): "Today", ("owner_1000", 6): "Status:BOOK", ("owner_1000", 3): "Figure:TO_GET"}
        cand = {"313": {("owner_set", 5): "Figure:TO_GET", ("heldout", 4): "to_get", ("review_o", 3): "Period:PROFIT"},
                "1000": two, "2000": {("heldout", 3): "profit", ("review_d", 6): "Today", ("review_d", 7): "Today", ("review_d", 8): "Today"}}
        r, _, _ = self.judge(cand)
        text = "\n".join(r)
        for part in ("owner_set.tsv:5 under ensemble 313", "heldout.tsv:4 under ensemble 313", "review_o.tsv:3 under ensemble 313",
                     "owner_1000 under ensemble 1000", "owner_1000.tsv:3 under ensemble 1000", "wrong side",
                     "heldout.tsv:3 under ensemble 2000", "review_d under ensemble 2000"):
            self.assertIn(part, text)

    def test_the_cycle_verdict_wires_w3_and_lists_the_mean(self):
        out = self.dir / "v"
        out.mkdir()
        (out / "rows-candidate-313.tsv").write_text("x\n", encoding="utf-8")
        (out / "gate.txt").write_text("gate passed\n", encoding="utf-8")
        (out / "gate.json").write_text('{"changed": true, "additions": 1, "additions_file": "a.tsv", "additions_sha": "0" * 64, "recipe": 2, '
                                       '"base_recipe": 2, "base_lines": 10, "candidate_lines": 11, "claude_input": {}}'.replace('"0" * 64', '"' + "0" * 64 + '"'),
                                       encoding="utf-8")
        calls = []

        class Stub:
            @staticmethod
            def window3_for_cycle(o):
                calls.append(o)
                return ["owner_1000 under ensemble 1000: right 817 -> 819 (-3), more than the measured bound -2"], ["| 313 | owner_set | 1 -> 1 (+0) | -0/+0 | 0 (0 on the churn list) | 1 |"], \
                    ["| set | 1000 |", "|---|---|", "| owner_1000 | -3 |"]

            @staticmethod
            def e9_for_cycle(o):
                calls.append(o)
                return ["heldout.tsv:7: right under 10 of 11 base models and 0 of 11 candidate models; read now as profit: a money reading"], \
                    ["- (a) rules-only masked money count: 12 (window 3: 94; below it)", "- (b) heldout.tsv:7: ... MONEY, NO-SHIP (D15-20)"]

        old = C._load
        C._load = lambda name: Stub
        try:
            buf = io.StringIO()
            with redirect_stdout(buf):
                C.verdict(["--out", str(out), "--review-rule", "w3"])
        finally:
            C._load = old
        text = (out / "verdict.md").read_text(encoding="utf-8")
        self.assertEqual(len(calls), 2)          # the w3 rule and E9 beside it (D15-20)
        self.assertIn("Review rule: w3", text)
        self.assertIn("Paired mean over ten ensembles", text)
        self.assertIn("window 3 rule: owner_1000 under ensemble 1000", text)
        self.assertIn("E9 (D15-20, BC-1349)", text)
        self.assertIn("- (a) rules-only masked money count: 12 (window 3: 94; below it)", text)
        self.assertIn("- consistent loss (E9, D15-20): heldout.tsv:7", text)


class E9(Fixture):
    """E9 (D15-20, BC-1349; 16 Dec 2026): the rules-only masked money count and the consistent loss over the 11 ensembles, on made-up rows."""
    ALL = ("313",) + tuple(str(k) for k in range(1000, 10001, 1000))

    def folder(self, cand=None, base=None, rules=None, ens=ALL, write_rules=True):
        out = self.dir / "cycle-e9"
        out.mkdir(exist_ok=True)
        for f in out.glob("*"):
            f.unlink()
        for e in ens:
            (out / f"rows-base-{e}.tsv").write_text(rows_text((base or {}).get(e)), encoding="utf-8")
            (out / f"rows-candidate-{e}.tsv").write_text(rows_text((cand or {}).get(e)), encoding="utf-8")
        if write_rules:
            (out / "rows-rules.tsv").write_text(rows_text(rules), encoding="utf-8")
        return out

    def e9(self, **kw):
        drop = kw.pop("drop", G.CONSISTENT_DROP)
        return G.e9_for_cycle(self.folder(**kw), self.res, drop=drop)

    def test_the_numbers_are_the_decisions(self):
        self.assertEqual(G.CONSISTENT_DROP, 6)
        self.assertEqual(G.MASKED_W3, 94)
        self.assertEqual(G.E9_ENSEMBLES, ("313",) + tuple(str(k) for k in range(1000, 10001, 1000)))
        dec = (ROOT / "docs/decisions-13dec2026.md").read_text(encoding="utf-8")
        row = [l for l in dec.splitlines() if l.startswith("| D15-20 |")][0]
        for part in ("E9", "rules-only masked money count", "drops by 6 or more over the 11 ensembles", "money = NO-SHIP", "masked count below 94"):
            self.assertIn(part, row)

    def test_the_masked_count_is_the_shipped_right_rows_the_rules_read_as_another_money_figure(self):
        rules = {("heldout", 3): "profit",                   # hello read as profit: masked
                 ("owner_set", 5): "Figure:TO_GET",          # Today read as money: masked
                 ("review_d", 4): "Period:PROFIT",           # the day's sales read as a profit period: another money figure, masked
                 ("heldout", 5): "hello",                    # wrong but no money: not masked
                 ("owner_1000", 5): "Today",                 # wrong, no money: not masked
                 ("owner_1000", 4): "Period:SALES"}          # another right answer of the row: right, not masked
        base313 = {("owner_set", 3): "Today"}                # the shipped model is wrong here, so the rules' reading of it is not masked
        rules[("owner_set", 3)] = "Figure:TO_GIVE"
        r, lines = self.e9(rules=rules, base={"313": base313})
        self.assertEqual(r, [])
        self.assertTrue(lines[0].startswith("- (a) rules-only masked money count: 3 (window 3: 94; below it); by set owner_set 1, owner_1000 0, heldout 1, review_d 1, review_o 0"), lines[0])
        masked = (self.dir / "cycle-e9" / "masked-money.tsv").read_text(encoding="utf-8").splitlines()
        self.assertEqual(masked, ["row\trules reading\tshipped reading", "heldout.tsv:3\tprofit\thello",
                                  "owner_set.tsv:5\tFigure:TO_GET\tToday", "review_d.tsv:4\tPeriod:PROFIT\tFigure:SALES_TODAY"])
        self.assertFalse(any("hello there" in l or "what did I sell" in l for l in masked), "file:line and readings only, never a sentence")

    def test_a_masked_count_not_below_window_3_is_said(self):
        _, lines = G.e9_for_cycle(self.folder(rules={("heldout", 3): "profit"}), self.res, masked_before=1)
        self.assertIn("1 (window 3: 1; NOT below it: D15-20 acceptance 4, read at step 8)", lines[0])

    def test_no_rules_rows_is_not_measured_never_nought(self):
        r, lines = self.e9(write_rules=False)
        self.assertEqual(r, [])
        self.assertEqual(lines[0], "- (a) rules-only masked money count: not measured (rows-rules.tsv missing; HudhudCycle writes rows-rules.tsv)")

    def test_a_money_row_lost_under_six_more_ensembles_refuses(self):
        cand = {e: {("heldout", 3): "profit"} for e in self.ALL[:6]}          # right 11 -> 5 of 11
        r, lines = self.e9(cand=cand)
        self.assertEqual(len(r), 1, r)
        self.assertIn("heldout.tsv:3: right under 11 of 11 base models and 5 of 11 candidate models; read now as profit", r[0])
        self.assertTrue(any(l.endswith("MONEY, NO-SHIP (D15-20)") for l in lines), lines)
        # five is inside the reshuffle: nothing listed
        r, lines = self.e9(cand={e: {("heldout", 3): "profit"} for e in self.ALL[:5]})
        self.assertEqual(r, [])
        self.assertIn(">= 6): none", lines[-1])

    def test_the_count_is_base_minus_candidate_not_the_candidate_alone(self):
        base = {e: {("heldout", 3): "hello there"} for e in self.ALL[:6]}      # the base is right under 5 of 11 only
        cand = {e: {("heldout", 3): "profit"} for e in self.ALL}               # the candidate under none: 5 - 0 < 6
        r, lines = self.e9(cand=cand, base=base)
        self.assertEqual(r, [])
        base = {e: {("heldout", 3): "hello there"} for e in self.ALL[:5]}      # right under 6: 6 - 0 = 6
        r, _ = self.e9(cand=cand, base=base)
        self.assertEqual(len(r), 1, r)

    def test_a_non_money_consistent_loss_is_listed_for_step_8_not_refused(self):
        cand = {e: {("owner_1000", 5): "Today", ("review_d", 7): "Status:LOW_STOCK"} for e in self.ALL}
        r, lines = self.e9(cand=cand)
        self.assertEqual(r, [])
        text = "\n".join(lines)
        self.assertIn("owner_1000.tsv:5: right under 11 of 11 base models and 0 of 11 candidate models; read now as Today: not money, read at step 8", text)
        self.assertIn("review_d.tsv:7: right under 11 of 11 base models and 0 of 11 candidate models", text)

    def test_a_wrong_side_and_a_review_money_reading_are_money(self):
        cand = {e: {("owner_1000", 3): "Figure:TO_GET", ("review_o", 4): "Period:PROFIT"} for e in self.ALL}
        r, _ = self.e9(cand=cand)
        self.assertEqual(len(r), 2, r)
        # money under one candidate model is enough: the row read as a money figure once and as no figure ten times
        cand = {e: {("heldout", 5): ("profit" if e == "313" else "hello")} for e in self.ALL}
        r, _ = self.e9(cand=cand)
        self.assertEqual(len(r), 1, r)
        self.assertIn("read now as hello, profit", r[0])

    def test_fewer_than_eleven_ensembles_is_not_judged(self):
        r, lines = self.e9(cand={e: {("heldout", 3): "profit"} for e in ("313", "1000", "2000")}, ens=("313", "1000", "2000"))
        self.assertEqual(r, [])
        self.assertIn("- (b) consistent loss over the 11 ensembles: not judged (3000, 4000", lines[-1])

    def test_the_decision_lists_a_consistent_loss_as_a_reason(self):
        figs = CycleVerdict().figs({"owner_set": 195})
        ship, reasons, _ = C.decide(figs, {"changed": True}, True, True, review_rule="w3", review_w2=[], consistent=[])
        self.assertTrue(ship, reasons)
        ship, reasons, _ = C.decide(figs, {"changed": True}, True, True, review_rule="w3", review_w2=[], consistent=["heldout.tsv:3: x"])
        self.assertFalse(ship)
        self.assertIn("consistent loss (E9, D15-20): heldout.tsv:3: x", reasons)
        # w1 / w2 are unchanged: E9 is not given there
        self.assertTrue(C.decide(figs, {"changed": True}, True, True, review_rule="w2", review_w2=[])[0])

    def test_the_cycle_reads_every_set_by_the_rules_alone_and_records_it(self):
        kt = (ROOT / "scripts/shared_harness/HudhudCycle.kt").read_text(encoding="utf-8")
        self.assertIn("HudhudSense.use(null)", kt)
        self.assertIn('File(out, "rows-rules.tsv")', kt)
        self.assertIn('"$out/rows-rules.tsv"', (ROOT / "scripts/hudhud_cycle.sh").read_text(encoding="utf-8"))
        self.assertIn("e9_for_cycle(out)", (ROOT / "scripts/hudhud_cycle.py").read_text(encoding="utf-8"))


class ShellW3(unittest.TestCase):
    def test_w3_is_accepted_and_measures_the_ten_ensembles_unless_told(self):
        sh = (ROOT / "scripts/hudhud_cycle.sh").read_text(encoding="utf-8")
        self.assertIn("w1|w2|w3) review_rule=", sh)
        self.assertIn('[ "$review_rule" = w3 ] && [ $others_given = 0 ] && others=$(seq -s, 1000 1000 10000)', sh)
        self.assertIn("others_given=1", sh)
        self.assertEqual(list(G.MEAN_ENSEMBLES), list(range(1000, 10001, 1000)))


class Pairs(unittest.TestCase):
    """The noise as pairs of re-learnings (the derivation of the window 3 numbers), on made-up models."""

    @staticmethod
    def model(owner_right, money_lines=(), n=6):
        m = {"owner_1000": {}, "owner_set": {}, "heldout": {}, "review_d": {}, "review_o": {}}
        for line in range(1, n + 1):
            right = line in owner_right
            m["owner_1000"][line] = (right, "Figure:TO_GET" if line in money_lines and not right else "Chat", "Chat", ["Chat"])
        return m

    def models(self):
        return {"313": self.model({1, 2, 3, 4, 5, 6}), "1000": self.model({1, 2, 3, 4, 5}), "2000": self.model({1, 2, 3, 4}, money_lines={5}),
                "3000": self.model({2, 3, 4, 5, 6})}

    def test_differences_run_over_all_ordered_pairs_and_are_symmetric(self):
        st = G.pair_stats(self.models(), sets=("owner_1000",))["owner_1000"]
        self.assertEqual(st["counts"], {"313": 6, "1000": 5, "2000": 4, "3000": 5})
        self.assertEqual(len(st["diffs"]), 12)
        self.assertEqual(sorted(st["diffs"]), sorted(-d for d in st["diffs"]))
        self.assertEqual(min(st["diffs"]), -2)
        self.assertEqual(sorted(st["vs_ship"]), [-2, -1, -1])
        self.assertEqual(st["d1000_2000"], -1)

    def test_failure_share_of_a_bound(self):
        st = G.pair_stats(self.models(), sets=("owner_1000",))["owner_1000"]
        # ordered pairs with a loss: 313->1000 -1, 313->2000 -2, 313->3000 -1, 1000->2000 -1, 3000->2000 -1: 5 of 12 lose at least 1
        self.assertAlmostEqual(st["fail"][0], 5 / 12)
        self.assertAlmostEqual(st["fail"][1], 1 / 12)       # only 313 -> 2000 loses more than 1
        self.assertEqual(st["fail"][2], 0)

    def test_rows_that_became_a_money_reading_are_counted_per_pair_and_against_the_shipped_sense(self):
        st = G.pair_stats(self.models(), sets=("owner_1000",))["owner_1000"]
        # line 5 is right in 313, 1000 and 3000 and read as a money figure in 2000: three ordered pairs, one against the shipped sense
        self.assertEqual(st["pair_money"], {5: 3})
        self.assertEqual(st["ship_money"], {5: 1})
        self.assertEqual(st["wrong_side"], 0)

    def test_the_paired_mean_distribution_is_reproducible_and_centred(self):
        models = {str(1000 * (i + 1)): self.model(set(range(1, 7 - (i % 3)))) for i in range(20)}
        models["313"] = self.model(set(range(1, 7)))
        a = G.mean_distribution(models, sets=("owner_1000",), draws=300)["owner_1000"]
        b = G.mean_distribution(models, sets=("owner_1000",), draws=300)["owner_1000"]
        self.assertEqual(a, b)
        self.assertLess(abs(sum(a) / len(a)), 0.2)
        self.assertEqual(len(a), 300)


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
    BASE = {"heldout strict": 1118, "heldout lenient": 1133, "owner_set": 164, "owner_1000": 820, "review_d": 1047, "review_o": 1074}

    def figs(self, cand):
        fig = {}
        for e in ("313", "1000", "2000"):
            for s, b in self.BASE.items():
                fig[("base", e, s)] = b
                fig[("candidate", e, s)] = cand.get(s, b)
                fig[("base", e, s + " total")] = fig[("candidate", e, s + " total")] = 1170 if s.startswith("heldout") else 1000
        return fig

    def test_w1_is_the_default_and_keeps_the_old_minus_12(self):
        fig = self.figs({"owner_1000": 834, "review_d": 1040})
        self.assertTrue(C.decide(fig, {"changed": True}, True, True)[0])
        self.assertEqual(C.decide(fig, {"changed": True}, True, True), C.decide(fig, {"changed": True}, True, True, review_rule="w1"))
        ship, reasons, _ = C.decide(self.figs({"owner_1000": 834, "review_d": 1030}), {"changed": True}, True, True)
        self.assertFalse(ship)
        self.assertTrue(any("loss past the noise" in r and "review_d" in r for r in reasons), reasons)

    def test_w2_judges_the_review_sets_by_the_gold_reasons_only(self):
        fig = self.figs({"owner_1000": 834, "review_d": 1030})
        ship, reasons, _ = C.decide(fig, {"changed": True}, True, True, review_rule="w2", review_w2=[])
        self.assertTrue(ship, reasons)      # -17 on the cycle's figure is the gold rule's to judge (it said nothing)
        ship, reasons, _ = C.decide(self.figs({"owner_1000": 834}), {"changed": True}, True, True, review_rule="w2",
                                    review_w2=["review_d.tsv:4 under ensemble 313: a lost row is now a money reading"])
        self.assertFalse(ship)
        self.assertTrue(any(r.startswith("window 2 review rule: review_d.tsv:4") for r in reasons), reasons)

    def test_w2_keeps_every_other_rule(self):
        ship, reasons, _ = C.decide(self.figs({"owner_1000": 834, "owner_set": 140}), {"changed": True}, True, True,
                                    review_rule="w2", review_w2=[])
        self.assertFalse(ship)
        self.assertTrue(any("owner_set" in r for r in reasons), reasons)

    def test_w2_without_rows_never_ships(self):
        ship, reasons, _ = C.decide(self.figs({"owner_1000": 834}), {"changed": True}, True, True, review_rule="w2", review_w2=None)
        self.assertFalse(ship)
        self.assertTrue(any("not judged" in r for r in reasons), reasons)

    def test_an_unknown_rule_is_refused(self):
        with self.assertRaises(ValueError):
            C.decide(self.figs({}), {"changed": True}, True, True, review_rule="w9")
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
            self.assertEqual(G.REVIEW_SHA_W2[s], G.pin_sha(G.RES / f"{s}.tsv"), f"{s}.tsv inputs moved since the noise was measured")
            lines = {l for v in gold[s].values() for l, _ in v}
            self.assertTrue(G.CHURN_MONEY_W2[s] <= lines, f"{s}: a churn line is not an OK row")
            n = G.NOISE_W2[s]
            self.assertIsInstance(n, int, f"{s}: NOISE_W2 not set (it is measured before any window 2 data)")
            self.assertTrue(0 <= n < 12, f"{s}: {n} is not tighter than the cycle's old -12")

    def test_the_gold_change_log_names_every_file_as_it_is(self):
        """D97 option A: the pins hold inputs only, so every gold edit must leave a row in docs/gold-change-log.tsv."""
        last = {}
        for raw in (ROOT / "docs/gold-change-log.tsv").read_text(encoding="utf-8").split("\n"):
            if not raw.strip() or raw.startswith("#") or raw.startswith("set\t"):
                continue
            c = raw.split("\t")
            self.assertEqual(len(c), 7, raw[:60])
            last[c[0]] = c[1]
        for s in G.ALL_SETS:
            self.assertEqual(last.get(s), G.file_sha(G.RES / f"{s}.tsv"),
                             f"{s}.tsv gold changed without a row in docs/gold-change-log.tsv (D97)")

    def test_the_input_pin_ignores_gold_and_catches_a_sentence(self):
        import tempfile
        src = (G.RES / "review_d.tsv").read_text(encoding="utf-8").split("\n")
        rows = [i for i, r in enumerate(src) if r and not r.startswith("#")]
        with tempfile.TemporaryDirectory() as d:
            def pin(lines):
                f = Path(d) / "review_d.tsv"
                f.write_text("\n".join(lines), encoding="utf-8")
                return G.pin_sha(f)
            base = pin(src)
            gold = list(src)
            c = gold[rows[0]].split("\t")
            c[1], c[4] = "MISS", "Drawer"
            gold[rows[0]] = "\t".join(c)
            self.assertEqual(base, pin(gold), "a gold edit must not move the input pin")
            sent = list(src)
            c = sent[rows[0]].split("\t")
            c[2] += " x"
            sent[rows[0]] = "\t".join(c)
            self.assertNotEqual(base, pin(sent), "a changed sentence must move the input pin")
            shifted = [src[0] + " more"] + src[1:]
            self.assertEqual(base, pin(shifted), "comment text is not input")
            self.assertNotEqual(base, pin(["# extra line"] + src), "an inserted line moves every line number the churn lists use")

    def test_the_plan_states_the_same_numbers(self):
        plan = (ROOT / "docs/training-window-plan-14dec2026.md").read_text(encoding="utf-8")
        self.assertTrue("## Window 2 rules (set before any data, D15-14)" in plan, "the plan has no Window 2 rules part")
        for s in G.REVIEW_SETS:
            self.assertTrue(f"`{s}` bound **{G.NOISE_W2[s]}**" in plan, f"the plan does not state {s}'s bound {G.NOISE_W2[s]}")


class BoundW3(unittest.TestCase):
    """The window 3 numbers: set, tight, the files they were measured on unchanged, and equal to the plan's text."""
    PLAN = (ROOT / "docs/training-window-plan-14dec2026.md").read_text(encoding="utf-8")

    def test_the_bounds_are_set_for_every_set_and_tighter_than_the_old_minus_12(self):
        for kind in ("313", "pair"):
            self.assertEqual(set(G.NOISE_W3[kind]), set(G.ALL_SETS))
            for s, n in G.NOISE_W3[kind].items():
                self.assertTrue(isinstance(n, int) and 0 <= n < 12, f"{kind} {s}: {n}")
        for s in G.ALL_SETS:       # two re-learnings differ at least as much as one against the shipped sense
            self.assertGreaterEqual(G.NOISE_W3["pair"][s], G.NOISE_W3["313"][s] if s != "owner_1000" else 1, s)
        self.assertEqual(G.NOISE_W3["313"]["owner_set"], G.PLAIN_NOISE_W2["owner_set"])        # D15-15's two numbers stay
        self.assertEqual(G.NOISE_W3["313"]["owner_1000"], G.PLAIN_NOISE_W2["owner_1000"])
        self.assertEqual(G.NOISE_W3["313"]["review_d"], G.NOISE_W2["review_d"])
        self.assertEqual(G.NOISE_W3["pair"]["review_o"], G.NOISE_W2["review_o"])

    def test_the_set_files_are_the_ones_measured_and_the_churn_lines_are_rows_of_them(self):
        gold, _ = G.load_gold()
        pgold = G.load_plain()
        for s in G.ALL_SETS:
            self.assertEqual(G.SHA_W3[s], G.pin_sha(G.RES / f"{s}.tsv"), f"{s}.tsv inputs moved since the window 3 noise was measured")
            lines = {l for v in (pgold[s] if s in G.PLAIN_SETS else gold[s]).values() for l, _ in v}
            for kind in ("313", "pair"):
                self.assertTrue(G.CHURN_MONEY_W3[kind][s] <= lines, f"{kind} {s}: a churn line is not a row of the set")
            self.assertTrue(G.CHURN_MONEY_W3["313"][s] <= G.CHURN_MONEY_W3["pair"][s], f"{s}: the shipped list is inside the pair list")
        for s in G.REVIEW_SETS:
            self.assertEqual(G.CHURN_MONEY_W3["313"][s], G.CHURN_MONEY_W2[s])

    def test_the_plan_states_the_same_numbers(self):
        self.assertIn("## Window 3 rules (D15-16)", self.PLAN)
        part = self.PLAN[self.PLAN.index("## Window 3 rules (D15-16)"):]
        part = part[:part.index("\n## 7.")]
        lines = part.splitlines()
        for s in G.ALL_SETS:
            row = [l for l in lines if l.startswith(f"| `{s}`")]
            self.assertEqual(len(row), 1, f"the plan has no single table row for {s}")
            self.assertIn(f"| **{G.NOISE_W3['313'][s]}** | **{G.NOISE_W3['pair'][s]}** |", row[0], f"{s}: the plan's bounds differ from NOISE_W3")
            c313 = ", ".join(str(n) for n in sorted(G.CHURN_MONEY_W3["313"][s]))
            cpair = ", ".join(str(n) for n in sorted(G.CHURN_MONEY_W3["pair"][s]))
            self.assertIn(f"- `{s}` churn 313: {c313}; pair: {cpair}.", lines, f"{s}: the plan's churn lists differ")
            self.assertTrue(any(l.startswith(f"- `{s}` band **{G.MEAN_BAND_W3[s]}**") for l in lines), f"{s}: the plan's mean band differs")

    def test_the_decision_names_the_work(self):
        dec = (ROOT / "docs/decisions-13dec2026.md").read_text(encoding="utf-8")
        row = [l for l in dec.splitlines() if l.startswith("| D15-16 |")][0]
        for part in ("BC-1261", "paired mean over 10 ensembles", "churn list"):
            self.assertIn(part, row)


class SenseSuiteGate(unittest.TestCase):
    """BC-1396 (16 Dec 2026): the cycle's verdict runs the whole sense-dependent shared suite against the candidate, so a candidate that
    breaks one of those tests is NO-SHIP (window 4 said SHIP with 21 of 1,999 failing). A made-up JUnit result stands for the run."""

    PKG = "com.innovation313.roshankhata.data."
    CLEAN = "JUnit version 4.13\n....\n\nOK (1999 tests)\n"
    FAILING = ("JUnit version 4.13\n..E.E\nTime: 9\nThere were 2 failures:\n"
               "1) the two sides of a pair never give the same side(" + PKG + "HudhudSafetyPairsTest)\n"
               "java.lang.AssertionError: Kamran ke 500 gaye is read on the money-got side\n\tat org.junit.Assert.fail(Assert.java:89)\n"
               "2) the stuck money stays the shop's to get under every shuffle of the same bank(" + PKG + "HudhudBatchATest)\n"
               "java.lang.AssertionError: x\n\nFAILURES!!!\nTests run: 1999,  Failures: 2\n")
    STATE = {"changed": True}

    def test_parse_reads_names_only(self):
        ran, failures = C.parse_junit(self.FAILING)
        self.assertTrue(ran)
        self.assertEqual(failures, [("HudhudSafetyPairsTest", "the two sides of a pair never give the same side"),
                                    ("HudhudBatchATest", "the stuck money stays the shop's to get under every shuffle of the same bank")])
        ok, reasons = C.sense_suite_reasons(self.FAILING)
        self.assertEqual(len(reasons), 2)
        self.assertFalse(any("Kamran" in r or "money-got" in r for r in reasons), reasons)   # the failure message is never copied
        self.assertTrue(ok)     # neither is one of rule 6's three classes

    def test_a_failing_sense_dependent_test_is_a_no_ship_reason(self):
        fig = {}
        _, sense = C.sense_suite_reasons(self.FAILING)
        base = C.decide(fig, self.STATE, True, True)[1]
        ship, reasons, _ = C.decide(fig, self.STATE, True, True, sense_suite=sense)
        self.assertFalse(ship)
        self.assertEqual(len(reasons), len(base) + 2)
        self.assertTrue(any("HudhudSafetyPairsTest.the two sides of a pair" in r for r in reasons), reasons)
        self.assertTrue(any("HudhudBatchATest." in r for r in reasons), reasons)

    def test_a_clean_run_adds_no_reason_and_a_missing_or_cut_off_run_is_no_ship(self):
        ok, sense = C.sense_suite_reasons(self.CLEAN)
        self.assertEqual((ok, sense), (True, []))
        self.assertEqual(C.decide({}, self.STATE, ok, True, sense_suite=sense)[1], C.decide({}, self.STATE, True, True)[1])
        for text in (None, "JUnit version 4.13\n...\n"):
            ok, sense = C.sense_suite_reasons(text)
            ship, reasons, _ = C.decide({}, self.STATE, True, True, sense_suite=sense)
            self.assertFalse(ship)
            self.assertTrue(sense and any("sense-dependent test suite did not" in r for r in reasons), reasons)

    def test_a_seed_safe_class_failing_also_fails_rule_6(self):
        text = self.FAILING.replace("HudhudBatchATest", "HudhudSeedSafeMoneyTest")
        ok, sense = C.sense_suite_reasons(text)
        self.assertFalse(ok)
        self.assertFalse(C.decide({}, self.STATE, ok, True, sense_suite=sense)[0])

    def test_apply_writes_nothing_unless_the_suite_passed(self):
        """Every other refusal of apply passes (made-up state, G0 patched as signed); only the suite's file decides, and nothing is written."""
        from unittest import mock
        with tempfile.TemporaryDirectory() as d:
            out = Path(d)
            add = out / "additions.tsv"
            add.write_text("# none\n", encoding="utf-8")
            bank = _load("gen_hudhud_bank")
            (out / "verdict.md").write_text("# Hudhud training cycle: SHIP\n", encoding="utf-8")   # even a verdict that says SHIP
            (out / "gate.json").write_text(__import__("json").dumps({
                "additions_file": str(add), "additions_sha": C.sha(add), "base_bank_sha": C.sha(bank.OUT), "rows": [],
                "recipe": 2, "base_recipe": 2}), encoding="utf-8")
            for junit in (None, self.FAILING, "...\n"):
                if junit is not None:
                    (out / "junit.txt").write_text(junit, encoding="utf-8")
                buf = io.StringIO()
                with mock.patch.object(C, "g0_problem", return_value=None), redirect_stdout(buf):
                    rc = C.apply(["--out", str(out)])
                self.assertEqual(rc, 1)
                self.assertIn("sense-dependent test suite did not pass", buf.getvalue())
            self.assertEqual(sorted(p.name for p in out.iterdir()), ["additions.tsv", "gate.json", "junit.txt", "verdict.md"])

    def test_the_suite_covers_every_class_of_the_window_4_failures_and_the_cycle_runs_it(self):
        import subprocess
        classes = subprocess.run(["bash", str(ROOT / "scripts/shared_harness/run.sh"), "--print-classes"], capture_output=True, text=True,
                                 cwd=ROOT).stdout.split()
        self.assertGreater(len(classes), 150)
        failed = (ROOT / "docs/w4-retrain-failures-16dec2026.txt").read_text(encoding="utf-8").splitlines()
        for line in failed:
            if line.strip().endswith(")"):
                self.assertIn(line.rsplit("(", 1)[1].rstrip(")"), classes, line)
        sh = (ROOT / "scripts/hudhud_cycle.sh").read_text(encoding="utf-8")
        self.assertIn('run.sh" --print-tests', sh)                       # the cycle compiles the harness's own test list
        call = sh.index('bash "$H/sense_suite.sh"')
        self.assertLess(call, sh.rindex('step "step 10: the verdict"'))
        self.assertLess(call, sh.index('python3 -I scripts/hudhud_cycle.py apply'))


class TodaysFiles(unittest.TestCase):
    def test_todays_review_files_load(self):
        gold, counts = G.load_gold()
        self.assertEqual(set(counts), {"review_d", "review_o"})
        for s, (ok, miss) in counts.items():
            self.assertGreater(ok, 1000, s)
            self.assertEqual(ok, sum(len(v) for v in gold[s].values()))


if __name__ == "__main__":
    unittest.main(verbosity=1)
