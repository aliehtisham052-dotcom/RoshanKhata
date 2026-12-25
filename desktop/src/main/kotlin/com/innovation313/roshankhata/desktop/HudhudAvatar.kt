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
import com.innovation313.roshankhata.data.HudhudFace
import com.innovation313.roshankhata.data.HudhudPicture
import com.innovation313.roshankhata.data.HudhudRig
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
 * Hudhud on the computer's panel (24 Dec 2026): the phone's own pictures and the phone's own acting ([HudhudActing], [HudhudActChoice], [HudhudRig]), smaller and
 * without a voice. He thinks while the book is read, then does what belongs to the answer; the answer never waits for him. No perch and no flight about the panel: those are the phone's.
 * A click, two, three or a held button get the phone's acts (25 Dec 2026).
 */
object HudhudDesk {
    const val SIZE_DP = 84

    /** The corners of the mesh, made up to whole threes: the canvas takes no other number. */
    private const val POINTS = (HudhudRig.CORNERS + 2) / 3 * 3

    private class Look(val shader: Shader, val texture: Array<Point>)

    private val looks = java.util.concurrent.ConcurrentHashMap<HudhudPicture, Look>()

    /** A picture among the program's own files, read once. */
    fun bytes(p: HudhudPicture): ByteArray? = HudhudDesk::class.java.classLoader.getResourceAsStream(p.file)?.use { it.readBytes() }

    private fun look(p: HudhudPicture): Look? = looks[p] ?: bytes(p)?.let { b ->
        val image = Image.makeFromEncoded(b)
        val texture = Array(POINTS) { n ->
            val i = n.coerceAtMost(HudhudRig.CORNERS - 1)
            Point(image.width * (i % (HudhudRig.COLS + 1)).toFloat() / HudhudRig.COLS, image.height * (i / (HudhudRig.COLS + 1)).toFloat() / HudhudRig.ROWS)
        }
        Look(image.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, FilterMipmap(FilterMode.LINEAR, MipmapMode.LINEAR), null), texture).also { looks[p] = it }
    }

    /** Read before he needs them, off the screen's thread. */
    fun prepare() { for (p in HudhudFace.FIRST) look(p) }

    /** What he does with [card], the answer to [ask]; the phone's rule. */
    fun act(ask: Hudhud.Ask?, card: AnswerCard): HudhudActing.Act =
        HudhudActChoice.of(ask, HudhudActChoice.Card(card.mood, card.figure, card.rows.size, card.choice, card.reverent, card.greets))

    /** Two triangles for each cell of the mesh. */
    private val CELLS = ShortArray(HudhudRig.COLS * HudhudRig.ROWS * 6).also { out ->
        var n = 0
        val wide = HudhudRig.COLS + 1
        for (r in 0 until HudhudRig.ROWS) for (c in 0 until HudhudRig.COLS) {
            val a = r * wide + c
            for (v in intArrayOf(a, a + 1, a + wide, a + 1, a + wide + 1, a + wide)) out[n++] = v.toShort()
        }
    }

    /** Draws him as [pose] says on [canvas], 512 of its units to a side. */
    fun draw(canvas: org.jetbrains.skia.Canvas, pose: HudhudActing.Pose, rig: HudhudRig, corners: FloatArray) {
        fun mesh(like: HudhudActing.Layer, what: HudhudPicture, on: HudhudPicture, alpha: Float) {
            val look = look(what) ?: return
            val layer = HudhudActing.Layer(what).also { it.bend = like.bend; it.dx = like.dx; it.dy = like.dy; it.mirrored = like.mirrored }
            rig.corners(layer, pose, corners, on)
            val at = Array(POINTS) { n -> val i = n.coerceAtMost(HudhudRig.CORNERS - 1); Point(corners[2 * i], corners[2 * i + 1]) }
            Paint().use { paint ->
                paint.shader = look.shader
                paint.alpha = (alpha * 255f + 0.5f).toInt().coerceIn(0, 255)
                canvas.drawTriangles(at, null, look.texture, CELLS, BlendMode.MODULATE, paint)
            }
        }
        for (layer in if (pose.changing) listOf(pose.under, pose.over) else listOf(pose.under)) {
            if (layer.alpha <= 0f) continue
            val p = layer.picture
            mesh(layer, HudhudFace.speaking(p, pose.beak), p, layer.alpha)
            HudhudFace.beak(p, pose.beak)?.let { mesh(layer, it, p, layer.alpha) }
            if (HudhudFace.lids(p, pose.lid)) mesh(layer, HudhudFace.shut(p), p, layer.alpha * pose.lid)
        }
    }
}

private const val CLICKS_MS = 320L

/** [busy]: a question is being worked out. [card] is the answer on show and [ask] what it answers. He says nothing to a screen reader: the answer does. */
@Composable
fun HudhudAvatar(busy: Boolean, card: AnswerCard, ask: Hudhud.Ask?, modifier: Modifier = Modifier) {
    val acting = remember { HudhudActing(System.nanoTime().toInt() or 1) }
    val rig = remember { HudhudRig() }
    val corners = remember { FloatArray(HudhudRig.CORNERS * 2) }
    var drawn by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { HudhudDesk.prepare() } }
    // Clicks on him, counted until the mouse rests; [touch] is what the last count asked for, [answered] the last one he did.
    var clicks by remember { mutableIntStateOf(0) }
    var touch by remember { mutableStateOf<Pair<Int, HudhudActing.Act>?>(null) }
    var answered by remember { mutableIntStateOf(0) }
    var serial by remember { mutableIntStateOf(0) }
    LaunchedEffect(clicks) {
        if (clicks == 0) return@LaunchedEffect
        delay(CLICKS_MS)
        touch = ++serial to when (clicks) { 1 -> HudhudActing.Act.FLY; 2 -> HudhudActing.Act.HOP; else -> HudhudActing.Act.DANCE }
        clicks = 0
    }
    LaunchedEffect(busy, card, touch) {
        val asked = touch
        if (busy) acting.doing(HudhudActing.Doing.THINK)
        else {
            acting.doing(HudhudActing.Doing.REST)
            if (asked != null && asked.first != answered) { answered = asked.first; acting.play(asked.second) } else acting.play(HudhudDesk.act(ask, card))
        }
        // a test holds the clock: he stands as he would end up
        if (currentCoroutineContext()[InfiniteAnimationPolicy] != null) { acting.settle(); drawn++; return@LaunchedEffect }
        var before = 0L
        while (true) {
            val now = androidx.compose.runtime.withFrameNanos { it }
            var wait = acting.step(if (before == 0L) 16f else (now - before) / 1_000_000f)
            before = now
            drawn++
            if (wait == HudhudActing.STILL) return@LaunchedEffect
            if (wait > 0f) {
                // between two breaths nothing is drawn
                delay(wait.toLong())
                while (wait > 0f) { acting.step(minOf(wait, HudhudActing.MAX_STEP_MS)); wait -= HudhudActing.MAX_STEP_MS }
                before = 0L
            }
        }
    }
    Canvas(modifier.size(HudhudDesk.SIZE_DP.dp).pointerInput(busy) {
        // the phone's finger rules, without the flight about the screen
        detectTapGestures(onTap = { if (!busy) clicks++ }, onLongPress = { if (!busy) { clicks = 0; touch = ++serial to HudhudActing.Act.GREET } })
    }) {
        if (drawn < 0) return@Canvas
        drawIntoCanvas { c ->
            val canvas = c.nativeCanvas
            canvas.save()
            canvas.scale(size.width / HudhudRig.SIDE, size.height / HudhudRig.SIDE)
            HudhudDesk.draw(canvas, acting.pose, rig, corners)
            canvas.restore()
        }
    }
}
