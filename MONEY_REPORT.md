# MONEY batch report (22 Dec 2026)
Branch `batch-money-22dec`, worktree `/home/claude/work/wt-money`, base 940c590f. Not pushed, no CI, no APK.

## Read first
1. **Compiles only together with RELEASE-SEC.** `KhataDao.editStaff` calls `Access.staffChanged(id, row)` (contract C16, RELEASE-SEC's file). Until that commit is merged, `:shared` stops on this one name. If RELEASE-SEC is later than the first compile, merge its Access.kt commit with this batch.
2. **Shown past figures change** (owner is to be told): Insights' profit for customers' tickets loses the tax that was in it; the sales report's gross profit loses goods brought back on the khata; best sellers join a renamed product; cash flow counts one cheque once.
3. **Deviation, RK-007/A-02.** H6 expects "revenue 800". The report now shows revenue 1,000, returns 200, gross 320 (net kept 800). Counter returns are already shown that way, and revenue has to equal the sales total (BC-252, the assistant's sales card, HudhudParityTest). A second "revenue" would have been one figure with two rules. Gross profit is 320 on both pages, as asked.
4. **Deviation, RK-014/A-07.** `sales.invoiceId` points at the invoice, not the reverse, and no column says "made from a ticket", so per-line rounding could not be limited to those papers without moving old invoices. The coin between ticket and paper joins the paper's round-off when it is made. Ticket total = paper total; papers already made are untouched.
5. The app does not run the mending pass on open (its opener is not my file); every backup, the bin's purge and Windows' opening do. See HAND_OVER.

## How it was checked
Gradle, Room's KSP, Android and Compose code: NOT run here; CI is the first real compile of those. What did run is a scratch harness (outside the repo, `/home/claude/work/audit/tmp-money`): the real shared data/ui/words sources compiled with Gradle's own Kotlin 2.0.21, the DAO's own `@Query` text executed on real SQLite through a small stand-in for Room. It does not prove Room's grammar or KSP.
- Final sources, whole shared module (assistant files too): compiled clean. **1,539 tests run, 1,530 passed** (all of this batch's, the existing money, backup, sync and counter tests, and the assistant's figure tests). The 9 that did not: LegacyGoodsWritesTest's 2 need the app folder and pass there (2 of 2, run separately); 3 migration tests (PlayBookMigration, Schema45, Schema46), BellSourcesTest and 3 "copy changed after it was read" tests need the real Room (migrations, change signals, a checked exception passed through) and must be read in CI.
- Proof that the tests bite: the same tests on a copy with about 45 of the fixes taken out: each fix's test failed there (95 failures in all; about 30 of them only because that copy lacked the app and desktop folders some source tests read, or are the real-Room ones below). Tests of wholly new functions (StaffPaymentRemoveTest, PlanReopenTest, EntrySearchTest, the AuditedAddsTest addition) cannot compile without them.
- `check_repo_guards`, `check_main_thread`, `check_room_aliases` (485 queries), `check_book_columns`, `check_formula_book`, `gen_viewer_dao --check`, `check_hudhud_no_dao_writes`, `check_word_keys`, `check_data_flows`, `check_strings`, `check_visibility`: rc 0. `check_hudhud_readonly` was stopped by my 200 s limit, no verdict. `check_dao_gates --ratchet`: 2 lines, see HAND_OVER. `merge_gate.sh` as a whole: not run.

## Findings
| Id | State | Where (shared data/) | Test |
|---|---|---|---|
| RK-001, H6-01 | DONE (reader first, own commit) | BigKeys.kt, BackupCodec.kt parseRoot/exportTo, KhataDao purgeSupplierBill/purgeBinKinds/purgeParty/clearLostPointers, PointerMend.kt, DesktopDatabase.kt | PurgedBillBackupTest, BigKeysTest |
| RK-002, RK-015, RK-059 | DONE, one edit | KhataDao insertPlanAudited, recordPlanPayment, paidOnPlan; Installment.kt PlanRefused | PlanSideTest, PlanPaymentMethodTest, PlanClosesOnRealSumTest |
| RK-003 (C11) | DONE | PartyPick.kt, byte for byte | PHONE-C's |
| RK-004 | DONE, my part | saveStaffIfNameFree | EditFormKeepsSyncedFieldsTest |
| RK-007, RK-008 | DONE, one change (deviation 3) | profitSaleLinesBetween, khataReturnRowsBetween, Profit.between, SalesReport.compute, goodsRules | ProfitTaxAgreesTest, KhataReturnInSalesReportTest, EntryRulesInDaoTest |
| RK-012 | DONE | insertEntryNumbered, updateEntryWithItems, bill, cash, cheque, plan and staff audited writes | WrittenMoneyIsWholeCoinsTest |
| RK-013 | DONE, my half | observeEntriesWithItems, latestEntriesWithItems | StatementTiesTest |
| RK-014, RK-016 | DONE (deviation 4) | SaleInvoice.kt, NoteDocument.kt | TicketInvoiceSameTotalTest, DebitNoteEqualsEntryTest |
| RK-017, RK-018, RK-019, RK-020 | DONE | Sale.kt, Invoice.kt, CashFlow.kt, customerReceived*, SeasonBook/Staff/RestoreCheck/KhataDao | TaxHalfCoinTest, ChequeAcrossPlansTest, BillFromCustomerNotReceivedTest, NoFixedPaisaSourceTest |
| RK-030, RK-032 | DONE | BackupCodec profile | BackupCodecDesktopTest, BackupEveryColumnTest |
| RK-036, RK-129 | DONE, my part | insertChequeAudited, close/reopen/deletePlanAudited, documents, editParty; Sale.kt AuditAction | AuditedAddsTest, PlanReopenTest |
| RK-046 | DONE, DAO part | postReturn by uid | ReturnRebuiltMidPostTest, ReturnPostedOnceTest |
| RK-053, RK-078 | DONE, DAO part | editParty, editProduct, editStaff | EditFormKeepsSyncedFieldsTest |
| RK-081, RK-144, RK-145, RK-146 | DONE, rule part | EntryEffect.kt, StockAdjust.kt (also held by adjustStock), BillOwed.isOverdue, DayMath.daysBetween | PaidNowBalanceEffectTest, PaidNowLimitTest, AdjustSignTest, BillOverdueDayTest, ExpiryDaysLeftTest |
| RK-132, RK-133, RK-151, RK-183, RK-142 | DONE, DAO part | observeDueCheques, peopleInReport, traceBatch, staffPaymentsBetween/deleteStaffPaymentAudited, ShiftRefused | DueChequeSideTest, TraceNoExpiryTest, StaffPaymentRemoveTest, ShiftClosedByOtherTest |
| RK-249, H4-02 | DONE, shared part | StockTransfer.kt, productsForTransfer | StockTransferCancelTest, StockTransferOwnLabelTest |
| H4-07, H4-14, H4-16, H4-19, H4-20 | DONE | mergeParty, closeShift, editStaff, staff audit rows | MergeMixedTypeDrawerTest, ShiftClosedByOtherTest, StaffRenameMidShiftTest |
| H5-02, H5-06, H5-15b | DONE | registerPurchases, salesRegister/Adjustments, EntrySearch.kt, topProductsBetween | RegisterAgreesWithSalesTest, RegisterBillWithoutLinesTest, EntrySearchTest, TopProductsRenameTest |
| HP-1 (H1-03, H2-01..05, 07..09, 11..13, 15, 17, 18, 24) | APPLIED, read, own commit; the GAP-FILLER's work | the five CSV/paste files | its tests, run here |
| H2-06, H2-16 (products), H3-12, H3-23 | DONE | importOpeningBalances, importProducts, buyingHabits, CashFlow.outlook | ImportBinTest, BuyingHabitLocalDaysTest, ChequeAcrossPlansTest; H2-06's named test is desktop's (BookExportTest) and was NOT written |

## Not done, and why
- ReturnDraftKeepTest, ReturnPostScopeTest, VoidCorrectRebuiltTest: they test ReturnForm.kt (SHARED-UI) and CounterSaleActivity.kt (PHONE-B), not my files.
- Part B, files not otherwise opened (round 2): H1-06 and H1-12 (BillScan), H1-07 (PaymentScan, PaymentNotice), H5-15 for SaleSearch.kt (batch search part done in traceBatch), H2-26.
- RK-019's second half: in the Payment Radar and Follow-up pace a goods bill from a customer still counts as a payment day, and so do goods he brings back. Same rule for both, so changing one alone would be odd: left, needs a decision.
- AuditAction.SIGNATURE_REPLACED and SHOP_DETAILS exist; the screens write them.

## HAND_OVER
- **DATA:** the phone's book opener: beside `UnitWords.repairStored`, call `PointerMend.mendStored(needed, inTransaction, exec)` with the same three lambdas. LiveSync: `PointerMend.SQL` after a parcel, as your page says.
- **DATA / WIN-A (screens that restore):** `ImportResult.Ok.clearedLinks` > 0: show `restore_pointer_cleared` once.
- **SHARED-UI, AuditScreen.auditActionName:** words for cheque_added, doc_added, doc_edited, plan_closed, plan_reopened, plan_deleted, party_edited, credit_limit, staff_added/edited/removed/paid, staff_pay_deleted, signature_replaced, shop_details. SHIFT_CLOSED's detail may now be "0.00 Name".
- **RELEASE-SEC, check_dao_gates.py:** add `clearLostPointers` to EXEMPT (housekeeping, as clearDanglingPairs; no figure changes). `editProduct`: the two "bare" calls are ProductsActivity's own private function of that name, not the DAO's; its screens must keep the price gate they have.
- **PHONE-D, invoice screens of both platforms:** pass `words(invoice_rounding_note)` as `NoteDocument.debitNote`'s 4th argument, else the added line (amount above the goods) prints without a name.
- **All screens:** catch `PlanRefused`, `ShiftRefused`, `StaffRenameRefused` and say them. `editParty/editProduct/editStaff` false = the row is gone.
- **H:** profit, received and best-seller figures change as in "Read first" 2. Your AnswerFigures* tests pass unchanged on these sources.
- **Integrator:** BC-1577's row says "The computer has no type change"; it has (reopened in BC-1832).

## NEW_STRINGS_EXTRA
None. MONEY_TEST_UPDATES.tsv: header only, no shared test needed a change.
