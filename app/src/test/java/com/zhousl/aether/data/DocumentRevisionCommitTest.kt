package com.zhousl.aether.data

import com.zhousl.aether.document.*
import org.junit.Assert.*
import com.zhousl.aether.ui.ChatMessage
import com.zhousl.aether.ui.ChatSession
import com.zhousl.aether.ui.MessageAuthor
import com.zhousl.aether.ui.RichWidget
import com.zhousl.aether.ui.RichMessagePayload
import com.zhousl.aether.ui.RichMessagePayloadCodec
import org.junit.Test

class DocumentRevisionCommitTest {
    private val source = RevisionSource(RevisionRef("S","m1","D",1), "# old\n\npine")

    @Test fun checkpointAndFinalAnswerKeepSameIdAcrossRestart() {
        val card = RichWidget.DocumentArtifact("w", "title", "D", "d.md", "md", "", "text/markdown",
            markdownContent = source.markdown)
        fun payload(w: RichWidget) = RichMessagePayloadCodec.encode(RichMessagePayload(widgets = listOf(w)))
        val history = listOf(
            ChatMessage("m1", MessageAuthor.Agent, "old", providerPayloadJson = payload(card)),
            ChatMessage("u", MessageAuthor.User, "edit", revisionRef = source.ref),
        )
        val session = ChatSession("S", "title", "", messages = history)
        val request = SessionTurnRequest("S", AppSettings(), history, revision = session.prepareRevision(8192))
        val result = ChatMessage("result", MessageAuthor.Agent, "pending", isIncomplete = true,
            providerPayloadJson = payload(card.copy(version = 2, basedOn = source.ref)))
        val saved = session.withRevisionResult(request, result)
        val back = parseChatSessions(serializeChatSessions(listOf(saved))).single()
        val done = back.withRevisionResult(request, result.copy(text = "done", isIncomplete = false))
        assertEquals(listOf("m1", "u", "result"), done.messages.map { it.id })
        assertFalse(done.messages.last().isIncomplete)
        assertTrue(runCatching { done.withRevisionResult(request, result) }.isFailure)
        assertTrue(runCatching { session.copy(selectedModelKey = "new").withRevisionResult(request, result) }.isFailure)
        assertTrue(runCatching { session.copy(messages = history.drop(1)).withRevisionResult(request, result) }.isFailure)
    }

    @Test fun titleOnlyMustPreserveEveryBodyLine() {
        assertTrue(source.acceptsRevision("D", "只改标题", "# new\r\n\r\npine"))
        assertFalse(source.acceptsRevision("D", "只改标题", "# new\n\nsea"))
        assertFalse(source.acceptsRevision("E", "改写", "new"))
        assertFalse(source.acceptsRevision("D", "改写", " "))
    }
}
