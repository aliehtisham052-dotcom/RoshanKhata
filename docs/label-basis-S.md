# Label basis, group S (shop money figures): 9 meanings (1 Dec 2026, WS2)

Status: PROPOSED (docs only). Nothing here labels, trains or changes a bank row. Workstream WS2 of
`docs/archive/parallel-plan-all-meanings-01dec2026.md` (D41). Tags: VERIFIED (command or file:line) or ASSUMPTION. Every example
sentence is INVENTED (Claude-written, `claude-input`), never training or exam data. `H`, `AB`, `AF` as in `docs/label-basis-P.md`.

## 0. Facts this rests on

The common facts (who wrote the labels: Claude, `scripts/gen_hudhud_bank.py` lines 3-4; bank 13,374 rows; the engine's rule
reader `labelOf` H:2212-2314 and dispatch H:2339-2436; D34 covers only the four money meanings; the rule of three, 3/n, from
`docs/test-a-quota-and-evaluator-30nov2026.md` lines 34 and 181, not from the g0 report) are stated and verified in
`docs/label-basis-P.md` section 0. Group S facts:

| Fact | Value | Source |
|---|---|---|
| Group S rows | 1,859 all languages; 414 ur-Latn or en; 1,445 other seven | VERIFIED C3 of label-basis-P |
| Risk | class B for all nine: each figure passes a Kotlin permission gate (AB:706 `AnswerGate.reports()`, cashier's own sales AB:704-705) | VERIFIED AB:702-708 (read 1 Dec) |
| A wrong S label does not leak by itself | it sends the question to another answer that still asks the gate | ASSUMPTION carried from the skill map section 2 point 6 (true for each path listed there; not proved for every path) |
| Money-rule boundary | 25 S rows (ur-Latn/en) are read by the money-direction rules as an M meaning: collected 18, today_summary 2, book_summary 2, returns_today 2, cashbook_today 1 | VERIFIED C4 of label-basis-P |

## 1. The meanings, their basis and rows

| # | meaning | dispatch | rows all / ur-Latn+en / other 7 | money rule fires | basis |
|---|---|---|---|---|---|
| 17 | today_summary | H:2356 | 207 / 46 / 161 | 2 | R+Hm |
| 18 | sales_today | H:2357 | 206 / 46 / 160 | 0 | R+Hm |
| 19 | sales_period | H:2358 | 207 / 46 / 161 | 0 | R+Hm |
| 20 | profit | H:2359 | 207 / 46 / 161 | 0 | R+Hm |
| 26 | collected | H:2367 | 207 / 46 / 161 | 18 | R+Hm |
| 27 | drawer | H:2368 | 207 / 46 / 161 | 0 | R+Hm |
| 59 | book_summary | H:2430 | 207 / 46 / 161 | 2 | R+Hm |
| 60 | cashbook_today | H:2431 | 206 / 46 / 160 | 1 | R+Hm |
| 61 | returns_today | H:2432 | 205 / 46 / 159 | 2 | R+Hm |
| | **total** | | **1,859 / 414 / 1,445** | **25** | |

R+OW not chosen (the engine proposes in all nine languages; OW adds a second machine guess, not a human). Plain R (no human)
not chosen: every S figure is money behind a gate, and two of the nine (sales_today/sales_period) are separated only by a
date window the label schema does not yet hold (WS6, D40 line 49) - ASSUMPTION that a sample is the least that is honest.

## 2. The rule per meaning

Engine proposal = `labelOf(C0 reading)` with the sense off (H:1121). Note `labelOf(Ask.Period)` already splits by window:
TODAY -> sales_today, any other window -> sales_period, PROFIT -> profit (VERIFIED H:2251).

| meaning | decides | invented yes | invented no (what it is) |
|---|---|---|---|
| today_summary | today + the whole day in one ("aaj ka khulasa, aaj ki report, aaj ka hisaab") with no single measure | "aaj ka poora khulasa batao" | "aaj kya kya hua" (activity, group K; the engine treats these two as close, HudhudSenseTest.kt line 59) |
| sales_today | sale word ("sale, bikri, becha") + today or no day | "aaj kitni sale hui" | "kal kitni sale hui" (sales_period) |
| sales_period | sale word + a day or span other than today ("kal, is hafte, is mahine, pichle 3 din") | "is mahine ki bikri" | "is mahine Bilal ne kitna khareeda" (a person: P/K) |
| profit | "munafa, nafa, profit, bachat" | "is mahine kitna munafa hua" | "kamai" alone: sales or profit? -> human (word trap) |
| collected | money that CAME IN, past, no person ("wasool hue, collect hua, kitne paise aaye") + optional window | "aaj kitne paise wasool hue" | "kitna wasool karna hai" (to_get, future ask); "Bilal se 300 wasool hue" (entry_got: a person + figure). 18 bank rows of this meaning trip the money rule (C4) |
| drawer | cash in hand now ("galle mein kitne, drawer, naqd kitna hai") | "galle mein kitne paise hain" | "cashbook mein aaj kya likha" (cashbook_today) |
| book_summary | the whole book's get and give together ("khate ka khulasa, total lena dena dono") | "poore khate ka khulasa" | "kul kitna lena hai" (to_get, one side only) |
| cashbook_today | the cashbook page ("cashbook, cash book") + optional window | "aaj ki cashbook dikhao" | "galle mein kitne" (drawer) |
| returns_today | goods came BACK ("wapsi, return, maal wapas aaya") + optional window | "aaj kitna maal wapas aaya" | "Bilal ne 300 wapas kiye" (money back from a person: entry_got by D34 rule 4 family "wapas") |

Python rule: not added for S. The two splits that decide S (window today vs other; past "came in" vs future "to collect")
are the engine's `VoiceQuestion.windowOf` and status reading; a Python copy would be a second Claude rule, while the
engine proposal is already the rule the app runs (ASSUMPTION: Claude's judgement of value). `cashbook_today` and
`returns_today` have a single page noun (HudhudMind C.CASHBOOK, C.RETURN) but each competes with non-noun neighbours
(drawer, entry_got), so a noun-only cluster would not separate them; left out of the neighbour check on purpose.

## 3. Human check size (class B)

- 100% of: every row where the engine's proposal differs from the bank label or is empty; the 25 money-boundary rows;
  every row carrying a trap word ("kamai", "wapas", "hisaab" without a measure).
- Plus a seeded random sample of 150 of the remaining AGREE rows (at least 10 per meaning; the seed is written on the sheet
  so anyone can redraw it). Rule of three: 0 wrong in 150 bounds the AGREE error rate at 3/150 = 2.0% for the group (95%).
  Per meaning, 10 rows only bound it at 30%: the sample is a group check, not a per-meaning proof (stated, not hidden).
- Escalation: one wrong row in the sample -> that meaning's AGREE rows are all read (100%).
- Size: 150 + 25 + the non-AGREE count, which is unknown until the engine proposal runs (needs a Kotlin test: section 8).

## 4. Disagreement rule

Same as `docs/label-basis-P.md` section 4: the human wins; unsure -> CLARIFY (`ambiguity` != NONE, D31(1)); not shop talk or
broken -> out of the pool; a row read as an M meaning leaves S and is not moved to M by this check (M only under D34); the
row records `label=human`, or `label=rule` only where the owner said yes to the rule line and the row was AGREE (and, if
sampled, confirmed).

## 5. What the owner reads and says yes to

| # | Item | Effort | Rows |
|---|---|---|---|
| S-1 | The 9 rule lines (Roman Urdu, section 7) | about 5 minutes | the rule for 414 rows |
| S-2 | today_summary vs activity, sales_today vs sales_period: keep apart (recommended: the answers differ) | two yes/no | 92 + 92 rows |
| S-3 | Trap words: what "kamai" means in his shop (sale or profit) | one answer | unknown until listed |
| S-4 | The 25 boundary rows + the sample of 150 + the non-AGREE rows | about 15-20 minutes for 175 rows (ASSUMPTION, the 182-rows-in-15-minutes pace) + the non-AGREE rows | 175 + n |
| S-5 | Readers for the other seven languages (shared with P-6) | names | 1,445 |

## 6. What stays C0

- The 1,445 rows of the other seven languages until a reader of each checks the same sample (the engine proposes; no human).
- Whatever the labels, S is answered by C0 until S1 (scope, outside the Fin answer) and S6 (permission suites per class B
  meaning) are green.
- No meaning of S lacks a rule entirely; none is "H only".

## 7. Owner readout (Roman Urdu)

1. "aaj ki sale" = sales_today; "kal / is mahine ki sale" = sales_period.
2. "munafa / nafa" = profit. "kamai" aap ki dukaan mein sale hai ya munafa? (S-3)
3. "aaj kitne paise wasool hue" (aa chuke) = collected; "kitna wasool karna hai" (aana baqi) = to_get.
4. "galle mein kitne paise" = drawer; "aaj ki cashbook" = cashbook_today.
5. "poore khate ka khulasa" (lena aur dena dono) = book_summary; "aaj ka khulasa" = today_summary.
6. "aaj kitna maal wapas aaya" = returns_today; "Bilal ne 300 wapas kiye" = paise mile (entry_got).

## 8. Commands, and the one tool still missing

- Counts: C1-C4 of `docs/label-basis-P.md` section 8 (same scripts; group S rows summed from C3's per-meaning lines).
- Missing tool (proposed, not built: Kotlin tests belong to WS5 / the integrator): a JVM test that, for each bank row, fills
  `{NAME}`/`{ITEM}` as `HudhudSenseTest.filled` does, runs `Hudhud.understand` with the sense not ready, and writes
  `label<TAB>labelOf<TAB>sentence` to a file OUTSIDE the repo. That file is the "R" proposal for S, K, I, T and P. It runs only
  after G0 (plan section 2: the relabel run is an after-G0 product) and needs CI (no local Gradle).
