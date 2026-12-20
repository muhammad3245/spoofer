package com.spooferpro.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

val SpooferShapes =
    Shapes(
        extraSmall = RoundedCornerShape(6.dp),
        small = RoundedCornerShape(10.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(22.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )

val LocalSpooferColors =
    staticCompositionLocalOf {
        ThemeCatalog.resolve(AppThemeId.CUPERTINO, isDark = false)
    }

val LocalIosFeelEnabled = staticCompositionLocalOf { true }
val LocalHapticsEnabled = staticCompositionLocalOf { true }
val LocalReducedMotion = staticCompositionLocalOf { false }

@Composable
fun SpooferTheme(
    themeId: AppThemeId = AppThemeId.CUPERTINO,
    appearanceMode: AppearanceMode? = null,
    iosFeelEnabled: Boolean = true,
    hapticsEnabled: Boolean = true,
    reducedMotion: Boolean = false,
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val useDark =
        when (appearanceMode) {
            AppearanceMode.LIGHT -> false
            AppearanceMode.DARK -> true
            AppearanceMode.SYSTEM -> if (themeId.defaultDark) true else systemDark
            null -> darkTheme
        }

    val target = ThemeCatalog.resolve(themeId, isDark = useDark)
    val duration = if (reducedMotion) 0 else 240

    @Composable
    fun anim(c: Color): Color {
        val animated by animateColorAsState(
            targetValue = c,
            animationSpec = tween(durationMillis = duration),
            label = "spooferThemeColor",
        )
        return animated
    }

    val colors =
        SpooferColors(
            themeId = target.themeId,
            isDark = target.isDark,
            bg = anim(target.bg),
            bgSubtle = anim(target.bgSubtle),
            card = anim(target.card),
            cardElevated = anim(target.cardElevated),
            border = anim(target.border),
            separator = anim(target.separator),
            textPrimary = anim(target.textPrimary),
            textSecondary = anim(target.textSecondary),
            textMuted = anim(target.textMuted),
            accent = anim(target.accent),
            accentFill = anim(target.accentFill),
            accentSoft = anim(target.accentSoft),
            onAccent = anim(target.onAccent),
            positive = anim(target.positive),
            positiveSoft = anim(target.positiveSoft),
            switchTrackOn = anim(target.switchTrackOn),
            switchTrackOff = anim(target.switchTrackOff),
            negative = anim(target.negative),
            negativeSoft = anim(target.negativeSoft),
            warning = anim(target.warning),
            warningSoft = anim(target.warningSoft),
            glassSurface = anim(target.glassSurface),
            glassStrokeTop = anim(target.glassStrokeTop),
            glassStrokeBottom = anim(target.glassStrokeBottom),
            navBg = anim(target.navBg),
            inputBg = anim(target.inputBg),
            inputBorder = anim(target.inputBorder),
        )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !useDark
                    isAppearanceLightNavigationBars = !useDark
                }
            }
        }
    }

    val materialColorScheme =
        if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val context = LocalContext.current
            if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            colors.toMaterialColorScheme()
        }

    CompositionLocalProvider(
        LocalSpooferColors provides colors,
        LocalIosFeelEnabled provides iosFeelEnabled,
        LocalHapticsEnabled provides hapticsEnabled,
        LocalReducedMotion provides reducedMotion,
    ) {
        MaterialTheme(
            colorScheme = materialColorScheme,
            typography = buildSpooferTypography(iosFeel = iosFeelEnabled),
            shapes = SpooferShapes,
            content = content,
        )
    }
}
