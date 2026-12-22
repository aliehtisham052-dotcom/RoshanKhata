# PHONE-C report (22 Dec 2026)
Branch batch-phone-c-22dec, worktree /home/claude/work/wt-phone-c, base 940c590f.
Commits: 22f80a04 (1: plans, cheques, cashbook), eacb18b2 (2: reports, headers), 73ecd111 (3: addendum), then this report.

## Merge dependencies
- MONEY: shared PartyPick.kt (C11, committed as 3b495b1d); PlanRefused with nested enum Why; insertChequeAudited; closePlanAudited, reopenPlanAudited, deletePlanAudited; observeDueCheques; suspend peopleInReport; recordPlanPayment(method, reference); DayMath.daysBetween; AuditAction.SHOP_DETAILS. Not in MONEY's branch yet when last looked, except PartyPick: written against the contract names.
- STRINGS (commit afbf5012): all keys used are present in 9 locales, as plain strings.
- SHARED-UI (commit 78380884): read and matches: onReport(null) while reading, onRows hands reportCells (plain numbers), onLoaded only when ready.
- THEME: month bar colours, 48 dp LedgerReportChip, toolbar as header in ScreenInsets.

## Done (K = app/src/main/java/com/innovation313/roshankhata, L = res/layout)
| Finding | Commit | Where | Test |
|---|---|---|---|
| RK-002 (addendum default) | 1, 3 | K/PlansActivity.kt showAddPlanDialog, noDebtWords, sayFailed | PlanOwedOnlyTest |
| RK-003 | 1, 3 | K/ui/PartyBox.kt (new), ChequesActivity, PlansActivity | SamePartyNameFormTest |
| RK-006 | 2 | K/PaymentVoiceActivity.kt | none (one line, by reading) |
| RK-010, RK-013 | 2 | K/ReportActivity.kt render, shareReport; L/activity_report | ReportClosingSideTest |
| RK-015 | 1 | PlansActivity showRecordPaymentDialog, paymentWrite (the entry form's own chips; dialog_add_entry not edited) | PlanOwedOnlyTest |
| RK-036, RK-129 | 1 | PlansActivity closePlan, reopenPlan; ChequesActivity confirmDelete | PlanOwedOnlyTest |
| RK-102, RK-117 | 1 | L/dialog_add_cash, _cheque, _plan, dialog_day_close; correctCount; K/ui/KeptText.kt (new) | none |
| RK-108 | 2 | cashbook 44 to 48 dp, report pill 40 to 48 dp; chips by THEME | none |
| RK-119 | 2 | L/activity_report | ReportRangeLabelTest |
| RK-120 | 2 | CashFlowActivity.signed, InsightsActivity | SignInsideSealTest |
| RK-122 | 2 | L/activity_cashbook, _report, _ledger_report, _followup | ScrollingHeadersTest |
| RK-123, RK-124, RK-279 | 2 | InsightsActivity.renderMonths, L/item_insight_month | none |
| RK-125 | 1 | CashbookActivity | RestoredFormAsksTest |
| RK-126 | 2 | CashFlow days, Report period, Follow-up round | ReportCustomChipTest (period only) |
| RK-127 | 2 | ReportActivity | ReportCustomChipTest |
| RK-128, RK-211 | 2 | DayBook, SalesReport, LedgerReport, Insights, CashFlow | none on the phone side |
| RK-130 | 1, 2 | row adapters, CashFlow and Insights rows | NoBrokenWordsTest (device) |
| RK-132, RK-133 | 1, 2 | ChequesActivity, LedgerReportActivity, FollowUpActivity | none |
| RK-135, RK-145 | 1 | PlansActivity, PlanAdapter | PlanCentsTest |
| RK-136, RK-141 | 1, 2 | PlanAdapter, ChequeAdapter, CashFlow, CashAdapter | none |
| RK-137, RK-139, RK-140, RK-289 | 2 | LedgerReport chips as buttons, onResume reads, Insights header id, rank disc | none |
| RK-138 | 1 | Cashbook, Plans | ViewerFormsHiddenTest |
| RK-267 | 2 | K/data/LedgerReport.kt entryPattern | LedgerReportYearTest |
| RK-270 | - | no phone change needed: SHARED-UI's screen hands plain numbers | theirs |
| H4-05 | 3 | K/ui/StatementDetails.kt | StatementDetailsOwnerOnlyTest |
| H1-08 | 3 | K/PaymentVoice.kt handle, issue | ActiveShopReadOnceGuardTest |
| H2-19, H5-14 | 3 | K/SalesReportActivity.kt | CsvSaveTest (H5-14: none) |
| H3-13, H3-14 | 3 | FollowUpAdapter, ChequeAdapter | ChequeDaysClockChangeTest |
| H5-10b | 3 | ReportActivity.rowsInRange | CustomerReportRunningWindowTest |
| H2-26, H3-24 | 3 | LedgerReportActivity, LedgerReport, CsvExport | none |

## Not done, or done differently
- H3-05: skipped. DateRangeFilter, KhataActivity and PartyDetailActivity are not this batch's (THEME e4e69a1c, PHONE-A).
- RK-138: the three buttons were already hidden (ViewerMode.WRITE_BUTTONS). Closed the ways beside them: long press, the closing notice, the plan menu.
- RK-117: no length limit on the name boxes (a longer name in the book could then never be matched) nor on calculator boxes (a counted drawer is a long sum). A value already in the book and longer than a limit is shown whole.
- RK-279 / P2-29: only text under 11 sp raised, as the DO line says; 11 sp labels stay. Every second month is named.
- H5-10b: All keeps every entry, since the closing balance under it is the whole account.
- H1-08: when the shop is changed in the instant between hearing and keeping, no notice is posted (the voice has spoken).
- Existing plans of suppliers are shown as they are, never rewritten.

## Ran / did not run
- Ran: 41 JUnit tests (17 classes: all 16 new ones and CashFormKeepTest), all green, compiled alone with Gradle's Kotlin compiler. CashbookActivity's companion, LedgerReport.entryPattern, PlanProgress and MonthWindow.doneUpTo were lifted out of their real files; DayMath.daysBetween was a stand-in until MONEY's exists. Many of the tests read source text: they prove the wiring is written, not that the screen behaves.
- Ran: 13 python checks clean. check_static_init could not run (needs compiled classes).
- merge_gate.sh did not finish: stopped at the 560 s limit; the 14 steps it completed were OK.
- Syntax: the Kotlin compiler parsed the files of commits 1 and 2 with no syntax error; commit 3's app files were only re-read. NOT type-checked against Android: CI is the first real compile. NoBrokenWordsTest's new case needs a device.

## To check on a device
1. Cashbook, customer report, khata report, Follow-up: portrait, landscape, 200% text, Urdu; the top scrolls away and returns.
2. Two customers of one name: cheque and plan, then turn the phone with the form open.
3. Instalment by bank with a reference; Close the day stays right.
4. Remind all: let Android close the app behind WhatsApp; the round goes on.
5. Insights month names in Urdu and Hindi at 11 sp.

## HAND_OVER
- See PHONE-C_TEST_UPDATES.tsv: PlanDueRuleTest line 67 fails after the merge without it.
- NEW_STRINGS_EXTRA: none.
