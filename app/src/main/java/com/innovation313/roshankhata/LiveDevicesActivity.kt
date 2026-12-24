package com.innovation313.roshankhata

import android.os.Bundle
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.text.BidiFormatter
import androidx.lifecycle.lifecycleScope
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.innovation313.roshankhata.data.Digits
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.LiveForget
import com.innovation313.roshankhata.data.LiveSync
import com.innovation313.roshankhata.data.SyncSql
import com.innovation313.roshankhata.data.get
import com.innovation313.roshankhata.data.string
import com.innovation313.roshankhata.data.syncSql
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.ScreenInsets
import com.innovation313.roshankhata.ui.TextFit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.innovation313.roshankhata.ui.wideDot

/**
 * The phone's side of the computer's Live sync window (23 Oct 2026): the
 * book's other devices, with when each was last heard and a Remove for one
 * that is gone for good (a lost phone, a sold computer), and the rows that
 * were changed on two devices at once — each field as it is now and as the
 * other version had it — to be read and cleared.
 *
 * Removing forgets the device on this phone only ([LiveForget]): its own
 * book stays as it is, and the other devices keep their own list.
 */
class LiveDevicesActivity : BaseActivity() {

    private lateinit var devices: LinearLayout
    private lateinit var conflicts: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_live_devices)
        ScreenInsets.on(this)
        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }
        devices = findViewById(R.id.devicesList)
        conflicts = findViewById(R.id.conflictsList)
        refresh()
    }

    private fun sql(): SyncSql = KhataDatabase.get(this).syncSql()

    private fun refresh() {
        lifecycleScope.launch {
            val read = withContext(Dispatchers.IO) {
                runCatching {
                    val s = sql()
                    knocks = com.innovation313.roshankhata.data.LiveCrew.knocks(s)
                    Triple(LiveSync.state(s), LiveSync.conflictViews(s), LiveSync.skewed(s))
                }.getOrNull()
            }
            if (isFinishing || isDestroyed) return@launch
            // A book that could not be read is not a book with live sync off (22 Dec 2026, P5-28).
            if (read == null) { showFailed(); return@launch }
            failedBox?.visibility = android.view.View.GONE
            showDevices(read.first, read.third)
            showConflicts(read.second, read.first.conflicts)
        }
    }

    /** Devices removed here that still send ([com.innovation313.roshankhata.data.LiveCrew.knocks]): nothing of theirs is taken, and the owner is told. */
    private var knocks: List<String> = emptyList()

    /** "Could not read your book" with Try again, in the list's own place; made the first time it is needed. */
    private var failedBox: LinearLayout? = null

    private fun showFailed() {
        devices.removeAllViews()
        conflicts.removeAllViews()
        for (id in listOf(R.id.tvDevicesEmpty, R.id.tvConflictsEmpty)) findViewById<TextView>(id).visibility = android.view.View.GONE
        findViewById<TextView>(R.id.tvConflictsHead).text = ""
        val box = failedBox ?: LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(line(getString(R.string.read_failed), ContextCompat.getColor(context, R.color.ink), 14f))
            addView(MaterialButton(context, null, com.google.android.material.R.attr.borderlessButtonStyle).apply {
                setText(R.string.try_again)
                isAllCaps = false
                setTextColor(ContextCompat.getColor(context, R.color.brand_green_text))
                minimumHeight = (48 * resources.displayMetrics.density).toInt()
                setOnClickListener { refresh() }
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            androidx.core.view.ViewCompat.setAccessibilityLiveRegion(this, androidx.core.view.ViewCompat.ACCESSIBILITY_LIVE_REGION_POLITE)
            val list = devices.parent as LinearLayout
            list.addView(this, list.indexOfChild(devices))
            failedBox = this
        }
        box.visibility = android.view.View.VISIBLE
    }

    /**
     * [skewed]: the devices whose last message this version refused over a version ([LiveSync.skewed], 24 Nov 2026, BC-259):
     * each is listed under its own name with which of the two devices to update, as the computer's window does — the
     * Backup card's one line can name only one device.
     */
    private fun showDevices(state: LiveSync.State, skewed: Map<String, String>) {
        devices.removeAllViews()
        if (state.on) for (name in knocks) devices.addView(
            line(getString(R.string.live_knock, BidiFormatter.getInstance().unicodeWrap(name.ifBlank { "—" })), ContextCompat.getColor(this, R.color.red_gave_text), 14f)
        )
        val peers = if (state.on) state.peers else emptyList()
        findViewById<TextView>(R.id.tvDevicesEmpty).apply {
            // Off: said as the Backup screen says it, not as "no device".
            setText(if (state.on) R.string.live_devices_none else R.string.live_status_off)
            visibility = if (peers.isEmpty()) android.view.View.VISIBLE else android.view.View.GONE
        }
        val bidi = BidiFormatter.getInstance()
        val inflater = LayoutInflater.from(this)
        for (p in peers) {
            val row = inflater.inflate(R.layout.item_live_device, devices, false)
            val name = p.name?.takeIf { it.isNotBlank() } ?: "—"
            row.findViewById<TextView>(R.id.tvDeviceName).text = name
            val seen = p.seen
                ?.let { getString(R.string.live_device_seen, bidi.unicodeWrap(Digits.toLatin(Format.dateTime(it)))) }
                ?: getString(R.string.live_device_never)
            val skewText = skewed[p.device]?.let {
                com.innovation313.roshankhata.data.LiveWhy.skewText(com.innovation313.roshankhata.data.AndroidWords(this), it, p.name)
            }
            row.findViewById<TextView>(R.id.tvDeviceSeen).apply {
                text = if (skewText == null) seen else seen + "\n" + skewText
                if (skewText != null) setTextColor(ContextCompat.getColor(this@LiveDevicesActivity, R.color.red_gave_text))
            }
            row.findViewById<MaterialButton>(R.id.btnDeviceRemove).setOnClickListener { confirmRemove(p.device, name) }
            TextFit.relax(row)
            devices.addView(row)
        }
    }

    private fun confirmRemove(device: String, name: String) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.live_remove)
            .setMessage(getString(R.string.live_remove_confirm_phone, BidiFormatter.getInstance().unicodeWrap(name)))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.live_remove) { _, _ ->
                lifecycleScope.launch {
                    val gone = withContext(Dispatchers.IO) { runCatching { LiveForget.device(sql(), device) }.isSuccess }
                    // Said when it is still there (22 Dec 2026, P5-22): the row only came back, without a word.
                    if (!gone && !isFinishing && !isDestroyed) Toast.makeText(this@LiveDevicesActivity, R.string.save_failed_not_saved, Toast.LENGTH_LONG).show()
                    refresh()
                }
            }
            .show()
    }

    /** [views] are the newest; [all] is how many there are (the list is read fifty at a time). */
    private fun showConflicts(views: List<LiveSync.ConflictView>, all: Int) {
        conflicts.removeAllViews()
        findViewById<TextView>(R.id.tvConflictsHead).text = Digits.string(resources, R.string.live_conflicts, all)
        findViewById<TextView>(R.id.tvConflictsEmpty).visibility =
            if (views.isEmpty()) android.view.View.VISIBLE else android.view.View.GONE
        val inflater = LayoutInflater.from(this)
        val muted = ContextCompat.getColor(this, R.color.text_muted)
        val ink = ContextCompat.getColor(this, R.color.ink)
        val saved = ContextCompat.getColor(this, R.color.red_gave_text)
        for (v in views) {
            val card = inflater.inflate(R.layout.item_live_conflict, conflicts, false)
            card.findViewById<TextView>(R.id.tvConflictTitle).text =
                com.innovation313.roshankhata.data.ConflictWords.table(com.innovation313.roshankhata.data.AndroidWords(this), v.table) wideDot Digits.toLatin(Format.dateTime(v.at))
            val fields = card.findViewById<LinearLayout>(R.id.conflictFields)
            // In the owner's words, not the book's column names and stored values (Marhala 4, part 10).
            val words = com.innovation313.roshankhata.data.AndroidWords(this)
            // Every one of them, the money first ([LiveSync.conflictViews]): the list was cut at eight and then cleared whole
            // (22 Dec 2026, P5-27).
            for ((field, now, other) in v.fields) {
                fields.addView(line(com.innovation313.roshankhata.data.ConflictWords.field(words, field), muted, 12f))
                fields.addView(line(getString(R.string.live_conflict_now, com.innovation313.roshankhata.data.ConflictWords.value(words, field, now) ?: "—"), ink, 14f))
                fields.addView(line(getString(R.string.live_conflict_saved, com.innovation313.roshankhata.data.ConflictWords.value(words, field, other) ?: "—"), saved, 14f))
            }
            card.findViewById<MaterialButton>(R.id.btnConflictClear).setOnClickListener {
                // A row that carries money, or an account kept back from a Delete forever, is asked about once.
                if (v.table !in LiveSync.MONEY_TABLES && v.fields.none { it.first == "problem" }) clear(v.id)
                else MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.live_conflict_clear)
                    .setMessage(R.string.conflict_clear_ask)
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.live_conflict_clear) { _, _ -> clear(v.id) }
                    .show()
            }
            TextFit.relax(card)
            conflicts.addView(card)
        }
    }

    /** One line of a conflict card, full width (a vertical LinearLayout's default params). */
    private fun line(text: String, color: Int, sp: Float) = TextView(this).apply {
        this.text = text
        setTextColor(color)
        textSize = sp
        setPadding(0, (2 * resources.displayMetrics.density).toInt(), 0, 0)
    }

    private fun clear(id: Long) {
        lifecycleScope.launch {
            val cleared = withContext(Dispatchers.IO) { runCatching { LiveSync.clearConflict(sql(), id) } }.isSuccess
            // The card came back without a word (R3b-38).
            if (!cleared && !isFinishing && !isDestroyed) android.widget.Toast.makeText(this@LiveDevicesActivity, R.string.save_failed_not_saved, android.widget.Toast.LENGTH_LONG).show()
            refresh()
        }
    }
}
