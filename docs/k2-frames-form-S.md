# K2 frames form, group S (shop money figures), 1 Dec 2026

Status: FORM, ready to fill AFTER G0 (WS3, parallel plan v2, D41). Nothing trains and nothing is generated before G0. Every
skeleton here is an INVENTED pattern written by Claude (tag `C`, claude-input, D25); labels are the owner's only. Sections 1-5 are
for the owner (no paths, no internal names); the Appendix is technical and NOT for any outside AI tool. Caps, who fills what, and
the script rules are those of docs/k2-frames-form-P.md sections 6, 7 and 8. Tags: VERIFIED / ASSUMPTION.

## 1. Hidayat (simple Roman Urdu)

Is form mein dukaan ke paison ke sawal hain: sale, munafa, kitne paise aaye, galle mein kitna hai, cashbook, maal ki wapsi.
Har row mein Claude ka likha dhancha hai. Aap "Matlab" mein section 2 ka EK code likhein, ya `X` (ye jumla koi nahi bolta).
Matlab hamesha aap ka hoga; Claude ne kisi row ka matlab nahi likha.

{WINDOW} ka matlab: waqt ka hissa, jaise aaj, kal, is hafte, pichhle hafte, is mahine, pichhle mahine, is saal, aaj tak. Claude
isay badal badal kar bharega. Agar kisi row mein waqt badalne se matlab hi badal jata hai (misaal: "aaj ki sale" aur "is mahine ki
sale"), "Waqt se badle?" khane mein HAAN likhein; warna khali chhodein. Aakhir mein O1-O6 mein apne jumle likhein.

## 2. Codes

| Matlab code | Matlab |
|---|---|
| AAJ KA KHULASA | aaj ka khulasa: kitni entries, kya baqi, aaj ke alerts |
| AAJ KI SALE | aaj ki sale (sirf aaj) |
| SALE | kisi muddat ki sale (hafta, mahina, saal) |
| MUNAFA | munafa (kisi muddat ka) |
| WASOOLI | kitne paise aaye (kisi muddat mein) |
| GALLA | galle (drawer) mein ab kitna naqad hona chahiye |
| POORI KITAB | poori kitab ka khulasa (kul lena, kul dena, ginti) |
| CASHBOOK | cashbook mein paisa aaya aur gaya (kisi muddat ka) |
| WAPSI | kitna maal wapas aaya (returns) |
| KOI NAHI | in mein se koi nahi (bayan, ya koi aur sawal) |
| PATA NAHI | khud pata nahi: Ibham OTHER (CLARIFY) |
| X | koi nahi bolta: row hata dein |

Ibham: khali, OTHER (do matlab), WINDOW (waqt saaf nahi, jaise sirf "kal" bina fail ke jahan kal guzra bhi ho sakta hai aur
aane wala bhi). WINDOW ek naya code hai (Appendix B).

Zaroori qaida (2 Dec 2026, test T37): jis frame mein {WINDOW} ho aur matlab AAJ KI SALE ya SALE ho, us ki har row ka matlab
waqt ke lafz se banta hai, frame se copy nahi hota: waqt "aaj" (TODAY) ho to sales_today, koi aur waqt ho to sales_period
(engine bhi yahi karta hai: Hudhud.labelOf(Ask.Period)). Is liye in dono mein se koi bhi code likhein, label sahi banega.

## 3. Form rows (Likha: C = Claude, claude-input; O = aap)

| No | Bhasha | Likha | Frame | Jori | Waqt se badle? | Matlab | Ibham |
|---|---|---|---|---|---|---|---|
| S1 | UR | C | aaj ka khulasa batao | | | | |
| S2 | UR | C | poori kitab ka khulasa batao | S1 | | | |
| S3 | EN | C | give me today's summary | | | | |
| S4 | UR | C | aaj kitni sale hui? | | | | |
| S5 | UR | C | {WINDOW} kitni sale hui? | | | | |
| S6 | UR | C | {WINDOW} ki total sale kya hai? | | | | |
| S7 | EN | C | how much did we sell {WINDOW}? | | | | |
| S8 | UR | C | {WINDOW} kitna munafa hua? | | | | |
| S9 | UR | C | {WINDOW} kitni sale hui aur kitna munafa? | | | | |
| S10 | EN | C | what was the profit {WINDOW}? | | | | |
| S11 | EN | C | what was the sale {WINDOW}? | S10 | | | |
| S12 | UR | C | {WINDOW} kitne paise wasool hue? | | | | |
| S13 | UR | C | {WINDOW} kitne paise aaye? | | | | |
| S14 | EN | C | how much money came in {WINDOW}? | | | | |
| S15 | UR | C | galle mein abhi kitne paise hone chahiye? | | | | |
| S16 | UR | C | cashbook mein abhi kitne paise hain? | S15 | | | |
| S17 | EN | C | how much cash should be in the drawer? | | | | |
| S18 | UR | C | {WINDOW} cashbook mein kitna aaya aur kitna gaya? | | | | |
| S19 | EN | C | show the cashbook for {WINDOW} | | | | |
| S20 | UR | C | {WINDOW} kitna maal wapas aaya? | | | | |
| S21 | UR | C | {WINDOW} kitna maal bika? | S20 | | | |
| S22 | EN | C | how many returns came back {WINDOW}? | | | | |
| S23 | UR | C | kul kitna lena aur kitna dena hai, sab mila ke? | | | | |
| S24 | UR | C | {WINDOW} ki sale achi thi | | | | |
| S25 | UR | C | {WINDOW} ka profit kitna bana? | | | | |
| S26 | UR | C | {WINDOW} cash in kitna hua? | | | | |
| S27 | UR | C | kal kitni sale hogi? | | | | |
| O1-O6 | UR/EN | O | (aap ke apne jumle: paison ke wo sawal jo aap din mein poochte hain) | | | | |

## 4. Near-miss jori (hard negatives)

| Jori | Farq | Kyun |
|---|---|---|
| S10 / S11 | profit / sale | munafa aur sale do alag figure |
| S15 / S16 | galle / cashbook | galle ka hisaab (sirf naqad) aur cashbook (har tareeqa) |
| S20 / S21 | wapas aaya / bika | wapsi aur sale ulat |
| S1 / S2 | aaj / poori kitab | aaj ka khulasa aur poori kitab |
| S4 aur S5 jab {WINDOW} = aaj ke ilawa | waqt ka lafz | "aaj ki sale" aur "is mahine ki sale" do alag matlab ho sakte hain (section 1 ka HAAN) |
| S12-S14 aur group M ka "kul kitna lena hai?" | aaye / lena | jo aa chuka aur jo abhi lena hai |
| S24 / S5 | bayan / sawal | "sale achi thi" bayan hai, sawal nahi |
| S27 / S4 | hogi / hui | aane wale din ki sale ka andaza koi figure nahi (kitab mein nahi) |

## 5. Aap ka waqt (andaza)

27 rows: 6-7 minute; "Waqt se badle?" ka khana sirf un rows mein jahan {WINDOW} hai (11 rows), 1-2 minute; O1-O6: 5-10 minute.
Kul 15 minute ke qareeb (ASSUMPTION).

## Appendix (technical notes; NOT for pasting into any outside AI tool)

### A. Intended family per C row (never a label)

Meaning ids from docs/hudhud-label-map.tsv (VERIFIED). Risk class B for all nine (VERIFIED skill map): the Kotlin permission gate
decides what a cashier hears, not the label (skill map section 2 point 6); label basis R+Hm (skill map), WS2 decides the check size.

| Family | Intended meaning | Rows | Slots | Situation tag | Hard negative of |
|---|---|---|---|---|---|
| S-F01 | today_summary | S1, S3 | - | s-today-summary | S-F07 |
| S-F02 | sales_today | S4 | - | s-sales-today | S-F03 (span), S-F09 |
| S-F03 | sales_period | S5, S6, S7, S11 | {WINDOW} | s-sales-period | S-F04, S-F09, S-F02 |
| S-F04 | profit | S8, S10, S25 | {WINDOW} | s-profit | S-F03 |
| S-F05 | collected | S12, S13, S14, S26 | {WINDOW} | s-collected | M to_get |
| S-F06 | drawer | S15, S17 | - | s-drawer | S-F08 |
| S-F07 | book_summary | S2, S23 | - | s-book-summary | S-F01, M to_get/to_give |
| S-F08 | cashbook_today | S16, S18, S19 | {WINDOW} | s-cashbook | S-F06 |
| S-F09 | returns_today | S20, S22 | {WINDOW} | s-returns | S-F03 |
| S-F10 | two asks in one (sale and profit): CLARIFY or the owner's code | S9 | {WINDOW} | s-two-asks | S-F03, S-F04 |
| S-F11 | none: a statement | S24 | {WINDOW} | s-stmt | S-F03 |
| S-F12 | none: a forecast (no figure in the book; VERIFIED `spans`: a span ahead is no span of the book) | S27 | - | s-forecast | S-F02 |
| S-CM | code-mixed Latin | S6, S25, S26 | {WINDOW} | (own family's tag) | their families |

### B. The label that depends on the slot (OPEN; found while writing this form)

VERIFIED docs/hudhud-label-map.tsv: `sales_today` and `sales_period` are two meanings, both answered by `figureOver(kind, window)`.
A frame like S5 ("{WINDOW} kitni sale hui?") would then be `sales_today` when the slot draws "aaj" and `sales_period` for any other
span. The generator copies a frame's meaning byte for byte to every row (VERIFIED design section 3, test T14), so such a frame
would give WRONG labels for part of its rows. Until WS2 decides, the rule here is:
1. The owner marks such a frame "Waqt se badle? HAAN" (section 3).
2. A HAAN frame is NOT generated with an open {WINDOW}. Two ways out, the owner's or WS2's choice: (a) the frame is split in two,
   one with the span written literally ("aaj kitni sale hui?", S4) and one whose {WINDOW} draws every span but TODAY (a
   per-frame span restriction: a small generator change with a test, NOT built); or (b) WS2 adopts a rule label (R): meaning =
   `sales_today` if window = TODAY else `sales_period`, applied by the label map, with its own test and the owner's yes.
3. Proposed register row: BC-WS3-3 (/home/claude/work/ws3-bugclass-rows.tsv), guard = the T14 carry test extended so a HAAN
   frame with an open {WINDOW} is refused.
The ambiguity code WINDOW (section 2) is a proposal to WS6 (the schema owner); until it lands, an unclear span is written OTHER.

### C. Slots

{WINDOW} as in docs/k2-frames-form-P.md Appendix B (built, tests T34/T36). No {GOODS} and no {UNIT} in S. The "kal" span is past
only in the lexicon (VERIFIED VoiceQuestion.kt `kalIsTomorrow`: "kal" is yesterday unless the sentence says a future thing), so the
generator never puts "kal" in a future frame (T34). Spans ahead ("agle mahine") are not in the window lexicon at all (VERIFIED
`spans`: "a span ahead ... is no span of the book").
