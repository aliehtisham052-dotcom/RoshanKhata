package com.innovation313.roshankhata.data

import android.content.Context
import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.drive.Drive
import com.google.api.services.drive.DriveScopes
import com.google.api.services.drive.model.File as DriveFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Backup to the user's OWN Google Drive.
 *
 * The whole design turns on one principle: this is the owner's data, kept in
 * the owner's Drive. We do not run a server, we do not hold anyone's ledger, we
 * never see the file. Google signs the owner in; the backup goes to their
 * Drive; if we vanished tomorrow the file would still be theirs. For an app
 * that records who owes whom — nobody else's business — that is the honest
 * arrangement, and the cheap one: no server to run, nothing to leak.
 *
 * The file lives in Drive's "appDataFolder" — a private space tied to this app.
 * It does not clutter the owner's normal Drive, it cannot be opened or broken
 * by another app, and it still costs them nothing worth counting: a backup is a
 * few kilobytes against fifteen free gigabytes.
 *
 * ONE FILE, updated in place. Every backup rewrites the CONTENT of the same Drive
 * file (same file id) rather than piling up dated copies, so the owner never has
 * to wonder which is newest. Drive swaps the bytes on its side, so there is no
 * window with the file empty or missing; if the connection drops mid-upload the
 * previous good backup is still there. Only the first backup creates the file.
 */
object DriveBackup {

    /**
     * The scope requested: appdata only.
     *
     * NOT full Drive access. We ask for the narrowest permission that does the
     * job — the app's own private folder, nothing else. We cannot read the
     * owner's documents, photos, or anything they did not put here, and the
     * consent screen says exactly that. Asking for more than the task needs is
     * how trust is quietly spent.
     */
    val SCOPE = DriveScopes.DRIVE_APPDATA

    // The images archive (imagesName) is its own file beside the text backup so the
    // routine text backup stays small and an owner who never turns images on
    // never uploads one. Same single-file, replace-in-place discipline as the
    // text backup — one archive, always the latest, no dated pile-up.
    private const val APP_DATA_FOLDER = "appDataFolder"

    // The owner's choice of whether a Drive backup also carries images. OFF by
    // default and remembered between visits, because images are heavy and the
    // decision to send customer photos to the cloud is the owner's to make once
    // and keep — not something to re-ask on every backup.
    private const val PREFS = "roshan_khata_prefs"
    private const val KEY_BACKUP_IMAGES = "drive_backup_images"
    private const val KEY_AUTO_BACKUP = "drive_auto_backup"
    private const val KEY_LAST_SIG = "drive_last_backup_signature"
    private const val KEY_IMAGES_DIRTY = "drive_images_dirty"
    private const val KEY_IMAGES_SIG = "drive_images_signature"
    private const val KEY_LAST_COUNT = "drive_last_backup_entry_count"
    private const val KEY_PENDING_MD5 = "drive_pending_md5"
    /** The number this shop's files bear on Drive, when it is not the shop's own ([ownNumber]). */
    private const val KEY_NUMBER = "drive_number"

    // ---------- Two phones, one backup file ----------
    //
    // A shop's backup is ONE file on Drive, replaced on every upload. That is
    // safe while one phone writes it. The day the same book is being written
    // on two phones — the owner restored it on a second phone and kept using
    // the first, or a helper's phone was made a normal one and restored the
    // owner's backup — each upload silently replaces the other phone's, and
    // whichever entries were made on the phone that uploaded first are gone
    // from Drive without a word. Nothing on either phone looks wrong until
    // the day a restore is needed.
    //
    // So before replacing the file, this phone checks that the file is still
    // the one IT last put there (or last restored from). If another phone has
    // written it since, the upload stops and the owner is asked: the backup
    // screen says when and from which phone, and replaces it only on a yes.
    // An automatic backup never answers for him — it stops and says so once.
    //
    // What travels: a random id made on this phone for this purpose alone,
    // and the phone's model name, stored as private properties of the
    // owner's own backup file on his own Drive. Nothing is sent anywhere else.
    private const val KEY_SEEN_AT = "drive_seen_modified"
    private const val KEY_SENT_AT = "drive_sent_at"
    private const val KEY_CONFLICT_TOLD = "drive_conflict_told"
    private const val KEY_DEVICE = "drive_device_id"
    private const val PROP_DEVICE = "device"
    private const val PROP_DEVICE_NAME = "deviceName"
    /** The shop's name, kept on the Drive file itself so the restore list never downloads a book for it (8 Nov 2026 review, M7). */
    private const val PROP_SHOP = "shop"

    /** The upload was stopped: another phone wrote this shop's backup last. */
    class OtherPhoneBackup(val at: Long, val device: String?) :
        IllegalStateException("Another phone backed up this shop last")

    /**
     * Has the backup on Drive been written by some other phone since this
     * one last saw it? Pure, so the rule itself is tested (TwoPhoneGuardTest).
     *
     *  - This phone has seen the file before ([seenAt] > 0): it is someone
     *    else's exactly when it has changed since. This is the strong test,
     *    and it also catches a phone running an older version of the app,
     *    which replaces the content without leaving its mark.
     *  - Never seen, but the file carries a mark: it is ours only if the
     *    mark is this phone's.
     *  - Never seen and unmarked (written before this check existed): a
     *    phone that has backed up before is taken to be its author, so
     *    nobody updating the app is stopped over his own backup; a phone
     *    that never has is looking at somebody else's file.
     */
    internal fun writtenElsewhere(
        seenAt: Long,
        remoteAt: Long,
        remoteDevice: String?,
        myDevice: String,
        backedUpBefore: Boolean
    ): Boolean = when {
        seenAt > 0L -> remoteAt != seenAt
        remoteDevice != null -> remoteDevice != myDevice
        else -> !backedUpBefore
    }

    /**
     * Is the file on Drive this phone's own upload whose answer never came (22 Dec 2026, audit D-05)? The upload went
     * through, the connection dropped before the reply, and the file's new time then looked like another phone's. The MD5
     * of what was being sent is kept until the answer comes ([KEY_PENDING_MD5]); Drive says the MD5 of what it holds.
     * The mark alone would not do: an older version on another phone leaves it in place (TwoPhoneGuardTest).
     */
    internal fun isOwnLostUpload(pendingMd5: String?, remoteMd5: String?): Boolean =
        !pendingMd5.isNullOrBlank() && pendingMd5.equals(remoteMd5, ignoreCase = true)

    /** The new backup did not read back ([Backup.readsBack]): nothing was sent, the older one on Drive stands. */
    class Unreadable : IllegalStateException("The new backup could not be read back")

    /** Why Drive refused or could not be reached, for the words the owner reads (22 Dec 2026, audit H5-08). */
    fun failureOf(cause: Throwable?): DriveFailure {
        val http = generateSequence(cause) { it.cause }.filterIsInstance<com.google.api.client.http.HttpResponseException>().firstOrNull()
        val reason = (http as? com.google.api.client.googleapis.json.GoogleJsonResponseException)?.details?.errors?.firstOrNull()?.reason
        val signIn = generateSequence(cause) { it.cause }
            .any { it is com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAuthIOException }
        return DriveFailure.of(cause, http?.statusCode, reason, signIn)
    }

    private fun deviceId(context: Context): String {
        val p = prefs(context)
        p.getString(KEY_DEVICE, null)?.let { return it }
        val made = java.util.UUID.randomUUID().toString()
        p.edit().putString(KEY_DEVICE, made).commit()
        return made
    }

    /** "samsung SM-A125F", cut to fit a Drive property (124 bytes with its key). */
    private fun deviceName(): String =
        listOf(android.os.Build.MANUFACTURER, android.os.Build.MODEL)
            .filter { !it.isNullOrBlank() }
            .joinToString(" ")
            .take(40)

    private fun seenAt(context: Context, businessId: Long): Long =
        prefs(context).getLong(key(businessId, KEY_SEEN_AT), 0L)

    /**
     * Note the state of this shop's backup file that this phone now stands
     * on: after its own upload, and after restoring the open shop from Drive
     * (the restore screen calls this). The next upload compares against it.
     */
    fun rememberSeen(context: Context, modifiedAt: Long, businessId: Long = Businesses.active(context).id) {
        if (modifiedAt <= 0L) return
        prefs(context).edit().putLong(key(businessId, KEY_SEEN_AT), modifiedAt).apply()
    }

    /**
     * True the first time an automatic backup is stopped by a given backup
     * from another phone, false on every later run that meets the same one —
     * so the owner is told once per occurrence, not every day.
     */
    fun firstNoticeOf(context: Context, conflict: OtherPhoneBackup, businessId: Long = Businesses.active(context).id): Boolean {
        val k = key(businessId, KEY_CONFLICT_TOLD)
        if (prefs(context).getLong(k, 0L) == conflict.at) return false
        prefs(context).edit().putLong(k, conflict.at).apply()
        return true
    }

    /**
     * Per-business Drive file names and preference keys.
     *
     * One Drive account can hold several shops' backups now, so each shop's
     * files and bookkeeping carry its suffix — except Business 1, whose
     * names predate this feature: its file on Drive and its recorded state
     * must keep matching what earlier versions of the app already wrote.
     * Without this, a second shop's backup would silently OVERWRITE the
     * first's on Drive, which is the quiet way to lose a book.
     *
     * By id, never "whichever shop is open now" (23 Oct 2026, the review: a
     * switch in the seconds of an automatic backup uploaded one shop's book
     * under the other shop's file and marked the other as backed up). Every
     * upload resolves its shop once and passes that id through.
     */
    /**
     * The TEST build (package ".dev") writes its own files, "Dev_RoshanKhata_…", beside the shop's: both apps
     * share one Google account's app folder, and a test book confirmed past the two-phone question replaced the
     * shop's real backup (8 Nov 2026, the owner's photo). The Play app never reads a Dev_ file
     * (businessIdFromBackupName refuses it), and the test build reads only its own.
     */
    private val NAME_PREFIX = if (com.innovation313.roshankhata.BuildConfig.APPLICATION_ID.endsWith(".dev")) "Dev_" else ""

    private fun backupName(businessId: Long) =
        "${NAME_PREFIX}RoshanKhata_Backup${Businesses.suffixFor(businessId)}.txt"

    private fun imagesName(businessId: Long) =
        "${NAME_PREFIX}RoshanKhata_Images${Businesses.suffixFor(businessId)}.zip"

    /** The number [businessId]'s own files bear on this Drive. Only for what THIS phone puts there; another phone's are read by theirs. */
    private fun ownNumber(context: Context, businessId: Long): Long = prefs(context).getLong(key(businessId, KEY_NUMBER), businessId)

    /** A backup too small for the photos already there: nothing was sent ([BackupShrink.photosTooFar]). */
    class FewerPhotos : IllegalStateException("Drive holds far more photos than this phone")

    private fun prefs(context: Context) =
        (context.applicationContext ?: context).getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun key(businessId: Long, base: String) = base + Businesses.suffixFor(businessId)

    /**
     * A per-business switch, falling back to what the owner already chose.
     *
     * A new business starts with no answer of its own stored. Reading that as
     * "off" is what silently dropped images from a second shop's backups: the
     * owner had turned images on, saw no reason to think otherwise, and the
     * archive was never made. An unanswered question is not a "no" — so until
     * this business is given its own answer, it uses Business 1's, which is
     * the answer the owner actually gave.
     */
    private fun switchFor(context: Context, base: String, default: Boolean, businessId: Long): Boolean {
        val p = prefs(context)
        val own = key(businessId, base)
        // contains(), not getBoolean(..., default): the difference between
        // "chosen false" and "never chosen" is the whole point here.
        if (p.contains(own)) return p.getBoolean(own, default)
        return p.getBoolean(base, default)
    }

    /**
     * Forgets this business's own include-images / auto-backup choices and
     * its last-upload signature. Called only when the business itself is
     * being deleted.
     *
     * Deliberately does NOT touch anything on Drive — a shop's backup file
     * there is left exactly where it was. "Delete" removes the shop from
     * this phone; the owner's Drive is theirs to manage separately, and an
     * old backup sitting unused there costs them nothing worth chasing.
     */
    fun clearLocalState(context: Context, businessId: Long) {
        val suffix = Businesses.suffixFor(businessId)
        prefs(context).edit()
            .remove(KEY_BACKUP_IMAGES + suffix)
            .remove(KEY_AUTO_BACKUP + suffix)
            .remove(KEY_LAST_SIG + suffix)
            .remove(KEY_IMAGES_DIRTY + suffix)
            .remove(KEY_IMAGES_SIG + suffix)
            .remove(KEY_LAST_COUNT + suffix)
            .remove(KEY_SEEN_AT + suffix)
            .remove(KEY_CONFLICT_TOLD + suffix)
            .remove(KEY_PENDING_MD5 + suffix)
            .remove(KEY_NUMBER + suffix)
            .remove(KEY_SENT_AT + suffix)
            .apply()
    }

    fun includeImages(context: Context, businessId: Long = Businesses.active(context).id): Boolean =
        switchFor(context, KEY_BACKUP_IMAGES, false, businessId)

    fun setIncludeImages(context: Context, enabled: Boolean) {
        (context.applicationContext ?: context).getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(key(Businesses.active(context).id, KEY_BACKUP_IMAGES), enabled).apply()
    }

    /**
     * Whether automatic daily backup is on. OFF by default — an automatic upload
     * of the owner's books to the cloud is a decision they make deliberately,
     * not one taken on their behalf. Once on, the daily worker backs up on its
     * own when a backup is genuinely due.
     */
    fun autoBackup(context: Context, businessId: Long = Businesses.active(context).id): Boolean =
        switchFor(context, KEY_AUTO_BACKUP, false, businessId)

    /**
     * Has this business ever been ASKED about automatic backup — and answered?
     *
     * Not the same question as [autoBackup], which returns false both for a
     * deliberate no and for a shop that was never asked. Only the second of
     * those is worth putting a question in front of; asking again after a no
     * would be nagging, and that is how a switch gets turned off for good.
     *
     * Reads this business's OWN key only. A second shop deserves the offer in
     * its own right: its books are separate, and so is its backup.
     */
    fun autoBackupAnswered(context: Context): Boolean =
        prefs(context).contains(key(Businesses.active(context).id, KEY_AUTO_BACKUP))

    fun setAutoBackup(context: Context, enabled: Boolean) {
        (context.applicationContext ?: context).getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(key(Businesses.active(context).id, KEY_AUTO_BACKUP), enabled).apply()
    }

    /**
     * A cheap fingerprint of the ledger's current state — how many entries
     * exist and when the most recent one is dated. If this is unchanged since
     * the last successful backup, nothing worth re-uploading has happened, so
     * the automatic backup skips the trip. It is not a perfect change detector
     * (two edits that cancel out could match), but it is honest about the
     * common cases — a new entry, a deletion, a later transaction — and costs
     * nothing. The manual "Back up now" button ignores this entirely and always
     * uploads.
     */
    private fun currentSignature(count: Int, lastActivity: Long): String =
        "$count:$lastActivity"

    /**
     * The backup's own content, hashed (21 Oct 2026, the critical review): the
     * count-and-newest-entry signature above missed every change that was not
     * a khata entry — the cashbook, the counter's walk-in sales, cheques,
     * bills, plans, products, an edited amount — and such a day was never
     * backed up. The file's own export time is left out, so an unchanged book
     * hashes the same.
     */
    private fun contentSignature(file: java.io.File): String {
        // Streamed (8 Nov 2026 review, L144): a 197 MB backup was read whole into memory for every automatic run.
        val content = BackupSum.Content()
        file.inputStream().use { input ->
            val buf = ByteArray(65536)
            while (true) { val r = input.read(buf); if (r < 0) break; content.write(buf, 0, r) }
        }
        return content.done()
    }

    /** The MD5 of a file, streamed, as Drive writes its md5Checksum. */
    private fun md5Of(file: File): String {
        val md = java.security.MessageDigest.getInstance("MD5")
        file.inputStream().buffered(64 * 1024).use { i -> val buf = ByteArray(64 * 1024); while (true) { val n = i.read(buf); if (n < 0) break; md.update(buf, 0, n) } }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun imagesDirty(context: Context, businessId: Long): Boolean =
        (context.applicationContext ?: context).getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(key(businessId, KEY_IMAGES_DIRTY), false)

    private fun lastImagesSignature(context: Context, businessId: Long): String? =
        (context.applicationContext ?: context).getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(key(businessId, KEY_IMAGES_SIG), null)

    private fun markImages(context: Context, businessId: Long, ok: Boolean, signature: String?) {
        (context.applicationContext ?: context).getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().apply {
            putBoolean(key(businessId, KEY_IMAGES_DIRTY), !ok)
            if (ok && signature != null) putString(key(businessId, KEY_IMAGES_SIG), signature)
        }.apply()
    }

    private fun lastSignature(context: Context, businessId: Long): String? =
        (context.applicationContext ?: context).getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(key(businessId, KEY_LAST_SIG), null)

    private fun rememberSignature(context: Context, signature: String, businessId: Long) {
        (context.applicationContext ?: context).getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(key(businessId, KEY_LAST_SIG), signature).apply()
    }

    /**
     * 8 Nov 2026 review (C3): an automatic backup must never put a near-empty book over a good one right after
     * the book was lost and rebuilt. Two guards: none while [BookRecovery.holdsBackup] (until the owner has read
     * the notice), and none when the entry count fell below half of what the last upload held. The owner's own
     * "Back up now" is never refused and resets the count ([rememberCount]).
     */
    private fun shrunkTooFar(context: Context, businessId: Long, count: Int): Boolean {
        // The rebuilt-book hold has its own notice (BookRecovery); this one is said nowhere else.
        // Asked of this shop's own book: another shop's damaged one holds nothing here (22 Dec 2026, B-04).
        val book = Businesses.list(context).firstOrNull { it.id == businessId }?.file ?: return true
        if (BookRecovery.holdsBackup(context, book)) return true
        val before = prefs(context).getInt(key(businessId, KEY_LAST_COUNT), 0)
        if (!BackupShrink.tooFar(before, count)) return false
        // 21 Dec 2026 review (M2, BC-1572): the skip used to be silent, so a week of nightly backups could be
        // missed without a word. It leaves a bell row now (HomeAlerts), until a newer backup exists.
        AlertNotes.backupShrank(context, businessId)
        return true
    }

    /**
     * A backup of this shop stands on Drive as of now. With a time of its own beside the shop's "last backup" (24 Dec 2026,
     * R3a-17): a file saved on the phone at nine in the evening held the night's Drive backup back for twenty hours.
     */
    fun recordSent(context: Context, businessId: Long) {
        BackupReminder.recordBackupOf(context, businessId)
        prefs(context).edit().putLong(key(businessId, KEY_SENT_AT), System.currentTimeMillis()).apply()
    }

    /** When this shop last went to Drive; 0 never. Of a phone from before [recordSent], its last backup if it has one there. */
    internal fun sentAt(context: Context, businessId: Long): Long = prefs(context).getLong(key(businessId, KEY_SENT_AT), -1L).let {
        if (it >= 0L) it else if (seenAt(context, businessId) > 0L) BackupReminder.lastBackupAtOf(context, businessId) else 0L
    }

    fun rememberCount(context: Context, businessId: Long, count: Int) {
        prefs(context).edit().putInt(key(businessId, KEY_LAST_COUNT), count).apply()
    }

    /**
     * The owner shrank the book himself (21 Dec 2026 review, M2, BC-1572): a restore he confirmed (a backup, a
     * daily copy, a pairing), Empty bin, Delete forever or the bin's 30-day sweep. The automatic backup now
     * compares against the book as it is, and an old "paused" row goes. Never called for the rebuild after
     * corruption: that one is held by [BookRecovery.holdsBackup] until the owner reads its notice.
     */
    suspend fun ownerShrank(context: Context, dao: KhataDao, businessId: Long = Businesses.active(context).id) {
        rememberCount(context, businessId, dao.totalEntryCount())
        Snapshots.ownerShrank(context, businessId)
        AlertNotes.clearShrank(context, businessId)
    }

    private fun driveFor(context: Context, accountName: String): Drive {
        val credential = GoogleAccountCredential.usingOAuth2(
            context,
            listOf(SCOPE)
        ).apply {
            selectedAccountName = accountName
        }

        return Drive.Builder(
            NetHttpTransport(),
            GsonFactory.getDefaultInstance(),
            credential
        ).setApplicationName("Roshan Khata").build()
    }

    /**
     * Upload the current ledger as the single backup file, replacing any
     * previous one — safely.
     *
     * Unless [force] is set, it first makes sure the file on Drive is still
     * the one this phone knows; if another phone has written it since, nothing
     * is uploaded and the failure is an [OtherPhoneBackup] (see "Two phones"
     * above). [force] is the owner's own "replace it" from the backup screen.
     *
     * @return the time the backup completed, for the owner to see.
     */
    suspend fun backup(
        context: Context,
        accountName: String,
        file: File,
        force: Boolean = false,
        // Resolved once, by the caller, before the book was exported (23 Oct 2026, the review).
        businessId: Long = Businesses.active(context).id
    ): Result<Long> =
        withContext(Dispatchers.IO) {
            // A read-only phone never uploads. Its copy is always older than
            // the owner's book, and uploading it would overwrite the owner's
            // newest backup. Checked here, at the one door to Drive, rather
            // than trusting every button and timer to remember.
            if (ViewerMode.isOn(context)) {
                return@withContext Result.failure(ViewerMode.ReadOnlyPhone())
            }
            // Read back before it takes the good one's place (22 Dec 2026, audit B-02): Drive holds one file, replaced in
            // place, and a backup that no restore could read used to be called done. Refused, the old one stands and the
            // bell says so until a good one is made.
            val good = Backup.readsBack(file)
            BackupMarks.readBack(context, businessId, good)
            if (!good) return@withContext Result.failure(Unreadable())
            // The Drive backup is not locked with the backup password (D14, 25 Nov 2026): it goes to the owner's own account
            // as it is, and this answers null for it. Were it ever to be locked again, this is the one door, for the
            // button, the daily run and a shop left alike. [file] stays the caller's.
            val locked = try {
                Backup.lockedCopy(context, file)
            } catch (e: Exception) {
                return@withContext Result.failure(e)
            }
            // One upload at a time on this phone, the owner's own among them (R3a-16): two met on Drive, and one took the
            // other's for another phone's, or both made the first file.
            uploadLock.lock()
            try {
                val drive = driveFor(context, accountName)

                val mine = deviceId(context)
                var existing = findBackup(drive, context, businessId)
                // Drive's files go by the shop's number, and two phones each count their own (BC-3024): the second shop of the
                // other phone is another shop. It keeps its file; this one gets a number nobody uses, by itself.
                if (existing != null && seenAt(context, businessId) == 0L && existing.appProperties?.get(PROP_DEVICE).let { it != null && it != mine } &&
                    BackupShrink.otherShop(existing.appProperties?.get(PROP_SHOP), shopNameOf(context, businessId))) {
                    val taken = namesOnDrive(drive).mapNotNull { businessIdFromBackupName(it) } + Businesses.list(context).map { it.id }
                    prefs(context).edit().putLong(key(businessId, KEY_NUMBER), taken.max() + 1).commit()
                    existing = findBackup(drive, context, businessId)
                }
                val existingId = existing?.id

                if (existing != null && !force) {
                    val remoteAt = existing.modifiedTime?.value ?: 0L
                    val remoteDevice = existing.appProperties?.get(PROP_DEVICE)
                    // Our own upload, its answer lost: this phone stands on it from now on, whatever the next one meets.
                    val lost = isOwnLostUpload(prefs(context).getString(key(businessId, KEY_PENDING_MD5), null), existing.md5Checksum)
                    if (lost) rememberSeen(context, remoteAt, businessId)
                    if (!lost && writtenElsewhere(
                            seenAt = seenAt(context, businessId),
                            remoteAt = remoteAt,
                            remoteDevice = remoteDevice,
                            myDevice = mine,
                            backedUpBefore = BackupReminder.lastBackupAtOf(context, businessId) > 0L
                        )
                    ) {
                        // Name the other phone only when the mark is really
                        // another phone's; an unmarked or own-marked file is
                        // reported without a name rather than a wrong one.
                        val who = existing.appProperties?.get(PROP_DEVICE_NAME)
                            ?.takeIf { remoteDevice != null && remoteDevice != mine }
                        return@withContext Result.failure(OtherPhoneBackup(remoteAt, who))
                    }
                }

                // appProperties allow 124 bytes of key + value: the name is cut to fit, on a character boundary.
                // A locked file's name cannot be read from inside it, so a shop left gives its own name here too.
                val shop = shopNameOf(context, businessId)
                val stamp = HashMap<String, String>().apply {
                    put(PROP_DEVICE, mine); put(PROP_DEVICE_NAME, deviceName())
                    shop?.trim()?.takeIf { it.isNotEmpty() }?.let { put(PROP_SHOP, fitProperty(it, 100)) }
                }

                val metadata = DriveFile().apply {
                    name = backupName(ownNumber(context, businessId))
                    // Only set parents when CREATING; Drive rejects a parent
                    // change on update.
                    if (existingId == null) parents = listOf(APP_DATA_FOLDER)
                    appProperties = stamp
                }

                // Uploaded from the streamed file (P6, 7 Oct), never as one
                // byte array of the whole book.
                val content = com.google.api.client.http.FileContent("text/plain", locked ?: file)
                prefs(context).edit().putString(key(businessId, KEY_PENDING_MD5), md5Of(locked ?: file)).apply()

                val saved = if (existingId == null) {
                    // First backup: straightforward create.
                    drive.files().create(metadata, content)
                        .setFields("id, modifiedTime")
                        .execute()
                } else {
                    // Update the existing file's CONTENT in place. Drive keeps
                    // the same file id and swaps the bytes atomically on its
                    // side — the owner's "one file" stays one file, and there is
                    // no window where it is empty or missing.
                    // The mark is the only metadata sent: whose upload this
                    // is, for the check above on the next phone that comes.
                    drive.files().update(existingId, DriveFile().apply { appProperties = stamp }, content)
                        .setFields("id, modifiedTime")
                        .execute()
                }
                // What this phone now stands on. Drive's own clock, read back
                // from the upload itself — never this phone's.
                rememberSeen(context, saved.modifiedTime?.value ?: 0L, businessId)
                prefs(context).edit().remove(key(businessId, KEY_PENDING_MD5)).apply()
                BackupMarks.driveFailed(context, businessId, null)

                Result.success(System.currentTimeMillis())
            } catch (e: Exception) {
                // A failed backup leaves any previous one untouched. We report
                // the failure honestly rather than letting the owner believe
                // they are covered when they are not.
                BackupMarks.driveFailed(context, businessId, failureOf(e))
                Result.failure(e)
            } finally {
                uploadLock.unlock()
                locked?.delete()
            }
        }

    private val uploadLock = Mutex()

    private fun shopNameOf(context: Context, businessId: Long): String? =
        if (businessId == Businesses.active(context).id) BusinessProfile.businessName(context) else BusinessProfile.nameOf(context, businessId)

    private fun namesOnDrive(drive: Drive): List<String> =
        drive.files().list().setSpaces(APP_DATA_FOLDER).setPageSize(1000).setFields("files(name)").execute().files.orEmpty().mapNotNull { it.name }

    /**
     * The result of an automatic backup attempt, so the daily worker knows
     * whether to stay silent, notify a failure, or retry later.
     */
    sealed class AutoResult {
        /** Nothing to do — not enabled, not connected, not due, or unchanged. */
        object Skipped : AutoResult()
        /** A backup was uploaded just now. */
        object BackedUp : AutoResult()
        /**
         * Stopped, nothing uploaded: another phone wrote this shop's backup
         * last, and replacing it is the owner's decision, not a timer's.
         */
        data class OtherPhone(val conflict: OtherPhoneBackup) : AutoResult()
        /** A backup was due but failed — the worker should notify and retry. */
        data class Failed(val cause: Throwable?) : AutoResult()
        /** Only the interval stood in the way (a left shop's run, [autoBackupLeftShop]): due at [at]. */
        data class NotYet(val at: Long) : AutoResult()
    }

    /**
     * The heart of automatic backup: decide whether a backup is due, and if so,
     * take it — all on a background thread, called once a day by the worker.
     *
     * A backup is taken only when EVERY condition holds:
     *   - automatic backup is switched on,
     *   - Drive is connected (an account is remembered),
     *   - there is data worth protecting,
     *   - at least [minIntervalMs] has passed since the last backup, AND
     *   - the ledger's fingerprint has changed since the last backup.
     *
     * The interval + fingerprint pair is what stops a flapping connection from
     * causing repeat uploads: the worker runs at most daily, and even when it
     * runs, an unchanged ledger or a too-recent last backup means no upload.
     * The network itself is not the trigger — the schedule and the data are.
     *
     * On success the last-backup time + fingerprint are recorded at once, so the
     * next check can tell nothing changed; the photos, when the owner turned
     * them on, follow by a job of their own. On failure nothing is recorded, so
     * the next run tries again.
     */
    suspend fun autoBackupIfDue(
        context: Context,
        dao: KhataDao,
        minIntervalMs: Long = 20L * 60 * 60 * 1000, // ~a day, with slack so a daily run isn't skipped by minutes
        // The shop [dao] belongs to, taken by the caller when it took [dao] (23 Oct 2026, the review):
        // every name, key and record below is this one shop's, and a switch meanwhile stops the run.
        businessId: Long = Businesses.active(context).id
    ): AutoResult = autoLock.withLock { autoOpenShop(context, dao, minIntervalMs, businessId) }

    /**
     * One automatic backup at a time on this phone, whichever shop it is for (23 Oct 2026, the review,
     * R21): the open shop's run and a left shop's run never meet on Drive, so neither can read the
     * other's half-done upload as "another phone wrote it".
     */
    private val autoLock = Mutex()

    private suspend fun autoOpenShop(
        context: Context,
        dao: KhataDao,
        minIntervalMs: Long,
        businessId: Long
    ): AutoResult = withContext(Dispatchers.IO) {
        if (ViewerMode.isOn(context)) return@withContext AutoResult.Skipped
        // The export reads the open shop's profile: a switch since [dao] was taken would mix two shops.
        fun stillOpen() = Businesses.active(context).id == businessId
        if (!stillOpen()) return@withContext AutoResult.Skipped
        if (!autoBackup(context, businessId)) return@withContext AutoResult.Skipped

        val account = DriveAuth.accountName(context) ?: return@withContext AutoResult.Skipped

        val count = dao.totalEntryCount()
        if (count == 0) return@withContext AutoResult.Skipped
        if (shrunkTooFar(context, businessId, count)) return@withContext AutoResult.Skipped

        // Due by time? Reuse the same last-backup timestamp the screen shows.
        val last = sentAt(context, businessId)
        // A last time in the future (a clock that ran ahead) is due, never "not until then" (22 Dec 2026, H3-04).
        val dueByTime = last == 0L || DeviceClock.elapsed(last, System.currentTimeMillis()) >= minIntervalMs
        if (!dueByTime) return@withContext AutoResult.Skipped

        // Changed since last backup? The copy is made here on the phone and its content compared;
        // only a book that changed in any way goes up.
        val file = Backup.exportToCache(context, dao)
        // Switched while the copy was being written: its profile may be the other shop's. Nothing goes up.
        if (!stillOpen()) { file.delete(); return@withContext AutoResult.Skipped }
        val signature = contentSignature(file) + Backup.passwordMark(context)
        // The text unchanged, but the photos failed last time (8 Nov 2026 review, L10): only the photos go again.
        val textSame = signature == lastSignature(context, businessId)
        // "The same as last time" says nothing of what Drive holds NOW (23 Dec 2026, BC-3018): it is asked before he is told
        // his book is backed up. Gone there, the book goes up again; not answered, nothing is recorded.
        val stands = if (textSame) standsOnDrive(context, account, businessId) else null
        if (textSame && stands == null) { file.delete(); return@withContext AutoResult.Skipped }
        if (textSame && stands == true) {
            file.delete()
            // What Drive holds is this very book: as good as backed up now (22 Dec 2026, H7-14). A quiet shop was told after
            // a week that its backup is old, and wrote its whole book out at every run to find out.
            recordSent(context, businessId)
            if (photosWait(context, businessId)) AutoBackup.photosNext(context)
            return@withContext AutoResult.Skipped
        }

        // The upload and what it leaves on record are one step (22 Dec 2026, audit D-01): the time, the signature and
        // the count used to be written only once the photos were up too, so a run the system cut short (ten minutes) or
        // the next closing of the app replaced had sent the whole book and remembered nothing, and began again.
        val result = withContext(kotlinx.coroutines.NonCancellable) {
            backup(context, account, file, businessId = businessId).also {
                file.delete()
                if (it.isSuccess) {
                    if (includeImages(context, businessId)) markImages(context, businessId, ok = false, signature = null)
                    recordSent(context, businessId)
                    rememberSignature(context, signature, businessId)
                    rememberCount(context, businessId, count)
                }
            }
        }
        if (result.isFailure) {
            val cause = result.exceptionOrNull()
            return@withContext if (cause is OtherPhoneBackup) AutoResult.OtherPhone(cause)
            else AutoResult.Failed(cause)
        }
        // The photos go by a job of their own, on a network that is not paid by the megabyte ([AutoBackup.photosNext]).
        if (includeImages(context, businessId)) AutoBackup.photosNext(context)
        AutoResult.BackedUp
    }

    /**
     * The open shop's photos to Drive, when the owner asked for them: by the job of their own ([AutoBackup.PhotosWorker])
     * and after his own "Back up now" ([force]: whatever was remembered). The same photos as last time are not sent
     * again, told by their names, sizes and times ([BackupImages.signature]; 22 Dec 2026, audit D-02: the archive's own
     * bytes hold the clock, so they never matched). A failure is remembered and tried again at the next run.
     *
     * @return true when an archive went up, false when there was nothing to send.
     */
    suspend fun sendPhotos(
        context: Context, account: String, dao: KhataDao, businessId: Long, force: Boolean = false
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        // The photos are read from the open shop's folders: only while it is still this shop.
        fun stillOpen() = Businesses.active(context).id == businessId
        if (!stillOpen()) return@withContext Result.success(false)
        val photos = BackupImages.signature(context, dao)
        val signature = photos?.let { it + Backup.passwordMark(context) }
        if (signature == null || (!force && signature == lastImagesSignature(context, businessId))) {
            markImages(context, businessId, ok = true, signature = signature)
            return@withContext Result.success(false)
        }
        val zip = BackupImages.pack(context, dao)
        if (!stillOpen()) { zip?.delete(); return@withContext Result.success(false) }
        // There are photos and no archive could be made of them (no room): a failure, not "no photos".
        val sent: Result<Boolean> = if (zip == null) Result.failure(java.io.IOException("photo archive not made"))
            else backupImages(context, account, zip, businessId, force).also { zip.delete() }
        // A photo taken while these were going up is not in them: still to send.
        val whole = sent.isSuccess && BackupImages.signature(context, dao) == photos
        markImages(context, businessId, ok = whole, signature = signature)
        sent
    }

    /** Whether the open shop's photos wait to be sent ([sendPhotos]); for the job that sends them. */
    fun photosWait(context: Context, businessId: Long): Boolean =
        !ViewerMode.isOn(context) && autoBackup(context, businessId) && includeImages(context, businessId) && imagesDirty(context, businessId)

    /**
     * The automatic backup of a shop that is NOT open (23 Oct 2026, the review, R21): the shop the
     * owner just switched away from. The same rules as [autoBackupIfDue] — automatic backup on for
     * this shop, Drive on and signed in, a book with entries, the interval passed, something changed,
     * and the two-phone guard inside [backup] — with everything taken by [businessId]: its own file
     * through [KhataDatabase.openOther] (which refuses the open shop's file), its own profile
     * ([Backup.exportToCacheFor]), its own Drive name, keys and records.
     *
     * A shop that is open again is left to the open shop's own run ([AutoBackup.onAppBackgrounded]),
     * checked before the book is opened and again before anything goes up. Photos are not sent:
     * they are read from the open shop's folders, and go with that shop's next backup while it is open.
     *
     * @return [AutoResult.NotYet] when only the interval stood in the way.
     */
    suspend fun autoBackupLeftShop(context: Context, businessId: Long, minIntervalMs: Long): AutoResult =
        autoLock.withLock { withContext(Dispatchers.IO) { leftShop(context, businessId, minIntervalMs) } }

    private suspend fun leftShop(context: Context, businessId: Long, minIntervalMs: Long): AutoResult {
        if (!DriveFeature.ENABLED || ViewerMode.isOn(context)) return AutoResult.Skipped
        fun stillLeft(): Businesses.Business? =
            Businesses.list(context).firstOrNull { it.id == businessId }
                ?.takeIf { Businesses.active(context).id != businessId }
        // Deleted since, or open again: nothing for this run to do.
        val business = stillLeft() ?: return AutoResult.Skipped
        if (!autoBackup(context, businessId)) return AutoResult.Skipped
        val account = DriveAuth.accountName(context) ?: return AutoResult.Skipped

        val last = sentAt(context, businessId)
        val now = System.currentTimeMillis()
        if (last != 0L && DeviceClock.elapsed(last, now) < minIntervalMs) return AutoResult.NotYet(last + minIntervalMs)

        val db = KhataDatabase.openOther(context, business) ?: return AutoResult.Skipped
        var count = 0
        val file = try {
            val dao = db.khataDao()
            count = dao.totalEntryCount()
            if (count == 0 || shrunkTooFar(context, businessId, count)) return AutoResult.Skipped
            Backup.exportToCacheFor(context, dao, businessId)
        } finally {
            db.close()
        }
        try {
            // Opened again (or deleted) while the copy was written: the open shop's run owns it now.
            if (stillLeft() == null) return AutoResult.Skipped
            val signature = contentSignature(file) + Backup.passwordMark(context)
            val stands = if (signature == lastSignature(context, businessId)) standsOnDrive(context, account, businessId) ?: return AutoResult.Skipped else false
            if (stands) {
                recordSent(context, businessId)
                return AutoResult.Skipped
            }
            val result = withContext(kotlinx.coroutines.NonCancellable) {
                backup(context, account, file, businessId = businessId).also {
                    if (it.isSuccess) {
                        recordSent(context, businessId)
                        rememberSignature(context, signature, businessId)
                        rememberCount(context, businessId, count)
                    }
                }
            }
            if (result.isFailure) {
                val cause = result.exceptionOrNull()
                return if (cause is OtherPhoneBackup) AutoResult.OtherPhone(cause) else AutoResult.Failed(cause)
            }
            return AutoResult.BackedUp
        } finally {
            file.delete()
        }
    }

    /**
     * Upload the image archive as the single images file, replacing any
     * previous one — the same safe, one-file, replace-in-place discipline as
     * the text backup: create on first run, update content in place after,
     * and only ever touch this app's own images file.
     *
     * Passing a null or non-existent zip means "nothing to upload" (no images
     * on the phone), which is reported as a success carrying false so the
     * caller can tell the owner images were skipped rather than failed.
     *
     * @return true if an archive was uploaded, false if there was nothing to
     *   upload; a failure is a Result.failure with the cause.
     */
    suspend fun backupImages(
        context: Context,
        accountName: String,
        zip: File?,
        businessId: Long = Businesses.active(context).id,
        /** The owner pressed the button himself: his few photos go up, and the many already there are kept aside. */
        force: Boolean = false
    ): Result<Boolean> =
        withContext(Dispatchers.IO) {
            if (ViewerMode.isOn(context)) {
                return@withContext Result.failure(ViewerMode.ReadOnlyPhone())
            }
            if (zip == null || !zip.exists()) return@withContext Result.success(false)
            // Not locked, like the book beside it (D14, 25 Nov 2026): this answers null for the Drive backup and the
            // photos go to the owner's own account as they are. [zip] stays the caller's.
            val locked = try {
                Backup.lockedCopy(context, zip)
            } catch (e: Exception) {
                return@withContext Result.failure(e)
            }
            try {
                val drive = driveFor(context, accountName)
                val there = findImages(drive, context, businessId)
                var existingId = there?.id
                // Far fewer than Drive holds (BC-3023): after a restore whose photos did not come, one new picture took the
                // place of four hundred. By itself the phone never does that; on his own word the many are only put aside.
                if (there != null && BackupShrink.photosTooFar(there.getSize() ?: 0L, zip.length())) {
                    if (!force) return@withContext Result.failure(FewerPhotos())
                    drive.files().update(there.id, DriveFile().apply { name = imagesName(ownNumber(context, businessId)) + ".kept-" + System.currentTimeMillis() }).execute()
                    existingId = null
                }

                val metadata = DriveFile().apply {
                    name = imagesName(ownNumber(context, businessId))
                    if (existingId == null) parents = listOf(APP_DATA_FOLDER)
                }
                // From the file, never read whole into memory (8 Nov 2026 review, M89: 800 photos, ~150 MB).
                val content = if (locked != null) com.google.api.client.http.FileContent("application/octet-stream", locked)
                    else com.google.api.client.http.FileContent("application/zip", zip)

                if (existingId == null) {
                    drive.files().create(metadata, content).setFields("id").execute()
                } else {
                    drive.files().update(existingId, DriveFile(), content).setFields("id").execute()
                }
                Result.success(true)
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                locked?.delete()
            }
        }

    /**
     * Every business that has a backup sitting on this Drive account.
     *
     * The registry of businesses lives in the phone's own preferences, which
     * means a wiped phone — or a lost one — knows about exactly one shop, and
     * a second shop's backup can sit safely on Drive with nothing left to say
     * it exists. That is the hole this closes: Drive itself is asked what it
     * is holding, rather than the phone being asked what to look for.
     *
     * The business id is read back out of the file name, which is why those
     * names embed it and why an id is never reused. The shop's NAME comes from
     * inside each backup, so the owner picks by the name they gave the shop
     * rather than by a number.
     */
    data class DriveBusiness(
        val id: Long,
        val name: String?,
        val backupFileId: String,
        val modifiedAt: Long,
        /** The shop's name as the Drive file's own property says it, when the backup was written with one. */
        val nameKnown: String? = null
    )

    suspend fun discoverBusinesses(
        context: Context,
        accountName: String
    ): Result<List<DriveBusiness>> = withContext(Dispatchers.IO) {
        try {
            val drive = driveFor(context, accountName)
            val found = mutableListOf<DriveBusiness>()
            var pageToken: String? = null

            do {
                val page = drive.files().list()
                    .setSpaces(APP_DATA_FOLDER)
                    // Every text backup, whichever shop wrote it. Names are
                    // matched afterwards rather than in the query, so a file
                    // that does not fit the pattern is simply ignored instead
                    // of confusing the search.
                    .setQ("name contains 'RoshanKhata_Backup'")
                    .setFields("nextPageToken, files(id, name, modifiedTime, appProperties)")
                    .setPageToken(pageToken)
                    .execute()

                for (f in page.files.orEmpty()) {
                    val id = businessIdFromBackupName(f.name ?: continue) ?: continue
                    found += DriveBusiness(
                        id = id,
                        name = null,
                        backupFileId = f.id,
                        modifiedAt = f.modifiedTime?.value ?: 0L,
                        nameKnown = f.appProperties?.get(PROP_SHOP)
                    )
                }
                pageToken = page.nextPageToken
            } while (pageToken != null)

            // Read each shop's own name out of its backup. A backup written
            // before names were recorded simply has none, and is shown by its
            // number instead — worth listing without a name, never worth
            // hiding.
            // The name on the file's own properties (8 Nov 2026 review, M7: every shop's whole backup was downloaded
            // into memory just for it). A backup written before this has none: it is streamed, the ledger skipped
            // value by value, never held.
            val named = newestOfEach(found).map { biz ->
                val name = biz.nameKnown ?: try {
                    val tmp = File(context.cacheDir, "restore").apply { mkdirs() }.let { File(it, "name-${biz.backupFileId}.tmp") }
                    try {
                        tmp.outputStream().buffered(64 * 1024).use { out -> drive.files().get(biz.backupFileId).executeMediaAndDownloadTo(out) }
                        tmp.inputStream().buffered(64 * 1024).use { nameFromStream(it) }
                    } finally { tmp.delete() }
                } catch (e: Exception) {
                    null
                }
                biz.copy(name = name)
            }

            Result.success(named.sortedBy { it.id })
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** [text] cut to at most [maxBytes] UTF-8 bytes, never in the middle of a character. */
    internal fun fitProperty(text: String, maxBytes: Int): String {
        var out = text
        while (out.isNotEmpty() && out.toByteArray(Charsets.UTF_8).size > maxBytes) {
            out = out.dropLast(if (out.length > 1 && out.last().isLowSurrogate() && out[out.length - 2].isHighSurrogate()) 2 else 1)
        }
        return out
    }

    /** The backup's top-level "businessName", read with the big tables skipped one value at a time. */
    internal fun nameFromStream(input: java.io.InputStream): String? = try {
        android.util.JsonReader(java.io.InputStreamReader(input, Charsets.UTF_8)).use { r ->
            var found: String? = null
            r.beginObject()
            while (r.hasNext()) {
                if (r.nextName() == "businessName" && r.peek() == android.util.JsonToken.STRING) {
                    found = r.nextString().takeIf { it.isNotBlank() }
                    break
                } else r.skipValue()
            }
            found
        }
    } catch (e: Exception) { null }

    /**
     * "RoshanKhata_Backup.txt" is Business 1 — the name it had before there
     * was more than one shop. "RoshanKhata_Backup_b7.txt" is business 7.
     * Anything else is not ours to interpret.
     */
    internal fun businessIdFromBackupName(name: String, prefix: String = NAME_PREFIX): Long? = when {
        name == "${prefix}RoshanKhata_Backup.txt" -> 1L
        !name.startsWith(prefix) -> null
        else -> Regex("^RoshanKhata_Backup_b(\\d+)\\.txt$").find(name.removePrefix(prefix))
            ?.groupValues?.get(1)?.toLongOrNull()
    }

    /**
     * Download one discovered business's backup text by its Drive file id,
     * streamed to a cache file (P7, 7 Oct) for the owner's restore, which then
     * reads it as a stream too: a wholesaler's backup never sits in memory as
     * one string on its way back into the book.
     */
    suspend fun restoreByIdToFile(
        context: Context,
        accountName: String,
        fileId: String
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val drive = driveFor(context, accountName)
            val dir = File(context.cacheDir, "restore").apply { mkdirs() }
            // A download that never finished (killed midway) left a whole backup — the PIN hashes and the Waris secret
            // among it — in the cache for good (8 Nov 2026 review, L12): older ones go before a new one starts.
            val now = System.currentTimeMillis()
            dir.listFiles { f -> (f.name.startsWith("drive-") || f.name.startsWith("name-")) && now - f.lastModified() > 60 * 60_000L }
                ?.forEach { it.delete() }
            val file = File(dir, "drive-$fileId.txt")
            try {
                file.outputStream().buffered(64 * 1024).use { out ->
                    drive.files().get(fileId).executeMediaAndDownloadTo(out)
                }
            } catch (e: Throwable) {
                file.delete()
                throw e
            }
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** When was the last cloud backup made? Null in it if there is none; a failure when Drive did not answer (24 Dec 2026, R3a-05). */
    suspend fun lastBackupTime(context: Context, accountName: String): Result<Long?> =
        withContext(Dispatchers.IO) {
            try {
                Result.success(findBackup(driveFor(context, accountName), context, Businesses.active(context).id)?.modifiedTime?.value)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /** The open shop's backup on Drive as this phone last saw it; 0 when it never did. For what is said while Drive is asked. */
    fun lastKnown(context: Context): Long = seenAt(context, Businesses.active(context).id)

    /** This phone's shop whose own files on this Drive bear [number], or null (a shop renumbered there, [ownNumber]). */
    fun shopNumbered(context: Context, number: Long): Businesses.Business? =
        Businesses.list(context).let { all -> all.firstOrNull { ownNumber(context, it.id) == number } ?: all.firstOrNull { it.id == number } }

    /** Whether the Drive files numbered [number] are this phone's shop [businessId]'s own. */
    fun isOwnNumber(context: Context, businessId: Long, number: Long): Boolean = ownNumber(context, businessId) == number

    /** One backup a shop: of two files with one number (an older version's double first upload) the newest, as [findBackup] takes it. */
    internal fun newestOfEach(found: List<DriveBusiness>): List<DriveBusiness> =
        found.groupBy { it.id }.map { (_, same) -> same.maxBy { it.modifiedAt } }

    /**
     * The owner's backup for one business, by that business's id — for a
     * read-only phone's refresh. Looked up by NAME each time, not by a file id
     * remembered from last time, so a backup the owner deleted and made again
     * is still found. Null (inside a success) when there is no such backup.
     *
     * @return the backup's text and when Drive last saw it change.
     */
    @Deprecated("Holds the whole file in memory; use readForBusinessToFile")
    suspend fun readForBusiness(
        context: Context,
        accountName: String,
        businessId: Long
    ): Result<Pair<String, Long>?> = withContext(Dispatchers.IO) {
        try {
            val drive = driveFor(context, accountName)
            val name = backupName(businessId)
            val file = drive.files().list()
                .setSpaces(APP_DATA_FOLDER)
                .setQ("name = '$name'")
                .setOrderBy("modifiedTime desc")
                .setFields("files(id, modifiedTime)")
                .execute()
                .files?.firstOrNull()
                ?: return@withContext Result.success(null)
            val out = ByteArrayOutputStream()
            drive.files().get(file.id).executeMediaAndDownloadTo(out)
            helperCopy(out.toByteArray(), file.modifiedTime?.value ?: 0L)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** The newest file named [name] in the app's own folder, or null. */
    private fun newestNamed(drive: Drive, name: String): DriveFile? =
        drive.files().list()
            .setSpaces(APP_DATA_FOLDER)
            .setQ("name = '$name'")
            .setOrderBy("modifiedTime desc")
            .setFields("files(id, modifiedTime)")
            .execute()
            .files?.firstOrNull()

    /**
     * [id] written to a cache file as it arrives, never held whole (22 Dec 2026, audit D-04: a large photo archive ran a
     * small phone out of memory on every try, after the book was already restored). A download that breaks off is
     * deleted; the caller deletes the file when it is done with it. Its name starts as [restoreByIdToFile]'s sweep
     * knows them, so one a killed app left goes with a later download.
     */
    private fun download(context: Context, drive: Drive, id: String, name: String): File {
        val dir = File(context.cacheDir, "restore").apply { mkdirs() }
        val file = File(dir, "drive-$name")
        try {
            file.outputStream().buffered(64 * 1024).use { out -> drive.files().get(id).executeMediaAndDownloadTo(out) }
        } catch (e: Throwable) {
            file.delete()
            throw e
        }
        return file
    }

    /** [readForBusiness] to a file the caller deletes: the helper's phone reads it as a stream ([ViewerSync.loadFile]). */
    suspend fun readForBusinessToFile(context: Context, accountName: String, businessId: Long): Result<Pair<File, Long>?> =
        withContext(Dispatchers.IO) {
            try {
                val drive = driveFor(context, accountName)
                val found = newestNamed(drive, backupName(businessId)) ?: return@withContext Result.success(null)
                val file = download(context, drive, found.id, "helper.txt")
                // Locked with the owner's password: said as such, never as "unreadable" ([helperCopy]'s rule).
                if (BackupSeal.isSealed(file)) { file.delete(); return@withContext Result.failure(LockedOnDrive()) }
                Result.success(file to (found.modifiedTime?.value ?: 0L))
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /** The photo archive of one business as a file the caller deletes, or null (inside a success) when there is none. */
    suspend fun readImagesToFile(context: Context, accountName: String, businessId: Long): Result<File?> =
        withContext(Dispatchers.IO) {
            try {
                val drive = driveFor(context, accountName)
                val found = newestNamed(drive, imagesName(businessId)) ?: return@withContext Result.success(null)
                Result.success(download(context, drive, found.id, "photos-$businessId.zip"))
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /**
     * What a read-only phone makes of the bytes of the owner's Drive backup. A backup locked with the owner's password
     * (17 Nov 2026) is not text: read as UTF-8 it would only come back as "unreadable". This phone holds no password to
     * open it, so it is [LockedOnDrive], never text (BC-167, BC-168).
     */
    fun helperCopy(bytes: ByteArray, modified: Long): Result<Pair<String, Long>> =
        if (BackupSeal.isSealed(bytes)) Result.failure(LockedOnDrive())
        else Result.success(String(bytes, Charsets.UTF_8) to modified)

    /** The owner's Drive backup is locked with his backup password: a read-only phone cannot open it. */
    class LockedOnDrive : IllegalStateException("the Drive backup is locked with a password")

    /** What a read-only phone says of one Drive read: locked, failed, no backup, or a copy to load. */
    enum class HelperRead { LOCKED, FAILED, NONE, READ }

    /**
     * The read-only phone's one rule for a Drive read (BC-168): a backup the owner locked is said as locked — the
     * helper's copy then comes from a file the owner sends — never as the generic "load failed".
     */
    fun helperReadOf(read: Result<Pair<Any, Long>?>): HelperRead = when {
        read.exceptionOrNull() is LockedOnDrive -> HelperRead.LOCKED
        read.isFailure -> HelperRead.FAILED
        read.getOrNull() == null -> HelperRead.NONE
        else -> HelperRead.READ
    }

    /**
     * The owner's photo archive for one business, by that business's id — for
     * a read-only phone, beside [readForBusiness]. Null (inside a success)
     * when the owner's backup carries no photos.
     */
    @Deprecated("Holds the whole file in memory; use readImagesToFile")
    suspend fun readImagesForBusiness(
        context: Context,
        accountName: String,
        businessId: Long
    ): Result<ByteArray?> = withContext(Dispatchers.IO) {
        try {
            val drive = driveFor(context, accountName)
            val name = imagesName(businessId)
            val file = drive.files().list()
                .setSpaces(APP_DATA_FOLDER)
                .setQ("name = '$name'")
                .setOrderBy("modifiedTime desc")
                .setFields("files(id)")
                .execute()
                .files?.firstOrNull()
                ?: return@withContext Result.success(null)
            val out = ByteArrayOutputStream()
            drive.files().get(file.id).executeMediaAndDownloadTo(out)
            Result.success(out.toByteArray())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** This shop's backup file with what the two-phone check needs, or null. */
    private fun findBackup(drive: Drive, context: Context, businessId: Long): DriveFile? =
        drive.files().list()
            .setSpaces(APP_DATA_FOLDER)
            .setQ("name = '${backupName(ownNumber(context, businessId))}'")
            .setOrderBy("modifiedTime desc")
            .setFields("files(id, modifiedTime, appProperties, md5Checksum)")
            .execute()
            .files?.firstOrNull()

    /**
     * Whether Drive still holds the backup this phone last put there: true, false (gone, or another one stands there: the
     * upload that follows asks its usual question), null when Drive did not answer.
     */
    private fun standsOnDrive(context: Context, account: String, businessId: Long): Boolean? = try {
        val at = findBackup(driveFor(context, account), context, businessId)?.modifiedTime?.value ?: 0L
        at > 0L && at == seenAt(context, businessId)
    } catch (e: Exception) { null }

    /**
     * Another Google account is this phone's from now on: what was put on the last one's Drive says nothing of this one's
     * (BC-3018). Every shop's record of it goes, so the next backup is a whole one, photos too.
     */
    fun accountChanged(context: Context) {
        prefs(context).edit().apply {
            for (b in Businesses.list(context)) {
                for (k in listOf(KEY_LAST_SIG, KEY_IMAGES_SIG, KEY_LAST_COUNT, KEY_SEEN_AT, KEY_CONFLICT_TOLD, KEY_PENDING_MD5, KEY_NUMBER, KEY_SENT_AT)) remove(key(b.id, k))
                putBoolean(key(b.id, KEY_IMAGES_DIRTY), true)
            }
        }.apply()
    }

    /** This shop's photo archive on Drive, with its size, or null. */
    private fun findImages(drive: Drive, context: Context, businessId: Long): DriveFile? {
        val result = drive.files().list()
            .setSpaces(APP_DATA_FOLDER)
            .setQ("name = '${imagesName(ownNumber(context, businessId))}'")
            .setOrderBy("modifiedTime desc")
            .setFields("files(id, size, modifiedTime)")
            .execute()

        return result.files?.firstOrNull()
    }
}
