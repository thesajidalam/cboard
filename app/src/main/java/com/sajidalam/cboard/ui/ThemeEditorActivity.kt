package com.sajidalam.cboard.ui

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.sajidalam.cboard.CBoardApp
import com.sajidalam.cboard.data.PrefsManager
import com.sajidalam.cboard.ime.ColorOsKeyboardView
import com.sajidalam.cboard.ime.KeyboardLayouts
import com.sajidalam.cboard.theme.CBoardTheme

/**
 * Interactive Custom Theme Studio with real-time ColorOsKeyboardView preview.
 */
class ThemeEditorActivity : AppCompatActivity() {

    private lateinit var prefs: PrefsManager
    private lateinit var rootScroll: ScrollView
    private lateinit var content: LinearLayout
    private lateinit var previewView: ColorOsKeyboardView

    private val bgSwatches = listOf("#0C1220", "#000000", "#061822", "#17141F", "#1B1517", "#ECEFF4", "#F8FAFC")
    private val keySwatches = listOf("#212C44", "#16181D", "#103144", "#2F2640", "#38292F", "#FFFFFF", "#DCE3EE")
    private val textSwatches = listOf("#F4F7FC", "#ECEFF4", "#ECFAFF", "#FFF7ED", "#0F172A", "#1E293B")
    private val accentSwatches = listOf("#6CA8FF", "#8B5CF6", "#22D3EE", "#10B981", "#FB923C", "#F43F5E", "#0A84FF")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = (application as CBoardApp).prefs
        prefs.themeId = CBoardTheme.ID_CUSTOM

        rootScroll = ScrollView(this)
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val p = UiComponents.dp(context, 16)
            setPadding(p, p, p, UiComponents.dp(context, 32))
        }
        rootScroll.addView(content)
        setContentView(rootScroll)
        render()
    }

    private fun render() {
        val theme = CBoardTheme.buildCustomTheme(prefs)
        UiComponents.applySystemBars(this, theme)
        rootScroll.setBackgroundColor(theme.appSurface)
        content.removeAllViews()

        content.addView(UiComponents.subPageHeader(this, theme, "Custom Theme Studio"))

        // Live Keyboard Preview Frame
        val previewFrame = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = UiComponents.roundedBg(context, theme.appCard, theme.accent, 18f, 1.2f)
            clipToOutline = true
        }
        previewView = ColorOsKeyboardView(this)
        previewFrame.addView(
            previewView,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        )
        content.addView(previewFrame)
        refreshPreview(theme)

        content.addView(UiComponents.space(this, 16))

        // Color pickers
        content.addView(UiComponents.sectionLabel(this, theme, "Colors"))
        val colorsCard = UiComponents.glassCard(this, theme)
        colorsCard.addView(swatchRow(theme, "Background", bgSwatches, prefs.customBgColor) {
            prefs.customBgColor = it; render()
        })
        colorsCard.addView(swatchRow(theme, "Key Surface", keySwatches, prefs.customKeyColor) {
            prefs.customKeyColor = it; render()
        })
        colorsCard.addView(swatchRow(theme, "Text Color", textSwatches, prefs.customTextColor) {
            prefs.customTextColor = it; render()
        })
        colorsCard.addView(swatchRow(theme, "Accent & Enter", accentSwatches, prefs.customAccentColor) {
            prefs.customAccentColor = it; render()
        })
        content.addView(colorsCard)

        content.addView(UiComponents.space(this, 16))

        // Glass physics sliders
        content.addView(UiComponents.sectionLabel(this, theme, "Surface & Geometry"))
        val sliderCard = UiComponents.glassCard(this, theme)
        sliderCard.addView(sliderRow(theme, "Key Transparency", 35, 100, prefs.customKeyAlphaPercent, "%") { v ->
            prefs.customKeyAlphaPercent = v
            refreshPreview(CBoardTheme.buildCustomTheme(prefs))
        })
        sliderCard.addView(sliderRow(theme, "Corner Radius", 3, 14, prefs.customKeyRadiusDp.toInt(), "dp") { v ->
            prefs.customKeyRadiusDp = v.toFloat()
            refreshPreview(CBoardTheme.buildCustomTheme(prefs))
        })
        sliderCard.addView(sliderRow(theme, "Lighting Intensity", 0, 100, prefs.customLightIntensity, "%") { v ->
            prefs.customLightIntensity = v
            refreshPreview(CBoardTheme.buildCustomTheme(prefs))
        })
        content.addView(sliderCard)

        content.addView(UiComponents.space(this, 16))
        content.addView(UiComponents.primaryButton(this, theme, "Apply Custom Theme") {
            prefs.themeId = CBoardTheme.ID_CUSTOM
            Toast.makeText(this, "Custom theme applied", Toast.LENGTH_SHORT).show()
            finish()
        })
        content.addView(UiComponents.space(this, 8))
        content.addView(UiComponents.secondaryButton(this, theme, "Reset to Default") {
            prefs.resetCustomTheme()
            render()
        })
    }

    private fun refreshPreview(theme: CBoardTheme) {
        val rows = KeyboardLayouts.buildRows(
            mode = KeyboardLayouts.Mode.ALPHA,
            layoutType = prefs.layoutType,
            showNumberRow = prefs.showNumberRow,
            showGlobeKey = false,
            spaceLabel = "CBoard Preview",
            enterAction = EditorInfo.IME_ACTION_SEND
        )
        previewView.applyConfig(
            theme = theme,
            rows = rows,
            shiftState = 1,
            showBorders = prefs.showKeyBorders,
            heightScalePercent = 96,
            previewOnly = true
        )
    }

    private fun swatchRow(
        theme: CBoardTheme,
        label: String,
        hexes: List<String>,
        current: Int,
        onPick: (Int) -> Unit
    ): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(0, 0, 0, UiComponents.dp(context, 12))
        addView(TextView(context).apply {
            text = label
            textSize = 13f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(theme.textPrimary)
            setPadding(0, 0, 0, UiComponents.dp(context, 6))
        })
        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        hexes.forEach { hex ->
            val col = Color.parseColor(hex)
            val selected = col == current
            row.addView(View(context).apply {
                background = UiComponents.roundedBg(
                    context,
                    col,
                    if (selected) theme.accent else theme.appCardBorder,
                    11f,
                    if (selected) 2.5f else 1f
                )
                layoutParams = LinearLayout.LayoutParams(0, UiComponents.dp(context, 34), 1f).apply {
                    marginEnd = UiComponents.dp(context, 6)
                }
                setOnClickListener { onPick(col) }
            })
        }
        addView(row)
    }

    private fun sliderRow(
        theme: CBoardTheme,
        label: String,
        min: Int,
        max: Int,
        initial: Int,
        unit: String,
        onChange: (Int) -> Unit
    ): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(0, 0, 0, UiComponents.dp(context, 10))
        val titleTv = TextView(context).apply {
            text = "$label: $initial$unit"
            textSize = 13f
            setTextColor(theme.textPrimary)
        }
        val sb = SeekBar(context).apply {
            this.max = max - min
            progress = (initial - min).coerceIn(0, max - min)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    val v = min + p
                    titleTv.text = "$label: $v$unit"
                    onChange(v)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        addView(titleTv)
        addView(sb)
    }
}
