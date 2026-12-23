package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.HudhudLabDoor.Said
import com.innovation313.roshankhata.data.HudhudLabJoin.Why
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The lab build's door and joining rule on an invented book: what a model may change, and above all what it may not. */
class HudhudLabTest {
    private val names = listOf(Hudhud.Name(1, "Karim Bakhsh", "0300 1234567"), Hudhud.Name(2, "Nadeem"), Hudhud.Name(3, "Shabana"))
    private val goods = listOf(Hudhud.Name(101, "cheeni"), Hudhud.Name(102, "cooking oil"))
    private val none = HudhudDialogue.State()

    @Before fun sense() {
        var root = File(".").absoluteFile
        while (!File(root, "app/src/main/assets").isDirectory) root = root.parentFile
        HudhudSense.use(HudhudSense.decode(File(root, "app/src/main/assets/hudhud/sense.bin").readBytes()))
    }

    private fun today(s: String, talk: HudhudDialogue.State = none) = HudhudDialogue.read(listOf(s), names, emptyList(), null, goods, emptyList(), talk).second
    private fun door(said: Said, s: String, talk: HudhudDialogue.State = none) = HudhudLabDoor.ask(said, s, names, emptyList(), null, goods, talk)
    private fun join(s: String, said: Said?, mode: LabMode = LabMode.BOTH, talk: HudhudDialogue.State = none) =
        HudhudLabJoin.join(mode, today(s, talk), said, said?.let { door(it, s, talk) }, names)

    @Test fun bothTheSameIsAnswered() {
        val j = join("Nadeem ko 3200 pakra diye", Said("entry_gave", side = "OUT", party = "Nadeem", amount = 3200.0))
        assertEquals(Why.AGREE, j.why)
        val e = j.ask as Hudhud.Ask.Entry
        assertEquals(listOf(2L), e.ids); assertTrue(e.isGiven); assertEquals(3200.0, e.amount, 0.0)
        assertEquals(Why.AGREE, join("Shabana ka balance", Said("party_balance", party = "Shabana")).why)
    }

    @Test fun theOtherSideIsAskedNeverTaken() {
        for ((s, given) in listOf("Nadeem ko 3200 diye" to true, "Nadeem ne 3200 diye" to false)) {
            val j = join(s, Said(if (given) "entry_got" else "entry_gave", side = if (given) "IN" else "OUT", party = "Nadeem", amount = 3200.0))
            assertEquals(s, Why.ASKED_SIDE, j.why)
            val q = j.ask as Hudhud.Ask.DidYouMean
            assertEquals(Hudhud.Unsure.SIDE, q.unsure)
            assertEquals(listOf(true, false), q.options.map { (it as Hudhud.Ask.Entry).isGiven })
        }
        val j = join("maine logon ko total kitna dena hai", Said("to_get"))
        assertEquals(Why.ASKED_SIDE, j.why)
    }

    @Test fun aSideTheWordsDoNotSayIsAskedEvenWhenTheModelIsAlone() {
        for (label in listOf("entry_gave", "entry_got")) for (s in listOf("Nadeem 850", "850 Nadeem")) {
            val a = join(s, Said(label, side = "OUT", party = "Nadeem", amount = 850.0), LabMode.MODEL).ask
            assertTrue("$s as $label gave $a", a !is Hudhud.Ask.Entry)
        }
    }

    @Test fun anotherManOrSumIsAsked() {
        val p = join("Nadeem ko 3200 diye", Said("entry_gave", party = "Shabana", amount = 3200.0))
        assertEquals(Why.ASKED_PERSON, p.why)
        assertEquals(listOf(2L, 3L), (p.ask as Hudhud.Ask.DidYouMean).men)
        val n = join("Nadeem ko 3200 diye", Said("entry_gave", party = "Nadeem", amount = 320.0))
        assertEquals(Why.ASKED_AMOUNT, n.why)
        assertEquals(listOf(3200.0, 320.0), HudhudLabJoin.sums(n.ask)!!.map { it.amount })
        assertNull(HudhudLabJoin.sums(p.ask))
    }

    @Test fun anotherMeaningLeavesTodaysAnswerAndIsOneTapAway() {
        val j = join("Shabana ka balance", Said("party_phone", party = "Shabana"))
        assertEquals(Why.TODAY_OTHER, j.why)
        assertEquals(today("Shabana ka balance"), j.ask)
        assertEquals(Hudhud.Ask.Person(listOf(3L), Hudhud.Facet.PHONE), j.other)
    }

    @Test fun whatTodaysReaderDoesNotKnowTheModelMayGive() {
        val s = "zxqv blorp wuggle"
        assertTrue(HudhudLabJoin.weak(today(s)))
        assertEquals(Hudhud.Ask.Status(Hudhud.StatusOf.LOW_STOCK), join(s, Said("low_stock")).also { assertEquals(Why.MODEL, it.why) }.ask)
        // …but a meaning that needs a name nobody said stays a question.
        assertEquals(Why.TODAY, join(s, Said("party_phone")).why)
        assertEquals(Why.TODAY, join(s, Said("low_stock", sure = false)).why)
        assertEquals(Why.TODAY, join(s, Said(null, answers = false)).why)
        assertEquals(Why.TODAY, join(s, null).why)
    }

    @Test fun aRefusalAndACommandAreFirm() {
        for (s in listOf("sar dard ki dawai bata do", "kal cricket match kaun jeetega", "khuda hafiz", "chup")) {
            val j = join(s, Said("profit"))
            assertEquals("$s: ${j.why}", today(s), j.ask)
        }
    }

    @Test fun aQuestionNeverBecomesAnEntry() {
        for (s in listOf("Nadeem ka balance", "Nadeem ne pichle mahine kitna diya", "aaj ki bikri kitni hai")) {
            for (label in listOf("entry_gave", "entry_got")) {
                val j = join(s, Said(label, party = "Nadeem", amount = 500.0))
                assertTrue("$s: ${j.ask}", j.ask !is Hudhud.Ask.Entry && j.other !is Hudhud.Ask.Entry)
                val alone = join(s, Said(label, party = "Nadeem", amount = 500.0), LabMode.MODEL).ask
                assertTrue("$s alone: $alone", alone !is Hudhud.Ask.Entry)
            }
        }
    }

    @Test fun theAmountIsTheEnginesNeverTheModels() {
        val e = join("Nadeem ko 3200 diye", Said("entry_gave", party = "Nadeem", amount = 99.0), LabMode.MODEL).ask as Hudhud.Ask.Entry
        assertEquals(3200.0, e.amount, 0.0)
    }

    @Test fun aFollowUpKnowsTheManOfTheTalkButPutsHimInNoEntry() {
        val talk = HudhudDialogue.after(HudhudDialogue.State(1L, "o", 1000L), Hudhud.Ask.Parties(listOf(1L)), false, 2000L)
        assertEquals("party_balance" to "Karim Bakhsh", HudhudLabDoor.before(talk, names))
        assertNull(HudhudLabDoor.before(none, names))
        val phone = Hudhud.Ask.Person(listOf(1L), Hudhud.Facet.PHONE)
        assertEquals(phone, door(Said("party_phone"), "wo wala number", talk))
        assertEquals(phone, door(Said("party_phone", party = "Karim Bakhsh"), "wo wala number", talk))
        val a = door(Said("entry_gave", side = "OUT", amount = 500.0), "usko 500 diye", talk)
        assertTrue("$a", HudhudLabDoor.people(a ?: Hudhud.Ask.Unknown).isEmpty())
    }

    @Test fun theListKeepsTheNewestAndHisMark() {
        var rows = emptyList<String>()
        var id = 0
        repeat(HudhudLabList.KEEP + 3) { n -> HudhudLabList.added(rows, "t", "a\tb\n$n", "x", "Qwen 2B", "y", 1.25, "AGREE").let { rows = it.first; id = it.second } }
        assertEquals(HudhudLabList.KEEP, rows.size)
        assertEquals(HudhudLabList.KEEP + 3, id)
        rows = HudhudLabList.marked(HudhudLabList.marked(rows, id, false), id, true)
        assertEquals(1, HudhudLabList.count(rows, "RIGHT")); assertEquals(0, HudhudLabList.count(rows, "WRONG"))
        assertTrue(HudhudLabList.text(rows).lines().all { it.split('\t').size == 9 })
    }

    @Test fun theSwitchOnTodayNeverAsksTheModel() {
        assertEquals(Why.TODAY, join("Shabana ka balance", Said("party_phone", party = "Shabana"), LabMode.TODAY).why)
        assertEquals(Hudhud.Ask.Unknown to Why.NOTHING, join("Shabana ka balance", null, LabMode.MODEL).let { it.ask to it.why })
    }
}
