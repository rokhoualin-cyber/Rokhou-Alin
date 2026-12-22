package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// ROKHOU GOLDEN — Royal Blue / Black / Gold cinematic identity.
// Legacy names are retained to avoid breaking existing screen APIs.

val RoyalBlue = Color(0xFF123B78)
val RoyalBlueDeep = Color(0xFF07182F)
val RoyalBlueMid = Color(0xFF1D559B)
val RoyalBlueSurface = Color(0xCC102D55)
val RoyalBlueSurfaceLight = Color(0x991B477A)

val RoyalBlood = RoyalBlue
val RoyalBloodBright = Color(0xFFFFD36A)
val RoyalBloodSubtle = Color(0x38D9AE44)

val RoyalGold = Color(0xFFFFD36A)
val RoyalGoldDeep = Color(0xFFC18A2B)
val RoyalGoldSubtle = Color(0x2EFFD36A)

val IvoryWhite = Color(0xFFF4F1E9)
val IvoryLightSurface = Color(0xFFEDE8DC)
val IvoryMuted = Color(0xFFD8DFEC)

val BlueSilver = Color(0xFFAEBBD0)
val BlueSilverBorder = Color(0x4DAEBBD0)
val BlueSilverSubtle = Color(0x1FAEBBD0)

val CinemaNoir = Color(0xFF05080E)
val CinemaObsidian = Color(0xFF091321)
val CinemaSurface = Color(0xFF101F32)
val CinemaSurfaceElevated = Color(0xFF172B43)
val CinemaSurfaceGlass = Color(0xD9091728)

val CrimsonDeep = RoyalBlue
val CrimsonRich = RoyalBlueDeep
val CrimsonGlow = RoyalGold
val CrimsonSoft = RoyalGoldSubtle

val SilverCrisp = Color(0xFFF3F5F8)
val SilverText = Color(0xFFD0D7E2)
val SilverMuted = Color(0xFF929EAE)
val SilverBorder = Color(0x35D0D7E2)
val SilverSurfaceSubtle = Color(0x14D0D7E2)

val SubtleGold = Color(0xFFE6B94F)

val StatusEmerald = Color(0xFF2EC486)
val StatusAmber = Color(0xFFF59E0B)
val StatusAlert = Color(0xFFCF6679)

// Compatibility aliases mapped to the Royal Blue / Black / Gold palette
val RoyalBluePrimary = RoyalBlue
val RoyalCanvas = CinemaNoir
val RoyalBackdropMid = CinemaObsidian
val RoyalPlayerScrim = Color(0xCC05080E)
val RoyalPurple = RoyalBlueMid
val RoyalPurpleDeep = RoyalBlueDeep
val RoyalPurpleGlow = RoyalGoldDeep
val RoyalSurface = CinemaSurface
val RoyalSurfaceElevated = CinemaSurfaceElevated
val SkyBlueBright = Color(0xFF5FA8FF)
val SkyBlueGlow = Color(0xFF8CC4FF)
val SkyBlueSoft = Color(0x335FA8FF)
val SoftGold = RoyalGold

object RoyalGradients {
    val MainBackdrop = Brush.verticalGradient(
        colors = listOf(CinemaNoir, CinemaObsidian, Color(0xFF102746))
    )

    val HeroOverlay = Brush.horizontalGradient(
        colors = listOf(
            CinemaNoir.copy(alpha = 0.96f),
            CinemaObsidian.copy(alpha = 0.78f),
            RoyalBlue.copy(alpha = 0.28f)
        )
    )

    val GlassCard = Brush.linearGradient(
        colors = listOf(
            CinemaSurfaceElevated.copy(alpha = 0.72f),
            CinemaObsidian.copy(alpha = 0.88f)
        )
    )

    val BloodAccentCard = Brush.linearGradient(
        colors = listOf(
            RoyalBlueDeep.copy(alpha = 0.92f),
            CinemaObsidian.copy(alpha = 0.96f)
        )
    )

    val GoldPremiumPill = Brush.horizontalGradient(
        colors = listOf(RoyalGoldDeep, RoyalGold)
    )
}
