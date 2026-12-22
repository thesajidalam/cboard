package com.sajidalam.cboard.ime

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import com.sajidalam.cboard.theme.CBoardTheme
import kotlin.math.abs

/**
 * Custom ColorOS 17 "Luminous Glass & Aqua Dynamics" keyboard renderer.
 *
 * Features:
 * - Frosted multi-layer keycap gradients with specular top-edge sheen
 * - Vibrant gradient Enter pill
 * - Spacebar horizontal cursor trackpad with haptic tick support
 * - Glide-typing glowing aqua ribbon trail
 * - Backspace hold-to-repeat & swipe-left word deletion
 * - Long-press alternative character popup & floating key preview bubble
 * - One-handed left/right layout compaction
 */
class ColorOsKeyboardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    interface Listener {
        fun onKeyPress(key: KeyboardLayouts.KeyDef)
        fun onCommitText(text: String)
        fun onCursorMove(delta: Int)
        fun onDeleteWord()
        fun onGlideWord(visitedLetters: String)
        fun onHapticTick(strong: Boolean = false)
    }

    var listener: Listener? = null

    private var theme: CBoardTheme = CBoardTheme.ALL.first()
    private var rows: List<List<KeyboardLayouts.KeyDef>> = emptyList()
    private var keyRects: MutableList<Pair<KeyboardLayouts.KeyDef, RectF>> = ArrayList()
    private var shiftState: Int = 0 // 0=lower, 1=shifted, 2=capsLock
    private var showBorders: Boolean = true
    private var heightScalePercent: Int = 100
    private var oneHandedMode: String = "off"
    private var spaceCursorEnabled: Boolean = true
    private var glideEnabled: Boolean = true

    private val density = context.resources.displayMetrics.density
    private val spScale = context.resources.displayMetrics.scaledDensity

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val keyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.RIGHT
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }
    private val glidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private var activeKey: KeyboardLayouts.KeyDef? = null
    private var activeRect: RectF? = null
    private var downX = 0f
    private var downY = 0f
    private var isSpaceDragging = false
    private var lastCursorStepX = 0f
    private var isBackspaceSwiping = false
    private var isGliding = false
    private val glidePath = Path()
    private val glideLetters = StringBuilder()

    private val handler = Handler(Looper.getMainLooper())
    private var longPressPopup: PopupWindow? = null
    private var previewPopup: PopupWindow? = null
    private var previewTextView: TextView? = null

    private val backspaceRepeatRunnable = object : Runnable {
        override fun run() {
            val k = activeKey
            if (k != null && k.code == KeyboardLayouts.CODE_BACKSPACE && !isBackspaceSwiping) {
                listener?.onKeyPress(k)
                listener?.onHapticTick(false)
                handler.postDelayed(this, 55L)
            }
        }
    }

    private val longPressRunnable = Runnable {
        val k = activeKey ?: return@Runnable
        val r = activeRect ?: return@Runnable
        if (isGliding || isSpaceDragging) return@Runnable
        if (k.code == KeyboardLayouts.CODE_BACKSPACE) {
            backspaceRepeatRunnable.run()
        } else if (k.alts.isNotEmpty()) {
            dismissPreview()
            listener?.onHapticTick(true)
            showAltsPopup(k, r)
        }
    }

    fun applyConfig(
        theme: CBoardTheme,
        rows: List<List<KeyboardLayouts.KeyDef>>,
        shiftState: Int,
        showBorders: Boolean,
        heightScalePercent: Int,
        oneHandedMode: String,
        spaceCursorEnabled: Boolean,
        glideEnabled: Boolean
    ) {
        this.theme = theme
        this.rows = rows
        this.shiftState = shiftState
        this.showBorders = showBorders
        this.heightScalePercent = heightScalePercent.coerceIn(80, 130)
        this.oneHandedMode = oneHandedMode
        this.spaceCursorEnabled = spaceCursorEnabled
        this.glideEnabled = glideEnabled
        requestLayout()
        computeKeyBounds(width, measuredHeight)
        invalidate()
    }

    fun updateShiftState(shiftState: Int) {
        this.shiftState = shiftState
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val rowCount = rows.size.coerceAtLeast(4)
        val baseRowDp = if (rowCount >= 5) 46f else 54f
        val rowHeightPx = baseRowDp * density * (heightScalePercent / 100f)
        val totalHeight = (rowCount * rowHeightPx + 16f * density).toInt()
        setMeasuredDimension(w, totalHeight)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        computeKeyBounds(w, h)
    }

    private fun computeKeyBounds(w: Int, h: Int) {
        keyRects.clear()
        if (w <= 0 || h <= 0 || rows.isEmpty()) return

        val sideMargin = 5f * density
        val oneHandedReserve = if (oneHandedMode != "off") w * 0.16f else 0f
        val startX = if (oneHandedMode == "right") oneHandedReserve + sideMargin else sideMargin
        val usableWidth = w - oneHandedReserve - sideMargin * 2f

        val topPad = 6f * density
        val bottomPad = 8f * density
        val rowGap = 6.5f * density
        val keyGap = 4.8f * density

        val rowHeight = ((h - topPad - bottomPad - rowGap * (rows.size - 1)) / rows.size)
            .coerceAtLeast(32f * density)

        var y = topPad
        for ((rowIndex, row) in rows.withIndex()) {
            val totalWeight = row.sumOf { it.weight.toDouble() }.toFloat().coerceAtLeast(1f)
            // Center middle home row subtly (row index 2 when 5 rows, row index 1 when 4 rows)
            val isHomeAlphaRow = (rows.size == 5 && rowIndex == 2) || (rows.size == 4 && rowIndex == 1 && row.size == 9)
            val rowInset = if (isHomeAlphaRow) usableWidth * 0.045f else 0f
            val effectiveWidth = usableWidth - rowInset * 2f
            val unitWidth = (effectiveWidth - keyGap * (row.size - 1)) / totalWeight

            var x = startX + rowInset
            for (key in row) {
                val kw = unitWidth * key.weight
                keyRects.add(key to RectF(x, y, x + kw, y + rowHeight))
                x += kw + keyGap
            }
            y += rowHeight + rowGap
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()

        // Luminous glass keyboard surface gradient
        bgPaint.shader = LinearGradient(0f, 0f, 0f, h, theme.bgTop, theme.bgBottom, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        // Subtle aqua top rim line
        sheenPaint.shader = null
        sheenPaint.color = theme.accentGlow
        sheenPaint.strokeWidth = 1.2f * density
        canvas.drawLine(0f, 0.6f * density, w, 0.6f * density, sheenPaint)

        val radius = 11f * density
        val shadowOffset = 2.2f * density
        val drawRect = RectF()

        for ((key, rect) in keyRects) {
            val isPressed = activeKey === key
            val scalePad = if (isPressed) 1.5f * density else 0f
            drawRect.set(
                rect.left + scalePad,
                rect.top + scalePad,
                rect.right - scalePad,
                rect.bottom - scalePad
            )

            // 1. Keycap shadow
            if (Color.alpha(theme.keyShadow) > 0 && !isPressed) {
                shadowPaint.color = theme.keyShadow
                canvas.drawRoundRect(
                    drawRect.left,
                    drawRect.top + shadowOffset,
                    drawRect.right,
                    drawRect.bottom + shadowOffset * 0.7f,
                    radius,
                    radius,
                    shadowPaint
                )
            }

            // 2. Frosted keycap fill
            val gradTop: Int
            val gradBottom: Int
            when {
                key.isEnter -> {
                    gradTop = theme.enterStart
                    gradBottom = theme.enterEnd
                }
                isPressed -> {
                    gradTop = theme.keyPressed
                    gradBottom = theme.keyPressed
                }
                key.code == KeyboardLayouts.CODE_SHIFT && shiftState > 0 -> {
                    gradTop = theme.accent
                    gradBottom = theme.enterEnd
                }
                key.isFunction -> {
                    gradTop = theme.fnKeyTop
                    gradBottom = theme.fnKeyBottom
                }
                else -> {
                    gradTop = theme.keyTop
                    gradBottom = theme.keyBottom
                }
            }
            keyPaint.shader = LinearGradient(
                drawRect.left,
                drawRect.top,
                if (key.isEnter) drawRect.right else drawRect.left,
                drawRect.bottom,
                gradTop,
                gradBottom,
                Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(drawRect, radius, radius, keyPaint)

            // 3. Glass border & luminous press glow
            if (showBorders || isPressed || key.isEnter) {
                borderPaint.shader = null
                borderPaint.color = if (isPressed) theme.accent else theme.keyBorder
                borderPaint.strokeWidth = (if (isPressed) 1.4f else 0.9f) * density
                if (!key.isEnter) {
                    canvas.drawRoundRect(drawRect, radius, radius, borderPaint)
                }
            }

            // 4. Specular top edge glass highlight
            if (!key.isEnter && !isPressed) {
                sheenPaint.color = theme.keyHighlight
                sheenPaint.strokeWidth = 1.1f * density
                val inset = radius * 0.65f
                canvas.drawLine(
                    drawRect.left + inset,
                    drawRect.top + 1.2f * density,
                    drawRect.right - inset,
                    drawRect.top + 1.2f * density,
                    sheenPaint
                )
            }

            // 5. Key label
            val rawLabel = displayLabelFor(key)
            val isLong = rawLabel.length > 2
            textPaint.textSize = when {
                key.code == KeyboardLayouts.CODE_SPACE -> 11.5f * spScale
                key.isEnter -> 13.5f * spScale
                isLong -> 12f * spScale
                key.isFunction -> 18f * spScale
                else -> 19.5f * spScale
            }
            textPaint.color = when {
                key.isEnter -> theme.enterText
                key.code == KeyboardLayouts.CODE_SHIFT && shiftState > 0 -> theme.enterText
                key.code == KeyboardLayouts.CODE_SPACE -> theme.textSecondary
                key.isFunction -> theme.textPrimary
                else -> theme.textPrimary
            }
            textPaint.alpha = if (key.code == KeyboardLayouts.CODE_SPACE) 190 else 255

            val fm = textPaint.fontMetrics
            val baseline = drawRect.centerY() - (fm.ascent + fm.descent) / 2f
            canvas.drawText(rawLabel, drawRect.centerX(), baseline, textPaint)

            // 6. Optional caps-lock dot indicator on Shift key
            if (key.code == KeyboardLayouts.CODE_SHIFT && shiftState == 2) {
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.enterText }
                canvas.drawCircle(drawRect.centerX(), drawRect.bottom - 7f * density, 2.2f * density, dotPaint)
            }

            // 7. Subtle top-right number/alt hint
            if (!key.hint.isNullOrEmpty() && !isPressed) {
                hintPaint.textSize = 9.5f * spScale
                hintPaint.color = theme.textSecondary
                hintPaint.alpha = 195
                canvas.drawText(key.hint, drawRect.right - 5f * density, drawRect.top + 11f * density, hintPaint)
            }
        }

        // 8. Glide-typing glowing aqua trail
        if (isGliding && !glidePath.isEmpty) {
            glidePaint.color = theme.accentGlow
            glidePaint.strokeWidth = 10f * density
            canvas.drawPath(glidePath, glidePaint)
            glidePaint.color = theme.accent
            glidePaint.strokeWidth = 3.5f * density
            canvas.drawPath(glidePath, glidePaint)
        }
    }

    private fun displayLabelFor(key: KeyboardLayouts.KeyDef): String {
        if (key.code in 97..122 && shiftState > 0) {
            return key.label.uppercase()
        }
        return key.label
    }

    private fun findKeyAt(x: Float, y: Float): Pair<KeyboardLayouts.KeyDef, RectF>? {
        for (pair in keyRects) {
            if (pair.second.contains(x, y)) return pair
        }
        // Snap gently to nearest key within small margin
        var best: Pair<KeyboardLayouts.KeyDef, RectF>? = null
        var bestDist = 18f * density
        for (pair in keyRects) {
            val dx = if (x < pair.second.left) pair.second.left - x else if (x > pair.second.right) x - pair.second.right else 0f
            val dy = if (y < pair.second.top) pair.second.top - y else if (y > pair.second.bottom) y - pair.second.bottom else 0f
            val d = kotlin.math.hypot(dx, dy)
            if (d < bestDist) {
                bestDist = d
                best = pair
            }
        }
        return best
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                handler.removeCallbacks(longPressRunnable)
                handler.removeCallbacks(backspaceRepeatRunnable)
                isSpaceDragging = false
                isBackspaceSwiping = false
                isGliding = false
                glidePath.reset()
                glideLetters.clear()

                val hit = findKeyAt(x, y)
                if (hit != null) {
                    activeKey = hit.first
                    activeRect = hit.second
                    downX = x
                    downY = y
                    lastCursorStepX = x
                    listener?.onHapticTick(false)
                    if (hit.first.code in 97..122) {
                        glidePath.moveTo(x, y)
                        glideLetters.append(hit.first.label)
                        showPreview(displayLabelFor(hit.first), hit.second)
                    }
                    handler.postDelayed(longPressRunnable, 340L)
                    invalidate()
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val cur = activeKey ?: return true
                val dx = x - downX
                val dy = y - downY

                // If long-press popup is open, leave it to the popup
                if (longPressPopup?.isShowing == true) return true

                // Spacebar cursor trackpad
                if (cur.code == KeyboardLayouts.CODE_SPACE && spaceCursorEnabled && abs(dx) > 12f * density) {
                    handler.removeCallbacks(longPressRunnable)
                    isSpaceDragging = true
                    val step = 11f * density
                    val deltaX = x - lastCursorStepX
                    if (abs(deltaX) >= step) {
                        val chars = (deltaX / step).toInt()
                        lastCursorStepX += chars * step
                        listener?.onCursorMove(chars)
                        listener?.onHapticTick(false)
                    }
                    return true
                }

                // Backspace swipe-left-to-delete-word
                if (cur.code == KeyboardLayouts.CODE_BACKSPACE && dx < -36f * density && !isBackspaceSwiping) {
                    handler.removeCallbacks(longPressRunnable)
                    handler.removeCallbacks(backspaceRepeatRunnable)
                    isBackspaceSwiping = true
                    listener?.onDeleteWord()
                    listener?.onHapticTick(true)
                    return true
                }

                // Glide typing across alpha keys
                if (glideEnabled && cur.code in 97..122 && kotlin.math.hypot(dx, dy) > 22f * density) {
                    handler.removeCallbacks(longPressRunnable)
                    dismissPreview()
                    isGliding = true
                    glidePath.lineTo(x, y)
                    val over = findKeyAt(x, y)
                    if (over != null && over.first.code in 97..122) {
                        val c = over.first.label[0]
                        if (glideLetters.isEmpty() || glideLetters.last() != c) {
                            glideLetters.append(c)
                        }
                    }
                    invalidate()
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(longPressRunnable)
                handler.removeCallbacks(backspaceRepeatRunnable)
                dismissPreview()

                val cur = activeKey
                if (longPressPopup?.isShowing == true) {
                    activeKey = null
                    activeRect = null
                    invalidate()
                    return true
                }

                if (event.actionMasked == MotionEvent.ACTION_UP && cur != null) {
                    when {
                        isSpaceDragging || isBackspaceSwiping -> Unit
                        isGliding -> {
                            listener?.onGlideWord(glideLetters.toString())
                        }
                        else -> listener?.onKeyPress(cur)
                    }
                }
                isSpaceDragging = false
                isBackspaceSwiping = false
                isGliding = false
                glidePath.reset()
                glideLetters.clear()
                activeKey = null
                activeRect = null
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun showPreview(label: String, rect: RectF) {
        try {
            val tv = previewTextView ?: TextView(context).apply {
                gravity = Gravity.CENTER
                textSize = 24f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setPadding(0, 0, 0, 0)
            }.also { previewTextView = it }

            tv.text = label
            tv.setTextColor(theme.textPrimary)
            val bg = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = 14f * density
                setColor(theme.keyTop)
                setStroke((1.4f * density).toInt(), theme.accent)
            }
            tv.background = bg

            val popW = (rect.width().coerceAtLeast(42f * density) + 8f * density).toInt()
            val popH = (52f * density).toInt()
            val popup = previewPopup ?: PopupWindow(tv, popW, popH, false).apply {
                isTouchable = false
                elevation = 8f * density
            }.also { previewPopup = it }

            val loc = IntArray(2)
            getLocationInWindow(loc)
            val px = loc[0] + rect.centerX().toInt() - popW / 2
            val py = loc[1] + rect.top.toInt() - popH - (6f * density).toInt()
            if (popup.isShowing) {
                popup.update(px, py, popW, popH)
            } else {
                popup.width = popW
                popup.height = popH
                popup.showAtLocation(this, Gravity.NO_GRAVITY, px, py)
            }
        } catch (_: Throwable) {
            // Safe guard if window token is transitioning
        }
    }

    private fun dismissPreview() {
        try {
            previewPopup?.dismiss()
        } catch (_: Throwable) {
        }
    }

    private fun showAltsPopup(key: KeyboardLayouts.KeyDef, rect: RectF) {
        try {
            val container = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                val pad = (6f * density).toInt()
                setPadding(pad, pad, pad, pad)
                background = android.graphics.drawable.GradientDrawable().apply {
                    cornerRadius = 14f * density
                    setColor(theme.stripBg)
                    setStroke((1.2f * density).toInt(), theme.accent)
                }
            }
            val popup = PopupWindow(container, LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT, true).apply {
                isOutsideTouchable = true
                elevation = 10f * density
            }
            key.alts.take(8).forEach { alt ->
                val text = if (shiftState > 0 && alt.length == 1 && alt[0].isLetter()) alt.uppercase() else alt
                val item = TextView(context).apply {
                    this.text = text
                    textSize = 19f
                    setTextColor(theme.textPrimary)
                    gravity = Gravity.CENTER
                    val hp = (11f * density).toInt()
                    val vp = (8f * density).toInt()
                    setPadding(hp, vp, hp, vp)
                    setOnClickListener {
                        listener?.onCommitText(text)
                        listener?.onHapticTick(false)
                        popup.dismiss()
                    }
                }
                container.addView(item)
            }
            container.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED)
            val loc = IntArray(2)
            getLocationInWindow(loc)
            val px = (loc[0] + rect.centerX().toInt() - container.measuredWidth / 2)
                .coerceIn(8, (resources.displayMetrics.widthPixels - container.measuredWidth - 8).coerceAtLeast(8))
            val py = (loc[1] + rect.top.toInt() - container.measuredHeight - (8f * density).toInt()).coerceAtLeast(8)
            longPressPopup = popup
            popup.showAtLocation(this, Gravity.NO_GRAVITY, px, py)
        } catch (_: Throwable) {
        }
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacksAndMessages(null)
        dismissPreview()
        try {
            longPressPopup?.dismiss()
        } catch (_: Throwable) {
        }
        super.onDetachedFromWindow()
    }
}
