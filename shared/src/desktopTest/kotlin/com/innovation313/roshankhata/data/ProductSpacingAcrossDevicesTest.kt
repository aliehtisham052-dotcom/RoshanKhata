package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

/** BC-3010: a no-break space (WhatsApp, Excel, a web page) is a space on the phone and was none on the computer. */
class ProductSpacingAcrossDevicesTest {
    private val nbsp = "Noor\u00A0Soap"

    @Test fun `every kind of space is one space, on every device`() {
        for (s in listOf("\u00A0", "\u202F", "\u2007", "\u3000", "\u2003", "\t", " \u00A0 ", "\n"))
            assertEquals("U+%04X".format(s[0].code), "noor soap", ProductName.key(" Noor${s}Soap$s"))
        // Android's "\\s" is the Unicode one: the key says the same whichever of the two reads it.
        assertEquals("noor soap", ProductName.key(nbsp).replace(Regex("(?U)\\s+"), " "))
        assertEquals("صابن نور", ProductName.key("صابن\u00A0نور"))
    }

    @Test fun `a computer's book that holds the two spellings as two products goes into a phone whole`() = runBlocking {
        val dir = Files.createTempDirectory("rk-space").toFile()
        val pc = DesktopDatabase.open(dir.resolve("pc.db")); val phone = DesktopDatabase.open(dir.resolve("phone.db"))
        try {
            // As the computer wrote them before this fix.
            val plain = pc.khataDao().insertProduct(Product(name = "Noor Soap", nameKey = "noor soap", normalisedName = "noorsoap"))
            val pasted = pc.khataDao().insertProduct(Product(name = nbsp, nameKey = ProductName.oldKey(nbsp)!!, normalisedName = "noorsoap"))
            assertEquals("the pasted name finds its own product, no third is made", plain, pc.khataDao().findOrCreateProduct(nbsp).id)
            val out = java.io.StringWriter()
            BackupCodec.exportTo(pc.khataDao(), "Noor Store", org.json.JSONObject(), out)
            val (result, data) = BackupCodec.parseText(out.toString())
            assertTrue("$result", result is BackupCodec.ImportResult.Ok)
            BackupCodec.restoreLedger(phone.khataDao(), data!!)
            assertEquals(setOf(plain, pasted), phone.khataDao().allProductsForBackup().map { it.id }.toSet())
        } finally { pc.close(); phone.close(); dir.deleteRecursively() }
    }

    @Test fun `a file's key that is not its name's is still worked out again`() {
        assertEquals("urea", ProductName.restoredKey("Urea", "someone else's"))
        assertEquals("urea", ProductName.restoredKey("Urea", null))
    }
}
