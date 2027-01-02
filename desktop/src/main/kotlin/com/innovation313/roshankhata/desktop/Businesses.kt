package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.rememberDialogState
import com.innovation313.roshankhata.data.BusinessDeleteSummary
import com.innovation313.roshankhata.data.CustomerLink
import com.innovation313.roshankhata.data.DesktopDatabase
import com.innovation313.roshankhata.data.FileReplace
import com.innovation313.roshankhata.data.FileShopSettings
import com.innovation313.roshankhata.data.LiveCloud
import com.innovation313.roshankhata.data.syncSql
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.word
import java.io.File
import java.util.Properties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Several businesses on one computer (KMP Phase 7z), the phone's Businesses
 * rules: each shop is its own book (its own database file and its own shop
 * settings), one is open at a time, and switching closes the old book
 * before the new one opens.
 *
 * Business 1 is the book the computer already had (khata.db,
 * shop.properties) and can never be deleted; others are khata_b<id>.db and
 * shop_b<id>.properties. The open business cannot be deleted either: switch
 * away first. The registry lives in businesses.properties, written whole
 * through a temporary file, so a crash mid-write leaves the old one.
 */
class Businesses(private val home: File) {

    data class Business(val id: Long, val name: String?)

    private val file = File(home, "businesses.properties")
    /**
     * The list, or the one kept before it when a power cut left this one blank or broken (22 Dec 2026, the audit: a blank
     * file read as "one shop", and the others were gone from the window with their books still on the disk).
     */
    private val props = Properties().also { all ->
        FileReplace.readOrBak(file) { f ->
            val read = Properties().apply { f.reader(Charsets.UTF_8).use { load(it) } }
            all.clear()
            all.putAll(read)
            read.isNotEmpty()
        }
    }

    /** Transfers of stock between these shops that a power cut may have left half written ([settleTransfers]). */
    val transferMarks = com.innovation313.roshankhata.data.TransferMarks(home)

    /** At the start, with [open] the book of the shop [openId]: every half-written transfer is put right (23 Dec 2026, RK-031). */
    suspend fun settleTransfers(openId: Long, open: com.innovation313.roshankhata.data.KhataDao): Int = transferMarks.settleAll { from, to, block ->
        val listed = list().map { it.id }
        val there = listOf(from, to).all { it in listed && dbFile(it).isFile }
        if (there) {
            val opened = ArrayList<com.innovation313.roshankhata.data.KhataDatabase>()
            fun book(id: Long) = if (id == openId) open else DesktopDatabase.open(dbFile(id)).also { opened += it }.khataDao()
            try { block(book(from), book(to)) } finally { opened.forEach { it.close() } }
        }
        there
    }

    fun dbFile(id: Long) = File(home, if (id == 1L) "khata.db" else "khata_b$id.db")
    fun settingsFile(id: Long) = File(home, if (id == 1L) "shop.properties" else "shop_b$id.properties")

    /**
     * The shop's own confirmed words (plan 15.5, wired 14 Dec 2026; FileAliasStorage, AliasBook.encode's text): one small file per
     * business beside its settings, named as the reminders are ("_b<id>" for every business, Business 1 included), so no two shops
     * ever share one and the leftover and delete rules below find it by its number. Never leaves this computer.
     */
    fun aliasFile(id: Long) = File(home, "aliases_b$id.txt")

    /** What the owner's taps on the option card taught ([com.innovation313.roshankhata.data.MeantStore]), by the same rule; in no copy and no backup. */
    fun meantFile(id: Long) = File(home, "meant_b$id.txt")

    /** Every business, Business 1 first; Business 1 is always there. */
    fun list(): List<Business> {
        val ids = (props.getProperty(KEY_IDS)?.split(',')?.mapNotNull { it.trim().toLongOrNull() } ?: emptyList())
        return (listOf(1L) + ids.filter { it != 1L }).distinct().map { Business(it, props.getProperty("name.$it")?.takeIf { n -> n.isNotBlank() }) }
    }

    /**
     * Books on this computer no line of the list names, oldest first: what is left of a list that was lost for good (its
     * kept copy too). Never one that was deleted here, and only real SQLite files. Reads the folder: off the window's thread.
     */
    @Synchronized
    fun unlisted(): List<Business> {
        val known = list().map { it.id }.toSet() + deletedIds()
        val name = Regex("""^khata_b(\d+)\.db$""")
        return home.listFiles().orEmpty()
            .mapNotNull { f -> name.find(f.name)?.groupValues?.get(1)?.toLongOrNull()?.takeIf { it > 1L && it !in known && isBook(f) } }
            .sorted()
            .map { id -> Business(id, runCatching { FileShopSettings(settingsFile(id)).businessName() }.getOrNull()?.takeIf { it.isNotBlank() }) }
    }

    /** [found] listed again, under the names their own settings keep. */
    @Synchronized
    fun addBack(found: List<Business>) {
        val ids = list().map { it.id }
        val new = found.filter { it.id !in ids && dbFile(it.id).isFile }
        if (new.isEmpty()) return
        props.setProperty(KEY_HIGHEST, maxOf(highest(), new.maxOf { it.id }).toString())
        props.setProperty(KEY_IDS, (ids + new.map { it.id }).joinToString(","))
        new.forEach { b -> b.name?.let { props.setProperty("name.${b.id}", it) } }
        save()
    }

    /** The shops deleted here: a file of one that comes back (a cloud folder, a stopped delete) is not a lost shop. */
    private fun deletedIds(): Set<Long> = props.getProperty(KEY_DELETED)?.split(',')?.mapNotNull { it.trim().toLongOrNull() }?.toSet().orEmpty()

    /** A real SQLite book: its first 16 bytes say so. */
    private fun isBook(f: File): Boolean =
        runCatching { f.inputStream().use { s -> String(s.readNBytes(16), Charsets.US_ASCII) } == "SQLite format 3\u0000" }.getOrDefault(false)

    /** The device a business's book syncs with live, or null; kept here so the list can say so without opening each book. */
    fun live(id: Long): String? = props.getProperty("live.$id")?.takeIf { it.isNotBlank() }

    fun setLive(id: Long, with: String?) {
        if (live(id) == with) return
        if (with == null) props.remove("live.$id") else props.setProperty("live.$id", with)
        save()
    }

    /**
     * The live book id a business keeps with its devices, or null when it does not sync (R29, 23 Oct 2026):
     * a phone's offer of a book another business here already keeps is sent to that business, never joined
     * a second time (two businesses with one book drifted apart once the phone dropped the older one).
     */
    fun book(id: Long): String? = props.getProperty("book.$id")?.takeIf { it.isNotBlank() }

    @Synchronized
    fun setBook(id: Long, value: String?) {
        if (book(id) == value) return
        if (value == null) props.remove("book.$id") else props.setProperty("book.$id", value)
        save()
    }

    /** The business other than [except] that keeps [bookId] live, or null. */
    fun holderOf(bookId: String, except: Long): Long? = list().firstOrNull { it.id != except && book(it.id) == bookId }?.id

    fun activeId(): Long = props.getProperty(KEY_ACTIVE)?.toLongOrNull()?.takeIf { id -> list().any { it.id == id } } ?: 1L

    /** The highest id ever given out here (kept by create and delete). */
    private fun highest(): Long = props.getProperty(KEY_HIGHEST)?.toLongOrNull() ?: 0L

    /**
     * The highest business id any file on this computer still names: a computer that deleted its top
     * business before KEY_HIGHEST was kept still has that shop's copies, pictures or settings lying there.
     */
    fun leftoverMax(): Long {
        val top = Regex("""^(?:khata_b(\d+)\.db.*|shop_b(\d+)\.properties.*|card_b(\d+)\.properties.*|poster_b(\d+)\.properties.*|party_photos_b(\d+)|entry_signatures_b(\d+)|reminders_b(\d+)\.properties.*|aliases_b(\d+)\.txt.*|meant_b(\d+)\.txt.*|counter_ticket_(\d+)\.(?:txt|found-).*)$""")
        val inHome = home.listFiles()?.mapNotNull { f -> top.find(f.name)?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }?.toLongOrNull() }.orEmpty()
        val folder = Regex("""^b(\d+)$""")
        val inDirs = listOf("daily", "profile").flatMap { d ->
            File(home, d).listFiles()?.mapNotNull { f -> folder.find(f.name)?.groupValues?.get(1)?.toLongOrNull() }.orEmpty()
        }
        return (inHome + inDirs).maxOrNull() ?: 0L
    }

    /**
     * A new business. Its id is past every id this computer ever gave out, not only the ones still listed
     * (R04/R43, 23 Oct 2026, the phone's 21 Oct fix): a deleted shop's number went to the next new shop, and
     * with it the old shop's daily copies, logo, signature, stamp, payment QR and card/poster settings.
     */
    @Synchronized
    fun create(name: String): Business {
        val id = maxOf(list().maxOf { it.id }, highest(), runCatching { leftoverMax() }.getOrDefault(0L)) + 1
        props.setProperty(KEY_HIGHEST, id.toString())
        props.setProperty(KEY_IDS, (list().map { it.id } + id).joinToString(","))
        props.setProperty("name.$id", name.trim())
        save()
        return Business(id, name.trim())
    }

    @Synchronized
    fun rename(id: Long, name: String) { props.setProperty("name.$id", name.trim()); save() }

    @Synchronized
    fun switchTo(id: Long) { props.setProperty(KEY_ACTIVE, id.toString()); save() }

    fun canDelete(id: Long): Boolean = id != 1L && id != activeId()

    /** A book another program holds open, so it could not be removed; nothing of the shop was deleted. */
    class BookInUse(name: String) : java.io.IOException("The book $name could not be removed: another program is using it")

    /**
     * The business removed from this computer: its book, settings, daily copies, shop pictures, customer
     * photos, card and poster settings and any book set aside after damage, then its row (R04/R43, 23 Oct
     * 2026). The outside folder (USB, Drive) is left alone. A book Windows will not let go of (antivirus,
     * another program) keeps everything and throws, so the window can say the delete did not happen.
     * Slow (it may open the book and reach the relays): never on the window's thread.
     */
    @Synchronized
    fun delete(id: Long) {
        check(canDelete(id)) { "Business $id cannot be deleted (it is Business 1 or the open one)" }
        val db = dbFile(id)
        // A book that synced live says goodbye to the relays first (best effort, 23 Oct 2026): the phone must not
        // keep leaving parcels for a book that is gone.
        // Only a real SQLite book is opened for it (its first 16 bytes say so): a file that is not one must never be
        // held open by a failed open while it is being deleted (Windows keeps an open file from going).
        if (isBook(db)) runCatching {
            val book = DesktopDatabase.open(db)
            try {
                // Its customers' pages first (22 Dec 2026, H4-10): they stayed online for 180 days with nobody able to stop them.
                runCatching { stopLinks(book, KhataLinkDesk.place(home), db.absolutePath, KhataLinkDesk.look(FileShopSettings(settingsFile(id)), null)) }
                kotlinx.coroutines.runBlocking {
                    kotlinx.coroutines.withTimeoutOrNull(5_000L) { LiveCloud.leaveAll(book.syncSql()) }
                }
            } finally { book.close() }
        }
        // The book first: one Windows holds stays, and with it everything else and the row.
        listOf(db, File(db.path + "-wal"), File(db.path + "-shm"), File(db.path + "-journal")).forEach { it.delete() }
        if (db.exists()) throw BookInUse(db.name)
        // Everything else that is this business's by its number.
        val sameName = { f: File -> f.name.startsWith(db.name + ".corrupt-") || f.name.startsWith(db.name + ".recovering") }
        home.listFiles()?.filter(sameName)?.forEach { it.delete() }
        // A bill set aside at an opening and never answered: the customer's name and prices stood on the disk (R6a-49).
        CounterJournal.of(home, id).forgetAsides()
        // Each with the copy a save keeps beside it ([FileReplace]) and one a power cut left half written.
        listOf(settingsFile(id), File(home, "card_b$id.properties"), File(home, "poster_b$id.properties"),
            File(home, "reminders_b$id.properties"), aliasFile(id), meantFile(id), CounterJournal.fileOf(home, id))
            .forEach { f -> listOf("", ".tmp", ".bak", ".bak.tmp").forEach { File(f.path + it).delete() } }
        listOf(DailyCopies.dir(home, id), File(home, "profile/b$id"), Photos.partyDir(home, id), EntrySignatures.dir(home, id)).forEach { it.deleteRecursively() }
        // The highest id stays remembered, so this one is never given out again.
        props.setProperty(KEY_HIGHEST, maxOf(highest(), id).toString())
        // Its settings in app.properties (invoice switches, said-marks, backup time, bin day): by the one key rule shared
        // with the phone's leftover purge (BusinessKeys), through the live copy so the window's copy cannot write them back.
        runCatching { AppPrefsLive.forgetBusiness(File(home, "app.properties"), id) }
        props.remove("live.$id")
        props.remove("book.$id")
        props.setProperty(KEY_IDS, list().map { it.id }.filter { it != id && it != 1L }.joinToString(","))
        props.remove("name.$id")
        props.setProperty(KEY_DELETED, (deletedIds() + id).sorted().joinToString(","))
        save()
        // Twice: the list kept beside the new one is the one before it, and would still name the shop just deleted.
        runCatching { save() }
    }

    /**
     * Every customer's page of [book] taken back and the server told once, waited for [LINKS_MS] at most; then this
     * computer's own notes of them go. Offline, the pages go by themselves after their time: it never stops the delete.
     */
    internal fun stopLinks(
        book: com.innovation313.roshankhata.data.KhataDatabase, place: CustomerLink.Place, scope: String, look: CustomerLink.Look,
        http: CustomerLink.Http = CustomerLink.plain, root: String? = CustomerLink.base
    ) = kotlinx.coroutines.runBlocking {
        val dao = book.khataDao()
        CustomerLink.stopAll(dao)
        val ids = dao.allSettingsForBackup().map { it.key }.filter { it.startsWith(CustomerLink.GONE) }.map { it.removePrefix(CustomerLink.GONE) }
        if (ids.isEmpty()) return@runBlocking
        val going = kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
            runCatching { CustomerLink.flush(dao, place, scope, look, KhataLinkDesk.bookKey(book), http = http, root = root) }
        }
        kotlinx.coroutines.withTimeoutOrNull(LINKS_MS) { going.join() }
        // CustomerLink's note keys: what was sent, its counter, its stop mark; and this book's own two.
        ids.forEach { id -> listOf("clinksent|", "clinkq|", "clinkstop|").forEach { place.put(it + id, null) } }
        listOf("clinkclaim|", "clinkother|").forEach { place.put(it + scope, null) }
    }

    @Synchronized
    private fun save() {
        home.mkdirs()
        val tmp = File(file.path + ".tmp")
        tmp.writer(Charsets.UTF_8).use { props.store(it, "Roshan Khata businesses") }
        // Swapped in one step (21 Oct 2026): Windows will not rename over a file, and the old way deleted
        // the settings first — a power cut in between lost them all (App Lock, counter mode, the backup folder). Forced to
        // the disk before the swap, and the list before it kept (22 Dec 2026).
        FileReplace.atomically(tmp, file)
    }

    private companion object {
        const val KEY_IDS = "ids"
        const val KEY_ACTIVE = "active"
        const val KEY_HIGHEST = "highest"
        const val KEY_DELETED = "deleted"
        const val LINKS_MS = 20_000L
    }
}

/**
 * The businesses on this computer: open one, add one, rename, and delete
 * one that is not Business 1 and not open — after its own numbers are shown
 * and its name typed back, as on the phone.
 */
@Composable
fun BusinessesDialog(
    businesses: Businesses,
    active: Long,
    onSwitch: (Long) -> Unit,
    onClose: () -> Unit,
    /**
     * A business's shop settings: the open one's own instance for the open business (R27, 23 Oct 2026). A
     * second instance renamed the file while the app's kept the old name in memory and wrote it back on its
     * next save, and the open shop printed the old name until a restart.
     */
    settingsOf: (Long) -> FileShopSettings = { FileShopSettings(businesses.settingsFile(it)) },
    onRenamed: (Long) -> Unit = {}
) {
    val c = LocalRoshanColors.current
    val words = com.innovation313.roshankhata.words.LocalWords.current
    val scope = rememberSaveScope()
    val saving = rememberSaving()
    var version by remember { mutableIntStateOf(0) }
    val list = remember(version) { businesses.list() }
    var newName by remember { mutableStateOf("") }
    var renaming by remember { mutableStateOf<Businesses.Business?>(null) }
    // The summary is null when the book could not be read (R75): it can still be deleted, its figures unknown.
    var deleting by remember { mutableStateOf<Pair<Businesses.Business, BusinessDeleteSummary?>?>(null) }
    var unreadable by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val needName = word(W.business_name_needed)
    var problem by remember { mutableStateOf<String?>(null) }

    // A business with no name yet reads as the app's own name, in the owner's language (it was English).
    val unnamed = word(W.app_name)
    // Each shop's own name, and the lost shops, read once per change of the list and off the window's thread (22 Dec 2026,
    // the audit: every key typed in the Add box read and parsed five shops' files again).
    var names by remember { mutableStateOf<Map<Long, String>>(emptyMap()) }
    var lost by remember { mutableStateOf<List<Businesses.Business>>(emptyList()) }
    LaunchedEffect(version) {
        withContext(Dispatchers.IO) {
            val read = list.mapNotNull { b -> runCatching { settingsOf(b.id).businessName() }.getOrNull()?.let { b.id to it } }.toMap()
            read to runCatching { businesses.unlisted() }.getOrDefault(emptyList())
        }.let { (read, found) -> names = read; lost = found }
    }
    fun shown(b: Businesses.Business): String = names[b.id] ?: b.name?.takeIf { it.isNotBlank() } ?: unnamed

    fun add() {
        val typed = newName
        if (typed.isBlank()) { problem = needName; return }
        saving.run(scope) {
            val b = withContext(Dispatchers.IO) {
                businesses.create(typed).also { b ->
                    // The new shop's own name in its own settings, so statements print it; its country, currency and
                    // calendar start as the open shop's (the phone's copyRegion).
                    FileShopSettings(businesses.settingsFile(b.id)).apply {
                        setBusinessName(typed)
                        runCatching { copyRegionFrom(FileShopSettings(businesses.settingsFile(businesses.activeId()))) }
                    }
                }
            }
            newName = ""
            onSwitch(b.id)
        }
    }

    // In the app's frame (Marhala 4, part 10 — the audit: the rows were cramped, the add box's label was its hint,
    // and rename and delete were Material's dialogs).
    AppDialog(
        onCloseRequest = onClose, onPreviewKeyEvent = escCloses(onClose),
        title = word(W.businesses_title),
        state = rememberDialogState(width = fitW(620.dp), height = fitH(660.dp))
    ) {
        DialogFrame(word(W.businesses_title), onClose = onClose, footer = {
            FluentButton(word(W.close), onClose, kind = ButtonKind.STANDARD)
        }) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (lost.isNotEmpty()) Row(
                    Modifier.fillMaxWidth().background(Look.warnTint, Look.card).padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(word(W.shops_found, lost.joinToString(", ") { it.name?.let { n -> Format.isolate(n) } ?: (unnamed + " " + it.id) }), Modifier.weight(1f), color = c.ink, fontSize = 13.sp)
                    FluentButton(word(W.restore), {
                        saving.run(scope) {
                            withContext(Dispatchers.IO) { businesses.addBack(lost) }
                            version++
                        }
                    }, kind = ButtonKind.ACCENT, enabled = !saving.busy)
                }
                list.forEach { b ->
                    val on = b.id == active
                    val name = shown(b)
                    Row(
                        Modifier.fillMaxWidth().clip(Look.card)
                            .background(if (on) Look.accentTint else Look.layer, Look.card)
                            .border(1.dp, if (on) Look.accent else Look.strokeCard, Look.card)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Avatar(name, 36, id = b.id)
                        Column(Modifier.weight(1f)) {
                            Text(name, color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (on) Tag(word(W.business_current), Look.accent, Look.layer)
                                // The book that syncs live with a phone, told apart from the computer's own at a glance (22 Oct 2026).
                                businesses.live(b.id)?.let { with -> LiveBadge(if (with.length > 24) with.take(23).trimEnd() + "\u2026" else with) }
                            }
                        }
                        if (!on) FluentButton(word(W.business_switch_open), { onSwitch(b.id) }, kind = ButtonKind.STANDARD)
                        IconAction("ic_edit", word(W.business_rename), { renaming = b })
                        if (businesses.canDelete(b.id)) IconAction("ic_delete", word(W.business_delete), {
                            if (busy) return@IconAction
                            scope.launch {
                                // A damaged, foreign or newer book must still be deletable (R75, 23 Oct 2026): its
                                // error used to escape here, so the question never came and the window could close.
                                val summary = withContext(Dispatchers.IO) {
                                    runCatching {
                                        // Opened on its own and closed again: never the open book's instance.
                                        val db = DesktopDatabase.open(businesses.dbFile(b.id))
                                        try { db.khataDao().deleteSummary() } finally { db.close() }
                                    }
                                }
                                // In the owner's words, the reason to errors.log: "Not saved … (an English sentence)" said a read as a save.
                                unreadable = summary.exceptionOrNull()?.let { DeskKit.note("Reading a shop before its delete", it); words.text(W.business_figures_unknown) }
                                deleting = b to summary.getOrNull()
                            }
                        }, tint = c.owedToMe)
                    }
                }
                Spacer(Modifier.height(6.dp))
                // A new business: its name, then Add (the label names the box; the example stays its hint).
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FluentField(newName, { newName = it; problem = null }, Modifier.weight(1f), label = word(W.business_add),
                        placeholder = word(W.business_name_hint),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { add() }))
                    FluentButton(word(W.business_add), { add() }, kind = ButtonKind.ACCENT, icon = "ic_add_plain", enabled = !saving.busy)
                }
                problem?.let { StatusText(it, bad = true) }
            }
        }
    }

    renaming?.let { b ->
        var name by remember(b) { mutableStateOf(shown(b)) }
        val close = { renaming = null }
        AppDialog(onCloseRequest = close, onPreviewKeyEvent = escCloses(close), title = word(W.business_rename),
            state = rememberDialogState(width = fitW(460.dp), height = fitH(280.dp))) {
            DialogFrame(word(W.business_rename), onClose = close, footer = {
                CancelButton(close, kind = ButtonKind.STANDARD)
                FluentButton(word(W.save), {
                    val typed = name
                    saving.run(scope) {
                        withContext(Dispatchers.IO) {
                            businesses.rename(b.id, typed)
                            settingsOf(b.id).setBusinessName(typed)
                        }
                        renaming = null; version++
                        onRenamed(b.id)
                    }
                }, kind = ButtonKind.ACCENT, enabled = name.isNotBlank() && !saving.busy)
            }) {
                FluentField(name, { name = it }, Modifier.fillMaxWidth(), label = word(W.business_name))
            }
        }
    }

    deleting?.let { (b, summary) ->
        val name = shown(b)
        // Its own currency sign, read once and off the window's thread.
        var sign by remember(b) { mutableStateOf<String?>(null) }
        LaunchedEffect(b) { sign = withContext(Dispatchers.IO) { runCatching { settingsOf(b.id).currency() }.getOrNull() } }
        var typed by remember(b) { mutableStateOf("") }
        val close = { if (!busy) deleting = null }
        val title = word(W.business_delete_confirm_title, name)
        AppDialog(onCloseRequest = close, onPreviewKeyEvent = escCloses(close), title = title,
            state = rememberDialogState(width = fitW(520.dp), height = fitH(420.dp))) {
            DialogFrame(title, onClose = close, footer = {
                CancelButton(close, kind = ButtonKind.STANDARD, enabled = !busy)
                FluentButton(word(W.delete_forever), {
                    // Off the window's thread (R43/R75): it may open the book and say goodbye to the relays.
                    busy = true
                    scope.launch {
                        val failed = withContext(Dispatchers.IO) { runCatching { businesses.delete(b.id) }.exceptionOrNull() }
                        problem = failed?.let {
                            DeskKit.note("Deleting a shop", it)
                            if (it is Businesses.BookInUse) words.text(W.business_delete_busy) else failText(words, it)
                        }
                        busy = false
                        deleting = null; version++
                    }
                }, kind = ButtonKind.DANGER, enabled = !busy && typed.trim() == name.trim())
            }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // The computer's own words: this computer and its daily copies, the chosen folder left alone
                    // (the phone's said "this phone" and "Drive backup").
                    val ownSign = sign
                    if (summary != null && ownSign != null) Text(
                        word(W.business_delete_confirm_body_pc,
                            summary.partyCount,
                            // Which way that shop's net runs, in that shop's own sign (25 Oct 2026, the audit;
                            // the phone's rule of 23 Oct): it printed unsigned, in the open shop's currency.
                            word(com.innovation313.roshankhata.screens.balanceSideWord(summary.netBalance)) + " " +
                                Format.moneyLtr(summary.netBalance, ownSign)),
                        color = c.ink, fontSize = 14.sp
                    )
                    else unreadable?.let { Text(it, color = c.owedToMe, fontSize = 14.sp) }
                    FluentField(typed, { typed = it }, Modifier.fillMaxWidth(), label = word(W.business_delete_type_hint, name))
                }
            }
        }
    }
}
