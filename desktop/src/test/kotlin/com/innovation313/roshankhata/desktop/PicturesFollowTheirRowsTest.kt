package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.DesktopDatabase
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.LedgerEntry
import com.innovation313.roshankhata.data.Party
import com.innovation313.roshankhata.desktop.invoice.ProfileImages
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files

/** A face, a signature and the shop's own pictures go and stay with their rows (R6b-40, 42, 43, 56; BC-3424, BC-3425, BC-3436). Invented names. */
class PicturesFollowTheirRowsTest {
    private fun withBook(block: suspend (KhataDao, File) -> Unit) = runBlocking {
        val home = Files.createTempDirectory("rk-pics").toFile()
        val db = DesktopDatabase.open(home.resolve("khata.db"))
        try { block(db.khataDao(), home) } finally { db.close(); home.deleteRecursively() }
    }

    private fun picture(f: File): File { f.parentFile.mkdirs(); javax.imageio.ImageIO.write(BufferedImage(20, 20, BufferedImage.TYPE_INT_RGB), "png", f); return f }

    @Test fun `a face not written with its row leaves the old one, a written one takes its place`() = withBook { dao, home ->
        val old = picture(Photos.partyFile(home, 1, 1))
        val id = dao.insertParty(Party(name = "Demo Gahak", phone = null, isCustomer = true, photoPath = old.path))
        val fresh = picture(Photos.newPartyFile(home, 1, id, 5L))
        try { Photos.withFace(dao, home, { emptySet() }, old.path, fresh.path) { error("disk full") }; fail() } catch (e: IllegalStateException) { }
        assertTrue("the old face stands", old.isFile)
        assertFalse("the new one goes", fresh.exists())
        picture(fresh)
        assertTrue(Photos.withFace(dao, home, { emptySet() }, old.path, fresh.path) { dao.updateParty(dao.getParty(id)!!.copy(photoPath = fresh.path)); true })
        assertTrue(fresh.isFile)
        assertFalse(old.exists())
    }

    @Test fun `delete forever takes the signature of the entries it took, and no other`() = withBook { dao, home ->
        val p = dao.insertParty(Party(name = "Demo Gahak", phone = null, isCustomer = true))
        val ids = List(2) { dao.insertEntryWithItems(LedgerEntry(partyId = p, amount = 100.0, isGiven = true, entryNumber = ""), emptyList()) }
        (ids + 999L).forEach { picture(EntrySignatures.file(home, 1, it)) }
        EntrySignatures.purging(dao, home, 1) { dao.softDeleteEntry(ids[0]); dao.purgeEntry(ids[0]) }
        assertFalse(EntrySignatures.file(home, 1, ids[0]).exists())
        assertTrue(EntrySignatures.file(home, 1, ids[1]).isFile)
        assertTrue("one that had no entry before is left", EntrySignatures.file(home, 1, 999).isFile)
    }

    @Test fun `a signature changed or deleted leaves no second copy`() {
        val dir = Files.createTempDirectory("rk-own-pics").toFile()
        try {
            val images = ProfileImages(dir)
            val src = picture(dir.resolve("in/a.png"))
            repeat(2) { assertTrue(images.set(ProfileImages.Kind.SIGNATURE, src)) }
            assertEquals(listOf("signature.png"), dir.listFiles()!!.filter { it.isFile }.map { it.name })
            dir.resolve("signature.png.bak").writeText("an older version's")
            assertTrue(images.remove(ProfileImages.Kind.SIGNATURE))
            assertTrue(dir.listFiles()!!.none { it.isFile })
        } finally { dir.deleteRecursively() }
    }

    @Test fun `a crop box smaller than the smallest at the edge is dragged without a fall`() {
        val small = CropBox(0f, 0f, 10f, 10f)
        for (h in 0..CROP_WHOLE) for (d in listOf(-50f, 50f)) small.moved(h, d, d, 12f, 12f).let { b ->
            assertTrue("$h $d $b", b.l in 0f..b.r && b.t in 0f..b.b && b.r <= 12f && b.b <= 12f)
        }
    }
}
