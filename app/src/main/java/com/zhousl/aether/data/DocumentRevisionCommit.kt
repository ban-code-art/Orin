package com.zhousl.aether.data

import com.zhousl.aether.document.DocumentFormat
import com.zhousl.aether.document.NativeDocumentEngine
import com.zhousl.aether.llm.NativeBuiltInTools
import com.zhousl.aether.llm.NativeToolCall
import com.zhousl.aether.ui.ChatMessage
import com.zhousl.aether.ui.ChatSession
import com.zhousl.aether.ui.MessageAuthor
import com.zhousl.aether.ui.RichWidget
import com.zhousl.aether.ui.syncActiveBranches
import java.util.UUID
import org.json.JSONObject

internal fun SessionTurnRequest.requireRevisionBaseline(session: ChatSession) {
    val frozen = requireNotNull(revision)
    check(session.id == sessionId && session.selectedModelKey == frozen.selectedModelKey &&
        session.messages == requestMessages &&
        session.prepareRevision(frozen.inputLimit).decision == frozen.decision) {
        "会话、分支或原稿已变化，请重新选择"
    }
}

internal fun RevisionTurn.writeCandidate(
    engine: NativeDocumentEngine,
    call: NativeToolCall,
    instruction: String,
): RichWidget.DocumentArtifact {
    require(call.name == NativeBuiltInTools.TOOL_UPDATE_DOCUMENT) { "只能更新所选文档" }
    val args = JSONObject(call.argumentsJson)
    fun field(key: String) = (args.opt(key) as? String)?.takeIf { it.isNotBlank() }
        ?: throw IllegalArgumentException("文档参数缺失或类型错误：$key")
    val source = decision.source
    val id = field("source_document_id")
    val body = field("content_markdown")
    val summary = field("change_summary")
    val expected = DocumentFormat.entries.singleOrNull { it.ext == format }
    require(expected != null && field("format") == format && id == source.ref.documentId) {
        "原稿或格式不匹配，未保存"
    }
    if (!source.acceptsRevision(id, instruction, body)) {
        val original = source.markdown.lines()
        val proposed = body.lines()
        val index = (1 until maxOf(original.size, proposed.size)).firstOrNull {
            original.getOrNull(it) != proposed.getOrNull(it)
        } ?: 0
        throw RevisionDifference("正文也发生变化，未保存。请确认后重新提交。\n" +
            "第 ${index + 1} 行原文：${original.getOrNull(index).orEmpty().take(200)}\n" +
            "建议：${proposed.getOrNull(index).orEmpty().take(200)}")
    }
    val doc = engine.generateDocument(
        documentId = id, title = field("title"), format = expected, markdownContent = body,
        version = decision.nextVersion, previousContent = source.markdown,
        summary = summary, changeSummary = summary,
    )
    return RichWidget.DocumentArtifact(
        id = "docw-${UUID.randomUUID()}", title = doc.title, documentId = id, fileName = doc.fileName,
        format = doc.format.ext, localPath = doc.localPath, mimeType = doc.mimeType,
        version = doc.version, summary = summary, changeSummary = summary,
        markdownContent = doc.markdownContent, previousContent = source.markdown,
        basedOn = source.ref, sizeBytes = doc.sizeBytes,
    )
}

internal class RevisionDifference(val userDetail: String) : Exception("正文超出允许的修改范围")

internal fun SessionTurnRequest.requireRevisionCheckpoint(session: ChatSession, result: ChatMessage) {
    val pending = session.messages.lastOrNull()
    check(pending != null && pending.isIncomplete && pending.author == MessageAuthor.Agent &&
        pending.id == result.id && pending.providerPayloadJson == result.providerPayloadJson) {
        "修订记录已变化，请重新打开会话"
    }
    // The selected branch also contains the pending reply. Remove it from both views.
    val history = syncActiveBranches(session.messages.dropLast(1))
    requireRevisionBaseline(session.copy(messages = history, messageCount = history.size))
}

/** The incomplete checkpoint and the final answer always share one result ID. */
internal fun ChatSession.withRevisionResult(request: SessionTurnRequest, result: ChatMessage): ChatSession {
    check(result.author == MessageAuthor.Agent && result.id.isNotBlank())
    val history = if (result.isIncomplete) {
        check(messages.none { it.id == result.id })
        request.requireRevisionBaseline(this)
        messages
    } else {
        request.requireRevisionCheckpoint(this, result)
        messages.dropLast(1)
    }
    val next = syncActiveBranches(history + result)
    return copy(messages = next, messageCount = next.size,
        lastMessageAtMillis = result.createdAtMillis, preview = result.text.take(120))
}
