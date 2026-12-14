package com.zhousl.aether.data

import com.zhousl.aether.document.*
import com.zhousl.aether.llm.NativeToolCall
import com.zhousl.aether.ui.replayBranch
import com.zhousl.aether.ui.syncActiveBranches
import java.io.File
import org.json.JSONObject
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.junit.Assert.*
import com.zhousl.aether.ui.ChatMessage
import com.zhousl.aether.ui.ChatSession
import com.zhousl.aether.ui.MessageAuthor
import com.zhousl.aether.ui.RichWidget
import com.zhousl.aether.ui.RichMessagePayload
import com.zhousl.aether.ui.RichMessagePayloadCodec
import org.junit.Test

class DocumentRevisionCommitTest {
    @get:Rule val temp = TemporaryFolder()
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
        val final = result.copy(text = "done", isIncomplete = false)
        val done = back.withRevisionResult(request, final)
        assertEquals(listOf("m1", "u", "result"), done.messages.map { it.id })
        assertFalse(done.messages.last().isIncomplete)
        assertTrue(runCatching { done.withRevisionResult(request, result) }.isFailure)
        assertTrue(runCatching { session.copy(selectedModelKey = "new").withRevisionResult(request, result) }.isFailure)
        assertTrue(runCatching { session.copy(messages = history.drop(1)).withRevisionResult(request, result) }.isFailure)
        val changed = back.copy(messages = back.messages.map {
            if (it.id == "m1") it.copy(providerPayloadJson = payload(card.copy(markdownContent = "changed"))) else it
        })
        assertThrows(IllegalStateException::class.java) { changed.withRevisionResult(request, final) }
        assertThrows(IllegalStateException::class.java) { back.withRevisionResult(request, result) }
    }

    @Test fun titleOnlyMustPreserveEveryBodyLine() {
        assertTrue(source.acceptsRevision("D", "只改标题", "# new\r\n\r\npine"))
        assertFalse(source.acceptsRevision("D", "只改标题", "# new\n\nsea"))
        assertFalse(source.acceptsRevision("E", "改写", "new"))
        assertFalse(source.acceptsRevision("D", "改写", " "))
    }

    private fun initialSession(): ChatSession {
        val card = RichWidget.DocumentArtifact("w", "title", "D", "d.md", "md", "", "text/markdown",
            markdownContent = source.markdown)
        val payload = RichMessagePayloadCodec.encode(RichMessagePayload(widgets = listOf(card)))
        return ChatSession("S", "title", "", messages = listOf(
            ChatMessage("m1", MessageAuthor.Agent, "original", providerPayloadJson = payload),
            ChatMessage("u", MessageAuthor.User, "title only", revisionRef = source.ref),
        ))
    }

    private fun tool(body: String) = NativeToolCall("edit", "update_document", JSONObject()
        .put("source_document_id", "D").put("title", "new").put("format", "md")
        .put("content_markdown", body).put("change_summary", "title").toString())

    @Test fun rejectedOrUnconfirmedFileDoesNotChangeRestoredMessages() {
        val session = initialSession()
        val original = serializeChatSessions(listOf(session))
        val revision = session.prepareRevision(8192)
        val engine = NativeDocumentEngine(null, temp.root)
        assertThrows(RevisionDifference::class.java) {
            revision.writeCandidate(engine, tool("# new\n\nsea"), "title only")
        }
        assertEquals(0, temp.root.listFiles()!!.size)
        val file = revision.writeCandidate(engine, tool("# new\n\npine"), "title only")
        assertEquals("# new\n\npine", File(file.localPath).readText())
        val pending = ChatMessage("reply", MessageAuthor.Agent, "pending", isIncomplete = true,
            providerPayloadJson = RichMessagePayloadCodec.encode(RichMessagePayload(widgets = listOf(file))))
        val request = SessionTurnRequest("S", AppSettings(), session.messages, revision = revision)
        assertThrows(IllegalStateException::class.java) {
            session.copy(selectedModelKey = "switched").withRevisionResult(request, pending)
        }
        val restored = parseChatSessions(original).single()
        assertEquals(listOf("m1", "u"), restored.messages.map { it.id })
        assertEquals(2, restored.prepareRevision(8192).decision.nextVersion)
        assertThrows(IllegalStateException::class.java) {
            restored.withRevisionResult(request, pending.copy(isIncomplete = false))
        }
    }

    @Test fun rejectedReplayNeverAppliesCandidateBranch() {
        val session = initialSession()
        val model = LlmProviderConfig(id = "one", name = "test", providerId = "openai",
            piProviderId = "openai", apiKey = "test", baseUrl = "http://localhost", modelId = "a")
        val settings = AppSettings().withModelOption(listOf(model).availableModelOptions().single())
        val original = session.messages + ChatMessage("a", MessageAuthor.Agent, "kept")
        val retry = replayBranch(original, 1, "retry")!!
        val revision = session.copy(messages = retry).prepareRevision(8192)
        fun request(history: List<ChatMessage>) = SessionTurnRequest("S", settings, history,
            listOf(model), revision = revision)
        var swaps = 0
        val apply = { swaps++; true }
        assertThrows(IllegalStateException::class.java) {
            request(retry).acceptBranch(listOf(model.copy(isEnabled = false)), 20, apply)
        }
        assertThrows(IllegalStateException::class.java) {
            request(retry).acceptBranch(listOf(model), 8193, apply)
        }
        assertThrows(IllegalArgumentException::class.java) {
            request(retry.drop(1)).acceptBranch(listOf(model), 20, apply)
        }
        assertEquals(0, swaps)
        assertEquals("kept", original.last().text)
        request(retry).acceptBranch(listOf(model), 8192, apply)
        assertEquals(1, swaps)
    }

    @Test fun nestedReplayCompletesOnceAndPreservesHiddenBranches() {
        val first = initialSession()
        val outer = replayBranch(first.messages, 1, "outer")!!
        val next = outer + ChatMessage("a", MessageAuthor.Agent, "ok") + first.messages.last().copy(id = "u2")
        val history = syncActiveBranches(replayBranch(next, 3, "inner")!!)
        val session = first.copy(messages = history, messageCount = history.size)
        val request = SessionTurnRequest("S", AppSettings(), history, revision = session.prepareRevision(8192))
        val pending = ChatMessage("reply", MessageAuthor.Agent, "pending", isIncomplete = true,
            providerPayloadJson = history.first().providerPayloadJson)
        val saved = session.withRevisionResult(request, pending)
        val reopened = parseChatSessions(serializeChatSessions(listOf(saved))).single()
        val done = reopened.withRevisionResult(request, pending.copy(text = "ok", isIncomplete = false))
        assertEquals(1, done.messages.count { it.id == "reply" })
        assertEquals(listOf("u2"), done.messages[3].branchGroup!!.branches.first().map { it.id })
        assertEquals(listOf("u"), done.messages[1].branchGroup!!.branches.first().map { it.id })
    }
}
