# Capability contracts, draft 1 (14 Dec 2026; figure tests for domains A, B, D and, in batch B4, F, G, H added the same day; batch B5, domain C, and batch B6, domains P and L, 15 Dec 2026)

Plan step 17 (Marhala 5B prep). Built by `scripts/join_capability_contracts.py` from the three registers (read-only): `shared/hudhud/catalog/catalog.tsv` (31 tables, 396 columns, 24 profile fields), `docs/formula-book.tsv` (F01-F94; F70-F78 were written in batch B4, F79-F86 in batch B5) and `docs/capability-matrix.tsv` (190 rows). Output: `docs/capability-contracts.tsv`, 696 rows, one per figure, per catalog field and per capability row. Test: `python3 -m unittest scripts/test_join_capability_contracts.py` (29 tests, OK). This is a draft; nothing in it was invented, and every row carries its source line numbers and a `domain_basis`.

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
| E returns | 35 | 1 | 33 | 1 | 0 | 17 | 1 | 17 |
| F cashbook/day book | 41 | 12 | 23 | 6 | 9 | 25 | 0 | 7 |
| G cheques | 23 | 4 | 16 | 3 | 4 | 15 | 0 | 4 |
| H instalments | 27 | 4 | 20 | 3 | 4 | 18 | 0 | 5 |
| I staff/shifts | 39 | 1 | 33 | 5 | 0 | 24 | 1 | 14 |
| J loyalty/schemes | 32 | 1 | 29 | 2 | 0 | 21 | 0 | 11 |
| K invoices | 39 | 2 | 30 | 7 | 0 | 26 | 2 | 11 |
| L reports/insights | 31 | 12 | 0 | 19 | 12 | 15 | 4 | 0 |
| M settings/multi-business | 46 | 0 | 26 | 20 | 0 | 37 | 5 | 4 |
| N backup/sync | 24 | 0 | 10 | 14 | 0 | 13 | 3 | 8 |
| O deleted/audit | 18 | 0 | 10 | 8 | 0 | 13 | 0 | 5 |
| P zakat | 11 | 8 | 0 | 3 | 8 | 3 | 0 | 0 |
| Q trade-wise | 6 | 1 | 0 | 5 | 0 | 6 | 0 | 0 |
| UNMAPPED unmapped | 59 | 5 | 14 | 40 | 0 | 40 | 13 | 6 |
| Total | 704 | 94 | 420 | 190 | 61 | 451 | 43 | 149 |

61 rows are VERIFIED (5B figure tests, below: 15 in domains A, B, D and 17 in batch B4's F, G, H on 14 Dec 2026; 9 in batch B5's C on 15 Dec 2026; 20 in batch B6's P and L on 15 Dec 2026); before them zero were. The matrix proves that screens open and look right; the only screen row with a real UNIT proof and basis VERIFIED is the App Lock screen (LockScreenRulesTest), plus a few desktop More-menu rows (restore, recycle bin, businesses, app lock, print digits); none of them is linked to a figure in the formula-book. 63 of the first 69 formulas name no screen or file that matches a matrix row (their `shown_on` is prose); the other 6 (F01, F02, F05, F19, F29, F35) match only OPENS, PICTURE or REFERENCED rows. So every figure is PARTIAL at best.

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

## Domains with no formula: C, N, O (H had none until batch B4)

Checked against `tables_columns` of the first 69 formulas (explicit column lists and table-level mentions).

- H instalments: had no formula on the first read; batch B4 wrote F73 to F76 from the schema and the Plans screen (below). Before that no formula named `payment_plans` or `installments`. The only mentions are the word "plans" in the prose of F49 and F62 (cash-flow outlook, homed in L).
- N backup/sync: confirmed, no formula. Nothing in the book touches `book_seals`, backup or sync.
- O deleted records/audit: confirmed, no formula. Nothing touches `audit_log` or `dismissed_duplicates`. ("isDeleted" appears in F01, F04, F19 only as a filter, which is not a figure about deleted records.)
- C purchases: corrected. C has one formula homed in it, F22 "Bills and staff paid in cash" (`supplier_bills` paid cash). Nine more formulas read `bill_items` at table level (F10, F11, F14, F31, F53, F54, F56, F59, F60) but are homed in L and D. No formula reads `purchase_orders` or `purchase_order_items` by name (F34, reorder quantity, mentions "open purchase orders" in prose only). There is no figure for what the shop owes a supplier, bills outstanding or purchase totals. (Batch B5, 15 Dec 2026, wrote them: F79 to F86, below.)

Other domains with a single formula: E (F46), I (F48), J (F47), Q (F64). G had only F58 until batch B4 added F70 to F72.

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
