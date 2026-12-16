package com.codescene.jetbrains.core.contracts

import java.util.concurrent.CompletableFuture

interface ITelemetryService {
    fun logUsage(
        eventName: String,
        eventData: Map<String, Any> = emptyMap(),
    )

    fun logUsageDelivered(
        eventName: String,
        eventData: Map<String, Any> = emptyMap(),
    ): CompletableFuture<Unit> {
        logUsage(eventName, eventData)
        return CompletableFuture.completedFuture(Unit)
    }

    fun logUnhandledError(
        throwable: Throwable,
        context: String? = null,
    )
}
