package dev.phoenix.power

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/**
 * Compact pill switch with spring thumb and subtle press feedback.
 * The composable is always controlled; if an Android/root operation fails
 * the caller's unchanged checked state returns the switch to its real value.
 */
@Composable
internal fun PhoenixSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val colors = MaterialTheme.colorScheme

    val trackColor by animateColorAsState(
        targetValue = if (checked) colors.primary else colors.surfaceVariant,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "toggle track"
    )
    val thumbPosition by animateDpAsState(
        targetValue = if (checked) 29.dp else 5.dp,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 520f),
        label = "toggle thumb position"
    )
    val thumbScale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 650f),
        label = "toggle thumb compression"
    )

    Box(
        modifier = modifier
            .size(width = 58.dp, height = 34.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.48f }
            .clip(RoundedCornerShape(percent = 50))
            .background(trackColor)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interactions,
                indication = null,
                onValueChange = { next ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCheckedChange(next)
                }
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        Surface(
            modifier = Modifier
                .offset(x = thumbPosition)
                .size(24.dp)
                .graphicsLayer {
                    scaleX = thumbScale
                    scaleY = thumbScale
                },
            shape = CircleShape,
            color = if (checked) colors.onPrimary else colors.surface,
            border = BorderStroke(
                width = 0.5.dp,
                color = if (checked) colors.onPrimary.copy(alpha = 0.08f)
                        else colors.outline.copy(alpha = 0.15f)
            ),
            shadowElevation = if (pressed) 1.dp else 2.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                AnimatedVisibility(
                    visible = checked,
                    enter = fadeIn(tween(110)),
                    exit = fadeOut(tween(75))
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}
