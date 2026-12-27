package com.northfield.cadencecue.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.northfield.cadencecue.domain.ThemeMode

private val DarkStudioScheme = darkColorScheme(
    primary = StudioAmber,
    onPrimary = StudioOnAmber,
    primaryContainer = StudioSlateVariant,
    onPrimaryContainer = StudioAmber,
    secondary = StudioTeal,
    onSecondary = StudioOnTeal,
    secondaryContainer = StudioSlateVariant,
    onSecondaryContainer = StudioTeal,
    tertiary = StudioCueAccent,
    background = StudioSlateBg,
    onBackground = StudioInk,
    surface = StudioSlateBg,
    onSurface = StudioInk,
    surfaceContainerLowest = StudioSlateBg,
    surfaceContainerLow = StudioSlateContainer,
    surfaceContainer = StudioSlateContainer,
    surfaceContainerHigh = StudioSlateVariant,
    surfaceVariant = StudioSlateVariant,
    onSurfaceVariant = StudioInkMuted,
    outline = StudioOutlineDark,
    error = StudioRushedError,
)

private val LightCueScheme = lightColorScheme(
    primary = CueBurntAmber,
    onPrimary = CueOnAmber,
    primaryContainer = CuePaperVariant,
    onPrimaryContainer = CueBurntAmber,
    secondary = CueDeepTeal,
    onSecondary = CueOnTeal,
    secondaryContainer = CuePaperVariant,
    onSecondaryContainer = CueDeepTeal,
    tertiary = CueTealAccent,
    background = CuePaperBg,
    onBackground = CueInk,
    surface = CuePaperBg,
    onSurface = CueInk,
    surfaceContainerLowest = CuePaperContainer,
    surfaceContainerLow = CuePaperContainer,
    surfaceContainer = CuePaperContainer,
    surfaceContainerHigh = CuePaperVariant,
    surfaceVariant = CuePaperVariant,
    onSurfaceVariant = CueInkMuted,
    outline = CueOutlineLight,
    error = CueRushedError,
)

@Composable
fun CadenceCueTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkStudioScheme
        else -> LightCueScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = CadenceTypography,
        content = content,
    )
}
