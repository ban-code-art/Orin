package com.zhousl.aether.ui

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhousl.aether.data.SessionExecutionState
import com.zhousl.aether.ui.theme.AetherAccent
import com.zhousl.aether.ui.theme.AetherOnSurface
import com.zhousl.aether.ui.theme.AetherOnSurfaceVariant
import com.zhousl.aether.ui.theme.AetherPlaceholder
import com.zhousl.aether.ui.theme.AetherSidebarBackground
import com.zhousl.aether.ui.theme.AetherSidebarControl
import com.zhousl.aether.ui.theme.AetherSurface
import com.zhousl.aether.ui.theme.AetherTertiary
import com.zhousl.aether.ui.theme.AetherTextTertiary

@Composable
fun ConversationDrawer(
    sessions: List<ChatSession>,
    selectedSessionId: String,
    sessionExecutionStates: Map<String, SessionExecutionState>,
    unviewedCompletedSessionIds: Set<String>,
    userDisplayName: String = "",
    onNewChat: () -> Unit,
    onOpenImageShortcut: () -> Unit = {},
    onOpenBrowser: () -> Unit = {},
    onOpenCustomize: () -> Unit = {},
    onSessionSelected: (String) -> Unit,
    onRenameSession: (String, String) -> Unit,
    onExportSession: (ChatSession) -> Unit,
    onDeleteSession: (String) -> Unit,
    onSettingsSelected: () -> Unit,
) {
    val context = LocalContext.current
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var renamingSession by remember { mutableStateOf<ChatSession?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    val searchFocusRequester = remember { FocusRequester() }

    val filteredSessions = remember(sessions, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) sessions else sessions.filter { it.title.lowercase().contains(q) }
    }

    LaunchedEffect(searchExpanded) {
        if (searchExpanded) {
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    renamingSession?.let { target ->
        AlertDialog(
            onDismissRequest = { renamingSession = null },
            title = { Text("重命名对话") },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    singleLine = true,
                    placeholder = { Text("输入对话标题") },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = renameDraft.trim()
                        if (trimmed.isNotBlank()) {
                            onRenameSession(target.id, trimmed)
                        }
                        renamingSession = null
                    },
                ) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { renamingSession = null }) { Text("取消") }
            },
        )
    }

    // ChatGPT mobile drawer: 80% screen width, pure white light / #171717 dark, crisp square right edge
    ModalDrawerSheet(
        modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth(0.80f)
            .widthIn(min = 284.dp, max = 340.dp),
        drawerContainerColor = AetherSidebarBackground,
        drawerTonalElevation = 0.dp,
        drawerShape = RoundedCornerShape(0.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AetherSidebarBackground),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
            ) {
                // Header row: "Aether" left + floating circular search button right (expands into search pill)
                AnimatedContent(
                    targetState = searchExpanded,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                    label = "drawer_header_search",
                ) { isSearching ->
                    if (!isSearching) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .padding(start = 20.dp, end = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Aether",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 21.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = AetherOnSurface,
                            )
                            AetherCircleButton(
                                icon = LucideIcons.Search,
                                contentDescription = "搜索",
                                onClick = { searchExpanded = true },
                                size = 44.dp,
                                iconSize = 21.dp,
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .padding(start = 16.dp, end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(AetherSidebarControl)
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = LucideIcons.Search,
                                    contentDescription = null,
                                    tint = AetherOnSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = "搜索聊天",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                                            color = AetherPlaceholder,
                                        )
                                    }
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = 15.sp,
                                            color = AetherOnSurface,
                                        ),
                                        cursorBrush = SolidColor(AetherOnSurface),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .focusRequester(searchFocusRequester),
                                    )
                                }
                                if (searchQuery.isNotEmpty()) {
                                    Icon(
                                        imageVector = LucideIcons.X,
                                        contentDescription = "清除",
                                        tint = AetherOnSurfaceVariant,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable { searchQuery = "" },
                                    )
                                }
                            }
                            TextButton(
                                onClick = {
                                    searchQuery = ""
                                    searchExpanded = false
                                },
                            ) {
                                Text(
                                    text = "取消",
                                    color = AetherOnSurface,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                                )
                            }
                        }
                    }
                }

                // Scrollable nav entries + single "聊天" section matching ChatGPT sidebar
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 108.dp),
                ) {
                    if (!searchExpanded && searchQuery.isBlank()) {
                        item(key = "chatgpt-nav-section") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                ChatGptSidebarNavRow(
                                    icon = LucideIcons.Images,
                                    label = "图像",
                                    onClick = onOpenImageShortcut,
                                )
                                ChatGptSidebarNavRow(
                                    icon = LucideIcons.Globe,
                                    label = "内置浏览器",
                                    onClick = onOpenBrowser,
                                )
                                ChatGptSidebarNavRow(
                                    icon = LucideIcons.Settings2,
                                    label = "自定义",
                                    onClick = onOpenCustomize,
                                )
                                ChatGptSidebarNavRow(
                                    icon = LucideIcons.Folder,
                                    label = "项目",
                                    onClick = {
                                        Toast.makeText(context, "项目空间即将上线", Toast.LENGTH_SHORT).show()
                                    },
                                )
                                ChatGptSidebarNavRow(
                                    icon = LucideIcons.Shapes,
                                    label = "查看更多",
                                    onClick = {
                                        Toast.makeText(context, "更多能力即将上线", Toast.LENGTH_SHORT).show()
                                    },
                                )
                            }
                        }
                    }

                    item(key = "section-chats") {
                        Text(
                            text = "聊天",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Normal,
                                fontSize = 14.sp,
                            ),
                            color = AetherTextTertiary,
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp),
                        )
                    }

                    if (filteredSessions.isEmpty()) {
                        item(key = "empty-history") {
                            Text(
                                text = if (sessions.isEmpty()) "暂无历史对话" else "未找到匹配的对话",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                color = AetherTextTertiary,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                            )
                        }
                    } else {
                        items(filteredSessions, key = { it.id }) { session ->
                            ChatGptHistoryRow(
                                session = session,
                                selected = session.id == selectedSessionId,
                                isWorking = sessionExecutionStates[session.id]?.isRunning == true,
                                hasUnread = unviewedCompletedSessionIds.contains(session.id),
                                onClick = {
                                    searchQuery = ""
                                    searchExpanded = false
                                    onSessionSelected(session.id)
                                },
                                onRename = {
                                    renameDraft = session.title
                                    renamingSession = session
                                },
                                onExport = { onExportSession(session) },
                                onDelete = { onDeleteSession(session.id) },
                            )
                        }
                    }
                }
            }

            // Bottom vertical fade mask so scrolled chats melt cleanly behind floating FAB + avatar
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(104.dp)
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Transparent,
                                0.5f to AetherSidebarBackground.copy(alpha = 0.85f),
                                1.0f to AetherSidebarBackground,
                            ),
                        ),
                    ),
            )

            // Bottom floating controls: blue "聊天" FAB left + circular Avatar (Settings) right
            val resolvedName = userDisplayName.trim().ifBlank { "Aether" }
            val initial = resolvedName.firstOrNull()?.uppercase() ?: "A"
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AetherFab(
                    icon = LucideIcons.SquarePen,
                    label = "聊天",
                    onClick = {
                        searchQuery = ""
                        searchExpanded = false
                        onNewChat()
                    },
                )
                AetherAvatarButton(
                    initial = initial,
                    contentDescription = "设置",
                    onClick = {
                        searchQuery = ""
                        searchExpanded = false
                        onSettingsSelected()
                    },
                )
            }
        }
    }
}

@Composable
private fun ChatGptSidebarNavRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AetherOnSurface,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 16.sp,
                fontWeight = FontWeight.Normal,
            ),
            color = AetherOnSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatGptHistoryRow(
    session: ChatSession,
    selected: Boolean,
    isWorking: Boolean,
    hasUnread: Boolean,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (selected) AetherSidebarControl else Color.Transparent)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = { menuExpanded = true },
                )
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = session.title.ifBlank { "新聊天" },
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 16.sp,
                    fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                ),
                color = AetherOnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (isWorking || hasUnread) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (isWorking) AetherAccent else AetherTertiary),
                )
            }
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            containerColor = AetherSurface,
            shape = RoundedCornerShape(16.dp),
        ) {
            DropdownMenuItem(
                text = { Text("重命名") },
                leadingIcon = {
                    Icon(
                        imageVector = LucideIcons.Pencil,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp),
                    )
                },
                onClick = {
                    menuExpanded = false
                    onRename()
                },
            )
            DropdownMenuItem(
                text = { Text("导出 Markdown") },
                leadingIcon = {
                    Icon(
                        imageVector = LucideIcons.Share,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp),
                    )
                },
                onClick = {
                    menuExpanded = false
                    onExport()
                },
            )
            DropdownMenuItem(
                text = { Text("删除", color = MaterialTheme.colorScheme.error) },
                leadingIcon = {
                    Icon(
                        imageVector = LucideIcons.Trash2,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(19.dp),
                    )
                },
                onClick = {
                    menuExpanded = false
                    onDelete()
                },
            )
        }
    }
}
