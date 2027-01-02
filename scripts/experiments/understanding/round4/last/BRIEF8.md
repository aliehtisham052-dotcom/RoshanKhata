# Writing brief, final training (2 Jan 2027)
Read OLD_WRITE.md (general manner, both file formats), FIELDS2.md (field rules), CARDS_FULL.md (every page, idea, kind of talk, outside matter), NEWPAGES.txt.
Write yourself what a shopkeeper SAYS: many different people, moods, dialects, bad spelling, a few words misheard by speech recognition. No templates, no two rows from one mould, no scene translated across languages. Invented names, no {slots}, no phone numbers. Do not open /home/claude/exam_sealed or any folder called exam or probe.

## File A -> free/<lang>.tsv, 4 columns: lang, sentence, card id, tone
- Each id in NEWPAGES.txt: 5 rows (ur-Latn 12).
- Every other id in CARDS_LIST.md: 1 row (ur-Latn 3). Say the NEED or the idea without the card's own words in at least two rows of three.
- Cards that lie close to each other (reports against insights, lapsed customers against ageing, lock against staff, joke against poem, tired against bad news, K2xx profit words, K9xx paper words): word the sentence so that only the right card fits.

## File B -> dia/<lang>.tsv, 13 columns: lang, prev, bot, now, act, tone, door, about, want, pick, side, not, when
150 rows (ur-Latn 400). Shares in 150: no_but 45, change 40, pick 22, yes 12, new 12, more 7, no 5, again 4, stop 3.
- no_but: many shapes: "nahi, X", "yeh nahi bhai, X", X alone after a wrong guess with only an angry word, short forms that take the rest from prev ("nahi, pichle mahine ka", "nahi, jo mujhe dene hain"). Also no_but that leads to a help page or a business word (door help/term/talk, rest none/no).
- change: another person, another item, another period, other side, most/least, another subject, count instead of amount, who instead of how much, "who did not". Fields = the complete NEW meaning.
- pick: bot offers 2 or 3 choices in words; he answers by order, by a word of the choice, by half a word, by "woh naqad wala", "aakhri wala", "dono nahi, pehla". Fields = the chosen meaning.
- yes: bot guesses or offers; fields = the offered meaning.
bot lines: answers, guesses, choices and offers, in the same language.
Before finishing run a small check: columns, allowed values, known card ids, no duplicates; fix what fails. Append to the files in pieces of about 150 rows.
