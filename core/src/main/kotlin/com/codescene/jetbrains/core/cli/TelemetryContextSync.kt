package com.codescene.jetbrains.core.cli

import com.codescene.jetbrains.core.contracts.ILogger
import com.codescene.jetbrains.core.telemetry.TelemetryContext
import com.codescene.jetbrains.core.telemetry.telemetryContextParams
import com.fasterxml.jackson.databind.JsonNode
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

fun interface CsIdeLiveTransport {
    fun requestIfRunning(
        method: String,
        params: JsonNode,
    ): CompletableFuture<JsonNode>?
}

class TelemetryContextSync(
    private val context: () -> TelemetryContext,
    private val logger: ILogger,
    private val timeoutMs: Long = DEFAULT_TIMEOUT_MS,
) {
    private val lock = Any()
    private var lastSent: TelemetryContext? = null

    fun onStart(transport: CsIdeTransport) =
        synchronized(lock) {
            lastSent = null
            currentContext()?.let { send(it, transport::request) }
        }

    fun update(transport: CsIdeLiveTransport) =
        synchronized(lock) {
            currentContext()?.takeIf { it != lastSent }?.let { send(it, transport::requestIfRunning) }
        }

    private fun currentContext(): TelemetryContext? =
        try {
            context()
        } catch (e: Exception) {
            logger.warn("cs-ide telemetry context unavailable: ${e.message}", SERVICE)
            null
        }

    private fun send(
        current: TelemetryContext,
        request: (String, JsonNode) -> CompletableFuture<JsonNode>?,
    ) {
        val future = request(METHOD, telemetryContextParams(current)) ?: return
        try {
            val result = future.get(timeoutMs, TimeUnit.MILLISECONDS)
            if (result?.get("accepted")?.asBoolean() == true) {
                lastSent = current
            } else {
                logger.warn("cs-ide did not accept the telemetry context: $result", SERVICE)
            }
        } catch (e: Exception) {
            if (e is InterruptedException) Thread.currentThread().interrupt()
            if (e !is ExecutionException) future.cancel(true)
            logger.warn("cs-ide telemetry context failed: ${failureReason(e)}", SERVICE)
        }
    }

    private fun failureReason(error: Exception): String? =
        if (error is TimeoutException) "no answer within ${timeoutMs}ms" else CsIdeErrors.unwrap(error).message

    companion object {
        const val METHOD = "cs-ide/telemetry-context"
        const val DEFAULT_TIMEOUT_MS = 5_000L
        private const val SERVICE = "TelemetryContextSync"
    }
}
