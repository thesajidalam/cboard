package com.sajidalam.cboard

import com.sajidalam.cboard.data.ClipboardItem
import com.sajidalam.cboard.data.ClipboardRetentionPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipboardRetentionPolicyTest {

    private val now = 1_766_000_000_000L
    private val day = ClipboardRetentionPolicy.MILLIS_PER_DAY

    private fun clip(id: Long, ageDays: Double, pinned: Boolean = false) = ClipboardItem(
        id = id,
        content = "clip-$id",
        createdAt = now - (ageDays * day).toLong(),
        updatedAt = now - (ageDays * day).toLong(),
        pinned = pinned,
        encrypted = false
    )

    @Test
    fun filtersExactDayWindowAndProtectsPinned() {
        val items = listOf(
            clip(1, 0.5),
            clip(2, 1.5),
            clip(3, 3.0),
            clip(4, 5.2),
            clip(5, 8.0),
            clip(6, 9.0, pinned = true)
        )

        val olderThan1 = ClipboardRetentionPolicy.filterEligibleForDeletion(items, 1, true, now)
        assertEquals(listOf(2L, 3L, 4L, 5L), olderThan1.map { it.id })

        val olderThan3 = ClipboardRetentionPolicy.filterEligibleForDeletion(items, 3, true, now)
        assertEquals(listOf(3L, 4L, 5L), olderThan3.map { it.id })

        val olderThan7 = ClipboardRetentionPolicy.filterEligibleForDeletion(items, 7, true, now)
        assertEquals(listOf(5L), olderThan7.map { it.id })

        val olderThan7Unprotected = ClipboardRetentionPolicy.filterEligibleForDeletion(items, 7, false, now)
        assertEquals(listOf(5L, 6L), olderThan7Unprotected.map { it.id })
    }

    @Test
    fun clampsDayThresholdBetweenOneAndSeven() {
        assertEquals(
            ClipboardRetentionPolicy.cutoffTimestamp(1, now),
            ClipboardRetentionPolicy.cutoffTimestamp(0, now)
        )
        assertEquals(
            ClipboardRetentionPolicy.cutoffTimestamp(7, now),
            ClipboardRetentionPolicy.cutoffTimestamp(30, now)
        )
    }

    @Test
    fun formatsRelativeAgeProperly() {
        assertEquals("Just now", ClipboardRetentionPolicy.formatRelativeAge(now - 20_000L, now))
        assertEquals("15m ago", ClipboardRetentionPolicy.formatRelativeAge(now - 15 * 60_000L, now))
        assertEquals("4h ago", ClipboardRetentionPolicy.formatRelativeAge(now - 4 * 3_600_000L, now))
        assertEquals("3d ago", ClipboardRetentionPolicy.formatRelativeAge(now - 3 * day, now))
    }

    @Test
    fun sha256IsDeterministicAndSensitive() {
        val h1 = ClipboardRetentionPolicy.sha256Hex("hello world")
        val h2 = ClipboardRetentionPolicy.sha256Hex("hello world")
        val h3 = ClipboardRetentionPolicy.sha256Hex("hello World")
        assertEquals(h1, h2)
        assertEquals(64, h1.length)
        assertFalse(h1 == h3)
        assertTrue(h1.all { it in '0'..'9' || it in 'a'..'f' })
    }

    @Test
    fun neverAutoDeleteWhenZeroAndLabels() {
        val items = listOf(clip(1, 30.0), clip(2, 120.0))
        val eligible = ClipboardRetentionPolicy.filterEligibleForDeletion(items, 0, true, now)
        assertTrue(eligible.isEmpty())
        assertEquals("Never auto-delete", ClipboardRetentionPolicy.labelForRetention(0))
        assertEquals("1 day", ClipboardRetentionPolicy.labelForRetention(1))
        assertEquals("7 days", ClipboardRetentionPolicy.labelForRetention(7))
    }
}
