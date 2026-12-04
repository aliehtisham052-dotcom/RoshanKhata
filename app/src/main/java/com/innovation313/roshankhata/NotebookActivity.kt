package com.innovation313.roshankhata

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.Toolbar
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.innovation313.roshankhata.data.Access
import com.innovation313.roshankhata.data.HudhudNotebook
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.Note
import com.innovation313.roshankhata.data.NoteKind
import com.innovation313.roshankhata.data.NotebookStore
import com.innovation313.roshankhata.data.ViewerMode
import com.innovation313.roshankhata.data.get
import com.innovation313.roshankhata.ui.AccessUi
import com.innovation313.roshankhata.ui.ScreenInsets
import com.innovation313.roshankhata.ui.TextFit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The shop's notebook for Hudhud (D75 part 2, 4 Dec 2026): the owner's own short notes, a word he means, how he is addressed,
 * how he likes a thing said, a fact about the shop. The rules are [HudhudNotebook]'s and the keeping is [NotebookStore]'s; this
 * screen only lists them and saves a note when the owner taps Save, never on its own.
 *
 * The owner's alone: a cashier or a manager meets the owner's PIN first (SETTINGS is owner-only, Access.OWNER_ONLY), the way
 * BaseActivity's gate hides a settings screen; a read-only helper's phone does not open it. The notes are read and written off
 * the main thread. An open dialog (its text, kind and which note) and a delete question come back after a rotation.
 */
class NotebookActivity : BaseActivity() {

    private var notes: List<Note> = emptyList()
    private var loaded = false

    /** The note the open editor is for: [NEW] for a new one, [NONE] when no editor is open. */
    private var editingId = NONE
    private var editor: AlertDialog? = null
    private var editorText: EditText? = null
    private var editorKinds: ChipGroup? = null
    private var saving = false

    /** The note the open delete question is for, or [NONE]. */
    private var confirmId = NONE
    private var confirm: AlertDialog? = null

    /** What a rebuilt screen must open again once the notes are read. */
    private var restoreState: Bundle? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (isFinishing) return
        // A helper's read-only phone keeps no notebook of the owner's.
        if (ViewerMode.isOn(this)) {
            Toast.makeText(this, R.string.viewer_refused, Toast.LENGTH_LONG).show()
            finish()
            return
        }
        setContentView(R.layout.activity_notebook)
        ScreenInsets.on(this)

        setSupportActionBar(findViewById<Toolbar>(R.id.notebookToolbar))
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        restoreState = savedInstanceState
        findViewById<View>(R.id.btnNotebookAdd).setOnClickListener {
            if (loaded && editor == null) openEditor(NEW, "", NoteKind.WORD)
        }
        reload()
    }

    /**
     * Owner only (SETTINGS, which only the owner may allow): mirrors AccessUi.gateScreen, which this screen is not listed in.
     * The screen stays hidden until the owner's PIN is given and closes if it is not; the book is reached off the main thread.
     */
    override fun onPostCreate(savedInstanceState: Bundle?) {
        super.onPostCreate(savedInstanceState)
        if (isFinishing) return
        val p = Access.Permission.SETTINGS
        if (Access.locked || Access.can(p)) return
        val content = findViewById<View>(android.R.id.content) ?: return
        content.visibility = View.INVISIBLE
        val app = applicationContext
        lifecycleScope.launch {
            val dao = withContext(Dispatchers.IO) { KhataDatabase.get(app).khataDao() }
            if (isFinishing || isDestroyed) return@launch
            AccessUi.allowed(this@NotebookActivity, dao, p, AccessUi.what(this@NotebookActivity, p), cancelled = { finish() }) {
                content.visibility = View.VISIBLE
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // Rebuilt twice before the notes were read: what the first rebuild was to open is carried on.
        restoreState?.let { old ->
            if (old.containsKey(KEY_EDIT_ID)) {
                outState.putLong(KEY_EDIT_ID, old.getLong(KEY_EDIT_ID, NONE))
                outState.putString(KEY_EDIT_TEXT, old.getString(KEY_EDIT_TEXT))
                outState.putString(KEY_EDIT_KIND, old.getString(KEY_EDIT_KIND))
            }
            if (old.containsKey(KEY_CONFIRM_ID)) outState.putLong(KEY_CONFIRM_ID, old.getLong(KEY_CONFIRM_ID, NONE))
        }
        if (editor != null && editingId != NONE) {
            outState.putLong(KEY_EDIT_ID, editingId)
            outState.putString(KEY_EDIT_TEXT, editorText?.text?.toString().orEmpty())
            outState.putString(KEY_EDIT_KIND, chosenKind().name)
        }
        if (confirm != null && confirmId != NONE) outState.putLong(KEY_CONFIRM_ID, confirmId)
    }

    override fun onDestroy() {
        editor?.setOnDismissListener(null)
        editor?.dismiss()
        confirm?.setOnDismissListener(null)
        confirm?.dismiss()
        editor = null
        confirm = null
        super.onDestroy()
    }

    /** Reads the open shop's notes off the main thread and draws them; a rebuilt screen's dialog comes back after the first read. */
    private fun reload() {
        val app = applicationContext
        lifecycleScope.launch {
            val read = withContext(Dispatchers.IO) { NotebookStore.all(app) }
            if (isFinishing || isDestroyed) return@launch
            notes = read
            loaded = true
            render()
            restoreDialogs()
        }
    }

    private fun restoreDialogs() {
        val state = restoreState ?: return
        restoreState = null
        val editId = state.getLong(KEY_EDIT_ID, NONE)
        if (editId != NONE) {
            val kind = NoteKind.values().firstOrNull { it.name == state.getString(KEY_EDIT_KIND) } ?: NoteKind.WORD
            // A note gone meanwhile (another shop opened, a restore) is not brought back as an editor for nothing.
            if (editId == NEW || notes.any { it.id == editId }) openEditor(editId, state.getString(KEY_EDIT_TEXT).orEmpty(), kind)
        }
        val askId = state.getLong(KEY_CONFIRM_ID, NONE)
        if (askId != NONE && notes.any { it.id == askId }) askDelete(askId)
    }

    private fun render() {
        val list = findViewById<LinearLayout>(R.id.notebookList)
        list.removeAllViews()
        findViewById<TextView>(R.id.tvNotebookEmpty).visibility = if (notes.isEmpty()) View.VISIBLE else View.GONE
        // Digits 0-9 in every language (the app's rule): Int.toString, never a localised format.
        findViewById<TextView>(R.id.tvNotebookCount).text =
            getString(R.string.notebook_count, notes.size.toString(), HudhudNotebook.MAX_NOTES.toString())
        // Grouped by kind in the order of NoteKind, each kind's notes in the order they were saved (a stable sort).
        for (note in notes.sortedBy { it.kind.ordinal }) {
            val row = layoutInflater.inflate(R.layout.item_note, list, false)
            row.findViewById<TextView>(R.id.tvNoteKind).setText(kindLabel(note.kind))
            row.findViewById<TextView>(R.id.tvNoteText).text = note.text
            row.setOnClickListener { if (editor == null) openEditor(note.id, note.text, note.kind) }
            list.addView(row)
        }
        TextFit.relax(list)
    }

    private fun kindLabel(kind: NoteKind): Int = when (kind) {
        NoteKind.WORD -> R.string.notebook_kind_word
        NoteKind.ADDRESS -> R.string.notebook_kind_address
        NoteKind.MANNER -> R.string.notebook_kind_manner
        NoteKind.FACT -> R.string.notebook_kind_fact
    }

    private fun chipFor(kind: NoteKind): Int = when (kind) {
        NoteKind.WORD -> R.id.chipNoteWord
        NoteKind.ADDRESS -> R.id.chipNoteAddress
        NoteKind.MANNER -> R.id.chipNoteManner
        NoteKind.FACT -> R.id.chipNoteFact
    }

    private fun chosenKind(): NoteKind = when (editorKinds?.checkedChipId) {
        R.id.chipNoteAddress -> NoteKind.ADDRESS
        R.id.chipNoteManner -> NoteKind.MANNER
        R.id.chipNoteFact -> NoteKind.FACT
        else -> NoteKind.WORD
    }

    /** The add/edit dialog; [id] is [NEW] for a new note. Save keeps the dialog open over a refused note and says why. */
    private fun openEditor(id: Long, text: String, kind: NoteKind) {
        val view = layoutInflater.inflate(R.layout.dialog_note_edit, null)
        val box = view.findViewById<EditText>(R.id.etNoteText)
        val counter = view.findViewById<TextView>(R.id.tvNoteCounter)
        val error = view.findViewById<TextView>(R.id.tvNoteError)
        val kinds = view.findViewById<ChipGroup>(R.id.cgNoteKind)
        kinds.check(chipFor(kind))
        box.setText(text)
        box.setSelection(box.text.length)

        fun showCount() {
            // Counted as the rule counts it: cleaned (spaces run together, ends trimmed), by characters, not UTF-16 units.
            val cleaned = HudhudNotebook.clean(box.text.toString())
            val n = cleaned.codePointCount(0, cleaned.length)
            counter.text = getString(R.string.notebook_counter, n.toString(), HudhudNotebook.MAX_CHARS.toString())
            counter.setTextColor(
                ContextCompat.getColor(this, if (n > HudhudNotebook.MAX_CHARS) R.color.red_gave_text else R.color.text_muted)
            )
        }
        showCount()
        box.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                showCount()
                error.visibility = View.GONE
            }
        })
        TextFit.relax(view)

        val builder = MaterialAlertDialogBuilder(this)
            .setTitle(if (id == NEW) R.string.notebook_add_title else R.string.notebook_edit_title)
            .setView(view)
            .setPositiveButton(R.string.save, null)
            .setNegativeButton(R.string.cancel, null)
        if (id != NEW) builder.setNeutralButton(R.string.delete, null)
        val dialog = builder.create()
        dialog.setOnDismissListener {
            if (editor === dialog) {
                editor = null
                editorText = null
                editorKinds = null
                editingId = NONE
            }
        }
        editingId = id
        editor = dialog
        editorText = box
        editorKinds = kinds
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setOnClickListener { save(dialog, id, box, error) }
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL)?.setOnClickListener { askDelete(id) }
    }

    private fun save(dialog: AlertDialog, id: Long, box: EditText, error: TextView) {
        if (saving) return
        // The owner's session may have ended while the dialog stood open (Access.expireIfIdle): nothing is written then.
        if (Access.locked) return
        saving = true
        val text = box.text.toString()
        val kind = chosenKind()
        val app = applicationContext
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                if (id == NEW) NotebookStore.add(app, kind, text) else NotebookStore.edit(app, id, text, kind = kind)
            }
            saving = false
            if (isFinishing || isDestroyed) return@launch
            val problem = problemText(result)
            if (problem == null) {
                Toast.makeText(this@NotebookActivity, R.string.notebook_saved, Toast.LENGTH_SHORT).show()
                dialog.dismiss()
                reload()
            } else if (result is HudhudNotebook.Result.Missing) {
                Toast.makeText(this@NotebookActivity, problem, Toast.LENGTH_LONG).show()
                dialog.dismiss()
                reload()
            } else {
                error.text = problem
                error.visibility = View.VISIBLE
            }
        }
    }

    /** A short reason for every refusal, null when the note was kept. */
    private fun problemText(result: HudhudNotebook.Result): String? = when (result) {
        is HudhudNotebook.Result.Added -> null
        is HudhudNotebook.Result.Edited -> null
        is HudhudNotebook.Result.Blank -> getString(R.string.notebook_err_blank)
        is HudhudNotebook.Result.TooLong -> getString(R.string.notebook_err_too_long, HudhudNotebook.MAX_CHARS.toString())
        is HudhudNotebook.Result.Full -> getString(R.string.notebook_err_full, HudhudNotebook.MAX_NOTES.toString())
        is HudhudNotebook.Result.Refused -> getString(R.string.notebook_err_refused)
        is HudhudNotebook.Result.Missing -> getString(R.string.notebook_err_missing)
        is HudhudNotebook.Result.Failed -> getString(R.string.notebook_err_failed)
    }

    /** Delete asks first; the note's own text is shown so the owner sees which one goes. */
    private fun askDelete(id: Long) {
        if (confirm != null) return
        val note = notes.firstOrNull { it.id == id } ?: return
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.notebook_delete_title)
            .setMessage(note.text)
            .setPositiveButton(R.string.delete) { _, _ -> delete(id) }
            .setNegativeButton(R.string.cancel, null)
            .create()
        dialog.setOnDismissListener {
            if (confirm === dialog) {
                confirm = null
                confirmId = NONE
            }
        }
        confirmId = id
        confirm = dialog
        dialog.show()
    }

    private fun delete(id: Long) {
        if (Access.locked) return
        val app = applicationContext
        lifecycleScope.launch {
            val gone = withContext(Dispatchers.IO) { NotebookStore.delete(app, id) }
            if (isFinishing || isDestroyed) return@launch
            Toast.makeText(
                this@NotebookActivity,
                if (gone) R.string.notebook_deleted else R.string.notebook_delete_failed,
                Toast.LENGTH_SHORT
            ).show()
            if (gone && editingId == id) editor?.dismiss()
            reload()
        }
    }

    private companion object {
        const val NONE = -1L
        const val NEW = 0L
        const val KEY_EDIT_ID = "notebook_edit_id"
        const val KEY_EDIT_TEXT = "notebook_edit_text"
        const val KEY_EDIT_KIND = "notebook_edit_kind"
        const val KEY_CONFIRM_ID = "notebook_confirm_id"
    }
}
