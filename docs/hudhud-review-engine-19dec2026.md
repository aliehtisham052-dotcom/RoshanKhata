# Engine review, 19 Dec 2026 (read-only; nothing in code, data, goldens or gates was changed)

Scope: the assistant's engine in `shared/src/jvmSharedMain/.../data/` (Hudhud*.kt, Voice*.kt, Answer*.kt, WakeRoute.kt), its tests, and
the phone/computer glue (`app/.../ui/HudhudSheet.kt`, `desktop/.../HudhudPane.kt`) as far as the engine contract goes. Base:
`kmp-desktop-16` at d1860ba1; Track E read from `v2-e-merged`. Every name, amount and sentence below is invented.
Scripts, data pipeline and training tooling are reviewed by another agent and are not covered here.

## 1. Inventory (measured with wc, grep and git log on d1860ba1)

Columns: lines; t = test files (jvmSharedTest + app/src/test) that name the file's object; c = main source files outside the file
that name it; last = last commit date; BC = rows of docs/bug-classes.tsv tagged hudhud that cite the object. 62 files, 38,845 lines.

| File | Purpose (one line) | Lines | t | c | Last | BC |
|---|---|---:|---:|---:|---|---:|
| Hudhud.kt | the one object: Ask model (63 variants), all readers, `decide()` rules-vs-sense vote, suggest | 11,875 | 227 | 161 | 12-19 | 341 |
| VoiceQuestion.kt | figure/kind classifier, normalise, span words (sense features depend on it) | 3,067 | 90 | 37 | 12-16 | 84 |
| VoiceEntry.kt | entry draft parser: amount, side, doer, day | 2,207 | 37 | 9 | 12-16 | 63 |
| AnswerFacts.kt | typed figures from the book (the only figure source) | 2,361 | 14 | 9 | 12-16 | 48 |
| AnswerBook.kt | cards, chips (`chipsFor`, `next`, `suggested`), offer table, restate text | 2,153 | 25 | 16 | 12-19 | 38 |
| HudhudAlias.kt | shop's confirmed spelling aliases | 1,100 | 4 | 2 | 12-15 | 10 |
| HudhudDialogue.kt | talk state (about, pending, last, same, misses), follow-ups, corrections | 927 | 14 | 6 | 12-19 | 21 |
| HudhudKnowledgeAtoms.kt | knowledge-card atoms | 821 | 5 | 3 | 12-16 | 1 |
| HudhudKnowledge.kt | knowledge-card reader | 816 | 5 | 4 | 12-16 | 14 |
| HudhudAdviceAsk.kt | advice questions (chase, next 30 days, concentration) | 746 | 3 | 1 | 11-26 | 10 |
| HudhudMind.kt | concept lexicon (C.*), skeletons, arabicOnly (sense features depend on it) | 638 | 4 | 12 | 12-16 | 11 |
| HudhudLook.kt | look/size requests | 606 | 10 | 10 | 12-09 | 6 |
| HudhudCounter.kt | counter books reader | 553 | 2 | 3 | 11-15 | 3 |
| AnswerCounterFacts.kt | counter figures | 542 | 7 | 3 | 12-16 | 4 |
| HudhudKind.kt | kind gate (data / meaning / talk / mixed), admission door | 516 | 4 | 3 | 12-19 | 2 |
| HudhudRanks.kt | rankings | 480 | 7 | 2 | 12-07 | 18 |
| HudhudReply.kt | reply plan: signals, frame, restate, offer, chips cap (Track A) | 476 | 4 | 8 | 12-19 | 2 |
| HudhudSense.kt | perceptron reader of sense.bin (FROZEN) | 455 | 172 | 4 | 12-14 | 5 |
| HudhudEveryday.kt | everyday phrasings read by words | 451 | 2 | 2 | 12-16 | 2 |
| HudhudVoiceMode.kt | conversation/mic mode rules | 448 | 5 | 6 | 12-08 | 19 |
| HudhudListen.kt | mic listening rules, mic log | 444 | 5 | 5 | 12-08 | 20 |
| HudhudStory.kt / HudhudFaith.kt | owner's story / faith answers (strict readers) | 419 / 270 | 2 / 1 | 5 / 8 | 12-16 / 11-14 | 2 / 1 |
| HudhudQualifier.kt | qualifiers on readings | 377 | 3 | 1 | 12-14 | 7 |
| HudhudNameBridge.kt | names across scripts | 366 | 6 | 1 | 12-15 | 7 |
| AnswerRecordFacts.kt | staff/plan/cheque records | 354 | 3 | 3 | 12-16 | 0 |
| AnswerAdvisor.kt | advice figures | 346 | 2 | 5 | 12-15 | 2 |
| HudhudWhyAsk.kt / AnswerWhy.kt | "why" of a figure | 308 / 227 | 3 / 3 | 7 / 3 | 12-16 / 11-26 | 3 / 1 |
| HudhudNote.kt / HudhudNotebook.kt | owner's private notes / typed notebook | 303 / 244 | 2 / 1 | 4 / 5 | 11-14 / 12-07 | 1 / 2 |
| HudhudGolden.kt | invented golden book used by the alias gate | 265 | 7 | 1 | 12-16 | 1 |
| HudhudKnowledgeCardWords.kt / HudhudReplyWords.kt | generated word tables | 258 / 77 | 0 / 0 | 1 / 2 | 12-16 / 12-15 | 1 / 0 |
| HudhudQuiet.kt | quiet edge words (laugh, hurry, thanks) | 238 | 4 | 1 | 12-16 | 6 |
| **HudhudConfirm.kt** | confirmed-action door (D66/D76), pure | 209 | 1 | **0** | 12-04 | 1 |
| VoiceLanguage.kt | recogniser language | 207 | 1 | 3 | 10-18 | 0 |
| HudhudRecords.kt | record facets (tested through Ask.Record, 8 files) | 196 | 0 | 1 | 11-15 | 0 |
| HudhudCoordinator.kt | outcome of a turn (ACCEPT, NO_DATA, DRAFT, REFUSE, ERROR) | 189 | 4 | 4 | 12-19 | 3 |
| **HudhudCertainty.kt** | per-part certainty vector | 168 | 4 | 1 (prod: **0**) | 12-14 | 1 |
| AnswerKnowledge.kt / AnswerCard.kt / AnswerEnv.kt | knowledge card / card model / platform words | 169 / 157 / 139 | 2 / 9 / 10 | 4 / 13 / 14 | 12-15 / 12-08 / 12-07 | 1 / 2 / 1 |
| HudhudAliasGate.kt | alias self-check against goldens | 159 | 5 | 3 | 12-16 | 4 |
| HudhudExists.kt | "does X have an account" frame (Track A) | 151 | 1 | 1 | 12-19 | 4 |
| HudhudSpeech.kt / HudhudSendLog.kt / HudhudSay.kt | speech text / send log / say helpers | 122 / 120 / 109 | 1 / 2 / 2 | 4 / 3 / 5 | 11-25 / 12-07 / 11-14 | 2 / 3 / 0 |
| HudhudBareAmount.kt / HudhudPronounce.kt / HudhudChirp.kt | bare amount / pronunciation / chirp | 105 / 90 / 86 | 1 / 2 / 1 | 1 / 5 / 6 | 11-26 / 11-14 / 11-14 | 2 / 0 / 0 |
| HudhudSenseState.kt | sense loaded or not, told once | 86 | 2 | 4 | 11-24 | 1 |
| HudhudAdviceRules.kt / AnswerQ.kt / HudhudMotion.kt / HudhudInStock.kt | small helpers | 85 / 78 / 75 / 70 | 2 / 2 / 1 / 1 | 3 / 2 / 1 / 1 | — | 3 / 0 / 0 / 1 |
| AnswerGate.kt | role gate (reports, settings, backup, staff) | 66 | 7 | 11 | 12-15 | 3 |
| HudhudMicDraft.kt (object `KhataMicDraft`) | mic draft for the Khata screen | 58 | 0 (by file name; 9 by object) | 0 (1 by object) | 12-14 | 3 |
| HudhudPaperOwner.kt / HudhudReadFailure.kt / WakeRoute.kt / HudhudPace.kt / HudhudGoodsTotal.kt | small helpers | 57 / 58 / 55 / 32 / 15 | 1 / 3 / 1 / 1 / 1 | 1 / 4 / 2 / 2 / 1 | — | 2 / 1 / 0 / 0 / 1 |
| Track E (v2-e-merged): HudhudAhead.kt / AnswerAhead.kt | remind / reorder / month frame; their cards | 199 / 85 | 1 / 1 | 1 / 1 | 12-19 | 7 (BC-1480..1486) |

Flags from the table:
- Hudhud.kt has doubled in 18 days: docs/hudhud-version-parts.tsv (1 Dec) records 5,594 lines; now 11,875, 505 BC citations
  (219 distinct). It is the place where almost every class was fixed.
- `decide()` (Hudhud.kt 6020-6295) has 61 early exits ("return ruled" / "-> ruled") and re-tokenises the sentence
  (`words(heard)`) 16 times inside, plus `mindOf` and `VoiceEntry.parse` in single guards.
- Two files have no production caller: HudhudConfirm.kt (only HudhudConfirmTest) and HudhudCertainty.kt (`HudhudCertainty.of` is
  never called in app/desktop main; both platforms call `HudhudCoordinator.outcomeOf(ask, card, text)` without the certainty, so
  `Verdict.weak` is always empty in the shipped app).
- Thresholds on the perceptron score live in one place (Hudhud.kt 5862-5894, 6225, 6564, 6619): SENSE_MAYBE 0.30, SENSE_SURE 0.60,
  OWN_PAGE_SENSE 0.80, SENSE_CERTAIN 0.92, SENSE_OVERRULE 0.95, SENSE_FIRM_TURN 0.99, a bare 0.5 (line 6225), TIE_MARGIN 0.05,
  SUGGEST_FLOOR 0.02. BC-1349: 94 frozen-set rows are held only by the sense at >= 0.99.

Open hudhud classes (the register's OPEN FAULT rows): BC-1113..1132 (held-out classes HC-01..HC-20, deferred), BC-1250 (Sindhi
"kamai" labelled profit in the bank), BC-1349 (94 rows held only by a 0.99 sense), BC-1432 (window 5 NO-SHIP), BC-1445 (19
duplicate bank rows), BC-1446 ("kya Zubair ka account" without "hai" -> book status), BC-1447 (existence question only in 4 of 9
languages), BC-1450 (out-of-scope -> profit figure), BC-1502 (model file provenance). Plus the open mic rows BC-765/766/772/841/
858/863 (voice re-open rules), BC-358, BC-504.

## 2. Verdict per file or group

KEEP = right as it is; SIMPLIFY = same behaviour, less code or one rule instead of two; CUT = no caller (evidence given);
IMPROVE = a named weakness with the smallest correct fix. Counts over the 62 files: KEEP 55; SIMPLIFY 2 (Hudhud.kt in three
steps, HudhudMicDraft.kt) plus Track E's HudhudAhead.kt and the two glue files; IMPROVE 4 (HudhudReply, HudhudCertainty,
HudhudExists, AnswerBook) plus Hudhud.kt `decide()` for BC-1450; CUT 1 candidate that needs the owner (HudhudConfirm.kt).

| File / group | Verdict | Evidence and the exact change |
|---|---|---|
| HudhudSense.kt, sense.bin, HudhudSenseState.kt | KEEP (FROZEN) | Training stopped (plan v2 sec. 2). Any change to `HudhudSense.features`, HudhudMind or VoiceQuestion's reading forces a relearn (CLAUDE.md lesson on deterministic sense). Do not touch. |
| HudhudMind.kt, VoiceQuestion.kt, VoiceEntry.kt | KEEP | Feature source of the sense and the money side parsers; 84 + 63 + 11 classes fixed here, well tested (90 / 37 / 4 test files). Changes only by class with a relearn check. |
| Hudhud.kt readers (`understandOne`, `readsInOrder`, `byRules`, named-person helpers) | KEEP | Each guard has a class and a test; cutting any one moves the floors. |
| Hudhud.kt `decide()` | SIMPLIFY | (a) The 21 "only the rules make this ask" exits (Paper, Goods record facets, Took, NoHistory, Entry, Record, Counter, Voice, TopGoods, Qarz, Automations, NeedGoods, CallMe, Look, Why, Entries, Act, Trend, Advise, Knowledge, Status(INVOICES), Shop(TAX), About story/faith) become ONE predicate `rulesOnly(ruled)` checked first; same order, same result, since none of them reads the sense. (b) Compute `said = words(heard)` and `joined` once at the top and pass them; 16 re-tokenisations go. (c) Keep every phrase guard (BC-1260, 1341-1348, 1397, 1403...) as is: each is a measured class. Behaviour-neutral; proof = full harness + the five frozen-set floors unchanged byte for byte. |
| Hudhud.kt `gatedPlain` tail | SIMPLIFY | Track A and Track E each add one "whole-sentence frame" after the readers (`HudhudExists.of`, `HudhudAhead.of`). Make it a list `FRAMES` tried in order, so S17/S18 never add a third ad-hoc `?:` chain. |
| Hudhud.kt as one file | SIMPLIFY (last) | Mechanical split, no logic change, ONLY after v2-b1, v2-b2, v2-ge and Track E are merged (all touch Hudhud.kt): `HudhudDecide.kt` (decide + guard word sets + thresholds), `HudhudNames.kt` (namedSurely, namedAtAll, nameAlone, bridges), `HudhudAsk.kt` (the sealed Ask + enums). `docs/hudhud-version-parts.tsv` must list each new file (BC-1455: CI Strings failed for exactly this). |
| HudhudKind.kt, HudhudCoordinator.kt, AnswerGate.kt | KEEP | The gate, the outcome and the roles: the safety spine. |
| HudhudReply.kt | KEEP + IMPROVE | Already holds S1 (restate), S3 cap (BRIEF), S8 (one sorry: CALM), S10 counts, S15 via guessed chips. Missing S7 step 3 (see 4.5). It is also the right home for S17's act (section 6). |
| HudhudDialogue.kt | KEEP | `misses`, `pending`, `about`, `last` are exactly S7/S10's state; reuse, do not add a second state. |
| HudhudCertainty.kt | IMPROVE (wire, do not cut) | 168 lines, 4 tests, no production caller. S5 (calibrated words) needs exactly its per-part levels. Wire `HudhudCertainty.of` into the shared turn (section 6) so "shayad" and the weak-part line come from it. If S5 is dropped instead, it becomes a CUT. |
| HudhudConfirm.kt | CUT candidate (owner) | `grep -rlw HudhudConfirm shared/src app/src desktop/src` -> only HudhudConfirm.kt and HudhudConfirmTest.kt; same for `ActionKind`, `Proposal`. Plan v2 keeps the assistant read-only. It is decision D66/D76's door, so only the owner can retire it; until then it is harmless (pure, listed "unversioned"). Removing it: delete the file and its test, drop its row in hudhud-version-parts.tsv; no golden names it. |
| HudhudMicDraft.kt | SIMPLIFY (low) | File holds `object KhataMicDraft` (used by KhataActivity and 9 tests). Rename the file to KhataMicDraft.kt and move its version-parts row. |
| HudhudExists.kt | IMPROVE | BC-1446 and BC-1447 (4.2, 4.6). Its FRONT/LINK/BOOK/BE sets duplicate words HudhudAhead and HudhudMind already hold: share one small word object when Track E merges. |
| AnswerBook.kt | KEEP + IMPROVE | `chipsFor` puts `Hudhud.suggest(...)` chips under a miss with NO role filter (4.3). `next()` filters (line 1977) but `suggest` output bypasses it. |
| AnswerFacts.kt, AnswerCounterFacts.kt, AnswerRecordFacts.kt, AnswerAdvisor.kt, AnswerWhy.kt, AnswerKnowledge.kt, AnswerQ.kt, AnswerEnv.kt, AnswerCard.kt | KEEP | The only figure sources; plan v2 rule "figures only from typed engine functions". |
| HudhudAdviceAsk.kt, HudhudAdviceRules.kt | KEEP (reuse) | Already the "what should I do" readers (AdviseOf CHASE, NEXT_30, MORE_CREDIT, CONCENTRATION): S17's ASK_ADVICE shape and S18's situation rules sit on these. |
| HudhudVoiceMode.kt, HudhudListen.kt, HudhudSpeech.kt, HudhudSay.kt, HudhudPace.kt, HudhudPronounce.kt, HudhudChirp.kt, HudhudMotion.kt, HudhudSendLog.kt, WakeRoute.kt, VoiceLanguage.kt | KEEP | Mic and voice flow; 39 classes, many just fixed (Dec 7-8). Not the engine's meaning; no change from this review. |
| HudhudAlias.kt, HudhudAliasGate.kt, HudhudGolden.kt | KEEP | Alias door with its own golden self-check. |
| HudhudFaith.kt, HudhudStory.kt, HudhudNote.kt, HudhudNotebook.kt | KEEP | Owner-decided narrow readers. |
| HudhudEveryday.kt, HudhudQualifier.kt, HudhudQuiet.kt, HudhudNameBridge.kt, HudhudRanks.kt, HudhudLook.kt, HudhudCounter.kt, HudhudBareAmount.kt, HudhudGoodsTotal.kt, HudhudInStock.kt, HudhudPaperOwner.kt, HudhudReadFailure.kt, HudhudWhyAsk.kt, HudhudKnowledge*.kt, HudhudRecords.kt, HudhudReplyWords.kt | KEEP | Each has callers and tests (HudhudRecords through Ask.Record in 8 test files; the two *Words files are generated tables, tested through their readers). |
| HudhudAhead.kt (Track E, held) | SIMPLIFY before merge | See section 5. |
| HudhudSheet.kt + HudhudPane.kt (turn pipeline) | SIMPLIFY | Both run the same 10-step turn by hand (understand -> card -> outcome -> signals -> understood -> offer -> frame -> extras -> chips -> after): HudhudSheet.kt 937-1018 + 1104-1123, HudhudPane.kt 492-530. A shared pure `HudhudTurn.plan(...)` makes S17/S18 a one-place change and stops drift. |
