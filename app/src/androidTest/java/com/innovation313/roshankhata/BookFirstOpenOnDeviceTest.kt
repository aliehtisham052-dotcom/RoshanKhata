package com.innovation313.roshankhata

import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.innovation313.roshankhata.data.BalancePrivacy
import com.innovation313.roshankhata.data.BookRecovery
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.LedgerEntry
import com.innovation313.roshankhata.data.Money
import com.innovation313.roshankhata.data.Party
import com.innovation313.roshankhata.data.PartyTotals
import com.innovation313.roshankhata.data.Snapshots
import com.innovation313.roshankhata.data.get
import com.innovation313.roshankhata.data.lastRebuildOnMain
import com.innovation313.roshankhata.data.mayWait
import com.innovation313.roshankhata.data.whileClosed
import com.innovation313.roshankhata.ui.Format
import java.io.File
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The book's first open kept off the main thread (2 Dec 2026, the C2 follow-up; BookFirstOpenOffMainTest is the source
 * check). C2 left two limits: Home opened while a daily-copy restore swaps the book called KhataDatabase.get() on the
 * main thread and waited on the book's lock for the whole swap; and a book set aside as damaged was rebuilt from a whole
 * daily copy inside whichever get() came first, Home's on the main thread. Here, on the emulator:
 *
 * - Home launched while a restore holds the book (held inside its KEPT step, under the lock) keeps the main thread
 *   answering (MainThreadWatchdog, the screen-open budget of 700 ms), wears its no-tap sheet meanwhile, and once the
 *   restore is through shows the RESTORED book's net balance (not the book as it was before), its sheet gone;
 * - Home launched over a missing book (set aside as BookRecovery does it) keeps the main thread answering, the book is
 *   rebuilt off the main thread (KhataDatabase.lastRebuildOnMain is false), from the daily copy (its notice names the
 *   copy: Room never made an empty book in its place first), and Home shows it.
 */
@RunWith(AndroidJUnit4::class)
class BookFirstOpenOnDeviceTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private fun liveBook(): File = context.getDatabasePath(com.innovation313.roshankhata.data.Businesses.active(context).file)

    private fun keptPaths(): Set<String> = Snapshots.list(context).filter { it.beforeRestore }.map { it.file.path }.toSet()

    private fun dropMade(made: List<File>) {
        for (f in made) for (side in listOf("", "-wal", "-journal", "-shm")) File(f.path + side).delete()
    }

    private fun home(): ActivityScenario<MainActivity> =
        ActivityScenario.launch(Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_UNLOCKED, true))

    /** Home's net balance as renderBalance writes it, from [dao]'s book. */
    private suspend fun netText(dao: KhataDao): String {
        val net = PartyTotals.of(dao.partiesWithBalanceOnce().map { it.balance }).net
        return if (Money.isNegative(net)) Format.signedIfNegative(net) else Format.money(net)
    }

    /** What Home shows: its net balance's words, and whether its no-tap sheet is still on. */
    private fun shown(scenario: ActivityScenario<MainActivity>): Pair<String, Boolean> {
        var text = ""
        var sheet = false
        scenario.onActivity { a ->
            text = a.findViewById<TextView>(R.id.tvNetBalance).text.toString()
            sheet = a.findViewById<ViewGroup>(android.R.id.content).findViewWithTag<View>(MainActivity.BOOK_WAIT_TAG) != null
        }
        return text to sheet
    }

    private suspend fun balanceOf(id: Long): Double? =
        KhataDatabase.get(context).khataDao().partiesWithBalanceOnce().firstOrNull { it.id == id }?.balance

    private suspend fun dropParty(id: Long) {
        val dao = KhataDatabase.get(context).khataDao()
        runCatching { dao.softDeleteParty(id) }
        runCatching { dao.purgeParty(id) }
    }

    @Test
    fun homeOpenedDuringARestoreKeepsTheMainThreadFreeAndShowsTheRestoredBook(): Unit = runBlocking {
        val tag = "Home restore " + System.nanoTime()
        val wasHidden = BalancePrivacy.isHidden(context)
        BalancePrivacy.setHidden(context, false)
        val made = mutableListOf<File>()
        val dao = KhataDatabase.get(context).khataDao()
        val id = dao.insertParty(Party(name = tag))
        val now = System.currentTimeMillis()
        dao.insertEntry(LedgerEntry(partyId = id, amount = 1000.0, isGiven = true, entryNumber = "RK-T${System.nanoTime()}", timestamp = now))
        try {
            assertTrue("kept", Snapshots.keepNow(context))
            val chosen = Snapshots.list(context).first { it.beforeRestore }
            made += chosen.file
            val before = keptPaths()
            // After the copy: the book Home must NOT show once the restore is through.
            dao.insertEntry(LedgerEntry(partyId = id, amount = 500.0, isGiven = true, entryNumber = "RK-T${System.nanoTime()}", timestamp = now + 1))
            val oldText = netText(dao)

            val inLock = CountDownLatch(1)
            val release = CountDownLatch(1)
            val result = ConcurrentLinkedQueue<Snapshots.RestoreResult>()
            val restorer = Thread {
                result += Snapshots.restore(context, chosen) { step ->
                    // KEPT is said inside the swap, with the book closed and its lock held: held there while Home opens.
                    if (step == Snapshots.Step.KEPT) { inLock.countDown(); release.await(30, TimeUnit.SECONDS) }
                }
            }.apply { start() }
            var scenario: ActivityScenario<MainActivity>? = null
            val watch = MainThreadWatchdog().start()
            var watched: MainThreadWatchdog.Result? = null
            try {
                assertTrue("the restore holds the book", inLock.await(60, TimeUnit.SECONDS))
                assertTrue("a get() now would wait", KhataDatabase.mayWait(context))
                assertTrue("the book's name is never empty meanwhile", liveBook().isFile && liveBook().length() > 0)
                scenario = home()
                Thread.sleep(1_500) // Home stays up, the swap still holding the book
                assertTrue("Home takes no tap while the book is swapped", shown(scenario).second)
                release.countDown()
                restorer.join(60_000)
                assertTrue("restored: $result", result.singleOrNull() is Snapshots.RestoreResult.Ok)

                val expected = netText(KhataDatabase.get(context).khataDao())
                var seen = shown(scenario)
                val end = SystemClock.uptimeMillis() + 15_000
                while ((seen.first != expected || seen.second) && SystemClock.uptimeMillis() < end) {
                    Thread.sleep(50)
                    seen = shown(scenario)
                }
                watched = watch.stop()
                watched.assertGapUnder(700, "Home opened while a daily-copy restore held the book")
                assertEquals("Home shows the restored book", expected, seen.first)
                assertNotEquals("not the book as it was before the restore", oldText, expected)
                assertFalse("Home's sheet is gone once the book is open", seen.second)
                assertEquals("the book is the chosen copy: the write after it is not there", 1000.0, balanceOf(id) ?: Double.NaN, 0.001)
                made += Snapshots.list(context).filter { it.beforeRestore && it.file.path !in before }.map { it.file }
            } finally {
                release.countDown()
                if (watched == null) watch.stop()
                restorer.join(60_000)
                scenario?.close()
            }
        } finally {
            dropParty(id)
            dropMade(made)
            BalancePrivacy.setHidden(context, wasHidden)
        }
        Unit
    }

    @Test
    fun aMissingBookIsRebuiltOffTheMainThreadAndHomeShowsIt(): Unit = runBlocking {
        val tag = "Home rebuild " + System.nanoTime()
        val wasHidden = BalancePrivacy.isHidden(context)
        BalancePrivacy.setHidden(context, false)
        val made = mutableListOf<File>()
        val dao = KhataDatabase.get(context).khataDao()
        val id = dao.insertParty(Party(name = tag))
        dao.insertEntry(LedgerEntry(partyId = id, amount = 700.0, isGiven = true, entryNumber = "RK-T${System.nanoTime()}", timestamp = System.currentTimeMillis()))
        val live = liveBook()
        var kept: File? = null
        try {
            // The newest daily copy, holding the party: the one the rebuild takes.
            assertTrue("kept", Snapshots.keepNow(context))
            made += Snapshots.list(context).first { it.beforeRestore }.file
            // The book set aside as SQLite's corruption callback does it (BookRecovery.keepAside), the book closed first.
            kept = KhataDatabase.whileClosed { BookRecovery.keepAside(context, live.path) }
            assertNotNull("set aside", kept)
            assertFalse("no book under its name", live.exists())
            assertTrue("a get() now would rebuild it", KhataDatabase.mayWait(context))

            var scenario: ActivityScenario<MainActivity>? = null
            val watch = MainThreadWatchdog().start()
            var watched: MainThreadWatchdog.Result? = null
            try {
                scenario = home()
                var seen = shown(scenario)
                val end = SystemClock.uptimeMillis() + 30_000
                while (seen.second && SystemClock.uptimeMillis() < end) {
                    Thread.sleep(50)
                    seen = shown(scenario)
                }
                assertFalse("the book opened", seen.second)
                val expected = netText(KhataDatabase.get(context).khataDao())
                while (seen.first != expected && SystemClock.uptimeMillis() < end) {
                    Thread.sleep(50)
                    seen = shown(scenario)
                }
                watched = watch.stop()
                watched.assertGapUnder(700, "Home opened over a book to be rebuilt")
                assertEquals("rebuilt off the main thread", false, KhataDatabase.lastRebuildOnMain())
                assertEquals("Home shows the rebuilt book", expected, seen.first)
            } finally {
                if (watched == null) watch.stop()
                scenario?.close()
            }
            assertTrue("the book is back under its name", live.isFile)
            assertNotNull("rebuilt from the daily copy (never an empty book made first)", BookRecovery.notice(context)?.copyAt)
            assertEquals("the copy's write is in the rebuilt book", 700.0, balanceOf(id) ?: Double.NaN, 0.001)
            SQLiteDatabase.openDatabase(live.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                db.rawQuery("PRAGMA quick_check", null).use { c -> assertTrue(c.moveToFirst()); assertEquals("ok", c.getString(0)) }
            }
        } finally {
            // Never left without its book: a run that failed before the rebuild puts the set-aside file back.
            if (!live.isFile) kept?.let { k ->
                KhataDatabase.whileClosed {
                    for (side in listOf("-wal", "-shm", "-journal")) File(k.path + side).let { if (it.isFile) it.renameTo(File(live.path + side)) }
                    k.renameTo(live)
                    BookRecovery.forget(context, live.name)
                }
            }
            BookRecovery.acknowledge(context)
            kept?.let { k -> for (side in listOf("", "-wal", "-shm", "-journal")) File(k.path + side).delete() }
            if (live.isFile) dropParty(id)
            dropMade(made)
            BalancePrivacy.setHidden(context, wasHidden)
        }
        Unit
    }
}
