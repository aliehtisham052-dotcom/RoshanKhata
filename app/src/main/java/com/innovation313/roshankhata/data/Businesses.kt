package com.innovation313.roshankhata.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The register of businesses, and which one is open.
 *
 * Separation is by FILE, not by column: each business owns a whole database
 * file of its own, and nothing else. No table gained a businessId, no query
 * gained a WHERE clause — a query physically cannot see another shop's rows,
 * because they are not in the file it is reading. The strongest wall between
 * two ledgers is the one the query language cannot cross.
 *
 * The first business keeps the original file name, "roshan_khata.db". Every
 * ledger written before this feature existed is therefore, byte for byte,
 * Business 1 — no migration ran, nothing was copied, nothing could be lost
 * in a step that never happened.
 *
 * The registry itself is deliberately tiny: id, display name, file name.
 * Everything a business actually contains lives in its own database file;
 * this is only the list on the cupboard door saying which ledgers exist.
 */
object Businesses {

    /** The file every pre-multi-business install already has. */
    const val LEGACY_FILE = "roshan_khata.db"

    private const val PREFS = "businesses"
    private const val KEY_LIST = "list"
    private const val KEY_ACTIVE = "active"
    /** The highest id ever given out, kept past deletes so an id is never handed out twice. */
    private const val KEY_HIGHEST = "highest_id"
    /** A list that could not be read whole, kept as it was before it was written over. */
    private const val KEY_ASIDE = "list_unreadable"

    data class Business(
        val id: Long,
        /** Registry display name. Null for Business 1 — its name keeps coming
         *  from BusinessProfile, exactly as before this feature. */
        val name: String?,
        /** Database file name, unique per business, never reused. */
        val file: String
    )

    /**
     * Through the APPLICATION's context, never a screen's (2 Dec 2026, BC-600, the StrictMode watch: this line was the
     * first app frame of a main-thread disk read in 394 of 449 cases). A screen's own context keeps its own table of
     * preference paths, so the first time each screen asked for this file Android checked the shared_prefs folder on the
     * disk (getPreferencesDir's exists()), on the main thread — and every KhataDatabase.get() asks for it. The
     * application's context looks the path up once per process (warmed off the main thread in RoshanKhataApp), and the
     * file, the values and the one in-memory copy are the very same: SharedPreferences are cached per file, process-wide.
     */
    private fun prefs(context: Context) =
        (context.applicationContext ?: context).getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /**
     * Every business, Business 1 first.
     *
     * An install that has never touched multi-business has no registry at
     * all; it is answered as the single legacy business without writing
     * anything. The registry is written by [create], [ensure], [rename] and
     * [delete]; a phone with one shop that is never renamed here has no file.
     */
    fun list(context: Context): List<Business> =
        // A corrupt registry never locks the owner out: what cannot be read is left out, Business 1 is always there.
        ShopRegister.read(prefs(context).getString(KEY_LIST, null), LEGACY_FILE).rows.map { Business(it.id, it.name, it.file) }

    /** The open business. Falls back to Business 1 if the stored id is gone. */
    fun active(context: Context): Business {
        // A read-only phone has exactly one book open, the owner's copy, in a
        // file of its own. Its own businesses (if it had any) stay untouched
        // and come back the moment it stops being a viewer.
        if (ViewerMode.isOn(context)) return ViewerMode.business
        val id = prefs(context).getLong(KEY_ACTIVE, 1L)
        val all = list(context)
        return all.firstOrNull { it.id == id } ?: all.first()
    }

    /** The database file the app should have open right now. */
    fun activeDbFile(context: Context): String = active(context).file

    /**
     * Make sure a business with this exact id exists, and return it.
     *
     * [create] hands out the next free id, which is right when the owner adds
     * a shop and wrong when a shop is being recovered: a shop discovered on
     * Drive already HAS an id, written into the name of its backup file, and
     * putting it back under a different one would point it at the wrong file
     * forever. Recovery therefore names its own id, and creation does not.
     *
     * Existing businesses are left exactly as they are — a recovery must never
     * quietly rename a shop that is already on this phone.
     */
    @Synchronized
    fun ensure(context: Context, id: Long, name: String?): Business {
        list(context).firstOrNull { it.id == id }?.let { return it }
        val file = if (id == 1L) LEGACY_FILE else "roshan_khata_b$id.db"
        val fresh = Business(id, name?.trim(), file)
        save(context, list(context) + fresh)
        if (!name.isNullOrBlank()) BusinessProfile.setNameOf(context, id, name)
        return fresh
    }

    /**
     * Add a business. Its file name embeds its id and an id is never reused,
     * so two businesses can never point at one file — the separation the
     * whole feature exists for is decided here, once, and nowhere else.
     *
     * The name is written straight into the new business's own profile too,
     * so the moment it is opened its header and its invoices already carry
     * it — the registry copy is only the fallback.
     *
     * [above]: a number the new one must be past (24 Dec 2026, R3a-01): the highest on the owner's Drive. A Drive shop brought in
     * as new was given the number of the next Drive shop to come, which was then restored over it.
     */
    @Synchronized
    fun create(context: Context, name: String, above: Long = 0L): Business {
        val all = list(context)
        // Past every id this phone ever gave out, not only the ones still listed (21 Oct 2026, the
        // critical review): a deleted shop's number went to the next new shop, and with it the old
        // shop's daily copies, signatures and Drive backup name.
        // Past every book on the disk too: a shop whose row could not be read is off the list, its book is not.
        val id = maxOf(all.maxOf { it.id }, prefs(context).getLong(KEY_HIGHEST, 0L), above, ShopRegister.highestIn(context.databaseList().toList())) + 1
        keep(context, "highest id") { putLong(KEY_HIGHEST, id) }
        val fresh = Business(id, name.trim(), "roshan_khata_b$id.db")
        save(context, all + fresh)
        BusinessProfile.setNameOf(context, id, name)
        return fresh
    }

    /**
     * A shop made for a restore that then failed goes again, once [back] is the open one (24 Dec 2026, R3a-02): it stood empty in
     * the list, the phone stayed on it, and "Open the book" showed an owner nothing. Only one with nothing in it, never on a guess.
     */
    fun takeBack(context: Context, made: Long, back: Long) {
        if (active(context).id != back) switchTo(context, back)
        val shop = list(context).firstOrNull { it.id == made } ?: return
        val book = context.getDatabasePath(shop.file)
        if (canDelete(context, made) && (!book.isFile || Snapshots.ledgerRows(book) == 0L)) delete(context, made, sharingAsked = true)
    }

    /** Rename everywhere a name lives: the business's own profile and the registry. */
    @Synchronized
    fun rename(context: Context, id: Long, name: String) {
        save(context, list(context).map { if (it.id == id) it.copy(name = name.trim()) else it })
        BusinessProfile.setNameOf(context, id, name)
    }

    /** What the switcher shows: the shop's own profile name first, registry as fallback. */
    fun displayName(context: Context, b: Business): String? =
        BusinessProfile.nameOf(context, b.id) ?: b.name

    /**
     * The naming pattern every per-business key and file follows: nothing
     * for Business 1 — its keys and files predate this feature and must
     * keep their names — and "_b<id>" for everyone else. One definition,
     * so no two features can disagree about what belongs to whom.
     *
     * Split into a pure by-id form and the active-business convenience that
     * everywhere else already calls, so [delete] can name a business's own
     * keys without needing that business to be the open one.
     */
    fun suffixFor(id: Long): String = BusinessKeys.suffixFor(id)

    fun suffix(context: Context): String = suffixFor(active(context).id)

    /**
     * Open a different business.
     *
     * The database singleton is closed here, inside the same lock that
     * [KhataDatabase.get] builds under, so there is no moment where a caller
     * can be handed the old shop's ledger after the switch has been asked
     * for. The next get() opens the new file.
     *
     * BLOCKING: a commit, a Room close under a lock, notice cancelling — never call it on the main thread
     * (BC-246, the ANR audit). Screens call [switchOffMain]; this body stays callable from a thread that is
     * already off main (tests, workers).
     */
    fun switchTo(context: Context, id: Long) {
        require(list(context).any { it.id == id }) { "unknown business $id" }
        val left = active(context).id
        keep(context, "open shop") { putLong(KEY_ACTIVE, id) }
        // The shop being left gets its Drive backup by its own id, as the open shop does when the app
        // leaves the screen (23 Oct 2026, the review, R21). Only enqueued here; never a reason to stop a switch.
        if (left != id && !ViewerMode.isOn(context)) {
            runCatching { AutoBackup.afterLeaving(context, left) }
            // And its customers' pages (22 Dec 2026, H1-04).
            runCatching { CustomerLinkSync.soon(context, left) }
        }
        KhataDatabase.closeActive()
        LiveRunner.bookChanged(context)
        // Photo caches are keyed by party id, and party ids repeat across
        // businesses — a warm cache would put one shop's faces on another's
        // customers. See PartyPhoto.dropCaches.
        PartyPhoto.dropCaches()
        // The notices in the shade were the left shop's (3 Nov 2026 audit, M21): its counts, its names, under the
        // other shop's screens. The next sweep says the open shop's own. Only the sweep's and the automations' (22 Dec 2026,
        // H3-18): a payment heard a minute ago, an heir's request or a finished download is not the left shop's to take down.
        runCatching {
            val shade = androidx.core.app.NotificationManagerCompat.from(context)
            (com.innovation313.roshankhata.ReminderWorker.OPEN_SHOP_IDS + com.innovation313.roshankhata.AutomationWorker.IDS).forEach { shade.cancel(it) }
            // The shop now open is no longer one of "the others", whose notices send the owner to the switcher.
            com.innovation313.roshankhata.ReminderWorker.otherShopIds(id).forEach { shade.cancel(it) }
        }
    }

    /**
     * [switchTo] on Dispatchers.IO, every step in its own order: the caller (a screen's scope on any
     * dispatcher) does only its UI step afterwards. Throws what [switchTo] throws, so the caller can say
     * "not saved" (BC-246).
     */
    suspend fun switchOffMain(context: Context, id: Long) {
        withContext(Dispatchers.IO) { switchTo(context.applicationContext, id) }
    }

    /**
     * Whether [id] is even offered for delete.
     *
     * Business 1 can never be deleted — it is the ledger every install
     * already had before this feature existed, not a "shop created" in the
     * sense this feature means, and its file/keys are shared with things
     * that are not per-business at all (App Lock, Drive sign-in). Nor can
     * the OPEN business be deleted: its database file has a live Room
     * instance on it, and removing a file out from under an open connection
     * is not a risk worth taking. Switch away first, then delete.
     *
     * A useful side effect of the first rule: since the registry always
     * keeps Business 1, refusing to delete it also means "there must always
     * be one book left" is true by construction — no separate count check
     * is needed here.
     */
    fun canDelete(context: Context, id: Long): Boolean =
        id != 1L && id != active(context).id

    /**
     * A business's own numbers, read without switching to it — for the
     * delete confirmation, which must show what is about to be lost before
     * asking the owner to type the shop's name.
     *
     * Opens a Room instance of its own, straight onto the business's file,
     * and closes it again once the one query is answered. This is
     * deliberately NOT [KhataDatabase.get] — that call is reserved for the
     * ACTIVE business only, and a preview read of some other shop's numbers
     * must never be able to touch (or be confused with) the instance a
     * live screen is holding.
     *
     * Through [KhataDatabase.openOther] (22 Dec 2026, audit B-05): it opened the
     * file without BookRecovery's helper, and Android's own one deletes a
     * damaged book as it opens it, before the owner had agreed to anything.
     * A damaged book is kept aside now and this THROWS: the caller says that
     * the figures are unknown.
     */
    suspend fun summaryOf(context: Context, business: Business): BusinessDeleteSummary =
        withContext(Dispatchers.IO) {
            // Never written to: there is nothing in it, and a look must not make its file.
            if (!context.applicationContext.getDatabasePath(business.file).exists()) {
                // Not there because it was set aside as damaged: its figures are unknown, not nought.
                if (BookRecovery.waits(context, business.file)) error("the book was set aside as damaged")
                return@withContext BusinessDeleteSummary(partyCount = 0, netBalance = 0.0)
            }
            val db = KhataDatabase.openOther(context, business) ?: error("the open shop's figures are not asked here")
            try {
                db.khataDao().deleteSummary()
            } finally {
                db.close()
            }
        }

    /**
     * Permanently removes a business from THIS PHONE: its ledger file, its
     * identity (profile text + its own stamp/QR/signature folder), its
     * customers' photos, its per-shop invoice/business-card settings, and
     * its backup bookkeeping — then its row in this registry, last, so
     * everything above can still be found by id while it is being removed.
     *
     * Requires [canDelete] to hold and fails loudly if it does not, rather
     * than silently doing nothing — a caller reaching this function is
     * expected to have already checked, and a delete that quietly no-ops
     * would be worse than one that crashes and gets noticed.
     *
     * Deliberately does NOT touch Drive. A shop's backup there, if any, is
     * left exactly where it was — "delete" is a promise about this phone,
     * and the owner may still want that copy, or may want to remove it
     * themselves. See [DriveBackup.clearLocalState].
     *
     * [sharingAsked]: the caller has already taken the heirs' copy and the customers' pages back, or the owner chose to
     * delete all the same (23 Dec 2026, R5a-01): asked here again it was a second wait of up to 20 s with the shop on the screen.
     */
    @Synchronized
    fun delete(context: Context, id: Long, sharingAsked: Boolean = false) {
        require(canDelete(context, id)) {
            "business $id cannot be deleted (either Business 1, or the business currently open)"
        }
        // Its notices go with it (3 Nov 2026 audit, M21): a deleted shop's names stayed in the shade. Only its own (23 Dec 2026,
        // R5a-17): a payment heard a minute ago in the open shop is not this shop's to take down.
        runCatching {
            val shade = androidx.core.app.NotificationManagerCompat.from(context)
            com.innovation313.roshankhata.ReminderWorker.otherShopIds(id).forEach { shade.cancel(it) }
        }
        val target = list(context).firstOrNull { it.id == id } ?: return

        // Read from the book while it is still there (23 Oct 2026, the review): a book that synced
        // through a relay says goodbye to it, as the computer's delete does, and the shop's bill
        // photos are found so they can go with it (they live in the shared bills folder, named only
        // in this file).
        KhataDatabase.openOther(context, target)?.let { db ->
            try {
                if (!sharingAsked) endSharing(context, db)
                leaveRelays(db)
                runCatching { kotlinx.coroutines.runBlocking { BillPhoto.forgetShop(context, db.khataDao(), id) } }
            } finally {
                db.close()
            }
        }

        // The ledger itself. deleteDatabase() also removes SQLite's
        // -wal/-shm/-journal companions — the framework's own way of
        // removing a database, not a hand-rolled guess at which suffixes
        // WAL mode happens to leave behind.
        context.deleteDatabase(target.file)

        // Identity: profile text, and its own biz_b<id>/ folder holding
        // whichever of stamp/QR/signature this shop had saved.
        context.deleteSharedPreferences("business_profile_b$id")
        File(context.filesDir, "biz_b$id").deleteRecursively()

        // Customer photos. Party ids repeat across files — file numbers
        // its own parties from 1 — so this shop's faces live in their own
        // folder and were never anywhere near Business 1's.
        File(context.filesDir, "party_photos_b$id").deleteRecursively()
        // Its customers' signatures on entries, and the app's own saved backups of it (23 Oct 2026).
        File(context.filesDir, "entry_signatures_b$id").deleteRecursively()
        File(context.filesDir, Backup.internalDirName(id)).deleteRecursively()

        // Per-shop feature toggles that live in prefs files of their own.
        context.deleteSharedPreferences("biz_card_b$id")
        context.deleteSharedPreferences("invoice_feature_settings_b$id")
        // Who was reminded when, and each customer's reminder step.
        context.deleteSharedPreferences("reminder_log_b$id")
        context.deleteSharedPreferences("send_log_b$id")
        context.deleteSharedPreferences("notebook_b$id")
        context.deleteSharedPreferences("hudhud_aliases_b$id")
        context.deleteSharedPreferences("hudhud_meant_b$id")
        context.deleteSharedPreferences("reminder_ladder_b$id")

        // Bookkeeping that lives as SUFFIXED KEYS inside shared prefs files
        // rather than files of its own (those files are also Business 1's
        // and App Lock's home, so they cannot simply be deleted whole).
        // Each owner clears its own keys, so this never has to duplicate
        // constants that only DriveBackup/BackupReminder truly own.
        DriveBackup.clearLocalState(context, id)
        BackupReminder.clear(context, id)
        AlertNotes.clear(context, id)
        // Hudhud's check list: the questions asked in this shop (16 Nov 2026, audit S-06).
        runCatching { com.innovation313.roshankhata.ui.HudhudCheck.forgetBusiness(context, id) }
        // Its daily copies too (21 Oct 2026): left behind, they were offered as "your copies" of
        // whichever shop came next. Named khata-b<id>-…db (Snapshots.list's rule).
        File(context.filesDir, "snapshots").listFiles { f -> f.name.startsWith("khata-b$id-") || f.name == "entries_b$id.mark" }?.forEach { it.delete() }
        // What it left in preference files that other shops share, and its poster photo (24 Nov 2026, stage 4).
        runCatching { forgetLeftovers(context, id, target.file) }
        // The highest id stays remembered, so this one is never given out again.
        keep(context, "highest id") { putLong(KEY_HIGHEST, maxOf(prefs(context).getLong(KEY_HIGHEST, 0L), id)) }

        // A restore of this shop cut short would have left its pictures' map; and what was written to be shared
        // (statements, invoices, receipts) may name its customers (22 Dec 2026, audit C-08).
        runCatching { ImageReattach.forget(context, id) }
        CacheSweep.all(context)

        // The registry row itself, last.
        save(context, list(context).filterNot { it.id == id })
    }

    /**
     * The keys a deleted shop left inside preference files that every shop shares (24 Nov 2026, the stage-4 audit: "delete
     * is a promise about this phone"): its poster words and WhatsApp number, its rate-list choices, its automations'
     * "said" marks, its seal and snapshot marks, the customer-link and live-sync notes that name its file, a long form's
     * kept text, the new-stock photo of its poster and its recycle-bin kinds. Every match is by [BusinessKeys], which never
     * takes a neighbour's key; an id is never reused, so nothing here could have been read by another shop — this is
     * only so that nothing of a deleted shop stays on the phone. Business 1 is never deleted and never matched.
     */
    internal fun forgetLeftovers(context: Context, id: Long, file: String) {
        if (id == 1L) return
        for (name in BusinessKeys.SHARED_FILES) {
            val p = (context.applicationContext ?: context).getSharedPreferences(name, Context.MODE_PRIVATE)
            val gone = p.all.keys.filter { BusinessKeys.owns(name, it, id, file) }
            if (gone.isNotEmpty()) p.edit().apply { gone.forEach { remove(it) } }.apply()
        }
        context.deleteSharedPreferences("bin_kinds" + BusinessKeys.suffixFor(id))
        File(File(context.filesDir, "poster"), "stock_$id.jpg").delete()
        BookRecovery.forget(context, file)
    }

    /**
     * What this book put in other hands is taken back before it is deleted or erased (8 Nov 2026 review, M91, M92):
     * Waris' vault is deleted on every relay (the heir's copy of the whole book stayed there) and every customer link
     * is stopped and its page taken off the server (it stayed online 180 days). Best effort, at most 20 s a shop;
     * what a relay did not reach stays in the book's own retry marks, which die with the book. So whether all of it came
     * back is the answer (22 Dec 2026, H7-08): false when a heirs' copy or a page may still be out there, for the caller to
     * say before the book goes. Off the main thread.
     */
    fun endSharing(context: Context, db: KhataDatabase): Boolean =
        runCatching {
            kotlinx.coroutines.runBlocking {
                kotlinx.coroutines.withTimeoutOrNull(20_000L) {
                    val dao = db.khataDao()
                    // A phone that only watches the heirs (22 Dec 2026, H7-05) leaves the copy to the phone that looks after
                    // them: erasing it must not take their way in away. Its vault stays set here, so the answer is false.
                    runCatching { Waris.Owner(WarisAndroid.BookStore(dao)).let { if (it.asking() == null) it.turnOff() } }
                    runCatching {
                        if (CustomerLink.stopAll(dao) > 0 || dao.allSettingsForBackup().any { it.key.startsWith(CustomerLink.GONE) }) {
                            val scope = db.openHelper.databaseName ?: return@runCatching
                            CustomerLink.flush(dao, CustomerLinkSync.Prefs(context), scope, CustomerLinkSync.look(context), null)
                        }
                    }
                    !Waris.Owner(WarisAndroid.BookStore(dao)).offPending() && Waris.Owner(WarisAndroid.BookStore(dao)).state() == null &&
                        dao.allSettingsForBackup().none { it.key.startsWith(CustomerLink.GONE) }
                } ?: false
            }
        }.getOrDefault(false)

    /**
     * How the sharing of some shops ended, by their names. [left]: something may still be out there, or the book cannot be
     * opened to ask it. [ended]: it had an heir's way in or customer pages and has none now, reached or not (24 Dec 2026,
     * R3a-04): a Cancel after this keeps the books, and the owner must know that his sharing is off.
     */
    class SharingEnd(val left: List<String>, val ended: List<String>) {
        /** This one, tried again after [first]: what ended then has nothing left to end now, and is still told. */
        fun after(first: SharingEnd?) = SharingEnd(left, (first?.ended.orEmpty() + ended).distinct())
    }

    /** [endSharing] for every shop on this phone, before an erase; what stays and what ended is said, never passed over in silence. */
    suspend fun endSharingEverywhere(context: Context): SharingEnd {
        val open = active(context)
        val ends = list(context).map { b ->
            if (b.id != open.id) endSharingOf(context, b)
            else runCatching { KhataDatabase.get(context).let { endOne(context, it, b) } }.getOrDefault(SharingEnd(emptyList(), emptyList()))
        }
        return SharingEnd(ends.flatMap { it.left }, ends.flatMap { it.ended })
    }

    /** [endSharing] for a shop that is not open, before it is deleted. Off the main thread. */
    suspend fun endSharingOf(context: Context, b: Business): SharingEnd {
        val db = runCatching { KhataDatabase.openOther(context, b) }.getOrNull() ?: return SharingEnd(listOf(shownName(context, b)), emptyList())
        return try { endOne(context, db, b) } finally { runCatching { db.close() } }
    }

    private suspend fun endOne(context: Context, db: KhataDatabase, b: Business): SharingEnd {
        val had = shares(db)
        val name = listOf(shownName(context, b))
        return SharingEnd(left = if (endSharing(context, db)) emptyList() else name, ended = if (had && !shares(db)) name else emptyList())
    }

    private fun shownName(context: Context, b: Business): String =
        displayName(context, b) ?: Digits.string(context.resources, com.innovation313.roshankhata.R.string.business_numbered, b.id)

    /** Whether this book has an heir's vault or a customer's page now. */
    private suspend fun shares(db: KhataDatabase): Boolean = runCatching {
        val dao = db.khataDao()
        Waris.Owner(WarisAndroid.BookStore(dao)).state() != null || dao.allSettingsForBackup().any { it.key.startsWith(CustomerLink.PREFIX) && !it.value.isNullOrBlank() }
    }.getOrDefault(false)

    /**
     * The relays are told this phone is done with [db]'s live book (best effort, at most 5 s): a
     * shop deleted or erased here must not keep a computer leaving it parcels, and ringing, for a
     * week. A book that never synced returns at once. Off the main thread.
     */
    fun leaveRelays(db: KhataDatabase) {
        runCatching {
            kotlinx.coroutines.runBlocking { kotlinx.coroutines.withTimeoutOrNull(5_000L) { LiveCloud.leaveAll(db.syncSql()) } }
        }
    }

    /** [leaveRelays] for every shop on this phone, the open one through [KhataDatabase.get] (an erase). */
    fun leaveRelaysAll(context: Context) {
        val open = active(context)
        runCatching { val d = KhataDatabase.get(context); endSharing(context, d); leaveRelays(d) }
        for (b in list(context)) {
            if (b.id == open.id) continue
            val db = runCatching { KhataDatabase.openOther(context, b) }.getOrNull() ?: continue
            try { endSharing(context, db); leaveRelays(db) } finally { runCatching { db.close() } }
        }
    }

    private fun save(context: Context, all: List<Business>) {
        val raw = prefs(context).getString(KEY_LIST, null)
        val damaged = ShopRegister.read(raw, LEGACY_FILE).damaged
        keep(context, "list") {
            // What could not be read is not written over without a copy of it (R5a-18).
            if (damaged) putString(KEY_ASIDE, raw)
            putString(KEY_LIST, ShopRegister.write(all.map { ShopRegister.Row(it.id, it.name, it.file) }))
        }
    }

    /**
     * commit(), not apply(): the registry is the map to every ledger on the phone, worth waiting one disk write for. And its answer
     * is heard (23 Dec 2026, R5a-03): on a full phone the memory held the new shop until the app was closed, then its book lay on
     * the disk with no way to it. Not written: the memory is put back as the disk has it, and this THROWS, so the caller says "not saved".
     */
    private fun keep(context: Context, what: String, change: android.content.SharedPreferences.Editor.() -> Unit) {
        val p = prefs(context)
        val before = p.all
        val edit = p.edit()
        edit.change()
        if (edit.commit()) return
        p.edit().apply {
            for (key in listOf(KEY_LIST, KEY_ACTIVE, KEY_HIGHEST, KEY_ASIDE)) when (val old = before[key]) {
                is String -> putString(key, old)
                is Long -> putLong(key, old)
                else -> remove(key)
            }
        }.apply()
        throw java.io.IOException("the register of shops was not written: $what")
    }
}
