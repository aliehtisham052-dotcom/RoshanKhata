# PHONE-E report (22 Dec 2026)
Branch batch-phone-e-22dec, base 940c590f. Commits: dc3860fb staff, c115531f zakat + report form, 2489a439 calculator, b45ea033 Heir Access/seals/sheets/help/language, ef579812 tests, 50703a2c addendum.

## MUST be settled at merge
1. **cd_equals is not in the STRINGS branch** (checked in wt-strings on 22 Dec); activity_calculator.xml uses it and will not build without it. English "Equals", nine locales.
2. **report_privacy** (STRINGS): the report now also carries book format, free storage, app language, shop type, last backup time and live sync on/off (H5-07). Neither the old sentence nor STRINGS' new one names these. Name them before release, and check the privacy policy (RELEASE-SEC).
3. MONEY must supply editStaff, deleteStaffPaymentAudited, insertStaffPaymentAudited and an exception class StaffRenameRefused in package ...data. None was in wt-money when checked.

## Findings
| id | state | commit | where | test |
|---|---|---|---|---|
| RK-051, 052 | DONE | dc3860fb | StaffActivity markDay, askRemove, askDeletePayment (AppScope) | PaneSaveFailsSaidTest |
| RK-175 | DONE (default: today) | dc3860fb | StaffActivity.handOver, StaffDays | StaffPayMonthTest |
| RK-053 | DONE | dc3860fb | StaffActivity.editStaff, askRemove | MONEY's EditFormKeepsSyncedFieldsTest |
| RK-183 | DONE | dc3860fb | StaffActivity.showPayments (money line, and the card's menu) | MONEY's StaffPaymentRemoveTest |
| RK-184, 185 | DONE | dc3860fb | StaffDays, StaffActivity, item_staff | StaffFutureDayTest, StaffMonthKeptTest, StaffCardHasMenuTest |
| RK-180, 181 | DONE | c115531f | ZakatActivity.recalculate, ZakatBox | ZakatDoubtfulWordTest, ZakatNoPriceTest, ZakatBadSumTest |
| RK-207, 117, 199 | DONE | c115531f | ReportProblemActivity, both layouts | ReportFormTest (199: THEME's HeaderIdGuardTest) |
| RK-186, 187 | DONE (landscape layout deferred by the batch) | 2489a439 | CalcKeys, CalcRoom, CalculatorActivity | CalcAfterEqualsTest, CalcDisplayFitTest, CalcShortPhoneTest |
| RK-188 | DONE (mine) | b45ea033 | sheet_filter, WarisActivity, LanguageActivity, FeatureIntro | FilterSheetScrollsTest, WarisQrFitsTest, WarisButtonsWholeTest, LanguageLandscapeTest, IntroStepsLargeTextTest |
| RK-189, 195 | DONE | b45ea033 | WarisActivity.act/whyWords/render, SealsActivity, ReadFailed | WarisRefuseFailedWordsTest, ReadFailedIsNotEmptyTest |
| RK-197 | DONE | b45ea033 | LockAsk, LockFail, MoreSheet | AppLockToggleErrorTest |
| RK-179, 198, 206, 108, 203 | DONE | dc3860fb, c115531f, b45ea033 | layouts, SettingSheet | FilterSheetWordsTest, NoCapsButtonsGuardTest, ContrastPairsTest |
| RK-200, 201, 202 | DONE | 2489a439, b45ea033 | FoldState, SealsActivity, ChoiceSheet, WarisActivity, AboutActivity | FoldStateTest, SymbolsSpokenTest, SilentTapTest, WrongMessageGuardTest, SheetLifeGuardTest |
| RK-289 | DONE | 2489a439, dc3860fb, b45ea033 | operator keys autosize (their height is set in code), month buttons, step disc | CalcDisplayFitTest, IntroStepsLargeTextTest |
| RK-110, 137, 279 | NOTHING TO DO | | no android.R.string in my files; the choice glyph is already hidden from TalkBack; no text of mine is under 11 sp | |

Addendum (all Part B), commit 50703a2c: H4-16, H4-20 DONE (PaneSaveFailsSaidTest); H5-07 DONE for ProblemReport (ReportHasNoBookDataTest). The addendum won over the batch page only in the insert call.

## NOT DONE
- StepMark speech (RK-200): the words belong on RestoreSteps' rows (DATA, key step_done).
- LockActivity was not moved onto LockFail: LockScreenRulesTest pins its text and it guards the book. Both send ERROR_NO_DEVICE_CREDENTIAL on a secure phone to the same system screen.
- Help's email keeps the short device lines.

## Choices to know
- Lockout and timeout show Android's own sentence, not "not available on this phone", which would be untrue.
- "Not refused yet, the request is still open" on removing an heir only when a request is open or allowed; else "Not done".
- turnOff failing was silent; now said.
- Zakat boxes: maxLength 200, not 40, because stock is added up in the box as a long sum. A half-typed sum ("5000+") shows a dash with no red line.
- Off chip uses ink by day too. Existing marks on future days are left alone. waris_heir_copy_banner is no longer used by this screen (WarisActivity uses viewer_shop); other users were not checked.
- Keys never go under 32 dp: reached only on a phone on its side, still too tight there.

## NEW_STRINGS_EXTRA
None. (staff_amount_invalid was not needed: enter_valid_amount and amount_no_minus exist.)

## HAND_OVER
- PHONE-A, KhataActivity.showFilterSheet: before sheet.show() add sheet.behavior.skipCollapsed = true and sheet.behavior.state = BottomSheetBehavior.STATE_EXPANDED (not in wt-phone-a when checked).
- ReceiveDialogScrollsTest needs DATA's BackupActivity.showReceive; SheetLifeGuardTest needs PHONE-A's ShopSheet. Both red on this branch alone.

## What ran
- Compiled with Gradle's own Kotlin 2.0.21 and run with JUnit: the plain tests, 58 run, 57 passed, 1 failed (ReceiveDialogScrollsTest, above). Room, Biometric and three small classes were stubs.
- Also run on this branch: LockScreenRulesTest, AnrLowsOffMainTest, PrefsFirstReadOffMainTest, StrictModeLowsOffMainTest: all 28 pass.
- NOT run, needs CI: LanguageLandscapeTest, SilentTapTest, SheetLifeGuardTest, ReportFormTest (Robolectric), and every Activity, layout and Android helper: read, never compiled.
- Checks at the last commit: check_repo_guards, check_main_thread, check_invented_numbers, check_visibility, check_dao_gates --ratchet pass. Before the addendum: dark_colours, dark_pairs, icon_direction, icon_fit, pref_names, word_keys, strings, hudhud_readonly, hudhud_offline, room_aliases pass. merge_gate.sh was not run; check_static_init needs the harness classes.
- After the MONEY merge check_dao_gates may ask for the new DAO calls to be listed.

## On a device
Staff card and pay form at 100/150/200% text; calculator on 360x640 dp and sideways; App Lock on a PIN-only phone, on and off; the Heir Access code on a tablet and on Android 15+; language page sideways; filter sheet at 200%; TalkBack on seals, help and calculator.
