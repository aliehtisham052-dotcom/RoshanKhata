package com.innovation313.roshankhata

import com.innovation313.roshankhata.ui.dot
import com.innovation313.roshankhata.data.get
import com.innovation313.roshankhata.data.witnessHere

import com.innovation313.roshankhata.data.quantity
import com.innovation313.roshankhata.data.string

import com.innovation313.roshankhata.ui.ChoiceSheet
import com.innovation313.roshankhata.data.Digits

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.innovation313.roshankhata.data.Backup
import com.innovation313.roshankhata.data.BackupCodec
import com.innovation313.roshankhata.data.reason
import com.innovation313.roshankhata.data.BackupImages
import com.innovation313.roshankhata.data.BackupReminder
import com.innovation313.roshankhata.data.Businesses
import com.innovation313.roshankhata.data.BusinessProfile
import com.innovation313.roshankhata.data.DriveAuth
import com.innovation313.roshankhata.data.DriveBackup
import com.innovation313.roshankhata.data.DriveFeature
import com.innovation313.roshankhata.data.EraseAll
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.WifiSync
import com.innovation313.roshankhata.data.LiveRound
import com.innovation313.roshankhata.data.LiveRunner
import com.innovation313.roshankhata.data.LiveSync
import com.innovation313.roshankhata.data.LiveWire
import com.innovation313.roshankhata.data.syncSql
import com.innovation313.roshankhata.data.openOther
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.innovation313.roshankhata.ui.Format
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Backup and restore.
 *
 * The app holds everything on one phone. That is a real risk, and this screen
 * says so plainly rather than leaving the owner to discover it the day the
 * phone breaks.
 */
class BackupActivity : BaseActivity() {

    private val dao by lazy { KhataDatabase.get(this).khataDao() }

    private val pickBackupFile = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) beginRestore(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_backup)
        // How this works, the first time it opens on this phone (1 Nov 2026). Anything that would open over it
        // (Google's account picker, the automatic-backup question) waits until it is closed (afterIntro, 4 Nov 2026).
        // Nothing this screen starts by itself comes up before its own PIN (22 Dec 2026, H4-01): a cashier could connect
        // his own Google account over the question.
        com.innovation313.roshankhata.ui.AccessUi.whenAllowed(this) {
            com.innovation313.roshankhata.ui.FeatureIntro.showOnce(this, com.innovation313.roshankhata.ui.FeatureIntro.Topic.BACKUP) {
                introDone = true
                val waiting = afterIntroQueue.toList()
                afterIntroQueue.clear()
                waiting.forEach { it() }
            }
        }

        // The file-backup fold. Closed by default now that Drive is the main
        // path; one tap opens it. The chevron points right when closed and
        // down when open, so the state is readable without tapping.
        val fileHeader = findViewById<View>(R.id.fileSectionHeader)
        val fileBody = findViewById<View>(R.id.fileSectionBody)
        val fileChevron = findViewById<android.widget.ImageView>(R.id.ivFileSectionChevron)
        // Spoken and kept over a turned phone too (22 Dec 2026, P5-36). The arrow is mirrored in Urdu, so it turns the other way.
        fun showFold(open: Boolean) {
            fileBody.visibility = if (open) View.VISIBLE else View.GONE
            val rtl = resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
            fileChevron.rotation = if (!open) 0f else if (rtl) -90f else 90f
            androidx.core.view.ViewCompat.setStateDescription(fileHeader, getString(if (open) R.string.state_open else R.string.state_closed))
        }
        showFold(savedInstanceState?.getBoolean(STATE_FILE_OPEN) == true)
        fileHeader.setOnClickListener { showFold(fileBody.visibility != View.VISIBLE) }

        // Edge-to-edge, the mechanism proven on the Home screen.
        com.innovation313.roshankhata.ui.ScreenInsets.on(this)

        findViewById<MaterialButton>(R.id.btnBackup).setOnClickListener { withDownloadsAccess { createBackup() } }

        findViewById<MaterialButton>(R.id.btnRestore).setOnClickListener {
            showRestoreOptions()
        }

        // The cloud-backup section stays hidden until the app is verified by
        // Google for the Drive scope. Until then, showing "Connect" would only
        // lead a real user into Google's "unverified app" warning. The whole
        // section is gated on one flag; when it is off, we neither show it nor
        // wire any of its buttons.
        // Say whose book this screen is about, before anything is backed up or
        // replaced. Only worth saying when there is more than one shop.
        val businesses = Businesses.list(this)
        if (businesses.size > 1) {
            val open = Businesses.active(this)
            val shop = Businesses.displayName(this, open)
                ?: Digits.string(resources, R.string.business_numbered, open.id)
            findViewById<android.widget.TextView>(R.id.tvBackupBusiness).apply {
                text = getString(R.string.backup_for_business, shop)
                visibility = android.view.View.VISIBLE
            }
        }

        findViewById<MaterialButton>(R.id.btnDailyCopies).setOnClickListener {
            startActivity(Intent(this, SnapshotsActivity::class.java))
        }

        findViewById<MaterialButton>(R.id.btnEraseAll).setOnClickListener {
            // L50 (8 Nov 2026): erasing every book and daily copy asks the owner's PIN first (none set: straight on).
            com.innovation313.roshankhata.ui.AccessUi.ownerFirst(this, dao, getString(R.string.erase_all_title)) { confirmEraseAll() }
        }

        findViewById<MaterialButton>(R.id.btnSendToComputer).setOnClickListener {
            // L50: sending the whole book to another device asks the owner's PIN, as joining live sync does.
            com.innovation313.roshankhata.ui.AccessUi.ownerFirst(this, dao, getString(R.string.wifi_send_title)) { scanComputer(take = false) }
        }
        findViewById<MaterialButton>(R.id.btnTakeFromComputer).setOnClickListener { scanComputer(take = true) }

        // Live sync with the computer (22 Oct 2026): join once, then the same book on both.
        // Joining gives a device the whole book: the owner's PIN first, whoever is signed in (22 Oct 2026).
        findViewById<MaterialButton>(R.id.btnLiveJoin).setOnClickListener {
            com.innovation313.roshankhata.ui.AccessUi.ownerFirst(this, dao, getString(R.string.live_needs_owner)) { scanLive() }
        }
        findViewById<MaterialButton>(R.id.btnLiveStop).setOnClickListener { confirmLiveStop() }
        // The book's devices (a stale one removed) and its conflicts, as the computer's Live sync window has them.
        findViewById<MaterialButton>(R.id.btnLiveDevices).setOnClickListener {
            startActivity(Intent(this, LiveDevicesActivity::class.java))
        }
        // Kitab ki Muhar, the book's seal (4 Nov 2026): the owner's switch, the last seal, the seals screen.
        setupSeal()
        setupBackupPassword()
        // A phone may take a shop's book from another phone (23 Oct 2026): it shows the code, the other scans it.
        findViewById<MaterialButton>(R.id.btnLiveReceive).setOnClickListener { showReceive() }
        // The relay on the internet: the owner's choice for the book (one switch for both devices), off until then.
        // Both ask the owner at a tap, so neither is set back to "on" by Android's saved state after the phone is turned
        // (24 Dec 2026, R3a-07): the listener took that for his tap and asked the PIN at every turn. The book sets them.
        for (id in listOf(R.id.switchLiveRelay, R.id.switchSeal)) findViewById<View>(id).isSaveEnabled = false
        findViewById<com.google.android.material.switchmaterial.SwitchMaterial>(R.id.switchLiveRelay).setOnCheckedChangeListener { b, on ->
            if (showingRelay) return@setOnCheckedChangeListener
            if (on) {
                // Not on until the owner says so (the book's data would leave the shop's WiFi, sealed).
                showingRelay = true; b.isChecked = false; showingRelay = false
                com.innovation313.roshankhata.ui.AccessUi.ownerFirst(this, dao, getString(R.string.live_relay)) { setRelay(true) }
            } else {
                setRelay(false)
            }
        }
        lifecycleScope.launch { LiveRunner.status.collect { showLive(it) } }
        // Dots on the roads only when a round really carried changes (3 Nov 2026, the owner's mockup).
        lifecycleScope.launch {
            LiveRunner.carried.collect { t ->
                findViewById<com.innovation313.roshankhata.ui.LiveTrafficView>(R.id.liveTraffic)?.carry(t.out, t.came, t.relay)
            }
        }

        if (DriveFeature.ENABLED) {
            findViewById<android.view.View>(R.id.driveSection).visibility = android.view.View.VISIBLE

            findViewById<MaterialButton>(R.id.btnDriveConnect).setOnClickListener {
                connectDrive()
            }
            findViewById<MaterialButton>(R.id.btnDriveBackupNow).setOnClickListener { driveBackup() }
            findViewById<MaterialButton>(R.id.btnDriveRestore).setOnClickListener { confirmDriveRestore() }
            findViewById<MaterialButton>(R.id.btnDriveSignOut).setOnClickListener { driveSignOut() }

            // Include-images toggle: reflect the saved choice, and remember any
            // change. Plain switch, no warning — the owner asked for exactly a
            // toggle and nothing more.
            val imagesSwitch = findViewById<com.google.android.material.switchmaterial.SwitchMaterial>(
                R.id.switchBackupImages
            )
            imagesSwitch.isChecked = DriveBackup.includeImages(this)
            imagesSwitch.setOnCheckedChangeListener { _, checked ->
                DriveBackup.setIncludeImages(this, checked)
            }

            // Automatic daily backup toggle: reflect the saved choice and
            // remember any change. When on, the daily worker backs up on its
            // own once a day if connected and something changed.
            val autoSwitch = findViewById<com.google.android.material.switchmaterial.SwitchMaterial>(
                R.id.switchAutoBackup
            )
            autoSwitch.isChecked = DriveBackup.autoBackup(this)
            autoSwitch.setOnCheckedChangeListener { _, checked ->
                DriveBackup.setAutoBackup(this, checked)
            }

            refreshDriveUi()

            // Home's "Continue with Google" chip, its one-time offer and the
            // Khata screen's cloud button (10 Oct) open this screen straight
            // into the account picker, so connecting is one tap from the front
            // rather than a screen to find and a button to look for. Not after
            // a rotation, and never once connected.
            if (savedInstanceState == null && intent.getBooleanExtra(EXTRA_CONNECT, false) &&
                !DriveAuth.isConnected(this)
            ) {
                afterIntro {
                    com.innovation313.roshankhata.ui.AccessUi.whenAllowed(this) {
                        window.decorView.post { if (!isFinishing && !isDestroyed && !DriveAuth.isConnected(this)) connectDrive() }
                    }
                }
            }
        }
    }

    /**
     * The first-open introduction comes first (4 Nov 2026, the owner's phone: Google's account picker opened before
     * "Backup — Got it"). [introDone] is true once the sheet was closed now or seen before; until then prompts wait
     * in [afterIntroQueue] and run in order when it closes. The daily automatic backup is a worker and never waits.
     */
    private var introDone = false
    private val afterIntroQueue = ArrayList<() -> Unit>()
    private var autoBackupWaiting = false

    private fun afterIntro(action: () -> Unit) {
        if (introDone) action() else afterIntroQueue += action
    }

    // ---------- Kitab ki Muhar, the book's seal (4 Nov 2026) ----------

    /** The switch set from the book, without asking again. */
    private var showingSeal = false

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_FILE_OPEN, findViewById<View>(R.id.fileSectionBody)?.visibility == View.VISIBLE)
    }

    override fun onResume() {
        super.onResume()
        showSeal()
        showBackupPassword()
    }

    // ---------- The backup password (17 Nov 2026, the owner's decision; BackupSeal / BackupPassword) ----------

    /**
     * The passwords typed for locked backups in this screen's life only, newest first, at most three (several Drive
     * shops may have been locked under passwords changed between them): tried before this phone's own, never kept in a
     * Bundle, a file or the book. A rebuilt screen asks again.
     */
    private val typedPasswords = ArrayList<String>()

    /** The switch that locks the backup files leaving this phone (D14, 25 Nov 2026), added to the card in code; set by [setupBackupPassword]. */
    private var protectSwitch: com.google.android.material.switchmaterial.SwitchMaterial? = null
    private var refreshingSwitch = false

    private fun setupBackupPassword() {
        val card = findViewById<View>(R.id.backupPasswordCard)
        // A helper's read-only phone takes no backup out and writes nothing: the card is not offered there.
        if (com.innovation313.roshankhata.data.ViewerMode.isOn(this)) { card.visibility = View.GONE; return }
        // D14: the layout's card text still names the old optional password; the card says what the app does now —
        // files that leave the phone are protected by default, Google Drive is not.
        val group = card as android.widget.LinearLayout
        val status = findViewById<android.widget.TextView>(R.id.tvBackupPasswordStatus)
        (group.getChildAt(group.indexOfChild(status) - 1) as? android.widget.TextView)?.setText(R.string.backup_prot_explain)
        val toggle = com.google.android.material.switchmaterial.SwitchMaterial(this).apply {
            setText(R.string.backup_prot_switch)
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            setTextColor(androidx.core.content.ContextCompat.getColor(this@BackupActivity, R.color.ink))
            textSize = 14f
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (10 * resources.displayMetrics.density).toInt() }
        }
        group.addView(toggle, group.indexOfChild(status) + 1)
        protectSwitch = toggle
        toggle.setOnCheckedChangeListener { _, on -> if (!refreshingSwitch) onProtectSwitch(on) }
        findViewById<MaterialButton>(R.id.btnBackupPassword).setOnClickListener {
            com.innovation313.roshankhata.ui.AccessUi.ownerFirst(this, dao, getString(R.string.backup_pw_title)) { askNewBackupPassword() }
        }
        findViewById<MaterialButton>(R.id.btnBackupPasswordRemove).setOnClickListener {
            com.innovation313.roshankhata.ui.AccessUi.ownerFirst(this, dao, getString(R.string.backup_pw_title)) { confirmRemoveBackupPassword() }
        }
    }

    /**
     * The card says plainly where the files stand (D14): "Protected with your password", "Open: anyone with this file
     * can read your book", the first file will ask for a password, or the password cannot be read (then no file is made).
     */
    private fun showBackupPassword() {
        if (com.innovation313.roshankhata.data.ViewerMode.isOn(this)) return
        val app = applicationContext
        lifecycleScope.launch {
            val (filesOn, state) = withContext(Dispatchers.IO) { Backup.filesProtected(app) to Backup.passwordState(app) }
            if (isFinishing || isDestroyed) return@launch
            val status = findViewById<android.widget.TextView>(R.id.tvBackupPasswordStatus)
            val button = findViewById<MaterialButton>(R.id.btnBackupPassword)
            val remove = findViewById<MaterialButton>(R.id.btnBackupPasswordRemove)
            refreshingSwitch = true
            protectSwitch?.isChecked = filesOn
            refreshingSwitch = false
            val shown = com.innovation313.roshankhata.data.BackupProtection.status(filesOn, state)
            val (words, colour) = when (shown) {
                com.innovation313.roshankhata.data.BackupProtection.Status.PROTECTED -> R.string.backup_prot_status_on to R.color.brand_green_text
                com.innovation313.roshankhata.data.BackupProtection.Status.NEEDS_PASSWORD -> R.string.backup_prot_status_needs to R.color.ink
                com.innovation313.roshankhata.data.BackupProtection.Status.UNREADABLE -> R.string.backup_pw_status_unreadable to R.color.red_gave_text
                com.innovation313.roshankhata.data.BackupProtection.Status.OPEN -> R.string.backup_prot_status_off to R.color.red_gave_text
            }
            status.setText(words)
            status.setTextColor(androidx.core.content.ContextCompat.getColor(this@BackupActivity, colour))
            button.setText(if (state is com.innovation313.roshankhata.data.BackupPassword.State.Set) R.string.backup_pw_change else R.string.backup_pw_set)
            remove.visibility = if (state is com.innovation313.roshankhata.data.BackupPassword.State.None) View.GONE else View.VISIBLE
        }
    }

    /** The owner's switch: turning protection on needs nothing, turning it off asks the owner's PIN and says what it means. */
    private fun onProtectSwitch(on: Boolean) {
        if (on) { setFilesProtected(true); return }
        // Until the owner has answered, the switch shows what is kept.
        showBackupPassword()
        com.innovation313.roshankhata.ui.AccessUi.ownerFirst(this, dao, getString(R.string.backup_prot_switch)) { confirmTurnOffProtection() }
    }

    private fun confirmTurnOffProtection() {
        if (isFinishing || isDestroyed) return
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.backup_prot_off_title)
            .setMessage(R.string.backup_prot_off_body)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.backup_prot_turn_off) { _, _ -> setFilesProtected(false) }
            .show()
    }

    /** Keeps the switch and writes who did it (never a password). */
    private fun setFilesProtected(on: Boolean) {
        val app = applicationContext
        lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    Backup.setFilesProtected(app, on)
                    runCatching {
                        dao.log(
                            if (on) com.innovation313.roshankhata.data.BackupPassword.AUDIT_FILES_PROTECTED else com.innovation313.roshankhata.data.BackupPassword.AUDIT_FILES_OPEN,
                            com.innovation313.roshankhata.data.Access.userName
                        )
                    }
                }.isSuccess
            }
            if (isFinishing || isDestroyed) return@launch
            Toast.makeText(this@BackupActivity, if (!ok) R.string.save_failed_not_saved else if (on) R.string.backup_prot_on_done else R.string.backup_prot_off_done, Toast.LENGTH_LONG).show()
            showBackupPassword()
        }
    }

    /** A password box made in code: hidden letters, the app's boxed look, nothing suggested or remembered by the keyboard. */
    private fun passwordBox(hint: Int): android.widget.EditText = com.innovation313.roshankhata.ui.FormBox.style(android.widget.EditText(this).apply {
        setHint(hint)
        inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        if (android.os.Build.VERSION.SDK_INT >= 26) importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
        isSingleLine = true
    })

    /** "Show password" over [boxes]: the letters shown or hidden, the cursor kept at the end. */
    private fun showToggle(vararg boxes: android.widget.EditText): android.widget.CheckBox =
        android.widget.CheckBox(this).apply {
            setText(R.string.backup_pw_show)
            setOnCheckedChangeListener { _, on ->
                for (b in boxes) {
                    b.inputType = android.text.InputType.TYPE_CLASS_TEXT or
                        (if (on) android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD else android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD)
                    b.setSelection(b.text.length)
                }
            }
        }

    private fun note(text: Int, bold: Boolean = false): android.widget.TextView = android.widget.TextView(this).apply {
        setText(text)
        textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        setTextColor(androidx.core.content.ContextCompat.getColor(this@BackupActivity, if (bold) R.color.ink else R.color.text_muted))
        textSize = if (bold) 14f else 13f
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
    }

    /**
     * Set or change the password: typed twice, its rule and the warning said before it is kept (a forgotten password
     * opens nothing, not even for us), and a tick that the owner understood. The dialog stays open over a mistake.
     */
    private fun askNewBackupPassword(firstFile: Boolean = false, onDone: ((Boolean) -> Unit)? = null) {
        if (isFinishing || isDestroyed) { onDone?.invoke(false); return }
        val first = passwordBox(R.string.backup_pw_new_hint)
        val again = passwordBox(R.string.backup_pw_again_hint)
        // The hint (D14): plain in every locked file, so the screen says so and refuses one that holds the password.
        val hint = com.innovation313.roshankhata.ui.FormBox.style(android.widget.EditText(this).apply {
            setHint(R.string.backup_prot_hint_hint)
            inputType = android.text.InputType.TYPE_CLASS_TEXT
            isSingleLine = true
            filters = arrayOf(android.text.InputFilter.LengthFilter(com.innovation313.roshankhata.data.BackupSeal.MAX_HINT_CHARS))
        })
        val error = note(R.string.backup_pw_mismatch).apply {
            setTextColor(androidx.core.content.ContextCompat.getColor(this@BackupActivity, R.color.red_gave_text))
            visibility = View.GONE
        }
        val agree = android.widget.CheckBox(this).apply { setText(R.string.backup_pw_agree) }
        val views = mutableListOf<View>()
        if (firstFile) views.add(note(R.string.backup_prot_first_body, bold = true))
        views.addAll(listOf(
            first, again, showToggle(first, again), note(R.string.backup_pw_rule), hint, note(R.string.backup_prot_hint_note), error,
            note(R.string.backup_pw_warning, bold = true), agree
        ))
        val body = com.innovation313.roshankhata.ui.FormBox.column(this, *views.toTypedArray())
        val scroll = android.widget.ScrollView(this).apply { addView(body) }
        com.innovation313.roshankhata.ui.TextFit.relax(scroll)
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(if (firstFile) R.string.backup_prot_first_title else R.string.backup_pw_title)
            .setView(scroll)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.backup_pw_set, null)
            .show()
        com.innovation313.roshankhata.ui.KeyboardFollow.dialog(dialog)
        // Cancelled or closed without a password: whoever asked (the first backup file) is told, and makes nothing.
        var saved = false
        dialog.setOnDismissListener { if (!saved) onDone?.invoke(false) }
        val set = dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE)
        set.isEnabled = false
        agree.setOnCheckedChangeListener { _, on -> set.isEnabled = on }
        set.setOnClickListener {
            val typed = first.text.toString()
            val problem = when {
                com.innovation313.roshankhata.data.BackupSeal.normalize(typed) != com.innovation313.roshankhata.data.BackupSeal.normalize(again.text.toString()) -> R.string.backup_pw_mismatch
                else -> when (com.innovation313.roshankhata.data.BackupPassword.check(typed)) {
                    com.innovation313.roshankhata.data.BackupPassword.Saved.TOO_SHORT -> R.string.backup_pw_too_short
                    com.innovation313.roshankhata.data.BackupPassword.Saved.TOO_LONG -> R.string.backup_pw_too_long
                    else -> 0
                }
            }
            val hintText = com.innovation313.roshankhata.data.BackupSeal.cleanHint(hint.text.toString())
            val problemNow = if (problem == 0 && !com.innovation313.roshankhata.data.BackupProtection.hintAllowed(hintText, typed)) R.string.backup_prot_hint_gives_away else problem
            if (problemNow != 0) {
                error.setText(problemNow)
                error.visibility = View.VISIBLE
                return@setOnClickListener
            }
            set.isEnabled = false
            saveBackupPassword(typed, hintText) { done ->
                if (done) { saved = true; dialog.dismiss(); onDone?.invoke(true) } else set.isEnabled = agree.isChecked
            }
        }
    }

    /** Keeps [password] off the main thread (the Keystore), writes who did it, and says what happened. */
    private fun saveBackupPassword(password: String, hint: String?, after: (Boolean) -> Unit) {
        val app = applicationContext
        lifecycleScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                val had = Backup.passwordState(app) !is com.innovation313.roshankhata.data.BackupPassword.State.None
                val saved = runCatching { Backup.savePassword(app, password, hint) }.getOrNull()
                if (saved == com.innovation313.roshankhata.data.BackupPassword.Saved.OK) {
                    runCatching {
                        dao.log(
                            if (had) com.innovation313.roshankhata.data.BackupPassword.AUDIT_CHANGED else com.innovation313.roshankhata.data.BackupPassword.AUDIT_SET,
                            com.innovation313.roshankhata.data.Access.userName
                        )
                    }
                }
                saved
            }
            if (isFinishing || isDestroyed) return@launch
            val message = when (outcome) {
                com.innovation313.roshankhata.data.BackupPassword.Saved.OK -> R.string.backup_prot_saved
                com.innovation313.roshankhata.data.BackupPassword.Saved.NO_LOCK -> R.string.backup_pw_no_lock
                com.innovation313.roshankhata.data.BackupPassword.Saved.TOO_SHORT -> R.string.backup_pw_too_short
                com.innovation313.roshankhata.data.BackupPassword.Saved.TOO_LONG -> R.string.backup_pw_too_long
                null -> R.string.save_failed_not_saved
            }
            Toast.makeText(this@BackupActivity, message, Toast.LENGTH_LONG).show()
            after(outcome == com.innovation313.roshankhata.data.BackupPassword.Saved.OK)
            showBackupPassword()
        }
    }

    private fun confirmRemoveBackupPassword() {
        if (isFinishing || isDestroyed) return
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.backup_pw_remove)
            .setMessage(R.string.backup_prot_remove_body)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.backup_pw_remove) { _, _ ->
                val app = applicationContext
                lifecycleScope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        runCatching {
                            Backup.removePassword(app)
                            runCatching { dao.log(com.innovation313.roshankhata.data.BackupPassword.AUDIT_REMOVED, com.innovation313.roshankhata.data.Access.userName) }
                        }.isSuccess
                    }
                    if (isFinishing || isDestroyed) return@launch
                    Toast.makeText(this@BackupActivity, if (ok) R.string.backup_prot_removed else R.string.save_failed_not_saved, Toast.LENGTH_LONG).show()
                    showBackupPassword()
                }
            }
            .show()
    }

    /**
     * A locked backup asks for its password: [wrong] says the last one typed did not open it. On OK the password is
     * kept for this screen's life and [again] reads the backup once more; nothing is restored before that read is Ok.
     */
    private fun askBackupPassword(wrong: Boolean, again: () -> Unit) {
        if (isFinishing || isDestroyed) return
        val box = passwordBox(R.string.backup_pw_new_hint).apply { setHint(R.string.backup_pw_ask_title) }
        val views = mutableListOf<View>(note(R.string.backup_pw_ask_body), box, showToggle(box))
        // The hint the owner chose when he locked the file (D14), read from the file itself before any password is tried.
        lockedHint?.let { h -> views.add(1, note(R.string.backup_prot_hint_is).apply { text = getString(R.string.backup_prot_hint_is, h) }) }
        if (wrong) views.add(1, note(R.string.backup_pw_wrong, bold = true).apply {
            setTextColor(androidx.core.content.ContextCompat.getColor(this@BackupActivity, R.color.red_gave_text))
        })
        val body = com.innovation313.roshankhata.ui.FormBox.column(this, *views.toTypedArray())
        com.innovation313.roshankhata.ui.TextFit.relax(body)
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.backup_pw_ask_title)
            .setView(body)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.ok, null)
            .show()
        com.innovation313.roshankhata.ui.KeyboardFollow.dialog(dialog)
        // OK over an empty box used to close it, as if the file had been opened (22 Dec 2026, P5-39): it waits for a password.
        val ok = dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE)
        ok.isEnabled = false
        box.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(t: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(t: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(t: android.text.Editable?) { ok.isEnabled = !t.isNullOrBlank() }
        })
        ok.setOnClickListener {
            val typed = box.text.toString()
            if (typed.isBlank()) return@setOnClickListener
            dialog.dismiss()
            typedPasswords.remove(typed)
            typedPasswords.add(0, typed)
            while (typedPasswords.size > 3) typedPasswords.removeAt(typedPasswords.size - 1)
            again()
        }
        box.requestFocus()
    }

    /** The hint of the locked file now being asked for (null: it has none, or it is not one with a hint). Set where the file is read. */
    private var lockedHint: String? = null

    /** What to try on a locked backup now: the password typed in this screen, then this phone's own. */
    private fun backupPasswords(): List<String> = Backup.passwordsToTry(applicationContext, typedPasswords.toList())

    /**
     * True when [result] is a locked backup the owner is now asked the password of; [tries] passwords were typed for
     * this file already. After [BackupPassword.MAX_TRIES] it is false and the file's failure is said ("did not open
     * with the passwords tried") — the asking ends instead of going round until Cancel (the review, 17 Nov 2026).
     */
    private fun askIfLocked(result: BackupCodec.ImportResult, tries: Int, again: ((Int) -> Unit)?): Boolean {
        val why = (result as? BackupCodec.ImportResult.Failed)?.why ?: return false
        if (again == null) return false
        if (why != BackupCodec.ImportResult.Why.LOCKED && why != BackupCodec.ImportResult.Why.WRONG_PASSWORD) return false
        return askOrGiveUp(tries) { again(tries + 1) }
    }

    /** Asks the password ([BackupPassword.next]), or says the file did not open once the tries are spent (false then). */
    private fun askOrGiveUp(tries: Int, again: () -> Unit): Boolean = when (com.innovation313.roshankhata.data.BackupPassword.next(tries)) {
        com.innovation313.roshankhata.data.BackupPassword.Next.ASK -> { askBackupPassword(wrong = false, again = again); true }
        com.innovation313.roshankhata.data.BackupPassword.Next.ASK_AGAIN -> { askBackupPassword(wrong = true, again = again); true }
        com.innovation313.roshankhata.data.BackupPassword.Next.GIVE_UP -> false
    }

    private fun setupSeal() {
        val sw = findViewById<com.google.android.material.switchmaterial.SwitchMaterial>(R.id.switchSeal)
        sw.setOnCheckedChangeListener { b, on ->
            if (showingSeal) return@setOnCheckedChangeListener
            // The switch moves only once the book says so (the relay switch's rule): back until the owner answers.
            showingSeal = true; b.isChecked = !on; showingSeal = false
            com.innovation313.roshankhata.ui.AccessUi.ownerFirst(this, dao, getString(R.string.muhar_title)) {
                if (on) confirmSealOn() else setSealOff()
            }
        }
        findViewById<MaterialButton>(R.id.btnSeals).setOnClickListener {
            startActivity(Intent(this, SealsActivity::class.java))
        }
        // Home's Kitab ki Muhar card brings the owner straight to this card (not after a rotation).
        if (intent.getBooleanExtra(EXTRA_SEAL, false)) {
            val card = findViewById<View>(R.id.sealCard)
            card.post { card.requestRectangleOnScreen(android.graphics.Rect(0, 0, card.width, card.height), false) }
            intent.removeExtra(EXTRA_SEAL)
        }
    }

    /** What leaves the phone, said before the first seal is made. */
    private fun confirmSealOn() {
        if (isFinishing || isDestroyed) return
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.muhar_title)
            .setMessage(R.string.muhar_turn_on_body)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.muhar_turn_on) { _, _ ->
                val app = applicationContext
                lifecycleScope.launch {
                    val ok = withContext(Dispatchers.IO) { runCatching { com.innovation313.roshankhata.data.BookSeals.turnOn(dao) }.isSuccess }
                    if (ok) com.innovation313.roshankhata.ui.SealOffer.markDone(this@BackupActivity)
                    showSeal()
                    if (!ok) { Toast.makeText(this@BackupActivity, R.string.save_failed_not_saved, Toast.LENGTH_LONG).show(); return@launch }
                    // The first seal's witnesses at once, on AppScope (leaving the screen does not cut them short).
                    val asking = com.innovation313.roshankhata.data.AppScope.launch(Dispatchers.IO) {
                        com.innovation313.roshankhata.data.BookSeals.witnessHere(app)
                    }
                    asking.join()
                    if (!isFinishing && !isDestroyed) showSeal()
                }
            }
            .show()
    }

    private fun setSealOff() {
        lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { com.innovation313.roshankhata.data.BookSeals.turnOff(dao) }.isSuccess }
            // Said when it did not go off (22 Dec 2026, P5-22); showSeal reads the book, so the switch shows what is true.
            if (!ok && !isFinishing && !isDestroyed) Toast.makeText(this@BackupActivity, R.string.save_failed_not_saved, Toast.LENGTH_LONG).show()
            showSeal()
        }
    }

    /**
     * The switch and the status line from the book: "Last seal: Today 9:12 AM · answers from 3 of 3 time services" or
     * "No seal yet". An answer is counted only when it adds up on this phone; it is never called verified (7 Nov 2026,
     * the security review's M1). The switch is this phone's own and its changes are in Who did what (M9).
     */
    private fun showSeal() {
        lifecycleScope.launch {
            val st = withContext(Dispatchers.IO) { runCatching { com.innovation313.roshankhata.data.BookSeals.status(dao) }.getOrNull() }
                ?: return@launch
            if (isFinishing || isDestroyed) return@launch
            val sw = findViewById<com.google.android.material.switchmaterial.SwitchMaterial>(R.id.switchSeal)
            if (sw.isChecked != st.on) { showingSeal = true; sw.isChecked = st.on; showingSeal = false }
            val last = st.last
            findViewById<android.widget.TextView>(R.id.tvSealStatus).text = if (last == null) getString(R.string.muhar_status_none) else {
                val at = com.innovation313.roshankhata.data.WhenWords.whenWords(
                    last.sealedAt, System.currentTimeMillis(), com.innovation313.roshankhata.data.AndroidWords(this@BackupActivity)
                )
                Digits.string(resources, R.string.muhar_status_last,
                    androidx.core.text.BidiFormatter.getInstance().unicodeWrap(Digits.toLatin(at)), st.answered, st.of)
            }
            findViewById<MaterialButton>(R.id.btnSeals).visibility = if (last == null) View.GONE else View.VISIBLE
        }
    }

    companion object {
        private const val STATE_FILE_OPEN = "file_section_open"

        /** Open straight into "Continue with Google" when not connected yet. */
        const val EXTRA_CONNECT = "connect_google"
        /** Home's seal card: scroll to the Kitab ki Muhar card. */
        const val EXTRA_SEAL = "open_seal"

        /** The Backup screen, opening on the Google account picker if no account is connected. */
        fun connectIntent(context: android.content.Context): Intent =
            Intent(context, BackupActivity::class.java)
                .putExtra(EXTRA_CONNECT, !DriveAuth.isConnected(context))
    }

    /**
     * Save the backup in three places, because the owner could not find it in one.
     *
     * The file used to be written only to the cache directory and handed
     * straight to a share sheet. Two things went wrong with that, and both of
     * them cost the owner their backup:
     *
     *   - Android empties the cache whenever it wants space. The single file
     *     standing between a shopkeeper and the loss of their whole ledger
     *     could vanish with nobody touching it.
     *   - It was declared as application/json, which WhatsApp will not send and
     *     most file managers hide. The owner watched the share sheet succeed
     *     and then could not find the file anywhere.
     *
     * So now: Downloads (visible, permanent, no permission needed), an internal
     * copy the app can always restore from without the owner hunting for
     * anything, and only then the share sheet as an extra.
     */
    /** Back up now is writing (3 Nov 2026): a second tap waits for this one. */
    private var backingUp = false

    /**
     * Back up now (D14, 25 Nov 2026): the copies that leave the phone — Downloads and the share — are protected with
     * the owner's password unless he turned that off. The first one asks him for a password (and a hint) before a
     * single byte is written; he cancels, nothing is made, and it is never made open in its place.
     */
    private fun createBackup() {
        if (backingUp) return
        val app = applicationContext
        lifecycleScope.launch {
            val plan = withContext(Dispatchers.IO) { Backup.protectionPlan(app, com.innovation313.roshankhata.data.BackupProtection.Way.DOWNLOADS) }
            if (isFinishing || isDestroyed) return@launch
            if (plan is com.innovation313.roshankhata.data.BackupProtection.Plan.NeedFirstPassword) {
                askNewBackupPassword(firstFile = true) { saved ->
                    if (saved) createBackupNow() else Toast.makeText(this@BackupActivity, R.string.backup_prot_first_cancelled, Toast.LENGTH_LONG).show()
                }
            } else createBackupNow()
        }
    }

    private fun createBackupNow() {
        if (backingUp) return
        backingUp = true
        // The button itself shows how far the book is written (3 Nov 2026; a "Creating backup…" toast before).
        val motion = com.innovation313.roshankhata.ui.BackupButtonMotion(findViewById(R.id.btnBackup))
        motion.start()

        lifecycleScope.launch {
            val app = applicationContext
            // On the app's own scope (24 Dec 2026, R3a-08): leaving the screen let the file be made and nothing after it, so the
            // backup was never recorded. Only the words wait for the screen.
            val result = com.innovation313.roshankhata.data.AppScope.async(Dispatchers.IO) {
                // Streamed to one cache file, then copied (P6, 7 Oct): the
                // book is never held in memory as a string, however big.
                val plain = try {
                    Backup.exportToCache(app, dao, progress = { pct ->
                        runOnUiThread { if (!isFinishing && !isDestroyed) motion.progress(pct) }
                    })
                } catch (e: Exception) { null }
                // With a backup password set, the copies that leave the phone (Downloads, the share, the saved copy)
                // are the locked one, and the plain one goes at once (17 Nov 2026). A password set but unreadable makes
                // no backup at all rather than a plain one.
                var unavailable = false
                // Read back before it is called a backup (22 Dec 2026, B-02), with the reading a restore makes.
                val readable = plain?.let { Backup.readsBack(it) } ?: true
                val shop = Businesses.active(app).id
                if (plain != null) com.innovation313.roshankhata.data.BackupMarks.readBack(app, shop, readable)
                val shareFile = plain?.let { p ->
                    if (!readable) { p.delete(); return@let null }
                    try {
                        Backup.lockedCopy(app, p, com.innovation313.roshankhata.data.BackupProtection.Way.DOWNLOADS)?.also { p.delete() } ?: p
                    } catch (e: com.innovation313.roshankhata.data.BackupPassword.Unavailable) {
                        p.delete(); unavailable = true; null
                    } catch (e: Exception) {
                        p.delete(); null
                    }
                }
                val downloadPath = shareFile?.let { Backup.saveToDownloads(app, it) }
                // Said to be saved only when one of the two was (24 Dec 2026, R3a-03): on a full phone neither was written, the
                // dialog said "saved inside Roshan Khata", and the weekly reminder and the Drive backup were put off for it.
                val inside = shareFile?.let { Backup.writeInternalCopy(app, it) }
                val saved = downloadPath != null || inside != null
                // A successful backup clears the home-screen reminder.
                if (saved) BackupReminder.recordBackupOf(app, shop) else shareFile?.delete()

                val why = if (!readable) R.string.backup_unreadable_body else if (unavailable) R.string.backup_pw_unavailable else R.string.backup_failed
                Triple(downloadPath, shareFile.takeIf { saved }, why)
            }.await()

            val (downloadPath, shareFile, why) = result
            val locked = shareFile != null && com.innovation313.roshankhata.data.BackupSeal.isSealed(shareFile)

            if (shareFile == null) {
                backingUp = false
                motion.failed()
                if (why == R.string.backup_unreadable_body) sayUnreadable()
                else Toast.makeText(this@BackupActivity, why, Toast.LENGTH_LONG).show()
                return@launch
            }

            // The ring closes into its check first, then: tell the owner exactly where it went. "Backup
            // created" is useless if they cannot then find the thing.
            motion.done {
                backingUp = false
                if (isFinishing || isDestroyed) return@done
                // Hudhud nods at the title's end (31 Dec 2026, ui/HudhudGuest); without him the title is the dialog's own.
                val head = com.innovation313.roshankhata.ui.HudhudGuest.heading(this@BackupActivity, R.string.backup_done_title)
                MaterialAlertDialogBuilder(this@BackupActivity)
                    .setTitle(R.string.backup_done_title)
                    .apply { if (head != null) setCustomTitle(head) }
                    .setMessage(
                        (if (downloadPath != null) {
                            getString(R.string.backup_done_saved, downloadPath)
                        } else {
                            getString(R.string.backup_done_internal)
                        }) + "\n\n" + getString(if (locked) R.string.backup_prot_done_locked else R.string.backup_prot_done_open)
                    )
                    .setNegativeButton(R.string.ok, null)
                    .setPositiveButton(R.string.share_copy) { _, _ ->
                        if (shareFile != null) shareBackup(shareFile)
                    }
                    .show()
                    // The window's own name, which a title of ours does not give it (TalkBack says it as the dialog opens).
                    .setTitle(R.string.backup_done_title)
            }
        }
    }

    /** The new backup did not read back: the older ones stand, and this needs more than a toast. */
    private fun sayUnreadable() {
        if (isFinishing || isDestroyed) return
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.backup_unreadable_title)
            .setMessage(R.string.backup_unreadable_body)
            .setPositiveButton(R.string.ok, null)
            .show()
    }

    /**
     * To the computer over WiFi (20 Oct): scan the code the Windows app shows
     * (its window "From phone"), then send this book there, sealed with the
     * code's secret (data/WifiSync). The scanner is Play services' own, as
     * for customer cards, so the app still asks for no camera permission.
     * Cancelling the scanner says nothing.
     */
    private fun scanComputer(take: Boolean) {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .enableAutoZoom()
            .build()
        GmsBarcodeScanning.getClient(this, options).startScan()
            .addOnSuccessListener { barcode ->
                val pairing = WifiSync.parsePairing(barcode.rawValue)
                if (pairing == null) {
                    Toast.makeText(this, R.string.wifi_send_not_computer, Toast.LENGTH_LONG).show()
                    return@addOnSuccessListener
                }
                if (take) takeFromComputer(pairing) else sendToComputer(pairing)
            }
            .addOnFailureListener {
                Toast.makeText(this, R.string.qr_scan_failed, Toast.LENGTH_LONG).show()
            }
    }

    /**
     * The book to the computer (D14): a file that leaves the phone, so it is protected like the others — the computer
     * asks the password (and shows the hint) when it reads it. The first file asks for a password before anything is sent.
     */
    private fun sendToComputer(pairing: WifiSync.Pairing) {
        val app = applicationContext
        lifecycleScope.launch {
            val plan = withContext(Dispatchers.IO) { Backup.protectionPlan(app, com.innovation313.roshankhata.data.BackupProtection.Way.TO_COMPUTER) }
            if (isFinishing || isDestroyed) return@launch
            if (plan is com.innovation313.roshankhata.data.BackupProtection.Plan.NeedFirstPassword) {
                askNewBackupPassword(firstFile = true) { saved ->
                    if (saved) sendToComputerNow(pairing) else Toast.makeText(this@BackupActivity, R.string.backup_prot_first_cancelled, Toast.LENGTH_LONG).show()
                }
            } else sendToComputerNow(pairing)
        }
    }

    private fun sendToComputerNow(pairing: WifiSync.Pairing) {
        Toast.makeText(this, R.string.wifi_send_sending, Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            var unavailable = false
            var locked = false
            val outcome = withContext(Dispatchers.IO) {
                // The same streamed backup file every other path uses (P6), sent as it is read:
                // never held whole (22 Oct 2026, the review).
                val plain = try { Backup.exportToCache(this@BackupActivity, dao) } catch (e: Exception) { null }
                    ?: return@withContext null
                val file = try {
                    Backup.lockedCopy(this@BackupActivity, plain, com.innovation313.roshankhata.data.BackupProtection.Way.TO_COMPUTER)?.also { plain.delete(); locked = true } ?: plain
                } catch (e: com.innovation313.roshankhata.data.BackupPassword.Unavailable) {
                    plain.delete(); unavailable = true; return@withContext null
                } catch (e: Exception) {
                    plain.delete(); return@withContext null
                }
                try {
                    if (file.length() > WifiSync.MAX_BYTES) return@withContext WifiSync.Outcome.Refused(WifiSync.TOO_BIG)
                    try { WifiSync.sendFile(pairing, file) } catch (e: Exception) { WifiSync.Outcome.Unreachable }
                } finally {
                    // A locked copy is this send's own; the plain one stays for the cache's sweep as it always did.
                    if (locked) file.delete()
                }
            }
            if (isFinishing || isDestroyed) return@launch
            val protection = getString(if (locked) R.string.backup_prot_done_locked else R.string.backup_prot_done_open)
            val message = when (outcome) {
                null -> getString(if (unavailable) R.string.backup_pw_unavailable else R.string.backup_failed)
                is WifiSync.Outcome.Sent -> getString(R.string.wifi_send_done) + "\n\n" + protection
                is WifiSync.Outcome.Refused -> getString(R.string.wifi_send_refused)
                WifiSync.Outcome.Unreachable -> getString(R.string.wifi_send_unreachable)
            }
            MaterialAlertDialogBuilder(this@BackupActivity)
                .setTitle(R.string.wifi_send_title)
                .setMessage(message)
                .setPositiveButton(R.string.ok, null)
                .show()
        }
    }

    /**
     * The computer's book onto this phone (20 Oct): asked for over the same
     * pairing, then through the same parse-and-confirm as a chosen file, so
     * nothing here is replaced before the owner has read what is in it.
     */
    private fun takeFromComputer(pairing: WifiSync.Pairing) {
        Toast.makeText(this, R.string.wifi_take_asking, Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            // The book is written to the cache as it arrives, never held whole (23 Oct 2026, the review report R46);
            // a book too big for this phone is refused before it is read, and running out of memory reading it after
            // is said, not a crash.
            val into = File(File(cacheDir, "backups").apply { mkdirs() }, "from_computer.txt")
            val pulled = withContext(Dispatchers.IO) {
                try { WifiSync.pull(pairing, into) }
                catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: OutOfMemoryError) { runCatching { into.delete() }; WifiSync.Pulled.TooBig }
                catch (e: Exception) { WifiSync.Pulled.Unreachable }
            }
            if (isFinishing || isDestroyed) return@launch
            when (pulled) {
                is WifiSync.Pulled.Got -> readPulled(pulled.file)
                WifiSync.Pulled.TooBig -> tell(R.string.wifi_take_too_big)
                WifiSync.Pulled.Refused -> tell(R.string.wifi_take_refused)
                WifiSync.Pulled.Unreachable -> tell(R.string.wifi_send_unreachable)
            }
        }
    }

    /**
     * The computer's book as it arrived: a locked one (D14: the computer protects the copy it gives out) asks its
     * password, showing the hint, then is read again; nothing is replaced before the read is Ok.
     */
    private fun readPulled(file: File, tries: Int = 0) {
        lifecycleScope.launch {
            val passwords = withContext(Dispatchers.IO) { backupPasswords() }
            val parsed = withContext(Dispatchers.IO) {
                try { BackupCodec.parseFile(file, passwords) }
                catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: OutOfMemoryError) { null }
            }
            if (isFinishing || isDestroyed) return@launch
            if (parsed == null) { tell(R.string.wifi_take_too_big); return@launch }
            lockedHint = withContext(Dispatchers.IO) { com.innovation313.roshankhata.data.BackupSeal.hintOf(file) }
            handleParseResult(parsed.first, parsed.second, title = R.string.wifi_take_button, tries = tries, again = { n -> readPulled(file, n) })
        }
    }

    /** In place of "Live with …" while the server answers and the other device has not been heard for a day; null: none such. */
    private var liveSilent: String? = null

    /** The live card's second reading (relay switch, held changes, what waits) for the status shown last. */
    private var liveExtras: kotlinx.coroutines.Job? = null

    /** What live sync is doing, in a line; and whether it may be turned off. */
    private fun showLive(s: LiveRunner.Status) {
        val bidi = androidx.core.text.BidiFormatter.getInstance()
        val said = when (s) {
            LiveRunner.Status.Off -> getString(R.string.live_status_off)
            LiveRunner.Status.NotPaired -> getString(R.string.live_status_not_paired)
            LiveRunner.Status.Waiting -> getString(R.string.live_status_waiting)
            LiveRunner.Status.NotHere -> getString(R.string.live_status_not_here)
            is LiveRunner.Status.Live -> getString(
                if (s.relay) R.string.live_status_relay else R.string.live_status_live,
                // The computer's name and the time kept whole in a right-to-left sentence (lesson 30).
                bidi.unicodeWrap(s.computer?.takeIf { it.isNotBlank() } ?: getString(R.string.live_title)),
                bidi.unicodeWrap(Digits.toLatin(java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(s.at))))
            )
            LiveRunner.Status.Unreachable -> getString(R.string.live_status_unreachable)
            is LiveRunner.Status.RelayDown -> getString(R.string.live_status_relay_down, bidi.unicodeWrap(liveWhy(s.why)))
            // Which device to update (24 Nov 2026, BC-248): the other one's number against this build's own.
            is LiveRunner.Status.UpdateNeeded -> com.innovation313.roshankhata.data.LiveWhy.skewText(
                com.innovation313.roshankhata.data.AndroidWords(this), s.why
            ) ?: getString(R.string.live_status_update_both, bidi.unicodeWrap(s.why))
            is LiveRunner.Status.KeyBusy -> getString(R.string.live_status_key_busy, bidi.unicodeWrap(s.why))
            LiveRunner.Status.Halted -> getString(R.string.live_status_halted)
            LiveRunner.Status.NotAccepted -> getString(R.string.live_status_not_accepted)
            LiveRunner.Status.Rejoin -> getString(R.string.live_status_rejoin)
            is LiveRunner.Status.Failed -> getString(R.string.live_status_failed, bidi.unicodeWrap(liveWhy(s.why)))
        }
        // By the internet the server answered, which is not the computer answering (BC-3012): what the last reading found
        // of devices not heard for a day stands in place of "Live with …".
        if (s !is LiveRunner.Status.Live || !s.relay) liveSilent = null
        val text = liveSilent ?: said
        val shown = if (LiveRunner.mismatch.value) text + "\n" + getString(R.string.live_mismatch) else text
        findViewById<android.widget.TextView>(R.id.tvLiveStatus).text = shown
        // The two roads (3 Nov 2026): the one in use, or none answering; hidden until a computer keeps this book.
        val road = when (s) {
            is LiveRunner.Status.Live -> if (s.relay) com.innovation313.roshankhata.ui.LiveTrafficView.Road.RELAY
                else com.innovation313.roshankhata.ui.LiveTrafficView.Road.WIFI
            LiveRunner.Status.Unreachable, is LiveRunner.Status.RelayDown -> com.innovation313.roshankhata.ui.LiveTrafficView.Road.DOWN
            LiveRunner.Status.NotHere, LiveRunner.Status.Halted, is LiveRunner.Status.Failed,
            is LiveRunner.Status.UpdateNeeded, is LiveRunner.Status.KeyBusy -> com.innovation313.roshankhata.ui.LiveTrafficView.Road.IDLE
            else -> null
        }
        findViewById<com.innovation313.roshankhata.ui.LiveTrafficView>(R.id.liveTraffic).apply {
            visibility = if (road == null) android.view.View.GONE else android.view.View.VISIBLE
            road?.let { this.road = it }
        }
        val waitingChip = findViewById<android.widget.TextView>(R.id.tvLiveWaiting)
        // While no road carries (none answering, or the other device not here), as the computer's window says it.
        val roadsWait = road == com.innovation313.roshankhata.ui.LiveTrafficView.Road.DOWN ||
            road == com.innovation313.roshankhata.ui.LiveTrafficView.Road.IDLE
        if (!roadsWait) waitingChip.visibility = android.view.View.GONE
        val off = s == LiveRunner.Status.Off || s == LiveRunner.Status.Rejoin || s == LiveRunner.Status.NotAccepted
        findViewById<MaterialButton>(R.id.btnLiveStop).visibility = if (off) android.view.View.GONE else android.view.View.VISIBLE
        findViewById<MaterialButton>(R.id.btnLiveDevices).visibility = if (off) android.view.View.GONE else android.view.View.VISIBLE
        val relay = if (off) android.view.View.GONE else android.view.View.VISIBLE
        findViewById<android.view.View>(R.id.switchLiveRelay).visibility = relay
        findViewById<android.view.View>(R.id.tvLiveRelayHint).visibility = relay
        // One reading at a time, for the newest status: an older one finishing late put "changes waiting" under a
        // Live card (3 Nov 2026, the review).
        liveExtras?.cancel()
        liveExtras = if (off) null else lifecycleScope.launch {
            val on = withContext(Dispatchers.IO) { runCatching { dao.settingValue(com.innovation313.roshankhata.data.BookSettings.LIVE_RELAY) == "1" }.getOrDefault(false) }
            showRelay(on)
            // Changes from the other device this book could not take yet, said here too (R52: only the computer's
            // window said it). A day later they are given up into the conflicts list (Devices and conflicts).
            val app = applicationContext
            val syncState = withContext(Dispatchers.IO) { runCatching { LiveSync.state(KhataDatabase.get(app).syncSql()) }.getOrNull() }
            val held = syncState?.held ?: 0
            // While no road answers: how many of this phone's changes wait to go (they go once a road answers).
            val waiting = (syncState?.waiting ?: 0L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            val clock = System.currentTimeMillis()
            val peers = syncState?.peers.orEmpty()
            val byRelay = s is LiveRunner.Status.Live && s.relay
            val silent = if (byRelay) com.innovation313.roshankhata.data.LivePeers.silent(peers, clock) else emptyList()
            val silentText = silent.takeIf { it.isNotEmpty() }?.joinToString("\n") { p ->
                bidi.unicodeWrap(p.name?.takeIf { it.isNotBlank() } ?: "—") dot (p.seen?.takeIf { it <= clock }
                    ?.let { getString(R.string.live_device_seen, bidi.unicodeWrap(Digits.toLatin(com.innovation313.roshankhata.ui.Format.dateTime(it)))) }
                    ?: getString(R.string.live_device_never))
            }
            if (silentText != liveSilent) { liveSilent = silentText; showLive(s); return@launch }
            if ((roadsWait && waiting > 0) || (byRelay && com.innovation313.roshankhata.data.LivePeers.changesWait(waiting.toLong(), peers, clock))) {
                waitingChip.text = Digits.quantity(resources, R.plurals.live_changes_waiting, waiting, waiting)
                if (waitingChip.visibility != android.view.View.VISIBLE) {
                    waitingChip.visibility = android.view.View.VISIBLE
                    com.innovation313.roshankhata.ui.MotionKit.popIn(waitingChip, duration = 200, from = 0.92f)
                }
            } else waitingChip.visibility = android.view.View.GONE
            // The relay cannot ring this phone (no Firebase key there, R70): said, instead of "fine" everywhere.
            val wakeOff = on && withContext(Dispatchers.IO) {
                runCatching { com.innovation313.roshankhata.data.LiveCloud.wakeOff(KhataDatabase.get(app).syncSql()) }.getOrDefault(false)
            }
            val extra = listOfNotNull(
                if (held > 0) Digits.string(resources, R.string.live_held, held) else null,
                if (wakeOff) getString(R.string.live_wake_off) else null
            )
            val tv = findViewById<android.widget.TextView>(R.id.tvLiveStatus)
            if (extra.isNotEmpty() && tv.text.toString() == shown) tv.text = (listOf(shown) + extra).joinToString("\n")
        }
    }

    /**
     * A refusal's reason code in the owner's language (23 Oct 2026, the review's R48: "another computer" stood in
     * English inside an Urdu sentence). A code not known here (a relay's new word, "schema 39") is shown as it is.
     * The table is shared with the computer's Live sync window (`LiveWhy`).
     */
    private fun liveWhy(why: String): String =
        com.innovation313.roshankhata.data.LiveWhy.text(com.innovation313.roshankhata.data.AndroidWords(this), why)

    /** The relay switch set from the book, without asking again. */
    private var showingRelay = false

    private fun showRelay(on: Boolean) {
        val sw = findViewById<com.google.android.material.switchmaterial.SwitchMaterial>(R.id.switchLiveRelay)
        if (sw.isChecked == on) return
        showingRelay = true
        sw.isChecked = on
        showingRelay = false
    }

    private fun setRelay(on: Boolean) {
        lifecycleScope.launch {
            // What the book says after the write is what the switch shows (22 Dec 2026, P5-22, W4-08): a write that failed left
            // it on "off" while the book still went through the relay.
            val now = withContext(Dispatchers.IO) {
                runCatching { dao.setSetting(com.innovation313.roshankhata.data.BookSettings.LIVE_RELAY, if (on) "1" else null) }
                runCatching { dao.settingValue(com.innovation313.roshankhata.data.BookSettings.LIVE_RELAY) == "1" }.getOrDefault(!on)
            }
            // Google forgets this phone's wake-up address too (PushWake), once the relay is really off.
            if (!on && !now) com.innovation313.roshankhata.data.PushWake.off(this@BackupActivity)
            if (isFinishing || isDestroyed) return@launch
            showRelay(now)
            if (now != on) Toast.makeText(this@BackupActivity, R.string.save_failed_not_saved, Toast.LENGTH_LONG).show()
        }
    }

    /** The computer's live code (More → Live sync on Windows), then this book sent there to join. */
    private fun scanLive() {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .enableAutoZoom()
            .build()
        GmsBarcodeScanning.getClient(this, options).startScan()
            .addOnSuccessListener { barcode ->
                val invite = LiveWire.parseInvite(barcode.rawValue)
                if (invite == null) {
                    Toast.makeText(this, R.string.live_not_live_code, Toast.LENGTH_LONG).show()
                    return@addOnSuccessListener
                }
                // The computer's "give" code takes no book from this phone: it gives its own (Take a shop's book).
                if (invite.give) {
                    MaterialAlertDialogBuilder(this).setTitle(R.string.live_title).setMessage(R.string.live_give_code_wrong_place)
                        .setPositiveButton(R.string.ok, null).show()
                    return@addOnSuccessListener
                }
                // A phone's code: two phones meet only through the internet relay, so the owner is asked before the
                // relay is turned on for this book (23 Oct 2026, the review's R11: it was turned on, then said after).
                if (invite.phone) {
                    MaterialAlertDialogBuilder(this).setTitle(R.string.live_title)
                        .setMessage(getString(R.string.live_phone_relay_ask) + "\n\n" + getString(R.string.live_relay_help))
                        .setPositiveButton(R.string.ok) { _, _ -> joinComputer(invite) }
                        .setNegativeButton(R.string.cancel, null)
                        .show()
                    return@addOnSuccessListener
                }
                joinComputer(invite)
            }
            .addOnFailureListener {
                Toast.makeText(this, R.string.qr_scan_failed, Toast.LENGTH_LONG).show()
            }
    }

    /**
     * Turns live sync on for this book (if it was not), and sends the book
     * with its sync identity to the computer. The computer shows its usual
     * restore confirmation; once the owner says yes there, the rounds begin.
     *
     * Until that yes, nothing this phone knew changes (22 Oct 2026, the
     * review): a computer it already synced with keeps its place, a book
     * that did not sync before goes back to not syncing when the book never
     * reached the computer, and the whole pairing runs on the app's own
     * scope, so turning the phone or pressing Back cannot leave it half made.
     */
    private fun joinComputer(invite: LiveWire.Invite) {
        Toast.makeText(this, R.string.wifi_send_sending, Toast.LENGTH_SHORT).show()
        val appContext = applicationContext
        lifecycleScope.launch {
            val sent = com.innovation313.roshankhata.data.AppScope.async { pairWith(appContext, invite) }.await()
            if (isFinishing || isDestroyed) return@launch
            val message = when (sent) {
                null -> getString(R.string.backup_failed)
                // The pairing's code too: the computer shows the same four digits beside its yes (22 Oct 2026).
                is LiveWire.Sent.Taken -> getString(if (invite.phone) R.string.live_sent_phone else R.string.live_sent) +
                    (sent.code?.let { "\n\n" + getString(R.string.live_pair_code, it) } ?: "")
                LiveWire.Sent.Refused -> getString(R.string.wifi_send_refused)
                is LiveWire.Sent.OtherVersion -> liveWhy(sent.why)
                LiveWire.Sent.Unreachable -> getString(R.string.wifi_send_unreachable)
            }
            MaterialAlertDialogBuilder(this@BackupActivity)
                .setTitle(R.string.live_title)
                .setMessage(message)
                .setPositiveButton(R.string.ok, null)
                .show()
        }
    }

    /** The pairing itself; null when the book could not be made into a copy to send. */
    private suspend fun pairWith(context: android.content.Context, invite: LiveWire.Invite): LiveWire.Sent? {
        val sql = KhataDatabase.get(context).syncSql()
        val wasOn = LiveSync.identity(sql) != null
        // The relay as it was: a phone's pairing turns it on, and one that is not taken leaves it as it was (R11).
        val relayWasOff = invite.phone && runCatching {
            KhataDatabase.get(context).khataDao().settingValue(com.innovation313.roshankhata.data.BookSettings.LIVE_RELAY) != "1"
        }.getOrDefault(false)
        val sent: LiveWire.Sent? = try {
            val id = LiveSync.enable(sql, LiveRunner.install(context), LiveRunner.deviceName(), marks = LiveRunner.marks(context))
            val joinerMark = LiveSync.nextJoinerMark(sql)
            // A phone meets this one through the relay alone (it serves no WiFi rounds): the relay is turned on for
            // the book before the copy is taken, so the joiner's copy has it on too (23 Oct 2026).
            if (invite.phone) KhataDatabase.get(context).khataDao().setSetting(com.innovation313.roshankhata.data.BookSettings.LIVE_RELAY, "1")
            // The book's other devices and how far this one has read each, as the copy will hold them; this phone
            // holds back its word to them at those lines until they know the joiner (LiveCrew).
            val peersAtCopy = com.innovation313.roshankhata.data.LiveCrew.offerPeers(sql)
            com.innovation313.roshankhata.data.LiveCrew.holdForCopy(sql, peersAtCopy)
            // The book is taken after this line: whatever changes after it is sent again
            // in the first rounds, and a row that lands twice lands as one.
            val seq = LiveSync.lastSeq(sql)
            LiveRound.holdFrom(sql, seq)
            val file = Backup.exportToCache(context, KhataDatabase.get(context).khataDao())
            try {
            if (file.length() > LiveWire.MAX_BYTES) LiveWire.Sent.Refused
            else {
                val pair = LiveSync.newHex(8)
                // The book read from its file as it goes out, never held whole (22 Oct 2026, the review).
                val offer = LiveWire.Offer(
                    id.book, id.key, id.device, id.name, seq, ByteArray(0), joinerMark, pair, peers = peersAtCopy,
                    // Every letter taken in the book as this phone knows it: the joiner never gives one of them again (R05).
                    marks = LiveSync.knownMarks(sql)
                )
                val outcome = LiveWire.sendOfferFile(invite, offer, file)
                if (outcome is LiveWire.Sent.Taken) {
                    // The computer has the book; its owner has not said yes yet. The first round it answers
                    // makes it this phone's computer (LiveRound.take); until then any earlier one stays.
                    val hosts = listOf(outcome.host) + invite.hosts.filter { it != outcome.host }
                    LiveRound.setPending(sql, LiveRound.Target(hosts, invite.port, seq, invite.computer, pair = pair, phone = invite.phone), wasOff = !wasOn, relayWasOff = relayWasOff)
                }
                outcome
            }
            } finally {
                // The whole book, PIN hashes included, does not linger in the cache once sent (23 Oct 2026).
                file.delete()
            }
        } catch (e: Exception) {
            null
        }
        // Nothing reached the other device: the holds made for the copy go; and if this phone did not sync before, as it was.
        if (sent !is LiveWire.Sent.Taken) runCatching { com.innovation313.roshankhata.data.LiveCrew.dropCopyHold(sql) }
        if (sent !is LiveWire.Sent.Taken) runCatching { LiveRound.releaseEarlyHold(sql) }
        if (sent !is LiveWire.Sent.Taken && !wasOn) runCatching { LiveSync.disable(sql) }
        if (sent !is LiveWire.Sent.Taken && relayWasOff) runCatching {
            KhataDatabase.get(context).khataDao().setSetting(com.innovation313.roshankhata.data.BookSettings.LIVE_RELAY, null)
        }
        com.innovation313.roshankhata.data.NumberMark.mark = runCatching { LiveSync.mark(sql) }.getOrNull()
        return sent
    }

    /**
     * This phone takes a shop's book from another phone (23 Oct 2026): it shows a live code on the shop's WiFi;
     * the phone with the book scans it and sends the book; the owner sees the same four digits on both, and what
     * this phone would lose, before anything is replaced. The window waits 15 minutes; closing it stops listening.
     */
    private fun showReceive() {
        // One window at a time: the code is now made off the main thread, so a second tap could land meanwhile.
        if (receiveOpening?.isActive == true) return
        val receive = com.innovation313.roshankhata.data.LiveReceive(applicationContext)
        val name = LiveRunner.deviceName()
        var dialog: androidx.appcompat.app.AlertDialog? = null
        receiveOpening = lifecycleScope.launch {
            // The phone's WiFi addresses listed and a port bound on IO, the code's picture drawn on Default (the ANR
            // audit of 2 Dec 2026, L8 and L5): the interface list and the bind are system calls that can take
            // seconds on a busy phone, and the QR is 518,400 pixels set one by one.
            var text: String? = null
            val picture = try {
                text = withContext(Dispatchers.IO) {
                    receive.open(name) { arrived ->
                        runOnUiThread {
                            if (isFinishing || isDestroyed) { receive.close(); return@runOnUiThread }
                            dialog?.dismiss()
                            confirmReceive(receive, arrived)
                        }
                    }
                }
                text?.let { com.innovation313.roshankhata.ui.QrImage.make(it, 720) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                // The screen went while the code was being made: nothing listens on for a window never shown.
                receive.close()
                throw e
            }
            if (isFinishing || isDestroyed) { receive.close(); return@launch }
            if (text == null || picture == null) {
                receive.close()
                MaterialAlertDialogBuilder(this@BackupActivity).setTitle(R.string.live_title).setMessage(R.string.live_receive_no_wifi)
                    .setPositiveButton(R.string.ok, null).show()
                return@launch
            }
            val pad = (20 * resources.displayMetrics.density).toInt()
            val box = android.widget.LinearLayout(this@BackupActivity).apply {
                orientation = android.widget.LinearLayout.VERTICAL
                setPadding(pad, pad / 2, pad, 0)
                // Never so large that the steps under it are out of sight (22 Dec 2026, P5-18): 280dp, or 45% of a short
                // screen; what still does not fit is scrolled to.
                val screen = resources.displayMetrics
                val side = minOf((280 * screen.density).toInt(), (screen.heightPixels * 0.45f).toInt())
                addView(android.widget.ImageView(this@BackupActivity).apply {
                    setImageBitmap(picture)
                    contentDescription = getString(R.string.live_receive)
                }, android.widget.LinearLayout.LayoutParams(side, side).apply { gravity = android.view.Gravity.CENTER_HORIZONTAL })
                addView(android.widget.TextView(this@BackupActivity).apply {
                    setText(R.string.live_receive_steps)
                    setTextColor(androidx.core.content.ContextCompat.getColor(this@BackupActivity, R.color.ink))
                    textSize = 14f
                    textAlignment = View.TEXT_ALIGNMENT_VIEW_START
                    setPadding(0, pad / 2, 0, 0)
                })
            }
            dialog = MaterialAlertDialogBuilder(this@BackupActivity)
                .setTitle(R.string.live_receive)
                .setView(android.widget.ScrollView(this@BackupActivity).apply { addView(box) })
                .setNegativeButton(R.string.cancel) { _, _ -> receive.close() }
                // The computer cannot scan this code (no camera): it shows a give code of its own, scanned from here.
                .setNeutralButton(R.string.live_receive_scan_pc) { _, _ -> receive.close(); scanGive() }
                .setOnCancelListener { receive.close() }
                .show()
            // Not answered in 15 minutes: the code goes.
            lifecycleScope.launch {
                kotlinx.coroutines.delay(15 * 60_000L)
                if (dialog?.isShowing == true) { dialog?.dismiss(); receive.close() }
            }
        }
    }

    /** The receive window's code being made ([showReceive]): a second tap meanwhile opens nothing more. */
    private var receiveOpening: kotlinx.coroutines.Job? = null

    /**
     * The computer's give code (More → Live sync → Give this book to a phone), scanned: its book is asked for over
     * the shop's WiFi and comes to the same confirmation as a phone's (23 Oct 2026).
     */
    private fun scanGive() {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .enableAutoZoom()
            .build()
        GmsBarcodeScanning.getClient(this, options).startScan()
            .addOnSuccessListener { barcode ->
                val invite = LiveWire.parseInvite(barcode.rawValue)
                if (invite == null || !invite.give) {
                    MaterialAlertDialogBuilder(this).setTitle(R.string.live_receive).setMessage(R.string.live_receive_not_give)
                        .setPositiveButton(R.string.ok, null).show()
                    return@addOnSuccessListener
                }
                pullGiven(invite)
            }
            .addOnFailureListener {
                Toast.makeText(this, R.string.qr_scan_failed, Toast.LENGTH_LONG).show()
            }
    }

    private fun pullGiven(invite: LiveWire.Invite) {
        Toast.makeText(this, R.string.wifi_take_asking, Toast.LENGTH_SHORT).show()
        val receive = com.innovation313.roshankhata.data.LiveReceive(applicationContext)
        lifecycleScope.launch {
            val pulled = withContext(Dispatchers.IO) {
                runCatching { receive.pull(invite, LiveRunner.deviceName()) }
                    .getOrDefault(com.innovation313.roshankhata.data.LiveReceive.Pulled.Refused)
            }
            if (isFinishing || isDestroyed) { receive.close(); return@launch }
            when (pulled) {
                is com.innovation313.roshankhata.data.LiveReceive.Pulled.Got -> confirmReceive(receive, pulled.arrived)
                else -> {
                    receive.close()
                    val why = when (pulled) {
                        com.innovation313.roshankhata.data.LiveReceive.Pulled.Unreachable -> getString(R.string.live_receive_pc_unreachable)
                        is com.innovation313.roshankhata.data.LiveReceive.Pulled.OtherVersion -> liveWhy(pulled.why)
                        else -> getString(R.string.live_receive_pc_refused)
                    }
                    MaterialAlertDialogBuilder(this@BackupActivity).setTitle(R.string.live_receive).setMessage(why)
                        .setPositiveButton(R.string.ok, null).show()
                }
            }
        }
    }

    /** The book came: the owner sees who sent it, the pairing's code and what this phone would lose, then says yes. */
    private fun confirmReceive(receive: com.innovation313.roshankhata.data.LiveReceive, arrived: com.innovation313.roshankhata.data.LiveReceive.Arrived) {
        lifecycleScope.launch {
            val loss = withContext(Dispatchers.IO) {
                runCatching { com.innovation313.roshankhata.data.RestoreCheck.of(dao, arrived.data) }.getOrNull()
                    ?: com.innovation313.roshankhata.data.RestoreCheck.UNKNOWN
            }
            if (isFinishing) { receive.close(); return@launch }
            val lost = loss.takeIf { !it.none }?.let { l ->
                getString(R.string.restore_loss_intro) + "\n" +
                    com.innovation313.roshankhata.data.RestoreCheck.lines(l, com.innovation313.roshankhata.data.AndroidWords(this@BackupActivity)) { Format.dateTime(it) }
                        .joinToString("\n") { "• $it" } + "\n\n" + getString(R.string.restore_loss_kept)
            }
            val sender = arrived.offer.name.ifBlank { getString(R.string.live_title) }
            // From the computer's give code: the code is checked on the computer's screen, and the two meet on the WiFi too.
            val offerText = getString(if (arrived.from != null) R.string.live_receive_offer_pc else R.string.live_receive_offer, sender, arrived.offer.code ?: "----")
            val message = listOfNotNull(offerText, lost).joinToString("\n\n")
            val b = MaterialAlertDialogBuilder(this@BackupActivity)
                .setTitle(R.string.live_receive)
                .setMessage(message)
                .setNegativeButton(R.string.cancel) { _, _ -> receive.close() }
                .setPositiveButton(R.string.restore_replace) { _, _ -> takeReceived(receive, arrived) }
                .setCancelable(false)
            if (lost == null) { b.show(); return@launch }
            val agree = android.widget.CheckBox(this@BackupActivity).apply { setText(R.string.restore_loss_agree) }
            val pad = (20 * resources.displayMetrics.density).toInt()
            b.setView(android.widget.FrameLayout(this@BackupActivity).apply { setPadding(pad, 0, pad, 0); addView(agree) })
            val d = b.show()
            val replace = d.getButton(android.content.DialogInterface.BUTTON_POSITIVE)
            replace.isEnabled = false
            agree.setOnCheckedChangeListener { _, on -> replace.isEnabled = on }
        }
    }

    private fun takeReceived(receive: com.innovation313.roshankhata.data.LiveReceive, arrived: com.innovation313.roshankhata.data.LiveReceive.Arrived) {
        // The same steps as a restore (3 Nov 2026): this book kept, replaced with the shop's, live sync joined.
        val steps = com.innovation313.roshankhata.ui.RestoreSteps.show(
            this, getString(R.string.restoring), arrived.data.businessName,
            listOf(
                com.innovation313.roshankhata.ui.RestoreSteps.Step(getString(R.string.restore_step_kept), getString(R.string.restore_step_kept_why), failed = getString(R.string.restore_step_kept_failed)),
                com.innovation313.roshankhata.ui.RestoreSteps.Step(getString(R.string.restore_step_replaced), failed = getString(R.string.restore_step_replaced_failed)),
                com.innovation313.roshankhata.ui.RestoreSteps.Step(getString(R.string.restore_step_joined), failed = getString(R.string.restore_step_joined_failed))
            )
        )
        steps.start(0)
        val appContext = applicationContext
        lifecycleScope.launch {
            // How far it got, so a failure after the book was replaced is not called "nothing changed".
            var reached = -1
            // On the app's own scope: a screen turned mid-way does not leave the book half replaced.
            val outcome = com.innovation313.roshankhata.data.AppScope.async {
                runCatching {
                    com.innovation313.roshankhata.data.LiveReceive.take(appContext, arrived) { i ->
                        reached = i
                        steps.done(i)
                        if (i < 2) steps.start(i + 1)
                    }
                }
            }.await()
            receive.close()
            val ok = outcome.getOrDefault(false)
            when {
                // Joined (step 2) is done even when what followed it failed (the rounds' restart): the book is the
                // shop's and syncs, so it is said as done — not "Not restored" under three ticks (3 Nov 2026, the review).
                ok || reached >= 2 -> steps.finish(getString(R.string.restore_done), getString(R.string.live_receive_done), getString(R.string.ok), glad = ok) { recreate() }
                outcome.isSuccess -> {
                    steps.failed(0)
                    steps.finish(getString(R.string.restore_not_done), getString(R.string.restore_keep_failed), getString(R.string.ok)) {}
                }
                else -> {
                    steps.failRunning()
                    // Replaced but not joined is still a restore: the heading says what happened to the book, the
                    // crossed step and the words what did not.
                    steps.finish(
                        getString(if (reached >= 1) R.string.restore_done else R.string.restore_not_done),
                        getString(if (reached >= 1) R.string.restore_join_failed else R.string.snapshot_restore_failed),
                        getString(R.string.ok)
                    ) { if (reached >= 1) recreate() }
                }
            }
        }
    }

    /** Asks before live sync ends, saying how many changes the other devices have not taken yet (22 Dec 2026, H7-11): they go with it. */
    private fun confirmLiveStop() {
        lifecycleScope.launch {
            val waiting = withContext(Dispatchers.IO) {
                runCatching { LiveSync.state(KhataDatabase.get(this@BackupActivity).syncSql()).waiting }.getOrDefault(0L)
            }.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            if (isFinishing || isDestroyed) return@launch
            val message = listOfNotNull(
                if (waiting > 0) Digits.quantity(resources, R.plurals.live_changes_waiting, waiting, waiting) else null,
                getString(R.string.live_stop_confirm)
            ).joinToString("\n\n")
            MaterialAlertDialogBuilder(this@BackupActivity)
                .setTitle(R.string.live_title)
                .setMessage(message)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.live_stop) { _, _ -> stopLive() }
                .show()
        }
    }

    private fun stopLive() {
        lifecycleScope.launch {
            val stopped = withContext(Dispatchers.IO) {
                runCatching {
                    val sql = KhataDatabase.get(this@BackupActivity).syncSql()
                    // The relays forget this phone first (its parcels there go), then the book's conversation ends.
                    runCatching { com.innovation313.roshankhata.data.LiveCloud.leaveAll(sql) }
                    LiveRound.setTarget(sql, null)
                    LiveSync.disable(sql)
                    com.innovation313.roshankhata.data.NumberMark.mark = null
                    // No conversation, no wake-up: the Firebase token goes with it (23 Oct 2026).
                    runCatching { com.innovation313.roshankhata.data.PushWake.off(this@BackupActivity) }
                    LiveSync.identity(sql) == null
                }.getOrDefault(false)
            }
            if (isFinishing || isDestroyed) return@launch
            // "Off" only when it is (22 Dec 2026, P5-22): a phone sold in the belief that it had stopped was still paired.
            if (stopped) showLive(LiveRunner.Status.Off) else {
                showLive(LiveRunner.status.value)
                tell(R.string.save_failed_not_saved, R.string.live_title)
            }
        }
    }

    private fun tell(message: Int, title: Int = R.string.wifi_take_button) {
        MaterialAlertDialogBuilder(this).setTitle(title).setMessage(message).setPositiveButton(R.string.ok, null).show()
    }

    private fun shareBackup(file: File) {
        val uri = FileProvider.getUriForFile(
            this,
            "$packageName.fileprovider",
            file
        )

        // text/plain, not application/json. WhatsApp refuses to send an unknown
        // type, and that refusal is why the owner's backup never arrived. It is
        // text; declaring it as text lets every app handle it.
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        startActivity(Intent.createChooser(share, getString(R.string.save_backup)))
    }

    private fun beginRestore(uri: Uri, tries: Int = 0) {
        Toast.makeText(this, R.string.reading_backup, Toast.LENGTH_SHORT).show()

        lifecycleScope.launch {
            // Parse and validate BEFORE anything is touched. Wiping first and
            // finding out afterwards that the file was rubbish would destroy
            // the owner's books to import nothing.
            // L55 (8 Nov 2026): a file too big for this phone's memory is said so, as the WiFi take does, not a crash.
            val passwords = withContext(Dispatchers.IO) { backupPasswords() }
            val parsed = try {
                withContext(Dispatchers.IO) { Backup.parse(this@BackupActivity, uri, passwords) }
            } catch (e: OutOfMemoryError) {
                Toast.makeText(this@BackupActivity, R.string.wifi_take_too_big, Toast.LENGTH_LONG).show()
                return@launch
            }
            val (result, data) = parsed
            lockedHint = withContext(Dispatchers.IO) { Backup.hintOf(this@BackupActivity, uri) }

            // A locked backup asks its password, then the same file is read again (17 Nov 2026).
            handleParseResult(result, data, tries = tries, again = { n -> beginRestore(uri, n) })
        }
    }

    /**
     * Shared by both restore routes — the file picker and the app's own saved
     * copies. Neither can skip the validation the other performs.
     */
    private fun handleParseResult(
        result: BackupCodec.ImportResult,
        data: BackupCodec.ParsedBackup?,
        drive: DriveSource? = null,
        /** What was being done, for the title over a file that was refused. */
        title: Int = R.string.restore_from_file,
        /** Passwords already typed for this backup (the asking stops at BackupPassword.MAX_TRIES). */
        tries: Int = 0,
        /** Reads the same backup again once its password was typed, with the tries so far; null where a backup is never locked. */
        again: ((Int) -> Unit)? = null
    ) {
        if (askIfLocked(result, tries, again)) return
        when (result) {
            is BackupCodec.ImportResult.Failed -> {
                MaterialAlertDialogBuilder(this)
                    .setTitle(title)
                    .setMessage(getString(R.string.restore_failed, result.reason(this)))
                    .setPositiveButton(R.string.ok, null)
                    .show()
            }

            is BackupCodec.ImportResult.Ok -> {
                if (data == null) return
                confirmRestore(result, data, drive)
            }
        }
    }

    /**
     * Restore is destructive and irreversible. The dialog says exactly what is
     * in the file, exactly what will be lost, and tells the owner to back up
     * the current state first if they have anything here that is not in the
     * file. No amount of convenience justifies hiding that.
     */
    private fun confirmRestore(
        counts: BackupCodec.ImportResult.Ok,
        data: BackupCodec.ParsedBackup,
        drive: DriveSource? = null
    ) {
        // What the restore would take away, worked out before the question is
        // asked (21 Oct 2026): a phone's newer work must never vanish under an
        // older copy without the owner being told, in figures.
        lifecycleScope.launch {
            val loss = withContext(Dispatchers.IO) { runCatching { com.innovation313.roshankhata.data.RestoreCheck.of(dao, data) }.getOrNull()
                // A count that could not be made is said, and ticked, never read as "nothing lost".
                ?: com.innovation313.roshankhata.data.RestoreCheck.UNKNOWN }
            val live = withContext(Dispatchers.IO) { Backup.liveOn(this@BackupActivity) }
            if (!isFinishing) askRestore(counts, data, drive, loss, live)
        }
    }

    private fun askRestore(
        counts: BackupCodec.ImportResult.Ok,
        data: BackupCodec.ParsedBackup,
        drive: DriveSource?,
        loss: com.innovation313.roshankhata.data.RestoreCheck.Loss?,
        live: Boolean = false
    ) {
        val body = Digits.string(resources, R.string.restore_warning_message,
            counts.parties,
            counts.entries,
            counts.cheques,
            counts.cash,
            counts.plans,
            counts.bills,
            counts.invoices
        )

        // The wrong-shop guard. A backup now says whose book it is; if that
        // name and the open shop's name both exist and differ, the owner is
        // told in the same breath as the counts — before anything happens,
        // not after. Told, never blocked: restoring another shop's book into
        // this one is how a book is deliberately moved, so the act stays
        // possible and only the accident is caught.
        val openShop = BusinessProfile.businessName(this)
        val mismatch = data.businessName != null && openShop != null &&
            !data.businessName.equals(openShop, ignoreCase = true)
        val lost = loss?.takeIf { !it.none }?.let { l ->
            getString(R.string.restore_loss_intro) + "\n" +
                com.innovation313.roshankhata.data.RestoreCheck.lines(l, com.innovation313.roshankhata.data.AndroidWords(this)) { Format.dateTime(it) }
                    .joinToString("\n") { "• $it" } +
                "\n\n" + getString(R.string.restore_loss_kept)
        }
        val message = listOfNotNull(
            lost,
            if (mismatch) getString(R.string.restore_business_mismatch, data.businessName, openShop) else null,
            // A replaced book is no longer the computer's: live sync stops with it (22 Oct 2026, the review).
            if (live) getString(R.string.restore_stops_live) else null,
            body,
            // Batch numbers of a bill long gone, cleared as the file was read (22 Dec 2026, B-01).
            if (counts.clearedLinks > 0) getString(R.string.restore_pointer_cleared) else null
        ).joinToString("\n\n")

        val b = MaterialAlertDialogBuilder(this)
            .setTitle(if (lost != null) R.string.restore_loss_title else R.string.restore_warning_title)
            .setMessage(message)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.restore_replace) { _, _ -> doRestore(data, drive) }
            // Or keep this book and add only what the copy has that it lacks (21 Oct 2026).
            .setNeutralButton(R.string.merge_button) { _, _ -> askMerge(data) }
        if (lost == null) { b.show(); return }
        // Work would be lost: the owner ticks that they understand before Replace works.
        val agree = android.widget.CheckBox(this).apply { setText(R.string.restore_loss_agree) }
        val pad = (20 * resources.displayMetrics.density).toInt()
        b.setView(android.widget.FrameLayout(this).apply { setPadding(pad, 0, pad, 0); addView(agree) })
        val dialog = b.show()
        val replace = dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE)
        replace.isEnabled = false
        agree.setOnCheckedChangeListener { _, on -> replace.isEnabled = on }
    }

    /**
     * A copy merged in instead of replacing the book (21 Oct 2026,
     * BookMerge): what it would add is said first, in figures; this book is
     * kept as a copy before anything is written; then only the rows it lacks
     * come in, in one transaction.
     */
    private fun askMerge(data: BackupCodec.ParsedBackup) {
        lifecycleScope.launch {
            val shop = BusinessProfile.businessName(this@BackupActivity)
            val plan = withContext(Dispatchers.IO) { runCatching { com.innovation313.roshankhata.data.BookMerge.plan(dao, data, shop) } }
            if (isFinishing) return@launch
            val words = com.innovation313.roshankhata.data.AndroidWords(this@BackupActivity)
            val p = plan.getOrElse { e ->
                val msg = if (e is com.innovation313.roshankhata.data.BookMerge.Refused)
                    getString(com.innovation313.roshankhata.data.WordIds.string(com.innovation313.roshankhata.data.BookMerge.refusalWord(e)))
                // In the owner's words, never the English reason or the backup's sentence (23 Oct 2026, the review).
                else getString(R.string.book_merge_failed).also { android.util.Log.w("RoshanKhata", "merge plan failed", e) }
                MaterialAlertDialogBuilder(this@BackupActivity).setTitle(R.string.merge_title).setMessage(msg).setPositiveButton(R.string.ok, null).show()
                return@launch
            }
            if (p.none) {
                MaterialAlertDialogBuilder(this@BackupActivity).setTitle(R.string.merge_title).setMessage(R.string.merge_nothing).setPositiveButton(R.string.ok, null).show()
                return@launch
            }
            MaterialAlertDialogBuilder(this@BackupActivity)
                .setTitle(R.string.merge_title)
                .setMessage(getString(R.string.merge_help) + "\n\n" + com.innovation313.roshankhata.data.BookMerge.lines(p, words).joinToString("\n") { "• $it" })
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.merge_button) { _, _ -> doMerge(data, shop) }
                .show()
        }
    }

    private fun doMerge(data: BackupCodec.ParsedBackup, shop: String?) {
        lifecycleScope.launch {
            // On the app's own scope (21 Oct 2026): turning the phone mid-merge cancelled the screen's
            // scope and rolled the merge back with nothing said. Only the message waits for the screen.
            val result = com.innovation313.roshankhata.data.AppScope.async {
                runCatching {
                    // This book as it stands, kept first (Daily copies), so the merge can be undone;
                    // nothing is merged unless it was.
                    if (!com.innovation313.roshankhata.data.Snapshots.keepNow(this@BackupActivity)) error(getString(R.string.restore_keep_failed))
                    // Today's copy is made again of the joined book: until then it lacked the merged rows (R3a-19).
                    dao.mergeBook(data, shop).also { com.innovation313.roshankhata.data.Snapshots.refreshToday(applicationContext) }
                }
            }.await()
            if (isFinishing) return@launch
            result.onSuccess { done ->
                Toast.makeText(this@BackupActivity, Digits.string(resources, R.string.merge_done, done.rows, done.renumbered), Toast.LENGTH_LONG).show()
            }.onFailure { e ->
                android.util.Log.w("RoshanKhata", "merge failed", e)
                // In the owner's words (23 Oct 2026, the review): the safety copy's own sentence, a refusal's, or "nothing was added".
                val keepFailed = getString(R.string.restore_keep_failed)
                val msg = when {
                    e is com.innovation313.roshankhata.data.BookMerge.Refused ->
                        getString(com.innovation313.roshankhata.data.WordIds.string(com.innovation313.roshankhata.data.BookMerge.refusalWord(e)))
                    e.message == keepFailed -> keepFailed
                    else -> getString(R.string.book_merge_failed)
                }
                Toast.makeText(this@BackupActivity, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    /** What a backup holds, as its question counted it: "1240 entries · 86 customers · 12 suppliers". */
    private fun restoreCounts(data: BackupCodec.ParsedBackup): String {
        val customers = data.parties.count { it.isCustomer }
        // entryCount: a big copy read a page at a time holds no entry list (17 Nov 2026, L001).
        return com.innovation313.roshankhata.ui.RestoreSteps.counts(resources, data.entryCount, customers, data.parties.size - customers)
    }

    /** "Backup of 2 Nov 2026, 9:14 PM": the copy's own time, else Drive's. */
    private fun restoreSub(data: BackupCodec.ParsedBackup, driveAt: Long?): String? =
        (data.exportedAt ?: driveAt?.takeIf { it > 0L })?.let { getString(R.string.restore_backup_of, Format.dateTime(it)) }

    private fun doRestore(data: BackupCodec.ParsedBackup, drive: DriveSource? = null) {
        // The restore's steps, each ticked when its work has really finished (3 Nov 2026, the owner's mockup
        // "Restore steps"; a "Restoring…" toast said nothing until the end): the backup was read and checked
        // before the question, then this book is kept in Daily copies, then replaced, then, from Drive, its
        // photos. A failure shows on its step, in the step's own words.
        val steps = com.innovation313.roshankhata.ui.RestoreSteps.show(
            this, getString(R.string.restoring), restoreSub(data, drive?.let { it.biz.modifiedAt }),
            listOfNotNull(
                com.innovation313.roshankhata.ui.RestoreSteps.Step(getString(R.string.restore_step_checked), restoreCounts(data), failed = getString(R.string.restore_step_checked_failed)),
                com.innovation313.roshankhata.ui.RestoreSteps.Step(getString(R.string.restore_step_kept), getString(R.string.restore_step_kept_why), failed = getString(R.string.restore_step_kept_failed)),
                com.innovation313.roshankhata.ui.RestoreSteps.Step(getString(R.string.restore_step_replaced), failed = getString(R.string.restore_step_replaced_failed)),
                if (drive != null) com.innovation313.roshankhata.ui.RestoreSteps.Step(getString(R.string.restore_step_photos), failed = getString(R.string.restore_step_photos_failed)) else null
            )
        )
        steps.done(0)
        steps.start(1)

        lifecycleScope.launch {
            // The restore itself on the app's own scope (21 Oct 2026): a screen turned mid-restore no
            // longer cancels it half way.
            val appContext = applicationContext
            val outcome = com.innovation313.roshankhata.data.AppScope.async {
                runCatching {
                    // This book as it stands, kept first (Daily copies), so the restore can be undone.
                    // No copy, no restore (21 Oct 2026).
                    val kept = com.innovation313.roshankhata.data.Snapshots.keepNow(appContext)
                    if (kept) {
                        steps.done(1)
                        steps.start(2)
                        Backup.restore(appContext, dao, data)
                        steps.done(2)
                        // From Drive (23 Oct 2026, the review): this phone now stands on that shop's backup, so
                        // its next upload continues it instead of being asked about "another phone's" file.
                        // Bookkeeping only: the book is already back, so a slip here is not a failed restore.
                        if (drive != null && DriveBackup.isOwnNumber(appContext, Businesses.active(appContext).id, drive.biz.id)) runCatching {
                            val shop = Businesses.active(appContext).id
                            DriveBackup.recordSent(appContext, shop)
                            DriveBackup.rememberSeen(appContext, drive.biz.modifiedAt, shop)
                        }
                    }
                    kept
                }
            }.await()
            // A restore that failed rolled back whole (22 Oct 2026, the review: it crashed the app and said nothing).
            if (outcome.isFailure) {
                steps.failRunning()
                steps.finish(getString(R.string.restore_not_done), getString(R.string.snapshot_restore_failed), getString(R.string.ok)) {}
                return@launch
            }
            if (!outcome.getOrDefault(false)) {
                steps.failed(1)
                steps.finish(getString(R.string.restore_not_done), getString(R.string.restore_keep_failed), getString(R.string.ok)) {}
                return@launch
            }

            // Images, only on the Drive route and only if an archive is there.
            // This runs AFTER the text restore on purpose: the bill-photo path
            // re-map reads and rewrites the very entries the text restore just
            // put back. A file restore (drive == null) never carries
            // images, by the owner's design.
            var imagesFailed = false
            // Silence used to be the answer when no archive came back, and
            // silence reads as "everything came back". It does not: photos
            // simply were not in this backup. Say which of the two happened.
            var noImages = false
            // They came down but not all could be put back (22 Dec 2026, H2-25): a better connection would mend nothing.
            var unpackFailed = false
            if (drive != null) {
                steps.start(3)
                imagesFailed = withContext(Dispatchers.IO) {
                    // That shop's own archive, by its Drive number (23 Oct 2026, the review).
                    val result = DriveBackup.readImagesToFile(appContext, drive.account, drive.biz.id)
                    val archive = result.getOrNull()
                    when {
                        result.isFailure -> true
                        archive == null -> { noImages = true; false }
                        // Read from its file, never held whole (22 Dec 2026, D-04). One locked by an older version opens with
                        // the passwords that opened the book (17 Nov 2026).
                        else -> {
                            unpackFailed = try { unpackPhotos(appContext, dao, archive, backupPasswords()) } finally { archive.delete() }
                            unpackFailed
                        }
                    }
                }
                when {
                    imagesFailed -> steps.failed(3)
                    noImages -> steps.skipped(3, getString(R.string.restore_step_no_photos))
                    else -> steps.done(3)
                }
            } else {
                noImages = true
            }

            // A backup preserves EXACTLY what was in the ledger when it was
            // taken — including anyone who was already in the Recycle Bin at
            // that moment. Restored, they go back to the Recycle Bin, not the
            // home list. That is correct, but to the owner it looks like the
            // customer "did not come back" — so if any deleted rows were part of
            // this backup, say so plainly, and point to where they are.
            val deletedParties = data.parties.count { it.isDeleted }

            // A file backup carries records only — that is its design, not a
            // fault, so the wording differs from a Drive backup that simply
            // had no archive beside it.
            val imagesNote = when {
                unpackFailed -> getString(R.string.restore_photos_missing, data.businessName ?: getString(R.string.app_name))
                imagesFailed -> getString(R.string.drive_images_restore_failed)
                !noImages -> null
                drive == null -> getString(R.string.restore_file_no_images)
                else -> getString(R.string.restore_no_images)
            }
            val body = listOfNotNull(
                if (deletedParties > 0) Digits.string(resources, R.string.restore_done_with_bin, deletedParties) else null,
                imagesNote
            ).joinToString("\n\n")
            // Every screen is started again on the restored book (goHome), once the owner has seen it is done.
            steps.finish(getString(R.string.restore_done), body, getString(R.string.restore_open_book), glad = !imagesFailed && !unpackFailed) { goHome() }
        }
    }

    /**
     * The pictures of [archive] put back; true when some or all of them did not come: a broken file, a picture past the
     * size limit ([BackupImages.StoppedEarly]), or a phone out of memory. The book is restored by then either way.
     */
    private suspend fun unpackPhotos(
        context: android.content.Context, book: com.innovation313.roshankhata.data.KhataDao, archive: File, passwords: List<String>
    ): Boolean = runCatching { archive.inputStream().use { BackupImages.restore(context, book, it, passwords) } }
        .onFailure { android.util.Log.w("RoshanKhata", "photos not restored", it) }.isFailure

    /**
     * The complete erase, guarded the same way a business delete is: the
     * dialog says exactly what goes and what stays (Drive backups stay —
     * they are the owner's own account and may be their only copy), and the
     * button stays disabled until the keyword is typed. See [EraseAll] for
     * what actually happens.
     */
    private fun confirmEraseAll() {
        val keyword = getString(R.string.erase_all_keyword)
        // The explanation scrolls; the instruction and the box stay above the keyboard (TypeToConfirm).
        com.innovation313.roshankhata.ui.TypeToConfirm.show(
            activity = this,
            title = getString(R.string.erase_all_title),
            body = getString(R.string.erase_all_body),
            instructionRes = R.string.erase_all_instruction,
            word = keyword,
            matches = { EraseAll.confirms(it, keyword) }
        ) { dialog ->
            dialog.dismiss()
            endSharingThenErase()
        }
    }

    /**
     * What the shops put in other hands is taken back first (22 Dec 2026, H7-08): erased without internet, the heirs' copy
     * stayed on the relays with no phone left to refuse them. Said, with the choice to try again or erase all the same;
     * nothing is erased before one of them.
     */
    private fun endSharingThenErase(before: Businesses.SharingEnd? = null) {
        lifecycleScope.launch {
            val end = withContext(Dispatchers.IO) { Businesses.endSharingEverywhere(applicationContext).after(before) }
            if (isFinishing || isDestroyed) return@launch
            if (end.left.isEmpty()) { eraseNow(); return@launch }
            MaterialAlertDialogBuilder(this@BackupActivity)
                .setTitle(R.string.erase_all_title)
                .setMessage(com.innovation313.roshankhata.ui.SharingWords.left(this@BackupActivity, end))
                .setNegativeButton(R.string.try_again) { _, _ -> endSharingThenErase(end) }
                .setPositiveButton(R.string.erase_all_button) { _, _ -> eraseNow() }
                .setNeutralButton(R.string.cancel, null)
                .show()
        }
    }

    private fun eraseNow() {
        lifecycleScope.launch {
            withContext(Dispatchers.IO) { EraseAll.wipe(this@BackupActivity) }
            Toast.makeText(this@BackupActivity, R.string.erase_all_done, Toast.LENGTH_LONG).show()
            goHome()
        }
    }

    private fun goHome() {
        // CLEAR_TASK, not CLEAR_TOP — every screen dies, and with it every
        // cached DAO and every Flow still collecting on a database file that
        // no longer exists.
        //
        // All three callers get here after the ledger underneath the app has
        // been REPLACED: a file restore, a Drive restore, an erase-all. The
        // Drive route is the one that proved this: restoreAll switches
        // business on every round, and a switch closes one database file and
        // opens another. That is exactly what BusinessSwitchActivity already
        // clears the task for, and its comment says why — but restore is a
        // business switch too, and this path only cleared the activities
        // ABOVE Home. Home survived, still collecting observePartiesWithBalance
        // on the closed file, so it went on showing the zero it had read
        // before the restore while the ledger screen showed the real figures.
        // The owner saw Rs 0 on one screen and Rs 500 on the next.
        //
        // Nothing was wrong with the data; the screen was reading a book that
        // had been shut. Clearing the task means no screen can outlive the
        // database it was opened against.
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(MainActivity.EXTRA_UNLOCKED, true)
        )
        finish()
    }

    /**
     * Two ways back in, because hunting for a file is the step where people
     * give up.
     *
     * The app keeps its own recent backups, so the ordinary case — "restore
     * what I saved last week" — needs no file manager, no permissions, and no
     * searching. Picking a file from storage is still there for a backup that
     * came from another phone.
     */
    private fun showRestoreOptions() {
        lifecycleScope.launch {
            // The folder is listed off the main thread (22 Dec 2026, P5-45).
            val saved = withContext(Dispatchers.IO) { Backup.internalBackups(applicationContext).map { SavedBackup(it, it.lastModified(), it.length()) } }
            if (isFinishing || isDestroyed) return@launch
            if (saved.isEmpty()) pickFromStorage() else chooseRestore(saved)
        }
    }

    /** One of the app's own saved backups, with what its row says already read. */
    private class SavedBackup(val file: File, val at: Long, val bytes: Long)

    private fun chooseRestore(saved: List<SavedBackup>) {
        val options = listOf(
            ChoiceSheet.Option(getString(R.string.restore_from_app), icon = R.drawable.ic_tile_backup,
                iconTint = 0, tile = R.color.tile_backup_bg),
            ChoiceSheet.file(getString(R.string.restore_from_storage))
        )
        ChoiceSheet.show(this, getString(R.string.restore_from_file), options) { which ->
            when (which) {
                0 -> showSavedBackups(saved)
                1 -> pickFromStorage()
            }
        }
    }

    private fun showSavedBackups(files: List<SavedBackup>) {
        val labels = files.map { f ->
            Digits.string(resources, R.string.backup_saved_at,
                Format.dateTime(f.at),
                (f.bytes / 1024).coerceAtLeast(1)
            )
        }

        ChoiceSheet.show(this, getString(R.string.restore_from_app), labels.map { ChoiceSheet.file(it) }) { which ->
            restoreFromFile(files[which].file)
        }
    }

    private fun pickFromStorage() {
        // Accept anything. A backup is plain text, but file managers report it
        // as octet-stream, text/plain, or nothing at all depending on the
        // phone. Refusing the owner's own backup on a MIME technicality would
        // be maddening, and the parser validates the contents regardless.
        pickBackupFile.launch(arrayOf("*/*"))
    }

    /** One of the app's own copies read; null, and said, when it does not fit in this phone's memory (R3a-09): the app closed. */
    private suspend fun readOrTooBig(file: File, passwords: List<String>): Pair<BackupCodec.ImportResult, BackupCodec.ParsedBackup?>? = try {
        withContext(Dispatchers.IO) { Backup.parseFile(file, passwords) }
    } catch (e: OutOfMemoryError) {
        Toast.makeText(this, R.string.wifi_take_too_big, Toast.LENGTH_LONG).show()
        null
    }

    private fun restoreFromFile(file: File, tries: Int = 0) {
        Toast.makeText(this, R.string.reading_backup, Toast.LENGTH_SHORT).show()

        lifecycleScope.launch {
            val (result, data) = readOrTooBig(file, withContext(Dispatchers.IO) { backupPasswords() }) ?: return@launch
            lockedHint = withContext(Dispatchers.IO) { com.innovation313.roshankhata.data.BackupSeal.hintOf(file) }
            handleParseResult(result, data, tries = tries, again = { n -> restoreFromFile(file, n) })
        }
    }

    // ---------- Google Drive backup ----------

    /**
     * Ask for Drive authorization. AuthorizationClient either already has the
     * grant (older sessions where the owner consented before) or hands back a
     * PendingIntent for the consent screen. The first case finishes here; the
     * second is launched and lands in [driveAuthorize] below.
     */
    private fun connectDrive() {
        // Two steps, in order: first a Sign in with Google to learn which
        // account this is (so the screen can show the email), then the Drive
        // authorization for that account. The sign-in gives the label; the
        // authorize() gives the actual permission. The owner sees the account
        // picker once, then the Drive consent.
        lifecycleScope.launch {
            // The real reason a sign-in fails, in the toast as well as Logcat
            // (7 Oct): "did not complete" alone told the owner nothing when it
            // was Google refusing the package name, and the owner has no
            // Logcat. A sheet the owner simply closed stays a plain toast.
            var reason: String? = null
            var ownerClosed = false
            val email = try {
                DriveAuth.signIn(this@BackupActivity)
            } catch (e: androidx.credentials.exceptions.GetCredentialCancellationException) {
                // A sheet Google closed by itself (a build it does not know)
                // also arrives as a "cancellation"; only the owner's own
                // dismissal is silent (9 Oct).
                android.util.Log.e("DriveSignIn", "signIn cancelled (Backup)", e)
                ownerClosed = com.innovation313.roshankhata.ui.SignInProblem.isOwnerDismissal(e.errorMessage?.toString())
                reason = "${e.type.substringAfterLast('.')}: ${e.errorMessage}"
                null
            } catch (e: Exception) {
                android.util.Log.e("DriveSignIn", "signIn failed (Backup)", e)
                reason = (e as? androidx.credentials.exceptions.GetCredentialException)
                    ?.let { "${it.type.substringAfterLast('.')}: ${it.errorMessage}" }
                    ?: "${e.javaClass.simpleName}: ${e.message}"
                null
            }

            if (email == null) {
                // Dismissed the account sheet, or nothing came back. Nothing is
                // connected; say so plainly rather than proceeding half-way.
                if (ownerClosed || reason == null) {
                    Toast.makeText(this@BackupActivity, R.string.drive_signin_failed, Toast.LENGTH_LONG).show()
                } else {
                    com.innovation313.roshankhata.ui.SignInProblem.show(this@BackupActivity, reason)
                }
                return@launch
            }

            // Remember the email now, so even if the Drive step is declined the
            // screen can still show which account was chosen.
            DriveAuth.rememberAccount(this@BackupActivity, email)
            authorizeDrive()
        }
    }

    /** Second step: ask for the Drive permission on the signed-in account. */
    private fun authorizeDrive() {
        DriveAuth.authorize(this)
            .addOnSuccessListener { result ->
                if (result.hasResolution()) {
                    val pendingIntent = result.pendingIntent
                    if (pendingIntent != null) {
                        driveAuthorize.launch(
                            IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                        )
                    } else {
                        Toast.makeText(this, R.string.drive_signin_failed, Toast.LENGTH_LONG).show()
                    }
                } else {
                    // Access was already granted -- the account is remembered,
                    // so just refresh.
                    refreshDriveUi()
                    announceSignedIn()
                }
            }
            .addOnFailureListener { e ->
                android.util.Log.e("DriveSignIn", "authorize failed (Backup)", e)
                com.innovation313.roshankhata.ui.SignInProblem.show(this, "${e.javaClass.simpleName}: ${e.message}")
            }
    }

    private val driveAuthorize = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        // The Drive consent screen returns here. The account email is already
        // remembered from the sign-in step; here we only confirm the Drive
        // grant went through by reading the result (a declined grant still
        // closes the screen).
        try {
            if (activityResult.resultCode != RESULT_OK) throw IllegalStateException("Drive consent not given")
            DriveAuth.resultFromIntent(this, activityResult.data)
            refreshDriveUi()
            announceSignedIn()
        } catch (e: Exception) {
            Toast.makeText(this, R.string.drive_permission_needed, Toast.LENGTH_LONG).show()
            refreshDriveUi()
        }
    }

    /**
     * Offer automatic backup once, at the only moment it makes sense to ask.
     *
     * The switch defaults to off, deliberately — sending a shopkeeper's books
     * to the cloud is his decision, not the app's. But off-by-default plus
     * never-mentioned is not a decision either: the owner connected his
     * account, which is the moment he is thinking about backup and the only
     * moment the question is not an interruption. He found this himself,
     * having to reach for the switch and wondering why nothing had asked.
     *
     * ASKED ONCE, and "Not now" is recorded as a real no so it is never asked
     * again. A question that keeps coming back is how a switch gets turned
     * off in irritation and left off.
     *
     * Nothing is turned on unless he taps it. Dismissing the dialog without
     * choosing leaves the question unanswered and it may be offered again —
     * an accidental tap outside must not count as either answer.
     */
    /** One offer per visit to this screen, however often the UI refreshes. */
    private var autoBackupOfferShown = false

    private fun offerAutoBackup() {
        if (isFinishing || isDestroyed) return
        if (DriveBackup.autoBackupAnswered(this)) return
        // The owner's decision, asked of nobody before the screen's PIN (22 Dec 2026, H4-01).
        com.innovation313.roshankhata.ui.AccessUi.whenAllowed(this) { offerAutoBackupNow() }
    }

    private fun offerAutoBackupNow() {
        if (isFinishing || isDestroyed || DriveBackup.autoBackupAnswered(this)) return
        // After the screen's introduction, never over it or before it.
        if (!introDone) { if (!autoBackupWaiting) { autoBackupWaiting = true; afterIntro { autoBackupWaiting = false; offerAutoBackup() } }; return }
        // refreshDriveUi runs several times in one visit — after a backup,
        // after a restore, after a switch is flipped. Answering is what stops
        // the question for good; this stops it stacking before he answers,
        // and lets a dialog dismissed by a tap outside come back next visit
        // rather than this instant.
        if (autoBackupOfferShown) return
        autoBackupOfferShown = true

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.auto_backup_offer_title)
            .setMessage(R.string.auto_backup_offer_body)
            .setPositiveButton(R.string.auto_backup_offer_yes) { _, _ ->
                DriveBackup.setAutoBackup(this, true)
                refreshDriveUi()
            }
            .setNegativeButton(R.string.auto_backup_offer_no) { _, _ ->
                // Written down, not just dismissed: this is the answer, and
                // recording it is what stops the question returning.
                DriveBackup.setAutoBackup(this, false)
                refreshDriveUi()
            }
            .show()
    }

    /**
     * Say plainly that the sign-in worked (13 Oct). Google's sheets close on
     * their own and the screen only changed a line of grey text, so the owner
     * was left looking at the screen wondering whether anything had happened.
     */
    private fun announceSignedIn() {
        val name = DriveAuth.accountName(this) ?: return
        if (isFinishing || isDestroyed) return
        com.google.android.material.snackbar.Snackbar.make(
            findViewById(android.R.id.content),
            getString(R.string.drive_signed_in_ok, name),
            com.google.android.material.snackbar.Snackbar.LENGTH_LONG
        ).apply {
            setTextMaxLines(4)
            setBackgroundTint(androidx.core.content.ContextCompat.getColor(this@BackupActivity, R.color.brand_green))
            setTextColor(androidx.core.content.ContextCompat.getColor(this@BackupActivity, R.color.white))
        }.show()
    }

    /** Show the right Drive controls for whether someone is signed in. */
    private fun refreshDriveUi() {
        val name = DriveAuth.accountName(this)
        val connected = name != null && DriveAuth.isConnected(this)

        val status = findViewById<android.widget.TextView>(R.id.tvDriveStatus)
        val connect = findViewById<MaterialButton>(R.id.btnDriveConnect)
        val backupNow = findViewById<MaterialButton>(R.id.btnDriveBackupNow)
        val restore = findViewById<MaterialButton>(R.id.btnDriveRestore)
        val signOut = findViewById<MaterialButton>(R.id.btnDriveSignOut)
        val imagesSwitch = findViewById<com.google.android.material.switchmaterial.SwitchMaterial>(
            R.id.switchBackupImages
        )
        val autoSwitch = findViewById<com.google.android.material.switchmaterial.SwitchMaterial>(
            R.id.switchAutoBackup
        )
        val autoHint = findViewById<android.widget.TextView>(R.id.tvAutoBackupHint)

        if (!connected) {
            status.setText(R.string.drive_not_connected)
            connect.visibility = android.view.View.VISIBLE
            backupNow.visibility = android.view.View.GONE
            restore.visibility = android.view.View.GONE
            signOut.visibility = android.view.View.GONE
            imagesSwitch.visibility = android.view.View.GONE
            autoSwitch.visibility = android.view.View.GONE
            autoHint.visibility = android.view.View.GONE
            return
        }

        connect.visibility = android.view.View.GONE
        backupNow.visibility = android.view.View.VISIBLE
        restore.visibility = android.view.View.VISIBLE
        signOut.visibility = android.view.View.VISIBLE
        imagesSwitch.visibility = android.view.View.VISIBLE
        autoSwitch.visibility = android.view.View.VISIBLE
        autoHint.visibility = android.view.View.VISIBLE

        // The switches follow the saved choice every time the screen is
        // redrawn (13 Oct). They were set once, when the screen opened, so a
        // "Turn on" in the automatic-backup offer saved the choice and the
        // worker ran — but the switch beside it still showed off, and the
        // owner turned it on again by hand believing it had not worked.
        // Setting the same value back through the listener writes nothing new.
        if (autoSwitch.isChecked != DriveBackup.autoBackup(this)) autoSwitch.isChecked = DriveBackup.autoBackup(this)
        if (imagesSwitch.isChecked != DriveBackup.includeImages(this)) imagesSwitch.isChecked = DriveBackup.includeImages(this)

        // Asked here, where the account is KNOWN to be connected — not on the
        // connect flow, which was the first attempt and reached almost nobody.
        // The Connect button is gone once an account is remembered, so
        // connectDrive() never runs again for anyone who signed in before
        // today. That is every existing owner, including the one who asked
        // for this and then reported no question appeared. He was right.
        offerAutoBackup()

        // The connection itself the instant it happens, with the backup this phone last saw there. "No cloud backup yet" is said
        // only once Drive has answered so (24 Dec 2026, R3a-05): it stood here while Drive was asked, and for good without internet.
        val known = DriveBackup.lastKnown(this)
        status.text = if (known > 0L) getString(R.string.drive_connected, name!!, Format.dateTime(known)) else getString(R.string.drive_connected_plain, name!!)

        lifecycleScope.launch {
            val asked = DriveBackup.lastBackupTime(this@BackupActivity, name!!)
            val last = asked.getOrNull()
            status.text = when {
                last != null -> getString(R.string.drive_connected, name, Format.dateTime(last))
                asked.isSuccess -> getString(R.string.drive_connected_never, name)
                known > 0L -> getString(R.string.drive_connected, name, Format.dateTime(known)) + "\n" + getString(R.string.drive_not_reached)
                else -> getString(R.string.drive_connected_plain, name) + "\n" + getString(R.string.drive_not_reached)
            }
        }
    }

    /**
     * @param replaceOtherPhone the owner has just been shown that another
     *   phone backed up this shop last, and chose to replace that backup.
     */
    private fun driveBackup(replaceOtherPhone: Boolean = false) {
        // One at a time (22 Dec 2026, P5-23): two quick taps sent two uploads side by side.
        if (drivingBackup) return
        val name = DriveAuth.accountName(this) ?: return
        drivingBackup = true
        val button = findViewById<MaterialButton>(R.id.btnDriveBackupNow)
        button.isEnabled = false
        Toast.makeText(this, R.string.drive_backing_up, Toast.LENGTH_SHORT).show()

        lifecycleScope.launch {
            try {
                driveBackupNow(name, replaceOtherPhone)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // The copy could not be made (a full phone): it closed the app.
                sayDriveFailed(e)
            } finally {
                drivingBackup = false
                button.isEnabled = true
            }
        }
    }

    /** Back up to Drive now is running: a second tap waits for this one. */
    private var drivingBackup = false

    private suspend fun driveBackupNow(name: String, replaceOtherPhone: Boolean) {
        // The shop, once (23 Oct 2026, the review): everything below is about this one.
        val app = applicationContext
        val shop = Businesses.active(app).id
        // The upload and its record on the app's own scope (24 Dec 2026, R3a-08): one that went through while the owner left the
        // screen was never written down, and the next automatic one sent the whole book again.
        val result = com.innovation313.roshankhata.data.AppScope.async(Dispatchers.IO) {
            val file = Backup.exportToCache(app, dao)
            DriveBackup.backup(app, name, file, force = replaceOtherPhone, businessId = shop).also {
                // The book is safe on Drive from here: recorded before the photos, which may take long and may fail (22 Dec 2026,
                // D-01). The owner's own backup also resets what the automatic one compares against (8 Nov 2026, C3), and earns
                // the weekly nudge's silence.
                if (it.isSuccess) {
                    DriveBackup.recordSent(app, shop)
                    DriveBackup.rememberCount(app, shop, dao.totalEntryCount())
                }
            }
        }.await()

        if (result.isFailure) {
            val cause = result.exceptionOrNull()
            if (cause is DriveBackup.OtherPhoneBackup) {
                // Nothing was uploaded. Two phones writing one backup
                // file is how a day's entries vanish from Drive, so this
                // is the owner's decision, made knowing when and where
                // the backup on Drive came from.
                if (!isFinishing && !isDestroyed) confirmReplaceOtherPhone(cause)
            } else sayDriveFailed(cause)
            return
        }

        // Images ride separately, and only when the owner asked for them.
        // The text backup is already safe on Drive at this point; an image
        // upload that fails does not undo it, so it is reported on its own
        // rather than turning the whole backup red.
        val photosFailed = DriveBackup.includeImages(this, shop) && DriveBackup.sendPhotos(this, name, dao, shop, force = true).isFailure
        if (isFinishing || isDestroyed) return
        Toast.makeText(this, if (photosFailed) R.string.drive_images_backup_failed else R.string.drive_backup_done, Toast.LENGTH_LONG).show()
        refreshDriveUi()
    }

    /** Why nothing went to Drive, in words the owner can act on (22 Dec 2026, H5-08); it stays until he has read it. */
    private fun sayDriveFailed(cause: Throwable?) {
        if (isFinishing || isDestroyed) return
        if (cause is DriveBackup.Unreadable) { sayUnreadable(); return }
        // A backup password set but unreadable sent nothing (17 Nov 2026): said as such, not as a Drive fault.
        val words = if (cause is com.innovation313.roshankhata.data.BackupPassword.Unavailable) getString(R.string.backup_pw_unavailable)
            else com.innovation313.roshankhata.data.DriveFailureWords.text(this, DriveBackup.failureOf(cause))
        MaterialAlertDialogBuilder(this).setTitle(R.string.drive_section).setMessage(words).setPositiveButton(R.string.ok, null).show()
    }

    private fun confirmReplaceOtherPhone(conflict: DriveBackup.OtherPhoneBackup) {
        val time = if (conflict.at > 0L) Format.dateTime(conflict.at) else getString(R.string.viewer_unknown_time)
        val device = conflict.device
        val body = if (device.isNullOrBlank()) getString(R.string.drive_other_phone_body, time)
        else getString(R.string.drive_other_phone_body_named, device, time)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.drive_other_phone_title)
            .setMessage(body)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.drive_other_phone_replace) { _, _ ->
                driveBackup(replaceOtherPhone = true)
            }
            .show()
    }

    /**
     * Restore always starts by asking Drive what is there.
     *
     * It used to go straight to "restore this account's backup", which quietly
     * meant the OPEN shop's backup — correct with one shop, and the reason a
     * two-shop owner restored one book and had no way of knowing the other was
     * still waiting. Naming the shops first makes the choice visible, and makes
     * bringing all of them back a single tap.
     */
    private fun confirmDriveRestore() {
        driveDiscover()
    }

    /**
     * Ask Drive what shops it is holding, and offer to bring them all back.
     *
     * This is the answer to a wiped or lost phone. The list of businesses
     * lives in this phone's preferences, so a fresh install knows about one
     * shop and would restore one shop, leaving a second shop's backup sitting
     * on Drive with nothing pointing at it. Drive is asked directly instead.
     */
    private fun driveDiscover() {
        val account = DriveAuth.accountName(this) ?: return
        Toast.makeText(this, R.string.drive_looking, Toast.LENGTH_SHORT).show()

        lifecycleScope.launch {
            val found = DriveBackup.discoverBusinesses(this@BackupActivity, account).getOrNull()
            if (isFinishing || isDestroyed) return@launch
            // Not reached is not "nothing there" (22 Dec 2026, P5-02): told so, an owner started an empty book over a good backup.
            if (found == null) {
                MaterialAlertDialogBuilder(this@BackupActivity)
                    .setTitle(R.string.drive_section)
                    .setMessage(R.string.drive_not_reached)
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.try_again) { _, _ -> driveDiscover() }
                    .show()
                return@launch
            }
            if (found.isEmpty()) {
                Toast.makeText(this@BackupActivity, R.string.drive_no_backup, Toast.LENGTH_LONG).show()
                return@launch
            }

            // Shop name on the card, its backup date beneath (10 Oct). A tap
            // restores that one shop; the button restores all of them.
            val choices = found.map { biz ->
                val shop = biz.name ?: Digits.string(resources, R.string.business_numbered, biz.id)
                ChoiceSheet.Option(shop, Format.dateOnly(biz.modifiedAt), icon = R.drawable.ic_storefront,
                    iconTint = R.color.brand_green_text, tile = R.color.tile_khata_bg)
            }
            ChoiceSheet.show(
                this@BackupActivity,
                Digits.quantity(resources, R.plurals.drive_found_businesses, found.size, found.size),
                choices,
                secondary = ChoiceSheet.Action(getString(R.string.drive_restore_all)) {
                    planDrive(account, found, found.maxOf { it.id })
                }
            ) { which -> planDrive(account, listOf(found[which]), found.maxOf { it.id }) }
        }
    }

    /** Where a restore came from: one shop's backup on Drive, whose own photos then come with it. */
    private class DriveSource(val account: String, val biz: DriveBackup.DriveBusiness)

    /**
     * One Drive shop, read and weighed before anything is asked (23 Oct 2026, the review: a Drive
     * restore replaced books with no figures, no wrong-shop guard and no live-sync warning).
     */
    private class DrivePlan(
        val biz: DriveBackup.DriveBusiness,
        /** The Drive shop's name, or its number. */
        val label: String,
        /** The downloaded copy; null when it could not be read. Deleted once restored or let go. */
        val file: File?,
        /** The phone's shop it would replace, or null when it comes in as a shop of its own. */
        val hereId: Long? = null,
        val hereName: String? = null,
        /** A different shop holds its number here: it comes in as a new shop beside it. */
        val asNew: Boolean = false,
        /** What the replace would take away from the phone's book; null when that book is empty or absent. */
        val loss: com.innovation313.roshankhata.data.RestoreCheck.Loss? = null,
        /** The phone's book syncs live: a replace stops that. */
        val live: Boolean = false,
        /** A locked backup the passwords tried did not open: the owner is asked for its password (17 Nov 2026). */
        val locked: Boolean = false,
        /** Of [locked]: a typed password was tried and was wrong. */
        val wrong: Boolean = false
    ) {
        val lost: Boolean get() = loss != null && !loss.none
    }

    /** Downloads and weighs one Drive shop, off the main thread. Nothing on the phone is changed. */
    private suspend fun planFor(account: String, biz: DriveBackup.DriveBusiness, label: String, passwords: List<String>): DrivePlan {
        val ctx = applicationContext
        val file = DriveBackup.restoreByIdToFile(ctx, account, biz.backupFileId).getOrNull()
            ?: return DrivePlan(biz, label, null)
        val (result, data) = try { Backup.parseFile(file, passwords) } catch (e: OutOfMemoryError) { file.delete(); return DrivePlan(biz, label, null) }
        if (result !is BackupCodec.ImportResult.Ok || data == null) {
            file.delete()
            val why = (result as? BackupCodec.ImportResult.Failed)?.why
            val locked = why == BackupCodec.ImportResult.Why.LOCKED || why == BackupCodec.ImportResult.Why.WRONG_PASSWORD
            return DrivePlan(biz, label, null, locked = locked, wrong = why == BackupCodec.ImportResult.Why.WRONG_PASSWORD)
        }
        val here = DriveBackup.shopNumbered(ctx, biz.id)
            ?: return DrivePlan(biz, label, file)
        val hereName = Businesses.displayName(ctx, here)
        val differs = !biz.name.isNullOrBlank() && !hereName.isNullOrBlank() &&
            !hereName.trim().equals(biz.name.trim(), ignoreCase = true)
        var loss: com.innovation313.roshankhata.data.RestoreCheck.Loss? = null
        var live = false
        if (here.id == Businesses.active(ctx).id) {
            loss = runCatching { com.innovation313.roshankhata.data.RestoreCheck.of(dao, data) }.getOrNull()
                ?: com.innovation313.roshankhata.data.RestoreCheck.UNKNOWN
            live = Backup.liveOn(ctx)
        } else {
            // A closed shop is read through its own short-lived handle; null = never written, nothing to lose.
            val other = try { KhataDatabase.openOther(ctx, here) } catch (_: Exception) {
                loss = com.innovation313.roshankhata.data.RestoreCheck.UNKNOWN; null
            }
            if (other != null) try {
                loss = runCatching { com.innovation313.roshankhata.data.RestoreCheck.of(other.khataDao(), data) }.getOrNull()
                    ?: com.innovation313.roshankhata.data.RestoreCheck.UNKNOWN
                live = runCatching { LiveSync.identity(other.syncSql()) != null }.getOrDefault(false)
            } finally {
                other.close()
            }
        }
        // A shop of this number here under ANOTHER name is a different shop: the Drive copy comes in
        // beside it. Business 1 too, unless replacing it would take nothing away (a new phone's
        // empty first shop, named a little differently, is where its own backup belongs).
        val nothingHere = loss == null || loss.none
        if (differs && (here.id != 1L || !nothingHere)) return DrivePlan(biz, label, file, hereName = hereName, asNew = true)
        return DrivePlan(biz, label, file, hereId = here.id, hereName = hereName, loss = loss, live = live)
    }

    /**
     * Read and weigh the chosen Drive shops, then ask. The open shop alone, replaced in place, takes
     * the single restore's own question (figures, the wrong-shop line, live sync, Merge) and its photos. [highest]: the
     * highest number any shop bears on this Drive, chosen or not.
     */
    private fun planDrive(account: String, businesses: List<DriveBackup.DriveBusiness>, highest: Long, tries: Int = 0) {
        Toast.makeText(this, R.string.reading_backup, Toast.LENGTH_SHORT).show()
        val labels = businesses.map { biz -> biz.name ?: Digits.string(resources, R.string.business_numbered, biz.id) }
        lifecycleScope.launch {
            val passwords = withContext(Dispatchers.IO) { backupPasswords() }
            val plans = withContext(Dispatchers.IO) { businesses.mapIndexed { i, biz -> planFor(account, biz, labels[i], passwords) } }
            if (isFinishing || isDestroyed) { plans.forEach { it.file?.delete() }; return@launch }
            // A locked copy among them (17 Nov 2026): its password is asked, then the shops are read again — none is
            // weighed or replaced from a copy that could not be opened.
            plans.firstOrNull { it.locked }?.let { _ ->
                plans.forEach { it.file?.delete() }
                lockedHint = null
                // After the last try the copies are left, and said to be locked: no going round until Cancel.
                if (!askOrGiveUp(tries) { planDrive(account, businesses, highest, tries + 1) }) {
                    MaterialAlertDialogBuilder(this@BackupActivity)
                        .setTitle(R.string.backup_pw_ask_title)
                        .setMessage(getString(R.string.drive_restore_missed, plans.filter { it.locked }.joinToString("\n") { "• " + it.label }) +
                            "\n\n" + getString(R.string.backup_pw_give_up))
                        .setPositiveButton(R.string.ok, null)
                        .show()
                }
                return@launch
            }
            val one = plans.singleOrNull()
            val oneFile = one?.file
            if (one != null && oneFile != null && !one.asNew && one.hereId == Businesses.active(this@BackupActivity).id) {
                // A big copy read a page at a time is read again from this file when it is restored (17 Nov 2026, L001):
                // it stays, and the next Drive download's sweep takes it (an hour old), as one cut short is taken.
                val (result, data) = readOrTooBig(oneFile, passwords) ?: run { oneFile.delete(); return@launch }
                if (data?.paged == null) oneFile.delete()
                handleParseResult(result, data, DriveSource(account, one.biz), title = R.string.drive_section)
                return@launch
            }
            askDrivePlans(account, plans, highest)
        }
    }

    private fun askDrivePlans(account: String, plans: List<DrivePlan>, highest: Long) {
        val ready = plans.filter { it.file != null }
        if (ready.isEmpty()) {
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.restore_warning_title)
                .setMessage(getString(R.string.drive_restore_missed, plans.joinToString("\n") { "• " + it.label }))
                .setPositiveButton(R.string.ok, null)
                .show()
            return
        }
        val words = com.innovation313.roshankhata.data.AndroidWords(this)
        val parts = plans.map { p ->
            val hereLabel = p.hereName ?: p.hereId?.let { Digits.string(resources, R.string.business_numbered, it) }.orEmpty()
            when {
                p.file == null -> getString(R.string.drive_plan_unreadable, p.label)
                p.asNew -> getString(R.string.drive_plan_new, p.label, hereLabel)
                p.hereId == null -> getString(R.string.drive_plan_fresh, p.label)
                else -> listOfNotNull(
                    getString(R.string.drive_plan_replace, p.label, hereLabel),
                    p.loss?.takeIf { p.lost }?.let { l ->
                        getString(R.string.restore_loss_intro) + "\n" +
                            com.innovation313.roshankhata.data.RestoreCheck.lines(l, words) { Format.dateTime(it) }
                                .joinToString("\n") { "• $it" }
                    },
                    if (p.live) getString(R.string.drive_plan_live, hereLabel) else null
                ).joinToString("\n")
            }
        }
        val anyLoss = ready.any { it.lost }
        val message = (parts + listOfNotNull(if (anyLoss) getString(R.string.restore_loss_kept) else null)).joinToString("\n\n")
        var started = false
        val b = MaterialAlertDialogBuilder(this)
            .setTitle(if (anyLoss) R.string.restore_loss_title else R.string.restore_warning_title)
            .setMessage(message)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.restore_replace) { _, _ -> started = true; restoreAll(account, plans, highest) }
            .setOnDismissListener { if (!started) plans.forEach { it.file?.delete() } }
        if (!anyLoss) { b.show(); return }
        // Work would be lost: the owner ticks that he understands before Replace works, as a single restore.
        val agree = android.widget.CheckBox(this).apply { setText(R.string.restore_loss_agree) }
        val pad = (20 * resources.displayMetrics.density).toInt()
        b.setView(android.widget.FrameLayout(this).apply { setPadding(pad, 0, pad, 0); addView(agree) })
        val dialog = b.show()
        val replace = dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE)
        replace.isEnabled = false
        agree.setOnCheckedChangeListener { _, on -> replace.isEnabled = on }
    }

    /**
     * Restore each weighed Drive shop into its own book, one after another.
     *
     * Each shop's registry entry is recreated at the id its Drive file already carries, so it lands
     * back on its own database file, unless a different shop holds that number here (then it comes
     * in as a new shop). The DAO is fetched fresh after every switch, never the screen's cached one:
     * a handle taken before the switch would write this shop's ledger into the last shop's file.
     *
     * On the app's own scope (23 Oct 2026, the review): a screen turned mid-restore used to stop it
     * half way, leave the phone on another shop and a syncing book paused. Only the summary waits for
     * the screen; with the screen gone the app is simply restarted on the shop it ends on.
     *
     * A shop that comes in as new gets a number above every one on this Drive ([highest]), and no book written in this run is
     * written again (24 Dec 2026, R3a-01): the second shop got the number of the third, which was then restored over it, and
     * both were ticked. One that fails leaves no empty shop behind (R3a-02, [Businesses.takeBack]).
     */
    private fun restoreAll(account: String, plans: List<DrivePlan>, highest: Long) {
        // One step per shop, ticked once that shop's book is kept, replaced and its photos are back
        // (3 Nov 2026, the owner's mockup "Restore steps"); a shop that could not be restored gets its cross.
        val steps = com.innovation313.roshankhata.ui.RestoreSteps.show(
            this, getString(R.string.drive_restoring), null,
            plans.map { com.innovation313.roshankhata.ui.RestoreSteps.Step(it.label) }
        )
        val app = applicationContext
        val startId = Businesses.active(app).id
        // The passwords that opened the copies when they were weighed (17 Nov 2026): the restore reads them again.
        val typedNow = typedPasswords.toList()
        com.innovation313.roshankhata.data.AppScope.launch {
            val passwords = Backup.passwordsToTry(app, typedNow)
            val done = mutableListOf<String>()
            val failed = mutableListOf<String>()
            val noPhotos = mutableListOf<String>()
            val written = HashSet<Long>()
            for ((i, p) in plans.withIndex()) {
                val file = p.file
                if (file == null) { failed += p.label; steps.failed(i); continue }
                steps.start(i)
                val open = Businesses.active(app).id
                var made: Long? = null
                var replaced = false
                try {
                    val (result, data) = Backup.parseFile(file, passwords)
                    if (result !is BackupCodec.ImportResult.Ok || data == null) { failed += p.label; steps.failed(i); continue }
                    val here = Businesses.list(app).map { it.id }.toSet()
                    val target = when {
                        p.asNew -> Businesses.create(app, p.biz.name.orEmpty(), above = highest)
                        else -> Businesses.ensure(app, p.hereId ?: p.biz.id, p.biz.name)
                    }
                    if (target.id !in here) made = target.id
                    if (!written.add(target.id)) { failed += p.label; steps.failed(i); continue }
                    Businesses.switchOffMain(app, target.id)

                    val liveDao = KhataDatabase.get(app).khataDao()
                    // Each shop's own book kept first, as a single restore does; not replaced unless kept.
                    // A restore that fails rolls back whole and is counted as failed, never a crash (22 Oct 2026).
                    val kept = runCatching {
                        com.innovation313.roshankhata.data.Snapshots.keepNow(app)
                            .also { if (it) Backup.restore(app, liveDao, data) }
                    }.getOrDefault(false)
                    if (!kept) { failed += p.label; steps.failed(i); continue }
                    replaced = true

                    // Images from the Drive shop's own archive, by its Drive number (23 Oct 2026, the
                    // review: a shop given a new number here took another shop's photos). A shop without
                    // one is restored without photos, not failed.
                    // One whose photos did not come is named at the end (22 Dec 2026, P5-24): it was ticked as whole.
                    val photos = DriveBackup.readImagesToFile(app, account, p.biz.id)
                    val archive = photos.getOrNull()
                    val missing = photos.isFailure ||
                        (archive != null && try { unpackPhotos(app, liveDao, archive, passwords) } finally { archive.delete() })
                    if (missing) noPhotos += p.label

                    // This phone now stands on that backup: its next upload continues it. Only when it
                    // is the same Drive file, which a shop given a new number here is not.
                    if (DriveBackup.isOwnNumber(app, target.id, p.biz.id)) {
                        DriveBackup.recordSent(app, target.id)
                        DriveBackup.rememberSeen(app, p.biz.modifiedAt, target.id)
                    }
                    done += p.label
                    steps.done(i)
                } catch (e: Throwable) {
                    // Out of memory over a big copy too (R3a-09). After the replace the book is back: only what came after it failed.
                    if (replaced) { done += p.label; noPhotos += p.label; steps.done(i) } else { failed += p.label; steps.failed(i) }
                } finally {
                    file.delete()
                    if (!replaced) made?.let { shop -> runCatching { Businesses.takeBack(app, shop, open) }.onFailure { com.innovation313.roshankhata.data.CrashLog.record(app, it) } }
                }
            }
            // Several shops, or none that came back: back to the one that was open. One shop: stay on it, it is what was asked for.
            if ((plans.size > 1 || done.isEmpty()) && Businesses.list(app).any { it.id == startId } && Businesses.active(app).id != startId) {
                Businesses.switchOffMain(app, startId)
            }

            // Each shop's tick or cross says which came back; the words name only the ones that did not, or came without photos.
            val body = listOfNotNull(
                if (failed.isEmpty()) null else getString(R.string.drive_restore_missed, failed.joinToString("\n") { "• $it" }),
                if (noPhotos.isEmpty()) null else getString(R.string.restore_photos_missing, noPhotos.joinToString(", "))
            ).joinToString("\n\n").ifEmpty { null }
            withContext(Dispatchers.Main) {
                if (!isFinishing && !isDestroyed) {
                    steps.finish(
                        getString(if (done.isEmpty()) R.string.restore_not_done else R.string.restore_done),
                        body, getString(R.string.restore_open_book), glad = done.isNotEmpty() && failed.isEmpty() && noPhotos.isEmpty()
                    ) { goHome() }
                } else {
                    // Every screen still holds the book it was opened on: start them again on this one.
                    app.startActivity(
                        Intent(app, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK)
                            .putExtra(MainActivity.EXTRA_UNLOCKED, true)
                    )
                }
            }
        }
    }

    private fun driveSignOut() {
        // Asked first (22 Dec 2026, P5-46): one stray tap on the small grey words ended the automatic backups.
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.drive_sign_out)
            .setMessage(R.string.drive_disconnect_ask)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.drive_sign_out) { _, _ -> DriveAuth.disconnect(this) { refreshDriveUi() } }
            .show()
    }
}
