"""Static checks of the promises in the README: the pack sends nothing out, reads no sealed or private path of the project, and carries no real data."""
import os
import re
import sys
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent
PY = [p for p in HERE.glob("*.py") if not p.name.startswith("test_")]
NETWORK = re.compile(r"\b(urllib\.request|urlopen|http\.client|socket\.|requests\.|httpx|aiohttp|ftplib|smtplib|webbrowser)\b")


class Privacy(unittest.TestCase):
    def test_only_the_download_step_and_the_loopback_server_touch_a_network(self):
        offenders = []
        for p in PY:
            if NETWORK.search(p.read_text(encoding="utf-8")) and p.name not in ("download_models.py", "contender_qwen.py"):
                offenders.append(p.name)
        self.assertEqual(offenders, [])

    def test_the_qwen_adapter_talks_to_127_0_0_1_only(self):
        txt = (HERE / "contender_qwen.py").read_text(encoding="utf-8")
        for url in re.findall(r"https?://[^\s\"'/]+", txt):
            self.assertTrue(url.startswith("http://127.0.0.1"), url)
        self.assertIn('"--host", "127.0.0.1"', txt)

    def test_download_step_has_a_pause_and_names_every_url(self):
        txt = (HERE / "download_models.py").read_text(encoding="utf-8")
        self.assertIn("ask_yes", txt)
        for url in re.findall(r"https?://[^\s\"'),]+", txt):
            self.assertTrue(url.startswith(("https://huggingface.co", "https://api.github.com/repos/ggml-org/llama.cpp", "https://github.com/ggml-org",
                                            "https://pypi.org", "https://abetlen")), url)
        self.assertNotIn("Authorization", txt)
        self.assertNotIn("Bearer", txt)
        self.assertNotIn("cookie", txt.lower().replace("no cookie", ""))

    def test_no_sealed_or_owner_private_path_is_named(self):
        for p in list(HERE.glob("*")):
            if p.is_file() and p.suffix in (".py", ".md", ".json", ".sh", ".bat", ".kt", ".tsv", ".txt"):
                if p.name == "test_privacy.py":
                    continue
                t = p.read_text(encoding="utf-8", errors="replace")
                self.assertNotIn("owner-dev", t, p.name)
                self.assertNotIn("/home/claude/work", t, p.name)

    def test_no_phone_number_email_or_key_in_the_pack(self):
        for p in HERE.glob("*"):
            if p.is_file() and p.suffix in (".py", ".md", ".json", ".sh", ".bat", ".kt", ".tsv", ".txt") and p.name != "test_privacy.py":
                t = p.read_text(encoding="utf-8", errors="replace")
                self.assertIsNone(re.search(r"\b0[3][0-9]{2}[- ]?[0-9]{7}\b", t), p.name)
                self.assertIsNone(re.search(r"[\w.]+@[\w.]+\.[a-z]{2,}", t), p.name)
                self.assertIsNone(re.search(r"\b(hf_[A-Za-z0-9]{20,}|ghp_[A-Za-z0-9]{20,}|AIza[0-9A-Za-z_-]{20,})\b", t), p.name)

    def test_default_config_carries_no_exam_or_private_path(self):
        import json
        cfg = json.loads((HERE / "config.json").read_text(encoding="utf-8"))
        self.assertEqual(cfg["paths"]["exam_files"], [])
        self.assertEqual(cfg["paths"]["private_train_dir"], "")

    def test_local_files_are_git_ignored(self):
        ig = (HERE / ".gitignore").read_text(encoding="utf-8").split()
        for x in ("out/", "models/", "private/", "config.local.json"):
            self.assertIn(x, ig)

    def test_encoder_runs_offline(self):
        txt = (HERE / "contender_encoder.py").read_text(encoding="utf-8")
        self.assertIn('HF_HUB_OFFLINE", "1"', txt)
        self.assertEqual(txt.count("local_files_only=True") >= 3, True)


if __name__ == "__main__":
    unittest.main()
