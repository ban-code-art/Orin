package com.zhousl.aether.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

data class AetherPalette(
    val background: Color,
    val backgroundGradientTop: Color,
    val settingsBackground: Color,
    val sidebarBackground: Color,
    val sidebarControl: Color,
    val settingsIcon: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val surfaceHigher: Color,
    val surfaceVariant: Color,
    val floatingControl: Color,
    val floatingControlBorder: Color,
    val outline: Color,
    val outlineSoft: Color,
    val hairline: Color,
    val divider: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val textTertiary: Color,
    val placeholder: Color,
    val chevron: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val accent: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiary: Color,
    val error: Color,
    val messageBubble: Color,
    val scrim: Color,
    val shadowColor: Color,
)

val LightAetherPalette = AetherPalette(
    background = Color(0xFFFCFCFC),
    backgroundGradientTop = Color(0xFFFCFCFC),
    settingsBackground = Color(0xFFFCFCFC),
    sidebarBackground = Color(0xFFFFFFFF),
    sidebarControl = Color(0xFFF4F4F4),
    settingsIcon = Color(0xFF0D0D0D),
    surface = Color(0xFFFFFFFF),
    surfaceHigh = Color(0xFFF4F4F4),
    surfaceHigher = Color(0xFFEAEAEA),
    surfaceVariant = Color(0xFFE5E5E5),
    floatingControl = Color(0xFFFFFFFF),
    floatingControlBorder = Color(0x0D000000),
    outline = Color(0xFFD9D9D9),
    outlineSoft = Color(0xFFECECEC),
    hairline = Color(0xFFECECEC),
    divider = Color(0xFFEFEFEF),
    onSurface = Color(0xFF0D0D0D),
    onSurfaceVariant = Color(0xFF5D5D5D),
    textTertiary = Color(0xFF8F8F8F),
    placeholder = Color(0xFF9D9D9D),
    chevron = Color(0xFFA7A7A7),
    primary = Color(0xFF0D0D0D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF4F4F4),
    onPrimaryContainer = Color(0xFF0D0D0D),
    accent = Color(0xFF4D81EE),
    onAccent = Color(0xFFFFFFFF),
    accentContainer = Color(0xFFEAF4FE),
    secondary = Color(0xFF4D81EE),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEAF4FE),
    onSecondaryContainer = Color(0xFF3367D6),
    tertiary = Color(0xFF10A37F),
    error = Color(0xFFE5484D),
    messageBubble = Color(0xFFF4F4F4),
    scrim = Color(0x80000000),
    shadowColor = Color(0x1C000000),
)

val DarkAetherPalette = AetherPalette(
    background = Color(0xFF212121),
    backgroundGradientTop = Color(0xFF212121),
    settingsBackground = Color(0xFF212121),
    sidebarBackground = Color(0xFF171717),
    sidebarControl = Color(0xFF2F2F2F),
    settingsIcon = Color(0xFFECECEC),
    surface = Color(0xFF2B2B2B),
    surfaceHigh = Color(0xFF2F2F2F),
    surfaceHigher = Color(0xFF3A3A3A),
    surfaceVariant = Color(0xFF424242),
    floatingControl = Color(0xFF2F2F2F),
    floatingControlBorder = Color(0x1AFFFFFF),
    outline = Color(0xFF4E4E4E),
    outlineSoft = Color(0xFF333333),
    hairline = Color(0x16FFFFFF),
    divider = Color(0x10FFFFFF),
    onSurface = Color(0xFFECECEC),
    onSurfaceVariant = Color(0xFFB4B4B4),
    textTertiary = Color(0xFF8F8F8F),
    placeholder = Color(0xFF8F8F8F),
    chevron = Color(0xFF6B6B6B),
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF0D0D0D),
    primaryContainer = Color(0xFF2F2F2F),
    onPrimaryContainer = Color(0xFFECECEC),
    accent = Color(0xFF5A8DF0),
    onAccent = Color(0xFFFFFFFF),
    accentContainer = Color(0xFF1E2A44),
    secondary = Color(0xFF5A8DF0),
    onSecondary = Color(0xFF0D0D0D),
    secondaryContainer = Color(0xFF1E2A44),
    onSecondaryContainer = Color(0xFFB3DAFF),
    tertiary = Color(0xFF19C37D),
    error = Color(0xFFFF6B6B),
    messageBubble = Color(0xFF2F2F2F),
    scrim = Color(0x99000000),
    shadowColor = Color(0x4D000000),
)

val LightHighContrastAetherPalette = LightAetherPalette.copy(
    outline = Color(0xFF9E9E9E),
    outlineSoft = Color(0xFFBDBDBD),
    hairline = Color(0xFFBDBDBD),
    divider = Color(0xFFD0D0D0),
    onSurface = Color(0xFF000000),
    onSurfaceVariant = Color(0xFF424242),
    textTertiary = Color(0xFF5D5D5D),
    placeholder = Color(0xFF5D5D5D),
    accent = Color(0xFF2F66D6),
    primary = Color(0xFF000000),
    primaryContainer = Color(0xFFEDEDED),
    onPrimaryContainer = Color(0xFF000000),
    error = Color(0xFFB00020),
)

val DarkHighContrastAetherPalette = DarkAetherPalette.copy(
    outline = Color(0xFF757575),
    outlineSoft = Color(0xFF616161),
    hairline = Color(0x33FFFFFF),
    divider = Color(0x26FFFFFF),
    onSurface = Color(0xFFFFFFFF),
    onSurfaceVariant = Color(0xFFD6D6D6),
    textTertiary = Color(0xFFB4B4B4),
    placeholder = Color(0xFFB4B4B4),
    accent = Color(0xFF7CA7F8),
    primary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF383838),
    onPrimaryContainer = Color(0xFFFFFFFF),
    error = Color(0xFFFF8A80),
)

private var currentPalette by mutableStateOf(LightAetherPalette)

fun updateAetherPalette(darkTheme: Boolean, increasedContrast: Boolean = false) {
    val palette = when {
        darkTheme && increasedContrast -> DarkHighContrastAetherPalette
        darkTheme -> DarkAetherPalette
        increasedContrast -> LightHighContrastAetherPalette
        else -> LightAetherPalette
    }
    if (currentPalette != palette) {
        currentPalette = palette
    }
}

val AetherBackground: Color
    get() = currentPalette.background

val AetherBackgroundGradientTop: Color
    get() = currentPalette.backgroundGradientTop

val AetherSettingsBackground: Color
    get() = currentPalette.settingsBackground

val AetherSidebarBackground: Color
    get() = currentPalette.sidebarBackground

val AetherSidebarControl: Color
    get() = currentPalette.sidebarControl

val AetherSettingsIcon: Color
    get() = currentPalette.settingsIcon

val AetherSurface: Color
    get() = currentPalette.surface

val AetherSurfaceHigh: Color
    get() = currentPalette.surfaceHigh

val AetherSurfaceHigher: Color
    get() = currentPalette.surfaceHigher

val AetherSurfaceVariant: Color
    get() = currentPalette.surfaceVariant

val AetherOutline: Color
    get() = currentPalette.outline

val AetherOutlineSoft: Color
    get() = currentPalette.outlineSoft

val AetherOnSurface: Color
    get() = currentPalette.onSurface

val AetherOnSurfaceVariant: Color
    get() = currentPalette.onSurfaceVariant

val AetherPrimary: Color
    get() = currentPalette.primary

val AetherOnPrimary: Color
    get() = currentPalette.onPrimary

val AetherPrimaryContainer: Color
    get() = currentPalette.primaryContainer

val AetherOnPrimaryContainer: Color
    get() = currentPalette.onPrimaryContainer

val AetherSecondary: Color
    get() = currentPalette.secondary

val AetherOnSecondary: Color
    get() = currentPalette.onSecondary

val AetherSecondaryContainer: Color
    get() = currentPalette.secondaryContainer

val AetherOnSecondaryContainer: Color
    get() = currentPalette.onSecondaryContainer

val AetherTertiary: Color
    get() = currentPalette.tertiary

val AetherError: Color
    get() = currentPalette.error

val AetherMessageBubble: Color
    get() = currentPalette.messageBubble

val AetherScrim: Color
    get() = currentPalette.scrim

val AetherFloatingControl: Color
    get() = currentPalette.floatingControl

val AetherFloatingControlBorder: Color
    get() = currentPalette.floatingControlBorder

val AetherHairline: Color
    get() = currentPalette.hairline

val AetherDivider: Color
    get() = currentPalette.divider

val AetherTextTertiary: Color
    get() = currentPalette.textTertiary

val AetherPlaceholder: Color
    get() = currentPalette.placeholder

val AetherChevron: Color
    get() = currentPalette.chevron

val AetherAccent: Color
    get() = currentPalette.accent

val AetherOnAccent: Color
    get() = currentPalette.onAccent

val AetherAccentContainer: Color
    get() = currentPalette.accentContainer

val AetherShadowColor: Color
    get() = currentPalette.shadowColor
