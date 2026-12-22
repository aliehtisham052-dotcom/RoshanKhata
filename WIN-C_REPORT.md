# WIN-C report (22 Dec 2026)

Branch batch-win-c-22dec, base 940c590f, worktree /home/claude/work/wt-win-c. Not pushed, nothing built, CI not started.

## Checked, and how
- CI has NOT compiled this. Compiled here with Gradle's Kotlin compiler against hand-written STUBS of Compose, Room and PDFBox,
  with WIN-A's and MONEY's worktree files, part of DATA's, and STRINGS' words. That proves names, types and calls between batches, not the real libraries'
  signatures and not how a window looks. It found one real break: W.pos_complete does not exist (fixed, 1d07f438).
- JUnit on that build: 125 tests (my 29 test files and 8 existing ones that read my files), 119 passed. The other 6 need a real Room book and
  have NEVER run: DailyCopiesTest 4, DeleteShopStopsLinksDeskTest 1, HungOutsideFolderTest 1.
- Looked at printed proofs (English and Urdu statement, Urdu report): page 1 fits and nothing is cut. No Compose window has been looked at.
- Guards on the final tree, all rc 0: repo_guards, dao_gates --ratchet, main_thread, strings, word_keys, data_flows, invented_numbers,
  dark_colours, visibility, pdf_rtl. check_bug_classes passed with my rows added to a copy. merge_gate.sh as a whole gave no result here.

## Findings
Commit is where the main change went in; the tests are in 70d09be6. The line is the anchor, not every place changed.

| id | commit | file:line | test | note |
|---|---|---|---|---|
| RK-004 | e5dd71d6 | StaffPane.kt:218 | StaffSaveOnceTest | one save per click, name check and write together |
| RK-009 | 647adf95 | DuplicatesPane.kt:110, DuplicatesPane.kt:107 | MergeKeepsCustomerDeskTest |  |
| RK-022 | cbbbc603 | DailyCopies.kt:217 | DailyCopiesTest (needs Room: not run) |  |
| RK-023 | cbbbc603 | DailyCopies.kt:108 | DailyCopiesTest (needs Room: not run), DailyCopyWordsTest | the header line is in Main.kt (WIN-A) |
| RK-034 | 647adf95 | RegisterPane.kt:128, ReportPane.kt:211 | ReportExportGateTest |  |
| RK-050 | cbbbc603 | DailyCopies.kt:84 | HungOutsideFolderTest (1 of 3 needs Room) |  |
| RK-051 | e5dd71d6 | StaffPane.kt:184 | StaffSaveOnceTest |  |
| RK-053 | e5dd71d6 | StaffPane.kt:220 | none on this side: editStaff is MONEY's | writes only what changed |
| RK-054 | 2d42ec94 | Businesses.kt:95, Businesses.kt:106 | BusinessesRecoveryTest |  |
| RK-055 | e83ef193 | DailyCopies.kt:515 | none (network) | uses DATA leaveWithin |
| RK-131 | 647adf95 | ReportPane.kt:85 | none (screen state) |  |
| RK-175 | e5dd71d6 | StaffPane.kt:60 | StaffSaveOnceTest | default day is today; other days are stamped noon |
| RK-180 | 2d42ec94 | ZakatPane.kt:57 | ZakatLabelTest | label only, no ruling words touched |
| RK-181 | 2d42ec94 | ZakatPane.kt:49 | ZakatMinusTest |  |
| RK-183 | e5dd71d6 | StaffPane.kt:375 | none (screen) |  |
| RK-184 | e5dd71d6 | StaffPane.kt:54 | StaffSaveOnceTest |  |
| RK-186 | 2d42ec94 | CalculatorPane.kt:50 | CalcAfterEqualsDeskTest |  |
| RK-190 | 4533cc58 | PosterPane.kt:88 | PosterTimesTest |  |
| RK-193 | 4533cc58 | BusinessCardPane.kt:168 | none (screen) |  |
| RK-194 | 4533cc58 | ShopDetailsPane.kt:50 | none (screen) |  |
| RK-211 | 647adf95 | ReportPane.kt:82, RegisterPane.kt:50 | ReportWindowRowsTest |  |
| RK-226 | 647adf95 | ReportPane.kt:261, AgingPane.kt:44 | MoneyFitTest |  |
| RK-232 | 2d42ec94 | LiveDesk.kt:849, Automate.kt:76 | none: needs Narrator |  |
| RK-235 | 647adf95 | AgingPane.kt:120 | none (screen) |  |
| RK-239 | 2d42ec94 | CalculatorPane.kt:159 | ClipboardHelperTest |  |
| RK-241 | 4533cc58 | HelpPane.kt:42 | DeskWordsTest | _pc words named by the page |
| RK-259 | 647adf95 | PdfPreview.kt:247, PdfPreview.kt:262 | PreviewFailureTest |  |
| RK-267 | 647adf95 | PaperScale.kt:11, StatementPrint.kt:410, StatementPrint.kt:115 | PaperFitTest, PrintFailureTest, StatementPrintTest, TablePrintTest, ReportPrintTest |  |
| RK-268 | 647adf95 | StatementPrint.kt:112 | StatementPrintTest | WORDS ONLY: QR, signature and seal on this statement not ported, see NOT DONE |
| RK-269 | 4533cc58 | PosterPane.kt:71 | PosterTimesTest |  |
| RK-270 | 647adf95 | SalesReportPane.kt:33 | SalesCsvPlainTest |  |
| RK-271 | 647adf95 | PdfPreview.kt:243 | PdfPreviewNoteTest |  |
| RK-272 | cbbbc603 | DailyCopies.kt:343, DailyCopies.kt:429 | DailyCopyRestoreGateTest, DailyCopyWordsTest |  |
| RK-273 | 2d42ec94 | LiveDesk.kt:595 | none | folder chooser part NOT done |
| RK-277 | 4533cc58 | ReportProblem.kt:95 | none | my files only; TradeKit, ImportCsv, HudhudPane, ImageCrop are other batches |
| RK-283 | 4533cc58 | StaffPane.kt:241 | none | INFERRED finding |
| RK-285 | 4533cc58 | PhoneSheet.kt:51 | none (looks) |  |
| RK-286 | 4533cc58 | HelpPane.kt:58 | none | F12 word fixed in 1d07f438 |
| RK-287 | 4533cc58 | ShopDetailsPane.kt:110 | none |  |
| H3-01 | e83ef193 | DailyCopies.kt:203, BookHealth.kt:198 | FutureDatedCopyIsNotNewestDeskTest |  |
| H4-03 | e83ef193 | LiveDesk.kt:207, LiveDesk.kt:219 | PendingBookBoundToShopTest |  |
| H5-02 | e83ef193 | RegisterPane.kt:90, RegisterPrint.kt:47 | none for the query (MONEY); layout only seen in the type check |  |
| H2-04 | e83ef193 | BookExport.kt:20 | BookExportTest | test only, code was right |
| H2-12 | e83ef193 | AgingPane.kt:77 | none |  |
| H4-07 | e83ef193 | DuplicatesPane.kt:142 | MergeKeepsCustomerDeskTest |  |
| H4-10 | e83ef193 | Businesses.kt:249 | DeleteShopStopsLinksDeskTest (needs Room: not run) |  |
| H4-16 | e83ef193 | StaffPane.kt:223 | none |  |
| H3-13 | e83ef193 | FollowUpPane.kt:122 | none |  |
| H4-20 | e83ef193 | StaffPane.kt:289 | none (MONEY writes the rows) |  |
| H4-24 | e83ef193 | DuplicatesPane.kt:107 | MergeKeepsCustomerDeskTest | same as RK-009 |
| H5-11 | e83ef193 | ReportProblem.kt:73 | DeskCrashAgeTest |  |
| H5-18 | e83ef193 | RegisterPane.kt:47 | ReportWindowRowsTest | same as RK-211 |

The addendum was followed where it differs from the batch file.

## NOT DONE
- RK-273, W4-12 part: the folder chooser stays on the window's thread (Swing requires it).
- RK-268: the statement's QR, signature and seal: owner question.
- RK-182: owner decision (red and green on staff pay and Zakat).
- "N customers" in the delete-shop question also counts suppliers: the sentence belongs to STRINGS/MONEY.
- RK-277 outside my files; the poster note for a too-long message (only the fifth item says too_long_not_printed).

## NEW_STRINGS_EXTRA
zoom_in "Zoom in", zoom_out "Zoom out", zoom_fit "Fit width", picture_rotate "Rotate". Present in wt-strings in all nine locales.

## Merge order and HAND_OVER
- This branch does not compile alone: it needs STRINGS, DATA, MONEY, SHARED-UI (reportCells) and WIN-A merged with it.
- DeskWords is not wired into word(), so my pages name W.*_pc themselves; other batches' _pc words need the same, or WIN-A wires it.
- STRINGS changed radar_behind ("his" to "their"); DeskWordsTest now reads the word itself (cbbb3fa8). No other test changes asked.
- Main.kt's private reasonOf could share refusedCopy (WIN-A, optional).

## Assumptions
- A Zakat sum that goes backward counts as the difference, as the line under the box says.
- A purchase row with no unit prints no quantity or rate. An outside copy is given 10 minutes. A failed print uses print_failed.

## CI and device must check
The 6 Room tests; the real compile; a real printer on Letter paper and a failed print; preview keys and seal animation; Narrator and Tab;
Daily copies at 1093x535; a hung network share; power-cut recovery; live-sync stop and relay; ScreenProofTest pictures.
Owner question: which day should Paid on start at (today now)?
