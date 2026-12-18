package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val RokhouRoyalBlueScheme = lightColorScheme(
    primary = RoyalBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9E7FF),
    onPrimaryContainer = RoyalBlueDeep,
    secondary = Color(0xFF7652D6),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE9E1FF),
    onSecondaryContainer = Color(0xFF49308F),
    tertiary = SubtleGold,
    onTertiary = Color(0xFF44330B),
    background = Color(0xFFEAF3FF),
    onBackground = Color(0xFF18336F),
    surface = Color(0xFFF7FAFF),
    onSurface = Color(0xFF203B70),
    surfaceVariant = Color(0xFFE0EAFA),
    onSurfaceVariant = Color(0xFF526A91),
    outline = Color(0xFF9FB2D0),
    outlineVariant = Color(0xFFD0DDF0),
    error = Color(0xFFB3265A),
    onError = Color.White
)

val RokhouShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

@Composable
fun RokhouProTheme(
    isLightIvoryTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    // Both legacy theme modes intentionally resolve to the approved bright blue/purple identity.
    MaterialTheme(
        colorScheme = RokhouRoyalBlueScheme,
        typography = RokhouTypography,
        shapes = RokhouShapes,
        content = content
    )
}
