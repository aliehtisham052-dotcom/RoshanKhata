package com.innovation313.roshankhata.data

import android.content.Context
import kotlinx.coroutines.launch
import java.io.File

/**
 * Pictures kept by row id, put back on the right rows after a Replace restore
 * (21 Oct 2026, the critical review).
 *
 * A customer's signature is the file sig_<entry id>.png and a customer's photo
 * party_<customer id>.jpg. A restore brings the copy's rows with the COPY's
 * ids, so a signature left by its old number could sit on a different entry —
 * worst of all, on a new entry written next week that happens to get that
 * number. Before the restore the book's ids are read with what identifies the
 * row (an entry's uid; a customer's name and phone); after it, each picture
 * is renamed to the id its row now has. A picture whose row is not in the
 * restored book is kept, not deleted, in an "unmatched" folder beside the
 * others, so nothing the owner took is ever lost by a restore.
 */
object ImageReattach {

    private suspend fun parties(dao: KhataDao): List<Party> {
        val out = ArrayList<Party>()
        var after = 0L
        while (true) {
            val page = dao.partiesPageForBackup(after, 2_000)
            out += page
            if (page.size < 2_000) break
            after = page.last().id
        }
        return out
    }

    /** What identifies the book's rows as they stand. */
    private suspend fun rowsOf(dao: KhataDao) = ReattachMap.Rows(
        entryUid = dao.entryUids().mapNotNull { r -> r.uid?.let { r.id to it } }.toMap(),
        parties = parties(dao).associate { it.id to ReattachMap.Who(it.uid.orEmpty(), ReattachMap.partyKey(it.name, it.phone)) }
    )

    /**
     * [rowsOf] of a book FILE, read-only and past Room (24 Dec 2026, R3a-20): going back to a daily copy swaps files, and a book
     * that will not open is the very reason to go back. Null when it cannot be read; an old copy without uids goes by name.
     */
    @androidx.annotation.WorkerThread
    internal fun rowsOfFile(file: File): ReattachMap.Rows? = try {
        android.database.sqlite.SQLiteDatabase.openDatabase(
            file.absolutePath, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY, android.database.DatabaseErrorHandler { }
        ).use { db ->
            fun has(table: String) = db.rawQuery("PRAGMA table_info($table)", null).use { c ->
                val at = c.getColumnIndex("name")
                var there = false
                while (c.moveToNext()) if (c.getString(at) == "uid") there = true
                there
            }
            val entries = HashMap<Long, String>()
            if (has("transactions")) db.rawQuery("SELECT id, uid FROM transactions WHERE uid IS NOT NULL", null).use { c ->
                while (c.moveToNext()) entries[c.getLong(0)] = c.getString(1)
            }
            val people = HashMap<Long, ReattachMap.Who>()
            db.rawQuery("SELECT id, " + (if (has("parties")) "uid" else "NULL") + ", name, phone FROM parties", null).use { c ->
                while (c.moveToNext()) people[c.getLong(0)] =
                    ReattachMap.Who(c.getString(1).orEmpty(), ReattachMap.partyKey(c.getString(2), c.getString(3)))
            }
            ReattachMap.Rows(entries, people)
        }
    } catch (_: Exception) { null }

    /** The open shop's map while its restore runs (22 Dec 2026, D-14); one there at a start means the restore was cut short. */
    private fun mapFile(context: Context, id: Long) = File(context.filesDir, "reattach_map" + Businesses.suffixFor(id))

    /** The two folders of shop [id] whose pictures are named by a row's number ([EntrySignature.folder], [PartyPhoto.folder]). */
    private fun folders(context: Context, id: Long) =
        listOf(EntrySignature.DIR, "party_photos").map { File(context.filesDir, it + Businesses.suffixFor(id)) }

    /** A deleted shop's map goes with it. */
    fun forget(context: Context, id: Long) { mapFile(context, id).delete() }

    /**
     * Read before the restore, and written to the disk so an app killed right after the restore commits still knows
     * which row each picture was on (22 Dec 2026, D-14). Never throws: no reading, nothing moved afterwards.
     */
    suspend fun before(context: Context, dao: KhataDao): ReattachMap.Rows? = runCatching {
        // Whatever an earlier run left half done ends first: no older plan may meet the new map.
        finishCutShort(context, dao)
        recover(context)
        rowsOf(dao).also { keepMap(context, it) }
    }.getOrNull()

    private fun keepMap(context: Context, rows: ReattachMap.Rows) {
        runCatching {
            val map = mapFile(context, Businesses.active(context).id)
            val tmp = File(map.path + ".tmp")
            tmp.writeText(ReattachMap.encode(rows))
            SnapshotSwap.syncFile(tmp)
            if (!tmp.renameTo(map)) { tmp.delete(); throw java.io.IOException("reattach map not written") }
        }.onFailure { CrashLog.record(context, it) }
    }

    /** [before], for a swap of the book's FILE ([Snapshots.restore]): read with the book closed, just before the swap. */
    @androidx.annotation.WorkerThread
    internal fun beforeSwap(context: Context, live: File): ReattachMap.Rows? = runCatching {
        endSwap(context, live)
        recover(context)
        rowsOfFile(live)?.also { keepMap(context, it) }
    }.getOrNull()

    /** [after], once the file was swapped. True too when either book could not be read (the map waits for the next start). */
    @androidx.annotation.WorkerThread
    internal fun afterSwap(context: Context, live: File, before: ReattachMap.Rows): Boolean =
        rowsOfFile(live)?.let { attach(context, before, it, Long.MAX_VALUE) } ?: true

    /** A swap that was not made, or one an earlier run left: [finishCutShort] by the file itself. */
    @androidx.annotation.WorkerThread
    internal fun endSwap(context: Context, live: File) {
        if (mapFile(context, Businesses.active(context).id).isFile) rowsOfFile(live)?.let { finishCutShort(context, it) }
    }

    /**
     * After the restore: every picture renamed to its row's new id, or set aside. False when the restored book is another
     * one altogether ([ReattachMap.sameBook]); true too when that could not be read, so nothing is forgotten on a guess.
     */
    suspend fun after(context: Context, dao: KhataDao, before: ReattachMap.Rows): Boolean {
        val now = runCatching { rowsOf(dao) }.onFailure { CrashLog.record(context, it) }.getOrNull() ?: return true
        return attach(context, before, now, Long.MAX_VALUE)
    }

    private val SIGNATURE = Regex("^sig_(\\d+)\\.png$")
    private val FACE = Regex("^party_(\\d+)\\.jpg$")

    /** [after], for the pictures last written up to [until] (one made since is on its right row already). */
    private fun attach(context: Context, before: ReattachMap.Rows, now: ReattachMap.Rows, until: Long): Boolean {
        var same = true
        // A failure is written down (23 Oct 2026, review R39): it used to be swallowed in silence.
        runCatching {
            same = ReattachMap.sameBook(before, now)
            val signatures = EntrySignature.folder(context)
            val faces = PartyPhoto.folder(context)
            plan(signatures, SIGNATURE, "sig_%d.png", until, ReattachMap.entryIds(before, now), before)
            plan(faces, FACE, "party_%d.jpg", until, ReattachMap.partyIds(before, now), before)
            // Both plans are on the disk and no picture has moved: from here [recover] finishes them, and the map must
            // not be read again (a second reading would move pictures that already have their new names).
            val map = mapFile(context, Businesses.active(context).id)
            if (map.exists() && !map.delete()) throw java.io.IOException("reattach map not removed")
            finish(signatures)
            finish(faces)
            bringBack(signatures, SIGNATURE, "sig_%d.png") { ReattachMap.entryIds(it, now) }
            bringBack(faces, FACE, "party_%d.jpg") { ReattachMap.partyIds(it, now) }
            PartyPhoto.dropCaches()
        }.onFailure { CrashLog.record(context, it) }
        return same
    }

    /**
     * The open shop's restore that was cut short between its commit and the renames, or that failed: its map is still
     * there. Rows that never moved (nothing was committed) need nothing; else the pictures follow their rows now.
     */
    suspend fun finishCutShort(context: Context, dao: KhataDao) {
        if (mapFile(context, Businesses.active(context).id).isFile) finishCutShort(context, rowsOf(dao))
    }

    private fun finishCutShort(context: Context, now: ReattachMap.Rows) {
        val map = mapFile(context, Businesses.active(context).id)
        if (!map.isFile) return
        val written = map.lastModified()
        val before = ReattachMap.decode(map.readText())
        dropUnstarted(context, Businesses.active(context).id)
        if (before == null || ReattachMap.unmoved(before, now)) { map.delete(); return }
        attach(context, before, now, written)
    }

    /** Beside the pictures one restore set aside: whose each one was, so a later restore can put them back. */
    private const val ASIDE_ROWS = "rows.map"

    /**
     * Pictures an earlier restore set aside, whose row is in the book again (24 Dec 2026, R3a-20: a restore of the wrong book,
     * undone, left Hina without her photo). Never over a picture that stands there now.
     */
    @Synchronized
    internal fun bringBack(dir: File, pattern: Regex, name: String, idsOf: (ReattachMap.Rows) -> (Long) -> Long?) {
        for (aside in dir.listFiles { f -> f.isDirectory && f.name.startsWith(ASIDE) }.orEmpty().sortedByDescending { it.name }) {
            val note = File(aside, ASIDE_ROWS)
            val rows = (if (note.isFile) ReattachMap.decode(note.readText()) else null) ?: continue
            val idOf = idsOf(rows)
            for (f in aside.listFiles { p -> p.isFile && pattern.matches(p.name) }.orEmpty()) {
                val id = pattern.find(f.name)?.groupValues?.get(1)?.toLongOrNull()?.let(idOf) ?: continue
                val to = File(dir, String.format(java.util.Locale.ROOT, name, id))
                if (!to.exists()) f.renameTo(to)
            }
            if (aside.listFiles().orEmpty().all { it.name == ASIDE_ROWS }) aside.deleteRecursively()
        }
    }

    /** Plans written while the map still stood were never begun ([attach]): they are made again from the map. */
    private fun dropUnstarted(context: Context, id: Long) = folders(context, id).forEach { File(it, PLAN).delete() }

    /**
     * The plan of a move under way, beside the pictures: "original<TAB>target" a line. Named
     * [PLAN] while the first step runs (no picture has a new name yet) and [STAGED] once every
     * picture is "*.moving" and the second step may run.
     */
    private const val PLAN = "reattach.plan"
    private const val STAGED = "reattach.staged"
    private const val MOVING = ".moving"
    private const val ASIDE = "unmatched-"

    /**
     * A move a killed run left half done is finished (23 Oct 2026, review R39): every picture of
     * every shop's folder had been renamed "*.moving" in the first step, and nothing ever renamed
     * it back, so a restore cut short there hid every signature and customer photo for good.
     * Cheap when there is nothing to do; from the app's start and before every move. Never throws. A restore cut short
     * before its renames were planned (its map is there) is finished too, on the app's own scope: it reads the book.
     */
    fun recover(context: Context) {
        runCatching {
            val cutShort = Businesses.list(context).map { it.id }.filter { mapFile(context, it).isFile }
            for (id in cutShort) dropUnstarted(context, id)
            context.filesDir.listFiles { f ->
                f.isDirectory && (f.name.startsWith(EntrySignature.DIR) || f.name.startsWith("party_photos"))
            }?.forEach { finish(it) }
            if (Businesses.active(context).id in cutShort) AppScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { finishCutShort(context, KhataDatabase.get(context).khataDao()) }.onFailure { CrashLog.record(context, it) }
            }
        }.onFailure { CrashLog.record(context, it) }
    }

    private fun readPlan(file: File): List<Pair<String, String>> = file.readLines().mapNotNull { l ->
        val parts = l.split('\t')
        if (parts.size == 2 && parts[0].isNotEmpty() && parts[1].isNotEmpty()) parts[0] to parts[1] else null
    }

    /**
     * Runs or finishes [dir]'s plan if one is there. A "*.moving" with no plan (a build before the
     * plan) cannot be told which row it now belongs to; it is set aside whole, never put on a row
     * that may not be its own.
     */
    @Synchronized
    internal fun finish(dir: File) {
        val plan = File(dir, PLAN)
        val staged = File(dir, STAGED)
        if (plan.isFile && !staged.exists()) {
            // Step one: while the plan is [PLAN] no picture has its new name yet, so a picture under
            // an original name is one still to stage.
            for ((original, _) in readPlan(plan)) {
                val f = File(dir, original)
                val tmp = File(dir, original + MOVING)
                if (f.isFile && !tmp.exists()) f.renameTo(tmp)
            }
            if (!plan.renameTo(staged)) throw java.io.IOException("reattach plan not staged")
        }
        plan.delete()
        if (staged.isFile) {
            // Step two: each staged picture to its new name (or set aside); one already moved is passed.
            for ((original, target) in readPlan(staged)) {
                val tmp = File(dir, original + MOVING)
                if (!tmp.isFile) continue
                val to = File(dir, target)
                to.parentFile?.mkdirs()
                tmp.renameTo(to)
            }
            staged.delete()
        }
        val left = dir.listFiles { f -> f.isFile && f.name.endsWith(MOVING) }.orEmpty()
        if (left.isNotEmpty()) {
            val aside = File(dir, ASIDE + System.currentTimeMillis()).apply { mkdirs() }
            for (f in left) f.renameTo(File(aside, f.name.removeSuffix(MOVING)))
        }
    }

    /**
     * Two steps, so a picture moving to an id another picture is leaving never overwrites it. The
     * plan is on disk before the first rename and goes after the last ([finish] completes it when
     * the run is killed between).
     */
    @Synchronized
    internal fun move(dir: File, pattern: Regex, name: String, newIdOf: (Long) -> Long?) {
        plan(dir, pattern, name, Long.MAX_VALUE, newIdOf)
        finish(dir)
    }

    /** The plan of [dir]'s renames written to the disk; no picture is touched ([finish] does that). */
    @Synchronized
    private fun plan(dir: File, pattern: Regex, name: String, until: Long, newIdOf: (Long) -> Long?, whose: ReattachMap.Rows? = null) {
        finish(dir)
        val files = dir.listFiles()?.filter { it.isFile } ?: return
        val moves = ReattachMap.moves(
            files.map { it.name }, pattern, { id -> String.format(java.util.Locale.ROOT, name, id) }, newIdOf,
            aside = ASIDE + System.currentTimeMillis(), movable = { File(dir, it).lastModified() <= until }
        )
        if (moves.isEmpty()) return
        val going = moves.filter { it.second.startsWith(ASIDE) }
        if (whose != null && going.isNotEmpty()) {
            val aside = File(dir, going.first().second.substringBefore('/')).apply { mkdirs() }
            File(aside, ASIDE_ROWS).writeText(ReattachMap.encode(ReattachMap.only(whose, going.map { it.first }, pattern)))
        }
        // Written whole and renamed into place: a plan is either all there or not there.
        val planTmp = File(dir, PLAN + ".tmp")
        planTmp.writeText(moves.joinToString("") { (from, to) -> from + "\t" + to + "\n" })
        if (!planTmp.renameTo(File(dir, PLAN))) { planTmp.delete(); throw java.io.IOException("reattach plan not written") }
    }
}
