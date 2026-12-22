# WIN-D report (Windows Home, Khata, entry) - 22 Dec 2026
Branch batch-win-d-22dec, base 940c590f. 17 of the 18 owned source files changed (KhataControls.kt needed nothing), 20 new test classes and the helper DeskSource.kt, 5 tests extended.

## Read first
- Nothing here was compiled against Compose or Room: CI is the first real compile. This branch does not compile alone; it needs WIN-A (DeskKit, press, DeskMotion.on, FluentField error), MONEY (C12 CsvImport.Read/Incoming, AuditAction.SIGNATURE_REPLACED), SHARED-UI (auditCodeWord) and STRINGS (20 keys, all found in wt-strings).
- TWO TEST EDITS ARE REQUIRED or the :desktop tests do not compile: out/WIN-D/TEST_UPDATES.tsv.
- C5 was coded against WIN-A's real signatures. WIN-A's Main.kt already uses my names (EntryKeep, busy, dayTick, before/after).

## What ran
- Kotlin parser over all changed .kt files: 0 syntax errors (syntax only, no types).
- 35 JUnit tests passed on a scratch copy: 13 test classes, some methods of 6 others and 2 scratch-only checks, with the real function bodies cut out of the sources. It covers the EXIF turn, crop box, faces, atomic pictures, money mask, phone check, preview ends, signatures after a restore (with a fake DAO), and source rules. Run before the last small commit (.bak clean-up).
- Not run: the tests that need Room, Compose, Access or AppPrefs (EntrySaveOnce one-row test, DesktopAppLockWait, KhataLinkDesk stop, SignatureAfterRestoreDesk, HomeStates, BellRole, EntryDraftSurvivesLock data tests, DrawerFigure, AuditDetailWords).
- scripts: check_repo_guards, check_dao_gates --ratchet, check_main_thread, check_bug_classes pass. The full merge gate was run only on the base, and only the part of its output I looked at was read; it was not run after the edits.

## Findings (commit A = 24336822, B = 388be47e, C = 4af068d5, tests = efc29994)
| id | state | where | test |
|---|---|---|---|
| RK-004 | DONE (A) | EntryEditor, PartyForm: busy; own latches for goods, pictures, return check | EntrySaveOnceTest |
| RK-051 | DONE (B) | EntryReceipt and every other plain scope in my files is rememberSaveScope | (RELEASE-SEC guard) |
| RK-224 | DONE (B) | KhataLinkDesk.stop | KhataLinkDeskTest |
| RK-226 | DONE (B) | HomePane, EntryReceipt MoneyText; KhataCustomer ledgerWidths | no test of the drawing: ScreenProofTest pictures must be looked at |
| RK-232, 283, 284, 287 | DONE (A, B) | names, selected, labels, tick rows | IconNameSourceTest |
| RK-057 | DONE (A, last commit) | EntrySignatures, Photos, ReminderDialog, EntryReceipt | EntrySignaturesAtomicTest |
| RK-227, 240, 243, 246 | DONE (B) | HomePane; EntryReceipt | HomeDayTurnTest, TotalsHiddenTest, HomeStatesTest, ReceiptMissingEntryTest, MotionOffTest |
| RK-228 | DONE (A) | EntryKeep, OpenEntryForm; WIN-A reopens | EntryDraftSurvivesLockTest |
| RK-229, 231, 237 | DONE (B) | AccessDialogs, AppLock, PartyForm | RecoveryCodeCloseTest, FirstFocusSourceTest |
| RK-230, 109 | DONE (A), my parts | PartyForm; tick words | PartyPhotoCancelTest |
| RK-235 | DONE (A, B) | ScrollBox / ListBox | ScrollbarSourceTest |
| RK-238, 239 | DONE (B) | Radar; KhataLinkDesk, KhataCustomer | DialogCloseGuardTest, KhataLinkDeskTest |
| RK-244 | DONE except below | W1-28, 29, 30, 31 (TextButtons, menu), 33, 41, 42, 46 | PhotoOrientationTest, CropHandleTest, DialogCloseGuardTest, DrawerFigureTest |
| RK-247 | DONE (B) | Look.accent; edge on I gave / I got at night | none of mine |
| RK-248 | DONE, my part | codes unchanged; SHARED-UI gives the words | AuditDetailWordsTest |
| RK-271, 277, 286 | DONE, my parts (B) | saveAs for the QR; TradeKit, ImportCsv; crop by arrow keys | ImportPreviewTest, CropHandleTest |
| RK-038 | DONE (B) | AppLock.tryAppLock | DesktopAppLockWaitTest, AppLockTest |

## Addendum (all of A and B reached)
H2-01, H2-02, H2-03, H2-06, H2-07, H2-16 import preview (ImportPreviewTest); H4-09 C18 before/after (SignatureAfterRestoreDeskTest); H4-12 SIGNATURE_REPLACED on a retake (no test of the write; the phone's SignatureRetakeGateTest is not mine); H4-13 alertsFor (BellRoleTest); H5-05b (AuditOlderRowsReachableTest). H4-12: Windows still asks EDIT_BOOK for a first signature too, as before.

## Not done
- W1-31: Material's date and time pickers stay (batch decision). RK-242: owner decision.
- The party picker's 50-name limit is in Fluent.kt (WIN-A). The words "Customer / Supplier" lists: STRINGS / WIN-A.

## Choices and assumptions
- A phone number is refused only when it was changed and holds letters or under 3 digits; the reason shown is the existing example "e.g. 0300 1234567". Older odd values can still be saved.
- A picture chosen from a network path (\\host\share) is now refused on the party form, as the entry form already did.
- The kept entry is in memory only and is reopened only for the same signed-in name; another person's is dropped.
- hideMoney recognises an amount by the shop's currency sign, so an amount in another sign would still show.
- In the crop window Space goes to the next corner (gold) and Shift moves ten times as far; no text on screen says so (no string was planned).
- NEW_STRINGS_EXTRA: none.

## HAND_OVER
- None: WIN-A's Main.kt already hides the cash-flow row for the bell and its count (bellFor); alertsFor in HomePane does the same again and is harmless.

## A person must check on the laptop
Tab order, focus ring and Narrator names; cursor in the amount after F2; Home, Khata and edit party at 1093x535, text size Largest, Urdu and Indonesian; ledger columns with 9-digit amounts; an entry with six goods lines through App Lock; a sideways phone photo; the recovery code with Esc; clipboard held by another program; a restore on a book with signatures.
