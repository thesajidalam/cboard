package com.sajidalam.cboard.ui

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import androidx.core.view.WindowInsetsControllerCompat
import com.sajidalam.cboard.R
import com.sajidalam.cboard.theme.CBoardTheme

/**
 * Shared native Liquid Glass UI primitives for CBoard companion screens.
 */
object UiComponents {

    fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()

    fun applySystemBars(activity: Activity, theme: CBoardTheme) {
        val window = activity.window ?: return
        try {
            window.decorView.setBackgroundColor(theme.appSurface)
            @Suppress("DEPRECATION")
            if (Build.VERSION.SDK_INT < 35) {
                window.statusBarColor = theme.appSurface
                window.navigationBarColor = theme.stripBg
            }
            val controller = WindowInsetsControllerCompat(window, window.decorView)
            controller.isAppearanceLightStatusBars = theme.isLight
            controller.isAppearanceLightNavigationBars = theme.isLight
        } catch (_: Throwable) {
        }
    }

    fun roundedBg(context: Context, fill: Int, stroke: Int, radiusDp: Float, strokeDp: Float = 0.85f): GradientDrawable =
        GradientDrawable().apply {
            setColor(fill)
            cornerRadius = radiusDp * context.resources.displayMetrics.density
            if (Color.alpha(stroke) > 0) {
                setStroke((strokeDp * context.resources.displayMetrics.density).toInt().coerceAtLeast(1), stroke)
            }
        }

    fun glassCard(context: Context, theme: CBoardTheme, padDp: Int = 16): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val p = dp(context, padDp)
            setPadding(p, p, p, p)
            background = roundedBg(context, theme.appCard, theme.appCardBorder, 18f)
        }

    fun sectionLabel(context: Context, theme: CBoardTheme, text: String): TextView =
        TextView(context).apply {
            this.text = text.uppercase()
            textSize = 11f
            letterSpacing = 0.08f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(theme.textSecondary)
            setPadding(dp(context, 4), dp(context, 4), 0, dp(context, 8))
        }

    fun space(context: Context, heightDp: Int): View = View(context).apply {
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(context, heightDp)
        )
    }

    fun divider(context: Context, theme: CBoardTheme): View = View(context).apply {
        setBackgroundColor(CBoardTheme.withAlpha(theme.appCardBorder, 0.7f))
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            1
        ).apply {
            topMargin = dp(context, 4)
            bottomMargin = dp(context, 4)
        }
    }

    fun icon(context: Context, resId: Int, tint: Int, sizeDp: Int = 20): ImageView =
        ImageView(context).apply {
            setImageResource(resId)
            setColorFilter(tint)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(dp(context, sizeDp), dp(context, sizeDp))
        }

    fun primaryButton(context: Context, theme: CBoardTheme, label: String, onClick: () -> Unit): TextView =
        TextView(context).apply {
            text = label
            textSize = 14f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
            setTextColor(theme.enterText)
            setPadding(dp(context, 16), dp(context, 12), dp(context, 16), dp(context, 12))
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(theme.enterStart, theme.enterEnd)
            ).apply { cornerRadius = 14f * context.resources.displayMetrics.density }
            setOnClickListener { onClick() }
        }

    fun secondaryButton(context: Context, theme: CBoardTheme, label: String, onClick: () -> Unit): TextView =
        TextView(context).apply {
            text = label
            textSize = 13.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
            setTextColor(theme.textPrimary)
            setPadding(dp(context, 14), dp(context, 11), dp(context, 14), dp(context, 11))
            background = roundedBg(context, theme.chipBg, theme.chipBorder, 13f)
            setOnClickListener { onClick() }
        }

    fun navRow(
        context: Context,
        theme: CBoardTheme,
        iconRes: Int,
        title: String,
        subtitle: String,
        onClick: () -> Unit
    ): View = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(context, 4), dp(context, 11), dp(context, 4), dp(context, 11))
        setOnClickListener { onClick() }

        val badge = LinearLayout(context).apply {
            gravity = Gravity.CENTER
            background = roundedBg(context, CBoardTheme.withAlpha(theme.accent, 0.14f), Color.TRANSPARENT, 11f)
            layoutParams = LinearLayout.LayoutParams(dp(context, 38), dp(context, 38)).apply {
                marginEnd = dp(context, 12)
            }
            addView(icon(context, iconRes, theme.accent, 20))
        }
        val textCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            addView(TextView(context).apply {
                text = title
                textSize = 14.5f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(theme.textPrimary)
            })
            addView(TextView(context).apply {
                text = subtitle
                textSize = 12f
                setTextColor(theme.textSecondary)
                setPadding(0, dp(context, 1), 0, 0)
            })
        }
        addView(badge)
        addView(textCol)
        addView(icon(context, R.drawable.ic_chevron_right, theme.textSecondary, 18))
    }

    fun switchRow(
        context: Context,
        theme: CBoardTheme,
        title: String,
        subtitle: String,
        checked: Boolean,
        onChange: (Boolean) -> Unit
    ): View = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(context, 8), 0, dp(context, 8))
        val textCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(context, 10)
            }
            addView(TextView(context).apply {
                text = title
                textSize = 14f
                setTextColor(theme.textPrimary)
            })
            addView(TextView(context).apply {
                text = subtitle
                textSize = 11.8f
                setTextColor(theme.textSecondary)
            })
        }
        val sw = Switch(context).apply {
            isChecked = checked
            setOnCheckedChangeListener { _, isChecked -> onChange(isChecked) }
        }
        addView(textCol)
        addView(sw)
    }

    fun subPageHeader(activity: Activity, theme: CBoardTheme, title: String): View =
        LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(activity, 14))
            addView(LinearLayout(activity).apply {
                gravity = Gravity.CENTER
                background = roundedBg(activity, theme.appCard, theme.appCardBorder, 12f)
                layoutParams = LinearLayout.LayoutParams(dp(activity, 40), dp(activity, 40)).apply {
                    marginEnd = dp(activity, 12)
                }
                setOnClickListener { activity.finish() }
                addView(icon(activity, R.drawable.ic_back, theme.textPrimary, 20))
            })
            addView(TextView(activity).apply {
                text = title
                textSize = 20f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(theme.textPrimary)
            })
        }
}
