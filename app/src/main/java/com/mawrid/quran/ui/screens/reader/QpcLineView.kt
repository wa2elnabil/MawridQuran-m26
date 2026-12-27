package com.mawrid.quran.ui.screens.reader

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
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
 * One printed mushaf line, laid out once and drawn centred (no horizontal scroll).
 *
 * Ayah wash is a soft rectangle behind glyphs — not [android.text.style.BackgroundColorSpan] —
 * so COLR tashkeel next to waqf marks does not pick up rectangular fringe outlines.
 * Subpixel text flags are omitted for the same reason on colour fonts.
 */
class QpcLineView(context: Context) : View(context) {

    private val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val highlightRect = RectF()

    private var text: CharSequence = ""
    private var textLayout: Layout? = null
    private var onTapOffset: ((Int) -> Unit)? = null
    private var highlightStart: Int = -1
    private var highlightEnd: Int = -1
    private var highlightColor: Int = 0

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
        onTapOffset: ((Int) -> Unit)?,
        highlightStart: Int = -1,
        highlightEnd: Int = -1,
        highlightColor: Int = 0
    ) {
        this.text = text
        this.onTapOffset = onTapOffset
        this.highlightStart = highlightStart
        this.highlightEnd = highlightEnd
        this.highlightColor = highlightColor

        contentDescription = text.toString()

        paint.typeface = face
        paint.textSize = textPx
        paint.textScaleX = scaleX
        paint.color = color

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
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setIncludePad(false)
            .setMaxLines(1)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .build()
            .also { textLayout = it }
    }

    private fun lineLeft(layout: Layout): Float =
        (width - layout.getLineWidth(0)) / 2f

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val layout = ensureLayout()
        val height = when (MeasureSpec.getMode(heightMeasureSpec)) {
            MeasureSpec.EXACTLY -> MeasureSpec.getSize(heightMeasureSpec)
            else -> layout.height.coerceAtLeast(suggestedMinimumHeight)
        }
        setMeasuredDimension(width, height)
    }

    override fun onDraw(canvas: Canvas) {
        val l = ensureLayout()
        val left = lineLeft(l)
        val top = (height - l.height) / 2f

        canvas.save()
        canvas.translate(left, top)

        if (
            highlightStart >= 0 &&
            highlightEnd > highlightStart &&
            highlightEnd <= text.length &&
            highlightColor != 0
        ) {
            highlightPaint.color = highlightColor
            val x0 = l.getPrimaryHorizontal(highlightStart)
            val x1 = l.getPrimaryHorizontal(highlightEnd.coerceAtMost(text.length))
            val leftX = minOf(x0, x1)
            val rightX = maxOf(x0, x1)
            val y0 = l.getLineTop(0).toFloat()
            val y1 = l.getLineBottom(0).toFloat()
            highlightRect.set(leftX - 2f, y0 + 1f, rightX + 2f, y1 - 1f)
            canvas.drawRoundRect(highlightRect, 6f, 6f, highlightPaint)
        }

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
