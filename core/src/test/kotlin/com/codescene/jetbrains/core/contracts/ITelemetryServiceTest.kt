package com.codescene.jetbrains.core.contracts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ITelemetryServiceTest {
    @Test
    fun `logUsage uses empty event data by default`() {
        val service = RecordingTelemetryService()

        service.logUsage("opened")

        assertEquals("opened", service.loggedUsageEventName)
        assertEquals(emptyMap<String, Any>(), service.loggedUsageEventData)
    }

    @Test
    fun `logUsageDelivered logs the event and is done straight away by default`() {
        val service = RecordingTelemetryService()

        val delivered = service.logUsageDelivered("signed-out", mapOf("k" to 1))

        assertEquals("signed-out", service.loggedUsageEventName)
        assertEquals(mapOf("k" to 1), service.loggedUsageEventData)
        assertTrue(delivered.isDone)
    }

    @Test
    fun `logUnhandledError has no context by default`() {
        val service = RecordingTelemetryService()
        val throwable = IllegalStateException("boom")

        service.logUnhandledError(throwable)

        assertEquals(throwable, service.loggedThrowable)
        assertNull(service.loggedContext)
    }

    private class RecordingTelemetryService : ITelemetryService {
        var loggedUsageEventName: String? = null
        var loggedUsageEventData: Map<String, Any>? = null
        var loggedThrowable: Throwable? = null
        var loggedContext: String? = null

        override fun logUsage(
            eventName: String,
            eventData: Map<String, Any>,
        ) {
            loggedUsageEventName = eventName
            loggedUsageEventData = eventData
        }

        override fun logUnhandledError(
            throwable: Throwable,
            context: String?,
        ) {
            loggedThrowable = throwable
            loggedContext = context
        }
    }
}
