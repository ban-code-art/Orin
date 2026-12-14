package com.zhousl.aether.ui

import com.zhousl.aether.document.RevisionDecision
import com.zhousl.aether.document.RevisionRef
import com.zhousl.aether.document.RevisionSource
import com.zhousl.aether.document.resolveRevision

internal fun AetherUiState.withRevision(messageId: String, card: RichWidget.DocumentArtifact) =
    copy(draftRevision = RevisionRef(currentSessionId, messageId, card.documentId, card.version))

internal fun replayBranch(history: List<ChatMessage>, index: Int, newId: String): List<ChatMessage>? {
    val original = history.getOrNull(index) ?: return null
    if (original.author != MessageAuthor.User || original.summaryOnly || original.revisionRefInvalid) return null
    return createEditedMessageBranch(history, original.id, original.copy(id = newId, branchGroup = null))
}

/** Traverse inactive tails only. The selected tail is already present in its parent. */
internal fun resolveDocumentRevision(
    sessionId: String,
    history: List<ChatMessage>,
    ref: RevisionRef,
    prefix: Int = history.size,
): RevisionDecision {
    val active = mutableListOf<RevisionSource>()
    val retained = mutableListOf<RevisionSource>()
    val pending = ArrayDeque<List<ChatMessage>>()
    pending.add(history)
    while (pending.isNotEmpty()) {
        val branch = pending.removeFirst()
        branch.forEachIndexed { index, message ->
            if (message.summaryOnly) return RevisionDecision.InvalidCounter
            message.branchGroup?.let { group ->
                if (group.selectedIndex !in group.branches.indices) return RevisionDecision.InvalidCounter
                group.branches.forEachIndexed { n, tail ->
                    if (tail.isEmpty()) return RevisionDecision.InvalidCounter
                    if (n != group.selectedIndex) pending.add(tail)
                }
            }
            if (message.author != MessageAuthor.Agent || message.providerPayloadJson.isBlank()) return@forEachIndexed
            val payload = RichMessagePayloadCodec.decode(message.providerPayloadJson)
            if (payload.isEmpty && message.providerPayloadJson.contains("document_artifact")) {
                return RevisionDecision.InvalidCounter
            }
            for (card in payload.widgets.filterIsInstance<RichWidget.DocumentArtifact>()) {
                if (card.documentId != ref.documentId) continue
                val source = RevisionSource(
                    RevisionRef(sessionId, message.id, card.documentId, card.version), card.markdownContent,
                )
                if (branch === history && index < prefix && !message.isIncomplete) active += source
                else retained += source
            }
        }
    }
    return resolveRevision(sessionId, ref, active, listOf(retained))
}
