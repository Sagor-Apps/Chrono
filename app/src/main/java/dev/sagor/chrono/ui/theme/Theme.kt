package dev.sagor.chrono.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import dev.sagor.chrono.domain.model.AccentPreset
import dev.sagor.chrono.domain.model.ThemeMode

@Composable
fun ChronoTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accentPreset: AccentPreset = AccentPreset.CORAL_INDIGO,
    useDynamicColor: Boolean = true,
    isBangla: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    val isAmoled = themeMode == ThemeMode.AMOLED

    val colorScheme = when {
        useDynamicColor && !isAmoled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        isDark -> darkSchemeForPreset(accentPreset, isAmoled = isAmoled)
        else -> lightSchemeForPreset(accentPreset)
    }.let { scheme ->
        if (isAmoled) {
            scheme.copy(
                background = Color.Black,
                onBackground = Color(0xFFF4F6FC),
                surface = AmoledSurface,
                onSurface = Color(0xFFF4F6FC),
                onSurfaceVariant = Color(0xFFC5CEE3),
                outlineVariant = Color(0xFF283042),
                surfaceContainerLowest = Color.Black,
                surfaceContainerLow = AmoledSurface,
                surfaceContainer = AmoledSurfaceContainer,
                surfaceContainerHigh = AmoledSurfaceContainerHigh
            )
        } else {
            scheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = chronoTypography(isBangla),
        shapes = ChronoShapes
    ) {
        CompositionLocalProvider(
            LocalContentColor provides colorScheme.onBackground,
            content = content
        )
    }
}
