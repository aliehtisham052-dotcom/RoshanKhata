// GENERATED from app/src/main/java/com/innovation313/roshankhata/ui/CardInk.kt
// by scripts/gen_desktop_cards.py. Do not edit: change the phone's file and re-run.
package com.innovation313.roshankhata.desktop.card

import com.innovation313.roshankhata.desktop.gfx.Canvas
import com.innovation313.roshankhata.desktop.gfx.Matrix
import com.innovation313.roshankhata.desktop.gfx.Paint
import com.innovation313.roshankhata.desktop.gfx.Path
import com.innovation313.roshankhata.desktop.gfx.RectF
import kotlin.math.max
import kotlin.math.min

/**
 * Where the ink of a card's words really stands (23 Dec 2026).
 *
 * The designs were measured in Latin letters: a line was given 0.86 of its
 * type size above the baseline and 0.2 below. Nastaliq climbs more than twice
 * the type size (the stroke of گ), Hindi and Bengali carry marks over and
 * under every line, and on cards that were printed and handed out the shop's
 * name was cut by the edge, left its label white on white, or ran through the
 * line above it.
 *
 * So one rule places every line that is not plain Latin: its own ink is
 * measured (the glyphs, not the font's ascent), it stands inside its box and
 * clear of what is above and below ([below], [centred]), and boxes grow with
 * the ink. Then the whole card is drawn once onto a [Recorder], which paints
 * nothing and notes each line's ink and each shape words must stay off. When
 * anything still touches, the card is laid out again a step tighter
 * ([nameScale], [rowScale]) until nothing does, and the contact lines keep of
 * their extra size what there is room for ([fit]). A card that already fits, as
 * nearly every Latin one does, is drawn exactly as it always was.
 */
object CardInk {

    /** Clear space kept between the ink of one line and the next. */
    const val AIR = 7f

    /** Words stay this far inside the card's cut edge. */
    const val EDGE = 12f

    /**
     * The owner's name and the contact lines stand this much larger than the
     * designs first had them (the owner's choice, 23 Dec 2026): 27 px printed
     * at about 5.7 points on a 3.5 inch card, 33 px at about 6.9.
     */
    const val LARGER = 1.22f

    /** Parts in which that extra size can be given back: 0 keeps all of it, [GIVES] none. */
    const val GIVES = 4

    /** Steps a card may be tightened by, 0 being the design as drawn. */
    const val STEPS = 14

    /**
     * How a card is laid out: [tight] of [STEPS] steps tighter than drawn, its
     * contact lines having given back [given] of [GIVES] parts of [LARGER].
     */
    class Fit(val tight: Int, val given: Int) {
        /** True while the contact lines keep some of their extra size. */
        val grown: Boolean get() = given < GIVES
        /** What is left of it: 1.22 down to 1. */
        val growth: Float get() = 1f + (LARGER - 1f) * (GIVES - given) / GIVES
        val nameScale: Float get() = nameScale(tight)
        val rowScale: Float get() = growth * rowScale(tight)
    }

    /** The design as drawn. */
    val DRAWN = Fit(0, 0)

    /**
     * The best [Fit] for a card, [wrong] saying how much touches on one: the
     * least tightening on which nothing does with the lines at their first
     * size, and of the extra size as much as still leaves it so. The larger
     * letters therefore never cost a card its name's size or a word.
     */
    fun fit(wrong: (Fit) -> Float): Fit {
        var tight = 0
        var least = Float.MAX_VALUE
        for (at in 0..STEPS) {
            val w = wrong(Fit(at, GIVES))
            if (w < least) { least = w; tight = at }
            if (w == 0f) break
        }
        for (given in 0 until GIVES) Fit(tight, given).let { if (wrong(it) <= least) return it }
        return Fit(tight, GIVES)
    }

    /** The ink of one line about its baseline: [top] is negative above it. */
    class Span(val top: Float, val bottom: Float) {
        val height: Float get() = bottom - top
    }

    /** The next baseline: [gap] under [y], or further when the two lines' ink would come nearer than [air]. */
    fun below(y: Float, line: Span, next: Span, gap: Float, air: Float = AIR): Float =
        max(y + gap, y + line.bottom + air - next.top)

    /** The baseline that puts [line]'s ink in the middle of [top]..[bottom]. */
    fun centred(line: Span, top: Float, bottom: Float): Float = (top + bottom) / 2 - (line.top + line.bottom) / 2

    /** How large the shop's name starts on step [step]: a little smaller each time. */
    fun nameScale(step: Int): Float = max(0.42f, 1f - 0.06f * step)

    /** The contact lines give way only after the name has given four steps, and never below 0.8. */
    fun rowScale(step: Int): Float = if (step < 5) 1f else max(0.8f, 1f - 0.04f * (step - 4))

    /** One drawn line: its [ink] on the card, the [box] it must stay in, the pill it sits [on], if any, and whether the box is a ring. */
    class Line(val words: String, val ink: RectF, val box: RectF, val on: RectF?, val round: Boolean = false)

    /** What is wrong with a card, in words, and how much of it. */
    class Fault(val what: String, val area: Float)

    /** A canvas that paints nothing and notes where the ink lands, in card coordinates. */
    class Recorder(private val w: Float, private val h: Float) : Canvas() {
        val lines = ArrayList<Line>()
        /** Shapes no word may touch: the QR, a pill, the sun, a gauge. */
        val holds = ArrayList<RectF>()
        /** Contact lines left out for want of room. */
        var dropped = 0
        /** Lines that lost letters, or shrank under their neighbours, only because they are set larger than drawn (see [LARGER]). */
        var squeezed = 0
        /** Set while a letter is drawn as art (the hardware card's great initial). */
        var art = false

        private val m = Matrix()
        private var box = card()
        private var on: RectF? = null
        private var round = false

        private fun card() = RectF(EDGE, EDGE, w - EDGE, h - EDGE)

        private fun mapped(r: RectF): RectF {
            @Suppress("DEPRECATION")
            getMatrix(m)
            val out = RectF(r)
            m.mapRect(out)
            return RectF(min(out.left, out.right), min(out.top, out.bottom), max(out.left, out.right), max(out.top, out.bottom))
        }

        /** From here on words must stay inside [r]; null gives the whole card back. */
        fun within(r: RectF?) {
            box = if (r == null) card() else mapped(r)
            round = false
        }

        /** Every corner of a line written from here on, until [within], must be this near ([x], [y]). */
        fun ring(x: Float, y: Float, r: Float) {
            val at = mapped(RectF(x - r, y - r, x + r, y + r))
            box = at
            round = true
        }

        fun hold(r: RectF) {
            holds += mapped(r)
        }

        /** The words [draw] writes stand on the label [r], inside it, and nothing else may touch it. */
        fun label(r: RectF, draw: () -> Unit) {
            val before = box
            val under = on
            val m = mapped(r)
            holds += m
            box = m
            on = m
            try { draw() } finally { box = before; on = under }
        }

        fun ink(words: String, r: RectF) {
            if (art || r.width() <= 0f || r.height() <= 0f) return
            lines += Line(words, mapped(r), box, on, round)
        }

        /** Everything that touches what it should not. Empty on a sound card. */
        fun faults(): List<Fault> {
            val out = ArrayList<Fault>()
            for ((i, l) in lines.withIndex()) {
                val over = if (l.round) outOfRing(l) else max(0f, l.box.left - l.ink.left) + max(0f, l.box.top - l.ink.top) +
                    max(0f, l.ink.right - l.box.right) + max(0f, l.ink.bottom - l.box.bottom)
                if (over > SLACK) out += Fault("'${l.words}' leaves its box by ${over.toInt()}", over * 40f)
                for (j in i + 1 until lines.size) {
                    val a = overlap(l.ink, lines[j].ink)
                    if (a > 0f) out += Fault("'${l.words}' touches '${lines[j].words}'", a)
                }
                for (r in holds) if (r !== l.on) {
                    val a = overlap(l.ink, r)
                    if (a > 0f) out += Fault("'${l.words}' touches a shape", a)
                }
            }
            for (i in holds.indices) for (j in i + 1 until holds.size) {
                val a = overlap(holds[i], holds[j])
                if (a > 0f) out += Fault("two shapes meet", a)
            }
            if (squeezed > 0) out += Fault("$squeezed lines too long for the larger letters", 1_000f * squeezed)
            if (dropped > 0) out += Fault("$dropped contact lines left out", 20_000f * dropped)
            return out
        }

        /** How far the farthest corner of a line stands outside the ring its box holds. */
        private fun outOfRing(l: Line): Float {
            val x = max(l.ink.right - l.box.centerX(), l.box.centerX() - l.ink.left)
            val y = max(l.ink.bottom - l.box.centerY(), l.box.centerY() - l.ink.top)
            return max(0f, kotlin.math.sqrt(x * x + y * y) - l.box.width() / 2)
        }

        private fun overlap(a: RectF, b: RectF): Float {
            val x = min(a.right, b.right) - max(a.left, b.left) - SLACK
            val y = min(a.bottom, b.bottom) - max(a.top, b.top) - SLACK
            return if (x <= 0f || y <= 0f) 0f else x * y
        }

        // Nothing is painted. What matters is noted by the calls above.
        override fun drawColor(color: Int) {}
        override fun drawText(text: String, x: Float, y: Float, paint: Paint) {}
        override fun drawRect(rect: RectF, paint: Paint) {}
        override fun drawRect(left: Float, top: Float, right: Float, bottom: Float, paint: Paint) {}
        override fun drawRoundRect(rect: RectF, rx: Float, ry: Float, paint: Paint) {}
        override fun drawCircle(cx: Float, cy: Float, radius: Float, paint: Paint) {}
        override fun drawOval(oval: RectF, paint: Paint) {}
        override fun drawArc(oval: RectF, startAngle: Float, sweepAngle: Float, useCenter: Boolean, paint: Paint) {}
        override fun drawLine(startX: Float, startY: Float, stopX: Float, stopY: Float, paint: Paint) {}
        override fun drawPath(path: Path, paint: Paint) {}
        override fun clipRect(left: Float, top: Float, right: Float, bottom: Float): Boolean = true
    }

    /** Glyph bounds are whole pixels, rounded outward: this much is not a touch. */
    private const val SLACK = 1.5f
}
