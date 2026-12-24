package com.innovation313.roshankhata.ui

import android.app.Activity
import android.content.Context
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.Access
import com.innovation313.roshankhata.data.AppScope
import com.innovation313.roshankhata.data.AuditAction
import com.innovation313.roshankhata.data.Digits
import com.innovation313.roshankhata.data.quantity
import com.innovation313.roshankhata.data.KhataDao
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.PinHash
import com.innovation313.roshankhata.data.Role
import com.innovation313.roshankhata.data.Staff
import com.innovation313.roshankhata.data.get
import com.innovation313.roshankhata.data.string
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Who is at the counter, on the phone (POS Phase 5; the owner's PIN, counter
 * mode and the screen gates since 21 Oct 2026 — the critical review).
 *
 *  - [signIn]: the sheet of who may sign in. The owner's row takes the
 *    owner's PIN once the book has one.
 *  - [allowed]: a manager's or the owner's PIN over a cashier's shoulder.
 *  - [gateScreen]: a screen a cashier may not open alone asks first; [whenAllowed] is for what it starts by itself.
 *  - [lockGate]: a counter phone with nobody signed in shows nothing else.
 *  - [ownerPin] / [counterMode]: the owner's own controls (Staff screen).
 *
 * Every PIN goes through [Access.tryPin]: five wrong ones in a row and the
 * phone waits, longer each time, and the log says so.
 */
object AccessUi {

    private const val PREFS = "access_device"

    /** Access's keeping on this phone (counter mode, wrong PINs). Called once, before any screen. */
    fun install(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        Access.store = object : Access.DeviceStore {
            override fun get(key: String): String? = prefs.getString(key, null)
            override fun put(key: String, value: String?) {
                prefs.edit().apply { if (value == null) remove(key) else putString(key, value) }.apply()
            }
        }
        Access.onSession = { tellLock(); lockFront() }
        // Android's nanoTime stands still while the phone sleeps; this one does not, so a till left asleep still times out.
        Access.clock = { android.os.SystemClock.elapsedRealtime() }
    }

    /**
     * An owner's or a manager's session idle too long ends before its rights are used (23 Dec 2026, BC-3202): a dialog is a
     * window of its own, its touches do not pass BaseActivity's, and a form the owner left open was the cashier's to save.
     * True when it ended just now; the sign-in is then on its way ([lockFront]).
     */
    private fun endedIdle(): Boolean = Access.expireIfIdle() && Access.locked

    private val lockListeners = java.util.concurrent.CopyOnWriteArrayList<() -> Unit>()

    /**
     * [listener] is called, on the main thread, when the counter locks (the start of [lockGate]) and on every sign-in or
     * sign-out: whatever one person had open (a sheet with the shop's figures) is closed before the next one sees it.
     * It may be called more than once for one lock. Returns the remover: call it when the listener's own window goes.
     */
    fun onLock(listener: () -> Unit): () -> Unit {
        lockListeners.add(listener)
        return { lockListeners.remove(listener) }
    }

    /**
     * The session moved: an allowance given for one action ends here, a screen's passed gate and what waited behind it
     * ([whenAllowed]) are forgotten, and every [onLock] listener is told.
     */
    private fun tellLock() {
        granted = null
        val tell = {
            gates.clear()
            lockListeners.forEach { runCatching { it() } }
        }
        // A restore or a shop switch signs out on a worker thread; a listener closes windows, so it hears it on the main one.
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) tell()
        else android.os.Handler(android.os.Looper.getMainLooper()).post { tell() }
    }

    /** The book's screen in front now (BaseActivity's onResume to onPause), or null. */
    private var front: java.lang.ref.WeakReference<com.innovation313.roshankhata.BaseActivity>? = null

    fun inFront(screen: com.innovation313.roshankhata.BaseActivity) { front = java.lang.ref.WeakReference(screen) }

    fun notInFront(screen: Activity) { if (front?.get() === screen) front = null }

    /**
     * The counter locked with a screen of the book in front (23 Dec 2026, BC-3202): the sign-in comes at once. It came only
     * from a screen's onResume, so counter mode just turned on, a cashier taken off the list by another device, or a
     * restore left the last person's screen open to whoever held the phone.
     */
    private fun lockFront() {
        val lock = {
            // A helper's copy being sent away turns the phone's own counter back on while its book is swapped (ViewerMode.leave):
            // the app opens afresh a moment later, and that screen asks.
            val screen = front?.get()?.takeIf { !it.isFinishing && !it.isDestroyed }
            if (Access.locked && screen != null && !com.innovation313.roshankhata.data.ViewerMode.isOn(screen)) screen.counterGate()
        }
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) lock()
        else android.os.Handler(android.os.Looper.getMainLooper()).post { lock() }
    }

    private fun dao(activity: Activity): KhataDao = KhataDatabase.get(activity).khataDao()

    private fun log(dao: KhataDao, action: String, user: String?, detail: String? = null) {
        AppScope.launch { withContext(Dispatchers.IO) { dao.log(action, user, detail = detail) } }
    }

    private fun toast(activity: Activity, text: String) = Toast.makeText(activity, text, Toast.LENGTH_LONG).show()

    /**
     * [pin] checked off the main thread (PBKDF2 takes a moment), with the
     * wait after wrong PINs in force. [ok] on the main thread when it is
     * right; [failed] when it is wrong or the phone is waiting. The owner's
     * PIN typed right is kept by this phone for a shop on this counter that
     * has none ([Access.rememberOwner], 22 Oct 2026).
     */
    private fun check(activity: Activity, dao: KhataDao, pin: String, account: String, matches: (String) -> Boolean, failed: () -> Unit = {}, ok: () -> Unit) {
        AppScope.launch {
            val result = withContext(Dispatchers.Default) {
                Access.tryPin(pin, onWait = { log(dao, AuditAction.PIN_WAIT, Access.userName, account) }, account = account, check = matches)
            }
            if (result == true && account == Access.OWNER) {
                withContext(Dispatchers.IO) { runCatching { Access.rememberOwner(dao) } }
                // An owner's PIN set before it had to be six digits: asked to be changed, each time it is typed.
                Access.ownerPinTyped(pin)
                if (Access.ownerPinShort) activity.runOnUiThread { toast(activity, activity.getString(R.string.access_owner_pin_short)) }
            }
            activity.runOnUiThread {
                // A screen rebuilt meanwhile (turned, a scanner connecting) is destroyed, not finishing: no dialog on
                // its dead window (23 Oct 2026, the review: BadTokenException), and the caller is told it did not pass.
                if (activity.isFinishing || activity.isDestroyed) { failed(); return@runOnUiThread }
                when (result) {
                    null -> { toast(activity, Access.waitSeconds(account = account).let { Digits.quantity(activity.resources, R.plurals.n_wait_seconds, it, it) }); failed() }
                    false -> { toast(activity, activity.getString(R.string.access_wrong_pin)); failed() }
                    true -> ok()
                }
            }
        }
    }

    /**
     * Who is at the counter. [gate] is the counter's locked state: the sheet
     * cannot be dismissed, a wrong PIN brings it back, and its button closes
     * the app instead of cancelling.
     */
    fun signIn(activity: Activity, dao: KhataDao, gate: Boolean = false, done: () -> Unit) {
        AppScope.launch {
            val staff = withContext(Dispatchers.IO) { dao.loginStaffOnce() }
            val owner = withContext(Dispatchers.IO) { Access.ownerPin(dao) }
            activity.runOnUiThread {
                if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                val again = { if (gate && Access.locked) signIn(activity, dao, true, done) }
                val labels = (listOf(activity.getString(R.string.access_owner)) + staff.map { it.name dot roleWord(activity, it.role) }).toTypedArray()
                val b = MaterialAlertDialogBuilder(activity)
                    .setTitle(R.string.access_who)
                    .setItems(labels) { _, i ->
                        if (i == 0) {
                            if (owner == null) {
                                // No owner PIN in this book: only the owner's own device lets the owner in without one.
                                // A counter's book takes the PIN the counter keeps (Access.ownerPin); only a counter the
                                // owner's PIN was never typed on since this version can still be without one.
                                if (Access.counterMode) { again(); return@setItems }
                                Access.signOut(); done(); return@setItems
                            }
                            askPin(activity, activity.getString(R.string.access_owner), onCancel = again,
                                forgot = { recover(activity, dao, then = { Access.signInOwner(); done() }, cancelled = again, signsIn = true) }) { pin ->
                                check(activity, dao, pin, Access.OWNER, { owner.matches(it) }, failed = again) {
                                    Access.signInOwner()
                                    log(dao, AuditAction.SIGN_IN, Access.OWNER)
                                    done()
                                }
                            }
                            return@setItems
                        }
                        val s = staff[i - 1]
                        askPin(activity, s.name, onCancel = again) { pin ->
                            check(activity, dao, pin, Access.account(s), { Access.pinMatches(s, it) }, failed = again) {
                                Access.signIn(s)
                                log(dao, AuditAction.SIGN_IN, s.name)
                                done()
                            }
                        }
                    }
                if (gate) {
                    b.setCancelable(false)
                    b.setNegativeButton(R.string.access_close_app) { _, _ -> activity.finishAffinity() }
                } else {
                    b.setNegativeButton(R.string.cancel, null)
                    if (Access.current != null || Access.ownerIn) {
                        b.setNeutralButton(R.string.access_sign_out) { _, _ ->
                            log(dao, AuditAction.SIGN_OUT, Access.userName ?: Access.OWNER)
                            Access.signOut()
                            done()
                            if (Access.locked) lockGate(activity)
                        }
                    }
                }
                b.show()
            }
        }
    }

    /**
     * Runs [then] at once when whoever is signed in may; otherwise after a
     * manager's or the owner's PIN. [cancelled] when nobody allows it (or
     * nobody could).
     */
    fun allowed(activity: Activity, dao: KhataDao, permission: Access.Permission, what: String, cancelled: () -> Unit = {}, then: (by: String?) -> Unit) {
        if (endedIdle()) { cancelled(); return }
        if (Access.can(permission)) { then(null); return }
        AppScope.launch {
            // The owner's own things (settings, backups, staff) are allowed by the owner only.
            val ownerOnly = Access.ownerOnly(permission)
            val managers: List<Staff> = if (ownerOnly) emptyList()
                else withContext(Dispatchers.IO) { dao.loginStaffOnce().filter { it.role == Role.MANAGER } }
            val owner = withContext(Dispatchers.IO) { Access.ownerPin(dao) }
            activity.runOnUiThread {
                if (activity.isFinishing || activity.isDestroyed) { cancelled(); return@runOnUiThread }
                if (managers.isEmpty() && owner == null) { toast(activity, activity.getString(R.string.access_denied)); cancelled(); return@runOnUiThread }
                val names = (if (owner != null) listOf(activity.getString(R.string.access_owner)) else emptyList()) + managers.map { it.name }
                val help = activity.getString(if (ownerOnly) R.string.access_owner_needed_help else R.string.access_override_help) + "\n" + what
                val sheet = pickWho(activity, if (ownerOnly) R.string.access_owner_needed_title else R.string.access_override_title, help, names, cancelled) { i ->
                    val isOwner = owner != null && i == 0
                    val m = if (isOwner) null else managers[i - (if (owner != null) 1 else 0)]
                    val ask = askPin(activity, names[i], onCancel = cancelled) { pin ->
                        check(activity, dao, pin, Access.account(m), { typed -> Access.override(managers, m?.id, typed, owner?.let { o -> { p: String -> o.matches(p) } }) != null }, failed = cancelled) {
                            val by = if (isOwner) Access.OWNER else m!!.name
                            log(dao, AuditAction.MANAGER_OVERRIDE, by, what)
                            then(by)
                        }
                    }
                    closesWithSession(ask, cancelled)
                }
                closesWithSession(sheet, cancelled)
            }
        }
    }

    /**
     * Who may allow it: [help] in words, then the [names] to tap, and Cancel. The words are the list's own first row
     * (23 Dec 2026, BC-3200): a dialog draws a message or a list, never both (AppCompat's AlertController.setupContent
     * puts the list in only when there is no message), so with both set a cashier read that a manager must type a PIN and
     * there was nobody to tap. MessageOrListTest keeps every other dialog to one of the two.
     */
    private fun pickWho(activity: Activity, title: Int, help: String, names: List<String>, cancelled: () -> Unit, picked: (Int) -> Unit): androidx.appcompat.app.AlertDialog {
        val side = (24 * activity.resources.displayMetrics.density).toInt()
        val words = TextView(activity).apply {
            text = help
            textSize = 14f
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            setPadding(side, side / 3, side, side / 3)
        }
        val list = android.widget.ListView(activity).apply {
            divider = null
            addHeaderView(words, null, false)
            adapter = android.widget.ArrayAdapter(activity, androidx.appcompat.R.layout.select_dialog_item_material, android.R.id.text1, names)
        }
        val sheet = MaterialAlertDialogBuilder(activity)
            .setTitle(title)
            .setView(list)
            .setNegativeButton(R.string.cancel) { _, _ -> cancelled() }
            .setOnCancelListener { cancelled() }
            .show()
        list.setOnItemClickListener { _, _, at, _ ->
            val i = at - list.headerViewsCount
            if (i in names.indices && sheet.isShowing) { sheet.dismiss(); picked(i) }
        }
        return sheet
    }

    /**
     * A PIN question asked for one person goes when the session moves (23 Dec 2026, BC-3201): left up, it lay over the next
     * person's sign-in, and the owner's PIN typed into it allowed what somebody else had asked. [cancelled]: nobody allowed it.
     */
    private fun closesWithSession(dialog: androidx.appcompat.app.AlertDialog, cancelled: () -> Unit) {
        val remove = onLock { if (dialog.isShowing) { dialog.dismiss(); cancelled() } }
        dialog.setOnDismissListener { remove() }
    }

    /**
     * [then] only after the owner's own PIN, even when the owner is signed in
     * (22 Oct 2026: joining a device to live sync hands it the whole book).
     * A book with no owner PIN yet goes straight on — there is no PIN to ask.
     */
    fun ownerFirst(activity: Activity, dao: KhataDao, what: String, then: () -> Unit) {
        AppScope.launch {
            val owner = withContext(Dispatchers.IO) { Access.ownerPin(dao) }
            activity.runOnUiThread {
                if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                if (owner == null) { then(); return@runOnUiThread }
                askPin(activity, activity.getString(R.string.access_owner) dot what) { pin ->
                    check(activity, dao, pin, Access.OWNER, { typed -> owner.matches(typed) }) {
                        log(dao, AuditAction.MANAGER_OVERRIDE, Access.OWNER, what)
                        then()
                    }
                }
            }
        }
    }

    /**
     * One allowance a manager or the owner just gave, taken by the call it was given for. It lives only while [may]'s
     * retry runs (22 Dec 2026, RK-084): a retry that did not ask again left it standing for the cashier's next edit,
     * whichever screen that was. Ended by a sign-in or sign-out too ([tellLock]).
     */
    @Volatile private var granted: Access.Permission? = null

    /**
     * For the first line of a function that changes the book: true when the
     * signed-in user may go on now. Otherwise false — the function returns —
     * and a manager's or the owner's PIN is asked for; once given, [retry]
     * calls the function again and this time it goes through. [retry] must ask again before it returns: an action
     * done later (a card's own button) takes [allowed] instead.
     *
     *     if (!AccessUi.may(this, dao) { confirmDelete(entry) }) return
     */
    fun may(activity: Activity, dao: KhataDao, p: Access.Permission = Access.Permission.EDIT_BOOK, retry: () -> Unit): Boolean {
        if (endedIdle()) return false
        if (Access.can(p)) return true
        if (granted == p) { granted = null; return true }
        allowed(activity, dao, p, what(activity, p)) {
            granted = p
            try { retry() } finally { granted = null }
        }
        return false
    }

    /** [block] now when the signed-in user may change the book; otherwise after a manager's or the owner's PIN. */
    fun edit(activity: Activity, dao: KhataDao, block: () -> Unit) =
        allowed(activity, dao, Access.Permission.EDIT_BOOK, what(activity, Access.Permission.EDIT_BOOK)) { block() }

    /**
     * One of this phone's switches (notices, Payment Radar, screen privacy, App Lock, the greeting): on a counter a cashier
     * turns none of them, on or off (H4-25, the owner's yes 22 Dec 2026); the owner's PIN opens it.
     */
    fun switches(activity: Activity, open: () -> Unit) {
        allowed(activity, dao(activity), Access.Permission.SETTINGS, what(activity, Access.Permission.SETTINGS)) { open() }
    }

    /**
     * Hudhud's settings, from More: on a counter a cashier is asked for a manager's or the owner's PIN (the owner's yes
     * 22 Dec 2026). The gear in his own sheet says so in words.
     */
    fun hudhudSettings(activity: Activity, open: () -> Unit) {
        allowed(activity, dao(activity), Access.Permission.HUDHUD, what(activity, Access.Permission.HUDHUD)) { open() }
    }

    /** Screens a cashier may not open alone, by simple name (as ViewerMode matches them), and what each needs. */
    private val SCREENS = mapOf(
        "BackupActivity" to Access.Permission.BACKUP,
        "SnapshotsActivity" to Access.Permission.BACKUP,
        // The book's seals (Kitab ki Muhar, 4 Nov 2026): opened from Backup, as the daily copies are.
        "SealsActivity" to Access.Permission.BACKUP,
        // Removes a device from the book's live sync (23 Oct 2026): as Backup, where it is opened from.
        "LiveDevicesActivity" to Access.Permission.BACKUP,
        "BusinessSwitchActivity" to Access.Permission.SETTINGS,
        "BusinessSettingsActivity" to Access.Permission.SETTINGS,
        "InvoiceSettingsActivity" to Access.Permission.SETTINGS,
        // Which apps' notifications this phone reads (5 Nov 2026): the owner's alone to decide, as every setting.
        "PaymentVoiceActivity" to Access.Permission.SETTINGS,
        "StaffActivity" to Access.Permission.STAFF,
        "RecycleBinActivity" to Access.Permission.EDIT_BOOK,
        "DuplicateCustomersActivity" to Access.Permission.EDIT_BOOK,
        "SalesReportActivity" to Access.Permission.REPORTS,
        "InsightsActivity" to Access.Permission.REPORTS,
        "CashFlowActivity" to Access.Permission.REPORTS,
        "ZakatActivity" to Access.Permission.REPORTS,
        "ReportActivity" to Access.Permission.REPORTS,
        "SupplierRatesActivity" to Access.Permission.REPORTS,
        "AuditActivity" to Access.Permission.REPORTS,
        "AgingActivity" to Access.Permission.REPORTS,
        // Every sale and purchase with its money, the customers' lifetime totals and the day's profit (22 Dec 2026,
        // RK-033): the computer locked the register on 25 Oct 2026 and the phone did not follow. A new screen is held to
        // this list by EveryScreenHasAGateDecisionTest.
        "RegisterReportActivity" to Access.Permission.REPORTS,
        "LapsedActivity" to Access.Permission.REPORTS,
        "DayBookActivity" to Access.Permission.REPORTS,
        // The helper's-phone screen loads another book and sends this one away whole (21 Oct 2026).
        "ViewerActivity" to Access.Permission.BACKUP,
        // Waris ki Chaabi refuses, allows and sends the whole book (4 Nov 2026): the owner's alone.
        "WarisActivity" to Access.Permission.BACKUP,
        // Every entry of every customer out as a report, and the phone's contacts in (21 Oct 2026).
        "LedgerReportActivity" to Access.Permission.REPORTS,
        "ImportContactsActivity" to Access.Permission.EDIT_BOOK
    )

    /** What [screen] needs, or null when anyone signed in may open it. */
    fun needs(screen: Class<*>): Access.Permission? = SCREENS[screen.simpleName]

    /**
     * Called by every screen once it is built and each time it comes forward (BaseActivity's onPostCreate and onResume): a
     * screen the signed-in user may not open stays hidden until a manager or the owner allows it, and closes if nobody does.
     *
     * On every return since 23 Dec 2026 (BC-3201): asked only when it was built, a screen left underneath stayed open for
     * the next person. The owner opened Staff & salary > Who did what and walked off; the cashier signed in over the second
     * and stood in front of the salaries. A screen already let in, or with its question open, is not asked twice; every
     * sign-in and sign-out forgets both ([tellLock]).
     */
    fun gateScreen(activity: Activity) {
        val p = needs(activity.javaClass) ?: return
        if (Access.locked || activity.isFinishing) return
        val content = activity.findViewById<View>(android.R.id.content) ?: return
        if (Access.can(p)) { content.visibility = View.VISIBLE; gatePassed(activity, null); return }
        val gate = gates.getOrPut(activity) { Gate() }
        if (gate.passed || gate.asking) return
        gate.asking = true
        content.visibility = View.INVISIBLE
        // An answer to a question asked before the session moved says nothing: this screen was asked about afresh since.
        val mine = { gates[activity] === gate && !Access.locked }
        allowed(activity, dao(activity), p, what(activity, p), cancelled = { if (mine()) { gates.remove(activity); activity.finish() } }) { by ->
            if (mine()) {
                content.visibility = View.VISIBLE
                gatePassed(activity, by)
            }
        }
    }

    /**
     * Who gave their PIN for this screen, or null when the signed-in user's own right was enough (or it is not let in): the
     * DAO's gated writes take it as `allowedBy` (23 Dec 2026, BC-3203). Read at the moment of the write.
     */
    fun allowedOn(activity: Activity): String? = gates[activity]?.takeIf { it.passed }?.by

    /** A gated screen's state (main thread; weak, a closed screen is forgotten): let in or not, and what waits for it. */
    private class Gate {
        var passed = false
        var asking = false
        var by: String? = null
        val waiting = ArrayList<() -> Unit>()
    }

    private val gates = java.util.WeakHashMap<Activity, Gate>()

    private fun gatePassed(activity: Activity, by: String?) {
        val gate = gates.getOrPut(activity) { Gate() }
        gate.passed = true
        gate.asking = false
        gate.by = by
        val waiting = gate.waiting.toList()
        gate.waiting.clear()
        waiting.forEach { if (!activity.isFinishing && !activity.isDestroyed) it() }
        showWaitingCode(activity)
    }

    /**
     * What a screen in [SCREENS] starts by itself, with no tap (a sign-in, a dialog, a file being opened), goes through
     * here (22 Dec 2026, H4-01, contract C15). [gateScreen] hides only the screen's content: a window or another app's
     * screen came up over the PIN question, so a cashier could connect his own Google account before it was answered.
     *
     * [block] runs at once when the screen needs nothing, or its gate has passed. While the gate is open it waits, and
     * runs after a right PIN. It is dropped when nobody allows it, when the screen goes, and when the counter locks.
     * Main thread only.
     */
    fun whenAllowed(activity: Activity, block: () -> Unit) {
        if (activity.isFinishing || activity.isDestroyed) return
        val p = needs(activity.javaClass)
        val open = p == null || (!Access.locked && (Access.can(p) || gates[activity]?.passed == true))
        if (open) block() else gates.getOrPut(activity) { Gate() }.waiting.add(block)
    }

    /** What a permission is, in words, for the PIN sheet. */
    fun what(activity: Activity, p: Access.Permission): String = activity.getString(
        when (p) {
            Access.Permission.BACKUP -> R.string.access_need_backup
            Access.Permission.SETTINGS -> R.string.access_need_settings
            Access.Permission.STAFF -> R.string.access_need_staff
            Access.Permission.REPORTS -> R.string.access_need_reports
            Access.Permission.HUDHUD -> R.string.hudhud_voice_title
            else -> R.string.access_need_edit
        }
    )

    /** The screen the counter's sign-in sheet is up on, if any (a sheet goes with its screen). */
    private var gateOn: java.lang.ref.WeakReference<Activity>? = null

    /**
     * A counter with nobody signed in (Access.locked): the screen is hidden
     * behind the sign-in sheet until someone signs in, and the sheet cannot
     * be dismissed. Called from every screen's onResume.
     */
    fun lockGate(activity: Activity) {
        if (!Access.locked) return
        // First, whatever the last person had open is closed: their sheet must not lie over, or under, the sign-in.
        tellLock()
        if (gateOn?.get() === activity && !activity.isFinishing) return
        val content = activity.findViewById<View>(android.R.id.content)
        content?.visibility = View.INVISIBLE
        gateOn = java.lang.ref.WeakReference(activity)
        signIn(activity, dao(activity), gate = true) {
            gateOn = null
            content?.visibility = View.VISIBLE
            // The screen that was opened may itself need more than the person who signed in has.
            gateScreen(activity)
            showWaitingCode(activity)
        }
    }

    /** A screen going away takes its sheet with it; the next screen shows its own. */
    fun screenGone(activity: Activity) {
        if (gateOn?.get() === activity) gateOn = null
        if (codeOn?.get() === activity) codeOn = null
        gates.remove(activity)
    }

    private fun pinBox(activity: Activity, hint: Int): EditText = FormBox.style(EditText(activity).apply {
        setHint(hint)
        inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
    })

    /** The boxes in one column, the dialog's margins and room between them (FormBox, 30 Oct 2026). */
    private fun box(activity: Activity, vararg views: View) = FormBox.column(activity, *views)

    private fun askPin(activity: Activity, title: String, onCancel: () -> Unit = {}, forgot: (() -> Unit)? = null, onPin: (String) -> Unit): androidx.appcompat.app.AlertDialog {
        val input = pinBox(activity, R.string.staff_pin)
        val b = MaterialAlertDialogBuilder(activity).setTitle(title).setView(box(activity, input))
            .setPositiveButton(R.string.access_sign_in) { _, _ -> onPin(input.text.toString()) }
            .setNegativeButton(R.string.cancel) { _, _ -> onCancel() }
            .setOnCancelListener { onCancel() }
        if (forgot != null) b.setNeutralButton(R.string.access_forgot_pin) { _, _ -> forgot() }
        return b.show().also { KeyboardFollow.dialog(it) }
    }

    /** The owner's recovery code typed instead of a forgotten PIN; [then] after a new PIN is set. */
    private fun recover(activity: Activity, dao: KhataDao, then: () -> Unit, cancelled: () -> Unit = {}, signsIn: Boolean = false) {
        val input = FormBox.style(EditText(activity).apply {
            setHint(R.string.access_recovery_code)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        })
        MaterialAlertDialogBuilder(activity).setTitle(R.string.access_forgot_pin)
            .setMessage(R.string.access_recovery_ask)
            .setView(box(activity, input))
            .setPositiveButton(R.string.ok) { _, _ ->
                val code = input.text.toString()
                AppScope.launch {
                    val waitFirst = Access.waitMillis(account = Access.OWNER) > 0L
                    val right = !waitFirst && withContext(Dispatchers.Default) { Access.recoveryMatches(dao, code) }
                    if (!waitFirst && Access.pinTried(right, account = Access.OWNER)) log(dao, AuditAction.PIN_WAIT, Access.userName, Access.OWNER)
                    activity.runOnUiThread {
                        if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                        when {
                            waitFirst -> { toast(activity, Access.waitSeconds(account = Access.OWNER).let { Digits.quantity(activity.resources, R.plurals.n_wait_seconds, it, it) }); cancelled() }
                            !right -> { toast(activity, activity.getString(R.string.access_recovery_wrong)); cancelled() }
                            else -> newOwnerPin(activity, dao, cancelled = cancelled, signsIn = signsIn) { then() }
                        }
                    }
                }
            }
            .setNegativeButton(R.string.cancel) { _, _ -> cancelled() }
            .setOnCancelListener { cancelled() }
            .show().also { KeyboardFollow.dialog(it) }
    }

    /** A new owner PIN, typed twice; the recovery code that comes with it is shown once. */
    private fun newOwnerPin(
        activity: Activity, dao: KhataDao, cancelled: () -> Unit = {},
        /** Said to have none: a PIN that came meanwhile (live sync) is asked for, not written over (BC-3206). */
        first: Boolean = false,
        /** What signs the owner in runs before the code is shown: a code on screen goes when the session moves. */
        signsIn: Boolean = false,
        done: () -> Unit
    ) {
        val typed = pinBox(activity, R.string.lock_pin_new_long)
        val second = pinBox(activity, R.string.lock_pin_again)
        val help = TextView(activity).apply { setText(R.string.access_owner_pin_help); textSize = 13f }
        MaterialAlertDialogBuilder(activity).setTitle(R.string.access_owner_pin)
            .setView(box(activity, help, typed, second))
            .setPositiveButton(R.string.save) { _, _ ->
                val a = typed.text.toString()
                val b = second.text.toString()
                when {
                    !PinHash.validOwner(a) -> { toast(activity, activity.getString(R.string.access_owner_pin_invalid)); cancelled() }
                    a != b -> { toast(activity, activity.getString(R.string.lock_pin_mismatch)); cancelled() }
                    else -> AppScope.launch {
                        val code = withContext(Dispatchers.IO) { if (first) Access.setFirstOwnerPin(dao, a) else Access.setOwnerPin(dao, a) }
                        activity.runOnUiThread {
                            val gone = activity.isFinishing || activity.isDestroyed
                            if (code == null) { if (!gone) toast(activity, activity.getString(R.string.access_owner_pin_exists)); cancelled(); return@runOnUiThread }
                            // Kept until the owner says it is written down (23 Dec 2026, BC-3207): the phone turned while the PIN was
                            // being saved, or while the code was on screen, lost the one code there is with the new PIN in force.
                            waitingCode = code
                            if (gone) { front?.get()?.let { showWaitingCode(it) }; return@runOnUiThread }
                            if (signsIn) { done(); showWaitingCode(activity) } else showWaitingCode(activity, justSet = true, done)
                        }
                    }
                }
            }
            .setNegativeButton(R.string.cancel) { _, _ -> cancelled() }
            .setOnCancelListener { cancelled() }
            .show().also { KeyboardFollow.dialog(it) }
    }

    /** The new recovery code not yet written down, and the screen it is shown on. In memory only: never on the disk. */
    private var waitingCode: String? = null
    private var codeOn: java.lang.ref.WeakReference<Activity>? = null

    /**
     * The recovery code still waiting to be written down, shown on [activity]: by who has just set the PIN ([justSet]), and
     * after that only while the owner is the one at the phone. It goes with the owner's session (a cashier who read it could
     * set the owner's PIN himself) and comes back with him.
     */
    fun showWaitingCode(activity: Activity, justSet: Boolean = false, done: () -> Unit = {}) {
        val code = waitingCode ?: return
        if (activity.isFinishing || activity.isDestroyed || codeOn?.get() === activity) return
        if (!justSet && !Access.isOwner && allowedOn(activity) != Access.OWNER) return
        codeOn = java.lang.ref.WeakReference(activity)
        val shown = showRecoveryCode(activity, code) { waitingCode = null; done() }
        val remove = onLock { if (shown.isShowing) shown.dismiss() }
        shown.setOnDismissListener { remove(); if (codeOn?.get() === activity) codeOn = null }
    }

    private fun showRecoveryCode(activity: Activity, code: String, done: () -> Unit): androidx.appcompat.app.AlertDialog {
        val shown = TextView(activity).apply {
            text = code
            textSize = 26f
            setTextIsSelectable(true)
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            typeface = android.graphics.Typeface.MONOSPACE
            textDirection = View.TEXT_DIRECTION_LTR
        }
        return MaterialAlertDialogBuilder(activity).setTitle(R.string.access_recovery_title)
            .setMessage(R.string.access_recovery_help)
            .setView(box(activity, shown))
            .setCancelable(false)
            .setPositiveButton(R.string.access_recovery_written) { _, _ -> done() }
            .show()
    }

    /**
     * The owner's PIN, from the Staff screen: set when the book has none,
     * otherwise changed after the current PIN (or the recovery code). [done]
     * gets true when a PIN is now set.
     */
    fun ownerPin(activity: Activity, done: (Boolean) -> Unit = {}) {
        val dao = dao(activity)
        AppScope.launch {
            val owner = withContext(Dispatchers.IO) { Access.ownerPin(dao) }
            activity.runOnUiThread {
                if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                if (owner == null) { newOwnerPin(activity, dao, cancelled = { done(false) }, first = true) { done(true) }; return@runOnUiThread }
                askPin(activity, activity.getString(R.string.access_owner_pin_current), onCancel = { done(true) },
                    forgot = { recover(activity, dao, then = { done(true) }, cancelled = { done(true) }) }) { pin ->
                    check(activity, dao, pin, Access.OWNER, { owner.matches(it) }, failed = { done(true) }) {
                        newOwnerPin(activity, dao, cancelled = { done(true) }) { done(true) }
                    }
                }
            }
        }
    }

    /** True (on the main thread) when the book has an owner PIN; otherwise asks for one first. */
    fun requireOwnerPin(activity: Activity, then: () -> Unit) {
        // One question at a time per screen (17 Nov 2026, L025): a fast double tap started two look-ups and showed
        // "set the owner's PIN" twice. A second call while the first is looking or asking is dropped; the screen is
        // free again once the PIN was found or the question was answered or closed.
        if (!askingOwnerPin.add(activity)) return
        val dao = dao(activity)
        AppScope.launch {
            val owner = try {
                withContext(Dispatchers.IO) { Access.ownerPin(dao) }
            } catch (e: Throwable) {
                // Said by AppScope's handler as every failed read is; the screen may ask again.
                activity.runOnUiThread { askingOwnerPin.remove(activity) }
                throw e
            }
            activity.runOnUiThread {
                if (activity.isFinishing || activity.isDestroyed) { askingOwnerPin.remove(activity); return@runOnUiThread }
                if (owner != null) { askingOwnerPin.remove(activity); then() }
                else MaterialAlertDialogBuilder(activity).setTitle(R.string.access_owner_pin)
                    .setMessage(R.string.access_owner_pin_needed)
                    .setPositiveButton(R.string.access_owner_pin_set) { _, _ -> newOwnerPin(activity, dao, first = true) { then() } }
                    .setNegativeButton(R.string.cancel, null)
                    .setOnDismissListener { askingOwnerPin.remove(activity) }
                    .show()
            }
        }
    }

    /** Screens whose "owner's PIN?" look-up or question is open now (main thread; weak, a closed screen is forgotten). */
    private val askingOwnerPin: MutableSet<Activity> = java.util.Collections.newSetFromMap(java.util.WeakHashMap())

    /** True while [requireOwnerPin] is looking or asking on [activity] (tests). */
    fun isAskingOwnerPin(activity: Activity): Boolean = askingOwnerPin.contains(activity)

    /**
     * Counter mode on this phone, from the Staff screen. On: the book must
     * have an owner PIN (set it here if not), and the owner confirms with it.
     * Off: only the owner's PIN. One audit row either way.
     */
    fun counterMode(activity: Activity, on: Boolean, done: () -> Unit) {
        val dao = dao(activity)
        val flip = { pin: String, owner: Access.OwnerPin ->
            check(activity, dao, pin, Access.OWNER, { owner.matches(it) }) {
                Access.switchCounterMode(on)
                // The book remembers it too, so a copy of this book opened on a computer knows (21 Oct 2026).
                AppScope.launch { withContext(Dispatchers.IO) { runCatching { Access.recordCounterMode(dao, on) } } }
                log(dao, if (on) AuditAction.COUNTER_ON else AuditAction.COUNTER_OFF, Access.OWNER)
                toast(activity, activity.getString(if (on) R.string.access_counter_now_on else R.string.access_counter_now_off))
                done()
            }
        }
        requireOwnerPin(activity) {
            AppScope.launch {
                val owner = withContext(Dispatchers.IO) { Access.ownerPin(dao) } ?: return@launch
                activity.runOnUiThread {
                    if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                    MaterialAlertDialogBuilder(activity).setTitle(R.string.access_counter_mode)
                        .setMessage(if (on) R.string.access_counter_mode_help else R.string.access_counter_off_help)
                        .setPositiveButton(if (on) R.string.access_counter_turn_on else R.string.access_counter_turn_off) { _, _ ->
                            askPin(activity, activity.getString(R.string.access_owner_pin)) { pin -> flip(pin, owner) }
                        }
                        .setNegativeButton(R.string.cancel, null)
                        .show()
                }
            }
        }
    }

    fun roleWord(activity: Activity, role: String?): String = activity.getString(
        when (role) {
            Role.MANAGER -> R.string.staff_role_manager
            Role.CASHIER -> R.string.staff_role_cashier
            else -> R.string.staff_role_none
        }
    )

    /** The name on the pill: the signed-in staff member's, or Owner. */
    fun who(activity: Activity, staff: Staff? = Access.current): String = staff?.name ?: activity.getString(R.string.access_owner)
}
