package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.NexusTheme
import kotlin.math.abs

@Composable
fun nexusBannerBrush(): Brush {
    val secondary = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)
    val primary = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
    return Brush.linearGradient(colors = listOf(secondary, primary))
}

@Composable
fun RangoliDotLatticeDivider(modifier: Modifier = Modifier) {
    val outlineColor = MaterialTheme.colorScheme.outline
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val primaryColor = MaterialTheme.colorScheme.primary

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(14.dp)
    ) {
        val cy = size.height / 2f
        val cx = size.width / 2f
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 10f), 0f)

        drawLine(
            color = outlineColor.copy(alpha = 0.75f),
            start = Offset(0f, cy),
            end = Offset(cx - 56.dp.toPx(), cy),
            strokeWidth = 1.dp.toPx(),
            pathEffect = dashEffect
        )
        drawLine(
            color = outlineColor.copy(alpha = 0.75f),
            start = Offset(cx + 56.dp.toPx(), cy),
            end = Offset(size.width, cy),
            strokeWidth = 1.dp.toPx(),
            pathEffect = dashEffect
        )

        val dotRadius = 2.dp.toPx()
        val smallDot = 1.5.dp.toPx()
        drawCircle(color = secondaryColor, radius = dotRadius, center = Offset(cx - 32.dp.toPx(), cy))
        drawCircle(color = primaryColor, radius = smallDot, center = Offset(cx - 18.dp.toPx(), cy - 3.5.dp.toPx()))
        drawCircle(color = primaryColor, radius = smallDot, center = Offset(cx - 18.dp.toPx(), cy + 3.5.dp.toPx()))

        rotate(degrees = 45f, pivot = Offset(cx, cy)) {
            val rectSize = 6.dp.toPx()
            drawRoundRect(
                color = primaryColor,
                topLeft = Offset(cx - rectSize / 2f, cy - rectSize / 2f),
                size = Size(rectSize, rectSize),
                cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
                style = Stroke(width = 1.4.dp.toPx())
            )
        }

        drawCircle(color = primaryColor, radius = smallDot, center = Offset(cx + 18.dp.toPx(), cy - 3.5.dp.toPx()))
        drawCircle(color = primaryColor, radius = smallDot, center = Offset(cx + 18.dp.toPx(), cy + 3.5.dp.toPx()))
        drawCircle(color = secondaryColor, radius = dotRadius, center = Offset(cx + 32.dp.toPx(), cy))
    }
}

@Composable
fun KolamSymmetryArtwork(
    modifier: Modifier = Modifier,
    starStyle: Boolean = false
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val successColor = NexusTheme.extendedColors.success

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension * 0.4f

        drawCircle(
            color = primaryColor.copy(alpha = 0.7f),
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(
                width = 1.4.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            )
        )

        if (starStyle) {
            val outer = r * 0.85f
            val inner = r * 0.36f
            val path = Path().apply {
                moveTo(cx, cy - outer)
                lineTo(cx + inner, cy - inner)
                lineTo(cx + outer, cy)
                lineTo(cx + inner, cy + inner)
                lineTo(cx, cy + outer)
                lineTo(cx - inner, cy + inner)
                lineTo(cx - outer, cy)
                lineTo(cx - inner, cy - inner)
                close()
            }
            drawPath(path = path, color = secondaryColor, style = Stroke(width = 1.5.dp.toPx()))
        } else {
            val side = r * 1.05f
            rotate(degrees = 45f, pivot = Offset(cx, cy)) {
                drawRoundRect(
                    color = secondaryColor,
                    topLeft = Offset(cx - side / 2f, cy - side / 2f),
                    size = Size(side, side),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
            val innerSide = r * 0.78f
            drawRoundRect(
                color = primaryColor,
                topLeft = Offset(cx - innerSide / 2f, cy - innerSide / 2f),
                size = Size(innerSide, innerSide),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                style = Stroke(width = 1.3.dp.toPx())
            )
        }

        drawCircle(color = successColor, radius = r * 0.16f, center = Offset(cx, cy))
    }
}

@Composable
fun RangoliHeaderCluster(modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    Canvas(modifier = modifier.size(width = 44.dp, height = 16.dp)) {
        val cy = size.height / 2f
        drawCircle(color = secondary, radius = 2.2.dp.toPx(), center = Offset(6.dp.toPx(), cy))
        drawCircle(color = primary, radius = 1.6.dp.toPx(), center = Offset(14.dp.toPx(), cy - 4.dp.toPx()))
        drawCircle(color = primary, radius = 1.6.dp.toPx(), center = Offset(14.dp.toPx(), cy + 4.dp.toPx()))
        rotate(45f, pivot = Offset(22.dp.toPx(), cy)) {
            drawRoundRect(
                color = primary,
                topLeft = Offset(19.dp.toPx(), cy - 3.dp.toPx()),
                size = Size(6.dp.toPx(), 6.dp.toPx()),
                cornerRadius = CornerRadius(1.dp.toPx()),
                style = Stroke(width = 1.2.dp.toPx())
            )
        }
        drawCircle(color = primary, radius = 1.6.dp.toPx(), center = Offset(30.dp.toPx(), cy - 4.dp.toPx()))
        drawCircle(color = primary, radius = 1.6.dp.toPx(), center = Offset(30.dp.toPx(), cy + 4.dp.toPx()))
        drawCircle(color = secondary, radius = 2.2.dp.toPx(), center = Offset(38.dp.toPx(), cy))
    }
}

/**
 * Deterministic initials avatar using existing Material 3 theme container colors.
 * Replaces all stock/fake portrait photos.
 */
@Composable
fun InitialsAvatar(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    ringColor: Color? = null,
    contentDescription: String? = name.ifBlank { "User avatar" }
) {
    val initials = remember(name) {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        when {
            parts.isEmpty() -> "?"
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "${parts.first().first()}${parts.last().first()}".uppercase()
        }
    }

    val ext = NexusTheme.extendedColors
    val paletteIndex = remember(name) {
        abs(name.trim().lowercase().hashCode()) % 3
    }
    val (bgColor, fgColor) = when (paletteIndex) {
        0 -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        1 -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        else -> ext.successContainer to ext.onSuccessContainer
    }

    val ringModifier = if (ringColor != null) {
        Modifier.border(2.dp, ringColor, CircleShape).padding(2.dp)
    } else {
        Modifier
    }

    val fontSize = (size.value * 0.36f).coerceIn(11f, 26f).sp

    Box(
        modifier = modifier
            .size(size)
            .then(ringModifier)
            .clip(CircleShape)
            .background(bgColor)
            .semantics {
                if (contentDescription != null) {
                    this.contentDescription = contentDescription
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            color = fgColor,
            fontWeight = FontWeight.SemiBold,
            fontSize = fontSize,
            maxLines = 1
        )
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    val ext = NexusTheme.extendedColors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = ext.textPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = ext.textSecondary,
                textAlign = TextAlign.Center
            )
            if (action != null) {
                action()
            }
        }
    }
}
