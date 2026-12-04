package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * D75 (4 Dec 2026): the shop's notebook keeps short typed notes the owner saved (a word he means, how he is addressed, a manner, a
 * shop fact): 300 characters, 100 notes, never a PIN, password, OTP or card number. Pure rules; invented names and numbers.
 */
class HudhudNotebookTest {

    private val now = 1_800_000_000_000L

    private fun added(r: Pair<List<Note>, HudhudNotebook.Result>): Note = (r.second as HudhudNotebook.Result.Added).note

    @Test fun `text is trimmed and its spaces collapsed, a blank note is refused`() {
        assertEquals("mal = Urea", HudhudNotebook.clean("  mal \n\t =   Urea  "))
        val (notes, r) = HudhudNotebook.add(emptyList(), NoteKind.WORD, "  mal \n =  Urea ", now)
        assertEquals("mal = Urea", (r as HudhudNotebook.Result.Added).note.text)
        assertEquals(1, notes.size)
        assertEquals(HudhudNotebook.Result.Blank, HudhudNotebook.add(emptyList(), NoteKind.FACT, " \n\t ", now).second)
    }

    @Test fun `300 characters are kept and 301 are refused`() {
        val ok = "a".repeat(HudhudNotebook.MAX_CHARS)
        assertTrue(HudhudNotebook.add(emptyList(), NoteKind.FACT, ok, now).second is HudhudNotebook.Result.Added)
        val (notes, r) = HudhudNotebook.add(emptyList(), NoteKind.FACT, ok + "b", now)
        assertEquals(HudhudNotebook.Result.TooLong, r)
        assertTrue(notes.isEmpty())
        // Urdu letters count one each.
        assertTrue(HudhudNotebook.add(emptyList(), NoteKind.FACT, "ک".repeat(300), now).second is HudhudNotebook.Result.Added)
    }

    @Test fun `the 101st note is refused and no old note is dropped`() {
        var notes = emptyList<Note>()
        for (i in 1..100) notes = HudhudNotebook.add(notes, NoteKind.WORD, "word $i", now + i).first
        assertEquals(HudhudNotebook.MAX_NOTES, notes.size)
        val (after, r) = HudhudNotebook.add(notes, NoteKind.WORD, "word 101", now + 101)
        assertEquals(HudhudNotebook.Result.Full, r)
        assertEquals(notes, after)
        assertEquals("word 1", after.first().text)
        assertEquals(100, notes.map { it.id }.toSet().size)
    }

    @Test fun `card numbers and secrets after pin, password, otp, cvv are refused`() {
        val refused = listOf(
            "4111 1111 1111 1111", "4111-1111-1111-1111", "card 5500000000000004", "IBAN PK36SCBL0000001123456702",
            "PIN 4821", "my pin is 4821", "pin: 482193", "Password 1234 hai", "passcode=9090", "OTP 556677", "cvv 123",
            "میرا پن 4821 ہے", "پاسورڈ 12345", "मेरा पिन 4821", "पासवर्ड 1234", "PIN ۴۸۲۱"
        )
        for (t in refused) {
            assertTrue("should refuse: $t", HudhudNotebook.refuses(t))
            assertEquals(t, HudhudNotebook.Result.Refused, HudhudNotebook.add(emptyList(), NoteKind.FACT, t, now).second)
        }
    }

    @Test fun `a shop phone number and normal notes are kept`() {
        val kept = listOf(
            "Shop phone 03001234567", "Dukaan ka number 0300-1234567", "+92 300 1234567", "mal = Urea", "Mujhe Bhai Jan kaho",
            "Short answers, Roman Urdu mein", "Dukaan subah 8 baje khulti hai", "Urea ki bori 50 kg ki hai",
            "مال سے مراد یوریا ہے", "مجھے اپنا بھائی کہو", "दुकान 9 बजे खुलती है", "shopping 1234 items", "pin 12",
            "spinach 4821", "Rate 3500 per bag, 2024 stock"
        )
        for (t in kept) {
            assertFalse("should keep: $t", HudhudNotebook.refuses(t))
            assertTrue(t, HudhudNotebook.add(emptyList(), NoteKind.FACT, t, now).second is HudhudNotebook.Result.Added)
        }
    }

    @Test fun `ids are stable and a new note never takes a deleted id`() {
        var notes = emptyList<Note>()
        val a = added(HudhudNotebook.add(notes, NoteKind.WORD, "one", 5L)).also { notes = notes + it }
        val b = added(HudhudNotebook.add(notes, NoteKind.WORD, "two", 5L)).also { notes = notes + it }
        assertTrue(b.id > a.id)
        notes = HudhudNotebook.delete(notes, b.id)
        val c = added(HudhudNotebook.add(notes, NoteKind.WORD, "three", 7L))
        assertTrue(c.id != b.id)
    }

    @Test fun `edit changes the text and updatedAt, keeps id and createdAt, and checks like add`() {
        val (notes, r) = HudhudNotebook.add(emptyList(), NoteKind.MANNER, "short answers", now)
        val note = (r as HudhudNotebook.Result.Added).note
        val (edited, e) = HudhudNotebook.edit(notes, note.id, "  very  short answers ", now + 1000)
        val en = (e as HudhudNotebook.Result.Edited).note
        assertEquals(note.id, en.id)
        assertEquals(now, en.createdAt)
        assertEquals(now + 1000, en.updatedAt)
        assertEquals("very short answers", en.text)
        assertEquals(NoteKind.MANNER, en.kind)
        assertEquals(listOf(en), edited)
        assertEquals(NoteKind.ADDRESS, (HudhudNotebook.edit(notes, note.id, "x", now, NoteKind.ADDRESS).second as HudhudNotebook.Result.Edited).note.kind)
        assertEquals(HudhudNotebook.Result.Missing, HudhudNotebook.edit(notes, 999L, "x", now).second)
        assertEquals(HudhudNotebook.Result.Blank, HudhudNotebook.edit(notes, note.id, "  ", now).second)
        assertEquals(HudhudNotebook.Result.Refused, HudhudNotebook.edit(notes, note.id, "pin 4821", now).second)
        assertEquals(HudhudNotebook.Result.TooLong, HudhudNotebook.edit(notes, note.id, "a".repeat(301), now).second)
        assertEquals(notes, HudhudNotebook.edit(notes, note.id, "pin 4821", now).first)
    }

    @Test fun `delete removes only that id`() {
        val notes = listOf(Note(1, NoteKind.WORD, "a", 1, 1), Note(2, NoteKind.FACT, "b", 2, 2))
        assertEquals(listOf(notes[1]), HudhudNotebook.delete(notes, 1))
        assertEquals(notes, HudhudNotebook.delete(notes, 3))
    }

    @Test fun `encode and decode give every character back`() {
        val notes = listOf(
            Note(1, NoteKind.WORD, "mal = Urea", now, now),
            Note(2, NoteKind.FACT, "line one\nline two\r\nthree", now, now + 1),
            Note(3, NoteKind.MANNER, "say \"ji\" | not 'haan'\tok \\ back\\nslash \\p", now, now + 2),
            Note(4, NoteKind.ADDRESS, "مجھے بھائی جان کہو | मुझे भाई कहो 😀", now, now + 3)
        )
        assertEquals(notes, HudhudNotebook.decode(HudhudNotebook.encode(notes)))
        assertEquals(emptyList<Note>(), HudhudNotebook.decode(HudhudNotebook.encode(emptyList())))
        assertEquals(emptyList<Note>(), HudhudNotebook.decode(""))
    }

    @Test fun `a damaged line is skipped and never throws`() {
        val good = Note(7, NoteKind.FACT, "ok", 10, 20)
        val text = listOf(
            "x|FACT|1|2|t", "8|POEM|1|2|t", "9|FACT|1|2", "10|FACT|a|2|t", "11|FACT|1|2|bad\\q", "12|FACT|1|2|cut\\",
            "13|FACT|1|2|   ", "14|FACT|1|2|pin 4821", "15|FACT|1|2|" + "a".repeat(301), "0|FACT|1|2|zero id", "|||||",
            HudhudNotebook.encode(listOf(good)), "7|WORD|1|2|same id again"
        ).joinToString("\n")
        assertEquals(listOf(good), HudhudNotebook.decode(text))
        assertEquals(emptyList<Note>(), HudhudNotebook.decode("\u0000￿ garbage \r\n|"))
    }

    @Test fun `decode keeps at most 100 notes`() {
        val many = (1..150).map { Note(it.toLong(), NoteKind.WORD, "w$it", 1, 1) }
        val back = HudhudNotebook.decode(HudhudNotebook.encode(many))
        assertEquals(HudhudNotebook.MAX_NOTES, back.size)
        assertEquals(1L, back.first().id)
    }
}
