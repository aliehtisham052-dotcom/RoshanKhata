# WIN-A report (branch batch-win-a-22dec, base 940c590f)
Commits: d6c1ed90 contracts (DeskKit, press, DeskMotion, field error); 422f5541 Fluent, Shell, Panes, small files; third commit Main.kt in one edit, addendum included; fourth commit tests.

## How it was checked
- RUN here: 13 test classes (27 tests) passed against the real text of the pure functions, cut out of the files and compiled with stubs for Compose state and keys. Repo guards, dao-gate ratchet, main-thread, visibility, numbers, dark-pair and icon scripts pass. Contrast of the changed night colours computed (6.75:1 or better; keyboard ring 4.77:1 by day, 8.49:1 by night).
- READ only, never compiled: every Compose file. No Compose, Room or JNA jars here, so CI is the first real compile. The other new tests (role, names, palette, party type, notices, daily notice, motion, links, limit gate, scope rule) were not run; their source rules were matched by script.
- This branch does NOT compile alone. It calls names from STRINGS, MONEY, DATA, RELEASE-SEC, WIN-C, WIN-D and the CsvImport patch HP-1.

## Findings
DONE (my part): RK-004, 022, 023, 034, 050, 051, 053, 054, 055, 057, 078, 079, 080, 081, 109, 222, 223, 225, 226, 227, 228, 231, 232, 233, 234, 235, 236, 237, 239, 240, 246, 247, 259, 262, 263, 278, 281, 283, 284, 285, 286, 287, 244 (W1-29, 30, 31 in my files), 245 (all but W1-47), 271 (W3-17).
Tests: as named in the batch file, except that ReminderStoreTest's and ScreenProofTest's cases are in DailyTrayNoticeDayTurnTest and IconOnlyNamedTest; DeskFilesTest covers copyText, saveAs's ending, writeWhole, exportSheet's order.
Addendum A: H2-01, H2-02, H2-11, H3-01, H4-03, H4-09, H4-13 DONE (window side). Addendum B: H1-04, H3-03, H3-08, H5-06, H2-16, H3-16, H3-20, H3-21 DONE.

## NOT DONE
- H4-18 (reminder steps after a restore): the store keeps its file in memory and lives in ReminderDialog.kt (WIN-D). Clearing the file here would be undone by its next save. Needs `ReminderStore.clear()`; round 2.
- RK-245 W1-47 (bring the open window forward on a second start): needs a channel between two processes, not a few lines. The batch file allows leaving it.
- Material's date picker stays (as decided); its typed-date mode waits for the laptop picture (RK-264).
- Ctrl+S was not added; Ctrl+Enter is the one save key.

## Decisions to know
- Keyboard ring: the plan says gold on green fills. By night gold on the light green is 1.12:1, so the inner line is gold by day and the dark ink by night.
- saveAs asks in the app's words when IT added the ending; Windows asks otherwise.
- With a manager's PIN needed for the limit, the question stays open if the PIN is refused.
- Up/Down in the party list open the neighbour at once.
- BC-1578 (customer to supplier) is still the owner's to decide, but the Windows form can do it through editParty.

## Contracts
C1 and C5 as written, plus defaulted extras; exact signatures in checkpoints/WIN-A_CONTRACT.md. Extras: Gates.await, loadOrFail, writeWhole, focusRing, PageHead.find, LocalDialogAnswer. Nothing public renamed or removed. NEW_STRINGS_EXTRA: none.

## Merge notes
- ScreenProofTest lost `cashIn`/`cashOut` because WIN-D removed them from HomeFigures: merge the two together.
- PaneScopeRuleTest is red until WIN-B, WIN-C and WIN-D have replaced their plain scopes.
- replaceAtomically now keeps a .bak (C8), also for card, poster and live files that call it.

## On the laptop
NVDA on the installed MSI; Tab ring by day and night; F12 on the PIN screen; close with a ticket open; lock with a half-typed entry; USB pulled out while closing; animations off; Stock on hand header in Urdu at the largest text; a printer that is offline.
