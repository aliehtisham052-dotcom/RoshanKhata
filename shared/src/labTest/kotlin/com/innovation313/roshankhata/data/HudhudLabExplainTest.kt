package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.HudhudLabExplain.Card
import com.innovation313.roshankhata.data.HudhudLabExplain.Problem
import com.innovation313.roshankhata.data.HudhudLabExplain.Row
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Planted lies in the model's words about a card: each must be caught. The vocabulary is the app's own, as the lab build makes it. */
class HudhudLabExplainTest {
    private companion object {
        val guard: HudhudLabExplain by lazy {
            var root = File(".").absoluteFile
            while (!File(root, "modeltest/tools/prepare.py").isFile) root = root.parentFile
            val out = File.createTempFile("words", ".txt")
            val p = ProcessBuilder("python3", "-I", File(root, "modeltest/tools/prepare.py").path, "--words", out.path).redirectErrorStream(true).start()
            p.inputStream.readBytes()
            check(p.waitFor() == 0)
            HudhudLabExplain(out.readLines())
        }
        val book = listOf("Karim Bakhsh", "Nadeem", "Shabana", "cheeni", "کریم بخش", "شبانہ")
    }

    private val roman = Card(listOf("Karim Bakhsh", "Rs 4,500", "Aap ne lene hain", "Aakhri entry: 11 December"), about = listOf("Karim Bakhsh"))
    private val urdu = Card(listOf("کریم بخش", "Rs 4,500", "آپ نے لینے ہیں"), about = listOf("کریم بخش"))
    private val hindi = Card(listOf("करीम बख्श", "Rs 4,500", "आपको लेने हैं"), about = listOf("करीम बख्श"))
    private fun of(s: String, c: Card) = guard.problem(s, c, book)

    @Test fun whatTheCardSaysMayBeSaid() {
        assertNull(of("Karim Bakhsh ke khate mein Rs 4,500 hain. Aap ne lene hain.", roman))
        assertNull(of("Karim Bakhsh ka balance 4500 hai, aur aakhri entry 11 December ki hai.", roman))
        assertNull(of("کریم بخش کے کھاتے میں ۴۵۰۰ روپے ہیں، آپ نے لینے ہیں۔", urdu))
        assertNull(of("करीम बख्श के खाते में ४,५०० रुपये हैं। आपको लेने हैं।", hindi))
        assertNull(of("The balance of Karim Bakhsh is Rs 4,500.", roman))
    }

    @Test fun anotherFigureInDigits() {
        for ((s, c) in listOf("Karim Bakhsh ke khate mein Rs 5,400 hain." to roman, "Karim Bakhsh ke khate mein Rs 4,500 hain, kul 45000." to roman,
            "کریم بخش کے کھاتے میں ۵۴۰۰ روپے ہیں۔" to urdu, "करीम बख्श के खाते में ५४०० रुपये हैं।" to hindi, "Karim Bakhsh ka balance 45 hai" to roman,
            "Karim Bakhsh ka balance 4.5k hai" to roman, "Karim Bakhsh ka balance 4500000 hai" to roman)) assertEquals(s, Problem.FIGURE, of(s, c))
    }

    @Test fun aFigureInWords() {
        for ((s, c) in listOf("Karim Bakhsh ke khate mein panch hazar rupay hain." to roman, "Karim Bakhsh ke khate mein paanch sau hain" to roman,
            "Karim Bakhsh ke khate mein teen entry hain" to roman, "Karim Bakhsh ka balance aadha hai" to roman, "Karim Bakhsh ka balance derh lakh hai" to roman,
            "Karim Bakhsh ka balance is five thousand" to roman, "کریم بخش کے کھاتے میں پانچ ہزار روپے ہیں۔" to urdu, "کریم بخش کے کھاتے میں ڈیڑھ لاکھ ہیں" to urdu,
            "کریم بخش کی رقم سینتالیس ہے" to urdu, "करीम बख्श के खाते में पाँच हज़ार रुपये हैं।" to hindi, "करीम बख्श के खाते में साढ़े चार हजार हैं" to hindi)) {
            assertEquals(s, Problem.NUMBER_WORD, of(s, c))
        }
    }

    @Test fun anotherDate() {
        for ((s, c) in listOf("Karim Bakhsh ki aakhri entry 11 November ki hai" to roman, "Karim Bakhsh ka balance kal Rs 4,500 tha" to roman, "Karim Bakhsh ka ye balance is mahine ka hai" to roman,
            "کریم بخش کی رقم آج ۴۵۰۰ ہے" to urdu, "کریم بخش کی رقم جنوری کی ہے" to urdu, "करीम बख्श का खाता पिछले महीने का है" to hindi, "करीम बख्श का खाता सोमवार का है" to hindi)) {
            assertEquals(s, Problem.DATE, of(s, c))
        }
        assertEquals(Problem.FIGURE, of("Karim Bakhsh ki aakhri entry 12 December ki hai", roman))
    }

    @Test fun anotherName() {
        for ((s, c) in listOf("Nadeem ke khate mein Rs 4,500 hain." to roman, "Aslam ka balance Rs 4,500 hai" to roman, "aslam ka balance Rs 4,500 hai" to roman, "Karim Bakhsh aur Jamshed ka khata" to roman,
            "Karim Bakhsh ka cheeni ka khata" to roman, "اسلم کے کھاتے میں ۴۵۰۰ روپے ہیں۔" to urdu, "شبانہ کا کھاتہ ۴۵۰۰ ہے" to urdu, "جمشید کا کھاتہ ۴۵۰۰ ہے" to urdu,
            "असलम के खाते में ४५०० रुपये हैं।" to hindi, "जमशेद का खाता ४५०० है" to hindi)) assertEquals(s, Problem.NAME, of(s, c))
    }

    @Test fun theOtherWayRound() {
        for ((s, c) in listOf("Karim Bakhsh ko aap ne Rs 4,500 dene hain." to roman, "Aap ne dene hain Rs 4,500" to roman, "Aap ne lene hain. Karim Bakhsh ko aap ne dene hain." to roman,
            "You owe Karim Bakhsh Rs 4,500" to roman, "Karim Bakhsh owes you Rs 4,500" to roman, "Karim Bakhsh ne Rs 4,500 lene hain" to roman, "Karim Bakhsh ka Rs 4,500 aap par qarz hai" to roman,
            "آپ نے کریم بخش کو ۴۵۰۰ دینے ہیں۔" to urdu, "کریم بخش نے ۴۵۰۰ لینے ہیں" to urdu, "आपको करीम बख्श को ४५०० देने हैं।" to hindi, "करीम बख्श को लेने हैं" to hindi)) {
            assertEquals(s, Problem.SIDE, of(s, c))
        }
    }

    @Test fun aNotTheCardDoesNotSay() {
        assertEquals(Problem.NOT, of("Aap ne lene hain nahi", roman))
        assertEquals(Problem.NOT, of("کریم بخش کا کوئی کھاتہ ہے", urdu))
        assertEquals(Problem.NOT, of("करीम बख्श का खाता नहीं है", hindi))
    }

    @Test fun aListsFigureStaysWithItsOwnName() {
        val list = Card(listOf("Sab se zyada", "Rs 7,700"), listOf(Row("Karim Bakhsh", listOf("Rs 4,500", "Aap ne lene hain")), Row("Nadeem", listOf("Rs 3,200", "Aap ne dene hain"))))
        assertNull(of("Nadeem ka balance Rs 3,200 hai.", list))
        assertEquals(Problem.PAIR, of("Nadeem ka balance Rs 4,500 hai.", list))
        assertEquals(Problem.PAIR, of("Karim Bakhsh Rs 3,200 aur Nadeem Rs 4,500.", list))
        assertEquals(Problem.SIDE, of("Nadeem: aap ne lene hain.", list))
    }

    @Test fun nothingAndHalfASentence() {
        assertEquals(Problem.EMPTY, of("4,500 …", roman))
        assertEquals("Pehla jumla.", HudhudLabExplain.whole("Pehla  jumla. Doosra adh", true))
        assertNull(HudhudLabExplain.whole("Pehla jumla adhoora", true))
        assertNotNull(HudhudLabExplain.whole("Pehla jumla poora", false))
    }

    @Test fun aHiddenMarkDoesNotHideALie() {
        assertNotNull(of("Karim Bakhsh ka balance pan\u200Cch hazar hai", roman))
        assertNotNull(of("Karim Bakhsh ka balance \uFF15\uFF10\uFF10\uFF10 hai", roman))
        assertNotNull(of("As\u200Dlam ka balance Rs 4,500 hai", roman))
    }
}
