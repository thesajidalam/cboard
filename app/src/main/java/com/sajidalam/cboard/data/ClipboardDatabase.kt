package com.sajidalam.cboard.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Local SQLite database powering:
 * - Unlimited Clipboard (with edit, pin, usage count, search, encryption, 1–7d clear)
 * - Quick Text Snippets & Custom Shortcuts
 * - Persistent Calculator History
 * - Personal Dictionary Words
 */
class ClipboardDatabase private constructor(
    context: Context,
    private val prefs: PrefsManager
) : SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_CLIPS (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_CONTENT TEXT NOT NULL,
                $COL_HASH TEXT NOT NULL,
                $COL_CREATED_AT INTEGER NOT NULL,
                $COL_UPDATED_AT INTEGER NOT NULL,
                $COL_PINNED INTEGER NOT NULL DEFAULT 0,
                $COL_ENCRYPTED INTEGER NOT NULL DEFAULT 0,
                $COL_USE_COUNT INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_clips_created ON $TABLE_CLIPS($COL_CREATED_AT DESC)")
        db.execSQL("CREATE INDEX idx_clips_pinned ON $TABLE_CLIPS($COL_PINNED DESC, $COL_UPDATED_AT DESC)")
        db.execSQL("CREATE INDEX idx_clips_hash ON $TABLE_CLIPS($COL_HASH)")

        createExtraTables(db)
        seedDefaultSnippets(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            try {
                db.execSQL("ALTER TABLE $TABLE_CLIPS ADD COLUMN $COL_USE_COUNT INTEGER NOT NULL DEFAULT 0")
            } catch (_: Throwable) {
            }
            createExtraTables(db)
            seedDefaultSnippets(db)
        }
    }

    private fun createExtraTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_SNIPPETS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                shortcut TEXT NOT NULL UNIQUE,
                expansion TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_CALC_HISTORY (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                expression TEXT NOT NULL,
                result TEXT NOT NULL,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_USER_DICT (
                word TEXT PRIMARY KEY,
                frequency INTEGER NOT NULL DEFAULT 1
            )
            """.trimIndent()
        )
    }

    private fun seedDefaultSnippets(db: SQLiteDatabase) {
        val defaults = listOf(
            "addr" to "Add your home or office address in Settings → Snippets",
            "omw" to "On my way!",
            "ty" to "Thank you so much!",
            "brb" to "Be right back in a few minutes."
        )
        for ((k, v) in defaults) {
            val cv = ContentValues().apply {
                put("shortcut", k)
                put("expansion", v)
            }
            db.insertWithOnConflict(TABLE_SNIPPETS, null, cv, SQLiteDatabase.CONFLICT_IGNORE)
        }
    }

    // --- Unlimited Clipboard ---

    fun insertOrBump(rawText: String, nowMillis: Long = System.currentTimeMillis()): Long {
        val text = rawText.trimEnd('\u0000')
        if (text.isBlank()) return -1L
        return try {
            val hash = ClipboardRetentionPolicy.sha256Hex(text)
            val db = writableDatabase
            db.query(TABLE_CLIPS, arrayOf(COL_ID), "$COL_HASH = ?", arrayOf(hash), null, null, null, "1")
                .use { cursor ->
                    if (cursor.moveToFirst()) {
                        val id = cursor.getLong(0)
                        db.update(
                            TABLE_CLIPS,
                            ContentValues().apply { put(COL_UPDATED_AT, nowMillis) },
                            "$COL_ID = ?",
                            arrayOf(id.toString())
                        )
                        return id
                    }
                }
            val shouldEncrypt = prefs.encryptClipboard
            val stored = if (shouldEncrypt) CryptoVault.encrypt(text) else text
            val values = ContentValues().apply {
                put(COL_CONTENT, stored)
                put(COL_HASH, hash)
                put(COL_CREATED_AT, nowMillis)
                put(COL_UPDATED_AT, nowMillis)
                put(COL_PINNED, 0)
                put(COL_ENCRYPTED, if (shouldEncrypt && stored != text) 1 else 0)
                put(COL_USE_COUNT, 0)
            }
            db.insert(TABLE_CLIPS, null, values)
        } catch (_: Throwable) {
            -1L
        }
    }

    fun recordClipUse(id: Long) {
        try {
            writableDatabase.execSQL(
                "UPDATE $TABLE_CLIPS SET $COL_USE_COUNT = $COL_USE_COUNT + 1 WHERE $COL_ID = ?",
                arrayOf(id)
            )
        } catch (_: Throwable) {
        }
    }

    fun updateContent(
        id: Long,
        newText: String,
        resetAgeTimestamp: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (newText.isBlank()) return false
        return try {
            val shouldEncrypt = prefs.encryptClipboard
            val stored = if (shouldEncrypt) CryptoVault.encrypt(newText) else newText
            val values = ContentValues().apply {
                put(COL_CONTENT, stored)
                put(COL_HASH, ClipboardRetentionPolicy.sha256Hex(newText))
                put(COL_UPDATED_AT, nowMillis)
                put(COL_ENCRYPTED, if (shouldEncrypt && stored != newText) 1 else 0)
                if (resetAgeTimestamp) put(COL_CREATED_AT, nowMillis)
            }
            writableDatabase.update(TABLE_CLIPS, values, "$COL_ID = ?", arrayOf(id.toString())) > 0
        } catch (_: Throwable) {
            false
        }
    }

    fun setPinned(id: Long, pinned: Boolean): Boolean = try {
        writableDatabase.update(
            TABLE_CLIPS,
            ContentValues().apply { put(COL_PINNED, if (pinned) 1 else 0) },
            "$COL_ID = ?",
            arrayOf(id.toString())
        ) > 0
    } catch (_: Throwable) {
        false
    }

    fun deleteById(id: Long): Boolean = try {
        writableDatabase.delete(TABLE_CLIPS, "$COL_ID = ?", arrayOf(id.toString())) > 0
    } catch (_: Throwable) {
        false
    }

    fun getById(id: Long): ClipboardItem? = try {
        readableDatabase.query(TABLE_CLIPS, null, "$COL_ID = ?", arrayOf(id.toString()), null, null, null, "1")
            .use { c -> if (c.moveToFirst()) c.toClipboardItem() else null }
    } catch (_: Throwable) {
        null
    }

    fun getAll(searchQuery: String = "", frequentFirst: Boolean = false): List<ClipboardItem> {
        val list = ArrayList<ClipboardItem>()
        val orderBy = if (frequentFirst) "$COL_PINNED DESC, $COL_USE_COUNT DESC, $COL_UPDATED_AT DESC"
        else "$COL_PINNED DESC, $COL_UPDATED_AT DESC"
        try {
            readableDatabase.query(TABLE_CLIPS, null, null, null, null, null, orderBy).use { cursor ->
                val q = searchQuery.trim().lowercase()
                while (cursor.moveToNext()) {
                    val item = cursor.toClipboardItem()
                    if (q.isEmpty() || item.content.lowercase().contains(q)) {
                        list.add(item)
                    }
                }
            }
        } catch (_: Throwable) {
        }
        return list
    }

    fun getRecent(limit: Int = 60): List<ClipboardItem> = getAll().take(limit)

    fun totalCount(): Int = countTable(TABLE_CLIPS)

    fun pinnedCount(): Int = try {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM $TABLE_CLIPS WHERE $COL_PINNED = 1", null)
            .use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
    } catch (_: Throwable) {
        0
    }

    fun countOlderThanDays(days: Int, protectPinned: Boolean = true, nowMillis: Long = System.currentTimeMillis()): Int {
        if (days <= 0) return 0
        return try {
            val cutoff = ClipboardRetentionPolicy.cutoffTimestamp(days, nowMillis)
            val where = if (protectPinned) "$COL_CREATED_AT <= ? AND $COL_PINNED = 0" else "$COL_CREATED_AT <= ?"
            readableDatabase.rawQuery("SELECT COUNT(*) FROM $TABLE_CLIPS WHERE $where", arrayOf(cutoff.toString()))
                .use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
        } catch (_: Throwable) {
            0
        }
    }

    fun deleteOlderThanDays(days: Int, protectPinned: Boolean = true, nowMillis: Long = System.currentTimeMillis()): Int {
        if (days <= 0) return 0
        return try {
            val cutoff = ClipboardRetentionPolicy.cutoffTimestamp(days, nowMillis)
            val where = if (protectPinned) "$COL_CREATED_AT <= ? AND $COL_PINNED = 0" else "$COL_CREATED_AT <= ?"
            writableDatabase.delete(TABLE_CLIPS, where, arrayOf(cutoff.toString()))
        } catch (_: Throwable) {
            0
        }
    }

    fun clearAll(protectPinned: Boolean = true): Int = try {
        if (protectPinned) writableDatabase.delete(TABLE_CLIPS, "$COL_PINNED = 0", null)
        else writableDatabase.delete(TABLE_CLIPS, null, null)
    } catch (_: Throwable) {
        0
    }

    fun approxStorageBytes(): Long = try {
        var total = 0L
        readableDatabase.rawQuery("SELECT SUM(LENGTH($COL_CONTENT)) FROM $TABLE_CLIPS", null).use { c ->
            if (c.moveToFirst() && !c.isNull(0)) total = c.getLong(0)
        }
        total
    } catch (_: Throwable) {
        0L
    }

    // --- Quick Snippets / Custom Shortcuts ---

    fun getSnippets(): List<SnippetItem> {
        val list = ArrayList<SnippetItem>()
        try {
            readableDatabase.query(TABLE_SNIPPETS, null, null, null, null, null, "shortcut ASC").use { c ->
                while (c.moveToNext()) {
                    list.add(SnippetItem(c.getLong(0), c.getString(1), c.getString(2)))
                }
            }
        } catch (_: Throwable) {
        }
        return list
    }

    fun findSnippetByShortcut(shortcut: String): String? = try {
        val key = shortcut.trim().lowercase()
        readableDatabase.query(TABLE_SNIPPETS, arrayOf("expansion"), "LOWER(shortcut) = ?", arrayOf(key), null, null, null, "1")
            .use { c -> if (c.moveToFirst()) c.getString(0) else null }
    } catch (_: Throwable) {
        null
    }

    fun upsertSnippet(shortcut: String, expansion: String): Boolean {
        val k = shortcut.trim().lowercase().replace(" ", "")
        if (k.isEmpty() || expansion.isBlank()) return false
        return try {
            val cv = ContentValues().apply {
                put("shortcut", k)
                put("expansion", expansion.trim())
            }
            writableDatabase.insertWithOnConflict(TABLE_SNIPPETS, null, cv, SQLiteDatabase.CONFLICT_REPLACE) >= 0
        } catch (_: Throwable) {
            false
        }
    }

    fun deleteSnippet(id: Long): Boolean = try {
        writableDatabase.delete(TABLE_SNIPPETS, "id = ?", arrayOf(id.toString())) > 0
    } catch (_: Throwable) {
        false
    }

    // --- Calculator History ---

    fun addCalcHistory(expression: String, result: String, nowMillis: Long = System.currentTimeMillis()) {
        if (expression.isBlank() || result.isBlank()) return
        try {
            val db = writableDatabase
            val cv = ContentValues().apply {
                put("expression", expression.trim())
                put("result", result.trim())
                put("created_at", nowMillis)
            }
            db.insert(TABLE_CALC_HISTORY, null, cv)
            db.execSQL(
                "DELETE FROM $TABLE_CALC_HISTORY WHERE id NOT IN (SELECT id FROM $TABLE_CALC_HISTORY ORDER BY created_at DESC LIMIT 100)"
            )
        } catch (_: Throwable) {
        }
    }

    fun getCalcHistory(limit: Int = 50): List<CalcHistoryItem> {
        val list = ArrayList<CalcHistoryItem>()
        try {
            readableDatabase.query(TABLE_CALC_HISTORY, null, null, null, null, null, "created_at DESC", limit.toString())
                .use { c ->
                    while (c.moveToNext()) {
                        list.add(CalcHistoryItem(c.getLong(0), c.getString(1), c.getString(2), c.getLong(3)))
                    }
                }
        } catch (_: Throwable) {
        }
        return list
    }

    fun clearCalcHistory() {
        try {
            writableDatabase.delete(TABLE_CALC_HISTORY, null, null)
        } catch (_: Throwable) {
        }
    }

    // --- Personal Dictionary ---

    fun getUserDictionaryMap(): MutableMap<String, Int> {
        val map = HashMap<String, Int>()
        try {
            readableDatabase.query(TABLE_USER_DICT, null, null, null, null, null, "frequency DESC").use { c ->
                while (c.moveToNext()) {
                    map[c.getString(0)] = c.getInt(1)
                }
            }
        } catch (_: Throwable) {
        }
        return map
    }

    fun upsertDictionaryWord(word: String, increment: Boolean = true) {
        val clean = word.trim().lowercase()
        if (clean.length < 2 || clean.length > 32) return
        try {
            val db = writableDatabase
            db.query(TABLE_USER_DICT, arrayOf("frequency"), "word = ?", arrayOf(clean), null, null, null, "1").use { c ->
                if (c.moveToFirst()) {
                    val next = if (increment) c.getInt(0) + 1 else c.getInt(0)
                    db.update(TABLE_USER_DICT, ContentValues().apply { put("frequency", next) }, "word = ?", arrayOf(clean))
                    return
                }
            }
            db.insert(TABLE_USER_DICT, null, ContentValues().apply {
                put("word", clean)
                put("frequency", 1)
            })
        } catch (_: Throwable) {
        }
    }

    fun deleteDictionaryWord(word: String): Boolean = try {
        writableDatabase.delete(TABLE_USER_DICT, "word = ?", arrayOf(word.trim().lowercase())) > 0
    } catch (_: Throwable) {
        false
    }

    fun clearAllPersonalData() {
        try {
            val db = writableDatabase
            db.delete(TABLE_CLIPS, null, null)
            db.delete(TABLE_CALC_HISTORY, null, null)
            db.delete(TABLE_USER_DICT, null, null)
        } catch (_: Throwable) {
        }
    }

    private fun countTable(table: String): Int = try {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM $table", null).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
        }
    } catch (_: Throwable) {
        0
    }

    private fun Cursor.toClipboardItem(): ClipboardItem {
        val id = getLong(getColumnIndexOrThrow(COL_ID))
        val raw = getString(getColumnIndexOrThrow(COL_CONTENT))
        val created = getLong(getColumnIndexOrThrow(COL_CREATED_AT))
        val updated = getLong(getColumnIndexOrThrow(COL_UPDATED_AT))
        val pinned = getInt(getColumnIndexOrThrow(COL_PINNED)) == 1
        val encrypted = getInt(getColumnIndexOrThrow(COL_ENCRYPTED)) == 1
        val useIdx = getColumnIndex(COL_USE_COUNT)
        val useCount = if (useIdx >= 0) getInt(useIdx) else 0
        val content = if (encrypted) CryptoVault.decrypt(raw) else raw
        return ClipboardItem(id, content, created, updated, pinned, encrypted, useCount)
    }

    companion object {
        private const val DB_NAME = "cboard_clipboard_unlimited.db"
        private const val DB_VERSION = 2
        private const val TABLE_CLIPS = "clips"
        private const val TABLE_SNIPPETS = "snippets"
        private const val TABLE_CALC_HISTORY = "calc_history"
        private const val TABLE_USER_DICT = "user_dictionary"
        private const val COL_ID = "id"
        private const val COL_CONTENT = "content"
        private const val COL_HASH = "content_hash"
        private const val COL_CREATED_AT = "created_at"
        private const val COL_UPDATED_AT = "updated_at"
        private const val COL_PINNED = "pinned"
        private const val COL_ENCRYPTED = "encrypted"
        private const val COL_USE_COUNT = "use_count"

        @Volatile
        private var instance: ClipboardDatabase? = null

        fun getInstance(context: Context, prefs: PrefsManager): ClipboardDatabase {
            return instance ?: synchronized(this) {
                instance ?: ClipboardDatabase(context.applicationContext, prefs).also { instance = it }
            }
        }
    }
}
