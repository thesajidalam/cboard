package com.sajidalam.cboard.data

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import com.sajidalam.cboard.theme.CBoardTheme

/**
 * Local-only SharedPreferences store for CBoard settings and custom theme values.
 */
class PrefsManager(context: Context) {

    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var themeId: String
        get() = sp.getString(KEY_THEME_ID, CBoardTheme.ID_COLOROS_GLASS) ?: CBoardTheme.ID_COLOROS_GLASS
        set(value) = sp.edit().putString(KEY_THEME_ID, value).apply()

    // --- Custom Theme Studio values ---
    var customBgColor: Int
        get() = sp.getInt(KEY_CUSTOM_BG, Color.parseColor("#0C1220"))
        set(value) = sp.edit().putInt(KEY_CUSTOM_BG, value).apply()

    var customKeyColor: Int
        get() = sp.getInt(KEY_CUSTOM_KEY, Color.parseColor("#212C44"))
        set(value) = sp.edit().putInt(KEY_CUSTOM_KEY, value).apply()

    var customTextColor: Int
        get() = sp.getInt(KEY_CUSTOM_TEXT, Color.parseColor("#F4F7FC"))
        set(value) = sp.edit().putInt(KEY_CUSTOM_TEXT, value).apply()

    var customAccentColor: Int
        get() = sp.getInt(KEY_CUSTOM_ACCENT, Color.parseColor("#6CA8FF"))
        set(value) = sp.edit().putInt(KEY_CUSTOM_ACCENT, value).apply()

    var customKeyAlphaPercent: Int
        get() = sp.getInt(KEY_CUSTOM_ALPHA, 90).coerceIn(35, 100)
        set(value) = sp.edit().putInt(KEY_CUSTOM_ALPHA, value.coerceIn(35, 100)).apply()

    var customKeyRadiusDp: Float
        get() = sp.getFloat(KEY_CUSTOM_RADIUS, 8.5f).coerceIn(3f, 14f)
        set(value) = sp.edit().putFloat(KEY_CUSTOM_RADIUS, value.coerceIn(3f, 14f)).apply()

    var customLightIntensity: Int
        get() = sp.getInt(KEY_CUSTOM_LIGHT, 78).coerceIn(0, 100)
        set(value) = sp.edit().putInt(KEY_CUSTOM_LIGHT, value.coerceIn(0, 100)).apply()

    // --- Appearance & Feel ---
    var keyboardHeightPercent: Int
        get() = sp.getInt(KEY_HEIGHT_PCT, 100).coerceIn(80, 130)
        set(value) = sp.edit().putInt(KEY_HEIGHT_PCT, value.coerceIn(80, 130)).apply()

    var keyTextScalePercent: Int
        get() = sp.getInt(KEY_KEY_TEXT_SCALE, 100).coerceIn(85, 125)
        set(value) = sp.edit().putInt(KEY_KEY_TEXT_SCALE, value.coerceIn(85, 125)).apply()

    var showNumberRow: Boolean
        get() = sp.getBoolean(KEY_NUMBER_ROW, true)
        set(value) = sp.edit().putBoolean(KEY_NUMBER_ROW, value).apply()

    var showKeyBorders: Boolean
        get() = sp.getBoolean(KEY_KEY_BORDERS, true)
        set(value) = sp.edit().putBoolean(KEY_KEY_BORDERS, value).apply()

    var animationsEnabled: Boolean
        get() = sp.getBoolean(KEY_ANIMATIONS, true)
        set(value) = sp.edit().putBoolean(KEY_ANIMATIONS, value).apply()

    var showKeyPopups: Boolean
        get() = sp.getBoolean(KEY_KEY_POPUPS, true)
        set(value) = sp.edit().putBoolean(KEY_KEY_POPUPS, value).apply()

    var longPressDelayMs: Int
        get() = sp.getInt(KEY_LONG_PRESS_MS, 320).coerceIn(220, 520)
        set(value) = sp.edit().putInt(KEY_LONG_PRESS_MS, value.coerceIn(220, 520)).apply()

    // --- Typing & Feedback ---
    var hapticsEnabled: Boolean
        get() = sp.getBoolean(KEY_HAPTICS, true)
        set(value) = sp.edit().putBoolean(KEY_HAPTICS, value).apply()

    var hapticStrengthMs: Int
        get() = sp.getInt(KEY_HAPTIC_MS, 16).coerceIn(5, 45)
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

    var emojiSuggestionsEnabled: Boolean
        get() = sp.getBoolean(KEY_EMOJI_SUGGEST, true)
        set(value) = sp.edit().putBoolean(KEY_EMOJI_SUGGEST, value).apply()

    var inlineCalcChip: Boolean
        get() = sp.getBoolean(KEY_INLINE_CALC, true)
        set(value) = sp.edit().putBoolean(KEY_INLINE_CALC, value).apply()

    var calcSaveHistory: Boolean
        get() = sp.getBoolean(KEY_CALC_HISTORY, true)
        set(value) = sp.edit().putBoolean(KEY_CALC_HISTORY, value).apply()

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

    /** Enabled language codes for quick globe cycling */
    var enabledLanguages: Set<String>
        get() = sp.getStringSet(KEY_LANGUAGES, setOf("en_US", "en_IN")) ?: setOf("en_US")
        set(value) = sp.edit().putStringSet(KEY_LANGUAGES, value.ifEmpty { setOf("en_US") }).apply()

    // --- Clipboard & Retention ---
    var clipboardCaptureEnabled: Boolean
        get() = sp.getBoolean(KEY_CLIP_CAPTURE, true)
        set(value) = sp.edit().putBoolean(KEY_CLIP_CAPTURE, value).apply()

    var encryptClipboard: Boolean
        get() = sp.getBoolean(KEY_CLIP_ENCRYPT, true)
        set(value) = sp.edit().putBoolean(KEY_CLIP_ENCRYPT, value).apply()

    /**
     * 0 = Never automatically delete (unlimited history).
     * 1..7 = Automatically delete unpinned entries older than N days.
     */
    var retentionDays: Int
        get() {
            if (!sp.contains(KEY_RETENTION_DAYS) && sp.getBoolean(KEY_AUTO_CLEAN, false)) {
                return sp.getInt(KEY_AUTO_CLEAN_DAYS, 7).coerceIn(1, 7)
            }
            return sp.getInt(KEY_RETENTION_DAYS, 0).coerceIn(0, 7)
        }
        set(value) {
            val clamped = value.coerceIn(0, 7)
            sp.edit()
                .putInt(KEY_RETENTION_DAYS, clamped)
                .putBoolean(KEY_AUTO_CLEAN, clamped > 0)
                .putInt(KEY_AUTO_CLEAN_DAYS, if (clamped > 0) clamped else 7)
                .apply()
        }

    var protectPinnedOnClear: Boolean
        get() = sp.getBoolean(KEY_PROTECT_PINNED, true)
        set(value) = sp.edit().putBoolean(KEY_PROTECT_PINNED, value).apply()

    var recentEmojis: List<String>
        get() = readList(KEY_RECENT_EMOJIS)
        set(value) = writeList(KEY_RECENT_EMOJIS, value.take(28))

    var favoriteEmojis: List<String>
        get() = readList(KEY_FAV_EMOJIS)
        set(value) = writeList(KEY_FAV_EMOJIS, value.take(36))

    fun recordRecentEmoji(emoji: String) {
        val list = recentEmojis.toMutableList()
        list.remove(emoji)
        list.add(0, emoji)
        recentEmojis = list.take(28)
    }

    fun toggleFavoriteEmoji(emoji: String): Boolean {
        val list = favoriteEmojis.toMutableList()
        val added = if (list.contains(emoji)) {
            list.remove(emoji)
            false
        } else {
            list.add(0, emoji)
            true
        }
        favoriteEmojis = list.take(36)
        return added
    }

    fun resetCustomTheme() {
        sp.edit()
            .remove(KEY_CUSTOM_BG)
            .remove(KEY_CUSTOM_KEY)
            .remove(KEY_CUSTOM_TEXT)
            .remove(KEY_CUSTOM_ACCENT)
            .remove(KEY_CUSTOM_ALPHA)
            .remove(KEY_CUSTOM_RADIUS)
            .remove(KEY_CUSTOM_LIGHT)
            .apply()
    }

    fun clearPersonalPreferences() {
        sp.edit().remove(KEY_RECENT_EMOJIS).remove(KEY_FAV_EMOJIS).apply()
    }

    private fun readList(key: String): List<String> {
        val raw = sp.getString(key, "") ?: ""
        return if (raw.isBlank()) emptyList() else raw.split("|").filter { it.isNotBlank() }
    }

    private fun writeList(key: String, list: List<String>) {
        sp.edit().putString(key, list.joinToString("|")).apply()
    }

    companion object {
        private const val PREFS_NAME = "cboard_prefs"
        private const val KEY_THEME_ID = "theme_id"
        private const val KEY_CUSTOM_BG = "custom_bg"
        private const val KEY_CUSTOM_KEY = "custom_key"
        private const val KEY_CUSTOM_TEXT = "custom_text"
        private const val KEY_CUSTOM_ACCENT = "custom_accent"
        private const val KEY_CUSTOM_ALPHA = "custom_alpha"
        private const val KEY_CUSTOM_RADIUS = "custom_radius"
        private const val KEY_CUSTOM_LIGHT = "custom_light"
        private const val KEY_HEIGHT_PCT = "height_pct"
        private const val KEY_KEY_TEXT_SCALE = "key_text_scale"
        private const val KEY_NUMBER_ROW = "number_row"
        private const val KEY_KEY_BORDERS = "key_borders"
        private const val KEY_ANIMATIONS = "animations"
        private const val KEY_KEY_POPUPS = "key_popups"
        private const val KEY_LONG_PRESS_MS = "long_press_ms"
        private const val KEY_HAPTICS = "haptics"
        private const val KEY_HAPTIC_MS = "haptic_ms"
        private const val KEY_SOUND = "sound"
        private const val KEY_AUTO_CAPS = "auto_caps"
        private const val KEY_DOUBLE_SPACE = "double_space"
        private const val KEY_AUTO_CORRECT = "auto_correct"
        private const val KEY_GLIDE_TYPING = "glide_typing"
        private const val KEY_SPACE_CURSOR = "space_cursor"
        private const val KEY_SUGGESTIONS = "suggestions"
        private const val KEY_EMOJI_SUGGEST = "emoji_suggestions"
        private const val KEY_INLINE_CALC = "inline_calc"
        private const val KEY_CALC_HISTORY = "calc_history"
        private const val KEY_INCOGNITO = "incognito"
        private const val KEY_ONE_HANDED = "one_handed"
        private const val KEY_LAYOUT = "layout"
        private const val KEY_LANGUAGES = "enabled_languages"
        private const val KEY_CLIP_CAPTURE = "clip_capture"
        private const val KEY_CLIP_ENCRYPT = "clip_encrypt"
        private const val KEY_RETENTION_DAYS = "retention_days"
        private const val KEY_AUTO_CLEAN = "auto_clean"
        private const val KEY_AUTO_CLEAN_DAYS = "auto_clean_days"
        private const val KEY_PROTECT_PINNED = "protect_pinned"
        private const val KEY_RECENT_EMOJIS = "recent_emojis"
        private const val KEY_FAV_EMOJIS = "fav_emojis"
    }
}
