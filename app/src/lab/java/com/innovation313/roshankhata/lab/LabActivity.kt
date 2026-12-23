package com.innovation313.roshankhata.lab

import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.innovation313.modeltest.KnownFiles
import com.innovation313.roshankhata.BaseActivity
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.HudhudLabList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Khata Lab's one page of its own: the model file, its settings, the invented book, and the list of what was asked. ONLY in the lab build. */
class LabActivity : BaseActivity() {
    private lateinit var state: TextView
    private lateinit var mind: CheckBox
    private lateinit var file: TextView
    private lateinit var others: LinearLayout
    private lateinit var pick: Button
    private lateinit var retry: Button
    private lateinit var threads: Button
    private lateinit var limit: Button
    private lateinit var listHead: TextView
    private lateinit var list: TextView
    private lateinit var copy: Button
    private lateinit var clear: Button

    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        LabReader.take(this, uri)
        show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setTitle(R.string.lab_title)
        val pad = (16 * resources.displayMetrics.density).toInt()
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(pad, pad, pad, pad) }
        fun words(sp: Float) = TextView(this).apply { textSize = sp; setPadding(0, 0, 0, pad / 2); column.addView(this) }
        fun button(text: Int, tap: () -> Unit) = Button(this).apply { setText(text); isAllCaps = false; minHeight = pad * 3; setOnClickListener { tap() }; column.addView(this) }
        words(20f).setText(R.string.lab_title)
        words(14f).setText(R.string.lab_intro)
        words(16f).setText(R.string.lab_pack)
        for (part in LabPack.values()) CheckBox(this).apply {
            setText(part.title)
            isEnabled = false
            column.addView(this)
            if (part == LabPack.MIND) mind = this
        }
        state = words(16f)
        pick = button(R.string.lab_pick) { runCatching { picker.launch(arrayOf("*/*")) } }
        retry = button(R.string.lab_retry) { LabReader.reload(this) }
        file = words(12f).apply { setTextIsSelectable(true) }
        others = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; column.addView(this) }
        threads = button(R.string.lab_threads) { LabReader.nextThreads(this); show() }
        limit = button(R.string.lab_limit) { LabReader.nextLimit(this); show() }
        button(R.string.lab_sample) { sample() }
        listHead = words(16f)
        copy = button(R.string.lab_copy) { copyList() }
        clear = button(R.string.lab_clear) {
            AlertDialog.Builder(this).setMessage(R.string.lab_clear_ask).setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.lab_clear) { _, _ -> lifecycleScope.launch { withContext(Dispatchers.IO) { LabLog.clear(this@LabActivity) }; readList() } }.show()
        }
        list = words(13f)
        val scroll = ScrollView(this).apply { addView(column) }
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { v, i ->
            val b = i.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(b.left, b.top, b.right, b.bottom)
            i
        }
        setContentView(scroll)
        LabReader.pageListener = { if (!isDestroyed) show() }
        // The page may be opened by itself: the model is loaded here too, so the owner sees it get ready.
        LabReader.wake(this)
        show()
        readList()
    }

    private fun show() {
        state.text = LabReader.state.text.ifEmpty { getString(if (LabReader.hasFile(this)) R.string.lab_s_away else R.string.lab_s_none) }
        pick.setText(if (LabReader.hasFile(this)) R.string.lab_pick_other else R.string.lab_pick)
        retry.isEnabled = LabReader.hasFile(this)
        val files = LabReader.files(this)
        mind.isChecked = files.isNotEmpty()
        file.text = files.firstOrNull()?.let { f ->
            "${f.name}\n${f.bytes} bytes\nSHA-256 ${f.sha}\n" + (KnownFiles.nameOf(f.sha)?.let { getString(R.string.lab_known, it) } ?: getString(R.string.lab_unknown)) +
                if (f.known.big) "\n" + getString(R.string.lab_big, LabReader.limitS(this)) else ""
        }.orEmpty()
        // The other files picked before: one tap to change over and compare.
        others.removeAllViews()
        for (f in files.drop(1)) others.addView(Button(this).apply {
            text = getString(R.string.lab_use, f.known.title)
            isAllCaps = false
            setOnClickListener { LabReader.use(this@LabActivity, f.sha); this@LabActivity.show() }
        })
        threads.text = getString(R.string.lab_threads, LabReader.threads(this))
        limit.text = getString(R.string.lab_limit, LabReader.limitS(this))
    }

    private fun readList() {
        lifecycleScope.launch {
            val rows = withContext(Dispatchers.IO) { LabLog.rows(this@LabActivity) }
            listHead.text = getString(R.string.lab_list, rows.size, HudhudLabList.count(rows, "RIGHT"), HudhudLabList.count(rows, "WRONG"))
            list.text = rows.takeLast(50).reversed().joinToString("\n\n") { r -> r.split('\t').let { "${it.getOrNull(2)}\nHudhud: ${it.getOrNull(3)} / ${it.getOrNull(4)}: ${it.getOrNull(5)} / ${it.getOrNull(6)} s / ${it.getOrNull(8)}" } }
            copy.isEnabled = rows.isNotEmpty()
            clear.isEnabled = rows.isNotEmpty()
        }
    }

    private fun copyList() {
        lifecycleScope.launch {
            val text = withContext(Dispatchers.IO) { HudhudLabList.text(LabLog.rows(this@LabActivity)) }
            getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("lab", text))
            Toast.makeText(this@LabActivity, R.string.lab_copied, Toast.LENGTH_LONG).show()
        }
    }

    private fun sample() {
        lifecycleScope.launch {
            val done = withContext(Dispatchers.IO) { LabBook.fill(this@LabActivity) }
            Toast.makeText(this@LabActivity, if (done == null) getString(R.string.lab_sample_full) else getString(R.string.lab_sample_done, done.first, done.second), Toast.LENGTH_LONG).show()
        }
    }

    override fun onDestroy() {
        LabReader.pageListener = null
        super.onDestroy()
    }
}
