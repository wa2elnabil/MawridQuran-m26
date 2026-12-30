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
 * Two soft washes (not BackgroundColorSpan — avoids COLR tashkeel fringe):
 *  - **Ayah** range: faint continuous wash (spaces included)
 *  - **Word** range: darker wash for the word currently recited
 *
 * Vertical insets keep washes inside this line slot.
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
    private var onTapOffset: ((Int) -> Unit)? = null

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

        // QPC V4 page fonts are layered color glyph fonts. On some Android
        // GPU/font-renderer combinations, overlapping COLR layers can leave
        // faint contour artifacts around isolated marks. Composite this
        // single-line text surface in software in both Tajweed and mono modes.
        setLayerType(View.LAYER_TYPE_SOFTWARE, null)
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
        highlightColor: Int = 0,
        wordHighlightStart: Int = -1,
        wordHighlightEnd: Int = -1,
        wordHighlightColor: Int = 0,
        includeFontPad: Boolean = false
    ) {
        // Word-sync updates arrive frequently. Keep the expensive StaticLayout
        // while only highlight ranges/colors change; rebuild it only when the
        // actual text or typography changes.
        val layoutChanged =
            this.text !== text ||
                paint.typeface !== face ||
                paint.textSize != textPx ||
                paint.textScaleX != scaleX ||
                this.includeFontPad != includeFontPad

        this.text = text
        this.includeFontPad = includeFontPad
        this.onTapOffset = onTapOffset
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
        paint.color = color

        if (layoutChanged) {
            textLayout = null
            requestLayout()
        }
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
            .setIncludePad(includeFontPad)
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
            MeasureSpec.AT_MOST -> layout.height
                .coerceAtLeast(suggestedMinimumHeight)
                .coerceAtMost(MeasureSpec.getSize(heightMeasureSpec))
            else -> layout.height.coerceAtLeast(suggestedMinimumHeight)
        }
        setMeasuredDimension(width, height)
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
        val l = ensureLayout()
        val left = lineLeft(l)
        val top = (height - l.height) / 2f

        canvas.save()
        canvas.clipRect(0f, 0f, width.toFloat(), height.toFloat())
        canvas.translate(left, top)

        // Faint continuous ayah wash, then darker active-word wash on top.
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
