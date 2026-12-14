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

private val ClokartLightColorScheme = lightColorScheme(
    primary = IndigoPrimary,
    onPrimary = Color.White,
    primaryContainer = IndigoLight,
    onPrimaryContainer = IndigoOnLight,
    secondary = CoralSecondary,
    onSecondary = Color.White,
    secondaryContainer = CoralContainer,
    onSecondaryContainer = CoralOnContainer,
    tertiary = AmberTertiary,
    onTertiary = Color.White,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = AmberOnContainer,
    background = IvoryBackground,
    onBackground = DarkText,
    surface = PureSurface,
    onSurface = DarkText,
    surfaceVariant = SoftSurfaceVariant,
    onSurfaceVariant = MutedText,
    outline = OutlineSoft,
    error = Color(0xFFD32F2F),
    onError = Color.White
)

private val ClokartDarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = IndigoPrimary,
    onPrimaryContainer = IndigoLight,
    secondary = DarkSecondary,
    onSecondary = Color(0xFF420A00),
    secondaryContainer = Color(0xFF691D0B),
    onSecondaryContainer = CoralContainer,
    tertiary = AmberTertiary,
    onTertiary = Color(0xFF2D1900),
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextMuted,
    outline = Color(0xFF3E3852),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF530000)
)

val ClokartShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ClokartTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) ClokartDarkColorScheme else ClokartLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = ClokartTypography,
        shapes = ClokartShapes,
        content = content
    )
}
