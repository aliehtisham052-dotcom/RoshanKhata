# Relabel rule: the owner's 5-minute readout (Roman Urdu, 1 Dec 2026)

Ye wo rule hai jo `scripts/hudhud_bank_relabel_check.py` chalata hai. Ye Claude ne likha hai aur Claude ke likhe bank ko dekhta hai, is liye
iski raye ko "saboot" na samjhein. Aap ko sirf ye dekhna hai ke neeche likhi baatein dukaan ki asli zabaan ke mutabiq hain ya nahi.
Aap ka jawab ("haan, ye rule theek hai" ya "ye line ghalat hai") hi D25 ke liye "rule ya insaan" wali bunyaad banta hai.

## Chaar labels aur rule ka matlab (misaal ke saath)

| Label | Matlab | Rule kab kehta hai | Misaal (naam: xname, raqam: num) |
|---|---|---|---|
| entry_gave | Dukaan ne diya ya udhaar chadhaya (gahak ka qarz barha) | "xname ko ... diye", "main ne ... diye", "xname ne udhaar liya", "xname le gaya", "udhaar likh do" | "Ali ko 500 diye", "Ali ne 500 udhaar liya" |
| entry_got | Dukaan ko mila (wasooli) | "xname ne ... diye / jama / wapas / adaigi", "xname se ... mile", "wasool", "mil gaye" | "Ali ne 500 diye", "Ali se 500 mile" |
| to_get | Dukaan ko lena hai (sab ka hisaab) | "lena", "wasool", "baqi", "mujhe dena hai logon ne", "customers ka udhaar" | "market se kitna lena hai" |
| to_give | Dukaan ko dena hai | "dena", "payable", "main ne dena", "suppliers ka", "zimme" | "suppliers ko kitna dena hai" |

Ek khaas nuqta: **"Ali ne 500 diye" = Ali ne dukaan ko diye = entry_got** (guide section 2, badla nahi gaya). Magar **"Ali ko 500 diye" = dukaan ne
Ali ko diye = entry_gave**. Sirf "ne" aur "ko" ka farq hai. Agar aap ki zabaan mein ye ulta ho to rule ghalat hai.

## Is ke nateejay (bank ki 182 rows, ur-Latn aur en)

- 179 AGREE, 0 DISAGREE, 3 ABSTAIN (rule ne koi raye nahi di). Rule ye rows dekh kar likha gaya tha, is liye ye figure zyada acha hai.
- Nayi 28 jumlon (jo Claude ne baad mein likhe) par: 15 AGREE, 1 DISAGREE, 12 ABSTAIN. Yani rule sahi hai jahan bolta hai, magar bohat kuch nahi bolta.

## Aap ke liye 6 sawal (har aik ka jawab "haan" ya "ghalat: ...")

1. "ne" wali jumle mein doing wala "xname" kam karne wala hai (xname ne diye = xname ne dukaan ko diye). Theek?
2. "ko" wali jumle mein dukaan ne diya (xname ko diye). Theek?
3. "udhaar/qarz/baqi" ke saath "liya" = gahak ne liya, yani entry_gave. Theek?
4. "wasool/wusool/adaigi/jama" = dukaan ko mila. Theek?
5. "lena hai", "milna hai" = to_get; "dena hai", "payable" = to_give. Theek?
6. Aise bol-chaal ke kuch alfaaz jo dukaan par chalte hain aur yahan nahi (misaal: "hisaab kar diya", "cut gaya", "baaqi nikal"): aap bata dein, main jod dunga.

Jab tak ye 6 jawab nahi aate, bank ki paise wali rows pilot ke pool mein nahi aayengi (D25, docs/bank-relabel-check-01dec2026.md section 8).
