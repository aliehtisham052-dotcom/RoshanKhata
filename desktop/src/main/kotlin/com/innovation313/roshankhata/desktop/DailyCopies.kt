package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.rememberDialogState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.data.BackupCodec
import com.innovation313.roshankhata.data.BackupSeal
import com.innovation313.roshankhata.data.CopyRules
import com.innovation313.roshankhata.data.DeviceClock
import com.innovation313.roshankhata.data.FileShopSettings
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.dotted
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Daily copies on the computer (KMP Phase 7bb), the phone's Snapshots: the
 * open business's book copied once a day, the last seven kept, each copy
 * read back and checked before it counts. Written in the backup format
 * (BackupCodec), so a copy is also a file the phone can restore.
 *
 * Which copies are kept is decided by the DAY IN THEIR NAME, not by the
 * file's time (21 Oct 2026). A laptop whose clock fell back to 2015 (a dead
 * CMOS battery) gave every new copy a 2015 file time, so the rotation took
 * the copy it had just written for the oldest and deleted it at once — the
 * backups stopped and nothing said so. Now the copy just written is never
 * the one deleted, and while the clock reads earlier than the newest copy's
 * day nothing is deleted at all ([clockBehind]). The day copies and the
 * safety copies taken before a restore or a merge are kept apart, so a busy
 * day of restores cannot push the week's copies out.
 */
object DailyCopies {
    private const val KEEP = 7
    /** Copies with a label (before-restore, before-merge): the newest few. */
    private const val KEEP_LABELLED = 5
    private const val DAY_MS = 24L * 60 * 60 * 1000

    /**
     * One copy at a time in a folder (the hourly one, the after-sale one, the closing one), each folder on its own
     * (22 Dec 2026, the audit): one lock for all of them meant a stick or a shared folder that stopped answering held
     * this computer's own copies, and the copy a restore must keep first, for ever.
     */
    private val writing = java.util.concurrent.ConcurrentHashMap<String, kotlinx.coroutines.sync.Mutex>()
    private fun lockOf(dir: File) = writing.getOrPut(keyOf(dir)) { kotlinx.coroutines.sync.Mutex() }
    private fun keyOf(dir: File) = dir.absoluteFile.normalize().path

    /** How long the outside folder may take over one copy before the app stops waiting for it. */
    private const val OUTSIDE_MS = 10L * 60 * 1000

    /** The folders whose last piece of work has not come back yet: nothing more is sent to one until it does. */
    private val stuck = java.util.concurrent.ConcurrentHashMap<String, Thread>()

    /**
     * [work] on [dir]'s files. With no [deadlineMs], here. With one, on a daemon thread the caller stops waiting for at
     * its deadline, or when it is cancelled (the app closing): a blocked read cannot be interrupted, but it holds neither
     * this coroutine nor the app's exit. Null: it did not come back in time, or an earlier piece of work there still has not.
     */
    internal suspend fun <T : Any> onFolder(dir: File, deadlineMs: Long?, work: () -> T): T? {
        if (deadlineMs == null) return work()
        val key = keyOf(dir)
        if (stuck[key]?.isAlive == true) return null
        val answer = kotlinx.coroutines.CompletableDeferred<Result<T>>()
        val thread = Thread({
            try { answer.complete(runCatching(work)) } finally { stuck.remove(key, Thread.currentThread()) }
        }, "copy-outside").apply { isDaemon = true }
        stuck[key] = thread
        thread.start()
        return kotlinx.coroutines.withTimeoutOrNull(deadlineMs) { answer.await() }?.getOrThrow()
    }

    // ---- When a shop's own copies stop being made (RK-022, RK-023) ----

    private const val FAILED_FILE = "copy-failed.mark"
    /** The marks of folders where even the small file could not be written (the disk full, the folder gone). */
    private val failedHere = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, String>>()

    /**
     * Since when [dir]'s own daily copy cannot be made, and the word of why ([W.copy_failed_space] or
     * [W.copy_failed_other]); null once a copy was made again. The bell says it: the copies used to stop without a word.
     * Reads a small file, so never on the window's thread.
     */
    fun copyFailedSince(dir: File): Pair<Long, String>? = failedHere[keyOf(dir)] ?: runCatching {
        val (at, why) = File(dir, FAILED_FILE).takeIf { it.isFile }?.readText()?.trim()?.split(' ', limit = 2) ?: return null
        at.toLong() to (if (why == W.copy_failed_space) W.copy_failed_space else W.copy_failed_other)
    }.getOrNull()

    /** The day it began is kept while it goes on failing; the reason is the newest. */
    private fun markFailed(dir: File, now: Long, why: String) {
        val mark = (copyFailedSince(dir)?.first ?: now) to why
        failedHere[keyOf(dir)] = mark
        runCatching { File(dir, FAILED_FILE).writeText("${mark.first} ${mark.second}") }
    }

    private fun clearFailed(dir: File) {
        failedHere.remove(keyOf(dir))
        runCatching { File(dir, FAILED_FILE).delete() }
    }

    /** Why a copy of about [bytes] could not be made in [dir]: no room there or where it is first written, or something else. */
    internal fun whyFailed(dir: File, bytes: Long, e: Throwable?): String {
        val said = generateSequence(e) { it.cause }.take(5).mapNotNull { it.message }.joinToString(" ").lowercase(Locale.ROOT)
        val full = "no space left" in said || "not enough space" in said || "disk full" in said
        val room = maxOf(bytes, 1L shl 20)
        fun short(d: File) = d.isDirectory && d.usableSpace < room
        return if (full || short(dir) || short(File(System.getProperty("java.io.tmpdir")))) W.copy_failed_space else W.copy_failed_other
    }

    fun dir(home: File, businessId: Long) = File(home, "daily/b$businessId")

    /**
     * The owner's second place (Phase 9c): a USB stick or the Google Drive
     * folder. Each business gets its own folder there, and each computer its
     * own, named so a person browsing the stick knows what it is:
     * "Business-1 (SHOP-PC)". Today's copy there is rewritten when the app
     * opens and when it closes, so the day's last work leaves the computer too.
     *
     * The computer's name since 22 Oct 2026 (the review): a shop computer and
     * a home computer sharing one Google Drive folder both wrote
     * Business-1/<day>.txt, each over the other's, and a damaged book could be
     * rebuilt from the other computer's book. Copies an older version left in
     * "Business-1" stay there, for a restore by hand.
     */
    fun outside(folder: File, businessId: Long, computer: String = computerName()) =
        File(folder, "RoshanKhata-Backup/Business-$businessId ($computer)")

    /** This computer's name as Windows gives it (letters, digits, - and _ only); "computer" where there is none. */
    fun computerName(): String =
        System.getenv("COMPUTERNAME").orEmpty().filter { it.isLetterOrDigit() || it == '-' || it == '_' }.take(40).ifEmpty { "computer" }

    /** The day a copy is of, from its name (yyyy-MM-dd…), or "" for a name that has none. */
    fun dayOf(f: File): String = f.name.take(10).takeIf { Regex("""\d{4}-\d{2}-\d{2}""").matches(it) }.orEmpty()

    private fun isLabelled(f: File) = f.name.length > "yyyy-MM-dd.txt".length

    /** What a copy is: a day's own, or one kept before a restore or a merge (its label in the name). */
    enum class Kind { DAY, BEFORE_RESTORE, BEFORE_MERGE }

    /** A copy's kind from its name ("<day>-before-restore-<ms>.txt", "<day>-before-merge-<ms>.txt"). */
    fun kindOf(f: File): Kind = when {
        f.name.drop(10).startsWith("-before-restore") -> Kind.BEFORE_RESTORE
        f.name.drop(10).startsWith("-before-merge") -> Kind.BEFORE_MERGE
        else -> Kind.DAY
    }

    /** The day a copy is OF, at its first moment, from its name; null for a name that has none. */
    fun dayStart(f: File): Long? = dayOf(f).takeIf { it.isNotEmpty() }?.let { d ->
        runCatching { java.time.LocalDate.parse(d).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() }.getOrNull()
    }

    /**
     * When a copy was made, where it can be told: the moment in a safety copy's own name, else the file's time while it
     * falls on the copy's day. A cloud folder that synced the file again gives it today's time, and the warning before a
     * restore then named the wrong day (22 Dec 2026, the audit).
     */
    fun madeAt(f: File): Long? {
        val day = dayStart(f) ?: return f.lastModified().takeIf { it > 0L }
        val named = f.name.removeSuffix(".txt").substringAfterLast('-').toLongOrNull()?.takeIf { isLabelled(f) }
        return listOfNotNull(named, f.lastModified()).firstOrNull { com.innovation313.roshankhata.data.DayMath.startOfDay(it) == day }
    }

    // Within a day by when each was made ([CopyRules.madeAt]'s rule, the phone's too): the file's time, unless a cloud folder
    // gave it another day's; then it is the day's first moment, behind a copy whose own name carries its time (R3a-19).
    private val byNewest: Comparator<File> =
        compareByDescending<File> { dayOf(it) }.thenByDescending { madeAt(it) ?: dayStart(it) ?: it.lastModified() }

    /** The copies in [dir], newest day first (by name, then by when it was made within a day). */
    fun list(dir: File): List<File> =
        dir.listFiles { f -> f.isFile && f.name.endsWith(".txt") }?.sortedWith(byNewest) ?: emptyList()

    /** The newest copy across [dirs]. */
    fun newestFirst(dirs: List<File>): List<File> = dirs.flatMap { list(it) }.sortedWith(byNewest)

    /**
     * The copies of [dirs] in the order a damaged book is rebuilt from ([DeviceClock.rebuildOrder], the phone's rule): those
     * dated up to today, newest first, then those a clock running ahead dated in the future, by the newest entry each really
     * holds ([newestEntryOf]). By its name alone such a copy stood first for months, and the book was rebuilt from it with
     * every newer day beside it (22 Dec 2026, the audit, H3-01).
     */
    fun rebuildOrder(dirs: List<File>, now: Long = System.currentTimeMillis(), newestEntryOf: (File) -> Long): List<File> =
        DeviceClock.rebuildOrder(newestFirst(dirs), clockDay(dayText(now)), { clockDay(dayOf(it)) }, newestEntryOf)

    /** A copy's day as [DeviceClock] compares them: "yyyyMMdd". */
    private fun clockDay(day: String) = day.replace("-", "")

    private fun dayText(now: Long) = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date(now))

    /**
     * True when this computer's clock reads a day earlier than the newest copy
     * in [dir] was made for: the clock went back. Copies are still written,
     * but none is deleted until the clock is right again. With the book's own [newestEntry] known it goes by that
     * ([DeviceClock.isBehind]): one copy dated in the future says nothing of the clock today.
     */
    fun clockBehind(dir: File, now: Long = System.currentTimeMillis(), newestEntry: Long = 0L): Boolean {
        if (newestEntry > 0L) return DeviceClock.isBehind(now, newestEntry)
        val newest = list(dir).map { dayOf(it) }.filter { it.isNotEmpty() }.maxOrNull() ?: return false
        return newest > dayText(now)
    }

    /**
     * Today's copy (or a labelled one): written to a temporary file, read back
     * whole, and only then given its name. A copy that does not read back is
     * thrown away, never kept as if it were good. Returns the copy that is now
     * on disk — or null when none could be made, which a restore or a merge
     * takes as "stop" (the book is only replaced once it is safely kept).
     * Without [refresh], an existing copy of today is left as it is and returned.
     */
    suspend fun makeToday(
        dao: KhataDao,
        settings: FileShopSettings,
        dir: File,
        label: String? = null,
        refresh: Boolean = false,
        now: Long = System.currentTimeMillis(),
        /** Locks the copy with the owner's backup password ([BackupSeal]); null writes it plain as always. */
        password: String? = null,
        /** Shown before the password is asked, when this copy is locked ([BackupSeal.cleanHint]); null for none. */
        hint: String? = null,
        /** The outside folder's: how long it may take ([onFolder]); null for this computer's own folder. */
        deadlineMs: Long? = null
    ): File? = withContext(Dispatchers.IO) {
        lockOf(dir).withLock {
            val day = dayText(now)
            val name = if (label == null) "$day.txt" else "$day-$label.txt"
            val target = File(dir, name)
            // This shop's own day copy tells the bell when it cannot be made; the page says an outside folder is out of reach.
            val own = deadlineMs == null && label == null
            var bytes = 0L
            var local: File? = null
            try {
                val there = onFolder(dir, deadlineMs) {
                    dir.mkdirs()
                    if (label == null && target.isFile && !refresh) true
                    else {
                        // Leftovers of a copy cut short (a power cut) go first; a fresh name for this one.
                        dir.listFiles { f -> f.name.endsWith(".tmp") && now - f.lastModified() > DAY_MS }?.forEach { it.delete() }
                        false
                    }
                } ?: return@withLock null
                if (there) return@withLock target
                // Written and read back on this computer's own disk first, and only then copied out
                // (22 Oct 2026, the review): written straight to a USB stick or the Google Drive folder,
                // the copy held the book's transaction for as long as the stick took, and a sale at
                // the counter waited for it. What reaches the folder is read back too.
                val written = File.createTempFile("rk-copy-", ".tmp").also { local = it }
                // Read back with the password it was locked with, if any: a copy that does not open with it is no copy.
                val opens = listOfNotNull(password)
                BackupSeal.writer(written.outputStream(), password, hint = hint).use {
                    BackupCodec.exportTo(dao, settings.businessName(), BackupCodec.profileToJson(settings), it)
                }
                bytes = written.length()
                val newestEntry = runCatching { dao.lastEntryActivity() }.getOrDefault(0L)
                check(BackupCodec.parseFile(written, opens).first is BackupCodec.ImportResult.Ok) { "The copy did not read back" }
                onFolder(dir, deadlineMs) { keep(written, dir, target, opens, label, now, newestEntry); true } ?: return@withLock null
                if (deadlineMs == null) clearFailed(dir)
                target
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                DeskKit.note("Daily copy", e)
                if (own) markFailed(dir, now, whyFailed(dir, bytes, e))
                null
            } finally {
                // A folder that never answered may still be reading it: then it goes with that thread ([keep]).
                local?.delete()
            }
        }
    }

    /** [local] copied into [dir] as [target], read back there and only then given its name; then the old copies go. */
    private fun keep(local: File, dir: File, target: File, opens: List<String>, label: String?, now: Long, newestEntry: Long) {
        val tmp = File(dir, "${target.name}.${System.nanoTime()}.tmp")
        var entries = 0
        try {
            java.nio.file.Files.copy(local.toPath(), tmp.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            val (read, book) = BackupCodec.parseFile(tmp, opens)
            check(tmp.length() == local.length() && read is BackupCodec.ImportResult.Ok) { "The copy did not read back" }
            entries = book?.entryCount ?: 0
            java.nio.file.Files.move(tmp.toPath(), target.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        } finally {
            tmp.delete()
            local.delete()
        }
        // The week's copies, and a few safety copies: the newest by their day. Never the
        // copy just written, and nothing at all while the clock reads behind the copies.
        val behind = clockBehind(dir, now, newestEntry)
        val (labelled, days) = list(dir).partition { isLabelled(it) }
        fun toGo(keep: Int) = DeviceClock.copiesToDrop(days.map { clockDay(dayOf(it)) }.filter { it.isNotEmpty() }.distinct(), clockDay(dayText(now)), keep, behind).toSet()
        val gone = toGo(KEEP).let { usual -> toGo(CopyRules.keep(entries, held(dir, days, target.takeIf { label == null }, entries, opens, look = usual.isNotEmpty()), KEEP)) }
        days.filter { it != target && clockDay(dayOf(it)) in gone }.forEach { it.delete() }
        if (!behind) labelled.filter { it != target }.drop(KEEP_LABELLED - (if (label != null) 1 else 0)).forEach { it.delete() }
    }

    private const val COUNTS = "entries.mark"

    /**
     * How many entries each day's copy in [dir] holds, kept in a small file beside them (24 Dec 2026, R3a-38): a book that was
     * lost and begun near empty was copied every day, and on the eighth the last good copy was gone, here and on the USB stick.
     * One not counted yet is opened once, and only when a copy is about to go ([look]).
     */
    private fun held(dir: File, days: List<File>, made: File?, entries: Int, opens: List<String>, look: Boolean): Collection<Int> {
        val mark = File(dir, COUNTS)
        val known = runCatching { CopyRules.readCounts(mark.readText()) }.getOrDefault(emptyMap())
        val now = LinkedHashMap<String, Int>()
        for (f in days) {
            val n = if (f == made) entries else known[f.name]
                ?: if (look) try { BackupCodec.parseFile(f, opens).second?.entryCount ?: 0 } catch (e: OutOfMemoryError) { null } else null
            if (n != null) now[f.name] = n
        }
        if (now != known) runCatching { mark.writeText(CopyRules.writeCounts(now)) }
        return now.values
    }

    private const val REBUILT = "rebuilt.mark"

    /** The book was damaged and rebuilt from a copy: remembered in [own], this computer's folder, past a restart ([setAsideNewer]). */
    fun bookRebuilt(own: File) { runCatching { own.mkdirs(); File(own, REBUILT).writeText("1") } }

    /**
     * The first copy to go to the outside folder [dir] after a rebuild (R6a-20, BC-3312): today's copy there may be the only
     * one of the book as it stood before the damage, and the older book was written over it. It is kept under a safety copy's
     * name, where Daily copies lists it; the mark goes once a copy of this book stands there (makeOutside). False: the folder did not answer, so nothing is written there now.
     */
    internal suspend fun setAsideNewer(dir: File, own: File, now: Long = System.currentTimeMillis()): Boolean = withContext(Dispatchers.IO) {
        val mark = File(own, REBUILT)
        if (!mark.isFile) return@withContext true
        try {
            lockOf(dir).withLock {
                onFolder(dir, OUTSIDE_MS) {
                    val today = File(dir, dayText(now) + ".txt")
                    if (today.isFile) java.nio.file.Files.move(today.toPath(), File(dir, dayText(now) + "-before-restore-$now.txt").toPath())
                    true
                }
            } ?: false
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) { DeskKit.note("Outside copy set aside", e); false }
    }

    /**
     * Today's copy in the owner's outside folder ([outside]: a USB stick, Google Drive for Desktop), rewritten: locked
     * with the backup password BY DEFAULT (D14, 25 Nov 2026; before it, only when one was set) — this copy leaves the
     * computer. A password set and unreadable writes nothing and returns null — never the book in plain: the folder's
     * newest copy then grows old and the week-old reminder says so. Protection on and no password set yet happens only
     * for a folder chosen before D14 (a new folder is kept only after [BackupPasswordPrompt.first] has asked): that copy
     * goes on plain, as it did, until the owner sets a password — stopping it would leave the shop with no outside copy
     * for days to protect a file that was already open; the password card says "set a password" meanwhile. The owner's
     * switch for files turns the lock off, then the copy is plain as before. The hint travels in the file's header.
     */
    suspend fun makeOutside(dao: KhataDao, settings: FileShopSettings, dir: File, own: File): File? {
        if (!setAsideNewer(dir, own)) return null
        return writeOutside(dao, settings, dir)?.also { File(own, REBUILT).delete() }
    }

    private suspend fun writeOutside(dao: KhataDao, settings: FileShopSettings, dir: File): File? {
        val plan = withContext(Dispatchers.IO) { DeskBackupPassword.plan(com.innovation313.roshankhata.data.BackupProtection.Way.OUTSIDE_FOLDER) }
        return when (plan) {
            com.innovation313.roshankhata.data.BackupProtection.Plan.Plain,
            com.innovation313.roshankhata.data.BackupProtection.Plan.NeedFirstPassword -> makeToday(dao, settings, dir, refresh = true, deadlineMs = OUTSIDE_MS)
            is com.innovation313.roshankhata.data.BackupProtection.Plan.Seal ->
                makeToday(dao, settings, dir, refresh = true, password = plan.password, hint = plan.hint, deadlineMs = OUTSIDE_MS)
            is com.innovation313.roshankhata.data.BackupProtection.Plan.Unavailable -> null
        }
    }
}

/** What the restore question knows of the copy it asks about (22 Dec 2026, the audit): Restore stood live while it was still being read. */
internal sealed interface CopyRead {
    data object Reading : CopyRead
    class Ready(val data: BackupCodec.ParsedBackup) : CopyRead
    class Refused(val why: BackupCodec.ImportResult.Failed) : CopyRead
}

/** Restore may be pressed: the copy is read, what it would take away is known, and the owner ticked when something is lost. */
internal fun mayRestore(read: CopyRead, loss: com.innovation313.roshankhata.data.RestoreCheck.Loss?, agreed: Boolean): Boolean =
    read is CopyRead.Ready && mayReplace(loss, agreed)

/**
 * A copy that was not taken, as a title and why. Only a file that could not be read is called damaged: a cancelled or a
 * wrong password said "That copy is damaged, try an earlier day", and a good backup could be thrown away for it.
 */
internal fun refusedCopy(words: com.innovation313.roshankhata.words.Words, failed: BackupCodec.ImportResult.Failed): Pair<String, String> {
    val not = words.text(W.restore_not_done)
    return when (failed.why) {
        BackupCodec.ImportResult.Why.UNREADABLE -> words.text(W.snapshot_unhealthy_title) to words.text(W.snapshot_unhealthy_body)
        BackupCodec.ImportResult.Why.CHANGED -> words.text(W.snapshot_unhealthy_title) to words.text(W.backup_err_changed)
        BackupCodec.ImportResult.Why.NOT_OURS -> not to words.text(W.backup_err_not_ours)
        BackupCodec.ImportResult.Why.TOO_NEW -> not to words.text(W.backup_err_too_new)
        BackupCodec.ImportResult.Why.INCOMPLETE -> not to words.text(W.backup_err_incomplete, failed.count)
        BackupCodec.ImportResult.Why.LOCKED -> not to words.text(W.backup_pw_ask_title)
        BackupCodec.ImportResult.Why.WRONG_PASSWORD -> not to words.text(W.backup_pw_give_up)
    }
}

/** The day a copy is of, as the owner reads it; a name with no day shows the file's own time. */
private fun copyDay(f: File): String = DailyCopies.dayStart(f)?.let { Format.dateOnly(it) } ?: Format.dateTime(f.lastModified())

@Composable
fun DailyCopiesPane(
    dao: KhataDao,
    settings: FileShopSettings,
    /** Where this business's signatures and reminder steps are kept ([BesideBook]). */
    home: File,
    businessId: Long,
    dir: File,
    outsideFolder: File?,
    outsideDir: File?,
    onFolder: (File?) -> Unit,
    /** The open book's sync door: a restore pauses its live sync, and ends it once the restore went through. */
    sync: com.innovation313.roshankhata.data.SyncSql? = null,
    /** The business's own words: each asked again once a copy replaced the book under them (BC-1062). */
    aliases: com.innovation313.roshankhata.data.AliasStore? = null,
    /** The book under the counter was replaced: its open bill goes ([CounterJournal.bookReplaced], BC-2203). */
    onBookReplaced: () -> Unit = {},
    onRestored: () -> Unit
) {
    val c = LocalRoshanColors.current
    val scope = rememberSaveScope()
    val words = com.innovation313.roshankhata.words.LocalWords.current
    var version by remember { mutableIntStateOf(0) }
    var load by remember { mutableStateOf<LoadState<List<File>>>(LoadState.Reading) }
    // Since when this computer's own copy cannot be made, and why (the bell says it too).
    var failing by remember { mutableStateOf<Pair<Long, String>?>(null) }
    // The chosen folder's own copies too (Marhala 4, part 9 — the audit: only this computer's were listed, so a
    // copy kept on the USB stick or in Drive could not be gone back to from here). Read when the page opens.
    var outside by remember { mutableStateOf<List<File>>(emptyList()) }
    var asking by remember { mutableStateOf<File?>(null) }
    var notice by remember { mutableStateOf<Pair<String, String>?>(null) }
    LaunchedEffect(version, outsideDir) {
        load = loadOrFail("Daily copies") { withContext(Dispatchers.IO) { DailyCopies.list(dir) } }
        failing = withContext(Dispatchers.IO) { DailyCopies.copyFailedSince(dir) }
        outside = withContext(Dispatchers.IO) { runCatching { outsideDir?.takeIf { it.isDirectory }?.let { DailyCopies.list(it) } }.getOrNull().orEmpty() }
    }
    val restoredTitle = word(W.snapshot_restored_title)
    val notDone = word(W.restore_not_done)
    val noDetails = word(W.restored_details_missing)
    val failed = word(W.snapshot_restore_failed)
    val keepFailed = word(W.restore_keep_failed)

    @Composable
    fun CopyRow(f: File) {
        Row(Modifier.fillMaxWidth().card().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                // A copy kept before a restore or a merge says so, as the phone's list (25 Oct 2026, the audit:
                // it read like any other day, and going back to it undid the restore unknowingly).
                // The day in its name, never the file's time: a cloud folder that syncs it again gives it today's.
                val at = copyDay(f)
                Text(
                    when (DailyCopies.kindOf(f)) {
                        DailyCopies.Kind.BEFORE_RESTORE -> word(W.snapshot_before_restore, at)
                        DailyCopies.Kind.BEFORE_MERGE -> word(W.snapshot_before_merge, at)
                        DailyCopies.Kind.DAY -> at
                    },
                    color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                )
                val made = remember(f) { DailyCopies.madeAt(f)?.let { com.innovation313.roshankhata.data.DateWords.format("h:mm a", it) } }
                Text(listOfNotNull(made, word(W.snapshot_size_kb, (f.length() / 1024).toInt())).dotted(), color = c.textMuted, fontSize = 12.sp)
            }
            FluentButton(word(W.snapshot_restore_action), { asking = f }, kind = ButtonKind.STANDARD)
        }
    }

    FluentPage(word(W.snapshots_title), word(W.snapshots_subtitle), scroll = false) {
        // One scroll for the page (22 Dec 2026, the audit): the two cards stood above the list and on a laptop left it
        // no room at all. The copies first, what is set less often after them.
        val copies = (load as? LoadState.Ready)?.value
        ListBox(modifier = Modifier.fillMaxWidth().weight(1f), spacing = 8) {
            item(key = "note") { Text(word(W.auto_backup_note), color = c.textMuted, fontSize = 13.sp) }
            failing?.let { (since, why) ->
                item(key = "failing") {
                    Column(Modifier.fillMaxWidth().background(Look.getTint, Look.card).padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(word(W.copy_failed_title, Format.dateOnly(since)), color = c.owedToMe, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(word(why), color = c.ink, fontSize = 13.sp)
                    }
                }
            }
            if (copies == null) item(key = "reading") { LoadBox(load, { version++ }) { } }
            else {
                if (outside.isNotEmpty()) item(key = "here") { CopiesHead(word(W.snapshots_here_pc)) }
                if (copies.isEmpty()) item(key = "none-here") {
                    Text(word(W.snapshots_empty), Modifier.padding(horizontal = 16.dp, vertical = 10.dp), color = c.textMuted, fontSize = 13.sp)
                }
                items(copies, key = { "h/" + it.name }) { f -> CopyRow(f) }
            }
            if (outside.isNotEmpty()) {
                item(key = "there") { CopiesHead(word(W.auto_folder_copies)) }
                items(outside, key = { "o/" + it.name }) { f -> CopyRow(f) }
            }
            item(key = "folder") { OutsideFolderCard(outsideFolder, outsideDir, onFolder, dao) }
            item(key = "password") { BackupPasswordCard(dao) }
        }
    }

    asking?.let { f ->
        // The copy is read before the question, so what it would take away can be said (21 Oct 2026).
        var read by remember(f) { mutableStateOf<CopyRead>(CopyRead.Reading) }
        // A locked copy (one in the outside folder, 17 Nov 2026) asks its password here, once.
        LaunchedEffect(f) {
            read = try {
                val (result, parsed) = readBackup(f)
                if (parsed != null && result is BackupCodec.ImportResult.Ok) CopyRead.Ready(parsed)
                else CopyRead.Refused(result as? BackupCodec.ImportResult.Failed ?: BackupCodec.ImportResult.Failed(BackupCodec.ImportResult.Why.UNREADABLE))
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                DeskKit.note("Reading a daily copy", e)
                CopyRead.Refused(BackupCodec.ImportResult.Failed(BackupCodec.ImportResult.Why.UNREADABLE))
            }
        }
        val data = (read as? CopyRead.Ready)?.data
        val loss = if (data != null) rememberLoss(dao, data) else null
        var agreed by remember(f) { mutableStateOf(false) }
        var live by remember(f) { mutableStateOf(false) }
        LaunchedEffect(f) {
            live = withContext(Dispatchers.IO) { sync?.let { runCatching { com.innovation313.roshankhata.data.LiveSync.identity(it) != null }.getOrNull() } ?: false }
        }
        fun restore() {
            // What was read for the question, so a locked copy is not asked for again.
            val data = (read as? CopyRead.Ready)?.data ?: return
            asking = null
            scope.launch {
                notice = runCatching {
                    // A big copy read a page at a time is read again from its file when restored (17 Nov 2026, L001),
                    // and the copy kept just below may rotate this very file out: it is read from its own copy beside
                    // it, removed when the restore is through (a .tmp left by a failure goes with the day's sweep).
                    val own = withContext(Dispatchers.IO) { BackupCodec.ownCopy(data, dir) }
                    // Today's book is copied and kept first, so going back can be undone; no copy,
                    // no restore (21 Oct 2026: a failed copy was passed over in silence).
                    DailyCopies.makeToday(dao, settings, dir, label = "before-restore-" + System.currentTimeMillis())
                        ?: error(keepFailed)
                    // Not cancelled half way by the page closing (23 Oct 2026, the review), as Main.kt's restore:
                    // a cancelled resume left the book paused, then turned off at its next opening.
                    val after = withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) {
                        // Live sync pauses first, so the restore's own writes are not sent to the phone as
                        // changes (22 Oct 2026, the review: they removed the phone's newer work); it stops once
                        // the restore went through (the two must be joined again), and a failure changes nothing.
                        val door = sync
                        // Who this device is in the synced book, read while it still syncs: a paused book no longer says it, so
                        // the relays were never told that the device left and kept parcels for it (22 Dec 2026, the audit).
                        val self = door?.let { runCatching { com.innovation313.roshankhata.data.LiveSync.identity(it) }.getOrNull() }
                        val wasLive = door != null && runCatching { com.innovation313.roshankhata.data.LiveSync.pause(door) }.getOrDefault(false)
                        val beside = BesideBook.read(dao, home, businessId)
                        try {
                            BackupCodec.restoreLedger(dao, own)
                        } catch (e: Exception) {
                            if (wasLive && door != null) runCatching { com.innovation313.roshankhata.data.LiveSync.resume(door) }
                            throw e
                        }
                        // The ledger is replaced from here (BC-258, as the phone's BC-245): every step runs whatever the
                        // one before did, a failure goes to errors.log, and none of them can say "not restored".
                        RestoreAfterCommit.run(listOf(
                            RestoreAfterCommit.Step("restore tell relays") {
                                // Before live sync is turned off, which forgets the relays; waited for a few seconds at most.
                                if (wasLive && door != null && self != null) com.innovation313.roshankhata.data.LiveCloud.leaveWithin(door, self)
                            },
                            RestoreAfterCommit.Step("restore end live sync") {
                                if (wasLive && door != null) com.innovation313.roshankhata.data.LiveSync.disable(door, com.innovation313.roshankhata.data.LiveSync.OFF_RESTORED)
                            },
                            RestoreAfterCommit.Step("restore clear number mark") {
                                if (wasLive) com.innovation313.roshankhata.data.NumberMark.mark = null
                            },
                            RestoreAfterCommit.Step("restore remove paged copy") { if (own !== data) own.paged?.source?.delete() },
                            // BC-1062: the shop's words were confirmed for the rows the book had; each is asked again.
                            RestoreAfterCommit.Step("restore ask words again") { aliases?.unconfirmAll() },
                            RestoreAfterCommit.Step("restore clear the open bill") { onBookReplaced() },
                            *beside.steps().toTypedArray(),
                            RestoreAfterCommit.Step(RestoreAfterCommit.PROFILE) {
                                data.businessProfile?.let { BackupCodec.restoreProfile(settings, it, exact = DailyCopies.kindOf(f) == DailyCopies.Kind.BEFORE_RESTORE) }
                            }
                        ))
                    }
                    // The page's own refresh: a failure of it is told to errors.log, the book is replaced all the same.
                    RestoreAfterCommit.guarded("restore refresh page") { onRestored() }
                    restoredTitle to (if (after.profileNotSet) noDetails else "")
                }.getOrElse { e ->
                    DeskKit.note("Restoring a daily copy", e)
                    notDone to (if (e.message == keepFailed) keepFailed else failed)
                }
                version++
            }
        }
        val title = word(W.snapshot_restore_title)
        AppDialog(onCloseRequest = { asking = null }, onPreviewKeyEvent = escCloses { asking = null }, title = title,
            state = rememberDialogState(width = fitW(560.dp), height = fitH(520.dp))) {
            DialogFrame(title, subtitle = copyDay(f), onClose = { asking = null }, footer = {
                CancelButton({ asking = null }, kind = ButtonKind.STANDARD)
                // Nothing can come of a copy that was not read: it has no Restore, only why.
                if (read !is CopyRead.Refused) FluentButton(word(W.snapshot_restore_action), { restore() }, kind = ButtonKind.DANGER, enabled = mayRestore(read, loss, agreed))
            }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    when (val now = read) {
                        CopyRead.Reading -> StatusText(word(W.copy_reading), bad = false)
                        is CopyRead.Refused -> {
                            val (head, why) = refusedCopy(words, now.why)
                            StatusText(head, bad = true)
                            Text(why, color = c.ink, fontSize = 14.sp)
                        }
                        is CopyRead.Ready -> LossNote(loss, agreed) { agreed = it }
                    }
                    if (read !is CopyRead.Refused) {
                        if (live) Text(word(W.restore_stops_live), color = c.ink, fontWeight = FontWeight.Medium)
                        Text(word(W.snapshot_restore_warning, copyDay(f)), color = c.ink, fontSize = 14.sp)
                    }
                }
            }
        }
    }
    notice?.let { (title, body) -> TellDialog(title, body, { notice = null }) }
}

/** A group's head in the copies list. */
@Composable
private fun CopiesHead(text: String) {
    Text(text, Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
        color = LocalRoshanColors.current.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
}

/**
 * Where the second copy goes (Phase 9c). What it shows is read from the
 * folder itself, every few seconds while the page is open: the newest copy
 * there, or that the folder cannot be reached (the stick is out).
 */
@Composable
private fun OutsideFolderCard(folder: File?, dir: File?, onFolder: (File?) -> Unit, dao: KhataDao) {
    val c = LocalRoshanColors.current
    val scope = rememberSaveScope()
    // Stopping leaves the shop with no copy outside this computer, so it is asked (one stray click ended it).
    var stopping by remember { mutableStateOf(false) }
    var told by remember { mutableStateOf<String?>(null) }
    val cancelledWord = word(W.backup_prot_first_cancelled)
    val noLockWord = word(W.backup_pw_no_lock)
    val failedWord = word(W.save_failed_not_saved)
    val chooseTitle = word(W.auto_folder_choose)
    // Swing's chooser has no words of its own in the app's languages (R57, 23 Oct 2026): ours are handed to it.
    val chooserWords = ChooserWords(
        cancel = word(W.cancel), lookIn = word(W.fc_look_in), folder = word(W.fc_folder_name), ofType = word(W.fc_files_of_type),
        rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    )
    var reachable by remember { mutableStateOf(true) }
    var last by remember { mutableStateOf<File?>(null) }
    LaunchedEffect(folder, dir) {
        while (true) {
            withContext(Dispatchers.IO) {
                reachable = folder?.isDirectory ?: true
                last = dir?.let { DailyCopies.list(it).firstOrNull() }
            }
            kotlinx.coroutines.delay(4000)
        }
    }
    Column(
        Modifier.fillMaxWidth().card().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(word(W.auto_folder_title), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(word(W.auto_folder_help), color = c.textMuted, fontSize = 13.sp)
        when {
            folder == null -> Text(word(W.auto_folder_none), color = c.textMuted, fontSize = 13.sp)
            !reachable -> Text(word(W.auto_folder_missing), color = c.owedToMe, fontSize = 13.sp)
            else -> {
                Text(folder.absolutePath, color = c.ink, fontSize = 13.sp)
                last?.let { // When it was made, never when a cloud folder last synced the file (R3a-39).
                    Text(word(W.auto_folder_last, DailyCopies.madeAt(it)?.let { at -> Format.dateTime(at) } ?: copyDay(it)), color = c.brandGreenText, fontSize = 13.sp) }
            }
        }
        WrapRow {
            FillButton(chooseTitle, Look.accent) {
                // D14: copies in this folder leave the computer, so they are locked: the first time asks for the password
                // (and a hint) before the folder is kept; cancelled, the folder is not set and nothing is written.
                chooseFolder(chooseTitle, folder, chooserWords)?.let { chosen ->
                    scope.launch {
                        when (BackupPasswordPrompt.first(com.innovation313.roshankhata.data.BackupProtection.Way.OUTSIDE_FOLDER, dao)) {
                            BackupPasswordPrompt.First.READY -> onFolder(chosen)
                            BackupPasswordPrompt.First.CANCELLED -> told = cancelledWord
                            BackupPasswordPrompt.First.NO_LOCK -> told = noLockWord
                            BackupPasswordPrompt.First.FAILED -> told = failedWord
                        }
                    }
                }
            }
            if (folder != null) FluentButton(word(W.auto_folder_stop), { stopping = true }, kind = ButtonKind.DANGER)
        }
    }
    if (stopping && folder != null) AskDialog(word(W.auto_folder_stop), word(W.copy_stop_ask, folder.absolutePath), word(W.auto_folder_stop),
        onConfirm = { stopping = false; onFolder(null) }, onDismiss = { stopping = false }, danger = true)
    told?.let { TellDialog(word(W.auto_folder_title), it, { told = null }) }
}

/** The folder picker's own words in the app's language, and its direction. */
private class ChooserWords(val cancel: String, val lookIn: String, val folder: String, val ofType: String, val rtl: Boolean)

/** Windows' own folder picker (FileDialog picks files only); null when cancelled. */
private fun chooseFolder(title: String, current: File?, words: ChooserWords): File? {
    runCatching { javax.swing.UIManager.setLookAndFeel(javax.swing.UIManager.getSystemLookAndFeelClassName()) }
    // Read by the chooser's look when it is built, so they are set first (the JDK has these labels in English only).
    runCatching {
        val ui = javax.swing.UIManager.getDefaults()
        ui["FileChooser.cancelButtonText"] = words.cancel
        ui["FileChooser.openButtonText"] = title
        ui["FileChooser.saveButtonText"] = title
        ui["FileChooser.lookInLabelText"] = words.lookIn
        ui["FileChooser.fileNameLabelText"] = words.folder
        ui["FileChooser.folderNameLabelText"] = words.folder
        ui["FileChooser.filesOfTypeLabelText"] = words.ofType
    }
    val chooser = javax.swing.JFileChooser(current ?: File(System.getProperty("user.home"))).apply {
        dialogTitle = title
        fileSelectionMode = javax.swing.JFileChooser.DIRECTORIES_ONLY
        isAcceptAllFileFilterUsed = false
        applyComponentOrientation(if (words.rtl) java.awt.ComponentOrientation.RIGHT_TO_LEFT else java.awt.ComponentOrientation.LEFT_TO_RIGHT)
    }
    return if (chooser.showDialog(null, title) == javax.swing.JFileChooser.APPROVE_OPTION) chooser.selectedFile else null
}
