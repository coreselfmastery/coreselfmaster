package com.core.selfmastery.core.design.theme

import androidx.compose.ui.graphics.Color

// ---------------------------------------------------------------------------
// Official CORE SELF MASTERY palette.
//
// Identity: gold on obsidian. The 2026 refresh keeps that soul but moves from
// flat grey-black to a layered, slightly cool obsidian so cards can separate
// themselves with tone alone — no heavy shadows, which matters on a low-end GPU.
// ---------------------------------------------------------------------------

// Brand accents
val PrimaryYellow = Color(0xFFF5C542) // Core Gold — the legacy accent (still pickable)
// v1.0 cool 2026 accents — teal leads by default, gold stays available
val CoreTeal = Color(0xFF2DD4BF)      // Core Teal — the new signature accent
val DeepTeal = Color(0xFF14B8A6)
val CyberCyan = Color(0xFF22D3EE)
val IceBlue = Color(0xFF7DD3FC)
val IndigoGlow = Color(0xFF818CF8)
val VioletNova = Color(0xFFA78BFA)
val DeepGold = Color(0xFFC99A2E)      // pressed / darker gold
val WarmGold = Color(0xFFE9BE55)
val CoreLime = Color(0xFFB8F36B)      // momentum / energy accent option
val MutedGreen = Color(0xFF8FA98A)    // sage — calm / secondary
val WarningAmber = Color(0xFFE8A34A)
val ErrorRed = Color(0xFFD86F69)

// Obsidian (dark) neutrals — layered one step apart so elevation reads by tone
val MidnightBlack = Color(0xFF0A0B0E)      // app background
val NightSurface = Color(0xFF101216)       // base surface
val Charcoal = Color(0xFF191C22)
val CardNight = Color(0xFF171A20)          // surfaceContainer
val NightSurfaceHigh = Color(0xFF20252D)   // surfaceContainerHigh
val NightSurfaceHighest = Color(0xFF282E37)
val NightOutline = Color(0xFF3B434E)
val NightOutlineSoft = Color(0xFF2A3039)

// Dark-theme text
val SoftIvory = Color(0xFFF3EFE4)
val TextNightPrimary = Color(0xFFF3EFE4)
val TextNightSecondary = Color(0xFFA9A79B)

// Day (light) neutrals — warm ivory paper, not clinical white
val DayBackground = Color(0xFFF6F2E9)
val DaySurface = Color(0xFFFFFDF8)
val DaySurfaceLow = Color(0xFFFBF7EF)
val DaySurfaceAlt = Color(0xFFF0EADD)
val DaySurfaceHigh = Color(0xFFE9E2D2)
val DaySurfaceHighest = Color(0xFFE1D9C6)
val DayOutline = Color(0xFFC8C1B0)
val DayOutlineSoft = Color(0xFFDBD4C3)

// Light-theme text
val TextDayPrimary = Color(0xFF17181B)
val TextDaySecondary = Color(0xFF5B5C57)

// Water
val WaterBlue = Color(0xFF5E97B5)
val WaterBlueDeep = Color(0xFF3F6F8C)

// Named accents the owner can pick in Settings. First entry is the default.
val AccentChoices = listOf(
    CoreTeal to "Core Teal",
    CyberCyan to "Cyber Cyan",
    IceBlue to "Ice Blue",
    IndigoGlow to "Indigo",
    VioletNova to "Violet",
    DeepTeal to "Deep Teal",
    PrimaryYellow to "Core Gold",
    WarmGold to "Warm Gold",
    CoreLime to "Core Lime",
    MutedGreen to "Sage Green",
    SoftIvory to "Soft Ivory",
    WarningAmber to "Amber",
    WaterBlue to "Deep Water",
)
