package dev.sagor.chrono.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import dev.sagor.chrono.domain.model.AccentPreset

val AmoledBackground = Color(0xFF000000)
val AmoledSurface = Color(0xFF0A0C12)
val AmoledSurfaceVariant = Color(0xFF151923)
val AmoledSurfaceContainer = Color(0xFF11151E)
val AmoledSurfaceContainerHigh = Color(0xFF1B202C)

fun Color.isDarkBackground(): Boolean = this.luminance() < 0.45f

fun Color.contrastingForeground(): Color =
    if (luminance() > 0.48f) Color(0xFF0D111A) else Color.White

fun Color.readableOnSurface(isDark: Boolean): Color {
    return if (isDark) {
        if (luminance() < 0.46f) lerp(this, Color.White, 0.56f) else this
    } else {
        if (luminance() > 0.44f) lerp(this, Color.Black, 0.44f) else this
    }
}

fun lightSchemeForPreset(preset: AccentPreset): ColorScheme {
    val primary = Color(preset.primaryArgb)
    val secondary = Color(preset.secondaryArgb)
    val tertiary = Color(0xFF00897B)

    return lightColorScheme(
        primary = primary,
        onPrimary = primary.contrastingForeground(),
        primaryContainer = lerp(Color.White, primary, 0.16f),
        onPrimaryContainer = lerp(primary, Color.Black, 0.56f),
        secondary = secondary,
        onSecondary = secondary.contrastingForeground(),
        secondaryContainer = lerp(Color.White, secondary, 0.16f),
        onSecondaryContainer = lerp(secondary, Color.Black, 0.56f),
        tertiary = tertiary,
        onTertiary = tertiary.contrastingForeground(),
        tertiaryContainer = lerp(Color.White, tertiary, 0.16f),
        onTertiaryContainer = lerp(tertiary, Color.Black, 0.56f),
        background = Color(0xFFF6F8FC),
        onBackground = Color(0xFF10131C),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF10131C),
        surfaceVariant = Color(0xFFEAEEF6),
        onSurfaceVariant = Color(0xFF3E4659),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF3F6FB),
        surfaceContainer = Color(0xFFECEFF7),
        surfaceContainerHigh = Color(0xFFE4E8F2),
        outline = Color(0xFFCBD2E0),
        outlineVariant = Color(0xFFDFE4EE),
        error = Color(0xFFD32F2F),
        onError = Color.White,
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002)
    )
}

fun darkSchemeForPreset(preset: AccentPreset, isAmoled: Boolean): ColorScheme {
    val basePrimary = Color(preset.primaryArgb)
    val primary = lerp(basePrimary, Color.White, 0.48f)
    val baseSecondary = Color(preset.secondaryArgb)
    val secondary = lerp(baseSecondary, Color.White, 0.40f)
    val tertiary = Color(0xFF4DB6AC)
    val surfaceBase = if (isAmoled) AmoledSurface else Color(0xFF141923)

    return darkColorScheme(
        primary = primary,
        onPrimary = Color(0xFF091022),
        primaryContainer = lerp(surfaceBase, basePrimary, 0.42f),
        onPrimaryContainer = lerp(basePrimary, Color.White, 0.86f),
        secondary = secondary,
        onSecondary = Color(0xFF1E0B05),
        secondaryContainer = lerp(surfaceBase, baseSecondary, 0.34f),
        onSecondaryContainer = lerp(baseSecondary, Color.White, 0.86f),
        tertiary = tertiary,
        onTertiary = Color(0xFF00201C),
        tertiaryContainer = lerp(surfaceBase, tertiary, 0.28f),
        onTertiaryContainer = Color(0xFFD9FBF7),
        background = if (isAmoled) AmoledBackground else Color(0xFF0D1118),
        onBackground = Color(0xFFF4F6FC),
        surface = surfaceBase,
        onSurface = Color(0xFFF4F6FC),
        surfaceVariant = if (isAmoled) AmoledSurfaceVariant else Color(0xFF202635),
        onSurfaceVariant = Color(0xFFC5CEE3),
        surfaceContainerLowest = if (isAmoled) AmoledBackground else Color(0xFF0A0D13),
        surfaceContainerLow = if (isAmoled) AmoledSurface else Color(0xFF141923),
        surfaceContainer = if (isAmoled) AmoledSurfaceContainer else Color(0xFF1A202D),
        surfaceContainerHigh = if (isAmoled) AmoledSurfaceContainerHigh else Color(0xFF232A3A),
        outline = Color(0xFF424C63),
        outlineVariant = Color(0xFF272E3F),
        error = Color(0xFFFF6B6B),
        onError = Color(0xFF2B0001),
        errorContainer = Color(0xFF5C1518),
        onErrorContainer = Color(0xFFFFDAD6)
    )
}
