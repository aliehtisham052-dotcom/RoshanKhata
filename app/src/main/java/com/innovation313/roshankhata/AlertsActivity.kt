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
import com.innovation313.roshankhata.data.HomeAlerts
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.ReadFailedRow
import com.innovation313.roshankhata.ui.ScreenInsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The bell's screen: everything the owner is told, in one list (7 Oct) —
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
            val alerts = try {
                // The book is reached inside the read too: opening it can fail as well.
                withContext(Dispatchers.IO) { HomeAlerts.compute(this@AlertsActivity, dao) { Format.ltr(Format.money(it)) } }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            list.removeAllViews()
            if (alerts == null) {
                ReadFailedRow.add(list) { list.removeAllViews(); fill() }
                return@launch
            }
            if (alerts.isEmpty()) {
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
}
