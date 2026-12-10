package com.codescene.jetbrains.core.contract

import com.codescene.jetbrains.core.TestLogger
import com.codescene.jetbrains.core.cli.CsIdeLiveTransport
import com.codescene.jetbrains.core.cli.CsIdeTransport
import com.codescene.jetbrains.core.cli.TelemetryContextSync
import com.codescene.jetbrains.core.models.settings.CodeSceneGlobalSettings
import com.codescene.jetbrains.core.telemetry.TelemetryContext
import com.codescene.jetbrains.core.telemetry.TelemetryProduct
import com.codescene.jetbrains.core.telemetry.telemetryContext
import com.codescene.jetbrains.core.telemetry.telemetryContextParams
import com.fasterxml.jackson.databind.JsonNode
import java.util.concurrent.CompletableFuture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContractTelemetryContextTest {
    private val bundle = ContractBundle.default

    private fun context(fixture: JsonNode) =
        TelemetryContext(
            editorType = fixture.get("editor-type").asText(),
            editorVersion = fixture.get("editor-version").asText(),
            extensionVersion = fixture.get("extension-version").asText(),
            ideProduct = fixture.get("ide-product")?.asText(),
            sessionId = fixture.get("session-id").asText(),
            internal = fixture.get("internal")?.asBoolean() ?: false,
            telemetryEnabled = fixture.get("telemetry-enabled").asBoolean(),
        )

    @Test
    fun `the full context params match the fixture, sending internal only when internal`() {
        val fixture = bundle.wireFixture("telemetry-context-params", "full")
        val params = telemetryContextParams(context(fixture))

        bundle.assertValidEntity("telemetry-context-params", params)
        ContractBundle.assertKebabKeys(params)
        ContractBundle.assertDeclaredFieldsMatch(fixture, params, undeclared = setOf("internal"))
        assertNull(params.get("internal"))
    }

    @Test
    fun `the minimal context params match the fixture`() {
        val fixture = bundle.wireFixture("telemetry-context-params", "minimal")
        val params = telemetryContextParams(context(fixture))

        bundle.assertValidEntity("telemetry-context-params", params)
        ContractBundle.assertDeclaredFieldsMatch(fixture, params)
    }

    @Test
    fun `an internal user sends internal true`() {
        val full = context(bundle.wireFixture("telemetry-context-params", "full"))
        val params = telemetryContextParams(full.copy(internal = true))

        bundle.assertValidEntity("telemetry-context-params", params)
        assertTrue(params.get("internal").asBoolean())
    }

    @Test
    fun `the context carries the values the plugin puts on its own events`() {
        val product = TelemetryProduct(ideInfo = "intellij_idea", editorVersion = "2024.3.7", pluginVersion = "0.7.0")
        val consented = CodeSceneGlobalSettings(telemetryConsentGiven = true, telemetryNoticeShown = true)

        val context = telemetryContext(product, "session-1", internal = false, settings = consented)
        val params = telemetryContextParams(context)

        bundle.assertValidEntity("telemetry-context-params", params)
        assertEquals("jetbrains", params.get("editor-type").asText())
        assertEquals("2024.3.7", params.get("editor-version").asText())
        assertEquals("0.7.0", params.get("extension-version").asText())
        assertEquals("intellij_idea", params.get("ide-product").asText())
        assertEquals("session-1", params.get("session-id").asText())
        assertTrue(params.get("telemetry-enabled").asBoolean())
    }

    @Test
    fun `telemetry is enabled only with consent and the notice shown`() {
        val product = TelemetryProduct(ideInfo = "", editorVersion = "2024.3", pluginVersion = "0.7.0")
        val cases =
            mapOf(
                CodeSceneGlobalSettings(telemetryConsentGiven = true, telemetryNoticeShown = true) to true,
                CodeSceneGlobalSettings(telemetryConsentGiven = true, telemetryNoticeShown = false) to false,
                CodeSceneGlobalSettings(telemetryConsentGiven = false, telemetryNoticeShown = true) to false,
            )

        cases.forEach { (settings, enabled) ->
            val context = telemetryContext(product, "s", internal = false, settings = settings)
            assertEquals(enabled, context.telemetryEnabled)
            assertNull(context.ideProduct)
        }
    }

    @Test
    fun `the response fixtures validate and mark the context as sent`() {
        listOf("full", "minimal").forEach { variant ->
            val response = bundle.wireFixture("telemetry-context-response", variant)
            bundle.assertValidEntity("telemetry-context-response", response)
            var sends = 0
            val sync =
                TelemetryContextSync(
                    { context(bundle.wireFixture("telemetry-context-params", "minimal")) },
                    TestLogger,
                )

            sync.onStart(CsIdeTransport { _, _ -> CompletableFuture.completedFuture(response).also { sends++ } })
            sync.update(CsIdeLiveTransport { _, _ -> CompletableFuture.completedFuture(response).also { sends++ } })

            assertEquals(variant, 1, sends)
        }
    }

    @Test
    fun `a response without accepted fails validation`() =
        assertFalse(
            bundle.validateEntity("telemetry-context-response", ContractBundle.mapper.createObjectNode()).isEmpty(),
        )
}
