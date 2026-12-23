package com.innovation313.roshankhata.lab

import android.content.Context
import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.data.Hudhud
import com.innovation313.roshankhata.data.HudhudBook
import com.innovation313.roshankhata.data.LabMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The small line under each answer in Khata Lab, with its switch, its Stop, the other reader's answer and the two thumbs. It stands under
 * the answer's card inside the sheet's own scroll, so nothing of the sheet moves out of its place. Everything here runs on the screen's
 * thread; the list is written on IO. ONLY in the lab build: attached by the hooks of tools/patch_sheet.py.
 */
object LabStrip {
    private var strip: Strip? = null

    private class Strip(val host: ComponentActivity, val tap: (String, Hudhud.Ask) -> Unit) {
        val box = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL }
        val line = words(14f)
        val state = words(12f)
        val stop = button(R.string.lab_stop) { LabReader.stop() }
        val explain = button(R.string.lab_explain) {}
        val own = words(15f)
        val other = button(R.string.lab_other) {}
        val right = button(R.string.lab_right) { mark(true) }
        val wrong = button(R.string.lab_wrong) { mark(false) }
        val mode = button(R.string.lab_mode_both) { LabReader.nextMode(host); show() }
        val page = button(R.string.lab_open) { host.startActivity(Intent(host, LabActivity::class.java)) }
        var row: Int? = null
        /** Counts the answers shown, so words about an older card are never put under a newer one. */
        var turn = 0

        fun words(sp: Float) = TextView(host).apply {
            textSize = sp
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            setTextColor(ContextCompat.getColor(host, R.color.text_muted))
            box.addView(this)
        }

        fun button(text: Int, act: () -> Unit) = Button(host).apply {
            setText(text)
            isAllCaps = false
            minHeight = (48 * resources.displayMetrics.density).toInt()
            setOnClickListener { act() }
        }

        /** Two to a line, so that no word is cut at a large text size. */
        fun lay(vararg v: View) = LinearLayout(host).apply {
            for (x in v) addView(x, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            box.addView(this, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }

        val marks = lay(right, wrong)

        init { box.addView(explain, 0); box.removeView(own); box.addView(own, 1); box.addView(other); box.addView(stop); lay(mode, page) }

        fun mark(isRight: Boolean) {
            val id = row ?: return
            right.isEnabled = false
            wrong.isEnabled = false
            (if (isRight) right else wrong).setText(if (isRight) R.string.lab_marked_right else R.string.lab_marked_wrong)
            val app = host.applicationContext
            // On the app's own scope, as the check log's mark: a tap made just before the sheet closes is kept.
            com.innovation313.roshankhata.data.AppScope.launch(Dispatchers.IO) { runCatching { LabLog.mark(app, id, isRight) } }
        }

        fun show() {
            state.text = LabReader.state.text
            stop.visibility = if (LabReader.state.asking) View.VISIBLE else View.GONE
            mode.setText(when (LabReader.mode(host)) {
                LabMode.BOTH -> R.string.lab_mode_both
                LabMode.TODAY -> R.string.lab_mode_today
                LabMode.MODEL -> R.string.lab_mode_model
            })
        }
    }

    /** The sheet opened: the strip goes under its card, the model is woken, and the very first time the lab's page asks for the file. */
    fun attach(host: ComponentActivity, sheet: View, tap: (String, Hudhud.Ask) -> Unit) {
        val card = sheet.findViewById<View>(R.id.cardHud)
        val column = card.parent as ViewGroup
        val s = Strip(host, tap)
        column.addView(s.box, column.indexOfChild(card) + 1)
        strip = s
        nothing(s)
        LabReader.listener = { if (strip === s) s.show() }
        LabReader.wake(host)
        s.show()
        if (LabReader.firstTime(host)) host.startActivity(Intent(host, LabActivity::class.java))
    }

    fun detach(host: ComponentActivity) {
        // A screen built again (turned, another text size) may have opened the next sheet before this one closed.
        if (strip?.host !== host) return
        strip = null
        LabReader.listener = null
        LabReader.stop()
        LabReader.sleepSoon()
    }

    private fun nothing(s: Strip) {
        s.row = null
        s.explain.visibility = View.GONE
        s.own.visibility = View.GONE
        s.line.visibility = View.GONE
        s.other.visibility = View.GONE
        s.marks.visibility = View.GONE
    }

    /** The model's own words about the card, on a tap: under the card, marked as the model's; refused ones are only said to be refused. */
    private fun offerWords(s: Strip, answer: HudhudBook.Answer, ask: Hudhud.Ask?) {
        if (!LabReader.mayExplain(answer, ask)) return
        val turn = ++s.turn
        s.explain.isEnabled = true
        s.explain.visibility = View.VISIBLE
        s.explain.setOnClickListener {
            s.explain.isEnabled = false
            s.host.lifecycleScope.launch {
                val text = withContext(Dispatchers.Default) { runCatching { LabReader.explain(s.host, answer, ask) }.getOrNull() }
                if (strip !== s || s.turn != turn) return@launch
                s.explain.visibility = View.GONE
                s.own.text = if (text == null) s.host.getString(R.string.lab_no_words) else s.host.getString(R.string.lab_own_words, text)
                s.own.visibility = View.VISIBLE
            }
        }
    }

    /** An answer is shown. [asked]: it was typed or spoken (a chip is no reading of either). A matter of faith is not written in the list. */
    fun after(answer: HudhudBook.Answer, ask: Hudhud.Ask?, asked: Boolean) {
        val s = strip ?: return
        nothing(s)
        s.turn++
        offerWords(s, answer, ask)
        val t = LabReader.last ?: return
        if (!asked) return
        s.line.text = LabReader.line(s.host, t)
        s.line.visibility = View.VISIBLE
        t.other?.let { o ->
            s.other.visibility = View.VISIBLE
            s.other.setOnClickListener { s.tap(t.heard, o) }
        }
        if (answer.reverent) return
        s.host.lifecycleScope.launch {
            val app = s.host.applicationContext
            val id = withContext(Dispatchers.IO) { runCatching { LabLog.add(app, t) }.getOrNull() } ?: return@launch
            if (strip !== s || LabReader.last !== t) return@launch
            s.row = id
            s.right.setText(R.string.lab_right)
            s.wrong.setText(R.string.lab_wrong)
            s.right.isEnabled = true
            s.wrong.isEnabled = true
            s.marks.visibility = View.VISIBLE
        }
    }
}
