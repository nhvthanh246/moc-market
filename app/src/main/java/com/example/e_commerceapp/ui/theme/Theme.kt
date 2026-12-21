package com.example.e_commerceapp.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightPalette = lightColorScheme(
    primary = MarketGreen,
    onPrimary = MarketSurface,
    primaryContainer = MarketGreenContainer,
    onPrimaryContainer = MarketDeepEmerald,
    secondary = MarketDeepEmerald,
    onSecondary = MarketSurface,
    secondaryContainer = MarketGreenContainer,
    onSecondaryContainer = MarketDeepEmerald,
    tertiary = MarketAmber,
    onTertiary = MarketOnAmber,
    tertiaryContainer = MarketAmberContainer,
    onTertiaryContainer = MarketOnAmber,
    error = MarketError,
    onError = MarketSurface,
    errorContainer = MarketErrorContainer,
    onErrorContainer = MarketOnErrorContainer,
    background = MarketBackground,
    onBackground = MarketText,
    surface = MarketSurface,
    onSurface = MarketText,
    surfaceVariant = MarketSurfaceVariant,
    onSurfaceVariant = MarketMutedText,
    surfaceTint = MarketGreen,
    surfaceDim = MarketOutline,
    surfaceBright = MarketSurface,
    surfaceContainerLowest = MarketSurface,
    surfaceContainerLow = MarketBackground,
    surfaceContainer = MarketSurfaceVariant,
    surfaceContainerHigh = MarketSurfaceVariant,
    surfaceContainerHighest = MarketOutline,
    inverseSurface = MarketText,
    inverseOnSurface = MarketBackground,
    inversePrimary = MarketDarkGreen,
    outline = MarketOutline,
    outlineVariant = MarketOutlineVariant
)

private val DarkPalette = darkColorScheme(
    primary = MarketDarkGreen,
    onPrimary = MarketDeepEmerald,
    primaryContainer = MarketDarkGreenContainer,
    onPrimaryContainer = MarketGreenContainer,
    secondary = MarketDarkSecondary,
    onSecondary = MarketDeepEmerald,
    secondaryContainer = MarketDarkGreenContainer,
    onSecondaryContainer = MarketGreenContainer,
    tertiary = MarketDarkAmber,
    onTertiary = MarketOnAmber,
    tertiaryContainer = MarketDarkAmberContainer,
    onTertiaryContainer = MarketAmberContainer,
    error = MarketDarkError,
    onError = MarketOnErrorContainer,
    errorContainer = MarketDarkErrorContainer,
    onErrorContainer = MarketErrorContainer,
    background = MarketDarkBackground,
    onBackground = MarketDarkText,
    surface = MarketDarkSurface,
    onSurface = MarketDarkText,
    surfaceVariant = MarketDarkSurfaceVariant,
    onSurfaceVariant = MarketDarkMutedText,
    surfaceTint = MarketDarkGreen,
    surfaceDim = MarketDarkBackground,
    surfaceBright = MarketDarkSurfaceVariant,
    surfaceContainerLowest = MarketDarkBackground,
    surfaceContainerLow = MarketDarkSurface,
    surfaceContainer = MarketDarkSurface,
    surfaceContainerHigh = MarketDarkSurfaceVariant,
    surfaceContainerHighest = MarketDarkOutlineVariant,
    inverseSurface = MarketDarkText,
    inverseOnSurface = MarketDarkBackground,
    inversePrimary = MarketGreen,
    outline = MarketDarkOutline,
    outlineVariant = MarketDarkOutlineVariant
)

val MarketShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

data class MarketSemanticColors(
    val success: Color,
    val onSuccess: Color,
    val confirmedContainer: Color = MarketConfirmedContainer,
    val onConfirmed: Color = MarketOnConfirmed,
    val shippingContainer: Color = MarketShippingContainer,
    val onShipping: Color = MarketOnShipping
)
val LocalMarketSemanticColors = staticCompositionLocalOf {
    MarketSemanticColors(MarketSuccess, MarketSurface)
}

@Composable
fun EcommerceAppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val semantic = if (darkTheme) MarketSemanticColors(
        MarketDarkSuccess, MarketDeepEmerald,
        MarketDarkConfirmedContainer, MarketDarkOnConfirmed,
        MarketDarkShippingContainer, MarketDarkOnShipping
    )
        else MarketSemanticColors(MarketSuccess, MarketSurface)
    CompositionLocalProvider(LocalMarketSemanticColors provides semantic) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkPalette else LightPalette,
            typography = Typography,
            shapes = MarketShapes,
            content = content
        )
    }
}
