package com.nikhidev.smstacker.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

private val GuardianDarkColorScheme = darkColorScheme(
    primary = GuardianTeal,
    onPrimary = GuardianOnTeal,
    primaryContainer = Color(0xFF134E4A),
    onPrimaryContainer = Color(0xFF99F6E4),
    secondary = GuardianSky,
    onSecondary = Color(0xFF082F49),
    tertiary = GuardianEmerald,
    background = GuardianNavyBg,
    onBackground = GuardianTextPrimary,
    surface = GuardianSurface,
    onSurface = GuardianTextPrimary,
    surfaceVariant = GuardianSurfaceVariant,
    onSurfaceVariant = GuardianTextSecondary,
    outline = GuardianBorder
)

private val GuardianLightColorScheme = lightColorScheme(
    primary = GuardianTealDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCCFBF1),
    onPrimaryContainer = Color(0xFF134E4A),
    secondary = GuardianSkyDark,
    onSecondary = Color.White,
    tertiary = GuardianEmeraldDark,
    background = GuardianLightBg,
    onBackground = GuardianLightTextPrimary,
    surface = GuardianLightSurface,
    onSurface = GuardianLightTextPrimary,
    surfaceVariant = GuardianLightSurfaceVariant,
    onSurfaceVariant = GuardianLightTextSecondary,
    outline = GuardianLightBorder
)

@Composable
fun SmsTrackerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> GuardianDarkColorScheme
        else -> GuardianLightColorScheme
    }

    val currentDensity = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(
            density = currentDensity.density,
            fontScale = 1f
        )
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
