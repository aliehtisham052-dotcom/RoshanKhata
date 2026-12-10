# Hudhud wave 2: D61 counts that are people, D62 staff, D63 cheques, D58 limits, D60 the cheapest supplier (4 Dec 2026)

Status: PROPOSED (agent W2, engine lane; not committed). Register rows BC-695..BC-706 staged in /home/claude/work/w2-rows.tsv.
Every name and sentence below is invented (lesson 80, D46.3); no Owner Set sentence is quoted.

## 0. Facts first

| Fact | HEAD 9e2505c | This change |
|---|---|---|
| Shared harness, repo tree (gold untouched) | OK 1160 tests | 1173 tests, 3 failures — all three are the measured gold rows section 5 asks the lead to set |
| Shared harness, scratch copy with section 5's gold applied | - | OK (1173 tests) |
| Measured rows (owner_set, owner_1000, review_d, review_o, heldout: 4,652) whose reading changed | - | 5, each named by a D-decision (section 5); 0 in review_o and heldout |
| Owner Set (private, 440 labelled readings) RIGHT / hard zeros | 69/440, 0 | 69/440, 0 (10 private rows changed to D-named readings; the scorer has no label for the new kinds yet, section 6) |
| check_strings.py | 3970 keys | OK, 3999 keys (29 new, all 9 languages) |
| Planted mutants | - | 25 planted, 25 killed (3 survived the first pass; tests strengthened, then killed) |

## 1. What was wrong, by class, and what now

- **BC-695 (CRIT, wrong figure, D61).** "kitne log udhaar par hain", "kitne customers udhaar par hain", "kitne log ke zimme paise hain",
  "kitne logon ka baqaya hai", "kitne logon se paise lene hain", "how many customers owe me", "کتنے لوگ ادھار پر ہیں", "कितने ग्राहकों का
  बकाया है" read the total to get in RUPEES, or the count of EVERY customer ("kitne customers ke zimme paise hain" was Count:CUSTOMERS,
  pinned so by BC-622's test). Now `VoiceQuestion.owingPeople`: "kitne"/"how many" straight before a word of people (never a supplier
  word: suppliers are counted apart and their side runs both ways), with a word that they owe ("udhaar/qarz", "X ke zimme" = X owes,
  "baqaya", "owe", "qarzdar", "se lene", "ne dene") is `Tally(CUSTOMERS_TO_GET)` — the customers with a balance to get. Left as before:
  "kitna udhaar hai" (rupees), "kitne paise udhaar par hain", "customers ke zimme kitne paise hain" (money asked), "kitne logon ko paise
  dene hain" (the shop owes them), "mere zimme", "aaj kitne log udhaar le gaye" (credit taken over days, not a balance),
  "kitne log udhaar lete hain" (a habit; still TO_GET — section 8).
- **BC-696 (CRIT, wrong figure, D61).** "kitne customers ka baqaya 10,000 se zyada hai", "50 hazaar se upar", "above 20000", "more than
  5000", "5000 se kam", "10 हज़ार से ज़्यादा", "10000 سے زیادہ" answered rupees. `VoiceQuestion.thresholdOf` reads the figure (digits with
  commas, "k", "hazar", "lakh") and its side ("se zyada / se upar / above / over / more than" = over; "se kam / se neeche / below / under /
  less than" = under). `Tally` gains `amount` and `above`; the card's heading says the figure ("Customers who owe more than Rs 10,000"),
  the figure is the count, beside it how many owe at all and of how many customers. Under = above nothing and below the figure. A
  figure with no side ("kitne customers ka baqaya 10000 hai") is NOT guessed: read as before. Never rupees.
- **BC-697.** Pattern N1 (one decision, two readers): H1's `countAsked` turned a plain count of people into every customer; the
  people-who-owe reader now runs first (in `ranksOrCounts` through `tallyOf`), so the finer count always wins.
- **BC-698 (CRIT, D62).** "Waseem ne kitni chhuttiyan ki" was read with no span, so the attendance card answered TODAY only; "kitni
  chhuttiyan hui" was not understood. A leave count ("kitni" or a plural: chhuttiyan, leaves, چھٹیاں, छुट्टियां) with no span is this month;
  "Waseem aaj chhutti par hai" keeps today. New card `AnswerFacts.leaves`: per person absent (pay cut), paid leave (pay kept), half day
  apart, the total as the figure, the days listed; several people each with the split. Unmarked = present (Staff's rule).
- **BC-699 (D62).** "Waseem ne tankhwah le li?" = last month's pay settled or not (STAFF_PAY, LAST_MONTH); it was this month.
- **BC-700 (D62).** "pichle mahine ki tankhwah" with no name = everyone's pay for last month with each salary beside
  (`AnswerFacts.staffMonth`), not only those still owed. "kitni tankhwah", "tankhwah kitni deni hai", "tankhwah" stay the staff's dues
  (Status STAFF, the measured rows' reading), and that card now shows each person's monthly salary beside what is due (D62's "lists each
  salary"). "is mahine tankhwah kitni gayi" (money gone) is not touched.
- **BC-704 (CRIT, wrong entry type, found while working).** "Waseem ko 5000 tankhwah di" (a staff member's pay with an amount) drafted
  a CUSTOMER khata entry with no customer — every customer offered. Now `Hudhud.staffPayStatement`: a pay word (tankhwah, salary, pagaar,
  تنخواہ, तनख़्वाह; never "advance", which customers also take) and a staff name the caller gave, no customer named in full → his payments
  are shown (STAFF_PAID), nothing drafted. "Javed" on the staff list and "Javed Gondal" a customer: pay said → the staff member (D62).
- **BC-701 (MED, D63).** "yeh cheque valid hai" was "whose details?"; "Ali Raza ka cheque valid hai / kab tak chalega" listed his
  cheques without validity; "kis tareeqe ka cheque hai" the pending list. New `Ask.Cheque(VALID|KIND, ids)` (`Hudhud.chequeAsked`): a
  cheque word with a word of validity or of kind; the man named, else the one the turn before named when the sentence points ("is ka
  cheque"), else every cheque. VALID: each PENDING cheque's date and `HudhudRanks.validity` — the date plus six CALENDAR months (31 Aug
  -> stale from 28 Feb, 29 in a leap year; 10 Jan -> good through 9 Jul, stale 10 Jul; never 180 days), or for a post-dated cheque the
  days until it can be deposited; the rule line says State Bank of Pakistan's stale-cheque rule. KIND: only what the record holds
  (received/given, number, bank, due date, written on, status) through the Cheques page's own `AnswerRecordFacts.chequeRows`. "kya Ali
  Raza ka cheque bounce ho gaya" stays his cheque record; nothing is ever marked (Hudhud is read-only; check_hudhud_no_dao_writes 0).
  The Khata-mic cheque FORM prefill (A3) is :app and not done here.
- **BC-702 (MED, D58).** New `Ask.Limit(ROOM|ADVICE|HABIT, ids)` (`Hudhud.limitAsked`), only with a customer named: ROOM "Ali Raza ko
  kitna udhaar de sakta hoon", "limit mein kitni gunjaish" = limit less balance (`HudhudRanks.room`; what the shop owes him adds to
  it), over the limit said as such, "no limit set — you can set one on his page"; ADVICE "Ali Raza ki limit barha doon (ke na)" =
  balance, limit and room, pace (the Payment Radar's own reading, only where the Radar is on), shop's pace, promises kept/broken, late
  now (Follow-up's count), the highest he ever owed (`HudhudRanks.highestBalance`, a cash sale's two halves left out), then ONE light
  line from those figures only (`HudhudRanks.light`: care when late now, more promises broken than kept, or slower than twice the
  shop's pace; good when his pace is known and no slower than the shop's; else "too little history"), then "the limit is yours to
  change, on his page; nothing was changed here"; HABIT "Ali Raza ki aadat" = the habit lines without the limit. Unchanged: "X ki limit
  kitni hai" (Person LIMIT), "X ka udhaar kitna hai" (balance), "X ko kitna udhaar dena hai", "limit barha doon" with no name (whose?).
- **BC-706 (caught by a mutant's pin).** The first draft of BC-695 read "kitne logon ko udhaar wapas dena hai" (the shop owes them) as
  the customers who owe the shop: "ko dena" was split by "udhaar wapas". People followed by "ko" are the ones given to: never counted.
- **BC-705.** The first draft of the room reader took "can I give Bashir more credit" (Marhala 10's more-credit advice, its own test):
  room now needs a how-much ("kitna", "gunjaish", "limit mein") — a yes/no stays the advice. Caught by HudhudAdviceMarhala10Test.
- **BC-703 (MED, D60).** "sab se sasta supplier" opened a help page; "Sasta maal kahan se milega" the Orders help. New
  `Ask.Cheapest(goods)` (`Hudhud.cheapestAsked`): a cheapness word with a supplier word or "kis se / kahan se"; with an item ("urea sab
  se sasta kis supplier se milta hai", "urea kis se sasta milta hai") or the item the turn before named ("to sab se sasta supplier kaun")
  that item; "is cheez ka sab se sasta supplier" with no item named before still asks which item (NeedGoods, as the measured row has
  it). No item: `HudhudRanks.cheapestCounts` — per item-and-unit, each supplier's last rate within SupplierRates.FRESH_DAYS (180), only
  items two or more suppliers quote are compared, a tie counts for each, one-supplier items said apart; then "Which item should I
  check?". Item: `HudhudRanks.quotes` — each supplier's last fresh rate, cheapest first, unit and date beside; another unit is another
  line, never compared. **One definition:** the product card's own "cheapest / dearest" line (Goods SUPPLIERS) took each supplier's
  last rate of ANY age and unit; it now uses the same fresh, same-unit rule (its list of rows is unchanged).

## 2. Files

- `Hudhud.kt`: `Ask.Cheque`, `Ask.Limit`, `Ask.Cheapest`, enums `ChequeAsk`, `LimitAsk`; `waveTwo` (after `ranksOrCounts`):
  `chequeAsked`, `limitAsked`, `cheapestAsked`, `itemsOf`; `staffPayStatement`; `recordOf`: leave counts this month, "le li" last month,
  "pichle mahine ki tankhwah" with no name; labelOf (exhaustive when) lists the three new asks.
- `VoiceQuestion.kt`: `Tally(of, amount, above)`, `owingPeople`, `thresholdOf`, word lists.
- `HudhudRanks.kt`: `overThreshold`, `Leaves`/`leaves`, `Validity`/`validity`, `highestBalance`, `room`, `Light`/`light`, `RateLine`,
  `Quote`, `quotes`, `Cheapest`/`cheapestCounts` (pure, harness-tested).
- `AnswerFacts.kt` (CI-ONLY compile): `tally` threshold branch, `leaves`, `staffMonth`, `cheque`, `limit`, `cheapest`, `salaries`
  shows each salary, goods SUPPLIERS cheapest line on the one rule.
- `AnswerBook.kt` (CI-ONLY): dispatch of the three new asks; Record ATTENDANCE over a span -> `leaves`, STAFF_PAY with no name ->
  `staffMonth`; `needsReports` gates Cheque, Limit, Cheapest (and the threshold Tally through the existing CUSTOMERS_TO_GET line).
- `HudhudCoordinator.kt`: the three asks answer (ACCEPT by card); `hudhud_cheapest_no_compare` is a no-record word.
- 9 × strings.xml: 29 keys (hudhud_tally_over/_under, hudhud_leave_absent/_paid, hudhud_t_cheque_valid/_kind, hudhud_cheque_*,
  hudhud_t_limit_room/_advice, hudhud_t_habit, hudhud_limit_*, hudhud_t_cheapest, hudhud_cheapest_*). Sindhi, Bengali, Arabic,
  Farsi, Indonesian want a native read.
- Tests: new `HudhudWaveTwoTest` (jvmSharedTest, harness: every reading through Hudhud.understand + the pure arithmetic);
  `HudhudShown` (Tally threshold, Cheque, Limit, Cheapest spellings), `HudhudRolesTable` (three GATED REPORTS rows),
  `HudhudCoordinatorTest` (samples), `VoiceQuestionRoundFourTest` and desktopTest `VoiceQuestionWhoseDebtTest` (their pins held the D61
  wrong figure: updated with the reason), desktopTest `HudhudRolesMatrixTest` (asks: threshold Tally, every ChequeAsk, every LimitAsk,
  Cheapest with and without an item — CI only).
- No DAO change (every read already exists: observeCheques, getParty, supplierRateLinesOnce, staffCardsOnce, observeAttendanceBetween,
  observeStaffPaymentsBetween, promiseLog, observePromises).

## 3. Roles (D46)

Cheque, Limit, Cheapest: GATED REPORTS (owner, manager); a cashier gets "only the owner sees this" (`AnswerBook.needsReports`, and each
card's own `reports()` check). The threshold count: REPORTS like the other customers' counts. Staff (leaves, staffMonth, salaries):
owner only (`staff()`, Staff is the owner's screen; a manager and a cashier are told so) — unchanged rule, new cards keep it.

## 4. CI-only code and what the lead must do in :app (outside this lane)

- **CRITICAL, found while working (not mine to edit):** `app/src/test/.../HudhudGoldenAnswersTest.checkEverySubtypeIsAsked` fails for
  any Ask subtype not in `HudhudGoldenAsks.all`. Rank and Tally (round 4) are NOT in it, and CI of 9e2505c passed only because the
  test skips itself within 30 minutes of midnight UTC (`clockIsSafe`) — the push ran at 23:57 UTC. The next Android CI run outside that
  window fails. Add to `HudhudGoldenAsks.all`: `Ask.Rank(Rank(RankBy.BEST))` (or each RankBy), `Ask.Tally(...)` for each TallyOf plus
  `Tally(CUSTOMERS_TO_GET, 10_000.0)`, `Ask.Cheque(each ChequeAsk, listOf(ali))`, `Ask.Limit(each LimitAsk, listOf(ali))`,
  `Ask.Cheapest()`, `Ask.Cheapest(listOf(urea))`; then take the "hudhud-golden" artifact and check the new/changed golden files in
  (also changed: Status STAFF rows now carry the salary line, Record ATTENDANCE over a span, Goods SUPPLIERS cheapest line).
- AnswerFacts.kt / AnswerBook.kt compile only on CI (Room). Checked by hand against the APIs used (Row, AnswerCard, Payroll,
  PaymentRadar.Reading, PaymentHabit, FollowUpRank.lateCount, LedgerLines.of, ChequeWithParty, AnswerRecordFacts.chequeRows,
  SupplierRates.Line, ScreenId.SUPPLIER_RATES) and kt_shape OK. A desktopTest of the cashier refusal for each new card is NOT written
  (section 8).

## 5. Measured rows that change (the lead sets the gold; nothing edited here)

| Set | Row | Sentence | Old reading | New reading | Decision | Proposed gold |
|---|---|---|---|---|---|---|
| owner_set | L009 | (count of customers over a figure) | Figure:TO_GET | Tally:CUSTOMERS_TO_GET:>10000 | D61 (a count, never rupees) | `Tally:CUSTOMERS_TO_GET:>10000` |
| owner_1000 | K0349 | (count of people over a figure) | Figure:TO_GET | Tally:CUSTOMERS_TO_GET:>50000 | D61 | `Tally:CUSTOMERS_TO_GET:>50000` (drop the three rupee readings) |
| owner_1000 | K0535 | (where to get goods cheapest) | Help:intro_orders | Cheapest:ALL | D60 ("kahan se" = which supplier) | prepend `Cheapest|` |
| owner_1000 | K0849 | (how many leave days a worker took) | Count:STAFF | Record (ATTENDANCE, this month) | D62 | prepend `Record|` |
| review_d | 86 | kitne log udhaar par hain | Figure:TO_GET | Tally:CUSTOMERS_TO_GET | D61 (the lead's own open item) | `Tally:CUSTOMERS_TO_GET` |

0 rows changed in review_o and heldout. Without the gold, the harness fails exactly: HudhudOwnerSetTest (owner_1000 812 < floor 813),
HudhudReviewSetTest (review_d 86), HudhudSeedSafeMoneyTest (review_d 86 expected a money side from its old gold).

## 6. Results (commands and counts)

- `bash scripts/shared_harness/run.sh` (HARNESS_WORK=/home/claude/work/w2/h1), repo tree: 101 test classes, Tests run: 1173,
  Failures: 3 — HudhudOwnerSetTest (owner_1000 812 < floor 813), HudhudReviewSetTest (review_d 86), HudhudSeedSafeMoneyTest
  (review_d 86): exactly section 5's gold. HEAD before: OK (1160).
- The same, on a scratch copy (/home/claude/work/w2/scratch) identical but for section 5's gold: OK (1173 tests).
- 4,652 measured rows (h2tools/dump.sh, before = HEAD 9e2505c build): 5 changed, the section 5 table; 0 elsewhere.
- Owner Set (h2tools/ownerset_tree.sh on the working tree): base RIGHT 69/440, hard zeros 0; after RIGHT 69/440, hard zeros 0.
  Changed readings (ids only, private sentences not copied): row 54 Figure:TO_GET -> Tally (D61); 220 Parties -> Limit:HABIT, 225
  Person:LIMIT -> Limit:ADVICE (D58); 232 Took / Goods:SUPPLIERS -> Cheapest:ITEM, 235 and 237 help pages -> Cheapest:ALL (D60); 249
  and 251 Status:STAFF -> Record STAFF_PAY last month (D62); 259 and 261 Record CHEQUE -> Cheque:VALID / Cheque:KIND (D63; both
  carry the two possible people, the card lists each one's cheques by name). RIGHT does not move because the private scorer
  (runner/score.py, OwnerSetReadings) has no label for Tally/Limit/Cheapest/Cheque/Record-with-window yet: the lead's tool needs
  those labels (and the people of a Cheque/Limit ask) before these rows can score RIGHT.
- Mutants (/home/claude/work/w2/mutrun.sh, one bug per run in an isolated copy; classes HudhudWaveTwoTest, HudhudAdviceMarhala10Test,
  VoiceQuestionRoundFourTest, VoiceQuestionWhoseDebtTest, HudhudCoordinatorTest, HudhudRanksRouteTest; no-op baseline OK 68 tests):
  M01 owingPeople off, M02 threshold side swapped, M03 threshold inclusive, M04 supplier counted, M05 shop-owes guard off, M06 figure
  with no side guessed, M07 leave count today, M08 "le li" this month, M09 180 days, M10 no post-dated, M11 VALID read as KIND, M12
  room without a how-much, M13 limit with no name, M14 highest with cash sales, M15 light ignores broken promises, M16 stale rates kept,
  M17 one-supplier items compared, M18 "is cheez" guard off, M19 staff pay statement off, M20 wave-two hook off, M21 salary any window,
  M22 no pointing carry, M23 no carried item, M24 leave/half swapped, M25 recipient guard off: 25/25 KILLED. M05, M21 and M24
  survived the first pass (no test sentence needed the guard; equal leave and half counts) — pins added, then killed; M05's pin found
  BC-706.
- python3 -B -I scripts/check_hudhud_no_dao_writes.py: violations=0. check_invented_numbers.py: OK. check_strings.py: OK 3999 keys.
  check_visibility.py: OK. check_bug_classes.py on a scratch register with BC-695..706 appended: OK (583 classes). kt_shape: OK on every
  changed .kt.

## 7. OWNER QUESTION (C0 open definitions; code left as it is — nothing silently chosen)

**Q1. "Paise nahi diye" (D49) — does a fresh credit count?** D49 says: a balance to get and no payment in the last 30 days. The built
`HudhudRanks.unpaidLong` (used to leave people out of "sab se acha customer") adds a second condition: the balance has been owed for
over 30 days without a break. Invented book on 4 Dec 2026:

| Customer | What happened | Option A (D49 as written) | Option B (as built) |
|---|---|---|---|
| Hamid Rafi | never bought before; 20,000 udhaar on 20 Nov (14 days ago), nothing paid | NOT PAID | not listed (owed only 14 days) |
| Sajid Nawaz | owes 15,000 since 1 Oct; paid 1,000 on 25 Nov | not listed (paid 9 days ago) | not listed |
| Karim Bux | owes 9,000 since 15 Oct; last payment 10 Oct | NOT PAID | NOT PAID |

With A, Hamid (a new customer inside his normal credit term) is called a non-payer and dropped from "best customer"; with B, a customer
who bought on credit 29 days ago and paid nothing is still "fine". Claude's recommendation: **B** (a credit only 14 days old has not had
time to be unpaid), but it changes D49's words, so the owner decides. Whichever he picks becomes ONE function used by the not-paid list,
Follow-up and the ranking (pattern N5).

**Q2. "Sab se acha customer" (D57) — how much does paying on time weigh?** D57: goods bought this season AND paying on time. Built: rank
by sale value only, the not-paid (Q1) left out, each one's pace shown beside. Invented season, shop's usual pace 20 days:

| Customer | Bought this season | Pays back in (median) | Option 1 (built: value, late payers out) | Option 2 (value, but slower than 2× the shop's pace left out, like the Radar's red) |
|---|---|---|---|---|
| Tariq Mehmood | 180,000 | 45 days | 1st | left out |
| Imran Shah | 120,000 | 8 days | 2nd | 1st |
| Zahid Ali | 60,000 | 15 days | 3rd | 2nd |

Claude's recommendation: **Option 2** (it is what "paying on time" means and reuses the Radar's own threshold), but it is a new rule, so
the owner decides; until then the card keeps Option 1 and shows each one's pace.

## 8. Not done, with the reason

- Item 6 (LOW) — Latin spelling variants and a spelled-out acronym: "sulfur ka stock", "sulpher ka stock" (product saved "Sulphur") and
  "डीएपी का स्टॉक" (product "DAP") read the low-stock list. Inside this lock it could be built in `Hudhud.Form.sounds`/`bridges`, which
  today bridge only ACROSS scripts. Proposal (not built: it touches every name match of the book, and the measured sets must be
  re-run): (a) Latin↔Latin: when a said Latin word and a product's Latin word differ only by ph↔f, u↔e before a final r ("sulpher"),
  and are 5+ letters, compare their `spokenSpellings` folds (`NameSearch.fold` unchanged); (b) acronyms: a product name of 2-4 capital
  Latin letters ("DAP", "NPK", "SOP") is also matched by the letters' spoken names in Devanagari/Urdu (डी ए पी / डीएपी, ڈی اے پی) — a
  fixed table of the 26 letter names per script, only for all-capital names, never for ordinary words. Tests: each spelling against a
  product, and the 4,652 rows unchanged.
- A desktopTest card test for the cashier refusal of Cheque / Limit / Cheapest / leaves / staffMonth / the threshold count (real Room
  book, AnswerRanksBookTest pattern): not written in this run; the gate is `needsReports` + each card's `reports()`/`staff()` check,
  and HudhudRolesMatrixTest now asks each new kind for every role (CI).
- "kitne log udhaar lete hain" (how many take credit, a habit) still reads the total to get (rupees) as before; a count of credit
  customers in a span is a separate meaning (not decided).
- The cheque FORM prefill on the Khata mic (A3) is :app work.
