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
    primary = StudioDarkPrimary,
    onPrimary = StudioDarkOnPrimary,
    primaryContainer = StudioDarkPrimaryContainer,
    onPrimaryContainer = StudioDarkOnPrimaryContainer,
    secondary = StudioDarkSecondary,
    onSecondary = StudioDarkOnSecondary,
    secondaryContainer = StudioDarkSecondaryContainer,
    onSecondaryContainer = StudioDarkOnSecondaryContainer,
    tertiary = BrandCueAmber,
    onTertiary = StudioDarkOnPrimary,
    background = StudioDarkBg,
    onBackground = StudioDarkOnSurface,
    surface = StudioDarkBg,
    onSurface = StudioDarkOnSurface,
    surfaceContainer = StudioDarkSurface,
    surfaceVariant = StudioDarkSurfaceVariant,
    onSurfaceVariant = StudioDarkOnSurfaceVariant,
    error = StudioDarkError,
    onError = StudioDarkOnError,
    outline = StudioDarkOutline,
)

private val LightCueScheme = lightColorScheme(
    primary = CueLightPrimary,
    onPrimary = CueLightOnPrimary,
    primaryContainer = CueLightPrimaryContainer,
    onPrimaryContainer = CueLightOnPrimaryContainer,
    secondary = CueLightSecondary,
    onSecondary = CueLightOnSecondary,
    secondaryContainer = CueLightSecondaryContainer,
    onSecondaryContainer = CueLightOnSecondaryContainer,
    tertiary = BrandStudioTeal,
    onTertiary = CueLightOnSecondary,
    background = CueLightBg,
    onBackground = CueLightOnSurface,
    surface = CueLightBg,
    onSurface = CueLightOnSurface,
    surfaceContainer = CueLightSurface,
    surfaceVariant = CueLightSurfaceVariant,
    onSurfaceVariant = CueLightOnSurfaceVariant,
    error = CueLightError,
    onError = CueLightOnError,
    outline = CueLightOutline,
)

@Composable
fun CadenceCueTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    useDynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val context = LocalContext.current
    val scheme = if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (darkTheme) DarkStudioScheme else LightCueScheme
    }

    MaterialTheme(
        colorScheme = scheme,
        typography = CadenceTypography,
        content = content,
    )
}
