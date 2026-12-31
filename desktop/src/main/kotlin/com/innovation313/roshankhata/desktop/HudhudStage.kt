package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.RadialGradientShader
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.InfiniteAnimationPolicy
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import com.innovation313.roshankhata.data.AnswerCard
import com.innovation313.roshankhata.data.Hudhud
import com.innovation313.roshankhata.data.HudhudActing
import com.innovation313.roshankhata.data.HudhudFigure
import com.innovation313.roshankhata.data.HudhudScene
import com.innovation313.roshankhata.data.HudhudVoiceMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Matrix33
import org.jetbrains.skia.MipmapMode
import kotlin.math.ceil

/*
 * The page of Hudhud's panel on the computer (31 Dec 2026, the film the owner approved): one quiet page, behind him the light that lives with the
 * talk, on the ground his own shadow. Every number of the light and the shadow is the shared HudhudScene's, as on the phone; where he stands is
 * HudhudRoom's. The computer has no microphone, so of the three looks it has two: warm and still, and gold round him while the book is read.
 *
 * The owner's word is that the screen never sticks: the light is painted small (a dot for every CELL_DP) and drawn large, at most thirty times a second,
 * and nothing at all is drawn while the light and he are still, or while there is no room for him.
 */

/** Hudhud on his page: what he does and where he stands. Made by [rememberHudhudOnPage]; [HudhudPage] puts him in his place and draws him. */
@Stable
internal class HudhudOnPage {
    val acting = HudhudActing(System.nanoTime().toInt() or 1)
    var figure by mutableStateOf<HudhudFigure?>(null)

    /** Counted up for every new pose, every step of the light: what is drawn reads them. */
    var drawn by mutableIntStateOf(0)
    var lit by mutableIntStateOf(0)
    /** The pose his shadow was last asked for; looked at when a pose is drawn. */
    var shaded = 0

    /** The middle of his feet on the page and the side of his square, in px. [side] 0: there is no room for him. */
    var feetX by mutableFloatStateOf(0f)
        private set
    var feetY by mutableFloatStateOf(0f)
        private set
    var side by mutableFloatStateOf(0f)
        private set

    fun stand(x: Float, y: Float, wide: Float) { feetX = x; feetY = y; side = wide }

    /** Clicks on him, counted until the mouse rests; [touch] is what the last count asked for. */
    var clicks by mutableIntStateOf(0)
    var touch by mutableStateOf<Pair<Int, HudhudActing.Act>?>(null)
        private set
    private var serial = 0

    fun ask(act: HudhudActing.Act) { clicks = 0; touch = ++serial to act }
}

private const val CLICKS_MS = 320L
/** The light's own step, and his shadow's: thirty a second. */
private const val LIGHT_MS = 32f
/** One dot of the painted page is so many dp wide: a light has no edge to lose. */
private const val CELL_DP = 4f

/**
 * He thinks while [busy], then does what belongs to [card], the answer to [ask]; the answer never waits for him. A click, two, three or a held
 * button get the phone's acts (25 Dec 2026). With a matter of [faith] on the page, or its tab open, he stands by it with respect and a click gets
 * a nod: no hop, no dance (31 Dec 2026, the owner, BC-3955).
 */
@Composable
internal fun rememberHudhudOnPage(busy: Boolean, card: AnswerCard, ask: Hudhud.Ask?, light: HudhudScene.Light, faith: Boolean = card.reverent): HudhudOnPage {
    val him = remember { HudhudOnPage() }
    val now by rememberUpdatedState(light)
    var answered by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        val pack = withContext(Dispatchers.IO) { HudhudDesk.prepare(); HudhudDesk.warm(); HudhudDesk.pack } ?: return@LaunchedEffect
        him.acting.pack = pack
        him.figure = HudhudFigure(pack)
    }
    LaunchedEffect(him.clicks) {
        if (him.clicks == 0) return@LaunchedEffect
        delay(CLICKS_MS)
        him.ask(if (faith) HudhudActing.Act.NOD else when (him.clicks) { 1 -> HudhudActing.Act.HOP; 2 -> HudhudActing.Act.TICKLE; else -> HudhudActing.Act.DANCE })
    }
    LaunchedEffect(him.figure, busy, card, him.touch, faith) {
        now.show(if (busy) HudhudVoiceMode.Phase.THINKING else HudhudVoiceMode.Phase.IDLE)
        if (him.figure == null) return@LaunchedEffect
        val asked = him.touch
        if (busy) him.acting.doing(HudhudActing.Doing.THINK)
        else {
            him.acting.doing(HudhudActing.Doing.REST)
            if (asked != null && asked.first != answered) { answered = asked.first; him.acting.play(if (faith) HudhudActing.Act.NOD else asked.second) }
            else him.acting.play(if (faith) HudhudActing.Act.PLAIN else HudhudDesk.act(ask, card))
        }
        goOn(him) { now }
    }
    return him
}

/** The light of this page, day or night, begun warm and still. */
@Composable
internal fun rememberHudhudLight(): HudhudScene.Light {
    val night = isDark()
    return remember(night) { HudhudScene.Light(night).also { it.loops = DeskMotion.on } }
}

/** The one clock of him and his light: it goes on as long as something of them moves and is seen, and no longer. */
private suspend fun goOn(him: HudhudOnPage, light: () -> HudhudScene.Light) {
    fun draw() { him.shaded++; him.drawn++ }
    // a test holds the clock: he and the light stand as they would end up
    if (currentCoroutineContext()[InfiniteAnimationPolicy] != null) { him.acting.settle(); light().settle(); him.lit++; draw(); return }
    if (!DeskMotion.on) { light().settle(); him.lit++ }
    var before = 0L
    var sinceLight = 0f
    var sinceShade = LIGHT_MS
    var rested = false
    var still = false
    while (true) {
        if (him.side <= 0f) { snapshotFlow { him.side }.first { it > 0f }; before = 0L; rested = false }
        val now = withFrameNanos { it }
        val dt = if (before == 0L) 16f else (now - before) / 1_000_000f
        before = now
        val wait = if (still) HudhudActing.STILL else him.acting.step(dt)
        still = wait == HudhudActing.STILL
        val rests = wait != 0f
        if (!rests || !rested) {
            sinceShade += dt
            // his last pose is never left without its shadow
            if (rests || sinceShade >= LIGHT_MS) { him.shaded++; sinceShade = 0f }
            him.drawn++
        }
        rested = rests
        val l = light()
        if (l.moving) {
            sinceLight += dt
            if (sinceLight >= LIGHT_MS - 2f) { l.step(sinceLight); sinceLight = 0f; him.lit++ }
        }
        if (!rests) continue
        if (l.moving) delay((LIGHT_MS / 2f).toLong())
        else if (still) return
        else {
            // between two breaths nothing is drawn
            delay(wait.toLong())
            var left = wait
            while (left > 0f) { him.acting.step(minOf(left, HudhudActing.MAX_STEP_MS)); left -= HudhudActing.MAX_STEP_MS }
            before = 0L
        }
    }
}

/**
 * The whole panel on its page: [head] at the top, [words] under it (they scroll when they are more than their room), him, the [chips], and [foot] at the
 * bottom. Everything stands where [HudhudRoom] says; he and his light are behind the words, and he says nothing to a screen reader.
 */
@Composable
internal fun HudhudPage(
    him: HudhudOnPage, light: HudhudScene.Light, busy: Boolean, modifier: Modifier = Modifier,
    head: @Composable () -> Unit, words: @Composable () -> Unit, chips: @Composable () -> Unit, foot: @Composable () -> Unit
) {
    val stage: @Composable () -> Unit = {
        HudhudGround(him, light)
        // the phone's finger rules, without the flight about the screen
        Box(Modifier.pointerInput(busy) {
            detectTapGestures(onTap = { if (!busy) him.clicks++ }, onLongPress = { if (!busy) him.ask(HudhudActing.Act.GREET) })
        })
    }
    Layout(contents = listOf(stage, head, words, chips, foot), modifier = modifier.fillMaxSize().clipToBounds()) { (scene, heads, said, asks, feet), constraints ->
        val wide = constraints.maxWidth
        val high = constraints.maxHeight
        fun line(most: Int) = Constraints(minWidth = wide, maxWidth = wide, maxHeight = most.coerceAtLeast(0))
        val top = heads.map { it.measure(line(high)) }
        val topHigh = top.maxOfOrNull { it.height } ?: 0
        val base = feet.map { it.measure(line(high - topHigh)) }
        val baseHigh = base.maxOfOrNull { it.height } ?: 0
        val row = asks.map { it.measure(line(minOf((high * HudhudRoom.CHIPS_SHARE).toInt(), high - topHigh - baseHigh))) }
        val rowHigh = row.maxOfOrNull { it.height } ?: 0
        val text = said.map { it.measure(line(HudhudRoom.words(high, topHigh, rowHigh, baseHigh))) }
        val at = HudhudRoom.lay(wide, high, density, topHigh, text.maxOfOrNull { it.height } ?: 0, rowHigh, baseHigh)
        val page = scene[0].measure(Constraints.fixed(wide, high))
        val touch = scene[1].measure(Constraints.fixed(at.side, at.side))
        layout(wide, high) {
            him.stand(wide / 2f, at.sole, at.side.toFloat())
            page.place(0, 0)
            touch.place((wide - at.side) / 2, at.birdTop)
            top.forEach { it.place(0, 0) }
            text.forEach { it.place(0, at.words) }
            row.forEach { it.place(0, at.chips) }
            base.forEach { it.place(0, at.foot) }
        }
    }
}

/** The page, his light, his shadow and himself, in one drawing. */
@Composable
private fun HudhudGround(him: HudhudOnPage, light: HudhudScene.Light) {
    val night = isDark()
    val paint = remember(night) { HudhudPagePaint(night) }
    // Off the screen (his settings are open in his place) he waits: no clock runs for what is not seen.
    DisposableEffect(him) { onDispose { him.stand(0f, 0f, 0f) } }
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        paint.page(this, him, light, him.lit)
        if (him.drawn > 0) paint.bird(this, him)
    }
}

/** Paints [HudhudScene]'s numbers on the computer. Used by the window's own thread only. */
internal class HudhudPagePaint(night: Boolean) {
    private val look = HudhudScene.look(night)

    // ---- the page and the light, painted small ----
    private var small: ImageBitmap? = null
    private var made: List<Any>? = null
    private val brush = Paint()
    private val pageColours = look.page.map { Color(it) }
    private val pageAt = HudhudScene.PAGE_AT.toList()
    private val softAt = HudhudScene.SOFT_AT.toList()

    /** The page with the [light] as it is at its step [lit]; with no room for him it is bare. */
    fun page(on: DrawScope, him: HudhudOnPage, light: HudhudScene.Light, lit: Int) {
        val size = on.size
        if (size.width < 1f || size.height < 1f) return
        val cell = CELL_DP * on.density
        val w = ceil(size.width / cell).toInt().coerceAtLeast(1)
        val h = ceil(size.height / cell).toInt().coerceAtLeast(1)
        val into = small?.takeIf { it.width == w && it.height == h } ?: ImageBitmap(w, h).also { small = it; made = null }
        val now = listOf(size, on.density, him.feetX, him.feetY, him.side > 0f, light, lit)
        if (now != made) {
            made = now
            val c = androidx.compose.ui.graphics.Canvas(into)
            c.save()
            c.scale(w / size.width, h / size.height)
            brush.shader = LinearGradientShader(Offset.Zero, Offset(0f, size.height), pageColours, pageAt)
            c.drawRect(Rect(Offset.Zero, size), brush)
            if (him.side > 0f) {
                val scale = minOf(size.width / on.density, HudhudScene.WIDE * HudhudScene.WIDEST) / HudhudScene.WIDE * on.density
                for (i in 0 until light.count) {
                    if (light.alpha[i] <= 0f || light.rx[i] <= 0f) continue
                    val whole = Color(light.colour(i))
                    val rx = light.rx[i] * scale
                    c.save()
                    // the light that rises is measured from the page's own foot
                    c.translate(him.feetX + light.x[i] * scale, (if (i == light.rising) size.height else him.feetY) + light.y[i] * scale)
                    c.scale(1f, light.ry[i] / light.rx[i])
                    brush.shader = RadialGradientShader(Offset.Zero, rx, HudhudScene.SOFT.map { whole.copy(alpha = whole.alpha * light.alpha[i] * it) }, softAt)
                    c.drawCircle(Offset.Zero, rx, brush)
                    c.restore()
                }
            }
            c.restore()
            brush.shader = null
        }
        on.drawImage(into, dstSize = IntSize(ceil(size.width).toInt(), ceil(size.height).toInt()), filterQuality = FilterQuality.Low)
    }

    // ---- him and his shadow ----
    private val n = HudhudScene.SHADE
    private val sole = n * HudhudRoom.SOLE
    private val him72 = ImageBitmap(n, n)
    private val px = IntArray(n * n)
    private val spare = IntArray(n * n)
    private val bytes = ByteArray(n * n * 4)
    private var shade: Image? = null
    private var shaded = -1

    /** His outline, small and soft, as black with its own alpha. */
    private fun shadow(him: HudhudOnPage, figure: HudhudFigure): Image {
        shade?.takeIf { shaded == him.shaded }?.let { return it }
        shaded = him.shaded
        val c = androidx.compose.ui.graphics.Canvas(him72).nativeCanvas
        c.clear(0)
        c.save()
        c.scale(n / HudhudFigure.SIDE.toFloat(), n / HudhudFigure.SIDE.toFloat())
        HudhudDesk.draw(c, him.acting.pose, figure)
        c.restore()
        him72.readPixels(px)
        HudhudScene.shade(px, spare, sole)
        // Black, so nothing but the alpha is written: the last byte of a dot in either order of the colours.
        for (i in px.indices) bytes[4 * i + 3] = (px[i] ushr 24).toByte()
        return Image.makeRaster(ImageInfo.makeN32Premul(n, n), bytes, n * 4).also { shade?.close(); shade = it }
    }

    fun bird(on: DrawScope, him: HudhudOnPage) {
        val figure = him.figure ?: return
        val side = him.side
        if (side <= 0f) return
        val rise = him.acting.pose.rise / HudhudFigure.SIDE
        val lies = shadow(him, figure)
        on.drawIntoCanvas { canvas ->
            val c = canvas.nativeCanvas
            c.save()
            c.translate(him.feetX, him.feetY)
            c.save()
            // it lies down on the ground from his feet, leaning to the right
            val k = side / n
            val high = HudhudScene.SHADE_HIGH * k
            c.concat(Matrix33(k, -HudhudScene.SHADE_LEAN * high, 0f, 0f, high, 0f, 0f, 0f, 1f))
            org.jetbrains.skia.Paint().use { paint ->
                paint.alpha = ((look.shadow ushr 24) * HudhudScene.shadeLeft(rise)).toInt().coerceIn(0, 255)
                c.drawImageRect(
                    lies, org.jetbrains.skia.Rect.makeWH(n.toFloat(), n.toFloat()), org.jetbrains.skia.Rect.makeXYWH(-n / 2f, -sole, n.toFloat(), n.toFloat()),
                    FilterMipmap(FilterMode.LINEAR, MipmapMode.NONE), paint, true
                )
            }
            c.restore()
            c.translate(-side / 2f, -side * HudhudRoom.SOLE)
            c.scale(side / HudhudFigure.SIDE, side / HudhudFigure.SIDE)
            HudhudDesk.draw(c, him.acting.pose, figure)
            c.restore()
        }
    }
}
