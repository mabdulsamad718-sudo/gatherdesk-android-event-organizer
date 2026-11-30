package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val GatherDeskColorScheme = lightColorScheme(
    primary = LuxuryMidnightNavy,
    onPrimary = LuxuryOnNavyIvory,
    primaryContainer = LuxuryStoneSurface,
    onPrimaryContainer = LuxuryCharcoalInk,
    secondary = LuxuryGoldInk,
    onSecondary = LuxuryPorcelain,
    secondaryContainer = LuxuryChampagne.copy(alpha = 0.25f),
    onSecondaryContainer = LuxuryCharcoalInk,
    tertiary = LuxuryMutedGold,
    onTertiary = LuxuryPorcelain,
    tertiaryContainer = LuxuryStoneSurface,
    onTertiaryContainer = LuxuryCharcoalInk,
    background = LuxuryWarmIvory,
    onBackground = LuxuryCharcoalInk,
    surface = LuxuryPorcelain,
    onSurface = LuxuryCharcoalInk,
    surfaceVariant = LuxuryStoneSurface,
    onSurfaceVariant = LuxuryStoneGrey,
    surfaceContainerLowest = LuxuryPorcelain,
    surfaceContainerLow = LuxurySoftCream,
    surfaceContainer = LuxuryPorcelain,
    surfaceContainerHigh = LuxuryStoneSurface,
    surfaceContainerHighest = LuxuryStoneHigh,
    outline = LuxuryOutline,
    outlineVariant = LuxuryHairline,
    error = SovereignError,
    onError = SovereignOnError,
    errorContainer = SovereignErrorContainer,
    onErrorContainer = SovereignOnErrorContainer
)

val GatherDeskShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun GatherDeskTheme(
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = true
                    isAppearanceLightNavigationBars = true
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = GatherDeskColorScheme,
        typography = GatherDeskTypography,
        shapes = GatherDeskShapes,
        content = content
    )
}
