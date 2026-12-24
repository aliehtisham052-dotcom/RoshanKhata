package com.innovation313.roshankhata.data

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.net.Uri
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import com.innovation313.roshankhata.data.BackupCodec.BusinessProfileData
import com.innovation313.roshankhata.data.BackupCodec.ImportResult
import com.innovation313.roshankhata.data.BackupCodec.ParsedBackup
import java.util.Locale

/**
 * Full backup and restore.
 *
 * Plain JSON, deliberately. Not an opaque binary blob and not the raw SQLite
 * file: a shopkeeper's entire book of debts should be readable and rescuable
 * with nothing more than a text editor, even years from now, even if this app
 * no longer exists. Data the owner cannot recover without our cooperation is
 * not really theirs.
 *
 * The file carries a schema version so a future release can migrate an old
 * backup rather than reject it.
 */
object Backup {

    /** Raised with the format; see [BackupCodec.FORMAT_VERSION]. */
    const val FORMAT_VERSION = BackupCodec.FORMAT_VERSION

    /** A new one each time: a SimpleDateFormat shared by two exports at once can give either the other's date (H3-24). */
    private val stamp get() = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.ENGLISH)

    /**
     * Named .txt, not .json.
     *
     * WhatsApp — which is how a Pakistani shopkeeper actually moves a file
     * between phones — refuses to send an extension it does not recognise. The
     * owner would watch the send appear to work and then find nothing at the
     * other end.
     *
     * The contents are unchanged: it is still JSON, and the app still reads it
     * back exactly the same way. Only the label differs, because the label is
     * what was standing between the owner and a backup that actually travelled.
     */
    fun suggestedFileName(context: Context, businessId: Long = Businesses.active(context).id): String =
        // The shop's number in the name (23 Oct 2026, the review): a Downloads folder holding two shops'
        // copies says which is which. Business 1's name is as it always was.
        "RoshanKhata_Backup${Businesses.suffixFor(businessId)}_${stamp.format(Date())}.txt"

    /**
     * The folder of the app's own saved backups, one per shop (23 Oct 2026, the review: one pool for
     * every shop let shop B's five copies push out all of shop A's, and the restore list offered other
     * shops' books). Business 1 keeps "backups", which also holds the copies made before this.
     */
    fun internalDirName(businessId: Long): String = "backups" + Businesses.suffixFor(businessId)

    private fun internalDir(context: Context): File =
        File(context.filesDir, internalDirName(Businesses.active(context).id))

    // ---------- Export ----------

    // Takes Context now, because the Business Profile (shop name, bank details,
    // STRN, terms) lives in SharedPreferences, not in Room — so it cannot be
    // read through the DAO like every other table. Its images (QR, signature,
    // stamp) are deliberately NOT here: those are the separate opt-in image
    // backup, kept out of the routine text file so it stays small.
    suspend fun export(context: Context, dao: KhataDao): String {
        val w = java.io.StringWriter()
        exportTo(context, dao, w)
        return w.toString()
    }

    /**
     * The backup, written straight to [out] by the shared format
     * ([BackupCodec.exportTo]), with this shop's name and Profile.
     */
    suspend fun exportTo(
        context: Context,
        dao: KhataDao,
        out: java.io.Writer,
        secrets: Boolean = true,
        /** How far the book is written, a whole percent (Back up now's ring, 3 Nov 2026); called off the main thread. */
        progress: ((Int) -> Unit)? = null
    ) = BackupCodec.exportTo(
        dao, BusinessProfile.businessName(context), businessProfileToJson(context), out, secrets, progress,
        // The shop's notebook for Hudhud (D75), kept in SharedPreferences like the profile; null (unreadable) writes no key.
        // Not in a copy that leaves the owner's hands (secrets = false; BC-813), whatever the codec does with it.
        notebook = if (secrets) NotebookStore.backupText(context) else null,
        // The shop's confirmed words (plan section 15.5): the notebook's rule.
        aliases = if (secrets) AliasPrefs.backupText(context) else null
    )

    /**
     * The backup to a file, buffered, for the paths that hand a file on
     * (Downloads, Drive, the helper's copy). [secrets] false leaves the PINs'
     * hashes out (the helper's copy, BackupCodec.exportTo).
     */
    suspend fun exportToFile(
        context: Context,
        dao: KhataDao,
        file: File,
        secrets: Boolean = true,
        progress: ((Int) -> Unit)? = null
    ): File {
        file.parentFile?.mkdirs()
        java.io.BufferedWriter(java.io.OutputStreamWriter(java.io.FileOutputStream(file), Charsets.UTF_8), 64 * 1024)
            .use { exportTo(context, dao, it, secrets, progress) }
        return file
    }

    /**
     * Write the backup where the owner can actually find it again: Downloads.
     *
     * It used to go to the cache directory, which was a mistake with real
     * consequences. Android empties the cache whenever it feels the need for
     * space — so the one file standing between a shopkeeper and the loss of
     * their entire ledger could vanish without anyone touching it. A backup
     * that quietly disappears is worse than no backup, because the owner
     * believes they are covered.
     *
     * Downloads survives. It is visible in every file manager, WhatsApp,
     * Drive, and the phone's own Files app. And on Android 10+ this needs no
     * storage permission at all — MediaStore hands the app a place to write
     * without handing it the run of the user's storage.
     *
     * @return a human-readable location to show the owner, or null on failure.
     */
    fun saveToDownloads(context: Context, json: String): String? {
        val name = suggestedFileName(context)
        var pending: Uri? = null // taken away again when the copy fails (22 Dec 2026, H2-20)

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, name)
                    // Declared as plain text, not application/json. Android and
                    // most apps treat an unknown MIME type as a file to be
                    // hidden — which is exactly why the owner could not see
                    // their own backup afterwards. It IS text; saying so makes
                    // it visible everywhere.
                    put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }

                val resolver = context.contentResolver
                val uri = resolver.insert(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    values
                ) ?: return null
                pending = uri

                resolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray())
                } ?: throw java.io.IOException("no way to write the download")

                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                pending = null

                "Downloads/$name"
            } else {
                // Pre-Android 10: write to the public Downloads folder directly.
                @Suppress("DEPRECATION")
                val dir = Environment.getExternalStoragePublicDirectory(
                    Environment.DIRECTORY_DOWNLOADS
                )
                dir.mkdirs()
                val file = File(dir, name)
                file.writeText(json)
                // L102 (8 Nov 2026 review): Android 7-9 does not see a file from outside until it is scanned (USB, Files).
                runCatching { android.media.MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), null, null) }
                file.absolutePath
            }
        } catch (e: Exception) {
            pending?.let { runCatching { context.contentResolver.delete(it, null, null) } }
            null
        }
    }

    /**
     * A second copy inside the app's own storage.
     *
     * Kept so the owner is never left with nothing: even if the Downloads copy
     * is deleted, moved, or lost with the phone's file manager, the app can
     * still offer its own most recent backup. This is filesDir, not cacheDir —
     * the system does not clear it behind the owner's back.
     */
    /** The streamed backup's cache file (P6): the one copy every other path copies from. */
    suspend fun exportToCache(
        context: Context,
        dao: KhataDao,
        secrets: Boolean = true,
        progress: ((Int) -> Unit)? = null
    ): File {
        val dir = File(context.cacheDir, "backups").apply { mkdirs() }
        // A folder of its own for each (23 Dec 2026, BC-3025): the name says only the minute, so "Back up now" and "Back up to
        // Drive now" pressed one after the other wrote and deleted each other's file, and the helper's copy without PINs too.
        val own = File(dir, OWN + java.util.UUID.randomUUID()).apply { mkdirs() }
        val file = exportToFile(context, dao, File(own, suggestedFileName(context)), secrets, progress)
        sweepCache(dir, file)
        return file
    }

    /** How long a backup in the cache may wait for whoever it was made for (a share, an upload, a send). */
    private const val CACHE_KEEP_MS = 60 * 60 * 1000L

    /** The folder one export has for itself ([exportToCache]). */
    private const val OWN = "one-"

    /** This file's own names in the cache: "RoshanKhata_Backup…txt", and "left-" before it for a shop left. */
    private val CACHED_BACKUP = Regex("^(left-)?RoshanKhata_Backup.*\\.txt$")

    /**
     * The cache's older backups go (23 Oct 2026, review R38): every export wrote a new whole book
     * there — the PIN hashes in it — and nothing ever deleted one. Only this file's own names, and
     * only those older than [CACHE_KEEP_MS]: a share handed to WhatsApp a minute ago is still read
     * from its file; the folder's other files (a pulled book, a pairing's, the helper's zip) are
     * their own writers' to clear. Never throws.
     */
    private fun sweepCache(dir: File, keep: File) {
        runCatching {
            val before = System.currentTimeMillis() - CACHE_KEEP_MS
            dir.listFiles { f -> f.isFile && f != keep && CACHED_BACKUP.matches(f.name) && f.lastModified() < before }
                ?.forEach { it.delete() }
            dir.listFiles { f -> f.isDirectory && f.name.startsWith(OWN) && f != keep.parentFile && f.lastModified() < before }
                ?.forEach { it.deleteRecursively() }
        }
    }

    /**
     * A NAMED shop's backup to the cache, open or not (23 Oct 2026, the review, R21: the Drive backup
     * of the shop being left). [dao] must be that shop's own book ([KhataDatabase.openOther]); its
     * name, profile and file name are all read by [businessId] ([BusinessProfile.settingsOf]), never
     * from whichever shop is open now, so one shop's book can never go out under another's details.
     */
    suspend fun exportToCacheFor(context: Context, dao: KhataDao, businessId: Long): File {
        val dir = File(context.cacheDir, "backups").apply { mkdirs() }
        // Its own name in the cache ("left-"): never the file a manual backup of the same shop writes that minute.
        val file = File(dir, "left-" + suggestedFileName(context, businessId))
        java.io.BufferedWriter(java.io.OutputStreamWriter(java.io.FileOutputStream(file), Charsets.UTF_8), 64 * 1024).use {
            BackupCodec.exportTo(
                dao,
                BusinessProfile.nameOf(context, businessId),
                BackupCodec.profileToJson(BusinessProfile.settingsOf(context, businessId)),
                it,
                notebook = NotebookStore.backupTextFor(context, businessId),
                aliases = AliasPrefs.backupTextFor(context, businessId)
            )
        }
        sweepCache(dir, file)
        return file
    }

    /** [saveToDownloads], from a file — streamed, never held as one string. A locked backup says so in its name. */
    fun saveToDownloads(context: Context, source: File): String? {
        val name = suggestedFileName(context).let { if (BackupSeal.isSealed(source)) lockedName(it) else it }
        var pending: Uri? = null // taken away again when the copy fails (22 Dec 2026, H2-20)
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, name)
                    put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
                pending = uri
                resolver.openOutputStream(uri)?.use { out ->
                    source.inputStream().buffered().use { it.copyTo(out) }
                } ?: throw java.io.IOException("no way to write the download")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                pending = null
                "Downloads/$name"
            } else {
                @Suppress("DEPRECATION")
                val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                dir.mkdirs()
                val file = File(dir, name)
                source.copyTo(file, overwrite = true)
                // L102 (8 Nov 2026 review): Android 7-9 does not see a file from outside until it is scanned (USB, Files).
                runCatching { android.media.MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), null, null) }
                file.absolutePath
            }
        } catch (e: Exception) {
            pending?.let { runCatching { context.contentResolver.delete(it, null, null) } }
            null
        }
    }

    /** [writeInternalCopy], from a file. */
    fun writeInternalCopy(context: Context, source: File): File? {
        return try {
            val dir = internalDir(context).apply { mkdirs() }
            val file = File(dir, suggestedFileName(context).let { if (BackupSeal.isSealed(source)) lockedName(it) else it })
            // Under its name only when whole: a copy cut by a full phone stood among the good ones (BC-3019).
            val part = File(dir, file.name + ".part")
            try { source.copyTo(part, overwrite = true); if (!part.renameTo(file)) return null } finally { part.delete() }
            DeviceClock.beyond(dir.listFiles().orEmpty().toList(), file, 5) { it.lastModified() }.forEach { it.delete() }
            file
        } catch (e: Exception) {
            null
        }
    }

    /** The app's own saved backups, newest first. */
    fun internalBackups(context: Context): List<File> {
        val dir = internalDir(context)
        if (!dir.exists()) return emptyList()
        return dir.listFiles()
            ?.filter { it.isFile }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    /** Read a backup the app saved itself; [passwords] are tried on a locked one ([passwordsToTry]). */
    fun parseFile(file: File, passwords: List<String> = emptyList()): Pair<ImportResult, ParsedBackup?> =
        BackupCodec.parseFile(file, passwords)

    /**
     * Reads and validates a backup WITHOUT touching the database.
     *
     * The parse happens first, in full, so a corrupt or unrelated file is
     * caught before anything is wiped. Wiping first and discovering the file
     * was rubbish afterwards would destroy the owner's books to import nothing.
     */
    fun parse(context: Context, uri: Uri, passwords: List<String> = emptyList()): Pair<ImportResult, ParsedBackup?> {
        // Through a file of the app's own (24 Dec 2026, R3a-06): only a file can be read a page at a time ([BackupCodec]'s
        // PAGED_RESTORE_BYTES), and the 100 MB copy that restores from the app's folder was "too big" out of Downloads. A paged
        // one is read again when it is restored, so it stays, and [sweepCache] takes it.
        val dir = File(File(context.cacheDir, "backups"), OWN + java.util.UUID.randomUUID())
        val own = File(dir, "picked.txt")
        val copied = try {
            dir.mkdirs()
            context.contentResolver.openInputStream(uri)?.use { i -> own.outputStream().use { o -> i.copyTo(o) } } != null
        } catch (e: Exception) { false }
        if (copied) {
            var keep = false
            try { return parseFile(own, passwords).also { keep = it.second?.paged != null } }
            finally { if (!keep) dir.deleteRecursively() }
        }
        dir.deleteRecursively()
        // No room for the copy: streamed straight off the Uri (P7, 7 Oct), never held as one string.
        return try {
            context.contentResolver.openInputStream(uri)
                ?.buffered(64 * 1024)
                ?.use { parseStream(it, passwords) }
        } catch (e: Exception) {
            null
        } ?: (ImportResult.Failed(ImportResult.Why.UNREADABLE) to null)
    }

    /** The shop's name out of a backup, without reading its ledger ([BackupCodec.businessNameOf]). */
    fun businessNameOf(json: String): String? = BackupCodec.businessNameOf(json)

    fun parseText(text: String): Pair<ImportResult, ParsedBackup?> = BackupCodec.parseText(text)

    fun parseStream(input: java.io.InputStream, passwords: List<String> = emptyList()): Pair<ImportResult, ParsedBackup?> =
        BackupCodec.parseStream(input, passwords)

    /**
     * Whether the backup just written to [file] can be read back whole (22 Dec 2026, audit B-02): asked before it takes a
     * good one's place on Drive or is called done, with the same reading a restore makes. Only a refusal is a no: a phone
     * that runs out of memory over it has found nothing wrong with the file, and must not stop backing up for that.
     * Disk work, seconds on a big book: for a worker thread.
     */
    @androidx.annotation.WorkerThread
    fun readsBack(file: File): Boolean = try {
        parseFile(file).first is ImportResult.Ok
    } catch (e: OutOfMemoryError) {
        true
    }

    // ---------- The backup password (17 Nov 2026, BackupSeal / BackupPassword) ----------

    /**
     * Where this phone keeps its backup password: its own private preferences, the text wrapped by the Keystore
     * ([DeviceBackupLock]) — never plain, never in the book, a backup or a sync, and not in Android's own backup
     * (allowBackup is false). One password for every shop on this phone.
     */
    private fun passwordKeep(context: Context): BackupPassword.Keep = object : BackupPassword.Keep {
        private val prefs = context.applicationContext.getSharedPreferences(PASSWORD_PREFS, Context.MODE_PRIVATE)
        override fun read(): String? = prefs.getString(PASSWORD_KEY, null)
        override fun write(value: String?) {
            val e = prefs.edit()
            if (value == null) e.remove(PASSWORD_KEY) else e.putString(PASSWORD_KEY, value)
            // Written now, not later: a backup made the next moment must find it.
            if (!e.commit()) throw java.io.IOException("backup password not kept")
        }
    }

    private const val PASSWORD_PREFS = "backup_password"
    private const val PASSWORD_KEY = "v"

    /** Where this phone's backup password stands; never throws. */
    fun passwordState(context: Context): BackupPassword.State = BackupPassword.state(passwordKeep(context), DeviceBackupLock)

    /**
     * Keeps [password] for this phone's backup files (the owner's own act, gated and audited by the screen), with the
     * [hint] he chose (plain: it goes into every locked file; one that holds the password is not kept). The hint is
     * written only once the password is: a failed password leaves the old pair as it was.
     */
    fun savePassword(context: Context, password: String, hint: String? = null): BackupPassword.Saved {
        val saved = BackupPassword.save(passwordKeep(context), DeviceBackupLock, password)
        if (saved == BackupPassword.Saved.OK) {
            val kept = hint?.takeIf { BackupProtection.hintAllowed(it, password) }
            try { BackupProtection.setHint(protectionStore(context), kept) }
            catch (e: Exception) { runCatching { BackupProtection.setHint(protectionStore(context), null) } }
        }
        return saved
    }

    /** Removes the password and its hint. */
    fun removePassword(context: Context) {
        BackupPassword.remove(passwordKeep(context))
        runCatching { BackupProtection.setHint(protectionStore(context), null) }
    }

    /** What to try on a locked backup: the passwords just typed (newest first), then this phone's own. */
    fun passwordsToTry(context: Context, typed: List<String>): List<String> =
        (typed.filter { it.isNotBlank() } + listOfNotNull((passwordState(context) as? BackupPassword.State.Set)?.password)).distinct()

    /**
     * What the Drive copy's "has anything changed" signature adds for the password: nothing since 25 Nov 2026 (D14) —
     * the Drive backup is never locked, so a password set or changed re-sends nothing. ("" also matches the signatures
     * older builds wrote with no password; one written with a password differs once, and the next upload is plain.)
     */
    @Suppress("UNUSED_PARAMETER")
    fun passwordMark(context: Context): String = ""

    // ---------- File protection (25 Nov 2026, D14; BackupProtection) ----------

    /** The switch and the hint, beside the password in this phone's private preferences (not secret; the hint is in every file). */
    private fun protectionStore(context: Context): BackupProtection.Store = object : BackupProtection.Store {
        private val prefs = context.applicationContext.getSharedPreferences(PASSWORD_PREFS, Context.MODE_PRIVATE)
        override fun read(key: String): String? = prefs.getString("p_$key", null)
        override fun write(key: String, value: String?) {
            val e = prefs.edit()
            if (value == null) e.remove("p_$key") else e.putString("p_$key", value)
            if (!e.commit()) throw java.io.IOException("backup protection not kept")
        }
    }

    /** Whether backup files that leave this phone are locked (on unless the owner turned it off). */
    fun filesProtected(context: Context): Boolean = BackupProtection.filesProtected(protectionStore(context))

    /** The owner's switch (his own act: gated and audited by the screen). Throws when it cannot be kept. */
    fun setFilesProtected(context: Context, on: Boolean) = BackupProtection.setFilesProtected(protectionStore(context), on)

    /** The hint kept with the password, or null. */
    fun protectionHint(context: Context): String? = BackupProtection.hint(protectionStore(context))

    /** What the screens say about files that leave the phone. Reads the Keystore: not on the main thread. */
    fun protectionStatus(context: Context): BackupProtection.Status =
        BackupProtection.status(filesProtected(context), passwordState(context))

    /** What to do with a backup going [way]: [BackupProtection.plan] over this phone's switch, hint and password. */
    fun protectionPlan(context: Context, way: BackupProtection.Way): BackupProtection.Plan {
        // The Drive backup and the app's own copies never touch the Keystore.
        if (!BackupProtection.wanted(way, true)) return BackupProtection.Plan.Plain
        return BackupProtection.planFor(way, protectionStore(context), passwordState(context))
    }

    /** The owner's hint of a locked file at [uri] (read from its first bytes only), null when it is plain or has none. */
    fun hintOf(context: Context, uri: Uri): String? =
        runCatching { context.contentResolver.openInputStream(uri)?.use { BackupSeal.hintOf(it) } }.getOrNull()

    /**
     * [plain]'s locked copy beside it, for a backup about to go [way], or null when it goes open (then [plain] is the
     * file to use). The Drive backup is always open (D14). Throws [BackupPassword.Unavailable] when a password is set and
     * cannot be read, and [BackupProtection.NeedsPassword] when protection is on and none is set yet — the screen asks
     * first ([protectionPlan]); neither ever makes the file open instead. [plain] is left for the caller.
     */
    fun lockedCopy(context: Context, plain: File, way: BackupProtection.Way = BackupProtection.Way.DRIVE): File? {
        val seal = when (val plan = protectionPlan(context, way)) {
            BackupProtection.Plan.Plain -> return null
            BackupProtection.Plan.NeedFirstPassword -> throw BackupProtection.NeedsPassword()
            is BackupProtection.Plan.Unavailable -> throw BackupPassword.Unavailable(plan.why)
            is BackupProtection.Plan.Seal -> plan
        }
        val into = File(plain.parentFile, lockedName(plain.name))
        return try {
            BackupSeal.sealFile(plain, into, seal.password, hint = seal.hint)
        } catch (e: Exception) {
            into.delete()
            throw e
        }
    }

    /** "…_2026-11-17_0930.txt" → "…_2026-11-17_0930_locked.txt": the owner sees which files need the password. */
    fun lockedName(name: String): String =
        if (name.endsWith(".txt")) name.removeSuffix(".txt") + "_locked.txt" else name + "_locked"

    /**
     * Replaces everything. Only called after the user has confirmed.
     *
     * Takes Context now for the Business Profile, which lives in
     * SharedPreferences and so cannot ride inside the Room transaction. The
     * ledger is restored first, atomically; the profile is written after, and
     * only when the file actually carried one. If a file has no profile (an
     * old backup, or one taken before the owner set any details), the current
     * profile is LEFT ALONE rather than blanked — restoring "nothing" over a
     * shop's real name would be a silent loss, not a restore.
     *
     * Returns how it ended once the ledger is replaced; it THROWS only when the ledger was not replaced
     * (BC-245): a profile that cannot be written is [RestoreAfterCommit.Outcome.RESTORED_PROFILE_NOT_SET],
     * never "not restored" — the ledger is the restore, and the callers' steps say "replaced" truthfully.
     *
     * [keepAccess]: false for a live pairing (the shop's book taken by this phone), which must be the
     * other device's book exactly — its owner PIN, counter and owner-device keys too, as the computer's
     * own pairing restore does. Every other restore keeps this phone's access keys a copy says nothing of.
     */
    suspend fun restore(context: Context, dao: KhataDao, data: ParsedBackup, keepAccess: Boolean = true): RestoreAfterCommit.Outcome {
        // A book replaced by a copy is no longer the book the computer keeps (22 Oct 2026, the review):
        // live sync pauses first, so the restore's own deletes and inserts are not sent there as changes
        // (they would have removed the computer's newer work); once the restore went through it stops,
        // and the owner joins again. A restore that fails changes nothing, live sync included.
        val sql = KhataDatabase.get(context).syncSql()
        // Who this phone is in the live book, read while it still says so: paused, it answers nobody (22 Dec 2026, D-13).
        val who = runCatching { LiveSync.identity(sql) }.getOrNull()
        val live = LiveSync.pause(sql)
        // One transaction, all-or-nothing. If any step fails, the whole thing
        // rolls back and the existing ledger is left untouched — rather than the
        // old behaviour, where a failure partway through wiped data and restored
        // nothing, losing the customer the owner was trying to bring back.
        // The pictures kept by row id follow their rows to the copy's ids (ImageReattach): what tells the rows is on the
        // disk before the first row is touched, so an app killed right after the commit finishes it at its next start.
        val before = ImageReattach.before(context, dao)
        try {
            BackupCodec.restoreLedger(dao, data, keepAccess)
        } catch (e: Exception) {
            // Even when the restore was cancelled (23 Oct 2026, the review): a cancelled coroutine's
            // resume threw at once and left the book paused, then turned off at its next opening.
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                if (live) LiveSync.resume(sql)
                // Rolled back, the rows are where they were and the map only goes; thrown after the commit, it is used.
                runCatching { ImageReattach.finishCutShort(context, dao) }
            }
            throw e
        }
        // The ledger is replaced and committed: from here nothing may make this restore look failed (BC-245,
        // 24 Nov 2026). A profile that cannot be written used to throw from here to a caller that said "not
        // restored" for a replaced book, and an earlier step's failure skipped the profile altogether. Each step
        // runs whatever the one before did, under NonCancellable (a cancelled screen must not stop it half way).
        val endLive: (suspend () -> Unit)? = if (live) {
            suspend {
                // The relays are told this device is done with the conversation (best effort: its box there goes, and no
                // wake-up rings a phone that will never answer — 23 Oct 2026, the second review), then it ends here.
                if (who != null) runCatching { LiveCloud.leaveWithin(sql, who) }
                LiveSync.disable(sql, LiveSync.OFF_RESTORED)
                NumberMark.mark = null
            }
        } else null
        // The owner replaced the book (21 Dec 2026 review, M2, BC-1572): the automatic Drive backup compares against
        // this book from now on, so a restore of a smaller copy no longer stops every nightly backup without a word.
        // Bookkeeping only, after the commit: a slip here never makes the restore look failed.
        runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { DriveBackup.ownerShrank(context, dao) } }
        val reattach: (suspend () -> Unit)? = if (before != null) {
            suspend {
                // Another book altogether: its rows carry the old one's numbers, and the reminder steps kept by number were
                // about other people (22 Dec 2026, H4-18). The same book put back keeps them.
                if (!ImageReattach.after(context, dao, before)) forgetReminderSteps(context)
            }
        } else null
        val profile = data.businessProfile
        // The shop's notebook for Hudhud (D75) rides with the profile: SharedPreferences, written after the ledger committed, and
        // only when the copy carried one (an older copy, or the computer's, leaves the phone's notes alone). It never throws
        // (NotebookStore catches all), so it goes first and a profile that fails cannot keep it from being written.
        // A helper's read-only phone never keeps the owner's notebook, even from an older copy that carried it (BC-813).
        val notebook = if (ViewerMode.isOn(context)) null else data.hudhudNotebook
        // The shop's confirmed words (plan section 15.5) ride the same way, and a helper's phone keeps none either.
        val aliases = if (ViewerMode.isOn(context)) null else data.hudhudAliases
        // BC-1062: a copy that carried no list of its own (an older copy, the computer's, a helper's) still replaced the book under
        // the phone's list, so every kept word is asked again before it names anybody (never on a helper's phone, which keeps none).
        val askAliasesAgain = aliases == null && !ViewerMode.isOn(context)
        val writeProfile: (suspend () -> Unit)? = if (profile != null || notebook != null || aliases != null || askAliasesAgain) {
            suspend {
                if (notebook != null) NotebookStore.restoreFrom(context, notebook)
                if (aliases != null) AliasPrefs.restoreFrom(context, aliases)
                if (askAliasesAgain) AliasPrefs.unconfirmAll(context)
                // A pairing takes the other device's shop as it is; any other copy leaves what it has blank (R3a-12).
                if (profile != null) BackupCodec.restoreProfile(AndroidShopSettings(context), profile, exact = !keepAccess)
            }
        } else null
        return kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
            // A half-rung ticket, order or count named the rows of the book that is gone (22 Dec 2026, BC-2203).
            runCatching { com.innovation313.roshankhata.ui.PrefsDraftKeep.bookReplaced(context) }
            RestoreAfterCommit.run(endLive, reattach, writeProfile).also {
                // Today's copy is made again of this book, before "done" is said (24 Dec 2026, R3a-19): until the next sale it
                // was the replaced book's, and a file damaged meanwhile came back as that one. Never throws.
                if (!ViewerMode.isOn(context)) Snapshots.refreshToday(context)
            }
        }
    }

    /** The open shop's reminder steps, who was reminded and the send list; on a helper's phone what it noted beside the copy too. */
    internal fun forgetReminderSteps(context: Context) {
        val app = context.applicationContext ?: context
        for (name in listOf("reminder_ladder", "reminder_log", "send_log")) {
            app.deleteSharedPreferences(name + Businesses.suffix(context))
        }
        // The price list's unticked products are kept by number too (23 Dec 2026, R5a-15): the new book's products of those numbers
        // were left out of the list sent to customers. The copy's own unticked ones are written after this.
        app.getSharedPreferences("rate_list", Context.MODE_PRIVATE).edit().remove("excluded_" + Businesses.active(app).id).apply()
        if (ViewerMode.isOn(context)) ViewerMode.forgetTraces(app)
    }

    /** Whether this book syncs live with the computer now (a restore would stop it: said in its confirmation). */
    suspend fun liveOn(context: Context): Boolean = runCatching {
        LiveSync.identity(KhataDatabase.get(context).syncSql()) != null
    }.getOrDefault(false)

    // ---------- Business Profile (SharedPreferences, not Room) ----------

    private fun businessProfileToJson(context: Context): JSONObject =
        BackupCodec.profileToJson(AndroidShopSettings(context))
}
