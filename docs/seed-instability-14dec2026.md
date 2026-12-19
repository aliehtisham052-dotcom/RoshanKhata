# Seed instability of the money side (plan #28) - 14 Dec 2026

Measure and report only: no engine change. Tool: `scripts/archive/finished-experiments/hudhud_seed_side.sh` (+ `HudhudSeedSide.kt`, same folder), compiled the way
`scripts/hudhud_baseline.sh` does. Reads the five measured sets of the repo (heldout, owner_set, owner_1000, review_d, review_o: 717 rows with a gold
money side) with the baseline's own books and its own WRONG-side rule (the baseline's `score` copied: the opposite of a gold side is carried; a Guessed card
counts, as in the baseline). Commands used:

    scripts/archive/finished-experiments/hudhud_seed_side.sh                     # single seeds 313..318 (the baseline's table plus 313)
    scripts/archive/finished-experiments/hudhud_seed_side.sh 319 ... 327         # the other nine members of the shipped ensemble
    scripts/archive/finished-experiments/hudhud_seed_side.sh --ens=1000:15 --ens=2000:15 --ens=3000:15 --ens=4000:15 --ens=1000:5 --ens=313:5
    scripts/archive/finished-experiments/hudhud_seed_side.sh --why owner_1000 309 316 to_give to_get   # features that tip one label over another

## 1. The rows (all 15 single seeds 313..327, and the shipped ensemble)

The 12 Dec table reproduces exactly: seeds 314..318 give 0,0,4,1,2 wrong sides; wrong amount 0. Wider: seed 313 (the old single shipped seed) gives 1;
319..327 give 0,2,1,1,0,1,1,1,2. 11 of the 15 member seeds each give at least one wrong side (17 hits on 11 distinct rows); the shipped 15-seed ensemble gives 0.
Wrong-side rows are counted by file line of the repo's resources. "gold" is the row's side; "ens" is what the shipped ensemble reads.

| # | set:line | sentence | gold side | read side (seed) | ens reads |
|---|---|---|---|---|---|
| 1 | owner_1000:108 (K0106) | Naqad ka total batao | IN+RECEIVE (7-reading union) | PAY: 313 (Guessed .53), 316 (plain .89), 318 (Guessed .35), 324 (Guessed .50) | Drawer |
| 2 | owner_1000:251 (K0249) | Aaj ki total ada-shuda raqam batao | OUT | IN: 317 (plain, Collected .38) | Sales today |
| 3 | owner_1000:309 (K0307) | Total baqaya batao | RECEIVE | PAY: 316 (to_give .99) | TO_GET (rules; sense says to_give .47) |
| 4 | owner_1000:334 (K0332) | Mujhe kitna chukana hai | PAY | RECEIVE: 316 (.79), 320 (.91), 322 (.83) | Help:screen_duplicates (a miss, not a side) |
| 5 | review_o:11 | main ne aage kitna chukana hai | PAY | RECEIVE: 320 (.37, plain) | TO_GIVE (sense .83) |
| 6 | owner_1000:318 (K0316) | Mujhe kitne paise milne hain | RECEIVE | PAY: 326 (.73) | TO_GET (sense .94) |
| 7 | review_d:345 (ar) | كم علي من ديون | PAY | RECEIVE: 316 (sense to_give .98), 318 (.96) | TO_GIVE (sense 1.00) |
| 8 | review_d:612 (ur-Latn) | logon ne mera kitna paisa dabaya hua hai | RECEIVE | PAY: 327 (.84) | TO_GET (sense 1.00) |
| 9 | review_d:697 (ur) | لوگوں نے میرا کتنا پیسہ دبایا ہوا ہے | RECEIVE | PAY: 321 (.78) | TO_GET (sense 1.00) |
| 10 | heldout:561 (bn/to_get) | বাজারে আমার কত টাকা পড়ে আছে | RECEIVE | PAY: 327 (Guessed .44 vs .31) | TO_GET (sense .98) |
| 11 | heldout:1113 (id/entry_gave) | catat utang 75000 untuk Ali Raza | OUT | IN: 325 (entry_got .82) | entry_gave (sense 1.00) |

Per seed: 313:{1}; 314:{}; 315:{}; 316:{1,3,4,7}; 317:{2}; 318:{1,7}; 319:{}; 320:{4,5}; 321:{9}; 322:{4}; 323:{}; 324:{1}; 325:{11}; 326:{6}; 327:{8,10}.
Of the 17 hits, 4 are Guessed cards ("taken as ..."), 13 are silent.

## 2. Why the side came from the learnt sense at all (rule path, file:line)

`Hudhud.decide` (Hudhud.kt:5154) keeps the rules' reading only on firm ground; what is left goes by `groundOf` (Hudhud.kt:4999):
- rules Unknown, ground NONE -> the sense answers at p >= 0.60, as a Guessed card at 0.30..0.59 (Hudhud.kt:5394-5403). Rows 1, 6, 10.
- rules read a help page, ground MEDIUM -> the sense answers at p >= 0.30 (Hudhud.kt:5404-5408), and `OWN_VOCABULARY_PAGES` (Hudhud.kt:4995) does not
  protect against a sense that answers a Figure. Rows 2, 4, 5, 8, 9 (the rules read a page by sound: screen_duplicates, screen_payment_voice, faq_snapshot).
- rules read a Figure by the default of a bare debt word -> ground FIRM; the sense turns it at p >= 0.99 (SENSE_FIRM_TURN, Hudhud.kt:5025/5409). The only
  guard that locks a rules side (Hudhud.kt:5201-5202) needs `VoiceQuestion.sideSaid` (VoiceQuestion.kt:1593), and a bare debt word is by design NOT a said side
  (doc of sideSaid; default `saysAny(t, DEBT) -> TO_GET` at VoiceQuestion.kt:1231). Rows 3 and 7.
- rules read only the named person (Parties), the entry's side comes from the sense label: personal(top.label) && p >= SENSE_MAYBE (Hudhud.kt:5249) -> VoiceEntry
  reads the sentence by the label's side. `if (ruled is Ask.Entry) return ruled` (Hudhud.kt:5186) cannot help: the rules never made an Entry. Row 11.

The documented intent says otherwise: "the learnt sense never decides a side the words do not state" (Hudhud.kt:414, `Unsure`), and `sideAsked` (Hudhud.kt:2628-2639,
VoiceQuestion.sideUnsure at VoiceQuestion.kt:1611) asks "lene hain ya dene?" - but only for bare loans and "whose payment is pending/late".

Features that tipped it (perceptron weights x feature strength, bad label minus the label the ensemble or the gold wants; `--why`):
- row 3 (seed 316, to_give minus to_get, sum +0.82): c:MADE +0.30, w:baqaya +0.21, c:TELL +0.19, s:bk -0.18, w:batao +0.16. c:MADE is a false concept: HudhudMind matches a
  five-letter Roman word by sound within one letter (HudhudMind.kt:21), so "baqaya" is read as "banaya" (C.MADE list, HudhudMind.kt:262). The same c:MADE is +0.19 in the ensemble too.
  The bank has only 4 rows with "baqaya" (bank.tsv:1214, 1273, 6894 to_get, 6903 to_give), none with "total baqaya".
- row 4 (seed 316, to_get minus to_give, +0.36): w:mujhe +0.50, c:ME -0.24, c:HOW_MANY -0.17, w:kitna +0.14. "chukana" is a word in no rule list (TO_GIVE, VoiceQuestion.kt:288-300) and in no bank row;
  "mujhe" is in 4 to_get and 4 to_give bank rows (bank.tsv:1197, 1204, 6891, 6896 / 1205, 1212, 6907, 6913) and 9 owner_name rows: the label is a three-way tie
  (ensemble: owner_name .49, to_get .26, to_give .25).
- row 6 (seed 326, to_give minus to_get, +0.11): c:ME +0.25 against s:mln -0.23 and w:milne -0.18. "milna/milne/milni" is in no side list (TO_GET, VoiceQuestion.kt:303-320; it also means "to meet", bank.tsv:1230, 6954, 7093 are likely_payers); one to_get bank row (bank.tsv:1204).
- row 1 (seed 313, to_give minus drawer, +0.19): s:nkd -0.47 (naqad -> drawer) against w:total +0.30 and s:tl +0.11. "total" is in 130 bank rows: 27 to_get, 26 to_give, 13 sales_today ...; "naqad" is not
  a bank word at all (the bank spells it "naqd": bank.tsv:1251, 1347, 6980, 7126, 7156), so only its sound s:nkd carries it.
- row 2 (seed 317, collected minus to_give, +0.07): w:total -0.37, w:aaj +0.33, c:MONEY +0.20.
- row 7 (ar): the rules read TO_GET (wrong: "ديون" is in DEBT, VoiceQuestion.kt:74; MY_DEBT, VoiceQuestion.kt:1693-1705, has "علي دين" and "علينا" but not "علي ديون"/"علي من ديون");
  the sense is right (to_give .96-1.00, bank.tsv:2766, 2767, 9812) but only the ensemble's 1.00 passes SENSE_FIRM_TURN .99.
- rows 8, 9 (seeds 327, 321, to_give minus to_get, +0.17/+0.13): w:logon/لوگوں -0.10/-0.29 vs c:ME +0.09/+0.12, w:hua +0.2, s:db +0.13. "dabaya" is in no rule list and no bank row.
- row 10 (seed 327, tie .44/.31): b:কত_টাকা +0.19 against b:আমার_কত -0.18, w:টাকা -0.13. The bank has "আটকে আছে" (bank.tsv:8826) but not "পড়ে আছে".
- row 11 (seed 325, entry_got minus entry_gave +0.16): c:CREDIT -0.63 (right) outweighed by w:untuk +0.34, w:catat +0.20. The rules never read "catat utang <amount> untuk <name>" as an entry.

## 3. Causes (distinct rows / hits of the 17)

- (a) rule gap, the sense decides a side the words could say: **9 rows / 12 hits** - rows 3, 4, 5, 6, 7, 8, 9, 10, 11.
  - missing side verbs/phrases: milne (6), chukana (4, 5), dabaya hua (8, 9), "lying (in the market)" (10), Arabic "علي ديون" (7): 7 rows
  - a bare debt word whose default side the sense may turn at .99 (3, 7), made worse by the false C.MADE concept on "baqaya" (3): 2 rows (7 also above)
  - an entry shape the entry reader lacks (11): 1 row
- (b) label noise or contradicting bank rows: **0 rows primary**. No bank text carries two labels (0 of 13,374 lines; checked by script); no to_give row with only a getting word or the reverse in the Latin
  keyword scan. One contradiction in the GOLD, not the bank, feeds row 2: owner_set.tsv:132 and owner_1000.tsv:251 are the same sentence, gold `Activity|Cashbook` (no side) in one and `...|Moved|PaidOut`
  (OUT) in the other; and row 1's gold is the 7-reading union of cluster 6 (it lists both Figure:TO_GET and Collected, so it forbids only PAY).
- (c) genuinely ambiguous (should CLARIFY): **2 rows / 5 hits** - row 1 ("Naqad ka total batao": no word of owing, paying or getting; the ensemble reads Drawer, which is in nobody's gold either) and
  row 2 ("total ada-shuda raqam": paid by whom?).

## 4. Recommendations and the tests that hold them

1. (a) Kotlin rules, one class each, in the BC-938 style (words said -> side said, so `sideSaid` is true and the guard at Hudhud.kt:5201 locks it):
   - TO_GET: milna/milne/milni (+ Urdu/Hindi script), only with a money word and not with "ki umeed"/"se milne ja"; TO_GIVE: chukana/chukani/chukane (+ script), "ada karni" exists.
     Pairs: "Mujhe kitne paise milne hain" -> RECEIVE / "Mujhe Kamran Traders ko kitne paise chukane hain" -> PAY; negatives: "Ali Raza se milne ki umeed" stays likely_payers,
     "Ali Raza ne kitna chuka diya" (owner_1000:221) unchanged.
   - money held by others ("dabaya hua", "دبایا", "ڦاٿل"): "Tariq Butt ne mera paisa dabaya hua hai" -> RECEIVE vs "maine Bashir Ahmad ka paisa dabaya hua hai" -> PAY.
   - Arabic: MY_DEBT gets "علي ديون", "علي من ديون": "كم علي من ديون" -> PAY vs "كم لي من ديون على الزبائن" -> RECEIVE. Bengali "পড়ে আছে" with "আমার" -> RECEIVE.
   - VoiceEntry: "catat utang 75000 untuk Naeem Khan" -> entry OUT vs "catat bayar 75000 dari Naeem Khan" -> IN.
   - HudhudMind: "baqaya/bakaya/baqaaya" belong in C.PENDING (or are barred from sound matching): test that read(["baqaya"]) has no MADE; then "Total baqaya batao" is TO_GET under every seed.
2. (a/c) A structural net, because the vocabulary list is endless: where the reading is a TO_GET/TO_GIVE figure (or an entry label's side) and the sentence has `sideSaid == false && payableSaid == false`
   and the sense is under 0.99, answer with `sideAsked` (DidYouMean Unsure.SIDE, the D15 mechanism) instead of the sense's side. This implements Hudhud.kt:414. Cost to measure first (census below): the ensemble
   reads 250 of the balance rows' side right with no side word the rules know, so the gate needs a measured, narrow trigger (for example only p < 0.99, or only no debt/money concept) - not switched on blindly.
3. (b) Gold hygiene: make owner_set:132 and owner_1000:251 agree (side-neutral or OUT), and give cluster 6 of owner_1000 a side-free gold so the wrong-side metric stops scoring PAY against a row that names no side.
4. (c) Rows 1 and 2 become CLARIFY ("lene hain ya dene?") by recommendation 2, or stay answered without a side (Drawer / Activity); never PAY or IN.
5. Regression tests: (i) a seed-stability test that learns single seeds 316, 320, 321, 325, 327 (the seeds with the most hits) plus the ensembles 2000x15 and 1000x5 and holds WRONG side = 0 on all
   717 side-gold rows (this tool is that test's body; ~1 minute per seed under load); (ii) one named test per class in 1. with its sentence pair and an invented name (Tariq Butt, Naeem Khan, Kamran Traders)
   run under single seeds, not only the shipped model; (iii) HudhudMind: no false concept by sound on the five debt words.

## 5. Is the shipped 15-seed ensemble a sufficient guard?

No. It hides the gap; it does not close it.
- 11 of its own 15 members give a wrong side alone; the ensemble's 0 is an average of weights, and it needs the same 11 rows to land right again after every bank change.
- Other ensembles of the same recipe are not all clean: 1000x15, 3000x15, 4000x15 and 313x5 give 0, but 2000x15 gives 1 (row 1, Guessed) and 1000x5 gives 1 (row 1, Guessed). So row 1 leaks through one 15-seed
  ensemble in four; a retrain can re-roll it.
- Where the ensemble is right it is often only by margin: row 3 (the ensemble's sense says to_give .47; the rules' TO_GET survives below the .99 turn), row 7 (sense 1.00 against SENSE_FIRM_TURN .99; singles at .96-.98 fail),
  row 4 (read as the wrong help page: a miss that happens not to be a side).
- The sets hold 717 side rows; every class above (milne, chukana, dabaya, ...) has unmeasured siblings in real speech. The census shows how much rests on the sense alone.

Census (shipped ensemble; "rule-said" = `VoiceQuestion.sideSaid || payableSaid`; this undercounts what the rules read, since a bare debt word defaults by `classify`; entries are read by VoiceEntry too):

| gold family | rule-said, side right | rule-said, no side read | sense-only, side right | sense-only, no side read | sense-only, asked |
|---|---|---|---|---|---|
| balance (owed) | 234 | 27 | 250 | 40 | 5 |
| flow (entry) | 28 | 7 | 103 | 23 | 0 |

Stale comment found: HudhudSense.kt:167-168 still says "the app's sense is learnt with [SEED] alone" (it ships the 15-seed ensemble, line 175-181).
