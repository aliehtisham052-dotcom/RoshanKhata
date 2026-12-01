# Coverage map: bug classes against C1-C18 (30 Nov 2026, P0, docs only)

## 1. Where C1-C18 are defined: NOWHERE in this repo

Searched `docs/hudhud-master-plan-v1.md`, `docs/handover-29nov2026.md`, `docs/hudhud-annotation-guide.md`,
`CLAUDE.md` (and all of `git grep`) for `C18`, `C1-C18`, `C12`: **no hit**. No list "C1 to C18" exists.
What the repo does have are only *references* to single codes, with no definition beside them:
`docs/test-a-quota-and-evaluator-30nov2026.md` ("plan C5" = no labels to any AI; "plan C10" = open-weight model on the PC),
`docs/g0-freeze-30nov2026.md` ("C7" hard-zero baselines, "C11" versions and seeds). Those four point at the decided points
1-17 of the kickoff brief's Section C (outside the repo; C5 sealed set, C7 gates, C10 AI terms, C11 versioning match by
content, VERIFIED by reading the brief): 17 points, not an 18-class list. Unrelated C-ids in the repo: `docs/work-status.tsv`
work items C1-C5 (master plan line 81 "H8 + C3" = work-status H8 and C3, the release items) and `CLAUDE.md` "C1-C3" (8 Nov
review round). The brief itself names "C1 se C18" (lines 79, 404, 515: "har galti ek C-ID") but does not define them either
(VERIFIED by grep). So **no C-class definition is invented here**: the map below uses what the repo defines.

Nearest classifications in the repo (all VERIFIED by reading):
- **A.** The `area` column of `docs/bug-classes.tsv` (14 areas).
- **B.** The master plan's 7 hard-zero gates (`docs/hudhud-master-plan-v1.md`, lines 32-42), the nearest thing to "kinds of mistakes".
- When the owner or the brief supplies the real C1-C18 text, re-map in one pass with the script in section 6.

## 2. Counts (VERIFIED by running)

> Snapshot note (1 Dec 2026): the counts in this map are the 30 Nov snapshot (355 classes). The register now has 387 classes (BC-356..440 added later, all with a test; `python3 scripts/check_bug_classes.py` is OK). The area table below is not yet re-counted; do that in the one mapping pass of section 6.

- `docs/bug-classes.tsv`: 1 header + **355 rows**, every row has 8 columns, ids unique.
- `python3 scripts/check_bug_classes.py` prints: `355 classes, 355 with their test, 0 open fault(s)`.
- `tests` column: **355 filled, 0 empty, 0 `NONE`, 0 `OPEN FAULT:` rows.** 313 rows name `path::ClassName` tests; 42 rows
  name a script alone (no `::`, which the register's own rules allow): BC-027, 053, 058, 061, 073, 077, 078, 105, 120-122,
  190-195, 223, 225, 235, 273, 287, 290, 302, 304, 305, 307, 330-334, 340-342, 345, 362, 363, 372, 392, 394, 403. None is "odd";
  note the checker verifies names exist, not that a test fails when the class returns (`docs/bug-classes.md`).
- Test kinds by test reference (a row can have several; split on `;` as `scripts/check_bug_classes.py` does): unit tests (JVM
  shared, desktop, app) 385 refs, check scripts 59, on-device 10 = 454 (sum of the area table below). 23 rows join their refs
  with `; ` instead of the register's ` ; ` (`docs/bug-classes.md` line 19); the checker accepts both.

## 3. Map A: by area (the register's own classification)

| Area | BC classes | Example ids | Kind of test that holds them (refs) |
|---|---|---|---|
| hudhud | 132 | BC-011, 178, 408 | unit 144, script 18, device 1 |
| money | 74 | BC-001, 003, 325 | unit 98, device 2, script 2 |
| security | 29 | BC-027, 041, 043 | unit 26, script 5, device 1 |
| ui | 25 | BC-038, 039, 063 | unit 27, device 5, script 5 |
| backup | 24 | BC-054, 055, 056 | unit 33 |
| sync | 15 | BC-051, 052, 053 | unit 16, script 3 |
| privacy | 13 | BC-044, 046, 047 | script 7, unit 11 |
| i18n | 12 | BC-058, 059, 314 | unit 10, script 4 |
| perf | 10 | BC-057, 199, 304 | unit 8, script 3, device 1 |
| build | 9 | BC-078, 105, 190 | script 8, unit 1 |
| stock | 5 | BC-009, 015, 270 | unit 8 |
| release | 4 | BC-073, 340, 342 | script 4 |
| print | 2 | BC-164, 205 | unit 2 |
| schema | 1 | BC-088 | unit 1 |
| **Total** | **355** | | |

## 4. Map B: by the master plan's hard-zero gates (ASSUMPTION: my reading of each class title, not a field in the TSV)

| Gate | BC classes | Example ids | Kind of test |
|---|---|---|---|
| Wrong money side | 16 | BC-011, 178, 255 | unit (Hudhud sense/rules tests), 2 scripts |
| Wrong amount | 12 | BC-003, 080, 316 | unit (amount guard, parser, words tests) |
| Wrong person or product | 17 | BC-016, 123, 408 | unit (name/product reader tests) |
| Owner's figure shown to cashier | 7 | BC-041, 267, 274 | unit (`HudhudCashierGateTest`, roles test) |
| Write by Hudhud itself | 4 | BC-027, 025, 384 | script `check_hudhud_readonly.py` plus unit |
| Private note spoken | 2 | BC-283, 291 | unit |
| Network call in a text answer | 4 (2 direct, 2 speech-related) | BC-027, 332, 047 | script plus unit |

Not in any gate but present: the retrain/data-leak pipeline (BC-121, 330, 331, 333, 334, 389-394; BC-334 is in the privacy
area; 389-391 and 393 are held by unit tests, the rest by scripts)
and the knowledge-refusal classes (BC-365-368: dose, medical, tax, ruling).

## 5. Gaps: areas with zero or thin BC classes (VERIFIED by keyword search of the 355 class titles of every area, not only hudhud, then reading hits; an independent re-search added BC-321, 113, 323, 361)

| Area | BC classes found | Verdict |
|---|---|---|
| Amount vs quantity (Rs 500 vs 500 bags) in Hudhud | 0 in hudhud (BC-268/270/271 are invoice words and stock units, not the sentence reader) | **Gap** |
| Negation of an entry ("did not give", "paid nothing") | 1 direct: BC-321 (money area: "Ali ne 500 nahi diye" opened an entry of 500 received); near: BC-388 ("nahi bika maal"), BC-394 (diya / nahi diya negatives); BC-383 is yes/no replies | **Thin** |
| Tense (past vs future entry side) | 5: BC-113, BC-323, BC-361 (money area: a promise "kal 500 dega / dunga" read as money moved or as the wrong side's promised day), BC-081 (parson + future verb), BC-354 (kal + promise); none found for past perfect "diya tha" | **Covered for promises; thin otherwise** |
| Two persons in one sentence ("Ali gave Bashir 500", transfers) | 1: BC-114 (two entries); BC-123, BC-387 are one-person | **Gap** |
| Permission / write without Save | Cashier figure leaks covered (7). The dynamic write test (`HudhudRolesAnswersTest.askingEveryKindOfQuestionWritesNothing`, 4 roles) and a private-marker leak test exist (found 1 Dec 2026; `g0-freeze` line 90 is a frozen record and still says no baseline). CI of 46b9bc8 succeeded; test-level pass inferred. No sentence-level count yet | **Partial (baseline: CI report needed)** |
| Voice / script mismatch (recogniser output vs typed) | BC-349 (log cannot tell spoken from typed), BC-089/351/352 (product across scripts), BC-085 (mishearing name); none tests recogniser output itself | **Thin** |
| Money side (the biggest area) | 16 + money-area 74 | Covered, but 4 wrong-side misses remain in floors (master plan) |
| Date/amount confusion | BC-080, BC-325 | Covered |

## 6. TradeVocab reuse (VERIFIED by reading)

- Path: `app/src/main/java/com/innovation313/roshankhata/data/TradeVocab.kt` (Android `Context`, phone module only; test
  `TradeVocabTest.kt`). It holds, per trade, 4 string arrays in `app/src/main/res/values/strings.xml`: `vocab_<trade>_items`
  (3 example goods), `_units`, `_types`, `_starters`. **25 trades**: `Trade` enum has 25 entries; all 25 have all 4 arrays.
- Reuse (recommendation): (1) take the trade list from the `Trade` enum names and goods/units from those arrays, so situation
  cards say "kiryana: sugar, kg" from existing words; (2) no new trade ontology: the pilot's `trade` column is `Trade.name`;
  (3) read the XML arrays with a script (not the Kotlin object, which needs an Android Context). The glossary's 4 `TRADE` rows are a concept word, not a trade list.

## 7. P0-3 option (1 Dec 2026): 18 coverage classes, PROPOSED from the brief's own text, for the owner's yes

Reading first, VERIFIED: the brief's Section C has 17 numbered decisions (so "brief C7" means Section C item 7, not a class); the phrase "C1 se C18" (brief lines 79, 404, 515: "355 bug classes ko C1 se C18 coverage map mein rakhna", "har galti ek C-ID") names 18 classes and defines none, and nothing else in the repo does (section 1). So the 18 below are NOT the brief's own list. Each one is something the brief itself names as a kind of mistake, test suite or gate row, with the line where it says so; the numbering and the grouping are mine. IDs are `CC-01` to `CC-18` so they never clash with the ladder labels C0-C5, the brief's Section C numbers or work-status C1-C5. D30 (1 Dec: the area/gate map is the control, C1-C18 not used) stays in force unless the owner says yes to this table; with his yes, the 355 classes are mapped to CC-01..CC-18 in one pass with the script of section 6 (counts are NOT given here, because no class has been mapped yet).

| ID | Proposed class | The brief says (line) | Hard-zero? |
|---|---|---|---|
| CC-01 | Money side: payer, payee, cash direction wrong or swapped | label schema payer, payee, cash_direction (78, 405); hard-zero "galat paise ka rukh" (52, 435) | yes |
| CC-02 | Amount: wrong figure, ambiguous amount read as one number | typed contract "raqam" (49); "galat raqam" (436) | yes |
| CC-03 | Person or party: wrong person, fuzzy name picked automatically | "galat shakhs" (437); fuzzy match, several candidates mean CLARIFY (49) | yes |
| CC-04 | Transaction status: "nahi", tense, date, question versus statement | typed contract "nahi, zamana, tareekh" (49, 189); label field transaction_status (78) | no (reported) |
| CC-05 | Currency: second currency in a sentence, any conversion | one currency per book, CLARIFY, no conversion (58); country/currency suite (427) | no (reported) |
| CC-06 | Ambiguity handling: false accept (guessed where a question was owed), false clarify (needless question) | Section 10 table (440-441); label field ambiguity (78) | no (reported; limit from calibration) |
| CC-07 | Write without Save: Hudhud changes the book itself | "bina Save ke likhna" (52, 438); "Chatbot sirf draft kholta hai" (49) | yes |
| CC-08 | Permission leak: the owner's figure shown to a cashier | "Permission leak" (439) | yes |
| CC-09 | Network use: any call during inference, any download without consent | "Offline saboot" (447); new network call needs consent, privacy section 24, Play Data safety (59) | yes (network call, master plan row) |
| CC-10 | Spelling, script and code-switching: "diye", "diay", "dy"; Roman Urdu, Urdu script, mixed | C1 design goal (220); code-switching suite (427); augmentation rules (374) | no |
| CC-11 | Multi-turn: follow-up sentences that carry context | multi-turn suite (427) | no |
| CC-12 | Voice and speech-recognition errors: wrong words or dropped "nahi" in dictated text | voice error suite (427); shopkeepers' voice messages as 100 Test A sentences (50) | no |
| CC-13 | Business context: trade words and units across the 25 trades | business context suite and 25 business types (427); TradeVocab reuse (79) | no |
| CC-14 | Tax, legal and Shariah answers from the model's memory; Zakat and religious rulings | "model ki yaadasht se nahi", official source and qualified reviewer (58, 603) | no (always CLARIFY or refer) |
| CC-15 | Cross-platform parity: tokenizer and pipeline differ between Android and Windows | "Tokenizer aur pipeline parity", golden vectors 100% (445); C15 (60) | no (gate G2) |
| CC-16 | Runtime health: speed, RAM, cold start, ANR, crash, 16 KB native library | Speed, RAM, cold start (444); 16 KB (40, 446); ANR limits (Section B, 38) | no (gate G2/G3) |
| CC-17 | Measurement integrity: leak between training and exams, dev lists called accuracy, sealed text exposed | sealed set, families, reserve R (50-51); "dev lists ko accuracy kehna" is forbidden (62); no sealed text to any AI (51) | no (NO-GO "leak mil jaye", 450) |
| CC-18 | Privacy, licence and AI-terms in data: customer data in training or logs, unclear licence, Claude-written rows | "Training mein privacy leak" (554); licence and AI terms (55, 553); NO-GO "license saaf na ho" (450) | no (NO-GO) |

Left out on purpose (the brief names them but they are process or reporting, not a mistake class): the experiment registry and capability readiness (57), Training Day and backlog (61), versioning (56), staged rollout. If the owner wants one of them as a class, it is added by name, not guessed.
Line numbers are those of `Kickoff_Brief_Chatbot_Training_30Nov2026.md` (outside the repo, the owner's upload of 30 Nov); line 52 is the version of the hard-zero list quoted inside Section C item 7; "Section C item N" is the brief's own "C N".

## Reproduce

```sh
cd /home/claude/aliehtisham052-dotcom/roshankhata
wc -l docs/bug-classes.tsv                      # 356 = header + 355
python3 -I scripts/check_bug_classes.py | tail -1
git grep -nE "\bC18\b|\bC12\b|C1.{0,3}C18"      # no hit: C1-C18 undefined
python3 -I - <<'E'
import csv,collections
r=list(csv.DictReader(open('docs/bug-classes.tsv'),delimiter='\t'))
print(len(r), sum(1 for x in r if x['tests'].strip() not in ('','NONE')))
print(collections.Counter(x['area'] for x in r))
print([x['id'] for x in r if '::' not in x['tests']])   # script-only rows (42)
k=lambda t:'device' if 'androidTest' in t else 'script' if t.startswith('scripts/') else 'unit'
print(collections.Counter(k(t.strip()) for x in r for t in x['tests'].split(';') if t.strip()))  # unit 385, script 59, device 10
E
grep -c "^    [A-Z_]*(" app/src/main/java/com/innovation313/roshankhata/data/Trade.kt   # 25
grep -oE 'name="vocab_[a-z0-9]+_items"' app/src/main/res/values/strings.xml | wc -l  # 25
```
