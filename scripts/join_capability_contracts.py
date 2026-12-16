#!/usr/bin/env python3
"""Join the three registers into one draft contract register (Marhala 5B prep, plan step 17).

Reads (read-only):
  shared/hudhud/catalog/catalog.tsv   what the app has and what Hudhud does with each column
  docs/formula-book.tsv               69 figures, their DAO/function, window, left-out, gate
  docs/capability-matrix.tsv          what each screen/tile/window/document proves

Writes docs/capability-contracts.tsv, one row per figure (formula), per catalog column
(plus the business-profile fields) and per capability row, each tagged with a business
DOMAIN A..Q. Nothing is guessed: a row that no rule maps goes to domain UNMAPPED, with
the reason in the domain_basis column.

Status rule (per row):
  VERIFIED       a formula row exists AND a matrix row with basis VERIFIED and a UNIT proof
                 covers it. A proof that only opens a screen or draws a picture never counts.
  PARTIAL        a formula exists, or a matrix row exists, but not the VERIFIED+UNIT pair
                 (also: both exist but the proof is only a screen-open / picture).
  INFERRED       no formula, and every covering matrix row has basis INFERRED.
  NOT_AVAILABLE  no formula and no matrix row.

A formula named in docs/figure-tests.tsv (formula_id, test, checked; optional, Marhala 5B) is VERIFIED: a figure test
(a desktopTest that writes an invented ledger, asks the answer card and compares its number with plain arithmetic worked
out in the test) exists AND the formula was checked by reading the code. Only formula rows are marked; the field rows
keep their own rule.

Usage: python3 scripts/join_capability_contracts.py [--check]
"""
import csv
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CATALOG = os.path.join(ROOT, "shared", "hudhud", "catalog", "catalog.tsv")
FORMULAS = os.path.join(ROOT, "docs", "formula-book.tsv")
MATRIX = os.path.join(ROOT, "docs", "capability-matrix.tsv")
OUT = os.path.join(ROOT, "docs", "capability-contracts.tsv")
FIGURE_TESTS = os.path.join(ROOT, "docs", "figure-tests.tsv")

DOMAINS = "ABCDEFGHIJKLMNOPQ"
UNMAPPED = "UNMAPPED"

COLUMNS = ["domain", "contract_id", "figure_or_field", "formula_id", "tables_columns",
           "catalog_decision", "dao_or_function", "role_gate", "window", "left_out",
           "screen_or_proof", "status", "source_rows", "domain_basis"]

# ---------------------------------------------------------------- mapping tables
# Table -> domain, from the plan. supplier_bills is listed under both A and C in the plan;
# it is put in C (purchases) and is only ever answered as a bill. entry_items is not in
# the plan's list; batch B9 (16 Dec 2026) homes it in A: its rows are the goods written on a khata entry
# (transactions, A), reached only through that entry, and each is deleted and restored with it.
TABLE_DOMAIN = {
    "parties": "A", "transactions": "A", "entry_items": "A",
    "sales": "B", "sale_items": "B", "sale_payments": "B",
    "purchase_orders": "C", "purchase_order_items": "C", "supplier_bills": "C", "bill_items": "C",
    "products": "D", "stock_adjustments": "D",
    "sale_returns": "E", "sale_return_items": "E",
    "cashbook": "F", "day_close": "F",
    "cheques": "G",
    "payment_plans": "H", "installments": "H",
    "staff": "I", "staff_attendance": "I", "staff_payments": "I", "shifts": "I",
    "loyalty": "J", "schemes": "J",
    "invoices": "K", "invoice_items": "K",
    "book_settings": "M",
    "book_seals": "N",
    "audit_log": "O", "dismissed_duplicates": "O",
}
# Catalog 'profile' rows are the business-profile fields shown on the settings screen.
PROFILE_DOMAIN = "M"

# Formula functions that sit in one domain whatever tables they read (the file name is the
# evidence). The first function of a formula whose file is listed here decides; KhataDao.kt
# and LedgerAlerts.kt are mixed and are deliberately NOT listed. Anything else is decided
# by the first mapped table named in tables_columns.
FUNCTION_FILE_DOMAIN = {
    "PartyTotals.kt": "A", "PaymentRadar.kt": "A", "PaymentHabit.kt": "A", "LedgerLines.kt": "A",
    "FollowUpRank.kt": "A", "Aging.kt": "A",
    "Sale.kt": "B", "TicketSpread.kt": "B", "CounterDraft.kt": "B",
    "Stock.kt": "D", "Fefo.kt": "D", "StockCover.kt": "D", "Inventory.kt": "D", "Units.kt": "D",
    "Cost.kt": "D", "ExpiryWindow.kt": "D",
    "SaleReturn.kt": "E",
    "DayClose.kt": "F", "DaySpans.kt": "F", "ZReport.kt": "F",
    "ChequesDue.kt": "G",
    "Shift.kt": "I", "ShiftDrawer.kt": "I",
    "Loyalty.kt": "J",
    "Invoice.kt": "K", "SaleInvoice.kt": "K",
    "SalesReport.kt": "L", "Insights.kt": "L", "Profit.kt": "L", "CashFlow.kt": "L",
    "Zakat.kt": "P", "SeasonBook.kt": "Q",
}
# One-off: the figure is named a sales figure and reads sales.grandTotal, but its function sits
# in the shared KhataDao.kt, whose first table is transactions.
# Batch B5 (15 Dec 2026): F83 (still owed to suppliers) and F85 (one supplier over a span) read only suppliers' balances and
# khata rows, through PartyTotals.kt and LedgerLines.kt (homed in A); they are the purchases domain's "paid" and "still owed".
# Batch B6 (15 Dec 2026): F91 (the Khata Report's four figures over a window) reads KhataDao.entriesInRangeTotals, a khata-table query, but it
# is the report's figure and has no other home than the reports (L). F84 (supplier bills still unpaid) is a purchases figure, homed in C by
# batch B5; D15-03 then put BillOwed.kt first in its function list; BillOwed.kt is in no domain list, so the join took the first
# listed file it does know, CashFlow.kt (L): named here so it stays in C.
# Batch B7 (15 Dec 2026): F104 (the shop profile card) reads the business profile, which is no table, so the join found no home; it is
# the settings domain's (M). F105 (the backup's state) reads times kept on the device, no table either; it is the backup's (N). F107 (what
# the Recycle Bin holds) names parties first, a customer-domain table, but it is the bin's figure and has no other home than O.
# Batch B8 (15 Dec 2026): F123 (the season word on a customer's entry), F124 (the trade-only features: seasons, spray advice, inspector)
# and F125 (the season the assistant ranks over) are the trade-wise domain's (Q): their first function sits in AnswerFacts.kt, the
# phone's TradeFeatures.kt or HudhudRanks.kt, none of which is a single-domain file, and F124 reads no table at all.
# Batch B9 (16 Dec 2026): F52 (the money rounding contract) reads no table; every figure of the ledger is held to it and its
# first user is the khata balance, so it is the customers' domain (A). F66 to F69 (margin, markup, contribution, break-even: PriceMath.kt)
# read no table either; they are the price-and-profit figures of the products (D), the price a product is sold at. F129 (the day's ways
# of paying and what stayed on account) lists ZReport.kt first (the day report, F), but its figures are the counter's tickets and payments
# (sales, sale_payments: B) and the card is the counter's; F130 (a product's price and cost) lists CounterDraft.unitRate (B) beside the
# products' own columns, and the price is the product's (D). F50 (best-selling goods and top customers) names entry_items first; entry_items
# is now A, which would have moved this sales figure out of B, where it stood before, so it is named here.
FORMULA_DOMAIN_OVERRIDE = {"F07": "B", "F08": "B", "F83": "C", "F84": "C", "F85": "C", "F91": "L", "F104": "M", "F105": "N", "F107": "O",
                           "F123": "Q", "F124": "Q", "F125": "Q",
                           "F50": "B", "F52": "A", "F66": "D", "F67": "D", "F68": "D", "F69": "D", "F129": "B", "F130": "D"}
# The reason for an override, where it is not the sales-figure one the first overrides were written for.
FORMULA_OVERRIDE_BASIS = {
    "F50": "override: the day's best sellers are a sales figure; entry_items (now A) is named first and would have moved it out of B",
    "F52": "override: the ledger's own rounding contract, first used by the khata balance",
    "F66": "override: price-and-profit figure of a product (PriceMath.kt reads no table)",
    "F67": "override: price-and-profit figure of a product (PriceMath.kt reads no table)",
    "F68": "override: price-and-profit figure of a product (PriceMath.kt reads no table)",
    "F69": "override: price-and-profit figure of a product (PriceMath.kt reads no table)",
    "F129": "override: the counter's tickets and payments (the day report's file is listed first)",
    "F130": "override: a product's own price and cost (the counter's draft is listed beside it)",
}

UI = "no single plan domain (UI, infra or cross-domain)"
# subject -> domain letter, or None with the reason that it has no plan domain.
CAP_DOMAIN = {
    # phone screens
    "AboutActivity": None, "AgingActivity": "A", "AlertsActivity": None, "AuditActivity": "O",
    "BackupActivity": "N", "BillsActivity": "C", "BusinessCardActivity": "M",
    "BusinessSettingsActivity": "M", "BusinessSwitchActivity": "M", "CalculatorActivity": None,
    "CashFlowActivity": "L", "CashbookActivity": "F", "ChequesActivity": "G",
    "CounterSaleActivity": "B", "DayBookActivity": "F", "DuplicateCustomersActivity": "O",
    "EntryDetailActivity": "A", "ExpiringActivity": "D", "FollowUpActivity": "A",
    "GateActivity": None, "HelpActivity": None, "ImageCropActivity": None,
    "ImportContactsActivity": "A", "InsightsActivity": "L", "InspectorReportActivity": "D",
    "InvoiceEditorActivity": "K", "InvoiceSettingsActivity": "K", "InvoicesActivity": "K",
    "KhataActivity": "A", "LanguageActivity": "M", "LapsedActivity": "A",
    "LedgerReportActivity": "L", "LiveDevicesActivity": "N", "LockActivity": "M",
    "LogoMakerActivity": "M", "MainActivity": "A", "MeraKhataActivity": "A",
    "NotebookActivity": None, "OrdersActivity": "C", "PartyDetailActivity": "A",
    "PaymentVoiceActivity": "M", "PdfPreviewActivity": None, "PlansActivity": "H",
    "PosterActivity": None, "ProductCustomersActivity": "D", "ProductsActivity": "D",
    "RateListActivity": "D", "RecycleBinActivity": "O", "RegisterReportActivity": "L",
    "ReportActivity": "A", "ReportProblemActivity": None, "SalesReportActivity": "L",
    "SchemesActivity": "J", "SealsActivity": "N", "SeasonsActivity": "Q", "ShiftActivity": "I",
    "ShopNameActivity": "M", "ShopTypeActivity": "Q", "SnapshotsActivity": "N",
    "StaffActivity": "I", "SupplierRatesActivity": "C", "ViewerActivity": "N",
    "WarisActivity": "N", "ZakatActivity": "P",
    # more-menu entries (phone and desktop share these keys)
    "about_us": None, "app_lock": "M", "auto_title": "M", "duplicate_customers": "O",
    "help_support": None, "hudhud_greet_title": "M", "hudhud_voice_title": "M",
    "language": "M", "mera_khata_title": "A", "notebook_title": None, "paisa_title": "M",
    "radar_title": "A", "screen_privacy": "M", "share_app": None, "shop_settings_row": "M",
    "text_size": "M", "theme": "M", "viewer_menu": "N", "waris_title": "N",
    "restore_from_file": "N", "live_title": "N", "recycle_bin": "O", "businesses_title": "M",
    "trade_kicker_change": "Q", "report_problem": None, "print_native_digits": "M",
    "access_who": "I",
    # desktop sections
    "HOME": "A", "KHATA": "A", "CASHBOOK": "F", "CHEQUES": "G", "BILLS": "C", "FOLLOWUP": "A",
    "PLANS": "H", "COUNTER": "B", "PRODUCTS": "D", "RATES": "D", "BUY_RATES": "C",
    "INVENTORY": "D", "EXPIRY": "D", "STOCK": "D", "ORDERS": "C", "INVOICES": "K",
    "REPORT": "L", "REGISTER": "L", "SALES": "L", "INSIGHTS": "L", "AGING": "A",
    "CASHFLOW": "L", "CALC": None, "ZAKAT": "P", "CARD": "M", "POSTER": None, "STAFF": "I",
    "SCHEMES": "J", "SEASONS": "Q", "DUPLICATES": "O", "DAILY": "N", "AUDIT": "O",
    "HELP": None, "SHOP": "M",
    # desktop windows
    "HudhudPanel": None, "LiveSyncDialog": "N", "PhoneSyncDialog": "N",
    "ReportProblemDialog": None, "CustomerDisplay": "B", "PdfPreview": None, "Tour": None,
    "Radar": "A", "EntryEditor": "A", "EntryReceipt": "A", "AccessDialogs": "I",
    # documents
    "doc-statement-phone": "A", "doc-ledger-report-phone": "L", "doc-invoice-phone": "K",
    "doc-stock-register-phone": "D", "doc-sales-register-phone": "L",
    "doc-business-card-phone": "M", "doc-rate-list-phone": "D", "doc-poster-phone": None,
    "doc-receipt-text-phone": "B", "doc-return-slip": "E", "doc-day-report": "F",
    "doc-statement-windows": "A", "doc-khata-report-windows": "L", "doc-tables-windows": "L",
    "doc-invoice-windows": "K", "doc-inspector-windows": "D",
    "doc-business-card-windows": "M", "doc-poster-windows": None, "doc-thermal-windows": "B",
    "doc-labels-windows": "D", "doc-pdf-files-windows": None, "doc-excel-windows": "L",
    "doc-cashbook-print-windows": "F", "doc-csv-phone": "L", "doc-khata-page": "A",
}

# Proof files that only open a screen or check that a tile fits. They never count as
# proof of a figure, even when the matrix labels them UNIT.
OPEN_ONLY_PROOFS = {"EveryScreenOpensTest.kt", "MoreEntriesOpenTest.kt", "HomeTilesFitTest.kt",
                    "DeviceSmokeTest.kt"}
# Matrix kinds that point at a screen from another place; they do not carry a figure.
NAV_KINDS = {"phone-tile", "phone-more", "desktop-more"}
# Of those, the rows whose UNIT label is only an open/fit test (the desktop More-menu rows
# have their own unit tests, but they are still not linked to any figure).
OPEN_LABEL_KINDS = {"phone-tile", "phone-more"}


# ---------------------------------------------------------------- parsing
def _read_lines(path):
    with open(path, encoding="utf-8") as fh:
        return fh.read().split("\n")


def parse_catalog(path=CATALOG):
    """-> list of dict(kind, subject, detail, decision, notes, line)."""
    rows = []
    for n, line in enumerate(_read_lines(path), 1):
        if not line or line.startswith("#"):
            continue
        p = line.split("\t")
        p += [""] * (5 - len(p))
        rows.append({"kind": p[0], "subject": p[1], "detail": p[2], "decision": p[3],
                     "notes": p[4], "line": n})
    return rows


def _dict_rows(path):
    lines = _read_lines(path)
    head = lines[0].split("\t")
    out = []
    for n, line in enumerate(lines[1:], 2):
        if not line.strip() or line.startswith("#"):
            continue
        p = line.split("\t")
        p += [""] * (len(head) - len(p))
        d = dict(zip(head, p))
        d["line"] = n
        out.append(d)
    return out


def parse_formulas(path=FORMULAS):
    return _dict_rows(path)


def parse_figure_tests(path=FIGURE_TESTS):
    """formula id -> [test names], from docs/figure-tests.tsv (columns formula_id, test, checked). Absent file: none."""
    if not os.path.exists(path):
        return {}
    out = {}
    for r in _dict_rows(path):
        fid = (r.get("formula_id") or "").strip()
        test = (r.get("test") or "").strip()
        if fid and test:
            out.setdefault(fid, []).append(test)
    return out


def parse_matrix(path=MATRIX):
    return _dict_rows(path)


def kv(text):
    """'a=b;c=d' -> dict. Values may hold ';' only inside 'why=' which is last; fine here."""
    out = {}
    for part in text.split(";"):
        if "=" in part:
            k, v = part.split("=", 1)
            out.setdefault(k.strip(), v.strip())
    return out


# ---------------------------------------------------------------- formula analysis
def _formula_text(fid, by_id, seen=None):
    """tables_columns text of a formula with referenced formulas (F##) appended once."""
    seen = seen or set()
    if fid in seen or fid not in by_id:
        return ""
    seen.add(fid)
    text = by_id[fid]["tables_columns"]
    for ref in re.findall(r"\bF\d+\b", text):
        if ref != fid:
            text += " ; " + _formula_text(ref, by_id, seen)
    return text


def formula_tables(fid, by_id, tables):
    """-> (explicit {(table, col)}, ordered table names mentioned, in order of first mention)."""
    text = _formula_text(fid, by_id)
    explicit = set()
    for m in re.finditer(r"\b([a-z_]+)\(([^)]*)\)", text):
        if m.group(1) in tables:
            for c in m.group(2).split(","):
                c = c.split("=")[0].strip()
                if c:
                    explicit.add((m.group(1), c))
    found = []
    for m in re.finditer(r"\b[a-z_]+\b", text):
        w = m.group(0)
        if w in tables and w not in found:
            found.append(w)
    return explicit, found


def function_files(func_text):
    return [re.sub(r".*/", "", f.split("::")[0].strip()) for f in func_text.split(";") if f.strip()]


def formula_domain(frow, by_id, table_domain, tables, file_domain):
    """-> (domain, basis, other_domains)."""
    if frow["id"] in FORMULA_DOMAIN_OVERRIDE:
        return (FORMULA_DOMAIN_OVERRIDE[frow["id"]],
                FORMULA_OVERRIDE_BASIS.get(frow["id"], "named sales figure over sales.grandTotal (override)"), [])
    for fl in function_files(frow["function"]):
        if fl in file_domain:
            return file_domain[fl], "function file " + fl, []
    _, found = formula_tables(frow["id"], by_id, tables)
    mapped = [(t, table_domain[t]) for t in found if t in table_domain]
    if mapped:
        t, d = mapped[0]
        others = sorted({x for _, x in mapped if x != d})
        return d, "first table " + t, others
    return UNMAPPED, "no table named and function file not domain-specific", []


# ---------------------------------------------------------------- capability analysis
def cap_domain(subject, cap_map):
    if subject in cap_map:
        d = cap_map[subject]
        return (d, "capability map") if d else (UNMAPPED, UI)
    return UNMAPPED, "no rule for this subject"


def basename(p):
    return os.path.basename(p.split("#")[0].strip())


def proof_files(proof):
    return [basename(x) for x in proof.split(";") if x.strip()]


def is_unit_proof(row):
    """UNIT strength on a proof that is not just a screen-open / fit test, kinds that carry a figure."""
    if row["kind"] in OPEN_LABEL_KINDS:
        return False
    if "UNIT" not in row["strength"]:
        return False
    return any(f not in OPEN_ONLY_PROOFS for f in proof_files(row["proof"]))


def status_of(formula_ids, cap_rows):
    """The status rule. formula_ids: list of ids; cap_rows: matrix rows (dicts) covering it."""
    has_f = bool(formula_ids)
    if has_f and any(r["basis"] == "VERIFIED" and is_unit_proof(r) for r in cap_rows):
        return "VERIFIED"
    if has_f:
        return "PARTIAL"
    if cap_rows:
        if all(r["basis"] == "INFERRED" for r in cap_rows):
            return "INFERRED"
        return "PARTIAL"
    return "NOT_AVAILABLE"


def shown_files(shown_on):
    return set(re.findall(r"\b([A-Za-z0-9_]+\.kt)\b", shown_on))


def caps_for_formula(frow, matrix):
    """Matrix rows whose source file or Activity name is named in the formula's shown_on."""
    files = shown_files(frow["shown_on"])
    acts = set(re.findall(r"\b([A-Za-z0-9_]+Activity)\b", frow["shown_on"]))
    out = []
    for r in matrix:
        if r["kind"] in NAV_KINDS:
            continue
        if basename(r["source"]) in files or r["subject"] in acts:
            out.append(r)
    return out


# ---------------------------------------------------------------- build
def build_rows(catalog, formulas, matrix, table_domain=None, cap_map=None, file_domain=None, figure_tests=None):
    figure_tests = {} if figure_tests is None else figure_tests
    table_domain = TABLE_DOMAIN if table_domain is None else table_domain
    cap_map = CAP_DOMAIN if cap_map is None else cap_map
    file_domain = FUNCTION_FILE_DOMAIN if file_domain is None else file_domain
    tables = {r["subject"] for r in catalog if r["kind"] == "table"}
    by_id = {f["id"]: f for f in formulas}
    cols = {}
    for r in catalog:
        if r["kind"] == "column":
            cols[r["subject"]] = r
    rows = []  # (domain, sortkey, dict)

    # catalog Activity rows (screens), to link a column's screen=
    # explicit (table, col) -> [formula ids]; table-level mentions -> [formula ids]
    f_explicit, f_tablelevel, f_dom = {}, {}, {}
    for f in formulas:
        explicit, found = formula_tables(f["id"], by_id, tables)
        for tc in explicit:
            f_explicit.setdefault(tc, []).append(f["id"])
        for t in found:
            f_tablelevel.setdefault(t, []).append(f["id"])
        f_dom[f["id"]] = formula_domain(f, by_id, table_domain, tables, file_domain)

    def decision_of(tc):
        c = cols.get("%s.%s" % tc)
        return c["decision"] if c else ""

    # 1. formula rows
    for f in formulas:
        explicit, _ = formula_tables(f["id"], by_id, tables)
        caps = caps_for_formula(f, matrix)
        dom, basis, others = f_dom[f["id"]]
        if others:
            basis += "; also touches " + ",".join(others)
        decs = sorted({decision_of(tc) for tc in explicit if decision_of(tc)})
        gates = [f["gate"]] if f["gate"] else []
        mg = sorted({r["gate"] for r in caps})
        role = " | ".join(x for x in (("formula: " + gates[0]) if gates else "",
                                      ("matrix: " + ",".join(mg)) if mg else "") if x)
        src = ["formula-book:%s(line %d)" % (f["id"], f["line"])]
        src += ["matrix:%s:%s(line %d)" % (r["kind"], r["subject"], r["line"]) for r in caps]
        rows.append((dom, 0, {
            "figure_or_field": "%s (%s)" % (f["figure"], f["id"]), "formula_id": f["id"],
            "tables_columns": f["tables_columns"], "catalog_decision": ";".join(decs),
            "dao_or_function": f["function"], "role_gate": role, "window": f["window"],
            "left_out": f["left_out"],
            "screen_or_proof": "shown_on: %s | proof: %s" % (
                f["shown_on"], "; ".join(sorted({"%s %s %s" % (r["subject"], r["strength"], r["basis"]) for r in caps})) or "none")
                + ((" | figure test: " + "; ".join(figure_tests[f["id"]])) if f["id"] in figure_tests else ""),
            "status": "VERIFIED" if f["id"] in figure_tests else status_of([f["id"]], caps), "source_rows": ";".join(src),
            "domain_basis": basis}))

    # 2. catalog column rows (+ business-profile fields)
    mat_screen = {}
    for r in matrix:
        if r["kind"] == "phone-screen":
            mat_screen[r["subject"]] = r
    cat_by_sub = {}
    for r in catalog:
        cat_by_sub.setdefault((r["kind"], r["subject"]), r)
    for c in catalog:
        if c["kind"] not in ("column", "profile"):
            continue
        det = kv(c["notes"])
        if c["kind"] == "column":
            table = c["subject"].split(".")[0]
            col = c["subject"].split(".", 1)[1]
            if table in table_domain:
                dom, basis = table_domain[table], "table " + table
            else:
                dom, basis = UNMAPPED, "table %s has no domain in the plan" % table
            fids = list(f_explicit.get((table, col), []))
            tl = [x for x in f_tablelevel.get(table, []) if x not in fids]
            ident = c["subject"]
        else:
            dom, basis = PROFILE_DOMAIN, "business-profile field"
            fids, tl, ident = [], [], "profile." + c["subject"]
        caps = []
        scr = det.get("screen")
        if scr and scr in mat_screen:
            caps = [mat_screen[scr]]
        fgate = sorted({by_id[x]["gate"] for x in fids})
        role = " | ".join(x for x in (
            ("formula: " + "; ".join(fgate)) if fgate else "",
            ("catalog: " + det["gate"]) if det.get("gate") else "",
            ("matrix: " + ",".join(r["gate"] for r in caps)) if caps else "") if x)
        src = ["catalog:%s:%s(line %d)" % (c["kind"], c["subject"], c["line"])]
        src += ["formula-book:%s" % x for x in fids]
        src += ["formula-book:%s(table-level only, not counted)" % x for x in tl]
        src += ["matrix:%s:%s(line %d)" % (r["kind"], r["subject"], r["line"]) for r in caps]
        func = "; ".join(sorted({by_id[x]["function"] for x in fids}))
        rows.append((dom, 1, {
            "figure_or_field": ident, "formula_id": ";".join(fids),
            "tables_columns": ident, "catalog_decision": c["decision"],
            "dao_or_function": func, "role_gate": role,
            "window": "; ".join(sorted({by_id[x]["window"] for x in fids})),
            "left_out": "; ".join(sorted({by_id[x]["left_out"] for x in fids})),
            "screen_or_proof": ("; ".join("%s %s %s" % (r["subject"], r["strength"], r["basis"]) for r in caps)
                                or (("screen " + scr + " (no matrix row)") if scr else "")),
            "status": status_of(fids, caps), "source_rows": ";".join(src),
            "domain_basis": basis}))

    # 3. capability rows
    cat_target = {}
    for r in catalog:
        if r["kind"] == "tile":
            cat_target[r["subject"]] = r["detail"]
    for r in matrix:
        subj = r["subject"]
        dom, basis = cap_domain(subj, cap_map)
        if r["kind"] == "phone-tile":
            target = cat_target.get(subj)
            if target:
                dom, basis = cap_domain(target, cap_map)
                basis = "tile target " + target + ": " + basis
            else:
                dom, basis = UNMAPPED, "tile has no target in the catalog"
        elif subj not in cap_map:
            dom, basis = UNMAPPED, "no rule for this subject"
        fids = [f["id"] for f in formulas if r in caps_for_formula(f, matrix)]
        cat = cat_by_sub.get(({"phone-screen": "screen", "phone-tile": "tile", "phone-more": "more"}.get(r["kind"], ""), subj))
        src = ["matrix:%s:%s(line %d)" % (r["kind"], subj, r["line"])]
        if cat:
            src.append("catalog:%s:%s(line %d, state %s)" % (cat["kind"], subj, cat["line"], cat["decision"]))
        src += ["formula-book:%s" % x for x in fids]
        rows.append((dom, 2, {
            "figure_or_field": "%s: %s (%s)" % (r["kind"], r["label"], subj),
            "formula_id": ";".join(fids), "tables_columns": "", "catalog_decision": "",
            "dao_or_function": "", "role_gate": ("matrix: " + r["gate"]) if r["gate"] else "",
            "window": "", "left_out": "",
            "screen_or_proof": "%s | %s | %s" % (r["strength"], r["basis"], r["proof"]),
            "status": status_of(fids, [r]), "source_rows": ";".join(src), "domain_basis": basis}))

    # order: domain letters, UNMAPPED last; inside: formulas, columns, capabilities
    def dkey(d):
        return (DOMAINS.index(d) if d in DOMAINS else len(DOMAINS), d)
    rows.sort(key=lambda t: (dkey(t[0]), t[1]))
    out, counters = [], {}
    for dom, _, d in rows:
        counters[dom] = counters.get(dom, 0) + 1
        d = dict(d)
        d["domain"] = dom
        d["contract_id"] = "%s-%03d" % (dom, counters[dom])
        out.append(d)
    return out


def write_tsv(rows, path=OUT):
    def clean(v):
        return str(v).replace("\t", " ").replace("\r", " ").replace("\n", " ")
    with open(path, "w", encoding="utf-8", newline="") as fh:
        fh.write("\t".join(COLUMNS) + "\n")
        for r in rows:
            fh.write("\t".join(clean(r.get(c, "")) for c in COLUMNS) + "\n")


def main(argv):
    rows = build_rows(parse_catalog(), parse_formulas(), parse_matrix(), figure_tests=parse_figure_tests())
    write_tsv(rows)
    tally = {}
    for r in rows:
        tally.setdefault(r["domain"], {}).setdefault(r["status"], 0)
        tally[r["domain"]][r["status"]] += 1
    print("wrote %s: %d rows" % (os.path.relpath(OUT, ROOT), len(rows)))
    for d in sorted(tally, key=lambda x: (DOMAINS.index(x) if x in DOMAINS else 99)):
        print(d, dict(sorted(tally[d].items())))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
