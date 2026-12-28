package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// ROKHOU ALIN — « Saffron Sky » (2026-12): Sapphire / Saffron / Tangerine / Seafoam / Cloud.
// Legacy names are retained to avoid breaking existing screen APIs and tests.

val RoyalBlue = Color(0xFF1E4FC2)
val RoyalBlueDeep = Color(0xFF0B1C46)
val RoyalBlueMid = Color(0xFF2C5FD6)
val RoyalBlueSurface = Color(0xCC12295C)
val RoyalBlueSurfaceLight = Color(0x991C3F86)

val RoyalBlood = RoyalBlue
val RoyalBloodBright = Color(0xFFF2B33D)
val RoyalBloodSubtle = Color(0x38F2B33D)

val RoyalGold = Color(0xFFF2B33D)
val RoyalGoldDeep = Color(0xFFC97F18)
val RoyalGoldSubtle = Color(0x2EF2B33D)

val IvoryWhite = Color(0xFFEAF1F6)
val IvoryLightSurface = Color(0xFFF3F7FA)
val IvoryMuted = Color(0xFFC9D6E6)

val BlueSilver = Color(0xFFA8BDD8)
val BlueSilverBorder = Color(0x4DA8BDD8)
val BlueSilverSubtle = Color(0x1FA8BDD8)

val CinemaNoir = Color(0xFF050B1A)
val CinemaObsidian = Color(0xFF081427)
val CinemaSurface = Color(0xFF11224A)
val CinemaSurfaceElevated = Color(0xFF1A3268)
val CinemaSurfaceGlass = Color(0xD9081427)

val CrimsonDeep = RoyalBlue
val CrimsonRich = RoyalBlueDeep
val CrimsonGlow = RoyalGold
val CrimsonSoft = RoyalGoldSubtle

val SilverCrisp = Color(0xFFF7FAFD)
val SilverText = Color(0xFFD5DEEA)
val SilverMuted = Color(0xFF93A3BA)
val SilverBorder = Color(0x35D5DEEA)
val SilverSurfaceSubtle = Color(0x14D5DEEA)

val SubtleGold = Color(0xFFF2B33D)

val StatusEmerald = Color(0xFF2EC4A0)
val StatusAmber = Color(0xFFF2B33D)
val StatusAlert = Color(0xFFFF6B7A)

// Compatibility aliases mapped to the Saffron Sky palette
val RoyalBluePrimary = RoyalBlue
val RoyalCanvas = CinemaNoir
val RoyalBackdropMid = CinemaObsidian
val RoyalPlayerScrim = Color(0xCC050B1A)
val RoyalPurple = RoyalBlueMid
val RoyalPurpleDeep = RoyalBlueDeep
val RoyalPurpleGlow = RoyalGoldDeep
val RoyalSurface = CinemaSurface
val RoyalSurfaceElevated = CinemaSurfaceElevated
val SkyBlueBright = Color(0xFF7FC8F8)
val SkyBlueGlow = Color(0xFFB9E0FF)
val SkyBlueSoft = Color(0x337FC8F8)
val SoftGold = RoyalGold

object RoyalGradients {
    val MainBackdrop = Brush.verticalGradient(
        colors = listOf(CinemaNoir, CinemaObsidian, Color(0xFF16306A))
    )

    val HeroOverlay = Brush.horizontalGradient(
        colors = listOf(
            CinemaNoir.copy(alpha = 0.96f),
            CinemaObsidian.copy(alpha = 0.78f),
            RoyalBlue.copy(alpha = 0.30f)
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
