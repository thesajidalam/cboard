package com.sajidalam.cboard.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Local-only SharedPreferences wrapper for CBoard settings.
 * No data ever leaves the device.
 */
class PrefsManager(context: Context) {

    private val sp: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var themeId: String
        get() = sp.getString(KEY_THEME_ID, "luminous_obsidian") ?: "luminous_obsidian"
        set(value) = sp.edit().putString(KEY_THEME_ID, value).apply()

    var keyboardHeightPercent: Int
        get() = sp.getInt(KEY_HEIGHT_PCT, 100).coerceIn(80, 130)
        set(value) = sp.edit().putInt(KEY_HEIGHT_PCT, value.coerceIn(80, 130)).apply()

    var showNumberRow: Boolean
        get() = sp.getBoolean(KEY_NUMBER_ROW, true)
        set(value) = sp.edit().putBoolean(KEY_NUMBER_ROW, value).apply()

    var showKeyBorders: Boolean
        get() = sp.getBoolean(KEY_KEY_BORDERS, true)
        set(value) = sp.edit().putBoolean(KEY_KEY_BORDERS, value).apply()

    var hapticsEnabled: Boolean
        get() = sp.getBoolean(KEY_HAPTICS, true)
        set(value) = sp.edit().putBoolean(KEY_HAPTICS, value).apply()

    var hapticStrengthMs: Int
        get() = sp.getInt(KEY_HAPTIC_MS, 18).coerceIn(5, 45)
        set(value) = sp.edit().putInt(KEY_HAPTIC_MS, value.coerceIn(5, 45)).apply()

    var soundEnabled: Boolean
        get() = sp.getBoolean(KEY_SOUND, false)
        set(value) = sp.edit().putBoolean(KEY_SOUND, value).apply()

    var autoCapsEnabled: Boolean
        get() = sp.getBoolean(KEY_AUTO_CAPS, true)
        set(value) = sp.edit().putBoolean(KEY_AUTO_CAPS, value).apply()

    var doubleSpacePeriod: Boolean
        get() = sp.getBoolean(KEY_DOUBLE_SPACE, true)
        set(value) = sp.edit().putBoolean(KEY_DOUBLE_SPACE, value).apply()

    var autoCorrectEnabled: Boolean
        get() = sp.getBoolean(KEY_AUTO_CORRECT, true)
        set(value) = sp.edit().putBoolean(KEY_AUTO_CORRECT, value).apply()

    var glideTypingEnabled: Boolean
        get() = sp.getBoolean(KEY_GLIDE_TYPING, true)
        set(value) = sp.edit().putBoolean(KEY_GLIDE_TYPING, value).apply()

    var spacebarCursorEnabled: Boolean
        get() = sp.getBoolean(KEY_SPACE_CURSOR, true)
        set(value) = sp.edit().putBoolean(KEY_SPACE_CURSOR, value).apply()

    var showSuggestions: Boolean
        get() = sp.getBoolean(KEY_SUGGESTIONS, true)
        set(value) = sp.edit().putBoolean(KEY_SUGGESTIONS, value).apply()

    var inlineCalcChip: Boolean
        get() = sp.getBoolean(KEY_INLINE_CALC, true)
        set(value) = sp.edit().putBoolean(KEY_INLINE_CALC, value).apply()

    var incognitoMode: Boolean
        get() = sp.getBoolean(KEY_INCOGNITO, false)
        set(value) = sp.edit().putBoolean(KEY_INCOGNITO, value).apply()

    /** "off", "left", or "right" */
    var oneHandedMode: String
        get() = sp.getString(KEY_ONE_HANDED, "off") ?: "off"
        set(value) = sp.edit().putString(KEY_ONE_HANDED, value).apply()

    /** "qwerty", "azerty", or "qwertz" */
    var layoutType: String
        get() = sp.getString(KEY_LAYOUT, "qwerty") ?: "qwerty"
        set(value) = sp.edit().putString(KEY_LAYOUT, value).apply()

    var clipboardCaptureEnabled: Boolean
        get() = sp.getBoolean(KEY_CLIP_CAPTURE, true)
        set(value) = sp.edit().putBoolean(KEY_CLIP_CAPTURE, value).apply()

    var encryptClipboard: Boolean
        get() = sp.getBoolean(KEY_CLIP_ENCRYPT, true)
        set(value) = sp.edit().putBoolean(KEY_CLIP_ENCRYPT, value).apply()

    /** Disabled by default so clipboard stays truly unlimited until opted in. */
    var autoCleanEnabled: Boolean
        get() = sp.getBoolean(KEY_AUTO_CLEAN, false)
        set(value) = sp.edit().putBoolean(KEY_AUTO_CLEAN, value).apply()

    /** Selective retention window between 1 and 7 days. */
    var autoCleanDays: Int
        get() = sp.getInt(KEY_AUTO_CLEAN_DAYS, 7).coerceIn(1, 7)
        set(value) = sp.edit().putInt(KEY_AUTO_CLEAN_DAYS, value.coerceIn(1, 7)).apply()

    var protectPinnedOnClear: Boolean
        get() = sp.getBoolean(KEY_PROTECT_PINNED, true)
        set(value) = sp.edit().putBoolean(KEY_PROTECT_PINNED, value).apply()

    var recentEmojis: List<String>
        get() {
            val raw = sp.getString(KEY_RECENT_EMOJIS, "") ?: ""
            return if (raw.isBlank()) emptyList() else raw.split("|").filter { it.isNotBlank() }
        }
        set(value) {
            sp.edit().putString(KEY_RECENT_EMOJIS, value.take(24).joinToString("|")).apply()
        }

    fun recordRecentEmoji(emoji: String) {
        val current = recentEmojis.toMutableList()
        current.remove(emoji)
        current.add(0, emoji)
        recentEmojis = current.take(24)
    }

    companion object {
        private const val PREFS_NAME = "cboard_prefs"
        private const val KEY_THEME_ID = "theme_id"
        private const val KEY_HEIGHT_PCT = "height_pct"
        private const val KEY_NUMBER_ROW = "number_row"
        private const val KEY_KEY_BORDERS = "key_borders"
        private const val KEY_HAPTICS = "haptics"
        private const val KEY_HAPTIC_MS = "haptic_ms"
        private const val KEY_SOUND = "sound"
        private const val KEY_AUTO_CAPS = "auto_caps"
        private const val KEY_DOUBLE_SPACE = "double_space"
        private const val KEY_AUTO_CORRECT = "auto_correct"
        private const val KEY_GLIDE_TYPING = "glide_typing"
        private const val KEY_SPACE_CURSOR = "space_cursor"
        private const val KEY_SUGGESTIONS = "suggestions"
        private const val KEY_INLINE_CALC = "inline_calc"
        private const val KEY_INCOGNITO = "incognito"
        private const val KEY_ONE_HANDED = "one_handed"
        private const val KEY_LAYOUT = "layout"
        private const val KEY_CLIP_CAPTURE = "clip_capture"
        private const val KEY_CLIP_ENCRYPT = "clip_encrypt"
        private const val KEY_AUTO_CLEAN = "auto_clean"
        private const val KEY_AUTO_CLEAN_DAYS = "auto_clean_days"
        private const val KEY_PROTECT_PINNED = "protect_pinned"
        private const val KEY_RECENT_EMOJIS = "recent_emojis"
    }
}
