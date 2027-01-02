package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.promiseDay
import com.innovation313.roshankhata.data.promiseKept

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberDialogState
import androidx.compose.ui.window.rememberWindowState
import com.innovation313.roshankhata.data.BackupCodec
import com.innovation313.roshankhata.data.DesktopDatabase
import com.innovation313.roshankhata.data.FileShopSettings
import com.innovation313.roshankhata.data.Money
import com.innovation313.roshankhata.data.RecycleBinRule
import com.innovation313.roshankhata.data.binSweep
import com.innovation313.roshankhata.data.PartyTotals
import com.innovation313.roshankhata.data.PartyWithBalance
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.LedgerEntry
import com.innovation313.roshankhata.data.Party
import com.innovation313.roshankhata.screens.RecycleBinScreen
import com.innovation313.roshankhata.screens.balanceColour
import com.innovation313.roshankhata.screens.AboutScreen
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.screens.RoshanTheme
import com.innovation313.roshankhata.ui.BidiPort
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.NameSearch
import com.innovation313.roshankhata.ui.dot
import com.innovation313.roshankhata.ui.dotted
import com.innovation313.roshankhata.ui.wideDot
import com.innovation313.roshankhata.words.AppLanguages
import com.innovation313.roshankhata.words.ProvideWords
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.WP
import com.innovation313.roshankhata.words.Words
import com.innovation313.roshankhata.words.desktopWords
import com.innovation313.roshankhata.words.plural
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.focus.focusRequester
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import com.innovation313.roshankhata.data.AnswerBook
import com.innovation313.roshankhata.data.LiveSync
import com.innovation313.roshankhata.data.dayAfter
import com.innovation313.roshankhata.data.syncSql
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.util.Locale

/**
 * Roshan Khata on the computer, first version (KMP Phase 6a): the book's
 * customers with their balances, search, a phone backup restored into it,
 * and About. Everything it shows comes from the shared module — the
 * database, the backup format, the money format, the words.
 */
fun main(args: Array<String>) {
    // CI's packaged-runtime check (desktop.yml): the app's own launcher and runtime, nothing of the app opened.
    if (args.firstOrNull() == "--runtime-self-check") { RuntimeSelfCheck.main(args); return }
    // Live sync's port must be free again right after a restart (22 Oct 2026): Windows' JDK binds exclusively by
    // default, and then every connection still in TIME_WAIT (four minutes) keeps port 47313 from being opened.
    System.setProperty("sun.net.useExclusiveBind", "false")
    val home = DesktopDatabase.home()
    // SQLite's library is unpacked into the temp folder; a Windows account named in Urdu, Hindi or Bengali made that path
    // non-ASCII and the native loader failed (8 Nov 2026 review, M80): then the temp folder is the app's own ASCII one.
    asciiTempFolder()
    // Any crash is written down before anything else runs (Report a problem shows it).
    CrashLog.install(home)
    DeskKit.home = home
    // Live sync's line to the relay is the JDK's own WebSocket (23 Oct 2026).
    com.innovation313.roshankhata.data.LiveLines.maker = com.innovation313.roshankhata.data.JdkLines
    // One Roshan Khata at a time on this computer (21 Oct 2026, SingleInstance).
    val lock = SingleInstance.acquire(home)
    if (lock == null) {
        // The open window comes to the front by itself; one that is closing, or cannot be called, is told about as before.
        if (!SingleInstance.call(home) || !SingleInstance.answered(home)) SingleInstance.tellAlreadyOpen()
        return
    }
    clearOldNativeCopies()
    // Books from a phone that were never answered (a crash, a closed window) do not stay on disk (R41).
    PhoneSync.clearIncoming(home)
    try { application { app(home) } } finally { lock.release() }
}

/**
 * SQLite's library is unpacked into Windows' TEMP folder every time the app
 * starts, and the old copies were never removed — some 3 MB a start, for ever
 * (21 Oct 2026, the critical review). Copies older than a day are cleared on
 * the way in; the one in use is locked by Windows and simply stays.
 */
private fun asciiTempFolder() {
    runCatching {
        val tmp = System.getProperty("java.io.tmpdir") ?: return
        if (tmp.all { it.code in 32..126 }) return
        // The first of these that is plain ASCII and can be written (ProgramData and Public exist on every Windows).
        val candidates = listOfNotNull(System.getenv("ProgramData"), System.getenv("PUBLIC"), System.getenv("SystemDrive")?.let { "$it\\" })
        for (base in candidates) {
            if (!base.all { it.code in 32..126 }) continue
            val dir = java.io.File(base, "RoshanKhata-tmp")
            if ((dir.isDirectory || dir.mkdirs()) && dir.canWrite()) { System.setProperty("java.io.tmpdir", dir.path); return }
        }
    }
}

private fun clearOldNativeCopies() {
    runCatching {
        val tmp = java.io.File(System.getProperty("java.io.tmpdir") ?: return)
        val dayAgo = System.currentTimeMillis() - 24L * 60 * 60 * 1000
        // A crash mid-copy leaves a whole book (PIN hashes and all) as rk-copy-*.tmp: gone after an hour (m85).
        val hourAgo = System.currentTimeMillis() - 60L * 60 * 1000
        // "Back up now" writes such a book too, as rk-backup-* (R6a-28).
        tmp.listFiles { f -> f.isFile && (f.name.startsWith("rk-copy-") || f.name.startsWith("rk-backup-")) && f.name.endsWith(".tmp") && f.lastModified() < hourAgo }
            ?.forEach { runCatching { it.delete() } }
        tmp.listFiles { f -> f.isFile && f.name.startsWith("sqliteJni", ignoreCase = true) && f.name.endsWith(".dll", ignoreCase = true) && f.lastModified() < dayAgo }
            ?.forEach { runCatching { it.delete() } }
    }
}

/** A small window while the book is checked and opened, or why it could not be (21 Oct 2026). */
@Composable
private fun OpeningWindow(
    words: Words,
    failed: Boolean,
    onClose: () -> Unit,
    /** Why it could not be opened, for support (R85); shown small under the sentence. */
    detail: String? = null,
    /** Another business to open instead (R28): its button's words and what it does. */
    other: Pair<String, () -> Unit>? = null,
    /** The owner's own look from the first window on (22 Dec 2026: it was always light, left to right, at normal size). */
    theme: ThemeChoice = ThemeChoice.LIGHT,
    rtl: Boolean = false,
    textSize: Int = 1
) {
    Window(
        onCloseRequest = onClose,
        title = words.text(W.app_name),
        icon = painterResource("roshan_khata_icon.png"),
        state = rememberWindowState(width = 460.dp, height = if (failed) 340.dp else 180.dp, position = androidx.compose.ui.window.WindowPosition(Alignment.Center))
    ) {
        DeskTheme(dark = theme.dark(androidx.compose.foundation.isSystemInDarkTheme())) {
          val screen = androidx.compose.ui.platform.LocalDensity.current
          CompositionLocalProvider(
            LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
            androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(screen.density, screen.fontScale * TEXT_FACTORS[textSize])
          ) {
            val c = LocalRoshanColors.current
            Column(
                Modifier.fillMaxSize().background(c.surface).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!failed) {
                    androidx.compose.material3.CircularProgressIndicator(color = c.brandGreenText)
                    Text(words.text(W.book_opening), color = c.ink, fontSize = 15.sp)
                } else {
                    Text(words.text(W.book_cannot_open), color = c.ink, fontSize = 15.sp)
                    detail?.let { Text(it, color = c.textMuted, fontSize = 12.sp, maxLines = 3) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FluentButton(words.text(W.close), onClose, kind = ButtonKind.STANDARD)
                        other?.let { (label, open) -> FluentButton(label, open, kind = ButtonKind.ACCENT) }
                    }
                }
            }
          }
        }
    }
}

/** The new shop a phone's book was put aside for, until a shop opens: any other shop opening says the book was not joined. */
@Volatile private var pairingFor: Long? = null

/** Whether this choice is dark now, [system] being what Windows is set to. */
internal fun ThemeChoice.dark(system: Boolean): Boolean = when (this) { ThemeChoice.SYSTEM -> system; ThemeChoice.LIGHT -> false; ThemeChoice.DARK -> true }

/**
 * [work] waited for at most [ms]; false when it was not done by then. A copy to a stick or a share that stopped answering
 * blocks its thread and no coroutine deadline cuts that short, so it runs on a thread of its own that the window does not
 * wait for past the deadline (22 Dec 2026: the closed app stayed in memory and the next start said "already open").
 */
internal suspend fun waitAtMost(ms: Long, work: suspend () -> Unit): Boolean {
    val job = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO).launch { runCatching { work() } }
    return kotlinx.coroutines.withTimeoutOrNull(ms) { job.join(); true } ?: run { job.cancel(); false }
}

@Composable
private fun androidx.compose.ui.window.ApplicationScope.app(home: File) {
    // The open business: its own book and its own shop settings. Switching
    // closes the old book (DisposableEffect) before the new one is used.
    val businesses = remember { Businesses(home) }
    var active by remember { mutableStateOf(businesses.activeId()) }
    // The business open before the last switch: offered when the new one cannot be opened (R28, 23 Oct 2026).
    var previous by remember { mutableStateOf<Long?>(null) }
    val settings = remember(active) { FileShopSettings(businesses.settingsFile(active)).also { it.refreshDisplay() } }
    // Once a day, a checked copy of the open book (the phone's Snapshots); a failure never stops the app.
    val dailyDir = remember(active) { DailyCopies.dir(home, active) }
    // The app's language: the owner's choice (app.properties), else the computer's.
    // Counter mode and the wrong-PIN count belong to this computer: read before anything is shown.
    val appPrefs = remember {
        AppPrefs(File(home, "app.properties")).also {
            com.innovation313.roshankhata.data.Access.store = it.accessStore
            com.innovation313.roshankhata.data.Access.guard = AppPrefs.AccessGuard.pinGuard()
            // Which computer this is comes from Windows, not from a file anyone can edit (22 Oct 2026, the review).
            com.innovation313.roshankhata.data.Access.machineId = { MachineId.read() }
            com.innovation313.roshankhata.data.Digits.nativeOnPrint = it.nativeDigits()
            RadarDesk.attach(it)
            DeskFaith.attach(it)
            DeskGuests.attach(it)
            ZoneDesk.attach(it)
        }
    }
    // This computer's own counts of the app's openings and the calculator's sums (17 Nov 2026, the phone's UsageLog), beside
    // app.properties and never in a book: the app starting is one opening — once, here, not again on a business switch.
    remember {
        DeskUsage.attach(UsageCounts(File(home, "usage.properties")))
        DeskUsage.opened()
    }
    var language by remember { mutableStateOf(appPrefs.language() ?: Locale.getDefault().toLanguageTag()) }
    val locale = remember(language) { Locale.forLanguageTag(language).also { Locale.setDefault(it) } }
    val words = remember(locale) { desktopWords(locale) }
    val rtl = BidiPort.isRtlLocale(locale)
    // The save dialog's question (DeskKit.saveAs) is asked outside Compose, in the window's language.
    androidx.compose.runtime.SideEffect { DeskKit.words = words }
    // The book, checked first (BookHealth) — on a worker thread, with a window up (21 Oct 2026).
    // The check reads the whole file; while it ran on the window's own thread no window appeared
    // for seconds and owners clicked the shortcut again. A book that cannot be read is left
    // exactly as it is, and the window says so.
    var opened by remember(active) { mutableStateOf<BookHealth.Opened?>(null) }
    var openFailed by remember(active) { mutableStateOf(false) }
    var openError by remember(active) { mutableStateOf<Throwable?>(null) }
    var emptyButSetAside by remember(active) { mutableStateOf(false) }
    LaunchedEffect(active) {
        val outside = appPrefs.backupFolder()?.let { DailyCopies.outside(it, active) }
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val o = BookHealth.open(businesses.dbFile(active), settings, listOfNotNull(dailyDir, outside))
                // BC-1062: a book rebuilt from a copy may hold other rows under the ids its words were confirmed for: each is asked again.
                if (o.recoveredFrom != null) DeskAliases.store(businesses, active).unconfirmAll()
                // An empty book beside one set aside earlier: said once, so no work goes into the wrong one.
                val empty = o.corruptKept == null && o.setAside.isNotEmpty() && o.db.khataDao().partiesWithBalanceOnce().isEmpty()
                o to empty
            }
        }
        result.onSuccess { (o, empty) ->
            // Kept as the one to open next time only once it opened (R28): a switch to a book that cannot be
            // opened was saved first, and every start then opened it, failed and closed.
            if (businesses.activeId() != active) runCatching { withContext(Dispatchers.IO) { businesses.switchTo(active) } }
            emptyButSetAside = empty; opened = o
        }.onFailure { e ->
            // The reason is kept (R85): errors.log, so Report a problem can send it.
            withContext(Dispatchers.IO) { runCatching { CrashLog.write(home, "Opening the book ${businesses.dbFile(active).name}", e) } }
            openError = e
            openFailed = true
        }
    }
    val book = opened
    if (book == null) {
        val back = previous ?: (if (active != 1L) 1L else null)
        OpeningWindow(
            words, failed = openFailed, onClose = { exitApplication() },
            detail = openError?.let { e -> (e.cause ?: e).let { it.message ?: it.javaClass.simpleName } },
            other = back?.takeIf { openFailed && it != active && businesses.list().any { b -> b.id == it } }?.let { id ->
                val name = FileShopSettings(businesses.settingsFile(id)).businessName()
                    ?: businesses.list().firstOrNull { it.id == id }?.name ?: words.text(W.app_name)
                words.text(W.business_switch_open_named, name) to { previous = null; active = id }
            },
            theme = appPrefs.theme(), rtl = rtl, textSize = appPrefs.textSize()
        )
        return
    }
    val db = book.db
    var recoveryTold by remember(active) { mutableStateOf(book.corruptKept == null && !emptyButSetAside) }
    // Live sync is let go of before the book closes (a business switch): a round in flight must not reopen the
    // old file through a closed handle (23 Oct 2026, the second review).
    DisposableEffect(db) { onDispose { runCatching { LiveDesk.detach(db) }; runCatching { db.close() } } }
    // The due days as this computer's zone has them, read once a run as Java reads the zone (24 Dec 2026).
    LaunchedEffect(db) { withContext(Dispatchers.IO) { runCatching { com.innovation313.roshankhata.data.DueDays.follow(db.syncSql()) } } }
    // The shop's logo, signature, stamp and payment QR for its invoices, one set per business.
    val images = remember(active) { com.innovation313.roshankhata.desktop.invoice.ProfileImages.forBusiness(home, active) }
    LaunchedEffect(db) {
        // A rebuilt book is older than the one that was damaged: what stands in the outside folder is set aside before the
        // first copy of this one goes there, whenever that is (R6a-20, BC-3312).
        if (book.corruptKept != null) withContext(Dispatchers.IO) { DailyCopies.bookRebuilt(dailyDir) }
        runCatching { DailyCopies.makeToday(db.khataDao(), settings, dailyDir) }
    }
    // Live sync with the phone (22 Oct 2026): listening while this book syncs.
    var liveFailed by remember(active) { mutableStateOf<String?>(null) }
    // A phone's book that found no empty shop to go into (22 Dec 2026): nothing was written, and the owner is told.
    var pendingNotTaken by remember(active) { mutableStateOf(false) }
    LaunchedEffect(db) {
        withContext(Dispatchers.IO) {
            val file = businesses.dbFile(active).name
            // A phone's book the owner chose to keep as a new business: that (new, empty) book takes it and joins. Only the
            // shop made for it, and only while nothing is written in it: when the new shop could not be opened the window
            // went back to the shop before, and the phone's book would have replaced that one.
            val meant = pairingFor
            pairingFor = null
            if (meant != null && meant != active) pendingNotTaken = true
            LiveDesk.takePending(active)?.let { (offer, data) ->
                val empty = runCatching { db.khataDao().let { it.partiesWithBalanceOnce().isEmpty() && it.binnedPartyCount() == 0 && it.lastEntryActivity() == 0L } }.getOrDefault(false)
                if (!empty) { pendingNotTaken = true; return@let }
                runCatching {
                    LiveSync.disable(db.syncSql())
                    restore(data, db, settings, keepAccess = false, home = home, businessId = active, aliases = DeskAliases.store(businesses, active))
                    LiveDesk.join(db, home, file, offer)
                }.onFailure { e ->
                    // Said, never passed over (22 Oct 2026, the review): the phone waits for a yes that is not coming.
                    liveFailed = e.message ?: e.javaClass.simpleName
                }
            }
            runCatching { LiveDesk.attach(db, home, file) }
        }
    }
    // Light, dark or as Windows is: the phone's Theme choice, kept for every shop on this computer.
    var theme by remember { mutableStateOf(appPrefs.theme()) }
    var textSize by remember { mutableStateOf(appPrefs.textSize()) }
    var invoiceFields by remember(active) { mutableStateOf(appPrefs.invoiceFields(active)) }
    // A restored copy brought this computer's own choices back (DeskChoices): the switches are read again.
    val choicesBack by com.innovation313.roshankhata.data.DeskChoices.restored.collectAsState()
    LaunchedEffect(choicesBack) { if (choicesBack > 0) invoiceFields = appPrefs.invoiceFields(active) }
    // App Lock: with a PIN set, nothing of the book is composed until it is typed (LockScreen).
    // A counter computer opens on its own sign-in (CounterGate), a PIN already: App Lock is not asked as well.
    // The counter's open ticket survives App Lock and a counter sign-out (8 Nov 2026 review, M84); a shop switch starts a new one.
    val counterDraft = remember(active) { com.innovation313.roshankhata.data.CounterDraft() }
    // And on the disk (22 Dec 2026, BC-2202): a power cut lost a half-rung ticket. What was found on opening is asked about
    // before the till's own changes are written over it.
    val ticketJournal = remember(active) { CounterJournal.of(home, active) }
    // Each waits for the one who typed it, or the owner (B-11); meanwhile the counter works, and its own bill is kept.
    var ticketsFound by remember(active) { mutableStateOf<List<CounterJournal.Kept>>(emptyList()) }
    var ticketAnswered by remember(active) { mutableStateOf(false) }
    LaunchedEffect(active) {
        val free = withContext(Dispatchers.IO) { ticketJournal.setAside() }
        ticketsFound = withContext(Dispatchers.IO) {
            ticketJournal.found().filterNot { k ->
                // Written to the book just as the power went: it is a sale (or a held bill) already.
                val written = k.postingAt?.let { at -> runCatching { db.khataDao().salesBetween(at, at + 1).isNotEmpty() || db.khataDao().heldSalesOnce().any { it.timestamp == at } }.getOrDefault(false) } ?: false
                if (written) k.file?.delete()
                written
            }
        }
        // Not moved: the till's changes are not written over it, and it is found again at the next opening.
        if (free) ticketAnswered = true
    }
    LaunchedEffect(active, ticketAnswered) {
        if (ticketAnswered) androidx.compose.runtime.snapshotFlow {
            Triple(CounterJournal.worth(counterDraft), counterDraft.posting, counterDraft.snapshot())
        }.collectLatest { (worth, posting, typed) ->
            if (posting) return@collectLatest
            ticketJournal.settled()
            // Whose it is, before the wait: the counter may be signed out by then.
            val by = CounterJournal.signedIn()
            if (worth) kotlinx.coroutines.delay(700)
            withContext(Dispatchers.IO) { if (worth) ticketJournal.keep(typed, by) else ticketJournal.forget() }
        }
    }
    // And the entry form that was open, typing and all (RK-228): App Lock takes the page away, the window keeps this.
    val entryKeep = remember(active) { EntryKeep() }
    // And every other form of the page, for the person who typed it (BC-3310).
    val pageKeep = remember(active) { PageKeep() }
    DisposableEffect(active) {
        CounterJournal.listen(home, active) { java.awt.EventQueue.invokeLater { counterDraft.clear(); ticketsFound = emptyList(); pageKeep.forget(); entryKeep.clear() } }
        onDispose { CounterJournal.listen(home, active, null) }
    }
    var unlocked by remember { mutableStateOf(!appPrefs.hasPin() || com.innovation313.roshankhata.data.Access.counterMode) }
    // And it comes back by itself after a while with nothing typed or clicked in any of the app's
    // windows (21 Oct 2026: it was asked once at the start, then the book stayed open all day).
    // Java's own event hook sees the dialog windows too, so typing in a long form keeps it open.
    val lastInput = remember { java.util.concurrent.atomic.AtomicLong(com.innovation313.roshankhata.data.Access.monotonicNow()) }
    DisposableEffect(Unit) {
        val listener = java.awt.event.AWTEventListener {
            // Counted on the running clock, never the computer's date: a clock put back an hour kept the lock away an hour.
            val at = com.innovation313.roshankhata.data.Access.monotonicNow()
            // The first touch after a long quiet (a laptop that slept) locks first: the 30 s check below may not have run (L132).
            val before = lastInput.getAndSet(at)
            if (idleTooLong(before, at) && appPrefs.hasPin() && !com.innovation313.roshankhata.data.Access.counterMode) unlocked = false
            // A manager's or the owner's session on a counter ends after five idle minutes (22 Oct 2026, the review).
            com.innovation313.roshankhata.data.Access.touch(at)
        }
        val toolkit = java.awt.Toolkit.getDefaultToolkit()
        toolkit.addAWTEventListener(listener, java.awt.AWTEvent.KEY_EVENT_MASK or java.awt.AWTEvent.MOUSE_EVENT_MASK or java.awt.AWTEvent.MOUSE_WHEEL_EVENT_MASK)
        onDispose { toolkit.removeAWTEventListener(listener) }
    }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(30_000)
            if (unlocked && appPrefs.hasPin() && !com.innovation313.roshankhata.data.Access.counterMode && idleTooLong(lastInput.get(), com.innovation313.roshankhata.data.Access.monotonicNow())) unlocked = false
            com.innovation313.roshankhata.data.Access.expireIfIdle()
        }
    }
    // The shop's trade (its words, units and which pages show), re-read when the owner changes it.
    var tradeTick by remember { mutableIntStateOf(0) }
    val tradeAlone = remember(active, tradeTick) { TradeKit.of(settings.tradeKey(), settings.otherTradeItems()) }
    // The tools it shows (schema 47): asked of the book, and again when a switch, a product, a customer or a worker changes there.
    var bookTools by remember(active, tradeTick) { mutableStateOf<Set<com.innovation313.roshankhata.data.ShopTool>?>(null) }
    LaunchedEffect(active, tradeTick, db) {
        try {
            db.khataDao().observeToolSources().collect {
                bookTools = withContext(Dispatchers.IO) { com.innovation313.roshankhata.data.ShopTools.of(db.khataDao(), tradeAlone.chosen) }
            }
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { RestoreAfterCommit.noteToLog("Shop tools", e) }
    }
    val trade = remember(tradeAlone, bookTools) { bookTools?.let { tradeAlone.copy(tools = it) } ?: tradeAlone }
    // The second place for the copies (USB, Google Drive folder): today's copy there on opening,
    // and again on closing so the day's last work leaves the computer too. A missing stick
    // never stops the app; the Daily copies page says it could not be reached.
    var outsideFolder by remember { mutableStateOf(appPrefs.backupFolder()) }
    val outsideDir = outsideFolder?.let { DailyCopies.outside(it, active) }
    LaunchedEffect(db, outsideDir) {
        // Not when the book was just rebuilt from an older copy: the outside one may be the newer.
        if (outsideDir != null && book.corruptKept == null) runCatching { DailyCopies.makeOutside(db.khataDao(), settings, outsideDir, dailyDir) }
    }
    // Auto backup (20 Oct): today's copy, here and in the outside folder, rewritten every hour the
    // app stays open, so a day's work is never more than an hour behind in the copies.
    LaunchedEffect(db, outsideDir) {
        while (true) {
            kotlinx.coroutines.delay(60L * 60 * 1000)
            runCatching { DailyCopies.makeToday(db.khataDao(), settings, dailyDir, refresh = true) }
            if (outsideDir != null) runCatching { DailyCopies.makeOutside(db.khataDao(), settings, outsideDir, dailyDir) }
        }
    }
    // A business switch (R76, 23 Oct 2026): the book being left gets its closing copies first, here and in the
    // outside folder, as on closing the app — switching used to cancel the hourly and after-sale copies and write
    // nothing, so up to an hour of that shop's work was in no copy. Then whoever was signed in is signed out
    // (shop A's manager is not a manager in shop B, 22 Oct) and the other book opens; it is kept as the one to
    // open next time only once it opened (R28).
    var switchingTo by remember { mutableStateOf<Long?>(null) }
    // The last things done with a book that is being left, by a switch or by closing: its copies here and outside, then the
    // customers' khata pages (22 Dec 2026: only the ten-minute round sent them, so a page kept the old balance).
    suspend fun leaveBook() {
        // The open bill was rung up, held or thrown away; one found and not answered yet stays for the next opening.
        if (counterDraft.isEmpty && ticketAnswered) ticketJournal.forget()
        waitAtMost(90_000) {
            runCatching { DailyCopies.makeToday(db.khataDao(), settings, dailyDir, refresh = true) }
            outsideDir?.let { dir -> runCatching { DailyCopies.makeOutside(db.khataDao(), settings, dir, dailyDir) } }
        }
        waitAtMost(5_000) {
            val place = KhataLinkDesk.place(home)
            if (KhataLinkDesk.used(place))
                KhataLinkDesk.flush(db.khataDao(), db, place, businesses.dbFile(active).absolutePath, KhataLinkDesk.look(settings, appPrefs.language()))
        }
    }
    switchingTo?.let { to ->
        LaunchedEffect(to) {
            withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) { leaveBook() }
            com.innovation313.roshankhata.data.Access.signOut()
            previous = active
            switchingTo = null
            active = to
        }
    }
    // Keyboard shortcuts for the counter (Phase 9a): the open page fills these in.
    val keys = remember { KeyActions() }
    // Nothing of the page runs behind the PIN screen or the counter's sign-in (22 Dec 2026: F12 posted the open ticket there).
    keys.shut = { !unlocked || com.innovation313.roshankhata.data.Access.locked }
    // Closing (21 Oct 2026): the window goes at once and the day's last copies are written after it,
    // here and in the outside folder. The closing copy used to run on the window's own thread, so a
    // slow USB stick left a frozen "Not responding" window — and this computer's own copy was not
    // refreshed on closing at all.
    var closing by remember { mutableStateOf(false) }
    // A ticket on the counter or typing in a form is asked about first, on closing and on a switch alike (22 Dec 2026: both
    // threw it away without a word); [leaving] is what goes on once that is answered.
    var leaving by remember { mutableStateOf<(() -> Unit)?>(null) }
    // On the PIN screen nobody has said who he is (R6a-16, BC-3307): the open bill is neither shown nor given up there. It
    // stays in its file for the next opening; typing in a form is asked about in one plain sentence.
    val behindLock = { !unlocked || com.innovation313.roshankhata.data.Access.locked }
    val leaveAsked: (() -> Unit) -> Unit = { go ->
        val kept = pageKeep.anyTyped || entryKeep.open != null && OpenDialogs.count == 0
        if (nothingUnfinished(counterDraft.isEmpty || behindLock(), OpenDialogs.anyTyped(), kept)) go() else leaving = go
    }
    // Not in the middle of a switch: that shop's copies are being written, and the window says so.
    val closeApp: () -> Unit = { if (switchingTo == null) leaveAsked { closing = true } }
    if (closing) LaunchedEffect(Unit) {
        Reminders.remove()
        withContext(Dispatchers.IO) { leaveBook() }
        runCatching { LiveDesk.detach(db) }
        runCatching { db.close() }
        exitApplication()
    }
    // Opened filling the screen: a laptop's 768 rows otherwise cut off the entry buttons.
    val mainWindow = rememberWindowState(placement = WindowPlacement.Maximized, width = 1100.dp, height = 740.dp)
    Window(
        visible = !closing,
        onCloseRequest = closeApp,
        onPreviewKeyEvent = { keys.handle(it) },
        title = words.text(W.app_name),
        icon = painterResource("roshan_khata_icon.png"),
        state = mainWindow
    ) {
        // Narrower or lower than this the pages have no room to be read (the owner's laptop shows 1093 x 535).
        LaunchedEffect(Unit) { window.minimumSize = java.awt.Dimension(900, 520) }
        // A second start of the app brings this window forward (BC-2206). Not while it is closing: the caller is told so.
        LaunchedEffect(closing) {
            while (!closing) {
                if (withContext(Dispatchers.IO) { SingleInstance.called(home) }) {
                    mainWindow.isMinimized = false
                    // Windows lets a program in the background only blink on the taskbar; on top for a moment, it comes.
                    window.isAlwaysOnTop = true
                    window.toFront()
                    window.requestFocus()
                    window.isAlwaysOnTop = false
                }
                kotlinx.coroutines.delay(500)
            }
        }
        // Brought back from the taskbar after being minimised: the app came to the front again, an opening (the phone's
        // "its screens went from none to one"). Another window taking the focus, or a page change, is not.
        LaunchedEffect(mainWindow) {
            var wasMinimized = mainWindow.isMinimized
            androidx.compose.runtime.snapshotFlow { mainWindow.isMinimized }.collect { minimized ->
                if (wasMinimized && !minimized) DeskUsage.opened()
                wasMinimized = minimized
            }
        }
        val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
        LaunchedEffect(theme, systemDark) {
            DwmTitleBar.apply(window, theme.dark(systemDark))
        }
        DeskTheme(dark = theme.dark(systemDark)) {
            ProvideWords(words) {
                // The owner's text size on top of Windows' own scale, as the phone multiplies its own.
                val screen = androidx.compose.ui.platform.LocalDensity.current
                CompositionLocalProvider(
                    LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
                    androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(screen.density, screen.fontScale * TEXT_FACTORS[textSize])
                ) {
                    val shut = behindLock()
                    val person = CounterJournal.signedIn()
                    // Asked as the lock comes down, before the page leaves the drawing: whose typing goes with it.
                    val lastIn = remember(active) { arrayOf<String?>(null) }
                    remember(active, shut) { if (shut) lastIn[0]?.let { pageKeep.typed(it, OpenDialogs.anyTyped()) } }
                    androidx.compose.runtime.SideEffect { if (!shut) lastIn[0] = person }
                    if (!unlocked) LockScreen(appPrefs) { unlocked = true }
                    // A counter with nobody signed in: nothing of the book until someone does (21 Oct 2026).
                    else if (com.innovation313.roshankhata.data.Access.locked) key(active) { CounterGate(db.khataDao(), settings.businessName(), onClose = closeApp) }
                    else key(active) { pageKeep.Page(person, leftBy = { lastIn[0] ?: person }) { GateHost(db.khataDao()) { BackupPasswordHost(); CompositionLocalProvider(LocalTrade provides trade) { Book(
                        keys = keys,
                        db = db,
                        dao = db.khataDao(),
                        load = { db.khataDao().partiesWithBalanceOnce() },
                        shopName = { settings.businessName() },
                        settings = settings,
                        restore = { data, keepAccess -> restore(data, db, settings, keepAccess, home = home, businessId = active, aliases = DeskAliases.store(businesses, active)) },
                        backup = { file, progress -> backup(file, db, settings, progress) },
                        onLanguage = { tag -> appPrefs.setLanguage(tag); language = tag },
                        theme = theme,
                        onTheme = { t -> appPrefs.setTheme(t); theme = t },
                        textSize = textSize,
                        onTextSize = { level -> appPrefs.setTextSize(level); textSize = level },
                        invoiceFields = invoiceFields,
                        onInvoiceFields = { f -> appPrefs.setInvoiceFields(f, active); invoiceFields = f },
                        rtl = rtl,
                        words = words,
                        businesses = businesses,
                        activeBusiness = active,
                        // Another shop's book: whoever was signed in here is not signed in there (22 Oct 2026, the review:
                        // shop A's manager stayed a manager in shop B, and B's sales carried A's staff name).
                        onSwitch = { id -> if (id != active) leaveAsked { Reminders.forgetClick(); switchingTo = id } },
                        counterDraft = counterDraft,
                        entryKeep = entryKeep,
                        dailyDir = dailyDir,
                        images = images,
                        home = home,
                        outsideFolder = outsideFolder,
                        outsideDir = outsideDir,
                        onBackupFolder = { f -> appPrefs.setBackupFolder(f); outsideFolder = f },
                        onTradeChanged = { tradeTick++ },
                        appPrefs = appPrefs
                    ) } } } }
                    // An owner's PIN from before six digits were asked: a longer one, once the owner is in (22 Oct 2026).
                    var changingOwnerPin by remember { mutableStateOf(false) }
                    if (com.innovation313.roshankhata.data.Access.ownerPinShort && !com.innovation313.roshankhata.data.Access.locked && !changingOwnerPin) {
                        AskDialog(
                            word(W.access_owner_pin), word(W.access_owner_pin_short), word(W.access_owner_pin_change),
                            onConfirm = { changingOwnerPin = true },
                            onDismiss = { com.innovation313.roshankhata.data.Access.ownerPinShort = false }
                        )
                    }
                    if (changingOwnerPin) OwnerPinDialog(db.khataDao(), hasPin = true) {
                        changingOwnerPin = false
                        com.innovation313.roshankhata.data.Access.ownerPinShort = false
                    }
                    // Up to a minute and a half with a slow stick: over the page, so no bill or entry is begun in a book that is
                    // being left (R6a-15, BC-3308; the other shop cannot be deleted under it either, R6a-50).
                    if (switchingTo != null) AppDialog({}, rememberDialogState(width = fitW(460.dp), height = fitH(200.dp)), word(W.businesses_title), closable = false) {
                        Text(word(W.switch_saving_copies), Modifier.padding(24.dp), color = LocalRoshanColors.current.ink, fontSize = 14.sp)
                    }
                    SaveFailedHost()
                    // The customer's own screen stays when the shopkeeper opens another page (22 Dec 2026, W2-41); it goes with
                    // the lock, as the counter page does.
                    if (unlocked && !com.innovation313.roshankhata.data.Access.locked) CustomerWindow.Host(
                        counterDraft, settings.businessName() ?: words.text(W.app_name),
                        images.file(com.innovation313.roshankhata.desktop.invoice.ProfileImages.Kind.QR)
                    )
                    // Over an empty till only: a bill being typed is never put away for an old one.
                    if (unlocked && !com.innovation313.roshankhata.data.Access.locked && counterDraft.isEmpty)
                        ticketsFound.firstOrNull { CounterJournal.mayAnswer(it.by) }?.let { kept ->
                            androidx.compose.runtime.key(kept) {
                                TicketFoundQuestion(kept, counterDraft, db.khataDao(), onBack = { ticketJournal.keep(kept.fields) }) { ticketsFound = ticketsFound - kept }
                            }
                        }
                    leaving?.let { go ->
                        if (shut) {
                            if (pageKeep.anyTyped || entryKeep.open != null) AskDialog(
                                word(W.form_discard_title), word(W.form_discard_msg), word(W.bp_leave_discard), danger = true,
                                onConfirm = { leaving = null; go() }, onDismiss = { leaving = null }
                            ) else LaunchedEffect(Unit) { leaving = null }
                        } else LeaveQuestion(
                            counterDraft, db.khataDao(), onPosting = ticketJournal::posting,
                            // Thrown away on the owner's word: it is not offered again tomorrow.
                            onLeave = { leaving = null; counterDraft.clear(); go() },
                            // The ticket is held; anything typed elsewhere is still asked about.
                            onHeld = { leaving = null; leaveAsked(go) },
                            onStay = { leaving = null }
                        )
                    }
                    if (pendingNotTaken) TellDialog(word(W.live_title_pc), word(W.live_pending_not_taken), { pendingNotTaken = false }, height = 300)
                    liveFailed?.let { why ->
                        TellDialog(word(W.live_title_pc), word(W.live_join_failed, why), { liveFailed = null })
                    }
                    if (!recoveryTold) {
                        // The book was damaged and rebuilt (or could not be): said once, before any work.
                        // Or it is empty while a book set aside earlier still sits beside it (21 Oct 2026).
                        val from = book.recoveredFrom
                        TellDialog(
                            word(W.book_recovered_title),
                            if (book.corruptKept == null && emptyButSetAside) words.text(W.book_set_aside_note, book.setAside.first().absolutePath)
                            else (if (from != null) words.text(W.book_recovered_from, Format.dateTime(from.lastModified()))
                            else words.text(W.book_recovered_none)) + "\n\n" + words.text(W.book_corrupt_kept, book.corruptKept?.absolutePath.orEmpty()),
                            { recoveryTold = true }, height = 340
                        )
                    }
                }
            }
        }
    }
}

/** What a chosen file came to: a parsed book to confirm, or why it was refused. */
private sealed interface Picked {
    /** [live]: the book came with a phone's live pairing; on yes, this computer also joins its live sync. */
    data class Ready(
        val file: File,
        val data: BackupCodec.ParsedBackup,
        val ok: BackupCodec.ImportResult.Ok,
        val live: com.innovation313.roshankhata.data.LiveWire.Offer? = null
    ) : Picked
    data class Refused(val why: String) : Picked
}

/**
 * The whole book to [file] in the phone's format, streamed; returns the file's
 * size. Written on this computer's own disk first and then copied to where the
 * owner chose (22 Oct 2026, the review: straight to a USB stick, the export
 * held the book's transaction for as long as the stick took, and the counter
 * waited).
 */
private suspend fun backup(
    file: File,
    db: com.innovation313.roshankhata.data.KhataDatabase,
    settings: FileShopSettings,
    /** How far the book is written, a whole percent (the header's backup chip, 3 Nov 2026). */
    progress: (Int) -> Unit = {},
    /** Where this file goes (D14, 25 Nov 2026): the plan says whether it is locked. */
    way: com.innovation313.roshankhata.data.BackupProtection.Way = com.innovation313.roshankhata.data.BackupProtection.Way.BACK_UP_NOW
): Long = withContext(Dispatchers.IO) {
    // Locked with the owner's backup password by default (D14: every file that leaves the computer; the switch turns it
    // off). Protection on and the password unreadable: no file, never an open one. Protection on and none set yet: the
    // caller asked first (BackupPasswordPrompt.first) — reaching here without one writes nothing.
    val seal = when (val plan = DeskBackupPassword.plan(way)) {
        com.innovation313.roshankhata.data.BackupProtection.Plan.Plain -> null
        com.innovation313.roshankhata.data.BackupProtection.Plan.NeedFirstPassword -> throw com.innovation313.roshankhata.data.BackupProtection.NeedsPassword()
        is com.innovation313.roshankhata.data.BackupProtection.Plan.Unavailable -> throw com.innovation313.roshankhata.data.BackupPassword.Unavailable(plan.why)
        is com.innovation313.roshankhata.data.BackupProtection.Plan.Seal -> plan
    }
    val local = File.createTempFile("rk-backup-", ".tmp")
    try {
        com.innovation313.roshankhata.data.BackupSeal.writer(local.outputStream(), seal?.password, hint = seal?.hint).use {
            BackupCodec.exportTo(db.khataDao(), settings.businessName(), BackupCodec.profileToJson(settings), it, progress = progress)
        }
        // Whole or not at all: straight onto an older file, a full stick left half of the new one and none of the old (R6a-27).
        writeWhole(file) { java.nio.file.Files.copy(local.toPath(), it.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING) }
    } finally {
        local.delete()
    }
    file.length()
}

/**
 * The ledger in one transaction, then the shop's details — the phone's order. The ledger is the restore: once it has
 * committed, a shop profile that cannot be written is told to errors.log and the restore still counts as done (BC-245,
 * 24 Nov 2026: it threw from here, the caller said "not restored" for a replaced book and, for a live pairing, never
 * joined). The shop's old details stand; the owner sets them in Business Profile.
 */
private suspend fun restore(
    data: BackupCodec.ParsedBackup,
    db: com.innovation313.roshankhata.data.KhataDatabase,
    settings: FileShopSettings,
    /** False for a live pairing: the phone's book exactly, its PINs and counter keys too. */
    keepAccess: Boolean = true,
    /** The business's own words (plan 15.5): each asked again once the book under them was replaced (BC-1062). */
    aliases: com.innovation313.roshankhata.data.AliasStore? = null,
    /** Where this shop's signatures are kept, by entry number. */
    home: File,
    businessId: Long
) : Unit = withContext(Dispatchers.IO) {
    // What is filed beside the book by its rows' numbers: whose each one is, is read before and set right after.
    val beside = BesideBook.read(db.khataDao(), home, businessId)
    BackupCodec.restoreLedger(db.khataDao(), data, keepAccess)
    // An open bill's customer and products are row numbers of the book that is gone (BC-2203).
    CounterJournal.bookReplaced(home, businessId)
    // BC-1062 (the review's C2): the ids the shop's words were confirmed for may now be other rows, and the computer keeps its
    // own list (the copy's is not read here): every word names nobody until the owner says yes to it again. Never throws.
    aliases?.unconfirmAll()
    RestoreAfterCommit.run(beside.steps())
    val profile = data.businessProfile
    if (profile != null) {
        try {
            BackupCodec.restoreProfile(settings, profile, exact = !keepAccess)
        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
            throw e
        } catch (e: Exception) {
            com.innovation313.roshankhata.data.LiveTrouble.note("restore profile", e)
        }
    }
}

/** App Lock returns after this long with no key or click (15 minutes, a shop's quiet spell). */
private const val APP_LOCK_IDLE_MS = 15 * 60_000L

/** Whether App Lock is due: [last] and [now] both on [com.innovation313.roshankhata.data.Access.monotonicNow]. */
internal fun idleTooLong(last: Long, now: Long): Boolean = now - last > APP_LOCK_IDLE_MS

/** Whether the book may be left without a question: no ticket on the counter, no typing in a form on screen or [kept] behind the lock. */
internal fun nothingUnfinished(ticketEmpty: Boolean, typed: Boolean, kept: Boolean): Boolean = ticketEmpty && !typed && !kept

/** Leaving with something unfinished: a ticket may be held first, a form's typing is only kept by staying. */
@Composable
private fun LeaveQuestion(
    draft: com.innovation313.roshankhata.data.CounterDraft, dao: KhataDao, onPosting: (Long, List<String>) -> Unit,
    onLeave: () -> Unit, onHeld: () -> Unit, onStay: () -> Unit
) {
    val words = com.innovation313.roshankhata.words.LocalWords.current
    val scope = rememberSaveScope()
    val holding = rememberSaving()
    var problem by remember { mutableStateOf<String?>(null) }
    val ticket = !draft.isEmpty
    val title = word(if (ticket) W.close_app_ask else W.form_discard_title)
    // Not closed while the bill is being held: cut short, it was held and still on the till (BC-3301).
    val stay = { if (!holding.busy) onStay() }
    AppDialog(onCloseRequest = stay, title = title, state = rememberDialogState(width = fitW(560.dp), height = fitH(300.dp))) {
        DialogFrame(title, onClose = stay, footer = {
            FluentButton(word(W.bp_leave_keep), onStay, kind = ButtonKind.STANDARD, enabled = !holding.busy)
            FluentButton(word(W.bp_leave_discard), onLeave, kind = ButtonKind.DANGER, enabled = !holding.busy)
            if (draft.lines.isNotEmpty()) FluentButton(word(W.pos_hold), {
                holding.run(scope) {
                    // The ticket as it stands now, taken once; it leaves the counter only when it is written.
                    val parked = com.innovation313.roshankhata.data.Counter.holdTicket(draft)
                    val typed: List<String> = draft.snapshot()
                    val held = withContext(kotlinx.coroutines.NonCancellable) { parkTicket(dao, draft, parked) { onPosting(parked.now, typed) } }
                    held.onSuccess { onHeld() }.onFailure { e ->
                        DeskKit.note("Hold before leaving", e)
                        problem = words.text(W.pos_hold_failed)
                    }
                }
            }, kind = ButtonKind.ACCENT, enabled = !holding.busy && !draft.posting)
        }) {
            Text(word(if (ticket) W.pos_hold_loses else W.form_discard_msg), color = LocalRoshanColors.current.ink, fontSize = 14.sp)
            problem?.let { StatusText(it, bad = true) }
        }
    }
}

/**
 * A bill was on the counter when the app last went, by a power cut or a crash ([CounterJournal]): brought back, or thrown
 * away. The cross brings it back: nothing is lost by closing a question.
 */
@Composable
private fun TicketFoundQuestion(kept: CounterJournal.Kept, draft: com.innovation313.roshankhata.data.CounterDraft, dao: KhataDao, onBack: () -> Unit, onDone: () -> Unit) {
    val scope = rememberSaveScope()
    val working = rememberSaving()
    // How many lines it has, read off a copy of its own; one that cannot be read is let go at once.
    val lines = remember(kept) { com.innovation313.roshankhata.data.CounterDraft().let { d -> if (d.restore(kept.fields)) d.lines.size else -1 } }
    if (lines < 0) { LaunchedEffect(kept) { withContext(Dispatchers.IO) { kept.file?.delete() }; onDone() }; return }
    // Its own file goes only with an answer.
    fun drop() { working.run(scope) { withContext(Dispatchers.IO) { kept.file?.delete() }; onDone() } }
    fun back() {
        working.run(scope) {
            val book = withContext(Dispatchers.IO) {
                runCatching {
                    val products = dao.productsOnce()
                    val onHand = runCatching { com.innovation313.roshankhata.data.Counter.onHand(dao) }.getOrDefault(emptyMap())
                    val names = dao.partiesWithBalanceOnce().associate { it.id to it.name }
                    val held = dao.heldSalesOnce().map { it.id }.toSet()
                    val rule = com.innovation313.roshankhata.data.Loyalty.rule(dao)
                    val put: () -> Unit = { CounterJournal.bringBack(kept, draft, products, onHand, { names[it] }, { it in held }); draft.loyalty = rule }
                    put
                }.getOrNull()
            }
            // The book could not be read just now: the question stays, the bill is still on the disk.
            // Kept as the till's own first, and only then taken from where it was set aside.
            // Not cut short: the till is no longer empty after the first line, so this question leaves the window at once.
            if (book != null) withContext(kotlinx.coroutines.NonCancellable) {
                book()
                withContext(Dispatchers.IO) { onBack(); kept.file?.delete() }
                onDone()
            }
        }
    }
    val title = word(W.ticket_found_title)
    AppDialog(onCloseRequest = ::back, title = title, state = rememberDialogState(width = fitW(560.dp), height = fitH(300.dp))) {
        DialogFrame(title, onClose = ::back, footer = {
            FluentButton(word(W.ticket_found_drop), ::drop, kind = ButtonKind.DANGER, enabled = !working.busy)
            FluentButton(word(W.ticket_found_back), ::back, kind = ButtonKind.ACCENT, enabled = !working.busy)
        }) {
            Text(plural(WP.ticket_found_text, lines, lines, Format.dateTime(kept.at)), color = LocalRoshanColors.current.ink, fontSize = 14.sp)
        }
    }
}

/** How often the bell reads live sync's conflicts again with nothing else changed (they are not Room's tables): 5 minutes. */
private const val BELL_QUIET_MS = 5 * 60_000L

private fun reasonOf(failed: BackupCodec.ImportResult.Failed, words: Words): String {
    val text = when (failed.why) {
        BackupCodec.ImportResult.Why.UNREADABLE -> words.text(W.backup_err_unreadable)
        BackupCodec.ImportResult.Why.CHANGED -> words.text(W.backup_err_changed)
        BackupCodec.ImportResult.Why.NOT_OURS -> words.text(W.backup_err_not_ours)
        BackupCodec.ImportResult.Why.TOO_NEW -> words.text(W.backup_err_too_new)
        BackupCodec.ImportResult.Why.INCOMPLETE -> words.text(W.backup_err_incomplete, failed.count)
        BackupCodec.ImportResult.Why.LOCKED -> words.text(W.backup_pw_ask_title)
        BackupCodec.ImportResult.Why.WRONG_PASSWORD -> words.text(W.backup_pw_give_up)
    }
    return if (failed.detail.isNullOrBlank()) text else "$text\n(${failed.detail})"
}

@Composable
private fun Book(
    keys: KeyActions,
    db: com.innovation313.roshankhata.data.KhataDatabase,
    dao: KhataDao,
    load: suspend () -> List<PartyWithBalance>,
    shopName: () -> String?,
    settings: FileShopSettings,
    restore: suspend (BackupCodec.ParsedBackup, Boolean) -> Unit,
    backup: suspend (File, (Int) -> Unit) -> Long,
    onLanguage: (String) -> Unit,
    theme: ThemeChoice,
    onTheme: (ThemeChoice) -> Unit,
    textSize: Int,
    onTextSize: (Int) -> Unit,
    invoiceFields: InvoiceFields,
    onInvoiceFields: (InvoiceFields) -> Unit,
    rtl: Boolean,
    words: Words,
    businesses: Businesses,
    activeBusiness: Long,
    onSwitch: (Long) -> Unit,
    /** Kept by the window above, so App Lock coming back (which leaves the book) does not drop the open ticket (M84). */
    counterDraft: com.innovation313.roshankhata.data.CounterDraft,
    /** The open entry form's typing, kept the same way (RK-228). */
    entryKeep: EntryKeep,
    dailyDir: File,
    images: com.innovation313.roshankhata.desktop.invoice.ProfileImages,
    home: File,
    outsideFolder: File?,
    outsideDir: File?,
    onBackupFolder: (File?) -> Unit,
    onTradeChanged: () -> Unit,
    appPrefs: AppPrefs
) {
    val c = LocalRoshanColors.current
    // A write that fails (disk full, an antivirus holding the file) used to end the whole app with the typed entry
    // gone and nothing said (8 Nov 2026 review, M81): now it is written to errors.log and the owner is told "not saved"
    // (DeskKit's one scope, which every page uses since 22 Dec 2026; [SaveFailedHost] says it).
    val scope = rememberSaveScope()
    // One write per click (RK-004): the entry form's, new or edited, and the party form's.
    val savingEntry = rememberSaving()
    val savingParty = rememberSaving()
    var parties by remember { mutableStateOf<List<PartyWithBalance>>(emptyList()) }
    var reload by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf<Picked?>(null) }
    var busy by remember { mutableStateOf(false) }
    // A restore brought this computer's own card and poster choices back: an open form of theirs starts again from them.
    val choicesBack by com.innovation313.roshankhata.data.DeskChoices.restored.collectAsState()
    // A restore's steps while it runs and once it is through (3 Nov 2026, the owner's mockup "Restore steps").
    var restoreRun by remember { mutableStateOf<RestoreRun?>(null) }
    var about by remember { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf<Long?>(null) }
    var entryWay by remember { mutableStateOf<Boolean?>(null) }
    var addParty by rememberSaveable { mutableStateOf(false) }
    var backedUp by remember { mutableStateOf<BackupSaid?>(null) }
    // A finished export or import: (title, what happened).
    var told by remember { mutableStateOf<Pair<String, String>?>(null) }
    var importing by remember { mutableStateOf<Pair<com.innovation313.roshankhata.data.CsvImport.Read, com.innovation313.roshankhata.data.CsvImport.Incoming>?>(null) }
    // An import that just went in (how many), with its way back; and the question before the last one is taken back:
    // how many of its people are still in the book, and whose PIN allowed it (null: the signed-in user's own right).
    var imported by remember { mutableStateOf<Int?>(null) }
    var undoing by remember { mutableStateOf<Pair<Int, String?>?>(null) }
    // The customers' file being read and compared, off the window's thread; closing its note stops it.
    var importReading by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var choosingLanguage by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<LedgerEntry?>(null) }
    var deleting by remember { mutableStateOf<LedgerEntry?>(null) }
    // A receipt waiting for the owner to pick the thermal printer (Phase 9e); a counter sale's
    // says whether it was paid in cash, for the drawer (21 Oct 2026).
    var receipt by remember { mutableStateOf<ThermalReceipt.Job?>(null) }
    var counterPrinted by remember { mutableIntStateOf(0) }
    // A receipt its printer cannot take just now: the job, the printer, and why, until the owner says print or leave it.
    var printerTrouble by remember { mutableStateOf<Triple<ThermalReceipt.Job, String, String>?>(null) }
    // Auto backup after a sale (21 Oct 2026): a minute after the last ticket, return or void,
    // today's copy is written again — here and in the outside folder. A burst of sales is one copy
    // (each new one restarts the minute); the hourly copy and the copy on closing stay as they were.
    var saleCopyTick by remember { mutableIntStateOf(0) }
    var bookCopyTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(saleCopyTick) {
        if (saleCopyTick == 0) return@LaunchedEffect
        kotlinx.coroutines.delay(60_000)
        runCatching { DailyCopies.makeToday(dao, settings, dailyDir, refresh = true) }
        outsideDir?.let { runCatching { DailyCopies.makeOutside(dao, settings, it, dailyDir) } }
    }
    // A book replaced or joined gets today's copy at once (24 Dec 2026, R3a-19): until the next hour the newest copy was the
    // one kept before it, and a file damaged meanwhile was rebuilt from the very book the owner had replaced.
    LaunchedEffect(bookCopyTick) {
        if (bookCopyTick == 0) return@LaunchedEffect
        runCatching { DailyCopies.makeToday(dao, settings, dailyDir, refresh = true) }
        outsideDir?.let { runCatching { DailyCopies.makeOutside(dao, settings, it, dailyDir) } }
    }
    var printer by remember { mutableStateOf(appPrefs.receipt()) }
    // Printed sheets in the language's own digits, offered where it has its own (21 Oct 2026).
    var nativeDigits by remember { mutableStateOf(appPrefs.nativeDigits()) }
    // The shop's logo for the receipt's top, read from this business's pictures when it is printed.
    fun receiptLogo(): java.awt.image.BufferedImage? = runCatching {
        images.file(com.innovation313.roshankhata.desktop.invoice.ProfileImages.Kind.LOGO).takeIf { it.isFile }?.let { javax.imageio.ImageIO.read(it) }
    }.getOrNull()
    var halves by remember { mutableStateOf<Pair<LedgerEntry, LedgerEntry>?>(null) }
    // An edited half of a cash sale: its other half and the two amounts, for the question (3 Nov 2026 audit, M13).
    var pairEdit by remember { mutableStateOf<PairEdit?>(null) }
    // An entry shown as its receipt (Marhala 4, part 6b: a click opened its editor), and a sale becoming an invoice.
    var viewing by remember { mutableStateOf<LedgerEntry?>(null) }
    var invoiceFrom by rememberSaveable { mutableStateOf<Pair<LedgerEntry, Pair<List<com.innovation313.roshankhata.data.EntryItem>, Map<Long, String>>>?>(null) }
    var bin by remember { mutableStateOf(false) }
    // The phone's book over WiFi (Backup → Send to computer on the phone): the QR window is open.
    var phoneSync by remember { mutableStateOf(false) }
    // Live sync with the phone (22 Oct 2026): its window is open.
    var liveSync by remember { mutableStateOf(false) }
    var liveAsk by remember { mutableStateOf(false) }
    // The device this book syncs with live (null when it does not): the header's badge and the Businesses list.
    var liveWith by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(db) {
        while (true) {
            val st = withContext(Dispatchers.IO) { runCatching { LiveSync.state(db.syncSql()) }.getOrNull() }
            val with = if (st?.on == true) st.peers.firstOrNull()?.let { p -> p.name?.takeIf { it.isNotBlank() } ?: p.device.take(6) } else null
            liveWith = with
            runCatching { businesses.setLive(activeBusiness, with) }
            // Which live book this business keeps (R29): another business offered the same book is sent here.
            if (st != null) {
                val keeps = if (st.on) withContext(Dispatchers.IO) { runCatching { LiveSync.identity(db.syncSql())?.book }.getOrNull() } else null
                runCatching { businesses.setBook(activeBusiness, keeps) }
            }
            kotlinx.coroutines.delay(3000)
        }
    }
    // The phone's rows written in by a live round: every page reads again.
    LaunchedEffect(Unit) { LiveSync.changes.drop(1).collect { reload++ } }
    // A phone that scanned the live code: its book (already read whole by LiveDesk) goes to the usual restore
    // confirmation, and stays there until the owner answers it (a lock or a sign-out in between shows it again).
    // A pairing that came while another business was open is not asked of this one (R40): it is let go, and the
    // owner told which business it came to (the phone gives up waiting on its own; scanning again starts afresh).
    var offerLeft by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        LiveDesk.offers.filterNotNull().collect { incoming ->
            val came = incoming.bookFile
            if (came != null && came != businesses.dbFile(activeBusiness).name) {
                LiveDesk.offers.compareAndSet(incoming, null)
                val there = businesses.list().firstOrNull { businesses.dbFile(it.id).name == came }
                offerLeft = there?.let { b -> FileShopSettings(businesses.settingsFile(b.id)).businessName() ?: b.name }
                    ?.takeIf { it.isNotBlank() } ?: words.text(W.app_name)
                return@collect
            }
            liveSync = false
            picked = Picked.Ready(incoming.file, incoming.data, incoming.ok, live = incoming.offer)
        }
    }
    offerLeft?.let { name ->
        TellDialog(word(W.live_title_pc), word(W.live_pair_left_business, name), { offerLeft = null }, height = 300)
    }
    // This book's own sync id: a phone offering this very book is offered only Replace (22 Oct 2026, the review:
    // "join as a new business" made a second business with the same book, and both answered the phone).
    var thisBook by remember { mutableStateOf<String?>(null) }
    var livePeers by remember { mutableStateOf<List<LiveSync.Peer>>(emptyList()) }
    LaunchedEffect(db, reload) {
        thisBook = withContext(Dispatchers.IO) { runCatching { LiveSync.identity(db.syncSql())?.book }.getOrNull() }
        livePeers = withContext(Dispatchers.IO) { runCatching { LiveSync.state(db.syncSql()).takeIf { it.on }?.peers }.getOrNull().orEmpty() }
    }
    var deletingParty by remember { mutableStateOf<PartyWithBalance?>(null) }
    // Home first, as the phone opens on its Home.
    var section by rememberSaveable { mutableStateOf(Section.HOME) }
    // The job card whose bill the counter opens with ("Make the bill", schema 47).
    var jobToBill by remember { mutableStateOf<Long?>(null) }
    var shopTools by remember { mutableStateOf(false) }
    var choosingTheme by remember { mutableStateOf(false) }
    var choosingTextSize by remember { mutableStateOf(false) }
    var lockSettings by remember { mutableStateOf(false) }
    // A book that never chose its trade is asked before anything else (see the picker below).
    var choosingTrade by remember { mutableStateOf(Trades.of(settings.tradeKey()) == null) }
    // The Khata list's tabs, side, order and the several-at-once delete (the phone's KhataActivity).
    var partyType by remember { mutableStateOf(PartyType.ALL) }
    var partySide by remember { mutableStateOf(PartySide.ALL) }
    var partySort by remember { mutableStateOf(PartySort.RECENT) }
    var selecting by remember { mutableStateOf(false) }
    var chosenIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var deletingMany by remember { mutableStateOf(false) }
    // The bell's list (LedgerAlerts, the phone's own rules) and its window.
    var alerts by remember { mutableStateOf<List<com.innovation313.roshankhata.data.LedgerAlerts.Alert>>(emptyList()) }
    // The list above has been worked out at least once for this book (Hudhud reads it instead of working it out again).
    var alertsReady by remember { mutableStateOf(false) }
    var alertsUnread by remember { mutableStateOf(false) }
    var showAlerts by remember { mutableStateOf(false) }
    // Hudhud's panel (16 Nov 2026, audit T23): the phone's assistant, typed, on the shared answers.
    var showHudhud by remember { mutableStateOf(false) }
    // Where he comes by himself (31 Dec 2026): the row an answer opened, a payment that cleared an account.
    val visits = remember { DeskVisits() }
    visits.Watch(selected, onKhata = section == Section.KHATA)
    // The newest backup this computer holds: a daily copy, or one saved by hand this session.
    var lastBackupAt by remember { mutableStateOf<Long?>(null) }
    // Back up now while it writes (a whole percent) and how many it has finished here, for the chip (3 Nov 2026).
    var backingUp by remember { mutableStateOf<Int?>(null) }
    var backupDone by remember { mutableStateOf(0) }
    // The counter's open ticket lives as long as this business's window, not the page (25 Oct 2026, the audit).
    // Home's You gave, You got and Statement: the customer is chosen in a small window first.
    var picking by remember { mutableStateOf<HomePick?>(null) }
    var pickedFor by rememberSaveable { mutableStateOf<Long?>(null) }
    // The calculator's answer on its way to a khata (Marhala 4, part 7, the phone's "Add to a khata"): whose is
    // asked first, then that customer's entry opens filled in with it ([entryAmount]); nothing is saved until he saves.
    var carry by remember { mutableStateOf<Double?>(null) }
    var entryAmount by remember { mutableStateOf<Double?>(null) }
    // The day the sentence said, from Hudhud's card (16 Nov 2026); null: now.
    var entryTime by remember { mutableStateOf<Long?>(null) }
    // The goods Hudhud heard with no price (BC-808), for the new entry's note; null: none.
    var entryNote by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(entryWay) { if (entryWay == null) { entryAmount = null; entryTime = null; entryNote = null } }
    // Home's "Add bill": Supplier bills opens with a new bill's form.
    var newBill by remember { mutableStateOf(false) }
    // The money totals as dots until the eye opens them, remembered (25 Oct 2026, the audit; the phone's BalancePrivacy).
    var totalsHidden by remember { mutableStateOf(appPrefs.balancesHidden()) }
    val setTotalsHidden = { v: Boolean -> totalsHidden = v; runCatching { appPrefs.setBalancesHidden(v) }; Unit }
    // Ctrl+F: the Khata page's search box takes the typing.
    var searchTick by remember { mutableIntStateOf(0) }
    val searchFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    var editingParty by rememberSaveable { mutableStateOf<Party?>(null) }
    // What to say after (null: nothing): a customer the bin keeps is said, not "deleted forever" (22 Oct 2026).
    var purging by remember { mutableStateOf<Pair<String, suspend () -> String?>?>(null) }
    // An account's second question (D54, 3 Dec 2026): set with [purging] for Delete forever on an account and for
    // Empty bin when it holds accounts; the purge runs only after this one is answered too ([purgeAgain]).
    var purgeSecond by remember { mutableStateOf<String?>(null) }
    var purgeAgain by remember { mutableStateOf<Pair<String, suspend () -> String?>?>(null) }
    // Whether this computer is a counter is the book's word as well as the settings file's
    // (21 Oct 2026): read each time the book opens or comes back from a copy.
    LaunchedEffect(reload) { withContext(Dispatchers.IO) { runCatching { com.innovation313.roshankhata.data.Access.applyBook(dao) } } }
    // The bin keeps things for the days its note promises, then lets them go, as on the phone.
    // Counted from the book's own newest work when the clock reads later than that (21 Oct 2026):
    // a clock that jumped years ahead emptied the whole bin at the next start.
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val newest = runCatching { dao.lastEntryActivity() }.getOrDefault(0L)
            val anchor = com.innovation313.roshankhata.data.DeviceClock.binNow(now, newest)
            val cutoff = RecycleBinRule.cutoff(anchor)
            // The newer bin kinds age out 30 days after the bin first listed them (the phone's binKindsDue).
            val since = appPrefs.prop("bin_kinds_since_b$activeBusiness")?.toLongOrNull()
            val kindsDue = since != null && anchor - since >= RecycleBinRule.RETENTION_MS
            // The phone's sweep (binSweep): the other kinds, then the entries deleted on their own, their pictures with
            // them. A deleted account and its entries are never swept (D54, 3 Dec 2026): purgeOldParties erased every
            // account 30 days after its deletion; it goes now only by Delete forever or Empty bin, asked twice.
            runCatching { EntrySignatures.purging(dao, home, activeBusiness) { Photos.purgingOrphans(dao, home, { picturesOfOtherBooks(businesses, activeBusiness) }) { dao.binSweep(cutoff, kindsDue) } } }
        }
    }
    // A transfer to another shop the power cut in half is put right before anyone counts the shelf (23 Dec 2026, RK-031).
    LaunchedEffect(Unit) {
        val back = withContext(Dispatchers.IO) { runCatching { businesses.settleTransfers(activeBusiness, dao) }.getOrDefault(0) }
        if (back > 0) reload++
    }
    // The computer's clock behind the copies it made itself (21 Oct 2026): a dead CMOS battery puts
    // a laptop back years, new work lands on the wrong days and old copies stop being cleared.
    // Said once each time the app opens, with both dates, until the clock is right.
    var clockBehind by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        clockBehind = withContext(Dispatchers.IO) {
            runCatching {
                if (DailyCopies.clockBehind(dailyDir, newestEntry = dao.lastEntryActivity())) DailyCopies.list(dailyDir).map { DailyCopies.dayOf(it) }.filter { it.isNotEmpty() }.maxOrNull() else null
            }.getOrNull()
        }
    }
    clockBehind?.let { newestDay ->
        TellDialog(word(W.clock_behind_title), words.text(W.clock_behind_body, newestDay, Format.dateOnly(System.currentTimeMillis())), { clockBehind = null }, height = 320)
    }
    var choosingBusiness by remember { mutableStateOf(false) }
    // An invoice just made from a counter sale, opened on the Invoices page.
    var invoiceToOpen by remember { mutableStateOf<Long?>(null) }
    // Who is at this computer (More → Who is at the counter): sign in, change, or sign out.
    var signingIn by remember { mutableStateOf(false) }
    if (signingIn) SignInDialog(dao) { signingIn = false }
    var statementFor by remember { mutableStateOf<PartyWithBalance?>(null) }
    // A payment reminder being read over (Marhala 4): the party and the day they promised, if any; and this
    // computer's count of reminders opened, per business (the ladder's steps).
    var reminding by remember { mutableStateOf<Pair<PartyWithBalance, com.innovation313.roshankhata.data.ReminderText.Facts>?>(null) }
    val reminders = remember(activeBusiness) { ReminderStore.forBusiness(home, activeBusiness) }
    // The open account's other tools (the phone's customer menu): its promised day being chosen (the party and
    // the day it has), its QR card, and several of its entries chosen to delete — cleared when another opens.
    var promising by remember { mutableStateOf<Pair<PartyWithBalance, Long?>?>(null) }
    var qrFor by remember { mutableStateOf<PartyWithBalance?>(null) }
    var linkFor by remember { mutableStateOf<PartyWithBalance?>(null) }
    var pickingEntries by remember(selected) { mutableStateOf(false) }
    var pickedEntries by remember(selected) { mutableStateOf(emptySet<Long>()) }
    var deletingEntries by remember { mutableStateOf<List<Long>?>(null) }
    // F2 you gave, F3 you got (on the open customer), Ctrl+N new customer, Ctrl+P statement,
    // F1 the Khata page. Each does only what its button does.
    // On the Khata page the open customer; anywhere else what Home's own "F2" tile does, asking whose (22 Dec 2026: on
    // Home F2 opened the form of whoever was looked at last).
    fun entryKey(gave: Boolean) {
        if (keyOpensForm(section, selected != null && parties.any { it.id == selected })) entryWay = gave
        else { pickedFor = selected; picking = if (gave) HomePick.GAVE else HomePick.GOT }
    }
    keys.gave = { entryKey(true) }
    keys.got = { entryKey(false) }
    keys.newParty = { addParty = true }
    // A whole account on paper: the reports' right or a manager's PIN, as on the phone (AccessUi's ReportActivity), and a row in
    // Who did what, as for all statements at once (R6a-19, BC-3306: a cashier printed and saved any customer's, unseen).
    fun askStatement(p: PartyWithBalance) = Gates.need(com.innovation313.roshankhata.data.Access.Permission.REPORTS) { statementFor = p }
    // Off the Khata page nobody is open: asked whose, as Home's own button does (R6a-26, F2's rule).
    keys.statement = {
        val open = parties.firstOrNull { it.id == selected }?.takeIf { section == Section.KHATA }
        if (open != null) askStatement(open) else if (section != Section.KHATA) { pickedFor = selected; picking = HomePick.STATEMENT }
    }
    keys.khata = { section = Section.KHATA }
    // Ctrl+K (22 Dec 2026): one box to every page, task, customer and product.
    var showPalette by remember { mutableStateOf(false) }
    var productAsked by remember { mutableStateOf<String?>(null) }
    keys.palette = { showPalette = true }
    /** A list of customers and what they owe, read and compared; its preview asks before anything is written. The caller has asked for the PIN. */
    fun readCustomers(file: File) {
        val known = parties
        importReading?.cancel()
        importReading = scope.launch {
            val job = coroutineContext[kotlinx.coroutines.Job]
            // Read and compared off the window's thread. A file that cannot be read, one that is no list and
            // one with no names in it are three answers (22 Dec 2026: all three said "no customers").
            val got = withContext(Dispatchers.IO) {
                runCatching {
                    val read = com.innovation313.roshankhata.data.CsvImport.read(file.readBytes())
                    // Already in the book, in its bin, or twice in the file: brought in once, never doubled
                    // (one rule with the phone's import since 17 Nov 2026, CsvImport.incoming). Those an undone import
                    // left in the bin do not hold their own file back.
                    read to com.innovation313.roshankhata.data.CsvImport.incoming(read.rows, known, dao.partiesHoldingImport())
                }
            }
            // Closed while it was read: nothing more is said.
            currentCoroutineContext().ensureActive()
            if (importReading === job) importReading = null
            got.onSuccess { (read, inc) ->
                val refused = importRefusal(read.why, read.figureColumns, words)
                when {
                    refused != null -> told = words.text(W.import_csv) to refused
                    read.rows.isEmpty() -> told = words.text(W.import_csv) to words.text(W.import_csv_empty)
                    else -> importing = read to inc
                }
            }.onFailure { told = words.text(W.import_csv) to failText(words, it) }
        }
    }
    /** The last import's people back to the Recycle Bin: the PIN, then the count is read, then the question ([undoing]). */
    fun askUndoImport() = Gates.needBy(com.innovation313.roshankhata.data.Access.Permission.EDIT_BOOK) { by ->
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { dao.lastImportCount() } }
                .onSuccess { people ->
                    if (people > 0) undoing = people to by
                    // Taken back or binned meanwhile, on this page or another device: nothing is left to undo.
                    else told = words.text(W.import_undo) to importUndoneText(words, 0, 0)
                }
                .onFailure { told = words.text(W.import_undo) to failText(words, it) }
        }
    }
    /** A backup file opened: its password asked where it has one, then the restore's own question ([picked]). The caller has asked for the PIN. */
    fun openBackup(file: File) {
        scope.launch {
            // A locked backup asks its password (17 Nov 2026, readBackup); a plain one reads as before.
            val (result, data) = readBackup(file)
            picked = when {
                result is BackupCodec.ImportResult.Ok && data != null -> Picked.Ready(file, data, result)
                result is BackupCodec.ImportResult.Failed -> Picked.Refused(reasonOf(result, words))
                else -> Picked.Refused(words.text(W.backup_err_unreadable))
            }
        }
    }
    // A file dropped on the window goes where its button would have taken it (22 Dec 2026).
    var productFile by remember { mutableStateOf<File?>(null) }
    fun dropped(files: List<File>) {
        if (files.size != 1) { told = words.text(W.drop_title) to words.text(W.drop_one); return }
        val file = files.first()
        scope.launch {
            when (withContext(Dispatchers.IO) { FileDrop.kindOf(file) }) {
                FileDrop.Kind.BACKUP -> Gates.need(com.innovation313.roshankhata.data.Access.Permission.BACKUP) { openBackup(file) }
                FileDrop.Kind.LIST -> if (section == Section.PRODUCTS) productFile = file
                    else Gates.need(com.innovation313.roshankhata.data.Access.Permission.EDIT_BOOK) { readCustomers(file) }
                FileDrop.Kind.UNKNOWN -> told = words.text(W.drop_title) to words.text(W.drop_unknown)
            }
        }
    }
    LaunchedEffect(section) { if (section != Section.COUNTER) keys.page = null }
    // Each open page's head, for the window's one top row (Marhala 2, the owner's mockup of 25 Oct 2026).
    val pageHeads = remember { androidx.compose.runtime.mutableStateMapOf<Section, PageHead>() }
    // Ctrl+F: the open page's own search box where it has one, else the Khata page's.
    keys.search = {
        val own = pageHeads[section]?.find?.takeIf { section != Section.KHATA }
        if (own == null || runCatching { own.requestFocus() }.isFailure) { section = Section.KHATA; searchTick++ }
    }
    statementFor?.let { party ->
        val partyEntries by remember(party.id, reload) { dao.observeEntries(party.id) }.collectAsState(emptyList())
        StatementRangeDialog(party.name, partyEntries, onCancel = { statementFor = null }) { from, till ->
            statementFor = null
            scope.launch {
                withContext(Dispatchers.IO) { runCatching { dao.log(com.innovation313.roshankhata.data.AuditAction.EXPORT, com.innovation313.roshankhata.data.Access.userName, "parties", party.id, detail = words.text(W.statement_pdf)) } }
                val all = withContext(Dispatchers.IO) { dao.latestEntriesWithItems(party.id, Int.MAX_VALUE) }
                // A period: its own entries, the balance carried in before it, and the whole
                // account as the closing figure (the phone's ReportActivity rule).
                val sign = { e: com.innovation313.roshankhata.data.EntryWithItems -> if (e.entry.isGiven) e.entry.amount else -e.entry.amount }
                val rows = if (from == null) all else all.filter { it.entry.timestamp in from..till!! }
                val opening = if (from == null) 0.0 else all.filter { it.entry.timestamp < from }.sumOf(sign)
                StatementPrint.show(
                    StatementPrint(words, rtl, shopName() ?: words.text(W.app_name), party.name, party.phone, rows,
                        opening = opening, periodFrom = from, accountBalance = if (from == null) null else all.sumOf(sign),
                        isCustomer = party.isCustomer,
                        shopLogo = withContext(Dispatchers.IO) { images.file(com.innovation313.roshankhata.desktop.invoice.ProfileImages.Kind.LOGO).takeIf { it.isFile }?.let { runCatching { javax.imageio.ImageIO.read(it) }.getOrNull() } },
                        // The shop's QR, signature and seal, as on the phone's statement (RK-268).
                        marks = withContext(Dispatchers.IO) { StatementMarks.of(com.innovation313.roshankhata.desktop.invoice.Context(words, settings, images, rtl)) },
                        reach = StatementReach.of(settings), payBy = withContext(Dispatchers.IO) { runCatching { dao.getParty(party.id)?.harvestPromise }.getOrNull() }),
                    words.text(W.pdf_stmt_title, party.name)
                )
            }
        }
    }
    var shop by remember { mutableStateOf(shopName()) }
    // Another book under the page: who was open is a row number of the one that is gone, and may be somebody else here (R6a-22).
    fun bookIsNew() { shop = shopName(); selected = null; pickedFor = null; ZakatMemory.forget(activeBusiness); editing = null; viewing = null; reload++; bookCopyTick++ }
    if (choosingBusiness) BusinessesDialog(
        businesses, activeBusiness, onSwitch = { choosingBusiness = false; onSwitch(it) }, onClose = { choosingBusiness = false },
        // The open business is renamed through the app's own settings, and its header follows at once (R27).
        settingsOf = { id -> if (id == activeBusiness) settings else FileShopSettings(businesses.settingsFile(id)) },
        onRenamed = { id -> if (id == activeBusiness) shop = shopName() }
    )
    // The header's backup action, reached from the bell's row too (set where the action is built).
    var backupHook by remember { mutableStateOf({}) }
    fun backupNowLater() = backupHook()

    // Until it is read, and where it could not be, Home said net 0 and Khata "no customers yet" (R6a-23, BC-256).
    var partiesRead by remember { mutableStateOf<LoadState<Unit>>(LoadState.Reading) }
    LaunchedEffect(reload) {
        when (val got = loadOrFail("Parties") { withContext(Dispatchers.IO) { load() } }) {
            is LoadState.Ready -> { parties = got.value; partiesRead = LoadState.Ready(Unit) }
            // A later read that fails leaves the list last read in sight.
            else -> if (partiesRead !is LoadState.Ready) partiesRead = LoadState.Failed
        }
    }
    // A computer left on overnight: the bell and Home's chips (cheques due, expiring) are worked out again when the day
    // changes, not only when a page is opened (8 Nov 2026 review, L137).
    var dayTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        var seen = java.time.LocalDate.now()
        while (true) {
            kotlinx.coroutines.delay(60_000)
            val today = java.time.LocalDate.now()
            if (today != seen) { seen = today; dayTick++ }
        }
    }
    // The bell is worked out once per change of the book, not on every page the owner opens (17 Nov 2026, audit L027:
    // a dozen reads of the whole book ran on each click of the rail). [bookTick] moves when a table the bell reads is
    // written (KhataDao.observeBellSources, settled for 800 ms so a sale's many rows are one change); live sync's
    // conflicts live outside Room's tables, so a quiet [slowTick] reads them again every five minutes. Home, the bell,
    // the tray's daily notice and Hudhud all read this one list.
    var bookTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(dao) {
        dao.observeBellSources().drop(1).collectLatest { kotlinx.coroutines.delay(800); bookTick++ }
    }
    // The customers' khata pages kept up to date while the window is open (17 Nov 2026, audit L022; the phone's
    // CustomerLinkSync.soon): a quiet round every ten minutes, which sends only pages that changed and nothing at all on a
    // computer that never sent a link. Notes outside the book (customer_link.properties).
    LaunchedEffect(activeBusiness) {
        val place = KhataLinkDesk.place(home)
        val bookScope = businesses.dbFile(activeBusiness).absolutePath
        while (true) {
            kotlinx.coroutines.delay(KhataLinkDesk.GAP_MS)
            if (KhataLinkDesk.used(place)) withContext(Dispatchers.IO) {
                KhataLinkDesk.flush(dao, db, place, bookScope, KhataLinkDesk.look(settings, appPrefs.language()))
            }
        }
    }
    var slowTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) { kotlinx.coroutines.delay(BELL_QUIET_MS); slowTick++ }
    }
    LaunchedEffect(dao, reload, dayTick, bookTick, slowTick) {
        val now = withContext(Dispatchers.IO) {
            runCatching {
                val conflicts = runCatching { LiveSync.moneyConflicts(db.syncSql()) }
                val syncOff = runCatching { LiveSync.offReason(db.syncSql()) == LiveSync.OFF_RESTORED }
                com.innovation313.roshankhata.data.LedgerAlerts.compute(words, dao, { Format.moneyLtr(it) }, conflicts.getOrDefault(0), syncOff.getOrDefault(false),
                    syncUnread = conflicts.isFailure || syncOff.isFailure)
            }
        }
        // Not worked out is not "nothing needs a look" (R6a-25, BC-1850 on the phone): the last list stays, and the bell says so.
        now.onSuccess { alerts = it; alertsReady = true; alertsUnread = false }.onFailure { DeskKit.note("Alerts", it); alertsUnread = true }
    }
    // "Aaj ka kaam" (24 Dec 2026, Routine): the day's work, read again with the bell, when somebody else signs in, and on coming
    // back to Home (a reminder opened on Follow-up writes no row of the book).
    var routine by remember(dao) { mutableStateOf(com.innovation313.roshankhata.data.Routine.Day(emptyList())) }
    val routineViewer = com.innovation313.roshankhata.data.Routine.Viewer.now(readOnly = false)
    LaunchedEffect(dao, reload, dayTick, bookTick, slowTick, routineViewer, section == Section.HOME, showAlerts) {
        val read = withContext(Dispatchers.IO) {
            runCatching {
                com.innovation313.roshankhata.data.Routine.read(
                    dao, routineViewer, ReminderStore.forBusiness(home, activeBusiness).openedToday(), radar = RadarDesk.on,
                    closingHour = DesktopAutomationSettings(appPrefs, activeBusiness).hour(com.innovation313.roshankhata.data.Automations.Kind.DAY_END),
                    onFailed = { kind, e -> DeskKit.note("Routine " + kind.key, e) }
                )
            }
        }
        read.onSuccess { routine = it }.onFailure { DeskKit.note("Routine", it) }
    }
    // The last real backup (25 Oct 2026, the audit): a "Back up now" file, or a copy in the outside folder
    // (a USB stick, Google Drive for Desktop). The daily copies on this computer's own disk are written on
    // opening, every hour and after sales, so counting them meant the week-old reminder could never come.
    LaunchedEffect(reload, outsideDir) {
        val newest = withContext(Dispatchers.IO) {
            listOfNotNull(
                appPrefs.lastSavedBackup(activeBusiness),
                outsideDir?.let { DailyCopies.list(it) }?.maxOfOrNull { it.lastModified() }
            ).maxOrNull()
        }
        if (newest != null && newest > (lastBackupAt ?: 0L)) lastBackupAt = newest
    }
    // A newer Windows build on the release page, asked once a day (UpdateCheck); null until known.
    var newerVersion by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(dayTick) { newerVersion = withContext(Dispatchers.IO) { runCatching { UpdateCheck.newer(appPrefs) }.getOrNull() } }
    // The day's reminder from the tray (Reminders), once the bell's list and the backup's age are known.
    // The automations (31 Oct 2026, Automations): every five minutes, whatever is due by this computer's hours is
    // said from the tray; a click brings the window forward on its page (the low-stock draft started, last month's
    // report). Only while the book is open and unlocked (Book is drawn only then); the open business's book.
    val autoSettings = remember(activeBusiness) { DesktopAutomationSettings(appPrefs, activeBusiness) }
    var showAutomations by remember { mutableStateOf(false) }
    var showRadar by remember { mutableStateOf(false) }
    var orderLowAsked by remember { mutableStateOf(false) }
    var closeDayAsked by remember { mutableStateOf(false) }
    // A step of the day's work opens its prepared place, as its notice does; one already done its page alone.
    val onStep: (com.innovation313.roshankhata.data.Routine.Step) -> Unit = { step ->
        if (step.state == com.innovation313.roshankhata.data.Routine.State.FAILED) slowTick++
        else {
            val fresh = step.state != com.innovation313.roshankhata.data.Routine.State.DONE
            if (fresh && step.kind == com.innovation313.roshankhata.data.Automations.Kind.REORDER) orderLowAsked = true
            if (fresh && step.kind == com.innovation313.roshankhata.data.Automations.Kind.DAY_END) closeDayAsked = true
            showAlerts = false
            section = routineSection(step.kind)
        }
    }
    var reportWindowAsked by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    // What a Hudhud card asked its page to open on (17 Nov 2026): the sales report's days, the day report's day, a product's
    // buyers. Taken by that page once; let go of if another page is opened first, so a later visit opens as usual.
    var hudhudStart by remember { mutableStateOf<DeskStart?>(null) }
    // A Hudhud card's start is for its own page only: another page opened first lets it go.
    LaunchedEffect(section) { hudhudStart?.let { if (HudhudDeskEnv.sectionFor(it) != section) hudhudStart = null } }
    LaunchedEffect(activeBusiness) {
        kotlinx.coroutines.delay(8000)
        while (true) {
            // No tray, no notice: asking marks it as said, and nobody could have seen it.
            val saidBefore = com.innovation313.roshankhata.data.Automations.Kind.values().associateWith { autoSettings.lastSaid(it) }
            val notices = if (!java.awt.SystemTray.isSupported()) emptyList() else withContext(Dispatchers.IO) {
                runCatching {
                    com.innovation313.roshankhata.data.Automations.noticesDue(
                        dao, autoSettings, words, money = { Format.moneyLtr(it) },
                        date = { com.innovation313.roshankhata.data.DateWords.format("d MMM", it) },
                        monthName = { com.innovation313.roshankhata.data.DateWords.format("MMMM yyyy", it) },
                        remindedToday = reminders.openedToday(),
                        radar = RadarDesk.on,
                        onFailed = { kind, e -> DeskKit.note("Automation " + kind.key, e) }
                    )
                }.onFailure { DeskKit.note("Automations", it) }.getOrDefault(emptyList())
            }
            notices.forEach { n ->
                runCatching {
                    // The counter's screen is seen by whoever stands there: the day's and the month's money only to who may open the reports.
                    val shown = Reminders.show(words.text(W.app_name), n.title, noticeBody(n, com.innovation313.roshankhata.data.Access.can(com.innovation313.roshankhata.data.Access.Permission.REPORTS), words)) {
                        bringForward()
                        // The morning's one notice opens the day's list.
                        if (n.parts.isNotEmpty()) showAlerts = true else when (n.kind) {
                            com.innovation313.roshankhata.data.Automations.Kind.COLLECT -> section = Section.FOLLOWUP
                            com.innovation313.roshankhata.data.Automations.Kind.CHEQUES -> section = Section.CHEQUES
                            com.innovation313.roshankhata.data.Automations.Kind.DAY_END -> { closeDayAsked = true; section = Section.CASHBOOK }
                            com.innovation313.roshankhata.data.Automations.Kind.REORDER -> { orderLowAsked = true; section = Section.ORDERS }
                            com.innovation313.roshankhata.data.Automations.Kind.MONTH -> {
                                reportWindowAsked = com.innovation313.roshankhata.data.Automations.lastMonth(n.extra?.let { it + 40L * 24 * 60 * 60 * 1000 } ?: System.currentTimeMillis())
                                section = Section.REPORT
                            }
                            com.innovation313.roshankhata.data.Automations.Kind.EXPIRY -> section = Section.EXPIRY
                        }
                    }
                    // Nobody saw it (no tray icon could be made): it is still to be said (BC-3214).
                    if (!shown) n.parts.ifEmpty { listOf(n.kind) }.forEach { k -> autoSettings.setSaid(k, saidBefore[k] ?: 0L) }
                }
                kotlinx.coroutines.delay(6000)
            }
            kotlinx.coroutines.delay(5 * 60_000L)
        }
    }
    if (showAutomations) AutomationsDialog(autoSettings) { showAutomations = false }
    if (showRadar) RadarSettingsDialog { showRadar = false }
    if (showPalette) {
        val shownPages = LocalTrade.current.let { t -> Section.entries.filter { t.shows(it) } }
        // The pages answer to their English and Roman Urdu names too; read off the window's thread, once.
        val others by androidx.compose.runtime.produceState<List<Words>>(emptyList()) {
            value = withContext(Dispatchers.IO) { runCatching { listOf("en", "ur-Latn").map { com.innovation313.roshankhata.words.desktopWords(Locale.forLanguageTag(it)) } }.getOrDefault(emptyList()) }
        }
        val goods by androidx.compose.runtime.produceState<List<com.innovation313.roshankhata.data.Product>>(emptyList()) {
            value = withContext(Dispatchers.IO) { runCatching { dao.productsOnce() }.getOrDefault(emptyList()) }
        }
        val pageWord = word(W.palette_page)
        val taskWord = word(W.palette_task)
        val customerWord = word(W.customer)
        val supplierWord = word(W.po_supplier)
        val productWord = word(W.tile_products)
        val rows = remember(others, goods, parties, shownPages) {
            fun task(w: String, shortcut: String?, icon: String?, go: () -> Unit) =
                CommandPalette.Row(CommandPalette.Kind.TASK, words.text(w), taskWord, shortcut, also = others.map { it.text(w) }, icon = icon, go = go)
            buildList {
                add(task(W.i_gave, "F2", "ic_arrow_gave") { entryKey(true) })
                add(task(W.i_got, "F3", "ic_arrow_got") { entryKey(false) })
                add(task(W.add_party, "Ctrl+N", "ic_add_plain") { addParty = true })
                add(task(W.statement_pdf, "Ctrl+P", "ic_print") { pickedFor = selected; picking = HomePick.STATEMENT })
                add(task(W.backup_now, null, "ic_tile_backup") { backupNowLater() })
                add(task(W.hudhud_name, null, null) { showHudhud = true })
                add(task(W.recycle_bin, null, "ic_delete") { Gates.edit { bin = true } })
                shownPages.forEach { s ->
                    add(CommandPalette.Row(CommandPalette.Kind.PAGE, words.text(s.word), pageWord, if (s == Section.KHATA) "F1" else null, also = others.map { it.text(s.word) }, icon = s.icon) { section = s })
                }
                parties.forEach { p ->
                    add(CommandPalette.Row(CommandPalette.Kind.PARTY, Format.name(p.name), if (p.isCustomer) customerWord else supplierWord, phone = p.phone, icon = "ic_people") { selected = p.id; section = Section.KHATA })
                }
                goods.forEach { g ->
                    add(CommandPalette.Row(CommandPalette.Kind.PRODUCT, g.name, listOfNotNull(productWord, g.company).dotted(), also = listOfNotNull(g.barcode, g.company), icon = "ic_tile_products") { productAsked = g.name; section = Section.PRODUCTS })
                }
            }
        }
        CommandPaletteDialog(rows) { showPalette = false }
    }
    // Once a day per shop (Reminders keeps the day), also in a window left open overnight; not before the bell is worked out.
    val maySeeReports = com.innovation313.roshankhata.data.Access.can(com.innovation313.roshankhata.data.Access.Permission.REPORTS)
    LaunchedEffect(alerts, lastBackupAt, dayTick, alertsReady, maySeeReports) {
        if (!alertsReady) return@LaunchedEffect
        kotlinx.coroutines.delay(4000)
        // Without the rows an automation that is on already says in more detail — the cheques and the expiry (the
        // phone's sweep does the same; Windows said the expiry twice until 14 Nov 2026).
        runCatching {
            Reminders.daily(appPrefs, words, com.innovation313.roshankhata.data.Automations.leftToAutomations(bellFor(alerts, maySeeReports), autoSettings), lastBackupAt, activeBusiness) {
                bringForward()
                showAlerts = true
            }
        }
    }
    // The second place for the daily copies, looked at once a minute: a stick pulled out or a Drive folder gone
    // stops those copies, and the bell says so (25 Oct 2026, the audit: a failed copy left the bell silent).
    var outsideMissing by remember { mutableStateOf(false) }
    // Since when this computer's own daily copy cannot be made, and why (22 Dec 2026: days could pass with no copy and no word).
    var copyFailed by remember { mutableStateOf<Pair<Long, String>?>(null) }
    LaunchedEffect(outsideFolder) {
        while (true) {
            outsideMissing = outsideFolder?.let { f -> withContext(Dispatchers.IO) { !f.isDirectory } } ?: false
            copyFailed = withContext(Dispatchers.IO) { runCatching { DailyCopies.copyFailedSince(dailyDir) }.getOrNull() }
            kotlinx.coroutines.delay(60_000)
        }
    }
    // The Live sync window, from More or a bell row: the backup right, and the owner's own PIN when one is set,
    // since joining a device hands it the whole book (22 Oct 2026).
    fun openLiveSync() = Gates.need(com.innovation313.roshankhata.data.Access.Permission.BACKUP) {
        scope.launch {
            val pin = withContext(Dispatchers.IO) { runCatching { com.innovation313.roshankhata.data.Access.ownerPin(dao) }.getOrNull() }
            if (pin == null) liveSync = true else liveAsk = true
        }
    }
    var reporting by remember { mutableStateOf(false) }
    // The bell's rows beyond the ledger's own: the backup's age and a newer version (the phone's HomeAlerts adds the same).
    val backupOld = lastBackupAt == null || System.currentTimeMillis() - lastBackupAt!! > Reminders.BACKUP_WEEK_MS
    val extraAlerts = listOfNotNull(
        if (alertsUnread) ExtraAlert(Section.DAILY, words.text(W.read_failed), words.text(W.try_again)) { slowTick++ } else null,
        if (backupOld) ExtraAlert(Section.DAILY, words.text(W.notif_backup_title),
            lastBackupAt?.let { words.text(W.na_backup, ((System.currentTimeMillis() - it) / (24L * 60 * 60 * 1000)).toInt()) } ?: words.text(W.summary_backup_never)) { backupNowLater() } else null,
        newerVersion?.let { v -> ExtraAlert(Section.HELP, words.text(W.update_available, v), words.text(W.update_open)) { UpdateCheck.openPage() } },
        if (outsideMissing) ExtraAlert(Section.DAILY, words.text(W.auto_folder_title), words.text(W.auto_folder_missing)) { showAlerts = false; section = Section.DAILY } else null,
        copyFailed?.let { (since, why) -> ExtraAlert(Section.DAILY, words.text(W.copy_failed_title, Format.dateOnly(since)), words.text(why)) { showAlerts = false; section = Section.DAILY } }
    ) + alerts.filter { it.kind == com.innovation313.roshankhata.data.LedgerAlerts.Kind.SYNC }.map { a ->
        // Live sync's rows (conflicts, sync off) open the Live sync window, where they are dealt with
        // (25 Oct 2026, the audit: they opened Daily copies, which knows nothing of them).
        ExtraAlert(Section.DAILY, a.title, listOfNotNull(a.sub.takeIf { it.isNotEmpty() }, a.tag).dotted()) { showAlerts = false; openLiveSync() }
    }
    // The ledger's own rows, each opening its page; live sync's went to extraAlerts above.
    val bookAlerts = bellFor(alerts, maySeeReports).filter { it.kind != com.innovation313.roshankhata.data.LedgerAlerts.Kind.SYNC }
    // Customers paying later than their habit: one row on Home and in the bell alike (3 Nov 2026 audit, L50).
    val late by remember(reload) { lateCount(dao) }.collectAsState(0)

    Column(Modifier.fillMaxSize().background(Look.base)) {
        // What needs the owner today, as the phone's Home: cheques due, stock expiring
        // inside the warning window, and customers paying later than their habit.
        val now = remember(dayTick) { System.currentTimeMillis() }
        val dueCheques by remember(now) { dao.observeDueChequeCount(now) }.collectAsState(0)
        // Batches that still hold something, by the one rule (Marhala 3): a sold-out or written-off lot no longer counts.
        // Null: not read; no chip then, never "0 expiring" (BC-3151).
        val expiringRead by remember(now) { com.innovation313.roshankhata.data.Fefo.observeExpiringCount(dao, com.innovation313.roshankhata.data.ExpiryWindow.cutoff(now)) }.collectAsState(0)
        val expiring = expiringRead ?: 0
        // The whole book out is gated wherever it is asked for — the header, Home's quick action,
        // the bell's row (21 Oct 2026: only the header's button asked a cashier for the PIN) — and
        // the audit log says who took it. Owner-only BACKUP, as the phone's BackupActivity (R33,
        // 23 Oct 2026): the file carries the owner's and staff PIN hashes, and EXPORT let a manager
        // (or a cashier with a manager's PIN) carry them off. The CSV exports stay on EXPORT.
        fun backupNow() {
          // One at a time, whichever place asked (the header, the bell's row, Home): a second started while one was
          // written ended the first one's ring and showed its check while the second still wrote (3 Nov 2026).
          if (backingUp != null) return
          Gates.need(com.innovation313.roshankhata.data.Access.Permission.BACKUP) backup@{
            if (backingUp != null || BackupPasswordPrompt.creating.value != null) return@backup
            // D14 (25 Nov 2026): a file that leaves the computer is locked by default — the first one asks for the
            // password and a hint (nothing is written before it is set); later ones use it without asking.
            scope.launch first@{
            when (BackupPasswordPrompt.first(com.innovation313.roshankhata.data.BackupProtection.Way.BACK_UP_NOW, dao)) {
                BackupPasswordPrompt.First.READY -> Unit
                BackupPasswordPrompt.First.CANCELLED -> { backedUp = BackupSaid(false, words.text(W.backup_prot_first_cancelled)); return@first }
                BackupPasswordPrompt.First.NO_LOCK -> { backedUp = BackupSaid(false, words.text(W.backup_pw_no_lock)); return@first }
                BackupPasswordPrompt.First.FAILED -> { backedUp = BackupSaid(false, words.text(W.save_failed_not_saved)); return@first }
            }
            val plan = withContext(Dispatchers.IO) { DeskBackupPassword.plan(com.innovation313.roshankhata.data.BackupProtection.Way.BACK_UP_NOW) }
            if (plan is com.innovation313.roshankhata.data.BackupProtection.Plan.Unavailable) { backedUp = BackupSaid(false, words.text(W.backup_pw_unavailable)); return@first }
            val locked = plan is com.innovation313.roshankhata.data.BackupProtection.Plan.Seal
            val dialog = FileDialog(null as Frame?, words.text(W.save_backup), FileDialog.SAVE)
            // The phone's file name and .txt (WhatsApp sends .txt; the content is JSON).
            // Documents, not the program's own folder: an update or uninstall must not take the backup with it.
            startIn(dialog, "Documents")
            dialog.file = "RoshanKhata_Backup_" +
                java.text.SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.ENGLISH).format(java.util.Date()) +
                (if (locked) "_locked" else "") + ".txt"
            dialog.isVisible = true
            val name = dialog.file ?: return@first
            val file = File(dialog.directory, name)
            // The header's chip shows how far the book is written, then its check (3 Nov 2026); set before the work
            // starts, so a click meanwhile finds one running.
            backingUp = 0
            scope.launch {
                val written = runCatching { backup(file) { pct -> backingUp = pct } }
                backingUp = null
                if (written.isSuccess) backupDone++
                backedUp = written
                    .map { size ->
                        lastBackupAt = System.currentTimeMillis()
                        // Kept, so the header and the week-old reminder still know after a restart.
                        runCatching { appPrefs.setLastSavedBackup(activeBusiness, lastBackupAt!!) }
                        withContext(Dispatchers.IO) { runCatching { dao.log(com.innovation313.roshankhata.data.AuditAction.EXPORT, com.innovation313.roshankhata.data.Access.userName, detail = file.name) } }
                        // Says plainly whether the file is locked or open (D14).
                        BackupSaid(true, words.text(W.backup_saved_at, file.absolutePath, (size / 1024).toInt()) + "\n\n" +
                            words.text(if (locked) W.backup_prot_done_locked else W.backup_prot_done_open))
                    }
                    .getOrElse { e -> BackupSaid(false, words.text(if (e is com.innovation313.roshankhata.data.BackupPassword.Unavailable) W.backup_pw_unavailable else W.backup_failed)) }
            }
            }
          }
        }
        backupHook = { backupNow() }
        fun restoreFromFile() {
            val dialog = FileDialog(null as Frame?, words.text(W.restore_from_file), FileDialog.LOAD)
            // Downloads: where a backup sent from the phone (WhatsApp, a browser) lands.
            startIn(dialog, "Downloads")
            dialog.isVisible = true
            val name = dialog.file ?: return
            val file = File(dialog.directory, name)
            openBackup(file)
        }
        // The shop on top of the rail: its logo, its name, Profile · Switch shop.
        val shopCard: @Composable () -> Unit = {
            // Read off the drawing thread, and again when the owner changes it (the file keeps its name).
            val logoFile = images.file(com.innovation313.roshankhata.desktop.invoice.ProfileImages.Kind.LOGO)
            val logo by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, logoFile, shop, section, reload) {
                value = withContext(Dispatchers.IO) { Photos.bitmap(logoFile.absolutePath, 96) }
            }
            ShopCard(
                shop ?: word(W.app_name),
                logo,
                liveWith,
                onProfile = { section = Section.SHOP },
                onSwitch = { Gates.need(com.innovation313.roshankhata.data.Access.Permission.SETTINGS) { choosingBusiness = true } }
            )
        }
        // The top row: the open page's title and buttons, then backup, phone, bell, More, Add Party.
        val header: @Composable () -> Unit = { AppHeader(
            head = pageHeads[section],
            backupAt = lastBackupAt,
            backupOld = backupOld,
            backupProgress = backingUp,
            backupDone = backupDone,
            onBackup = { if (backingUp == null) backupNow() },
            onPhone = { Gates.need(com.innovation313.roshankhata.data.Access.Permission.BACKUP) {
                // D14: the copy given to a phone is locked too, so the first time asks for the password (and a hint) here,
                // before the window that makes the book for the phone opens.
                scope.launch {
                    when (BackupPasswordPrompt.first(com.innovation313.roshankhata.data.BackupProtection.Way.FOR_PHONE, dao)) {
                        BackupPasswordPrompt.First.READY -> phoneSync = true
                        BackupPasswordPrompt.First.CANCELLED -> backedUp = BackupSaid(false, words.text(W.backup_prot_first_cancelled))
                        BackupPasswordPrompt.First.NO_LOCK -> backedUp = BackupSaid(false, words.text(W.backup_pw_no_lock))
                        BackupPasswordPrompt.First.FAILED -> backedUp = BackupSaid(false, words.text(W.save_failed_not_saved))
                    }
                }
            } },
            // The late payers' row counts as Home counts it (3 Nov 2026 audit, L50: Home said 4 while the bell said 3).
            // The day's steps that wait count too, and what they say is not counted twice (24 Dec 2026).
            alerts = com.innovation313.roshankhata.data.RoutineWords.attention(routine) +
                bookAlerts.count { com.innovation313.roshankhata.data.RoutineWords.also(routine, it.kind) } + extraAlerts.size +
                (if (late > 0 && !com.innovation313.roshankhata.data.Routine.saysLate(routine)) 1 else 0),
            onAlerts = { showAlerts = true },
            onHudhud = { showHudhud = true },
            // What the rail does not hold, in the phone's groups (25 Oct 2026, the audit: the menu repeated the
            // rail's Daily copies, Help and Business Profile, and filed the shop's own settings under Display).
            menu = listOf(
                MenuLine(word(W.palette_title) + "  (Ctrl+K)") { showPalette = true },
                MenuLine(word(W.settings_group_data), null),
                MenuLine(word(W.restore_from_file)) { Gates.need(com.innovation313.roshankhata.data.Access.Permission.BACKUP) { restoreFromFile() } },
                // Joining a device hands it the whole book: the owner's own PIN, whoever is signed in (22 Oct 2026).
                MenuLine(word(W.live_title_pc)) { openLiveSync() },
                MenuLine(word(W.recycle_bin)) { Gates.edit { bin = true } },
                MenuLine(word(W.auto_title)) { showAutomations = true },
                MenuLine(word(W.radar_title)) { showRadar = true },
                MenuLine(word(W.home_sec_business), null),
                MenuLine(word(W.businesses_title)) { Gates.need(com.innovation313.roshankhata.data.Access.Permission.SETTINGS) { choosingBusiness = true } },
                MenuLine(word(W.trade_kicker_change)) { Gates.need(com.innovation313.roshankhata.data.Access.Permission.SETTINGS) { choosingTrade = true } },
                MenuLine(word(W.tools_title)) { Gates.need(com.innovation313.roshankhata.data.Access.Permission.SETTINGS) { shopTools = true } },
                MenuLine(word(W.settings_group_display), null),
                MenuLine(word(W.language)) { choosingLanguage = true },
                MenuLine(word(W.theme)) { choosingTheme = true },
                MenuLine(word(W.text_size)) { choosingTextSize = true },
                *(if (com.innovation313.roshankhata.data.Digits.hasOwnDigits())
                    arrayOf(MenuLine(word(W.print_native_digits) + if (nativeDigits) "  \u2713" else "") {
                        nativeDigits = !nativeDigits
                        appPrefs.setNativeDigits(nativeDigits)
                    })
                else emptyArray<MenuLine>()),
                MenuLine(word(W.settings_group_security), null),
                MenuLine(word(W.app_lock)) { Gates.need(com.innovation313.roshankhata.data.Access.Permission.SETTINGS) { lockSettings = true } },
                MenuLine(com.innovation313.roshankhata.data.Access.current?.let { word(W.access_signed_in_as, Format.isolate(it.name)) } ?: word(W.access_who)) { signingIn = true },
                MenuLine(word(W.settings_group_help), null),
                MenuLine(word(W.report_problem)) { reporting = true },
                MenuLine(word(W.about_us)) { about = true }
            ),
            onAddParty = { addParty = true }
        ) }

        Row(Modifier.fillMaxSize().takesFiles({ OpenDialogs.count == 0 && !keys.busy() && !keys.shut() }) { dropped(it) }) {
            SectionRail(section, { section = it }, badges = mapOf(Section.FOLLOWUP to late), top = shopCard)
            Column(Modifier.weight(1f).fillMaxHeight()) {
            header()
            // A page eases in over the last (Motion.PAGE ms) instead of snapping, as Windows' own apps do.
            // The content area: the phone's page colour, flat under the top row (Marhala 2).
            androidx.compose.animation.Crossfade(
                section,
                Modifier.weight(1f).fillMaxWidth().background(Look.layerAlt),
                androidx.compose.animation.core.tween(DeskMotion.ms(Motion.PAGE)), label = "page"
            ) { page ->
                // The page's head goes to the window's top row: a fresh one each time the page opens, so a page
                // that writes none (a locked one) never shows another visit's title or buttons.
                val head = remember { PageHead() }
                DisposableEffect(head) {
                    pageHeads[page] = head
                    onDispose { if (pageHeads[page] === head) pageHeads.remove(page) }
                }
                CompositionLocalProvider(LocalPageHead provides head) {
                Column(Modifier.fillMaxSize()) {
                // A merged page's tabs above it (Marhala 3): Supplier bills · Purchase rates · Company schemes, ...
                PageTabRow(page) { section = it }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                // A page a cashier may not open alone shows what it needs until a manager or the owner allows it.
                val need = page.need()
                // For the person it was allowed to, and no other (23 Dec 2026, BC-3201): the next one to sign in is asked afresh.
                val session = com.innovation313.roshankhata.data.Access.current?.id to com.innovation313.roshankhata.data.Access.ownerIn
                var allowedHere by remember(page, session) { mutableStateOf<String?>(null) }
                if (need != null && allowedHere == null && !com.innovation313.roshankhata.data.Access.can(need)) LockedPage(need) { by -> allowedHere = by }
                else CompositionLocalProvider(LocalAllowedBy provides allowedHere) { when (page) {
                    Section.HOME -> Box(Modifier.fillMaxSize()) {
                        if (partiesRead !is LoadState.Ready) LoadBox(partiesRead, onRetry = { partiesRead = LoadState.Reading; reload++ }) { }
                        else HomeWithGuest(bookAlerts) { HomePane(
                            parties = parties, late = late, alerts = bookAlerts, extra = extraAlerts,
                            figuresOf = { homeFigures(dao) }, reload = reload,
                            onOpen = { section = it },
                            onCustomer = { id -> selected = id; section = Section.KHATA },
                            // You gave, You got, Statement: whose, asked first (the open customer offered), then the entry
                            // or the statement (25 Oct 2026, the audit: You got only opened the Khata page).
                            onGave = { pickedFor = selected; picking = HomePick.GAVE },
                            onGot = { pickedFor = selected; picking = HomePick.GOT },
                            onStatement = { pickedFor = selected; picking = HomePick.STATEMENT },
                            onNewBill = { newBill = true; section = Section.BILLS },
                            hidden = totalsHidden, onHidden = setTotalsHidden, dayTick = dayTick,
                            routine = routine, onStep = onStep
                        ) }
                    }
                    Section.COUNTER -> Box(Modifier.fillMaxSize()) {
                        CounterSalePane(
                            dao, parties, words, rtl, shop, com.innovation313.roshankhata.data.Currency.symbol, reload,
                            onChanged = { reload++; saleCopyTick++ }, onReceipt = { receipt = it }, keys = keys, printed = counterPrinted,
                            onInvoice = { id -> invoiceToOpen = id; section = Section.INVOICES },
                            // A cash sale rung up without a receipt still opens the drawer, through the printer used last.
                            onDrawer = {
                                val last = ThermalReceipt.lastPrinter
                                if (printer.drawer && last != null) scope.launch(Dispatchers.IO) { ThermalReceipt.openDrawer(last, printer) }
                            },
                            printer = printer, hasLogo = images.has(com.innovation313.roshankhata.desktop.invoice.ProfileImages.Kind.LOGO),
                            onPrinter = { r -> appPrefs.setReceipt(r); printer = r },
                            paymentQr = images.file(com.innovation313.roshankhata.desktop.invoice.ProfileImages.Kind.QR),
                            // A return as a credit note (29 Oct 2026): drawn in the shop's design, opened in the preview, never saved.
                            onCreditNote = { r ->
                                scope.launch {
                                    val made = withContext(Dispatchers.IO) {
                                        runCatching {
                                            NoteSheets.creditNote(dao, r.id, com.innovation313.roshankhata.desktop.invoice.Context(words, settings, images, rtl)) { inv, lines ->
                                                InvoicePrint(words, rtl, shop ?: words.text(W.app_name), settings.businessAddress(), inv, lines)
                                            }
                                        }
                                    }
                                    made.getOrNull()?.let { (sheet, number) -> StatementPrint.show(sheet, number) }
                                }
                            },
                            draft = counterDraft,
                            jobToBill = jobToBill, onJobTaken = { jobToBill = null },
                            onPosting = { at, typed -> CounterJournal.of(home, activeBusiness).posting(at, typed) },
                            shopPhone = settings.businessPhone()?.trim()?.takeIf { it.isNotEmpty() }
                        )
                    }
                    Section.JOBS -> Box(Modifier.fillMaxSize()) {
                        JobsPane(dao, parties, words, shop, reload, onBill = { id -> jobToBill = id; section = Section.COUNTER }) { reload++ }
                    }
                    Section.AUDIT -> Box(Modifier.fillMaxSize()) { AuditPane(dao) }
                    Section.INVENTORY -> Box(Modifier.fillMaxSize()) { InventoryPane(dao, words, reload, businesses = businesses, activeBusiness = activeBusiness) { reload++ } }
                    Section.SALES -> Box(Modifier.fillMaxSize()) {
                        SalesReportPane(
                            dao, words, rtl, shop, reload,
                            startPeriod = (hudhudStart as? DeskStart.SalesPeriod)?.period,
                            startDays = (hudhudStart as? DeskStart.SalesDays)?.let { it.firstDay to it.lastDay },
                            onStarted = { hudhudStart = null }
                        )
                    }
                    Section.ORDERS -> Box(Modifier.fillMaxSize()) { OrdersPane(dao, parties, words, rtl, shop, startLow = orderLowAsked || hudhudStart == DeskStart.LowOrder,
                        onStartedLow = { orderLowAsked = false; if (hudhudStart == DeskStart.LowOrder) hudhudStart = null }) { reload++ } }
                    Section.CASHBOOK -> Box(Modifier.fillMaxSize()) {
                        CashbookPane(
                            dao, home, otherBooks = { picturesOfOtherBooks(businesses, activeBusiness) },
                            startDay = (hudhudStart as? DeskStart.DayReport)?.day, onStartedDay = { hudhudStart = null },
                            startClose = closeDayAsked, onStartedClose = { closeDayAsked = false }
                        )
                    }
                    Section.CHEQUES -> Box(Modifier.fillMaxSize()) { ChequesPane(dao, parties, words, home, otherBooks = { picturesOfOtherBooks(businesses, activeBusiness) }) { reload++ } }
                    Section.PLANS -> Box(Modifier.fillMaxSize()) { PlansPane(dao, parties, words) { reload++ } }
                    Section.EXPIRY -> Box(Modifier.fillMaxSize()) { ExpiryPane(dao) { reload++ } }
                    Section.BILLS -> Box(Modifier.fillMaxSize()) { BillsPane(dao, parties, words, home, otherBooks = { picturesOfOtherBooks(businesses, activeBusiness) }, startAdding = newBill, onStarted = { newBill = false }, onExpiry = { section = Section.EXPIRY }) { reload++ } }
                    Section.PRODUCTS -> Box(Modifier.fillMaxSize()) {
                        ProductsPane(dao, words, startQuery = productAsked, onStartedQuery = { productAsked = null }, startFile = productFile, onStartedFile = { productFile = null }, startBuyers = (hudhudStart as? DeskStart.Buyers)?.productId, onStartedBuyers = { hudhudStart = null })
                    }
                    Section.INVOICES -> Box(Modifier.fillMaxSize()) { InvoicesPane(dao, parties, words, rtl, shop, settings.businessAddress(), designs = { com.innovation313.roshankhata.desktop.invoice.Context(words, settings, images, rtl) }, fields = invoiceFields, onFields = onInvoiceFields, openId = invoiceToOpen) }
                    Section.INSIGHTS -> Box(Modifier.fillMaxSize()) { InsightsPane(dao, reload) { id -> selected = id; section = Section.KHATA } }
                    Section.ZAKAT -> Box(Modifier.fillMaxSize()) { ZakatPane(dao, activeBusiness) }
                    Section.RATES -> Box(Modifier.fillMaxSize()) { RateListPane(dao, words, rtl, shop) }
                    Section.STAFF -> Box(Modifier.fillMaxSize()) { StaffPane(dao, shopName()) }
                    Section.FOLLOWUP -> Box(Modifier.fillMaxSize()) { FollowUpPane(dao, parties, words, shop, settings, reminders) }
                    Section.AGING -> Box(Modifier.fillMaxSize()) { AgingPane(dao, words, rtl, shop, reload) { id -> selected = id; section = Section.KHATA } }
                    Section.CALC -> Box(Modifier.fillMaxSize()) { CalculatorPane(onKhata = { v -> pickedFor = selected; carry = v }) }
                    Section.SCHEMES -> Box(Modifier.fillMaxSize()) { SchemesPane(dao, reload) }
                    Section.CASHFLOW -> Box(Modifier.fillMaxSize()) { CashFlowPane(dao, reload) }
                    Section.BUY_RATES -> Box(Modifier.fillMaxSize()) { SupplierRatesPane(dao, reload) }
                    Section.DUPLICATES -> Box(Modifier.fillMaxSize()) { DuplicatesPane(dao, parties, home, activeBusiness) { reload++ } }
                    Section.SEASONS -> Box(Modifier.fillMaxSize()) { SeasonsPane(dao, parties, reload) { id -> selected = id; section = Section.KHATA } }
                    Section.HELP -> Box(Modifier.fillMaxSize()) { HelpPane(words) { reporting = true } }
                    Section.REGISTER -> Box(Modifier.fillMaxSize()) { RegisterPane(dao, words, rtl, shop, reload, settings) }
                    Section.STOCK -> Box(Modifier.fillMaxSize()) { StockPane(dao, words, rtl, shop, reload, designs = { com.innovation313.roshankhata.desktop.invoice.Context(words, settings, images, rtl) }) }
                    Section.DAILY -> Box(Modifier.fillMaxSize()) { DailyCopiesPane(dao, settings, home, activeBusiness, dailyDir, outsideFolder, outsideDir, onFolder = onBackupFolder, onBookReplaced = { CounterJournal.bookReplaced(home, activeBusiness) }, sync = db.syncSql(), aliases = DeskAliases.store(businesses, activeBusiness)) { bookIsNew() } }
                    Section.REPORT -> Box(Modifier.fillMaxSize()) { ReportPane(dao, words, rtl, shop, reload, parties, startWindow = reportWindowAsked, onStartedWindow = { reportWindowAsked = null }) }
                    Section.SHOP -> Box(Modifier.fillMaxSize()) { ShopDetailsPane(settings, images, onChanged = { what ->
                        runCatching { dao.log(com.innovation313.roshankhata.data.AuditAction.SHOP_DETAILS, com.innovation313.roshankhata.data.Access.userName, detail = what) }
                    }) { shop = shopName() } }
                    Section.CARD -> key(choicesBack) { Box(Modifier.fillMaxSize()) { BusinessCardPane(settings, images, home, activeBusiness, words) { shop = shopName() } } }
                    Section.POSTER -> key(choicesBack) { Box(Modifier.fillMaxSize()) { PosterPane(settings, images, home, activeBusiness, words) } }
                    Section.KHATA -> Column(Modifier.fillMaxSize()) {
                        // The page as the owner's mockup draws it (Marhala 4, 25 Oct 2026): the list on the start side —
                        // the tabs with their counts, the totals that are also the side filter, the search with Filter and
                        // Order, the summary line with the page's tools, the parties as cards — and the chosen account
                        // beside it. The head's line counts customers and suppliers apart (the audit: it said "customers").
                        PageHeader(word(W.nav_khata), khataCountLine(parties), Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp)) {
                            // A cashier sees dots here whatever the eye says (H4-13): no eye for him.
                            if (com.innovation313.roshankhata.data.Access.can(com.innovation313.roshankhata.data.Access.Permission.REPORTS)) IconAction(if (totalsHidden) "ic_eye_closed" else "ic_eye_open", word(if (totalsHidden) W.balance_show else W.balance_hide), { setTotalsHidden(!totalsHidden) })
                        }
                        BoxWithConstraints(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 14.dp)) {
                            // The list is the mockup's 340 dp on the owner's laptop, a little wider on a wide window.
                            val listWidth = (maxWidth * 0.38f).coerceIn(300.dp, 400.dp)
                            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            // The phone's rule (KhataActivity.rank): search, side, type, then the chosen order;
                            // newest dealing first unless the owner picks another. Worked out once per change, not
                            // on every redraw (21 Oct 2026: a few thousand customers made each key wait).
                            val shown = remember(parties, query, partySide, partyType, partySort) {
                                parties.shownBy(query, partySide, partyType, partySort)
                            }
                            // Up and Down open the customer above or below, from the search box or the list, so the fortieth
                            // is not forty Tabs away; Enter in the search box opens the first one found.
                            val listAt = androidx.compose.foundation.lazy.rememberLazyListState()
                            fun openRow(i: Int) {
                                selected = shown[i].id
                                scope.launch { listAt.scrollToItem((i - 2).coerceAtLeast(0)) }
                            }
                            Column(Modifier.width(listWidth).fillMaxHeight().onPreviewKeyEvent { e ->
                                val to = if (selecting || e.type != androidx.compose.ui.input.key.KeyEventType.KeyDown) null else partyStep(e.key, shown.indexOfFirst { it.id == selected }, shown.size)
                                if (to != null) openRow(to)
                                to != null
                            }, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                PartyTabs(
                                    partyType,
                                    mapOf(PartyType.ALL to parties.size, PartyType.CUSTOMERS to parties.count { it.isCustomer }, PartyType.SUPPLIERS to parties.count { !it.isCustomer }),
                                    { partyType = it }
                                )
                                // What the open tab will get and give; a card is also the side filter, as on the phone.
                                val ofType = PartyTotals.of(byType(parties, partyType).map { it.balance })
                                KhataTotals(
                                    get = ofType.get,
                                    give = ofType.give,
                                    hidden = totalsHidden, side = partySide, onSide = { partySide = it }
                                )
                                // Today's cheques and expiring stock: their chips, as on the phone's Home.
                                if (dueCheques > 0 || expiring > 0) {
                                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (dueCheques > 0) AlertChip(word(W.today_chip, word(W.nav_cheques), dueCheques)) { section = Section.CHEQUES }
                                        if (expiring > 0) AlertChip(word(W.today_chip, word(W.tile_expiry), expiring)) { section = Section.EXPIRY }
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FluentField(
                                        value = query,
                                        onValueChange = { typed ->
                                            query = typed
                                            // A customer card held to a USB QR scanner (it types like a keyboard):
                                            // "RK1:" + token opens that customer, as the phone's camera scan does.
                                            com.innovation313.roshankhata.data.QrTag.parse(typed)?.let { token ->
                                                scope.launch {
                                                    val p = withContext(Dispatchers.IO) { dao.partyByQrToken(token) }
                                                    query = ""
                                                    if (p != null) selected = p.id
                                                    else told = words.text(W.app_name) to words.text(W.qr_no_customer)
                                                }
                                            }
                                        },
                                        placeholder = word(W.search_parties),
                                        leadingIcon = "ic_search",
                                        trailing = { KeyCap("Ctrl F") },
                                        modifier = Modifier.weight(1f).focusRequester(searchFocus).onPreviewKeyEvent { e ->
                                            val enter = e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown &&
                                                (e.key == androidx.compose.ui.input.key.Key.Enter || e.key == androidx.compose.ui.input.key.Key.NumPadEnter)
                                            // Not a scanned card ("RK1:" and its token, then Enter): that opens its own customer.
                                            val found = enter && !selecting && query.isNotBlank() && !query.startsWith("RK1:") && shown.isNotEmpty()
                                            if (found) openRow(0)
                                            found
                                        }
                                    )
                                    KhataFindTools(partySide, { partySide = it }, partySort, { partySort = it })
                                }
                                visits.Reach(shown, listAt)
                                LaunchedEffect(searchTick) { if (searchTick > 0) runCatching { searchFocus.requestFocus() } }
                                // A tick on a customer the search has hidden is let go: "Delete" must bin only what is on screen (M20).
                                LaunchedEffect(shown) {
                                    val visible = shown.mapTo(HashSet()) { it.id }
                                    if (chosenIds.any { it !in visible }) chosenIds = chosenIds.filterTo(HashSet()) { it in visible }
                                }
                                if (selecting) {
                                    KhataSelectBar(
                                        chosenIds.size,
                                        onAll = { chosenIds = shown.map { it.id }.toSet() },
                                        onDelete = { Gates.edit { deletingMany = true } },
                                        onCancel = { selecting = false; chosenIds = emptySet() }
                                    )
                                } else {
                                    // "Undo import" while someone the last import brought in is still in the book, as on the phone.
                                    val undoable by androidx.compose.runtime.produceState(0, dao, parties, reload) {
                                        value = withContext(Dispatchers.IO) { runCatching { dao.lastImportCount() }.getOrDefault(0) }
                                    }
                                    KhataInfoRow(
                                        shown, partySort,
                                        canStatements = parties.any { kotlin.math.abs(it.balance) >= com.innovation313.roshankhata.data.Money.halfCoin },
                                        canExport = parties.isNotEmpty(),
                                        // Every statement with money on it as one print job (Phase 9b).
                                        onStatements = { Gates.need(com.innovation313.roshankhata.data.Access.Permission.EXPORT) {
                                    scope.launch {
                                        val owing = com.innovation313.roshankhata.data.NameOrder.sortedBy(parties.filter { kotlin.math.abs(it.balance) >= com.innovation313.roshankhata.data.Money.halfCoin }) { it.name }
                                        val sheets = withContext(Dispatchers.IO) {
                                            val shopLogo = images.file(com.innovation313.roshankhata.desktop.invoice.ProfileImages.Kind.LOGO).takeIf { it.isFile }?.let { runCatching { javax.imageio.ImageIO.read(it) }.getOrNull() }
                                            val marks = StatementMarks.of(com.innovation313.roshankhata.desktop.invoice.Context(words, settings, images, rtl))
                                            val reach = StatementReach.of(settings)
                                            owing.map { p ->
                                                StatementPrint(words, rtl, shopName() ?: words.text(W.app_name), p.name, p.phone,
                                                    dao.latestEntriesWithItems(p.id, Int.MAX_VALUE), isCustomer = p.isCustomer, shopLogo = shopLogo, marks = marks,
                                                    reach = reach, payBy = dao.getParty(p.id)?.harvestPromise)
                                            }
                                        }
                                        if (sheets.isNotEmpty()) {
                                            withContext(Dispatchers.IO) { runCatching { dao.log(com.innovation313.roshankhata.data.AuditAction.EXPORT, com.innovation313.roshankhata.data.Access.userName, detail = words.text(W.statement_pdf)) } }
                                            StatementPrint.show(AllStatements(sheets), words.text(W.statement_pdf))
                                        }
                                    } } },
                                        // The whole book out to Excel (CSV), with a column saying customer or supplier.
                                        onExcel = { Gates.need(com.innovation313.roshankhata.data.Access.Permission.EXPORT) excel@{
                                    val file = saveAs(words.text(W.export_excel),
                                        "RoshanKhata_Customers_" + java.text.SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(java.util.Date()), "csv") ?: return@excel
                                    val headers = listOf(words.text(W.name), words.text(W.bp_phone), words.text(W.net_balance), words.text(W.customer) + " / " + words.text(W.supplier))
                                    scope.launch {
                                        told = words.text(W.export_excel) to runCatching {
                                            withContext(Dispatchers.IO) {
                                                val csv = BookExport.customersCsv(parties, headers) { p -> words.text(if (p.isCustomer) W.customer else W.supplier) }
                                                writeWhole(file) { it.writeText(csv, Charsets.UTF_8) }
                                                dao.log(com.innovation313.roshankhata.data.AuditAction.EXPORT, com.innovation313.roshankhata.data.Access.userName, detail = file.name)
                                            }
                                        }.map { words.text(W.report_saved_to, file.absolutePath) }.getOrElse { failText(words, it) }
                                    } } },
                                        // Bringing customers and their balances in changes the book: a cashier waits for a
                                        // manager's PIN, as for any change (22 Oct 2026, the review: it asked nobody).
                                        onImport = { Gates.need(com.innovation313.roshankhata.data.Access.Permission.EDIT_BOOK) importCsv@{
                                    val dialog = FileDialog(null as Frame?, words.text(W.import_csv), FileDialog.LOAD)
                                    startIn(dialog, "Downloads")
                                    dialog.isVisible = true
                                    val name = dialog.file ?: return@importCsv
                                    val file = File(dialog.directory, name)
                                    readCustomers(file)
                                    } },
                                        onChoose = { selecting = true; chosenIds = emptySet() },
                                        onUndoImport = if (undoable > 0) ({ askUndoImport() }) else null
                                    )
                                }
                                when {
                                    // An empty book says how to begin; a search with nothing found says so (the audit: it
                                    // showed an empty card).
                                    partiesRead !is LoadState.Ready -> Box(Modifier.weight(1f)) { LoadBox(partiesRead, onRetry = { partiesRead = LoadState.Reading; reload++ }) { } }
                                    parties.isEmpty() -> EmptyState("ic_tile_khata", word(W.nav_khata), word(W.no_parties_yet), Modifier.weight(1f), guest = true) {
                                        FluentButton(word(W.add_party), { addParty = true }, kind = ButtonKind.ACCENT, icon = "ic_add_plain")
                                    }
                                    shown.isEmpty() -> Text(word(W.no_matching_parties), Modifier.fillMaxWidth().weight(1f).padding(24.dp),
                                        color = c.textMuted, fontSize = 14.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                    else -> ListBox(listAt, Modifier.fillMaxWidth().weight(1f), padding = PaddingValues(end = 10.dp), spacing = 6) {
                                        items(shown, key = { it.id }) { p ->
                                            val ticked = p.id in chosenIds
                                            GuidedRow(visits.guide == p.id) { PartyCard(
                                                p, Photos.rememberBitmap(p.photoPath, 96), open = p.id == selected, selecting = selecting, ticked = ticked,
                                                onClick = {
                                                    if (selecting) chosenIds = if (ticked) chosenIds - p.id else chosenIds + p.id
                                                    else selected = p.id
                                                },
                                                onTick = { on -> chosenIds = if (on) chosenIds + p.id else chosenIds - p.id }
                                            ) }
                                        }
                                    }
                                }
                            }
                            // The chosen party's account beside the list; a word when nobody is chosen yet.
                            val party = parties.firstOrNull { it.id == selected }
                            if (party == null) NoPartyChosen(Modifier.weight(1f).fillMaxHeight())
                            else {
                                // With their goods lines, so the search finds what was sold (25 Oct 2026, the audit).
                                // One state per account: carried over, the last one's rows stood under this one's name (R6a-24).
                                val withItems = androidx.compose.runtime.key(party.id) {
                                    val rows by remember(reload) { dao.observeEntriesWithItems(party.id) }.collectAsState(emptyList())
                                    rows
                                }
                                val facts = customerFacts(dao, party, reload)
                                val radar = rememberRadar(dao, party.id, party.isCustomer, withItems, facts.promiseAt)
                                CustomerPane(
                                    party, Photos.rememberBitmap(party.photoPath, 120), withItems, facts.identity, facts.promise, facts.seasons,
                                    onGave = { entryWay = true },
                                    onGot = { entryWay = false },
                                    // The phone's rule: a settled account has nothing to remind of; the date quoted is a
                                    // plan's next due day, else the promised harvest day (reminderDateForParty).
                                    onRemind = {
                                        if (Money.isZero(party.balance)) told = words.text(W.send_reminder) to words.text(W.nothing_outstanding)
                                        else scope.launch { reminding = party to withContext(Dispatchers.IO) { reminderFacts(dao, party.id) } }
                                    },
                                    onStatement = { askStatement(party) },
                                    onEdit = { Gates.edit { scope.launch { editingParty = withContext(Dispatchers.IO) { dao.getParty(party.id) } } } },
                                    onDelete = { Gates.edit { deletingParty = party } },
                                    onEntry = { viewing = it },
                                    onPromise = { promising = party to facts.promiseAt },
                                    promiseInMenu = LocalTrade.current.seasons,
                                    onQr = { qrFor = party },
                                    // A customer's page put on the shop's hosting is an export of the book: a cashier waits for a
                                    // manager's PIN, as on the phone (17 Nov 2026, audit L022).
                                    onKhataLink = { Gates.need(com.innovation313.roshankhata.data.Access.Permission.EXPORT) { linkFor = party } },
                                    pick = if (!pickingEntries) null else EntryPick(
                                        pickedEntries,
                                        onToggle = { id -> pickedEntries = if (id in pickedEntries) pickedEntries - id else pickedEntries + id },
                                        onAll = { ids -> pickedEntries = ids.toSet() },
                                        // Binning entries changes the book: a cashier waits for a manager's PIN, as on the phone.
                                        onDelete = { if (pickedEntries.isNotEmpty()) Gates.edit { deletingEntries = pickedEntries.toList() } },
                                        onCancel = { pickingEntries = false; pickedEntries = emptySet() }
                                    ),
                                    onPickEntries = { pickingEntries = true; pickedEntries = emptySet() },
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                    radar = radar,
                                    radarPromise = facts.promiseAt,
                                    radarTone = com.innovation313.roshankhata.data.ReminderLadder.learned(reminders.state(party.id), party.balance, System.currentTimeMillis()),
                                    note = facts.note,
                                    cleared = visits.cleared(party)
                                )
                            }
                            }
                        }
                        // The reminder read over before WhatsApp opens (the phone's preview, the ladder's step).
                        reminding?.let { (p, facts) ->
                            ReminderDialog(p.id, p.name, p.phone, p.balance, facts, shopName(), settings, reminders) { reminding = null }
                        }
                        // The promised day from the page (the phone's menu and chip): 7/15/30 days, the next harvests,
                        // another day, or taken back. Follow-up and the reminder's words read it.
                        promising?.let { (p, at) ->
                            DueDialog(p.name, at, onPick = { day ->
                                promising = null
                                scope.launch {
                                    withContext(Dispatchers.IO) { runCatching { dao.promiseDay(p.id, day) } }
                                        .onFailure { told = words.text(W.cf_kind_promised) to failText(words, it) }
                                    reload++
                                }
                            }, onDismiss = { promising = null })
                        }
                        qrFor?.let { p -> CustomerQrDialog(dao, p.id, p.name) { qrFor = null } }
                        linkFor?.let { p ->
                            KhataLinkDialog(p, db, dao, settings, home, businesses.dbFile(activeBusiness).absolutePath,
                                appPrefs.language(), scope) { linkFor = null }
                        }
                        // Several entries to the bin, named with their count (the phone's question). Entries a bill,
                        // a plan, a cheque, a counter ticket or a return wrote stay, and are said.
                        deletingEntries?.let { ids ->
                            AskDialog(
                                word(W.move_to_bin_title), plural(WP.delete_selected_entries_confirm, ids.size, ids.size), word(W.move_selected_to_bin, ids.size),
                                danger = true,
                                onDismiss = { deletingEntries = null },
                                onConfirm = {
                                        deletingEntries = null
                                        scope.launch {
                                            val left = withContext(Dispatchers.IO) { runCatching { dao.softDeleteOwnEntries(ids) } }
                                            pickingEntries = false
                                            pickedEntries = emptySet()
                                            told = left.fold(
                                                { n -> if (n > 0) words.text(W.entry_linked_title) to words.text(W.entries_linked_kept, n)
                                                       else words.text(W.recycle_bin) to words.text(W.moved_to_bin) },
                                                { words.text(W.delete) to failText(words, it) }
                                            )
                                            reload++
                                        }
                                }
                            )
                        }
                    }
                } }
                }  // the page under its tabs
                }  // the tabs and the page
                }
            }
            }
        }
    }

    // A copy merged in instead of replacing the book (21 Oct 2026): opened from the restore question.
    var merging by remember { mutableStateOf<BackupCodec.ParsedBackup?>(null) }
    merging?.let { data ->
        MergeDialog(
            dao, data, shopName(),
            // The book is kept first, and nothing is merged unless it was (21 Oct 2026: a copy that
            // failed to write was passed over and the merge went ahead regardless).
            keepFirst = { DailyCopies.makeToday(dao, settings, dailyDir, label = "before-merge-" + System.currentTimeMillis()) ?: error(words.text(W.restore_keep_failed)) },
            onDone = { said -> told = words.text(W.merge_title) to said; reload++; bookCopyTick++ },
            onClose = { merging = null }
        )
    }
    when (val p = picked) {
        is Picked.Refused -> TellDialog(word(W.restore_from_file), word(W.restore_failed, p.why), { picked = null })
        // The question gives way to its steps once Replace is clicked.
        is Picked.Ready -> if (restoreRun == null) {
          // Whatever the answer, a book that came from a phone is not left on disk (R41, 23 Oct 2026);
          // a backup file the owner chose himself is never touched (forgetIncoming checks the folder).
          // A big book read a page at a time is read again from this very file when it is restored, merged or joined as a
          // new business (17 Nov 2026, L001): it stays until the app next opens (clearIncoming), as an unanswered one does.
          val letGo = { if (p.data.paged == null) PhoneSync.forgetIncoming(home, p.file) }
          // What this restore would take away, in figures, and a tick before Replace (21 Oct 2026).
          val loss = rememberLoss(dao, p.data)
          var agreed by remember(p) { mutableStateOf(false) }
          val heldBy = p.live?.let { o -> businesses.holderOf(o.book, except = activeBusiness) }
          // Cancel, the ✕ and Esc are one answer (Marhala 4: the app's dialog). A click beside it never closes it, so a
          // live pairing's question is not lost to one (23 Oct 2026, the second review: the phone waited 15 minutes
          // for an answer nobody could give); nothing is answered while the restore runs.
          val cancel = {
              if (!busy) {
                  // A live pairing said no to: let go here (the phone gives up waiting on its own).
                  if (p.live != null) LiveDesk.offers.value = null
                  picked = null
                  letGo()
              }
          }
          val askTitle = word(W.restore_warning_title)
          AppDialog(onCloseRequest = cancel, title = askTitle, state = rememberDialogState(width = fitW(660.dp), height = fitH(620.dp))) {
          DialogFrame(
            askTitle, onClose = cancel, scroll = false,
            body = {
              // The question scrolls, with a bar to say so (25 Oct 2026, the audit): on a laptop the
              // counts of what is replaced and the tick that allows Replace were cut off below the window.
              val restoreScroll = rememberScrollState()
              Box(Modifier.weight(1f).fillMaxWidth()) {
                Column(Modifier.verticalScroll(restoreScroll).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // A live pairing (22 Oct 2026): keeping this book and opening the phone's beside it comes first.
                    if (p.live != null) Text(word(W.live_pair_warning), color = c.ink, fontWeight = FontWeight.Medium)
                    // This book already keeps its ledger with another phone (22 Oct 2026, the review: a second phone
                    // replaced the first in silence; one book is one phone and one computer — a second phone joins
                    // as its own business).
                    val other = p.live?.let { o -> livePeers.firstOrNull { it.device != o.device } }
                    // The phone's book is kept live by another business here (R29, 23 Oct 2026): that business is
                    // opened instead; joining or replacing here would make two businesses of one book.
                    if (heldBy != null) Text(
                        word(W.live_pair_other_business, FileShopSettings(businesses.settingsFile(heldBy)).businessName()
                            ?: businesses.list().firstOrNull { it.id == heldBy }?.name ?: heldBy.toString()),
                        color = c.owedToMe, fontWeight = FontWeight.SemiBold
                    )
                    else if (other != null) Text(
                        word(W.live_pair_other_phone, other.name?.takeIf { it.isNotBlank() }?.let { Format.isolate(it) } ?: words.text(W.live_title_pc)),
                        color = c.owedToMe, fontWeight = FontWeight.SemiBold
                    )
                    // A book that syncs with a phone stops syncing once it is replaced (22 Oct 2026, the review).
                    else if (thisBook != null) Text(word(W.restore_stops_live), color = c.ink, fontWeight = FontWeight.Medium)
                    // The four digits the phone shows for this pairing: yes only when they are the same (22 Oct 2026).
                    p.live?.code?.let { code -> Text(word(W.live_pair_code_check, code), color = c.ink, fontWeight = FontWeight.SemiBold, fontSize = 16.sp) }
                    // Whose book this is and which one it replaces, when the two names differ (R40; the phone's rule).
                    val copyShop = p.data.businessName?.trim()?.takeIf { it.isNotEmpty() }
                    val openShop = shopName()?.trim()?.takeIf { it.isNotEmpty() }
                    if (copyShop != null && openShop != null && !copyShop.equals(openShop, ignoreCase = true))
                        Text(word(W.restore_business_mismatch, copyShop, openShop), color = c.owedToMe, fontWeight = FontWeight.SemiBold)
                    LossNote(loss, agreed) { agreed = it }
                    Text(
                        word(
                            W.restore_warning_message,
                            p.ok.parties, p.ok.entries, p.ok.cheques, p.ok.cash, p.ok.plans, p.ok.bills, p.ok.invoices
                        )
                    )
                }
                androidx.compose.foundation.VerticalScrollbar(
                    androidx.compose.foundation.rememberScrollbarAdapter(restoreScroll),
                    Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                    style = deskScrollbarStyle()
                )
              }
            },
            footerStart = {
                // Or keep this book and add only what the copy has that it lacks.
                // Not for a live pairing: the two devices must start from the very same book.
                if (p.live == null) FluentButton(word(W.merge_button), { merging = p.data; picked = null; letGo() }, kind = ButtonKind.STANDARD, enabled = !busy)
            },
            footer = {
                CancelButton(cancel, kind = ButtonKind.STANDARD, enabled = !busy)
                // The business that already keeps this book, opened (R29); nothing here is joined or replaced.
                if (heldBy != null) FluentButton(word(W.business_switch_open), {
                    LiveDesk.offers.value = null
                    picked = null
                    letGo()
                    onSwitch(heldBy)
                }, kind = ButtonKind.ACCENT, enabled = !busy)
                // Nothing here is removed: the phone's book becomes a business of its own and that business joins.
                // Not when this computer already keeps this very book: then it is Replace (this copy made the phone's again).
                p.live?.takeIf { it.book != thisBook && heldBy == null }?.let { offer ->
                    FluentButton(word(W.live_join_new_business), {
                        // Its own name, with the phone's after it, so the two books never read alike in the list.
                        val name = (p.data.businessName?.takeIf { it.isNotBlank() } ?: words.text(W.live_title_pc)) +
                            offer.name.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                        val b = businesses.create(name)
                        LiveDesk.keepPending(offer, p.data, forBusiness = b.id)
                        pairingFor = b.id
                        LiveDesk.offers.value = null
                        picked = null
                        letGo()
                        onSwitch(b.id)
                    }, kind = ButtonKind.ACCENT, enabled = !busy)
                }
                if (heldBy == null) FluentButton(
                    word(W.restore_replace),
                    kind = ButtonKind.DANGER,
                    enabled = !busy && mayReplace(loss, agreed),
                    onClick = {
                        busy = true
                        // Its steps, each moved when its work is really through: the copy was read and checked
                        // before this question; then kept, replaced and, for a phone's pairing, joined.
                        val run = RestoreRun(
                            labels = listOfNotNull(
                                words.text(W.restore_step_checked), words.text(W.restore_step_kept), words.text(W.restore_step_replaced),
                                if (p.live != null) words.text(W.restore_step_joined) else null
                            ),
                            details = listOf(
                                // Batch numbers of a bill long gone, cleared as the file was read (22 Dec 2026, B-01).
                                restoreCounts(p.data, words) + if (p.ok.clearedLinks > 0) "\n" + words.text(W.restore_pointer_cleared) else "",
                                words.text(W.restore_step_kept_why)
                            ) +
                                List(if (p.live != null) 2 else 1) { null },
                            sub = p.data.exportedAt?.let { words.text(W.restore_backup_of, Format.dateTime(it)) },
                            failedWords = listOfNotNull(
                                words.text(W.restore_step_checked_failed), words.text(W.restore_step_kept_failed), words.text(W.restore_step_replaced_failed),
                                if (p.live != null) words.text(W.restore_step_joined_failed) else null
                            )
                        )
                        run.done(0)
                        run.start(1)
                        restoreRun = run
                        // Whether the book was really replaced: a failure after it (the phone's join) is still a
                        // restore — the window reads the new book and the heading says so (3 Nov 2026, the review:
                        // "Not restored" stood under a ticked "Book replaced", over the old shop name and figures).
                        var replaced = false
                        scope.launch {
                            try {
                                // This book as it stands, kept first: the restore can be undone from Daily copies.
                                // No copy, no restore (21 Oct 2026: a failed copy was passed over in silence and
                                // the book replaced anyway, while the screen promised it could be undone).
                                val kept = runCatching { DailyCopies.makeToday(dao, settings, dailyDir, label = "before-restore-" + System.currentTimeMillis()) }.getOrNull()
                                if (kept == null) {
                                    run.failed(1)
                                    run.finish(words.text(W.restore_not_done), words.text(W.restore_keep_failed))
                                } else {
                                    run.done(1)
                                    run.start(2)
                                    // A replaced book is no longer the one any phone was syncing: live sync pauses
                                    // first (so the restore's own writes are not sent), stops once the restore went
                                    // through, and a live pairing then joins anew. Run whole even when the screen
                                    // goes (22 Oct 2026, the review: a counter's sign-out after the restore cancelled
                                    // the join, and the phone waited for ever); a failure changes nothing.
                                    val dbFile = businesses.dbFile(activeBusiness).name
                                    val failure = withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) {
                                        val sql = db.syncSql()
                                        // Who this book is to the relays, read while it still syncs: pausing hides it.
                                        val self = runCatching { LiveSync.identity(sql) }.getOrNull()
                                        val wasLive = runCatching { LiveSync.pause(sql) }.getOrDefault(false)
                                        try {
                                            restore(p.data, p.live == null)
                                        } catch (e: Exception) {
                                            if (wasLive) runCatching { LiveSync.resume(sql) }
                                            return@withContext e
                                        }
                                        replaced = true
                                        run.done(2)
                                        // A phone's pairing: the old sync turned off is the join's first part, so a
                                        // failure there crosses the join's step, not none.
                                        if (p.live != null) run.start(3)
                                        // The relays are told this computer left the old book, before turning sync off forgets them; a few
                                        // seconds at most, and nothing it meets stops the restore. Not when the phone brings the same book back.
                                        if (wasLive && self != null && p.live?.book != self.book)
                                            runCatching { com.innovation313.roshankhata.data.LiveCloud.leaveWithin(sql, self) }
                                        if (wasLive) LiveSync.disable(sql, LiveSync.OFF_RESTORED)
                                        else if (p.live != null) runCatching { LiveSync.disable(sql) }
                                        com.innovation313.roshankhata.data.NumberMark.mark = null
                                        p.live?.let { offer ->
                                            runCatching { LiveDesk.join(db, home, dbFile, offer) }.exceptionOrNull()?.let { return@withContext it }
                                            run.done(3)
                                        }
                                        null
                                    }
                                    if (p.live != null) LiveDesk.offers.value = null
                                    if (replaced) bookIsNew()
                                    if (failure != null) {
                                        run.failRunning()
                                        run.finish(
                                            words.text(if (replaced) W.restore_done else W.restore_not_done),
                                            if (p.live != null) words.text(W.live_join_failed, failure.message ?: failure.javaClass.simpleName)
                                            else failText(words, failure)
                                        )
                                    } else {
                                        if (p.live == null && !LiveDesk.windowOpen()) LiveDesk.stop()
                                        // A file carries records only: said where the steps end, as the phone says it.
                                        run.finish(words.text(W.restore_done), if (p.live == null) words.text(W.restore_file_no_images) else null)
                                    }
                                }
                            } catch (e: Exception) {
                                if (replaced) bookIsNew()
                                run.failRunning()
                                run.finish(words.text(if (replaced) W.restore_done else W.restore_not_done), failText(words, e))
                            } finally {
                                busy = false
                                picked = null
                                letGo()
                                // An Error (out of memory, a class the runtime lacks) passes the catch: the steps still
                                // end, so the dialog can be closed and the window's keys work again.
                                if (run.heading == null) {
                                    run.failRunning()
                                    run.finish(words.text(if (replaced) W.restore_done else W.restore_not_done), null)
                                }
                            }
                        }
                    }
                )
            }
          )
          }
        }
        null -> {}
    }
    restoreRun?.let { run -> RestoreStepsDialog(run) { restoreRun = null } }
    // After App Lock this page is new: the form that was open is opened again as it was typed, for the person who typed it
    // (RK-228, EntryKeep); closed, saved or deleted, it is let go.
    var keepRead by remember { mutableStateOf(false) }
    LaunchedEffect(parties) {
        if (keepRead || parties.isEmpty()) return@LaunchedEffect
        entryKeep.reopenFor(com.innovation313.roshankhata.data.Access.userName)?.let { k ->
            val row = k.entryId?.let { id -> withContext(Dispatchers.IO) { dao.getEntry(id) } }
            if (parties.any { it.id == k.partyId } && (k.entryId == null || (row != null && !row.isDeleted))) {
                selected = k.partyId; section = Section.KHATA
                // The entry as the form opened with it, not as it is now: the typing on it was made over that one (BC-3302).
                if (row != null) editing = k.row ?: row else entryWay = k.isGiven
            } else entryKeep.clear()
        }
        keepRead = true
    }
    LaunchedEffect(keepRead, entryWay, editing) { if (keepRead && entryWay == null && editing == null) entryKeep.clear() }
    val way = entryWay
    val forParty = parties.firstOrNull { it.id == selected }
    // A new entry asks twice before it saves, as the phone does: the same amount the
    // same way already written today (a double click looks like a second sale), and
    // a credit limit about to be passed. Both are warnings, never blocks.
    var confirming by remember { mutableStateOf<EntryQuestion?>(null) }
    // Its title says what it is about (25 Oct 2026, the audit: a credit-limit warning was headed "Already written today?").
    var confirmTitle by remember { mutableStateOf(W.twin_entry_title) }
    // The open party's own row: its promised payment day (Party.harvestPromise).
    // With whose it is: read a moment after the party is chosen, so until then it is the LAST party's, and a form drawn from
    // it opened as a customer's for a supplier. His cash was saved with no way of paying and the drawer read short (R6a-09, BC-3305).
    var rowRead by remember { mutableStateOf<Pair<Long, Party?>?>(null) }
    LaunchedEffect(forParty?.id, reload) {
        rowRead = forParty?.let { p -> p.id to withContext(Dispatchers.IO) { runCatching { dao.getParty(p.id) }.onFailure { DeskKit.note("Party", it) }.getOrNull() } }
    }
    val partyRow = rowRead?.takeIf { it.first == forParty?.id }?.second
    val formReady = forParty != null && rowRead?.first == forParty.id
    // His account deleted or joined to another on the phone while the form is open: said; the form used to vanish and stand
    // empty over the next customer clicked (R6a-21).
    var formFor by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(way, editing, forParty?.id) {
        if (way == null && editing == null) formFor = null
        else if (forParty != null) formFor = forParty.id
        else if (formFor != null) {
            formFor = null; entryWay = null; editing = null
            told = words.text(W.app_name) to words.text(W.edit_refused_gone)
        }
    }
    /**
     * The bill's picture chosen on the form, copied in as the entry is written (Marhala 4, part 6): a form that is
     * cancelled leaves nothing behind. The path the entry keeps, or what it had when nothing new was chosen.
     */
    fun photoPathOf(d: EntryDraft): String? = d.billPhoto?.let { src ->
        val target = Photos.billFile(home)
        if (Photos.save(src, target)) target.absolutePath else d.entry.billPhotoPath
    } ?: d.entry.billPhotoPath
    /** A picture was chosen and [kept] (what [photoPathOf] gave) is not it: it could not be copied in. */
    fun photoLost(d: EntryDraft, kept: String?): Boolean = d.billPhoto != null && (kept == null || kept == d.entry.billPhotoPath)
    /** The customer's signature with the entry it belongs to, once that entry has its number; false when it could not be kept. */
    fun keepSignature(entryId: Long, d: EntryDraft): Boolean {
        val picture = d.signature
        if (picture != null && (d.signatureChanged || d.entry.id == 0L)) return EntrySignatures.save(home, activeBusiness, entryId, picture)
        if (d.signatureChanged && picture == null) runCatching { EntrySignatures.delete(home, activeBusiness, entryId) }
        return true
    }
    /** The entry is saved and one of its pictures is not (22 Dec 2026: it was dropped in silence). */
    fun sayPictureLost(lost: Boolean) { if (lost) told = words.text(W.app_name) to words.text(W.picture_not_saved) }
    /** After an entry is written: the promised day kept only while money is owed (the phone's saveEntry rule). */
    suspend fun keepPromise(partyId: Long, d: EntryDraft, after: Double) {
        if (partyRow?.harvestPromise != null && !Money.isPositive(after)) dao.promiseKept(partyId)
        else if (d.dueTouched) dao.promiseDay(partyId, if (Money.isPositive(after)) d.due else null)
    }
    /** The one write of a new entry. Called inside [savingEntry]'s run only, so a second click finds it busy (RK-004). */
    suspend fun writeNew(d: EntryDraft) {
            val before = forParty?.balance ?: 0.0
            val lost = withContext(Dispatchers.IO) {
                // Ticked on the form: the money came with the goods, so its cash "I got" is written, paired — in the
                // sale's own transaction (3 Nov 2026 audit, M10: two steps left a sale without its payment if cut).
                val photo = photoPathOf(d)
                val entry = d.entry.copy(billPhotoPath = photo, createdBy = d.entry.createdBy ?: com.innovation313.roshankhata.data.Access.userName)
                val lines = d.items.map { linked(dao, it) ?: it }
                // Its ENTRY_ADDED row in the same transaction (21 Dec 2026 review, L3, BC-1576).
                val (id, gotId) = withPicture(photo.takeIf { it != d.entry.billPhotoPath }) { dao.insertEntryWithItemsAudited(entry, lines, d.paidNow) }
                val signed = keepSignature(id, d)
                val after = if (gotId != null) before else before + if (d.entry.isGiven) d.entry.amount else -d.entry.amount
                keepPromise(d.entry.partyId, d, after)
                !signed || photoLost(d, photo)
            }
            entryKeep.clear()
            entryWay = null
            if (!d.entry.isGiven) visits.paid = d.entry.partyId to Money.minor(before)
            reload++
            sayPictureLost(lost)
    }
    /** "Add anyway": the question goes at the click, the form stays until the entry is written. */
    fun saveNew(d: EntryDraft) {
        if (savingEntry.busy) return
        confirming = null
        savingEntry.run(scope) { writeNew(d) }
    }
    /** The entry on the thermal printer (Phase 9e): the receipt the customer holds, every goods line on it. */
    fun printReceipt(e: LedgerEntry, loaded: List<com.innovation313.roshankhata.data.EntryItem>) {
        scope.launch {
                        // The balance this entry left, not today's (25 Oct 2026, the audit): an old receipt or a part
                        // payment printed whatever the account stood at when the button was pressed.
                        val after = withContext(Dispatchers.IO) { runCatching { dao.balanceAfterEntry(e) }.getOrNull() }
                        // Every goods line goes on the receipt (25 Oct 2026, the audit: only the first one did).
                        val goodsLines = loaded.filter { !it.itemName.isNullOrBlank() }.map { i ->
                            ThermalReceipt.Line(
                                listOfNotNull(i.itemName, i.quantity?.let { q -> com.innovation313.roshankhata.ui.Calc.trim(q) + (com.innovation313.roshankhata.data.UnitWords.label(i.unit).let { u -> if (u.isEmpty()) "" else " $u" }) },
                                    i.rate?.let { r -> "@ " + Format.moneyLtr(r) }, words.text(W.bonus_tag).takeIf { i.isBonus }).joinToString("  "), 20f
                            )
                        }
                        receipt = ThermalReceipt.Job(listOfNotNull(
                            ThermalReceipt.Line(shopName() ?: words.text(W.app_name), 26f, bold = true, centre = true),
                            ThermalReceipt.Line(Format.dateTime(e.timestamp) + "  " + e.entryNumber, 18f, centre = true),
                            ThermalReceipt.Line(""),
                            ThermalReceipt.Line(Format.name(forParty?.name.orEmpty()), 24f, bold = true),
                            forParty?.phone?.let { ThermalReceipt.Line(Format.ltr(it), 18f) },
                            // Who gave whom, by name, as the receipt card says it (ReceiptBalance, 4 Nov 2026).
                            ThermalReceipt.Line(com.innovation313.roshankhata.data.ReceiptBalance.title(words, e.isGiven), 18f, centre = true),
                            ThermalReceipt.Line(com.innovation313.roshankhata.data.ReceiptBalance.way(words, e.isGiven, shopName() ?: words.text(W.app_name), forParty?.name.orEmpty()), 22f),
                            ThermalReceipt.Line(Format.money(e.amount), 34f, bold = true, centre = true)
                        ) + goodsLines + listOfNotNull(
                            e.note?.takeIf { it.isNotBlank() }?.let { ThermalReceipt.Line(it, 18f) },
                            // How it was paid and the payment's reference, as the receipt card says them (29 Oct 2026).
                            com.innovation313.roshankhata.data.PaymentMethod.said(words, e.paymentMethod, e.paymentRef)?.let { ThermalReceipt.Line(it, 18f) },
                            ThermalReceipt.Line(""),
                            // The customer reads this: his side in his own words, never a bare figure (ReceiptBalance).
                            after?.let { b ->
                                ThermalReceipt.Line(words.text(W.balance_label) + ": " + com.innovation313.roshankhata.data.ReceiptBalance.named(words, b, shopName() ?: words.text(W.app_name), forParty?.name.orEmpty()), 22f, bold = true)
                            },
                            ThermalReceipt.Line(words.text(W.app_name), 16f, centre = true)
                        ))
        }
    }
    if (way != null && forParty != null && formReady) {
        // Not while it is being written: if that write then fails, the typing is still here (R6a-33).
        val closeNew = { if (!savingEntry.busy) entryWay = null }
        AppDialog(
            onCloseRequest = closeNew,
            onPreviewKeyEvent = escCloses(closeNew),
            title = word(if (way) W.you_gave else W.you_got),
            state = rememberDialogState(width = fitW(600.dp), height = fitH(800.dp))
        ) {
            Box(Modifier.fillMaxSize().background(LocalRoshanColors.current.surface)) {
                EntryEditor(
                    partyId = forParty.id, partyName = forParty.name, isGiven = way,
                    existing = null, startAmount = entryAmount, startTime = entryTime, startNote = entryNote,
                    isCustomer = forParty.isCustomer, dao = dao, promise = partyRow?.harvestPromise, tier = partyRow?.priceTier,
                    busy = savingEntry.busy, keep = entryKeep,
                    onSave = { d ->
                        savingEntry.run(scope) {
                            val e = d.entry
                            val dayStart = com.innovation313.roshankhata.data.Payroll.dayOf(e.timestamp)
                            val (twin, party) = withContext(Dispatchers.IO) {
                                dao.sameDayTwin(e.partyId, e.amount, e.isGiven, dayStart, com.innovation313.roshankhata.data.DaySpans.calendarDay(e.timestamp).second - 1) to dao.getParty(e.partyId)
                            }
                            val limit = party?.creditLimit
                            // What it does to the balance: nothing for a sale paid now, its cash "I got" is written with it (M21).
                            val moved = com.innovation313.roshankhata.data.EntryEffect.onBalance(e.amount, e.isGiven, d.paidNow, e.rateType)
                            val projected = forParty.balance + moved
                            val overLimit = com.innovation313.roshankhata.data.CreditLimit.asks(moved, projected, limit)
                            val warnings = listOfNotNull(
                                twin?.let {
                                    words.text(W.twin_entry_body, Format.moneyLtr(it.amount), words.text(if (e.isGiven) W.i_gave else W.i_got), Format.dateTime(it.timestamp))
                                },
                                if (overLimit && limit != null)
                                    words.text(if (Money.isNegative(forParty.balance)) W.limit_warning_message_credit else W.limit_warning_message, Format.isolate(forParty.name), Format.moneyLtr(kotlin.math.abs(forParty.balance)), Format.moneyLtr(e.amount), Format.moneyLtr(projected), Format.moneyLtr(limit))
                                else null
                            )
                            if (warnings.isEmpty()) writeNew(d) else {
                                confirmTitle = if (twin != null) W.twin_entry_title else W.limit_warning_title
                                confirming = EntryQuestion(d, warnings.joinToString("\n\n"), overLimit)
                            }
                        }
                    },
                    onCancel = closeNew
                )
            }
        }
    }
    confirming?.let { q ->
        // The app's question (Marhala 4, part 6b: the entry flow's dialogs were Material's).
        // Credit past the limit is a manager's yes, as on the phone and on both counters (RK-080); without it the question stays.
        AskDialog(word(confirmTitle), q.text, word(W.twin_entry_add), onConfirm = {
            entryGate(q.overLimit)?.let { p -> Gates.need(p) { saveNew(q.draft) } } ?: saveNew(q.draft)
        }, onDismiss = { confirming = null }, height = 360)
    }
    editing?.let { e ->
        var items by remember(e.id) { mutableStateOf<List<com.innovation313.roshankhata.data.EntryItem>?>(null) }
        // The signature kept with this entry on this computer, read with its goods.
        var signed by remember(e.id) { mutableStateOf<java.awt.image.BufferedImage?>(null) }
        // Which record wrote this entry, if any (21 Oct 2026): a bill's, a plan's, a cheque's or a
        // ticket's entry is changed there, so the two never disagree. "" = its own entry.
        var owner by remember(e.id) { mutableStateOf<String?>(null) }
        LaunchedEffect(e.id) {
            // Not known is not "its own": a bill's entry opened for editing (R6a-30). Not readable just now: said, and not opened.
            owner = withContext(Dispatchers.IO) { runCatching { dao.entryOwner(e.id).orEmpty() } }.getOrElse {
                DeskKit.note("Entry's owner", it); editing = null; told = words.text(W.edit) to words.text(W.read_failed); return@LaunchedEffect
            }
            items = entryKeep.forForm(e.partyId, e.isGiven, e.id)?.takeIf { it.row != null }?.rowItems
                ?: withContext(Dispatchers.IO) { dao.itemsOfEntry(e.id).sortedWith(compareBy({ it.lineNo }, { it.id })) }
            signed = withContext(Dispatchers.IO) { EntrySignatures.load(home, activeBusiness, e.id) }
        }
        val loaded = items
        val by = owner
        if (by != null && by.isNotEmpty()) TellDialog(word(W.entry_linked_title), word(com.innovation313.roshankhata.data.EntryOwner.wordFor(by)), { editing = null })
        else if (loaded != null && by != null && (formReady || forParty?.id != e.partyId)) AppDialog(
            onCloseRequest = { if (!savingEntry.busy) editing = null },
            onPreviewKeyEvent = escCloses { if (!savingEntry.busy) editing = null },
            title = word(W.edit),
            state = rememberDialogState(width = fitW(600.dp), height = fitH(800.dp))
        ) {
            Box(Modifier.fillMaxSize().background(LocalRoshanColors.current.surface)) {
                EntryEditor(
                    partyId = e.partyId, partyName = forParty?.name.orEmpty(), isGiven = e.isGiven,
                    existing = e, existingItems = loaded,
                    isCustomer = parties.firstOrNull { it.id == e.partyId }?.isCustomer ?: true, dao = dao, promise = partyRow?.harvestPromise, tier = partyRow?.priceTier,
                    signature = signed,
                    busy = savingEntry.busy, keep = entryKeep,
                    onSave = { d -> Gates.edit {
                        savingEntry.run(scope) {
                            var lost = false
                            val written = withContext(Dispatchers.IO) { runCatching {
                                // The phone's edit: the entry and its whole list of goods, all or nothing (every line is on the
                                // form since Marhala 4, part 6).
                                // The edit and its row in Who did what are one transaction (21 Dec 2026 review, L3, BC-1576).
                                val photo = photoPathOf(d)
                                // Onto the entry as it is now: only what this form changed (BC-3302).
                                withPicture(photo.takeIf { it != d.entry.billPhotoPath }) {
                                    dao.editEntryAudited(e, loaded, d.entry.copy(billPhotoPath = photo), d.items.map { linked(dao, it) ?: it })
                                }
                                lost = !keepSignature(e.id, d) || photoLost(d, photo)
                                if (d.dueTouched) keepPromise(e.partyId, d, dao.liveBalance(e.partyId))
                                // Half of a cash sale whose amount changed: its other half is asked about (3 Nov 2026 audit, M13).
                                if (Money.isZero(d.entry.amount - e.amount)) null
                                else runCatching { dao.pairToFollow(e, e.amount) }.getOrNull()?.let { PairEdit(it, e.amount, d.entry.amount) }
                            } }
                            written.exceptionOrNull()?.let { x ->
                                // Deleted or changed on the other device meanwhile: the form stays, and it is said which (R6a-12).
                                if (x !is com.innovation313.roshankhata.data.EditRefused) throw x
                                told = words.text(W.edit) to failText(words, x)
                                reload++
                                return@run
                            }
                            val follow = written.getOrNull()
                            entryKeep.clear()
                            editing = null
                            reload++
                            pairEdit = follow
                            sayPictureLost(lost)
                        }
                    } },
                    onCancel = { if (!savingEntry.busy) editing = null },
                    onDelete = { Gates.edit { deleting = e; editing = null } },
                    onPrint = { printReceipt(e, loaded) }
                )
            }
        }
    }
    viewing?.let { v ->
        EntryReceiptDialog(
            dao = dao, entryId = v.id, partyName = forParty?.name.orEmpty(), home = home, businessId = activeBusiness, reload = reload,
            onClose = { viewing = null },
            onEdit = { e -> viewing = null; editing = e },
            onDelete = { e -> Gates.edit { viewing = null; deleting = e } },
            onPrint = { e, items -> printReceipt(e, items) },
            onInvoice = { e, id ->
                // The invoice made from this sale opens on its page; else a new one starts from the sale (the phone's way).
                if (id != null) { viewing = null; invoiceToOpen = id; section = Section.INVOICES }
                else scope.launch { invoiceFrom = e to withContext(Dispatchers.IO) { dao.itemsOfEntry(e.id).let { it to com.innovation313.roshankhata.data.EntryInvoice.batches(dao, e, it) } } }
            },
            onChanged = { reload++ },
            isCustomer = partyRow?.isCustomer ?: forParty?.isCustomer ?: true,
            shop = shopName(),
            // Goods sent back to a supplier as a debit note (29 Oct 2026): the entry drawn in the shop's design, never saved.
            onDebitNote = { e, items ->
                scope.launch {
                    val made = withContext(Dispatchers.IO) {
                        runCatching {
                            NoteSheets.debitNote(dao, e, items, com.innovation313.roshankhata.desktop.invoice.Context(words, settings, images, rtl)) { inv, lines ->
                                InvoicePrint(words, rtl, shop ?: words.text(W.app_name), settings.businessAddress(), inv, lines)
                            }
                        }
                    }
                    made.getOrNull()?.let { (sheet, number) -> StatementPrint.show(sheet, number) }
                }
            }
        )
    }
    invoiceFrom?.let { (e, sold) ->
        val (items, batches) = sold
        val party = forParty
        val goods = remember(e, items) { com.innovation313.roshankhata.data.EntryInvoice.rows(e, items, batches) }
        val rounding = word(W.invoice_rounding_note)
        val closeFrom = { if (!savingEntry.busy) invoiceFrom = null }
        AppDialog(onCloseRequest = closeFrom, onPreviewKeyEvent = escCloses(closeFrom), title = word(W.add_invoice), state = rememberDialogState(width = fitW(1100.dp), height = fitH(900.dp))) {
            Box(Modifier.fillMaxSize()) {
                InvoiceForm(
                    parties = parties,
                    // A khata sale as a NEW invoice (the phone's EntryInvoice): the customer, the day and the goods,
                    // every field still the owner's until Save; the invoice remembers the sale it came from.
                    // It comes to what the sale came to: the agreed discount, or an added line (BC-3054).
                    start = com.innovation313.roshankhata.data.EntryInvoice.agreed(
                        com.innovation313.roshankhata.data.Invoice(customerName = party?.name.orEmpty(), customerPhone = party?.phone, invoiceDate = e.timestamp, sourceEntryId = e.id),
                        e, items, goods, rounding
                    ),
                    startLines = goods,
                    preview = { inv, lines -> com.innovation313.roshankhata.desktop.invoice.InvoiceDesigns.pages(com.innovation313.roshankhata.desktop.invoice.Context(words, settings, images, rtl), inv, lines)?.picture(0, 3f) },
                    fields = invoiceFields,
                    products = rememberProductShelf(dao),
                    busy = savingEntry.busy,
                    onSave = { inv, lines ->
                        // The form goes only once the invoice is written: a failed save keeps what was typed.
                        savingEntry.run(scope) {
                            val id = withContext(Dispatchers.IO) { dao.saveInvoiceWithItems(inv, lines) }
                            invoiceFrom = null
                            viewing = null
                            invoiceToOpen = id
                            section = Section.INVOICES
                        }
                    },
                    onCancel = closeFrom
                )
            }
        }
    }
    deleting?.let { e ->
        AskDialog(
            word(W.delete_entry_title), word(W.delete_entry_confirm), word(W.delete), danger = true,
            onConfirm = {
                deleting = null
                scope.launch {
                    // Half of a cash sale: ask about the other half, as the phone does.
                    val pair = withContext(Dispatchers.IO) {
                        e.pairedEntryId?.let { dao.getEntry(it) }?.takeIf { !it.isDeleted }
                    }
                    if (pair != null) {
                        halves = e to pair
                    } else {
                        // The bin and its row in Who did what in one transaction (21 Dec 2026 review, L3, BC-1576).
                        withContext(Dispatchers.IO) { dao.deleteEntryAudited(e.id, e.amount) }
                        reload++
                    }
                }
            },
            onDismiss = { deleting = null }
        )
    }
    pairEdit?.let { p ->
        fun answer(both: Boolean) {
            pairEdit = null
            if (!both) return
            scope.launch {
                // One transaction with its audit row; nothing if the half changed meanwhile (3 Nov 2026 audit, M13).
                // A write that fails is said by the save scope (BC-3100): swallowed, the other half kept the old amount unsaid.
                val changed = withContext(Dispatchers.IO) { dao.setPairAmount(p.pair.id, p.pair.pairedEntryId ?: 0L, p.now) }
                // The other half was deleted or parted meanwhile: he would owe the difference, so it is said (R6a-14, BC-3304).
                if (!changed) told = words.text(W.edit_pair_title) to words.text(W.edit_refused_changed)
                reload++
            }
        }
        AppDialog(onCloseRequest = { pairEdit = null }, title = word(W.edit_pair_title), state = rememberDialogState(width = fitW(520.dp), height = fitH(320.dp))) {
            DialogFrame(word(W.edit_pair_title), onClose = { pairEdit = null }, footer = {
                FluentButton(word(W.delete_pair_one), { answer(both = false) }, kind = ButtonKind.STANDARD)
                FluentButton(word(W.edit_pair_both), { answer(both = true) }, kind = ButtonKind.ACCENT)
            }) {
                Text(
                    word(W.edit_pair_message, p.pair.entryNumber, Format.moneyLtr(p.was), Format.moneyLtr(p.now)),
                    color = c.ink, fontSize = 14.sp
                )
            }
        }
    }
    halves?.let { (e, pair) ->
        fun deleteHalves(both: Boolean) {
            halves = null
            scope.launch {
                // One transaction, the pair and the audit rows with it (3 Nov 2026 audit, M13).
                withContext(Dispatchers.IO) { dao.deleteEntryAudited(e.id, e.amount, pair.id.takeIf { both }) }
                reload++
            }
        }
        AppDialog(onCloseRequest = { halves = null }, title = word(W.delete_pair_title), state = rememberDialogState(width = fitW(520.dp), height = fitH(300.dp))) {
            DialogFrame(word(W.delete_pair_title), onClose = { halves = null }, footer = {
                CancelButton({ halves = null }, kind = ButtonKind.STANDARD)
                FluentButton(word(W.delete_pair_one), { deleteHalves(both = false) }, kind = ButtonKind.STANDARD)
                FluentButton(word(W.delete_pair_both), { deleteHalves(both = true) }, kind = ButtonKind.DANGER)
            }) {
                Text(word(W.delete_pair_message, pair.entryNumber), color = c.ink, fontSize = 14.sp)
            }
        }
    }
    if (deletingMany) {
        val gone = parties.filter { it.id in chosenIds }
        val owing = gone.filter { !Money.isZero(it.balance) }
        AskDialog(
            plural(WP.delete_parties_title, gone.size, gone.size),
            plural(WP.delete_parties_confirm, gone.size, gone.size) + if (owing.isEmpty()) "" else "\n\n" + plural(
                WP.delete_parties_owing, owing.size, owing.size,
                PartyTotals.of(owing.map { it.balance }).let { Format.moneyLtr(it.get) },
                PartyTotals.of(owing.map { it.balance }).let { Format.moneyLtr(it.give) }
            ),
            word(W.move_selected_to_bin, gone.size), danger = true, height = if (owing.isEmpty()) 280 else 340,
            onDismiss = { deletingMany = false },
            onConfirm = {
                        deletingMany = false
                        scope.launch {
                            // The phone's bulk delete: every one and their entries, one timestamp, one transaction.
                            // A customer with posted counter tickets stays, and is named (22 Oct 2026, the review).
                            val kept = withContext(Dispatchers.IO) { dao.softDeleteParties(gone.map { it.id }) }
                            if (selected?.let { it in chosenIds && it !in kept } == true) selected = null
                            chosenIds = emptySet(); selecting = false
                            if (kept.isNotEmpty()) told = words.text(W.entry_linked_title) to
                                words.text(W.party_has_tickets, gone.filter { it.id in kept }.joinToString(", ") { com.innovation313.roshankhata.ui.Format.isolate(it.name) })
                            // Said where they went, as the phone says it (Marhala 4: the list just changed in silence).
                            else told = words.text(W.recycle_bin) to words.text(W.moved_to_bin)
                            reload++
                        }
            }
        )
    }
    deletingParty?.let { p ->
        AskDialog(
            word(W.delete_party_title), word(W.delete_party_confirm, Format.isolate(p.name)), word(W.delete), danger = true,
            onDismiss = { deletingParty = null },
            onConfirm = {
                        deletingParty = null
                        scope.launch {
                            // The phone's delete: the customer and their entries, one timestamp, one transaction.
                            val kept = withContext(Dispatchers.IO) { dao.softDeleteParties(listOf(p.id)) }
                            if (kept.isNotEmpty()) told = words.text(W.entry_linked_title) to
                                words.text(W.party_has_tickets, com.innovation313.roshankhata.ui.Format.isolate(p.name))
                            else selected = null
                            reload++
                        }
            }
        )
    }
    carry?.let { amount ->
        val close = { carry = null }
        val title = word(W.calc_add_to_khata)
        AppDialog(onCloseRequest = close, onPreviewKeyEvent = escCloses(close), title = title, state = rememberDialogState(width = fitW(520.dp), height = fitH(520.dp))) {
            // The phone opens the form on "you gave"; here the owner says which, as Home's two buttons do.
            fun open(gave: Boolean) {
                val id = pickedFor ?: return
                carry = null
                selected = id
                section = Section.KHATA
                entryAmount = amount
                entryWay = gave
            }
            DialogFrame(title, subtitle = Format.money(amount), onClose = close, footer = {
                CancelButton(close, kind = ButtonKind.STANDARD)
                FluentButton(word(W.you_got), { open(false) }, kind = ButtonKind.STANDARD, enabled = pickedFor != null)
                FluentButton(word(W.you_gave), { open(true) }, kind = ButtonKind.ACCENT, enabled = pickedFor != null)
            }) {
                PartyPicker(parties, pickedFor, { pickedFor = it }, word(W.customer) + " / " + word(W.supplier), word(W.search_parties), Modifier.fillMaxWidth(), focusFirst = true)
            }
        }
    }
    picking?.let { pick ->
        val close = { picking = null }
        val title = word(pick.word)
        AppDialog(onCloseRequest = close, onPreviewKeyEvent = escCloses(close), title = title, state = rememberDialogState(width = fitW(520.dp), height = fitH(520.dp))) {
            DialogFrame(title, onClose = close, footer = {
                CancelButton(close, kind = ButtonKind.STANDARD)
                FluentButton(title, {
                    val id = pickedFor
                    if (id != null) {
                        picking = null
                        selected = id
                        when (pick) {
                            HomePick.GAVE -> { section = Section.KHATA; entryWay = true }
                            HomePick.GOT -> { section = Section.KHATA; entryWay = false }
                            HomePick.STATEMENT -> parties.firstOrNull { it.id == id }?.let { askStatement(it) }
                        }
                    }
                }, kind = ButtonKind.ACCENT, enabled = pickedFor != null)
            }) {
                PartyPicker(parties, pickedFor, { pickedFor = it }, word(W.customer) + " / " + word(W.supplier), word(W.search_parties), Modifier.fillMaxWidth(), focusFirst = true)
            }
        }
    }
    if (liveAsk) OverrideDialog(dao, word(W.live_needs_owner), ownerOnly = true, onClose = { liveAsk = false }) { liveSync = true }
    // The window can also give this book to a new phone: written as a backup is, on this computer's own disk (LiveGive).
    if (liveSync) LiveSyncDialog(db, onClose = { liveSync = false }, export = { f ->
        withContext(Dispatchers.IO) {
            f.bufferedWriter(Charsets.UTF_8).use { BackupCodec.exportTo(db.khataDao(), settings.businessName(), BackupCodec.profileToJson(settings), it) }
        }
    })
    // A live pairing just finished in this book (here or as a new business): every page reads again.
    LaunchedEffect(Unit) { LiveDesk.joined.drop(1).collect { bookIsNew() } }
    if (phoneSync) {
        // The phone may also take this computer's book (Backup → Take the computer's book): the
        // same text a backup file holds, made fresh when asked.
        // L57 (8 Nov 2026): written onto this computer's own disk and streamed to the phone, never whole in memory.
        val giveBookFile: () -> File? = {
            runCatching {
                val dir = File(home, "to-phone").apply { mkdirs() }
                // L152 (8 Nov 2026): a copy a killed app left behind is a whole book on disk; none older than an hour stays.
                dir.listFiles { x -> x.name.startsWith("rk-pull-") && x.name.endsWith(".part") && System.currentTimeMillis() - x.lastModified() > 3_600_000L }
                    ?.forEach { runCatching { it.delete() } }
                val f = File.createTempFile("rk-pull-", ".part", dir)
                try {
                    // secrets = false (8 Nov 2026, M30): the first device to scan this QR gets the book, so it gets no PIN hashes,
                    // server passes or Waris keys; the phone keeps its own.
                    // D14: locked with the owner's password like any file that leaves the computer; one that cannot be
                    // locked (an unreadable password, none set) gives nothing — never an open book instead.
                    val seal = when (val plan = DeskBackupPassword.plan(com.innovation313.roshankhata.data.BackupProtection.Way.FOR_PHONE)) {
                        com.innovation313.roshankhata.data.BackupProtection.Plan.Plain -> null
                        com.innovation313.roshankhata.data.BackupProtection.Plan.NeedFirstPassword -> error("backup password needed")
                        is com.innovation313.roshankhata.data.BackupProtection.Plan.Unavailable -> error("backup password unavailable")
                        is com.innovation313.roshankhata.data.BackupProtection.Plan.Seal -> plan
                    }
                    com.innovation313.roshankhata.data.BackupSeal.writer(f.outputStream(), seal?.password, hint = seal?.hint).use { out ->
                        kotlinx.coroutines.runBlocking { BackupCodec.exportTo(dao, settings.businessName(), BackupCodec.profileToJson(settings), out, secrets = false) }
                    }
                    f
                } catch (e: Throwable) { f.delete(); throw e }
            }.getOrNull()
        }
        PhoneSyncDialog(words, home, onClose = { phoneSync = false }, giveFile = giveBookFile) { file ->
            phoneSync = false
            // The same confirmation as a backup file chosen by hand: nothing is replaced before the owner's yes.
            scope.launch {
                // A locked backup asks its password (17 Nov 2026, readBackup); a plain one reads as before.
                val (result, data) = readBackup(file)
                picked = when {
                    result is BackupCodec.ImportResult.Ok && data != null -> Picked.Ready(file, data, result)
                    result is BackupCodec.ImportResult.Failed -> Picked.Refused(reasonOf(result, words))
                    else -> Picked.Refused(words.text(W.backup_err_unreadable))
                }
                // A book that could not be read has no question to wait for (R41).
                if (picked !is Picked.Ready) PhoneSync.forgetIncoming(home, file)
            }
        }
    }
    if (bin) {
        AppDialog(
            onCloseRequest = { bin = false },
            onPreviewKeyEvent = escCloses { bin = false },
            title = word(W.recycle_bin),
            state = rememberDialogState(width = fitW(560.dp), height = fitH(640.dp))
        ) {
            val binParties by remember(reload) { dao.observeDeletedParties() }.collectAsState(emptyList())
            val binEntries by remember(reload) { dao.observeDeletedEntries() }.collectAsState(emptyList())
            // The five newer kinds (cashbook, cheques, bills, documents, schemes) are on a second tab (8 Nov 2026, point 20).
            var binTab by remember { mutableStateOf(0) }
            // Their 30 days start the first time the bin lists them (the phone's binKindsDue), so nothing never seen is swept.
            LaunchedEffect(Unit) {
                withContext(Dispatchers.IO) {
                    val key = "bin_kinds_since_b$activeBusiness"
                    if (appPrefs.prop(key) == null) appPrefs.setProp(key, System.currentTimeMillis().toString())
                }
            }
            Column(Modifier.fillMaxSize()) {
            PillRow(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                FluentPill(word(W.nav_khata), binTab == 0) { binTab = 0 }
                FluentPill(listOf(W.cashbook, W.cheques, W.supplier_bills, W.documents_title, W.schemes_title).map { words.text(it) }.dotted(), binTab == 1) { binTab = 1 }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
            if (binTab == 1) OtherBinKinds(
                dao, reload, onChanged = { reload++ },
                askPurge = { text, go -> purging = Pair(text, go) },
                onTell = { t, m -> told = t to m }
            ) else
            RecycleBinScreen(
                parties = binParties,
                entries = binEntries,
                partyName = { id -> parties.firstOrNull { it.id == id }?.name.orEmpty() },
                onRestoreParty = { p ->
                    scope.launch {
                        // The phone's restore: the customer and the entries binned with them, written in Who did what
                        // in the same transaction (17 Nov 2026, BC-222: the computer's Khata bin wrote nothing).
                        // False: it was restored or removed meanwhile, and the bin says so (22 Dec 2026, RK-192).
                        val back = withContext(Dispatchers.IO) {
                            dao.restoreFromBin(com.innovation313.roshankhata.data.BinTable.PARTIES, p.id, p.deletedAt)
                        }
                        if (!back) told = words.text(W.restore) to words.text(W.bin_restore_gone)
                        reload++
                    }
                },
                onRestoreEntry = { e ->
                    scope.launch {
                        // A cash sale's binned other half comes back with it, as on the phone (3 Nov 2026 audit, M13).
                        val back = withContext(Dispatchers.IO) { dao.restoreFromBin(com.innovation313.roshankhata.data.BinTable.ENTRIES, e.id) }
                        if (!back) told = words.text(W.restore) to words.text(W.bin_restore_gone)
                        reload++
                    }
                },
                onPurgeParty = { p ->
                    // The money first, as on the phone (25 Oct 2026, the audit): a customer who still owes,
                    // or is owed, is never deleted forever without the figure in front of the owner.
                    scope.launch {
                        val bal = withContext(Dispatchers.IO) { runCatching { dao.binnedPartyBalance(p.id) }.getOrNull() }
                        val ask = words.text(W.delete_party_forever_confirm, Format.isolate(p.name))
                        val money = bal?.takeIf { Money.isNotZero(it) }?.let { b ->
                            "\n\n" + words.text(if (Money.isPositive(b)) W.bin_party_owed_to_me else W.bin_party_i_owe, Format.moneyLtr(b))
                        }.orEmpty()
                        // The second question names the account, its balance and its entries, read again here (D54).
                        val count = withContext(Dispatchers.IO) { runCatching { dao.binnedPartyEntryCount(p.id) }.getOrNull() }
                        purgeSecond = words.text(W.bin_account_forever_second, Format.isolate(p.name), binAccountFigures(words, bal ?: 0.0, count ?: 0))
                        purging = Pair(ask + money, suspend {
                            if (dao.purgeFromBin(com.innovation313.roshankhata.data.BinTable.PARTIES, p.id)) null else words.text(W.bin_party_kept)
                        })
                    }
                },
                onPurgeEntry = { e -> purging = Pair(words.text(W.delete_entry_forever_confirm, e.entryNumber), suspend { dao.purgeFromBin(com.innovation313.roshankhata.data.BinTable.ENTRIES, e.id); null }) },
                onEmpty = {
                    // Accounts in the bin go too, so the second question names each with its balance and entries (D54);
                    // a bin that cannot be read is not emptied on a guess.
                    scope.launch {
                        val accounts = withContext(Dispatchers.IO) {
                            runCatching {
                                dao.observeDeletedParties().first().map { a ->
                                    Format.name(a.name) dot binAccountFigures(words, dao.binnedPartyBalance(a.id), dao.binnedPartyEntryCount(a.id))
                                }
                            }.getOrNull()
                        }
                        if (accounts == null) { told = words.text(W.empty_bin) to words.text(W.bin_read_failed); return@launch }
                        purgeSecond = accounts.takeIf { it.isNotEmpty() }?.let { words.text(W.empty_bin_accounts_second) + "\n\n" + it.joinToString("\n") }
                        purging = Pair(words.text(W.empty_bin_confirm), suspend {
                            // Entries binned on their own first; a binned customer's go with him (the cascade). One rule
                            // with the phone, written as BIN_EMPTIED in the same transaction (KhataDao.emptyBin).
                            dao.emptyBin().takeIf { it > 0 }?.let { words.text(W.bin_emptied_kept, it) }
                        })
                    }
                }
            )
            }
            }
            // What the other businesses' books point at, so a purge here never takes one of their pictures (the bills
            // folder is every business's); null when one of them cannot be read — then no picture is removed.
            val runPurge: (suspend () -> String?) -> Unit = { go ->
                scope.launch {
                    // A failure says what went wrong (it said "backup failed" for a delete). The pictures the
                    // purge leaves with no row go too, unless another business's book points at them.
                    val said = withContext(Dispatchers.IO) {
                        runCatching { EntrySignatures.purging(dao, home, activeBusiness) { Photos.purgingOrphans(dao, home, { picturesOfOtherBooks(businesses, activeBusiness) }) { go() } } }.getOrElse { failText(words, it) }
                    }
                    reload++
                    if (said != null) told = words.text(W.delete_forever) to said
                }
            }
            purging?.let { (text, go) ->
                AskDialog(
                    word(W.delete_forever), text, word(W.delete_forever), danger = true, height = 300,
                    requireWord = word(W.erase_all_keyword),
                    onDismiss = { purging = null; purgeSecond = null },
                    onConfirm = {
                        val second = purgeSecond
                        purging = null; purgeSecond = null
                        // An account (or a bin holding accounts) is asked again before anything goes (D54).
                        if (second != null) purgeAgain = Pair(second, go) else runPurge(go)
                    }
                )
            }
            purgeAgain?.let { (text, go) ->
                AskDialog(
                    word(W.bin_account_forever_title), text, word(W.delete_forever), danger = true, height = 340,
                    onDismiss = { purgeAgain = null },
                    onConfirm = { purgeAgain = null; runPurge(go) }
                )
            }
        }
    }
    if (addParty || editingParty != null) {
        val existing = editingParty
        // A changed type asks once what was given to him before (BC-2904), over the form, which waits.
        var askingType by remember { mutableStateOf<TypeQuestion?>(null) }
        suspend fun saveParty(p: Party, answer: com.innovation313.roshankhata.data.TypeAnswer) {
            // An edit writes only what this form changed onto the row as it is now, and a customer made a supplier
            // (or back) goes through the one rule that keeps closed days' cash as it was (editParty, RK-053, RK-078).
            val id = withContext(Dispatchers.IO) {
                if (existing == null) dao.insertPartyAudited(p)
                // The old face goes only once the row names the new one, and the new one if it never does (BC-3424).
                else p.id.takeIf {
                    Photos.withFace(dao, home, { picturesOfOtherBooks(businesses, activeBusiness) }, existing.photoPath, p.photoPath) { dao.editParty(existing, p, answer = answer) }
                }
            }
            addParty = false; editingParty = null
            reload++
            // Deleted on another device while the form was open: there is no row to write.
            if (id == null) { told = words.text(W.edit_party) to words.text(W.save_failed_not_saved); return }
            selected = id
            section = Section.KHATA
        }
        AppDialog(
            onCloseRequest = { addParty = false; editingParty = null },
            onPreviewKeyEvent = escCloses { addParty = false; editingParty = null },
            title = word(if (existing == null) W.add_party else W.edit_party),
            state = rememberDialogState(width = fitW(500.dp), height = fitH(680.dp))
        ) {
            Box(Modifier.fillMaxSize().background(LocalRoshanColors.current.surface)) {
                PartyForm(
                    existing = existing,
                    book = parties,
                    busy = savingParty.busy || askingType != null,
                    onSave = { p ->
                        savingParty.run(scope) {
                            val ask = withContext(Dispatchers.IO) { TypeQuestion.of(dao, existing, p) }
                            if (ask != null) askingType = ask else saveParty(p, com.innovation313.roshankhata.data.TypeAnswer.KEEP)
                        }
                    },
                    onCancel = { addParty = false; editingParty = null },
                    home = home,
                    businessId = activeBusiness
                )
            }
        }
        askingType?.let { ask -> TypeQuestionDialog(ask) { answer -> askingType = null; savingParty.run(scope) { saveParty(ask.after, answer) } } }
    }
    if (reporting) ReportProblemDialog(words, home, { dao.totalEntryCount() }) { reporting = false }
    // A cash sale whose receipt is not printed still puts money in the drawer (R6a-32; the phone opens it with the sale).
    fun drawerOnly(job: ThermalReceipt.Job, name: String? = ThermalReceipt.lastPrinter) {
        if (printer.drawer && name != null && job.takeDrawer()) scope.launch(Dispatchers.IO) { ThermalReceipt.openDrawer(name, printer) }
    }
    // The counter's own receipt went: said on its page in a line, no window. A "Printed" window after every sale took the next
    // customer's first scan, its Enter pressed OK, and that item was not on the bill (R6a-18, BC-3309).
    fun sayPrinted(job: ThermalReceipt.Job, ok: Boolean) {
        if (ok && job.direct) counterPrinted++ else told = words.text(W.print_receipt) to words.text(if (ok) W.print_done else W.print_failed)
    }
    receipt?.let { job ->
        val lines = job.lines
        // The receipt as a picture too (the phone's EntryDetail share), for WhatsApp or a folder.
        val savePicture = {
            receipt = null
            drawerOnly(job)
            val file = saveAs(words.text(W.receipt_save_picture), "RoshanKhata_Receipt", "png", folder = "Pictures")
            if (file != null) {
                scope.launch {
                    val saved = withContext(Dispatchers.IO) {
                        runCatching {
                            val picture = ThermalReceipt.image(lines, rtl, printer.width, receiptLogo().takeIf { printer.logo })
                            writeWhole(file) { check(javax.imageio.ImageIO.write(picture, "png", it)) { "no PNG writer" } }
                        }
                    }
                    told = words.text(W.print_receipt) to saved.fold({ words.text(W.report_saved_to, file.absolutePath) }, { failText(words, it) })
                }
            }
        }
        // Windows' printer list, read off the window's thread: an offline network printer holds the answer for seconds.
        val printers by androidx.compose.runtime.produceState<List<String>?>(null, job) {
            value = withContext(Dispatchers.IO) { runCatching { ThermalReceipt.printers() }.getOrDefault(emptyList()) }
        }
        val names = printers
        if (names == null) {
            // Said only when it takes a while, so an ordinary printer's list does not flash a note first.
            var slow by remember(job) { mutableStateOf(false) }
            LaunchedEffect(job) { kotlinx.coroutines.delay(500); slow = true }
            if (slow && !job.direct) TellDialog(word(W.print_receipt), word(W.loading_quiet), { receipt = null })
            return@let
        }
        fun printOn(name: String, sure: Boolean = false) {
            receipt = null
            scope.launch {
                // A printer Windows knows to be off or out of paper keeps the job and prints it hours later: asked first.
                val state = if (sure) null else withContext(Dispatchers.IO) { ThermalReceipt.state(name) }
                if (state != null) { printerTrouble = Triple(job, name, ThermalReceipt.troubleWords(words, state)); return@launch }
                val ok = withContext(Dispatchers.IO) { ThermalReceipt.send(name, ThermalReceipt.bytes(lines, rtl, printer, receiptLogo(), cash = job.takeDrawer())) }
                if (ok) ThermalReceipt.lastPrinter = name
                sayPrinted(job, ok)
            }
        }
        // A counter ticket goes to the printer used last, without asking, while Windows still has it.
        val auto = if (job.direct) ThermalReceipt.lastPrinter?.takeIf { it in names } else null
        if (auto != null) LaunchedEffect(job) { printOn(auto) }
        else PrinterChoiceDialog(names, onCancel = { receipt = null; drawerOnly(job) }, onSavePicture = savePicture) { name -> printOn(name) }
    }
    printerTrouble?.let { (job, name, why) ->
        AskDialog(
            title = word(W.print_receipt), subtitle = name, text = why, confirm = word(W.printer_anyway),
            onConfirm = {
                printerTrouble = null
                scope.launch {
                    val ok = withContext(Dispatchers.IO) { ThermalReceipt.send(name, ThermalReceipt.bytes(job.lines, rtl, printer, receiptLogo(), cash = job.takeDrawer())) }
                    if (ok) ThermalReceipt.lastPrinter = name
                    sayPrinted(job, ok)
                }
            },
            onDismiss = {
                printerTrouble = null
                // The money still goes in the drawer: a printer with no paper can still open it.
                drawerOnly(job, name)
            }
        )
    }
    if (importReading != null) TellDialog(word(W.import_csv), word(W.import_reading), { importReading?.cancel(); importReading = null })
    importing?.let { (read, inc) ->
        ImportPreviewDialog(inc.fresh, inc.skipped, onCancel = { importing = null }, read = read, incoming = inc, onImport = { rows ->
            importing = null
            scope.launch {
                runCatching { withContext(Dispatchers.IO) { dao.importOpeningBalances(rows, words.text(W.pdf_stmt_opening)) } }
                    .onSuccess { imported = it }
                    .onFailure { told = words.text(W.import_csv) to failText(words, it) }
                reload++
            }
        })
    }
    imported?.let { added -> ImportDoneDialog(added, onUndo = { imported = null; askUndoImport() }, onClose = { imported = null }) }
    undoing?.let { (people, by) ->
        UndoImportDialog(people, onDismiss = { undoing = null }, onUndo = {
            undoing = null
            scope.launch {
                // One transaction, not cut by leaving the page: all of them to the bin, or none.
                runCatching { withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) { dao.undoImport(allowedBy = by) } }
                    .onSuccess { (taken, left) -> told = words.text(W.import_undone_title) to importUndoneText(words, taken, left) }
                    .onFailure { told = words.text(W.import_undo) to failText(words, it) }
                reload++
            }
        })
    }
    told?.let { (title, text) ->
        TellDialog(title, text, { told = null }, height = if (text.length > 160) 340 else 260)
    }
    backedUp?.let { said ->
        TellDialog(word(said.title), said.text, { backedUp = null }, height = if (said.ok) 380 else 320, guest = said.ok)
    }
    // The display choices as one pick list each, the one in use marked (Marhala 4, part 10 — the audit: a bare list,
    // or a "✓" and spaces for a mark).
    if (choosingLanguage) {
        val inUse = appPrefs.language() ?: java.util.Locale.getDefault().toLanguageTag()
        PickDialog(
            word(W.language), AppLanguages.ALL.map { it.nativeName },
            chosen = AppLanguages.ALL.indexOfFirst { it.tag == inUse || (it.tag == "id" && inUse == "in") },
            onPick = { k -> choosingLanguage = false; onLanguage(AppLanguages.ALL[k].tag) },
            onDismiss = { choosingLanguage = false },
            // A language no native speaker has read yet says so (D17): the phone's language page's own rule.
            tags = AppLanguages.ALL.map { if (com.innovation313.roshankhata.data.LanguageStatus.isBeta(it.tag)) word(W.lang_beta) else null },
            note = word(W.lang_beta_help).takeIf { AppLanguages.ALL.any { com.innovation313.roshankhata.data.LanguageStatus.isBeta(it.tag) } }
        )
    }
    // The phone's first-run question (ShopNameActivity): until a name is written the app shows its
    // own name where the shop's belongs — header, invoices, statements, cards. Asked on each
    // opening until a name is written; "Later" leaves it for Business Profile.
    // The phone's first run, step 2 before the name (ShopTypeActivity): the shop's trade, now
    // required (the owner, 20 Oct) — every unit, example and suggestion follows it.
    if (shopTools) ShopToolsDialog(dao, onChanged = {}) { shopTools = false }
    val tradeMandatory = Trades.of(settings.tradeKey()) == null
    if (choosingTrade) {
        AppDialog(
            onCloseRequest = { if (!tradeMandatory) choosingTrade = false },
            onPreviewKeyEvent = escCloses { if (!tradeMandatory) choosingTrade = false },
            title = word(W.trade_pick_title),
            // The first shop type must be chosen: no ✕ (Esc already did nothing then).
            closable = !tradeMandatory,
            state = rememberDialogState(width = fitW(900.dp), height = fitH(760.dp))
        ) {
            TradePicker(
                current = settings.tradeKey(), otherName = settings.otherTradeName(), otherItems = settings.otherTradeItems(),
                mandatory = tradeMandatory,
                onPick = { key, otherName, otherItems ->
                    settings.setTradeKey(key)
                    if (key == "OTHER") settings.setOtherTrade(otherName, otherItems)
                    choosingTrade = false
                    onTradeChanged()
                },
                onCancel = { choosingTrade = false }
            )
        }
    }
    // Not asked of a cashier: with the name go the country, the currency and the calendar (R6a-29).
    var namingShop by remember { mutableStateOf(shop.isNullOrBlank() && com.innovation313.roshankhata.data.Access.can(com.innovation313.roshankhata.data.Access.Permission.SETTINGS)) }
    // No shortcut while a question in this window waits (R156, 23 Oct 2026): F2 or Ctrl+N stacked a form
    // over "Delete these customers?". Every question is the app's dialog now (Marhala 4: the last Material
    // AlertDialogs went), counted by OpenDialogs, which KeyActions reads; their states stay named here too,
    // so a question shown any other way later still shuts the keys.
    // One lambda for this book's life: it reads the states themselves, so it always sees the current answer.
    val questionOpen: () -> Boolean = remember {
        {
            picked != null || restoreRun != null || confirming != null || editing != null || deleting != null || halves != null ||
                deletingMany || deletingParty != null || told != null || backedUp != null || clockBehind != null || namingShop ||
                promising != null || deletingEntries != null
        }
    }
    keys.busy = questionOpen
    // A book that leaves (a switch, the lock) does not keep the keys shut; a newer book's gate is left alone.
    DisposableEffect(Unit) { onDispose { if (keys.busy === questionOpen) keys.busy = { false } } }
    if (namingShop && !choosingTrade) {
        var typed by remember { mutableStateOf("") }
        // The shop's country, asked with its name (21 Oct 2026): the computer's own region when it is
        // one we know, else what the language suggests. Business Profile changes it later.
        val locale = java.util.Locale.getDefault()
        var country by remember {
            mutableStateOf(com.innovation313.roshankhata.data.ShopCountry.guess(locale.country.ifBlank { null }, settings.currency(), locale.toLanguageTag()))
        }
        val save = {
            if (typed.isNotBlank()) {
                settings.setBusinessName(typed.trim())
                settings.setCountry(country)
                if (settings.currency() == com.innovation313.roshankhata.data.Currency.DEFAULT && country != com.innovation313.roshankhata.data.ShopCountry.OTHER) settings.setCurrency(country.currencySign)
                if (country.calendar != com.innovation313.roshankhata.data.ShopCalendar.Kind.GREGORIAN && settings.calendar() == com.innovation313.roshankhata.data.ShopCalendar.Kind.GREGORIAN) settings.setCalendar(country.calendar)
                settings.refreshDisplay()
                shop = shopName()
                namingShop = false
            }
        }
        val skip = { namingShop = false }
        val askTitle = word(W.shop_name_title)
        // In the app's frame (Marhala 4): the name box, then the country as pills; Skip leaves both for later.
        AppDialog(onCloseRequest = skip, title = askTitle, state = rememberDialogState(width = fitW(560.dp), height = fitH(340.dp))) {
            DialogFrame(askTitle, onClose = skip, footer = {
                FluentButton(word(W.welcome_skip), skip, kind = ButtonKind.STANDARD)
                FluentButton(word(W.save), save, kind = ButtonKind.ACCENT, enabled = typed.isNotBlank())
            }) {
                FluentField(typed, { typed = it }, Modifier.fillMaxWidth(), label = word(W.shop_name_field), placeholder = word(W.shop_name_hint),
                    focusRequester = rememberFocusFirstEmpty(false)[0])
                Text(word(W.country_ask_title), color = c.inkSoft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    com.innovation313.roshankhata.data.ShopCountry.choices(locale).forEach { ctry ->
                        val name = if (ctry == com.innovation313.roshankhata.data.ShopCountry.OTHER) word(W.country_other) else ctry.displayName(locale)
                        FluentPill(name, ctry == country) { country = ctry }
                    }
                }
            }
        }
    }
    // The phone's first-run walkthrough, once, after the trade and the name are settled.
    var touring by remember { mutableStateOf(!appPrefs.tourSeen()) }
    if (touring && !choosingTrade && !namingShop) {
        AppDialog(
            onCloseRequest = { appPrefs.setTourSeen(); touring = false },
            onPreviewKeyEvent = escCloses { appPrefs.setTourSeen(); touring = false },
            title = word(W.app_name),
            state = rememberDialogState(width = fitW(620.dp), height = fitH(420.dp))
        ) {
            TourWindowContent { appPrefs.setTourSeen(); touring = false }
        }
    }
    // One-time offer (9 Nov 2026, the owner's phone-test round, point 7): with no outside folder set and OneDrive
    // (else Google Drive for Desktop) on this computer, ask once whether the daily copies may also go there. Shown on
    // Home after the trade, name and tour questions; either answer is remembered per computer (app.properties).
    var cloudOffer by remember { mutableStateOf<CloudFolder.Found?>(null) }
    var cloudTold by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(outsideFolder, choosingTrade, namingShop, touring) {
        if (cloudOffer != null || outsideFolder != null || choosingTrade || namingShop || touring || appPrefs.cloudOfferAnswered()) return@LaunchedEffect
        cloudOffer = withContext(Dispatchers.IO) { runCatching { CloudFolder.findHere() }.getOrNull() }
    }
    val offer = cloudOffer
    if (offer != null && outsideFolder == null && section == Section.HOME && !choosingTrade && !namingShop && !touring) {
        val notNow = { appPrefs.setCloudOfferAnswered(); cloudOffer = null }
        val keepThere = {
            appPrefs.setCloudOfferAnswered()
            cloudOffer = null
            scope.launch {
                val folder = offer.target()
                // D14: copies in this folder are locked, so the first one asks for the password (and a hint) before it is kept.
                val ok = withContext(Dispatchers.IO) { runCatching { folder.mkdirs(); folder.isDirectory }.getOrDefault(false) } &&
                    BackupPasswordPrompt.first(com.innovation313.roshankhata.data.BackupProtection.Way.OUTSIDE_FOLDER, dao) == BackupPasswordPrompt.First.READY &&
                    runCatching { DailyCopies.makeOutside(dao, settings, DailyCopies.outside(folder, activeBusiness), dailyDir) }.getOrNull() != null
                if (ok) {
                    onBackupFolder(folder)
                    cloudTold = words.text(W.cloud_offer_done, folder.absolutePath)
                } else {
                    cloudTold = words.text(W.cloud_offer_failed)
                }
            }
            Unit
        }
        val offerTitle = word(W.cloud_offer_title)
        AppDialog(
            onCloseRequest = { notNow() },
            onPreviewKeyEvent = escCloses { notNow() },
            title = offerTitle,
            state = rememberDialogState(width = fitW(520.dp), height = fitH(300.dp))
        ) {
            DialogFrame(offerTitle, onClose = { notNow() }, footer = {
                FluentButton(word(W.cloud_offer_no), { notNow() }, kind = ButtonKind.STANDARD)
                FluentButton(word(W.cloud_offer_yes), { keepThere() }, kind = ButtonKind.ACCENT)
            }) {
                Text(
                    word(if (offer.kind == CloudFolder.Kind.ONEDRIVE) W.cloud_offer_body_onedrive else W.cloud_offer_body_gdrive),
                    color = c.ink, fontSize = 14.sp
                )
            }
        }
    }
    cloudTold?.let { TellDialog(words.text(W.cloud_offer_title), it, { cloudTold = null }, height = 300) }
    // Every PDF / Statement / Print button opens its sheet here first (1.8.4).
    PreviewHost(images)
    if (lockSettings) {
        AppDialog(onCloseRequest = { lockSettings = false },onPreviewKeyEvent = escCloses { lockSettings = false }, title = word(W.app_lock), state = rememberDialogState(width = fitW(520.dp), height = fitH(460.dp))) {
            AppLockSettings(appPrefs) { lockSettings = false }
        }
    }
    if (showHudhud) {
        val closeHudhud = { showHudhud = false }
        val hudhudEnv = remember(activeBusiness, words) {
            HudhudDeskEnv(words, Locale.getDefault(), settings, appPrefs, activeBusiness, reminders, DeskUsage.counts,
                bell = { if (alertsReady) alerts else null },
                syncSeen = { AnswerBook.syncSeenOf(LiveSync.state(db.syncSql())) })
        }
        // The open business's own words (plan 15.5): its own file beside its settings (Businesses.aliasFile); nothing is read here.
        val hudhudAliases = remember(activeBusiness) { DeskAliases.store(businesses, activeBusiness) }
        val hudhudLearnt = remember(activeBusiness) { DeskMeant.store(businesses, activeBusiness) }
        AppDialog(
            onCloseRequest = closeHudhud,
            onPreviewKeyEvent = escCloses(closeHudhud),
            title = word(W.hudhud_name),
            state = rememberDialogState(width = fitW(560.dp), height = fitH(760.dp))
        ) {
            HudhudPanel(
                dao, parties, hudhudEnv,
                onOpen = { s, start ->
                    showHudhud = false
                    // The page opens on what the card said (the sales report's days, the day report's day, who bought).
                    hudhudStart = start?.takeIf { HudhudDeskEnv.sectionFor(it) == s }
                    section = s
                },
                onParty = { id, form ->
                    showHudhud = false
                    selected = id
                    section = Section.KHATA
                    // He shows the row, never over an entry form.
                    visits.guide = if (form == null) id else null
                    // "Ali ko 500 diye": his entry opens filled in; nothing is written until the owner saves it there.
                    // Goods said with no price (BC-808): the amount stays empty for him to type, the goods in the note.
                    if (form != null) {
                        entryAmount = form.amount.takeIf { it > 0.0 }; entryNote = form.note; entryTime = form.time; entryWay = form.isGiven
                    }
                },
                onAutomations = { showHudhud = false; showAutomations = true },
                onClose = closeHudhud,
                aliases = hudhudAliases,
                learnt = hudhudLearnt
            )
        }
    }
    if (showAlerts) {
        AppDialog(
            onCloseRequest = { showAlerts = false },
            onPreviewKeyEvent = escCloses { showAlerts = false },
            title = word(if (routineViewer.none) W.na_title else W.routine_title),
            state = rememberDialogState(width = fitW(520.dp), height = fitH(600.dp))
        ) {
            AlertsList(bookAlerts, extraAlerts, late, hidden = totalsHidden, routine = routine, onStep = onStep) { s -> showAlerts = false; section = s }
        }
    }
    if (choosingTextSize) {
        // Each line in its own size, so the owner sees what it will look like.
        PickDialog(
            word(W.text_size), TEXT_SIZE_WORDS.map { word(it) }, chosen = textSize,
            onPick = { level -> choosingTextSize = false; onTextSize(level) },
            onDismiss = { choosingTextSize = false },
            textSizes = TEXT_FACTORS.map { 15f * it }
        )
    }
    if (choosingTheme) {
        PickDialog(
            word(W.theme), ThemeChoice.entries.map { word(it.word) }, chosen = ThemeChoice.entries.indexOf(theme),
            onPick = { k -> choosingTheme = false; onTheme(ThemeChoice.entries[k]) },
            onDismiss = { choosingTheme = false }
        )
    }
    if (about) {
        AppDialog(
            onCloseRequest = { about = false },
            onPreviewKeyEvent = escCloses { about = false },
            title = word(W.about_us),
            state = rememberDialogState(width = fitW(520.dp), height = fitH(680.dp))
        ) {
            var licences by remember { mutableStateOf(false) }
            if (licences) Column(Modifier.fillMaxSize().background(LocalRoshanColors.current.pageBg)) {
                FluentButton(word(W.back), { licences = false }, Modifier.padding(start = 20.dp, top = 12.dp), kind = ButtonKind.STANDARD)
                com.innovation313.roshankhata.screens.LicencesScreen(computer = true, modifier = Modifier.weight(1f))
            } else AboutScreen(
                onLicences = { licences = true },
                icon = painterResource("roshan_khata_icon.png"),
                versionName = System.getProperty("jpackage.app-version") ?: "1.0.0",
                supportEmail = "innovation313.support@gmail.com",
                privacyBody = word(W.about_privacy_body_pc),
                onPrivacyPolicy = {
                    runCatching {
                        java.awt.Desktop.getDesktop()
                            .browse(java.net.URI("https://aliehtisham052-dotcom.github.io/RoshanKhata/privacy-policy.html"))
                    }
                }
            )
        }
    }
}

/** Opens [dialog] in the user's own [folder] (Documents, Downloads) when it exists. */
internal fun startIn(dialog: FileDialog, folder: String) {
    val dir = File(System.getProperty("user.home"), folder)
    if (dir.isDirectory) dialog.directory = dir.absolutePath
}

/** The whole ledger, or a period by two dates (the end date's whole day), before a statement prints. */
@Composable
private fun StatementRangeDialog(
    partyName: String,
    /** The customer's entries, for the phone's Report screen figures before any PDF exists. */
    entries: List<LedgerEntry>,
    onCancel: () -> Unit,
    onPrint: (from: Long?, till: Long?) -> Unit
) {
    val c = LocalRoshanColors.current
    var from by remember { mutableStateOf<Long?>(null) }
    var till by remember { mutableStateOf<Long?>(null) }
    var picking by remember { mutableStateOf<Boolean?>(null) }
    val bad = from != null && till != null && till!! < from!!
    // The last day's whole day, by the calendar (never 24 h: dayAfter, the Khata Report's rule).
    val window: LongRange? = from?.let { f -> till?.let { t -> f until dayAfter(t) } }
    val title = word(W.pdf_stmt_title, Format.isolate(partyName))
    AppDialog(onCloseRequest = onCancel, title = title, state = rememberDialogState(width = fitW(540.dp), height = fitH(500.dp))) {
        DialogFrame(title, onClose = onCancel, footerStart = {
            // Back to the whole ledger.
            FluentButton(word(W.range_all), { from = null; till = null }, kind = ButtonKind.SUBTLE, enabled = from != null || till != null)
        }, footer = {
            CancelButton(onCancel, kind = ButtonKind.STANDARD)
            FluentButton(word(W.ledger_pdf_button), {
                val w = window
                if (w == null) onPrint(null, null) else onPrint(w.first, w.last)
            }, kind = ButtonKind.ACCENT, icon = "ic_pdf_doc", enabled = !bad && rangeWhole(from, till))
        }) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DateBox(word(W.report_start_date), from?.let { Format.dateOnly(it) }, word(W.pick_start_date), { picking = true }, Modifier.weight(1f))
                DateBox(word(W.report_end_date), till?.let { Format.dateOnly(it) }, word(W.pick_end_date), { picking = false }, Modifier.weight(1f))
            }
            // With one day still to choose nothing is said to be "all": the PDF waits for the other day too.
            if (rangeWhole(from, till)) Text(
                if (from == null || till == null) word(W.range_label_all) else word(W.range_label, Format.dateOnly(from!!), Format.dateOnly(till!!)),
                color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium
            )
            if (bad) Text(word(W.invalid_range), color = c.owedToMe, fontSize = 13.sp)
            // The phone's Report screen (ReportActivity): what was given and got in the window and
            // its net, then the closing balance of the WHOLE account — a part-period total is not
            // what the customer owes.
            if (!bad && rangeWhole(from, till)) {
                val inWindow = entries.filter { window == null || it.timestamp in window }
                val gave = inWindow.filter { it.isGiven }.sumOf { it.amount }
                val got = inWindow.filter { !it.isGiven }.sumOf { it.amount }
                val closing = entries.sumOf { if (it.isGiven) it.amount else -it.amount }
                Column(Modifier.fillMaxWidth().card().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (window != null && inWindow.isEmpty()) {
                        Text(word(W.no_entries_in_range), color = c.textMuted, fontSize = 14.sp)
                    } else {
                        Row { Text(word(W.i_gave), Modifier.weight(1f), color = c.inkSoft, fontSize = 14.sp); Text(Format.money(gave), color = c.owedToMe, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                        Row { Text(word(W.i_got), Modifier.weight(1f), color = c.inkSoft, fontSize = 14.sp); Text(Format.money(got), color = c.iOwe, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                        Rule()
                        // With the side in words (25 Oct 2026, the audit): a bare "- Rs 5,000" read as money owed out.
                        Row { Text(word(W.net_change), Modifier.weight(1f), color = c.inkSoft, fontSize = 14.sp); Text(Format.money(gave - got) wideDot word(com.innovation313.roshankhata.screens.balanceSideWord(gave - got)), color = balanceColour(gave - got), fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                    }
                }
                Text(
                    word(if (window == null) W.closing_note_all else W.closing_note_range, Format.moneyLtr(closing) dot word(com.innovation313.roshankhata.screens.balanceSideWord(closing))),
                    color = c.ink, fontSize = 13.sp
                )
            }
        }
    }
    picking?.let { start ->
        DayPicker(if (start) from else till, onPick = { d -> if (start) from = d else till = d; picking = null }, onDismiss = { picking = null })
    }
}

/** A goods line tied to its product by name, as the phone ties it (ProductName.key), when that product exists. */
private suspend fun linked(dao: KhataDao, item: com.innovation313.roshankhata.data.EntryItem?): com.innovation313.roshankhata.data.EntryItem? {
    val i = item ?: return null
    if (i.productId != null) return i
    val name = i.itemName ?: return i
    return i.copy(productId = dao.liveProductByName(name)?.id)
}

@Composable
private fun AlertChip(text: String, onClick: () -> Unit) {
    val c = LocalRoshanColors.current
    Text(
        text,
        Modifier.clip(androidx.compose.foundation.shape.CircleShape).background(Look.getTint).press(androidx.compose.foundation.shape.CircleShape, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        color = c.owedToMe, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false
    )
}

/** A statement's two days: both chosen, or neither (the whole ledger). One alone printed the whole ledger as if it were a period. */
internal fun rangeWhole(from: Long?, till: Long?): Boolean = (from == null) == (till == null)

/** F2 and F3 open the entry form only on the Khata page with an open account; anywhere else whose it is is asked first. */
internal fun keyOpensForm(section: Section, partyOpen: Boolean): Boolean = section == Section.KHATA && partyOpen

/** The row the arrows go to in the party list: from [at] (-1: none open) one down or up; null when the key is not theirs or there is nowhere to go. */
internal fun partyStep(k: androidx.compose.ui.input.key.Key, at: Int, rows: Int): Int? = when (k) {
    androidx.compose.ui.input.key.Key.DirectionDown -> (at + 1).takeIf { it < rows }
    androidx.compose.ui.input.key.Key.DirectionUp -> (at - 1).takeIf { it >= 0 && at < rows }
    else -> null
}

/** The bell's rows for who is signed in: the cash-flow row carries the shop's whole position, so only who may open the reports has it. */
internal fun bellFor(alerts: List<com.innovation313.roshankhata.data.LedgerAlerts.Alert>, maySeeReports: Boolean): List<com.innovation313.roshankhata.data.LedgerAlerts.Alert> =
    if (maySeeReports) alerts else alerts.filter { it.kind != com.innovation313.roshankhata.data.LedgerAlerts.Kind.CASHFLOW }

/** An automation's words on the tray: the day's and the month's figures only for who may open the reports, else that there is something to see. */
internal fun noticeBody(n: com.innovation313.roshankhata.data.Automations.Notice, maySeeReports: Boolean, words: Words): String =
    if (!maySeeReports && (n.kind == com.innovation313.roshankhata.data.Automations.Kind.DAY_END || n.kind == com.innovation313.roshankhata.data.Automations.Kind.MONTH))
        words.text(W.notif_open_to_see) else n.body

/** Why a customers' file was not taken, in words; null when it was. */
internal fun importRefusal(why: com.innovation313.roshankhata.data.CsvImport.Why?, columns: List<String>, words: Words): String? = when (why) {
    null -> null
    com.innovation313.roshankhata.data.CsvImport.Why.UNCLEAR_COLUMNS -> words.text(W.import_columns_unclear, columns.joinToString(", "))
    com.innovation313.roshankhata.data.CsvImport.Why.EXCEL -> words.text(W.import_is_excel)
    com.innovation313.roshankhata.data.CsvImport.Why.NOT_A_LIST -> words.text(W.import_not_a_list)
}

/** What "Add anyway" needs first: credit past the limit is not a cashier's to give. */
internal fun entryGate(overLimit: Boolean): com.innovation313.roshankhata.data.Access.Permission? =
    if (overLimit) com.innovation313.roshankhata.data.Access.Permission.CREDIT_OVER else null

/** A new entry waiting for "Add anyway": why it is asked, and whether it goes past the customer's limit. */
private class EntryQuestion(val draft: EntryDraft, val text: String, val overLimit: Boolean)

/** How a backup ended, in words, under a title that says the same: "Backup saved" headed every failure too. */
internal class BackupSaid(val ok: Boolean, val text: String) {
    val title: String get() = if (ok) W.backup_done_title else W.save_backup
}

/** The app's window back in front, from the taskbar too (a click on a tray notice). */
private fun bringForward() {
    java.awt.Frame.getFrames().firstOrNull { it.isVisible }?.let { f ->
        if (f.extendedState and java.awt.Frame.ICONIFIED != 0) f.extendedState = f.extendedState and java.awt.Frame.ICONIFIED.inv()
        f.toFront(); f.requestFocus()
    }
}

/** What each shortcut does on the open page; set by the page, read by the window. */
class KeyActions {
    /** True behind the PIN screen and the counter's sign-in: no key does anything, the page's own included. */
    var shut: () -> Boolean = { false }
    var gave: () -> Unit = {}
    var got: () -> Unit = {}
    var newParty: () -> Unit = {}
    var statement: () -> Unit = {}
    var khata: () -> Unit = {}
    var search: () -> Unit = {}
    var palette: () -> Unit = {}
    /** The open page's own keys (the counter's F-keys), asked first; null when the page has none. */
    var page: ((androidx.compose.ui.input.key.KeyEvent) -> Boolean)? = null
    /** True while a question of the window is open (R156): no shortcut then, the counter's included. */
    var busy: () -> Boolean = { false }

    fun handle(e: androidx.compose.ui.input.key.KeyEvent): Boolean =
        handle(e.type, e.key, e.isCtrlPressed) { page?.invoke(e) == true }

    /**
     * The decision by the key's own values (17 Nov 2026, register BC-075): [handle] reads them off the window's event;
     * KeyActionsDialogTest drives this with Compose's own Key and KeyEventType. [pageTakes] asks the open page's own keys.
     */
    fun handle(
        type: androidx.compose.ui.input.key.KeyEventType,
        k: androidx.compose.ui.input.key.Key,
        ctrl: Boolean,
        pageTakes: () -> Boolean = { false }
    ): Boolean {
        if (type != androidx.compose.ui.input.key.KeyEventType.KeyDown) return false
        // The dialogs are drawn in this window since Marhala 2: their keys pass here first.
        if (shut() || busy() || OpenDialogs.count > 0) return false
        if (pageTakes()) return true
        val act: (() -> Unit)? = when {
            k == androidx.compose.ui.input.key.Key.F1 -> khata
            k == androidx.compose.ui.input.key.Key.F2 -> gave
            k == androidx.compose.ui.input.key.Key.F3 -> got
            ctrl && k == androidx.compose.ui.input.key.Key.N -> newParty
            ctrl && k == androidx.compose.ui.input.key.Key.P -> statement
            ctrl && k == androidx.compose.ui.input.key.Key.F -> search
            ctrl && k == androidx.compose.ui.input.key.Key.K -> palette
            else -> null
        }
        act?.invoke()
        return act != null
    }
}

/**
 * How many customers who owe are paying later than their own habit — the
 * phone's Home note (MainActivity.observeLate), the same rule as Follow-up:
 * a customer who named a day still ahead is not late.
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
private fun lateCount(dao: KhataDao): kotlinx.coroutines.flow.Flow<Int> =
    dao.observePartiesWithBalance()
        // The owing customers' lines a slice at a time, from these same parties (LedgerLines, 3 Nov 2026).
        .mapLatest { parties -> parties to com.innovation313.roshankhata.data.LedgerLines.owingOf(dao, parties) }
        .combine(dao.observePromises()) { (parties, points), promiseRows ->
            // One count on every screen (FollowUpRank.lateCount, BC-280).
            com.innovation313.roshankhata.data.FollowUpRank.lateCount(parties, points, promiseRows.associate { it.partyId to it.due })
        }
        .flowOn(Dispatchers.Default)

/**
 * The open party's line under the name (father's name, village), its promised
 * day and last seasons, in the phone's words (PartyDetail.loadParty,
 * refreshSeasonRecord, SeasonText.record): seasons for customers only, the
 * three newest, "cleared by harvest", "cleared N days after" or "due".
 */
@Composable
private fun customerFacts(dao: KhataDao, party: PartyWithBalance, reload: Int): CustomerFacts {
    var rows by remember(party.id, reload) { mutableStateOf<List<com.innovation313.roshankhata.data.SeasonBook.PartySeason>>(emptyList()) }
    // Seasons only where the shop has them (an agri shop in a Rabi/Kharif country), as on the phone (31 Oct 2026:
    // every customer of every trade showed "Rabi 2025-26" chips — SeasonBook dates an untagged entry by itself).
    val seasonsOn = LocalTrade.current.seasons
    var row by remember(party.id, reload) { mutableStateOf<Party?>(null) }
    LaunchedEffect(party.id, reload, seasonsOn) {
        withContext(Dispatchers.IO) {
            val p = dao.getParty(party.id)
            row = p
            rows = if (seasonsOn && p?.isCustomer == true) runCatching {
                com.innovation313.roshankhata.data.SeasonBook.book(dao.seasonLinesOf(party.id))
            }.getOrDefault(emptyList()) else emptyList()
        }
    }
    val seasons = rows.sortedByDescending { it.season }.take(3).map { r ->
        val n = seasonName(r.season)
        val at = r.clearedAt
        if (at == null) word(W.season_rec_due, n, Format.moneyLtr(r.outstanding))
        else {
            val d = com.innovation313.roshankhata.data.SeasonBook.daysBetween(com.innovation313.roshankhata.data.SeasonBook.harvestEnd(r.season), at)
            if (d > 0) plural(WP.season_rec_after, d, n, d) else word(W.season_rec_before, n)
        }
    }
    // "s/o Muhammad · Khichi", whichever parts are known (the phone's line under the name).
    val identity = listOfNotNull(
        row?.fatherName?.trim()?.takeIf { it.isNotEmpty() }?.let { word(W.son_of_prefix, Format.isolate(it)) },
        row?.village?.trim()?.takeIf { it.isNotEmpty() }?.let { Format.isolate(it) }
    ).dotted("  \u00b7  ").ifEmpty { null }
    // Only while he still owes (4 Nov 2026, the phone's header): his entries binned left "Promised" over a settled
    // account. The day itself is kept; the entries back from the bin bring it back.
    val promiseAt = row?.harvestPromise?.takeIf { Money.isPositive(party.balance) }
    return CustomerFacts(identity, promiseAt, promiseAt?.let { word(W.harvest_promise_header, Format.dateOnly(it)) }, seasons,
        row?.note?.takeIf { it.isNotBlank() })
}

/** What the account's head says beyond the list's row: who he is, the promised day (and its moment), the seasons. */
private class CustomerFacts(val identity: String?, val promiseAt: Long?, val promise: String?, val seasons: List<String>, val note: String? = null)

/**
 * Every picture the other businesses' books on this computer point at (the bin's purge, and since schema 43 a
 * cashbook row's or a cheque's picture changed or taken away): one is deleted only when none of them does. Null when
 * a book could not be read — then nothing is deleted.
 */
internal suspend fun picturesOfOtherBooks(businesses: Businesses, activeBusiness: Long): Set<String>? = runCatching {
    val out = HashSet<String>()
    for (b in businesses.list()) {
        if (b.id == activeBusiness) continue
        val f = businesses.dbFile(b.id)
        if (!f.isFile) continue
        val other = com.innovation313.roshankhata.data.DesktopDatabase.open(f)
        try { out += Photos.referenced(other.khataDao()) } finally { other.close() }
    }
    out
}.getOrNull()

/** The other half of an edited cash sale, what both were, and what the edited half is now (3 Nov 2026 audit, M13). */
private data class PairEdit(val pair: LedgerEntry, val was: Double, val now: Double)

/** The Khata head's line: customers and suppliers counted apart (25 Oct 2026, the audit: suppliers were "customers"). */
@Composable
private fun khataCountLine(parties: List<PartyWithBalance>): String {
    val suppliers = parties.count { !it.isCustomer }
    val customers = parties.size - suppliers
    return plural(WP.customer_count, customers, customers) wideDot if (suppliers > 0) plural(WP.supplier_count, suppliers, suppliers) else null
}

/**
 * A customer's entry against the page's search (the phone's rule): its note,
 * its goods, its number or its amount; Urdu, Persian or Hindi digits typed are
 * read as 0-9. Goods since 25 Oct 2026 (the audit: the box said "Notes or
 * goods" and searched notes only).
 */
internal fun entryMatches(e: com.innovation313.roshankhata.data.LedgerEntry, goods: String?, query: String): Boolean =
    com.innovation313.roshankhata.data.EntrySearch.matches(e, goods, query)

/** "owes Rs 500 · 12 entries", "settled · 3 entries": an account's balance in its side's words and its entry count, for
 * the bin's second question (D54, the phone's RecycleBinActivity.accountFigures). */
private fun binAccountFigures(words: Words, balance: Double, entries: Int): String {
    val side = when {
        !Money.isNotZero(balance) -> words.text(W.bin_account_settled)
        Money.isPositive(balance) -> words.text(W.bin_party_owed_to_me, Format.moneyLtr(balance))
        else -> words.text(W.bin_party_i_owe, Format.moneyLtr(balance))
    }
    return side dot words.plural(WP.bin_party_entries, entries, entries)
}
