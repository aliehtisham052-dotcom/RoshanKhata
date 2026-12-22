package com.innovation313.roshankhata.ui

import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityManager
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.innovation313.roshankhata.CashFlowActivity
import com.innovation313.roshankhata.PosterActivity
import com.innovation313.roshankhata.R
import com.innovation313.roshankhata.RateListActivity
import com.innovation313.roshankhata.SupplierRatesActivity

/**
 * The Home slider (6 Oct): four cards, each a feature worth a look, turning
 * on their own every few seconds and stopping while a finger is on them.
 * Nothing here is an advertisement: every card opens a screen of this app.
 * With phone animations off the cards wait for a swipe. They rest (22 Dec 2026): after one full round, or the first
 * touch, they do not turn by themselves again; behind another screen they stand still; and with TalkBack's touch
 * exploration on they never turn, and there are four of them, not sixteen thousand.
 */
object HomeSlides {

    private const val TURN_MS = 3000L

    /** Loop: the pager holds a very long run of the four banners and starts in the middle, so there is always a next and a previous. */
    private const val LOOP = 4000

    /** [ground] is the banner's gradient, [label] the colour of the pill's text — the deep tone of the same hue. */
    private class Slide(val icon: Int, val tint: Int, val title: Int, val sub: Int, val open: Class<*>, val ground: Int, val label: Int)

    private val slides = listOf(
        Slide(R.drawable.ic_tile_cashflow, R.color.tile_insights_bg, R.string.cf_title, R.string.home_slide_cf, CashFlowActivity::class.java, R.drawable.bg_banner_blue, R.color.fi_blue_b),
        Slide(R.drawable.ic_tile_price_list, R.color.tile_calc_bg, R.string.rate_list_title, R.string.home_slide_rates, RateListActivity::class.java, R.drawable.bg_banner_green, R.color.fi_green_b),
        Slide(R.drawable.ic_tile_supplier_rates, R.color.tile_zakat_bg, R.string.sr_title, R.string.home_slide_cheaper, SupplierRatesActivity::class.java, R.drawable.bg_banner_gold, R.color.fi_gold_b),
        Slide(R.drawable.ic_tile_poster, R.color.tile_plans_bg, R.string.poster_title, R.string.home_slide_poster, PosterActivity::class.java, R.drawable.bg_banner_violet, R.color.fi_violet_b)
    )

    private class Holder(v: View) : RecyclerView.ViewHolder(v)

    private class Adapter(private val ctx: Context, private val rounds: Int) : RecyclerView.Adapter<Holder>() {
        override fun getItemCount() = slides.size * rounds
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Holder(LayoutInflater.from(ctx).inflate(R.layout.item_home_slide, parent, false))
        override fun onBindViewHolder(h: Holder, i: Int) {
            val s = slides[i % slides.size]
            TextFit.relax(h.itemView)
            // Clipped to the rounded banner in code: the XML attribute exists only from API 31 (R101).
            h.itemView.findViewById<View>(R.id.slideRoot).also { it.clipToOutline = true }.background = ContextCompat.getDrawable(ctx, s.ground)
            h.itemView.findViewById<ImageView>(R.id.ivSlideIcon).setImageResource(s.icon)
            h.itemView.findViewById<TextView>(R.id.tvSlideSub).setText(s.sub)
            h.itemView.findViewById<TextView>(R.id.tvSlideTitle).apply {
                // The arrow points along the reading direction (21 Oct 2026): → in English, ← in Urdu or Arabic.
                val onward = if (h.itemView.layoutDirection == View.LAYOUT_DIRECTION_RTL) "\u2190" else "\u2192"
                text = ctx.getString(s.title) + "  " + onward
                // The pill's label is the feature's own deep tone by day and
                // its light tone by night (fi_*_b) — but the pill itself is
                // white in both, so by night the light tone would vanish on
                // it. Day colours only, read from the default resources.
                setTextColor(dayColour(ctx, s.label))
            }
            h.itemView.setOnClickListener { ctx.startActivity(Intent(ctx, s.open)) }
        }

        /** A colour as values/ (not values-night/) defines it: the banner is a poster, the same in both modes. */
        private fun dayColour(ctx: Context, res: Int): Int {
            val conf = android.content.res.Configuration(ctx.resources.configuration)
            conf.uiMode = (conf.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK.inv()) or
                android.content.res.Configuration.UI_MODE_NIGHT_NO
            return ContextCompat.getColor(ctx.createConfigurationContext(conf), res)
        }
    }

    /** Wire [pager] and its [dots]; call once from the Home screen's onCreate. The banners loop; the dots say which of the four is up. */
    fun attach(pager: ViewPager2, dots: android.widget.LinearLayout) {
        val ctx = pager.context
        val explored = (ctx.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager)
            ?.isTouchExplorationEnabled == true
        val rounds = if (explored) 1 else LOOP
        pager.adapter = Adapter(ctx, rounds)
        pager.offscreenPageLimit = 1
        pager.setCurrentItem(slides.size * (rounds / 2), false)

        val dp = ctx.resources.displayMetrics.density
        dots.removeAllViews()
        repeat(slides.size) {
            dots.addView(View(ctx).apply {
                layoutParams = android.widget.LinearLayout.LayoutParams((5 * dp).toInt(), (5 * dp).toInt()).also { lp ->
                    lp.marginStart = (2 * dp).toInt(); lp.marginEnd = (2 * dp).toInt()
                }
                background = ContextCompat.getDrawable(ctx, R.drawable.bg_slide_dot)
            })
        }
        fun mark(active: Int) {
            for (i in 0 until dots.childCount) {
                val d = dots.getChildAt(i)
                val on = i == active
                d.layoutParams = (d.layoutParams as android.widget.LinearLayout.LayoutParams).also { lp -> lp.width = ((if (on) 14 else 5) * dp).toInt() }
                d.alpha = if (on) 1f else 0.35f
            }
        }
        mark(0)

        // How many turns are left before the banner rests for good; a touch takes them all.
        var left = if (Motion.enabled(ctx) && !explored) slides.size else 0
        val owner = ctx as? LifecycleOwner
        val turn = object : Runnable {
            override fun run() {
                if (left <= 0 || !pager.isAttachedToWindow) return
                left--
                pager.setCurrentItem(pager.currentItem + 1, true)
            }
        }
        fun schedule() {
            pager.removeCallbacks(turn)
            val inFront = owner == null || owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            if (left > 0 && inFront) pager.postDelayed(turn, TURN_MS)
        }
        pager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) = mark(position % slides.size)
            override fun onPageScrollStateChanged(state: Int) {
                pager.removeCallbacks(turn)
                if (state == ViewPager2.SCROLL_STATE_IDLE) schedule()
            }
        })
        (pager.getChildAt(0) as? RecyclerView)?.addOnItemTouchListener(object : RecyclerView.SimpleOnItemTouchListener() {
            override fun onInterceptTouchEvent(rv: RecyclerView, e: MotionEvent): Boolean {
                if (e.actionMasked == MotionEvent.ACTION_DOWN) { left = 0; pager.removeCallbacks(turn) }
                return false
            }
        })
        owner?.lifecycle?.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = schedule()
            override fun onStop(owner: LifecycleOwner) { pager.removeCallbacks(turn) }
        })
        schedule()
    }
}
