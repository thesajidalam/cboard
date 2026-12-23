package com.sajidalam.cboard.ime

import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import com.sajidalam.cboard.R
import com.sajidalam.cboard.theme.CBoardTheme
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

/**
 * Multi-layer Liquid Glass keyboard renderer engineered for low latency,
 * accurate multi-touch typing, responsive landscape/tablet geometry,
 * and refined ColorOS 17 / iOS / Gboard visual craft.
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

    private var theme: CBoardTheme = CBoardTheme.PRESETS.first()
    private var rows: List<List<KeyboardLayouts.KeyDef>> = emptyList()
    private val keyRects: MutableList<Pair<KeyboardLayouts.KeyDef, RectF>> = ArrayList(48)
    private var shiftState: Int = 0 // 0=lower, 1=shifted, 2=capsLock
    private var showBorders: Boolean = true
    private var showPopups: Boolean = true
    private var animationsEnabled: Boolean = true
    private var heightScalePercent: Int = 100
    private var textScalePercent: Int = 100
    private var longPressDelayMs: Long = 320L
    private var oneHandedMode: String = "off"
    private var spaceCursorEnabled: Boolean = true
    private var glideEnabled: Boolean = true
    private var isPreviewOnly: Boolean = false

    private val density = context.resources.displayMetrics.density
    private val iconCache = HashMap<Int, Drawable?>()

    // Cached shaders rebuilt only on size or theme change (zero per-frame GC churn)
    private var cachedBgShader: Shader? = null
    private var cachedAmbientA: Shader? = null
    private var cachedAmbientB: Shader? = null
    private var lastShaderW = 0
    private var lastShaderH = 0
    private var lastShaderThemeHash = 0

    // Reusable pre-allocated Paints & geometry
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ambientPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bevelPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.RIGHT
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }
    private val glideGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val glideCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val drawRect = RectF()
    private val tmpRect = RectF()
    private val glidePath = Path()
    private val glideLetters = StringBuilder()

    // Multi-touch pointer tracking
    private var primaryPointerId = MotionEvent.INVALID_POINTER_ID
    private var activeKey: KeyboardLayouts.KeyDef? = null
    private var activeRect: RectF? = null
    private var downX = 0f
    private var downY = 0f
    private var lastCursorStepX = 0f
    private var isSpaceDragging = false
    private var isBackspaceSwiping = false
    private var isGliding = false

    // Subtle release fade highlight
    private var fadingKey: KeyboardLayouts.KeyDef? = null
    private var fadingRect: RectF? = null
    private var fadingStartMs: Long = 0L

    private val handler = Handler(Looper.getMainLooper())
    private var longPressPopup: PopupWindow? = null
    private var previewPopup: PopupWindow? = null
    private var previewTextView: TextView? = null

    var glassActive = false
    private var springKey: KeyboardLayouts.KeyDef? = null
    private var springStartMs = 0L
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(70, 255, 255, 255) }

    private val backspaceRepeatRunnable = object : Runnable {
        override fun run() {
            val k = activeKey
            if (k != null && k.code == KeyboardLayouts.CODE_BACKSPACE && !isBackspaceSwiping) {
                listener?.onKeyPress(k)
                listener?.onHapticTick(false)
                handler.postDelayed(this, 52L)
            }
        }
    }

    private val longPressRunnable = Runnable {
        val k = activeKey ?: return@Runnable
        val r = activeRect ?: return@Runnable
        if (isGliding || isSpaceDragging || isPreviewOnly) return@Runnable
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
        showPopups: Boolean = true,
        animationsEnabled: Boolean = true,
        heightScalePercent: Int = 100,
        textScalePercent: Int = 100,
        longPressDelayMs: Long = 320L,
        oneHandedMode: String = "off",
        spaceCursorEnabled: Boolean = true,
        glideEnabled: Boolean = true,
        previewOnly: Boolean = false
    ) {
        val sizeRelevantChanged =
            this.rows.size != rows.size ||
                this.heightScalePercent != heightScalePercent ||
                this.oneHandedMode != oneHandedMode

        this.theme = theme
        this.rows = rows
        this.shiftState = shiftState
        this.showBorders = showBorders
        this.showPopups = showPopups
        this.animationsEnabled = animationsEnabled
        this.heightScalePercent = heightScalePercent.coerceIn(80, 130)
        this.textScalePercent = textScalePercent.coerceIn(85, 125)
        this.longPressDelayMs = longPressDelayMs.coerceIn(220L, 520L)
        this.oneHandedMode = oneHandedMode
        this.spaceCursorEnabled = spaceCursorEnabled
        this.glideEnabled = glideEnabled
        this.isPreviewOnly = previewOnly

        if (sizeRelevantChanged) {
            requestLayout()
        }
        if (width > 0 && height > 0) {
            computeKeyBounds(width, height)
            ensureShaders(width, height)
        }
        invalidate()
    }

    fun updateShiftState(shiftState: Int) {
        if (this.shiftState != shiftState) {
            this.shiftState = shiftState
            invalidate()
        }
    }

    fun dismissPopups() {
        handler.removeCallbacks(longPressRunnable)
        handler.removeCallbacks(backspaceRepeatRunnable)
        dismissPreview()
        try {
            longPressPopup?.dismiss()
        } catch (_: Throwable) {
        }
        longPressPopup = null
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val rowCount = rows.size.coerceAtLeast(4)
        val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val baseRowDp = when {
            isPreviewOnly && rowCount >= 5 -> 38f
            isPreviewOnly -> 44f
            isLandscape && rowCount >= 5 -> 36f
            isLandscape -> 42f
            rowCount >= 5 -> 45f
            else -> 53f
        }
        val rowHeightPx = baseRowDp * density * (heightScalePercent / 100f)
        val totalHeight = (rowCount * rowHeightPx + 14f * density).toInt()
        setMeasuredDimension(w, totalHeight)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        computeKeyBounds(w, h)
        ensureShaders(w, h)
    }

    private fun ensureShaders(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        val themeHash = theme.hashCode()
        if (w == lastShaderW && h == lastShaderH && themeHash == lastShaderThemeHash && cachedBgShader != null) {
            return
        }
        lastShaderW = w
        lastShaderH = h
        lastShaderThemeHash = themeHash

        cachedBgShader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            theme.bgTop, theme.bgBottom, Shader.TileMode.CLAMP
        )
        cachedAmbientA = RadialGradient(
            w * 0.22f, h * 0.14f, max(w, h) * 0.56f,
            theme.ambientA, Color.TRANSPARENT, Shader.TileMode.CLAMP
        )
        cachedAmbientB = RadialGradient(
            w * 0.84f, h * 0.82f, max(w, h) * 0.52f,
            theme.ambientB, Color.TRANSPARENT, Shader.TileMode.CLAMP
        )
    }

    private fun computeKeyBounds(w: Int, h: Int) {
        keyRects.clear()
        if (w <= 0 || h <= 0 || rows.isEmpty()) return

        val screenWidthDp = w / density
        val maxContentW = if (screenWidthDp >= 720f && !isPreviewOnly) 660f * density else w.toFloat()
        val tabletSideInset = ((w - maxContentW) / 2f).coerceAtLeast(0f)

        val sideMargin = 4.5f * density
        val effectiveSpan = w - tabletSideInset * 2f
        val oneHandReserve = if (oneHandedMode != "off" && screenWidthDp < 600f) effectiveSpan * 0.17f else 0f
        val startX = tabletSideInset + (if (oneHandedMode == "right") oneHandReserve else 0f) + sideMargin
        val usableWidth = (effectiveSpan - oneHandReserve - sideMargin * 2f).coerceAtLeast(10f)

        val topPad = 6f * density
        val bottomPad = 7f * density
        val rowGap = if (isPreviewOnly) 4.5f * density else 6.2f * density
        val keyGap = if (isPreviewOnly) 3.8f * density else 4.6f * density

        val rowHeight = ((h - topPad - bottomPad - rowGap * (rows.size - 1)) / rows.size)
            .coerceAtLeast(24f * density)

        var y = topPad
        for ((rowIndex, row) in rows.withIndex()) {
            val totalWeight = row.sumOf { it.weight.toDouble() }.toFloat().coerceAtLeast(1f)
            val isHomeAlphaRow =
                (rows.size == 5 && rowIndex == 2 && row.size == 9) ||
                    (rows.size == 4 && rowIndex == 1 && row.size == 9)
            val rowInset = if (isHomeAlphaRow) usableWidth * 0.044f else 0f
            val rowWidth = usableWidth - rowInset * 2f
            val unitWidth = (rowWidth - keyGap * (row.size - 1)) / totalWeight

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
        if (w <= 0f || h <= 0f) return
        ensureShaders(width, height)

        // 1. Multi-layer liquid-glass backdrop
        bgPaint.shader = cachedBgShader
        bgPaint.alpha = if (glassActive) 0xB8 else 255
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        if (theme.lightIntensity > 0.02f) {
            ambientPaint.shader = cachedAmbientA
            canvas.drawRect(0f, 0f, w, h, ambientPaint)
            ambientPaint.shader = cachedAmbientB
            canvas.drawRect(0f, 0f, w, h, ambientPaint)
        }

        // Top subtle specular rim divider
        sheenPaint.color = CBoardTheme.withAlpha(theme.keyHighlight, 0.35f)
        sheenPaint.strokeWidth = 0.8f * density
        canvas.drawLine(0f, 0.5f * density, w, 0.5f * density, sheenPaint)

        val radius = theme.keyRadiusDp * density
        val shadowOffset = 1.6f * density
        val bevelHeight = 1.8f * density
        val now = System.currentTimeMillis()
        val fadeProgress = if (animationsEnabled && fadingKey != null) {
            ((now - fadingStartMs) / 140f).coerceIn(0f, 1f)
        } else {
            1f
        }
        if (fadeProgress >= 1f) {
            fadingKey = null
            fadingRect = null
        }

        for ((key, rect) in keyRects) {
            val isPressed = activeKey === key
            var scale = if (isPressed && animationsEnabled) 0.93f else 1f
            if (!isPressed && animationsEnabled && springKey === key) {
                // Damped spring: overshoots slightly, then settles
                val t = (System.currentTimeMillis() - springStartMs).toFloat()
                if (t < 260f) {
                    scale = 1f - 0.07f * kotlin.math.exp(-t / 70f) * kotlin.math.cos(t / 30f)
                    postInvalidateOnAnimation()
                } else {
                    springKey = null
                }
            }
            val yShift = if (isPressed) 0.9f * density else 0f

            drawRect.set(rect.left, rect.top + yShift, rect.right, rect.bottom + yShift)
            canvas.save()
            canvas.scale(scale, scale, drawRect.centerX(), drawRect.centerY())

            // Soft elevation shadow beneath keycap
            if (!isPressed && Color.alpha(theme.keyShadow) > 0) {
                shadowPaint.color = theme.keyShadow
                tmpRect.set(drawRect.left, drawRect.top + shadowOffset, drawRect.right, drawRect.bottom + shadowOffset)
                canvas.drawRoundRect(tmpRect, radius, radius, shadowPaint)
            }

            // Bottom bevel thickness for real physical glass depth
            if (!isPressed && !key.isEnter) {
                bevelPaint.color = theme.keyBevel
                tmpRect.set(drawRect.left, drawRect.top + bevelHeight * 0.5f, drawRect.right, drawRect.bottom + bevelHeight * 0.5f)
                canvas.drawRoundRect(tmpRect, radius, radius, bevelPaint)
            }

            // Primary frosted gradient fill
            val topCol: Int
            val botCol: Int
            when {
                key.isEnter -> {
                    topCol = if (isPressed) CBoardTheme.shiftBrightness(theme.enterStart, 0.88f) else theme.enterStart
                    botCol = if (isPressed) CBoardTheme.shiftBrightness(theme.enterEnd, 0.88f) else theme.enterEnd
                }
                key.code == KeyboardLayouts.CODE_SHIFT && shiftState > 0 -> {
                    topCol = theme.accent
                    botCol = theme.accentSecondary
                }
                isPressed -> {
                    topCol = theme.keyPressedTop
                    botCol = theme.keyPressedBottom
                }
                key.isFunction -> {
                    topCol = theme.fnKeyTop
                    botCol = theme.fnKeyBottom
                }
                else -> {
                    topCol = theme.keyTop
                    botCol = theme.keyBottom
                }
            }
            fillPaint.shader = LinearGradient(
                drawRect.left, drawRect.top,
                if (key.isEnter) drawRect.right else drawRect.left,
                drawRect.bottom,
                topCol, botCol, Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(drawRect, radius, radius, fillPaint)
            fillPaint.shader = null

            // Soft release fade sheen
            if (fadingKey === key && fadeProgress < 1f) {
                ripplePaint.color = CBoardTheme.withAlpha(theme.accent, (1f - fadeProgress) * 0.22f)
                canvas.drawRoundRect(drawRect, radius, radius, ripplePaint)
            }

            // Crisp specular top highlight (real glass edge reflection)
            if (!isPressed && theme.lightIntensity > 0.1f && !key.isEnter) {
                sheenPaint.color = CBoardTheme.withAlpha(theme.keyHighlight, if (theme.isLight) 0.9f else 0.55f)
                sheenPaint.strokeWidth = 0.9f * density
                val inset = radius * 0.6f
                canvas.drawLine(
                    drawRect.left + inset, drawRect.top + 0.9f * density,
                    drawRect.right - inset, drawRect.top + 0.9f * density,
                    sheenPaint
                )
            }

            // Controlled subtle border
            if (showBorders && !key.isEnter) {
                borderPaint.color = if (isPressed) theme.accent else if (key.isFunction) theme.fnKeyBorder else theme.keyBorder
                borderPaint.strokeWidth = (if (isPressed) 1.2f else 0.75f) * density
                canvas.drawRoundRect(drawRect, radius, radius, borderPaint)
            }

            // Icon OR Typography
            val resolvedIconRes = if (key.code == KeyboardLayouts.CODE_SHIFT) {
                when (shiftState) {
                    2 -> R.drawable.ic_caps_lock
                    1 -> R.drawable.ic_shift_filled
                    else -> R.drawable.ic_shift
                }
            } else key.iconRes

            val fgColor = when {
                key.isEnter -> theme.enterText
                key.code == KeyboardLayouts.CODE_SHIFT && shiftState > 0 -> theme.enterText
                key.code == KeyboardLayouts.CODE_SPACE -> theme.textSecondary
                else -> theme.textPrimary
            }

            if (resolvedIconRes != 0) {
                drawKeyIcon(canvas, resolvedIconRes, drawRect, fgColor, key.isEnter)
            } else {
                drawKeyLabel(canvas, key, drawRect, fgColor)
            }

            // Optional top-right hint digit when number row is hidden
            if (!key.hint.isNullOrEmpty() && !isPressed) {
                hintPaint.textSize = sp(9.0f)
                hintPaint.color = CBoardTheme.withAlpha(theme.textSecondary, 0.72f)
                canvas.drawText(key.hint, drawRect.right - 4.5f * density, drawRect.top + 10.5f * density, hintPaint)
            }

            rimPaint.strokeWidth = density
            canvas.drawLine(drawRect.left + radius, drawRect.top + density, drawRect.right - radius, drawRect.top + density, rimPaint)
            canvas.restore()
        }

        // Smooth glide ribbon trail
        if (isGliding && !glidePath.isEmpty) {
            glideGlowPaint.color = CBoardTheme.withAlpha(theme.accent, 0.28f)
            glideGlowPaint.strokeWidth = 9f * density
            canvas.drawPath(glidePath, glideGlowPaint)
            glideCorePaint.color = theme.accent
            glideCorePaint.strokeWidth = 3f * density
            canvas.drawPath(glidePath, glideCorePaint)
        }

        if (fadingKey != null && fadeProgress < 1f) {
            postInvalidateOnAnimation()
        }
    }

    private fun drawKeyIcon(canvas: Canvas, resId: Int, rect: RectF, color: Int, isEnter: Boolean) {
        val drawable = iconCache.getOrPut(resId) {
            ContextCompat.getDrawable(context, resId)?.mutate()
        } ?: return
        val iconSize = (if (isPreviewOnly) 18f else if (isEnter) 21f else 20f) * density
        val half = (iconSize / 2f).toInt()
        val cx = rect.centerX().toInt()
        val cy = rect.centerY().toInt()
        drawable.setBounds(cx - half, cy - half, cx + half, cy + half)
        DrawableCompat.setTint(drawable, color)
        drawable.draw(canvas)
    }

    private fun drawKeyLabel(canvas: Canvas, key: KeyboardLayouts.KeyDef, rect: RectF, color: Int) {
        val label = if (key.code in 97..122 && shiftState > 0) key.label.uppercase() else key.label
        val scale = textScalePercent / 100f
        val sizeSp = when {
            isPreviewOnly && key.code == KeyboardLayouts.CODE_SPACE -> 10f
            isPreviewOnly -> 14.5f
            key.code == KeyboardLayouts.CODE_SPACE -> 11.5f
            label.length > 2 -> 12f
            key.code in 48..57 -> 17.5f
            else -> 19.5f
        }
        textPaint.textSize = sp(sizeSp * scale)
        textPaint.color = if (key.code == KeyboardLayouts.CODE_SPACE) CBoardTheme.withAlpha(color, 0.85f) else color
        val fm = textPaint.fontMetrics
        val baseline = rect.centerY() - (fm.ascent + fm.descent) / 2f
        canvas.drawText(label, rect.centerX(), baseline, textPaint)
    }

    private fun findKeyAt(x: Float, y: Float): Pair<KeyboardLayouts.KeyDef, RectF>? {
        for (pair in keyRects) {
            if (pair.second.contains(x, y)) return pair
        }
        var best: Pair<KeyboardLayouts.KeyDef, RectF>? = null
        var bestDist = 16f * density
        for (pair in keyRects) {
            val r = pair.second
            val dx = when {
                x < r.left -> r.left - x
                x > r.right -> x - r.right
                else -> 0f
            }
            val dy = when {
                y < r.top -> r.top - y
                y > r.bottom -> y - r.bottom
                else -> 0f
            }
            val d = hypot(dx, dy)
            if (d < bestDist) {
                bestDist = d
                best = pair
            }
        }
        return best
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (isPreviewOnly) {
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                val hit = findKeyAt(event.x, event.y)
                if (hit != null) {
                    activeKey = hit.first
                    activeRect = hit.second
                    listener?.onKeyPress(hit.first)
                    invalidate()
                }
            } else if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
                startReleaseFade()
                activeKey = null
                activeRect = null
                invalidate()
            }
            return true
        }

        val action = event.actionMasked
        val actionIndex = event.actionIndex

        when (action) {
            MotionEvent.ACTION_DOWN -> {
                primaryPointerId = event.getPointerId(0)
                startPointerDown(event.x, event.y)
                return true
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                // Commit previous rapid keystroke before switching to second thumb so no key is dropped!
                if (activeKey != null && !isSpaceDragging && !isBackspaceSwiping && !isGliding &&
                    longPressPopup?.isShowing != true
                ) {
                    activeKey?.let { listener?.onKeyPress(it) }
                    startReleaseFade()
                }
                handler.removeCallbacks(longPressRunnable)
                handler.removeCallbacks(backspaceRepeatRunnable)
                dismissPreview()
                primaryPointerId = event.getPointerId(actionIndex)
                startPointerDown(event.getX(actionIndex), event.getY(actionIndex))
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val pIdx = event.findPointerIndex(primaryPointerId)
                if (pIdx < 0) return true
                handlePointerMove(event.getX(pIdx), event.getY(pIdx))
                return true
            }

            MotionEvent.ACTION_POINTER_UP -> {
                val pointerId = event.getPointerId(actionIndex)
                if (pointerId == primaryPointerId) {
                    finishActiveTouch(commit = true)
                    primaryPointerId = MotionEvent.INVALID_POINTER_ID
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                if (primaryPointerId != MotionEvent.INVALID_POINTER_ID) {
                    finishActiveTouch(commit = true)
                }
                primaryPointerId = MotionEvent.INVALID_POINTER_ID
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                finishActiveTouch(commit = false)
                primaryPointerId = MotionEvent.INVALID_POINTER_ID
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun startPointerDown(x: Float, y: Float) {
        handler.removeCallbacks(longPressRunnable)
        handler.removeCallbacks(backspaceRepeatRunnable)
        isSpaceDragging = false
        isBackspaceSwiping = false
        isGliding = false
        glidePath.reset()
        glideLetters.clear()

        val hit = findKeyAt(x, y) ?: return
        activeKey = hit.first
        activeRect = hit.second
        downX = x
        downY = y
        lastCursorStepX = x
        listener?.onHapticTick(false)

        if (hit.first.code in 97..122) {
            glidePath.moveTo(x, y)
            glideLetters.append(hit.first.label)
            if (showPopups) showPreview(displayAlpha(hit.first), hit.second)
        }
        handler.postDelayed(longPressRunnable, longPressDelayMs)
        invalidate()
    }

    private fun handlePointerMove(x: Float, y: Float) {
        val cur = activeKey ?: return
        if (longPressPopup?.isShowing == true) return

        val dx = x - downX
        val dy = y - downY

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
            return
        }

        if (cur.code == KeyboardLayouts.CODE_BACKSPACE && dx < -36f * density && !isBackspaceSwiping) {
            handler.removeCallbacks(longPressRunnable)
            handler.removeCallbacks(backspaceRepeatRunnable)
            isBackspaceSwiping = true
            listener?.onDeleteWord()
            listener?.onHapticTick(true)
            return
        }

        if (glideEnabled && cur.code in 97..122 && hypot(dx, dy) > 22f * density) {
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
    }

    private fun finishActiveTouch(commit: Boolean) {
        handler.removeCallbacks(longPressRunnable)
        handler.removeCallbacks(backspaceRepeatRunnable)
        dismissPreview()

        val cur = activeKey
        if (commit && cur != null && longPressPopup?.isShowing != true) {
            when {
                isSpaceDragging || isBackspaceSwiping -> Unit
                isGliding -> listener?.onGlideWord(glideLetters.toString())
                else -> listener?.onKeyPress(cur)
            }
        }
        startReleaseFade()
        springKey = activeKey
        springStartMs = System.currentTimeMillis()
        isSpaceDragging = false
        isBackspaceSwiping = false
        isGliding = false
        glidePath.reset()
        glideLetters.clear()
        activeKey = null
        activeRect = null
        invalidate()
    }

    private fun startReleaseFade() {
        if (!animationsEnabled || activeKey == null || activeRect == null) return
        fadingKey = activeKey
        fadingRect = activeRect
        fadingStartMs = System.currentTimeMillis()
    }

    private fun displayAlpha(key: KeyboardLayouts.KeyDef): String =
        if (key.code in 97..122 && shiftState > 0) key.label.uppercase() else key.label

    private fun showPreview(label: String, rect: RectF) {
        if (!isAttachedToWindow || windowToken == null) return
        try {
            val tv = previewTextView ?: TextView(context).apply {
                gravity = Gravity.CENTER
                textSize = 23f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }.also { previewTextView = it }

            tv.text = label
            tv.setTextColor(theme.textPrimary)
            tv.background = GradientDrawable().apply {
                cornerRadius = (theme.keyRadiusDp + 3f) * density
                setColor(theme.stripBg)
                setStroke((1.0f * density).toInt().coerceAtLeast(1), theme.accent)
            }

            val popW = (rect.width().coerceAtLeast(40f * density) + 8f * density).toInt()
            val popH = (50f * density).toInt()
            val popup = previewPopup ?: PopupWindow(tv, popW, popH, false).apply {
                isTouchable = false
                elevation = 10f * density
            }.also { previewPopup = it }

            val loc = IntArray(2)
            getLocationInWindow(loc)
            val px = loc[0] + rect.centerX().toInt() - popW / 2
            val py = (loc[1] + rect.top.toInt() - popH - (6f * density).toInt()).coerceAtLeast(4)
            if (popup.isShowing) {
                popup.update(px, py, popW, popH)
            } else {
                popup.width = popW
                popup.height = popH
                popup.showAtLocation(this, Gravity.NO_GRAVITY, px, py)
            }
        } catch (_: Throwable) {
        }
    }

    private fun dismissPreview() {
        try {
            previewPopup?.dismiss()
        } catch (_: Throwable) {
        }
    }

    private fun showAltsPopup(key: KeyboardLayouts.KeyDef, rect: RectF) {
        if (!isAttachedToWindow || windowToken == null) return
        try {
            val container = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                val pad = (5f * density).toInt()
                setPadding(pad, pad, pad, pad)
                background = GradientDrawable().apply {
                    cornerRadius = 12f * density
                    setColor(theme.stripBg)
                    setStroke((1.0f * density).toInt().coerceAtLeast(1), theme.accent)
                }
            }
            val popup = PopupWindow(
                container,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                true
            ).apply {
                isOutsideTouchable = true
                elevation = 12f * density
            }
            key.alts.take(8).forEach { alt ->
                val text = if (shiftState > 0 && alt.length == 1 && alt[0].isLetter()) alt.uppercase() else alt
                container.addView(TextView(context).apply {
                    this.text = text
                    textSize = 18.5f
                    setTextColor(theme.textPrimary)
                    gravity = Gravity.CENTER
                    setPadding((11f * density).toInt(), (8f * density).toInt(), (11f * density).toInt(), (8f * density).toInt())
                    setOnClickListener {
                        listener?.onCommitText(text)
                        listener?.onHapticTick(false)
                        popup.dismiss()
                    }
                })
            }
            container.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED)
            val loc = IntArray(2)
            getLocationInWindow(loc)
            val screenW = resources.displayMetrics.widthPixels
            val px = (loc[0] + rect.centerX().toInt() - container.measuredWidth / 2)
                .coerceIn(8, (screenW - container.measuredWidth - 8).coerceAtLeast(8))
            val py = (loc[1] + rect.top.toInt() - container.measuredHeight - (8f * density).toInt()).coerceAtLeast(8)
            longPressPopup = popup
            popup.showAtLocation(this, Gravity.NO_GRAVITY, px, py)
        } catch (_: Throwable) {
        }
    }

    private fun sp(value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, resources.displayMetrics)

    override fun onDetachedFromWindow() {
        dismissPopups()
        handler.removeCallbacksAndMessages(null)
        super.onDetachedFromWindow()
    }
}
