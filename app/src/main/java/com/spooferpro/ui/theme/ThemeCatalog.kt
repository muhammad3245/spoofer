package com.spooferpro.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

enum class AppearanceMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    ;

    companion object {
        fun fromName(name: String?): AppearanceMode = entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: SYSTEM
    }
}

enum class ThemeCategory(val label: String) {
    FLAGSHIP("iOS & Flagship"),
    HIGH_CONTRAST("High Contrast"),
    LIGHT_EDITORIAL("Light Editorial"),
    DARK_EDITORIAL("Dark Editorial"),
    CURATED("Curated Palettes"),
}

enum class AppThemeId(
    val title: String,
    val subtitle: String,
    val defaultDark: Boolean = false,
    val category: ThemeCategory = ThemeCategory.CURATED,
) {
    CUPERTINO(
        title = "Cupertino Glass",
        subtitle = "Apple grouped surfaces, System Blue & Liquid Glass",
        defaultDark = false,
        category = ThemeCategory.FLAGSHIP,
    ),
    LOCUS(
        title = "Locus iOS",
        subtitle = "SpooferPro iOS mint teal & coral accents",
        defaultDark = true,
        category = ThemeCategory.FLAGSHIP,
    ),
    SNOW(
        title = "Snow",
        subtitle = "Crisp gallery white & myPass-inspired ink contrast",
        defaultDark = false,
        category = ThemeCategory.LIGHT_EDITORIAL,
    ),
    WARM_NEUTRAL(
        title = "Warm Neutral",
        subtitle = "Editorial linen, stone & warm charcoal",
        defaultDark = false,
        category = ThemeCategory.LIGHT_EDITORIAL,
    ),
    MIDNIGHT(
        title = "Midnight",
        subtitle = "Deep navy & slate sapphire",
        defaultDark = true,
        category = ThemeCategory.DARK_EDITORIAL,
    ),
    OLED_BLACK(
        title = "OLED Black",
        subtitle = "Pure #000000 black with crisp white contrast",
        defaultDark = true,
        category = ThemeCategory.HIGH_CONTRAST,
    ),
    HIGH_CONTRAST(
        title = "High Contrast",
        subtitle = "Maximum legibility ink-on-paper & vivid dark mode",
        defaultDark = false,
        category = ThemeCategory.HIGH_CONTRAST,
    ),
    OCEAN(
        title = "Ocean",
        subtitle = "Deep marine blue & crisp sky aqua",
        defaultDark = false,
        category = ThemeCategory.CURATED,
    ),
    EMERALD(
        title = "Emerald",
        subtitle = "Forest emerald & champagne gold accents",
        defaultDark = false,
        category = ThemeCategory.CURATED,
    ),
    CYBER(
        title = "Cyber",
        subtitle = "Dark obsidian with restrained electric cyan",
        defaultDark = true,
        category = ThemeCategory.DARK_EDITORIAL,
    ),
    ROSE(
        title = "Rose",
        subtitle = "Editorial blush & warm rosewood",
        defaultDark = false,
        category = ThemeCategory.CURATED,
    ),
    SUNSET(
        title = "Sunset",
        subtitle = "Warm amber, coral & terracotta",
        defaultDark = false,
        category = ThemeCategory.CURATED,
    ),
    GRAPHITE(
        title = "Graphite",
        subtitle = "Brushed titanium & neutral slate",
        defaultDark = true,
        category = ThemeCategory.DARK_EDITORIAL,
    ),
    LAVENDER(
        title = "Lavender",
        subtitle = "Soft lilac & muted indigo",
        defaultDark = false,
        category = ThemeCategory.CURATED,
    ),
    ;

    companion object {
        fun fromName(name: String?): AppThemeId = entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: CUPERTINO
    }
}

/**
 * Full coordinated color palette for every SpooferPro surface, floating Liquid Glass layer,
 * grouped card, switch, and status badge.
 */
data class SpooferColors(
    val themeId: AppThemeId,
    val isDark: Boolean,
    val bg: Color,
    val bgSubtle: Color,
    val card: Color,
    val cardElevated: Color,
    val border: Color,
    val separator: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentFill: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val positive: Color,
    val positiveSoft: Color,
    val switchTrackOn: Color,
    val switchTrackOff: Color,
    val negative: Color,
    val negativeSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val glassSurface: Color,
    val glassStrokeTop: Color,
    val glassStrokeBottom: Color,
    val navBg: Color,
    val inputBg: Color,
    val inputBorder: Color,
) {
    fun toMaterialColorScheme(): ColorScheme =
        if (isDark) {
            androidx.compose.material3.darkColorScheme(
                primary = accent,
                onPrimary = onAccent,
                primaryContainer = accentSoft,
                onPrimaryContainer = textPrimary,
                secondary = positive,
                onSecondary = Color(0xFF002912),
                secondaryContainer = positiveSoft,
                onSecondaryContainer = positive,
                tertiary = warning,
                onTertiary = Color(0xFF2B1700),
                tertiaryContainer = warningSoft,
                onTertiaryContainer = warning,
                error = negative,
                onError = Color(0xFFFFFFFF),
                errorContainer = negativeSoft,
                onErrorContainer = negative,
                background = bg,
                onBackground = textPrimary,
                surface = card,
                onSurface = textPrimary,
                surfaceVariant = bgSubtle,
                onSurfaceVariant = textSecondary,
                outline = border,
                outlineVariant = separator,
                surfaceDim = bg,
                surfaceBright = cardElevated,
                surfaceContainerLowest = bg,
                surfaceContainerLow = card,
                surfaceContainer = bgSubtle,
                surfaceContainerHigh = cardElevated,
                surfaceContainerHighest = border,
                inverseSurface = textPrimary,
                inverseOnSurface = bg,
                inversePrimary = accentFill,
            )
        } else {
            androidx.compose.material3.lightColorScheme(
                primary = accentFill,
                onPrimary = onAccent,
                primaryContainer = accentSoft,
                onPrimaryContainer = textPrimary,
                secondary = positive,
                onSecondary = Color(0xFFFFFFFF),
                secondaryContainer = positiveSoft,
                onSecondaryContainer = positive,
                tertiary = warning,
                onTertiary = Color(0xFFFFFFFF),
                tertiaryContainer = warningSoft,
                onTertiaryContainer = warning,
                error = negative,
                onError = Color(0xFFFFFFFF),
                errorContainer = negativeSoft,
                onErrorContainer = negative,
                background = bg,
                onBackground = textPrimary,
                surface = card,
                onSurface = textPrimary,
                surfaceVariant = bgSubtle,
                onSurfaceVariant = textSecondary,
                outline = border,
                outlineVariant = separator,
                surfaceDim = bgSubtle,
                surfaceBright = card,
                surfaceContainerLowest = card,
                surfaceContainerLow = bg,
                surfaceContainer = bgSubtle,
                surfaceContainerHigh = cardElevated,
                surfaceContainerHighest = border,
                inverseSurface = textPrimary,
                inverseOnSurface = card,
                inversePrimary = accent,
            )
        }
}

object ThemeCatalog {
    fun resolve(
        themeId: AppThemeId,
        isDark: Boolean,
    ): SpooferColors =
        when (themeId) {
            AppThemeId.CUPERTINO ->
                makePalette(
                    id = themeId,
                    isDark = isDark,
                    lightBg = Color(0xFFF2F2F7),
                    lightSubtle = Color(0xFFE5E5EA),
                    lightCard = Color(0xFFFFFFFF),
                    lightBorder = Color(0xFFD1D1D6),
                    lightSeparator = Color(0x4A3C3C43),
                    lightText = Color(0xFF000000),
                    lightText2 = Color(0xFF434349),
                    lightMuted = Color(0xFF5E5E64),
                    lightAccent = Color(0xFF007AFF),
                    lightAccentFill = Color(0xFF0071EC),
                    darkBg = Color(0xFF000000),
                    darkSubtle = Color(0xFF2C2C2E),
                    darkCard = Color(0xFF1C1C1E),
                    darkBorder = Color(0xFF38383A),
                    darkSeparator = Color(0xA6545458),
                    darkText = Color(0xFFFFFFFF),
                    darkText2 = Color(0xFFA8A8B3),
                    darkMuted = Color(0xFF8E8E93),
                    darkAccent = Color(0xFF0A84FF),
                    darkAccentFill = Color(0xFF0974DF),
                    lightSwitchOn = Color(0xFF34C759),
                    darkSwitchOn = Color(0xFF30D158),
                )

            AppThemeId.LOCUS ->
                makePalette(
                    id = themeId,
                    isDark = isDark,
                    lightBg = Color(0xFFF1F6F5),
                    lightSubtle = Color(0xFFE2ECEA),
                    lightCard = Color(0xFFFFFFFF),
                    lightBorder = Color(0xFFC8DCD8),
                    lightSeparator = Color(0x3D1A3B36),
                    lightText = Color(0xFF0B1F1C),
                    lightText2 = Color(0xFF3A5A55),
                    lightMuted = Color(0xFF607C77),
                    lightAccent = Color(0xFF0D9488),
                    lightAccentFill = Color(0xFF0F766E),
                    darkBg = Color(0xFF091214),
                    darkSubtle = Color(0xFF172629),
                    darkCard = Color(0xFF101C1F),
                    darkBorder = Color(0xFF24393D),
                    darkSeparator = Color(0x33FFFFFF),
                    darkText = Color(0xFFF4FBF9),
                    darkText2 = Color(0xFF9AC5BF),
                    darkMuted = Color(0xFF6C948E),
                    darkAccent = Color(0xFF59C7B8),
                    darkAccentFill = Color(0xFF2BB3A1),
                    lightPositive = Color(0xFF15803D),
                    darkPositive = Color(0xFF4DDB8C),
                    lightWarning = Color(0xFFB45309),
                    darkWarning = Color(0xFFFAC747),
                    lightNegative = Color(0xFFDC2626),
                    darkNegative = Color(0xFFEB525C),
                    lightSwitchOn = Color(0xFF16A34A),
                    darkSwitchOn = Color(0xFF4DDB8C),
                )

            AppThemeId.SNOW ->
                makePalette(
                    id = themeId,
                    isDark = isDark,
                    lightBg = Color(0xFFF7F8FA),
                    lightSubtle = Color(0xFFECEEF2),
                    lightCard = Color(0xFFFFFFFF),
                    lightBorder = Color(0xFFD6DAE1),
                    lightSeparator = Color(0x3D222222),
                    lightText = Color(0xFF18191C),
                    lightText2 = Color(0xFF4A4E57),
                    lightMuted = Color(0xFF696E79),
                    lightAccent = Color(0xFF222222),
                    lightAccentFill = Color(0xFF1F2329),
                    darkBg = Color(0xFF101216),
                    darkSubtle = Color(0xFF20242C),
                    darkCard = Color(0xFF181B21),
                    darkBorder = Color(0xFF2E333D),
                    darkSeparator = Color(0x66474E5C),
                    darkText = Color(0xFFF9FAFB),
                    darkText2 = Color(0xFFA6ADB9),
                    darkMuted = Color(0xFF7B8391),
                    darkAccent = Color(0xFFE5E7EB),
                    darkAccentFill = Color(0xFFF3F4F6),
                    lightNegative = Color(0xFFB00020),
                )

            AppThemeId.WARM_NEUTRAL ->
                makePalette(
                    id = themeId,
                    isDark = isDark,
                    lightBg = Color(0xFFFBF9F5),
                    lightSubtle = Color(0xFFF1ECE1),
                    lightCard = Color(0xFFFFFFFF),
                    lightBorder = Color(0xFFE0D9CB),
                    lightSeparator = Color(0x47574E42),
                    lightText = Color(0xFF1C1917),
                    lightText2 = Color(0xFF57514A),
                    lightMuted = Color(0xFF787168),
                    lightAccent = Color(0xFF6B5E52),
                    lightAccentFill = Color(0xFF44403C),
                    darkBg = Color(0xFF161412),
                    darkSubtle = Color(0xFF26221E),
                    darkCard = Color(0xFF1E1B17),
                    darkBorder = Color(0xFF38322B),
                    darkSeparator = Color(0x7352493F),
                    darkText = Color(0xFFF5F2EC),
                    darkText2 = Color(0xFFB8B0A4),
                    darkMuted = Color(0xFF8A8276),
                    darkAccent = Color(0xFFD6CEBE),
                    darkAccentFill = Color(0xFFE7E0D2),
                )

            AppThemeId.MIDNIGHT ->
                makePalette(
                    id = themeId,
                    isDark = isDark,
                    lightBg = Color(0xFFF4F7FB),
                    lightSubtle = Color(0xFFE6ECF5),
                    lightCard = Color(0xFFFFFFFF),
                    lightBorder = Color(0xFFCFD9E8),
                    lightSeparator = Color(0x401E293B),
                    lightText = Color(0xFF0F172A),
                    lightText2 = Color(0xFF475569),
                    lightMuted = Color(0xFF64748B),
                    lightAccent = Color(0xFF1D4ED8),
                    lightAccentFill = Color(0xFF1E40AF),
                    darkBg = Color(0xFF080D1A),
                    darkSubtle = Color(0xFF182236),
                    darkCard = Color(0xFF11192B),
                    darkBorder = Color(0xFF243352),
                    darkSeparator = Color(0x7335486E),
                    darkText = Color(0xFFF1F5F9),
                    darkText2 = Color(0xFF9FB0C7),
                    darkMuted = Color(0xFF72839C),
                    darkAccent = Color(0xFF60A5FA),
                    darkAccentFill = Color(0xFF3B82F6),
                )

            AppThemeId.OLED_BLACK ->
                makePalette(
                    id = themeId,
                    isDark = isDark,
                    lightBg = Color(0xFFF5F5F5),
                    lightSubtle = Color(0xFFE8E8E8),
                    lightCard = Color(0xFFFFFFFF),
                    lightBorder = Color(0xFFD4D4D4),
                    lightSeparator = Color(0x4D000000),
                    lightText = Color(0xFF000000),
                    lightText2 = Color(0xFF404040),
                    lightMuted = Color(0xFF666666),
                    lightAccent = Color(0xFF000000),
                    lightAccentFill = Color(0xFF000000),
                    darkBg = Color(0xFF000000),
                    darkSubtle = Color(0xFF141414),
                    darkCard = Color(0xFF0B0B0B),
                    darkBorder = Color(0xFF292929),
                    darkSeparator = Color(0x80383838),
                    darkText = Color(0xFFFFFFFF),
                    darkText2 = Color(0xFFB3B3B3),
                    darkMuted = Color(0xFF858585),
                    darkAccent = Color(0xFFFFFFFF),
                    darkAccentFill = Color(0xFFFFFFFF),
                )

            AppThemeId.HIGH_CONTRAST ->
                makePalette(
                    id = themeId,
                    isDark = isDark,
                    lightBg = Color(0xFFFFFFFF),
                    lightSubtle = Color(0xFFEBEFF5),
                    lightCard = Color(0xFFF8FAFC),
                    lightBorder = Color(0xFF1E293B),
                    lightSeparator = Color(0xCC334155),
                    lightText = Color(0xFF000000),
                    lightText2 = Color(0xFF111827),
                    lightMuted = Color(0xFF374151),
                    lightAccent = Color(0xFF0047B3),
                    lightAccentFill = Color(0xFF003D99),
                    darkBg = Color(0xFF000000),
                    darkSubtle = Color(0xFF1A1F29),
                    darkCard = Color(0xFF0A0D12),
                    darkBorder = Color(0xFF94A3B8),
                    darkSeparator = Color(0xB394A3B8),
                    darkText = Color(0xFFFFFFFF),
                    darkText2 = Color(0xFFE2E8F0),
                    darkMuted = Color(0xFFCBD5E1),
                    darkAccent = Color(0xFF4DA6FF),
                    darkAccentFill = Color(0xFF3399FF),
                    lightPositive = Color(0xFF0A662A),
                    darkPositive = Color(0xFF3BE872),
                    lightNegative = Color(0xFFB3001B),
                    darkNegative = Color(0xFFFF5C54),
                    lightWarning = Color(0xFF8F3D00),
                    darkWarning = Color(0xFFFFB833),
                )

            AppThemeId.OCEAN ->
                makePalette(
                    id = themeId,
                    isDark = isDark,
                    lightBg = Color(0xFFF2F8FC),
                    lightSubtle = Color(0xFFE3F0F7),
                    lightCard = Color(0xFFFFFFFF),
                    lightBorder = Color(0xFFC7DFEC),
                    lightSeparator = Color(0x400B2536),
                    lightText = Color(0xFF0B2536),
                    lightText2 = Color(0xFF3B5C70),
                    lightMuted = Color(0xFF607E91),
                    lightAccent = Color(0xFF0284C7),
                    lightAccentFill = Color(0xFF0369A1),
                    darkBg = Color(0xFF07131E),
                    darkSubtle = Color(0xFF142738),
                    darkCard = Color(0xFF0E1D2B),
                    darkBorder = Color(0xFF1F3D57),
                    darkSeparator = Color(0x66305678),
                    darkText = Color(0xFFF0F9FF),
                    darkText2 = Color(0xFFA2D2F2),
                    darkMuted = Color(0xFF6E93AD),
                    darkAccent = Color(0xFF38BDF8),
                    darkAccentFill = Color(0xFF0EA5E9),
                )

            AppThemeId.EMERALD ->
                makePalette(
                    id = themeId,
                    isDark = isDark,
                    lightBg = Color(0xFFF3F9F6),
                    lightSubtle = Color(0xFFE4F0E9),
                    lightCard = Color(0xFFFFFFFF),
                    lightBorder = Color(0xFFC5DFD1),
                    lightSeparator = Color(0x400B2219),
                    lightText = Color(0xFF0B2219),
                    lightText2 = Color(0xFF3A5C4D),
                    lightMuted = Color(0xFF5D7D6E),
                    lightAccent = Color(0xFF059669),
                    lightAccentFill = Color(0xFF047857),
                    darkBg = Color(0xFF06130E),
                    darkSubtle = Color(0xFF142B22),
                    darkCard = Color(0xFF0E2019),
                    darkBorder = Color(0xFF1E4435),
                    darkSeparator = Color(0x662D5E4B),
                    darkText = Color(0xFFECFDF5),
                    darkText2 = Color(0xFFA7E3C6),
                    darkMuted = Color(0xFF6DA189),
                    darkAccent = Color(0xFF34D399),
                    darkAccentFill = Color(0xFF10B981),
                )

            AppThemeId.CYBER ->
                makePalette(
                    id = themeId,
                    isDark = isDark,
                    lightBg = Color(0xFFF3F9FC),
                    lightSubtle = Color(0xFFE2F1F7),
                    lightCard = Color(0xFFFFFFFF),
                    lightBorder = Color(0xFFC2E0EC),
                    lightSeparator = Color(0x400A1D24),
                    lightText = Color(0xFF0A1D24),
                    lightText2 = Color(0xFF375966),
                    lightMuted = Color(0xFF5B7B87),
                    lightAccent = Color(0xFF0891B2),
                    lightAccentFill = Color(0xFF0E7490),
                    darkBg = Color(0xFF06090F),
                    darkSubtle = Color(0xFF141E2E),
                    darkCard = Color(0xFF0E1521),
                    darkBorder = Color(0xFF1E3047),
                    darkSeparator = Color(0x732C4466),
                    darkText = Color(0xFFECFEFF),
                    darkText2 = Color(0xFF7DDCEB),
                    darkMuted = Color(0xFF5C8296),
                    darkAccent = Color(0xFF22D3EE),
                    darkAccentFill = Color(0xFF06B6D4),
                )

            AppThemeId.ROSE ->
                makePalette(
                    id = themeId,
                    isDark = isDark,
                    lightBg = Color(0xFFFDF7F9),
                    lightSubtle = Color(0xFFF7E9EE),
                    lightCard = Color(0xFFFFFFFF),
                    lightBorder = Color(0xFFECD2DC),
                    lightSeparator = Color(0x402B121B),
                    lightText = Color(0xFF2B121B),
                    lightText2 = Color(0xFF6B4855),
                    lightMuted = Color(0xFF8F6B78),
                    lightAccent = Color(0xFFDB2777),
                    lightAccentFill = Color(0xFFBE185D),
                    darkBg = Color(0xFF160B10),
                    darkSubtle = Color(0xFF2B1820),
                    darkCard = Color(0xFF201118),
                    darkBorder = Color(0xFF422430),
                    darkSeparator = Color(0x665E3646),
                    darkText = Color(0xFFFFF1F2),
                    darkText2 = Color(0xFFF6AEBE),
                    darkMuted = Color(0xFFA6707E),
                    darkAccent = Color(0xFFF472B6),
                    darkAccentFill = Color(0xFFEC4899),
                )

            AppThemeId.SUNSET ->
                makePalette(
                    id = themeId,
                    isDark = isDark,
                    lightBg = Color(0xFFFFF9F4),
                    lightSubtle = Color(0xFFFBEDE1),
                    lightCard = Color(0xFFFFFFFF),
                    lightBorder = Color(0xFFF0D6C1),
                    lightSeparator = Color(0x4029160A),
                    lightText = Color(0xFF29160A),
                    lightText2 = Color(0xFF6E4E38),
                    lightMuted = Color(0xFF94735B),
                    lightAccent = Color(0xFFEA580C),
                    lightAccentFill = Color(0xFFC2410C),
                    darkBg = Color(0xFF170E09),
                    darkSubtle = Color(0xFF2B1C13),
                    darkCard = Color(0xFF21150E),
                    darkBorder = Color(0xFF452D1E),
                    darkSeparator = Color(0x6661412D),
                    darkText = Color(0xFFFFF7ED),
                    darkText2 = Color(0xFFFCC38D),
                    darkMuted = Color(0xFFA67D5D),
                    darkAccent = Color(0xFFFB923C),
                    darkAccentFill = Color(0xFFF97316),
                )

            AppThemeId.GRAPHITE ->
                makePalette(
                    id = themeId,
                    isDark = isDark,
                    lightBg = Color(0xFFF5F5F7),
                    lightSubtle = Color(0xFFE8E8ED),
                    lightCard = Color(0xFFFFFFFF),
                    lightBorder = Color(0xFFD5D5DC),
                    lightSeparator = Color(0x4018181B),
                    lightText = Color(0xFF18181B),
                    lightText2 = Color(0xFF4B4B54),
                    lightMuted = Color(0xFF6E6E78),
                    lightAccent = Color(0xFF3F3F46),
                    lightAccentFill = Color(0xFF27272A),
                    darkBg = Color(0xFF121215),
                    darkSubtle = Color(0xFF232328),
                    darkCard = Color(0xFF1B1B1F),
                    darkBorder = Color(0xFF33333B),
                    darkSeparator = Color(0x734A4A54),
                    darkText = Color(0xFFF4F4F5),
                    darkText2 = Color(0xFFA8A8B3),
                    darkMuted = Color(0xFF7B7B85),
                    darkAccent = Color(0xFFD4D4D8),
                    darkAccentFill = Color(0xFFE4E4E7),
                )

            AppThemeId.LAVENDER ->
                makePalette(
                    id = themeId,
                    isDark = isDark,
                    lightBg = Color(0xFFF8F6FD),
                    lightSubtle = Color(0xFFEDE8F9),
                    lightCard = Color(0xFFFFFFFF),
                    lightBorder = Color(0xFFDCD3F2),
                    lightSeparator = Color(0x401E1733),
                    lightText = Color(0xFF1E1733),
                    lightText2 = Color(0xFF564D73),
                    lightMuted = Color(0xFF7A7099),
                    lightAccent = Color(0xFF7C3AED),
                    lightAccentFill = Color(0xFF6D28D9),
                    darkBg = Color(0xFF100D1B),
                    darkSubtle = Color(0xFF221C36),
                    darkCard = Color(0xFF191429),
                    darkBorder = Color(0xFF342B52),
                    darkSeparator = Color(0x664D4075),
                    darkText = Color(0xFFF5F3FF),
                    darkText2 = Color(0xFFC4B5FD),
                    darkMuted = Color(0xFF8B7EB0),
                    darkAccent = Color(0xFFA78BFA),
                    darkAccentFill = Color(0xFF8B5CF6),
                )
        }

    private fun makePalette(
        id: AppThemeId,
        isDark: Boolean,
        lightBg: Color,
        lightSubtle: Color,
        lightCard: Color,
        lightBorder: Color,
        lightSeparator: Color,
        lightText: Color,
        lightText2: Color,
        lightMuted: Color,
        lightAccent: Color,
        lightAccentFill: Color,
        darkBg: Color,
        darkSubtle: Color,
        darkCard: Color,
        darkBorder: Color,
        darkSeparator: Color,
        darkText: Color,
        darkText2: Color,
        darkMuted: Color,
        darkAccent: Color,
        darkAccentFill: Color,
        lightPositive: Color = Color(0xFF16833A),
        darkPositive: Color = Color(0xFF30D158),
        lightNegative: Color = Color(0xFFD70015),
        darkNegative: Color = Color(0xFFFF453A),
        lightWarning: Color = Color(0xFFB25000),
        darkWarning: Color = Color(0xFFFF9F0A),
        lightSwitchOn: Color = Color(0xFF34C759),
        darkSwitchOn: Color = Color(0xFF30D158),
    ): SpooferColors {
        val bg = if (isDark) darkBg else lightBg
        val subtle = if (isDark) darkSubtle else lightSubtle
        val card = if (isDark) darkCard else lightCard
        val cardElevated = if (isDark) darkSubtle else lightCard
        val border = if (isDark) darkBorder else lightBorder
        val separator = if (isDark) darkSeparator else lightSeparator
        val text1 = if (isDark) darkText else lightText
        val text2 = if (isDark) darkText2 else lightText2
        val muted = if (isDark) darkMuted else lightMuted
        val accent = if (isDark) darkAccent else lightAccent
        val accentFill = if (isDark) darkAccentFill else lightAccentFill
        val onAccent = if (accentFill.luminance() > 0.44f) Color(0xFF0A0A0B) else Color(0xFFFFFFFF)
        val positive = if (isDark) darkPositive else lightPositive
        val negative = if (isDark) darkNegative else lightNegative
        val warning = if (isDark) darkWarning else lightWarning
        val switchOn = if (isDark) darkSwitchOn else lightSwitchOn
        val switchOff = if (isDark) Color(0xFF39393D) else Color(0xFFD6D6DB)

        val glassSurface =
            if (isDark) {
                card.copy(alpha = 0.78f)
            } else {
                Color.White.copy(alpha = 0.84f)
            }
        val glassStrokeTop =
            if (isDark) {
                Color.White.copy(alpha = 0.22f)
            } else {
                Color.White.copy(alpha = 0.95f)
            }
        val glassStrokeBottom = border.copy(alpha = if (isDark) 0.55f else 0.50f)

        return SpooferColors(
            themeId = id,
            isDark = isDark,
            bg = bg,
            bgSubtle = subtle,
            card = card,
            cardElevated = cardElevated,
            border = border,
            separator = separator,
            textPrimary = text1,
            textSecondary = text2,
            textMuted = muted,
            accent = accent,
            accentFill = accentFill,
            accentSoft = accent.copy(alpha = if (isDark) 0.22f else 0.12f),
            onAccent = onAccent,
            positive = positive,
            positiveSoft = positive.copy(alpha = if (isDark) 0.18f else 0.12f),
            switchTrackOn = switchOn,
            switchTrackOff = switchOff,
            negative = negative,
            negativeSoft = negative.copy(alpha = if (isDark) 0.18f else 0.11f),
            warning = warning,
            warningSoft = warning.copy(alpha = if (isDark) 0.18f else 0.12f),
            glassSurface = glassSurface,
            glassStrokeTop = glassStrokeTop,
            glassStrokeBottom = glassStrokeBottom,
            navBg = if (isDark) card.copy(alpha = 0.92f) else card.copy(alpha = 0.94f),
            inputBg = subtle,
            inputBorder = border,
        )
    }
}
