# WIN-B report: Windows money pages (22 Dec 2026)

Branch `batch-win-b-22dec`, base 940c590f. All 53 findings have code. The module has never been compiled with the real Compose and Room libraries: CI is the first real compile.

## Findings
| Finding | Priority | Commit | Files (desktop/.../desktop/) | Test |
|---|---|---|---|---|
| RK-002 | P0 | a72a124e | RecordsPanes | BillTypedNameTest |
| RK-004 | P0 | a72a124e, f0a27316, c51df791, b58a3e79 | BillEdit, CashbookPane, ChequesPane, CounterSalePane, InventoryPane, OrdersPane, ProductEdit | CashEditDeskTest |
| RK-009 | P1 | c51df791 | CounterSalePane | none of its own |
| RK-015 | P1 | a72a124e | RecordsPanes | none of its own |
| RK-033 | P1 | b58a3e79 | InventoryPane | none of its own |
| RK-051 | P1 | f0a27316, c51df791, b58a3e79 | BillEdit, CashFlowPane, CashbookPane, ChequesPane, CounterSalePane, CounterSettings, OrdersPane, ProductEdit, RecordsPanes, SchemesPane, SeasonsPane | SafeScopeTest |
| RK-085 | P1 | b58a3e79 | InventoryPane, OrdersPane | StockCountDeskTest |
| RK-088 | P1 | a72a124e | BillForm, RecordsPanes | BillSaveTest |
| RK-144 | P1 | b58a3e79 | InventoryPane | none of its own |
| RK-145 | P1 | a72a124e | RecordsPanes | BillDueDayTest |
| RK-209 | P1 | a72a124e, b58a3e79 | OrdersPane | ReceiveMissingRateTest |
| RK-210 | P1 | c51df791 | CounterSalePane | none of its own |
| RK-211 | P1 | f0a27316 | CashbookPane | ZReportDayMatchTest |
| RK-222 | P1 | c51df791 | CounterSalePane | none of its own |
| RK-226 | P1 | f0a27316, c51df791, b58a3e79 | CashFlowPane, CashbookPane, ChequesPane | FigureFitTest |
| RK-232 | P1 | c51df791 | BillEdit, BillForm, ChequesPane, CounterExtras, CounterSalePane, CounterSettings, InventoryPane, InvoiceForm, OrdersPane, ProductEdit, RateListPane, RecordsPanes, SchemesPane, SeasonsPane, ThermalReceipt | ControlSemanticsTest |
| RK-249 | P1 | b58a3e79 | InventoryPane | StockTransferCancelTest |
| RK-250 | P1 | a72a124e, b58a3e79 | RecordsPanes, SchemesPane | FormStaysOnFailureTest |
| RK-251 | P1 | f0a27316 | ChequesPane | ChequeRefusalSaidTest |
| RK-252 | P1 | a72a124e | BillForm | BillTypedNameTest |
| RK-035 | P2 | b58a3e79 | ProductEdit | none of its own |
| RK-036 | P2 | f0a27316 | ChequesPane, RecordsPanes | none of its own |
| RK-053 | P2 | b58a3e79 | ProductEdit | none of its own |
| RK-083 | P2 | a72a124e | BillEdit | none of its own |
| RK-129 | P2 | a72a124e | RecordsPanes | none of its own |
| RK-151 | P2 | a72a124e | BillEdit | none of its own |
| RK-152 | P2 | b58a3e79 | ProductEdit, SchemesPane | HalfPairTest |
| RK-167 | P2 | a72a124e (not named in its message) | RecordsPanes | none of its own |
| RK-213 | P2 | b58a3e79 | InventoryPane, OrdersPane | none of its own |
| RK-216 | P2 | b58a3e79 | OrdersPane, SchemesPane | none of its own |
| RK-235 | P2 | b58a3e79 | InventoryPane, RecordsPanes | none of its own |
| RK-239 | P2 | b58a3e79 | OrdersPane | none of its own |
| RK-246 | P2 | f0a27316, c51df791 | CashbookPane, ChequesPane, CounterSalePane, Documents, RecordsPanes | none of its own |
| RK-253 | P2 | a72a124e | RecordsPanes | DocOpenOldTest, DocPreviewRefreshTest, BinPhotosTest |
| RK-254 | P2 | b58a3e79 | RateListPane | none of its own |
| RK-255 | P2 | f0a27316 | CashbookPane | none of its own |
| RK-256 | P2 | f0a27316, c51df791, b58a3e79 | BillEdit, CashbookPane, CounterSalePane, CounterSettings, InventoryPane, ProductEdit | none of its own |
| RK-257 | P2 | b58a3e79 | InvoiceForm, ProductEdit | ProductPriceAuditTest, InvoiceDiscountTest |
| RK-258 | P2 | a72a124e, f0a27316, b58a3e79 | CashEditDialog, CashbookPane, InventoryPane, OrdersPane, RecordsPanes | OrdersRowFitTest |
| RK-259 | P2 | a72a124e, b58a3e79 | BillEdit, InventoryPane, RecordsPanes, StockPane | LoadStateTest |
| RK-260 | P2 | c51df791 | CounterSalePane | CounterPickKeysTest |
| RK-261 | P2 | b58a3e79 | InvoiceForm | InvoiceDesignsTest |
| RK-262 | P2 | c51df791 | CounterSettings | none of its own |
| RK-283 | P2 | a72a124e (not named in its message) | BillEdit, BillForm, CashEditDialog, CashbookPane, ChequesPane, InvoiceForm, RecordsPanes, SchemesPane | none of its own |
| RK-284 | P2 | c51df791 | BillEdit, CashbookPane, CounterSalePane, InventoryPane, OrdersPane, RecordsPanes | none of its own |
| RK-285 | P2 | c51df791 | CounterSalePane | none of its own |
| RK-287 | P2 | c51df791, b58a3e79 | BillForm, CounterSettings, InvoiceForm | none of its own |
| RK-135 | P3 | a72a124e (not named in its message) | RecordsPanes | none of its own |
| RK-136 | P3 | f0a27316 | CashFlowPane, ChequesPane, RecordsPanes | none of its own |
| RK-158 | P3 | a72a124e | BillEdit, BillForm, InvoiceForm, RecordsPanes | none of its own |
| RK-265 | P3 | f0a27316, c51df791 | BillEdit, BillForm, CashbookPane, CounterExtras, CounterSalePane, CounterSettings, InventoryPane, InvoiceForm, OrdersPane, RecordsPanes, StockPane | ThermalReceiptTest |
| RK-266 | P3 | a72a124e | RecordsPanes | none of its own |
| RK-271 | P3 | a72a124e (not named in its message) | RecordsPanes | none of its own |

RK-283 needed no edit here: every multi-line box in the listed files goes through WIN-A's shared box, which lets Tab out (read in the code, not tried on a laptop).

## What ran
- Real JUnit runs, on this machine: 36 tests of 11 new classes pass (ControlSemantics, CounterPickKeys, DocPreviewRefresh, FigureFit, FormStaysOnFailure, HalfPair, LoadState, OrdersRowFit, SafeScope, StockCountDesk, StockTransferCancel). Most of them read the source text. The functions they call were copied word for word from the sources into one small file.
- Existing shared tests: 12 tests of CounterRecallPostingSource, InvoiceOneRule, DayCountCorrectionSource and TradeGateSource pass against this branch alone.
- Type check only (hand-written stand-ins for Compose and Room) on a merged tree of STRINGS, MONEY, DATA, SHARED-UI, WIN-A, WIN-C, WIN-D and this branch: the owned files and all new or changed tests have no type error of their own. What is left there is stand-ins that are missing (drawRect in Documents.kt, zxing in LabelSheet.kt). A planted error in a test was caught. The stand-ins cannot see a Composable called from a wrong place.
- Guards: check_repo_guards, check_dao_gates --ratchet, check_main_thread, check_word_keys, check_bug_classes, check_dark_colours, check_visibility, check_icon_direction, check_data_flows passed. merge_gate.sh was not run.

## Not run
BillSave, BillDueDay, BillTypedName, BinPhotos, CashEditDesk, ChequeRefusalSaid, DocOpenOld, InvoiceDesigns, InvoiceDiscount, ProductPriceAudit, ReceiveMissingRate, ThermalReceipt and ZReportDayMatch: type-checked only. BillOwedTest, CashFlowOneLoaderTest, HudhudMonthWindowTest, MinusBoxesSaveTest and ScreenProofTest: their lines and calls about these pages were read against the code only.

## For WIN-A or the integrator (Main.kt is not ours)
Until these are wired, the page works with its safe default and the named part does not.
1. BillsPane: pass `otherBooks = { picturesOfOtherBooks(businesses, activeBusiness) }`. Without it a replaced bill photo's old file is kept.
2. CounterSalePane: pass `shopPhone`. Without it the receipt has no phone number.
3. Host `CustomerWindow.Host(draft, shopName, paymentQr)` once in the window, so the customer screen outlives the counter page (W2-41).
4. Main's own InvoiceForm call: pass `busy` and save under a latch. Until then that one form can still save a document twice.

## Merge order
Needs STRINGS, MONEY, SHARED-UI and WIN-A in the tree. This branch does not compile alone.

## New word
`stock_nothing_low` (the Low stock filter with nothing in it) was not in the plan's list. The STRINGS branch already has it. PlanDueRuleTest.kt line 67 needs one edit, the same as PHONE-C asks for: apply it once.

## Addendum
Followed where it differs from the batch file: PartyPick in place of a rule of our own; a plan is refused only for a party the shop owes, a customer owing nothing is allowed with a line; goods arrived uses only the shared ReceiveMath; a hint says how to undo a wrong Damaged entry; H2-09, H2-13, H3-15 and H5-19 are done. The PartyByIdTest case is inside BillTypedNameTest. SHARED-UI's ReceiveDraft is used too, beyond contract C4.

## Limits and assumptions
- An order is still marked sent on Windows once WhatsApp has opened, not once it was sent.
- A price change's history line is written in the app's language of that day.
- A batch return does not check the quantity again inside its transaction.
- LabelSheet.kt needed no change.

## To check on a laptop
Page widths at 1366x768, Tab and arrow keys, Narrator, a paper receipt, a slow network printer, the customer screen, Esc during a transfer.
