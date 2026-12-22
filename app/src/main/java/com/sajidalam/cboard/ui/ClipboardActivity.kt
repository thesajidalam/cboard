package com.sajidalam.cboard.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.sajidalam.cboard.CBoardApp
import com.sajidalam.cboard.R
import com.sajidalam.cboard.data.ClipboardDatabase
import com.sajidalam.cboard.data.ClipboardItem
import com.sajidalam.cboard.data.ClipboardRetentionPolicy
import com.sajidalam.cboard.data.PrefsManager
import com.sajidalam.cboard.theme.CBoardTheme

/**
 * Full-screen Clipboard Studio with unlimited storage, search, frequent/recent sort,
 * full edit dialog, pin protection, selective 1-7d cleanup, and confirmed Clear All.
 */
class ClipboardActivity : AppCompatActivity() {

    private lateinit var prefs: PrefsManager
    private lateinit var db: ClipboardDatabase
    private lateinit var clipboardManager: ClipboardManager
    private lateinit var theme: CBoardTheme

    private lateinit var listContainer: LinearLayout
    private lateinit var summaryText: TextView
    private lateinit var clearButtonsRow: LinearLayout
    private lateinit var sortBtn: TextView
    private var query: String = ""
    private var selectedDays: Int = 3
    private var sortFrequent: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as CBoardApp
        prefs = app.prefs
        db = app.clipboardDb
        theme = CBoardTheme.active(prefs)
        clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        UiComponents.applySystemBars(this, theme)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(theme.appSurface)
            val p = UiComponents.dp(context, 16)
            setPadding(p, p, p, p)
        }

        // Header
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, UiComponents.dp(context, 10))
        }
        topBar.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER
            background = UiComponents.roundedBg(context, theme.appCard, theme.appCardBorder, 12f)
            layoutParams = LinearLayout.LayoutParams(UiComponents.dp(context, 40), UiComponents.dp(context, 40)).apply {
                marginEnd = UiComponents.dp(context, 10)
            }
            setOnClickListener { finish() }
            addView(UiComponents.icon(context, R.drawable.ic_back, theme.textPrimary, 20))
        })
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            addView(TextView(context).apply {
                text = "Clipboard Studio"
                textSize = 20f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(theme.textPrimary)
            })
            summaryText = TextView(context).apply {
                textSize = 11.5f
                setTextColor(theme.accent)
            }
            addView(summaryText)
        }
        topBar.addView(titleCol)
        sortBtn = TextView(this).apply {
            textSize = 11.5f
            setTextColor(theme.textPrimary)
            setPadding(UiComponents.dp(context, 10), UiComponents.dp(context, 6), UiComponents.dp(context, 10), UiComponents.dp(context, 6))
            background = UiComponents.roundedBg(context, theme.chipBg, theme.chipBorder, 10f)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = UiComponents.dp(context, 6)
            }
            setOnClickListener {
                sortFrequent = !sortFrequent
                refreshList()
            }
        }
        topBar.addView(sortBtn)
        topBar.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER
            background = UiComponents.roundedBg(context, theme.accent, theme.accent, 11f)
            layoutParams = LinearLayout.LayoutParams(UiComponents.dp(context, 38), UiComponents.dp(context, 36))
            setOnClickListener { showCreateDialog() }
            addView(UiComponents.icon(context, R.drawable.ic_plus, theme.enterText, 18))
        })
        root.addView(topBar)

        // Search box
        val searchWrap = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = UiComponents.roundedBg(context, theme.appCard, theme.appCardBorder, 13f)
            setPadding(UiComponents.dp(context, 12), UiComponents.dp(context, 2), UiComponents.dp(context, 12), UiComponents.dp(context, 2))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = UiComponents.dp(context, 10)
            }
            addView(UiComponents.icon(context, R.drawable.ic_search, theme.textSecondary, 18))
            addView(EditText(context).apply {
                hint = "Search saved clips…"
                setTextColor(theme.textPrimary)
                setHintTextColor(theme.textSecondary)
                textSize = 14f
                setBackgroundColor(Color.TRANSPARENT)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = UiComponents.dp(context, 8)
                }
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                        query = s?.toString() ?: ""
                        refreshList()
                    }
                    override fun afterTextChanged(s: Editable?) {}
                })
            })
        }
        root.addView(searchWrap)

        // Cleanup & retention card
        val clearCard = UiComponents.glassCard(this, theme, padDp = 12).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = UiComponents.dp(context, 12)
            }
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 0, 0, UiComponents.dp(context, 6))
                addView(TextView(context).apply {
                    text = "Delete entries older than selected days"
                    textSize = 12f
                    setTextColor(theme.textSecondary)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                addView(TextView(context).apply {
                    text = "Clear All"
                    textSize = 11.5f
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    setTextColor(Color.parseColor("#EF4444"))
                    setOnClickListener { confirmClearAll() }
                })
            })
        }
        clearButtonsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        clearCard.addView(clearButtonsRow)
        root.addView(clearCard)

        val scroll = ScrollView(this)
        listContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(listContainer)
        root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        setContentView(root)
        refreshList()

        // If launched directly to edit a clip from the keyboard drawer
        val editId = intent.getLongExtra(EXTRA_EDIT_CLIP_ID, -1L)
        if (editId > 0L) {
            db.getById(editId)?.let { showEditDialog(it) }
        }
    }

    private fun refreshList() {
        val total = db.totalCount()
        val pinned = db.pinnedCount()
        val kb = db.approxStorageBytes() / 1024.0
        summaryText.text = "$total saved · $pinned pinned · ${String.format("%.1f", kb)} KB"
        sortBtn.text = if (sortFrequent) "Frequent" else "Recent"

        clearButtonsRow.removeAllViews()
        for (d in 1..7) {
            val active = selectedDays == d
            clearButtonsRow.addView(TextView(this).apply {
                text = "${d}d"
                textSize = 11.5f
                gravity = Gravity.CENTER
                setTextColor(if (active) theme.enterText else theme.textPrimary)
                background = UiComponents.roundedBg(context, if (active) theme.accent else theme.appSurface, theme.chipBorder, 9f)
                setPadding(0, UiComponents.dp(context, 6), 0, UiComponents.dp(context, 6))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = UiComponents.dp(context, 4)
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
            setPadding(UiComponents.dp(context, 10), UiComponents.dp(context, 6), UiComponents.dp(context, 10), UiComponents.dp(context, 6))
            background = UiComponents.roundedBg(context, Color.parseColor("#DC2626"), Color.parseColor("#EF4444"), 9f)
            setOnClickListener { confirmSelectiveClear(selectedDays, eligible) }
        })

        listContainer.removeAllViews()
        val items = db.getAll(query, frequentFirst = sortFrequent)
        if (items.isEmpty()) {
            listContainer.addView(TextView(this).apply {
                text = if (query.isBlank()) "Clipboard is empty.\nCopy text in any app or tap + to add an entry."
                else "No entries match \"$query\""
                textSize = 13.5f
                setTextColor(theme.textSecondary)
                gravity = Gravity.CENTER
                setPadding(UiComponents.dp(context, 20), UiComponents.dp(context, 40), UiComponents.dp(context, 20), UiComponents.dp(context, 40))
            })
            return
        }

        items.forEach { item -> listContainer.addView(buildItemCard(item)) }
    }

    private fun buildItemCard(item: ClipboardItem): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        val p = UiComponents.dp(context, 12)
        setPadding(p, p, p, UiComponents.dp(context, 10))
        background = UiComponents.roundedBg(
            context,
            theme.appCard,
            if (item.pinned) theme.accent else theme.appCardBorder,
            14f,
            if (item.pinned) 1.2f else 0.85f
        )
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = UiComponents.dp(context, 8)
        }

        addView(TextView(context).apply {
            text = item.content
            textSize = 14f
            setTextColor(theme.textPrimary)
        })

        addView(LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, UiComponents.dp(context, 8), 0, 0)
            addView(TextView(context).apply {
                val pTag = if (item.pinned) "Pinned · " else ""
                val eTag = if (item.encrypted) "AES-256 · " else ""
                text = "$pTag$eTag${ClipboardRetentionPolicy.formatRelativeAge(item.createdAt)} · ${item.content.length} ch"
                textSize = 11f
                setTextColor(theme.textSecondary)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            addView(iconAction(R.drawable.ic_copy, false) {
                clipboardManager.setPrimaryClip(ClipData.newPlainText("CBoard", item.content))
                db.recordClipUse(item.id)
                Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
            })
            addView(iconAction(R.drawable.ic_pin, item.pinned) {
                db.setPinned(item.id, !item.pinned)
                refreshList()
            })
            addView(iconAction(R.drawable.ic_edit, false) { showEditDialog(item) })
            addView(iconAction(R.drawable.ic_delete, false) {
                db.deleteById(item.id)
                refreshList()
            })
        })
    }

    private fun iconAction(resId: Int, active: Boolean, onClick: () -> Unit): ImageView =
        ImageView(this).apply {
            setImageResource(resId)
            setColorFilter(if (active) theme.enterText else theme.textPrimary)
            val hp = UiComponents.dp(context, 7)
            val vp = UiComponents.dp(context, 6)
            setPadding(hp, vp, hp, vp)
            background = UiComponents.roundedBg(context, if (active) theme.accent else theme.chipBg, theme.chipBorder, 9f)
            layoutParams = LinearLayout.LayoutParams(UiComponents.dp(context, 32), UiComponents.dp(context, 30)).apply {
                marginStart = UiComponents.dp(context, 5)
            }
            setOnClickListener { onClick() }
        }

    private fun showEditDialog(item: ClipboardItem) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(UiComponents.dp(context, 20), UiComponents.dp(context, 12), UiComponents.dp(context, 20), UiComponents.dp(context, 4))
        }
        val input = EditText(this).apply {
            setText(item.content)
            minLines = 3
            maxLines = 8
        }
        val resetAgeCheck = CheckBox(this).apply {
            text = "Reset retention age timer to today"
            isChecked = false
        }
        box.addView(input)
        box.addView(resetAgeCheck)

        AlertDialog.Builder(this)
            .setTitle("Edit Clipboard Entry")
            .setView(box)
            .setPositiveButton("Save") { _, _ ->
                val text = input.text.toString()
                if (text.isNotBlank()) {
                    db.updateContent(item.id, text, resetAgeTimestamp = resetAgeCheck.isChecked)
                    Toast.makeText(this, "Entry updated", Toast.LENGTH_SHORT).show()
                    refreshList()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showCreateDialog() {
        val input = EditText(this).apply {
            hint = "Enter text or note…"
            minLines = 3
            maxLines = 8
        }
        AlertDialog.Builder(this)
            .setTitle("New Clipboard Entry")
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
            Toast.makeText(this, "Nothing older than $days day(s)", Toast.LENGTH_SHORT).show()
            return
        }
        val note = if (prefs.protectPinnedOnClear) "Pinned entries will be kept safe."
        else "Pinned entries will also be deleted."
        AlertDialog.Builder(this)
            .setTitle("Clear Entries Older Than $days Day(s)?")
            .setMessage("Remove $count entry(s)?\n\n$note")
            .setPositiveButton("Clear $count") { _, _ ->
                val removed = db.deleteOlderThanDays(days, prefs.protectPinnedOnClear)
                Toast.makeText(this, "Cleared $removed entry(s)", Toast.LENGTH_SHORT).show()
                refreshList()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun confirmClearAll() {
        val note = if (prefs.protectPinnedOnClear) "Pinned entries will remain safe."
        else "ALL clipboard entries including pinned ones will be deleted."
        AlertDialog.Builder(this)
            .setTitle("Clear All Clipboard Entries?")
            .setMessage(note)
            .setPositiveButton("Clear All") { _, _ ->
                val removed = db.clearAll(prefs.protectPinnedOnClear)
                Toast.makeText(this, "Cleared $removed entry(s)", Toast.LENGTH_SHORT).show()
                refreshList()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    companion object {
        const val EXTRA_EDIT_CLIP_ID = "edit_clip_id"
    }
}
