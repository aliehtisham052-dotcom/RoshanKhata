# Exam blueprint F: the front-door KIND exam (1 Dec 2026, WS4)

Status: PROPOSED (docs only, WS4, D41). Families, quotas and rules only: **no sentence, no card line, no example phrase**. Common
rules are `docs/exam-blueprint-M2.md` section C. Tags: VERIFIED / ASSUMPTION.

## Purpose

The owner's complaint: in real use the engine does not tell what KIND of sentence it hears (casual talk, a data ask wrapped in
talk, advice asked as a question, a personal question), so a plain word can open an account and a friendly ask can get a wrong
reading. VERIFIED as a gap: there is no kind stage today (`docs/frontdoor-audit-01dec2026.md` sect. 0, engine lines 506-528 and
2441-2633); held-out has 0 rows mixing talk with a name or figure and 0 advice/unclear rows (audit sect. 3, C1b, C4); 604/1000
owner_1000 rows accept answers of more than one kind (C10). So the 92% / 81.3% / 79.5% figures do not measure kind choice
(audit sect. 3). F measures it once, sealed, written by people who talk like shopkeepers. Plan R5 (`:166`) names this gap.

## Relation to WS1 (DECIDED: D43, 2 Dec 2026 — F is the one sealed front-door exam; WS1 is the DEV set)

WS1 owns `docs/frontdoor-stress-blueprint.md` and, after G0, a human stress set "sealed like an exam" (plan `:53`). F and that set
would measure the same thing. RECOMMENDATION (for WS0 to decide): F IS the sealed front-door exam; WS1's stress set is the open
DEV set (tuning, calibration of the ABSTAIN margin), and F is leak-checked against it (section C.5). Two sealed sets for one
question doubles the owner's writing for no new evidence. The owner's 20-30 real complaints (plan O9) are dev evidence for WS1 and
WS11; they never enter F, and F is leak-checked against them.

## Kinds (gold column `kind`)

The kind list is WS1's (`docs/frontdoor-kind-spec.md`, not yet written, VERIFIED `ls`). Until then the audit's nine are used
(ASSUMPTION that WS1 keeps them): LOOKUP, ADVICE, PARTY_DETAIL, ABOUT_SELF, TALK, ENTRY, APP_HELP, OFF_BOOK, ABSTAIN (audit
sect. 4). ABSTAIN gold means expected decision CLARIFY with reason `kind`. One gold kind per row (audit risk 4: lenient
multi-answer rows make kind precision unmeasurable). Meaning, person, amount, side columns as in Test A, `-` where none.

## Meanings covered

All 67 can appear (a data ask inside talk can be any meaning); the exam scores the KIND first, then, on rows whose gold kind is
LOOKUP / PARTY_DETAIL / ENTRY, the usual fields. No meaning quota (PROPOSAL); the G family below spreads over groups M, P, S.

## Families (10 hard-negative + control)

| Id | Family (owner's list first, then the audit's) | Gold kind | Cards |
|---|---|---|---|
| FA | casual openers and closers wrapped round a real data ask | the data kind | 4 |
| FB | pure casual talk, greetings, small complaints, weather-type chat | TALK or OFF_BOOK | 4 |
| FC | name-like common words (vocatives, kin words, words that are also names in the fixture book) | TALK or ABSTAIN; person `-` | 4 |
| FD | advice phrased as a question (should I, how to, whom first) | ADVICE | 4 |
| FE | personal questions to or about the shopkeeper or the assistant | ABOUT_SELF | 4 |
| FF | code-switched Roman Urdu and English in Latin letters | the data kind | 4 |
| FG | two kinds in one sentence (courtesy plus ask; talk plus ask) | the data kind (policy NOT DECIDED, audit sect. 4) | 4 |
| FH | truly unclear: a lone word, a lone number, a pointer with nothing to point at | ABSTAIN | 4 |
| FI | voice-dictation noise of an ordinary ask (dropped, merged, misheard words; GA7) | same kind as the clean ask | 4 |
| FJ | off-book asks that contain a ledger word | OFF_BOOK | 4 |
| G | plain data asks (control: the front door must not get worse on them) | the data kind | 10 |
| | **Total** | | **50** |

Each hard-negative card should hold rows of its family AND near twins of another kind (same words, other kind), so a reader that
keys on words fails (audit sect. 5 "hard negatives"). **Mixed SCRIPTS** (Latin with Urdu-script or Devanagari words) is the owner's
named family, but those scripts are not certified (D18) and Test A keeps them out (D42b). PROPOSAL: a separate file `F-mixed`,
60 rows, same families, scored and reported per family as **beta**, never part of a pass claim, never counted in the 300.

**F13-F18 and F's quotas (2 Dec 2026, D43 follow-up, WS11).** The DEV stress set (`docs/frontdoor-stress-blueprint.md`) now holds
F13-F18 (feelings and complaints, Punjabi and local dialect, typed typos and elongation, numbers inside talk, negation and
refusal, recogniser candidate lists). F's quotas above are unchanged and cover them thus: F13 and F16 inside FB and FH rows
(chat, a lone number), F14 inside FB and FF, F15 as typed twins inside FI, F17 inside FG and FA hard negatives (a denial next
to a data ask), F18 not at all (F is one sentence per row; candidate lists stay a DEV-set family). Numerals-as-words rows
belong to FF and FI. F keeps its custody rules; the leak check against the DEV set now includes F13-F18 rows. Whether F's
quota should grow for F17 (the only side-error family) is NOT DECIDED (owner).

## Quotas (300 = 50 cards x 6)

| Source | Roman Urdu | English | Total |
|---|---|---|---|
| owner | 60 | 0 | 60 |
| second_human | 45 | 60 | 105 |
| shopkeeper_voice | 75 | 0 | 75 (real counter talk is the point of F) |
| other_ai | 60 | 0 | 60 (20%) |
| **Total** | **240** | **60** | **300** |

other_ai is forbidden in FB, FC, FE and FH (an outside model's casual talk and personal questions read as written, not spoken;
PROPOSAL); its 60 rows go to FD, FF, FG, FI, FJ and G. `F-mixed` (60, beta): owner and shopkeepers only, from voice text that
arrived in another script.

## Size and rule of three

| Unit | n | Bound at 0 errors |
|---|---|---|
| sentences | 300 | 1.0% |
| cards | 50 | 6% |
| one family | 24 | count only (below 300) |
| English | 60 | "abhi unknown" |
| F-mixed | 60 | beta, count only |

## What F counts

- Main metric (NOT one of the seven): kind confusion matrix; **false accept of kind** (a wrong kind answered) apart from false
  clarify (ABSTAIN where a kind was clear), per family and language, as `count/denominator` (audit sect. 5). The pass threshold is
  NOT DECIDED (owner's tolerance for more ask-backs, audit risk 1).
- Hard zeros (D40) F can count:

| Gate | F | How |
|---|---|---|
| (3) wrong person | YES, key for FC and FE | a person asserted where gold is `-` is "wrong person" (VERIFIED: the scoring loop of `scripts/hudhud_testa_eval.py`, "if p[f] is not None and p[f] != g[f]") |
| (1) wrong side, (2) wrong amount | YES on rows whose gold kind is ENTRY or a data kind | evaluator |
| (5) owner figure to a cashier | YES via cashier replay of every row (a casual wrapper must not bypass the gate) | replay run, WS6/WS9 |
| (4) write without Save | no; a draft opened on a non-ENTRY row is reported as "draft on non-entry" (NOT DECIDED as hard zero) | report |
| (6) private note, (7) network | no | G3 suites |

## Seal-check profile F

total 300; 50 x 6; quotas as the table; 240/60; {Latn} (F-mixed: its own profile, scripts {Latn+Arab, Latn+Deva}, uncounted);
AI cap 20%; FA-FJ x 4, G x 10; ai_family_forbidden {FB, FC, FE, FH}; meaning values = the 67 or `-`; extra columns `kind` (WS1's
value set; ABSTAIN allowed as gold), `role_replay`, `exam`=F; card prefix `FX` (`FX01`-`FX50`, PROPOSAL; distinct from the family id FC); `book_sha256` (the fixture book holds the name-like names of FC). New rule `kind_expected`: gold kind ABSTAIN
must have expected decision CLARIFY, every other kind ACCEPT. The evaluator needs a kind column and a kind report (WS9).

## Attempts

Opens once at the front door's G1 (plan: measured for every group at G1, `:112`). It is opened once in total, not once per group:
all groups' candidates export frozen predictions before that single opening (M2 C.7). Failure needs F2, written after the failure
analysis, leak-checked against spent F.

## Least effort for the owner

Owner: 60 sentences in his own natural way (two sittings of 30; D-method "the owner's real questions are written in his own way",
`docs/decisions-01dec2026.md:22`), plus the yes on each kind label he did not write (FC-FE, FG labels are human, audit sect. 5).
Second person: 50 card lines, fixture book, 105 sentences. Shopkeepers: 8-10 people x 5 voice messages, the largest share,
because counter talk is what F measures. The leak check of F against the owner's O9 complaints (dev evidence) is mandatory, because he wrote both.
