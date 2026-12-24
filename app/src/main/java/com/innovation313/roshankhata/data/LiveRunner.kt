package com.innovation313.roshankhata.data

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.runInterruptible

/**
 * The phone's live sync with the computer over the shop's WiFi (Marhala 1,
 * 22 Oct 2026): a round every few seconds while the app is on the screen,
 * nothing at all when it is not. Started and stopped by the app as its
 * screens come and go (RoshanKhataApp); a round never blocks a screen.
 *
 * The book's own sync state lives in the book file (LiveSync); this device's
 * install id lives here, in the phone's preferences, so a book file copied
 * to another phone is never taken for this phone's. So does how far each
 * book's log had come ([marks]): a daily copy put back with an older log is
 * caught before its lines are reused.
 */
object LiveRunner {

    /** What the Backup screen shows. */
    sealed interface Status {
        object Off : Status
        /** On, but no computer joined yet. */
        object NotPaired : Status
        /** The book reached the computer; the owner has not said yes on it yet. */
        object Waiting : Status
        /** The computer answered, but it is not keeping this book right now (another business open there). */
        object NotHere : Status
        /** [relay]: through Innovation 313's relay on the internet, not the shop's WiFi. */
        data class Live(val at: Long, val computer: String?, val relay: Boolean = false) : Status
        object Unreachable : Status
        /** Away from the shop's WiFi, and no relay on the internet answered: [why] is the relay's own word (22 Oct 2026). */
        data class RelayDown(val why: String) : Status
        /** The other device runs a newer version of the app: its changes wait until this one is updated. */
        data class UpdateNeeded(val why: String) : Status
        /** The phone's key store did not answer (after an update, say): nothing is decided; asked again next round. */
        data class KeyBusy(val why: String) : Status
        /** Turned off for everyone by Innovation 313 ([LiveControl]); the book is untouched. */
        object Halted : Status
        /** The computer did not say yes in time: the pairing was given up. */
        object NotAccepted : Status
        /** The book was replaced by a restore or went back to an older copy: the devices must be joined again. */
        object Rejoin : Status
        /**
         * [why] is a reason code (the engine's, e.g. "another computer"; the Backup screen says the known ones in
         * the owner's language) or [WHY_ERROR] for an exception on this phone, whose own text is [detail] (R48).
         */
        data class Failed(val why: String, val detail: String? = null) : Status
    }

    /** [Status.Failed]'s reason when a round threw on this phone: the screen says a plain sentence, not the exception. */
    const val WHY_ERROR = LiveWhy.ERROR

    private const val PREFS = "live_sync"
    private const val INSTALL = "install"
    private const val ROUND_MS = 4_000L
    private const val FINGERPRINT_EVERY_MS = 30 * 60_000L
    private const val FINGERPRINT_UNPLUGGED_MS = 24 * 60 * 60_000L

    private fun charging(context: android.content.Context): Boolean = runCatching {
        val i = context.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
        (i?.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
    }.getOrDefault(true)
    /** Through the relay a round is slower and counted against a daily limit: every 15 s, longer while quiet. */
    private const val CLOUD_MS = 15_000L
    /** A pairing the computer's owner has not said yes to within this time is given up. */
    private const val PENDING_MS = 15 * 60_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private val state = MutableStateFlow<Status>(Status.Off)
    val status: StateFlow<Status> get() = state

    /**
     * A round that carried changes (3 Nov 2026, the live card's moving dots, the owner's mockup): [out] this phone's
     * changes went, [came] the other device's were written here, [relay] by the relay rather than the shop's WiFi.
     * Told only when something really moved, never for a quiet round, so the card shows nothing moving for nothing.
     */
    data class Traffic(val out: Boolean, val came: Boolean, val relay: Boolean, val at: Long = System.currentTimeMillis())
    private val traffic = kotlinx.coroutines.flow.MutableSharedFlow<Traffic>(
        extraBufferCapacity = 4, onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST
    )
    val carried: kotlinx.coroutines.flow.SharedFlow<Traffic> get() = traffic
    private var lastFingerprint = 0L
    /** A check that could not be judged (something on its way, a third device read further on one side) waits: a minute, then twice that each time. */
    private const val FINGERPRINT_AGAIN_MS = 60_000L
    private var fingerprintAgainAt = 0L
    private var fingerprintUnjudged = 0
    private var lastSeek = 0L
    private var quietCloud = 0
    /** Relay rounds that failed in a row: each waits twice as long, up to about 13 minutes. */
    private var relayMisses = 0
    /** The version refusal the relay round run beside the WiFi round last saw (BC-259); null when none, or no side round yet. */
    @Volatile private var sideRefused: String? = null
    /**
     * While the relay is backing off and the computer does not answer on WiFi, the relay is asked again only from
     * this time on; the WiFi round and the address search keep their own pace ([WIFI_RETRY_MS]) meanwhile.
     */
    private var relayRetryAt = 0L
    /**
     * The longest the WiFi road waits while a computer is this phone's target (23 Oct 2026, the review's R17: the
     * relay's back-off, up to 13 minutes, parked the WiFi retry and the address search with it — back in the shop,
     * the phone stayed unsynced for a quarter of an hour).
     */
    private const val WIFI_RETRY_MS = 60_000L
    private const val SEEK_EVERY_MS = 30_000L
    /** How often a round looks whether the relay must be told this phone's wake-up address (a cheap check). */
    private const val WAKE_TELL_MS = 60_000L
    /** With the live line open, a quiet book still makes one round this often, in case a nudge was lost. */
    private const val LINE_QUIET_MS = 5 * 60_000L
    private const val WAKE_TELL_MAX_MS = 60 * 60_000L
    private var wakeTellWait = WAKE_TELL_MS
    private var lastWakeTell = 0L
    private val fingerprintBad = MutableStateFlow(false)
    /** The last check of the whole book found the two devices different. */
    val mismatch: StateFlow<Boolean> get() = fingerprintBad

    /** This install's own id, made once. */
    fun install(context: Context): String {
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        p.getString(INSTALL, null)?.let { return it }
        val id = LiveSync.newHex(16)
        p.edit().putString(INSTALL, id).apply()
        return id
    }

    /** How far the log of the book in [file] had come, per book id, kept in this phone's preferences. */
    fun marks(context: Context, file: String = Businesses.activeDbFile(context)): LiveSync.LogMarks =
        PrefsMarks(context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE), file)

    private class PrefsMarks(private val p: SharedPreferences, private val file: String) : LiveSync.LogMarks {
        private fun k(book: String) = "mark|$file|$book"
        override fun get(book: String): Long? = if (p.contains(k(book))) p.getLong(k(book), 0L) else null
        override fun put(book: String, seq: Long) { p.edit().putLong(k(book), seq).apply() }
    }

    fun deviceName(): String = listOfNotNull(Build.MANUFACTURER, Build.MODEL).joinToString(" ").trim().ifBlank { "Phone" }.take(40)

    @Synchronized
    fun start(context: Context) {
        if (job?.isActive == true) return
        val app = context.applicationContext
        job = scope.launch {
            var checked: KhataDatabase? = null
            var checkedBook: String? = null
            while (isActive) {
                // Marked before the round: a nudge that lands while it runs still wakes the wait after it.
                val since = LiveLines.newsMark()
                var sqlNow: SyncSql? = null
                // The book this round was for: once a switch, a restore or an erase closed it, the wait below ends
                // without touching its handle (23 Oct 2026, the review's R45: Room reopened the closed file, and its
                // onOpen put the old book's letter on the new book's document numbers).
                var dbNow: KhataDatabase? = null
                val wait = try {
                    val db = KhataDatabase.get(app)
                    val sql = db.syncSql()
                    if (checked !== db) {
                        // Another book under the runner (a restore put a new file in place): the last book's live line
                        // goes, so its nudges never wake this one (R55; a business switch restarts the runner anyway).
                        checkedBook?.let { runCatching { LiveLines.close(it) } }
                        LiveSync.check(sql, install(app), marks(app))
                        markFrom(db, sql)
                        checked = db
                        checkedBook = runCatching { LiveSync.identity(sql)?.book }.getOrNull()
                    }
                    sqlNow = sql
                    dbNow = db
                    once(app, db, sql)
                } catch (e: CancellationException) {
                    // The app left the screen: that is not a failure to show (22 Oct 2026, the review).
                    throw e
                } catch (e: Exception) {
                    // A plain sentence on the screen; the exception's own words only in the log (R48).
                    android.util.Log.w("LiveRunner", "round failed", e)
                    // Written down too, a few lines an hour (SyncLog, through LiveTrouble): it was lost unread.
                    LiveTrouble.note("phone round", e)
                    state.value = Status.Failed(WHY_ERROR, e.message ?: e.javaClass.simpleName)
                    ROUND_MS * 3
                }
                // With the relay's live line open, the next round is when there is news — the relay's nudge, or
                // this phone writing something — not on a clock (23 Oct 2026): a quiet book asks nothing.
                val s = sqlNow
                val d = dbNow
                if (LiveLines.anyOpen() && s != null && d != null && KhataDatabase.isOpen(d)) {
                    val before = runCatching { LiveSync.lastSeq(s) }.getOrDefault(0L)
                    runInterruptible {
                        // Its own log looked at every 5 s, not every second (R129): on the phone each look is a Room
                        // transaction, taken against the till; a row written here waits at most that for its round.
                        LiveLines.waitForNews(wait, since, checkMs = 5_000L) { !KhataDatabase.isOpen(d) || runBlocking { LiveSync.lastSeq(s) } > before }
                    }
                } else delay(wait)
            }
        }
    }

    /** Whether rounds are running (the app is on screen); a wake-up then leaves the open shop to them and wakes only the shops that are not open ([PushWake.roundNow], [WakeRoute]). */
    val running: Boolean get() = job?.isActive == true

    @Synchronized
    fun stop() {
        job?.cancel()
        job = null
        // The app left the screen: the live line goes too (a sleeping line costs nothing, but a closed app holds
        // none); Firebase reaches the phone from here on.
        runCatching { LiveLines.closeAll() }
    }

    /**
     * Another business's book was opened (Businesses.switchTo, after the old one was closed): the rounds start
     * again for it at once, with nothing of the last book's — its status, its "books differ", its live line, its
     * waits and back-offs (23 Oct 2026, the review's R71: for up to five minutes the new shop's Backup screen said
     * "Live with" the old shop's computer, and the new shop's own sync waited).
     */
    @Synchronized
    fun bookChanged(context: Context) {
        val was = running
        stop()
        state.value = Status.Off
        fingerprintBad.value = false
        lastFingerprint = 0L
        fingerprintAgainAt = 0L
        fingerprintUnjudged = 0
        lastSeek = 0L
        quietCloud = 0
        relayMisses = 0
        sideRefused = null
        relayRetryAt = 0L
        wakeTellWait = WAKE_TELL_MS
        lastWakeTell = 0L
        sideAt = 0L
        sideSeq = -1L
        sideNews = -1L
        if (was) start(context)
    }

    /** This book's letter for document numbers ([NumberMark]), written only while [db] is still the open book (R45). */
    private suspend fun markFrom(db: KhataDatabase, sql: SyncSql) {
        if (KhataDatabase.isOpen(db)) NumberMark.mark = LiveSync.mark(sql)
    }

    /** No letter any more — for [db]'s book only: a book opened since keeps its own (R45). */
    private fun clearMark(db: KhataDatabase) {
        if (KhataDatabase.isOpen(db)) NumberMark.mark = null
    }

    /** One round; how long to wait before the next. */
    private suspend fun once(app: Context, db: KhataDatabase, sql: SyncSql): Long {
        if (LiveSync.identity(sql) == null) {
            LiveSync.lockTrouble?.let { state.value = Status.KeyBusy(it); return ROUND_MS * 3 }
            state.value = when (LiveSync.offReason(sql)) {
                LiveSync.OFF_RESTORED -> Status.Rejoin
                // Kept until live sync is turned on again: it stood for one round, and an owner who had put the phone
                // down read only "off" (R3b-13).
                LiveSync.OFF_NOT_ACCEPTED -> Status.NotAccepted
                else -> Status.Off
            }
            return ROUND_MS * 3
        }
        val now = System.currentTimeMillis()
        val pending = LiveRound.pending(sql)
        if (pending != null && DeviceClock.since(pending.since ?: now, now) > PENDING_MS) {
            // Not said yes to in time (cancelled there, or never seen): given up; off again if it was off before.
            LiveCrew.dropCopyHold(sql)
            if (LiveRound.dropPending(sql, givenUp = true)) {
                LiveSync.disable(sql, LiveSync.OFF_NOT_ACCEPTED)
                clearMark(db)
            }
            state.value = Status.NotAccepted
            return ROUND_MS * 3
        }
        // A pairing with a phone waits for its yes through the relay (a phone serves no WiFi rounds): meanwhile the
        // computer this phone had, if any, is still the WiFi road (23 Oct 2026, several devices per shop).
        val wifi = if (pending != null && !pending.phone) pending else LiveRound.target(sql)
        if (LiveControl.halted()) { state.value = Status.Halted; return 60_000L }
        val peersNow = LiveSync.state(sql).peers
        // No computer on the WiFi road: phones that met through the relay alone (or a phone's yes awaited there).
        val target = wifi ?: run {
            if (peersNow.isEmpty() && pending?.phone != true) { state.value = Status.NotPaired; return ROUND_MS * 3 }
            tellWake(app, sql, now, pending)
            return relayRound(app, db, sql, peersNow.firstOrNull()?.name, null, side = false)
        }
        tellWake(app, sql, now, pending)
        val wifiPending = pending?.takeIf { !it.phone }
        val key = LiveSync.identity(sql)?.key ?: return ROUND_MS
        // L7 (8 Nov 2026): the whole-book fingerprint reads every table, so it waits for the charger; a phone that
        // is never charged is still checked once a day.
        val check = wifiPending == null && now - lastFingerprint > FINGERPRINT_EVERY_MS && 
            !(now < fingerprintAgainAt && fingerprintAgainAt - now <= FINGERPRINT_UNPLUGGED_MS) &&
            (charging(app) || now - lastFingerprint > FINGERPRINT_UNPLUGGED_MS)
        val request = try {
            LiveRound.request(sql, fingerprint = check) ?: return ROUND_MS
        } catch (e: LiveSync.Lost) {
            // The computer asked for lines this phone let go of (its book went back to an older copy): only joining
            // again mends it — said as the relay road says it, not as a raw failure every round (23 Oct 2026).
            runCatching { LiveCloud.leaveAll(sql) }
            LiveSync.disable(sql, LiveSync.OFF_RESTORED)
            clearMark(db)
            state.value = Status.Rejoin
            return ROUND_MS * 3
        }
        // While a pairing waits, only the computer that took it is asked (not the one this phone knew before).
        val peer = if (wifiPending != null) null else peersNow.let { ps ->
            target.device?.let { d -> ps.firstOrNull { it.device == d } } ?: ps.firstOrNull()
        }
        val hosts = (listOfNotNull(peer?.host) + target.hosts).distinct()
        /**
         * [wait] after a WiFi round, whatever it came to, with the relay round beside it when the book has other devices
         * than the one asked here (or a phone's yes is awaited): the devices away from this WiFi hear this phone's changes
         * (each device sends only its own). Until 24 Dec 2026 only a good WiFi round did it: with the computer standing on
         * another shop all day, or out of date, the son's phone at home and this one heard nothing of each other (BC-3486).
         */
        suspend fun beside(wait: Long): Long {
            if (!KhataDatabase.isOpen(db)) return wait
            val others = LiveRound.othersBeside(LiveSync.state(sql).peers.size, wifiPending != null, pending?.phone == true)
            if (!others) sideRefused = null
            return minOf(wait, if (others && sideDue(sql, now)) relayRound(app, db, sql, peer?.name, target.computer, side = true) else Long.MAX_VALUE)
        }
        return when (val a = LiveWire.round(hosts, target.port, key, request)) {
            is LiveWire.Answer.Got -> {
                // The book was closed while the computer answered (a restore, a switch, an erase): the answer is
                // for a book that is no longer open; written through the old handle it would reopen the old file.
                if (!KhataDatabase.isOpen(db)) return ROUND_MS
                val took = LiveRound.take(sql, request, a.reply, a.host)
                took.refused?.let { why ->
                    if (why == LiveRound.LOST) {
                        // The computer no longer has what this phone asks for: this book went back to an older copy.
                        runCatching { LiveCloud.leaveAll(sql) }
                        LiveSync.disable(sql, LiveSync.OFF_RESTORED)
                        clearMark(db)
                        state.value = Status.Rejoin
                        return ROUND_MS * 3
                    }
                    state.value = if (LiveSync.needsUpdate(why)) Status.UpdateNeeded(why) else Status.Failed(why)
                    return beside(60_000L)
                }
                LiveSync.noteMark(sql, marks(app))
                markFrom(db, sql)
                // What this round really carried, for the card's dots: this phone's parcel out, the computer's in.
                val wentOut = (request.optJSONObject("parcel")?.optJSONArray("c")?.length() ?: 0) > 0
                if (wentOut || took.wrote > 0) traffic.tryEmit(Traffic(out = wentOut, came = took.wrote > 0, relay = false))
                // Only a check made while nothing was on its way counts; a busy round asks again in the next.
                took.fingerprintMatches?.let { same ->
                    fingerprintBad.value = !same
                    // A difference is looked at again in five minutes, not thirty.
                    lastFingerprint = if (same) now else now - FINGERPRINT_EVERY_MS + 5 * 60_000L
                }
                // Every table is read for a check: one not judged is not made again at each round of four seconds.
                if (check) {
                    if (took.fingerprintMatches == null) {
                        fingerprintAgainAt = now + (FINGERPRINT_AGAIN_MS shl fingerprintUnjudged)
                        fingerprintUnjudged = minOf(fingerprintUnjudged + 1, 8)
                    } else { fingerprintAgainAt = 0L; fingerprintUnjudged = 0 }
                }
                if (took.joined) fingerprintBad.value = false
                quietCloud = 0
                // A WiFi round that worked keeps the loop's short cadence: the relay's back-off starts again (R17).
                relayMisses = 0
                relayRetryAt = 0L
                // A third device refused over a version, seen by the relay round beside this one (BC-259), keeps the status.
                state.value = sideRefused?.let { Status.UpdateNeeded(it) } ?: Status.Live(System.currentTimeMillis(), peer?.name ?: target.computer)
                beside(if (took.more) 200L else ROUND_MS)
            }
            LiveWire.Answer.NotHere -> {
                state.value = if (wifiPending != null) Status.Waiting else Status.NotHere
                beside(ROUND_MS * 2)
            }
            LiveWire.Answer.Unreachable -> {
                if (wifiPending != null) { state.value = Status.Unreachable; return beside(ROUND_MS * 2) }
                // The computer may have a new address on the same WiFi (a day off, a router restart): it is
                // called for, at most twice a minute, and kept once it proves it holds this book's key.
                if (DeviceClock.since(lastSeek, now) > SEEK_EVERY_MS) {
                    lastSeek = now
                    val found = LiveWire.seek(key)
                    if (found != null && (found.host !in hosts || found.port != target.port)) {
                        LiveRound.setTarget(sql, target.copy(hosts = (listOf(found.host) + target.hosts).distinct().take(4), port = found.port))
                        peer?.let { LiveSync.putPeer(sql, it.device, host = found.host, port = found.port) }
                        return 200L
                    }
                }
                // Not on the shop's WiFi: the relay, when the owner turned it on for this book (Marhala 2). A relay
                // backing off is not asked before its time, but the WiFi is tried again within a minute (R17).
                // A clock put back meanwhile must not hold the relay for ever: the longest wait it was ever given is minutes.
                if (now < relayRetryAt && relayRetryAt - now <= WAKE_TELL_MAX_MS) return minOf(relayRetryAt - now, WIFI_RETRY_MS)
                val wait = relayRound(app, db, sql, peer?.name, target.computer, side = false)
                if (relayMisses > 0 && wait > WIFI_RETRY_MS) {
                    relayRetryAt = now + wait
                    WIFI_RETRY_MS
                } else {
                    relayRetryAt = 0L
                    wait
                }
            }
        }
    }

    private var sideAt = 0L
    private var sideSeq = -1L
    private var sideNews = -1L

    /**
     * Whether the relay round beside a WiFi round is due: only when there is something to say or hear — this
     * phone wrote something, the relay nudged its line — or once a minute (five with a line open). WiFi rounds come
     * every few seconds; the relay is not asked as often.
     */
    private suspend fun sideDue(sql: SyncSql, now: Long): Boolean {
        val seq = runCatching { LiveSync.lastSeq(sql) }.getOrDefault(0L)
        val news = LiveLines.newsMark()
        // A device on the owner's hosting has no line to nudge this one: once a minute, as without a line (R83).
        val lineless = runCatching { LiveCloud.peerOnLinelessRoad(sql) }.getOrDefault(false)
        val quiet = if (LiveLines.anyOpen() && !lineless) LINE_QUIET_MS else 60_000L
        if (seq == sideSeq && news == sideNews && now - sideAt < quiet) return false
        sideAt = now; sideSeq = seq; sideNews = news
        return true
    }

    /** The relay is told where to ring this phone while the app is closed (Firebase, when the build has it). */
    private suspend fun tellWake(app: Context, sql: SyncSql, now: Long, pending: LiveRound.Target?) {
        if (pending != null && !pending.phone) return
        if (now - lastWakeTell <= wakeTellWait) return
        lastWakeTell = now
        // Not told (the relay down, refusing): asked again after a growing wait, 1 min doubling to an hour —
        // not one relay call a minute for ever (23 Oct 2026, the second review).
        val told = runCatching { PushWake.tell(app, sql) }.getOrDefault(false)
        wakeTellWait = if (told) WAKE_TELL_MS else minOf(wakeTellWait * 2, WAKE_TELL_MAX_MS)
    }

    /**
     * One relay round (Cloudflare first, then the owner's hosting; the later ones read every two minutes) and how
     * long to wait after it. [side]: the WiFi round already said how things stand — a relay round run beside it
     * for the shop's other devices changes the status only to say that the book must be joined again.
     */
    private suspend fun relayRound(app: Context, db: KhataDatabase, sql: SyncSql, peerName: String?, computer: String?, side: Boolean): Long {
        // The relays after the first are read by time (every two minutes at most), not every eighth round: with the
        // line open a quiet round comes only every five minutes (23 Oct 2026, the review's R83).
        val readOthers = runCatching { LiveCloud.othersDue(sql) }.getOrDefault(false)
        val r = LiveCloud.roundAll(sql, readOthers = readOthers)
        // The book was closed while the relay answered (a switch, a restore, an erase): nothing more is done with
        // the old handle — it would reopen the old file (lesson 49) — and the loop opens the new book next.
        if (!KhataDatabase.isOpen(db)) return ROUND_MS
        return when (r) {
            is LiveCloud.Result.Done -> {
                relayMisses = 0
                LiveSync.noteMark(sql, marks(app))
                markFrom(db, sql)
                // A device of the book that runs another version is not hidden by the others' changes (BC-259): the status
                // says which to update, and the round goes on as for a good one — the other devices' sync is not stopped.
                val skew = r.refused?.takeIf { LiveSync.needsUpdate(it) }
                if (side) {
                    sideRefused = skew
                } else if (skew != null) {
                    state.value = Status.UpdateNeeded(skew)
                } else {
                    state.value = Status.Live(System.currentTimeMillis(), peerName ?: computer, relay = true)
                }
                // What this round really carried, for the card's dots (a side round's too: it is the relay road).
                if (r.carried > 0 || r.wrote > 0) traffic.tryEmit(Traffic(out = r.carried > 0, came = r.wrote > 0, relay = true))
                // Quiet rounds wait longer (15 s, 30 s, then a minute): a daily limit is shared by every book.
                quietCloud = if (r.took > 0 || r.more) 0 else minOf(quietCloud + 1, 2)
                when {
                    r.more -> 1000L
                    side -> Long.MAX_VALUE
                    // A device whose parcels come by the owner's hosting: nothing there nudges this phone, so the
                    // HTTP clock stands even with the line open (R83).
                    runCatching { LiveCloud.peerOnLinelessRoad(sql) }.getOrDefault(false) -> CLOUD_MS shl quietCloud
                    // A live line wakes the wait on news; on a clock only once in a while, to be sure.
                    LiveLines.anyOpen() -> LINE_QUIET_MS
                    else -> CLOUD_MS shl quietCloud
                }
            }
            LiveCloud.Result.Halted -> { if (!side) state.value = Status.Halted; 60_000L }
            LiveCloud.Result.Off, LiveCloud.Result.NotPaired -> { if (!side) state.value = Status.Unreachable; if (side) Long.MAX_VALUE else ROUND_MS * 3 }
            else -> if (r is LiveCloud.Result.Refused && r.why == LiveRound.LOST) {
                // The other device asks for lines this book let go of: only joining again mends it (as on WiFi).
                runCatching { LiveCloud.leaveAll(sql) }
                LiveSync.disable(sql, LiveSync.OFF_RESTORED)
                clearMark(db)
                state.value = Status.Rejoin
                ROUND_MS * 3
            } else if (side) {
                sideRefused = (r as? LiveCloud.Result.Refused)?.why?.takeIf { LiveSync.needsUpdate(it) }
                relayMisses = minOf(relayMisses + 1, 6)
                Long.MAX_VALUE
            } else if (r is LiveCloud.Result.Refused && LiveSync.needsUpdate(r.why)) {
                state.value = Status.UpdateNeeded(r.why)
                60_000L
            } else {
                // The relay is the trouble, not the WiFi: said as such, and asked again after a growing wait
                // (12 s doubling to 10 min — 22 Oct 2026, the review: every phone hammered every relay at 12 s).
                state.value = Status.RelayDown(if (r is LiveCloud.Result.Refused) r.why else "unreachable")
                relayMisses = minOf(relayMisses + 1, 6)
                (ROUND_MS * 3) shl relayMisses
            }
        }
    }
}
