# Voice entry: a talk word pre-filled a wrong person (2 Dec 2026, BC-595..599)

Status: PROPOSED (not committed, not pushed). Agent C, files: `shared/src/jvmSharedMain/.../data/VoiceEntry.kt`,
`shared/src/desktopTest/.../data/VoiceEntryTalkWordsTest.kt`, this doc. Every figure below was MEASURED with the shared harness
(lesson 93) on a private copy of the tree taken at one moment (before = that copy, after = the same copy with this VoiceEntry.kt),
so another agent's Hudhud.kt edits could not move a figure. Every sentence and name is invented.

## 0. Facts first

| Fact | Before | After |
|---|---|---|
| Harness (92 jvmSharedTest classes) | OK, 1044 | OK, 1044 |
| + VoiceEntryTalkWordsTest (11 tests) | - | OK, 1055 |
| The live working tree at 23:xx (other agents' Hudhud.kt edits in it) | 1 failure with the OLD VoiceEntry.kt: HudhudReviewSetTest "whose money has not come" -> NOT_PAID (was Record) | the same 1 failure, nothing else (1055 run): not this change |
| Baseline sets (`hudhud_baseline.sh --no-seeds`): heldout strict / owner_set / owner_1000 / review_d / review_o | 1080/1170, 159/200, 813/1000, 1047, 1074 | the same; every accuracy and entity row identical (only the timing table moves, machine load) |
| Entity "wrong" (side, amount, person, product, days), every set | 0 | 0 |
| Probe: 366 invented sentences x 5 invented books = 1,012 sentence readings, each read 3 ways | - | 671 path readings changed, every one classified in section 3 |
| ... amount or side changed | - | **0** |
| ... Khata microphone (the app's voice entry): worse | - | **0** (231 better, 101 same) |
| ... Hudhud's entry: worse | - | **4**, one cause outside this file (section 4); 0 with the one-line Hudhud proposal |
| ... `parse().partyName` (no app caller): worse | - | 5, each the reading of the same sentence without the talk word (section 3) |
| Planted bugs, one at a time | - | **24 of 24 killed** by VoiceEntryTalkWordsTest (section 5) |
| Speed: `nameWords` CPU time per call, sentences with no talk word (3 runs, medians) | 589, 570, 587 us | 588, 574, 568 us |
| ... sentences with talk words (the probe's 363, 3 runs: minimum / median) | 501-511 / 517-563 us | 499-515 / 535-604 us (load 4 on 2 CPUs: within noise) |

## 1. Root cause

`VoiceEntry.nameWords` hands every word that is not grammar, a figure or a verb to the name search (`NameSearch.confidentMatch`
on the Khata microphone; `partiesOf` -> `NameSearch` in Hudhud's `Ask.Entry`). The name search takes a word of three letters or
more as the START of a name's part (`wordScore`: prefix = 80, a "strong" hit). A talk word is such a word: "bas" begins Bashir,
"acha" Achhan, "haan" Hanif, "yaar" Yar Muhammad, "theek"/"ٹھیک" Theekedar, "salaam" Salamat, "sun" Sunny, "shukar" Shukar Din.
With nothing else to name anybody, that person was clearly ahead and was PRE-FILLED behind Save ("bas 200 diye" -> Bashir Ahmad,
"haan, 500 diye" -> Hanif Butt). In the middle or at the end the same word split the vote ("ahmad ko bas 200 diye" -> Bashir
Ahmad alone, because Bashir Ahmad answered both "ahmad" and "bas"). Nothing in VoiceEntry knew what a talk word was; Hudhud's
casual-name fix (BC-540..544) only guards Hudhud's own `whoIsNamed`, not the entry's `nameWords`.

## 2. The change (VoiceEntry.kt only)

`withoutTalk(text, noise)` is used by `nameWords` and by `findParty`. A talk word (`TALK_FILLERS`: bas, acha, haan, theek, ok,
salaam, shukriya, wah, chalo, sun, dekho, arey, mashallah...; `TALK_ADDRESS`: yaar, dost, jaan, ji, bhai, ustad, sahab, janab,
sir, boss...; Roman, Urdu, Devanagari, a few Bengali) is a name's word only when the sentence makes it one:

1. a link word right after it (`TALK_LINKS`: ko, ne, se, ka, ki, ke, کو, نے, سے, کا, की, को...): "haan ko 500 diye", "bas ne";
2. a word right after it that only ever ends a name (`NAME_TAILS`: muhammad, din, bakhsh, ullah, dad, محمد, दीन...): "yaar
   muhammad", "shukar din", "jan muhammad" — unless a pause (`PAUSES`: , ، . ! ? ؟ । ; :) stands between ("yaar, muhammad aslam");
3. a calling word (only `TALK_ADDRESS`) right after a word kept as a name with no pause between: "Ali Jan", "Allah Yar", "Bashir
   Bhai", "Ahmad ji".

Else it is talk and names nobody. The words are cut in one pass over the code points (the same words as `tokenise`, with
the pauses between them); a sentence with no talk word returns at once with exactly the words it had before (`PHRASE_FIRST`,
`TALK_WORDS`), so the common case costs what it did. Phrases of the talk whose words alone begin names are talk whole (`TALK_PHRASES`: "allah ka
shukar", "allah hafiz", "khuda hafiz", "insha allah"...; "Allah Yar ko 500 diye" is still Allah Yar). `findParty` keeps a talk word
for a WHOLE-name match and drops it only from the partial (prefix) match — Hudhud's own rule, "a talk word names somebody only as
a whole word" — so "ustad karim ko 500 diye" is still Ustad Karim. `talkWords()` exposes the single-word list (not the phrases'
words) the way `directionWords()` already does.

Why nobody is lost: with no word left the owner is asked (the Khata picker holds the whole book; Hudhud's entry with no ids offers
the whole book); a word left that two names share is a tie, so asked too. Dropping a word that really was part of the name cannot
make another name score strictly higher than the real one (each spoken word scores a name by its best part; the real one has it
whole), only a tie.

**Duplication for the integrator:** Hudhud.kt keeps its own private lists (`CASUAL_WORDS`, `FILLER`, `VOCATIVE`, `CALL_LINKS`);
this file could not reach them without editing Hudhud.kt, so VoiceEntry has its own. Merge later: one list, in VoiceEntry (Hudhud
already reads `VoiceEntry.directionWords()`), read by both.

## 3. The probe: before vs after (671 changed path readings)

Books (invented): `talk` (Yar Muhammad, Bashir Ahmad, Achhan Khan, Hanif Butt, Theekedar Aslam, Abdul Ghafoor, Salamat Ali, Shukar
Din, Ahmad Raza, Wahid Ali, Chaudhry Iqbal, Sunny Traders, Dekhan Shah, Ustad Karim, Dost Muhammad, Jan Muhammad, Butt Traders,
Salman Akhtar, Okasha Bilal, Chalo Ram), `exact` (customers named exactly Haan, Bas, Yaar, Theek, Ji, Bashir, Hanif, Achhan...),
`urdu`, `hindi` (Devanagari names plus three Latin ones), `plain` (Allah Yar, Ali Jan, Abu G, Bashir Bhai, Khair Din, Sher
Muhammad...). Sentences: talk word + figure (44 Roman forms, Urdu, Hindi), talk word + real name, names that sound like talk words
said whole, talk words after the name, controls. Each reading is judged against the sentence's intended person: RIGHT (the one
person the words name, pre-filled) > ASK (nobody pre-filled) > GUESS (one of several the words name, pre-filled) > WRONG.

| Path | better | same | worse |
|---|---|---|---|
| Khata microphone (`confidentMatch` over `nameWords`, as KhataActivity.readSpoken) | 231: WRONG->ASK 151, WRONG->RIGHT 40, ASK->RIGHT 34, GUESS->ASK 6 | 101 ASK->ASK (picker order; the picker always holds the whole book) | **0** |
| Hudhud `Ask.Entry` | 233: WRONG->ASK 154, WRONG->RIGHT 40, ASK->RIGHT 33, GUESS->ASK 6 | 36 ASK->ASK (a narrower choice: e.g. [Ahmad Raza, Bashir Ahmad, Salamat Ali] -> [Ahmad Raza, Bashir Ahmad]; checked: no right person left a non-empty choice) | 4 (section 4) |
| `parse().partyName` (no caller in the app: KhataActivity reads only amount/side/day, Hudhud passes an empty book) | 61 | 0 | 5 |

The 5 `parse` rows: "salaam ahmad ko 500 diye", "salaam, ahmad ne 300 diye", "ahmad ko 400 diye theek hai" -> Ahmad Raza (a guess
between Ahmad Raza and Bashir Ahmad), "अच्छा हनीफ को 500 दिए" -> हनीफ बट (two Hanif Butts in two scripts), "ٹھیک ہے اسلم کو 500 دیے"
-> سلامت علی. Each is exactly what findParty reads for the same sentence without the talk word (controls "ahmad ko 500 diye",
"हनीफ को 500 दिए", "اسلم کو 500 دیے" in the probe): before, the talk word only hid findParty's own prefix weakness by a tie.
Open item: findParty's skeleton drops an Urdu initial alef, so "اسلم" (slm) begins سلامت علی — pre-existing, unused by the app.

Examples (Khata microphone, before -> after): "bas 500 diye" Bashir Ahmad -> asked; "acha, 300 liye" Achhan Khan -> asked;
"han 500 diye" Hanif Butt -> asked; "ٹھیک ہے 300 دیے" ٹھیکیدار اسلم -> asked; "हाँ 300 दिए" Hanif Butt -> asked; "sun 500 diye"
Sunny Traders -> asked; "allah ka shukar 500 diye" Shukar Din -> asked; "yaar ahmad ko 500 diye" Allah Yar -> Ahmad Raza;
"ustad bashir ko 500 diye" Ustad Karim -> Bashir Ahmad; "bas ghafoor ko 500 diye" (asked) -> Abdul Ghafoor; "ahmad ko bas 200
diye" Bashir Ahmad -> asked (Ahmad Raza, Bashir Ahmad). Unchanged and right: "yaar muhammad ko 500 diye" Yar Muhammad, "shukar din
ko" Shukar Din, "ali jan 500 diye" Ali Jan, "allah yar 400 liye" Allah Yar, "haan ko 500 diye" (customer Haan) offered first.

Files: /home/claude/work/agentC/probe/ (VeProbe.kt, gen.py, classify.py, out-before.tsv, out-after.tsv, changes.tsv).

## 4. The 4 Hudhud rows, and a one-line proposal for Hudhud.kt (not applied: another agent's file)

Book `exact` has a customer named exactly "Haan". "haan 500 diye", "haan, 300 liye", "haan aaj 200 diye", "haan main ne 400
diye": before, `nameWords` = [haan] -> a choice [Haan, Hanif]; after, `nameWords` = [] -> Hudhud's own whole-name path
(`byWholeName` / `wholeNamesIn`, which masks a single-word customer of 4+ letters said whole unless `questionWord` says it is a
word of the language) reads "Haan" as the customer: [Haan] pre-filled. "haan" (yes) is in none of Hudhud's lists, so its
`questionWord` does not stop it ("bas" is 3 letters, "yaar"/"theek" are already known words, so they never reach it). The same
path ALREADY read "haan ghafoor ko 500 diye" as [Haan] before this change (a pre-existing wrong person).

Proposal (measured in a third private copy, `afterh`): in Hudhud.kt `questionWord`, add `|| w in VoiceEntry.talkWords()`:

```kotlin
            w in STOP_SET || w in INTENT_SET || w in QUIET_SET || w in VOCATIVE_SET || w in ERASE_FIRST || HudhudNote.isNoteWord(w) ||
            HudhudSense.knowsWord(w) || w in VoiceEntry.talkWords()
```

Measured: harness OK 1055 (1044 + this file's 11); baseline sets identical to before (section 0); probe: Hudhud worse 0 (the 4
rows -> asked; "haan ghafoor ko 500 diye" and "haan, ghafoor ne 300 diye" [Haan] -> [Abdul Ghafoor]; "haan ji/bhai 500 diye"
[Haan] -> asked). A customer named exactly a talk word, said with a link word ("haan ko 500 diye"), is still offered.

## 5. Planted bugs (VoiceEntry.kt mutated in a private copy, VoiceEntryTalkWordsTest + VoiceEntryTest run; driver
/home/claude/work/agentC/mut/mutants.py, log mutants2.log; the unmutated control passes, 61 tests)

All 24 killed: M22 the fast path skips phrases; M23 a pause never recorded by the one-pass scanner; M24 the fast path skips
calling words; M1 fillers not talk; M2 calling words not talk; M3 link word does not keep; M4 name tail does not keep; M5 pause
ignored before a tail; M6 calling word after a name dropped; M7 filler after a name kept; M8 pause after the name ignored; M9
phrases not talk; M10 findParty partial over talk; M11 findParty whole name without talk; M12 Urdu بس/ٹھیک missing; M13 Hindi
बस/हां missing; M14 nameWords unfiltered (the old code); M15 findParty unfiltered; M16 talkWords() without calling words; M17 Urdu
یار missing; M18 Urdu محمد tail missing; M19 Hindi मुहम्मद tail missing; M20 Urdu کو link missing; M21 pause not read.

## 6. Speed

`nameWords` is the only hot path changed (`parse` only through `findParty`, whose result no app code reads). Thread CPU time
per call (/home/claude/work/agentC/probe/VeSpeed3.kt, 9 rounds after 3 warm-ups, before and after alternated three times; other
agents kept the machine at load ~4 on 2 CPUs): 61 sentences with no talk word 589/570/587 us before, 588/574/568 us after; the
363 probe sentences, mostly with talk words, minimum 501-511 us before vs 499-515 us after, medians 517-563 vs 535-604 (the
spread inside one build is wider than the gap). Most of a call is VoiceQuestion's day and span readers, unchanged. The probe's
readings were held identical across the three versions written during the speed work (regex, fast path, one-pass scanner).

## 7. Open items

- Merge the two talk-word lists (Hudhud's private `CASUAL_WORDS`/`FILLER`/`VOCATIVE` and VoiceEntry's) into one.
- Apply the section 4 line to Hudhud.kt (its owner's file) — until then a customer named exactly "Haan" is pre-filled for "haan
  500 diye" by Hudhud's whole-name path (the Khata microphone asks).
- Hudhud's `nearBest` caps a choice at 5 (`MAX_NAMES`): where a dropped talk word leaves only a common word ("khan"), the real
  person may sit outside those 5 (the whole book is still searchable on the form). Pre-existing for any common word.
- findParty's Urdu initial-alef skeleton ("اسلم" begins سلامت) — `partyName` has no app caller.
- CI's :shared:desktopTest is the new test's first Gradle run.
- The register rows BC-595..599 are in /home/claude/work/ve-rows.tsv (checked with scripts/check_bug_classes.py against a
  temporary register: OK, 5 classes with their test); not yet in docs/bug-classes.tsv.

## 8. Follow-up 3 Dec 2026: a name said whole that holds a talk word (BC-628)

CI's :shared:desktopTest on d7b632f failed HudhudCasualNameTest's positives: "Jan Test ne 500 diye" in a book of Yar Test, Ustad
Test, Dost Test, Jan Test and Sahib Test offered all five ([3, 4, 5, 2, 1]) instead of Jan Test ([4]). Root cause: `nameWords`
had no book. Without it, "jan test ne" and "yaar ahmad ko" have the same shape, so the talk rule could only drop "jan". The harness
run of section 0 did not run the desktopTest classes, which is why it missed this (since cc0e13d the harness runs
desktop_tests.txt).

Fix (VoiceEntry.kt): `nameWords(spoken, knownNames)`. A talk word stays when it and the word beside it (after or before it, with no
pause between) are two words of one name in the book (`inBookName`, over `NameSearch.spokenParts`, which is memoised: the name's
folded words and its joined pairs). "Yar Test", "Ustad Test", "Sahib Test", "Malik Haan", "جان عباس" and "जान अब्बास" said whole
stay; "yaar ahmad ko" stays Ahmad's unless the book holds a "Yar Ahmad"; "jan, test ne" (a pause between) stays talk.
`nameWords(spoken)` is unchanged (the same as passing null). `parse` passes its knownNames to `findParty` the same way.

**The callers must pass the book. These files are not mine, so I did not apply it:**
- Hudhud.kt (agent B), 3 lines: `VoiceEntry.nameWords(heard)` -> `VoiceEntry.nameWords(heard, names.map { it.name })` (two
  places) and `VoiceEntry.nameWords(half)` -> `VoiceEntry.nameWords(half, names.map { it.name })` (twoEntries).
- KhataActivity.kt (app), 2 lines: `VoiceEntry.nameWords(heard)` -> `VoiceEntry.nameWords(heard, parties.map { it.name })` in
  readSpoken and pickOrder (the Khata microphone; JVM-only, not covered by the harness).

Tests: VoiceEntryTalkWordsTest +3 (`with the book a talk word that is two words of a name said whole stays`, `... only begins a
name is still talk`, `the parsed party with the book finds a name said whole`).

Measured 3 Dec 2026 (shared harness, `scripts/shared_harness/run.sh` as of cc0e13d, which also runs desktop_tests.txt; Gradle could
not run here: Maven and Google's repositories answer 403). The copy was the live working tree (HEAD cc0e13d + B's Hudhud.kt, its
HudhudCasualNameTest/GroupGuardsTest and new tests, G's VoiceQuestion.kt, AnswerBook.kt, review_d.tsv) + this VoiceEntry.kt and test.
B's HudhudFrontDoorF17Test and VoiceQuestionWhoseDebtTest were added to desktop_tests.txt in the private copy only.
HudhudEntrySideCardTest needs Room, so it was put in desktop_tests_excluded.txt in the private copy only (CI runs it).

| Copy | Result |
|---|---|
| live tree + VoiceEntry + the 3-line Hudhud.kt patch | **97 classes, OK (1125 tests)** |
| the same without the patch (control) | 97 classes, 1125 run, 1 failure: HudhudCasualNameTest positives, "Jan Test" [3, 4, 5, 2, 1] (CI's failure) |
| HEAD + VoiceEntry + B's HudhudCasualNameTest, with / without the patch | 1093 run, 4 / 5 failures: the 4 are B's working-tree expectations against HEAD's Hudhud.kt (Person DETAILS, the side asked first), identical with or without the patch |

Planted bugs: 29 of 29 killed (M25 book rule off, M26 pair not required, M27 pause ignored, M28 only forward, M29 findParty without
the book, and M1-M24 again). M11 survived once the book rule kept "ustad karim"; it is killed again by `findParty("haan 500 diye",
[Haan, Hanif Butt])` = Haan, a whole-name match that was unchanged throughout.
