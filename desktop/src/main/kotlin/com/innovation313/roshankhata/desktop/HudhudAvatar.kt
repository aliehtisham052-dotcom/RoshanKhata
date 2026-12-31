package com.innovation313.roshankhata.desktop

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.InfiniteAnimationPolicy
import androidx.compose.ui.unit.dp
import com.innovation313.roshankhata.data.AnswerCard
import com.innovation313.roshankhata.data.Hudhud
import com.innovation313.roshankhata.data.HudhudActChoice
import com.innovation313.roshankhata.data.HudhudActing
import com.innovation313.roshankhata.data.HudhudFigure
import com.innovation313.roshankhata.data.HudhudPack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Point
import org.jetbrains.skia.Shader

/**
 * Hudhud on the computer's panel (24 Dec 2026): the phone's own pictures and the phone's own acting ([HudhudActing], [HudhudActChoice], [HudhudFigure]), smaller and
 * without a voice. He thinks while the book is read, then does what belongs to the answer; the answer never waits for him. No perch and no flight about the panel: those are the phone's.
 * A click, two, three or a held button get the phone's acts (25 Dec 2026).
 */
object HudhudDesk {
    const val SIZE_DP = 84

    /** The corners of the mesh, made up to whole threes: the canvas takes no other number. */
    private const val POINTS = (HudhudFigure.CORNERS + 2) / 3 * 3

    private class Look(val shader: Shader, val texture: Array<Point>)

    private val looks = java.util.concurrent.ConcurrentHashMap<String, Look>()

    /** His pack among the program's own files, read once; null if it is not there. */
    val pack: HudhudPack? by lazy { runCatching { HudhudDesk::class.java.classLoader.getResourceAsStream(HudhudPack.FILE)?.use { HudhudPack.read(it) } }.getOrNull() }

    private fun look(name: String): Look? = looks[name] ?: pack?.let { all -> all.piece(name)?.let { all.picture(it) } }?.let { b ->
        val image = Image.makeFromEncoded(b)
        val texture = Array(POINTS) { n ->
            val i = n.coerceAtMost(HudhudFigure.CORNERS - 1)
            Point(image.width * (i % (HudhudFigure.COLS + 1)).toFloat() / HudhudFigure.COLS, image.height * (i / (HudhudFigure.COLS + 1)).toFloat() / HudhudFigure.ROWS)
        }
        Look(image.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, FilterMipmap(FilterMode.LINEAR, MipmapMode.LINEAR), null), texture).also { looks[name] = it }
    }

    /** Read before he needs them, off the screen's thread. */
    fun prepare() { for (n in HudhudFigure.FIRST) look(n) }

    /** What he does with [card], the answer to [ask]; the phone's rule. */
    fun act(ask: Hudhud.Ask?, card: AnswerCard): HudhudActing.Act =
        HudhudActChoice.of(ask, HudhudActChoice.Card(card.mood, card.figure, card.rows.size, card.choice, card.reverent, card.greets))

    /** Two triangles for each cell of the mesh. */
    private val CELLS = ShortArray(HudhudFigure.COLS * HudhudFigure.ROWS * 6).also { out ->
        var n = 0
        val wide = HudhudFigure.COLS + 1
        for (r in 0 until HudhudFigure.ROWS) for (c in 0 until HudhudFigure.COLS) {
            val a = r * wide + c
            for (v in intArrayOf(a, a + 1, a + wide, a + 1, a + wide + 1, a + wide)) out[n++] = v.toShort()
        }
    }

    /** Draws him as [pose] says on [canvas], 512 of its units to a side. */
    fun draw(canvas: org.jetbrains.skia.Canvas, pose: HudhudFigure.Pose, figure: HudhudFigure) {
        figure.lay(pose)
        for (k in 0 until figure.count) {
            val part = figure[k]
            val look = look(part.name) ?: continue
            val at = Array(POINTS) { n -> val i = n.coerceAtMost(HudhudFigure.CORNERS - 1); Point(part.corners[2 * i], part.corners[2 * i + 1]) }
            Paint().use { paint ->
                paint.shader = look.shader
                paint.alpha = (part.alpha * 255f + 0.5f).toInt().coerceIn(0, 255)
                canvas.drawTriangles(at, null, look.texture, CELLS, BlendMode.MODULATE, paint)
            }
        }
    }
}

/** He, going on for as long as something of him moves; [drawn] is told of every new pose. */
private suspend fun goOn(acting: HudhudActing, drawn: () -> Unit) {
    // a test holds the clock: he stands as he would end up
    if (currentCoroutineContext()[InfiniteAnimationPolicy] != null) { acting.settle(); drawn(); return }
    var before = 0L
    while (true) {
        val now = androidx.compose.runtime.withFrameNanos { it }
        var wait = acting.step(if (before == 0L) 16f else (now - before) / 1_000_000f)
        before = now
        drawn()
        if (wait == HudhudActing.STILL) return
        if (wait > 0f) {
            // between two breaths nothing is drawn
            delay(wait.toLong())
            while (wait > 0f) { acting.step(minOf(wait, HudhudActing.MAX_STEP_MS)); wait -= HudhudActing.MAX_STEP_MS }
            before = 0L
        }
    }
}

/** Him, [sizeDp] square, doing [act] each time [serial] changes. He says nothing to a screen reader. */
@Composable
fun HudhudFigureView(act: HudhudActing.Act, sizeDp: Int, serial: Int, modifier: Modifier = Modifier, onTap: () -> Unit = {}) {
    val acting = remember { HudhudActing(System.nanoTime().toInt() or 1) }
    var figure by remember { mutableStateOf<HudhudFigure?>(null) }
    var drawn by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        val pack = withContext(Dispatchers.IO) { HudhudDesk.prepare(); HudhudDesk.pack } ?: return@LaunchedEffect
        acting.pack = pack
        figure = HudhudFigure(pack)
    }
    LaunchedEffect(figure, act, serial) {
        if (figure == null) return@LaunchedEffect
        acting.play(act)
        goOn(acting) { drawn++ }
    }
    val tap by rememberUpdatedState(onTap)
    Canvas(modifier.size(sizeDp.dp).pointerInput(Unit) { detectTapGestures(onTap = { tap() }) }) {
        if (drawn < 0) return@Canvas
        val him = figure ?: return@Canvas
        drawIntoCanvas { c ->
            val canvas = c.nativeCanvas
            canvas.save()
            canvas.scale(size.width / HudhudFigure.SIDE, size.height / HudhudFigure.SIDE)
            HudhudDesk.draw(canvas, acting.pose, him)
            canvas.restore()
        }
    }
}

private const val CLICKS_MS = 320L

/** [busy]: a question is being worked out. [card] is the answer on show and [ask] what it answers. He says nothing to a screen reader: the answer does. */
@Composable
fun HudhudAvatar(busy: Boolean, card: AnswerCard, ask: Hudhud.Ask?, modifier: Modifier = Modifier) {
    val acting = remember { HudhudActing(System.nanoTime().toInt() or 1) }
    var figure by remember { mutableStateOf<HudhudFigure?>(null) }
    var drawn by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        val pack = withContext(Dispatchers.IO) { HudhudDesk.prepare(); HudhudDesk.pack } ?: return@LaunchedEffect
        acting.pack = pack
        figure = HudhudFigure(pack)
    }
    // Clicks on him, counted until the mouse rests; [touch] is what the last count asked for, [answered] the last one he did.
    var clicks by remember { mutableIntStateOf(0) }
    var touch by remember { mutableStateOf<Pair<Int, HudhudActing.Act>?>(null) }
    var answered by remember { mutableIntStateOf(0) }
    var serial by remember { mutableIntStateOf(0) }
    LaunchedEffect(clicks) {
        if (clicks == 0) return@LaunchedEffect
        delay(CLICKS_MS)
        touch = ++serial to when (clicks) { 1 -> HudhudActing.Act.HOP; 2 -> HudhudActing.Act.TICKLE; else -> HudhudActing.Act.DANCE }
        clicks = 0
    }
    LaunchedEffect(figure, busy, card, touch) {
        if (figure == null) return@LaunchedEffect
        val asked = touch
        if (busy) acting.doing(HudhudActing.Doing.THINK)
        else {
            acting.doing(HudhudActing.Doing.REST)
            if (asked != null && asked.first != answered) { answered = asked.first; acting.play(asked.second) } else acting.play(HudhudDesk.act(ask, card))
        }
        goOn(acting) { drawn++ }
    }
    Canvas(modifier.size(HudhudDesk.SIZE_DP.dp).pointerInput(busy) {
        // the phone's finger rules, without the flight about the screen
        detectTapGestures(onTap = { if (!busy) clicks++ }, onLongPress = { if (!busy) { clicks = 0; touch = ++serial to HudhudActing.Act.GREET } })
    }) {
        if (drawn < 0) return@Canvas
        val him = figure ?: return@Canvas
        drawIntoCanvas { c ->
            val canvas = c.nativeCanvas
            canvas.save()
            canvas.scale(size.width / HudhudFigure.SIDE, size.height / HudhudFigure.SIDE)
            HudhudDesk.draw(canvas, acting.pose, him)
            canvas.restore()
        }
    }
}
