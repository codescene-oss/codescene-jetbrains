package com.codescene.jetbrains.core.telemetry

import org.junit.Assert.assertEquals
import org.junit.Test

class TelemetryKeysTest {
    @Test
    fun `kebabCase converts camelCase and acronyms and leaves kebab-case alone`() {
        assertEquals("score-change", kebabCase("scoreChange"))
        assertEquals("n-issues", kebabCase("nIssues"))
        assertEquals("http-status", kebabCase("HTTPStatus"))
        assertEquals("common.node-arch", kebabCase("common.nodeArch"))
        assertEquals("event-name", kebabCase("event-name"))
        assertEquals("visible", kebabCase("visible"))
    }

    @Test
    fun `kebabKeys converts keys at every depth through lists`() =
        assertEquals(
            mapOf(
                "extra-data" to mapOf("repo-root" to "/r", "retry-counts" to listOf(mapOf("file-name" to "a.ts"), 2)),
            ),
            kebabKeys(
                mapOf(
                    "extraData" to mapOf("repoRoot" to "/r", "retryCounts" to listOf(mapOf("fileName" to "a.ts"), 2)),
                ),
            ),
        )

    @Test
    fun `kebabKeys keeps values unchanged`() =
        assertEquals(
            mapOf("source" to "codelens (review)", "text" to "camelCase", "n" to 1),
            kebabKeys(mapOf("source" to "codelens (review)", "text" to "camelCase", "n" to 1)),
        )

    @Test
    fun `colliding keys collapse to one entry without throwing`() =
        assertEquals(setOf("trace-id"), (kebabKeys(linkedMapOf("traceId" to "a", "trace-id" to "b")) as Map<*, *>).keys)

    @Test
    fun `buildTelemetryEvent writes free-form keys in kebab-case`() {
        val eventData =
            resolveTelemetryEventData(
                consentGiven = true,
                noticeDisplayed = true,
                request =
                    TelemetryRequest(
                        editorType = "jetbrains",
                        eventName = "test",
                        data = mapOf("skipCache" to false, "traceId" to "t", "error-code" to "x"),
                        ideInfo = "intellij_idea",
                        editorVersion = "2023.3.8",
                        pluginVersion = "1.2.3",
                    ),
            )
        val runtime =
            TelemetryRuntimeInfo(
                eventTime = "2026-01-02T03:04:05Z",
                processPlatform = "win32",
                processArch = "x64",
                internal = false,
            )

        val event = buildTelemetryEvent(requireNotNull(eventData), runtime)

        val props = event.additionalProperties
        assertEquals(true, props.containsKey("skip-cache"))
        assertEquals(true, props.containsKey("trace-id"))
        assertEquals(true, props.containsKey("error-code"))
        assertEquals(false, props.containsKey("skipCache"))
        assertEquals(false, props.containsKey("traceId"))
    }
}
