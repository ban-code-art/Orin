package com.zhousl.aether.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.zhousl.aether.data.PendingMediaGeneration
import com.zhousl.aether.media.GeneratedMediaKind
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

@Composable
internal fun MediaGeneratingPlaceholderCard(
    pending: PendingMediaGeneration,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "media_gen_shimmer")
    val shift by transition.animateFloat(
        initialValue = -0.4f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmer_shift",
    )
    val aspect = when (pending.aspectRatio) {
        "16:9" -> 16f / 9f
        "9:16" -> 3f / 4f
        else -> 1f
    }

    val shimmerBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFFE9EEFF),
            Color(0xFFF3E8FF),
            Color(0xFFE0F7FA),
            Color(0xFFE9EEFF),
        ),
        start = Offset(x = shift * 700f, y = 0f),
        end = Offset(x = shift * 700f + 500f, y = 500f),
    )

    Box(
        modifier = modifier
            .widthIn(max = 310.dp)
            .fillMaxWidth()
            .aspectRatio(aspect)
            .clip(RoundedCornerShape(22.dp))
            .background(shimmerBrush)
            .border(1.dp, AetherOutlineSoft, RoundedCornerShape(22.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White.copy(alpha = 0.24f)),
        )
        Column(
            modifier = Modifier
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.78f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (pending.kind == GeneratedMediaKind.Video) {
                        Icons.Rounded.Videocam
                    } else {
                        Icons.Rounded.AutoAwesome
                    },
                    contentDescription = null,
                    tint = AetherPrimary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = pending.statusText.ifBlank {
                    if (pending.kind == GeneratedMediaKind.Video) "正在生成视频…" else "正在绘制图片…"
                },
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = Color(0xFF1E2430),
            )
            if (pending.prompt.isNotBlank()) {
                Text(
                    text = pending.prompt,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF4B5565),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun GeneratedMediaCard(
    widget: RichWidget.GeneratedMedia,
    onEditPromptRequested: (String) -> Unit,
    onOpenLink: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isVideo = widget.mediaKind.equals(GeneratedMediaKind.Video.id, ignoreCase = true)
    var showPrompt by remember(widget.id) { mutableStateOf(false) }
    var fullscreenOpen by remember(widget.id) { mutableStateOf(false) }
    var isVideoPlaying by remember(widget.id) { mutableStateOf(false) }

    val localBitmap by produceState<ImageBitmap?>(initialValue = null, widget.localPath) {
        if (!isVideo && widget.localPath.isNotBlank()) {
            value = withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(widget.localPath)
                    if (!file.isFile) return@runCatching null
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.absolutePath, opts)
                    var sample = 1
                    while (opts.outWidth / sample > 1440 || opts.outHeight / sample > 1440) sample *= 2
                    BitmapFactory.decodeFile(
                        file.absolutePath,
                        BitmapFactory.Options().apply { inSampleSize = sample },
                    )?.asImageBitmap()
                }.getOrNull()
            }
        }
    }

    val aspect = when (widget.aspectRatio) {
        "16:9" -> 16f / 9f
        "9:16" -> 3f / 4f
        else -> 1f
    }

    Column(
        modifier = Modifier
            .widthIn(max = 330.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(AetherSurface)
            .border(1.dp, AetherOutlineSoft, RoundedCornerShape(22.dp)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspect)
                .background(AetherSurfaceHigh)
                .clickable(enabled = !isVideo && localBitmap != null) { fullscreenOpen = true },
            contentAlignment = Alignment.Center,
        ) {
            if (isVideo) {
                val videoUri = remember(widget.localPath, widget.remoteUrl) {
                    val file = File(widget.localPath)
                    when {
                        widget.localPath.isNotBlank() && file.isFile -> Uri.fromFile(file)
                        widget.remoteUrl.isNotBlank() -> Uri.parse(widget.remoteUrl)
                        else -> null
                    }
                }
                if (videoUri != null && isVideoPlaying) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                setVideoURI(videoUri)
                                val controller = MediaController(ctx)
                                controller.setAnchorView(this)
                                setMediaController(controller)
                                setOnPreparedListener { mp ->
                                    mp.isLooping = true
                                    start()
                                }
                            }
                        },
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0xFF141824), Color(0xFF23293C)),
                                ),
                            )
                            .clickable {
                                if (videoUri != null) {
                                    isVideoPlaying = true
                                } else if (widget.remoteUrl.isNotBlank()) {
                                    onOpenLink(widget.remoteUrl)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.92f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "播放视频",
                                    tint = Color(0xFF141824),
                                    modifier = Modifier.size(32.dp),
                                )
                            }
                            Text(
                                text = "点击播放 AI 视频",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.92f),
                            )
                        }
                    }
                }
            } else {
                val bmp = localBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = widget.prompt.ifBlank { widget.title },
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = "图片文件不可用",
                        style = MaterialTheme.typography.bodySmall,
                        color = AetherOnSurfaceVariant,
                    )
                }
            }

            if (widget.modelId.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.Black.copy(alpha = 0.56f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    ModelBrandIconBadge(
                        modelId = widget.modelId,
                        badgeSize = 16.dp,
                        iconSize = 11.dp,
                        cornerRadius = 5.dp,
                    )
                    Text(
                        text = widget.modelId,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MediaCardActionChip(
                icon = Icons.Rounded.Download,
                label = "保存",
                onClick = {
                    scope.launch {
                        val ok = saveGeneratedMediaToGallery(context, widget)
                        Toast.makeText(
                            context,
                            if (ok) "已保存到系统相册" else "保存失败：本地文件不存在",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                },
            )
            MediaCardActionChip(
                icon = Icons.Rounded.Share,
                label = "分享",
                onClick = { shareGeneratedMedia(context, widget) },
            )
            if (!isVideo) {
                MediaCardActionChip(
                    icon = Icons.Rounded.Edit,
                    label = "继续改图",
                    onClick = {
                        onEditPromptRequested("请基于刚才生成的图片继续修改：")
                    },
                )
            }
            Spacer(Modifier.weight(1f))
            if (widget.prompt.isNotBlank()) {
                Text(
                    text = if (showPrompt) "收起提示词" else "提示词",
                    style = MaterialTheme.typography.labelSmall,
                    color = AetherOnSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showPrompt = !showPrompt }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
        }

        if (showPrompt && widget.prompt.isNotBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AetherSurfaceHigh.copy(alpha = 0.6f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = widget.revisedPrompt.ifBlank { widget.prompt },
                    style = MaterialTheme.typography.bodySmall,
                    color = AetherOnSurfaceVariant,
                )
            }
        }
    }

    if (fullscreenOpen && localBitmap != null) {
        GeneratedImageFullscreenDialog(
            bitmap = localBitmap!!,
            onDismiss = { fullscreenOpen = false },
            onSave = {
                scope.launch {
                    val ok = saveGeneratedMediaToGallery(context, widget)
                    Toast.makeText(
                        context,
                        if (ok) "已保存到系统相册" else "保存失败",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            },
            onShare = { shareGeneratedMedia(context, widget) },
        )
    }
}

@Composable
private fun MediaCardActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(AetherSurfaceHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = AetherOnSurface,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = AetherOnSurface,
        )
    }
}

@Composable
private fun GeneratedImageFullscreenDialog(
    bitmap: ImageBitmap,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        scale = (scale * zoomChange).coerceIn(1f, 4f)
        offset = if (scale > 1f) offset + panChange else Offset.Zero
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y,
                    )
                    .transformable(state = transformState),
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .clickable(onClick = onSave),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = "保存", tint = Color.White, modifier = Modifier.size(20.dp))
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .clickable(onClick = onShare),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = "分享", tint = Color.White, modifier = Modifier.size(20.dp))
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

private suspend fun saveGeneratedMediaToGallery(
    context: Context,
    widget: RichWidget.GeneratedMedia,
): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val src = File(widget.localPath)
        if (!src.isFile) return@runCatching false
        val isVideo = widget.mediaKind.equals(GeneratedMediaKind.Video.id, ignoreCase = true)
        val mime = widget.mimeType.ifBlank { if (isVideo) "video/mp4" else "image/png" }
        val collection = if (isVideo) {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val relativePath = if (isVideo) {
            "${Environment.DIRECTORY_MOVIES}/Aether"
        } else {
            "${Environment.DIRECTORY_PICTURES}/Aether"
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, src.name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val destUri = resolver.insert(collection, values) ?: return@runCatching false
        resolver.openOutputStream(destUri)?.use { out ->
            src.inputStream().use { input -> input.copyTo(out) }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(destUri, values, null, null)
        }
        true
    }.getOrDefault(false)
}

private fun shareGeneratedMedia(
    context: Context,
    widget: RichWidget.GeneratedMedia,
) {
    runCatching {
        val file = File(widget.localPath)
        if (!file.isFile) {
            Toast.makeText(context, "本地媒体文件不存在", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = widget.mimeType.ifBlank { "image/*" }
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "分享媒体"))
    }.onFailure {
        Toast.makeText(context, "分享失败：${it.message}", Toast.LENGTH_SHORT).show()
    }
}
