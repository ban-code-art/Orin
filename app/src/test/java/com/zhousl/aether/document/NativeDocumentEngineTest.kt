package com.zhousl.aether.document

import com.zhousl.aether.data.RevisionTurn
import com.zhousl.aether.data.writeCandidate
import com.zhousl.aether.llm.NativeToolCall
import com.zhousl.aether.llm.NativeBuiltInTools
import com.zhousl.aether.ui.RichMessagePayload
import com.zhousl.aether.ui.RichMessagePayloadCodec
import com.zhousl.aether.ui.RichWidget
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipFile
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class NativeDocumentEngineTest {
    private lateinit var tempDir: File
    private lateinit var engine: NativeDocumentEngine

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("aether_doc_test").toFile()
        engine = NativeDocumentEngine(context = null, outputDir = tempDir)
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun invalidUpdatesNeverWriteAndValidRevisionGetsIndependentPath() {
        val first = engine.generateDocument("D", "title", DocumentFormat.Markdown, "# old\n\npine")
        val second = engine.generateDocument("D", "title", DocumentFormat.Markdown, "# second\n\nsea", 2)
        val ref = RevisionRef("S", "m1", "D", 1)
        val revision = RevisionTurn(RevisionDecision.Ready(RevisionSource(ref, first.markdownContent), 3),
            "md", 8192, "key")
        val args = org.json.JSONObject().put("title", "new").put("change_summary", "title")
            .put("content_markdown", "# new\n\npine").put("format", "md")
        fun write() = revision.writeCandidate(engine,
            NativeToolCall("call", "update_document", args.toString()), "只改标题")
        assertTrue(runCatching { write() }.isFailure)
        args.put("source_document_id", "E")
        assertTrue(runCatching { write() }.isFailure)
        args.put("source_document_id", "D").put("content_markdown", "# new\n\nchanged")
        assertTrue(runCatching { write() }.isFailure)
        assertEquals(2, tempDir.listFiles()!!.size)
        args.put("content_markdown", "# new\n\npine")
        val third = write()
        assertEquals(ref, third.basedOn)
        assertEquals(3, third.version)
        assertEquals(first.markdownContent, third.previousContent)
        assertEquals("# new\n\npine", File(third.localPath).readText())
        assertEquals(first.markdownContent, File(first.localPath).readText())
        assertEquals(second.markdownContent, File(second.localPath).readText())
        assertEquals(3, tempDir.listFiles()!!.size)
    }

    @Test
    fun docxWriteAndReadRoundTripPreservesHeadingsListsAndTables() {
        val markdown = """
            # 项目季度汇报

            本季度完成了 **纯原生安卓重构** 与 *无感记忆引擎* 落地。

            ## 核心指标

            - 启动耗时降低 60%
            - 安装包体积精简至 `66MB`

            | 模块 | 状态 | 负责人 |
            | --- | --- | --- |
            | 无感记忆 | 已完成 | Aether |
            | 文档工作台 | 进行中 | Aether |
        """.trimIndent()

        val result = engine.generateDocument(
            title = "项目季度汇报",
            format = DocumentFormat.Docx,
            markdownContent = markdown,
            version = 1,
            summary = "Q4 重构汇报",
        )

        val file = File(result.localPath)
        assertTrue(file.isFile)
        assertTrue(file.length() > 500)
        assertEquals("项目季度汇报.docx", result.fileName)

        // Verify OOXML zip structure
        ZipFile(file).use { zip ->
            assertNotNull(zip.getEntry("[Content_Types].xml"))
            assertNotNull(zip.getEntry("word/document.xml"))
            assertNotNull(zip.getEntry("word/styles.xml"))
        }

        // Verify extraction back from bytes
        val extracted = engine.extractTextFromBytes(result.fileName, result.mimeType, file.readBytes())
        assertTrue(extracted.contains("项目季度汇报"))
        assertTrue(extracted.contains("纯原生安卓重构"))
        assertTrue(extracted.contains("无感记忆"))
        assertTrue(extracted.contains("文档工作台"))
    }

    @Test
    fun generatesCsvHtmlMarkdownAndPlainTextCleanly() {
        val csvRes = engine.generateDocument(
            title = "预算表",
            format = DocumentFormat.Csv,
            markdownContent = "```csv\n项目,金额\n机票,3200\n酒店,2400\n```",
            version = 2,
        )
        assertEquals("预算表_v2.csv", csvRes.fileName)
        val csvBytes = File(csvRes.localPath).readBytes()
        // UTF-8 BOM check
        assertEquals(0xEF.toByte(), csvBytes[0])
        assertEquals(0xBB.toByte(), csvBytes[1])
        assertEquals(0xBF.toByte(), csvBytes[2])
        val csvExtracted = engine.extractTextFromBytes(csvRes.fileName, csvRes.mimeType, csvBytes)
        assertTrue(csvExtracted.startsWith("项目,金额"))

        val htmlRes = engine.generateDocument(
            title = "技术方案",
            format = DocumentFormat.Html,
            markdownContent = "# 架构总览\n\n采用 **Kotlin** 实现。\n\n| 层 | 技术 |\n| --- | --- |\n| UI | Compose |",
        )
        val htmlContent = File(htmlRes.localPath).readText(Charsets.UTF_8)
        assertTrue(htmlContent.contains("<h1>架构总览</h1>"))
        assertTrue(htmlContent.contains("<strong>Kotlin</strong>"))
        assertTrue(htmlContent.contains("<table>"))
        val htmlExtracted = engine.extractTextFromBytes(htmlRes.fileName, htmlRes.mimeType, htmlContent.toByteArray())
        assertTrue(htmlExtracted.contains("架构总览"))

        val txtRes = engine.generateDocument(
            title = "会议纪要",
            format = DocumentFormat.PlainText,
            markdownContent = "## 结论\n\n确认 **周五发布** [官网](https://example.com)。",
        )
        val txt = File(txtRes.localPath).readText(Charsets.UTF_8)
        assertEquals("结论\n\n确认 周五发布 官网。", txt)
    }

    @Test
    fun computeLineDiffAccuratelyTracksAdditionsAndRemovals() {
        val before = """
            # 合同草案
            甲方：Aether 科技
            金额：10000 元
            期限：6 个月
        """.trimIndent()
        val after = """
            # 合同正式版
            甲方：Aether 科技
            金额：12000 元
            期限：6 个月
            备注：含税
        """.trimIndent()

        val diff = NativeDocumentEngine.computeLineDiff(before, after)
        assertEquals(3, diff.addedCount)
        assertEquals(2, diff.removedCount)
        assertTrue(diff.lines.any { it.kind == DiffLineKind.Removed && it.text == "金额：10000 元" })
        assertTrue(diff.lines.any { it.kind == DiffLineKind.Added && it.text == "金额：12000 元" })
        assertTrue(diff.lines.any { it.kind == DiffLineKind.Added && it.text == "备注：含税" })
        assertTrue(diff.lines.any { it.kind == DiffLineKind.Unchanged && it.text == "甲方：Aether 科技" })
    }

    @Test
    fun documentArtifactCodecAndBuiltInToolsWork() {
        val tools = NativeBuiltInTools.buildTools(
            webSearchEnabled = false,
            richWidgetsEnabled = false,
            documentToolsEnabled = true,
            browserToolsEnabled = false,
        )
        assertEquals(
            listOf(NativeBuiltInTools.TOOL_CREATE_DOCUMENT, NativeBuiltInTools.TOOL_UPDATE_DOCUMENT),
            tools.map { it.name },
        )

        val encoded = RichMessagePayloadCodec.encode(
            RichMessagePayload(
                widgets = listOf(
                    RichWidget.DocumentArtifact(
                        id = "docw-1",
                        title = "简历润色版",
                        documentId = "doc-resume",
                        fileName = "简历润色版_v2.docx",
                        format = "docx",
                        localPath = "/tmp/resume_v2.docx",
                        mimeType = DocumentFormat.Docx.mimeType,
                        version = 2,
                        summary = "量化项目成果",
                        changeSummary = "重写工作经历并补充指标",
                        markdownContent = "# 简历 v2",
                        previousContent = "# 简历 v1",
                        sizeBytes = 4096L,
                    ),
                ),
            ),
        )
        val decoded = RichMessagePayloadCodec.decode(encoded)
        assertEquals(1, decoded.widgets.size)
        val artifact = decoded.widgets[0] as RichWidget.DocumentArtifact
        assertEquals("doc-resume", artifact.documentId)
        assertEquals(2, artifact.version)
        assertEquals("# 简历 v1", artifact.previousContent)
        assertEquals(4096L, artifact.sizeBytes)
    }
}
