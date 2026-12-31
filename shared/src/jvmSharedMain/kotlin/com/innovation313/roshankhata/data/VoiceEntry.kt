package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.ui.NameSearch
import com.innovation313.roshankhata.ui.NumberWords

/**
 * Reads a spoken sentence and works out what entry it describes.
 *
 * "Bilal ko paanch hazaar diye" has to become a party, an amount, and a
 * direction. All three are guessed here and none is acted on: the owner is
 * shown what was understood and presses Save themselves. This is money, and a
 * microphone in a noisy shop is not a witness worth trusting on its own.
 *
 * Everything below runs on the phone. Only the audio leaves it, and only as
 * far as the system's own speech service — this code never sees the customer
 * list travel anywhere.
 */
object VoiceEntry {

    /** What a sentence turned out to mean. Any field may be missing. */
    data class Parsed(
        val partyName: String?,
        val amount: Double?,
        /** true = the shop gave, false = the shop received, null = unclear. */
        val isGiven: Boolean?,
        /**
         * The day the sentence says it happened ([VoiceQuestion.entryDay], 16 Nov 2026): "kal", "parson", "12/11", "12 November";
         * null: today, as before. The form opens on that day ([Hudhud.entryTime]), never in the future.
         */
        val day: VoiceQuestion.Dated? = null,
        /**
         * The sentence ASKS about money rather than says it moved ([asksAboutMoney], 4 Dec 2026, BC-647): "kya Ali ne 500 diye", "Ali ne
         * 500 kab diye", "kis ne 500 diye". No amount is given ([amount] is null), so no form opens on it, on the Khata microphone as on
         * Hudhud's; the caller may say it is a question.
         */
        val question: Boolean = false,
        /**
         * The money said is a cheque ([saysCheque], D63, BC-648): "Ahmad ne 5000 ka cheque diya" is a cheque to record on the Cheques
         * page, never a cash payment. Hudhud opens no entry on it; the amount stays (a cheque's sum, never its number: BC-325), and the
         * Khata microphone is to read this flag to take the cheque's way instead of cash (its screen is in :app — see
         * docs/frontdoor-round4-04dec2026.md).
         */
        val cheque: Boolean = false
    )

    // Both scripts, because the recogniser returns whichever the speaker used.
    private val GAVE = listOf(
        "diye", "diya", "di", "dee", "dena", "dene", "de diye", "de dia",
        // As they are typed (the seventh review, P-6, BC-997).
        // (Not a bare "dia": Indonesian's "he", "dia ambil 500".)
        "diay", "diey", "dy diye", "dy dia", "dy diya",
        "دیے", "دیا", "دی", "دیں", "دینا", "دیئے",
        "gave", "give", "given", "paid", "pay", "lent",
        // English "sent" and "transferred" (14 Dec 2026, BC-938): without them "Kamran sent me 500" had no verb of money and its side
        // fell to the learnt sense (read as the shop giving); now "I sent Kamran 500" is the shop giving and "Kamran sent me 500",
        // "sent 500 to me" the shop getting ([customerActs]).
        "sent", "transferred",
        // Hindi and Bengali, as their recognisers write them.
        "दिए", "दिये", "दिया", "दी", "दीं", "देना", "दे दिए", "दे दिया",
        "দিলাম", "দিয়েছি", "দিল", "দিলো", "দিয়েছে", "দেওয়া",
        // Arabic, Persian, Sindhi and Indonesian (9 Oct audit): the app speaks
        // them, so the microphone must hear their "gave" too. "bayar" is
        // here for the reason "paid" is: the shop paid.
        "أعطيت", "اعطيت", "أعطينا", "دفعت", "سلمت", "سلّمت", "أقرضت",
        "دادم", "دادیم", "داده", "پرداختم", "قرض دادم",
        // Farsi's "I / we paid" as two words (15 Dec 2026, BC-1133): "من به Kamran 500 پرداخت کردم" drafted "I got 500". The third
        // person ("Kamran 500 پرداخت کرد") is his paying and stays the shop getting.
        "پرداخت کردم", "پرداخت کردیم",
        "ڏنا", "ڏنو", "ڏني", "ڏنيون", "ڏنم", "ڏيڻا",
        "kasih", "beri", "memberi", "berikan", "bayar", "membayar", "pinjamkan", "meminjamkan"
    )
    private val GOT = listOf(
        "liye", "liya", "li", "mile", "mila", "mili", "wapis", "wasool",
        "liay", "lye", "liey", "lia", "ly liye", "ly liya", "ly lia",
        "aaye", "aya",
        "لیے", "لیا", "لی", "لیں", "ملے", "ملا", "ملی", "واپس", "وصول", "آئے",
        "got", "received", "took", "taken", "collected", "returned", "repaid",
        "लिए", "लिये", "लिया", "ली", "लीं", "मिले", "मिला", "मिली", "वापस", "वसूल", "आए", "आया",
        "পেলাম", "পেয়েছি", "নিলাম", "নিয়েছি", "ফেরত", "জমা",
        "استلمت", "أخذت", "اخذت", "قبضت", "تسلمت", "حصلت", "وصلني",
        "گرفتم", "گرفتیم", "گرفته", "دریافت", "دریافت کردم",
        "ورتا", "ورتو", "ورتي", "ورتم", "مليا", "مليو", "ملي",
        "terima", "menerima", "diterima", "dapat", "mendapat", "ambil", "mengambil",
        // Deliberately here as well as in GAVE. "Gave back" and "paid back"
        // read as both directions at once, so the sentence is reported as
        // unclear and the owner is asked — which is the honest answer, since
        // neither phrase says who handed what to whom.
        "gave back", "paid back"
    )

    /**
     * Urdu and Arabic-Indic digits, so ٥٠٠٠ and ۵۰۰۰ read as 5000 — and the
     * Hindi (५०००) and Bengali (৫০০০) ones, for the same reason.
     */
    private val EASTERN_DIGITS = mapOf(
        '٠' to '0', '١' to '1', '٢' to '2', '٣' to '3', '٤' to '4',
        '٥' to '5', '٦' to '6', '٧' to '7', '٨' to '8', '٩' to '9',
        '۰' to '0', '۱' to '1', '۲' to '2', '۳' to '3', '۴' to '4',
        '۵' to '5', '۶' to '6', '۷' to '7', '۸' to '8', '۹' to '9',
        '०' to '0', '१' to '1', '२' to '2', '३' to '3', '४' to '4',
        '५' to '5', '६' to '6', '७' to '7', '८' to '8', '९' to '9',
        '০' to '0', '১' to '1', '২' to '2', '৩' to '3', '৪' to '4',
        '৫' to '5', '৬' to '6', '৭' to '7', '৮' to '8', '৯' to '9'
    )

    /** Spoken numbers, in the forms a shopkeeper actually uses. */
    private val UNITS = mapOf(
        "ek" to 1.0, "aik" to 1.0, "ایک" to 1.0,
        "do" to 2.0, "دو" to 2.0,
        "teen" to 3.0, "tin" to 3.0, "تین" to 3.0,
        "char" to 4.0, "chaar" to 4.0, "چار" to 4.0,
        "panch" to 5.0, "paanch" to 5.0, "پانچ" to 5.0,
        "che" to 6.0, "chay" to 6.0, "چھ" to 6.0,
        "saat" to 7.0, "سات" to 7.0,
        "aath" to 8.0, "ath" to 8.0, "آٹھ" to 8.0,
        "nau" to 9.0, "no" to 9.0, "نو" to 9.0,
        "das" to 10.0, "dus" to 10.0, "دس" to 10.0,
        "bees" to 20.0, "بیس" to 20.0,
        "pachas" to 50.0, "pachaas" to 50.0, "پچاس" to 50.0,
        // One and a half and two and a half are single words (16 Nov 2026, audit T30: "dedh hazar" was read as 1000,
        // the bare multiplier, a wrong figure with no warning).
        "dedh" to 1.5, "derh" to 1.5, "dairh" to 1.5, "ڈیڑھ" to 1.5, "ڈیڑہ" to 1.5,
        "dhai" to 2.5, "dhaai" to 2.5, "adhai" to 2.5, "arhai" to 2.5, "arhaai" to 2.5,
        "ڈھائی" to 2.5, "اڑھائی" to 2.5, "ڈھائ" to 2.5,

        // English, for an owner who has set the app to English. Written out to
        // nineteen and then by tens, because English says "twenty five" where
        // Urdu says "pachees" — the tens and the units arrive as two words and
        // are added together by the reader below.
        "one" to 1.0, "two" to 2.0, "three" to 3.0, "four" to 4.0,
        "five" to 5.0, "six" to 6.0, "seven" to 7.0, "eight" to 8.0,
        "nine" to 9.0, "ten" to 10.0,
        "eleven" to 11.0, "twelve" to 12.0, "thirteen" to 13.0,
        "fourteen" to 14.0, "fifteen" to 15.0, "sixteen" to 16.0,
        "seventeen" to 17.0, "eighteen" to 18.0, "nineteen" to 19.0,
        "twenty" to 20.0, "thirty" to 30.0, "forty" to 40.0, "fifty" to 50.0,
        "sixty" to 60.0, "seventy" to 70.0, "eighty" to 80.0, "ninety" to 90.0
    )

    /**
     * 11 to 99 spoken in Urdu, both scripts, from NumberWords' own table (25 Nov 2026, BC-316), with the common second
     * spellings of the round ones. Left out on purpose, because each is also an everyday word or a name and this reader
     * adds every number word of the sentence: "saath" (with), "sattar" (the name Sattar), اسی (that very), چون
     * (Farsi "because"); "bara" (big) is never added as 12. Such a number is typed by the owner, as before.
     */
    private val URDU_TENS: Map<String, Double> = run {
        val skip = setOf("saath", "sattar", "اسی", "چون")
        NumberWords.urduTensSpoken().filterKeys { it !in skip } + mapOf(
            "pachis" to 25.0, "pachchees" to 25.0, "gyara" to 11.0, "pandra" to 15.0,
            "tis" to 30.0, "chalis" to 40.0, "pachpan" to 55.0, "assi" to 80.0, "nabbe" to 90.0, "nawe" to 90.0
        )
    }

    private val MULTIPLIERS = mapOf(
        "sau" to 100.0, "سو" to 100.0,
        "hazar" to 1000.0, "hazaar" to 1000.0, "hazār" to 1000.0, "ہزار" to 1000.0,
        "lakh" to 100_000.0, "lac" to 100_000.0, "لاکھ" to 100_000.0,
        // Crore was missing on both sides. A shop that deals in lakhs
        // eventually says the next word up.
        "crore" to 10_000_000.0, "karor" to 10_000_000.0, "کروڑ" to 10_000_000.0,
        "hundred" to 100.0, "thousand" to 1000.0, "million" to 1_000_000.0
    )

    /**
     * Words that change the number after them (16 Nov 2026, audit T30): "sawa sau" 125, "saade teen hazar" 3,500,
     * "paune do lakh" 1,75,000. Applied only when a number word or a scale follows straight after; alone they are
     * ignored (Urdu سوا also means "apart from"). Roman Urdu and Urdu only: other languages' words wait for a native
     * check (T35).
     */
    private val MODIFIERS = mapOf(
        "sawa" to 0.25, "sava" to 0.25, "سوا" to 0.25,
        "saade" to 0.5, "sade" to 0.5, "saadhe" to 0.5, "sadhe" to 0.5, "saarhe" to 0.5, "ساڑھے" to 0.5,
        "paune" to -0.25, "pone" to -0.25, "paunay" to -0.25, "پونے" to -0.25
    )

    /**
     * A scale written on to the digits (16 Nov 2026, audit T30): "5k", "1.5k", "2lac", "5rb". "5k" was read as 5 —
     * the entry form opened with Rs 5. Only letters joined to the figure with no space count ("500 k saman" is "500 ke").
     */
    private val JOINED_SCALE = mapOf("k" to 1000.0)

    private fun joinedScale(letters: String): Double? =
        if (letters.isEmpty()) null else JOINED_SCALE[letters] ?: MULTIPLIERS[letters] ?: DIGIT_MULTIPLIERS[letters]

    /** A figure with its scale joined on ("5k", "2lac"): a number, never part of a name. */
    private fun isJoinedFigure(word: String): Boolean {
        val i = word.indexOfFirst { !it.isDigit() && it != '.' && it != ',' }
        return i > 0 && word[0].isDigit() && joinedScale(word.substring(i)) != null
    }

    /**
     * Scale words in Persian, Arabic and Sindhi, honoured ONLY straight after
     * digits: "۵ هزار" and "5 ألف" are 5000 (1 Oct).
     *
     * Deliberately kept out of [MULTIPLIERS], which [fromWords] also reads.
     * The number words before them (پنج، خمسة، پنج) are not in [UNITS], so
     * "پنج هزار" would be read as a bare هزار — 1000 instead of 5000, a wrong
     * figure with no warning. Unread, that sentence gives no amount and the
     * owner types it, which is the safe outcome. Adding these languages'
     * number words is the real fix, and needs a native speaker to check.
     *
     * Persian and Sindhi write هزار with ه, not Urdu's ہ, so the Urdu entry
     * never matched them. Sindhi's crore is spelled with its own ڪ.
     */
    private val DIGIT_MULTIPLIERS = mapOf(
        "صد" to 100.0, "هزار" to 1000.0, "میلیون" to 1_000_000.0,   // Persian (هزار also Sindhi)
        "مئة" to 100.0, "مائة" to 100.0,                               // Arabic
        "ألف" to 1000.0, "الف" to 1000.0, "آلاف" to 1000.0, "الاف" to 1000.0,
        "مليون" to 1_000_000.0, "ملايين" to 1_000_000.0,
        "لک" to 100_000.0, "ڪروڙ" to 10_000_000.0,                     // Sindhi
        // Hindi, Bengali and Indonesian (21 Oct 2026, the nine-language
        // review): "राम को 5 हज़ार दिए" was read as 5. Speech recognisers in
        // these languages write the figure as digits and the scale as a word.
        "सौ" to 100.0, "हज़ार" to 1000.0, "हजार" to 1000.0, "लाख" to 100_000.0,
        "करोड़" to 10_000_000.0, "करोड" to 10_000_000.0,                // Hindi
        "শ" to 100.0, "শো" to 100.0, "হাজার" to 1000.0, "লাখ" to 100_000.0,
        "লক্ষ" to 100_000.0, "কোটি" to 10_000_000.0,                    // Bengali
        "ratus" to 100.0, "ribu" to 1000.0, "rb" to 1000.0, "juta" to 1_000_000.0,
        "jt" to 1_000_000.0, "miliar" to 1_000_000_000.0                // Indonesian
    ).mapKeys { nfc(it.key) }

    /**
     * Hindi number words in Devanagari (16 Nov 2026, audit T35): एक to दस, बीस, पचास, सौ, हज़ार, लाख, करोड़ as omniglot.com's
     * "Numbers in Hindi" gives them, and डेढ़ (1½), ढाई (2½), सवा (+¼), साढ़े (+½), पौने (−¼) as UNC's "A Door Into Hindi",
     * lesson 14, explains them (both read 16 Nov 2026); छः beside छह (VoiceQuestion's count words). Read only by [fromHindi],
     * which takes a figure only when a scale (सौ, हज़ार, लाख, करोड़) or a rupee word says it is money: दो is also "give", एक
     * also "a".
     */
    private val HINDI_UNITS = mapOf(
        "एक" to 1.0, "दो" to 2.0, "तीन" to 3.0, "चार" to 4.0, "पांच" to 5.0, "पाँच" to 5.0, "छह" to 6.0, "छः" to 6.0,
        "सात" to 7.0, "आठ" to 8.0, "नौ" to 9.0, "दस" to 10.0, "बीस" to 20.0, "पचास" to 50.0, "डेढ़" to 1.5, "ढाई" to 2.5,
        // Eleven to ninety-nine, each a word of its own (R8c-26): "दो सौ साठ" was 200.
        "ग्यारह" to 11.0, "बारह" to 12.0, "तेरह" to 13.0, "चौदह" to 14.0, "पंद्रह" to 15.0, "पन्द्रह" to 15.0, "सोलह" to 16.0, "सत्रह" to 17.0, 
        "अठारह" to 18.0, "उन्नीस" to 19.0, "इक्कीस" to 21.0, "बाईस" to 22.0, "बाइस" to 22.0, "तेईस" to 23.0, "तेइस" to 23.0, "चौबीस" to 24.0, 
        "पच्चीस" to 25.0, "छब्बीस" to 26.0, "सत्ताईस" to 27.0, "अट्ठाईस" to 28.0, "अठाईस" to 28.0, "उनतीस" to 29.0, "तीस" to 30.0, "इकतीस" to 31.0, 
        "बत्तीस" to 32.0, "तैंतीस" to 33.0, "चौंतीस" to 34.0, "पैंतीस" to 35.0, "छत्तीस" to 36.0, "सैंतीस" to 37.0, "अड़तीस" to 38.0, 
        "उनतालीस" to 39.0, "चालीस" to 40.0, "इकतालीस" to 41.0, "बयालीस" to 42.0, "तैंतालीस" to 43.0, "चौवालीस" to 44.0, "चवालीस" to 44.0, 
        "पैंतालीस" to 45.0, "छियालीस" to 46.0, "सैंतालीस" to 47.0, "अड़तालीस" to 48.0, "उनचास" to 49.0, "इक्यावन" to 51.0, "बावन" to 52.0, 
        "तिरपन" to 53.0, "चौवन" to 54.0, "पचपन" to 55.0, "छप्पन" to 56.0, "सत्तावन" to 57.0, "अट्ठावन" to 58.0, "अठावन" to 58.0, "उनसठ" to 59.0, 
        "साठ" to 60.0, "इकसठ" to 61.0, "बासठ" to 62.0, "तिरसठ" to 63.0, "चौंसठ" to 64.0, "पैंसठ" to 65.0, "छियासठ" to 66.0, "सड़सठ" to 67.0, 
        "अड़सठ" to 68.0, "उनहत्तर" to 69.0, "सत्तर" to 70.0, "इकहत्तर" to 71.0, "बहत्तर" to 72.0, "तिहत्तर" to 73.0, "चौहत्तर" to 74.0, 
        "पचहत्तर" to 75.0, "छिहत्तर" to 76.0, "सतहत्तर" to 77.0, "अठहत्तर" to 78.0, "उन्यासी" to 79.0, "अस्सी" to 80.0, "इक्यासी" to 81.0, 
        "बयासी" to 82.0, "तिरासी" to 83.0, "चौरासी" to 84.0, "पचासी" to 85.0, "छियासी" to 86.0, "सत्तासी" to 87.0, "अट्ठासी" to 88.0, "अठासी" to 88.0, 
        "नवासी" to 89.0, "नब्बे" to 90.0, "इक्यानवे" to 91.0, "बानवे" to 92.0, "तिरानवे" to 93.0, "चौरानवे" to 94.0, "पचानवे" to 95.0, 
        "पंचानवे" to 95.0, "छियानवे" to 96.0, "सत्तानवे" to 97.0, "अट्ठानवे" to 98.0, "अठानवे" to 98.0, "निन्यानवे" to 99.0
    ).mapKeys { nfc(it.key) }
    private val HINDI_SCALES = mapOf(
        "सौ" to 100.0, "हज़ार" to 1000.0, "हजार" to 1000.0, "लाख" to 100_000.0, "करोड़" to 10_000_000.0, "करोड" to 10_000_000.0
    ).mapKeys { nfc(it.key) }
    private val HINDI_MODIFIERS = mapOf("सवा" to 0.25, "साढ़े" to 0.5, "पौने" to -0.25).mapKeys { nfc(it.key) }
    private val HINDI_RUPEES = setOf("रुपये", "रुपए", "रुपया", "रुपयों", "रु").map { nfc(it) }.toSet()

    /**
     * Indonesian number words (16 Nov 2026, audit T35), as Northern Illinois University's SEAsite "Indonesian numbers made easy"
     * gives them (read 16 Nov 2026): satu to sembilan; se- for one of ten, eleven, a hundred, a thousand (sepuluh, sebelas,
     * seratus, seribu); belas after a unit for eleven to nineteen, puluh for the tens, ratus for the hundreds, ribu for the
     * thousands; juta (a million) as the digit scales already read it, sejuta by the same se- rule. Read only for an
     * Indonesian sentence ("dua" is also Urdu's prayer, "lima" a city), and only with a scale or a rupiah word beside it.
     */
    private val ID_UNITS = mapOf("satu" to 1, "dua" to 2, "tiga" to 3, "empat" to 4, "lima" to 5, "enam" to 6, "tujuh" to 7,
        "delapan" to 8, "sembilan" to 9)
    private val ID_WORDS = ID_UNITS.keys + setOf("sepuluh", "sebelas", "belas", "puluh", "seratus", "ratus", "seribu", "ribu",
        "sejuta", "juta")
    private val ID_RUPIAH = setOf("rupiah", "rp")

    /** One spelling of a word: Hindi's ज़ and ड़ arrive both as one letter and as letter + dot. */
    private fun nfc(s: String): String = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFC)

    /**
     * Persian number words (1 Oct), read ONLY when the microphone was set to
     * Persian ([parse]'s language starts with "fa"). Never mixed into
     * [UNITS]: سی is thirty in Persian but an everyday particle in Urdu
     * ("تھوڑی سی"), and would silently add 30 to an Urdu sentence.
     *
     * Persian joins parts with و ("پنج هزار و پانصد" = 5500); و is not a
     * number word, so the reader simply passes over it. Arabic and Sindhi
     * number words are still NOT read (gender and dual forms in Arabic;
     * Sindhi needs a native speaker) — only their digit + scale forms are.
     */
    private val PERSIAN_UNITS = mapOf(
        "یک" to 1.0, "يك" to 1.0, "دو" to 2.0, "سه" to 3.0, "چهار" to 4.0, "پنج" to 5.0,
        "شش" to 6.0, "هفت" to 7.0, "هشت" to 8.0, "نه" to 9.0, "ده" to 10.0,
        "یازده" to 11.0, "دوازده" to 12.0, "سیزده" to 13.0, "چهارده" to 14.0,
        "پانزده" to 15.0, "شانزده" to 16.0, "هفده" to 17.0, "هجده" to 18.0,
        "هیجده" to 18.0, "نوزده" to 19.0,
        "بیست" to 20.0, "سی" to 30.0, "چهل" to 40.0, "پنجاه" to 50.0,
        "شصت" to 60.0, "هفتاد" to 70.0, "هشتاد" to 80.0, "نود" to 90.0,
        // The hundreds are single words; each counts as a unit, the way
        // "pachees" does, so "پانصد هزار" is 500 thousands.
        "یکصد" to 100.0, "دویست" to 200.0, "سیصد" to 300.0,
        "چهارصد" to 400.0, "پانصد" to 500.0, "ششصد" to 600.0, "هفتصد" to 700.0,
        "هشتصد" to 800.0, "نهصد" to 900.0
    )

    private val PERSIAN_MULTIPLIERS = mapOf(
        // صد folds like "sau": "پنج صد" (written apart) is 500, not 105.
        "صد" to 100.0,
        "هزار" to 1000.0, "میلیون" to 1_000_000.0, "ميليون" to 1_000_000.0
    )

    /**
     * A count written as a word — "do", "teen", "دو", "three", "سه" — or null (3 Nov 2026, the WhatsApp order paste:
     * "do bori DAP"). The same words the spoken amounts are read with; scales ("sau", "hazaar") are not counts here.
     */
    fun countWord(word: String): Double? {
        val w = nfc(word.trim())
        return UNITS[w.lowercase()] ?: UNITS[w] ?: PERSIAN_UNITS[w]
    }

    /**
     * Read [spoken] against the shop's own customer names.
     *
     * [knownNames] is passed in rather than looked up, so this stays pure and
     * can be checked without a database behind it.
     */
    fun parse(spoken: String, knownNames: List<String>, language: String? = null): Parsed = parse(spoken, knownNames, language) { false }

    /** [parse] with the shop's products ([isGoods]): a small figure before one, after a sum, is how many ([withoutCountAfterSum]). */
    internal fun parse(spoken: String, knownNames: List<String>, language: String?, isGoods: (String) -> Boolean): Parsed {
        // The figures of a date are no amount (16 Nov 2026): "Ali ko 12/11 ko 500 diye" was 12 rupees on today's page, on the Khata
        // screen's microphone as on Hudhud's. A word of a name the book holds is never a month ("June Traders").
        val nameWords = knownNames.flatMap { n -> n.split(' ').map { VoiceQuestion.normalise(it) } }.toSet()
        val isName: (String) -> Boolean = { it in nameWords }
        val range = SumWords.range(spoken) != null
        val text = normalise(VoiceQuestion.withoutDate(SumWords.withoutPercent(SumWords.spelt(withoutApology(withoutInvisible(spoken)))), isName))
        val lang = language?.lowercase().orEmpty()
        val persian = lang.startsWith("fa")
        // Indonesian writes thousands with a dot: "5.000" is five thousand (21 Oct).
        val dotGroups = lang.startsWith("id") || lang.startsWith("in")
        val question = asksAboutMoney(spoken)
        val cheque = !question && saysCheque(spoken)
        // The Khata screen's microphone drafts from this reading with no gate of Hudhud's (10 Dec 2026, BC-924, the review's M2): a
        // figure corrected by another ("500 diye, nahi nahi 700 diye") or a second doer's money said after it ("…aur usne Bilal ko 300
        // diye") gives no amount; "X ko 500 mile" (he GOT 500: the shop gave) gives no side.
        val tw = tokenise(text)
        val unsure = correctedOrSecondDoer(tw) || saysWaived(spoken) || spaceSplitFigure(spoken) || range
        return Parsed(
            partyName = findParty(text, knownNames),
            amount = if (question || unsure) null else if (knownNames.isNotEmpty() && unplacedAfterSum(text, nameWords)) null
                else findAmount(withoutOtherNumbers(text, isGoods), persian, dotGroups),
            isGiven = doneBy(tw) { isName(it) || nameWords.isEmpty() && it !in NO_PAYER } ?: if (heGot(tw)) null else findDirection(text),
            day = VoiceQuestion.entryDay(spoken, isName),
            question = question,
            cheque = cheque
        )
    }

    /** "500 paid by Kamran" is his payment, "500 received by Kamran" the shop's (R8c-05); null where nobody of the book is said to have done it. */
    private fun doneBy(w: List<String>, isName: (String) -> Boolean): Boolean? {
        val at = w.indices.firstOrNull { w[it] == "by" && w.getOrNull(it + 1)?.let(isName) == true } ?: return null
        val before = w.subList(0, at)
        return if (before.any { it in BY_HIM_GIVEN }) false else if (before.any { it in BY_HIM_TAKEN }) true else null
    }
    private val NO_PAYER = setOf("me", "us", "cash", "cheque", "check", "bank", "card", "transfer", "phone", "hand", "mistake", "easypaisa", "jazzcash", "online", "the", "a", "my", "now", "tomorrow", "today", "mail", "whatsapp")
    private val BY_HIM_GIVEN = setOf("paid", "given", "sent", "deposited", "returned")
    private val BY_HIM_TAKEN = setOf("received", "taken", "collected", "borrowed")

    /**
     * Whether [spoken] ASKS about money instead of saying it moved (4 Dec 2026, F17 class, BC-647): a question word anywhere — "kab"
     * (when), "kis"/"kisne"/"kaun" (who), "kitne"/"kitna"/"kitni" (how much) and their Urdu, Hindi and Bengali spellings —, the yes/no
     * particle "kya" (Roman "kya", Hindi "क्या" anywhere; "kia" and Urdu "کیا" only first, as "کیا" is also "did": "علی نے 500 جمع
     * کیا" is a statement), English "did", "when", "who", "whom", "how much" first, or a question mark. "Ali ne 500 diye" still says
     * money came; "kya Ali ne 500 diye" asks whether it did, and opens no form to write.
     */
    fun asksAboutMoney(spoken: String): Boolean {
        val raw = nfc(spoken).lowercase()
        if (raw.any { it == '?' || it == '\u061F' }) return true
        val w = tokenise(raw)
        if (w.isEmpty()) return false
        if (w.any { it in QUESTION_ANYWHERE }) return true
        if (w[0] in QUESTION_FIRST) return true
        // Roman "kya"/"kia" is also "kiya" (did) as recognisers spell it: "Ahmad ne 500 jama kya" says he deposited. It asks only when
        // it is not the verb of a noun of money before it ("jama kya", "wasool kya", "entry kya"; the round-4 review's M2).
        for (i in w.indices) if (w[i] in ROMAN_KYA && (i == 0 || w[i - 1] !in KIYA_NOUNS)) return true
        return raw.trimStart().startsWith("how much ")
    }

    /** Words that correct the figure just said ([correctedOrSecondDoer], BC-924). */
    private val CORRECTING = setOf("nahi", "nahin", "nai", "nhi", "no", "not", "wait", "sorry", "balke", "balki", "matlab", "yani", "yaani",
        "ruko", "galat", "ghalat", "actually", "rather", "नहीं", "नही", "बल्कि", "मतलब", "यानी", "रुको", "गलत", "نہیں", "بلکہ", "مطلب", "یعنی",
        "رکو", "غلط", "না", "নয়", "বরং", "মানে", "ভুল")

    /** The gate's shorter words and the apologies (10 Dec 2026, round 5): "Bilal paid 1200, nope, 1300", "माफ़ करना" ([CORRECTING]). */
    private val CORRECTING_MORE: Set<String> by lazy { listOf("nope", "correction", "ruk", "ruken", "sori", "সরি", "সরি", "सॉरी", "سوری", "رکیں", "रुकिए", "দাঁড়াও", "নাহ",
        "maaf", "maafi", "muaf", "muaaf", "maf", "pardon", "oops", "माफ़", "माफ", "माफी", "माफ़ी", "क्षमा", "معاف", "معافی", "দুঃখিত", "মাফ", "ক্ষমা")
        .flatMap { tokenise(normalise(it)) }.toSet() }

    /** Pauses and take-backs of more than one word between two figures ([correctedOrSecondDoer], round 5). */
    private val CORRECTING_PHRASES: List<List<String>> by lazy {
        listOf("i mean", "matlab ke", "ek minute", "ek min", "ek mint", "ek second", "ek sec", "ek sekand", "one minute", "one second",
            "one sec", "hold on", "my bad", "scratch that", "एक मिनट", "एक सेकंड", "एक सेकेंड", "ایک منٹ", "ایک سیکنڈ", "এক মিনিট", "এক সেকেন্ড")
            .map { tokenise(normalise(it)) }
    }

    /** A man's pronoun as a doer, said after the first figure ([correctedOrSecondDoer]): usne, us ne, उसने, اس نے, he, she, সে. */
    private val THIRD_DOERS = setOf("usne", "usnay", "unhone", "उसने", "उन्होंने", "اسنے", "he", "she", "they", "সে", "তিনি")
    private val THIRD_BEFORE_NE = setOf("us", "un", "اس", "ان", "उस", "उन")
    private val NE_WORDS = setOf("ne", "nay", "نے", "ने")

    /** Whether two figures stand with a correction between them or a man's pronoun doing after the first (BC-924). */
    private fun correctedOrSecondDoer(w: List<String>): Boolean {
        val figs = w.indices.filter { i -> w[i].any { it.isDigit() } }
        if (figs.size < 2) return false
        val between = (figs.first() + 1 until figs.last())
        if (between.any { w[it] in CORRECTING || w[it] in CORRECTING_MORE }) return true
        if (CORRECTING_PHRASES.any { p -> p.isNotEmpty() && between.any { i -> i + p.size <= figs.last() && p.indices.all { k -> w[i + k] == p[k] } } }) return true
        // A man's pronoun giving TO somebody named after it ("usne Bilal ko 300 diye", "and he gave Bilal 300"); "usne 300 diye" is the
        // first man's own payment and stays.
        return (figs.first() + 1 until w.size).any { i ->
            val pronoun = w[i] in THIRD_DOERS || (w[i] in THIRD_BEFORE_NE && w.getOrNull(i + 1) in NE_WORDS)
            pronoun && ((i + 1 until w.size).any { k -> w[k] in KO_WORDS } || (w.getOrNull(i + 1) in setOf("gave", "paid", "sent") &&
                w.getOrNull(i + 2)?.let { x -> x !in setOf("me", "us", "back", "it", "the", "a") && x.none { it.isDigit() } } == true))
        }
    }

    /**
     * Whether [spoken] waives, writes off or discounts money (10 Dec 2026, BC-928): "Bilal ke 500 maaf kar diye", "300 chhod diye", "200
     * ki chhoot di", "discount", "rebate", "waived", "wrote off", "forgave", "let go of", "माफ़ कर दिए", "छोड़ दिए", "معاف کر دیے",
     * "چھوڑ دیے", "মাফ করে দিলাম", "ছেড়ে দিলাম", "ছাড়". No money moved: nothing is drafted (it drafted "gave 500" and raised his balance).
     * An apology ("maaf kijiye", "माफ़ कीजिए", "মাফ করবেন", "maafi chahta hoon") is no waiver: it is read by the correction rules.
     */
    fun saysWaived(spoken: String): Boolean {
        val w = tokenise(normalise(spoken))
        if (w.isEmpty()) return false
        for (i in w.indices) {
            if (w[i] in WAIVE_WORDS) return true
            if (w[i] in FORGIVE_STEMS && w.getOrNull(i + 1) !in APOLOGY_AFTER) return true
            // "Let Danish off 400", "let him off": "let" with "off" a few words on.
            if (w[i] == "let" && (i + 1..minOf(i + 4, w.size - 1)).any { w[it] == "off" }) return true
        }
        // "Cancelled Waqas's 500 debt": a cancel with a debt word.
        if (w.any { it in CANCEL_WORDS } && w.any { it in DEBT_WORDS }) return true
        if (WAIVE_PHRASES.any { p -> w.indices.any { i -> i + p.size <= w.size && p.indices.all { k -> w[i + k] == p[k] } } }) return true
        // "Zubair ka 1000 khatam kar diya", "…khatam ho gaya", "ख़त्म कर दिए": an amount closed — written off or paid off, no word says
        // which and no word says who gave (round 5c). Only in the figure's own clause: "500 diye, hisaab khatam" is the 500 paid.
        return VoiceQuestion.moneyClauses(spoken).any { c -> c.any { it.isDigit() } && tokenise(normalise(c)).any { it in CLOSED_WORDS } }
    }

    /** "Khatam" and its kin, read in a figure's own clause ([saysWaived]). */
    private val CLOSED_WORDS: Set<String> by lazy {
        listOf("khatam", "khatm", "khattam", "ख़त्म", "खत्म", "ختم", "খতম").flatMap { tokenise(normalise(it)) }.toSet()
    }

    private val CANCEL_WORDS: Set<String> by lazy {
        listOf("cancel", "cancelled", "canceled", "cancelling", "forgo", "forgone").flatMap { tokenise(normalise(it)) }.toSet()
    }

    private val DEBT_WORDS: Set<String> by lazy {
        listOf("debt", "debts", "dues", "due", "loan", "udhaar", "udhar", "qarz", "qarza", "बकाया", "उधार", "قرض", "ادھار", "বাকি", "ধার")
            .flatMap { tokenise(normalise(it)) }.toSet()
    }

    /**
     * A figure split by a space before a run of zeros ("Rafiq ko 12 00 diye": 12, or 1200?, round 5c): no amount can be trusted. A
     * run of two or more zeros after a space, straight after a figure, in the sentence as said.
     */
    internal fun spaceSplitFigure(spoken: String): Boolean = SPACE_SPLIT.containsMatchIn(spoken)

    private val SPACE_SPLIT = Regex("(?<![\\p{Nd},.\u066C\u060C])\\p{Nd}+[ \\t\u00A0]+[0\u0660\u06F0\u0966\u09E6]{2,}(?![\\p{Nd}])")

    /**
     * [s] with a figure's grouping commas taken out where the figure groups as money ([wellGrouped]: "1,500", "1,25,000", "۱٬۵۰۰"), so a
     * reader that splits at punctuation sees one figure; a malformed grouping ("1,20,00") is left as it was. A run that may as well be a
     * list of sums ("500,600": [listLike], BC-931) is joined here too, as every reader reads it; Hudhud asks which was meant before an
     * entry is drafted from it (Hudhud.amountFirst), so this joining is never the last word on such a figure.
     */
    internal fun groupsJoined(s: String): String = COMMA_RUN.replace(s) { m ->
        val v = m.value
        val latin = Digits.toLatin(v).replace('\u066C', ',').replace('\u060C', ',')
        if (wellGrouped(latin)) v.filter { it.isDigit() } else v
    }

    private val COMMA_RUN = Regex("(?<![\\p{Nd}])\\p{Nd}+(?:[,\u066C\u060C]\\p{Nd}+)+(?![\\p{Nd}])")

    /**
     * A run of digits and commas as written ([text]), its digits as one sum ([joined], written [joinedText]), each group as a sum of
     * its own ([parts]) and, for a language whose comma marks decimals, its value read so ([decimal]) \u2014 [listLike].
     */
    internal class ListLike(val text: String, val joinedText: String, val joined: Double, val parts: List<Double>, val decimal: Double?)

    /**
     * The figures of [s] that may be one grouped sum or a list of sums (14 Dec 2026, BC-931, the owner's decision of 12 Dec): written
     * with "," or the Urdu "\u060C" between groups, the first group three digits not starting with 0 and every group after it three digits not
     * starting with 0 \u2014 "500,600", "120,500", "500,600,700", "\u06F5\u06F0\u06F0\u060C\u06F6\u06F0\u06F0", "\u096B\u0966\u0966,\u096C\u0966\u0966". [groupsJoined] makes each one sum ("Rafiq ko 500,600
     * diye" read 500600); only the shape is read here, and the entry asks which was meant. NOT listed, as no list is written so:
     *  - a first group of one or two digits ("1,500", "25,600", "1,25,000"): a sum of one or two figures before a three-figure one is
     *    not how two sums are written, and those are the shop's everyday amounts;
     *  - a group of "000" or starting with 0 ("500,000", "250,050"): no sum is written "000" or "050";
     *  - a group of two digits ("1,25,000", the lakh grouping) or a malformed one ("25,0000": no amount at all, BC-923);
     *  - the Arabic thousands mark "\u066C" (U+066C): a thousands mark only, never a list's comma;
     *  - paise after the run ("500,600.50") belong to its last group: still listed (500,600.50, or 500 and 600.50).
     */
    internal fun listLike(s: String): List<ListLike> = COMMA_RUN.findAll(s).mapNotNull { m ->
        val v = m.value
        if ('\u066C' in v) return@mapNotNull null
        val groups = Digits.toLatin(v).split(',', '\u060C')
        if (groups.size < 2 || groups.any { it.length != 3 || it[0] == '0' || it.any { c -> c !in '0'..'9' } }) return@mapNotNull null
        val paise = PAISE_AFTER.find(s.substring(m.range.last + 1))?.value?.let { Digits.toLatin(it).replace('\u066B', '.') }
            ?.let { "0$it".toDoubleOrNull() } ?: 0.0
        val parts = groups.map { it.toDouble() }.let { p -> p.dropLast(1) + (p.last() + paise) }
        // An Indonesian comma marks decimals: "500,600" is 500.6 there (only a run of two groups reads so).
        val decimal = if (groups.size == 2 && paise == 0.0) "${groups[0]}.${groups[1]}".toDoubleOrNull() else null
        ListLike(v, v.filter { it.isDigit() }, groups.joinToString("").toDouble() + paise, parts, decimal)
    }.toList()

    /** Paise written straight after a figure ([listLike]): ".50", "\u066B50". */
    private val PAISE_AFTER = Regex("^[.\u066B]\\p{Nd}{1,2}(?![\\p{Nd}])")

    /**
     * [s] with an apology said as a frame taken out ("Pardon me, gave Noman 300", "Excuse me, …", round 5c): its "me" is no side.
     * Only these frames; a waiver ("pardoned", "forgave") stays.
     */
    internal fun withoutApology(s: String): String {
        val plain = handedAsGave(s)
        if (APOLOGY_FRAME.containsMatchIn(plain).not()) return plain
        return APOLOGY_FRAME.replace(plain, " ").trim()
    }

    /**
     * English says "gave" in many ways (31 Dec 2026, BC-3945): "Kamran handed me 1200", "passed me", "slipped me", "brought me", "wired us" had no
     * verb of money, so the side fell to the learnt sense, which drafted the shop GIVING. Read as "gave" ("handed back" as "returned"), before
     * every reader, so all that is known of "gave" holds for them too. Only with a figure in the sentence; "brought" only before "me" or "us"
     * ("I brought 1200 from Kamran" is the shop's own), and "passed" never as "passed away" or "passed the exam".
     */
    private fun handedAsGave(s: String): String {
        if (s.none { it.isDigit() } || !HANDED.containsMatchIn(s)) return s
        return HANDED.replace(HANDED_BACK.replace(s, "returned"), "gave")
    }

    private val HANDED_BACK = Regex("(?i)\\b(handed|passed)\\s+back\\b")
    private val HANDED = Regex("(?i)\\b(handed\\s+over|handed|wired|slipped|passed\\s+over|passed(?!\\s+(away|out|by|the|on|an?|his|her|my)\\b)|brought(?=\\s+(me|us)\\b)|dropped\\s+off(?=\\s+.*\\d))\\b")

    private val APOLOGY_FRAME = Regex("(?i)\\b(pardon me|excuse me|forgive me|sorry to bother)\\b[,.!]?")

    /** Words that are a waiver wherever they stand ([saysWaived]). */
    private val WAIVE_WORDS: Set<String> by lazy {
        listOf("chhoot", "chhut", "chut", "rebate", "discount", "discounted", "waive", "waived", "waiver", "waiving", "forgave", "forgiven",
            "writeoff", "rahm", "riayat", "riyayat", "riaayat", "rayat", "concession", "pardoned", "छूट", "रियायत", "डिस्काउंट",
            "چھوٹ", "رعایت", "ڈسکاؤنٹ", "ڈسکاونٹ", "ছাড়", "মওকুফ", "রেয়াত", "ডিসকাউন্ট").flatMap { tokenise(normalise(it)) }.toSet()
    }

    /** "Maaf" and its kin: a waiver unless an apology's verb follows ([saysWaived]). */
    private val FORGIVE_STEMS: Set<String> by lazy {
        listOf("maaf", "muaf", "muaaf", "maf", "maafi", "माफ़", "माफ", "माफी", "माफ़ी", "معاف", "معافی", "মাফ", "ক্ষমা", "forgive")
            .flatMap { tokenise(normalise(it)) }.toSet()
    }

    /** The verbs of an apology after "maaf" ([saysWaived]): maaf kijiye, maafi chahta hoon, माफ़ कीजिए, معاف کیجئے, মাফ করবেন. */
    private val APOLOGY_AFTER: Set<String> by lazy {
        listOf("karna", "kijiye", "kijiyega", "kijie", "kijiega", "kariye", "karein", "karen", "karo", "kare", "chahta", "chahti", "chahte",
            "mangta", "mangti", "करना", "कीजिए", "कीजिये", "करें", "करो", "चाहता", "चाहती", "کرنا", "کیجئے", "کیجیے", "کریں", "کرو", "چاہتا",
            "চাই", "করবেন", "করো", "me", "please").flatMap { tokenise(normalise(it)) }.toSet()
    }

    /** Waivers said in more than one word ([saysWaived]). */
    private val WAIVE_PHRASES: List<List<String>> by lazy {
        listOf("chhod diye", "chhod diya", "chhod di", "chhor diye", "chhor diya", "chod diye", "chod diya", "chor diye", "chor diya",
            "chhod dein", "chhod do", "chhod den", "chhod dena", "chhor dein", "chhor do", "chhor dena", "chod dein", "chod do",
            "jaane do", "jane do", "jaane den", "jaane dein", "kam kar diye", "kam kar diya", "kam kar di", "kam kiye", "kam kiya", "kam kardiye",
            "write off", "wrote off", "written off", "writing off", "let go", "let it go", "छोड़ दिए", "छोड़ दिया", "छोड़ दी", "छोड दिए",
            "छोड़ दिये", "छोड दिया", "छोड दिये", "छोड़ दो", "छोड दो", "जाने दो", "कम कर दिए", "कम कर दिया", "چھوڑ دیے", "چھوڑ دیا", "چھوڑ دی",
            "چھوڑ دیئے", "چھوڑ دو", "چھوڑ دیں", "جانے دو", "کم کر دیے", "کم کر دیا", "ছেড়ে দিলাম", "ছেড়ে দিয়েছি", "ছেড়ে দিল", "ছেড়ে দিয়েছে",
            "ছেড়ে দিলো", "ছেড়ে দাও", "কমিয়ে দিলাম", "কম করে দিলাম").map { tokenise(normalise(it)) }
    }

    /** "X ko 500 mile" with no "se", "mujhe" or "wapas": he got it — the shop gave, the reading says the shop got (BC-924). */
    private fun heGot(w: List<String>): Boolean =
        w.any { it in KO_WORDS } && w.any { it in GOT_WORDS } && w.none { it in FROM_WORDS || it in ME_WORDS || it in BACK_WORDS }

    private val KO_WORDS = setOf("ko", "کو", "को")
    private val GOT_WORDS = setOf("mile", "mila", "mili", "मिले", "मिला", "मिली", "ملے", "ملا", "ملی")
    private val ME_WORDS = setOf("mujhe", "hamein", "humein", "mujhko", "مجھے", "ہمیں", "मुझे", "हमें")

    /** Roman spellings of the yes/no "kya" that are also "kiya" (did) ([asksAboutMoney]). */
    private val ROMAN_KYA = setOf("kya", "kyaa", "kia")

    /** Nouns whose verb is "kiya" (did): "jama kiya", "wasool kiya", "adaa kiya", "entry kiya" ([asksAboutMoney]). */
    private val KIYA_NOUNS = setOf("jama", "jamaa", "wasool", "wasul", "wusool", "adaa", "ada", "udhaar", "udhar", "payment", "transfer",
        "entry", "deposit", "receive", "recieve", "cash", "clear", "band", "khatam", "maaf", "save", "darj")

    /** Words that make a sentence a question wherever they stand ([asksAboutMoney]). */
    private val QUESTION_ANYWHERE = setOf(
        "kab", "kb", "kis", "kisne", "kisnay", "kisney", "kaun", "kon", "koun", "kitne", "kitna", "kitni", "kitnay",
        "kitney", "kitnaa", "kinne",
        "کب", "کس", "کسنے", "کون", "کتنے", "کتنا", "کتنی",
        "क्या", "कब", "किस", "किसने", "कौन", "कितने", "कितना", "कितनी",
        "কি", "কবে", "কত"
    )

    /** Words that make a sentence a question only as its first word ([asksAboutMoney]): elsewhere they also say "did". */
    private val QUESTION_FIRST = setOf("کیا", "did", "when", "who", "whom")

    /**
     * Whether [spoken] says the money was a cheque (D63, BC-648): "cheque", "check", "chek", "چیک", "चेक", "চেক". A document's number
     * after the word is no amount anyway ([withoutOtherNumbers]); this keeps the amount of the cheque itself off a cash entry.
     */
    fun saysCheque(spoken: String): Boolean {
        val w = tokenise(nfc(spoken).lowercase())
        // "Check kar lena", "چیک کرو", "चेक करो" is checking, not a cheque (the round-4 review's M3): the word followed by a verb of doing.
        return w.indices.any { i -> w[i] in CHEQUE_WORDS && w.getOrNull(i + 1) !in CHECK_DOING }
    }

    private val CHECK_DOING = setOf("kar", "karo", "karna", "karne", "karen", "karein", "kijiye", "karlo", "karlena", "kro", "krna",
        "krlo", "ho", "hua", "kiya", "kya", "it", "the", "this", "that", "please", "out", "karwa", "karwao",
        "کر", "کرو", "کرنا", "کرنے", "کریں", "کیجیے", "کرلو", "ہو", "ہوا", "کیا", "کروا", "कर", "करो", "करना", "करने", "करें", "कीजिए", "करलो",
        "हो", "हुआ", "किया", "करवा", "করো", "করুন")

    private val CHEQUE_WORDS = setOf("cheque", "cheques", "check", "chek", "chq", "چیک", "چیکس", "چك", "चेक", "চেক")

    private fun normalise(s: String): String {
        val sb = StringBuilder()
        for (ch in nfc(s).lowercase()) sb.append(
            when (ch) {
                // Arabic and Persian figures group with ٬ and take ٫ as the
                // decimal point: "٥٬٠٠٠" was read as 5 (21 Oct).
                '\u066C' -> ','
                '\u066B' -> '.'
                else -> EASTERN_DIGITS[ch] ?: ch
            }
        )
        return URDU_COMMA_IN_FIGURE.replace(sb, ",")
    }

    private val URDU_COMMA_IN_FIGURE = Regex("(?<=\\d)\u060C(?=\\d)")

    /**
     * The figures of [text] that are no amount of money, blanked out before an amount is looked for (Marhala 1, 25 Nov 2026):
     *
     * - a phone number (BC-324): "Ali Raza ko 03001234567 diye" was an entry of Rs 3,001,234,567, "0300 1234567" of Rs 300 and
     *   "+92 300 1234567" of Rs 92 — on the Khata microphone as in Hudhud. A number with a country code ("+92 …", "0092 …"), a
     *   number that starts with 0 and runs to nine digits or more, written whole or in groups ("0300 1234567", "042-35761234"),
     *   an identity card's 5-7-1 ("35202-1234567-1"), any run of ten digits or more, and a figure of four digits or more with a
     *   leading 0 ("0300"): none is ever a sum a shop says.
     * - a document's own number (BC-325): "Ali Raza ko invoice 1234 diya" was Rs 1,234, "Ali Raza ne invoice 1234 ke 500 diye"
     *   Rs 1,234 instead of 500, "receipt no 77" Rs 77. The figure after a document's word (invoice, bill, receipt, challan,
     *   order, cheque… in the nine languages), after "no / number / #", or an app series written whole ("INV-1234", "RK-000013").
     *   "Bill 500 ka" is still 500: after a document's word alone, the only figure of the sentence followed by "ka / of" is the
     *   bill's sum.
     * - a count of goods (BC-808, 8 Dec 2026): "Ali Raza ne 2 bori urea li" was an entry of Rs 2 and "urea 20 bori Ali Raza ko di"
     *   Rs 20. A figure before a unit of goods ([GOODS_UNITS]: bori, bag, kg, gram, ml, litre, piece, dozen, box, thaila, packet,
     *   bottle, dabba, carton, maund, acre…, in the three scripts; a tin and a "man" only in their place, BC-822, BC-826), or joined
     *   to it ("20bori"), is how much was taken. A price of each one ("4500 ki bori" with a count said, "500 each", "500 ki har ek",
     *   "bori 4500 ki 3", BC-824) is never the sum: "2 bori urea 9000 ki" is 9,000, and with no other figure there is no amount at
     *   all (the form asks for it; a price is never multiplied out of a count). With no count said, "9000 ki bori" is the price of
     *   the one bag, which is the amount (BC-825). [goodsReading] reads them all.
     *
     * Figures are only blanked (a space), never moved, so the amount reader reads the rest as before. All numbers in tests are
     * invented (lesson 80).
     */
    internal fun withoutOtherNumbers(text: String): String = withoutOtherNumbers(text) { false }

    private fun withoutOtherNumbers(text: String, isGoods: (String) -> Boolean): String {
        var t = withoutTimeCounts(withoutGoodsCounts(withoutCountAfterSum(text, isGoods), isGoods))
        for (rx in PHONE_LIKE) t = rx.replace(t) { m -> " ".repeat(m.value.length) }
        t = SERIES.replace(t) { m -> " ".repeat(m.value.length) }
        // The word for "number" goes with its figure: Roman Urdu's "no" is also nine ("no sau"), and "receipt no 77" read Rs 9.
        t = NUMBERED.replace(t) { m -> " ".repeat(m.value.length) }
        val figures = FIGURE_RUN.findAll(t).count()
        t = AFTER_DOC.replace(t) { m ->
            val fig = m.groups[1]!!
            val after = t.substring(fig.range.last + 1).trimStart().split(' ').firstOrNull().orEmpty()
            val billsSum = figures == 1 && after in OF_WORDS
            if (billsSum) m.value else m.value.substring(0, fig.range.first - m.range.first) + " ".repeat(fig.value.length)
        }
        return t
    }

    private val PHONE_LIKE = listOf(
        // A country code, then nine to eleven more digits in any grouping, the shortest that ends a number.
        Regex("(?<![\\d+])(?:\\+|00)\\d{1,3}(?:[ \\-]?\\d){9,11}?(?!\\d)"),
        // An identity card's 5-7-1.
        Regex("(?<![\\d])\\d{5}-\\d{7}-\\d(?!\\d)"),
        // A leading 0, a code of two to four more digits, six to eight digits: 0300 1234567, 0300-1234567, 03001234567, 042 35761234.
        Regex("(?<![\\d.,])0\\d{2,4}(?:[ \\-]?\\d){6,8}?(?![\\d])"),
        // Ten digits or more in one run, and four or more after a leading 0: an account, a phone, a code — never a spoken sum.
        Regex("(?<![\\d.,])\\d{10,}(?![\\d.,])"),
        Regex("(?<![\\d.,])0\\d{3,}(?![\\d.,])")
    )

    /** The app's own document series written whole: RK-000013, INV-12, S-4, R-2, PO-9, Q-1, PI-3, SO-5, DC-7 (with a device letter or not). */
    private val SERIES = Regex("(?<![\\p{L}\\d])(?:rk|inv|po|so|dc|pi|q|s|r)-\\d+(?:-[a-z])?(?![\\d])")

    /** "no 77", "number 1234", "#1234", "نمبر 12": the figure after a word for a number is a number, not money. */
    private val NUMBERED = Regex("(?:(?<![\\p{L}])(?:no|no\\.|number|num|nomor|nambar|نمبر|नंबर|नम्बर|নম্বর|شماره)\\s*[:#]?\\s*|#\\s*)(\\d+)")

    private val FIGURE_RUN = Regex("\\d[\\d,]*(\\.\\d+)?")

    /** A document's word, then its figure ("invoice 1234", "bill 4521", "رسید 12", "فاتورة 55"). */
    private val AFTER_DOC = Regex(
        "(?<![\\p{L}])(?:invoice|invoices|inv|bill|bil|receipt|raseed|rasid|challan|chalan|voucher|slip|order|cheque|chq|" +
            "انوائس|بل|رسید|رسيد|چالان|واؤچر|آرڈر|چیک|चालान|इनवॉइस|बिल|रसीद|ऑर्डर|चेक|বিল|ইনভয়েস|রসিদ|চালান|চেক|" +
            "فاتورة|الفاتورة|إيصال|الإيصال|شيك|الشيك|فاکتور|چک|faktur|nota|kwitansi|struk|cek)\\s*[:#]?\\s*(\\d+)(?![\\d.,]\\d)"
    )

    /**
     * Units of goods (BC-812, BC-808, BC-822): a figure before one is a count of goods, never money. ONE list for every reader that
     * asks — the amount ([withoutGoodsCounts], the Khata microphone and Hudhud alike), Hudhud's stock reader (`Hudhud.unitQuantity`)
     * and the goods kept for the form's note ([goodsSaid]): [goodsReading] reads them all. A unit counts only after a figure or a
     * number word ("2 bori", "do bori"). Weights, volumes, pieces, sacks, dozens and the area a spray is for ("5 acre ki dawai") are
     * all here, in the three scripts. Two units that are also everyday words are counted only in their place: [TIN_UNITS] and
     * [MAN_UNITS].
     */
    internal val GOODS_UNITS: List<String> = listOf(
        "bori", "bora", "boray", "borey", "boriyan", "boriya", "bore", "bag", "bags", "katta", "kattay", "kattey", "carton", "cartons",
        "cartoon", "peti", "petiyan", "dabba", "dabbe", "dibba", "dibbe", "dabbi", "dibbi", "botal", "botlen", "bottle", "bottles", "litre",
        "litres", "liter", "liters", "ltr", "ml", "kg", "kgs", "kilo", "kilogram", "gram", "grams", "gm", "gms", "g", "packet", "packets",
        "pack", "drum", "ton", "maund", "bundle", "piece", "pieces", "pcs", "pc", "nag", "adad", "darjan", "darjen", "dozen", "box",
        "boxes", "thaila", "thaile", "thailay", "thailey", "thaili", "gallon", "gallons", "ser", "acre", "acres", "ekar", "killa", "kille",
        "killay", "kanal",
        // Cloth, gold and paper goods (R8c-03): "10 meter kapra diya" was Rs 10.
        "meter", "meters", "metre", "metres", "gaz", "gazz", "foot", "feet", "inch", "inches", "tola", "tolay", "suit", "suits", "jora", "joray", "roll", "rolls", "sheet", "sheets",
        "میٹر", "گز", "فٹ", "انچ", "تولہ", "تولے", "سوٹ", "جوڑا", "جوڑے", "رول", "मीटर", "गज", "फुट", "इंच", "तोला", "तोले", "सूट", "जोड़ा", "जोड़े", "रोल",
        "بوری", "بوریاں", "بورے", "بورا", "بیگ", "کٹا", "کارٹن", "پیٹی", "ڈبہ", "ڈبے", "ڈبا", "ڈبی", "بوتل", "بوتلیں", "لیٹر", "کلو",
        "گرام", "پیکٹ", "ڈرم", "پیس", "عدد", "درجن", "باکس", "تھیلا", "تھیلے", "تھیلی", "گیلن", "سیر", "ایکڑ",
        "बोरी", "बोरियां", "बोरियाँ", "बोरे", "बोरा", "बैग", "कट्टा", "कार्टन", "पेटी", "डब्बा", "डब्बे", "डिब्बा", "डिब्बे", "बोतल", "बोतलें",
        "लीटर", "लिटर", "मिलीलीटर", "किलो", "ग्राम", "पैकेट", "ड्रम", "टन", "पीस", "नग", "दर्जन", "बॉक्स", "थैला", "थैले", "थैली", "गैलन",
        "सेर", "एकड़"
    )

    /**
     * A tin of ghee or oil (BC-822): Roman "tin" is also "three" ("3000 tin din pehle" is Rs 3,000, three days ago), so a tin is a
     * unit only straight after a figure and with no time word or number word after it ("20 tin ghee", "2 tin 5000 ka"). Urdu's
     * "ٹن" and "ٹین" and Hindi's "टिन" and "टीन" are held the same way.
     */
    internal val TIN_UNITS: List<String> = listOf("tin", "ٹن", "ٹین", "टिन", "टीन")

    /**
     * A maund said as "man" (BC-826): Roman "man" and "mann", Urdu "من" and Hindi "मन" are also the heart ("500 mann se diye",
     * willingly), so they are a unit only when a goods word ([GOODS_NOUNS]) or a price follows ("2 man gandum", "2 mann 4000 ka"), or
     * the verb of the goods moving straight after ([MAN_VERBS]: "2 mann diye" — never Rs 2; "mann se diye" has its "se" between).
     */
    internal val MAN_UNITS: List<String> = listOf("man", "mann", "من", "मन")

    /** The verbs of goods given, taken, sent or come, straight after a maund ([MAN_UNITS]). */
    private val MAN_VERBS: List<String> = listOf(
        "diye", "diya", "di", "dia", "dye", "liye", "liya", "li", "lia", "bheja", "bheje", "bheji", "aaya", "aaye", "aayi", "aya", "aye",
        "ayi", "becha", "beche", "bechi",
        "دیے", "دیئے", "دیا", "دی", "لیے", "لیئے", "لیا", "لی", "بھیجا", "بھیجے", "بھیجی", "آیا", "آئے", "آئی", "بیچا", "بیچے", "بیچی",
        "दिए", "दिये", "दिया", "दी", "लिए", "लिये", "लिया", "ली", "भेजा", "भेजे", "भेजी", "आया", "आए", "आई", "बेचा", "बेचे", "बेची"
    )

    /** Goods sold by the maund or the tin: what may follow [MAN_UNITS] for it to be one ("2 man gandum"). Words, not a book's products. */
    internal val GOODS_NOUNS: List<String> = listOf(
        "gandum", "kanak", "chawal", "chaawal", "dhan", "munji", "makai", "makki", "kapas", "phutti", "cheeni", "chini", "gur", "shakkar",
        "atta", "aata", "chara", "bhoosa", "bhusa", "toori", "khal", "khall", "wanda", "sarson", "chana", "chanay", "daal", "dal", "bajra",
        "jowar", "ghee", "tel", "urea", "dap", "khad", "beej", "aloo", "alu", "piyaz", "pyaz", "namak", "dawai", "spray",
        "گندم", "کنک", "چاول", "دھان", "مونجی", "مکئی", "کپاس", "پھٹی", "چینی", "گڑ", "شکر", "آٹا", "چارہ", "بھوسہ", "توڑی", "کھل",
        "ونڈا", "سرسوں", "چنا", "دال", "باجرہ", "گھی", "تیل", "یوریا", "کھاد", "بیج", "آلو", "پیاز", "نمک", "دوائی",
        "गेहूं", "चावल", "धान", "मक्का", "कपास", "चीनी", "गुड़", "शक्कर", "आटा", "चारा", "भूसा", "खल", "सरसों", "चना", "दाल", "बाजरा",
        "घी", "तेल", "यूरिया", "खाद", "बीज", "आलू", "प्याज", "नमक", "दवाई"
    )

    /**
     * Words of time and the largest count each is said with (BC-829): a figure or number words straight before one is a time — "3 din
     * pehle", "3 din ka udhaar", "10 baje", "2 mahine se", "5 tarikh ko", "do hafte pehle" — never money; and after one, "tin" is three
     * ("3000 tin din pehle"), never a tin of goods (BC-822). A figure past the word's largest count ("500 roz", Rs 500 a day) is no time.
     */
    private val TIME_WORDS_MAX: List<Pair<Int, List<String>>> = listOf(
        366 to listOf("din", "dino", "dinon", "dinoon", "day", "days", "roz", "دن", "دنوں", "روز", "दिन", "दिनों", "रोज़"),
        104 to listOf("hafta", "hafte", "haftay", "hafton", "week", "weeks", "ہفتہ", "ہفتے", "ہفتوں", "हफ़्ता", "हफ़्ते", "हफ्ता", "हफ्ते",
            "हफ्तों"),
        120 to listOf("mahina", "mahine", "mahinay", "maheena", "maheene", "mahinon", "month", "months", "مہینہ", "مہینے", "مہینوں",
            "महीना", "महीने", "महीनों"),
        100 to listOf("saal", "sal", "saalon", "baras", "year", "years", "سال", "سالوں", "برس", "साल", "सालों", "बरस"),
        72 to listOf("ghanta", "ghante", "ghantay", "ghanton", "hour", "hours", "گھنٹہ", "گھنٹے", "घंटा", "घंटे"),
        600 to listOf("minute", "minutes", "minat", "mint", "منٹ", "मिनट"),
        24 to listOf("baje", "bajay", "bajey", "بجے", "बजे"),
        31 to listOf("tareekh", "tarikh", "tareek", "tarik", "tarekh", "تاریخ", "तारीख़", "तारीख")
    )

    /** Each word of [TIME_WORDS_MAX], normalised, with its largest count. */
    private val TIME_MAX: Map<String, Int> by lazy {
        val out = HashMap<String, Int>()
        for ((max, words) in TIME_WORDS_MAX) for (w in words) out[VoiceQuestion.normalise(w)] = max
        out
    }

    private val UNIT_KEYS: Set<String> by lazy { GOODS_UNITS.map { VoiceQuestion.normalise(it) }.toSet() }
    private val TIN_KEYS: Set<String> by lazy { TIN_UNITS.map { VoiceQuestion.normalise(it) }.toSet() }
    private val MAN_KEYS: Set<String> by lazy { MAN_UNITS.map { VoiceQuestion.normalise(it) }.toSet() }
    private val NOUN_KEYS: Set<String> by lazy { GOODS_NOUNS.map { VoiceQuestion.normalise(it) }.toSet() }
    private val MAN_VERB_KEYS: Set<String> by lazy { MAN_VERBS.map { VoiceQuestion.normalise(it) }.toSet() }
    private val TIME_KEYS: Set<String> by lazy { TIME_MAX.keys }

    /** Whether the word [w] (as said, any script) is a unit of goods wherever it stands ([GOODS_UNITS]; not the two held to a place). */
    internal fun isGoodsUnit(w: String): Boolean = w.isNotEmpty() && VoiceQuestion.normalise(w).let { it.isNotEmpty() && it in UNIT_KEYS }

    /** "4500 ki bori", "4500 per bag", "4500 fi bori", "۴۵۰۰ فی بوری": the word between a rate and its unit. */
    internal val RATE_WORDS = setOf("ki", "ka", "ke", "per", "fi", "fee", "har", "a", "کی", "کا", "کے", "فی", "في", "ہر", "की", "का", "के", "प्रति", "हर")

    private val PRICE_NOUNS: Set<String> by lazy { listOf("hisaab", "hisab", "rate", "rait", "ret", "bhao", "bhaav", "bhav", "price", "nirkh", "حساب", "ریٹ", "بھاؤ", "نرخ", "हिसाब", "रेट", "भाव").map { VoiceQuestion.normalise(it) }.toSet() }

    /** "4500 ki bori": the rate words that are only "of" — with no count said, the price of the one unit, which is the total (BC-825). */
    private val OF_WORDS_RATE = setOf("ki", "ka", "ke", "کی", "کا", "کے", "की", "का", "के")

    /** "500 each", "500 fi", "500 per", "500 ki har ek": a price of each one, never a total (BC-824). */
    private val EACH_WORDS = setOf("each", "apiece", "harek", "harik", "fi", "per", "prati", "فی", "في", "ہرایک", "प्रति", "हरेक")
    private val HAR_WORDS = setOf("har", "ہر", "हर")
    private val ONE_WORDS = setOf("ek", "aik", "ایک", "एक")

    /** "500 rupay ki har ek": a word for money between a figure and its rate words. */
    private val MONEY_WORDS = setOf("rs", "rupay", "rupaye", "rupees", "rupee", "rupe", "روپے", "روپیہ", "रुपये", "रुपए", "रुपया")

    /** A number said in words ("do", "teen", "دو", "पांच", "سوا"): the words the amount reader would read as a figure. */
    internal fun isNumberWord(w: String): Boolean {
        val k = nfc(w).lowercase()
        return k in UNITS || k in URDU_TENS || k in PERSIAN_UNITS || k in HINDI_UNITS || k in MODIFIERS || k in HINDI_MODIFIERS ||
            k in MULTIPLIERS || k in HINDI_SCALES || k in PERSIAN_MULTIPLIERS
    }

    /**
     * What a sentence's goods words are (BC-808, BC-822..826), read once for every reader: the amount ([withoutGoodsCounts]), Hudhud's
     * stock reader ([figureCount]) and the goods kept for the form's note ([keep], [goodsSaid]).
     *
     * - [blank]: the words that are no money — a count ("2 bori", "do bori", "20kg"), a tin read as a unit, a price of each one
     *   ("4500 ki bori" with a count said, "500 each", "500 ki har ek", "bori 4500 ki 3"): the amount reader never sees them.
     * - [keep]: the words of the goods, in the order said (the count, its unit, a rate and its words).
     * - [figureCount]: a figure was followed by a unit ("20 bori", "20bori").
     * - [rate]: a price of each one was said and no total — the form asks for the total; a total is never multiplied out.
     */
    internal class GoodsReading(val blank: Set<Int>, val keep: Set<Int>, val figureCount: Boolean, val rate: Boolean)

    /** [goodsReading] of the words of [text] as said (split on spaces, the end's stops off). */
    internal fun goodsReading(text: String): GoodsReading = goodsReading(wordsOf(text))

    /**
     * Goods counted with no unit said (24 Dec 2026, BC-3730, R8c-03): "3 urea diye" of a product of the book, "2 mobile diye" of any shop. The figure is
     * how many, never Rs 3. A price of it ("500 urea ke", "500 mobile load"), a figure of a thousand or more and a way of paying are no count.
     */
    private val COUNTED_NOUNS: List<String> = listOf(
        "mobile", "mobiles", "charger", "chargers", "shirt", "shirts", "kameez", "pant", "pants", "topi", "chadar", "chaddar", "dupatta", "joota", "joote", "juta", "jute", "chappal", "sandal",
        "kursi", "kursiyan", "bulb", "bulbs", "pankha", "pankhe", "battery", "batteries", "tyre", "tyres", "tire", "tires", "pipe", "pipes", "cable", "cables", "murgi", "murgiyan", "bakra", "bakre",
        "bakri", "anda", "ande", "anday", "eggs", "roti", "rotiyan", "naan", "samosa", "samose", "copy", "copies", "kitab", "kitaben", "pencil", "pencils", "plate", "plates",
        "موبائل", "چارجر", "شرٹ", "قمیض", "جوتے", "چپل", "کرسی", "کرسیاں", "بلب", "پنکھا", "پنکھے", "بیٹری", "ٹائر", "پائپ", "مرغی", "مرغیاں", "بکرا", "بکرے", "انڈے", "انڈا", "روٹی", "روٹیاں", "سموسے",
        "کاپی", "کتاب", "کتابیں", "پلیٹ", "मोबाइल", "चार्जर", "शर्ट", "जूते", "चप्पल", "कुर्सी", "कुर्सियां", "बल्ब", "पंखा", "पंखे", "बैटरी", "टायर", "पाइप", "मुर्गी", "मुर्गियां", "बकरा", "बकरे", "अंडे", "अंडा",
        "रोटी", "रोटियां", "समोसे", "कॉपी", "किताब", "किताबें", "प्लेट"
    )
    private val COUNTED_KEYS: Set<String> by lazy { COUNTED_NOUNS.map { VoiceQuestion.normalise(it) }.toSet() }
    /** After a product, these make the figure its price or another thing's ("500 urea wale ko", "500 mobile load"). */
    private val NOT_COUNTED_BEFORE: Set<String> by lazy {
        listOf("wala", "wale", "wali", "load", "recharge", "balance", "account", "number", "bill", "rupay", "rupees", "rs", "والا", "والے", "والی", "لوڈ", "روپے", "वाला", "वाले", "वाली", "रुपये").map { VoiceQuestion.normalise(it) }.toSet()
    }
    private val NOT_AN_ITEM: Set<String> by lazy {
        listOf("cash", "naqd", "nakad", "bank", "online", "cheque", "check", "jazzcash", "easypaisa", "raast", "advance", "udhaar", "udhar", "credit", "کیش", "نقد", "بینک", "چیک", "ادھار", "कैश", "नकद", "बैंक", "चेक", "उधार")
            .map { VoiceQuestion.normalise(it) }.toSet()
    }

    private fun wordsOf(text: String): List<String> =
        text.split(Regex("\\s+")).filter { it.isNotEmpty() }.map { it.trimEnd('.', ',', '،', '۔', '।', '?', '؟', '!') }

    internal fun goodsReading(words: List<String>, isItem: (String) -> Boolean = { false }): GoodsReading {
        val n = words.size
        val keys = words.map { VoiceQuestion.normalise(it) }
        fun key(i: Int) = keys.getOrElse(i) { "" }
        fun figure(i: Int) = words.getOrElse(i) { "" }.let { it.isNotEmpty() && it.first().isDigit() }
        fun joinedOf(i: Int) = words[i].trimStart { it.isDigit() || it == '.' || it == ',' }
        fun bareFigure(i: Int) = figure(i) && joinedOf(i).isEmpty()
        fun numberWord(i: Int) = i in 0 until n && isNumberWord(words[i])
        fun priceAfter(i: Int) = figure(i) || key(i) in EACH_WORDS || (key(i) in RATE_WORDS && figure(i + 1))
        // A unit said as [k] at [i] (the word itself, or the letters joined to a figure); [afterFigure]: a bare figure just before it.
        fun unit(k: String, i: Int, afterFigure: Boolean): Boolean = when {
            k.isEmpty() -> false
            k in UNIT_KEYS -> true
            k in TIN_KEYS -> afterFigure && key(i + 1) !in TIME_KEYS && !numberWord(i + 1)
            k in MAN_KEYS -> key(i + 1) in NOUN_KEYS || key(i + 1) in MAN_VERB_KEYS || priceAfter(i + 1)
            else -> false
        }
        // How many stands just before [i], under [most]: "3 urea", "do urea"; never "5000 urea" nor the order's "do" ("likh do urea").
        fun countBefore(i: Int, most: Int): Boolean {
            if (bareFigure(i - 1)) return words[i - 1].toIntOrNull()?.let { it in 1 until most } == true && words[i - 1][0] != '0' && !numberWord(i - 2)
            if (!numberWord(i - 1) || orderGive(words, i - 1, SPOKEN_NUMBERS)) return false
            var k = i - 1
            while (numberWord(k)) { if ((MULTIPLIERS[words[k]] ?: HINDI_SCALES[words[k]] ?: 0.0) >= most) return false; k-- }
            return !figure(k)
        }
        fun product(i: Int): Boolean = i in 0 until n && !figure(i) && key(i).let { k -> k.length >= 2 && k !in NOT_AN_ITEM && k !in TIME_KEYS } && !numberWord(i) &&
            words[i] !in STOPWORDS && words[i] !in GAVE && words[i] !in GOT && isItem(words[i])
        fun item(i: Int): Boolean {
            val noun = key(i) in COUNTED_KEYS || key(i) in NOUN_KEYS
            if (!noun && !product(i)) return false
            if (key(i + 1) in NOT_COUNTED_BEFORE || key(i + 1) in OF_WORDS_RATE && key(i + 2) !in UNIT_KEYS) return false
            return countBefore(i, if (noun) 100 else 1000)
        }
        val unitAt = BooleanArray(n) { i -> !figure(i) && (unit(key(i), i, i > 0 && bareFigure(i - 1)) || i > 0 && item(i)) }
        val blank = sortedSetOf<Int>()
        val keep = sortedSetOf<Int>()
        var figureCount = false
        var counted = false
        var rate = false
        // Counts: a figure with its unit joined on ("20kg") or next ("20 bori", "2 tin ghee"); number words before a unit ("do bori").
        for (i in 0 until n) {
            if (figure(i)) {
                val joined = joinedOf(i)
                if (joined.isNotEmpty() && unit(VoiceQuestion.normalise(joined), i, true)) {
                    blank += i; keep += i; figureCount = true; counted = true
                } else if (joined.isEmpty() && unitAt.getOrElse(i + 1) { false }) {
                    blank += i; keep += i; keep += i + 1; figureCount = true; counted = true
                    // A tin read as a unit is no "three" for the amount reader.
                    if (key(i + 1) in TIN_KEYS) blank += i + 1
                }
            } else if (unitAt[i] && i > 0 && numberWord(i - 1) && key(i) !in TIN_KEYS) {
                var k = i - 1
                while (k >= 0 && numberWord(k)) { blank += k; keep += k; k-- }
                keep += i; counted = true
            }
        }
        // "Urea 3 Kamran ko di": a small figure straight after a product of the book is how many; "urea 90 ka", "urea 90 rupay" is its price.
        for (i in 1 until n) {
            if (!bareFigure(i) || i in blank || (i - 1) in keep || (words[i].toIntOrNull() ?: 0) !in 1..99 || !product(i - 1) || countBefore(i - 1, 1000)) continue
            if (key(i + 1) in OF_WORDS_RATE || key(i + 1) in MONEY_WORDS || key(i + 1) in EACH_WORDS || figure(i + 1) || numberWord(i + 1) || unitAt.getOrElse(i + 1) { false }) continue
            blank += i; keep += i - 1; keep += i; counted = true
        }
        // "bori 4500 ki 3 di" (BC-824): a unit, its price, "ki" and a count — the price of each one and the count, never Rs 4,500 or 3.
        for (i in 1 until n) {
            if (!bareFigure(i) || i in blank || !unitAt[i - 1] || (i - 1) in keep || key(i + 1) !in OF_WORDS_RATE) continue
            var k = i + 2
            if (bareFigure(k) && key(k + 1) !in TIME_KEYS) {
                blank += k; keep += k
            } else if (numberWord(k)) {
                while (numberWord(k)) { blank += k; keep += k; k++ }
                if (key(k) in TIME_KEYS) continue
            } else continue
            blank += i; keep += i - 1; keep += i; keep += i + 1; rate = true; counted = true
        }
        // Prices said beside a unit or "each".
        for (i in 0 until n) {
            if (!bareFigure(i) || i in blank) continue
            var j = i + 1
            if (key(j) in MONEY_WORDS) j++
            val w1 = key(j)
            val w2 = key(j + 1)
            when {
                // "5 bori di 4500 ke hisaab se", "rate 4500", "at (the rate of) 4500": the price of each one, never the sum (R8e-17).
                counted && (w1 in OF_WORDS_RATE && w2 in PRICE_NOUNS || w1 in PRICE_NOUNS || key(i - 1) in PRICE_NOUNS || key(i - 1) == "at" ||
                    key(i - 1) in OF_WORDS_RATE + "of" && key(i - 2) in PRICE_NOUNS) -> {
                    blank += i; keep += i; rate = true
                }
                // "4500 ki bori", "4500 per bag", "4500 fi bori": with a count said it is each one's price (no total); with none, "ki/ka"
                // is the price of the one unit, which is the amount (BC-825: "9000 ki bori di" is Rs 9,000); "per/fi" stays a rate.
                w1 in RATE_WORDS && unitAt.getOrElse(j + 1) { false } -> {
                    if (w1 in OF_WORDS_RATE && !counted) {
                        keep += j + 1
                    } else {
                        blank += i; for (k in i..j + 1) keep += k; rate = true
                    }
                }
                // "2 bori di 500 each", "500 fi", "500 per", "500 ki har ek", "500 ki harek", "500 har ek" (BC-824): only beside a count
                // of goods, so "500 per month" or a fee is never touched.
                counted && (w1 in EACH_WORDS || (w1 in OF_WORDS_RATE && w2 in EACH_WORDS)) -> {
                    val end = if (w1 in EACH_WORDS) j else j + 1
                    blank += i; for (k in i..end) keep += k; rate = true
                }
                counted && ((w1 in HAR_WORDS && w2 in ONE_WORDS) || (w1 in OF_WORDS_RATE && w2 in HAR_WORDS && key(j + 2) in ONE_WORDS)) -> {
                    val end = if (w1 in HAR_WORDS) j + 1 else j + 2
                    blank += i; blank += end; for (k in i..end) keep += k; rate = true
                }
                // "2 bori di 500 ki ek": with a count said, "one for 500" — never "500 ki ek bori" (that "ek" is the count).
                counted && w1 in OF_WORDS_RATE && w2 in ONE_WORDS && !unitAt.getOrElse(j + 2) { false } && !numberWord(j + 2) -> {
                    blank += i; blank += j + 1; for (k in i..j + 1) keep += k; rate = true
                }
            }
        }
        return GoodsReading(blank, keep, figureCount, rate)
    }

    /**
     * The goods a sentence says ([goodsReading]'s [GoodsReading.keep]) and the products of the book named ([isProduct]), in the order
     * said: "2 bori urea", "2 bori 500 each", "bori" (one bag's price said, "9000 ki bori"). Null when no goods are said. The Khata
     * microphone and Hudhud both put it in the form's note; only the said words, never a price made up.
     */
    fun goodsSaid(text: String, isProduct: (String) -> Boolean = { false }): String? {
        val words = wordsOf(text)
        val keep = goodsReading(words, isProduct).keep.toSortedSet()
        if (keep.isEmpty()) return null
        for (i in words.indices) if (isProduct(words[i])) keep += i
        return keep.joinToString(" ") { words[it] }
    }

    /**
     * Whether the figure of [text] is only how many of a product ([isProduct]; "3 urea diye", BC-3730): the Khata microphone reads the sentence before it
     * knows the shop's products, and then has no sum to put in the form.
     */
    fun onlyCounts(text: String, language: String?, isProduct: (String) -> Boolean): Boolean =
        parse(text, emptyList(), language).amount != null && parse(text, emptyList(), language, isProduct).amount == null

    /** A word as every reader looks it up ([VoiceQuestion.normalise]): for the Khata microphone's product words (BC-827). */
    fun spokenKey(w: String): String = VoiceQuestion.normalise(w)

    /**
     * [text] with every count and price of each one blanked ([withoutOtherNumbers]'s BC-808 rule, read by [goodsReading]): a figure's
     * digits, number words whole. Spaces only, so every other figure stays where it was.
     */
    internal fun withoutGoodsCounts(text: String, isGoods: (String) -> Boolean = { false }): String {
        val tokens = Regex("\\S+").findAll(text).toList()
        val blank = goodsReading(tokens.map { it.value.trimEnd('.', ',', '،', '۔', '।', '?', '؟', '!') }, isGoods).blank
        if (blank.isEmpty()) return text
        val sb = StringBuilder(text)
        for (i in blank) {
            val t = tokens[i]
            val digits = t.value.first().isDigit()
            for (k in t.range) if (!digits || sb[k].isDigit() || sb[k] == ',' || sb[k] == '.') sb.setCharAt(k, ' ')
        }
        return sb.toString()
    }

    /**
     * [text] with every count of a time blanked (BC-829): a figure, or the number words, straight before a word of time ([TIME_MAX]:
     * days, weeks, months, years, hours, minutes, "baje", a date's "tarikh", in the three scripts) and no larger than that word is
     * said with. "Ali Raza ko 3 din pehle 500 diye" is Rs 500, never Rs 3; "10 baje 700 liye" Rs 700; "2 mahine se 3000 baqi" 3,000.
     * Spaces only, as [withoutGoodsCounts].
     */
    internal fun withoutTimeCounts(text: String): String {
        val tokens = Regex("\\S+").findAll(text).toList()
        if (tokens.size < 2) return text
        val words = tokens.map { it.value.trimEnd('.', ',', '\u060C', '\u06D4', '\u0964', '?', '\u061F', '!') }
        val sb = StringBuilder(text)
        var changed = false
        for (i in 1 until words.size) {
            val max = TIME_MAX[VoiceQuestion.normalise(words[i])] ?: continue
            val before = words[i - 1]
            if (before.isNotEmpty() && before.all { it.isDigit() }) {
                val n = before.toIntOrNull() ?: continue
                if (n < 1 || n > max) continue
                for (k in tokens[i - 1].range) sb.setCharAt(k, ' ')
                changed = true
            } else if (isNumberWord(before) && (MULTIPLIERS[before] ?: HINDI_SCALES[before] ?: 0.0) < 1000.0) {
                var k = i - 1
                while (k >= 0 && isNumberWord(words[k])) { for (c in tokens[k].range) sb.setCharAt(c, ' '); k-- }
                changed = true
            }
        }
        return if (changed) sb.toString() else text
    }

    /**
     * [text] with a count said straight after a sum blanked, and its unit with it (23 Dec 2026, BC-2970): "5 hazaar 20 bori" is 5,000 and twenty
     * bags, "paanch hazaar das din pehle" 5,000 ten days ago, never 5,020 or 5,010. The count is what stands between the sum's thousand (lakh,
     * crore) and a unit of goods, a word of time, a percent, or a product of the book ([isGoods]); a span of time longer than is ever said
     * ("paanch sau das din") is cut after its hundred.
     */
    private fun withoutCountAfterSum(text: String, isGoods: (String) -> Boolean): String {
        val tokens = Regex("\\S+").findAll(text).toList()
        if (tokens.size < 3) return text
        val ws = tokens.map { it.value.trimEnd('.', ',', '،', '۔', '।', '?', '؟', '!') }
        fun figure(w: String) = w.isNotEmpty() && w.all { it.isDigit() || it == ',' || it == '.' } && w.any { it.isDigit() }
        fun scale(w: String) = MULTIPLIERS[w] ?: DIGIT_MULTIPLIERS[w] ?: HINDI_SCALES[w]
        fun thousands(w: String) = (scale(w) ?: joinedScale(w.dropWhile { it.isDigit() || it == '.' || it == ',' }).takeIf { w.isNotEmpty() && w[0].isDigit() } ?: 0.0) >= 1000.0
        val sb = StringBuilder(text)
        for (i in 2 until ws.size) {
            val w = VoiceQuestion.normalise(ws[i])
            val time = TIME_MAX[w]
            if (time == null && w !in UNIT_KEYS && w !in PERCENT_KEYS && !(w !in STOPWORDS && !isNumberWord(ws[i]) && !figure(ws[i]) && isGoods(w))) continue
            var k = i
            while (k > 0 && (figure(ws[k - 1]) || isNumberWord(ws[k - 1])) && !thousands(ws[k - 1])) k--
            if (k == i || k == 0) continue
            if (!thousands(ws[k - 1])) {
                // "Paanch sau das din pehle": no span is that long, so the hundred closes the sum.
                val hundred = (k until i - 1).lastOrNull { scale(ws[it]) == 100.0 }
                val n = if (hundred != null) valueOf(ws.subList(k, i), if (HINDI_NUMBERS.has(ws[k])) HINDI_NUMBERS else SPOKEN_NUMBERS) else null
                if (time == null || n == null || n <= time) continue
                k = hundred!! + 1
            }
            for (t in k..i) for (c in tokens[t].range) sb.setCharAt(c, ' ')
        }
        return sb.toString()
    }

    private val PERCENT_KEYS by lazy { listOf("percent", "fisad", "feesad", "pc", "%", "فیصد", "पर्सेंट", "प्रतिशत", "फीसदी").map { VoiceQuestion.normalise(it) }.toSet() - "" + "%" }

    /**
     * The Khata microphone has no list of the shop's products: a word it cannot place straight after the small last part of a sum ("5 hazaar 50
     * urea") may be goods, and the 50 a count. Then no amount is read and the owner types it. A name of the book, grammar, a verb, a rupee word
     * or the ledger's words after it leave the sum whole.
     */
    private fun unplacedAfterSum(text: String, nameWords: Set<String>): Boolean {
        val ws = text.split(' ').map { it.trimEnd('.', ',', '،', '۔', '।', '?', '؟', '!') }.filter { it.isNotEmpty() }
        fun scale(w: String) = MULTIPLIERS[w] ?: DIGIT_MULTIPLIERS[w] ?: HINDI_SCALES[w]
        return (2 until ws.size).any { i ->
            val w = ws[i]
            if (w in STOPWORDS || w in GAVE || w in GOT || w in RUPEE_WORDS || w in GIVE_AFTER || w in NUMBER_JOINS || w in BACK_WORDS || VoiceQuestion.normalise(w) in nameWords ||
                isNumberWord(w) || w[0].isDigit() || VoiceQuestion.keywordsIn(w).isNotEmpty() || isGoodsUnit(w) || VoiceQuestion.normalise(w) in TIME_MAX) return@any false
            val small = ws[i - 1]
            if (!(small.all { it.isDigit() } || (isNumberWord(small) && scale(small) == null)) || orderGive(ws, i - 1, SPOKEN_NUMBERS)) return@any false
            (scale(ws[i - 2]) ?: 0.0) >= 1000.0
        }
    }

    /** "Bill 500 ka": the figure is the bill's sum ([withoutOtherNumbers]). */
    private val OF_WORDS = setOf("ka", "ki", "ke", "kay", "of", "کا", "کی", "کے", "का", "की", "के", "جو", "جي", "جا")

    /**
     * Words that are grammar, not names.
     *
     * This list is the whole reason the matcher can be trusted. "میں نے"
     * reduces to the skeleton "mn" — and so do Moon, Amin, Meena, Mannan and
     * Munna. Because the old matcher poured the entire sentence into one run
     * of letters and looked for the name anywhere inside it, every sentence
     * beginning "میں نے" silently matched whichever of those names the shop
     * had on its books, and the owner was shown a stranger above their money.
     *
     * Grammar is stripped before any name is looked for, so it can never
     * stand in for one. Words that appear inside real names — جی، بھائی،
     * صاحب، چاچا — are deliberately absent: "Abu G" is a customer.
     */
    private val STOPWORDS = setOf(
        "میں", "مین", "نے", "کو", "کا", "کی", "کے", "سے", "پر", "کہ",
        "ہے", "ہیں", "ہوں", "ہوا", "ہوئے", "تھا", "تھی", "تھے",
        "اور", "بھی", "تو", "یہ", "وہ", "روپے", "روپیہ",
        // Hindi and Bengali grammar, for the same reason.
        "मैं", "मैंने", "ने", "को", "का", "की", "के", "से", "पर", "कि", "है", "हैं",
        "और", "भी", "तो", "यह", "वह", "रुपये", "रुपए", "रुपया",
        "আমি", "কে", "থেকে", "কাছ", "এর", "ও", "এবং", "টাকা",
        // Arabic, Persian, Sindhi and Indonesian grammar (9 Oct audit).
        "أنا", "انا", "إلى", "الى", "على", "عن", "و", "روبية", "ريال", "درهم",
        "من", "به", "از", "را", "که", "تومان", "روپیه",
        "مون", "کي", "کان", "جو", "جي", "۽", "آهي", "آهن", "رپيا",
        "saya", "aku", "kepada", "dari", "untuk", "dan", "sudah", "telah", "rupiah",
        "main", "mein", "ne", "ko", "ka", "ki", "ke", "se", "par", "keh",
        // The same pronouns as one word, which is how they are actually
        // transcribed. "Main ne" was covered; "Maine" was not, and that is
        // what comes back when the sentence is spoken at normal speed. Its
        // consonants are m-n — the same as Moon, Mona, Mani or Amna — so it
        // was matching customers by name. The rest of the family is here for
        // the same reason, before they are found the same way.
        "maine", "mainay", "mainey", "mene", "menay", "meine",
        "tumne", "tumnay", "usne", "usnay", "humne", "humnay",
        "unhone", "unhonay", "isne", "isnay",
        // Words that stand in for a name instead of being one. The logs
        // caught all of these being taken as customers: "Maine kisi ko 50000
        // diya" searched the book for a man called Kisi, and "Mere original
        // company" for one called Mere.
        "kisi", "kis", "kuch", "kuchh", "koi", "kissi",
        "mera", "meri", "mere", "apna", "apni", "apne",
        "کسی", "کچھ", "کوئی", "میرا", "میری", "میرے", "اپنا", "اپنی", "اپنے",
        "hai", "hain", "hun", "tha", "thi", "the", "aur", "bhi", "to",
        "rupay", "rupaye", "rupee", "rupees", "rs",
        // English grammar. Same reasoning as above: these are words a sentence
        // is built from, never a customer. Words that could be part of a name
        // are left out.
        "i", "you", "he", "she", "we", "they", "him", "her", "them",
        "a", "an", "of", "for", "from", "and", "is", "are", "was", "were",
        "has", "have", "had", "it", "this", "that", "on", "in", "at", "by",
        "total", "amount", "money", "cash"
    )

    /** Split on anything that is not a letter or a digit, in either script. */
    /**
     * Words, with their vowel signs. \p{M} matters: Hindi and Bengali write
     * most vowels as combining marks (दिए is द + ि + ए), and splitting on
     * anything but \p{L} cut every such word in two - "दिए" became "दि" and
     * "ए" - so the Hindi and Bengali verbs, there since 4 Oct, never matched,
     * and a name like राम kept only its consonants. Found by the 9 Oct test
     * for those languages.
     */
    private fun tokenise(text: String): List<String> =
        text.split(Regex("[^\\p{L}\\p{M}\\p{Nd}]+")).filter { it.isNotBlank() }

    /** Grammar, figures and verbs — everything a name is not. */
    /**
     * The words of [spoken] that could be part of a name.
     *
     * Grammar, figures and the giving and taking verbs are already known here
     * and thrown away, so what comes back is what the owner would have typed
     * into the search box if they had typed instead of spoken. Exposed so the
     * picker can search with it: when this reader cannot name the customer
     * with confidence, the next best thing is to search for them the way any
     * other screen would, not to hand back the whole book.
     */
    fun nameWords(spoken: String): List<String> = nameWords(spoken, null)

    /**
     * [nameWords] read against the book (3 Dec 2026, BC-628): a talk word that is, with the word beside it, two words of a name the
     * book holds stays a name's word — "Jan Test ne 500 diye" is Jan Test in a book of Yar Test, Ustad Test, Dost Test, Jan Test and
     * Sahib Test (without the book "jan" was set aside and all five were offered); "yaar ahmad ko 500 diye" in a book with no
     * "Yar Ahmad" is still Ahmad's. Every caller that has the book should pass it.
     */
    fun nameWords(spoken0: String, knownNames: List<String>?): List<String> {
        val spoken = SumWords.spelt(spoken0)
        // A day said with the entry ("kal", "parson", "pichle hafte") is no part of a name: "Ali ko kal 500 diye" looked for
        // "ali" and "kal", and "kal" could be somebody's (Kaleem). Only the words of a span the sentence says are set aside.
        val spanWords = VoiceQuestion.spanWordsIn(VoiceQuestion.normalise(spoken))
        // "pichle jumme": the weekday of a day said is the day's, not a name's (only when the sentence does name that day).
        val weekday = VoiceQuestion.entryDay(spoken)?.weekday != null
        return withoutTalk(normalise(spoken), knownNames) { w ->
            val n = VoiceQuestion.normalise(w)
            isNoise(w) || n in spanWords || (weekday && VoiceQuestion.isWeekdayWord(n))
        }
    }

    /**
     * The words of [text] that may name somebody: every word [noise] does not set aside, less the talk around the entry
     * (2 Dec 2026, BC-595..599). "bas 200 diye" pre-filled Bashir, "acha 500 liye" Achhan, "haan, 500 diye" Hanif, "yaar ahmad
     * ko 500 diye" Yar Muhammad, "ٹھیک ہے 300 دیے" Theekedar and "ahmad ko bas 200 diye" Bashir Ahmad: the name search takes a
     * word of three letters or more as the start of a name, and a talk word is such a word.
     *
     * A talk word ([TALK_FILLERS], [TALK_ADDRESS]) is a name's word only when the sentence makes it one:
     * - a link word right after it ties it to the money as a name is tied ([TALK_LINKS]: "haan ko 500 diye", "bas ne", "yaar ka");
     * - a word right after it that only ever ends a name ([NAME_TAILS]: "yaar muhammad", "shukar din", "jan muhammad"), unless a
     *   pause stands between them ("yaar, muhammad aslam ko");
     * - a calling word right after a word kept as a name ("Ali Jan", "Allah Yar", "Bashir Bhai", "Ahmad ji"): it may be the
     *   name's own end, so it is left as the book has it.
     * Else it is talk and names nobody. Nobody is lost by it: with no word left the owner is asked (the Khata microphone's picker,
     * Hudhud's choice), and a word left that two names share is a tie, so asked too — never one wrong person pre-filled.
     */
    private fun withoutTalk(text: String, book: List<String>? = null, noise: (String) -> Boolean): List<String> {
        // The words as [tokenise] cuts them, and whether a pause ([PAUSES]) is written between each and the next, in one pass.
        val words = ArrayList<String>()
        val pauses = ArrayList<Boolean>()
        var start = -1
        var pause = false
        var at = 0
        while (at <= text.length) {
            val cp = if (at < text.length) text.codePointAt(at) else -1
            val inWord = cp >= 0 && isWordPoint(cp)
            if (inWord && start < 0) {
                if (words.isNotEmpty()) pauses[pauses.lastIndex] = pause
                start = at
                pause = false
            } else if (!inWord && start >= 0) {
                words += text.substring(start, at)
                pauses += false
                start = -1
            }
            if (!inWord && cp >= 0 && cp < 0x10000 && cp.toChar() in PAUSES) pause = true
            at += if (cp >= 0x10000) 2 else 1
        }
        // Most sentences hold no talk word: the same words as before, nothing more to read.
        if (words.none { it in TALK_WORDS || it in PHRASE_FIRST }) return words.filterNot(noise)
        val pauseAfter = pauses.toBooleanArray()
        // A phrase of the talk ("allah ka shukar", "khuda hafiz") is talk as a whole: its "allah" and "hafiz" begin names
        // (Allah Ditta, Hafiz Ahmad), and its "ka" would tie the first word to the rest.
        val inPhrase = BooleanArray(words.size)
        var i = 0
        while (i < words.size) {
            val p = PHRASE_FIRST[words[i]]?.firstOrNull { ph -> ph.indices.all { k -> words.getOrNull(i + k) == ph[k] } }
            if (p == null) { i++; continue }
            for (k in p.indices) inPhrase[i + k] = true
            i += p.size
        }
        val kept = BooleanArray(words.size)
        for (j in words.indices) {
            val w = words[j]
            kept[j] = when {
                noise(w) || inPhrase[j] -> false
                w in TALK_FILLERS || w in TALK_ADDRESS ->
                    talkIsName(words, j, pauseAfter[j], j > 0 && kept[j - 1] && !pauseAfter[j - 1]) ||
                        inBookName(words, j, pauseAfter, book)
                else -> true
            }
        }
        return words.filterIndexed { j, _ -> kept[j] }
    }

    /** Whether the talk word at [i] is a name's word here ([withoutTalk]). */
    private fun talkIsName(words: List<String>, i: Int, pause: Boolean, afterName: Boolean): Boolean {
        val next = words.getOrNull(i + 1)
        if (next in TALK_LINKS) return true
        if (!pause && next in NAME_TAILS) return true
        return afterName && words[i] in TALK_ADDRESS
    }

    /**
     * Whether the talk word at [i] and the word beside it (after it, or before it, with no pause between) are two words of one
     * name in [book], side by side, as NameSearch folds them ([NameSearch.spokenParts]: a name's folded words and its pairs joined):
     * "jan test" of Jan Test, "test jan" of Test Jan. A name the talk word only begins ("yaar" of Yar Muhammad) is no such pair.
     */
    private fun inBookName(words: List<String>, i: Int, pauseAfter: BooleanArray, book: List<String>?): Boolean {
        if (book.isNullOrEmpty()) return false
        val f = NameSearch.fold(words[i])
        if (f.isEmpty()) return false
        val next = if (pauseAfter[i]) null else words.getOrNull(i + 1)?.let { NameSearch.fold(it) }?.takeIf { it.isNotEmpty() }
        val prev = if (i == 0 || pauseAfter[i - 1]) null else NameSearch.fold(words[i - 1]).takeIf { it.isNotEmpty() }
        if (next == null && prev == null) return false
        return book.any { name ->
            val parts = NameSearch.spokenParts(name)
            f in parts && ((next != null && next in parts && (f + next) in parts) || (prev != null && prev in parts && (prev + f) in parts))
        }
    }

    /** Phrases of the talk whose words alone could be a name's ([withoutTalk]). */
    private val TALK_PHRASES: List<List<String>> = listOf(
        "allah ka shukar", "allah ka shukr", "allah ka shukur", "allah ka shukria", "allah ka shukriya", "allah hafiz",
        "allah hafez", "khuda hafiz", "khuda hafez", "insha allah", "masha allah", "jazak allah", "subhan allah",
        "اللہ کا شکر", "اللہ حافظ", "خدا حافظ", "ان شاء اللہ", "ماشاء اللہ", "جزاک اللہ", "سبحان اللہ",
        "अल्लाह का शुक्र", "अल्लाह हाफ़िज़", "अल्लाह हाफिज", "खुदा हाफ़िज़", "खुदा हाफिज"
    ).map { ph -> nfc(ph).split(' ') }

    /** [TALK_PHRASES] by their first word. */
    private val PHRASE_FIRST: Map<String, List<List<String>>> by lazy { TALK_PHRASES.groupBy { it.first() } }

    /** A code point of a word as [tokenise] cuts it (\p{L}, \p{M}, \p{Nd}): letters, their vowel signs, digits. */
    private fun isWordPoint(cp: Int): Boolean = Character.isLetter(cp) || Character.isDigit(cp) || when (Character.getType(cp)) {
        Character.NON_SPACING_MARK.toInt(), Character.ENCLOSING_MARK.toInt(), Character.COMBINING_SPACING_MARK.toInt() -> true
        else -> false
    }

    /** A pause written between two words: the talk before it is not the start of the name after it ("yaar, muhammad aslam"). */
    private const val PAUSES = ",،.!?؟।;:"

    /**
     * Words of the talk itself, never a name's own end ([withoutTalk]): "bas", "acha", "haan", "theek", "ok", "salaam",
     * "shukriya", "wah", "chalo", "sun", "dekho", "arey" in Roman Urdu, Urdu, Hindi and Bengali letters. Hudhud's front door
     * keeps its own list of the talk words for the questions (Hudhud's CASUAL_WORDS and FILLER, private there); this is the
     * voice entry's, for the words that open or close an entry.
     */
    private val TALK_FILLERS: Set<String> = listOf(
        "bas", "acha", "achha", "accha", "acchha", "achcha", "achaa", "achchha", "haan", "han", "haa", "haanji", "hanji", "theek",
        "thik", "theik", "ok", "okay", "okey", "okk", "hmm", "hm", "arey", "arre", "ary", "oye", "oy", "oi", "hello", "hi", "hey",
        "salaam", "salam", "assalam", "asalam", "assalamualaikum", "assalamu", "alaikum", "alaykum", "walaikum", "aoa",
        "shukriya", "shukria", "shukarya", "shukriyah", "shukar", "shukr", "thanks", "thank", "thanku", "wah", "waah",
        "chalo", "challo", "chal", "sun", "suno", "sunn", "suniye", "sunain", "sunein", "dekho", "dekh", "dekhiye", "dekhein",
        "mashallah", "inshallah", "alhamdulillah", "jazakallah", "bilkul",
        "بس", "اچھا", "ہاں", "ہان", "ٹھیک", "اوکے", "سلام", "السلام", "علیکم", "وعلیکم", "شکریہ", "شکر", "واہ", "چلو", "چل",
        "سنو", "سنیں", "سنیے", "دیکھو", "دیکھیں", "ارے", "اوئے", "ہیلو", "ماشاءاللہ", "انشاءاللہ", "الحمدللہ", "بالکل",
        "बस", "अच्छा", "हाँ", "हां", "हा", "ठीक", "ओके", "सलाम", "शुक्रिया", "धन्यवाद", "वाह", "चलो", "चल", "सुनो", "सुनिए",
        "देखो", "देखिए", "अरे", "हेलो", "बिल्कुल",
        "আচ্ছা", "হ্যাঁ", "ঠিক", "ধন্যবাদ", "শোনো", "দেখো"
    ).map { nfc(it) }.toSet()

    /**
     * Words that call or befriend ([withoutTalk]): "yaar", "dost", "jaan", "ji", "bhai", "ustad", "sahab", "janab", "sir", "boss".
     * Some end a name ("Ali Jan", "Allah Yar", "Bashir Bhai", "Abu G"), so one right after a name's word stays with it.
     */
    private val TALK_ADDRESS: Set<String> = listOf(
        "yaar", "yar", "yara", "dost", "jaan", "jan", "jani", "ji", "jee", "jii", "bhai", "bhaijaan", "bhaijan", "bhaiya",
        "bhayya", "ustad", "ustaad", "sahab", "sahib", "saab", "janab", "sir", "boss", "beta", "huzoor", "hazoor", "bro", "buddy",
        "friend", "dear", "pyare", "pyaare",
        "یار", "دوست", "جان", "جانی", "جی", "بھائی", "بھیا", "استاد", "صاحب", "جناب", "سر", "باس", "حضور", "بیٹا",
        "यार", "दोस्त", "जान", "जी", "भाई", "भैया", "उस्ताद", "साहब", "जनाब", "सर", "बॉस",
        "ভাই", "দোস্ত", "বন্ধু"
    ).map { nfc(it) }.toSet()

    /** What ties the word before it to the entry as a name ([withoutTalk]): to, by, from, of. */
    private val TALK_LINKS: Set<String> = listOf(
        "ko", "ne", "nay", "ney", "se", "sy", "ka", "ki", "ke", "kay", "kaa",
        "کو", "نے", "سے", "کا", "کی", "کے", "को", "ने", "से", "का", "की", "के", "কে"
    ).map { nfc(it) }.toSet()

    /** Words that only ever end a name, never begin a sentence's talk: Yar Muhammad, Shukar Din, Sahib Dad, Allah Bakhsh. */
    private val NAME_TAILS: Set<String> = listOf(
        "muhammad", "mohammad", "muhammed", "mohammed", "muhamad", "mohamad", "mohd", "din", "deen", "uddin", "bakhsh", "bakhash",
        "buksh", "bux", "ullah", "dad",
        "محمد", "دین", "بخش", "داد", "मुहम्मद", "मोहम्मद", "मुहमद", "दीन", "बख्श"
    ).map { nfc(it) }.toSet()

    /** [bestCandidate] with no language told. */
    fun bestCandidate(candidates: List<String>, knownNames: List<String>, nameScore: (List<String>) -> Double): Int =
        bestCandidate(candidates, knownNames, null, nameScore)

    /**
     * Which of the recogniser's answers to act on, by index.
     *
     * It offers up to five and this app took the first, on the assumption that
     * first means best. Three logs of real entries say otherwise. The list is
     * not even ordered by the recogniser's own confidence — one attempt acted
     * on a candidate scored 0.70 while the third in the list stood at 0.75 —
     * and the first is often the one that lost the end of the sentence:
     * "Maine Memorial School" was acted on and refused for having no amount,
     * while every other candidate carried the 5000. Another attempt heard
     * "Kripa", which answers nobody in the book, when three of its five
     * candidates said "khurpa", which fifty customers carry.
     *
     * So each candidate is asked what it would actually produce. An amount is
     * what makes an entry possible at all, so it outweighs everything else; a
     * direction is worth a little; and beyond that the candidate whose words
     * answer somebody in this book beats the one whose words answer nobody.
     *
     * Confidence is deliberately not consulted. The recogniser gives the
     * truncated variant the HIGHER score — 0.89 for "Maine Memorial School"
     * against 0.83 for the sentence with the figure in it — so trusting it
     * would sharpen exactly the wrong edge.
     *
     * Ties keep the recogniser's own order, so nothing changes for the many
     * sentences whose candidates differ only in how the verb was spelled.
     *
     * @param nameScore how well a set of spoken words answers the book. Passed
     *   in rather than reached for, so this rule can be checked without one.
     */
    fun bestCandidate(
        candidates: List<String>,
        knownNames: List<String>,
        /** The microphone's language: a Persian or Indonesian sum in words is read only in its own (R8c-07). */
        language: String?,
        nameScore: (List<String>) -> Double
    ): Int {
        if (candidates.size < 2) return 0

        // Most candidates differ only in the verb — "diye" against "di hai" —
        // and leave the name alone. Asking the book once per distinct set of
        // name words rather than once per candidate keeps this to a single
        // pass in the ordinary case, against a book of eleven hundred.
        val asked = HashMap<List<String>, Double>()

        var bestAt = 0
        var best = Double.NEGATIVE_INFINITY

        for ((i, candidate) in candidates.withIndex()) {
            val parsed = parse(candidate, knownNames, language)
            val amount = parsed.amount

            var score = 0.0
            if (amount != null && amount > 0.0) score += AMOUNT_IS_EVERYTHING
            if (parsed.isGiven != null) score += DIRECTION_HELPS

            val words = nameWords(candidate)
            if (words.isNotEmpty()) score += asked.getOrPut(words) { nameScore(words) }

            if (score > best) {
                best = score
                bestAt = i
            }
        }
        return bestAt
    }

    /** Without a figure there is no entry to make, whatever else was heard. */
    private const val AMOUNT_IS_EVERYTHING = 100.0

    /** Worth having, but the owner confirms it before anything is saved. */
    private const val DIRECTION_HELPS = 10.0

    private fun isNoise(word: String): Boolean =
        word in STOPWORDS ||
            UNITS.containsKey(word) ||
            MULTIPLIERS.containsKey(word) ||
            DIGIT_MULTIPLIERS.containsKey(word) ||
            MODIFIERS.containsKey(word) ||
            HINDI_UNITS.containsKey(word) || HINDI_SCALES.containsKey(word) || HINDI_MODIFIERS.containsKey(word) ||
            isJoinedFigure(word) ||
            word in GAVE ||
            word in GOT ||
            word.all { it.isDigit() }

    /**
     * Which customer the sentence is about, or null when it cannot be told.
     *
     * The sentence is cut into words, grammar and figures are thrown away, and
     * what remains is matched a **whole word at a time**. Matching runs of
     * words rather than a flat run of letters is what stops a name from being
     * found straddling the middle of two unrelated ones.
     *
     * Null is returned both when nothing matches and when two customers match
     * equally well. Guessing between two people would put the money on a
     * stranger's page; the caller opens the customer list instead, which costs
     * one tap and cannot be wrong.
     */
    private fun findParty(text: String, knownNames: List<String>): String? {
        val words = tokenise(text).filterNot { isNoise(it) }
        if (words.isEmpty()) return null
        // The talk around the entry is a name only said whole (2 Dec 2026, [withoutTalk]): "theek hai, ghaf 500" is no
        // Theekedar, "bas 200 diye" no Bashir; "Ustad Karim ko 500 diye" is still Ustad Karim, the whole name said.
        val nameOnly = withoutTalk(text, knownNames) { isNoise(it) }

        // Every run of consecutive words, in both representations. A run is
        // whole words by construction, so boundaries are respected for free.
        fun runs(of: List<String>, sound: Boolean): List<String> {
            val out = mutableListOf<String>()
            for (i in of.indices) {
                val sb = StringBuilder()
                for (j in i until of.size) {
                    sb.append(if (sound) sounds(of[j]) else skeleton(of[j]))
                    out += sb.toString()
                }
            }
            return out
        }
        val runsSkeleton = runs(words, sound = false)
        val runsSounds = runs(words, sound = true)
        val partialRuns = if (nameOnly.size == words.size) runsSkeleton else runs(nameOnly, sound = false)

        var best: String? = null
        var bestScore = 0
        var tied = false
        for (name in knownNames) {
            val s = scoreName(name, runsSkeleton, runsSounds, partialRuns)
            if (s <= 0) continue
            when {
                s > bestScore -> {
                    best = name
                    bestScore = s
                    tied = false
                }
                s == bestScore && !name.equals(best, ignoreCase = true) -> tied = true
            }
        }
        return if (tied) null else best
    }

    /**
     * How well a stored name fits what was said. Zero means it does not.
     *
     * A whole run equalling the name outranks everything; a name only partly
     * spoken scores by how much of it was heard, and needs three consonants
     * before it counts at all.
     *
     * A short skeleton is not the problem, and a guard against one does real
     * damage. Two consonants was briefly treated as too thin to trust unless
     * the vowels agreed too — which broke the very thing the skeleton is for.
     * A shop saves "Abu G" in Latin and says it in Urdu, where the short
     * vowels are not written at all; asking the vowels to agree across two
     * scripts asks for something neither script can give. The tests caught it.
     *
     * The name that went wrong was never a short name. It was a grammar word
     * being read as one: "Maine" reduces to m-n and so does Moon, and with
     * the pronoun still in play a whole match on it outscored a partial match
     * on the customer actually named. Take the pronoun out and there is
     * nothing left for Moon to match — "Ahmad Ali" wins on its own merit.
     * Grammar belongs in the stopword list. Nothing here needed changing.
     */
    private fun scoreName(
        name: String,
        runsSkeleton: List<String>,
        runsSounds: List<String>,
        /** The runs a part of a name may be: [runsSkeleton] without the talk around the entry ([withoutTalk]). */
        partialRuns: List<String> = runsSkeleton
    ): Int {
        val sk = skeleton(name)
        if (sk.length >= 2) {
            if (runsSkeleton.any { it == sk }) return 1000 + sk.length
            // Part of a long stored name was spoken: "Abdul Rahman" standing
            // in for "Abdul Rahman Chacha Kareem Tallay Wali".
            val partial = partialRuns
                .filter { it.length >= 3 && sk.startsWith(it) }
                .maxByOrNull { it.length }
            return partial?.length ?: 0
        }
        // Names too short to leave two consonants behind — Ali is only "l".
        // These were unmatchable before. They are compared with their vowels
        // kept and only on an exact whole run, which is safe where a bare
        // consonant would not be.
        val so = sounds(name)
        return if (so.isNotEmpty() && runsSounds.any { it == so }) 1000 + so.length else 0
    }

    /** Urdu letters to the sound a Latin spelling would use. */
    private val LETTERS = mapOf(
        'ا' to "a", 'آ' to "a", 'ب' to "b", 'پ' to "p", 'ت' to "t", 'ٹ' to "t",
        'ث' to "s", 'ج' to "j", 'چ' to "ch", 'ح' to "h", 'خ' to "kh", 'د' to "d",
        'ڈ' to "d", 'ذ' to "z", 'ر' to "r", 'ڑ' to "r", 'ز' to "z", 'ژ' to "zh",
        'س' to "s", 'ش' to "sh", 'ص' to "s", 'ض' to "z", 'ط' to "t", 'ظ' to "z",
        'ع' to "a", 'غ' to "gh", 'ف' to "f", 'ق' to "q", 'ک' to "k", 'ك' to "k",
        'گ' to "g", 'ل' to "l", 'م' to "m", 'ن' to "n", 'ں' to "n", 'و' to "u",
        'ہ' to "h", 'ھ' to "h", 'ة' to "h", 'ء' to "", 'ی' to "i", 'ي' to "i",
        'ے' to "e", 'أ' to "a", 'إ' to "a", 'ؤ' to "u", 'ئ' to "i"
    )

    /** Sounds a Pakistani ear treats as the same when spelling a name. */
    private val SAME_SOUND = mapOf('g' to 'j', 'q' to 'k', 'v' to 'b', 'c' to 'k')

    private const val VOWELS = "aeiou"

    /**
     * The consonants of a name, in whichever script it was written.
     *
     * Vowels go because Urdu does not write the short ones; doubles collapse
     * because Urdu marks them rather than repeating the letter; and g/j, q/k,
     * v/b, c/k fold together because a name spelled one way is routinely
     * spoken the other.
     */
    private fun skeleton(s: String): String {
        val sb = StringBuilder()
        for (ch in s.lowercase()) {
            val mapped = LETTERS[ch] ?: if (ch.isLetter()) ch.toString() else ""
            sb.append(mapped)
        }
        val folded = StringBuilder()
        for (ch in sb) {
            if (!ch.isLetter()) continue
            val f = SAME_SOUND[ch] ?: ch
            if (f in VOWELS) continue
            if (folded.isEmpty() || folded.last() != f) folded.append(f)
        }
        return folded.toString()
    }

    /**
     * The same transliteration as [skeleton], but with the vowels left in.
     *
     * Used only for names so short that dropping vowels leaves nothing to
     * match on. "Ali" and "علی" both become "ali"; the skeleton of either is
     * the single letter "l", which is far too little to risk a match on.
     */
    private fun sounds(s: String): String {
        val sb = StringBuilder()
        for (ch in s.lowercase()) {
            val mapped = LETTERS[ch] ?: if (ch.isLetter()) ch.toString() else ""
            sb.append(mapped)
        }
        val folded = StringBuilder()
        for (ch in sb) {
            if (!ch.isLetter()) continue
            val f = SAME_SOUND[ch] ?: ch
            if (folded.isEmpty() || folded.last() != f) folded.append(f)
        }
        return folded.toString()
    }

    /**
     * The amount, whether spoken as digits or as words.
     *
     * Digits win when present: someone who says "5000" means 5000, and no
     * word-reading can improve on that.
     */
    /**
     * One figure of money a sentence says ([figuresSaid]): its value, its words from it up to the next figure ([clause]), and the
     * words after its digits and its scale word up to the next figure ([tail]), with their commas and full stops kept — the figure's
     * own grouping comma ("3000,") is a mark there, not part of the digits (10 Dec 2026, BC-897).
     */
    internal class Figure(val value: Double, val clause: String, val tail: String = "")

    /** The figures of money of a sentence, in order, and the words before the first ([figuresSaid]). */
    internal class Figures(val before: String, val figures: List<Figure>)

    /**
     * Every figure of money written in digits in [spoken] (9 Dec 2026, BC-895): the amount reader keeps only the first, so a total
     * with the part paid out of it ("Rashid ke 18,000 me se 7,500 aaye") drafted the total, and a balance before a sale ("purana 12,000
     * baqi, aaj 2,500 ka saman") the balance. The same figures the amount
     * reader sees — a date, a phone, a document's number and a count of goods already blanked ([withoutOtherNumbers]) — each with a
     * scale said after it ("5 hazaar"). Number words are not read here: a sentence of them keeps its one amount.
     */
    internal fun figuresSaid(spoken: String, isName: (String) -> Boolean = { false }, language: String? = null): Figures =
        figuresSaid(spoken, isName, language) { false }

    internal fun figuresSaid(spoken: String, isName: (String) -> Boolean, language: String?, isGoods: (String) -> Boolean): Figures {
        val lang = language?.lowercase().orEmpty()
        val dotGroups = lang.startsWith("id") || lang.startsWith("in")
        val ranged = SumWords.range(spoken)?.let { spoken.removeRange(it) } ?: spoken
        val t = withoutOtherNumbers(normalise(VoiceQuestion.withoutDate(SumWords.spelt(ranged), isName)), isGoods)
        val rx = if (dotGroups) Regex("\\d{1,3}(\\.\\d{3})+(,\\d+)?|\\d+(,\\d+)?") else GROUPED_FIGURE
        // The figures of one sum ("2 lakh 50 hazaar", "5 hazaar 300") are one figure (BC-2970): the later ones stand inside the first.
        val found = ArrayList<MatchResult>()
        var inside = -1
        for (m in rx.findAll(t)) if (m.range.first >= inside) { found += m; inside = restOfSum(t, m, dotGroups).second }
        val out = ArrayList<Figure>()
        for ((i, m) in found.withIndex()) {
            val end = found.getOrNull(i + 1)?.range?.first ?: t.length
            val v = figureValue(t, m, dotGroups) ?: continue
            // The digits without a comma that ends them ("3000, baqi 2000": the comma closes the clause), then the scale word said
            // after them ("25 hazaar"), which is the figure's own.
            val (more, sumEnd) = restOfSum(t, m, dotGroups)
            if (more > 0.0) {
                out += Figure(v, v.toLong().toString() + " " + t.substring(sumEnd, end).trim(), t.substring(sumEnd, end).trim())
                continue
            }
            val digitsEnd = m.range.first + m.value.trimEnd(',').length
            var rest = t.substring(digitsEnd, end)
            val joined = rest.takeWhile { it.isLetter() }
            if (joined.isNotEmpty() && joinedScale(joined) != null) rest = rest.substring(joined.length)
            else rest.trim().split(" ").firstOrNull()?.trimEnd('.', ',', '\u0964', '\u061F', '?', '!', '\u060C')?.let { w ->
                if (MULTIPLIERS[w] != null || DIGIT_MULTIPLIERS[w] != null) rest = rest.trimStart().substring(w.length)
            }
            out += Figure(v, t.substring(m.range.first, end).trim(), rest.trim())
        }
        return Figures(if (found.isEmpty()) t.trim() else t.substring(0, found.first().range.first).trim(), out)
    }

    /** The value of the digits [m] found in [text], with a scale joined to it or said after it and the smaller parts after that ([restOfSum]). */
    private fun figureValue(text: String, m: MatchResult, dotGroups: Boolean): Double? {
        // A figure whose commas group no thousands ("25,0000", "2,5000", "1,2,3"): which sum was meant, nothing says — no amount
        // (10 Dec 2026, BC-923, the review's C3: round 3's grouping cut "25,0000" to 25).
        if (!dotGroups && !wellGrouped(m.value)) return null
        val digits = digitsOf(m.value, dotGroups) ?: return null
        if (!dotGroups && biggerPartAfter(text, m)) return null
        // "5k", "2lac": a scale joined to the figure, then a non-letter or the end. "5 hazaar" — a digit followed by a multiplier word.
        return digits * (scaleAfter(text, m)?.first ?: 1.0) + restOfSum(text, m, dotGroups).first
    }

    /**
     * "5 hazaar bara sau": 6,200 to one, two sums to another (BC-3731, the rest of R8c-26). The part after the scale is as large as the scale itself,
     * so the small rest was dropped and Rs 5,000 stood in the form: no sum is read, he is asked.
     */
    private fun biggerPartAfter(text: String, m: MatchResult): Boolean {
        val (scale, at) = scaleAfter(text, m) ?: return false
        val rest = text.substring(at).trimStart()
        if (rest.isEmpty() || rest[0].isDigit() || rest[0] in ",،") return false
        val ws = rest.split(' ', ',', '،').filter { it.isNotEmpty() }
        val lex = if (HINDI_NUMBERS.has(ws[0])) HINDI_NUMBERS else SPOKEN_NUMBERS
        if (!lex.has(ws[0]) || lex.scale(ws[0]) != null) return false
        return numberRuns(ws, lex)?.firstOrNull()?.takeIf { it.from == 0 && it.scaled }?.value?.let { it >= scale } == true
    }

    private fun digitsOf(run: String, dotGroups: Boolean): Double? =
        (if (dotGroups) run.replace(".", "").replace(',', '.') else run.replace(",", "")).toDoubleOrNull()

    /** The scale joined to the digits [m] or said straight after them, and where it ends in [text]; null with none. */
    private fun scaleAfter(text: String, m: MatchResult): Pair<Double, Int>? {
        var from = m.range.last + 1
        val joined = text.substring(from).takeWhile { it.isLetter() }
        joinedScale(joined)?.let { return it to from + joined.length }
        while (from < text.length && text[from] == ' ') from++
        val word = text.substring(from).takeWhile { it != ' ' }.trimEnd('.', ',', '।', '؟', '?', '!', '،')
        return (MULTIPLIERS[word] ?: DIGIT_MULTIPLIERS[word])?.let { it to from + word.length }
    }

    /**
     * The smaller parts of one sum said straight after its scale (23 Dec 2026, BC-2970): "2 lakh 50 hazaar" is 2,50,000 and "5 hazaar do sau"
     * 5,200, where the first part alone was the amount. Their value and where they end; (0, 0) with none. Only with no comma between, each
     * part smaller than the scale before it, in digits (ten or more) or in number words.
     */
    private fun restOfSum(text: String, m: MatchResult, dotGroups: Boolean): Pair<Double, Int> {
        var (scale, at) = scaleAfter(text, m) ?: return 0.0 to 0
        var more = 0.0
        var end = 0
        while (at < text.length && text[at] == ' ') {
            val next = GROUPED_FIGURE.find(text, at)?.takeIf { text.substring(at, it.range.first).isBlank() }
            if (next != null) {
                if (dotGroups || !wellGrouped(next.value) || next.value.endsWith(",")) break
                val digits = digitsOf(next.value, false) ?: break
                val own = scaleAfter(text, next)
                val value = digits * (own?.first ?: 1.0)
                if (digits % 1.0 != 0.0 || next.value[0] == '0' || value < 10.0 || value >= scale) break
                more += value
                end = own?.second ?: (next.range.last + 1)
                if (own == null) break
                scale = own.first
                at = own.second
            } else {
                val ws = text.substring(at).split(' ', ',', '،').filter { it.isNotEmpty() }
                val lex = if (ws.firstOrNull()?.let { HINDI_NUMBERS.has(it) } == true) HINDI_NUMBERS else SPOKEN_NUMBERS
                if (ws.isEmpty() || !lex.has(ws[0]) || text.substring(at).trimStart().first() in ",،") break
                val run = numberRuns(ws, lex)?.firstOrNull()?.takeIf { it.from == 0 } ?: break
                val value = run.value ?: break
                if (value < 10.0 || value >= scale) break
                more += value
                end = at
                repeat(run.to) { k -> end = text.indexOf(ws[k], end) + ws[k].length }
                break
            }
        }
        return more to end
    }

    private fun findAmount(text: String, persian: Boolean = false, dotGroups: Boolean = false): Double? {
        val figure = if (dotGroups) Regex("\\d{1,3}(\\.\\d{3})+(,\\d+)?|\\d+(,\\d+)?") else GROUPED_FIGURE
        figure.find(text)?.let { m ->
            if (!dotGroups && !wellGrouped(m.value)) return null
            figureValue(text, m, dotGroups)?.let { return it }
        }
        // Number words in Hindi and Indonesian (16 Nov 2026, audit T35): their own readers, which say nothing when unsure.
        val ws = text.split(' ', ',', '،').map { it.trim('।', '.', '?', '!', '؟', '،') }.filter { it.isNotEmpty() }
        if (ws.any { it in HINDI_UNITS || it in HINDI_SCALES || it in HINDI_MODIFIERS }) return fromHindi(text)
        if (dotGroups && ws.any { it in ID_WORDS }) return fromIndonesian(ws)
        return fromWords(text, persian)
    }

    /**
     * Hindi number words (16 Nov 2026, audit T35): "पांच सौ" 500, "डेढ़ हज़ार" 1,500, "सवा सौ" 125, "साढ़े तीन हज़ार" 3,500, "पौने दो
     * लाख" 1,75,000, "बीस रुपये" 20. The first run of number words is read; it is money only with a scale in it or a rupee word
     * straight after it, and a scale that starts the run must stand after a word that is grammar or a verb — a number word this
     * list does not have ("पच्चीस हज़ार") is never read as a bare thousand. Unsure: no amount (the owner types it).
     */
    private fun fromHindi(text: String): Double? = amountOfRuns(text, HINDI_NUMBERS)

    /**
     * Indonesian number words (16 Nov 2026, audit T35): "lima ribu" 5,000, "dua puluh lima ribu" 25,000, "seratus lima puluh
     * ribu" 150,000, "satu juta" 1,000,000. The first run of number words is read by its own grammar — a unit before belas,
     * puluh or ratus, the group before ribu or juta — and is money only with ratus, ribu or juta in it or a rupiah word after.
     * Two units side by side, or a scale with nothing to count: unsure, no amount.
     */
    private fun fromIndonesian(ws: List<String>): Double? {
        val start = ws.indexOfFirst { it in ID_WORDS }
        if (start < 0) return null
        var total = 0.0
        var group = 0.0
        var unit: Int? = null
        var scaled = false
        var j = start
        loop@ while (j < ws.size) {
            val w = ws[j]
            val u = ID_UNITS[w]
            when {
                u != null -> {
                    if (unit != null) return null
                    unit = u
                }
                w == "sepuluh" || w == "sebelas" -> {
                    if (unit != null) return null
                    group += if (w == "sepuluh") 10.0 else 11.0
                }
                w == "belas" || w == "puluh" || w == "ratus" -> {
                    val n = unit ?: return null
                    group += when (w) { "belas" -> 10.0 + n; "puluh" -> 10.0 * n; else -> 100.0 * n }
                    unit = null
                    if (w == "ratus") scaled = true
                }
                w == "seratus" -> {
                    if (unit != null) return null
                    group += 100.0
                    scaled = true
                }
                w == "ribu" || w == "juta" -> {
                    val n = group + (unit ?: 0)
                    if (n <= 0.0) return null
                    total += n * (if (w == "ribu") 1000.0 else 1_000_000.0)
                    group = 0.0
                    unit = null
                    scaled = true
                }
                w == "seribu" || w == "sejuta" -> {
                    if (unit != null || group != 0.0) return null
                    total += if (w == "seribu") 1000.0 else 1_000_000.0
                    scaled = true
                }
                else -> break@loop
            }
            j++
        }
        if (!scaled && ws.getOrNull(j) !in ID_RUPIAH) return null
        return (total + group + (unit ?: 0)).takeIf { it > 0.0 }
    }

    /** The number words of one language, for [amountOfRuns]. [money]: a run is a sum only with a scale in it or a rupee word after it. */
    private class NumberWordsOf(
        val unit: (String) -> Double?, val scale: (String) -> Double?, val part: (String) -> Double?, val money: Boolean = false
    ) {
        fun has(w: String) = unit(w) != null || scale(w) != null || part(w) != null
    }

    private val SPOKEN_NUMBERS by lazy { NumberWordsOf({ UNITS[it] ?: URDU_TENS[it] }, { MULTIPLIERS[it] }, { MODIFIERS[it] }) }
    private val PERSIAN_NUMBERS by lazy {
        NumberWordsOf({ UNITS[it] ?: PERSIAN_UNITS[it] }, { MULTIPLIERS[it] ?: PERSIAN_MULTIPLIERS[it] }, { MODIFIERS[it] })
    }
    private val HINDI_NUMBERS by lazy { NumberWordsOf({ HINDI_UNITS[it] }, { HINDI_SCALES[it] }, { HINDI_MODIFIERS[it] }, money = true) }

    /** One unbroken run of number words: its words [from] until [to], its value (null: the words make no one figure). */
    private class NumberRun(val from: Int, val to: Int, val value: Double?, val scaled: Boolean, val rupees: Boolean)

    private fun fromWords(text: String, persian: Boolean = false): Double? =
        amountOfRuns(text, if (persian) PERSIAN_NUMBERS else SPOKEN_NUMBERS)

    /**
     * Spoken numbers: "paanch hazaar" is 5000, "do lakh" is 200000, a bare "hazaar" 1000, "one hundred thousand" 100,000.
     *
     * An amount is ONE unbroken run of number words (23 Dec 2026, BC-2970). Every number word of the sentence was added up wherever it
     * stood, so the "do" of an order ("likh do") made 700 into 702, "ek" of "ek gahak" one rupee more, and two men's sums one sum. Now:
     * - the order's "do" is no number ([orderGive]);
     * - a run with a scale in it, or a rupee word after it, is money; beside one, a small count ("ek gahak", "do dafa") is not;
     * - two sums, or a run whose words make no one figure ("do teen hazaar", "das hazaar bees hazaar"), are no amount: the owner is asked.
     */
    private fun amountOfRuns(text: String, n: NumberWordsOf): Double? {
        val ws = text.split(' ', ',', '،').map { it.trim('।', '.', '?', '!', '؟', '،', '۔') }.filter { it.isNotEmpty() }
        val runs = numberRuns(ws, n) ?: return null
        val sums = runs.filter { it.scaled || it.rupees }
        // A bare count beside a sum is none of it; a bare "pachas" there is a second sum nobody can place.
        if (sums.isNotEmpty()) return if (sums.size == 1 && runs.all { it in sums || (it.value ?: 0.0) in 1.0..9.0 }) sums[0].value else null
        if (n.money) return null
        val bare = if (runs.size > 1) runs.filter { it.value != 1.0 } else runs
        return bare.singleOrNull()?.value
    }

    /** The runs of number words of [ws] ([amountOfRuns]); null where a scale follows a number word this reader does not have. */
    private fun numberRuns(ws: List<String>, n: NumberWordsOf): List<NumberRun>? {
        // Whether the word at [i] is a number here: not the order's "do", nor "no" (nine, and also "no") without its scale.
        fun number(i: Int): Boolean {
            val w = ws.getOrNull(i) ?: return false
            return n.has(w) && !orderGive(ws, i, n) && !(w == "no" && ws.getOrNull(i + 1)?.let { n.scale(it) } == null)
        }
        val out = ArrayList<NumberRun>()
        var i = 0
        while (i < ws.size) {
            if (!number(i)) { i++; continue }
            // A scale with no number before it, straight after a word that is no grammar and no verb (16 Nov 2026, audit T35):
            // "sattar hazar" — a number word this list does not have — was read as a bare thousand. Unsure: no amount.
            if (n.scale(ws[i]) != null && i > 0) {
                val before = ws[i - 1]
                if (before !in STOPWORDS && before !in GAVE && before !in GOT && before !in RUPEE_WORDS && !before.all { it.isDigit() } &&
                    !orderGive(ws, i - 1, n)) return null
            }
            var j = i
            while (number(j) || (j > i && ws[j] in NUMBER_JOINS && n.scale(ws[j - 1]) != null && number(j + 1) && smallerAfter(ws, i, j, n))
                || (n === PERSIAN_NUMBERS && j > i && ws.getOrNull(j) == "و" && number(j + 1))) {
                j++
                if (j >= ws.size) break
            }
            val said = ws.subList(i, j).filter { n.has(it) }
            // "Sawa" with no number after it is a word of its own (Urdu سوا is also "apart from"), no number.
            if (said.any { n.unit(it) != null || n.scale(it) != null })
                out += NumberRun(i, j, valueOf(said, n), said.any { n.scale(it) != null }, ws.getOrNull(j) in RUPEE_WORDS)
            i = j
        }
        return out
    }

    /** "Ek hazaar aur do sau": whether the number after the joining word at [j] is a smaller part of the one before it (never a second sum). */
    private fun smallerAfter(ws: List<String>, from: Int, j: Int, n: NumberWordsOf): Boolean {
        val scale = n.scale(ws[j - 1]) ?: return false
        var k = j + 1
        while (k < ws.size && n.has(ws[k]) && !orderGive(ws, k, n)) k++
        val next = valueOf(ws.subList(j + 1, k), n) ?: return false
        return next < scale && valueOf(ws.subList(from, j), n) != null
    }

    /**
     * Whether the "do" at [i] is the order's "give" ("likh do", "paise do", "paanch hazaar do"), not the number two: straight after a
     * verb's stem, a rupee word or a finished number, and with no scale, rupee word or number after it.
     */
    private fun orderGive(ws: List<String>, i: Int, n: NumberWordsOf): Boolean {
        if (ws.getOrNull(i) !in GIVE_DO) return false
        val next = ws.getOrNull(i + 1)
        val before = ws.getOrNull(i - 1) ?: return false
        if (next != null && (n.scale(next) != null || next in RUPEE_WORDS)) return false
        return before in GIVE_AFTER || before in RUPEE_WORDS || n.scale(before) != null || n.unit(before) != null
    }

    /**
     * The value of one run: digits of a smaller place may follow ("twenty five", "do hazaar teen sau", "pachas"), a scale of a thousand
     * or more closes what came before it, and a hundred folds into it ("one hundred thousand"). Null where the words are two figures.
     */
    private fun valueOf(said: List<String>, n: NumberWordsOf): Double? {
        var total = 0.0
        var current = 0.0
        var part: Double? = null
        var last = Double.MAX_VALUE   // the thousand, lakh or crore already closed: the next one must be smaller
        for ((k, w) in said.withIndex()) {
            val unit = n.unit(w)
            val scale = n.scale(w)
            if (scale == null && unit == null) {
                part = n.part(w)
                continue
            }
            if (unit != null) {
                // Two numbers side by side ("do teen"): only a smaller part may stand after a round one ("twenty five", "do sau pachas").
                if (current != 0.0 && !fitsAfter(current, unit, said[k - 1], n)) return null
                current += unit + (part ?: 0.0)
            } else if (scale != null) {
                if (current == 0.0 && k > 0 && part == null) return null // "hazaar sau", "lakh hazaar": two sums, or a range
                val take = if (current == 0.0) 1.0 + (part ?: 0.0) else current
                if (scale >= 1000.0) {
                    if (scale >= last) return null
                    total += take * scale
                    last = scale
                    current = 0.0
                } else {
                    if (current >= 100.0) return null
                    current = take * scale
                }
            }
            part = null
        }
        return (total + current).takeIf { it > 0.0 && (last == Double.MAX_VALUE || current < last) }
    }

    /** Whether [unit] is the smaller part of the round [current] said before it: after a hundred, or after a round ten where the language joins them. */
    private fun fitsAfter(current: Double, unit: Double, before: String, n: NumberWordsOf): Boolean = when {
        current % 100.0 == 0.0 && (n.scale(before) != null || current >= 100.0) -> unit < 100.0
        current % 10.0 == 0.0 && (before in ENGLISH_TENS || (n === PERSIAN_NUMBERS && before in PERSIAN_UNITS)) -> unit < 10.0
        else -> false
    }

    private val ENGLISH_TENS = setOf("twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety")
    private val NUMBER_JOINS = setOf("aur", "and", "or", "اور", "और")
    private val GIVE_DO = setOf("do", "دو", "दो")

    /** The verbs' stems and the words of a request an order's "do" stands after ([orderGive]). */
    private val GIVE_AFTER by lazy { Hudhud.ORDER_STEMS + setOf("kr", "rakh", "laga", "lga", "chadha", "charha", "dal", "daal", "dalwa",
        "karwa", "karva", "likhwa", "likha", "pakra", "pahuncha", "chuka", "chhor", "chor", "khol", "jor", "bol", "keh", "ginwa", "utar", "save",
        "add", "note", "entry", "record", "udhaar", "udhar", "qarz", "paise", "paisay", "paisa", "raqam", "usko", "usay", "use", "isko", "inko", "unko",
        "رکھ", "لگا", "چڑھا", "کروا", "لکھوا", "لکھا", "پہنچا", "چکا", "چھوڑ", "کھول", "جوڑ", "بول", "کہہ", "اتار", "ادھار", "قرض", "پیسے", "پیسہ", "رقم", "اسے",
        "रख", "लगा", "चढ़ा", "करवा", "लिखवा", "पहुंचा", "पहुँचा", "चुका", "छोड़", "खोल", "जोड़", "बोल", "कह", "उतार", "उधार", "पैसे", "पैसा", "रकम", "उसे").map { nfc(it) } }

    private val RUPEE_WORDS by lazy { setOf("rupay", "rupaye", "rupees", "rupee", "rupe", "rupya", "rupaya", "rupiya", "rs", "روپے", "روپیہ", "روپیے", "روپئے", "روپیه",
        "تومان", "টাকা") + HINDI_RUPEES }

    /**
     * Which way the money went.
     *
     * Matched a whole word at a time. The old test padded the sentence with
     * spaces and looked for " دیا " inside it, with an endsWith as a fallback —
     * which meant "میں نے احمد کو پانچ ہزار دی ہے" found nothing at all: the
     * verb was "دی", and the sentence ended on "ہے" rather than the verb.
     * Splitting into words removes the need for either trick.
     *
     * Null when the sentence does not say. A guess here would put the amount
     * on the wrong side of the ledger, which is worse than asking.
     */
    private fun findDirection(text: String): Boolean? {
        // "Ke liye", "is liye", "apne liye" is "for", never the verb "liye" (the seventh review, P-3, BC-993): "Kamran ne khad ke liye
        // 500 mange" was drafted as money taken.
        // The "aaya" of the shop's giving compound ("दे आया", "de aya", BC-1420) is no word of getting either.
        val words = tokenise(text).let { all -> all.filterIndexed { i, _ -> !VoiceQuestion.forNotTook(all, i) && !VoiceQuestion.gaveAayaAt(all, i) } }
        // A "ne" that may be "nahi" or "new" ("Kamran nai 500 diye", BC-992): no side is said.
        if (maybeNe(words)) return null
        backSide(words)?.let { return it }
        if (sentByNobodySaid(words)) return null
        fun spoken(terms: List<String>) = terms.any { term ->
            if (term.contains(' ')) text.contains(term) else words.contains(term)
        }
        val gave = spoken(GAVE)
        val got = spoken(GOT)
        // "Le gaya", "de gaya", "aa gaye" with no other side word (11 Dec 2026, BC-932, BC-933): the compound's own side, never the
        // learnt sense's label ([VoiceQuestion.compoundSide]; null — no side — where the doer or the one handed it is unclear).
        if (!gave && !got) return VoiceQuestion.compoundSide(text) ?: creditNotedFor(words)
        val said = when {
            gave && !got -> true
            got && !gave -> false
            else -> null
        } ?: return null
        // "Ali ne 500 diye" is Ali giving: the money came IN (12 Nov 2026). The verb says who handed money over only
        // together with who did it, and Urdu and Hindi mark the doer with ne; "main ne", "maine" and "ham ne" are the
        // shop, any other doer the customer. It read as "I gave" before, the wrong side of the book.
        return if (customerActs(words)) !said else said
    }

    /**
     * Indonesian "catat utang 75000 untuk Naeem Khan" (14 Dec 2026, BC-941): note a debt FOR somebody is credit the shop gave him, with no verb
     * of money in the sentence. Only with a word of noting, a word of debt and "untuk" ("for"), and nobody's "mine": "catat utang saya ..."
     * (my debt) and "... dari Naeem Khan" (from him) say no side here. Null when the shape is not that one.
     */
    private fun creditNotedFor(words: List<String>): Boolean? {
        val noting = words.any { it in NOTE_WORDS }
        val debt = words.any { it in setOf("utang", "hutang") }
        val forHim = words.any { it == "untuk" }
        val mine = words.any { it in setOf("saya", "aku", "kami", "kita", "ku") }
        // A payment or an instalment noted is no new credit (the third review, M-F): "catat pembayaran utang 75000 untuk …",
        // "catat cicilan utang …", "… sudah lunas", "… dari Naeem Khan".
        val paid = words.any { it in setOf("dari", "bayar", "pembayaran", "pelunasan", "lunas", "dilunasi", "terima", "cicilan", "angsuran",
            // The shop's own debt ("utang gue", "utang toko", "untuk dibayar ke Naeem"): the shop owes him, it gave him nothing.
            "gue", "toko", "dibayar", "ke") }
        return if (noting && debt && forHim && !mine && !paid) true else null
    }

    private val NOTE_WORDS = setOf("catat", "catatkan", "mencatat", "tulis", "tuliskan")

    /**
     * Money given BACK (9 Dec 2026, BC-893): "back" says only that money returned, never to whom — "wapis", "واپس", "वापस", "ফেরত" were
     * words of the shop getting, so "नसीम को हमने 350 लौटा दिए" (we returned Naseem 350), "کامران کو 700 واپس کیے", "I returned 700 to Kamran",
     * "কামরানকে 700 টাকা ফেরত দিলাম" drafted "I got" while the shop GAVE; and "wapas" (not in the list) left the side to the learnt
     * sense, so "ko … wapas kiye" and "ko … wapis kiye" read two ways. Now the one handed the money decides, in every script:
     * to me (mujhe, مجھے, मुझे, আমাকে) is got; a man as the doer (X ne, usne, "Kamran returned", Bengali's third person "দিল") is got,
     * or gave when what he did was take it back (liye, লিল); from him (se, سے, से, থেকে) got; to him (ko, کو, को, "…কে", "to Kamran")
     * gave; the shop as the doer (maine, "I returned", "দিলাম") gave. Null when "back" is not said or none of these is: read as before.
     * "Gave back" and "paid back" with nobody marked stay unclear (they are in both lists).
     */
    private fun backSide(words: List<String>): Boolean? {
        val at = words.indexOfFirst { it in BACK_WORDS }
        if (at < 0) return null
        // Taking back is a take verb of the "back" clause itself (10 Dec 2026, BC-900): "wapas liye", "wapas le liye", "वापस लिए",
        // "ফেরত নিল". A take verb elsewhere ("500 udhaar liye the, aaj wapas kar diye": he borrowed, then returned) is the loan's,
        // and the returning stays a giving back.
        val taking = words.indices.any { i -> words[i] in BACK_WORDS &&
            (1..2).any { k -> words.getOrNull(i + k)?.let { it in TAKE_BACK } == true } &&
            words.getOrNull(i + 1)?.let { it in BACK_DO } != true }
        if (words.any { it in TO_ME_WORDS }) return false
        val english = words.indexOfFirst { it == "returned" || it == "refunded" }
        if (english >= 0) {
            // A word said in front ("ok returned 500 to Kamran", BC-1204) is nobody: the verb stands first, as it would without it.
            // "Kamran has returned", "he had already returned" (BC-2972): the helping verb is nobody; the doer stands before it.
            var d = english - 1
            while (d >= 0 && (words[d] in HELPERS || words[d] == "had" || words[d] in ADVERBS)) d--
            val first = d < 0 || besideInFront(words, d)
            val doer = if (first) null else words[d]
            // "Returned 500 to me": the shop was handed it, whoever is said before.
            if (doer !in SHOP_SELF && (english + 1 until words.size).any { words[it] == "to" && words.getOrNull(it + 1).let { x -> x == "me" || x == "us" } }) return false
            if (words.getOrNull(english + 1)?.let { it in TO_US } == true) return false
            if (doer != null && doer in SHOP_SELF) return true
            if (doer != null && doerWord(doer) && doer !in TO_HIM_WORDS) return false
            if (first && words.getOrNull(english + 1)?.let { it !in TO_US } == true) return true
        }
        if (words.any { it in THEY_DID } || words.any { it in BN_HE_DID } || words.any { it in BN_HE_TOOK }) return taking
        val ne = words.indexOfFirst { it in NE }
        if (ne > 0 && otherDid(words, ne)) return taking
        if (words.any { it in FROM_WORDS }) return false
        // "Ko" after a day is the day's ("12 tareekh ko", "kal ko"), not a man's.
        val toHim = words.indices.any { i -> val w = words[i]
            (w in TO_HIM_WORDS && i > 0 && words[i - 1] !in DAY_BEFORE_KO && words[i - 1].none { it.isDigit() }) ||
                (w.length > 2 && w.endsWith("কে") && w !in TO_ME_WORDS) } ||
            words.indices.any { i -> words[i] == "to" && words.getOrNull(i + 1)?.let { it !in SHOP_SELF && it !in TO_US && it !in NOT_A_DOER } == true }
        if (toHim) return true
        if (words.any { it in SHOP_DID } || (ne > 0 && !otherDid(words, ne)) || words.any { it in BN_I_DID }) return !taking
        return null
    }

    /**
     * Money SENT with nobody's part said (23 Dec 2026, BC-2972): "Kamran 700 bhej diye" is as well he sent it as I sent it to him, and the "diye"
     * of the verb alone made it the shop's giving. With no ne, ko or se (the "se" of a bank or a wallet is the way it came), no "main", "I",
     * "wo", "mujhe" and no order, no side is said, and the owner is asked.
     */
    private fun sentByNobodySaid(words: List<String>): Boolean {
        val at = words.indexOfFirst { it in SENT_STEMS }
        if (at < 1 || words.getOrNull(at + 1).let { it == null || it in GIVE_DO }) return false
        if (words.any { it in NE || it in TO_HIM_WORDS || it in SHOP_DID || it in SHOP_SELF || it in THEY_DID || it in TO_ME_WORDS || it in SENT_BY }) return false
        return words.indices.none { words[it] in FROM_WORDS && words.getOrNull(it - 1) !in SENT_THROUGH }
    }

    private val SENT_STEMS = setOf("bhej", "bheje", "bheja", "bheji", "bhejay", "bhijwa", "bhijwaye", "بھیج", "بھیجے", "بھیجا", "بھجوا", "بھجوائے", "भेज", "भेजे", "भेजा", "भिजवा")
    private val SENT_BY = setOf("main", "mein", "mai", "hum", "ham", "wo", "woh", "میں", "ہم", "وہ", "मैं", "हम", "वो", "वह")
    private val SENT_THROUGH = setOf("bank", "easypaisa", "jazzcash", "jazz", "online", "account", "app", "mobile", "phone", "cheque", "بینک", "ایزی", "پیسہ", "جاز", "کیش", "آن", "لائن",
        "اکاؤنٹ", "موبائل", "बैंक", "ऑनलाइन", "अकाउंट", "मोबाइल")

    /** Whether [spoken] says money or goods went BACK ([BACK_WORDS]): "wapas", "واپس", "वापस", "ফেরত", "returned" (BC-896's exchange). */
    /** [s] with the invisible spaces (U+200B, U+2060, U+FEFF) taken out between digits and made a space elsewhere (BC-916). */
    internal fun withoutInvisible(s: String): String {
        if (s.none { it == '\u200B' || it == '\u2060' || it == '\uFEFF' }) return s
        return s.replace(INVISIBLE_IN_FIGURE, "").replace(INVISIBLE, " ")
    }

    private val INVISIBLE_IN_FIGURE = Regex("(?<=\\d)[\u200B\u2060\uFEFF]+(?=\\d)")
    /**
     * A figure with its grouping commas (10 Dec 2026, BC-916): only groups of two or three digits after the first ("25,000",
     * "1,50,000"); "1,2,3,…,30" is thirty figures, never one of 50 digits (it read 1.2e50).
     */
    private val GROUPED_FIGURE = Regex("\\d[\\d,]*(\\.\\d+)?")

    /** Whether a run of digits and commas groups as money is written ([GROUPED_FIGURE], BC-923): no comma, or thousands in threes
     *  ("25,000", "1,000,000"), or lakhs and crores in twos ending in a three ("1,25,000", "12,00,000", "1,00,00,000"); the last group is
     *  always three digits (round 5: "1,20,00" read 12000 and "12,00" 1200). A comma closing the run ("3000,") is a mark, not a group. */
    internal fun wellGrouped(run: String): Boolean {
        val v = run.trimEnd(',').substringBefore('.')
        return ',' !in v || WELL_GROUPED.matches(v)
    }

    private val WELL_GROUPED = Regex("\\d{1,3}(,\\d{3})+|\\d{1,2}(,\\d{2})*,\\d{3}")

    private val INVISIBLE = Regex("[\u200B\u2060\uFEFF]")

    internal fun saysBack(spoken: String): Boolean = tokenise(normalise(spoken)).any { it in BACK_WORDS }

    /** "Back": wapas, wapis, واپس, वापस, ফেরত, returned, refunded, and "return it" verbs (lautaye, लौटाए, لوٹائے) ([backSide]). */
    private val BACK_WORDS = setOf("wapas", "wapis", "vapas", "vapis", "waapas", "واپس", "वापस", "वापिस", "ফেরত", "returned", "refunded",
        "lautaye", "lautaya", "lotaye", "lotaya", "lauta", "lota", "लौटाए", "लौटाया", "लौटा", "लौटाई", "لوٹائے", "لوٹایا", "لوٹا")

    /** "Do" said straight after "back" ("wapas kar diye", "वापस कर दिए", "واپس کر دیے"): returning, never taking back ([backSide]). */
    private val BACK_DO = setOf("kar", "kr", "kiye", "kiya", "ki", "کر", "کیے", "کیا", "कर", "किए", "किया", "की", "করে", "করল", "দিল", "দিলাম")

    /** Taking back: liye, liya, le, لیے, लिए, নিল ([backSide]): a man who took money back was given it. */
    private val TAKE_BACK = setOf("liye", "liya", "li", "le", "lie", "لیے", "لیا", "لی", "لے", "लिए", "लिये", "लिया", "ली", "ले", "নিল",
        "নিলো", "নিয়েছে", "নিলেন", "took")

    /** To me, to us ([backSide]). */
    private val TO_ME_WORDS = setOf("mujhe", "mujhko", "mujhay", "humein", "hamein", "hume", "hame", "مجھے", "مجھ", "ہمیں", "मुझे", "मुझको",
        "हमें", "हमको", "আমাকে", "আমায়", "আমাদের", "আমাদেরকে")

    /** Words of a day a "ko" may follow ("12 tareekh ko", "kal ko", "jumme ko"): no man ([backSide]). */
    private val DAY_BEFORE_KO = setOf("tareekh", "tarikh", "date", "kal", "aaj", "parso", "parson", "jumme", "din", "subah", "shaam", "raat",
        "تاریخ", "کل", "آج", "دن", "जुम्मे", "तारीख", "कल", "आज", "दिन", "परसों", "शाम", "सुबह")

    /** To him: ko, کو, को, তাকে ([backSide]). */
    private val TO_HIM_WORDS = setOf("ko", "کو", "को", "তাকে", "ওকে", "ওনাকে")

    /** From him: se, سے, से, থেকে, from ([backSide]). */
    private val FROM_WORDS = setOf("se", "say", "sy", "سے", "से", "থেকে", "from")

    /** The shop as the doer, said as one word: maine, میں نے written whole, मैंने, हमने ([backSide]). */
    private val SHOP_DID: Set<String> by lazy { SHOP_DOERS }

    /** Bengali's third person of giving ("he gave") and first ("I gave") ([backSide]). */
    private val BN_HE_DID = setOf("দিল", "দিলো", "দিয়েছে", "দিলেন", "দিয়েছেন", "করেছে", "করল", "করলো")
    private val BN_HE_GAVE = setOf("দিল", "দিলো", "দিয়েছে", "দিলেন", "দিয়েছেন", "দিয়েছিল")
    /** Bengali's third person of taking ("নিল", he took): with "ফেরত" straight before it, he took money back ([backSide], BC-900). */
    private val BN_HE_TOOK = setOf("নিল", "নিলো", "নিয়েছে", "নিলেন", "নিয়েছেন")
    private val BN_I_DID = setOf("দিলাম", "দিয়েছি", "করলাম", "করেছি", "আমি")

    /** The doer marked with ne is someone other than the shop: "Ali ne", "us ne", "usne", "उसने". */
    private fun customerActs(words: List<String>): Boolean {
        // Asked, and the shop gave (14 Dec 2026, the review of BC-939, H3): "Tahir ne 500 maange to maine de diye", "Tahir ne paise
        // maange, maine 500 diye". The "ne" belongs to the asking; the shop said it handed the money over itself.
        if (words.any { it in THEY_DID }) return true
        // "Ali gave me 750", "Ali kasih saya 500": the shop is the one handed the money (13 Nov 2026, the owner's test
        // read it as "I gave"). English and Indonesian say it with "me" or "us" right after the verb; Bengali and
        // Persian with "to me" anywhere in the sentence.
        // (Not Roman "me ne", the shop's own doer: "munshi ne Kamran se 500 liye me ne gin liye", BC-992.)
        if (words.indices.any { i -> words[i] in MOVED && words.getOrNull(i + 1) in TO_US && words.getOrNull(i + 2) !in NE }) return true
        if (words.any { it in TO_US_ANYWHERE }) return true
        // English "to me" / "to us" after a verb of money ("Kamran sent 500 to me", "transferred 500 to us", BC-938): the shop was handed it.
        // Only after an English verb: Roman "to" is "then" and "me" is "in" ("500 diye to me ne ...").
        if (words.indices.any { i -> words[i] in ENGLISH_MOVED && run {
                var d = i - 1
                while (d >= 0 && (words[d] in ADVERBS || words[d] in HELPERS || words[d] == "had")) d--
                // Not when the shop is the doer anywhere before (the review's C2: "I paid Kamran 500 for goods sent to us": "sent to us"
                // is the goods, the money went from the shop).
                val shopDid = (d >= 0 && words[d] in SHOP_SELF) || (0 until i).any { k -> words[k] in SHOP_SELF }
                val to = (i + 1 until words.size).firstOrNull { k -> words[k] == "to" }
                !shopDid && to != null && words.getOrNull(to + 1) in TO_US &&
                    (i + 1 until to).all { k -> words[k].any { c -> c.isDigit() } || words[k] in TO_ME_FILLER }
            } }) return true
        // Bengali's third person of giving ("কামরান 3000 টাকা দিয়েছে", he has given; 9 Dec 2026, BC-893): a man gave the shop, unless the
        // sentence says "I" or "we" ("আমি", "আমরা"). The shop's own giving is the first person ("দিলাম", "দিয়েছি").
        if (words.any { it in BN_HE_GAVE } && words.none { it == "আমি" || it == "আমরা" }) return true
        // English has no mark like ne: the doer stands by the helping verb (15 Nov 2026: it read the verb alone, so a
        // customer's payment was asked about as the shop's).
        if (words.indices.any { i -> words[i] in HELPERS && customerIsDoer(words, i) }) return true
        // And with no helping verb: "Ali Raza paid 500", "Ali took 500", "Ali bayar 500" (15 Nov 2026).
        if (nameDoes(words)) return true
        val i = words.indexOfFirst { it in NE }
        return i > 0 && otherDid(words, i)
    }

    /**
     * Whether the doer before the "ne" at [ne] is somebody other than the shop (the seventh review, P-1, P-2, P-4; BC-992, BC-994).
     * The shop is "main ne", "hum ne" in every typed spelling, a one-word "maine" with a second mark ("maine ny"), and the shop's own
     * people when they hand money to a marked man or take it from him ("mere bete ne Kamran ko 500 diye", "munshi ne Kamran se 500
     * wasool kiye": [shopPeopleDid]).
     */
    private fun otherDid(words: List<String>, ne: Int): Boolean {
        if (ne <= 0) return false
        val doer = words[ne - 1]
        if (doer in WE_DID || doer in SHOP_DOERS) return false
        if (doer in GROUP_WORDS && words.getOrNull(ne - 2) in WE_DID) return false
        return !(shopPeopleDid(words, ne, strict = true) && (ne + 1 until words.size).any { words[it] in TO_HIM_WORDS || words[it] in FROM_WORDS || words[it] in HIM_MARKED })
    }

    private val GROUP_WORDS = setOf("logon", "sab", "dono", "khud")

    /** "To him" said as one word ([otherDid]). */
    private val HIM_MARKED = setOf("usko", "use", "usay", "usey", "unko", "isko", "unhe", "unhein", "usse", "unse", "اسے", "اسکو", "انہیں", "उसे", "उसको", "उन्हें")

    /**
     * Whether the doer before the "ne" at [ne] is one of the shop's own people (BC-994): a word of the shop's staff said bare ("munshi
     * ne", "larke ne", "mulazim ne", "naukar ne", "partner ne", "cashier ne", "abbu ne") and not somebody's ("Kamran ke munshi ne",
     * "uske larke ne"), or kin and staff said as mine or ours ("mere bete ne", "hamare bhai ne", "meri biwi ne").
     */
    internal fun shopPeopleDid(words: List<String>, ne: Int, strict: Boolean = false): Boolean {
        val doer = words.getOrNull(ne - 1) ?: return false
        val before = words.getOrNull(ne - 2)
        if (before != null && before in MY_WORDS) return doer in SHOP_STAFF || doer in SHOP_KIN
        // To take the SIDE from it ([strict]) the bare staff word opens the sentence or follows a time or joining word: after any other
        // word it may be a man's own name ("Ramzan munshi ne"). To WITHHOLD a draft ([bothDoers]) any bare staff word counts.
        return doer in SHOP_STAFF && (before == null || (if (strict) before in STAFF_LEAD else before !in OF_HIM_WORDS))
    }

    private val STAFF_LEAD = setOf("kal", "aaj", "abhi", "parso", "parson", "subah", "shaam", "raat", "phir", "aur", "to", "lekin", "magar",
        "کل", "آج", "ابھی", "اور", "कल", "आज", "अभी", "और")

    private val MY_WORDS = setOf("mere", "mera", "meri", "meray", "hamare", "hamara", "hamari", "humare", "humara", "humari", "hamaray",
        "میرے", "میرا", "میری", "ہمارے", "ہمارا", "ہماری", "मेरे", "मेरा", "मेरी", "हमारे", "हमारा", "हमारी")
    private val OF_HIM_WORDS = setOf("ke", "ka", "ki", "kay", "k", "uske", "uska", "uski", "unke", "unka", "unki", "iske", "iska", "iski", "inke",
        "apne", "apna", "apni", "tumhare", "aapke", "kisi", "کے", "کا", "کی", "اسکے", "اپنے", "के", "का", "की", "उसके", "अपने")
    private val SHOP_STAFF = setOf("munshi", "munshee", "mulazim", "mulazam", "mulaazim", "larke", "larka", "ladke", "ladka", "naukar", "nokar",
        "partner", "cashier", "abbu", "abba", "منشی", "ملازم", "لڑکے", "لڑکا", "نوکر", "پارٹنر", "کیشیئر", "ابو",
        "मुंशी", "मुलाजिम", "मुलाज़िम", "लड़के", "लड़का", "नौकर", "पार्टनर", "कैशियर", "अब्बू")
    private val SHOP_KIN = setOf("bete", "beta", "beti", "bhai", "behan", "behen", "walid", "baap", "ammi", "biwi", "begum", "bhatije", "bhatija",
        "bhanje", "bhanja", "chacha", "mamu", "manager", "salesman", "worker", "staff",
        "بیٹے", "بیٹا", "بیٹی", "بھائی", "بہن", "والد", "بیوی", "बेटे", "बेटा", "बेटी", "भाई", "बहन", "पिता", "बीवी")

    /**
     * A doer's mark that may be another word ([NE]'s doubtful spellings, BC-992): "nai" and "nain" are typed for "ne", for "nahi/nahin"
     * (not) and for "new". After a word that is no case mark and no figure ("Kamran nai 500 diye", "mai nai 500 diye") the sentence
     * says no side this reader may trust.
     */
    internal fun maybeNe(words: List<String>): Boolean =
        words.indices.any { i -> i > 0 && words[i] in MAYBE_NE && words[i - 1] !in NOT_BEFORE_NE && words[i - 1].none { it.isDigit() } }

    /** The words of [text] as this reader cuts them, and its doer's mark, for [Hudhud]'s reading of the doer ([shopPeopleDid]). */
    internal fun doerWords(text: String): List<String> = tokenise(Digits.toLatin(text)).map { it.lowercase() }
    internal fun isNe(word: String): Boolean = word in NE
    internal fun shopPeopleWord(word: String): Boolean = word in SHOP_STAFF || word in SHOP_KIN || word in MY_WORDS

    /** [maybeNe] of a sentence as it was said. */
    fun maybeNeSaid(text: String): Boolean = maybeNe(tokenise(Digits.toLatin(text)).map { it.lowercase() })

    private val MAYBE_NE = setOf("nai", "nain")
    private val NOT_BEFORE_NE = setOf("ko", "se", "say", "sy", "ke", "ka", "ki", "kay", "ne", "nay", "ney", "ny", "aur", "ya", "wo", "ye", "yeh", "woh")

    /**
     * English's helping verbs: "did Ali pay", "has Bashir paid", "does he give". Not "do": in Hindi and Urdu "do hazar
     * diye" is "two thousand gave".
     */
    private val HELPERS = setOf("did", "does", "has", "have")

    /**
     * Who the shop is: I, we, you (the owner is spoken to as "you" by the shop's own assistant). Not "shop": a customer
     * is often "Ali Mobile Shop", and the doer of "how much did Ali Mobile Shop pay" is him.
     */
    private val SHOP_SELF = setOf("i", "we", "you", "u", "saya", "aku", "kami", "kita", "anda", "kamu")

    /** Words that stand after a helping verb and are no doer: "have to pay", "has been paid". */
    private val NO_DOER = setOf("to", "been")

    /**
     * Words beside a helping verb that name nobody: between it and its verb ("has not paid", "have already paid", "has not
     * yet paid") and, in a statement, between the doer and the helping verb ("Ali also has paid", "Ali still has not paid").
     */
    private val ADVERBS = setOf(
        "not", "never", "also", "already", "just", "still", "ever", "finally", "yet", "always", "again", "only", "even",
        "recently", "now", "really", "actually",
        // Indonesian: "Ali sudah bayar", "Ali belum bayar", "Ali juga bayar".
        "sudah", "telah", "belum", "juga", "baru", "tidak", "tak"
    )

    /**
     * Whether the doer of the money's move is somebody else, by the helping verb at [helper] (English). In a question the
     * doer stands between the helper and the verb, one word to four: "how much did Ali Raza pay", "has Bashir paid"; in
     * a statement before the helper: "Ali has not paid". The shop is the doer when it is "I", "we" or "you" ("did you
     * pay Ali", "I have paid Ali", "I did not pay Ali"); "have to pay" and "has been paid" name no doer.
     */
    private fun customerIsDoer(words: List<String>, helper: Int): Boolean {
        val verb = (helper + 2..minOf(helper + 5, words.lastIndex)).firstOrNull { words[it] in MOVED }
        if (verb != null) {
            val doer = words.subList(helper + 1, verb).filter { it !in ADVERBS }
            if (doer.isNotEmpty() && doer.none { it in NO_DOER }) return doer.none { it in SHOP_SELF }
        }
        var v = helper + 1
        while (words.getOrNull(v) in ADVERBS) v++
        if (words.getOrNull(v) in MOVED) {
            // A statement: the doer stands before the helping verb, past any adverb that stands between ("Ali also has paid").
            var d = helper - 1
            while (d >= 0 && words[d] in ADVERBS) d--
            if (d >= 0) return words[d] !in SHOP_SELF && words[d] !in NO_DOER
        }
        return false
    }

    /**
     * The verbs whose doer a statement without a helping verb names by standing before them, in English and Indonesian (the
     * two with the doer first): "Ali Raza paid 500", "Ali took 500", "Ali bayar 500". [GAVE] and [GOT] are the shop's own
     * giving and taking, so a doer who is somebody else turns the way round. Not "returned" and "repaid" (already a customer's
     * giving, and listed as the shop receiving), not "dapat" (it is also "can").
     */
    private val DOER_FIRST = setOf(
        "paid", "gave", "lent", "got", "took", "received",
        "bayar", "membayar", "kasih", "beri", "memberi", "berikan", "pinjamkan", "meminjamkan", "terima", "menerima", "ambil", "mengambil"
    )

    /** Who stands for a customer by himself: "he paid 500", "dia bayar". */
    private val THIRD_PERSON = setOf("he", "she", "they", "dia", "mereka")

    /** A question's word or a joining word: nobody's name, and nobody's verb to be next to. */
    private val NOT_A_DOER = setOf("who", "whom", "what", "how", "much", "many", "when", "where", "which", "why", "that", "if", "or", "but", "so", "because")

    /** A time: nobody's name, and it may stand before the sentence or between the doer and the verb ("Ali Raza last month paid"). */
    private val TIME_WORDS = setOf(
        "today", "yesterday", "tomorrow", "tonight", "morning", "afternoon", "evening", "day", "week", "month", "year",
        "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday",
        "then", "later", "earlier", "ago", "last", "this", "next",
        "kal", "aaj", "parso", "abhi", "phir", "pehle", "ab", "subah", "shaam", "raat",
        "kemarin", "hari", "minggu", "bulan", "tahun", "besok"
    )

    /**
     * A statement with no helping verb whose doer is somebody else: the word right before the verb (past any adverb) is a
     * name, "he" or "she" ("Ali Raza paid 500", "Ali also took 500", "he paid"). The shop stands there as "I", "we" or "you";
     * a verb that opens the sentence, or follows a figure, a "to", a question or a time ("paid Ali 500", "500 paid to Ali",
     * "yesterday paid Ali 500", "who paid") names no doer, and the shop is the one who gave or took, as before. The passive
     * ("500 paid by Ali") is not read: "paid by cheque" is as common, and a way of paying is no name.
     */
    private fun nameDoes(words: List<String>): Boolean {
        val v = words.indexOfFirst { it in DOER_FIRST }
        if (v < 0) return sentByHim(words)
        var d = v - 1
        // Indonesian puts the sum between him and the verb as well ("Kamran 500 bayar", "Kamran 500 ribu bayar"; 15 Dec 2026, BC-1136):
        // the sum is no doer, the name before it is. It read "500" as the doer, no man, and drafted the shop paying.
        val indonesian = words[v] in INDONESIAN_DOER_FIRST
        while (d >= 0 && (words[d] in ADVERBS || words[d] in TIME_WORDS ||
                (indonesian && (words[d].all { it.isDigit() || it == '.' || it == ',' } || words[d] in INDONESIAN_SUM_WORDS)))) d--
        return d >= 0 && doerAt(words, d)
    }

    /** Only paying: a sum before "kasih" or "terima" may be the owner's own shorthand ("Kamran 500 terima": received from him). */
    private val INDONESIAN_DOER_FIRST = setOf("bayar", "membayar")
    private val INDONESIAN_SUM_WORDS = setOf("rp", "rupiah", "ribu", "rb", "juta", "jt", "ratus", "puluh", "belas", "satu", "dua", "tiga", "empat",
        "lima", "enam", "tujuh", "delapan", "sembilan", "sepuluh", "seratus", "seribu", "sejuta")

    private val SENT_VERBS = setOf("sent", "transferred")
    private val ROMAN_CASE = setOf("ko", "ne", "se", "ka", "ki", "ke")
    private val NOT_A_SENDER = setOf("be", "been", "being", "was", "were", "is", "are", "get", "got", "to", "payment", "invoice", "bill",
        "quotation", "statement", "message", "reminder", "money", "amount", "stock", "goods", "cash", "rs", "rupees")
    private val TO_THE_SHOP = setOf("me", "us", "my", "our", "the", "shop")

    private fun sentByHim(words: List<String>): Boolean {
        val v = words.indexOfFirst { it in SENT_VERBS }
        if (v < 0 || words.any { it in ROMAN_CASE }) return false
        var d = v - 1
        while (d >= 0 && (words[d] in ADVERBS || words[d] in TIME_WORDS)) d--
        if (d < 0 || !doerAt(words, d) || words[d] in NOT_A_SENDER || words[d].any { it.isDigit() }) return false
        return (v + 1 until words.size).none { k -> words[k] == "to" && words.getOrNull(k + 1) !in TO_THE_SHOP }
    }

    private fun doerWord(w: String): Boolean =
        w in THIRD_PERSON || (w !in SHOP_SELF && w !in NOT_A_DOER && w !in NO_DOER && !isNoise(w))

    /** [doerWord] for the word at [d]: never a word of the sentence's leading run of [SAID_BESIDE] words (BC-1204). */
    private fun doerAt(words: List<String>, d: Int): Boolean = doerWord(words[d]) && !besideInFront(words, d)

    /** Whether the word at [d] and every word before it are [SAID_BESIDE] words: said in front of the sentence, nobody (BC-1204). */
    private fun besideInFront(words: List<String>, d: Int): Boolean = (0..d).all { words[it] in SAID_BESIDE }

    /**
     * Words said in front of a sentence that are nobody (Batch C, 15 Dec 2026, BC-1204, money): an answer, a laugh, a hurry, a thanks, a
     * friend's calling. "ok gave Kamran Ali 500", "right, gave Faisal 700", "haha paid Nadeem 5000" took the word for the man who gave
     * and drafted the OTHER side ("I got 500"); "ok received 200 from Bilal" drafted "I gave". Only in the sentence's leading run
     * ([besideInFront]): after a name they may be his ("Kamran bhai sent 500" is Kamran's, so the honorifics bhai, ji, sir, sahab are not
     * here at all). A name the owner says is never one of these.
     */
    private val SAID_BESIDE = setOf(
        "ok", "okay", "okk", "okey", "k", "right", "alright", "allright", "yes", "yeah", "yep", "yup", "sure", "well", "oh", "ohh", "hmm", "hm",
        "um", "umm", "uh", "ah", "aha", "wow", "haan", "han", "haa", "acha", "achha", "accha", "theek", "thik", "sahi", "hello",
        "hi", "hey", "salam", "haha", "hahaha", "hehe", "lol", "lmao", "jaldi", "quick", "quickly", "asap", "hurry", "foran", "thanks",
        "thank", "thx", "shukriya", "shukria", "meherbani", "mehrbani", "cheers", "yaar", "yar", "bro", "buddy", "mate", "dude", "pal",
        "oye", "oy", "abe", "abey", "hudhud", "wkwk", "oke", "nah"
    )

    /** The one-word verbs of [GAVE] and [GOT]. */
    private val MOVED: Set<String> by lazy { (GAVE + GOT).filter { ' ' !in it }.toSet() }

    private val MONEY_VERB_WORDS: Set<String> by lazy { (GAVE + GOT).filter { ' ' !in it }.toSet() }

    /**
     * Whether the shop and another man are both said as doers ("maine … Kamran ne …", "Kamran ne … main ne …", "usne … humne …"; the sixth
     * review of 14 Dec 2026). Five rounds of rules that tried to tell whose move the money was (BC-940, BC-942, BC-947, BC-948, BC-949)
     * each flipped readings that were right: such a sentence is never drafted as one entry — [Hudhud] opens the account and the owner
     * writes it, or two clauses each with one doer stay two entries.
     */
    fun bothDoers(text: String): Boolean {
        val w = tokenise(Digits.toLatin(text)).map { it.lowercase() }
        // A doer's mark, the doubtful "nai"/"nain" too ([maybeNe]): counting one only ever withholds a draft.
        fun neAt(k: Int) = k > 0 && (w[k] in NE || (w[k] in MAYBE_NE && w[k - 1] !in NOT_BEFORE_NE && w[k - 1].none { it.isDigit() }))
        val shopNe = w.indices.any { k -> (w[k] in SHOP_DOERS) || (neAt(k) && (!otherDid(w, k) || shopPeopleDid(w, k))) }
        val otherNe = w.indices.any { k -> (neAt(k) && w[k - 1] !in SHOP_DOERS && otherDid(w, k) && !shopPeopleDid(w, k)) || w[k] in THEY_DID }
        if (shopNe && otherNe) return true
        // The other man without "ne" beside the shop's "maine" (the seventh review, P-5, BC-995): "maine maal diya Kamran 500 de gaya",
        // "... pakra gaya", "... jama kara gaya", "maine Kamran ko maal diya 500 aa gaye / mil gaye" — a "gaya" compound of money is his
        // doing (or the money's coming), never the shop's "maine".
        if (shopNe && w.indices.any { k -> w[k] in GONE_FORMS && stemBefore(w, k) in GONE_STEMS }) return true
        // The shop without "ne" beside his "ne" (P-5): "Kamran ne maal diya main 500 de aaya" (the shop's "aaya" compound), and a bare
        // "main", "mai", "hum" that is not "in" ("khate main", "500 main se").
        return otherNe && bareShop(w)
    }

    /**
     * The shop said as a doer with no "ne" ([bothDoers], BC-995): its "aaya" compound ("de aaya", "le aaya") or a bare "main", "mai",
     * "hum". "Main" after a place or a figure is "in" only when a figure or the money follows it ("khate main 500 jama kiye",
     * "500 main se"); before anything else it is the shop ("Tahir ke haath main le liye").
     */
    private fun bareShop(w: List<String>): Boolean =
        w.indices.any { k -> w[k] in CAME_FORMS && stemBefore(w, k) in CAME_STEMS } ||
            w.indices.any { k -> w[k] in BARE_SHOP && w.getOrNull(k + 1) !in NE && w.getOrNull(k + 1) !in MAYBE_NE &&
                w.getOrNull(k + 1) !in setOf("se", "say", "sy") &&
                (k == 0 || w[k] != "main" || (w[k - 1] !in IN_NOUNS && w[k - 1].none { it.isDigit() }) ||
                    w.getOrNull(k + 1)?.let { n -> n.none { it.isDigit() } && n !in AFTER_IN } == true) }

    /** After "main" as "in": a figure, or the money and its putting in ("khate main 500 jama kiye", "account main paise bheje"). */
    private val AFTER_IN = setOf("paise", "paisay", "raqam", "rupay", "rupees", "rs", "cash", "jama", "transfer", "online", "se", "say", "bhi",
        "hi", "sirf", "total", "kul", "advance", "udhaar", "udhar")

    /** [bareShop] of a clause as it was said: [Hudhud] keeps two entries only when neither clause says the shop so. */
    fun bareShopDoer(text: String): Boolean = bareShop(tokenise(Digits.toLatin(text)).map { it.lowercase() })

    /** The word a compound's helping verb stands on, past "kar", "ke", "chala" ("de kar gaya", "le ke aaya"). */
    private fun stemBefore(w: List<String>, k: Int): String? {
        var j = k - 1
        while (j >= 0 && w[j] in setOf("kar", "ke", "kr", "kay", "chala", "chali", "chale", "कर", "के", "کر", "کے")) j--
        return w.getOrNull(j)
    }

    private val GONE_FORMS = setOf("gaya", "gayi", "gai", "gaye", "gae", "gya", "gyi", "gye", "giya", "gia", "गया", "गई", "गयी", "गए", "गये", "گیا", "گئی", "گئے", "گیے")
    private val GONE_STEMS = setOf("de", "dy", "dey", "le", "ly", "lay", "dekar", "deke", "lekar", "leke", "pakra", "pakda", "pakara", "thama",
        "kara", "karwa", "karva", "chhor", "chor", "chod", "chhod", "rakh", "aa", "a", "mil", "lauta", "lota", "bhijwa", "bhej",
        "दे", "ले", "देकर", "लेकर", "पकड़ा", "थमा", "करा", "छोड़", "रख", "आ", "मिल", "लौटा", "دے", "لے", "پکڑا", "تھما", "کرا", "چھوڑ", "رکھ", "آ", "مل", "لوٹا")
    private val CAME_FORMS = setOf("aaya", "aya", "aayi", "aaye", "ayi", "aye", "aai", "aae", "आया", "आई", "आयी", "आए", "آیا", "آئی", "آئے")
    private val CAME_STEMS = setOf("de", "dy", "dey", "le", "ly", "lay", "dekar", "deke", "lekar", "leke", "pakra", "pakda", "thama", "kara", "karwa",
        "chhor", "chor", "chod", "rakh", "lauta", "lota", "दे", "ले", "देकर", "लेकर", "पकड़ा", "थमा", "करा", "छोड़", "रख", "लौटा", "دے", "لے", "پکڑا", "تھما", "چھوڑ", "رکھ", "لوٹا")
    /** "I", "we" said bare. Not "mein" nor Urdu's "میں" (also "in"); Hindi writes "मैं" apart from "में". */
    private val BARE_SHOP = setOf("main", "mai", "hum", "ham", "hm", "मैं", "मै", "हम", "ہم")
    /** Before "main" as "in": "khate main", "account main", "is main" ([bothDoers]). */
    private val IN_NOUNS = setOf("khate", "khata", "khaate", "khatay", "account", "hisab", "hisaab", "dukan", "dukaan", "shop", "bank", "galle",
        "galla", "jeb", "haath", "hath", "ghar", "bazar", "bazaar", "mandi", "register", "copy", "diary", "book", "cash", "naam", "total", "baad",
        "bad", "badle", "bare", "is", "us", "jis", "kis", "in", "un", "aapas", "beech", "raste", "advance", "udhaar", "udhar", "qarz", "mahine",
        "hafte", "saal", "din", "raat", "shaam", "subah", "rupay", "rupees", "rs", "hazar", "sau", "lakh", "wallet", "easypaisa", "jazzcash",
        "online", "sheher", "shehar", "gaon", "market", "godown", "store", "bill", "parchi", "rate", "kilo", "bori", "maal", "meezan", "hbl",
        "ubl", "office", "factory", "khet", "zameen", "qeemat", "daam", "dam", "baat", "dil", "waqt", "time", "january", "february", "march",
        "april", "may", "june", "july", "august", "september", "october", "november", "december", "ramzan", "eid", "list", "file", "phone", "mobile")

    private val SHOP_DOERS = setOf("maine", "mainne", "mene", "maene", "mainay", "meine", "meny", "mainey", "mne", "humne", "hamne", "مینے", "ہمنے", "मैंने", "मैने", "हमने",
        // As they are typed (the seventh review, P-2, BC-992).
        "mainy", "menay", "meney", "mayne", "mny", "maney", "hmne", "humny", "hamny", "humnay", "hamnay", "humney", "hamney", "hmny",
        "मेने", "मेंने", "मैनें", "हमनें", "میںنے")
    /** Forms of asking for money ([customerActs]): the asker is not the one who handed it over. */
    private val ASKED_WORDS = setOf("manga", "maanga", "mange", "maange", "mangay", "mangi", "maangi", "talab", "mutalba", "مانگا", "مانگے", "مانگی",
        "मांगा", "माँगा", "मांगे", "माँगे", "मांगी", "माँगी")

    /** English verbs of money moving, for "… to me" ([customerActs], BC-938). */
    private val ENGLISH_MOVED = setOf("gave", "given", "paid", "sent", "transferred", "lent")
    private val TO_ME_FILLER = setOf("rs", "rupees", "rupee", "pkr", "the", "cash", "online", "money", "payment", "amount", "back", "of")

    /** "Me" and "us" as the one handed something, right after the verb. */
    private val TO_US = setOf("me", "us", "saya", "aku", "kami", "kita")

    /** "To me", "to us": Bengali's own words for it, which say so wherever they stand. */
    private val TO_US_ANYWHERE = setOf("আমাকে", "আমায়", "আমাদেরকে")

    /** The doer's mark, as the recognisers write it. */
    private val NE = setOf("ne", "nay", "ney", "ny", "nei", "nee", "نے", "ने")

    /** Before ne, the shop itself: I, we (and "aap", the owner's own polite "you", as a recogniser hears it). */
    private val WE_DID = setOf("main", "mein", "mai", "mae", "hum", "ham", "aap", "ap", "میں", "مین", "ہم", "آپ", "मैं", "मै", "हम", "आप",
        // Typed forms (BC-992): "me ne", "ma ne", "mn ne", "hm ne", "apan ne", Hindi "मे ने".
        "me", "ma", "mn", "mei", "hm", "apan", "मे", "में")

    /** A third person and ne written as one word. */
    private val THEY_DID = setOf("usne", "usnay", "isne", "isnay", "unhone", "unhonay", "inhone", "inhonay", "उसने", "इसने", "उन्होंने", "इन्होंने",
        "usny", "isny", "usney", "unhony", "inhony", "unhoney", "اسنے", "انہوںنے")

    /**
     * Every word that says money moved, either way: the words a customer's name is never made of (Hudhud sets them
     * aside before looking for one, 12 Nov 2026).
     */
    fun directionWords(): List<String> = GAVE + GOT

    /**
     * The single talk words the voice entry sets aside before looking for a name ([withoutTalk]; 2 Dec 2026, BC-595..599), for a
     * reader that wants the same list (Hudhud keeps its own, CASUAL_WORDS and FILLER). Not the phrases' words: "allah" and
     * "hafiz" are talk only inside "allah hafiz".
     */
    fun talkWords(): Set<String> = TALK_WORDS

    private val TALK_WORDS: Set<String> by lazy { TALK_FILLERS + TALK_ADDRESS }
}
