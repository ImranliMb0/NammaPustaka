package com.nammapustaka.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// ── Brand palette — clean white-first, Linear-inspired ──────
val NpWhite        = Color(0xFFFFFFFF)
val NpBackground   = Color(0xFFF7F7F8)
val NpSurface      = Color(0xFFFFFFFF)
val NpBorder       = Color(0xFFE5E5E7)
val NpTextPrimary  = Color(0xFF0F0F10)
val NpTextSecond   = Color(0xFF6B6B72)
val NpAccent       = Color(0xFF5E5CE6)   // indigo-violet accent
val NpAccentLight  = Color(0xFFEEEDFD)
val NpGreen        = Color(0xFF1AA251)
val NpRed          = Color(0xFFD93526)
val NpAmber        = Color(0xFFF5A623)

// Keep old names for any files that still reference them
val AvailableGreen = NpGreen
val OverdueRed     = NpRed

private val LightColorScheme = lightColorScheme(
    primary            = NpAccent,
    onPrimary          = Color.White,
    primaryContainer   = NpAccentLight,
    onPrimaryContainer = NpAccent,
    secondary          = NpAmber,
    onSecondary        = Color.White,
    secondaryContainer = Color(0xFFFFF4E0),
    onSecondaryContainer = NpAmber,
    background         = NpBackground,
    onBackground       = NpTextPrimary,
    surface            = NpSurface,
    onSurface          = NpTextPrimary,
    surfaceVariant     = NpBackground,
    onSurfaceVariant   = NpTextSecond,
    outline            = NpBorder,
    error              = NpRed,
    onError            = Color.White,
    errorContainer     = Color(0xFFFDECEA),
    onErrorContainer   = NpRed,
    tertiary           = NpGreen,
    tertiaryContainer  = Color(0xFFE3F8EC),
    onTertiaryContainer = NpGreen
)

@Composable
fun NammaPustakaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColorScheme,
        typography  = Typography(),
        content     = content
    )
}