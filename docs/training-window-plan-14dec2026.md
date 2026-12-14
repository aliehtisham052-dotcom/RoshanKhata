# Training window plan (Marhala 7) - 14 Dec 2026

Read-only study; nothing here changes code, data or the sealed sets. Sources: `docs/hudhud-training-cycle.md`, the headers of
`scripts/hudhud_cycle.sh`, `hudhud_cycle.py`, `hudhud_learners.sh`, `docs/engine-map.md`, `docs/seed-instability-14dec2026.md`,
`docs/decisions-13dec2026.md`, the class bank (`/tmp/wt-ho/scripts/experiments/class_bank/`, 20 rows HC-01..HC-20, README of 14 Dec 2026),
and counts made with scripts on the repository at `1b8fc98` (branch `kmp-desktop-16`).
"Not measured" is said where it is so. No held-out, owner, review or sealed sentence is printed or copied here; every example
sentence below is invented by this study, with invented names only (`{NAME}` slots).

## 1. Ek training cycle aaj kaise chalta hai

One command: `scripts/hudhud_cycle.sh --additions FILE [--sealed DIR] [--reserve DIR] [--generative DIR] [--next-key] [--others 1000,2000] [--no-calibrate] [--allow-word W] [--out DIR] [--apply]`.

**Inputs**
- The bank: `shared/src/jvmSharedTest/resources/hudhud/bank.tsv` (`label<TAB>sentence`, 13,374 rows), built by `scripts/gen_hudhud_bank.py`
  (recipe 2, the default) from the first-round files `shared/hudhud/<lang>.tsv` plus the second round `shared/hudhud/more/<lang>.tsv`
  (nine files, 975 lines each, 980 for fa; they go into the bank whole). The held-out set `.../hudhud/heldout.tsv` (1,170 rows, `lang<TAB>label<TAB>sentence`,
  18 per kind, 130 per language) is every fifth sentence of the first round, kept back, byte for byte.
- The additions file (one sentence a line, `#` lines skipped): `language<TAB>meaning<TAB>sentence<TAB>source<TAB>class`.
  Languages: en ur ur-Latn hi bn ar fa sd id (`in` is read as `id`). `meaning` is a label of the meaning table. Sentence in small
  letters, names and goods only as `{NAME}` and `{ITEM}`, no capital word (not in the allow list). `source` is one of
  `claude-input`, `checklog-class`, `synthetic`, `pair`; a class is required for the first, second and last.
- D25 consequence for this window: every source above counts as Claude-input (fail-safe, `VERIFIED_NON_CLAUDE_SOURCES` is empty). Each row's
  `class` must carry `label=rule|human|owner|annotation` (`label=claude` is refused), and the run is refused unless the ledger check
  passes against the sealed, reserve and generative folders given. Which `label=` value is true for new class sentences is a
  DECISION for the owner (proposal: `label=annotation`, the kind being the held-out gold's own kind); not decided here.
- `--sealed DIR` / `--reserve DIR`: folders OUTSIDE the repository (Test A, reserve R). The gate and the ledger check refuse an exact or
  near (3-gram Jaccard >= 0.80) copy and say only file and line, never the sentence. At least one is needed; with neither the run
  prints "NOT CHECKED" and stops (exit 2) unless `--allow-no-protected` is given, which says plainly the firewall was not checked.
  `--generative DIR` alone does not count.

**Steps** (the plan's ten; ~40 min on 2 cores end to end)
1. Gate (`hudhud_cycle.py gate`, steps 3-4): columns, language, meaning, source, class; script letters; phone-shaped numbers; capital/name words
   and the test books' names; a sentence already in the bank (or there with another meaning); duplicates inside the file; leakage against
   held-out, owner_set, owner_1000, review_d, review_o (and sealed/reserve): exact key, 3-gram Jaccard >= 0.80, and (same meaning only) word Jaccard >= 0.80 /
   edit similarity >= 0.85. Then the candidate tree and bank in `DIR/src`, `DIR/res/hudhud/`; `hudhud_sets.py`'s whole gate on it.
2. Learn (`HudhudCycle.kt`): `HudhudSense.trainShipped` (seeds 313..327, 15-seed averaged perceptron, prune 200) on the candidate; base and
   candidate bank both again under ensembles 1000.. and 2000.. (shuffle noise, lesson 163).
3. Measure (`HudhudBaseline.pass`): every labelled set with each of six senses; `figures.tsv`, `rows-*.tsv`, `compare/<ens>-lost.tsv`/`-gained.tsv`.
4. Guards: `junit.txt` = `HudhudModelTest`, `HudhudSeedSafeTest`, `HudhudSeedSafeMoneyTest` on the candidate. Calibration (`calibration.md`) = a REPORT only.
5. Verdict (`verdict.md`): SHIP or NO-SHIP with every reason; exit 0 / 1 (refused) / 2 usage / 3 a step failed.

**The SHIP rule** (all must hold): (1) gate passed and the bank really differs; (2) hard zeros (wrong money side, amount, person, product) = 0 on every
set under all three ensembles; (3) gain above noise under EVERY ensemble: owner lists together +12, or held-out strict +6; (4) no loss past noise:
held-out -6, each owner list -12, each review set -12 (each lost row listed); (5) the floors held by `HudhudOwnerSetTest` / `HudhudSenseTest`
under the shipped ensemble; (6) seed-safe guards and the model test pass; (7) thresholds derived again (no `--no-calibrate`; that mode can never SHIP).

**`--apply`** (only after SHIP, and only if the repository bank and the additions file are the ones measured): appends the rows to
`shared/hudhud/more/<lang>.tsv`, provenance to `docs/hudhud-bank-additions.tsv` (today 1 data row), rewrites `bank.tsv` (compared with the measured one),
writes `app/src/main/assets/hudhud/sense.bin` via `HudhudModelTest.main` (434,933 bytes today; compared byte for byte with `DIR/sense-candidate.bin`),
rewrites the overlap list `scripts/hudhud_sets_overlap.tsv` (it only shrinks), regenerates `docs/hudhud-data-manifest.tsv`, runs the checks and fills `DIR/model-card.md`.
By hand afterwards: harness, floors from `verdict.md`, row-by-row decision on `compare/313-lost.tsv`, the card's `[[MEASURED]]` fields, the commit.
Everything before `--apply` writes only `DIR` (default `build/hudhud-cycle`, git-ignored; `DIR` must be under `build/`).

**Where the learnt sense is used** (`docs/engine-map.md`, `understandRead`): `byRules` -> `sideShaped` -> `HudhudSense.rank` -> `decide`
(rules keep firm ground; the sense speaks otherwise, wrapped as `Ask.Guessed`; `SENSE_FIRM_TURN = 0.99` in `Hudhud.kt:5259`) -> post-passes
`byWay`, `withCover`, `withCheque`, `withDate`, `limitSpan`, `partOfDay`, `goodsShape`. So a retrain moves only the "sense" step, but through `decide` it can
override a rule reading wherever the rule is not on firm ground (this is how the guards below get moved).

## 2. Facts table

Counted by script on 14 Dec 2026 (bank.tsv, heldout.tsv, class bank; the harness itself was NOT re-run for this study).

| Fact | Value |
|---|---|
| Bank rows / kinds | 13,374 rows, 65 kinds (labels) |
| Bank rows per kind | min 198 (hello, salaam, address), median 207, max 212 (activity) |
| Bank rows per kind by script (typical kind) | Latin 69 (en, ur-Latn, id ~23 each), Arabic script 92 (ur, ar, fa, sd ~23 each), Devanagari 23 (hi), Bengali 23 (bn) |
| Held-out | 1,170 rows = 65 kinds x 18, 130 per language |
| Held-out now (class bank README, after BC-1101..1112) | 1,119 right, 51 not right, in 20 classes HC-01..HC-20 (routes below) |
| Floors in the task brief | 1076 / 160 / 816 / 1047 / 1074 (held-out, owner_set, owner_1000, review_d, review_o), wrong = 0. NOT reconciled with 1,119: floors are the gate's minimum, 1,119 is the class bank's own count; re-measure both at step 0 of the window |
| Seeds | shipped ensemble 313..327 (15 seeds); the cycle adds 1000.. and 2000.. |
| Sets the cycle measures | held-out, owner_set (200), owner_1000 (1,000), review_d, review_o; NOT the review sweep corpus, NOT dialogue scenarios |
| Additions ledger | `docs/hudhud-bank-additions.tsv`: 1 data row; so no past retrain has used the cycle at scale |

Held-out misses by fix route (class bank, rows, total 51): data for retrain, pure = 19 rows in 11 classes (HC-03, 05, 06, 07, 08, 09, 10, 14, 16, 17, 18);
Kotlin contract = 23 rows (HC-01 16, HC-04 3, HC-13 2, HC-20 2); existing guard = 9 rows (HC-02 3, HC-11 2, HC-12 2, HC-15 1, HC-19 1; HC-15 is correct behaviour).
HC-11 and HC-13 also name a data half (Farsi "date running out", Sindhi "what work was done in the app"); their rows are counted once, under the route named first.

Weakest kinds on held-out, from the class bank counts ONLY (a kind is "weak" by its missed rows out of its 18 held-out rows):

| Kind | Missed rows | Of 18 | Main class |
|---|---|---|---|
| help_howto | 16 | 89% | HC-01 (Kotlin contract: 3 stub help pages in the harness; not a data fault) |
| today_summary / date_time / book_summary (read-as, group) | 3 | - | HC-14 |
| party_limit | 4 | 22% | HC-02 (guard, 3) + HC-03 (data, 1) |
| bills_today | 4 | 22% | HC-04 (3) + HC-05 (1) |
| collected | 3 | 17% | HC-06 |
| cashbook_today, profit, tickets_today, deliveries, expiring, returns_today / cheques_status, activity, thanks / hello | 2 each | 11% | HC-07, 08, 09, 10, 11, 12, 13, 20 |
| not_paid, owner_name, party_when_pays, privacy, who_owes_most | 1 each | 6% | HC-15, 16, 17, 18, 19 |

The other ~40 kinds have no miss in the class bank. A caution: the misses cluster by LANGUAGE more than by kind: ar, fa, id and sd are named in
almost every data class below (Arabic-script is 92 of 207 rows of a typical kind in the bank, but only ~23 per language). Per-language miss counts are
NOT measured here (the class bank has no per-row language column; the held-out harness output has, and reading it is the first job of step 1).

## 3. Classes whose route is "data for retrain"

Sizing rule (my proposal, not a measured optimum): a pattern needs about 14 positive sentences per target kind per affected language (the bank holds ~23
per kind per language, so this is +60% in that cell: the biggest single risk of the window, see part 4), and about 6 hard negatives per
neighbouring kind per affected language, so that the nearby right reading keeps its place. Languages are those the class bank names (from its fix-route
text and invented example); other languages of a class: not measured. Hard negatives are bank rows too (label = the neighbour kind), written in the same
frame with the one decisive word changed (the `hudhud_pairs.py` idea: one word changed, own label); a partner where no label exists goes to a RULES file, not the bank (lesson 166).
The gate refuses a near copy of any held-out/owner/review row, so a new sentence must differ in frame from the missed one (the point: it must generalise).

| Class | Kind to teach | Language(s) | Positives | Hard negatives (neighbour kinds) | Total |
|---|---|---|---|---|---|
| HC-06 | collected | ar, fa, id | 3 x 14 = 42 | count_customers, to_get, sales_today: 3 x 3 x 6 = 54 | 96 |
| HC-14 | date_time, today_summary, book_summary | ar (Egyptian / dialect) | 3 x 14 = 42 | activity, sales_today: 2 x 6 = 12 | 54 |
| HC-07 | cashbook_today | fa, id | 2 x 14 = 28 | sales_today, sales_period: 2 x 2 x 6 = 24 | 52 |
| HC-08 | profit | id, sd | 28 | collected, sales_period: 24 | 52 |
| HC-09 | tickets_today | ar, fa | 28 | sales_period, sales_today: 24 | 52 |
| HC-10 | deliveries | ar (Gulf), id | 28 | returns_today, today_summary: 24 | 52 |
| HC-03 | party_limit | sd | 14 | party_balance: 6 | 20 |
| HC-05 | bills_today | ar | 14 | invoices_today: 6 | 20 |
| HC-16 | owner_name | fa | 14 | who_are_you: 6 | 20 |
| HC-17 | party_when_pays | ar | 14 | party_last_payment: 6 | 20 |
| HC-18 | privacy | id | 14 | shop_info: 6 | 20 |
| **Pure data subtotal** | | | **256** | **202** | **458** |
| HC-11 (Farsi half) | expiring | fa | 14 | low_stock: 6 | 20 |
| HC-13 (Sindhi half) | activity | sd | 14 | collected: 6 | 20 |
| **With the two partial** | | | **284** | **214** | **498** |

Not in the count: HC-04 (`bills_today`, supplier-bill SUM; needs the contract decision first: is a sum of today's supplier bills Status BILLS; then about
20 more rows), HC-15 (only if the owner rules "whose payment is late" receivable), HC-01/02/12/19/20 and the rest of HC-11/13 (contract or guard work in Kotlin, not data).
HC-06 also says "+ lexicon": which lexicon file and rows are NOT decided here (candidates in `docs/`: `hudhud-glossary.tsv`, `hudhud-k2-lexicon.tsv`); a lexicon change is
a rule-side change and goes through its own test, not through this cycle.

Patterns, with two invented sentences each (invented names; Roman letters used for readability; the additions file must hold each sentence in the language's own script as the bank does):

- HC-06 collected (money received said as "customers settled / we received / penagihan"): the verb of settling or receiving, plus a span (today, this week, this month),
  with no customer-count word and no "to-get" word. ar: `كم استلمنا من الزبائن اليوم`, `كم دفع لنا الزبائن في الشهر الماضي`. fa: `امروز از مشتری‌ها چقدر گرفتیم`, `این هفته چقدر وصول شد`. id: `berapa uang yang sudah diterima dari pelanggan minggu ini`, `total penagihan hari ini berapa`.
  Negatives: count (`كم عدد العملاء الذين دفعوا`, `how many customers paid` frame -> count_customers); to_get (`كم بقي علينا نستلم`); sales (`كم بعنا اليوم`).
- HC-14 date / today / book neighbours (ar, dialect): three nearby frames. date_time: `النهارده كام في الشهر`, `التاريخ كام دلوقتي`. today_summary: `ايه الاخبار النهارده في المحل`, `لخصلي يومنا`.
  book_summary: `لخصلي الدفتر كله`, `ايه حال الدفتر بالكامل`. Negatives: activity (`مين دخل حاجة النهارده`), sales_today (`بعنا بكام النهارده`).
- HC-07 cashbook_today (expense nouns absent from the bank: fa `مخارج`/`هزینه‌ها`, id `biaya`/`pengeluaran`): `هزینه‌های امروز مغازه چقدر شد`, `خرج این هفته چقدر بود`;
  id: `pengeluaran toko hari ini berapa`, `biaya bulan ini sudah berapa`. Negatives: the same frame with a sales noun (`فروش امروز چقدر شد`, `penjualan hari ini berapa`).
- HC-08 profit (suffix or "earned" form): id: `laba toko minggu ini berapa`, `keuntungannya bulan kemarin berapa`; sd: `هن هفتي ڪيترو فائدو ٿيو`, `اڄ جي ڪمائي ڪيتري آهي`.
  Negatives: collected (`minggu ini yang masuk dari pelanggan berapa`), sales_period (`penjualan minggu ini berapa`).
- HC-09 tickets_today (a COUNT of sale receipts over a week/month): ar: `كم فاتورة بيع طلعت هذا الأسبوع`, `عدد ايصالات البيع في الشهر`; fa: `این هفته چند رسید فروش زدیم`, `تعداد فاکتورهای فروش ماه چند تا است`.
  Negatives: amount frames of the same span (`مبيعات هذا الأسبوع كم`, `فروش این ماه چقدر است`).
- HC-10 deliveries (goods that arrived; Gulf Arabic and Indonesian passive): ar: `وش البضاعة اللي وصلت المحل امس`, `ايش جاء من الموردين اليوم`; id: `barang apa yang masuk ke toko kemarin`, `apa saja kiriman yang datang hari ini`.
  Negatives: returns_today (`barang apa yang dikembalikan hari ini`), today_summary (`ringkasan toko hari ini`).
- HC-03 party_limit (sd, how far can credit go): `{NAME} جي ادھار جي حد ڪيتري آهي`, `{NAME} کي وڌ ۾ وڌ ڪيترو مال اڌار تي ڏئجي`.
  Negatives: party_balance (`{NAME} جو حساب ڪيترو بقايا آهي`).
- HC-05 bills_today (ar, purchase invoices = supplier bills): `فواتير الموردين اليوم`, `كم فاتورة شراء وصلتنا هذا الأسبوع`. Negatives: invoices_today (`فواتير المبيعات اليوم`).
- HC-16 owner_name (fa, "what do you call me"): `منو چی صدا می‌کنی`, `اسم من رو یادته`. Negatives: who_are_you (`تو کی هستی`, `اسم تو چیه`).
- HC-17 party_when_pays (ar, "expect payment from"): `موعد سداد {NAME} المتوقع متى`, `متى ننتظر دفعة {NAME} القادمة`. Negatives: party_last_payment (`آخر مرة سدد {NAME} متى`).
- HC-18 privacy (id, "informasi" = data privacy): `apakah data pelanggan saya aman dan rahasia`, `siapa yang bisa melihat catatan saya`. Negatives: shop_info (`informasi toko saya apa saja`, `alamat dan nomor toko`).
- HC-11 Farsi half (expiring): `کدوم جنس‌ها زود تاریخ مصرفشون تموم می‌شه`, `چه کالاهایی انقضا دارند`. Negatives: low_stock (`کدوم جنس‌ها کم شده`).
- HC-13 Sindhi half (activity): `اڄ ايپ ۾ ڪهڙي انٽري ڪئي وئي`, `هن مهيني ڪهڙا حساب بدلايا ويا`. Negatives: collected (`هن مهيني ڪيترو وصول ٿيو`).

Note for step 2 reviewers: the invented sentences above are illustrations of FRAME, written by this study without a native check; fa, ar, sd and id wording is
NOT verified by a native speaker (D17: other languages wait for a native speaker's rule). Treat them as shapes to regenerate, not as rows to ship.

Expected benefit ceiling: at most 19 + 2 held-out rows of 1,170 (1.8%). The SHIP rule needs held-out strict +6 under every ensemble, or +12 on the owner's two lists; the
held-out route can reach +6 only if about a third of these rows turn right under all three ensembles. NO-SHIP on "gain inside the noise" is a plausible outcome and not a failure.

## 4. Risks: what the cycle guards, what it does not

**Guarded by the cycle** (code-checked, with the guard named)
- Leak into sealed/reserve/held-out/owner/review sets: gate exact + 3-gram + word/edit checks; ledger check D25; `--sealed`/`--reserve` mandatory or loud "NOT CHECKED".
- Quality of rows: name/capital/phone/script/duplicate/label-conflict refusals; candidate bank must contain every addition and keep held-out byte for byte.
- Shuffle noise: three 15-seed ensembles; a gain must clear +6 / +12 under each.
- Hard zeros (money side, amount, person, product) = 0 on every set under all three ensembles: a candidate with one wrong side anywhere is NO-SHIP.
- Losses: held-out -6, owner lists -12, review sets -12, with every lost row listed in `compare/`.
- A model that does not match its bank: `HudhudModelTest` holds `sense.bin` to the bank byte for byte; `--apply` compares bank and sense with the measured ones.
- Claude-written labels: D25 `label=` rule; a Claude-input row cannot be learnt without a ledger pass.

**Not guarded** (the window must cover these by hand)
- Rules and guards moved by a retrain. Lesson from BC-941 (14 Dec 2026; commits `bb6676f`, `2eda25c`): relearning `sense.bin` so that "baqaya" reads
  `c:PENDING` instead of `c:MADE` moved 13 unrelated readings, so the retrain was kept out on branch `fix-side-gaps-retrain` and the rules were fixed instead.
  The cycle's own sets did not catch this class; a diff of readings did. So the window needs the review sweep (below) as a gate the cycle does not run.
- Seed instability (`docs/seed-instability-14dec2026.md`): 11 of the 15 single seeds give a wrong side on at least one row; the shipped ensemble's 0 is an average,
  and "a retrain can re-roll it" (ensemble 2000x15 and 1000x5 give 1 wrong side on one row, 313x5 and 1000x15, 3000x15, 4000x15 give 0). So the hard-zero
  rule can NO-SHIP a candidate for a reason that existed before the additions: read `compare/` before blaming the new rows. Fixed since by rules (BC-941 `HudhudSideWordGapsTest`), re-measure.
- Cell skew: +14 rows in a cell of ~23 (language x kind) changes class priors for the whole kind in that script; across-language leakage through shared Latin
  features (Roman Urdu, English, Indonesian share word features) is NOT measured by the cycle.
- Per-kind loss: the loss gates are set-level (-6 / -12); one kind can lose a lot and stay inside them. Per-kind regression (65 kinds) is not computed by the cycle.
- Thresholds in `Hudhud.decide` (`SENSE_FIRM_TURN` .99 etc.) are not retuned by the cycle (lesson 167); a shifted sense confidence can flip a firm/not-firm decision silently. `calibration.md` only reports.
- Recipe 3 (the measured sets' 240 sentences leave the bank) is NOT applied; floors are partly memory. If recipe 3 is applied in the same window the owner floors fall by design, so do not mix the two in one cycle.
- Dialogue (multi-turn) and the 10,000-sentence review sweep: not run by the cycle. Entity tests (names/goods) only through the harness.
- Contract faults: 23 of 51 held-out misses (HC-01 above all: 16 rows) are not data-fixable. A retrain cannot move them; do not count them in any gain forecast.

**Gates to run after every candidate** (commands exist; none was re-run for this study, "not measured")
1. `scripts/shared_harness/run.sh` (all harness tests; 197 classes, 1,825 tests, all pass on 14 Dec 2026 per `docs/decisions-13dec2026.md`).
2. `scripts/hudhud_baseline.sh --no-seeds`: floors held-out >= 1076, owner_set >= 160, owner_1000 >= 816, review_d >= 1047, review_o >= 1074, and every entity "wrong" column 0. (Held-out should go UP, class bank says 1,119 today.)
3. Review sweep (`scripts/experiments/review_sweep`, ~10,000 invented sentences, base build vs candidate build, `cmp.py`): 0 new wrong DRAFTS; every changed reading read and
   either intended or sent back (a changed money draft needs a reason before any commit, BC-947).
4. Dialogue: `scripts/hudhud_dialogue_metrics.sh` (scenario file `scripts/experiments/dialogue/scenarios.tsv`) 246/246 turns right and 0 wrong-money; plus `HudhudDialogueScenarioTest`.
5. `scripts/hudhud_cycle.sh --self-test`, and `docs/hudhud-model-card-template.md` fields filled from `verdict.md`.

## 5. Step list for the window (model per step, checkpoints)

Model policy (owner's standing permission, 4 Dec 2026): Sonnet for bulk and mechanical work; Opus for review of the data and the SHIP decision; offline-chatbot
training lets Claude pick model/effort per task without asking. Every step ends with a commit of work in progress and a checkpoint line in
`docs/training-window-checkpoint.md` (what is done, what is next) so a usage limit restarts from the last checkpoint, not from the start.

| # | Step | Model | Output / checkpoint |
|---|---|---|---|
| 0 | Fetch, branch from `origin/kmp-desktop-16`; `hudhud_baseline.sh --no-seeds`; sweep and dialogue base builds; record the numbers next to the floors; reconcile 1,119 vs 1076 | Sonnet | `build/` baselines, hashes (`--hashes`); CHECKPOINT 0 |
| 1 | Read per-row language of the 20 classes from the held-out harness output (names, not sentences, in the plan); confirm the languages and add them to part 3 | Sonnet | updated table; CHECKPOINT 1 |
| 2 | Owner decisions needed before data: HC-04 contract, HC-15 ruling, `label=` source, lexicon file for HC-06. Ask in one message, keep working on the classes that do not depend on them (no waiting) | Opus (writes the one question message) | decisions file; CHECKPOINT 2 |
| 3 | Generate additions class by class with `scripts/hudhud_pairs.py` for the one-word-changed negatives and hand-written frames for positives; sentences differ in frame from held-out; names as `{NAME}` | Sonnet | `build/train/additions-<HC>.tsv` (one file per class; small, cheap to rerun) |
| 4 | Leak check per file: `hudhud_cycle.py gate --leak-only --additions F --out DIR --sealed S --reserve R`, then the ledger check; fix refused rows | Sonnet | `gate-leak-only.txt` clean for every file; CHECKPOINT 3 |
| 5 | Native-language review of ar, fa, sd, id rows (D17): list the rows that need a native reader, mark `[[NATIVE]]` | Opus review, owner or a native speaker for ar/sd/fa/id wording | reviewed files; CHECKPOINT 4 |
| 6 | Independent data review: label correctness, frame diversity, negatives really next to the positives, cell skew per (language x kind), no row that only restates a held-out frame | Opus | review note; fixes committed |
| 7 | Merge into ONE additions file (one cycle at a time; ~40 min) first WITHOUT `--apply`: `hudhud_cycle.sh --additions F --sealed S --reserve R` | Sonnet runs, Opus reads | `verdict.md`, `compare/*`; CHECKPOINT 5 |
| 8 | Read `compare/313-lost.tsv` and `-gained.tsv` row by row; read every non-held-out change; if NO-SHIP on noise, change the data (not the thresholds) and cycle again; at most 3 cycles in the window | Opus | decision per lost row; CHECKPOINT 6 |
| 9 | SHIP decision (Opus): verdict + gates 1..5 of part 4 on the candidate bank/sense BEFORE `--apply`; only then `--apply`, commit with the ledger | Opus | SHIP or NO-SHIP note; commit; CHECKPOINT 7 |
| 10 | After `--apply`: rerun part 4 gates on the repository, fill the model card, update the class bank (status FIXED-<commit>, or OPEN with the reason) and `docs/bug-classes.tsv` rows BC-1113..1132 | Sonnet (run), Opus (sign-off) | final report; CHECKPOINT 8 |

Order inside step 3: HC-06 first (largest, 3 held rows, three languages), then HC-14, then the 2-row classes, then the 1-row classes; classes that finish early are
wound up at once (owner's rule of 9 Dec). Do not mix a Kotlin contract fix and a retrain in one cycle (the harness numbers would not say which moved).

Recommendations (own, from this study): (1) decide the HC-01 harness contract (3 stub help pages) first; it is 16 of 51 rows and costs no data; (2) apply recipe 3 in a
SEPARATE cycle before or after, never together; (3) write each class's negatives at the same time as its positives, otherwise the sense learns "the new word = the new
kind" and the neighbours start to flip; (4) keep a per-kind before/after table for the 65 kinds in `verdict` review, because the cycle only has set-level loss gates.
