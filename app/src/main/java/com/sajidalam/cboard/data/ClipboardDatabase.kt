package com.sajidalam.cboard.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Local SQLite database powering CBoard's **Unlimited Clipboard**.
 *
 * Features:
 * - No artificial item limit (indexed for fast search & chronological sorting).
 * - Deduplication via SHA-256 content hash (safe even when encrypted with random GCM IV).
 * - Full in-place Edit support (preserves original createdAt or refreshes updatedAt).
 * - Pin / Unpin protection.
 * - Selective cleanup by age: 1 to 7 days old only (plus Clear All Unpinned).
 * - Optional AES-256-GCM encryption at rest via Android Keystore.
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
                $COL_ENCRYPTED INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_clips_created ON $TABLE_CLIPS($COL_CREATED_AT DESC)")
        db.execSQL("CREATE INDEX idx_clips_pinned ON $TABLE_CLIPS($COL_PINNED DESC, $COL_UPDATED_AT DESC)")
        db.execSQL("CREATE INDEX idx_clips_hash ON $TABLE_CLIPS($COL_HASH)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Non-destructive migration strategy for future schema versions
    }

    /** Inserts a new clip or bumps an existing duplicate to the top. */
    fun insertOrBump(rawText: String, nowMillis: Long = System.currentTimeMillis()): Long {
        val text = rawText.trimEnd('\u0000')
        if (text.isBlank()) return -1L
        val hash = ClipboardRetentionPolicy.sha256Hex(text)
        val db = writableDatabase

        db.query(
            TABLE_CLIPS,
            arrayOf(COL_ID),
            "$COL_HASH = ?",
            arrayOf(hash),
            null,
            null,
            null,
            "1"
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                val id = cursor.getLong(0)
                val values = ContentValues().apply {
                    put(COL_UPDATED_AT, nowMillis)
                }
                db.update(TABLE_CLIPS, values, "$COL_ID = ?", arrayOf(id.toString()))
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
        }
        return db.insert(TABLE_CLIPS, null, values)
    }

    /** Updates an existing clipboard entry's content (Edit option). */
    fun updateContent(
        id: Long,
        newText: String,
        resetAgeTimestamp: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (newText.isBlank()) return false
        val shouldEncrypt = prefs.encryptClipboard
        val stored = if (shouldEncrypt) CryptoVault.encrypt(newText) else newText
        val values = ContentValues().apply {
            put(COL_CONTENT, stored)
            put(COL_HASH, ClipboardRetentionPolicy.sha256Hex(newText))
            put(COL_UPDATED_AT, nowMillis)
            put(COL_ENCRYPTED, if (shouldEncrypt && stored != newText) 1 else 0)
            if (resetAgeTimestamp) {
                put(COL_CREATED_AT, nowMillis)
            }
        }
        return writableDatabase.update(TABLE_CLIPS, values, "$COL_ID = ?", arrayOf(id.toString())) > 0
    }

    fun setPinned(id: Long, pinned: Boolean): Boolean {
        val values = ContentValues().apply {
            put(COL_PINNED, if (pinned) 1 else 0)
        }
        return writableDatabase.update(TABLE_CLIPS, values, "$COL_ID = ?", arrayOf(id.toString())) > 0
    }

    fun deleteById(id: Long): Boolean =
        writableDatabase.delete(TABLE_CLIPS, "$COL_ID = ?", arrayOf(id.toString())) > 0

    /** Returns all clips (unlimited!), pinned first, newest updated first. */
    fun getAll(searchQuery: String = ""): List<ClipboardItem> {
        val list = ArrayList<ClipboardItem>()
        readableDatabase.query(
            TABLE_CLIPS,
            null,
            null,
            null,
            null,
            null,
            "$COL_PINNED DESC, $COL_UPDATED_AT DESC"
        ).use { cursor ->
            val q = searchQuery.trim().lowercase()
            while (cursor.moveToNext()) {
                val item = cursor.toClipboardItem()
                if (q.isEmpty() || item.content.lowercase().contains(q)) {
                    list.add(item)
                }
            }
        }
        return list
    }

    fun getRecent(limit: Int = 50): List<ClipboardItem> {
        val list = ArrayList<ClipboardItem>()
        readableDatabase.query(
            TABLE_CLIPS,
            null,
            null,
            null,
            null,
            null,
            "$COL_PINNED DESC, $COL_UPDATED_AT DESC",
            limit.toString()
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(cursor.toClipboardItem())
            }
        }
        return list
    }

    fun totalCount(): Int {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM $TABLE_CLIPS", null).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
    }

    fun pinnedCount(): Int {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM $TABLE_CLIPS WHERE $COL_PINNED = 1", null)
            .use { cursor ->
                return if (cursor.moveToFirst()) cursor.getInt(0) else 0
            }
    }

    /** Counts items eligible for the 1–7 day selective clear preview. */
    fun countOlderThanDays(
        days: Int,
        protectPinned: Boolean = true,
        nowMillis: Long = System.currentTimeMillis()
    ): Int {
        val cutoff = ClipboardRetentionPolicy.cutoffTimestamp(days, nowMillis)
        val where = if (protectPinned) "$COL_CREATED_AT <= ? AND $COL_PINNED = 0" else "$COL_CREATED_AT <= ?"
        readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM $TABLE_CLIPS WHERE $where",
            arrayOf(cutoff.toString())
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
    }

    /** Deletes clipboard entries older than [days] (clamped 1..7). */
    fun deleteOlderThanDays(
        days: Int,
        protectPinned: Boolean = true,
        nowMillis: Long = System.currentTimeMillis()
    ): Int {
        val cutoff = ClipboardRetentionPolicy.cutoffTimestamp(days, nowMillis)
        val where = if (protectPinned) "$COL_CREATED_AT <= ? AND $COL_PINNED = 0" else "$COL_CREATED_AT <= ?"
        return writableDatabase.delete(TABLE_CLIPS, where, arrayOf(cutoff.toString()))
    }

    /** Clears all unpinned entries (or all entries if [protectPinned] is false). */
    fun clearAll(protectPinned: Boolean = true): Int {
        return if (protectPinned) {
            writableDatabase.delete(TABLE_CLIPS, "$COL_PINNED = 0", null)
        } else {
            writableDatabase.delete(TABLE_CLIPS, null, null)
        }
    }

    private fun Cursor.toClipboardItem(): ClipboardItem {
        val id = getLong(getColumnIndexOrThrow(COL_ID))
        val raw = getString(getColumnIndexOrThrow(COL_CONTENT))
        val created = getLong(getColumnIndexOrThrow(COL_CREATED_AT))
        val updated = getLong(getColumnIndexOrThrow(COL_UPDATED_AT))
        val pinned = getInt(getColumnIndexOrThrow(COL_PINNED)) == 1
        val encrypted = getInt(getColumnIndexOrThrow(COL_ENCRYPTED)) == 1
        val content = if (encrypted) CryptoVault.decrypt(raw) else raw
        return ClipboardItem(
            id = id,
            content = content,
            createdAt = created,
            updatedAt = updated,
            pinned = pinned,
            encrypted = encrypted
        )
    }

    companion object {
        private const val DB_NAME = "cboard_clipboard_unlimited.db"
        private const val DB_VERSION = 1
        private const val TABLE_CLIPS = "clips"
        private const val COL_ID = "id"
        private const val COL_CONTENT = "content"
        private const val COL_HASH = "content_hash"
        private const val COL_CREATED_AT = "created_at"
        private const val COL_UPDATED_AT = "updated_at"
        private const val COL_PINNED = "pinned"
        private const val COL_ENCRYPTED = "encrypted"

        @Volatile
        private var instance: ClipboardDatabase? = null

        fun getInstance(context: Context, prefs: PrefsManager): ClipboardDatabase {
            return instance ?: synchronized(this) {
                instance ?: ClipboardDatabase(context, prefs).also { instance = it }
            }
        }
    }
}
