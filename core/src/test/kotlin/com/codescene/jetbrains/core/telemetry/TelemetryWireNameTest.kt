package com.codescene.jetbrains.core.telemetry

import clojure.java.api.Clojure
import clojure.lang.IFn
import com.codescene.jetbrains.core.util.TelemetryEvents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test

class TelemetryWireNameTest {
    companion object {
        private lateinit var wireNameFn: IFn
        private lateinit var catalogFormFn: IFn

        @BeforeClass
        @JvmStatic
        fun setUp() {
            val require = Clojure.`var`("clojure.core", "require")
            require.invoke(Clojure.read("codescene.devtools.ide.telemetry-names"))
            wireNameFn = Clojure.`var`("codescene.devtools.ide.telemetry-names", "wire-name")
            catalogFormFn = Clojure.`var`("codescene.devtools.ide.telemetry-names", "catalog-form?")
        }

        private fun wire(name: String): Any = wireNameFn.invoke(TELEMETRY_EDITOR_TYPE, name)

        private data class Rename(
            val old: String,
            val catalog: String,
            val stored: String,
        )

        private val renames =
            listOf(
                Rename("jetbrains/session/started", "session-started", "ide-jetbrains-session-started"),
                Rename("jetbrains/session/ended", "session-ended", "ide-jetbrains-session-ended"),
                Rename("jetbrains/auth/sign-in-started", "auth-sign-in-started", "ide-jetbrains-auth-sign-in-started"),
                Rename(
                    "jetbrains/auth/sign-in-completed",
                    "auth-sign-in-completed",
                    "ide-jetbrains-auth-sign-in-completed",
                ),
                Rename(
                    "jetbrains/auth/sign-in-cancelled",
                    "auth-sign-in-cancelled",
                    "ide-jetbrains-auth-sign-in-cancelled",
                ),
                Rename("jetbrains/auth/sign-in-failed", "auth-sign-in-failed", "ide-jetbrains-auth-sign-in-failed"),
                Rename(
                    "jetbrains/auth/reauthorize-started",
                    "auth-reauthorize-started",
                    "ide-jetbrains-auth-reauthorize-started",
                ),
                Rename(
                    "jetbrains/auth/reauthorize-failed",
                    "auth-reauthorize-failed",
                    "ide-jetbrains-auth-reauthorize-failed",
                ),
                Rename("jetbrains/auth/sign-out", "auth-sign-out", "ide-jetbrains-auth-sign-out"),
                Rename("jetbrains/auth/pat-set", "auth-pat-set", "ide-jetbrains-auth-pat-set"),
                Rename("jetbrains/auth/pat-removed", "auth-pat-removed", "ide-jetbrains-auth-pat-removed"),
                Rename(
                    "jetbrains/docs/open-interactive-panel",
                    "docs-open-interactive-panel",
                    "ide-jetbrains-docs-open-interactive-panel",
                ),
                Rename(
                    "jetbrains/code-health-monitor/open-settings",
                    "code-health-monitor-open-settings",
                    "ide-jetbrains-code-health-monitor-open-settings",
                ),
                Rename(
                    "jetbrains/code-health-monitor/open-link",
                    "code-health-monitor-open-link",
                    "ide-jetbrains-code-health-monitor-open-link",
                ),
                Rename(
                    "jetbrains/code-health-monitor/visibility",
                    "code-health-monitor-visibility",
                    "ide-jetbrains-code-health-monitor-visibility",
                ),
                Rename(
                    "jetbrains/ai-prompt/sent-to-chat",
                    "ai-prompt-sent-to-chat",
                    "ide-jetbrains-ai-prompt-sent-to-chat",
                ),
                Rename("jetbrains/ai-prompt/copied", "ai-prompt-copied", "ide-jetbrains-ai-prompt-copied"),
                Rename("jetbrains/ai-prompt/failed", "ai-prompt-failed", "ide-jetbrains-ai-prompt-failed"),
            )
    }

    private fun sentEvent(
        editorType: String,
        eventName: String,
    ) = buildTelemetryEvent(
        requireNotNull(
            resolveTelemetryEventData(
                consentGiven = true,
                noticeDisplayed = true,
                request =
                    TelemetryRequest(
                        editorType = editorType,
                        eventName = eventName,
                        data = emptyMap(),
                        ideInfo = "intellij_idea",
                        editorVersion = "2023.3.8",
                        pluginVersion = "1.0.0",
                    ),
            ),
        ),
        TelemetryRuntimeInfo(
            eventTime = "2026-01-02T03:04:05Z",
            processPlatform = "win32",
            processArch = "x64",
            internal = false,
        ),
    )

    @Test
    fun `every declared event is renamed from its old wire name to its catalog name`() =
        assertEquals(TelemetryVocabulary.ALL, renames.map { it.catalog }.toSet())

    @Test
    fun `the catalog name gives the stored name`() =
        renames.forEach { (_, catalog, stored) -> assertEquals(catalog, stored, wire(catalog)) }

    @Test
    fun `the old wire name is no longer mapped to the stored name`() =
        renames.forEach { (old, _, stored) ->
            assertEquals(old, "ide-$TELEMETRY_EDITOR_TYPE-$old", wire(old))
            assertNotEquals(old, stored, wire(old))
        }

    @Test
    fun `cs-ide accepts a catalog name as catalog form`() =
        renames.forEach { assertTrue(it.catalog, catalogFormFn.invoke(it.catalog) as Boolean) }

    @Test
    fun `cs-ide rejects an old wire name as catalog form`() =
        renames.forEach { assertFalse(it.old, catalogFormFn.invoke(it.old) as Boolean) }

    @Test
    fun `the event name is sent unchanged without an editor segment`() {
        val event = sentEvent(TELEMETRY_EDITOR_TYPE, TelemetryEvents.OPEN_SETTINGS)

        assertEquals("code-health-monitor-open-settings", event.eventName)
        assertEquals(
            "ide-jetbrains-code-health-monitor-open-settings",
            wireNameFn.invoke(event.editorType, event.eventName),
        )
    }

    @Test
    fun `per-product variant yields a different wire name`() {
        val jetbrainsEvent = sentEvent(TELEMETRY_EDITOR_TYPE, TelemetryEvents.SESSION_STARTED)
        val productEvent = sentEvent("intellij_idea", TelemetryEvents.SESSION_STARTED)

        assertNotEquals(
            wireNameFn.invoke(jetbrainsEvent.editorType, jetbrainsEvent.eventName),
            wireNameFn.invoke(productEvent.editorType, productEvent.eventName),
        )
    }

    @Test
    fun `renamed events change their wire names`() {
        assertNotEquals(wire("jetbrains/open_interactive_docs_panel"), wire(TelemetryEvents.OPEN_DOCS_PANEL))
        assertNotEquals(wire("jetbrains/control_center/open-settings"), wire(TelemetryEvents.OPEN_SETTINGS))
        assertNotEquals(wire("jetbrains/control_center/open-link"), wire(TelemetryEvents.OPEN_LINK))
    }
}
