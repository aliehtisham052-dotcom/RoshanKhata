# Training window checkpoint (plan: docs/training-window-plan-14dec2026.md section 8)

Branch `train-window`, base `origin/kmp-desktop-16` = 30609c2b (engine incl. BC-1137 fix). Worktree /tmp/wt-tw. build/ is git-ignored; files below are in /tmp/wt-tw/build/tw/.

## CHECKPOINT 0 (15 Dec 2026) - step 0 done; one figure differs (see DIFFERENCES)

Done: worktree, g0-check, self-test, hashes, baseline, seed-side, dialogue, sweep base. Not done: the owner message (Opus, step 0), no tag created.
Next: owner message (O1-O4), then step 1 (probe P). Any figure marked DIFFERS is reported to the integrator before step 1.

| Fact | Expected | Measured | File |
|---|---|---|---|
| g0-check | NOT SIGNED | NOT SIGNED (tag hudhud-g0-30nov2026 not in checkout; no tag made) | g0.txt |
| self-test | OK | OK (273 s); ledger line says "0 rows" (plan part 2 said 1 data row) | selftest.txt |
| held-out | 1118/1170 | 1118/1170 (lenient 1133) | baseline-base.md |
| owner_set | 160/200 | 160/200 | baseline-base.md |
| owner_1000 | 816/1000 | 816/1000 | baseline-base.md |
| review_d | 1047 | 1047 of 1115 (all 1047 OK rows held) | baseline-base.md |
| review_o | 1074 | 1074 of 1167 (all 1074 OK rows held) | baseline-base.md |
| wrong side/amount/person/product | 0 | 0 in every set | baseline-base.md |
| seed side, 717 gold-side rows | 6 of 15 seeds, 7 hits on 3 rows | 5 of 15 seeds (313,316,317,318,324), 6 hits on 3 rows: row 108 x4 (313,316,318,324), row 251 x1 (317), row 309 x1 (316); ensemble 0 | seedside-base.txt |
| dialogue | 94 scenarios, 246/246, wrong money 0 | 94 scenarios, 246/246, task 94/94, wrong money 0 | dialogue-base.md |
| sweep base | 10,266 lines | 10,266 lines | sweep-base.txt |

DIFFERENCES (recorded, nothing fixed): (1) seed-side headline "6 of 15 seeds, 7 hits" in plan part 2 does not match the plan's own breakdown (4+1+1 = 6 hits on 5 seeds); the measured result equals the breakdown exactly, same 3 rows, same seeds. (2) additions ledger prints "0 rows" vs plan "1 data row". (3) scripts/hudhud_cycle.sh is mode 100644 in git (not executable); run as `bash scripts/hudhud_cycle.sh`.

Sweep (section 8 runner): compiled engine + HudhudModelTest.kt + Probe2.kt (work dir build/tw/sweepwork), book "Kamran,Saleem Raza,Ali,Tahir,Aslam", corpus scripts/experiments/review_sweep/corpus.txt.

SHA-256 of the output files:
- 939516a9c36a76717ed660a305fbcff93d0050af5d58b426081c7d1b507b68de hashes-base.txt (sense.bin d79eab4bc30d9a5338dc44404001bf8be6ce5ca8500c78b11fcad9189c136b5a)
- 2fa61af2979f36f16cc8945a7a05ce33a9a1da4c3271c4c9c50e3c8b95cdc77a baseline-base.md
- 9600fb220c1ba684249c9f21b2913aece73a105c266451b5ddc0c4c8125d7943 seedside-base.txt
- 7b97c29503b3d5f5370042422e90b1509d849a030d9aa60e4bbd031a634c34be dialogue-base.md
- 6f0c5afddd12d24ef2df122bcbc6a9eeece68922eb6d8774092230d45aabb51b sweep-base.txt

- Step 1: probe P written (Sonnet, from glosses only): 231 rows (126 positive in 21 cells x6, 105 negative in 35 neighbour cells x3); leak check clean after rewriting 15 rows; scripts/experiments/class_bank/probe.tsv sha256 e08f5660..., sealed copy /tmp/tw-probe/sealed/P.tsv (dc452224...). Languages needing native check: sd, bn, ar dialect per cell.

## CHECKPOINT 2 (15 Dec 2026) - step 2: additions w1 written (single merged file)

File: `build/tw/additions.tsv` (git-ignored) = committed copy `scripts/experiments/class_bank/additions-w1.tsv`.
SHA-256 97b4d119af166eb033f5a4996d0c4551bd7ac750113574a4495bc718e5138886 (both copies identical).
Format: `lang<TAB>kind<TAB>sentence<TAB>synthetic<TAB>HC-xx;label=owner` (label=owner as the plan proposes; the owner's O1 decision is pending). Names only as `{NAME}` (HC-03, HC-17); no amounts.
Written from part 5's glosses only; no probe, bank, held-out, owner or review file was read by the writer.

Rows: 385 = 210 positive + 175 hard negative, 385 distinct sentences, 5 columns on every row.
Positive cells (10 each): HC-06 collected ar/fa/id; HC-14 date_time ar, today_summary ar, book_summary bn; HC-07 cashbook_today fa/id; HC-08 profit sd/id; HC-09 tickets_today ar/fa; HC-10 deliveries ar/id; HC-03 party_limit sd; HC-05 bills_today ar; HC-16 owner_name fa; HC-17 party_when_pays ar; HC-18 privacy id; HC-11 expiring fa; HC-13 activity sd.
Per class (pos+neg): HC-06 75, HC-14 45, HC-07 40, HC-08 40, HC-09 40, HC-10 40, HC-03 15, HC-05 15, HC-16 15, HC-17 15, HC-18 15, HC-11 15, HC-13 15.
Hard negatives, 5 per neighbour cell: HC-06 to_get/count_customers/sales_today x ar/fa/id; HC-14 today_summary ar (vs date_time), activity ar (vs today_summary ar), today_summary bn; HC-07 sales_period/sales_today x fa/id; HC-08 collected/sales_period x sd/id; HC-09 sales_period/sales_today x ar/fa; HC-10 returns_today/today_summary x ar/id; HC-03 party_balance sd; HC-05 invoices_today ar; HC-16 who_are_you fa; HC-17 party_last_payment ar; HC-18 shop_info id; HC-11 low_stock fa; HC-13 collected sd.
Dialects: HC-14 ar Egyptian; HC-10 ar Gulf; others standard/neutral.

Leak check (`python3 -I scripts/hudhud_cycle.py gate --leak-only --additions F --out build/tw/leak-a|leak-b`):
- (a) measured sets, first draft: REFUSED, 26 problems (18 distinct refused rows, 12 REPORT lines) -> 26 rows rewritten; rerun clean.
- (b) with `--sealed /tmp/tw-probe/sealed` (P.tsv only): first pass REFUSED, 21 problems (the probe was written with very similar simple frames); rewritten, one more pass found 1 measured-set refusal, 1 sealed refusal and 1 REPORT in rewrites; rewritten again.
- Final: (a) clean, (b) clean, both at the SHA above. No REPORT lines left.
- Rows rewritten in new frames: 58 distinct rows (of 385), some twice; all kept their kind and cell. Rewrites were made without opening any matched sentence (file:line only).
- Not run: owner-dev check (O3), the gate without --leak-only, ledger check, cycle, harness, baseline.

Native check most needed: sd (Sindhi: spelling, "اڌار/نفعو/وڪرو/وصولي", HC-03/08/13), bn (HC-14 book_summary/today_summary), ar dialect cells (HC-14 Egyptian, HC-10 Gulf), fa colloquial rows (HC-16 owner_name), id lowest risk. Decisive-word share: 5-7 of 10 per positive cell, as the spec says; wording of rewritten rows is simpler-frame-lost in places, Opus review (step 4) should check.
Next: step 3 is folded in (leak clean), step 4 Opus data review, then merge/label per O1.

## CHECKPOINT 3 (15 Dec 2026) - Opus data review of additions w1 (plan step 4 review, folded with step 3 leak checks)

Reviewer: Opus. Read: plan, checkpoint, the additions file, bank rows (training data) of the target kinds to fix kind boundaries. NOT read: probe P, held-out/owner/review rows, owner-dev, sealed folder (tool prints file:line only).
File after review: `scripts/experiments/class_bank/additions-w1.tsv` = `build/tw/additions.tsv`, SHA-256 d0188c966b3a028b80104c73c5b695eaadffd2476709fb47711e83391c11e122.
385 rows kept, every cell count kept (21 positive cells x10; 34 neighbour cells x5 + today_summary ar 10+5), 385 distinct sentences, no digits, {NAME} only in HC-03/HC-17 (15 each).

Rows changed: 56 distinct (of 385), kind and class unchanged on each:
- 6 already in the bank word for word (full gate, not the leak-only one: 25, 92, 96, 179, 238, 296): would teach nothing.
- 28 wrong or ambiguous kind / money side:
  - 14 HC-09 rows (ar 201,202,205,206,208,210; fa 221,223,224,226,227,228,229,230): positives asked for counts of "fatura bay' / faktor-e forush" (sales INVOICES), which the bank teaches as invoices_today; tickets_today in the bank is receipts / counter sales (isal, wasl, rasid, fish). Rewritten with receipt / counter words (ar 6 of 10 receipt words, fa 5 of 10 "rasid").
  - 2 money-side ambiguity: 34 fa "tasviye-hesab" (settling could be OUR payment) -> customers settled; 65 id "tagihan jatuh tempo" (could be bills WE owe) -> customer receivables.
  - 12 kind boundary: 256 ar Gulf "what happened today in the shop" as today_summary contradicts the bank (ar "ish sar al-yom" = activity); 104 ar "who dealt with us today" and 378 sd "how was today's business", 379 sd "who came" were not activity (= app log of edits/deletes); 89, 100 ar read as activity / sales total; 82 ar asked the Hijri date; 186, 189 id "dapat berapa" (revenue or profit); 264 id direction of "dikirim"; 302 ar "invoices we bought"; 324 fa "what do you do" is abilities, not who_are_you.
- 18 unnatural, stiff, grammar or wrong dialect: 76, 209 ("tickets" for receipts), 247, 255 (statements, not questions), 260 (Maghrebi "hawsala" in a Gulf cell), 126, 139, 149, 163, 170 (one-word swap of a bank row), 283, 290, 380 (sd grammar), 311, 313, 314, 320 (fa stiff long frames), 351.
- 4 decisive-word share: 269 (id dikirim 4 -> 5), 330, 334 (ar noun sadaad/daf'a 9 -> 7 of 10), 344 (id informasi 8 -> 7 of 10).
- 4 of my own rewrites hit the checks and were rewritten again in new frames (221 exact held-out, 76 near probe, 186 REPORT review_o other label, 302 REPORT probe other label).

Checks on the final file (outputs in build/tw/):
- full gate `gate --sealed /tmp/tw-probe/sealed`: rc 0, candidate bank 13759 (base 13374), held-out identical, 0 REPORT (gate-final.txt)
- `gate --leak-only` measured sets: clean (leak-a-final.txt); with `--sealed /tmp/tw-probe/sealed`: clean (leak-b-final.txt); 0 REPORT lines
- ledger `hudhud_claude_input_ledger.py --check --sealed /tmp/tw-probe/sealed`: OK (reserve, generative NOT CHECKED: none exist yet)
- g0-check: NOT SIGNED (unchanged; no tag made). No learning run.
- Not run: owner-dev (O3), Test A (O4), cycle.

O1 list for the owner: docs/training-window-o1-list.md (21 lines, Roman Urdu).
Native check still needed (D17, not native-verified): sd (163 "bachiyo" for net profit, 170/179 verb forms, 283, 290 "gunjaish", 378/379 "badlayo/meti", the nafo/kamai rows); bn HC-14 (khata vs boi, "halchal"); ar Egyptian HC-14 (76 "an-natiga", 82, 85, 92, 96, 100, 104) and HC-17 330; ar Gulf HC-10 (mixes Kuwaiti shinu, Emirati shu, Saudi wesh/aish; 248 "tawseelat" may read as outgoing deliveries); ar HC-09 208 "wasl" (receipt vs arrived); fa colloquial HC-16 (311, 313, 314, 320) and HC-09 "fish zadim", "qabz"; id lowest risk (189 "hasil bersih").
Next: owner answers O1 (label), O3 (owner-dev leak check), O2 (G0 tag); then step 5 merge/label and step 6 cycle 1.

## CHECKPOINT 5 (15 Dec 2026 ~08:50, integrator)
- Owner said yes (15 Dec, tapped) to O1 label=owner, O2 G0 tag, O3 owner-dev leak check.
- O2: annotated tag hudhud-g0-30nov2026 made locally on a1b10657 -> g0-check: G0 SIGNED. Pushing the tag to GitHub was refused by the session proxy (HTTP 403 policy); not retried. The tag exists in this checkout only.
- O3: /home/claude/work/owner-dev does not exist in this workspace (the whole /home/claude/work is absent after the restart): the owner-dev leak check could not run. Protected folder for the cycle: /tmp/tw-probe/sealed (probe P).
- additions sha256 d0188c96... (= additions-w1.tsv); ledger --check with --sealed /tmp/tw-probe/sealed: OK (reserve, generative NOT CHECKED: none exist).
- Next: cycle 1 without --apply: scripts/hudhud_cycle.sh --additions build/tw/additions.tsv --sealed /tmp/tw-probe/sealed --out build/tw/cycle1

## CHECKPOINT 6-8 (15 Dec 2026, Opus decision) - cycle 1 NO-SHIP analysed; decision: STOP the window, keep today's model

Cycle 1 (`build/tw/cycle1`, additions d0188c96..., protected folder /tmp/tw-probe/sealed; owner-dev absent so O3 not run) said NO-SHIP.
Step 7 measured in a scratch worktree /tmp/wt-cand (train-window + cycle1 sense-candidate.bin and bank.tsv; never committed, removed after).
Scratch runner (outside the repo, compiled against cycle1/classes): build/tw/step7/src/TwRun.kt; its full-bank rows equal `rows-candidate-313.tsv` byte for byte.
Evidence in build/tw/step7/ (git-ignored): probe-figures.txt, ablation-table.txt, probe-base/cand.txt. No held-out/owner/review/probe sentence is written here.

### 1. Seed-safe money failure (hard-zero guard)
- Row: review_d.tsv:770 (en, Figure:TO_GET). Expected CUST under all five shuffles; candidate: 313/1000/2000/4000 = CUST, **3000 = no money side**
  (re-run: reading Status:LOW_STOCK; sense top still to_get 0.942, base bank under 3000 gives 0.990). Not an opposite side (never SUPP), but a lost money reading.
- Cause: shuffle churn, NOT a data row. Re-learnt 22 near-candidate banks (candidate minus one class, minus all negatives, minus all positives, minus 8
  single neighbour cells): the row reads TO_GET under 3000 in **all 22**. No additions row of any class/cell is the cause; the candidate's own shuffle put
  to_get under the overrule line (0.95) and a stock rule took the frame. Engine fragility registered as **BC-1150** (OPEN FAULT, Kotlin guard route).

### 2. Lost rows under 313 (19), by group and cause (ablation = which removal brings the row back)
| Group | Rows (file:line, lang, kind -> now) | Cause |
|---|---|---|
| Data, convention conflict | review_d:433 sd SALES_TODAY -> Period:PROFIT (lost in all 3 ensembles) | HC-08 sd profit positives ("earned" = profit; the bank's 17 "earned" rows are all profit). Back only without HC-08 or without all positives. Structural: review_d's gold disagrees with the bank's convention |
| Data, negatives together | heldout:1135 id invoices_today -> sales_period (all 3 ensembles) | the 165 hard negatives as a whole (back only under ALLNEG; not under the id sales_period cell alone): "sales + span" frames pull "sales invoice + span" |
| Data, marginal | review_d:1049 ar count_products -> Status:LOW_STOCK (all 3 ensembles; sense 0.996 -> 0.974) | positives broadly (back under ALLPOS, HC-07/08/09/10/17/18); no single cell |
| Became a money reading (W4) | heldout:1010 sd entries_today -> collected; owner_1000:120 (K0118) Collected -> Drawer; review_d:433 above | churn (1010 back under 14 of 22 banks incl. NEG sd.collected; K0118 under 9) |
| Churn of this shuffle | heldout:521 bn who_are_you, 126 en act_fly, 5 en how_are_you, 788 fa can_talk, 238 ur plans_status, 158 ur privacy; owner_1000:464 + owner_set:180 (same frame, PROFIT -> SALES); review_d:483 in (NOT_PAID -> WhenPays, same CUST side), 665 ur-Latn; review_o:767 en, 859 in, 163 ur-Latn, 213 ur-Latn | come back under most single-class removals; none of these kinds or languages is in the additions (en/ur/ur-Latn have no rows); review_o:767 and 213 lean to shop_info but removing the id shop_info cell does not bring them back |
Held-out per kind/language (W5): under 313 no kind loses >1 net, no language >2 (en -2, ur -2), no part-5 neighbour cell loses; under 1000/2000 no kind >1. W5 passes.

### 3. Probe P (step 7, under 313, base = shipped sense.bin d79eab4b..., candidate = sense-candidate 9203b2db...)
- Positives: 62 -> 83 of 126, **net +21** (22 gained, 1 lost); **13 of 21 cells gain >= 1** (12 with net gain). Negatives: 79 -> 83 of 105, **net +4** (5 gained, 1 lost: ar invoices_today -> sales_today).
- Cells gaining nothing (stay OPEN): sd party_limit (1/6), ar bills_today (4/6), ar collected (3/6), id collected (2/6), fa expiring (2/6), fa owner_name (5/6),
  ar date_time and ar today_summary (6/6 already at base); id privacy +1/-1.
- 35 probe readings changed; none moved onto an opposite money side.
- So the data DOES teach (W6's probe part passes); the window fails on the guards and the noise, not on learning.

### 4. Decision W1-W8
- W1 FAIL: cycle NO-SHIP (rule 3 under 313: held-out +4 < +6, owner +7 < +12; rule 6: HudhudSeedSafeMoneyTest).
- W2 FAIL: the seed-safe money guard (a money reading lost under one shuffle). Five sets x three ensembles 0 wrong side/amount/person/product; probe 0.
- W3 not run (moot after W1/W2/W4).
- W4 FAIL: review_d 1043 < 1045, review_o 1070 < 1072; three lost rows became money readings (heldout:1010, owner_1000:120, review_d:433). owner_set 163, owner_1000 820 pass.
- W5 pass. W6: probe part PASSES (+21, 13 cells, negatives +4); held-out part FAILS under 313 (+4). W7 not run.
- W8 FAIL/OPEN: owner-dev folder absent in this workspace (O3 could not run); O4 Test A pack not run.
- **NO-SHIP confirmed.**

Cycle 2 or stop: **STOP the window and keep today's model** (sense.bin d79eab4b..., held-out 1118, owner 160/816, review 1047/1074). Reasons:
1. Measured, not guessed: of 22 near-candidate banks (each a plausible cycle-2 data change: a class or a cell removed), **none** passes even the
   313-only gates together (held-out >= +6, review_d >= -2, review_o >= -2, owner_set >= 160). Review_d moved -5..-1, review_o -6..0, held-out -5..+8, owner_set -3..+3.
2. The review losses are structural: review sets count a row only if it reads EXACTLY as the shipped 313 sense read it, so any re-learning re-rolls
   readings (today's own bank under ensembles 1000/2000 already loses 1/1 and 1/3). W4's "at most 2" sits inside that churn; a data change cannot remove churn.
3. The seed-safe failure is churn too (back under all 22 banks), i.e. any new bank is a new roll of the same dice for that guard (now BC-1150, a Kotlin fix).
4. The data-caused losses are few and two are conventions, not mistakes (sd "earned" = profit vs review_d's gold; "sales invoice + span" vs "sales + span"); fixing them
   costs the gains they share frames with (HC-08 sd held-out/probe gains need exactly those rows).
5. W8 cannot pass in this workspace (owner-dev absent), so even a lucky cycle 2 could not ship today. Thresholds may not change between cycles (plan part 6).
What is kept: additions-w1.tsv (committed) and probe P untouched (unlearnt) for a later window; the 21 HC classes stay OPEN (none FIXED: nothing shipped).
Recommendation for a later window (owner decision, not this window): first fix BC-1150 and the review-set measure (score review rows against the churn
of the base bank under the other ensembles, decided BEFORE any data), then re-run cycle 1's file unchanged.
Not done: W3, harness, baseline, sweep and dialogue on the candidate (moot). /tmp/wt-cand removed. Next: integrator reports to the owner; no --apply.

## CHECKPOINT W2-1 (15 Dec 2026, branch `tw2-data` from `kmp-desktop-16` at `dd40a66e`) - window 2 data: additions w2 written and leak-clean

File: `scripts/experiments/class_bank/additions-w2.tsv` = `build/tw2/additions.tsv` (git-ignored copy), SHA-256 `e1e2c70592d12918e3b8a56b8e9f4d86d471f05baf6a54a33adb8db0927c8ff0` (both copies identical).
Format as w1: `lang<TAB>kind<TAB>sentence<TAB>synthetic<TAB>HC-xx;label=owner` (O1/D15-10). 767 rows, 767 distinct sentences, no digits, `{NAME}` only in HC-03 (36 rows) and HC-17 (27 rows).
Written from the plan's glosses and the decisive words only; no probe, held-out, owner, review, owner-dev or sealed file was opened (leak tools print file:line only; matches were never opened).

Rows: w1 kept 381 of 385 + 386 new = 767. By language: ar 248, fa 192, id 190, sd 109, bn 28. By class (pos + neg): HC-06 152, HC-14 84, HC-08 79, HC-07 72, HC-09 72, HC-10 72, HC-03 38, HC-05 38, HC-11 38, HC-16 38, HC-13 28, HC-17 28, HC-18 28.
New rows per cell: +10 positives in each of the 21 positive cells, +20 in the six cells that gained nothing in window 1 (sd party_limit, ar bills_today, ar collected, id collected, fa expiring, fa owner_name); +3 hard negatives in each of the 35 neighbour cells (ar today_summary has +10 as positive and +3 more in its neighbour role, +13). New frames per cell: other word order, short and long, colloquial and formal, dialect spellings, typos and common misspellings (dropped hamza or ta marbuta, split or joined zero-width-non-joiner in fa, colloquial abbreviations in id), with and without `{NAME}` where the cell has a person (HC-03, HC-17: one or two rows each without a name).
Final cell counts (class, lang, kind: w1 -> w2): positive cells 10 -> 20 (30 for the six); neighbour cells 5 -> 8 (ar today_summary 15 -> 28). Exceptions in HC-08 sd (below).

HC-08 Sindhi, separated as decided: the four w1 profit rows with "earned" wording were taken out of the profit cell (w1 file lines kept in additions-w1.tsv, not changed): "today how much did we earn" now teaches sales_today, "yesterday ... earned" sales_period; the two "this week / this month earnings" rows were dropped (not relabelled). Profit sd now holds only nafo / faido / bachat wording (6 kept + 14 new = 20), none with kamai / kamayo. New sd cell sales_today (6 rows: kamayosin and wikro today), sales_period 9 (5 + 3 + 1 moved), collected 8.
BANK CONFLICT TO DECIDE (not changed here): the shipped bank holds sd rows with "earned" wording labelled profit (shared/hudhud/sd.tsv:196, 198, 199; shared/hudhud/more/sd.tsv:290, 298), and sd.tsv:198 is the same frame that review_d's gold reads as sales. The gate refuses the exact duplicate of sd.tsv:198 (it was replaced by a "wikro" row), but "اڄ ڪيترو ڪمايوسين" (sales_today) next to the bank's "اڄ ڪجهه ڪمايوسين" (profit) is a near-contradiction the gate does not see. If the integrator wants zero contradictions, drop the two "kamayosin" rows (additions-w2.tsv lines of sd sales_today/sales_period with ڪمايوسين); the "wikro" rows carry the sales meaning alone.

Leak and gate results (`python3 -I scripts/hudhud_cycle.py ...`, all at the SHA above):
- `gate --leak-only --additions F --out build/tw2-leak-a` (measured sets): CLEAN, 0 REPORT lines. First draft: 24 problems (14 refusals + 8 REPORT + word rule), rewritten.
- `gate --leak-only ... --sealed /tmp/tw-probe/sealed --out build/tw2-leak-b` (probe P): CLEAN, 0 REPORT. First draft: 14 refusals + 9 REPORT, rewritten in two more passes.
- full `gate --additions F --sealed /tmp/tw-probe/sealed --out build/tw2-gate`: rc 0, candidate bank 14141 lines (base 13374), held-out identical, `hudhud_sets` gate clean, 0 REPORT; it refused 6 rows in its first run (5 already in the bank word for word, 1 exact sentence the bank holds as `profit`), all rewritten.
- ledger `hudhud_claude_input_ledger.py --check --additions F --sealed /tmp/tw-probe/sealed`: OK (reserve, generative NOT CHECKED: none exist).
- Not run: owner-dev leak check (folder absent in this workspace, O3), Test A pack (O4), the cycle, any training, harness, baseline.
Rows rewritten in new frames after a leak or gate hit: 49 of the 386 new rows (18 + 23 + 1 + 1 + 6 hits across passes, no row edited towards a protected row; matched sentences never opened). Most hits fell on the simplest frames ("today's sales how much", "who are you"): the simple frames of this domain are already in the measured sets, so the new variety sits in longer and colloquial frames.
Native read needed (D17, not native-verified): sd (all 109 rows; the nafo / faido / bachat rows, "ادھار" spelling variants, "مال وڪڻيوسين", HC-03 party_limit frames, the kamai rows above); ar Egyptian cells HC-14 (date_time, today_summary, activity) and HC-05 / HC-17 rows that use Egyptian "امتى / ميعاد" next to formal ones; ar Gulf HC-10 (mixed Kuwaiti / Emirati / Saudi words); ar HC-06 collected dialect mix (Levantine "شو قبضنا", "قديش"); bn HC-14 (loan words "সামারি", "ওভারঅল" in Bengali script); fa colloquial HC-16 / HC-11 (spoken forms "منو", "ذخیره کردی", "داره ... میشه"); id lowest risk (abbreviations "brp", "yg", "hr", "udh").
Next: Opus data review of w2 (labels, decisive-word share, the sd kamai decision), then cycle 2 under `--review-rule w2` with the owner-dev folder when available.

## CHECKPOINT W2-2 (15 Dec 2026, Opus data review of additions w2, branch `tw2-data`, reviewed at `be077f7f`)

Reviewer: Opus. Read: plan (D15-14 Window 2 rules, part 4 glosses), CHECKPOINT 3 and W2-1, the 386 new rows of the file, bank rows (training data) of the
target and neighbour kinds, and `AnswerFacts.returns` for what the returns answer shows. NOT read: probe P, held-out / owner / review rows, owner-dev,
sealed folder (tools print counts and file:line only). The 381 window-1 rows were not reviewed again.
File after review: `scripts/experiments/class_bank/additions-w2.tsv` = `build/tw2/additions.tsv`, SHA-256
`4904d447d6b524f2f66cf29409230fef18dba1ca5ba1d30f5f32f3a0bf009426` (both copies identical). 765 rows (381 w1 + 384 new), 765 distinct, no digits,
`{NAME}` only in HC-03 (36) and HC-17 (27). By language: ar 248, fa 192, id 190, sd 107, bn 28.

Dropped 2 (integrator's decision on the Sindhi conflict): the two sd sales rows with "kamayosin" (w2 lines 547 sales_period, 551 sales_today, both the
w1 profit rows moved in W2-1). The file now holds no kamai / kamayosin row; the "wikro" rows carry the sales meaning. Not replaced (no new sentence, so
no new leak risk). Cell counts after: HC-08 sd sales_period 9 -> 8, sd sales_today 6 -> 5; every other cell unchanged (positive cells 20, the six
cells 30; neighbour cells 8; ar today_summary 28).
Registered: **BC-1250** (OPEN FAULT, NONE / NONE) for the shipped bank's sd "earned" rows labelled profit (`shared/hudhud/sd.tsv:196,198,199`,
`shared/hudhud/more/sd.tsv:290,298`) against review_d's gold, which reads that frame as sales; to be decided with the owner and a native Sindhi
reader, not fixed here. `scripts/check_bug_classes.py`: register OK (900 classes).

Rows rewritten: 61 distinct of the 386 new (kind and class unchanged on each; numbers are w2 lines at `be077f7f`):
- 5 money side / direction (the most serious):
  - 615 ar, 631 id: goods WE returned to the supplier were labelled returns_today, but that answer lists counter-sale returns by customers with
    their refunds (`AnswerFacts.returns`: countedReturnsBetween, refundAmount, walk-in name): opposite direction. Rewritten as customer returns.
  - 416 fa "pul dar-avardim" (= earned money): the HC-08 lesson, reads as profit/takings, not collected. Now customers paid from their credit.
  - 656 sd "deno aahe" can read as what WE still owe {NAME}; 712 ar "shkthar baqi 'ala sadad" reads as the amount still owed (party_balance).
- 22 wrong or ambiguous kind:
  - entries_today exists as its own kind: 482 ar "what was recorded in the book today", 756 / 757 / 759 sd "what was written / show all today's
    entries / what was entered" read as entries, not activity (edits and deletes). Rewritten with edit / delete / log words.
  - 406 ar, 454 id "how many customers bought this month" is not count_customers (customers in the book); 765 sd asked how MANY customers paid (count),
    not the amount collected.
  - 511 fa "what things did we sell today" leans to items sold, not the sales total; 521 id "catat" (= record) is an entry command, not a question.
  - 469 ar "today's work" (could be the day's business) and 480 ar "barnamig" (also = the app, an activity cue) in today_summary.
  - 582 ar "shkthar wasl bai'" reads as "how far did sales reach" (sales_period); now an explicit count of receipt slips.
  - 613 ar "tawseelat" (outgoing deliveries, the CHECKPOINT 3 note), 614 ar Levantine "shu" in a Gulf cell plus "orders", 623 id "pesanan ... masuk"
    (customer orders): rewritten as goods from the supplier.
  - 669 ar "fatura ... wasalat" (deliveries cue), 677 ar "invoices we bought" (window 1 lesson 302): rewritten as purchase invoices recorded / received.
  - 704 fa "who you are AND what you do" (window 1 lesson 324: what you do = abilities): now who you are only.
  - 393 ar "raja' lana" (returns cue) -> customers paid their debts; 420 fa "pas dadand" anchored to their debt.
  - 710, 715 ar: "maw'id" is a party_promise cue in the bank; its share in HC-17 party_when_pays cut from 6 to 4 of 20.
- 24 template / one-word swap of a bank row or a file row (teaches nothing): 460, 465, 476, 506, 533, 541, 558, 569, 570, 572, 573, 599, 601, 642,
  658, 660, 681, 708, 711, 713, 716 (same tokens as a bank row, reordered), 719, 730, 750. Two of my own rewrites (558, 631) hit window 1 rows 183 / 269
  in my second check pass and were rewritten again. Cross-kind minimal pairs (profit vs cashbook, laba vs penjualan) were KEPT: they are the
  contrast the cells want.
- 10 language / stiffness: 391 (Gulf "warni" in an Egyptian row), 396 ("hasilat at-tahsil"), 468 ("kam ash-shahr"), 494 bn, 513 fa, 519 id
  ("harian hari ini"), 576 ar ("sold in a receipt"), 611 ar and 629 id (statements, now questions), 755 sd ("dauran").

Checks on the final file (outputs in build/, git-ignored), all on the first run after the edits:
- `gate --leak-only` measured sets (`build/tw2r-leak-a`): clean, 0 near-duplicates, 0 REPORT.
- `gate --leak-only --sealed /tmp/tw-probe/sealed` (`build/tw2r-leak-b`): clean, 0 REPORT.
- full `gate --additions F --sealed /tmp/tw-probe/sealed` (`build/tw2r-gate`): rc 0, candidate bank 14139 lines (base 13374), held-out identical,
  hudhud_sets gate clean, 0 REPORT, Claude-input rows 765 of 765 synthetic.
- ledger `hudhud_claude_input_ledger.py --check --additions F --sealed /tmp/tw-probe/sealed`: OK (reserve, generative NOT CHECKED: none exist).
- Not run: owner-dev leak check (folder absent, O3), Test A pack (O4), the cycle, any training.

Native read still needed (D17, not native-verified), in addition to W2-1's list: sd rewrites 533, 541, 642 ("ketran rupyan ji"), 656 ("gunjaish"),
658, 755-759 (ferfar / tarmeem / lag / meti), 765; ar Egyptian 460, 465, 468, 476, 482, 708, 710; ar Gulf 611, 613, 614, 615; ar 712 "ba'd kam
yom"; fa 416, 506, 511, 704, 750; bn 494.

**Verdict: READY-FOR-CYCLE** (data side). The cycle must still be run with `--review-rule w2`, and W8 still needs the owner-dev leak check (O3)
and Test A (O4) before any `--apply`. BC-1250 stays open for the owner and a native reader.

## CHECKPOINT W2-3 (15 Dec 2026, Opus decision, branch `tw2-c1` from `kmp-desktop-16` at `57c5b4eb`) - window 2 cycle 1 NO-SHIP analysed

Cycle 1 (`build/tw2/cycle1`, `--review-rule w2`, additions `4904d447...` 765 rows, `--sealed /tmp/tw-probe/sealed`, engine `57c5b4eb`, candidate
sense `d0a51afb...`) said NO-SHIP for one reason: wrong side 1 under ensemble 1000 (owner_1000). Measured in a scratch worktree `/tmp/wt-cand2`
(HEAD + the cycle's `sense-candidate.bin` and `res/hudhud/bank.tsv`; never committed, removed after). Scratch runners outside the repo
(`TwRun.kt` from window 1, `TwRank.kt`: sense top-3 by key, no sentence printed) compiled against `cycle1/classes` with a private lock
(`/tmp/tw2-own.lock`). The runner's ensemble-1000 rows equal `rows-candidate-1000.tsv` row for row (sorted). Evidence in `build/tw2/step7/`
(git-ignored): ablation-1000.txt, noise-10ens.txt, probe-figures.txt, probe-moves.txt. No held-out, owner, review or probe sentence is written here.

### 1. The wrong side: owner_1000:108 (K0106), reshuffle noise on a known unstable row
- The row is the first of the three seed-unstable rows of window 1 step 0 (owner_1000 108, 251, 309; 108 = 4 of the 6 single-seed hits) and
  row 1 of docs/seed-instability-14dec2026.md (class (c): names no side; BC-941 left it "deliberately NOT forced"). It is a miss in base and
  candidate under every ensemble; its gold allows only the RECEIVE/IN family, so a Figure:TO_GIVE reading is a wrong side.
- Readings: base 313/1000/2000 = Drawer / Unknown / **Figure:TO_GIVE**; candidate = Drawer / **Figure:TO_GIVE** / Drawer. The base's own 2000
  re-learning makes the same wrong side.
- Sense top-3 (TwRank): shipped drawer .614, to_give .238; candidate 313 drawer .506, to_give .313. The rules read nothing (ground NONE), so the
  sense answers; to_give is always second, and any re-roll can put it first.
- Ten paired ensembles (1000..10000, 15 seeds each, base bank and candidate bank learnt the same way): Figure:TO_GIVE in **base 2 of 10**
  (2000, 9000) and **candidate 3 of 10** (1000, 6000, 8000). No other row of the five sets reads a wrong side in any of the 20 models.
- Ablation under 1000 (candidate minus each of the 13 classes, minus all 277 negatives, minus all 488 positives): the row reads Drawer under 12
  of 15 banks and Figure:TO_GIVE without HC-06, HC-07 or HC-14. No class, and neither polarity, is the cause: removing almost anything re-rolls it.
- Cause: engine fragility, not data. Registered **BC-1260** (OPEN FAULT, Kotlin guard route) - shape: a request for a total of cash that names
  no side (no word of owing, paying or getting), no debt word and no person; the rules read nothing and the learnt sense, unsure, can take a
  sided balance (to_give / to_get) as its first or second label.

### 2. D15-15's owner bound and the other D15-15 / W4 items the verdict did not list
The verdict applies D15-15 only to the review sets; for the owner lists it still uses rule 4's -12, and it does not apply W4's hard zero on lost
rows outside the review sets. Registered **BC-1261** (OPEN FAULT, tooling). Checked by hand:
- owner_set (bound base - 4): 160->159, 161->161, 160->160: passes.
- **owner_1000 (bound base - 1): 817->817, 822->819 (-3), 817->820: FAILS under 1000.** Lost under 1000 (8, gained 5): owner_1000:25, 36 Today ->
  Status:BOOK; 76 Figure:SALES_TODAY -> Cashbook; 464 Period:PROFIT -> Period:SALES; 616 Today -> Figure:TO_GET; 667 Today -> Count:CUSTOMERS;
  736 Help:screen_payment_voice -> Drawer; 857 Status:STAFF -> Chat:WHO_ARE_YOU. Base-1000's 822 is the top of the measured range (816-823).
  Ablation under 1000: every one of the 15 banks is -2..-7, none reaches -1 (no class to remove). Ten paired ensembles, candidate minus base:
  -3, +3, -2, -4, 0, -2, -2, -1, -1, 0 (mean **-1.2**; 7 lower, 2 equal, 1 higher); the candidate reads 817..820 (never under the shipped 817),
  base 817..822. Two base re-learnings differ by -5..+5 and **31 % of base pairs fail a -1 bound**.
- Lost rows that became a money reading under 313 (W4 / D15-15 hard zero; the churn list names only review rows): owner_set:28 Cashbook -> Drawer;
  owner_1000:120 Collected -> Drawer (window 1's K0118 again), 228 Collected -> Figure:WHO_OWES_MOST (sense .989 -> .995 crosses FIRM_TURN .99),
  616 Today -> Figure:TO_GET; heldout:46 en who_owes_most -> to_get, 416 hi app_about -> profit, 1135 id invoices_today -> sales_period.
  In the ten base re-learnings against the shipped sense: owner_set:28 5 of 10, owner_1000:616 4, 120 2, 228 2, heldout:46 1 (churn of the
  unchanged bank); every one of the 10 base re-learnings turns at least one owner_1000 row into a money reading (owner_1000:437 in 9, 464 in 4).
  heldout:416 -> profit appears only in the candidate's 313 ensemble (1 of 11). **heldout:1135 is data-caused**: lost in 11 of 11 candidate
  ensembles (base 1 of 10), back only without HC-08 (window 1: same row, back only without all negatives).
- Review sets (w2 rule): passes (-1/-1, -2/-3, -2/+2; money losses only review_d:8, review_o:39, both on the churn list). Lost under 313:
  review_d:1049 Count:PRODUCTS -> Status:LOW_STOCK, review_o:213 Period:SALES -> Shop:PHONE (both lost in window 1 too); under 1000 also
  review_d:910 SALES_TODAY -> Activity, review_o:163 Goods:OVERVIEW -> Goods:STOCK.
- W5 (held-out per kind / language / part-5 neighbour cell): passes (313: four kinds -1, en/hi/ur -1; no part-5 neighbour cell loses).

### 3. Probe P (step 7, under 313; base = shipped sense `d79eab4b...` on the repository tree, candidate `d0a51afb...`)
- Positives: 62 -> **90** of 126, **net +28** (28 gained, 0 lost); **14 of 21 cells gain >= 1**. Negatives: 79 -> **85** of 105, **net +6** (6
  gained, 0 lost). 40 readings changed; none onto an opposite money side. One negative row (ar sales_period, P index 133) moved from no
  reading to collected: wrong both times, now a money reading (not a side).
- Cells gaining nothing: sd party_limit 1/6, fa collected 2/6, id profit 4/6, sd profit 5/6, fa owner_name 5/6, ar date_time and ar
  today_summary 6/6 at base. Window 1 was +21 / 13 cells / negatives +4: window 2's data teaches more and loses no probe row.

### 4. Decision W1-W8
- W1 FAIL (verdict NO-SHIP). W2 FAIL (wrong side, owner_1000:108 under 1000). W3 not run.
- W4 / D15-15 FAIL by the letter on two items the verdict did not list: owner_1000 -3 under 1000 (bound -1), and seven lost rows that became
  money readings under 313 (six of them churn rows of the unchanged bank, heldout:1135 data-caused). owner_set and review parts pass.
- W5 pass. W6 PASS (probe +28 / 14 cells / negatives +6; held-out +8/+8/+13). W7 not run. W8 still open (O3 owner-dev check, O4 Test A).
- **NO-SHIP confirmed. No data change (option b):** no class causes the wrong side or the owner_1000 shift; the one data-caused loss is one
  held-out guard row (heldout:1135, HC-08 id) whose kind and language pass W5, and the HC-08 rows carry probe gains.
- **A re-run of the same additions after the guard alone would not ship honestly:** the cycle's ensembles are fixed (313/1000/2000), so every
  figure the guard does not touch comes back the same: owner_1000 -3 under 1000 and the seven money-reading losses under 313 would still fail
  D15-15 as written, and the verdict as it is (BC-1261) would not say so.

Recommendation (owner and integrator; nothing applied):
1. Close cycle 1 and window 2 with today's model kept (sense `d79eab4b...`). additions-w2.tsv and probe P stay; the 21 HC classes stay OPEN.
2. One small engine batch (then the engine freeze resumes): BC-1260 guard (Kotlin, seed-safe, tested under single seeds 313, 316, 318, 324 and the
   ensembles that made the wrong side: base 2000/9000, candidate 1000/6000/8000), and BC-1261 (the verdict enforces all of D15-15 and W4's hard
   zero on owner and held-out lost rows, with its tests).
3. The owner decides the owner measure again, the way the review bound was made (from the same 20 re-learnings of the unchanged bank, no
   candidate figure used): under 313 keep owner_1000 >= base - 1 (the 20 re-learnings' minimum 816 = 817 - 1, and the candidate never went
   under 817 in 10); under 1000/2000 a bound from re-learning pairs (the measured range 816..823 allows 7; 31 % of pairs here fail -1, so -1
   refuses about half of pure reshuffles over two ensembles); an owner and held-out churn list for the money-reading hard zero (owner_set:28,
   180; owner_1000:120, 228, 437, 464, 616 at least - to be measured on all 20). D15-15's -1 under 1000/2000 used the shipped-relative minimum
   for a re-learning-to-re-learning comparison, so it sits inside the noise; the candidate's paired mean -1.2 over 10 ensembles is a small,
   consistent cost that a per-ensemble bound cannot see, so a paired mean over 10 ensembles is worth adding beside it.
4. Then window 3 (new measure = new window, plan part 6): the SAME additions-w2.tsv re-run unchanged, with O3 and O4 done.
Not done: W3, W7 (harness, baseline, sweep, dialogue on the candidate), calibration compared against the base (read only). Next: integrator
reports to the owner; no --apply.
