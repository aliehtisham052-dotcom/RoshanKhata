package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.MeaningReader.Kind
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The covering of a shop's names before its sentence is read. Every name here is made up. */
class MeaningReaderTest {
    private val known = "aaj ki ka ke kitna kitni hai hua rate khata cash sale milk bik kis ko of price the stock ریٹ کا کتنا ہے".split(" ")
    private val asked = "aaj ki ka kitna kitni hai rate khata cash sale stock".split(" ")
    private val cover = NameCover(ShopNames(
        people = listOf("Zorak Khan", "Zorak", "Cash sale", "A", "مزمل گوندل", "ওমর"),
        goods = listOf("Monthly Tuition", "tuition", "Rate", "Khata", "Cash", "Sale", "Milk", "20-20-20", "5", "K&Z Drip", "ٹیوشن", "টিউশন", "ट्यूशन"),
        companies = listOf("Varlo Chem"), villages = listOf("Dogran"), staff = listOf("Pinto")), known, asked)

    private fun over(s: String) = cover.over(s).text

    @Test fun eachKindGetsATaughtWordOfItsKind() {
        assertEquals("urea kitni bik gayi", over("monthly tuition kitni bik gayi"))
        assertEquals("Akbar ka khata", over("zorak khan ka khata"))
        assertEquals("Engro ko kitna dena hai", over("VARLO CHEM ko kitna dena hai"))
        assertEquals("Kot Ali ke gahak", over("Dogran ke gahak"))
        assertEquals("Kashif ki tankhwah", over("Pinto ki tankhwah"))
    }

    @Test fun theWordIsInTheSentencesOwnLetters() {
        assertEquals("یوریا کا ریٹ کتنا ہے؟", over("ٹیوشن کا ریٹ کتنا ہے؟"))
        assertEquals("यूरिया का दाम", over("ट्यूशन का दाम"))
        assertEquals("یوریا کا ریٹ کتنا ہے", over("monthly tuition کا ریٹ کتنا ہے"))
        assertEquals("urea ka rate", over("ٹیوشن ka rate"))
        assertEquals("یوریا", over("ٹیوشن")) // nothing but the name: its own letters
    }

    @Test fun theLongestNameIsTakenAndOnlyWholeWords() {
        val c = cover.over("Zorak Khan ne monthly tuition li")
        assertEquals("Akbar ne urea li", c.text)
        assertEquals(listOf("Zorak Khan", "Monthly Tuition"), c.found.map { it.name })
        assertEquals("zorakpur mein kitne gahak", over("zorakpur mein kitne gahak"))
        assertEquals("institution ka bill", over("institution ka bill"))
    }

    @Test fun lettersWrittenAnotherWayAreTheSameName() {
        assertEquals("اکبر کا کھاتہ", over("مزمّل گوندل کا کھاتہ"))
        assertEquals("urea khatam?", over("k&z drip khatam?"))
        assertEquals("urea ka stock", over("20-20-20 ka stock"))
    }

    @Test fun whatALanguageJoinsToAWordStays() {
        assertEquals("كم سعر الیوریا", over("كم سعر الٹیوشن"))
        assertEquals("ইউরিয়ার দাম কত", over("টিউশনের দাম কত").replace("ইউরিয়াের", "ইউরিয়ার"))
        assertEquals("zinc ureas", NameCover(ShopNames(emptyList(), listOf("Gizmo"), emptyList(), emptyList(), emptyList()), known, asked).over("zinc gizmos").text)
    }

    @Test fun anOrdinaryWordOfAQuestionIsNotAName() {
        for (s in listOf("rate kya hai", "cash kitna hai", "aaj ki sale kitni hui", "aaj ki cash sale kitni hai", "cash sale", "khata dikhao", "milk kitna bika",
            "Zorak ka khata", "urea ka rate", "sale ka rate kya tha")) {
            val named = if (s.startsWith("Zorak")) s.replace("Zorak", "Akbar") else if (s.startsWith("sale ka")) s.replace("sale", "urea") else s
            assertEquals(named, over(s))
        }
    }

    @Test fun anOrdinaryWordSaidAsAThingIsAName() {
        assertEquals("urea ka rate kya hai", over("khata ka rate kya hai"))
        assertEquals("urea ka stock kitna hai", over("cash ka stock kitna hai"))
        assertEquals("price of urea", over("price of cash"))
    }

    @Test fun aFigureOrALetterIsNeverAName() {
        assertEquals("5 bori A", over("5 bori A"))
    }

    @Test fun twoPeopleStayTwoAndOneStaysOne() {
        val c = NameCover(ShopNames(listOf("Zorak", "Pelli"), emptyList(), emptyList(), emptyList(), emptyList()), known, asked)
        assertEquals("Akbar ya Saleem, phir Akbar", c.over("Zorak ya Pelli, phir zorak").text)
        val talk = NameCover.Standing()
        assertEquals("Akbar?", c.over("Pelli?", talk).text)
        assertEquals("Saleem aur Akbar", c.over("Zorak aur Pelli", talk).text)
    }

    @Test fun theNameFoundIsToldWithItsPlace() {
        val s = "aaj monthly  TUITION kitni"
        val f = cover.over(s).found.single()
        assertEquals(Kind.GOODS, f.kind)
        assertEquals("Monthly Tuition", f.name)
        assertEquals("monthly  TUITION", f.said)
        assertEquals(f.said, s.substring(f.at))
    }

    @Test fun aShopWithNoNamesReadsTheSentenceAsItIs() {
        val none = emptyList<String>()
        val model = MeaningTiny.model()
        val r = MeaningReader(model, ShopNames(none, none, none, none, none))
        for (c in MeaningTiny.cases) {
            val n = r.readNamed(c.now, c.previous, c.offered, c.role)
            assertEquals(c.now, n.readAs)
            assertTrue(n.found.isEmpty())
            assertArrayEquals(model.read(c.now, c.previous, c.offered, c.role).vector, n.reading.vector, 0f)
        }
    }

    @Test fun theModelIsGivenTheCoveredSentenceAndTheCoveredTalk() {
        val model = MeaningTiny.model()
        val r = MeaningReader(model, ShopNames(listOf("Zorak"), listOf("Monthly tuition"), emptyList(), emptyList(), emptyList()))
        val n = r.readNamed("monthly tuition ka stock", "Zorak ka khata", "Zorak: 500", "customer")
        assertEquals("urea ka stock", n.readAs)
        assertArrayEquals(model.read("urea ka stock", "Akbar ka khata", "Akbar: 500", "customer").vector, n.reading.vector, 0f)
        assertEquals(listOf("Monthly tuition"), n.found.map { it.name })
    }
}
