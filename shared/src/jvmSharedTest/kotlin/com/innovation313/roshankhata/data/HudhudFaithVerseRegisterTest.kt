package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * BC-1595 (22 Dec 2026): every verse Hudhud shows has a row in docs/hudhud-faith-sources.tsv, letter for letter, with where it came from and who
 * compared it. A letter changed in the code, or a verse added with no row, fails here. "PENDING" is honest: no scholar has compared
 * them yet; once one has, both his fields are filled together.
 */
class HudhudFaithVerseRegisterTest {

    private class Row(val ref: String, val source: String, val reviewer: String, val on: String, val text: String)

    private val file = listOf("../docs/hudhud-faith-sources.tsv", "docs/hudhud-faith-sources.tsv").map(::File).first { it.isFile }
    private val rows = file.readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { l ->
        val f = l.split('\t')
        assertEquals("six fields: $l", 6, f.size)
        Row(f[1], f[2], f[3], f[4], f[5])
    }

    private val shown: List<HudhudFaith.Verse> = (HudhudFaith.Topic.values().flatMap { HudhudFaith.versesOf(it) } + HudhudStory.VERSES).distinctBy { it.arabic }

    @Test fun `every verse shown is in the register, letter for letter, and none is left over`() {
        for (v in shown) {
            val ref = v.ref.ifEmpty { "-" }
            assertEquals("$ref is not in the register as the code has it", 1, rows.count { it.ref == ref && it.text == v.lines.joinToString(" | ") })
        }
        assertEquals("a row with no verse", shown.size, rows.size)
    }

    @Test fun `each row names its source, and a review is a name with a day or is pending`() {
        for (r in rows) {
            assertTrue(r.ref, r.source.length > 10)
            assertEquals("${r.ref}: a reviewer and his day are filled together", r.reviewer == "PENDING", r.on == "PENDING")
            if (r.on != "PENDING") assertTrue(r.on, Regex("20\\d\\d-\\d\\d-\\d\\d").matches(r.on))
        }
    }
}
