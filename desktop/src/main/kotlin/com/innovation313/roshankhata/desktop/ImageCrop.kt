package com.innovation313.roshankhata.desktop

import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.screens.LocalRoshanColors
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.word
import java.awt.Rectangle
import java.awt.image.BufferedImage

/**
 * The first guess at a crop, as the phone's ImageCrop starts from one: the
 * ink on a signature, stamp or QR photo (everything not near-white and not
 * transparent), with a little margin; the whole picture when nothing stands
 * out. The owner then corrects it — a guess is never trusted outright.
 */
object InkBounds {
    fun of(img: BufferedImage): Rectangle {
        var minX = img.width; var minY = img.height; var maxX = -1; var maxY = -1
        val step = maxOf(1, maxOf(img.width, img.height) / 800)
        for (y in 0 until img.height step step) for (x in 0 until img.width step step) {
            val p = img.getRGB(x, y)
            val a = (p ushr 24) and 0xFF
            val lum = (((p shr 16) and 0xFF) * 299 + ((p shr 8) and 0xFF) * 587 + (p and 0xFF) * 114) / 1000
            if (a > 32 && lum < 180) {
                if (x < minX) minX = x; if (y < minY) minY = y
                if (x > maxX) maxX = x; if (y > maxY) maxY = y
            }
        }
        if (maxX < 0) return Rectangle(0, 0, img.width, img.height)
        val pad = (maxOf(maxX - minX, maxY - minY) * 0.04).toInt() + step
        val l = (minX - pad).coerceAtLeast(0); val t = (minY - pad).coerceAtLeast(0)
        val r = (maxX + pad).coerceAtMost(img.width); val b = (maxY + pad).coerceAtMost(img.height)
        return Rectangle(l, t, maxOf(1, r - l), maxOf(1, b - t))
    }
}

/** The crop's corners and its whole box: what is dragged, or moved with the arrow keys. */
internal const val CROP_WHOLE = 4

/** The crop box in the picture's own pixels. */
internal data class CropBox(val l: Float, val t: Float, val r: Float, val b: Float) {
    /** [handle] (0..3: top-left, top-right, bottom-left, bottom-right; [CROP_WHOLE]) moved by [dx], [dy], inside a picture [w] x [h]. */
    fun moved(handle: Int, dx: Float, dy: Float, w: Float, h: Float, min: Float = CROP_MIN): CropBox = when (handle) {
        0 -> copy(l = near(l + dx, r, min), t = near(t + dy, b, min))
        1 -> copy(r = far(r + dx, l, w, min), t = near(t + dy, b, min))
        2 -> copy(l = near(l + dx, r, min), b = far(b + dy, t, h, min))
        3 -> copy(r = far(r + dx, l, w, min), b = far(b + dy, t, h, min))
        CROP_WHOLE -> {
            val mx = dx.coerceIn(-l, w - r)
            val my = dy.coerceIn(-t, h - b)
            CropBox(l + mx, t + my, r + mx, b + my)
        }
        else -> this
    }

    // A box or a picture under [min] at the edge has no room to be smaller (23 Dec 2026, R6b-56): it stands, where the
    // empty range threw out of the drag.
    private fun near(v: Float, far: Float, min: Float) = v.coerceIn(0f, (far - min).coerceAtLeast(0f))
    private fun far(v: Float, near: Float, most: Float, min: Float) = v.coerceIn((near + min).coerceAtMost(most), most)

    /** What the pointer at ([x], [y]) takes hold of, the picture drawn at [scale]: a corner within [reach], else the box, else -1. */
    fun hit(x: Float, y: Float, scale: Float, reach: Float): Int {
        val near = listOf(l to t, r to t, l to b, r to b).map { (cx, cy) -> kotlin.math.hypot(cx * scale - x, cy * scale - y) }
        val nearest = near.indices.minByOrNull { near[it] } ?: return -1
        return when {
            near[nearest] < reach -> nearest
            x in l * scale..r * scale && y in t * scale..b * scale -> CROP_WHOLE
            else -> -1
        }
    }
}

/** The smallest side a crop may have, in the picture's pixels. */
internal const val CROP_MIN = 16f

/**
 * The phone's Adjust crop screen: the picture with a box over it; drag a
 * corner to resize, drag inside to move; outside the box is dimmed.
 * [start]: where the box begins (InkBounds, or the whole picture for a logo).
 */
@Composable
fun CropWindowContent(source: BufferedImage, start: Rectangle, onUse: (BufferedImage) -> Unit, onCancel: () -> Unit) {
    val c = LocalRoshanColors.current
    val bitmap = remember(source) { source.toComposeImageBitmap() }
    val maxW = source.width.toFloat()
    val maxH = source.height.toFloat()
    var box by remember { mutableStateOf(CropBox(start.x.toFloat(), start.y.toFloat(), (start.x + start.width).toFloat(), (start.y + start.height).toFloat())) }
    // What the mouse drags now (-1: nothing), and what the arrow keys move: the last one held, the whole box to begin with.
    var handle by remember { mutableIntStateOf(-1) }
    var chosen by remember { mutableIntStateOf(CROP_WHOLE) }
    val focus = rememberFocusFirstEmpty(false)
    /** The keyboard's way (RK-286): arrows move what is chosen (Shift: ten times as far), Space goes on to the next corner. */
    fun onKey(e: KeyEvent): Boolean {
        if (e.type != KeyEventType.KeyDown) return false
        val step = maxOf(1f, maxOf(maxW, maxH) / 400f) * (if (e.isShiftPressed) 10f else 1f)
        when (e.key) {
            Key.DirectionLeft -> box = box.moved(chosen, -step, 0f, maxW, maxH)
            Key.DirectionRight -> box = box.moved(chosen, step, 0f, maxW, maxH)
            Key.DirectionUp -> box = box.moved(chosen, 0f, -step, maxW, maxH)
            Key.DirectionDown -> box = box.moved(chosen, 0f, step, maxW, maxH)
            Key.Spacebar -> chosen = (chosen + 1) % (CROP_WHOLE + 1)
            else -> return false
        }
        return true
    }
    Column(Modifier.fillMaxSize().background(c.surface).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(word(W.adjust_crop_title), color = c.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(word(W.adjust_crop_hint), color = c.textMuted, fontSize = 13.sp)
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val density = LocalDensity.current
            val scale = minOf(constraints.maxWidth / maxW, constraints.maxHeight / maxH)
            val w = maxW * scale
            val h = maxH * scale
            // Of the hand, not of the screen's pixels: on a scaled screen 28 px was a third smaller (RK-244).
            val reach = with(density) { 24.dp.toPx() }
            val dot = with(density) { 7.dp.toPx() }
            Canvas(
                Modifier.size(with(density) { w.toDp() }, with(density) { h.toDp() })
                    .focusRequester(focus[0]).onKeyEvent(::onKey).focusable()
                    .pointerInput(scale) {
                        detectDragGestures(
                            onDragStart = { p ->
                                handle = box.hit(p.x, p.y, scale, reach)
                                if (handle >= 0) chosen = handle
                            },
                            onDragEnd = { handle = -1 },
                            onDragCancel = { handle = -1 }
                        ) { change, d ->
                            change.consume()
                            box = box.moved(handle, d.x / scale, d.y / scale, maxW, maxH)
                        }
                    }
            ) {
                drawImage(bitmap, dstSize = IntSize(w.toInt(), h.toInt()))
                val dim = Color.Black.copy(alpha = 0.45f)
                val x0 = box.l * scale
                val y0 = box.t * scale
                val x1 = box.r * scale
                val y1 = box.b * scale
                drawRect(dim, Offset.Zero, Size(w, y0))
                drawRect(dim, Offset(0f, y1), Size(w, h - y1))
                drawRect(dim, Offset(0f, y0), Size(x0, y1 - y0))
                drawRect(dim, Offset(x1, y0), Size(w - x1, y1 - y0))
                drawRect(Color.White, Offset(x0, y0), Size(x1 - x0, y1 - y0), style = Stroke(2f))
                listOf(Offset(x0, y0), Offset(x1, y0), Offset(x0, y1), Offset(x1, y1)).forEachIndexed { i, at ->
                    // The corner the arrow keys move is the gold one; none is while they move the whole box.
                    drawCircle(if (i == chosen) Color(0xFFF3C552) else Color.White, dot, at)
                    drawCircle(Color(0xFF1B5E3A), dot, at, style = Stroke(2f))
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)) {
            CancelButton(onCancel, kind = ButtonKind.STANDARD)
            FillButton(word(W.adjust_crop_use), Look.accent) {
                val x = box.l.toInt().coerceIn(0, source.width - 1)
                val y = box.t.toInt().coerceIn(0, source.height - 1)
                val cw = (box.r.toInt() - x).coerceIn(1, source.width - x)
                val ch = (box.b.toInt() - y).coerceIn(1, source.height - y)
                onUse(source.getSubimage(x, y, cw, ch))
            }
        }
    }
}
