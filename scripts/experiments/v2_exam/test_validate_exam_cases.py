#!/usr/bin/env python3
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import validate_exam_cases as v  # noqa: E402


def row(**kw):
    base = dict(id="C1", text="Kamran ne 500 diye", script="roman", expected_meaning="entry_got", expected_slots="party:Kamran;amount:500;side:IN",
                expected_action="ANSWER", candidates="-", risk="HIGH", writer="W01", family="F1", construction="ne_past", suite="PARAPHRASE100",
                pair_id="-", native_status="-", split="DEV")
    base.update(kw)
    return base


class Validate(unittest.TestCase):
    def problems(self, rows):
        return [p[1] for p in v.check(rows)]

    def test_a_good_row_passes(self):
        self.assertEqual([p for p in self.problems([row()]) if "sealed" not in p], [])

    def test_meaning_must_exist_in_the_label_map(self):
        self.assertTrue(any("label-map" in p for p in self.problems([row(expected_meaning="made_up")])))
        self.assertIn("entry_got", v.labels())

    def test_slot_must_be_a_mention_and_side_a_code(self):
        self.assertTrue(any("not a mention" in p for p in self.problems([row(expected_slots="party:Hina")])))
        self.assertTrue(any("side must be" in p for p in self.problems([row(expected_slots="side:in")])))

    def test_amount_and_date_are_mentions_by_value_names_by_span(self):
        spoken = row(text="Kamran ne paanch sau diye", expected_slots="party:Kamran;amount:500;side:IN")
        self.assertFalse(any("not a mention" in p for p in self.problems([spoken])))
        self.assertTrue(any("not a mention" in p for p in self.problems([row(text="Kamran ne paanch sau diye", expected_slots="party:Kamran;amount:600;side:IN")])))
        self.assertTrue(any("not a mention" in p for p in self.problems([row(text="Kamran ne 500 diye", expected_slots="party:kamraan;side:IN")])))
        self.assertFalse(any("not a mention" in p for p in self.problems([row(text="Hina ne paanch tareekh ko diye", expected_slots="party:Hina;date:5;side:IN")])))

    def test_clarify_needs_taps_and_unsupported_no_meaning(self):
        self.assertTrue(any("2 or 3" in p for p in self.problems([row(expected_action="CLARIFY", expected_meaning="-", candidates="party_balance")])))
        self.assertEqual([p for p in self.problems([row(expected_action="CLARIFY", expected_meaning="-", candidates="party_balance|to_get", suite="AMBIG40")]) if "2 or 3" in p], [])
        self.assertTrue(any("UNSUPPORTED needs" in p for p in self.problems([row(expected_action="UNSUPPORTED")])))

    def test_family_in_both_splits_and_pair_rules(self):
        rows = [row(id="A", split="DEV"), row(id="B", split="SEALED", writer="W02")]
        self.assertTrue(any("both DEV and SEALED" in p for p in self.problems(rows)))
        a = row(id="P1", suite="DIRECTION40", pair_id="PR1", expected_slots="party:Kamran;amount:500;side:IN", family="F2")
        b = row(id="P2", suite="DIRECTION40", pair_id="PR1", text="Kamran ko 500 diye", expected_meaning="entry_gave", expected_slots="party:Kamran;amount:500;side:OUT", family="F2")
        self.assertEqual([p for p in self.problems([a, b]) if "pair" in p], [])
        b2 = dict(b, expected_slots="party:Kamran;amount:500;side:IN")
        self.assertTrue(any("opposite side" in p for p in self.problems([a, b2])))

    def test_owner_rows_are_owner_written_and_others_are_not(self):
        self.assertTrue(any("written by OWNER" in p for p in self.problems([row(suite="OWNER160", writer="W01")])))
        self.assertTrue(any("other than the owner" in p for p in self.problems([row(writer="OWNER")])))

    def test_sealed_needs_writers_and_constructions_not_seen_in_dev(self):
        dev = [row(id=f"D{i}", family=f"FD{i}", writer="W01", split="DEV", construction="ne_past") for i in range(3)]
        sealed_bad = [row(id=f"S{i}", family=f"FS{i}", writer="W01", split="SEALED", construction="ne_past") for i in range(3)]
        msgs = self.problems(dev + sealed_bad)
        self.assertTrue(any("no dev case" in p for p in msgs))
        self.assertTrue(any("only in the sealed part" in p for p in msgs))
        sealed_ok = [row(id=f"S{i}", family=f"FS{i}", writer="W09", split="SEALED", construction=f"held_{i}") for i in range(3)]
        msgs = self.problems(dev + sealed_ok)
        self.assertFalse(any("no dev case" in p or "only in the sealed part" in p for p in msgs))


if __name__ == "__main__":
    unittest.main()
