package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.rememberDialogState
import com.innovation313.roshankhata.data.BookSettings
import com.innovation313.roshankhata.data.FileReplace
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.LiveCloud
import com.innovation313.roshankhata.data.LiveControl
import com.innovation313.roshankhata.data.LiveRound
import com.innovation313.roshankhata.data.LiveCrew
import com.innovation313.roshankhata.data.LiveForget
import com.innovation313.roshankhata.data.LiveGive
import com.innovation313.roshankhata.data.LiveLines
import com.innovation313.roshankhata.data.LiveSync
import com.innovation313.roshankhata.data.LiveWire
import com.innovation313.roshankhata.data.NumberMark
import com.innovation313.roshankhata.data.WifiSync
import com.innovation313.roshankhata.data.syncSql
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.wideDot
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.ServerSocket
import kotlin.concurrent.thread

/**
 * Live sync on the computer (Marhala 1, 22 Oct 2026): the computer waits on
 * one port (LiveWire.PORT) for the phone's rounds, while this book syncs, and
 * for a phone that scanned its live code while the Live sync window is open.
 * The phone's book that arrives with a pairing goes to the usual restore
 * confirmation (Main: Picked.Ready with its offer); nothing is replaced
 * without the owner's yes, and only then does this computer join the book.
 */
object LiveDesk {

    @Volatile private var db: KhataDatabase? = null
    /** The open book's file name and the settings folder: where its log's high line is kept ([marks]). */
    @Volatile private var file: String? = null
    @Volatile private var home: File? = null
    @Volatile private var server: ServerSocket? = null
    @Volatile private var stopped = false
    /** Each start's own number: a relay loop from an earlier start ends when it sees a newer one. */
    @Volatile private var generation = 0
    /** When a phone last did a round over the WiFi: the relay waits while the WiFi works. */
    @Volatile private var lastWifi = 0L

    /** The secret of the code on the screen right now; null when no Live sync window is open. */
    @Volatile var pairSecret: String? = null

    /** The Live sync window is open (its code on the screen). */
    fun windowOpen(): Boolean = pairSecret != null

    // ------------------------------------------------------------ giving the book to a phone (LiveGive)

    /** The give code's secret on the screen; taken (one use) the moment a phone asks with it. */
    private val giveSecret = java.util.concurrent.atomic.AtomicReference<String?>(null)
    /** Writes the open book to a file as a backup does, with the shop's name and profile (given by the window). */
    @Volatile private var exporter: (suspend (File) -> Unit)? = null

    /** How giving the book stands, for the Live sync window. */
    sealed interface Giving {
        object Idle : Giving
        /** The give code is on the screen. */
        data class Waiting(val secret: String) : Giving
        /** A device asked with the code: nothing is made or sent until the owner answers (8 Nov 2026, M31). */
        data class Asking(val name: String, val host: String) : Giving
        /** A phone asked with the code: the book is being made ready and sent. */
        data class Sending(val name: String) : Giving
        /** The phone has the book; it joins once its owner says yes there, the same [code] on both screens. */
        data class Sent(val name: String, val code: String) : Giving
        object Failed : Giving
    }
    val giving = MutableStateFlow<Giving>(Giving.Idle)

    /** A new give code: its secret, good for one phone. [export] writes the book for it. */
    fun openGive(export: suspend (File) -> Unit): String {
        val s = WifiSync.newSecret()
        exporter = export
        giveSecret.set(s)
        giving.value = Giving.Waiting(s)
        return s
    }

    /** The owner's answer to a device that asked with the give code (null while nobody asks). */
    @Volatile private var giveAnswer: java.util.concurrent.CompletableFuture<Boolean>? = null

    /** The owner's yes or no to the device now named in the window ([Giving.Asking]). */
    fun answerGive(yes: Boolean) { giveAnswer?.complete(yes) }

    /** The give code leaves the screen (the window closed): no phone can ask with it any more. */
    fun closeGive() {
        giveAnswer?.complete(false)
        giveSecret.set(null)
        exporter = null
        giving.value = Giving.Idle
    }

    /**
     * A phone asked with the give code on the screen: the code is spent, and the book made ready as a phone
     * sender makes it ([LiveGive.prepare]); null refuses (another code, one already used, no book open).
     */
    private fun give(ask: LiveWire.Ask): LiveWire.Gift? {
        if (!giveSecret.compareAndSet(ask.secret, null)) return null
        val d = db
        val h = home
        val f = file
        val export = exporter
        if (d == null || h == null || f == null || export == null) { giving.value = Giving.Failed; return null }
        // M31 (8 Nov 2026): the code on the screen was good for whoever scanned first, a staff phone included. The
        // owner is shown who asks (name and address) and answers; no answer in a minute is a no, and a no keeps the
        // code for the phone it was meant for.
        val answered = java.util.concurrent.CompletableFuture<Boolean>()
        giveAnswer = answered
        giving.value = Giving.Asking(ask.name, ask.host)
        val yes = try { answered.get(60, java.util.concurrent.TimeUnit.SECONDS) } catch (e: Exception) { false }
        giveAnswer = null
        if (!yes) {
            if (giving.value is Giving.Asking) { giveSecret.set(ask.secret); giving.value = Giving.Waiting(ask.secret) }
            return null
        }
        giving.value = Giving.Sending(ask.name)
        val sql = d.syncSql()
        val prepared = try {
            runBlocking { LiveGive.prepare(sql, d.khataDao(), install(h), name(), marks(h, f), ask.name, ask.host, File(h, "to-phone"), export) }
        } catch (e: Exception) {
            trouble("giving the book", e)
            NumberMark.mark = logged("the book's letter", null) { runBlocking { LiveSync.mark(sql) } }
            giving.value = Giving.Failed
            return null
        }
        // The book syncs from now on (if it did not): its letter numbers this computer's documents.
        NumberMark.mark = logged("the book's letter", null) { runBlocking { LiveSync.mark(sql) } }
        val code = LiveWire.pairCode(ask.secret, prepared.offer.pair!!)
        return LiveWire.Gift(prepared.offer, prepared.file) { kept ->
            logged("giving the book", Unit) { runBlocking { LiveGive.settle(sql, prepared, kept) } }
            if (!kept) NumberMark.mark = logged("the book's letter", null) { runBlocking { LiveSync.mark(sql) } }
            // Said only while the window still shows this give (closed, or a new code made: left as it is).
            if (giving.value is Giving.Sending) giving.value = if (kept) Giving.Sent(ask.name, code) else Giving.Failed
        }
    }

    /** A pairing that arrived with its book read whole, waiting for the owner's answer. */
    class Incoming(
        val offer: LiveWire.Offer,
        val file: File,
        val data: com.innovation313.roshankhata.data.BackupCodec.ParsedBackup,
        val ok: com.innovation313.roshankhata.data.BackupCodec.ImportResult.Ok,
        /**
         * The book file open when it arrived (khata.db / khata_b<id>.db): the question is asked of that business only
         * (23 Oct 2026, the review's R40: after a switch, a yes meant for one shop replaced another's book).
         */
        val bookFile: String? = null
    )

    /**
     * The pairing waiting for the owner's answer. It stays until the owner
     * answers (22 Oct 2026, the review: it was taken off at once, and a lock
     * or a sign-out in between lost the question while the phone waited).
     */
    val offers = MutableStateFlow<Incoming?>(null)

    /** Counts the pairings finished on this computer, so the open book reads itself again. */
    val joined = MutableStateFlow(0L)

    /** A phone's book the owner chose to keep as a new business: taken by that business's book when it opens. */
    private var pending: Pair<LiveWire.Offer, com.innovation313.roshankhata.data.BackupCodec.ParsedBackup>? = null
    /** The business made for [pending]; null when none was named. */
    private var pendingFor: Long? = null

    /** A waiting book was let go because another business opened than the one it was for; the phone is asked to join again. */
    @Volatile var droppedPending = false
        private set

    @Synchronized
    fun keepPending(offer: LiveWire.Offer, data: com.innovation313.roshankhata.data.BackupCodec.ParsedBackup, forBusiness: Long? = null) {
        pending = offer to data
        pendingFor = forBusiness
        droppedPending = false
    }

    /**
     * The waiting book, once, for the business it was kept for ([open]: the one asking). Any other business gets nothing
     * and the book is let go (22 Dec 2026, the audit, H4-03): when the new shop could not be opened, the shop the owner
     * went back to took the phone's book and was replaced by it.
     */
    @Synchronized
    fun takePending(open: Long? = null): Pair<LiveWire.Offer, com.innovation313.roshankhata.data.BackupCodec.ParsedBackup>? {
        val book = pending ?: return null
        val mine = pendingFor == null || pendingFor == open
        pending = null
        pendingFor = null
        if (!mine) droppedPending = true
        return book.takeIf { mine }
    }

    /** This computer's own install id, made once and kept beside the books. */
    fun install(home: File): String {
        val f = File(home, "live.install")
        var had: String? = null
        FileReplace.readOrBak(f) { x -> had = x.readText().trim().takeIf { it.length == 32 }; had != null }
        fun save(id: String) = runCatching {
            home.mkdirs()
            val tmp = File(f.path + ".tmp")
            tmp.writeText(id)
            replaceAtomically(tmp, f)
        }
        had?.let { id ->
            if (!File(f.path + ".bak").exists()) save(id)
            return id
        }
        // It is there and cannot be read now (a virus scanner holds it): no new id. One was made and written over it, the
        // book then looked like another install's, and live sync went off for no reason (24 Dec 2026, BC-3489).
        if (f.exists()) f.readBytes()
        val id = LiveSync.newHex(16)
        save(id)
        save(id)
        return id
    }

    fun name(): String = PhoneSync.computerName().ifBlank { "Computer" }

    /**
     * How far the log of the book in [file] had come, per book id, kept in
     * [home] (live.marks): a book file put back from an older copy (File
     * History, a USB copy) is caught when it opens and stops syncing instead
     * of handing out line numbers the phone has already passed.
     */
    fun marks(home: File, file: String): LiveSync.LogMarks = FileMarks(File(home, "live.marks"), file)

    private val MARKS_LOCK = Any()

    private class FileMarks(private val store: File, private val file: String) : LiveSync.LogMarks {
        private fun k(book: String) = "$file|$book"
        /** Null while the file is there and cannot be read: the next mark would leave only one book's line in it. */
        private fun load(): java.util.Properties? {
            var p = java.util.Properties()
            if (!store.exists()) return p
            if (FileReplace.readOrBak(store) { f -> p = java.util.Properties(); f.inputStream().use { p.load(it) }; true }) return p
            return if (runCatching { store.readBytes() }.isSuccess) java.util.Properties() else null
        }
        override fun get(book: String): Long? = synchronized(MARKS_LOCK) { load()?.getProperty(k(book))?.toLongOrNull() }
        override fun put(book: String, seq: Long) {
            synchronized(MARKS_LOCK) {
                val p = load() ?: return
                if (p.getProperty(k(book)) == seq.toString()) return
                p.setProperty(k(book), seq.toString())
                runCatching {
                    store.parentFile?.mkdirs()
                    val tmp = File(store.path + ".tmp")
                    tmp.outputStream().use { p.store(it, null) }
                    replaceAtomically(tmp, store)
                }
            }
        }
    }

    /**
     * A live-sync failure a round passed over, written to logs/errors.log ([CrashLog]) — kept to a few lines an
     * hour by [com.innovation313.roshankhata.data.LiveTrouble] (23 Oct 2026, the handover: they were dropped unread).
     */
    private fun trouble(where: String, e: Throwable) {
        com.innovation313.roshankhata.data.LiveTrouble.note(where, e)
    }

    /** [block], its failure written down ([trouble]) and [fallback] given instead — as the runCatching it replaced. */
    private inline fun <T> logged(where: String, fallback: T, block: () -> T): T =
        try { block() } catch (e: Throwable) { trouble(where, e); fallback }

    /** The shared engine's failures (a WiFi round, a pairing) go to this computer's log too. */
    private fun sinkTo(home: File) {
        com.innovation313.roshankhata.data.LiveTrouble.sink = { where, e ->
            CrashLog.write(home, "$where (not a crash: live sync went on)", e)
        }
    }

    /** The book now open: its live sync checked, and the computer listening when it syncs. */
    suspend fun attach(book: KhataDatabase, home: File, file: String) {
        db = book
        this.home = home
        this.file = file
        sinkTo(home)
        // The last book's relay time and WiFi mark are not this one's (23 Oct 2026, the second review).
        relayState.value = RelayState.Unknown
        lastWifi = 0L
        // The last book's letter never numbers this one's documents (NumberMark).
        NumberMark.mark = null
        val on = logged("opening the book", false) { LiveSync.check(book.syncSql(), install(home), marks(home, file)) }
        if (on) NumberMark.mark = logged("the book's letter", null) { LiveSync.mark(book.syncSql()) }
        if (on) start() else if (pairSecret == null) stop()
    }

    /** Listens (on [LiveWire.PORT] when it is free); the port, or null when nothing could be opened. Blocking for up to two seconds. */
    @Synchronized
    fun start(): Int? {
        server?.let { if (!it.isClosed) return it.localPort }
        // The phone looks for the computer on LiveWire.PORT only: a moment after the app was closed Windows may
        // still hold it, so it is asked for a few times (reusing the address) before any other port is taken.
        var s: ServerSocket? = null
        for (attempt in 0 until 5) {
            s = runCatching {
                ServerSocket().apply { reuseAddress = true; bind(java.net.InetSocketAddress(LiveWire.PORT)) }
            }.getOrNull()
            if (s != null) break
            try { Thread.sleep(400) } catch (e: InterruptedException) { break }
        }
        val sock: ServerSocket = s ?: runCatching { ServerSocket(0) }.getOrNull() ?: return null
        server = sock
        stopped = false
        // Raised before any thread that compares itself with it is started (R3b-18).
        ++generation
        serveOn(sock)
        // A phone that lost this computer's address calls for it on the same port (UDP): answered here, with
        // proof of the book's key and the port the rounds are served on.
        runCatching {
            java.net.DatagramSocket(null as java.net.SocketAddress?).apply {
                reuseAddress = true; broadcast = true; bind(java.net.InetSocketAddress(LiveWire.PORT))
            }
        }.getOrNull()?.let { u ->
            seeker = u
            thread(isDaemon = true, name = "live-seek") { LiveWire.answerSeeks(u, { stopped }, { key() }, { servedPort() }) }
        }
        // Not on LiveWire.PORT: a phone already joined will not find this port, so the right one is asked
        // for again every ten seconds and served as well once it is free.
        if (sock.localPort != LiveWire.PORT) {
            val mineNow = generation
            thread(isDaemon = true, name = "live-port") {
                while (!stopped && generation == mineNow) {
                    try { Thread.sleep(10_000) } catch (e: InterruptedException) { break }
                    val p = runCatching { ServerSocket().apply { reuseAddress = true; bind(java.net.InetSocketAddress(LiveWire.PORT)) } }.getOrNull()
                    if (p != null) {
                        synchronized(this) { if (stopped) runCatching { p.close() } else { extra = p; serveOn(p) } }
                        break
                    }
                }
            }
        }
        // The relay, for a phone away from the shop's WiFi (Marhala 2): only when the owner turned it on for
        // this book, never while live sync is stopped for everyone, and only while the phone has not been seen
        // on the WiFi for a while; quiet rounds wait longer and longer (22 Oct 2026, the review: every computer
        // asked every 15 s, all day, against one daily limit shared by every book).
        val mine = generation
        thread(isDaemon = true, name = "live-cloud") {
            var wait = CLOUD_MS
            while (!stopped && generation == mine) {
                val d = db
                val now = System.currentTimeMillis()
                // Marked before the round: a nudge landing while it runs still wakes the wait after it.
                val since = LiveLines.newsMark()
                // The kill switch is read here (every 6 h, on this thread) even while the phone is on the WiFi and the
                // relay is not needed: the connection threads only read the cached word (23 Oct 2026).
                logged("the kill switch", false) { LiveControl.halted(now) }
                // A book given to a phone whose word never came in 15 minutes: given up, as the phone gives up its own.
                if (d != null) {
                    val off = logged("a given book's wait", false) {
                        runBlocking { LiveGive.expire(d.syncSql(), now) { LiveCloud.leaveAll(d.syncSql()) } }
                    }
                    if (off) NumberMark.mark = null
                }
                // The phone on this WiFi talks to the computer directly — unless the book has other devices too (another
                // phone away from the shop): each device sends only its own changes, so this one keeps the relay going.
                val alone = d == null || logged("live state", 0) { runBlocking { LiveSync.state(d.syncSql()).peers.size } } <= 1
                wait = if (d == null || LiveCloud.base == null || (wifiRecently(now) && alone)) CLOUD_MS
                // Cloudflare first, then the owner's hosting (22 Oct 2026).
                // The later relays are read by time (LiveCloud.othersDue, every two minutes at most), not every eighth
                // round: with the line open a round comes only every five minutes (23 Oct 2026, the review's R83).
                else when (val r = logged("relay round", null) { runBlocking { LiveCloud.roundAll(d.syncSql(), readOthers = LiveCloud.othersDue(d.syncSql(), now)) } }) {
                    is LiveCloud.Result.Done -> {
                        noteRound(d)
                        // A device of the book on another version is not hidden by the others' changes (BC-259): the
                        // window says which to update; the wait below is the good devices' own.
                        relayState.value = RelayState.Live(now, r.took, r.refused?.takeIf { LiveSync.needsUpdate(it) })
                        if (r.carried > 0 || r.wrote > 0) traffic.tryEmit(Traffic(out = r.carried > 0, came = r.wrote > 0, relay = true))
                        // A device whose parcels come by the owner's hosting: no line, nudge or Firebase there wakes
                        // this computer for its changes, so the HTTP clock (15 s up to a minute) stands (R83).
                        val lineless = runCatching { runBlocking { LiveCloud.peerOnLinelessRoad(d.syncSql()) } }.getOrDefault(false)
                        when {
                            r.more -> 1000L
                            r.took > 0 -> CLOUD_MS
                            lineless -> minOf(wait * 2, CLOUD_MS * 4)
                            // The live line wakes the wait on news: on a clock only every five minutes, to be sure.
                            LiveLines.anyOpen() -> CLOUD_QUIET_MAX_MS
                            else -> minOf(wait * 2, CLOUD_QUIET_MAX_MS)
                        }
                    }
                    LiveCloud.Result.Off, LiveCloud.Result.NotPaired -> { relayState.value = RelayState.Off; CLOUD_OFF_MS }
                    LiveCloud.Result.Halted -> { relayState.value = RelayState.Down(HALTED); minOf(wait * 2, CLOUD_QUIET_MAX_MS) }
                    is LiveCloud.Result.Refused -> if (r.why == LiveRound.LOST) {
                        // The phone asks for lines this book let go of (its book went back to an older copy): only
                        // joining again mends it — the window and the bell then say so (OFF_RESTORED), as on the phone.
                        logged("leaving the relays", Unit) { runBlocking { LiveCloud.leaveAll(d!!.syncSql()) } }
                        logged("turning live sync off", Unit) { runBlocking { LiveSync.disable(d!!.syncSql(), LiveSync.OFF_RESTORED) } }
                        NumberMark.mark = null
                        relayState.value = RelayState.Off
                        CLOUD_OFF_MS
                    } else { relayState.value = RelayState.Down(r.why); minOf(wait * 2, CLOUD_QUIET_MAX_MS) }
                    // Unreachable, or the round threw: the window says so instead of nothing (22 Oct 2026, the review).
                    else -> { relayState.value = RelayState.Down("unreachable"); minOf(wait * 2, CLOUD_QUIET_MAX_MS) }
                }
                try {
                    if (d != null && LiveLines.anyOpen()) {
                        // News: the relay's nudge, or this computer writing something (its log grew).
                        val before = logged("the log's line", 0L) { runBlocking { LiveSync.lastSeq(d.syncSql()) } }
                        // Its own log looked at every 5 s, not every second (R129), as on the phone.
                        LiveLines.waitForNews(wait, since, checkMs = 5_000L) { runBlocking { LiveSync.lastSeq(d.syncSql()) } > before }
                    } else Thread.sleep(wait)
                } catch (e: InterruptedException) { break }
            }
        }
        return sock.localPort
    }

    /** How the relay road stands, for the Live sync window: never silent about a relay that is down. */
    sealed interface RelayState {
        object Unknown : RelayState
        object Off : RelayState
        /** [refused]: a device of the book whose message was refused over its version though others' were taken (BC-259). */
        data class Live(val at: Long, val took: Int, val refused: String? = null) : RelayState
        data class Down(val why: String) : RelayState
    }
    val relayState = MutableStateFlow<RelayState>(RelayState.Unknown)

    /**
     * A round that carried changes (3 Nov 2026, the window's moving dots, the phone's LiveRunner.Traffic): [out] this
     * computer's changes went, [came] another device's were written here, [relay] by the relay. Never for a quiet round.
     */
    data class Traffic(val out: Boolean, val came: Boolean, val relay: Boolean)
    val traffic = kotlinx.coroutines.flow.MutableSharedFlow<Traffic>(
        extraBufferCapacity = 4, onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST
    )
    /** Whether a phone did a WiFi round here lately: the window draws the shop's WiFi as the road in use. */
    fun wifiRecently(now: Long = System.currentTimeMillis()): Boolean = com.innovation313.roshankhata.data.DeviceClock.since(lastWifi, now) < WIFI_QUIET_MS

    /** [RelayState.Down]'s word for the kill switch: the window says live sync is paused, not that a relay is down. */
    const val HALTED = "halted"

    private const val CLOUD_MS = 15_000L
    /** A quiet relay is asked at most every five minutes. */
    private const val CLOUD_QUIET_MAX_MS = 5 * 60_000L
    /** The relay not turned on for this book: looked at again every minute. */
    private const val CLOUD_OFF_MS = 60_000L
    /** The phone did a WiFi round this recently: the relay is not needed. */
    private const val WIFI_QUIET_MS = 2 * 60_000L

    /** The port the phone knows, opened late after another was taken first. */
    @Volatile private var extra: ServerSocket? = null
    /** Where phones' calls for this computer are answered. */
    @Volatile private var seeker: java.net.DatagramSocket? = null

    /** The port rounds are served on: the phone's own when it is open, else the one taken instead. */
    private fun servedPort(): Int = extra?.takeIf { !it.isClosed }?.localPort ?: server?.localPort ?: LiveWire.PORT

    private fun serveOn(sock: ServerSocket) {
        thread(isDaemon = true, name = "live-sync") {
            LiveWire.serve(
                sock,
                stop = { stopped },
                pairSecret = { pairSecret },
                onOffer = { o -> takeOffer(o) },
                bookKey = { key() },
                // A pairing's book arrives onto this computer's own folder, never into memory (23 Oct 2026).
                spool = home?.let { File(it, "from-phone") },
                // A phone that scanned the give code asks for this book (LiveGive).
                giveSecret = { giveSecret.get() },
                onGive = { a -> give(a) },
                onRound = { r -> answer(r) }
            )
        }
    }

    /**
     * A phone's pairing: its book saved and read whole before the phone is
     * told it was taken (22 Oct 2026, the review: "taken" was said before
     * the book was even read, and a book that did not read left the phone
     * waiting for ever). One pairing per code on the screen.
     */
    private fun takeOffer(o: LiveWire.Offer): Boolean {
        val h = home ?: return false
        val read = logged("a pairing's book", null) {
            val arrived = o.file
            val f = if (arrived != null) PhoneSync.saveIncomingFile(h, arrived) else PhoneSync.saveIncoming(h, o.backup)
            val (r, d) = com.innovation313.roshankhata.data.BackupCodec.parseFile(f)
            if (r is com.innovation313.roshankhata.data.BackupCodec.ImportResult.Ok && d != null) Incoming(o.withFile(null), f, d, r, file) else null
        } ?: return false
        pairSecret = null
        offers.value = read
        return true
    }

    /** The book is about to close (a switch, the app closing): nothing of live sync holds it any more. */
    @Synchronized
    fun detach(book: KhataDatabase) {
        if (db !== book) return
        // A give code shown for this book gives nothing once it closed.
        giveSecret.set(null)
        stop()
        db = null
        relayState.value = RelayState.Unknown
    }

    @Synchronized
    fun stop() {
        stopped = true
        runCatching { LiveLines.closeAll() }
        runCatching { server?.close() }
        runCatching { extra?.close() }
        runCatching { seeker?.close() }
        server = null
        extra = null
        seeker = null
    }

    private fun key(): String? = db?.let { d -> logged("the book's key", null) { runBlocking { LiveSync.identity(d.syncSql())?.key } } }

    private fun answer(r: JSONObject): JSONObject? {
        val d = db ?: return null
        // Stopped for everyone (LiveControl): the computer answers nothing, as the phone asks nothing. The word as
        // last read — the network read is the cloud thread's, never a phone's connection waiting 10 s for GitHub.
        if (LiveControl.haltedCached()) return null
        // The book's tick for a parcel that wrote rows, before and after (LiveSync.changes).
        val before = LiveSync.changes.value
        val reply = runBlocking { LiveRound.answer(d.syncSql(), r) } ?: return null
        lastWifi = System.currentTimeMillis()
        noteRound(d)
        // What this round really carried, for the window's dots (3 Nov 2026): the phone's changes in only when they
        // wrote rows here — a parcel sent again, or one answered with a gap, writes none (the review); this book's out.
        val came = LiveSync.changes.value != before
        val went = (reply.optJSONObject("parcel")?.optJSONArray("c")?.length() ?: 0) > 0
        if (came || went) traffic.tryEmit(Traffic(out = went, came = came, relay = false))
        return reply
    }

    /** After a round: this book's letter (it may have moved, LiveSync.settleMark) and its log's high line. */
    private fun noteRound(d: KhataDatabase) {
        logged("after a round", Unit) {
            runBlocking {
                val sql = d.syncSql()
                NumberMark.mark = LiveSync.mark(sql)
                val f = file
                val h = home
                if (f != null && h != null) LiveSync.noteMark(sql, marks(h, f))
            }
        }
    }

    /**
     * After the owner said yes to the phone's book (it is restored): this
     * computer joins that book's live sync, having read the phone's log up
     * to the line the book was taken at, for that pairing only.
     */
    suspend fun join(book: KhataDatabase, home: File, file: String, offer: LiveWire.Offer) {
        val sql = book.syncSql()
        sinkTo(home)
        // The sender, and every other device it knew as far as the copy held of each (LiveCrew, 23 Oct 2026); one
        // transaction, so a failure leaves the book as the restore made it, not half joined.
        LiveCrew.join(sql, install(home), name(), offer, offer.peers, marks(home, file))
        NumberMark.mark = LiveSync.mark(sql)
        db = book
        this.home = home
        this.file = file
        start()
        joined.value = joined.value + 1
    }
}

/**
 * The Live sync window: the code a phone scans to join (Backup → Live sync
 * with the computer → Join the computer), and how live sync stands. With
 * [export] (the book written as a backup is), it can also show a give code:
 * a new phone takes this computer's book (LiveGive, 23 Oct 2026).
 */
@Composable
fun LiveSyncDialog(book: KhataDatabase, onClose: () -> Unit, export: (suspend (File) -> Unit)? = null) {
    val c = LocalRoshanColors.current
    val scope = rememberSaveScope()
    val saving = rememberSaving()
    val words = com.innovation313.roshankhata.words.LocalWords.current
    val secret = remember { WifiSync.newSecret() }
    // The adapters and the computer's name too: with VPN adapters or a slow name lookup they held the window (22 Dec 2026).
    var hosts by remember { mutableStateOf<List<String>>(emptyList()) }
    var pcName by remember { mutableStateOf("") }
    // The port is opened away from the window's thread (it may wait up to two seconds for Windows to let go
    // of it, 22 Oct 2026, the review: the window froze while it did).
    var port by remember { mutableStateOf<Int?>(null) }
    var opening by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        val (at, name) = withContext(Dispatchers.IO) { PhoneSync.lanAddresses() to PhoneSync.computerName() }
        hosts = at
        pcName = name
        port = withContext(Dispatchers.IO) { LiveDesk.start() }
        opening = false
    }
    // Not read yet, could not be read, or read: "Live sync is off" is said only of a book that says so itself.
    var load by remember { mutableStateOf<LoadState<LiveSync.State>>(LoadState.Reading) }
    // A stop, a switch or a removal that did not go through (22 Dec 2026, the audit: each looked done).
    var problem by remember { mutableStateOf<String?>(null) }
    suspend fun readState() {
        load = withContext(Dispatchers.IO) {
            try { LoadState.Ready(LiveSync.state(book.syncSql())) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Throwable) {
                // Once in errors.log, not again every two seconds while it lasts.
                if (load !is LoadState.Failed) DeskKit.note("Reading live sync", e)
                LoadState.Failed
            }
        }
    }
    /** What the book itself says of the relay switch; null when it cannot be read. */
    suspend fun relayStored(): Boolean? = withContext(Dispatchers.IO) { runCatching { book.khataDao().settingValue(BookSettings.LIVE_RELAY) == "1" }.getOrNull() }
    // The devices whose last parcel this version refused, by device, with the reason ("schema 47"): which one to update.
    var skews by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    // The devices removed here that still send: nothing of theirs is taken, and the owner is told (BC-3480).
    var knocks by remember { mutableStateOf<List<String>>(emptyList()) }
    // The relay on the internet: one switch for the book (BookSettings.LIVE_RELAY), off until the owner turns it on.
    var relay by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        relay = relayStored() ?: false
    }
    // The conflicts opened for reading (empty until "See what changed").
    var views by remember { mutableStateOf<List<LiveSync.ConflictView>>(emptyList()) }
    // A money row's conflict the owner asked to clear: once cleared, the other version is gone.
    var clearing by remember { mutableStateOf<LiveSync.ConflictView?>(null) }
    // A joined device the owner is about to remove: (device id, its name).
    var removing by remember { mutableStateOf<Pair<String, String>?>(null) }
    var qr by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(port, hosts) {
        val p = port
        val name = pcName
        qr = if (p == null || hosts.isEmpty()) null else withContext(Dispatchers.Default) {
            runCatching { PhoneSync.qr(LiveWire.inviteText(LiveWire.Invite(hosts, p, secret, name))).toComposeImageBitmap() }.getOrNull()
        }
    }
    // Giving this computer's book to a phone: the give code in place of the join code while it is shown.
    val giving by LiveDesk.giving.collectAsState()
    var giveQr by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(port, hosts, giving) {
        val p = port
        val g = giving
        val name = pcName
        // The code before it is gone at once: its secret is spent.
        giveQr = null
        if (p != null && hosts.isNotEmpty() && g is LiveDesk.Giving.Waiting) giveQr = withContext(Dispatchers.Default) {
            runCatching { PhoneSync.qr(LiveWire.inviteText(LiveWire.Invite(hosts, p, g.secret, name, give = true))).toComposeImageBitmap() }.getOrNull()
        }
    }
    // The book given: the relay was turned on for it before the copy (LiveGive.prepare).
    LaunchedEffect(giving) { if (giving is LiveDesk.Giving.Sent) relay = true }
    DisposableEffect(Unit) {
        LiveDesk.pairSecret = secret
        onDispose {
            LiveDesk.closeGive()
            if (LiveDesk.pairSecret == secret) LiveDesk.pairSecret = null
            // Not syncing a book: no reason to keep a port open once the window is gone.
            CoroutineScope(Dispatchers.IO).launch {
                if (runCatching { LiveSync.identity(book.syncSql()) }.getOrNull() == null) LiveDesk.stop()
            }
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            readState()
            skews = withContext(Dispatchers.IO) { runCatching { LiveSync.skewed(book.syncSql()) }.getOrDefault(emptyMap()) }
            knocks = withContext(Dispatchers.IO) { runCatching { com.innovation313.roshankhata.data.LiveCrew.knocks(book.syncSql()) }.getOrDefault(emptyList()) }
            delay(2000)
        }
    }

    removing?.let { (device, name) ->
        AskDialog(word(W.live_remove), word(W.live_remove_confirm, name), word(W.live_remove), onConfirm = {
            removing = null
            saving.run(scope, onFail = { problem = words.text(W.save_failed_not_saved) }) {
                problem = null
                withContext(Dispatchers.IO) { LiveForget.device(book.syncSql(), device) }
                readState()
            }
        }, onDismiss = { removing = null }, danger = true)
    }
    fun clear(v: LiveSync.ConflictView) = saving.run(scope, onFail = { problem = words.text(W.save_failed_not_saved) }) {
        withContext(Dispatchers.IO) { LiveSync.clearConflict(book.syncSql(), v.id) }
        views = views.filter { it.id != v.id }
        readState()
    }
    // Turning live sync off asks first, as the phone does (Marhala 4, part 10 — the audit: one click stopped it).
    var stopping by remember { mutableStateOf(false) }
    // Changes the other devices have not taken stay here for good once it is off: said first, as on the phone (H7-11).
    val unsent = (load as? LoadState.Ready)?.value?.waiting?.coerceAtMost(Int.MAX_VALUE.toLong())?.toInt() ?: 0
    val stopWords = listOfNotNull(
        if (unsent > 0) com.innovation313.roshankhata.words.plural(com.innovation313.roshankhata.words.WP.live_changes_waiting, unsent, unsent) else null,
        word(W.live_stop_confirm)
    ).joinToString("\n\n")
    if (stopping) AskDialog(word(W.live_stop), stopWords, word(W.live_stop), onConfirm = {
        stopping = false
        // The window closes only once the book itself is off: a stop that failed looked done, and the shop still synced.
        saving.run(scope, onFail = { problem = words.text(W.save_failed_not_saved) }) {
            problem = null
            withContext(Dispatchers.IO) {
                runCatching { LiveCloud.leaveAll(book.syncSql()) }
                LiveSync.disable(book.syncSql())
                check(!LiveSync.state(book.syncSql()).on) { "Live sync did not stop" }
            }
            NumberMark.mark = null
            LiveDesk.stop()
            onClose()
        }
    }, onDismiss = { stopping = false }, danger = true, height = if (unsent > 0) 330 else 280)

    clearing?.let { v ->
        AskDialog(word(W.live_conflict_clear), word(W.conflict_clear_ask), word(W.live_conflict_clear), onConfirm = {
            clearing = null
            clear(v)
        }, onDismiss = { clearing = null }, danger = true)
    }

    val s = (load as? LoadState.Ready)?.value
    val peers = s?.peers.orEmpty()
    // The QR to join or to give, with its steps. First while nothing is joined; after the devices once they are
    // (the audit: a syncing book opened on the code, its devices and their state below the fold).
    val joinPart: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().card().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val g = giving
            if (g is LiveDesk.Giving.Idle) {
                Text(word(W.live_pc_steps), color = c.ink, fontSize = 14.sp)
                qr?.let { Image(it, contentDescription = word(W.live_title_pc), modifier = Modifier.size(260.dp)) }
                if (export != null && port != null && hosts.isNotEmpty()) {
                    FluentButton(word(W.live_give), { LiveDesk.openGive(export) }, kind = ButtonKind.STANDARD)
                }
            } else {
                Text(word(W.live_give), color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(word(W.live_give_steps), color = c.ink, fontSize = 14.sp)
                giveQr?.let { Image(it, contentDescription = word(W.live_give), modifier = Modifier.size(260.dp)) }
                when (g) {
                    is LiveDesk.Giving.Asking -> {
                        Text(
                            word(W.live_give_ask, Format.isolate(g.name.ifBlank { "—" }), Format.isolate(g.host.ifBlank { "—" })),
                            color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium
                        )
                        WrapRow {
                            FluentButton(word(W.live_give_allow), { LiveDesk.answerGive(true) }, kind = ButtonKind.ACCENT)
                            FluentButton(word(W.live_give_refuse), { LiveDesk.answerGive(false) }, kind = ButtonKind.STANDARD)
                        }
                    }
                    is LiveDesk.Giving.Sending -> Text(
                        word(W.live_give_sending, Format.isolate(g.name.ifBlank { "—" })), color = c.ink, fontSize = 14.sp
                    )
                    is LiveDesk.Giving.Sent -> Text(
                        word(W.live_give_sent, Format.isolate(g.name.ifBlank { "—" }), g.code),
                        color = Look.accent, fontSize = 15.sp, fontWeight = FontWeight.Medium
                    )
                    LiveDesk.Giving.Failed -> Text(word(W.live_give_failed), color = c.owedToMe, fontSize = 14.sp)
                    else -> {}
                }
                WrapRow {
                    if ((g is LiveDesk.Giving.Sent || g == LiveDesk.Giving.Failed) && export != null) {
                        FluentButton(word(W.live_give_new_code), { LiveDesk.openGive(export) }, kind = ButtonKind.STANDARD)
                    }
                    if (g !is LiveDesk.Giving.Sending && g !is LiveDesk.Giving.Asking) FluentButton(word(W.back), { LiveDesk.closeGive() }, kind = ButtonKind.SUBTLE)
                }
            }
            if (!opening && (port == null || hosts.isEmpty())) Text(word(W.wifi_pc_no_network), color = c.owedToMe, fontSize = 14.sp)
            else if (port != null) Text(Format.ltr(hosts.joinToString("  \u00b7  ") + "  :" + port), color = c.textMuted, fontSize = 12.sp)
            Text(word(W.wifi_pc_firewall), color = c.textMuted, fontSize = 12.sp)
        }
    }
    // Where the book stands: on or off, the relay, the devices with when each was heard, conflicts.
    val statusPart: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().card().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val lock = LiveSync.lockTrouble
            if (s != null && s.on && s.identity == null && lock != null) Text(
                word(W.live_status_key_busy, lock), color = c.owedToMe, fontSize = 15.sp, fontWeight = FontWeight.Medium
            )
            else if (s == null) LoadBox(load, { scope.launch { readState() } }) { }
            else if (!s.on) Text(
                word(if (s.offWhy == LiveSync.OFF_RESTORED) W.live_status_rejoin else W.live_status_off),
                color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Medium
            )
            else if (peers.isEmpty()) Text(word(W.live_pc_none), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            else {
                // The relay road, as it stands: live, off, or down with the relay's own word.
                val rs by LiveDesk.relayState.collectAsState()
                // The two roads drawn (3 Nov 2026, the owner's mockup): the WiFi while a phone was here lately, else
                // the relay as it stands; dots only when a round carried changes (LiveRoads reads LiveDesk.traffic).
                var wifiNow by remember { mutableStateOf(LiveDesk.wifiRecently()) }
                LaunchedEffect(Unit) {
                    while (true) {
                        wifiNow = LiveDesk.wifiRecently()
                        kotlinx.coroutines.delay(2_000)
                    }
                }
                val road = when {
                    wifiNow -> LiveRoad.WIFI
                    relay && rs is LiveDesk.RelayState.Live -> LiveRoad.RELAY
                    relay && rs is LiveDesk.RelayState.Down -> LiveRoad.DOWN
                    else -> LiveRoad.IDLE
                }
                LiveRoads(road)
                // This book's changes no road can carry right now: how many wait to go.
                val waiting = s.waiting.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                if ((road == LiveRoad.DOWN || road == LiveRoad.IDLE) && waiting > 0) Tag(
                    com.innovation313.roshankhata.words.plural(com.innovation313.roshankhata.words.WP.live_changes_waiting, waiting, waiting),
                    Look.warn, Look.warnTint
                )
                if (relay) when (val r = rs) {
                    is LiveDesk.RelayState.Live -> {
                        Text(word(W.live_pc_relay_ok, Format.dateTime(r.at)), color = Look.accent, fontSize = 13.sp)
                        // The relay is up and others' changes came, but one device is on another version: said here too,
                        // not only under that device below (which name it is: the device lines).
                        r.refused?.let { why ->
                            skewLine(com.innovation313.roshankhata.words.LocalWords.current, null, why)?.let {
                                Text(it, color = c.owedToMe, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                    // The kill switch is its own sentence; a reason code in the owner's language (LiveWhy, as the phone).
                    is LiveDesk.RelayState.Down -> Text(
                        if (r.why == LiveDesk.HALTED) word(W.live_status_halted)
                        // Another version of the app on the far side is no relay trouble: say which device to update.
                        else if (LiveSync.needsUpdate(r.why)) skewLine(com.innovation313.roshankhata.words.LocalWords.current, null, r.why) ?: r.why
                        else word(W.live_pc_relay_down, Format.isolate(com.innovation313.roshankhata.data.LiveWhy.text(com.innovation313.roshankhata.words.LocalWords.current, r.why))),
                        color = c.owedToMe, fontSize = 13.sp
                    )
                    else -> {}
                }
                Text(word(W.live_devices), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                val now = System.currentTimeMillis()
                peers.forEach { p ->
                    val name = p.name?.takeIf { it.isNotBlank() } ?: "—"
                    // "Live" only for a device heard within its daily heartbeat (25 Oct 2026, the audit: a phone
                    // silent for weeks was shown green and "Live"); else when it was last seen, red past a week.
                    val heard = p.seen?.let { Format.dateTime(it) }
                    val (line, colour) = when (peerState(p.seen, now)) {
                        PeerState.LIVE -> word(W.live_status_live, name, heard ?: "—") to Look.accent
                        PeerState.QUIET -> (name wideDot word(W.live_device_seen, heard ?: "—")) to c.ink
                        PeerState.STALE -> (name wideDot word(W.live_device_seen, heard ?: "—")) to c.owedToMe
                        PeerState.NEVER -> (name wideDot word(W.live_device_never)) to c.textMuted
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Avatar(name, 30)
                        Text(line, color = colour, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        FluentButton(word(W.live_remove), { removing = p.device to name }, kind = ButtonKind.SUBTLE)
                    }
                    // This version refused that device's last parcel: which of the two is to be updated.
                    skews[p.device]?.let { why ->
                        skewLine(com.innovation313.roshankhata.words.LocalWords.current, p.name, why)?.let {
                            Text(it, color = c.owedToMe, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 42.dp))
                        }
                    }
                }
            }
            if (s != null && s.on) for (name in knocks)
                Text(word(W.live_knock, Format.isolate(name.ifBlank { "—" })), color = c.owedToMe, fontSize = 13.sp)
            if (s != null && s.on) {
                // Also through the internet: the owner's choice, said plainly (22 Oct 2026, the review).
                // The box shows what the book holds after the write, never what was only asked for.
                TickRow(relay, word(W.live_relay), enabled = !saving.busy) { next ->
                    saving.run(scope, onFail = { problem = words.text(W.save_failed_not_saved) }) {
                        problem = null
                        val written = withContext(Dispatchers.IO) {
                            runCatching { book.khataDao().setSetting(BookSettings.LIVE_RELAY, if (next) "1" else null) }
                        }
                        relayStored()?.let { relay = it }
                        written.getOrThrow()
                    }
                }
                Text(word(W.live_relay_help), color = c.textMuted, fontSize = 12.sp)
                if (s.held > 0) Text(word(W.live_held, s.held), color = c.owedToMe, fontSize = 13.sp)
            }
            if ((s?.conflicts ?: 0) > 0) {
                Text(word(W.live_conflicts, s!!.conflicts), color = c.textMuted, fontSize = 13.sp)
                FluentButton(word(W.live_conflicts_show), {
                    scope.launch { views = withContext(Dispatchers.IO) { runCatching { LiveSync.conflictViews(book.syncSql()) }.getOrDefault(emptyList()) } }
                }, kind = ButtonKind.STANDARD)
            }
            // What changed on both at once: each field as it is now and as the other version had it, in the
            // owner's words (ConflictWords, shared with the phone: it showed the book's column names and values).
            views.forEach { v ->
                Column(
                    Modifier.fillMaxWidth().background(Look.subtle, Look.card).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(com.innovation313.roshankhata.data.ConflictWords.table(words, v.table) wideDot Format.dateTime(v.at), color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    // Every field, as they come (what is wrong and the money first): eight were shown, and the rest went unseen on the clear.
                    v.fields.forEach { (field, now, saved) ->
                        Text(com.innovation313.roshankhata.data.ConflictWords.field(words, field), color = c.textMuted, fontSize = 12.sp)
                        Text(word(W.live_conflict_now, com.innovation313.roshankhata.data.ConflictWords.value(words, field, now) ?: "—"), color = c.ink, fontSize = 13.sp)
                        Text(word(W.live_conflict_saved, com.innovation313.roshankhata.data.ConflictWords.value(words, field, saved) ?: "—"), color = c.owedToMe, fontSize = 13.sp)
                    }
                    FluentButton(word(W.live_conflict_clear), {
                        if (v.table in LiveSync.MONEY_TABLES) clearing = v else clear(v)
                    }, kind = ButtonKind.SUBTLE)
                }
            }
        }
    }

    AppDialog(onCloseRequest = onClose, onPreviewKeyEvent = escCloses(onClose), title = word(W.live_title_pc), state = rememberDialogState(width = fitW(620.dp), height = fitH(860.dp))) {
        DialogFrame(word(W.live_title_pc), onClose = onClose, footerStart = {
            if (s?.on == true) FluentButton(word(W.live_stop), { stopping = true }, kind = ButtonKind.DANGER, enabled = !saving.busy)
        }, footer = {
            FluentButton(word(W.close), onClose, kind = ButtonKind.STANDARD)
        }) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(word(W.live_explain), color = c.textMuted, fontSize = 13.sp)
                problem?.let { StatusText(it, bad = true) }
                if (s != null && s.on && peers.isNotEmpty()) { statusPart(); joinPart() }
                else { joinPart(); statusPart() }
            }
        }
    }
}

/**
 * What the Live sync window says about a device whose parcel this version refused ([LiveSync.skewed]): its name, its
 * version against this computer's, and which of the two to update ("update this computer" / "update that phone").
 * Null when [why] is not a version refusal.
 */
internal fun skewLine(words: com.innovation313.roshankhata.words.Words, device: String?, why: String): String? =
    com.innovation313.roshankhata.data.LiveWhy.skewText(words, why, device, computer = true)

/** How a joined device stands in the Live sync window, by when it was last heard (one rule with the phone's card: LivePeers). */
internal typealias PeerState = com.innovation313.roshankhata.data.PeerState

internal fun peerState(seen: Long?, now: Long): PeerState = com.innovation313.roshankhata.data.LivePeers.standing(seen, now)
