package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.words.desktopWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.util.Locale

/** P5-26, W4-09 (22 Dec 2026): a conflict's heading is the screen's own name, never the table's. */
class ConflictTableWordsTest {
    private val words = desktopWords(Locale.ENGLISH)

    @Test fun `every synced table has a name of the app's`() {
        val plain = ConflictWords.table(words, "no_such_table")
        for (t in SyncSchema.tables) {
            val said = ConflictWords.table(words, t.name)
            assertFalse(t.name, said.isBlank() || said.contains('_'))
            assertNotEquals("${t.name} is only an entry", plain, said)
        }
    }

    @Test fun `what is wrong is a sentence of the app's`() {
        for (p in listOf(LiveSync.PROBLEM_TWICE, LiveSync.PROBLEM_KEPT)) assertNotEquals(p, ConflictWords.value(words, "problem", p))
        assertEquals("a reason of the engine's own stays", "something else", ConflictWords.value(words, "problem", "something else"))
    }

    @Test fun `what is wrong stands first, then the money`() {
        assertEquals(listOf("problem", "amount", "note"), listOf("note", "amount", "problem").sortedBy(ConflictWords::first))
    }
}
