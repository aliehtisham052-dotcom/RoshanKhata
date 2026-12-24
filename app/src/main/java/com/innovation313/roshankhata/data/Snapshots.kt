package com.innovation313.roshankhata.data

import kotlinx.coroutines.launch

import android.content.Context
import java.io.File

/**
 * A quiet daily copy of the ledger, kept on the phone itself.
 *
 * This is the insurance under everything else. The file backup depends on the
 * owner remembering; the Drive backup depends on them turning it on; this
 * depends on nothing — once a day, the first time the ledger is opened, the
 * database is copied into the app's own private folder. Seven days are kept
 * and the eighth deletes itself. No permission, no network, no interaction.
 *
 * If the database is ever damaged — a dying flash chip, a power cut at the
 * wrong microsecond — the loss is capped at one day, not a shop's lifetime.
 *
 * Two rules keep the insurance itself honest:
 *
 * - The copy is checked before it is made. A sick database must never
 *   overwrite the healthy copies that are the whole point of keeping them, so
 *   PRAGMA integrity_check gates the snapshot: anything short of "ok" and
 *   today's snapshot simply does not happen, leaving yesterday's good ones
 *   untouched.
 * - The copy is the whole ledger ([copyWhole]): the WAL folded in as far as
 *   it goes, then the file and whatever log is left copied together while no
 *   write can happen, and the copy opened on its own and checked before it
 *   is given its name — never the ledger minus its newest writes, or a file
 *   torn by a write in the middle of the copy (22 Oct 2026, the review).
 *
 * Restoring is wired up: see [list] and [restore]. The files existing was
 * never the whole job — insurance nobody can claim is not insurance, and for
 * the one failure that locks an owner out of their own book (a migration that
 * refuses to open the database) these copies were the only way back and had
 * no door.
 */
object Snapshots {

    private const val KEEP = 7
    private const val KEEP_SHRUNK = CopyRules.KEEP_SHRUNK
    private const val PREFS = "snapshots"
    private const val KEY_DAY = "last_day"

    /** One kept copy of the ledger. */
    data class Snapshot(
        val file: File,
        /** Midnight of the day it was taken, from the file name — not the file's own clock; the minute too for a copy kept before a restore. */
        val takenOn: Long,
        val bytes: Long,
        /** A copy kept just before a restore ([keepNow]): its name carries the time. */
        val beforeRestore: Boolean = false,
        /** When it was really made ([CopyRules.madeAt]): a day's copy is written again until evening. */
        val madeAt: Long = takenOn
    )

    /**
     * The active business's snapshots, newest first.
     *
     * Reads names only. Deliberately touches neither Room nor the database
     * file, so this still answers when the database is the thing that is
     * broken — which is the day it matters.
     *
     * Disk work (the open shop's preferences, the folder's listing, each file's size): for a worker thread (3 Dec
     * 2026, BC-630; the screen reads it on IO through LatestRender). It takes no lock, as before.
     */
    @androidx.annotation.WorkerThread
    fun list(context: Context): List<Snapshot> {
        val business = Businesses.active(context)
        val prefix = if (business.id == 1L) "khata-" else "khata-b${business.id}-"
        // A copy kept before a restore carries its time: to the minute before 22 Oct 2026, to the second since
        // (two in one minute no longer share a name), with "-2" … after it when a name was already taken.
        val pattern = Regex("^" + Regex.escape(prefix) + "(\\d{8})(?:-(\\d{4})(\\d{2})?(?:-\\d+)?)?\\.db$")
        val dir = File(context.filesDir, "snapshots")

        return dir.listFiles().orEmpty().mapNotNull { f ->
            val m = pattern.find(f.name) ?: return@mapNotNull null
            val day = m.groupValues[1]
            val time = m.groupValues[2]
            val seconds = m.groupValues[3]
            val cal = java.util.Calendar.getInstance().apply {
                set(
                    day.substring(0, 4).toInt(),
                    day.substring(4, 6).toInt() - 1,
                    day.substring(6, 8).toInt(),
                    if (time.isEmpty()) 0 else time.substring(0, 2).toInt(),
                    if (time.isEmpty()) 0 else time.substring(2, 4).toInt(),
                    if (seconds.isEmpty()) 0 else seconds.toInt()
                )
                set(java.util.Calendar.MILLISECOND, 0)
            }
            val at = cal.timeInMillis
            Snapshot(f, at, f.length(), beforeRestore = time.isNotEmpty(),
                madeAt = CopyRules.madeAt(at.takeIf { time.isNotEmpty() }, at, f.lastModified()))
        // By when each was made (24 Dec 2026, R3a-19): a damaged book is rebuilt from the first of these, and the evening's
        // copy must stand before the one kept at noon, just before the owner replaced that very book.
        }.sortedByDescending { it.madeAt }
    }

    sealed class RestoreResult {
        object Ok : RestoreResult()
        /** The snapshot itself is damaged. The live ledger was not touched. */
        object SnapshotUnhealthy : RestoreResult()
        object Failed : RestoreResult()
    }

    /** How far a [restore] has come, said once each step's work has really finished (the screen's RestoreSteps). */
    enum class Step {
        /** The chosen copy was checked (integrity_check, and a schema this build can open). */
        CHECKED,
        /** The book as it stands is kept in Daily copies (written out to the disk). */
        KEPT,
        /** The copy is the book now. */
        REPLACED
    }

    /**
     * One restore at a time (2 Dec 2026, the review of C2): a second one beside the first would copy, fold and swap
     * over the first's ".restoring" and kept files. Held for the whole of [restore]; a second [restore] while it is held
     * is refused at once ([RestoreResult.Failed], the book untouched), never queued behind the first.
     */
    private val restoreLock = java.util.concurrent.locks.ReentrantLock()

    /** A [restore] is running now (the screen takes no row's tap meanwhile). */
    @Volatile
    var restoring = false
        private set

    /**
     * A restore as the screen shows it, kept for the whole process (2 Dec 2026, the review of C2, M2): the steps that
     * have finished and, once it ended, how. A screen turned or reopened meanwhile shows the same steps and the same
     * end; the owner's tap on the end's button clears it ([runSeen]).
     */
    data class Run(val snapshot: Snapshot, val reached: List<Step> = emptyList(), val result: RestoreResult? = null)

    private val runState = kotlinx.coroutines.flow.MutableStateFlow<Run?>(null)

    /** The restore started from the screen ([startRestore]), or null when none is running or waiting to be seen. */
    val run: kotlinx.coroutines.flow.StateFlow<Run?> get() = runState

    /**
     * [restore] on the app's own scope, on Dispatchers.IO — never the main thread — so a turned screen does not cut it
     * short (2 Dec 2026, the ANR audit C2); its steps and end are kept in [run]. The restored book is opened there once,
     * off the main thread, before any screen asks for it (an older copy's migrations). Anything thrown — an Error
     * included (M4) — ends it as [RestoreResult.Failed], written to CrashLog, never a silent stop with the steps left
     * spinning. False (nothing started) while another one is in [run].
     */
    fun startRestore(context: Context, snapshot: Snapshot): Boolean {
        val app = context.applicationContext
        synchronized(runState) {
            if (runState.value != null) return false
            runState.value = Run(snapshot)
        }
        AppScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val result = try {
                restore(app, snapshot) { step ->
                    synchronized(runState) { runState.value?.let { runState.value = it.copy(reached = it.reached + step) } }
                }
            } catch (e: Throwable) {
                runCatching { CrashLog.record(app, e) }
                RestoreResult.Failed
            }
            if (result is RestoreResult.Ok) runCatching { KhataDatabase.get(app).openHelper.writableDatabase }
            // The owner put a daily copy back (21 Dec 2026 review, M2, BC-1572): the automatic Drive backup compares
            // against this book from now on. Not on the rebuild after corruption (rebuildMissingBook), which is held.
            if (result is RestoreResult.Ok) runCatching { DriveBackup.ownerShrank(app, KhataDatabase.get(app).khataDao()) }
            synchronized(runState) { runState.value?.let { runState.value = it.copy(result = result) } }
            // After the owner has been told: the check of the kept copy reads a whole book.
            if (result is RestoreResult.Ok) runCatching { trimAfterRestore() }
            // Today's copy is of the book as it is now, not of the one just left (R3a-19).
            if (result is RestoreResult.Ok) refreshToday(app)
        }
        return true
    }

    /** The copy of the book the last good [restore] kept before it replaced it. */
    @Volatile private var lastKept: File? = null

    /**
     * Going back to a daily copy keeps the book as it was each time and nothing ever let one go (22 Dec 2026, D-16): five
     * tries on a 200 MB book filled a gigabyte. The same three as [keepNow] leaves, and by its rule a damaged book's copy
     * pushes no good one out. The copy just gone back to is left alone while its steps are on the screen.
     */
    private fun trimAfterRestore() {
        val kept = lastKept ?: return
        val prefix = Regex("^(khata-(?:b\\d+-)?)\\d{8}-").find(kept.name)?.groupValues?.get(1) ?: return
        if (isHealthy(kept)) trimBeforeRestore(kept, prefix, run.value?.snapshot?.file)
    }

    /**
     * Copies kept before a restore, trimmed to [KEEP_BEFORE_RESTORE] with [kept], the one just made: that one always stays,
     * for by its name it is the oldest while the clock is behind (H3-02). [alsoKeep] is not touched either.
     */
    private fun trimBeforeRestore(kept: File, prefix: String, alsoKeep: File? = null) {
        val mine = Regex("^" + Regex.escape(prefix) + "\\d{8}-\\d{4}(\\d{2})?(-\\d+)?\\.db$")
        kept.parentFile?.listFiles { f -> mine.matches(f.name) && f.name != kept.name && f.name != alsoKeep?.name }
            ?.sortedByDescending { it.name }
            ?.drop(KEEP_BEFORE_RESTORE - 1)
            ?.forEach { it.delete(); File(it.path + "-wal").delete(); File(it.path + "-journal").delete(); File(it.path + "-shm").delete(); CopyShop.fileOf(it).delete() }
    }

    /** The owner has read how the restore in [run] ended: the next one may start. */
    fun runSeen() {
        synchronized(runState) { if (runState.value?.result != null) runState.value = null }
    }

    /**
     * Put the ledger back to the day this snapshot was taken.
     *
     * Order matters here more than anywhere else in the app:
     *
     * 1. The snapshot is opened and integrity-checked FIRST. A damaged copy
     *    must never be allowed to replace a working ledger — that would turn
     *    the insurance into the accident.
     * 2. Today's state is copied aside before anything is overwritten, so
     *    restoring the wrong day is itself undoable. It goes in beside the
     *    others under today's name, which is exactly where the owner would
     *    look for it.
     * 3. Room's handle is closed, and the -wal is moved aside (-shm deleted).
     *    This is the step that is easy to miss and fatal to skip: a
     *    write-ahead log left behind belongs to the OLD database, and SQLite
     *    would replay it over the restored file and corrupt it. It is moved,
     *    not deleted, and only once the new file is ready ([SnapshotSwap]).
     * 4. Only then is the file replaced, and via a temp-and-rename so that a
     *    crash mid-copy leaves the old file intact rather than half of each.
     *
     * Steps 2 to 4 run with the book closed and its lock held, the whole copies included (2 Dec 2026: a design that
     * moved them out of the lock was dropped after two reviews found ways for it to lose a write; data first). The
     * main thread is kept off that lock by the screen instead: [startRestore] runs this on IO, behind a dialog that
     * cannot be dismissed. Every copy is written out to the disk before it is renamed into a name ([SnapshotSwap.syncFile])
     * and each folder after its rename ([syncDir]). One at a time ([restoreLock]): a second call while one runs is
     * refused. [onStep] is told each [Step] from the restoring thread; it must only post.
     */
    fun restore(context: Context, snapshot: Snapshot, onStep: (Step) -> Unit = {}): RestoreResult {
        if (!restoreLock.tryLock()) return RestoreResult.Failed
        restoring = true
        try {
            return restoreAlone(context, snapshot, onStep)
        } finally {
            restoring = false
            restoreLock.unlock()
        }
    }

    /** [restore]'s work, with [restoreLock] held. */
    private fun restoreAlone(context: Context, snapshot: Snapshot, onStep: (Step) -> Unit): RestoreResult {
        if (!snapshot.file.exists()) return RestoreResult.Failed

        if (!isHealthy(snapshot.file)) return RestoreResult.SnapshotUnhealthy

        // A copy a NEWER build wrote has a schema this build cannot open (Room has no downgrade): put in place it
        // would leave the book unopenable. Refused here, with the live book untouched.
        if (!canOpen(userVersionOf(snapshot.file))) return RestoreResult.Failed
        onStep(Step.CHECKED)

        return try {
            val business = Businesses.active(context)
            val live = context.getDatabasePath(business.file)
            val dir = File(context.filesDir, "snapshots").apply { mkdirs() }
            val prefix = if (business.id == 1L) "khata-" else "khata-b${business.id}-"
            // Kept under its own name, with the minute and second (21 Oct 2026, the critical review): it was
            // written as "today's" copy — the very file the owner may have just chosen to go back
            // to — so restoring today's copy wrote the broken book over it and then restored that.
            val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.ENGLISH).format(java.util.Date())

            // Closed, and kept closed until the new file is in place (22 Oct 2026: the live sync loop
            // reopened the old file in between, and the screens then wrote to a file that was gone).
            // Live sync needs nothing more here: a copy whose log is behind what this phone already told
            // the computer is caught when it opens (LiveSync.check with LiveRunner.marks), and stops.
            var rows: ReattachMap.Rows? = null
            val result = KhataDatabase.whileClosed {
                // Whose each signature and photo is, by the book about to go (R3a-20): read with it closed.
                rows = ImageReattach.beforeSwap(context, live)
                swapIn(context, live, dir, prefix, stamp, snapshot, onStep)
            }
            if (result is RestoreResult.Ok) {
                // The last rename made durable, outside the lock (a power cut must not bring the old name back).
                syncDir(live.parentFile)
                onStep(Step.REPLACED)
                besideTheBook(context, live, snapshot, rows)
            } else ImageReattach.endSwap(context, live)
            result
        } catch (e: Exception) {
            RestoreResult.Failed
        }
    }

    /**
     * What the phone keeps beside the book follows it, as after Backup.restore (24 Dec 2026, R3a-20): going back put the
     * database alone back, so after a wrong restore was undone Hina's photo stood on another man's account and invoices
     * printed the other shop's IBAN. The book is replaced by now: a slip here is written down and never makes it look failed.
     */
    private fun besideTheBook(context: Context, live: File, snapshot: Snapshot, before: ReattachMap.Rows?) {
        runCatching {
            // Another book altogether: the reminder steps kept by its rows' numbers were about other people.
            if (before != null && !ImageReattach.afterSwap(context, live, before)) Backup.forgetReminderSteps(context)
            com.innovation313.roshankhata.ui.PrefsDraftKeep.bookReplaced(context)
            CopyShop.putBack(context, snapshot.file, undo = snapshot.beforeRestore)
        }.onFailure { CrashLog.record(context, it) }
    }

    /** The copy [rebuildMissingBook] would try first, with the rows it holds; null when none can be opened. */
    @androidx.annotation.WorkerThread
    internal fun bestCopy(context: Context): Pair<Snapshot, Long>? =
        DeviceClock.rebuildOrder(list(context), dayName(java.util.Date()), { dayName(java.util.Date(it.takenOn)) }) { newestEntryOf(it.file) }
            .firstNotNullOfOrNull { s -> if (canOpen(userVersionOf(s.file))) ledgerRows(s.file)?.let { s to it } else null }

    /** The owner's own rows in the book file [file] ([MovedBook.LEDGER]), read-only; null: unreadable, or no ledger in it. */
    internal fun ledgerRows(file: File): Long? = try {
        android.database.sqlite.SQLiteDatabase.openDatabase(file.absolutePath, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY, KEEP_ON_ERROR).use { db ->
            fun one(sql: String, args: Array<String>? = null) = db.rawQuery(sql, args).use { c -> if (c.moveToFirst()) c.getLong(0) else 0L }
            val there = MovedBook.LEDGER.filter { one(MovedBook.HAS_TABLE, arrayOf(it)) > 0L }
            if (there.isEmpty()) null else there.sumOf { one("SELECT COUNT(*) FROM `$it`") }
        }
    } catch (_: Exception) { null }

    /**
     * A damaged book was moved aside and [live] is not there (8 Nov 2026 review, C3, [BookRecovery]): the
     * newest copy that folds whole and passes its check is put in its place. Null when no copy is usable.
     * Disk work (whole copies folded and renamed): meant for a worker thread — it runs inside KhataDatabase.get's
     * rebuild, which a screen on the main thread waits for through KhataDatabase.opened (the C2 follow-up). Marked
     * 3 Dec 2026 (BC-630) because it reads [list]; nothing in it changed.
     * [onReady]: told the copy just before it takes the book's name, so a phone that dies there still knows (BC-1574).
     */
    @androidx.annotation.WorkerThread
    fun rebuildMissingBook(context: Context, live: File, onReady: (Snapshot) -> Unit = {}): Snapshot? {
        // A copy dated after today was made while the clock ran ahead, or the clock is behind now (22 Dec 2026, H3-01): the
        // day in its name says nothing, so those come after the others, by the newest entry each one holds.
        val ordered = DeviceClock.rebuildOrder(list(context), dayName(java.util.Date()), { dayName(java.util.Date(it.takenOn)) }) { newestEntryOf(it.file) }
        for (snap in ordered) {
            // A copy a NEWER build wrote is passed over, as the owner's restore refuses it (21 Dec 2026 review, L5,
            // BC-1582): put in place, Room could not open it (no downgrade) and the book would not open at all.
            if (!canOpen(userVersionOf(snap.file))) continue
            val tmp = File(live.parentFile, live.name + ".restoring")
            if (!foldedCopy(snap.file, tmp)) continue
            // No log or hot journal of the book that was moved aside may meet the new one (L2: a "-journal" too).
            for (side in SnapshotSwap.LOGS + "-shm") File(live.parentFile, live.name + side).delete()
            onReady(snap)
            if (tmp.renameTo(live)) { syncDir(live.parentFile); return snap }
            tmp.delete()
        }
        return null
    }

    /** "20261222": how a daily copy names its day, always in 0-9. */
    private fun dayName(date: java.util.Date): String = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.ENGLISH).format(date)

    /** The newest entry's time in the copy [file], read-only; 0 when it has none or cannot be read. */
    private fun newestEntryOf(file: File): Long = try {
        android.database.sqlite.SQLiteDatabase.openDatabase(file.absolutePath, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY, KEEP_ON_ERROR).use { db ->
            db.rawQuery("SELECT COALESCE(MAX(timestamp), 0) FROM transactions", null).use { c -> if (c.moveToFirst()) c.getLong(0) else 0L }
        }
    } catch (_: Exception) { 0L }

    /**
     * The folder's list of names written out to the storage (2 Dec 2026, the review of C2): a rename is durable only
     * once its folder is synced. Never throws: a phone that refuses a folder's sync keeps the restore it has done.
     */
    private fun syncDir(dir: File?) {
        if (dir == null) return
        runCatching {
            val fd = android.system.Os.open(dir.path, android.system.OsConstants.O_RDONLY, 0)
            try {
                android.system.Os.fsync(fd)
            } finally {
                android.system.Os.close(fd)
            }
        }
    }

    /** The file swap itself, with the book closed ([restore]'s steps 2 to 4). */
    private fun swapIn(context: Context, live: File, dir: File, prefix: String, stamp: String, snapshot: Snapshot, onStep: (Step) -> Unit): RestoreResult {
        // The ledger as it stands, kept before it is replaced. No copy, no restore.
        if (live.exists()) {
            var keep = File(dir, "$prefix$stamp.db")
            // Never over another copy, and never over the one being restored (22 Oct 2026, the review).
            var n = 1
            while (keep.exists() || keep.path == snapshot.file.path) { keep = File(dir, "$prefix$stamp-$n.db"); n++ }
            // A log the close could not fold in (or a hot journal, L2) goes with it, so the kept copy opens whole. Written
            // out first, before the copy takes its name: a kept name never stands without its log.
            val logs = SnapshotSwap.LOGS.map { File(live.path + it) to File(keep.path + it) }
                .filter { (log, _) -> log.isFile && log.length() > 0 }
            for ((log, to) in logs) {
                log.inputStream().use { i -> to.outputStream().use { o -> i.copyTo(o) } }
                SnapshotSwap.syncFile(to)
            }
            val keepTmp = File(keep.path + ".tmp")
            live.inputStream().use { i -> keepTmp.outputStream().use { o -> i.copyTo(o) } }
            SnapshotSwap.syncFile(keepTmp)
            if (!keepTmp.renameTo(keep)) { keepTmp.delete(); logs.forEach { it.second.delete() }; return RestoreResult.Failed }
            // The kept name is on the disk before the book is replaced: a power cut after the swap still finds it.
            syncDir(dir)
            CopyShop.keep(context, keep)
            lastKept = keep
        }
        onStep(Step.KEPT)

        // What this book holds that no older day may take back (8 Nov 2026 review, M5): the owner's PIN keys,
        // the counter keys and Waris' secrets (the keys, the heirs, the removed list). Read before the swap.
        val here = readAccess(live)

        // The copy made whole first, beside the book (23 Oct 2026, review R07): a copy kept with its own
        // log (a damaged book's, or a before-restore copy whose close could not fold) has committed
        // writes in that log. Copied alone, the file came back older than the copy the owner chose.
        val tmp = File(live.parentFile, live.name + ".restoring")
        if (!foldedCopy(snapshot.file, tmp)) return RestoreResult.Failed

        // The old write-ahead log must not survive its database, but nothing of the live book is deleted before the
        // new file is in place (BC-245, 24 Nov 2026): the log is moved aside, one rename puts the copy over the book
        // (never a delete first, 3 Nov 2026 audit L01), and a rename that fails puts the log back. See SnapshotSwap.
        if (!SnapshotSwap.swap(live, tmp)) {
            // The copy stays beside the book (".restoring") and the book is as it was.
            return RestoreResult.Failed
        }
        keepAccess(live, here)
        return RestoreResult.Ok
    }

    /** The access keys of the book file [live] (BookSettings.ACCESS_KEYS and every Waris key), read-only; empty when unreadable. */
    private fun readAccess(live: File): List<BookSetting> {
        if (!live.exists()) return emptyList()
        return try {
            android.database.sqlite.SQLiteDatabase.openDatabase(live.absolutePath, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY, KEEP_ON_ERROR).use { db ->
                db.rawQuery("SELECT `key`, value FROM book_settings", null).use { c ->
                    val out = ArrayList<BookSetting>()
                    while (c.moveToNext()) {
                        val k = c.getString(0)
                        if (k in BookSettings.ACCESS_KEYS || Waris.isSecret(k)) out.add(BookSetting(k, c.getString(1)))
                    }
                    out
                }
            }
        } catch (_: Exception) { emptyList() }
    }

    /**
     * The restored file takes back this book's access keys where the older day has none, and Waris' lists by
     * [Waris.restored]'s rule (the removed heirs of both, this book's vault and secrets): the same rule a backup's
     * restore follows (8 Nov 2026 review, M5). A failure here leaves the restore done: the copy is the owner's choice.
     */
    private fun keepAccess(live: File, here: List<BookSetting>) {
        if (here.isEmpty()) return
        try {
            android.database.sqlite.SQLiteDatabase.openDatabase(live.absolutePath, null, android.database.sqlite.SQLiteDatabase.OPEN_READWRITE, KEEP_ON_ERROR).use { db ->
                val copy = ArrayList<BookSetting>()
                db.rawQuery("SELECT `key`, value FROM book_settings", null).use { c ->
                    while (c.moveToNext()) {
                        val k = c.getString(0)
                        if (k in BookSettings.ACCESS_KEYS || Waris.isSecret(k)) copy.add(BookSetting(k, c.getString(1)))
                    }
                }
                val out = LinkedHashMap<String, String?>()
                for (s in here) if (!Waris.isSecret(s.key)) out[s.key] = s.value
                val copyHas = copy.map { it.key }.toSet()
                // Keys the copy has for itself stay (an older PIN is still a PIN); this book's fill what it lacks.
                for (k in copyHas) if (!Waris.isSecret(k)) out.remove(k)
                for (s in Waris.restored(here, copy, false)) out[s.key] = s.value
                db.beginTransaction()
                try {
                    for (k in Waris.SECRET_KEYS) db.delete("book_settings", "`key` = ?", arrayOf(k))
                    for ((k, v) in out) {
                        val cv = android.content.ContentValues().apply { put("key", k); put("value", v) }
                        db.insertWithOnConflict("book_settings", null, cv, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
                    }
                    db.setTransactionSuccessful()
                } finally { db.endTransaction() }
            }
        } catch (_: Exception) {}
    }

    /**
     * [source] and its log (when it has one) copied to [tmp] and folded into one file there: opened
     * on its own, the log checkpointed, checked, closed (23 Oct 2026, review R07 — the same steps as
     * [copyWhole]'s copy). False, with nothing left behind, when the fold or the check fails.
     */
    private fun foldedCopy(source: File, tmp: File): Boolean {
        val tmpWal = File(tmp.path + "-wal")
        // The log, a rollback journal (L2: a hot one is rolled back into the copy as it opens, as SQLite would do for
        // the book itself) and the index: none of an earlier run's may meet the new copy.
        fun clear() { for (side in SnapshotSwap.LOGS + "-shm") File(tmp.path + side).delete() }
        return try {
            // A run killed here before leaves these: never let an old log meet the new copy.
            tmp.delete(); clear()
            source.inputStream().use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
            for (side in SnapshotSwap.LOGS) {
                val log = File(source.path + side)
                if (log.isFile && log.length() > 0) log.inputStream().use { i -> File(tmp.path + side).outputStream().use { o -> i.copyTo(o) } }
            }
            val good = android.database.sqlite.SQLiteDatabase.openDatabase(
                tmp.absolutePath, null, android.database.sqlite.SQLiteDatabase.OPEN_READWRITE, KEEP_ON_ERROR
            ).use { copy ->
                copy.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }
                copy.rawQuery("PRAGMA quick_check", null).use { c -> c.moveToFirst() && c.getString(0).equals("ok", ignoreCase = true) }
            }
            // Closed, the log is folded in and gone; one left with frames in it was not.
            val folded = !tmpWal.exists() || tmpWal.length() == 0L
            clear()
            if (!good || !folded) { tmp.delete(); return false }
            // Written out to the disk before the caller renames it into the book's place (2 Dec 2026, the review of C2).
            SnapshotSwap.syncFile(tmp)
            true
        } catch (_: Exception) {
            tmp.delete(); clear()
            false
        }
    }

    /**
     * Android's own error handler DELETES a file it finds corrupt as it opens it. No open in a restore may do that to
     * the book, the chosen copy or the folded copy (2 Dec 2026, the review of C2): a damaged file is reported by the
     * open failing, and the restore stops with every file where it was.
     */
    private val KEEP_ON_ERROR = android.database.DatabaseErrorHandler { }

    /** Copies kept before a restore, per business; the oldest beyond this go. */
    private const val KEEP_BEFORE_RESTORE = 3

    /**
     * The book as it stands, copied aside just before a restore replaces it
     * (21 Oct 2026, the critical review): a restore of the wrong copy is then
     * undone from this screen like any day's copy. Named with the minute
     * ("khata-20261021-1432.db") so two restores in a day keep both; the last
     * three are kept. Never throws. Returns whether the copy is on disk: the
     * restore or merge that asked stops when it is not (21 Oct 2026 — a failed
     * copy was passed over in silence and the book replaced anyway).
     *
     * A book SQLite finds damaged is still copied, under its own name, never
     * over a good one: the restore that follows is how the owner gets out of
     * it, and refusing to keep it would either block that or lose it.
     */
    fun keepNow(context: Context): Boolean {
        return try {
            val business = Businesses.active(context)
            val prefix = if (business.id == 1L) "khata-" else "khata-b${business.id}-"
            val database = KhataDatabase.get(context)
            val db = database.openHelper.writableDatabase
            val healthy = db.query("PRAGMA integrity_check").use {
                it.moveToFirst() && it.getString(0).equals("ok", ignoreCase = true)
            }
            val source = context.getDatabasePath(database.openHelper.databaseName ?: business.file)
            // A new, empty book has nothing to keep and nothing to lose.
            if (!source.exists()) return true
            val dir = File(context.filesDir, "snapshots").apply { mkdirs() }
            val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.ENGLISH).format(java.util.Date())
            // Never over a copy already kept (22 Oct 2026, the review: two restores in one minute
            // wrote the second safety copy over the first).
            var target = File(dir, "$prefix$stamp.db")
            var n = 2
            while (target.exists()) { target = File(dir, "$prefix$stamp-$n.db"); n++ }
            if (healthy) {
                if (!copyWhole(database, source, target)) return false
            } else {
                // A damaged book is kept as it lies, its log beside it: nothing can check it, and the
                // restore that follows is how the owner gets out of it.
                val tmp = File(target.path + ".tmp")
                source.inputStream().use { input -> tmp.outputStream().use { output -> input.copyTo(output) } }
                if (!tmp.renameTo(target)) { tmp.delete(); return false }
                val wal = File(source.path + "-wal")
                if (wal.isFile && wal.length() > 0) wal.inputStream().use { i -> File(target.path + "-wal").outputStream().use { o -> i.copyTo(o) } }
            }
            CopyShop.keep(context, target)
            // The sick copy does not push a good one out of the three kept.
            if (healthy) trimBeforeRestore(target, prefix)
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * The open book copied to [target], whole (22 Oct 2026, the review). The
     * log is folded in as far as it goes; then the file and whatever log is
     * left are copied together inside a write transaction — no other write,
     * and so no fold, can move them meanwhile; then the copy is opened on its
     * own, which folds its log into it, and checked. Only then does it get its
     * name. Before, the file was copied as it lay: without the newest writes
     * when the fold could not finish, torn when a write folded in mid-copy.
     */
    private fun copyWhole(database: KhataDatabase, source: File, target: File): Boolean {
        val tmp = File(target.path + ".tmp")
        val tmpWal = File(tmp.path + "-wal")
        val tmpShm = File(tmp.path + "-shm")
        fun clear() { tmpWal.delete(); tmpShm.delete() }
        return try {
            tmp.delete(); clear()
            val db = database.openHelper.writableDatabase
            db.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
            db.beginTransactionNonExclusive()
            try {
                source.inputStream().use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
                val wal = File(source.path + "-wal")
                if (wal.isFile && wal.length() > 0) wal.inputStream().use { i -> tmpWal.outputStream().use { o -> i.copyTo(o) } }
            } finally {
                db.endTransaction()
            }
            val good = android.database.sqlite.SQLiteDatabase.openDatabase(
                tmp.absolutePath, null, android.database.sqlite.SQLiteDatabase.OPEN_READWRITE
            ).use { copy ->
                copy.rawQuery("PRAGMA quick_check", null).use { c -> c.moveToFirst() && c.getString(0).equals("ok", ignoreCase = true) }
            }
            // Closed, the copy's log is folded into it and gone; one left with frames in it was not.
            val folded = !tmpWal.exists() || tmpWal.length() == 0L
            clear()
            if (!good || !folded || !tmp.renameTo(target)) { tmp.delete(); return false }
            true
        } catch (_: Exception) {
            tmp.delete(); clear()
            false
        }
    }

    /**
     * Can this build open a book whose `PRAGMA user_version` is [version]? Older ones are brought forward by the
     * migrations; a newer one (or one that could not be read: -1) is not opened, never guessed. 0 is a file Room has
     * not written yet and stays refused too: a copy of the book always carries its version.
     */
    internal fun canOpen(version: Int): Boolean = version in 1..com.innovation313.roshankhata.data.KHATA_DB_VERSION

    /** The file's `PRAGMA user_version`, or -1 when it cannot be read. */
    private fun userVersionOf(file: File): Int = try {
        android.database.sqlite.SQLiteDatabase.openDatabase(
            file.absolutePath, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY, KEEP_ON_ERROR
        ).use { db -> db.version }
    } catch (e: Exception) {
        -1
    }

    /** Is this file a database SQLite is willing to vouch for? */
    private fun isHealthy(file: File): Boolean = try {
        android.database.sqlite.SQLiteDatabase.openDatabase(
            file.absolutePath, null,
            android.database.sqlite.SQLiteDatabase.OPEN_READONLY, KEEP_ON_ERROR
        ).use { db ->
            db.rawQuery("PRAGMA integrity_check", null).use { c ->
                c.moveToFirst() && c.getString(0).equals("ok", ignoreCase = true)
            }
        }
    } catch (e: Exception) {
        false
    }

    /** When the daily check last found this shop's book damaged and has not passed since; 0 when it is well. */
    fun unhealthySince(context: Context): Long {
        val business = Businesses.active(context)
        return (context.applicationContext ?: context).getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong("copy_unhealthy" + (if (business.id == 1L) "" else "_b${business.id}"), 0L)
    }

    private var afterSaleJob: kotlinx.coroutines.Job? = null
    @Volatile private var lastAfterSaleCopy = 0L
    private const val AFTER_SALE_GAP_MS = 30 * 60_000L

    /**
     * After a sale, a return or a void (21 Oct 2026): today's copy written
     * again a minute after the last of them — a burst of tickets is one copy,
     * each new one restarting the minute. The same checks as the day's first
     * copy ([maybeToday]): the book folded whole, checked, written beside.
     */
    fun afterSale(context: Context) {
        val app = context.applicationContext
        // The shop the sale was made in (23 Oct 2026, the review): a switch within the minute wrote the
        // NEW shop's copy instead. A switch refreshes the shop it leaves first ([beforeLeaving]), so a
        // copy still waiting for another shop has nothing left to do.
        val businessId = Businesses.active(app).id
        synchronized(this) {
            afterSaleJob?.cancel()
            afterSaleJob = AppScope.launch {
                // At most one rewrite in 30 minutes (8 Nov 2026 review, L143): a 200 MB book was folded, checked and
                // copied under the write lock after every busy minute. A sale inside the window waits for it.
                val wait = (lastAfterSaleCopy + AFTER_SALE_GAP_MS - System.currentTimeMillis()).coerceAtLeast(60_000L)
                kotlinx.coroutines.delay(wait)
                if (Businesses.active(app).id == businessId) { refreshToday(app); lastAfterSaleCopy = System.currentTimeMillis() }
            }
        }
    }

    /**
     * The open shop is about to be left (a business switch, 23 Oct 2026, the review): its copy of
     * today is written again now, while it is still the open book, so the day's work done before the
     * switch is in a daily copy and not only in the file. Off the main thread.
     */
    fun beforeLeaving(context: Context) {
        synchronized(this) { afterSaleJob?.cancel(); afterSaleJob = null }
        refreshToday(context.applicationContext)
    }

    /** The daily copies' own small file: how many entries each holds ([CopyRules.readCounts]). */
    private fun countsFile(dir: File, businessId: Long) = File(dir, "entries" + Businesses.suffixFor(businessId) + ".mark")

    /** The live entries in the copy [file]; 0 when it cannot be read. */
    private fun entriesOf(file: File): Int = try {
        android.database.sqlite.SQLiteDatabase.openDatabase(file.absolutePath, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY, KEEP_ON_ERROR).use { db ->
            db.rawQuery("SELECT COUNT(*) FROM transactions WHERE isDeleted = 0", null).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
        }
    } catch (_: Exception) { 0 }

    /** Today's copy, written again whatever the day marker says. */
    fun refreshToday(context: Context) {
        val business = Businesses.active(context)
        val dayKey = if (business.id == 1L) KEY_DAY else "${KEY_DAY}_b${business.id}"
        (context.applicationContext ?: context).getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(dayKey).commit()
        maybeToday(context)
    }

    /** Once per calendar day per business, from a background thread. Cheap every other call. */
    fun maybeToday(context: Context) {
        // Resolve the business ONCE and use it for the day-marker, the file,
        // and the rotation below — the three must always agree on whose
        // ledger this is.
        val business = Businesses.active(context)
        // Business 1 keeps the pre-multi-business key and file names, so an
        // update to this version neither re-snapshots a day it already
        // covered nor orphans the snapshots it already made.
        val dayKey = if (business.id == 1L) KEY_DAY else "${KEY_DAY}_b${business.id}"
        val prefix = if (business.id == 1L) "khata-" else "khata-b${business.id}-"

        val prefs = (context.applicationContext ?: context).getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val today = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.ENGLISH).format(java.util.Date())
        if (prefs.getString(dayKey, null) == today) return

        var made = false
        try {
            val database = KhataDatabase.get(context)
            val db = database.openHelper.writableDatabase

            // Health gate. "ok" or no snapshot today.
            val healthy = db.query("PRAGMA integrity_check").use {
                it.moveToFirst() && it.getString(0).equals("ok", ignoreCase = true)
            }
            // Said, not silent (8 Nov 2026 review, M85): daily copies stop while the book fails its check, and the
            // bell tells the owner (HomeAlerts) until a check passes again.
            val unhealthyKey = "copy_unhealthy" + (if (business.id == 1L) "" else "_b${business.id}")
            if (!healthy) { prefs.edit().putLong(unhealthyKey, System.currentTimeMillis()).apply(); return }
            if (prefs.contains(unhealthyKey)) prefs.edit().remove(unhealthyKey).apply()

            // Copy the file the checked database is actually open on — asked
            // of the connection itself, not re-derived, so the integrity
            // check and the copy can never disagree about which file they
            // mean.
            val sourceName = database.openHelper.databaseName ?: business.file
            val source = context.getDatabasePath(sourceName)
            if (!source.exists()) return

            val dir = File(context.filesDir, "snapshots").apply { mkdirs() }
            val target = File(dir, "$prefix$today.db")
            // Written whole and checked, then renamed — a crash mid-copy leaves a .tmp to
            // ignore, never a half-file that looks like a snapshot. One that could not be made is said in the bell from
            // the first day on (22 Dec 2026, D-10): it was tried and dropped every day without a word.
            if (!copyWhole(database, source, target)) {
                BackupMarks.copyFailed(context, business.id, whyNoCopy(source, dir))
                return
            }
            made = true
            BackupMarks.copyMade(context, business.id)
            // Only for the shop that is still open: its details are read as the open shop's.
            if (Businesses.active(context).id == business.id) CopyShop.keep(context, target)

            // Seven stay, the rest go — per business. Each business's
            // snapshots rotate among themselves only: Business 1's filter
            // must not match "khata-b2-…", and business N's prefix matches
            // nothing else, so no shop's insurance can delete another's.
            val own = Regex(
                if (business.id == 1L) "^khata-\\d{8}\\.db$"
                else "^khata-b${business.id}-\\d{8}\\.db$"
            )
            // A copy cut short leaves its log and index too (23 Oct 2026, review R104): "x.db.tmp-wal"
            // does not end in ".tmp". Nothing else in this folder has ".tmp" in its name.
            // Only one an hour old (24 Dec 2026, R3a-22): the copy a restore is keeping at this moment is a ".tmp" too.
            val now = System.currentTimeMillis()
            dir.listFiles { f -> (f.name.endsWith(".tmp") || f.name.endsWith(".tmp-wal") || f.name.endsWith(".tmp-shm")) && DeviceClock.elapsed(f.lastModified(), now) > 60 * 60_000L }
                ?.forEach { it.delete() }
            // Never rotate out the last good copies of a book that shrank to almost nothing (8 Nov 2026 review,
            // C3): while a copy here holds more than twice today's entries, up to KEEP_SHRUNK of them stay. Asked of the
            // copies themselves (24 Dec 2026, R3a-21): "the most this shop ever had" never came down, and a book the owner
            // had made smaller kept thirty copies for good.
            val byDay = dir.listFiles { f -> own.matches(f.name) }.orEmpty().associateBy { it.name.removeSuffix(".db").takeLast(8) }
            val entries = db.query("SELECT COUNT(*) FROM transactions WHERE isDeleted = 0").use { if (it.moveToFirst()) it.getInt(0) else 0 }
            val mark = countsFile(dir, business.id)
            val known = runCatching { CopyRules.readCounts(mark.readText()) }.getOrDefault(emptyMap())
            val held = LinkedHashMap<String, Int>()
            for (f in byDay.values) held[f.name] = if (f.name == target.name) entries else known[f.name] ?: (if (byDay.size > KEEP) entriesOf(f) else continue)
            if (held != known) runCatching { mark.writeText(CopyRules.writeCounts(held)) }
            val shrunk = CopyRules.keep(entries, held.values, KEEP) != KEEP
            // Today's own copy never goes, and none goes while the clock is behind the book (22 Dec 2026, H3-02): by its
            // name the copy just written was the oldest, and was deleted as soon as it was made.
            val newest = db.query("SELECT COALESCE(MAX(timestamp), 0) FROM transactions").use { if (it.moveToFirst()) it.getLong(0) else 0L }
            DeviceClock.copiesToDrop(
                byDay.keys.toList(), today, if (shrunk) KEEP_SHRUNK else KEEP, DeviceClock.isBehind(System.currentTimeMillis(), newest)
            ).forEach { byDay[it]?.delete() }
            CopyShop.sweep(dir)

            prefs.edit().putString(dayKey, today).apply()
        } catch (_: Exception) {
            // Insurance must never become the accident: whatever went wrong,
            // the app carries on and tries again the next time it is asked, and the bell says so meanwhile.
            if (!made) runCatching { BackupMarks.copyFailed(context, business.id, BackupMarks.WHY_OTHER) }
        }
    }

    /** Why a copy of [source] could not be written into [dir]: no room for it (with a little to spare), or anything else. */
    private fun whyNoCopy(source: File, dir: File): String =
        if (dir.usableSpace < source.length() + File(source.path + "-wal").length() + 5L * 1024 * 1024) BackupMarks.WHY_SPACE
        else BackupMarks.WHY_OTHER
}
