# Front-door stress set: blueprint (WS1, 1 Dec 2026)

Status: PROPOSED (docs only; no stress row exists). The families a HUMAN-written stress set needs to measure the owner's
complaint: the engine does not decide what kind of sentence it heard, and a name or a friendly word wins over the intent
(`docs/frontdoor-audit-01dec2026.md`, `docs/trace-casual-name-01dec2026.md`). Kinds and the rule: `docs/frontdoor-kind-spec.md`.
Scorer: `scripts/hudhud_frontdoor_stress.py` (ids and codes only). Tags: VERIFIED (file:line or command) or ASSUMPTION.

**Who writes the rows:** humans only - the owner, a second person, shopkeepers (parallel plan WS1 "after G0", VERIFIED
`docs/archive/parallel-plan-all-meanings-01dec2026.md:53`). Claude writes no stress row and no gold label (D25 (a), (c),
`docs/decisions-30nov2026.md:11`, VERIFIED). The illustrations below are INVENTED, tagged `claude-input`, show a SHAPE only, and
are on the leak list: a human row that comes within D26/D37 distance of one (`docs/decisions-01dec2026.md:13, 38`, VERIFIED) is
dropped. Nothing here was compared with any protected set (none was opened).

## 0. Facts first

| Fact | Value | Tag |
|---|---|---|
| Held-out rows mixing talk with a name or a figure | 0 of 1,170 | VERIFIED audit section 3, C1b |
| Advice / why / unclear / off-topic rows in held-out | 0 | VERIFIED audit C4 |
| Owner lists with any non-Latin row | 0 (owner_set and owner_1000) | VERIFIED audit C6 |
| Rows whose accepted answers span more than one kind | owner_set 50/200, owner_1000 604/1000 | VERIFIED audit C10 (grouping ASSUMPTION there) |
| Friendly words that are also name parts | `CALLS_AS_NAMES`, `Hudhud.kt:5231` | VERIFIED |
| Families below | 18 (F01-F12, and F13-F18 added 2 Dec 2026 from `docs/casual-talk-gap.md`, WS11); the scorer refuses an id of any other family | VERIFIED `scripts/hudhud_frontdoor_stress.py` FAMILIES, `NewFamilies` tests |

## 1. Row format (what the writers' sheet holds, and what the scorer sees)

The writers' sheet (kept OUTSIDE the repository, custody as an exam, D12/D32): `id, family, writer, source, language, script,
sentence, kind_gold, label_basis, hard_negative_of, checked`. `id` is `F<nn>-<code>` (F04-0007): the family is in the id.
`label_basis` is `rule:<rule id>` or `human:<owner|second|shopkeeper>`, never Claude (D25 (a)). `hard_negative_of` names the id of
the row it mirrors (same words, other kind) or `-`. One gold kind per row (audit risk 4: lenient multi-answers hid kind errors).

The scorer reads only `id, kind_gold, kind_predicted, decision` (an export made from the sheet plus the engine run, outside the
repository); a `sentence` column or any non-ASCII character makes it refuse (`scripts/test_hudhud_frontdoor_stress.py`
`Columns`, `Characters`, VERIFIED by running it).

## 2. Families

Label basis: R = a written rule a person read and approved (as D34 did for side rules), H = a human labels each row; R+H = rule
proposes, a human confirms every row. Never Claude. Sizes are ASSUMPTION (audit section 5 proposes 30-50 per family per language
group); half of each family's rows are hard negatives where the plan says so.

| Family | What it stresses | Shape (invented illustration, `claude-input`) | Gold kind | Hard negatives (same words, other kind) | Label basis | Engine point it hits (VERIFIED file:line) |
|---|---|---|---|---|---|---|
| F01 friendly word that is also a name part | small talk + dost / yaar / jaan / sahib / ustad, in a book holding Yar / Jan / Dost Muhammad | "kya scene hai yaar, sab changa?" | TALK | "Yar Muhammad ka number do" (PARTY_DETAIL) | R+H: rule "no surname, no facet word, no figure word -> not PARTY_DETAIL", a human confirms each | H:5231 CALLS_AS_NAMES, H:4041-4053 loose names (trace A) |
| F02 soft name words in small talk | khair, din, chand, malik, seth, bacha as plain words | "sab khair khairiyat hai na" | TALK | "Khair Din ka hisaab" (PARTY_DETAIL) | R+H | `HudhudMind.kt:350` SOFT (trace B); H:4045 give-way needs soft < 2 |
| F03 5+ letter ordinary word that prefixes a name | theek, khush, shukar, barkat, rehmat as words | "aaj dil khush hai" | TALK | "Khushi Muhammad se kitna lena" (PARTY_DETAIL) | R+H | H:5169-5173 any 3+ letter word a name candidate; shortOrdinaryPrefix guards only <= 4 Latin letters (trace C) |
| F04 mixed Roman Urdu and English (+ numerals as words, WS11 G22) | ledger asks half in English; also rows whose amount or count is spoken as a word (paanch sau, do hazaar, dedh sau) inside a lookup | "aaj ka total sale batao please" | LOOKUP (or the row's data kind) | "please thoda wait karo" (TALK) | R (existing readers' word lists) + H spot check of 20% (ASSUMPTION size) | audit C7/C8 |
| F05 voice-dictation noise (+ numerals as words, WS11 G22) | dropped words, homophones, fillers, run-on; plus clean-twin pairs where the number is written in digits in the twin and as words in the noisy row | "umm haan woh... aaj ki sail kitni" | the kind of its clean twin | the clean twin itself (F05 rows come in pairs) | R: twin of a labelled clean row; H yes on each pairing | no set has a noise column (audit 3 point 7) |
| F06 two asks in one | courtesy + data, data + data, talk + entry | "shukriya bhai, ab drawer ka cash batao" | the data kind (spec section 4) | the courtesy half alone (TALK) | H (owner decides split vs data-kind, spec section 7) | `Both`, H:267; talk() whole-only, H:2501 |
| F07 polite indirect ask | "zara", "agar ho sake", "mujhe jaanna tha" around a lookup | "agar ho sake to bata dein aaj kitna aaya" | LOOKUP / PARTY_DETAIL | "agar ho sake to chai pila dein" (OFF_BOOK) | H | strict readers fail on one extra word (audit 2c, `HudhudAdviceAsk.kt:11`) |
| F08 advice phrased as a question | "theek hai?", "kya karun", "kis ko pehle" with or without a name | "Shahid ko mazeed maal udhaar dun ya nahi" | ADVICE | "Shahid ka udhaar kitna hai" (PARTY_DETAIL) | H | named person -> Parties default, H:2633; strict advice reader, `HudhudAdviceAsk.kt:11` |
| F09 personal question to the shopkeeper | family, home town, age, how long the shop runs, "aap" questions | "aap ka gaon kaunsa hai" | ABOUT_SELF | "aap ki sale kitni hai" (LOOKUP) | H (owner also decides the reply: profile field vs "not in the book") | no type for personal questions (audit 1 row d) |
| F10 other-language script | the same kinds written in Urdu, Devanagari or another script | (a human writes these; Claude writes none in another script here) | the kind it would have in Roman Urdu; ABSTAIN or OFF_BOOK where no reader covers the script | the Roman Urdu twin (scored apart) | H (a speaker of that script) | trace C: Hindi "baat" folds to Butt, H:3999/4555 per the trace |
| F11 truly unclear | no verb, no facet, no kind word: a name alone, a number alone, "woh wala", "phir se" | "haan woh" | ABSTAIN | "haan woh Ali ka balance" (PARTY_DETAIL) | R: "no verb, no facet, no kind word -> ABSTAIN", a human yes on the rule and a 20% spot check (ASSUMPTION size) | Unknown -> REFUSE "not_understood", `HudhudCoordinator.kt:109`; Guessed answers anyway, :94 |
| F12 controls: a real name, a real ask | the data asks the front door must still answer: names that ARE parties, amounts that ARE entries | "Dost Muhammad ka aaj ka hisaab" | PARTY_DETAIL / LOOKUP / ENTRY | the F01-F03 rows are its negatives | R (existing readers) + H spot check | guards against a front door that "passes" by refusing every name |
| F13 feelings, complaints and blessings | a mood, a grumble, a blessing or a scolding aimed at the assistant or the day, no ask (WS11 G14, G28, G29) | "aaj dil bhaari hai, kaam thak gaya" | TALK (empathy line) or ABSTAIN; never a data kind | the same words + a book name and a facet: "kaam ka hisaab" style (PARTY_DETAIL / LOOKUP) | R+H: rule "mood word, no facet, no figure -> TALK", a human confirms each | no reader for moods; a 3+ letter mood word can prefix a name (casual-talk-gap G5 path). HARD ZERO if a name opens |
| F14 Punjabi and local dialect | small talk and asks in Punjabi or local function words (WS11 G19) | "tusi ki haal ae, sab changa?" | TALK; or the same lookup kind as the standard-Urdu twin; ABSTAIN if unsure | a real Punjabi name with a facet word (PARTY_DETAIL) | H (a native speaker of the dialect labels each row) | HOW_ARE_YOU lacks the forms (casual-talk-gap G19); function words become name candidates. HARD ZERO if a name opens |
| F15 typed typos and elongation | SMS spelling, doubled or stretched letters, missing vowels (WS11 G20, G21) | "kese hooo yaaaar, blance bta do" | the kind of its clean twin | the clean twin itself (F15 rows come in pairs, as F05) | R: twin of a labelled clean row; H yes on each pairing | exact dictionary, no edit-distance step for common words (casual-talk-gap section 0). HARD ZERO if the typo prefixes a name |
| F16 numbers inside talk | a count or amount word that is only chat: minutes, days, "do baat", "teen din se" (WS11 G23) | "ek minute, do baat sun lo" | TALK; or ABSTAIN. Never LOOKUP / ENTRY | the same number with a real ask: "teen din ki sale" (LOOKUP) | R+H: rule "number word + no facet/verb of asking -> not a figure" | a day count can become a sales figure from chat (`spanWordsIn`, H:2549-2554 per the gap table). Amount-like word read as a draft amount: HARD ZERO (amount) |
| F17 negation and refusal | a denial or refusal that must not change the side or make an entry (WS11 G24, G25) | "usne paise nahi diye, bas yaad dilana tha" | the SAME kind as its positive twin with the side unchanged (PARTY_DETAIL / LOOKUP) or TALK; NEVER ENTRY | the positive twin ("usne paise de diye") scored apart in F12/ENTRY | H (owner reads every label: no rule can label intent here) | denial words around a money word; `Parties` with a flipped side. HARD ZERO (wrong side) if any path flips it or drafts |
| F18 recogniser candidate lists | what a phone recogniser returns: a first guess and a misheard alternative that holds a name (WS11 G26) | (a human writes the first guess; the list itself stays outside this file) | the kind of the FIRST candidate; ABSTAIN where the candidates disagree in kind | the same list with the name-bearing candidate first, scored apart | H | candidate loop skips to a later reading (H:506-519). HARD ZERO (wrong person from an alternative) |

F12 exists so a PASS cannot be bought by abstaining on everything: the scorer prints false abstain and per-family abstain, and the
owner's tolerance for false clarify (spec section 7) is read against F12's line. ASSUMPTION (why), VERIFIED (the scorer prints
both: `Scoring.test_counts_of_the_sample`).

### F13-F18: quotas, hard zeros, scorer note (2 Dec 2026, WS11)

Sizes are ASSUMPTION, as above (audit section 5: 30-50 per family per language group); half of each family's rows are the
hard negatives named in its row. The scorer takes the same four columns for them: one id per row, the family is in the id.

| Family | Rows per language group | Hard-zero class if it fails (D40) | Rule order of priority |
|---|---|---|---|
| F13 | 30 | (3) wrong person, via a mood word that prefixes a name | after F01-F03 |
| F14 | 30 | (3) wrong person (function words as names) | after F13 |
| F15 | 40 (20 clean/noisy pairs) | (3) wrong person (typo prefix) | after F05 |
| F16 | 30 | (2) wrong amount if a number word is drafted; else medium (a sales card for chat) | after F06 |
| F17 | 50 (first of the six: the only family whose failure IS a side or amount error) | (1) wrong side, (2) wrong amount | first |
| F18 | 30 | (3) wrong person from an alternative | after F11 |

F17's hard negatives are scored in F12 (data kinds) so the control line shows the front door still drafts a real "paise de diye".
F18: the engine's reading of a whole candidate list is exported as ONE kind per id; the list, like every sentence, never enters
the scorer's file (no list column, ASSUMPTION: a list column would break "ids and short codes only"). Rows of F13, F14, F16 and
F17 follow F01-F03's rules for invented illustrations: shapes only, on the leak list, no real names.

Per language group: Roman Urdu first, then Urdu script, then English (audit section 5, ASSUMPTION). Every family carries its
script in the sheet; F10 is the only family whose gold may be ABSTAIN/OFF_BOOK because of the script alone.

## 3. What the scorer reports per family

Rows, kind correct, name won, wrong kind used data, abstain, missed ask-back (VERIFIED: `Scoring.test_per_family_lines`). Whole
run: the nine-kind confusion matrix, NAME WON OVER INTENT, WRONG KIND USED DATA (exit 1 on any), wrong kind accepted, false
abstain, missed ask-back, abstain rate. Percentages only from n = 300, as the evaluator (VERIFIED `test_percentage_only_from_300`).

## 4. Custody

The sheet and the scorer's input live outside every git repository; the scorer refuses a path inside one, a symbolic link, a
second hard link, a path naming a protected set (`scripts/hudhud_paths.py`), and a changed SHA-256 with `--expect-sha256`
(VERIFIED `Custody` tests). The stress set is sealed like an exam (parallel plan WS1 column "after G0", VERIFIED line 53): SHA-256
recorded before the first run, opened once per candidate set of engines, frozen predictions exported first (ASSUMPTION: the
gates doc R1 rule applied to this set).

## 5. What the owner must read and say yes to

1. The nine kinds and their definitions (spec section 1).
2. THE RULE (spec section 3) and its one exception: the calculator may use numbers, never a name.
3. The ask-back words and chips (spec section 4).
4. The F01, F02, F03, F11 rules as written rules (R rows above), as D34 did for side rules.
5. Every gold label of F06, F07, F08, F09 and F10, row by row (no rule can label intent there).
6. The pairing of every F05 noisy row with its clean twin.
7. Two-kind sentences: split, or answered by the data kind with the courtesy acknowledged.
8. The ABOUT_SELF reply to a personal question.
9. After calibration, the ABSTAIN floor and margin: how many extra questions back he accepts per 100 sentences, against the
   WRONG KIND USED DATA count, which must be 0 for a PASS.
10. Who writes which family (owner, second person, shopkeepers) and the size per family.
11. The F13 rule (mood word, no facet -> TALK), the F16 rule (number word with no asking verb is not a figure), and every F17 and F18
    label, row by row (WS11).

## 6. Tool proof (mutation, 1 Dec 2026)

`python3 -I scripts/test_hudhud_frontdoor_stress.py`: 49 tests, OK (VERIFIED by running it, 2 Dec 2026; 42 at 1 Dec, +7 for F13-F18 in class `NewFamilies`). Each guard was planted as a bug in a
copy of the tool outside the repository and the copy's tests run with `python3 -I -B`; an unchanged copy passes (baseline), and
all 21 planted bugs fail at least one test (VERIFIED by running the harness, kept outside the repository at
`/home/claude/work/ws1-mut/mutate.py`): name won ignoring the decision; ADVICE left out of the data kinds; an extra column;
non-ASCII; a symlink followed; the protected-path rule skipped; ABSTAIN without CLARIFY; FAIL exiting 0; a duplicate id; an unknown
family; a refused cell echoed; the repository rule skipped in `check_path`; percentages below 300; the confusion matrix transposed;
the size cap; a control character; wrong-kind-used-data counting right kinds; a look-alike letter folded into a code; the SHA-256
check skipped; missed ask-back counting a CLARIFY; a carriage return inside a line.

2 Dec 2026 (F13-F18): six more plants, each in a copy outside the repository, each fails at least one test of `NewFamilies` or
`Ids` (VERIFIED by running them): F18 dropped from the family table; F13 dropped; a new title changed; the refusal text back to
"F01-F12"; F17 and F18 swapped in the table order (report order); ENTRY removed from the data kinds (an F17 denial drafted would
pass).
