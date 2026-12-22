package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.DesktopDatabase
import com.innovation313.roshankhata.data.LedgerEntry
import com.innovation313.roshankhata.data.Party
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** H4-09: after a restore each signature is on its own entry again, and one with no entry is set aside, never deleted. Invented names. */
class SignatureAfterRestoreDeskTest {

    private fun sign(home: File, id: Long, width: Int) =
        assertTrue(EntrySignatures.save(home, 1L, id, BufferedImage(width, 5, BufferedImage.TYPE_INT_ARGB)))

    private fun widthOf(home: File, id: Long): Int? = EntrySignatures.load(home, 1L, id)?.width

    @Test
    fun `signatures follow their entries to the new numbers`() = runBlocking {
        val dir = Files.createTempDirectory("rk-sigrestore").toFile()
        val old = DesktopDatabase.open(dir.resolve("old.db"))
        val new = DesktopDatabase.open(dir.resolve("new.db"))
        try {
            val a = old.khataDao().insertParty(Party(name = "Hina"))
            fun entry(party: Long, uid: String, n: Int) = LedgerEntry(partyId = party, amount = 100.0 * n, isGiven = true, entryNumber = "RK-$n", uid = uid)
            val hina = old.khataDao().insertEntry(entry(a, "uid-hina", 1))
            val bilal = old.khataDao().insertEntry(entry(a, "uid-bilal", 2))
            val gone = old.khataDao().insertEntry(entry(a, "uid-gone", 3))
            sign(dir, hina, 11); sign(dir, bilal, 22); sign(dir, gone, 33)
            val before = EntrySignatures.before(old.khataDao(), dir, 1L)
            assertEquals(mapOf(hina to "uid-hina", bilal to "uid-bilal", gone to "uid-gone"), before)

            // The restored book has the two the other way round, and a stranger where the third was.
            val b = new.khataDao().insertParty(Party(name = "Hina"))
            val bilalNow = new.khataDao().insertEntry(entry(b, "uid-bilal", 2))
            val hinaNow = new.khataDao().insertEntry(entry(b, "uid-hina", 1))
            val stranger = new.khataDao().insertEntry(entry(b, "uid-new", 4))
            assertEquals("they change places", hina to bilal, bilalNow to hinaNow)
            assertEquals(2, EntrySignatures.after(new.khataDao(), dir, 1L, before))
            assertEquals(11, widthOf(dir, hinaNow))
            assertEquals(22, widthOf(dir, bilalNow))
            assertFalse("nobody's signature on the stranger's entry", EntrySignatures.file(dir, 1L, stranger).exists())
            assertTrue("kept, not deleted", File(EntrySignatures.dir(dir, 1L), "unmatched/sig_$gone.png").isFile)
        } finally {
            old.close(); new.close(); dir.deleteRecursively()
        }
    }
}
