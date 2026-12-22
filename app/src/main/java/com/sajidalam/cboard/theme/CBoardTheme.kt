package com.sajidalam.cboard.theme

import android.graphics.Color
import com.sajidalam.cboard.data.PrefsManager
import kotlin.math.roundToInt

/**
 * Multi-layer Liquid Glass theme tokens for CBoard.
 * Every theme defines backdrop gradients, ambient lighting lenses,
 * frosted keycap surfaces, specular rim highlights, bevel shadows,
 * elevation, typography contrast, and geometry.
 */
data class CBoardTheme(
    val id: String,
    val name: String,
    val subtitle: String,
    val isLight: Boolean,
    val bgTop: Int,
    val bgBottom: Int,
    val ambientA: Int,
    val ambientB: Int,
    val stripBg: Int,
    val stripBorder: Int,
    val keyTop: Int,
    val keyBottom: Int,
    val keyBorder: Int,
    val keyHighlight: Int,
    val keyBevel: Int,
    val keyPressedTop: Int,
    val keyPressedBottom: Int,
    val keyShadow: Int,
    val fnKeyTop: Int,
    val fnKeyBottom: Int,
    val fnKeyBorder: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val accent: Int,
    val accentSecondary: Int,
    val enterStart: Int,
    val enterEnd: Int,
    val enterText: Int,
    val chipBg: Int,
    val chipBorder: Int,
    val keyRadiusDp: Float = 8.5f,
    val lightIntensity: Float = 0.72f,
    val glassAlpha: Float = 1.0f,
    val appSurface: Int = bgTop,
    val appCard: Int = stripBg,
    val appCardBorder: Int = stripBorder
) {
    companion object {
        const val ID_COLOROS_GLASS = "coloros_17_glass"
        const val ID_IOS_MINIMAL = "ios_minimal"
        const val ID_AMOLED = "midnight_amoled"
        const val ID_OCEAN = "ocean_glass"
        const val ID_FROSTED = "frosted_glass"
        const val ID_MINIMAL_LIGHT = "minimal_light"
        const val ID_CUSTOM = "custom"

        val PRESETS: List<CBoardTheme> = listOf(
            CBoardTheme(
                id = ID_COLOROS_GLASS,
                name = "ColorOS 17 Luminous Glass",
                subtitle = "Liquid blue-violet glass with soft specular refraction",
                isLight = false,
                bgTop = Color.parseColor("#0D1220"),
                bgBottom = Color.parseColor("#080B14"),
                ambientA = Color.parseColor("#384F8CFF"),
                ambientB = Color.parseColor("#2E8B5CF6"),
                stripBg = Color.parseColor("#131A2D"),
                stripBorder = Color.parseColor("#243151"),
                keyTop = Color.parseColor("#E6242F47"),
                keyBottom = Color.parseColor("#E6192236"),
                keyBorder = Color.parseColor("#386CA2FF"),
                keyHighlight = Color.parseColor("#54D7EAFF"),
                keyBevel = Color.parseColor("#5004070D"),
                keyPressedTop = Color.parseColor("#FF334A72"),
                keyPressedBottom = Color.parseColor("#FF243554"),
                keyShadow = Color.parseColor("#5C020409"),
                fnKeyTop = Color.parseColor("#E01A2338"),
                fnKeyBottom = Color.parseColor("#E0121928"),
                fnKeyBorder = Color.parseColor("#295370A6"),
                textPrimary = Color.parseColor("#F4F7FC"),
                textSecondary = Color.parseColor("#9AA9C2"),
                accent = Color.parseColor("#6CA8FF"),
                accentSecondary = Color.parseColor("#A78BFA"),
                enterStart = Color.parseColor("#4F8BFF"),
                enterEnd = Color.parseColor("#8B5CF6"),
                enterText = Color.parseColor("#FFFFFF"),
                chipBg = Color.parseColor("#1B243B"),
                chipBorder = Color.parseColor("#2D3D61"),
                keyRadiusDp = 8.5f,
                lightIntensity = 0.85f,
                appSurface = Color.parseColor("#090D16"),
                appCard = Color.parseColor("#12192A"),
                appCardBorder = Color.parseColor("#22304D")
            ),
            CBoardTheme(
                id = ID_IOS_MINIMAL,
                name = "iOS Minimal",
                subtitle = "Refined clean light keycaps and crisp typography",
                isLight = true,
                bgTop = Color.parseColor("#D4D8DF"),
                bgBottom = Color.parseColor("#C9CDD6"),
                ambientA = Color.parseColor("#1CFFFFFF"),
                ambientB = Color.parseColor("#10000000"),
                stripBg = Color.parseColor("#E6E9EE"),
                stripBorder = Color.parseColor("#C2C7D0"),
                keyTop = Color.parseColor("#FFFFFFFF"),
                keyBottom = Color.parseColor("#FFF8F9FA"),
                keyBorder = Color.parseColor("#18000000"),
                keyHighlight = Color.parseColor("#FFFFFFFF"),
                keyBevel = Color.parseColor("#40848891"),
                keyPressedTop = Color.parseColor("#FFE4E7EC"),
                keyPressedBottom = Color.parseColor("#FFD9DCE3"),
                keyShadow = Color.parseColor("#33000000"),
                fnKeyTop = Color.parseColor("#FFACB4C1"),
                fnKeyBottom = Color.parseColor("#FFA1A9B7"),
                fnKeyBorder = Color.parseColor("#16000000"),
                textPrimary = Color.parseColor("#111318"),
                textSecondary = Color.parseColor("#525866"),
                accent = Color.parseColor("#0A84FF"),
                accentSecondary = Color.parseColor("#3B82F6"),
                enterStart = Color.parseColor("#0A84FF"),
                enterEnd = Color.parseColor("#0070E0"),
                enterText = Color.parseColor("#FFFFFF"),
                chipBg = Color.parseColor("#F5F6F8"),
                chipBorder = Color.parseColor("#D1D5DC"),
                keyRadiusDp = 6.0f,
                lightIntensity = 0.28f,
                appSurface = Color.parseColor("#F2F3F6"),
                appCard = Color.parseColor("#FFFFFF"),
                appCardBorder = Color.parseColor("#E1E4EA")
            ),
            CBoardTheme(
                id = ID_AMOLED,
                name = "Midnight AMOLED",
                subtitle = "True black background with balanced dark surfaces",
                isLight = false,
                bgTop = Color.parseColor("#000000"),
                bgBottom = Color.parseColor("#000000"),
                ambientA = Color.parseColor("#0E3B82F6"),
                ambientB = Color.parseColor("#0A6366F1"),
                stripBg = Color.parseColor("#050507"),
                stripBorder = Color.parseColor("#181A20"),
                keyTop = Color.parseColor("#FF16181D"),
                keyBottom = Color.parseColor("#FF111318"),
                keyBorder = Color.parseColor("#242833"),
                keyHighlight = Color.parseColor("#24FFFFFF"),
                keyBevel = Color.parseColor("#66000000"),
                keyPressedTop = Color.parseColor("#FF242936"),
                keyPressedBottom = Color.parseColor("#FF1B202B"),
                keyShadow = Color.parseColor("#00000000"),
                fnKeyTop = Color.parseColor("#FF0E1014"),
                fnKeyBottom = Color.parseColor("#FF0A0B0E"),
                fnKeyBorder = Color.parseColor("#1D2129"),
                textPrimary = Color.parseColor("#ECEFF4"),
                textSecondary = Color.parseColor("#7D8596"),
                accent = Color.parseColor("#60A5FA"),
                accentSecondary = Color.parseColor("#818CF8"),
                enterStart = Color.parseColor("#3B82F6"),
                enterEnd = Color.parseColor("#4F46E5"),
                enterText = Color.parseColor("#FFFFFF"),
                chipBg = Color.parseColor("#111318"),
                chipBorder = Color.parseColor("#232833"),
                keyRadiusDp = 8.0f,
                lightIntensity = 0.25f,
                appSurface = Color.parseColor("#000000"),
                appCard = Color.parseColor("#0D0F14"),
                appCardBorder = Color.parseColor("#1F2430")
            ),
            CBoardTheme(
                id = ID_OCEAN,
                name = "Ocean Glass",
                subtitle = "Deep cerulean and cyan translucent lighting",
                isLight = false,
                bgTop = Color.parseColor("#061822"),
                bgBottom = Color.parseColor("#040F17"),
                ambientA = Color.parseColor("#3606B6D4"),
                ambientB = Color.parseColor("#2E0EA5E9"),
                stripBg = Color.parseColor("#0A2230"),
                stripBorder = Color.parseColor("#183E52"),
                keyTop = Color.parseColor("#E6103144"),
                keyBottom = Color.parseColor("#E60B2433"),
                keyBorder = Color.parseColor("#334DD6F5"),
                keyHighlight = Color.parseColor("#4AB5F0FF"),
                keyBevel = Color.parseColor("#55020A10"),
                keyPressedTop = Color.parseColor("#FF18506B"),
                keyPressedBottom = Color.parseColor("#FF113C52"),
                keyShadow = Color.parseColor("#6001080E"),
                fnKeyTop = Color.parseColor("#E00C2636"),
                fnKeyBottom = Color.parseColor("#E0081B27"),
                fnKeyBorder = Color.parseColor("#263CBCE0"),
                textPrimary = Color.parseColor("#ECFAFF"),
                textSecondary = Color.parseColor("#88B9C9"),
                accent = Color.parseColor("#22D3EE"),
                accentSecondary = Color.parseColor("#38BDF8"),
                enterStart = Color.parseColor("#06B6D4"),
                enterEnd = Color.parseColor("#0284C7"),
                enterText = Color.parseColor("#031520"),
                chipBg = Color.parseColor("#0E2C3E"),
                chipBorder = Color.parseColor("#1D4B63"),
                keyRadiusDp = 9.0f,
                lightIntensity = 0.80f,
                appSurface = Color.parseColor("#051118"),
                appCard = Color.parseColor("#0B1E2B"),
                appCardBorder = Color.parseColor("#193B4F")
            ),
            CBoardTheme(
                id = ID_FROSTED,
                name = "Frosted Glass",
                subtitle = "Soft neutral translucent slate with delicate sheen",
                isLight = false,
                bgTop = Color.parseColor("#1B202A"),
                bgBottom = Color.parseColor("#141820"),
                ambientA = Color.parseColor("#22E2E8F0"),
                ambientB = Color.parseColor("#1894A3B8"),
                stripBg = Color.parseColor("#232936"),
                stripBorder = Color.parseColor("#353D4E"),
                keyTop = Color.parseColor("#D9323A4B"),
                keyBottom = Color.parseColor("#D9272E3D"),
                keyBorder = Color.parseColor("#2EFFFFFF"),
                keyHighlight = Color.parseColor("#44FFFFFF"),
                keyBevel = Color.parseColor("#45090C12"),
                keyPressedTop = Color.parseColor("#FF434D62"),
                keyPressedBottom = Color.parseColor("#FF343D4F"),
                keyShadow = Color.parseColor("#45000000"),
                fnKeyTop = Color.parseColor("#CC252B38"),
                fnKeyBottom = Color.parseColor("#CC1D232E"),
                fnKeyBorder = Color.parseColor("#20FFFFFF"),
                textPrimary = Color.parseColor("#F5F7FA"),
                textSecondary = Color.parseColor("#A3AEC2"),
                accent = Color.parseColor("#CBD5E1"),
                accentSecondary = Color.parseColor("#94A3B8"),
                enterStart = Color.parseColor("#E2E8F0"),
                enterEnd = Color.parseColor("#CBD5E1"),
                enterText = Color.parseColor("#111827"),
                chipBg = Color.parseColor("#2B3242"),
                chipBorder = Color.parseColor("#414A5E"),
                keyRadiusDp = 9.0f,
                lightIntensity = 0.62f,
                appSurface = Color.parseColor("#13171F"),
                appCard = Color.parseColor("#1C222D"),
                appCardBorder = Color.parseColor("#2F3849")
            ),
            CBoardTheme(
                id = ID_MINIMAL_LIGHT,
                name = "Minimal Light",
                subtitle = "Pure daylight clarity with high legibility",
                isLight = true,
                bgTop = Color.parseColor("#ECEFF4"),
                bgBottom = Color.parseColor("#E2E7EF"),
                ambientA = Color.parseColor("#24FFFFFF"),
                ambientB = Color.parseColor("#143B82F6"),
                stripBg = Color.parseColor("#F7F8FB"),
                stripBorder = Color.parseColor("#D6DCE6"),
                keyTop = Color.parseColor("#FFFFFFFF"),
                keyBottom = Color.parseColor("#FFF8FAFC"),
                keyBorder = Color.parseColor("#1A0F172A"),
                keyHighlight = Color.parseColor("#FFFFFFFF"),
                keyBevel = Color.parseColor("#2864748B"),
                keyPressedTop = Color.parseColor("#FFE4ECF7"),
                keyPressedBottom = Color.parseColor("#FFD9E3F1"),
                keyShadow = Color.parseColor("#1F0F172A"),
                fnKeyTop = Color.parseColor("#FFDDE3EC"),
                fnKeyBottom = Color.parseColor("#FFD2DAE5"),
                fnKeyBorder = Color.parseColor("#140F172A"),
                textPrimary = Color.parseColor("#0F172A"),
                textSecondary = Color.parseColor("#475569"),
                accent = Color.parseColor("#2563EB"),
                accentSecondary = Color.parseColor("#0EA5E9"),
                enterStart = Color.parseColor("#2563EB"),
                enterEnd = Color.parseColor("#1D4ED8"),
                enterText = Color.parseColor("#FFFFFF"),
                chipBg = Color.parseColor("#F0F4F9"),
                chipBorder = Color.parseColor("#CBD5E1"),
                keyRadiusDp = 7.5f,
                lightIntensity = 0.35f,
                appSurface = Color.parseColor("#F5F7FA"),
                appCard = Color.parseColor("#FFFFFF"),
                appCardBorder = Color.parseColor("#E2E8F0")
            )
        )

        fun all(prefs: PrefsManager): List<CBoardTheme> = PRESETS + buildCustomTheme(prefs)

        fun active(prefs: PrefsManager): CBoardTheme =
            if (prefs.themeId == ID_CUSTOM) buildCustomTheme(prefs)
            else PRESETS.firstOrNull { it.id == prefs.themeId } ?: PRESETS.first()

        fun byId(id: String, prefs: PrefsManager): CBoardTheme =
            if (id == ID_CUSTOM) buildCustomTheme(prefs)
            else PRESETS.firstOrNull { it.id == id } ?: PRESETS.first()

        fun buildCustomTheme(prefs: PrefsManager): CBoardTheme {
            val bg = prefs.customBgColor
            val key = prefs.customKeyColor
            val text = prefs.customTextColor
            val accent = prefs.customAccentColor
            val alpha = (prefs.customKeyAlphaPercent.coerceIn(35, 100) / 100f)
            val radius = prefs.customKeyRadiusDp.coerceIn(3f, 14f)
            val light = (prefs.customLightIntensity.coerceIn(0, 100) / 100f)
            val isLight = luminance(bg) > 0.55

            val keyWithAlpha = withAlpha(key, alpha)
            val keyBottom = withAlpha(shiftBrightness(key, if (isLight) 0.94f else 0.84f), alpha)
            val fnBase = shiftBrightness(key, if (isLight) 0.88f else 0.72f)
            val pressed = shiftBrightness(key, if (isLight) 0.90f else 1.24f)
            val strip = shiftBrightness(bg, if (isLight) 1.03f else 1.18f)
            val border = if (isLight) withAlpha(Color.BLACK, 0.12f) else withAlpha(Color.WHITE, 0.16f)

            return CBoardTheme(
                id = ID_CUSTOM,
                name = "Custom Theme",
                subtitle = "Personalized colors, transparency & geometry",
                isLight = isLight,
                bgTop = shiftBrightness(bg, if (isLight) 1.02f else 1.10f),
                bgBottom = bg,
                ambientA = withAlpha(accent, 0.24f * light),
                ambientB = withAlpha(shiftHue(accent, 38f), 0.18f * light),
                stripBg = strip,
                stripBorder = border,
                keyTop = keyWithAlpha,
                keyBottom = keyBottom,
                keyBorder = border,
                keyHighlight = withAlpha(Color.WHITE, (if (isLight) 0.85f else 0.34f) * (0.4f + 0.6f * light)),
                keyBevel = withAlpha(Color.BLACK, if (isLight) 0.16f else 0.36f),
                keyPressedTop = pressed,
                keyPressedBottom = key,
                keyShadow = withAlpha(Color.BLACK, if (isLight) 0.14f else 0.32f),
                fnKeyTop = withAlpha(fnBase, alpha),
                fnKeyBottom = withAlpha(shiftBrightness(fnBase, 0.88f), alpha),
                fnKeyBorder = border,
                textPrimary = text,
                textSecondary = withAlpha(text, 0.66f),
                accent = accent,
                accentSecondary = shiftHue(accent, 28f),
                enterStart = accent,
                enterEnd = shiftHue(accent, 24f),
                enterText = if (luminance(accent) > 0.56) Color.parseColor("#0B1120") else Color.WHITE,
                chipBg = withAlpha(key, 0.85f),
                chipBorder = border,
                keyRadiusDp = radius,
                lightIntensity = light,
                glassAlpha = alpha,
                appSurface = bg,
                appCard = strip,
                appCardBorder = border
            )
        }

        fun withAlpha(color: Int, alpha: Float): Int =
            Color.argb((alpha.coerceIn(0f, 1f) * 255f).roundToInt(), Color.red(color), Color.green(color), Color.blue(color))

        fun shiftBrightness(color: Int, factor: Float): Int {
            val r = (Color.red(color) * factor).roundToInt().coerceIn(0, 255)
            val g = (Color.green(color) * factor).roundToInt().coerceIn(0, 255)
            val b = (Color.blue(color) * factor).roundToInt().coerceIn(0, 255)
            return Color.argb(Color.alpha(color), r, g, b)
        }

        fun shiftHue(color: Int, deltaDegrees: Float): Int {
            val hsv = FloatArray(3)
            Color.colorToHSV(color, hsv)
            hsv[0] = (hsv[0] + deltaDegrees) % 360f
            if (hsv[0] < 0f) hsv[0] += 360f
            return Color.HSVToColor(Color.alpha(color), hsv)
        }

        fun luminance(color: Int): Double =
            (0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)) / 255.0
    }
}
