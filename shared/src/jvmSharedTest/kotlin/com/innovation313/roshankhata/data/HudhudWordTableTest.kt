package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * One spelling a word in Hudhud's Roman Urdu (22 Dec 2026, BC-2104): a shopkeeper who reads "baqaya" in one answer and "baqiya" in the
 * next takes them for two things. Every hudhud_ string of values-b+ur+Latn is held to the table; it only READS the strings. The words he
 * HEARS in any spelling are the readers' own lists, never this one. A new spelling is changed in the string, not added here.
 */
class HudhudWordTableTest {

    /** The one spelling, and the spellings that may not stand beside it. */
    private val table = mapOf(
        "baqaya" to "baqiya baqia bakaya baqayah",
        "munafa" to "munafah munaafa munaafah nafa",
        "lagat" to "laagat",
        "galla" to "gala gallah",
        "wusooli" to "wasooli wusuli vasooli wasuli wusoolee",
        "dukaan" to "dukan dokaan dokan dukkan",
        "andaza" to "andazah andaaza andaja",
        "yaad dehani" to "dihani dahani dihaani",
        "zyada" to "ziyada zyadah ziada jyada",
        "pehle" to "pehlay pahle pehley",
        "nahi" to "nahin nahee nhi nai",
        "hisaab" to "hisab hissab hesab",
        "udhaar" to "udhar udhaarr udaar",
        "raqam" to "rakam raqm",
        "gahak" to "gahaak grahak gahek",
        "kitab" to "kitaab",
        "naqd" to "naqad nakad naqdh",
        "miqdaar" to "miqdar mikdar",
        "tankhwah" to "tankhwa tankhuwah tankha",
        "farq" to "fark faraq",
        "qeemat" to "qimat keemat qeemt",
        "ginti" to "gintee",
        "mahina" to "maheena mahinah",
        "likhein" to "likhen",
        "dikhayein" to "dikhaen dikhaein dikhayen",
        "karein" to "karen",
        "batayein" to "bataen bataein batayen",
        "chahiye" to "chahie chahiay chaiye",
        "bikri" to "bikree",
        "khareed" to "kharid",
        "qist" to "kist qisst",
        "tareekh" to "tarikh tareeq",
        "adaigi" to "adaaigi adaygi",
        "jawab" to "jawaab",
        "sawal" to "sawaal",
        "aap" to "ap aapp",
        "entry" to "entri",
        "mein" to "mei mien",
        "meherbani" to "mehrbani meharbani",
        "dobara" to "dubara doobara",
        "maloom" to "malum"
    )

    private val strings: Map<String, String> by lazy {
        val f = listOf("../app/src/main/res", "app/src/main/res").map { File(it, "values-b+ur+Latn/strings.xml") }.first { it.exists() }
        Regex("<string name=\"(hudhud_[^\"]+)\"[^>]*>(.*?)</string>", RegexOption.DOT_MATCHES_ALL).findAll(f.readText()).associate { it.groupValues[1] to it.groupValues[2] }
    }

    private fun says(text: String, word: String) = Regex("(?<![\\p{L}-])" + Regex.escape(word) + "(?![\\p{L}-])", RegexOption.IGNORE_CASE).containsMatchIn(text)

    private fun faults(all: Map<String, String>): List<String> = all.flatMap { (key, text) ->
        table.flatMap { (one, others) -> others.split(' ').filter { says(text, it) }.map { "$key: \"$it\", the app writes \"$one\"" } }
    }

    @Test fun `every reply string has one spelling a word`() {
        assertTrue("the strings were read", strings.size > 1000)
        assertEquals(faults(strings).joinToString("\n"), 0, faults(strings).size)
    }

    @Test fun `each word of the table is in use, so the table is not a wish`() {
        assertEquals(emptyList<String>(), table.keys.filter { w -> strings.values.none { says(it, w) } })
    }

    @Test fun `a planted spelling is caught, and a longer word that holds one is not`() {
        assertEquals(1, faults(mapOf("hudhud_x" to "Kamran ka Baqiya 500 hai")).size)
        assertEquals(0, faults(mapOf("hudhud_x" to "Kamran ka baqaya aur apna hisaab")).size)
    }

    @Test fun `an answer never says tum - only a quoted verse or story may`() {
        val said = strings.filter { (k, v) -> !k.startsWith("hudhud_faith_") && !k.startsWith("hudhud_story_") && listOf("tum", "tu", "tera", "teri", "tumhara", "tumhari", "tujhe", "tumhein").any { says(v, it) } }.keys
        assertEquals(emptySet<String>(), said)
    }
}
