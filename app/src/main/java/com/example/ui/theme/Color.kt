package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// =====================================================================
// OFFICIAL PALETTE: ROYAL BLOOD — CINEMATIC NOIR EDITION
// Noir cinématique • Rouge élégant et profond • Argent • Or discret
// =====================================================================

// Core Legacy Constants (preserved for backward API/test compatibility)
val RoyalBlue = Color(0xFF173B8F)
val RoyalBlueDeep = Color(0xFF0E2661)
val RoyalBlueMid = Color(0xFF1D48AD)
val RoyalBlueSurface = Color(0xCC13327A)
val RoyalBlueSurfaceLight = Color(0x991E4AA8)

val RoyalBlood = Color(0xFFA50021)         // Deep Blood Crimson
val RoyalBloodBright = Color(0xFFC81336)   // Focused crimson highlight
val RoyalBloodSubtle = Color(0x38A50021)   // Subtle crimson tint

val RoyalGold = Color(0xFFF5BD32)          // Discreet Royal Gold (logo & subtle accents)
val RoyalGoldDeep = Color(0xFFD19A18)
val RoyalGoldSubtle = Color(0x2EF5BD32)

val IvoryWhite = Color(0xFFF4F1E9)
val IvoryLightSurface = Color(0xFFEDE8DC)
val IvoryMuted = Color(0xFFD8DFEC)

val BlueSilver = Color(0xFFAEBBD0)
val BlueSilverBorder = Color(0x4DAEBBD0)
val BlueSilverSubtle = Color(0x1FAEBBD0)

// Cinematic Noir & Deep Crimson Surface System
val CinemaNoir = Color(0xFF07080D)             // Pure cinematic noir canvas
val CinemaObsidian = Color(0xFF0D0F16)         // Deep obsidian backdrop & sheets
val CinemaSurface = Color(0xFF141822)          // Soft elevated surface
val CinemaSurfaceElevated = Color(0xFF1C2130)  // Interactive cards & pills
val CinemaSurfaceGlass = Color(0xD911141D)     // Frosted translucent obsidian (85%)

val CrimsonDeep = Color(0xFFA50021)            // Elegant deep royal crimson
val CrimsonRich = Color(0xFF7A091F)            // Rich wine crimson depth
val CrimsonGlow = Color(0xFFC81336)            // Focused crimson rim/pill
val CrimsonSoft = Color(0x2AA50021)            // Ambient crimson sheen

val SilverCrisp = Color(0xFFEDF0F6)            // Primary high-contrast silver-white text
val SilverText = Color(0xFFC6CEDC)             // Secondary silver text & icons
val SilverMuted = Color(0xFF8C96A8)            // Muted silver metadata
val SilverBorder = Color(0x2AC6CEDC)           // Ultra-thin soft silver border
val SilverSurfaceSubtle = Color(0x14C6CEDC)    // Subtle silver glass highlight

val SubtleGold = Color(0xFFD9AE44)             // Discreet brushed gold for logo & select details

val StatusEmerald = Color(0xFF2EC486)
val StatusAmber = Color(0xFFF59E0B)

object RoyalGradients {
    val MainBackdrop = Brush.verticalGradient(
        colors = listOf(
            CinemaNoir,
            CinemaObsidian,
            Color(0xFF110A10)
        )
    )

    val HeroOverlay = Brush.horizontalGradient(
        colors = listOf(
            CinemaNoir.copy(alpha = 0.94f),
            CinemaObsidian.copy(alpha = 0.78f),
            CrimsonRich.copy(alpha = 0.34f)
        )
    )

    val GlassCard = Brush.linearGradient(
        colors = listOf(
            CinemaSurfaceElevated.copy(alpha = 0.78f),
            CinemaObsidian.copy(alpha = 0.88f)
        )
    )

    val BloodAccentCard = Brush.linearGradient(
        colors = listOf(
            CrimsonRich.copy(alpha = 0.86f),
            CinemaObsidian.copy(alpha = 0.94f)
        )
    )

    val GoldPremiumPill = Brush.horizontalGradient(
        colors = listOf(
            SubtleGold,
            Color(0xFFE5C469)
        )
    )
}
