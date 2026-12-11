package com.example.cashia.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val LightColorScheme = lightColorScheme(
    primary = Color(0xFF2196F3),          // Anchor Blue
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6ECFF),
    onPrimaryContainer = Color(0xFF062C4E),

    secondary = Color(0xFF5C7AEA),        // Periwinkle Blue bridge between primary & tertiary
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE3EAFF),
    onSecondaryContainer = Color(0xFF13235A),

    tertiary = Color(0xFF4274D9),         // Deep Royal / Cobalt Blue
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDCE6FF),
    onTertiaryContainer = Color(0xFF0C2259),

    error = Color(0xFFD9385A),            // Crimson-rose tuned to cool slate backgrounds
    onError = Color.White,
    errorContainer = Color(0xFFFFDFE6),
    onErrorContainer = Color(0xFF4A0818),

    background = Color(0xFFF6F9FC),       // Cool blue-tinted off-white canvas
    onBackground = Color(0xFF0D172A),     // Deep midnight navy text
    surface = Color.White.copy(alpha = 0.9f), // Glass card base
    onSurface = Color(0xFF0D172A),

    surfaceVariant = Color(0xFFDAE4F2),   // Subtle blue-slate glass border
    onSurfaceVariant = Color(0xFF52627A),
    outline = Color(0xFF94A8C4),
    outlineVariant = Color(0xFFCBD6E6),
)

val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF2196F3),          // Anchor Blue
    onPrimary = Color(0xFF061E36),        // Dark navy for strong contrast on #2196F3
    primaryContainer = Color(0xFF0D3B66),
    onPrimaryContainer = Color(0xFFD6ECFF),

    secondary = Color(0xFF6B8CEF),        // Soft cobalt-periwinkle bridge
    onSecondary = Color(0xFF0B1738),
    secondaryContainer = Color(0xFF1D326B),
    onSecondaryContainer = Color(0xFFE3EAFF),

    tertiary = Color(0xFF4274D9),         // Deep Royal / Cobalt Blue
    onTertiary = Color(0xFF09193A),       // Dark navy matching tertiary hue
    tertiaryContainer = Color(0xFF18326E),
    onTertiaryContainer = Color(0xFFDCE6FF),

    error = Color(0xFFF4607A),            // Soft coral-rose that avoids clashing with cobalt
    onError = Color(0xFF3B0612),
    errorContainer = Color(0xFF631224),
    onErrorContainer = Color(0xFFFFDFE6),

    background = Color(0xFF070B14),       // Deep navy-black canvas
    onBackground = Color(0xFFF0F5FC),
    surface = Color(0xFF131D31),          // Elevated slate-navy glass surface
    onSurface = Color(0xFFF0F5FC),

    surfaceVariant = Color(0xFF243452),   // Dark glass stroke/border
    onSurfaceVariant = Color(0xFF8FA3C2),
    outline = Color(0xFF4B6082),
    outlineVariant = Color(0xFF1E2C45),
)

val WidgetBackground = Color(0xFF0B1324)
val WidgetCard = Color(0xFF15223B)

val IncomeGreenLight = Color(0xFF034E27)
val IncomeGreenDark = Color(0xFF034E27)

val LocalIncomeColor = staticCompositionLocalOf { IncomeGreenLight }

val WarningOrange = Color(0xFFFA8231)
val OnTrackGreen =
    Color(0xFF43E97B)   // LocalIncomeColor (0xFF034E27) is too dark for bars on the dark scheme
