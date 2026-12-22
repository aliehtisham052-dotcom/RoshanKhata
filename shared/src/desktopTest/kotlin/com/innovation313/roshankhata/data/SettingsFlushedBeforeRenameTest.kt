package com.innovation313.roshankhata.data

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** D-12, W4-13 (22 Dec 2026): a settings file blanked by a power cut comes back from the .bak kept beside it. */
class SettingsFlushedBeforeRenameTest {
    private lateinit var dir: File
    private lateinit var file: File
    private val bak get() = File(file.path + ".bak")

    @Before fun open() {
        dir = Files.createTempDirectory("rk-settings").toFile()
        file = File(dir, "shop.properties")
    }
    @After fun close() { dir.deleteRecursively() }

    private fun twoSaves() {
        FileShopSettings(file).setBusinessName("Hina Store")
        FileShopSettings(file).setBankName("Test Bank")
    }

    @Test fun `an empty, zeroed or unreadable file is read from its bak and put back`() {
        for (damage in listOf(ByteArray(0), ByteArray(200), "business_name=\\u12".toByteArray())) {
            twoSaves()
            file.writeBytes(damage)
            assertEquals("Hina Store", FileShopSettings(file).businessName())
            assertTrue("the main file is mended", file.length() > 0 && file.readText().contains("Hina"))
        }
    }

    @Test fun `a damaged file never replaces the good bak`() {
        twoSaves()
        val good = bak.readText()
        file.writeBytes(ByteArray(0))
        val tmp = File(dir, "shop.properties.tmp").apply { writeText("a=1") }
        FileReplace.atomically(tmp, file)
        assertEquals(good, bak.readText())
        assertEquals("a=1", file.readText())
    }

    @Test fun `a file that was removed stays removed`() {
        twoSaves()
        file.delete()
        assertNull(FileShopSettings(file).businessName())
    }

    @Test fun `with neither to read the answer is false`() {
        file.writeBytes(ByteArray(0))
        assertFalse(FileReplace.readOrBak(file) { true })
    }

    @Test fun `a list of the shop's own words keeps no bak`() {
        val list = FileAliasStorage(file)
        list.write("one"); list.write("two"); list.write("")
        assertEquals("", list.read())
        assertFalse(bak.exists())
    }

    /** A power cut cannot be made here: that the bytes are forced before the name moves is held by reading the source. */
    @Test fun `the bytes are forced to the disk before the name moves`() {
        val root = generateSequence(File(".").absoluteFile) { it.parentFile }.first { File(it, "shared/src/desktopMain").isDirectory }
        val s = File(root, "shared/src/desktopMain/kotlin/com/innovation313/roshankhata/data/FileReplace.kt").readText()
        val fn = s.substring(s.indexOf("fun atomically("), s.indexOf("internal fun withoutBak("))
        assertTrue(fn.indexOf("force(tmp)") in 0 until fn.indexOf("move(tmp, target)"))
        assertTrue(s.contains("channel.force(true)"))
    }
}
