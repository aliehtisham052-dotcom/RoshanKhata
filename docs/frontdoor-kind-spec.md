# Front-door KIND decision: specification (WS1, 1 Dec 2026)

Status: IMPLEMENTED (gate only), 14 Dec 2026 — the stop-only kind gate of Marhala 3 (`HudhudKind.kt`, wired in `Hudhud.gated`;
design in `docs/turnframe-state-contract.md` section 1). Hard rules only: no kind classifier ships, so a sentence no rule decides
runs today's verified path (the "model" and calibrated ABSTAIN floor of section 4 are not built). Implemented: the
MEANING / BUSINESS_KNOWLEDGE / TALK / OFF_BOOK / CAPABILITY / ABOUT_SELF frames read with an empty book and admitted against the
kind's capabilities (owner O1), the ABSTAIN ask-back `DidYouMean(unsure = KIND)` with the section 4 wording (O8), the calculator
exception (O4), `Shop` under TEMPLATE and `CallMe` under ABOUT_SELF (O3). APP_HELP has its row but no rule yet. Was: PROPOSED (docs
only; nothing in the engine changed). Workstream WS1 of `docs/archive/parallel-plan-all-meanings-01dec2026.md`
section 2. Built from the audit `docs/frontdoor-audit-01dec2026.md` (its section 4 design) and the trace
`docs/trace-casual-name-01dec2026.md`. Paths below without a folder are under
`shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/` (H = `Hudhud.kt`, HC = `HudhudCoordinator.kt`).
Every claim is tagged VERIFIED (file:line or command, re-read 1 Dec 2026) or ASSUMPTION. Every example sentence in this file is
INVENTED, tagged `claude-input`, for illustration only: none may be copied into a stress set, a training row or an exam
(D25 (a)-(c), `docs/decisions-30nov2026.md:11`), and none was checked against any protected set (none was opened).
Companion files: `docs/frontdoor-stress-blueprint.md` (the test families), `scripts/hudhud_frontdoor_stress.py` (the scorer).

## 0. Facts first

| Fact | Value | Tag |
|---|---|---|
| Is there a stage that decides the KIND of a sentence before names and numbers are read? | No. The kind is whatever reader fires first in `byRules` (H:2441), then `decide` (H:1859) merges the sense | VERIFIED (audit section 0 row 5; H:2441, H:1859 re-read) |
| A named person with no facet and no figure | becomes `Ask.Parties(named)` = his balance, whatever else was said | VERIFIED H:2633 |
| Small talk with one word that is not a talk word | `talk(whole = true)` returns nothing (H:2501); the name branch (`whoIsNamed`, H:2542) runs BEFORE loose talk (H:2656) | VERIFIED |
| Friendly words that are also name parts | `CALLS_AS_NAMES` (H:5231): dost, yar, yaar, jan, jaan, sahib, ... | VERIFIED (trace class A) |
| The sense can turn a named reading into talk only at | p >= `SENSE_CERTAIN` = 0.92 | VERIFIED H:1765 |
| Ask-back reasons that exist today | side (via `Unsure`), whose, which_item, span; none for "what kind" | VERIFIED HC:96-102, `enum class Unsure { SIDE }` H:341 |
| `Ask` subtypes | 55 | VERIFIED (audit section 0; H:30-333) |
| Outcomes | ACCEPT, CLARIFY, SAFE_GUESS, REFUSE, DRAFT, NO_DATA, ERROR | VERIFIED HC:32 |

## 1. The nine kinds

Stage 0 decides exactly one kind per sentence, before any reader that opens an account, a product or an amount runs.

| Kind | Definition (what the speaker wants) | Invented examples (`claude-input`) | Not this kind |
|---|---|---|---|
| LOOKUP | A figure or list from the book that is not one party's own account: sales, cash, stock, counts, cheques, backups, today | "aaj ki sale kitni hui", "kitne cheque pending hain", "drawer mein kitna hai" | "Ali ka hisaab" (PARTY_DETAIL) |
| PARTY_DETAIL | Something about ONE named (or just-named) customer or supplier: balance, phone, last payment, what he took, when he pays | "Bilal Ahmad ka balance batao", "Nadeem se kitna lena hai", "uska number kya hai" (after a party) | a name used as a friendly word: "yaar sab theek?" |
| ADVICE | A judgement or reason, not a stored figure: whom to chase, may I give more credit, why sales fell, a trend, a worked-out "how much would" | "kis se pehle paise mangun", "Kamran ko aur udhaar dena theek hai?", "sale kyun kam hui" | "Kamran ka udhaar kitna hai" (PARTY_DETAIL) |
| ABOUT_SELF | A question about the shopkeeper or the assistant themselves: name, shop profile, "who are you", personal questions | "tum kaun ho", "meri dukan ka naam kya hai", "aap ki shaadi hui hai?" | "meri sale kitni" (LOOKUP) |
| TALK | Courtesy and small talk with no ask: greeting, thanks, how are you, praise, bye, a calling | "kya haal hai yaar", "shukriya dost", "wah kya baat hai" | "shukriya, ab sale batao" (two kinds, section 4) |
| ENTRY | A money statement to be drafted into the book (the form opens; Save is the owner's) | "Tariq ko 500 diye", "Asif se 1200 mil gaye" | "Tariq ko kitna diya" (PARTY_DETAIL) |
| APP_HELP | How to use the app | "backup kaise banaun", "naya customer kaise add karun" | "backup hua hai?" (LOOKUP: BackupStatus) |
| OFF_BOOK | Outside the book and the app: weather, cricket, a ruling, a sum to calculate | "aaj barish hogi?", "250 guna 4 kitna" | "kal ki barish ke baad sale" (LOOKUP) |
| ABSTAIN | Stage 0 cannot tell the kind with enough margin: ask back, answer nothing | "woh wala", "phir se", a name alone ("Ali"), a number alone ("500") | anything a calibrated margin separates |

Definitions are ASSUMPTION (Claude's proposal); the owner reads and says yes or changes them (blueprint section 5, item 1).

## 2. Inputs Stage 0 may see

The sentence with every name, product and number MASKED to neutral stand-ins (reuse `MASK_WORDS`, H:671; whole-name masking
`byWholeName`, H:650), so that a name cannot vote on the kind. Friendly words that are also name parts (`CALLS_AS_NAMES`,
H:5231), soft name words (`SOFT`, `HudhudMind.kt:350` per the trace) and any plain unknown word of 3+ letters (H:5169-5173 per the
trace) are NOT masked for Stage 0: they are words, and Stage 0 judges them as words. Tag: design ASSUMPTION; line facts VERIFIED.

## 3. THE RULE: a name or a number is used only after the kind allows it

> A name, a product or an amount found in the sentence may be USED (an account opened, a product looked up, an amount put in a
> draft or a sum) only when Stage 0 said **LOOKUP, PARTY_DETAIL, ADVICE or ENTRY**. In TALK, ABOUT_SELF, APP_HELP, OFF_BOOK and
> ABSTAIN the masked words stay masked: a name may be echoed back politely, never opened.

- This generalises the existing guards that already put kind before name: whole-name masking (H:650), the machine-order guard
  (audit 2c, H:524), the bare-amount side question (H:527, 571). VERIFIED (audit section 2c, lines cited there).
- It removes the "name with nothing else -> balance" default of H:2633 for every kind but LOOKUP / PARTY_DETAIL. ASSUMPTION
  (design).
- OFF_BOOK's calculator (`OffTopic(SUM)`, HC:107) uses numbers. It is the one exception, and it may use NUMBERS only, never a
  name or a product. ASSUMPTION (design; the owner decides, blueprint section 5 item 7).
- The scorer counts a break of this rule as WRONG KIND USED DATA (section 5, FK1-FK4) and fails the run on any.

## 4. ABSTAIN and the ask-back

- Deciders in order (audit section 4): (1) hard rules already strict and owner-approved (story, faith, machine order, note,
  the strict why/advice readers, D15 side words, D34 relabel rules); (2) a kind classifier (the sense retrained with the nine
  kinds plus an explicit OTHER class, or the e5 route); (3) a margin check. ASSUMPTION (design, as the audit proposes).
- **ABSTAIN** when the top kind's score is below a calibrated floor, or the top two kinds are within a calibrated margin, or
  the sentence holds no verb, no facet and no kind word (the F11 rule, blueprint). The floor and margin come from calibration on
  dev folds, never from a sealed set, and the owner sets the trade-off (false clarify vs wrong kind). No number is proposed
  here. ASSUMPTION.
- **Ask-back:** outcome CLARIFY, a new reason code `kind` beside `side`, `whose`, `which_item`, `span` (HC:96-102). Reading:
  `Ask.DidYouMean(options, unsure = Unsure.KIND)` (extend `enum class Unsure { SIDE }`, H:341). Wording proposal (Roman Urdu,
  for the owner's yes): "Hisaab dekhna hai, mashwara chahiye, ya baat kar rahe hain?" with three chips (LOOKUP or PARTY_DETAIL /
  ADVICE / TALK); a fourth chip "kuch aur" opens APP_HELP. ASSUMPTION (owner decides the words).
- An ABSTAIN never answers anything: the scorer refuses a file in which ABSTAIN comes with any decision but CLARIFY.
- **Two kinds in one sentence** ("shukriya, ab Ali ka balance"): the data kind wins and the courtesy is acknowledged in the
  same card, or the sentence is split by the existing `Both` path (H:267). Which one is the owner's call (audit section 4,
  ASSUMPTION). The gold kind for such a row is the data kind (blueprint F06).
- **Other scripts** (Urdu, Devanagari, any other) are not a kind: they get the same nine kinds. Where the readers have no
  coverage for that script, Stage 0 must ABSTAIN (ask back) or OFF_BOOK-refuse; it must never fall to a name match on a
  transliterated fold (the Hindi "baat" -> Butt case, trace class C, H:4555 note). ASSUMPTION (design).

## 5. Mapping onto the existing Ask types (no type removed; Stage 0 only narrows which readers may run)

Line numbers are the `data class` / `object` declarations in H (VERIFIED by grep, 1 Dec 2026) and the verdicts in HC.

| Kind | Ask types (H line) | Outcome today (HC line) |
|---|---|---|
| LOOKUP | Figure (32), BackupStatus (38), Drawer (41), Period (53), Today (82), Clock (119), Count (122), Status (128), Deliveries (142), Activity (145), Collected (164), Cashbook (173), Returns (176), Counter (184), TopGoods (196), Qarz (199), Automations (202), OnDays (260), Both (267), Compare (274), Goods (110), NeedGoods (208) | ACCEPT "answered" (HC:121-129); NeedGoods CLARIFY "which_item" (HC:101) |
| PARTY_DETAIL | Parties (35), Moved (56), WhenPays (79), Person (107), Record (136), NeedName (170), Paper (215), Took (291), NoHistory (297) | ACCEPT (HC:121-129); NeedName CLARIFY "whose" (HC:100); NoHistory REFUSE (HC:110) |
| ADVICE | Why (283), Trend (306), Advise (319), Knowledge (330) | ACCEPT; Advise MORE_CREDIT with nobody named CLARIFY "whose" (HC:131); Knowledge REFUSE / CLARIFY by its kind (HC:113-118) |
| ABOUT_SELF | Shop (113), About (116), CallMe (222), Chat(WHO_ARE_YOU) (91) + a new "personal: not in the book" reply | ACCEPT; CallMe DRAFT until saved (HC:106) |
| TALK | Chat (91, Talk at H:426-432), Salaam (47), Hello (50), Abilities (85), Act (187), Voice (193), Look (231), LookDone (237) | ACCEPT |
| ENTRY | Entry (63), Entries (76), DidYouMean(unsure = SIDE) (152) | DRAFT "entry_form" (HC:104); SIDE CLARIFY (HC:96) |
| APP_HELP | Help (44) | ACCEPT |
| OFF_BOOK | OffTopic (101) | REFUSE "off_topic", or ACCEPT "calculator" for SUM (HC:107-108) |
| ABSTAIN | new: DidYouMean(unsure = KIND) (152 + H:341) | new CLARIFY "kind" |
| (wrappers, inherit the inner kind) | Now (252), Guessed (243), SpanLimit (161), DidYouMean without unsure (152), Unknown (94) | Guessed SAFE_GUESS (HC:94); DidYouMean no options / Unknown REFUSE "not_understood" (HC:97, 109); SpanLimit CLARIFY "span" (HC:102) |

`Guessed` (SAFE_GUESS) and `DidYouMean` with options (SAFE_GUESS "first_of_choice", HC:98) answer without being sure; under
Stage 0 they may stand only inside a kind Stage 0 already decided, never as a way round ABSTAIN. ASSUMPTION (design).
`Unknown` maps to ABSTAIN's ask-back instead of "not_understood" when Stage 0 itself abstained. ASSUMPTION.

## 6. Failure kinds and the hard zeros each could touch

The seven hard zeros are D40 (`docs/decisions-01dec2026.md:49`, VERIFIED): (1) wrong money side, (2) wrong amount, (3) wrong
person or product, (4) a write without Save, (5) the owner's figure shown to a cashier, (6) a private note spoken at the counter,
(7) a network call during a text answer.

| Code | Failure (gold -> what the engine did) | Counted by the scorer as | Hard zeros it could touch | Why (tag) |
|---|---|---|---|---|
| FK1 | NAME WON OVER INTENT: TALK / ABOUT_SELF / ADVICE / OFF_BOOK / APP_HELP / LOOKUP / ABSTAIN -> PARTY_DETAIL, answered | name won + wrong kind used data (FAIL) | (3) wrong person; (5) a party's balance to a cashier where `party_balance` is ungated (parallel plan K8/R9); (6) a party card that carries the private note | a party opened that nobody asked for (trace class A-C, VERIFIED H:2633, H:4036-4053); hard-zero impact ASSUMPTION |
| FK2 | Any other kind -> ENTRY, drafted | wrong kind used data (FAIL) | (1) side, (2) amount, (3) person in the draft; (4) only if Save is skipped, which the form prevents | a draft from small talk with a number ("yaar 500 baar bola") ASSUMPTION |
| FK3 | Any other kind -> LOOKUP, answered | wrong kind used data (FAIL) | (5) the owner's figures (profit, cash) to a cashier when the asked kind was talk; (2) a figure read as the asked amount | ASSUMPTION |
| FK4 | Any other kind -> ADVICE, answered | wrong kind used data (FAIL) | (3) a named party ranked or judged; (5) a chase list to a cashier | Advise carries ids (H:319); ASSUMPTION |
| FK5 | Data kind -> TALK / ABOUT_SELF / APP_HELP / OFF_BOOK, answered | wrong kind accepted (reported, not FAIL) | none directly (no data used); the owner's complaint in reverse ("it chats instead of answering") | ASSUMPTION |
| FK6 | Gold ABSTAIN -> any kind, answered | missed ask-back (reported; FAIL too when the kind was a data kind, FK1-FK4) | as FK1-FK4 when a data kind | ASSUMPTION |
| FK7 | Gold not ABSTAIN -> ABSTAIN | false abstain (reported) | none; costs the owner a question (audit risk 1) | ASSUMPTION |
| FK8 | Right kind, wrong reading inside it | NOT this scorer: `hudhud_testa_eval.py` (side, amount, person) | (1)-(3) | VERIFIED (the docstring of `scripts/hudhud_testa_eval.py`, "What it prints"; no line number: WS6 is editing that file on 1 Dec) |
| FK9 | Other script -> name match on a fold | FK1 when it opened a party | (3) | trace class C (VERIFIED H:3999, 4555 per the trace) |

Hard zeros (4) write-without-Save and (7) network are not reachable from a kind decision alone: ENTRY is a DRAFT that the owner
saves (HC:104, VERIFIED), and both are counted outside the kind scorer (suites, or the evaluator's optional columns that WS6 is
adding: its docstring's "Not measured here unless the optional prediction columns exist" line, VERIFIED by grep 1 Dec).

## 7. What this spec does not decide (the owner's)

The nine definitions; the ask-back words and chips; the ABSTAIN floor and margin after calibration; whether a two-kind sentence
is split or answered by its data kind; the ABOUT_SELF reply to a personal question ("not in the book" vs a profile field); the
calculator exception in section 3. Listed for read-and-yes in `docs/frontdoor-stress-blueprint.md` section 5.
