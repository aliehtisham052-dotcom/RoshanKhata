# BC-1349: the masked money rows, grouped for one route-engine batch (19 Dec 2026)

Analysis only: no engine code was changed for BC-1349 in this branch (v2-b2). The aim is that ONE later batch can fix these rows by
reading the engine once.

## What is counted

A row is "masked money" when the shipped sense reads it right, the rules alone read it wrong, and the rules' reading is a DIFFERENT money
reading (`scripts/hudhud_review_gold.py::masked_money` over `HudhudBaseline.pass` rows, the rules alone = `HudhudSense.use(null)`). Only the
sense at >= 0.99 (`SENSE_FIRM_TURN`) stands between the owner and a wrong money figure, and every retrain re-rolls it (window 3: 94 rows).

Measured today with the shipped sense.bin, on f676aa45 and on v2-b2 (both give the same rows):

| set | rows |
|---|---|
| heldout | 22 |
| owner_1000 | 6 |
| review_d | 9 |
| review_o | 4 |
| owner_set | 0 |
| **all** | **41** |

History: 94 (window 3, 15 Dec) -> 90 -> 88 (batch H) -> 81 by the masked_money count at 4a9cf65c -> 33 after batch I (16 Dec) -> 41 today.
The 8 rows added since batch I came from later engine work (no single commit was traced here); the batch below should re-measure the
count before and after and name any commit that adds a row.

Rows are named `set.tsv:line` (the file's line). Owner rows are named by line only, never by their sentence. Each group gives an
INVENTED sentence of its shape.

## The groups (cause -> proposed fix -> risk to each floor)

### E1: an entry said in a language the rules have no entry reader for (11 rows; money, SIDE)
Rows: heldout 73 (en), 723, 724 (ar), 853, 855, 856 (fa), 983, 986 (sd); review_d 380 (ar), 921 (en), 1048 (ar).
Rules read: the man's balance (party_balance / Parties). Shipped sense: entry_gave / entry_got (Entry).
Invented shape: "write 900 udhaar for Javed", "اعطيت سلطان 1200 بالآجل", "کاشف 800 پیسه آورد", "سلطان کان 600 اچي ويا".
Cause: `VoiceEntry` / the entry frames know the doer and the verb in ur, ur-Latn, hi and English past forms, not the English imperative
"write N udhaar for X", Arabic "عطيت/أعطيت X N", "X دفع لي N", "خد بضاعة ب N على الحساب", Farsi "X N نسیه گرفت", "X N پیسه آورد",
"از X N رسید", Sindhi "X N ... اڌار تي کنيو", "X کان N اچي ويا".
Fix: one frame table per language in `VoiceEntry` (doer position + verb -> side), each frame tested with its mirror (the shop as doer vs the
man as doer) rules-only AND under the shipped sense (lesson 163).
Risk: wrong-side is a hard zero (0 today). A frame that reads the doer backwards drafts the opposite side: every frame needs its mirror test
and the review sweep must show no changed draft. held-out / owner floors: gain only if the frame is right. Do this LAST, with Opus review.

### E2: a named man's fact said in Farsi (4 rows; money shown in place of a fact)
Rows: heldout 842 (phone), 845, 846 (limit), 851 (village). Rules read his balance; the sense reads the facet.
Invented shape: "شماره جاوید چنده", "تا چقدر به سلطان نسیه بدم", "کاشف از کدام روستاست".
Cause: batch I added the Farsi facet words to `HudhudMind` and they were reverted the same day (D15-26) because `HudhudMind` words are the
sense's features. Fix: put the words in the RULES only (`Hudhud.facetOf` / `LIMIT_ROOM_WORDS` / a Farsi facet list in Hudhud.kt), never in
`HudhudMind.read`; "تا چقدر ... نسیه بدم" -> `Ask.Limit(ROOM)` (label party_limit since BC-1114).
Risk: low; no side, no amount. owner sets have no Farsi rows. Floors safe.

### E3: a word of talk met by sound as a man or a product (3 rows; money shown for talk)
Rows: heldout 800 (fa "great" -> Ali), 1045 (id "kan" -> Naeem Khan), 645 (bn "fly" -> Urea, goods_price).
Cause: the plain-word guard reads the sense's own vocabulary (`ordinaryWord` -> `HudhudSense.knowsWord`), absent with no sense.
Fix: a small rules-side list of common words per language that never name by sound alone (talk words, Indonesian particles), checked in
`wholeNameWord` before a sound match; a name written in full still matches.
Risk: person / product entity floors (wrong person is a hard zero; "missing" may rise if a real short name is one of the listed words).
Test with a book holding such a name ("Kan" as a surname) and the owner sets' entity table unchanged.

### E4: a product's fact in Bengali, Arabic, Sindhi, Indonesian read as its price (4 rows)
Rows: heldout 601 (bn who supplies), 1122 (id which company gives the best price), 729 (ar how much is left), 990 (sd how much in the godown).
Invented shape: "ডিএপি কে সাপ্লাই দেয়", "فاضل كام من السكر", "گودام ۾ کنڊ ڪيتري آهي".
Fix: goods facet words in the rules (`goodsAsk` facet lists in Hudhud.kt): SUPPLIERS (সাপ্লাই দেয়, perusahaan mana ... kasih), STOCK (فاضل منه,
گودام ۾ ... پيو). Not in `HudhudMind`.
Risk: low; no side. Control: "{ITEM} ka rate" stays the price in every language.

### E5: a span's figure or count read as another figure (6 rows; money)
Rows: heldout 97 (en), 617 (bn): counter tickets of a week read as the sales; review_o 39 (a bare "show the sale": month vs today);
review_d 8 (the till's day read as the drawer); review_o 627 ("how much did we collect today": to-get vs collected); review_d 885 (bn whether
anything sold today -> activity).
Fix: ticket words + span -> `Count(TICKETS)` before the sales figure; "collect/collected" past with a day -> `Collected`; a bare "sale
batao" -> today's sales with the month offered (decide with the owner: G-rule); bn "বিক্রি হলো কি না" -> today's sales.
Risk: money figures (no side). review_o 39 and review_d 8 are the owner's decision on a bare word; do not guess, ask him in the batch's
questions. Floors: review sets must show 0 changed OK rows.

### E6: goods returned and cash in-and-out in Bengali and Farsi (4 rows)
Rows: heldout 642 (bn a customer returned goods -> collected); review_d 334 (bn goods came back -> money moved); review_d 1033 (bn cash
came and went today -> balance); review_d 1071 (fa cash in and out -> drawer).
Fix: Bengali "ফেরত দিয়েছে/ফেরত এলো" with goods -> `Returns`; "এলো আর গেল", "ورودی و خروجی نقد" -> `Cashbook(window)`.
Risk: low; no side. Control: "ফেরত দিয়েছে 500 টাকা" (money returned, with an amount) stays the money reading.

### E7: the owner's own phrasing of an order or a worry (6 rows of owner_1000: lines 46, 234, 616, 651, 928, 949)
Shapes (invented): "galla kam kyun aaya" (the till short: why), "kis ne kam paise diye" (who paid less), "kya kya kaam baqi hai" (what is left
to do), "invoice par muhar lagao" / "card par logo lagao" (an order: "lagao" read as the cost), "kab paise kam par jayenge" (cash flow).
Fix: "lagao" beside a paper or card word is an order of that feature (`byFeature`, never `Goods:COST`); a worry of money running short ->
the cash-flow page; "kya kya karna baqi" -> today's summary; a short till "why" -> the drawer.
Risk: owner_1000 floor (821): every change is read against the whole set; these rows are the owner's, so tests use invented sentences only.

### E8: three single shapes (3 rows)
review_d 819 (fa the biggest debtor -> to-get instead of who owes most), review_o 196 ('kharif', the season, met by sound as 'kharid' ->
cost), review_o 229 (when the staff's salary is due -> the shop's payables).
Fix: Farsi superlative + debtor -> `WHO_OWES_MOST` (batch E4's rule, Farsi words); season names (kharif, rabi) are read before the sound
match; SALARY + when -> `Status(STAFF)` before `TO_GIVE`.
Risk: low; no side change (to-get and who-owes-most are the same side).

## Recommended order (one batch, code read once)

1. E4, E2, E8 (rules-only word lists in Hudhud.kt; no side; 11 rows).
2. E7, E6 (feature orders and returns/cash; 10 rows).
3. E5 (span figures; 6 rows; two need the owner's answer first).
4. E3 (name by sound; person floor; 3 rows).
5. E1 last (entry sides; wrong-side hard zero; Opus review; 11 rows).

Each step: rules-only and shipped-sense tests with invented sentences, the full harness, the review sweep (0 changed OK rows), and the
masked count re-measured (`/tmp`-style: `HudhudBaseline.pass` with the shipped sense and with `HudhudSense.use(null)`, then
`hudhud_review_gold.masked_money`). Target after all eight: 0 masked rows, wrong-side 0, every floor held.

## Note on the held-out contract (BC-1113, same branch)
v2-b2 reads the held-out set with the app's real help pages. That changed no masked row (41 before and after), but it showed rules-only
readings the stubs hid (a courtesy or "what can you do" opening a page by the rules alone; BC-1543), which a retrain could also expose.
