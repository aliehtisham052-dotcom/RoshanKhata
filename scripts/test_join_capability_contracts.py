#!/usr/bin/env python3
"""Tests for join_capability_contracts.py on small invented registers.

Run: python3 -m unittest scripts/test_join_capability_contracts.py  (from the repo root)
or   python3 scripts/test_join_capability_contracts.py
"""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import join_capability_contracts as j  # noqa: E402


def cat(kind, subject, detail="", decision="", notes="", line=1):
    return {"kind": kind, "subject": subject, "detail": detail, "decision": decision,
            "notes": notes, "line": line}


def formula(fid, figure, function, tc, shown_on="", gate="REPORTS", line=2):
    return {"id": fid, "figure": figure, "function": function, "tables_columns": tc,
            "window": "all time", "left_out": "binned", "rounding": "", "gate": gate,
            "shown_on": shown_on, "confidence": "VERIFIED", "line": line}


def cap(kind, subject, strength, basis, proof="app/src/test/FooTest.kt", source="app/Foo.kt",
        gate="NONE", label=None, line=2):
    return {"kind": kind, "platform": "phone", "subject": subject, "label": label or subject,
            "gate": gate, "trade": "ALL", "strings": "1", "rendered": "en", "strength": strength,
            "proof": proof, "source": source, "basis": basis, "note": "", "line": line}


CATALOG = [
    cat("table", "parties"), cat("table", "sales"), cat("table", "products"),
    cat("table", "ghost_items"), cat("table", "audit_log"),
    cat("column", "parties.name", "String", "READ", "gate=NONE;screen=KhataActivity", 5),
    cat("column", "parties.qrToken", "String", "WITHHELD", "why=secret", 6),
    cat("column", "sales.grandTotal", "Long", "READ", "gate=REPORTS", 7),
    cat("column", "ghost_items.dose", "String", "READ", "screen=GhostActivity", 8),
    cat("column", "audit_log.action", "String", "READ", "screen=AuditActivity", 9),
    cat("profile", "currency", "String", "READ", "screen=BusinessSettingsActivity", 10),
    cat("tile", "nav_khata", "KhataActivity", "OPEN", "", 11),
]
FORMULAS = [
    formula("F01", "Net balance", "x/PartyTotals.kt::PartyTotals.of", "parties(name,isDeleted)",
            "app MainActivity.kt:1"),
    formula("F02", "Same as F01", "x/KhataDao.kt::foo", "same as F01", ""),
    formula("F03", "Sales total", "x/KhataDao.kt::salesTotalBetween", "sales(grandTotal)",
            "UnitScreenActivity"),
    formula("F04", "Stock", "x/Stock.kt::Stock.of", "products(x); sales(y)", ""),
    formula("F05", "Nothing named", "x/Odd.kt::odd", "typed by the user", ""),
]
MATRIX = [
    cap("phone-screen", "AboutActivity", "OPENS+PICTURE", "VERIFIED", source="app/MainActivity.kt"),
    cap("phone-screen", "KhataActivity", "OPENS", "VERIFIED"),
    cap("phone-screen", "AuditActivity", "UNIT", "INFERRED"),
    cap("phone-screen", "UnitScreenActivity", "UNIT", "VERIFIED", source="app/UnitScreenActivity.kt"),
    cap("phone-tile", "nav_khata", "UNIT", "VERIFIED", proof="app/androidTest/EveryScreenOpensTest.kt",
        source="app/MainActivity.kt"),
    cap("phone-screen", "MysteryActivity", "UNIT", "VERIFIED"),
]
CAP_MAP = dict(j.CAP_DOMAIN)
CAP_MAP.update({"UnitScreenActivity": "B"})


def build():
    return j.build_rows(CATALOG, FORMULAS, MATRIX, cap_map=CAP_MAP)


def by_field(rows, text):
    hits = [r for r in rows if text in r["figure_or_field"]]
    assert len(hits) == 1, (text, len(hits))
    return hits[0]


class StatusRule(unittest.TestCase):
    def test_verified_needs_formula_and_verified_unit(self):
        unit = cap("phone-screen", "X", "UNIT", "VERIFIED")
        self.assertEqual(j.status_of(["F01"], [unit]), "VERIFIED")
        self.assertEqual(j.status_of(["F01"], [cap("a", "X", "UNIT+PICTURE", "VERIFIED")]), "VERIFIED")

    def test_open_or_picture_proof_is_never_verified(self):
        for strength in ("OPENS", "PICTURE", "OPENS+PICTURE", "PARTIAL", "REFERENCED"):
            self.assertEqual(j.status_of(["F01"], [cap("phone-screen", "X", strength, "VERIFIED")]),
                             "PARTIAL", strength)

    def test_unit_label_on_an_open_only_test_is_not_verified(self):
        for f in ("EveryScreenOpensTest.kt", "MoreEntriesOpenTest.kt", "HomeTilesFitTest.kt"):
            r = cap("phone-screen", "X", "UNIT", "VERIFIED", proof="app/androidTest/" + f)
            self.assertEqual(j.status_of(["F01"], [r]), "PARTIAL", f)

    def test_tile_and_more_rows_never_prove_a_figure(self):
        for kind in ("phone-tile", "phone-more"):
            r = cap(kind, "X", "UNIT", "VERIFIED")
            self.assertEqual(j.status_of(["F01"], [r]), "PARTIAL", kind)

    def test_inferred_unit_row_does_not_verify(self):
        self.assertEqual(j.status_of(["F01"], [cap("phone-screen", "X", "UNIT", "INFERRED")]), "PARTIAL")

    def test_formula_only_is_partial(self):
        self.assertEqual(j.status_of(["F01"], []), "PARTIAL")

    def test_matrix_only(self):
        self.assertEqual(j.status_of([], [cap("a", "X", "UNIT", "INFERRED")]), "INFERRED")
        self.assertEqual(j.status_of([], [cap("a", "X", "UNIT", "INFERRED"),
                                          cap("a", "Y", "UNIT", "INFERRED")]), "INFERRED")
        self.assertEqual(j.status_of([], [cap("a", "X", "UNIT", "VERIFIED")]), "PARTIAL")
        self.assertEqual(j.status_of([], [cap("a", "X", "UNIT", "VERIFIED"),
                                          cap("a", "Y", "UNIT", "INFERRED")]), "PARTIAL")

    def test_nothing_is_not_available(self):
        self.assertEqual(j.status_of([], []), "NOT_AVAILABLE")


class FigureTests(unittest.TestCase):
    """docs/figure-tests.tsv (Marhala 5B): a formula with a figure test is VERIFIED; no file, no change."""

    def test_a_formula_with_a_figure_test_is_verified_only_on_its_own_row(self):
        plain = build()
        marked = j.build_rows(CATALOG, FORMULAS, MATRIX, cap_map=CAP_MAP, figure_tests={"F01": ["FooTest#bar"]})
        a = by_field(marked, "(F01)")
        self.assertEqual(a["status"], "VERIFIED")
        self.assertIn("figure test: FooTest#bar", a["screen_or_proof"])
        self.assertEqual([r["status"] for r in plain if "(F01)" not in r["figure_or_field"]],
                         [r["status"] for r in marked if "(F01)" not in r["figure_or_field"]])

    def test_the_register_is_read_and_a_missing_file_is_empty(self):
        import tempfile
        self.assertEqual(j.parse_figure_tests("/nonexistent/figure-tests.tsv"), {})
        with tempfile.TemporaryDirectory() as d:
            path = os.path.join(d, "figure-tests.tsv")
            with open(path, "w", encoding="utf-8") as fh:
                fh.write("formula_id\ttest\tchecked\nF07\tAFigureTest#one\tread\nF07\tAFigureTest#two\tread\n")
            self.assertEqual(j.parse_figure_tests(path), {"F07": ["AFigureTest#one", "AFigureTest#two"]})


class Mapping(unittest.TestCase):
    def setUp(self):
        self.rows = build()

    def test_column_domain_by_table(self):
        self.assertEqual(by_field(self.rows, "parties.name")["domain"], "A")
        self.assertEqual(by_field(self.rows, "sales.grandTotal")["domain"], "B")
        self.assertEqual(by_field(self.rows, "audit_log.action")["domain"], "O")

    def test_table_without_plan_domain_is_unmapped_not_guessed(self):
        r = by_field(self.rows, "ghost_items.dose")
        self.assertEqual(r["domain"], j.UNMAPPED)
        self.assertTrue(r["contract_id"].startswith("UNMAPPED-"))
        self.assertIn("no domain in the plan", r["domain_basis"])

    def test_withheld_decision_is_carried(self):
        self.assertEqual(by_field(self.rows, "parties.qrToken")["catalog_decision"], "WITHHELD")

    def test_profile_fields_go_to_settings(self):
        self.assertEqual(by_field(self.rows, "profile.currency")["domain"], "M")

    def test_formula_domain_by_function_file_then_table_then_unmapped(self):
        self.assertEqual(by_field(self.rows, "(F01)")["domain"], "A")      # PartyTotals.kt
        self.assertEqual(by_field(self.rows, "(F04)")["domain"], "D")      # Stock.kt over sales
        self.assertEqual(by_field(self.rows, "(F05)")["domain"], j.UNMAPPED)
        self.assertEqual(by_field(self.rows, "(F03)")["domain"], "B")      # sales table

    def test_same_as_reference_is_followed(self):
        r = by_field(self.rows, "(F02)")
        self.assertEqual(r["domain"], "A")                                 # via F01's tables

    def test_capability_domain_and_unknown_subject(self):
        self.assertEqual(by_field(self.rows, "(AuditActivity)")["domain"], "O")
        self.assertEqual(by_field(self.rows, "(MysteryActivity)")["domain"], j.UNMAPPED)
        self.assertEqual(by_field(self.rows, "(AboutActivity)")["domain"], j.UNMAPPED)  # infra
        self.assertIn("no single plan domain", by_field(self.rows, "(AboutActivity)")["domain_basis"])

    def test_tile_takes_its_targets_domain(self):
        r = by_field(self.rows, "(nav_khata)")
        self.assertEqual(r["domain"], "A")

    def test_contract_ids_run_per_domain_and_are_unique(self):
        ids = [r["contract_id"] for r in self.rows]
        self.assertEqual(len(ids), len(set(ids)))
        a = [r["contract_id"] for r in self.rows if r["domain"] == "A"]
        self.assertEqual(a, ["A-%03d" % i for i in range(1, len(a) + 1)])

    def test_every_source_row_lands_somewhere(self):
        n_cols = len([c for c in CATALOG if c["kind"] in ("column", "profile")])
        self.assertEqual(len(self.rows), n_cols + len(FORMULAS) + len(MATRIX))


class Linking(unittest.TestCase):
    def setUp(self):
        self.rows = build()

    def test_explicit_column_links_formula(self):
        r = by_field(self.rows, "sales.grandTotal")
        self.assertEqual(r["formula_id"], "F03")
        self.assertEqual(r["status"], "PARTIAL")

    def test_table_level_mention_is_noted_but_not_counted(self):
        r = by_field(self.rows, "parties.qrToken")
        self.assertEqual(r["formula_id"], "")
        self.assertIn("table-level only", r["source_rows"])
        self.assertEqual(r["status"], "NOT_AVAILABLE")

    def test_column_gets_its_screens_matrix_row(self):
        r = by_field(self.rows, "audit_log.action")
        self.assertIn("AuditActivity UNIT INFERRED", r["screen_or_proof"])
        self.assertEqual(r["status"], "INFERRED")

    def test_formula_links_matrix_by_shown_on_file_and_activity(self):
        self.assertIn("MainActivity", by_field(self.rows, "(F01)")["screen_or_proof"])
        self.assertIn("UnitScreenActivity UNIT VERIFIED", by_field(self.rows, "(F03)")["screen_or_proof"])

    def test_formula_with_verified_unit_proof_is_verified(self):
        self.assertEqual(by_field(self.rows, "(F03)")["status"], "VERIFIED")

    def test_formula_with_only_open_proof_is_partial(self):
        self.assertEqual(by_field(self.rows, "(F01)")["status"], "PARTIAL")

    def test_nav_rows_are_not_linked_to_formulas(self):
        # nav_khata (tile, source MainActivity.kt) must not be pulled in by F01's shown_on
        self.assertNotIn("nav_khata", by_field(self.rows, "(F01)")["source_rows"])

    def test_decision_of_formula_comes_from_explicit_columns(self):
        self.assertEqual(by_field(self.rows, "(F03)")["catalog_decision"], "READ")
        self.assertEqual(by_field(self.rows, "(F05)")["catalog_decision"], "")


class Output(unittest.TestCase):
    def test_columns_and_tsv(self):
        import tempfile
        rows = build()
        with tempfile.TemporaryDirectory() as d:
            p = os.path.join(d, "out.tsv")
            j.write_tsv(rows, p)
            with open(p, encoding="utf-8") as fh:
                lines = fh.read().split("\n")
        self.assertEqual(lines[0].split("\t"), j.COLUMNS)
        for ln in lines[1:]:
            if ln:
                self.assertEqual(len(ln.split("\t")), len(j.COLUMNS))


if __name__ == "__main__":
    unittest.main()
