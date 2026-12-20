package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class TrackerSemanticColors(
    val good: Color,
    val goodContainer: Color,
    val intermediate: Color,
    val intermediateContainer: Color,
    val poor: Color,
    val poorContainer: Color,
    val missing: Color,
    val analytics: Color,
    val analyticsContainer: Color,
    val trackingBlue: Color,
    val trackingBlueContainer: Color
) {
    fun forBowelScore(score: Int?): Color = when {
        score == null -> missing
        score >= 70 -> good
        score >= 45 -> intermediate
        else -> poor
    }

    fun containerForBowelScore(score: Int?): Color = when {
        score == null -> Color.Transparent
        score >= 70 -> goodContainer
        score >= 45 -> intermediateContainer
        else -> poorContainer
    }

    fun forUlcerSeverity(severity: String?): Color = when (severity) {
        null -> missing
        "NONE" -> good
        "MILD" -> intermediate
        "MODERATE" -> poor.copy(alpha = 0.85f)
        "SEVERE" -> poor
        else -> missing
    }
}

private val LightSemanticColors = TrackerSemanticColors(
    good = GoodGreenLight,
    goodContainer = GoodGreenContainerLight,
    intermediate = AmberMidLight,
    intermediateContainer = AmberMidContainerLight,
    poor = PoorRedLight,
    poorContainer = PoorRedContainerLight,
    missing = MissingSlateLight,
    analytics = PurpleAnalyticsLight,
    analyticsContainer = PurpleContainerLight,
    trackingBlue = TealPrimaryLight,
    trackingBlueContainer = TealPrimaryContainerLight
)

private val DarkSemanticColors = TrackerSemanticColors(
    good = GoodGreenDark,
    goodContainer = GoodGreenContainerDark,
    intermediate = AmberMidDark,
    intermediateContainer = AmberMidContainerDark,
    poor = PoorRedDark,
    poorContainer = PoorRedContainerDark,
    missing = MissingSlateDark,
    analytics = PurpleAnalyticsDark,
    analyticsContainer = PurpleContainerDark,
    trackingBlue = TealPrimaryDark,
    trackingBlueContainer = TealPrimaryContainerDark
)

val LocalTrackerColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme = lightColorScheme(
    primary = TealPrimaryLight,
    onPrimary = OnTealPrimaryLight,
    primaryContainer = TealPrimaryContainerLight,
    onPrimaryContainer = OnTealPrimaryContainerLight,
    secondary = PurpleAnalyticsLight,
    onSecondary = OnPurpleAnalyticsLight,
    secondaryContainer = PurpleContainerLight,
    onSecondaryContainer = OnPurpleContainerLight,
    tertiary = GoodGreenLight,
    error = PoorRedLight,
    errorContainer = PoorRedContainerLight,
    background = BackgroundLight,
    onBackground = OnSurfaceLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight
)

private val DarkColorScheme = darkColorScheme(
    primary = TealPrimaryDark,
    onPrimary = OnTealPrimaryDark,
    primaryContainer = TealPrimaryContainerDark,
    onPrimaryContainer = OnTealPrimaryContainerDark,
    secondary = PurpleAnalyticsDark,
    onSecondary = OnPurpleAnalyticsDark,
    secondaryContainer = PurpleContainerDark,
    onSecondaryContainer = OnPurpleContainerDark,
    tertiary = GoodGreenDark,
    error = PoorRedDark,
    errorContainer = PoorRedContainerDark,
    background = BackgroundDark,
    onBackground = OnSurfaceDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun GutUlcerTrackerTheme(
    themeMode: String = "SYSTEM",
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        "LIGHT" -> false
        "DARK" -> true
        else -> isSystemInDarkTheme()
    }
    val colors = if (darkTheme) DarkColorScheme else LightColorScheme
    val semantic = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalTrackerColors provides semantic) {
        MaterialTheme(
            colorScheme = colors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}

object TrackerTheme {
    val semantic: TrackerSemanticColors
        @Composable get() = LocalTrackerColors.current
}
