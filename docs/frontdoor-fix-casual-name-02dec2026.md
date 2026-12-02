# Front-door fix: casual talk opened a customer (2 Dec 2026)

Status: PROPOSED (not committed, not pushed). Fixes the open faults BC-473, BC-474, BC-475 (docs/casual-talk-gap.md G1, G2, G5)
and the independent review of the first fix (C1 critical, M1-M4, L1-L5; section 3). H =
`shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/Hudhud.kt`; line numbers are the working tree's. Every
figure below was MEASURED with the shared harness (lesson 93), the review's probe and `scripts/hudhud_baseline.sh`; nothing here
is predicted. Every sentence and name is invented (claude-input shapes, D25); no sealed or test-a file was opened.

## 0. Facts first

| Fact | HEAD a0e50b3 | This change |
|---|---|---|
| Harness tests (94 classes: every jvmSharedTest Hudhud*/Voice* + desktopTest HudhudCasualNameTest, HudhudGroupGuardsTest) | OK, 1065 | OK, 1079 |
| held-out strict | 1080/1170 | 1080/1170 |
| owner_set | 159/200 | 159/200 |
| owner_1000 | 813/1000 | 813/1000 |
| review_d / review_o (OK rows read as held) | 1047/1047, 1074/1074 | 1047/1047, 1074/1074 |
| Entity "wrong" (side, amount, person, product, days) in every set | 0 | 0 |
| Rows whose reading changed (all 4,491 rows of the five sets, every reading dumped) | - | **0** (the two dumps are byte-identical) |
| Review probe: readings over 7 books (395 sentence lines) | 2,165 | 276 changed: every one listed in section 4 |
| ... of them a NEW wrong person, wrong amount or product -> shop total | - | **0** (section 4) |
| Planted bugs (one at a time, the file put back) | - | 14 of 14 killed (section 6) |

Not run here (need Gradle/Room): HudhudWordsTest, HudhudPartyBalanceGateTest, HudhudSentenceWritesNothingTest, HudhudNoDataTest,
HudhudRolesMatrixTest, HudhudCounterReasonsTest. CI is their first run, and :shared:desktopTest is HudhudCasualNameTest's.

## 1. Root cause

Two causes, found by running the engine, not one.

**G1/G2 (call words).** `whoIsNamed` (old H:4036-4054) let a calling word that is also a name part (`CALLS_AS_NAMES`, old
H:5231) be searched as a loose name whenever the plain words named nobody (old H:4041-4043; `namedIn` admits it at old H:5172,
`(soft && w in CALLS_AS_NAMES)`). The only brake was a shop reading (`book(m)`, old H:4046). Small talk has no shop reading, so
"kya scene hai yaar", "salaam dost", "shukriya ustad", "wah ustad" became `Parties(<the man named Yar/Dost/Ustad>)` at the named
branch (old H:2633), which runs before loose talk and greetings (old H:2656-2660). Nothing asked whether the sentence was about a
person at all: the name was used before the kind was decided. G2 is the same fault, not a list gap: "shukriya yaar" was saved only
because "yaar" is in FILLER (whole talk, old H:4926-4927) and "ustad" is not.

**G5 ("yaar bas theek hoon" opened Bashir Ahmad).** Not a call-word fault: the same sentence opened Bashir in a book with no call
names at all (measured). "bas" (only) is no word the sense bank taught, so `shortOrdinaryPrefix` (old H:3994-3997) does not guard
it, and the name search takes a 3-letter word as the start of a name part ("bas" -> "Bashir"). "bas theek hoon" alone read as talk
only because the sense was sure enough (>= 0.92, `decide`) to overrule the name; "yaar" in front made it less sure and the rules'
Bashir stood.

**C1 of the review (the first fix's own fault, BC-476): a courtesy word + a short or variant name gave a wrong amount.** The first
fix switched the start-of-name search off for EVERY word of a sentence with any talk word in it (`smallTalk`, one gate for the
whole sentence). "shukriya, rafiq ko kitne dene hain" in a book with Muhammad Rafique then met nobody ("rafiq" is not a whole word
of "Rafique") and fell to the shop's total to give; "good, sarso kitna bika aaj" lost Sarson Oil and became the day's sales; 93
such readings on the reviewer's probe. The gate never asked whether the sentence asked data.

## 2. The change (H only)

One rule from docs/frontdoor-kind-spec.md: a calling word is a word, not a name, unless the sentence is about a person; a word
of the talk itself is a name only as a whole word; and only a sentence that is talk and nothing else holds its other words so.

1. `asksOfSomebody(said, m)` (H:4101): the sentence asks something of a person = a calling word tied by a link word to the rest
   (`CALL_LINKS`, H:4184: `LINK_AFTER + KO` + ne/se in Latin, Urdu, Hindi, Sindhi: "yaar ka", "dost ko", "jan ne"); a word that
   can only be a name tied to the rest when goods are not asked (`onlyAName`, `GOODS_ASKED`: "yaar Ali ka kitna baqi hai" with no
   Ali in the book, "Yar Muhammad se 2000 lene hain"; not "theek hai yaar, basta ka rate"); a person's fact (`facetOf`); his
   account or money (concepts ACCOUNT, PAYMENT, ENTRY, CREDIT); a payment to come (WILL_PAY, PAY).
2. `whoIsNamed` (H:4056): when the plain words name nobody and the sentence does not ask of somebody, the calling word names
   nobody (its soft count dropped; the old tail is `whoIsNamedSoft`, H:4074). A calling word still NARROWS a plain name.
3. `SentenceKind` (H:4118, review L2): `about` and `onlyTalk` are read once per sentence and handed to `whoIsNamed` for the
   customers, the goods and the staff. `onlyTalk` = not `about` + `smallTalk` (a talk phrase or a greeting, H:4128) +
   `asksNoData` (H:4141: no data concept (`DATA_CONCEPTS`: count, phone, address, limit, promise, payment, entry, credit, goods,
   price, stock, cost, bill, invoice, cheque, report, money, account, salary...), no figure or money-direction word
   (`DIRECTION_SET`), no order ("likh do", `saysOrderDo`), no voice-question keyword, no `VoiceQuestion.classify` reading).
4. `mayName` (H:4166), used by `namedIn`'s filter (H:5342): a word of the talk itself (`CASUAL_WORDS`, H:4194: the one-word
   entries of HOW_ARE_YOU, THANKS, BYE, PRAISE, FINE, the greeting's words, and "bas") names somebody only as a whole word of a
   name (`wholeNameWord`, H:4002; `Prepared.whole`) in EVERY sentence; in a sentence that is talk and nothing else, every word
   only as a whole word or the same word spelt with more vowels (`Prepared.spelledLonger`, H:4597: "rafiq"/Rafique stays G7's
   reading, "barkat"/Barkatullah and "allah"/Allahyar do not); in any other sentence as the search always found it (C1 closed).
5. "What's up" (`WHATS_UP`, H:5133; `howAreYou`, H:5140): "kya/kia/kiya scene", "کیا سین", "क्या सीन" is how-are-you only when no
   link word (ka/ki/ke and the other `LINK_AFTER` words, کا/کی/کے, का/की/के) stands right before its "kya" — "dukaan ka kya scene
   hai", "bill ka", "aaj ka", "payment ka", "rafiq ka" ask the book (review M1) — or when what stands before the link word means
   "you" ("aap ka kya scene hai": HEAD read WHO_ARE_YOU there, now HOW_ARE_YOU; listed and kept).

No word list of names, FILLER, STOP, VOCATIVE or CALLS_AS_NAMES was changed; no model, label, bank or set file touched.

## 3. The review of the first fix, point by point

| Point | Severity | Closed by | Held by |
|---|---|---|---|
| C1 courtesy word + short/variant name or product prefix -> shop total / whose | critical (wrong amount) | per-word rule (`mayName`, `CASUAL_WORDS`) + the sentence gate only in talk that asks no data (`SentenceKind.onlyTalk`, `asksNoData`) | `C1 - ... keeps the man` (16 sentences incl. ok thanks / hi / nice), `C1 - ... keeps the product` (13), planted bug C1-asksNoData-dropped |
| Theekedar ("theek hai yaar, basta ka rate" -> Took(Theekedar)) must not come back | - | "theek" is a talk word: whole only | the C1 product test, `a talk word is a name only as a whole word` |
| M1 "X ka kya scene hai" became HOW_ARE_YOU | medium | the link-word rule in `howAreYou` | `M1 - the scene OF something asks of it` (dukaan, bill, rafiq, Urdu; aaj, payment, chequon never talk) |
| M2 "shukriya/salaam rafiq" vs "salaam ghafoor" | medium | per-word rule + `spelledLonger` | `M2 and G7 ...`: all three open the man, as HEAD |
| G7 real name with a greeting | owner's | unchanged from HEAD | the same test |
| M3 G14 "yaar mood kharab hai", G23 "dost kal milte hain" | medium | pinned as KNOWN GAP readings (no person) | `KNOWN GAP - G14 and G23 ...` |
| M4 "ustad kitne paise dene hain" -> the shop's TO_GIVE (HEAD: Ustad's account) | owner's judgement | left: nothing ties "ustad" to the money, and "kitne paise dene hain" alone is the shop's total; the owner decides whether a bare calling word there means the man | `owner judgement calls, measured` |
| L1 tests that kill M1/M2/M6 | low | a variants book (Muhammad Rafique, Tarique, Shafique, Ishaque, Siddique, Theekedar Aslam, Abdul Ghafoor...) with products (Sarson Oil, Lambda, Emamectin, Chlorpyrifos, Basta, Urea); "dost ko 500 diye", "jan ne 500 diye" as entries | section 5 |
| L2 smallTalk worked out per call | low | `SentenceKind`, once per sentence | - |
| L3 CALL_LINKS repeated KO's words | low | `LINK_AFTER + KO + ...` | planted bug M1 |
| L5 this write-up | low | rewritten | - |

Also measured and rejected: the review's candidate f2 alone (the whole-sentence gate with `asksNoData`, every word whole only)
took "salaam rafiq", "shukriya rafiq", "hello rafiq" from Muhammad Rafique and "salaam tariq bhai" from Tarique Mehmood (to the
clock) — G7's readings — and without the number rule "theek hai sarso 2 bottle likh do" lost Sarson Oil; hence `spelledLonger`
and the number/direction/order rule in `asksNoData`.

## 4. The probe: HEAD vs this change (7 books, 2,165 readings, 276 changed)

The review's probe (/home/claude/work/fd-review/probe: Probe.kt over the books callers, muh, plain, real, urdu, vari, short; the
review's 221 lines, the fix agent's 100, 50 C1 lines and 24 more), classified against HEAD's reading of the same sentence with
the courtesy and calling words taken out:

| Changed readings | n | What |
|---|---|---|
| A person or a product (HEAD's wrong one) -> talk | 68 | salaam/shukriya/wah ustad, سلام دوست, yaar bas theek hoon, bas theek hoon, khush raho yaar; one owner's call: "شکریہ رفیق" (Urdu "rafiq" is also "friend") -> THANKS, pinned |
| "kya scene" alone -> HOW_ARE_YOU | 77 | kya/kia scene hai, kya scene hai yaar, tumhara/aap ka kya scene hai, کیا سین ہے, क्या सीन है |
| The same as HEAD's reading without the courtesy or calling word | 55 | Theekedar Aslam no longer taken by "theek" (the man, the product's stock/price/cost, an entry); "theek hai yaar, basta ka rate" -> Basta's price |
| HEAD's list minus Theekedar | 3 | theek hai ab shahzad ka bata -> Shahzad only |
| "yaar kal ka kya scene hai" -> the cheques' status (as without "yaar") | 5 | |
| Other | 15 | "theek hai bas" -> low-stock list (5; HEAD: Basta / Took(Bashir), a list, no amount), NeedName or Unknown for "yaar bas theek hoon", "theek hai, glypho kitna bika" -> whose? (HEAD: Theekedar), "yaar mood kharab hai" -> expiring goods (M3, pinned) |

**No new wrong person:** no changed reading opens anybody HEAD's reading of the same words without the courtesy word did not.
**Shop figures among the changed readings, each with its reason:** "ustad kitne paise dene hain" -> TO_GIVE (10, M4); "dost kal
milte hain" -> Guessed(yesterday's sales) (6, M3 pin); "yaar mood kharab hai" -> EXPIRING (8, M3 pin); "yaar khush hoon" ->
Guessed(who owes most) (2, = HEAD's "khush hoon"); and three in the book with no such name, each HEAD's own reading of the
words without "theek hai": "tariq se kitne lene hain" -> TO_GET (no Tariq in that book), "ishaq ne kitna diya" -> collected
(no Ishaq), "chlorpy ka profit" -> the month's profit (HEAD reads "chlorpyrifos ka profit" so too: the engine has no profit per
product). HEAD read all three as Theekedar Aslam. None is a product's or a named man's question turned into the shop's total.

## 5. Tests (shared/src/desktopTest/.../HudhudCasualNameTest.kt, 23 tests)

- The four KNOWN GAP tests of G1, G2, G5, G1-no-name assert the right reading; hard negatives (15 sentences, three scripts, two
  books) and positives (facts asked of the man a calling word names; full names; entries) as in the first fix.
- The review's: C1 man (16) and product (13) in the variants book; a talk word is a name only as a whole word (theek, bas, wah,
  salaam; "Bas" as a real customer still named); M1 (8 exact readings + 3 "never talk"); M2/G7; calling words tied by ko/ne/se
  (incl. "dost ko 500 diye", "jan ne 500 diye" as entries of Dost/Jan Muhammad); account/payment/credit asked of a calling word;
  a number after a thank-you is an entry ("shukriya ghaf 500" -> Abdul Ghafoor; KNOWN GAP pin: "theek hai, ghaf 500" offers
  Theekedar too, the entry path naming by `VoiceEntry` words, as HEAD); KNOWN GAP pins G14/G23 and "salaam, khush raho" -> Khushi Muhammad (HEAD's reading: "khush" is an unknown word with a vowel
  short of Khushi, exactly as "rafiq" of Rafique); owner judgement pins (M4; "شکریہ رفیق"); small talk that asks nothing names
  by whole word or longer spelling only (barkat, rehmat, allah; KNOWN GAP pins "salaam, allah ka shukar hai" -> Allahyar and
  "shukriya, insaf ki baat hai" -> Insafullah, as HEAD: a word no list knows tied by "ka"/"ki" counts as a name asked of).

## 6. Planted bugs (one at a time; each compiled and run against HudhudCasualNameTest + HudhudGroupGuardsTest, the file put back)

| # | Breakage | Result | Test that failed |
|---|---|---|---|
| M1 | ko/ne/se taken out of `CALL_LINKS` | killed, 2 | calling word tied by ko/ne/se; owner judgement (Urdu rafiq) |
| M2 | the greeting clause of `smallTalk` removed | killed, 1 | small talk that asks nothing ("salaam, barkat ho") |
| M6 | the ACCOUNT/PAYMENT/ENTRY/CREDIT line of `asksOfSomebody` removed | killed, 1 | calling word with the man's account, payment or entry |
| PW1 | the per-word rule off (a talk word may begin a name) | killed, 5 | talk word whole only, hard negatives, G5, C1 |
| PW2 | "bas" out of `CASUAL_WORDS` | killed, 1 | talk word whole only ("yaar bas theek hoon" -> Bashir) |
| C1 | `asksNoData` dropped from `onlyTalk` (the first fix's whole-sentence gate) | killed, 2 | both C1 tests |
| TG1 | the talk-only gate off | killed, 1 | small talk that asks nothing |
| TG2 | the number / money-direction rule of `asksNoData` off | killed, 1 (after the test was added; it SURVIVED the first round) | a number after a thank-you is an entry |
| TG3 | `spelledLonger` off | killed, 3 | small talk that asks nothing; M2/G7 |
| SC1 | the link-word rule of `howAreYou` off | killed, 1 | M1 |
| SC2 | "what's up" off (`howAreYou` -> HOW_ARE_YOU only) | killed, 5 | hard negatives, G1, G1-no-name, M1 |
| CA | the calling word names nobody (`if (plain.isEmpty() && calls && !about)`) off | killed, 8 | talk word, hard negatives, G1, G2, G5 |
| OA1 | the `onlyAName` line of `asksOfSomebody` removed | killed, 3 | small talk that asks nothing; ko/ne/se ("Yar Muhammad se 2000 lene hain") |
| OA2 | its goods exception removed | killed, 1 | C1 product ("theek hai yaar, basta ka rate") |

14 of 14 killed. The run: /home/claude/work/fd-fix3/mut.sh (the harness's compile, the two test classes; 35 tests).

## 7. What is left (not this fix)

- KNOWN GAPs pinned above: G14, G23, "salaam, khush raho", "salaam, allah ka shukar hai", "shukriya, insaf ki baat hai".
- Owner's decisions: M4 ("ustad kitne paise dene hain"), "شکریہ رفیق", G7 (a greeting with a real name opens him, as HEAD).
- "theek hai bas" reads the low-stock list (the sense's), not talk; "yaar bas theek hoon" reads Chat(ADDRESS), not FINE.
- G4 soft name words (khair, din, bacha) in small talk without a talk phrase; a 5+ letter ordinary word that begins a name in a
  sentence with no talk phrase ("aaj dil khush hai" -> Khushi).
- The entry path's own name words (`VoiceEntry.nameWords`) still let a talk word begin a name: "theek hai, ghaf 500" offers
  Theekedar Aslam beside Abdul Ghafoor, "salaam, shahza 300" Salamat Ali beside Muhammad Shahzad (a choice of two, as HEAD; the
  same class as BC-475 on the entry side; next patch).
- "yaar 500 diye" drafts an entry for Yar (the entry path names by `VoiceEntry.nameWords`); the owner sees the draft.
- No measured set holds a calling-word name, so the sets cannot show this class; HudhudCasualNameTest and the probe are its measure.
