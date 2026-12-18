# KindDecision, TurnFrame and ConversationState: the contract (Marhala 3 design)

Status: section 1 (KindDecision, the gate) and rule S3 (detours keep `about`) IMPLEMENTED 14 Dec 2026 on branch `m3-gate`
(`HudhudKind.kt`; owner decisions O1, O2 (chip only), O3, O4, O5, O8 in force). Deviations, each deliberate: no kind model, so
no rule fired = today's path (FC2's ABSTAIN-on-no-model deferred, it would block the verified path); data kinds proved by a rule
pass every reading unchanged (stop-only 1.8; the LOOKUP/ENTRY narrowing waits for the model); MEANING also takes a help page;
FC4 (a name alone -> ABSTAIN), FC10 (a grant through `AnswerBook.answer`), the `offers` state field (S6), the TurnFrame (section
2) and the rest of section 3 are NOT built. Marhala 6 (14 Dec 2026, branch `m6-dialogue`): the multi-turn tests of 4.2 that the built
state can hold are scenario data (`scripts/experiments/dialogue/scenarios.tsv`, `variants.tsv`; T/HudhudDialogueScenarioTest.kt;
report `scripts/hudhud_dialogue_metrics.sh`): E1 (a day or a month after "nahi" changes only the span, BC-952), E2's counter-case
("nahi, bank" with no method asked touches no draft), E4-E7, E8-E10's state half, and the answers to a firm question asked back
(which man, one sum or two, which way, which kind; BC-951). NOT built, so not tested: `offers` (E3, E8's "haan", tests 35, 45),
`evidence` (44), slot origins (43), the draft's METHOD slot (E2's fill, O6). Was: PROPOSED (a design document; no Kotlin changed). Written 14 Dec 2026 on branch `m3-contract` (from `kmp-desktop-16` at
27d9f0a). It extends `docs/frontdoor-kind-spec.md` (WS1, PROPOSED) and builds on the dialogue work of Marhala 6/7
(`HudhudDialogue.kt`) in place. No new engine.

Conventions.
- Paths without a folder are under `shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/`. Short forms:
  **H** = `Hudhud.kt`, **HD** = `HudhudDialogue.kt`, **HC** = `HudhudCoordinator.kt`, **HCe** = `HudhudCertainty.kt`,
  **AB** = `AnswerBook.kt`, **AC** = `AnswerCard.kt`, **HK** = `HudhudKnowledge.kt`. Test paths: **T/** =
  `shared/src/jvmSharedTest/kotlin/com/innovation313/roshankhata/data/`, **DT/** = `shared/src/desktopTest/kotlin/com/innovation313/roshankhata/data/`.
- Every statement about existing behaviour carries file:line, read on 14 Dec 2026 at 27d9f0a (tag VERIFIED by being cited).
  Anything not read or not run is tagged **UNVERIFIED**. Design choices are tagged **DESIGN**. Items the owner must decide are
  tagged **OWNER**.
- Every name in this file is invented. Every example sentence is invented (`claude-input`), for illustration only; none may be
  copied into a training row, a stress set or an exam (D25), and none was checked against a protected set (none was opened).
- No test was run for this document (no Gradle cache in this workspace). Behaviour of a sentence through the engine is
  therefore either the main session's measurement of 14 Dec 2026 (quoted as such) or UNVERIFIED.

---

## 0. Facts first

| # | Fact | Where |
|---|---|---|
| F1 | The public entry `understand(heard, …)` does three things before the per-sentence reader: a length guard returns `Ask.Unknown`, an apology prefix is removed, and the Hindi plain-word name path (`plainWordNamed`) reads a masked sentence and then puts the man back in with `withMan` | H:632, H:634, H:635-638 |
| F2 | `understandOne` builds `clean` (`withoutSelf` → `salaamHeadRead` → `withoutCorrectedName` → `withoutPoliteFrame`), then runs `ownerOfAsked` at H:657 as its FIRST reader. No reader decides the kind of sentence before this point | H:651, H:657 |
| F3 | After `ownerOfAsked`: `companyOwners`, `abilitiesAsked`, the "kuch" rule, `namedScreen`, `namedMode`, `mistakeReported`, then `readsInOrder` → `safeDraft` → `makerOnlyBySaying` | H:658-678 |
| F4 | `readsInOrder` calls the PUBLIC `understand` recursively twice (a superlative frame with one man held out; the staff-pay other half) | H:690, H:699 |
| F5 | `byRules` runs the strict readers first (knowledge/limits, story, why, advice, more-credit, everyday), then how-to pages, small talk, faith, `aboutHim`, the entry parser, the name search (`whoIsNamed`) | H:5792-5890 |
| F6 | A named person with no facet, no figure and no span becomes his balance: `return Ask.Parties(named)` | H:5981 (the old spec's H:2633) |
| F7 | A per-sentence "kind" object already exists but only for the name search: `SentenceKind(said, mind)` with `about` (asks of somebody) and `onlyTalk` | H:7518-7522, used at H:5889-5890 |
| F8 | The polite-frame stripper takes off an opener (`kya aap`, `kya tum`, `please`, `can you`, …) and a closer (`bata sakte hain`, `kar sakte ho`, `dikha dein`, …) and keeps the remainder only if it names a book customer/product, holds a digit, or has 3+ words; otherwise the sentence is left whole, so "Kya aap udhaar likh sakte hain" stays the abilities question | H:9150-9181, openers H:9186-9188, closers H:9191-9195 |
| F9 | The closer list has NO `dekh sakte ho` / `dekh sakte hain` | H:9191-9195 |
| F10 | "Said to you" capability: `"Malik kya kar sakte ho"` is `Ask.Abilities` even with a customer Malik; a third-person singular with a whole name (`"Kuchi Khan kya kar sakta hai"`) stays his account (BC-879, owner-approved behaviour) | T/HudhudAbilitiesSaidToYouTest.kt:23-33 |
| F11 | The sense may turn a named person into something else only at p >= `SENSE_CERTAIN` = 0.92 | H:5027 |
| F12 | `Unsure` has one value, `SIDE` | H:416 |
| F13 | Seven outcomes; `DidYouMean` with `unsure != null` is CLARIFY with the reason `unsure.name.lowercase()` | HC:32, HC:104-108 |
| F14 | Talk state today: `State(book, who, at, about, pending, last)`; 10-minute timeout; a new talk on another book, another `who`, a quiet gap > 10 min or a clock gone back | HD:24, HD:32-39, HD:58-59 |
| F15 | `after`: voice/look changes keep the talk; greeting/goodbye ends it; a matter of faith is a detour (pending cleared, `about` kept); otherwise `about` is replaced when the reading `carries`, `pending` = what this answer asked back, `last` = this reading | HD:66-77, HD:84-88, HD:91-92, HD:95-101 |
| F16 | The dialogue reader runs BEFORE `Hudhud.understand`: yes/no/ordinal to `pending`, cancel, correction of `last`, a name given to `pending`, "and <name>?" | HD:108-115, HD:124-148 |
| F17 | "haan" picks a guess or the first safe meaning; to a choice of people, a side or "whose?" it asks the same question again; never a write | HD:174-179, HD:187-194 |
| F18 | A correction ("nahi, …") changes only a person or a product; anything else after "nahi" is not a correction and the whole sentence is read on its own with `about` as `before` | HD:211-254 (comment HD:251-253) |
| F19 | The dialogue helpers call the public `Hudhud.understand` on FRAGMENTS to find people or goods | HD:243, HD:264, HD:295, HD:303 |
| F20 | The ASR n-best loop skips a `DidYouMean` or `Guessed` reading and takes the first later candidate that is neither (since BC-943, 14 Dec 2026: a `DidYouMean` whose `unsure` is `PERSON`, `AMOUNT` or `SIDE` is a firm reading and is taken like one read outright; only a plain choice, `unsure` null, or a `Guessed` is skipped; `KIND` is held as in 1.2 item 3) | H:600-614 (skip at H:607-610) |
| F21 | `AnswerBook.answer` takes only the typed `Ask` (no raw text) and passes it through one door, `Hudhud.keepWithinReach`, before reading the book | AB:171-176 |
| F22 | `AnswerBook.chipsFor` takes the raw `heard` and, for `Unknown` or a guess, calls `Hudhud.suggest(heard, names, …)` again with the whole book | AB:1577-1585, H:5454 |
| F23 | `HudhudCertainty.of(…, withSense = true)` re-reads the raw `heard` through `Hudhud.bySense(heard, names, …)` (read-only score) | HCe:59-61 |
| F24 | Entry asks carry amount, side, ids, name words, day, suppliers flag, goods words, rate flag; NO payment method | H:63-87 |
| F25 | The book's payment methods are `cash`, `bank`, `cheque`, `online`, `wallet`; a transaction row has `paymentMethod: String?` | Entities.kt:116-124, Entities.kt:279 |
| F26 | Knowledge atoms have two states only: reviewed (`VERIFIED`) or `pending` (`GENERAL_GUIDANCE`). There is no `ACTIVE` state anywhere in the engine (grep for `ACTIVE` in `Hudhud*.kt`: 0 hits) | HK:25-36, HK:65-69 |
| F27 | `KhataDao` is an interface, so a forbidding/recording wrapper can be made by delegation. No forbidden-DAO test exists (grep for "forbidden" in the test trees: 0 hits) | KhataDao.kt:12 |
| F28 | The kind scorer accepts exactly four columns and the nine old kinds; it fails a run on any WRONG KIND USED DATA | `scripts/hudhud_frontdoor_stress.py` docstring lines 5-38 |
| F29 | Main session measurement, 14 Dec 2026 (not re-run here): on an invented book (Danish, Barkat, Rehmat, Bahar, Iqbal, Insaf, Nasib, Khushi, Raja), 16 of 29 sentences that must not touch an account opened one; "cash flow kya hota hai" → `Ask.Drawer` | main session |

---

## 1. KindDecision

### 1.1 The type (DESIGN)

```
KindDecision(
  kind: Kind,                     // one of the 12 below
  confidence: Double,             // 0..1; 1.0 for a hard rule; the calibrated top-kind share for the model
  margin: Double,                 // top minus second (model only; 1.0 for a hard rule)
  clauseCount: Int,               // clauses the sentence was split into (>= 1)
  clauseKinds: List<Kind>,        // one per clause, in order (size == clauseCount)
  allowedCapabilities: Set<Cap>,  // from the table in 1.5, never computed any other way
  reasonCode: Reason,             // why this kind (1.4)
  modelVersion: String,           // "rules-<n>" or "rules-<n>+kind-<sha12>"; ties to the shipped model manifest
  maskedNames: Int                // how many whole book names / products were masked for the decision (0..n); for the CLARIFY offer only
)
```

`Kind` = LOOKUP, PARTY_DETAIL, ADVICE, ENTRY, APP_HELP, ABOUT_SELF, TALK, OFF_BOOK, MEANING, BUSINESS_KNOWLEDGE, CAPABILITY,
ABSTAIN (the owner's 9 + 3).

`Cap` (capabilities a reading may use; DESIGN):

| Cap | What it allows |
|---|---|
| NAME_SEARCH | look up customers, suppliers, staff by the words said (`namedIn`, `whoIsNamed`, `wholeNamesIn`, `plainWordNamed`, the sense's name slot) |
| PRODUCT_SEARCH | look up products by the words said |
| LEDGER_READ | any reading that `AnswerBook` answers from Room (figures, lists, a party's facts, cheques, stock…) |
| AMOUNT_READ | take a number said as money (entry parser, bare-amount side question) |
| DRAFT | open a filled form the owner saves (Entry, Entries, CallMe offer) |
| KNOWLEDGE_CARD | show a knowledge atom that is ACTIVE (1.6) or a worked figure from the sentence's own numbers (`KnowKind.CALCULATED`) |
| HELP_PAGE | show an app help page (`Ask.Help`) |
| CAPABILITY_TABLE | the abilities list (`Ask.Abilities`) and the fixed capability matrix (1.7) |
| TEMPLATE | a fixed reply with no book data (`Ask.Chat`, `Ask.About`, `Ask.OffTopic(GENERAL)`, `Ask.NoHistory`, salaam, hello) |
| CALCULATOR | `Ask.OffTopic(SUM)`: numbers only, never a name or a product (frontdoor spec section 3 exception; OWNER) |
| CLARIFY | ask back (`DidYouMean(unsure = …)`, `NeedName`, `NeedGoods`, `SpanLimit`) |

### 1.2 Where it is made: the exact insertion point

**Primary point: inside `understandOne`, after H:652 (`val st = asRead(staff)`) and before H:657 (`ownerOfAsked`).** At that
point the engine has `heard` (after the apology prefix, H:634), `clean` (H:651), and the book lists read as the sentence is read
(`n`, `g`, `st`, H:649-652). Nothing has yet looked a name up, and no reader has returned.

```
H:648  HudhudSenseState.check()
H:649  val n = asRead(names)
H:650  val g = asRead(goods)
H:651  val clean = withoutPoliteFrame(withoutCorrectedName(salaamHeadRead(withoutSelf(heard)), n), n, g)
H:652  val st = asRead(staff)
  >>>  val kd = decided ?: HudhudKind.decide(heard, clean, n, g, st, before)       // NEW
  >>>  val grant = HudhudKind.grant(kd)                                            // NEW
  >>>  if (Kind not in DATA_KINDS) return HudhudKind.answerBlocked(kd, grant, clean, n, g, st, topics, language)   // NEW
H:657  ownerOfAsked(clean, n + g)?.let { return it }
...
H:678  return makerOnlyBySaying(...)   →   wrapped: return HudhudKind.admit(kd, grant, made)   // NEW output check
```

`DATA_KINDS` = {LOOKUP, PARTY_DETAIL, ADVICE, ENTRY}. For a data kind the existing lines H:657-678 run unchanged; only the
output check is added. This keeps every verified path byte-for-byte as it is (stop-only, 1.8).

Why the gate must see BOTH `heard` and `clean`: `withoutPoliteFrame` (H:651, F8) has already removed the opener and the closer
from `clean`. The frame is the evidence that tells a polite request from a capability question (1.7), so the gate reads the
frame from `heard` and the task from `clean`.

**Three more places the same decision must reach** (each found in the code; each is a way round a gate placed only at H:653):

1. **The plain-word path, H:635-638.** `understandOne(masked, …)` is called with the man's word replaced, then
   `withMan(a, id)` (H:8472-8479) turns `NeedName`/`Parties` back into `Parties(listOf(id))`. A gate inside `understandOne`
   would decide on the masked text and then `withMan` would add a man after it. Rule: `understand` (H:624) makes the
   KindDecision ONCE on the post-apology `heard`, passes it down as `decided`, and calls `admit(kd, grant, …)` on the value
   returned at H:637 and at H:639. `admit` is idempotent.
2. **The recursive calls, H:690 and H:699, and the dialogue helpers HD:243, HD:264, HD:295, HD:303** (F4, F19). They call the
   PUBLIC `understand` on a part of the sentence or on a fragment ("Ali Hassan" given to "whose?"). A fresh decision on a
   fragment would ABSTAIN on every bare name and break the dialogue. Rule: an internal entry
   `understandWith(decided: KindDecision, …)` is added; H:690 and H:699 pass the outer decision; the dialogue helpers pass the
   decision that the TurnFrame made for the turn (section 2), whose grant comes from the open slot it answers. The public
   `understand` stays the only place a NEW decision is made.
3. **The ASR n-best loop, H:600-614** (F20). It skips `DidYouMean`. An ABSTAIN is `DidYouMean(unsure = KIND)`, so the loop would
   skip it and answer the first later candidate that opens an account (false allow). Rule: a `DidYouMean` whose `unsure` is
   `KIND` is final for the loop unless a later candidate's decision is a data kind by a hard rule (`reasonCode` starting `R_`)
   with confidence 1.0. A model-only data kind on candidate 2 never overrides an ABSTAIN on candidate 1.

### 1.3 Downstream readers get a capability token, not raw text

Two layers, both needed (DESIGN):

**Input layer: the grant hands out the book.** `Grant` is a class with a private constructor; only `HudhudKind.grant(kd)` makes
one. Readers never receive the raw book lists on a gated path; they receive `grant.names(n)`, `grant.goods(g)`,
`grant.staff(st)`, which return the lists when NAME_SEARCH / PRODUCT_SEARCH is in `allowedCapabilities` and `emptyList()`
otherwise. The existing readers already behave correctly on an empty book (for example T/HudhudNameConceptTest.kt:145 "a book
with no such name keeps the concept"), so no reader needs new logic to "not find" a name.

**Output layer: one admission door.** `admit(kd, grant, ask)` walks the reading (through `Guessed`, `Now`, `Both`, `Compare`,
`DidYouMean.options`, `Entries`) and maps each node to the capability it needs:

| Reading needs | Ask types (H line) |
|---|---|
| NAME_SEARCH + LEDGER_READ | Parties 35, Moved 56, WhenPays 102 with ids, Person 130, Took 351, OnDays 320 with ids, Counter 207 with ids, Cheque 244 with ids, Limit 252, Paper 275 with ids, Remove 384, Notebook 392 with ids, Exists 409 (track A, 19 Dec 2026), Advise 394 with ids, Record 159 |
| PRODUCT_SEARCH + LEDGER_READ | Goods 133, Took 351 goods, Rank/Tally 229/236 with goods, Cheapest 259 with goods |
| LEDGER_READ | Figure 32, BackupStatus 38, Drawer 41, Period 53, Today 105, Count 145, Status 151, Deliveries 165, Activity 168, Collected 187, Cashbook 196, Returns 199, Counter 207, TopGoods 219, Qarz 222, Rank 229, Tally 236, Automations 262, Why 343, Trend 366, Advise 394 |
| AMOUNT_READ + DRAFT | Entry 63, Entries 99, DidYouMean(unsure = SIDE) |
| DRAFT | CallMe 282 |
| KNOWLEDGE_CARD | Knowledge 405 (atom ACTIVE, or CALCULATED from the sentence's own figures) |
| HELP_PAGE | Help 44 |
| CAPABILITY_TABLE | Abilities 108 |
| TEMPLATE | Chat 114, Salaam 47, Hello 50, About 139, Shop 136 (OWNER, 1.5 note b), OffTopic(GENERAL) 124, NoHistory 357, Clock 142, Act 210, Voice 216, Look 291 / LookDone 297 (their own owner-approved tier) |
| CALCULATOR | OffTopic(SUM) 124 |
| CLARIFY | NeedName 193, NeedGoods 268, SpanLimit 184, DidYouMean with `unsure` |

If any node needs a capability the grant lacks, `admit` returns the kind's fallback (1.5) and never the reading. The door is
applied twice: at the end of `understand` (so the dialogue state never stores a blocked reading) and inside
`AnswerBook.answer`, next to `keepWithinReach` at AB:174, which is already "the one door every ask passes before the book is
read" (AB:172-173). The second application needs the grant to travel with the ask: `answer(context, dao, ask, parties, grant)`.
A chip the owner taps carries its own typed `Ask` and a grant of kind SELECTED (the tap is the owner's explicit choice; section 2).

**Raw-text re-readers that must take the grant** (each re-reads `heard` with the whole book today):
`AnswerBook.chipsFor` → `Hudhud.suggest(heard, names, …)` (AB:1582-1583, H:5454) and `HudhudCertainty.of(…, withSense)` →
`Hudhud.bySense(heard, names, …)` (HCe:59-61). Both take `grant.names(…)`. Chips on a blocked turn may still OFFER an account
(1.5 note a), but only as a CLARIFY option the owner taps.

### 1.4 Reason codes (DESIGN)

Hard rules (confidence 1.0): `R_STRICT_READER` (knowledge/limit, story, faith, why, advice, note, look: the existing strict
readers H:5792-5854 and HK), `R_OWNER_OF` (H:657-658), `R_ABILITIES` (H:660, F10), `R_TALK_ONLY` (`SentenceKind.onlyTalk`,
H:7521), `R_MEANING_FRAME`, `R_KNOWLEDGE_FRAME`, `R_CAPABILITY_FRAME`, `R_POLITE_REQUEST`, `R_DATA_PROOF_FACET` (a book name or
product linked by ka/ki/ke/ko/se/'s/of to a ledger noun or facet: khata, hisaab, balance, number, bill, rate, stock, payment),
`R_DATA_PROOF_ENTRY` (a book name + an amount + a giving/getting verb, as the entry parser reads it, H:5860-5877),
`R_SHOP_FIGURE` (a shop figure word with no name: `VoiceQuestion.classify` non-null, H:5881), `R_NAMED_THIRD_PERSON` (F10's
second half), `R_DIALOGUE` (the turn answers an open slot or offer, section 2).
Model: `M_MODEL`. Abstain: `A_LOW_CONF`, `A_LOW_MARGIN`, `A_NAME_ALONE`, `A_MIXED`, `A_SCRIPT`, `A_NO_MODEL`, `A_GATE_ERROR`,
`A_CAP_VIOLATION`, `A_TOO_LONG` (H:632).

Order: hard rules first (they cannot fail when the model is missing), the model only where no hard rule fired, the margin check
last. A hard rule that proves a data kind and a hard rule that proves a non-data kind both firing → `A_MIXED` unless the
clause split separates them (1.9).

### 1.5 Allowed and forbidden, per kind

| Kind | Allowed capabilities | Forbidden (blocked by the grant or by `admit`) | Fallback when `admit` blocks | Outcome (HC) |
|---|---|---|---|---|
| LOOKUP | NAME_SEARCH, PRODUCT_SEARCH, LEDGER_READ, CLARIFY | DRAFT, AMOUNT_READ | ABSTAIN CLARIFY | today's path, ACCEPT / NO_DATA / CLARIFY (HC:109-111, HC:130-139) |
| PARTY_DETAIL | same as LOOKUP | DRAFT, AMOUNT_READ | ABSTAIN CLARIFY | today's path |
| ADVICE | NAME_SEARCH, PRODUCT_SEARCH, LEDGER_READ, CLARIFY | DRAFT, AMOUNT_READ | ABSTAIN CLARIFY | today's path (HC:147-148) |
| ENTRY | NAME_SEARCH, PRODUCT_SEARCH, AMOUNT_READ, DRAFT, CLARIFY (side, whose) | LEDGER_READ answers (no figure is shown in place of a draft) | ABSTAIN CLARIFY | DRAFT "entry_form" (HC:113); SIDE CLARIFY |
| APP_HELP | HELP_PAGE, CLARIFY | NAME_SEARCH, PRODUCT_SEARCH, LEDGER_READ, AMOUNT_READ, DRAFT | CLARIFY "which page" | ACCEPT |
| CAPABILITY | CAPABILITY_TABLE, HELP_PAGE | NAME_SEARCH, PRODUCT_SEARCH, LEDGER_READ, AMOUNT_READ, DRAFT | `Ask.Abilities` | ACCEPT "capability" |
| MEANING | KNOWLEDGE_CARD (ACTIVE only), CLARIFY | NAME_SEARCH, PRODUCT_SEARCH, LEDGER_READ, AMOUNT_READ, DRAFT | REFUSE "no_card" (+ offer, note a) | ACCEPT "knowledge" / REFUSE |
| BUSINESS_KNOWLEDGE | KNOWLEDGE_CARD (ACTIVE only; CALCULATED from the sentence's own figures), CLARIFY | as MEANING | REFUSE "knowledge_unsupported" (HC:125) | ACCEPT / CLARIFY "knowledge_roles" (HC:124) / REFUSE |
| ABOUT_SELF | TEMPLATE | NAME_SEARCH, PRODUCT_SEARCH, LEDGER_READ, AMOUNT_READ, DRAFT (except CallMe, note c) | template "not in the book" | ACCEPT |
| TALK | TEMPLATE | everything else | `Chat(ADDRESS)` "ji?" (HD:168 uses the same) | ACCEPT |
| OFF_BOOK | TEMPLATE, CALCULATOR (numbers only) | NAME_SEARCH, PRODUCT_SEARCH, LEDGER_READ, DRAFT | `OffTopic(GENERAL)` | REFUSE "off_topic" / ACCEPT "calculator" (HC:116-117) |
| ABSTAIN | CLARIFY only | everything else | `DidYouMean(options, unsure = KIND)` | CLARIFY "kind" |

Notes.
- (a) **The offer on a blocked turn.** When `maskedNames > 0` on MEANING, BUSINESS_KNOWLEDGE, TALK or ABSTAIN, the reply may
  carry ONE chip that names the masked person's account ("Danish ka khata?"). The chip is a typed `Ask.Parties(ids)` built by
  the existing name search ONLY after the owner taps it (a new turn, kind SELECTED → PARTY_DETAIL). It is an offer recorded in
  `offers` (section 3), never an answer. DESIGN; OWNER to confirm the chip.
- (b) `Ask.Shop` reads the shop profile (name, address), not money. The owner's rule says ABOUT_SELF → template/refusal. This
  document keeps `Shop` under TEMPLATE because it shows no ledger figure; OWNER to confirm.
- (c) `CallMe` ("mera naam … hai", H:5840) is a DRAFT the owner saves (HC:115). It is ABOUT_SELF with DRAFT allowed for
  `CallMe` only. OWNER to confirm.
- (d) **LOOKUP and PARTY_DETAIL share one capability row** on purpose: the owner's rule is "existing verified path" for both,
  and a gate that confused the two must not block a valid answer.
- (e) **Stop-only scope.** The owner's words: "the gate may only block name/product search". The table above also blocks
  LEDGER_READ outputs for MEANING, BUSINESS_KNOWLEDGE, CAPABILITY, TALK, ABOUT_SELF, OFF_BOOK, APP_HELP. This is still a
  subtraction (nothing is created), and it is required by the measured "cash flow kya hota hai" → `Ask.Drawer` (F29), which
  carries no name. OWNER: confirm that STOP covers ledger-read outputs, not only the name search.

### 1.6 "ACTIVE card"

There is no ACTIVE state in the code (F26). DESIGN: an atom is ACTIVE when it is in the table the app ships
(`HudhudKnowledgeAtoms.ALL`, read by `HudhudKnowledge.atom`, HK:107), its `kind` is VERIFIED or GENERAL_GUIDANCE (the card says
which, HK:28-29), and it is not on a retired list (new, empty today). A learnt or per-shop card (plan section 15.5, not in the
repo) becomes ACTIVE only after the on-phone golden check the plan describes (UNVERIFIED: plan text not in the repo). MEANING
and BUSINESS_KNOWLEDGE show nothing else: no figure from Room, no account.

### 1.7 The polite request and the capability question

The problem sentence: "kya tum danish ka khata dekh sakte ho" (a polite REQUEST: open Danish's account) against
"tum kya kar sakte ho" and "kya tum udhaar likh sakte ho" (questions about what the assistant can do).

Rule (DESIGN, `R_POLITE_REQUEST` vs `R_CAPABILITY_FRAME`), read on the post-apology `heard`:

1. Find the frame: an opener from `POLITE_OPENERS` (H:9186-9188) and/or a modal closer. The closer set used by the gate is
   `POLITE_CLOSERS` (H:9191-9195) PLUS `dekh sakte ho/hain`, `dekh sakti ho`, `khol sakte ho/hain`, `check kar sakte ho`
   (F9: missing today). The task R = the words between.
2. **Where the "kya" stands decides it.** A `kya` at the head of the sentence, before the addressee (`kya tum`, `kya aap`), is the
   yes/no particle: it asks "will you?", the task is in R. A `kya` (or `kaun kaun se`, `kis tarah ke`, `what`) directly before
   the modal verb (`kya kar sakte ho`) is the OBJECT: it asks "what can you do?". Object `kya` → CAPABILITY, whatever name is
   in the sentence. This is exactly F10 ("Malik kya kar sakte ho" → Abilities).
3. If R is a **fully specified task**, the kind is R's kind with `R_POLITE_REQUEST`: (a) a whole book name or product linked by
   ka/ki/ke/ko/se to a ledger noun or facet (`danish ka khata`, `Iqbal ka number`, `Urea ka rate`) → PARTY_DETAIL / LOOKUP;
   (b) a book name + an amount + a giving/getting verb → ENTRY; (c) a shop figure with no name (`aaj ki sale`) → LOOKUP.
   This agrees with today's remainder rule (F8: a remainder that names a book customer/product or holds a digit is read as the
   plain request) and with T/HudhudPoliteFrameTest.kt:22-31.
4. If R names no book entity and no figure (`udhaar likh`, `backup bana`, `hisaab rakh`): CAPABILITY. The reply is the
   capability matrix row for that task (entry → "draft only, you save"; delete → "I delete nothing", `Ask.Remove` today refuses,
   HC:143; settings → "I change no setting"), with the help page as a chip when one exists. With `kaise`/`how` instead of a
   modal it is APP_HELP.
5. A whole book name in the third person singular with a modal (`Kuchi Khan kya kar sakta hai`) keeps the owner-approved
   BC-879 reading (his account) with `R_NAMED_THIRD_PERSON` (F10). Not changed by this contract.

Worked: "kya tum danish ka khata dekh sakte ho" → head `kya` + `tum` (particle), closer `dekh sakte ho` (added), R = "danish ka
khata", (a) holds → PARTY_DETAIL, `R_POLITE_REQUEST`, grant NAME_SEARCH+LEDGER_READ → `Parties([Danish])`.
"tum kya kar sakte ho" → object `kya` before `kar sakte` → CAPABILITY → `Abilities`. "kya tum udhaar likh sakte ho" → R =
"udhaar likh", no entity, no figure → CAPABILITY → matrix row "entry: I fill the form, you save it".

### 1.8 Stop-only: what the gate never does

- It never changes a reading of a data kind: for LOOKUP, PARTY_DETAIL, ADVICE, ENTRY the lines H:657-678 run as today and
  `admit` either passes the reading unchanged or blocks it whole. It never edits ids, amount, side, span, facet or method.
- It never creates a ledger route, an amount, a side, SQL or a write. Its only constructive outputs are non-ledger: a template,
  the abilities list, a help page, an ACTIVE card, a CLARIFY.
- It never answers ABSTAIN with anything but CLARIFY (the scorer already refuses ABSTAIN without CLARIFY, F28).
- It never weakens an existing guard: `tooLong` (H:632), the machine-order guard (H:707), the bare-amount side question
  (H:710), the refusal-to-write rule (H:714-726), `safeDraft` (H:1039) all keep running on data kinds.

### 1.9 Clauses

`clauseCount` comes from the clause cuts the engine already makes (`bothOf`/`compareOf` at H:3516, the per-clause money reading
of BC-898 at H:5871). Rules (DESIGN): a courtesy clause + one data clause → the data kind (frontdoor spec section 4;
T/HudhudCourtesyTest.kt holds the same for "thanks, what is my balance"); two data clauses → today's `Both`; a data clause + a
non-data, non-courtesy clause (MEANING, BUSINESS_KNOWLEDGE, CAPABILITY, OFF_BOOK) → `A_MIXED` → CLARIFY with both as chips.

### 1.10 Fail-closed cases

| # | Case | Decision |
|---|---|---|
| FC1 | The gate throws | ABSTAIN `A_GATE_ERROR`; nothing is read; one count is logged (M1-03 counts only) |
| FC2 | Kind model absent or its SHA differs from the manifest | rules only; no hard rule fired → ABSTAIN `A_NO_MODEL`. Hard-rule decisions still stand, so valid "X ka khata" keeps working |
| FC3 | confidence below the floor, or margin below the margin | ABSTAIN `A_LOW_CONF` / `A_LOW_MARGIN`. Floor and margin from dev-fold calibration only; OWNER sets them (frontdoor spec section 4) |
| FC4 | A book name alone, nothing else, no open slot, no `about` that takes a name (HD:156-165) | ABSTAIN `A_NAME_ALONE` (today: `Parties`, H:5981) |
| FC5 | Mixed non-data + data clauses | ABSTAIN `A_MIXED` |
| FC6 | A script with no reader coverage | ABSTAIN `A_SCRIPT` or OFF_BOOK (frontdoor spec section 4) |
| FC7 | `admit` finds a capability the grant lacks | the kind's fallback (1.5); for a data kind, ABSTAIN `A_CAP_VIOLATION`. Never the reading |
| FC8 | Over the length guard | today's `Ask.Unknown` (H:632), reason `A_TOO_LONG` |
| FC9 | A dialogue binding with two open offers or two open slots of the same type | CLARIFY (section 3, rule S6) |
| FC10 | An ask reaches `AnswerBook.answer` with no grant (an old caller) | treated as a grant with no NAME_SEARCH: blocked asks refuse. The platforms (HudhudSheet.kt:851, HudhudPane.kt:452) must pass it |

### 1.11 The measured class, sentence by sentence (DESIGN target; current behaviour from F29)

| Sentence (invented) | Today (main session) | Kind, reason | After |
|---|---|---|---|
| danish ka matlab kya hai | `Person([Danish], DETAILS)` | MEANING, `R_MEANING_FRAME` ("X ka matlab (kya) hai/hota hai") | no ACTIVE card for "danish" → REFUSE "no_card" + one offer chip "Danish ka khata?" |
| karobar mein barkat kaise hoti hai | `Parties([Barkat])` | BUSINESS_KNOWLEDGE, `R_KNOWLEDGE_FRAME` (a business noun + "kaise hoti/hota hai", no first-person app verb) | ACTIVE card if one fits, else REFUSE "knowledge_unsupported" |
| khushi hui baat kar ke | `Parties([Khushi])` | TALK, `R_TALK_ONLY` extended with feeling phrases ("khushi hui", "acha laga") | template |
| ye sab nasib ki baat hai | `Person([Nasib], …)` | TALK (idiom "X ki baat hai" with no ledger noun) | template |
| cash flow kya hota hai | `Ask.Drawer` | MEANING, `R_MEANING_FRAME` | module 3 cash-flow atom (atoms.tsv header line 4 names module 3) if ACTIVE, else REFUSE "no_card"; never Drawer |
| kya tum danish ka khata dekh sakte ho | must open | PARTY_DETAIL, `R_POLITE_REQUEST` | `Parties([Danish])` (UNVERIFIED that today's engine already returns it; the closer is missing, F9, but the 3-word remainder rule of H:9180 may already pass it) |

---

## 2. TurnFrame

One TurnFrame per turn, made by the dialogue reader (`HudhudDialogue.read`, HD:108) before any reading, from the sentence, the
KindDecision and the ConversationState. It is the only object the answer layer and the state transition see; raw text stops
here.

| Field | Type | Meaning | Source today |
|---|---|---|---|
| turn | Int | turn number in this talk | new |
| dialogueAct | enum | NEW_REQUEST, FOLLOW_UP ("aur …?"), ANSWER_SLOT (to `pending`), ACCEPT_OFFER ("haan", "haan woh bhi"), DECLINE_OFFER ("nahi", "rehne do"), SELECT (ordinal, chip tap), CORRECTION ("nahi, X"), CANCEL, GREETING, CLOSING, DETOUR (faith, story, MEANING, TALK) | HD:133-147 make these implicitly |
| speechAct | enum | QUESTION, REQUEST, STATEMENT, COMMAND, COURTESY | `asking` H:5861, `refusesWrite`/`remindsOnly` H:714 |
| kind | KindDecision | section 1 | new |
| domain | enum | PARTY, PRODUCT, SHOP_FIGURE, STAFF, KNOWLEDGE, APP, SELF, TALK, NONE | from the Ask type (1.3 table) |
| intents | List<(Hudhud.Ask, score, source)> | candidate readings, best first; source RULES / SENSE / DIALOGUE / CHIP | `decide` H:5153, sense ranks H:4314 |
| slots | Map<Slot, SlotFill> | Slot = PERSON, PRODUCT, SPAN, SIDE, FACET, AMOUNT, METHOD, DAY; SlotFill = (value-ref, origin, turnSet, confidence) | `peopleOf`/`goodsOf`/`spanOf` HD:41-45, HD:312-331 |
| slot origin | enum | SAID (this sentence), CARRIED (from `about`), ANSWERED (to a pending question), CORRECTED, CHOSEN (ordinal/chip), DEFAULTED (the reading's default, HCe:16-19 DEFAULT) | HCe levels HCe:24-26 |
| references | List<Ref> | pronouns and ellipsis resolved: "uska" → PERSON of `about`; "woh bhi" → the single open offer; "doosra" → the other of `last`'s people | `pronounBare` H:4306-4309, `corrected` HD:224-240 |
| correction | Boolean + which slot | true only when CORRECTION changed exactly one slot | HD:211-254 |
| topicShift | Boolean + cleared slots | true when `domain` differs from the state's topic and is not a DETOUR | `carries` HD:84-88 replaces `about` |
| partConfidence | Map<Part, Level> | the existing certainty vector, per part | HCe:24-26, HCe:46-63 |
| grant | Grant | section 1.3 | new |

Value-refs are ids, windows, side and method keys. A TurnFrame never holds a money figure read from Room; an AMOUNT slot holds
only an amount the owner SAID for a draft (F24).

---

## 3. ConversationState: the extension of `HudhudDialogue.State`

### 3.1 Field by field

| Field | Today (HD:32-39) | Contract | Change |
|---|---|---|---|
| book | `Long?` | the business whose book the talk is about | kept |
| who | `String?` = `account|r=reports|s=staff` (HD:52) | who asks and what he may see | kept |
| at | `Long` | when the talk last moved | kept |
| about | `Hudhud.Ask?` | the last ledger question that carries (its person, product, span, facet) | kept; set only by an ADMITTED reading of a data kind |
| pending | `Hudhud.Ask?` | the question asked back, one-turn life (HD:74, HD:95-101) | kept; plus `pendingSlot: Slot?` (which slot an answer would fill) |
| last | `Hudhud.Ask?` | the last reading answered | kept; set only by an admitted reading |
| turn | — | turn counter | NEW |
| topic | — | (kind, domain, sinceTurn) of `about` | NEW, derived when `about` is set |
| goal | — | LOOK_UP, DRAFT_ENTRY, LEARN, FIND_FEATURE, NONE; open until answered, cancelled, or the topic shifts | NEW |
| offers | — | List<Offer(id, ask: Hudhud.Ask, madeTurn, status OPEN/ACCEPTED/DECLINED/EXPIRED)>; only `safe` asks (HD:187-194); at most 3 OPEN | NEW (today the nearest thing is a card's chips, AC:36, AB:1577-1585, which the state does not keep) |
| evidence | — | List<EvidenceRef(kind ROOM_QUERY/ATOM/HELP_PAGE/TEMPLATE, key, turn)>, e.g. `ROOM_QUERY:Parties:[id]`, `ATOM:K3xx`; NO values | NEW; a later "kahan se?" names the source; a figure is always re-read from Room |
| slotOrigin | — | Map<Slot, (origin, turnSet)> for the slots `about` holds | NEW |
| expiry | — | per element: `pending` 1 turn (as today); offers 2 turns or TIME_OUT_MS; `about`/topic/slots/evidence TIME_OUT_MS (HD:24); everything on book/who change (HD:58-59) | NEW (generalises today's rules) |

`person`, `product`, `span` (HD:41-45) stay as read-only views; they read `about` as today.

### 3.2 Transition rules (DESIGN; each names the existing rule it extends)

- **S0 Fresh talk.** Another book, another `who` (role or permissions), > 10 quiet minutes, or a clock gone back → a new State,
  every new field empty too (extends HD:58-59). A business switch or a role change clears offers and evidence as well, so a
  cashier can never accept the owner's open offer.
- **S1 Ends.** Greeting or goodbye → new State (HD:69, HD:91-92).
- **S2 Keeps.** Voice and look changes keep everything; only `at` moves (HD:68).
- **S3 Detour.** Faith (HD:70), and now MEANING, BUSINESS_KNOWLEDGE, CAPABILITY, TALK, ABOUT_SELF, OFF_BOOK, APP_HELP: `about`,
  `last`, topic and slots are kept; `pending` is cleared; a detour may add one offer (1.5 note a). DESIGN change: today a
  `Knowledge` or `Chat` reading carries (`carries` excludes neither, HD:84-88) and so replaces `about`.
- **S4 Correction.** "nahi, <X>" changes exactly one slot of `last`, by the type of X: a person or product (today, HD:242-250), a
  span or day (NEW: X is only a span or a month), a method (only when the draft's METHOD slot is pending, S5), a side (only when
  `pending` is the side question). Every other slot keeps its value and its origin; the changed slot's origin becomes
  CORRECTED. X of a type `last` does not hold → not a correction; the sentence is read on its own (today's HD:251-253).
- **S5 Slot fill.** An answer fills `pendingSlot` only (HD:260-276 for PERSON/PRODUCT; NEW for METHOD, SIDE, SPAN). With no
  pending slot of X's type, X is never attached to an earlier draft.
- **S6 Offer binding.** ACCEPT_OFFER binds to the single OPEN offer. Zero OPEN offers: today's `yes(pending)` (HD:174-179) or,
  with no pending either, the sentence read on its own (HD:320 test keeps this). Two or more OPEN offers: CLARIFY listing them.
  "bhi" ("woh bhi") marks the accepted offer as additive: `about` becomes the offer's reading, and the previous `about` is kept
  as evidence. Never a write: an offer is only ever a `safe` reading (HD:187-194).
- **S7 Topic switch.** A NEW_REQUEST whose domain differs from the topic's: slots the new reading cannot use are cleared
  (PERSON and PRODUCT on SHOP_FIGURE; SPAN is kept only if the new reading takes a span; METHOD/AMOUNT cleared unless the new goal
  is DRAFT_ENTRY). Extends `carries` (HD:84-88) and the existing test HudhudDialogueTest:112.
- **S8 Ambiguity.** Two or more people for one name → `pending` = the choice (HD:97-98); "haan" asks again (HD:178), an ordinal
  picks (HD:197-202), a fuller name picks (HD:273). Never a silent pick.
- **S9 Blocked reading.** A reading `admit` blocked never enters `about` or `last`; the fallback enters `pending` only if it is a
  CLARIFY.

### 3.3 Worked examples (invented book: Danish, Barkat, Rehmat, Bahar, Iqbal, Insaf, Nasib, Khushi, Raja, Rashid Ahmad, Rashid Mehmood)

**E1. "nahi, November" changes only the period.**
T1 "Raja ne October mein kitna diya" → PARTY_DETAIL; reading `OnDays(PAID, October, [Raja])` (H:320, H:419) (UNVERIFIED that
today's readers give exactly this). State: about = that, slots PERSON=Raja (SAID, t1), SPAN=October (SAID, t1).
T2 "nahi, November" → CORRECTION; X is a month → only SPAN changes → `OnDays(PAID, November, [Raja])`; PERSON keeps origin
SAID t1; SPAN origin CORRECTED t2. Today: `corrected` returns null for a non-name (HD:251-253) and the sentence is read alone
with `before = about`; whether that yields Raja's November is UNVERIFIED. Test: `nahi November changes only the span`.

**E2. "nahi, bank" only fills a pending bank slot.**
T1 "Iqbal se 2000 mile" → ENTRY → `Entry(2000, got, [Iqbal])`, DRAFT. The draft card asks "cash ya bank?" (NEW): pendingSlot =
METHOD. T2 "nahi, bank" → SLOT FILL → the form opens with method `bank` (F25); nothing saved (Save is the owner's).
Counter-case: T1 "aaj ki sale kitni hai" (no METHOD pending), T2 "nahi, bank" → not a fill, not a correction (SHOP_FIGURE has
no METHOD slot) → read on its own → no draft is touched; with no reading → ABSTAIN CLARIFY. Test:
`bank fills only a pending method slot`.

**E3. "haan, woh bhi" binds to the single open offer.**
T1 "Danish ka balance" → `Parties([Danish])`, card offers ONE next step "number bhi?" → offers = [Person([Danish], PHONE) OPEN].
T2 "haan, woh bhi" → ACCEPT_OFFER → `Person([Danish], PHONE)`; offer ACCEPTED; balance kept as evidence.
Variant: the card offered two ("number" and "aakhri payment") → CLARIFY "kaunsa: number ya aakhri payment?". Variant: no offer
and no pending → read on its own (today "haan woh bhi" is not in `YES`, HD:376-386, so it is read as a sentence). Tests:
`yes binds to the single open offer`, `yes with two open offers asks which`.

**E4. A topic switch clears what does not fit.**
T1 "Bahar ka number" → `Person([Bahar], PHONE)`. T2 "aaj ki sale kitni hai" → SHOP_FIGURE; PERSON cleared. T3 "uska number" →
`NeedName(PHONE)` ("whose?"), never Bahar. Matches HudhudDialogueTest:112-118 today.

**E5. A book switch clears everything.**
Owner in business 1: "Insaf ka balance"; switches to business 2; "aur number?" → no Insaf; offers and evidence empty.
HudhudDialogueTest:54-71 holds the first part today; offers/evidence are new. Test: `book switch clears offers and evidence`.

**E6. A role switch clears everything.**
Owner: "is mahine ka profit" → offer "pichle mahine bhi?". A cashier signs in: "haan" → the owner's offer is gone (S0);
read on its own. Extends HudhudDialogueTest:73-83. Test: `a cashier cannot accept the owner's offer`.

**E7. Two Rashids: ask.**
T1 "Rashid ka balance" → `Parties([Rashid Ahmad, Rashid Mehmood])` → pending choice (HD:97-98). T2 "haan" → the same choice
again (HD:178). T3 "doosra" → Rashid Mehmood (HD:197-202 / HD:227). Never a silent pick. Covered today by
HudhudDialogueTest:269, 292, 349.

**E8. MEANING with a name word is a detour, and the offer brings the account back in one tap.**
T1 "Danish ka balance" → about = `Parties([Danish])`. T2 "danish ka matlab kya hai" → MEANING; no ACTIVE card; REFUSE "no_card"
+ offer "Danish ka khata?"; about unchanged (S3). T3 "aur uska number" → `Person([Danish], PHONE)` (FOLLOW_UP from about). T3'
"haan" instead → accepts the offer → `Parties([Danish])`. Test: `a meaning question keeps the talk's man and opens nobody`.

**E9. Polite request vs capability, back to back.**
T1 "kya tum danish ka khata dekh sakte ho" → PARTY_DETAIL → `Parties([Danish])`. T2 "tum kya kar sakte ho" → CAPABILITY →
`Abilities`; detour, about stays Danish. T3 "kya tum udhaar likh sakte ho" → CAPABILITY → matrix row "entry: draft only".
Test: `polite request opens, capability question lists, in one talk`.

**E10. Talk with name words opens nobody; the clock still ends the talk.**
T1 "Nasib ka balance" → about Nasib. T2 "ye sab nasib ki baat hai" → TALK; template; about stays Nasib; no `Person`. T3 "khushi
hui baat kar ke" → TALK; no Khushi. T4 eleven minutes later "uska number" → fresh talk → `NeedName(PHONE)` (HD:58-59;
HudhudDialogueTest:85-88). Test: `talk with book name words leaves the man and opens nobody`.

---

## 4. Test plan

### 4.1 What the existing classes already hold (and must keep holding unchanged)

HudhudDialogueTest (T/HudhudDialogueTest.kt, 34 tests, counted by `@Test`):

| Group | Tests (line) | Holds |
|---|---|---|
| Stale memory (8) | 54, 67, 73, 85, 90, 103, 112, 120 | book/who/time/clock reset; book switch; cashier gets no carried figure; 10-min; greeting/goodbye ends; new man replaces; shop question changes topic; faith is a detour and a question back is no topic |
| "The other Ali" (7) | 136, 158, 164, 173, 185, 190, 200 | correction in nine languages keeps facet; keeps span and side; named correction; whole correction talk; whose when nobody else; products; a sentence's own "no" is not a correction |
| Follow-ups (4) | 213, 221, 230, 238 | "and his number", "and last month", "its stock", "and Bashir's" in nine languages |
| Yes / no / choice and the rest (15) | 252, 259, 269, 285, 292, 301, 310, 320, 328, 337, 343, 349, 354, 361, 366 | yes to a guess; no/cancel; yes never writes, never picks a person or a side; no to meanings; ordinals; name to "whose"; "say it again" keeps; no talk → read alone; the one carry rule; faith between keeps the man; no/cancel is not the unpaid list; "the other one" = second; a correction that asks its own thing; other of a unique name asks whose; a name alone after one man's question, never after an entry |

Other classes the gate must not break (counts by `@Test`): HudhudPoliteFrameTest 2 (T, polite request = plain), HudhudAbilitiesSaidToYouTest 2
(T, F10), HudhudAbilitiesEdgesTest 3, HudhudCannotDoTest 3 (T, "what can you not do" is abilities), HudhudCourtesyTest 7 (T,
courtesy + question → question), HudhudNameConceptTest 13 (T, name words that are concept words), HudhudWholeNameTest 7,
HudhudSameNameTest 17, HudhudManySameNameTest 6, HudhudSafeDraftTest 28, HudhudTwoPeopleEntryTest 3, HudhudOffTopicTest 8,
HudhudHowToPagesTest 7, HudhudKnowledgeTest 25, HudhudInjectionTest 5, HudhudMicFlowTest 18, HudhudCoordinatorTest 8 (one
sample per Ask subtype), HudhudCertaintyTest 8, HudhudTest 23; desktop: HudhudCasualNameTest 23 (DT), HudhudFrontDoorF17Test 17
(DT), HudhudSentenceWritesNothingTest 3 (DT, the panel's whole path per role), HudhudPartyBalanceGateTest 7 (DT),
HudhudRolesMatrixTest 12 (DT), HudhudCashierChoiceGateTest 5 (DT). Python: `scripts/test_hudhud_frontdoor_stress.py` 49 tests.

Known planned conflict: HudhudCoordinatorTest requires one sample per `Ask` subtype; `DidYouMean(unsure = KIND)` needs its
sample and the CLARIFY "kind" verdict added (HC:105 already maps any `unsure` to CLARIFY by name).

### 4.2 New tests (each named; invented names only)

Contract and insertion (new class `HudhudKindDecisionTest`):
1. `every kind has exactly one capability row and the table is total`
2. `a decision has every field set and clauseKinds size equals clauseCount`
3. `the gate decides before ownerOfAsked` (a sentence ownerOfAsked would take, under a kind that forbids it)
4. `the plain-word path is admitted after withMan` (H:635-638)
5. `recursive understand inherits the outer decision` (H:690, H:699)
6. `an abstain on the first candidate is not skipped for a later model-only lookup` (H:600-614)

Capability token (new class `HudhudGrantTest`):
7. `a grant without name search hands every reader an empty book`
8. `the answer door refuses an ask whose ids the grant does not cover` (AB:171-176)
9. `chips on a blocked turn offer an account only as a tap option` (AB:1577-1585)
10. `certainty on a blocked turn reads no name` (HCe:59-61)
11. `forbidden DAO: no party, product or ledger read for a blocked kind` (a `KhataDao` delegate that fails on any call; F27)

Name words (new class `HudhudNameWordKindTest`, the invented book of F29):
12. `meaning of a book name word opens no account`
13. `business knowledge with a name word opens no account`
14. `talk with a name word opens no account`
15. `cash flow meaning is the card, never the drawer`
16. `controls: X ka khata, X ka number, X ko 500 diye still open in every script`

Polite vs capability (new class `HudhudPoliteOrCapabilityTest`):
17. `kya tum X ka khata dekh sakte ho opens X`
18. `object kya before the modal is the capability question whatever the name` (extends F10)
19. `a task with no book entity is the capability row`
20. `third person singular with a whole name keeps BC-879`

Fail closed (new class `HudhudKindFailClosedTest`): 21-30, one per FC1-FC10, named `fails closed when <case>`.

Stop-only proof (new class `HudhudKindStopOnlyTest`):
31. `data-kind readings are identical with and without the gate` over every sentence of the existing jvmSharedTest suites that
    reaches a data kind (golden diff of `toString()`), and over the owner_set / held-out dev rows the runner already reads.
32. `the gate never adds ids, amount, side, span or method`

TurnFrame and state (new class `HudhudTurnFrameTest`, and new tests appended to HudhudDialogueTest so the 34 stay first):
33. `nahi November changes only the span` (E1)
34. `bank fills only a pending method slot` (E2) and `bank with no pending slot touches no draft`
35. `yes binds to the single open offer` / `yes with two open offers asks which` (E3)
36. `topic switch clears person, keeps what fits` (E4)
37. `book switch clears offers and evidence` (E5)
38. `a cashier cannot accept the owner's offer` (E6)
39. `two of one name: yes asks again, ordinal picks` (E7, extends 269/292/349)
40. `a meaning question keeps the talk's man and opens nobody` (E8)
41. `polite request opens, capability question lists, in one talk` (E9)
42. `talk with book name words leaves the man and opens nobody` (E10)
43. `slot origins: said, carried, answered, corrected, chosen are recorded per turn`
44. `evidence holds references and never a figure`
45. `offers expire after two turns and on timeout`

Scorer (Python, `scripts/test_hudhud_frontdoor_stress.py`):
46. `the twelve kinds are accepted and MEANING, BUSINESS_KNOWLEDGE, CAPABILITY count as non-data`
47. `false allow and false block are reported separately` (section 5.2)

---

## 5. Risks

### 5.1 What could become a false block (a valid lookup blocked)

| # | Risk | Example (invented) | Mitigation |
|---|---|---|---|
| B1 | A book name alone becomes CLARIFY (FC4); today it is the balance (H:5981) | "Rehmat" | allowed when `pending` asks a name or `about` takes one (HD:156-165, HD:260-276); fresh: CLARIFY with the account as the first chip (one tap) |
| B2 | An idiom frame catches a real question about a person whose name is the idiom's word | "Barkat ka kya bana?" (what happened with Barkat's dues) | `R_DATA_PROOF_*` first; "ka kya bana" with a whole book name is PARTY_DETAIL; only "X ki baat hai" / "X hui" with no ledger noun is TALK |
| B3 | The MEANING frame catches a promise or a message | "Danish ka matlab tha ke kal dega" | MEANING only when "matlab/meaning" is the asked object at the end ("… ka matlab kya hai / hota hai"); a following clause → data proof or ABSTAIN |
| B4 | A polite closer not in the list makes a request look like a capability | "kya aap Iqbal ka hisaab nikal sakte hain" | object-`kya` rule decides, not the closer list; R with a book entity is a request whatever the closer (1.7 step 3) |
| B5 | A model-only data kind with low confidence | short, noisy ASR | hard rules carry most data lookups; FC3 floor set from dev folds; the floor is OWNER |
| B6 | Detour rule S3 drops a real follow-up | after a MEANING detour, "aur Bahar ka?" | FOLLOW_UP binds to `about`, which a detour keeps |
| B7 | Scripts with thin coverage go to ABSTAIN | Urdu or Devanagari lookups | measure per script (5.2); no script ships the gate before its false-block numbers are known |
| B8 | Latency: one more pass on every turn (ANR is a top priority) | long sentences | reuse the sense's features; hard rules first; a budget per turn measured on the 6 GB phone smoke test; `tooLong` stays first (H:632) |
| B9 | Seed noise in a learnt gate | other seeds of the shipped sense already move side errors | measure the gate on several seeds before shipping (UNVERIFIED for the gate; the side-error seed spread is from the 12 Dec evidence) |

### 5.2 Measuring false allow and false block separately

- **Two sets, never mixed.** NEG = sentences that must not touch an account or the ledger (TALK, MEANING, BUSINESS_KNOWLEDGE,
  CAPABILITY, ABOUT_SELF, OFF_BOOK, APP_HELP, ABSTAIN), each containing a book name word. POS = sentences that must reach a
  data kind, built from the SAME name words (the 9 of F29 and more), polite frames, bare names inside a talk, every script.
  Both kept outside the repository, as the scorer requires for gold kinds (F28; D12).
- **False-allow rate** = NEG rows answered with a data-kind reading (account opened, ledger read, or draft). This is the
  scorer's WRONG KIND USED DATA; target 0; any > 0 fails the run (as today).
- **False-block rate** = POS rows not answered with the gold data kind, split in two: **cost-one-tap** (CLARIFY whose first chip
  is the right reading) and **dead end** (REFUSE, template, or CLARIFY without the right chip). Dead ends target 0 on the
  owner's own sets; the cost-one-tap rate has an OWNER threshold.
- Reported per family, per name word, per script, per seed; percentages only at n >= 300 (the scorer's rule), counts otherwise.
- Before/after on the same files: today's numbers (16/29 false allow on the main session's probe, F29) and the gate's.
- **Stop-only invariance** (test 31): on every row where the gate says a data kind, the reading must equal today's; any
  difference is a defect of the gate, not a "fix".
- **Scorer change needed**: today it takes exactly four columns and nine kinds (F28). Add the three kinds and an optional fifth
  column `offer_ok` (y/n) behind a version flag so the cost-one-tap split can be counted; the refusal rules stay as they are.
- **On the phone** (M1-03): counts only: component `kind_gate`, guessed kind, confidence bucket, outcome, `A_*` reason; no text,
  names or amounts.

---

## 6. Where the existing code makes this contract hard

1. **Recursion through the public entry** (H:690, H:699; HD:243, HD:264, HD:295, HD:303): `understand` is both the turn's entry
   and an internal name-search utility. Needs the `understandWith(decided)` split (1.2 item 2).
2. **The plain-word path adds a man after the per-sentence reading** (`withMan`, H:636, H:8472-8479): the gate must sit at
   `understand`, not only in `understandOne`.
3. **The n-best loop skips every `DidYouMean`** (H:607-610): an ABSTAIN would be skipped in favour of a later candidate.
4. **`clean` has already lost the polite frame** (H:651): the gate needs the pre-frame text as well.
5. **Raw-text re-readers after the reading**: `chipsFor` → `suggest` (AB:1582-1583) and the certainty's sense score (HCe:59-61)
   read the whole book again from `heard`.
6. **The dialogue turn runs before the reader** (HD:113) and builds id-carrying asks itself (`withPeople`, HD:334-345): the
   grant for those turns must come from the state's slot, which is why the TurnFrame owns the decision.
7. **`carries` lets Knowledge and Chat replace `about`** (HD:84-88): rule S3 (detour) is a behaviour change that needs the owner's
   yes and changes no existing test (none asserts the opposite; UNVERIFIED beyond the 34 tests read).
8. **No payment method on `Ask.Entry`** (H:63-87): E2 needs a new field on the draft (form only; Room already has the column,
   Entities.kt:279).
9. **No ACTIVE card state** (F26): MEANING and BUSINESS_KNOWLEDGE need the state defined before they can answer.

## 7. Owner decisions this document needs

O1 Stop covers ledger-read outputs too (1.5 e). O2 The one offer chip on a blocked turn (1.5 a). O3 `Shop` under TEMPLATE and
`CallMe` under ABOUT_SELF (1.5 b, c). O4 The calculator exception (frontdoor spec section 3). O5 Detours keep `about` (S3).
O6 The draft asks "cash ya bank?" (E2). O7 ABSTAIN floor and margin after calibration; the cost-one-tap threshold. O8 The
CLARIFY "kind" wording and chips (frontdoor spec section 4).
