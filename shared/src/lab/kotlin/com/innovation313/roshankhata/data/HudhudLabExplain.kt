package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.ui.NumberWords
import java.text.Normalizer

/**
 * The guard over the model's own words (the owner, 23 Dec 2026: every amount, date and name comes from the app's engine; ONLY in the lab
 * build, as [HudhudLabDoor]). The model may say in a sentence or two what the engine's card already shows. [problem] reads that
 * sentence against the card and names the first thing that is not the card's; then the sentence is not shown at all, never mended.
 *
 * It is an allow-list, not a list of lies: a word that is neither on the card nor an ordinary word of the app's own language is refused,
 * so a name nobody thought of is refused too. A true sentence may be refused as well; a false one shown is the fault to avoid.
 */
class HudhudLabExplain(ordinary: Collection<String>) {

    enum class Problem { EMPTY, FIGURE, NUMBER_WORD, DATE, NAME, SIDE, PAIR, NOT }

    /** One line of the card's list. */
    class Row(val name: String, val words: List<String>)

    /**
     * What the engine's card shows: [head] (its label, figure and lines), its [rows], and [about]: the names the engine itself found the
     * question to be about.
     */
    class Card(val head: List<String>, val rows: List<Row> = emptyList(), val about: List<String> = emptyList()) {
        internal val all = head + rows.flatMap { it.words + it.name } + about
    }

    private val known: Set<String> = ordinary.flatMapTo(HashSet()) { tokens(it) }.apply { removeAll(NAMES); addAll(PLAIN) }

    /** Null when the card says it too; else what is wrong. [book]: every name of the book (people, goods, staff). */
    fun problem(text: String, card: Card, book: List<String>): Problem? {
        val said = tokens(text)
        if (said.none { it.any(Char::isLetter) }) return Problem.EMPTY
        val shown = card.all.flatMapTo(HashSet()) { tokens(it) }
        val figures = card.all.flatMapTo(HashSet()) { figures(it) }
        // A figure run into letters ("5k", "3rd", "2x") is never taken apart: only a card that writes it so may say it so.
        if (figures(text).any { it !in figures } || said.any { w -> w.any(Char::isDigit) && w.any(Char::isLetter) && w !in shown }) return Problem.FIGURE
        if (said.any { it in NUMBER_WORDS && it !in shown || VoiceEntry.isNumberWord(it) && it !in shown }) return Problem.NUMBER_WORD
        if (TIMES.any { t -> said.any { it in t } && shown.none { it in t } }) return Problem.DATE
        val bookWords = book.flatMapTo(HashSet()) { n -> tokens(n).filter { it.length > 2 } }
        if (said.any { it.any(Char::isLetter) && it !in shown && (it in bookWords || it !in known && it !in WAYS && it !in NOTS) }) return Problem.NAME
        if (said.any { it in NOTS && it !in shown }) return Problem.NOT
        way(said, card)?.let { return it }
        return pair(text, card)
    }

    /**
     * Who owes whom may be said only in the card's own words, letter for letter ("Aap ne lene hain"): what is left after those words are
     * taken out may hold no word of giving, taking, owing or paying. A card with both ways on it lets nothing of the kind be said.
     */
    private fun way(said: List<String>, card: Card): Problem? {
        if (said.none { it in WAYS }) return null
        val phrases = card.all.map { tokens(it) }.filter { p -> p.any { it in WAYS } && p.size > 1 }.distinct()
        if (card.rows.size > 1 || phrases.isEmpty()) return Problem.SIDE
        var left = said
        for (p in phrases.sortedByDescending { it.size }) {
            while (true) {
                val at = (0..left.size - p.size).firstOrNull { left.subList(it, it + p.size) == p } ?: break
                left = left.subList(0, at) + "." + left.subList(at + p.size, left.size)
            }
        }
        return if (left.any { it in WAYS }) Problem.SIDE else null
    }

    /** On a list, a figure said beside a name must stand in that name's own row (or over the whole list); two names at once are not judged. */
    private fun pair(text: String, card: Card): Problem? {
        if (card.rows.size < 2) return null
        val said = tokens(text)
        val named = card.rows.filter { r -> tokens(r.name).any { it.length > 2 && it in said } }
        if (named.isEmpty()) return null
        if (named.size > 1) return Problem.PAIR
        val own = (card.head + named[0].words + named[0].name).flatMapTo(HashSet()) { figures(it) }
        return if (figures(text).all { it in own }) null else Problem.PAIR
    }

    companion object {
        /** A word as it is compared: small letters, no vowel marks, one spelling of a letter two scripts share, Roman doubles as one. */
        internal fun key(w: String): String {
            val b = StringBuilder()
            for (c in Normalizer.normalize(w, Normalizer.Form.NFKC).lowercase()) {
                val x = when {
                    c in '\u064B'..'\u0652' || c == '\u0670' || c == '\u093C' || c in '\u200B'..'\u200F' || c == '\u0640' -> continue
                    c == '\u064A' || c == '\u0649' -> '\u06CC'
                    c == '\u0643' -> '\u06A9'
                    c == '\u0901' -> '\u0902'
                    else -> c
                }
                if (x in 'a'..'z' && b.isNotEmpty() && b.last() == x) continue
                b.append(x)
            }
            // The Hindi letters with their dot written as one sign (za, fa, rha) are the plain letter here.
            return HINDI_DOT.fold(b.toString()) { s, (a, z) -> s.replace(a, z) }
        }

        private val HINDI_DOT = listOf('\u095B' to '\u091C', '\u095E' to '\u092B', '\u095C' to '\u0921', '\u095D' to '\u0922', '\u0958' to '\u0915', '\u0959' to '\u0916', '\u095A' to '\u0917')

        private fun digits(s: String) = buildString {
            for (c in s) append(when (c) {
                in '\u0660'..'\u0669' -> '0' + (c - '\u0660')
                in '\u06F0'..'\u06F9' -> '0' + (c - '\u06F0')
                in '\u0966'..'\u096F' -> '0' + (c - '\u0966')
                in '\u09E6'..'\u09EF' -> '0' + (c - '\u09E6')
                in '\uFF10'..'\uFF19' -> '0' + (c - '\uFF10')
                '\u066C', '\u060C' -> ','
                '\u066B' -> '.'
                else -> c
            })
        }

        /** Words and numbers, in order; every mark between them is a break. */
        internal fun tokens(s: String): List<String> =
            Regex("[\\p{L}\\p{M}\\p{N}\u200B-\u200F]+").findAll(digits(s)).map { key(it.value) }.filter { it.isNotEmpty() }.toList()

        /** The numbers in [s] by value: "Rs 1,500.00" is 1500. */
        internal fun figures(s: String): List<Double> =
            Regex("[0-9][0-9,]*(\\.[0-9]+)?").findAll(digits(s)).mapNotNull { it.value.replace(",", "").toDoubleOrNull() }.toList()

        private fun set(vararg s: String) = s.flatMap { it.split(' ') }.filter { it.isNotEmpty() }.mapTo(HashSet()) { key(it) }

        /** Every word the app itself writes a number with, 0 to 99 and the big ones, in four ways of writing; and the parts and manifolds. */
        internal val NUMBER_WORDS: Set<String> = HashSet<String>().apply {
            val all = (0..99).map { it.toDouble() } + listOf(100.0, 1_000.0, 100_000.0, 10_000_000.0)
            for (n in all) for (s in listOf(NumberWords.rupeesInWordsRomanUrdu(n), NumberWords.rupeesInWordsEnglish(n), NumberWords.rupeesInWordsHindi(n), NumberWords.rupeesInWords("ur", n))) addAll(tokens(s))
            removeAll(set("rupees rupee rupay rupaye rupe only sirf and faqat aur روپے روپیہ صرف فقط اور रुपये रुपए रुपया मात्र केवल और"))
            addAll(set("ek aik do teen tin char chaar panch paanch che chhe chay chah saat sat aath ath nau no das dus gyara gyarah bara barah tera terah chauda chaudah pandra pandrah " +
                "sola solah satra satrah athara atharah unnis bis bees pachis pachees tis tees chalis chalees pachas pachaas sath saath sattar assi nabbe nave sau so sou hazar hazaar hajar hajaar " +
                "lakh lac lakhs karor crore arab million billion hundred thousand hundreds thousands lakhon hazaron saikron dozen darjan",
                "adha aadha adhi aadhi adhe pauna paune pona pone sawa sava derh dedh deh dhai dhaai sarhe saarhe sadhe saadhe half quarter double triple twice dugna dugni tigna tiguna percent fisad feesad pratishat",
                "سو ہزار لاکھ کروڑ ارب درجن سینکڑوں ہزاروں لاکھوں آدھا آدھی آدھے پونا پونے سوا ڈیڑھ ڈھائی ساڑھے دگنا دگنی تگنا فیصد فی‌صد",
                "सौ हज़ार हजार लाख करोड़ अरब दर्जन सैकड़ों हज़ारों लाखों आधा आधी आधे पौना पौने सवा डेढ़ ढाई साढ़े दुगना दोगुना तिगुना प्रतिशत फीसदी फ़ीसदी पांच छह छः छे नौ"))
        }

        /** Each a time: said only when the card says one of its words. */
        private val TIMES: List<Set<String>> = listOf(
            set("aaj aj today آج आज"), set("kal yesterday tomorrow کل कल"), set("parson parso پرسوں परसों"),
            set("hafta hafte haftay week weeks weekly ہفتہ ہفتے हफ्ता हफ्ते सप्ताह"), set("mahina mahine maheena maheene month months monthly مہینہ مہینے ماہ महीना महीने माह"),
            set("saal sal year years yearly سال साल वर्ष"), set("din day days daily rozana دن روزانہ दिन रोज़ रोज"), set("ghanta ghante hour hours گھنٹہ گھنٹے घंटा घंटे"),
            set("subah morning صبح सुबह"), set("sham shaam evening شام शाम"), set("raat night رات रात"),
            set("january jan janwari جنوری जनवरी"), set("february feb farwari فروری फरवरी"), set("march مارچ मार्च"), set("april اپریل अप्रैल"), set("may مئی मई"), set("june jun جون जून"),
            set("july julai جولائی जुलाई"), set("august aug agast اگست अगस्त"), set("september sep sept sitambar ستمبر सितंबर सितम्बर"), set("october oct aktubar اکتوبر अक्टूबर"),
            set("november nov نومبر नवंबर नवम्बर"), set("december dec disambar دسمبر दिसंबर दिसम्बर"),
            set("muharram محرم"), set("safar صفر"), set("rajab رجب"), set("shaban شعبان"), set("ramzan ramadan رمضان रमज़ान रमजान"), set("shawwal شوال"), set("eid عید ईद"),
            set("monday peer pir پیر सोमवार"), set("tuesday mangal منگل मंगलवार"), set("wednesday budh بدھ बुधवार"), set("thursday jumerat جمعرات गुरुवार"), set("friday juma jumma جمعہ शुक्रवार"),
            set("saturday hafta ہفتہ शनिवार"), set("sunday itwar اتوار रविवार")
        )

        /** Giving, taking, owing, paying: said only in the card's own phrase ([way]). */
        private val WAYS: Set<String> = set(
            "lena lene leni len lenay liya liye li le lunga lenge dena dene deni den denay diya diye di de dega denge dunga deta dete leta lete mila mile mili milna milne milenge milega milna wasool vasool wasooli " +
                "udhar udhaar qarz karz qarza karza qarzdar maqrooz jama wapas ada adaigi baqi baaqi baki bakaya hisab bheja aya aaya aye aaye gaya gaye",
            "owe owes owed owing pay pays paid payable payment give gives gave given get gets got receive receives received receivable due dues debt debtor creditor credit debit borrowed lent collect collected",
            "لینا لینے لینی لیا لیے لی لے دینا دینے دینی دیا دیے دی دے دے گا ملا ملے ملی ملنا ملنے ملیں ملیں گے وصول وصولی ادھار قرض قرضہ قرضدار مقروض جمع واپس ادا ادائیگی باقی بقایا آیا آئے گیا گئے",
            "लेना लेने लेनी लिया लिए ली ले देना देने देनी दिया दिए दी दे मिला मिले मिली मिलना मिलने मिलेंगे वसूल वसूली उधार कर्ज कर्ज़ क़र्ज़ कर्ज़दार जमा वापस अदा भुगतान बाकी बाक़ी बकाया आया आए गया गए"
        )

        /** A "not" turns a true sentence into a false one: only the card's own. */
        private val NOTS: Set<String> = set("nahi nahin nai nahe na mat koi kisi kabhi baghair bina siwaye no not never none nobody nothing without isnt doesnt dont",
            "نہیں نہ مت کوئی کسی کبھی بغیر سوائے", "नहीं नही ना न मत कोई किसी कभी बिना सिवाय")

        /** Small words the app's own texts may not all hold. */
        private val PLAIN: Set<String> = set("ye yeh wo woh is us in un hai hain tha thi the ho hoga ka ki ke ko ne se par mein me aap ap apka apke apki aapka aapke aapki aur ya bhi to toh jo sab kul raqam khata khate paise paisa " +
            "rupay rupaye rs matlab yani mutabiq the this that is are was were of for and or in on at with your you his her their total amount balance account name shows means according result from to a an it all",
            "یہ وہ ہے ہیں تھا تھی تھے کا کی کے کو نے سے پر میں آپ آپکا اور یا بھی تو جو سب کل رقم کھاتہ کھاتے پیسے روپے مطلب یعنی مطابق", "यह ये वह वो है हैं था थी थे का की के को ने से पर में आप आपका आपके और या भी तो जो सब कुल रकम खाता खाते पैसे रुपये मतलब यानी अनुसार")
            // "kul" and "کل": the total and yesterday are one word in Urdu script; the time rule reads it first.

        /** Common names that stand as examples in the app's own texts: never ordinary words. */
        private val NAMES: Set<String> = set("ali raza ahmed ahmad aslam akram karim kareem bilal imran nadeem hassan hussain hasan usman umar omar bashir rashid saleem salim tahir kamran danish ghulam rasool yasin tariq " +
            "iqbal noor malik haji fatima ayesha shabana zainab sana hina rubina parveen anwar asif arif waqas zubair munir waheed fiaz",
            "علی رضا احمد اسلم اکرم کریم بلال عمران ندیم حسن حسین عثمان عمر بشیر راشد سلیم طاہر کامران دانش غلام رسول یاسین طارق اقبال نور ملک حاجی فاطمہ عائشہ شبانہ زینب ثنا حنا انور آصف عارف وقاص زبیر منیر وحید",
            "अली रज़ा रजा अहमद असलम अकरम करीम बिलाल इमरान नदीम हसन हुसैन उस्मान उमर बशीर राशिद सलीम ताहिर कामरान दानिश गुलाम रसूल यासीन तारिक इकबाल नूर मलिक हाजी फातिमा शबाना अनवर आसिफ")

        /** The model's words made ready: one line, cut after the last finished sentence when it ran out of room. Null when nothing whole is left. */
        fun whole(text: String, cut: Boolean): String? {
            val one = text.trim().replace(Regex("\\s+"), " ")
            val t = if (!cut) one else one.substring(0, one.indexOfLast { it in ".!?\u06D4\u0964" } + 1)
            return t.trim().takeIf { it.length >= 8 }
        }
    }
}
