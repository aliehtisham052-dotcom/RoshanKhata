# SHARED-UI report (22 Dec 2026)
Branch `batch-shared-ui-22dec`, worktree /home/claude/work/wt-shared-ui, base 940c590f. Paths below are under `shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/`.

## Contracts
C4 kept as written; its exact shapes are in /home/claude/work/audit/plan/out/SHARED-UI/CONTRACT_NOTES.md. Two things the others must know:
- **`CounterDraft.snapshot()` with no argument now gives the kept ticket (List of text).** Posting code must pass a named argument; both hosts already do (`notes =`). One test does not and will not compile: PosReviewTest.kt:268, in TEST_UPDATES.tsv.
- `restore(saved)` brings lines back without their products; CounterSaleScreen calls `relink(products, onHand)` when they are read. A host that posts without that screen must call it itself, or every line reads as priced by hand.
Used, not yet in this branch: C3b `ShiftRefused` (MONEY), C20 `AuditAction.STAFF_ADDED … SHOP_DETAILS` (MONEY), 29 string keys (all found in the STRINGS branch).

## Findings
| Finding | State | Where | Test |
|---|---|---|---|
| RK-004, RK-213 | DONE (shared part) | screens/OrdersScreen.kt `write`; `saving` on OrderDraft, ReceiveDraft, CountDraft | OrderDoubleTapTest |
| RK-009 | DONE | CounterSaleScreen customer list | SignedFiguresSourceTest |
| RK-046 | DONE (shared part) | ReturnForm.kt `snapshot`, `uid`, `toReturn` | CountUnreadableTest |
| RK-085 | DONE | OrdersScreen `write` | OrderSaveFailureKeepsFormTest, CountAndOrderFailTest |
| RK-209 | DONE | data/ReceiveMath.kt, ReceiveDraft in data/OrderDraft.kt, StockCountForm, ReturnForm | ReceiveOrderUnreadableTest, CountUnreadableTest |
| RK-210 | DONE | CounterSaleScreen, ShiftScreen | SignedFiguresSourceTest |
| RK-211 | DONE | SalesReportScreen `LoadedReport` | ReportHeadingMatchesRowsTest |
| RK-087 | DONE (shared part) | data/CounterDraft.kt `snapshot`, `restore`, `relink` | TicketSurvivesKillTest |
| RK-123, RK-137 | DONE | SalesChart, CalcBox, DayBook arrows, `RemoveButton`, live regions | SharedScreensContentDescriptionSourceTest, SharedGlyphButtonsNamedTest, EveryImageNamedTest |
| RK-126 | DONE | rememberSaveable in Shift, SalesReport, Aging, Counter; received goods kept by DraftKeep | SharedScreenStateTest, ReceiveOrderUnreadableTest |
| RK-128 | DONE | screens/ReadBox.kt and seven screens | ScreensFailLoudSourceTest |
| RK-131 | DONE | SalesReportScreen notes full width; pad 2 lines | CalcPadLtrTest (pad only; the report's note has no test) |
| RK-192 | NOTHING TO CHANGE HERE | RecycleBinScreen only passes the tap on; see HAND_OVER | - |
| RK-212, RK-142 | DONE | ShiftScreen | ShiftFiguresFreshTest |
| RK-214 | DONE | Held chip, Hold stays | no test |
| RK-215 | DONE; full-screen count deferred by the plan | CalcBox, ItemGrid, CounterSaleScreen, StockCountForm | CalcFieldKeyboardTypeSourceTest, CalcPadLtrTest |
| RK-216 | DONE (phone) | OrdersScreen close question, Mark as sent | CountAndOrderFailTest |
| RK-270 | DONE (shared part) | `reportCells`; the phone's Excel gets it through `onRows` with no host change | ReportHeadingMatchesRowsTest |
| RK-283 | DONE | `tabLeaves` in CalcBox.kt, used by ShiftScreen | MultiLineTabLeavesTest |
| RK-284 | DONE | placeholder became label in six boxes | FieldNamedTest |
| RK-287 | DONE | round-off row is the switch. TickRow (C5) is desktop only, so the shared row uses `toggleable` | TickRowMergedTest |
| RK-020 | DONE | CalcBox `rounded` | CalcPadLtrTest |
| RK-217 | DONE | RoshanTheme `line`, `agingAmber`, scheme roles; swatches; button colours; 48 dp rows | ShiftFiguresFreshTest (buttons only) |
| RK-218 | DONE (shared part) | back word, one price rule `priceOf`, line key, two-line names, nothing-found lines, remembered filters | TicketSurvivesKillTest (price rule, key) |
| RK-248 | DONE | AuditScreen `auditCodeWord` | AuditDetailWordsTest is WIN-D's |
| RK-221 | DONE; file rename skipped by the plan | AboutScreen | no test |

### Addendum
- H4-20 DONE: six words in `auditActionName`, STAFF_PAID amount through AuditNames.amount. No test of its own.
- H5-05b DONE: 500 more at a time. The total is shown only when the seal check read the whole log.
- RK-209 figures (10 x 4,500 and "3200+", "-2", blank rate) are in ReceiveOrderUnreadableTest.

## What ran, and what did not
- RAN: the whole shared main source except the Hudhud/Answer/Voice engine, ReturnTallies, StrictWords and OrderPaste was compiled with Kotlin 2.0.21 against hand-written stand-ins for Compose, Room and org.json, with stand-ins for ShiftRefused, C20 and the new keys. No errors. 74 tests passed there (the 19 new classes, the older tests of the screens folder, OrderDraftKeep, SaleMath, CounterSearch, CounterExtras).
- The 16 source tests were also run on the unchanged base: 15 fail there, as they should. EveryImageNamedTest passes there too: it is a guard for later, not proof of a fix.
- Source tests read the code; they do not prove what the screen does.
- PASSED: check_repo_guards, check_dao_gates --ratchet, check_main_thread, check_dark_colours, check_dark_pairs, check_visibility, check_icon_direction, check_invented_numbers, check_formula_book.
- FAILS until STRINGS is merged: check_word_keys (the new keys).
- NOT RUN: real Gradle/Compose/Room compile (CI is the first), merge_gate.sh as a whole, any drawing on a phone or Windows.

## HAND_OVER
- PHONE-B: `payStep = <MutableState<Boolean>>` to CounterSaleScreen, and Back closes it first (RK-218). Keep the ticket with `draft.snapshot()`, and clear the keep BEFORE posting starts (write it again on failure), else a kill between the commit and the clearing offers a sold ticket again. Same for returns.
- PHONE-C: `onReport` now also gives null; set `latest` and `latestRows` to null then, and disable Share and Excel.
- Host of the phone's stock count (ProductsActivity): set `draft.saving = true` before launch, clear it in finally. Without it the latch is never closed.
- WIN-B: same `saving` for OrderDraft and CountDraft; `ReceiveMath` or the whole `ReceiveDraft` for goods arrived; close question.
- WIN-C: write `reportCells(...)` to the file instead of `reportRows(...)`.
- WIN-A (RK-192): Main.kt onRestoreParty / onRestoreEntry ignore the false answer of restoreFromBin; say W.bin_restore_gone.

## Choices to check
- An order line with something typed but no name now stops the Save; it was dropped silently before.
- `season` is shown with the word of the Seasons tile (tile_seasons); there is no single-season word.
- "Mark as sent" shows after the order was handed to WhatsApp, on that order only.
- An order write goes on if the screen is closed; its failure is then told by the app's own "not saved" notice.

## A device must show
Tab in the shift reason box and the mail tap (Windows); decimal keypad, Urdu pad order, TalkBack names and live regions, rotation while typing a shift count or received goods, 360x640 with the keyboard up, night colours of chips and dividers.

## Files
Bug classes: SHARED-UI_BC_ROWS.tsv (BC-1960 to BC-1974). NEW_STRINGS_EXTRA: none.
