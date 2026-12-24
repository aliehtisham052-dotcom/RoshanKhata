package com.innovation313.roshankhata

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Bundle
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDialog
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.innovation313.roshankhata.data.AppScope
import com.innovation313.roshankhata.data.get
import com.innovation313.roshankhata.data.Digits
import com.innovation313.roshankhata.data.string
import com.innovation313.roshankhata.data.syncSql
import com.innovation313.roshankhata.data.ViewerMode
import com.innovation313.roshankhata.data.ViewerSync
import com.innovation313.roshankhata.data.Waris
import com.innovation313.roshankhata.data.WarisAndroid
import com.innovation313.roshankhata.data.quantity
import com.innovation313.roshankhata.ui.ChoiceSheet
import com.innovation313.roshankhata.ui.FormBox
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.QrImage
import com.innovation313.roshankhata.ui.ReadFailed
import com.innovation313.roshankhata.ui.ScreenInsets
import com.innovation313.roshankhata.ui.TextFit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.innovation313.roshankhata.ui.dotted

/**
 * Waris ki Chaabi (4 Nov 2026). Part 1, the owner's: turn on, name heirs (QR1 shown, their QR2 scanned and checked),
 * see who asked and when it opens, refuse or allow, update the locked copy, remove an heir, turn off. Part 2, the
 * heir's: scan the owner's code (or one's own Waris card), show one's code back, save the card, ask, and open the
 * book when it opens — into the same read-only copy a helper's phone takes from a backup file ([ViewerSync]).
 *
 * Owner-only on a counter (AccessUi: BACKUP). On a helper's read-only phone only a note shows: a viewer never
 * manages a vault, and the heir's own links live in this phone's own book, which comes back once the copy stops.
 * Every write runs on [AppScope]: leaving the screen never cuts a refusal or an upload half way.
 */
class WarisActivity : BaseActivity() {

    private lateinit var heirsBox: LinearLayout
    private lateinit var linksBox: LinearLayout
    private var busy = false
    private var codeDialog: AppCompatDialog? = null
    /** The code being drawn for [showCode]; a newer code cancels it, so a slower, older one is never shown over it. */
    private var codeJob: Job? = null

    /**
     * The Waris card's picture goes the moment its share comes back (the security review, W7): whoever holds it, or a
     * photo of it, can ask in the heir's name. By its path, so a screen rebuilt meanwhile still deletes it.
     */
    // Not at once (8 Nov 2026 review, M9): the chooser returns the moment an app is picked, before that app has read the
    // file. Ten minutes later on AppScope; a process that dies meanwhile loses it to the sweep when this screen next opens.
    private val shareCard = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val card = cardFile()
        AppScope.launch { kotlinx.coroutines.delay(10 * 60_000L); runCatching { card.delete() } }
    }

    private fun cardFile(): java.io.File = java.io.File(java.io.File(cacheDir, "receipts"), CARD_FILE)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_waris)
        ScreenInsets.on(this)
        // A card left behind by a share that never came back (the app closed meanwhile) goes when the screen opens.
        if (savedInstanceState == null) lifecycleScope.launch(Dispatchers.IO) { runCatching { cardFile().delete() } }
        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }
        heirsBox = findViewById(R.id.warisHeirs)
        linksBox = findViewById(R.id.warisLinks)
        findViewById<View>(R.id.btnWarisViewerLeave).setOnClickListener { startActivity(Intent(this, ViewerActivity::class.java)) }
        findViewById<View>(R.id.btnWarisOn).setOnClickListener { askTurnOn() }
        findViewById<View>(R.id.btnWarisAddHeir).setOnClickListener { addHeir() }
        findViewById<View>(R.id.btnWarisUpdate).setOnClickListener { updateCopy() }
        findViewById<View>(R.id.btnWarisOff).setOnClickListener { askTurnOff() }
        findViewById<View>(R.id.btnWarisScanOwner).setOnClickListener { scan { takeOwnerCode(it) } }
        render()
        lifecycleScope.launch {
            untold.collect { said ->
                if (said == null) return@collect
                untold.value = null
                if (said.isNotEmpty()) tell(said)
                render()
            }
        }
        // The relays' word, read now (never more than the screen's own visit needs).
        if (!ViewerMode.isOn(this)) lifecycleScope.launch {
            withContext(Dispatchers.IO) { runCatching { WarisAndroid.checkIfDue(applicationContext, force = true) } }
            render()
        }
    }

    override fun onDestroy() {
        codeDialog?.dismiss()
        codeDialog = null
        super.onDestroy()
    }

    // ------------------------------------------------------------------ drawing

    private class Read(
        val state: Waris.OwnerState?,
        val views: Map<String, Waris.HeirView>,
        val links: List<Waris.Link>,
        /** A refusal some relay has not taken yet (W6). */
        val refusalOwed: Boolean = false,
        /** Some relay refuses this vault's owner pass: someone else holds the vault id there (W9). */
        val relayRefuses: Boolean = false,
        /** This phone only watches until its owner takes the heirs over (22 Dec 2026, H7-05, H7-07). */
        val ask: Waris.Owner.Ask? = null
    )

    private fun render() {
        val viewer = ViewerMode.isOn(this)
        findViewById<View>(R.id.warisViewer).visibility = if (viewer) View.VISIBLE else View.GONE
        findViewById<View>(R.id.warisMain).visibility = if (viewer) View.GONE else View.VISIBLE
        if (viewer) {
            findViewById<TextView>(R.id.tvWarisViewer).text = WarisAndroid.heirCopyOf(this)
                // Not the banner's sentence, which ends "tap to leave": there is nothing to tap here but the button (RK-201).
                ?.let { getString(R.string.viewer_shop, Format.isolate(it)) + "\n\n" + getString(R.string.waris_viewer_note) }
                ?: getString(R.string.waris_viewer_note)
            return
        }
        lifecycleScope.launch {
            val read = withContext(Dispatchers.IO) {
                runCatching {
                    val owner = WarisAndroid.owner(applicationContext)
                    Read(
                        owner.state(), owner.views(), WarisAndroid.heir(applicationContext).links(),
                        owner.refuseLeft().isNotEmpty(), owner.relaysRefusing().isNotEmpty(), owner.asking()
                    )
                }.onFailure { android.util.Log.e("Waris", "read failed", it) }.getOrNull()
            }
            if (isFinishing || isDestroyed) return@launch
            // Could not be read: said, with Try again (RK-195). It left the heading "My heirs" with nothing under it.
            val failed = findViewById<LinearLayout>(R.id.warisReadFailed)
            if (read == null) { ReadFailed.show(failed) { render() }; return@launch }
            ReadFailed.clear(failed)
            paintOwner(read)
            paintLinks(read.links)
        }
    }

    private fun days(n: Int) = Digits.quantity(resources, R.plurals.waris_days, n, n)

    private fun paintOwner(read: Read) {
        val st = read.state
        findViewById<View>(R.id.warisOwnerOff).visibility = if (st == null) View.VISIBLE else View.GONE
        findViewById<View>(R.id.warisOwnerOn).visibility = if (st == null) View.GONE else View.VISIBLE
        heirsBox.removeAllViews()
        if (st == null) return
        // What the owner must know first: a refusal not on every relay yet (W6), a relay that refuses this vault (W9).
        findViewById<TextView>(R.id.tvWarisNote).apply {
            val notes = listOfNotNull(
                read.ask?.let {
                    getString(if (it.left) R.string.waris_left else if (it.restored) R.string.waris_ask_restored else R.string.waris_ask_moved)
                },
                getString(R.string.waris_refusal_partial).takeIf { read.refusalOwed },
                getString(R.string.waris_relay_refuses).takeIf { read.relayRefuses }
            )
            text = notes.joinToString("\n\n")
            visibility = if (notes.isEmpty()) View.GONE else View.VISIBLE
        }
        // Watching only: what would send anything is put away, and the one choice stands first.
        val watching = read.ask != null
        findViewById<View>(R.id.btnWarisTakeOver).apply {
            visibility = if (watching) View.VISIBLE else View.GONE
            setOnClickListener { askTakeOver() }
        }
        // "No, my other phone" (the owner, 22 Dec 2026): offered while the question stands.
        findViewById<View>(R.id.btnWarisNotThisPhone).apply {
            visibility = if (read.ask?.restored == true && !read.ask.left) View.VISIBLE else View.GONE
            setOnClickListener { leaveToOther() }
        }
        for (id in listOf(R.id.btnWarisAddHeir, R.id.btnWarisUpdate)) findViewById<View>(id).visibility = if (watching) View.GONE else View.VISIBLE
        // Left to the other phone: this one knows nothing of them now, and turning off here would take their way in away there.
        val left = read.ask?.left == true
        for (id in listOf(R.id.btnWarisOff, R.id.tvWarisCopy)) findViewById<View>(id).visibility = if (left) View.GONE else View.VISIBLE
        if (left) return
        findViewById<TextView>(R.id.tvWarisCopy).text = if (st.snapAt > 0L)
            getString(R.string.waris_copy_line, Format.dateTime(st.snapAt), android.text.format.Formatter.formatShortFileSize(this, st.snapBytes))
        else getString(R.string.waris_copy_none)
        val now = System.currentTimeMillis()
        val inflater = LayoutInflater.from(this)
        for (h in st.heirs) {
            val row = inflater.inflate(R.layout.item_waris_heir, heirsBox, false)
            val v = read.views[h.hid]
            row.findViewById<TextView>(R.id.tvHeirName).text = h.name
            val last = v?.lastSeen
            val seen = when {
                !h.linked -> null
                last == null -> getString(R.string.waris_seen_never)
                else -> {
                    val d = com.innovation313.roshankhata.data.DayMath.daysBetween(last, now).coerceAtLeast(0)
                    if (d == 0) getString(R.string.waris_seen_today) else Digits.quantity(resources, R.plurals.waris_seen_days, d, d)
                }
            }
            row.findViewById<TextView>(R.id.tvHeirDetail).text =
                listOfNotNull(getString(R.string.waris_wait_line, days(h.wait)), seen).dotted()
            val state = row.findViewById<TextView>(R.id.tvHeirState)
            val first = row.findViewById<MaterialButton>(R.id.btnHeirFirst)
            val second = row.findViewById<MaterialButton>(R.id.btnHeirSecond)
            second.visibility = View.GONE
            when {
                !h.linked -> {
                    state.setText(R.string.waris_state_waiting_scan)
                    state.setTextColor(ContextCompat.getColor(this, R.color.text_muted))
                    first.text = getString(R.string.waris_scan_heir, Format.isolate(h.name))
                    first.setOnClickListener { showOwnerCode(h) }
                }
                v != null && v.pending -> {
                    // `openAt` comes from :shared — read once into a local (no smart cast across modules).
                    val at = v.openAt
                    state.text = when {
                        at == null -> getString(R.string.waris_asked_title)
                        // The day has come: open to them now, not "opens on" a day already past (W9).
                        at <= now -> getString(R.string.waris_state_open_now)
                        else -> getString(R.string.waris_state_asked, Format.dateOnly(at))
                    }
                    state.setTextColor(ContextCompat.getColor(this, R.color.red_gave_text))
                    first.setText(R.string.waris_refuse)
                    first.setOnClickListener { refuse(h) }
                    second.visibility = View.VISIBLE
                    second.setText(R.string.waris_allow_now)
                    second.setOnClickListener { askAllow(h) }
                }
                v != null && v.allowed -> {
                    state.setText(R.string.waris_state_allowed)
                    state.setTextColor(ContextCompat.getColor(this, R.color.red_gave_text))
                    first.setText(R.string.waris_refuse)
                    first.setOnClickListener { refuse(h) }
                }
                else -> {
                    state.setText(R.string.waris_state_linked)
                    state.setTextColor(ContextCompat.getColor(this, R.color.brand_green_text))
                    row.findViewById<View>(R.id.heirActions).visibility = View.GONE
                }
            }
            if (watching) {
                row.findViewById<View>(R.id.btnHeirRemove).visibility = View.GONE
                if (!h.linked) row.findViewById<View>(R.id.heirActions).visibility = View.GONE
            }
            row.findViewById<View>(R.id.btnHeirRemove).setOnClickListener { askRemove(h, asked = v != null && (v.pending || v.allowed)) }
            stackActions(row.findViewById(R.id.heirActions))
            TextFit.relax(row)
            heirsBox.addView(row)
        }
    }

    /** Refuse and Allow now one above the other at larger text (RK-188): side by side each lost the word that says which is which. */
    private fun stackActions(actions: LinearLayout) {
        if (resources.configuration.fontScale < TextFit.STACK_SCALE) return
        actions.orientation = LinearLayout.VERTICAL
        for (i in 0 until actions.childCount) {
            // A long name in the button is read whole: two lines are its limit at the normal size only.
            (actions.getChildAt(i) as TextView).maxLines = Int.MAX_VALUE
            (actions.getChildAt(i).layoutParams as LinearLayout.LayoutParams).apply {
                width = LinearLayout.LayoutParams.MATCH_PARENT
                weight = 0f
                marginStart = 0
                topMargin = if (i > 0) (8 * resources.displayMetrics.density).toInt() else 0
            }
        }
    }

    private fun paintLinks(links: List<Waris.Link>) {
        linksBox.removeAllViews()
        findViewById<View>(R.id.tvWarisLinksEmpty).visibility = if (links.isEmpty()) View.VISIBLE else View.GONE
        val now = System.currentTimeMillis()
        val inflater = LayoutInflater.from(this)
        for (l in links) {
            val row = inflater.inflate(R.layout.item_waris_link, linksBox, false)
            row.findViewById<TextView>(R.id.tvLinkShop).text = l.shop.ifBlank { getString(R.string.app_name) }
            val state = row.findViewById<TextView>(R.id.tvLinkState)
            val main = row.findViewById<MaterialButton>(R.id.btnLinkMain)
            val refusedUntil = l.retryAt?.takeIf { it > now && l.askedAt == null }
            when {
                l.open -> {
                    state.setText(R.string.waris_link_open)
                    main.setText(R.string.waris_open)
                    main.setOnClickListener { askOpen(l) }
                }
                !l.known -> {
                    state.setText(R.string.waris_link_waiting)
                    main.visibility = View.GONE
                }
                refusedUntil != null -> {
                    state.text = getString(R.string.waris_link_refused, Format.dateTime(refusedUntil))
                    main.visibility = View.GONE
                }
                l.askedAt != null -> {
                    val opens = l.openAt?.let { ((it - now + Waris.DAY_MS - 1) / Waris.DAY_MS).toInt().coerceAtLeast(0) }
                    state.text = listOfNotNull(
                        getString(R.string.waris_link_asked, Format.dateOnly(l.askedAt ?: now)),
                        opens?.let { Digits.quantity(resources, R.plurals.waris_opens_in, it, it) }
                    ).joinToString(" ")
                    // Past its day, a last word from the relays may not have come yet: Open tries.
                    if (opens == 0) { main.setText(R.string.waris_open); main.setOnClickListener { askOpen(l) } }
                    else main.visibility = View.GONE
                }
                else -> {
                    state.text = getString(R.string.waris_link_linked, days(l.wait))
                    main.setText(R.string.waris_ask)
                    main.setOnClickListener { askAsk(l) }
                }
            }
            row.findViewById<View>(R.id.btnLinkCode).apply {
                visibility = if (l.known) View.GONE else View.VISIBLE
                setOnClickListener { showHeirCode(l) }
            }
            row.findViewById<View>(R.id.btnLinkCard).setOnClickListener { saveCard(l) }
            row.findViewById<View>(R.id.btnLinkForget).setOnClickListener { askForget(l) }
            TextFit.relax(row)
            linksBox.addView(row)
        }
    }

    // ------------------------------------------------------------------ helpers

    /**
     * [work] on the app's scope (never cut by leaving), then [done] here if the screen is still up. [failed] is what a
     * failure means for THIS action (RK-189): one sentence for all of them, "the book could not be opened", read after
     * a refusal that failed as if the book were safely closed, while the heir's wait was still running.
     */
    private fun <T> act(work: suspend () -> T, failed: Int = R.string.waris_action_failed, done: (T) -> Unit) {
        // Still at the last thing asked: said, not a tap that does nothing.
        if (busy) { Toast.makeText(this, R.string.waris_working, Toast.LENGTH_SHORT).show(); return }
        busy = true
        Toast.makeText(this, R.string.waris_working, Toast.LENGTH_SHORT).show()
        val going = AppScope.async { runCatching { work() } }
        // The phone turned while "Refuse" is on its way: this screen is gone when the answer comes, and a failure was told to
        // nobody (24 Dec 2026, BC-3497). It is kept for the screen that took its place.
        AppScope.launch(Dispatchers.Main) {
            val r = going.await()
            if (isDestroyed && isChangingConfigurations) untold.value = r.exceptionOrNull()?.let { getString(failed) }
                ?: (r.getOrNull() as? Waris.Result.Failed)?.let { whyWords(it.why, failed) } ?: ""
        }
        lifecycleScope.launch {
            val result = going.await()
            busy = false
            if (isFinishing || isDestroyed) return@launch
            result.onSuccess(done).onFailure {
                android.util.Log.e("Waris", "failed", it)
                tell(getString(failed))
            }
            render()
        }
    }

    private fun tell(message: String) {
        MaterialAlertDialogBuilder(this).setMessage(message).setPositiveButton(R.string.ok, null).show()
    }

    private fun say(r: Waris.Result, ok: String, failed: Int = R.string.waris_action_failed) = tell(
        when (r) {
            is Waris.Result.Done -> if (r.partly) ok + "\n\n" + getString(R.string.waris_partly) else ok
            is Waris.Result.Failed -> whyWords(r.why, failed)
        }
    )

    /** The relays' own reason in words; for a refusal that did not go through, first that it did not. */
    private fun whyWords(why: Waris.Why, failed: Int): String {
        val reason = whyWord(why) ?: return getString(failed)
        return if (failed == R.string.waris_refuse_failed) getString(failed) + "\n\n" + getString(reason) else getString(reason)
    }

    private fun whyWord(why: Waris.Why): Int? = com.innovation313.roshankhata.ui.WarisWords.why(why)

    private fun confirm(title: String?, body: String, yes: String, go: () -> Unit) {
        MaterialAlertDialogBuilder(this).apply { title?.let { setTitle(it) } }
            .setMessage(body)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(yes) { _, _ -> go() }
            .show()
    }

    private fun scan(then: (String?) -> Unit) {
        val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).enableAutoZoom().build()
        GmsBarcodeScanning.getClient(this, options).startScan()
            .addOnSuccessListener { then(it.rawValue) }
            .addOnFailureListener { Toast.makeText(this, R.string.qr_scan_failed, Toast.LENGTH_LONG).show() }
    }

    /**
     * A code full screen, bright, with its steps and (when given) one main button. The picture is drawn off the main
     * thread (the ANR audit of 2 Dec 2026, L5: 810,000 pixels set one by one); only the code asked for last is shown,
     * and nothing once the screen is gone ([codeJob]).
     */
    private fun showCode(title: String, steps: String, payload: String, mainLabel: String?, onMain: (() -> Unit)?) {
        codeDialog?.dismiss()
        codeJob?.cancel()
        codeJob = lifecycleScope.launch {
            val picture = QrImage.make(payload, 900)
            if (isFinishing || isDestroyed) return@launch
            showCodeDialog(title, steps, picture, mainLabel, onMain)
        }
    }

    private fun showCodeDialog(title: String, steps: String, picture: Bitmap, mainLabel: String?, onMain: (() -> Unit)?) {
        codeDialog?.dismiss()
        val d = AppCompatDialog(this, R.style.Theme_RoshanKhata)
        val v = LayoutInflater.from(this).inflate(R.layout.dialog_waris_qr, null)
        v.findViewById<TextView>(R.id.tvQrTitle).text = title
        v.findViewById<TextView>(R.id.tvQrSteps).text = steps
        v.findViewById<ImageView>(R.id.ivQrCode).apply {
            setImageBitmap(picture)
            // The whole code in sight on a tablet or a phone on its side (RK-188): as wide as the page it was taller
            // than the screen, and a code half shown cannot be scanned.
            val screen = resources.displayMetrics
            val side = minOf(screen.widthPixels - (40 * screen.density).toInt(), (screen.heightPixels * QR_SHARE).toInt())
            layoutParams = layoutParams.apply { width = side; height = side }
        }
        // Drawn behind the bars (Android 15+), the title sat under the clock: their room goes on the page's own padding.
        val page = v.findViewById<View>(R.id.warisQrPage)
        val base = intArrayOf(page.paddingLeft, page.paddingTop, page.paddingRight, page.paddingBottom)
        ViewCompat.setOnApplyWindowInsetsListener(page) { p, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            p.setPadding(base[0] + bars.left, base[1] + bars.top, base[2] + bars.right, base[3] + bars.bottom)
            insets
        }
        v.findViewById<MaterialButton>(R.id.btnQrMain).apply {
            if (mainLabel == null) visibility = View.GONE
            else { text = mainLabel; setOnClickListener { onMain?.invoke() } }
        }
        v.findViewById<View>(R.id.btnQrClose).setOnClickListener { d.dismiss() }
        TextFit.relax(v)
        d.setContentView(v)
        d.window?.apply {
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            // A code on a dim screen does not scan.
            attributes = attributes.apply { screenBrightness = 1f }
        }
        d.setOnDismissListener { if (codeDialog === d) codeDialog = null }
        codeDialog = d
        d.show()
    }

    // ------------------------------------------------------------------ the owner's part

    private fun askTurnOn() = confirm(getString(R.string.waris_title), getString(R.string.waris_turn_on_body), getString(R.string.waris_turn_on)) {
        act({ WarisAndroid.owner(applicationContext).enable() }) { r ->
            if (r is Waris.Result.Done) {
                // An heir's request is told by a notification: on Android 13+ only with the app's permission (W6).
                askNotifications()
                if (r.partly) tell(getString(R.string.waris_partly))
            } else say(r, "")
        }
    }

    private fun askNotifications() {
        com.innovation313.roshankhata.ui.PermissionAsk.ask(this, android.Manifest.permission.POST_NOTIFICATIONS) { }
    }

    private fun addHeir() {
        lifecycleScope.launch {
            val count = withContext(Dispatchers.IO) { runCatching { WarisAndroid.owner(applicationContext).heirs().size }.getOrDefault(0) }
            if (count >= Waris.MAX_HEIRS) { tell(Digits.string(resources, R.string.waris_max_heirs, Waris.MAX_HEIRS)); return@launch }
            val box = FormBox.style(EditText(this@WarisActivity).apply {
                hint = getString(R.string.waris_heir_name)
                inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS
                maxLines = 1
            })
            val body = FormBox.column(this@WarisActivity, box)
            TextFit.relax(body)
            val dialog = MaterialAlertDialogBuilder(this@WarisActivity)
                .setTitle(R.string.waris_add_heir)
                .setView(body)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.ok, null)
                .show()
            // Wired after show(): a blank name closed the box as if the heir had been added (RK-201).
            dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                val name = box.text.toString().trim()
                if (name.isEmpty()) {
                    box.error = getString(R.string.waris_heir_name)
                    box.requestFocus()
                } else {
                    dialog.dismiss()
                    pickWait(name)
                }
            }
        }
    }

    private fun pickWait(name: String) {
        val choices = Waris.WAITS.map { w ->
            ChoiceSheet.date(days(w), if (w == Waris.DEFAULT_WAIT) getString(R.string.waris_recommended) else null)
        }
        ChoiceSheet.show(
            this, getString(R.string.waris_wait_title), choices, Waris.WAITS.indexOf(Waris.DEFAULT_WAIT),
            message = getString(R.string.waris_wait_help)
        ) { which ->
            val shop = WarisAndroid.shopName(this)
            act({ WarisAndroid.owner(applicationContext).startHeir(name, Waris.WAITS[which], shop) }) { made ->
                made?.let { (h, _) -> showOwnerCode(h) } ?: tell(Digits.string(resources, R.string.waris_max_heirs, Waris.MAX_HEIRS))
            }
        }
    }

    /** QR1 for an heir not yet linked, with the plain steps and the button that scans their code back. */
    private fun showOwnerCode(h: Waris.HeirEntry) {
        lifecycleScope.launch {
            val code = withContext(Dispatchers.IO) {
                runCatching { WarisAndroid.owner(applicationContext).ownerCodeOf(h.hid, WarisAndroid.shopName(applicationContext)) }.getOrNull()
            }
            if (isFinishing || isDestroyed) return@launch
            if (code == null) { tell(getString(R.string.waris_code_unreadable)); return@launch }
            val name = Format.isolate(h.name)
            showCode(
                getString(R.string.waris_show_code_title, name),
                getString(R.string.waris_show_code_steps, name, getString(R.string.app_name), getString(R.string.waris_title)),
                code, getString(R.string.waris_scan_heir, name)
            ) { scan { raw -> finishHeir(h, raw) } }
        }
    }

    private fun finishHeir(h: Waris.HeirEntry, raw: String?) {
        if (WarisCryptoCheck.isHeirCode(raw) == false) { tell(getString(R.string.waris_code_wrong)); return }
        val app = applicationContext
        act({ WarisAndroid.owner(app).finishHeir(h.hid, raw, WarisAndroid.book(app)) }) { r ->
            if (r is Waris.Result.Done) {
                codeDialog?.dismiss()
                say(r, getString(R.string.waris_heir_added, Format.isolate(h.name)))
            } else say(r, "")
        }
    }

    /**
     * "This phone looks after my heirs" (the owner's answer, 22 Dec 2026): who may still ask for the book, each with a
     * tick, read from the relays first. One no relay holds any more was removed after this copy was made: no tick.
     */
    private fun askTakeOver() {
        val app = applicationContext
        var left = false
        // Answered "No, my other phone" before: read again for this question, and as it was if it is not answered.
        fun asItWas() { if (left) AppScope.launch(Dispatchers.IO) { runCatching { WarisAndroid.owner(app).leaveToOther() } } }
        act({
            val owner = WarisAndroid.owner(app)
            left = owner.asking()?.left == true
            owner.lookAgain()
            WarisAndroid.checkIfDue(app, force = true)
            Triple(owner.heirs(), owner.views(), owner.asking())
        }) { (heirs, views, ask) ->
            if (ask == null) return@act
            val dp = resources.displayMetrics.density
            val body = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                val side = (22 * dp).toInt()
                setPadding(side, (8 * dp).toInt(), side, (8 * dp).toInt())
            }
            val boxes = heirs.map { h ->
                android.widget.CheckBox(this).apply {
                    text = Format.name(h.name)
                    isChecked = h.linked && views[h.hid]?.onRelays != 0
                    minHeight = (48 * dp).toInt()
                    setTextColor(ContextCompat.getColor(this@WarisActivity, R.color.ink))
                }.also { body.addView(it) }
            }
            val help = listOfNotNull(
                getString(R.string.waris_take_over_help),
                ask.strangers.size.takeIf { it > 0 }?.let { Digits.string(resources, R.string.waris_strangers, it) }
            ).joinToString("\n\n")
            body.addView(TextView(this).apply {
                text = help
                textAlignment = View.TEXT_ALIGNMENT_VIEW_START
                setTextColor(ContextCompat.getColor(this@WarisActivity, R.color.text_muted))
                setPadding(0, (10 * dp).toInt(), 0, 0)
            })
            val scroll = android.widget.ScrollView(this).apply { addView(body) }
            TextFit.relax(scroll)
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.waris_take_over_title)
                .setView(scroll)
                .setNegativeButton(R.string.cancel) { _, _ -> asItWas() }
                .setOnCancelListener { asItWas() }
                .setPositiveButton(R.string.waris_take_over) { _, _ ->
                    val keep = heirs.filterIndexed { i, _ -> boxes[i].isChecked }.map { it.hid }.toSet()
                    act({ WarisAndroid.owner(app).takeOver(keep, WarisAndroid.book(app)) }) { r ->
                        if (r is Waris.Result.Done) askNotifications()
                        say(r, getString(R.string.waris_took_over))
                    }
                }
                .show()
        }
    }

    private fun leaveToOther() {
        val app = applicationContext
        act({ WarisAndroid.owner(app).leaveToOther() }) { tell(getString(R.string.waris_left)) }
    }

    private fun updateCopy() {
        val app = applicationContext
        act({ WarisAndroid.owner(app).snapshot(WarisAndroid.book(app), force = true) }) { r -> say(r, getString(R.string.waris_copy_sent)) }
    }

    /** [asked]: a request of theirs is open (or allowed) now, so a removal that failed leaves it open. */
    private fun askRemove(h: Waris.HeirEntry, asked: Boolean) = confirm(
        getString(R.string.waris_remove_heir), getString(R.string.waris_remove_heir_body, Format.isolate(h.name)), getString(R.string.waris_remove_heir)
    ) {
        val app = applicationContext
        val failed = if (asked) R.string.waris_refuse_failed else R.string.waris_action_failed
        act({ WarisAndroid.owner(app).removeHeir(h.hid, WarisAndroid.book(app)) }, failed) { r -> if (r is Waris.Result.Failed) say(r, "", failed) }
    }

    private fun refuse(h: Waris.HeirEntry) {
        act({ WarisAndroid.refuse(applicationContext, h.hid) }, R.string.waris_refuse_failed) { r ->
            // Not on every relay yet: said as such; the app keeps asking them in the background (W6).
            if (r is Waris.Result.Done && r.partly) tell(getString(R.string.waris_refusal_partial))
            else say(r, getString(R.string.waris_refused), R.string.waris_refuse_failed)
        }
    }

    private fun askAllow(h: Waris.HeirEntry) = confirm(
        getString(R.string.waris_allow_now), getString(R.string.waris_allow_body, Format.isolate(h.name)), getString(R.string.waris_allow_now)
    ) {
        act({ WarisAndroid.owner(applicationContext).allow(h.hid) }) { r -> say(r, getString(R.string.waris_allowed)) }
    }

    private fun askTurnOff() = confirm(getString(R.string.waris_turn_off), getString(R.string.waris_turn_off_body), getString(R.string.waris_turn_off)) {
        act({
            WarisAndroid.owner(applicationContext).turnOff().also {
                val sql = com.innovation313.roshankhata.data.KhataDatabase.get(applicationContext).syncSql()
                val live = runCatching { com.innovation313.roshankhata.data.LiveCloud.allowed(sql) }.getOrDefault(true)
                runCatching { com.innovation313.roshankhata.data.PushWake.forHeirs(applicationContext, on = false, liveHere = live) }
            }
        }) { r ->
            if (r is Waris.Result.Done && r.partly) tell(getString(R.string.waris_partly))
            else if (r is Waris.Result.Failed) say(r, "")
        }
    }

    // ------------------------------------------------------------------ the heir's part

    private fun takeOwnerCode(raw: String?) {
        act({ WarisAndroid.heir(applicationContext).take(raw) }) { taken ->
            when {
                taken == null -> tell(getString(R.string.waris_not_code))
                taken.second == null -> tell(getString(R.string.waris_card_read, Format.isolate(taken.first.shop)))
                else -> showHeirCode(taken.first, taken.second)
            }
        }
    }

    private fun showHeirCode(l: Waris.Link, code: String? = null) {
        if (code != null) { showHeirCodeOf(l, code); return }
        // The book is opened for the code (KhataDatabase.get, which waits while a restore holds it): off the main thread too.
        lifecycleScope.launch {
            val qr = withContext(Dispatchers.IO) { runCatching { WarisAndroid.heir(applicationContext).heirCode(l) }.getOrNull() }
            if (isFinishing || isDestroyed) return@launch
            if (qr == null) { tell(getString(R.string.waris_code_unreadable)); return@launch }
            showHeirCodeOf(l, qr)
        }
    }

    private fun showHeirCodeOf(l: Waris.Link, qr: String) =
        showCode(getString(R.string.waris_my_code_title), getString(R.string.waris_my_code_steps, Format.isolate(l.shop)), qr, null, null)

    private fun askAsk(l: Waris.Link) = confirm(
        getString(R.string.waris_ask), getString(R.string.waris_ask_body, Format.isolate(l.shop)), getString(R.string.waris_ask)
    ) {
        act({ WarisAndroid.heir(applicationContext).ask(l).second }) { r ->
            // `at` comes from :shared — no smart cast across modules, so it is read once into a local.
            val retryAt = (r as? Waris.Result.Failed)?.takeIf { it.why == Waris.Why.WAIT }?.at
            if (retryAt != null) tell(getString(R.string.waris_link_refused, Format.dateTime(retryAt)))
            else say(r, getString(R.string.waris_asked_sent))
        }
    }

    private fun askOpen(l: Waris.Link) = confirm(
        getString(R.string.waris_open), getString(R.string.waris_open_body, Format.isolate(l.shop), getString(R.string.viewer_menu)), getString(R.string.waris_open)
    ) {
        act({ WarisAndroid.openHeirCopy(this, l) }, R.string.waris_open_failed) { r ->
            when (r) {
                is WarisAndroid.HeirCopy.NotOpened -> tell(whyWords(r.failed.why, R.string.waris_open_failed))
                is WarisAndroid.HeirCopy.Loaded -> when (r.outcome) {
                    is ViewerSync.Outcome.Loaded, is ViewerSync.Outcome.LoadedWithoutPhotos ->
                        // The open book changed: every screen goes, and the app starts again through the gate (App Lock).
                        startActivity(Intent(this, GateActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
                    else -> tell(getString(R.string.waris_open_failed))
                }
            }
        }
    }

    private fun askForget(l: Waris.Link) = confirm(
        getString(R.string.waris_forget), getString(R.string.waris_forget_body, Format.isolate(l.shop)), getString(R.string.waris_forget)
    ) {
        act({ WarisAndroid.heir(applicationContext).forget(l) }) { }
    }

    /**
     * The Waris card: what it is said first, in the words printed on it (W7: the card holds the heir's keys, so
     * whoever holds it, or a photo of it, can ask in the heir's name and open the book if the owner does not refuse
     * in time), then the picture.
     */
    private fun saveCard(l: Waris.Link) = confirm(
        getString(R.string.waris_save_card),
        getString(R.string.waris_card_steps, getString(R.string.app_name), getString(R.string.waris_title)),
        getString(R.string.waris_save_card)
    ) { shareCardOf(l) }

    /**
     * The Waris card as a picture: its heading, the card's code and the short steps, black on white for print.
     * Shared through the cache's receipts/ folder (declared in file_paths.xml), and deleted as soon as the share
     * comes back ([shareCard]) or, failing that, when this screen next opens.
     */
    private fun shareCardOf(l: Waris.Link) {
        lifecycleScope.launch {
            val file = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = WarisAndroid.heir(applicationContext).card(l)
                    val w = 1080
                    val qr = QrImage.of(payload, 900)
                    val heading = getString(R.string.waris_card_heading, l.shop)
                    val steps = getString(R.string.waris_card_steps, getString(R.string.app_name), getString(R.string.waris_title))
                    val headPaint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 54f; isFakeBoldText = true }
                    val bodyPaint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 38f }
                    fun layout(text: String, p: TextPaint) =
                        StaticLayout.Builder.obtain(text, 0, text.length, p, w - 120).setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
                    val head = layout(heading, headPaint)
                    val body = layout(steps, bodyPaint)
                    val h = 60 + head.height + 40 + qr.height + 40 + body.height + 60
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    val c = Canvas(bmp)
                    c.drawColor(Color.WHITE)
                    c.save(); c.translate(60f, 60f); head.draw(c); c.restore()
                    c.drawBitmap(qr, ((w - qr.width) / 2).toFloat(), (60 + head.height + 40).toFloat(), null)
                    c.save(); c.translate(60f, (60 + head.height + 40 + qr.height + 40).toFloat()); body.draw(c); c.restore()
                    val f = cardFile().apply { parentFile?.mkdirs() }
                    java.io.FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    f
                }.getOrNull()
            }
            if (file == null || isFinishing || isDestroyed) {
                if (file == null) Toast.makeText(this@WarisActivity, R.string.share_failed, Toast.LENGTH_SHORT).show()
                else withContext(Dispatchers.IO) { runCatching { file.delete() } }
                return@launch
            }
            val uri = FileProvider.getUriForFile(this@WarisActivity, "$packageName.fileprovider", file)
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            shareCard.launch(Intent.createChooser(share, getString(R.string.waris_save_card)))
        }
    }

    private companion object {
        /** What an action came to while this screen was being turned: a failure's words, or "" for one that went well. */
        val untold = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
        /** The card's picture in the cache's receipts/ folder; never left there (W7). */
        const val CARD_FILE = "waris_card.png"
        /** A code's tallest, as a share of the screen's height. */
        const val QR_SHARE = 0.6f
    }
}

/** A scanned text that is plainly not an heir's code is said at once, without a trip to the relays. */
private object WarisCryptoCheck {
    fun isHeirCode(raw: String?): Boolean? = raw?.trim()?.startsWith(com.innovation313.roshankhata.data.WarisCrypto.PREFIX_HEIR)
}
