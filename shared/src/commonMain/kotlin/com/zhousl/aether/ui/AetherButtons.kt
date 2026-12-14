package com.zhousl.aether.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhousl.aether.platform.LocalReduceMotion
import com.zhousl.aether.ui.theme.AetherAccent
import com.zhousl.aether.ui.theme.AetherAccentContainer
import com.zhousl.aether.ui.theme.AetherFloatingControl
import com.zhousl.aether.ui.theme.AetherFloatingControlBorder
import com.zhousl.aether.ui.theme.AetherOnAccent
import com.zhousl.aether.ui.theme.AetherOnPrimary
import com.zhousl.aether.ui.theme.AetherOnSurface
import com.zhousl.aether.ui.theme.AetherOnSurfaceVariant
import com.zhousl.aether.ui.theme.AetherPrimary
import com.zhousl.aether.ui.theme.AetherShadowColor
import com.zhousl.aether.ui.theme.AetherSurface
import com.zhousl.aether.ui.theme.AetherSurfaceVariant

private val AetherButtonEasing = CubicBezierEasing(0.22f, 0.84f, 0.18f, 1f)

/**
 * Floating circular function button matching ChatGPT's 44dp white-elevated action keys
 * (top bar menu, new chat, drawer search, settings back & info).
 */
@Composable
fun AetherCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    containerColor: Color = AetherFloatingControl,
    iconTint: Color = AetherOnSurface,
    shadowElevation: Dp = 8.dp,
) {
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.95f else 1f,
        animationSpec = tween(
            durationMillis = if (reduceMotion) 0 else if (pressed) 90 else 160,
            easing = AetherButtonEasing,
        ),
        label = "aether_circle_btn_scale",
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .size(size)
            .shadow(
                elevation = if (pressed) shadowElevation * 0.65f else shadowElevation,
                shape = CircleShape,
                ambientColor = AetherShadowColor,
                spotColor = AetherShadowColor,
            )
            .clip(CircleShape)
            .background(containerColor)
            .border(0.5.dp, AetherFloatingControlBorder, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (pressed && enabled) {
            Box(
                modifier = Modifier
                    .size(size)
                    .background(AetherOnSurface.copy(alpha = 0.06f)),
            )
        }
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) iconTint else iconTint.copy(alpha = 0.38f),
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * Floating white pill container matching ChatGPT's top-bar pill and settings bottom search pill.
 */
@Composable
fun AetherFloatingPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 44.dp,
    horizontalPadding: Dp = 14.dp,
    containerColor: Color = AetherFloatingControl,
    shadowElevation: Dp = 8.dp,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.spacedBy(6.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.97f else 1f,
        animationSpec = tween(
            durationMillis = if (reduceMotion) 0 else if (pressed) 90 else 160,
            easing = AetherButtonEasing,
        ),
        label = "aether_floating_pill_scale",
    )
    val shape = RoundedCornerShape(999.dp)

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .height(height)
            .shadow(
                elevation = if (pressed) shadowElevation * 0.65f else shadowElevation,
                shape = shape,
                ambientColor = AetherShadowColor,
                spotColor = AetherShadowColor,
            )
            .clip(shape)
            .background(containerColor)
            .border(0.5.dp, AetherFloatingControlBorder, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = horizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = horizontalArrangement,
        content = content,
    )
}

/**
 * Soft-blue tonal pill matching ChatGPT's "获取 Plus" pill and active composer mode chips.
 */
@Composable
fun AetherTonalPill(
    label: String,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 40.dp,
    containerColor: Color = AetherAccentContainer,
    contentColor: Color = AetherAccent,
) {
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.96f else 1f,
        animationSpec = tween(
            durationMillis = if (reduceMotion) 0 else if (pressed) 90 else 160,
            easing = AetherButtonEasing,
        ),
        label = "aether_tonal_pill_scale",
    )
    val shape = RoundedCornerShape(999.dp)

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .height(height)
            .clip(shape)
            .background(containerColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) contentColor else contentColor.copy(alpha = 0.38f),
                modifier = Modifier.size(17.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = if (enabled) contentColor else contentColor.copy(alpha = 0.38f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Primary blue floating pill FAB matching ChatGPT sidebar bottom-left "聊天" button.
 */
@Composable
fun AetherFab(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.96f else 1f,
        animationSpec = tween(
            durationMillis = if (reduceMotion) 0 else if (pressed) 90 else 160,
            easing = AetherButtonEasing,
        ),
        label = "aether_fab_scale",
    )
    val shape = RoundedCornerShape(999.dp)
    val fabShadow = AetherAccent.copy(alpha = 0.36f)

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .height(48.dp)
            .shadow(
                elevation = if (pressed) 6.dp else 12.dp,
                shape = shape,
                ambientColor = fabShadow,
                spotColor = fabShadow,
            )
            .clip(shape)
            .background(AetherAccent)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(start = 18.dp, end = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AetherOnAccent,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = AetherOnAccent,
            maxLines = 1,
        )
    }
}

/**
 * Circular avatar button with crisp white halo border matching ChatGPT sidebar bottom-right settings entry.
 */
@Composable
fun AetherAvatarButton(
    initial: String,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = tween(
            durationMillis = if (reduceMotion) 0 else if (pressed) 90 else 160,
            easing = AetherButtonEasing,
        ),
        label = "aether_avatar_btn_scale",
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .size(size)
            .shadow(
                elevation = 8.dp,
                shape = CircleShape,
                ambientColor = AetherShadowColor,
                spotColor = AetherShadowColor,
            )
            .clip(CircleShape)
            .background(AetherSurface)
            .border(0.5.dp, AetherFloatingControlBorder, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(size - 6.dp)
                .clip(CircleShape)
                .background(AetherPrimary),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initial.ifBlank { "A" },
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                ),
                color = AetherOnPrimary,
            )
        }
    }
}

enum class ComposerActionState {
    Voice,
    Send,
    Disabled,
    Stop,
    SendFollowUp,
}

/**
 * State-machine primary action key inside the composer right end:
 * - Voice (empty & idle): blue circle #4D81EE + white AudioLines waveform
 * - Send / SendFollowUp: black circle + white ArrowUp
 * - Stop (generating with empty draft): black circle + white StopSquare
 * - Disabled (attachments preparing): muted circle + ArrowUp
 */
@Composable
fun ComposerActionKey(
    state: ComposerActionState,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
) {
    val reduceMotion = LocalReduceMotion.current
    val enabled = state != ComposerActionState.Disabled
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.92f else 1f,
        animationSpec = tween(
            durationMillis = if (reduceMotion) 0 else if (pressed) 80 else 150,
            easing = AetherButtonEasing,
        ),
        label = "composer_action_press_scale",
    )
    val targetBg = when (state) {
        ComposerActionState.Voice -> AetherAccent
        ComposerActionState.Send,
        ComposerActionState.Stop,
        ComposerActionState.SendFollowUp,
        -> AetherPrimary
        ComposerActionState.Disabled -> AetherSurfaceVariant
    }
    val bgColor by animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 160, easing = AetherButtonEasing),
        label = "composer_action_bg",
    )
    val iconColor = when (state) {
        ComposerActionState.Voice -> AetherOnAccent
        ComposerActionState.Send,
        ComposerActionState.Stop,
        ComposerActionState.SendFollowUp,
        -> AetherOnPrimary
        ComposerActionState.Disabled -> AetherOnSurfaceVariant.copy(alpha = 0.55f)
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .size(size)
            .clip(CircleShape)
            .background(bgColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = state,
            transitionSpec = {
                val dur = if (reduceMotion) 0 else 160
                (fadeIn(tween(dur)) + scaleIn(tween(dur), initialScale = 0.82f)) togetherWith
                    (fadeOut(tween(dur / 2)) + scaleOut(tween(dur / 2), targetScale = 0.82f))
            },
            label = "composer_action_icon",
        ) { current ->
            val (icon, iconSize) = when (current) {
                ComposerActionState.Voice -> LucideIcons.AudioLines to 20.dp
                ComposerActionState.Stop -> LucideIcons.StopSquare to 18.dp
                ComposerActionState.Send,
                ComposerActionState.Disabled,
                ComposerActionState.SendFollowUp,
                -> LucideIcons.ArrowUp to 20.dp
            }
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconColor,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

/**
 * Ghost icon button with no resting fill, subtle circular press feedback and comfortable hit area
 * (used for composer '+', composer mic, and message action row).
 */
@Composable
fun GhostIconKey(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    buttonSize: Dp = 40.dp,
    iconSize: Dp = 22.dp,
    tint: Color = AetherOnSurface,
) {
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.92f else 1f,
        animationSpec = tween(
            durationMillis = if (reduceMotion) 0 else if (pressed) 80 else 150,
            easing = AetherButtonEasing,
        ),
        label = "ghost_icon_key_scale",
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .size(buttonSize)
            .clip(CircleShape)
            .background(if (pressed && enabled) AetherOnSurface.copy(alpha = 0.06f) else Color.Transparent)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) tint else tint.copy(alpha = 0.36f),
            modifier = Modifier.size(iconSize),
        )
    }
}
