package com.bindasb.thunderfiles.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.bindasb.thunderfiles.model.AppSettings
import com.bindasb.thunderfiles.model.ExpressiveAccent
import com.bindasb.thunderfiles.model.ThemeMode

@Composable
fun ThunderFilesTheme(
    settings: AppSettings,
    content: @Composable () -> Unit
) {
    val darkTheme = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val context = LocalContext.current
    var colorScheme = when {
        settings.useMonet && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> when (settings.accent) {
            ExpressiveAccent.THUNDER_PULSE -> darkColorScheme(
                primary = ThunderPrimaryDark,
                secondary = ThunderSecondaryDark,
                tertiary = ThunderTertiaryDark,
                surface = Color(0xFF10121C),
                surfaceContainer = Color(0xFF181B2A),
                surfaceContainerHigh = Color(0xFF21263B)
            )
            ExpressiveAccent.EMERALD_SURGE -> darkColorScheme(
                primary = EmeraldPrimaryDark,
                secondary = EmeraldSecondaryDark,
                surface = Color(0xFF0D1514),
                surfaceContainer = Color(0xFF142220),
                surfaceContainerHigh = Color(0xFF1C2F2C)
            )
            ExpressiveAccent.SUNSET_BLOOM -> darkColorScheme(
                primary = SunsetPrimaryDark,
                secondary = SunsetSecondaryDark,
                surface = Color(0xFF181016),
                surfaceContainer = Color(0xFF251722),
                surfaceContainerHigh = Color(0xFF33202F)
            )
        }
        else -> when (settings.accent) {
            ExpressiveAccent.THUNDER_PULSE -> lightColorScheme(
                primary = ThunderPrimaryLight,
                secondary = ThunderSecondaryLight,
                tertiary = ThunderTertiaryLight,
                surface = Color(0xFFF6F7FF),
                surfaceContainer = Color(0xFFECEEFF),
                surfaceContainerHigh = Color(0xFFE2E5FF)
            )
            ExpressiveAccent.EMERALD_SURGE -> lightColorScheme(
                primary = EmeraldPrimaryLight,
                secondary = EmeraldSecondaryLight,
                surface = Color(0xFFF2FBF9),
                surfaceContainer = Color(0xFFE3F6F1),
                surfaceContainerHigh = Color(0xFFD4EFE8)
            )
            ExpressiveAccent.SUNSET_BLOOM -> lightColorScheme(
                primary = SunsetPrimaryLight,
                secondary = SunsetSecondaryLight,
                surface = Color(0xFFFFF5F8),
                surfaceContainer = Color(0xFFFDE8F0),
                surfaceContainerHigh = Color(0xFFFAD8E6)
            )
        }
    }

    if (darkTheme && settings.amoledDark) {
        colorScheme = colorScheme.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceContainer = Color(0xFF0D0E12),
            surfaceContainerHigh = Color(0xFF161820)
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ExpressiveTypography,
        shapes = ExpressiveShapes,
        content = content
    )
}
