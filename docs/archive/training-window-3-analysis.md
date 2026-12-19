# Training window 3 - step 8 analysis (Opus) - 15 Dec 2026

Branch `tw3-analysis` from `74bee72a` (BC-1340 fixed). The run read here: `/tmp/wt-w3/build/tw3/cycle1/` (engine `67cb585c`, batch D included;
additions `scripts/experiments/class_bank/additions-w2.tsv`, 765 rows, sha256 `4904d447...`; `--review-rule w3`; candidate sense `d0a51afb...`, the
same bytes as window 2's candidate, since bank and recipe are unchanged; base 313 = the shipped `d79eab4b...`).

What this note does NOT contain: no held-out, owner_set, owner_1000, review or probe sentence, and no close paraphrase of one. Rows are named by
`file:line` and readings only. Every in-language example below is invented and was put through `hudhud_cycle.py gate --leak-only` against the
measured sets before it was written here (all "leak check clean"; five first-choice examples turned out to be, or to contain, a measured sentence and were replaced).
The examples are not training rows and must not be used as seeds. The owner-dev folder and the sealed probe folder were not opened.

Scratch tools (outside the repository, never committed; nothing they print is copied here except file:line, labels and figures), in `/tmp/a3tools/`:
lost and gained rows over all 11 ensembles; right counts of the 11 base models against the 11 candidate models; a rules-only pass (the engine with
no sense at all); the sense's top-3 and per-feature margin for each lost row; per-class ablation under ensemble 313 (13 learnings of the candidate
bank, each without one class, 15 seeds, prune 200; the full candidate bank learnt the same way equals `rows-candidate-313.tsv` row for row); 8
narrower ablations (4 word groups, 4 class halves by language); invented probes read by the rules alone, the shipped sense and the candidate sense.

## 1. The verdict in figures

NO-SHIP, two reasons: (a) `heldout.tsv:416` (hi, app_about) read as profit under ensemble 313, a money reading that no re-learning of the
unchanged bank made (hard zero); (b) calibration did not run: the patcher's gate count was stale (BC-1340, fixed in `74bee72a`; not a model fault).

| ensemble | heldout strict | owner_set | owner_1000 | review_d | review_o | wrong side / amount / person / product |
|---|---|---|---|---|---|---|
| 313 (vs shipped) | 1118 -> 1126 (+8) | 160 -> 159 (-1) | 817 -> 817 (0) | 1047 -> 1046 (-1) | 1074 -> 1073 (-1) | 0 / 0 / 0 / 0 |
| 1000 | 1116 -> 1124 (+8) | 161 -> 161 (0) | 822 -> 819 (-3) | 1046 -> 1044 (-2) | 1073 -> 1070 (-3) | 0 |
| 2000 | 1115 -> 1128 (+13) | 160 -> 160 (0) | 817 -> 820 (+3) | 1046 -> 1044 (-2) | 1071 -> 1073 (+2) | 0 |

Paired mean over ten ensembles (candidate minus base): heldout **+9.3**, owner_set +0.0, owner_1000 -1.2, review_d -0.4, review_o +0.8; all inside
their bands (1.4 / 1.5 / 1.8 / 1.0 / 1.2), so no owner mean needs answering under D15-18 (2). Under 313 the sets lost / gained: heldout -4/+12,
owner_set -3/+2, owner_1000 -5/+5, review_d -1/+0, review_o -1/+0. W5 (per kind, per language) passes: under 313 four kinds lose one row each
(app_about, invoices_today, plans_status, who_owes_most) and en, hi, ur one row each; under 1000 / 2000 no kind loses more than 1 and no language
more than 2. junit OK (11 tests). Not measured in window 3: probe P, W3 seed-side, W7 (no step 7 ran); the candidate sense is window 2's, whose probe P
was +28 of 126 (14 of 21 cells) on engine `57c5b4eb`, before batch D.

Over all 11 ensembles 66 distinct rows were lost at least once and 73 gained at least once. The useful measure per row is how many of the 11 base
models and of the 11 candidate models read it right; the difference is its **swing**. A pure reshuffle (each row right at its own base rate in both)
is expected to give 0.78 rows with a swing of 5 or more, **0.21 rows with 6 or more**, 0.05 with 7 or more (computed from the 11 base models' own
rates; 73 rows are not stable in the base). Window 3 has three rows at 6 or more, so they are not reshuffle:

| row | base right / 11 | candidate right / 11 | read now | money? | churn list |
|---|---|---|---|---|---|
| heldout:1135 (id invoices_today) | 10 | 0 | sales_period | yes | yes (unchanged bank 6 of 20) |
| owner_1000:667 (K0665) | 10 | 0 | Count:CUSTOMERS | no | not a money row |
| review_d:1049 (ar) | 6 | 0 | Status:LOW_STOCK | no | not a money row |

heldout:416 itself is 11 -> 10 (lost only under 313): it is the verdict's reason, not a consistent loss.

## 2. Three facts that explain the losses

**Fact 1: the rules make a wrong money reading, and only a near-certain sense hides it.** A rules-only pass reads **94 rows** that the shipped model
gets right as a DIFFERENT money reading (owner_set 2, owner_1000 6, heldout 68, review_d 11, review_o 7; most often party_balance 31, goods_price 11,
collected 10, TO_GET 6). Those readings stand on FIRM ground, so `Hudhud.decide` lets the sense turn them only at `SENSE_FIRM_TURN` (0.99). Every
re-learning moves the sense around that line: 9 of the 94 flip in at least one of the 10 base re-learnings, and all 9 are churn-list rows (heldout 46,
232, 362, 1010, 1135; owner_1000:616; review_d 8, 885; review_o 39). The other churn rows are sense-against-sense ties (section 4). Window 3's
money losses are this mechanism: heldout:416 (rules profit; shipped sense app_about 0.999, candidate 0.989), heldout:1135 (rules sales_period;
0.994 -> 0.925), heldout:46 (rules to_get; 0.995 -> 0.987), owner_1000:616 (rules TO_GET), heldout:1010 / 1014 / 232 / 362 (rules collected),
heldout:601 (rules goods_price), and, not money, review_d:1049 (rules LOW_STOCK; 0.996 -> 0.990).

**Fact 2: knife-edge rows come back when almost ANY part of the data is taken out.** Per-class ablation under 313 (each class removed in turn,
everything else equal) and narrower cuts:

| row lost under 313 | back without | not back without | reading |
|---|---|---|---|
| heldout:416 | every one of the 21 cuts: all 13 classes (even HC-03, Sindhi party_limit), each class half, 4 Sindhi "faido" profit rows, 6 unrelated Arabic rows | - | knife-edge (Fact 1); no data cause |
| heldout:46 | 19 of the 21 cuts | the report-word and Arabic "shop" cuts | knife-edge |
| heldout:1135 | **all of HC-07 (72 rows)** | the Indonesian half of HC-07, the Persian half, the 15 "penjualan" rows, every other class | knife-edge pushed off by one class's mass, not by a word |
| owner_1000:667 | HC-14's 28 Bengali rows, HC-16 | the 5 report-word rows, HC-14's Arabic rows, 11 other classes | without the Bengali rows it is a coin flip (0.48 / 0.43); a decide fault (BC-1347) |
| review_d:1049 | HC-06, HC-10, HC-14, the 4 Sindhi "faido" rows | the other 10 classes, either half of HC-14 alone, the Arabic "shop" rows | knife-edge on a rules fault (BC-1346) |
| owner_1000:616, 228, 120; owner_set:28, 41; heldout:238; review_o:213 | 4 to 13 of the cuts each | | knife-edge / churn |
| owner_set:90 | none | all | inside its base rate (2 of 11 base models right) |

Two word-level guesses made from the feature margins (the Indonesian "penjualan" rows for 1135, the report loan-word rows for 667) were tested by
ablation and are **refuted**: removing them changes nothing. No loss of window 3 is caused by a sentence or a word of the additions.

**Fact 3: the gains are tied to their own class.** Each held-out gain is lost again only without ITS class (heldout 638 HC-14, 702 and 1092 HC-06,
743 HC-05, 801 HC-16, 877 HC-09, 899 and 1160 HC-07, 1068 HC-18, 1079 HC-08, 1152 HC-07 or HC-10). The data teaches what it targets; what moves
on the other side is the knife-edge the rules leave.

## 3. The loss classes

Each class is a cause, not a sentence. "Live" means the same fault is reachable in the SHIPPED app today (invented probes, shipped sense).

### BC-1349 (umbrella, engine): a firm-ground rules money reading that only a sense >= 0.99 overturns
Rows: the 94 of Fact 1; window 3 lost 416 (1 of 11 ensembles), 1135 (10), 46 (2), 1010 (3), 362 (3), 232 (2), 1014 (1), 601 (1), owner_1000:616 (4).
Why it matters: every retrain re-rolls these rows, which is why each window meets a new "money reading" refusal on a row its data never touched.
Route **(ii)**: fix the rule shapes (BC-1341..1347), each with rules-only tests (they hold with NO sense, so they are seed-safe by construction), and
print the rules-only masked count for every run (94 today) so batch E's effect and any regression are seen.

### BC-1341 (engine, money, live): the benefit / use word read as the month's profit
`VoiceQuestion` PROFIT words and `Hudhud.W_PROFIT` hold the "benefit" family (faida / fayda / faaida, Urdu-script and Devanagari spellings, Persian
"fayede"), which equally means the use of a thing. The rules read every sentence with it as profit, on firm ground; heldout:416 is held only by the
shipped sense's 0.999. Invented probes on the SHIPPED model: "is feature ka kya faida hai", "yeh dawai ka kya faida hai" and "backup lene ka faida
kya hai" all show **Figure:PROFIT_MONTH** today (the third with the sense at 0.990 for the backup, a hair under 0.99), and so does an Urdu-script
"what is the benefit of this feature" (there the sense itself says profit 0.997). Arabic "فائدة" and Indonesian "manfaat" are not profit words in
the rules, so those read About:APP. Route **(ii)**: the benefit word reads profit only when the sentence asks for the shop's money (a span, a money
or business word, or how-much with no other object). With an object that is the app, the assistant, a screen or feature, or another thing ("X ka
faida", "the benefit of X") the rules read no profit: the app or the assistant named -> About APP / abilities, a screen or feature -> its help page,
otherwise nothing (the sense decides at its normal thresholds). The answers are the owner's to confirm (section 7). No data route: ablation shows no
class causes 416.

### BC-1342 (engine, money, live in Indonesian): a sales DOCUMENT read as the sales amount
A document noun (invoice / faktur / فاتورة / فاکتور; receipt / nota / struk) with a sales qualifier is read by the rules as the sales total of the
span: Arabic and Persian "sales invoices today" -> Figure:SALES_TODAY, Indonesian -> Period:SALES or SALES_MONTH. The sense turns Arabic and Persian at
1.000; for Indonesian "faktur" it says the invoices at only 0.86 to 0.99 (mostly under the 0.99 needed), and for "nota" the sense itself
says sales: invented "berapa lembar nota penjualan bulan lalu" (how many sheets of sales receipts last month) reads **Period:SALES** in the shipped
app (sense sales_period 0.98). heldout:1135
is this class: lost under 10 of 11 ensembles because HC-07's mass moves the Indonesian sense from 0.994 to 0.925 (Fact 2). Route **(ii)**: document
noun + sales qualifier = the documents (the invoices, or the receipts count), unless an amount word is said ("berapa nilai faktur penjualan hari ini",
total, nilai, jumlah uang, مبلغ, مجموع, kitne paise), which keeps the sales amount. No data route (the guessed one-sided word was refuted).

### BC-1343 (engine, money, live): "remaining / left" without money read as money due
"baqi / reh gaye / باقي / left" is read as an amount still owed when what is left is work or goods. owner_1000:616 (rules TO_GET; churn 11 of 20,
candidate 4 of 11). Invented probes on the SHIPPED model: "كم كرتون شاي باقي" (how many cartons of tea are left) -> **Figure:TO_GET**; a Roman
Urdu "which tasks are still left" -> **Figure:NOT_PAID** (sense 0.68 over a help page). Route **(ii)**: "remaining" reads money due only with a
money word, a debt word or a person; with work or tasks -> today's summary; with goods or units -> stock; otherwise nothing.

### BC-1344 (engine, money kind, live): the largest dues asked by "which customer" read as the to-get total or the biggest buyer
heldout:46 (rules to_get; lost 2 of 11, churn 3 of 20). Invented probes on the SHIPPED model: "gahakon mein se kis ka udhaar sab se bhaari hai"
reads to_get by the rules and is right only because the sense says who_owes_most at 0.991, a hair over 0.99; another invented English wording of
"which customer carries the largest dues" read **Rank:BIGGEST_BUYER** (a sales ranking) although the sense said who_owes_most at 1.000 (not
printed: it is too close to the held-out row). Route **(ii)**: a superlative (biggest, largest, most, heaviest, sab se bara / zyada / bhaari) + a
dues word (dues, baqaya, udhaar, owed) + which / who customer = WHO_OWES_MOST; never a sales ranking, never the to-get total. Control: "sab se
zyada kis ne khareeda" (who bought the most) stays the buyer ranking.

### BC-1345 (engine, money): a count of TIMES read as money collected
heldout:232 and 362 (calculator, "jama tafreeq" = add and subtract), 1010 and 1014 (Sindhi: times written in the book, times the app was opened):
the rules read **collected** for all four (lost 1 to 3 of 11; churn 1 to 7 of 20). "how many times / kitni dafa / kitni baar / ڪيترا ڀيرا / berapa
kali / كم مرة / چند بار" asks for a count of events, and "jama" beside "tafreeq / ghatao" is arithmetic. Invented "is hafte kitni baar backup
chala" reads right (BackupStatus), so the fault is a money word winning inside a times frame, not the frame. Route **(ii)**: in a times frame the
rules make no money amount (the count readings or the sense decide); "jama tafreeq / jama ghatao" is never money in. Control: "aaj kitne paise
jama hue" stays collected.

### BC-1346 (engine, not money): Arabic "كم" (how much) becomes Urdu "کم" (low)
`VoiceQuestion.normalise` writes ك as ک, so the Arabic question word becomes the Urdu word for "low", which HudhudMind lists under LOW.
review_d:1049 reads Status:LOW_STOCK by the rules (base right 6 of 11, candidate 0 of 11). Invented "كم منتج عندي" (how many products do I have)
reads LOW_STOCK by the rules alone today; the sense turns it. Route **(ii)** at the rules level only: in an Arabic sentence
(`HudhudMind.arabicOnly`) "کم / كم" is the question word, never LOW; low stock needs an Arabic low / finished word (قليل, نفد, خلص, ناقص).
**Not** in `HudhudMind.read`'s concepts: that would change `HudhudSense.features` for every Arabic row, and the shipped sense would be read with
features it was not learnt on. The feature-level fault (every Arabic how-much question carries the LOW concept into the sense) needs a retrain;
it is left to a later window, decided then.

### BC-1347 (engine, not money): a sense COUNT replaces the rules' page when no counting word is said
owner_1000:667 (lost 10 of 11): the rules open the report page (a help page, MEDIUM ground) and `decide` lets any sense at >= 0.30 answer instead.
The shipped sense says today_summary 0.594 / count_customers 0.314 (right by luck); without HC-14's Bengali rows the candidate is at 0.48 / 0.43;
the full candidate count_customers 0.574 / today_summary 0.262. Invented "make a report of my customers" reads Count:CUSTOMERS under the candidate.
Route **(ii)**: a Count reading from the sense needs a counting word in the sentence (how many, kitne, كم, چند, berapa, কত); without one the
rules' reading stands (or the sense's best non-count reading). Control: "kitne gahak hain" stays the count. No data change.

### BC-1348 (engine, money, live; found by this analysis beside BC-1347): a LIST request shown a money figure
The same `decide` path with a money label. Invented probes on the SHIPPED model: "show the customers list" -> **Figure:NOT_PAID** (sense 0.93 over a
help page), "gahakon ki list dikhao" -> **Figure:NOT_PAID** (sense 0.31), the Urdu-script "show the list of all customers" -> **Figure:TO_GET**
(0.69); "show the suppliers list" reads a count. The rules read a help page (rates, bills, delete), so the sense, at any certainty from 0.30, puts a
money figure in front of a request that names no money. Route **(ii)**: a list request of a party group reads the people list (or its screen's
help); a money Figure from the sense over a page needs a money or debt word (as BC-1150's `moneyNotStock` did for stock). Control: a list of those
who still owe (a debt word said) stays NOT_PAID.

## 4. Losses judged noise (route iii), with the evidence

| rows | what | evidence |
|---|---|---|
| owner_set:28, owner_1000:120, 62, 262 | cash said to have come in: Drawer / Cashbook / Collected within a hair in the shipped sense (owner_set:28 0.437 / 0.254 / 0.209) | churn rows; owner_set:28 unchanged bank 10 of 20 re-learnings, candidate 4 of 11; 120 4 of 20 vs 3 of 11; back without 3 to 7 different cuts |
| owner_set:180 = owner_1000:464 (one sentence in both lists) | a comparison with last period read as sales, not profit | churn 9 of 20 each, candidate 4 of 11; base right 6 of 11, candidate 2 to 3 |
| owner_1000:76 | the day's business: Cashbook vs SALES_TODAY | pair churn 84 of 420; candidate lost 4, gained 1 |
| owner_1000:36, 381, 511, 857, 861; owner_set:37, 41, 90; heldout:118, 158, 174, 238, 279, 316, 521, 526, 559, 633, 762, 831, 870; review_d:8, 401, 433, 910; review_o:39, 163, 188, 213, 296, 859 | rows the base itself reads right in 1 to 11 of 11; every swing <= 4 | inside the reshuffle expectation (0.78 rows at swing >= 5); the money ones are churn-list rows lost no more often than the unchanged bank loses them |

Watch item, not a class yet: owner_1000:861 (staff) is right in all 11 base models and lost under 4 candidates (Status:STAFF -> a help page); 857
(staff too) 6 -> 4. No staff rows are in the additions; window 4 reports both again.

## 5. The gains

Held-out rows gained under all 11 ensembles (base right 0 or 1 of 11): 638 (bn book_summary), 702 (ar collected), 743 (ar bills_today), 877 (fa
tickets_today), 899 (fa cashbook_today), 1079 (id profit), 1092 (id collected), 1160 (id cashbook_today), 801 (fa owner_name, 10 of 11); 1152 (id
deliveries) 9 of 11; 1068 (id privacy) 3 -> 11. Every one is a window target cell and depends on its own class (Fact 3). Owner rows gained too:
owner_1000:81 (0 -> 5 of 11), 62 (2 -> 6), 282 (4 -> 8), 428 (3 -> 7), 95 (4 -> 7); owner_set:55 (4 -> 8): this is why the owner means are flat.

## 6. Window 4

**Decision.** Every real loss class of window 3 is an engine fault (route ii); none is caused by a row, a word or a class of the additions that could
be changed without losing what it teaches (Fact 2: the two word-level suspects were refuted, and the only classes that move 1135 and 667 also carry
held-out gains). So window 4 changes ONE variable: engine batch E fixes BC-1341..1348 in the rules and `decide`, and the cycle re-runs
**additions-w2.tsv unchanged** (`4904d447...`), as window 3 did, under the unchanged w3 rule. No additions-w3 file is built: data rows written to
lift the sense over 0.99 near a held-out row would fit the exam, not the class. This stays inside the Master plan (Marhala 7, plan parts 5-8, gates
W1-W8): no threshold moves, and no row-by-row fix is taken as proof that training is complete (rules are written from classes with invented tests;
probe P and the owner's Test A remain the proof). If window 4's probe P shows a cell still not learnt and no loss, plan part 5's rule (raise only that
cell, to 14) is the next data step, in a later window.

### 6.1 Engine batch E (Opus; Kotlin, rules and `decide` only)
| # | class | change | tests (invented sentences only; never a measured sentence) |
|---|---|---|---|
| E1 | BC-1341 | benefit word reads profit only for the shop's money; object = app / assistant / feature / thing -> no profit | HudhudSeedSafeMoneyTest: rules-only and shipped sense, ur-Latn / ur / hi / sd / fa; control: the month's profit asked with the benefit word stays profit |
| E2 | BC-1342 | document noun + sales qualifier = the documents, unless an amount word | HudhudSeedSafeMoneyTest: id / ar / fa / ur-Latn / en; control with nilai / total keeps the sales amount |
| E3 | BC-1343 | "remaining" = money due only with a money / debt word or a person | HudhudSeedSafeMoneyTest: goods left (ar, ur-Latn), work left (en, ur-Latn); control: a named person's remaining money stays that person's account |
| E4 | BC-1344 | superlative + dues + which customer = WHO_OWES_MOST | HudhudSeedSafeMoneyTest: en / ur-Latn / ar / bn; control "sab se zyada kis ne khareeda" stays the buyer ranking |
| E5 | BC-1345 | a times frame makes no money amount; "jama tafreeq" is arithmetic | HudhudSeedSafeMoneyTest: ur-Latn / ur / sd / id / ar; control "aaj kitne paise jama hue" stays collected |
| E6 | BC-1346 | Arabic "كم" never LOW in the rules (not in the sense's features) | HudhudSeedSafeTest: Arabic how-many-products / how-many-sacks; control: an Arabic "is X running low" stays low stock |
| E7 | BC-1347 | a sense Count needs a counting word | HudhudSeedSafeTest: report requests in en / ur-Latn / ar; control "kitne gahak hain" stays the count |
| E8 | BC-1348 | a list request of a party group = the people list; a sense money Figure over a page needs a money or debt word | HudhudSeedSafeMoneyTest: en / ur-Latn / ur / ar / id; control: the list of those who owe stays NOT_PAID |
| E9 | BC-1349 | tooling: `hudhud_review_gold.py window3` / `verdict.md` also print (a) the rules-only masked money count of the engine, (b) every row whose right count over the 11 base models exceeds the 11 candidate models' by >= 6 ("consistent loss"), money or not | scripts/test_hudhud_review_gold.py |

Rules for the batch: no change to `HudhudSense.features`, `HudhudMind.read` concepts or skeletons (the shipped sense must be read with the features
it learnt); each change named by its BC id; tests hold with `HudhudSense.use(null)` AND with the shipped sense; full harness, baseline
(`--no-seeds`) and the review sweep before / after, every changed reading read; the masked count (94) re-measured and reported. E9 is a REPORT in the
verdict (the refusal is applied at step 8 by the acceptance below), so `--review-rule w3` keeps its meaning. BC-1341, 1343, 1344 and 1348 are money
faults of the app as shipped today: recommended to ship with the next app build whatever window 4 decides.

### 6.2 The additions file
`scripts/experiments/class_bank/additions-w2.tsv`, unchanged (765 rows, sha256 `4904d447...`). No additions-w3 and so no writer spec: no class takes
route (i). The same file, same recipe and same ensembles mean every difference between window 3 and window 4 is batch E's.

### 6.3 The rule set
`--review-rule w3` unchanged (NOISE_W3, CHURN_COUNT_W3 / CHURN_MONEY_W3, SHA_W3, MEAN_BAND_W3). The evidence does not ask to loosen or tighten a
bound: the w3 rule caught the one money loss under 313, and the paired means were honest. What it does not see (a row lost under 10 of 11
ensembles that is not a money reading, or a churn row the data pushes off every time) is added as a REPORT (E9) and judged by the acceptance below.
Batch E removes knife-edge rows, so the w3 churn lists (measured before it) may name rows that no longer churn; that only means a listed row is less
likely to be lost, and a new money loss is still a hard zero: the error is on the safe side, no re-measure needed.

### 6.4 Steps
1. Batch E (Opus), CI green, register rows FIXED with their tests; baseline on the shipped sense; masked count reported.
2. Cycle: `scripts/hudhud_cycle.sh --additions scripts/experiments/class_bank/additions-w2.tsv --review-rule w3 --sealed <owner-dev, after O3>
   --out build/tw4/cycle1` (others 1000..10000; calibration now runs, BC-1340).
3. Step 7 on the candidate: probe P, W3 seed-side, W5, harness, baseline, sweep, dialogue.
4. Step 8 (Opus): the acceptance below; per-class ablation under 313 only for rows it flags (about 3 to 5 minutes per class on 2 cores).

### 6.5 Acceptance (set now, before window 4 runs)
SHIP only when ALL hold:
1. W1-W8 of plan part 6 as amended by the w3 rule (same bounds, same hard zeros, same churn lists), and calibration ran and was read (lesson 165).
2. heldout:416 and heldout:1135 read right under ALL 11 ensembles (313 and 1000..10000) and by the rules alone; every invented test of E1..E8 passes
   rules-only, under the shipped sense and under the candidate.
3. No consistent loss: no row of any set with (base right of 11) - (candidate right of 11) >= 6 (a pure reshuffle gives 0.21 such rows). A money
   reading or a wrong side among them = NO-SHIP; a non-money one = NO-SHIP unless per-class ablation shows no single class brings it back (then it is
   named as noise, with the ablation). owner_1000:667- and review_d:1049-type rows are judged here.
4. The rules-only masked money count after batch E is below 94 (the candidate cannot change it: it is rules only).
5. W6 unchanged: probe P positives net >= +20 of 126 with >= 12 of 21 cells gaining; negatives net >= -2.
6. Paired means inside their bands; owner_1000:861 and 857 reported.

## 7. For the owner (the integrator's Roman Urdu message)
1. D15-20 (in the report): yes or no.
2. What a "X ka kya faida" question should show (E1). Proposal: the app or Hudhud named -> About app / what Hudhud can do; a screen or feature
   named -> that screen's help; anything else (a medicine, a crop) -> "is ka jawab mere paas nahi" with no figure. Never the month's profit.
3. Batch E (E1, E3, E4, E8 are money faults in today's app) to go into the next app build even if window 4 does not ship a new sense.
4. Whether acceptance 3 (consistent loss) becomes a hard rule of the cycle itself after window 4 (in window 4 it is applied at step 8).

## 8. Register rows added (docs/bug-classes.tsv)
BC-1341 benefit word as profit; BC-1342 sales document as sales amount; BC-1343 "remaining" as money due; BC-1344 largest dues by which customer;
BC-1345 count of times as collected; BC-1346 Arabic "كم" as low; BC-1347 a sense count without a counting word; BC-1348 a list request shown a
money figure; BC-1349 sense-masked rules money readings (umbrella, with the E9 report). All OPEN FAULT, guard NONE, found 2026-12-15.
