# Trace: casual sentence -> party lookup (1 Dec 2026, read-only, static; nothing was run)

Base: shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/Hudhud.kt (H), ui/NameSearch.kt (NS).
Callers: phone HudhudSheet.kt:740 passes the recogniser's candidate LIST; Windows HudhudPane.kt:452 one sentence.

## Route of "kya baat hai yaar, theek ho"
1. words() -> kya baat hai yaar theek ho. understand (H:506) -> readAll -> understandRead (H:1109) -> byRules (H:2441), then decide (H:1859) with the sense.
2. Early strict readers (Knowledge, Story, Why, Advice, Everyday, Look) need every word their own: "baat" fails them.
3. talk(whole=true) H:2501 -> H:2907. HOW_ARE_YOU (H:4957) has no "theek ho"/"kya baat hai"; PRAISE (H:5015) has "wah" but not "kya baat hai"; FINE ("theek") is whole-only (H:4917) and whole needs EVERY word in talk/STOP/FILLER/GREETING (H:2928). "baat" is in none -> null.
4. ADDRESS H:2505-2508 needs every word vocative/quiet -> "baat","theek" fail.
5. NAMES BEFORE LOOSE TALK: whoIsNamed H:2542 runs; loose talk is only at H:2656, after the named branch returns Ask.Parties at H:2633.
6. whoIsNamed H:4036: plain = namedIn(soft=false) over left words (H:5169-5173: len>=3, not STOP/INTENT/hard/QUIET/VOCATIVE, not shortOrdinaryPrefix) -> "baat","theek". soft count H:4041 = soft words + 1 if any CALLS_AS_NAMES word ("yaar" is one, H:5233). If plain empty, loose = namedIn(soft=true) lets "yaar" in (H:5172). Give-way to a shop question only if soft<2 AND book(m) != null (H:4045-4047): small talk has no shop reading -> loose is returned.
7. Match: resolveNames H:4308 -> NS.confidentMatch (NS:~584, CLEARLY_AHEAD 1.35) else nearBest (H:4317, NEAR_BEST 0.6, max 5). Strong hit = exact folded word, or a name part that BEGINS with the said word on >=3 letters (NS strongWord/wordScore, MIN_OVERLAP 3, STRONG 80). fold("yaar")="yar" == part of "Yar Muhammad". Adjacent said words are also joined.
8. decide H:1923-1948: rules named someone -> sense may turn it into talk only at p >= SENSE_CERTAIN 0.92 (H:1946, H:1765); otherwise Parties stands.
=> In a book with Yar/Jan/Dost/Din/Khair Muhammad this sentence opens that customer. ASSUMPTION: the owner's "Mohammad" is such a compound name (not checked: his book is personal). No path found by which these words alone reach a bare "Mohammad"/"Muhammad" (fold "muhamad"; none of yar/bat/tik is a prefix or exact).

## The class (decision points)
A. Friendly word that is also a name part (CALLS_AS_NAMES H:5231: dost, yar, yaar, jan, jaan, sahib, sahab, ustad, pyare, huzoor + Urdu/Hindi/Bengali) + ANY extra ordinary word -> loose name (H:4041-4053, 5172). Guards: whole talk H:2501/2928, ADDRESS H:2505, shop give-way H:4045. Tests: HudhudNameWordsTest (yaar aaj ki sale batao; bhai jaan; jaan ka number). UNCOVERED: small talk with an extra word in a callers book.
B. Soft name words (HudhudMind.kt:350 SOFT: khair, din, bacha, kam, chand, malik, seth...) in small talk: "sab khair hai yaar" -> khair soft + yaar => soft=2, give-way skipped (H:4045 soft<2). "bacha kaise hai" -> HOW_ARE_YOU found but "bacha" breaks whole -> Bacha Khan. UNCOVERED.
C. Any plain unknown word >=3 letters is a name prefix candidate (H:5169-5173 -> NS). shortOrdinaryPrefix (H:3994) guards only Latin words <=4 letters the sense bank taught; a 5+ letter casual word ("theek"->"tik", "khush"->"kus" = Khushi Muhammad) is unguarded. foldBlocked (H:3999) guards bank words only in non-Latin script (the Hindi "बात"->Butt case, H:4555 note). UNCOVERED for Latin 5+ letters.
D. Phrase gaps: "theek ho", "kya baat hai", "kya scene hai", "sab khair", "kaisa chal raha" missing from HOW_ARE_YOU/PRAISE (H:4957, 5015) - sense bank has "tum theek ho"/"wah kya baat hai" (bank.tsv:1056,1111) but cannot outvote a name below 0.92.
E. Order: loose talk/greeting H:2656-2660 after the name branch H:2590-2635. By design, no guard.
F. Phone candidate loop H:506-519: a Guessed/DidYouMean first guess (sense 0.30-0.60 small talk, H:2080-2083) is SKIPPED for any later candidate with a known reading - a misheard alternative containing a name wins. HudhudTest:102 covers only Unknown->next. UNCOVERED.
G. Carry: followUp H:3798-3805 and decide `carried` H:1931 treat the previous answer's party as named when the sentence has a bare facet word. ASSUMPTION (not run): whether "theek hai, aur?" after a customer's answer reads a facet.
Covered: "Hudhud kya haal hai yaar" (HudhudTest:198), "main theek hoon" (HudhudTest:210), "kaise ho yaar" (review_d.tsv:112), asksBook("yaar") false (HudhudCourtesyTest:111).

## Proposed regression sentences (invented; host HudhudNameWordsTest, book = callers + Khair Muhammad, Din Muhammad, Jan Muhammad, Bacha Khan, Khushi Muhammad)
Each must be Ask.Chat and never Parties/Person:
1 kya baat hai yaar, theek ho -> HOW_ARE_YOU
2 yaar theek ho? -> HOW_ARE_YOU
3 tum theek ho jaan -> HOW_ARE_YOU
4 sab khair hai yaar -> HOW_ARE_YOU
5 aur dost, kya scene hai -> HOW_ARE_YOU
6 dost sab kaisa chal raha hai -> HOW_ARE_YOU
7 wah yaar kya baat hai -> PRAISE
8 khush raho yaar -> any Chat (THANKS/PRAISE), not Khushi Muhammad
9 yaar bas theek hoon -> FINE
10 jaan theek ho? kya haal hai -> HOW_ARE_YOU
11 क्या बात है यार, ठीक हो -> HOW_ARE_YOU (hi)
12 کیا بات ہے یار، ٹھیک ہو -> HOW_ARE_YOU (ur)
13 sahib ji kya baat hai, sab theek -> HOW_ARE_YOU
14 ustad kya haal chaal, theek thaak? -> HOW_ARE_YOU
Controls (must stay the man): Yar Muhammad ka number -> phone(Yar); yaar Khair Muhammad ka hisaab -> account(Khair); yaar number batao -> phone(3) (existing).
HudhudTest (multi-candidate): understand(listOf("kya baat hai yaar theek ho", "kya baat hai Yar Muhammad theek ho")) -> first sentence, Chat(HOW_ARE_YOU).
HudhudDialogue/HudhudTest (carry): before = Parties(Yar Muhammad) then "theek hai yaar" -> Chat(FINE).
