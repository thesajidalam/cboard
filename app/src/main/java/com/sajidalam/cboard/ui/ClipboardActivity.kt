package com.sajidalam.cboard.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.sajidalam.cboard.CBoardApp
import com.sajidalam.cboard.data.ClipboardDatabase
import com.sajidalam.cboard.data.ClipboardItem
import com.sajidalam.cboard.data.ClipboardRetentionPolicy
import com.sajidalam.cboard.data.PrefsManager
import com.sajidalam.cboard.theme.CBoardTheme

/**
 * Full-screen Unlimited Clipboard Studio for CBoard.
 * Supports unlimited entries, real-time search, full Edit dialog, Pin protection,
 * and selective cleanup for items 1–7 days old only.
 */
class ClipboardActivity : AppCompatActivity() {

    private lateinit var prefs: PrefsManager
    private lateinit var db: ClipboardDatabase
    private lateinit var clipboardManager: ClipboardManager
    private lateinit var theme: CBoardTheme

    private lateinit var listContainer: LinearLayout
    private lateinit var summaryText: TextView
    private lateinit var clearButtonsRow: LinearLayout
    private var query: String = ""
    private var selectedDays: Int = 3
    private val density by lazy { resources.displayMetrics.density }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as CBoardApp
        prefs = app.prefs
        db = app.clipboardDb
        theme = CBoardTheme.byId(prefs.themeId)
        clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

        window.statusBarColor = theme.bgBottom
        window.navigationBarColor = theme.bgBottom

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(theme.bgBottom)
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }

        // Top Bar
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(10))
        }
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(TextView(this).apply {
            text = "Unlimited Clipboard"
            textSize = 22f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(theme.textPrimary)
        })
        summaryText = TextView(this).apply {
            textSize = 12f
            setTextColor(theme.accent)
        }
        titleCol.addView(summaryText)
        topBar.addView(titleCol)
        topBar.addView(pillBtn("+ New", highlight = true) { showCreateDialog() })
        topBar.addView(pillBtn("Back") { finish() })
        root.addView(topBar)

        // Search input
        val search = EditText(this).apply {
            hint = "Search unlimited clipboard history…"
            setTextColor(theme.textPrimary)
            setHintTextColor(theme.textSecondary)
            textSize = 14f
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = roundedBox(theme.stripBg, theme.keyBorder, 14f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    query = s?.toString() ?: ""
                    refreshList()
                }
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        root.addView(search)

        // 1–7 Day Selective Clear Card
        val clearCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = roundedBox(theme.stripBg, theme.keyBorder, 14f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        clearCard.addView(TextView(this).apply {
            text = "Clear old stuff only (pinned items stay protected)"
            textSize = 12f
            setTextColor(theme.textSecondary)
            setPadding(0, 0, 0, dp(6))
        })
        clearButtonsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        clearCard.addView(clearButtonsRow)
        root.addView(clearCard)

        // Scrollable clip list
        val scroll = ScrollView(this)
        listContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(listContainer)
        root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        setContentView(root)
        refreshList()
    }

    private fun refreshList() {
        val total = db.totalCount()
        val pinned = db.pinnedCount()
        summaryText.text = "$total total · $pinned pinned · Unlimited · AES-256"

        clearButtonsRow.removeAllViews()
        for (d in 1..7) {
            val active = selectedDays == d
            clearButtonsRow.addView(TextView(this).apply {
                text = "${d}d"
                textSize = 11.5f
                gravity = Gravity.CENTER
                setTextColor(if (active) theme.enterText else theme.textPrimary)
                background = roundedBox(
                    if (active) theme.accent else theme.bgBottom,
                    if (active) theme.accent else theme.chipBorder,
                    10f
                )
                setPadding(0, dp(6), 0, dp(6))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(4)
                }
                setOnClickListener {
                    selectedDays = d
                    refreshList()
                }
            })
        }
        val eligible = db.countOlderThanDays(selectedDays, prefs.protectPinnedOnClear)
        clearButtonsRow.addView(TextView(this).apply {
            text = "Clear ($eligible)"
            textSize = 11.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = roundedBox(Color.parseColor("#E11D48"), Color.parseColor("#FB7185"), 10f)
            setOnClickListener { confirmSelectiveClear(selectedDays, eligible) }
        })

        listContainer.removeAllViews()
        val items = db.getAll(query)
        if (items.isEmpty()) {
            listContainer.addView(TextView(this).apply {
                text = if (query.isBlank()) "No clipboard entries yet.\nCopy text in any app or tap '+ New' above."
                else "No clips match \"$query\""
                textSize = 13.5f
                setTextColor(theme.textSecondary)
                gravity = Gravity.CENTER
                setPadding(dp(20), dp(36), dp(20), dp(36))
            })
            return
        }

        items.forEach { item ->
            listContainer.addView(buildItemCard(item))
        }
    }

    private fun buildItemCard(item: ClipboardItem): View {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = roundedBox(theme.keyTop, if (item.pinned) theme.accent else theme.keyBorder, 14f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }

            addView(TextView(context).apply {
                text = item.content
                textSize = 14f
                setTextColor(theme.textPrimary)
            })

            val meta = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(8), 0, 0)
            }
            meta.addView(TextView(context).apply {
                val p = if (item.pinned) "📌 Pinned · " else ""
                val e = if (item.encrypted) "🔒 · " else ""
                text = "$p$e${ClipboardRetentionPolicy.formatRelativeAge(item.createdAt)} · ${item.content.length} chars"
                textSize = 11f
                setTextColor(theme.textSecondary)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            meta.addView(pillBtn("Copy") {
                clipboardManager.setPrimaryClip(ClipData.newPlainText("CBoard", item.content))
                Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
            })
            meta.addView(pillBtn(if (item.pinned) "Unpin" else "Pin") {
                db.setPinned(item.id, !item.pinned)
                refreshList()
            })
            meta.addView(pillBtn("Edit", highlight = true) { showEditDialog(item) })
            meta.addView(pillBtn("Del") {
                db.deleteById(item.id)
                refreshList()
            })
            addView(meta)
        }
    }

    private fun showEditDialog(item: ClipboardItem) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(4))
        }
        val input = EditText(this).apply {
            setText(item.content)
            minLines = 3
            maxLines = 8
        }
        val resetAgeCheck = CheckBox(this).apply {
            text = "Reset age timer to today"
            isChecked = false
        }
        box.addView(input)
        box.addView(resetAgeCheck)

        AlertDialog.Builder(this)
            .setTitle("Edit Clipboard Item")
            .setView(box)
            .setPositiveButton("Save") { _, _ ->
                val text = input.text.toString()
                if (text.isNotBlank()) {
                    db.updateContent(item.id, text, resetAgeTimestamp = resetAgeCheck.isChecked)
                    Toast.makeText(this, "Clip updated", Toast.LENGTH_SHORT).show()
                    refreshList()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showCreateDialog() {
        val input = EditText(this).apply {
            hint = "Enter snippet or note to store…"
            minLines = 3
            maxLines = 8
        }
        AlertDialog.Builder(this)
            .setTitle("New Clipboard Clip")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                val text = input.text.toString()
                if (text.isNotBlank()) {
                    db.insertOrBump(text)
                    refreshList()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun confirmSelectiveClear(days: Int, count: Int) {
        if (count == 0) {
            Toast.makeText(this, "No unpinned items older than $days day(s)", Toast.LENGTH_SHORT).show()
            return
        }
        val note = if (prefs.protectPinnedOnClear) "Pinned clips are protected and will NOT be deleted."
        else "All clips older than $days day(s) will be removed."
        AlertDialog.Builder(this)
            .setTitle("Clear $days-Day Old Clips?")
            .setMessage("Remove $count item(s) older than $days day(s)?\n\n$note")
            .setPositiveButton("Clear $count Item(s)") { _, _ ->
                val removed = db.deleteOlderThanDays(days, prefs.protectPinnedOnClear)
                Toast.makeText(this, "Cleared $removed old item(s)", Toast.LENGTH_SHORT).show()
                refreshList()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun pillBtn(label: String, highlight: Boolean = false, onClick: () -> Unit): TextView = TextView(this).apply {
        text = label
        textSize = 11.5f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(if (highlight) theme.enterText else theme.textPrimary)
        setPadding(dp(9), dp(5), dp(9), dp(5))
        background = roundedBox(
            if (highlight) theme.accent else theme.chipBg,
            if (highlight) theme.accent else theme.chipBorder,
            10f
        )
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { marginStart = dp(5) }
        setOnClickListener { onClick() }
    }

    private fun roundedBox(fill: Int, stroke: Int, radiusDp: Float): GradientDrawable =
        GradientDrawable().apply {
            setColor(fill)
            cornerRadius = radiusDp * density
            setStroke((1f * density).toInt().coerceAtLeast(1), stroke)
        }

    private fun dp(v: Int): Int = (v * density).toInt()
}
