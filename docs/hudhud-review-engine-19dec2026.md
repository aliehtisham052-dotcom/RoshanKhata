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

## 3. What was read closely (and why)

`Hudhud.understand` / `gated` / `gatedPlain` / `gatedCore` / `understandOne` (Hudhud.kt 635-989), `decide()` with its guard helpers
(5850-6620), `suggest` / `closest`, HudhudReply.kt whole, HudhudDialogue `State` / `after` / `missed` / `corrects`, AnswerBook
`chipsFor` / `extras` / `offerFor` / `next` / `needsReports` / `suggested`, HudhudExists.kt whole, HudhudAhead.kt whole (v2-e-merged)
and its two hooks in Hudhud.kt, HudhudCoordinator `outcomeOf`, the turn code of HudhudSheet.kt (870-1123) and HudhudPane.kt
(419-530). Floors used below: held-out 1119, owner_set 160, owner_1000 821, review_d 1047, review_o 1074, wrong-side 0,
dialogue 246/246.

## 4. Critical analysis: the ten places a shopkeeper is most likely to get a wrong or confusing answer (ranked)

### 4.1 An out-of-scope question gets a money figure (BC-1450, open, medium) - wrong answer with a straight face
- Input shape: a sentence with no shop word but a time or question shape: "is mahine mausam kaisa rahega?", "kal barish hogi?".
  The bake-off baseline dump read an invented weather question as Figure:PROFIT_MONTH.
- Cause: `Hudhud.decide()`, branch `Ground.NONE` (Hudhud.kt ~6275-6286): the rules read `Ask.Unknown`, so the sense's best meaning
  is answered when `p >= SENSE_SURE` (0.60) and guessed from 0.30. The only out-of-scope guard is BC-1200's `noWordKnown`, and it
  stops only the drawer label and only when NO word is known (a time word like "mahine" is known).
- Fix (smallest): generalise BC-1200 in the same place: when `ruled == Ask.Unknown`, `top.label in MONEY_FIGURE_LABELS` (the set
  already exists, line 6388) and no word of the sentence carries a shop concept (`HudhudMind.meaningOf(w)` meets none of MONEY,
  PAYMENT, CREDIT, ACCOUNT, CUSTOMER, SUPPLIER, GOODS, STOCK, SALE, PROFIT, BILL, CHEQUE, and `VoiceQuestion.keywordsIn(w)` is
  empty), return `Ask.Unknown` (the S14 reply with example chips). Add an invented 40-sentence out-of-scope probe test (weather,
  recipe, cricket, a bank loan, another shop's account) as BC-1450's own guard.
- Floor risk: held-out rows the rules read nothing of and the sense reads as money with words HudhudMind lacks (Sindhi and Bengali
  money words). Measure all five sets before and after; accept only if owner_set 160 and owner_1000 821 do not move and held-out
  loses at most the rows whose sentences are listed and read by hand. Wrong-side cannot rise (the change only removes figures).

### 4.2 "Kya Zubair ka account?" without "hai" shows the whole book's totals (BC-1446, open, low)
- Input: book without a Zubair; "kya Zubair ka account" or "kya Zubair ka khata?" (no verb, as people type).
- Cause: `HudhudExists.urdu()` needs a BE word ("hai") (`val be = ws.indexOfLast { it in BE }; if (be < 0) return null`); the
  readers drop the unknown name and "kya ... account" falls to `Ask.Status(BOOK)`.
- Fix: in `urdu()`, accept the shape FRONT ("kya") + name + LINK + BOOK at the very end with no BE (optional "?"), only when FRONT
  is present (that is what makes it a yes/no question). Result `Ask.Exists(…)`: "Nahi mila" + near names, or "Ji haan" + offer.
- Floor risk: a strict grep of owner_set, owner_1000, review_d, review_o for "kya NAME ka khata|account" at the end finds 0 rows;
  repeat with a wider grep (Urdu and Hindi scripts) before the change. An existing man said this way now gets "Ji haan, hai" plus
  the open offer instead of his account opening: that is Track A's own rule (never open silently), intended.

### 4.3 A cashier is shown figure chips he may not open (role rule broken in the chips)
- Input: cashier account; words the engine cannot place, or a guessed reading: "munafa wagera?", "kitna bacha".
- Cause: `AnswerBook.chipsFor` (lines 1725, 1726, 1732, 1733) appends `Hudhud.suggest(...)` with no role filter. `next()` filters
  by `(reports || !needsReports(a)) && (owner || !needsOwner(a))` (line 1977), `suggest` output bypasses it. A tap is refused by the
  card, so no figure leaks, but the cashier sees "Is mahine ka munafa?" as an offer and then a refusal: confusing, and S18's rule
  "a cashier never sees a suggestion that names a supplier or a purchase rate" is already broken today.
- Fix: one private `allowed(c, a)` with the line-1977 predicate, applied to every list `chipsFor` returns (and to `offerOf`'s
  masked-name offer). Test: cashier + Unknown sentence -> no chip with `needsReports`; owner unchanged.
- Floor risk: none on reading sets (chips are not read); check HudhudRolesMatrixTest and the dialogue suite for asserted chip lists.

### 4.4 Track E: two near-identical questions get two different lists (v2-e-merged, not on kmp-desktop-16)
- Input: "kis se paise maangun?" -> `Ask.Remind` (Follow-up's remind-today list); "pehle kis se paise maangun?" -> left to the CHASE
  reader (`Ask.Advise(CHASE)`, dues by age). A shopkeeper adding "pehle" gets other names in another order. Also
  `HudhudAhead.NOT` holds "na", so the common tag "kis se paise maangun na?" skips the frame and falls back to the old reading
  (money still owed, NOT_PAID).
- Cause: `HudhudAhead.remind()` - `reminder || (money && ws.none { it in FIRST })`.
- Fix: one answer for one intent. Keep the frame, but answer `Ask.Remind` and `Advise(CHASE)` with the same card (Follow-up's list,
  which already orders by promise and lateness) and give the dues-by-age view as the one offer chip of that card. Take "na"/"naa"
  out of NOT when it is the last word (a tag, not a negation); "nahi", "mat" stay.
- Floor risk: Track E already moves 5 + 3 frozen rows (owner_set +Remind on 3 rows; owner_1000/review_d/review_o 5 rows);
  its branch v2-ge records "D15-27: noise measured again after Track E gold change". The owner's yes on the gold change is still
  the gate (plan status log, 19 Dec).

### 4.5 Three misses in a row get the same "samajh nahi aaya" (S7 step 3 missing)
- Input: three garbled voice turns ("bilal ka ... wo ... batao", "haan wo", "wohi"), no "phir se".
- Cause: `HudhudReply.framed()` goes to GUIDE only when `sig.again && sig.missBefore` (the user said "say it again"). `misses` is
  counted (`HudhudDialogue.after`, `missed()`), but no branch uses `misses >= 2` for an Unknown. Turns 2 and 3 are PLAIN: the same
  card with different suggestion chips.
- Fix: in `framed()`, before CALM: `taken(ask) == Ask.Unknown && sig.misses >= 2` -> the GUIDE frame with `chipsFirst =
  day chips + usual chips` and a lead that names the manual route ("Ye screen khud dekh lein:" + the matching screen chip). Reuse
  `guideCard`; one new word key in 9 locales.
- Floor risk: none on reading sets (frame only). Dialogue 246: a scripted case with two prior misses may assert PLAIN; update only
  if the case is about this exact behaviour, else the change is wrong.

### 4.6 The existence question in five languages opens the account silently (BC-1447, open, low)
- Input: Sindhi "ڇا عدنان جو کاتو آهي؟", Arabic "هل يوجد حساب لعدنان؟", Farsi, Bengali, Indonesian "apakah ada akun Adnan?".
- Cause: `HudhudExists.nameSpan` = `urdu(ws) ?: english(ws)`; other scripts fall to the readers (his account card, or "whose?").
- Fix: one small shape table per language in HudhudExists (link word, account word, existence word), same `name()` check. Mark the
  five not native-verified (D17).
- Floor risk: grep the frozen sets for those account words with "آهي/يوجد/دارد/আছে/ada" first; expected 0-few rows.

### 4.7 If sense.bin is missing or fails to load, 94 shapes show a different money figure (BC-1349)
- Input: any of BC-1349's 94 rows on a phone where the sense did not load (damaged asset, a low-memory kill during load).
- Cause: `decide()` keeps the rules' reading when the sense gives nothing; for those rows the rules' reading is a DIFFERENT money
  figure, hidden today only by a sense at >= 0.99 (`SENSE_FIRM_TURN`). `HudhudSenseState.check()` only tells it once.
- Fix now: none in code (no retrain, no threshold change). Add one test: run the five sets with the sense off and pin the count of
  money-figure changes (expected about 94); a later change that raises it fails. Any model route that passes gate G must run
  these rows as its regression list.
- Floor risk: none (test only).

### 4.8 `decide()` is a 61-exit chain: every new reader can be overturned by the sense
- Input shape: any new Ask a reader makes that the bank never learnt (the H4 retrain cycle overturned such readings five times).
- Cause: Hudhud.kt 6020-6295 - protection of a rules-only Ask exists only if someone remembered to add an exit. Frames applied after
  `decide()` (HudhudExists, HudhudAhead) are safe; readers inside are not.
- Fix: `rulesOnly(ruled)` predicate (section 2) checked first, plus an invariant test: every Ask whose `labelOf` is null ("no
  meaning in the bank") is in `rulesOnly` or is produced only by a post-decide frame.
- Floor risk: zero by construction; prove with a before/after dump of all five sets (byte-identical readings).

### 4.9 The assistant's sheet opens the book on the main thread (ANR watch, verify)
- Input: owner opens the assistant while a daily-copy restore swaps the book (BC-504's situation).
- Cause: `HudhudSheet.Ui` builds `val dao = KhataDatabase.get(host).khataDao()` (HudhudSheet.kt:166) during `open()` on the main
  thread with no `KhataDatabase.mayWait` check; MainActivity:101 does check. BC-504 named the sheet among the callers; its guard
  lives in KhataDatabaseAndroid (`mayWait`, `opened`).
- Fix: make `dao` lazy and first touch it inside the existing `Dispatchers.IO` blocks, or check `mayWait` before `open()` as
  MainActivity does. Verify first whether the sheet can be opened during a restore at all.
- Floor risk: none (glue).

### 4.10 The same turn is wired twice (phone and computer) - drift risk for every new skill
- Cause: HudhudSheet.kt 937-1018 + 1104-1123 and HudhudPane.kt 492-530 each call understand, card, `outcomeOf`, `signals`,
  `understood`, `offerFor`, `frame`, `extras`, chips and `after` by hand. Today they agree; S17 and S18 would have to be added twice,
  and the owner's rule is that a flaw on one is fixed on both.
- Fix: a shared pure `HudhudTurn.plan(...)` (section 6) that both call; the platforms keep only threading and drawing.
- Floor risk: none on reading sets; dialogue 246 must stay 246/246.

Smaller items (log, batch later): the bare `p >= 0.5` at Hudhud.kt 6225 should be a named constant; `HudhudCertainty` unused in
production (section 2); HudhudMicDraft.kt file/object name mismatch.

## 5. The plan's new pieces: over-building check

| Piece | Verdict | What to reuse instead of a new layer |
|---|---|---|
| Track A HudhudExists | right size | Correct seam (after `decide`, inside the kind gate). Only fix 4.2 and 4.6; share its word sets with HudhudAhead. |
| Track A restate table (`HudhudReply.Restate`, `AnswerBook.restateText`) | right size | Built on `chipLabel`, no new strings per meaning. Keep. |
| Track E HudhudAhead | SIMPLIFY | REMIND duplicates `Advise(CHASE)` (4.4): one card. REORDER rightly refines `Status(LOW_STOCK)` and reuses `Automations.reorder`. MONTH reuses `PROFIT_MONTH` / `Period`: fine. Its COMMON/WHO/MONEY sets re-list words HudhudExists and HudhudMind hold. Hook it through the `FRAMES` list (section 2), not another `?:`. |
| S17 acts | build SMALL | Most acts are already Ask types: ASK_YESNO = `Exists`; ASK_HOWTO = `Help`; ASK_ADVICE = `Advise`/`Remind`/`Reorder`; COMPARE = `Trend`/`Compare`/`Why`; SOCIAL = `Chat`/`Hello`/`Salaam` (+ THANKS signal); CORRECT = `HudhudDialogue.corrects`; REQUEST_ACTION = `Act`/`Look`/entry drafts/`saysOrderDo`. Only ASK_CAN and SUGGEST_OR_TELL need new cue words. No classifier, no bank label, no sense change. The "poochna ya karwana?" question reuses `HudhudKind.askKind` (`Unsure.KIND`). |
| S18 help the user ask | build SMALL | Layer 1 = `Hudhud.suggest` (sense top 8, floor 0.02, max 3) + `closest`; layer 2 book-state facts = `AnswerBook.suggested` (the bell's alerts, already role-filtered); layer 3 situation rules = `HudhudAdviceAsk` / `AdviseOf` + `Automations`; layer 4 cap and repeat = `HudhudReply.chips` + `Frame.chipsMax`; the tap = `DidYouMean` + the single pending offer. New: only `HudhudContext` and a re-rank function. |
| S5 calibrated words | wire existing | `HudhudCertainty` already computes per-part levels; wire it (it has no production caller). |

## 6. Integration design for S17 (acts) and S18 (context chips), against the real code

Principle: acts and context change HOW an answer is framed and WHICH chips are offered; they never change the reading (`Hudhud.Ask`).
So the five frozen sets, the held-out set, sense.bin and the hash pins are untouched by construction (the sets measure `Ask`).

### 6.1 One shared turn first (prerequisite, removes 4.10)

New file `shared/.../data/HudhudTurn.kt` (about 80 lines), pure, no Android, no book access:

```kotlin
object HudhudTurn {
    data class Plan(val sig: HudhudReply.Signals, val frame: HudhudReply.Frame, val extras: HudhudReply.Extras?,
                    val chips: List<Hudhud.Ask>, val outcome: HudhudCoordinator.Outcome)
    fun plan(env: AnswerEnv, ctx: HudhudContext, heard: String, typed: Boolean, ask: Hudhud.Ask, card: AnswerCard?,
             here: HudhudDialogue.State, before: List<Hudhud.Ask>, names: List<Hudhud.Name>, products: List<Hudhud.Name>,
             topics: List<Hudhud.Topic>, language: String): Plan
}
```

It does what HudhudSheet.replyFor + chipsFor and HudhudPane 504-530 do today, in the same order, and adds
`HudhudCertainty.of(...)` to `outcomeOf` (S5). Both platforms keep: reading the book on IO, `HudhudAliasRead.read` on Default,
drawing, voice. Test: a table of (ask, card, state) -> Plan, run once; the phone and computer no longer need separate reply tests.

### 6.2 S17: where the act is computed

- New small file `HudhudAct.kt` (about 120 lines): `enum class Act { ASK_FIGURE, ASK_YESNO, ASK_HOWTO, ASK_CAN, ASK_ADVICE,
  REQUEST_ACTION, SUGGEST_OR_TELL, CORRECT, COMPARE, SOCIAL }` and `fun of(heard: String, ask: Hudhud.Ask, said: Set<Signal>,
  correction: Boolean, language: String?): Act`.
- Order inside `of` (first match wins): `correction` -> CORRECT; `Chat`/`Hello`/`Salaam` or THANKS alone -> SOCIAL; `Exists` ->
  ASK_YESNO; `Advise`/`Remind`/`Reorder` -> ASK_ADVICE; `Trend`/`Compare`/`Why` -> COMPARE; `Act`/`Look`/`Entry`/`Entries` or
  `Hudhud.saysOrderDo(heard)` (make it `internal`) -> REQUEST_ACTION; a CAN cue ("ho sakta hai", "kar sakte hain", "sakta hun",
  "can i", "is it possible", Urdu/Hindi scripts) with `Help`/`Abilities`/`Unknown` -> ASK_CAN; an OPINION cue ("mera khayal",
  "mujhe lagta", "i think", "lagta hai") -> SUGGEST_OR_TELL; `Help` -> ASK_HOWTO; else ASK_FIGURE.
- The two cue lists go in `shared/hudhud/reply/signals.tsv` as two new signals (CAN, OPINION) so they ride the existing
  `HudhudReplyWords` generator and `HudhudReply.found` (whole words, own-language marks): no new reader.
- New parameter: `HudhudReply.Signals.act: Act = Act.ASK_FIGURE`, set in `HudhudReply.signals(...)` (it already has heard, ask,
  state, language). `HudhudReply.framed(...)` reads `sig.act` for the lead only: ASK_CAN -> lead "Ji haan, is tarah:" when the
  card is a help page, "Abhi ye nahi ho sakta." + the nearest page chip when `outcome == REFUSE` or `Unknown`; SUGGEST_OR_TELL ->
  no flattery lead, the card is the figure ("Kitaab mein: ..."), REQUEST_ACTION -> lead "Main sirf dikhata hoon; ye screen khol
  deta hoon:" once per talk (a new `State.toldReadOnly` flag, count only). All other acts use today's plans unchanged.
- Check and balance (spec steps 2-3): act vs meaning conflict is decided in `HudhudAct.of` by the Ask (a REQUEST_ACTION cue with a
  read-only figure Ask stays ASK_FIGURE). Two plausible acts on a turn the kind gate already marks `A_MIXED` reuse
  `HudhudKind.askKind` (the existing "poochna ya karwana" chips); no second question mechanism.
- Role and read-only: `HudhudAct` returns a label; nothing in it opens, writes or reads the book.
- Tests: HudhudActTest (one row per act, nine languages for the cue words where strings exist), manner lint fixtures; the exam
  carries `act` offline (Track B/C), not in the engine.

### 6.3 S18: HudhudContext and where it enters

- New data class (in HudhudTurn.kt, no new file): `data class HudhudContext(val screen: Screen, val party: Long? = null,
  val hour: Int, val alerts: List<Hudhud.Ask>)` with `enum class Screen { HOME, INSIGHTS, DESK }`. Measured fact: the sheet is opened
  only from MainActivity (lines 262, 291, 293, 296), InsightsActivity:47 and the look door; no screen opens it with a selected
  customer. So `party` stays null until a screen really passes one: do not build per-customer context now (over-building).
- Last two turns: NOT a new field. `HudhudDialogue.State` already holds `about`, `last`, `pending`, `misses`, `same`.
- Book-state facts: `alerts` = the list the sheet already computes on open (`HudhudBook.suggested` at HudhudSheet:513; computer:
  `AnswerBook.suggested`, HudhudPane:465), which is role-filtered at source.
- Where it re-ranks: one new function `AnswerBook.ranked(c, ctx, state, list): List<Ask>` called at the end of `chipsFor` (after the
  role filter of 4.3): score = order from `suggest` (reading) + 1 if the Ask is in `ctx.alerts` + 1 for an evening Today/Cashbook
  between 19:00 and 23:59 - 2 if it equals `state.last` (repeat penalty); stable sort; cap 3 via `HudhudReply.chips`. Empty box
  (no question yet): the same function over `ctx.alerts + usualChips` (S6 and S18's empty box are one feature, spec 3b).
- Situation rules (layer 3): a small table in AnswerBook, `worry -> Ask` ("paise nahi aa rahe" -> `Remind` / `Advise(CHASE)`,
  "maal kam hai" -> `Reorder`, "hisaab gadbad" -> `Activity(TODAY)`), each kept only when its card would not be empty (ask the same
  facts `suggested` reads). Fired only when the reading is `Unknown` or `Guessed`.
- Fragments: a single book name with no ask already reads as his account (`nameAlone` in `decide`); S18 adds nothing there.
- Read-only and roles: context carries ids and enums only, never a figure; every chip goes through `allowed(c, a)` (4.3); a chip
  tap is a normal turn through the kind gate.
- Tests: chipsFor ranking table (alert first, repeat dropped, cashier filtered), empty-box chips per role, the top-3 recall probe on
  40 invented fragments (spec target >= 90%, stated with the rule of three).

## 7. Batched work order for ONE later engine agent (read each file once, in this order)

Preconditions: v2-b1, v2-b2 and the Track E decision merged or dropped (all touch Hudhud.kt / AnswerBook.kt); record baseline:
type check count, full harness count, the five frozen-set readings dumped to a file (before/after diff must be empty except where a
step says otherwise).

| # | File(s) | Edits (grouped) | Tests that must pass or be added |
|---|---|---|---|
| 1 | AnswerBook.kt | `allowed(c, a)` predicate from line 1977; apply to all `chipsFor` returns and `offerOf` offer (4.3); then `ranked(...)` + situation table (6.3) | new chips-role test; HudhudRolesMatrixTest; dialogue 246/246 |
| 2 | HudhudExists.kt | no-"hai" yes/no shape (4.2); five-language shapes (4.6); shared word sets with HudhudAhead if merged | HudhudExistsTest rows per shape; grep of frozen sets shows the rows that change (expected 0) |
| 3 | Hudhud.kt `decide()` | (a) `said`/`joined` once; (b) `rulesOnly(ruled)` first; (c) name the 0.5 constant; (d) BC-1450 out-of-scope guard (4.1); (e) `FRAMES` list in `gatedPlain`; (f) make `saysOrderDo` internal | frozen-set dump identical after (a)-(c),(e),(f); after (d) all floors held (owner_set 160, owner_1000 821, review_d 1047, review_o 1074, wrong-side 0), held-out loss listed row by row; new OOS probe test; rulesOnly invariant test; sense-off count test (4.7) |
| 4 | HudhudReply.kt + new HudhudAct.kt + signals.tsv | S7 third-miss GUIDE (4.5); `Signals.act`; act leads; `State.toldReadOnly` in HudhudDialogue.kt | HudhudActTest; 3-miss dialogue test; dialogue 246/246; strings.yml run lines |
| 5 | new HudhudTurn.kt; HudhudSheet.kt; HudhudPane.kt | shared turn (6.1) with HudhudCertainty wired; `HudhudContext`; lazy `dao` off main (4.9) | HudhudTurnTest; phone and desktop build; ANR check (no main-thread `KhataDatabase.get` in the sheet) |
| 6 | strings (9 locales) | new keys: guide manual route, ASK_CAN leads, read-only lead; sd/ar/fa/bn/in marked not verified | strings.yml, HudhudWordsTest |
| 7 | Hudhud.kt split (last) | move decide + guards + thresholds to HudhudDecide.kt, name helpers to HudhudNames.kt, the Ask model to HudhudAsk.kt; no logic change | frozen-set dump identical; `scripts/hudhud_version_parts.py --check` with the new rows |
| 8 | owner-gated | HudhudConfirm.kt cut (D66 is his); HudhudMicDraft.kt -> KhataMicDraft.kt | version parts check; HudhudConfirmTest removed with it |

After all steps: full harness, type check, patch gates, every `run:` line of `.github/workflows/strings.yml` (BC-1455), the version
parts check, then one Opus review before merge. Every new class goes in docs/bug-classes.tsv with its test.

Must NOT be touched: `sense.bin` and `HudhudSense.features`; the lexicons the sense reads (`HudhudMind` concepts,
`VoiceQuestion.normalise`, `VoiceQuestion` keyword tables) unless a relearn check is part of the step; the frozen sets
(owner_set.tsv, owner_1000.tsv, review_d.tsv, review_o.tsv, heldout.tsv) and the hash pins `REVIEW_SHA_W2` / `SHA_W3` in
scripts/hudhud_review_gold.py; the SENSE_* thresholds; the bank (bank.tsv) and its provenance sidecar; existing goldens (new golden
files only); `/home/claude/work/owner-dev` and the sealed Test A (never opened).

## 8. Needs the owner

1. Track E's gold change on four frozen sets (plan status log): yes to the re-measured noise, or keep the sets frozen.
2. HudhudConfirm.kt (decision D66 door, no caller): keep for later or remove.
3. One answer for "kis se paise maangun" with or without "pehle" (4.4): his choice of which list leads.
4. 4.9 needs one real-phone check: can the assistant be opened while a daily-copy restore runs?
