"""Smoke test of contender 3 with a TINY random BERT built on the spot (no download, no network): proves that train, calibrate and predict
run end to end, that the files and the report are written, and that the data rules hold. It says nothing about accuracy.
Skipped when torch or transformers is not installed (the laptop has them; this machine's unit-test run may not)."""
import json
import os
import sys
import unittest
from pathlib import Path

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import testkit as T
import v2b_common as C

try:
    import torch
    import transformers
    HAVE = True
except Exception:
    HAVE = False


@unittest.skipUnless(HAVE, "torch/transformers not installed")
class EncoderSmoke(unittest.TestCase):
    def test_train_calibrate_predict(self):
        import contender_encoder as E
        with T.tmpdir() as d:
            d = Path(d)
            exam = d / "exam.tsv"
            T.write_exam(exam)
            chars = sorted({ch for l in C.BANK.read_text(encoding="utf-8").splitlines() for ch in l.lower()} | set("abcdefghijklmnopqrstuvwxyz0123456789 "))
            chars = [c for c in chars if c.strip() and c != "\t"]
            vocab = ["[PAD]", "[UNK]", "[CLS]", "[SEP]", "[MASK]"] + chars + ["##" + c for c in chars]
            mdir = d / "tiny"
            mdir.mkdir()
            (mdir / "vocab.txt").write_text("\n".join(vocab), encoding="utf-8")
            tok = transformers.BertTokenizerFast(vocab_file=str(mdir / "vocab.txt"), do_lower_case=True)
            tok.save_pretrained(str(mdir))
            transformers.BertModel(transformers.BertConfig(vocab_size=len(vocab), hidden_size=32, num_hidden_layers=2, num_attention_heads=2,
                                                           intermediate_size=64, max_position_embeddings=64)).save_pretrained(str(mdir))
            (mdir / "README.md").write_text("---\nlicense: apache-2.0\n---\n", encoding="utf-8")
            cfg = C.load_config()
            cfg["paths"].update({"out_dir": str(d / "out"), "private_train_dir": ""})
            cfg["encoder"].update({"model_dir": str(mdir), "epochs": 1, "batch_size": 32, "max_len": 24, "max_train_rows": 700, "char_buckets": 2048,
                                   "char_dim": 8, "thresholds_file": str(d / "out" / "thr.json"), "threads": 2})
            cfgf = d / "cfg.json"
            cfgf.write_text(json.dumps(cfg), encoding="utf-8")
            pred = d / "pred.tsv"
            rc = E.main(["all", "--exam", str(exam), "--out", str(pred), "--config", str(cfgf), "--yes"])
            self.assertEqual(rc, 0)
            rows = C.read_predictions(pred)
            self.assertEqual(set(rows), {c["id"] for c in T.invented_exam()})
            self.assertTrue(all(r["action"] in C.ACTIONS for r in rows.values()))
            self.assertTrue(all(r["latency_ms"] != "" for r in rows.values()))
            meta = C.read_meta(pred)
            self.assertGreater(meta["model_size_bytes"], 10_000)
            self.assertIn("apache-2.0", meta["licence"])
            rep = json.loads((d / "out" / "encoder" / "train_report.json").read_text(encoding="utf-8"))
            self.assertEqual(rep["code_made"]["trainable"], 0)                          # code-made rows stay out of training by default
            self.assertEqual(rep["sources"]["owner"], 0)
            thr = json.loads((d / "out" / "thr.json").read_text(encoding="utf-8"))
            self.assertGreaterEqual(thr["exam_dev_cases"], 2)
            self.assertEqual(thr["code_made_dev_rows"], 237)

    def test_refuses_to_train_without_the_recheck(self):
        import contender_encoder as E
        from unittest import mock
        with mock.patch("builtins.input", return_value="no"):
            self.assertEqual(E.train(C.load_config(), [], yes=False), 2)


if __name__ == "__main__":
    unittest.main()
