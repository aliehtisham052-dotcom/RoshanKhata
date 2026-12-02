# WS5 guard tests: what each pins, and what proves it (2 Dec 2026)

Status: PROPOSED (not pushed; the owner's O7 "push yes" is the next step). Three new Kotlin test files only; no main source and no
existing test was changed. Path prefix below: `shared/src/desktopTest/kotlin/com/innovation313/roshankhata/data/`.
H = `shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/Hudhud.kt`, AB = `.../AnswerBook.kt`,
AF = `.../AnswerFacts.kt`, HC = `.../HudhudCoordinator.kt`.

Tags: **VERIFIED** = compiled and run here on 2 Dec 2026 with Gradle's own Kotlin compiler (lesson 93: the shared engine, the
stubs of `scripts/shared_harness`, JUnit 4.13.2), so the expected values are measured, not predicted. **ASSUMPTION** = read in the
code and copied from tests CI already runs, but not compiled here (Room and the desktop words need Gradle); CI is its first run.

## 0. Facts first

| Fact | Value | Tag |
|---|---|---|
| New files | 3: HudhudCasualNameTest.kt (9 tests), HudhudGroupGuardsTest.kt (12 tests), HudhudPartyBalanceGateTest.kt (7 tests) | VERIFIED (`grep -c "@Test"`) |
| Tests run here | 21 of 21 pass in HudhudCasualNameTest + HudhudGroupGuardsTest (`OK (21 tests)`, `/home/claude/work/ws5/run/tout.txt`) | VERIFIED |
| Not run here | HudhudPartyBalanceGateTest (7): needs Room (`DesktopDatabase.open`) and the desktop words (`HudhudRolesEnv`) | ASSUMPTION until CI |
| Planted bugs run here | 2, one per run, on a COPY of Hudhud.kt (the repository file was never changed): both caught | VERIFIED (section 4) |
| @Ignore convention | none in desktopTest or jvmSharedTest (grep, 2 Dec 2026), so known gaps are PINNED (assert today's wrong reading), not skipped | VERIFIED |
| Sense model | each pure test sets `HudhudSense.use(HudhudModelTest.shippedModel())` in `init`, as HudhudNameWordsTest does, so the result does not depend on test order | VERIFIED (same pattern as an existing CI test) |

## 1. HudhudCasualNameTest (the casual-talk hard-zero class; pure `Hudhud.understand`)

Book: Yar Test, Ustad Test, Dost Test, Jan Test, Sahib Test, Ali Raza, Ali Khan, Bashir Ahmad (invented). Language `ur-Latn`.

| Test | Pins | Code line | Today | Tag |
|---|---|---|---|---|
| small talk with a call word stays talk... | 28 sentences (HOW_ARE_YOU, FINE, THANKS, BYE, PRAISE) stay `Chat` | `talk(whole)` H:2501, H:4926-4927; FILLER H:5051-5053 | correct | VERIFIED |
| a call word alone ... is an address | 6 sentences -> `Chat(ADDRESS)` | H:2505-2508 | correct | VERIFIED |
| the man named in full ... stays the man | 11 controls: full names -> that man; "ustad/yaar ka number" -> that man (by design, as HudhudNameWordsTest pins "dost ka number"); call word + shop question -> the shop's figure | `whoIsNamed` H:4036-4053 | correct (by design) | VERIFIED |
| KNOWN GAP G1 | 8 sentences ("kya scene hai yaar/dost/jaan", "aur dost, kya scene hai", "salaam yaar/dost/jaan/sahib") open the man named by the word | H:2633 after loose name H:4041-4053, CALLS_AS_NAMES H:5231-5240 | **WRONG (hard zero)**, pinned | VERIFIED |
| KNOWN GAP G2 | 6 sentences with "ustad" ("shukriya/thanks/wah/salaam ustad", "kya scene hai ustad", "aur ustad, kya scene hai") open Ustad Test | "ustad" not in FILLER H:5051-5053 | **WRONG (hard zero)**, pinned | VERIFIED |
| KNOWN GAP G5 | "yaar bas theek hoon" opens Bashir Ahmad ("bas" begins "Bashir") | `namedIn` H:5169-5173; `shortOrdinaryPrefix` H:3994-3997 | **WRONG (hard zero)**, pinned. NEW instance: not in docs/casual-talk-gap.md | VERIFIED |
| the same short word without the call word is talk | "bas theek hoon" -> HOW_ARE_YOU (G5's control) | | correct | VERIFIED |
| in a book with nobody named by the call words... | the 14 gap sentences open nobody in a book without such names; "salaam ustad" -> Salaam, "shukriya ustad" -> THANKS, "wah ustad" -> PRAISE | | correct; shows the gap is the book's names | VERIFIED |
| KNOWN GAP G1 - with no name to collide | "kya scene hai (yaar)" -> `Guessed(Status(LOW_STOCK))` | phrase gap, trace point D | **WRONG (medium)**, pinned | VERIFIED |

How a known gap flips: when the front door (or any fix) makes the sentence talk, its assertion fails on purpose with
"readings that changed ... expected Parties(ids=[2]), read Chat(...)". Move the sentence into the talk table and delete it from
the gap test. Proven with planted bug M1 (section 4).

## 2. HudhudGroupGuardsTest (guards per entity group; pure `Hudhud.understand` + `HudhudCoordinator.outcomeOf`)

Book: Ali Raza, Ali Khan, Bashir Ahmad; goods Urea, DAP Fertiliser, DAP Special (invented). Ids compared sorted (a choice's order
is the name search's).

| Test | Pins | Code line | Tag |
|---|---|---|---|
| person - a first name two customers share is a choice of both | balance, hisaab, phone, limit, note, when-pays: both ids | `resolveNames` H:4308-4317 | VERIFIED |
| person - the full name, or a part only one man has | 8 sentences -> one id | same | VERIFIED |
| person - a fact asked of nobody asks whose | "number batao" -> `NeedName(PHONE)`, Coordinator CLARIFY "whose" | HC:100 | VERIFIED |
| product - a word two products share is a choice of both | price, stock, sold (THIS_MONTH), suppliers -> both ids | goods name search | VERIFIED |
| product - the full name, or a product alone in its word | 7 sentences -> one id | same | VERIFIED |
| product - a price asked of no product | "qeemat batao", "rate batao", "qeemat kya hai" -> `Unknown`, REFUSE "not_understood"; "stock batao" -> low-stock list | HC:109 | VERIFIED (a NeedGoods ask-back would be kinder: proposal, not today) |
| amount - a shared first name in an entry keeps both men | "Ali ko 500 diye", "Ali 500" -> Entry with both ids | H:2531-2532 `partiesOf` | VERIFIED |
| amount - spoken figures, a day and two entries | "paanch sau" = 500, "kal" = daysBack 1, two entries split with their own sides | H:2526-2532, `twoEntries` | VERIFIED |
| amount - money denied or still owed is the account | "ne 500 nahi diye", "se 500 lene hain", "ke 500 ka kya bana" -> `Parties`, never Entry | H:2526-2527 `moneyNotMoved`; `shapeAsked` H:569-580 | VERIFIED |
| amount - an amount asked after with nobody | "500 ka kya bana", "kitna qarz baqi hai" -> D15 side question, CLARIFY "side" | `SIDE_QUESTION` H:538-540; HC:96 | VERIFIED |
| amount - side but no name / bare amount | "500 diye" -> Entry on nobody; "500", "500 rupay" -> Unknown | | VERIFIED |
| amount - PINNED, NOT JUDGED - a name and an amount with no verb | "Ali Raza 500", "Bashir 500" -> Entry **I gave** | the sense's label picks the side when a name is said and the side is not (H:2385-2400, BC-037/T11) | VERIFIED; by design; **open question for the owner** (section 5) |

## 3. HudhudPartyBalanceGateTest (the permission gate per meaning; `AnswerBook.answer` over a real temporary book)

Copied from HudhudNoDataTest (setup, clock, env, coordinator call) and HudhudRolesMatrixTest / TieGoodsGateTest (roles, seed).

| Test | Pins | Code line | Tag |
|---|---|---|---|
| everyGatedMeaningRefusesACashierWithTheOwnerOnlyWords | 18 asks for 16 meanings (sales_period x2, profit, to_get, to_give, who_owes_most, who_owes_least, not_paid, expiring, likely_payers, party_when_pays, collected, drawer, activity, cashbook_today, goods_suppliers, goods_sold, staff_salary): lines are exactly the refusal words, no figure, no rows, not money, Coordinator REFUSE "role" | AB:706-707, 795-796, 996-997, 1262-1264; AF:1223, 1169, 1333, 388, 442, 1121 | ASSUMPTION (CI) |
| theOwnersOwnStaffFactsRefuseAManagerTooAndOnlyThose | a manager: staff_salary refused with `hudhud_owner_only_exact`; no REPORTS meaning refused | AF:43-44, 1121; AG:24-26 | ASSUMPTION (CI) |
| theOwnerIsRefusedNoneOfThem | the control: the owner is refused none of the 18 | | ASSUMPTION (CI) |
| aCashierAskingTodaysSaleIsToldHisOwnNotRefused | sales_today is answered (his own tickets), not refused | AB:704-705 | ASSUMPTION (CI) |
| theBookSummaryKeepsItsTotalsFromACashier | partial gate: book_summary answers a cashier without the to-get/to-give lines; the owner has both (control) | AF:1109-1110 | ASSUMPTION (CI) |
| partyBalanceIsUngatedTodayACashierHearsOneCustomersBalance | **passes today, flips with O3**: a cashier is told one customer's balance and side, the same card as the owner's; Coordinator ACCEPT | AB:1187-1203 (no gate) | ASSUMPTION (CI) |
| aChoiceOfTwoPeopleShowsEachBalanceToACashierToday | **passes today, flips with O3**: a choice of two (for a balance AND for a phone number) shows each one's balance to a cashier; the Coordinator counts the choice card as ACCEPT, not CLARIFY | AB:1055-1063; AF:102; HC:140-147 | ASSUMPTION (CI) |

Every call in this file is one an existing CI-green test already makes with the same argument types (listed with file:line in the
file's header). The asks are all in HudhudRolesMatrixTest's list, so their owner, manager and cashier paths already ran on CI
without an exception; what is new is the assertion (the exact refusal line and the Coordinator's verdict).

## 4. What proves them

1. **CI compile** of all three files in `:shared:desktopTest` (the first compile of HudhudPartyBalanceGateTest anywhere).
2. **One planted bug per run** (the review rule, parallel plan s.6 point 7). Run here on a copy of Hudhud.kt only
   (`/home/claude/work/ws5/mut.sh`, the repository file untouched):
   - **M1** "ustad" added to FILLER (H:5052): KILLED. HudhudCasualNameTest fails twice: the G2 gap test ("shukriya ustad"
     expected `Parties([2])`, read `Chat(THANKS)`; "thanks ustad", "wah ustad" likewise) and the talk table ("ustad theek ho"
     read FINE instead of HOW_ARE_YOU). Shows the known-gap pins flip as designed. VERIFIED.
   - **M2** the denial guard dropped (H:2526, `|| VoiceQuestion.moneyNotMoved(heard)` removed): KILLED by "amount - money denied
     or still owed": "Ali Raza ne 500 nahi diye" read `Entry 500 got [6]` — a draft with the WRONG SIDE, a hard zero. VERIFIED.
   - To plant on CI for the gate file (not run here): **M3** `AnswerGate.reports()` returns true (AG:24): expect
     everyGatedMeaningRefusesACashierWithTheOwnerOnlyWords to fail for 17 asks (all but staff_salary) and
     theBookSummaryKeepsItsTotalsFromACashier to fail. **M4** add `if (!AnswerGate.reports()) return AnswerFacts.ownerOnly(context,
     p.name)` at the top of `named`'s single-party branch (AB:1190-1199): expect partyBalanceIsUngatedToday... to fail (this is what
     O3 would do on purpose). ASSUMPTION until run.

## 5. Findings for the owner (from the measurements)

1. **New G5 instance (hard zero):** "yaar bas theek hoon" opens a customer whose name begins "Bas..." (Bashir). "bas" is three
   letters, so it is not the 5+ letter case of docs/casual-talk-gap.md G5 but the same class. VERIFIED.
2. **"salaam <call word>" (hard zero):** "salaam yaar/dost/jaan/sahib/ustad" opens the man named by the word, although
   "shukriya yaar" and "salaam" alone are read right. Belongs to G1/G2. VERIFIED.
3. **A name and an amount with no verb is drafted as "I gave"** ("Ali Raza 500", "Bashir 500"). This is by design (H:2385-2400,
   audit BC-037 / T11): with a person named, the draft takes the side of the SENSE's label (`label == "entry_gave"`) and the owner
   sees it before Save. Consequence for the training programme: **a retrained model decides the side of these drafts** — the one
   place found where a learnt meaning, not a rule, picks the side. The pin catches a flip. Owner question: keep (today), or ask
   "diye ya liye?" first as D15 does for a figure. VERIFIED behaviour and code line.
4. **A price asked of no product is "not understood"**, not "which item?" (NeedGoods). Safe (no product guessed), less helpful.
5. **The Coordinator counts a choice of two people as ACCEPT**, not CLARIFY (rows and no figure). An evaluator reading the
   Coordinator's outcome does not see these ask-backs (relevant to WS6/WS9). ASSUMPTION until the gate file runs on CI (the
   code path is read at HC:140-147).
6. **O3 is wider than one card:** a cashier also sees both balances on the choice card of a shared first name, even when he asked
   for a phone number (AF:102 -> AB:1055). VERIFIED in code; the test runs on CI.
7. M2 showed that without the denial guard "nahi diye" becomes a **"got"** entry (wrong side), so that guard carries a hard zero.

## 6. Proposed bug-class rows

`/home/claude/work/ws5-bugclass-rows.tsv` (8 columns as docs/bug-classes.tsv; ids BC-NEW-WS5-n for WS0 to number).
