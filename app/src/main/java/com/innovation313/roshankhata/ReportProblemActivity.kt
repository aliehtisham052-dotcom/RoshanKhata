package com.innovation313.roshankhata

import android.content.ActivityNotFoundException
import android.os.Bundle
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.innovation313.roshankhata.data.ProblemReport
import kotlinx.coroutines.launch

/**
 * A way for the owner to say something is wrong.
 *
 * A shopkeeper who hits a bug otherwise has two choices: uninstall, or leave
 * one star. Neither tells us what broke, and the second is permanent. This
 * costs them half a minute and is the only route by which we ever hear about
 * the fault that made them stop trusting the app.
 *
 * The privacy line is not decoration. This app holds a record of who owes whom
 * — in a trade where that is nobody else's business — and none of it travels
 * with a bug report. The email opens in the owner's own mail app so they can
 * read every word before it leaves, and delete any of it. Nothing is sent
 * behind their back.
 */
class ReportProblemActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_report_problem)

        // Edge-to-edge, the mechanism proven on the Home screen.
        com.innovation313.roshankhata.ui.ScreenInsets.on(this)

        findViewById<MaterialButton>(R.id.btnSendReport).setOnClickListener { send() }

        // Back threw a written report away without asking (22 Dec 2026, RK-207). The guard is on only while there is
        // something to lose; the words themselves outlive a rotation in the box.
        // Read while he writes, so Send waits for nothing; not ready yet, the report goes with the phone's lines alone.
        lifecycleScope.launch { facts = ProblemReport.fullContext(this@ReportProblemActivity) }
        sent = savedInstanceState?.getString(STATE_SENT)
        onBackPressedDispatcher.addCallback(this, guard)
        val box = findViewById<EditText>(R.id.etDescription)
        box.doAfterTextChanged { if (!it.isNullOrBlank()) box.error = null; guard.isEnabled = unsent() }
    }

    /** After the box has its words back from a rotation. */
    override fun onPostCreate(savedInstanceState: Bundle?) {
        super.onPostCreate(savedInstanceState)
        guard.isEnabled = unsent()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        sent?.let { outState.putString(STATE_SENT, it) }
    }

    private var facts: String? = null

    /** What was last handed to the mail app: leaving after that loses nothing. */
    private var sent: String? = null

    private fun unsent(): Boolean {
        val now = findViewById<EditText>(R.id.etDescription).text.toString().trim()
        return now.isNotEmpty() && now != sent
    }

    private val guard = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            MaterialAlertDialogBuilder(this@ReportProblemActivity)
                .setTitle(R.string.form_discard_title)
                .setMessage(R.string.form_discard_msg)
                .setNegativeButton(R.string.bp_leave_keep, null)
                .setPositiveButton(R.string.bp_leave_discard) { _, _ -> finish() }
                .show()
        }
    }

    private companion object {
        const val STATE_SENT = "report_sent"
    }

    private fun send() {
        val box = findViewById<EditText>(R.id.etDescription)
        val description = box.text.toString().trim()

        if (description.isEmpty()) {
            box.error = getString(R.string.report_empty)
            box.requestFocus()
            return
        }

        val kind = when (findViewById<RadioGroup>(R.id.rgKind).checkedRadioButtonId) {
            R.id.rbWrongNumber -> getString(R.string.report_kind_wrong_number)
            R.id.rbCrash -> getString(R.string.report_kind_crash)
            R.id.rbLost -> getString(R.string.report_kind_lost)
            R.id.rbConfusing -> getString(R.string.report_kind_confusing)
            R.id.rbSuggestion -> getString(R.string.report_kind_suggestion)
            else -> getString(R.string.report_kind_other)
        }

        // The body is assembled here, in full, and handed to the mail app. The
        // owner sees all of it. There is no second, silent channel.
        val body = buildString {
            appendLine(description)
            appendLine()
            appendLine(facts ?: ProblemReport.deviceContext())

            // If the app crashed this week, the technical record rides along —
            // in the body, where the owner reads every line of it before
            // choosing to send. Same rule as everything on this screen: no
            // second, silent channel.
            com.innovation313.roshankhata.data.CrashLog.latestText(this@ReportProblemActivity)?.let {
                appendLine()
                appendLine(getString(R.string.report_crash_included))
                appendLine(it)
            }
            // Live sync's notes, under their own heading: problems sync passed over and tried again, not
            // crashes. Kinds and cleaned messages only (SyncLog): no names, amounts or keys.
            com.innovation313.roshankhata.data.SyncLog.latestText(this@ReportProblemActivity)?.let {
                appendLine()
                appendLine(getString(R.string.report_sync_notes_included))
                appendLine(it)
            }
        }

        val intent = ProblemReport.compose(
            context = this,
            subject = getString(R.string.report_subject, kind),
            body = body
        )

        try {
            startActivity(intent)
            sent = description
            guard.isEnabled = false
        } catch (e: ActivityNotFoundException) {
            // No mail app. Say so plainly and give them the address — rather
            // than a dead button and no explanation.
            Toast.makeText(this, R.string.report_no_email, Toast.LENGTH_LONG).show()
        }
    }
}
