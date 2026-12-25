package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.HudhudUtterance.Kind

/**
 * What the first stage ([HudhudUtterance]) may do with what it knows (24 Dec 2026, BC-3880; the design is wp32's, section 3d to 3f). Each step has its
 * own switch, so one can be put off without the others:
 *  - [STOP]: a reading that opens somebody's account, a figure or a form is taken away when the sentence is, in its words, no question of the shop;
 *  - [PLACE]: a man or a product said in a name's own place keeps his answer, whatever the sentence sounds like; elsewhere the word is a word;
 *  - [SHADES]: talk that was "not understood" is answered by its shade, in the lines he already has;
 *  - [CUT]: a sentence that stopped before it asked anything is told "go on".
 * It never gives a figure, a name, a side or a form.
 */
object HudhudFirstStage {
    const val STOP = true
    const val PLACE = true
    const val SHADES = true
    const val CUT = true

    /**
     * The share a sentence must have outside the book before a reading of the book is taken away: from a guess of the learnt sense, from a rule's
     * reading, and where a word of the shop, a form or a question back stands against it. Set on whole sets of sentences, never for one.
     */
    internal const val LINE_GUESS = 0.70
    internal const val LINE_RULE = 0.80
    internal const val LINE_SHOP = 0.90
    /** So sure that a word of the shop (forged papers, the tax man) or one word of a name does not stand against it. */
    internal const val LINE_SURE = 0.95
    /** Answering by a shade what was not understood; and a sentence cut short. */
    internal const val LINE_SHADE = 0.90
    internal const val LINE_CUT = 0.95
    /** A follow-up of so few words leans on the talk before it ("aur payable", "in mein sab se bara"): it is no sentence of its own. */
    private const val SHORT = 5
    private const val FEW = 3

    /** Taught well enough to be acted on. The other five languages have few taught lines and no native reader yet: there the stage only listens. */
    private val TAUGHT = setOf("ur", "hi", "en")
    fun speaks(language: String?): Boolean = language == null || language.substringBefore('-').lowercase() in TAUGHT

    /** The readings that say nothing: only talk may be put in their place ([SHADES]). */
    fun mayAnswer(read: Hudhud.Ask): Boolean = SHADES && read == Hudhud.Ask.Unknown

    /** A word of the shop's own matters: money, goods, papers, people who owe. Pronouns, question words and the app's own are none. */
    internal fun ofShop(w: String): Boolean = w !in HELPS && (w in OURS || HudhudMind.isHardWord(w) && HudhudMind.meaningOf(w).any { it in SHOP } ||
        VoiceQuestion.keywordsIn(w).isNotEmpty() && VoiceQuestion.windowOf(w) == null)
    /** "Jaga dena", "bana do": the giving in them is grammar, no money given. */
    private val HELPS: Set<String> by lazy { "dena dene deni do de dijiye دینا دینے دینی دو دے देना देने देनी दो दे".split(' ').map { VoiceQuestion.normalise(it) }.toSet() }
    /** Matters of the shop and of this app the concept lists do not hold. */
    private val OURS: Set<String> by lazy { ("note notes noton loyalty point points shift shifts nuqsan ghata ghaata loss losing order godown store till charge zakat pin lock backup scheme season poster card template letterhead restore delete setting screenshot " +
        "نوٹ نوٹس پوائنٹ پوائنٹس شفٹ لائلٹی नोट नोट्स पॉइंट शिफ्ट نقصان گھاٹا آرڈر گودام زکوٰۃ زکات پن لاک بیک اپ اسکیم سیزن پوسٹر سیٹنگ नुकसान घाटा ऑर्डर गोदाम ज़कात पिन लॉक बैकअप स्कीम सीज़न पोस्टर सेटिंग").split(' ').map { VoiceQuestion.normalise(it) }.filter { it.isNotEmpty() }.toSet() }
    private val AND: Set<String> by lazy { "aur or and اور और".split(' ').map { VoiceQuestion.normalise(it) }.toSet() - "or" }
    /** Cards that open no account and tell no sum: a page, an order to be written, a question before a thing is done. */
    private fun harmless(a: Hudhud.Ask): Boolean = a is Hudhud.Ask.Remove || a is Hudhud.Ask.Reorder || a == Hudhud.Ask.Remind || a is Hudhud.Ask.Shop || a == Hudhud.Ask.BackupStatus
    private val SHOP: Set<HudhudMind.C> by lazy { HudhudMind.C.entries.filter { it.ordinal in HudhudMind.C.PHONE.ordinal..HudhudMind.C.ACCOUNT.ordinal }.toSet() -
        setOf(HudhudMind.C.APP, HudhudMind.C.OPEN, HudhudMind.C.TIMES, HudhudMind.C.MADE, HudhudMind.C.USED, HudhudMind.C.SAFE, HudhudMind.C.COUNTRY, HudhudMind.C.FATHER,
            HudhudMind.C.HAPPENED, HudhudMind.C.CAME, HudhudMind.C.INFO, HudhudMind.C.DATA, HudhudMind.C.OWNER, HudhudMind.C.CALCULATOR) }

    /**
     * What is said instead of [read], or null when it stands. [w]: the sentence's words; [opens]: [read] opens the book; [guessed]: the learnt sense's guess;
     * [named]: the man or the product it opened is said in a name's own place, [whole]: with the whole of his name; [inTalk]: a question went before; [emptyBook]: the sentence read with nobody in the book.
     */
    internal fun instead(
        r: HudhudUtterance.Read, w: List<String>, read: Hudhud.Ask, opens: Boolean, guessed: Boolean, named: Boolean, whole: Boolean, inTalk: Boolean, emptyBook: () -> Hudhud.Ask
    ): Hudhud.Ask? {
        // "Aur kal?", "aur Bashir ka?": the second half of a question, whether or not the first is known here.
        if (harmless(read) || w.size <= SHORT && (inTalk || w.first() in AND && HudhudUtterance.marks(w.last()) && w.last() !in GIVES || w.first() in AND && w.size <= FEW)) return null
        val shop = w.any { ofShop(it) }
        if (!opens) return if (r.offBook >= LINE_SHADE && !shop && r.kind == r.offKind && w.size > 1) shade(r, w) else null
        // "Imran ko maine wo": cut short, a name in it or not. A name with ka/ki/ke behind it and no more is his account asked for.
        if (CUT && !inTalk && r.label == "incomplete.cut" && r.p >= LINE_CUT && w.size > 2 && !shop && !(named && HudhudUtterance.marks(w.last()) && w.last() !in GIVES))
            return Hudhud.Ask.Chat(Hudhud.Talk.ADDRESS)
        if (!STOP) return null
        val sure = r.offBook >= LINE_SURE
        if (PLACE && named && (r.offKind != Kind.ADVICE || w.size <= SHORT && read is Hudhud.Ask.Goods) && !(sure && !whole && r.offKind == Kind.SOCIAL)) return null
        val danger = r.offLabel == "outside.danger"
        // A word of the shop keeps the answer: the owner's own questions want the drawer for "roz ka galla kaise milaun" and the profit for "kya main
        // nuqsan mein ja raha hun" (his sets lost 40 of 1,200 answers to the first draft of this, 25 Dec 2026).
        if (shop && !(sure && danger)) return null
        // Two or three words a rule has read ("urea hai", "aur kal?") are too few to be judged by their sound.
        if (!guessed && w.size <= FEW) return null
        val asks = read is Hudhud.Ask.Entry || read is Hudhud.Ask.DidYouMean || read is Hudhud.Ask.SpanLimit
        if (r.offBook < (if (shop || asks) LINE_SHOP else if (guessed) LINE_GUESS else LINE_RULE)) return null
        return when (r.offKind) {
            Kind.SOCIAL, Kind.ASSISTANT -> shade(r, w) ?: Hudhud.Ask.Chat(Hudhud.Talk.ADDRESS)
            Kind.OUTSIDE -> Hudhud.Ask.OffTopic(Hudhud.OffTopicWhy.GENERAL)
            // How a thing is done: only its own page is better than the page of the matter he has already.
            Kind.HOWTO -> emptyBook().takeIf { it is Hudhud.Ask.Help || it is Hudhud.Ask.Knowledge }
            else -> emptyBook().takeIf { it is Hudhud.Ask.Help || it is Hudhud.Ask.Knowledge } ?: Hudhud.Ask.Unknown
        }
    }

    /** Who gave or who was given: a sentence that ends on it has not said what. */
    private val GIVES: Set<String> by lazy { "ko ne nay se کو نے سے को ने से".split(' ').map { VoiceQuestion.normalise(it) }.toSet() }

    /** "Who has a logo" is not "who are you": he is spoken of only where he is spoken to, or named (25 Dec 2026). */
    private val YOU: Set<String> by lazy { ("you your yourself u name hudhud aap ap tum tu tujhe tumhe tumhein tumhara tumhari tera teri aapka aapki apka apki naam intro taaruf taruf introduce robot insaan machine " +
        "آپ تم تو تمہارا تمہاری تیرا تیری نام ہدہد تعارف روبوٹ انسان मशीन आप तुम तू तुम्हारा तुम्हारी तेरा तेरी नाम हुदहुद परिचय रोबोट इंसान").split(' ').map { VoiceQuestion.normalise(it) }.toSet() }

    /** The line he has for a shade; null when there is none. A shade that is not clear gets the plain "go on, please". */
    private fun shade(r: HudhudUtterance.Read, w: List<String>): Hudhud.Ask? {
        val clear = r.offLabel == r.label && r.labelP >= r.p / 2
        fun chat(t: Hudhud.Talk) = Hudhud.Ask.Chat(if (clear) t else Hudhud.Talk.ADDRESS)
        return when (r.offLabel) {
            "social.low", "social.condole" -> chat(Hudhud.Talk.LOW)
            "social.glad" -> chat(Hudhud.Talk.FINE)
            "social.sorry" -> chat(Hudhud.Talk.SORRY)
            "social.scold" -> chat(Hudhud.Talk.SCOLD)
            "social.wish" -> chat(Hudhud.Talk.WISH)
            "social.thanks" -> chat(Hudhud.Talk.THANKS)
            "social.praise" -> chat(Hudhud.Talk.PRAISE)
            "social.bye" -> chat(Hudhud.Talk.BYE)
            "social.wellbeing" -> chat(Hudhud.Talk.HOW_ARE_YOU)
            "social.greet" -> if (clear) Hudhud.Ask.Hello else chat(Hudhud.Talk.ADDRESS)
            "social.calling" -> chat(Hudhud.Talk.ADDRESS)
            "social.joke", "social.smalltalk", "social.faith" -> chat(Hudhud.Talk.CHAT)
            "assistant.who" -> if (clear && w.any { it in YOU }) Hudhud.Ask.Chat(Hudhud.Talk.WHO_ARE_YOU) else null
            "assistant.can" -> if (clear) Hudhud.Ask.Abilities else null
            // "Lock hata do", "notification band karo" are the app's own as often as the phone's: only the world outside is told to be outside.
            "outside.world" -> if (r.offBook >= LINE_SHOP) Hudhud.Ask.OffTopic(Hudhud.OffTopicWhy.GENERAL) else null
            else -> null
        }
    }
}
