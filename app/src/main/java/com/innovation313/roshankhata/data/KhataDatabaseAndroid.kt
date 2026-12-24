package com.innovation313.roshankhata.data

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.launch

/*
 * Opening the ledger on Android (KMP Phase 3, 18 Oct). The database class
 * itself (tables, DAO) is in the shared module; how Android opens it - the
 * active shop's file, the 31 migrations, the unit clean-up on open, the
 * read-only copy on a helper's phone - stays here. Called exactly as before:
 * KhataDatabase.get(context), openOther(...), closeActive().
 */

/** The one open instance, and which shop's file it was opened for. Guarded by its own lock. */
private object KhataDatabaseHolder {
    @Volatile
    var instance: KhataDatabase? = null

    @Volatile
    var instanceFile: String? = null

    /**
     * How many threads are doing slow work under this lock right now (2 Dec 2026, the C2 follow-up): a daily-copy
     * restore's whole swap ([whileClosed]) or a missing book being rebuilt from a daily copy ([get]). A [get] that finds
     * the book closed meanwhile waits on the lock for all of it, so a screen asks [mayWait] first and awaits [opened]
     * instead of calling [get] on the main thread. Bookkeeping only: it decides nothing about the files.
     */
    val slow = java.util.concurrent.atomic.AtomicInteger(0)

    /** Whether the last book [get] rebuilt in this process was rebuilt on the main thread; null: none rebuilt. */
    @Volatile
    var rebuiltOnMain: Boolean? = null
}

fun KhataDatabase.Companion.get(context: Context): KhataDatabase {
    // The check-and-balance for multi-business lives on this line and
    // nowhere else: every caller in the app reaches the database
    // through get(), and get() will not return an instance unless it
    // was opened for the file the ACTIVE business owns. A stale
    // instance — one still pointing at another shop's ledger after a
    // switch — cannot leave this method.
    val file = Businesses.activeDbFile(context)
    KhataDatabaseHolder.instance?.let { if (KhataDatabaseHolder.instanceFile == file) return it }
    return synchronized(KhataDatabaseHolder) {
        val current = KhataDatabaseHolder.instance
        if (current != null && KhataDatabaseHolder.instanceFile == file) current
        else {
            // A different business is active than the one this
            // instance was opened for (or nothing is open yet).
            // Close before opening: two live handles would let a
            // write race a switch.
            current?.close()
            val live = context.applicationContext.getDatabasePath(file)
            // A book that is not on the disk may be rebuilt just below from a whole daily copy: seconds on a big
            // book, counted as slow work while it runs (mayWait), so the screens await it off the main thread.
            val missing = !live.isFile || BookRecovery.mayRebuild(context, file)
            if (missing) KhataDatabaseHolder.slow.incrementAndGet()
            try {
                // A book SQLite called corrupt was kept aside (BookRecovery): rebuilt from the newest whole daily
                // copy before Room opens the file, never opened empty without a word (8 Nov 2026 review, C3).
                // A daily-copy restore killed between moving the log aside and the rename (BC-245): the log goes back
                // before Room opens the book, never while it is open.
                runCatching { SnapshotSwap.recover(live) }
                BookRecovery.recoverIfNeeded(context.applicationContext, file)
            } finally {
                if (missing) KhataDatabaseHolder.slow.decrementAndGet()
            }
            if (missing && live.isFile) {
                KhataDatabaseHolder.rebuiltOnMain = android.os.Looper.myLooper() == android.os.Looper.getMainLooper()
            }
            // The instance this build makes, for the corruption callback below to close (21 Dec 2026 review, M3).
            val built = java.util.concurrent.atomic.AtomicReference<KhataDatabase?>(null)
            Room.databaseBuilder(
                context.applicationContext,
                KhataDatabase::class.java,
                file
            )
            // Corruption keeps the file (BookRecovery), where the framework's callback deletes it.
            .openHelperFactory(BookRecovery.SafeFactory(context.applicationContext, onMovedAside = {
                // The open book is gone from its path: the next get() opens (and, if need be, rebuilds) a fresh one.
                KhataDatabaseHolder.instance = null
                KhataDatabaseHolder.instanceFile = null
                // That next get() is made now, off the main thread (2 Dec 2026, the C2 follow-up): the rebuild folds a
                // whole daily copy, and left to whichever caller came first it could be a screen on the main thread.
                // Nothing is rebuilt inside this callback itself (SQLite is mid-error here): it only starts the job.
                KhataDatabase.openInBackground(context.applicationContext)
                // The old instance is closed (21 Dec 2026 review, M3, BC-1573): it stayed open on the renamed file, and a
                // screen's lazy dao could still write there. Its helper already refuses every use (BookRecovery.MovedAside);
                // the close lets the SQLite handles on the kept file go. Off the main thread and after this callback has
                // returned, never inside SQLite's error callback itself.
                val old = built.getAndSet(null)
                if (old != null) AppScope.launch(kotlinx.coroutines.Dispatchers.IO) { runCatching { old.close() } }
            }))
            // Real migrations, not a destructive rebuild.
            //
            // This database holds a shopkeeper's entire book of debts.
            // An app update must never be the thing that destroys it —
            // so every schema step from v1 onwards is written out and
            // registered here.
            //
            // Note what is deliberately NOT called:
            // fallbackToDestructiveMigration(). If a future version bump
            // ever arrives without its migration, the app will crash on
            // open rather than silently wipe the ledger. A crash is
            // reported and fixed; a silent wipe is discovered by a
            // shopkeeper who has lost a year of records and has no idea
            // why. Loud failure is the kinder failure.
            .addMigrations(*ALL_MIGRATIONS)
            // Units typed by hand as one of the app's own words for
            // a unit become that unit's saved key (see UnitWords).
            // Data only, no schema: a few UPDATEs that match nothing
            // in a book already in order, and can never stop it
            // opening.
            .addCallback(object : RoomDatabase.Callback() {
                override fun onOpen(db: SupportSQLiteDatabase) {
                    UnitWords.normalizeStored(db)
                    PointerMend.mendOnOpen(db)
                    // This book's letter in document numbers while it syncs live (NumberMark), read as it opens:
                    // a business switch never keeps the last book's letter.
                    NumberMark.mark = liveMarkOf(db, LiveRunner.install(context.applicationContext))
                }
            })
            .build()
            .also {
                built.set(it)
                if (file == ViewerMode.VIEWER_FILE) it.viewer = ViewerDao(it.ledgerDao())
                KhataDatabaseHolder.instance = it
                KhataDatabaseHolder.instanceFile = file
            }
        }
    }
}

/** Whether [db] is still the open book: false once a restore, a switch or an erase closed it (a round then stops). */
fun KhataDatabase.Companion.isOpen(db: KhataDatabase): Boolean = KhataDatabaseHolder.instance === db

/**
 * The active shop's book when it is open now ([get]'s quick path), else null. Never waits, never opens a file and
 * never builds an instance.
 */
fun KhataDatabase.Companion.openNow(context: Context): KhataDatabase? {
    val db = KhataDatabaseHolder.instance ?: return null
    return if (KhataDatabaseHolder.instanceFile == Businesses.activeDbFile(context)) db else null
}

/**
 * Whether a [get] now could wait (2 Dec 2026, the C2 follow-up): the book is not open and either slow work holds its
 * lock (a daily-copy restore's swap, a rebuild) or its file is not on the disk (a book set aside as damaged and not
 * rebuilt yet; a new shop's book, which only takes a moment). False whenever the book is open: then [get] returns at
 * once. A screen on the main thread that sees true awaits [opened] before anything of it reaches [get].
 */
fun KhataDatabase.Companion.mayWait(context: Context): Boolean {
    if (openNow(context) != null) return false
    if (KhataDatabaseHolder.slow.get() > 0) return true
    val file = Businesses.activeDbFile(context)
    return !context.applicationContext.getDatabasePath(file).isFile || BookRecovery.mayRebuild(context, file)
}

/**
 * The book for a coroutine on the main thread (2 Dec 2026, the C2 follow-up): the open one at once, else [get] on
 * Dispatchers.IO, so the main thread never waits on the book's lock for a restore's swap or a rebuild. The same book
 * [get] gives (opened only after the swap or rebuild is done), never another file and never an empty one in its place.
 */
suspend fun KhataDatabase.Companion.opened(context: Context): KhataDatabase =
    openNow(context) ?: kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { get(context) }

/**
 * [get] on the app's own scope, on Dispatchers.IO, now: a book to be rebuilt is rebuilt there instead of by the next
 * caller (who may be a screen on the main thread). Builds the instance only; Room opens the file on its first query.
 */
fun KhataDatabase.Companion.openInBackground(context: Context) {
    val app = context.applicationContext
    AppScope.launch(kotlinx.coroutines.Dispatchers.IO) { runCatching { get(app) } }
}

/**
 * At the app's start (RoshanKhataApp): a book that is not on the disk — one set aside as damaged and waiting to be
 * rebuilt from a daily copy, or a new shop's — is prepared off the main thread before a screen asks for it. The file is
 * looked at on IO too; a book already there is left for the first screen's quick [get].
 */
fun KhataDatabase.Companion.prepareInBackground(context: Context) {
    val app = context.applicationContext
    AppScope.launch(kotlinx.coroutines.Dispatchers.IO) {
        runCatching { if (!app.getDatabasePath(Businesses.activeDbFile(app)).isFile) get(app) }
    }
}

/** Whether the last book [get] rebuilt in this process was rebuilt on the main thread; null when none was (tests). */
fun KhataDatabase.Companion.lastRebuildOnMain(): Boolean? = KhataDatabaseHolder.rebuiltOnMain

/**
 * A SEPARATE, short-lived handle on ANOTHER business's file — never
 * the singleton, and never the active business.
 *
 * [get] keeps exactly one instance, and opening a second business
 * through it would close the one the open screens are using. That is
 * why the daily reminder sweep could only ever see the shop that
 * happened to be open, and a cheque due in a closed shop passed in
 * silence. This gives a background job its own handle instead: it
 * reads, it closes, and KhataDatabaseHolder.instance is never touched.
 *
 * Two live handles on ONE file would let a write race a switch, so
 * this refuses the active file outright rather than trusting callers.
 * Returns null when the business has no database file yet (created
 * but never written to) — a reader must not bring a file into
 * existence. The caller MUST close what it receives.
 */
fun KhataDatabase.Companion.openOther(context: Context, business: Businesses.Business): KhataDatabase? {
    val app = context.applicationContext
    if (business.file == Businesses.activeDbFile(app)) return null
    if (!app.getDatabasePath(business.file).exists()) return null
    return Room.databaseBuilder(app, KhataDatabase::class.java, business.file)
        .openHelperFactory(BookRecovery.SafeFactory(app))
        .addMigrations(*ALL_MIGRATIONS)
        .build()
}

/**
 * Called by [Businesses.switchTo] after the active business changes.
 * The next [get] opens the newly active business's own file.
 */
fun KhataDatabase.Companion.closeActive() {
    synchronized(KhataDatabaseHolder) {
        KhataDatabaseHolder.instance?.close()
        KhataDatabaseHolder.instance = null
        KhataDatabaseHolder.instanceFile = null
    }
    // Another book is about to be opened (a business switch, a restore, the viewer's copy):
    // a sign-in belongs to the book it was made in.
    Access.signOut()
}

/**
 * [swap] with the book closed and nobody able to open it until [swap] is
 * done: a file put back, or every file erased (22 Oct 2026, the review). The
 * live sync loop opens the book every few seconds; landing between the close
 * and the swap, it held the old file open, and every screen after the restore
 * read and wrote a file that was no longer there. [get] waits on the same
 * lock. [swap] must not call [get] itself. While [swap] runs it is counted as slow work ([mayWait]): a screen then
 * awaits [opened] off the main thread instead of waiting here on it (2 Dec 2026, the C2 follow-up).
 */
fun <T> KhataDatabase.Companion.whileClosed(swap: () -> T): T {
    val result = synchronized(KhataDatabaseHolder) {
        KhataDatabaseHolder.instance?.close()
        KhataDatabaseHolder.instance = null
        KhataDatabaseHolder.instanceFile = null
        KhataDatabaseHolder.slow.incrementAndGet()
        try {
            swap()
        } finally {
            KhataDatabaseHolder.slow.decrementAndGet()
        }
    }
    Access.signOut()
    return result
}

/**
 * The open book's letter in document numbers ([NumberMark]): its sync_meta's
 * mark while live sync is on and the book is this phone's own (not a file from
 * another device), else null. Read straight from the file as it opens.
 */
internal fun liveMarkOf(db: SupportSQLiteDatabase, install: String): String? = runCatching {
    val hasMeta = db.query("SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'sync_meta'").use { it.moveToFirst() }
    if (!hasMeta) return@runCatching null
    fun meta(k: String): String? = db.query("SELECT v FROM sync_meta WHERE k = ?", arrayOf<Any?>(k)).use { c ->
        if (c.moveToFirst() && !c.isNull(0)) c.getString(0) else null
    }
    if (meta("on") == "1" && meta("install") == install) meta("mark") else null
}.getOrNull()
