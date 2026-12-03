package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = LenxwaElectric,
    onPrimary = Color(0xFF1A0042),
    primaryContainer = LenxwaDeepViolet,
    onPrimaryContainer = LenxwaSoftLavender,
    secondary = VerifiedEmerald,
    onSecondary = Color(0xFF002116),
    secondaryContainer = VerifiedEmeraldDarkBg,
    onSecondaryContainer = Color(0xFFA7F3D0),
    tertiary = TelegramBlue,
    background = LenxwaDarkBg,
    onBackground = Color(0xFFF3EFFB),
    surface = LenxwaDarkSurface,
    onSurface = Color(0xFFF3EFFB),
    surfaceVariant = LenxwaDarkSurfaceHigh,
    onSurfaceVariant = Color(0xFFC5BDD9),
    outline = Color(0xFF433863),
    outlineVariant = Color(0xFF2B2344),
    error = Color(0xFFFF6B8B),
    onError = Color(0xFF3E0012),
    errorContainer = Color(0xFF5C0A22),
    onErrorContainer = Color(0xFFFFD9E1)
)

private val LightColorScheme = lightColorScheme(
    primary = LenxwaViolet,
    onPrimary = Color.White,
    primaryContainer = LenxwaSoftLavender,
    onPrimaryContainer = LenxwaDeepViolet,
    secondary = VerifiedEmerald,
    onSecondary = Color.White,
    secondaryContainer = VerifiedEmeraldBg,
    onSecondaryContainer = Color(0xFF065F46),
    tertiary = TelegramBlue,
    background = LenxwaLightBg,
    onBackground = Color(0xFF18122B),
    surface = LenxwaLightSurface,
    onSurface = Color(0xFF18122B),
    surfaceVariant = LenxwaLightSurfaceVariant,
    onSurfaceVariant = Color(0xFF594E78),
    outline = Color(0xFFD5CCE8),
    outlineVariant = Color(0xFFEAE4F5),
    error = DangerRose,
    onError = Color.White,
    errorContainer = DangerRoseBg,
    onErrorContainer = Color(0xFF881337)
)

val LenxwaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LenxwaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = LenxwaTypography,
        shapes = LenxwaShapes,
        content = content
    )
}
