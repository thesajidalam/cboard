package com.sajidalam.cboard.data

/**
 * Immutable snapshot of a clipboard entry.
 */
data class ClipboardItem(
    val id: Long,
    val content: String,
    val createdAt: Long,
    val updatedAt: Long,
    val pinned: Boolean,
    val encrypted: Boolean,
    val useCount: Int = 0
)

data class SnippetItem(
    val id: Long,
    val shortcut: String,
    val expansion: String
)

data class CalcHistoryItem(
    val id: Long,
    val expression: String,
    val result: String,
    val createdAt: Long
)

/**
 * Pure JVM helper for CBoard's retention rules (0 = Never, 1..7 days).
 */
object ClipboardRetentionPolicy {

    const val MILLIS_PER_DAY = 86_400_000L
    const val MIN_DAYS = 1
    const val MAX_DAYS = 7

    fun cutoffTimestamp(days: Int, nowMillis: Long = System.currentTimeMillis()): Long {
        val safeDays = days.coerceIn(MIN_DAYS, MAX_DAYS)
        return nowMillis - (safeDays * MILLIS_PER_DAY)
    }

    fun isEligibleForDeletion(
        item: ClipboardItem,
        olderThanDays: Int,
        protectPinned: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (olderThanDays <= 0) return false
        if (protectPinned && item.pinned) return false
        return item.createdAt <= cutoffTimestamp(olderThanDays, nowMillis)
    }

    fun filterEligibleForDeletion(
        items: List<ClipboardItem>,
        olderThanDays: Int,
        protectPinned: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): List<ClipboardItem> =
        items.filter { isEligibleForDeletion(it, olderThanDays, protectPinned, nowMillis) }

    fun labelForRetention(days: Int): String = when (days.coerceIn(0, MAX_DAYS)) {
        0 -> "Never auto-delete"
        1 -> "1 day"
        else -> "$days days"
    }

    fun formatRelativeAge(timestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val diff = (nowMillis - timestampMillis).coerceAtLeast(0L)
        val minutes = diff / 60_000L
        val hours = diff / 3_600_000L
        val days = diff / MILLIS_PER_DAY
        return when {
            minutes < 1 -> "Just now"
            minutes < 60 -> "${minutes}m ago"
            hours < 24 -> "${hours}h ago"
            days < 30 -> "${days}d ago"
            else -> "${days / 30}mo ago"
        }
    }

    fun sha256Hex(text: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(text.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) sb.append(String.format("%02x", b))
        return sb.toString()
    }
}
