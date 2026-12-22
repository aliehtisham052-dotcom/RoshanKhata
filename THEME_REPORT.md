# THEME report (branch batch-theme-22dec, base 940c590f, worktree /home/claude/work/wt-theme)

Contracts: C19 `DateRangeFilter.Range.current(now: Long = System.currentTimeMillis()): Range` kept exactly. No other contract names this batch. NEW_STRINGS: none. NEW_STRINGS_EXTRA: none.
Commits: 5674a117 (colours, edges, 48 dp styles, month bars, ScreenInsets), 0f7de1cb (RTL slide), 5b28e91a (dead resources, own commit), e4e69a1c (C19 + all the batch's JVM tests and allow-lists, one commit), 2abdf8dc (CrashLog, DateTimeField). Files changed: 71 vs 940c590f (about 31 are deletions).

## Findings
| RK | State | Where | Test |
|---|---|---|---|
| RK-106 | DONE | values/colors.xml (gold_accent #836412, text_grey/text_faint #6B6B66, section_followup_soft #C6DBBA, new alert_red #CF3534, step_dot_idle), values-night (step_dot_idle #3A443E), bg_banner_gold/blue/green/violet (end colours #966C0C #2F76BB #28804F #6F62C9), bg_badge_red, bg_alert_tag, bg_backup_dot (@color/alert_red), StepDots.kt:34 | StepDotsContrastTest |
| RK-107 | DONE (default; owner may say no: revert = one line each in the two colors.xml) | editor_field_stroke day #8A8678 night #7A766A; new control_stroke, same values, added not yet used; scripts/check_dark_colours.py now enforces 3:1 for both on page and card, day and night | FieldEdgeContrastTest |
| RK-108 | DONE for the shared styles | themes.xml: EntryChip, SheetToggleButton, SheetQuickButton, ProfileRowButton, ProfileRemoveButton (48x48), FilterSegment, LedgerReportChip to 48 dp; drawn size kept with 4 dp insets (FilterSegment 3 dp); LedgerReportChip through bg_lr_chip_on/off as layer-lists | TouchTargetGuardTest, TouchTargetFloorTest (ratchet) |
| RK-124 | DONE | bg_month_bar -> section_insights_text, bg_month_bar_selected -> gold_accent | MonthBarContrastTest |
| RK-111 | DONE, own commit | 31 drawables incl. bg_delta_chip, view_delta_chip.xml, Motion.delta (+ unused import), colours gold_bright, brand_gold_soft, home_header_*, styles CalcCellTall, LangKey, ProfileTile, ProfileTileTitle. grep over repo, desktop/build.gradle.kts and scripts/gen_desktop_*.py found no use. item_promo/PromoAdapter and the date filter kept. Every remaining @drawable/@color/@style/@layout/R.* still resolves | ThemeCleanupTest |
| RK-140, RK-199 | DONE (ScreenInsets part) | ScreenInsets.on takes R.id.toolbar and R.id.payToolbar as the header; a fixed-height toolbar (payToolbar = actionBarSize) also grows by the status bar, only on that path | HeaderIdGuardTest |
| RK-280 | DONE (theme part) | res/anim-ldrtl/slide_in_right.xml, slide_in_left.xml, signs swapped | SlideMirrorsInRtlTest |
| RK-279 | NOT DONE in my file, guard added | themes.xml has no size under 11 sp, so nothing to raise; the 17 layout offenders belong to the phone batches. A ratchet lists them | TextFloorTest |
| RK-281 | NOT DONE | the drift is in Windows Panes.kt (LookPalette), owned by WIN-A; the phone colours are the reference and were not wrong. See HAND_OVER | none (PhoneWindowsPaletteTest is WIN-A's after the copy) |

Additions beyond the batch page, all colour value only: bal_owed_to_me_on_dark #FFA8A8 -> #FFB3AB (P2-28 names the pair, 4.22:1 at 17sp bold; now 4.54, equals red_gave_on_dark). check_dark_colours.py: month-bar drawables are judged as graphics (text rule), otherwise the new tokens trip its fill rule.

## Addendum (ADDENDUM_THEME.md, wins over the batch page)
- Part A H3-05: Range.current(now) in DateRangeFilter.kt (today, yesterday, this week, this month recomputed via PartyWhen.window(now); ALL and custom return this). Test RunningRangeTakesNewEntryTest. PHONE-A calls it where the list is built.
- Part B H5-07: CrashLog.noteExits(context): API 30+, getHistoricalProcessExitReasons(null, 0, 5), keeps ANR, CRASH_NATIVE, LOW_MEMORY newer than the last exit-<time>.txt in the same folder, writes reason/time/importance only, same KEEP via a shared prune. Test ExitReasonNoteTest.
- Part B H3-22b: DateTimeField.notLater clamps the picked moment to now, resets the calendar, then renders. Test FutureTimeTodayTest. Part (a) month end untouched (owner question).

## WCAG table (script /home/claude/work/audit/plan/out/THEME/contrast.py, computed from the real files, before at 940c590f)
```
pair                                                                    need   before                      after
white on gold banner (worst point of the gradient)                      4.5    #8E6508->#C9A23B     2.41   #8E6508->#966C0C     4.72  OK
white on blue banner (worst point of the gradient)                      4.5    #185FA5->#3E86CC     3.83   #185FA5->#2F76BB     4.74  OK
white on green banner (worst point of the gradient)                     4.5    #1B5E3A->#2E8A58     4.29   #1B5E3A->#28804F     4.89  OK
white on violet banner (worst point of the gradient)                    4.5    #4B3FA3->#7A6ED1     4.22   #4B3FA3->#6F62C9     4.92  OK
white on red badge / alert tag (bg_badge_red)                           4.5    #E24B4A              3.93   #CF3534              4.99  OK
text_grey on white (day)                                                4.5    #777777              4.48   #6B6B66              5.36  OK
text_grey on page_bg (day)                                              4.5    #777777              4.14   #6B6B66              4.95  OK
text_faint on page_bg (day)                                             4.5    #767676              4.20   #6B6B66              4.95  OK
text_faint on page_grad_top (day)                                       4.5    #767676              3.98   #6B6B66              4.69  OK
text_grey on page_bg (night, unchanged)                                 4.5    #A7A69F              7.53   #A7A69F              7.53  OK
text_faint on page_bg (night, unchanged)                                4.5    #8C8B85              5.38   #8C8B85              5.38  OK
gold_accent on header_light_top mint (day)                              4.5    #8A6A15              4.37   #836412              4.78  OK
gold_accent on white (day)                                              4.5    #8A6A15              5.06   #836412              5.53  OK
gold_accent on page_bg (day)                                            4.5    #8A6A15              4.68   #836412              5.11  OK
section_followup_soft on section_followup                               4.5    #BCD3AF              4.46   #C6DBBA              4.86  OK
bal_owed_to_me_on_dark on section_khata (17sp bold)                     4.5    #FFA8A8              4.22   #FFB3AB              4.54  OK
editor_field_stroke on page_bg (day)                                    3.0    #C9C5B8              1.60   #8A8678              3.37  OK
editor_field_stroke on page_bg (night)                                  3.0    #5E5A50              2.67   #7A766A              4.05  OK
editor_field_stroke on surface (day)                                    3.0    #C9C5B8              1.73   #8A8678              3.64  OK
editor_field_stroke on surface (night)                                  3.0    #5E5A50              2.34   #7A766A              3.55  OK
control_stroke (new) on page_bg (day)                                   3.0    (none)               0.00   #8A8678              3.37  OK
control_stroke (new) on page_bg (night)                                 3.0    (none)               0.00   #7A766A              4.05  OK
control_stroke (new) on surface (day)                                   3.0    (none)               0.00   #8A8678              3.64  OK
control_stroke (new) on surface (night)                                 3.0    (none)               0.00   #7A766A              3.55  OK
NIGHT step dots: idle vs current, each on page_bg (idle must be LOWER)
    before ('idle #C9D8CE cur #7FD1A3', 12.427545514707866, 10.111666929093067)
    after  ('idle #3A443E cur #7FD1A3', 1.8175215697587155, 10.111666929093067)
unselected month bar on card (surface), day                             3.0    #1E5A4E              7.99   #1E5A4E              7.99  OK
unselected month bar on card (surface), night                           3.0    #1E5A4E              2.01   #8FD3C0              9.39  OK
selected month bar on card (surface), day                               3.0    #D4A02A              2.37   #836412              5.53  OK
selected month bar on card (surface), night                             3.0    #D4A02A              6.79   #E5BE55              9.06  OK

FAILS: 0
```
The new waiting dot at night is 1.82:1 on the page against the current dot 10.11:1; it is a progress marker (width 18 against 6 dp also marks the step), as the batch decided.

## What ran, what was only read
RAN here with the Kotlin compiler from /opt/gradle/lib and JUnit: StepDotsContrastTest, FieldEdgeContrastTest, MonthBarContrastTest, SlideMirrorsInRtlTest, TouchTargetGuardTest, TouchTargetFloorTest, TextFloorTest, HeaderIdGuardTest, ThemeCleanupTest (plain JVM, ThemeRes.kt reads the XML): `OK (26 tests)`. Python: check_dark_colours.py (and fails with the old stroke, shown), check_dark_pairs.py, check_icon_fit.py, check_icon_direction.py, check_repo_guards.py, check_main_thread.py, check_visibility.py, check_dao_gates.py --ratchet all pass; XML of every changed file parses. check_static_init.py and check_16kb.py need compiled classes or an argument: not run. merge_gate.sh not run in full.
ONLY READ (needs CI): all Kotlin edits (StepDots, ScreenInsets, Motion, DateRangeFilter, DateTimeField, CrashLog), RunningRangeTakesNewEntryTest, ExitReasonNoteTest, FutureTimeTodayTest (they use app classes), every themes.xml/drawable edit as a build.
Tests do not reproduce "fails when the fix is taken out" for RK-106/107/124/280/140: verified by hand for RK-107 only (guard failed with the old #C9C5B8); the rest compare against the numbers the audit gave for the old values.

## Needs a device / owner
- Owner: see day and night pictures of a form before the APK (RK-107 darkens every text box edge); say no and it is one line each.
- Device: entry form height at 640 dp tall (EntryChip +8 dp when two lines), Home banners in Urdu outdoors, Business settings rows (ProfileRow/Remove now 48), Ledger report band (chips +8 dp), the toolbar screens on Android 15+ (no pale strip) and Paisa aaya ki awaaz title not squeezed, Insights month chart by night, setup dots by night, first run in Urdu: entry slide enters from the left.
- Risk to check in CI: nothing in layouts overrides the seven styles' heights (TouchTargetGuardTest checks it).

## HAND_OVER
- WIN-A (Panes.kt LookPalette, RK-281): copy the phone night values: violet fg #C4B8E8 tint #2C2838 (tile_card), clay fg #E8A882 tint #3A2A22 (tile_stock), slate fg #A4C0E0 tint #232C35 (tile_insights), rose fg #E8A0A0 tint #382424 (tile_bin), olive fg #B8D6A4 tint #26301F (tile_followup); then add PhoneWindowsPaletteTest comparing them with values-night/colors.xml. Windows has its own copies of gold_accent etc.? None found in shared/desktop (grep), so no Windows change for RK-106 colours.
- PHONE-C: InsightsActivity select(): also bold ink for the picked month (RK-124 note); item_insight_month.xml 9sp label.
- PHONE-A/B/C/D/E: raise their own controls and text; delete the line from src/test/resources/theme_allow_touch.txt / theme_allow_text.txt when done; the layouts for insights, schemes, seasons, supplier rates get @+id/header and their lines go from theme_allow_header.txt. Use control_stroke only where a finding names it.
- Whoever owns RoshanKhataApp.kt: call CrashLog.noteExits(this) from the background start-up (it reads and writes files, never on the main thread).
- PHONE-A: PartyDetailActivity.kt:2530 wrap the slide in Motion.enabled (RK-280 other half).
- store/README.md line 48 (app_badge.webp): file kept (not named by the finding's DO as dead resource to delete; 18 KB).
- Hudhud-layout batches: a new small control or text in activity_main/hudhud layouts will fail TouchTargetFloorTest/TextFloorTest unless fixed.
