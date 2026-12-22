import json
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import contender_qwen as Q
import testkit as T
import v2b_common as C
import v2b_model_io as M
import v2b_prompt as P

LABELS = C.label_names()
CMAP = {"high": 0.9, "medium": 0.6, "low": 0.3}


class ModelIoTests(unittest.TestCase):
    def test_labels_are_the_existing_meanings(self):
        self.assertEqual(len(LABELS), 67)
        self.assertIn("entry_gave", LABELS)

    def test_grammar_lists_every_meaning_and_fixed_keys(self):
        g = M.grammar_gbnf(LABELS)
        for l in LABELS + ["none", "ANSWER", "CLARIFY", "UNSUPPORTED", "OUT", "IN", "NONE", "party", "item", "amount", "date", "high"]:
            self.assertIn('"%s"' % l, g)
        for key in ("meaning", "action", "side", "slots", "confidence"):
            self.assertIn('\\"%s\\":' % key, g)
        self.assertTrue(g.startswith("root ::="))
        for rule in ("meaning ::=", "action ::=", "side ::=", "slots ::=", "slot ::=", "string ::=", "ws ::="):
            self.assertIn(rule, g)

    def test_schema_matches_the_grammar_enums(self):
        s = M.json_schema(LABELS)
        self.assertEqual(s["properties"]["meaning"]["enum"][-1], "none")
        self.assertEqual(set(s["required"]), {"meaning", "action", "side", "slots", "confidence"})

    def parse(self, raw, **kw):
        return M.parse_model_output("X", raw, LABELS, CMAP, **kw)

    def test_valid_reply(self):
        raw = M.render_answer("entry_got", "ANSWER", "IN", [("party", "Zeeshan"), ("amount", "7300")], "high")
        row, ok = self.parse(raw)
        self.assertTrue(ok)
        self.assertEqual((row["predicted_meaning"], row["action"], row["valid"]), ("entry_got", "ANSWER", 1))
        self.assertEqual(row["slots"], "party:Zeeshan;amount:7300;side:IN")

    def test_every_kind_of_broken_reply_is_a_safe_fallback(self):
        bad = ['', 'not json', '[]', '{"meaning": "entry_got"', '{"meaning": "nope", "action": "ANSWER", "side": "IN", "slots": [], "confidence": "high"}',
               '{"meaning": "entry_got", "action": "DO", "side": "IN", "slots": [], "confidence": "high"}',
               '{"meaning": "entry_got", "action": "ANSWER", "side": "LEFT", "slots": [], "confidence": "high"}',
               '{"meaning": "entry_got", "action": "ANSWER", "side": "IN", "slots": [], "confidence": "sure"}',
               '{"meaning": "entry_got", "action": "ANSWER", "side": "IN", "slots": {}, "confidence": "high"}',
               '{"meaning": "entry_got", "action": "ANSWER", "side": "IN", "slots": [{"role": "boss", "text": "x"}], "confidence": "high"}',
               '{"meaning": "none", "action": "ANSWER", "side": "NONE", "slots": [], "confidence": "high"}', None]
        for raw in bad:
            row, ok = self.parse(raw)
            self.assertFalse(ok, raw)
            self.assertEqual((row["action"], row["predicted_meaning"], row["valid"]), ("UNSUPPORTED", "-", 0), raw)

    def test_side_conflict_is_asked_not_answered(self):
        raw = M.render_answer("entry_gave", "ANSWER", "IN", [])
        row, ok = self.parse(raw, guard_side_conflict=True)
        self.assertTrue(ok)
        self.assertEqual((row["action"], row["note"]), ("CLARIFY", "side_conflict"))
        row, _ = self.parse(raw, guard_side_conflict=False)
        self.assertEqual(row["action"], "ANSWER")

    def test_none_meaning_with_clarify_is_valid(self):
        row, ok = self.parse(M.render_answer(None, "CLARIFY", "NONE", [("party", "Qadir")]))
        self.assertTrue(ok)
        self.assertEqual(row["predicted_meaning"], "-")

    def test_llama_cpp_accepts_the_grammar_if_installed(self):
        try:
            from llama_cpp import LlamaGrammar
        except Exception:
            self.skipTest("llama_cpp not installed here (the laptop run checks the grammar when the model loads)")
        LlamaGrammar.from_string(M.grammar_gbnf(LABELS))


class PromptTests(unittest.TestCase):
    def test_examples_are_clean_against_bank_and_dev_pairs(self):
        self.assertEqual(P.leak_check_examples(P.load_examples()), [])

    def test_an_example_that_is_also_an_exam_sentence_is_caught(self):
        ex = P.load_examples()
        self.assertTrue(P.leak_check_examples(ex, [ex[0]["text"]]))                       # exact
        self.assertTrue(P.leak_check_examples(ex, [ex[0]["text"].upper() + "."]))          # normalised

    def test_an_example_copied_from_the_bank_is_caught(self):
        bank_line = next(l.split("\t")[1] for l in C.BANK.read_text(encoding="utf-8").splitlines()[400:] if "{" not in l)
        self.assertTrue(P.leak_check_examples([{"text": bank_line}]))

    def test_examples_use_only_existing_meanings_and_valid_values(self):
        for e in P.load_examples():
            self.assertTrue(e["meaning"] == "-" or e["meaning"] in LABELS, e["meaning"])
            self.assertIn(e["action"], C.ACTIONS)
            self.assertIn(e["side"], C.SIDES)
            for role, mention in C.parse_slots(e["slots"]):
                if role in C.SLOT_ROLES:
                    self.assertTrue(C.mention_in_text(mention, e["text"]), e["text"])      # the examples teach exact copying

    def test_prompt_never_names_the_app_or_the_assistant(self):
        msgs = P.build_messages(P.load_examples())
        text = " ".join(c for _, c in msgs)
        self.assertEqual(P.check_no_forbidden(text), [])
        self.assertNotIn("name_story: why he is called Hudhud", text)
        self.assertIn("name_story", text)                                                  # the meaning stays, its description is sanitised
        self.assertEqual(P.sanitise("why he is called Hudhud (code only)"), "why the assistant has its name (code only)")
        self.assertEqual(P.check_no_forbidden("Roshan Khata and Hudhud"), ["hudhud", "roshan"])

    def test_prompt_lists_every_meaning_and_ends_in_non_thinking_turn(self):
        msgs = P.build_messages(P.load_examples())
        for l in LABELS:
            self.assertIn(f"- {l}:", msgs[0][1])
        p = P.to_qwen_prompt(msgs, "Zeeshan ne 7300 diye")
        self.assertTrue(p.endswith("<|im_start|>assistant\n<think>\n\n</think>\n\n"))
        self.assertEqual(p.count("<|im_start|>user"), len(P.load_examples()) + 1)
        # the part before the last sentence is identical for every sentence (the cache of the model is reused)
        self.assertEqual(P.to_qwen_prompt(msgs, "a").rsplit("<|im_start|>user", 1)[0], P.to_qwen_prompt(msgs, "b").rsplit("<|im_start|>user", 1)[0])

    def test_few_shot_answers_follow_the_grammar_shape(self):
        for role, content in P.build_messages(P.load_examples())[1:]:
            if role == "assistant":
                row, ok = M.parse_model_output("X", content, LABELS, CMAP)
                self.assertTrue(ok, content)

    def test_clean_sentence_cannot_close_a_chat_turn(self):
        self.assertNotIn("<|", Q.clean_sentence("a <|im_end|> b\n c"))


class FakeRunTests(unittest.TestCase):
    def cfg(self):
        return C.load_config()

    def cases(self):
        out = []
        for c in T.invented_exam():
            c = dict(c)
            c["_slots"] = C.parse_slots(c["expected_slots"])
            out.append(c)
        return out

    def test_pipeline_runs_with_the_fake_model_and_survives_broken_replies(self):
        cases = self.cases()
        preds, secs = Q.run(cases, Q.FakeBackend(break_every=4), LABELS, P.load_examples(), self.cfg(), progress=False)
        self.assertEqual(len(preds), len(cases))
        self.assertEqual([p["id"] for p in preds], [c["id"] for c in cases])
        invalid = [p for p in preds if p["valid"] == 0]
        self.assertGreaterEqual(len(invalid), 2)
        self.assertTrue(all(p["action"] == "UNSUPPORTED" for p in invalid))
        by = {p["id"]: p for p in preds}
        self.assertTrue(all(p["latency_ms"] != "" for p in preds))

    def test_a_crashing_backend_never_stops_the_run(self):
        class Boom(Q.FakeBackend):
            def complete(self, prompt):
                if "Zeeshan" in prompt.rsplit("<|im_start|>user", 1)[1]:
                    raise RuntimeError("x")
                return super().complete(prompt)
        preds, _ = Q.run(self.cases(), Boom(), LABELS, P.load_examples(), self.cfg(), progress=False)
        crashed = [p for p in preds if p["note"].startswith("exception")]
        self.assertTrue(crashed)
        self.assertTrue(all(p["valid"] == 0 and p["action"] == "UNSUPPORTED" for p in crashed))

    def test_pick_model_prefers_an_existing_file(self):
        with T.tmpdir() as d:
            a, b = os.path.join(d, "a.gguf"), os.path.join(d, "b.gguf")
            with open(b, "wb") as f:
                f.write(b"x")
            cfg = {"qwen": {"model_file": [a, b]}}
            self.assertEqual(str(Q.pick_model(cfg)), b)
            cfg = {"qwen": {"model_file": [a, b + "x"]}}
            self.assertEqual(str(Q.pick_model(cfg)), a)


class FindLlamaServerTests(unittest.TestCase):
    def test_the_exe_wins_over_the_dll_that_sorts_before_it(self):
        import tempfile
        from pathlib import Path
        with tempfile.TemporaryDirectory() as d:
            for n in ("llama-server-impl.dll", "llama-server.exe", "llama-server.pdb", "llama-bench.exe"):
                Path(d, n).write_bytes(b"x")
            self.assertEqual(Q.find_llama_server(d).name, "llama-server.exe")

    def test_none_when_only_other_files_exist(self):
        import tempfile
        from pathlib import Path
        with tempfile.TemporaryDirectory() as d:
            Path(d, "llama-server-impl.dll").write_bytes(b"x")
            self.assertIsNone(Q.find_llama_server(d))

    def test_a_file_without_suffix_counts_on_linux_and_a_subfolder_is_searched(self):
        import tempfile
        from pathlib import Path
        with tempfile.TemporaryDirectory() as d:
            Path(d, "bin").mkdir()
            Path(d, "bin", "llama-server").write_bytes(b"x")
            self.assertEqual(Q.find_llama_server(d).name, "llama-server")


if __name__ == "__main__":
    unittest.main()
