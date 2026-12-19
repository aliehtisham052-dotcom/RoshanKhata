# Label basis, group T (small talk and actions): 13 meanings in the bank + `name_story` (1 Dec 2026, WS2)

Status: PROPOSED (docs only, plus the mechanical T.acts and T.greet checks in `scripts/hudhud_bank_relabel_check.py
--neighbours`). Nothing here labels, trains or changes a bank row. WS2 of `docs/archive/parallel-plan-all-meanings-01dec2026.md`
(D41). Tags: VERIFIED or ASSUMPTION. Every example sentence is INVENTED (`claude-input`). Common facts:
`docs/label-basis-P.md` s.0.

## 0. Group T facts and the decision that comes first

| Fact | Value | Source |
|---|---|---|
| Rows | 2,645 all languages; 577 ur-Latn or en; 2,068 other seven | VERIFIED C3 |
| Risk | class C; no data, no gate (replies and animations) | skill map rows 1-10, 63-65 |
| Money-rule boundary | 0 T rows are read as an M meaning | VERIFIED C4 |
| Neighbour check T.acts | act_fly 46 rows: 28 AGREE / 0 DISAGREE / 18 ABSTAIN; act_dance 46: 30/0/16; act_jump 45: 22/0/23 | VERIFIED `--neighbours` run, 1 Dec |
| Neighbour check T.greet | salaam 44: 42/0/2; thanks 44: 37/0/7; bye 42: 30/0/12 | same run |
| Plan recommendation | T stays RULE-ONLY (not learnt); owner item O4 decides | plan s.1, s.7 risk R4 (ASSUMPTION: Claude's reading of the terms, not legal advice) |
| `name_story` | in the engine (H:2354) and the label map, 0 rows in the label files | VERIFIED plan K10; C3 |

**The decision first (O4).** If T stays rule-only (recommended), no T row ever becomes a training target AS a T meaning,
so a per-meaning label basis is not needed. The rows may still help the front door (WS1) as coarse "small talk, not a data
ask" negatives; then the only label that matters is that coarse kind, and its basis is section 3 option A. If the owner
chooses to learn T, section 3 option B applies.

## 1. The meanings, their basis and rows

| # | meaning | dispatch | rows all / ur-Latn+en / other 7 | basis if learnt | coarse kind if rule-only |
|---|---|---|---|---|---|
| 1 | who_are_you | H:2339 | 207 / 46 / 161 | R+Hm | small talk |
| 2 | abilities | H:2340 | 207 / 46 / 161 | R+Hm | small talk (its card reads reports, AB:597: answered by C0 either way) |
| 3 | how_are_you | H:2341 | 207 / 46 / 161 | R+Hm | small talk |
| 4 | can_talk | H:2342 | 206 / 46 / 160 | R+Hm | small talk |
| 5 | address | H:2343 | 198 / 43 / 155 | R+Hm | small talk |
| 6 | salaam | H:2344 | 198 / 44 / 154 | R+Hm (neighbour rule) | small talk |
| 7 | hello | H:2345 | 198 / 40 / 158 | R+Hm | small talk |
| 8 | thanks | H:2346 | 203 / 44 / 159 | R+Hm (neighbour rule) | small talk |
| 9 | bye | H:2347 | 199 / 42 / 157 | R+Hm (neighbour rule) | small talk |
| 10 | praise | H:2348 | 202 / 43 / 159 | R+Hm | small talk |
| 63 | act_fly | H:2434 | 207 / 46 / 161 | R+Hm (neighbour rule) | action |
| 64 | act_dance | H:2435 | 207 / 46 / 161 | R+Hm (neighbour rule) | action |
| 65 | act_jump | H:2436 | 206 / 45 / 161 | R+Hm (neighbour rule) | action |
| - | name_story | H:2354 | 0 / 0 / 0 | none (no rows) | - |
| | **total** | | **2,645 / 577 / 2,068** | | |

R+OW: not chosen. Plain R: allowed for the coarse kind under option A once the sample passes (below).

## 2. The rule per meaning

| meaning | decides | invented yes | invented no (what it is) |
|---|---|---|---|
| who_are_you | who the assistant is or its name ("tum kaun ho, tumhara naam") | "tum kaun ho" | "is dukaan ka malik kaun" (owner_name, I) |
| abilities | what it can do ("kya kya kar sakte ho") | "tum kya kya kar sakte ho" | "gahak kaise add karte hain" (help_howto, I; close pair, HudhudSenseTest.kt line 55) |
| how_are_you | its well-being ("kaise ho, kya haal hai") | "kya haal hai" | "khate ka kya haal hai" (a data ask: book_summary, S) |
| can_talk | whether it can talk or listen ("baat kar sakte ho, bol sakte ho") | "kya tum bol sakte ho" | "Urdu mein bolo" (a setting, not in the label files) |
| address | how the user should call it ("tumhe kya keh kar bulaun") | "aap ko kis naam se bulaun" | "hello" alone (hello; close pair, line 57-58) |
| salaam | the Islamic greeting (engine SALAAM list, H:4839) | "assalamualaikum" | "hi" (hello) |
| hello | hello, hi, hey (engine HELLO list, H:4845) | "hello ji" | "assalam" (salaam) |
| thanks | thanks words (engine THANKS, H:4986) | "shukriya bhai" | "thanks, ab Bilal ka hisaab batao" (a data ask carried in small talk: the data ask wins; WS1 family) |
| bye | farewell (engine BYE, H:4999) | "khuda hafiz" | "bye" inside a name or word ("byepass": whole words only, tested) |
| praise | praise ("shabash, zabardast, well done") | "shabash, bohat acha" | "acha" alone (agreement, ASSUMPTION: no meaning; human) |
| act_fly | fly verbs (engine ACT_FLY, H:2918) | "zara udo" | "maal ud gaya" (a figure of speech; human) |
| act_dance | dance verbs (engine ACT_DANCE, H:2920) | "nacho zara" | - |
| act_jump | jump verbs (engine ACT_JUMP, H:2922) | "ek jump karo" | a "trick" or somersault ask: which action? -> CLARIFY or out (human) |

**Mechanical rules added (T.acts, T.greet):** one action verb, or one greeting word, from the engine's own lists (Latin
forms) must fire; two or none -> ABSTAIN. Note the engine's `actMove` also requires every other word of the sentence to be
an action/please/quiet word (H:2915), a stricter rule than this flip detector. The 57 act ABSTAIN rows are mostly forms the
engine's lists do not hold ("ud ja", "udd", "bhangra", "thumka", "chhalang", "qalabazi", "trick"); the 21 greeting ABSTAINs
likewise ("alvida", "aslam alekum", "meherbani", "tanks", "buy buy"). Each is a person's call: a word the owner confirms is
added to the ENGINE list first, then here (the drift test refuses a word the engine lacks).

## 3. Human check size

**Option A, rule-only (recommended):** the coarse kind ("small talk / action, not a data ask") on the 577 ur-Latn/en rows:
- 100% of the 78 neighbour ABSTAIN rows and of any row whose engine proposal is a data meaning (that row is a front-door
  case, not small talk);
- a seeded sample of 60 of the rest -> 0 wrong bounds the share of hidden data asks at 3/60 = 5.0% (95%).
**Option B, learnt:** as group I: 100% of non-AGREE and ABSTAIN rows; a seeded sample of 78 AGREE rows, 6 per meaning ->
3/78 = 3.8% for the group; escalation to 100% of a meaning after one wrong row.

## 4. Disagreement rule

As `docs/label-basis-P.md` section 4: the human wins; unsure (salaam vs hello, a "trick") -> CLARIFY or out (for small talk,
out is simpler: nothing is lost, C0 answers it); a row the human reads as a data ask leaves T and goes to WS1's casual-talk
evidence, never to a data group's pool by this check.

## 5. What the owner reads and says yes to

| # | Item | Effort | Rows |
|---|---|---|---|
| T-1 | O4: T rule-only (recommended) or learnt | yes/no | all 2,645 |
| T-2 | The engine's greeting and action words (section 2 lists) | one yes, or words to add | 267 rows in the clusters |
| T-3 | Read the 78 ABSTAIN rows + 60 (option A) or 78 (option B) sample | about 12 minutes for 138-156 rows (ASSUMPTION, 182-in-15-minutes pace) | 138-156 |
| T-4 | `name_story`: bring into the label files or retire (O5) | yes/no | 0 today |

## 6. What stays C0

- All of T under option A (the rules answer every T meaning today; nothing learnt).
- The 2,068 rows of the other seven languages under option B until a reader checks them; under option A they are used as
  coarse negatives only after the same 60-row sample per language by a reader of it.
- `name_story` (no rows).

## 7. Owner readout (Roman Urdu)

1. Small talk (salaam, hello, shukriya, khuda hafiz, kaise ho, tum kaun ho) aur harkat (udo, nacho, jump) ko sirf rules hi chalayen, model na seekhe. Theek? (T-1)
2. Engine ke alfaaz: salaam = assalam/salam/aoa; shukriya = shukriya/thanks/jazakallah/meharbani; khuda hafiz = allah hafiz/bye/phir milenge. Kuch aur alfaaz jo dukaan par chalte hain? (T-2)
3. "trick dikhao" ya "qalabazi" kaunsi harkat hai, ya koi bhi nahi? (insaan ka faisla)

## 8. Commands

- `python3 -I scripts/hudhud_bank_relabel_check.py --neighbours [--neighbours-out /tmp/nb.tsv]`; tests
  `python3 -I scripts/test_hudhud_bank_relabel_check.py` (24 pass, 1 Dec 2026).
- Row counts: C1-C3 of `docs/label-basis-P.md` section 8.
