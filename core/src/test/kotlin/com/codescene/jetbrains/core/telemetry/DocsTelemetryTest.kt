package com.codescene.jetbrains.core.telemetry

import com.codescene.data.review.Range
import com.codescene.jetbrains.core.handler.toDocsData
import com.codescene.jetbrains.core.mapper.resolveCodeSmellDocsData
import com.codescene.jetbrains.core.mapper.resolveGeneralDocsData
import com.codescene.jetbrains.core.models.CodeVisionCodeSmell
import com.codescene.jetbrains.core.models.DocsEntryPoint
import com.codescene.jetbrains.core.models.message.OpenDocsForFunction
import com.codescene.jetbrains.core.models.shared.FileMetaType
import com.codescene.jetbrains.core.models.view.DocsData
import com.codescene.jetbrains.core.util.Constants
import com.codescene.jetbrains.core.util.docNameMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class DocsTelemetryTest {
    private fun category(
        docsData: DocsData,
        entryPoint: DocsEntryPoint = DocsEntryPoint.CODE_VISION,
    ) = buildOpenDocsTelemetryData(docsData, entryPoint)["category"]

    @Test
    fun `buildOpenDocsTelemetryData maps entry point and doc category`() {
        val result =
            buildOpenDocsTelemetryData(
                docsData =
                    DocsData(
                        docType = "docs_issues_overall_code_complexity",
                        fileData = FileMetaType(fileName = "a.kt"),
                    ),
                entryPoint = DocsEntryPoint.CODE_VISION,
            )

        assertEquals("codelens (review)", result["source"])
        assertEquals("Overall Code Complexity", result["category"])
    }

    @Test
    fun `every docs key is sent as its display name`() {
        docNameMap.forEach { (key, name) ->
            val sent = category(DocsData(docType = key, fileData = FileMetaType(fileName = "a.kt")))

            assertEquals(name, sent)
            assertFalse(sent.toString().startsWith("docs_"))
        }
    }

    @Test
    fun `an unmapped docs key is sent unchanged`() {
        val docsData = DocsData(docType = "docs_issues_new_smell", fileData = FileMetaType(fileName = "a.kt"))

        assertEquals("docs_issues_new_smell", category(docsData))
    }

    @Test
    fun `docs opened from the monitor webview send the display name`() {
        val docsData =
            toDocsData(OpenDocsForFunction(docType = "docs_issues_deep_nested_complexity", fileName = "a.kt"))

        assertEquals("Deep, Nested Complexity", category(docsData, DocsEntryPoint.CODE_HEALTH_DETAILS))
    }

    @Test
    fun `docs opened from code vision or an intention send the display name`() {
        val smell = CodeVisionCodeSmell("details", Constants.BUMPY_ROAD_AHEAD, Range(1, 1, 2, 1))
        val docsData = resolveCodeSmellDocsData("a.kt", smell)!!

        assertEquals(Constants.BUMPY_ROAD_AHEAD, category(docsData, DocsEntryPoint.INTENTION_ACTION))
        assertEquals(Constants.BUMPY_ROAD_AHEAD, category(docsData, DocsEntryPoint.CODE_VISION))
    }

    @Test
    fun `general docs send the display name`() {
        val docsData = resolveGeneralDocsData(Constants.GENERAL_CODE_HEALTH)!!

        assertEquals(Constants.GENERAL_CODE_HEALTH, category(docsData))
    }
}
