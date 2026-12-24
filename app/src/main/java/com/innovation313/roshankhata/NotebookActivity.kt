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
import com.innovation313.roshankhata.data.Alias
import com.innovation313.roshankhata.data.AliasBook
import com.innovation313.roshankhata.data.AliasKind
import com.innovation313.roshankhata.data.AliasPrefs
import com.innovation313.roshankhata.data.AliasStore
import com.innovation313.roshankhata.data.AndroidWords
import com.innovation313.roshankhata.data.Hudhud
import com.innovation313.roshankhata.data.HudhudAliasWords
import com.innovation313.roshankhata.data.HudhudNotebook
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.Note
import com.innovation313.roshankhata.data.NoteKind
import com.innovation313.roshankhata.data.NotebookStore
import com.innovation313.roshankhata.data.ViewerMode
import com.innovation313.roshankhata.data.get
import com.innovation313.roshankhata.ui.AccessUi
import com.innovation313.roshankhata.ui.FormGuard
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.ReadFailedRow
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
 *
 * Under the notes, the shop's own words (plan 15.5, P155-4, 14 Dec 2026): each word the owner confirmed for a customer, with
 * the row it stands for and whether it may be used now ([AliasBook.stateOf] against the open book); a tap deletes one, or
 * confirms again one that is due (M1-04), and Clear all forgets them all. Read and changed only off the main thread; a question
 * about a word is not brought back after a rotation (it is asked again by a tap).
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

    /** The shop's own words, each with whether it may be used now, and the open book they were checked against (read on IO). */
    private var words: AliasView = AliasView.NONE
    /** The words could not be read: said so with Try again, never "none yet". */
    private var wordsFailed = false
    private var notesFailed = false
    /** The question open about one word, or Clear all's. */
    private var aliasDialog: AlertDialog? = null
    private var aliasBusy = false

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

        setSupportActionBar(findViewById<Toolbar>(R.id.toolbar))
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        restoreState = savedInstanceState
        findViewById<View>(R.id.btnNotebookAdd).setOnClickListener {
            if (loaded && editor == null) openEditor(NEW, "", NoteKind.WORD)
        }
        findViewById<View>(R.id.btnAliasClear).setOnClickListener { if (loaded) askClearWords() }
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
        aliasDialog?.setOnDismissListener(null)
        aliasDialog?.dismiss()
        aliasDialog = null
        editor = null
        confirm = null
        super.onDestroy()
    }

    /** Reads the open shop's notes off the main thread and draws them; a rebuilt screen's dialog comes back after the first read. */
    private fun reload() {
        val app = applicationContext
        lifecycleScope.launch {
            val read = withContext(Dispatchers.IO) { NotebookStore.allOrNull(app) }
            val kept = readWords(app)
            if (isFinishing || isDestroyed) return@launch
            notesFailed = read == null
            notes = read.orEmpty()
            words = kept ?: AliasView.NONE
            wordsFailed = kept == null
            loaded = true
            render()
            renderWords()
            // A dialog a rebuilt screen is to bring back waits for notes that could be read.
            if (!notesFailed) restoreDialogs()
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
        findViewById<TextView>(R.id.tvNotebookEmpty).visibility = if (notes.isEmpty() && !notesFailed) View.VISIBLE else View.GONE
        findViewById<View>(R.id.tvNotebookCount).visibility = if (notesFailed) View.GONE else View.VISIBLE
        if (notesFailed) ReadFailedRow.add(list) { reload() }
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
        // A tap beside the note used to drop it (22 Dec 2026). Held against the note as it is kept, not as the box opened:
        // a screen turned mid-note opens the box with the typed words in it.
        val was = notes.firstOrNull { it.id == id }
        FormGuard.guard(this, dialog, typed = {
            box.text.toString() != was?.text.orEmpty() || (chosenKind() != (was?.kind ?: NoteKind.WORD))
        })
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

    /** The shop's own words as this screen shows them: each with its state, and the open book's names they were checked against. */
    private class AliasView(
        val rows: List<Pair<Alias, AliasBook.State>>, val names: List<Hudhud.Name>, val goods: List<Hudhud.Name>, val staff: List<Hudhud.Name>
    ) {
        /** The name the book writes for [a]'s row now, or null when the row is gone. */
        fun nameNow(a: Alias): String? = (if (a.kind == AliasKind.PARTY) names else goods).firstOrNull { it.id == a.targetId }?.name

        companion object { val NONE = AliasView(emptyList(), emptyList(), emptyList(), emptyList()) }
    }

    /**
     * The open shop's words and the book's names (customers, products by every name, active staff), read on IO the way the
     * assistant's sheet reads them, so a word's state here is the state it is used by. Null on a failed read.
     */
    private suspend fun readWords(app: android.content.Context): AliasView? = withContext(Dispatchers.IO) {
        runCatching {
            val dao = KhataDatabase.get(app).khataDao()
            val names = dao.partiesWithBalanceOnce().map { Hudhud.Name(it.id, it.name, it.phone) }
            val goods = dao.productsOnce().flatMap { p ->
                listOf(Hudhud.Name(p.id, p.name)) + com.innovation313.roshankhata.data.ProductFind.otherNamesOf(p.otherNames).map { Hudhud.Name(p.id, it) }
            }
            val staff = dao.staffCardsOnce().filter { it.isActive }.map { Hudhud.Name(it.id, it.name) }
            val now = System.currentTimeMillis()
            AliasView(AliasPrefs.store(app).all().map { it to AliasBook.stateOf(it, now, names, goods) }, names, goods, staff)
        }.getOrNull()
    }

    private fun renderWords() {
        val list = findViewById<LinearLayout>(R.id.aliasList)
        list.removeAllViews()
        val rows = words.rows
        findViewById<TextView>(R.id.tvAliasEmpty).visibility = if (rows.isEmpty() && !wordsFailed) View.VISIBLE else View.GONE
        findViewById<View>(R.id.tvAliasCount).visibility = if (wordsFailed) View.GONE else View.VISIBLE
        if (wordsFailed) ReadFailedRow.add(list) { reload() }
        findViewById<View>(R.id.btnAliasClear).visibility = if (rows.isEmpty()) View.GONE else View.VISIBLE
        // Digits 0-9 in every language (the app's rule): Int.toString, never a localised format.
        findViewById<TextView>(R.id.tvAliasCount).text =
            getString(R.string.alias_list_count, rows.size.toString(), AliasBook.MAX_ALIASES.toString())
        for ((a, state) in rows) {
            val row = layoutInflater.inflate(R.layout.item_note, list, false)
            row.findViewById<TextView>(R.id.tvNoteKind).text = a.shown
            val name = words.nameNow(a) ?: a.targetName
            row.findViewById<TextView>(R.id.tvNoteText).text = when (state) {
                AliasBook.State.ACTIVE -> name
                AliasBook.State.GONE -> name + "\n" + getString(R.string.alias_state_gone)
                else -> name + "\n" + getString(R.string.alias_state_ask_again)
            }
            row.setOnClickListener { askWord(a, state) }
            list.addView(row)
        }
        TextFit.relax(list)
    }

    /** A tap on a word: delete it, asked first; a word that is due is asked "is 'X' still NAME?" with Yes, Delete and Cancel. */
    private fun askWord(a: Alias, state: AliasBook.State) {
        if (aliasDialog != null || aliasBusy) return
        val name = words.nameNow(a) ?: a.targetName
        val builder = MaterialAlertDialogBuilder(this)
        if (state != AliasBook.State.ACTIVE && state != AliasBook.State.GONE) {
            builder.setTitle(R.string.alias_list_title)
                .setMessage(HudhudAliasWords.reconfirm(AndroidWords(this), a, name, Format::isolate))
                .setPositiveButton(R.string.hudhud_alias_yes) { _, _ -> confirmWord(a, name) }
                .setNeutralButton(R.string.delete) { _, _ -> deleteWord(a.id) }
                .setNegativeButton(R.string.cancel, null)
        } else {
            builder.setTitle(R.string.alias_delete_title)
                .setMessage(Format.isolate(a.shown) + " = " + Format.isolate(name))
                .setPositiveButton(R.string.delete) { _, _ -> deleteWord(a.id) }
                .setNegativeButton(R.string.cancel, null)
        }
        showWordDialog(builder.create())
    }

    private fun askClearWords() {
        if (aliasDialog != null || aliasBusy || words.rows.isEmpty()) return
        showWordDialog(
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.alias_clear_title)
                .setMessage(R.string.alias_clear_body)
                .setPositiveButton(R.string.delete) { _, _ ->
                    changeWords { store -> getString(if (store.clearAll()) R.string.alias_cleared else R.string.alias_delete_failed) }
                }
                .setNegativeButton(R.string.cancel, null)
                .create()
        )
    }

    private fun showWordDialog(dialog: AlertDialog) {
        dialog.setOnDismissListener { if (aliasDialog === dialog) aliasDialog = null }
        aliasDialog = dialog
        dialog.show()
    }

    private fun deleteWord(id: Long) =
        changeWords { store -> getString(if (store.delete(id)) R.string.alias_deleted else R.string.alias_delete_failed) }

    private fun confirmWord(a: Alias, name: String) {
        val book = words
        val w = AndroidWords(this)
        changeWords { store ->
            val r = store.reconfirm(a.id, System.currentTimeMillis(), book.names, book.goods, book.staff)
            HudhudAliasWords.result(w, a.shown, name, r, Format::isolate)
        }
    }

    /**
     * A change to the shop's words made by [work] on IO (the list's prefs and lock), its line shown, then the screen read again.
     * Nothing is written once the owner's session has ended (Access.expireIfIdle).
     */
    private fun changeWords(work: (AliasStore) -> String) {
        if (Access.locked || aliasBusy) return
        aliasBusy = true
        val app = applicationContext
        lifecycleScope.launch {
            val line = withContext(Dispatchers.IO) { work(AliasPrefs.store(app)) }
            aliasBusy = false
            if (isFinishing || isDestroyed) return@launch
            Toast.makeText(this@NotebookActivity, line, Toast.LENGTH_SHORT).show()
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
