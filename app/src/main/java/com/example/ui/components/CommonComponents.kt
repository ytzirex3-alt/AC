package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ClarkCobalt
import com.example.ui.theme.ClarkCobaltHighlight
import com.example.ui.theme.ClarkCobaltShadow
import com.example.ui.theme.ClarkYellow
import com.example.ui.theme.ClarkYellowInk
import com.example.ui.theme.ClarkYellowShadow
import java.text.NumberFormat
import java.util.Locale

/**
 * Signature Clark / retro-pixel stepped corner shape (one notched square cut per corner).
 */
class PixelNotchShape(private val notch: Dp = 3.dp) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val n = with(density) { notch.toPx() }.coerceAtMost(minOf(size.width, size.height) / 4f)
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(n, 0f)
            lineTo(w - n, 0f)
            lineTo(w - n, n)
            lineTo(w, n)
            lineTo(w, h - n)
            lineTo(w - n, h - n)
            lineTo(w - n, h)
            lineTo(n, h)
            lineTo(n, h - n)
            lineTo(0f, h - n)
            lineTo(0f, n)
            lineTo(n, n)
            close()
        }
        return Outline.Generic(path)
    }
}

/**
 * Clean Clark pixel-bordered card with subtle bottom depth lip.
 */
@Composable
fun ObsidianCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    content: @Composable ColumnScope.() -> Unit
) {
    val outerShape = PixelNotchShape(3.dp)
    val innerShape = PixelNotchShape(2.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(outerShape)
            .background(borderColor)
            .padding(start = 2.dp, end = 2.dp, top = 2.dp, bottom = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(innerShape)
                .background(containerColor)
                .padding(14.dp),
            content = content
        )
    }
}

/**
 * Exact Clark / Minecraft chunky 3D pixel button with stepped corners, top sheen, and bottom shadow lip.
 */
@Composable
fun BlockActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    baseColor: Color = ClarkCobalt,
    topHighlight: Color = ClarkCobaltHighlight,
    bottomShadow: Color = ClarkCobaltShadow,
    contentColor: Color = Color.White,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val fill = if (enabled) baseColor else MaterialTheme.colorScheme.surfaceVariant
    val sheen = if (enabled) topHighlight else MaterialTheme.colorScheme.outline
    val lip = if (enabled) bottomShadow else MaterialTheme.colorScheme.outlineVariant
    val shape = PixelNotchShape(3.dp)

    Box(
        modifier = modifier
            .height(50.dp)
            .clip(shape)
            .background(lip)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(bottom = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(PixelNotchShape(2.dp))
                .background(sheen)
                .padding(top = 3.dp)
                .background(fill)
        )
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

/**
 * Outlined crisp white pixel square icon button (matches top header controls in Clark screenshot).
 */
@Composable
fun PixelSquareButton(
    onClick: () -> Unit,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    backgroundColor: Color = MaterialTheme.colorScheme.surface,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val shape = PixelNotchShape(3.dp)
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(shape)
            .background(borderColor)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 2.dp, end = 2.dp, top = 2.dp, bottom = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(PixelNotchShape(2.dp))
                .background(backgroundColor),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}

/**
 * Signature Clark section header: vertical cobalt bar beside bold VIP Hala title.
 */
@Composable
fun PixelSectionHeader(
    title: String,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(20.dp)
                    .background(accentColor)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailing != null) {
            trailing()
        }
    }
}

/**
 * Exact twin of Clark's sunny yellow hero studio banner card.
 */
@Composable
fun PixelHeroBanner(
    title: String,
    subtitle: String,
    badgeLabel: String,
    icon: ImageVector,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = ClarkYellow,
    shadowColor: Color = ClarkYellowShadow,
    inkColor: Color = ClarkYellowInk
) {
    val shape = PixelNotchShape(4.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(shadowColor)
            .clickable(role = Role.Button, onClick = onActionClick)
            .padding(bottom = 5.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(PixelNotchShape(3.dp))
                .background(containerColor)
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // White pixel icon square (leading in RTL = right edge)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(PixelNotchShape(3.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = shadowColor,
                    modifier = Modifier.size(26.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = inkColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = inkColor.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Outlined pixel pill action badge on trailing edge (left in RTL)
            Box(
                modifier = Modifier
                    .clip(PixelNotchShape(2.dp))
                    .background(shadowColor)
                    .padding(1.5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(PixelNotchShape(2.dp))
                        .background(containerColor)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = inkColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Exact twin of Clark's horizontal quick-access colored pill tiles.
 */
@Composable
fun PixelQuickTile(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    shadowColor: Color,
    inkColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = PixelNotchShape(3.dp)
    Box(
        modifier = modifier
            .height(52.dp)
            .clip(shape)
            .background(shadowColor)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(bottom = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .clip(PixelNotchShape(2.dp))
                .background(containerColor)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(PixelNotchShape(2.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = shadowColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = inkColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Exact twin of Clark's vibrant 2-column KPI indicator card:
 * White square icon badge (start/right in RTL), white square value badge (end/left in RTL),
 * bold dark title and concise subtitle at bottom.
 */
@Composable
fun PixelKpiCard(
    title: String,
    subtitle: String,
    value: String,
    icon: ImageVector,
    containerColor: Color,
    shadowColor: Color,
    inkColor: Color,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val shape = PixelNotchShape(4.dp)
    val clickMod = if (onClick != null) {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(shadowColor)
            .then(clickMod)
            .padding(bottom = 5.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(PixelNotchShape(3.dp))
                .background(containerColor)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(PixelNotchShape(3.dp))
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = shadowColor,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(PixelNotchShape(2.dp))
                        .background(Color.White)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.labelLarge,
                        color = shadowColor,
                        maxLines = 1
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = inkColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = inkColor.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Crisp pixel badge pill (status / mode indicator).
 */
@Composable
fun StatusPill(
    label: String,
    dotColor: Color,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    val animatedDot by animateColorAsState(dotColor, label = "status_dot")
    Box(
        modifier = modifier
            .clip(PixelNotchShape(2.dp))
            .background(animatedDot.copy(alpha = 0.55f))
            .padding(1.5.dp)
    ) {
        Row(
            modifier = Modifier
                .clip(PixelNotchShape(2.dp))
                .background(containerColor)
                .padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(animatedDot)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun MetricTile(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    ObsidianCard(
        modifier = modifier,
        borderColor = accent.copy(alpha = 0.55f)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(PixelNotchShape(2.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun SpeedGauge(
    measuredCps: Double,
    targetCps: Int,
    actualLabel: String,
    targetLabel: String,
    modifier: Modifier = Modifier
) {
    val maxScale = 1000f
    val targetFraction = (targetCps / maxScale).coerceIn(0f, 1f)
    val measuredFraction by animateFloatAsState(
        targetValue = (measuredCps.toFloat() / maxScale).coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 280f),
        label = "cps_arc"
    )

    val trackColor = MaterialTheme.colorScheme.outline
    val targetMarkerColor = ClarkYellow
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = ClarkCobaltHighlight

    Box(
        modifier = modifier.size(186.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 14.dp.toPx()
            val inset = strokePx / 2f + 4.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = trackColor,
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Butt)
            )
            drawArc(
                color = targetMarkerColor.copy(alpha = 0.45f),
                startAngle = 140f,
                sweepAngle = 260f * targetFraction,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Butt)
            )
            if (measuredFraction > 0.004f) {
                drawArc(
                    color = if (measuredFraction > 0.5f) secondaryColor else primaryColor,
                    startAngle = 140f,
                    sweepAngle = 260f * measuredFraction,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = actualLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = formatCps(measuredCps),
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "ح/ث",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .clip(PixelNotchShape(2.dp))
                    .background(ClarkYellow)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "$targetLabel: $targetCps",
                    style = MaterialTheme.typography.labelSmall,
                    color = ClarkYellowInk,
                    maxLines = 1
                )
            }
        }
    }
}

fun formatCompactNumber(value: Long): String =
    NumberFormat.getIntegerInstance(Locale.US).format(value)

fun formatCps(cps: Double): String =
    if (cps >= 100.0) "${cps.toInt()}" else String.format(Locale.US, "%.1f", cps)
