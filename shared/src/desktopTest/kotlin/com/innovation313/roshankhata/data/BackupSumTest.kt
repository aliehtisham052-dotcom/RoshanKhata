package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * BC-2307 (22 Dec 2026): a plain backup knows when it was changed after it was made, and a file of an older release, which
 * carries no sum, restores as it always did. Read whole and a page at a time. Invented names and figures.
 */
class BackupSumTest {
    private lateinit var dir: File
    private lateinit var plain: String

    @Before fun open() = runBlocking {
        dir = Files.createTempDirectory("rk-sum").toFile()
        val db = DesktopDatabase.open(dir.resolve("source.db"))
        val dao = db.khataDao()
        val p = dao.party("کامران Test \uD83C\uDF3E")
        dao.gave(p, 4_500.0)
        dao.insertEntryNumbered(LedgerEntry(partyId = p, amount = 10.0, isGiven = false, entryNumber = "", note = "two\r\nlines, half a picture \uD83C"))
        val f = dir.resolve("plain.txt")
        BackupSeal.writer(f.outputStream(), null).use { BackupCodec.exportTo(dao, "Shop", JSONObject(), it) }
        plain = f.readText()
        db.close()
    }

    @After fun close() { BackupCodec.pagedFromBytes = BackupCodec.PAGED_RESTORE_BYTES; dir.deleteRecursively() }

    private fun read(text: ByteArray, paged: Boolean): Pair<BackupCodec.ImportResult, BackupCodec.ParsedBackup?> {
        BackupCodec.pagedFromBytes = if (paged) 0L else Long.MAX_VALUE
        return BackupCodec.parseFile(dir.resolve("copy.txt").apply { writeBytes(text) })
    }
    private fun read(text: String, paged: Boolean) = read(text.toByteArray(), paged)
    private fun why(r: Pair<BackupCodec.ImportResult, *>) = (r.first as? BackupCodec.ImportResult.Failed)?.why

    /** The same book as an older release writes it: no sum, and no word of one. */
    private fun old(text: String = plain) = text.substringBeforeLast(",\n  \"${BackupSum.KEY}\"").plus("\n}")
        .replace(Regex("\\s*\"${BackupSum.FLAG}\"\\s*:\\s*true\\s*,?"), "")

    @Test fun `one digit changed, 4,500 to 4,700, is refused and the book is not touched`() = runBlocking {
        val amount = Regex("\"amount\":\\s*4500(\\.0)?")
        assertEquals("the figure is in the file once", 1, amount.findAll(plain).count())
        val changed = plain.replace(amount) { it.value.replace("4500", "4700") }
        for (paged in listOf(false, true)) {
            val r = read(changed, paged)
            assertEquals("paged $paged", BackupCodec.ImportResult.Why.CHANGED, why(r))
            assertNull("nothing is handed over to restore", r.second)
            assertTrue("as it was written it is taken", read(plain, paged).first is BackupCodec.ImportResult.Ok)
        }
        // The same change in an older release's file, which has nothing to know it by, is read as before.
        assertEquals(4_700.0, read(old(changed), false).second!!.entries.first().amount, 0.0)
    }

    @Test fun `an older release's file restores exactly as before`() = runBlocking {
        val before = old()
        assertTrue(!before.contains("heckSum"))
        for (paged in listOf(false, true)) {
            val copy = read(before, paged).second!!
            val db = DesktopDatabase.open(dir.resolve("restored-$paged.db"))
            try {
                BackupCodec.restoreLedger(db.khataDao(), copy)
                assertEquals(4_490.0, db.khataDao().partiesWithBalanceOnce().single().balance, 0.0)
            } finally { db.close() }
        }
        assertEquals(read(before, false).second!!.entries, read(plain, false).second!!.entries)
    }

    @Test fun `every single letter changed anywhere is refused`() {
        val whole = plain.toByteArray()
        val r = java.util.Random(11)
        // Every place in the last lines (the sum itself), and a few hundred of the rest.
        val places = (whole.size - 110 until whole.size) + List(300) { r.nextInt(whole.size) }
        for (at in places) {
            val hurt = whole.copyOf().also { it[at] = (it[at].toInt() xor 1).toByte() }
            assertTrue("byte $at of ${whole.size}", read(hurt, at % 2 == 0).first is BackupCodec.ImportResult.Failed)
        }
    }

    @Test fun `the sum taken off, or the end cut and closed again, is refused`() {
        val noSum = plain.substringBeforeLast(",\n  \"${BackupSum.KEY}\"") + "\n}"
        assertEquals(BackupCodec.ImportResult.Why.CHANGED, why(read(noSum, false)))
        assertEquals(BackupCodec.ImportResult.Why.CHANGED, why(read(noSum, true)))
        assertEquals("something written after the end", BackupCodec.ImportResult.Why.CHANGED, why(read(plain + "x", false)))
    }

    @Test fun `line ends another program rewrote, and blank space at the end, change nothing`() {
        for (paged in listOf(false, true)) for (text in listOf(plain.replace("\n", "\r\n"), plain + "\n", plain + "\r\n\r\n  "))
            assertTrue(read(text, paged).first is BackupCodec.ImportResult.Ok)
    }

    @Test fun `an older release reads the new file - the same format, two names it passes over`() {
        // What an older reader does with it: every name it does not know is put by and never asked for.
        val root = JSONObject(plain)
        assertEquals(21, root.getInt("version"))
        assertEquals("RoshanKhata", root.getString("format"))
        assertEquals(true, root.get(BackupSum.FLAG))
        assertTrue(root.getString(BackupSum.KEY).matches(Regex("sha256:[0-9a-f]{64}")))
        for (k in listOf(BackupSum.FLAG, BackupSum.KEY)) root.remove(k)
        assertTrue("and without them it is an older release's file", BackupCodec.parseText(root.toString()).first is BackupCodec.ImportResult.Ok)
    }

    @Test fun `a file bigger than one read keeps its sum - split across every buffer`() = runBlocking {
        val db = DesktopDatabase.open(dir.resolve("big.db"))
        try {
            val p = db.khataDao().party("Kamran Test")
            repeat(700) { db.khataDao().gave(p, 100.0 + it) }
            val out = java.io.StringWriter()
            BackupCodec.exportTo(db.khataDao(), "Shop", JSONObject(), out)
            val text = out.toString()
            assertTrue(text.length > 100_000)
            for (step in listOf(1, 7, 511, 1_023, 1_024, 1_025, 8_192)) {
                val slow = object : java.io.FilterInputStream(text.byteInputStream()) {
                    override fun read(b: ByteArray, off: Int, len: Int) = super.read(b, off, minOf(len, step))
                }
                assertTrue("$step at a time", BackupCodec.parseStream(slow).first is BackupCodec.ImportResult.Ok)
            }
        } finally { db.close() }
    }

    @Test fun `a locked copy opens and carries the same text`() = runBlocking {
        val f = dir.resolve("locked.rkb")
        BackupSeal.sealFile(dir.resolve("plain.txt"), f, "made-up words 123", BackupSeal.MIN_ITERATIONS)
        for (paged in listOf(false, true)) {
            BackupCodec.pagedFromBytes = if (paged) 0L else Long.MAX_VALUE
            assertTrue(BackupCodec.parseFile(f, listOf("made-up words 123")).first is BackupCodec.ImportResult.Ok)
        }
    }
}
