package com.codescene.jetbrains.core.testdoubles

import com.codescene.jetbrains.core.contracts.ITelemetryService

class RecordingTelemetryService : ITelemetryService {
    val events = mutableListOf<TelemetryEvent>()
    val errors = mutableListOf<UnhandledError>()

    override fun logUsage(
        eventName: String,
        eventData: Map<String, Any>,
    ) {
        events.add(TelemetryEvent(eventName, eventData))
    }

    override fun logUnhandledError(
        throwable: Throwable,
        context: String?,
    ) {
        errors.add(UnhandledError(throwable, context))
    }

    data class UnhandledError(
        val throwable: Throwable,
        val context: String?,
    )

    data class TelemetryEvent(
        val name: String,
        val data: Map<String, Any>,
    )
}
