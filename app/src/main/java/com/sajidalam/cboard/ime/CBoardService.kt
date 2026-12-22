package com.sajidalam.cboard.ime

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.sajidalam.cboard.CBoardApp
import com.sajidalam.cboard.data.ClipboardDatabase
import com.sajidalam.cboard.data.ClipboardItem
import com.sajidalam.cboard.data.ClipboardRetentionPolicy
import com.sajidalam.cboard.data.PrefsManager
import com.sajidalam.cboard.engine.CalculatorEngine
import com.sajidalam.cboard.engine.EmojiCatalog
import com.sajidalam.cboard.engine.WordEngine
import com.sajidalam.cboard.theme.CBoardTheme
import com.sajidalam.cboard.ui.ClipboardActivity
import com.sajidalam.cboard.ui.MainActivity

/**
 * CBoard — ColorOS 17 Themed InputMethodService by @thesajidalam.
 *
 * Includes:
 * - Luminous Glass toolbar strip (Aqua Capsule)
 * - Smart suggestions + inline live Calculator chip + clipboard paste chip
 * - Inline Unlimited Clipboard drawer with Search, Pin, Edit, Delete, and 1–7 Day Clear
 * - Inline Safe Calculator drawer with memory (MC/MR/M+) and Insert/Copy actions
 * - Inline Emoji & Kaomoji picker with recent history
 * - Inline Text Edit Pad (D-pad cursor, Select, Copy/Cut/Paste/Select All, Undo/Redo)
 * - Incognito mode & automatic password-field protection
 */
class CBoardService : InputMethodService(), ColorOsKeyboardView.Listener {

    private enum class Panel { KEYS, CLIPBOARD, CALCULATOR, EMOJI, EDIT_PAD }

    private lateinit var prefs: PrefsManager
    private lateinit var clipboardDb: ClipboardDatabase
    private lateinit var clipboardManager: ClipboardManager
    private lateinit var audioManager: AudioManager
    private val wordEngine = WordEngine()

    private var theme: CBoardTheme = CBoardTheme.ALL.first()
    private var mode: KeyboardLayouts.Mode = KeyboardLayouts.Mode.ALPHA
    private var activePanel: Panel = Panel.KEYS
    private var shiftState: Int = 0 // 0=lower, 1=shift, 2=caps
    private var lastShiftTapTime: Long = 0L
    private var lastSpaceTapTime: Long = 0L
    private var isPasswordField: Boolean = false
    private var isSelectingText: Boolean = false
    private var currentEnterLabel: String = "↵"
    private var currentEnterAction: Int = EditorInfo.IME_ACTION_NONE
    private var lastCopiedChipText: String? = null
    private var calcExpression: String = ""
    private var calcMemory: Double = 0.0
    private var selectedClearDays: Int = 3
    private var editingClipId: Long? = null
    private var clipboardSearchQuery: String = ""
    private var activeEmojiCategoryId: String = "smileys"

    private lateinit var rootContainer: LinearLayout
    private lateinit var toolbarRow: LinearLayout
    private lateinit var suggestionStrip: LinearLayout
    private lateinit var panelContainer: FrameLayout
    private lateinit var keyboardView: ColorOsKeyboardView
    private var drawerScrollView: View? = null

    private val density by lazy { resources.displayMetrics.density }

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        captureCurrentClipboardIfAllowed()
    }

    override fun onCreate() {
        super.onCreate()
        val app = application as CBoardApp
        prefs = app.prefs
        clipboardDb = app.clipboardDb
        theme = CBoardTheme.byId(prefs.themeId)
        clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        try {
            clipboardManager.addPrimaryClipChangedListener(clipListener)
        } catch (_: Throwable) {
        }
    }

    override fun onDestroy() {
        try {
            clipboardManager.removePrimaryClipChangedListener(clipListener)
        } catch (_: Throwable) {
        }
        super.onDestroy()
    }

    override fun onCreateInputView(): View {
        theme = CBoardTheme.byId(prefs.themeId)

        rootContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setBackgroundColor(theme.bgTop)
        }

        // 1. Aqua Capsule Toolbar Row
        toolbarRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), dp(5), dp(6), dp(4))
        }
        rootContainer.addView(
            toolbarRow,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(42))
        )

        // 2. Smart Suggestions / Inline Calculator / Paste Chip Strip
        suggestionStrip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(2), dp(8), dp(4))
        }
        rootContainer.addView(
            suggestionStrip,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(34))
        )

        // 3. Swappable Panel Container (Keyboard OR Drawer)
        panelContainer = FrameLayout(this)
        keyboardView = ColorOsKeyboardView(this).apply {
            listener = this@CBoardService
        }
        panelContainer.addView(
            keyboardView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )
        rootContainer.addView(
            panelContainer,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        rebuildToolbar()
        refreshKeyboard()
        refreshSuggestions()
        return rootContainer
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        theme = CBoardTheme.byId(prefs.themeId)
        activePanel = Panel.KEYS
        editingClipId = null
        isSelectingText = false
        clearDrawerOverlay()

        val inputType = info?.inputType ?: 0
        val variation = inputType and InputType.TYPE_MASK_VARIATION
        val cls = inputType and InputType.TYPE_MASK_CLASS
        isPasswordField = variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
            variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD

        mode = when (cls) {
            InputType.TYPE_CLASS_NUMBER,
            InputType.TYPE_CLASS_PHONE -> KeyboardLayouts.Mode.NUMPAD
            else -> KeyboardLayouts.Mode.ALPHA
        }

        val action = (info?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        currentEnterAction = action
        currentEnterLabel = when (action) {
            EditorInfo.IME_ACTION_SEARCH -> "Search"
            EditorInfo.IME_ACTION_SEND -> "Send"
            EditorInfo.IME_ACTION_GO -> "Go"
            EditorInfo.IME_ACTION_NEXT -> "Next"
            EditorInfo.IME_ACTION_DONE -> "Done"
            else -> "↵"
        }

        updateAutoCapShift()
        rootContainer.setBackgroundColor(theme.bgTop)
        rebuildToolbar()
        refreshKeyboard()
        refreshSuggestions()
    }

    private fun captureCurrentClipboardIfAllowed() {
        if (!prefs.clipboardCaptureEnabled) return
        if (prefs.incognitoMode || isPasswordField) return
        try {
            val clip: ClipData = clipboardManager.primaryClip ?: return
            if (clip.itemCount <= 0) return
            val text = clip.getItemAt(0).coerceToText(this)?.toString() ?: return
            if (text.isBlank()) return
            // Respect Android 13+ sensitive clip flag
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val isSensitive = clip.description?.extras?.getBoolean(
                    android.content.ClipDescription.EXTRA_IS_SENSITIVE,
                    false
                ) == true
                if (isSensitive) return
            }
            clipboardDb.insertOrBump(text)
            lastCopiedChipText = text
            if (::suggestionStrip.isInitialized) {
                refreshSuggestions()
            }
        } catch (_: Throwable) {
        }
    }

    private fun rebuildToolbar() {
        if (!::toolbarRow.isInitialized) return
        toolbarRow.removeAllViews()
        toolbarRow.setBackgroundColor(theme.stripBg)

        val clipCount = try { clipboardDb.totalCount() } catch (_: Throwable) { 0 }
        val items = listOf(
            ToolbarItem("📋" + if (clipCount > 0) " $clipCount" else "", "Clipboard", activePanel == Panel.CLIPBOARD) {
                togglePanel(Panel.CLIPBOARD)
            },
            ToolbarItem("🧮", "Calculator", activePanel == Panel.CALCULATOR) {
                togglePanel(Panel.CALCULATOR)
            },
            ToolbarItem("☺", "Emoji", activePanel == Panel.EMOJI) {
                togglePanel(Panel.EMOJI)
            },
            ToolbarItem("⇄", "Edit Pad", activePanel == Panel.EDIT_PAD) {
                togglePanel(Panel.EDIT_PAD)
            },
            ToolbarItem("🎨", "Theme", false) {
                cycleTheme()
            },
            ToolbarItem(if (prefs.oneHandedMode == "off") "🤏" else "↔", "One Hand", prefs.oneHandedMode != "off") {
                cycleOneHandedMode()
            },
            ToolbarItem(if (prefs.incognitoMode) "🕵" else "🛡", "Incognito", prefs.incognitoMode) {
                prefs.incognitoMode = !prefs.incognitoMode
                showMiniToast(if (prefs.incognitoMode) "Incognito ON (no clipboard/learning)" else "Incognito OFF")
                rebuildToolbar()
            },
            ToolbarItem("🎙", "Voice", false) {
                triggerVoiceImeSwitch()
            },
            ToolbarItem("⚙", "Settings", false) {
                openCompanionApp()
            }
        )

        val scroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
        }
        val inner = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        items.forEach { item ->
            val pill = TextView(this).apply {
                text = item.label
                contentDescription = item.desc
                textSize = 13f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(if (item.active) theme.enterText else theme.textPrimary)
                gravity = Gravity.CENTER
                setPadding(dp(11), dp(5), dp(11), dp(5))
                background = roundedBg(
                    fill = if (item.active) theme.accent else theme.chipBg,
                    stroke = if (item.active) theme.accent else theme.chipBorder,
                    radiusDp = 16f
                )
                setOnClickListener {
                    onHapticTick(false)
                    item.onClick()
                }
            }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(30)
            ).apply {
                marginEnd = dp(6)
            }
            inner.addView(pill, lp)
        }
        scroll.addView(inner)
        toolbarRow.addView(
            scroll,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        )
    }

    private data class ToolbarItem(
        val label: String,
        val desc: String,
        val active: Boolean,
        val onClick: () -> Unit
    )

    private fun togglePanel(target: Panel) {
        activePanel = if (activePanel == target) Panel.KEYS else target
        editingClipId = null
        clearDrawerOverlay()
        when (activePanel) {
            Panel.KEYS -> {
                keyboardView.visibility = View.VISIBLE
                suggestionStrip.visibility = View.VISIBLE
                refreshKeyboard()
            }
            Panel.CLIPBOARD -> showClipboardDrawer()
            Panel.CALCULATOR -> showCalculatorDrawer()
            Panel.EMOJI -> showEmojiDrawer()
            Panel.EDIT_PAD -> showEditPadDrawer()
        }
        rebuildToolbar()
    }

    private fun clearDrawerOverlay() {
        drawerScrollView?.let { panelContainer.removeView(it) }
        drawerScrollView = null
    }

    private fun mountDrawer(view: View) {
        clearDrawerOverlay()
        keyboardView.visibility = View.GONE
        suggestionStrip.visibility = View.GONE
        val targetH = keyboardView.measuredHeight.coerceAtLeast(dp(260)) + dp(34)
        drawerScrollView = view
        panelContainer.addView(
            view,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, targetH)
        )
    }

    private fun refreshKeyboard() {
        if (!::keyboardView.isInitialized) return
        val rows = KeyboardLayouts.buildRows(
            mode = mode,
            layoutType = prefs.layoutType,
            showNumberRow = prefs.showNumberRow,
            enterLabel = currentEnterLabel
        )
        keyboardView.applyConfig(
            theme = theme,
            rows = rows,
            shiftState = shiftState,
            showBorders = prefs.showKeyBorders,
            heightScalePercent = prefs.keyboardHeightPercent,
            oneHandedMode = prefs.oneHandedMode,
            spaceCursorEnabled = prefs.spacebarCursorEnabled,
            glideEnabled = prefs.glideTypingEnabled
        )
    }

    private fun refreshSuggestions() {
        if (!::suggestionStrip.isInitialized) return
        suggestionStrip.removeAllViews()
        suggestionStrip.setBackgroundColor(theme.bgTop)

        if (isPasswordField || !prefs.showSuggestions) {
            val badge = TextView(this).apply {
                text = if (isPasswordField) "🔒 Protected field · Clipboard & learning paused"
                else if (prefs.incognitoMode) "🕵 Incognito mode active"
                else "CBoard · @thesajidalam"
                textSize = 11.5f
                setTextColor(theme.textSecondary)
                gravity = Gravity.CENTER
            }
            suggestionStrip.addView(
                badge,
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT)
            )
            return
        }

        val before = currentInputConnection?.getTextBeforeCursor(64, 0)?.toString() ?: ""

        // 1. Live Inline Calculator Result Chip!
        if (prefs.inlineCalcChip) {
            val mathHit = CalculatorEngine.detectInlineExpression(before)
            if (mathHit != null) {
                val (expr, formatted) = mathHit
                val chip = makeSuggestionChip("🧮 $expr = $formatted", highlight = true) {
                    val ic = currentInputConnection ?: return@makeSuggestionChip
                    ic.deleteSurroundingText(expr.length, 0)
                    ic.commitText(formatted, 1)
                    onHapticTick(true)
                    refreshSuggestions()
                }
                suggestionStrip.addView(chip)
                return
            }
        }

        // 2. Recent Clipboard Paste Chip (if freshly copied)
        val clipChip = lastCopiedChipText
        if (!clipChip.isNullOrBlank()) {
            val preview = clipChip.replace('\n', ' ').let { if (it.length > 26) it.take(26) + "…" else it }
            val chip = makeSuggestionChip("📋 $preview", highlight = true) {
                currentInputConnection?.commitText(clipChip, 1)
                lastCopiedChipText = null
                onHapticTick(false)
                refreshSuggestions()
            }
            suggestionStrip.addView(chip)
            return
        }

        // 3. Smart Word Suggestions / Next-Word Prediction
        val (prefix, prevWord) = extractTypingContext(before)
        val suggestions = wordEngine.suggest(prefix, prevWord, limit = 3)
        suggestions.forEach { word ->
            val lp = LinearLayout.LayoutParams(0, dp(28), 1f).apply {
                marginEnd = dp(4)
            }
            val tv = TextView(this).apply {
                text = word
                textSize = 13.5f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(theme.textPrimary)
                gravity = Gravity.CENTER
                maxLines = 1
                background = roundedBg(theme.chipBg, theme.chipBorder, 12f)
                setOnClickListener {
                    applySuggestion(word, prefix.length)
                }
            }
            suggestionStrip.addView(tv, lp)
        }
    }

    private fun makeSuggestionChip(text: String, highlight: Boolean, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            this.text = text
            textSize = 12.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(if (highlight) theme.enterText else theme.textPrimary)
            gravity = Gravity.CENTER
            maxLines = 1
            setPadding(dp(12), dp(3), dp(12), dp(3))
            background = roundedBg(
                fill = if (highlight) theme.accent else theme.chipBg,
                stroke = if (highlight) theme.accent else theme.chipBorder,
                radiusDp = 14f
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(28)
            )
            setOnClickListener { onClick() }
        }
    }

    private fun applySuggestion(word: String, replaceLen: Int) {
        val ic = currentInputConnection ?: return
        if (replaceLen > 0) {
            ic.deleteSurroundingText(replaceLen, 0)
        }
        ic.commitText("$word ", 1)
        wordEngine.learnWord(word, prefs.incognitoMode || isPasswordField)
        onHapticTick(false)
        updateAutoCapShift()
        refreshSuggestions()
    }

    private fun extractTypingContext(before: String): Pair<String, String> {
        if (before.isEmpty()) return "" to ""
        var i = before.length - 1
        while (i >= 0 && (before[i].isLetter() || before[i] == '\'')) i--
        val prefix = before.substring(i + 1)
        val prior = before.substring(0, (i + 1).coerceAtLeast(0)).trimEnd()
        val prevWord = prior.takeLastWhile { it.isLetter() || it == '\'' }
        return prefix to prevWord
    }

    // --- ColorOsKeyboardView.Listener ---

    override fun onKeyPress(key: KeyboardLayouts.KeyDef) {
        val ic = currentInputConnection ?: return
        if (prefs.soundEnabled) {
            val sound = when (key.code) {
                KeyboardLayouts.CODE_BACKSPACE -> AudioManager.FX_KEYPRESS_DELETE
                KeyboardLayouts.CODE_SPACE -> AudioManager.FX_KEYPRESS_SPACEBAR
                KeyboardLayouts.CODE_ENTER -> AudioManager.FX_KEYPRESS_RETURN
                else -> AudioManager.FX_KEYPRESS_STANDARD
            }
            audioManager.playSoundEffect(sound, 0.45f)
        }

        when (key.code) {
            KeyboardLayouts.CODE_SHIFT -> {
                val now = System.currentTimeMillis()
                shiftState = if (now - lastShiftTapTime < 350L && shiftState == 1) 2
                else if (shiftState > 0) 0 else 1
                lastShiftTapTime = now
                keyboardView.updateShiftState(shiftState)
            }
            KeyboardLayouts.CODE_BACKSPACE -> {
                val selected = ic.getSelectedText(0)
                if (!selected.isNullOrEmpty()) {
                    ic.commitText("", 1)
                } else {
                    ic.deleteSurroundingText(1, 0)
                }
                updateAutoCapShift()
                refreshSuggestions()
            }
            KeyboardLayouts.CODE_SYMBOLS_1 -> {
                mode = KeyboardLayouts.Mode.SYMBOLS_1
                refreshKeyboard()
            }
            KeyboardLayouts.CODE_SYMBOLS_2 -> {
                mode = KeyboardLayouts.Mode.SYMBOLS_2
                refreshKeyboard()
            }
            KeyboardLayouts.CODE_ALPHA -> {
                mode = KeyboardLayouts.Mode.ALPHA
                updateAutoCapShift()
                refreshKeyboard()
            }
            KeyboardLayouts.CODE_EMOJI -> togglePanel(Panel.EMOJI)
            KeyboardLayouts.CODE_GLOBE -> switchToNextInputMethod(false)
            KeyboardLayouts.CODE_SPACE -> {
                val now = System.currentTimeMillis()
                val before = ic.getTextBeforeCursor(40, 0)?.toString() ?: ""
                // Learn completed word before space
                val (typedWord, _) = extractTypingContext(before)
                if (typedWord.isNotEmpty()) {
                    wordEngine.learnWord(typedWord, prefs.incognitoMode || isPasswordField)
                }

                if (prefs.doubleSpacePeriod && now - lastSpaceTapTime < 320L &&
                    before.endsWith(" ") && before.length >= 2 && before[before.length - 2].isLetterOrDigit()
                ) {
                    ic.deleteSurroundingText(1, 0)
                    ic.commitText(". ", 1)
                } else {
                    // Light autocorrect if typed word is unknown and obvious typo
                    ic.commitText(" ", 1)
                }
                lastSpaceTapTime = now
                updateAutoCapShift()
                refreshSuggestions()
            }
            KeyboardLayouts.CODE_ENTER -> {
                when (currentEnterAction) {
                    EditorInfo.IME_ACTION_SEARCH,
                    EditorInfo.IME_ACTION_SEND,
                    EditorInfo.IME_ACTION_GO,
                    EditorInfo.IME_ACTION_NEXT,
                    EditorInfo.IME_ACTION_DONE -> ic.performEditorAction(currentEnterAction)
                    else -> ic.commitText("\n", 1)
                }
                updateAutoCapShift()
                refreshSuggestions()
            }
            else -> {
                val ch = key.code.toChar()
                val out = if (ch.isLetter() && shiftState > 0) ch.uppercaseChar().toString() else ch.toString()
                ic.commitText(out, 1)
                lastCopiedChipText = null
                if (shiftState == 1) {
                    shiftState = 0
                    keyboardView.updateShiftState(shiftState)
                }
                refreshSuggestions()
            }
        }
    }

    override fun onCommitText(text: String) {
        currentInputConnection?.commitText(text, 1)
        lastCopiedChipText = null
        refreshSuggestions()
    }

    override fun onCursorMove(delta: Int) {
        val ic = currentInputConnection ?: return
        val keyCode = if (delta > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
        repeat(kotlin.math.abs(delta).coerceAtMost(8)) {
            if (isSelectingText) {
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_SHIFT_LEFT))
            }
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
            if (isSelectingText) {
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_SHIFT_LEFT))
            }
        }
        refreshSuggestions()
    }

    override fun onDeleteWord() {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(64, 0)?.toString() ?: return
        if (before.isEmpty()) return
        var i = before.length
        while (i > 0 && before[i - 1].isWhitespace()) i--
        while (i > 0 && !before[i - 1].isWhitespace()) i--
        val deleteCount = (before.length - i).coerceAtLeast(1)
        ic.deleteSurroundingText(deleteCount, 0)
        updateAutoCapShift()
        refreshSuggestions()
    }

    override fun onGlideWord(visitedLetters: String) {
        val word = wordEngine.decodeGlide(visitedLetters) ?: return
        val formatted = if (shiftState > 0) word.replaceFirstChar { it.uppercaseChar() } else word
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(2, 0)?.toString() ?: ""
        val leadingSpace = if (before.isNotEmpty() && !before.last().isWhitespace()) " " else ""
        ic.commitText("$leadingSpace$formatted ", 1)
        if (shiftState == 1) {
            shiftState = 0
            keyboardView.updateShiftState(shiftState)
        }
        onHapticTick(true)
        refreshSuggestions()
    }

    override fun onHapticTick(strong: Boolean) {
        if (!prefs.hapticsEnabled) return
        try {
            val ms = (if (strong) prefs.hapticStrengthMs + 10 else prefs.hapticStrengthMs).toLong()
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(ms)
            }
        } catch (_: Throwable) {
        }
    }

    private fun updateAutoCapShift() {
        if (!prefs.autoCapsEnabled || mode != KeyboardLayouts.Mode.ALPHA || shiftState == 2) return
        val before = currentInputConnection?.getTextBeforeCursor(10, 0)?.toString() ?: ""
        val trimmed = before.trimEnd()
        val shouldCap = before.isEmpty() || before.endsWith("\n") ||
            trimmed.endsWith(".") || trimmed.endsWith("!") || trimmed.endsWith("?")
        shiftState = if (shouldCap) 1 else 0
        if (::keyboardView.isInitialized) {
            keyboardView.updateShiftState(shiftState)
        }
    }

    // --- INLINE UNLIMITED CLIPBOARD DRAWER (Edit + 1–7 Day Clear) ---

    private fun showClipboardDrawer() {
        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(theme.bgTop)
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }

        // Header row: title + Back + Full Manager button
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = "Unlimited Clipboard (${clipboardDb.totalCount()})"
            textSize = 13.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(theme.textPrimary)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val fullBtn = smallActionPill("Full Studio ↗") {
            val intent = Intent(this, ClipboardActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        }
        val closeBtn = smallActionPill("⌨ Keys") { togglePanel(Panel.KEYS) }
        header.addView(title)
        header.addView(fullBtn)
        header.addView(closeBtn)
        wrapper.addView(header)

        // Selective Clear Old Stuff (1–7 Days) bar
        val clearBar = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setPadding(0, dp(6), 0, dp(6))
        }
        val clearInner = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        for (d in 1..7) {
            val active = selectedClearDays == d
            val pill = TextView(this).apply {
                text = "${d}d"
                textSize = 11.5f
                setTextColor(if (active) theme.enterText else theme.textSecondary)
                setPadding(dp(9), dp(4), dp(9), dp(4))
                background = roundedBg(
                    fill = if (active) theme.accent else theme.chipBg,
                    stroke = if (active) theme.accent else theme.chipBorder,
                    radiusDp = 12f
                )
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(4) }
                setOnClickListener {
                    selectedClearDays = d
                    showClipboardDrawer()
                }
            }
            clearInner.addView(pill)
        }
        val eligibleCount = clipboardDb.countOlderThanDays(selectedClearDays, prefs.protectPinnedOnClear)
        val clearActionBtn = TextView(this).apply {
            text = "Clear >${selectedClearDays}d ($eligibleCount)"
            textSize = 11.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(Color.WHITE)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            background = roundedBg(Color.parseColor("#E11D48"), Color.parseColor("#FB7185"), 12f)
            setOnClickListener {
                val removed = clipboardDb.deleteOlderThanDays(selectedClearDays, prefs.protectPinnedOnClear)
                showMiniToast("Cleared $removed unpinned clip(s) older than ${selectedClearDays}d")
                rebuildToolbar()
                showClipboardDrawer()
            }
        }
        clearInner.addView(clearActionBtn)
        clearBar.addView(clearInner)
        wrapper.addView(clearBar)

        // Inline Edit Box (shown when editing a clip!)
        val editTargetId = editingClipId
        if (editTargetId != null) {
            val targetItem = clipboardDb.getAll().firstOrNull { it.id == editTargetId }
            if (targetItem != null) {
                val editRow = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = roundedBg(theme.stripBg, theme.accent, 12f)
                    setPadding(dp(8), dp(6), dp(8), dp(6))
                }
                val input = EditText(this).apply {
                    setText(targetItem.content)
                    setTextColor(theme.textPrimary)
                    setHintTextColor(theme.textSecondary)
                    textSize = 13f
                    maxLines = 4
                    setBackgroundColor(Color.TRANSPARENT)
                }
                val btnRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.END
                }
                btnRow.addView(smallActionPill("Cancel") {
                    editingClipId = null
                    showClipboardDrawer()
                })
                btnRow.addView(smallActionPill("Save Edit", highlight = true) {
                    val updated = input.text.toString()
                    if (updated.isNotBlank()) {
                        clipboardDb.updateContent(editTargetId, updated)
                        showMiniToast("Clip updated")
                    }
                    editingClipId = null
                    showClipboardDrawer()
                })
                editRow.addView(input)
                editRow.addView(btnRow)
                wrapper.addView(editRow)
            }
        }

        // Scrollable clip cards
        val scroll = ScrollView(this)
        val listCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val clips = clipboardDb.getAll(clipboardSearchQuery)
        if (clips.isEmpty()) {
            listCol.addView(TextView(this).apply {
                text = "Clipboard is empty. Copy any text to save it here (unlimited history, 100% offline)."
                textSize = 12.5f
                setTextColor(theme.textSecondary)
                gravity = Gravity.CENTER
                setPadding(dp(16), dp(24), dp(16), dp(24))
            })
        } else {
            clips.forEach { item ->
                listCol.addView(buildClipCard(item))
            }
        }
        scroll.addView(listCol)
        wrapper.addView(
            scroll,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        )
        mountDrawer(wrapper)
    }

    private fun buildClipCard(item: ClipboardItem): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg(theme.keyTop, if (item.pinned) theme.accent else theme.keyBorder, 12f)
            setPadding(dp(10), dp(7), dp(10), dp(7))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
            setOnClickListener {
                currentInputConnection?.commitText(item.content, 1)
                onHapticTick(false)
                showMiniToast("Pasted")
            }
        }

        val textView = TextView(this).apply {
            text = item.content
            textSize = 13f
            setTextColor(theme.textPrimary)
            maxLines = 2
        }
        card.addView(textView)

        val metaRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(4), 0, 0)
        }
        val age = TextView(this).apply {
            val pinTag = if (item.pinned) "📌 Pinned · " else ""
            val encTag = if (item.encrypted) "🔒 " else ""
            text = "$pinTag$encTag${ClipboardRetentionPolicy.formatRelativeAge(item.createdAt)} · ${item.content.length} chars"
            textSize = 10.5f
            setTextColor(theme.textSecondary)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        metaRow.addView(age)
        metaRow.addView(smallActionPill(if (item.pinned) "Unpin" else "Pin") {
            clipboardDb.setPinned(item.id, !item.pinned)
            showClipboardDrawer()
        })
        metaRow.addView(smallActionPill("Edit") {
            editingClipId = item.id
            showClipboardDrawer()
        })
        metaRow.addView(smallActionPill("Del") {
            clipboardDb.deleteById(item.id)
            rebuildToolbar()
            showClipboardDrawer()
        })
        card.addView(metaRow)
        return card
    }

    // --- INLINE SAFE CALCULATOR DRAWER ---

    private fun showCalculatorDrawer() {
        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(theme.bgTop)
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }

        val eval = if (calcExpression.isNotBlank()) CalculatorEngine.evaluate(calcExpression) else null
        val resultStr = when (eval) {
            is CalculatorEngine.CalcResult.Success -> eval.formatted
            is CalculatorEngine.CalcResult.Error -> eval.message
            null -> "0"
        }

        // Display Card
        val display = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg(theme.stripBg, theme.keyBorder, 14f)
            setPadding(dp(12), dp(6), dp(12), dp(6))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
        }
        display.addView(TextView(this).apply {
            text = if (calcExpression.isBlank()) "Type calculation…" else calcExpression
            textSize = 13f
            setTextColor(theme.textSecondary)
            gravity = Gravity.END
            maxLines = 1
        })
        display.addView(TextView(this).apply {
            text = "= $resultStr"
            textSize = 20f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(theme.accent)
            gravity = Gravity.END
            maxLines = 1
        })
        val actionBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, dp(4), 0, 0)
        }
        actionBar.addView(smallActionPill("Copy") {
            if (eval is CalculatorEngine.CalcResult.Success) {
                clipboardManager.setPrimaryClip(ClipData.newPlainText("CBoard Calc", eval.formatted))
                showMiniToast("Copied ${eval.formatted}")
            }
        })
        actionBar.addView(smallActionPill("Insert Expr") {
            if (eval is CalculatorEngine.CalcResult.Success) {
                currentInputConnection?.commitText("$calcExpression = ${eval.formatted}", 1)
                togglePanel(Panel.KEYS)
            }
        })
        actionBar.addView(smallActionPill("Insert Result", highlight = true) {
            if (eval is CalculatorEngine.CalcResult.Success) {
                currentInputConnection?.commitText(eval.formatted, 1)
                togglePanel(Panel.KEYS)
            }
        })
        actionBar.addView(smallActionPill("⌨") { togglePanel(Panel.KEYS) })
        display.addView(actionBar)
        wrapper.addView(display)

        val gridRows = listOf(
            listOf("C", "⌫", "(", ")", "÷"),
            listOf("MC", "7", "8", "9", "×"),
            listOf("MR", "4", "5", "6", "-"),
            listOf("M+", "1", "2", "3", "+"),
            listOf("√(", "0", ".", "%", "=")
        )

        gridRows.forEach { r ->
            val rowView = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
                ).apply { bottomMargin = dp(4) }
            }
            r.forEach { token ->
                val isOp = token in listOf("÷", "×", "-", "+", "=", "%", "√(")
                val btn = TextView(this).apply {
                    text = token
                    textSize = 15.5f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    gravity = Gravity.CENTER
                    setTextColor(if (token == "=") theme.enterText else if (isOp) theme.accent else theme.textPrimary)
                    background = roundedBg(
                        fill = if (token == "=") theme.accent else if (isOp) theme.fnKeyTop else theme.keyTop,
                        stroke = theme.keyBorder,
                        radiusDp = 10f
                    )
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                        marginEnd = dp(4)
                    }
                    setOnClickListener {
                        onHapticTick(false)
                        handleCalcToken(token)
                    }
                }
                rowView.addView(btn)
            }
            wrapper.addView(rowView)
        }
        mountDrawer(wrapper)
    }

    private fun handleCalcToken(token: String) {
        when (token) {
            "C" -> calcExpression = ""
            "⌫" -> if (calcExpression.isNotEmpty()) calcExpression = calcExpression.dropLast(1)
            "MC" -> {
                calcMemory = 0.0
                showMiniToast("Memory cleared")
            }
            "MR" -> calcExpression += CalculatorEngine.formatNumber(calcMemory)
            "M+" -> {
                val res = CalculatorEngine.evaluate(calcExpression)
                if (res is CalculatorEngine.CalcResult.Success) {
                    calcMemory += res.value
                    showMiniToast("M = ${CalculatorEngine.formatNumber(calcMemory)}")
                }
            }
            "=" -> {
                val res = CalculatorEngine.evaluate(calcExpression)
                if (res is CalculatorEngine.CalcResult.Success) {
                    calcExpression = res.formatted
                }
            }
            else -> calcExpression += token
        }
        showCalculatorDrawer()
    }

    // --- INLINE EMOJI & KAOMOJI DRAWER ---

    private fun showEmojiDrawer() {
        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(theme.bgTop)
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }

        // Category Tabs
        val tabsScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val allCats = buildList {
            if (prefs.recentEmojis.isNotEmpty()) {
                add(EmojiCatalog.Category("recent", "🕘", "Recent", prefs.recentEmojis))
            }
            addAll(EmojiCatalog.categories)
        }
        allCats.forEach { cat ->
            val active = activeEmojiCategoryId == cat.id
            tabs.addView(TextView(this).apply {
                text = "${cat.icon} ${cat.label}"
                textSize = 11.5f
                setTextColor(if (active) theme.enterText else theme.textPrimary)
                setPadding(dp(10), dp(4), dp(10), dp(4))
                background = roundedBg(if (active) theme.accent else theme.chipBg, theme.chipBorder, 12f)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(4) }
                setOnClickListener {
                    activeEmojiCategoryId = cat.id
                    showEmojiDrawer()
                }
            })
        }
        tabs.addView(smallActionPill("⌫") {
            currentInputConnection?.deleteSurroundingText(1, 0)
            onHapticTick(false)
        })
        tabs.addView(smallActionPill("ABC", highlight = true) { togglePanel(Panel.KEYS) })
        tabsScroll.addView(tabs)
        wrapper.addView(tabsScroll)

        val activeCat = allCats.firstOrNull { it.id == activeEmojiCategoryId } ?: EmojiCatalog.categories.first()
        val isKaomoji = activeCat.id == "kaomoji"
        val cols = if (isKaomoji) 2 else 7

        val scroll = ScrollView(this)
        val grid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(6), 0, 0)
        }
        activeCat.items.chunked(cols).forEach { chunk ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            chunk.forEach { emoji ->
                row.addView(TextView(this).apply {
                    text = emoji
                    textSize = if (isKaomoji) 13f else 22f
                    setTextColor(theme.textPrimary)
                    gravity = Gravity.CENTER
                    setPadding(dp(4), dp(7), dp(4), dp(7))
                    background = if (isKaomoji) roundedBg(theme.chipBg, theme.chipBorder, 10f) else null
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (isKaomoji) {
                            marginEnd = dp(4)
                            bottomMargin = dp(4)
                        }
                    }
                    setOnClickListener {
                        currentInputConnection?.commitText(emoji, 1)
                        prefs.recordRecentEmoji(emoji)
                        onHapticTick(false)
                    }
                })
            }
            repeat(cols - chunk.size) {
                row.addView(View(this).apply {
                    layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
                })
            }
            grid.addView(row)
        }
        scroll.addView(grid)
        wrapper.addView(
            scroll,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        )
        mountDrawer(wrapper)
    }

    // --- INLINE TEXT EDIT PAD (Gboard Cursor Control) ---

    private fun showEditPadDrawer() {
        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(theme.bgTop)
            setPadding(dp(10), dp(10), dp(10), dp(10))
        }

        val rows = listOf(
            listOf("Select All" to { currentInputConnection?.performContextMenuAction(android.R.id.selectAll) },
                "↑" to { sendDpad(KeyEvent.KEYCODE_DPAD_UP) },
                "Copy" to { currentInputConnection?.performContextMenuAction(android.R.id.copy) }),
            listOf("←" to { sendDpad(KeyEvent.KEYCODE_DPAD_LEFT) },
                (if (isSelectingText) "Selecting ✓" else "Select") to {
                    isSelectingText = !isSelectingText
                    showEditPadDrawer()
                    true
                },
                "→" to { sendDpad(KeyEvent.KEYCODE_DPAD_RIGHT) }),
            listOf("Cut" to { currentInputConnection?.performContextMenuAction(android.R.id.cut) },
                "↓" to { sendDpad(KeyEvent.KEYCODE_DPAD_DOWN) },
                "Paste" to { currentInputConnection?.performContextMenuAction(android.R.id.paste) }),
            listOf("Home" to { sendDpad(KeyEvent.KEYCODE_MOVE_HOME) },
                "End" to { sendDpad(KeyEvent.KEYCODE_MOVE_END) },
                "⌨ Keys" to { togglePanel(Panel.KEYS); true })
        )

        rows.forEach { items ->
            val r = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
                ).apply { bottomMargin = dp(6) }
            }
            items.forEach { (label, action) ->
                val active = label.startsWith("Selecting")
                r.addView(TextView(this).apply {
                    text = label
                    textSize = 13.5f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(if (active) theme.enterText else theme.textPrimary)
                    gravity = Gravity.CENTER
                    background = roundedBg(if (active) theme.accent else theme.keyTop, theme.keyBorder, 12f)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                        marginEnd = dp(6)
                    }
                    setOnClickListener {
                        onHapticTick(false)
                        action()
                    }
                })
            }
            wrapper.addView(r)
        }
        mountDrawer(wrapper)
    }

    private fun sendDpad(keyCode: Int) {
        val ic = currentInputConnection ?: return
        if (isSelectingText) ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_SHIFT_LEFT))
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        if (isSelectingText) ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_SHIFT_LEFT))
    }

    private fun cycleTheme() {
        val all = CBoardTheme.ALL
        val nextIdx = (all.indexOfFirst { it.id == theme.id } + 1) % all.size
        theme = all[nextIdx]
        prefs.themeId = theme.id
        rootContainer.setBackgroundColor(theme.bgTop)
        rebuildToolbar()
        refreshKeyboard()
        refreshSuggestions()
        if (activePanel != Panel.KEYS) {
            when (activePanel) {
                Panel.CLIPBOARD -> showClipboardDrawer()
                Panel.CALCULATOR -> showCalculatorDrawer()
                Panel.EMOJI -> showEmojiDrawer()
                Panel.EDIT_PAD -> showEditPadDrawer()
                Panel.KEYS -> Unit
            }
        }
        showMiniToast("Theme: ${theme.name}")
    }

    private fun cycleOneHandedMode() {
        prefs.oneHandedMode = when (prefs.oneHandedMode) {
            "off" -> "right"
            "right" -> "left"
            else -> "off"
        }
        showMiniToast("One-Handed: ${prefs.oneHandedMode.uppercase()}")
        rebuildToolbar()
        refreshKeyboard()
    }

    private fun triggerVoiceImeSwitch() {
        try {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            val switched = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                switchToNextInputMethod(true)
            } else {
                false
            }
            if (!switched) {
                imm.showInputMethodPicker()
            }
        } catch (_: Throwable) {
            showMiniToast("Voice input not available on this device")
        }
    }

    private fun openCompanionApp() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(intent)
    }

    private fun smallActionPill(label: String, highlight: Boolean = false, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 11f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(if (highlight) theme.enterText else theme.textPrimary)
            setPadding(dp(8), dp(4), dp(8), dp(4))
            background = roundedBg(
                fill = if (highlight) theme.accent else theme.chipBg,
                stroke = if (highlight) theme.accent else theme.chipBorder,
                radiusDp = 10f
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(4) }
            setOnClickListener {
                onHapticTick(false)
                onClick()
            }
        }
    }

    private fun roundedBg(fill: Int, stroke: Int, radiusDp: Float): GradientDrawable =
        GradientDrawable().apply {
            setColor(fill)
            cornerRadius = radiusDp * density
            setStroke((0.8f * density).toInt().coerceAtLeast(1), stroke)
        }

    private fun showMiniToast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private fun dp(v: Int): Int = (v * density).toInt()
}
