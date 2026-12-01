package com.codescene.jetbrains.core.webview

import com.codescene.jetbrains.core.models.CwfData
import com.codescene.jetbrains.core.models.View
import com.codescene.jetbrains.core.models.shared.AutoRefactorConfig
import com.codescene.jetbrains.core.models.shared.FileMetaType
import com.codescene.jetbrains.core.models.view.AceAcknowledgeData
import com.codescene.jetbrains.core.models.view.AceData
import com.codescene.jetbrains.core.models.view.DocsData
import com.codescene.jetbrains.core.models.view.HomeData
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class CwfInitialContextTest {
    private val json =
        Json {
            encodeDefaults = true
            prettyPrint = true
        }

    @Test
    fun `encodeInitialContext for HomeData equals pre-move encoding`() {
        val homeData = HomeData()
        val expected =
            json.encodeToString(
                CwfData.serializer(HomeData.serializer()),
                CwfData(
                    view = "home",
                    pro = true,
                    devmode = false,
                    data = homeData,
                ),
            )

        val result = encodeInitialContext(homeData, HomeData.serializer(), View.HOME, true, false)

        assertEquals(expected, result)
    }

    @Test
    fun `encodeInitialContext for DocsData equals pre-move encoding`() {
        val docsData =
            DocsData(
                docType = "test-doc",
                fileData =
                    com.codescene.jetbrains.core.models.shared.FileMetaType(
                        fileName = "test-file",
                        fn = null,
                    ),
            )
        val expected =
            json.encodeToString(
                CwfData.serializer(DocsData.serializer()),
                CwfData(
                    view = "docs",
                    pro = true,
                    devmode = false,
                    data = docsData,
                ),
            )

        val result = encodeInitialContext(docsData, DocsData.serializer(), View.DOCS, true, false)

        assertEquals(expected, result)
    }

    @Test
    fun `encodeInitialContext with null data for HOME returns empty object`() {
        val result = encodeInitialContext(null, HomeData.serializer(), View.HOME, true, false)

        assertEquals("{}", result)
    }

    @Test
    fun `encodeInitialContext with wrong type returns empty object`() {
        val wrongData = "not-a-HomeData"
        val result = encodeInitialContext(wrongData, HomeData.serializer(), View.HOME, true, false)

        assertEquals("{}", result)
    }

    @Test
    fun `encodeInitialContext preserves data nulls`() {
        val homeData = HomeData()
        val result = encodeInitialContext(homeData, HomeData.serializer(), View.HOME, true, false)

        val parsed = Json.parseToJsonElement(result)
        val dataField = (parsed as kotlinx.serialization.json.JsonObject)["data"]

        assertEquals("data should be present", true, parsed.containsKey("data"))
    }

    @Test
    fun `encodeInitialContext respects pro and devmode flags`() {
        val homeData = HomeData()

        val resultPro = encodeInitialContext(homeData, HomeData.serializer(), View.HOME, true, false)
        val resultNotPro = encodeInitialContext(homeData, HomeData.serializer(), View.HOME, false, false)
        val resultDevmode = encodeInitialContext(homeData, HomeData.serializer(), View.HOME, true, true)

        val parsedPro = Json.parseToJsonElement(resultPro) as kotlinx.serialization.json.JsonObject
        val parsedNotPro = Json.parseToJsonElement(resultNotPro) as kotlinx.serialization.json.JsonObject
        val parsedDevmode = Json.parseToJsonElement(resultDevmode) as kotlinx.serialization.json.JsonObject

        assertEquals(true, (parsedPro["pro"] as kotlinx.serialization.json.JsonPrimitive).content.toBoolean())
        assertEquals(false, (parsedNotPro["pro"] as kotlinx.serialization.json.JsonPrimitive).content.toBoolean())
        assertEquals(true, (parsedDevmode["devmode"] as kotlinx.serialization.json.JsonPrimitive).content.toBoolean())
    }

    @Test
    fun `encodeInitialContext for AceData uses the ace view`() {
        val aceData =
            AceData(
                fileData = FileMetaType(fileName = "Main.kt", fn = null),
                aceResultData = null,
                isStale = false,
                loading = true,
            )
        val expected =
            json.encodeToString(
                CwfData.serializer(AceData.serializer()),
                CwfData(view = "ace", pro = false, devmode = true, data = aceData),
            )

        assertEquals(expected, encodeInitialContext(aceData, AceData.serializer(), View.ACE, false, true))
    }

    @Test
    fun `encodeInitialContext for AceAcknowledgeData uses the acknowledge view`() {
        val ackData = AceAcknowledgeData(fileData = null, autoRefactor = AutoRefactorConfig(activated = true))
        val expected =
            json.encodeToString(
                CwfData.serializer(AceAcknowledgeData.serializer()),
                CwfData(view = View.ACE_ACKNOWLEDGE.value, pro = true, devmode = false, data = ackData),
            )

        val result = encodeInitialContext(ackData, AceAcknowledgeData.serializer(), View.ACE_ACKNOWLEDGE, true, false)

        assertEquals(expected, result)
    }

    @Test
    fun `encodeInitialContext returns empty object when ace views get the wrong data type`() {
        assertEquals("{}", encodeInitialContext(HomeData(), AceData.serializer(), View.ACE, true, false))
        assertEquals(
            "{}",
            encodeInitialContext(HomeData(), AceAcknowledgeData.serializer(), View.ACE_ACKNOWLEDGE, true, false),
        )
    }
}
