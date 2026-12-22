package com.sajidalam.cboard.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.sajidalam.cboard.BuildConfig
import com.sajidalam.cboard.CBoardApp
import com.sajidalam.cboard.R
import com.sajidalam.cboard.data.ClipboardDatabase
import com.sajidalam.cboard.data.ClipboardRetentionPolicy
import com.sajidalam.cboard.data.CryptoVault
import com.sajidalam.cboard.data.PrefsManager
import com.sajidalam.cboard.theme.CBoardTheme

/**
 * Dedicated native settings sub-pages for CBoard:
 * Appearance, Typing, Clipboard, Languages, Calculator, Snippets, Dictionary, Privacy & Security, About.
 */
class SubSettingsActivity : AppCompatActivity() {

    private lateinit var prefs: PrefsManager
    private lateinit var db: ClipboardDatabase
    private lateinit var scroll: ScrollView
    private lateinit var content: LinearLayout
    private lateinit var screen: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as CBoardApp
        prefs = app.prefs
        db = app.clipboardDb
        screen = intent.getStringExtra(EXTRA_SCREEN) ?: SCREEN_ABOUT

        scroll = ScrollView(this)
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val p = UiComponents.dp(context, 16)
            setPadding(p, p, p, UiComponents.dp(context, 32))
        }
        scroll.addView(content)
        setContentView(scroll)
        render()
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        val theme = CBoardTheme.active(prefs)
        UiComponents.applySystemBars(this, theme)
        scroll.setBackgroundColor(theme.appSurface)
        content.removeAllViews()

        when (screen) {
            SCREEN_APPEARANCE -> renderAppearance(theme)
            SCREEN_TYPING -> renderTyping(theme)
            SCREEN_CLIPBOARD -> renderClipboardSettings(theme)
            SCREEN_LANGUAGES -> renderLanguages(theme)
            SCREEN_CALCULATOR -> renderCalculatorSettings(theme)
            SCREEN_DICTIONARY -> renderDictionary(theme)
            SCREEN_SNIPPETS -> renderSnippets(theme)
            SCREEN_PRIVACY -> renderPrivacy(theme)
            else -> renderAbout(theme)
        }
    }

    private fun renderAppearance(theme: CBoardTheme) {
        content.addView(UiComponents.subPageHeader(this, theme, "Appearance"))
        val card = UiComponents.glassCard(this, theme)
        card.addView(UiComponents.navRow(this, theme, R.drawable.ic_palette, "Customize Theme", "Colors, transparency, radius & light") {
            startActivity(Intent(this, ThemeEditorActivity::class.java))
        })
        card.addView(UiComponents.divider(this, theme))
        card.addView(UiComponents.switchRow(this, theme, "Dedicated Number Row", "Show digits 1–0 above letters", prefs.showNumberRow) {
            prefs.showNumberRow = it
        })
        card.addView(UiComponents.switchRow(this, theme, "Key Borders", "Subtle glass edges around keys", prefs.showKeyBorders) {
            prefs.showKeyBorders = it
        })
        card.addView(UiComponents.switchRow(this, theme, "Animations", "Smooth press scale & release fade", prefs.animationsEnabled) {
            prefs.animationsEnabled = it
        })
        card.addView(UiComponents.switchRow(this, theme, "Key Popups", "Floating letter preview while typing", prefs.showKeyPopups) {
            prefs.showKeyPopups = it
        })
        card.addView(sliderBlock(theme, "Keyboard Height", 80, 130, prefs.keyboardHeightPercent, "%") { prefs.keyboardHeightPercent = it })
        card.addView(sliderBlock(theme, "Key Label Size", 85, 125, prefs.keyTextScalePercent, "%") { prefs.keyTextScalePercent = it })
        content.addView(card)
    }

    private fun renderTyping(theme: CBoardTheme) {
        content.addView(UiComponents.subPageHeader(this, theme, "Typing & Feedback"))
        val card = UiComponents.glassCard(this, theme)
        card.addView(UiComponents.switchRow(this, theme, "Auto-Correction", "Fix common typos automatically on space", prefs.autoCorrectEnabled) {
            prefs.autoCorrectEnabled = it
        })
        card.addView(UiComponents.switchRow(this, theme, "Word Suggestions", "Predict next words and completions", prefs.showSuggestions) {
            prefs.showSuggestions = it
        })
        card.addView(UiComponents.switchRow(this, theme, "Emoji Suggestions", "Suggest matching emojis while typing", prefs.emojiSuggestionsEnabled) {
            prefs.emojiSuggestionsEnabled = it
        })
        card.addView(UiComponents.switchRow(this, theme, "Auto-Capitalization", "Capitalize first letter of sentences", prefs.autoCapsEnabled) {
            prefs.autoCapsEnabled = it
        })
        card.addView(UiComponents.switchRow(this, theme, "Double-Space Period", "Insert full stop on double space tap", prefs.doubleSpacePeriod) {
            prefs.doubleSpacePeriod = it
        })
        card.addView(UiComponents.switchRow(this, theme, "Swipe / Glide Typing", "Slide across keys with aqua ribbon trail", prefs.glideTypingEnabled) {
            prefs.glideTypingEnabled = it
        })
        card.addView(UiComponents.switchRow(this, theme, "Spacebar Cursor Control", "Drag across spacebar to move cursor", prefs.spacebarCursorEnabled) {
            prefs.spacebarCursorEnabled = it
        })
        card.addView(UiComponents.switchRow(this, theme, "Haptic Feedback", "Tactile vibration on keypress", prefs.hapticsEnabled) {
            prefs.hapticsEnabled = it
        })
        card.addView(UiComponents.switchRow(this, theme, "Sound Feedback", "Subtle click audio per tap", prefs.soundEnabled) {
            prefs.soundEnabled = it
        })
        card.addView(sliderBlock(theme, "Vibration Duration", 5, 45, prefs.hapticStrengthMs, "ms") { prefs.hapticStrengthMs = it })
        card.addView(sliderBlock(theme, "Long-Press Delay", 220, 520, prefs.longPressDelayMs, "ms") { prefs.longPressDelayMs = it })
        content.addView(card)

        content.addView(UiComponents.space(this, 14))
        val dictCard = UiComponents.glassCard(this, theme)
        dictCard.addView(UiComponents.navRow(this, theme, R.drawable.ic_edit, "Personal Dictionary", "${db.getUserDictionaryMap().size} learned / custom words") {
            open(this, SCREEN_DICTIONARY)
        })
        dictCard.addView(UiComponents.divider(this, theme))
        dictCard.addView(UiComponents.navRow(this, theme, R.drawable.ic_snippet, "Quick Snippets & Shortcuts", "${db.getSnippets().size} saved shortcuts") {
            open(this, SCREEN_SNIPPETS)
        })
        content.addView(dictCard)
    }

    private fun renderClipboardSettings(theme: CBoardTheme) {
        content.addView(UiComponents.subPageHeader(this, theme, "Clipboard & Retention"))
        val card = UiComponents.glassCard(this, theme)
        val kb = db.approxStorageBytes() / 1024.0
        card.addView(TextView(this).apply {
            text = "${db.totalCount()} clips · ${db.pinnedCount()} pinned · ${String.format("%.1f", kb)} KB local"
            textSize = 13f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(theme.accent)
            setPadding(0, 0, 0, UiComponents.dp(context, 10))
        })
        card.addView(UiComponents.primaryButton(this, theme, "Open Clipboard Studio") {
            startActivity(Intent(this, ClipboardActivity::class.java))
        })
        card.addView(UiComponents.space(this, 10))
        card.addView(UiComponents.switchRow(this, theme, "Save Clipboard History", "Automatically paused in passwords & Incognito", prefs.clipboardCaptureEnabled) {
            prefs.clipboardCaptureEnabled = it
        })
        card.addView(UiComponents.switchRow(this, theme, "Encrypt Clips at Rest", "Android Keystore AES-256-GCM encryption", prefs.encryptClipboard) {
            prefs.encryptClipboard = it
        })
        card.addView(UiComponents.switchRow(this, theme, "Protect Pinned Items", "Pinned entries survive cleanup & Clear All", prefs.protectPinnedOnClear) {
            prefs.protectPinnedOnClear = it
        })

        card.addView(UiComponents.space(this, 8))
        card.addView(TextView(this).apply {
            text = "Automatic Retention: ${ClipboardRetentionPolicy.labelForRetention(prefs.retentionDays)}"
            textSize = 13.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(theme.textPrimary)
            setPadding(0, 0, 0, UiComponents.dp(context, 8))
        })
        val options = listOf(0 to "Never", 1 to "1d", 2 to "2d", 3 to "3d", 4 to "4d", 5 to "5d", 6 to "6d", 7 to "7d")
        options.chunked(4).forEach { rowItems ->
            val r = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = UiComponents.dp(context, 6)
                }
            }
            rowItems.forEach { (days, lbl) ->
                val active = prefs.retentionDays == days
                r.addView(TextView(this).apply {
                    text = lbl
                    textSize = 12f
                    gravity = Gravity.CENTER
                    setTextColor(if (active) theme.enterText else theme.textPrimary)
                    background = UiComponents.roundedBg(context, if (active) theme.accent else theme.appSurface, theme.chipBorder, 10f)
                    setPadding(0, UiComponents.dp(context, 8), 0, UiComponents.dp(context, 8))
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = UiComponents.dp(context, 5)
                    }
                    setOnClickListener {
                        prefs.retentionDays = days
                        render()
                    }
                })
            }
            card.addView(r)
        }
        content.addView(card)
    }

    private fun renderLanguages(theme: CBoardTheme) {
        content.addView(UiComponents.subPageHeader(this, theme, "Languages & Layouts"))
        val card = UiComponents.glassCard(this, theme)
        card.addView(TextView(this).apply {
            text = "Active Layout"
            textSize = 13.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(theme.textPrimary)
            setPadding(0, 0, 0, UiComponents.dp(context, 8))
        })
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("qwerty" to "QWERTY", "azerty" to "AZERTY", "qwertz" to "QWERTZ").forEach { (id, label) ->
            val active = prefs.layoutType == id
            row.addView(TextView(this).apply {
                text = label
                textSize = 12.5f
                gravity = Gravity.CENTER
                setTextColor(if (active) theme.enterText else theme.textPrimary)
                background = UiComponents.roundedBg(context, if (active) theme.accent else theme.appSurface, theme.chipBorder, 11f)
                setPadding(0, UiComponents.dp(context, 9), 0, UiComponents.dp(context, 9))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = UiComponents.dp(context, 6)
                }
                setOnClickListener {
                    prefs.layoutType = id
                    render()
                }
            })
        }
        card.addView(row)
        card.addView(UiComponents.space(this, 12))
        card.addView(TextView(this).apply {
            text = "Enabled Languages (select 2+ to show Globe switcher key)"
            textSize = 12.5f
            setTextColor(theme.textSecondary)
            setPadding(0, 0, 0, UiComponents.dp(context, 6))
        })
        val langs = listOf(
            "en_US" to "English (US)",
            "en_GB" to "English (UK)",
            "en_IN" to "English (India) · Hinglish",
            "fr_FR" to "Français (AZERTY)",
            "de_DE" to "Deutsch (QWERTZ)"
        )
        val current = prefs.enabledLanguages.toMutableSet()
        langs.forEach { (code, name) ->
            card.addView(UiComponents.switchRow(this, theme, name, code, current.contains(code)) { on ->
                if (on) current.add(code) else if (current.size > 1) current.remove(code)
                prefs.enabledLanguages = current
                render()
            })
        }
        content.addView(card)
    }

    private fun renderCalculatorSettings(theme: CBoardTheme) {
        content.addView(UiComponents.subPageHeader(this, theme, "Calculator"))
        val card = UiComponents.glassCard(this, theme)
        card.addView(UiComponents.switchRow(this, theme, "Inline Math Chip", "Show live '= result' pill when typing math", prefs.inlineCalcChip) {
            prefs.inlineCalcChip = it
        })
        card.addView(UiComponents.switchRow(this, theme, "Save Calculation History", "Keep recent expressions locally in SQLite", prefs.calcSaveHistory) {
            prefs.calcSaveHistory = it
        })
        content.addView(card)

        content.addView(UiComponents.space(this, 14))
        content.addView(UiComponents.sectionLabel(this, theme, "History (${db.getCalcHistory(100).size})"))
        val histCard = UiComponents.glassCard(this, theme)
        val history = db.getCalcHistory(40)
        if (history.isEmpty()) {
            histCard.addView(TextView(this).apply {
                text = "No calculations saved yet."
                textSize = 13f
                setTextColor(theme.textSecondary)
            })
        } else {
            histCard.addView(UiComponents.secondaryButton(this, theme, "Clear History") {
                db.clearCalcHistory()
                render()
            })
            histCard.addView(UiComponents.space(this, 8))
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            history.forEach { item ->
                histCard.addView(LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, UiComponents.dp(context, 7), 0, UiComponents.dp(context, 7))
                    setOnClickListener {
                        cm.setPrimaryClip(ClipData.newPlainText("CBoard Calc", item.result))
                        Toast.makeText(context, "Copied ${item.result}", Toast.LENGTH_SHORT).show()
                    }
                    addView(TextView(context).apply {
                        text = item.expression
                        textSize = 13f
                        setTextColor(theme.textSecondary)
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    addView(TextView(context).apply {
                        text = "= ${item.result}"
                        textSize = 14f
                        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                        setTextColor(theme.accent)
                    })
                })
            }
        }
        content.addView(histCard)
    }

    private fun renderDictionary(theme: CBoardTheme) {
        content.addView(UiComponents.subPageHeader(this, theme, "Personal Dictionary"))
        content.addView(UiComponents.primaryButton(this, theme, "+ Add Custom Word") {
            val input = EditText(this).apply { hint = "Enter word…" }
            AlertDialog.Builder(this)
                .setTitle("Add Word")
                .setView(input)
                .setPositiveButton("Save") { _, _ ->
                    val w = input.text.toString().trim()
                    if (w.length >= 2) {
                        db.upsertDictionaryWord(w, increment = false)
                        render()
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
        })
        content.addView(UiComponents.space(this, 12))
        val card = UiComponents.glassCard(this, theme)
        val entries = db.getUserDictionaryMap().entries.sortedByDescending { it.value }
        if (entries.isEmpty()) {
            card.addView(TextView(this).apply {
                text = "No custom or learned words yet. Words learned outside Incognito appear here."
                textSize = 13f
                setTextColor(theme.textSecondary)
            })
        } else {
            entries.forEach { (word, freq) ->
                card.addView(LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, UiComponents.dp(context, 6), 0, UiComponents.dp(context, 6))
                    addView(TextView(context).apply {
                        text = "$word  ($freq)"
                        textSize = 14f
                        setTextColor(theme.textPrimary)
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    addView(UiComponents.icon(context, R.drawable.ic_delete, theme.textSecondary, 18).apply {
                        setOnClickListener {
                            db.deleteDictionaryWord(word)
                            render()
                        }
                    })
                })
            }
        }
        content.addView(card)
    }

    private fun renderSnippets(theme: CBoardTheme) {
        content.addView(UiComponents.subPageHeader(this, theme, "Quick Snippets"))
        content.addView(UiComponents.primaryButton(this, theme, "+ New Shortcut Snippet") {
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                val p = UiComponents.dp(context, 18)
                setPadding(p, UiComponents.dp(context, 10), p, 0)
            }
            val keyEt = EditText(this).apply { hint = "Shortcut (e.g. addr)" }
            val valEt = EditText(this).apply {
                hint = "Full expanded text…"
                minLines = 2
            }
            box.addView(keyEt)
            box.addView(valEt)
            AlertDialog.Builder(this)
                .setTitle("New Snippet")
                .setView(box)
                .setPositiveButton("Save") { _, _ ->
                    if (db.upsertSnippet(keyEt.text.toString(), valEt.text.toString())) render()
                }
                .setNegativeButton("Cancel", null)
                .show()
        })
        content.addView(UiComponents.space(this, 12))
        val card = UiComponents.glassCard(this, theme)
        db.getSnippets().forEach { s ->
            card.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, UiComponents.dp(context, 8), 0, UiComponents.dp(context, 8))
                val col = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    addView(TextView(context).apply {
                        text = s.shortcut
                        textSize = 13f
                        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                        setTextColor(theme.accent)
                    })
                    addView(TextView(context).apply {
                        text = s.expansion
                        textSize = 13f
                        setTextColor(theme.textPrimary)
                    })
                }
                addView(col)
                addView(UiComponents.icon(context, R.drawable.ic_delete, theme.textSecondary, 18).apply {
                    setOnClickListener {
                        db.deleteSnippet(s.id)
                        render()
                    }
                })
            })
        }
        content.addView(card)
    }

    private fun renderPrivacy(theme: CBoardTheme) {
        content.addView(UiComponents.subPageHeader(this, theme, "Privacy & Security"))
        val card = UiComponents.glassCard(this, theme)
        val notes = listOf(
            "Network Permission" to "None. android.permission.INTERNET is NOT declared in AndroidManifest.xml.",
            "Permissions Used" to "Only android.permission.VIBRATE for optional keypress haptics.",
            "Cloud Backups" to "Disabled (allowBackup=false) with explicit exclusions for databases and preferences.",
            "Clipboard Encryption" to if (prefs.encryptClipboard) "Enabled (Android Keystore AES-256-GCM)" else "Disabled",
            "Password & OTP Fields" to "Clipboard recording and dictionary learning pause automatically.",
            "Android 13+ Sensitive Clips" to "Clips flagged EXTRA_IS_SENSITIVE are ignored.",
            "Online Features Note" to "GIF and Translation tools do NOT run inside the offline core. They open your browser only if you tap them."
        )
        notes.forEachIndexed { idx, (k, v) ->
            card.addView(TextView(this).apply {
                text = k
                textSize = 13.5f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(theme.textPrimary)
            })
            card.addView(TextView(this).apply {
                text = v
                textSize = 12.2f
                setTextColor(theme.textSecondary)
                setPadding(0, UiComponents.dp(context, 2), 0, UiComponents.dp(context, if (idx < notes.lastIndex) 10 else 0))
            })
        }
        content.addView(card)

        content.addView(UiComponents.space(this, 16))
        content.addView(TextView(this).apply {
            text = "Clear All Personal Data"
            textSize = 14f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setPadding(0, UiComponents.dp(context, 12), 0, UiComponents.dp(context, 12))
            background = UiComponents.roundedBg(context, Color.parseColor("#DC2626"), Color.parseColor("#EF4444"), 13f)
            setOnClickListener {
                AlertDialog.Builder(this@SubSettingsActivity)
                    .setTitle("Clear Personal Data?")
                    .setMessage("This deletes all clipboard history, calculator history, learned words, and recent/favorite emojis. Snippets remain untouched.")
                    .setPositiveButton("Clear Everything") { _, _ ->
                        db.clearAllPersonalData()
                        prefs.clearPersonalPreferences()
                        Toast.makeText(this@SubSettingsActivity, "Personal data cleared", Toast.LENGTH_SHORT).show()
                        render()
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
        })
    }

    private fun renderAbout(theme: CBoardTheme) {
        content.addView(UiComponents.subPageHeader(this, theme, "About CBoard"))
        val card = UiComponents.glassCard(this, theme)
        card.addView(TextView(this).apply {
            text = "CBoard"
            textSize = 26f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(theme.textPrimary)
        })
        card.addView(TextView(this).apply {
            text = "ColorOS Keyboard · v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})"
            textSize = 13f
            setTextColor(theme.accent)
            setPadding(0, UiComponents.dp(context, 2), 0, UiComponents.dp(context, 12))
        })
        card.addView(TextView(this).apply {
            text = "Designed & Developed by Sajid Alam (@thesajidalam)\n\nOffline-first Android keyboard combining precision typing, ColorOS 17 Luminous Glass themes, a safe built-in calculator, and an unlimited encrypted clipboard."
            textSize = 13f
            setTextColor(theme.textSecondary)
            setLineSpacing(2f * resources.displayMetrics.density, 1f)
            setPadding(0, 0, 0, UiComponents.dp(context, 14))
        })

        val links = listOf(
            "Developer GitHub" to getString(R.string.github_url),
            "Repository" to getString(R.string.repo_url),
            "Latest Release" to getString(R.string.releases_url),
            "Telegram · @thesajidalam" to getString(R.string.telegram_url),
            "Telegram · @coloroslab" to getString(R.string.coloroslab_url),
            "Telegram · @colorossystemupdates" to getString(R.string.colorossystemupdates_url),
            "LinkedIn · Sajid Alam" to getString(R.string.linkedin_url)
        )
        links.forEachIndexed { i, (label, url) ->
            card.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(UiComponents.dp(context, 12), UiComponents.dp(context, 9), UiComponents.dp(context, 12), UiComponents.dp(context, 9))
                background = UiComponents.roundedBg(context, theme.appSurface, if (i == 0) theme.accent else theme.appCardBorder, 12f)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = UiComponents.dp(context, 7) }
                setOnClickListener {
                    try {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    } catch (_: Throwable) {
                        Toast.makeText(context, url, Toast.LENGTH_SHORT).show()
                    }
                }
                addView(TextView(context).apply {
                    text = label
                    textSize = 12f
                    setTextColor(theme.textSecondary)
                })
                addView(TextView(context).apply {
                    text = url
                    textSize = 12.5f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(theme.accent)
                })
            })
        }
        content.addView(card)
    }

    private fun sliderBlock(
        theme: CBoardTheme,
        label: String,
        min: Int,
        max: Int,
        value: Int,
        unit: String,
        onChange: (Int) -> Unit
    ): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(0, UiComponents.dp(context, 8), 0, UiComponents.dp(context, 4))
        val tv = TextView(context).apply {
            text = "$label: $value$unit"
            textSize = 13.5f
            setTextColor(theme.textPrimary)
        }
        val sb = SeekBar(context).apply {
            this.max = max - min
            progress = (value - min).coerceIn(0, max - min)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    val v = min + p
                    tv.text = "$label: $v$unit"
                    onChange(v)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        addView(tv)
        addView(sb)
    }

    companion object {
        const val EXTRA_SCREEN = "screen"
        const val SCREEN_APPEARANCE = "appearance"
        const val SCREEN_TYPING = "typing"
        const val SCREEN_CLIPBOARD = "clipboard"
        const val SCREEN_LANGUAGES = "languages"
        const val SCREEN_CALCULATOR = "calculator"
        const val SCREEN_DICTIONARY = "dictionary"
        const val SCREEN_SNIPPETS = "snippets"
        const val SCREEN_PRIVACY = "privacy"
        const val SCREEN_ABOUT = "about"

        fun open(context: Context, screen: String) {
            context.startActivity(Intent(context, SubSettingsActivity::class.java).apply {
                putExtra(EXTRA_SCREEN, screen)
            })
        }
    }
}
