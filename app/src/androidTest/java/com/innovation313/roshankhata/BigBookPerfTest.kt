package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.get

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import android.widget.EditText
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.innovation313.roshankhata.data.BigBook
import com.innovation313.roshankhata.data.KhataDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The app against a wholesaler's book: 10,000 customers, 300,000 lines
 * (P0 of the scaling work, 7 Oct 2026).
 *
 * Three stopwatches, each a thing the owner feels (the customer opened is
 * the seeded one with 5,000 lines, the hard case):
 *  - the Khata list opening until its first row is drawn;
 *  - one keystroke in its search box, measured ON the main thread, because
 *    that is the thread the keyboard waits for;
 *  - a customer's own screen opening until its first line is drawn.
 *
 * The budgets are an emulator's (CI's emulator is several times slower than
 * a phone), so a number inside them here is comfortably inside on a Rs 20,000
 * phone. Every measurement is logged under [TAG] whether or not it passes,
 * so a run that fails says by how much, not merely that it did.
 */
@RunWith(AndroidJUnit4::class)
class BigBookPerfTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Before
    fun seed() {
        context.getSharedPreferences("language", Context.MODE_PRIVATE)
            .edit().putBoolean("chosen", true).commit()
        val t = SystemClock.elapsedRealtime()
        runBlocking { BigBook.seed(context) }
        Log.i(TAG, "seeded ${BigBook.CUSTOMERS} customers x ${BigBook.ENTRIES_EACH} in ${SystemClock.elapsedRealtime() - t} ms")
    }

    @After
    fun clear() {
        runBlocking { BigBook.clear(context) }
    }

    private fun waitForRows(scenario: ActivityScenario<Activity>, id: Int, timeoutMs: Long): Long {
        val start = SystemClock.elapsedRealtime()
        while (SystemClock.elapsedRealtime() - start < timeoutMs) {
            var rows = 0
            scenario.onActivity { rows = it.findViewById<RecyclerView>(id).childCount }
            if (rows > 0) return SystemClock.elapsedRealtime() - start
            SystemClock.sleep(20)
        }
        return -1
    }

    @Test
    fun khataListOpensAndSearchesInsideBudget() {
        val t0 = SystemClock.elapsedRealtime()
        ActivityScenario.launch<Activity>(Intent(context, KhataActivity::class.java)).use { scenario ->
            val open = waitForRows(scenario, R.id.rvParties, 30_000)
            val total = SystemClock.elapsedRealtime() - t0
            Log.i(TAG, "Khata list: first row after $open ms (launch to row $total ms)")
            assertTrue("Khata list took $open ms to show a row (budget $OPEN_BUDGET_MS)", open in 0..OPEN_BUDGET_MS)

            // One keystroke, timed on the main thread: setText runs the
            // TextWatcher, and the TextWatcher runs render().
            var box: EditText? = null
            scenario.onActivity { box = it.findViewById(R.id.etSearchParties) }
            // Each query three times, the fastest counted (18 Oct): a single
            // garbage-collection pause on CI's emulator put one keystroke at
            // 46-81 ms on unchanged code while the others took 3-17 ms. Slow
            // code is slow all three times, so the budget still catches it.
            // "thalewala" is "Thallay Wala" typed as it is said (the seed's names hold no place of the owner's, 3 Nov 2026).
            val worst = listOf("b", "bi", "bil", "bila", "asg", "thalewala").maxOf { q ->
                val runs = (1..3).map {
                    var ms = 0L
                    InstrumentationRegistry.getInstrumentation().runOnMainSync {
                        box!!.setText("")
                        val t = SystemClock.elapsedRealtime()
                        box!!.setText(q)
                        ms = SystemClock.elapsedRealtime() - t
                    }
                    ms
                }
                Log.i(TAG, "search '$q': ${runs.joinToString("/")} ms on the main thread")
                runs.min()
            }
            // Every figure in the message: a failing run then reports the whole
            // picture through the CI annotation, not only the one line that broke.
            val report = "Khata list first row $open ms (budget $OPEN_BUDGET_MS); worst search keystroke $worst ms on the main thread (budget $KEY_BUDGET_MS)"
            Log.i(TAG, report)
            assertTrue(report, worst <= KEY_BUDGET_MS)
        }
    }

    @Test
    fun customerScreenOpensInsideBudget() {
        val id = runBlocking {
            KhataDatabase.get(context).khataDao().seededPartyId("%${BigBook.MARK}")
        }
        assertTrue("no seeded customer found", id > 0)
        val intent = Intent(context, PartyDetailActivity::class.java)
            .putExtra(PartyDetailActivity.EXTRA_PARTY_ID, id)
        ActivityScenario.launch<Activity>(intent).use { scenario ->
            val open = waitForRows(scenario, R.id.rvEntries, 30_000)
            val report = "customer screen (${BigBook.HEAVY_ENTRIES} lines): first line after $open ms (budget $DETAIL_BUDGET_MS)"
            Log.i(TAG, report)
            assertTrue(report, open in 0..DETAIL_BUDGET_MS)
        }
    }

    /**
     * Every heavy read the screens make, timed on the device by the list the computer's test runs too
     * (BigBookProbe, 3 Nov 2026, the speed work): Home, the bell, Follow-up, the Radar, the reports, stock,
     * the counter, and what is read again after a sale is saved. Logged line by line under [TAG].
     */
    @Test
    fun everyHeavyReadIsTimed() {
        val db = KhataDatabase.get(context)
        val timings = runBlocking {
            com.innovation313.roshankhata.data.BigBookProbe.run(db, com.innovation313.roshankhata.data.AndroidWords(context))
        }
        for (t in timings) Log.i(TAG, "probe: $t")
        assertTrue("the probe read nothing", timings.isNotEmpty())
    }

    /**
     * A sale saved while the customer's screen is open: how long until its line is on the screen — what the
     * owner waits for after every entry. The customer is an ordinary one (30 lines), in a book of 300,000.
     */
    @Test
    fun aSavedEntryReachesTheCustomerScreen() {
        val dao = KhataDatabase.get(context).khataDao()
        val id = runBlocking { dao.seededPartyId("%${BigBook.MARK}") } + 1
        val intent = Intent(context, PartyDetailActivity::class.java)
            .putExtra(PartyDetailActivity.EXTRA_PARTY_ID, id)
        ActivityScenario.launch<Activity>(intent).use { scenario ->
            assertTrue("the customer screen showed nothing", waitForRows(scenario, R.id.rvEntries, 30_000) >= 0)
            SystemClock.sleep(500)
            fun shown(): Int {
                var n = 0
                scenario.onActivity { n = it.findViewById<RecyclerView>(R.id.rvEntries).adapter?.itemCount ?: 0 }
                return n
            }
            val before = shown()
            val t = SystemClock.elapsedRealtime()
            runBlocking {
                dao.insertEntryWithItems(
                    com.innovation313.roshankhata.data.LedgerEntry(partyId = id, amount = 700.0, isGiven = true, entryNumber = ""),
                    emptyList()
                )
            }
            var ms = -1L
            while (SystemClock.elapsedRealtime() - t < 10_000) {
                if (shown() > before) { ms = SystemClock.elapsedRealtime() - t; break }
                SystemClock.sleep(10)
            }
            val report = "after a save: the new line on the customer's screen in $ms ms (budget $SAVED_BUDGET_MS)"
            Log.i(TAG, report)
            assertTrue(report, ms in 0..SAVED_BUDGET_MS)
        }
    }

    /**
     * A backup of the whole big book: the one job that has to hold every
     * line at once. Timed, and watched for the heap — an OutOfMemoryError
     * here is the finding, not a flaky test.
     */
    @Test
    fun backupOfTheWholeBookCompletes() {
        val dao = KhataDatabase.get(context).khataDao()
        val rt = Runtime.getRuntime()
        val before = rt.totalMemory() - rt.freeMemory()
        val t = SystemClock.elapsedRealtime()
        val file = runBlocking { com.innovation313.roshankhata.data.Backup.exportToCache(context, dao) }
        val ms = SystemClock.elapsedRealtime() - t
        val after = rt.totalMemory() - rt.freeMemory()
        val report = "backup of ${BigBook.CUSTOMERS} customers: ${file.length() / 1024 / 1024} MB file in $ms ms, heap ${before / 1048576} -> ${after / 1048576} MB of ${rt.maxMemory() / 1048576} (budget $BACKUP_BUDGET_MS)"
        file.delete()
        Log.i(TAG, report)
        assertTrue(report, ms <= BACKUP_BUDGET_MS)
    }

    /**
     * The same backup read back and restored — the other half of the job
     * that must hold every line (P7). The file is parsed as a stream and the
     * rows put back; before P7 this was JSONObject(text) and died first.
     */
    @Test
    fun restoreOfTheWholeBookCompletes() {
        val dao = KhataDatabase.get(context).khataDao()
        val file = runBlocking { com.innovation313.roshankhata.data.Backup.exportToCache(context, dao) }
        val rt = Runtime.getRuntime()
        val t = SystemClock.elapsedRealtime()
        val (result, data) = com.innovation313.roshankhata.data.Backup.parseFile(file)
        val parsedMs = SystemClock.elapsedRealtime() - t
        val heap = (rt.totalMemory() - rt.freeMemory()) / 1048576
        assertTrue("parse failed: $result", result is com.innovation313.roshankhata.data.BackupCodec.ImportResult.Ok && data != null)
        runBlocking { com.innovation313.roshankhata.data.Backup.restore(context, dao, data!!) }
        val ms = SystemClock.elapsedRealtime() - t
        file.delete()
        val report = "restore of ${BigBook.CUSTOMERS} customers: parsed in $parsedMs ms (heap $heap MB of ${rt.maxMemory() / 1048576}), restored in $ms ms (budget $RESTORE_BUDGET_MS)"
        Log.i(TAG, report)
        assertTrue(report, ms <= RESTORE_BUDGET_MS)
    }

    /**
     * The main thread's longest stall while something runs (2 Dec 2026, the ANR audit's "watchdog"): a thread of its own
     * posts to the main thread every 16 ms and records how late each post ran. A search done on the main thread shows as
     * one long gap; one done off it leaves only the frames that draw the answer.
     */
    private class MainWatch {
        private val main = android.os.Handler(android.os.Looper.getMainLooper())
        @Volatile private var running = true
        @Volatile var longestMs = 0L
            private set
        private val thread = Thread {
            while (running) {
                val asked = SystemClock.elapsedRealtime()
                val ran = java.util.concurrent.CountDownLatch(1)
                main.post { ran.countDown() }
                ran.await(10, java.util.concurrent.TimeUnit.SECONDS)
                val late = SystemClock.elapsedRealtime() - asked
                if (late > longestMs) longestMs = late
                SystemClock.sleep(16)
            }
        }.apply { name = "main-watch"; isDaemon = true }

        fun start() = thread.start()
        fun stop() { running = false; thread.join(11_000) }
    }

    /**
     * The ANR audit of 2 Dec 2026, M3: the 5,000-line customer searched as the owner types. The filter, sort and money
     * words of every line ran on the main thread at each key (0.1-0.5 s on a phone); now they run off it. Each query three
     * times, the run with the shortest stall counted (a garbage-collection pause is not a search); the answer must still
     * arrive: a query nothing holds empties the list, a blank one shows every line again.
     */
    @Test
    fun customerSearchLeavesTheMainThreadFree() {
        val id = runBlocking { KhataDatabase.get(context).khataDao().seededPartyId("%${BigBook.MARK}") }
        assertTrue("no seeded customer found", id > 0)
        val intent = Intent(context, PartyDetailActivity::class.java).putExtra(PartyDetailActivity.EXTRA_PARTY_ID, id)
        ActivityScenario.launch<Activity>(intent).use { scenario ->
            assertTrue("the customer screen showed nothing", waitForRows(scenario, R.id.rvEntries, 30_000) >= 0)
            fun count(): Int {
                var n = -1
                scenario.onActivity { n = it.findViewById<RecyclerView>(R.id.rvEntries).adapter?.itemCount ?: -1 }
                return n
            }
            fun type(q: String) {
                scenario.onActivity { it.findViewById<EditText>(R.id.etSearchEntries).setText(q) }
            }
            // The whole ledger is on the screen before the search starts.
            val end = SystemClock.elapsedRealtime() + 30_000
            while (count() < BigBook.HEAVY_ENTRIES && SystemClock.elapsedRealtime() < end) SystemClock.sleep(50)
            val worst = listOf("1", "50", "rk-0", "qqzzqq").maxOf { q ->
                val runs = (1..3).map {
                    type("")
                    SystemClock.sleep(600)
                    val watch = MainWatch().apply { start() }
                    type(q)
                    SystemClock.sleep(900)
                    watch.stop()
                    watch.longestMs
                }
                Log.i(TAG, "customer search '$q': longest main-thread stall ${runs.joinToString("/")} ms")
                runs.min()
            }
            type("qqzzqq")
            var nothing = false
            val until = SystemClock.elapsedRealtime() + 10_000
            while (!nothing && SystemClock.elapsedRealtime() < until) { SystemClock.sleep(50); nothing = count() == 0 }
            type("")
            var all = false
            val until2 = SystemClock.elapsedRealtime() + 10_000
            while (!all && SystemClock.elapsedRealtime() < until2) { SystemClock.sleep(50); all = count() >= BigBook.HEAVY_ENTRIES }
            val report = "customer search (${BigBook.HEAVY_ENTRIES} lines): longest main-thread stall $worst ms (budget $SEARCH_STALL_BUDGET_MS); " +
                "a query nothing holds emptied the list: $nothing; a blank one showed them all again: $all"
            Log.i(TAG, report)
            assertTrue(report, nothing && all)
            assertTrue(report, worst <= SEARCH_STALL_BUDGET_MS)
        }
    }

    companion object {
        const val TAG = "BigBookPerf"
        /** The longest the main thread may stall while a search of the 5,000-line customer is worked out (emulator). */
        const val SEARCH_STALL_BUDGET_MS = 150L
        const val RESTORE_BUDGET_MS = 120_000L
        const val BACKUP_BUDGET_MS = 60_000L
        const val OPEN_BUDGET_MS = 2_000L
        const val KEY_BUDGET_MS = 50L
        const val DETAIL_BUDGET_MS = 1_500L
        /** The emulator's, several times a phone's: a line that takes longer than this after Save is felt. */
        const val SAVED_BUDGET_MS = 3_000L
    }
}
