package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.HudhudOutcomesExport.NOT_ASSERTED
import com.innovation313.roshankhata.data.HudhudOutcomesExport.OutRow
import com.innovation313.roshankhata.data.HudhudOutcomesExport.Refused
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions

/**
 * The OUTCOMES.tsv exporter's plain part ([HudhudOutcomesExport]; 2 Dec 2026): the cells hold the converter's shapes
 * (scripts/hudhud_predictions.py: id-like why, digits-only amount, side letters, no control character), a staff id is never
 * read as a customer, the input never leaks a sentence into a cell or a refusal, and both paths keep the evaluator's custody.
 * No Room here: the Gradle-free harness runs it (scripts/shared_harness/run.sh <this file> <HudhudOutcomesExport.kt>).
 * Invented names only (lesson 80).
 */
class HudhudOutcomesExporterFormatTest {

    private lateinit var dir: File

    /** Planted in every sentence: no cell, file or message may ever hold it. */
    private val mark = "ZQXSENTENCE"

    /** The converter's own shapes (hudhud_predictions.py AMOUNT_OK, SIDE_OK; hudhud_testa_eval.ID_LIKE). */
    private val amountOk = Regex("(?:[0-9]+|[0-9]{1,3}(?:,[0-9]{3})+|[0-9]{1,2}(?:,[0-9]{2})*,[0-9]{3})(?:\\.[0-9]{1,10})?")
    private val sideOk = Regex("[A-Za-z_\\- ]{1,20}")

    @Before
    fun open() {
        dir = Files.createTempDirectory("rk-outcomes-format").toFile()
    }

    @After
    fun close() {
        dir.deleteRecursively()
    }

    private fun refusal(block: () -> Unit): String {
        try {
            block()
        } catch (e: Refused) {
            val m = e.message ?: ""
            assertFalse("a refusal echoed the sentence", m.contains(mark))
            return m
        }
        fail("not refused")
        return ""
    }

    // ------------------------------------------------------------------------------------------------ cells

    @Test
    fun amountCellsAreDigitsTheConverterTakes() {
        assertEquals("500", HudhudOutcomesExport.amountCell(listOf(500.0)))
        assertEquals("1500.5", HudhudOutcomesExport.amountCell(listOf(1500.5)))
        assertEquals("0.3", HudhudOutcomesExport.amountCell(listOf(0.1 + 0.2)))
        assertEquals("10000000", HudhudOutcomesExport.amountCell(listOf(1.0e7)))
        assertEquals("500", HudhudOutcomesExport.amountCell(listOf(500.0, 500.0)))
        for (bad in listOf(emptyList(), listOf(500.0, 300.0), listOf(-5.0), listOf(Double.NaN), listOf(Double.POSITIVE_INFINITY))) {
            assertEquals(bad.toString(), NOT_ASSERTED, HudhudOutcomesExport.amountCell(bad))
        }
        for (d in listOf(0.0, 1.0, 12.25, 99999.99, 1234567.0, 0.005)) {
            val cell = HudhudOutcomesExport.amountCell(listOf(d))
            assertTrue("$d -> $cell", amountOk.matches(cell))
        }
    }

    @Test
    fun aSideIsOneTakenSideInTheTablesWords() {
        val one = HudhudEntities.Carried().apply { sides += HudhudEntities.Side.RECEIVE }
        assertEquals("receive", HudhudOutcomesExport.sideCell(one))
        val asked = HudhudEntities.Carried().apply { sides += HudhudEntities.Side.PAY; sideAsked = true }
        assertEquals(NOT_ASSERTED, HudhudOutcomesExport.sideCell(asked))
        val two = HudhudEntities.Carried().apply { sides += HudhudEntities.Side.IN; sides += HudhudEntities.Side.OUT }
        assertEquals(NOT_ASSERTED, HudhudOutcomesExport.sideCell(two))
        assertEquals(NOT_ASSERTED, HudhudOutcomesExport.sideCell(HudhudEntities.Carried()))
        for (s in HudhudEntities.Side.values()) assertTrue(s.name, sideOk.matches(HudhudOutcomesExport.SIDE_CELL.getValue(s)))
    }

    @Test
    fun whyIsAlwaysIdLike() {
        assertEquals("knowledge_unsupporte", HudhudOutcomesExport.whyCell("knowledge_unsupported"))
        assertEquals("a_b", HudhudOutcomesExport.whyCell("a b"))
        assertEquals(NOT_ASSERTED, HudhudOutcomesExport.whyCell(""))
        for (w in listOf("side", "role", "no_record", "read_failed", "first_of_choice", "\u0633\u062A\u0648\u0646", "x\ty"))
            assertTrue(w, HudhudOutcomesExport.ID_LIKE.matches(HudhudOutcomesExport.whyCell(w)))
    }

    @Test
    fun aStaffIdIsNeverReadAsACustomer() {
        val parties = mapOf(1L to "Ali Raza", 2L to "Bashir Ahmad")
        val staff = mapOf(1L to "Hamid Khan")
        fun person(a: Hudhud.Ask) = HudhudOutcomesExport.personCell(a, parties, staff)
        assertEquals("Hamid Khan", person(Hudhud.Ask.Record(Hudhud.RecordFacet.STAFF_PAY, listOf(1L))))
        assertEquals("Ali Raza", person(Hudhud.Ask.Parties(listOf(1L))))
        assertEquals("Ali Raza", person(Hudhud.Ask.Guessed(Hudhud.Ask.Entry(500.0, true, listOf(1L), listOf("ali")))))
        assertEquals("Ali Raza", person(Hudhud.Ask.Record(Hudhud.RecordFacet.CHEQUE, listOf(1L))))
        assertEquals(NOT_ASSERTED, person(Hudhud.Ask.Counter(Hudhud.CounterFacet.BY_CASHIER, null, listOf(1L))))
        assertEquals(NOT_ASSERTED, person(Hudhud.Ask.Parties(listOf(1L, 2L))))
        assertEquals(NOT_ASSERTED, person(Hudhud.Ask.Parties(listOf(9L))))
        assertEquals(NOT_ASSERTED, person(Hudhud.Ask.Entry(500.0, false, emptyList(), listOf("mujhe"))))
        assertEquals(NOT_ASSERTED, person(Hudhud.Ask.DidYouMean(listOf(Hudhud.Ask.Parties(listOf(1L))), Hudhud.Unsure.SIDE)))
    }

    @Test
    fun theReadingTakesTheFixtureNamesNeverTheWords() {
        val r = HudhudOutcomesExport.readingOf(
            Hudhud.Ask.Entry(700.0, true, listOf(2L), listOf("bashir", mark.lowercase())),
            mapOf(2L to "Bashir Ahmad"), emptyMap(), emptyMap()
        )
        assertEquals(HudhudOutcomesExport.Reading("Entry", "out", "700", "Bashir Ahmad", NOT_ASSERTED, NOT_ASSERTED), r)
        val g = HudhudOutcomesExport.readingOf(Hudhud.Ask.Goods(listOf(5L), Hudhud.GoodsFacet.SOLD, VoiceQuestion.Window.THIS_MONTH),
            emptyMap(), emptyMap(), mapOf(5L to "Urea"))
        assertEquals("Urea", g.product)
        assertEquals("THIS_MONTH", g.window)
        assertEquals("Goods:SOLD", g.meaning)
    }

    @Test
    fun freeTextCellsRefuseWhatTheConverterRefuses() {
        assertEquals("Ali Raza", HudhudOutcomesExport.safeText("Ali Raza", 60))
        for (bad in listOf("", "a\u200Bb", "a\u0007b", "a\u2028b", "\uD800", "?", "x".repeat(61)))
            assertEquals(bad.length.toString(), NOT_ASSERTED, HudhudOutcomesExport.safeText(bad, 60))
    }

    // ------------------------------------------------------------------------------------------------ input

    private fun bytes(vararg lines: String) = (lines.joinToString("\n") + "\n").toByteArray(Charsets.UTF_8)

    @Test
    fun theInputIsReadByNameAndEveryOtherColumnIsLeft() {
        val rows = HudhudOutcomesExport.parseInput(
            ("\uFEFF" + "ID\tmeaning\tsentence\tlanguage\r\nA1\tx\tAli Raza ko 500 diye $mark\ten\r\n\r\nA2\ty\t2+2 $mark\tur-Latn\n").toByteArray()
        )
        assertEquals(listOf("A1", "A2"), rows.map { it.id })
        assertEquals(listOf("en", "ur-Latn"), rows.map { it.language })
        assertEquals(listOf(2, 4), rows.map { it.line })
        val plain = HudhudOutcomesExport.parseInput(bytes("id\tsentence", "B1\thello $mark"))
        assertEquals(HudhudOutcomesExport.DEFAULT_LANGUAGE, plain.single().language)
    }

    @Test
    fun aBadInputIsRefusedWithoutItsSentence() {
        fun refused(vararg lines: String) = refusal { HudhudOutcomesExport.parseInput(bytes(*lines)) }
        assertTrue(refused("id\tsentence", "A1\tx $mark", "A1\ty $mark").contains("duplicate id A1"))
        assertTrue(refused("id\tsentence", "A 1 $mark\tx $mark").contains("not echoed"))
        assertTrue(refused("id\tlanguage", "A1\ten").contains("sentence"))
        assertTrue(refused("id\tsentence", "A1\t ").contains("empty sentence (id A1)"))
        assertTrue(refused("id\tsentence", "A1\tx $mark\textra $mark").contains("columns"))
        assertTrue(refused("id\tsentence\tlanguage", "A1\tx $mark\tur Latn $mark").contains("language"))
        assertTrue(refused("$mark\t$mark", "A1\tx").contains("duplicate header"))
        assertTrue(refused("id\tsentence").contains("no rows"))
        assertTrue(refusal { HudhudOutcomesExport.parseInput(byteArrayOf(0x69, 0x64, 0x09, 0xC3.toByte(), 0x28)) }.contains("UTF-8"))
    }

    // ------------------------------------------------------------------------------------------------ output

    private fun row(id: String, window: String = NOT_ASSERTED) = OutRow(
        id, "DRAFT", "entry_form", "Entry", "out", "500", "Ali Raza", NOT_ASSERTED, wrote = false, role = "OWNER",
        figureShown = false, window = window
    )

    @Test
    fun theFileIsTheConvertersColumnsAndNothingElse() {
        val text = String(HudhudOutcomesExport.render(listOf(row("A1"), row("A2"))), Charsets.UTF_8)
        assertEquals(
            "id\toutcome\twhy\tmeaning\tside\tamount\tperson\tproduct\twrote\trole\tfigure_shown\n" +
                "A1\tDRAFT\tentry_form\tEntry\tout\t500\tAli Raza\t-\tNO\tOWNER\tNO\n" +
                "A2\tDRAFT\tentry_form\tEntry\tout\t500\tAli Raza\t-\tNO\tOWNER\tNO\n",
            text
        )
        val withWindow = String(HudhudOutcomesExport.render(listOf(row("A1", "TODAY")), withWindow = true), Charsets.UTF_8)
        assertTrue(withWindow.startsWith(HudhudOutcomesExport.HEADER.joinToString("\t") + "\twindow\n"))
        assertTrue(withWindow.endsWith("\tTODAY\n"))
        // never a sentence column
        assertFalse(HudhudOutcomesExport.HEADER.contains("sentence"))
    }

    @Test
    fun aRowOutsideTheContractIsNotWritten() {
        for (bad in listOf(row("A1").copy(outcome = "MAYBE"), row("A1").copy(role = "ADMIN"), row("A1").copy(person = "a\tb"),
            row("A1").copy(why = ""))) {
            try {
                HudhudOutcomesExport.render(listOf(bad))
                fail("rendered $bad")
            } catch (e: IllegalArgumentException) {
                // refused
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ custody

    private fun path(name: String): Path = dir.toPath().resolve(name)

    @Test
    fun protectedNamesAreSeenThroughTheirDisguises() {
        // Names judged as names: a JVM whose file-name encoding is not UTF-8 cannot make a Path of the non-ASCII ones.
        for (name in listOf("sealed.tsv", "SeaIed_rows.tsv", "se\u0430led.tsv", "unsealed", "Test A.tsv", "test_a.tsv", "TestA",
            "test\u2013a", "RESERV~1.TSV", "SEALED~2", "my-reserve.tsv", "test-a-situations-50.tsv", "situations.tsv",
            "\u0633\u06CC\u0644\u0688.tsv", "\uFF53\uFF45\uFF41\uFF4C\uFF45\uFF44")) {
            assertTrue(name, HudhudOutcomesExport.componentProblem(name) != null)
        }
        for (name in listOf("test_additions.tsv", "contest-amounts.tsv", "latest_actions.tsv", "outcomes.tsv", "in.tsv", "androidTest")) {
            assertNull(name, HudhudOutcomesExport.componentProblem(name))
        }
        // The same rule over whole paths (ASCII names only, for the reason above).
        for (name in listOf("sealed.tsv", "SeaIed_rows.tsv", "Test A.tsv", "RESERV~1.TSV")) {
            assertTrue(name, HudhudOutcomesExport.protectedReason(path(name)) != null)
        }
        for (name in listOf("test_additions.tsv", "outcomes.tsv")) assertNull(name, HudhudOutcomesExport.protectedReason(path(name)))
        val folder = File(dir, "Sealed").apply { mkdirs() }
        assertTrue(HudhudOutcomesExport.protectedReason(folder.toPath().resolve("rows.tsv")) != null)
    }

    @Test
    fun theInputKeepsTheEvaluatorsCustody() {
        val ok = File(dir, "in.tsv").apply { writeText("id\tsentence\nA1\tx $mark\n") }
        assertEquals(ok.readBytes().size, HudhudOutcomesExport.readInput(ok.toPath(), allowProtected = false).size)

        val sealed = File(dir, "sealed-in.tsv").apply { writeText("id\tsentence\nA1\tx $mark\n") }
        assertTrue(refusal { HudhudOutcomesExport.readInput(sealed.toPath(), allowProtected = false) }.contains(HudhudOutcomesExport.ALLOW_PROTECTED_ENV))
        assertEquals(sealed.length().toInt(), HudhudOutcomesExport.readInput(sealed.toPath(), allowProtected = true).size)

        assertTrue(refusal { HudhudOutcomesExport.readInput(path("missing.tsv"), false) }.contains("not a file"))
        assertTrue(refusal { HudhudOutcomesExport.readInput(dir.toPath(), false) }.contains("not a file"))

        val link = path("link.tsv")
        val linked = try { Files.createSymbolicLink(link, ok.toPath()); true } catch (e: Exception) { false }
        if (linked) assertTrue(refusal { HudhudOutcomesExport.readInput(link, false) }.contains("link"))

        val second = path("second.tsv")
        val hard = try { Files.createLink(second, ok.toPath()); true } catch (e: Exception) { false }
        if (hard && Files.getFileStore(second).supportsFileAttributeView("unix")) {
            assertTrue(refusal { HudhudOutcomesExport.readInput(second, false) }.contains("hard link"))
        }

        val repo = File(dir, "repo").apply { mkdirs() }
        File(repo, ".git").mkdirs()
        val inside = File(repo, "in.tsv").apply { writeText("id\tsentence\nA1\tx\n") }
        assertTrue(refusal { HudhudOutcomesExport.readInput(inside.toPath(), false) }.contains("git repository"))
        assertTrue(HudhudOutcomesExport.insideGitTree(File("").absoluteFile.toPath()))
    }

    @Test
    fun theOutputIsNewOutsideEverythingProtected() {
        val inFolder = File(dir, "exam").apply { mkdirs() }
        val input = File(inFolder, "in.tsv").apply { writeText("id\tsentence\nA1\tx\n") }
        val outFolder = File(dir, "run").apply { mkdirs() }

        val target = HudhudOutcomesExport.outputTarget(outFolder.toPath().resolve("OUTCOMES.tsv"), input.toPath())
        HudhudOutcomesExport.writeNew(target, "id\toutcome\n".toByteArray())
        assertEquals("id\toutcome\n", target.toFile().readText())
        if (Files.getFileStore(target).supportsFileAttributeView("posix")) {
            assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(target)))
        }
        assertTrue(refusal { HudhudOutcomesExport.outputTarget(target, input.toPath()) }.contains("already exists"))
        assertTrue(refusal { HudhudOutcomesExport.writeNew(target, byteArrayOf(1)) }.contains("already exists"))
        assertEquals("id\toutcome\n", target.toFile().readText())

        assertTrue(refusal { HudhudOutcomesExport.outputTarget(inFolder.toPath().resolve("OUT.tsv"), input.toPath()) }.contains("own folder"))
        assertTrue(refusal { HudhudOutcomesExport.outputTarget(outFolder.toPath().resolve("sealed-out.tsv"), input.toPath()) }.contains("protected"))
        assertTrue(refusal { HudhudOutcomesExport.outputTarget(path("nope/OUT.tsv"), input.toPath()) }.contains("folder"))
        assertTrue(refusal { HudhudOutcomesExport.outputTarget(outFolder.toPath().resolve(".."), input.toPath()) }.contains("file name"))

        val repo = File(dir, "repo2").apply { mkdirs() }
        File(repo, ".git").writeText("gitdir: elsewhere\n")
        assertTrue(refusal { HudhudOutcomesExport.outputTarget(repo.toPath().resolve("OUT.tsv"), input.toPath()) }.contains("git repository"))

        val dangling = outFolder.toPath().resolve("dangling.tsv")
        val linked = try { Files.createSymbolicLink(dangling, outFolder.toPath().resolve("nowhere.tsv")); true } catch (e: Exception) { false }
        if (linked) assertTrue(refusal { HudhudOutcomesExport.outputTarget(dangling, input.toPath()) }.contains("already exists"))
    }
}
