# Test A: aap ka hissa (owner form), 50 card x 2 jumle = 100 jumle, 9 Dec 2026

Status: FORM, khali, bharne ke liye. Is file mein koi jumla nahi hai. Ye faisla D24 (Test A ka layout 50 x 10) aur
`docs/test-a-quota-and-evaluator-30nov2026.md` section A (owner = 100 jumle, sab ur-Latn, yani Roman Urdu; English 0) se aaya hai.
Jumle bharne ka waqt: 60 se 90 minute (50 card, har card ke 2 jumle, har jumla 5 se 10 lafz).

## 1. Pehle ye parh lein (qaide)

1. **Sirf banaye hue naam.** Koi asli aadmi, asli dukaan, asli phone number, asli raqam ya asli khata na likhein. Naam ki misaal: Falan Khan, Zaid Sahib, Baji Rukhsana: jo naam dil mein aaye, bas wo asli kisi jaanne wale ka na ho.
2. **Aise likhein jaise dukaandar bolta hai.** Seedhi, chhoti, rozmarra ki zubaan; Roman Urdu (Urdu lafz English huroof mein). Kitabi ya sarkari zubaan nahi.
3. **Har card ke 2 jumle alag alag andaaz ke hon**: ek doosre ki copy ya sirf ek lafz ka farq nahi. Jumla sawal, bayan, inkar, wada ya shart, kuch bhi ho sakta hai, jo us halat mein koi dukaandar bol sakta hai.
4. **Kisi bhi chat ya AI mein paste na karein.** Na Claude ko, na ChatGPT ko, na Gemini ko, na kisi aur ko. Ye file offline rehti hai, kuch kahin bheja nahi jata, Claude ye jumle kabhi nahi dekhta.
5. **Ye jumle app ke chatbot ke saamne aaye hi nahi hone chahiye.** Pehle chatbot se pooch kar mat likhein, aur likhne ke baad bhi usse test na karein: wo imtihan ki saaf-pak safaai kharab kar deta hai.
6. Jis card ka matlab samajh na aaye, usay chhor kar aage badhein; aakhir mein wapas aayein. Zabardasti ka jumla na likhein; us card ke neeche likh dein `SKIP`, aur Claude ko sirf itna batayein ke kitne skip hue.

## 2. Card ki halat (hint) kahan se aayegi

Ye 50 cards (halaton) ki list aap ke paas **private sealed file** mein hai (`test-a-situations-50.tsv`, repository ke bahar, aap ke laptop par).
Wo list yahan public docs mein nahi hai, is liye is form mein card sirf **number 1 se 50** hain. Har card ke neeche "Halat:" ki ek khali line hai:
apni private file se us number ki halat wahan khud copy karein (sirf apne laptop par, offline). Agar copy karne ka waqt na ho to bina hint ke bhi likh sakte hain: halat ka number yaad rakhein.

Hint ki misaal (shakal dikhane ke liye, koi asli card nahi): "Halat: koi cheez udhaar li gayi, paise abhi nahi diye." Aap ke card ki halat aap ki file se aayegi.

## 3. File kaise save karein

1. Is form ko apne laptop par kisi **repository ke bahar wale** folder mein copy karein (misaal: `Documents\private\`). Repository public hai, is liye bhari hui file us ke andar kabhi na rakhein.
2. Ek plain text file banayein jis ka naam ho `owner_hissa.txt` (Notepad mein, UTF-8). Neeche ka form usi mein bharein.
3. Har card ke neeche **2 jumle, 2 alag lines mein**. Jumle ke aage number, label ya quote na lagayein.
4. Bharne ke baad file kahin upload, email, WhatsApp ya cloud sync na karein. Backup sirf apni USB par.

## 4. Bhari hui file seal kaise hogi (baad mein)

1. Aap Claude ko sirf ye batayein: "100 jumle ho gaye, N skip". Jumle ya file nahi bhejni.
2. File ko Test A ki table (500 rows) mein jodne ke liye ek chhoti script chahiye jo aap ke apne laptop par chale: wo `owner_hissa.txt` ko card number 1-50, `source=owner`, `language=ur-Latn`, `script=Latn` ke saath tsv mein badalti hai aur sirf ginti chhapti hai. **Repository mein aisi script abhi nahi hai: Claude usay tayyar karega**, aap khud apne laptop par chalayenge.
3. Tsv ban jaye to aap khud ye do check apne laptop par chalayenge (sirf ginti aati hai, koi jumla nahi):
   - `python3 -I scripts/hudhud_testa_eval.py --seal-check <aap ki file>`
   - `python3 -I scripts/hudhud_sets.py --check --sealed <aap ka folder> --near-strict`
4. Label ke khane (matlab, kis ne diya, raqam) aap hi bharenge, apne laptop par; Claude koi label nahi likhta aur jumle nahi dekhta. (ASSUMPTION: label ka alag, baad ka round hoga; us ka form alag hoga.)
5. Phir file ka SHA-256 decision log mein likha jata hai, file encrypted archive mein (7-Zip, AES-256, passphrase sirf aap ko maloom) jati hai, ek backup alag USB par; Test A sirf G1 par ek baar khulta hai (D32).

## 5. Form (50 card, har card ke 2 khali lines)

### Card 1 / 50
Halat: ______________________________
1. 
2. 

### Card 2 / 50
Halat: ______________________________
1. 
2. 

### Card 3 / 50
Halat: ______________________________
1. 
2. 

### Card 4 / 50
Halat: ______________________________
1. 
2. 

### Card 5 / 50
Halat: ______________________________
1. 
2. 

### Card 6 / 50
Halat: ______________________________
1. 
2. 

### Card 7 / 50
Halat: ______________________________
1. 
2. 

### Card 8 / 50
Halat: ______________________________
1. 
2. 

### Card 9 / 50
Halat: ______________________________
1. 
2. 

### Card 10 / 50
Halat: ______________________________
1. 
2. 

### Card 11 / 50
Halat: ______________________________
1. 
2. 

### Card 12 / 50
Halat: ______________________________
1. 
2. 

### Card 13 / 50
Halat: ______________________________
1. 
2. 

### Card 14 / 50
Halat: ______________________________
1. 
2. 

### Card 15 / 50
Halat: ______________________________
1. 
2. 

### Card 16 / 50
Halat: ______________________________
1. 
2. 

### Card 17 / 50
Halat: ______________________________
1. 
2. 

### Card 18 / 50
Halat: ______________________________
1. 
2. 

### Card 19 / 50
Halat: ______________________________
1. 
2. 

### Card 20 / 50
Halat: ______________________________
1. 
2. 

### Card 21 / 50
Halat: ______________________________
1. 
2. 

### Card 22 / 50
Halat: ______________________________
1. 
2. 

### Card 23 / 50
Halat: ______________________________
1. 
2. 

### Card 24 / 50
Halat: ______________________________
1. 
2. 

### Card 25 / 50
Halat: ______________________________
1. 
2. 

### Card 26 / 50
Halat: ______________________________
1. 
2. 

### Card 27 / 50
Halat: ______________________________
1. 
2. 

### Card 28 / 50
Halat: ______________________________
1. 
2. 

### Card 29 / 50
Halat: ______________________________
1. 
2. 

### Card 30 / 50
Halat: ______________________________
1. 
2. 

### Card 31 / 50
Halat: ______________________________
1. 
2. 

### Card 32 / 50
Halat: ______________________________
1. 
2. 

### Card 33 / 50
Halat: ______________________________
1. 
2. 

### Card 34 / 50
Halat: ______________________________
1. 
2. 

### Card 35 / 50
Halat: ______________________________
1. 
2. 

### Card 36 / 50
Halat: ______________________________
1. 
2. 

### Card 37 / 50
Halat: ______________________________
1. 
2. 

### Card 38 / 50
Halat: ______________________________
1. 
2. 

### Card 39 / 50
Halat: ______________________________
1. 
2. 

### Card 40 / 50
Halat: ______________________________
1. 
2. 

### Card 41 / 50
Halat: ______________________________
1. 
2. 

### Card 42 / 50
Halat: ______________________________
1. 
2. 

### Card 43 / 50
Halat: ______________________________
1. 
2. 

### Card 44 / 50
Halat: ______________________________
1. 
2. 

### Card 45 / 50
Halat: ______________________________
1. 
2. 

### Card 46 / 50
Halat: ______________________________
1. 
2. 

### Card 47 / 50
Halat: ______________________________
1. 
2. 

### Card 48 / 50
Halat: ______________________________
1. 
2. 

### Card 49 / 50
Halat: ______________________________
1. 
2. 

### Card 50 / 50
Halat: ______________________________
1. 
2. 

## 6. Aakhir mein 5 line ka checklist

- [ ] 100 jumle hain (50 card x 2), har jumla Roman Urdu mein aur sirf banaye hue naam ke saath.
- [ ] Koi asli naam, phone number, raqam, dukaan ya khata nahi; koi jumla kisi AI ya chatbot se pooch kar nahi liya.
- [ ] File `owner_hissa.txt` repository ke bahar hai, kahin paste, upload ya send nahi hui.
- [ ] Claude ko sirf ginti batayi ("100 ho gaye, N skip"), jumle nahi.
- [ ] Backup sirf apni USB par; seal ka script Claude se manga aur khud apne laptop par chalaya.
