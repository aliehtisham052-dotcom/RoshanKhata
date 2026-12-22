#!/usr/bin/env python3
"""Planted faults for check_day_arithmetic.py (H3) and the Play Console table of check_data_flows.py (H5-12, H5-01)."""
import pathlib
import sys
import unittest

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import check_data_flows as flows
import check_day_arithmetic as day

ROOT = pathlib.Path(__file__).resolve().parent.parent


class DayArithmeticTest(unittest.TestCase):
    def test_self(self):
        day.self_test()

    def test_the_repository_has_no_new_line(self):
        self.assertEqual(day.problems(day.found(ROOT), day.LINES), [])


class DataFlowWordsTest(unittest.TestCase):
    def setUp(self):
        self.text = (ROOT / flows.CONSOLE).read_text(encoding="utf-8")
        self.rows = dict(l.split("\t", 1) for l in (ROOT / flows.TSV).read_text(encoding="utf-8").splitlines() if l)

    def test_console_table(self):
        self.assertEqual(flows.console_errors(self.text, set(self.rows)), [])
        self.assertTrue(flows.console_errors(self.text.replace("| UNKNOWN | - |", "| Yes | - |"), set(self.rows)))
        self.assertTrue(flows.console_errors(self.text.replace("| UNKNOWN | - |", "| UNKNOWN | 2026-12-22 |"), set(self.rows)))
        self.assertTrue(flows.console_errors(self.text, set()))

    def test_the_drive_copy_is_not_called_locked(self):
        way = (ROOT / "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/BackupProtection.kt").read_text(encoding="utf-8")
        if "DRIVE(true, false)" in way:
            self.assertTrue(self.rows["F01-drive"].split("\t")[6].startswith("NO "))


if __name__ == "__main__":
    unittest.main()
