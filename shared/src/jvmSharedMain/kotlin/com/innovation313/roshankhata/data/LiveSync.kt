package com.innovation313.roshankhata.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Live sync's engine (Marhala 1, 22 Oct 2026): what changed in this book,
 * written out as a parcel, and a parcel from another device written in.
 *
 * The book stays the book. Nothing here owns a row; it only notes, in the
 * book file's own sync tables, which rows changed and in what order:
 *
 *  - sync_log: one line per write, made by SQLite triggers in the same
 *    transaction as the write itself, so no screen can write around it;
 *  - sync_meta: this book's sync identity (book id, its key, this device);
 *  - sync_peers: each device this book talks to, how far each side has read;
 *  - sync_alias, sync_pending, sync_conflict: one row met on two devices,
 *    a pointer waiting for the row it points at, a change that lost;
 *  - sync_held: a change that could not be written yet (what it belongs to
 *    has not arrived, or a key of the book refused it), tried again after
 *    every parcel instead of stopping the whole conversation.
 *
 * None of these tables is Room's, and none goes into a backup: they are
 * this device's view of the conversation, not the book. Live sync is off
 * until the owner turns it on; until then no trigger exists and nothing
 * here runs.
 *
 * The rules a parcel is written in by:
 *  1. a row is found by its uid (an alias when the same thing met on a key);
 *  2. a pointer is written as the local id of the row it names, and waits in
 *     sync_pending when that row has not arrived yet;
 *  3. a row this device changed and the other device has not seen yet is a
 *     conflict: the device with the higher id keeps its version on both
 *     devices (so both end the same), and the losing version is kept in
 *     sync_conflict for the owner to see;
 *  4. a removal wins over a change made at the same time — a row removed for
 *     good, and a row put in the recycle bin alike (22 Oct 2026, the review);
 *  5. nothing a parcel writes is noted again (sync_mute), so it never comes
 *     back as a change of this device;
 *  6. a change already written once (its line is at or below what this
 *     device has read of the sender) is not written again: a parcel sent
 *     twice can no longer put an older row over a newer edit;
 *  7. the goods lines of one entry, invoice or draft order are one set: when
 *     both devices changed the same parent's lines, the device rule 3/4 picks
 *     for the parent keeps its whole set on both, and every line of the other
 *     set is kept in sync_conflict ([LINE_SETS], E8, 23 Oct 2026);
 *  8. a cheque is not decided by the device id when the two say it stands
 *     differently: bounced, then cleared, then cancelled, then pending wins
 *     ([ChequeStatus.weight]; the owner, 22 Dec 2026). A bounced cheque's
 *     payment goes to the Recycle Bin ([undoBounced]).
 */
object LiveSync {

    /** The parcel format; a device refuses a parcel of another. */
    const val PROTOCOL = 1

    /** Changes per parcel; a longer log goes in several. */
    const val PAGE = 500

    /** Bumped after a parcel wrote rows, so open screens can read again. */
    private val changed = MutableStateFlow(0L)
    val changes: StateFlow<Long> get() = changed

    /** A parcel met a book that does not sync now ([applyFrom]). */
    const val OFF = "off"

    /** Why live sync was turned off ([offReason]). */
    const val OFF_STOPPED = "stopped"
    /** The book was replaced by a restore, or went back to an older copy: the devices must be joined again. */
    const val OFF_RESTORED = "restored"
    /** A pairing the other device never said yes to was given up, and nothing synced before it (R3b-13). */
    const val OFF_NOT_ACCEPTED = "not-accepted"

    // ---------------------------------------------------------------- tables

    /**
     * With three devices or more (22 Dec 2026, H7-01): whose change a row stands as, that device's own line for it, how far
     * it had read every other device then (acks, by device), and this device's log at that moment (mine).
     */
    private const val WRITER = "CREATE TABLE IF NOT EXISTS sync_writer (tbl TEXT NOT NULL, uid TEXT NOT NULL, device TEXT NOT NULL, " +
        "seq INTEGER NOT NULL, op TEXT NOT NULL, acks TEXT, mine INTEGER NOT NULL, at INTEGER NOT NULL, PRIMARY KEY (tbl, uid))"

    private val CREATE = listOf(
        "CREATE TABLE IF NOT EXISTS sync_meta (k TEXT PRIMARY KEY NOT NULL, v TEXT)",
        "CREATE TABLE IF NOT EXISTS sync_log (seq INTEGER PRIMARY KEY AUTOINCREMENT, tbl TEXT NOT NULL, uid TEXT NOT NULL, op TEXT NOT NULL)",
        "CREATE INDEX IF NOT EXISTS sync_log_row ON sync_log (tbl, uid)",
        "CREATE TABLE IF NOT EXISTS sync_mute (one INTEGER)",
        "CREATE TABLE IF NOT EXISTS sync_peers (device TEXT PRIMARY KEY NOT NULL, name TEXT, sent INTEGER NOT NULL DEFAULT 0, " +
            "recv INTEGER NOT NULL DEFAULT 0, host TEXT, port INTEGER, seen INTEGER)",
        "CREATE TABLE IF NOT EXISTS sync_alias (tbl TEXT NOT NULL, remote TEXT NOT NULL, local TEXT NOT NULL, PRIMARY KEY (tbl, remote))",
        "CREATE TABLE IF NOT EXISTS sync_pending (tbl TEXT NOT NULL, uid TEXT NOT NULL, col TEXT NOT NULL, target TEXT NOT NULL, " +
            "tuid TEXT NOT NULL, PRIMARY KEY (tbl, uid, col))",
        "CREATE TABLE IF NOT EXISTS sync_conflict (id INTEGER PRIMARY KEY AUTOINCREMENT, tbl TEXT NOT NULL, uid TEXT NOT NULL, " +
            "at INTEGER NOT NULL, device TEXT, kept TEXT, lost TEXT)",
        "CREATE TABLE IF NOT EXISTS sync_held (tbl TEXT NOT NULL, uid TEXT NOT NULL, op TEXT NOT NULL, row TEXT, device TEXT, " +
            "ack INTEGER NOT NULL DEFAULT 0, at INTEGER NOT NULL, PRIMARY KEY (tbl, uid))",
        WRITER
    )

    private val KINDS = listOf("ins", "upd", "del")

    private fun trig(kind: String, table: String) = "rksync_${kind}_$table"

    /**
     * The three triggers that note every write to [t] in sync_log. An update
     * is noted only when something that travels changed: a photo's path on
     * this device, or the very same values written again, is not a change the
     * other device should hear of — and could otherwise win a conflict
     * against the other device's real edit (22 Oct 2026, the review).
     */
    private fun triggers(t: SyncSchema.Table, cols: List<Col>): List<String> {
        val n = t.name
        val mute = "NOT EXISTS (SELECT 1 FROM sync_mute)"
        val moved = cols.filter { it.name != "id" && it.name != "uid" && it.name !in t.localOnly }
            .joinToString(" OR ") { "OLD.`${it.name}` IS NOT NEW.`${it.name}`" }
            .ifEmpty { "1" }
        return if (t.keyed) listOf(
            "CREATE TRIGGER ${trig("ins", n)} AFTER INSERT ON `$n` WHEN $mute BEGIN " +
                "INSERT INTO sync_log (tbl, uid, op) VALUES ('$n', NEW.`key`, 'U'); END",
            "CREATE TRIGGER ${trig("upd", n)} AFTER UPDATE ON `$n` WHEN $mute AND ($moved) BEGIN " +
                "INSERT INTO sync_log (tbl, uid, op) VALUES ('$n', NEW.`key`, 'U'); END",
            "CREATE TRIGGER ${trig("del", n)} AFTER DELETE ON `$n` WHEN $mute BEGIN " +
                "INSERT INTO sync_log (tbl, uid, op) VALUES ('$n', OLD.`key`, 'D'); END"
        ) else listOf(
            // A new row gets a uid if it came without one, or with one another row already has
            // (a copy made with .copy(id = 0)); then the write is noted.
            "CREATE TRIGGER ${trig("ins", n)} AFTER INSERT ON `$n` BEGIN " +
                "UPDATE `$n` SET uid = lower(hex(randomblob(16))) WHERE rowid = NEW.rowid AND " +
                "(NEW.uid IS NULL OR EXISTS (SELECT 1 FROM `$n` o WHERE o.uid = NEW.uid AND o.rowid <> NEW.rowid)); " +
                "INSERT INTO sync_log (tbl, uid, op) SELECT '$n', uid, 'U' FROM `$n` WHERE rowid = NEW.rowid AND $mute; END",
            "CREATE TRIGGER ${trig("upd", n)} AFTER UPDATE ON `$n` " +
                "WHEN OLD.uid IS NOT NULL AND NEW.uid = OLD.uid AND $mute AND ($moved) BEGIN " +
                "INSERT INTO sync_log (tbl, uid, op) VALUES ('$n', NEW.uid, 'U'); END",
            "CREATE TRIGGER ${trig("del", n)} AFTER DELETE ON `$n` WHEN OLD.uid IS NOT NULL AND $mute BEGIN " +
                "INSERT INTO sync_log (tbl, uid, op) VALUES ('$n', OLD.uid, 'D'); END"
        )
    }

    private suspend fun SyncTx.hasTables(): Boolean =
        rows("SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'sync_meta'", types = "T").isNotEmpty()

    private suspend fun SyncTx.meta(k: String): String? =
        rows("SELECT v FROM sync_meta WHERE k = ?", listOf(k), "T").firstOrNull()?.get(0) as String?

    private suspend fun SyncTx.setMeta(k: String, v: String?) {
        if (v == null) exec("DELETE FROM sync_meta WHERE k = ?", listOf(k))
        else exec("INSERT OR REPLACE INTO sync_meta (k, v) VALUES (?, ?)", listOf(k, v))
    }

    /**
     * Written again every time, not only when missing (22 Oct 2026, the
     * review): a trigger corrected in a later version reaches books that
     * already sync, and a table rebuilt by a migration gets its triggers back
     * the next time the book opens.
     */
    private suspend fun SyncTx.installTriggers() {
        val cache = HashMap<String, List<Col>>()
        for (t in SyncSchema.tables) {
            for (k in KINDS) exec("DROP TRIGGER IF EXISTS ${trig(k, t.name)}")
            for (sql in triggers(t, columns(t.name, cache))) exec(sql)
        }
    }

    private suspend fun SyncTx.dropTriggers() {
        for (t in SyncSchema.tables) for (k in KINDS) exec("DROP TRIGGER IF EXISTS ${trig(k, t.name)}")
    }

    /** Every row given a uid, and no two rows of a table sharing one (older copies made with .copy(id = 0)). */
    private suspend fun SyncTx.ensureUids() {
        for (t in SyncSchema.uidTables) {
            val n = t.name
            exec("UPDATE `$n` SET uid = lower(hex(randomblob(16))) WHERE uid IS NULL")
            exec(
                "UPDATE `$n` SET uid = lower(hex(randomblob(16))) WHERE rowid IN " +
                    "(SELECT a.rowid FROM `$n` a JOIN `$n` b ON a.uid = b.uid AND a.rowid > b.rowid)"
            )
        }
    }

    /**
     * The highest line this file's log ever had: AUTOINCREMENT's own counter,
     * which lines let go ([prune]) never take back. A file put back from an
     * older copy carries an older counter.
     */
    private suspend fun SyncTx.logCounter(): Long =
        rows(
            "SELECT MAX(COALESCE((SELECT seq FROM sqlite_sequence WHERE name = 'sync_log'), 0), " +
                "COALESCE((SELECT MAX(seq) FROM sync_log), 0))",
            types = "I"
        ).firstOrNull()?.get(0) as Long? ?: 0L

    /** Live sync off in this book, the conversation forgotten, and [why] kept for the owner. The book is untouched. */
    private suspend fun SyncTx.turnOffIn(why: String) {
        for (s in CREATE) exec(s)
        dropTriggers()
        for (t in listOf("sync_log", "sync_peers", "sync_alias", "sync_pending", "sync_held", "sync_mute", "sync_writer")) exec("DELETE FROM $t")
        // The phone's target (LiveRound's live_*), the relay's cursors, each device's pairing and the let-go line.
        exec(
            "DELETE FROM sync_meta WHERE k LIKE 'live\\_%' ESCAPE '\\' OR k LIKE 'cloud\\_%' ESCAPE '\\' " +
                "OR k LIKE 'pair:%' OR k = 'floor' OR k LIKE 'mark:%' OR k LIKE 'markgiven:%' OR k LIKE 'twice:%' OR k LIKE 'types:%'"
        )
        setMeta("on", "0")
        setMeta("off_why", why)
        setMeta("paused", null)
    }

    // ------------------------------------------------------------- identity

    /** This book's sync identity as this device holds it. */
    data class Identity(val book: String, val key: String, val device: String, val name: String)

    /** Who this device is in the book's conversation, and with whom it talks. */
    data class State(
        val on: Boolean,
        val identity: Identity?,
        val peers: List<Peer>,
        val conflicts: Int,
        val waiting: Long,
        /** Changes from another device that could not be written yet (tried again after every parcel). */
        val held: Int = 0,
        /** Why it is off, when it was turned off ([OFF_STOPPED], [OFF_RESTORED]); null while on. */
        val offWhy: String? = null
    )

    data class Peer(val device: String, val name: String?, val sent: Long, val recv: Long, val host: String?, val port: Int?, val seen: Long?)

    /**
     * Where a device keeps, outside the book file, how far each book's log
     * had come when it last told another device (22 Oct 2026, the review: a
     * daily copy put back on the phone brought an older log, and its next
     * changes reused line numbers the computer had already read — and were
     * dropped there). Kept per book file and book id by the platform: the
     * phone's preferences, the computer's settings folder.
     */
    interface LogMarks {
        fun get(book: String): Long?
        fun put(book: String, seq: Long)
    }

    fun newHex(bytes: Int): String {
        val b = ByteArray(bytes).also { SecureRandom().nextBytes(it) }
        val hex = "0123456789abcdef"
        return buildString(bytes * 2) { for (x in b) { append(hex[(x.toInt() shr 4) and 0xF]); append(hex[x.toInt() and 0xF]) } }
    }

    /**
     * Turns live sync on for this book on this device ([install] names this
     * install of the app; [name] what the other device shows). [adopt] is
     * another device's book identity (book id, key) when this device joins a
     * book that already syncs; otherwise this device's own is kept, or made.
     *
     * A book file brought from another install (a copied file, a restore)
     * starts its conversation over: the log, the peers and the aliases of
     * the other install are not this device's.
     */
    suspend fun enable(
        sql: SyncSql, install: String, name: String, adopt: Pair<String, String>? = null, mark: String? = null,
        marks: LogMarks? = null
    ): Identity = enableWith(sql, install, name, adopt, mark, marks) {}

    /**
     * [enable], with [then] written in the same transaction once the identity stands (23 Oct 2026, the
     * handover: a join was three transactions — the identity, the sender as a peer, the pairing — and a
     * failure between them left a book that synced with nobody, or with a sender at the wrong line).
     */
    suspend fun enableWith(
        sql: SyncSql, install: String, name: String, adopt: Pair<String, String>?, mark: String?,
        marks: LogMarks?, then: suspend SyncTx.(Identity) -> Unit
    ): Identity {
        val (id, counter) = sql.write {
            for (s in CREATE) exec(s)
            // A book file that came from another device (copied whole) is not that device's: new device, new letter.
            val copied = meta("install") != null && meta("install") != install
            if (meta("install") != install) {
                for (t in listOf("sync_log", "sync_peers", "sync_alias", "sync_pending", "sync_conflict", "sync_held", "sync_mute", "sync_writer")) exec("DELETE FROM $t")
                exec("DELETE FROM sync_meta WHERE k LIKE 'pair:%' OR k = 'floor' OR k LIKE 'mark:%' OR k LIKE 'markgiven:%' OR k LIKE 'twice:%' OR k LIKE 'types:%'")
                setMeta("install", install)
                setMeta("device", newHex(8))
                setMeta("mark", null)
                setMeta("next_mark", null)
            }
            val sameBook = adopt != null && adopt.first == meta("book")
            if (adopt != null && !sameBook) {
                // Another book from now on: what was said about the old one no longer applies.
                for (t in listOf("sync_log", "sync_peers", "sync_alias", "sync_pending", "sync_conflict", "sync_held", "sync_writer")) exec("DELETE FROM $t")
                exec("DELETE FROM sync_meta WHERE k LIKE 'pair:%' OR k = 'floor' OR k LIKE 'mark:%' OR k LIKE 'markgiven:%' OR k LIKE 'twice:%' OR k LIKE 'types:%'")
                setMeta("next_mark", null)
            }
            // A pairing made after live sync was turned off is a new conversation: a new book id, so the relay's box
            // of the old one (parcels nobody acknowledged, kept up to 7 days) can never be read into it (23 Oct 2026).
            val fresh = meta("book") == null || keyHere() == null || (adopt == null && meta("off_why") != null)
            // A new identity: the relay's cursors of the conversation before go with it (a pairing of a second
            // computer while sync is on keeps everything, the first computer's target included).
            if (fresh || adopt != null) exec("DELETE FROM sync_meta WHERE k LIKE 'cloud\\_%' ESCAPE '\\'")
            // The key at rest is sealed for this device alone where the device can (KeyAtRest, 22 Oct 2026).
            when {
                adopt != null -> { setMeta("book", adopt.first); setMeta("key", KeyAtRest.store(adopt.second)) }
                fresh -> { setMeta("book", newHex(16)); setMeta("key", KeyAtRest.store(newHex(32))) }
                !KeyAtRest.isWrapped(meta("key")) -> setMeta("key", KeyAtRest.store(keyHere()!!))
            }
            // This device's letter in document numbers (NumberMark): A for the device that made the book, the
            // letter the offering device chose for one that joins, else one from this device's own id.
            val device = meta("device")!!
            when {
                adopt == null && meta("mark") == null -> setMeta("mark", if (fresh && !copied) "A" else markFromDevice(device))
                adopt != null -> setMeta(
                    "mark",
                    mark?.takeIf { validMark(it) } ?: meta("mark")?.takeIf { sameBook && it != "A" } ?: markFromDevice(device)
                )
            }
            setMeta("name", name)
            setMeta("off_why", null)
            setMeta("paused", null)
            ensureUids()
            installTriggers()
            setMeta("on", "1")
            val made = Identity(meta("book")!!, keyHere()!!, meta("device")!!, name)
            then(made)
            made to logCounter()
        }
        // From here on this file's log only grows: a copy that comes back with less is caught by [check].
        marks?.put(id.book, counter)
        return id
    }

    /**
     * Turns live sync off on this device: no trigger notes a write any more,
     * and the conversation is forgotten. The book itself is untouched.
     * [why] is said to the owner ([offReason]).
     */
    suspend fun disable(sql: SyncSql, why: String = OFF_STOPPED) = sql.write {
        if (hasTables()) turnOffIn(why)
    }

    /**
     * Before a restore replaces this book's rows: nothing is noted and no
     * round runs while it does, but the conversation is kept, so a restore
     * that fails changes nothing at all ([resume]). A restore that went
     * through ends it ([disable] with [OFF_RESTORED]): the other device
     * still has the old book and the two must be joined again. Returns
     * whether the book was syncing.
     */
    suspend fun pause(sql: SyncSql): Boolean = sql.write {
        if (!hasTables() || meta("on") != "1") return@write false
        dropTriggers()
        setMeta("on", "0")
        setMeta("paused", "1")
        true
    }

    /** The restore did not go through: live sync goes on exactly where it was. */
    suspend fun resume(sql: SyncSql) = sql.write {
        if (!hasTables() || meta("paused") != "1") return@write
        setMeta("paused", null)
        setMeta("on", "1")
        installTriggers()
    }

    /**
     * On opening a book: a book that syncs keeps its triggers; a book file
     * that came from another install (its sync tables say so) stops noting
     * writes until the owner turns live sync on here. Returns whether this
     * device syncs this book.
     *
     * With [marks]: a book whose log is behind what this device already told
     * the other devices (an older copy of the file was put back) stops too,
     * and says so ([OFF_RESTORED]) — its next lines would reuse numbers the
     * others have passed, and they would never take them (22 Oct 2026).
     */
    suspend fun check(sql: SyncSql, install: String, marks: LogMarks? = null): Boolean {
        val book = sql.read { if (!hasTables()) null else meta("book") }
        val kept = book?.let { marks?.get(it) }
        val on = sql.write {
            if (!hasTables()) return@write false
            for (s in CREATE) exec(s)
            // Left paused by a restore that never said how it ended (the app was closed in between): the
            // book may have been replaced, so the conversation cannot go on.
            if (meta("paused") == "1") turnOffIn(OFF_RESTORED)
            var on = meta("on") == "1" && meta("install") == install
            // A key sealed for another device (the file came from it, or another Windows user opened it): not this
            // device's. A lock that did not answer decides nothing: the book stays as it is, asked again next time.
            val lockAnswered = try {
                if (on && meta("key") != null && keyHere() == null) { turnOffIn(OFF_RESTORED); on = false }
                // A key still in plain from before the lock existed is sealed now.
                if (on && !KeyAtRest.isWrapped(meta("key"))) keyHere()?.let { setMeta("key", KeyAtRest.store(it)) }
                true
            } catch (e: KeyLockUnavailable) { lockTrouble = e.message; false }
            if (lockAnswered) lockTrouble = null
            if (on && kept != null && kept > logCounter()) {
                turnOffIn(OFF_RESTORED)
                on = false
            }
            if (on) installTriggers() else { dropTriggers(); setMeta("on", "0") }
            // A book paired before letters existed (22 Oct 2026) gets one now.
            if (on && meta("mark") == null) meta("device")?.let { setMeta("mark", markFromDevice(it)) }
            on
        }
        if (on && marks != null) noteMark(sql, marks)
        return on
    }

    /** After a round: how far this file's log has come, kept outside it ([LogMarks]). */
    suspend fun noteMark(sql: SyncSql, marks: LogMarks) {
        val (book, n) = sql.read {
            if (!hasTables() || meta("on") != "1") (null as String?) to 0L else meta("book") to logCounter()
        }
        if (book != null) marks.put(book, n)
    }

    /** Why live sync is off in this book ([OFF_STOPPED], [OFF_RESTORED]), or null while it is on or never was. */
    suspend fun offReason(sql: SyncSql): String? = sql.read {
        if (!hasTables() || meta("on") == "1") null else meta("off_why")
    }

    // ---------------------------------------------------------- number marks

    /** This device's letter in this book's document numbers, or null while it does not sync the book. */
    suspend fun mark(sql: SyncSql): String? = sql.read {
        if (!hasTables() || meta("on") != "1") null else meta("mark")
    }

    /**
     * Every letter this device knows is taken in the book's numbers: its own, each other device's as last heard
     * ("mark:<device>", from rounds, relay messages and the offer it joined with), and each one it or the device
     * it joined from handed out to a joiner whose id it does not know yet ("markgiven:<letter>"; before 23 Oct 2026
     * only a counter, "next_mark": every letter below it).
     */
    private suspend fun SyncTx.knownMarksIn(): Set<String> {
        val out = HashSet<String>()
        meta("mark")?.let { out += it }
        for (r in rows("SELECT k, v FROM sync_meta WHERE k LIKE 'mark:%' OR k LIKE 'markgiven:%'", types = "TT")) {
            val k = r[0] as String
            val v = if (k.startsWith("markgiven:")) k.removePrefix("markgiven:") else r[1] as String?
            if (v != null && validMark(v)) out += v
        }
        val counted = meta("next_mark")?.toIntOrNull() ?: 1
        for (i in 1 until minOf(counted, 2000)) out += markAt(i)
        return out
    }

    /** The letters [knownMarksIn] holds, for an offer ([LiveWire.Offer.marks]). */
    suspend fun knownMarks(sql: SyncSql): List<String> = sql.read { if (!hasTables()) emptyList() else knownMarksIn().sorted() }

    /**
     * Notes letters another device said are taken ([LiveWire.Offer.marks] on joining; [device] null) or [device]'s
     * own letter. Never this device's own as given: it is in "mark" already.
     */
    internal suspend fun rememberMarksIn(tx: SyncTx, device: String?, letters: Collection<String>) = with(tx) {
        val mine = meta("mark")
        for (m in letters) {
            if (!validMark(m)) continue
            if (device != null) { if (meta("mark:$device") != m) setMeta("mark:$device", m) }
            else if (m != mine) setMeta("markgiven:$m", "1")
        }
    }

    /**
     * The letter for the next device that joins this book from here: the lowest that is not A, not this device's
     * own, and not one this device knows is taken ([knownMarksIn]) — 23 Oct 2026, the review report: a counter of
     * this device's own gave a phone's joiner B again when that phone had been given B itself, and the two printed
     * the same S-, R- and RK- numbers for good.
     */
    suspend fun nextJoinerMark(sql: SyncSql): String = sql.write {
        val taken = knownMarksIn() + "A"
        var n = 1
        while (markAt(n) in taken) n++
        val m = markAt(n)
        setMeta("markgiven:$m", "1")
        val counted = meta("next_mark")?.toIntOrNull() ?: 1
        setMeta("next_mark", maxOf(counted, n + 1).toString())
        m
    }

    /** 0 → A, 1 → B … 25 → Z, then Z1, Z2 …. */
    fun markAt(n: Int): String = if (n < 26) ('A' + n).toString() else "Z${n - 25}"

    /** A letter as it may stand in a number: A–Z, then up to three more letters or digits. */
    fun validMark(m: String?): Boolean = m != null && Regex("[A-Z][A-Z0-9]{0,3}").matches(m)

    /** B to Z from a device id, for a device nobody gave a letter: never the book-maker's A. */
    private fun markFromDevice(device: String): String = markAt(1 + device.hashCode().mod(25))

    /**
     * Two devices that came to the same letter (a pairing made before letters
     * were given out, 22 Oct 2026: each took one from its own id) would hand
     * out the same numbers again. Told the other's letter in a round, the
     * device with the smaller id moves to another; the other keeps its own.
     * Returns this device's new letter, or null when nothing changed.
     */
    suspend fun settleMark(sql: SyncSql, theirDevice: String, theirMark: String?): String? = sql.write {
        if (!hasTables() || meta("on") != "1" || theirMark.isNullOrBlank() || !validMark(theirMark)) return@write null
        val me = meta("device") ?: return@write null
        if (theirDevice == me) return@write null
        // Every device's letter is remembered, so a letter handed out or moved to later is never one in use.
        if (meta("mark:$theirDevice") != theirMark) setMeta("mark:$theirDevice", theirMark)
        val mine = meta("mark") ?: return@write null
        if (mine != theirMark || me >= theirDevice) return@write null
        // Away from every letter this device knows of, not only the other's and A (23 Oct 2026, the review report).
        val taken = knownMarksIn() + "A"
        var n = 1 + (me + theirDevice).hashCode().mod(25)
        var next = markAt(n)
        var tries = 0
        while (next in taken && tries < 25) { n = n % 25 + 1; next = markAt(n); tries++ }
        if (next in taken) { var m = 26; while (markAt(m) in taken) m++; next = markAt(m) }
        setMeta("mark", next)
        next
    }

    /** The book's key as this device can read it: null when it is sealed for another device (a copied file). */
    private suspend fun SyncTx.keyHere(): String? = KeyAtRest.read(meta("key"))

    /**
     * Why the device's lock last refused to answer ([KeyLockUnavailable]), or null while it answers. While set,
     * [identity] is null — live sync waits, nothing is turned off — and the screens say the lock, not the pairing,
     * is the trouble (23 Oct 2026, the second review).
     */
    @Volatile var lockTrouble: String? = null
        private set

    /** [keyHere], with a lock that did not answer noted rather than thrown: the callers' rounds simply wait. */
    private suspend fun SyncTx.keyOrWait(): String? = try {
        keyHere().also { lockTrouble = null }
    } catch (e: KeyLockUnavailable) { lockTrouble = e.message; null }

    suspend fun identity(sql: SyncSql): Identity? = sql.read {
        if (!hasTables() || meta("on") != "1") return@read null
        val book = meta("book") ?: return@read null
        val key = keyOrWait() ?: return@read null
        val device = meta("device") ?: return@read null
        Identity(book, key, device, meta("name").orEmpty())
    }

    suspend fun state(sql: SyncSql): State = sql.read {
        if (!hasTables()) return@read State(false, null, emptyList(), 0, 0)
        val on = meta("on") == "1"
        val id = run {
            val b = meta("book"); val k = keyOrWait(); val d = meta("device")
            if (on && b != null && k != null && d != null) Identity(b, k, d, meta("name").orEmpty()) else null
        }
        val peers = rows("SELECT device, name, sent, recv, host, port, seen FROM sync_peers ORDER BY seen DESC", types = "TTIITII").map {
            Peer(it[0] as String, it[1] as String?, it[2] as Long, it[3] as Long, it[4] as String?, (it[5] as Long?)?.toInt(), it[6] as Long?)
        }
        val conflicts = (rows("SELECT COUNT(*) FROM sync_conflict", types = "I").first()[0] as Long).toInt()
        val held = if (rows("SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'sync_held'", types = "T").isEmpty()) 0
            else (rows("SELECT COUNT(*) FROM sync_held", types = "I").first()[0] as Long).toInt()
        val last = logCounter()
        val acked = peers.minOfOrNull { it.sent } ?: last
        State(on, id, peers, conflicts, (last - acked).coerceAtLeast(0), held, if (on) null else meta("off_why"))
    }

    /** The highest line in this device's log: where a first copy leaves off. */
    suspend fun lastSeq(sql: SyncSql): Long = sql.read { if (!hasTables()) 0L else logCounter() }

    /** Adds or updates what this device knows of [device]. A null keeps what was there. */
    suspend fun putPeer(
        sql: SyncSql, device: String, name: String? = null, sent: Long? = null, recv: Long? = null,
        host: String? = null, port: Int? = null, seen: Long? = null
    ) = sql.write {
        exec("INSERT OR IGNORE INTO sync_peers (device) VALUES (?)", listOf(device))
        if (name != null) exec("UPDATE sync_peers SET name = ? WHERE device = ?", listOf(name, device))
        if (sent != null) exec("UPDATE sync_peers SET sent = ? WHERE device = ?", listOf(sent, device))
        if (recv != null) exec("UPDATE sync_peers SET recv = ? WHERE device = ?", listOf(recv, device))
        if (host != null) exec("UPDATE sync_peers SET host = ? WHERE device = ?", listOf(host, device))
        if (port != null) exec("UPDATE sync_peers SET port = ? WHERE device = ?", listOf(port, device))
        if (seen != null) exec("UPDATE sync_peers SET seen = ? WHERE device = ?", listOf(seen, device))
    }

    /**
     * Forgets [device]. With nobody left to read this book's log, its lines
     * are let go as well (22 Oct 2026, the review: a log with no reader grew
     * for ever); a device that joins later starts from its own pairing.
     */
    suspend fun removePeer(sql: SyncSql, device: String) = sql.write {
        exec("DELETE FROM sync_peers WHERE device = ?", listOf(device))
        setMeta("pair:$device", null)
        val left = rows("SELECT COUNT(*) FROM sync_peers", types = "I").first()[0] as Long
        if (left == 0L && meta("live_p_from") == null) {
            val top = logCounter()
            exec("DELETE FROM sync_log")
            setMeta("floor", top.toString())
        }
    }

    /**
     * The other device says it never got lines after [need] of this one's log
     * (a Gap): what this device believed it had read is let go of, so the next
     * parcel starts there again (22 Oct 2026, the review: a computer rebuilt
     * from an older copy had its pointer behind, and the phone asked at
     * 200 ms for ever, every parcel a gap). A pointer only moves back on the
     * other device's own word, sealed with the book's key.
     */
    suspend fun lowerSent(sql: SyncSql, device: String, need: Long) = sql.write {
        if (!hasTables()) return@write
        exec("UPDATE sync_peers SET sent = MIN(sent, ?) WHERE device = ?", listOf(need, device))
    }

    /** How far this device has read each of the others' logs, for its messages ("read"). */
    internal suspend fun readNow(sql: SyncSql): JSONObject = JSONObject().apply { for (p in state(sql).peers) put(p.device, p.recv) }

    /** The other device's "read" out of its message; null when it says none (an older app). */
    internal fun readOf(o: JSONObject?): Map<String, Long>? = o?.let {
        it.keys().asSequence().toList().mapNotNull { d -> it.optLong(d, -1L).takeIf { n -> n >= 0 }?.let { n -> d to n } }.toMap()
    }

    /** Tables whose rows carry money: a conflict there is said in the bell, not only in the Live sync window. */
    val MONEY_TABLES = setOf("transactions", "cashbook", "cheques", "payment_plans", "installments", "sales", "sale_items",
        "sale_payments", "sale_returns", "sale_return_items", "supplier_bills", "bill_items", "entry_items", "invoices", "invoice_items",
        "staff_payments", "stock_adjustments",
        // The drawer's counted cash (a day's close, a shift's), points spent as a discount, an order's rates (R128).
        "day_close", "shifts", "loyalty", "purchase_orders", "purchase_order_items",
        // L76 (8 Nov 2026 review): prices, scheme terms and staff pay rates are money too.
        "products", "schemes", "staff")

    /**
     * Conflicts the owner has not looked at yet in a table that carries money (both devices changed the same row), and an
     * account kept back from the other device's Delete forever ([keepFromPurge]): its newer entries are money too.
     */
    suspend fun moneyConflicts(sql: SyncSql): Int = sql.read {
        if (!hasTables()) return@read 0
        val marks = MONEY_TABLES.joinToString(",") { "?" }
        (rows("SELECT COUNT(*) FROM sync_conflict WHERE tbl IN ($marks) OR kept = '$KEPT_IN_BIN'", MONEY_TABLES.toList(), "I").first()[0] as Long).toInt()
    }

    /** The pairing [device] joined this book with (its offer's id), or null for a pairing made before there were any. */
    suspend fun peerPair(sql: SyncSql, device: String): String? = sql.read { if (!hasTables()) null else meta("pair:$device") }

    suspend fun setPeerPair(sql: SyncSql, device: String, pair: String?) = sql.write { setMeta("pair:$device", pair) }

    /** Log lines every device has read are not needed any more. */
    suspend fun prune(sql: SyncSql) = sql.write { pruneIn() }

    private suspend fun SyncTx.pruneIn() {
        var min = rows("SELECT MIN(sent) FROM sync_peers", types = "I").firstOrNull()?.get(0) as Long? ?: return
        // A pairing still waiting for the computer's yes needs every line after the one its copy was taken at.
        meta("live_p_from")?.toLongOrNull()?.let { min = minOf(min, it) }
        if (min <= 0L) return
        exec("DELETE FROM sync_log WHERE seq <= ?", listOf(min))
        val floor = meta("floor")?.toLongOrNull() ?: 0L
        if (min > floor) setMeta("floor", min.toString())
    }

    // --------------------------------------------------------------- parcels

    /**
     * One row's change: [op] "U" (here it is, as it now stands) or "D" (gone).
     * [seq] is the sender's last log line for the row in this parcel; null
     * from an older version (taken whatever was read, as before).
     */
    data class Change(val table: String, val uid: String, val op: String, val row: JSONObject?, val seq: Long? = null)

    /**
     * What one device says to another: its changes after line [from], up to
     * line [to] of its log; [more] when the log goes on past [to].
     */
    data class Parcel(
        val book: String,
        val device: String,
        val from: Long,
        val to: Long,
        val changes: List<Change>,
        val more: Boolean,
        val schema: Int = KHATA_DB_VERSION,
        val protocol: Int = PROTOCOL,
        /**
         * Payments or bills this device found twice (G-12), as (table, one uid, the other). The device whose version won
         * the clash gets its own pointer back and would never know. An older app does not read it. Under "cheques": a cheque
         * that bounced and the payment binned for it ([undoBounced]).
         */
        val twice: List<Triple<String, String, String>> = emptyList()
    ) {
        fun toJson(): JSONObject = JSONObject().apply {
            put("p", protocol); put("schema", schema); put("book", book); put("dev", device)
            put("from", from); put("to", to); put("more", more)
            put("c", JSONArray().apply {
                changes.forEach { ch ->
                    put(JSONObject().apply {
                        put("t", ch.table); put("u", ch.uid); put("o", ch.op)
                        if (ch.row != null) put("r", ch.row)
                        if (ch.seq != null) put("s", ch.seq)
                    })
                }
            })
            if (twice.isNotEmpty()) put("twice", JSONArray().apply { twice.forEach { (t, a, b) -> put(JSONArray(listOf(t, a, b))) } })
        }

        companion object {
            fun of(o: JSONObject): Parcel {
                val protocol = o.optInt("p", -1)
                val schema = o.optInt("schema", -1)
                // A parcel of another protocol or schema is read only as far as its head (SyncSkewTest, 24 Nov 2026): its
                // changes may be shaped in any way this version does not know, and reading them threw — a relay parcel
                // that threw was passed over unnoticed, the cursor moved and the screen said "Live". [skewOf] says why
                // it is refused instead.
                if (protocol != PROTOCOL || schema != KHATA_DB_VERSION) {
                    return Parcel(
                        book = o.optString("book"), device = o.optString("dev"), from = o.optLong("from"), to = o.optLong("to"),
                        changes = emptyList(), more = o.optBoolean("more", false), schema = schema, protocol = protocol
                    )
                }
                val arr = o.getJSONArray("c")
                val changes = (0 until arr.length()).map { i ->
                    val c = arr.getJSONObject(i)
                    Change(c.getString("t"), c.getString("u"), c.getString("o"), c.optJSONObject("r"), if (c.has("s")) c.getLong("s") else null)
                }
                return Parcel(
                    book = o.getString("book"), device = o.getString("dev"), from = o.getLong("from"), to = o.getLong("to"),
                    changes = changes, more = o.optBoolean("more", false), schema = schema, protocol = protocol,
                    twice = o.optJSONArray("twice")?.let { a ->
                        (0 until a.length()).mapNotNull { i -> a.optJSONArray(i)?.takeIf { it.length() == 3 }?.let { Triple(it.getString(0), it.getString(1), it.getString(2)) } }
                    }.orEmpty()
                )
            }
        }
    }

    /**
     * Asked for lines this device has already let go (the asker's own book
     * went back to an older copy): sending what is left would be a silent
     * loss, so nothing is sent and the two devices must be joined again.
     */
    class Lost(val after: Long, val floor: Long) : Exception("asked for lines after $after; kept only after $floor")

    /** A column as the book declares it. */
    private class Col(val name: String, val type: Char, val notNull: Boolean)

    private suspend fun SyncTx.columns(table: String, cache: MutableMap<String, List<Col>>): List<Col> =
        cache.getOrPut(table) {
            rows("PRAGMA table_info($table)", types = "ITTITI").map { r ->
                val declared = (r[2] as String?).orEmpty().uppercase()
                val type = when {
                    "INT" in declared -> 'I'
                    "REAL" in declared || "FLOA" in declared || "DOUB" in declared -> 'R'
                    else -> 'T'
                }
                Col(r[1] as String, type, (r[3] as Long?) == 1L)
            }
        }

    /** The columns of [t] that travel: all but the local id and file paths. */
    private suspend fun SyncTx.travelling(t: SyncSchema.Table, cache: MutableMap<String, List<Col>>): List<Col> =
        columns(t.name, cache).filter { it.name != "id" && it.name !in t.localOnly }

    /** The SELECT list of [cols] of [t] (aliased s), every pointer read as the uid of the row it names. */
    private fun selectList(t: SyncSchema.Table, cols: List<Col>): String = cols.joinToString(", ") { c ->
        val target = t.fks[c.name]
        if (target != null) "(SELECT x.uid FROM `$target` x WHERE x.id = s.`${c.name}`)" else "s.`${c.name}`"
    }

    private fun typesOf(t: SyncSchema.Table, cols: List<Col>): String =
        String(CharArray(cols.size) { i -> if (t.fks[cols[i].name] != null) 'T' else cols[i].type })

    private fun jsonOf(cols: List<Col>, r: Array<Any?>): JSONObject {
        val o = JSONObject()
        cols.forEachIndexed { i, c -> o.put(c.name, r[i] ?: JSONObject.NULL) }
        return o
    }

    /** The local id of the row whose uid is [uid] in [table] — directly, or through an alias. */
    private suspend fun SyncTx.idOf(table: String, uid: String): Long? {
        rows("SELECT id FROM `$table` WHERE uid = ? LIMIT 1", listOf(uid), "I").firstOrNull()?.let { return it[0] as Long }
        val local = rows("SELECT local FROM sync_alias WHERE tbl = ? AND remote = ?", listOf(table, uid), "T").firstOrNull()?.get(0) as String?
            ?: return null
        return rows("SELECT id FROM `$table` WHERE uid = ? LIMIT 1", listOf(local), "I").firstOrNull()?.get(0) as Long?
    }

    /** [uid] of [table] as this device knows it (its alias, when it has one). */
    private suspend fun SyncTx.localUid(table: String, uid: String): String =
        rows("SELECT local FROM sync_alias WHERE tbl = ? AND remote = ?", listOf(table, uid), "T").firstOrNull()?.get(0) as String? ?: uid

    /** The row [uid] of [t] as it travels: no id, no file paths, every pointer a uid. Null when there is no such row. */
    private suspend fun SyncTx.rowOut(t: SyncSchema.Table, uid: String, cache: MutableMap<String, List<Col>>): JSONObject? {
        val cols = travelling(t, cache)
        val r = rows(
            "SELECT ${selectList(t, cols)} FROM `${t.name}` s WHERE s.`${t.idColumn}` = ? LIMIT 1", listOf(uid), typesOf(t, cols)
        ).firstOrNull() ?: return null
        val o = jsonOf(cols, r)
        // A pointer still waiting for its row is empty here; sent so, it cleared the good one on the device that wrote it (R3a-26).
        if (t.fks.isNotEmpty()) for (w in rows("SELECT col, tuid FROM sync_pending WHERE tbl = ? AND uid = ?", listOf(t.name, uid), "TT")) {
            val col = w[0] as String
            if (o.has(col) && o.isNull(col)) o.put(col, w[1])
        }
        return o
    }

    /**
     * This device's changes after line [after] of its log, at most [PAGE]
     * lines: each row once, where it first changed, as it stands now (a row
     * changed five times travels once). A row gone since travels as gone.
     * Throws [Lost] when lines after [after] were already let go.
     */
    suspend fun export(sql: SyncSql, after: Long, page: Int = PAGE): Parcel = sql.read {
        val id = run {
            val b = meta("book") ?: error("live sync is off")
            val d = meta("device") ?: error("live sync is off")
            b to d
        }
        val floor = meta("floor")?.toLongOrNull() ?: 0L
        if (after < floor) throw Lost(after, floor)
        val lines = rows("SELECT seq, tbl, uid, op FROM sync_log WHERE seq > ? ORDER BY seq LIMIT ?", listOf(after, page.toLong()), "ITTT")
        if (lines.isEmpty()) return@read Parcel(id.first, id.second, after, after, emptyList(), false)
        val order = LinkedHashMap<String, Pair<String, String>>()
        val ops = HashMap<String, String>()
        val lastSeq = HashMap<String, Long>()
        for (l in lines) {
            val key = (l[1] as String) + "\u0000" + (l[2] as String)
            if (key !in order) order[key] = (l[1] as String) to (l[2] as String)
            ops[key] = l[3] as String
            lastSeq[key] = l[0] as Long
        }
        val cache = HashMap<String, List<Col>>()
        val changes = ArrayList<Change>()
        for ((key, tu) in order) {
            val t = SyncSchema.table(tu.first) ?: continue
            if (t.keyed && tu.second in BookSettings.ACCESS_KEYS) continue
            val seq = lastSeq[key]
            if (ops[key] == "D") {
                // Still here after all (removed, then made again with the same uid): it travels as it stands.
                val row = rowOut(t, tu.second, cache)
                changes.add(if (row == null) Change(t.name, tu.second, "D", null, seq) else Change(t.name, tu.second, "U", row, seq))
            } else {
                // Not here any more: a later "D" line says so, or the row's uid moved to the one
                // it met on another device, and its new uid is in the log already.
                // A product that became another one travels under its old uid too, as the row it is now (BC-3015).
                val row = rowOut(t, tu.second, cache)
                    ?: (if (t.name == PRODUCTS) localUid(t.name, tu.second).takeIf { it != tu.second }?.let { rowOut(t, it, cache) } else null) ?: continue
                changes.add(Change(t.name, tu.second, "U", row, seq))
            }
        }
        val to = lines.last()[0] as Long
        Parcel(id.first, id.second, after, to, changes, lines.size == page, twice = twiceAfter(after))
    }

    /**
     * Why [p] cannot be written by this version, or null when it can: another parcel protocol or another database
     * schema ("protocol 2", "schema 45" — the sender's own numbers). Two devices must run the same schema to sync
     * (lesson 20: a pushed schema version is frozen), so both refuse each other until both are updated.
     */
    fun skewOf(p: Parcel): String? = when {
        p.protocol != PROTOCOL -> "protocol ${p.protocol}"
        p.schema != KHATA_DB_VERSION -> "schema ${p.schema}"
        else -> null
    }

    /** True for a refusal [skewOf] words: the other device runs another version, so updating is what mends it. */
    fun needsUpdate(why: String?): Boolean = why != null && (why.startsWith("schema") || why.startsWith("protocol"))

    /**
     * What a refusal of [why] says when it is told to the sender: this device's own number, not the sender's own back to
     * it ("schema 46" from a computer on 46 to a phone on 45 — the phone's screen names the other device's version).
     */
    fun oursFor(why: String): String = if (why.startsWith("protocol")) "protocol $PROTOCOL" else "schema $KHATA_DB_VERSION"

    private const val SKEW = "live_skew:"

    /**
     * A refused parcel is remembered per device ("live_skew:<device>" = "<why>|<seen at>") so a screen can say that
     * this peer needs an update, instead of "never heard" (a refused parcel does not count as hearing the peer: its
     * pointers and [Peer.seen] stay as they were, so nothing is resent to it in a loop). Only a device this book
     * knows is noted — a stranger with the book's key writes nothing. Cleared by the next parcel that is taken.
     */
    internal suspend fun noteSkew(sql: SyncSql, p: Parcel, why: String, now: Long) {
        sql.write {
            if (!hasTables() || meta("book") != p.book) return@write
            if (rows("SELECT 1 FROM sync_peers WHERE device = ?", listOf(p.device), "I").isEmpty()) return@write
            setMeta(SKEW + p.device, "$why|$now")
        }
    }

    /** The devices whose last parcel this version refused, with the reason ("schema 45"): they need an update, or this one does. */
    suspend fun skewed(sql: SyncSql): Map<String, String> = sql.read {
        if (!hasTables()) return@read emptyMap()
        rows("SELECT k, v FROM sync_meta WHERE k LIKE 'live\\_skew:%' ESCAPE '\\'", types = "TT")
            .associate { (it[0] as String).removePrefix(SKEW) to (it[1] as String? ?: "").substringBefore('|') }
    }

    /** How a parcel went in. */
    sealed interface Applied {
        /** Written: [rows] changes landed; this device has now read the sender's log up to [to]. */
        data class Done(val rows: Int, val conflicts: Int, val to: Long) : Applied
        /** Not this book, or another version of the app: nothing written. */
        data class Refused(val why: String) : Applied
        /** The parcel starts after a line this device never got: ask again from [need]. */
        data class Gap(val need: Long) : Applied
    }

    /**
     * [p] from a peer written in — the only way a parcel goes into a book —, with this device's pointers for that
     * peer read and moved in the same transaction (22 Oct 2026, the review: on the
     * computer the WiFi round and the relay ran at once, each read the same
     * pointer, and the slower one moved it back — so changes were written a
     * second time over newer edits). [theirAck] is how far that device has
     * read this one's log (null: not said, as before). Refused for a device
     * this book does not know.
     *
     * [theirAck] may be held low on purpose while a device joins (LiveCrew), so lines are not let go; [theirRead] is how
     * far that device has really read, which is what tells a clash from an answer (22 Dec 2026, H7-02). [readOf] is the
     * same for every device it knows ([overtaken]). Both null from an older app: as before.
     */
    suspend fun applyFrom(
        sql: SyncSql, p: Parcel, theirAck: Long?, now: Long = System.currentTimeMillis(),
        name: String? = null, host: String? = null, port: Int? = null, theirRead: Long? = null, readOf: Map<String, Long>? = null
    ): Applied {
        skewOf(p)?.let { why -> noteSkew(sql, p, why, now); return Applied.Refused(why) }
        val result = sql.write {
            val peer = rows("SELECT sent, recv FROM sync_peers WHERE device = ?", listOf(p.device), "II").firstOrNull()
                ?: return@write Applied.Refused("unknown device")
            if (meta("book") != p.book) return@write Applied.Refused("another book")
            // Paused for a restore, or turned off, since this round began (R3a-25): its rows are the old book's.
            if (meta("on") != "1") return@write Applied.Refused(OFF)
            val sent = peer[0] as Long
            val recv = peer[1] as Long
            val ack = theirAck ?: sent
            val r = when {
                p.from > recv -> Applied.Gap(recv)
                p.to <= recv -> Applied.Done(0, 0, recv)
                else -> applyIn(p, recv, maxOf(ack, theirRead ?: 0L), now, readOf)
            }
            // This device speaks this version's words again: a note that it did not is cleared (see [skewed]).
            setMeta(SKEW + p.device, null)
            val newRecv = if (r is Applied.Done) maxOf(recv, r.to) else recv
            val newSent = maxOf(sent, minOf(ack, logCounter()))
            exec("UPDATE sync_peers SET recv = ?, sent = ?, seen = ? WHERE device = ?", listOf(newRecv, newSent, now, p.device))
            if (name != null) exec("UPDATE sync_peers SET name = ? WHERE device = ?", listOf(name, p.device))
            if (host != null) exec("UPDATE sync_peers SET host = ? WHERE device = ?", listOf(host, p.device))
            if (port != null) exec("UPDATE sync_peers SET port = ? WHERE device = ?", listOf(port, p.device))
            pruneIn()
            r
        }
        if (result is Applied.Done && result.rows > 0) changed.value = changed.value + 1
        return result
    }

    private suspend fun SyncTx.applyIn(sent: Parcel, recv: Long, sentToThem: Long, now: Long, readOf: Map<String, Long>?): Applied {
        // A due day written in another time zone is taken as this device keeps it, its own rows first ([DueDays]).
        val p = sent.copy(changes = sent.changes.map { c -> DueDays.inRow(c.table, c.row).let { if (it === c.row) c else c.copy(row = it) } })
        if (meta("book") != p.book) return Applied.Refused("another book")
        val mine = meta("device").orEmpty()
        exec("INSERT INTO sync_mute (one) VALUES (1)")
        with(DueDays) { followIn(p.changes.mapTo(HashSet()) { it.table }) }
        val cache = HashMap<String, List<Col>>()
        var written = 0
        var conflicts = 0
        // A change at or below what was read of the sender already landed (rule 6).
        var waiting: List<Change> = p.changes.filter { c -> c.seq == null || c.seq > recv }
        // A parent's goods lines changed on both devices: one set is kept whole (E8, 23 Oct 2026).
        val (setRules, setKept) = lineSetRules(waiting, p.device, mine, sentToThem, now, cache)
        conflicts += setKept
        // Two payments for one cheque, two bills for one order: looked for before this book's own pointer is written over.
        val doubles = twoFromOne(waiting, cache)
        // A cheque cleared on one side and bounced on the other: its payment, read before the row is written over.
        val bounced = clearedAndBounced(waiting, cache)
        // A cheque cleared on one side and pending on the other, with that payment (B-10).
        val takenBack = clearedAndPending(waiting, cache)
        // Accounts that are customers here and suppliers there, or the other way (BC-1578, BC-2904).
        val turned = turned(waiting)
        noteTypeChanges(p.device)
        // An account, bill or plan deleted for good there while this book has rows of it they never saw (B-03).
        val (stay, keptBack) = keepFromPurge(waiting, p.device, sentToThem, now, cache)
        conflicts += keptBack
        waiting = returningFirst(waiting)
        if (stay.isNotEmpty()) waiting = waiting.filter { it.op != "D" || (it.table + "\u0000" + it.uid) !in stay }
        // Only a book of three devices needs to know whose word a row stands as.
        val third = (rows("SELECT COUNT(*) FROM sync_peers", types = "I").first()[0] as Long) > 1
        if (third) {
            exec(WRITER)
            exec("DELETE FROM sync_writer WHERE at < ?", listOf(now - WRITER_KEEP_MS))
        }
        val coming = Coming(waiting.filter { it.table == PRODUCTS }.associate { localUid(PRODUCTS, it.uid) to it.row?.let { o -> jsonValue(o, NAME_KEY) }?.toString() }, p.more)
        while (waiting.isNotEmpty()) {
            val next = ArrayList<Change>()
            for (c in waiting) {
                if (third && overtaken(c, p.device, readOf, now, cache)) { unhold(c); continue }
                when (val r = tryOne(c, p.device, mine, sentToThem, now, cache, setRules[c.table + "\u0000" + c.uid], coming)) {
                    One.Later -> next.add(c)
                    is One.Wrote -> {
                        written++; if (r.conflict) conflicts++; unhold(c)
                        if (third && !r.mineKept) wroteBy(c, p.device, readOf, now)
                    }
                    One.Skipped -> { unhold(c); if (third && c.op == "D") wroteBy(c, p.device, readOf, now) }
                    One.Unwritable -> hold(c, p.device, sentToThem, now)
                }
            }
            if (next.size == waiting.size) {
                // What they belong to is not here: kept aside and tried again later, the rest goes on.
                for (c in next) hold(c, p.device, sentToThem, now)
                break
            }
            waiting = next
        }
        resolvePending()
        written += retryHeld(mine, now, cache)
        keepWhatHeWas(turned, sentToThem)
        takenBeforeTheyHeard(p.changes, recv, sentToThem)
        conflicts += counterChecks(p, now, cache)
        addUpJobs(p)
        conflicts += onePieceTwice(p, sentToThem, now, cache)
        // Only a pair of the two tables that can stand twice is read out of a parcel: the name goes into the query.
        val said = p.twice.filter { (t, _, _) -> MAKES_ONE.values.any { it.second == t } }.map { (t, a, b) -> Triple(t, localUid(t, a), b) }
        conflicts += tellTwoFromOne((doubles + said).distinct(), said.toSet(), p.device, now, cache)
        takenBack.forEach { (cheque, payment) -> keepTakenBack(cheque, payment) }
        for ((cheque, payment) in bounced) if (undoBounced(cheque, payment, false, p.device, now, cache)) conflicts++
        for ((t, cheque, payment) in p.twice) if (t == "cheques" && undoBounced(localUid(t, cheque), localUid("transactions", payment), true, p.device, now, cache)) conflicts++
        // A supplier bill deleted for good there takes its goods lines here, and what was sold from them pointed into
        // nothing: every later backup of this book then refused to restore (22 Dec 2026, H6-01). A pointer whose row is
        // only late is NULL already and waits in sync_pending, so nothing that is coming is cut. Muted, as the parcel is:
        // the other device mends its own.
        PointerMend.SQL.forEach { exec(it) }
        exec("DELETE FROM sync_mute")
        return Applied.Done(written, conflicts, p.to)
    }

    // ------------------------------------------------------------ three devices, one row (H7-01)

    /** How long [WRITER]'s marks are kept; a device silent for longer starts again from a copy anyway. */
    private const val WRITER_KEEP_MS = 60L * 24 * 60 * 60_000L // 24 h on purpose

    private suspend fun SyncTx.wroteBy(c: Change, from: String, readOf: Map<String, Long>?, now: Long) {
        val seq = c.seq ?: return
        exec(
            "INSERT OR REPLACE INTO sync_writer (tbl, uid, device, seq, op, acks, mine, at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
            listOf(c.table, localUid(c.table, c.uid), from, seq, c.op, readOf?.let { JSONObject(it as Map<*, *>).toString() }, logCounter(), now)
        )
    }

    /**
     * Whether [from]'s change has been answered already by a THIRD device whose word the row stands as here. Each pair of
     * devices settles a clash between its own two versions, so the third took whichever parcel came last and could keep
     * another amount than the other two, with no conflict shown. Two cases:
     *  - the row's last writer had read past this change when it wrote: it knew this version and replaced it;
     *  - neither knew of the other's: decided between those two devices, by the very rule they use (a removal or the bin
     *    wins, else the higher device id), so all three end alike. The losing version is kept for the owner.
     * With nothing said of what each had read (an older app), or once this device wrote the row itself, only the first
     * case can still be told; the rest goes on as before.
     */
    private suspend fun SyncTx.overtaken(c: Change, from: String, readOf: Map<String, Long>?, now: Long, cache: MutableMap<String, List<Col>>): Boolean {
        val seq = c.seq ?: return false
        val t = SyncSchema.table(c.table) ?: return false
        val uid = localUid(c.table, c.uid)
        val m = rows("SELECT device, seq, op, acks, mine FROM sync_writer WHERE tbl = ? AND uid = ?", listOf(c.table, uid), "TITTI").firstOrNull() ?: return false
        val writer = m[0] as String
        if (writer == from) return false
        val knew = (m[3] as String?)?.let { runCatching { JSONObject(it) }.getOrNull() }?.optLong(from, -1L) ?: -1L
        if (knew >= seq) return true
        val heard = readOf?.get(writer) ?: return false
        if (heard >= (m[1] as Long) || knew < 0L) return false
        if (rows("SELECT 1 FROM sync_log WHERE tbl = ? AND uid = ? AND seq > ? LIMIT 1", listOf(c.table, uid, m[4]), "I").isNotEmpty()) return false
        // Neither had read the other's.
        if (c.op == "D") return false
        if (m[2] == "D") { keepAside(c.table, uid, now, from, KEEP_MINE, c.row?.toString()); return true }
        val here = rowOut(t, uid, cache) ?: return false
        val row = c.row ?: return false
        if (sameRow(row, here)) return false
        val hereStays = when {
            inBin(row) != inBin(here) -> inBin(here)
            c.table == "cheques" && chequeWeight(row) != chequeWeight(here) -> chequeWeight(here) > chequeWeight(row)
            else -> writer > from
        }
        keepAside(c.table, uid, now, from, if (hereStays) KEEP_MINE else KEEP_THEIRS, (if (hereStays) row else here).toString())
        return hereStays
    }

    private val COUNTER_TABLES = setOf("sales", "sale_items", "sale_returns", "sale_return_items")

    /**
     * The counter's own rules, checked again once another device's changes are in (23 Oct 2026, the review
     * report, R31): a void refuses a ticket with a return, and a line may not come back more than it was sold —
     * but each device checked only its own copy, so a void on one and a return on the other (or a return of the
     * last two bags on each) both stood after the next round. Nothing is undone here (both devices decide alike
     * only for one row, and money was already handed over); each hit is kept as a conflict ("both" kept), so the
     * bell's money row ([moneyConflicts]) and the computer's window show it on every device that took it.
     * Only the tickets this parcel touched are read, and a hit already noted is not noted again.
     */
    private suspend fun SyncTx.counterChecks(p: Parcel, now: Long, cache: MutableMap<String, List<Col>>): Int {
        val sales = HashSet<Long>()
        for (c in p.changes) {
            if (c.table !in COUNTER_TABLES || c.op != "U") continue
            val id = idOf(c.table, c.uid) ?: continue
            val sale: Long? = when (c.table) {
                "sales" -> id
                "sale_return_items" -> rows(
                    "SELECT r.saleId FROM sale_return_items ri JOIN sale_returns r ON r.id = ri.returnId WHERE ri.id = ?", listOf(id), "I"
                ).firstOrNull()?.get(0) as Long?
                else -> rows("SELECT saleId FROM `${c.table}` WHERE id = ?", listOf(id), "I").firstOrNull()?.get(0) as Long?
            }
            if (sale != null) sales += sale
        }
        if (sales.isEmpty()) return 0
        var found = 0
        for (part in sales.toList().chunked(400)) {
            val ids = part.joinToString(",") { "?" }
            val voided = rows(
                "SELECT s.uid FROM sales s WHERE s.id IN ($ids) AND s.status = 'void' AND s.uid IS NOT NULL AND EXISTS " +
                    "(SELECT 1 FROM sale_returns r WHERE r.saleId = s.id AND r.status = 'done' AND r.isDeleted = 0)",
                part, "T"
            )
            for (r in voided) if (noteCounter("sales", r[0] as String, PROBLEM_VOID_RETURN, p.device, now, cache)) found++
            val over = rows(
                "SELECT si.uid FROM sale_items si WHERE si.saleId IN ($ids) AND si.isDeleted = 0 AND si.uid IS NOT NULL AND " +
                    "(SELECT COALESCE(SUM(ri.quantity), 0) FROM sale_return_items ri JOIN sale_returns r ON r.id = ri.returnId " +
                    "WHERE ri.saleItemId = si.id AND ri.isDeleted = 0 AND r.status = 'done' AND r.isDeleted = 0) > si.quantity + 0.000001",
                part, "T"
            )
            for (r in over) if (noteCounter("sale_items", r[0] as String, PROBLEM_OVER_RETURN, p.device, now, cache)) found++
            // One held ticket rung up on two devices before either heard of the other (17 Nov 2026, the audit's L002):
            // every done sale of one held name ([Sale.heldUid]) after the first is noted — the first by uid, so both
            // devices note the very same rows. Nothing is voided here: money was taken at both counters.
            val roots = rows(
                "SELECT DISTINCT s.heldUid FROM sales s WHERE s.id IN ($ids) AND s.heldUid IS NOT NULL AND s.status = 'done' AND s.isDeleted = 0",
                part, "T"
            )
            for (root in roots) {
                val twins = rows(
                    "SELECT uid FROM sales WHERE heldUid = ? AND status = 'done' AND isDeleted = 0 AND uid IS NOT NULL ORDER BY uid",
                    listOf(root[0] as String), "T"
                )
                for (r in twins.drop(1)) if (noteCounter("sales", r[0] as String, PROBLEM_HELD_TWICE, p.device, now, cache)) found++
            }
        }
        return found
    }

    internal const val PROBLEM_VOID_RETURN = "a return stands against this voided ticket"
    internal const val PROBLEM_OVER_RETURN = "returned more than was sold"
    internal const val PROBLEM_HELD_TWICE = "one held ticket rung up on two devices"
    internal const val PROBLEM_SERIAL = "one piece sold on two devices"

    /**
     * Two devices each put a part on one job card: both lines stand, and the card's row says one device's total. The open cards this
     * parcel touched are added up again from their lines, on every device alike and as the counter adds them (BC-3849). Muted.
     */
    private suspend fun SyncTx.addUpJobs(p: Parcel) {
        val cards = HashSet<Long>()
        for (c in p.changes) if (c.op == "U") when (c.table) {
            "sales" -> if (c.row?.let { jsonValue(it, "jobState") } != null) idOf("sales", c.uid)?.let { cards += it }
            "sale_items" -> idOf("sale_items", c.uid)?.let { id ->
                (rows("SELECT s.id FROM sale_items i JOIN sales s ON s.id = i.saleId WHERE i.id = ? AND s.jobState IS NOT NULL", listOf(id), "I").firstOrNull()?.get(0) as Long?)?.let { cards += it }
            }
        }
        for (id in cards) {
            val s = rows("SELECT discountAmount, taxPercent, grandTotal FROM sales WHERE id = ? AND status = 'held' AND jobState IS NOT NULL", listOf(id), "RRR").firstOrNull() ?: continue
            val lines = rows("SELECT quantity, rate, discount, taxRate, taxIncluded FROM sale_items WHERE saleId = ? AND isDeleted = 0 ORDER BY lineNo, uid", listOf(id), "RRRRI").map { r ->
                SaleItem(saleId = id, itemName = "", quantity = r[0] as Double? ?: 0.0, rate = r[1] as Double? ?: 0.0, discount = r[2] as Double? ?: 0.0,
                    taxRate = r[3] as Double?, taxIncluded = (r[4] as Long?)?.let { it != 0L })
            }
            if (lines.any { !it.quantity.isFinite() || !it.rate.isFinite() || !it.discount.isFinite() }) continue
            val t = SaleMath.totals(lines, s[0] as Double? ?: 0.0, s[1] as Double?)
            if (t.grandTotal != s[2]) exec("UPDATE sales SET subtotal = ?, taxAmount = ?, grandTotal = ? WHERE id = ?", listOf(t.subtotal, t.tax, t.grandTotal, id))
        }
    }

    /**
     * One phone's number on two bills, each made before its device had heard of the other's: kept for the owner, as a held ticket rung up
     * twice is. A piece sold again with his yes was sold by a device that knew of the first bill, and is not told of (BC-3850).
     */
    private suspend fun SyncTx.onePieceTwice(p: Parcel, sentToThem: Long, now: Long, cache: MutableMap<String, List<Col>>): Int {
        val came = p.changes.filter { it.table == "sale_items" && it.op == "U" && it.row?.let { r -> jsonValue(r, "serials") } != null }
        if (came.isEmpty()) return 0
        val theirs = came.mapTo(HashSet()) { localUid("sale_items", it.uid) }
        class Piece(val uid: String, val line: Long, val sale: Long, val root: String?)
        val done = "FROM sale_items i JOIN sales s ON s.id = i.saleId WHERE i.serials IS NOT NULL AND i.isDeleted = 0 AND s.isDeleted = 0 AND s.status = 'done'"
        val mine = HashMap<String, Piece>()
        for (r in rows("SELECT i.uid, i.id, i.saleId, s.heldUid, i.serials $done AND i.uid IN (SELECT uid FROM sync_log WHERE tbl = 'sale_items' AND seq > ?)", listOf(sentToThem), "TIITT")) {
            val uid = r[0] as String
            if (uid !in theirs) for (n in Serials.of(r[4] as String?)) mine[n] = Piece(uid, r[1] as Long, r[2] as Long, r[3] as String?)
        }
        if (mine.isEmpty()) return 0
        suspend fun isBack(line: Long, n: String) = rows(
            "SELECT i.serials FROM sale_return_items i JOIN sale_returns r ON r.id = i.returnId WHERE i.saleItemId = ? AND i.isDeleted = 0 AND r.isDeleted = 0 AND r.status = 'done'", listOf(line), "T"
        ).any { n in Serials.of(it[0] as String?) }
        var found = 0
        for (uid in theirs) for (r in rows("SELECT i.id, i.saleId, s.heldUid, i.serials $done AND i.uid = ?", listOf(uid), "IITT")) for (n in Serials.of(r[3] as String?)) {
            val m = mine[n] ?: continue
            if (m.sale == r[1] || m.root != null && m.root == r[2] || isBack(m.line, n) || isBack(r[0] as Long, n)) continue
            if (noteCounter("sale_items", maxOf(uid, m.uid), PROBLEM_SERIAL, p.device, now, cache)) found++
        }
        return found
    }

    // ------------------------------------------------------------ one payment written on two devices (G-12)

    /** What the owner reads beside a payment or bill that stands twice ([ConflictWords] says it in his language). */
    internal const val PROBLEM_TWICE = "this payment stands twice"

    /** The same, once the second payment of a cheque was put in the Recycle Bin ([keepOnePayment]). */
    internal const val PROBLEM_ONE_KEPT = "one payment of this cheque kept, the other in the bin"

    /** A payment binned because its cheque bounced on the other device ([undoBounced]). */
    internal const val PROBLEM_BOUNCED = "this cheque bounced on the other device, its payment is in the bin"

    /** A row that makes ONE money row and points at it: the pointer, and the table it names. */
    private val MAKES_ONE: Map<String, Pair<String, String>> = mapOf(
        "cheques" to ("ledgerEntryId" to "transactions"),
        "purchase_orders" to ("billId" to "supplier_bills")
    )

    /**
     * One cheque cleared, or one order received, on two devices before either heard of the other: each made its own
     * payment or bill, the row can point at only one, and the other stood in the ledger with no word. Each pair (table,
     * this book's uid, theirs) is read here, before the parcel is written; [tellTwoFromOne] says it after.
     */
    private suspend fun SyncTx.twoFromOne(changes: List<Change>, cache: MutableMap<String, List<Col>>): List<Triple<String, String, String>> {
        val out = ArrayList<Triple<String, String, String>>()
        for (c in changes) {
            val (col, target) = MAKES_ONE[c.table] ?: continue
            val theirs = c.row?.let { jsonValue(it, col) }?.toString() ?: continue
            val t = SyncSchema.table(c.table) ?: continue
            val ours = rowOut(t, localUid(c.table, c.uid), cache)?.let { jsonValue(it, col) }?.toString() ?: continue
            if (ours != localUid(target, theirs)) out.add(Triple(target, ours, theirs))
        }
        return out
    }

    /**
     * The pairs of [twoFromOne] are told to the owner, once each: the higher uid of the two, so every device names the
     * same row. A cheque's second payment goes to the Recycle Bin ([keepOnePayment]); two bills of one order, or two
     * payments that do not say the same, both stay: which one is right is his to say.
     */
    private suspend fun SyncTx.tellTwoFromOne(pairs: List<Triple<String, String, String>>, said: Set<Triple<String, String, String>>, from: String, now: Long, cache: MutableMap<String, List<Col>>): Int {
        var told = 0
        for ((table, a, b) in pairs) {
            val other = localUid(table, b)
            // Already in the bin and no device said it stood twice: a clearing taken back and the cheque cleared again ([KhataDao.takeBackClearing]).
            val old = table == "transactions" && Triple(table, a, b) !in said &&
                rows("SELECT 1 FROM transactions WHERE uid IN (?, ?) AND isDeleted = 1", listOf(a, other), "I").isNotEmpty()
            if (table == "transactions" && keepOnePayment(minOf(a, other), maxOf(a, other), now)) {
                if (old) continue
                if (noteCounter(table, maxOf(a, other), PROBLEM_ONE_KEPT, from, now, cache)) {
                    told++
                    setMeta(TWICE + listOf(table, a, other).joinToString(":"), logCounter().toString())
                }
                continue
            }
            val live = rows("SELECT COUNT(*) FROM `$table` WHERE uid IN (?, ?) AND isDeleted = 0", listOf(a, localUid(table, b)), "I").first()[0] as Long
            if (live == 2L && noteCounter(table, maxOf(a, localUid(table, b)), PROBLEM_TWICE, from, now, cache)) {
                told++
                // Said on to whoever has not read this device's log up to here ([twiceAfter]).
                setMeta(TWICE + listOf(table, a, localUid(table, b)).joinToString(":"), logCounter().toString())
            }
        }
        return told
    }

    /**
     * One cheque is paid once (the owner, 22 Dec 2026, H7-04): of its two payments [keep], the LOWER uid, stays and [bin]
     * goes to the Recycle Bin, where he can still see and restore it. By uid, never by whose parcel came first or whose
     * cheque row won, so two or three devices that each settle it alone settle it alike and never bin both. The cheque is
     * pointed at the payment kept. Only when the two say the same (party, side, amount) and [keep] stands: anything else
     * is his to decide, and false is returned. Both rows go into this device's log, so an older app hears of it too.
     */
    private suspend fun SyncTx.keepOnePayment(keep: String, bin: String, now: Long): Boolean {
        val found = rows("SELECT uid, id, partyId, isGiven, amount, isDeleted, timestamp FROM transactions WHERE uid IN (?, ?)", listOf(keep, bin), "TIIIRII")
        val k = found.firstOrNull { it[0] == keep } ?: return false
        val b = found.firstOrNull { it[0] == bin } ?: return false
        if (k[5] != 0L || k[2] != b[2] || k[3] != b[3] || !Money.same(k[4] as Double, b[4] as Double)) return false
        val cheques = rows("SELECT uid FROM cheques WHERE ledgerEntryId = ? AND uid IS NOT NULL", listOf(b[1]), "T")
        if (cheques.isNotEmpty()) {
            exec("UPDATE cheques SET ledgerEntryId = ? WHERE ledgerEntryId = ?", listOf(k[1], b[1]))
            cheques.forEach { note("cheques", it[0] as String, "U") }
        }
        if (b[5] == 0L) {
            val at = binnedAt(maxOf(k[6] as Long, b[6] as Long), now)
            exec("UPDATE transactions SET isDeleted = 1, deletedAt = ? WHERE id = ?", listOf(at, b[1]))
            note("transactions", bin, "U")
        }
        return true
    }

    /**
     * The cheques of [changes] cleared on one side and bounced on the other, with the payment the clearing made (both by
     * this book's uids). Read before the parcel is written: whichever version loses, its pointer is gone after.
     */
    private suspend fun SyncTx.clearedAndBounced(changes: List<Change>, cache: MutableMap<String, List<Col>>): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        for (c in changes) {
            if (c.table != "cheques") continue
            val row = c.row ?: continue
            val t = SyncSchema.table(c.table) ?: continue
            val uid = localUid(c.table, c.uid)
            val here = rowOut(t, uid, cache) ?: continue
            val cleared = when {
                chequeStatus(row) == ChequeStatus.CLEARED && chequeStatus(here) == ChequeStatus.BOUNCED -> row
                chequeStatus(row) == ChequeStatus.BOUNCED && chequeStatus(here) == ChequeStatus.CLEARED -> here
                else -> continue
            }
            jsonValue(cleared, "ledgerEntryId")?.let { out.add(uid to localUid("transactions", it.toString())) }
        }
        return out
    }

    /** As [clearedAndBounced], for a cheque that is cleared on one side and pending on the other. */
    private suspend fun SyncTx.clearedAndPending(changes: List<Change>, cache: MutableMap<String, List<Col>>): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        for (c in changes) {
            if (c.table != "cheques") continue
            val row = c.row ?: continue
            val t = SyncSchema.table(c.table) ?: continue
            val uid = localUid(c.table, c.uid)
            val here = rowOut(t, uid, cache) ?: continue
            val cleared = when {
                chequeStatus(row) == ChequeStatus.CLEARED && chequeStatus(here) == ChequeStatus.PENDING -> row
                chequeStatus(row) == ChequeStatus.PENDING && chequeStatus(here) == ChequeStatus.CLEARED -> here
                else -> continue
            }
            jsonValue(cleared, "ledgerEntryId")?.let { out.add(uid to localUid("transactions", it.toString())) }
        }
        return out
    }

    /**
     * A clearing taken back on one device stays taken back (B-10, 23 Dec 2026). Cleared outweighs pending ([ChequeStatus.weight]), since a
     * pending row is nearly always a stale edit; but when the very payment of that clearing is in the bin, the pending row is the newer word
     * and a cleared cheque would stand with no payment. So [cheque] goes back to pending while it still points at [payment], [payment] is in
     * the bin, and the account is not itself binned (its rows are all in the bin then). Each device settles it alike.
     */
    private suspend fun SyncTx.keepTakenBack(cheque: String, payment: String) {
        val hit = rows(
            "SELECT c.id FROM cheques c JOIN transactions t ON t.id = c.ledgerEntryId JOIN parties p ON p.id = c.partyId " +
                "WHERE c.uid = ? AND t.uid = ? AND c.status = ? AND c.isDeleted = 0 AND t.isDeleted = 1 AND p.isDeleted = 0",
            listOf(cheque, payment, ChequeStatus.CLEARED), "I"
        ).firstOrNull() ?: return
        exec("UPDATE cheques SET status = ?, settledAt = NULL, ledgerEntryId = NULL WHERE id = ?", listOf(ChequeStatus.PENDING, hit[0]))
        note("cheques", cheque, "U")
    }

    /**
     * Bounced wins (the owner, 22 Dec 2026, H8-06): [cheque] was cleared on one device and bounced on the other, so the
     * [payment] the clearing wrote goes to the Recycle Bin, where he can still see it and put it back, and he is told once on
     * each device. Nothing happens unless the cheque stands bounced now: one opened again and cleared after its bounce is
     * only a newer version of the row, and keeps its payment. Both rows go into this device's log, for an older app that kept
     * the cheque cleared. [said]: another device told of it, so a payment he has since put back is left alone.
     */
    private suspend fun SyncTx.undoBounced(cheque: String, payment: String, said: Boolean, from: String, now: Long, cache: MutableMap<String, List<Col>>): Boolean {
        val stands = rows("SELECT status, ledgerEntryId FROM cheques WHERE uid = ?", listOf(cheque), "II").firstOrNull() ?: return false
        if ((stands[0] as Long).toInt() != ChequeStatus.BOUNCED || stands[1] != null) return false
        val p = rows("SELECT id, isDeleted, timestamp FROM transactions WHERE uid = ?", listOf(payment), "III").firstOrNull() ?: return false
        val told = rows("SELECT 1 FROM sync_conflict WHERE tbl = 'transactions' AND uid = ? AND lost LIKE ? LIMIT 1", listOf(payment, "%$PROBLEM_BOUNCED%"), "I").isNotEmpty()
        if (told && said) return false
        // Its payment came here in the bin already and no device said the two clashed: the owner took the clearing back himself
        // ([KhataDao.takeBackClearing]), which is nothing to ask him about.
        if (!said && p[1] != 0L) return false
        if (p[1] == 0L) {
            exec("UPDATE transactions SET isDeleted = 1, deletedAt = ? WHERE id = ?", listOf(binnedAt(p[2] as Long, now), p[0]))
            note("transactions", payment, "U")
            note("cheques", cheque, "U")
        }
        if (told) return false
        // Not [noteCounter]: a payment that once stood twice has its own card, and this is another matter.
        val row = rowOut(SyncSchema.table("transactions")!!, payment, cache) ?: JSONObject()
        keepAside("transactions", payment, now, from, "both", row.put("problem", PROBLEM_BOUNCED).toString())
        // Said on to whoever has not read this device's log up to here ([twiceAfter]).
        setMeta(TWICE + listOf("cheques", cheque, payment).joinToString(":"), logCounter().toString())
        return true
    }

    /**
     * The same moment on every device, or their two binned rows would differ and clash; but never so old that the bin's
     * thirty days are over at once.
     */
    private fun binnedAt(written: Long, now: Long): Long = if (now - written in 0..BIN_AS_WRITTEN_MS) written else now

    /** An account whose type [changes] change here: its local id, what it becomes, and the owner's answer there on what was given before. */
    private class Turned(val id: Long, val toCustomer: Boolean, val answer: TypeAnswer)

    /**
     * Read before the parcel is written. The answer (BC-2904) is not in the account's row: the rows it marked travel right behind
     * it and say it ([KhataDao.changePartyType] writes them in that order). None among them: he did not say, or nothing was asked.
     */
    private suspend fun SyncTx.turned(changes: List<Change>): List<Turned> = changes.mapNotNull { c ->
        val now = (c.row?.takeIf { c.table == "parties" }?.let { jsonValue(it, "isCustomer") } as? Number)?.toInt() ?: return@mapNotNull null
        val here = rows("SELECT id, isCustomer FROM parties WHERE uid = ?", listOf(localUid(c.table, c.uid)), "II").firstOrNull() ?: return@mapNotNull null
        if ((here[1] as Long).toInt() == now) return@mapNotNull null
        val said = if (now == 1) EntryKind.SOLD else EntryKind.SUPPLIER
        val answered = changes.any { e ->
            val r = e.row
            e.table == "transactions" && r != null && jsonValue(r, "partyId")?.toString() == c.uid && jsonValue(r, "entryKind")?.toString() == said &&
                (jsonValue(r, "isGiven") as? Number)?.toInt() == 1
        }
        Turned(here[0] as Long, now == 1, if (!answered) TypeAnswer.KEEP else if (now == 1) TypeAnswer.SALE else TypeAnswer.PAYMENT)
    }

    /**
     * A man whose type was changed on the other device (BC-1578, BC-2624, BC-2900, BC-2904): it marked every row of his it knew
     * ([KhataDao.changePartyType]). One written here that it had not read yet is marked here by the same rule, or it fell out of
     * the drawer and the sales of its day, or into them.
     */
    private suspend fun SyncTx.keepWhatHeWas(turned: List<Turned>, sentToThem: Long) {
        for (t in turned) for ((his, kind) in marksOf(t.toCustomer, t.answer)) rows(
            his + "AND t.partyId = ? AND EXISTS (SELECT 1 FROM sync_log l WHERE l.tbl = 'transactions' AND l.uid = t.uid AND l.seq > ?)",
            listOf(t.id, sentToThem), "IT"
        ).forEach { mark(it, kind) }
    }

    /**
     * The same from the other side: this device changed his type, the sender had not read that when it wrote on his account
     * ([changes]), so its row came in as if he were still what he was. Marked here and said back. What the sender had not read is
     * told by [noteTypeChanges]; two changes it never read leave him what it takes him for.
     */
    private suspend fun SyncTx.takenBeforeTheyHeard(changes: List<Change>, recv: Long, sentToThem: Long) {
        for (c in changes) {
            if (c.table != "transactions" || c.op != "U" || (c.seq != null && c.seq <= recv)) continue
            val uid = localUid(c.table, c.uid)
            val his = rows("SELECT p.id, p.uid, p.isCustomer FROM transactions t JOIN parties p ON p.id = t.partyId WHERE t.uid = ?", listOf(uid), "ITI").firstOrNull() ?: continue
            val unread = meta(TYPES + his[1])?.split(',').orEmpty().count { (it.toLongOrNull() ?: 0L) > sentToThem }
            if (unread % 2 == 0) continue
            val said = rows("SELECT detail FROM audit_log WHERE action = ? AND refTable = 'parties' AND refId = ? ORDER BY id DESC LIMIT 1",
                listOf(AuditAction.PARTY_TYPE_CHANGED, his[0]), "T").firstOrNull()?.get(0) as String?
            for ((which, kind) in marksOf(his[2] == 1L, TypeAnswer.of(said))) rows(which + "AND t.uid = ?", listOf(uid), "IT").firstOrNull()?.let { mark(it, kind) }
        }
    }

    /** sync_meta: the lines of this device's log by which a man's type was changed here, one a change; a device that has not read a line does not know of it. */
    private const val TYPES = "types:"

    /**
     * Every type change written in Who did what since the last time, with the line of the log it had been told by: a later edit of
     * the account (his number, his limit) is another line, so it never makes an old change look unread. [from]: the device whose
     * parcel is being read, asked only the first time.
     */
    private suspend fun SyncTx.noteTypeChanges(from: String) {
        val last = rows("SELECT COALESCE(MAX(id), 0) FROM audit_log", types = "I").first()[0] as Long
        val known = meta(TYPES_READ)?.toLongOrNull()
        val seen = if (known != null) 0L else (rows("SELECT seen FROM sync_peers WHERE device = ?", listOf(from), "I").firstOrNull()?.get(0) as Long?) ?: 0L
        val fresh = rows(
            "SELECT p.uid, COALESCE((SELECT MAX(l.seq) FROM sync_log l WHERE l.tbl = 'parties' AND l.uid = p.uid), 0) FROM audit_log a JOIN parties p ON p.id = a.refId " +
                "WHERE a.action = ? AND a.refTable = 'parties' AND a.id > ? AND a.timestamp >= ? ORDER BY a.id",
            listOf(AuditAction.PARTY_TYPE_CHANGED, known ?: 0L, seen), "TI"
        )
        val floor = meta("floor")?.toLongOrNull() ?: 0L
        for ((uid, his) in fresh.groupBy { it[0] as String }) {
            val before = meta(TYPES + uid)?.split(',').orEmpty().filter { (it.toLongOrNull() ?: 0L) > floor }
            setMeta(TYPES + uid, (before + his.map { it[1].toString() }).joinToString(","))
        }
        if (known != last) setMeta(TYPES_READ, last.toString())
    }

    /** sync_meta: how far of Who did what [noteTypeChanges] has read. */
    private const val TYPES_READ = "types_read"

    private const val HIS_ROW = "SELECT t.id, t.uid FROM transactions t WHERE t.entryKind = 'NORMAL' "

    /** What [KhataDao.changePartyType] marks and in its order, each with the mark (its conditions, one for one). */
    private fun marksOf(toCustomer: Boolean, answer: TypeAnswer): List<Pair<String, String>> = when {
        toCustomer -> (if (answer == TypeAnswer.SALE) listOf(GIVEN_BEFORE to EntryKind.SOLD, MONEY_BACK to EntryKind.PAID) else emptyList()) + (SUPPLIERS_ROW to EntryKind.SUPPLIER)
        answer == TypeAnswer.PAYMENT -> listOf(GIVEN_BEFORE to EntryKind.SUPPLIER, GOT_GOODS to EntryKind.SUPPLIER, CUSTOMER_BOUGHT to EntryKind.SOLD, CUSTOMER_PAID to EntryKind.PAID)
        else -> listOf(CUSTOMER_BOUGHT to EntryKind.SOLD, CUSTOMER_PAID to EntryKind.PAID)
    }

    /** [KhataDao.markGivenBefore]. */
    private const val GIVEN_BEFORE = HIS_ROW + "AND t.isGiven = 1 AND t.isQarzeHasna = 0 AND t.saleId IS NULL AND t.pairedEntryId IS NULL " +
        "AND t.id NOT IN (SELECT ledgerEntryId FROM sales WHERE ledgerEntryId IS NOT NULL) " +
        "AND t.id NOT IN (SELECT refundEntryId FROM sale_returns WHERE refundEntryId IS NOT NULL) " +
        "AND t.id NOT IN (SELECT ledgerEntryId FROM supplier_bills WHERE ledgerEntryId IS NOT NULL) " +
        "AND t.id NOT IN (SELECT ledgerEntryId FROM cheques WHERE ledgerEntryId IS NOT NULL) " +
        "AND t.id NOT IN (SELECT ledgerEntryId FROM installments WHERE ledgerEntryId IS NOT NULL) "

    /** [KhataDao.countMoneyBack]. */
    private const val MONEY_BACK = "SELECT t.id, t.uid FROM transactions t WHERE t.entryKind = 'MONEY' AND t.isGiven = 0 "

    /** [KhataDao.keepBoughtRows]. */
    private const val GOT_GOODS = HIS_ROW + "AND t.isGiven = 0 AND t.isQarzeHasna = 0 " +
        "AND EXISTS (SELECT 1 FROM entry_items i WHERE i.entryId = t.id) " +
        "AND t.id NOT IN (SELECT ledgerEntryId FROM sale_returns WHERE ledgerEntryId IS NOT NULL) "

    /** [KhataDao.keepSupplierRows]. */
    private const val SUPPLIERS_ROW = HIS_ROW + "AND t.saleId IS NULL AND (t.pairedEntryId IS NULL OR t.pairedEntryId IN (SELECT ledgerEntryId FROM supplier_bills WHERE ledgerEntryId IS NOT NULL)) " +
        "AND t.id NOT IN (SELECT ledgerEntryId FROM sales WHERE ledgerEntryId IS NOT NULL) " +
        "AND t.id NOT IN (SELECT ledgerEntryId FROM sale_payments WHERE ledgerEntryId IS NOT NULL) " +
        "AND t.id NOT IN (SELECT refundEntryId FROM sale_returns WHERE refundEntryId IS NOT NULL) " +
        "AND t.id NOT IN (SELECT ledgerEntryId FROM sale_returns WHERE ledgerEntryId IS NOT NULL) "

    /** [KhataDao.customerMoneyRows]. */
    private const val CUSTOMER_PAID = HIS_ROW + "AND t.isGiven = 0 " +
        "AND NOT EXISTS (SELECT 1 FROM entry_items i WHERE i.entryId = t.id) " +
        "AND NOT EXISTS (SELECT 1 FROM supplier_bills b WHERE b.ledgerEntryId = t.id) "

    /** [KhataDao.keepSoldRows]: what was sold to him as a customer (BC-2624). */
    private const val CUSTOMER_BOUGHT = HIS_ROW + "AND t.isQarzeHasna = 0 " +
        "AND t.id NOT IN (SELECT refundEntryId FROM sale_returns WHERE refundEntryId IS NOT NULL) " +
        "AND ((t.isGiven = 1 AND (t.pairedEntryId IS NULL OR t.pairedEntryId NOT IN (SELECT ledgerEntryId FROM supplier_bills WHERE ledgerEntryId IS NOT NULL))) " +
        "OR (t.isGiven = 0 AND EXISTS (SELECT 1 FROM entry_items i WHERE i.entryId = t.id) " +
        "AND NOT EXISTS (SELECT 1 FROM supplier_bills b WHERE b.ledgerEntryId = t.id))) "

    private suspend fun SyncTx.mark(r: Array<Any?>, kind: String) {
        exec("UPDATE transactions SET entryKind = ? WHERE id = ?", listOf(kind, r[0]))
        note("transactions", r[1] as String, "U")
    }

    /** How old a payment's own time may be to serve as the moment it was binned ([keepOnePayment]). */
    private const val BIN_AS_WRITTEN_MS = 14L * 24 * 60 * 60_000L // 24 h on purpose

    /** sync_meta: a pair of [tellTwoFromOne] or [undoBounced], with this device's log line at that moment. */
    private const val TWICE = "twice:"

    /** The pairs a device that has read this log up to [after] was not told of yet. */
    private suspend fun SyncTx.twiceAfter(after: Long): List<Triple<String, String, String>> =
        rows("SELECT k, v FROM sync_meta WHERE k LIKE 'twice:%'", types = "TT").mapNotNull { r ->
            val parts = (r[0] as String).split(':')
            if (parts.size != 4 || ((r[1] as String?)?.toLongOrNull() ?: 0L) <= after) null else Triple(parts[1], parts[2], parts[3])
        }

    // ------------------------------------------------------------ deleted for good there, newer work here (B-03)

    /** What the owner reads beside a row the other device deleted for good and this one kept. */
    internal const val PROBLEM_KEPT = "deleted for good on the other device, kept here"

    /** [sync_conflict.kept] of such a row; the bell counts it with the money ([moneyConflicts]). */
    private const val KEPT_IN_BIN = "bin"

    /** The rows that go with a parent when it is deleted for good (the book's own cascades): table to pointer. */
    private val GOES_WITH: Map<String, List<Pair<String, String>>> = mapOf(
        "parties" to listOf(
            "transactions" to "partyId", "cheques" to "partyId", "payment_plans" to "partyId",
            "supplier_bills" to "partyId", "loyalty" to "partyId"
        ),
        "invoices" to listOf("invoice_items" to "invoiceId"),
        "sales" to listOf("sale_items" to "saleId", "sale_payments" to "saleId"),
        "sale_returns" to listOf("sale_return_items" to "returnId"),
        "purchase_orders" to listOf("purchase_order_items" to "orderId"),
        "payment_plans" to listOf("installments" to "planId"),
        "supplier_bills" to listOf("bill_items" to "billId"),
        "transactions" to listOf("entry_items" to "entryId")
    )

    /** What keeps an account in the bin when its own device deletes it for good (KhataDao.purgeParty's guards). */
    private val GUARDS = listOf("cheques", "payment_plans", "supplier_bills", "sales", "sale_returns", "purchase_orders")

    /**
     * An account, supplier bill or payment plan the other device deleted for good, while this book holds rows of it that
     * device never saw, or rows its own Delete forever would have stopped at. The plain DELETE took them with it, and
     * neither device had a word of it. Such a parent and everything under it stay: an account goes to this book's bin (or
     * stays there), a conflict tells the owner, and the rows are noted in this device's log so the other device gets
     * them back. Returns the keys (table and uid) whose removal in this parcel is not applied, and how many parents stayed.
     *
     * Known limit: a parent whose removal is spread over two parcels (over [PAGE] lines) keeps only what the later one
     * still finds here.
     */
    private suspend fun SyncTx.keepFromPurge(
        changes: List<Change>, from: String, sentToThem: Long, now: Long, cache: MutableMap<String, List<Col>>
    ): Pair<Set<String>, Int> {
        // Any row, by one rule (23 Dec 2026, BC-3021): only what lies in a bin is deleted for good, so one that stands LIVE here
        // by a change that device never saw was brought back here, or never binned here. A man's payment of 5,000 put back on
        // one device was erased by the other's emptied bin and nobody was told; only accounts, bills and plans were kept.
        // Not the lines of a set (their parent's rule decides them), nor what has no bin.
        val parents = changes.filter { it.op == "D" && it.table !in LINE_SETS && SyncSchema.table(it.table)?.keyed == false }
            .sortedBy { c -> OWN_CHILDREN.indexOf(c.table).let { if (it < 0) OWN_CHILDREN.size else it } }
        if (parents.isEmpty()) return emptySet<String>() to 0
        val going = changes.filter { it.op == "D" }.map { it.table + "\u0000" + localUid(it.table, it.uid) }.toSet()
        val stay = HashSet<String>()
        var kept = 0
        for (c in parents) {
            val id = idOf(c.table, c.uid) ?: continue
            val uid = localUid(c.table, c.uid)
            if ((c.table + "\u0000" + uid) in stay) continue
            val withItsOwn = c.table in OWN_CHILDREN && heldBack(c.table, id, going, sentToThem, cache)
            if (!withItsOwn && !(c.table != "parties" && liveUnseen(c.table, id, uid, sentToThem, cache))) continue
            kept++
            if (c.table == "parties") toBin(id, now)
            val own = LinkedHashSet<Pair<String, String>>()
            own.add(c.table to uid)
            under(c.table, id, own)
            if (c.table == "supplier_bills") {
                // The debt a credit bill wrote, and the payment beside it, are the bill's own though they hang under the supplier.
                val entry = rows("SELECT ledgerEntryId FROM supplier_bills WHERE id = ?", listOf(id), "I").firstOrNull()?.get(0) as Long?
                val pair = entry?.let { rows("SELECT pairedEntryId FROM transactions WHERE id = ?", listOf(it), "I").firstOrNull()?.get(0) as Long? }
                for (e in listOfNotNull(entry, pair)) {
                    val u = rows("SELECT uid FROM transactions WHERE id = ?", listOf(e), "T").firstOrNull()?.get(0) as String? ?: continue
                    own.add("transactions" to u)
                    under("transactions", e, own)
                }
            }
            for ((table, rowUid) in own) {
                stay.add(table + "\u0000" + rowUid)
                note(table, rowUid, "U")
            }
            stay.add(c.table + "\u0000" + c.uid)
            val t = SyncSchema.table(c.table) ?: continue
            if (rows("SELECT 1 FROM sync_conflict WHERE tbl = ? AND uid = ? AND kept = ? LIMIT 1", listOf(c.table, uid, KEPT_IN_BIN), "I").isEmpty()) {
                val row = rowOut(t, uid, cache) ?: JSONObject()
                keepAside(c.table, uid, now, from, KEPT_IN_BIN, row.put("problem", PROBLEM_KEPT).toString())
            }
        }
        return stay to kept
    }

    /**
     * On the device that deleted it: an account, bill or plan the other one kept ([keepFromPurge]) comes back, and it must
     * be written before what hangs under it, which would else be passed over as belonging to a row removed here (rule 4).
     */
    private suspend fun SyncTx.returningFirst(changes: List<Change>): List<Change> {
        if (rows("SELECT 1 FROM sync_log WHERE op = 'D' AND tbl IN ('parties', 'payment_plans', 'supplier_bills') LIMIT 1", types = "I").isEmpty()) return changes
        val order = SyncSchema.tables.map { it.name }
        val back = changes.filter { it.op == "U" && it.table in GOES_WITH && idOf(it.table, it.uid) == null && removedEver(it.table, it.uid) }
            .sortedBy { order.indexOf(it.table) }
        return if (back.isEmpty()) changes else back + (changes - back.toSet())
    }

    /** The kinds whose newer rows under them keep them too ([heldBack]); looked at first, for what hangs under them stays with them. */
    private val OWN_CHILDREN = listOf("parties", "supplier_bills", "payment_plans")

    /** [uid] of [table] is out of the bin here, by a change of this device the other has not read. */
    private suspend fun SyncTx.liveUnseen(table: String, id: Long, uid: String, sentToThem: Long, cache: MutableMap<String, List<Col>>): Boolean =
        columns(table, cache).any { it.name == "isDeleted" } && unseen(table, uid, sentToThem) &&
            rows("SELECT 1 FROM `$table` WHERE id = ? AND isDeleted = 0", listOf(id), "I").isNotEmpty()

    /** Whether the parent [id] of [table] has a row here that its removal elsewhere never counted ([keepFromPurge]). */
    private suspend fun SyncTx.heldBack(
        table: String, id: Long, going: Set<String>, sentToThem: Long, cache: MutableMap<String, List<Col>>
    ): Boolean {
        val children = GOES_WITH[table].orEmpty() + (if (table == "parties") GUARDS.map { it to "partyId" } else emptyList())
        for ((child, col) in children.distinct()) {
            val binned = if (columns(child, cache).any { it.name == "isDeleted" }) "isDeleted" else "0"
            for (r in rows("SELECT uid, $binned FROM `$child` WHERE `$col` = ? AND uid IS NOT NULL", listOf(id), "TI")) {
                val uid = r[0] as String
                if (r[1] == 0L && unseen(child, uid, sentToThem)) return true
                if (table == "parties" && child in GUARDS && (child + "\u0000" + uid) !in going) return true
            }
        }
        return false
    }

    /** Every row under [id] of [table] ([GOES_WITH]), all the way down, added to [into]. */
    private suspend fun SyncTx.under(table: String, id: Long, into: MutableSet<Pair<String, String>>) {
        for ((child, col) in GOES_WITH[table].orEmpty()) {
            for (r in rows("SELECT id, uid FROM `$child` WHERE `$col` = ? AND uid IS NOT NULL ORDER BY id", listOf(id), "IT")) {
                into.add(child to (r[1] as String))
                under(child, r[0] as Long, into)
            }
        }
    }

    /**
     * A live account into this book's bin as the other device's owner wanted it, the way the app bins one: its live entries
     * under the same moment, so Restore brings all of it back. One with cheques, bills, plans or counter papers is left as
     * it stands (KhataDao.softDeleteParties does not bin a customer with posted tickets either); the conflict tells of it.
     */
    private suspend fun SyncTx.toBin(partyId: Long, now: Long) {
        for (t in GUARDS) if (rows("SELECT 1 FROM `$t` WHERE partyId = ? LIMIT 1", listOf(partyId), "I").isNotEmpty()) return
        if (rows("SELECT 1 FROM parties WHERE id = ? AND isDeleted = 0", listOf(partyId), "I").isEmpty()) return
        exec("UPDATE transactions SET isDeleted = 1, deletedAt = ? WHERE partyId = ? AND isDeleted = 0", listOf(now, partyId))
        exec("UPDATE parties SET isDeleted = 1, deletedAt = ? WHERE id = ?", listOf(now, partyId))
    }

    /** One counter rule broken by two devices' changes, kept for the owner once; true when it was new. */
    private suspend fun SyncTx.noteCounter(table: String, uid: String, problem: String, from: String, now: Long, cache: MutableMap<String, List<Col>>): Boolean {
        val seen = rows("SELECT 1 FROM sync_conflict WHERE tbl = ? AND uid = ? AND kept = 'both' LIMIT 1", listOf(table, uid), "I")
        if (seen.isNotEmpty()) return false
        val t = SyncSchema.table(table) ?: return false
        // The row as it stands, with the problem beside it: the window shows only what differs, that is the problem.
        val row = rowOut(t, uid, cache) ?: JSONObject()
        row.put("problem", problem)
        keepAside(table, uid, now, from, "both", row.toString())
        return true
    }

    private sealed interface One {
        /** [mineKept]: a clash this device's own version won, so the row does not stand as the sender's word. */
        data class Wrote(val conflict: Boolean, val mineKept: Boolean = false) : One
        object Skipped : One
        /** A pointer that may not be empty names a row not here yet: try again after the rest. */
        object Later : One
        /** The book refused it (a key it would break): kept aside, never the end of the conversation. */
        object Unwritable : One
    }

    /**
     * One change in its own savepoint (22 Oct 2026, the review: one change
     * the book could not take — a unique name met, a pointer with nothing to
     * point at — rolled back the whole parcel, every round, for ever).
     */
    private suspend fun SyncTx.tryOne(
        c: Change, from: String, mine: String, sentToThem: Long, now: Long, cache: MutableMap<String, List<Col>>,
        setRule: String? = null, coming: Coming? = null
    ): One {
        exec("SAVEPOINT rk_one")
        val r = try {
            when (setRule) {
                // Their set is kept: their line is written as it stands, whatever this device did to it.
                KEEP_THEIRS -> applyOne(c, from, mine, Long.MAX_VALUE, now, cache, coming)
                // This device's set is kept: their line is not written, and they are told this book's.
                KEEP_MINE -> keepOwnLine(c, from, now, cache)
                else -> applyOne(c, from, mine, sentToThem, now, cache, coming)
            }
        } catch (e: Exception) {
            if (!unwritable(e)) throw e
            One.Unwritable
        }
        // ";" first: Android takes a statement starting "ROLLBACK" for the end of its own transaction.
        if (r == One.Unwritable || r == One.Later) exec(";ROLLBACK TO rk_one")
        exec("RELEASE rk_one")
        return r
    }

    private fun SyncTx.unwritable(e: Exception): Boolean =
        isConstraint(e) || e is org.json.JSONException || e is NumberFormatException || e is ClassCastException

    private suspend fun SyncTx.hold(c: Change, device: String, ack: Long, now: Long) = exec(
        "INSERT OR REPLACE INTO sync_held (tbl, uid, op, row, device, ack, at) VALUES (?, ?, ?, ?, ?, ?, ?)",
        listOf(c.table, c.uid, c.op, c.row?.toString(), device, ack, now)
    )

    private suspend fun SyncTx.unhold(c: Change) = exec("DELETE FROM sync_held WHERE tbl = ? AND uid = ?", listOf(c.table, c.uid))

    /** Changes kept aside, tried again now that more of the other book is here; how many landed. */
    private suspend fun SyncTx.retryHeld(mine: String, now: Long, cache: MutableMap<String, List<Col>>): Int {
        var wrote = 0
        for (pass in 0 until 5) {
            val held = rows("SELECT tbl, uid, op, row, device, ack FROM sync_held ORDER BY at, tbl, uid", types = "TTTTTI")
            if (held.isEmpty()) return wrote
            var moved = 0
            for (h in held) {
                val row = (h[3] as String?)?.let { runCatching { JSONObject(it) }.getOrNull() }
                val c = Change(h[0] as String, h[1] as String, h[2] as String, DueDays.inRow(h[0] as String, row))
                when (tryOne(c, h[4] as String? ?: "", mine, h[5] as Long, now, cache)) {
                    is One.Wrote -> { unhold(c); moved++; wrote++ }
                    One.Skipped -> { unhold(c); moved++ }
                    else -> {}
                }
            }
            if (moved == 0) break
        }
        giveUpHeld(now)
        return wrote
    }

    /**
     * A change still refused a day after it was first held is given up honestly (23 Oct 2026, the review's R52):
     * it went on being retried in silence while its sender let the line go, and the two books differed for ever.
     * It goes to sync_conflict as the other device's version this book did not take, where the Devices and
     * conflicts screens list it and the bell counts it when it is money.
     */
    private suspend fun SyncTx.giveUpHeld(now: Long) {
        val old = rows("SELECT tbl, uid, row, device FROM sync_held WHERE at < ?", listOf(now - HELD_GIVE_UP_MS), "TTTT")
        for (h in old) {
            keepAside(h[0] as String, h[1] as String, now, h[3] as String? ?: "", KEEP_MINE, h[2] as String?)
            exec("DELETE FROM sync_held WHERE tbl = ? AND uid = ?", listOf(h[0], h[1]))
        }
    }

    /** How long a change the book cannot take is tried again before it is given up ([giveUpHeld]). */
    const val HELD_GIVE_UP_MS = 24 * 60 * 60_000L // 24 h on purpose

    private fun jsonValue(o: JSONObject, name: String): Any? = if (!o.has(name) || o.isNull(name)) null else o.get(name)

    private fun typed(v: Any?, type: Char): Any? = when {
        v == null -> null
        type == 'I' -> when (v) { is Number -> v.toLong(); is Boolean -> if (v) 1L else 0L; else -> v.toString().toLongOrNull() }
        type == 'R' -> when (v) { is Number -> v.toDouble(); else -> v.toString().toDoubleOrNull() }
        else -> v.toString()
    }

    /** A change this device made to [table]/[uid] after line [after], that is: one the other device has not seen. */
    private suspend fun SyncTx.unseen(table: String, uid: String, after: Long): Boolean =
        rows("SELECT 1 FROM sync_log WHERE tbl = ? AND uid = ? AND seq > ? LIMIT 1", listOf(table, uid, after), "I").isNotEmpty()

    /** [uid] of [table] was removed here after line [after] (the other device had not seen the removal). */
    private suspend fun SyncTx.removedHere(table: String, uid: String, after: Long): Boolean =
        rows(
            "SELECT 1 FROM sync_log WHERE tbl = ? AND uid = ? AND op = 'D' AND seq > ? LIMIT 1",
            listOf(table, localUid(table, uid), after), "I"
        ).isNotEmpty()

    /** [uid] of [table] was removed here, whenever. */
    private suspend fun SyncTx.removedEver(table: String, uid: String): Boolean =
        rows("SELECT 1 FROM sync_log WHERE tbl = ? AND uid = ? AND op = 'D' LIMIT 1", listOf(table, localUid(table, uid)), "I").isNotEmpty()

    private suspend fun SyncTx.keepAside(table: String, uid: String, now: Long, from: String, kept: String, lost: String?) = exec(
        "INSERT INTO sync_conflict (tbl, uid, at, device, kept, lost) VALUES (?, ?, ?, ?, ?, ?)",
        listOf(table, uid, now, from, kept, lost)
    )

    /** A row's version that is in the recycle bin. */
    private fun inBin(o: JSONObject?): Boolean {
        if (o == null || !o.has("isDeleted") || o.isNull("isDeleted")) return false
        return when (val v = o.opt("isDeleted")) {
            is Number -> v.toLong() != 0L
            is Boolean -> v
            else -> v.toString() == "1" || v.toString() == "true"
        }
    }

    /** A job card with its advance ([Sale.jobAdvanceId]). */
    private fun hasAdvance(o: JSONObject): Boolean = jsonValue(o, "jobAdvanceId") != null

    private fun chequeStatus(o: JSONObject?): Int? = o?.let { jsonValue(it, "status") as? Number }?.toInt()

    /** Rule 8: which of two versions of one cheque stands. */
    private fun chequeWeight(o: JSONObject): Int = ChequeStatus.weight(chequeStatus(o))

    private const val PRODUCTS = "products"
    private const val NAME_KEY = "nameKey"

    /** What this parcel does to products' names (uid here -> the key it brings, null: removed), and whether more follows. */
    private class Coming(val keys: Map<String, String?>, val more: Boolean)

    /**
     * The product [gone] is the product [kept], here too: every line of the first points at the second, the uid is let go
     * and stands for the other from now on ([sync_alias]). Whichever of the two is not here is simply given its name.
     */
    private suspend fun SyncTx.joinProducts(gone: String, kept: String) {
        val goneId = idOf(PRODUCTS, gone)
        val keptId = idOf(PRODUCTS, kept)
        if (goneId != null && keptId != null && goneId != keptId) {
            for (table in SyncSchema.tables) for ((col, target) in table.fks) if (target == PRODUCTS) {
                exec("UPDATE `${table.name}` SET `$col` = ? WHERE `$col` = ?", listOf(keptId, goneId))
            }
            exec("DELETE FROM products WHERE id = ?", listOf(goneId))
            // A variant is never its own parent.
            exec("UPDATE products SET parentId = NULL WHERE id = parentId")
        } else if (goneId != null && keptId == null) exec("UPDATE products SET uid = ? WHERE id = ?", listOf(kept, goneId))
        exec("DELETE FROM sync_pending WHERE tbl = ? AND uid = ?", listOf(PRODUCTS, if (goneId != null && keptId != null) gone else ""))
        moveUid(PRODUCTS, gone, kept)
        exec("DELETE FROM sync_alias WHERE tbl = ? AND remote = ?", listOf(PRODUCTS, kept))
        exec("INSERT OR REPLACE INTO sync_alias (tbl, remote, local) VALUES (?, ?, ?)", listOf(PRODUCTS, gone, kept))
    }

    /**
     * What this device noted of a row goes with its uid (BC-3022): its lines in the log, the names it met under before (the
     * look-up goes one step, so "c is b" must say "c is a" once b is a), its waiting pointers and whose word it stands as.
     */
    private suspend fun SyncTx.moveUid(table: String, old: String, new: String) {
        exec("UPDATE sync_log SET uid = ? WHERE tbl = ? AND uid = ?", listOf(new, table, old))
        exec("UPDATE sync_alias SET local = ? WHERE tbl = ? AND local = ?", listOf(new, table, old))
        exec("UPDATE OR REPLACE sync_pending SET uid = ? WHERE tbl = ? AND uid = ?", listOf(new, table, old))
        exec("UPDATE OR REPLACE sync_writer SET uid = ? WHERE tbl = ? AND uid = ?", listOf(new, table, old))
    }

    /**
     * A product known on both devices comes with a new name, and another product here already has it (23 Dec 2026,
     * BC-3015): renamed there while it was made, or renamed too, here. The row could not be written, was put aside for a
     * day and given up, and the two books held different goods and different stock for good, for the device that heard of
     * the new product had taken the two for one ([applyOne]). A name is one product in this app, so they become one here
     * too: every line of both points at it, nothing of either is lost, and the version not kept is shown to the owner.
     * Kept is the smaller uid, on every device. The others are told with the other uid's own line: the row it became
     * travels under it, its "uid" saying which ([export], [applyOne]); an older app reads that as before and writes nothing.
     * Null: no other product has the name.
     */
    private suspend fun SyncTx.meetByName(
        c: Change, localId: Long, localUid: String, row: JSONObject, from: String, mine: String, sentToThem: Long, now: Long,
        cache: MutableMap<String, List<Col>>, coming: Coming?
    ): One? {
        val key = jsonValue(row, NAME_KEY)?.toString() ?: return null
        val hit = rows("SELECT id, uid FROM products WHERE nameKey = ? AND id <> ? LIMIT 1", listOf(key, localId), "IT").firstOrNull() ?: return null
        val otherId = hit[0] as Long
        val otherUid = hit[1] as String? ?: return null
        // The other product leaves this name too (two names swapped): it only steps aside until its own change is written.
        val held = rows("SELECT row FROM sync_held WHERE tbl = ? AND uid = ?", listOf(PRODUCTS, otherUid), "T").firstOrNull()
            ?.let { r -> (r[0] as String?)?.let { runCatching { JSONObject(it) }.getOrNull() }?.let { jsonValue(it, NAME_KEY)?.toString() } }
        val leaves = if (coming != null && otherUid in coming.keys) coming.keys[otherUid] != key else held != null && held != key
        if (leaves) {
            exec("UPDATE products SET nameKey = ? WHERE id = ?", listOf("$key\u0001$otherUid", otherId))
            return null
        }
        // Its change may be in the next parcel: looked at again then.
        if (coming?.more == true) return One.Unwritable
        val t = SyncSchema.table(PRODUCTS)!!
        val other = rowOut(t, otherUid, cache) ?: return null
        val writer = rows("SELECT device FROM sync_writer WHERE tbl = ? AND uid = ?", listOf(PRODUCTS, otherUid), "T").firstOrNull()?.get(0) as String? ?: mine
        val otherStays = if (inBin(row) != inBin(other)) inBin(other) else writer > from
        val keptUid = minOf(localUid, otherUid)
        val goneUid = maxOf(localUid, otherUid)
        val keptId = if (keptUid == localUid) localId else otherId
        keepAside(PRODUCTS, keptUid, now, from, if (otherStays) KEEP_MINE else KEEP_THEIRS, (if (otherStays) row else other).toString())
        joinProducts(goneUid, keptUid)
        note(PRODUCTS, goneUid, "U")
        // The version that stands, written over the one row there is now.
        val stands = if (otherStays) other else row
        val cols = columns(PRODUCTS, cache).filter { it.name != "id" && it.name != "uid" && it.name !in t.localOnly && stands.has(it.name) }
        val values = cols.map { col ->
            val v = jsonValue(stands, col.name)
            if (t.fks[col.name] != null) v?.let { idOf(PRODUCTS, it.toString()) }?.takeIf { it != keptId } else typed(v, col.type)
        }
        exec("UPDATE products SET " + cols.joinToString(", ") { "`${it.name}` = ?" } + " WHERE id = ?", values + keptId)
        // Its main product may still be on the way.
        for (col in cols) if (t.fks[col.name] != null) jsonValue(stands, col.name)?.toString()?.takeIf { idOf(PRODUCTS, it) == null }
            ?.let { exec("INSERT OR REPLACE INTO sync_pending (tbl, uid, col, target, tuid) VALUES (?, ?, ?, ?, ?)", listOf(PRODUCTS, keptUid, col.name, PRODUCTS, it)) }
        return One.Wrote(true, mineKept = otherStays)
    }

    private suspend fun SyncTx.applyOne(
        c: Change, from: String, mine: String, sentToThem: Long, now: Long, cache: MutableMap<String, List<Col>>, coming: Coming? = null
    ): One {
        // A table this version does not sync (another version of the app names one more): kept aside as a held change,
        // tried again each parcel and, after a day, listed in sync_conflict for the owner — never dropped in silence
        // while the pointer moves on past it (SyncSkewTest, 24 Nov 2026).
        val t = SyncSchema.table(c.table) ?: return One.Unwritable
        if (t.keyed) return applySetting(c, from, mine, sentToThem, now)
        // "This product is that one now": the two are joined here, then the row is taken as the one kept ([meetByName]).
        val became = if (t.name == PRODUCTS && c.op == "U") c.row?.let { jsonValue(it, "uid") }?.toString()?.takeIf { it.isNotBlank() && it != c.uid } else null
        if (became != null) {
            val kept = localUid(PRODUCTS, became)
            if (localUid(PRODUCTS, c.uid) != kept) joinProducts(localUid(PRODUCTS, c.uid), kept)
            return applyOne(Change(c.table, became, c.op, c.row, c.seq), from, mine, sentToThem, now, cache, coming)
        }
        val n = t.name
        var localId = idOf(n, c.uid)
        var localUid = if (localId != null) localUid(n, c.uid) else c.uid

        if (c.op == "D") {
            if (localId == null) return One.Skipped
            exec("DELETE FROM `$n` WHERE id = ?", listOf(localId))
            exec("DELETE FROM sync_pending WHERE tbl = ? AND uid = ?", listOf(n, localUid))
            return One.Wrote(false)
        }
        val row = c.row ?: return One.Skipped
        // Removed here while the other device was changing it: the removal wins (rule 4), on both.
        if (localId == null && removedHere(n, c.uid, sentToThem)) {
            keepAside(n, c.uid, now, from, "mine", row.toString())
            return One.Skipped
        }
        val cols = columns(n, cache).filter { it.name != "id" && it.name != "uid" && it.name !in t.localOnly && row.has(it.name) }
        // Fields this book has no column for (the sender's version has more of the table): the rest is written, and the
        // difference is kept for the owner once the row is in (below), not dropped without a word.
        val haveCols = columns(n, cache).map { it.name }.toSet()
        val unknownCols = row.keys().asSequence().filter { it !in haveCols }.sorted().toList()
        val values = ArrayList<Any?>(cols.size)
        val pending = ArrayList<Triple<String, String, String>>()
        for (col in cols) {
            val raw = jsonValue(row, col.name)
            val target = t.fks[col.name]
            if (target != null && raw != null) {
                val id = idOf(target, raw.toString())
                if (id == null) {
                    if (col.notNull) {
                        // What it belongs to was removed here: it goes with it (rule 4), and the owner can see it.
                        if (removedEver(target, raw.toString())) {
                            keepAside(n, c.uid, now, from, "mine", row.toString())
                            return One.Skipped
                        }
                        return One.Later
                    }
                    pending.add(Triple(col.name, target, raw.toString()))
                }
                values.add(id)
            } else {
                values.add(typed(raw, col.type))
            }
        }

        // The same thing made on two devices (a product's name, a day's close): one row, one uid.
        if (localId == null && t.natural.isNotEmpty()) {
            val keys = t.natural.map { k -> values.getOrNull(cols.indexOfFirst { it.name == k }) }
            if (keys.none { it == null } && t.natural.all { k -> cols.any { it.name == k } }) {
                val where = t.natural.joinToString(" AND ") { "`$it` = ?" }
                val hit = rows("SELECT id, uid FROM `$n` WHERE $where LIMIT 1", keys, "IT").firstOrNull()
                if (hit != null) {
                    localId = hit[0] as Long
                    val theirs = c.uid
                    val ours = hit[1] as String? ?: theirs
                    if (theirs < ours) {
                        // Both devices keep the smaller uid; this one's lines move with it, and so do the names it met under.
                        moveUid(n, ours, theirs)
                        exec("UPDATE `$n` SET uid = ? WHERE id = ?", listOf(theirs, localId))
                        exec("INSERT OR REPLACE INTO sync_alias (tbl, remote, local) VALUES (?, ?, ?)", listOf(n, ours, theirs))
                        // The other device may know this one as an older product, renamed here: it is told the two are one (BC-3015).
                        if (n == PRODUCTS) note(n, ours, "U")
                        localUid = theirs
                    } else {
                        exec("INSERT OR REPLACE INTO sync_alias (tbl, remote, local) VALUES (?, ?, ?)", listOf(n, theirs, ours))
                        localUid = ours
                    }
                }
            }
        }

        if (n == PRODUCTS && localId != null) meetByName(c, localId, localUid, row, from, mine, sentToThem, now, cache, coming)?.let { return it }

        var conflict = false
        if (localId != null && unseen(n, localUid, sentToThem)) {
            val ownRow = rowOut(t, localUid, cache)
            // Both devices came to the very same row by themselves (each settled one cheque's two payments, [keepOnePayment]):
            // nothing is lost and there is nothing to ask.
            if (ownRow != null && pending.isEmpty() && sameRow(row, ownRow)) return One.Wrote(false)
            conflict = true
            val theirsInBin = inBin(row)
            val mineInBin = inBin(ownRow)
            val kept = when {
                // Put in the bin on one side while changed on the other: the bin wins on both (rule 4).
                theirsInBin != mineInBin -> if (mineInBin) "mine" else "theirs"
                // A bounce wins over all; short of that, a cleared cheque has its payment in the khata and no edit or cancel made
                // beside it takes that back (rule 8).
                n == "cheques" && ownRow != null && chequeWeight(row) != chequeWeight(ownRow) -> if (chequeWeight(ownRow) > chequeWeight(row)) "mine" else "theirs"
                // A job card's step moved on one device while the counter took its advance on the other: the money is on the customer's
                // account either way, and a card that forgot it asked for the whole bill (BC-3849).
                n == "sales" && ownRow != null && hasAdvance(row) != hasAdvance(ownRow) -> if (hasAdvance(ownRow)) "mine" else "theirs"
                mine > from -> "mine"
                else -> "theirs"
            }
            keepAside(n, localUid, now, from, kept, (if (kept == "mine") row else ownRow)?.toString())
            if (kept == "mine") return One.Wrote(true, mineKept = true)
        }

        if (localId != null) {
            if (cols.isNotEmpty()) {
                val set = cols.joinToString(", ") { "`${it.name}` = ?" }
                exec("UPDATE `$n` SET $set WHERE id = ?", values + localId)
            }
        } else {
            val names = (listOf("uid") + cols.map { it.name }).joinToString(", ") { "`$it`" }
            val marks = (0..cols.size).joinToString(", ") { "?" }
            exec("INSERT INTO `$n` ($names) VALUES ($marks)", listOf<Any?>(c.uid) + values)
            localUid = c.uid
        }
        exec("DELETE FROM sync_pending WHERE tbl = ? AND uid = ?", listOf(n, localUid))
        for ((col, target, tuid) in pending) {
            exec("INSERT OR REPLACE INTO sync_pending (tbl, uid, col, target, tuid) VALUES (?, ?, ?, ?, ?)", listOf(n, localUid, col, target, tuid))
        }
        if (unknownCols.isNotEmpty()) noteCounter(n, localUid, "the other version has more fields than this one: " + unknownCols.joinToString(", "), from, now, cache)
        return One.Wrote(conflict)
    }

    private suspend fun SyncTx.applySetting(c: Change, from: String, mine: String, sentToThem: Long, now: Long): One {
        val n = SyncSchema.SETTINGS
        // Who may open the counter is each device's own matter (22 Oct 2026, the review: with the book's key, a
        // stranger could have pushed a new owner PIN hash into the live book). These keys never travel.
        if (c.uid in BookSettings.ACCESS_KEYS) return One.Skipped
        if (c.op == "D") {
            val set = rows("SELECT value FROM `$n` WHERE `key` = ?", listOf(c.uid), "T").firstOrNull()?.get(0) as String?
            if (set != null && unseen(n, c.uid, sentToThem)) {
                // Set here since that device last heard (R3a-27): it stays and is told back.
                note(n, c.uid, "U")
                keepAside(n, c.uid, now, from, KEEP_MINE, null)
                return One.Wrote(true, mineKept = true)
            }
            exec("DELETE FROM `$n` WHERE `key` = ?", listOf(c.uid))
            return One.Wrote(false)
        }
        val value = c.row?.let { jsonValue(it, "value") }?.toString()
        val here = rows("SELECT value FROM `$n` WHERE `key` = ?", listOf(c.uid), "T").firstOrNull()
        var clash = false
        if (here != null && unseen(n, c.uid, sentToThem) && here[0] != value) {
            val kept = if (mine > from) "mine" else "theirs"
            keepAside(n, c.uid, now, from, kept, if (kept == "mine") value else here[0] as String?)
            if (kept == "mine") return One.Wrote(true, mineKept = true)
            clash = true
        }
        exec("INSERT OR REPLACE INTO `$n` (`key`, value) VALUES (?, ?)", listOf(c.uid, value))
        return One.Wrote(clash)
    }

    // ------------------------------------------------------------ line sets

    /**
     * Lines saved as one set with their parent (E8, 23 Oct 2026): every editor of these writes the whole set
     * again — an entry's goods (updateEntryWithItems: the old lines removed, the new ones inserted), an
     * invoice's items and a draft order's lines (the old ones put in the bin, the new ones inserted) — so each
     * edit makes rows with new uids. Two devices that edited the same parent before a round each sent rows the
     * other had never seen, nothing met as a conflict, and both sets stood on both books: the goods doubled
     * while the fingerprints agreed. Table → (its pointer to the parent, the parent's table).
     *
     * Not here: bill_items (a bill's lines are added and corrected one at a time, in place by id —
     * saveBillLine — so two lines added on two devices are both real), and the counter's sale and return lines
     * (a posted document is never edited; a void or a return is a new row).
     */
    private val LINE_SETS: Map<String, Pair<String, String>> = mapOf(
        "entry_items" to ("entryId" to "transactions"),
        "invoice_items" to ("invoiceId" to "invoices"),
        "purchase_order_items" to ("orderId" to "purchase_orders")
    )

    private const val KEEP_MINE = "mine"
    private const val KEEP_THEIRS = "theirs"

    /** A line noted in this device's log by hand, while sync_mute keeps the triggers quiet. */
    private suspend fun SyncTx.note(table: String, uid: String, op: String) =
        exec("INSERT INTO sync_log (tbl, uid, op) VALUES (?, ?, ?)", listOf(table, uid, op))

    /** The two versions of a row say the same (numbers by value: 1 and 1.0 are one figure). [a]'s fields are read. */
    private fun sameRow(a: JSONObject, b: JSONObject): Boolean {
        for (k in a.keys().asSequence().toList()) {
            if (k == "uid") continue
            val x = jsonValue(a, k)
            val y = jsonValue(b, k)
            if (x == null && y == null) continue
            if (x == null || y == null) return false
            val xs = x.toString()
            val ys = y.toString()
            if (xs == ys) continue
            val xd = xs.toDoubleOrNull()
            val yd = ys.toDoubleOrNull()
            if (xd != null && yd != null && xd == yd) continue
            return false
        }
        return true
    }

    /**
     * Which device's set of lines stands, for a parent whose lines both devices changed: the parent row's own
     * rule (rule 3/4 in [applyOne]) — put in the bin on one side only, the bin's side; else the higher device
     * id. Decided alike on both devices, whichever of them takes the other's parcel first.
     */
    private suspend fun SyncTx.setKeeper(
        parent: String, parentId: Long, changes: List<Change>, from: String, mine: String, sentToThem: Long,
        cache: MutableMap<String, List<Col>>
    ): String {
        val byDevice = if (mine > from) KEEP_MINE else KEEP_THEIRS
        val t = SyncSchema.table(parent) ?: return byDevice
        val uid = rows("SELECT uid FROM `$parent` WHERE id = ?", listOf(parentId), "T").firstOrNull()?.get(0) as String?
            ?: return byDevice
        val theirs = changes.firstOrNull { it.table == parent && it.op == "U" && localUid(parent, it.uid) == uid }?.row
            ?: return byDevice
        if (!unseen(parent, uid, sentToThem)) return byDevice
        val theirsInBin = inBin(theirs)
        val mineInBin = inBin(rowOut(t, uid, cache))
        return if (theirsInBin != mineInBin) (if (mineInBin) KEEP_MINE else KEEP_THEIRS) else byDevice
    }

    /**
     * Before a parcel is written: each parent whose lines the parcel changes AND whose lines this device
     * changed since the other last read its log has one set kept whole ([setKeeper]). Returns the rule for each
     * of the parcel's lines under such a parent (by table and uid) and how many versions were kept aside.
     *
     * Their set kept: this device's own changed lines that their parcel does not carry are taken out here, kept
     * in sync_conflict, and noted as removed (so a device that has one takes it out too); its own lines that
     * their parcel does carry are kept aside where they differ, and their version is written ([tryOne]).
     * This device's set kept: their lines are not written ([keepOwnLine]).
     *
     * Only one of the two devices may see the clash (the second to take a parcel already has the first's
     * acknowledgement, so nothing is unseen there): what it decides reaches the other as plain changes, and
     * the two books end the same. Lines one device alone changed meet no rule and travel as before.
     */
    private suspend fun SyncTx.lineSetRules(
        changes: List<Change>, from: String, mine: String, sentToThem: Long, now: Long, cache: MutableMap<String, List<Col>>
    ): Pair<Map<String, String>, Int> {
        val byParent = LinkedHashMap<Pair<String, Long>, MutableList<Change>>()
        for (c in changes) {
            val (col, parent) = LINE_SETS[c.table] ?: continue
            val parentId: Long? = if (c.op == "U") {
                c.row?.let { jsonValue(it, col) }?.toString()?.let { idOf(parent, it) }
            } else {
                // A removal names only the line: its parent is read from the line while this book still has it.
                rows("SELECT `$col` FROM `${c.table}` WHERE uid = ? LIMIT 1", listOf(c.uid), "I").firstOrNull()?.get(0) as Long?
            }
            if (parentId != null) byParent.getOrPut(c.table to parentId) { ArrayList() }.add(c)
        }
        if (byParent.isEmpty()) return emptyMap<String, String>() to 0
        val rules = HashMap<String, String>()
        var kept = 0
        for ((key, theirs) in byParent) {
            // In its own savepoint, as one change is (tryOne): a parent this cannot decide leaves its lines to the
            // row rules, never the whole parcel refused every round.
            exec("SAVEPOINT rk_set")
            val decided = try {
                decideSet(key.first, key.second, theirs, changes, from, mine, sentToThem, now, cache)
            } catch (e: Exception) {
                if (!unwritable(e)) throw e
                exec(";ROLLBACK TO rk_set")
                null
            }
            exec("RELEASE rk_set")
            if (decided == null) continue
            kept += decided.second
            for (c in theirs) rules[c.table + "\u0000" + c.uid] = decided.first
        }
        return rules to kept
    }

    /**
     * One parent of [lineSetRules]: null when this device did not change its lines (no clash), else which set
     * stands and how many of this device's versions were kept aside.
     */
    private suspend fun SyncTx.decideSet(
        table: String, parentId: Long, theirs: List<Change>, changes: List<Change>, from: String, mine: String,
        sentToThem: Long, now: Long, cache: MutableMap<String, List<Col>>
    ): Pair<String, Int>? {
        val (col, parent) = LINE_SETS.getValue(table)
        val t = SyncSchema.table(table) ?: return null
        val own = rows(
            "SELECT x.uid FROM `$table` x WHERE x.`$col` = ? AND x.uid IS NOT NULL AND EXISTS " +
                "(SELECT 1 FROM sync_log l WHERE l.tbl = ? AND l.uid = x.uid AND l.seq > ?)",
            listOf(parentId, table, sentToThem), "T"
        ).map { it[0] as String }
        if (own.isEmpty()) return null
        val rule = setKeeper(parent, parentId, changes, from, mine, sentToThem, cache)
        var kept = 0
        if (rule == KEEP_THEIRS) {
            for (u in own) {
                val ownRow = rowOut(t, u, cache) ?: continue
                val incoming = theirs.firstOrNull { it.uid == u }
                if (incoming == null) {
                    // A line of this device's set their set does not have: out, here and (noted) wherever it is.
                    keepAside(table, u, now, from, KEEP_THEIRS, ownRow.toString())
                    exec("DELETE FROM `$table` WHERE uid = ?", listOf(u))
                    exec("DELETE FROM sync_pending WHERE tbl = ? AND uid = ?", listOf(table, u))
                    note(table, u, "D")
                    kept++
                } else {
                    val theirRow = incoming.row
                    if (incoming.op == "D" || theirRow == null || !sameRow(ownRow, theirRow)) {
                        keepAside(table, u, now, from, KEEP_THEIRS, ownRow.toString())
                        kept++
                    }
                }
            }
        }
        return rule to kept
    }

    /**
     * One of their lines under a parent whose set this device keeps: not written. A line this book never had is
     * noted as removed, so they take it out; a line this book has in another shape (or they removed) is noted
     * again as it stands here, so they take this version back. Their version is kept in sync_conflict.
     */
    private suspend fun SyncTx.keepOwnLine(c: Change, from: String, now: Long, cache: MutableMap<String, List<Col>>): One {
        val t = SyncSchema.table(c.table) ?: return One.Skipped
        val ownRow = rowOut(t, c.uid, cache)
        val theirRow = c.row
        if (ownRow == null) {
            if (c.op == "D" || theirRow == null) return One.Skipped
            keepAside(c.table, c.uid, now, from, KEEP_MINE, theirRow.toString())
            note(c.table, c.uid, "D")
            return One.Wrote(true)
        }
        if (c.op == "U" && theirRow != null && sameRow(ownRow, theirRow)) return One.Skipped
        keepAside(c.table, c.uid, now, from, KEEP_MINE, if (c.op == "U") theirRow?.toString() else null)
        note(c.table, c.uid, "U")
        return One.Wrote(true)
    }

    /** Pointers that waited for their row: written now that it is here. */
    private suspend fun SyncTx.resolvePending() {
        val waiting = rows("SELECT tbl, uid, col, target, tuid FROM sync_pending", types = "TTTTT")
        for (w in waiting) {
            val tbl = w[0] as String; val uid = w[1] as String; val col = w[2] as String
            val target = w[3] as String; val tuid = w[4] as String
            val t = SyncSchema.table(tbl) ?: continue
            if (t.fks[col] != target) continue
            val id = idOf(target, tuid) ?: continue
            exec("UPDATE `$tbl` SET `$col` = ? WHERE uid = ?", listOf(id, uid))
            exec("DELETE FROM sync_pending WHERE tbl = ? AND uid = ? AND col = ?", listOf(tbl, uid, col))
        }
    }

    // ------------------------------------------------------------ milaan

    /**
     * The whole book's fingerprint (check 6 of the plan): every synced row as
     * it travels, in uid order, through SHA-256. Two devices that hold the same
     * book give the same text, whatever their local ids.
     *
     * Read a table a thousand rows at a time, its pointers turned into uids by
     * SQLite itself (22 Oct 2026, the review: one query per row and one per
     * pointer held the phone's book for seconds every half hour).
     */
    suspend fun fingerprint(sql: SyncSql): String {
        val d = MessageDigest.getInstance("SHA-256")
        val cache = HashMap<String, List<Col>>()
        for (t in SyncSchema.tables) {
            d.update(t.name.toByteArray(Charsets.UTF_8))
            val cols = sql.read { travelling(t, cache) }
            val idCol = t.idColumn
            val at = cols.indexOfFirst { it.name == idCol }
            if (at < 0) continue
            val select = selectList(t, cols)
            val types = typesOf(t, cols)
            var last: String? = null
            while (true) {
                val after = last
                // One page per transaction (23 Oct 2026, the review's R75): on the phone a read is Room's write
                // transaction, and the whole walk in one held every save and every ticket for seconds. A row
                // changed between pages may make one check differ; it is only believed while nothing is on its
                // way, and a difference is looked at again five minutes later.
                val page = sql.read {
                    rows(
                        "SELECT $select FROM `${t.name}` s WHERE s.`$idCol` IS NOT NULL" +
                            (if (after != null) " AND s.`$idCol` > ?" else "") + " ORDER BY s.`$idCol` LIMIT $FINGER_PAGE",
                        if (after != null) listOf(after) else emptyList(), types
                    )
                }
                for (r in page) {
                    val u = r[at] as String
                    // The settings that never travel (owner PIN, counter and owner-device keys) differ by device on
                    // purpose: hashed, the two books could never match (23 Oct 2026, the review's R14).
                    if (t.keyed && u in BookSettings.ACCESS_KEYS) continue
                    d.update(u.toByteArray(Charsets.UTF_8))
                    d.update(canonical(t.name, cols, r).toByteArray(Charsets.UTF_8))
                }
                if (page.size < FINGER_PAGE) break
                last = page.last()[at] as String
            }
        }
        return d.digest().joinToString("") { "%02x".format(it) }
    }

    private const val FINGER_PAGE = 1000

    /**
     * A row's text with its columns in name order and numbers in one shape, so
     * both devices write it alike. A fraction is written exactly as the double
     * holds it (BigDecimal): the phone's and the computer's Java may print the
     * same double differently.
     */
    private fun canonical(table: String, cols: List<Col>, r: Array<Any?>): String = buildString {
        for (i in cols.indices.sortedBy { cols[it].name }) {
            append(cols[i].name).append('=')
            append(
                when (val v = r[i]) {
                    null -> "~"
                    // A due day is each device's own midnight: the day is what must agree.
                    is Long -> DueDays.sign(table, cols[i].name, v) ?: v.toString()
                    is Double -> if (v == Math.rint(v) && kotlin.math.abs(v) < 1e15) v.toLong().toString()
                        else if (v.isNaN() || v.isInfinite()) v.toString() else BigDecimal(v).toPlainString()
                    is Number -> v.toString()
                    else -> v.toString()
                }
            )
            append('\u0001')
        }
    }

    /** What tells the owner which row a card is about, when nothing in it differs ([conflictViews]). */
    private val WHICH = setOf("name", "phone", "amount", "totalAmount", "entryNumber", "billNumber")

    /**
     * A conflict as the owner reads it: which kind of row, when, and each
     * field that differs — as it stands now, and as the other version (kept
     * aside) had it, the money first ([ConflictWords.first]). A setting's other version is its value alone.
     */
    data class ConflictView(val id: Long, val table: String, val at: Long, val fields: List<Triple<String, String?, String?>>)

    suspend fun conflictViews(sql: SyncSql, limit: Int = 50): List<ConflictView> = sql.read {
        if (!hasTables()) return@read emptyList()
        val cache = HashMap<String, List<Col>>()
        rows("SELECT id, tbl, uid, at, lost FROM sync_conflict ORDER BY id DESC LIMIT ?", listOf(limit.toLong()), "ITTIT").map { r ->
            val table = r[1] as String
            val uid = r[2] as String
            val lostText = r[4] as String?
            val lost = lostText?.let { runCatching { JSONObject(it) }.getOrNull() }
            val now = SyncSchema.table(table)?.let { t -> rowOut(t, uid, cache) }
            fun text(o: JSONObject?, k: String): String? = o?.let { if (!it.has(k) || it.isNull(k)) null else it.get(k).toString() }
            val fields = if (lost != null) {
                // keys(), not keySet(): Android's JSONObject has no keySet (22 Oct 2026, the phone's build).
                // A row no longer here (removed) shows what the other version had, field by field.
                val keys = lost.keys().asSequence().toSet() + (now?.keys()?.asSequence()?.toSet() ?: emptySet())
                keys.filter { it != "uid" }.sortedWith(compareBy<String>({ ConflictWords.first(it) }, { it })).mapNotNull { k: String ->
                    val a = text(now, k); val b = text(lost, k)
                    val same = a == b || (a?.toDoubleOrNull() != null && a.toDoubleOrNull() == b?.toDoubleOrNull())
                    // A payment that stands twice, or an account kept back: nothing differs, so what tells the owner WHICH one is shown too.
                    if (same && !(!a.isNullOrBlank() && k in WHICH && text(lost, "problem").let { it == PROBLEM_TWICE || it == PROBLEM_ONE_KEPT || it == PROBLEM_KEPT })) null else Triple(k, a, b)
                }
            } else listOf(Triple(if (lostText != null) "value" else "row", text(now, "name") ?: text(now, "value"), lostText?.take(200)))
            ConflictView(r[0] as Long, table, r[3] as Long, fields)
        }
    }

    /** The owner has seen it: the other version is let go. */
    suspend fun clearConflict(sql: SyncSql, id: Long) = sql.write { exec("DELETE FROM sync_conflict WHERE id = ?", listOf(id)) }

    /** The conflicts kept for the owner, newest first. */
    data class Conflict(val id: Long, val table: String, val uid: String, val at: Long, val device: String?, val kept: String?, val lost: String?)

    suspend fun conflicts(sql: SyncSql, limit: Int = 50): List<Conflict> = sql.read {
        if (!hasTables()) return@read emptyList()
        rows("SELECT id, tbl, uid, at, device, kept, lost FROM sync_conflict ORDER BY id DESC LIMIT ?", listOf(limit.toLong()), "ITTITTT").map {
            Conflict(it[0] as Long, it[1] as String, it[2] as String, it[3] as Long, it[4] as String?, it[5] as String?, it[6] as String?)
        }
    }
}
