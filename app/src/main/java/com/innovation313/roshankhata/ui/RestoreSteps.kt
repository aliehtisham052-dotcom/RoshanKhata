package com.innovation313.roshankhata.ui

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.view.doOnNextLayout
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.Digits
import com.innovation313.roshankhata.data.HudhudMoments
import com.innovation313.roshankhata.data.quantity

/**
 * A restore, step by step (3 Nov 2026, the owner's mockup "Restore steps"; it took the place of a
 * "Restoring…" toast that said nothing until the end). Each step is ticked when the work it names has really
 * finished — the caller says so — never on a timer: a tick may come a little after its work (each arrival
 * waits for the one before it, about a third of a second), never before it. A failure shows on the step
 * that failed, with what it means; the end shows what to know and the one button.
 *
 * Every call may come from any thread and after the screen has gone: it is posted to the main thread, and
 * a dialog that is no longer showing does nothing. The dialog cannot be dismissed while the work runs.
 */
class RestoreSteps private constructor(
    private val activity: Activity,
    private val dialog: AlertDialog,
    private val root: View,
    private val marks: List<StepMark>,
    private val labels: List<TextView>,
    private val details: List<TextView>,
    private val failedWords: List<CharSequence?>
) {
    /**
     * One step: what it does, said as done ("Backup checked"), and a line under it. [failed]: the words that take the label's
     * place when it fails, for a red cross beside "Live sync joined" said the failed step had worked (BC-2879); null where
     * the label only names a thing (a shop) and says nothing of how it went.
     */
    class Step(val label: CharSequence, val detail: CharSequence? = null, val failed: CharSequence? = null)

    private val main = Handler(Looper.getMainLooper())
    private val queue = ArrayDeque<() -> Long>()
    private var running = false
    private var gone = false

    private val title: TextView = root.findViewById(R.id.tvStepsTitle)
    private val note: TextView = root.findViewById(R.id.tvStepsNote)
    private val hint: TextView = root.findViewById(R.id.tvStepsHint)
    private val button: MaterialButton = root.findViewById(R.id.btnStepsDone)

    /** The work for step [i] has begun. */
    fun start(i: Int) = later {
        if (i !in marks.indices) return@later 0L
        labels[i].setTextColor(ContextCompat.getColor(activity, R.color.ink))
        labels[i].setTypeface(faces[i], android.graphics.Typeface.BOLD)
        marks[i].show(StepMark.State.RUN)
    }

    /** Step [i]'s work has finished; [detail], when given, takes its line's place. */
    fun done(i: Int, detail: CharSequence? = null) = later {
        if (i !in marks.indices) return@later 0L
        settle(i)
        detail?.let { details[i].text = it; details[i].visibility = View.VISIBLE }
        marks[i].show(StepMark.State.DONE).also { say(i, R.string.step_done) }
    }

    /** Step [i] had nothing to do (a backup with no photos): a dash, not a tick, and [label] in place of words that say it was done. */
    fun skipped(i: Int, label: CharSequence, detail: CharSequence? = null) = later {
        if (i !in marks.indices) return@later 0L
        settle(i)
        detail?.let { details[i].text = it; details[i].visibility = View.VISIBLE }
        labels[i].text = label
        labels[i].setTextColor(ContextCompat.getColor(activity, R.color.text_muted))
        marks[i].show(StepMark.State.SKIPPED)
    }

    /** Step [i] failed. The steps after it stay as they were: they never ran. */
    fun failed(i: Int) = later { if (i in marks.indices) cross(i) else 0L }

    /** The step that is running, failed: what a thrown error reaches, whichever step it came in. */
    fun failRunning() = later {
        val i = marks.indexOfFirst { it.state == StepMark.State.RUN }
        if (i < 0) 0L else cross(i)
    }

    /** Step [i] crossed, in the words of a step that failed; the line under it told what its success was for, so it goes. */
    private fun cross(i: Int): Long {
        settle(i)
        failedWords[i]?.let { labels[i].text = it; details[i].visibility = View.GONE }
        labels[i].setTextColor(ContextCompat.getColor(activity, R.color.red_gave_text))
        return marks[i].show(StepMark.State.FAILED).also { say(i, R.string.na_tag_failed) }
    }

    /**
     * The end, once every tick has arrived: [heading] in the title's place, [message] (what to know, or what a
     * failure means) above the one [action] button, which also closes the dialog. [glad]: it all went well, and Hudhud nods beside the title.
     */
    fun finish(heading: CharSequence, message: CharSequence?, action: CharSequence, glad: Boolean = false, onAction: () -> Unit) = later {
        hint.visibility = View.GONE
        if (glad) {
            val slot = root.findViewById<FrameLayout>(R.id.stepsGuest)
            val full = FrameLayout.LayoutParams.MATCH_PARENT
            if (HudhudGuest.stand(activity, slot, HudhudMoments.Place.BACKUP, FrameLayout.LayoutParams(full, full)) != null) slot.visibility = View.VISIBLE
        }
        // A step that was never reached did not happen either (BC-2887): under "Not restored" the list still read "Book
        // replaced" and "Photos brought back", only paler.
        marks.forEachIndexed { i, mark ->
            if (mark.state == StepMark.State.WAIT) failedWords[i]?.let { labels[i].text = it; details[i].visibility = View.GONE }
        }
        crossFade(title, heading)
        if (!message.isNullOrBlank()) {
            note.text = message
            note.visibility = View.VISIBLE
            MotionKit.riseIn(note, duration = 200)
            // What to know is brought into sight under the steps, once it is laid out (the title and the button stay
            // in sight). The view stops at a step's top, never half way through one: at the first step from which the
            // whole note shows, else at the note's own first line, the rest of it below (the proof pictures at 150%
            // and 85%: scrolled to the very end, the top step was cut through its words).
            val scroll = root.findViewById<androidx.core.widget.NestedScrollView>(R.id.stepsScroll)
            note.doOnNextLayout {
                val content = scroll.getChildAt(0) ?: return@doOnNextLayout
                val need = note.bottom - scroll.height
                val list = root.findViewById<LinearLayout>(R.id.stepsList)
                val tops = (0 until list.childCount).map { list.top + list.getChildAt(it).top }
                val target = stopAt(tops, note.top, need)
                // The page ended a little before that step's top, so the view stopped short of it and the step above was
                // cut through its words at every text size (23 Dec 2026, BC-2768): room at the foot lets it get there.
                val short = target + scroll.height - content.height
                scroll.post {
                    if (short > 0) {
                        content.doOnNextLayout { scroll.post { scroll.smoothScrollTo(0, target) } }
                        content.setPaddingRelative(content.paddingStart, content.paddingTop, content.paddingEnd, content.paddingBottom + short)
                    } else scroll.smoothScrollTo(0, target)
                }
            }
        }
        button.text = action
        button.visibility = View.VISIBLE
        button.setOnClickListener {
            if (dialog.isShowing) dialog.dismiss()
            onAction()
        }
        MotionKit.fadeIn(button, delay = 60, duration = 200)
        if (Motion.enabled(activity)) 260L else 0L
    }

    /**
     * Closes it without an answer (the screen is going): at once on the main thread — posted, it was still on the
     * screen when Android closed the screen's windows, and Android logged it as leaked (3 Nov 2026, the review).
     */
    fun dismiss() {
        val close = {
            gone = true
            queue.clear()
            marks.forEach { it.stop() }
            if (dialog.isShowing) runCatching { dialog.dismiss() }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) close() else main.post { close() }
    }

    /** Each label's own face (Urdu's, a language's), bold only while its step runs. */
    private val faces = labels.map { it.typeface }

    /** Step [i]'s row read as one, with how it ended (22 Dec 2026, P5-41): the mark beside it is a drawing TalkBack cannot say. */
    private fun say(i: Int, words: Int) {
        val row = labels[i].parent.parent as? View ?: return
        row.isFocusable = true
        androidx.core.view.ViewCompat.setScreenReaderFocusable(row, true)
        androidx.core.view.ViewCompat.setStateDescription(row, activity.getString(words))
    }

    private fun settle(i: Int) {
        labels[i].setTextColor(ContextCompat.getColor(activity, R.color.ink))
        labels[i].setTypeface(faces[i], android.graphics.Typeface.NORMAL)
    }

    private fun crossFade(view: TextView, to: CharSequence) {
        if (!Motion.enabled(activity)) { view.text = to; return }
        view.animate().cancel()
        view.animate().alpha(0f).setDuration(90).setInterpolator(MotionKit.STANDARD_ACCELERATE).withEndAction {
            view.text = to
            view.animate().alpha(1f).setDuration(150).setInterpolator(MotionKit.STANDARD).start()
        }.start()
    }

    /** Runs [what] on the main thread after every arrival before it; [what] says how long its own takes. */
    private fun later(what: () -> Long) {
        main.post {
            if (gone) return@post
            queue.addLast(what)
            if (!running) next()
        }
    }

    private fun next() {
        if (gone || activity.isFinishing || activity.isDestroyed || !dialog.isShowing) { queue.clear(); running = false; return }
        val what = queue.removeFirstOrNull() ?: run { running = false; return }
        running = true
        val ms = runCatching { what() }.getOrDefault(0L)
        if (ms <= 0L) next() else main.postDelayed({ next() }, ms)
    }

    companion object {
        /**
         * Where the list stands once the note is in: the top of the first step from which the whole note shows, else the
         * note's own first line; 0 when all of it fits. [need]: how far the view must move for the note's foot to show.
         */
        internal fun stopAt(stepTops: List<Int>, noteTop: Int, need: Int): Int =
            if (need <= 0) 0 else stepTops.firstOrNull { it >= need } ?: noteTop

        /**
         * Shows the dialog with its steps waiting; the caller ticks them. Steps already finished before it
         * opened (the backup was read and checked before the question) are ticked with [done] right after.
         */
        fun show(activity: Activity, heading: CharSequence, sub: CharSequence?, steps: List<Step>): RestoreSteps {
            val inflater = LayoutInflater.from(activity)
            val root = inflater.inflate(R.layout.dialog_restore_steps, null)
            root.findViewById<TextView>(R.id.tvStepsTitle).text = heading
            root.findViewById<TextView>(R.id.tvStepsSub).apply {
                if (!sub.isNullOrBlank()) { text = sub; visibility = View.VISIBLE }
            }
            val list = root.findViewById<LinearLayout>(R.id.stepsList)
            val marks = mutableListOf<StepMark>()
            val labels = mutableListOf<TextView>()
            val details = mutableListOf<TextView>()
            steps.forEachIndexed { i, step ->
                val row = inflater.inflate(R.layout.item_restore_step, list, false)
                val mark = StepMark(activity).apply { hasLine = i < steps.lastIndex }
                row.findViewById<FrameLayout>(R.id.stepMarkSlot).addView(
                    mark, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                )
                val label = row.findViewById<TextView>(R.id.tvStepLabel).apply { text = step.label }
                val detail = row.findViewById<TextView>(R.id.tvStepDetail).apply {
                    if (!step.detail.isNullOrBlank()) { text = step.detail; visibility = View.VISIBLE }
                }
                list.addView(row)
                marks += mark; labels += label; details += detail
            }
            TextFit.relax(root)
            val dialog = MaterialAlertDialogBuilder(activity)
                .setView(root)
                .setCancelable(false)
                .create()
            dialog.setCanceledOnTouchOutside(false)
            val steps2 = RestoreSteps(activity, dialog, root, marks, labels, details, steps.map { it.failed })
            // Nothing turns on once it is closed, whether or not its rows were ever drawn; it goes with the screen,
            // and the screen lets go of it once it is closed.
            DialogLife.bind(activity, dialog, onDismiss = { marks.forEach { it.stop() } }, whenScreenGoes = { steps2.dismiss() })
            dialog.show()
            return steps2
        }

        /**
         * What a copy holds, as the restore question counted it: "1240 entries · 86 customers · 12 suppliers", its
         * figures in 0-9 like the money beside them. The one line the restore and its proof picture both say.
         */
        fun counts(res: android.content.res.Resources, entries: Int, customers: Int, suppliers: Int): String = listOfNotNull(
            Digits.quantity(res, R.plurals.bin_party_entries, entries, entries),
            if (customers > 0) Digits.quantity(res, R.plurals.customer_count, customers, customers) else null,
            if (suppliers > 0) Digits.quantity(res, R.plurals.supplier_count, suppliers, suppliers) else null
        ).dotted()
    }
}
