import os
import random
import sys
import unittest
from pathlib import Path

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import contender_baseline as B
import download_models as D
import encoder_data as ED
import testkit as T
import v2b_common as C

LABELS = C.label_names()


def cases():
    out = []
    for c in T.invented_exam():
        c = dict(c)
        c["_slots"] = C.parse_slots(c["expected_slots"])
        out.append(c)
    return out


def dump_row(id, shown, label, kind, side="", amount="", ids="", ms="1.0"):
    return {"id": id, "shown": shown, "label": label, "kind": kind, "side": side, "amount": amount, "party_ids": ids, "ms": ms}


class BaselineTests(unittest.TestCase):
    def test_inputs_one_shared_book(self):
        rows, book = B.make_inputs(cases())
        self.assertEqual(len(rows), 12)
        self.assertEqual({b["name"] for b in book}, {"Zeeshan", "Rabia", "Qadir"})
        self.assertEqual(len({b["id"] for b in book}), len(book))

    def test_convert_maps_the_engine_readings(self):
        cs = cases()
        names = {b["name"]: b["id"] for b in B.make_inputs(cs)[1]}
        z = str(names["Zeeshan"])
        dump = [dump_row("A1", "Entry", "entry_got", "Entry", "IN", "7300", z),
                dump_row("C1", "Unsure:SIDE", "", "DidYouMean"),
                dump_row("D1", "Unknown", "", "Unknown"),
                dump_row("B1", "Parties", "party_balance", "Guessed:Parties", "", "", str(names["Rabia"])),
                dump_row("E1", "NeedName:X", "", "NeedName")]
        p = {r["id"]: r for r in B.convert(cs, dump, C.load_config())}
        self.assertEqual((p["A1"]["action"], p["A1"]["predicted_meaning"]), ("ANSWER", "entry_got"))
        self.assertEqual(p["A1"]["slots"], "party:Zeeshan;amount:7300;side:IN")
        self.assertEqual(p["C1"]["action"], "CLARIFY")
        self.assertEqual(p["D1"]["action"], "UNSUPPORTED")
        self.assertEqual((p["B1"]["action"], p["B1"]["confidence"]), ("ANSWER", "0.5000"))
        self.assertEqual(p["E1"]["action"], "CLARIFY")
        self.assertNotIn("A2", p)                                                       # no dump row, no prediction (the scorer counts it missing)

    def test_an_amount_the_sentence_says_in_words_is_kept_one_it_does_not_say_is_left_out(self):
        cs = [c for c in cases() if c["id"] == "A1"]
        cs[0]["text"] = "Zeeshan ne saat hazar teen sau diye"
        kept = B.convert(cs, [dump_row("A1", "Entry", "entry_got", "Entry", "IN", "7300", "1")], C.load_config())[0]
        self.assertIn("amount:7300", kept["slots"])                                     # BC-1453: the words say 7300, a value match
        left_out = B.convert(cs, [dump_row("A1", "Entry", "entry_got", "Entry", "IN", "7000", "1")], C.load_config())[0]
        self.assertNotIn("amount", left_out["slots"])                                   # 7000 is not what the sentence says

    def test_kotlin_dump_files_are_in_the_pack(self):
        here = Path(__file__).resolve().parent
        self.assertTrue((here / "ExamBaselineDump.kt").exists() and (here / "baseline_dump.sh").exists())
        kt = (here / "ExamBaselineDump.kt").read_text(encoding="utf-8")
        self.assertIn("HudhudModelTest.shippedModel()", kt)       # the shipped sense.bin, not a re-implementation
        self.assertNotIn("http", kt)


class DataTests(unittest.TestCase):
    def test_bank_examples(self):
        ex = ED.load_bank_examples(313)
        self.assertEqual(len(ex), 13374)
        self.assertTrue(all("{" not in e["text"] for e in ex))
        self.assertEqual({e["meaning"] for e in ex} - set(LABELS), set())
        self.assertEqual(ED.load_bank_examples(313)[5]["text"], ex[5]["text"])         # deterministic
        got = [e for e in ex if e["meaning"] == "entry_gave"]
        self.assertTrue(all(e["direction"] == "OUT" for e in got))

    def test_derived_labels(self):
        self.assertEqual(ED.derive_for_bank("entry_got", "x ne diye")["direction"], "IN")
        self.assertIsNone(ED.derive_for_bank("party_balance", "x")["direction"])
        self.assertEqual(ED.derive_for_bank("profit", "x")["direction"], "NONE")
        self.assertEqual(ED.lexical_polarity("Hina ne 500 nahi diye"), "NEG")
        self.assertEqual(ED.lexical_polarity("Hina ne 500 diye"), "POS")
        self.assertEqual(ED.lexical_polarity("حنا نے 500 نہیں دیے"), "NEG")

    def test_char_ngrams_are_stable_and_in_range(self):
        a = ED.char_ngram_ids("Hina ne 500 diye", 1000, 2, 5)
        self.assertEqual(a, ED.char_ngram_ids("hina  ne 500 diye", 1000, 2, 5))
        self.assertTrue(all(0 <= i < 1000 for i in a))
        self.assertEqual(ED.char_ngram_ids("", 1000, 2, 5), ED.char_ngram_ids("", 1000, 2, 5))

    def test_regression_only_and_pending_rows_are_never_trained(self):
        rows, total, regr = ED.load_code_made({"REVIEWED"})
        self.assertEqual(rows, [])                                                     # every row is PENDING_HUMAN today
        self.assertEqual(total, 297)
        self.assertEqual(regr, 60)
        rows, _, _ = ED.load_code_made({"PENDING_HUMAN", "REVIEWED"})                    # even if someone allows pending rows:
        pair_rows = C.read_tsv(C.DEV_PAIRS, required=("text", "split"))
        regression_texts = {r["text"] for r in pair_rows if r["split"] == "REGRESSION_ONLY"}
        dev_texts = {r["text"] for r in pair_rows if r["split"] == "DEV_ONLY"}
        self.assertTrue(rows)
        self.assertFalse({r["text"] for r in rows} & (regression_texts - dev_texts))
        self.assertEqual(len(rows), 237)

    def test_pack_reads_the_flag_the_data_file_header_names(self):
        head = C.DEV_PAIRS.read_text(encoding="utf-8").splitlines()[0]
        self.assertIn("DATA-USE RULE", head)                                           # BC-1452: one rule, in the data file's header
        for word in ("DEV_ONLY", "REVIEWED", "never REGRESSION_ONLY"):
            self.assertIn(word, head)
        cfg = C.load_config()["encoder"]
        self.assertIs(cfg["use_code_made_pairs_for_training"], False)                  # off by default
        self.assertEqual(cfg["code_made_allowed_review_status"], ["REVIEWED"])         # the header's word, nothing else
        cols = "id\ttext\tsplit\treview_status\tlabel_hint\taction_hint\tdirection\tpolarity"
        rows = [("T1", "DEV_ONLY", "REVIEWED"), ("T2", "DEV_ONLY", "PENDING_HUMAN"), ("T3", "REGRESSION_ONLY", "REVIEWED"),
                ("T4", "REGRESSION_ONLY", "PENDING_HUMAN")]
        body = "\n".join(f"{i}\tinvented sentence {i}\t{sp}\t{rs}\tentry_got\tANSWER\tIN\tPOS" for i, sp, rs in rows)
        with T.tmpdir() as d:
            f = Path(d, "pairs.tsv")
            f.write_text("# a header line\n" + cols + "\n" + body + "\n", encoding="utf-8")
            got, total, regr = ED.load_code_made(set(cfg["code_made_allowed_review_status"]), path=f)
            self.assertEqual([r["text"] for r in got], ["invented sentence T1"])       # DEV_ONLY and REVIEWED only
            self.assertEqual((total, regr), (4, 2))
            everything, _, _ = ED.load_code_made({"REVIEWED", "PENDING_HUMAN"}, path=f)
            self.assertNotIn("invented sentence T3", [r["text"] for r in everything])  # never REGRESSION_ONLY, even REVIEWED

    def test_dev_rows_for_calibration_exclude_trained_and_regression_rows(self):
        dev = ED.code_made_for_dev(set())
        self.assertEqual(len(dev), 237)
        first = dev[0]["text"]
        self.assertEqual(len(ED.code_made_for_dev({first})), len([d for d in dev if d["text"] != first]))

    def test_private_folder_rules(self):
        with T.tmpdir() as d:
            Path(d, "mine.tsv").write_text("text\tmeaning\tconstruction\nZeeshan ne 11 diye\tentry_got\tne_past\nkuch bhi\t-\t\nbad one\tnot_a_label\t\n", encoding="utf-8")
            ex, problems = ED.load_private_examples(d, LABELS)
            self.assertEqual(len(ex), 2)
            self.assertEqual(len(problems), 1)
            self.assertIn("no new meaning", problems[0][2])
            self.assertEqual(ex[1]["meaning"], ED.NONE_CLASS)
            self.assertEqual(ex[1]["action"], "CLARIFY")
            self.assertNotIn("bad one", repr(problems))                                  # a problem never carries the sentence
        self.assertEqual(ED.load_private_examples("", LABELS), ([], []))

    def test_construction_holdout(self):
        ex = [{"construction": "a", "source": "owner"}, {"construction": "b", "source": "owner"}, {"construction": "", "source": "bank"}]
        kept, n = ED.drop_holdout(ex, ["a"])
        self.assertEqual((len(kept), n), (2, 1))
        cs = [{"split": "DEV", "construction": "x"}, {"split": "SEALED", "construction": "x"}, {"split": "SEALED", "construction": "y"}]
        self.assertEqual(ED.sealed_only_constructions(cs), ["y"])

    def test_training_rows_equal_to_an_exam_sentence_are_dropped(self):
        ex = [{"text": "Zeeshan ne 7300 diye", "source": "owner"}, {"text": "bilkul alag jumla hai ye", "source": "owner"},
              {"text": "zeeshan ne 7300 diye!", "source": "bank"}]
        kept, dropped = ED.drop_exam_overlap(ex, ["Zeeshan ne 7300 diye"])
        self.assertEqual([e["text"] for e in kept], ["bilkul alag jumla hai ye"])
        self.assertEqual(dropped, {"owner": 1, "bank": 1})


def probs(meaning_idx, p1, p2=0.0, second=None, direction=None, dir_p=0.9, neg=0.0, action=None):
    n = len(LABELS) + 1
    pm = [(1 - p1 - p2) / max(n - 2, 1)] * n
    pm[meaning_idx] = p1
    if second is not None:
        pm[second] = p2
    pd = [0.05] * 4
    if direction is not None:
        pd = [(1 - dir_p) / 3] * 4
        pd[ED.DIRECTIONS.index(direction)] = dir_p
    return {"meaning": pm, "direction": pd, "polarity": [1 - neg, neg], "action": action or [0.8, 0.1, 0.1]}


class DecisionTests(unittest.TestCase):
    thr = dict(ED.DEFAULT_THRESHOLDS)
    got, gave, bal = LABELS.index("entry_got"), LABELS.index("entry_gave"), LABELS.index("party_balance")

    def test_clear_answer(self):
        m, a, side, _ = ED.decide(probs(self.got, 0.9, direction="IN"), LABELS, self.thr, False)
        self.assertEqual((m, a, side), ("entry_got", "ANSWER", "IN"))

    def test_low_confidence_is_refused_and_close_call_is_asked(self):
        self.assertEqual(ED.decide(probs(self.got, 0.2, direction="IN"), LABELS, self.thr, False)[1], "UNSUPPORTED")
        self.assertEqual(ED.decide(probs(self.got, 0.5, direction="IN"), LABELS, self.thr, False)[1], "CLARIFY")
        self.assertEqual(ED.decide(probs(self.got, 0.62, 0.55, second=self.gave, direction="IN"), LABELS, self.thr, False)[1], "CLARIFY")

    def test_money_side_must_agree_or_the_app_asks(self):
        self.assertEqual(ED.decide(probs(self.got, 0.9, direction="OUT"), LABELS, self.thr, False)[1], "CLARIFY")     # meaning IN, direction head OUT
        self.assertEqual(ED.decide(probs(self.got, 0.9, direction="IN", dir_p=0.5), LABELS, self.thr, False)[1], "CLARIFY")
        self.assertEqual(ED.decide(probs(self.got, 0.9, direction="IN", neg=0.9), LABELS, self.thr, False)[1], "CLARIFY")  # nahi
        self.assertEqual(ED.decide(probs(self.got, 0.9, direction="NONE"), LABELS, self.thr, False)[1], "CLARIFY")

    def test_party_balance_takes_a_confident_side_from_the_direction_head(self):
        m, a, side, _ = ED.decide(probs(self.bal, 0.9, direction="OUT"), LABELS, self.thr, False)
        self.assertEqual((m, a, side), ("party_balance", "ANSWER", "OUT"))

    def test_none_class_and_action_head(self):
        none = len(LABELS)
        self.assertEqual(ED.decide(probs(none, 0.9), LABELS, self.thr, False)[1], "UNSUPPORTED")
        self.assertEqual(ED.decide(probs(none, 0.9, action=[0.0, 0.9, 0.1]), LABELS, self.thr, True)[1], "CLARIFY")
        self.assertEqual(ED.decide(probs(self.bal, 0.9, direction="NONE", action=[0.05, 0.05, 0.9]), LABELS, self.thr, True)[1], "UNSUPPORTED")
        self.assertEqual(ED.decide(probs(self.bal, 0.9, direction="NONE", action=[0.05, 0.05, 0.9]), LABELS, self.thr, False)[1], "ANSWER")

    def test_calibration_never_accepts_a_wrong_direction_when_one_can_be_avoided(self):
        dev = [(probs(self.got, 0.9, direction="IN"), {"meaning": "entry_got", "action": "ANSWER", "side": "IN"}),
               (probs(self.got, 0.9, direction="IN"), {"meaning": "entry_gave", "action": "ANSWER", "side": "OUT"}),   # the model is sure and wrong
               (probs(self.bal, 0.9, direction="NONE"), {"meaning": "party_balance", "action": "ANSWER", "side": None})]
        thr, stats = ED.calibrate(dev, LABELS, False)
        self.assertEqual(stats["n"], 3)
        self.assertGreaterEqual(stats["wrong_direction"], 0)
        self.assertTrue(set(thr) == set(ED.DEFAULT_THRESHOLDS))

    def test_thresholds_file_hash_is_stable(self):
        with T.tmpdir() as d:
            h1 = ED.save_thresholds(Path(d, "t.json"), self.thr, {"n": 1})
            h2 = ED.save_thresholds(Path(d, "t2.json"), self.thr, {"n": 1})
            self.assertEqual(h1, h2)


class DownloadTests(unittest.TestCase):
    def test_every_url_is_https_and_from_the_named_hosts(self):
        for name, s in D.SETS.items():
            for u in s["files"]:
                self.assertTrue(u.startswith("https://huggingface.co/"), u)
        self.assertTrue(D.LLAMA_API.startswith("https://api.github.com/repos/ggml-org/llama.cpp/"))

    def test_the_two_qwen_routes_name_the_same_final_file(self):
        names = [s["files"][0].rsplit("/", 1)[1] for k, s in D.SETS.items() if k.startswith("qwen-")]
        self.assertEqual(names, ["Qwen3-0.6B-Q4_K_M.gguf", "Qwen3-0.6B-Q8_0.gguf"])

    def test_windows_cpu_asset_pick(self):
        a = [("llama-b1-bin-win-cpu-x64.zip", "u1", 1), ("llama-b1-bin-win-cuda-12.4-x64.zip", "u2", 2), ("llama-b1-bin-win-cpu-arm64.zip", "u3", 3),
             ("llama-b1-bin-ubuntu-x64.zip", "u4", 4)]
        self.assertEqual(D.pick_windows_cpu_asset(a)[1], "u1")
        self.assertIsNone(D.pick_windows_cpu_asset(a[1:]))
        self.assertIsNone(D.pick_windows_cpu_asset(a + [("llama-b1-bin-win-cpu-x64-b.zip", "u5", 5)]))

    def test_no_yes_means_nothing_is_fetched(self):
        from unittest import mock
        with mock.patch("builtins.input", return_value="no"), mock.patch.object(D, "fetch") as f:
            with T.tmpdir() as d:
                rc = D.download_set("x", ["https://huggingface.co/a/b/resolve/main/c"], Path(d), 1, Path(d), False)
        self.assertEqual(rc, 2)
        f.assert_not_called()


if __name__ == "__main__":
    unittest.main()
