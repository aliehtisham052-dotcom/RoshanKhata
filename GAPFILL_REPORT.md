# GAPFILL report (branch gapfill-22dec, base 940c590f, 22 Dec 2026)

## Changed
| Id | What | Files |
|---|---|---|
| H1-10 | Ten book writes a screen reaches had no test: now run on a real SQLite book, each with a neighbour row | WritesNoTestNamedTest.kt |
| H1-10 | Guard: a KhataDao method nothing calls fails; today's 29 are listed and may only get fewer | scripts/check_dao_callers.py |
| H3 | Guard: new "24 hours x N" day arithmetic fails; each file's count may only fall | scripts/check_day_arithmetic.py |
| H5-10 | No screen may send a customer's last entries while the policy says none go | KhataLinkModePolicyTest.kt |
| H5-12 | The Play Console answers as a table, all UNKNOWN, read by the data-flow check | store/play-console-answers.md, check_data_flows.py |
| H5-01 | F01: the Drive copy is not locked. F06: the customer's page is sealed on the hosting | docs/data-flows.tsv |
| H5-05, H5-09 | "Works fully offline" and cashbook "daily, weekly, monthly totals" corrected | docs/index.html, store/listing x7, frame_screenshots.py |
| NW-12 | Two scripts say they are run by hand | check_khata_headers.sh, pack_khata_web.sh |

Both guards run in `scripts/merge_gate.sh` (merge_gate_steps.py).
Patch HP-1 is separate, and MONEY has applied it unchanged (its commit 925f5809, the five files compared byte for byte): /home/claude/work/audit/gapfill-handover/HP-1.patch with HP-1_README.md.

## Tests run here
- Merge gate, `--fast`: the run was cut by a 10-minute limit after 33 steps (30 OK, 3 SKIPPED). The 33 left were then run one by one: all exit 0.
- KhataLinkModePolicyTest: compiled alone with a stub of CustomerLink, `OK (2 tests)`; with a planted line in UsageCounts.kt it failed as it should.
- check_dao_callers, check_day_arithmetic: self-tests OK, repository OK. The 29 names equal H1's own list.
- HP-1: `OK (66 tests)`.
- test_day_and_flow_checks.py (planted faults for the two script checks): OK.
- BC_ROWS.tsv against check_bug_classes.py on this branch: the only 5 complaints are files and symbols that HP-1 brings. Append the rows after MONEY is merged.

## Not verified
- WritesNoTestNamedTest was type-checked against the real KhataDao with Room stubs (no error in it), **never run**: it needs Room, so CI.
- The other six languages of the listing and captions are my wording: a native reader should see them. The screenshots must be drawn again to carry the new caption.
- Nothing was seen on a phone or a PC.

## Not done
- **PhoneWindowsGateParityTest:** RELEASE-SEC has written it for pages. The five actions have their own tests in their batches; four exist, PHONE-A's SignatureRetakeGateTest was not there when I looked.
- **Scanner sentence in the listings (H5-04):** RELEASE-SEC now has the scanner fetched at install, so "needs one connection" would be wrong if that works. Decide after the flight-mode check.
- "Who pays late" on the Insights caption: Insights showed no late word in the audit; the owner picks the words.

## For the integrator
1. check_dao_callers.py will name `clearSupplierBillPhoto` (PHONE-B) and `allPartiesForInvoice` (PHONE-D). Delete them, the first with its test here, or list them. MONEY alone shows 24 new names; they must be gone once the other batches are in. A name still there is a contract nobody used.
2. check_day_arithmetic.py will name five constants that truly are hours: DATA AutomationWorker.kt (MONTH_STAYS_MS), LiveSync.kt (HELD_GIVE_UP_MS), CacheSweep.kt, DeviceClock.kt; WIN-C ReportProblem.kt (SEND_MS). Add `// 24 h on purpose`.
3. One it names is a real fault: DATA AutomationWorker.kt:98 `dayStart = now - (24 h - untilDayEnds(now))` is an hour off on a clock-change day. Use DayMath.startOfDay.
4. RELEASE-SEC's policy text and data-flows F06 now agree; CLAUDE.md:3138 and BC-1577's text are still to be corrected.

## Residual risk
The two guards read names, not types: a call through a helper with the same method name counts as a caller. The import reader is guided by headings; an unknown heading is refused or shown in the preview, so the preview lines of PHONE-A and WIN-D matter.
