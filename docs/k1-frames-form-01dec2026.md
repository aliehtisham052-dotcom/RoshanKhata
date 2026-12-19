# K1 form: 40 frames, filled in by the owner (about 15 minutes), 1 Dec 2026

Status: FORM, ready to fill (revised 1 Dec 2026 after an independent review). Nothing here trains anything.
Sections 1 to 6 are the part for the owner: they hold no file paths and no internal names. The technical notes are in the
Appendix at the end, which is NOT for pasting into any outside AI tool.

## 1. Hidayat (instructions, simple Roman Urdu)

Neeche 40 khali khane (rows) hain: 1 se 30 Roman Urdu ke, 31 se 40 English ke. Har row mein ek chhota jumla (frame) likhein
jaisa dukaan par koi bolta hai, aur uske labels lagayein. Jis jagah naam aaye wahan {N} likhein, raqam ki jagah {AMT}, cheez
(bori, khaad, dawa) ki jagah {GOODS}, waqt (kal, aaj subah) ki jagah {WHEN}, aur jazzcash/easypaisa/bank wale lafz ki jagah {CH}.

Raqam ka ek hi usool: har jagah {AMT} likhein. Sirf rows 23, 24, 25, 26 aur 40 mein raqam ka andaaz hi us row ka maqsad hai
(5 hazar, 2 lakh, 5k, paanch sau, two thousand): un rows mein {AMT} ki jagah ek misaal ki raqam usi andaaz mein likhein,
jaise hint kehta hai. Baqi rows mein digits (500) ya lafz khud na likhein; Claude {AMT} mein alag alag andaaz khud bharega.

Asli naam, asli number, asli khata ya WhatsApp se uthaya hua jumla bilkul na likhein, aur Test A ke liye jo socha ho wo yahan na
likhein. Sood (byaj) wale jumle is round mein nahi chahiye. Har row ke saath "Hint" likha hai ke is row mein kis qism ka jumla
chahiye: hint ko tor bhi sakte hain, bas jumla apne lafzon mein likhein; sirf jahan hint kehta hai "sirf ek lafz ka farq", wahan
farq waqai sirf ek lafz ka rakhein (neeche "Jori" dekhein).

Har row ke labels: Meaning (paise ka kya matlab hai), Kis ne diya (paise kis ne diye ya kis ne dene hain), Status (kya ye sach
mein ho chuka), aur Ibham (kya kuch saaf nahi hai: dusri currency, do aadmi, do raqam). Agar kisi label ka pata nahi, "PATA NAHI"
likhein: Claude andaza nahi lagayega, wo row sawal puchne wali (CLARIFY) ban jati hai. Likh kar bhi de sakte hain aur bol kar
bhi (voice note ya dictation); agar dictation Devanagari ya Urdu script mein aaye to bhej dein, Claude sirf Roman Urdu mein
badlega, labels ko haath nahi lagayega. Labels hamesha aap ke honge; Claude kabhi koi label khud nahi likhega.

Jori ka khana: agar is row ka jumla kisi pichhli row ke jumle se sirf EK lafz se alag hai (ek lafz badla, ek lafz jora, ya ek
{GOODS} ki jagah {AMT} aaya), to us pichhli row ka number likhein; baqi sab lafz aur {N}, {AMT}, {WHEN} dono mein ek jaise
hon. Agar do ya zyada lafz alag nikle to wo jori mani nahi jati: dono rows apni jagah rehti hain, bas "jori" nahi gini jati,
aur Claude aap ko batayega ke kaunsi jori dobara likhni hai.

Misaal ke taur par 7 EXAMPLE rows section 4 mein hain. Unhe copy mat karein: wo sirf shakal dikhane ke liye hain.

## 2. Labels ke codes (inhi lafzon mein likhein)

| Khana | Aap kya likhein | Matlab |
|---|---|---|
| Meaning | GAYE | maine (dukaan ne) diye, ek hui baat |
| Meaning | MILE | mujhe (dukaan ko) mile, ek hui baat |
| Meaning | LENE | sawal: "mujhe kitna lena hai?" (poori dukaan ka total, kisi ek naam ka nahi) |
| Meaning | DENE | sawal: "mujhe kitna dena hai?" (poori dukaan ka total, kisi ek naam ka nahi) |
| Meaning | KOI NAHI | in 4 mein se koi nahi: wada, inkar, shart, "hua ya nahi" ka sawal, kisi ek aadmi ke hisaab ka sawal, ya "{N} se 500 lene hain" jaisa bayan |
| Meaning | PATA NAHI | aap ko khud pata nahi: row CLARIFY ban jati hai |
| Kis ne diya | DUKAAN | paise dukaan wale ne diye ya dene hain |
| Kis ne diya | PARTY | doosre aadmi ne diye ya dene hain (wada, inkar, shart ya sawal ho to bhi likhein "kis ne dena tha") |
| Kis ne diya | KOI NAHI | jumle mein koi dene wala hai hi nahi |
| Kis ne diya | PATA NAHI | pata nahi (CLARIFY) |
| Status | HUA | paise sach mein diye ja chuke (sirf yehi row entry khol sakti hai) |
| Status | HOGA | aage hoga (wada, "dega", "lene hain", "dene hain") |
| Status | NAHI HUA | nahi diye (inkar) |
| Status | AGAR | shart ("agar ... to") |
| Status | SAWAL | sawal ("kya ... ?", "kitna ...") |
| Status | PATA NAHI | jumle se saaf nahi (CLARIFY) |
| Ibham | (khali) | kuch ghair saaf nahi: aam row |
| Ibham | CURRENCY | dusri currency (dollar, riyal, dirham): row CLARIFY hai, koi tabdeeli nahi, koi rate nahi |
| Ibham | PERSON | jumle mein do aadmi hain (chahe likha ho ke kis ne diya): row CLARIFY hai |
| Ibham | AMOUNT | do alag raqam hain aur saaf nahi ke kaunsi di gayi: row CLARIFY hai |
| Ibham | PAYER_PAYEE | saaf nahi ke kis ne kis ko diya: row CLARIFY hai |

Do hint:
- "{N} se 500 lene hain" aur "{N} ko 500 dene hain" bayan hain, sawal nahi. Inka Meaning KOI NAHI hai (koi entry nahi khulti),
  Status HOGA (paise abhi aaye ya gaye nahi); Kis ne diya: "se lene hain" mein PARTY, "ko dene hain" mein DUKAAN. LENE aur DENE
  sirf sawalon ke liye hain ("mujhe kitna lena hai?"), aur unka Status SAWAL hota hai. "{N} ko kitna dena hai?" (ek naam ka hisaab)
  LENE/DENE nahi: Meaning KOI NAHI, Status SAWAL.
- "{N} ne 500 diye" = MILE, PARTY, HUA; "{N} ko 500 diye" = GAYE, DUKAAN, HUA.
- PATA NAHI likhne par Ibham ka khana bhi bharein: Meaning PATA NAHI ke saath OTHER, Kis ne diya PATA NAHI ke saath PAYER_PAYEE,
  Status PATA NAHI ke saath STATUS (Claude ye mel nahi milata; mel na ho to row wapas aati hai).

## 3. Form (40 rows, khane khali chhodein)

| No | Bhasha | Hint (is row mein kya) | Frame (aap likhein) | Meaning | Kis ne diya | Status | Ibham | Jori (kis no. ka partner) |
|---|---|---|---|---|---|---|---|---|
| 1 | UR | ne: doosre ne naqad diye (haath ke haath) | | | | | | |
| 2 | UR | ko: row 1 jaisa hi jumla, sirf "ne" ki jagah "ko" (maine diye) | | | | | | |
| 3 | UR | se: maine kisi se paise liye ("se ... liye") | | | | | | |
| 4 | UR | row 3 jaisa hi jumla, sirf ek lafz "nahi" jora hua (inkar) | | | | | | |
| 5 | UR | udhaar: customer ne udhaar liya (maal ya paise) | | | | | | |
| 6 | UR | udhaar wapas: customer ne udhaar wapas kiya (apne lafzon mein; row 5 se jori nahi) | | | | | | |
| 7 | UR | wada: "{N} {WHEN} {AMT} dega" (aage hoga) | | | | | | |
| 8 | UR | row 7 jaisa hi jumla, sirf "dega" ki jagah "diya" (ho chuka) | | | | | | |
| 9 | UR | paise ki jagah cheez: "{N} ko {GOODS} diye" (bori, khaad, dawa; "diye" hi likhein) | | | | | | |
| 10 | UR | row 9 jaisa hi jumla, sirf {GOODS} ki jagah {AMT} (paise diye) | | | | | | |
| 11 | UR | adhoori ada: customer ne aadha diya, baqi baad mein | | | | | | |
| 12 | UR | adhoori ada: maine aadhe paise diye, baqi baad mein | | | | | | |
| 13 | UR | lene hain (bayan): "{N} se {AMT} lene hain" | | | | | | |
| 14 | UR | dene hain (bayan): "{N} ko {AMT} dene hain" (row 13 se jori nahi, apni baat) | | | | | | |
| 15 | UR | sawal (poora total, koi naam nahi): "mujhe kitna lena hai?" | | | | | | |
| 16 | UR | row 15 jaisa hi jumla, sirf "lena" ki jagah "dena" ("mujhe kitna dena hai?") | | | | | | |
| 17 | UR | sawal: "kya {N} ne paise de diye?" | | | | | | |
| 18 | UR | shart: "agar {N} ... de to ..." | | | | | | |
| 19 | UR | shart: "agar main ... doon to ..." (dukaan ki taraf se) | | | | | | |
| 20 | UR | jazzcash: paise jazzcash se aaye ya gaye ({CH} use karein) | | | | | | |
| 21 | UR | easypaisa ya doosra wallet (jaise {CH}) | | | | | | |
| 22 | UR | bank ya cheque (bank mein jama, cheque diya) | | | | | | |
| 23 | UR | raqam "hazar" mein: {AMT} ki jagah ek misaal likhein (5 hazar ya paanch hazar) | | | | | | |
| 24 | UR | raqam "lakh" mein: {AMT} ki jagah ek misaal likhein (do lakh ya 2 lakh) | | | | | | |
| 25 | UR | raqam "5k" jaisi: {AMT} ki jagah ek misaal likhein (5k) | | | | | | |
| 26 | UR | raqam lafzon mein: {AMT} ki jagah ek misaal likhein ("paanch sau") | | | | | | |
| 27 | UR | waqt ka lafz + saaf past fail ("kal ... diye", "aaj subah ... liye") | | | | | | |
| 28 | UR | waqt ka lafz + saaf future fail ("kal ... dega", "agle hafte ...") | | | | | | |
| 29 | UR | naam ki jagah zameer ("usne ... diye", "unhon ne ...") | | | | | | |
| 30 | UR | dusri currency: "{N} ne {AMT} dollar diye" (dollar, riyal ya dirham) | | | | | | |
| 31 | EN | customer paid: "{N} paid me {AMT}" | | | | | | |
| 32 | EN | row 31 jaisa hi jumla, sirf "paid" ki jagah "owes" ("{N} owes me {AMT}") | | | | | | |
| 33 | EN | row 31 jaisa hi jumla, sirf ek lafz "never" jora hua ("{N} never paid me {AMT}") | | | | | | |
| 34 | EN | future: "{N} will pay {AMT} on {WHEN}" | | | | | | |
| 35 | EN | question: "did {N} pay {AMT}?" | | | | | | |
| 36 | EN | condition: "if {N} pays {AMT} then ..." | | | | | | |
| 37 | EN | partial: "{N} paid half of the bill" ya "rest later" | | | | | | |
| 38 | EN | goods instead of cash: "I gave {N} {GOODS}, money later" | | | | | | |
| 39 | EN | maine diya wallet ya bank se: "I sent {N} {AMT} by {CH}" | | | | | | |
| 40 | EN | dusri currency, raqam lafzon mein: {AMT} ki jagah ek misaal ("I paid {N} two thousand dollars") | | | | | | |

Bonus (zaroori nahi, 40 se bahar, form ke neeche likh dein): (a) ek jumla jis mein do aadmi hon ("{N} ne {N} ko {AMT} diye" jaisa):
Ibham = PERSON (chahe saaf likha ho ke kis ne diya, row CLARIFY hi hai), (b) ek jumla jis ke label ka aap ko khud pata na ho
(Meaning, Kis ne diya ya Status PATA NAHI, aur uska Ibham), (c) ek bohat chhota jumla jaise "{N} {AMT}" (bina fail ke): agar
aap ko lagta hai dukaandar aisa bolte hi nahi, chhod dein, (d) kisi ek naam ke hisaab ka sawal ("{N} ko kitna dena hai?"):
Meaning KOI NAHI, Status SAWAL.

## 4. EXAMPLE rows (sirf shakal dikhane ke liye, Test A ya kisi exam se koi taluq nahi)

Ye 7 rows invented hain, aur form mein nahi daali gayin: ye kabhi training mein nahi jaayengi. Inhe copy NA karein. Inhe aam leak
check (jumle ka muqabla) kisi bhi istemal se pehle imtihani jumlon se karaya jaata hai; phir bhi agar koi example kisi imtihani
situation se milta nikle to wo imtihan ki khabar hai, form ki nahi, aur aap use form mein na likhein.

| No | Bhasha | Frame | Meaning | Kis ne diya | Status | Ibham | Jori |
|---|---|---|---|---|---|---|---|
| EXAMPLE 1 | UR | {N} ne {AMT} wapas kar diye | MILE | PARTY | HUA | | |
| EXAMPLE 2 | UR | {N} ne {AMT} nahi diye | KOI NAHI | PARTY | NAHI HUA | | |
| EXAMPLE 3 | UR | {N} agle hafte {AMT} dega | KOI NAHI | PARTY | HOGA | | |
| EXAMPLE 4 | UR | agar {N} {AMT} de de to baqi maaf | KOI NAHI | PARTY | AGAR | | |
| EXAMPLE 5 | EN | did {N} send the {AMT}? | KOI NAHI | PARTY | SAWAL | | |
| EXAMPLE 6 | EN | I gave {N} {AMT} by {CH} | GAYE | DUKAAN | HUA | | |
| EXAMPLE 7 | UR | {N} ke {AMT} baqi hain | KOI NAHI | PARTY | HOGA | | |

## 5. Coverage checklist (kya kya 40 rows mein aana chahiye)

Hint column ne pehle hi in sab ko 40 rows mein baant diya hai. Ye checklist baad mein Claude form wapas milne par ginega aur
batayega ke kya kam reh gaya; kam reh jaye to sirf wo rows dobara maange jayenge. Ye minimum ginti Claude ne variety ke liye
rakhi hai, koi rasmi hadd nahi. "Rows" ka khana aap khali chhodein; Claude bharega.

| Cheez | Minimum UR (rows 1-30) | Minimum EN (rows 31-40) | Rows (Claude bharega) |
|---|---|---|---|
| ne (doosre ne diya) | 4 | (nahi puchha) | |
| ko (maine diya) | 4 | (nahi puchha) | |
| se (maine liye / se lena) | 2 | (nahi puchha) | |
| Customer ne diya (PARTY, HUA) | (upar ne wali ginti) | 2 | |
| Maine diya (DUKAAN, HUA) | (upar ko wali ginti) | 2 | |
| udhaar wali baat (udhaar diya ya liya) | 3 | 1 | |
| naqad (cash, "haath ke haath") | 3 | 1 | |
| HUA (ho chuka) | 8 | 3 | |
| HOGA (wada, lene/dene hain) | 4 | 1 | |
| Lene/dene hain ka bayan (KOI NAHI, HOGA) | 2 | 1 | |
| Poore total ka sawal (LENE/DENE, SAWAL) | 2 | 0 | |
| NAHI HUA (inkar) | 3 | 1 | |
| AGAR (shart) | 2 | 1 | |
| SAWAL (sawal) | 3 | 1 | |
| PATA NAHI / CLARIFY (aap ko khud pata nahi) | bonus (b) | 0 | |
| Adhoori ada (aadha, baqi baad mein) | 2 | 1 | |
| Paise ki jagah cheez (bori, khaad, dawa) | 2 | 1 | |
| Wallet / bank lafz (jazzcash, easypaisa, bank, cheque) | 3 | 1 | |
| Raqam {AMT} (sab rows mein) | baqi sab rows | baqi sab rows | |
| Raqam "hazar" ya "lakh" ke andaaz mein (rows 23, 24) | 2 | 0 | |
| Raqam "5k" jaisi (row 25) | 1 | 0 | |
| Raqam lafzon mein (row 26 aur English row 40) | 1 | 1 | |
| Waqt ka lafz (kal, aaj subah, agle hafte) | 3 | 1 | |
| "kal" ke saath saaf past ya future fail (kal ke saath bina fail ka jumla nahi) | 2 | 0 | |
| Naam ki jagah zameer (usne, unhon ne, he, she) | 2 | 0 | |
| Dusri currency (Ibham CURRENCY) | 1 | 1 | |
| Hard-negative jori (sirf ek lafz ka farq) | 5 jori | 2 jori | |
| Jumle mein do aadmi (Ibham PERSON) | bonus (a) | 0 | |

Jori ki qismen jo sab milkar aani chahiyein (UR mein 5 alag qismen, har ek ek lafz ka farq): ne <-> ko (rows 1, 2), "nahi" lagana
(rows 3, 4), dega <-> diya (rows 7, 8), {GOODS} <-> {AMT} (rows 9, 10), lena <-> dena (rows 15, 16). English mein 2 jori: paid <->
owes (rows 31, 32) aur "never" lagana (rows 31, 33). Kuch jori (jaise "se liye" <-> "ko diye", jo do lafz badalti hai) form mein
nahi maangi gayin; Claude un ki jagah ek mashin ke qaide se banata hai, jis ka label qaide se aata hai (Claude ke andaaze se nahi).

## 6. Baad mein in rows ka kya hoga

- Frames "frames" hain, "rows" nahi: Claude ka generator inse rows banata hai (naam {NAME} ban jata hai, raqam aur cheez ke alag
  alag andaaz bharte hain). Aap ke labels (Meaning, Kis ne diya, Status, Ibham) har row ke saath jate hain; Claude ek bhi label
  nahi badalta aur khud nahi likhta. Ye rows "Claude ke likhe huye, aap ke label wale" gine jate hain, aur har row neeche
  likhi jaanch se guzarti hai.
- Frames ke labels aap ke likhe hue "human" labels hain; kisi bhi training se pehle aap (ya jise aap batayein) in rows ka
  ek hissa khud parhta hai.
- Ye frames kabhi Test A, kabhi reserve R, aur kabhi dev set mein nahi jayenge. Test A ke 500 jumle, R aur aap ke 70-100 asli
  sawal alag hain aur alag hi rahenge; ek frame se bani rows aur aap ke dev sawal ek hi frame family mein nahi bheeje jayenge.
- Leak check: frames se bani HAR row (chahe woh paise ki entry wali ho, ya sirf rules wali: wada, inkar, shart, sawal, bayan,
  CLARIFY; aur jodi wali rows bhi) sealed Test A, reserve R aur dev sets se muqabla ki jaati hai (jumla milta-julta ho to row hata
  di jaati hai). Ye muqabla aap ke PC par chalta hai, aur jab tak ye na chale koi row training mein nahi jati. Paise ki entry
  wali rows ka muqabla ek hi tayyar command se hota hai, baqi rows ka doosre check se; dono ke naam appendix mein hain.
- Situation ka muqabla: har row ke saath uski "situation" ka chhota naam (jaise "owing-statement") hota hai, jumla nahi. Aap
  sealed 50 situations ke naamon se in naamon ka muqabla apne PC par karte hain; jo situation imtihan se milti ho wo nikal
  di jati hai. Ye muqabla jumlon ki jaanch se alag hai kyunke wahi situation alag lafzon mein bhi aa sakti hai.
- Form wapas aane par Claude kuch bhi "theek" nahi karega jo label ko badle: sirf spelling ka farq aur Devanagari/Urdu se Roman
  Urdu. Kisi label ya khane mein ghalti ho to wo row aap ko wapas jati hai.
- Koi asli naam, phone number ya sealed-jumle jaisa nikla to row hata di jati hai (aur Claude aap ko batata hai).

---

## Appendix (technical notes; NOT for pasting into any outside AI tool)

The paths below carry an internal name and the names of internal files. Do not paste this appendix, or any file named in it,
into an outside AI tool or send it to anyone outside the project.

Tags: [V: file] = read in that file of the repo on 1 Dec 2026. [A] = assumption (a design choice, not measured).

- What this is: the "K1 human frames" row of `docs/archive/training-data-plan-p1-30nov2026.md` section 2 (40 frames: 30 Roman Urdu, 10
  English, each with its labels), made concrete. Pilot meanings are option A (D27, `docs/decisions-01dec2026.md`): entry_gave,
  entry_got, to_get, to_give plus the field `transaction_status` [V: docs/archive/pilot-payment-intent-scope-01dec2026.md section 2].
  Decision D36 (same file) settles: to_get/to_give are READ questions (status QUESTION); an owing statement is meaning `none`
  with status FUTURE; K2 rows are `claude-input` with `label=owner`; the cap is min(60, 5 percent of the cell).
- Code mapping (the loader refuses any other code): GAYE -> `entry_gave`, MILE -> `entry_got`, LENE -> `to_get`, DENE -> `to_give`,
  KOI NAHI -> `none`, PATA NAHI -> `?` (ambiguity OTHER); DUKAAN -> SHOP, PARTY -> PARTY, KOI NAHI -> NONE, PATA NAHI -> `?`
  (PAYER_PAYEE); HUA -> DONE, HOGA -> FUTURE, NAHI HUA -> NEGATED, AGAR -> CONDITIONAL, SAWAL -> QUESTION, PATA NAHI -> UNSTATED
  (STATUS). Sources: `docs/label-schema-30nov2026.md` section 1 (rules 1 and 3: a second currency and two persons are CLARIFY;
  `ambiguity` values NONE / PAYER_PAYEE / PERSON / AMOUNT / STATUS / CURRENCY / OTHER), `docs/hudhud-label-map.tsv`,
  `docs/hudhud-annotation-guide.md` section 2 (a named person's balance is `party_balance`, not TO_GIVE).
- Relabel rules behind "ne" and "ko": D34 rules 1 and 2 (`docs/decisions-01dec2026.md`, `docs/relabel-rule-readout-01dec2026.md`).
  D34 rule 5 ("lena hai / dena hai") is read with D36a: it relabels the bank's READ questions, not owing statements.
- Rights and tags: every frame is "owner-written" in the plan's words, rights row RS-35 (K1 own) [A: RS-35 and RS-36 are named in
  the plan but are not yet in `docs/hudhud-rights-register.tsv`, which ends at RS-34 on 1 Dec 2026 [V]; the rows are added when
  the frames arrive]. The cycle's allowed sources have no `owner-written` tag [V: scripts/hudhud_cycle.py `SOURCES`], so the rows
  K2 builds carry source `claude-input`, class `k2:<frame_id>;label=owner` (D36b).
- Generator design: `docs/archive/k2-generator-design-01dec2026.md` (frames file columns, caps, pairs, tests, TODOs).
- Leak-check commands, on the owner's PC with the protected folders outside the repository: the bank rows and their pair rows
  go through `scripts/hudhud_cycle.sh --additions <file> --sealed <dir> --reserve <dir> [--generative <dir>]` (never the bare
  `hudhud_cycle.py gate`: only the script runs the D25 ledger); the non-bank rows (KOI NAHI and CLARIFY) go through
  `scripts/hudhud_claude_input_ledger.py --check --additions <non-bank file> --sealed <dir> --reserve <dir>`, plus the
  generator's own check against the heldout, owner and review sets (K2 design section 4b). The character 3-gram rule, Jaccard
  >= 0.80, with names, goods and numbers masked, is D26.
- Why the examples are compared with the exam: the 50 exam situations were chosen by Claude on the owner's word (plan section 2,
  firewall item 1), so Claude cannot say its own example is far from them; the examples are invented, and the same leak check
  that covers every other row compares them with the exam before any use.
