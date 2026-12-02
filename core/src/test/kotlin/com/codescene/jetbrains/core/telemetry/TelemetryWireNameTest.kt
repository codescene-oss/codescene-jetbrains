package com.codescene.jetbrains.core.telemetry

import clojure.java.api.Clojure
import clojure.lang.IFn
import com.codescene.jetbrains.core.util.TelemetryEvents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.BeforeClass
import org.junit.Test

class TelemetryWireNameTest {
    companion object {
        private lateinit var wireNameFn: IFn

        @BeforeClass
        @JvmStatic
        fun setUp() {
            val require = Clojure.`var`("clojure.core", "require")
            require.invoke(Clojure.read("codescene.devtools.ide.telemetry-names"))
            wireNameFn = Clojure.`var`("codescene.devtools.ide.telemetry-names", "wire-name")
        }
    }

    @Test
    fun `the pinned cs-ide names plugin events ide-jetbrains-event`() {
        val eventData =
            resolveTelemetryEventData(
                consentGiven = true,
                noticeDisplayed = true,
                request =
                    TelemetryRequest(
                        editorType = TELEMETRY_EDITOR_TYPE,
                        eventName = TelemetryEvents.SESSION_STARTED,
                        data = emptyMap(),
                        ideInfo = "intellij_idea",
                        editorVersion = "2023.3.8",
                        pluginVersion = "1.0.0",
                        deviceId = "device",
                    ),
            )
        val event =
            buildTelemetryEvent(
                requireNotNull(eventData),
                TelemetryRuntimeInfo(
                    eventTime = "2026-01-02T03:04:05Z",
                    processPlatform = "win32",
                    processArch = "x64",
                    internal = false,
                ),
            )

        val wireName = wireNameFn.invoke(event.editorType, event.eventName)

        assertEquals("ide-jetbrains-session-started", wireName)
    }

    @Test
    fun `per-product variant yields a different wire name`() {
        val jetbrainsEventData =
            resolveTelemetryEventData(
                consentGiven = true,
                noticeDisplayed = true,
                request =
                    TelemetryRequest(
                        editorType = TELEMETRY_EDITOR_TYPE,
                        eventName = TelemetryEvents.SESSION_STARTED,
                        data = emptyMap(),
                        ideInfo = "intellij_idea",
                        editorVersion = "2023.3.8",
                        pluginVersion = "1.0.0",
                        deviceId = "device",
                    ),
            )
        val jetbrainsEvent =
            buildTelemetryEvent(
                requireNotNull(jetbrainsEventData),
                TelemetryRuntimeInfo(
                    eventTime = "2026-01-02T03:04:05Z",
                    processPlatform = "win32",
                    processArch = "x64",
                    internal = false,
                ),
            )

        val productEventData =
            resolveTelemetryEventData(
                consentGiven = true,
                noticeDisplayed = true,
                request =
                    TelemetryRequest(
                        editorType = "intellij_idea",
                        eventName = TelemetryEvents.SESSION_STARTED,
                        data = emptyMap(),
                        ideInfo = "intellij_idea",
                        editorVersion = "2023.3.8",
                        pluginVersion = "1.0.0",
                        deviceId = "device",
                    ),
            )
        val productEvent =
            buildTelemetryEvent(
                requireNotNull(productEventData),
                TelemetryRuntimeInfo(
                    eventTime = "2026-01-02T03:04:05Z",
                    processPlatform = "win32",
                    processArch = "x64",
                    internal = false,
                ),
            )

        val jetbrainsWireName = wireNameFn.invoke(jetbrainsEvent.editorType, jetbrainsEvent.eventName)
        val productWireName = wireNameFn.invoke(productEvent.editorType, productEvent.eventName)

        assertNotEquals(jetbrainsWireName, productWireName)
    }

    @Test
    fun `session lifecycle events get the session wire names cs-ide recognises`() {
        val wire = { name: String -> wireNameFn.invoke(TELEMETRY_EDITOR_TYPE, "$TELEMETRY_EDITOR_TYPE/$name") }

        assertEquals("ide-jetbrains-session-started", wire(TelemetryEvents.SESSION_STARTED))
        assertEquals("ide-jetbrains-session-ended", wire(TelemetryEvents.SESSION_ENDED))
    }

    private val expectedWireNames = mapOf(
        "session/started" to "ide-jetbrains-session-started",
        "session/ended" to "ide-jetbrains-session-ended",
        "auth/sign-in-started" to "ide-jetbrains-auth-sign-in-started",
        "auth/sign-in-completed" to "ide-jetbrains-auth-sign-in-completed",
        "auth/sign-in-cancelled" to "ide-jetbrains-auth-sign-in-cancelled",
        "auth/sign-in-failed" to "ide-jetbrains-auth-sign-in-failed",
        "auth/reauthorize-started" to "ide-jetbrains-auth-reauthorize-started",
        "auth/reauthorize-failed" to "ide-jetbrains-auth-reauthorize-failed",
        "auth/sign-out" to "ide-jetbrains-auth-sign-out",
        "auth/pat-set" to "ide-jetbrains-auth-pat-set",
        "auth/pat-removed" to "ide-jetbrains-auth-pat-removed",
        "docs/open-interactive-panel" to "ide-jetbrains-docs-open-interactive-panel",
        "code-health-monitor/open-settings" to "ide-jetbrains-code-health-monitor-open-settings",
        "code-health-monitor/open-link" to "ide-jetbrains-code-health-monitor-open-link",
        "code-health-monitor/visibility" to "ide-jetbrains-code-health-monitor-visibility",
        "ace_info/presented" to "ide-jetbrains-ace-info-presented",
        "ace_info/acknowledged" to "ide-jetbrains-ace-info-acknowledged",
        "refactor/requested" to "ide-jetbrains-refactor-requested",
        "refactor/presented" to "ide-jetbrains-refactor-presented",
        "refactor/applied" to "ide-jetbrains-refactor-applied",
        "refactor/rejected" to "ide-jetbrains-refactor-rejected",
        "refactor/diff_shown" to "ide-jetbrains-refactor-diff-shown",
        "refactor/copy_code" to "ide-jetbrains-refactor-copy-code",
    )

    @Test
    fun `every declared event has its pinned wire name`() {
        val wire = { name: String -> wireNameFn.invoke(TELEMETRY_EDITOR_TYPE, "$TELEMETRY_EDITOR_TYPE/$name") }
        assertEquals(TelemetryVocabulary.ALL, expectedWireNames.keys)
        expectedWireNames.forEach { (name, expected) -> assertEquals(expected, wire(name)) }
    }

    @Test
    fun `respelled monitor visibility keeps its old wire name`() {
        val wire = { name: String -> wireNameFn.invoke(TELEMETRY_EDITOR_TYPE, "$TELEMETRY_EDITOR_TYPE/$name") }
        assertEquals(wire("code_health_monitor/visibility"), wire(TelemetryEvents.MONITOR_VISIBILITY))
    }

    @Test
    fun `renamed events change their wire names`() {
        val wire = { name: String -> wireNameFn.invoke(TELEMETRY_EDITOR_TYPE, "$TELEMETRY_EDITOR_TYPE/$name") }
        assertNotEquals(wire("open_interactive_docs_panel"), wire(TelemetryEvents.OPEN_DOCS_PANEL))
        assertNotEquals(wire("control_center/open-settings"), wire(TelemetryEvents.OPEN_SETTINGS))
        assertNotEquals(wire("control_center/open-link"), wire(TelemetryEvents.OPEN_LINK))
    }

    @Test
    fun `event name reaches the wire through buildTelemetryEvent`() {
        val eventData =
            resolveTelemetryEventData(
                consentGiven = true,
                noticeDisplayed = true,
                request =
                    TelemetryRequest(
                        editorType = TELEMETRY_EDITOR_TYPE,
                        eventName = TelemetryEvents.OPEN_SETTINGS,
                        data = emptyMap(),
                        ideInfo = "intellij_idea",
                        editorVersion = "2023.3.8",
                        pluginVersion = "1.0.0",
                        deviceId = "device",
                    ),
            )
        val event =
            buildTelemetryEvent(
                requireNotNull(eventData),
                TelemetryRuntimeInfo(
                    eventTime = "2026-01-02T03:04:05Z",
                    processPlatform = "win32",
                    processArch = "x64",
                    internal = false,
                ),
            )

        val wireName = wireNameFn.invoke(event.editorType, event.eventName)

        assertEquals("ide-jetbrains-code-health-monitor-open-settings", wireName)
    }
}
