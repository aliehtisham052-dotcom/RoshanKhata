package com.innovation313.roshankhata.ui

import com.innovation313.roshankhata.data.AnswerCard
import com.innovation313.roshankhata.data.BookRecords.Picture
import com.innovation313.roshankhata.data.BookRecords.PictureOf
import com.innovation313.roshankhata.data.Hudhud
import com.innovation313.roshankhata.data.HudhudActChoice
import com.innovation313.roshankhata.data.HudhudActing
import com.innovation313.roshankhata.data.Meaning
import com.innovation313.roshankhata.data.VoiceQuestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What both cards draw alike of the choices and the pictures (2 Jan 2027): the glyph, the order, the words and what stays hidden. Made-up names. */
class HudhudCardLookTest {

    private fun picture(kind: PictureOf, who: String? = "Zarnab Traders", at: Long? = 1_767_000_000_000L, id: Long = 1L) = Picture(kind, id, "/none/$id.jpg", 7L, who, at, 4_500.0)

    @Test
    fun aChoiceWearsTheGlyphOfWhatItAsks() {
        assertEquals(HudhudCardLook.Glyph.GET, HudhudCardLook.glyph(Hudhud.Ask.Parties(listOf(1L))))
        assertEquals(HudhudCardLook.Glyph.TIME, HudhudCardLook.glyph(Hudhud.Ask.Person(listOf(1L), Hudhud.Facet.LAST_PAYMENT)))
        assertEquals(HudhudCardLook.Glyph.GOODS, HudhudCardLook.glyph(Hudhud.Ask.Took(listOf(1L), emptyList())))
        assertEquals(HudhudCardLook.Glyph.GOODS, HudhudCardLook.glyph(Hudhud.Ask.Guessed(Hudhud.Ask.Moved(listOf(1L), VoiceQuestion.Window.THIS_MONTH, got = false))))
        assertEquals(HudhudCardLook.Glyph.ASK, HudhudCardLook.glyph(Hudhud.Ask.Abilities))
        assertEquals(HudhudCardLook.Glyph.GET, HudhudCardLook.glyph(Meaning("book", "balance", "amount")))
        assertEquals(HudhudCardLook.Glyph.TIME, HudhudCardLook.glyph(Meaning("book", "payment", "amount", pick = "last")))
        assertEquals(HudhudCardLook.Glyph.GOODS, HudhudCardLook.glyph(Meaning("book", "sale", "list")))
        assertEquals(HudhudCardLook.Glyph.ASK, HudhudCardLook.glyph(Meaning("help", card = "faq_backup")))
        assertEquals("usual", HudhudCardLook.hint(listOf(""), "usual"))
        assertEquals("its own", HudhudCardLook.hint(listOf("its own"), "usual"))
    }

    @Test
    fun theOpenedChoiceLeavesTheOthersInTheirOrder() {
        assertEquals(listOf("a", "b", "c"), HudhudCardLook.rest(listOf("a", "b", "b", "c"), null))
        assertEquals(listOf("a", "c"), HudhudCardLook.rest(listOf("a", "b", "c"), "b"))
    }

    @Test
    fun onlyOneFaceStandsBesideItsName() {
        val face = picture(PictureOf.PERSON, at = null)
        assertEquals(face, HudhudCardLook.person(listOf(face)))
        assertNull(HudhudCardLook.person(listOf(face, face)))
        assertNull(HudhudCardLook.person(listOf(picture(PictureOf.BILL))))
        assertNull(HudhudCardLook.person(emptyList()))
    }

    @Test
    fun aRowSaysWhatItIsOfAndWhoseOnlyWhereTheyDiffer() {
        val bill = picture(PictureOf.BILL)
        val cheque = picture(PictureOf.CHEQUE, who = "Mehrab Stores", id = 2L)
        val say = { key: String -> "[$key]" }
        assertEquals("[bill_photo_label]", HudhudCardLook.title(bill, say))
        assertTrue(HudhudCardLook.title(picture(PictureOf.PERSON), say).contains("Zarnab Traders"))
        assertEquals(PictureOf.values().size, PictureOf.values().map { HudhudCardLook.kindWord(it) }.count { it.isNotBlank() })
        assertFalse(HudhudCardLook.sub(bill, listOf(bill, bill))!!.contains("Zarnab"))
        assertTrue(HudhudCardLook.sub(cheque, listOf(bill, cheque))!!.contains("Mehrab Stores"))
        assertNull(HudhudCardLook.sub(picture(PictureOf.PERSON, at = null), listOf(bill, cheque)))
        assertTrue(HudhudCardLook.sameName(Format.isolate("Zarnab Traders"), "Zarnab Traders"))
        assertFalse(HudhudCardLook.sameName(null, "Zarnab Traders"))
    }

    @Test
    fun hiddenMoneyIsDotsAndNothingElseChanges() {
        val line = HudhudCardLook.hide("Last paid: ${Format.moneyLtr(3_000.0, "Rs")}, 12 days ago", "Rs")
        assertFalse(line, line.contains("3,000"))
        assertTrue(line, line.contains(HudhudCardLook.MASK) && line.startsWith("Last paid: ") && line.endsWith("12 days ago"))
        assertEquals("Chak 12", HudhudCardLook.hide("Chak 12", "Rs"))
        assertEquals("Chak 12", HudhudCardLook.hide("Chak 12", ""))
    }

    /** His wing is out beside rows to choose from and pictures; a matter of faith stays quiet. */
    @Test
    fun hePointsToTheRows() {
        val calm = AnswerCard.Mood.CALM
        assertEquals(HudhudActing.Act.SHOW, HudhudActChoice.of(Hudhud.Ask.Unknown, HudhudActChoice.Card(calm, points = true)))
        assertEquals(HudhudActing.Act.PLAIN, HudhudActChoice.of(Hudhud.Ask.Unknown, HudhudActChoice.Card(calm, reverent = true, points = true)))
        assertEquals(HudhudActing.Act.SORRY, HudhudActChoice.of(Hudhud.Ask.Unknown, HudhudActChoice.Card(calm)))
    }
}
