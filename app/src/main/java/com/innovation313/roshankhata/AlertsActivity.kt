package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.get

import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.innovation313.roshankhata.data.AlertNotes
import com.innovation313.roshankhata.data.AndroidWords
import com.innovation313.roshankhata.data.Automations
import com.innovation313.roshankhata.data.HomeAlerts
import com.innovation313.roshankhata.data.HomeRoutine
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.Routine
import com.innovation313.roshankhata.data.RoutineWords
import com.innovation313.roshankhata.ui.ReadFailedRow
import com.innovation313.roshankhata.ui.RoutineUi
import com.innovation313.roshankhata.ui.ScreenInsets
import com.innovation313.roshankhata.ui.dot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * "Aaj ka kaam" (24 Dec 2026, the owner's yes): the day's work in its order, each step with its prepared place, ticked by the
 * book and never by hand ([Routine]); under it, "Also worth a look", the bell's other rows. It was
 * the bell's screen: everything the owner is told, in one list (7 Oct) —
 * the ledger's own alerts, the backup's state, and once per update that the
 * app is new. Each row opens where it is handled. The phone notifications
 * the daily worker posts land here too, so there is one place to look.
 */
class AlertsActivity : BaseActivity() {

    private val dao by lazy { KhataDatabase.get(this).khataDao() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_alerts)
        ScreenInsets.on(this)
        // The light header: a light status bar by day (see MainActivity.lightHeaderBars).
        val night = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        window.statusBarColor = ContextCompat.getColor(this, R.color.header_light_top)
        androidx.core.view.WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = !night
    }

    override fun onResume() {
        super.onResume()
        // Rebuilt on every return: a backup taken from the row's own screen
        // must take its row away the moment the owner is back.
        fill()
    }

    /** The read under way: a newer one takes its place, so two never write the list together. */
    private var filling: kotlinx.coroutines.Job? = null

    private fun fill() {
        val list = findViewById<LinearLayout>(R.id.alertList)
        filling?.cancel()
        filling = lifecycleScope.launch {
            // Three states (22 Dec 2026): a spinner until the read ends, the rows, or "could not be read" with Try again -
            // a read that failed closed the screen here, and an empty list would say that nothing is due.
            if (list.childCount == 0) list.addView(
                android.widget.ProgressBar(this@AlertsActivity).apply { contentDescription = getString(R.string.na_title) },
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                    .apply { gravity = android.view.Gravity.CENTER_HORIZONTAL }
            )
            val shown = try {
                // The book is reached inside the read too: opening it can fail as well.
                withContext(Dispatchers.IO) { 
                    val money = RoutineUi.money(this@AlertsActivity)
                    val day = HomeRoutine.day(this@AlertsActivity, dao)
                    Shown(day, RoutineWords.rows(day, AndroidWords(this@AlertsActivity), money),
                        HomeRoutine.also(day, HomeAlerts.compute(this@AlertsActivity, dao, money)))
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            list.removeAllViews()
            if (shown == null) {
                ReadFailedRow.add(list) { list.removeAllViews(); fill() }
                return@launch
            }
            val alerts = shown.also
            // A helper's phone and a counter nobody has signed in to have no list of work: the bell's rows alone, as before.
            val none = HomeRoutine.viewer(this@AlertsActivity).none
            paintWork(list, shown, none)
            if (!none) {
                if (alerts.isEmpty()) return@launch
                list.addView(TextView(this@AlertsActivity).apply {
                    setText(R.string.routine_also)
                    textSize = 14f
                    setTypeface(null, android.graphics.Typeface.BOLD)
                    setTextColor(ContextCompat.getColor(this@AlertsActivity, R.color.ink))
                    val d = resources.displayMetrics.density
                    setPadding((4 * d).toInt(), (8 * d).toInt(), (4 * d).toInt(), (8 * d).toInt())
                    androidx.core.view.ViewCompat.setAccessibilityHeading(this, true)
                })
            } else if (alerts.isEmpty()) {
                val v = layoutInflater.inflate(R.layout.item_cashflow_row, list, false)
                v.findViewById<TextView>(R.id.tvCfTitle).text = getString(R.string.na_none)
                v.findViewById<View>(R.id.tvCfSub).visibility = View.GONE
                list.addView(v)
                return@launch
            }
            alerts.forEach { a ->
                val v = layoutInflater.inflate(R.layout.item_alert_row, list, false)
                com.innovation313.roshankhata.ui.TextFit.relax(v)
                val (icon, tint, open) = when (a.kind) {
                    HomeAlerts.Kind.CHEQUE -> Triple(R.drawable.ic_tile_cheques, R.color.tile_cheques_bg, ChequesActivity::class.java)
                    HomeAlerts.Kind.PLAN -> Triple(R.drawable.ic_tile_plans, R.color.tile_plans_bg, PlansActivity::class.java)
                    HomeAlerts.Kind.BILL -> Triple(R.drawable.ic_tile_bills, R.color.tile_bills_bg, BillsActivity::class.java)
                    HomeAlerts.Kind.EXPIRING -> Triple(R.drawable.ic_tile_expiring, R.color.tile_stock_bg, ExpiringActivity::class.java)
                    HomeAlerts.Kind.STOCK -> Triple(R.drawable.ic_tile_products, R.color.tile_bills_bg, ProductsActivity::class.java)
                    HomeAlerts.Kind.DRAWER -> Triple(R.drawable.ic_tile_cashbook, R.color.tile_cashbook_bg, CashbookActivity::class.java)
                    HomeAlerts.Kind.BACKUP,
                    HomeAlerts.Kind.BACKUP_FAILED,
                    HomeAlerts.Kind.BACKUP_OTHER_PHONE -> Triple(R.drawable.ic_alert_backup, R.color.tile_backup_bg, BackupActivity::class.java)
                    HomeAlerts.Kind.CASHFLOW -> Triple(R.drawable.ic_tile_cashflow, R.color.tile_insights_bg, CashFlowActivity::class.java)
                    HomeAlerts.Kind.UPDATED -> Triple(R.drawable.ic_alert_update, R.color.tile_bills_bg, AboutActivity::class.java)
                    HomeAlerts.Kind.SYNC -> Triple(R.drawable.ic_alert_backup, R.color.tile_bin_bg, BackupActivity::class.java)
                    HomeAlerts.Kind.LATE -> Triple(R.drawable.ic_tile_followup, R.color.tile_followup_bg, FollowUpActivity::class.java)
                }
                v.findViewById<ImageView>(R.id.ivAlertIcon).setImageResource(icon)
                v.findViewById<FrameLayout>(R.id.alertIconDisc).backgroundTintList =
                    ColorStateList.valueOf(ContextCompat.getColor(this@AlertsActivity, tint))
                v.findViewById<TextView>(R.id.tvAlertTitle).text = a.title
                v.findViewById<TextView>(R.id.tvAlertSub).apply {
                    text = a.sub
                    visibility = if (a.sub.isEmpty()) View.GONE else View.VISIBLE
                }
                v.findViewById<TextView>(R.id.tvAlertTag).apply {
                    text = a.tag ?: ""
                    visibility = if (a.tag.isNullOrEmpty()) View.GONE else View.VISIBLE
                }
                v.setOnClickListener {
                    // Opening About is the owner reading what is new; the row has done its job.
                    if (a.kind == HomeAlerts.Kind.UPDATED) AlertNotes.updateSeen(this@AlertsActivity)
                    startActivity(Intent(this@AlertsActivity, a.door ?: open))
                }
                list.addView(v)
            }
        }
    }

    /** What one read gives: the day's work, its words, and the bell's rows it does not say. */
    private class Shown(val day: Routine.Day, val rows: List<RoutineWords.Row>, val also: List<HomeAlerts.Alert>)

    /** The header's count and bars, then a card for each step; done or empty days say so on top. */
    private fun paintWork(list: LinearLayout, shown: Shown, none: Boolean) {
        val day = shown.day
        findViewById<TextView>(R.id.tvRoutineTitle).setText(if (none) R.string.na_title else R.string.routine_title)
        findViewById<TextView>(R.id.tvRoutineSub).text = when {
            none -> getString(R.string.na_subtitle)
            day.total > 0 -> RoutineWords.progress(day, AndroidWords(this)) dot getString(R.string.routine_promise)
            else -> getString(R.string.routine_promise)
        }
        RoutineUi.bars(findViewById(R.id.routineBars), day)
        if (none) return
        if (RoutineWords.allDone(day) || shown.rows.isEmpty()) {
            val v = layoutInflater.inflate(R.layout.item_routine_done, list, false)
            v.findViewById<TextView>(R.id.tvRoutineDone).setText(if (RoutineWords.allDone(day)) R.string.routine_all_done else R.string.routine_clear)
            v.findViewById<TextView>(R.id.tvRoutineDoneSub).setText(if (RoutineWords.allDone(day)) R.string.routine_all_done_sub else R.string.routine_clear_sub)
            list.addView(v)
        }
        shown.rows.forEach { r -> list.addView(stepCard(list, r, r.step === day.next)) }
    }

    private fun stepCard(list: LinearLayout, r: RoutineWords.Row, now: Boolean): View {
        val v = layoutInflater.inflate(R.layout.item_routine_step, list, false)
        com.innovation313.roshankhata.ui.TextFit.relax(v)
        val done = r.step.state == Routine.State.DONE
        val (icon, tint) = when (r.step.kind) {
            Automations.Kind.COLLECT -> R.drawable.ic_tile_followup to R.color.tile_followup_bg
            Automations.Kind.CHEQUES -> R.drawable.ic_tile_cheques to R.color.tile_cheques_bg
            Automations.Kind.REORDER -> R.drawable.ic_tile_products to R.color.tile_bills_bg
            Automations.Kind.EXPIRY -> R.drawable.ic_tile_expiring to R.color.tile_stock_bg
            Automations.Kind.DAY_END, Automations.Kind.MONTH -> R.drawable.ic_tile_cashbook to R.color.tile_cashbook_bg
        }
        v.findViewById<ImageView>(R.id.ivStepIcon).apply {
            setImageResource(if (done) R.drawable.ic_check_circle else icon)
            if (done) imageTintList = ColorStateList.valueOf(ContextCompat.getColor(this@AlertsActivity, R.color.brand_green_text))
        }
        v.findViewById<FrameLayout>(R.id.stepDisc).backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this, tint))
        v.findViewById<TextView>(R.id.tvStepTitle).apply {
            text = r.title
            if (done) setTextColor(ContextCompat.getColor(this@AlertsActivity, R.color.text_muted))
        }
        v.findViewById<TextView>(R.id.tvStepTag).apply { text = r.tag.orEmpty(); visibility = if (r.tag == null) View.GONE else View.VISIBLE }
        v.findViewById<TextView>(R.id.tvStepLines).apply {
            text = r.lines.joinToString("\n")
            visibility = if (r.lines.isEmpty()) View.GONE else View.VISIBLE
        }
        val open = View.OnClickListener { if (r.step.state == Routine.State.FAILED) fill() else openStep(r.step) }
        v.setOnClickListener(open)
        if (r.action != null) v.findViewById<com.google.android.material.button.MaterialButton>(if (now) R.id.btnStepNow else R.id.btnStep).apply {
            text = r.action
            visibility = View.VISIBLE
            setOnClickListener(open)
        }
        v.findViewById<View>(R.id.ivStepOpen).visibility = if (r.action == null) View.VISIBLE else View.GONE
        return v
    }

    /** The step's prepared place, as its own notice opens it; a step already done opens its page alone, nothing started. */
    private fun openStep(step: Routine.Step) {
        val (page, args) = AutomationWorker.doorOf(step.kind)
        startActivity(Intent(this, page).apply { if (step.state != Routine.State.DONE) putExtras(args) })
    }
}
