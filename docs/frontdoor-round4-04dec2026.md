# Front door, round 4: counts, questions, cheques, two entries, side asked, product spellings (4 Dec 2026)

Status: PROPOSED (agent H1; not committed, not pushed — the lead commits after the gate). Files: `Hudhud.kt`, `VoiceEntry.kt`
(shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/), the new test `HudhudRoundFourTest.kt` (jvmSharedTest, run by
the shared harness on its own name), this doc. Register rows BC-646..BC-653 staged in /home/claude/work/h1-rows.tsv. Every sentence
and name is invented (Ali Raza, Ali Khan, Ahmad, Bilal, Nadeem, Kareem Traders; Sulphur, Salato, Urea, Chlorpyrifos); no sealed,
Test A or Owner Set file was opened. No new `Ask` class; nothing writes to the book (Hudhud stays read-only: an entry is still only a
draft the owner taps).

## 0. Facts first

| Fact | HEAD b0c299e | This change |
|---|---|---|
| Shared harness `bash scripts/shared_harness/run.sh` (working tree, which also holds agent H2's in-progress VoiceQuestion/HudhudRanks) | OK (1125 tests), 97 classes | OK (1156 tests), 99 classes |
| HudhudRoundFourTest (13 tests, jvmSharedTest) | - | all pass |
| Owner Set (private runner, HEAD vs HEAD + these two files only) | RIGHT 67 of 100 labelled readings, hard zeros 0 | RIGHT 69 of 100, hard zeros 0; 11 readings changed: 2 WRONG -> RIGHT, 0 worse |
| owner_set / owner_1000 (HudhudOwnerSetTest) | 159/200, 814/1000 | 159/200, 814/1000 (the two rows a first draft lost — counts over a threshold — are kept by the figure guard) |
| review_d / review_o held rows | all held | all held (review_d not edited) |
| Planted bugs on these files, run against HudhudRoundFourTest only | - | 25 of 29 killed (section 7) |
| check_hudhud_no_dao_writes, check_hudhud_readonly, check_repo_guards, hudhud_manifest --check | OK | OK |

## 1. Where the checks sit (for the lead's merge of H2's hook)

`Hudhud.understand(heard, …)` ends, after the F17 refusal/reminder block, with `return roundFour(clean, read, n, g, language)`. All
round-4 checks are in that one private function, in this order, each acting only on a reading that would write or would answer money:

1. **Cheque** on an entry reading → `Ask.Record(RecordFacet.CHEQUE, ids, window)` (BC-648).
2. **Question about money that moved** (`VoiceEntry.asksAboutMoney`) on an entry reading → `askedAbout` (BC-647). Also a `Parties`,
   `NeedName` or `Unknown` reading of a question that says a figure and a way.
3. **Two entries** (`twoEntries`, BC-649), else **two people and two sums** → both accounts, nothing drafted (BC-650).
4. **Order to write with no side** (`writeWithoutSide`, D44.1, BC-651) → the side is asked.
5. **Count read as money** (`countAsked`, D61, BC-646) → `Ask.Count(CUSTOMERS | SUPPLIERS | PRODUCTS)`.
6. **Order to remember with only a man named** (`rememberOrder`, BC-653) → a one-option choice.

H2's hook (own-payment statements, ranking, tallies) belongs **before** the `return roundFour(...)` line: then a qualified count
("udhaar wale", "zero balance", "dawaiyan", "companiyan") is answered by H2's tally first, and `countAsked` is only the safety net
that keeps any count from being answered in rupees.

## 2. Item 1 — money vs count (D61, BC-646)

Root cause: "kitne" (how many) was a money word to the readers unless it stood straight before a people word
(`VoiceQuestion.countsPeople`, BC-622). A qualifier between them, or a goods word, left the money figure standing.

| Sentence | HEAD | Now |
|---|---|---|
| kitne udhaar wale customer hain / کتنے ادھار والے گاہک ہیں | Figure TO_GET (rupees) | Count CUSTOMERS (safety net; H2's tally to take it) |
| kitne logon ne udhaar dena hai / کتنے لوگوں نے ادھار دینا ہے / कितने लोगों ने उधार देना है | Figure TO_GET | Count CUSTOMERS |
| kitne log udhaar par hain | Figure TO_GET | Count CUSTOMERS |
| mere paas kitni dawaiyan hain / میرے پاس کتنی دوائیاں ہیں / मेरे पास कितनी दवाइयां हैं | Figure TO_GIVE (rupees) | Count PRODUCTS (H2's tally: pesticides) |
| mere paas kitni varieties / cheezein hain | Figure TO_GIVE / Count PRODUCTS | Count PRODUCTS |
| kitna udhaar hai | Figure TO_GET | unchanged (how much = money) |
| kitne customers ke zimme kitne paise hain | Figure TO_GET | unchanged (a sum asked) |
| Kitne customers ka baqaya 10,000 se zyada hai? | Figure TO_GET | unchanged (a threshold; see section 9) |
| total kitna maal hai | Count PRODUCTS | unchanged (see section 9: the stock value is an answer-side line) |

The rule: "kitne/kitni" (never "kitna") with a word of people or goods within four words; no "kitna"/"how much" anywhere, no
"kitne paise/rupay/raqam", no "kitne ka" (worth), no figure or scale word (sau, hazaar, lakh) in the sentence. Only a money-owed
reading, a side question, an unsure guess, "whose?" or nothing is turned. Suppliers when only a supplier's word is said, or when the
payables were read and no customer word is said ("kitne logon ko paise dene hain").

The answer side (`AnswerFacts.count`, H2's lock) says the whole count and, for customers, how many owe; D61's exact counts (with a
balance, at zero balance, pesticides only, in stock first) are H2's.

## 3. Item 2 — questions never draft an entry (F17 class, BC-647); cheques (D63, BC-648)

`VoiceEntry.asksAboutMoney(spoken)`: a question mark (`?`, `؟`); anywhere: kab, kis, kisne, kaun, kitne/kitna/kitni and their Urdu
(کب، کس، کون، کتنے…), Hindi (कब, किस, कौन, कितने…) and Bengali (কবে, কত, কি) forms; Roman "kya"/"kia" unless the word before it is a
noun whose verb is "kiya" ("jama kya" = deposited); Hindi "क्या" anywhere; Urdu "کیا" and English did/when/who/whom only as the first
word ("علی نے 500 جمع کیا" is a statement). `VoiceEntry.parse` gives **no amount** for a question (`Parsed.question = true`), so the
Khata microphone opens no form either (it shows its "no amount heard" note; a better note needs an :app change, section 9).

| Sentence | HEAD | Now |
|---|---|---|
| kya Ali ne 500 diye / کیا علی نے 500 دیے / क्या अली ने 500 दिए | Entry 500 got | Person ENTRIES (both Alis offered) |
| Ali ne 500 kab diye / علی نے 500 کب دیے / अली ने 500 कब दिए | Entry 500 got | Person LAST_PAYMENT |
| Ahmad ne 500 diye? / Ahmad ne 500 diye kya / did Ali Raza pay 500 | Entry 500 got | Person ENTRIES |
| kis ne 500 diye / who paid 500 | Entry 500 got (nobody) / Collected | Collected |
| kis ko 500 diye | Entry 500 gave (nobody) | Count ENTRIES (the entries written) |
| Ali ne 500 diye / Ahmad ne 500 jama kya | Entry | Entry (unchanged) |

Cheques: "Ahmad ne 5000 ka cheque diya", "aaj …", "Ahmad ko 5000 ka cheque diya", "احمد نے 5000 کا چیک دیا", "अहमद ने 5000 का चेक दिया",
"Ahmad ne cheque se 5000 diye" drafted a cash entry; now they answer his cheques (`Record CHEQUE`, today's when "aaj" is said) and
draft nothing. "Check kar lena", "چیک کرو", "चेक करो" are checking, not a cheque. **Gap (D63):** Hudhud has no way to open the cheque
form prefilled (received, person, today) — that needs a new `Ask` (or an :app action) and the lead's go; `VoiceEntry.Parsed.cheque`
is set so the Khata microphone can take the cheque's way instead of cash (its amount is kept; KhataActivity is :app, not changed here,
so the Khata microphone still drafts the cheque's sum as an entry until that is wired).

## 4. Item 3 — two entries in one sentence (BC-649, BC-650); "likh do" asks the side (D44.1, BC-651)

Design (safest): every amount stays its own entry on the existing entries card (each row opens that customer's form filled in;
nothing is written without the owner's tap); where the sentence cannot be cut into two whole entries, **both accounts open and
nothing is drafted** — never the first alone, never the amounts merged.

- Cuts: an "and" word, a "then" word (phir, fir, then, پھر, फिर…), a comma (`,` `،` `;` `۔` `।`), or a name of the book straight after a
  word of giving.
- A half with no verb borrows the other's only when both halves mark their man alike (ko…ko, se…se, ne…ne) and it names its own man
  ("Ali Raza ko 500 aur Bilal ko 300 diye"). "Ahmad se 500 liye aur Bilal ko 300" lends nothing (opposite markers) → both accounts.
- A half with no name carries the first half's doer only when it says its own verb ("Ahmad ne 500 diye aur 300 ka maal liya": Ahmad
  took the goods → I gave 300). "Ali Raza ko 500 diye, 300 kal" has neither → one entry, as at HEAD.
- Two people (every word of each name said) and two sums (a figure before bori/kg/tareekh/din… is not a sum) with one entry read →
  both accounts.

"Ali Raza ke khate mein 500 likh do", "… daal do", "… add kar do", "Ali Raza ka 500 likh do", "Ahmad ke naam 500 likh do", "Ahmad ke 500
likh lo", "علی رضا کے کھاتے میں 500 لکھ دو", "अली रज़ा के खाते में 500 लिख दो": the side is asked with two taps. Also with "udhaar" or
"jama" said: for a supplier "udhaar" is goods taken on credit (I got), and the name carries no side of its own, so one tap decides.

## 5. Item 4 — product names across scripts (BC-652)

The bridge (`Hudhud.Form`) now also reads a Latin spelling as it is said: "ph" as f ("Sulphur" meets "सल्फर", "सल्फ़र", "سلفर") and a
"y" between consonants as i ("Chlorpyrifos" meets "क्लोरपायरीफॉस"), each with an "ea" read apart. "सलाटू", "सलाटो", "سلاٹو" already met
Salato; "यूरिया", "یوریا" Urea (BC-350/351). Nothing is added for a product that is not in the book.

## 6. Item 5 — talk and fillers (verified) and "yaad karo" (BC-653)

Verified unchanged and right: "haan yaar", "haan ji", "walekum salaam", "yaar", "theek hai", "haan ji theek hai", "achha ji", "ok ji",
"ہاں جی", "ٹھیک ہے", "हाँ जी", "ठीक है" open nobody and write nothing. Broken and fixed: "yaad karo Nadeem chacha", "yaad karo Ahmad
bhai", "Ahmad bhai ko yaad karo" opened the man silently (with another name the sense happened to read it as talk, so the class was hidden); now a one-option choice
("haan" takes it). "yaad karo Nadeem chacha ka hisaab" asks his account and stands.

## 7. Tests and planted bugs

`HudhudRoundFourTest` (shared/src/jvmSharedTest/.../data, 13 tests) holds every sentence above in Roman Urdu, Urdu and Devanagari
where the class has them. Planted bugs (each one edit on a copy outside the repository, the engine rebuilt, the test run; 29 in all):
killed 25 — count gate off, goods read as customers, the voice entry's question amount kept, "kab" not the last payment, cheque gate
off, comma cut off, "then" words off, the carried doer off, the same-marker rule off, two-people rule off, any-word name match, the
figure-after rule off, write-side order off, write helpers off, "ph"/"y" spellings off, the "jama kya" nouns off, "check karo" off, the
"?" off, Roman "kya" off, the Parties-question branch off, the qualified-count skip off, the remember order off, its kin words off, its
book words off. Survived 4, each because a second guard holds the same class (defence in depth, said here rather than hidden): the
entry-reading question branch (the voice entry already gives no amount to a question, and the Parties branch answers it), the
figure/scale and the "kitne paise" guards of `countAsked` (the qualified-count skip catches those sentences first), and `rightNamed`
in the verb lending (the same-marker rule already refuses a half with no marker).

## 8. Measurements

Owner Set: `/home/claude/work/owner-set/baseline/runner/run.sh HEAD` for the base, and the same runner (a copy pointed at a tree of
HEAD with only `Hudhud.kt` and `VoiceEntry.kt` replaced, so other agents' work is not counted) for this change. The owner's sentences
stay in the private folder; only counts are written here.

## 9. Not done, with the reason

- D61's exact counts (customers with a balance, zero balance, pesticides only, stock-in first) and the stock value for "total kitna
  maal hai" / "stock ki value kitni hai" (read today as Count PRODUCTS and the low-stock list): answer side, H2's lock and hook.
- "Kitne customers ka baqaya 10,000 se zyada hai" (a count over a threshold) stays the money figure: needs a threshold count answer
  (wave 2).
- The cheque form prefilled from Hudhud (D63) and the Khata microphone's own handling of `Parsed.question` / `Parsed.cheque`: :app.
- Latin spelling variants ("sulfur", "salfar" for Sulphur): same-script search is `NameSearch.fold` (ui/NameSearch.kt, the whole app's
  search, not in this lock).
- Acronyms said by their letters ("डीएपी" for DAP): not bridged.
- "Ahmad 500 aur Bilal 300 diye" (bare names, one verb): both accounts open; no verb is lent without a case marker to lend it by.
