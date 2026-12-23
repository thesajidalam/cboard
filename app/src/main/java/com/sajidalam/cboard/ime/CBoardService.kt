package com.sajidalam.cboard.ime

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.text.InputType
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.sajidalam.cboard.CBoardApp
import com.sajidalam.cboard.R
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Hardened, offline-first InputMethodService for CBoard.
 * Operates completely independently of MainActivity.
 */
class CBoardService : InputMethodService(), ColorOsKeyboardView.Listener {

    private enum class Panel {
        KEYS, CLIPBOARD, CALCULATOR, EMOJI, EDIT_PAD, SNIPPETS, OVERFLOW, ONLINE_INFO
    }

    private lateinit var prefs: PrefsManager
    private lateinit var db: ClipboardDatabase
    private lateinit var clipboardManager: ClipboardManager
    private lateinit var audioManager: AudioManager
    private val wordEngine = WordEngine()

    private var theme: CBoardTheme = CBoardTheme.PRESETS.first()
    private var mode: KeyboardLayouts.Mode = KeyboardLayouts.Mode.ALPHA
    private var activePanel: Panel = Panel.KEYS
    private var shiftState: Int = 0
    private var lastShiftTapMs: Long = 0L
    private var lastSpaceTapMs: Long = 0L
    private var isPasswordField: Boolean = false
    private var isSelectingText: Boolean = false
    private var currentEnterAction: Int = EditorInfo.IME_ACTION_NONE
    private var lastCopiedChipText: String? = null
    private var calcExpression: String = ""
    private var calcMemory: Double = 0.0
    private var showCalcHistory: Boolean = false
    private var selectedClearDays: Int = 3
    private var clipSortFrequent: Boolean = false
    private var activeEmojiCat: String = "smileys"
    private var onlineInfoMode: String = "gif"

    private lateinit var rootContainer: LinearLayout
    private lateinit var toolbarRow: LinearLayout
    private lateinit var suggestionStrip: LinearLayout
    private lateinit var panelContainer: FrameLayout
    private lateinit var keyboardView: ColorOsKeyboardView
    private var drawerView: View? = null

    private val density by lazy { resources.displayMetrics.density }

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        captureClipboardIfAllowed()
    }

    override fun onCreate() {
        super.onCreate()
        val app = application as CBoardApp
        prefs = app.prefs
        db = app.clipboardDb
        theme = CBoardTheme.active(prefs)
        clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        wordEngine.syncDictionary(db.getUserDictionaryMap())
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
        if (::keyboardView.isInitialized) keyboardView.dismissPopups()
        super.onDestroy()
    }

    private var glassActive = false

    private fun surface(color: Int): Int =
        if (glassActive) (color and 0x00FFFFFF) or (0xB8 shl 24) else color

    /** Blurs whatever sits behind the keyboard; stays opaque where the system can't. */
    private fun applyWindowBlur() {
        if (android.os.Build.VERSION.SDK_INT < 31) return
        val w = window?.window ?: return
        val wm = getSystemService(android.view.WindowManager::class.java)
        glassActive = wm?.isCrossWindowBlurEnabled == true
        if (glassActive) {
            w.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0))
        }
        w.setBackgroundBlurRadius(if (glassActive) (24 * resources.displayMetrics.density).toInt() else 0)
        keyboardView.glassActive = glassActive
    }

    override fun onCreateInputView(): View {
        theme = CBoardTheme.active(prefs)

        rootContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setBackgroundColor(surface(theme.bgTop))
        }

        toolbarRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), dp(5), dp(6), dp(4))
        }
        rootContainer.addView(
            toolbarRow,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(42))
        )

        suggestionStrip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(1), dp(8), dp(4))
        }
        rootContainer.addView(
            suggestionStrip,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(34))
        )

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
        if (!::rootContainer.isInitialized) return
        theme = CBoardTheme.active(prefs)
        wordEngine.syncDictionary(db.getUserDictionaryMap())

        activePanel = Panel.KEYS
        isSelectingText = false
        clearDrawer()
        keyboardView.dismissPopups()
        keyboardView.visibility = View.VISIBLE
        suggestionStrip.visibility = View.VISIBLE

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

        currentEnterAction = (info?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        updateAutoCapShift()
        applyWindowBlur()
        rootContainer.setBackgroundColor(surface(theme.bgTop))
        rebuildToolbar()
        refreshKeyboard()
        refreshSuggestions()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        if (::keyboardView.isInitialized) keyboardView.dismissPopups()
        super.onFinishInputView(finishingInput)
    }

    override fun onWindowHidden() {
        if (::keyboardView.isInitialized) keyboardView.dismissPopups()
        super.onWindowHidden()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (::keyboardView.isInitialized) {
            keyboardView.dismissPopups()
            refreshKeyboard()
        }
    }

    private fun captureClipboardIfAllowed() {
        if (!prefs.clipboardCaptureEnabled || prefs.incognitoMode || isPasswordField) return
        try {
            val clip: ClipData = clipboardManager.primaryClip ?: return
            if (clip.itemCount <= 0) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val sensitive = clip.description?.extras?.getBoolean(
                    ClipDescription.EXTRA_IS_SENSITIVE, false
                ) == true
                if (sensitive) return
            }
            val text = clip.getItemAt(0).coerceToText(this)?.toString() ?: return
            if (text.isBlank()) return
            db.insertOrBump(text)
            lastCopiedChipText = text
            if (::suggestionStrip.isInitialized && activePanel == Panel.KEYS) {
                refreshSuggestions()
                rebuildToolbar()
            }
        } catch (_: Throwable) {
        }
    }

    private fun rebuildToolbar() {
        if (!::toolbarRow.isInitialized) return
        toolbarRow.removeAllViews()
        toolbarRow.background = GradientDrawable().apply {
            setColor(theme.stripBg)
            setStroke(1, theme.stripBorder)
        }

        val clipCount = db.totalCount()
        val scroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val buttons = listOf(
            ToolIcon(R.drawable.ic_clipboard, "Clipboard", activePanel == Panel.CLIPBOARD, if (clipCount > 0) clipCount else 0) {
                togglePanel(Panel.CLIPBOARD)
            },
            ToolIcon(R.drawable.ic_emoji, "Emoji", activePanel == Panel.EMOJI) {
                togglePanel(Panel.EMOJI)
            },
            ToolIcon(R.drawable.ic_gif, "GIF", activePanel == Panel.ONLINE_INFO && onlineInfoMode == "gif") {
                onlineInfoMode = "gif"
                togglePanel(Panel.ONLINE_INFO)
            },
            ToolIcon(R.drawable.ic_translate, "Translate", activePanel == Panel.ONLINE_INFO && onlineInfoMode == "translate") {
                onlineInfoMode = "translate"
                togglePanel(Panel.ONLINE_INFO)
            },
            ToolIcon(R.drawable.ic_calculator, "Calculator", activePanel == Panel.CALCULATOR) {
                togglePanel(Panel.CALCULATOR)
            },
            ToolIcon(R.drawable.ic_palette, "Theme", false) {
                cycleTheme()
            },
            ToolIcon(R.drawable.ic_mic, "Voice", false) {
                triggerVoiceSwitch()
            },
            ToolIcon(R.drawable.ic_settings, "Settings", false) {
                openActivity(MainActivity::class.java)
            },
            ToolIcon(R.drawable.ic_more, "More", activePanel == Panel.OVERFLOW) {
                togglePanel(Panel.OVERFLOW)
            }
        )

        buttons.forEach { btn ->
            val container = FrameLayout(this).apply {
                contentDescription = btn.desc
                background = roundedBg(
                    fill = if (btn.active) theme.accent else Color.TRANSPARENT,
                    stroke = if (btn.active) theme.accent else Color.TRANSPARENT,
                    radiusDp = 12f
                )
                setOnClickListener {
                    onHapticTick(false)
                    btn.onClick()
                }
            }
            val iv = ImageView(this).apply {
                setImageResource(btn.iconRes)
                setColorFilter(if (btn.active) theme.enterText else theme.textPrimary)
                scaleType = ImageView.ScaleType.FIT_CENTER
                setPadding(dp(8), dp(6), dp(8), dp(6))
            }
            container.addView(iv, FrameLayout.LayoutParams(dp(36), dp(32), Gravity.CENTER))

            if (btn.badgeCount > 0 && !btn.active) {
                val badge = TextView(this).apply {
                    text = if (btn.badgeCount > 99) "99+" else btn.badgeCount.toString()
                    textSize = 8.5f
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    setTextColor(theme.enterText)
                    setPadding(dp(3), 0, dp(3), 0)
                    background = roundedBg(theme.accent, theme.stripBg, 8f)
                }
                container.addView(
                    badge,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.TOP or Gravity.END
                    ).apply {
                        topMargin = dp(1)
                        marginEnd = dp(1)
                    }
                )
            }

            row.addView(
                container,
                LinearLayout.LayoutParams(dp(38), dp(32)).apply { marginEnd = dp(4) }
            )
        }

        if (prefs.incognitoMode) {
            row.addView(makeIconView(R.drawable.ic_incognito, theme.accent, 16).apply {
                setPadding(dp(4), dp(4), dp(4), dp(4))
            })
        }

        scroll.addView(row)
        toolbarRow.addView(scroll)
    }

    private data class ToolIcon(
        val iconRes: Int,
        val desc: String,
        val active: Boolean,
        val badgeCount: Int = 0,
        val onClick: () -> Unit
    )

    private fun togglePanel(target: Panel) {
        if (::keyboardView.isInitialized) keyboardView.dismissPopups()
        activePanel = if (activePanel == target) Panel.KEYS else target
        clearDrawer()
        when (activePanel) {
            Panel.KEYS -> {
                keyboardView.visibility = View.VISIBLE
                suggestionStrip.visibility = View.VISIBLE
                refreshKeyboard()
                refreshSuggestions()
            }
            Panel.CLIPBOARD -> showClipboardDrawer()
            Panel.CALCULATOR -> showCalculatorDrawer()
            Panel.EMOJI -> showEmojiDrawer()
            Panel.EDIT_PAD -> showEditPadDrawer()
            Panel.SNIPPETS -> showSnippetsDrawer()
            Panel.OVERFLOW -> showOverflowDrawer()
            Panel.ONLINE_INFO -> showOnlineInfoDrawer()
        }
        rebuildToolbar()
    }

    private fun clearDrawer() {
        drawerView?.let { panelContainer.removeView(it) }
        drawerView = null
    }

    private fun mountDrawer(view: View) {
        clearDrawer()
        keyboardView.visibility = View.GONE
        suggestionStrip.visibility = View.GONE
        val targetH = keyboardView.measuredHeight.coerceAtLeast(dp(248)) + dp(34)
        drawerView = view
        panelContainer.addView(
            view,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, targetH)
        )
    }

    private fun refreshKeyboard() {
        if (!::keyboardView.isInitialized) return
        val langs = prefs.enabledLanguages
        val spaceLabel = when (prefs.layoutType) {
            "azerty" -> "Français · AZERTY"
            "qwertz" -> "Deutsch · QWERTZ"
            else -> if (langs.contains("en_IN") && !langs.contains("en_GB")) "English · CBoard" else "CBoard"
        }
        val rows = KeyboardLayouts.buildRows(
            mode = mode,
            layoutType = prefs.layoutType,
            showNumberRow = prefs.showNumberRow,
            showGlobeKey = langs.size > 1,
            spaceLabel = spaceLabel,
            enterAction = currentEnterAction
        )
        keyboardView.applyConfig(
            theme = theme,
            rows = rows,
            shiftState = shiftState,
            showBorders = prefs.showKeyBorders,
            showPopups = prefs.showKeyPopups,
            animationsEnabled = prefs.animationsEnabled,
            heightScalePercent = prefs.keyboardHeightPercent,
            textScalePercent = prefs.keyTextScalePercent,
            longPressDelayMs = prefs.longPressDelayMs.toLong(),
            oneHandedMode = prefs.oneHandedMode,
            spaceCursorEnabled = prefs.spacebarCursorEnabled,
            glideEnabled = prefs.glideTypingEnabled
        )
    }

    private fun refreshSuggestions() {
        if (!::suggestionStrip.isInitialized) return
        suggestionStrip.removeAllViews()
        suggestionStrip.setBackgroundColor(surface(theme.bgTop))

        if (isPasswordField || !prefs.showSuggestions) {
            suggestionStrip.addView(TextView(this).apply {
                text = when {
                    isPasswordField -> "Protected field · Clipboard & learning paused"
                    prefs.incognitoMode -> "Incognito active · Private typing"
                    else -> "CBoard · Offline"
                }
                textSize = 11.5f
                setTextColor(theme.textSecondary)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.MATCH_PARENT
                )
            })
            return
        }

        val before = safeTextBefore(64)

        if (prefs.inlineCalcChip) {
            val math = CalculatorEngine.detectInlineExpression(before)
            if (math != null) {
                val (expr, formatted) = math
                suggestionStrip.addView(makeChip("= $formatted", highlight = true, iconRes = R.drawable.ic_calculator) {
                    val ic = currentInputConnection ?: return@makeChip
                    ic.beginBatchEdit()
                    ic.deleteSurroundingText(expr.length, 0)
                    ic.commitText(formatted, 1)
                    ic.endBatchEdit()
                    onHapticTick(true)
                    refreshSuggestions()
                })
                return
            }
        }

        val clipChip = lastCopiedChipText
        if (!clipChip.isNullOrBlank()) {
            val preview = clipChip.replace('\n', ' ').let { if (it.length > 26) it.take(26) + "…" else it }
            suggestionStrip.addView(makeChip(preview, highlight = true, iconRes = R.drawable.ic_clipboard) {
                currentInputConnection?.commitText(clipChip, 1)
                lastCopiedChipText = null
                onHapticTick(false)
                refreshSuggestions()
            })
            return
        }

        val (prefix, prevWord) = extractTypingContext(before)

        if (prefix.length >= 2) {
            val expansion = db.findSnippetByShortcut(prefix)
            if (expansion != null) {
                val shortLabel = expansion.replace('\n', ' ').let { if (it.length > 22) it.take(22) + "…" else it }
                suggestionStrip.addView(makeChip(shortLabel, highlight = true, iconRes = R.drawable.ic_snippet) {
                    applySuggestion(expansion, prefix.length, trailingSpace = false)
                })
            }
        }

        val emojiHits = if (prefs.emojiSuggestionsEnabled && prefix.length >= 2) {
            EmojiCatalog.suggestForWord(prefix)
        } else emptyList()

        val suggestions = wordEngine.suggest(prefix, prevWord, limit = if (emojiHits.isNotEmpty()) 2 else 3)
        suggestions.forEach { word ->
            suggestionStrip.addView(TextView(this).apply {
                text = word
                textSize = 13f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(theme.textPrimary)
                gravity = Gravity.CENTER
                maxLines = 1
                background = roundedBg(theme.chipBg, theme.chipBorder, 10f)
                layoutParams = LinearLayout.LayoutParams(0, dp(27), 1f).apply { marginEnd = dp(4) }
                setOnClickListener { applySuggestion(word, prefix.length, trailingSpace = true) }
            })
        }

        if (emojiHits.isNotEmpty()) {
            val firstEmoji = emojiHits.first()
            suggestionStrip.addView(TextView(this).apply {
                text = firstEmoji
                textSize = 16f
                gravity = Gravity.CENTER
                background = roundedBg(theme.chipBg, theme.accent, 10f)
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(27))
                setOnClickListener {
                    currentInputConnection?.commitText("$firstEmoji ", 1)
                    prefs.recordRecentEmoji(firstEmoji)
                    onHapticTick(false)
                    refreshSuggestions()
                }
            })
        }
    }

    private fun makeChip(text: String, highlight: Boolean, iconRes: Int, onClick: () -> Unit): View {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(2), dp(12), dp(2))
            background = roundedBg(
                fill = if (highlight) theme.accent else theme.chipBg,
                stroke = if (highlight) theme.accent else theme.chipBorder,
                radiusDp = 13f
            )
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(27)).apply {
                marginEnd = dp(6)
            }
            addView(makeIconView(iconRes, if (highlight) theme.enterText else theme.textPrimary, 14).apply {
                layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { marginEnd = dp(5) }
            })
            addView(TextView(context).apply {
                this.text = text
                textSize = 12f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(if (highlight) theme.enterText else theme.textPrimary)
                maxLines = 1
            })
            setOnClickListener { onClick() }
        }
    }

    private fun applySuggestion(text: String, replaceLen: Int, trailingSpace: Boolean) {
        val ic = currentInputConnection ?: return
        ic.beginBatchEdit()
        if (replaceLen > 0) ic.deleteSurroundingText(replaceLen, 0)
        ic.commitText(if (trailingSpace) "$text " else text, 1)
        ic.endBatchEdit()
        if (trailingSpace) {
            wordEngine.learnWord(text, prefs.incognitoMode || isPasswordField)
            if (!prefs.incognitoMode && !isPasswordField) db.upsertDictionaryWord(text)
        }
        onHapticTick(false)
        updateAutoCapShift()
        refreshSuggestions()
    }

    override fun onKeyPress(key: KeyboardLayouts.KeyDef) {
        val ic = currentInputConnection ?: return
        playClickSound(key.code)

        when (key.code) {
            KeyboardLayouts.CODE_SHIFT -> {
                val now = System.currentTimeMillis()
                shiftState = if (now - lastShiftTapMs < 360L && shiftState == 1) 2
                else if (shiftState > 0) 0 else 1
                lastShiftTapMs = now
                keyboardView.updateShiftState(shiftState)
            }

            KeyboardLayouts.CODE_BACKSPACE -> {
                ic.beginBatchEdit()
                val sel = try { ic.getSelectedText(0) } catch (_: Throwable) { null }
                if (!sel.isNullOrEmpty()) ic.commitText("", 1)
                else ic.deleteSurroundingText(1, 0)
                ic.endBatchEdit()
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
            KeyboardLayouts.CODE_GLOBE -> cycleLanguage()

            KeyboardLayouts.CODE_SPACE -> {
                val now = System.currentTimeMillis()
                val before = safeTextBefore(40)
                val (typedWord, _) = extractTypingContext(before)

                ic.beginBatchEdit()
                if (prefs.doubleSpacePeriod && now - lastSpaceTapMs < 320L &&
                    before.endsWith(" ") && before.length >= 2 && before[before.length - 2].isLetterOrDigit()
                ) {
                    ic.deleteSurroundingText(1, 0)
                    ic.commitText(". ", 1)
                } else {
                    if (typedWord.isNotEmpty() && !isPasswordField) {
                        val correction = if (prefs.autoCorrectEnabled) wordEngine.autoCorrectCandidate(typedWord) else null
                        if (correction != null) {
                            ic.deleteSurroundingText(typedWord.length, 0)
                            ic.commitText("$correction ", 1)
                        } else {
                            wordEngine.learnWord(typedWord, prefs.incognitoMode)
                            if (!prefs.incognitoMode) db.upsertDictionaryWord(typedWord)
                            ic.commitText(" ", 1)
                        }
                    } else {
                        ic.commitText(" ", 1)
                    }
                }
                ic.endBatchEdit()
                lastSpaceTapMs = now
                updateAutoCapShift()
                refreshSuggestions()
            }

            KeyboardLayouts.CODE_ENTER -> {
                when (currentEnterAction) {
                    EditorInfo.IME_ACTION_SEARCH,
                    EditorInfo.IME_ACTION_SEND,
                    EditorInfo.IME_ACTION_GO,
                    EditorInfo.IME_ACTION_NEXT,
                    EditorInfo.IME_ACTION_DONE -> try {
                        ic.performEditorAction(currentEnterAction)
                    } catch (_: Throwable) {
                        ic.commitText("\n", 1)
                    }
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
        repeat(kotlin.math.abs(delta).coerceAtMost(8)) { sendKey(ic, keyCode) }
        refreshSuggestions()
    }

    override fun onDeleteWord() {
        val ic = currentInputConnection ?: return
        val before = safeTextBefore(64)
        if (before.isEmpty()) return
        var i = before.length
        while (i > 0 && before[i - 1].isWhitespace()) i--
        while (i > 0 && !before[i - 1].isWhitespace()) i--
        ic.deleteSurroundingText((before.length - i).coerceAtLeast(1), 0)
        updateAutoCapShift()
        refreshSuggestions()
    }

    override fun onGlideWord(visitedLetters: String) {
        val word = wordEngine.decodeGlide(visitedLetters) ?: return
        val formatted = if (shiftState > 0) word.replaceFirstChar { it.uppercaseChar() } else word
        val ic = currentInputConnection ?: return
        val before = safeTextBefore(2)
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
            val ms = (if (strong) prefs.hapticStrengthMs + 8 else prefs.hapticStrengthMs).toLong()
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

    private fun showClipboardDrawer() {
        val root = drawerRoot()
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(6))
        }
        header.addView(TextView(this).apply {
            text = "Clipboard (${db.totalCount()})"
            textSize = 13.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(theme.textPrimary)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(smallPill(if (clipSortFrequent) "Frequent" else "Recent") {
            clipSortFrequent = !clipSortFrequent
            showClipboardDrawer()
        })
        header.addView(smallPill("Manage", highlight = true) { openActivity(ClipboardActivity::class.java) })
        header.addView(smallIconBtn(R.drawable.ic_keyboard) { togglePanel(Panel.KEYS) })
        root.addView(header)

        val clearScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setPadding(0, 0, 0, dp(6))
        }
        val clearRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        for (d in 1..7) {
            val active = selectedClearDays == d
            clearRow.addView(TextView(this).apply {
                text = "${d}d"
                textSize = 11f
                setTextColor(if (active) theme.enterText else theme.textSecondary)
                setPadding(dp(9), dp(4), dp(9), dp(4))
                background = roundedBg(if (active) theme.accent else theme.chipBg, if (active) theme.accent else theme.chipBorder, 10f)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(4) }
                setOnClickListener {
                    selectedClearDays = d
                    showClipboardDrawer()
                }
            })
        }
        val eligible = db.countOlderThanDays(selectedClearDays, prefs.protectPinnedOnClear)
        clearRow.addView(TextView(this).apply {
            text = "Clear >${selectedClearDays}d ($eligible)"
            textSize = 11f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(Color.WHITE)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            background = roundedBg(Color.parseColor("#DC2626"), Color.parseColor("#EF4444"), 10f)
            setOnClickListener {
                val removed = db.deleteOlderThanDays(selectedClearDays, prefs.protectPinnedOnClear)
                toast("Cleared $removed clip(s) older than ${selectedClearDays}d")
                rebuildToolbar()
                showClipboardDrawer()
            }
        })
        clearScroll.addView(clearRow)
        root.addView(clearScroll)

        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val clips = db.getAll(frequentFirst = clipSortFrequent)
        if (clips.isEmpty()) {
            col.addView(TextView(this).apply {
                text = "No saved clips yet.\nCopy text in any app to store it securely offline."
                textSize = 12.5f
                setTextColor(theme.textSecondary)
                gravity = Gravity.CENTER
                setPadding(dp(16), dp(28), dp(16), dp(28))
            })
        } else {
            clips.forEach { item -> col.addView(buildClipRow(item)) }
        }
        scroll.addView(col)
        root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        mountDrawer(root)
    }

    private fun buildClipRow(item: ClipboardItem): View {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(7))
            background = roundedBg(theme.keyTop, if (item.pinned) theme.accent else theme.keyBorder, 10f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(5) }
            setOnClickListener {
                currentInputConnection?.commitText(item.content, 1)
                db.recordClipUse(item.id)
                onHapticTick(false)
            }
            addView(TextView(context).apply {
                text = item.content
                textSize = 13f
                setTextColor(theme.textPrimary)
                maxLines = 2
            })
            val meta = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(4), 0, 0)
            }
            meta.addView(TextView(context).apply {
                val p = if (item.pinned) "Pinned · " else ""
                val e = if (item.encrypted) "AES-256 · " else ""
                text = "$p$e${ClipboardRetentionPolicy.formatRelativeAge(item.createdAt)}"
                textSize = 10.5f
                setTextColor(theme.textSecondary)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            meta.addView(smallIconBtn(R.drawable.ic_pin, active = item.pinned) {
                db.setPinned(item.id, !item.pinned)
                showClipboardDrawer()
            })
            meta.addView(smallIconBtn(R.drawable.ic_edit) {
                val intent = Intent(this@CBoardService, ClipboardActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    putExtra(ClipboardActivity.EXTRA_EDIT_CLIP_ID, item.id)
                }
                startActivity(intent)
            })
            meta.addView(smallIconBtn(R.drawable.ic_delete) {
                db.deleteById(item.id)
                rebuildToolbar()
                showClipboardDrawer()
            })
            addView(meta)
        }
    }

    private fun showCalculatorDrawer() {
        val root = drawerRoot()
        val eval = if (calcExpression.isNotBlank()) CalculatorEngine.evaluate(calcExpression) else null
        val displayResult = when (eval) {
            is CalculatorEngine.CalcResult.Success -> eval.formatted
            is CalculatorEngine.CalcResult.Error -> eval.message
            null -> "0"
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(5))
        }
        header.addView(TextView(this).apply {
            text = "Calculator"
            textSize = 13.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(theme.textPrimary)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(smallIconBtn(R.drawable.ic_history, active = showCalcHistory) {
            showCalcHistory = !showCalcHistory
            showCalculatorDrawer()
        })
        header.addView(smallIconBtn(R.drawable.ic_keyboard) { togglePanel(Panel.KEYS) })
        root.addView(header)

        if (showCalcHistory) {
            val scroll = ScrollView(this)
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val items = db.getCalcHistory(30)
            if (items.isEmpty()) {
                col.addView(TextView(this).apply {
                    text = "No calculation history yet."
                    textSize = 12.5f
                    setTextColor(theme.textSecondary)
                    gravity = Gravity.CENTER
                    setPadding(dp(16), dp(24), dp(16), dp(24))
                })
            } else {
                col.addView(smallPill("Clear History") {
                    db.clearCalcHistory()
                    showCalculatorDrawer()
                })
                items.forEach { h ->
                    col.addView(LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(10), dp(8), dp(10), dp(8))
                        background = roundedBg(theme.keyTop, theme.keyBorder, 10f)
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(5) }
                        setOnClickListener {
                            calcExpression = h.result
                            showCalcHistory = false
                            showCalculatorDrawer()
                        }
                        addView(TextView(context).apply {
                            text = h.expression
                            textSize = 12.5f
                            setTextColor(theme.textSecondary)
                            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        })
                        addView(TextView(context).apply {
                            text = "= ${h.result}"
                            textSize = 14f
                            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                            setTextColor(theme.accent)
                        })
                    })
                }
            }
            scroll.addView(col)
            root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
            mountDrawer(root)
            return
        }

        val disp = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg(theme.stripBg, theme.stripBorder, 12f)
            setPadding(dp(10), dp(6), dp(10), dp(6))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
        }
        disp.addView(TextView(this).apply {
            text = if (calcExpression.isBlank()) "Enter expression" else calcExpression
            textSize = 12.5f
            setTextColor(theme.textSecondary)
            gravity = Gravity.END
            maxLines = 1
        })
        disp.addView(TextView(this).apply {
            text = "= $displayResult"
            textSize = 20f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(theme.accent)
            gravity = Gravity.END
            maxLines = 1
        })
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, dp(4), 0, 0)
        }
        actions.addView(smallPill("Copy") {
            if (eval is CalculatorEngine.CalcResult.Success) {
                clipboardManager.setPrimaryClip(ClipData.newPlainText("CBoard Calc", eval.formatted))
                toast("Copied ${eval.formatted}")
            }
        })
        actions.addView(smallPill("Insert Expr") {
            if (eval is CalculatorEngine.CalcResult.Success) {
                if (prefs.calcSaveHistory) db.addCalcHistory(calcExpression, eval.formatted)
                currentInputConnection?.commitText("$calcExpression = ${eval.formatted}", 1)
                togglePanel(Panel.KEYS)
            }
        })
        actions.addView(smallPill("Insert Result", highlight = true) {
            if (eval is CalculatorEngine.CalcResult.Success) {
                if (prefs.calcSaveHistory) db.addCalcHistory(calcExpression, eval.formatted)
                currentInputConnection?.commitText(eval.formatted, 1)
                togglePanel(Panel.KEYS)
            }
        })
        disp.addView(actions)
        root.addView(disp)

        val grid = listOf(
            listOf("C", "⌫", "(", ")", "÷"),
            listOf("MC", "7", "8", "9", "×"),
            listOf("MR", "4", "5", "6", "-"),
            listOf("M+", "1", "2", "3", "+"),
            listOf("√(", "0", ".", "%", "=")
        )
        grid.forEach { r ->
            val rv = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
                ).apply { bottomMargin = dp(4) }
            }
            r.forEach { tok ->
                val isOp = tok in listOf("÷", "×", "-", "+", "%", "√(")
                rv.addView(TextView(this).apply {
                    text = tok
                    textSize = 15f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    gravity = Gravity.CENTER
                    setTextColor(if (tok == "=") theme.enterText else if (isOp) theme.accent else theme.textPrimary)
                    background = roundedBg(
                        if (tok == "=") theme.accent else if (isOp) theme.fnKeyTop else theme.keyTop,
                        theme.keyBorder,
                        8f
                    )
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                        marginEnd = dp(4)
                    }
                    setOnClickListener {
                        onHapticTick(false)
                        handleCalcToken(tok)
                    }
                })
            }
            root.addView(rv)
        }
        mountDrawer(root)
    }

    private fun handleCalcToken(tok: String) {
        when (tok) {
            "C" -> calcExpression = ""
            "⌫" -> if (calcExpression.isNotEmpty()) calcExpression = calcExpression.dropLast(1)
            "MC" -> {
                calcMemory = 0.0
                toast("Memory cleared")
            }
            "MR" -> calcExpression += CalculatorEngine.formatNumber(calcMemory)
            "M+" -> {
                val res = CalculatorEngine.evaluate(calcExpression)
                if (res is CalculatorEngine.CalcResult.Success) {
                    calcMemory += res.value
                    toast("M = ${CalculatorEngine.formatNumber(calcMemory)}")
                }
            }
            "=" -> {
                val res = CalculatorEngine.evaluate(calcExpression)
                if (res is CalculatorEngine.CalcResult.Success) {
                    if (prefs.calcSaveHistory && calcExpression != res.formatted) {
                        db.addCalcHistory(calcExpression, res.formatted)
                    }
                    calcExpression = res.formatted
                }
            }
            else -> calcExpression += tok
        }
        showCalculatorDrawer()
    }

    private fun showEmojiDrawer() {
        val root = drawerRoot()
        val tabsScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val allCats = buildList {
            if (prefs.recentEmojis.isNotEmpty()) add(EmojiCatalog.Category("recent", "Recent", prefs.recentEmojis))
            if (prefs.favoriteEmojis.isNotEmpty()) add(EmojiCatalog.Category("fav", "Favorites", prefs.favoriteEmojis))
            addAll(EmojiCatalog.categories)
        }
        val active = allCats.firstOrNull { it.id == activeEmojiCat } ?: allCats.first()

        allCats.forEach { cat ->
            val sel = cat.id == active.id
            tabs.addView(TextView(this).apply {
                text = cat.label
                textSize = 11.5f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(if (sel) theme.enterText else theme.textPrimary)
                setPadding(dp(10), dp(4), dp(10), dp(4))
                background = roundedBg(if (sel) theme.accent else theme.chipBg, theme.chipBorder, 10f)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(4) }
                setOnClickListener {
                    activeEmojiCat = cat.id
                    showEmojiDrawer()
                }
            })
        }
        tabs.addView(smallIconBtn(R.drawable.ic_backspace) {
            currentInputConnection?.deleteSurroundingText(1, 0)
            onHapticTick(false)
        })
        tabs.addView(smallPill("ABC", highlight = true) { togglePanel(Panel.KEYS) })
        tabsScroll.addView(tabs)
        root.addView(tabsScroll)

        val isKao = active.id == "kaomoji"
        val cols = if (isKao) 2 else 7
        val scroll = ScrollView(this)
        val grid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(6), 0, 0)
        }
        active.items.chunked(cols).forEach { chunk ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            chunk.forEach { emoji ->
                row.addView(TextView(this).apply {
                    text = emoji
                    textSize = if (isKao) 12.5f else 22f
                    setTextColor(theme.textPrimary)
                    gravity = Gravity.CENTER
                    setPadding(dp(4), dp(7), dp(4), dp(7))
                    background = if (isKao) roundedBg(theme.chipBg, theme.chipBorder, 9f) else null
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (isKao) {
                            marginEnd = dp(4)
                            bottomMargin = dp(4)
                        }
                    }
                    setOnClickListener {
                        currentInputConnection?.commitText(emoji, 1)
                        prefs.recordRecentEmoji(emoji)
                        onHapticTick(false)
                    }
                    setOnLongClickListener {
                        val added = prefs.toggleFavoriteEmoji(emoji)
                        toast(if (added) "Added to Favorites" else "Removed from Favorites")
                        true
                    }
                })
            }
            repeat(cols - chunk.size) {
                row.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
            }
            grid.addView(row)
        }
        scroll.addView(grid)
        root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(TextView(this).apply {
            text = "Tip: Long-press any emoji to favorite it"
            textSize = 10f
            setTextColor(theme.textSecondary)
            gravity = Gravity.CENTER
            setPadding(0, dp(2), 0, 0)
        })
        mountDrawer(root)
    }

    private fun showEditPadDrawer() {
        val root = drawerRoot()
        val rows = listOf(
            listOf("Select All" to { currentInputConnection?.performContextMenuAction(android.R.id.selectAll); Unit },
                "Up" to { sendDpad(KeyEvent.KEYCODE_DPAD_UP) },
                "Copy" to { currentInputConnection?.performContextMenuAction(android.R.id.copy); Unit }),
            listOf("Left" to { sendDpad(KeyEvent.KEYCODE_DPAD_LEFT) },
                (if (isSelectingText) "Selecting" else "Select") to {
                    isSelectingText = !isSelectingText
                    showEditPadDrawer()
                },
                "Right" to { sendDpad(KeyEvent.KEYCODE_DPAD_RIGHT) }),
            listOf("Cut" to { currentInputConnection?.performContextMenuAction(android.R.id.cut); Unit },
                "Down" to { sendDpad(KeyEvent.KEYCODE_DPAD_DOWN) },
                "Paste" to { currentInputConnection?.performContextMenuAction(android.R.id.paste); Unit }),
            listOf("Home" to { sendDpad(KeyEvent.KEYCODE_MOVE_HOME) },
                "End" to { sendDpad(KeyEvent.KEYCODE_MOVE_END) },
                "Keyboard" to { togglePanel(Panel.KEYS) })
        )
        rows.forEach { items ->
            val r = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
                ).apply { bottomMargin = dp(5) }
            }
            items.forEach { (label, action) ->
                val active = label == "Selecting"
                r.addView(TextView(this).apply {
                    text = label
                    textSize = 13f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(if (active) theme.enterText else theme.textPrimary)
                    gravity = Gravity.CENTER
                    background = roundedBg(if (active) theme.accent else theme.keyTop, theme.keyBorder, 10f)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                        marginEnd = dp(5)
                    }
                    setOnClickListener {
                        onHapticTick(false)
                        action()
                    }
                })
            }
            root.addView(r)
        }
        mountDrawer(root)
    }

    private fun showSnippetsDrawer() {
        val root = drawerRoot()
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(6))
        }
        header.addView(TextView(this).apply {
            text = "Snippets & Date/Time"
            textSize = 13.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(theme.textPrimary)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(smallPill("Date") {
            currentInputConnection?.commitText(SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date()), 1)
            togglePanel(Panel.KEYS)
        })
        header.addView(smallPill("Time") {
            currentInputConnection?.commitText(SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date()), 1)
            togglePanel(Panel.KEYS)
        })
        header.addView(smallIconBtn(R.drawable.ic_keyboard) { togglePanel(Panel.KEYS) })
        root.addView(header)

        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        db.getSnippets().forEach { s ->
            col.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(10), dp(8), dp(10), dp(8))
                background = roundedBg(theme.keyTop, theme.keyBorder, 10f)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(5) }
                setOnClickListener {
                    currentInputConnection?.commitText(s.expansion, 1)
                    togglePanel(Panel.KEYS)
                }
                addView(TextView(context).apply {
                    text = s.shortcut
                    textSize = 11f
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    setTextColor(theme.accent)
                })
                addView(TextView(context).apply {
                    text = s.expansion
                    textSize = 12.5f
                    setTextColor(theme.textPrimary)
                    maxLines = 2
                })
            })
        }
        scroll.addView(col)
        root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        mountDrawer(root)
    }

    private fun showOverflowDrawer() {
        val root = drawerRoot()
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(8))
        }
        header.addView(TextView(this).apply {
            text = "Tools"
            textSize = 13.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(theme.textPrimary)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(smallIconBtn(R.drawable.ic_keyboard) { togglePanel(Panel.KEYS) })
        root.addView(header)

        val tiles = listOf(
            Triple(R.drawable.ic_onehand, if (prefs.oneHandedMode == "off") "One-Handed" else "One-Hand: ${prefs.oneHandedMode}") {
                prefs.oneHandedMode = when (prefs.oneHandedMode) {
                    "off" -> "right"
                    "right" -> "left"
                    else -> "off"
                }
                togglePanel(Panel.KEYS)
            },
            Triple(R.drawable.ic_editpad, "Text Edit") { togglePanel(Panel.EDIT_PAD) },
            Triple(R.drawable.ic_snippet, "Snippets") { togglePanel(Panel.SNIPPETS) },
            Triple(R.drawable.ic_incognito, if (prefs.incognitoMode) "Incognito ON" else "Incognito") {
                prefs.incognitoMode = !prefs.incognitoMode
                toast(if (prefs.incognitoMode) "Incognito enabled" else "Incognito disabled")
                rebuildToolbar()
                togglePanel(Panel.KEYS)
            },
            Triple(R.drawable.ic_globe, "Language") { cycleLanguage(); togglePanel(Panel.KEYS) },
            Triple(R.drawable.ic_clock, "Date & Time") {
                currentInputConnection?.commitText(
                    SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date()), 1
                )
                togglePanel(Panel.KEYS)
            }
        )

        tiles.chunked(3).forEach { chunk ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
                ).apply { bottomMargin = dp(8) }
            }
            chunk.forEach { (icon, label, action) ->
                row.addView(LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    background = roundedBg(theme.keyTop, theme.keyBorder, 12f)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                        marginEnd = dp(6)
                    }
                    setOnClickListener {
                        onHapticTick(false)
                        action()
                    }
                    addView(makeIconView(icon, theme.accent, 22))
                    addView(TextView(context).apply {
                        text = label
                        textSize = 11.5f
                        setTextColor(theme.textPrimary)
                        setPadding(0, dp(6), 0, 0)
                    })
                })
            }
            root.addView(row)
        }
        mountDrawer(root)
    }

    private fun showOnlineInfoDrawer() {
        val root = drawerRoot()
        val isGif = onlineInfoMode == "gif"
        val title = if (isGif) "GIF Search (Offline Core)" else "Translation (Offline Core)"
        val body = if (isGif) {
            "CBoard requests NO INTERNET permission so keystrokes and clipboard data never leave your device.\n\nOpen GIF search in your browser, or use Emoji & Kaomoji offline."
        } else {
            "CBoard stays completely offline for maximum privacy.\n\nYou can launch external translation in your browser for your latest clip without granting the keyboard network access."
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(16), dp(18), dp(16))
            background = roundedBg(theme.stripBg, theme.stripBorder, 14f)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            addView(makeIconView(if (isGif) R.drawable.ic_gif else R.drawable.ic_translate, theme.accent, 28))
            addView(TextView(context).apply {
                text = title
                textSize = 15f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(theme.textPrimary)
                setPadding(0, dp(8), 0, dp(6))
            })
            addView(TextView(context).apply {
                text = body
                textSize = 12f
                setTextColor(theme.textSecondary)
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, dp(12))
            })
            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(smallPill(if (isGif) "Open Tenor Web" else "Open Translate Web", highlight = true) {
                val url = if (isGif) "https://tenor.com" else {
                    val clip = db.getRecent(1).firstOrNull()?.content ?: ""
                    "https://translate.google.com/?sl=auto&tl=en&text=${Uri.encode(clip.take(200))}"
                }
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    })
                } catch (_: Throwable) {
                    toast("No browser app found")
                }
            })
            row.addView(smallPill("Back to Keys") { togglePanel(Panel.KEYS) })
            addView(row)
        }
        root.addView(card)
        mountDrawer(root)
    }

    private fun cycleTheme() {
        val all = CBoardTheme.all(prefs)
        val idx = (all.indexOfFirst { it.id == theme.id } + 1) % all.size
        theme = all[idx]
        prefs.themeId = theme.id
        rootContainer.setBackgroundColor(surface(theme.bgTop))
        rebuildToolbar()
        refreshKeyboard()
        refreshSuggestions()
        if (activePanel != Panel.KEYS) {
            when (activePanel) {
                Panel.CLIPBOARD -> showClipboardDrawer()
                Panel.CALCULATOR -> showCalculatorDrawer()
                Panel.EMOJI -> showEmojiDrawer()
                Panel.EDIT_PAD -> showEditPadDrawer()
                Panel.SNIPPETS -> showSnippetsDrawer()
                Panel.OVERFLOW -> showOverflowDrawer()
                Panel.ONLINE_INFO -> showOnlineInfoDrawer()
                Panel.KEYS -> Unit
            }
        }
        toast(theme.name)
    }

    private fun cycleLanguage() {
        val order = listOf("qwerty", "azerty", "qwertz")
        val next = order[(order.indexOf(prefs.layoutType) + 1) % order.size]
        prefs.layoutType = next
        toast("Layout: ${next.uppercase()}")
        refreshKeyboard()
    }

    private fun triggerVoiceSwitch() {
        try {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            val switched = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) switchToNextInputMethod(true) else false
            if (!switched) imm.showInputMethodPicker()
        } catch (_: Throwable) {
            toast("Voice input service unavailable")
        }
    }

    private fun openActivity(cls: Class<*>) {
        try {
            startActivity(Intent(this, cls).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
        } catch (_: Throwable) {
        }
    }

    private fun updateAutoCapShift() {
        if (!prefs.autoCapsEnabled || mode != KeyboardLayouts.Mode.ALPHA || shiftState == 2) return
        val before = safeTextBefore(12)
        val trimmed = before.trimEnd()
        shiftState = if (before.isEmpty() || before.endsWith("\n") ||
            trimmed.endsWith(".") || trimmed.endsWith("!") || trimmed.endsWith("?")
        ) 1 else 0
        if (::keyboardView.isInitialized) keyboardView.updateShiftState(shiftState)
    }

    private fun safeTextBefore(n: Int): String = try {
        currentInputConnection?.getTextBeforeCursor(n, 0)?.toString() ?: ""
    } catch (_: Throwable) {
        ""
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

    private fun sendDpad(keyCode: Int) {
        currentInputConnection?.let { sendKey(it, keyCode) }
    }

    private fun sendKey(ic: android.view.inputmethod.InputConnection, keyCode: Int) {
        if (isSelectingText) ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_SHIFT_LEFT))
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        if (isSelectingText) ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_SHIFT_LEFT))
    }

    private fun playClickSound(code: Int) {
        if (!prefs.soundEnabled) return
        try {
            val fx = when (code) {
                KeyboardLayouts.CODE_BACKSPACE -> AudioManager.FX_KEYPRESS_DELETE
                KeyboardLayouts.CODE_SPACE -> AudioManager.FX_KEYPRESS_SPACEBAR
                KeyboardLayouts.CODE_ENTER -> AudioManager.FX_KEYPRESS_RETURN
                else -> AudioManager.FX_KEYPRESS_STANDARD
            }
            audioManager.playSoundEffect(fx, 0.4f)
        } catch (_: Throwable) {
        }
    }

    private fun drawerRoot(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(surface(theme.bgBottom))
        setPadding(dp(8), dp(6), dp(8), dp(6))
    }

    private fun makeIconView(resId: Int, tint: Int, sizeDp: Int): ImageView = ImageView(this).apply {
        setImageDrawable(ContextCompat.getDrawable(this@CBoardService, resId))
        setColorFilter(tint)
        layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
    }

    private fun smallIconBtn(resId: Int, active: Boolean = false, onClick: () -> Unit): ImageView =
        ImageView(this).apply {
            setImageResource(resId)
            setColorFilter(if (active) theme.enterText else theme.textPrimary)
            setPadding(dp(6), dp(5), dp(6), dp(5))
            background = roundedBg(if (active) theme.accent else theme.chipBg, theme.chipBorder, 9f)
            layoutParams = LinearLayout.LayoutParams(dp(30), dp(28)).apply { marginStart = dp(4) }
            setOnClickListener {
                onHapticTick(false)
                onClick()
            }
        }

    private fun smallPill(label: String, highlight: Boolean = false, onClick: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            textSize = 11.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(if (highlight) theme.enterText else theme.textPrimary)
            setPadding(dp(10), dp(5), dp(10), dp(5))
            background = roundedBg(
                if (highlight) theme.accent else theme.chipBg,
                if (highlight) theme.accent else theme.chipBorder,
                10f
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(5) }
            setOnClickListener {
                onHapticTick(false)
                onClick()
            }
        }

    private fun roundedBg(fill: Int, stroke: Int, radiusDp: Float): GradientDrawable =
        GradientDrawable().apply {
            setColor(fill)
            cornerRadius = radiusDp * density
            if (Color.alpha(stroke) > 0) setStroke((0.8f * density).toInt().coerceAtLeast(1), stroke)
        }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private fun dp(v: Int): Int = (v * density).toInt()
}
