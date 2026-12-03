# Front-door fix: F17 denial and refusal, D44, G3/G7, the casual-name review's test gaps (2 Dec 2026)

Status: PROPOSED (not committed, not pushed). Lock extended by the coordinator (3 Dec 2026) to AnswerBook.kt, its tests, the nine
strings.xml files and review_d.tsv:191. Register rows BC-585..BC-594 (staged in /home/claude/work/fd2-rows.tsv). H =
`shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/Hudhud.kt`; line numbers are the working tree's. Every figure
below was MEASURED with the shared harness (lesson 93) on scratch copies made by `git archive` of HEAD a5b3e28 (which carries agent
C's VoiceEntry talk-word commit d7b632f) and, first, of 7ba9bd2; settings.gradle.kts and app/src/main/assets/hudhud/sense.bin present
(same SHA-256), and RowDump and the probes stop with "no sense.bin" when the model is missing. The five sets read byte-identically at
7ba9bd2 and a5b3e28, and at 7ba9bd2 identically to the casual-name fix's final dump. Every sentence and name is invented
(claude-input shapes, D25); no sealed or test-a file was opened. VoiceEntry.kt and VoiceQuestion.kt were NOT touched.

## 0. Facts first

| Fact | HEAD 7ba9bd2 | This change |
|---|---|---|
| held-out strict | 1080/1170 | 1080/1170 |
| owner_set | 159/200 | 159/200 |
| owner_1000 | 813/1000 | 813/1000 |
| review_d / review_o (OK rows read as held) | 1047/1047, 1074/1074 | 1046/1047, 1074/1074 (the one row: section 4, better) |
| Rows whose reading changed (all 4,491 rows of the five sets) | - | **1** |
| Review probe of the casual-name fix (7 books, 2,165 readings) | - | 23 changed (at a5b3e28; 26 at 7ba9bd2, 3 of them since done by C's VoiceEntry), every one in section 4; 0 new wrong person, amount or side |
| This fix's own probe (F17, D44, G3/G7, the test gaps, the coordinator's extra shapes: 384 readings) | - | 138 changed, all in the intended direction (section 4) |
| Harness tests at a5b3e28 (every jvmSharedTest Hudhud*/Voice* + desktopTest HudhudCasualNameTest, HudhudGroupGuardsTest, HudhudFrontDoorF17Test) | - | 1096 run, 2 failures, neither this fix's own: HudhudReviewSetTest's review_d row (section 4: the held reading needs updating, outside this lock) and HudhudCasualNameTest "positives" ("Jan Test ne 500 diye" offers all five "... Test" men: fails at HEAD a5b3e28 without this change, from d7b632f's talk words; section 7) |
| Planted bugs | - | section 6 |
| Speed (speed.sh, 879 sample questions x 3, two alternating rounds, load 3.7-4.4) | mean 19.5 / 20.0 ms (9 names), 21.8 / 18.8 (1,000) | 20.3 / 20.7 ms, 18.5 / 20.7: within the rounds' own spread (the base moved 3 ms between rounds); the 586 sample readings byte-identical |

## 1. Root causes

1. **F17 refusal (BC-585).** Nothing asked whether the sentence refuses the writing: "Ali ko 500 diye, abhi mat likho", "entry na
   karo", "rehne do", "don't write it yet", "مت لکھو", "मत लिखो" were entries (the rules' reader and the sense's entry label both read the
   amount and the verb and stopped there). The same for a reminder asked for with an amount ("Bashir ko yaad dilao 500 ka": the sense's
   entry label at 1.00).
2. **F17 denial with a name (BC-586).** The rules read "Ali ne nahi diya", "Ali ko nahi dena", "Ali did not pay" as Ali's account (H's
   Marhala 1 rule); `decide` let the sense turn it into the shop's list of who has not paid / total to give at 0.92+, because "Ali" alone
   is short and not "named surely". The man was dropped.
3. **Positive twin flipped (BC-587).** "usne paise de diye" was the list of who has NOT paid (the sense, 0.79): it learnt the words from
   the denial as well.
4. **D44.1 (BC-588).** `askFor` took the side from the sense's label when VoiceEntry read none: "Ali Raza 500" was "I gave", "500 Ali
   Raza" "I got".
5. **G7/D44.2 (BC-589, BC-590).** `nameAlone` (a courtesy and his name is his account) held only for one id spelt exactly; with two Alis
   or "rafiq" for Rafique the sense's "address" (0.99) or details label won. In Urdu letters "رفیق" is a calling word (Persian "friend"),
   so "سلام رفیق" read as a bare salaam while Latin "salaam rafiq" opened him.
6. **Talk words begin names (BC-591, BC-592, BC-594).** "haan" (yes) began Hanif; "shukar hai", "salamat raho", "khush raho" were no
   talk phrases and their words are names (Shukar Din, Salamat Ali, Khushi); the entry path's own name words skipped the whole-word rule
   of talk words ("bas ghafoor 900" offered Bashir).
7. **Money not come (BC-593).** The attendance reader took "nahi aaya" with no money check ("paisa nahi aaya" was staff attendance), and
   the shop reader took MONEY + CAME as money collected with no denial check ("paise nahi aaye" was money that came: the opposite).

## 2. The change (H only)

| Rule | Where | What |
|---|---|---|
| No write on a refusal or reminder | `understand` H:531, `refusesWrite` H:588, `remindsOnly` | Any reading that opens an entry (plain, guessed, two, a choice) becomes the named man's account (`Parties`), else "ji?" (`Chat(ADDRESS)`) for a refusal, "whose?" for a reminder. A refusal: "not" right before a word of writing (mat/na/nahi likho, مت لکھو, मत लिखो), or after it unless forgetting follows ("likhna mat bhoolna" still drafts), "baad mein likhna", "entry mat/na karo", English "don't/do not write/save/add/enter/record", and "rehne do", "chhoro", "cancel", "never mind". A bare refusal the readers were unsure of ("abhi mat likho" was a guessed returns page) is "ji?". |
| A denial of a named man is his account | `decide` H:2079, `namedTied` H:1971 | When the rules read his account and the sentence denies money moving or states a debt (`VoiceQuestion.moneyNotMoved`), the sense's shop-wide money labels (`SHOP_MONEY_LABELS`) do not turn it — only when his name is tied to the rest ("Ali ne", "Ali ko", English "Ali did/has/never..."), so Arabic "على" (on) is no Ali. A "why" is left as it was (G13, HudhudWhyTest pins "Ali ne paise kyun nahi diye" as the not-paid list). |
| A giving said is never "not paid" | `decide` H:2136 | The sense's not_paid label is not taken for a statement of money given with no word of not, no lateness and no question. |
| D44.1 | `askFor` H:2555, `nameAndAmountOnly` H:552 | A name and an amount and nothing else (Latin little, calling and talk words, a day, "likho") asks the side: `DidYouMean([Entry(gave), Entry(got)], Unsure.SIDE)` — the existing side question's shape (Coordinator CLARIFY "side", Certainty ASKED). Any other word may be the side said in a way VoiceEntry cannot read ("udhaar likho", "wapas kiye", Arabic "عطيت", "جاني من", "on credit") and keeps the label's side as before: measured, asking on every VoiceEntry miss cost 13 held-out rows whose side WAS said. |
| D44.2 | `decide` H:2073, `courtesyAndName` H:1957; `greetsByName` H:4242 | A greeting or thank-you with callings and words that each name one of the men read is his account, also for two Alis or a variant spelling. "سلام رفیق" names Rafiq like Latin "salaam rafiq" (`NAME_FIRST_CALLS`: only "رفیق"; only after a greeting — "شکریہ رفیق" stays thanks, D44.4; "سلام دوست" stays talk). |
| Talk words | `YES_WORDS` H:4386 (in `CASUAL_WORDS`), `YES_SET` in the calling-only rule H:2667; `questionWord` H:782; `PRAISE` H:5394, `FINE` H:5413; `partiesOf` H:4621 | "haan", "hmm" name only as a whole word, and "haan ji", "ہاں جی", "हाँ जी" are an answer to being called; a one-word name made of a talk word the voice entry sets aside (`VoiceEntry.talkWords()`, agent C's) is not said whole by "haan 500 diye"; blessings ("salamat raho", "khush raho", "jeete raho", Urdu, Hindi) are praise, answered "Shukriya"; "shukar hai", "allah ka shukar" are "fine" ("Sun kar khushi hui"); an entry's name words keep the talk words' whole-word rule. CASUAL_WORDS was NOT replaced by `VoiceEntry.talkWords()`: that set holds the calling words (yaar, jan, dost), which the calling-word rules still let begin a name when tied ("yaar ne kitna liya" -> Yar Muhammad); whole-word-only for them would change those readings. |
| Thinking aloud | `THINKING_ALOUD`, `asksOfSomebody` H:4286 | "mere jo kya kehte hain usko yaar" ("what do you call it") asks no fact of anybody: the calling word names nobody ("whose details?" instead of Yar Muhammad's). |
| D44.1, put in the khata | `PUT_IN` H:566 | "Ahmad ke khate mein 500 add karne hain", "khate mein 500 daalo", "add karo" name no side: asked; "jama" (got) and "udhaar" (gave) still draft on their side. |
| Money not come | `recordOf` H:1384, `book` H:3827 | A money word with no staff word is no attendance; MONEY + CAME denied is the not-paid list. |

## 3. D44 point by point

1. "Ali Raza 500", "bas ghafoor 900", "ghafoor 900", "500 Ali Raza", "Ali bhai 500", "علی رضا 500": side asked, both ways the same men.
   **The card (AnswerBook.entrySide, called from `unsure` when every option is an entry):** its own question,
   `hudhud_ask_entry_side` ("%1$s — diye ya liye?", "%1$s — did you give it, or get it?", added in all nine strings.xml beside
   `hudhud_ask_side`; **Sindhi, Bengali, Arabic, Farsi and Indonesian wording for a native read**), the man under it when the words
   name one, and two chips in the khata's own words, `i_gave` / `i_got` ("Main Ne Diya" / "Main Ne Liya" — the khata's buttons, chosen
   over `you_gave` / `you_got`, which are the statement's columns). Nothing is drafted before a tap; a chip is the Entry itself, so
   `AnswerBook.entry` answers it: his form filled in on that way and amount, or the picker of both men of one name on that way. A
   helper's read-only copy is told it cannot write (`viewer_refused`) and offered no chip. The card has no `spoken` words of its own (a
   spoken lambda may not read an amount: HudhudRolesTableTest), so the voice reads it by `speech`'s rule, the amount hidden where
   balances are hidden. HudhudEntrySideCardTest (desktopTest, Room:
   CI only — Maven is closed to this session, so it was not compiled here) holds the card, both chips' drafts, the two-Ali picker,
   the read-only copy and the figure side question unchanged.
2. "salaam Ali bhai", "salaam Ali", "hello Ali", "assalam o alaikum Ali bhai" open the account (both Alis as a choice); "salaam rafiq" and
   "سلام رفیق" agree in both books (Rafique in Latin, رفیق احمد in Urdu letters). "salaam Ali bhai, kya haal hai" stays talk.
3. "dost kitne dene hain", "ustad 500 dene hain", "ustad kitne paise dene hain" -> TO_GIVE; "yaar 500 lene hain", "یار کتنے پیسے لینے
   ہیں" -> TO_GET (500 unused), in a book with Yar/Ustad/Dost/Jan Test and one with the Muhammads: pinned, unchanged.
4. "شکریہ رفیق" stays THANKS, with a salaam too ("سلام شکریہ رفیق"). **Open for the owner:** Latin "shukriya rafiq" opens Rafique
   (the casual-name fix's M2 pin, now his account rather than his details card), so thanks + Rafiq reads differently by script.

## 4. Changed readings, classified

**The five sets (4,491 rows): 1 changed.** review_d en "whose money has not come": Record(attendance) -> Figure(NOT_PAID). Better (a
money sentence read as staff who did not come; D49: not paid = a balance to get and no payment in 30 days). **review_d.tsv:191 changed
deliberately from `Record` to `Figure:NOT_PAID`** (3 Dec 2026, the coordinator's yes; the data manifest regenerated with
scripts/hudhud_manifest.py).

**The casual-name review probe (2,165 readings): 23 changed at a5b3e28, 0 worse** (at 7ba9bd2 also 3 entries that no longer offered
Theekedar or Wahid beside Rafique; d7b632f now does that in VoiceEntry).

| n | Change | Class |
|---|---|---|
| 11 | courtesy + a man's name -> his account (was his details card, or "ji, farmaiye"): salaam/shukriya/hello/thanks rafiq, "salaam/shukriya rafiq bhai", "شکریہ بشیر", "शुक्रिया बशीर" | D44.2; same man, better |
| 7 | "khush raho yaar" -> PRAISE (3 opened Khushi Muhammad / خوشی محمد / a customer named "Khush", 4 were "ji, farmaiye") | better; a customer whose name IS "Khush" is no longer opened by the blessing (as Salamat Ali by "salamat raho") |
| 4 | "salaam, khush raho" -> PRAISE (was Khushi's details) | better (a casual-name KNOWN GAP closed) |
| 1 | "hello, shukar hai" -> FINE (was Shukar Din) | better |

**This fix's probe (384 readings, 138 changed at a5b3e28):** F17 45 + 12 (every refusal and reminder no longer drafts; the denials of a
named man are his account, English "Ali did not pay" too; "paise nahi aaye" / "paisa nahi aaya" not-paid; "usne paise de diye" no longer
not-paid), D44.1 34 (side asked), G3/G7 and the gaps 36 (greeting + name, haan, shukar/salamat/khush, رفیق across scripts, Bashir/Theekedar
out of entries), the coordinator's shapes 11 ("add karne hain" / "daalo" asked, "haan ji" / "ہاں جی" / "हाँ जी" an answer to being
called, "kya kehte hain yaar" no Yar Muhammad). No changed reading opens a
person HEAD's reading of the same words without the courtesy did not, puts an amount on another side, or drafts where HEAD did not.

## 5. Speed

speed.sh (879 sample questions, 3 reps, base and this change alternated twice in one sitting, other agents' work on the machine, load
3.7-4.4): means 19.5 / 20.0 ms against 20.3 / 20.7 ms (9 names) and 21.8 / 18.8 against 18.5 / 20.7 ms (1,000 names) — inside the spread
of the base's own two rounds; the 586 sample readings of the two builds are byte-identical. The new
checks run only where they apply: `refusesWrite`/`remindsOnly` only on a reading that opens an entry (and the bare refusal only on a
guess or Unknown), `courtesyAndName` first checks for a courtesy word, `namedTied` only after a shop-money label and a denial,
`nameAndAmountOnly` only on the sense's entry label.

## 6. Planted bugs

One at a time in the scratch copy, compiled with the harness's steps, HudhudCasualNameTest + HudhudGroupGuardsTest +
HudhudFrontDoorF17Test run, the file put back (/home/claude/work/agentB/muts.sh at 7ba9bd2, muts2.sh at a5b3e28, whose runs carry
the HEAD failure of section 7 as a constant; a mutant counts as killed only by another failure).

| Result | Mutants |
|---|---|
| killed (36 of 39) | N01 refusal guard, N02 "not" before the writing word, N03 after it, N04 the forgetting exception, N05 "baad mein", N06 drop-it words, N07 English "don't write", N08 reminder, N09 bare refusal -> "ji?", N10 denial of a named man, N11 the tie (killed after "كم لي على الناس لم يدفعوا" was added; it SURVIVED the first round), N12 English doer, N13 positive giving not "not paid", N14 its lateness exception (killed after "pelanggan telat membayar" was added; SURVIVED first), N15 attendance money word, N16 money not come, N17 D44.1, N18 Latin-only little words, N19 every word bare, N20 courtesy + name, N21 its calling clause, N22 greeting by "رفیق", N23 its thanks exclusion, N24 yes words, N25 blessings, N26 thank God, N27 partiesOf's whole-word rule, N28 put-in words, N29 yes in the calling-only rule, N30 thinking aloud, N31 questionWord's talk words; T1 whole word across scripts, T2 soft words after a calling word, T4 talk-only needs a talk phrase, T5 the voice question's reading in asksNoData, T6 the "likh do" order rule |
| survived (3 of 39, each with the reason) | T3 greeting words out of CASUAL_WORDS: equivalent today — every greeting word is also in QUIET_SET, which namedIn and onlyAName leave out first, and the entry path's name words no longer carry them (d7b632f); N14b the question clause of the not-paid statement rule: the next clause (a WHO/WHICH... concept) excludes the same sentences; N32 the "why" exception: not in the three desktop classes, held by HudhudWhyTest ("Ali ne paise kyun nahi diye", jvmSharedTest), which failed in the full run before the exception was written |

## 7. Left, with the reason

- HEAD a5b3e28 fails HudhudCasualNameTest "positives": "Jan Test ne 500 diye" (a customer "Jan Test" among four other "... Test" names)
  offers all five, because d7b632f's VoiceEntry sets "jan" aside as a talk word and "test" alone is left; the test's expectation ([4]) is
  right and was left as it is. The fix is in VoiceEntry (a talk word followed by the rest of a book name is that name's word), not here.
- "Ali Raza ke khate mein 500 likh do" opens his account, not the side question (the rules' account stands against a sense of 0.96).
- Questions that draft: "kya Ali ne 500 diye", "Ali ne 500 kab diye" (a question about a payment) still open an entry; not F17 (no
  denial), a class of its own.
- "علی نے نہیں دیا" is his promised-day card (the sense's PROMISE facet at 0.67, his own, same side); "Hanif bhai" with two Hanifs is
  "ji, farmaiye" (a name alone, G15: owner's to decide); "Ali Raza 500 aur Bashir 300" drafts only the first (two entries with no side).
- Thanks + Rafiq reads differently by script (section 3, point 4): the owner's call.
