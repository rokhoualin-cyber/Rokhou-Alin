package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// ROKHOU ALIN — « Saffron Sky » (2026-12): Sapphire / Saffron / Tangerine / Seafoam / Cloud.
// Legacy names are retained to avoid breaking existing screen APIs and tests.

val RoyalBlue = Color(0xFF123B78)
val RoyalBlueDeep = Color(0xFF0A1E48)
val RoyalBlueMid = Color(0xFF1D4F9C)
val RoyalBlueSurface = Color(0xCC123B78)
val RoyalBlueSurfaceLight = Color(0x991D4F9C)

val RoyalBlood = RoyalBlue
val RoyalBloodBright = Color(0xFFF2B33D)
val RoyalBloodSubtle = Color(0x38F2B33D)

val RoyalGold = Color(0xFFFFD36A)
val RoyalGoldDeep = Color(0xFFD9A53E)
val RoyalGoldSubtle = Color(0x2EFFD36A)

val IvoryWhite = Color(0xFFF4F1E9)
val IvoryLightSurface = Color(0xFFF8F5EE)
val IvoryMuted = Color(0xFFD8D4CA)

val BlueSilver = Color(0xFFAEBBD0)
val BlueSilverBorder = Color(0x4DAEBBD0)
val BlueSilverSubtle = Color(0x1FAEBBD0)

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

val SubtleGold = RoyalGold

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
