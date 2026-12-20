"""Contender 2b (20 Dec 2026): untrained Qwen3.5-0.8B beside Qwen3-0.6B. Config, download list and section merge; no model, no network."""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import json
import unittest
from pathlib import Path

import contender_qwen as Q
import download_models as D
import run_all as R
import v2b_common as C


class Qwen35(unittest.TestCase):
    def cfg(self):
        return C.load_config(None)

    def test_the_second_qwen_is_a_contender_with_its_own_file_and_port(self):
        self.assertIn("qwen35", R.CONTENDERS)
        cfg = self.cfg()
        self.assertTrue(cfg["qwen35"]["model_file"][0].endswith("Qwen3.5-0.8B-IQ4_XS.gguf"))
        self.assertNotEqual(cfg["qwen35"]["server_port"], cfg["qwen"]["server_port"])
        self.assertEqual(cfg["qwen35"]["backend"], "llama_server")      # a new architecture: the server of a recent llama.cpp

    def test_its_file_fits_the_size_cap_of_the_gate(self):
        cfg = self.cfg()
        entry = D.SETS["qwen35-iq4xs-unsloth"]
        self.assertLessEqual(entry["approx_mb"], cfg["gate"]["device_targets"]["model_size_cap_mb"])
        self.assertTrue(entry["files"][0].endswith("Qwen3.5-0.8B-IQ4_XS.gguf"))
        self.assertTrue(entry["dest"].endswith("Qwen3.5-0.8B-GGUF-unsloth"))
        self.assertTrue(cfg["qwen35"]["model_file"][0].startswith(entry["dest"]))

    def test_the_section_replaces_only_its_own_keys(self):
        cfg = self.cfg()
        merged = {**cfg["qwen"], **{k: v for k, v in cfg["qwen35"].items() if not k.startswith("_")}}
        self.assertEqual(merged["examples_file"], cfg["qwen"]["examples_file"])   # the same prompt examples
        self.assertEqual(merged["max_tokens"], cfg["qwen"]["max_tokens"])
        self.assertEqual(merged["temperature"], 0.0)
        self.assertEqual(merged["model_file"], cfg["qwen35"]["model_file"])
        self.assertNotIn("_comment", merged)

    def test_the_prompt_is_the_qwen35_non_thinking_one(self):
        # chat_template.jinja of Qwen/Qwen3.5-0.8B (read 20 Dec 2026): thinking off (and unset) opens "<think>\n\n</think>\n\n" after the assistant tag
        p = Q.to_qwen_prompt([("system", "s")], "salaam")
        self.assertTrue(p.endswith("<|im_start|>assistant\n<think>\n\n</think>\n\n"))


if __name__ == "__main__":
    unittest.main()
