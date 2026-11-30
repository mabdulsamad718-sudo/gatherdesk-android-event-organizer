package com.example.ui.theme

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// GatherDesk Clean Minimal Warm Luxury Palette
val LuxuryWarmIvory = Color(0xFFF8F6F1)
val LuxuryPorcelain = Color(0xFFFFFFFF)
val LuxuryLogoSurface = LuxuryPorcelain
val LuxurySoftCream = Color(0xFFFCFBF8)
val LuxuryStoneSurface = Color(0xFFF2EFE8)
val LuxuryStoneHigh = Color(0xFFE7E2D8)

val LuxuryMidnightNavy = Color(0xFF111827)
val LuxuryMidnightSurface = Color(0xFF1A2234)
val LuxuryOnNavyIvory = Color(0xFFF8F6F1)
val LuxuryChampagne = Color(0xFFD8C49A)
val LuxuryMutedGold = Color(0xFFB89B62)
val LuxuryGoldInk = Color(0xFF8A6C35)

val LuxuryCharcoalInk = Color(0xFF20242C)
val LuxurySecondaryInk = Color(0xFF3E4450)
val LuxuryStoneGrey = Color(0xFF6B6E75)
val LuxuryHairline = Color(0xFFE8E4DC)
val LuxuryOutline = Color(0xFFC9C2B6)

val LuxurySuccess = Color(0xFF1F7A63)
val LuxuryWarning = Color(0xFFA87324)
val LuxuryCritical = Color(0xFFB43C3C)

// Semantic Tokens Mapped to the Warm Minimal Luxury Palette
val SovereignDeepNavy = LuxuryWarmIvory
val SovereignDeepNavyAlt = LuxuryPorcelain
val SovereignLowest = LuxuryPorcelain
val SovereignSurfaceLow = LuxuryStoneSurface
val SovereignDarkSurface = LuxuryPorcelain
val SovereignSurface = LuxuryPorcelain
val SovereignSurfaceHigh = LuxuryStoneSurface
val SovereignElevatedNavy = LuxuryPorcelain
val SovereignSurfaceHighest = LuxuryStoneHigh
val SovereignSurfaceBright = LuxurySoftCream

val SovereignPrimaryGold = LuxuryMidnightNavy
val SovereignChampagneGold = LuxuryGoldInk
val SovereignSatinGold = LuxuryMutedGold
val SovereignOnPrimary = LuxuryOnNavyIvory
val SovereignOnPrimaryContainer = LuxuryCharcoalInk
val SovereignPrimaryFixed = LuxuryChampagne
val SovereignPrimaryFixedDim = LuxuryMutedGold

val SovereignSecondary = LuxurySecondaryInk
val SovereignOnSecondary = LuxuryPorcelain
val SovereignSecondaryContainer = LuxuryStoneSurface
val SovereignOnSecondaryContainer = LuxuryCharcoalInk

val SovereignTertiary = LuxuryGoldInk
val SovereignTertiaryContainer = LuxuryChampagne
val SovereignOnTertiary = LuxuryCharcoalInk

val SovereignOnSurface = LuxuryCharcoalInk
val SovereignIvory = LuxuryCharcoalInk
val SovereignSoftIvory = LuxurySecondaryInk
val SovereignOnSurfaceVariant = LuxuryStoneGrey
val SovereignOutline = LuxuryOutline
val SovereignOutlineVariant = LuxuryHairline

// Functional & Semantic Status Colors
val SovereignSuccess = LuxurySuccess
val SovereignWarning = LuxuryWarning
val SovereignCritical = LuxuryCritical
val SovereignError = LuxuryCritical
val SovereignOnError = LuxuryPorcelain
val SovereignErrorContainer = Color(0xFFFCE8E8)
val SovereignOnErrorContainer = Color(0xFF7A1F1F)

// Pass Studio Variant Surfaces (Custom Event Passes)
val PassGentlemenBg = LuxuryMidnightNavy
val PassLadiesIvory = LuxuryWarmIvory
val PassLadiesSurface = LuxuryPorcelain
val PassLadiesNavy = LuxuryMidnightNavy
val PassLadiesBg = PassLadiesIvory

// Generous page content padding guaranteeing unobstructed bottom scroll clearance
val SovereignPageContentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 84.dp)
