# Training window plan (Marhala 7) - 14 Dec 2026, reviewed 15 Dec 2026

Draft 14 Dec 2026 (Sonnet, read-only study at `1b8fc98`). **Reviewed and corrected 15 Dec 2026 (Opus) at `e2117cd`** (branch `kmp-desktop-16`), against the
real scripts and with fresh measurements (listed in part 2, each with its command). Nothing here changes code, data or a protected set; no training was run
for this review. No held-out, owner, review or sealed sentence is printed here. The owner-dev folder (`/home/claude/work/owner-dev`) was NOT opened.

What the review changed (details in each part):
1. **G0 blocks the cycle in this checkout.** `hudhud_cycle.sh` runs `hudhud_cycle.py g0-check` before it compiles and learns; `--apply` checks it again.
   G0 IS signed (D87, 8 Dec 2026), but the proof the scripts read, the annotated tag `hudhud-g0-30nov2026` at the signing commit `a1b1065`, is not in this
   checkout and not on `origin` (it was made locally and "pushing it needs the owner's yes", D87). Measured today: `g0-check` says `G0 NOT SIGNED: the rollback
   tag ... is not in this checkout`. The draft did not mention this. Owner item O2 (part 7); steps 0-5 do not need it.
2. **Held-out is 1118/1170, not 1119; none of the 20 classes was fixed** by the rules of `2fb2adc..e2117cd`. Re-measured row by row (part 3): the 51 rows of
   HC-01..HC-20 are all still missed, each in its class and language, plus ONE new miss (Bengali "ta-ta" as bye), which the BC-1104 review took out on purpose
   (it opened the goodbye for the product Tata Salt). BC-1133 and BC-1136 are money-entry classes, not held-out kinds. New class HC-21 (guard, no data).
3. **The draft's own example sentences leaked.** The cycle's leak check (`gate --leak-only`) on its 64 class-language examples refused 6 (2 exact review_o
   sentences, 2 near review sentences, 1 near a held-out row at 0.83, 1 a same-label held-out row by the D37 edit rule) and reported 3 more. The class bank's
   own invented examples of HC-17 and HC-18 are same-label held-out hits by D37 too. All in-language example sentences are removed from this plan (part 4).
4. **`scripts/hudhud_pairs.py` cannot make these negatives:** it writes partners for Roman Urdu, Urdu script and English only; ar, fa, sd, id, bn, hi
   "wait for a native speaker's rule (D17), and are left out, not guessed" (its header). Every row of this window is written by hand (`source synthetic`).
5. **HC-14 is Arabic AND Bengali** (Arabic date_time and today_summary, Bengali book_summary), not Arabic only.
6. **The draft's data subtotals were wrong** (positives 266, not 256; negatives 192, not 202; the 458 total was right). The spec is re-sized (part 5): 355
   rows for the 11 pure data classes, 385 with the two partial ones.
7. **Seed instability today is 6 of 15 seeds, not 11.** Re-measured: 7 wrong-side hits on 3 rows, all in owner_1000 (part 2). The "11 of 15" figure is from
   the morning of 14 Dec, before BC-941.
8. **The review sets cannot show a gain:** they score only their OK rows, and today every OK row is held (1047 of 1047, 1074 of 1074; the "/1115" and
   "/1167" are the files' row counts). Owner lists have no rows of the target languages that this plan could count. So the cycle's gain rule can only pass
   through held-out, which is no longer clean evidence. The window needs its own clean gain measure: a class probe set written before the data (part 6).
9. **Floors:** the cycle's rule 5 reads the tests' floors, `SHORT_FLOOR = 159`, `THOUSAND_FLOOR = 813`, held-out `FLOOR = 88` %, all looser than today's
   160 / 816 / 1118. The window holds today's figures instead (part 6).

## 1. Ek training cycle aaj kaise chalta hai (checked against the scripts)

One command: `scripts/hudhud_cycle.sh --additions FILE [--sealed DIR] [--reserve DIR] [--generative DIR] [--allow-no-protected] [--next-key]
[--others 1000,2000] [--no-calibrate] [--allow-word W] [--out DIR] [--apply]`; `--self-test` alone runs the tooling's own tests (no Java, no training).

**Inputs**
- The bank: `shared/src/jvmSharedTest/resources/hudhud/bank.tsv` (`label<TAB>sentence`, 13,374 rows, 65 labels; per label min 198, max 212), built by
  `scripts/gen_hudhud_bank.py` (recipe 2, the default) from the first-round files `shared/hudhud/<lang>.tsv` (10 sentences per label per language, every
  fifth kept back) plus `shared/hudhud/more/<lang>.tsv` (975 lines each, 980 for fa). So a (language x label) cell holds 8 + 15 = 23 bank rows (fa activity 28)
  and 2 held-out rows. The held-out set `.../hudhud/heldout.tsv` (1,170 rows, `lang<TAB>label<TAB>sentence`, 18 per label, 130 per language).
- The additions file (`#` lines skipped): `language<TAB>meaning<TAB>sentence<TAB>source<TAB>class`. Languages en ur ur-Latn hi bn ar fa sd id (`in` read as
  `id`); `meaning` a label of Hudhud.kt's meaning table; names and goods only as `{NAME}`/`{ITEM}`; no capital Latin word of 3+ letters outside the allow
  list; at least one letter of the language's own script. `source` one of `claude-input`, `checklog-class`, `synthetic`, `pair` (class required for all but
  `synthetic`; this plan requires it for every row).
- D25: every source counts as Claude-input (`VERIFIED_NON_CLAUDE_SOURCES` is empty). The ledger check refuses a Claude-input row whose class has no
  `label=` or `label=claude|ai|model|llm|assistant`; allowed: `label=rule|human|owner|annotation`. Which value is TRUE for this window is owner item O1 (part 7).
- `--sealed DIR` / `--reserve DIR`: folders OUTSIDE the repository (a folder inside it is refused). Discovery fails closed: only `.tsv/.csv/.txt` (and
  `.log`, skipped) may be in it, all UTF-8, else exit 2. A hit is said by file:line only. With neither flag the run prints "NOT CHECKED" and stops (exit 2)
  unless `--allow-no-protected`; `--generative` alone does not count. The ledger check also refuses a protected file that carries a Claude source tag in any column.
- G0: `hudhud_cycle.py g0-check` must say `G0 SIGNED` (annotated tag `hudhud-g0-30nov2026` at `a1b1065` or an ancestor of HEAD), else the cycle stops
  before learning (the gate and leak checks still run) and `apply` refuses.

**Steps** (~40 min on 2 cores end to end: the script header's figure, not re-measured here)
1. Gate (`hudhud_cycle.py gate`): columns, language, meaning, source, class; script letters; phone-shaped numbers; capital/name words and the test books'
   names; already in the bank (or there with another meaning); duplicates; LEAKAGE against held-out, owner_set, owner_1000, review_d, review_o (and
   `--sealed`/`--reserve`): exact folded key, 3-gram Jaccard >= 0.80 (refused whatever the label), D37 word Jaccard >= 0.80 / edit similarity >= 0.85 (refused
   only against a held-out row of the SAME label, else REPORTED for a person). Then the candidate tree and bank in `DIR/src`, `DIR/res/hudhud/`.
2. D25 ledger check (`hudhud_claude_input_ledger.py --check`) against the protected folders given.
3. `g0-check`, compile, learn (`HudhudCycle.kt`): candidate by `HudhudSense.trainShipped` (seeds 313..327, prune 200); base and candidate banks again under
   ensembles 1000.. and 2000.. (15 seeds each). Base at 313 = the shipped `sense.bin`.
4. Measure (`HudhudBaseline.pass`): `figures.tsv`, `rows-<base|candidate>-<ens>.tsv` (`set, key, right 1/0, reading`; held-out key = `lang, label, sentence`),
   `compare/<ens>-lost.tsv` / `-gained.tsv`.
5. Guards (`junit.txt`: since BC-1396, 16 Dec 2026, the WHOLE sense-dependent suite, every class `scripts/shared_harness/run.sh` runs, on the candidate; it holds `HudhudModelTest`, `HudhudSeedSafeTest`, `HudhudSeedSafeMoneyTest`); calibration (`calibration.md`, a report only).
6. Verdict (`verdict.md`): exit 0 SHIP, 1 NO-SHIP/refused, 2 usage (or G0 not signed), 3 a step failed.

**The cycle's SHIP rule** (`hudhud_cycle.py decide`; the draft described it correctly): (1) gate passed and the bank differs; (2) wrong side, amount, person,
product = 0 on all five sets under all three ensembles; (3) gain above noise under EVERY ensemble: owner lists together +12 OR held-out strict +6;
(4) no loss past noise under any ensemble: held-out -6, each owner list -12, each review set -12; (5) the test floors under 313 (159, 813, 88 %);
(6) `junit.txt` OK; (7) calibrated (no `--no-calibrate`). The window adds its own rule on top (part 6).

**The whole sense-dependent suite is part of the verdict (BC-1396, 16 Dec 2026).** Window 4's cycle said SHIP on 11 seed-safe tests while 21 of the 1,999
shared tests failed with the new sense (D15-24). Step 9b now runs every test class the shared harness runs (`shared_harness/sense_suite.sh`, on the cycle's own
compile; the compile lists come from `run.sh --print-tests`) with the candidate's `sense.bin` and bank, and each failing test is a NO-SHIP reason in `verdict.md`
(class and method name only; a suite that did not finish is one too). `--apply` refuses to write anything unless that run is clean. From window 5 on, a SHIP
therefore already means the harness is green with the candidate; the harness after `--apply` stays as the last check.

**`--apply`** (only after SHIP; refused unless the repository bank and the additions file are the measured ones AND G0 is signed): appends to
`shared/hudhud/more/<lang>.tsv`, the ledger `docs/hudhud-bank-additions.tsv` (1 data row today), rewrites `bank.tsv`, writes `sense.bin` (434,933 bytes today)
byte-compared with `DIR/sense-candidate.bin`, shrinks `scripts/hudhud_sets_overlap.tsv`, regenerates `docs/hudhud-data-manifest.tsv`, fills `DIR/model-card.md`.

**Where the learnt sense acts** (`docs/engine-map.md`): `byRules` -> `sideShaped` -> `HudhudSense.rank` -> `decide` (rules keep firm ground; the sense answers
where they do not; `SENSE_FIRM_TURN = 0.99`) -> post-passes. A retrain can therefore move readings the rules do not hold firmly (BC-941: 13 unrelated readings).

Not part of this window: `scripts/hudhud_learners.sh` (the learner comparison; M1-19 decided A0 stays), recipe 3 (`--next-key`, a separate cycle if ever).

## 2. Facts table (measured 15 Dec 2026 at `e2117cd` unless said)

| Fact | Value | How |
|---|---|---|
| Bank | 13,374 rows, 65 labels; cell (language x label) 23 rows | `wc`, `cut` |
| Held-out | 1,170 = 65 x 18, 130 per language, 2 per cell | `cut` |
| Shipped sense, today | held-out 1118/1170; owner_set 160/200; owner_1000 816/1000; review_d 1047 (all 1047 OK rows held, file 1,115 rows); review_o 1074 (all 1074 OK rows held, file 1,167 rows); wrong side/amount/person/product 0 | `HudhudBaseline.pass` with a row sink (part 3) |
| Held-out misses by language | ar 11, fa 9, id 7, bn 7, sd 5, ur-Latn 4, ur 4, hi 4, en 1 (52) | same run |
| Single seeds 313..327 (wrong money side, 717 gold-side rows) | **6 of 15 seeds, 7 hits on 3 rows**, all owner_1000 (lines 108 x4: seeds 313, 316, 318, 324; 251: 317; 309: 316); 4 of the 7 are Guessed cards; ensemble 0 | `scripts/experiments/hudhud_seed_side.sh 313 ... 327` (~9 min) |
| Dialogue | 94 scenarios, 246/246 turns, wrong money 0 | `scripts/hudhud_dialogue_metrics.sh` (8 min 40 s on a busy machine) |
| Harness | 1909 tests OK | `e2117cd` commit message (not re-run here) |
| Review sweep corpus | 10,266 lines | `wc -l` |
| G0 tag in checkout | absent (`g0-check`: NOT SIGNED); signing commit `a1b1065` is an ancestor of HEAD | `hudhud_cycle.py g0-check`, `git merge-base` |
| Test floors read by the cycle | owner_set 159, owner_1000 813, held-out 88 % | `HudhudOwnerSetTest.kt`, `HudhudSenseTest.kt` |
| Additions ledger | 1 data row | `docs/hudhud-bank-additions.tsv` |

## 3. Held-out misses at `e2117cd` (52 rows) and their routes

Re-derived row by row (a throw-away runner outside the repository calling `HudhudBaseline.pass` with a `RowSink`). Every class of the bank
(`scripts/experiments/class_bank/heldout_classes.tsv`) still has exactly its rows and languages; nothing is FIXED. One row is new:

| Route | Rows | Classes |
|---|---|---|
| Data for retrain (pure) | 19 | HC-03 sd, HC-05 ar, HC-06 ar fa id, HC-07 fa id, HC-08 sd id, HC-09 ar fa, HC-10 ar id, HC-14 ar ar bn, HC-16 fa, HC-17 ar, HC-18 id |
| Kotlin contract | 23 | HC-01 16 (all nine languages), HC-04 3 (ur, ur-Latn, hi), HC-13 2 (ur-Latn; sd half is data), HC-20 2 (bn, fa) |
| Existing guard | 10 | HC-02 3, HC-11 2 (bn; fa half is data), HC-12 2 (ar), HC-15 1 (bn, correct to ask), HC-19 1 (fa), **HC-21 1 (bn, new)** |

HC-21 (new, for the class bank and register at step 9): `bye` in Bengali "ta-ta" read as nothing, by decision of the BC-1104 review (15 Dec): "tata" alone
opened the goodbye instead of the product Tata Salt; a courtesy word is never read over the book's own. Route: existing guard, NO data (a bank row teaching
"ta-ta" = bye would bring the Tata collision back through the sense).

Data-route ceiling: 19 rows, plus the 2 partial halves (HC-11 fa, HC-13 sd) = 21 of 1,170 (1.8 %). Two of the 19 (HC-06 ar and fa) are HELD by the rules
("stage held"), so the sense may never be asked; expect the data to move the HC-06 id row and maybe not the other two (the "+ lexicon" half of HC-06 is a
rule change, outside this window). HC-01 (16 rows) is the largest single item and costs no data: decide its harness contract separately.

## 4. Leak findings and the leak rules for this window

Measured with the cycle's own tool (`python3 -I scripts/hudhud_cycle.py gate --leak-only --additions F --out build/...`; it prints ids and file:line only):
- The draft's 64 in-language example sentences: 6 refused, 3 reported. They are removed; part 5 gives English glosses only, which are never rows.
- The class bank's 20 `example_invented` sentences: HC-17 and HC-18 are D37 same-label hits on held-out rows. Never use the class bank's examples as seeds.

Rules for every row this window writes (data AND probe):
1. Written from part 5's gloss and decisive word only. The writer never reads `heldout.tsv`, the owner/review sets, the class bank's example column, or the
   other file (probe writers never see additions, additions writers never see the probe).
2. `gate --leak-only` clean against the measured sets for each file, AND additions checked against the probe (a copy outside the repo with a header
   line, since a sealed file with columns is read by its `sentence` column: `mkdir -p /tmp/tw-probe && { printf 'lang\tkind\tsentence\n'; cat
   scripts/experiments/class_bank/probe.tsv; } > /tmp/tw-probe/probe.tsv`, then `--sealed /tmp/tw-probe`), AND (owner item O3) against the owner-dev folder through `--sealed /home/claude/work/owner-dev`, run by the integrator after the
   owner's yes; no agent opens that folder, the tool prints file:line only.
3. Every REPORT line is decided by Opus at step 4 (drop unless the frame is clearly different); a refused row is rewritten in a NEW frame, never edited a word at a time towards the protected row.
4. Before `--apply` (owner item O4): the sealed Test A lives only on the owner's laptop (D12, D32), so its leak check is a one-click pack the owner runs
   there (`gate --leak-only --additions F --out build/x --sealed <his Test A folder>`; it says "leak check clean" or file:line counts, nothing else).

## 5. Data spec per class (cells, counts, hard negatives)

Sizing (decided, not measured): **10 positives per (language x kind) cell** (+43 % on a 23-row cell; the draft's 14 was +61 %), spread over at least
5 frames (at most 2 rows per frame); the class's decisive word in 5 to 7 of the 10, the rest the same meaning in other words so the sense does not learn
"new word = new kind". **5 hard negatives per neighbour cell**: the same frames as the positives with the decisive meaning swapped for the neighbour's
(label = the neighbour kind). A sentence that would need a label the bank does not have goes to a RULES list, not the bank (lesson 166).
If cycle 1 shows a cell not learnt (part 6, W6) and no loss, cycle 2 may raise only that cell to 14.

| Class | Positive cell(s) (kind, language) | Gloss of the frame (English, never a row) | Neighbour cells (hard negatives) | Pos | Neg | Total |
|---|---|---|---|---|---|---|
| HC-06 | collected: ar, fa, id | money customers settled / we received / "penagihan", over a span | to_get, count_customers, sales_today in each of the 3 languages | 30 | 45 | 75 |
| HC-14 | date_time ar; today_summary ar; book_summary bn | Egyptian "what is today" = the date; "what should I do today" = the day's summary; Bengali "summary of the whole book" | today_summary ar; activity ar; today_summary bn | 30 | 15 | 45 |
| HC-07 | cashbook_today: fa, id | expense nouns (fa "makharej", id "biaya") for today/yesterday | sales_period, sales_today in fa and id | 20 | 20 | 40 |
| HC-08 | profit: sd, id | profit with a suffix or as "earned" (id "untungnya", sd "kamaayosin") | collected, sales_period in sd and id | 20 | 20 | 40 |
| HC-09 | tickets_today: ar, fa | a COUNT of sale receipts over a week/month | sales_period, sales_today in ar and fa | 20 | 20 | 40 |
| HC-10 | deliveries: ar, id | goods that arrived (Gulf Arabic; Indonesian passive "dikirim") | returns_today, today_summary in ar and id | 20 | 20 | 40 |
| HC-03 | party_limit: sd | how far credit can go for {NAME} | party_balance sd | 10 | 5 | 15 |
| HC-05 | bills_today: ar | "purchase invoices" = supplier bills | invoices_today ar | 10 | 5 | 15 |
| HC-16 | owner_name: fa | "what do you call me" | who_are_you fa | 10 | 5 | 15 |
| HC-17 | party_when_pays: ar | expect a payment from {NAME}, with the noun (sadaad/daf') | party_last_payment ar | 10 | 5 | 15 |
| HC-18 | privacy: id | "informasi" meaning my data's privacy | shop_info id | 10 | 5 | 15 |
| **Pure data** | 19 cells | | 33 neighbour cells | **190** | **165** | **355** |
| HC-11 (fa half) | expiring: fa | goods whose date is running out | low_stock fa | 10 | 5 | 15 |
| HC-13 (sd half) | activity: sd | what work was done in the app today | collected sd | 10 | 5 | 15 |
| **Window total** | 21 cells | | 35 neighbour cells | **210** | **175** | **385** |

Row format: `<lang>\t<kind>\t<sentence>\tsynthetic\tHC-xx;label=owner` (the `label=` value only after O1; until then write `HC-xx` and add it at merge).
Not in the window: HC-01, HC-04 (contract first), HC-02/12/19/21 (guards), HC-15 (owner ruling), HC-20, the HC-06 lexicon, the Kotlin halves of HC-11/13.
Language check: ar, fa, sd, bn, id rows are reviewed by Opus and marked "not native-verified" (D17, D82); a native read is a release item, not a window gate.

**Class probe P (the clean gain measure, written BEFORE the data):** 6 rows per positive cell (126) + 3 per neighbour cell (105) = **231 rows**,
`lang<TAB>kind<TAB>sentence` (the held-out layout), committed at `scripts/experiments/class_bank/probe.tsv` with its SHA-256 in the checkpoint file before any
additions file exists; never learnt, never edited after the first cycle.

## 6. The window's decision rule (SHIP only when ALL hold; Opus decides)

Held-out shaped the rules of BC-1101..1136 and chose these classes, so it is no longer clean evidence: it is a guard here, not the proof.
Proof rests on sets the rules were not tuned on (owner_set, owner_1000, review_d, review_o), the hard zeros, and the probe P; the owner's sealed Test A comes later (G1, H2 of M1-14).

| # | Gate | Threshold |
|---|---|---|
| W1 | Cycle verdict | `verdict.md` says SHIP (its 7 rules), run with a protected folder (`--sealed`), never `--allow-no-protected` |
| W2 | Hard zeros | wrong side/amount/person/product 0: five sets x three ensembles (cycle), probe P under 313, dialogue metrics, and 0 new wrong DRAFTS in the review sweep |
| W3 | Seed stability | single seeds 313..327 trained on the CANDIDATE bank: wrong-side hits <= 7 (today's base) AND every hit row is one of today's 3 (owner_1000 lines 108, 251, 309); no new row |
| W4 | Untuned sets under 313 (the model that ships) | owner_set >= 160, owner_1000 >= 816 (today, not the test floors); review_d >= 1045, review_o >= 1072 (at most 2 lost each); EVERY row of `compare/313-lost.tsv` read and judged; any lost row that becomes a money reading or a wrong money side = NO-SHIP. Under 1000/2000: the cycle's noise limits **Window 2: the review part is replaced by "Window 2 rules" below (`--review-rule w2`).** |
| W5 | Per kind / per language (held-out rows files) | under 313: no kind loses more than 1 row net, no language more than 2, no neighbour cell of part 5 loses any; under 1000 and 2000: no kind loses more than 2 |
| W6 | Gain (the reason to ship) | probe P under 313: positive rows net >= +20 of 126 AND at least 12 of the 21 cells gain >= 1; negative rows net >= -2 of 105. Held-out: cycle rule 3 (+6 under every ensemble) must also pass, reported as in-sample |
| W7 | Gates on the candidate before `--apply` | harness all OK (>= 1909 tests); `hudhud_baseline.sh --no-seeds` equals the cycle's 313 figures; sweep: every changed reading read; dialogue every turn right (246/246 today), wrong money 0 |
| W8 | Provenance | every row `label=` as O1 decides; ledger check passes with owner-dev (O3); Test A pack clean (O4) |

Cells that gain nothing on P stay OPEN in the class bank with the reason; a NO-SHIP on W6 or on the cycle's rule 3 is a valid result, not a failure.
At most 3 cycles; between cycles change the DATA only, never a threshold.

Per-kind check (W5; prints kind names and counts only):

    D=build/tw/cycle1
    for e in 313 1000 2000; do
      k() { awk -F'\t' '$1=="heldout"{r[$3]+=$5} END{for(x in r) print x"\t"r[x]}' "$1" | sort; }
      join -t$'\t' <(k $D/rows-base-$e.tsv) <(k $D/rows-candidate-$e.tsv) | awk -F'\t' -v e=$e '$3-$2<0{print "ens "e" kind "$1": "$2" -> "$3}'
    done
    # per language: the same with $2 in place of $3; per cell: with $2"/"$3

## Window 2 rules (set before any data, D15-14)

Written 15 Dec 2026 on branch `tw2-scoring` (from `kmp-desktop-16` at `363bdb59`) BEFORE any window 2 data exists. No training data was written and
no cycle with additions was run for it. No review sentence is printed here: rows are named by file:line and readings only.

**How the review sets were scored (window 1), checked in the code.** `review_d.tsv` / `review_o.tsv` have ONE reading column. On an OK row
(1047 / 1074) it is the reading the reviewer judged right, i.e. the gold; a MISS row (68 / 93) has no gold and is never scored.
`HudhudBaseline.pass` counts an OK row right when the reading shown equals that column, and the cycle compares candidate-E with base-E row by
row (rule 4: -12). Every OK row's gold is the shipped reading today (1047/1047, 1074/1074), so "same as shipped" and "against gold" are the same
number for every model: `scripts/hudhud_review_gold.py score` gives identical figures on all six rows files of window 1's cycle. Scoring
against gold changes nothing by itself; what W4 lacked is an allowance for the reshuffle.

**Measured noise of today's own bank** (`scripts/experiments/hudhud_review_noise.sh`: bank.tsv `3c297443...` unchanged, learnt again by the
shipped recipe, 15 seeds, prune 200, under 20 other ensembles 1000..20000; rows in `build/review-noise/`, git-ignored; review files sha256
`4e3ab5fc...` / `a6ce6409...`). Gold-scored rows lost against the shipped sense (none can be gained: every OK row is right there):

| Set | Lost per re-learning (count of ensembles) | Mean | Max | Lost rows that became a money reading | Wrong side |
|---|---|---|---|---|---|
| review_d | 1 (7), 2 (8), 3 (2), 4 (2), 5 (1) | 2.10 | 5 | 6 of 20 ensembles; rows 8 (x3), 433 (x2), 478 (x2), 885 (x1) | 0 |
| review_o | 0 (1), 1 (2), 2 (4), 3 (4), 4 (7), 5 (2) | 3.00 | 5 | 7 of 20 ensembles; rows 39 (x6), 151 (x2) | 0 |

Single seeds 313..327 (unpruned, one shuffle each), NOT used for the bound: review_d lost 5..15 (mean 9.7), review_o 8..17 (mean 11.5), a
money-reading loss in 15 of 15, wrong side 0. The shipped model and every candidate are 15-seed ensembles, so a single seed measures a much
noisier model than the one that ships. Ensemble 313 learnt again equals sense.bin byte for byte (the base is today's bank learnt the shipped way).

Two facts follow. (1) W4's "at most 2 lost" is below the median churn of review_o (3) and is passed by only 15 of 20 re-learnings of the
UNCHANGED bank for review_d and 7 of 20 for review_o. (2) W4's "any lost row that becomes a money reading = NO-SHIP" is ALSO inside the noise:
the unchanged bank turns a review row into a money reading in 6 (review_d) and 7 (review_o) of 20 re-learnings, always on the same 6 rows. One of
them is review_d:433 (SALES_TODAY -> Period:PROFIT), which window 1 put down to the HC-08 data: today's bank does it alone under 2 ensembles,
so its cause in window 1 was data AND churn, not data alone. A wrong money side never appeared (0 of 40 set x ensemble readings).

**The window 2 review rule (replaces W4's review part; W4's owner part is unchanged).** Under EVERY ensemble the cycle measures (313 against the
shipped sense; 1000 and 2000 against the base bank learnt the same way), for each review set:
1. the candidate's gold-scored count >= its base's minus the noise bound: `review_d` bound **5**, `review_o` bound **5** (the largest loss
   any of the 20 re-learnings of today's unchanged bank showed; a pure reshuffle passes about 20 times in 21). Under 313 that is review_d >= 1042,
   review_o >= 1069. The same bound holds under 1000/2000: two re-learnings differ by at most 4 (review_d) and 5 (review_o) in the same runs;
2. hard zero: no lost row reads a wrong money side (never seen in churn);
3. hard zero: no lost row becomes a money reading, EXCEPT the 6 churn rows (`CHURN_MONEY_W2`: review_d 8, 433, 478, 885; review_o 39, 151),
   which count inside the bound and are listed in `verdict.md` for the Opus reading at step 8;
4. every lost row is still read and judged at step 8 (W4's reading duty stands), and a review file that is not the measured one
   (`REVIEW_SHA_W2`) makes the rule "not judged" (no SHIP) until the noise is measured again.
Window 1's candidate replayed under this rule (its own rows files): review_d -4/-4/-2, review_o -4/-4/+1 under 313/1000/2000, all its
money-reading losses on the churn list: the review part PASSES; it still fails W1 (gain, junit), W2 (BC-1150) and W8.

**Where it is enforced.** `scripts/hudhud_cycle.sh ... --review-rule w2` (passed to `hudhud_cycle.py verdict`) applies points 1-4 in place of
rule 4's -12 on the review sets; every other cycle rule is unchanged. The default stays `w1` (today's -12), so window 1 and older runs read as
before; **every window 2 run gives `--review-rule w2` explicitly**, and `cycle-manifest.tsv` records which rule ran. Both rules print the
gold-scored table in `verdict.md`. The numbers live in `scripts/hudhud_review_gold.py` (`NOISE_W2`, `CHURN_MONEY_W2`, `REVIEW_SHA_W2`);
`scripts/test_hudhud_review_gold.py` holds them equal to this part and refuses a moved review file. Thresholds may not change between cycles
(part 6): a new measure is a new window, decided before its data.

**Not changed here, for the owner's decision:** W4's owner thresholds (owner_set >= 160, owner_1000 >= 816) have the same weakness. The same 20
re-learnings of the unchanged bank read owner_set 156..161 (below 160 in 14 of 20) and owner_1000 816..823 (below 817 in 3 of 20)
against the shipped 160 / 817 (owner_1000 is 817 at `363bdb59`, not part 2's 816). A gold-scored owner rule with its own measured bound
is the same work for those two lists.

## Window 3 rules (D15-16)

Written 15 Dec 2026 on branch `tw3-tooling` (from `kmp-desktop-16` at `f629d4de`) BEFORE any window 3 data is run: scripts and docs only, no engine code,
no `sense.bin`, no `bank.tsv`. No owner, held-out or review sentence is printed here: rows are named by file:line and readings only. Window 2's candidate
(additions-w2.tsv) is re-run UNCHANGED in window 3; only the rule it is judged by is new (plan part 6: a new measure is a new window).

**What BC-1261 fixed first (the verdict, `--review-rule w2`).** Under w2 the verdict now also judges the owner lists and the held-out rows from the cycle's
rows files, every failing item listed (it said one reason on window 2's cycle 1, where the owner half of D15-15 and W4's money-reading rule were
never applied): `owner_set` base minus 4 and `owner_1000` base minus 1 under every ensemble (D15-15's numbers; rule 4's flat -12 is no longer applied to
the owner lists), and a lost owner or held-out row that becomes a money reading or a wrong side is a hard zero (D15-15 names no owner or held-out churn row,
so under w2 the list is empty). A held-out reading is a bank LABEL, so `MONEY_LABELS` (to_get, to_give, not_paid, who_owes_most, who_owes_least, sales_today,
sales_period, profit, collected, drawer, cashbook_today, party_balance, party_last_payment, party_limit, party_promise, party_when_pays, entry_gave,
entry_got, goods_price) mirrors the review sets' `MONEY_EXACT`. Window 2's cycle 1 replayed under the fixed w2: 22 reasons (the count owner_1000 822 -> 819 under 1000, and 21 lost owner
or held-out rows that became money readings: 7 under 313, 9 under 1000, 5 under 2000, each named by file:line), against the one reason it gave then.

**How owner-list noise was measured (as the review noise was).** `scripts/experiments/hudhud_review_noise.sh --seeds ""` on `f629d4de`: bank.tsv
`3c297443...` (13,374 lines) unchanged, learnt again by the shipped recipe (15 seeds, prune 200) under the 20 other ensembles 1000..20000, every set read with
the cycle's own reader (`HudhudBaseline.pass`); ensemble 313 learnt again equals sense.bin byte for byte. The rows files (`build/review-noise/rows/`,
git-ignored) hold all five sets; `python3 -I scripts/hudhud_review_gold.py pairs --rows build/review-noise/rows` prints every number below. The 21 models
(the shipped 313 and the 20) are read as PAIRS: the cycle compares a candidate with its base learnt under the same ensemble, two re-learnings of different
banks, so what a bound must allow is the difference of two re-learnings, not only the loss against the shipped sense. The review-set figures reproduce
window 2's exactly (review_d lost mean 2.10 max 5, review_o 3.00 max 5, same churn rows), which checks the run.

| Set | Shipped (313) | The 20 re-learnings (min..max, mean) | Sd of a pair's difference (420 ordered pairs) | Pairs failing -1 / -3 / -5 | Worst loss against shipped (bound under 313) | Worst loss between two (bound under 1000 / 2000) |
|---|---|---|---|---|---|---|
| `owner_set` | 160 | 156..161, 158.55 | 2.30 | 26 % / 7 % / 0 % | **4** | **5** |
| `owner_1000` | 817 | 816..823, 819.30 | 2.92 | 32 % / 12 % / 3 % | **1** | **7** |
| `heldout` (strict) | 1118 | 1113..1119, 1115.70 | 2.31 | 27 % / 6 % / 1 % | **5** | **6** |
| `review_d` | 1047 | 1042..1046, 1044.90 | 1.73 | 18 % / 2 % / 0 % | **5** | **5** |
| `review_o` | 1074 | 1069..1074, 1071.00 | 2.11 | 25 % / 5 % / 0 % | **5** | **5** |

Reading the table: under 313 the bound is the largest loss any of the 20 re-learnings showed against the shipped sense (the review rule's own derivation;
owner_set 4 and owner_1000 1 are D15-15's numbers, confirmed). Under 1000 / 2000 the bound is the largest loss between any two of the 21 (210 unordered pairs,
the range): owner_1000 differs by up to 7 between two re-learnings, so D15-15's "base minus 1" under 1000 / 2000 was inside the noise (32 % of pairs fail -1,
the checkpoint's 31 % of base pairs, here over 21 models). Not one of the 210 pairs fails its bound, by construction; a new pair of pure reshuffles exceeds the
range rarely, but not never (the 1 % tail: owner_set -5, owner_1000 -6, heldout -5, review -4/-4). The shipped sense sits at the low end of owner_1000
(817, second lowest of 21) and above the mean of owner_set and heldout (and is right on every review row by construction), so a candidate under 313 is compared
with a model that is not typical; the pair bound under
1000 / 2000 is the fair comparison, which is why it is wide. No re-learning read a wrong side in any set (0 of 420 ordered pairs, five sets).

**Rows that became a money reading when the unchanged bank was learnt again (the churn lists).** A row right in one model and wrong in another with a
money reading (`MONEY_EXACT` / `MONEY_LABELS`). Against the shipped sense ("313", of 20 re-learnings) and between any two ("pair", of 420 ordered pairs):

- `owner_set` churn 313: 28, 29, 35, 180; pair: 28, 29, 35, 102, 136, 180.
- `owner_1000` churn 313: 120, 133, 228, 437, 464, 616; pair: 62, 76, 120, 130, 133, 166, 228, 262, 437, 464, 616, 736.
- `heldout` churn 313: 46, 156, 232, 362, 559, 601, 1010, 1135; pair: 46, 156, 232, 362, 559, 601, 877, 1010, 1024, 1135.
- `review_d` churn 313: 8, 433, 478, 885; pair: 8, 433, 478, 885.
- `review_o` churn 313: 39, 151; pair: 39, 151.

How often (313: of 20 re-learnings): owner_set 28 x10, 35 x9, 180 x9, 29 x1; owner_1000 437 x17, 616 x11, 464 x9, 228 x7, 120 x4, 133 x2; heldout 1010 x7, 1135 x6,
559 x5, 46 x3, 156 / 232 / 362 / 601 x1; review as window 2 (8 x3, 433 x2, 478 x2, 885 x1; 39 x6, 151 x2). 19 of the 20 re-learnings turn at least one
owner_1000 row into a money reading (437 in 17 of 20; the checkpoint saw it in each of the 10 it looked at); owner_set 14 of 20, heldout 15, review_d 6, review_o 7. The counts live in `CHURN_COUNT_W3`; `verdict.md` prints, for each lost
money row, under how many of the measured ensembles the candidate lost it and how often the unchanged bank did, because a churn row the candidate loses under
(nearly) EVERY ensemble while the unchanged bank loses it in a fifth of them is the data's, not the shuffle's (window 2: heldout 1135 lost in 11 of 11 candidate
ensembles by CHECKPOINT W2-3, while the unchanged bank turns it into a money reading in 6 of 20 re-learnings).

**The paired mean over ten ensembles.** The cycle's three ensembles cannot show a small consistent cost (window 2's candidate: owner_1000 candidate minus base
-3, +3, -2, -4, 0, -2, -2, -1, -1, 0 over 1000..10000, mean -1.2: seven lower, two equal, one higher). Under w3 the cycle measures the candidate and its base
under the ten ensembles 1000..10000 and `verdict.md` reports each ensemble's difference and their mean per set. Noise of that mean: 20000 random matchings of the
20 re-learnings into ten (base, candidate) pairs (seed 20261215), the mean of the ten differences each time; sd of the mean 0.73 / 0.92 / 0.71 / 0.52 / 0.62
(owner_set, owner_1000, heldout, review_d, review_o). The band is the 2.5th percentile (97.5 % of pure reshuffles stay above it):

- `owner_set` band **1.5** (sd of the mean 0.73; 1st percentile -1.7)
- `owner_1000` band **1.8** (sd 0.92; 1st percentile -2.0)
- `heldout` band **1.4** (sd 0.71; 1st percentile -1.6)
- `review_d` band **1.0** (sd 0.52; 1st percentile -1.2)
- `review_o` band **1.2** (sd 0.62; 1st percentile -1.4)

A mean below minus the band is printed "OUTSIDE the noise" and is read at step 8; inside it, "inside the noise". It is a REPORT, not a refusal (D15-16 asks for
it to be reported): window 2's owner_1000 mean -1.2 is inside its band 1.8 (a loss of 1.2 rows is not separable from a reshuffle with ten pairs), so the mean
sees a consistent cost of about 2 rows or more, not less. Whether an OUTSIDE reading should refuse by itself is the owner's decision (section "For the owner").

**The window 3 rule (replaces W4's owner part and the window 2 rule's numbers).** Judged under the three ensembles the cycle always measures, 313 against the
shipped sense and 1000 / 2000 against the base bank learnt the same way (the other seven ensembles of the ten feed the paired mean and the lost-row counts only,
so seven more chances for a churn row to refuse a window are not added):
1. every set's count (right rows; review sets gold-scored) >= its base minus its bound: `owner_set`, `owner_1000`, `heldout`, `review_d`, `review_o` as the table
   (the held-out bound replaces rule 4's -6, which is the pair bound for 1000 / 2000 and one looser than the 313 bound);
2. hard zero: no lost row of any of the five sets reads a wrong money side;
3. hard zero: no lost row of any set becomes a money reading, EXCEPT its churn rows (the "313" list under 313, the "pair" list under 1000 / 2000): they count inside
   the bound and are listed in `verdict.md` with their counts for the Opus reading at step 8;
4. every lost row is still read and judged at step 8 (W4's duty stands); an owner, held-out or review file that is not the measured one (`SHA_W3`) makes the rule "not
   judged" (no SHIP) until the noise is measured again; a cycle that did not measure the ten ensembles 1000..10000 is "not judged" and the reason says
   `--others 1000,2000,...,10000`;
5. the paired mean is reported with its band (not a refusal).
Every other cycle rule (gain, hard zeros of rule 2, floors, junit, calibration, W2-W3, W5-W8) is unchanged. Window 2's candidate replayed under this rule on its three
ensembles: one reason, `heldout.tsv:416` (app_about -> profit) under 313, a row that no re-learning of the unchanged bank turned into a money reading (1 of 11 candidate
ensembles); its owner_1000 -3 under 1000 and its other money-reading losses (all on the churn lists, heldout 1135 included) pass; the mean cannot be judged on three ensembles.

**Where it is enforced.** `scripts/hudhud_cycle.sh ... --review-rule w3` (passed to `hudhud_cycle.py verdict`); under w3 `--others` defaults to `1000,2000,...,10000`
(five times the ensembles of the default: allow a long run, 2 cores; one re-learning and reading took 1.5 to 5 minutes here). w1 and w2 stay selectable (w2 now includes the owner half, BC-1261);
`cycle-manifest.tsv` records the rule. The numbers live in `scripts/hudhud_review_gold.py` (`NOISE_W3`, `CHURN_COUNT_W3` / `CHURN_MONEY_W3`, `SHA_W3`, `MEAN_BAND_W3`) and
`scripts/test_hudhud_review_gold.py` holds them equal to this part. Thresholds may not change between cycles (part 6).

**For the owner (not decided here).** (1) Pair bounds from the range are wide for owner_1000 (7): the 1 % tail would be 6. A tighter pair bound refuses about one
pure reshuffle in a hundred more at each step down. (2) Whether a paired mean OUTSIDE its band should refuse by itself. (3) The churn lists make heldout 1135 pass (6 of 20
for the unchanged bank) although window 2 lost it in 11 of 11 candidate ensembles; the lost-row counts in `verdict.md` are what lets Opus see that.

## 7. Risks the cycle does not guard (kept from the draft, updated)

- Rules and guards moved by a retrain (BC-941: 13 unrelated readings) -> W2 sweep, W4 row-by-row reading.
- Cross-language pull through shared Latin features: Indonesian rows (HC-06/07/08/10/18: 90 of the 385) share word features with Roman Urdu and English,
  the owner lists' languages -> W4 on owner lists, W5 per language.
- Cell skew (+10 rows in a 23-row cell) -> 10 not 14, negatives in the same frames, W5 per cell.
- `Hudhud.decide` thresholds are not retuned by the cycle (lesson 167); `calibration.md` is read at step 8 and any shift reported, never applied.
- The owner lists hold no target-language rows: the window cannot prove a gain to the owner's own sentences; P and later Test A do.

## 8. Step list (model per step, checkpoints)

Every step ends with a WIP commit on branch `train-window` and a line in `docs/archive/training-window-checkpoint.md` (done, next, file hashes), so a usage limit
resumes from the last checkpoint. One message to the owner at step 0 (Roman Urdu, items O1-O4); work goes on with what does not depend on the answers.

Owner items: **O1** label: proposal `label=owner`: he approves the 21 class -> kind statements of part 5 in one list (Roman Urdu gloss each); his yes sets
the label, the sentences stay input examples (D25). **O2** his yes to bring the G0 tag into the training checkout (push `hudhud-g0-30nov2026` from where
it was made, or the integrator re-creates it as an annotated tag on `a1b1065`); blocks step 6 only. **O3** his yes that the cycle reads the owner-dev
folder through `--sealed` (file:line only); blocks steps 5-6. **O4** he runs the Test A leak pack on his laptop; blocks `--apply` only.

| # | Step | Model | Output / checkpoint |
|---|---|---|---|
| 0 | Worktree, `g0-check`, self-test, hashes, baseline, seed-side, dialogue and sweep base outputs; the owner message | Sonnet (runs); Opus writes the owner message | `build/tw/*-base.*`; CHECKPOINT 0 |
| 1 | Probe P written from part 5 only (separate agent), `gate --leak-only` clean, committed with SHA-256; runner `scripts/experiments/class_bank/probe_rows.sh` (below); base probe figures | Sonnet | `probe.tsv`, `build/tw/probe-base.txt`; CHECKPOINT 1 |
| 2 | Additions per class, `build/tw/additions-HC-xx.tsv`, order: HC-06, HC-14, the 2-cell classes, the 1-cell ones, then the halves; finished classes wound up at once | Sonnet | files; CHECKPOINT 2 |
| 3 | Leak checks per file: measured sets, probe (`--sealed /tmp/tw-probe`); rewrite refused rows in new frames | Sonnet | `gate-leak-only.txt` clean per file; CHECKPOINT 3 |
| 4 | Data review: labels, frames, decisive-word share, negatives beside positives, counts per cell, REPORT lines, wording of ar/fa/sd/bn/id (not native-verified, said so) | Opus | review note, fixes; CHECKPOINT 4 |
| 5 | Merge to `build/tw/additions.tsv` with `label=` per O1; leak check and ledger check with owner-dev (after O3, run by the integrator) | Sonnet | clean; CHECKPOINT 5 |
| 6 | Cycle 1 without `--apply` (after O2): `scripts/hudhud_cycle.sh --additions build/tw/additions.tsv --sealed /home/claude/work/owner-dev --out build/tw/cycle1` | Sonnet runs | `verdict.md`, `compare/`; CHECKPOINT 6 |
| 7 | Candidate worktree (`git worktree add --detach /tmp/wt-cand HEAD`; copy `cycle1/sense-candidate.bin` to `app/src/main/assets/hudhud/sense.bin` and `cycle1/res/hudhud/bank.tsv` to `shared/src/jvmSharedTest/resources/hudhud/bank.tsv`; never commit there): W3 seed-side, W5 awk, probe, harness, baseline, sweep, dialogue | Sonnet runs | outputs only; CHECKPOINT 7 |
| 8 | Decision W1-W8: every lost row, every changed sweep reading, calibration shifts; SHIP, NO-SHIP, or data change and cycle 2 (max 3) | Opus | decision note; CHECKPOINT 8 |
| 9 | After O4: same cycle command with `--apply`; W7 gates again on the repository; floors in tests set to the new figures; class bank and register (HC statuses, HC-21, BC rows); commit, no push without his yes | Sonnet runs, Opus signs | CHECKPOINT 9 |

Probe runner (step 1; measurement only, outside engine code): `HudhudProbeRows.kt` calls `HudhudBaseline.pass(false, false) { set, key, shown, right ->
if (set == "heldout") println("$key\t${if (right) 1 else 0}\t$shown") }` after `HudhudSense.use(HudhudModelTest.shippedModel()!!)`; compiled with
`hudhud_baseline.sh`'s compile line (plus this file) and run from `<tree>/shared` with the probe FIRST on the class path:
`java -cp /tmp/tw-probe-cp:<classes>:<tree>/shared/src/jvmSharedTest/resources:<runtime>` where `/tmp/tw-probe-cp/hudhud/heldout.tsv` is P. The held-out
pass then reads P (checked 15 Dec with a 3-row invented file: `heldout 3/3`). Base = the repository tree; candidate = `/tmp/wt-cand`.

Sweep runner (step 0 and 7; checked 15 Dec on a 60-line slice, compile 1 min 47 s): compile the engine as `hudhud_baseline.sh` does with
`HudhudModelTest.kt` and `scripts/experiments/review_sweep/Probe2.kt` (no other helper), then from `<tree>/shared`:
`java -cp <classes>:<tree>/shared/src/jvmSharedTest/resources:<runtime> com.innovation313.roshankhata.data.Probe2 "Kamran,Saleem Raza,Ali,Tahir,Aslam"
../scripts/experiments/review_sweep/corpus.txt > out.txt`; the same book on both builds; `python3 scripts/experiments/review_sweep/cmp.py base.txt cand.txt`.

## 9. The first step (Sonnet, step 0)

    cd /home/claude/aliehtisham052-dotcom/roshankhata && git fetch origin
    git worktree add -b train-window /tmp/wt-tw train-plan-r
    cd /tmp/wt-tw && mkdir -p build/tw
    python3 -I scripts/hudhud_cycle.py g0-check | tee build/tw/g0.txt            # expected today: NOT SIGNED -> O2; do not make the tag; go on
    scripts/hudhud_cycle.sh --self-test 2>&1 | tail -3 | tee build/tw/selftest.txt
    scripts/hudhud_baseline.sh --hashes > build/tw/hashes-base.txt
    scripts/hudhud_baseline.sh --no-seeds > build/tw/baseline-base.md 2> build/tw/baseline-base.err
    BASELINE_WORK=$PWD/build/tw/seedside scripts/experiments/hudhud_seed_side.sh $(seq 313 327) > build/tw/seedside-base.txt 2> build/tw/seedside-base.err
    DIALOGUE_WORK=$PWD/build/tw/dialogue scripts/hudhud_dialogue_metrics.sh > build/tw/dialogue-base.md 2> build/tw/dialogue-base.err

Expected (part 2): held-out 1118, owner_set 160, owner_1000 816, review_d 1047, review_o 1074, wrong 0; seed-side 7 hits on 3 rows; dialogue 246/246, 0.
Then the sweep base output (section 8 runner) into `build/tw/sweep-base.txt`, write `docs/archive/training-window-checkpoint.md` (CHECKPOINT 0 with the
figures and `hashes-base.txt`'s SHA-256), WIP commit. Any figure that differs from part 2 stops the step and is reported before step 1.
