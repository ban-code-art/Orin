package com.zhousl.aether.ui

import com.zhousl.aether.data.writeArtifactExport
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Difference
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.zhousl.aether.document.DiffLineKind
import com.zhousl.aether.document.NativeDocumentEngine
import com.zhousl.aether.ui.theme.AetherBackground
import com.zhousl.aether.ui.theme.AetherOnPrimary
import com.zhousl.aether.ui.theme.AetherOnSurface
import com.zhousl.aether.ui.theme.AetherOnSurfaceVariant
import com.zhousl.aether.ui.theme.AetherOutlineSoft
import com.zhousl.aether.ui.theme.AetherPrimary
import com.zhousl.aether.ui.theme.AetherSurface
import com.zhousl.aether.ui.theme.AetherSurfaceHigh
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun versionLabel(widget: RichWidget.DocumentArtifact): String =
    "v${widget.version}" + (widget.basedOn?.let { " · 基于 v${it.version}" } ?: "")

@Composable
internal fun DocumentArtifactCard(
    widget: RichWidget.DocumentArtifact,
    onOpenLink: (String) -> Unit,
    onContinueEditing: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var previewOpen by remember(widget.id) { mutableStateOf(false) }
    var openDiffTabInitially by remember(widget.id) { mutableStateOf(false) }
    val hasDiff = widget.previousContent.isNotBlank() && widget.previousContent != widget.markdownContent

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(widget.mimeType.ifBlank { "*/*" }),
    ) { destUri ->
        if (destUri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                writeArtifactExport(File(widget.localPath), widget.format, widget.markdownContent) { mode ->
                    context.contentResolver.openOutputStream(destUri, mode)
                }
            }
            Toast.makeText(
                context,
                if (saved) "已保存 ${widget.fileName}" else "保存文档失败",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    val badgeColor = formatAccentColor(widget.format)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(AetherSurface)
            .border(1.dp, AetherOutlineSoft, RoundedCornerShape(20.dp))
            .clickable {
                openDiffTabInitially = false
                previewOpen = true
            }
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(badgeColor.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = LucideIcons.FileText,
                    contentDescription = null,
                    tint = badgeColor,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = widget.title.ifBlank { widget.fileName },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = AetherOnSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Text(
                        text = versionLabel(widget),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = AetherPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(AetherPrimary.copy(alpha = 0.12f))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = widget.format.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = badgeColor,
                    )
                    Text(
                        text = "· ${widget.fileName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = AetherOnSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (widget.sizeBytes > 0L) {
                        Text(
                            text = "· ${formatFileSize(widget.sizeBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AetherOnSurfaceVariant,
                        )
                    }
                }
            }
        }

        val note = widget.changeSummary.ifBlank { widget.summary }
        if (note.isNotBlank()) {
            Text(
                text = note,
                style = MaterialTheme.typography.bodySmall,
                color = AetherOnSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            DocCardActionPill(
                icon = LucideIcons.Eye,
                label = "预览",
                onClick = {
                    openDiffTabInitially = false
                    previewOpen = true
                },
            )
            if (hasDiff) {
                DocCardActionPill(
                    icon = LucideIcons.FileDiff,
                    label = "Diff",
                    tint = Color(0xFF1E7E4E),
                    onClick = {
                        openDiffTabInitially = true
                        previewOpen = true
                    },
                )
            }
            DocCardActionPill(
                icon = LucideIcons.Download,
                label = "保存",
                onClick = { saveLauncher.launch(widget.fileName) },
            )
            DocCardActionPill(
                icon = LucideIcons.Share,
                label = "分享",
                onClick = { shareDocumentArtifact(context, widget) },
            )
            DocCardActionPill(
                icon = LucideIcons.Pencil,
                label = "修改",
                tint = AetherPrimary,
                onClick = onContinueEditing,
            )
        }
    }

    if (previewOpen) {
        DocumentStudioDialog(
            widget = widget,
            initialDiffTab = openDiffTabInitially,
            onOpenLink = onOpenLink,
            onSave = { saveLauncher.launch(widget.fileName) },
            onShare = { shareDocumentArtifact(context, widget) },
            onContinueEditing = {
                previewOpen = false
                onContinueEditing()
            },
            onDismiss = { previewOpen = false },
        )
    }
}

@Composable
private fun DocCardActionPill(
    icon: ImageVector,
    label: String,
    tint: Color = AetherOnSurface,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(AetherSurfaceHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = tint,
        )
    }
}

@Composable
private fun DocumentStudioDialog(
    widget: RichWidget.DocumentArtifact,
    initialDiffTab: Boolean,
    onOpenLink: (String) -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onContinueEditing: () -> Unit,
    onDismiss: () -> Unit,
) {
    val hasDiff = widget.previousContent.isNotBlank() && widget.previousContent != widget.markdownContent
    var showDiff by remember(widget.id, initialDiffTab) { mutableStateOf(initialDiffTab && hasDiff) }
    val diffSummary = remember(widget.previousContent, widget.markdownContent) {
        if (hasDiff) NativeDocumentEngine.computeLineDiff(widget.previousContent, widget.markdownContent) else null
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(AetherBackground)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = AetherOnSurface)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = widget.title.ifBlank { widget.fileName },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = AetherOnSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${widget.fileName} · ${versionLabel(widget)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AetherOnSurfaceVariant,
                    )
                }
                IconButton(onClick = onSave) {
                    Icon(Icons.Rounded.Download, contentDescription = "保存到手机", tint = AetherOnSurface)
                }
                IconButton(onClick = onShare) {
                    Icon(Icons.Rounded.Share, contentDescription = "分享", tint = AetherOnSurface)
                }
            }

            if (hasDiff && diffSummary != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StudioTabChip(
                        label = "阅读视图",
                        selected = !showDiff,
                        onClick = { showDiff = false },
                        modifier = Modifier.weight(1f),
                    )
                    StudioTabChip(
                        label = "修改对比 (+${diffSummary.addedCount} / -${diffSummary.removedCount})",
                        selected = showDiff,
                        onClick = { showDiff = true },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                if (showDiff && diffSummary != null) {
                    if (widget.changeSummary.isNotBlank()) {
                        Text(
                            text = "本次修改：${widget.changeSummary}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = AetherPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(AetherPrimary.copy(alpha = 0.08f))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(AetherSurface)
                            .border(1.dp, AetherOutlineSoft, RoundedCornerShape(14.dp))
                            .padding(vertical = 8.dp),
                    ) {
                        diffSummary.lines.forEach { line ->
                            val bg = when (line.kind) {
                                DiffLineKind.Added -> Color(0x1F1E9E5A)
                                DiffLineKind.Removed -> Color(0x1FD93B3B)
                                DiffLineKind.Unchanged -> Color.Transparent
                            }
                            val prefix = when (line.kind) {
                                DiffLineKind.Added -> "+ "
                                DiffLineKind.Removed -> "- "
                                DiffLineKind.Unchanged -> "  "
                            }
                            val textColor = when (line.kind) {
                                DiffLineKind.Added -> Color(0xFF146C3E)
                                DiffLineKind.Removed -> Color(0xFFB42318)
                                DiffLineKind.Unchanged -> AetherOnSurfaceVariant
                            }
                            Text(
                                text = prefix + line.text,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = textColor,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(bg)
                                    .padding(horizontal = 12.dp, vertical = 2.dp),
                            )
                        }
                    }
                } else {
                    MarkdownContent(
                        markdown = widget.markdownContent.ifBlank { "（文档内容为空）" },
                        workspaceDirectory = null,
                        allowRootImageRead = false,
                        onLinkClick = onOpenLink,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AetherSurface)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onContinueEditing,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AetherPrimary,
                        contentColor = AetherOnPrimary,
                    ),
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("基于 v${widget.version} 继续修改")
                }
            }
        }
    }
}

@Composable
private fun StudioTabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) AetherPrimary.copy(alpha = 0.14f) else AetherSurfaceHigh)
            .border(
                1.dp,
                if (selected) AetherPrimary.copy(alpha = 0.4f) else Color.Transparent,
                RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = if (selected) AetherPrimary else AetherOnSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun formatAccentColor(format: String): Color = when (format.lowercase()) {
    "docx", "doc" -> Color(0xFF2B6CB0)
    "pdf" -> Color(0xFFC53030)
    "csv" -> Color(0xFF2F855A)
    "html", "htm" -> Color(0xFFC05621)
    "md", "markdown" -> Color(0xFF5A67D8)
    else -> Color(0xFF4A5568)
}

private fun formatFileSize(bytes: Long): String = when {
    bytes >= 1024 * 1024 -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024 -> String.format("%.1f KB", bytes / 1024.0)
    else -> "$bytes B"
}

private fun shareDocumentArtifact(
    context: Context,
    widget: RichWidget.DocumentArtifact,
) {
    runCatching {
        val file = File(widget.localPath)
        if (!file.isFile) {
            Toast.makeText(context, "本地文档文件不存在", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = widget.mimeType.ifBlank { "*/*" }
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, widget.title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "分享文档"))
    }.onFailure {
        Toast.makeText(context, "分享失败：${it.message}", Toast.LENGTH_SHORT).show()
    }
}
