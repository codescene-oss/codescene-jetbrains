package com.codescene.jetbrains.core.contracts

import org.junit.Assert.assertEquals
import org.junit.Test

class ITelemetryServiceTest {
    @Test
    fun `logUsage uses empty event data by default`() {
        val service = RecordingTelemetryService()

        service.logUsage("opened")

        assertEquals("opened", service.loggedUsageEventName)
        assertEquals(emptyMap<String, Any>(), service.loggedUsageEventData)
    }

    private class RecordingTelemetryService : ITelemetryService {
        var loggedUsageEventName: String? = null
        var loggedUsageEventData: Map<String, Any>? = null

        override fun logUsage(
            eventName: String,
            eventData: Map<String, Any>,
        ) {
            loggedUsageEventName = eventName
            loggedUsageEventData = eventData
        }
    }
}
