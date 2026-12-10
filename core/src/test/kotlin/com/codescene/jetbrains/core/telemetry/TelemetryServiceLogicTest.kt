package com.codescene.jetbrains.core.telemetry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TelemetryServiceLogicTest {
    @Test
    fun `resolveTelemetryEventData returns null when consent is not given`() {
        val result =
            resolveTelemetryEventData(
                consentGiven = false,
                noticeDisplayed = true,
                request =
                    TelemetryRequest(
                        editorType = "JetBrains",
                        eventName = "open",
                        data = mapOf("key" to "value"),
                        ideInfo = "idea",
                        editorVersion = "2023.3.8",
                        pluginVersion = "1.0.0",
                    ),
            )

        assertNull(result)
    }

    @Test
    fun `resolveTelemetryEventData returns null when notice has not been displayed`() {
        val result =
            resolveTelemetryEventData(
                consentGiven = true,
                noticeDisplayed = false,
                request =
                    TelemetryRequest(
                        editorType = "JetBrains",
                        eventName = "open",
                        data = mapOf("key" to "value"),
                        ideInfo = "idea",
                        editorVersion = "2023.3.8",
                        pluginVersion = "1.0.0",
                    ),
            )

        assertNull(result)
    }

    @Test
    fun `resolveTelemetryEventData builds telemetry event when consent is given`() {
        val result =
            resolveTelemetryEventData(
                consentGiven = true,
                noticeDisplayed = true,
                request =
                    TelemetryRequest(
                        editorType = "JetBrains",
                        eventName = "open",
                        data = mapOf("key" to "value"),
                        ideInfo = "idea",
                        editorVersion = "2023.3.8",
                        pluginVersion = "1.0.0",
                    ),
            )

        assertEquals("open", result?.eventName)
        assertEquals("JetBrains", result?.editorType)
        assertEquals("idea", result?.ideInfo)
        assertEquals("2023.3.8", result?.editorVersion)
        assertEquals("1.0.0", result?.pluginVersion)
    }

    @Test
    fun `initial monitor visibility is sent when the monitor is visible at startup`() {
        assertEquals(mapOf("visible" to true), initialMonitorVisibilityTelemetryData(true))
    }

    @Test
    fun `initial monitor visibility is not sent when the monitor is hidden at startup`() {
        assertNull(initialMonitorVisibilityTelemetryData(false))
    }

    @Test
    fun `default userId is empty string`() {
        val request =
            TelemetryRequest(
                editorType = "JetBrains",
                eventName = "open",
                data = mapOf("key" to "value"),
                ideInfo = "idea",
                editorVersion = "2023.3.8",
                pluginVersion = "1.0.0",
            )

        assertEquals("", request.userId)
    }

    @Test
    fun `explicit userId reaches TelemetryEventData`() {
        val result =
            resolveTelemetryEventData(
                consentGiven = true,
                noticeDisplayed = true,
                request =
                    TelemetryRequest(
                        editorType = "JetBrains",
                        eventName = "open",
                        data = mapOf("key" to "value"),
                        ideInfo = "idea",
                        editorVersion = "2023.3.8",
                        pluginVersion = "1.0.0",
                        userId = "user-123",
                    ),
            )

        assertEquals("user-123", result?.userId)
    }

    @Test
    fun `default repository paths reach TelemetryEventData`() {
        val result =
            resolveTelemetryEventData(
                consentGiven = true,
                noticeDisplayed = true,
                request =
                    TelemetryRequest(
                        editorType = "JetBrains",
                        eventName = "open",
                        data = emptyMap(),
                        ideInfo = "idea",
                        editorVersion = "2023.3.8",
                        pluginVersion = "1.0.0",
                        defaultRepositoryPaths = listOf("/repo"),
                    ),
            )

        assertEquals(listOf("/repo"), result?.repositoryPaths)
    }
}
