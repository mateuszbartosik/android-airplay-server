package io.github.jqssun.airplay.ui.tvos

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle

/**
 * Material theme used on TV so the reused Material screens (settings, video controls)
 * match the tvOS look: dark neutral surfaces, white as the accent, Inter everywhere.
 */
private val TvosColorScheme = darkColorScheme(
    primary = Color.White,
    onPrimary = TvosColors.OnFocused,
    primaryContainer = Color(0xFF2C2C34),
    onPrimaryContainer = Color.White,
    inversePrimary = TvosColors.OnFocused,
    secondary = TvosColors.Blue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF34343D),
    onSecondaryContainer = Color.White,
    tertiary = TvosColors.Green,
    onTertiary = Color.Black,
    background = TvosColors.Background,
    onBackground = Color.White,
    surface = TvosColors.Panel,
    onSurface = Color.White,
    surfaceVariant = TvosColors.PanelRaised,
    onSurfaceVariant = Color(0xFFA3A3AD),
    surfaceTint = Color.Transparent,
    inverseSurface = Color.White,
    inverseOnSurface = TvosColors.OnFocused,
    error = TvosColors.Red,
    onError = Color.White,
    outline = Color(0xFF4A4A54),
    outlineVariant = Color(0xFF2E2E36),
    scrim = Color.Black,
    surfaceBright = Color(0xFF34343D),
    surfaceDim = TvosColors.Background,
    surfaceContainerLowest = Color(0xFF0E0E12),
    surfaceContainerLow = Color(0xFF141419),
    surfaceContainer = TvosColors.Panel,
    surfaceContainerHigh = Color(0xFF1E1E25),
    surfaceContainerHighest = TvosColors.PanelRaised,
)

private fun TextStyle.inter() = copy(fontFamily = TvosFont)

private val TvosTypography = Typography().let { t ->
    Typography(
        displayLarge = t.displayLarge.copy(fontFamily = TvosDisplayFont),
        displayMedium = t.displayMedium.copy(fontFamily = TvosDisplayFont),
        displaySmall = t.displaySmall.copy(fontFamily = TvosDisplayFont),
        headlineLarge = t.headlineLarge.inter(),
        headlineMedium = t.headlineMedium.inter(),
        headlineSmall = t.headlineSmall.inter(),
        titleLarge = t.titleLarge.inter(),
        titleMedium = t.titleMedium.inter(),
        titleSmall = t.titleSmall.inter(),
        bodyLarge = t.bodyLarge.inter(),
        bodyMedium = t.bodyMedium.inter(),
        bodySmall = t.bodySmall.inter(),
        labelLarge = t.labelLarge.inter(),
        labelMedium = t.labelMedium.inter(),
        labelSmall = t.labelSmall.inter(),
    )
}

@Composable
fun TvosMaterialTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = TvosColorScheme, typography = TvosTypography, content = content)
}
