package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.get

import com.innovation313.roshankhata.data.quantity
import com.innovation313.roshankhata.data.string

import com.innovation313.roshankhata.ui.ChoiceSheet
import com.innovation313.roshankhata.data.Digits

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.Money
import com.innovation313.roshankhata.data.SeasonBook
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.ui.ScreenInsets
import com.innovation313.roshankhata.ui.SeasonText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Fasal ka Hisaab (2 Oct): every crop season the shop gave credit in, newest
 * first — how many customers, how much went out, how much is back, how much
 * is still out, and how long after the harvest customers usually clear.
 * Tapping a season lists who still owes for it. The arithmetic is all in
 * [SeasonBook]; this screen only lays it out.
 */
class SeasonsActivity : BaseActivity() {

    private val dao by lazy { KhataDatabase.get(this).khataDao() }

    private class Shown(
        val summaries: List<SeasonBook.Summary>,
        val rows: List<SeasonBook.PartySeason>,
        val names: Map<Long, String>
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_seasons)
        ScreenInsets.on(this)

        val list = findViewById<LinearLayout>(R.id.seasonList)
        val empty = findViewById<TextView>(R.id.tvSeasonEmpty)
        watch(list, empty)
    }

    private var reading: kotlinx.coroutines.Job? = null

    private fun watch(list: LinearLayout, empty: TextView) {
        val again = { watch(list, empty) }
        reading?.cancel()
        reading = lifecycleScope.launch {
            // The current season and the one before it (9 Oct, the owner's
            // choice): only their lines are read, with each customer's
            // balance on the first day carried in, so the figures are the
            // same as reading the whole book and a long book costs nothing.
            val first = SeasonBook.window(System.currentTimeMillis())
            // From the window's first day, or earlier for a credit tagged to a season shown (E1, SeasonBook.readFrom).
            // Read that failed: said, with a way to try again (22 Dec 2026, BC-1870).
            val since = com.innovation313.roshankhata.ui.ReadFailed.read(this@SeasonsActivity, again) {
                SeasonBook.readFrom(first, dao.seasonTagStarts(SeasonBook.seasonStart(first)))
            } ?: return@launch
            dao.observeSeasonLinesSince(since)
                .combine(dao.observeSeasonCarriedIn(since)) { lines, carried ->
                    SeasonBook.book(lines, carriedIn = carried.associate { it.partyId to it.net })
                        .filter { it.season >= first }
                }
                .combine(dao.observePartiesWithBalance().map { all -> all.associate { it.id to it.name } }) { rows, names ->
                    Shown(SeasonBook.summaries(rows), rows, names)
                }
                .flowOn(Dispatchers.Default)
                .catch { com.innovation313.roshankhata.ui.ReadFailed.say(this@SeasonsActivity, it, again) }
                .collectLatest { shown ->
                    // Keep the empty-state view (child 0), redraw the cards.
                    while (list.childCount > 1) list.removeViewAt(1)
                    empty.visibility = if (shown.summaries.isEmpty()) View.VISIBLE else View.GONE
                    for (s in shown.summaries) list.addView(card(list, s, shown))
                }
        }
    }

    private fun card(parent: LinearLayout, s: SeasonBook.Summary, shown: Shown): View {
        val v = layoutInflater.inflate(R.layout.item_season, parent, false)
        v.findViewById<TextView>(R.id.tvSeasonName).text = SeasonText.name(this, s.season)
        v.findViewById<TextView>(R.id.tvSeasonHarvest).text = SeasonText.harvest(this, s.season)
        v.findViewById<TextView>(R.id.tvSeasonGiven).text = Digits.quantity(resources, 
            R.plurals.season_given, s.customers, s.customers, Format.moneyLtr(s.given)
        )
        val back = if (s.given > 0) ((s.cleared / s.given) * 100).toInt().coerceIn(0, 100) else 0
        v.findViewById<com.google.android.material.progressindicator.LinearProgressIndicator>(R.id.pbSeasonBack).apply {
            contentDescription = Digits.string(resources, R.string.season_back_percent, back)
            // Animated only when the phone allows it; otherwise set at once.
            val animate = com.innovation313.roshankhata.ui.Motion.enabled(this@SeasonsActivity)
            if (animate) post { setProgressCompat(back, true) } else setProgressCompat(back, false)
        }
        v.findViewById<TextView>(R.id.tvSeasonOut).text =
            getString(R.string.season_back_out, Format.moneyLtr(s.cleared), Format.moneyLtr(s.outstanding))
        val d = s.medianDaysAfterHarvest
        v.findViewById<TextView>(R.id.tvSeasonPace).text = when {
            d == null -> Digits.string(resources, R.string.season_pace_none, s.clearedCustomers, s.customers)
            d > 0 -> Digits.quantity(resources, R.plurals.season_pace_after, d, s.clearedCustomers, s.customers, d)
            else -> Digits.string(resources, R.string.season_pace_before, s.clearedCustomers, s.customers)
        }
        v.setOnClickListener { showOwing(s.season, shown) }
        return v
    }

    /** Who still owes for this season, biggest first; a tap opens their khata. */
    private fun showOwing(season: SeasonBook.Season, shown: Shown) {
        val owing = shown.rows
            .filter { it.season == season && Money.isPositive(it.outstanding) }
            .sortedByDescending { it.outstanding }
        if (owing.isEmpty()) {
            Toast.makeText(this, R.string.season_all_clear, Toast.LENGTH_SHORT).show()
            return
        }
        // Name on the card, what is still owed beneath it in the "to get" red (10 Oct).
        val cards = owing.map {
            ChoiceSheet.person(shown.names[it.partyId] ?: "\u2014", Format.money(it.outstanding))
        }
        ChoiceSheet.show(this, getString(R.string.season_owing_title, SeasonText.name(this, season)), cards) { i ->
            startActivity(
                Intent(this, PartyDetailActivity::class.java)
                    .putExtra(PartyDetailActivity.EXTRA_PARTY_ID, owing[i].partyId)
            )
        }
    }
}
