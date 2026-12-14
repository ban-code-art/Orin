package com.zhousl.aether.ui

import com.zhousl.aether.document.RevisionRef
import com.zhousl.aether.document.readRevisionRef
import com.zhousl.aether.document.toRevisionJson
import com.zhousl.aether.web.NativeWebSearchEngine
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

data class SourceCitation(
    val title: String,
    val url: String,
    val domain: String = NativeWebSearchEngine.extractDomain(url),
    val snippet: String = "",
)

data class FormQuestion(
    val id: String,
    val prompt: String,
    val multiSelect: Boolean = false,
    val options: List<String>,
)

data class TimelineStep(
    val badge: String,
    val title: String,
    val detail: String = "",
    val tag: String = "",
)

data class GalleryImageItem(
    val imageUrl: String,
    val caption: String = "",
    val sourceDomain: String = NativeWebSearchEngine.extractDomain(imageUrl),
    val sourcePageUrl: String = imageUrl,
)

data class ComparisonItem(
    val name: String,
    val badge: String = "",
    val highlights: List<String> = emptyList(),
    val pros: String = "",
    val cons: String = "",
)

sealed interface RichWidget {
    val id: String
    val title: String

    data class ChoiceForm(
        override val id: String,
        override val title: String,
        val subtitle: String = "",
        val questions: List<FormQuestion>,
        val submitLabel: String = "提交选择",
    ) : RichWidget

    data class Timeline(
        override val id: String,
        override val title: String,
        val subtitle: String = "",
        val steps: List<TimelineStep>,
    ) : RichWidget

    data class ImageGallery(
        override val id: String,
        override val title: String = "",
        val images: List<GalleryImageItem>,
    ) : RichWidget

    data class Comparison(
        override val id: String,
        override val title: String,
        val items: List<ComparisonItem>,
    ) : RichWidget

    data class LinkCards(
        override val id: String,
        override val title: String = "",
        val links: List<SourceCitation>,
    ) : RichWidget

    data class GeneratedMedia(
        override val id: String,
        override val title: String = "",
        val mediaKind: String, // "image" or "video"
        val localPath: String,
        val remoteUrl: String = "",
        val mimeType: String = "image/png",
        val prompt: String = "",
        val revisedPrompt: String = "",
        val modelId: String = "",
        val aspectRatio: String = "1:1",
    ) : RichWidget

    data class DocumentArtifact(
        override val id: String,
        override val title: String,
        val documentId: String,
        val fileName: String,
        val format: String, // md, txt, docx, pdf, html, csv, json
        val localPath: String,
        val mimeType: String,
        val version: Int = 1,
        val summary: String = "",
        val changeSummary: String = "",
        val markdownContent: String = "",
        val previousContent: String = "",
        val basedOn: RevisionRef? = null,
        val sizeBytes: Long = 0L,
    ) : RichWidget
}

data class RichMessagePayload(
    val citations: List<SourceCitation> = emptyList(),
    val widgets: List<RichWidget> = emptyList(),
) {
    val isEmpty: Boolean get() = citations.isEmpty() && widgets.isEmpty()
}

object RichMessagePayloadCodec {
    fun encode(payload: RichMessagePayload): String {
        if (payload.isEmpty) return ""
        val root = JSONObject()
        if (payload.citations.isNotEmpty()) {
            val arr = JSONArray()
            payload.citations.forEach { c ->
                arr.put(
                    JSONObject()
                        .put("title", c.title)
                        .put("url", c.url)
                        .put("domain", c.domain)
                        .put("snippet", c.snippet),
                )
            }
            root.put("citations", arr)
        }
        if (payload.widgets.isNotEmpty()) {
            val arr = JSONArray()
            payload.widgets.forEach { w -> arr.put(encodeWidget(w)) }
            root.put("widgets", arr)
        }
        return root.toString()
    }

    fun decode(rawJson: String): RichMessagePayload {
        if (rawJson.isBlank()) return RichMessagePayload()
        return runCatching {
            val root = JSONObject(rawJson)
            val citations = parseCitations(root.optJSONArray("citations"))
            val widgets = mutableListOf<RichWidget>()
            val rawWidgets = root.optJSONArray("widgets")
            if (rawWidgets != null) {
                for (i in 0 until rawWidgets.length()) {
                    rawWidgets.optJSONObject(i)?.let { parseWidgetJson(it) }?.let { widgets += it }
                }
            }
            RichMessagePayload(citations = citations, widgets = widgets)
        }.getOrDefault(RichMessagePayload())
    }

    /**
     * Parses a widget emitted by the LLM via the built-in `render_widget` tool.
     */
    fun parseWidgetFromToolArgs(argsJson: String): RichWidget? = runCatching {
        parseWidgetJson(JSONObject(argsJson))
    }.getOrNull()

    private fun parseWidgetJson(obj: JSONObject): RichWidget? {
        val type = obj.optString("widget_type").ifBlank { obj.optString("type") }.trim().lowercase()
        val id = obj.optString("id").ifBlank { "widget-${UUID.randomUUID()}" }
        val title = obj.optString("title").trim()
        val payload = obj.optJSONObject("payload") ?: obj

        return when (type) {
            "choice_form", "form", "poll" -> {
                val questions = mutableListOf<FormQuestion>()
                val rawQuestions = payload.optJSONArray("questions")
                if (rawQuestions != null) {
                    for (i in 0 until rawQuestions.length()) {
                        val q = rawQuestions.optJSONObject(i) ?: continue
                        val opts = readStringArray(q.optJSONArray("options"))
                        val prompt = q.optString("prompt").ifBlank { q.optString("question") }.trim()
                        if (prompt.isNotBlank() && opts.size >= 2) {
                            questions += FormQuestion(
                                id = q.optString("id").ifBlank { "q_$i" },
                                prompt = prompt,
                                multiSelect = q.optBoolean("multi_select", false),
                                options = opts,
                            )
                        }
                    }
                } else {
                    // Single-question shorthand: { title, options: [...], multi_select }
                    val opts = readStringArray(payload.optJSONArray("options"))
                    if (opts.size >= 2) {
                        questions += FormQuestion(
                            id = "q_0",
                            prompt = payload.optString("prompt").ifBlank { title.ifBlank { "请选择" } },
                            multiSelect = payload.optBoolean("multi_select", false),
                            options = opts,
                        )
                    }
                }
                if (questions.isEmpty()) null else RichWidget.ChoiceForm(
                    id = id,
                    title = title.ifBlank { "快速选择" },
                    subtitle = payload.optString("subtitle").trim(),
                    questions = questions,
                    submitLabel = payload.optString("submit_label").trim().ifBlank { "提交选择" },
                )
            }

            "timeline", "roadmap" -> {
                val steps = mutableListOf<TimelineStep>()
                val rawSteps = payload.optJSONArray("steps") ?: payload.optJSONArray("items")
                if (rawSteps != null) {
                    for (i in 0 until rawSteps.length()) {
                        val s = rawSteps.optJSONObject(i) ?: continue
                        val stepTitle = s.optString("title").trim()
                        if (stepTitle.isBlank()) continue
                        steps += TimelineStep(
                            badge = s.optString("badge").trim().ifBlank { s.optString("phase").trim().ifBlank { "${i + 1}" } },
                            title = stepTitle,
                            detail = s.optString("detail").trim().ifBlank { s.optString("description").trim() },
                            tag = s.optString("tag").trim().ifBlank { s.optString("duration").trim() },
                        )
                    }
                }
                if (steps.isEmpty()) null else RichWidget.Timeline(
                    id = id,
                    title = title.ifBlank { "路线图" },
                    subtitle = payload.optString("subtitle").trim(),
                    steps = steps,
                )
            }

            "image_gallery", "gallery", "images" -> {
                val images = mutableListOf<GalleryImageItem>()
                val rawImages = payload.optJSONArray("images")
                if (rawImages != null) {
                    for (i in 0 until rawImages.length()) {
                        val img = rawImages.optJSONObject(i) ?: continue
                        val url = img.optString("image_url").ifBlank { img.optString("url") }.trim()
                        if (!NativeWebSearchEngine.isSafeImageUrl(url)) continue
                        val pageUrl = img.optString("source_page_url").ifBlank { img.optString("source_url") }.ifBlank { url }
                        val domain = img.optString("source_domain").ifBlank { NativeWebSearchEngine.extractDomain(pageUrl) }
                        images += GalleryImageItem(
                            imageUrl = url,
                            caption = img.optString("caption").ifBlank { img.optString("title") }.trim(),
                            sourceDomain = domain,
                            sourcePageUrl = pageUrl,
                        )
                    }
                }
                if (images.isEmpty()) null else RichWidget.ImageGallery(
                    id = id,
                    title = title,
                    images = images,
                )
            }

            "comparison", "compare" -> {
                val items = mutableListOf<ComparisonItem>()
                val rawItems = payload.optJSONArray("items")
                if (rawItems != null) {
                    for (i in 0 until rawItems.length()) {
                        val item = rawItems.optJSONObject(i) ?: continue
                        val name = item.optString("name").ifBlank { item.optString("title") }.trim()
                        if (name.isBlank()) continue
                        items += ComparisonItem(
                            name = name,
                            badge = item.optString("badge").trim(),
                            highlights = readStringArray(item.optJSONArray("highlights")),
                            pros = item.optString("pros").trim(),
                            cons = item.optString("cons").trim(),
                        )
                    }
                }
                if (items.isEmpty()) null else RichWidget.Comparison(
                    id = id,
                    title = title.ifBlank { "方案对比" },
                    items = items,
                )
            }

            "link_cards", "links" -> {
                val links = parseCitations(payload.optJSONArray("links"))
                if (links.isEmpty()) null else RichWidget.LinkCards(
                    id = id,
                    title = title,
                    links = links,
                )
            }

            "generated_media" -> {
                val localPath = payload.optString("local_path").trim()
                val remoteUrl = payload.optString("remote_url").trim()
                if (localPath.isBlank() && remoteUrl.isBlank()) null else RichWidget.GeneratedMedia(
                    id = id,
                    title = title,
                    mediaKind = payload.optString("media_kind").trim().ifBlank { "image" },
                    localPath = localPath,
                    remoteUrl = remoteUrl,
                    mimeType = payload.optString("mime_type").trim().ifBlank { "image/png" },
                    prompt = payload.optString("prompt").trim(),
                    revisedPrompt = payload.optString("revised_prompt").trim(),
                    modelId = payload.optString("model_id").trim(),
                    aspectRatio = payload.optString("aspect_ratio").trim().ifBlank { "1:1" },
                )
            }

            "document_artifact" -> {
                val localPath = payload.optString("local_path").trim()
                val fileName = payload.optString("file_name").trim()
                if (localPath.isBlank() && fileName.isBlank()) null else RichWidget.DocumentArtifact(
                    id = id,
                    title = title.ifBlank { fileName.substringBeforeLast('.') },
                    documentId = payload.optString("document_id").trim().ifBlank { id },
                    fileName = fileName.ifBlank { "document.md" },
                    format = payload.optString("format").trim().ifBlank { "md" },
                    localPath = localPath,
                    mimeType = payload.optString("mime_type").trim().ifBlank { "text/markdown" },
                    version = payload.optInt("version", 1).coerceAtLeast(1),
                    summary = payload.optString("summary").trim(),
                    changeSummary = payload.optString("change_summary").trim(),
                    markdownContent = payload.optString("markdown_content"),
                    previousContent = payload.optString("previous_content"),
                    basedOn = payload.readRevisionRef("based_on"),
                    sizeBytes = payload.optLong("size_bytes", 0L).coerceAtLeast(0L),
                )
            }

            else -> null
        }
    }

    private fun encodeWidget(widget: RichWidget): JSONObject = when (widget) {
        is RichWidget.ChoiceForm -> JSONObject()
            .put("type", "choice_form")
            .put("id", widget.id)
            .put("title", widget.title)
            .put("subtitle", widget.subtitle)
            .put("submit_label", widget.submitLabel)
            .put(
                "questions",
                JSONArray().apply {
                    widget.questions.forEach { q ->
                        put(
                            JSONObject()
                                .put("id", q.id)
                                .put("prompt", q.prompt)
                                .put("multi_select", q.multiSelect)
                                .put("options", JSONArray(q.options)),
                        )
                    }
                },
            )

        is RichWidget.Timeline -> JSONObject()
            .put("type", "timeline")
            .put("id", widget.id)
            .put("title", widget.title)
            .put("subtitle", widget.subtitle)
            .put(
                "steps",
                JSONArray().apply {
                    widget.steps.forEach { s ->
                        put(
                            JSONObject()
                                .put("badge", s.badge)
                                .put("title", s.title)
                                .put("detail", s.detail)
                                .put("tag", s.tag),
                        )
                    }
                },
            )

        is RichWidget.ImageGallery -> JSONObject()
            .put("type", "image_gallery")
            .put("id", widget.id)
            .put("title", widget.title)
            .put(
                "images",
                JSONArray().apply {
                    widget.images.forEach { img ->
                        put(
                            JSONObject()
                                .put("image_url", img.imageUrl)
                                .put("caption", img.caption)
                                .put("source_domain", img.sourceDomain)
                                .put("source_page_url", img.sourcePageUrl),
                        )
                    }
                },
            )

        is RichWidget.Comparison -> JSONObject()
            .put("type", "comparison")
            .put("id", widget.id)
            .put("title", widget.title)
            .put(
                "items",
                JSONArray().apply {
                    widget.items.forEach { item ->
                        put(
                            JSONObject()
                                .put("name", item.name)
                                .put("badge", item.badge)
                                .put("highlights", JSONArray(item.highlights))
                                .put("pros", item.pros)
                                .put("cons", item.cons),
                        )
                    }
                },
            )

        is RichWidget.LinkCards -> JSONObject()
            .put("type", "link_cards")
            .put("id", widget.id)
            .put("title", widget.title)
            .put(
                "links",
                JSONArray().apply {
                    widget.links.forEach { l ->
                        put(
                            JSONObject()
                                .put("title", l.title)
                                .put("url", l.url)
                                .put("domain", l.domain)
                                .put("snippet", l.snippet),
                        )
                    }
                },
            )

        is RichWidget.GeneratedMedia -> JSONObject()
            .put("type", "generated_media")
            .put("id", widget.id)
            .put("title", widget.title)
            .put("media_kind", widget.mediaKind)
            .put("local_path", widget.localPath)
            .put("remote_url", widget.remoteUrl)
            .put("mime_type", widget.mimeType)
            .put("prompt", widget.prompt)
            .put("revised_prompt", widget.revisedPrompt)
            .put("model_id", widget.modelId)
            .put("aspect_ratio", widget.aspectRatio)

        is RichWidget.DocumentArtifact -> JSONObject()
            .put("type", "document_artifact")
            .put("id", widget.id)
            .put("title", widget.title)
            .put("document_id", widget.documentId)
            .put("file_name", widget.fileName)
            .put("format", widget.format)
            .put("local_path", widget.localPath)
            .put("mime_type", widget.mimeType)
            .put("version", widget.version)
            .put("summary", widget.summary)
            .put("change_summary", widget.changeSummary)
            .put("markdown_content", widget.markdownContent)
            .put("previous_content", widget.previousContent)
            .put("based_on", widget.basedOn?.toRevisionJson())
            .put("size_bytes", widget.sizeBytes)
    }

    private fun parseCitations(arr: JSONArray?): List<SourceCitation> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val url = item.optString("url").trim()
                if (url.isBlank()) continue
                add(
                    SourceCitation(
                        title = item.optString("title").trim().ifBlank { NativeWebSearchEngine.extractDomain(url) },
                        url = url,
                        domain = item.optString("domain").trim().ifBlank { NativeWebSearchEngine.extractDomain(url) },
                        snippet = item.optString("snippet").trim(),
                    ),
                )
            }
        }
    }

    private fun readStringArray(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val s = arr.optString(i).trim()
                if (s.isNotBlank()) add(s)
            }
        }
    }
}
