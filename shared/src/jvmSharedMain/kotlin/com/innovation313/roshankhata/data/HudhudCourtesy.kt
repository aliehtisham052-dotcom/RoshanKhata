package com.innovation313.roshankhata.data

/**
 * General talk, decided before any name is looked up (23 Dec 2026, BC-2650..BC-2655; the owner said "haan ji, assalam o alaikum" and was
 * shown a list of customers). A real phone's book holds a "Haan Ji", a "Salam", a "Yes" and a "Butt": every reader that looked for a name
 * found one in an ordinary greeting, because a greeting was only a greeting when no word of it was anybody's name.
 *
 * Two rules, both on the WHOLE sentence:
 *  - [read]: the sentence is made of nothing but phrases of talk, laid end to end ("haan ji" + "assalam o alaikum" + "kya haal hai"). It is
 *    that talk, whoever is in the book. One word outside the phrases and this says nothing: "Haan Ji ka balance", "salam Ali",
 *    "shukriya Aziz" and "assalam o alaikum, aaj ki sale batao" are read as they always were.
 *  - [general]: every word is an ordinary word of talk, though the sentence is none of the phrases ("ye kya bol rahe ho"). It is read with
 *    an empty book ([Hudhud.gated]), so no name can capture a word of it. Never a word of the ledger, a figure, a giving or a taking,
 *    and never a word followed by a case mark that a saved name owns ("Khush ka ...").
 *
 * Pure: words in, a reading out; no book, no clock, no store.
 */
internal object HudhudCourtesy {

    /** What a phrase is. The order is the order of answering when a sentence holds several ("thanks, how are you" is "how are you"). */
    private enum class P {
        CLOCK, WHO, ABLE, HEAR_ME, DOING, HOW, QUIET, SLOWER, FASTER, LOUDER, AGAIN, WRONG, SORRY, SCOLD, LOW, THANKS, BYE, WISH, PRAISE, CHAT, FINE,
        MORNING, SALAAM, HELLO, NO, PAUSE, YES, CALL, LITTLE
    }

    /** The longest sentence read: talk is short, and a long one has something else in it. */
    private const val MAX_WORDS = 14

    /** The reading of [ws] (as [Hudhud.norm] writes them) when they are talk and nothing else; null: not wholly talk. */
    fun read(ws: List<String>): Hudhud.Ask? {
        val parts = cover(ws) ?: return null
        val main = parts.filter { it != P.LITTLE }.minByOrNull { it.ordinal } ?: return null
        // A yes, a no, a pause or a calling with a pronoun beside it ("mera bhai", "tum na") says too little to be sure of.
        if (main >= P.NO && P.LITTLE in parts) return null
        // A thanks in front is set aside when more is said after it ("shukriya, assalam o alaikum", "thanks, hello"); behind, it closes the
        // talk and is what was said ("theek hai, shukriya"; HudhudBatchCTest, HudhudReplyMoodWrapTest).
        if (main == P.THANKS) afterThanks(ws)?.let { return it }
        val salaam = P.SALAAM in parts
        fun chat(t: Hudhud.Talk) = Hudhud.Ask.Chat(t, salaam)
        return when (main) {
            P.CLOCK -> Hudhud.Ask.Clock
            P.WHO -> chat(Hudhud.Talk.WHO_ARE_YOU)
            P.ABLE -> Hudhud.Ask.Abilities
            P.HEAR_ME -> chat(Hudhud.Talk.CAN_TALK)
            P.DOING -> chat(Hudhud.Talk.DOING)
            P.HOW -> chat(Hudhud.Talk.HOW_ARE_YOU)
            P.QUIET -> Hudhud.Ask.Voice(Hudhud.VoiceChange.QUIET)
            P.SLOWER -> Hudhud.Ask.Voice(Hudhud.VoiceChange.SLOWER)
            P.FASTER -> Hudhud.Ask.Voice(Hudhud.VoiceChange.FASTER)
            P.LOUDER -> Hudhud.Ask.Voice(Hudhud.VoiceChange.VOLUME)
            P.AGAIN -> Hudhud.Ask.Voice(Hudhud.VoiceChange.AGAIN)
            P.WRONG -> Hudhud.Ask.About(Hudhud.AboutTopic.HEAR_AGAIN)
            P.SORRY -> chat(Hudhud.Talk.SORRY)
            P.SCOLD -> chat(Hudhud.Talk.SCOLD)
            P.LOW -> chat(Hudhud.Talk.LOW)
            P.THANKS -> chat(Hudhud.Talk.THANKS)
            P.BYE -> chat(Hudhud.Talk.BYE)
            P.WISH -> chat(Hudhud.Talk.WISH)
            P.PRAISE -> chat(Hudhud.Talk.PRAISE)
            P.CHAT -> chat(Hudhud.Talk.CHAT)
            P.FINE -> chat(Hudhud.Talk.FINE)
            // The morning's greeting is greeted, and today's account offered, never opened (BC-2912, the owner's yes of 23 Dec 2026);
            // with a salaam, the salaam.
            P.MORNING -> if (salaam) Hudhud.Ask.Salaam else chat(Hudhud.Talk.MORNING)
            P.SALAAM -> Hudhud.Ask.Salaam
            P.HELLO -> Hudhud.Ask.Hello
            // "Theek hai" alone is "all is well", as it always was (HudhudGolden).
            P.YES -> chat(if (ws.filter { cover(listOf(it)) != setOf(P.CALL) } in ALL_WELL) Hudhud.Talk.FINE else Hudhud.Talk.ADDRESS)
            P.NO, P.PAUSE, P.CALL -> chat(Hudhud.Talk.ADDRESS)
            P.LITTLE -> null
        }
    }

    /** Whether [ws] is only a yes, however long ("haan ji theek hai", "yes yes okay"): the answer to a question he asked back. */
    fun yes(ws: List<String>): Boolean = cover(ws)?.let { p -> P.YES in p && p.all { it == P.YES || it == P.CALL } } == true

    /**
     * Whether every word of [ws] is an ordinary word of talk. [carried]: a question stands before it in the talk. [named]: a word somebody of the book is called by; such a word with a case mark
     * after it is his ("khush ka", "dost ne"), and the sentence is not general.
     */
    fun general(ws: List<String>, carried: Boolean, named: (String) -> Boolean): Boolean {
        // "Us ki ..." after an answer about a man is about him.
        if (carried && ws.any { it in POINTING }) return false
        if (ws.size !in 2..MAX_WORDS || ws.any { w -> w !in GENERAL || w.any { it.isDigit() } }) return false
        return ws.indices.none { i -> ws.getOrNull(i + 1) in CASE && ws[i] !in PRONOUN && named(ws[i]) }
    }

    /**
     * One question word with nothing asked ("kya", "kab", "why"): with no answer before it to carry on, the learnt sense took it for the
     * nearest question of the shop (a list of cheques, the low stock).
     */
    fun loneAsk(ws: List<String>): Boolean = ws.size == 1 && ws[0] in LONE

    private val LONE: Set<String> by lazy { words("kya kia kab kyun kyu kyon kaise kaisay kahan kaun kon what when why how who where like کیا کب کیوں کیسے کہاں کون क्या कब क्यों कैसे कहाँ कहां कौन") }

    /**
     * How many words at the head of [ws] only say yes ("haan ji", "yes", "theek hai") before the sentence proper (BC-2653);
     * 0 when none, or when what follows makes a name of them: a case mark or a word of an account ("Haan Ji ka balance", "Haan Ji account").
     */
    fun lead(ws: List<String>): Int {
        for (n in minOf(ws.size - 2, LEAD_MAX) downTo 1) {
            val p = cover(ws.subList(0, n)) ?: continue
            if (p.any { it !in LEAD_PARTS }) continue
            // The yes itself runs on ("theek | hai"): it is no lead of what follows.
            if (cover(ws.subList(0, n + 1))?.all { it in LEAD_PARTS } == true) return 0
            return if (ws[n] in CASE || ws[n] in ACCOUNT) 0 else n
        }
        return 0
    }

    private val BESIDE_THANKS = setOf(P.THANKS, P.CALL, P.LITTLE)
    private val SAID_AFTER = setOf(P.SALAAM, P.HELLO, P.MORNING, P.BYE)

    /**
     * What is said after a thanks that opens [ws]: a greeting, a goodbye or "all is well"; null when nothing is. A yes or what the thanks is
     * for ("shukriya ji", "thanks for your help") belongs to the thanks.
     */
    private fun afterThanks(ws: List<String>): Hudhud.Ask? {
        for (n in ws.size - 1 downTo 1) {
            val head = cover(ws.subList(0, n)) ?: continue
            if (P.THANKS !in head || head.any { it !in BESIDE_THANKS }) continue
            val rest = ws.drop(n)
            if (rest in ALL_WELL || cover(rest)?.any { it in SAID_AFTER } == true) return read(rest)
        }
        return null
    }

    private val ALL_WELL: Set<List<String>> by lazy {
        listOf("theek hai", "theek", "thik hai", "ٹھیک ہے", "ٹھیک", "ठीक है", "ठीक").map { p -> p.split(' ').map(::norm) }.toSet()
    }

    /** "In detail" behind a yes asks nothing by itself. */
    val DETAIL: Set<String> by lazy { words("tafseel tafsil detail details تفصیل विस्तार तफसील तफ़सील") }

    private const val LEAD_MAX = 6
    /** Only a yes: a calling ("ustad payment batao") may be the man asked of, and a greeting in front is the readers' own (HudhudCasualNameTest). */
    private val LEAD_PARTS = setOf(P.YES)
    private val ACCOUNT: Set<String> by lazy {
        words("balance khata khaata hisab hisaab account number phone baqaya udhaar udhar bill بیلنس کھاتہ حساب نمبر فون بقایا ادھار بل बैलेंस खाता हिसाब नंबर फोन बकाया उधार")
    }

    /**
     * A topic no shop's book holds, said with nothing else but ordinary words (BC-2655): the weather, a match, a joke, a story, how far a place
     * is. Never when a case mark ties the word to something else ("Latifa ka ..."), unless that is the topic's own ("cricket ka score").
     */
    fun offTopic(ws: List<String>): Boolean {
        if (ws.size !in 2..MAX_WORDS || ws.none { it in TOPIC } || ws.any { w -> w !in TOPIC && w !in GENERAL && w !in TOPIC_WITH }) return false
        // A capital is a city only beside a land: "working capital kya hai" is the shop's own question.
        if ("capital" in ws && ws.none { it in LAND }) return false
        return ws.indices.none { i -> ws[i] in TOPIC && ws.getOrNull(i + 1) in CASE && ws.getOrNull(i + 2) !in TOPIC }
    }

    /** "2 aur 2 kitne hote hain", "what is 5 and 7": two figures or more joined by "and" or "plus" with only how much they come to; the sum as it is worked out. */
    fun plainSum(ws: List<String>): String? {
        val at = ws.indices.filter { ws[it].isNotEmpty() && ws[it].all { c -> c.isDigit() } }
        if (at.size < 2 || at.size > 6 || ws.size > MAX_WORDS) return null
        val run = ws.subList(at.first(), at.last() + 1)
        if (run.size != at.size * 2 - 1 || run.filterIndexed { i, _ -> i % 2 == 1 }.any { it !in PLUS }) return null
        val rest = ws.subList(0, at.first()) + ws.subList(at.last() + 1, ws.size)
        if (rest.none { it in COMES_TO } || rest.any { it !in COMES_TO && it !in SUM_WITH }) return null
        return run.filterIndexed { i, _ -> i % 2 == 0 }.joinToString(" + ") { n -> n.map { Character.digit(it, 10) }.joinToString("") }
    }
    private val PLUS: Set<String> by lazy { words("aur and plus jama اور جمع और") }
    private val COMES_TO: Set<String> by lazy { words("kitne kitna kitni how what کتنے کتنا कितने कितना") }
    private val SUM_WITH: Set<String> by lazy { words("hote hota hoti hain hai hua hue huay bane bante banta much many is are equals the of ہوتے ہوتا ہیں ہے ہوا ہوئے بنے بنتے होते होता हैं है हुआ हुए बने") }

    private val LAND: Set<String> by lazy { words("pakistan india hindustan china iran turkey america afghanistan bangladesh punjab sindh mulk country countries duniya dunya world") }

    private val TOPIC: Set<String> by lazy {
        words("mausam mosam weather barish baarish rain raining snow toofan aandhi cricket score match team football hockey joke jokes latifa lateefa kahani story stories gana gaana song songs music film movie khabar khabrein news " +
            "shair sher shayari ghazal nazm poem election siyasat politics music youtube facebook google minister president wazir mulk mulkon country countries chand moon suraj sun door far capital recipe biryani shadi shaadi marriage wedding geela geeli gila aasman asman sky neela samundar sea موسم بارش کرکٹ سکور اسکور میچ ٹیم فٹبال ہاکی لطیفہ جوک کہانی گانا فلم خبر خبریں شعر شاعری غزل نظم شادی آسمان سمندر گیلا الیکشن سیاست چاند سورج دور بریانی " +
            "शादी आसमान समंदर गीला मौसम बारिश क्रिकेट स्कोर मैच टीम जोक चुटकुला कहानी गाना फिल्म खबर खबरें समाचार शेर शायरी चुनाव राजनीति चांद चाँद सूरज दूर बिरयानी")
    }
    private val TOPIC_WITH: Set<String> by lazy {
        words("kitna kitni kitne aaj kal parson hogi hoga rahega jeeta jeeti haara won lost win play sing gao banti banta pakti lahore karachi islamabad multan garam thanda کتنا کتنی کتنے آج کل پرسوں ہوگی ہوگا جیتا ہارا لاہور کراچی اسلام آباد ملتان " +
            "बनती कितना कितनी कितने आज कल परसों होगी होगा जीता हारा दिल्ली लाहौर today tomorrow will is far how much many kab kaun kon konsa kaunsa sa si kyun kyu kyon duniya dunya world pani paani water when who why which کب کون سا سی کیوں دنیا پانی कब कौन सा सी क्यों दुनिया पानी sab se bara bari big biggest open prime azam pakistan india world")
    }

    /** The parts of the shortest way to lay [ws] out as phrases end to end, or null when some word is in none. */
    private fun cover(ws: List<String>): Set<P>? {
        if (ws.isEmpty() || ws.size > MAX_WORDS) return null
        // best[i]: the parts that cover the first i words, with the fewest phrases.
        val best = arrayOfNulls<List<P>>(ws.size + 1)
        best[0] = emptyList()
        for (i in ws.indices) {
            val here = best[i] ?: continue
            for (e in PHRASES[ws[i]].orEmpty()) for (end in e.ends(ws, i)) {
                val old = best[end]
                val new = here + e.part
                if (old == null || new.size < old.size || (new.size == old.size && rank(new) < rank(old))) best[end] = new
            }
        }
        return best[ws.size]?.toSet()
    }

    /** Between two layouts of one length, the one with fewer little words. */
    private fun rank(p: List<P>): Int = p.count { it == P.LITTLE }

    /** One phrase: its words in order, each a choice of spellings, some of which may be left out ([free]). */
    private class Entry(val part: P, val words: List<Set<String>>, val free: List<Boolean>) {
        /** Every place the phrase can end when it starts at [from] and takes at least one word there. */
        fun ends(ws: List<String>, from: Int): Set<Int> {
            var at = setOf(from)
            for (k in words.indices) {
                val next = HashSet<Int>()
                for (a in at) {
                    if (free[k]) next += a
                    if (a < ws.size && ws[a] in words[k]) next += a + 1
                }
                if (next.isEmpty()) return next
                at = next
            }
            return at.filterTo(HashSet()) { it > from }
        }
    }

    private fun norm(w: String) = VoiceQuestion.normalise(w)

    /** The phrases, by the words each may start with. "a|b": either word; "(a)": a word that may be left out. */
    private val PHRASES: Map<String, List<Entry>> by lazy {
        val out = HashMap<String, MutableList<Entry>>()
        for ((part, text) in TABLE) for (p in text.split(';', '\n').map { it.trim() }.filter { it.isNotEmpty() }) {
            val tokens = p.split(' ').filter { it.isNotEmpty() }
            val e = Entry(part, tokens.map { t -> t.trim('(', ')').split('|').map(::norm).filter { it.isNotEmpty() && ' ' !in it }.toSet() },
                tokens.map { it.startsWith("(") })
            if (e.free.all { it }) continue
            val firsts = HashSet<String>()
            for (k in e.words.indices) { firsts += e.words[k]; if (!e.free[k]) break }
            for (f in firsts) out.getOrPut(f) { ArrayList() } += e
        }
        out
    }

    /** Tests: a phrase of only optional words would be talk by nothing at all. */
    internal fun looseForTest(): List<String> = TABLE.flatMap { it.second.split(';', '\n') }.map { it.trim() }
        .filter { p -> p.isNotEmpty() && p.split(' ').filter { it.isNotEmpty() }.all { it.startsWith("(") } }

    private const val BE = "hai|he|hy|hain|hen|ho|hoon|hun|hu|ہے|ہیں|ہو|ہوں|है|हैं|हो|हूँ|हूं"
    private const val VERY = "(bohat|bahut|bohot|boht|bht|buhat|bari|bara|bade|itna|itni|kitna|kitne|بہت|بڑی|اتنا|اتنی|बहुत|बड़ी|इतना)"
    /** The same, and it must be said. */
    private const val VERYR = "bohat|bahut|bohot|boht|bht|buhat|bare|bade|kitna|kitne|بہت|کتنا|کتنے|बहुत|बड़े"
    private const val RAH = "raha|rahi|rahe|rha|rhi|rhe|رہا|رہی|رہے|रहा|रही|रहे"
    private const val DO = "karo|karna|kar|karen|karein|kijiye|kijiyega|kr|کرو|کرنا|کر|کریں|کیجیے|کیجئے|करो|करना|कर|कीजिए|करें"
    private const val GIVE = "(do|dein|den|dijiye|دو|دیں|دیجیے|दो|दें|दीजिए)"
    private const val WHAT = "kya|kia|کیا|क्या"
    private const val YOU = "tum|tu|aap|ap|تم|تو|آپ|اپ|तुम|तू|आप"
    private const val YOUR = "tumhara|tumhari|tera|teri|تمہارا|تمہاری|تیرا|तुम्हारा|तुम्हारी|तेरा|आपका|आपकी|apka|apki|aapka|aapki"
    private const val I = "(main|mai|mein|me|میں|मैं|मै)"
    private const val VERY_EN = "(very|so|really|too|quite|a|bit|little|much)"
    private const val IM = "i|im|me"

    private val TABLE: List<Pair<P, String>> = listOf(
        P.LITTLE to """main; mai; mein; mujhe; mujh ko; hum; mera; meri; mere; tum; aap; ap; ab; abhi; aaj; waise; wese; to; bhi; hi; na; phir bhi; zara; bohat; bahut; aur
            میں; مجھے; ہم; میرا; میری; تم; آپ; اپ; اب; ابھی; آج; ویسے; تو; بھی; ہی; نا; ذرا; بہت; اور
            मैं; मुझे; हम; मेरा; मेरी; तुम; आप; अब; अभी; आज; वैसे; तो; भी; ही; ना; ज़रा; बहुत; और
            and; also; too; so; very; now; just; please; plz; pls; my; your; then; today; here; there; again""",
        P.CALL to """bhai; bhaijan; bhaijaan; bhai jaan|jan; bhaiya; yaar; yar; dost; jaan; jan; jani; janab; sir; sahib; sahab; sahib|sahab ji; boss; ustad; ustaad; ustad ji; baji; hudhud
            oye; oy; o; suno; suniye; sunein; dear; (my) dear; (my) friend; brother; (my) brother; bro; buddy; hey hudhud
            بھائی; بھائی جان; یار; دوست; جان; جناب; سر; صاحب; استاد; باجی; ہدہد; سنو; سنیں; سنیے; بھئی
            भाई; भाई जान; यार; दोस्त; जान; जनाब; सर; साहब; हुदहुद; सुनो; सुनिए
            هدهد; ভাই; হুদহুদ; pak; kak; سائين; ادا""",
        P.YES to """haan; han; haa; ha; haan|han|haa ji|jee|g; hanji; haanji; ji; jee; ji|jee haan|han; g; g haan; ok; okay; okey; oke; k; okay fine; acha; achha; accha; acha|achha ji
            (chalo|haan|ji|ok|acha|bilkul) theek|thik|thek hai|he|hy; theek|thik; (chalo) acha|achha $BE; (haan|ji|chalo) sahi|sahih $BE; sahi; (ji) bilkul (theek|sahi) ($BE); achi|achhi baat $BE
            (haan|acha|theek) samajh gaya|gya|gayi|gaye; samajh aa|aagaya|agaya (gaya|gya|gayi); samajh mein aa gaya; (koi) baat|masla|gal nahi|nahin; ho gaya; haan|ji|acha to
            haan|ji|acha bolo|boliye|bolein|batao|bataiye|suno|kaho|kahiye|farmaiye|farmayen|farmao; ji (aap) farmaiye; farmaiye; haan main; hmm acha; durust; durust $BE; manzoor $BE
            ہاں; ہاں جی; جی; جی ہاں; اوکے; اچھا; اچھا جی; (چلو|ہاں|جی|اچھا) ٹھیک ہے; ٹھیک; (ہاں|جی) صحیح ہے; درست ہے; (جی) بالکل (ٹھیک|صحیح) (ہے); اچھی بات ہے; (چلو) اچھا ہے
            (ہاں|اچھا) سمجھ گیا|گئی|گئے; سمجھ آ|آگیا|آگئی (گیا|گئی); کوئی بات|مسئلہ نہیں; ہاں|جی|اچھا بولو|بولیں|بولیے|بتاؤ|بتائیں|فرمائیے|فرمائیں|سنو; جی آپ فرمائیے; ہو گیا; ہاں|جی|اچھا تو
            हाँ; हां; हा; हाँ|हां जी; जी; जी हाँ|हां; ओके; अच्छा; अच्छा जी; (चलो|हाँ|हां|जी|अच्छा) ठीक है; ठीक; सही है; (जी) बिल्कुल|बिलकुल (ठीक|सही) (है); अच्छी बात है
            समझ गया|गई|गए; समझ आ गया|गई; कोई बात नहीं; हाँ|हां|जी बोलो|बोलिए|बताओ; हो गया
            yes; yeah; yep; yup; yes yes; sure; of course; right; all right; alright; correct; fine; that|thats (s|is) fine|right|okay|ok|good|correct; it (is|s) fine|okay|ok|right
            (i) got it; i see; i understand; i understood; understood; no problem; no issue; no worries; cool; okay good; okay|ok|yes tell (me); yes i am (here); carry on; go ahead
            نعم; أجل; حسنا; طيب; تمام; بله; آره; باشه; হ্যাঁ; হ্যাঁ জি; জি; আচ্ছা; ঠিক আছে; ya; iya; baik; baiklah; oke; ها; ها سائين; هائو; ٺيڪ آهي; ٺيڪ""",
        P.NO to """nahi; nahin; nai; nahi|nahin ji; ji nahi|nahin; نہیں; نہیں جی; جی نہیں; नहीं; नही; जी नहीं; no; nope; no no; no sir; না; nothing""",
        P.PAUSE to """hmm; hm; hmmm; umm; um; uh; ah; oh; oho; uff; arey; arre; haye; hain ji; chalo; chalo chalo; ek|1 minute|min|second|sec; (zara) ruko; ruko zara; ruk jao; thehro; lekin; magar; to phir; agar main
            matlab ke; aur wo; wo jo; baat ye hai (ke|k); achoo; oh no; oh my god; aur batao|bataiye|bataein
            ہمم; اف; اوہو; اوہ; ارے; ہائے; چلو; ایک منٹ|سیکنڈ; (ذرا) رکو; رکو ذرا; رک جاؤ; ٹھہرو; لیکن; مگر; تو پھر; اگر میں; اور وہ; وہ جو; بات یہ ہے (کہ)
            हम्म; अरे; ओह; उफ; चलो; एक मिनट; रुको; ज़रा रुको; लेकिन; मगर; अगर मैं; वो जो; बात ये है (कि)
            but; (okay|just|please) wait; wait wait; (just) one|a minute|second|moment; hold on; leave it|this|that; forget it; well; actually; i mean; you know; the thing is; and then; okay|ok so|then; so""",
        P.SALAAM to """(o) salam|salaam|slam|aoa; aap|ap|sab ko (mera|meri) salam|salaam; mera|meri (taraf) (se) salam|salaam; salam|salaam arz $BE; adaab|aadab|adab (arz) ($BE)
            assalam|asalam|aslam|assalamu|asalamu|aslamu|salam|salaam|islam|asalaam|assalaam (o|u|wa|e|walay) alaikum|alikum|alaykum|alekum|aleikum|alaikom|alykum|alaikam|walekum|walaikum
            assalamualaikum; asalamualaikum; assalamoalaikum; asalamoalaikum; aslamualaikum; assalam|asalam; assalamu alaikum
            (wa|o) rahmatullah|rahmatullahi|warahmatullah|warahmatullahi (wa|o) (barakatuh|barakatuhu|wabarakatuh|barkatuh)
            walaikum|waalaikum|walekum|walaykum|waalikum (o|us|as) (assalam|asalam|salam|salaam|aslam); wa alaikum|alaykum|aleikum (o|us|as) assalam|asalam|salam|salaam|aslam
            السلام|اسلام|سلام|اسلم|السلامُ (و|او) علیکم|علیکُم|عليكم|علیکم; السلام|سلام; آپ|سب کو (میرا) سلام; میرا سلام; میری طرف سے سلام; سلام عرض ہے; آداب; آداب عرض ہے
            وعلیکم|والیکم|وعليكم (السلام|اسلام|سلام); و علیکم|عليكم السلام|اسلام|سلام; (و) ورحمۃ|رحمۃ|ورحمة|رحمة|ورحمت|رحمت اللہ|الله (و|وبرکاتہ|وبركاته|برکاتہ|وبرکاته) (برکاتہ|برکاته)
            अस्सलाम|असलाम|सलाम|अस्सलामु|असलम (ओ|ओ|उ|व) अलैकुम|अलेकुम|वालेकुम|वालैकुम|आलेकुम; अस्सलामुअलैकुम; अस्सलाम; सलाम; वालेकुम|वालैकुम|वअलैकुम (अस्सलाम|असलाम|सलाम); आदाब
            আসসালামু আলাইকুম; আসসালামুয়ালাইকুম; সালাম; ওয়ালাইকুম আসসালাম|সালাম; السلام عليڪم; وعليڪم السلام; waalaikumsalam; assalamualaikum""",
        P.HELLO to """hello; helo; hallo; hi; hey; hi|hey|hello there; halo; good afternoon|evening; shaam|sham bakhair|bakher|bakhair; greetings; namaste; namaskar
            ہیلو; ہائے ہائے; شام بخیر; گڈ ایوننگ|آفٹرنون; نمستے; ہیلو جی; हेलो; हैलो; हाय; नमस्ते; नमस्कार; प्रणाम; राम राम; शुभ संध्या; مرحبا; أهلا; مساء الخير; درود; হ্যালো; নমস্কার; selamat siang|sore""",
        P.MORNING to """(a) (very) good|gud morning (to) (you|all|everyone|everybody) (all|too); morning; subah|subha|subh bakhair|bakher|bakhayr|bukhair|bakheir; subah|subha|subh ba|bah khair|kher; suprabhat; shubh|shub prabhat
            صبح بخیر|بخير; صبح بہ خیر; گڈ مارننگ; सुप्रभात; शुभ प्रभात; गुड मॉर्निंग|मॉर्निङ|मार्निंग; सुबह बख़ैर|बखैर; صباح الخير|النور|الخیر; صبح بخير; صبح شما بخیر|بخير; সুপ্রভাত; শুভ সকাল|প্রভাত; গুড মর্নিং
            selamat|met pagi (semua|semuanya); pagi""",
        P.HOW to """(aur) (aap|tum|ap|hudhud) kaise|kese|kaisay|kaisi|kaisa ($YOU) $BE ($YOU); (aur) ($WHAT) haal|hal (chaal|chal) ($BE) (aap|ap|tumhara|tumhare) (ka) ($BE); haal chaal sunao; aur sunao
            (aap|tum|ap|sab) theek|thik|thek (thaak|thak) ho|hain|hen (na); sab theek|thik|thek $BE na; sab khairiyat|khair ($BE) (na); khairiyat (se) ho|hain|hen|hai; (sab|aur|aaj) kya chal $RAH $BE
            (aap|ap) (ki) ($YOUR) tabiyat|tabiat|sehat kaisi|kesi|theek ($RAH) $BE; mizaaj|mizaj kaise|kaisa|kese $BE; kaise|kese mizaaj|mizaj $BE; (aap) (ji) sunaein|sunayein|sunaiye; kaisi guzar rahi hai; din kaisa ja raha hai
            (اور) (آپ|تم|ہدہد) کیسے|کیسی|کیسا ($YOU) $BE; (اور) (سناؤ|سنائیں) کیا حال (چال) ($BE); حال چال سناؤ; اور سناؤ; اور سنائیں; (آپ|تم|سب) ٹھیک (ٹھاک) ہو|ہیں (نا); سب ٹھیک ہے نا; سب خیریت|خیر (ہے) (نا); خیریت (سے) ہو|ہیں|ہے
            (سب|اور) کیا چل رہا ہے; (آپ) (کی) ($YOUR) طبیعت|صحت کیسی|ٹھیک ہے; کیسے مزاج ہیں; مزاج کیسے ہیں
            (और) (आप|तुम) कैसे|कैसी|कैसा ($YOU) $BE; (और) क्या हाल (चाल) ($BE); और सुनाओ; सब ठीक है ना; सब बढ़िया (है) (ना); (और) क्या चल रहा है; (आप) (की) ($YOUR) तबीयत|तबियत कैसी है
            how are|r you|u (all) (doing|feeling) (today|now); how you are; how (is|s) it|everything|life|things going; how (is|s) everything|life|things|family; how (is|s) your|ur day|health|family|life (going)
            how you doing; how do you do; how (have) you been; how have you been; what (s|is) up; whats up; wassup; are you fine|okay|ok|good|well; you are fine|okay; is everything|all okay|fine|ok|good|well|alright
            everything is fine|okay|good there; you okay|fine|good; what (is|s) going on; what about you; and you
            كيف حالك; كيف الحال; حال شما چطور است|هست; چطوری; خوبی; কেমন আছো|আছেন|আছিস; apa kabar; ڪيئن آهيو|آهين; ڪهڙا|ڪھڙا حال آهن; ڇا حال آهي""",
        P.FINE to """(main|mai|hum|mein) (bhi|bilkul|to|bas) (bilkul|bas) theek|thik|thek (thaak) hoon|hun|hu|hain; (sab) (kuch) theek|thik (chal) ($RAH) $BE; (bas) (allah|khuda) ka (bara) shukar|shukr|karam|ahsan|fazal ($BE)
            alhamdulillah|alhamdolillah|alhamdullilah; (bas) guzar rahi (hai|he); bas theek|thik hai|he; (bas) guzara (ho) ($RAH) $BE; sab khairiyat $BE; (bas) thik thak
            میں (بھی|بالکل|تو|بس) (بالکل) ٹھیک ہوں; ہم (بھی) ٹھیک ہیں; سب (کچھ) ٹھیک (چل) ($RAH) ہے; (بس) (اللہ|خدا) کا (بڑا) شکر|کرم|احسان|فضل (ہے); الحمدللہ; الحمد للہ; (بس) گزر رہی ہے
            मैं (भी|बिल्कुल|तो|बस) (बिल्कुल) ठीक हूँ|हूं; सब (कुछ) ठीक है; बस ठीक है; भगवान|ऊपरवाले|अल्लाह की|का कृपा|शुक्र|करम है; शुक्र है
            ($IM) am (also|doing|very|all) (very) fine|good|okay|ok|well|great; i m|also (also) (am) fine|good|okay|well; im|i'm (also) fine|good|okay|well; me (also|too) fine|good; all good; everything (is) good|fine|okay|well
            not bad; thank|thanks god|to (god) (i) (am) (fine|okay|good); all is well|good; doing good|well|fine; i am fine|good what about you""",
        P.THANKS to """$VERY $VERY (aap|ap|tumhara|tera) (ka|ki) $VERY shukriya|shukria|shukriyah|meherbani|meharbani|mehrbani|mehrbaani|mehrabani ($BE) (aap|ap) (ka|ki); thanks; (very) thanks; thank|thx|thanx (you|u); thanku; thankyou; tysm
            jazakallah (khair|khairan); jazak allah (khair|khairan); (many|great|big) thanks (a) (lot); thanks|thank (you|u) (so|very) (very) much; thank you|u a lot; thanks|thank (you) for (your|the|this|all|everything) (help|helping|support|answer|information) (me)
            (you) (help|helped) (me) (too|very|so|a) (much|lot) thank|thanks (you)
            $VERY $VERY (آپ|تمہارا) (کا|کی) $VERY شکریہ|مہربانی|نوازش (ہے) (آپ) (کا|کی); جزاک اللہ (خیر|خیرا); تھینک یو (سو) (مچ); تھینکس
            $VERY $VERY (आप|आपका|आपकी|तुम्हारा) (का|की) $VERY शुक्रिया|धन्यवाद|मेहरबानी (आपका|आपकी|आप) (का|की); थैंक यू (सो) (मच); थैंक्स
            شكرا (جزيلا|لك); (خیلی) ممنون|ممنونم|متشکرم|مرسی; (অনেক) (অনেক) ধন্যবাদ; terima kasih (banyak); makasih; (وڏي) مهرباني; شڪريو""",
        P.BYE to """allah|khuda hafiz|hafez|hafez|hafis; khudahafiz; allahhafiz; (ok|okay) bye; bye bye; bye; tata bye; goodbye; good bye; good night; shab bakhair|bakher|bukhair; fi amanillah; fee amanillah
            (chalo|acha|kal|baad) (mein) (phir) milte|milenge|milengay|milte $BE; phir milte|milenge ($BE); (ab|acha|chalo) $I (ab) (phir) chalta|chalti|jata|jati|nikalta hoon|hun|hu; (ab) ijazat (dein|den|do|chahta|chahunga) ($BE); (ab) (mujhe) ijazat dein
            اللہ|خدا حافظ; پھر ملتے ہیں; پھر ملیں گے; (کل|بعد) (میں) (پھر) ملتے ہیں; شب بخیر; بائے; بائے بائے; گڈ نائٹ|بائے; فی امان اللہ; (اب|اچھا|چلو) (میں) (اب) چلتا|چلتی|جاتا|جاتی ہوں; (اب) اجازت (دیں|دیجیے)
            अलविदा; फिर मिलेंगे; फिर मिलते हैं; कल मिलते हैं; खुदा|अल्लाह हाफिज|हाफ़िज़; शुभ रात्रि; गुड नाइट; बाय; बाय बाय; (अब|अच्छा) (मैं) (अब) चलता|चलती|जाता हूँ|हूं
            see you|u (again|later|soon|tomorrow|then|around); see ya; take care (of) (yourself); (we|i) (will|ll) talk (to) (you) later|tomorrow|again; talk (to) (you) later; i am|m going|leaving (now); (i) have to go; i am off
            مع السلامة; إلى اللقاء; خداحافظ; خدانگهدار; আল্লাহ|খোদা হাফেজ; বিদায়; sampai jumpa|nanti; selamat tinggal|malam; خدا|الله حافظ""",
        P.SORRY to """(mujhe) (plz|please) (mujhe) maaf|maf|muaf $DO $GIVE; (bohat|very|so) (i) (am) (really|very|so) sorry (sorry); sorry (it) (was|is) (by) (my) mistake; sorry i said|told|asked (it) wrong; (mera|meri) galti|ghalti hai|thi|he
            (mujh|mujhse) (se) galti|ghalti ho gayi|gai|gyi ($BE); galti|ghalti ho gayi|gai; (main) maazrat|mazrat|mazarat|maafi (chahta|chahti) ($BE); (it) (is|was) my mistake|fault|bad; excuse me; pardon me; (please) forgive me; my bad; it was by mistake
            (مجھے) معاف|معافی $DO $GIVE; معاف کیجیے|کیجئے گا; معاف کرنا; سوری; (میں) معذرت|معافی (چاہتا|چاہتی) ($BE); (میری) غلطی ہے|تھی; (مجھ) (سے) غلطی ہو گئی (ہے)
            (मुझे) माफ|माफ़ $DO $GIVE; सॉरी; (मैं) माफी|माफ़ी (चाहता|चाहती) ($BE); (मुझ|मुझसे) (से) गलती हो गई (है); मेरी गलती है|थी
            آسف; عذرا; ببخشید; معذرت (میخواهم); দুঃখিত; মাফ করবেন; maaf; معاف ڪجو""",
        P.SCOLD to """(tum|aap|tu|ap) (to|bilkul|bohat|bare|ho) (bilkul|bohat) bekaar|bekar|faltu|nikamme|nalayak|jahil|bewakoof|bewaqoof|bevakoof|gadhe|gadha|ullu|pagal|jhoote (ho|hai|hain|insaan) (kya|gaye) (ho|hain)
            (tum|aap) kisi kaam ke nahi|nahin ($BE); (ye|yeh) (sab) ($WHAT) bakwas ($BE) (band|bund) ($DO); bakwas (na) $DO; dimagh|dimaag|demagh|sar (mat|na) kha|khao|kharab|khayen ($DO) (hai) (tumhara|tera|aap) (ka)
            (tum|aap|tumhe|tumhein|tujhe|aapko) (ko) (to) kuch|kuchh nahi|nahin aata|ata|jante|janta|pata|maloom ($BE); (kuch|thori) sharam|sharm (karo|kar|karein|nahi|aati) (aati) ($BE); tum|aap se (kuch) nahi|nahin hoga|ho (ga|paye|raha)
            (allah|khuda|khudaa|rab) (ka|ki) (kuch) khauf|khof|khoof $DO; hadd|had $BE; had|hadd kar di (hai) (tum) (ne); ye|yeh $WHAT keh|bol|kar|bata|likh $RAH $BE (tum|aap); (tum|aap) (ye|yeh) $WHAT keh|bol|bata $RAH $BE; $WHAT keh|bol $RAH $BE (tum|aap)
            (ye|yeh) $WHAT baat hui|hoi; $WHAT masla|problem $BE (tumhara|tera|aap|tumhe) (ka|ko); (tumhara|aap|tera) (ka) $WHAT masla|problem $BE; (bilkul|bohat) (hi) bekaar|bekar|faltu|ghatiya|bura (jawab|baat|kaam) (hai|he); bohat bura; tum|aap (bohat|bilkul) bure|kharab ho|hain
            (تم|آپ|تو) (تو|بالکل|بہت) بیکار|فضول|نکمے|نالائق|جاہل|بیوقوف|بےوقوف|گدھے|گدھا|پاگل|جھوٹے ($BE) (کیا|گئے) ($BE); (تم|آپ) کسی کام کے نہیں (ہو|ہیں); (یہ) ($WHAT) بکواس ($BE) (بند) ($DO); دماغ (مت|نہ) کھاؤ|خراب ($DO) (ہے) (تمہارا)
            (تم|تمہیں|آپ|آپکو) (کو) (تو) کچھ نہیں آتا|جانتے|پتا|پتہ|معلوم ($BE); (کچھ) شرم کرو|کریں|نہیں (آتی); (اللہ|خدا) کا (کچھ) خوف $DO; حد ہے; حد کر دی (ہے); یہ کیا کر|لکھ $RAH $BE (تم|آپ); (یہ) کیا کہہ|بول|بتا $RAH $BE (تم|آپ); (تم|آپ) (یہ) کیا کہہ|بول|بتا $RAH $BE; یہ کیا بات ہوئی
            کیا مسئلہ ہے (تمہارا|تمہیں) ; (تمہارا|آپ) (کا) کیا مسئلہ ہے; بہت برا; (تم|آپ) سے نہیں ہوگا|ہو (گا)
            (तुम|आप|तू) (तो|बिल्कुल|बहुत) बेकार|बेवकूफ|पागल|गधे|गधा|बुरे|निकम्मे ($BE) (क्या|गए) ($BE); (ये|यह) ($WHAT) बकवास ($BE) (बंद) ($DO); (तुम्हें|आपको|तुमको) (तो) कुछ नहीं आता|पता (है); शर्म करो; ये|यह क्या कर $RAH $BE (तुम|आप); (ये|यह) क्या बोल|कह $RAH $BE (तुम|आप); (तुम|आप) (ये) क्या बोल|कह $RAH $BE; हद है; ये क्या बात हुई
            (you) (are|r) (very|so|really|totally) (a) bad|useless|stupid|mad|crazy|idiot|foolish|fool|dumb|nonsense|rude; are you mad|crazy|stupid; you (are|r) not good|working|smart|helpful (properly|well); (this|that) is (all|total|very) (a) nonsense|rubbish|useless|bad; nonsense
            what (is|s) this (nonsense|rubbish); what (are) you (are) saying|talking (about); what you are saying|talking; shame on you; you (know|understand) nothing; you (do) (not|don't|dont|t) (don't) (t) know|understand anything|nothing; you don t know|understand anything
            you are wasting my time; what (is|s) your|ur problem; what (is|s) wrong with you; fear god|allah""",
        P.LOW to """(main) $VERY pareshan|udaas|udas|mayoos|bezaar|bezar|dukhi|bemaar|bimar $BE; (main) (tum|aap|is|sab) (se) tang aa|aagaya|agaya|agayi (gaya|gayi|gya) ($BE) (tum|aap|is|sab) (se); (mera) dimagh|dimaag kharab ho gaya|raha ($BE); (mera) (aaj) (ka) mood (bohat) kharab|off ($BE); (mera) (aaj) (ka) mood (theek|acha) nahi|nahin ($BE)
            (mujhe) $VERY gussa|ghussa aa $RAH $BE; ($WHAT) (kya) (karun|karoon|karu) (mujhe) kuch samajh nahi|nahin aata|aa|aati ($RAH) ($BE); $VERY tension|pareshani|mushkil|dukh|thakan ($BE); (mera|mere) (sir|sar) (mein) dard (ho) ($RAH) $BE; zindagi|life $VERY mushkil $BE
            (main) (bilkul) akela|akeli $BE; (meri) tabiyat|tabiat $VERY kharab ($BE); (meri) tabiyat|tabiat theek|achi nahi|nahin ($BE); (mera) dil $VERY udaas|udas|dukhi|pareshan $BE
            (میں) $VERY پریشان|اداس|مایوس|بیزار|دکھی|بیمار $BE; (میں) (تم|آپ|اس) (سے) تنگ آ گیا|گئی ($BE) (تم|آپ|اس) (سے); (میرا) دماغ خراب ہو گیا|رہا ($BE); (میرا) (آج) موڈ (بہت) خراب ($BE); (میرا) (آج) موڈ (ٹھیک) نہیں ($BE); (مجھے) $VERY غصہ آ $RAH $BE; $VERY ٹینشن|پریشانی|مشکل|دکھ ($BE)
            (میرا|میرے) سر (میں) درد (ہو) ($RAH) $BE; کیا کروں (کچھ) (سمجھ) (نہیں) (آتا|آتی|آ) ($RAH) ($BE); زندگی $VERY مشکل ہے; (میں) (بالکل) اکیلا|اکیلی $BE; (میری) طبیعت $VERY خراب ہے; (میری) طبیعت ٹھیک نہیں (ہے)
            (मैं) $VERY परेशान|उदास|दुखी|बीमार $BE; (मैं) (तुम) (से) तंग आ गया|गई ($BE); (मुझे) $VERY गुस्सा आ $RAH $BE; (मेरा) (आज) मूड (बहुत) खराब है; (मेरा) (आज) मूड (ठीक) नहीं है; (मेरा|मेरे) सर|सिर (में) दर्द (हो) ($RAH) $BE; $VERY टेंशन|परेशानी|मुश्किल (है); (मेरी) तबीयत $VERY खराब है; (मेरी) तबीयत ठीक नहीं (है)
            ($IM) (am|m) $VERY_EN $VERY_EN upset|worried|angry|frustrated|depressed|stressed|sick|lonely|disappointed|confused; ($IM) (am|m) (so) (very) tired|fed (up) of|with this|you (all); i am fed up; i (am) (m) getting (very) angry|frustrated|upset; i have (a|some|very|so|too) (much) tension|headache|problem|stress
            my mood is (very) (not) good|bad|off; my head is paining|hurting|aching; (my) life is (very|so) hard|difficult; $IM (am|m) not (feeling) well|good|okay|happy; i am not feeling well|good""",
        P.WISH to """(aap|ap|sab|tum) (ko) (meri) (taraf) (se) eid|ramzan|ramadan|ramadhan|juma|jumma|jummah|naya|nayee|diwali|holi|shadi|salgirah|janamdin (saal|sal) $VERY mubarak ($BE) (aap) (ko); $VERY mubarak ho; $VERYR mubarak; mubarakbaad
            allah (aap|ap|tumhe|tum|apko|aapko|sab) (ko) (hamesha) khush|salamat|abaad rakhe|rakhay; allah (aap|ap|tum) (ko|ki|par) (umar|rizq|kaam|karobar) (mein) barkat|sehat|izzat|jannat de|day|ata|dein (kare|farmaye) ; allah barkat|sehat de; (mere) (liye) dua|duaen $DO; ameen|aamin|amin; inshallah; insha allah; bismillah
            (آپ|سب|تم) (کو) (میری) (طرف) (سے) عید|رمضان|جمعہ|نیا|شادی|سالگرہ (سال) $VERY مبارک ($BE) (آپ) (کو); $VERY مبارک ہو; اللہ (آپ|تمہیں|سب) (کو) (ہمیشہ) خوش|سلامت رکھے; اللہ برکت|صحت دے; (میرے) (لیے) دعا $DO; آمین; ان شاء اللہ; انشاءاللہ; انشااللہ; بسم اللہ
            ईद|रमजान|जुम्मा|दिवाली|होली|जन्मदिन|नया (साल) $VERY मुबारक (हो); (बहुत) मुबारक हो; शुभ दिवाली|होली; नए साल की शुभकामनाएं; दुआ करना|करो; आमीन
            happy eid|ramadan|ramzan|juma|jumma|diwali|birthday|christmas (mubarak) (to) (you); happy new year (to) (you); (many) congratulations (to) (you); congrats; (may) god|allah bless you|us (all); (please) pray for me|us; have a (very) nice|good|great day|evening|night|time; best wishes""",
        P.PRAISE to """shabash|shaabash|shabaash; wah (wah); wah bhai|bhae|bhayi wah; $VERYR acha|achha|accha|achay|ache|achi|khoob|aala|umda|zabardast|pyara|badhiya (jawab|kaam|baat) (diya|kiya|hai|he); zabardast; kamaal|kamal kar diya|di ($BE); kamaal|kamal (ka) $BE; mashallah|mashaallah; masha allah; subhanallah; subhan allah
            tum|aap|ap|tu (to) $VERY ache|achay|achi|acha|hoshiyar|hoshyar|zaheen|aqalmand|samajhdar|pyare|zabardast (ho|hain|hai|hen|insaan|dost) (ho|hain); (tum|aap) $VERY acha|achi|achha kaam|baat|baatein|bolte (karte|karti|bolte|kiya) $BE; $WHAT baat hai (tumhari|aap) (ki); (tum|aap) ne (mera|bohat) dil khush kar diya; (mera) dil khush kar|ho|hua (diya|gaya)
            tum|aap (mere|mera) $VERY (ache|acha) dost ho|hain; (mujhe) tum|aap $VERY pasand|achay|ache (ho|hain|aaye|lagte|aye|lage) ($BE); tum|aap (mujhe) $VERY pasand|ache (ho|hain|lagte) ($BE); acha|achha|sahi|bohat (acha) jawab (diya|hai); acha|achha kaam kiya|hai
            شاباش; واہ (واہ); واہ بھئی|بھائی واہ; $VERYR اچھا|خوب|اعلیٰ|عمدہ|زبردست|اچھی|اچھے (جواب|کام|بات) (دیا|کیا|ہے); زبردست; کمال کر دیا (ہے); کمال ہے; ماشاءاللہ; ماشااللہ; ماشا|ماشاء اللہ; سبحان اللہ; کیا بات ہے (تمہاری|آپ) (کی); (میرا) دل خوش کر دیا|ہو (گیا)
            تم|آپ (تو) $VERY اچھے|اچھی|ہوشیار|ذہین|عقلمند|پیارے|سمجھدار (ہو|ہیں); تم|آپ (میرے) $VERY (اچھے) دوست ہو|ہیں; (مجھے) تم|آپ $VERY پسند|اچھے (ہو|ہیں|آئے|لگتے) ($BE)
            शाबाश; वाह (वाह); $VERYR अच्छा|बढ़िया|बढिया|खूब|जबरदस्त (जवाब|काम) (दिया|किया|है); जबरदस्त; कमाल कर दिया; कमाल है; क्या बात है; तुम|आप (तो) $VERY अच्छे|होशियार|समझदार|प्यारे (हो|हैं); माशाअल्लाह; दिल खुश कर दिया
            (wow) you (are|r) $VERY_EN (the) (a) good|nice|smart|intelligent|clever|great|best|helpful|kind|amazing|excellent|wonderful|sweet (man|boy|bird|assistant|friend); wow; very|really good|great|nice (job|work|answer|done|idea|one); good|great|nice job|work|answer|idea|one; (very|really) great|excellent|amazing|awesome|perfect|wonderful|superb|fantastic (job|work|answer); well done; you (have) did|done (a) (very) good|great|nice|well (job|work)
            you are doing (very|so) (good|well|great) (job|work); you are my (best|good) friend|brother; i like|love you|it|this (very) (so) (much)
            أحسنت; رائع; ممتاز جدا; آفرین; عالی; সাবাশ; দারুণ; খুব ভালো; hebat; mantap; bagus sekali""",
        P.CHAT to """(mujhe|main) $VERY bhook|bhuk|pyaas|pyas lag|lagi $RAH ($BE); (mujhe) $VERY bhook|bhuk|pyaas lagi $BE; (mujhe) $VERY bhook|bhuk|pyaas lag $RAH $BE; (chalo) (mujhe) chai|chaye|khana|pani|coffee peeni|pini|peena|khana|khani $BE; (aap|tum) (ne) khana|chai khaya|kha|pi|pee (liya|li) (aap|tum) (ne) ($WHAT); (main) (ne) khana kha liya ($BE); ($WHAT) (aap|tum) (ne) khana khaya (aap|tum) (ne)
            main (abhi) (so) (kar|ke) (abhi) utha|uthi|jaga|baitha|baithi|aaya|pohncha|farigh hoon|hun|hu; (main) bas (aise|aese) (hi) baitha|farigh hoon|hun|hu; main (abhi) (apne) ghar|dukan par|pe|mein|per (hi) hoon|hun|hu; aaj (meri|hamari|humari) (to) chutti $BE; (main) (aaj) $VERY khush|farigh|masroof|bore hoon|hun|hu; (main) $VERY bore|bor ho|hogaya (gaya|gayi|raha|rahi) ($BE); (main) $VERY thak|thaka (gaya|gayi|gya|hua) ($BE)
            (aap|tum|aapse|tumse) (se|sy) mil|baat|milkar (kar) (kar|ke|k) (ke) $VERY khushi|acha hui|laga|hoi; ghar (mein|me) (sab) kaise|theek $BE; (aap|tum|tumhare|aapke) (ke) bachay|bache|bacche|ghar (wale|walay) kaise|theek hain; ($WHAT) tum|aap (bhi) (kabhi) thak|sote|khush|hanste|rote|naraz|soti (gaye|gayi|hote) $BE ($WHAT); (tumhari|aap|aapki) (ki) shadi hui|ho (hai|gayi) ($BE)
            ($WHAT) tum|aap (mujhe|mujh) (se) pasand|pyar|mohabbat karte|karti $BE; (mujhe) yaad rakhna (mujhe); $VERY yaad aa rahi hai; (aaj) (bahar) $VERY garmi|sardi|thand|dhoop|barish|baarish|hawa|dhund (ho|lag|nikli|par|chal) ($RAH) (bohat) $BE (aaj); (aaj) mausam $VERY acha|kharab|pyara|garam|thanda|suhana $BE (aaj)
            (مجھے) $VERY بھوک|پیاس لگی|لگ ($RAH) $BE; (مجھے) چائے|کھانا|پانی پینی|پینا|کھانا $BE; (میں) (نے) کھانا کھا لیا ($BE); (کیا) (آپ|تم) (نے) کھانا کھایا|کھا (لیا) (آپ|تم) (نے); میں (ابھی) اٹھا|بیٹھا|آیا|پہنچا|فارغ ہوں; میں (ابھی) گھر|دکان پر|میں ہوں; آج (میری) چھٹی $BE; (میں) (آج) $VERY خوش|فارغ|مصروف ہوں; (میں) $VERY بور ہو گیا|گئی|رہا|رہی ($BE)
            (آپ|تم) سے (مل|بات) (کر) (کر|کے) $VERY خوشی|اچھا ہوئی|لگا; گھر میں سب کیسے|ٹھیک ہیں; بچے کیسے|ٹھیک ہیں; (کیا) تم|آپ (بھی) تھک|سوتے|خوش (گئے) $BE (کیا); (آج) (باہر) $VERY گرمی|سردی|ٹھنڈ|دھوپ|بارش (ہو|لگ|نکلی) ($RAH) (بہت) $BE (آج); (آج) موسم $VERY اچھا|خراب|پیارا|ٹھنڈا $BE (آج); (میں) $VERY تھک گیا|گئی ($BE); یاد رکھنا (مجھے)
            (मुझे) $VERY भूख|प्यास लगी|लग ($RAH) $BE; (मैंने|मैं) (ने) खाना खा लिया (है); (क्या) (आपने|तुमने) खाना खाया|खा (लिया) (क्या); (मैं) (आज) $VERY खुश हूँ|हूं; मैं (अभी) घर|दुकान पर हूँ|हूं; आज (मेरी) छुट्टी $BE; आपसे|तुमसे मिलकर|बात (करके) $VERY खुशी|अच्छा हुई|लगा; (क्या) तुम|आप (भी) खुश|थक|सोते (गए) $BE (क्या); (आज) (बहुत) गर्मी|सर्दी|ठंड|धूप $BE; (आज) मौसम $VERY अच्छा|खराब है; बारिश हो रही है; (मैं) $VERY थक गया|गई ($BE)
            $IM (am|m) (feeling|getting|also) $VERY_EN $VERY_EN hungry|thirsty|tired|sleepy|bored|happy|sad|busy|free|excited|glad|relaxed|lazy (today|now); i feel|am (very|so) (feeling) (very) good|great|happy|bored|sleepy|tired|hungry (today|now); i am|m (at|in) (my) home|shop|office (now|today); im at|in (my) home|shop|office; i (am) (m) sitting (free|idle|alone|here|at) (home) (now|today); i (have) (just) did|had|ate|eaten|took|taken (my) lunch|dinner|breakfast|food|tea (now|today)
            (today|it) (is|s) (a) (my) holiday (today); (it) (is) (very) nice|good|pleasure talking|to|meeting (meet|talk|see) (to|with) (you); nice to meet|see you; do you (also) (love|like|miss|sleep|eat|know|remember|hate) (me|us|food) (or) (not); i (will) miss you (very|so) (much); are you married|happy|sad|tired|sleepy|angry|busy|free (today|now|with) (me); how is your family
            it|today|weather|today's|todays (weather) (is|s) (very|so|too) (much) hot|cold|raining|rainy|nice|good|sunny|cloudy (today|here|outside|weather); nice weather (today)""",
        P.WHO to """(ji) aap|tum|ap|tu kaun|kon|kaon ($BE); kaun|kon ho|hain ($YOU); aap|tum|ap ka (pura|asli) naam|nam $WHAT $BE; $YOUR (pura|asli) naam|nam $WHAT $BE; naam $WHAT $BE $YOUR; naam $WHAT $BE aap|ap ka; apna (thora) naam|nam|taaruf|tarruf|taruf (batao|bataein|bataiye|karwao|karwaein|karao|karaen|bata|do) ($GIVE); aap|ap ka taaruf|tarruf|taruf ($WHAT) ($BE); (ye) (kaun|kon) bol $RAH $BE
            ($WHAT) tum|aap|ap (koi|asli|ek|sach|sachi) (mein|mooch) insaan|insan|aadmi|robot|machine|mashin|computer|ai|asli|zinda|larki|larka|mard|aurat|parinda|parindey|bot (ho|hain|hai) (ya) (larka|larki|robot|machine|mashin|insaan|computer|ai|aurat|mard|asli|nakli) ($BE)
            tum|aap kahan ke|se|k (rehne) (wale) (aaye) ho|hain; tumhari|teri|aapki|aap (ki) umar|umer|age kitni|kya $BE
            تم|آپ|تو کون ($BE); کون ہو|ہیں ($YOU); آپ|تم کا نام کیا ہے; $YOUR نام کیا ہے; نام کیا ہے $YOUR; اپنا|آپ (کا) نام|تعارف بتاؤ|بتائیں|کرواؤ|کروائیں|کراؤ|کرائیں; (یہ) کون بول رہا ہے; (کیا) تم|آپ (کوئی|اصلی|ایک) انسان|آدمی|روبوٹ|مشین|کمپیوٹر|اصلی|لڑکی|لڑکا|پرندہ|پرندے (ہو|ہیں) (یا) (لڑکا|لڑکی|روبوٹ|مشین|انسان|کمپیوٹر) ($BE)
            تم|آپ کہاں سے|کے ہو|ہیں; تمہاری|آپ (کی) عمر کتنی|کیا ہے
            तुम|आप|तू कौन ($BE); कौन हो|हैं ($YOU); $YOUR नाम क्या है; नाम क्या है $YOUR; अपना नाम|परिचय (बताओ|बताइए|दो|दीजिए); (क्या) तुम|आप (कोई|असली) इंसान|आदमी|रोबोट|मशीन|कंप्यूटर|असली|लड़की|लड़का (हो|हैं) (या) (लड़का|लड़की|रोबोट|मशीन|इंसान) ($BE); तुम|आप कहाँ|कहां से हो|हैं; तुम्हारी|आपकी उम्र कितनी|क्या है
            who (are|r) you; who you are; who is this|speaking|talking; (tell) (me) what (is|s) your|ur (good|full|real) name (is); what your name is; tell (me) your name; your name (please); (please) introduce yourself; tell me about yourself; are|r you (are) (a|an|some|any) (real) human|robot|machine|computer|man|woman|person|boy|girl|bird|ai|real|bot|alive|male|female (being) (or) (a|an|not) (human|robot|machine|computer|man|woman|person|boy|girl|real|female|male|fake)
            where are|r you (are) from; where you are from; where do you (come) from; where you live; how old are you; what (is|s) your|ur age; how old you are""",
        P.ABLE to """($YOU) (mujhe|mere|meri|mera) (liye) $WHAT (kya|kuch) (madad|kaam|help) kar|bata sakte|sakty ho|hain (tum|aap) (mere) (liye); (tum|aap|ap) $WHAT (kya) kaam karte|karti ho|hain; aap|ap ka kaam|faida|fayda $WHAT $BE; $YOUR kaam|faida|fayda $WHAT $BE; (please|plz) (meri|mujhe) (thori|zara|kuch) madad|help (karo|karein|chahiye|chaiye|kar|kijiye) ($GIVE) ($BE)
            tum|aap kis kaam ke|aate|k (liye) (ho|hain|aate) ($BE); (main) (tum|aap|tumse|aapse) (se) $WHAT (kya) pooch|poochh|puch|poochun|poochoon|puchun|poocho (sakta|sakti|sakte|loon) ($BE); (main) (tum|aap) (se) $WHAT poochun|puchun|poochoon; tumhe|tumhein|aapko|aap (ko) $WHAT (kya) aata|ata|pata $BE; (mujhe) (kuch) (aap|tum|tumhari|aapki) (ki) madad chahiye|darkar ($BE)
            (تم|آپ) (مجھے|میرے|میری) (لیے) کیا (کیا) (مدد|کام) کر|بتا سکتے ہو|ہیں (تم|آپ); (تم|آپ) کیا (کیا) کام کرتے ہو|ہیں; آپ کا کام|فائدہ کیا ہے; تمہارا کام|فائدہ کیا ہے; (میری|مجھے) (تھوڑی|ذرا) مدد (کرو|کریں|چاہیے|کیجیے|کر) ($GIVE) (ہے); (میں) (تم|آپ) سے کیا (کیا) پوچھ|پوچھوں (سکتا|سکتی) ($BE); تمہیں|آپ|آپکو (کو) کیا (کیا) آتا|پتا ہے; تم|آپ کس کام (کے|آتے) (ہو|ہیں)
            (तुम|आप) (मेरे|मेरी|मुझे) (लिए) क्या (क्या) (मदद|काम) कर|बता सकते हो|हैं; (तुम|आप) क्या (क्या) काम करते (हो|हैं); आपका|तुम्हारा काम|फायदा क्या है; (मेरी|मुझे) (थोड़ी) मदद (करो|करें|चाहिए|कीजिए|कर) ($GIVE) (है); (मैं) (तुमसे|आपसे) क्या (क्या) पूछ|पूछूँ|पूछूं (सकता|सकती) ($BE); तुम्हें|आपको क्या (क्या) आता|पता है
            (tell) (me) what (all) (things) (can) you (can) (all) do|tell|answer (for|me) (me) (now); (tell) (me) what (all) (things) can you do|tell|answer (for|me) (me); how can you help (me|us); how you can help (me|us); (can|could|will) (you) (please) help (me) (please); (please) help me; i (am) (m) (need|want|needing) (some|your) help; (i) need help; what (is|s) your|ur job|work|purpose|use|duty; what do you do (here|for) (me); what are you doing for me
            what (can|should|could|do) i ask (from|to) (you); what (things) i can|should ask (from|to) (you)""",
        P.HEAR_ME to """($WHAT) (tum|aap|ap) (mujhe|meri|mujh) (awaaz|awaz|baat) (ko) sun (sakte|$RAH) $BE; (kya) (aap|ap|tum) (ko) (tak) meri (awaaz|awaz|baat) (aap) (ko|tak) aa|pohnch (sun) (rahi) ($BE) ($BE); meri awaaz|awaz aa rahi $BE; (tum|aap) (wahan|yahan) ho|hain kya; (tum|hudhud) kahan ho; aap kahan hain; (tum|aap) kahan chale|kho gaye (ho|hain); mujh|mere se|saath (koi|thori|kuch) baat|baatein|baaten $DO; mujhse (koi|thori|kuch) baat|baatein|baaten $DO; (koi) baat|baatein $DO
            ($WHAT) (kya) (hum|main) (tum|aap) (se) baat|baatein kar (sakte|sakta|sakti) $BE; (mujhe) (tum|aap) (se) (kuch|thori) baat karni $BE; (mujhe|main) (tum|aap) (se) baat karna chahta|chahti $BE; ($WHAT) tum|aap|ap (ko) urdu|hindi|punjabi|english|angrezi|sindhi|pashto|arabic|farsi (bhi) (mein) bol|bolte|samajh|samajhte|jante|aati|baat (kar) (sakte|lete) ($BE)
            (کیا) (تم|آپ) (مجھے|میری) (آواز|بات) سن (سکتے|رہے) ہو|ہیں; (کیا) (آپ) (کو|تک) میری آواز (آپ) (کو|تک) آ رہی ہے; (تم) کہاں ہو; آپ کہاں ہیں; مجھ سے (کوئی|کچھ) بات|باتیں $DO; (کوئی) بات|باتیں $DO; (کیا) (ہم|میں) (تم|آپ) (سے) بات کر سکتے|سکتا ہیں|ہوں; (مجھے) (تم|آپ) سے (کچھ) بات کرنی ہے; (کیا) تم|آپ (کو) اردو|پنجابی|انگریزی|سندھی|ہندی (بھی) (میں) بول|بولتے|سمجھ|سمجھتے|جانتے|بات (کر) (سکتے) ہو|ہیں
            (क्या) (तुम|आप) (मुझे|मेरी) (आवाज़|आवाज|बात) सुन (सकते|रहे) हो|हैं; मेरी आवाज़|आवाज आ रही है; मुझसे|मुझ (से) (कुछ) बात|बातें $DO; (क्या) (हम|मैं) (तुमसे|आपसे) बात कर सकते|सकता हैं|हूँ|हूं; मुझे (तुमसे|आपसे) बात करनी है; (क्या) तुम|आप हिंदी|उर्दू|अंग्रेजी|पंजाबी (में) बोल|बोलते|समझते (सकते) हो|हैं
            (hello|hi|hey) are you there (hello); (are) you (are) (there) listening|hearing (to) (me); (can|could|do) you (can) hear|listen (to) (me) (now|clearly); (please) (come) talk to|with me; talk with|to me; (can|could|shall) (we|i) (please) (can) talk|chat|speak (to|with) (you) (now); i want|need to talk|speak|chat (to|with) (you); let us|s talk
            (can|do|could) you (can) (also) speak|talk|understand|know (in) (the) urdu|english|punjabi|hindi|sindhi|arabic|farsi|pashto (language) (also)""",
        P.DOING to """(aaj) (tum|aap|ap) (abhi|aaj) $WHAT kar $RAH $BE; what (are) you (are) doing (now|today|there); what you doing; what you are doing (now|today); کیا کر رہے|رہی|رہا ہو|ہیں; क्या कर रहे|रही|रहा हो|हैं""",
        P.AGAIN to """(haan|zara|please) (ek) (baar|bar|dafa|martaba) phir|dobara|dubara|fir (se) bolo|batao|boliye|bolein|bataein|bataiye|kaho|kahiye|sunao|repeat ($GIVE); dobara|dubara (se) bolo|batao|bolein|boliye|bataein|bataiye|kaho; repeat $DO; (aap|tum) (ne) (abhi) $WHAT kaha|bola|bataya (aap|tum) (ne) (abhi) (tha); (ye) $WHAT bola|kaha (tha)
            (mujhe|mujhko|meri) (kuch|tumhari|aap) (ki) (baat) samajh (mein) nahi|nahin aayi|aaya|aya|ayi|aai|aata|aati ($RAH) ($BE); (main) samjha nahi|nahin; (main) nahi|nahin samjha; (main) (ne) (kuch) suna|sunai nahi|nahin (diya) (phir) (se) (bolo|batao); (kuch) sunai nahi diya
            (ہاں|ذرا) (ایک) (بار|دفعہ) پھر|دوبارہ (سے) بولو|بتاؤ|بولیں|بولیے|بتائیں|بتائیے|کہو|سناؤ ($GIVE); دوبارہ (سے) بولو|بتاؤ|بولیں|بتائیں|بتائیے; (آپ|تم) (نے) (ابھی) کیا کہا|بولا|بتایا (آپ|تم) (نے) (تھا); (مجھے) (کچھ) (بات) سمجھ (میں) نہیں آئی|آیا|آتی|آ ($RAH) ($BE); (میں) نہیں سمجھا; (میں) سمجھا نہیں; سنائی نہیں دیا
            (हाँ|हां) (एक) (बार) फिर|दोबारा (से) बोलो|बताओ|बोलिए|बताइए|कहो ($GIVE); दोबारा (से) बोलो|बताओ|बोलिए|बताइए; (आपने|तुमने) (अभी) क्या कहा|बोला (आपने|तुमने); (मुझे) (कुछ) समझ (में) नहीं आया|आई|आ ($RAH) ($BE); (मैं) नहीं समझा
            (please|can|could) (you) (please) (say|tell|repeat|speak) (it|that|this|me) again|once (again|more) (please); (please|can|could) (you) (please) repeat (it|that|this) (again|please|once) (again|more); once again|more; one more time; again please; come again; what (did) you (just|have) said|say|tell|told (just) (now|again); what was that; pardon; i beg your pardon
            i (did|do|can|could) (not|don't|didn't|can't|didnt|dont|cant) (t) (not) understand|get|understood|follow|catch (it|that|you|this|anything); i (don|didn|can) t (understand|get|follow) (it|that|you|this|anything); i don't|didn't|cannot|cant|dont|didnt|can't understand|get|follow (it|that|you|this|anything); i not understand (it)""",
        P.WRONG to """ye|yeh|bilkul (to|sab|bilkul) galat|ghalat (jawab|baat|bataya) ($BE); galat|ghalat jawab|bataya|baat ($BE); (ye|yeh) (jawab|baat) sahi|theek|durust|thik nahi|nahin ($BE); (tum|aap|ap) (ne) (mujhe|meri) (baat) (bilkul) galat|ghalat samjha|samjhe|bataya|suna|bola|kaha|jawab|samajh (ho|hai|diya|rahe) ($BE); (nahi) main|maine (ne) (ye|yeh|aisa) (to) nahi|nahin poocha|pucha|poochha|kaha|bola|puchha (tha|hai)
            (nahi) mera (ye|yeh) matlab (ye|yeh) nahi|nahin (tha|hai); mera matlab kuch aur (tha|hai); (nahi|nahin) ye|yeh nahi|nahin; (meri) baat (ko) (to|theek) samjho|samjhein|samjhiye; (tum|aap) (ne) (meri) (baat) nahi|nahin samjhe|samjhi ($BE); (tum|aap) samjhe nahi|nahin; (tum|aap) (meri) baat nahi samajh rahe $BE; (main) (ne) kuch aur poocha|pucha|keh|kaha|bol|pooch ($RAH) (tha|hoon|hun|hai)
            jo (main) (ne) poocha|pucha|kaha hai|tha (wo|woh|us) (hi) (ka) (jawab) (batao|bataein|do); nahi|nahin nahi|nahin (nahi|nahin)
            یہ|بالکل (سب|بالکل) غلط (جواب|بات|بتایا) ($BE); غلط جواب|بتایا ($BE); یہ (جواب|بات) (صحیح|ٹھیک|درست) نہیں ($BE); (آپ|تم) (نے) (مجھے|میری) (بات) غلط سمجھا|سمجھے|سمجھی|بتایا|سنا|بولا (ہے); (نہیں) میں نے یہ|ایسا نہیں پوچھا|کہا|بولا (تھا|ہے); میرا (یہ) مطلب (یہ) نہیں (تھا|ہے); (نہیں) یہ نہیں; میری بات سمجھو|سمجھیں|سمجھیے; (تم|آپ) (نے) (میری) بات نہیں سمجھے|سمجھی; (تم|آپ) سمجھے نہیں; (میں) (نے) کچھ اور پوچھا|کہہ|پوچھ ($RAH) (تھا|ہوں|ہے); نہیں نہیں (نہیں); جو پوچھا ہے (وہ|اس) (کا) (بتاؤ|جواب) (دو)
            ये|यह|बिल्कुल गलत (जवाब|बात|बताया) (है); गलत जवाब|बताया (है); ये (जवाब) (सही|ठीक) नहीं (है); (आपने|तुमने) (मुझे|मेरी) (बात) गलत समझा|समझे|बताया|सुना (है); (नहीं) मैंने ये|यह|ऐसा नहीं पूछा|कहा (था|है); मेरा (ये) मतलब (ये) नहीं (था|है); (नहीं) ये नहीं; मेरी बात समझो|समझिए; (तुम|आप) (मेरी) (बात) नहीं समझे; (मैंने|मैं) कुछ और पूछा|कह|पूछ ($RAH) (था|हूँ|हूं); नहीं नहीं (नहीं)
            (no) this|that|it (is|s|was) (a|the|all|totally) wrong (answer); wrong answer; (no) (this|that|it) (is) not right|correct|this|that|true; not this|that; (no) not this|that (one); you (are|r) wrong; you told|tell|gave|said|heard|understood (me) (it) wrong (answer); (no) (that|this) (is|s) not what i (asked|ask|said|meant|want|mean) (you|for); you (have) misunderstood (me); you misunderstand (me); you did|do|are|have not understand|understood|understanding|get|hear|listening (me|my|to) (me|question)
            (no) i (did|do|am|have|was) not|didn't|don't ask|asked|say|said|asking|saying|mean|tell|told|talking (you) (this|that|about) (this|that) (you); (no) i (am|was) asking|saying|talking (about) (something|another|other|different) (else|thing|question); (no) i asked|said|meant something else|different; my question (was|is) (not) (something) different|this|that|else|other; (please) listen (to) me carefully|properly; listen carefully; understand me|my (question|point)""",
        P.QUIET to """(ab|bas|tum) chup (ho|raho|karo|kar|rahein|rahen|karein) (jao|jaein|ja|kar); chup; (ab) khamosh (ho|raho|rahein) (jao|jaein); bas $DO; (ab) mat|na bolo; bolna band karo; (تم|اب|بس) چپ (ہو|رہو|کرو|کر) (جاؤ|جائیں); (اب) خاموش (ہو|رہو) (جاؤ); بس کرو|کریں; (अब) चुप (हो|रहो|करो) (जाओ); चुप; खामोश (हो) (जाओ); बस करो
            (please) (be|keep) quiet|silent (please|now); (please) shut (your) (mouth) up; shut up; (please|okay|ok) stop (it|talking|speaking|now|please); stop; enough (now); (that|thats) (s|is) enough; don t (talk|speak); do not talk|speak""",
        P.SLOWER to """(zara|please|thora) (sa) aahista|ahista|ahesta|dheere|dhire|araam|aaram|aram (se|aahista|ahista|dheere) (se) bolo|batao|boliye|bolein|bataein|baat ($DO); (thora) (sa) (zara) aahista|ahista|dheere bolo|boliye; (تھوڑا|ذرا) (سا) آہستہ|دھیرے (آہستہ) بولو|بولیں|بولیے|بتاؤ; آرام سے بولو|بولیں|بتاؤ; (थोड़ा|ज़रा) (सा) धीरे|आहिस्ता (धीरे|आहिस्ता) (से) बोलो|बोलिए|बताओ; आराम से बोलो
            (please|can|could) (you) (please) speak|talk|say|go (a|it|very|more) (little|bit) slow|slowly|slower (please); slow down (please); (please) slowly (please); more slowly; not so fast; too fast""",
        P.FASTER to """(zara|thora) (sa) tez (tez) bolo|boliye|bolein; jaldi (jaldi) bolo|boliye; (تھوڑا|ذرا) (سا) تیز (تیز) بولو|بولیں; جلدی (جلدی) بولو|بولیں; (थोड़ा) तेज|तेज़ बोलो; जल्दी बोलो; (please) speak|talk|say|go (a|it|very|more) (little|bit) fast|faster|quickly (please); faster""",
        P.LOUDER to """(zara|thora|please) (sa) oonchi|ooncha|uncha|unchi|zor (se|awaaz) (mein|se) bolo|boliye|bolein|batao; (apni|tumhari|aap) (ki) awaaz|awaz (thori|zara) (oonchi|unchi|tez|kam|zyada|barha|kam) $DO $GIVE; (tumhari|aap|aapki) (ki) awaaz|awaz (sahi|theek|saaf) nahi|nahin aa (rahi) ($BE); (tumhari|aap) (ki) awaaz (bohat) kam|halki|dheemi hai
            (ذرا|تھوڑا) (سا) اونچا|اونچی|زور (سے|آواز) (میں|سے) بولو|بولیں|بتاؤ; اونچا|اونچی بولو|بولیں; (تمہاری|آپ) (کی) آواز (صحیح|ٹھیک|صاف) نہیں آ رہی (ہے); (تمہاری|آپ) (کی) آواز (بہت) کم ہے; آواز (تھوڑی) اونچی|تیز|کم $DO; (ज़रा|थोड़ा) ज़ोर|जोर|ऊँचा|ऊंचा|ऊँची|ऊंची (से) बोलो|बोलिए; (तुम्हारी|आपकी) आवाज़|आवाज नहीं आ रही (है); आवाज़|आवाज (बहुत) कम है
            (please|can) (you) speak|talk|say (a|it|more|very) (little|bit) loud|loudly|louder (please); speak up; louder (please); (your|the) voice|sound is (very|too|so) (much) low|slow|quiet|small|weak; (your) voice is not (coming|clear|good|reaching) (clearly|to|properly) (me); i (am|can|could) (not|n't|cannot|can't) (t) hear|hearing (you|your|anything) (voice) (clearly|properly); i can't|cannot|cant hear (you|your|anything) (voice); i can t hear (you|anything)""",
        P.CLOCK to """(abhi) time|waqt|taim $WHAT (hua|ho) (gaya|raha) $BE (abhi); (abhi) $WHAT time|waqt|taim (hua|ho) (gaya|raha) $BE (abhi); (abhi) (kitne|kitnay) baje|bajay|bajey ($RAH|gaye) $BE; (abhi) time|waqt batao|bataein|bataiye|bata ($GIVE); $WHAT time|waqt ho|hua (gaya|hai) ($BE); (aaj) (ka|ki) $WHAT|kaun|kon|konsa|konsi|kaunsa|kaunsi (sa|si) din|tareekh|tarikh|date|mahina $BE (aaj); (aaj) (ka|ki) din|tareekh|tarikh|date $WHAT|kaun|konsi|kaunsi|konsa (sa|si) $BE
            (ابھی) ٹائم|وقت کیا (ہوا|ہو) (گیا|رہا) ہے; (ابھی) کتنے بجے ($RAH) ہیں; (ابھی) ٹائم|وقت بتاؤ|بتائیں; کیا ٹائم|وقت ہوا|ہو|ہے (گیا) (ہے); (آج) (کیا|کون) (سا|سی) دن|تاریخ ہے (آج); (آج) تاریخ|دن کیا ہے; (अभी) टाइम|समय|वक्त क्या (हुआ|हो) (गया|रहा) है; (अभी) कितने बजे ($RAH) हैं; (अभी) टाइम|समय बताओ; (आज) (क्या|कौन) (सा|सी) दिन|तारीख|वार है (आज); (आज) तारीख|दिन क्या है
            (please) tell (me) (what) (is|s) (the) time|date|day (is) (now|today|it) (it) (now); what time (is|it) (it|is) (now); what (is|s) (the) time|date|day (now|today) (please); what (is|s) (the) today|today's|todays (s) date|day; which|what day|date (is|it) (is|it) (today); what is time (now); today is what day|date; tell (me) (the) time|date|day (now|today|please)"""
    )

    /** The words a case mark belongs to when a name stands before it. */
    private val CASE: Set<String> by lazy { words("ka ki ke ko ne se par wala wali wale کا کی کے کو نے سے پر والا والی والے का की के को ने से पर वाला वाली वाले s") }
    private val POINTING: Set<String> by lazy { words("is us un in iss uss inka unka iska uska iski uski isko usko اس ان اسکا اسکی इस उस इन उन इसका उसका he him his she her they them their it its that this") }
    private val PRONOUN: Set<String> by lazy {
        words("main mai mujh hum tum tu aap ap us is un in ye yeh wo woh jo kis kisi sab khuda allah میں مجھ ہم تم تو آپ اپ اس ان یہ وہ جو کس کسی سب اللہ خدا " +
            "मैं मुझ हम तुम तू आप उस इस उन इन ये यह वो वह जो किस किसी सब it that this what he she who there let")
    }

    /**
     * The ordinary words of talk ([general]): every word of the phrases above that is not a thing the shop asks ([ASKS]), and the little words
     * and verbs people talk with. Never a word of giving, taking, owing, counting or selling.
     */
    private val GENERAL: Set<String> by lazy {
        val talk = TABLE.filter { it.first in TALK_PARTS }.flatMap { (_, t) -> t.split(';', '\n', ' ').flatMap { it.trim('(', ')').split('|') } }
        (talk.map(::norm).filter { it.isNotEmpty() && ' ' !in it }.toSet() + words(MORE)) - ASKS
    }

    /** The phrases whose words are no part of anybody's name, or nearly: the blessings, the praise and the callings are left out. */
    private val TALK_PARTS = setOf(P.LITTLE, P.YES, P.PAUSE, P.HELLO, P.SCOLD, P.WRONG, P.AGAIN, P.HEAR_ME, P.DOING)

    private const val MORE = "ye yeh wo woh us is un in ko se ne ka ki ke par pe mein tak liye saath jaisa jaise aisa aise waisa kaise kaisa kaisi kyun kyu kyon kya kaun kon kahan kidhar koi kuch kuchh sab har " +
        "ek baat baatein bolna bolta bolte bolti kehna kehta kehte kehti keh kaha bola suna sunna sunta sunte samajh samjhao samjha samjhe samajhta samajhte jante janta jaanta pata maloom sochta sochte soch lagta lagti lagte " +
        "chahta chahti chahte chahiye karta karti karte karun karna kiya hota hoti hote hua hui hue hoga hogi honge tha thi the ga gi ge gaya gayi gaye jao jata jati jate aao aata aati aate aaya aayi raha rahi rahe rehta rehte " +
        "mat na nahi nahin agar magar lekin kyunke phir dobara jab tab yahan wahan idhar udhar bahar andar pehle baad kabhi hamesha roz     waqt zindagi duniya dunya insaan log dil dimagh mood jawab sawal mazay maza " +
        "acha achi ache bura buri bure sahi galat ghalat pyara naraz   thora thori zyada bilkul sach jhoot  waqai shayad yaani matlab mazaak hansi hans hanste rona sona soya so jaag kaam aaram araam   yaad " +
        "bhool bhula milna mil mile baith baitha dekh dekho dekha socho batao bata bataya bataein sunao suna gao kholo chalao band ruk ruko chalo raho rakho rakhna rakhe apna apni apne  tumhara tumhari tumhare aap aapka aapki aapke mujhe tumhe " +
        "یہ وہ اس ان کو سے نے کا کی کے پر میں تک لیے ساتھ جیسا جیسے ایسا ایسے کیسے کیسا کیسی کیوں کیا کون کہاں کدھر کوئی کچھ سب ہر ایک بات باتیں بولنا بولتے بول کہنا کہتے کہہ کہا بولا سنا سننا سمجھ سمجھاؤ سمجھا سمجھے جانتے پتا پتہ معلوم سوچ سوچتے لگتا لگتی لگتے " +
        "چاہتا چاہتی چاہیے کرتا کرتی کرتے کروں کرنا کیا ہوتا ہوتی ہوا ہوئی ہوگا ہوگی تھا تھی تھے گا گی گے گیا گئی گئے جاؤ آؤ آتا آتی آیا آئی رہا رہی رہے مت نہ نہیں اگر مگر لیکن کہ کیونکہ پھر دوبارہ جب تب یہاں وہاں باہر پہلے بعد کبھی ہمیشہ     وقت زندگی دنیا انسان لوگ " +
        "دل دماغ موڈ جواب سوال مزہ اچھا اچھی اچھے برا بری برے صحیح غلط پیارا ناراض   تھوڑا زیادہ بالکل سچ جھوٹ شاید یعنی مطلب مذاق کام آرام   یاد دیکھ دیکھو بتاؤ بتا بتایا سناؤ گاؤ کھولو چلاؤ بند رکو چلو رہو رکھو رکھنا اپنا اپنی اپنے خود تمہارا تمہاری تمہارے آپ مجھے تمہیں " +
        "ये यह वो वह उस इस को से ने का की के पर में तक लिए साथ जैसा ऐसा कैसे कैसा कैसी क्यों क्या कौन कहाँ कहां कोई कुछ सब हर एक बात बातें बोलना बोलते बोल कहना कहते कह कहा बोला सुना समझ समझाओ समझा समझे जानते पता सोच लगता लगती चाहता चाहती चाहिए करता करती करते करूं करना किया होता होती हुआ हुई होगा " +
        "था थी थे गा गी गे गया गई गए जाओ आओ आता आती आया आई रहा रही रहे मत ना नहीं अगर मगर लेकिन कि फिर दोबारा जब तब यहाँ वहाँ बाहर पहले बाद कभी हमेशा     वक्त जिंदगी दुनिया इंसान लोग दिल दिमाग मूड जवाब सवाल मज़ा अच्छा अच्छी अच्छे बुरा सही गलत   थोड़ा ज्यादा बिल्कुल सच झूठ शायद मतलब मजाक काम आराम   याद " +
        "देख देखो बताओ बता बताया सुनाओ गाओ खोलो चलाओ बंद रुको चलो रहो रखो रखना अपना अपनी अपने मुझे तुम्हें " +
        "i me my you your he she it we us they them this that these those a an the is are am was were be been being do does did done doing not no yes can could will would should may might must shall have has had " +
        "what who why where which when how and or but if then so because about of to in on at for from with by as than please just only also too very really much more some any every all other another same different again " +
        "say said saying tell told telling talk talking speak speaking listen listening hear hearing understand understood understanding know knowing think thinking feel feeling want wanted wanting like love hate need needs mean means " +
        "go going gone come coming came sit sitting stay wait waiting stop start look looking see seen thing things something anything nothing everything someone anyone everyone people man person friend brother life time day night morning evening " +
        "good bad nice fine okay ok right wrong true false happy sad angry tired bored free busy ready sure maybe always never now here there today question answer word work home head mind heart fun joke funny english urdu m s t re ll ve don didn"

    /** Words the shop's questions are made of, though a phrase of talk may hold one too: a sentence with one of them is never [general]. */
    private val ASKS: Set<String> by lazy {
        words("kab kitna kitni kitne کب کتنا کتنی کتنے कब कितना कितनी कितने dukan دکان दुकान shop office business karobar karo kar کاروبار rizq kal بعد عمر khana khani chai chaye pani coffee کھانا چائے پانی खाना food tea lunch dinner breakfast " +
            "do de day dena lena diya liya di li دو دے دیا لیا دی دینا لینا दो दे दिया लिया दी लो le lo date din tareekh tarikh mahina تاریخ तारीख مہینہ age umar problem use help madad مدد मदद faida fayda فائدہ फायदा job " +
            "new naya nayee نیا नया now old number number age aged low much many how total time came come in aaj today tomorrow yesterday week month year آج आज hadd had حد हद sab سب सब kaun کون कौन kaam کام काम") -
            // Words of the list above that talk needs far more often than a question of the shop does.
            words("karo kar din do time problem help day دو دے दो दे بعد")
    }

    private fun words(s: String): Set<String> = s.split(' ', '\n').map(::norm).filter { it.isNotEmpty() && ' ' !in it }.toSet()
}
