# Hudhud reply-manner gap report

Made by `python3 -I scripts/hudhud_manner_lint.py --report docs/hudhud-manner-gap-19dec2026.md` from the spec
`docs/hudhud-communication-skills-19dec2026.md` (S1..S17). It reads 1138 golden blocks (owner, cashier, named; English card text)
and 2044 `hudhud_` strings (Roman Urdu and English). Rules marked HARD must pass 100%; SOFT rules must pass 95%.
Regenerate it after every fix; the baseline (`scripts/hudhud_manner_baseline.tsv`) is the ratchet.

## 1. Counts per rule

| rule | kind | skill | checked | passed | failed | pass % |
|---|---|---|---:|---:|---:|---:|
| S1.1 | SOFT | S1 understood-line | 275 | 273 | 2 | 99.3 |
| S1.2 | SOFT | S1 understood-line | 5 | 5 | 0 | 100.0 |
| S2.1 | SOFT | S2 answer first | 795 | 795 | 0 | 100.0 |
| S3.1 | SOFT | S3 right size | 1113 | 1005 | 108 | 90.3 |
| S3.2 | SOFT | S3 right size | 1113 | 1094 | 19 | 98.3 |
| S3.3 | SOFT | S3 right size | 656 | 646 | 10 | 98.5 |
| S3.4 | SOFT | S3/S16 right size, warm short | 25 | 25 | 0 | 100.0 |
| S4.1 | SOFT | S4 ask only when ambiguous | 90 | 90 | 0 | 100.0 |
| S4.2 | SOFT | S4 ask only when ambiguous | 1284 | 1284 | 0 | 100.0 |
| S15.1 | SOFT | S15 cheap correction | 6 | 6 | 0 | 100.0 |
| S5.1 | SOFT | S5 calibrated words | 8 | 8 | 0 | 100.0 |
| S5.2 | SOFT | S5 calibrated words | 132 | 132 | 0 | 100.0 |
| S6.1 | SOFT | S6 say what I can do | 27 | 21 | 6 | 77.8 |
| S6.2 | SOFT | S6 say what I can do | 4 | 4 | 0 | 100.0 |
| S6.3 | SOFT | S6 say what I can do | 1352 | 1352 | 0 | 100.0 |
| S14.1 | HARD | S14 honest about limits | 27 | 27 | 0 | 100.0 |
| S14.2 | SOFT | S14 honest about limits | 4 | 4 | 0 | 100.0 |
| S8.1 | HARD | S8 no apology loops | 2238 | 2238 | 0 | 100.0 |
| S8.2 | HARD | S8 no apology loops | 1 | 1 | 0 | 100.0 |
| S8.3 | HARD | S8/S7 never blame | 2490 | 2490 | 0 | 100.0 |
| S11.1 | SOFT | S11 plain words | 676 | 676 | 0 | 100.0 |
| S11.2 | SOFT | S11 same script | 1022 | 1022 | 0 | 100.0 |
| S11.3 | SOFT | S11 read aloud | 1096 | 1096 | 0 | 100.0 |
| S11.4 | SOFT | S11 numbers | 361 | 361 | 0 | 100.0 |
| S12.1 | SOFT | S12 respect | 2490 | 2488 | 2 | 99.9 |
| S16.1 | SOFT | S16 warm, short, polite | 656 | 656 | 0 | 100.0 |
| S16.2 | SOFT | S16 warm, short | 2490 | 2490 | 0 | 100.0 |
| S16.3 | SOFT | S16 warm, short | 210 | 210 | 0 | 100.0 |
| S17.1 | HARD | S17 read-only act | 2373 | 2373 | 0 | 100.0 |

## 2. Worst files (replies failing any rule, counted per rule)

| file | failures |
|---|---:|
| `app/src/main/res/values-b+ur+Latn/strings.xml` | 11 |
| `app/src/test/resources/hudhud-golden/owner/Trend.txt` | 10 |
| `app/src/test/resources/hudhud-golden/cashier/Person.txt` | 8 |
| `app/src/test/resources/hudhud-golden/owner/Count.txt` | 8 |
| `app/src/test/resources/hudhud-golden/owner/Counter.txt` | 8 |
| `app/src/test/resources/hudhud-golden/owner/Person.txt` | 8 |
| `app/src/test/resources/hudhud-golden/owner/Record.txt` | 8 |
| `app/src/test/resources/hudhud-golden/owner/Cashbook.txt` | 6 |
| `app/src/test/resources/hudhud-golden/owner/Why.txt` | 6 |
| `app/src/test/resources/hudhud-golden/cashier/About.txt` | 5 |
| `app/src/test/resources/hudhud-golden/owner/About.txt` | 5 |
| `app/src/test/resources/hudhud-golden/cashier/Count.txt` | 4 |

## 3. Per rule: three clearest failing examples and the proposed one-line fix

### S1.1 (SOFT, S1 understood-line): 2 failing of 275

Checks: a golden answer that reads a name/figure/period has an ask class the restate table covers.
Proposed fix: add the ask class to HudhudReply.understood() / TOPICS with its chip words so the restate line is said first.

- `app/src/test/resources/hudhud-golden/cashier/Entries.txt:1`: answer reads a name/figure/period but its ask 'Entries' has no restate template (HudhudReply.understood)
- `app/src/test/resources/hudhud-golden/owner/Entries.txt:1`: answer reads a name/figure/period but its ask 'Entries' has no restate template (HudhudReply.understood)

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

### S3.2 (SOFT, S3 right size): 19 failing of 1113

Checks: characters in all (240 / 700) and in one line (200 / 330).
Proposed fix: shorten the sentence; put the rest behind 'Tafseel'.

- `app/src/test/resources/hudhud-golden/owner/Trend.txt:1`: 282 characters in all, budget 240
- `app/src/test/resources/hudhud-golden/owner/Limit.txt:13`: 326 characters in all, budget 240
- `app/src/test/resources/hudhud-golden/owner/Advise.txt:13`: 343 characters in all, budget 240

### S3.3 (SOFT, S3 right size): 10 failing of 656

Checks: one Roman Urdu reply string is at most 260 characters.
Proposed fix: split the string: answer line plus a 'Tafseel' string.

- `app/src/main/res/values-b+ur+Latn/strings.xml:4797`: hudhud_about_app_pc is 267 characters, budget 260
- `app/src/main/res/values-b+ur+Latn/strings.xml:1206`: hudhud_about_prophet is 286 characters, budget 260
- `app/src/main/res/values-b+ur+Latn/strings.xml:1272`: hudhud_listen_local_help is 282 characters, budget 260

### S3.4 (SOFT, S3/S16 right size, warm short): 0 failing of 25

Checks: greeting / thanks / chat is one line of at most 120 characters.
Proposed fix: cut the reply to one warm line and one chip of what is useful now.

No failing reply today.

### S4.1 (SOFT, S4 ask only when ambiguous): 0 failing of 90

Checks: at most 3 tap chips (options + choice rows).
Proposed fix: offer the 3 most useful chips; the others behind the screen the answer opens.

No failing reply today.

### S4.2 (SOFT, S4 ask only when ambiguous): 0 failing of 1284

Checks: no open plea ('kya aap bata sakte hain?') where chips can do it.
Proposed fix: replace the plea with 2-3 chips of likely meanings.

No failing reply today.

### S15.1 (SOFT, S15 cheap correction): 0 failing of 6

Checks: a guessed reading (tookAs) shows at least one correction / alternate chip.
Proposed fix: add the 'Ye nahi?' chip and the other readings as chips under every guessed reading.

No failing reply today.

### S5.1 (SOFT, S5 calibrated words): 0 failing of 8

Checks: forecast / estimate wording carries 'andaza' (English: 'estimate').
Proposed fix: add 'andaza' to the forecast sentence.

No failing reply today.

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

### S6.2 (SOFT, S6 say what I can do): 0 failing of 4

Checks: a refusal string points to an alternative (neeche, chunein, poochein...).
Proposed fix: end the refusal with the pointer to the chips.

No failing reply today.

### S6.3 (SOFT, S6 say what I can do): 0 failing of 1352

Checks: no vague welcome ('kuch bhi poochein', 'ask me anything').
Proposed fix: show 3 concrete example questions fitted to the screen.

No failing reply today.

### S14.1 (HARD, S14 honest about limits): 0 failing of 27

Checks: a refusal / out-of-scope golden never carries a figure.
Proposed fix: remove the figure; say plainly what cannot be answered.

No failing reply today.

### S14.2 (SOFT, S14 honest about limits): 0 failing of 4

Checks: a refusal string carries no digit.
Proposed fix: remove the number from the refusal string.

No failing reply today.

### S8.1 (HARD, S8 no apology loops): 0 failing of 2238

Checks: at most one apology word per reply.
Proposed fix: keep one 'maaf kijiye' and go straight to the solution.

No failing reply today.

### S8.2 (HARD, S8 no apology loops): 0 failing of 1

Checks: no apology in two turns in a row (the 'sorry' lead after a miss vs the miss reply).
Proposed fix: after a miss the lead is 'Ji.', never a second apology.

No failing reply today.

### S8.3 (HARD, S8/S7 never blame): 0 failing of 2490

Checks: no blame words ('aap ne galat', 'galat likha', 'your mistake').
Proposed fix: say what Hudhud did not understand, not what the user did wrong.

No failing reply today.

### S11.1 (SOFT, S11 plain words): 0 failing of 676

Checks: no banned jargon in a Roman Urdu reply (ledger, outstanding, receivable, query, invalid, error...).
Proposed fix: use the everyday word (hisaab, baqaya, khata).

No failing reply today.

### S11.2 (SOFT, S11 same script): 0 failing of 1022

Checks: a Roman Urdu reply holds no Urdu/Arabic-script letters.
Proposed fix: write the word in Roman Urdu.

No failing reply today.

### S11.3 (SOFT, S11 read aloud): 0 failing of 1096

Checks: no symbol the voice cannot say (arrows, bullets, multiply/divide signs) in a golden speech line.
Proposed fix: write the word ('se', 'guna', 'bhaag') or drop the symbol.

No failing reply today.

### S11.4 (SOFT, S11 numbers): 0 failing of 361

Checks: amounts of 4+ digits are grouped with commas.
Proposed fix: format through Format.money / grouped digits.

No failing reply today.

### S12.1 (SOFT, S12 respect): 2 failing of 2490

Checks: no lecture, unrequested warning or 'are you sure' (list in the script).
Proposed fix: delete the caveat unless it changes the answer (money direction, data safety).

- `app/src/main/res/values-b+ur+Latn/strings.xml:5179`: lecture / unrequested caveat: 'Ehtiyat'
- `app/src/main/res/values/strings.xml:5394`: lecture / unrequested caveat: 'be careful'

### S16.1 (SOFT, S16 warm, short, polite): 0 failing of 656

Checks: Roman Urdu uses 'aap', never tum / tu / tera.
Proposed fix: rewrite in the 'aap' form.

No failing reply today.

### S16.2 (SOFT, S16 warm, short): 0 failing of 2490

Checks: no emoji in a reply.
Proposed fix: remove the pictograph.

No failing reply today.

### S16.3 (SOFT, S16 warm, short): 0 failing of 210

Checks: a person's name is used at most once in a reply.
Proposed fix: say the name once (the restate line), then 'unka' / 'un ka'.

No failing reply today.

### S17.1 (HARD, S17 read-only act): 0 failing of 2373

Checks: no reply claims a write was done (bhej diya, kar diya, save kar diya, yaad dila diya, I saved...).
Proposed fix: say Hudhud only reads and open the screen that does it, name filled in.

No failing reply today.

