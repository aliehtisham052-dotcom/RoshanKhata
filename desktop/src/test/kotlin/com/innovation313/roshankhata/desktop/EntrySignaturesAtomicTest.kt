package com.innovation313.roshankhata.desktop

import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-057: a signature or picture that cannot be saved leaves the old one in place and is told as not saved. */
class EntrySignaturesAtomicTest {

    private fun picture(w: Int) = BufferedImage(w, 10, BufferedImage.TYPE_INT_ARGB)

    /** The place the new picture is written first, taken by a folder with something in it: the write cannot succeed. */
    private fun block(tmp: File) { tmp.mkdirs(); File(tmp, "x").writeText("x") }

    @Test
    fun `a signature that cannot be written keeps the old one and says so`() {
        val home = Files.createTempDirectory("rk-sig").toFile()
        try {
            assertTrue(EntrySignatures.save(home, 1L, 5L, picture(20)))
            val f = EntrySignatures.file(home, 1L, 5L)
            block(File(f.parentFile, f.name + ".tmp"))
            assertFalse(EntrySignatures.save(home, 1L, 5L, picture(30)))
            assertEquals("the old proof", 20, EntrySignatures.load(home, 1L, 5L)!!.width)
        } finally { home.deleteRecursively() }
    }

    @Test
    fun `a new signature takes the old one's place and leaves nothing beside it`() {
        val home = Files.createTempDirectory("rk-sig2").toFile()
        try {
            EntrySignatures.save(home, 1L, 5L, picture(20))
            assertTrue(EntrySignatures.save(home, 1L, 5L, picture(30)))
            assertEquals(30, EntrySignatures.load(home, 1L, 5L)!!.width)
            assertFalse(File(EntrySignatures.dir(home, 1L), "sig_5.png.tmp").exists())
        } finally { home.deleteRecursively() }
    }

    @Test
    fun `a photo that cannot be written keeps the old one`() {
        val home = Files.createTempDirectory("rk-face").toFile()
        try {
            val source = File(home, "new.png").also { javax.imageio.ImageIO.write(BufferedImage(40, 40, BufferedImage.TYPE_INT_RGB), "png", it) }
            val target = Photos.partyFile(home, 1L, 7L)
            assertTrue(Photos.save(source, target))
            val before = target.readBytes()
            block(File(target.path + ".tmp"))
            assertFalse(Photos.save(source, target, max = 10))
            assertTrue(before.contentEquals(target.readBytes()))
        } finally { home.deleteRecursively() }
    }

    @Test
    fun `who did what names a signature only when it was kept`() {
        val done = DeskSource.part("EntryReceipt.kt", "onDone = { picture ->", "onCancel = { signing = false }")
        assertTrue(done.contains("if (!EntrySignatures.save(home, businessId, e.id, picture)) { pictureLost = true }"))
        assertTrue(done.indexOf("dao.log(") > done.indexOf("else"))
    }
}
