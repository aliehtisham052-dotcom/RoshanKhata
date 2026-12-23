package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * D54 (the owner, 3 Dec 2026), held in the SOURCE of both platforms: a deleted account and its entries never leave the
 * Recycle Bin by themselves, and Delete forever / Empty bin ask a second question naming the account(s), balance and
 * entries before one goes. The behaviour itself is RecycleBinRuleTest (plain logic) and RecycleBinKeepAccountsTest (a
 * real book, desktopTest); this keeps any automatic path from calling the account purge again and the second question
 * from being skipped. Plain JUnit, no Android.
 */
class RecycleBinKeepAccountsSourceTest {
    private val repo: File = listOf(File("."), File("..")).map { it.absoluteFile }.first { File(it, "desktop/src/main").isDirectory }
    private fun read(path: String) = File(repo, path).readText()

    private val activity = "app/src/main/java/com/innovation313/roshankhata/RecycleBinActivity.kt"
    private val desktopMain = "desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/Main.kt"
    private val sweep = "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/RecycleBinSweep.kt"

    private fun body(source: String, name: String): String {
        val start = Regex("""(private |internal |)(suspend )?fun (\S+\.)?$name\(""").find(source)?.range?.first ?: -1
        assertTrue("no function $name", start >= 0)
        val open = source.indexOf('{', source.indexOf(')', start))
        var depth = 0
        for (i in open until source.length) {
            when (source[i]) {
                '{' -> depth++
                '}' -> { depth--; if (depth == 0) return source.substring(start, i + 1) }
            }
        }
        error("unclosed $name")
    }

    /** Code lines only: comments name the old calls on purpose. */
    private fun code(text: String) = text.lines().filterNot { it.trimStart().startsWith("//") || it.trimStart().startsWith("*") || it.trimStart().startsWith("/*") }
        .joinToString("\n")

    @Test
    fun `no main source calls the 30-day account purge`() {
        val roots = listOf("app/src/main", "desktop/src/main", "shared/src/jvmSharedMain", "shared/src/androidMain", "shared/src/desktopMain")
        val call = Regex("""(?<!fun )\bpurgeOldParties\(""")
        val offenders = roots.map { File(repo, it) }.filter { it.isDirectory }.flatMap { root ->
            root.walkTopDown().filter { it.isFile && it.extension == "kt" }.filter { call.containsMatchIn(code(it.readText())) }.toList()
        }
        assertEquals("purgeOldParties is called by: $offenders", emptyList<File>(), offenders)
    }

    @Test
    fun `the shared sweep takes single entries and the other kinds only`() {
        val s = code(body(read(sweep), "binSweep"))
        assertTrue(s.contains("purgeOldEntries(cutoff)"))
        assertTrue(s.contains("purgeBinKinds(cutoff, false)"))
        for (never in listOf("purgeOldParties(", "purgeAllParties(", "purgeParty(", "emptyBin(", "purgeAllEntries(", "purgeBinKinds(cutoff, true)")) {
            assertFalse("binSweep must not call $never", s.contains(never))
        }
    }

    @Test
    fun `the phone sweeps through binSweep, off the main thread, photos with it`() {
        val s = code(body(read(activity), "purgeExpired"))
        assertTrue(s.contains("AppScope.launch"))
        assertTrue(s.contains("BillPhoto.purgingOrphans(applicationContext, dao)"))
        assertTrue(s.contains("dao.binSweep(cutoff, kindsDue)"))
        assertTrue(s.contains("RecycleBinRule.cutoff(now)"))
    }

    @Test
    fun `the computer sweeps through binSweep on IO, photos with it`() {
        val src = code(read(desktopMain))
        val at = src.indexOf("dao.binSweep(cutoff, kindsDue)")
        assertTrue("Main.kt runs binSweep", at >= 0)
        val before = src.substring(0, at)
        assertTrue("on the IO dispatcher", before.lastIndexOf("withContext(Dispatchers.IO)") > before.lastIndexOf("LaunchedEffect(Unit)"))
        assertTrue(src.substring(before.lastIndexOf("runCatching"), at).contains("Photos.purgingOrphans("))
    }

    @Test
    fun `the phone asks twice before an account goes forever`() {
        val src = read(activity)
        val first = code(body(src, "confirmDeleteForever"))
        assertFalse("the first question never deletes by itself", first.contains("purgeFromBin("))
        assertTrue(first.contains("if (item is BinItem.DeletedParty) confirmAccountForeverAgain(item) else deleteForever(item)"))
        val second = code(body(src, "confirmAccountForeverAgain"))
        for (must in listOf("R.string.bin_account_forever_title", "R.string.bin_account_forever_second", "item.name",
                "dao.binnedPartyBalance(item.id)", "dao.binnedPartyEntryCount(item.id)", "withContext(Dispatchers.IO)",
                "setNegativeButton(R.string.cancel", "deleteForever(item)")) {
            assertTrue("second question lacks $must", second.contains(must))
        }
        assertTrue(code(body(src, "deleteForever")).contains("dao.purgeFromBin(tableOf(item), item.id)"))
        val figures = code(body(src, "accountFigures"))
        assertTrue(figures.contains("R.string.bin_account_settled") && figures.contains("R.plurals.bin_party_entries"))
    }

    @Test
    fun `the phone's Empty bin names every account before it empties`() {
        val src = read(activity)
        val first = code(body(src, "confirmEmptyBin"))
        assertFalse(first.contains("dao.emptyBin()"))
        assertTrue(first.contains("confirmEmptyBinAccounts()"))
        val second = code(body(src, "confirmEmptyBinAccounts"))
        for (must in listOf("observeDeletedParties().first()", "R.string.empty_bin_accounts_second", "accountFigures(",
                "withContext(Dispatchers.IO)", "R.string.bin_read_failed", "if (accounts.isEmpty()) { emptyBin(); return@launch }")) {
            assertTrue("Empty bin's second question lacks $must", second.contains(must))
        }
        assertTrue(code(body(src, "emptyBin")).contains("dao.emptyBin()"))
    }

    @Test
    fun `the computer asks twice before an account goes forever, and before Empty bin takes accounts`() {
        val src = code(read(desktopMain))
        assertTrue(src.contains("purgeSecond = words.text(W.bin_account_forever_second, Format.isolate(p.name), binAccountFigures(words, bal ?: 0.0, count ?: 0))"))
        assertTrue(src.contains("words.text(W.empty_bin_accounts_second)"))
        assertTrue(src.contains("if (second != null) purgeAgain = Pair(second, go) else runPurge(go)"))
        assertTrue(src.contains("word(W.bin_account_forever_title), text, word(W.delete_forever)"))
        assertTrue(src.contains("onConfirm = { purgeAgain = null; runPurge(go) }"))
        // The account's purge is only ever reached through runPurge, behind the questions.
        val purgeCall = Regex("""purgeFromBin\(com\.innovation313\.roshankhata\.data\.BinTable\.PARTIES""")
        assertEquals(1, purgeCall.findAll(src).count())
        assertTrue(code(body(read(desktopMain), "binAccountFigures")).contains("WP.bin_party_entries"))
    }

    @Test
    fun `both bins say accounts stay, in every language`() {
        assertTrue(read("app/src/main/res/layout/activity_recycle_bin.xml").contains("@string/bin_retention_note_keep"))
        assertTrue(read("shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/screens/RecycleBinScreen.kt")
            .contains("word(W.bin_retention_note_keep)"))
        val keys = listOf("bin_retention_note_keep", "bin_account_forever_title", "bin_account_forever_second",
            "bin_account_settled", "empty_bin_accounts_second", "bin_read_failed")
        val files = File(repo, "app/src/main/res").listFiles { f -> f.isDirectory && f.name.startsWith("values") }!!
            .map { File(it, "strings.xml") }.filter { it.isFile }
        assertEquals(9, files.size)
        for (f in files) {
            val text = f.readText()
            for (k in keys) assertTrue("${f.parentFile.name} lacks $k", text.contains("name=\"$k\""))
        }
    }
}
