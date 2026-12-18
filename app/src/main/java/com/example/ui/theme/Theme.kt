package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val RoyalBloodDarkScheme = darkColorScheme(
    primary = RoyalBlue,
    onPrimary = SilverCrisp,
    primaryContainer = CinemaSurfaceElevated,
    onPrimaryContainer = SilverCrisp,
    secondary = RoyalGold,
    onSecondary = CinemaNoir,
    secondaryContainer = RoyalGoldSubtle,
    onSecondaryContainer = SilverCrisp,
    tertiary = SubtleGold,
    onTertiary = CinemaNoir,
    background = CinemaNoir,
    onBackground = SilverCrisp,
    surface = CinemaObsidian,
    onSurface = SilverCrisp,
    surfaceVariant = CinemaSurface,
    onSurfaceVariant = SilverText,
    outline = SilverBorder,
    outlineVariant = SilverSurfaceSubtle,
    error = Color(0xFFCF6679),
    onError = SilverCrisp
)

private val RoyalBloodLightScheme = lightColorScheme(
    primary = RoyalBlue,
    onPrimary = IvoryWhite,
    primaryContainer = IvoryLightSurface,
    onPrimaryContainer = CinemaNoir,
    secondary = RoyalGoldDeep,
    onSecondary = IvoryWhite,
    secondaryContainer = RoyalGoldSubtle,
    onSecondaryContainer = RoyalBlueDeep,
    tertiary = SubtleGold,
    onTertiary = CinemaNoir,
    background = IvoryWhite,
    onBackground = CinemaNoir,
    surface = IvoryLightSurface,
    onSurface = CinemaNoir,
    surfaceVariant = ColorTokens.IvoryCardLight,
    onSurfaceVariant = Color(0xFF424856),
    outline = SilverMuted,
    error = Color(0xFFB3261E),
    onError = IvoryWhite
)

private object ColorTokens {
    val IvoryCardLight = Color(0xFFE3DDD0)
}

val RokhouShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun RokhouProTheme(
    isLightIvoryTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (isLightIvoryTheme) RoyalBloodLightScheme else RoyalBloodDarkScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = RokhouTypography,
        shapes = RokhouShapes,
        content = content
    )
}
