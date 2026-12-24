package com.innovation313.roshankhata.ui

import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.innovation313.roshankhata.R

/**
 * "Step 1 of 3" and its dots, on each first-run screen (9 Oct).
 *
 * Language, shop type and shop name are one setup in three steps. Without a
 * marker each looked like a separate interruption, and the owner could not
 * tell how many more were coming. The current step is a short green bar,
 * the others small dots - the pattern every onboarding uses.
 *
 * The current dot is brand_green_text and the waiting ones step_dot_idle, both
 * night-aware, so the current step stands out from the waiting ones on the day page and on the night page.
 */
object StepDots {

    /** Language, shop type, shop name (the name joined on 11 Oct). */
    const val TOTAL = 3

    fun show(dots: LinearLayout, label: TextView?, step: Int) {
        val d = dots.resources.displayMetrics.density
        dots.removeAllViews()
        for (i in 1..TOTAL) {
            val on = i == step
            val v = View(dots.context)
            v.background = GradientDrawable().apply {
                cornerRadius = 3 * d
                // The chosen step in the night-aware green (31 Oct 2026: a fixed #1B5E3A was the darkest dot by night).
                // A step still to come is step_dot_idle (22 Dec 2026, RK-106): a fixed #C9D8CE was the brightest dot on the night page.
                setColor(androidx.core.content.ContextCompat.getColor(dots.context, if (on) com.innovation313.roshankhata.R.color.brand_green_text else com.innovation313.roshankhata.R.color.step_dot_idle))
            }
            v.layoutParams = LinearLayout.LayoutParams(
                ((if (on) 18 else 6) * d).toInt(), (6 * d).toInt()
            ).apply {
                marginStart = (3 * d).toInt()
                marginEnd = (3 * d).toInt()
            }
            dots.addView(v)
        }
        dots.contentDescription = label(dots, step)
        dots.importantForAccessibility = if (label != null) View.IMPORTANT_FOR_ACCESSIBILITY_NO else View.IMPORTANT_FOR_ACCESSIBILITY_YES
        dots.visibility = View.VISIBLE
        label?.apply {
            text = label(this, step)
            // The gap is the words' own start (23 Dec 2026): the dots are held left to right, so their end margin stood on the
            // far side of them in Urdu and the words touched the first dot.
            (layoutParams as? android.view.ViewGroup.MarginLayoutParams)?.let { it.marginStart = (10 * d).toInt(); layoutParams = it }
            visibility = View.VISIBLE
        }
    }

    private fun label(v: View, step: Int): String =
        v.context.getString(R.string.onboard_step, step.toString(), TOTAL.toString())
}
