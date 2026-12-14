package com.zhousl.aether.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhousl.aether.ui.theme.AetherOnPrimary
import com.zhousl.aether.ui.theme.AetherOnSurface
import com.zhousl.aether.ui.theme.AetherOnSurfaceVariant
import com.zhousl.aether.ui.theme.AetherOutlineSoft
import com.zhousl.aether.ui.theme.AetherPrimary
import com.zhousl.aether.ui.theme.AetherSurface
import com.zhousl.aether.ui.theme.AetherSurfaceHigh
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

private val GalleryImageHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
}

private suspend fun fetchGalleryBitmap(url: String): ImageBitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36")
            .build()
        GalleryImageHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val bytes = resp.body?.bytes() ?: return@use null
            if (bytes.size > 6 * 1024 * 1024) return@use null
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            var sample = 1
            while (opts.outWidth / sample > 900 || opts.outHeight / sample > 900) sample *= 2
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)?.asImageBitmap()
        }
    }.getOrNull()
}

@Composable
internal fun RichMessageAttachmentsSection(
    providerPayloadJson: String,
    interactiveEnabled: Boolean,
    onOpenLink: (String) -> Unit,
    onSubmitInteractiveReply: (String) -> Unit,
    onPrefillDraft: (String) -> Unit = {},
    onRevision: (RichWidget.DocumentArtifact) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val payload = remember(providerPayloadJson) {
        RichMessagePayloadCodec.decode(providerPayloadJson)
    }
    if (payload.isEmpty) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        payload.widgets.forEach { widget ->
            when (widget) {
                is RichWidget.ImageGallery -> ImageGalleryCard(
                    widget = widget,
                    onOpenLink = onOpenLink,
                )
                is RichWidget.Timeline -> TimelineRoadmapCard(widget = widget)
                is RichWidget.ChoiceForm -> InteractiveChoiceFormCard(
                    widget = widget,
                    enabled = interactiveEnabled,
                    onSubmit = onSubmitInteractiveReply,
                )
                is RichWidget.Comparison -> ComparisonCardsRow(widget = widget)
                is RichWidget.LinkCards -> RichLinkCardsSection(
                    widget = widget,
                    onOpenLink = onOpenLink,
                )
                is RichWidget.GeneratedMedia -> GeneratedMediaCard(
                    widget = widget,
                    onEditPromptRequested = onPrefillDraft,
                    onOpenLink = onOpenLink,
                )
                is RichWidget.DocumentArtifact -> DocumentArtifactCard(
                    widget = widget,
                    onOpenLink = onOpenLink,
                    onContinueEditing = { if (interactiveEnabled) onRevision(widget) },
                )
            }
        }
        if (payload.citations.isNotEmpty()) {
            SourcesCitationStrip(
                citations = payload.citations,
                onOpenLink = onOpenLink,
            )
        }
    }
}

@Composable
private fun ImageGalleryCard(
    widget: RichWidget.ImageGallery,
    onOpenLink: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (widget.title.isNotBlank()) {
            Text(
                text = widget.title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = AetherOnSurface,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            widget.images.forEach { item ->
                Column(
                    modifier = Modifier
                        .width(210.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(AetherSurface)
                        .border(1.dp, AetherOutlineSoft, RoundedCornerShape(16.dp))
                        .clickable { onOpenLink(item.sourcePageUrl) },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(142.dp)
                            .background(AetherSurfaceHigh),
                    ) {
                        val bitmap by produceState<ImageBitmap?>(initialValue = null, item.imageUrl) {
                            value = fetchGalleryBitmap(item.imageUrl)
                        }
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap!!,
                                contentDescription = item.caption,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        if (item.sourceDomain.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color.Black.copy(alpha = 0.68f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = item.sourceDomain,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    if (item.caption.isNotBlank()) {
                        Text(
                            text = item.caption,
                            style = MaterialTheme.typography.bodySmall,
                            color = AetherOnSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineRoadmapCard(
    widget: RichWidget.Timeline,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(AetherSurface)
            .border(1.dp, AetherOutlineSoft, RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = widget.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = AetherOnSurface,
            )
            if (widget.subtitle.isNotBlank()) {
                Text(
                    text = widget.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = AetherOnSurfaceVariant,
                )
            }
        }

        widget.steps.forEachIndexed { index, step ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(AetherPrimary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = step.badge.take(4),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = AetherPrimary,
                            maxLines = 1,
                        )
                    }
                    if (index < widget.steps.lastIndex) {
                        Box(
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .width(2.dp)
                                .height(28.dp)
                                .background(AetherOutlineSoft),
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = step.title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = AetherOnSurface,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (step.tag.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(AetherSurfaceHigh)
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = step.tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AetherOnSurfaceVariant,
                                )
                            }
                        }
                    }
                    if (step.detail.isNotBlank()) {
                        Text(
                            text = step.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = AetherOnSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InteractiveChoiceFormCard(
    widget: RichWidget.ChoiceForm,
    enabled: Boolean,
    onSubmit: (String) -> Unit,
) {
    val selections = remember(widget.id) { mutableStateMapOf<String, Set<String>>() }
    var submitted by remember(widget.id) { mutableStateOf(false) }

    val hasAnySelection = selections.values.any { it.isNotEmpty() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(AetherSurface)
            .border(1.dp, AetherOutlineSoft, RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = widget.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = AetherOnSurface,
            )
            if (widget.subtitle.isNotBlank()) {
                Text(
                    text = widget.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = AetherOnSurfaceVariant,
                )
            }
        }

        widget.questions.forEach { q ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = q.prompt,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = AetherOnSurface,
                )
                val selectedSet = selections[q.id].orEmpty()
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    q.options.forEach { option ->
                        val isSelected = selectedSet.contains(option)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (isSelected) AetherPrimary else AetherSurfaceHigh)
                                .clickable(enabled = enabled && !submitted) {
                                    selections[q.id] = if (q.multiSelect) {
                                        if (isSelected) selectedSet - option else selectedSet + option
                                    } else {
                                        if (isSelected) emptySet() else setOf(option)
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = AetherOnPrimary,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                            Text(
                                text = option,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                                color = if (isSelected) AetherOnPrimary else AetherOnSurface,
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            Button(
                enabled = enabled && hasAnySelection && !submitted,
                onClick = {
                    val reply = widget.questions.mapNotNull { q ->
                        val chosen = selections[q.id].orEmpty()
                        if (chosen.isEmpty()) null else "${q.prompt}：${chosen.joinToString("、")}"
                    }.joinToString("\n")
                    if (reply.isNotBlank()) {
                        submitted = true
                        onSubmit(reply)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = AetherPrimary,
                    contentColor = AetherOnPrimary,
                ),
                shape = RoundedCornerShape(999.dp),
            ) {
                Text(if (submitted) "已提交" else widget.submitLabel)
            }
        }
    }
}

@Composable
private fun ComparisonCardsRow(
    widget: RichWidget.Comparison,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = widget.title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = AetherOnSurface,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            widget.items.forEach { item ->
                Column(
                    modifier = Modifier
                        .width(220.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(AetherSurface)
                        .border(1.dp, AetherOutlineSoft, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = AetherOnSurface,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (item.badge.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(AetherPrimary.copy(alpha = 0.14f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = item.badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AetherPrimary,
                                )
                            }
                        }
                    }
                    item.highlights.forEach { point ->
                        Text(
                            text = "• $point",
                            style = MaterialTheme.typography.bodySmall,
                            color = AetherOnSurface,
                        )
                    }
                    if (item.pros.isNotBlank()) {
                        Text(
                            text = "优点：${item.pros}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF2E7D32),
                        )
                    }
                    if (item.cons.isNotBlank()) {
                        Text(
                            text = "注意：${item.cons}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AetherOnSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RichLinkCardsSection(
    widget: RichWidget.LinkCards,
    onOpenLink: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (widget.title.isNotBlank()) {
            Text(
                text = widget.title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = AetherOnSurface,
            )
        }
        widget.links.forEach { link ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(AetherSurface)
                    .border(1.dp, AetherOutlineSoft, RoundedCornerShape(14.dp))
                    .clickable { onOpenLink(link.url) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Public,
                    contentDescription = null,
                    tint = AetherPrimary,
                    modifier = Modifier.size(18.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = link.title,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = AetherOnSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = link.domain,
                        style = MaterialTheme.typography.labelSmall,
                        color = AetherOnSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = "Open",
                    tint = AetherOnSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
internal fun SourcesCitationStrip(
    citations: List<SourceCitation>,
    onOpenLink: (String) -> Unit,
) {
    var expanded by remember(citations) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(AetherSurfaceHigh)
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Public,
                    contentDescription = null,
                    tint = AetherOnSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = "参考来源 (${citations.size})",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = AetherOnSurface,
                )
            }
            citations.take(5).forEach { citation ->
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(AetherSurface)
                        .border(1.dp, AetherOutlineSoft, RoundedCornerShape(999.dp))
                        .clickable { onOpenLink(citation.url) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = citation.domain.ifBlank { citation.title },
                        style = MaterialTheme.typography.labelSmall,
                        color = AetherOnSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 140.dp),
                    )
                }
            }
        }

        if (expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(AetherSurface)
                    .border(1.dp, AetherOutlineSoft, RoundedCornerShape(14.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                citations.forEachIndexed { index, citation ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenLink(citation.url) }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "${index + 1}. ${citation.title}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = AetherOnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = citation.domain,
                            style = MaterialTheme.typography.labelSmall,
                            color = AetherPrimary,
                        )
                        if (citation.snippet.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = citation.snippet,
                                style = MaterialTheme.typography.labelSmall,
                                color = AetherOnSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
