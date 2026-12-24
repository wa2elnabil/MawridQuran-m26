
package com.mawrid.quran.ui.screens.reader

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.ceil

/**
 * One printed mushaf line, laid out exactly once (same RTL shaping as a TextView) and drawn centred.
 *
 * Replaces a single-line RTL TextView: that widget scrolls horizontally and only brings its text into view
 * right before drawing, so pages composed off-screen during fast swiping could show blank lines.
 * This view never scrolls. It does not wrap, reorder or edit the text; [scaleX] stretches the whole
 * line uniformly (words, spaces and marks alike) so justified lines end flush.
 *
 * The complete line is exposed as an accessibility description. This preserves the custom
 * QPC rendering while allowing screen readers to identify and read the Quran text.
 */
class QpcLineView(context: Context) : View(context) {

    private val paint = TextPaint(
        Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG
    )
    private var text: CharSequence = ""
    private var textLayout: Layout? = null
    private var onTapOffset: ((Int) -> Unit)? = null
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
    }

    fun bind(
        text: CharSequence,
        face: Typeface?,
        textPx: Float,
        scaleX: Float,
        color: Int,
        onTapOffset: ((Int) -> Unit)?
    ) {
        this.text = text
        this.onTapOffset = onTapOffset

        // Keep the actual Quran text available to TalkBack even though this is a custom View.
        contentDescription = text.toString()

        paint.typeface = face
        paint.textSize = textPx
        paint.textScaleX = scaleX
        paint.color = color // colour fonts keep their palette; this only inks the foreground layers

        textLayout = null
        requestLayout()
        invalidate()
    }

    private fun ensureLayout(): Layout {
        textLayout?.let { return it }

        val natural = ceil(Layout.getDesiredWidth(text, paint)).toInt() + 2

        return StaticLayout.Builder.obtain(
            text,
            0,
            text.length,
            paint,
            natural.coerceAtLeast(1)
        )
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .build()
            .also { textLayout = it }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val l = ensureLayout()

        setMeasuredDimension(
            resolveSize(l.width, widthMeasureSpec),
            resolveSize(l.height, heightMeasureSpec)
        )
    }

    private fun lineLeft(l: Layout) = (width - l.width) / 2f

    override fun onDraw(canvas: Canvas) {
        val l = ensureLayout()

        canvas.save()
        canvas.translate(lineLeft(l), (height - l.height) / 2f)
        l.draw(canvas)
        canvas.restore()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (onTapOffset == null) return false

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                return true
            }

            MotionEvent.ACTION_UP -> {
                val dx = event.x - downX
                val dy = event.y - downY

                if (dx * dx + dy * dy <= slop * slop) {
                    val l = ensureLayout()
                    onTapOffset?.invoke(
                        l.getOffsetForHorizontal(0, event.x - lineLeft(l))
                    )
                    performClick()
                }

                return true
            }
        }

        return true
    }

    override fun performClick(): Boolean = super.performClick()
}
