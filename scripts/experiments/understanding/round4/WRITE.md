# Writing brief, last training of a shop-ledger assistant (1 Jan 2027)
A shopkeeper (Pakistan first, also 8 other languages) talks to the assistant inside his ledger app. You write what HE says. Natural speech of many
different people: old, young, hurried, half-literate, polite, rude; dialects; a few sentences misheard by speech recognition. No two rows from one mould.
Invented names, items, companies. No {slots}. Never copy a card's own words: say it as a person who does not know the official word would.
The same scene must not be translated across languages: think afresh in each language.

## File A: single sentences that are NOT about his records -> free/<lang>.tsv
4 columns: lang, sentence, card id, tone.  Card ids are in CARDS_LIST.md (help: how/where/what of the app; term: meaning of a business idea; talk; outside).
Per language: every help id 2 rows, every term id 1 row (30 of them 2), every talk id 3 rows, every outside id 3 rows. About 330 rows per language.
Help rows describe the NEED ("phone kho gaya to hisaab ka kya hoga"), not only the feature's name.
Term rows: half ask the word itself, half describe the idea without the word ("bech kar jo bachta hai lagat nikal kar, usay kya kehte hain").

## File B: turns inside a talk -> dia/<lang>.tsv
13 columns: lang, prev (his earlier question), bot (the assistant's last line), now (what he says now), act, tone, then door, about, want, pick, side, not, when (FIELDS2.md values).
act:
- new: a fresh question that stands alone, though a talk was on (fields = the new question)
- yes: accepts what the bot offered or guessed ("haan", "ji yehi", "bilkul", "hmm wohi") (fields = the offered meaning)
- no: only rejects ("nahi", "yeh nahi", "ghalat") (fields: door=talk, rest none/no)
- no_but: rejects AND says what he meant ("nahi yaar, aakhri wasooli pooch raha tha") (fields = what he meant, complete, taking from prev what he left unsaid)
- change: a follow-up that changes one part and keeps the rest ("aur Rashid ka?", "pichle mahine?", "aur jo dene hain?", "sab se zyada kis ne?") (fields = the complete new meaning)
- more: wants the last answer explained, the reason, details, an example ("kaise?", "tafseel", "yeh kyun?") (fields = prev's meaning)
- pick: chooses from offered choices ("pehla wala", "doosra", "naqad wala") (fields = the chosen meaning)
- again: say it again, did not hear (fields = prev's meaning)
- stop: drop it, leave it, later (fields: door=talk, rest none/no)
bot lines are of every kind: an answer ("Aslam ke zimme 12,500 hain."), a guess ("Kya aap Aslam ka baqaya pooch rahe hain?"), a choice ("Baqaya, ya aakhri wasooli?"), an offer.
Per language 120 rows: change 32, no_but 26, new 14, yes 12, no 9, more 9, pick 8, again 5, stop 5. Angry tone in at least 20 of them.
prev and bot in the same language as now. Cover all 18 subjects of FIELDS2, both money directions, and every "when" value.

tone (both files): calm | angry | sad | happy | hurry. Only when it is really heard in the words; else calm.
