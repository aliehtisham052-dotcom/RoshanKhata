package com.innovation313.roshankhata.data

/**
 * What the phone's ear makes of "khata" (31 Dec 2026, BC-3952). The owner said "Aslam ka khata batao"; the recogniser wrote "خطہ" (a region),
 * and he was told of instalments. The word is Hudhud's most asked one and has many neighbours in every script: خطہ, خطا, خط, کاتا, खता, कथा.
 * It is put right only where nothing else can stand: after "ka" (or alone before "open", "show"), with nothing after it but the asking, and
 * never where it is a word of a name in the book. What is said on the card stays as it was heard.
 */
internal object HudhudHeard {

    private fun set(words: String) = words.split(' ').map { VoiceQuestion.normalise(it) }.toSet()

    /** Neighbours of "khata", and of "khate" (after "ke"). */
    private val KHATA by lazy { set("خطہ خطّہ خطا خاطہ خاتہ خاتا خط کھتا کھتہ کھٹا کھاٹا کاتا کاتہ کٹا کتھا khatta khat khaat khatah kata kaata katha खता खत्ता खत कथा काता खाटा खट्टा") }
    private val KHATE by lazy { set("خطے خاتے کاتے کھتے khatte kate खते काते") }
    /** So unlike any other thing to be opened that it needs no "ka" before it. */
    private val ALONE by lazy { set("خطہ خاطہ خاتہ khatta खता खत्ता") }
    private val OF by lazy { set("کا ka kaa का") }
    private val OF_MANY by lazy { set("کے ke kay के") }
    private val ASKS by lazy {
        set(
            "بتاؤ بتا بتائیں بتائیے بتائے بتانا بتادو دکھاؤ دکھا دکھائیں دکھائیے دکھانا دکھادو کھولو کھول کھولیں کھولنا کھولیے دو دیں دیجیے دے ذرا مجھے پلیز بھائی یار جی ہدہد چیک کرو کریں کر " +
                "کیا کتنا ہے چاہیے دیکھو دیکھنا دیکھیں " +
                "batao bata bataen batayen bataiye batana dikhao dikha dikhaen dikhayen dikhana kholo khol kholen kholna do den dijiye zara mujhe please plz bhai yaar ji hudhud check karo karen kar kya kitna hai chahiye dekho dekhna " +
                "बताओ बता बताइए बताएं बताना दिखाओ दिखा दिखाइए दिखाएं दिखाना खोलो खोल खोलें खोलना दो दें दीजिए ज़रा जरा मुझे प्लीज भाई यार जी चेक करो करें कर क्या कितना है चाहिए देखो देखना"
        )
    }
    private val OPENS by lazy { set("کھولو کھول کھولیں کھولنا دکھاؤ دکھا دکھائیں kholo khol kholen dikhao dikha खोलो खोल खोलें दिखाओ दिखा") }

    /** [heard] with "khata" in it where the ear wrote its neighbour; else [heard] as it is. [named]: a word of a name in the book. */
    fun book(heard: String, named: (String) -> Boolean): String {
        val raw = heard.split(' ').filter { it.isNotBlank() }
        if (raw.size !in 2..MOST) return heard
        val said = raw.map { VoiceQuestion.normalise(it) }
        val i = said.indexOfLast { it in KHATA || it in KHATE }
        if (i < 0 || (i + 1 until said.size).any { said[it] !in ASKS && said[it].isNotEmpty() }) return heard
        val before = said.getOrNull(i - 1)
        val many = said[i] in KHATE && before in OF_MANY
        val one = said[i] in KHATA && (before in OF || i == 0 && said[i] in ALONE && said[1] in OPENS)
        if (!many && !one || named(said[i])) return heard
        val script = raw[i].first { it.isLetter() }
        val word = when (script) {
            in '\u0900'..'\u097F' -> if (many) "खाते" else "खाता"
            in '\u0600'..'\u06FF' -> if (many) "کھاتے" else "کھاتہ"
            else -> if (many) "khate" else "khata"
        }
        return (raw.take(i) + word + raw.drop(i + 1)).joinToString(" ")
    }

    /** "Khata", "hisab", "baqaya" and what the ear makes of the last two. */
    private val ACCOUNT by lazy {
        KHATA + set(
            "کھاتہ کھاتا حساب حصاب اساب حساپ بقایا بقیہ بقایہ بکایا بکایہ باقیہ بیلنس khata khaata khatah hisab hisaab hisap baqaya baqaaya baqia baqiya bakaya balance " +
                "खाता हिसाब हिसाप बकाया बकिया बाकिया बैलेंस"
        )
    }
    private val GREETS by lazy { set("السلام علیکم سلام assalam assalamualaikum alaikum salam salaam hello hi hey ہیلو सलाम हेलो") }
    private val NO_MAN by lazy { set("خرچ خرچہ خرچے منافع نفع نقصان سیل فروخت بکری خرید kharch kharcha kharche munafa nafa nuqsan sale sales bikri khareed खर्च खर्चा खर्चे मुनाफा नफा नुकसान बिक्री " +
            "اللہ الله خدا رب قیامت آخرت قبر نبی رسول قرآن allah khuda rab qayamat akhirat qabar nabi rasool quran अल्लाह खुदा रब क़यामत कयामत क़ुरान कुरान") }

    /**
     * Whose account is asked for in "<somebody> ka khata batao" and nothing more, as he was said (one or two words); null: another
     * sentence, or a word [known] to be something else ("dukan ka hisab", "aaj ka hisab").
     */
    fun whose(heard: String, known: (String) -> Boolean): String? {
        val raw = heard.split(' ').filter { it.isNotBlank() }
        if (raw.size !in 3..MOST) return null
        val said = raw.map { VoiceQuestion.normalise(it) }
        val i = said.indexOfFirst { it in OF }
        if (i < 1 || i + 1 >= said.size || said[i + 1] !in ACCOUNT || (i + 2 until said.size).any { said[it] !in ASKS && said[it].isNotEmpty() }) return null
        val from = (0 until i).firstOrNull { said[it] !in ASKS && said[it] !in GREETS } ?: return null
        val who = said.subList(from, i)
        if (who.size > 2 || who.any { it.length < 3 || it in NO_MAN || it in ASKS || it.any(Char::isDigit) || known(it) }) return null
        return raw.subList(from, i).joinToString(" ")
    }

    private const val MOST = 12
}
