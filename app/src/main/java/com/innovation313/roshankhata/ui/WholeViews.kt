package com.innovation313.roshankhata.ui

import android.content.Context
import android.text.TextPaint
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import android.widget.TextView
import androidx.appcompat.widget.AppCompatTextView
import com.google.android.material.button.MaterialButton
import kotlin.math.ceil

/**
 * A figure of money, or a word that must not lose a part, drawn whole in whatever width it is given ([WholeFit]). In a
 * layout it takes the place of a TextView with maxLines="1" and auto-size. The size asked for (textSize) is the one it has
 * wherever it fits.
 */
class WholeTextView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null, style: Int = android.R.attr.textViewStyle) :
    AppCompatTextView(context, attrs, style) {
    // Set after TextView's own constructor, which already sets the text: until then this is null and nothing is fitted.
    private var fit: WholeText? = WholeText(this)

    override fun setTextSize(unit: Int, size: Float) { super.setTextSize(unit, size); fit?.sized() }
    override fun onTextChanged(text: CharSequence?, start: Int, before: Int, after: Int) { super.onTextChanged(text, start, before, after); fit?.changed() }
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) { fit?.measure(widthMeasureSpec); super.onMeasure(widthMeasureSpec, heightMeasureSpec) }
}

/** The same for a button: "I gave" and "I got" say which way money moved, so neither ever loses a word. */
class WholeButton @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null, style: Int = com.google.android.material.R.attr.materialButtonStyle) :
    MaterialButton(context, attrs, style) {
    private var fit: WholeText? = WholeText(this)

    override fun setTextSize(unit: Int, size: Float) { super.setTextSize(unit, size); fit?.sized() }
    override fun onTextChanged(text: CharSequence?, start: Int, before: Int, after: Int) { super.onTextChanged(text, start, before, after); fit?.changed() }
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) { fit?.measure(widthMeasureSpec); super.onMeasure(widthMeasureSpec, heightMeasureSpec) }
}

/** What the two views above share. */
internal class WholeText(private val view: TextView) {
    private var design = view.textSize
    private var fitting = false
    private val paint = TextPaint()

    init { view.ellipsize = null }

    /** Somebody else set the size: that is the designed one from now on. */
    fun sized() { if (!fitting) design = view.textSize }

    /** A box of a fixed width is not measured again for a new text by itself. */
    fun changed() = view.requestLayout()

    fun measure(widthSpec: Int) {
        if (View.MeasureSpec.getMode(widthSpec) == View.MeasureSpec.UNSPECIFIED) return
        val room = View.MeasureSpec.getSize(widthSpec) - view.compoundPaddingLeft - view.compoundPaddingRight
        val metrics = view.resources.displayMetrics
        fun sp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, metrics)
        // As it is drawn: a button in capitals is wider than its word.
        val shown = (view.transformationMethod?.getTransformation(view.text, view) ?: view.text).toString()
        paint.set(view.paint)
        val fit = WholeFit.of(shown, room.toFloat(), design, sp(FLOOR_SP), sp(STEP_SP)) { t, size ->
            paint.textSize = size
            ceil(paint.measureText(t))
        }
        fitting = true
        if (view.textSize != fit.size) view.setTextSize(TypedValue.COMPLEX_UNIT_PX, fit.size)
        // Past one line there is no limit: a limit is what hid the figure.
        val lines = if (fit.lines == 1) 1 else Int.MAX_VALUE
        if (view.maxLines != lines) view.maxLines = lines
        fitting = false
    }

    private companion object {
        const val FLOOR_SP = 12f
        const val STEP_SP = 0.5f
    }
}
