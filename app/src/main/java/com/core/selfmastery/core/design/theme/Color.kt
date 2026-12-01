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
// v1.0 cool 2026 accents — teal leads by default; warm/gold accents were
// removed in v1.1 because the owner wants a cool palette with no yellow.
val CoreTeal = Color(0xFF2DD4BF)      // Core Teal — the signature accent
val DeepTeal = Color(0xFF14B8A6)
val CyberCyan = Color(0xFF22D3EE)
val IceBlue = Color(0xFF7DD3FC)
val IndigoGlow = Color(0xFF818CF8)
val VioletNova = Color(0xFFA78BFA)
val SteelBlue = Color(0xFF6B87A6)      // cool tertiary (replaces legacy gold)
val SlateBlue = Color(0xFF8AA6C1)     // cool tertiary tone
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
// v1.1: warm gold/yellow accents retired — cool palette only.
val AccentChoices = listOf(
    CoreTeal to "Core Teal",
    CyberCyan to "Cyber Cyan",
    IceBlue to "Ice Blue",
    IndigoGlow to "Indigo",
    VioletNova to "Violet",
    DeepTeal to "Deep Teal",
    CoreLime to "Core Lime",
    MutedGreen to "Sage Green",
    WaterBlue to "Deep Water",
)
