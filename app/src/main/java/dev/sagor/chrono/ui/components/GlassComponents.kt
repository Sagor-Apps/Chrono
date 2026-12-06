package dev.sagor.chrono.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.sagor.chrono.ui.theme.SaxIcon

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
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.45f
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    val borderColor = remember(isDark, outlineColor) {
        if (isDark) Color.White.copy(alpha = 0.16f) else outlineColor.copy(alpha = 0.65f)
    }
    val fillColor = remember(tintColor, alpha) {
        val opaque = if (tintColor.alpha < 0.99f) tintColor.copy(alpha = 1f) else tintColor
        opaque.copy(alpha = alpha.coerceIn(0.6f, 0.98f))
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(fillColor)
            .border(width = 1.dp, color = borderColor, shape = shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(onClick = onClick)
                } else Modifier
            )
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            Column(content = content)
        }
    }
}

data class ChronoBottomNavItem(
    val id: String,
    val label: String,
    @DrawableRes val iconRes: Int,
    val testTag: String
)

/**
 * Cute floating glassmorphic pill bottom navigation bar tuned cleanly for 4 tabs.
 */
@Composable
fun ChronoGlassBottomBar(
    items: List<ChronoBottomNavItem>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.45f
    val primary = MaterialTheme.colorScheme.primary

    val barShape = RoundedCornerShape(30.dp)
    val glassFill = remember(isDark, MaterialTheme.colorScheme.surfaceContainerHigh) {
        if (isDark) {
            Color(0xFF171C28).copy(alpha = 0.94f)
        } else {
            Color.White.copy(alpha = 0.93f)
        }
    }
    val glassBorder = remember(isDark, primary) {
        if (isDark) Color.White.copy(alpha = 0.16f) else primary.copy(alpha = 0.16f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(barShape)
                .background(glassFill)
                .border(BorderStroke(1.dp, glassBorder), barShape)
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { item ->
                    val selected = item.id == selectedId
                    val pillColor by animateColorAsState(
                        targetValue = if (selected) primary else Color.Transparent,
                        animationSpec = tween(200),
                        label = "nav_pill_color"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.08f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "nav_icon_scale"
                    )
                    val contentTint by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(180),
                        label = "nav_tint"
                    )

                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(CircleShape)
                            .background(pillColor)
                            .clickable { onSelect(item.id) }
                            .padding(horizontal = if (selected) 15.dp else 13.dp)
                            .testTag(item.testTag),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        SaxIcon(
                            resId = item.iconRes,
                            contentDescription = item.label,
                            tint = contentTint,
                            modifier = Modifier
                                .size(20.dp)
                                .scale(iconScale)
                        )
                        AnimatedVisibility(
                            visible = selected,
                            enter = fadeIn(tween(180)) + expandHorizontally(
                                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy)
                            ),
                            exit = fadeOut(tween(140)) + shrinkHorizontally()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = contentTint,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
