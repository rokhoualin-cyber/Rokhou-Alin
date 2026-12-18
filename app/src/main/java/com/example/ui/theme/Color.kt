package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// ROKHOU DIGITAL PRO — ROYAL BLUE / SKY / PURPLE palette.
// Legacy names are retained to avoid breaking existing screens.
val RoyalBlue = Color(0xFF2456C7)
val RoyalBlueDeep = Color(0xFF183B91)
val RoyalBlueMid = Color(0xFF3975E8)
val RoyalBlueSurface = Color(0xCC356BD5)
val RoyalBlueSurfaceLight = Color(0x993F83EA)
val RoyalBlood = Color(0xFF7652D6)
val RoyalBloodBright = Color(0xFF9B7AF2)
val RoyalBloodSubtle = Color(0x387B5CE1)
val RoyalGold = Color(0xFFF0C65A)
val RoyalGoldDeep = Color(0xFFD9A92F)
val RoyalGoldSubtle = Color(0x2EF0C65A)
val IvoryWhite = Color(0xFFF7FAFF)
val IvoryLightSurface = Color(0xFFEAF1FF)
val IvoryMuted = Color(0xFFD8E5FA)
val BlueSilver = Color(0xFFB9C9E2)
val BlueSilverBorder = Color(0x6697B2D9)
val BlueSilverSubtle = Color(0x3397B2D9)

// Compatibility surface tokens use royal/navy blue, never black.
val CinemaNoir = Color(0xFF18336F)
val CinemaObsidian = Color(0xFF244887)
val CinemaSurface = Color(0xFF315BA0)
val CinemaSurfaceElevated = Color(0xFF416DB5)
val CinemaSurfaceGlass = Color(0xD92D5598)
val CrimsonDeep = Color(0xFF6545C4)
val CrimsonRich = Color(0xFF5535AE)
val CrimsonGlow = Color(0xFF9A7AF0)
val CrimsonSoft = Color(0x337B5CE1)
val SilverCrisp = Color(0xFFF5F8FF)
val SilverText = Color(0xFFD9E4F5)
val SilverMuted = Color(0xFF9FB2D0)
val SilverBorder = Color(0x559FB2D0)
val SilverSurfaceSubtle = Color(0x229FB2D0)
val SubtleGold = Color(0xFFD9B65A)
val StatusEmerald = Color(0xFF2EAD83)
val StatusAmber = Color(0xFFE7A52C)

object RoyalGradients {
    val MainBackdrop = Brush.verticalGradient(
        colors = listOf(Color(0xFFEAF3FF), Color(0xFFDCE8FF), Color(0xFFEAE3FF))
    )
    val HeroOverlay = Brush.horizontalGradient(
        colors = listOf(Color(0xEE173B85), Color(0xBB2456C7), Color(0x667B5CE1))
    )
    val GlassCard = Brush.linearGradient(
        colors = listOf(Color(0xEFFFFFFF), Color(0xDDE8F0FF))
    )
    val BloodAccentCard = Brush.linearGradient(
        colors = listOf(Color(0xFF7652D6), Color(0xFF315BA0))
    )
    val GoldPremiumPill = Brush.horizontalGradient(
        colors = listOf(SubtleGold, Color(0xFFF5D98A))
    )
}
