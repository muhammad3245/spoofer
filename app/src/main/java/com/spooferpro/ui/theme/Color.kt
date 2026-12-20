package com.spooferpro.ui.theme

import androidx.compose.material3.ColorScheme

fun darkColorScheme(): ColorScheme = ThemeCatalog.resolve(AppThemeId.CUPERTINO, isDark = true).toMaterialColorScheme()

fun lightColorScheme(): ColorScheme = ThemeCatalog.resolve(AppThemeId.CUPERTINO, isDark = false).toMaterialColorScheme()
