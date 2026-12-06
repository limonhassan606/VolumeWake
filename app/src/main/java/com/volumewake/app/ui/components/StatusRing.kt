package com.volumewake.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.volumewake.app.R
import com.volumewake.app.ui.theme.Brand
import com.volumewake.app.ui.theme.StatusColors

/**
 * The big home toggle: a power button inside an animated status ring.
 *  - inactive: calm grey ring, flat button
 *  - active:   a rotating gradient ring sweeps in, the button gently "breathes"
 *  - limited:  like active, but the ring is amber (something needs attention)
 */
@Composable
fun StatusRing(
    active: Boolean,
    limited: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "statusRing")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing)),
        label = "rotation",
    )
    val breathe by transition.animateFloat(
        initialValue = 0.965f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breathe",
    )
    val progress by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = tween(800, easing = FastOutSlowInEasing),
        label = "progress",
    )

    val track = MaterialTheme.colorScheme.surfaceVariant
    val ringColors: List<Color> = if (limited) {
        listOf(StatusColors.Warning, Color(0xFFFFD166), StatusColors.Warning)
    } else {
        listOf(Brand.Teal, Brand.Violet, StatusColors.Success, Brand.Teal)
    }
    val buttonBrush = if (active) {
        Brush.linearGradient(listOf(Brand.Blue, Brand.Indigo, Brand.Violet))
    } else {
        Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.surfaceContainerHighest,
                MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
        )
    }
    val iconTint = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant

    val description = stringResource(if (active) R.string.home_toggle_cd_on else R.string.home_toggle_cd_off)
    val stateText = stringResource(if (active) R.string.home_status_active else R.string.home_status_inactive)

    Box(
        modifier = modifier
            .size(268.dp)
            .clip(CircleShape)
            .toggleable(value = active, role = Role.Switch, onValueChange = { onToggle() })
            .semantics {
                contentDescription = description
                stateDescription = stateText
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(268.dp)) {
            val stroke = 14.dp.toPx()
            val inset = stroke / 2 + 6.dp.toPx()
            val arcSize = Size(size.width - 2 * inset, size.height - 2 * inset)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = track,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke),
            )
            if (progress > 0.01f) {
                // soft glow behind the ring
                drawArc(
                    color = ringColors.first().copy(alpha = 0.18f * progress),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke * 2.2f),
                )
                rotate(degrees = rotation) {
                    drawArc(
                        brush = Brush.sweepGradient(ringColors, center = center),
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .size(176.dp)
                .graphicsLayer {
                    val s = if (active) breathe else 1f
                    scaleX = s
                    scaleY = s
                }
                .shadow(elevation = if (active) 16.dp else 4.dp, shape = CircleShape, clip = false)
                .clip(CircleShape)
                .background(buttonBrush),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.PowerSettingsNew,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(76.dp),
            )
        }
    }
}
