package com.sajidalam.cboard.ui

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.sajidalam.cboard.BuildConfig
import com.sajidalam.cboard.CBoardApp
import com.sajidalam.cboard.R
import com.sajidalam.cboard.data.ClipboardDatabase
import com.sajidalam.cboard.data.PrefsManager
import com.sajidalam.cboard.theme.CBoardTheme

/**
 * CBoard Companion App — ColorOS 17 Luminous Glass Settings, Setup, Themes,
 * Privacy Controls, Live Test Sandbox, and @thesajidalam Attribution.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var prefs: PrefsManager
    private lateinit var clipboardDb: ClipboardDatabase
    private lateinit var rootScroll: ScrollView
    private lateinit var content: LinearLayout
    private var theme: CBoardTheme = CBoardTheme.ALL.first()
    private val density by lazy { resources.displayMetrics.density }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as CBoardApp
        prefs = app.prefs
        clipboardDb = app.clipboardDb

        rootScroll = ScrollView(this)
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(20), dp(16), dp(32))
        }
        rootScroll.addView(content)
        setContentView(rootScroll)
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        theme = CBoardTheme.byId(prefs.themeId)
        window.statusBarColor = theme.bgBottom
        window.navigationBarColor = theme.bgBottom
        rootScroll.setBackgroundColor(theme.bgBottom)
        content.removeAllViews()

        // Hero Header
        content.addView(buildHeroCard())
        content.addView(sectionSpacer())

        // Setup & Live Test Field
        content.addView(sectionTitle("QUICK SETUP & TEST"))
        content.addView(buildSetupCard())
        content.addView(sectionSpacer())

        // ColorOS 17 Themes
        content.addView(sectionTitle("COLOROS 17 LUMINOUS THEMES"))
        content.addView(buildThemePickerCard())
        content.addView(sectionSpacer())

        // Unlimited Clipboard Studio Card
        content.addView(sectionTitle("UNLIMITED CLIPBOARD & RETENTION"))
        content.addView(buildClipboardCard())
        content.addView(sectionSpacer())

        // Typing & Visual Settings
        content.addView(sectionTitle("TYPING, GESTURES & VISUALS"))
        content.addView(buildTypingSettingsCard())
        content.addView(sectionSpacer())

        // Author & Links (@thesajidalam)
        content.addView(sectionTitle("CREATED BY"))
        content.addView(buildAuthorCard())
    }

    private fun buildHeroCard(): View {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(theme.stripBg, theme.keyTop)
            ).apply {
                cornerRadius = 22f * density
                setStroke((1.2f * density).toInt(), theme.accent)
            }
            addView(TextView(context).apply {
                text = "CBoard"
                textSize = 30f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(theme.textPrimary)
            })
            addView(TextView(context).apply {
                text = "ColorOS 17 Luminous Glass Keyboard  ·  v${BuildConfig.VERSION_NAME}"
                textSize = 13f
                setTextColor(theme.accent)
                setPadding(0, dp(2), 0, dp(10))
            })
            addView(TextView(context).apply {
                text = "Zero internet permission · Built-in safe Calculator · Unlimited encrypted Clipboard with Edit & 1–7 day selective clear."
                textSize = 12.5f
                setTextColor(theme.textSecondary)
                setLineSpacing(2f * density, 1.0f)
            })
        }
    }

    private fun buildSetupCard(): View {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        val isEnabled = imm.enabledInputMethodList.any { it.packageName == packageName }
        val currentDefault = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD) ?: ""
        val isSelected = currentDefault.startsWith(packageName)

        return glassCard().apply {
            addView(statusLine("1. Enable CBoard in System Settings", isEnabled))
            addView(actionButton(if (isEnabled) "Enabled ✓  (Open Settings)" else "Enable CBoard", !isEnabled) {
                startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
            })
            addView(space(10))
            addView(statusLine("2. Switch Default Keyboard to CBoard", isSelected))
            addView(actionButton(if (isSelected) "Active Keyboard ✓  (Switch)" else "Select CBoard", isEnabled && !isSelected) {
                imm.showInputMethodPicker()
            })
            addView(space(12))
            addView(TextView(context).apply {
                text = "Live Test Sandbox (try typing 250*18 or glide typing!):"
                textSize = 12f
                setTextColor(theme.textSecondary)
                setPadding(0, 0, 0, dp(6))
            })
            addView(EditText(context).apply {
                hint = "Tap here to test CBoard…"
                setTextColor(theme.textPrimary)
                setHintTextColor(theme.textSecondary)
                textSize = 14f
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = roundedBox(theme.bgBottom, theme.chipBorder, 12f)
            })
        }
    }

    private fun buildThemePickerCard(): View {
        return glassCard().apply {
            CBoardTheme.ALL.forEach { t ->
                val selected = t.id == prefs.themeId
                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    background = roundedBox(
                        fill = if (selected) theme.chipBg else theme.bgBottom,
                        stroke = if (selected) t.accent else theme.chipBorder,
                        radiusDp = 14f
                    )
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(8) }
                    setOnClickListener {
                        prefs.themeId = t.id
                        render()
                        Toast.makeText(context, "Theme applied: ${t.name}", Toast.LENGTH_SHORT).show()
                    }
                }
                val swatch = View(context).apply {
                    background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        intArrayOf(t.enterStart, t.enterEnd)
                    ).apply {
                        cornerRadius = 10f * density
                        setStroke((1f * density).toInt(), t.keyBorder)
                    }
                    layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(12) }
                }
                val textCol = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                textCol.addView(TextView(context).apply {
                    text = t.name
                    textSize = 14f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(theme.textPrimary)
                })
                textCol.addView(TextView(context).apply {
                    text = t.subtitle
                    textSize = 11.5f
                    setTextColor(theme.textSecondary)
                })
                row.addView(swatch)
                row.addView(textCol)
                row.addView(TextView(context).apply {
                    text = if (selected) "Active ✓" else "Use"
                    textSize = 12f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(if (selected) t.accent else theme.textSecondary)
                })
                addView(row)
            }
        }
    }

    private fun buildClipboardCard(): View {
        val total = clipboardDb.totalCount()
        val pinned = clipboardDb.pinnedCount()
        return glassCard().apply {
            addView(TextView(context).apply {
                text = "Saved clips: $total  ·  Pinned: $pinned  ·  Limit: Unlimited"
                textSize = 13f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(theme.accent)
                setPadding(0, 0, 0, dp(8))
            })
            addView(actionButton("Open Unlimited Clipboard Studio", true) {
                startActivity(Intent(context, ClipboardActivity::class.java))
            })
            addView(space(10))
            addView(switchRow("Capture Clipboard History", "Paused automatically in passwords & Incognito", prefs.clipboardCaptureEnabled) {
                prefs.clipboardCaptureEnabled = it
            })
            addView(switchRow("AES-256-GCM Encryption at Rest", "Hardware-backed Android Keystore protection", prefs.encryptClipboard) {
                prefs.encryptClipboard = it
            })
            addView(switchRow("Protect Pinned Clips on Clear", "Pinned items survive 1–7 day cleanup", prefs.protectPinnedOnClear) {
                prefs.protectPinnedOnClear = it
            })
            addView(switchRow("Auto-Clean Old Clips on Launch", "Optional — off keeps history unlimited forever", prefs.autoCleanEnabled) {
                prefs.autoCleanEnabled = it
                render()
            })

            if (prefs.autoCleanEnabled) {
                addView(TextView(context).apply {
                    text = "Auto-clean window: older than ${prefs.autoCleanDays} day(s)"
                    textSize = 12f
                    setTextColor(theme.textSecondary)
                    setPadding(0, dp(6), 0, dp(4))
                })
                val dayRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
                for (d in 1..7) {
                    val active = prefs.autoCleanDays == d
                    dayRow.addView(TextView(context).apply {
                        text = "${d}d"
                        textSize = 12f
                        gravity = Gravity.CENTER
                        setTextColor(if (active) theme.enterText else theme.textPrimary)
                        background = roundedBox(
                            if (active) theme.accent else theme.bgBottom,
                            if (active) theme.accent else theme.chipBorder,
                            10f
                        )
                        setPadding(0, dp(6), 0, dp(6))
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                            marginEnd = if (d < 7) dp(4) else 0
                        }
                        setOnClickListener {
                            prefs.autoCleanDays = d
                            render()
                        }
                    })
                }
                addView(dayRow)
            }
        }
    }

    private fun buildTypingSettingsCard(): View {
        return glassCard().apply {
            addView(switchRow("Dedicated Number Row", "Show 1–0 row above QWERTY", prefs.showNumberRow) {
                prefs.showNumberRow = it
            })
            addView(switchRow("Luminous Key Borders", "Crisp glass outlines around each keycap", prefs.showKeyBorders) {
                prefs.showKeyBorders = it
            })
            addView(switchRow("Inline Calculator Chip", "Live '= result' pill when typing math", prefs.inlineCalcChip) {
                prefs.inlineCalcChip = it
            })
            addView(switchRow("Glide / Gesture Typing", "Glowing aqua ribbon trail across keys", prefs.glideTypingEnabled) {
                prefs.glideTypingEnabled = it
            })
            addView(switchRow("Spacebar Cursor Trackpad", "Drag on spacebar to move cursor", prefs.spacebarCursorEnabled) {
                prefs.spacebarCursorEnabled = it
            })
            addView(switchRow("Auto-Capitalization", "Capitalize start of sentences", prefs.autoCapsEnabled) {
                prefs.autoCapsEnabled = it
            })
            addView(switchRow("Double-Space Period", "Insert period on double tap of space", prefs.doubleSpacePeriod) {
                prefs.doubleSpacePeriod = it
            })
            addView(switchRow("Haptic Feedback", "Crisp tactile vibration per keypress", prefs.hapticsEnabled) {
                prefs.hapticsEnabled = it
            })
            addView(switchRow("Keypress Sound", "Subtle audio click on tap", prefs.soundEnabled) {
                prefs.soundEnabled = it
            })

            // Keyboard height slider (80%..130%)
            val heightLabel = TextView(context).apply {
                text = "Keyboard Height: ${prefs.keyboardHeightPercent}%"
                textSize = 13f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(theme.textPrimary)
                setPadding(0, dp(10), 0, dp(4))
            }
            val heightSlider = SeekBar(context).apply {
                max = 50
                progress = prefs.keyboardHeightPercent - 80
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(sb: SeekBar?, value: Int, fromUser: Boolean) {
                        val pct = 80 + value
                        prefs.keyboardHeightPercent = pct
                        heightLabel.text = "Keyboard Height: $pct%"
                    }
                    override fun onStartTrackingTouch(sb: SeekBar?) {}
                    override fun onStopTrackingTouch(sb: SeekBar?) {}
                })
            }
            addView(heightLabel)
            addView(heightSlider)

            // Layout selector (QWERTY / AZERTY / QWERTZ)
            addView(TextView(context).apply {
                text = "Key Layout"
                textSize = 13f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(theme.textPrimary)
                setPadding(0, dp(10), 0, dp(6))
            })
            val layoutRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            listOf("qwerty" to "QWERTY", "azerty" to "AZERTY", "qwertz" to "QWERTZ").forEach { (id, label) ->
                val active = prefs.layoutType == id
                layoutRow.addView(TextView(context).apply {
                    text = label
                    textSize = 12f
                    gravity = Gravity.CENTER
                    setTextColor(if (active) theme.enterText else theme.textPrimary)
                    background = roundedBox(
                        if (active) theme.accent else theme.bgBottom,
                        if (active) theme.accent else theme.chipBorder,
                        10f
                    )
                    setPadding(0, dp(8), 0, dp(8))
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = dp(6)
                    }
                    setOnClickListener {
                        prefs.layoutType = id
                        render()
                    }
                })
            }
            addView(layoutRow)
        }
    }

    private fun buildAuthorCard(): View {
        val githubUrl = getString(R.string.github_url)
        val repoUrl = getString(R.string.repo_url)
        val releasesUrl = getString(R.string.releases_url)

        return glassCard().apply {
            addView(TextView(context).apply {
                text = "Made by ${getString(R.string.author_handle)}"
                textSize = 15.5f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(theme.textPrimary)
            })
            addView(TextView(context).apply {
                text = "Open ColorOS Keyboard. Privacy-first, offline, zero tracking, zero ads."
                textSize = 12f
                setTextColor(theme.textSecondary)
                setPadding(0, dp(2), 0, dp(8))
            })

            // Visible clickable developer GitHub URL row
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(9), dp(12), dp(9))
                background = roundedBox(theme.bgBottom, theme.accent, 12f)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
                setOnClickListener { openUrl(githubUrl) }

                addView(TextView(context).apply {
                    text = "Developer GitHub"
                    textSize = 11f
                    setTextColor(theme.textSecondary)
                })
                addView(TextView(context).apply {
                    text = githubUrl
                    textSize = 12.5f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(theme.accent)
                })
            })

            // Primary profile links
            val profileRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
            }
            profileRow.addView(linkChip("GitHub", githubUrl, false))
            profileRow.addView(linkChip("Telegram", getString(R.string.telegram_url), false))
            profileRow.addView(linkChip("LinkedIn", getString(R.string.linkedin_url), true))
            addView(profileRow)

            // Telegram community channels
            val communityRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
            }
            communityRow.addView(linkChip("@coloroslab", getString(R.string.coloroslab_url), false))
            communityRow.addView(linkChip("@colorossystemupdates", getString(R.string.colorossystemupdates_url), true))
            addView(communityRow)

            // Repo & Latest Release row
            val repoRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            repoRow.addView(linkChip("Source Code", repoUrl, false))
            repoRow.addView(linkChip("Latest Release", releasesUrl, true))
            addView(repoRow)
        }
    }

    private fun linkChip(label: String, url: String, isLast: Boolean): View = TextView(this).apply {
        text = label
        textSize = 11.5f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        gravity = Gravity.CENTER
        maxLines = 1
        setTextColor(theme.accent)
        setPadding(dp(8), dp(8), dp(8), dp(8))
        background = roundedBox(theme.bgBottom, theme.chipBorder, 11f)
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = if (isLast) 0 else dp(6)
        }
        setOnClickListener { openUrl(url) }
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Throwable) {
            Toast.makeText(this, url, Toast.LENGTH_SHORT).show()
        }
    }

    private fun switchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit): View {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, dp(6))
            val textCol = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            textCol.addView(TextView(context).apply {
                text = title
                textSize = 13.5f
                setTextColor(theme.textPrimary)
            })
            textCol.addView(TextView(context).apply {
                text = subtitle
                textSize = 11.5f
                setTextColor(theme.textSecondary)
            })
            val sw = Switch(context).apply {
                isChecked = checked
                setOnCheckedChangeListener { _, isChecked -> onChange(isChecked) }
            }
            addView(textCol)
            addView(sw)
        }
    }

    private fun statusLine(label: String, ok: Boolean): View = TextView(this).apply {
        text = if (ok) "● $label" else "○ $label"
        textSize = 13f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(if (ok) Color.parseColor("#10D98D") else theme.textPrimary)
        setPadding(0, 0, 0, dp(6))
    }

    private fun actionButton(label: String, primary: Boolean, onClick: () -> Unit): View = TextView(this).apply {
        text = label
        textSize = 13.5f
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        gravity = Gravity.CENTER
        setTextColor(if (primary) theme.enterText else theme.textPrimary)
        setPadding(dp(14), dp(11), dp(14), dp(11))
        background = if (primary) {
            GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(theme.enterStart, theme.enterEnd)
            ).apply { cornerRadius = 14f * density }
        } else {
            roundedBox(theme.chipBg, theme.chipBorder, 14f)
        }
        setOnClickListener { onClick() }
    }

    private fun glassCard(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(14), dp(16), dp(14))
        background = roundedBox(theme.stripBg, theme.keyBorder, 18f)
    }

    private fun sectionTitle(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 11.5f
        letterSpacing = 0.08f
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        setTextColor(theme.textSecondary)
        setPadding(dp(4), 0, 0, dp(8))
    }

    private fun sectionSpacer(): View = space(18)

    private fun space(heightDp: Int): View = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(heightDp))
    }

    private fun roundedBox(fill: Int, stroke: Int, radiusDp: Float): GradientDrawable =
        GradientDrawable().apply {
            setColor(fill)
            cornerRadius = radiusDp * density
            setStroke((1f * density).toInt().coerceAtLeast(1), stroke)
        }

    private fun dp(v: Int): Int = (v * density).toInt()
}
