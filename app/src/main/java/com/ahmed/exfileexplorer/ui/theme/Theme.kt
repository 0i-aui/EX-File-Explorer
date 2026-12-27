package com.ahmed.exfileexplorer.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

@Immutable
data class TwinTreeColors(
    val activePaneBg: Color,
    val inactivePaneBg: Color,
    val rowAltBg: Color,
    val selectedRowBg: Color,
    val ribbonBg: Color,
    val border: Color,
    val treeGuide: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val destinationBarBg: Color,
    val destinationBarFg: Color,
    val isDark: Boolean
)

@Immutable
data class VisualDensityConfig(
    val fontScale: Float = 1.0f,
    val iconSize: Dp = 28.dp,
    val rowVerticalPadding: Dp = 8.dp
)

val LocalTwinTreeColors = staticCompositionLocalOf {
    TwinTreeColors(
        activePaneBg = DarkPaneActive,
        inactivePaneBg = DarkPaneInactive,
        rowAltBg = DarkRowAlt,
        selectedRowBg = Color(0xFF1E3252),
        ribbonBg = DarkRibbon,
        border = DarkBorder,
        treeGuide = DarkTreeGuide,
        textPrimary = DarkTextPrimary,
        textSecondary = DarkTextSecondary,
        accent = AccentPreset.COBALT.darkPrimary,
        destinationBarBg = Color(0xFF142848),
        destinationBarFg = Color(0xFF9AC2FF),
        isDark = true
    )
}

val LocalVisualDensity = staticCompositionLocalOf { VisualDensityConfig() }

val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun TwinTreeTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    accentPreset: AccentPreset = AccentPreset.COBALT,
    fontScale: Float = 1.0f,
    iconSizeDp: Int = 28,
    rowDensity: Int = 1, // 0=compact, 1=normal, 2=comfortable
    isRtl: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = themeMode != AppThemeMode.LIGHT
    val accent = if (isDark) accentPreset.darkPrimary else accentPreset.lightPrimary

    val colorScheme = remember(themeMode, accent) {
        when (themeMode) {
            AppThemeMode.LIGHT -> lightColorScheme(
                primary = accent,
                onPrimary = Color.White,
                primaryContainer = accent.copy(alpha = 0.14f),
                onPrimaryContainer = accent,
                secondary = Color(0xFF475569),
                onSecondary = Color.White,
                background = LightCanvas,
                onBackground = LightTextPrimary,
                surface = LightPaneActive,
                onSurface = LightTextPrimary,
                surfaceVariant = LightPaneInactive,
                onSurfaceVariant = LightTextSecondary,
                outline = LightBorder,
                outlineVariant = LightTreeGuide,
                error = TintDanger
            )
            AppThemeMode.DARK -> darkColorScheme(
                primary = accent,
                onPrimary = Color(0xFF06152B),
                primaryContainer = accent.copy(alpha = 0.18f),
                onPrimaryContainer = accent,
                secondary = Color(0xFF94A3B8),
                onSecondary = Color(0xFF0E131B),
                background = DarkCanvas,
                onBackground = DarkTextPrimary,
                surface = DarkPaneActive,
                onSurface = DarkTextPrimary,
                surfaceVariant = DarkPaneInactive,
                onSurfaceVariant = DarkTextSecondary,
                outline = DarkBorder,
                outlineVariant = DarkTreeGuide,
                error = Color(0xFFF87171)
            )
            AppThemeMode.BLACK -> darkColorScheme(
                primary = accent,
                onPrimary = Color.Black,
                primaryContainer = accent.copy(alpha = 0.22f),
                onPrimaryContainer = accent,
                secondary = Color(0xFF8B99AE),
                onSecondary = Color.Black,
                background = BlackCanvas,
                onBackground = BlackTextPrimary,
                surface = BlackPaneActive,
                onSurface = BlackTextPrimary,
                surfaceVariant = BlackPaneInactive,
                onSurfaceVariant = BlackTextSecondary,
                outline = BlackBorder,
                outlineVariant = BlackTreeGuide,
                error = Color(0xFFF87171)
            )
        }
    }

    val twinColors = remember(themeMode, accent) {
        when (themeMode) {
            AppThemeMode.LIGHT -> TwinTreeColors(
                activePaneBg = LightPaneActive,
                inactivePaneBg = LightPaneInactive,
                rowAltBg = LightRowAlt,
                selectedRowBg = accent.copy(alpha = 0.12f),
                ribbonBg = LightRibbon,
                border = LightBorder,
                treeGuide = LightTreeGuide,
                textPrimary = LightTextPrimary,
                textSecondary = LightTextSecondary,
                accent = accent,
                destinationBarBg = accent.copy(alpha = 0.10f),
                destinationBarFg = accent,
                isDark = false
            )
            AppThemeMode.DARK -> TwinTreeColors(
                activePaneBg = DarkPaneActive,
                inactivePaneBg = DarkPaneInactive,
                rowAltBg = DarkRowAlt,
                selectedRowBg = accent.copy(alpha = 0.18f),
                ribbonBg = DarkRibbon,
                border = DarkBorder,
                treeGuide = DarkTreeGuide,
                textPrimary = DarkTextPrimary,
                textSecondary = DarkTextSecondary,
                accent = accent,
                destinationBarBg = accent.copy(alpha = 0.16f),
                destinationBarFg = accent,
                isDark = true
            )
            AppThemeMode.BLACK -> TwinTreeColors(
                activePaneBg = BlackPaneActive,
                inactivePaneBg = BlackPaneInactive,
                rowAltBg = BlackRowAlt,
                selectedRowBg = accent.copy(alpha = 0.22f),
                ribbonBg = BlackRibbon,
                border = BlackBorder,
                treeGuide = BlackTreeGuide,
                textPrimary = BlackTextPrimary,
                textSecondary = BlackTextSecondary,
                accent = accent,
                destinationBarBg = accent.copy(alpha = 0.18f),
                destinationBarFg = accent,
                isDark = true
            )
        }
    }

    val densityConfig = remember(fontScale, iconSizeDp, rowDensity) {
        val rowPad = when (rowDensity) {
            0 -> 5.dp
            2 -> 12.dp
            else -> 8.dp
        }
        VisualDensityConfig(
            fontScale = fontScale.coerceIn(0.85f, 1.35f),
            iconSize = iconSizeDp.coerceIn(20, 40).dp,
            rowVerticalPadding = rowPad
        )
    }

    val layoutDir = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalTwinTreeColors provides twinColors,
        LocalVisualDensity provides densityConfig,
        LocalLayoutDirection provides layoutDir
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}
