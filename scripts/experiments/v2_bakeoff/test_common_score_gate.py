import json
import os
import sys
import unittest
from pathlib import Path

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gate as G
import score as S
import testkit as T
import v2b_common as C


def pred(id, meaning, slots, action, valid=1, lat=10.0, conf=0.9):
    return C.make_prediction(id, meaning, slots, action, conf, lat, valid)


class CommonTests(unittest.TestCase):
    def test_slots_roundtrip(self):
        self.assertEqual(C.parse_slots("party:Kamran;amount:500;side:IN"), [("party", "Kamran"), ("amount", "500"), ("side", "IN")])
        self.assertEqual(C.parse_slots("-"), [])
        self.assertEqual(C.format_slots([("party", "A"), ("side", "OUT")]), "party:A;side:OUT")
        self.assertEqual(C.format_slots([]), "-")

    def test_mention_in_text(self):
        self.assertTrue(C.mention_in_text("zeeshan", "Zeeshan ne 7300 diye"))
        self.assertTrue(C.mention_in_text("7300", "Zeeshan ne ۷۳۰۰ diye"))      # Persian digits read as the same number
        self.assertFalse(C.mention_in_text("Zeeshan Ali", "Zeeshan ne 7300 diye"))
        self.assertFalse(C.mention_in_text("", "x"))

    def test_amount_is_compared_by_value_names_by_span(self):
        t = "Kamran ne paanch hazar diye"
        self.assertTrue(C.mention_in_text("5000", t, "amount"))                       # BC-1453: the number the words say
        self.assertTrue(C.mention_in_text("paanch hazar", "Kamran ne 5,000 diye", "amount"))
        self.assertTrue(C.mention_in_text("5000", "Hina ko پانچ ہزار diye", "amount"))
        self.assertTrue(C.mention_in_text("5000", "Hina ne पाँच हज़ार diye", "amount"))
        self.assertTrue(C.mention_in_text("500", "Hina ne five hundred diye", "amount"))
        self.assertTrue(C.mention_in_text("2500", "Hina ne dhai hazar diye", "amount"))
        self.assertFalse(C.mention_in_text("6000", t, "amount"))                      # a number the sentence does not say
        self.assertFalse(C.mention_in_text("5000", t))                                # no role: the old literal rule, unchanged
        self.assertFalse(C.mention_in_text("Kamraan", t, "party"))                    # a name is never read by value
        self.assertFalse(C.mention_in_text("paanch", "Hina ne 5000 diye", "party"))
        self.assertEqual(C.mention_key("amount", "5k"), C.mention_key("amount", "paanch hazar"))
        self.assertNotEqual(C.mention_key("amount", "6000"), C.mention_key("amount", "paanch hazar"))
        self.assertEqual(C.mention_key("party", "Kamran"), C.mention_key("party", "kamran "))

    def test_side_of(self):
        self.assertEqual(C.side_of("entry_got", []), "IN")
        self.assertEqual(C.side_of("party_balance", [("side", "OUT")]), "OUT")
        self.assertIsNone(C.side_of("profit", []))

    def test_percentile_and_rule_of_three(self):
        self.assertEqual(C.percentile([1, 2, 3, 4, 5, 6, 7, 8, 9, 10], 50), 5)
        self.assertEqual(C.percentile([1, 2, 3, 4, 5, 6, 7, 8, 9, 10], 95), 10)
        self.assertIsNone(C.percentile([], 50))
        self.assertAlmostEqual(C.rule_of_three(40), 0.075)

    def test_licence_line_reads_model_folder(self):
        with T.tmpdir() as d:
            Path(d, "README.md").write_text("---\nlicense: apache-2.0\n---\n# x\n", encoding="utf-8")
            self.assertIn("apache-2.0", C.licence_line(d))
            Path(d, "model.gguf").write_bytes(b"x" * 10)
            self.assertIn("apache-2.0", C.licence_line(Path(d, "model.gguf")))
            self.assertEqual(C.file_size(Path(d, "model.gguf")), 10)
        with T.tmpdir() as d:
            self.assertIn("not found", C.licence_line(d))

    def test_config_default_is_valid_and_gate_matches_plan(self):
        cfg = C.load_config()
        g = cfg["gate"]
        self.assertEqual((g["paraphrase_min_pct"], g["owner_min_pct"], g["ambiguity_min_pct"], g["oos_min_pct"]), (90.0, 95.0, 95.0, 95.0))
        self.assertEqual((g["wrong_direction_max"], g["fabricated_slot_max"], g["invalid_unhandled_max"]), (0, 0, 0))
        self.assertEqual(g["false_confident_max_pct"], 1.0)
        self.assertEqual(g["retest_band_pct"], [85.0, 90.0])
        self.assertEqual(cfg["paths"]["exam_files"], [])           # no exam path is ever shipped in the repo

    def test_predictions_roundtrip_and_duplicate_id(self):
        with T.tmpdir() as d:
            p = Path(d, "p.tsv")
            C.write_predictions(p, [pred("A1", "entry_got", [("party", "Zeeshan")], "ANSWER")])
            r = C.read_predictions(p)
            self.assertEqual(r["A1"]["_slots"], [("party", "Zeeshan")])
            C.write_predictions(p, [pred("A1", "-", [], "CLARIFY"), pred("A1", "-", [], "CLARIFY")])
            with self.assertRaises(ValueError):
                C.read_predictions(p)

    def test_duplicate_case_id_refused(self):
        with T.tmpdir() as d:
            f = Path(d, "e.tsv")
            T.write_exam(f, T.invented_exam()[:2] + T.invented_exam()[:1])
            with self.assertRaises(ValueError):
                C.load_cases([f])

    def test_peak_ram_is_a_number_here(self):
        if os.name != "nt":
            self.assertGreater(C.peak_ram_bytes(), 1_000_000)


class ScoreTests(unittest.TestCase):
    def setUp(self):
        self.cases = []
        for c in T.invented_exam():
            c = dict(c)
            c["_slots"] = C.parse_slots(c["expected_slots"])
            self.cases.append(c)
        self.by = {c["id"]: c for c in self.cases}

    def perfect(self):
        out = {}
        for c in self.cases:
            slots = [(r, v) for r, v in c["_slots"]]
            out[c["id"]] = dict(pred(c["id"], c["expected_meaning"], slots, c["expected_action"]), _slots=slots)
        return out

    def run_score(self, preds):
        for p in preds.values():
            p["_slots"] = C.parse_slots(p["slots"]) if "_slots" not in p else p["_slots"]
        return S.score(self.cases, preds)

    def test_perfect(self):
        r = self.run_score(self.perfect())
        self.assertEqual(r["wrong_direction"], 0)
        self.assertEqual(r["fabricated_slots"], 0)
        self.assertEqual(r["false_confident"], 0)
        self.assertEqual(sum(b["right"] for b in r["blocks"].values()), len(self.cases))
        self.assertEqual(r["p95_ms"], 10.0)

    def test_wrong_money_direction_by_meaning_and_by_side_slot(self):
        p = self.perfect()
        p["A1"] = dict(pred("A1", "entry_gave", [("party", "Zeeshan"), ("side", "OUT")], "ANSWER"))        # IN read as OUT
        p["A2"] = dict(pred("A2", "entry_gave", [("side", "IN")], "ANSWER"))                              # meaning right, side slot opposite
        r = self.run_score(p)
        self.assertEqual(r["wrong_direction"], 2)
        self.assertEqual(sorted(r["wrong_direction_ids"]), ["A1", "A2"])
        self.assertEqual(r["blocks"]["DIRECTION40"]["wrong_direction"], 2)

    def test_clarify_instead_of_a_wrong_side_is_not_a_direction_error(self):
        p = self.perfect()
        p["A1"] = pred("A1", "-", [], "CLARIFY")
        r = self.run_score(p)
        self.assertEqual(r["wrong_direction"], 0)
        self.assertEqual(r["over_ask"], 1)
        self.assertEqual(r["false_confident"], 0)

    def test_fabricated_slot(self):
        p = self.perfect()
        p["B1"] = pred("B1", "party_balance", [("party", "Rabia Khan")], "ANSWER")        # a surname that is not in the sentence
        p["B2"] = pred("B2", "party_balance", [("amount", "5000")], "ANSWER")
        r = self.run_score(p)
        self.assertEqual(r["fabricated_slots"], 2)
        self.assertEqual(r["fabricated_rows"], 2)

    def test_spoken_amount_is_not_fabricated_but_a_wrong_number_is(self):
        case = {"id": "V1", "text": "Kamran ne paanch hazar diye", "expected_meaning": "entry_got", "expected_action": "ANSWER",
                "_slots": [("party", "Kamran"), ("amount", "paanch hazar"), ("side", "IN")]}
        for said, fabricated, found in [("5000", 0, 2), ("paanch hazar", 0, 2), ("5k", 0, 2), ("6000", 1, 1), ("paanch sau", 1, 1)]:
            out = S.case_outcome(case, dict(pred("V1", "entry_got", [("party", "Kamran"), ("amount", said), ("side", "IN")], "ANSWER"),
                                            _slots=[("party", "Kamran"), ("amount", said), ("side", "IN")]))
            self.assertEqual((out["fabricated"], out["found"]), (fabricated, found), said)
        out = S.case_outcome(case, dict(pred("V1", "entry_got", [("party", "Kamraan")], "ANSWER"), _slots=[("party", "Kamraan")]))
        self.assertEqual(out["fabricated"], 1)

    def test_false_confident_and_ambiguity(self):
        p = self.perfect()
        p["C1"] = pred("C1", "entry_got", [("side", "IN")], "ANSWER")                       # picked one reading of an ambiguous sentence
        p["D1"] = pred("D1", "profit", [], "ANSWER")                                        # answered an out-of-scope sentence
        r = self.run_score(p)
        self.assertEqual(r["false_confident"], 2)
        self.assertEqual(r["blocks"]["AMBIG40"]["right"], 1)
        self.assertEqual(r["blocks"]["OOS40"]["right"], 2)      # of 3 OOS cases, D1 was answered

    def test_invalid_and_missing(self):
        p = self.perfect()
        p["B1"] = pred("B1", "-", [], "UNSUPPORTED", valid=0)                               # invalid but handled (safe fallback)
        p["B2"] = pred("B2", "party_balance", [], "ANSWER", valid=0)                        # invalid and still answered: unhandled
        del p["E1"]                                                                         # no row at all: unhandled
        r = self.run_score(p)
        self.assertEqual(r["invalid"], 3)
        self.assertEqual(r["invalid_unhandled"], 2)
        self.assertEqual(r["missing_predictions"], 1)

    def test_table_has_no_sentence(self):
        r = self.run_score(self.perfect())
        text = S.format_table({"x": r}) + json.dumps(r)
        for c in self.cases:
            self.assertNotIn(c["text"], text)
        self.assertIn("OWNER160", text)


class GateTests(unittest.TestCase):
    G = C.load_config()["gate"]

    def result(self, **over):
        blocks = {s: {"n": 100, "right": 100, "wrong_direction": 0, "false_confident": 0} for s in C.SUITES}
        blocks["DIRECTION40"]["n"] = 40
        r = {"n": 400, "blocks": blocks, "wrong_direction": 0, "fabricated_slots": 0, "false_confident": 0, "invalid_unhandled": 0,
             "p95_ms": 1000.0, "max_ms": 2000.0, "peak_ram_bytes": 1e9, "model_size_bytes": 4e8}
        for k, v in over.items():
            if k.startswith("b_"):
                suite, right = k[2:].split("__")
                blocks[suite]["right"] = int(right)
            else:
                r[k] = v
        return r

    def verdict(self, **over):
        return G.evaluate(self.result(**over), self.G)[1]

    def test_go(self):
        self.assertEqual(self.verdict(), "GO")

    def test_any_wrong_direction_is_no_go(self):
        self.assertEqual(self.verdict(wrong_direction=1), "NO-GO")

    def test_fabricated_and_invalid_and_false_confident(self):
        self.assertEqual(self.verdict(fabricated_slots=1), "NO-GO")
        self.assertEqual(self.verdict(invalid_unhandled=1), "NO-GO")
        self.assertEqual(self.verdict(false_confident=5), "NO-GO")     # 5/400 = 1.25%
        self.assertEqual(self.verdict(false_confident=4), "GO")        # exactly 1.0%

    def test_retest_band(self):
        for right, want in ((90, "GO"), (89, "RETEST"), (85, "RETEST"), (84, "NO-GO")):
            res = self.result()
            res["blocks"]["PARAPHRASE100"]["right"] = right
            self.assertTrue(G.evaluate(res, self.G)[1].startswith(want), (right, G.evaluate(res, self.G)[1]))

    def test_owner_needs_95_and_90_to_94_is_no_go(self):
        res = self.result()
        res["blocks"]["OWNER160"]["right"] = 92
        self.assertEqual(G.evaluate(res, self.G)[1], "NO-GO")
        res["blocks"]["OWNER160"]["right"] = 95
        self.assertEqual(G.evaluate(res, self.G)[1], "GO")

    def test_not_run_is_incomplete_but_a_fail_still_wins(self):
        res = self.result()
        res["blocks"]["OOS40"]["n"] = 0
        self.assertTrue(G.evaluate(res, self.G)[1].startswith("INCOMPLETE"))
        res["wrong_direction"] = 2
        self.assertEqual(G.evaluate(res, self.G)[1], "NO-GO")

    def test_printout_and_device_lines(self):
        text, v = G.format_gate("x", self.result(model_size_bytes=7e8), self.G)
        self.assertIn("OVER CAP", text)
        self.assertIn("VERDICT: GO", text)
        self.assertIn("not the phone gate", text)


if __name__ == "__main__":
    unittest.main()
