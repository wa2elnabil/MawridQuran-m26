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
 * One printed mushaf line, laid out once and drawn centred.
 *
 * Always one visual row: if the line is wider than the view, [textScaleX]
 * is reduced so spaces never become line breaks (no “orphan word” rows).
 */
class QpcLineView(context: Context) : View(context) {

    private val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val highlightRect = RectF()

    private var text: CharSequence = ""
    private var textLayout: Layout? = null
    private var includeFontPad: Boolean = false
    private var onTapOffset: ((Int, Float, Layout) -> Boolean)? = null
    private var onEmptyTap: (() -> Unit)? = null
    private var baseScaleX: Float = 1f
    private var layoutForWidth: Int = -1

    private var ayahStart: Int = -1
    private var ayahEnd: Int = -1
    private var ayahColor: Int = 0

    private var wordStart: Int = -1
    private var wordEnd: Int = -1
    private var wordColor: Int = 0

    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        setLayerType(View.LAYER_TYPE_SOFTWARE, null)
    }

    fun bind(
        text: CharSequence,
        face: Typeface?,
        textPx: Float,
        scaleX: Float,
        color: Int,
        onTapOffset: ((Int, Float, Layout) -> Boolean)?,
        onEmptyTap: (() -> Unit)? = null,
        highlightStart: Int = -1,
        highlightEnd: Int = -1,
        highlightColor: Int = 0,
        wordHighlightStart: Int = -1,
        wordHighlightEnd: Int = -1,
        wordHighlightColor: Int = 0,
        includeFontPad: Boolean = false,
        opticalEmphasis: Boolean = false
    ) {
        val layoutChanged =
            this.text !== text ||
                paint.typeface !== face ||
                paint.textSize != textPx ||
                baseScaleX != scaleX ||
                this.includeFontPad != includeFontPad ||
                paint.isFakeBoldText != opticalEmphasis

        this.text = text
        this.includeFontPad = includeFontPad
        this.onTapOffset = onTapOffset
        this.onEmptyTap = onEmptyTap
        this.baseScaleX = scaleX
        this.ayahStart = highlightStart
        this.ayahEnd = highlightEnd
        this.ayahColor = highlightColor
        this.wordStart = wordHighlightStart
        this.wordEnd = wordHighlightEnd
        this.wordColor = wordHighlightColor

        contentDescription = text.toString()

        paint.typeface = face
        paint.textSize = textPx
        paint.textScaleX = scaleX
        paint.isFakeBoldText = opticalEmphasis
        paint.color = color

        if (layoutChanged) {
            textLayout = null
            layoutForWidth = -1
            requestLayout()
        }
        invalidate()
    }

    private fun ensureLayout(viewWidth: Int): Layout {
        if (textLayout != null && layoutForWidth == viewWidth && viewWidth > 0) {
            return textLayout!!
        }

        paint.textScaleX = baseScaleX
        var desired = ceil(Layout.getDesiredWidth(text, paint)).toInt() + 6
        desired = desired.coerceAtLeast(1)

        // Shrink horizontally if needed so the line stays a single row.
        if (viewWidth > 0 && desired > viewWidth) {
            val fit = (viewWidth.toFloat() / desired.toFloat()).coerceIn(0.50f, 1f)
            paint.textScaleX = baseScaleX * fit
            desired = ceil(Layout.getDesiredWidth(text, paint)).toInt() + 6
            desired = desired.coerceAtLeast(1)
        }

        // Layout width must be ≥ text width or StaticLayout wraps at spaces.
        val layoutWidth = when {
            viewWidth <= 0 -> desired
            else -> maxOf(desired, viewWidth)
        }

        return StaticLayout.Builder.obtain(
            text,
            0,
            text.length,
            paint,
            layoutWidth
        )
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setIncludePad(includeFontPad)
            .setMaxLines(1)
            .setEllipsize(null)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .build()
            .also {
                textLayout = it
                layoutForWidth = viewWidth
            }
    }

    /**
     * Horizontal origin for drawing. StaticLayout is built with
     * ALIGN_CENTER and width == view width, so x=0 is correct.
     * Do NOT add (width - lineWidth)/2 again — that shifts the whole
     * line toward the end and leaves a large empty gap on the left (LTR
     * coords) even for long RTL lines.
     */
    private fun drawOriginX(layout: Layout): Float = 0f

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec).coerceAtLeast(0)
        textLayout = null
        layoutForWidth = -1
        val layout = ensureLayout(width)
        val height = when (MeasureSpec.getMode(heightMeasureSpec)) {
            MeasureSpec.EXACTLY -> MeasureSpec.getSize(heightMeasureSpec)
            MeasureSpec.AT_MOST -> layout.height
                .coerceAtLeast(suggestedMinimumHeight)
                .coerceAtMost(MeasureSpec.getSize(heightMeasureSpec))
            else -> layout.height.coerceAtLeast(suggestedMinimumHeight)
        }
        setMeasuredDimension(
            if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) {
                ceil(layout.getLineWidth(0)).toInt().coerceAtLeast(1)
            } else {
                width
            },
            height
        )
    }

    private fun drawWash(
        canvas: Canvas,
        layout: Layout,
        start: Int,
        end: Int,
        color: Int,
        verticalInsetPx: Float
    ) {
        if (start < 0 || end <= start || end > text.length || color == 0) return

        highlightPaint.color = color
        val x0 = layout.getPrimaryHorizontal(start)
        val x1 = layout.getPrimaryHorizontal(end.coerceAtMost(text.length))
        val leftX = minOf(x0, x1)
        val rightX = maxOf(x0, x1)
        val y0 = layout.getLineTop(0).toFloat() + verticalInsetPx
        val y1 = layout.getLineBottom(0).toFloat() - verticalInsetPx
        if (y1 <= y0 + 2f) return
        val top = y0.coerceAtLeast(0f)
        val bottom = y1.coerceAtMost(height.toFloat())
        if (bottom <= top) return
        highlightRect.set(leftX - 1.5f, top, rightX + 1.5f, bottom)
        canvas.drawRoundRect(highlightRect, 5f, 5f, highlightPaint)
    }

    override fun onDraw(canvas: Canvas) {
        val l = ensureLayout(width)
        val left = drawOriginX(l)
        val top = (height - l.height) / 2f

        canvas.save()
        canvas.clipRect(0f, 0f, width.toFloat(), height.toFloat())
        canvas.translate(left, top)

        drawWash(canvas, l, ayahStart, ayahEnd, ayahColor, verticalInsetPx = 3.5f)
        drawWash(canvas, l, wordStart, wordEnd, wordColor, verticalInsetPx = 2.5f)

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
                    val l = ensureLayout(width)
                    // Touch coordinates and Layout coordinates share the
                    // same origin: onDraw translates by drawOriginX (currently 0).
                    // Do not subtract getLineLeft(): it is only the visual centring
                    // inset inside the Layout, not a canvas translation.
                    val handled = onTapOffset?.invoke(
                        l.getOffsetForHorizontal(0, event.x - drawOriginX(l)),
                        event.x - drawOriginX(l),
                        l
                    ) == true
                    if (!handled) onEmptyTap?.invoke()
                    performClick()
                }
                return true
            }
        }
        return true
    }

    override fun performClick(): Boolean = super.performClick()
}
