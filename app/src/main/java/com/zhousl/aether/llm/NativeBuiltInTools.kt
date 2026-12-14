package com.zhousl.aether.llm

import org.json.JSONArray
import org.json.JSONObject

/**
 * Built-in ChatGPT-style native tool definitions (web search, image search,
 * webpage reading, and rich interactive message widgets).
 */
object NativeBuiltInTools {
    const val TOOL_SEARCH_WEB = "search_web"
    const val TOOL_SEARCH_IMAGES = "search_images"
    const val TOOL_FETCH_WEB_PAGE = "fetch_web_page"
    const val TOOL_RENDER_WIDGET = "render_widget"
    const val TOOL_GENERATE_IMAGE = "generate_image"
    const val TOOL_GENERATE_VIDEO = "generate_video"
    const val TOOL_CREATE_DOCUMENT = "create_document"
    const val TOOL_UPDATE_DOCUMENT = "update_document"
    const val TOOL_BROWSER_OPEN = "browser_open"
    const val TOOL_BROWSER_READ_PAGE = "browser_read_page"
    const val TOOL_BROWSER_CLICK = "browser_click"
    const val TOOL_BROWSER_TYPE = "browser_type"
    const val TOOL_BROWSER_SCROLL = "browser_scroll"

    fun buildTools(
        webSearchEnabled: Boolean,
        richWidgetsEnabled: Boolean,
        imageGenEnabled: Boolean = false,
        videoGenEnabled: Boolean = false,
        documentToolsEnabled: Boolean = true,
        browserToolsEnabled: Boolean = true,
    ): List<NativeToolSchema> = buildList {
        if (webSearchEnabled) {
            add(
                NativeToolSchema(
                    name = TOOL_SEARCH_WEB,
                    description = "Search the live web for up-to-date facts, news, documentation, travel guides, or product details. Returns titles, URLs, domains, snippets, and optional images.",
                    parametersJson = JSONObject()
                        .put("type", "object")
                        .put(
                            "properties",
                            JSONObject()
                                .put(
                                    "query",
                                    JSONObject()
                                        .put("type", "string")
                                        .put("description", "Focused web search query."),
                                )
                                .put(
                                    "max_results",
                                    JSONObject()
                                        .put("type", "integer")
                                        .put("description", "Number of results (1-8, default 5)."),
                                ),
                        )
                        .put("required", JSONArray().put("query")),
                ),
            )
            add(
                NativeToolSchema(
                    name = TOOL_SEARCH_IMAGES,
                    description = "Search verified web images to visually illustrate places, products, dishes, people, science concepts, or guides. Automatically displays a visual gallery with source badges.",
                    parametersJson = JSONObject()
                        .put("type", "object")
                        .put(
                            "properties",
                            JSONObject()
                                .put(
                                    "query",
                                    JSONObject()
                                        .put("type", "string")
                                        .put("description", "Visual image search query."),
                                )
                                .put(
                                    "title",
                                    JSONObject()
                                        .put("type", "string")
                                        .put("description", "Optional short gallery caption."),
                                ),
                        )
                        .put("required", JSONArray().put("query")),
                ),
            )
            add(
                NativeToolSchema(
                    name = TOOL_FETCH_WEB_PAGE,
                    description = "Read the main text content of a specific web page URL in clean Markdown.",
                    parametersJson = JSONObject()
                        .put("type", "object")
                        .put(
                            "properties",
                            JSONObject().put(
                                "url",
                                JSONObject()
                                    .put("type", "string")
                                    .put("description", "Full https:// URL to read."),
                            ),
                        )
                        .put("required", JSONArray().put("url")),
                ),
            )
        }

        if (richWidgetsEnabled) {
            add(
                NativeToolSchema(
                    name = TOOL_RENDER_WIDGET,
                    description = "Render a native interactive UI card directly below your response like ChatGPT mobile. Use `choice_form` when asking the user to pick options/preferences (e.g., trip planning, study plan), `timeline` for roadmaps/itineraries/learning paths, `comparison` for comparing options, or `link_cards` for curated links.",
                    parametersJson = JSONObject()
                        .put("type", "object")
                        .put(
                            "properties",
                            JSONObject()
                                .put(
                                    "widget_type",
                                    JSONObject()
                                        .put("type", "string")
                                        .put("enum", JSONArray(listOf("choice_form", "timeline", "comparison", "link_cards")))
                                        .put("description", "Widget kind to render."),
                                )
                                .put("title", JSONObject().put("type", "string"))
                                .put("subtitle", JSONObject().put("type", "string"))
                                .put(
                                    "questions",
                                    JSONObject()
                                        .put("type", "array")
                                        .put("description", "For choice_form: array of {id, prompt, multi_select, options: [...]}"),
                                )
                                .put(
                                    "steps",
                                    JSONObject()
                                        .put("type", "array")
                                        .put("description", "For timeline: array of {badge, title, detail, tag}"),
                                )
                                .put(
                                    "items",
                                    JSONObject()
                                        .put("type", "array")
                                        .put("description", "For comparison: array of {name, badge, highlights: [...], pros, cons}"),
                                )
                                .put(
                                    "links",
                                    JSONObject()
                                        .put("type", "array")
                                        .put("description", "For link_cards: array of {title, url, snippet}"),
                                ),
                        )
                        .put("required", JSONArray().put("widget_type").put("title")),
                ),
            )
        }

        if (imageGenEnabled) {
            add(
                NativeToolSchema(
                    name = TOOL_GENERATE_IMAGE,
                    description = "Generate or edit an AI image directly in the conversation whenever the user asks to draw, illustrate, design, create, or modify an image. Write a vivid, detailed prompt capturing subject, composition, lighting, and artistic style.",
                    parametersJson = JSONObject()
                        .put("type", "object")
                        .put(
                            "properties",
                            JSONObject()
                                .put(
                                    "prompt",
                                    JSONObject()
                                        .put("type", "string")
                                        .put("description", "Rich visual prompt describing the image to generate or the exact edits to apply."),
                                )
                                .put(
                                    "size",
                                    JSONObject()
                                        .put("type", "string")
                                        .put("enum", JSONArray(listOf("1024x1024", "1536x1024", "1024x1536")))
                                        .put("description", "Optional aspect size: 1024x1024 (square), 1536x1024 (landscape), 1024x1536 (portrait)."),
                                )
                                .put(
                                    "quality",
                                    JSONObject()
                                        .put("type", "string")
                                        .put("enum", JSONArray(listOf("standard", "hd")))
                                        .put("description", "Image rendering quality."),
                                )
                                .put(
                                    "edit_previous_image",
                                    JSONObject()
                                        .put("type", "boolean")
                                        .put("description", "Set true when modifying the user's uploaded photo or the most recent AI-generated image in this chat."),
                                ),
                        )
                        .put("required", JSONArray().put("prompt")),
                ),
            )
        }

        if (videoGenEnabled) {
            add(
                NativeToolSchema(
                    name = TOOL_GENERATE_VIDEO,
                    description = "Generate a short AI video clip directly in the conversation when the user asks to create or animate a video. Describe camera motion, subject action, scene, lighting, and mood.",
                    parametersJson = JSONObject()
                        .put("type", "object")
                        .put(
                            "properties",
                            JSONObject()
                                .put(
                                    "prompt",
                                    JSONObject()
                                        .put("type", "string")
                                        .put("description", "Detailed cinematic video prompt including movement, framing, and lighting."),
                                )
                                .put(
                                    "aspect_ratio",
                                    JSONObject()
                                        .put("type", "string")
                                        .put("enum", JSONArray(listOf("16:9", "9:16", "1:1")))
                                        .put("description", "Video aspect ratio."),
                                )
                                .put(
                                    "duration_seconds",
                                    JSONObject()
                                        .put("type", "integer")
                                        .put("description", "Video length in seconds (typically 5 or 10)."),
                                )
                                .put(
                                    "use_reference_image",
                                    JSONObject()
                                        .put("type", "boolean")
                                        .put("description", "Set true to animate the latest uploaded or generated image."),
                                ),
                        )
                        .put("required", JSONArray().put("prompt")),
                ),
            )
        }

        if (documentToolsEnabled) {
            add(
                NativeToolSchema(
                    name = TOOL_CREATE_DOCUMENT,
                    description = "Generate a real downloadable document file (.md, .txt, .docx, .pdf, .html, .csv, .json) and attach a native preview/save/share card in the chat. Use whenever the user asks to write or export a report, proposal, resume, contract, table, guide, or document file.",
                    parametersJson = JSONObject()
                        .put("type", "object")
                        .put(
                            "properties",
                            JSONObject()
                                .put("title", JSONObject().put("type", "string").put("description", "Clear document title (used for filename)."))
                                .put(
                                    "format",
                                    JSONObject()
                                        .put("type", "string")
                                        .put("enum", JSONArray(listOf("md", "txt", "docx", "pdf", "html", "csv", "json")))
                                        .put("description", "Output file format. Default `docx` for Word/formal docs, `pdf` for shareable print docs, `md` for notes/tech docs, `csv` for tables."),
                                )
                                .put(
                                    "content_markdown",
                                    JSONObject()
                                        .put("type", "string")
                                        .put("description", "Complete, well-structured document body in Markdown (or raw CSV/JSON when format is csv/json)."),
                                )
                                .put("summary", JSONObject().put("type", "string").put("description", "One-sentence summary of the generated document.")),
                        )
                        .put("required", JSONArray().put("title").put("format").put("content_markdown")),
                ),
            )
            add(
                NativeToolSchema(
                    name = TOOL_UPDATE_DOCUMENT,
                    description = "Revise or rewrite a document uploaded by the user (referencing its `att_...` Document ID) or an earlier generated document (`doc-...`), returning a new versioned file with automatic before/after Diff view.",
                    parametersJson = JSONObject()
                        .put("type", "object")
                        .put(
                            "properties",
                            JSONObject()
                                .put("source_document_id", JSONObject().put("type", "string").put("description", "ID of the uploaded file (`att_...`) or previous document (`doc-...`) being revised. Leave blank to automatically target the latest document in chat."))
                                .put("title", JSONObject().put("type", "string").put("description", "Document title."))
                                .put(
                                    "format",
                                    JSONObject()
                                        .put("type", "string")
                                        .put("enum", JSONArray(listOf("md", "txt", "docx", "pdf", "html", "csv", "json")))
                                        .put("description", "Output format (usually matching the original format unless user asks to convert)."),
                                )
                                .put("content_markdown", JSONObject().put("type", "string").put("description", "Complete revised document content."))
                                .put("change_summary", JSONObject().put("type", "string").put("description", "Concise summary of what was modified in this version.")),
                        )
                        .put("required", JSONArray().put("title").put("format").put("content_markdown").put("change_summary")),
                ),
            )
        }

        if (browserToolsEnabled) {
            add(
                NativeToolSchema(
                    name = TOOL_BROWSER_OPEN,
                    description = "Open the built-in interactive Android WebView browser and navigate to a URL (or search query). Use whenever the user asks to open the built-in browser, browse a website visually, or perform interactive webpage tasks.",
                    parametersJson = JSONObject()
                        .put("type", "object")
                        .put(
                            "properties",
                            JSONObject().put(
                                "url",
                                JSONObject().put("type", "string").put("description", "Full https:// URL or search query to open."),
                            ),
                        )
                        .put("required", JSONArray().put("url")),
                ),
            )
            add(
                NativeToolSchema(
                    name = TOOL_BROWSER_READ_PAGE,
                    description = "Read the currently open in-app browser page's title, readable text, and numbered interactive elements (`[1]`, `[2]`, ...) so you can inspect or click/type.",
                    parametersJson = JSONObject()
                        .put("type", "object")
                        .put("properties", JSONObject()),
                ),
            )
            add(
                NativeToolSchema(
                    name = TOOL_BROWSER_CLICK,
                    description = "Click a numbered interactive element from the latest `browser_read_page` output, highlighting it briefly on screen for the user.",
                    parametersJson = JSONObject()
                        .put("type", "object")
                        .put(
                            "properties",
                            JSONObject().put(
                                "element_id",
                                JSONObject().put("type", "integer").put("description", "The numeric element ID shown in `browser_read_page`."),
                            ),
                        )
                        .put("required", JSONArray().put("element_id")),
                ),
            )
            add(
                NativeToolSchema(
                    name = TOOL_BROWSER_TYPE,
                    description = "Type text into a numbered input/textarea element in the in-app browser and optionally submit the form.",
                    parametersJson = JSONObject()
                        .put("type", "object")
                        .put(
                            "properties",
                            JSONObject()
                                .put("element_id", JSONObject().put("type", "integer"))
                                .put("text", JSONObject().put("type", "string"))
                                .put("submit", JSONObject().put("type", "boolean").put("description", "Set true to press Enter / submit form after typing.")),
                        )
                        .put("required", JSONArray().put("element_id").put("text")),
                ),
            )
            add(
                NativeToolSchema(
                    name = TOOL_BROWSER_SCROLL,
                    description = "Scroll the in-app browser viewport.",
                    parametersJson = JSONObject()
                        .put("type", "object")
                        .put(
                            "properties",
                            JSONObject().put(
                                "direction",
                                JSONObject().put("type", "string").put("enum", JSONArray(listOf("down", "up", "top", "bottom"))),
                            ),
                        )
                        .put("required", JSONArray().put("direction")),
                ),
            )
        }
    }

    fun toOpenAiAssistantToolCallsJson(toolCalls: List<NativeToolCall>): JSONObject {
        val arr = JSONArray()
        toolCalls.forEach { tc ->
            arr.put(
                JSONObject()
                    .put("id", tc.id)
                    .put("type", "function")
                    .put(
                        "function",
                        JSONObject()
                            .put("name", tc.name)
                            .put("arguments", tc.argumentsJson),
                    ),
            )
        }
        return JSONObject().put("tool_calls", arr)
    }
}
