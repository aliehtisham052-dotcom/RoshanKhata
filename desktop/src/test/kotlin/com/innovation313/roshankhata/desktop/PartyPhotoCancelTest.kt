package com.innovation313.roshankhata.desktop

import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-230, RK-109: a party's face is written on Save only, taken off for good, and letters are no phone number. */
class PartyPhotoCancelTest {

    @Test
    fun `the face is copied, kept or taken off as Save finds the form`() {
        val home = Files.createTempDirectory("rk-face").toFile()
        try {
            val chosen = File(home, "chosen.png").also { javax.imageio.ImageIO.write(BufferedImage(50, 20, BufferedImage.TYPE_INT_RGB), "png", it) }
            val face = Photos.partyFile(home, 1L, 3L)
            assertEquals(face.absolutePath, (keepFace(chosen, null, face) as FaceKept.At).path)
            assertTrue(face.isFile)
            assertEquals("nothing chosen: as it was", "old.jpg", (keepFace(null, "old.jpg", face) as FaceKept.At).path)
            assertTrue(face.isFile)
            val text = File(home, "notes.txt").also { it.writeText("not a picture") }
            assertTrue(keepFace(text, null, face) is FaceKept.Failed)
            assertTrue("the old face stays", face.isFile)
            assertEquals(null, (keepFace(null, null, face) as FaceKept.At).path)
            assertTrue("the old face stays until the row is written: Photos.withFace lets it go (BC-3424)", face.exists())
        } finally { home.deleteRecursively() }
    }

    @Test
    fun `choosing a face writes nothing, and Save stands outside the scroll`() {
        val form = DeskSource.part("PartyForm.kt", "fun PartyForm(", "/** What Save did with a party's face")
        assertFalse(form.contains("Photos.save("))
        assertTrue(form.contains("photoSource = src"))
        assertTrue(form.indexOf("Rule()") > form.indexOf("party_note_help"))
        assertTrue(form.indexOf("keepFace(") > form.indexOf("Rule()"))
    }

    @Test
    fun `letters are not a phone number`() {
        for (ok in listOf("", "  ", "0300 1234567", "+92-300-1234567", "0300 1234567, 0300 7654321", "\u0660\u0663\u0660\u0660\u0661\u0662\u0663")) assertTrue(ok, looksLikePhone(ok))
        for (no in listOf("Kamran", "0300 abc", "12", "--")) assertFalse(no, looksLikePhone(no))
    }
}
