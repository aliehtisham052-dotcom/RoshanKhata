# STRINGS report (branch batch-strings-22dec, base 940c590f, worktree /home/claude/work/wt-strings)

## State
186 new keys in nine languages (145 batch page + 33 addendum + 8 that other batches' code already uses), wrong sentences corrected, one spelling pass. `python3 scripts/check_strings.py` exits 0 with 0 warnings: 4577 keys, 77 plurals, 8 locales. No strings key was renamed or removed. No Kotlin main code was touched.

## Commits
| Commit | What | Findings |
|---|---|---|
| afbf5012 | 145 new keys | RK-119 (range_7_days, range_30_days), 121, 132, 133, 241, 254, 268 and all other batches' NEW_STRINGS |
| 28996e5c | untrue or unsafe sentences | RK-086, 121, 134 (followup_subtitle), 167, 177, 178, 196, 268, 292, 293, 294, 296, 301, 302 |
| 09c5dec7 | part 1b: addendum (33 keys, 5 edits), Urdu/Roman restore, bin and money words | H5-05, H5-06, H5-08, H5-10, RK-134, RK-295 (X2a-06, 07, 08, 11) |
| "part 1c" | till words, plans, heir grammar, Hindi/Bengali/Indonesian/Sindhi, months, quoted buttons, English | RK-109, 134, 295, 300, 304, 305 |
| "part 2" | spelling pass and check_strings.py | RK-173, script part of RK-292 |
| "Tests: ..." | 14 new test classes, StringsFiles helper, one case in AutomationsClockTest | tests below |
| "eight words ..." | conflict_kept_in_bin, erase_sharing_left (%1$s = shop names), contacts_read_failed, stock_nothing_low, picture_rotate, zoom_in, zoom_out, zoom_fit; invoice_step_customer says "document" | asked by the code of DATA, PHONE-A, WIN-B, WIN-C |

## Findings and tests
| RK | State | Test |
|---|---|---|
| 086 | DONE (words) | ChequeUnclearTest |
| 109, 119, 121, 132, 133, 134 | DONE (words and keys) | StringsMatchBehaviourTest |
| 167 | DONE. delete_invoice_confirm now takes %1$s | StringsMatchBehaviourTest, BinWordingTest |
| 173 | DONE for the default list, see NOT DONE | GlossaryTest + check_strings.py |
| 177 / 178, 296 / 196 | DONE | ReportPrivacyWordsTest / BackupExplainWordsTest / FaqDataWordsTest, HelperCopyWordsTest |
| 241, 254, 268 | DONE (_pc twins) | DeskWordsTest (exists; CI) |
| 292 | DONE; "idhar udhaar" now FAILS the check (planted and seen to fail) | GlossaryTest |
| 293 | DONE (default, owner sees it) | StringsQuoteRealButtonsTest |
| 294, 301, 302 | DONE | InspectorStatusWordTest, SindhiLettersTest |
| 295 | DONE except the items below | StringsQuoteRealButtonsTest, LocalMonthNamesTest, SindhiLettersTest |
| 300, 305 | DONE, one deviation below | none |
| 304 | DONE | StringsQuoteLabelsTest, IndonesianCommaTest, AutomationsClockTest |

## Where I left the batch page, and why
1. English keeps "void" for a sale (X2b-22 proposed "Cancel this sale"). The dismiss button beside it says "Cancel", so that wording would have made RK-293 again, in English. Ticket, ring up, walk-in, relay, hash and nought are gone.
2. photo_privacy_note_pc does not say "unless you turn it on in Business Profile": the computer has no such switch and StatementPrint.kt prints no photo. It says the computer's statements do not carry it.
3. notif_cheques_title is now "Cheques due": the count holds cheques the shop issued too (same class as RK-132, not listed).
4. Arabic tile_bin was a different word from the help's; now the same (found by BinWordingTest).
5. doubtful_receivables_counted keeps the existing word "receivables", as its sister does.

## Merge notes
- delete_invoice_confirm: until PHONE-D and WIN-B are merged, the question would show a raw %1$s.
- Batch H edits hudhud_chat_* and hudhud_greet_named in the same files: small text merge only. I changed none of its keys. After the merge, run check_strings.py: H's new Roman or Urdu lines outside the exempt prefixes may give warnings (not failures).
- WIN-C's HelpPane.kt:99 uses W.pos_complete, which does not exist and is in no list: the button is W.pos_post. WIN-C must change it, or its build fails.

## HAND_OVER
- WIN-C: W.pos_complete -> W.pos_post (above).
- Owner of scripts/k5_build_candidates.py: line 727 still has the old k807 sentence ("from another country"). A rerun of the generator would bring it back.
- PHONE (DayBookActivity.kt:45): the day report's menu uses print_receipt ("Print receipt") for a report (P2-25). Needs another key in code.
- RK-241: "N customers" also counts suppliers, and the English reason inside an Urdu line (Businesses.kt): code, WIN-C.

## NOT DONE
- RK-173: Sindhi and Bengali variants other than product names, as decided; Hindi rate/bhaav and Bengali item/product, save words; Roman Urdu "entry" beside "indiraaj"; Urdu "sale" beside "farokht" (RK-293 fixed the button with "sale"). Trade discount cards keep the Urdu loan word. All need a reader, not a replace.
- hudhud_chat_thanks (X2b-30) and hudhud_faith_tawheed_2: H's and faith keys, not touched.
- Tap/click wording for the other shared strings (home_paying_late, party_entries_hint, lines_total_fill): no _pc twin was listed.
- Zakat, nisab, faith, story and scholar lines: not touched. Spelling changes the pass made in 14 such lines were put back.
- invoice_tax_example (17): the owner confirms the rate.

## For a native reader
All 186 new keys and every changed line in Sindhi, Bengali, Arabic, Farsi, Hindi and Indonesian. First: Farsi/Arabic dose hint in acres (advice_dose_hint: Arabic still says feddan, Farsi now says acre), the Rabi/Kharif names, Indonesian "Rincian Utang" for Statement, Sindhi "PIN/Google/Drive" in Latin letters, Bengali import_csv_owes_me / import_csv_i_owe.

## What the owner should look at in the APK
"Rehne dein" on nearly every dialog; "Aap ne dene hain"; tile "Qistein" and "Recycle Bin"; "Raqam aayi / Raqam gayi"; "gahak" everywhere in place of "customer".

## What ran, and what only CI can say
- Run here with Gradle's own Kotlin 2.0.21 and JUnit, really passed: the 14 new classes (23 tests); HudhudKnowledge 25, Ahead 10, CardWords 3, HowToPages 7, UnitsAndRates 11, ReplyRestate 7, Pronounce 10, CountsAndFrames 9.
- The shared engine compiled with these strings, but its full test run was stopped (machine shared by several writers, too slow). HudhudOwnerSetTest was not run.
- Script checks, all exit 0: check_strings, check_word_keys, check_reply_plan, check_knowledge_atoms, check_label_map, check_formula_book, check_capability_matrix, check_data_flows, check_icon_direction, check_dao_gates --ratchet, check_repo_guards, check_invented_numbers, gen_desktop_* --check (4), gen_hudhud_catalog, gen_hudhud_bank, hudhud_manifest, hudhud_manner_lint --ratchet, gen_covering_array. check_knowledge_candidates fails with the same 67 problems at the base (it is not in the gate).
- merge_gate.sh in full ran only before my edits: 60 OK, 1 FAIL (khata-web.yml, answered "busy" here), 1 TIMEOUT. Not repeated after them.
- Not run: anything Android, Compose or desktop, so DeskWordsTest, the twins' placeholder test and my new case in AutomationsClockTest wait for CI. Text lengths on small screens need a look in Urdu, Hindi and Indonesian.
- Old wordings searched in every test and script: only DeskWordsTest.kt:97 needs a change (TEST_UPDATES.tsv).
