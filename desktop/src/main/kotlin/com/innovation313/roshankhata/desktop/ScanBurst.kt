package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.CounterDraft
import com.innovation313.roshankhata.data.Digits
import com.innovation313.roshankhata.data.Product
import kotlin.math.PI
import kotlin.math.sin

/**
 * A barcode scanner told from a person's fingers (22 Dec 2026, BC-2204). A USB scanner is a keyboard: it types the code in a
 * few thousandths of a second and presses Enter. With the cursor in a quantity or a payment, thirteen digits went in there,
 * and the bill read 6291041500213 bags. Now a run typed faster than any hand, ended by Enter or Tab, is a scan wherever the
 * cursor is: the box gets back what it held, and the item is rung up.
 *
 * Told the keys one by one with the event's own time (never the clock when it is drawn: a window that froze for a second
 * delivers slow typing all at once).
 */
internal class ScanBurst(private val gapMs: Long = GAP_MS, private val least: Int = 6) {
    private val run = StringBuilder()
    private var last = Long.MIN_VALUE

    /** One typed character at [at]; true when it starts a new run (what the boxes hold now is what a scan must give back). */
    fun key(ch: Char, at: Long): Boolean {
        val fresh = run.isEmpty() || at - last > gapMs || at < last
        if (fresh) run.setLength(0)
        run.append(ch)
        last = at
        return fresh
    }

    /**
     * Enter or Tab at [at]: the code when what came before it was a scan, else null. A key held down repeats as fast as a
     * scanner, so a run of one or two different characters is not one.
     */
    fun end(at: Long): String? {
        val code = run.toString()
        val scan = code.length >= least && at - last in 0..gapMs && code.toSet().size > 2
        run.setLength(0)
        return code.takeIf { scan }
    }

    companion object {
        /** Scanners send a character every 1 to 20 ms, a slow one 30; a fast typist needs about 80. */
        const val GAP_MS = 45L

        /**
         * The product whose own barcode was scanned: digits read the same from any keyboard, and a 12-digit code (UPC) is the
         * 13-digit one without its leading nought, as some scanners send it. Never a name that happens to hold the digits.
         */
        fun product(products: List<Product>, code: String): Product? {
            val want = canonical(code)
            return products.firstOrNull { p -> p.barcode?.let { canonical(it) } == want }
        }

        private fun canonical(code: String): String = Digits.toLatin(code.trim()).let { if (it.length == 12 && it.all { c -> c in '0'..'9' }) "0$it" else it }
    }
}

/** What the counter's boxes hold, so a scan that landed in one of them can be taken out again. */
internal class CounterBoxes private constructor(private val undo: List<() -> Unit>) {
    /** Every box as it was; a line or a payment removed meanwhile stays removed. */
    fun putBack() = undo.forEach { it() }

    companion object {
        fun of(draft: CounterDraft): CounterBoxes = CounterBoxes(buildList {
            for (l in draft.lines) {
                val name = l.name; val qty = l.qty; val rate = l.rate; val discount = l.discount
                add { l.name = name; l.qty = qty; l.rate = rate; l.discount = discount }
            }
            for (p in draft.payments) {
                val amount = p.amount; val reference = p.reference
                add { p.amount = amount; p.reference = reference }
            }
            val discount = draft.discount; val tax = draft.taxPercent; val note = draft.note
            add { draft.discount = discount; draft.taxPercent = tax; draft.note = note }
        })
    }
}

/** The counter's two sounds: a short high one for an item rung up, two low ones for a code no product has. Made here, no file. */
internal object Beeper {
    private const val RATE = 22_050

    /** [ms] of a [hz] tone, 16-bit, eased in and out so it does not click. */
    fun tone(hz: Int, ms: Int, volume: Double = 0.35): ByteArray {
        val n = RATE * ms / 1000
        val ease = minOf(n / 4, RATE / 200).coerceAtLeast(1)
        val out = ByteArray(n * 2)
        for (i in 0 until n) {
            val edge = minOf(1.0, i / ease.toDouble(), (n - 1 - i) / ease.toDouble())
            val v = (sin(2 * PI * hz * i / RATE) * edge * volume * Short.MAX_VALUE).toInt()
            out[2 * i] = v.toByte()
            out[2 * i + 1] = (v shr 8).toByte()
        }
        return out
    }

    fun sound(good: Boolean): ByteArray = if (good) tone(1_900, 70) else tone(320, 130) + ByteArray(RATE / 1000 * 60 * 2) + tone(320, 130)

    /** Played on a thread of its own; a computer with no sound card stays quiet. */
    fun play(good: Boolean) {
        Thread {
            runCatching {
                val format = javax.sound.sampled.AudioFormat(RATE.toFloat(), 16, 1, true, false)
                javax.sound.sampled.AudioSystem.getSourceDataLine(format).use { line ->
                    line.open(format); line.start()
                    val b = sound(good)
                    line.write(b, 0, b.size)
                    line.drain()
                }
            }
        }.apply { isDaemon = true; name = "counter-beep" }.start()
    }
}
