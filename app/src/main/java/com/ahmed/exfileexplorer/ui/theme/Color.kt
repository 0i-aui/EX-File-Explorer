package com.ahmed.exfileexplorer.ui.theme

import androidx.compose.ui.graphics.Color

enum class AppThemeMode(val label: String) {
    LIGHT("Light"),
    DARK("Dark"),
    BLACK("AMOLED Black")
}

enum class AccentPreset(val key: String, val label: String, val lightPrimary: Color, val darkPrimary: Color) {
    COBALT("cobalt", "Cobalt Blue", Color(0xFF1A6EF5), Color(0xFF5B9DFF)),
    TEAL("teal", "Nordic Teal", Color(0xFF0D8B8B), Color(0xFF3FD0D0)),
    EMERALD("emerald", "Emerald", Color(0xFF15803D), Color(0xFF4ADE80)),
    AMBER("amber", "Warm Amber", Color(0xFFC27100), Color(0xFFFBBF24)),
    CORAL("coral", "Coral", Color(0xFFD04141), Color(0xFFFF7A7A)),
    INDIGO("indigo", "Indigo", Color(0xFF4F46E5), Color(0xFF8C85FF))
}

// Light Nordic-Slate surface hierarchy
val LightCanvas = Color(0xFFF1F4F8)
val LightPaneActive = Color(0xFFFFFFFF)
val LightPaneInactive = Color(0xFFEAEFF5)
val LightRowAlt = Color(0xFFF7F9FC)
val LightRibbon = Color(0xFFE4EBF3)
val LightBorder = Color(0xFFD1DAE6)
val LightTreeGuide = Color(0xFFCBD5E1)
val LightTextPrimary = Color(0xFF0F172A)
val LightTextSecondary = Color(0xFF475569)

// Dark Slate surface hierarchy
val DarkCanvas = Color(0xFF0E131B)
val DarkPaneActive = Color(0xFF151C27)
val DarkPaneInactive = Color(0xFF0B0F16)
val DarkRowAlt = Color(0xFF121822)
val DarkRibbon = Color(0xFF101620)
val DarkBorder = Color(0xFF232F42)
val DarkTreeGuide = Color(0xFF2D3B50)
val DarkTextPrimary = Color(0xFFE6EDF7)
val DarkTextSecondary = Color(0xFF94A3B8)

// AMOLED Pure Black surface hierarchy
val BlackCanvas = Color(0xFF000000)
val BlackPaneActive = Color(0xFF0A0D12)
val BlackPaneInactive = Color(0xFF030406)
val BlackRowAlt = Color(0xFF050709)
val BlackRibbon = Color(0xFF07090D)
val BlackBorder = Color(0xFF1B2430)
val BlackTreeGuide = Color(0xFF263244)
val BlackTextPrimary = Color(0xFFF1F5F9)
val BlackTextSecondary = Color(0xFF8B99AE)

// File type semantic colors
val TintFolder = Color(0xFFE5A024)
val TintImage = Color(0xFF10B981)
val TintVideo = Color(0xFF8B5CF6)
val TintAudio = Color(0xFFEC4899)
val TintArchive = Color(0xFFF59E0B)
val TintCode = Color(0xFF0EA5E9)
val TintPdf = Color(0xFFEF4444)
val TintApk = Color(0xFF22C55E)
val TintDb = Color(0xFF6366F1)
val TintDoc = Color(0xFF3B82F6)
val TintDanger = Color(0xFFDC2626)
val TintWarning = Color(0xFFD97706)
val TintSuccess = Color(0xFF16A34A)
