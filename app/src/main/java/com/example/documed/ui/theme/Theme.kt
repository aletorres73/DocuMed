package com.example.documed.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryGreenDark,
    onPrimary = OnPrimaryGreenDark,
    primaryContainer = PastelGreenDark,
    onPrimaryContainer = OnPastelGreenDark,
    
    secondary = SecondaryBlueDark,
    onSecondary = OnBackgroundDark,
    secondaryContainer = PastelBlueDark,
    onSecondaryContainer = OnPastelBlueDark,
    
    tertiary = AlertOrangeDark,
    onTertiary = OnBackgroundDark,
    tertiaryContainer = PastelOrangeDark,
    onTertiaryContainer = OnPastelOrangeDark,
    
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    
    error = AlertOrangeDark,
    errorContainer = PastelOrangeDark,
    onErrorContainer = OnPastelOrangeDark
)

private val LightColorScheme = lightColorScheme(
    primary = PrimaryGreen,
    onPrimary = OnPrimaryGreen,
    primaryContainer = PastelGreen,
    onPrimaryContainer = OnPastelGreen,
    
    secondary = SecondaryBlue,
    onSecondary = OnSurfaceLight,
    secondaryContainer = PastelBlue,
    onSecondaryContainer = OnPastelBlue,
    
    tertiary = AlertOrange,
    onTertiary = OnSurfaceLight,
    tertiaryContainer = PastelOrange,
    onTertiaryContainer = OnPastelOrange,
    
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    
    error = AlertOrange,
    errorContainer = PastelOrange,
    onErrorContainer = OnPastelOrange
)

@Composable
fun DocuMedTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ModernTypography,
        content = content
    )
}
