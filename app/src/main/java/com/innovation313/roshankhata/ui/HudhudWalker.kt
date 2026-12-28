package com.innovation313.roshankhata.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import com.innovation313.roshankhata.data.HudhudGait
import kotlin.concurrent.thread
import kotlin.math.hypot

/** Him side on, in pieces, as [HudhudGait] has him now: the far leg, the near leg, his body over both. */
internal class HudhudWalker {

    /** A piece and where it stands in his 512 units. */
    private class Piece(val file: String, x: Float, y: Float, w: Float, h: Float) {
        val at = RectF(x, y, x + w, y + h)
        var picture: Bitmap? = null
    }

    private val body = Piece("walk_body", 13f, 55f, 385f, 421f)
    private val nearShank = Piece("walk_near_shank", 186f, 431f, 32f, 51f)
    private val nearFoot = Piece("walk_near_foot", 166f, 475f, 65f, 25f)
    private val farShank = Piece("walk_far_shank", 251f, 431f, 52f, 49f)
    private val farFoot = Piece("walk_far_foot", 263f, 473f, 77f, 18f)
    private val all = listOf(body, nearShank, nearFoot, farShank, farFoot)
    private var asked = false
    private val turn = Matrix()

    val ready: Boolean get() = all.all { it.picture != null }

    fun read(context: Context, then: () -> Unit) {
        if (asked) return
        asked = true
        val assets = context.applicationContext.assets
        thread(name = "hudhud-walk", isDaemon = true) {
            // One that cannot be read leaves him hopping as he did: nothing else is lost.
            val got = decode(assets)
            if (got != null) Handler(Looper.getMainLooper()).post {
                all.zip(got).forEach { (p, b) -> p.picture = b }
                then()
            }
        }
    }

    @androidx.annotation.WorkerThread
    private fun decode(assets: android.content.res.AssetManager): List<Bitmap?>? = try {
        all.map { p -> assets.open("hudhud/bird/${p.file}.webp").use { BitmapFactory.decodeStream(it) } }
    } catch (e: Exception) { null } catch (e: OutOfMemoryError) { null }

    fun draw(canvas: Canvas, pose: HudhudGait.Pose, paint: Paint) {
        paint.alpha = 255
        leg(canvas, HudhudGait.FAR, pose.far, pose.dip, farShank, farFoot, paint)
        leg(canvas, HudhudGait.NEAR, pose.near, pose.dip, nearShank, nearFoot, paint)
        canvas.save()
        canvas.translate(0f, -pose.dip)
        put(canvas, body, paint)
        canvas.restore()
    }

    private fun leg(canvas: Canvas, rest: HudhudGait.Leg, foot: HudhudGait.Foot, dip: Float, shank: Piece, toes: Piece, paint: Paint) {
        val kneeY = rest.kneeY - dip
        val vx = rest.ankleX - rest.kneeX
        val vy = rest.ankleY - rest.kneeY
        val wx = foot.ankleX - rest.kneeX
        val wy = foot.ankleY - kneeY
        val v = hypot(vx, vy)
        val w = hypot(wx, wy)
        // knee to ankle goes where the step has it, as long as that is; across it keeps its width
        val from = floatArrayOf(rest.kneeX, rest.kneeY, rest.ankleX, rest.ankleY, rest.kneeX - vy / v, rest.kneeY + vx / v)
        val to = floatArrayOf(rest.kneeX, kneeY, foot.ankleX, foot.ankleY, rest.kneeX - wy / w, kneeY + wx / w)
        turn.setPolyToPoly(from, 0, to, 0, 3)
        canvas.save()
        canvas.concat(turn)
        put(canvas, shank, paint)
        canvas.restore()
        turn.setRotate(foot.toes, rest.ankleX, rest.ankleY)
        turn.postTranslate(foot.ankleX - rest.ankleX, foot.ankleY - rest.ankleY)
        canvas.save()
        canvas.concat(turn)
        put(canvas, toes, paint)
        canvas.restore()
    }

    private fun put(canvas: Canvas, piece: Piece, paint: Paint) {
        piece.picture?.let { canvas.drawBitmap(it, null, piece.at, paint) }
    }
}
