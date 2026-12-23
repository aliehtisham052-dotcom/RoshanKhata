package com.innovation313.roshankhata.ui

import android.app.Activity
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import androidx.core.content.ContextCompat
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.widget.NestedScrollView
import com.google.android.material.shape.MaterialShapeDrawable
import com.innovation313.roshankhata.R

/**
 * Keep one screen's contents clear of the status and navigation bars.
 *
 * From Android 15 an app is drawn behind those bars whether it asks or not,
 * and from 16 there is no opting out, so every screen has to look right that
 * way before targetSdk moves to 36.
 *
 * This is the mechanism that survived two rounds on a real phone, and only
 * that mechanism. Two attempts taught it what not to do:
 *
 * - The first switched the whole app over at once and worked the padding out
 *   itself; one mistake cut two dozen screens at both ends. Hence: called
 *   explicitly, one screen at a time, from each Activity's onCreate.
 * - The second used fitsSystemWindows, which looked right until the sides
 *   were checked — it writes ALL of a view's padding, so the header's 20dp
 *   ends went to zero and the title sat on the screen's edge. Hence: the
 *   designed padding is read once and the bars are only ever ADDED to it.
 *   Run twice, the sum is the same; the design is never overwritten.
 *
 * What it does:
 * - A header (R.id.header, or a toolbar screen's R.id.toolbar / R.id.payToolbar) takes the status bar and cutout on top of its own
 *   padding, so its colour runs up behind the clock as it always did.
 * - The root takes the gesture bar at the bottom — except when the screen has
 *   a BottomNavigationView, which insets itself, and helping it would double
 *   the gap. While the keyboard is up it takes the keyboard instead, and the
 *   field being typed in is scrolled above it (KeyboardFollow).
 * - A screen with no header takes the status bar on the root instead.
 */
object ScreenInsets {

    fun on(activity: Activity) {
        val window = activity.window ?: return
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val root = activity.findViewById<ViewGroup>(android.R.id.content)
            ?.getChildAt(0) ?: return
        // The header band is R.id.header; the toolbar screens (R.id.toolbar, and the Paisa aaya ki awaaz
        // screen's R.id.payToolbar) are the same dark band under another id (22 Dec 2026, RK-140/RK-199).
        // Without this they were "headerless": the whole page was padded and a pale strip showed over the band.
        val headerById: View? = activity.findViewById(R.id.header)
        val header: View? = headerById
            ?: activity.findViewById(R.id.toolbar)
            ?: activity.findViewById(R.id.payToolbar)
        // A toolbar with a fixed height (payToolbar is actionBarSize) must grow by the status bar, or its
        // title is squeezed out; wrap_content ones grow by themselves. R.id.header keeps its old behaviour.
        val baseHeight = if (headerById == null) header?.layoutParams?.height ?: 0 else 0
        // No screen has a bottom bar of its own since 7 Oct (the Khata screen's
        // Home/More bar went into the header's ⋮), so the root always takes
        // the navigation-bar inset as bottom padding.
        val ownBottomBar: View? = null

        // Start/end, never left/right. A layout's padding is written as start
        // and end so it mirrors in Arabic, Farsi, Sindhi and Urdu. Reading it
        // back as left/right and writing it with setPadding() froze it in its
        // left-to-right form: the ledger header (16dp start, 4dp end) came out
        // 16dp on the LEFT and 4dp on the right in those languages, so its
        // Call button and avatar sat hard against the right-hand edge while
        // an empty band opened up on the left. paddingStart/End read the
        // start and end values whichever way the view has resolved, and
        // setPaddingRelative() lets the view mirror them itself.
        if (header != null) {
            val base = intArrayOf(
                header.paddingStart, header.paddingTop,
                header.paddingEnd, header.paddingBottom
            )
            ViewCompat.setOnApplyWindowInsetsListener(header) { v, insets ->
                val bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() or
                        WindowInsetsCompat.Type.displayCutout()
                )
                // The sides are the root's now (below), so they are not added twice here.
                v.setPaddingRelative(base[0], base[1] + bars.top, base[2], base[3])
                if (baseHeight > 0) {
                    val lp = v.layoutParams
                    if (lp != null && lp.height != baseHeight + bars.top) {
                        lp.height = baseHeight + bars.top
                        v.layoutParams = lp
                    }
                }
                insets
            }
        }

        // Android 15+ ignores the theme's status-bar colour (23 Oct 2026, review R34): the bar is
        // see-through, and on a screen with no header what shows behind the clock is the root's own
        // page colour, not the dark bar the theme's light icons were chosen for. So the icons follow
        // that colour: dark on the day's pale page, light on the night's. A screen with a header keeps
        // the theme's light icons over its dark header; a screen that sets its own after this call wins.
        if (header == null && Build.VERSION.SDK_INT >= 35) {
            WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = isLight(root)
        }

        // BC-2811 (23 Dec 2026): up to Android 14 the bar behind the clock wears the theme's one green, a stripe over a
        // brown, teal or slate header. It takes the header's own colour, as Android 15 shows it already. A gradient
        // header (Home, Khata, a customer, the profile) keeps the colour its screen or the theme gives it. A solid colour, not
        // a see-through bar: it stays readable when the header scrolls away or, on its side, fills half the width.
        if (header != null && Build.VERSION.SDK_INT < 35) headerColour(header)?.let { window.statusBarColor = it }

        if (header != null && scrollsWith(header, root)) keepClockReadable(root, header)

        val rootBase = intArrayOf(
            root.paddingStart, root.paddingTop,
            root.paddingEnd, root.paddingBottom
        )
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                    WindowInsetsCompat.Type.displayCutout()
            )
            // The keyboard too (18 Oct): drawn behind the bars, the screen is
            // no longer shrunk for the keyboard (adjustResize is ignored), so
            // without this every form's lower fields typed out of sight.
            // The larger of the two, never the sum: the keyboard sits over
            // the gesture bar, not above it.
            val ime = KeyboardFollow.imeBottom(insets)
            val top = if (header == null) rootBase[1] + bars.top else rootBase[1]
            val bottom = rootBase[3] + if (ownBottomBar == null) maxOf(bars.bottom, ime) else ime
            // The side bars always (21 Oct 2026, the critical review): with a header the sides were
            // left to it, and a phone turned on its side put the list under the navigation bar.
            val start = rootBase[0] + bars.startOf(v)
            val end = rootBase[2] + bars.endOf(v)
            v.setPaddingRelative(start, top, end, bottom)
            // Room alone leaves a low field under the new padding; scroll it
            // up once the smaller screen has been laid out.
            if (ime > 0) v.post { KeyboardFollow.reveal(v) }
            insets
        }
        KeyboardFollow.keepFocusedVisible(root)

        ViewCompat.requestApplyInsets(root)
    }

    /** Whether [header] stands inside a page that scrolls, so it can leave the screen (Backup, Insights, Zakat...). */
    private fun scrollsWith(header: View, root: View): Boolean {
        var up = header.parent
        while (up is View && up !== root.parent) {
            if (up is ScrollView || up is NestedScrollView) return true
            up = up.parent
        }
        return false
    }

    /**
     * BC-2810 (23 Dec 2026): from Android 15 the bar behind the clock is see-through. On a screen whose dark header
     * scrolls away with the page, the page's own words then ran under the clock and its white figures stood on white.
     * Once the header has moved, a strip of its colour stays behind the clock; at rest nothing is drawn.
     */
    private fun keepClockReadable(root: View, header: View) {
        // Drawn on the window's content frame, which never scrolls: the page itself is often the ScrollView, and a strip
        // laid on it would leave the clock together with the header.
        val frame = root.parent as? ViewGroup ?: return
        val strip = ColorDrawable(headerColour(header) ?: ContextCompat.getColor(root.context, R.color.section_khata))
        frame.overlay.add(strip)
        val at = IntArray(2)
        val place = {
            header.getLocationInWindow(at)
            val headerTop = at[1]
            root.getLocationInWindow(at)
            val bar = ViewCompat.getRootWindowInsets(root)?.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )?.top ?: 0
            strip.setBounds(root.left, root.top, root.right, root.top + stripHeight(headerTop, at[1], bar))
            strip.invalidateSelf()
        }
        root.viewTreeObserver.addOnScrollChangedListener { place() }
        root.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> place() }
    }

    /** The strip's height: the bar's once the header has moved up from the page's top, nothing before. */
    internal fun stripHeight(headerTop: Int, rootTop: Int, bar: Int): Int = if (headerTop < rootTop) bar else 0

    /** A header's one colour; null when it is a gradient or a picture. A MaterialToolbar turns its colour into a shape. */
    private fun headerColour(header: View): Int? = when (val band = header.background) {
        is ColorDrawable -> band.color
        is MaterialShapeDrawable -> band.fillColor?.defaultColor
        else -> null
    }?.takeIf { android.graphics.Color.alpha(it) == 255 }

    /** Whether [root]'s own background is pale (dark icons read on it); by the night mode when it is not one colour. */
    private fun isLight(root: View): Boolean {
        // A see-through root shows the window's page colour, which follows the night mode as well.
        val colour = (root.background as? ColorDrawable)?.color?.takeIf { android.graphics.Color.alpha(it) > 0 }
        if (colour != null) return androidx.core.graphics.ColorUtils.calculateLuminance(colour) > 0.5
        val night = (root.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        return !night
    }

    /*
     * System-bar and cutout insets are physical: left and right. The screen's
     * direction is taken from the configuration, which is settled before the
     * first inset pass, rather than from the view, which may not have
     * resolved its own direction yet at that moment.
     */
    private fun rtl(v: View) =
        v.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL

    private fun Insets.startOf(v: View) = if (rtl(v)) right else left
    private fun Insets.endOf(v: View) = if (rtl(v)) left else right
}
