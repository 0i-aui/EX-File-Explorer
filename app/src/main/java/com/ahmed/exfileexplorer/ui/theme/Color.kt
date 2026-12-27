package com.ahmed.exfileexplorer.ui.theme

import androidx.compose.ui.graphics.Color

enum class AppThemeMode(val label: String) {
    LIGHT("Light"),
    DARK("Dark (Classic)"),
    BLACK("AMOLED Black")
}

enum class AccentPreset(val key: String, val label: String, val lightPrimary: Color, val darkPrimary: Color) {
    AMBER("amber", "Classic Orange", Color(0xFFE67E00), Color(0xFFFF9800)),
    COBALT("cobalt", "Holo Blue", Color(0xFF0288D1), Color(0xFF33B5E5)),
    TEAL("teal", "Steel Teal", Color(0xFF00796B), Color(0xFF26A69A)),
    EMERALD("emerald", "Classic Green", Color(0xFF2E7D32), Color(0xFF66BB6A)),
    CORAL("coral", "Crimson", Color(0xFFC62828), Color(0xFFEF5350)),
    INDIGO("indigo", "Slate Blue", Color(0xFF3949AB), Color(0xFF7986CB))
}

// Authentic classic dual-pane neutral light hierarchy (zero blue tint)
val LightCanvas = Color(0xFFE0E0E0)
val LightPaneActive = Color(0xFFFFFFFF)
val LightPaneInactive = Color(0xFFE8E8E8)
val LightRowAlt = Color(0xFFF5F5F5)
val LightRibbon = Color(0xFFDCDCDC)
val LightBorder = Color(0xFFBDBDBD)
val LightTreeGuide = Color(0xFFB0B0B0)
val LightTextPrimary = Color(0xFF141414)
val LightTextSecondary = Color(0xFF5A5A5A)

// Authentic classic dual-pane neutral carbon/charcoal dark hierarchy (NO navy slate!)
val DarkCanvas = Color(0xFF101010)
val DarkPaneActive = Color(0xFF1E1E1E)
val DarkPaneInactive = Color(0xFF121212)
val DarkRowAlt = Color(0xFF191919)
val DarkRibbon = Color(0xFF262626)
val DarkBorder = Color(0xFF383838)
val DarkTreeGuide = Color(0xFF4D4D4D)
val DarkTextPrimary = Color(0xFFF2F2F2)
val DarkTextSecondary = Color(0xFF9E9E9E)

// AMOLED Pure Black hierarchy
val BlackCanvas = Color(0xFF000000)
val BlackPaneActive = Color(0xFF050505)
val BlackPaneInactive = Color(0xFF000000)
val BlackRowAlt = Color(0xFF0B0B0B)
val BlackRibbon = Color(0xFF161616)
val BlackBorder = Color(0xFF2B2B2B)
val BlackTreeGuide = Color(0xFF3D3D3D)
val BlackTextPrimary = Color(0xFFF5F5F5)
val BlackTextSecondary = Color(0xFF9A9A9A)

// Signature utility highlight accents
val ClassicDestArrowBlue = Color(0xFF33B5E5)
val ClassicDestArrowBlueLight = Color(0xFF0288D1)

// Classic high-contrast file type semantic colors
val TintFolder = Color(0xFFF5B400)
val TintImage = Color(0xFF4CAF50)
val TintVideo = Color(0xFFAB47BC)
val TintAudio = Color(0xFFEC407A)
val TintArchive = Color(0xFFFFA726)
val TintCode = Color(0xFF29B6F6)
val TintPdf = Color(0xFFEF5350)
val TintApk = Color(0xFF7CB342)
val TintDb = Color(0xFF7E57C2)
val TintDoc = Color(0xFF42A5F5)
val TintDanger = Color(0xFFD32F2F)
val TintWarning = Color(0xFFF57C00)
val TintSuccess = Color(0xFF43A047)
