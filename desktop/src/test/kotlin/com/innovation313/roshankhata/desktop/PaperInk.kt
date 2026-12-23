package com.innovation313.roshankhata.desktop

import java.awt.BasicStroke
import java.awt.Color
import java.awt.Composite
import java.awt.Font
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.GraphicsConfiguration
import java.awt.Image
import java.awt.Paint
import java.awt.Rectangle
import java.awt.RenderingHints
import java.awt.Shape
import java.awt.Stroke
import java.awt.font.FontRenderContext
import java.awt.font.GlyphVector
import java.awt.font.TextLayout
import java.awt.geom.AffineTransform
import java.awt.geom.Line2D
import java.awt.geom.Rectangle2D
import java.awt.image.BufferedImage
import java.awt.image.BufferedImageOp
import java.awt.image.ImageObserver
import java.awt.image.RenderedImage
import java.awt.image.renderable.RenderableImage
import java.text.AttributedCharacterIterator

/**
 * A pen that draws as any other and keeps the OUTLINE of every line it writes, and of the boxes and rules it writes among
 * (23 Dec 2026, BC-2880): whatever paper is drawn with it can be asked which of its words touch. PosterInkTest does this
 * for the posters' canvas; this one is a plain Graphics2D, so every sheet and roll the computer prints can be held to it.
 */
internal class PaperInk(private val g: Graphics2D) : Graphics2D() {

    /** One line's ink on the page, in points, and where its letters stand. */
    class Line(val at: Double, val size: Double, var ink: java.awt.geom.Area) { var box: Rectangle2D = ink.bounds2D; var words = "" }
    class Box(val box: Rectangle2D, val order: Int)

    val lines = ArrayList<Line>()
    val boxes = ArrayList<Box>()
    val rules = ArrayList<Rectangle2D>()
    private var base = AffineTransform(g.transform)

    private fun page(s: Shape): Shape {
        val t = AffineTransform(base.createInverse()); t.concatenate(g.transform)
        return t.createTransformedShape(s)
    }

    private fun wrote(gv: GlyphVector, x: Float, y: Float, words: String = "") {
        val s = page(gv.getOutline(x, y))
        if (s.bounds2D.isEmpty) return
        val foot = page(Line2D.Float(x, y, x + 1f, y)).bounds2D.y
        val ink = java.awt.geom.Area(s)
        val last = lines.lastOrNull()
        // The runs of one line come one after the other on one foot.
        val gap = last?.let { maxOf(it.box.minX - ink.bounds2D.maxX, ink.bounds2D.minX - it.box.maxX) }
        if (last != null && kotlin.math.abs(last.at - foot) < 0.01 && gap!! < last.size * 0.9) {
            last.ink.add(ink); last.box = last.ink.bounds2D
        } else lines += Line(foot, gv.font.size2D.toDouble(), ink)
    }

    private fun filled(s: Shape) {
        val c = g.paint as? Color
        if (c != null && c.alpha < 20) return
        val b = page(s).bounds2D
        if (b.isEmpty) return
        if (b.height < 3.0) rules += b else if (s is Rectangle2D || s is java.awt.geom.RoundRectangle2D) boxes += Box(b, lines.size)
    }

    /** What is wrong on a page [w] by [h]: words that touch words, cross a rule, leave their box or the paper. */
    fun faults(w: Double, h: Double, air: Double = 0.3, edge: Double = 2.0): List<String> {
        val out = ArrayList<String>()
        fun at(l: Line) = "a line of ${l.size.toInt()} at ${l.box.x.toInt()},${l.at.toInt()} (ink ${l.box.minY.toInt()}..${l.box.maxY.toInt()})"
        for ((i, a) in lines.withIndex()) {
            if (a.box.minX < edge || a.box.maxX > w - edge || a.box.minY < edge || a.box.maxY > h - edge) out += "${at(a)} leaves the paper"
            for (b in lines.subList(i + 1, lines.size)) if (touch(a, b, air)) out += "${at(a)} touches ${at(b)}"
            for (r in rules) if (r.width > 20 && a.ink.intersects(r)) out += "${at(a)} crosses the rule at ${r.y.toInt()}"
            for (b in boxes) if (b.order <= i && b.box.contains(a.box.centerX, a.at - a.size * 0.25) && b.box.height < h * 0.5) {
                if (a.box.minY < b.box.minY - air || a.box.maxY > b.box.maxY + air) out += "${at(a)} leaves its box ${b.box.minY.toInt()}..${b.box.maxY.toInt()}"
            }
        }
        return out
    }

    private fun touch(a: Line, b: Line, air: Double): Boolean {
        val r = Rectangle2D.Double(a.box.x - air, a.box.y - air, a.box.width + 2 * air, a.box.height + 2 * air)
        if (!r.intersects(b.box)) return false
        val grown = java.awt.geom.Area(BasicStroke((air * 2).toFloat()).createStrokedShape(a.ink)).apply { add(a.ink); intersect(b.ink) }
        return !grown.isEmpty
    }

    override fun drawString(str: String, x: Int, y: Int) = drawString(str, x.toFloat(), y.toFloat())
    override fun drawString(str: String, x: Float, y: Float) { if (str.isNotEmpty()) TextLayout(str, g.font, g.fontRenderContext).draw(this, x, y) }
    override fun drawString(it: AttributedCharacterIterator, x: Int, y: Int) = drawString(it, x.toFloat(), y.toFloat())
    override fun drawString(it: AttributedCharacterIterator, x: Float, y: Float) = TextLayout(it, g.fontRenderContext).draw(this, x, y)
    override fun drawGlyphVector(gv: GlyphVector, x: Float, y: Float) { wrote(gv, x, y); g.drawGlyphVector(gv, x, y) }
    override fun draw(s: Shape) {
        val b = page(s).bounds2D
        if (b.height < 1.0 && b.width > 20) rules += Rectangle2D.Double(b.x, b.y - 0.2, b.width, 0.4)
        g.draw(s)
    }
    override fun fill(s: Shape) { filled(s); g.fill(s) }
    override fun fillRect(x: Int, y: Int, width: Int, height: Int) { filled(Rectangle(x, y, width, height)); g.fillRect(x, y, width, height) }
    override fun drawLine(x1: Int, y1: Int, x2: Int, y2: Int) = draw(Line2D.Float(x1.toFloat(), y1.toFloat(), x2.toFloat(), y2.toFloat()))

    override fun create(): Graphics = this
    override fun dispose() {}
    override fun drawImage(img: Image?, xform: AffineTransform?, obs: ImageObserver?) = g.drawImage(img, xform, obs)
    override fun drawImage(img: BufferedImage?, op: BufferedImageOp?, x: Int, y: Int) = g.drawImage(img, op, x, y)
    override fun drawRenderedImage(img: RenderedImage?, xform: AffineTransform?) = g.drawRenderedImage(img, xform)
    override fun drawRenderableImage(img: RenderableImage?, xform: AffineTransform?) = g.drawRenderableImage(img, xform)
    override fun hit(rect: Rectangle?, s: Shape?, onStroke: Boolean) = g.hit(rect, s, onStroke)
    override fun getDeviceConfiguration(): GraphicsConfiguration = g.deviceConfiguration
    override fun setComposite(comp: Composite?) { g.composite = comp }
    override fun setPaint(paint: Paint?) { g.paint = paint }
    override fun setStroke(s: Stroke?) { g.stroke = s }
    override fun setRenderingHint(k: RenderingHints.Key?, v: Any?) = g.setRenderingHint(k, v)
    override fun getRenderingHint(k: RenderingHints.Key?): Any? = g.getRenderingHint(k)
    override fun setRenderingHints(hints: MutableMap<*, *>?) = g.setRenderingHints(hints)
    override fun addRenderingHints(hints: MutableMap<*, *>?) = g.addRenderingHints(hints)
    override fun getRenderingHints(): RenderingHints = g.renderingHints
    override fun translate(x: Int, y: Int) = g.translate(x, y)
    override fun translate(tx: Double, ty: Double) = g.translate(tx, ty)
    override fun rotate(theta: Double) = g.rotate(theta)
    override fun rotate(theta: Double, x: Double, y: Double) = g.rotate(theta, x, y)
    override fun scale(sx: Double, sy: Double) = g.scale(sx, sy)
    override fun shear(shx: Double, shy: Double) = g.shear(shx, shy)
    override fun transform(t: AffineTransform?) = g.transform(t)
    override fun setTransform(t: AffineTransform?) { g.transform = t }
    override fun getTransform(): AffineTransform = g.transform
    override fun getPaint(): Paint? = g.paint
    override fun getComposite(): Composite? = g.composite
    override fun setBackground(color: Color?) { g.background = color }
    override fun getBackground(): Color? = g.background
    override fun getStroke(): Stroke? = g.stroke
    override fun clip(s: Shape?) = g.clip(s)
    override fun getFontRenderContext(): FontRenderContext = g.fontRenderContext
    override fun getColor(): Color? = g.color
    override fun setColor(c: Color?) { g.color = c }
    override fun setPaintMode() = g.setPaintMode()
    override fun setXORMode(c1: Color?) = g.setXORMode(c1)
    override fun getFont(): Font = g.font
    override fun setFont(font: Font?) { g.font = font }
    override fun getFontMetrics(f: Font?) = g.getFontMetrics(f)
    override fun getClipBounds(): Rectangle? = g.clipBounds
    override fun clipRect(x: Int, y: Int, width: Int, height: Int) = g.clipRect(x, y, width, height)
    override fun setClip(x: Int, y: Int, width: Int, height: Int) = g.setClip(x, y, width, height)
    override fun setClip(clip: Shape?) { g.clip = clip }
    override fun getClip(): Shape? = g.clip
    override fun copyArea(x: Int, y: Int, width: Int, height: Int, dx: Int, dy: Int) = g.copyArea(x, y, width, height, dx, dy)
    override fun clearRect(x: Int, y: Int, width: Int, height: Int) = g.clearRect(x, y, width, height)
    override fun drawRoundRect(x: Int, y: Int, width: Int, height: Int, a: Int, h: Int) = g.drawRoundRect(x, y, width, height, a, h)
    override fun fillRoundRect(x: Int, y: Int, width: Int, height: Int, a: Int, h: Int) = fill(java.awt.geom.RoundRectangle2D.Float(x.toFloat(), y.toFloat(), width.toFloat(), height.toFloat(), a.toFloat(), h.toFloat()))
    override fun drawOval(x: Int, y: Int, width: Int, height: Int) = g.drawOval(x, y, width, height)
    override fun fillOval(x: Int, y: Int, width: Int, height: Int) = g.fillOval(x, y, width, height)
    override fun drawArc(x: Int, y: Int, width: Int, height: Int, s: Int, a: Int) = g.drawArc(x, y, width, height, s, a)
    override fun fillArc(x: Int, y: Int, width: Int, height: Int, s: Int, a: Int) = g.fillArc(x, y, width, height, s, a)
    override fun drawPolyline(xs: IntArray?, ys: IntArray?, n: Int) = g.drawPolyline(xs, ys, n)
    override fun drawPolygon(xs: IntArray?, ys: IntArray?, n: Int) = g.drawPolygon(xs, ys, n)
    override fun fillPolygon(xs: IntArray?, ys: IntArray?, n: Int) = g.fillPolygon(xs, ys, n)
    override fun drawImage(img: Image?, x: Int, y: Int, o: ImageObserver?) = g.drawImage(img, x, y, o)
    override fun drawImage(img: Image?, x: Int, y: Int, w: Int, h: Int, o: ImageObserver?) = g.drawImage(img, x, y, w, h, o)
    override fun drawImage(img: Image?, x: Int, y: Int, c: Color?, o: ImageObserver?) = g.drawImage(img, x, y, c, o)
    override fun drawImage(img: Image?, x: Int, y: Int, w: Int, h: Int, c: Color?, o: ImageObserver?) = g.drawImage(img, x, y, w, h, c, o)
    override fun drawImage(img: Image?, a: Int, b: Int, c: Int, d: Int, e: Int, f: Int, h: Int, i: Int, o: ImageObserver?) = g.drawImage(img, a, b, c, d, e, f, h, i, o)
    override fun drawImage(img: Image?, a: Int, b: Int, c: Int, d: Int, e: Int, f: Int, h: Int, i: Int, col: Color?, o: ImageObserver?) = g.drawImage(img, a, b, c, d, e, f, h, i, col, o)
}
