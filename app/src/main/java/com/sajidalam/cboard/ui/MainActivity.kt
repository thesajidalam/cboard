package com.sajidalam.cboard.ui

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.sajidalam.cboard.BuildConfig
import com.sajidalam.cboard.CBoardApp
import com.sajidalam.cboard.R
import com.sajidalam.cboard.data.ClipboardDatabase
import com.sajidalam.cboard.data.ClipboardRetentionPolicy
import com.sajidalam.cboard.data.PrefsManager
import com.sajidalam.cboard.ime.ColorOsKeyboardView
import com.sajidalam.cboard.ime.KeyboardLayouts
import com.sajidalam.cboard.theme.CBoardTheme

/**
 * Native 4-tab CBoard companion application:
 * Home · Themes · Clipboard · Settings
 *
 * Uses live Android InputMethodManager/Settings.Secure state checks (never simulated)
 * and embeds the real ColorOsKeyboardView renderer for interactive previewing.
 */
class MainActivity : AppCompatActivity() {

    private enum class Tab { HOME, THEMES, CLIPBOARD, SETTINGS }

    private lateinit var prefs: PrefsManager
    private lateinit var db: ClipboardDatabase
    private lateinit var rootFrame: LinearLayout
    private lateinit var bodyScroll: ScrollView
    private lateinit var bodyContainer: LinearLayout
    private lateinit var bottomNav: LinearLayout

    private var activeTab: Tab = Tab.HOME
    private var theme: CBoardTheme = CBoardTheme.PRESETS.first()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as CBoardApp
        prefs = app.prefs
        db = app.clipboardDb

        rootFrame = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        bodyScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        bodyContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val p = UiComponents.dp(context, 16)
            setPadding(p, UiComponents.dp(context, 18), p, UiComponents.dp(context, 24))
        }
        bodyScroll.addView(bodyContainer)

        bottomNav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(
                UiComponents.dp(context, 8),
                UiComponents.dp(context, 8),
                UiComponents.dp(context, 8),
                UiComponents.dp(context, 10)
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                UiComponents.dp(context, 66)
            )
        }

        rootFrame.addView(bodyScroll)
        rootFrame.addView(bottomNav)
        setContentView(rootFrame)
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        theme = CBoardTheme.active(prefs)
        UiComponents.applySystemBars(this, theme)
        rootFrame.setBackgroundColor(theme.appSurface)
        bodyScroll.setBackgroundColor(theme.appSurface)
        bodyContainer.removeAllViews()

        when (activeTab) {
            Tab.HOME -> renderHome()
            Tab.THEMES -> renderThemes()
            Tab.CLIPBOARD -> renderClipboardTab()
            Tab.SETTINGS -> renderSettingsTab()
        }
        renderBottomNav()
    }

    // --- TAB 1: HOME ---

    private fun renderHome() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        val isEnabled = try {
            imm.enabledInputMethodList.any { it.packageName == packageName }
        } catch (_: Throwable) {
            false
        }
        val currentDefault = try {
            Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD) ?: ""
        } catch (_: Throwable) {
            ""
        }
        val isSelected = currentDefault.startsWith(packageName)

        // Hero brand card
        bodyContainer.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(UiComponents.dp(context, 18), UiComponents.dp(context, 18), UiComponents.dp(context, 18), UiComponents.dp(context, 18))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(theme.stripBg, theme.appCard)
            ).apply {
                cornerRadius = 22f * resources.displayMetrics.density
                setStroke((1.0f * resources.displayMetrics.density).toInt().coerceAtLeast(1), theme.appCardBorder)
            }
            addView(FrameLayout(context).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(theme.enterStart, theme.enterEnd)
                ).apply { cornerRadius = 16f * resources.displayMetrics.density }
                layoutParams = LinearLayout.LayoutParams(UiComponents.dp(context, 52), UiComponents.dp(context, 52)).apply {
                    marginEnd = UiComponents.dp(context, 14)
                }
                addView(TextView(context).apply {
                    text = "C"
                    textSize = 26f
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    setTextColor(theme.enterText)
                    gravity = Gravity.CENTER
                }, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            })
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                addView(TextView(context).apply {
                    text = "CBoard"
                    textSize = 24f
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    setTextColor(theme.textPrimary)
                })
                addView(TextView(context).apply {
                    text = "ColorOS Keyboard · v${BuildConfig.VERSION_NAME}"
                    textSize = 12.5f
                    setTextColor(theme.accent)
                })
                addView(TextView(context).apply {
                    text = "Theme: ${theme.name}"
                    textSize = 11.5f
                    setTextColor(theme.textSecondary)
                    setPadding(0, UiComponents.dp(context, 2), 0, 0)
                })
            })
        })

        bodyContainer.addView(UiComponents.space(this, 14))

        // Real System Activation Status & Quick Setup Card
        val setupCard = UiComponents.glassCard(this, theme)
        setupCard.addView(statusRow("System Input Method", if (isEnabled) "Enabled" else "Not enabled", isEnabled))
        setupCard.addView(UiComponents.space(this, 6))
        setupCard.addView(statusRow("Default Keyboard", if (isSelected) "Active" else "Not selected", isSelected))
        setupCard.addView(UiComponents.space(this, 12))

        when {
            !isEnabled -> setupCard.addView(UiComponents.primaryButton(this, theme, "Enable CBoard in Settings") {
                try {
                    startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
                } catch (_: Throwable) {
                    Toast.makeText(this, "Open System Settings → Languages & Input", Toast.LENGTH_LONG).show()
                }
            })
            !isSelected -> setupCard.addView(UiComponents.primaryButton(this, theme, "Select CBoard as Default") {
                try {
                    imm.showInputMethodPicker()
                } catch (_: Throwable) {
                    Toast.makeText(this, "Switch keyboard from navigation bar", Toast.LENGTH_SHORT).show()
                }
            })
            else -> setupCard.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                addView(UiComponents.secondaryButton(context, theme, "Switch Keyboard") {
                    try { imm.showInputMethodPicker() } catch (_: Throwable) {}
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = UiComponents.dp(context, 8)
                    }
                })
                addView(UiComponents.primaryButton(context, theme, "Customize Theme") {
                    activeTab = Tab.THEMES; render()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
            })
        }
        bodyContainer.addView(setupCard)

        bodyContainer.addView(UiComponents.space(this, 14))

        // Real Interactive Keyboard Preview
        bodyContainer.addView(UiComponents.sectionLabel(this, theme, "Live Keyboard Preview"))
        val previewCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = UiComponents.roundedBg(context, theme.appCard, theme.appCardBorder, 18f)
            clipToOutline = true
        }
        val previewView = ColorOsKeyboardView(this)
        val previewRows = KeyboardLayouts.buildRows(
            mode = KeyboardLayouts.Mode.ALPHA,
            layoutType = prefs.layoutType,
            showNumberRow = prefs.showNumberRow,
            showGlobeKey = prefs.enabledLanguages.size > 1,
            spaceLabel = "CBoard · ${theme.name}",
            enterAction = EditorInfo.IME_ACTION_SEND
        )
        previewView.applyConfig(
            theme = theme,
            rows = previewRows,
            shiftState = 1,
            showBorders = prefs.showKeyBorders,
            showPopups = false,
            heightScalePercent = 94,
            previewOnly = true
        )
        previewCard.addView(previewView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        bodyContainer.addView(previewCard)

        bodyContainer.addView(UiComponents.space(this, 10))
        bodyContainer.addView(EditText(this).apply {
            hint = "Tap here to test CBoard keyboard (try 250*18)…"
            setTextColor(theme.textPrimary)
            setHintTextColor(theme.textSecondary)
            textSize = 14f
            val p = UiComponents.dp(context, 13)
            setPadding(p, UiComponents.dp(context, 11), p, UiComponents.dp(context, 11))
            background = UiComponents.roundedBg(context, theme.appCard, theme.appCardBorder, 13f)
        })

        bodyContainer.addView(UiComponents.space(this, 14))

        // Feature Shortcuts Grid
        bodyContainer.addView(UiComponents.sectionLabel(this, theme, "Shortcuts"))
        val shortcuts = listOf(
            Triple(R.drawable.ic_clipboard, "Clipboard", "${db.totalCount()} saved") to {
                startActivity(Intent(this, ClipboardActivity::class.java))
            },
            Triple(R.drawable.ic_palette, "Themes", "7 styles") to {
                activeTab = Tab.THEMES; render()
            },
            Triple(R.drawable.ic_calculator, "Calculator", "History & prefs") to {
                SubSettingsActivity.open(this, SubSettingsActivity.SCREEN_CALCULATOR)
            },
            Triple(R.drawable.ic_shield, "Privacy", "Zero network") to {
                SubSettingsActivity.open(this, SubSettingsActivity.SCREEN_PRIVACY)
            }
        )
        shortcuts.chunked(2).forEach { pair ->
            val r = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = UiComponents.dp(context, 8)
                }
            }
            pair.forEachIndexed { idx, (info, action) ->
                val (iconRes, title, sub) = info
                r.addView(LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    val p = UiComponents.dp(context, 13)
                    setPadding(p, p, p, p)
                    background = UiComponents.roundedBg(context, theme.appCard, theme.appCardBorder, 15f)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = if (idx == 0) UiComponents.dp(context, 8) else 0
                    }
                    setOnClickListener { action() }
                    addView(UiComponents.icon(context, iconRes, theme.accent, 22))
                    addView(LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                            marginStart = UiComponents.dp(context, 10)
                        }
                        addView(TextView(context).apply {
                            text = title
                            textSize = 13.5f
                            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                            setTextColor(theme.textPrimary)
                        })
                        addView(TextView(context).apply {
                            text = sub
                            textSize = 11f
                            setTextColor(theme.textSecondary)
                        })
                    })
                })
            }
            bodyContainer.addView(r)
        }

        // Offline Privacy Badge Card
        bodyContainer.addView(UiComponents.space(this, 6))
        bodyContainer.addView(UiComponents.glassCard(this, theme, padDp = 13).apply {
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(UiComponents.icon(context, R.drawable.ic_shield, Color.parseColor("#10B981"), 20))
                addView(TextView(context).apply {
                    text = "Offline-first core · No INTERNET permission · AES-256-GCM local clipboard"
                    textSize = 11.8f
                    setTextColor(theme.textSecondary)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginStart = UiComponents.dp(context, 10)
                    }
                })
            })
        })
    }

    private fun statusRow(label: String, value: String, ok: Boolean): View =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val dotCol = if (ok) Color.parseColor("#10B981") else Color.parseColor("#F59E0B")
            addView(View(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(dotCol)
                }
                layoutParams = LinearLayout.LayoutParams(UiComponents.dp(context, 9), UiComponents.dp(context, 9)).apply {
                    marginEnd = UiComponents.dp(context, 10)
                }
            })
            addView(TextView(context).apply {
                text = label
                textSize = 13.5f
                setTextColor(theme.textPrimary)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            addView(TextView(context).apply {
                text = value
                textSize = 12f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(dotCol)
            })
        }

    // --- TAB 2: THEMES ---

    private fun renderThemes() {
        bodyContainer.addView(TextView(this).apply {
            text = "Themes"
            textSize = 24f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(theme.textPrimary)
        })
        bodyContainer.addView(TextView(this).apply {
            text = "7 crafted visual styles with live previews"
            textSize = 12.5f
            setTextColor(theme.textSecondary)
            setPadding(0, UiComponents.dp(context, 2), 0, UiComponents.dp(context, 14))
        })

        CBoardTheme.all(prefs).forEach { t ->
            val selected = t.id == prefs.themeId
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                val p = UiComponents.dp(context, 13)
                setPadding(p, p, p, p)
                background = UiComponents.roundedBg(
                    context,
                    theme.appCard,
                    if (selected) t.accent else theme.appCardBorder,
                    18f,
                    if (selected) 1.6f else 0.85f
                )
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = UiComponents.dp(context, 10)
                }
                setOnClickListener {
                    prefs.themeId = t.id
                    render()
                    Toast.makeText(context, "Applied ${t.name}", Toast.LENGTH_SHORT).show()
                }
            }

            // Live mini keyboard thumbnail strip
            val miniBar = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(UiComponents.dp(context, 8), UiComponents.dp(context, 10), UiComponents.dp(context, 8), UiComponents.dp(context, 10))
                background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(t.bgTop, t.bgBottom)
                ).apply {
                    cornerRadius = 12f * resources.displayMetrics.density
                    setStroke(1, t.stripBorder)
                }
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = UiComponents.dp(context, 10)
                }
            }
            listOf("Q", "W", "E", "R", "T", "Y").forEach { letter ->
                miniBar.addView(TextView(this).apply {
                    text = letter
                    textSize = 12f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    gravity = Gravity.CENTER
                    setTextColor(t.textPrimary)
                    background = UiComponents.roundedBg(context, t.keyTop, t.keyBorder, t.keyRadiusDp.coerceAtMost(9f))
                    layoutParams = LinearLayout.LayoutParams(0, UiComponents.dp(context, 30), 1f).apply {
                        marginEnd = UiComponents.dp(context, 4)
                    }
                })
            }
            miniBar.addView(View(this).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(t.enterStart, t.enterEnd)
                ).apply { cornerRadius = t.keyRadiusDp.coerceAtMost(9f) * resources.displayMetrics.density }
                layoutParams = LinearLayout.LayoutParams(0, UiComponents.dp(context, 30), 1.35f)
            })
            card.addView(miniBar)

            val meta = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    addView(TextView(context).apply {
                        text = t.name
                        textSize = 14.5f
                        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                        setTextColor(theme.textPrimary)
                    })
                    addView(TextView(context).apply {
                        text = t.subtitle
                        textSize = 11.5f
                        setTextColor(theme.textSecondary)
                    })
                })
                if (t.id == CBoardTheme.ID_CUSTOM) {
                    addView(UiComponents.secondaryButton(context, theme, "Edit") {
                        startActivity(Intent(this@MainActivity, ThemeEditorActivity::class.java))
                    }.apply {
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                            marginEnd = UiComponents.dp(context, 6)
                        }
                    })
                }
                addView(TextView(context).apply {
                    text = if (selected) "Active" else "Apply"
                    textSize = 12f
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    setTextColor(if (selected) t.enterText else theme.accent)
                    setPadding(UiComponents.dp(context, 12), UiComponents.dp(context, 6), UiComponents.dp(context, 12), UiComponents.dp(context, 6))
                    background = UiComponents.roundedBg(
                        context,
                        if (selected) t.accent else Color.TRANSPARENT,
                        if (selected) t.accent else theme.chipBorder,
                        10f
                    )
                })
            }
            card.addView(meta)
            bodyContainer.addView(card)
        }
    }

    // --- TAB 3: CLIPBOARD ---

    private fun renderClipboardTab() {
        val total = db.totalCount()
        val pinned = db.pinnedCount()
        val kb = db.approxStorageBytes() / 1024.0

        bodyContainer.addView(TextView(this).apply {
            text = "Clipboard"
            textSize = 24f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(theme.textPrimary)
        })
        bodyContainer.addView(TextView(this).apply {
            text = "Unlimited encrypted history stored locally"
            textSize = 12.5f
            setTextColor(theme.textSecondary)
            setPadding(0, UiComponents.dp(context, 2), 0, UiComponents.dp(context, 14))
        })

        // Stats row
        val stats = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = UiComponents.dp(context, 12)
            }
        }
        listOf("Saved" to "$total", "Pinned" to "$pinned", "Local" to String.format("%.1fK", kb)).forEachIndexed { i, (l, v) ->
            stats.addView(UiComponents.glassCard(this, theme, padDp = 12).apply {
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = if (i < 2) UiComponents.dp(context, 8) else 0
                }
                addView(TextView(context).apply {
                    text = v
                    textSize = 19f
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    setTextColor(theme.accent)
                    gravity = Gravity.CENTER
                })
                addView(TextView(context).apply {
                    text = l
                    textSize = 11.5f
                    setTextColor(theme.textSecondary)
                    gravity = Gravity.CENTER
                })
            })
        }
        bodyContainer.addView(stats)

        bodyContainer.addView(UiComponents.primaryButton(this, theme, "Open Full Clipboard Studio") {
            startActivity(Intent(this, ClipboardActivity::class.java))
        })
        bodyContainer.addView(UiComponents.space(this, 10))
        bodyContainer.addView(UiComponents.secondaryButton(this, theme, "Retention: ${ClipboardRetentionPolicy.labelForRetention(prefs.retentionDays)}") {
            SubSettingsActivity.open(this, SubSettingsActivity.SCREEN_CLIPBOARD)
        })

        bodyContainer.addView(UiComponents.space(this, 16))
        bodyContainer.addView(UiComponents.sectionLabel(this, theme, "Recent Clips"))
        val recent = db.getRecent(6)
        if (recent.isEmpty()) {
            bodyContainer.addView(UiComponents.glassCard(this, theme).apply {
                addView(TextView(context).apply {
                    text = "No clips yet. Copy any text to see it appear here automatically."
                    textSize = 13f
                    setTextColor(theme.textSecondary)
                })
            })
        } else {
            recent.forEach { item ->
                bodyContainer.addView(UiComponents.glassCard(this, theme, padDp = 12).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = UiComponents.dp(context, 8)
                    }
                    setOnClickListener {
                        startActivity(Intent(this@MainActivity, ClipboardActivity::class.java).apply {
                            putExtra(ClipboardActivity.EXTRA_EDIT_CLIP_ID, item.id)
                        })
                    }
                    addView(TextView(context).apply {
                        text = item.content
                        textSize = 13.5f
                        setTextColor(theme.textPrimary)
                        maxLines = 2
                    })
                    addView(TextView(context).apply {
                        val p = if (item.pinned) "Pinned · " else ""
                        text = "$p${ClipboardRetentionPolicy.formatRelativeAge(item.createdAt)} · Tap to edit"
                        textSize = 11f
                        setTextColor(theme.textSecondary)
                        setPadding(0, UiComponents.dp(context, 4), 0, 0)
                    })
                })
            }
        }
    }

    // --- TAB 4: SETTINGS ---

    private fun renderSettingsTab() {
        bodyContainer.addView(TextView(this).apply {
            text = "Settings"
            textSize = 24f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(theme.textPrimary)
        })
        bodyContainer.addView(UiComponents.space(this, 12))

        val group1 = UiComponents.glassCard(this, theme, padDp = 12)
        group1.addView(UiComponents.navRow(this, theme, R.drawable.ic_palette, "Appearance", "Themes, borders, animations, height & size") {
            SubSettingsActivity.open(this, SubSettingsActivity.SCREEN_APPEARANCE)
        })
        group1.addView(UiComponents.divider(this, theme))
        group1.addView(UiComponents.navRow(this, theme, R.drawable.ic_keyboard, "Typing", "Auto-correct, suggestions, swipe, haptics & sound") {
            SubSettingsActivity.open(this, SubSettingsActivity.SCREEN_TYPING)
        })
        group1.addView(UiComponents.divider(this, theme))
        group1.addView(UiComponents.navRow(this, theme, R.drawable.ic_clipboard, "Clipboard", "Retention, encryption, pinned items & storage") {
            SubSettingsActivity.open(this, SubSettingsActivity.SCREEN_CLIPBOARD)
        })
        group1.addView(UiComponents.divider(this, theme))
        group1.addView(UiComponents.navRow(this, theme, R.drawable.ic_globe, "Languages", "Layouts (QWERTY/AZERTY/QWERTZ) & switching") {
            SubSettingsActivity.open(this, SubSettingsActivity.SCREEN_LANGUAGES)
        })
        group1.addView(UiComponents.divider(this, theme))
        group1.addView(UiComponents.navRow(this, theme, R.drawable.ic_calculator, "Calculator", "Inline math chip & saved history") {
            SubSettingsActivity.open(this, SubSettingsActivity.SCREEN_CALCULATOR)
        })
        bodyContainer.addView(group1)

        bodyContainer.addView(UiComponents.space(this, 12))

        val group2 = UiComponents.glassCard(this, theme, padDp = 12)
        group2.addView(UiComponents.navRow(this, theme, R.drawable.ic_edit, "Personal Dictionary", "Manage learned & custom words") {
            SubSettingsActivity.open(this, SubSettingsActivity.SCREEN_DICTIONARY)
        })
        group2.addView(UiComponents.divider(this, theme))
        group2.addView(UiComponents.navRow(this, theme, R.drawable.ic_snippet, "Quick Snippets", "Shortcut text expansions") {
            SubSettingsActivity.open(this, SubSettingsActivity.SCREEN_SNIPPETS)
        })
        group2.addView(UiComponents.divider(this, theme))
        group2.addView(UiComponents.navRow(this, theme, R.drawable.ic_shield, "Privacy & Security", "Zero network, permissions & data wipe") {
            SubSettingsActivity.open(this, SubSettingsActivity.SCREEN_PRIVACY)
        })
        group2.addView(UiComponents.divider(this, theme))
        group2.addView(UiComponents.navRow(this, theme, R.drawable.ic_info, "About CBoard", "v${BuildConfig.VERSION_NAME} · github.com/thesajidalam") {
            SubSettingsActivity.open(this, SubSettingsActivity.SCREEN_ABOUT)
        })
        bodyContainer.addView(group2)
    }

    // --- BOTTOM NAVIGATION ---

    private fun renderBottomNav() {
        bottomNav.removeAllViews()
        bottomNav.background = GradientDrawable().apply {
            setColor(theme.stripBg)
            setStroke(1, theme.stripBorder)
        }
        val items = listOf(
            Triple(Tab.HOME, R.drawable.ic_home, "Home"),
            Triple(Tab.THEMES, R.drawable.ic_palette, "Themes"),
            Triple(Tab.CLIPBOARD, R.drawable.ic_clipboard, "Clipboard"),
            Triple(Tab.SETTINGS, R.drawable.ic_settings, "Settings")
        )
        items.forEach { (tab, iconRes, label) ->
            val selected = activeTab == tab
            bottomNav.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = if (selected) {
                    UiComponents.roundedBg(context, CBoardTheme.withAlpha(theme.accent, 0.14f), Color.TRANSPARENT, 14f)
                } else null
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                setOnClickListener {
                    if (activeTab != tab) {
                        activeTab = tab
                        bodyScroll.scrollTo(0, 0)
                        render()
                    }
                }
                addView(UiComponents.icon(context, iconRes, if (selected) theme.accent else theme.textSecondary, 21))
                addView(TextView(context).apply {
                    text = label
                    textSize = 11f
                    typeface = Typeface.create("sans-serif-medium", if (selected) Typeface.BOLD else Typeface.NORMAL)
                    setTextColor(if (selected) theme.accent else theme.textSecondary)
                    setPadding(0, UiComponents.dp(context, 3), 0, 0)
                })
            })
        }
    }
}
