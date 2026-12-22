package com.innovation313.roshankhata.data

/**
 * Words around a sentence that change nothing it asks (Batch C, 15 Dec 2026; BC-1201, BC-1204, BC-1205, BC-1206): a laugh, a hurry,
 * a thanks, a friend's calling, an "in detail" after it. They stood beside a question as ordinary words, and the readers took them for
 * one: "haha gave Kamran 500" drafted "I got" (an unknown word in front of an English verb was read as the man who gave), "shukriya,
 * aaj ka kharcha" was the thanks alone, "haha Hudhud ka qissa sunao" small talk, "Bilal ne 3 bori DAP li tafseel se" the help page
 * of stock. The reply plan already reads these words beside the engine ([HudhudReply.found], shared/hudhud/reply/signals.tsv); here
 * the ENGINE sets them aside, at the sentence's two edges only, before the kind gate and every reader ([Hudhud.gated]).
 *
 * Kept, never set aside:
 *  - every word that carries meaning: "I", "maine", "please", "today", "aaj", the pronouns of the casual rows (tum, tu, tera — "tum
 *    kaun ho"), the vocative "bhai" ("bhai ka balance" is a reading of its own), the laugh's content words ("joke sunao", "mazaak"),
 *    annoyance and confusion (corrections and questions of the talk), "ok"/"haan" (the talk's answers, read before this);
 *  - a word of a name the book holds ("Yar Muhammad", a customer called "Lol"): never quiet;
 *  - the words when nothing would be left but callings, fillers or his own name ("thanks bhai", "shukriya Hudhud", "haha"): the
 *    sentence is read whole, as before. A thanks with only its own courtesy beside it is the thanks, as before: "shukriya, kuch nahi"
 *    (nothing more), "thank you very much indeed my friend", "shukriya, rehmat ho aap par", what it is for ("thanks for the help",
 *    "madad ke liye shukriya", "সাহায্যের জন্য ধন্যবাদ"), and a thanks closing talk alone ("theek hai, shukriya");
 *  - "in detail" in front, and the detail words that are a question's own noun ("details", "everything", "explain"): only the
 *    phrases that are plainly "in detail" are set aside, and only behind the question ([Core.detail] tells the caller one was).
 */
internal object HudhudQuiet {

    /** The sentence to read ([text]) and whether an "in detail" was set aside behind it ([detail]). [text] is [heard] when nothing was. */
    data class Core(val text: String, val detail: Boolean, val thanks: Boolean)

    /**
     * [heard] without the quiet words at its edges ([HudhudQuiet]). [names]: every name the book, the shelf and the staff hold, so a
     * word of a name is never set aside. A word joined to punctuation ("shukriya,", "شکریہ،") is the word; a run of punctuation or an
     * emoji between two quiet words goes with them; punctuation alone at an edge ("!!", "?") stays.
     */
    fun core(heard: String, names: List<Hudhud.Name>): Core {
        val raw = heard.trim().split(SPACE).filter { it.isNotEmpty() }
        if (raw.size < 2) return Core(heard, false, false)
        val said = raw.map { VoiceQuestion.normalise(it) }
        fun named(k: Int) = said[k].split(' ').any { w -> w.isNotEmpty() && Hudhud.wholeWordOf(w, names) }
        // The longest quiet phrase starting (front) or ending (back) at [k]: its length, or 0.
        fun phraseAt(k: Int, front: Boolean, set: Map<Int, Set<String>>): Int {
            for (len in set.keys.sortedDescending()) {
                val from = if (front) k else k - len + 1
                val to = from + len - 1
                if (from < 0 || to >= raw.size) continue
                val words = (from..to).map { said[it] }
                if (words.any { it.isEmpty() || it.contains(' ') }) continue
                if (words.joinToString(" ") in set.getValue(len) && (from..to).none(::named)) return len
            }
            return 0
        }
        fun emoji(k: Int) = said[k].isEmpty() && raw[k].any { !it.isLetterOrDigit() } && LAUGH_EMOJI.any { raw[k].contains(it) }
        var thanks = false
        var thanksFront = false
        // Front: quiet phrases (punctuation-only tokens between them go too).
        var start = 0
        run {
            var k = 0
            while (k < raw.size) {
                if (said[k].isEmpty()) { if (emoji(k)) start = k + 1; k++; continue }
                val len = phraseAt(k, true, FRONT)
                if (len == 0) break
                if ((k until k + len).joinToString(" ") { said[it] } in THANKS_SET) { thanks = true; thanksFront = true }
                k += len
                start = k
            }
        }
        // Back: the same, and the "in detail" phrases.
        var end = raw.size
        var detail = false
        var thanksBehind = false
        run {
            var k = raw.size - 1
            while (k >= start) {
                if (said[k].isEmpty()) { if (emoji(k)) end = k; k--; continue }
                val quiet = phraseAt(k, false, FRONT).takeIf { it > 0 } ?: if (sindhiCalling(k, said)) 1 else 0
                val asked = if (quiet == 0) phraseAt(k, false, DETAIL) else 0
                val len = maxOf(quiet, asked)
                if (len == 0 || k - len + 1 < start) break
                if (asked > 0) detail = true
                if (((k - len + 1)..k).joinToString(" ") { said[it] } in THANKS_SET) { thanks = true; thanksBehind = true }
                k -= len
                end = k + 1
            }
        }
        if (start == 0 && end == raw.size) return Core(heard, false, false)
        val left = (start until end).filter { said[it].isNotEmpty() }
        // Nothing of a question left: callings, fillers, his own name, a laugh's run of punctuation ("thanks bhai", "haha Hudhud"). Read
        // whole, as before — only an "in detail" behind it is set aside ("shukriya tafseel se" is the thanks, never the book's status).
        if (left.isEmpty() || left.all { k -> said[k].split(' ').all { it in EMPTY_REST } }) {
            return if (detail && thanks && end > 0) Core(raw.subList(0, end).joinToString(" "), false, false) else Core(heard, false, false)
        }
        // One word left is no question of its own unless it greets ("shukriya, hello"): "jaldi bolo" is the voice's speed, "jaldi batao"
        // and "haha sunao" ask again, "thanks Kamran" is his account as before — read whole, as they always were.
        if (left.size == 1 && said[left[0]] !in GREET_ONE) return Core(heard, false, false)
        // A thanks behind talk alone ("theek hai, shukriya", "okay so thank you", "hello shukriya"): the thanks closes the talk and is
        // what was said, as before; behind a question ("Kamran ka balance batao, shukriya") it is set aside.
        if (thanksBehind && left.all { k -> said[k].split(' ').all { it in EMPTY_REST || it in TALK_REST } }) return Core(heard, false, false)
        // "Thanks for the help", "terima kasih atas bantuannya", "সাহায্যের জন্য ধন্যবাদ", "madad ke liye shukriya": what the thanks is FOR
        // is no question of its own (the held-out set's thanks rows).
        if (thanksFront && said[left.first()] in FOR_AFTER) return Core(heard, false, false)
        if (thanksBehind && said[left.last()] in FOR_BEFORE) return Core(heard, false, false)
        // "Shukriya, kuch nahi" (thanks, nothing more), "thank you very much indeed my friend", "thanks for today", "shukriya, rehmat ho
        // aap par" (a blessing):
        // the thanks and its courtesy are what was said, as before (HudhudCourtesyTest, HudhudCasualNameTest).
        if (thanks && left.all { k -> said[k].split(' ').all { it in EMPTY_REST || it in NOTHING_MORE || it in COURTESY_TAIL } }) {
            return Core(heard, false, false)
        }
        return Core(raw.subList(start, end).joinToString(" "), detail, thanks)
    }

    private val SPACE = Regex("\\s+")

    /**
     * Sindhi's calling "ادا" (brother) as the sentence's LAST word (16 Dec 2026, BC-1349, batch I): "اڄ ڪيلڪيوليٽر گهڻا دفعا هليو ادا", "اڄ ڪو سامان
     * واپس آيو آهي ادا". The word is also Urdu's "paid" ("ادا کیے"), so the rules read every such question as the money that came in. Only
     * last, in a sentence with no figure (a question, never "Javed ne 500 روپے ادا"), after two words or more: Urdu says its "ادا" with a verb
     * after it.
     */
    private fun sindhiCalling(k: Int, said: List<String>): Boolean =
        k == said.size - 1 && k >= 2 && said[k] in SINDHI_CALLING && said.none { w -> w.any { it.isDigit() } } && said[k - 1] !in PAID_BEFORE

    private val SINDHI_CALLING: Set<String> by lazy { setOf(VoiceQuestion.normalise("ادا")) }
    /** Words after which a last "ادا" is Urdu's "paid" ("… paise ادا", "… رقم ادا"). */
    private val PAID_BEFORE: Set<String> by lazy { listOf("پیسے", "رقم", "قرض", "بل", "پئسا", "رقم", "قرضو").map { VoiceQuestion.normalise(it) }.toSet() }

    /** The laughs written as pictures, wherever they stand at an edge. */
    private val LAUGH_EMOJI = listOf("😂", "😄", "🤣", "😅", "😆", "😁")

    /**
     * The quiet words of the reply plan's table ([HudhudReplyWords.TABLE]) that carry no meaning of their own, by signal: every
     * THANKS and HURRY phrase, the laughs of JOKE (not "joke", "mazaak", "funny": a request's own words), the friend's callings of
     * CASUAL (not the pronouns, not the '^'-marked "bhai", not '='-marked words of one language). The words are read as [norm] writes
     * them.
     */
    private val TABLE_QUIET: List<String> by lazy {
        HudhudReplyWords.TABLE.flatMap { (key, words) ->
            when (key.substringAfter(' ')) {
                "THANKS", "HURRY" -> words.filter { it !in NOT_QUIET }
                "JOKE" -> words.filter { it in LAUGHS }
                "CASUAL" -> words.filter { it.first() != '^' && it.first() != '=' && it !in NOT_QUIET && it !in PRONOUNS }
                else -> emptyList()
            }
        }
    }

    /**
     * Words of THANKS/HURRY/CASUAL rows that are also a question's own word: "fast" (fast-moving goods), Bengali "ওই" (that), and the
     * Farsi HURRY "خلاصه", which [VoiceQuestion.normalise] writes as Urdu's "خلاصہ" — the noun of the app's own chip "آج کا خلاصہ"
     * ("today's summary"): set aside at the end, "آج کا" was left and asked nothing (CI, 22 Dec 2026, HudhudWordsTest).
     */
    private val NOT_QUIET = setOf("fast", "ওই", "রফیক", "رفیق", "خلاصه", "خلاصہ")

    /** The pronouns of the CASUAL rows: "tum kaun ho", "tera naam", "তুমি কে" are questions of their own. */
    private val PRONOUNS = setOf("tum", "tu", "tera", "tumhara", "تم", "تیرا", "تمہارا", "तुम", "तू", "तेरा", "तुम्हारा", "تون", "تنهنجو",
        "তুমি", "তুই", "তোমার", "তোর", "kamu", "lu", "loe", "elo")

    /** The laughs of the JOKE rows (a laugh, never the word "joke"). */
    private val LAUGHS = setOf("haha", "hahaha", "hehe", "lol", "lmao", "ہاہا", "ہاہاہا", "ہی ہی", "हाहा", "हाहाहा", "हेहे", "هاها", "هاهاها",
        "হাহা", "হাহাহা", "হেহে", "هههه", "ههههه", "wkwk", "wkwkwk", "😂", "😄", "🤣")

    /** "Please" said with "mehrbani": "meherbani karke", the whole phrase is the courtesy. */
    private val COURTESY_MORE = listOf("meherbani karke", "meherbani kar ke", "mehrbani karke", "mehrbani kar ke", "مہربانی کر کے",
        "مہربانی کرکے", "मेहरबानी करके", "मेहरबानी कर के", "hahahaha", "hahah", "lolz")

    private val THANKS_SET: Set<String> by lazy {
        HudhudReplyWords.TABLE.filter { it.first.endsWith(" THANKS") }.flatMap { it.second }.map { VoiceQuestion.normalise(it) }.toSet()
    }

    /** Quiet phrases by their length in words, as [VoiceQuestion.normalise] writes them. */
    private val FRONT: Map<Int, Set<String>> by lazy { byLength(TABLE_QUIET + COURTESY_MORE) }

    /**
     * "In detail" said behind a question (only behind it, and only the phrases that are plainly a manner: never "details",
     * "everything", "explain", "sab kuch", a question's own noun or verb).
     */
    private val DETAIL: Map<Int, Set<String>> by lazy {
        byLength(listOf("tafseel se", "tafsil se", "tafseel say", "detail se", "detail mein", "tafseel mein", "in detail", "in details",
            "step by step", "khol ke", "khol kar", "ek ek karke", "ek ek kar ke", "تفصیل سے", "تفصیل میں", "کھول کے", "کھول کر",
            "ایک ایک کر کے", "विस्तार से", "तफ़सील से", "तफसील से", "खोल के", "खोलकर", "खोल कर", "एक एक करके", "تفصيل سان", "بالتفصيل",
            "با جزئیات", "به تفصیل", "secara rinci", "বিস্তারিতভাবে", "বিস্তারিত"))
    }

    private fun byLength(list: List<String>): Map<Int, Set<String>> =
        list.map { VoiceQuestion.normalise(it) }.filter { it.isNotEmpty() }.groupBy { it.split(' ').size }.mapValues { it.value.toSet() }

    /** What is no question when left alone: callings, fillers, his own name, the quiet words themselves. */
    private val EMPTY_REST: Set<String> by lazy {
        (listOf("hudhud", "hoopoe", "ہدہد", "هدهد", "हुदहुद", "হুদহুদ", "bhai", "bhaijaan", "bhaiya", "bhaya", "sir", "janab", "sahab",
            "sahib", "ji", "jee", "dost", "jaan", "jani", "boss", "ustad", "ustaad", "hey", "oye", "oy", "o", "بھائی", "جی", "جناب", "صاحب",
            "سر", "دوست", "भाई", "जी", "जनाब", "साहब", "सर", "दोस्त", "ভাই", "জি", "স্যার", "بھیا", "भैया",
            // "Dear" beside his name (19 Dec 2026, BC-1125): "ممنونم هدهد عزیز" is the thanks, never a calling with the thanks set aside.
            "dear", "عزیز", "عزيز", "العزيز", "عزيزي", "عزیزم", "جان", "جانم", "प्रिय", "প্রিয়") + TABLE_QUIET + COURTESY_MORE)
            .flatMap { VoiceQuestion.normalise(it).split(' ') }.filter { it.isNotEmpty() }.toSet()
    }

    /** A greeting said in one word, which may stand alone after a quiet word ("thanks, hello", "شکریہ، سلام"). */
    private val GREET_ONE: Set<String> by lazy {
        listOf("hello", "hi", "hallo", "helo", "salam", "salaam", "slam", "namaste", "namaskar", "سلام", "ہیلو", "नमस्ते", "नमस्कार", "हेलो",
            "हैलो", "হ্যালো", "নমস্কার", "সালাম", "مرحبا", "درود", "halo").map { VoiceQuestion.normalise(it) }.toSet()
    }

    /** "For" after a thanks in front: thanks for …, terima kasih atas/untuk …, شكرا على …, ممنون برای/از …. */
    private val FOR_AFTER: Set<String> by lazy {
        listOf("for", "atas", "untuk", "buat", "على", "علي", "برای", "از", "বাবদ").map { VoiceQuestion.normalise(it) }.toSet()
    }

    /** "For" closing what a thanks behind it is for: … ke liye shukriya, … کے لیے شکریہ, … के लिए धन्यवाद, … জন্য ধন্যবাদ. */
    private val FOR_BEFORE: Set<String> by lazy {
        listOf("liye", "liay", "lie", "liya", "لیے", "لئے", "لیئے", "लिए", "লিয়ে", "জন্য", "জন্যে", "jonno",
            // "aap ki madad ka shukriya", "مدد کا شکریہ", "मदद का शुक्रिया" (15 Dec 2026, BC-1221): the thanks OF something, read whole as "ke liye" is.
            "ka", "ki", "کا", "کی", "का", "की").map { VoiceQuestion.normalise(it) }.toSet()
    }

    /** The words of talk alone, before a closing thanks: ok, fine, hello, a salaam, goodbye. */
    private val TALK_REST: Set<String> by lazy {
        listOf("ok", "okay", "okk", "so", "acha", "achha", "accha", "theek", "thik", "hai", "haan", "han", "ji", "jee", "hello", "hi", "hey",
            "salam", "salaam", "assalam", "assalamu", "alaikum", "walaikum", "o", "bye", "allah", "hafiz", "khuda", "good", "morning",
            "night", "evening", "well", "sure", "yes", "yeah", "right", "alright", "fine", "great", "nice", "done", "bas",
            "ٹھیک", "ہے", "ہاں", "جی", "اچھا", "سلام", "السلام", "علیکم", "اللہ", "حافظ", "خدا", "بس",
            "ठीक", "है", "हाँ", "हां", "जी", "अच्छा", "नमस्ते", "बस", "ঠিক", "আছে", "হ্যাঁ", "আচ্ছা", "oke", "baik", "ya")
            .map { VoiceQuestion.normalise(it) }.toSet()
    }

    /**
     * The courtesy said with a thanks: "very much indeed my friend", "for today", "for everything", "batane ke liye", "Allah aap par rehmat
     * kare", "bohat bohat". A word outside it ("kharcha", "how", a name) makes the rest a question.
     */
    private val COURTESY_TAIL: Set<String> by lazy {
        listOf("very", "much", "so", "a", "lot", "indeed", "my", "friend", "dear", "again", "for", "now", "everything", "your", "help", "all",
            "the", "you", "u", "it", "this", "that", "kind", "kindly", "great", "nice", "good", "work", "job", "man", "khair", "jazakallah",
            "jazak", "allah", "rehmat", "barkat", "ho", "aap", "ap", "apka", "aapka", "apki", "aapki", "par", "pe", "per", "bohat", "bahut",
            "bohot", "buhat", "zabardast", "bhala", "kare", "karay", "karein", "salamat", "raho", "khush", "sada", "shukar", "mehrbani",
            "meherbani", "bohut", "bht", "boht", "aur", "bhi", "ji", "jee", "today", "time", "support", "info", "information", "answer",
            "aaj", "din", "jawab", "batane", "bataya", "ke", "liye", "madad",
            "بہت", "آپ", "اپ", "پر", "اللہ", "آج", "کے", "لیے", "مدد", "رحمت", "برکت", "ہو", "خوش", "رہو", "سلامت", "کرے", "بھلا", "جزاک", "خیر", "مہربانی", "کا", "کی",
            "बहुत", "आप", "पर", "अल्लाह", "रहमत", "बरकत", "हो", "खुश", "रहो", "सलामत", "करे", "भला", "धन्यवाद")
            .flatMap { VoiceQuestion.normalise(it).split(' ') }.toSet()
    }

    /** "Nothing more" after a thanks: kuch nahi, bas, that's all. */
    private val NOTHING_MORE: Set<String> by lazy {
        listOf("kuch", "kuchh", "nahi", "nahin", "bas", "aur", "bhi", "کچھ", "نہیں", "بس", "اور", "بھی", "कुछ", "नहीं", "बस", "और", "भी",
            "nothing", "else", "that's", "thats", "all", "কিছু", "না").flatMap { VoiceQuestion.normalise(it).split(' ') }.toSet()
    }
}
