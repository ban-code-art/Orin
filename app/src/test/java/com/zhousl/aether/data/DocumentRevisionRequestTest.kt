package com.zhousl.aether.data

import com.zhousl.aether.document.*
import org.junit.Assert.*
import org.junit.Test

class DocumentRevisionRequestTest {
    private val source = RevisionSource(RevisionRef("S", "m1", "D", 1), "# title\n\npine-END")
    private val original = listOf(LlmMessage("user", listOf(LlmTextPart("title only"))))

    @Test fun sourceIsPerTurnAndNotPersistedInUserText() {
        val request = original.withRevisionSource(source)
        assertEquals("title only", (original.single().contentParts.single() as LlmTextPart).text)
        assertEquals(1, request.flatMap { it.contentParts }.count { it.toString().contains("pine-END") })
        assertEquals(original, original.withRevisionSource(null))
    }

    @Test fun deletedDisabledOrReplacedModelCannotReceiveTheRequest() {
        val cfg = LlmProviderConfig(id = "one", name = "test", providerId = "openai",
            piProviderId = "openai", apiKey = "test", baseUrl = "http://localhost", modelId = "a")
        val settings = AppSettings().withModelOption(listOf(cfg).availableModelOptions().single())
        val request = SessionTurnRequest("S", settings, emptyList(), listOf(cfg))
        request.checkModelSelection(listOf(cfg))
        for (live in listOf(emptyList(), listOf(cfg.copy(isEnabled = false)), listOf(cfg.copy(id = "two")),
            listOf(cfg.copy(baseUrl = "http://localhost/other")))) {
            assertTrue(runCatching { request.checkModelSelection(live) }.isFailure)
        }
    }

    @Test fun oversizedSourceCannotBeTruncated() {
        assertFalse(source.fitsRevisionBudget(10, 2))
        assertTrue(source.fitsRevisionBudget(8192, 10))
    }
}
