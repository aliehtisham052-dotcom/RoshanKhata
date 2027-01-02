package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The Open-source licences page names every font the app carries, as the font's own file says it (T-14, 23 Dec 2026). */
class OpenSourcePartsTest {

    /** Where it came from is not known, so the page says nothing of it until the owner decides (WP3 report, 23 Dec 2026). */
    private val unknown = setOf("google_sans_medium.ttf")

    @Test
    fun `every font is listed, and its file names the licence the page names`() {
        val named = mapOf(
            "manrope" to "Manrope", "sora" to "Sora", "playfair" to "Playfair Display", "ibm_plex_mono" to "IBM Plex Mono",
            "noto_nastaliq" to "Noto Nastaliq Urdu", "aref_ruqaa" to "Aref Ruqaa"
        )
        val files = File(StringsFiles.root, "app/src/main/res/font").listFiles { f -> f.extension == "ttf" }!!.filter { it.name !in unknown }
        assertTrue(files.isNotEmpty())
        for (f in files) {
            val name = named.entries.firstOrNull { f.name.startsWith(it.key) }?.value ?: throw AssertionError("${f.name} is on no list")
            val part = OpenSourceParts.fonts.single { it.name.startsWith("$name.") }
            assertEquals(OpenSourceParts.OFL, part.licence)
            // A font's names are UTF-16 (big end first) inside the file.
            val inside = String(f.readBytes(), Charsets.ISO_8859_1)
            fun says(t: String) = inside.contains(String(t.toByteArray(Charsets.UTF_16BE), Charsets.ISO_8859_1))
            assertTrue(f.name, says("SIL Open Font License, Version 1.1"))
            assertTrue("${f.name}: ${part.name}", says(part.name.substringAfter(". ").removeSuffix(".")))
        }
    }

    @Test
    fun `each app lists its own parts, and every licence that has a text is there in full`() {
        val phone = OpenSourceParts.of(computer = false).map { it.name }
        val pc = OpenSourceParts.of(computer = true).map { it.name }
        assertTrue("Filament" in phone && "Filament" !in pc)
        assertTrue("Apache PDFBox" in pc && "Apache PDFBox" !in phone)
        for (computer in listOf(true, false)) {
            val texts = OpenSourceParts.texts(computer).toMap()
            for (p in OpenSourceParts.of(computer) + OpenSourceParts.fonts)
                assertTrue(p.name, p.licence in texts || p.licence == "Public Domain")
            assertTrue(texts.getValue(OpenSourceParts.APACHE).any { it.startsWith("9. Accepting Warranty") })
            assertTrue(texts.getValue(OpenSourceParts.OFL).any { "THE FONT SOFTWARE IS PROVIDED" in it })
            assertTrue(texts.getValue(OpenSourceParts.MIT).any { "permission notice shall be included in all copies" in it })
            assertTrue(texts.getValue(OpenSourceParts.CC_BY_4).any { "PRESTO" in it && "MASSIVE" in it })
            assertFalse(texts.values.flatten().any { it.isBlank() || '\n' in it })
        }
    }
}
