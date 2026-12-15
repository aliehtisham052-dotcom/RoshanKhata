# Capability contracts, draft 1 (14 Dec 2026; figure tests for domains A, B, D and, in batch B4, F, G, H added the same day; batch B5, domain C, batch B6, domains P and L, batch B7, domains I, J, M, N and O, and batch B8, domains E, K and Q, 15 Dec 2026)

Plan step 17 (Marhala 5B prep). Built by `scripts/join_capability_contracts.py` from the three registers (read-only): `shared/hudhud/catalog/catalog.tsv` (31 tables, 396 columns, 24 profile fields), `docs/formula-book.tsv` (F01-F125; F70-F78 were written in batch B4, F79-F86 in batch B5, F87-F94 in batch B6, F95-F108 in batch B7, F109-F125 in batch B8) and `docs/capability-matrix.tsv` (190 rows). Output: `docs/capability-contracts.tsv`, 735 rows, one per figure, per catalog field and per capability row. Test: `python3 -m unittest scripts/test_join_capability_contracts.py` (29 tests, OK). This is a draft; nothing in it was invented, and every row carries its source line numbers and a `domain_basis`.

## How a row is mapped and scored

- Field rows: domain by table name (plan list). `supplier_bills` is in both A and C in the plan; it is put in C. The 24 business-profile fields go to M.
- Formula rows: domain by the first function whose file is single-domain (e.g. Stock.kt is D, Zakat.kt is P; KhataDao.kt and LedgerAlerts.kt are mixed and not listed), else by the first table named in `tables_columns` (a "same as F01" reference is followed). One named override: F07 and F08 are put in B (they read `sales.grandTotal`; their function sits in the shared KhataDao.kt whose first table is transactions). The other domains a formula touches are written in `domain_basis`.
- Capability rows: explicit map from subject to domain; a tile takes the domain of the screen it opens. No rule means UNMAPPED.
- A formula links to a capability row only when its `shown_on` names that row's source file or Activity. Prose such as "Expiry page" is not matched (that would be a guess). A field links to its screen through the catalog's `screen=`. Phone tile and More rows never count as proof (their UNIT label is the open test), and no nav row is linked to a formula.
- A field is linked to a formula only when the formula names that column in `table(col,...)`. A formula that only names the table is written in `source_rows` as "table-level only, not counted".
- Status: VERIFIED only with a formula plus a matrix row with basis VERIFIED and a UNIT proof that is not an open/fit test (EveryScreenOpensTest, MoreEntriesOpenTest, HomeTilesFitTest, DeviceSmokeTest are excluded even where the matrix calls them UNIT). PARTIAL: one side only, or both but the proof is only a screen-open or a picture. INFERRED: no formula and only INFERRED matrix rows. NOT_AVAILABLE: neither.

## Counts per domain and status

| Domain | Rows | Formulas | Fields | Capabilities | VERIFIED | PARTIAL | INFERRED | NOT_AVAILABLE |
|---|---|---|---|---|---|---|---|---|
| A customer/supplier | 81 | 16 | 42 | 23 | 6 | 55 | 7 | 13 |
| B sales/counter | 59 | 6 | 47 | 6 | 4 | 31 | 3 | 21 |
| C purchases | 63 | 9 | 46 | 8 | 9 | 44 | 0 | 10 |
| D product/stock/expiry | 70 | 12 | 41 | 17 | 5 | 48 | 4 | 13 |
| E returns | 41 | 7 | 33 | 1 | 7 | 21 | 1 | 12 |
| F cashbook/day book | 41 | 12 | 23 | 6 | 9 | 25 | 0 | 7 |
| G cheques | 23 | 4 | 16 | 3 | 4 | 15 | 0 | 4 |
| H instalments | 27 | 4 | 20 | 3 | 4 | 18 | 0 | 5 |
| I staff/shifts | 45 | 7 | 33 | 5 | 7 | 26 | 1 | 11 |
| J loyalty/schemes | 35 | 4 | 29 | 2 | 4 | 24 | 0 | 7 |
| K invoices | 45 | 8 | 30 | 7 | 8 | 27 | 2 | 8 |
| L reports/insights | 31 | 12 | 0 | 19 | 12 | 15 | 4 | 0 |
| M settings/multi-business | 47 | 1 | 26 | 20 | 1 | 37 | 5 | 4 |
| N backup/sync | 26 | 2 | 10 | 14 | 2 | 13 | 3 | 8 |
| O deleted/audit | 20 | 2 | 10 | 8 | 2 | 14 | 0 | 4 |
| P zakat | 11 | 8 | 0 | 3 | 8 | 3 | 0 | 0 |
| Q trade-wise | 11 | 6 | 0 | 5 | 6 | 5 | 0 | 0 |
| UNMAPPED unmapped | 59 | 5 | 14 | 40 | 0 | 40 | 13 | 6 |
| Total | 735 | 125 | 420 | 190 | 98 | 461 | 43 | 133 |

98 rows are VERIFIED (5B figure tests, below: 15 in domains A, B, D and 17 in batch B4's F, G, H on 14 Dec 2026; 9 in batch B5's C on 15 Dec 2026; 20 in batch B6's P and L on 15 Dec 2026; 16 in batch B7's I, J, M, N and O on 15 Dec 2026; 21 in batch B8's E, K and Q on 15 Dec 2026); before them zero were. The matrix proves that screens open and look right; the only screen row with a real UNIT proof and basis VERIFIED is the App Lock screen (LockScreenRulesTest), plus a few desktop More-menu rows (restore, recycle bin, businesses, app lock, print digits); none of them is linked to a figure in the formula-book. 63 of the first 69 formulas name no screen or file that matches a matrix row (their `shown_on` is prose); the other 6 (F01, F02, F05, F19, F29, F35) match only OPENS, PICTURE or REFERENCED rows. So every figure is PARTIAL at best.

## WITHHELD columns per domain (never answerable)

13 catalog columns and 2 profile fields. Hudhud may not say these.

- A: parties.photoPath, parties.qrToken, transactions.billPhotoPath
- B: sale_items.costRate
- C: supplier_bills.photoPath
- F: cashbook.photoPath
- G: cheques.photoPath
- I: staff.pinHash, staff.pinSalt
- M: book_settings.key, book_settings.value, profile.logoDesign, profile.receiptHeader
- N: book_seals.tokens
- O: audit_log.hash

## Domains with no formula: C, N, O (H had none until batch B4; N and O got theirs in batch B7)

Checked against `tables_columns` of the first 69 formulas (explicit column lists and table-level mentions).

- H instalments: had no formula on the first read; batch B4 wrote F73 to F76 from the schema and the Plans screen (below). Before that no formula named `payment_plans` or `installments`. The only mentions are the word "plans" in the prose of F49 and F62 (cash-flow outlook, homed in L).
- N backup/sync: confirmed on that first read, no formula. Batch B7 wrote F105 (the backup's state) and F106 (the book seal's newest day).
- O deleted records/audit: confirmed on that first read, no formula. Batch B7 wrote F107 (the Recycle Bin) and F108 (the audit counts); `dismissed_duplicates` still has no figure. ("isDeleted" appears in F01, F04, F19 only as a filter, which is not a figure about deleted records.)
- C purchases: corrected. C has one formula homed in it, F22 "Bills and staff paid in cash" (`supplier_bills` paid cash). Nine more formulas read `bill_items` at table level (F10, F11, F14, F31, F53, F54, F56, F59, F60) but are homed in L and D. No formula reads `purchase_orders` or `purchase_order_items` by name (F34, reorder quantity, mentions "open purchase orders" in prose only). There is no figure for what the shop owes a supplier, bills outstanding or purchase totals. (Batch B5, 15 Dec 2026, wrote them: F79 to F86, below.)

Other domains that had a single formula: E (F46), I (F48), J (F47), Q (F64). G had only F58 until batch B4 added F70 to F72; batch B8 wrote F109 to F114 for E, F115 to F120 for K and F121 to F125 for Q.

## UNMAPPED (59 rows)

Reason in `domain_basis`; none was guessed.

- Formulas without a table or a single-domain function (5): F52 (money rounding contract, cross-cutting), F66 margin %, F67 markup %, F68 contribution per unit, F69 break-even units (the PriceMath sentences, "no book figure").
- Table not in the plan's domain list (14 rows): `entry_items` and its 14 columns (the khata sale lines: crop, dose, pest, quantity, rate, unit, isBonus, itemName and 6 STRUCT ids). Recommendation: assign it to A (entry belongs to a transactions row) or D (it feeds stock sold, F31); the owner should decide because both are defensible.
- Capability rows with no single plan domain (40): Home (MainActivity, HOME), Front door (GateActivity), Bell (AlertsActivity, a cross-domain list of F58-F62), About, Help, Calculator, Business card, Poster and Status, Logo maker, Picture crop, PDF preview, Report a problem, Notebook, Automations (More menu, both platforms), Morning greeting, Hudhud's voice, Share app, Hudhud typed panel, Tour, and the card, poster and PDF-file documents; three Home tiles (calculator, poster, card) follow their screens.

## Top gaps to close first for the owner's shop

Shared cause: the formula-book `shown_on` column is prose, so no figure can be tied to its screen or to a unit proof. Fix that first (add a `screens` column with Activity or Pane names, one per figure), then add a unit test per figure that reads the same function the screen reads.

D product/stock/expiry (the shop's seed, spray and feed stock; 70 rows, 12 formulas, 0 VERIFIED):
1. F31 stock on hand, F53 lot left, F54 soonest batch, F59 expiry bell: no matrix row names Products, Expiring or Inspector (stock register) as proof of the figure; their rows are OPENS or PICTURE only. These four are the expiry and stock-on-hand answers Hudhud will give.
2. F33 cover days: the formula-book itself says its sold basis differs from F31 (note D11); decide one basis before it becomes a contract.
3. F15 against F14: two different cost rules for one khata sale (note D1); F57 is meant to be the single rule. Close that before any profit answer is contracted.
4. All 13 NOT_AVAILABLE D fields are STRUCT ids and flags; every READ column in D is covered at least by a screen.

A customer/supplier party (81 rows, 16 formulas, 0 VERIFIED):
1. F01 to F03 (Home hero net, to get, to give) are on screens that open (Home, HOME) but have no unit proof of the number shown. F01's exact SQL filter is marked INFERRED in the formula-book.
2. F04, F06, F18, F21, F30, F39 to F42, F63, F65: no matrix row at all.
3. F29 dues by age: formula-book records an epsilon mismatch (D4); only a REFERENCED parity test covers it.
4. 3 WITHHELD fields (photoPath, qrToken, billPhotoPath) must stay out of answers; keep the guard test.

B sales/counter (59 rows, 6 formulas, 0 VERIFIED):
1. F07 and F08 (sales total and count): F07's party filter is INFERRED and F08 is INFERRED from its sibling in the formula-book; no matrix row.
2. F44 counter ticket totals, F45 discount spread, F16 counter cost, F50 top products: no matrix row.
3. 21 NOT_AVAILABLE B fields (all STRUCT ids) and `sale_items.costRate` WITHHELD, while F15 and F16 use a cost rate: say plainly in the contract that Hudhud gives the profit figure, never the rate itself.

Also essential for the owner: E (returns), J (loyalty/schemes), G (cheques), C (purchases, H, N, O) have at most one formula, so most of their answerable READ fields have no contracted figure.

## Figure tests, domains A, B and D (plan item 5B, 14 Dec 2026)

Register: `docs/figure-tests.tsv` (formula_id, test, checked), read by `scripts/join_capability_contracts.py`; a formula named there is VERIFIED on its own formula row (field rows keep the old rule). The tests are desktopTest files that write an invented ledger by the DAO calls the screens make, ask the answer card through `AnswerBook.answer`, and compare the number on the card (read back as a number, not as text) with a figure the test works out by plain arithmetic from the rows it wrote. Base class `AnswerFigureBase`; files `AnswerFiguresPartyTest` (A), `AnswerFiguresSalesTest` (B), `AnswerFiguresStockTest` (D). They need Room, so the local harness cannot compile them (`desktop_tests_excluded.txt`, "Room DAO: CI only"); CI's `:shared:desktopTest` is their first run.

VERIFIED now: A: F01, F02, F03, F04, F18, F65. B: F07, F08, F44, F50. D: F31, F32, F33, F53, F60.

Not tested yet (no answer card shows them, or they need a larger book than a figure test): A: F05, F06 (receipt and delete-forever, no card), F21 (drawer card, part of F23), F29, F30, F39 to F42, F63 (the radar and habit figures need a repayment history over weeks). B: F16, F45 (cost rate and discount spread, no card reads them alone). D: F15, F34, F54, F55 (only its pack case is touched, through F31 and F32), F56, F57, F59.

## Figure tests, domains F, G and H (plan item 5B, batch B4, 14 Dec 2026)

Same method and register as above. Three more desktopTest files on `AnswerFigureBase` (two helpers added to it: `nums`, `lineNums`, for a line that carries a count and an amount): `AnswerFiguresCashTest` (6 tests), `AnswerFiguresChequeTest` (5 tests; the fifth is BC-1051's, un-ignored with its fix), `AnswerFiguresPlanTest` (5 tests). They are Room tests, so CI's `:shared:desktopTest` is their first run (listed in `desktop_tests_excluded.txt`); where they were written they were type-checked only, against the real sources with stub Room annotations (no error and no warning in any `AnswerFigures*` file).

Formulas written in this batch (`docs/formula-book.tsv` and `.md`), each from the schema and the screen that shows it: G: F70 pending cheques (count, sums received and given, due), F71 cheques by state and a customer's own, F72 a cleared cheque is one khata payment, once. H (no formula before): F73 a plan's progress (paid so far, left), F74 open plans (count, due, total still to come), F75 an instalment is one khata payment and closes the plan when paid up, F76 plans completed over a span. F: F77 the cashbook over a span (Hudhud's card), F78 a closed day's count. No new reader or query was needed: each of these figures already has its card (`AnswerFacts.cashbook / cheques / chequesIn / cheque / plans`, `AnswerRecordFacts.plan / plansClosed / cheques`, `AnswerBook.drawer`, `AnswerCounterFacts.dayCount`), so no answer changed.

VERIFIED now: F: F19, F20, F23, F24, F25, F26, F61, F77, F78. G: F58, F70, F71, F72. H: F73, F74, F75, F76.

Counts (rows, VERIFIED) before and after: F 39, 0 to 41, 9. G 20, 0 to 23, 4 (NOT_AVAILABLE 7 to 4). H 23, 0 to 27, 4 (NOT_AVAILABLE 10 to 5). The field rows keep their own rule (PARTIAL); they now carry the formula that reads them, since F70 to F78 name their columns.

Not tested in this batch: F17 (expenses in profit) and F28 (Z report profit) belong with the profit figures of L; F27 (the day report's lines) has unit tests of its own (ZReportLinesTest, ReportsAgreeTest, BinnedPartyTicketsDesktopTest) but no figure test against a card here; F22 (bills and staff paid in cash, domain C) is the one part of the drawer (F23) the drawer test does not write.

Found and NOT changed (the owner's rule: no existing figure moves without a failing-then-passing test, and Room tests do not run here):

1. BC-1051, FIXED the same day in its own commit (`pendingChequesOnce` now carries the NULL-safe bin clause `(partyId IS NULL OR partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1))`; rule tests in BinnedPartyFiguresRuleTest; measured on the repro: 2 cheques 4,000.75 before, 1 cheque 1,500.50 after, and 2 cheques 4,000.75 both ways with nobody binned). As found: A pending cheque of a customer in the recycle bin is still counted by Hudhud's cheques card, the bell (a row with no name) and the two notices, while the Cheques screen and the Home chip leave it out. Binning a customer bins his khata entries, never his cheques, so no race is needed. Invented repro, the two queries run on SQLite: Imran 1,500.50 and Bilal 2,500.25 pending, Bilal binned: `pendingChequesOnce` 2 cheques 4,000.75; `observeCheques` 1 cheque 1,500.50. Proposed fix: `pendingChequesOnce` joins `parties` with `p.isDeleted = 0`; its test is written (`aBinnedCustomersPendingChequeIsOnNoCardAsItIsOnNoScreen`) and `@Ignore`'d until then.
2. BC-1052, OPEN FAULT, ui (cosmetic). The Plans row's progress bar can stand one percent low (`percentPaid` truncates a binary quotient: 29 of 100 shows 28). No printed figure, and Hudhud does not read it. FIXED 15 Dec 2026 (D15-01): `PlanProgress.percentOf` rounds half up in exact decimals (29 of 100 shows 29); PlanPercentTest.

Gaps for the owner (no code written): Hudhud does not say the Cashbook screen's whole-book Money in / out / Net (a span of months or more is turned into a choice of shorter spans by `Hudhud.keepWithinReach`, and Hudhud.kt is not to be edited in this batch); `cashbook.paymentMethod` is read only by the drawer (F20), so "how much came by bank" has no card; Hudhud's due count of plans (F74) does not ask that something is left to pay, as the bell's does, which differs only for an open plan already paid up.

## Domain C purchases (plan item 5B, batch B5, 15 Dec 2026)

Plan note: "no formula yet; ordered, received, billed, paid". Same method and register as batches B1 to B4. C had one formula (F22, the cash bills in the drawer) and no VERIFIED row.

Formulas written in this batch (`docs/formula-book.tsv` and `.md`), each from the schema and the screen that shows it: F79 an order's status and lines (ordered), F80 an order received is one bill, once (received), F81 bills over a span, how many and their sum (billed), F82 top suppliers by their bills, F83 still owed to suppliers, one and all (F04 and `PartyTotals.of`), F84 bills still unpaid and due, F85 one supplier over a span, paid to him and taken from him (his khata rows), F86 the purchase register's lines and total. F83 and F85 are homed in C by a named override in `join_capability_contracts.py` (their functions sit in PartyTotals.kt and LedgerLines.kt, homed in A). Two disagreements written down: D13 (the card's "You owe suppliers" is every supplier, the Bills screen's only those with a bill: by design) and D14 (which bill is still unpaid: the screen and the card by the supplier's balance, the bell by laying it on his bills newest first: open, the owner's choice).

How the purchase money moves (read in the code, 15 Dec 2026). A bill is one of three: cash (paid at once from the drawer: no khata row, `isPaidInFull = 1`, `ledgerEntryId` NULL, counted by F22 on the day it was written), credit (one khata "I got" of the total on the bill's day: the supplier is owed), or paid at once another way (bank, wallet, cheque, online: the "I got" and an "I gave" of the same amount, paired, so his balance nets to nought and the drawer counts neither). A bill is never paid in parts by itself: a part payment is a khata "I gave" to the supplier (cash, by the drawer's rule, or another way), tied to no bill. Goods sent back to a supplier are a khata "I gave" with the goods on it (a debit note is drawn from it, never saved): it lowers what is owed, takes the goods off the shelf (D11) and moves no cash. An order is a request only; received, it becomes a bill through the same write as a bill typed by hand (`receiveOrder` -> `insertSupplierBill`).

### Query contracts: stored fields with no safe query (written, not built; Hudhud does not answer these)

Gate H6: none of these may answer until it is built with its own figure test and its formula row is VERIFIED. Each names the one reader a card would call; every one asks the party's bin flag by the NULL-safe clause (BC-1042, BC-1051, BC-1141).

1. What is on order (ordered, not yet received), by supplier and over a span: `purchase_orders`, `purchase_order_items` have no figure query (`observeOrders` carries a line count only and asks no bin flag; `orderWithLines` is one order). Contract:
   `suspend fun openOrderLinesBetween(from: Long, to: Long): List<OpenOrderLine>` with
   `SELECT o.id AS orderId, o.orderNumber, o.partyId, p.name AS partyName, o.timestamp, o.status, i.itemName, i.productId, i.quantity, i.unit, i.rate FROM purchase_order_items i JOIN purchase_orders o ON o.id = i.orderId JOIN parties p ON p.id = o.partyId WHERE i.isDeleted = 0 AND o.isDeleted = 0 AND p.isDeleted = 0 AND o.status IN ('draft', 'sent') AND o.timestamp >= :from AND o.timestamp < :to ORDER BY o.timestamp, o.id, i.lineNo, i.id`.
   Figure: the lines' value = sum of `SaleMath.lineTotal(quantity, rate)` over the priced lines; unpriced lines counted apart (the register's rule). Window `[from, to)` on the order's own day.
2. Ordered against received, line by line: a received order points at its bill (`purchase_orders.billId`), but a bill line keeps no link to the order line it answers. Contract: `suspend fun orderAgainstBill(orderId: Long): List<OrderedReceived>` reading the order's lines and its bill's live lines, matched by `productId`, else by `ProductName.key(itemName)`; a line matched by name only is marked INFERRED on the card. Needs no schema change; a stored link (`bill_items.orderItemId`) would make it exact and is the owner's choice.
3. Paid to suppliers over a span, all suppliers, money only: no query adds the khata payments and the cash bills (`givenBetween` is every party's "I gave", goods and sales included). Contract:
   `suspend fun suppliersPaidBetween(from: Long, to: Long): Double` =
   `SELECT COALESCE((SELECT SUM(t.amount) FROM transactions t JOIN parties p ON p.id = t.partyId WHERE t.isDeleted = 0 AND p.isDeleted = 0 AND p.isCustomer = 0 AND t.isGiven = 1 AND t.entryKind != 'OPENING' AND NOT EXISTS (SELECT 1 FROM entry_items ei WHERE ei.entryId = t.id) AND t.timestamp >= :from AND t.timestamp < :to), 0) + COALESCE((SELECT SUM(b.totalAmount) FROM supplier_bills b WHERE b.isDeleted = 0 AND b.isPaidInFull = 1 AND b.ledgerEntryId IS NULL AND (b.partyId IS NULL OR b.partyId NOT IN (SELECT id FROM parties WHERE isDeleted = 1)) AND b.createdAt >= :from AND b.createdAt < :to), 0)`.
   A cash bill is paid when it was written (the drawer's day, F22); a bank bill's payment is its paired khata "I gave" (counted once, in the first sum); goods sent back are not a payment (the `NOT EXISTS` on the entry's goods).
4. Goods sent back to suppliers over a span: no query (the debit note is drawn one entry at a time). Contract: `suspend fun supplierReturnsBetween(from: Long, to: Long): List<SupplierReturn>` = the khata "I gave" rows of live suppliers in `[from, to)` that carry goods (`EXISTS (SELECT 1 FROM entry_items ei WHERE ei.entryId = t.id)`), with their lines; the figure is the entries' amounts (what the supplier's khata was lowered by), never the lines re-priced.
5. What is still owed on each bill: no stored field (a bill keeps no balance; D14). Contract: one pure function `BillOwed.allocate(bills: List<BillSummary>, owed: Map<Long, Double>): Map<Long, Double>` (bill id to what is left on it), laying each supplier's debt on his credit bills newest first as `CashFlow.items` does, so the bell, the Bills screen and Hudhud's card can read one rule once the owner chooses it. BUILT 15 Dec 2026 (D15-03, BC-1144) as `BillOwed.lay` (the rule, read by `CashFlow.items`) and `BillOwed.onList(bills): Map<Long, Double>` (the screen's list, read by both screens and the card).

### Figure tests, counts and faults (batch B5)

One more desktopTest file on `AnswerFigureBase`: `AnswerFiguresPurchaseTest` (7 tests). It writes an invented book by the DAO calls the screens make (a credit bill part paid in cash and part sent back, a cash bill, a bank bill with an unpriced line, a bill on the last millisecond of last month, an old bill paid in full, a binned supplier's cash and credit bills, a bill binned by itself, two suppliers named alike, a supplier owed only from his opening balance, an order received once) and compares each card's number with the test's own arithmetic and with the screen's rows (the Bills screen's `observeBills`, its row status and "You owe", the register's lines, the drawer's `otherOut`, the day book's bills paid). Room test, so CI's `:shared:desktopTest` is its first run (listed in `desktop_tests_excluded.txt`); where it was written it was type-checked against the real sources with stub Room annotations (no error in it). The rule tests (`BinnedPartyFiguresRuleTest`, two more tests; `BillOwedTest`, five) are plain Kotlin and ran here: 16 OK, after failing first on the unfixed code.

VERIFIED now: C: F22, F79, F80, F81, F82, F83, F84, F85, F86. Counts (rows, VERIFIED) before and after: C 55, 0 to 63, 9 (NOT_AVAILABLE 23 to 11: the field rows now carry the formulas that name their columns; they keep their own rule, PARTIAL). Two capability rows elsewhere moved INFERRED to PARTIAL because a new formula names their file (one in F, the day book; one in L, the register). Total 688 rows, 32 VERIFIED to 696 rows, 41 VERIFIED.

Faults found and fixed in this batch (each a wrong money figure: failing rule test first, then the fix, as BC-1051):

1. BC-1141, FIXED. A binned supplier's bills (binning him never bins them) were in the purchase register (lines and total), the day book's bills paid in cash and the drawer's cash out, while the Bills screen and Hudhud's bill cards left them out. Measured on SQLite with the old and the new queries: Rashid 3,000.30 and Nadeem 2,000.20, Nadeem binned: 5,000.50 before, 3,000.30 after (each of the three); nobody binned: 5,000.50 both ways. `cashBillsBetween`, `billsAndStaffCashBetween`, `purchaseRegister` carry the NULL-safe clause; the rule test now covers every SELECT over `supplier_bills`. Note for the owner: a supplier binned on a day his cash bill was paid now leaves that cash in the drawer's expected figure, as a binned customer's cash payment already did (BC-981).
2. BC-1142, FIXED. Hudhud's bills card counted every credit bill ever written as unpaid (and due) after the supplier was paid in full; it now reads the Bills screen's rule (`BillOwed`: not paid at once, supplier's balance below nought). Invented: 10,000.50 on credit due yesterday, then paid in full in the khata: "1 bill, due: 1" before, "Every supplier bill is paid." after.

Not changed, written down: D13 (the card's "You owe suppliers" is every supplier, the screen's only those with a bill), D14 (which bill is still unpaid: the screen and the card by the supplier's balance, the bell newest first), F79 (a binned supplier's order is still listed, on the Orders screen and the card alike), F82 (a bill dated ahead of now is left out of the ranking until its day, while the count card's month includes it), F85 (goods sent back are in what was "given" to a supplier, as his page shows them; contract 3 above is the money-only figure).


## Domains P (the Zakat page) and L (the reports) (plan item 5B, batch B6, 15 Dec 2026)

Plan note: "existing figures; a scholar's limit". Same method and register as batches B1 to B5. Before the batch P had 7 rows and no VERIFIED one; L had 28 rows and one (F84, which the join had moved here from C: homed back in C by a named override).

Rows (before, after): P 7 rows with 0 VERIFIED, then 11 rows with 8 VERIFIED (F35, F36, F37, F38 and the four new ones F87 to F90); L 28 rows with 1 VERIFIED, then 31 rows with 12 VERIFIED once F84 is back in C (F09, F10, F11, F12, F13, F14, F49, F62, F91, F92, F93, F94). The screen, tile, section and document rows stay PARTIAL or INFERRED: a figure test proves a figure, not that a page opens.

Formulas written (`docs/formula-book.tsv` and `.md`), each from the schema and the screens: F87 the money customers owe that the Zakat page counts as certain, F88 the doubtful receivables (kept out of the wealth unless the owner ticks them), F89 what the shop owes others, F90 the verdict against the nisab (the page's three result lines), F91 the Khata Report's four figures (entries, parties, gave, got) over a window with both ends in, F92 Insights' sold so far today and entries today, F93 this month against last month so far (the percent), F94 the twelve bars. F91 is homed in L by a named override in `join_capability_contracts.py`, and so is F84 in C.

The Zakat page, as its figures are made (read in the code, 15 Dec 2026). The page asks the owner for three things that are never stored: the metal price (silver or gold, per tola or per gram), the cash and stock, and the tick for the doubtful debts; the nisab, the wealth, the Zakat due and the verdict are worked from those and from four ledger lines the book gives (`observeZakatBalancesByParty`, then `Zakat.fromParties`, one party at a time: what a party in credit owes in all caps what is counted from him, a red kind lowers the other kinds in proportion, a party at nought or below is deducted whole). The app states figures and never a ruling (D15-09): the doubtful debts left out by default, the Qarz-e-Hasna counted as a receivable and what is deducted are its own documented design, and the knowledge cards K701, K702 and K703 keep their scholar flag for a qualified Hanafi scholar. These tests hold that arithmetic, not a fiqh position. The assistant's only Zakat card is the Qarz one; it is the page's Qarz line party by party.

### Query contracts: fields with no safe query (written, not built; Hudhud does not answer these)

Gate H6: none of these may answer until it is built with its own figure test and its formula row is VERIFIED.

1. The Zakat result (nisab, wealth, due, verdict): the typed price, cash and stock are not stored, so there is nothing to query, and the owner's own numbers cannot be guessed. The assistant may say the page's four ledger lines (F87 to F89, F38) and where the page is, and never "your Zakat is X". Contract if the owner ever wants it said: one pure function `ZakatPage.of(inputs: ZakatInputs, price: Double, gold: Boolean, perTola: Boolean, cashAndStock: Double, includeDoubtful: Boolean): ZakatPage(nisab, wealth, due, meetsNisab)`, called by the phone page, the computer page and a card alike (today the two pages each repeat the three calls), with the typed values kept as device settings only if the owner asks. Not built.
2. The Zakat ledger lines on a card ("how much owed to me counts for Zakat"): the rows exist (`observeZakatBalancesByParty`, a Flow) and F87 to F89 are VERIFIED, but no card reads them. Contract: `suspend fun zakatInputsOnce(dao: KhataDao): ZakatInputs = Zakat.fromParties(dao.observeZakatBalancesByParty().first())`, REPORTS-gated like the Qarz card (the page itself opens for any role), with the page's own words and the scholar flag in the same card.
3. Insights on a held clock: `Insights.thisMonth` and `Profit.thisMonth` read `System.currentTimeMillis()` and `Calendar.getInstance()` themselves, as the screens do; the cards read `AnswerEnv.now()`. They agree because the whole month is the same on one day, but "this month so far" (F93) and "today so far" (F92) cannot be asked on a held clock. Contract: `Insights.thisMonth(dao, now: Long = System.currentTimeMillis())` with the default keeping every screen as it is. Not built (it edits an existing function).
4. The Khata Report over a window on a card: `entriesInRangeTotals(from, to)` exists and is safe (it joins the live parties), both ends in; a card needs the span words turned into `[from, to]` with the last millisecond of the last day, as the report's own day picker does (not `Hudhud.span`'s `[from, to)`). Not built.
5. Cash flow over 60 and 90 days: `AnswerAdvisor.outlook(dao, parties, today, days)` takes the days, the card fixes 30. Contract: the card's window word picks 30, 60 or 90, as the page's three buttons do. Not built.

### Figure tests, counts and faults (batch B6)

Tests (desktopTest, Room: CI is their first run; listed in `desktop_tests_excluded.txt` as "Room DAO: CI only"): `AnswerFiguresZakatTest` (F35 to F38, F87 to F90: an invented book with two parties of one name, a binned party and a binned entry, a doubtful kind in the red, a loan part paid back, a loan paid back whole, a sum of two loans paid back that is 3,750.2999… in binary), `AnswerFiguresInsightsTest` (F12 to F14, F92 to F94: every window edge, a binned customer's live entry, the counter's ticket, the twelve bars), `AnswerFiguresReportsTest` (F91, F09 to F11), `AnswerFiguresCashFlowTest` (F49, F62: a plan, cheques in and out, a harvest day, a late and an undated bill, a binned customer's cheque). `ZakatPageFiguresTest` (jvmSharedTest) holds the page's arithmetic without a database and was run here: 6 tests OK. The same Zakat book was also run through the DAO's SQL on SQLite and the share rule worked by hand: 7,100.60 certain, 3,000.30 doubtful, 2,701.35 Qarz-e-Hasna, 6,500.65 owed, the same as the tests expect.

Faults found: BC-1230 (OPEN, not money): Insights cuts its percent toward nought and the assistant's trend card rounds it; 1,129.00 against 1,000.00 reads "up 12%" on the page and "+13%" on the card. The repro is kept in `AnswerFiguresInsightsTest` as an `@Ignore`d test until the owner chooses one rule. No wrong money figure was found in the Zakat page, Insights, the profit, the Sales report, the Khata Report or the cash flow.

Differences written down and NOT changed: the Zakat page opens for any role while the assistant's Qarz card is REPORTS (stricter by design); Insights' "entries today" counts to the moment of reading while the assistant's activity card counts the whole day (they differ only by an entry dated later today); the Khata Report's window has both ends in (`BETWEEN`) while every span elsewhere is `[from, to)` (the report's own pickers hand it the last millisecond of the last day); the Sales report's revenue is the sales total only where no tax is added (D2); the report keeps its net back with a dash until every line has a cost, Insights' net does not (the 25 Oct 2026 audit).


## Domains I, J, M, N and O (staff, loyalty, settings, backup, bin, audit) (plan item 5B, batch B7, 15 Dec 2026)

Plan note: "read only; role limits; WITHHELD columns never". Same method and register as batches B1 to B6. Before the batch: I 39 rows, J 32, M 46, N 24, O 18, none VERIFIED; F47 (points earned) and F48 (the shift drawer) were the only formulas and had no figure test.

Rows (before, after): I 39 rows with 0 VERIFIED, then 45 with 7 (F48, F95 to F100); J 32 with 0, then 35 with 4 (F47, F101, F102, F103); M 46 with 0, then 47 with 1 (F104); N 24 with 0, then 26 with 2 (F105, F106); O 18 with 0, then 20 with 2 (F107, F108). Total 704 rows with 61 VERIFIED, then 718 with 77. F104, F105 and F107 read no table (the profile, times kept on the device) or name a customer table first, so they are homed by a named override in `join_capability_contracts.py` (M, N, O). The screen, tile and document rows stay PARTIAL or INFERRED.

Formulas written (`docs/formula-book.tsv` and `.md`), each from the schema and the screens: F95 the staff list (count, role, phone, salary), F96 one person's month, F97 the month's salaries still to pay, F98 what was paid over a span, F99 the days away, F100 the shifts of a span, F101 one customer's points, F102 who earned most, F103 a company scheme's purchases and slab, F104 the shop profile card by role, F105 the backup's state, F106 the book seal's newest day, F107 what the bin holds and an account's worth, F108 the activity card's audit counts. F47's rounding line said "whole points"; the code rounds to two places (1,500.50 at 2 per 100 earns 30.01): the line is corrected.

Role limits, as tested. Staff cards (F95 to F99): the owner only (STAFF); a manager and a cashier are told "only the owner can see this" with no figure, no name and no secret. The shift, loyalty, scheme-amount and activity cards (F100 to F103, F108): REPORTS, the owner and a manager; a cashier is refused (schemes: names, dates and the running count are told to all). The shop card (F104): name, address, phone, currency, trade and the Urdu name to everyone; email, tax number, country, bank, terms and the paper settings to the owner only, and the whole-profile card leaves them out for the others. The backup line (F105) is told to every role (the earlier decision, D18); the seal line (F106) is the owner's.

WITHHELD columns. No figure counts, sums or shows any of them: the staff PIN's hash and salt, `book_settings` key and value, the profile's receipt header and logo design, `book_seals.tokens`, `audit_log.hash`. The tests write invented marker words into the staff PIN's fields, the settings table and the seal's tokens and read every role's cards back (none is on a card); the profile type the shop card reads has no receipt header, logo, PIN or hash member (a test holds that); the audit chain's seals are on no card. Two readers still pull a withheld column into memory without showing it (BC-1274, below).

### Query contracts: fields with no safe query (written, not built; Hudhud does not answer these)

Gate H6: none of these may answer until it is built with its own figure test and its formula row is VERIFIED.

1. A bin card ("what is in the bin"): no Hudhud card reads the bin. Contract: `suspend fun binHoldings(): BinHoldings(parties, entries, cash, cheques, bills, documents, schemes)`, each a COUNT with the filters of the `observeDeleted*` lists (the party's bin flag, the swept entries and a bill's own row left out); EDIT_BOOK-gated like the bin screen, the count only, never a name or an amount for a role below it.
2. What a binned account is worth, as a restore gives it (BC-1273): `suspend fun binnedPartyWorth(partyId: Long): Double` = `SELECT COALESCE(SUM(CASE WHEN t.isGiven = 1 THEN t.amount ELSE -t.amount END), 0) FROM transactions t JOIN parties p ON p.id = t.partyId WHERE t.partyId = :partyId AND p.isDeleted = 1 AND t.isDeleted = 1 AND t.deletedAt = p.deletedAt` and the matching count, so the bin's "owes Rs X, N entries" equals the balance after the restore. Not built: it replaces the two readers the bin screen calls.
3. Audit counts by span in SQL (BC-1272): `suspend fun auditCountsBetween(from: Long, to: Long): List<ActionCount>` = `SELECT action, COUNT(*) AS n FROM audit_log WHERE timestamp >= :from AND timestamp < :to GROUP BY action`, and `suspend fun auditUsersBetween(from, to): List<String>` for "by whom", so the activity card has no 5,000 cap. Not built (it edits `AnswerFacts.activity`).
4. A narrow seal reader (BC-1274): `SELECT sealedAt, leafCount FROM book_seals ORDER BY id DESC LIMIT 1` (a two-field type) for the note, in place of `latestSealHead` (which selects the signed tokens), and an audit read for the card without the hash. Not built.
5. The loyalty rows by kind (BC-1271): a stored kind (EARNED, SPENT, CLAWED_BACK) on each row, or a reader that pairs a return's negative row with its ticket, so "spent" is what the customer paid in points. Needs a schema change or a join on `loyalty.saleId`; the owner's choice. Not built.
6. A customer-keyed loyalty reader that asks the bin flag (BC-1270): `pointRowsBetween` and `getPartyName` joined to `parties` with `p.isDeleted = 0` (the NULL-safe clause of BC-1042). Not built (it edits two existing readers).
7. The payroll of a chosen month on a card, a removed person's month, daily copies, live devices, the heir's access, the viewer and the duplicate customers: the screens show them; no reader exists and none is needed to answer the plan's questions. A removed person's month cannot be priced (the app keeps no leaving date): the cards say so in one line and never guess.

### Figure tests, counts and faults (batch B7)

Tests (desktopTest, Room: CI is their first run; listed in `desktop_tests_excluded.txt` as "Room DAO: CI only"; each was type-checked against the real sources, as batch B6): `AnswerFiguresStaffTest` (F95 to F99 and the role refusal: an invented staff of four with a PIN hash and salt marker, an overpaid man, a removed man whose payment is in the span), `AnswerFiguresShiftTest` (F48, F100: float, tickets, a return, a customer's cash, the cashbook and a supplier's payment, a shift short by 50.00, a shift that opened in the last millisecond of yesterday), `AnswerFiguresLoyaltyTest` (F47, F101, F102, F103: a rule of 2 points per 100 and 0.50 a point, a voided ticket, an old row, a scheme with bills on both edges, a binned supplier's goods, a claimed scheme and a missed one), `AnswerFiguresSettingsTest` (F104, F105, F106: every shop facet for the owner, a manager and a cashier; the backup's seven-day edge and failed and other-phone order on a held clock; the seal note; the sweep with invented markers; the profile type has no withheld member), `AnswerFiguresBinAuditTest` (F107, F108: the seven bin kinds counted by hand, an account's worth against its balance after restore, the activity card's edges, the audit chain, the cashier refusal). Counts: 7, 3, 8, 8 and 7 tests (33); 4 of them are `@Ignore`d repros of open faults and are not named as proof: BC-1270 and BC-1271 in the loyalty file, BC-1273 and BC-1272 in the bin and audit file. Nothing in the engine, the readers or the words was changed.

Faults found (all OPEN, repro kept as an ignored test; no money figure on a card was found wrong, no role or privacy leak found):

1. BC-1273, OPEN (a decision figure, money). The bin's worth for an account includes an entry that was deleted on its own before the account was binned, and a restore leaves that entry in the bin. Invented: 5,000.50 given, 1,000.00 got, 250.00 given and deleted earlier: the bin says 4,250.50 and 3 entries, the account holds 4,000.50 after the restore.
2. BC-1272, OPEN (silent undercount). The activity card reads the newest 5,000 audit rows, the Audit screen 500. Invented: 5,100 ticket rows today and three deletes 40 days ago; "all time" counts none of the three.
3. BC-1271, OPEN (wrong words). A return's claw-back of earned points is told as points spent. Invented: 20.00 earned on 1,000.00, the ticket returned, "Spent 20.00"; the balance 0.00 is right.
4. BC-1270, OPEN (low). A customer in the bin with live loyalty rows (only from live sync or a merge) is named in "who earned most".
5. BC-1274, OPEN (low, nothing shown). `latestSealHead` reads `book_seals.tokens` and `latestAudit` reads `audit_log.hash` into memory; no card prints either (swept).

Differences written down and NOT changed: the "paid to the staff" card counts a removed person's payments while the Staff screen's cards list active people only (D16; 12,000 against 9,000 in the invented book); the staff card lists in id order, the screen by name; the cards for a named removed person say "No staff yet" (`leaves` handles him); the backup card is told to every role while the Backup screen is the owner's (D18, the earlier decision), and says "No backup yet" even on an empty book where the bell waits for a first customer; a scheme's purchases keep a binned supplier's goods (M45); the shop card tells the shop's own name, address and phone to everyone; the loyalty and shift cards are REPORTS, the Staff cards STAFF.

## Domains E, K and Q (returns, invoices, trade-wise) (plan item 5B, batch B8, 15 Dec 2026)

Plan note: "read only; role limits; WITHHELD columns never". Same method and register as batches B1 to B7. Before the batch: E 35 rows, K 39, Q 6, none VERIFIED; F46 (a return's total), F43 (invoice totals), F51 (an invoice from a ticket) and F64 (the season book) were the only formulas and had no figure test.

Rows (before, after): E 35 rows with 0 VERIFIED, then 41 with 7 (F46, F109 to F114); K 39 with 0, then 45 with 8 (F43, F51, F115 to F120); Q 6 with 0, then 11 with 6 (F64, F121 to F125). Total 718 rows with 77 VERIFIED, then 735 with 98. F123, F124 and F125 are homed in Q by a named override in `join_capability_contracts.py` (their first function sits in AnswerFacts.kt, the phone's TradeFeatures.kt and HudhudRanks.kt, none a single-domain file; F124 reads no table). The screen, tile and document rows stay PARTIAL or INFERRED; the field rows stay PARTIAL (a field is linked to a figure test only through its formula, as before).

Formulas written (`docs/formula-book.tsv` and `.md`), each from the schema and the screens: F109 the returns card (count, worth, refunded), F110 what a returned unit was paid for and the return's total, F111 a return's effect on the balance and the cash, F112 the goods that came back, F113 the reasons and the ways, F114 the voided bills and returns, F115 a document's total on the list against on paper, F116 the invoices made over a span, F117 the invoices with money due, F118 the last invoice, F119 the Documents page's counts and this month's invoice money, F120 money received carried up a document chain, F121 the two seasons the Seasons page shows and where it starts reading, F122 who still owes for a season, F123 the season on an entry as the assistant tells it, F124 the features only a trade shows (seasons, spray advice, inspector's details), F125 the season the assistant ranks over. Seven disagreements are written as D21 to D27 in the formula book.

Role limits, as tested. Returns (F109, F112 to F114): the count is told to every role; the worth, the refunded sum, the row amounts, the goods' worth and the voided worth are REPORTS (owner and manager); a cashier is told how many and no money, and for the goods card that it is not for the role. Invoices (F116, F117): the count and the number due are told to every role; the sums are REPORTS. The last-invoice card (F118) tells the earlier totals to every role, as the Documents screen, which no role gate closes (D25: a difference, not changed, not an owner-only figure). The Seasons page and the season on an entry (F121 to F123) are open to every signed-in role, as their screens. No owner-only figure was told to a cashier or a manager. No role leak was found.

WITHHELD columns. None of the catalog's 13 withheld columns and 2 profile fields belongs to E, K or Q (the list above has no E, K or Q line), so no test sweeps for one. The tests read every card's lines, rows, figure and sub-lines.

### Query contracts: fields with no safe query (written, not built; Hudhud does not answer these)

Gate H6: none of these may answer until it is built with its own figure test and its formula row is VERIFIED.

1. Invoice totals from one rule (BC-1310): `suspend fun invoiceTotalsBetween(from: Long, to: Long): List<InvoiceTotal>` that reads the invoice and its live lines and returns the `InvoiceMath.totals` grand total (rounded step by step) with the status, so the list, the card and the due card read the same number; the three SQL copies in `observeDocPage`, `observeInvoicesFrom` and `observeInvoices` would call it. Not built (it edits three existing readers).
2. Invoices made over a span without the cancelled (BC-1311): the same reader with `status <> 'CANCELLED'` and `kind = 'INVOICE'`, and a count beside it; the card's count, the page's 'this month' and the due card then agree. Not built.
3. Return tallies in SQL (BC-1313): `suspend fun returnTalliesBetween(from: Long, to: Long): List<ReturnTally>` = `SELECT reason, refundMethod, COUNT(*), SUM(total), SUM(refundAmount) FROM sale_returns WHERE status = 'done' AND timestamp >= :from AND timestamp < :to AND (partyId IS NULL OR partyId IN (SELECT id FROM parties WHERE isDeleted = 0)) GROUP BY reason, refundMethod`, with no row limit, so the reasons and ways cards have no 500 cap. The same for voided documents by kind. Not built (it edits `returnReasons`, `returnWays`, `voided`).
4. Goods' worth that agrees with the returns (BC-1312): `returnedGoodsBetween` summing the rounded `lineTotal` of each return line instead of quantity x the stored paid rate; to be checked in its figure test that the lines of a return add to the return's total, the last line taking the remainder. Not built.
5. A customer's returns: "what did Bilal bring back" has no card; a reader `returnsOfParty(partyId, from, to)` with the same bin and voided rules as F109, REPORTS-gated for amounts. Not built.
6. The Seasons page as a card: "who owes for this Kharif" has no card (the assistant tells only the season on an entry and ranks over a season); contract: `suspend fun seasonOwing(season: SeasonBook.Season): List<PartySeason>` built on `SeasonBook.book` over the page's own three readers, agri shops in a country with seasons only (F124), open as the Seasons screen is. Not built.
7. Not answerable by design: an invoice's note, the sale's template id, the document's uid and the other structure columns (ids and flags) of `invoices`, `invoice_items`, `sale_returns`, `sale_return_items`; the screens show them, no figure needs them.

### Figure tests, counts and faults (batch B8)

Tests (desktopTest, Room: CI is their first run; listed in `desktop_tests_excluded.txt` as "Room DAO: CI only"; each was type-checked against the real sources with the stub-Room method of batches B6 and B7, and a file with three deliberate errors was type-checked beside them to show the check does report errors in test files): `AnswerFiguresReturnsTest` (F46, F109 to F114 and the role check: Ali, Bilal and Shazia with tickets of 3 x 100.00 less 20.00, a tax ticket of 110.00 and 55.00, a round-off ticket of 100.50 and 100.50, a return at the first moment of the day and one at the last millisecond of the day before, a voided return of 60.00, a binned customer's return; today 3 returns worth 530.25 and 350.25 refunded; the last return takes the remainder, 93.33 and 186.67 = 280.00; over-sold refused), `AnswerFiguresInvoiceTest` (F43, F51, F115 to F120 and the role check: four invoices of 14,128.22 in the span and 7 in 'All', the due card's 2,725.47 with one late and one unrecorded, an invoice from four tickets of 294.00, 201.00, 117.00 and 118.00, a voided ticket giving none, a sales order's 5,500.55 through the challan to the invoice with 4,500.55 left), `AnswerFiguresSeasonTest` (F64, F121 to F123: Hamid, Bilal, Zubair, Rashid with a Qarz-e-Hasna loan of 5,000.00, Qasim with an untagged credit, a supplier, a binned customer and a deleted entry; this Kharif 4 customers owing 9,400.00; the Rabi before 2 customers given 12,501.25, cleared 8,501.00, 4,000.25 out; the page read as the two screens read it; the season word told only where the shop keeps seasons).

Plain tests (jvmSharedTest; run in the harness here with `SeasonBook.kt`, `PaymentRadar.kt` and `EntryItem.kt` passed as extra sources, which `deps.txt` does not list): `SeasonRuleFiguresTest` (F121, F124, F125: the first moment of each season, the page's window, the ranking's season against the book's in every month of two years, only Pakistan and India keep seasons) and `TradeGateSourceTest` (F124: the phone's and the computer's gates for seasons, spray advice and the inspector's details held equal as source text, since the screens are not callable from the shared tests).

Counts: 29 tests written (7 returns, 11 invoices, 4 seasons, 4 season rules, 3 trade gate), 24 running and 5 ignored repros; of the running ones 18 are Room tests that run first in CI and 6 are plain tests run here. 21 new VERIFIED rows (F46, F109 to F114; F43, F51, F115 to F120; F64, F121 to F125). F124 is VERIFIED on a source-text test only: the Seasons section, the season row and the spray advice cannot be called from the shared tests.

Faults found (all OPEN, repro kept as an ignored test, none fixed here: faults are registered as classes, not repaired one by one):

1. BC-1310, OPEN (money, one paisa). A document's total on the Documents list, the invoices card and the last-invoice rows is unrounded SQL; the paper and the due card use `InvoiceMath.totals`. Invented: 84.25 with 18% tax is 99.42 on paper and 99.41 on the list; paid 99.41, the due card says due 0.01 and the page says nothing is due. Two more measured: 324.67 against 324.68; 217.23 against 217.22.
2. BC-1311, OPEN (money). The invoices card counts and adds a cancelled invoice, and 'All N' counts it; the page's 'this month' and the due card leave it out. Invented: Ali 2,000.00 and Noor 5,000.50 cancelled: the card says 2 and 7,000.50, the page's rule gives 1 and 2,000.00.
3. BC-1312, OPEN (money, one paisa). The goods-returned card's worth is unrounded quantity x rate, the returns' totals are rounded per return. Invented: two single-bag returns of a 3 x 100.00 less 20.00 ticket: the returns card adds 186.66, the goods card says 186.67.
4. BC-1313, OPEN (silent undercount, money on the ways card). The reasons and ways cards read the newest 500 returns and the voided card the newest 200 of each kind, and do not say so. Invented: 501 returns of 1.00: the ways card says 500 and 500.00.
5. BC-1314, OPEN (low). A book with no chosen trade is read as agri on the computer and as no trade on the phone (the owner's decision of 10 Nov 2026 was applied to the phone only). The computer asks for the trade at the first opening, so the gap is short.

Differences written down and NOT changed: the last-invoice card shows earlier totals to every role as the open Documents screen does (D25); the computer's 'this month' invoice money has no upper bound, so an invoice dated after the month's end is in it and in no card for the month (D26, no class registered: the owner has not said which side is right); the counter's returns list stays whole for a binned customer so his return can still be opened, while every card leaves it out (BC-1041, the earlier rule); the returns card lists the newest five rows only; the goods card says so when a span has more than 3,000 lines and the other cards do not (BC-1313).

Left for a later batch: the query contracts above are written, not built; the phone and computer screens for these figures are not callable from the shared tests (the figure tests replay what each screen reads); the trade gate is held by source text only; the Seasons and Documents screens' own text is not compared with the cards' words.

### Batch F2 (15 Dec 2026): the B8 money faults fixed, and three loyalty faults of batch F1

The owner's decisions (D15-19) built: query contracts 1 to 4 above, and contract 6 of batch B7. BC-1310: the four document lists read each document with its lines (`InvoiceWithLines`, a Room relation) and make the row by `InvoiceMath` (no SQL copy of the total is left); the lines' sum is added as decimals so the reading order cannot move it (`InvoiceMath.subtotalOf`). 84.25 with 18% tax is 99.42 on paper, on both platforms' lists and on the cards. BC-1311: one rule for an invoice made (`InvoiceSummary.isInvoiceMade`: an invoice not cancelled) for the invoices, activity and last-invoice cards and the computer's month money, and `observeDocCount` leaves a cancelled document out ('All N'); the list still shows it, marked cancelled. BC-1312: the goods card prices each line by the return's own rule and lets the last line of a return take what is left of its total (`ReturnTallies.goods`): 186.66 on both cards. BC-1313: the reasons, ways and voided cards count in SQL over the whole span (`returnReasonsBetween`, `returnWaysBetween`, `voidedSalesCount`, `voidedReturnsCount`), the rows are the newest five. BC-1314: the computer's screens read a trade never chosen as no trade (`TradeKit.chosen`); its assistant's own copy (`HudhudPane`, frozen for a training run) is BC-1330, open. BC-1320: one customer's points are read by his id, every row (`pointMovesOfPartyBetween`). BC-1321: a void's floor row is told as kept from going below zero by a voided bill, never earned (one new word in nine languages). BC-1270: a binned customer is in no points figure and named on no points card (`livePartyName`). Found and registered, not fixed: BC-1330 (above) and BC-1331 (a book merge that renumbers a clashing ticket or return leaves its loyalty rows' notes on the old number, so the cards and a later void read their kind wrong).

Tests: AnswerFiguresInvoiceTest, AnswerFiguresReturnsTest and AnswerFiguresLoyaltyTest (Room, CI first; the five B7 and B8 repros now run, four new tests), InvoiceOneRuleDesktopTest (CI: Invoice.kt does not compile in the harness), and the plain InvoiceOneRuleTest, ReturnTalliesTest, LoyaltyTallyTest and TradeGateSourceTest (the harness). Every new query was replayed in python's sqlite3 against the schema with the tests' rows, and every expected figure worked in python's decimal.
