package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-2657 (23 Dec 2026): customers whose name is also a word. The rule that keeps "Sale Point" or "Kal Wala" from taking the shop's own questions
 * ([Hudhud.saidBook]) also hid Bahar, Aman, Asghar, Rafiq and "Malik Store": "Bahar ka number" opened the privacy page. Every common name and shop
 * name of these countries that is also a word is asked for his number, his balance and his account, and given and taken an entry; the man himself
 * must be met each time, in Roman and in Urdu letters, by his first name alone and by his whole name. Common given names; no real person.
 */
class HudhudNamesThatAreWordsTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    /** Roman, and Urdu where he is asked in Urdu too. */
    private val names = """
        Bahar:بہار Aman:امان Asghar:اصغر Akbar:اکبر Rafiq:رفیق Awal:اول Baqi:باقی Gul:گل Wali:ولی Haq:حق Malik:ملک Noor:نور Iqbal:اقبال Khushi:خوشی
        Sona:سونا Chand:چاند Sitara:ستارہ Moti:موتی Heera:ہیرا Shabnam:شبنم Kiran:کرن Saba:صبا Naseem:نسیم Sahil:ساحل Sagar:ساگر Badal:بادل
        Barkat:برکت Rahat:راحت Umeed:امید Himmat:ہمت Insaf:انصاف Sabir:صابر Shakir:شاکر Karam:کرم Fazal:فضل Rehmat:رحمت Inam:انعام Tohfa:تحفہ
        Dost:دوست Yar:یار Jan:جان Ustad:استاد Haji:حاجی Hafiz:حافظ Sardar:سردار Raja:راجہ Nawab:نواب Shehzada:شہزادہ Badshah:بادشاہ Wazir:وزیر
        Munshi:منشی Qazi:قاضی Imam:امام Master:ماسٹر Raees:رئیس Ameer:امیر Sher:شیر Baz:باز Shaheen:شاہین Bulbul:بلبل Mithu:مٹھو Pappu:پپو
        Chota:چھوٹا Kala:کالا Gora:گورا Lal:لال Roshan:روشن Siraj:سراج Ujala:اجالا Jumma:جمعہ Eid:عید Ramzan:رمضان Shaban:شعبان Rajab:رجب
        Mangal:منگل Basant:بسنت Toofan:طوفان Zaman:زمان Dunya:دنیا Kamal:کمال Jamal:جمال Jalal:جلال Iqrar:اقرار Amanat:امانت Imdad:امداد
        Khidmat:خدمت Faisal:فیصل Zahir:ظاہر Hasil:حاصل Fida:فدا Qurban:قربان Nisar:نثار Manzoor:منظور Maqbool:مقبول Mumtaz:ممتاز Afzal:افضل
        Azam:اعظم Kabir:کبیر Saghir:صغیر Sharif:شریف Latif:لطیف Aziz:عزیز Habib:حبیب Khalil:خلیل Rahi:راہی Musafir:مسافر Daulat:دولت
        Sultan:سلطان Zakir:ذاکر Hakim:حکیم Alam:عالم Adil:عادل Sadiq:صادق Amin:امین Ameen:امین Sabar:صبر Shukar:شکر Hayat:حیات Qismat:قسمت
        Naseeb:نصیب Kismat:قسمت Mubarak:مبارک Khair:خیر Bakhsh:بخش Riaz:ریاض Bagh:باغ Phool:پھول Anar:انار Saeed:سعید Hamid:حامد Mureed:مرید
        Nazar:نظر Nasir:ناصر Mehman:مہمان Naik:نیک Pyara:پیارا Lala:لالہ Seth:سیٹھ Mistri:مستری Darzi:درزی Dhobi:دھوبی Nai:نائی
        Umar:عمر Umer:عمر Shadi:شادی Chaudhry:چوہدری Sheikh:شیخ Mian:میاں Baba:بابا Rana:رانا Ehsan:احسان Shan:شان Dilbar:دلبر Waqar:وقار Izhar:اظہار
        Iman:ایمان Islam:اسلام Kainat:کائنات Sehar:سحر Subhan:سبحان Nawaz:نواز Akhtar:اختر Tariq:طارق Nadeem:ندیم Zia:ضیاء Safdar:صفدر
        Mehfooz:محفوظ Mashkoor:مشکور Masroor:مسرور Mashhood:مشہود Muneer:منیر Zahoor:ظہور Hazoor:حضور Ghulam:غلام Banda:بندہ Rasheed:رشید
        Mukhtar:مختار Hakeem:حکیم Wakeel:وکیل Munir:منیر Sajjad:سجاد Bashir:بشیر Nazir:نذیر Basheer:بشیر Taj:تاج Shah:شاہ Pir:پیر Budha:بڈھا Khalifa:خلیفہ
    """.trim().split(Regex("\\s+")).map { it.split(':') }

    private val shops = listOf("Malik Store" to "ملک سٹور", "Sale Point" to null, "Cash and Carry" to null, "New Medical Store" to null, "Al Noor Store" to "النور سٹور",
        "City Mobile" to null, "Bank Road Traders" to null, "Naya Bazar Store" to null, "Rate Center" to null, "Company Wala" to "کمپنی والا", "Dukan Wala" to "دکان والا",
        "Khad Center" to null, "Beej Bhandar" to null, "Easy Mobile" to null, "Hisaab Traders" to null, "Udhaar Wala" to "ادھار والا", "Doodh Wala" to "دودھ والا",
        "Balance Autos" to null, "Bismillah Store" to "بسم اللہ سٹور", "Kal Wala" to null, "Market Karyana" to null, "Order House" to null, "Shop Number 5" to null,
        "Paisa Bhai" to null, "Stock Exchange Traders" to null, "Profit Traders" to null, "Help Medical" to null, "Backup Computers" to null, "Bara Bhai" to null, "Aaj Traders" to null)

    private val roman = listOf("%s ka number", "%s ka balance", "%s ka khata dikhao", "%s ko 500 diye", "%s se 300 liye", "%s ne kitna diya")
    private val urdu = listOf("%s کا نمبر", "%s کا بیلنس", "%s کا کھاتہ دکھاؤ", "%s کو 500 دیے", "%s سے 300 لیے")

    private fun met(a: Ask): List<Long> = when (a) {
        is Ask.Guessed -> met(a.ask)
        is Ask.Entry -> a.ids
        is Ask.DidYouMean -> a.options.flatMap { met(it) }
        else -> HudhudDialogue.peopleOf(a).orEmpty()
    }

    private fun ask(said: String, saved: String, wrong: MutableList<String>) {
        val book = listOf(Hudhud.Name(1, saved), Hudhud.Name(2, "Kamran Traders"), Hudhud.Name(3, "Tariq Mehmood"), Hudhud.Name(4, "زاہد"))
        for (f in if (said.any { it in 'a'..'z' }) roman else urdu) {
            val s = f.format(said)
            val a = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())
            asked++
            if (1L !in met(a)) wrong += "[$s] in a book with $saved -> $a".replace(Hudhud::class.java.name, "Hudhud")
        }
    }
    private var asked = 0

    private fun none(wrong: List<String>, atMost: Int) {
        println("Names that are words: $asked asked, ${wrong.size} did not meet the man")
        wrong.forEach { println("  $it") }
        assertTrue("${wrong.size} of $asked did not meet the man (at most $atMost):\n" + wrong.joinToString("\n"), wrong.size <= atMost)
    }

    @Test fun `a man called by a word, saved by it alone`() {
        val wrong = ArrayList<String>()
        for (n in names) for (x in n) ask(x, x, wrong)
        none(wrong, 0)
    }

    @Test fun `a man called by a word, saved with a second name`() {
        val wrong = ArrayList<String>()
        for (n in names) { ask(n[0], n[0] + " Hussain", wrong); ask(n[0] + " Hussain", n[0] + " Hussain", wrong); ask(n[1], n[1] + " حسین", wrong) }
        none(wrong, 0)
    }

    @Test fun `a shop called by the shop's own words`() {
        val wrong = ArrayList<String>()
        for ((r, u) in shops) { ask(r, r, wrong); if (u != null) ask(u, u, wrong) }
        none(wrong, 0)
    }

    /** What his household paid is still about him; what he is asked to recite is no greeting (the review sweep, 23 Dec 2026). */
    @Test fun `his wife paid, and a ghazal`() {
        val book = listOf(Hudhud.Name(1, "Kamran"), Hudhud.Name(2, "Ali Raza"))
        for (s in listOf("Kamran ki biwi ne 500 diye", "Kamran ki biwi 500 de gayi"))
            assertTrue(s, 1L in met(Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())))
        val g = Hudhud.understand("Ghazal sunao", book, emptyList(), null, emptyList(), null, emptyList())
        assertTrue("$g", g is Ask.OffTopic)
    }
}
