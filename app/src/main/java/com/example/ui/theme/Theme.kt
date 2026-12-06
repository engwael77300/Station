package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

private val DarkColorScheme = darkColorScheme(
    primary = PetroleumTealLight,
    onPrimary = DarkBackground,
    primaryContainer = PetroleumTealContainerDark,
    onPrimaryContainer = PetroleumTealLight,
    secondary = PetrolEmeraldLight,
    onSecondary = DarkBackground,
    secondaryContainer = PetrolEmeraldContainerDark,
    onSecondaryContainer = PetrolEmeraldLight,
    tertiary = DieselAmberLight,
    onTertiary = DarkBackground,
    tertiaryContainer = DieselAmberContainerDark,
    onTertiaryContainer = DieselAmberLight,
    error = AlertCrimsonLight,
    onError = DarkBackground,
    errorContainer = AlertCrimsonContainerDark,
    onErrorContainer = AlertCrimsonLight,
    background = DarkBackground,
    onBackground = DarkText,
    surface = DarkSurface,
    onSurface = DarkText,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkMuted,
    outline = DarkOutline
)

private val LightColorScheme = lightColorScheme(
    primary = PetroleumTeal,
    onPrimary = LightSurface,
    primaryContainer = PetroleumTealContainer,
    onPrimaryContainer = PetroleumTeal,
    secondary = PetrolEmerald,
    onSecondary = LightSurface,
    secondaryContainer = PetrolEmeraldContainer,
    onSecondaryContainer = PetrolEmerald,
    tertiary = DieselAmber,
    onTertiary = LightSurface,
    tertiaryContainer = DieselAmberContainer,
    onTertiaryContainer = DieselAmber,
    error = AlertCrimson,
    onError = LightSurface,
    errorContainer = AlertCrimsonContainer,
    onErrorContainer = AlertCrimson,
    background = LightBackground,
    onBackground = LightText,
    surface = LightSurface,
    onSurface = LightText,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightMuted,
    outline = LightOutline
)

@Composable
fun FuelStationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
