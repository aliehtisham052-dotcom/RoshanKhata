package com.innovation313.roshankhata

import com.innovation313.roshankhata.data.get

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.innovation313.roshankhata.data.ExpiryWindow
import com.innovation313.roshankhata.data.Fefo
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.ui.ExpiringAdapter
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Stock at or near its expiry date.
 *
 * For an agri-input dealer this is money, not housekeeping. An expired drum of
 * pesticide is a total write-off; the same drum flagged two months out can
 * still be sold, discounted, or returned while the supplier will accept it.
 *
 * The screen is honest about its own blind spot: it can only warn about stock
 * whose expiry date was actually recorded. Silence here does not mean nothing
 * is expiring — it may only mean nobody entered a date.
 */
class ExpiringActivity : BaseActivity() {

    private lateinit var adapter: ExpiringAdapter
    private lateinit var tvEmpty: TextView

    private val dao by lazy { KhataDatabase.get(this).khataDao() }

    /** A batch going back to its supplier, as its form reads now: kept when the screen is rebuilt (22 Dec 2026, BC-1861). */
    private val returnKeep = com.innovation313.roshankhata.ui.FormDraft("batch_return")
    private var reading: kotlinx.coroutines.Job? = null

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        returnKeep.save(outState)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_expiring)
        // How this works, the first time it opens on this phone (1 Nov 2026).
        com.innovation313.roshankhata.ui.FeatureIntro.showOnce(this, com.innovation313.roshankhata.ui.FeatureIntro.Topic.EXPIRY)

        // Edge-to-edge, the mechanism proven on the Home screen.
        com.innovation313.roshankhata.ui.ScreenInsets.on(this)

        tvEmpty = findViewById(R.id.tvNoExpiring)

        adapter = ExpiringAdapter(onOpen = { batch ->
            com.innovation313.roshankhata.ui.BatchReturnDialog.chooser(this, lifecycleScope, dao, batch.itemId, returnKeep)
        })
        returnKeep.saved(savedInstanceState)?.let { sv ->
            window.decorView.post {
                if (!isFinishing && !isDestroyed) com.innovation313.roshankhata.ui.BatchReturnDialog.show(this, lifecycleScope, dao, sv.arg, returnKeep, sv)
            }
        }
        val rv: RecyclerView = findViewById(R.id.rvExpiring)
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter

        val cutoff = ExpiryWindow.cutoff(System.currentTimeMillis())

        // Each batch with what is left of it by the one rule (Fefo.expiring, Marhala 3, 25 Oct 2026: sold at the
        // counter or on the khata, back, written off, never more than the shelf), read again whenever stock
        // moves — a write-off from this screen included. A batch with nothing left is not listed.
        watch(cutoff)
    }

    private fun watch(cutoff: Long) {
        reading?.cancel()
        reading = lifecycleScope.launch {
            dao.observeBatchMoves()
                .catch { com.innovation313.roshankhata.ui.ReadFailed.say(this@ExpiringActivity, it) { watch(cutoff) } }
                .collectLatest {
                // A read that failed is said, never a quiet page (22 Dec 2026, BC-1870): here silence reads as "nothing expiring".
                val list = com.innovation313.roshankhata.ui.ReadFailed.read(this@ExpiringActivity, retry = { watch(cutoff) }) { Fefo.expiring(dao, cutoff) }
                    ?: return@collectLatest
                adapter.submit(list)
                tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
            }
        }
    }
}
