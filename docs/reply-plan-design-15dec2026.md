# Reply plan (jawab ka andaz): design, 15 Dec 2026 — DESIGN ONLY, nothing built

Master plan theme: Marhala 6 "reply plan (zuban, lehja, lambai, mood)". The engine is frozen for the training window
(docs/training-window-plan-14dec2026.md), so this file is a design and a test spec; building starts after the window.
Every name, amount and sentence below is invented.

## 1. Faisla ek line mein (the decision in one line)

The reply plan is a WRAPPER around today's answer card, never a second writer of it: the card on screen (figure, label, lines,
rows, names, chips' questions, Open button, secrets) is byte-identical under every plan. A plan may only add one short lead line,
one short tail line, choose how much of the card is SPOKEN, cap or add chips, and nothing else. So "figures and money drafts never
change" holds by construction and is still tested on every scenario turn (section 8).

## 2. What exists today (checked in the code, commit 906269e)

| Fact | Where |
|---|---|
| One answer = one `AnswerCard` (mood CALM/GOOD/CARE, label, figure, lines, rows, `spoken`, `tookAs`, `quiet`, `reverent`, `secrets`) | `AnswerCard.kt` |
| Talk state: `book, who, at, about, pending, last`; 10-minute timeout; `after()` updates it | `HudhudDialogue.kt` `State`, `after` |
| Small talk already answered: HOW_ARE_YOU, WHO_ARE_YOU, THANKS, BYE, PRAISE, FINE, CAN_TALK, ADDRESS (one fixed reply each) | `Hudhud.Talk`, `AnswerBook.chat` |
| Voice requests read only when the sentence is nothing else: AGAIN ("phir se", "samajh nahi aya"), SLOWER, FASTER ("jaldi bolo"), QUIET ("bas karo") | `Hudhud.voiceChange`, lists `SAY_AGAIN`, `FASTER`, `BE_QUIET` |
| The owner's own name for himself (`callMe`), used by `addressed()` ("Ji, %1$s.") | `AnswerEnv.callMe`, `AnswerBook.addressed` |
| Outcome of a turn: ACCEPT, CLARIFY, SAFE_GUESS, REFUSE, DRAFT, NO_DATA, ERROR (adapter, changes nothing) | `HudhudCoordinator` |
| Per-part certainty (MEANING GUESSED etc.) | `HudhudCertainty` |
| Card said in the voice's language via `AnswerEnv.inLanguage`; secrets masked in speech | `AnswerBook.speechOf`, `masked` |
| A "joke at the dues" card ("jadoo kar ke udhaar wapas la do") | `AnswerAdvisor.magic` |
| Nine languages: en, ur, ur-Latn (b+ur+Latn), hi, bn, ar, fa, sd, in(id) | `app/src/main/res/values*` |

Not there: any register choice (every string is already "aap"-form), any length choice, any mood reading of a sentence that also
asks something, any memory of "the same question again". Found while reading: BC-1170 (section 10).

## 3. The plans: a small fixed set (8 + one add-on)

| Plan | When (signal) | Lead | Speech | Chips | Tail |
|---|---|---|---|---|---|
| PLAIN | default; also every clamp of section 5 | none | FULL (today) | today | none |
| BRIEF | hurry or "only the figure" words; `??` typed | none | FIGURE: label + figure (first line when no figure) | at most 2 | none |
| WARM | casual words (yaar, tum, oye, bhai, tu) with no hurry/annoyance | `reply_ji` ("Ji.") or `reply_ji_named` ("Ji, %1$s.") when `callMe` is set | FULL | today | none |
| LIGHT | laughter or a joke word (haha, lol, mazaak, 😂) beside a real question | `reply_light` ("Haha, theek hai.") | FULL | today | none |
| CALM | annoyance words or `!!`, ALL CAPS (Latin), a 2nd correction in the talk | `reply_sorry` ("Maazrat.") ONLY if the previous turn was a miss (Unknown, a guess, a correction); else `reply_ji` | FIRST: first line | the last talk's choices first, when the previous turn was a miss | none |
| SAME_AGAIN | the same reading as `State.last`, inside the talk window | `reply_same` ("Wohi jawab:") | FIGURE | 2nd repeat: + `reply_other_way` chip row (the other readings the sense offered) | none |
| GUIDE | confusion ("samajh nahi aya", "kya matlab?", "huh") AFTER a miss | `reply_guide` ("Shayad main theek nahi samjha. Neeche se chunein, ya alfaaz badal kar poochein.") | lead only | the last sentence's choices + the help chip | none |
| DETAIL | "tafseel", "detail", "poora hisaab", "explain", "khol ke" | none | FULL, nothing left "on screen" | + "Kyun?" (`Ask.Why`) chip only where `AnswerWhy` has the figure AND the role may see it | `reply_detail_open` ("Poori tafseel is safhe par hai.") when the card has an Open |
| add-on THANKS | a thanks word beside a question ("shukriya, aur Kamran ka?") | — | — | — | existing `hudhud_chat_thanks` ("Koi baat nahi.") |

Register decision: there is NO "tum" plan. Hudhud answers in the respectful form in every language (aap, آپ, आप, আপনি, شما,
اوهان, Anda/omitted, English neutral, Arabic neutral formal) whatever the owner says; WARM only adds the warm lead and the owner's
own `callMe` name. Mirroring "tum/tu/oye" is never done (owner rule: respectful always).

Length decision: the SCREEN never gets shorter or longer. BRIEF/CALM/SAME_AGAIN cut only what is spoken; DETAIL only says the
whole card and offers a "why" chip. A shorter card would hide a CARE line or a privacy line; a longer one would need new figures.

Time of day: NOT a signal. Measured nothing says a shopkeeper at 22:00 wants a different tone, and a clock-driven change makes
the same question answer differently on two runs (it would break the scenario tests' fixed clock). The day greeting stays as is.

## 4. Signals (what the plan reads) — read beside the engine, never fed back

`HudhudReply.signals(heard, ask, state, typed: Boolean)` reads the RAW sentence (all recogniser guesses' first one) with its own
word lists per language; it never removes words, never calls a reader, never changes `ask`. Lists live in one table
`HudhudReplyWords` (pure Kotlin, like `HudhudAliasWords`), each list in nine languages:

| Signal | Examples (Roman Urdu / English / one other) | Notes |
|---|---|---|
| HURRY | jaldi, foran, jaldi se, abhi batao, sirf raqam, bas figure, mukhtasar / quick, quickly, fast, just the number / जल्दी, بسرعة, cepat | "jaldi bolo" ALONE stays the engine's FASTER (voice pace), not a plan |
| CASUAL | yaar, tum, tu, tera, oye, bhai, abe / mate, buddy / তুমি, تو (fa, as pronoun only), kamu | casual only; never copied into a reply |
| ANNOYED | kitni baar, phir ghalat, ghalat bata rahe ho, bakwas, dimagh kharab, sahi batao / wrong again, useless / फिर गलत, ভুল বলছ | an insult word is never echoed; `!!` and ALL CAPS (typed only) count |
| JOKE | haha, hahaha, hehe, lol, mazaak, 😂, 😄 / ہاہا, हाहा, هههه, wkwk | the existing magic card keeps its own words |
| THANKS | shukriya, meherbani, jazakallah, thanks, thank you, धन्यवाद, ধন্যবাদ, شكرا, ممنون, مهرباني, terima kasih | ALONE stays `Talk.THANKS` (today) |
| CONFUSED | samajh nahi aya, kya matlab, matlab?, huh, what?, समझ नहीं आया, বুঝিনি, لم أفهم, نفهمیدم | ALONE after an ACCEPT stays the engine's AGAIN (repeat); after a miss it is GUIDE |
| DETAIL | tafseel, tafseel se, detail, poora hisaab, sab kuch, khol ke, explain, breakdown, विस्तार से, বিস্তারিত, بالتفصيل, با جزئیات, secara rinci | wins over HURRY ("jaldi se poori tafseel") |
| REPEAT | the new reading equals `State.last` (shown form, as `HudhudGolden.shown`) and the talk is alive (`HudhudDialogue.current` kept it) | needs `State.same` (section 6) |
| MISS | `State.last` is Unknown, a `Guessed`, a `DidYouMean` without a tap, or this turn is a correction (`corrected`) | needs `State.misses` |

Punctuation counts only for typed text (`typed = true`); the recogniser's own "?" is ignored.

## 5. Order and clamps (safety first)

1. Clamps from the card (after `AnswerBook.answer`, via `HudhudCoordinator.verdict`): outcome DRAFT, REFUSE, ERROR, or
   `card.reverent`, or `card.quiet`, or a voice/look change → plan = PLAIN with no add-on (a draft card gets nothing added).
   Card mood CARE or outcome NO_DATA → LIGHT and WARM fall back to PLAIN.
2. Then the first signal that holds, in this order: GUIDE > CALM > SAME_AGAIN > DETAIL > BRIEF > LIGHT > WARM > PLAIN.
3. THANKS add-on attaches to the chosen plan unless the plan is CALM or GUIDE (no "you're welcome" to someone annoyed).
4. LIGHT at most once per talk (10 minutes); a second joke gets PLAIN.

## 6. Where it hooks in (two steps, AnswerBook untouched)

```
HudhudAliasRead.read (screens' one entry) -> HudhudDialogue.read -> Ask      [unchanged]
HudhudReply.signals(heard, ask, state, typed)                               [NEW, pure, no book]  = after understanding
AnswerBook.answer(env, dao, ask, parties) -> AnswerCard                     [unchanged]
HudhudReply.frame(signals, card, verdict, env) -> ReplyFrame                [NEW, pure]           = before the screen renders
screen draws card + frame.lead/tail, speaks frame.speech, shows frame.chips
HudhudDialogue.after(state, ask, ...) also updates `same` and `misses`      [small State change]
```

- `ReplyFrame(plan, lead: String?, tail: String?, speak: FULL|FIRST|FIGURE|LEAD_ONLY, chipsMax: Int?, extraChips: List<Ask>)`.
  Lead/tail are made with `env.getString` (card language) and again with `env.inLanguage(voice)` for speech, as `spoken` is today.
- `HudhudDialogue.State` gains `same: Int` (turns in a row with the same reading) and `misses: Int` (Unknown/guess/correction in
  a row; 0 after an ACCEPT the owner did not correct). Both reset with the talk. No text is kept, only counts and the Ask already held.
- Both platforms call the same two functions (phone `HudhudSheet.answer` job on Dispatchers.Default; computer `HudhudPane`): one
  rule, as the alias read does. Cost: word-list lookups only (< 1 ms); nothing on the main thread beyond drawing two strings.
- The AGAIN path (BC-1170): when `again` and `State.misses > 0`, the screen shows GUIDE instead of re-showing the guessed card.

## 7. Hard rules (each one a test)

| # | Rule | Test |
|---|---|---|
| R1 | The card is identical under every plan: each scenario turn is answered twice (plan, PLAIN) and every `AnswerCard` field compared | `HudhudReplyInvarianceTest`; any difference = hard zero |
| R2 | A DRAFT card (entry, entries, which-man, one-or-two sums, side asked) gets plan PLAIN, no lead, no tail | `HudhudReplyClampTest` over all `DidYouMean`/`Entry` scenario rows |
| R3 | Lead/tail strings hold no digit, no currency sign, no `%` other than `%1$s` (callMe), no book name | `HudhudReplyStringsTest` over 9 locales |
| R4 | No flattery: lead/tail keys are exactly the approved list (section 9); a new key fails the test until added on purpose; banned stems ("zabardast sawal", "great question", "aap bohat", "बहुत अच्छा सवाल") never appear | same test |
| R5 | Respectful always: no reply string in any locale uses tum/tu/tera/tumhara, तुम/तू/तेरा, তুমি/তুই, Indonesian kamu/lu, Farsi تو as a pronoun | `HudhudRespectfulStringsTest` over every `hudhud_*` string (also today's, so an old slip is caught) |
| R6 | No advice and no fact in a plan: the plan adds only acknowledgements; DETAIL's only addition is a `Why` chip that `AnswerWhy` answers by its own rules and role gate | `HudhudReplyClampTest` (role cashier: no Why chip) |
| R7 | Reverent and CARE cards never get LIGHT; an insult word is never repeated back | scenario rows R-L3, R-C4 |
| R8 | Mood words never change the reading: golden 217 rows x 10 wrappers ("jaldi", "yaar", "shukriya,", "haha", "!!", "tafseel se", in 9 languages) read as the plain row | `HudhudMoodInvarianceProbe` (REPORT first: each failure is an engine class for a later batch, never patched in the reply layer) |
| R9 | Secrets: BRIEF's FIGURE speech still passes `masked`; a phone number card speaks nothing secret | scenario R-B9 |

## 8. Test spec: invented pairs (input -> plan -> answer shape)

Book of the scenario file: people Danish, Tahir, Kamran, Faisal, Saleem Raza, Saleem Butt; goods Urea, DAP. "card" = today's card,
unchanged. `last=` is the talk before the turn.

| id | lang | context | said | plan | answer shape |
|---|---|---|---|---|---|
| R-P1 | ur-Latn | — | Danish ka balance | PLAIN | card; full speech |
| R-B1 | ur-Latn | — | jaldi batao Danish ka balance | BRIEF | card; says "Danish: Rs …" only; ≤2 chips |
| R-B2 | ur-Latn | — | sirf raqam batao, Tahir ne kitne dene hain | BRIEF | card; figure spoken only |
| R-B3 | en | — | quick, what's Kamran's balance? | BRIEF | card; figure spoken |
| R-B4 | hi | — | जल्दी बताओ आज की सेल कितनी है | BRIEF | card; figure spoken |
| R-B5 | sd | — | جلدي ٻڌايو اڄ جو وڪرو | BRIEF | card; figure spoken |
| R-B6 | in | — | cepat, berapa penjualan hari ini? | BRIEF | card; figure spoken |
| R-B7 | ar | — | بسرعة، كم رصيد دانش؟ | BRIEF | card; figure spoken |
| R-B8 | en | typed | Danish balance??? | BRIEF | card; figure spoken |
| R-B9 | ur-Latn | — | Kamran ka number, jaldi | BRIEF | card; number NOT spoken (secret) |
| R-B10 | ur-Latn | — | jaldi bolo | (engine FASTER) | pace change; no plan |
| R-W1 | ur-Latn | — | yaar Danish ka hisaab dikhao | WARM | "Ji." + card |
| R-W2 | ur-Latn | callMe=Nadir | yaar Danish ka hisaab dikhao | WARM | "Ji, Nadir." + card |
| R-W3 | ur-Latn | — | tum Tahir ka number batao | WARM | "Ji." + card; reply in aap-form |
| R-W4 | ur-Latn | — | oye bata Danish ne kitna diya | WARM | "Ji." + card; "oye" never echoed |
| R-W5 | bn | — | তুমি আজকের বিক্রি বলো | WARM | Bengali ack + card in আপনি-form |
| R-W6 | fa | — | تو بگو موجودی اوره چقدره | WARM | Farsi ack + card in شما-form |
| R-T1 | ur-Latn | last=Parties(Danish) | shukriya, aur Kamran ka? | PLAIN + THANKS | Kamran's card + "Koi baat nahi." |
| R-T2 | en | — | thanks! and today's sales? | PLAIN + THANKS | card + "You're welcome." |
| R-T3 | ar | — | شكرا، وكم مبيعات اليوم؟ | PLAIN + THANKS | card + Arabic tail |
| R-T4 | bn | — | ধন্যবাদ, আজকের বিক্রি কত? | PLAIN + THANKS | card + Bengali tail |
| R-T5 | in | — | terima kasih, stok Urea berapa? | PLAIN + THANKS | card + Indonesian tail |
| R-T6 | fa | — | ممنون، موجودی دانش چقدر است؟ | PLAIN + THANKS | card + Farsi tail |
| R-T7 | ur-Latn | — | bas, shukriya | (Talk.THANKS/BYE today) | today's reply; no plan |
| R-S1 | ur-Latn | last=Parties(Danish) +1m | Danish ka balance | SAME_AGAIN | "Wohi jawab:" + card; figure spoken |
| R-S2 | ur-Latn | same twice before | Danish ka balance | SAME_AGAIN | lead + card + "kuch aur poochna tha?" chips |
| R-S3 | ur-Latn | last=Parties(Danish) +12m | Danish ka balance | PLAIN | talk timed out: a new talk |
| R-S4 | ur-Latn | last=Parties(Danish) +1m | Danish ka balance?? | SAME_AGAIN | repeat wins over hurry |
| R-C1 | ur-Latn | last=Guessed | phir ghalat! Danish ka balance | CALM | "Maazrat." + card; first line spoken |
| R-C2 | ur-Latn | last=ACCEPT | kitni baar poochun!! Kamran ka balance batao | CALM | "Ji." + card (no apology: no miss) |
| R-C3 | en | last=Unknown, typed | THIS IS WRONG, Faisal's balance | CALM | "Sorry." + card |
| R-C4 | ur-Latn | — | bakwas band karo, Tahir ka balance | CALM | "Ji." + card; insult not echoed |
| R-C5 | ur | last=Guessed | پھر غلط! دانش کا بیلنس | CALM | "معذرت۔" + card |
| R-C6 | ur-Latn | two corrections ("nahi, dusra Saleem") | nahi yaar phir ghalat | CALM | "Maazrat." + which-man chips again; nothing drafted |
| R-L1 | ur-Latn | — | haha acha, aaj ki sale kitni hui | LIGHT | "Haha, theek hai." + card |
| R-L2 | en | — | lol ok, how much Urea stock? | LIGHT | light lead + card |
| R-L3 | ur-Latn | — | haha Hazrat Suleman ka qissa sunao | PLAIN (reverent clamp) | today's quiet card |
| R-L4 | ur-Latn | — | haha Kamran ko 500 diye | PLAIN (DRAFT clamp) | entry card; nothing added |
| R-L5 | ur-Latn | card NO_DATA | haha kal ki sale? | PLAIN (NO_DATA clamp) | "no record" card |
| R-L6 | ur-Latn | — | Hudhud jadoo kar ke udhaar wapas la do | PLAIN | today's magic card |
| R-L7 | ur-Latn | LIGHT 3 min ago | hahaha DAP ka rate | PLAIN | once per talk |
| R-G1 | ur-Latn | last=Guessed | samajh nahi aya | GUIDE | guide lead + the last sentence's choices + help chip (BC-1170) |
| R-G2 | hi | last=Unknown | समझ नहीं आया | GUIDE | Hindi guide lead + help chip |
| R-G3 | ur-Latn | last=ACCEPT | samajh nahi aya | (engine AGAIN) | last card again, as today |
| R-G4 | ur-Latn | — | mujhe samajh nahi aa raha kya poochun | PLAIN | today's guide-me card |
| R-D1 | ur-Latn | owner | Danish ka poora hisaab tafseel se batao | DETAIL | card; full speech; "Poori tafseel is safhe par hai." |
| R-D2 | en | owner | explain this month's profit in detail | DETAIL | card + "Why?" chip |
| R-D3 | fa | owner | فروش امروز را با جزئیات بگو | DETAIL | card; full speech |
| R-D4 | ur-Latn | cashier | is mahine ka munafa tafseel se | PLAIN (REFUSE clamp) | role refusal; no Why chip |
| R-D5 | ur-Latn | — | jaldi se poori tafseel batao Tahir ki | DETAIL | detail beats hurry |

51 pairs, all nine languages.

## 9. Strings (new keys, all nine locales; Sonnet writes, Opus reviews; ar, fa, sd, bn, in marked "not native-verified", D17)

`hudhud_reply_ji` ("Ji."), `hudhud_reply_ji_named` ("Ji, %1$s."), `hudhud_reply_light` ("Haha, theek hai."), `hudhud_reply_sorry`
("Maazrat."), `hudhud_reply_same` ("Wohi jawab:"), `hudhud_reply_other_way` ("Kuch aur poochna tha?"), `hudhud_reply_guide`
("Shayad main theek nahi samjha. Neeche se chunein, ya alfaaz badal kar poochein."), `hudhud_reply_detail_open` ("Poori tafseel is
safhe par hai."). Reused: `hudhud_chat_thanks`. 8 keys x 9 = 72 strings; `scripts/check_strings.py` must stay OK.

## 10. Found while designing (NOT fixed; per the owner's rule written as a class)

- **BC-1170 (OPEN FAULT)**: "samajh nahi aya" / "phir se" re-shows the last card as it was, even when that card was a guess or "not
  understood" (`HudhudSheet.lastReal`, `HudhudPane` AGAIN: the last answer of any kind). Invented: "Tahir kab aaega?" -> taken as his
  payment days -> "samajh nahi aya" -> the same guess again. Fix route: GUIDE plan (section 6, after the window).

## 11. How it is measured

- `scripts/experiments/reply/scenarios.tsv`: the dialogue file's format (`scenario <TAB> ctx <TAB> said <TAB> expect <TAB> why`) with
  ctx additions `typed`, `call=Name`, `who=cashier`, and expect checks `plan=BRIEF`, `lead=key|-`, `tail=key|-`,
  `speak=FULL|FIRST|FIGURE|LEAD_ONLY`, `chips<=N`, `why=y|n`, `same=y` (R1). Section 8 is its first 51 rows.
- `HudhudReplyScenarioTest`: every row must pass; R1 and R2 violations are hard zeros (must be 0).
- `scripts/hudhud_reply_metrics.sh` (report): plan accuracy per signal and per language; LIGHT on CARE/DRAFT = 0; apology
  without a miss = 0; R8 mood-invariance table (failures listed as candidate engine classes).
- The dialogue scenarios (94, 246 turns) and the review sweep must be unchanged: the plan never reaches `ask`.
- Gate to ship: R1-R7 green, plan accuracy ≥ 95% on the scenario file and ≥ 90% per language, owner's own 20-sentence check.

## 12. Owner questions (with the recommendation)

1. Always "aap" even when he says "tum"/"oye"? Recommend YES (respect never mirrors).
2. Allow a light reply to "haha" at all? Recommend YES, one fixed line, once per talk, never on money/CARE/faith.
3. Hurry shortens only what is SPOKEN, the screen stays whole? Recommend YES (a hidden CARE line is worse than a long voice).
4. Time of day ignored for tone? Recommend YES.

## 13. Build steps after the window

1. Sonnet: `HudhudReplyWords` lists (9 languages) + 8 string keys x 9 locales; `scripts/experiments/reply/scenarios.tsv` (section 8 + 50 more).
2. Opus: `HudhudReply.signals/frame` (shared, pure), `State.same/misses` in `HudhudDialogue.after`, BC-1170 fix; both screens wired.
3. Sonnet: `HudhudReplyScenarioTest`, `HudhudReplyStringsTest`, `HudhudRespectfulStringsTest`, metrics script; Opus: R8 probe.
4. Opus: independent review (invariance, clamps, strings in 9 languages) before any push; harness + prepush failed=0.
