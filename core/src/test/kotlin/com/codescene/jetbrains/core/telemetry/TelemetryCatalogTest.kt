package com.codescene.jetbrains.core.telemetry

import com.codescene.jetbrains.core.aiprompt.AiPromptStats
import com.codescene.jetbrains.core.aiprompt.CopyReason
import com.codescene.jetbrains.core.aiprompt.copiedData
import com.codescene.jetbrains.core.aiprompt.failedData
import com.codescene.jetbrains.core.aiprompt.sentToChatData
import com.codescene.jetbrains.core.auth.reauthorizeFailed
import com.codescene.jetbrains.core.auth.signInFailed
import com.codescene.jetbrains.core.auth.signInOutcome
import com.codescene.jetbrains.core.cli.RpcJson
import com.codescene.jetbrains.core.contract.ContractBundle
import com.codescene.jetbrains.core.handler.telemetryForOpenSettings
import com.codescene.jetbrains.core.handler.telemetryForOpenUrl
import com.codescene.jetbrains.core.models.DocsEntryPoint
import com.codescene.jetbrains.core.models.shared.FileMetaType
import com.codescene.jetbrains.core.models.view.DocsData
import com.codescene.jetbrains.core.util.TelemetryEvents
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ObjectNode
import java.lang.reflect.Modifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TelemetryCatalogTest {
    private val bundle = ContractBundle.default
    private val catalog: JsonNode = bundle.schemaFile(CATALOG_FILE).get("definitions")

    private fun declaredNames(): Set<String> =
        TelemetryEvents::class.java.declaredFields
            .filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }
            .map { it.get(null) as String }
            .toSet()

    private fun status(json: String): JsonNode = RpcJson.mapper.readTree(json)

    private fun payloads(): List<Pair<String, Map<String, Any>>> {
        val signingIn = status("""{"state":"signing-in"}""")
        val authEvents =
            listOf(
                signInFailed("auth/failed"),
                signInFailed(null),
                reauthorizeFailed("auth/reauthorization-failed"),
                reauthorizeFailed(null),
                signInOutcome(signingIn, status("""{"state":"signed-in"}""")),
                signInOutcome(signingIn, status("""{"state":"signed-out","error":{"code":"auth/cancelled"}}""")),
                signInOutcome(signingIn, status("""{"state":"signed-out","error":{"code":"auth/failed"}}""")),
            ).map { requireNotNull(it).let { event -> event.name to event.data } }
        val cwfEvents =
            listOf(telemetryForOpenUrl("https://codescene.io/docs"), telemetryForOpenSettings())
                .map { it.eventName to it.data }
        val docsEvents =
            DocsEntryPoint.entries.flatMap { entryPoint ->
                listOf("docs_issues_complex_method", "").map { docType ->
                    TelemetryEvents.OPEN_DOCS_PANEL to
                        buildOpenDocsTelemetryData(DocsData(docType, FileMetaType(fileName = "a.kt")), entryPoint)
                }
            }
        val visibilityEvents =
            listOf(true, false).map { TelemetryEvents.MONITOR_VISIBILITY to monitorVisibilityTelemetryData(it) }
        val withoutProperties =
            listOf(
                TelemetryEvents.SESSION_STARTED,
                TelemetryEvents.SESSION_ENDED,
                TelemetryEvents.AUTH_SIGN_IN_STARTED,
                TelemetryEvents.AUTH_REAUTHORIZE_STARTED,
                TelemetryEvents.AUTH_SIGN_OUT,
                TelemetryEvents.AUTH_PAT_SET,
                TelemetryEvents.AUTH_PAT_REMOVED,
            ).map { it to emptyMap<String, Any>() }
        val stats = AiPromptStats("function", 2, hasRepoInstructions = true, hasPersonalInstructions = false)
        val aiPromptEvents =
            listOf(TelemetryEvents.AI_PROMPT_SENT_TO_CHAT to sentToChatData(stats)) +
                CopyReason.entries.map { TelemetryEvents.AI_PROMPT_COPIED to copiedData(stats, it) } +
                listOf(TelemetryEvents.AI_PROMPT_FAILED to failedData("goal", "goal-not-found"))
        return authEvents + cwfEvents + docsEvents + visibilityEvents + withoutProperties + aiPromptEvents
    }

    private fun ownProperties(
        name: String,
        data: Map<String, Any>,
    ): ObjectNode {
        val eventData =
            requireNotNull(
                resolveTelemetryEventData(
                    consentGiven = true,
                    noticeDisplayed = true,
                    request =
                        TelemetryRequest(
                            editorType = TELEMETRY_EDITOR_TYPE,
                            eventName = name,
                            data = withRepositoryPaths(data, listOf("/repo")),
                            ideInfo = "intellij_idea",
                            editorVersion = "2024.3",
                            pluginVersion = "0.7.0",
                            userId = "user-1",
                            sessionId = "session-1",
                        ),
                ),
            )
        val runtime = TelemetryRuntimeInfo("2026-12-10T10:00:00Z", "win32", "x64", internal = true)
        val wire = ContractBundle.mapper.valueToTree<ObjectNode>(buildTelemetryEvent(eventData, runtime))
        assertEquals(name, wire.get("event-name").asText())
        return wire.apply { remove(envelopeFields()) }
    }

    private fun envelopeFields(): Set<String> =
        bundle
            .schemaFile("telemetry-event.json")
            .get("definitions")
            .get("TelemetryEvent")
            .get("properties")
            .fieldNames()
            .asSequence()
            .toSet()

    @Test
    fun `every declared event name has the catalog key format`() =
        declaredNames().forEach { assertTrue(it, CATALOG_KEY.matches(it)) }

    @Test
    fun `every declared event name is a catalog key`() =
        assertEquals(emptySet<String>(), declaredNames().filterNot { catalog.has(it) }.toSet())

    @Test
    fun `the payloads cover every declared event`() = assertEquals(declaredNames(), payloads().map { it.first }.toSet())

    @Test
    fun `the built payload of every event validates against its catalog definition`() =
        payloads().forEach { (name, data) -> bundle.assertValid(CATALOG_FILE, name, ownProperties(name, data)) }

    @Test
    fun `a property the catalog does not declare is rejected`() {
        val payload = ownProperties(TelemetryEvents.MONITOR_VISIBILITY, mapOf("visible" to true, "extra" to 1))

        assertFalse(bundle.validate(CATALOG_FILE, TelemetryEvents.MONITOR_VISIBILITY, payload).isEmpty())
    }

    @Test
    fun `the docs panel always sends a category`() =
        assertEquals(
            "unknown",
            buildOpenDocsTelemetryData(
                DocsData("", FileMetaType(fileName = "a.kt")),
                DocsEntryPoint.ACTION,
            )["category"],
        )

    private companion object {
        const val CATALOG_FILE = "telemetry-events.json"
        val CATALOG_KEY = Regex("^[a-z0-9]+(-[a-z0-9]+)*$")
    }
}
