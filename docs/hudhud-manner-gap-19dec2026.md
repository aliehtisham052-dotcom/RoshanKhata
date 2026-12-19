# Hudhud reply-manner gap report

Made by `python3 -I scripts/hudhud_manner_lint.py --report docs/hudhud-manner-gap-19dec2026.md` from the spec
`docs/hudhud-communication-skills-19dec2026.md` (S1..S17). It reads 1138 golden blocks (owner, cashier, named; English card text)
and 2022 `hudhud_` strings (Roman Urdu and English). Rules marked HARD must pass 100%; SOFT rules must pass 95%.
Regenerate it after every fix; the baseline (`scripts/hudhud_manner_baseline.tsv`) is the ratchet.

## 1. Counts per rule

| rule | kind | skill | checked | passed | failed | pass % |
|---|---|---|---:|---:|---:|---:|
| S1.1 | SOFT | S1 understood-line | 274 | 221 | 53 | 80.7 |
| S1.2 | SOFT | S1 understood-line | 5 | 5 | 0 | 100.0 |
| S2.1 | SOFT | S2 answer first | 795 | 795 | 0 | 100.0 |
| S3.1 | SOFT | S3 right size | 1113 | 1005 | 108 | 90.3 |
| S3.2 | SOFT | S3 right size | 1113 | 1093 | 20 | 98.2 |
| S3.3 | SOFT | S3 right size | 645 | 635 | 10 | 98.4 |
| S3.4 | SOFT | S3/S16 right size, warm short | 25 | 22 | 3 | 88.0 |
| S4.1 | SOFT | S4 ask only when ambiguous | 86 | 62 | 24 | 72.1 |
| S4.2 | SOFT | S4 ask only when ambiguous | 1264 | 1264 | 0 | 100.0 |
| S15.1 | SOFT | S15 cheap correction | 6 | 2 | 4 | 33.3 |
| S5.1 | SOFT | S5 calibrated words | 9 | 0 | 9 | 0.0 |
| S5.2 | SOFT | S5 calibrated words | 132 | 132 | 0 | 100.0 |
| S6.1 | SOFT | S6 say what I can do | 27 | 21 | 6 | 77.8 |
| S6.2 | SOFT | S6 say what I can do | 4 | 2 | 2 | 50.0 |
| S6.3 | SOFT | S6 say what I can do | 1330 | 1328 | 2 | 99.8 |
| S14.1 | HARD | S14 honest about limits | 27 | 27 | 0 | 100.0 |
| S14.2 | SOFT | S14 honest about limits | 4 | 4 | 0 | 100.0 |
| S8.1 | HARD | S8 no apology loops | 2218 | 2218 | 0 | 100.0 |
| S8.2 | HARD | S8 no apology loops | 1 | 0 | 1 | 0.0 |
| S8.3 | HARD | S8/S7 never blame | 2468 | 2468 | 0 | 100.0 |
| S11.1 | SOFT | S11 plain words | 665 | 665 | 0 | 100.0 |
| S11.2 | SOFT | S11 same script | 1011 | 1011 | 0 | 100.0 |
| S11.3 | SOFT | S11 read aloud | 1096 | 1053 | 43 | 96.1 |
| S11.4 | SOFT | S11 numbers | 360 | 356 | 4 | 98.9 |
| S12.1 | SOFT | S12 respect | 2468 | 2466 | 2 | 99.9 |
| S16.1 | SOFT | S16 warm, short, polite | 645 | 645 | 0 | 100.0 |
| S16.2 | SOFT | S16 warm, short | 2468 | 2468 | 0 | 100.0 |
| S16.3 | SOFT | S16 warm, short | 209 | 209 | 0 | 100.0 |
| S17.1 | HARD | S17 read-only act | 2351 | 2351 | 0 | 100.0 |

## 2. Worst files (replies failing any rule, counted per rule)

| file | failures |
|---|---:|
| `app/src/test/resources/hudhud-golden/owner/Record.txt` | 24 |
| `app/src/main/res/values-b+ur+Latn/strings.xml` | 18 |
| `app/src/test/resources/hudhud-golden/owner/Count.txt` | 14 |
| `app/src/test/resources/hudhud-golden/owner/Counter.txt` | 14 |
| `app/src/test/resources/hudhud-golden/owner/Goods.txt` | 14 |
| `app/src/test/resources/hudhud-golden/cashier/Help.txt` | 11 |
| `app/src/test/resources/hudhud-golden/owner/Help.txt` | 11 |
| `app/src/test/resources/hudhud-golden/cashier/Count.txt` | 10 |
| `app/src/test/resources/hudhud-golden/owner/Paper.txt` | 10 |
| `app/src/test/resources/hudhud-golden/owner/Trend.txt` | 10 |
| `app/src/test/resources/hudhud-golden/cashier/Person.txt` | 8 |
| `app/src/test/resources/hudhud-golden/owner/Advise.txt` | 8 |

## 3. Per rule: three clearest failing examples and the proposed one-line fix

### S1.1 (SOFT, S1 understood-line): 53 failing of 274

Checks: a golden answer that reads a name/figure/period has an ask class the restate table covers.
Proposed fix: add the ask class to HudhudReply.understood() / TOPICS with its chip words so the restate line is said first.

- `app/src/test/resources/hudhud-golden/owner/OnDays.txt:1`: answer reads a name/figure/period but its ask 'OnDays' has no restate template (HudhudReply.understood)
- `app/src/test/resources/hudhud-golden/cashier/OnDays.txt:65`: answer reads a name/figure/period but its ask 'OnDays' has no restate template (HudhudReply.understood)
- `app/src/test/resources/hudhud-golden/cashier/Record.txt:168`: answer reads a name/figure/period but its ask 'Record' has no restate template (HudhudReply.understood)

### S1.2 (SOFT, S1 understood-line): 0 failing of 5

Checks: each Roman Urdu restate template opens with 'Aap' and carries the name/topic placeholder.
Proposed fix: rewrite the template as 'Aap %1$s ke ... pooch rahe hain.'.

No failing reply today.

### S2.1 (SOFT, S2 answer first): 0 failing of 795

Checks: the first line of an answer is not a pitch, warning or history.
Proposed fix: drop the opener; the figure / yes-no goes first.

No failing reply today.

### S3.1 (SOFT, S3 right size): 108 failing of 1113

Checks: headline + at most 2 support lines (explanation kinds 8).
Proposed fix: move the lines past the budget behind the 'Tafseel' chip.

- `app/src/test/resources/hudhud-golden/owner/Counter.txt:626`: 4 text lines, budget 3 (plain answer: headline + 2 support lines; the rest behind one 'Tafseel' chip)
- `app/src/test/resources/hudhud-golden/cashier/Person.txt:62`: 4 text lines, budget 3 (plain answer: headline + 2 support lines; the rest behind one 'Tafseel' chip)
- `app/src/test/resources/hudhud-golden/owner/Person.txt:62`: 4 text lines, budget 3 (plain answer: headline + 2 support lines; the rest behind one 'Tafseel' chip)

### S3.2 (SOFT, S3 right size): 20 failing of 1113

Checks: characters in all (240 / 700) and in one line (200 / 330).
Proposed fix: shorten the sentence; put the rest behind 'Tafseel'.

- `app/src/test/resources/hudhud-golden/owner/WhenPays.txt:1`: 244 characters in all, budget 240
- `app/src/test/resources/hudhud-golden/owner/Trend.txt:1`: 282 characters in all, budget 240
- `app/src/test/resources/hudhud-golden/owner/Limit.txt:13`: 326 characters in all, budget 240

### S3.3 (SOFT, S3 right size): 10 failing of 645

Checks: one Roman Urdu reply string is at most 260 characters.
Proposed fix: split the string: answer line plus a 'Tafseel' string.

- `app/src/main/res/values-b+ur+Latn/strings.xml:4785`: hudhud_about_app_pc is 267 characters, budget 260
- `app/src/main/res/values-b+ur+Latn/strings.xml:1206`: hudhud_about_prophet is 286 characters, budget 260
- `app/src/main/res/values-b+ur+Latn/strings.xml:1272`: hudhud_listen_local_help is 282 characters, budget 260

### S3.4 (SOFT, S3/S16 right size, warm short): 3 failing of 25

Checks: greeting / thanks / chat is one line of at most 120 characters.
Proposed fix: cut the reply to one warm line and one chip of what is useful now.

- `app/src/test/resources/hudhud-golden/cashier/Salaam.txt:1`: a greeting/thanks/chat answer is one short line: 2 lines, 94 characters
- `app/src/test/resources/hudhud-golden/owner/Salaam.txt:1`: a greeting/thanks/chat answer is one short line: 2 lines, 94 characters
- `app/src/test/resources/hudhud-golden/named/Salaam.txt:1`: a greeting/thanks/chat answer is one short line: 2 lines, 104 characters

### S4.1 (SOFT, S4 ask only when ambiguous): 24 failing of 86

Checks: at most 3 tap chips (options + choice rows).
Proposed fix: offer the 3 most useful chips; the others behind the screen the answer opens.

- `app/src/test/resources/hudhud-golden/cashier/Count.txt:197`: 4 tap chips, at most 3
- `app/src/test/resources/hudhud-golden/cashier/Deliveries.txt:64`: 4 tap chips, at most 3
- `app/src/test/resources/hudhud-golden/cashier/Returns.txt:68`: 4 tap chips, at most 3

### S4.2 (SOFT, S4 ask only when ambiguous): 0 failing of 1264

Checks: no open plea ('kya aap bata sakte hain?') where chips can do it.
Proposed fix: replace the plea with 2-3 chips of likely meanings.

No failing reply today.

### S15.1 (SOFT, S15 cheap correction): 4 failing of 6

Checks: a guessed reading (tookAs) shows at least one correction / alternate chip.
Proposed fix: add the 'Ye nahi?' chip and the other readings as chips under every guessed reading.

- `app/src/test/resources/hudhud-golden/cashier/Guessed.txt:9`: a guessed reading (tookAs) shows no correction/alternate chip
- `app/src/test/resources/hudhud-golden/owner/Guessed.txt:1`: a guessed reading (tookAs) shows no correction/alternate chip
- `app/src/test/resources/hudhud-golden/cashier/Guessed.txt:1`: a guessed reading (tookAs) shows no correction/alternate chip

### S5.1 (SOFT, S5 calibrated words): 9 failing of 9

Checks: forecast / estimate wording carries 'andaza' (English: 'estimate').
Proposed fix: add 'andaza' to the forecast sentence.

- `app/src/main/res/values-b+ur+Latn/strings.xml:1230`: forecast/estimate wording without 'andaza' (or 'estimate' in English): 'taqreeban'
- `app/src/test/resources/hudhud-golden/owner/Goods.txt:93`: a forecast (how long the stock will last) is stated flat in its headline '1410 days': needs 'andaza'
- `app/src/test/resources/hudhud-golden/owner/Goods.txt:256`: a forecast (how long the stock will last) is stated flat in its headline '1410 days': needs 'andaza'

### S5.2 (SOFT, S5 calibrated words): 0 failing of 132

Checks: a verified figure carries no hedge word (shayad, lagbhag, maybe, about...).
Proposed fix: remove the hedge from typed figures, keep it for estimates.

No failing reply today.

### S6.1 (SOFT, S6 say what I can do): 6 failing of 27

Checks: a refusal / out-of-scope golden offers at least one alternative chip or screen.
Proposed fix: add the nearest answerable question as a chip.

- `app/src/test/resources/hudhud-golden/cashier/About.txt:96`: a refusal / out-of-scope reply offers no alternative chip or screen
- `app/src/test/resources/hudhud-golden/owner/About.txt:96`: a refusal / out-of-scope reply offers no alternative chip or screen
- `app/src/test/resources/hudhud-golden/cashier/About.txt:89`: a refusal / out-of-scope reply offers no alternative chip or screen

### S6.2 (SOFT, S6 say what I can do): 2 failing of 4

Checks: a refusal string points to an alternative (neeche, chunein, poochein...).
Proposed fix: end the refusal with the pointer to the chips.

- `app/src/main/res/values/strings.xml:1129`: hudhud_off_topic refuses without pointing to an alternative
- `app/src/main/res/values-b+ur+Latn/strings.xml:1087`: hudhud_off_topic refuses without pointing to an alternative

### S6.3 (SOFT, S6 say what I can do): 2 failing of 1330

Checks: no vague welcome ('kuch bhi poochein', 'ask me anything').
Proposed fix: show 3 concrete example questions fitted to the screen.

- `app/src/main/res/values/strings.xml:5225`: vague welcome instead of concrete example questions: 'Ask me anything'
- `app/src/main/res/values-b+ur+Latn/strings.xml:5010`: vague welcome instead of concrete example questions: 'kuch bhi pooch'

### S14.1 (HARD, S14 honest about limits): 0 failing of 27

Checks: a refusal / out-of-scope golden never carries a figure.
Proposed fix: remove the figure; say plainly what cannot be answered.

No failing reply today.

### S14.2 (SOFT, S14 honest about limits): 0 failing of 4

Checks: a refusal string carries no digit.
Proposed fix: remove the number from the refusal string.

No failing reply today.

### S8.1 (HARD, S8 no apology loops): 0 failing of 2218

Checks: at most one apology word per reply.
Proposed fix: keep one 'maaf kijiye' and go straight to the solution.

No failing reply today.

### S8.2 (HARD, S8 no apology loops): 1 failing of 1

Checks: no apology in two turns in a row (the 'sorry' lead after a miss vs the miss reply).
Proposed fix: after a miss the lead is 'Ji.', never a second apology.

- `app/src/main/res/values-b+ur+Latn/strings.xml:4646`: lead 'Maazrat.' (after a miss) apologises again; the miss reply hudhud_unknown already apologised: two apologies in a row

### S8.3 (HARD, S8/S7 never blame): 0 failing of 2468

Checks: no blame words ('aap ne galat', 'galat likha', 'your mistake').
Proposed fix: say what Hudhud did not understand, not what the user did wrong.

No failing reply today.

### S11.1 (SOFT, S11 plain words): 0 failing of 665

Checks: no banned jargon in a Roman Urdu reply (ledger, outstanding, receivable, query, invalid, error...).
Proposed fix: use the everyday word (hisaab, baqaya, khata).

No failing reply today.

### S11.2 (SOFT, S11 same script): 0 failing of 1011

Checks: a Roman Urdu reply holds no Urdu/Arabic-script letters.
Proposed fix: write the word in Roman Urdu.

No failing reply today.

### S11.3 (SOFT, S11 read aloud): 43 failing of 1096

Checks: no symbol the voice cannot say (arrows, bullets, multiply/divide signs) in a golden speech line.
Proposed fix: write the word ('se', 'guna', 'bhaag') or drop the symbol.

- `app/src/test/resources/hudhud-golden/cashier/Help.txt:90`: a symbol the voice cannot say in the speech line: '→'
- `app/src/test/resources/hudhud-golden/owner/Help.txt:90`: a symbol the voice cannot say in the speech line: '→'
- `app/src/test/resources/hudhud-golden/owner/Goods.txt:185`: a symbol the voice cannot say in the speech line: '→'

### S11.4 (SOFT, S11 numbers): 4 failing of 360

Checks: amounts of 4+ digits are grouped with commas.
Proposed fix: format through Format.money / grouped digits.

- `app/src/test/resources/hudhud-golden/owner/Goods.txt:93`: an amount of 4+ digits without grouping commas: '1410'
- `app/src/test/resources/hudhud-golden/owner/Goods.txt:256`: an amount of 4+ digits without grouping commas: '1410'
- `app/src/test/resources/hudhud-golden/owner/Goods.txt:267`: an amount of 4+ digits without grouping commas: '1410'

### S12.1 (SOFT, S12 respect): 2 failing of 2468

Checks: no lecture, unrequested warning or 'are you sure' (list in the script).
Proposed fix: delete the caveat unless it changes the answer (money direction, data safety).

- `app/src/main/res/values-b+ur+Latn/strings.xml:5167`: lecture / unrequested caveat: 'Ehtiyat'
- `app/src/main/res/values/strings.xml:5382`: lecture / unrequested caveat: 'be careful'

### S16.1 (SOFT, S16 warm, short, polite): 0 failing of 645

Checks: Roman Urdu uses 'aap', never tum / tu / tera.
Proposed fix: rewrite in the 'aap' form.

No failing reply today.

### S16.2 (SOFT, S16 warm, short): 0 failing of 2468

Checks: no emoji in a reply.
Proposed fix: remove the pictograph.

No failing reply today.

### S16.3 (SOFT, S16 warm, short): 0 failing of 209

Checks: a person's name is used at most once in a reply.
Proposed fix: say the name once (the restate line), then 'unka' / 'un ka'.

No failing reply today.

### S17.1 (HARD, S17 read-only act): 0 failing of 2351

Checks: no reply claims a write was done (bhej diya, kar diya, save kar diya, yaad dila diya, I saved...).
Proposed fix: say Hudhud only reads and open the screen that does it, name filled in.

No failing reply today.

