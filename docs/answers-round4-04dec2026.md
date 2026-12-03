# Hudhud round 4: the owner's own late payment, the quickest payer, D57, D59 and D61 (4 Dec 2026)

Status: PROPOSED (agent H2; not committed). Register rows BC-661..BC-670 (staged in /home/claude/work/h2-rows.tsv). The front-door
hook in Hudhud.kt (H1's file) is a separate patch the lead applies: /home/claude/work/h2-hudhud-patch.md. Every name and sentence
below is invented (lesson 80); no owner-set sentence is quoted.

## 0. Facts first

| Fact | HEAD b0c299e | This change (+ the hook) |
|---|---|---|
| Measured sets (owner_set, owner_1000, review_d, review_o, heldout: 4,652 rows) whose reading changed | - | 8, all owner_set/owner_1000 rows whose meaning D57/D59 decided (section 5); 0 in review_d, review_o, heldout |
| Owner Set (private, 440 labelled readings) hard zeros | 0 | 0 |
| New wrong side / amount / person | - | 0 |
| Planted mutants (VoiceQuestion, HudhudRanks, the hook) | - | 29 planted, 28 killed, 1 equivalent (section 6) |

## 1. What was wrong, by class

- **BC-661 the owner's own late payment.** "maine der se paise diye" answered the list of customers who pay late (D49); "maine Ali ko
  der se paise diye" that man's last payment to the shop (wrong side); "main der se paise deta hoon" was NOT_PAID inside VoiceQuestion
  itself. Now `VoiceQuestion.ownPaymentSaid`: the shop as the doer ("maine", "humne", "main ... hoon", "hum ... dete hain", "I", "we")
  + a word of lateness + a verb of paying, nobody else the doer, no "kaun/kis". The hook answers the named man's account (read-only)
  or "ji?", never a figure; with an amount it stays an entry (the shop gave). "der se dene wale" stays the not-paid list (pinned).
- **BC-662 card 33's trap.** "kaun sab se pehle paise deta hai" = the quickest payer (a habit: present-tense paying verb + first /
  quick / on time), never "who paid first today" (aaj/kal or a past "diye": the money in). Average days from each credit to the payment
  that cleared it (the Payment Radar's FIFO lots), over each customer's last 12 credits paid back; fewer than 3 is said as too few.
- **BC-663 D57 best customer.** Goods bought in the season (D51: Rabi 1 Oct-31 Mar, Kharif 1 Apr-30 Sep, dates named) by sale value,
  with every customer unpaid over 30 days left out and counted ("left out: N"); each row says his items and his pace.
- **BC-664** biggest buyer (sale value only), most items (sale value with the item count beside), most active (dealings, a cash sale's
  two lines once, an opening balance never) — each its own measure, never who owes most.
- **BC-665 D59.** One item ranks in its own unit (the product's unit, else the unit most of its lines are in), money beside; other
  units are said apart and never added. "udhaar" in the sentence counts credit only (what was not paid at once). "kis bande ne sab se
  zyada udhaar liya" = credit given in the period; "liya hua hai" (and "udhaar ... liya hai" with no days said, the owner's card 8) is
  the balance, who owes most. Every window word keeps its own days (aaj = today, kal = yesterday, is hafte, is mahine, pichle mahine);
  none or "is season" = this season.
- **BC-666..669 D61 counts.** "kitne udhaar wale / zero balance wale customer" are counts (Tally), never rupees; customers only
  (suppliers apart, the recycle bin not counted). "X kitni companiyon ka hai" = distinct Product.company among X's products in stock,
  "no company written: N" apart. "kitni dawaiyan" = products whose category or type is a pesticide (the dealer's own words:
  pesticide, insecticide, fungicide, herbicide, spray, dawai, کیڑے مار, कीटनाशक ...), "no category written: N" apart, in stock / out
  beside. "kitni cheezein / varieties" (Count PRODUCTS) now leads with what is in stock, the catalogue and the out-of-stock beside,
  a shelf in two units the book cannot convert said apart.
- **BC-667 (security, D46).** The customers' count card told a cashier how many customers owe; now only the total count is open, the
  owing / settled / paid-ahead lines and every ranking are behind REPORTS.
- **BC-670.** A first draft took "company ko kitni payment ki" and a dose ("spray mein kitni dawai dalni hai") as counts: the counted
  word must follow "kitni/kitne" straight away, people need a "wale" mark, a dose word refuses the pesticide count.

## 2. Files

- `VoiceQuestion.kt`: `ownPaymentSaid`/`ownLatePay`, `RankBy`/`Rank`/`rankOf`, `TallyOf`/`Tally`/`tallyOf`; classify returns no figure
  for the owner's own late payment and for a D61 count; `latePayers` excludes the owner's own.
- `HudhudRanks.kt` (new, pure, harness-tested): season, quickest, buyers, unpaidLong (D49), best, byItem, active, customerCounts,
  stockCounts, companies, pesticides.
- `AnswerFacts.kt`: `rank`, `tally` (REPORTS-gated where they hold shop figures), `count` CUSTOMERS/PRODUCTS as above.
- `KhataDao.kt`: one read-only `@Query` `customerSaleLinesBetween` (no existing read gives a customer sale's party id, its goods lines
  and what was paid at once under salesTotalBetween's rule; `khataSaleRowsBetween` has no party id and leaves ticket-backed sales out,
  `ledgerPointsOf` has no goods and keeps returns' refunds). ViewerDao delegates reads (`by real`); no write.
- `HudhudCoordinator.kt`: hudhud_rank_none is a no-record word; two tally lines are not outcomes.
- strings.xml x 9: 29 keys `hudhud_rank_*`, `hudhud_tally_*` (Sindhi, Bengali, Arabic, Farsi, Indonesian: native read wanted).
- Tests: `VoiceQuestionRoundFourTest` (harness), `AnswerRanksBookTest` (desktopTest, CI: real book, owner and cashier).

## 3. Honest limits (data the model cannot give, or not built)

- "kitne customers ka baqaya 10,000 se zyada hai" (a count above a threshold) is still read as the total to get (rupees). A count
  with a threshold is a new meaning; not built here (recommendation: Tally with a figure, the balance list filtered).
- "kitne log udhaar par hain" stays Figure:TO_GET as review_d holds it (no "wale" mark); D61 suggests a count: the lead's call.
- The pace is over the whole book's credits paid back (newest 12), not a season.
- D49 as built: a balance to get, owed without a break for over 30 days AND no payment in the last 30 days (D57's own words: "a balance
  unpaid for over 30 days"); a customer whose first credit is 5 days old is not "not paid".
- D57's "paying on time" is the D49 exclusion plus each one's pace shown beside; the order is by goods value.

## 4. Roles

Rank: GATED REPORTS (owner, manager; a cashier and a locked counter are told only that the owner sees it). Tally: the customers'
counts REPORTS, the goods' counts open like the Products page. Count(CUSTOMERS): the total open, the owing lines REPORTS.

## 5. Measured-set rows that change (the lead sets the gold)

L085 -> Rank:BEST:null; P038, K0168 -> Rank:MOST_CREDIT:TODAY; K0185 -> Rank:MOST_CREDIT:THIS_MONTH; K0196 -> Rank:MOST_CREDIT:null;
K0234 -> Rank:QUICKEST_PAYER:null; K0357, K0358 -> Rank:BIGGEST_BUYER:null. Old readings and reasons: the patch file, section 6.

## 6. Planted mutants

29 planted (scratch tree, H2's quick runner over the harness build; each restored): 28 killed. Survivor M02 (removing classify's
early "own late payment -> no figure" alone) is equivalent: `latePayers` holds the same guard; removing both (M02c) is killed.
The cashier gate in AnswerFacts is held by AnswerRanksBookTest (CI only, no Room here).
