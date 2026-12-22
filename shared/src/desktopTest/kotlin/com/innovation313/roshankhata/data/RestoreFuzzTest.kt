package com.innovation313.roshankhata.data

import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.Random

/**
 * A damaged backup can never half-write a book (BC-2301 to BC-2303, 22 Dec 2026). Fixed seeds, invented rows, a bounded number
 * of files. For every damaged file: reading it never throws and either refuses it in plain words ([BackupCodec.ImportResult.Why])
 * with nothing to restore, or hands over a whole copy; a restore of that copy either writes every row the copy holds and none of
 * the old book's, or throws and leaves the old book exactly as it was. A LOCKED copy is refused after any change at all.
 *
 * A plain (unlocked) copy carries a check sum since 22 Dec 2026 (BC-2307, [BackupSum]): one digit changed inside an amount
 * is refused too. A copy of an older release has none, so the first test is run on that one: it is the harder file.
 */
class RestoreFuzzTest {

    private lateinit var dir: File
    private lateinit var plain: ByteArray
    /** [plain] as an older release wrote it: no check sum. */
    private lateinit var old: ByteArray
    private lateinit var locked: ByteArray
    private val password = "made-up words 123"

    @Before
    fun open() = runBlocking {
        Access.resetForTest()
        dir = Files.createTempDirectory("rk-fuzz").toFile()
        val db = DesktopDatabase.open(dir.resolve("source.db"))
        ReportsAgreeBook.seed(db.khataDao(), MONEY_DAY)
        plain = export(db, "plain.txt", null)
        old = withoutSum(plain)
        locked = export(db, "locked.rkb", password)
        db.close()
    }

    @After
    fun close() {
        BackupCodec.pagedFromBytes = BackupCodec.PAGED_RESTORE_BYTES
        Access.resetForTest()
        dir.deleteRecursively()
    }

    private suspend fun export(db: KhataDatabase, name: String, password: String?): ByteArray {
        val f = dir.resolve(name)
        BackupSeal.writer(f.outputStream(), password, BackupSeal.MIN_ITERATIONS).use { BackupCodec.exportTo(db.khataDao(), "Shop", JSONObject(), it) }
        return f.readBytes()
    }

    private fun withoutSum(bytes: ByteArray): ByteArray =
        JSONObject(String(bytes, Charsets.UTF_8)).apply { remove(BackupSum.FLAG); remove(BackupSum.KEY) }.toString(2).toByteArray()

    private fun read(bytes: ByteArray, paged: Boolean, label: String, passwords: List<String> = emptyList()): Pair<BackupCodec.ImportResult, BackupCodec.ParsedBackup?> {
        val f = dir.resolve("damaged.rkb").apply { writeBytes(bytes) }
        BackupCodec.pagedFromBytes = if (paged) 0L else Long.MAX_VALUE
        val out = try { BackupCodec.parseFile(f, passwords) } catch (t: Throwable) { throw AssertionError("$label: reading it threw ${t.javaClass.simpleName}", t) }
        if (out.first is BackupCodec.ImportResult.Failed) assertNull("$label: a refused copy hands nothing over", out.second)
        else assertTrue("$label: an accepted copy is handed over", out.second != null)
        return out
    }

    private suspend fun shape(db: KhataDatabase): Pair<String, Map<String, Long>> = LiveSync.fingerprint(db.syncSql()) to
        (SyncSchema.tables.map { it.name } + "audit_log").associateWith { t -> db.syncSql().read { rows("SELECT COUNT(*) FROM `$t`", types = "I").first()[0] as Long } }

    /** One way of hurting a file. */
    private fun hurt(whole: ByteArray, r: Random): Pair<String, ByteArray> {
        fun at() = r.nextInt(whole.size)
        return when (val kind = r.nextInt(9)) {
            0 -> { val n = at(); "cut at $n" to whole.copyOf(n) }
            1 -> { val n = at(); val b = r.nextInt(8); "bit $b of byte $n" to whole.copyOf().also { it[n] = (it[n].toInt() xor (1 shl b)).toByte() } }
            2 -> { val n = at(); val len = 1 + r.nextInt(4_096); "$len bytes gone at $n" to whole.copyOf(n) + whole.drop(minOf(whole.size, n + len)).toByteArray() }
            3 -> { val n = at(); val len = 1 + r.nextInt(4_096); val piece = whole.copyOfRange(n, minOf(whole.size, n + len)); val to = at(); "a piece twice, $n at $to" to whole.copyOf(to) + piece + whole.copyOfRange(to, whole.size) }
            4 -> { val n = at(); val noise = ByteArray(1 + r.nextInt(512)).also(r::nextBytes); "noise over $n" to whole.copyOf().also { for (i in noise.indices) if (n + i < it.size) it[n + i] = noise[i] } }
            5 -> { val n = at(); "zeros from $n" to whole.copyOf().also { java.util.Arrays.fill(it, n, it.size, 0) } }
            6 -> { val noise = ByteArray(r.nextInt(5_000)).also(r::nextBytes); "noise alone" to noise }
            7 -> { val noise = ByteArray(1 + r.nextInt(64)).also(r::nextBytes); "noise after the end" to whole + noise }
            else -> "$kind: eight bits" to whole.copyOf().also { b -> repeat(8) { val n = at(); b[n] = (b[n].toInt() xor (1 shl r.nextInt(8))).toByte() } }
        }
    }

    @Test
    fun `three hundred damaged plain copies of an older release - refused, or restored whole, or the old book stays`() = runBlocking {
        val db = DesktopDatabase.open(dir.resolve("target.db"))
        try {
            val dao = db.khataDao()
            dao.gave(dao.party("Bilal Shah"), 300.0)
            var refused = 0; var whole = 0; var rolledBack = 0
            for (seed in 1L..300L) {
                val r = Random(seed)
                val (how, bytes) = hurt(old, r)
                val label = "seed $seed, $how"
                val (_, copy) = read(bytes, paged = r.nextBoolean(), label = label)
                if (copy == null) { refused++; continue }
                val before = shape(db)
                try {
                    BackupCodec.restoreLedger(dao, copy)
                    whole++
                } catch (e: Exception) {
                    rolledBack++
                    assertEquals("$label: the old book is as it was", before, shape(db))
                    continue
                }
                // Whole: each table holds the copy's rows, all of them and nothing else.
                val after = shape(db).second
                val rows = copy.paged?.counts
                assertEquals("$label: parties", copy.parties.size.toLong(), after["parties"])
                assertEquals("$label: entries", (rows?.get("entries") ?: copy.entries.size).toLong(), after["transactions"])
                assertEquals("$label: cashbook", (rows?.get("cashbook") ?: copy.cash.size).toLong(), after["cashbook"])
                assertEquals("$label: tickets", (rows?.get("sales") ?: copy.sales.size).toLong(), after["sales"])
                assertEquals("$label: bills", copy.bills.size.toLong(), after["supplier_bills"])
                assertEquals("$label: cheques", copy.cheques.size.toLong(), after["cheques"])
            }
            // The mix is a real one: a change of the seeds or of the reader that made it empty would show here.
            assertTrue("refused $refused, whole $whole, rolled back $rolledBack", refused > 100 && whole > 5)
        } finally { db.close() }
    }

    @Test
    fun `three hundred damaged plain copies are all refused`() {
        for (seed in 1L..300L) {
            val r = Random(2_000 + seed)
            val (how, bytes) = hurt(plain, r)
            if (bytes.contentEquals(plain)) continue
            assertTrue("seed $seed, $how", read(bytes, paged = r.nextBoolean(), label = "seed $seed, $how").first is BackupCodec.ImportResult.Failed)
        }
    }

    @Test
    fun `sixty damaged locked copies are all refused`() {
        for (seed in 1L..60L) {
            val r = Random(1_000 + seed)
            val (how, bytes) = hurt(locked, r)
            if (bytes.contentEquals(locked)) continue
            val (result, _) = read(bytes, paged = seed % 2 == 0L, label = "locked, seed $seed, $how", passwords = listOf(password))
            assertTrue("locked, seed $seed, $how: $result", result is BackupCodec.ImportResult.Failed)
        }
    }

    /** A whole table gone from the file, its name damaged: the customers would come back and their khata not. */
    @Test
    fun `a copy that lost one of its tables is refused, never restored without it`() {
        val root = JSONObject(String(plain, Charsets.UTF_8))
        val tables = root.keySet().filter { root.get(it) is JSONArray }
        assertTrue("$tables", tables.size > 25)
        for (paged in listOf(false, true)) for (t in tables) {
            val hurt = JSONObject(String(plain, Charsets.UTF_8))
            hurt.put(t.dropLast(1) + "~", hurt.remove(t))
            val (result, _) = read(hurt.toString().toByteArray(), paged, "$t damaged")
            assertTrue("$t missing (paged $paged): $result", result is BackupCodec.ImportResult.Failed)
        }
        // A first-release file had these four and no more; it is still a file of ours.
        val old = JSONObject().put("format", "RoshanKhata").put("version", 1)
        for (t in listOf("parties", "entries", "cheques", "cashbook")) old.put(t, JSONArray())
        assertTrue(read(old.toString().toByteArray(), false, "version 1").first is BackupCodec.ImportResult.Ok)
    }

    @Test
    fun `another version, another type, a figure that is no figure - refused in plain words`() {
        fun with(change: JSONObject.() -> Unit) = JSONObject(String(old, Charsets.UTF_8)).apply(change).toString()
        fun why(text: String, paged: Boolean) = (read(text.toByteArray(), paged, text.take(60)).first as BackupCodec.ImportResult.Failed).why
        for (paged in listOf(false, true)) {
            for (v in listOf<Any>(BackupCodec.FORMAT_VERSION + 1, Int.MAX_VALUE)) assertEquals("version $v", BackupCodec.ImportResult.Why.TOO_NEW, why(with { put("version", v) }, paged))
            assertEquals(BackupCodec.ImportResult.Why.NOT_OURS, why(with { put("format", 7) }, paged))
            assertEquals(BackupCodec.ImportResult.Why.NOT_OURS, why("{}", paged))
            for (t in listOf("parties", "entries", "cashbook", "sales", "bills", "cheques", "products")) for (bad in listOf<Any>("text", 5, JSONObject(), JSONArray().put(5), JSONArray().put(JSONObject())))
                assertEquals("$t is $bad", BackupCodec.ImportResult.Why.UNREADABLE, why(with { put(t, bad) }, paged))
            val row = Regex("\"amount\":\\s*[0-9.]+")
            for (figure in listOf("1e999", "-1e999", "NaN", "Infinity", "\"Infinity\"", "\"many\"", "null", "{}", "[]")) {
                val text = row.replaceFirst(String(old, Charsets.UTF_8), "\"amount\": $figure")
                assertEquals("an amount of $figure", BackupCodec.ImportResult.Why.UNREADABLE, why(text, paged))
            }
        }
    }

    /** A file made to hurt: nested a hundred thousand deep it ran the reader out of stack, an Error no reader catches. */
    @Test
    fun `a file nested without end, a giant name and a giant number are refused`() {
        val deep = 100_000
        for (paged in listOf(false, true)) for ((name, text) in listOf(
            "nested lists" to "{\"format\":\"RoshanKhata\",\"version\":1,\"x\":" + "[".repeat(deep) + "]".repeat(deep) + "}",
            "nested objects" to "{\"format\":\"RoshanKhata\",\"version\":1,\"x\":" + "{\"a\":".repeat(deep) + "1" + "}".repeat(deep) + "}",
            "nested in a row" to "{\"parties\":[" + "{\"a\":".repeat(deep) + "1" + "}".repeat(deep) + "]}",
            "nested, never closed" to "[".repeat(deep),
            "a giant name" to "{\"" + "n".repeat(3_000_000) + "\":1}",
            "a giant number" to "{\"format\":\"RoshanKhata\",\"version\":" + "9".repeat(20_000) + "}"
        )) {
            val began = System.nanoTime()
            assertTrue(name, read(text.toByteArray(), paged, name).first is BackupCodec.ImportResult.Failed)
            assertTrue("$name took too long", System.nanoTime() - began < 10_000_000_000L)
        }
    }
}
