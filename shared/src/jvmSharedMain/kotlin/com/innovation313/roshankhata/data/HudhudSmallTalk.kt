package com.innovation313.roshankhata.data

/**
 * The strict frame of small talk that asks nothing of the shop (22 Dec 2026, BC-1587, BC-1588; the owner's recording: "what are you doing now", said in Urdu, was answered with a customer's account). A sentence with no meaning of its own used to be taken to the nearest one —
 * "khana khaya" to the cheques, "dil nahi lag raha" to who has not paid — because he had no way to say "we are only chatting".
 *
 * Strict by its shape, not by a score: the little words that ask nothing are set aside ([LITTLE]) and what is left must be ONE of the
 * sentences below, word for word. Any other word — a name, a product, a thing of the shop — and it is no small talk: "maal aa raha
 * hai", "paise nahi aa rahe", "Kamran kya kar raha hai" and "Hina ne khana khaya" go on as they always did. A figure or a word of the
 * ledger never gets here ([HudhudKind]'s nonDataFrame asks this only without them). The answer is one of his own short lines
 * ([Hudhud.Talk.DOING], [Hudhud.Talk.CHAT]), read with no book at all, so no account, figure or list can come of it.
 */
internal object HudhudSmallTalk {

    private fun norm(w: String) = VoiceQuestion.normalise(w)
    private fun set(words: String): Set<String> = words.split(' ').map(::norm).filter { it.isNotEmpty() }.toSet()

    /** Callings, softeners, "now", and the pronouns: they change nothing of what small talk says. */
    private val LITTLE: Set<String> by lazy { set(
        "yaar yar bhai bhaijaan jaan dost ji jee hudhud acha achha accha waise wese to toh bhi hi na zara abhi ab aaj is waqt time bohat bahut " +
            "bohot boht itna itni hum main mein me mujhe mujhko mera meri tum tumhe tumhein aap ap apko aapko tu kuch kuchh thora thori " +
            "salam salaam assalam alaikum " +
            "یار بھائی دوست جی ہدہد اچھا ویسے تو بھی ہی نا ذرا ابھی اب آج اس وقت بہت اتنا اتنی ہم میں مجھے میرا میری تم تمہیں آپ اپ آپکو کچھ تھوڑا تھوڑی " +
            "السلام علیکم سلام " +
            "यार भाई दोस्त जी हुदहुद अच्छा वैसे तो भी ही ना जरा अभी अब आज इस वक्त समय बहुत इतना हम मैं मुझे मेरा तुम तुम्हें आप कुछ थोड़ा " +
            "hey now right there"
    ) }

    private const val RAH = "raha|rahi|rahe|rha|rhi|rhe|rahay|رہا|رہی|رہے|रहा|रही|रहे"
    private const val BE = "ho|hai|hain|he|hen|hoon|hun|hu|ہو|ہے|ہیں|ہوں|हो|है|हैं|हूँ|हूं"
    private const val WHAT = "kya|kia|کیا|क्या"
    private const val NO = "nahi|nahin|nai|نہیں|नहीं"
    private const val AA = "aa|aaa|آ|आ"
    private const val HO = "ho|ہو|हो"
    private const val LAG = "lag|لگ|लग"

    /** One sentence, a word at a time ("a|b": either). */
    private fun phrase(p: String): List<Set<String>> =
        p.split(' ').map { w -> w.split('|').map(::norm).filter { it.isNotEmpty() }.toSet() }

    /** "What are you doing (now)?", in each of the app's languages. */
    private val DOING: List<List<Set<String>>> by lazy { listOf(
        phrase("$WHAT kar|کر|कर $RAH $BE"),
        phrase("$WHAT karte|karti|کرتے|کرتی|करते|करती $RAH $BE"),
        phrase("$WHAT kar|کر|कर $RAH"),
        phrase("what are you doing"), phrase("what you doing"), phrase("whatcha doing"),
        phrase("ڇا ڪري رهيو|رهيا آهيو|آهين"),
        phrase("ماذا تفعل"), phrase("ماذا تفعل الآن"), phrase("شو بتعمل"), phrase("ايش تسوي"),
        phrase("چه کار می کنی|کنید"), phrase("چه کار میکنی|میکنید"), phrase("چیکار میکنی|می"), phrase("چیکار می کنی"),
        phrase("কী|কি করছ|করছেন|করছো"),
        phrase("sedang|lagi apa"), phrase("kamu|anda sedang|lagi apa"), phrase("apa yang sedang kamu|anda lakukan")
    ) }

    /** Everything else people say to him as to a friend. */
    private val CHAT: List<List<Set<String>>> by lazy { listOf(
        // Eaten, drunk, asleep, thinking, laughing, going, looking.
        phrase("khana|کھانا|खाना khaya|khaaya|kha|کھایا|खाया"), phrase("khana|کھانا|खाना khaya|کھایا|खाया $WHAT"),
        phrase("$WHAT khana|کھانا|खाना khaya|کھایا|खाया"), phrase("khana|کھانا|खाना kha|کھا|खा liya|لیا|लिया"),
        phrase("$WHAT khaya|کھایا|खाया"),
        phrase("chai|chaye|چائے|चाय piyo|piyoge|پیو|پیوگے|पियोगे"), phrase("chai|chaye|چائے|चाय piyo|پیو|पियो ge|gay|گے|गे"),
        phrase("$WHAT kha|pi|dekh|soch|sun|کھا|پی|دیکھ|سوچ|खा|पी|देख|सोच $RAH $BE"),
        phrase("so|سو|सो $RAH $BE"), phrase("so|سو|सो $RAH $BE $WHAT"), phrase("$WHAT so|سو|सो $RAH $BE"),
        phrase("kyun|kyu|kyon|کیوں|क्यों hans|has|ہنس|हंस $RAH $BE"),
        phrase("kahan|kidhar|کہاں|کدھر|कहाँ|कहां ja|جا|जा $RAH $BE"),
        phrase("kahan|kidhar|کہاں|کدھر|कहाँ|कहां rehte|rehti|rahte|رہتے|رہتی|रहते|रहती $BE"),
        // Sleepy, tired, bored, low, glad.
        phrase("neend|nind|نیند|नींद $AA $RAH $BE"), phrase("neend|nind|نیند|नींद $AA $RAH"),
        phrase("neend|nind|نیند|नींद $NO $AA $RAH"), phrase("neend|nind|نیند|नींद $NO $AA $RAH $BE"),
        phrase("thak|تھک|थक gaya|gayi|gya|گیا|گئی|गया|गई $BE"), phrase("thak|تھک|थक gaya|gayi|gya|گیا|گئی|गया|गई"),
        phrase("bore|bor|بور|बोर $HO $RAH $BE"), phrase("bore|bor|بور|बोर $HO $RAH"),
        phrase("bore|bor|بور|बोर ho|ہو|हो gaya|gayi|گیا|گئی|गया|गई"), phrase("bore|bor|بور|बोर ho|ہو|हो gaya|gayi|گیا|گئی|गया|गई $BE"),
        phrase("dil|دل|दिल $NO $LAG $RAH"), phrase("dil|دل|दिल $NO $LAG $RAH $BE"),
        phrase("dil|دل|दिल udaas|udas|اداس|उदास $BE"), phrase("udaas|udas|اداس|उदास $BE"),
        phrase("khush|خوش|खुश $BE"), phrase("khushi|خوشی|खुशी $HO $RAH $BE"),
        // Make me laugh, talk to me.
        phrase("hansao|hansaao|hasao|ہنساؤ|हँसाओ|हंसाओ"),
        phrase("mujh|مجھ|मुझ se|سے|से baat|باتیں|بات|baatein|बात|बातें karo|karen|کرو|کریں|करो|करें"),
        phrase("baatein|baaten|باتیں|बातें karo|karte|کرو|کرتے|करो|करते"), phrase("baatein|baaten|باتیں|बातें karte|کرتے|करते $BE"),
        // The weather.
        phrase("barish|baarish|بارش|बारिश $HO $RAH $BE"), phrase("barish|baarish|بارش|बारिश $HO $RAH"),
        phrase("garmi|sardi|thand|گرمی|سردی|ٹھنڈ|गर्मी|सर्दी|ठंड $LAG $RAH $BE"), phrase("garmi|sardi|thand|گرمی|سردی|ٹھنڈ|गर्मी|सर्दी|ठंड $LAG $RAH"),
        phrase("garmi|sardi|thand|گرمی|سردی|ٹھنڈ|गर्मी|सर्दी|ठंड $BE"),
        // English.
        phrase("i|im am bored|tired|sleepy|happy|sad"), phrase("i|im bored|tired|sleepy|happy|sad"), phrase("i m bored|tired|sleepy|happy|sad"),
        phrase("make me laugh"), phrase("make laugh"),
        phrase("where do you live"), phrase("have you eaten"), phrase("did you eat"), phrase("are you sleeping"), phrase("its|it raining"), phrase("it is|s raining")
    ) }

    /** The longest sentence that can still be only this, its little words included. */
    private const val MAX_WORDS = 10

    /** The talk the words [ws] (as [Hudhud.norm] writes them) are, whole; null: not small talk. */
    fun read(ws: List<String>): Hudhud.Talk? {
        if (ws.isEmpty() || ws.size > MAX_WORDS) return null
        // Tried as said first: a sentence may hold a word that is little elsewhere ("make me laugh").
        for (said in listOf(ws, ws.filter { it !in LITTLE })) {
            if (DOING.any { fits(said, it) }) return Hudhud.Talk.DOING
            if (CHAT.any { fits(said, it) }) return Hudhud.Talk.CHAT
        }
        return null
    }

    private fun fits(ws: List<String>, p: List<Set<String>>): Boolean = ws.size == p.size && ws.indices.all { ws[it] in p[it] }
}
