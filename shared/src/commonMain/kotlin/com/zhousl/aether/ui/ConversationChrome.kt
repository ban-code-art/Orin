package com.zhousl.aether.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhousl.aether.platform.LocalReduceMotion
import com.zhousl.aether.ui.theme.AetherHairline
import com.zhousl.aether.ui.theme.AetherOnSurface
import com.zhousl.aether.ui.theme.AetherOnSurfaceVariant
import com.zhousl.aether.ui.theme.AetherSurface

private val ConversationControlHalo = Color(0x18000000)
private val ConversationMotionEasing = CubicBezierEasing(0.22f, 0.84f, 0.18f, 1f)

@Composable
fun AetherConversationTopBarFrame(
    menuDescription: String,
    newChatDescription: String,
    onMenu: () -> Unit,
    onNewChat: () -> Unit,
    showMenu: Boolean = true,
    modifier: Modifier = Modifier,
    trailingIcon: ImageVector = LucideIcons.SquarePen,
    trailingDescription: String = newChatDescription,
    menuIcon: ImageVector = LucideIcons.MenuTwoLines,
    showTrailingAction: Boolean = true,
    extraTrailingAction: (@Composable () -> Unit)? = null,
    centerContent: @Composable BoxScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showMenu) {
            AetherCircleButton(
                icon = menuIcon,
                contentDescription = menuDescription,
                onClick = onMenu,
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
            contentAlignment = Alignment.CenterStart,
            content = centerContent,
        )
        LocalShowcaseControls.current?.let { ShowcasePlaybackButton(it) }
        if (showTrailingAction) {
            AetherCircleButton(
                icon = trailingIcon,
                contentDescription = trailingDescription,
                onClick = onNewChat,
            )
        }
        extraTrailingAction?.invoke()
    }
}

@Composable
fun AetherSimpleModelSelector(
    label: String,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxWidth().height(38.dp)) {
        Box(
            modifier = Modifier.matchParentSize()
                .offset(y = 4.dp)
                .blur(14.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                .clip(RoundedCornerShape(999.dp))
                .background(ConversationControlHalo),
        )
        Row(
            modifier = Modifier.matchParentSize()
                .clip(RoundedCornerShape(999.dp))
                .background(AetherSurface.copy(alpha = 0.96f))
                .padding(horizontal = 17.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Normal),
                color = AetherOnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun AetherConversationEmptyState(
    welcomeLabel: String,
    analyzeImageLabel: String,
    codeLabel: String,
    helpWriteLabel: String,
    summarizeFileLabel: String,
    inputFocused: Boolean,
    onStarterPromptSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = LocalReduceMotion.current
    // ChatGPT-style ultra-clean blank canvas at rest; subtle monochrome starter chips fade in when input is focused.
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(bottom = 14.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedVisibility(
            visible = inputFocused,
            enter = fadeIn(tween(durationMillis = if (reduceMotion) 0 else 200, easing = ConversationMotionEasing)),
            exit = fadeOut(tween(durationMillis = if (reduceMotion) 0 else 140, easing = ConversationMotionEasing)),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ConversationStarterChip(
                        icon = LucideIcons.ImagePlus,
                        label = analyzeImageLabel,
                        onClick = { onStarterPromptSelected("帮我画一张：") },
                    )
                    ConversationStarterChip(
                        icon = LucideIcons.Pencil,
                        label = helpWriteLabel,
                        onClick = { onStarterPromptSelected("帮我写一篇清晰精炼的") },
                    )
                    ConversationStarterChip(
                        icon = LucideIcons.Code,
                        label = codeLabel,
                        onClick = { onStarterPromptSelected("帮我编写或排查一段代码：") },
                    )
                    ConversationStarterChip(
                        icon = LucideIcons.FileText,
                        label = summarizeFileLabel,
                        onClick = { onStarterPromptSelected("请帮我总结以下内容并提炼核心要点：") },
                    )
                }
            }
        }
    }
}

@Composable
private fun ConversationStarterChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(AetherSurface)
            .border(0.5.dp, AetherHairline, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AetherOnSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
            ),
            color = AetherOnSurfaceVariant,
            maxLines = 1,
        )
    }
}
