package com.sajidalam.cboard.data

/**
 * Immutable snapshot of an unlimited clipboard entry.
 */
data class ClipboardItem(
    val id: Long,
    val content: String,
    val createdAt: Long,
    val updatedAt: Long,
    val pinned: Boolean,
    val encrypted: Boolean
)

/**
 * Pure JVM helper for CBoard's 1–7 day selective clipboard retention rules.
 * Kept Android-free so every boundary case is directly unit-tested.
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
        if (protectPinned && item.pinned) return false
        val cutoff = cutoffTimestamp(olderThanDays, nowMillis)
        return item.createdAt <= cutoff
    }

    fun filterEligibleForDeletion(
        items: List<ClipboardItem>,
        olderThanDays: Int,
        protectPinned: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): List<ClipboardItem> =
        items.filter { isEligibleForDeletion(it, olderThanDays, protectPinned, nowMillis) }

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
        for (b in digest) {
            sb.append(String.format("%02x", b))
        }
        return sb.toString()
    }
}
