// GENERATED from app/src/main/java/com/innovation313/roshankhata/ui/PosterFoot.kt
// by scripts/gen_desktop_poster.py. Do not edit: change the phone's file and re-run.
package com.innovation313.roshankhata.desktop.poster

import kotlin.math.max
import kotlin.math.min

/**
 * Where the rows at the foot of a poster stand (13 Nov 2026).
 *
 * Four designs end in the same block: the sign-off (a seal beside "with love from" and the shop's name), the
 * phone under it, then the address and the email, and, when the app's mark is on, the mark at the very foot. Each
 * design placed those rows by numbers of its own. On 8 Nov (M18) the address went under the sign-off at y = 1852
 * while the sign-off's phone line already stood at about 1820, so on Eid ul-Fitr, Ramazan, Jumu'ah and 14 August the
 * phone number ran into the address, and an address too long for one line pushed its second row into the mark and
 * off the picture (the 13 Nov proofs).
 *
 * Here the rows are placed together, from the foot up: the address keeps the place it always had (y = 1852) or the
 * highest place that leaves room for its second row and the mark, the phone stands a fixed distance above it, and the
 * seal row above that, never lower than the design wanted it. What the owner chose to show can never overlap, and a
 * foot with nothing under the phone is exactly as it was.
 *
 * Since 23 Dec 2026 (BC-2870) the distances above are the LEAST each pair of rows keeps, not the only ones: they were made
 * for Latin letters, and a shop's name in Nastaliq is two to three times as tall, so its tail lay on the phone number. Each
 * design hands over the rows' real ink ([Ink], measured from the glyphs by PosterKit), a row stands clear of the ink above and
 * below it, and a plan says whether it all found room ([Plan.fits]); the caller makes the name smaller, a step at a time, until
 * it does. A row whose ink the old distances already cleared stands exactly where it stood.
 *
 * Pure arithmetic on the 1080 × 1920 picture; the drawing is PosterKit's.
 */
object PosterFoot {

    /** Where a one-line address has always stood. */
    const val ANCHOR = 1852f

    /** The app's mark: the centre of its line at the very foot. */
    const val MARK_CY = 1898f

    /** The lowest an address row's ink may reach with nothing, and with the mark, under it. */
    private const val LIMIT = 1896f
    private const val LIMIT_MARK = 1880f

    /** Half the height of an address row (its mark is 40 high, its words 36). */
    private const val HALF = 22f

    /** The second address row stands this far under the first (PosterKit.address): 48, and 58 for Arabic script. */
    const val LINE = 48f
    const val LINE_ARABIC = 58f

    /** The sign-off's own words reach this far either side of the seal's centre ("from" above, the name below). */
    private const val ROW_HALF = 52f

    /** From the seal row to the phone, and from the phone to the address; and the same when room is short. */
    private const val GAP_PHONE = 50f
    private const val GAP_ADDRESS = 54f
    private const val GAP_PHONE_TIGHT = 40f
    private const val GAP_ADDRESS_TIGHT = 48f

    /** From the seal row to an address with no phone between. */
    private const val GAP_BARE = 56f

    /** The phone's place under a seal row with nothing under it: the number the sign-off has always used. */
    private const val GAP_PHONE_ALONE = 62f

    /** The smallest seal a crowded foot may shrink to. */
    private const val SEAL_FLOOR = 104f

    /** The least air between the ink of two rows; and between the small "from" and the name it belongs to. */
    const val AIR = 8f
    const val AIR_FROM = 6f

    /**
     * Half the height of each row's ink, as it will be drawn (every row is centred on its ink, so half says it all):
     * the shop's name, "from", the numbers, the address's first row and its last. 0 is a row the design's own distances
     * were made for.
     */
    class Ink(val name: Float = 0f, val from: Float = 0f, val phone: Float = 0f, val address: Float = 0f, val last: Float = address)

    /** From "from" to the name under it, beside the seal, and how far each stands from the seal's centre. */
    private const val PAIR = 58f
    private const val FROM_UP = 36f
    private const val NAME_DOWN = 22f

    /**
     * Where each row stands: [cy] the seal row's centre and [sealSize] its seal's diameter (both as the design
     * asked, or lifted and smaller when the foot is crowded), the centres of the phone and the address's first row
     * (its second is [pitch] lower) and of the mark; [fromCy] and [nameCy] the two lines beside the seal. [fits] is false
     * when the rows could not all stand clear under the art above: a smaller name may.
     */
    class Plan(val cy: Float, val sealSize: Float, val phoneCy: Float, val addressCy: Float, val markCy: Float,
               val pitch: Float = LINE, val fromCy: Float = cy - FROM_UP, val nameCy: Float = cy + NAME_DOWN,
               val fits: Boolean = true) {
        /** Where the lowest ink of the address stands, for a test that it stays on the picture. */
        fun addressBottom(lines: Int): Float = addressCy + (max(lines, 1) - 1) * pitch + HALF
    }

    /**
     * [cy] and [sealSize] as the design wants the seal row, [phone] whether a phone is shown, [addressLines] how
     * many rows the address and email take (0 for none, see PosterKit.addressLines), [mark] whether the app's mark
     * is on, [topLimit] the lowest the art or panel above the foot reaches plus its margin (0 = no limit), [pitch]
     * the distance between the address's two rows when it has two.
     */
    fun plan(cy: Float, sealSize: Float, phone: Boolean, addressLines: Int, mark: Boolean, topLimit: Float = 0f,
             pitch: Float = LINE, ink: Ink = Ink()): Plan {
        // The two lines beside the seal: as they always stood, or, when their ink needs more, as a block on the seal's centre.
        val apart = ink.from + AIR_FROM + ink.name
        val blockHalf = ink.from + AIR_FROM / 2f + ink.name
        val fromUp = if (apart <= PAIR) FROM_UP else blockHalf - ink.from
        val nameDown = if (apart <= PAIR) NAME_DOWN else blockHalf - ink.name
        val up = max(ROW_HALF, fromUp + ink.from)
        val down = max(ROW_HALF, nameDown + ink.name)
        fun made(at: Float, size: Float, phoneAt: Float, addressAt: Float, fits: Boolean) =
            Plan(at, size, phoneAt, addressAt, MARK_CY, pitch, at - fromUp, at + nameDown, fits)

        if (addressLines <= 0) {
            // Nothing under the phone: the sign-off is as it always was.
            return made(cy, sealSize, cy + max(sealSize / 2f + GAP_PHONE_ALONE, down + AIR + ink.phone), ANCHOR, true)
        }
        val limit = if (mark) LIMIT_MARK else LIMIT
        // The address's first row: where it has always stood, or higher when its second row (and the mark) need the room.
        val addressAt = min(ANCHOR, limit - max(HALF, ink.last) - (addressLines - 1) * pitch)
        var size = sealSize
        var gapPhone = GAP_PHONE
        var gapAddress = GAP_ADDRESS
        fun half() = max(size / 2f, ROW_HALF)
        fun toAddress() = max(gapAddress, ink.phone + AIR + ink.address)
        // From the seal row's centre to the row under it: clear of the seal, and clear of the name's ink.
        fun reach() = if (phone) max(half() + gapPhone, down + AIR + ink.phone) else max(half() + GAP_BARE, down + AIR + ink.address)
        // The lowest the seal row may stand, so that the phone and the address fit under it.
        fun lowest(): Float = if (phone) addressAt - toAddress() - reach() else addressAt - reach()
        fun top() = max(half(), up)

        var at = min(cy, lowest())
        if (topLimit > 0f && at - top() < topLimit) {
            // Not enough room under the art above: close the gaps, then shrink the seal.
            gapPhone = GAP_PHONE_TIGHT
            gapAddress = GAP_ADDRESS_TIGHT
            at = min(cy, lowest())
            while (at - top() < topLimit && size > SEAL_FLOOR) {
                size = max(SEAL_FLOOR, size - 8f)
                at = min(cy, lowest())
            }
        }
        val fits = topLimit <= 0f || at - top() >= topLimit
        // Still none: the rows keep their order and give up the foot's margin rather than overlap.
        if (!fits) at = topLimit + top()
        val phoneAt = if (phone) at + reach() else 0f
        val addressY = if (phone) max(addressAt, phoneAt + toAddress()) else max(addressAt, at + reach())
        return made(at, size, phoneAt, addressY, fits)
    }

    /**
     * Eid ul-Adha signs off as a column, not a row: the seal, "from", the name, the phone, then the address (and the
     * email), over the foot's gold rule at y = 1880. [sealCy] and [sealR] are the seal's centre and radius, the others
     * the centres of their rows; [showFrom] says whether "from" is drawn.
     *
     * With one address row and a name in Latin letters the column is exactly the old one (the address at y = 1842, the phone
     * 48 over it, the name 58 over that, "from" 58 over that, the seal 92 over that). A taller name ([Ink]) lifts what is above
     * it. A second address row stands under the first, so the whole column lifts by the row's pitch, and the seal shrinks (60
     * down to 44) before it can touch the message above, [topLimit] being the lowest that reaches plus its margin. When even
     * that leaves a seal under 52 (44 under a [TALL] name), "from" (a courtesy line) is left out and the rest breathes; when that is not enough either,
     * [Column.fits] is false and the caller sets the name a step smaller.
     */
    class Column(val sealCy: Float, val sealR: Float, val fromCy: Float, val nameCy: Float, val phoneCy: Float,
                 val addressCy: Float, val showFrom: Boolean = true, val fits: Boolean = true)

    private const val COLUMN_LAST = 1842f
    private const val COLUMN_SEAL = 60f
    private const val COLUMN_SEAL_FLOOR = 44f
    private const val COLUMN_SEAL_SMALL = 52f

    /** A name whose ink is half this high or more is a tall one (Nastaliq): it, not the owner's choice of rows, crowds the column. */
    const val TALL = 36f

    fun column(addressLines: Int, phone: Boolean, topLimit: Float = 0f, pitch: Float = LINE, ink: Ink = Ink()): Column {
        val bare = addressLines <= 0
        val addressCy = if (bare) ANCHOR else COLUMN_LAST - (addressLines - 1) * pitch
        // With no address and no email the rows stand a little further apart, as they always did.
        val phoneCy = if (bare) 1818f else addressCy - max(48f, ink.phone + AIR + ink.address)
        val gapName = if (bare) 66f else 58f
        // With no phone the address takes its room, but the name keeps its distance from the first address row.
        val nameCy = if (phone || bare) phoneCy - max(gapName, ink.phone + AIR + ink.name)
            else min(1736f, addressCy - max(gapName, ink.address + AIR + ink.name))
        val fromCy = nameCy - max(if (bare) 64f else 58f, ink.name + AIR_FROM + ink.from)

        /** The largest seal whose top clears [topLimit] when its bottom stands at [bottom]. */
        fun radius(bottom: Float): Float {
            var r = COLUMN_SEAL
            while (topLimit > 0f && bottom - 2f * r < topLimit && r > COLUMN_SEAL_FLOOR) r -= 4f
            return r
        }
        fun made(bottom: Float, r: Float, showFrom: Boolean) = Column(bottom - r, r, fromCy, nameCy, phoneCy, addressCy, showFrom,
            topLimit <= 0f || bottom - 2f * r >= topLimit)
        // The seal's bottom stands 32 over "from" (20 clear of the words, as before).
        val withFrom = fromCy - max(if (bare) 42f else 32f, ink.from + AIR)
        val rFrom = radius(withFrom)
        val least = if (ink.name > TALL) COLUMN_SEAL_FLOOR else COLUMN_SEAL_SMALL
        if (topLimit <= 0f || (rFrom >= least && withFrom - 2f * rFrom >= topLimit)) return made(withFrom, rFrom, true)
        // Too little room for a seal worth drawing: no "from", the seal comes down to the name.
        val noFrom = nameCy - max(45f, ink.name + AIR)
        val rName = radius(noFrom)
        return if (rName > rFrom || withFrom - 2f * rFrom < topLimit) made(noFrom, rName, false) else made(withFrom, rFrom, true)
    }

    /**
     * Where a name, the phone under it and the address (and email) under that stand, for a design that signs off with
     * the name alone (the Thank-you card, 13 Nov 2026). It used to join the phone, the address and the email into one
     * line and shrink that to fit 880, and with an address of ordinary length the line ran past the picture's edges.
     * Now the rows stand as on every other poster: the address's last row keeps [bottom] (the lowest its ink may
     * reach), a second row stands [pitch] over it, the phone 50 over the first, and the name 60 over the phone — or
     * stays at [nameCy], where the design wants it, when that is higher. With nothing but a phone it stands 70 under
     * the name, as it always did; with no phone the address takes that place.
     *
     * [markOutside] says the app's mark has left the card's frame (see [stack]); the design then draws it under the frame.
     */
    class Stack(val nameCy: Float, val phoneCy: Float, val addressCy: Float, val markOutside: Boolean = false, val fits: Boolean = true)

    /** The least room the Thank-you card keeps for its name above the name's centre. */
    private const val NAME_HALF = 24f

    /** How far a name's highest stroke may reach into the margin the design keeps under its seal (14 past the seal's edge). */
    private const val INTO_MARGIN = 4f

    /**
     * [bottom] is where the last address row's ink may end with the app's mark inside the card's frame; [bottomOutside]
     * where it may end when the mark stands under the frame instead (the same as [bottom] when no mark is drawn).
     *
     * Tall rows ([Ink]: Nastaliq's strokes rise and fall) push the ones above them up. When that brings the name under the
     * picture's own seal ([topLimit]), the gaps close up, then the rows sink 8 toward the border. When there is still no room
     * the app's mark gives way, not the owner's own rows: it steps out of the frame, under it, at the foot of the picture where
     * every other design draws it, and the rows take the room it left ([bottomOutside]). Layouts that fit with the mark inside
     * are exactly as they were. When nothing clears the seal, [Stack.fits] is false and the caller sets the name a step smaller.
     */
    fun stack(
        nameCy: Float, phone: Boolean, addressLines: Int, pitch: Float, bottom: Float,
        ink: Ink = Ink(), topLimit: Float = 0f, bottomOutside: Float = bottom
    ): Stack {
        val nameHalf = max(NAME_HALF, ink.name - INTO_MARGIN)
        val toPhone = ink.name + AIR + ink.phone
        fun clears(at: Float) = topLimit <= 0f || at - nameHalf >= topLimit
        if (addressLines <= 0) return Stack(nameCy, nameCy + max(70f, toPhone), bottom, fits = clears(nameCy))
        fun place(gapPhone: Float, gapName: Float, low: Float, outside: Boolean): Stack {
            val under = nameCy + max(70f, ink.name + AIR + ink.address)
            var first = low - max(HALF, ink.last) - (addressLines - 1) * pitch
            if (!phone) first = min(first, under)
            val phoneAt = first - max(gapPhone, ink.phone + AIR + ink.address)
            val nameAt = min(nameCy, if (phone) phoneAt - max(gapName, toPhone) else first - max(gapName, ink.name + AIR + ink.address))
            return Stack(nameAt, phoneAt, first, outside, clears(nameAt))
        }
        // The rungs, in order: the roomy gaps, the gaps closed up, then the rows sunk 8 toward the border; and the same
        // three with the mark under the frame.
        val gapPhone = if (pitch > LINE) 58f else 50f
        val rungs = ArrayList<Stack>()
        for ((low, outside) in listOf(bottom to false, bottomOutside to true)) {
            if (outside && bottomOutside <= bottom) continue
            rungs += place(gapPhone, 60f, low, outside)
            rungs += place(50f, 52f, low, outside)
            rungs += place(50f, 52f, low + 8f, outside)
        }
        // Nothing clears the seal: the rows keep their order and their distances, in the roomiest place there is.
        return rungs.firstOrNull { it.fits } ?: rungs.last()
    }
}
