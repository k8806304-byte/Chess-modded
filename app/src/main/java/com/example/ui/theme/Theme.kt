package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme =
  darkColorScheme(
    primary = AmberGold,
    onPrimary = Color(0xFF1E1608),
    primaryContainer = Color(0xFF3E2D12),
    onPrimaryContainer = IvoryText,
    secondary = SageEmerald,
    onSecondary = Color(0xFF0C1E12),
    secondaryContainer = Color(0xFF213327),
    onSecondaryContainer = Color(0xFFD7EEDF),
    background = StudioBgDark,
    onBackground = IvoryText,
    surface = StudioSurfaceDark,
    onSurface = IvoryText,
    surfaceVariant = StudioSurfaceVariantDark,
    onSurfaceVariant = MutedStone,
    outline = StudioOutlineDark,
    error = CheckCrimson,
    onError = Color.White,
  )

private val LightColorScheme =
  lightColorScheme(
    primary = AmberGoldDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF6E3BD),
    onPrimaryContainer = EspressoText,
    secondary = Color(0xFF3C6E49),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD7ECD9),
    onSecondaryContainer = EspressoText,
    background = StudioBgLight,
    onBackground = EspressoText,
    surface = StudioSurfaceLight,
    onSurface = EspressoText,
    surfaceVariant = StudioSurfaceVariantLight,
    onSurfaceVariant = MutedUmber,
    outline = StudioOutlineLight,
    error = CheckCrimson,
    onError = Color.White,
  )

@Composable
fun MirrorChessTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = MirrorChessTypography,
    content = content,
  )
}
