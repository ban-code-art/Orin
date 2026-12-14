package com.zhousl.aether.ui

import com.zhousl.aether.document.RevisionDecision
import com.zhousl.aether.document.RevisionRef
import org.junit.Assert.*
import org.junit.Test

class DocumentRevisionDraftTest {
    private val ref = RevisionRef("S", "m1", "D", 1)
    private fun card(doc: String, version: Int, body: String) =
        RichWidget.DocumentArtifact("$doc$version", "title", doc, "file.md", "md", "", "text/markdown",
            version = version, markdownContent = body)

    private fun reply(id: String, vararg cards: RichWidget) = ChatMessage(
        id, MessageAuthor.Agent, "answer", responseGroupId = "group",
        providerPayloadJson = RichMessagePayloadCodec.encode(RichMessagePayload(widgets = cards.toList())),
    )

    private val first = reply("m1", card("E", 1, "other"), card("D", 1, "pine"))
    private val user = ChatMessage("u", MessageAuthor.User, "edit", revisionRef = ref)
    private val second = reply("m2", card("D", 2, "sea"))
    private val history = listOf(first, user, second)

    @Test fun secondCardUsesItsOwnMessageAndRemovingTagKeepsInput() {
        val state = AetherUiState(currentSessionId = "S", draftInput = "draft")
        val selected = state.withRevision("m1", card("D", 1, "pine"))
        assertEquals(ref, selected.draftRevision)
        assertEquals(state.copy(draftSelectedModelKey = "next"),
            selected.copy(draftSelectedModelKey = "next").copy(draftRevision = null))
        val decision = resolveDocumentRevision("S", history, ref) as RevisionDecision.Ready
        assertEquals("pine", decision.source.markdown)
        assertEquals(3, decision.nextVersion)
    }

    @Test fun replayKeepsOriginalTailAndCountsHiddenVersions() {
        val retry = replayBranch(history, 1, "new")!!
        assertEquals(ref, retry.last().revisionRef)
        val decision = resolveDocumentRevision("S", retry, ref, retry.lastIndex) as RevisionDecision.Ready
        assertEquals(3, decision.nextVersion)
        val reopened = switchMessageBranch(retry, "new", -1)!!
        assertEquals(history.map { it.id }, reopened.map { it.id })
        assertEquals("sea", (resolveDocumentRevision("S", reopened, ref.copy(messageId = "m2", version = 2))
            as RevisionDecision.Ready).source.markdown)
    }

    @Test fun replayRejectsBrokenReferencesAndForwardSelection() {
        assertNull(replayBranch(listOf(user.copy(revisionRefInvalid = true)), 0, "new"))
        assertNull(replayBranch(listOf(user.copy(summaryOnly = true)), 0, "new"))
        assertEquals(RevisionDecision.Unavailable,
            resolveDocumentRevision("S", history, ref.copy(messageId = "m2", version = 2), 1))
        assertEquals(RevisionDecision.InvalidCounter,
            resolveDocumentRevision("S", history + second.copy(summaryOnly = true), ref))
    }
}
