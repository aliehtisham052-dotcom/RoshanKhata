#!/usr/bin/env python3
"""Tests of the bank provenance sidecar (docs/bank-provenance.tsv, master plan v2 track B)."""
import hashlib
import re
import sys
import unittest
from collections import Counter
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(HERE))
import make_bank_provenance as mp  # noqa: E402

BANK = ROOT / mp.BANK_REL
SIDE = mp.OUT


def sidecar():
    lines = SIDE.read_text(encoding="utf-8").splitlines()
    head = [l for l in lines if l.startswith("#")]
    rows = [l.split("\t") for l in lines if not l.startswith("#")]
    return head, rows[0], rows[1:]


class Sidecar(unittest.TestCase):
    def test_one_row_per_bank_row_in_order_with_matching_hash_and_label(self):
        bank = [l.split("\t", 1) for l in BANK.read_text(encoding="utf-8").splitlines()]
        _, cols, rows = sidecar()
        self.assertEqual(cols, mp.HEADER)
        self.assertEqual(len(rows), len(bank))
        for i, (row, (label, text)) in enumerate(zip(rows, bank), 1):
            self.assertEqual(len(row), 6, row)
            self.assertEqual(int(row[0]), i)
            self.assertEqual(row[2], label.strip())
            self.assertEqual(row[1], hashlib.sha256(f"{label.strip()}\t{' '.join(text.split())}".encode()).hexdigest()[:16])

    def test_header_states_the_unknown_count_and_it_is_true(self):
        head, _, rows = sidecar()
        unknown = sum(1 for r in rows if r[3] == "UNKNOWN")
        line = next(l for l in head if l.startswith("# Rows:"))
        self.assertIn(f"UNKNOWN: {unknown} (", line)
        self.assertIn(f"Rows: {len(rows)}.", line)
        pools = Counter(r[3] for r in rows)
        self.assertTrue(set(pools) <= {"GENERATOR_SCRIPT", "AI_AGENT_POOL", "OWNER", "UNKNOWN"})
        self.assertEqual(pools.get("GENERATOR_SCRIPT", 0), 0)   # the generator assembles, it writes no sentence
        self.assertEqual(pools.get("OWNER", 0), 0)              # no repository file records an owner-written bank line
        self.assertGreater(unknown, 0)                          # honest: some rows have no authorship record

    def test_unknown_is_never_guessed(self):
        _, _, rows = sidecar()
        for r in rows:
            if r[3] == "UNKNOWN":
                self.assertIn("authorship_not_recorded", r[5])
                self.assertNotEqual(r[4], "40311afd")
            else:
                self.assertNotIn("authorship_not_recorded", r[5])

    def test_no_sentence_text_is_stored(self):
        bank = [l.split("\t", 1)[1].strip() for l in BANK.read_text(encoding="utf-8").splitlines()]
        body = "\n".join(l for l in SIDE.read_text(encoding="utf-8").splitlines() if not l.startswith("#"))
        sample = [t for t in bank[::97] if len(t) > 12]
        self.assertTrue(sample)
        for t in sample:
            self.assertNotIn(t, body)
        self.assertIsNone(re.search(r"[\u0600-\u06FF\u0900-\u097F]", body))

    def test_first_commit_is_a_commit_that_touched_the_bank(self):
        _, _, rows = sidecar()
        commits = {c[:8] for c in mp.git("log", "--format=%H", "--", mp.BANK_REL).split()}
        self.assertTrue({r[4] for r in rows} <= commits)

    def test_sidecar_is_current(self):
        rows, pools = mp.build()
        self.assertEqual(mp.render(rows, pools), SIDE.read_text(encoding="utf-8"), "run make_bank_provenance.py")

    def test_no_pool_sentence_is_in_the_bank(self):
        _, pools = mp.build()
        for name, (n, hit) in pools.items():
            self.assertEqual(hit, 0, name)


if __name__ == "__main__":
    unittest.main()
