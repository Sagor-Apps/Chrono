package dev.sagor.chrono.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Single-pass GPU-cached ambient backdrop with soft colored light orbs and
 * consistent LocalContentColor across Light, Dark, and AMOLED themes.
 */
@Composable
fun GlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val baseBg = MaterialTheme.colorScheme.background
    val isAmoled = baseBg == Color.Black

    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(baseBg)
                .drawWithCache {
                    val orb1 = Brush.radialGradient(
                        colors = listOf(primary.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(size.width * 0.14f, size.height * 0.10f),
                        radius = size.maxDimension * 0.45f
                    )
                    val orb2 = if (!isAmoled) {
                        Brush.radialGradient(
                            colors = listOf(secondary.copy(alpha = 0.11f), Color.Transparent),
                            center = Offset(size.width * 0.88f, size.height * 0.28f),
                            radius = size.maxDimension * 0.42f
                        )
                    } else null
                    val orb3 = if (!isAmoled) {
                        Brush.radialGradient(
                            colors = listOf(tertiary.copy(alpha = 0.09f), Color.Transparent),
                            center = Offset(size.width * 0.35f, size.height * 0.86f),
                            radius = size.maxDimension * 0.48f
                        )
                    } else null

                    onDrawBehind {
                        drawRect(orb1)
                        orb2?.let { drawRect(it) }
                        orb3?.let { drawRect(it) }
                    }
                }
        ) {
            content()
        }
    }
}

/**
 * Lightweight, high-performance glassmorphic container card with translucent fill,
 * crisp luminous border, and zero offscreen shadow layer overhead.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    tintColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    alpha: Float = 0.88f,
    elevation: Dp = 0.dp,
    borderColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.45f
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    val resolvedBorderColor = remember(isDark, outlineColor, borderColor) {
        borderColor ?: if (isDark) Color.White.copy(alpha = 0.11f) else outlineColor.copy(alpha = 0.34f)
    }
    val fillColor = remember(tintColor, alpha) {
        val opaque = if (tintColor.alpha < 0.99f) tintColor.copy(alpha = 1f) else tintColor
        opaque.copy(alpha = alpha.coerceIn(0.6f, 0.98f))
    }
    val effectiveBorderWidth = if (elevation > 0.dp) 0.5.dp else 0.75.dp

    androidx.compose.material3.Surface(
        modifier = modifier,
        shape = shape,
        color = fillColor,
        tonalElevation = elevation,
        shadowElevation = if (isDark || elevation <= 0.dp) 0.dp else (elevation * 0.45f),
        border = androidx.compose.foundation.BorderStroke(effectiveBorderWidth, resolvedBorderColor)
    ) {
        val clickableModifier = if (onClick != null) {
            Modifier.clickable(onClick = onClick)
        } else Modifier
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            Column(modifier = clickableModifier, content = content)
        }
    }
}
